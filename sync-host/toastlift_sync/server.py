"""Authenticated HTTP server for the ToastLift Option 1 host data layer."""

from __future__ import annotations

from http import HTTPStatus
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json
import re
import sys
import threading
from typing import Any, Optional
from urllib.parse import parse_qs, urlparse

from datetime import datetime, timezone
from .agent_analytics import AgentAnalyticsService
from .analytics import TrainingQueryService
from .auth import AuthPrincipal, TokenManager
from .config import SyncHostConfig
from .sns_notifier import WorkoutNotificationService
from .store import IntegrityError, SnapshotNotFoundError, StoreError, SyncStore
from .validation import MAX_DECOMPRESSED_BYTES, ValidationError


MAX_HTTP_BODY_BYTES = MAX_DECOMPRESSED_BYTES + (1024 * 1024)


def _query_int(params: dict[str, list[str]], key: str) -> Optional[int]:
    vals = params.get(key)
    if not vals or not vals[0].strip():
        return None
    try:
        return int(vals[0].strip())
    except ValueError as exc:
        raise ValidationError(f"Query parameter {key!r} must be an integer.") from exc


def _query_str(params: dict[str, list[str]], key: str) -> Optional[str]:
    vals = params.get(key)
    if not vals:
        return None
    v = vals[0].strip()
    return v if v else None


def _query_bool(params: dict[str, list[str]], key: str) -> bool:
    vals = params.get(key)
    if not vals:
        return False
    return vals[0].strip().lower() in ("1", "true", "yes")


class ToastLiftSyncServer(ThreadingHTTPServer):
    allow_reuse_address = True
    daemon_threads = True

    def __init__(
        self,
        server_address: tuple[str, int],
        store: SyncStore,
        *,
        start_verifier_thread: bool = False,
    ) -> None:
        self.store = store
        self.queries = TrainingQueryService(store)
        self.agent_analytics = AgentAnalyticsService(store, self.queries)
        self.tokens = TokenManager(store)
        self.notifier = WorkoutNotificationService(store)
        self._stop_event = threading.Event()
        self._verifier_thread: Optional[threading.Thread] = None
        super().__init__(server_address, SyncRequestHandler)
        if start_verifier_thread and store.config.verify_interval_seconds > 0:
            self._verifier_thread = threading.Thread(
                target=self._periodic_verify_loop,
                name="toastlift-integrity-verifier",
                daemon=True,
            )
            self._verifier_thread.start()
        if start_verifier_thread:
            self.notifier.start()

    def _periodic_verify_loop(self) -> None:
        interval = max(60, int(self.store.config.verify_interval_seconds))
        while not self._stop_event.wait(interval):
            try:
                self.store.verify_backups(actor="scheduled-verifier")
            except Exception as exc:
                sys.stderr.write(f"[toastlift-sync] periodic integrity check error: {exc}\n")

    def shutdown(self) -> None:
        self._stop_event.set()
        self.notifier.stop()
        super().shutdown()


class SyncRequestHandler(BaseHTTPRequestHandler):
    server: ToastLiftSyncServer

    def log_message(self, format: str, *args: Any) -> None:
        # Never log Authorization headers, tokens, or export payloads.
        sys.stderr.write(f"[toastlift-sync] {self.address_string()} {self.command} {urlparse(self.path).path}\n")

    def _send_json(self, status: int, body: dict[str, Any], extra_headers: Optional[dict[str, str]] = None) -> None:
        raw = (json.dumps(body, indent=2) + "\n").encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(raw)))
        self.send_header("Cache-Control", "no-store")
        if extra_headers:
            for k, v in extra_headers.items():
                self.send_header(k, v)
        self.end_headers()
        self.wfile.write(raw)

    def _send_bytes(
        self,
        status: int,
        data: bytes,
        content_type: str,
        extra_headers: Optional[dict[str, str]] = None,
    ) -> None:
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(data)))
        self.send_header("Cache-Control", "no-store")
        if extra_headers:
            for k, v in extra_headers.items():
                self.send_header(k, v)
        self.end_headers()
        self.wfile.write(data)

    def _require_auth(self, *allowed_scopes: str) -> Optional[AuthPrincipal]:
        principal = self.server.tokens.authenticate(
            self.headers.get("Authorization"),
            tailscale_user_header=self.headers.get("Tailscale-User-Login"),
        )
        if principal is None:
            self._send_json(
                HTTPStatus.UNAUTHORIZED,
                {"error": "unauthorized", "message": "Valid Bearer token required."},
            )
            return None
        if allowed_scopes and not any(principal.has_scope(s) for s in allowed_scopes):
            self._send_json(
                HTTPStatus.FORBIDDEN,
                {
                    "error": "forbidden",
                    "message": f"Token lacks required scope ({' or '.join(allowed_scopes)}).",
                },
            )
            return None
        return principal

    def _read_body(self) -> bytes:
        raw_len = self.headers.get("Content-Length")
        if raw_len is None:
            raise ValidationError("Content-Length header is required.")
        try:
            length = int(raw_len)
        except ValueError as exc:
            raise ValidationError("Invalid Content-Length header.") from exc
        if length <= 0:
            raise ValidationError("Request body is empty.")
        if length > MAX_HTTP_BODY_BYTES:
            raise ValidationError(f"Request body exceeds maximum size ({MAX_HTTP_BODY_BYTES} bytes).")
        return self.rfile.read(length)

    def _handle_errors(self, fn: Any) -> None:
        try:
            fn()
        except ValidationError as exc:
            self._send_json(HTTPStatus.BAD_REQUEST, {"error": "validation_error", "message": str(exc)})
        except SnapshotNotFoundError as exc:
            self._send_json(HTTPStatus.NOT_FOUND, {"error": "not_found", "message": str(exc)})
        except IntegrityError as exc:
            self._send_json(HTTPStatus.INTERNAL_SERVER_ERROR, {"error": "integrity_error", "message": str(exc)})
        except StoreError as exc:
            self._send_json(HTTPStatus.CONFLICT, {"error": "store_error", "message": str(exc)})
        except ValueError as exc:
            self._send_json(HTTPStatus.BAD_REQUEST, {"error": "bad_request", "message": str(exc)})
        except Exception:
            self._send_json(
                HTTPStatus.INTERNAL_SERVER_ERROR,
                {"error": "internal_error", "message": "Unexpected host error."},
            )

    def do_GET(self) -> None:
        self._handle_errors(self._dispatch_get)

    def do_PUT(self) -> None:
        self._handle_errors(self._dispatch_put)

    def do_POST(self) -> None:
        self._handle_errors(self._dispatch_post)

    def do_DELETE(self) -> None:
        self._handle_errors(self._dispatch_delete)

    def _dispatch_get(self) -> None:
        parsed = urlparse(self.path)
        path = parsed.path.rstrip("/") or "/"
        params = parse_qs(parsed.query)

        if path == "/v1/health":
            self._send_json(HTTPStatus.OK, {"status": "ok", "service": "toastlift-sync-host"})
            return

        if path == "/v1/sync-ping":
            if self._require_auth("upload", "analytics_read", "backup_admin") is None:
                return
            live = self.server.store.get_live_workout()
            self._send_json(
                HTTPStatus.OK,
                {
                    "ok": True,
                    "service": "toastlift-sync-host",
                    "server_time_utc": datetime.now(timezone.utc).isoformat().replace("+00:00", "Z"),
                    "live_workout_active": live is not None,
                },
            )
            return

        if path == "/v1/live-workout":
            if self._require_auth("analytics_read") is None:
                return
            if _query_bool(params, "include_context"):
                res = self.server.agent_analytics.get_live_workout(
                    detail=_query_str(params, "detail") or "standard",
                    tz_name=_query_str(params, "tz") or "UTC",
                    device_id=_query_str(params, "device_id"),
                )
            else:
                live = self.server.store.get_live_workout(device_id=_query_str(params, "device_id"))
                res = {"active": True, **live} if live is not None else {"active": False}
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/agent/workout-context":
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.agent_analytics.get_workout_context(
                workout=_query_str(params, "workout") or "latest",
                detail=_query_str(params, "detail") or "standard",
                tz_name=_query_str(params, "tz") or "UTC",
                version=_query_int(params, "version"),
            )
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/agent/live-workout":
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.agent_analytics.get_live_workout(
                detail=_query_str(params, "detail") or "standard",
                tz_name=_query_str(params, "tz") or "UTC",
                device_id=_query_str(params, "device_id"),
            )
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/agent/exercise-progress":
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.agent_analytics.get_exercise_progress(
                exercise_id=_query_int(params, "exercise_id"),
                exercise_name=_query_str(params, "exercise_name"),
                weeks=_query_int(params, "weeks"),
                limit=_query_int(params, "limit") or 12,
                detail=_query_str(params, "detail") or "standard",
                tz_name=_query_str(params, "tz") or "UTC",
                version=_query_int(params, "version"),
            )
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/agent/training-summary":
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.agent_analytics.get_training_summary(
                weeks=_query_int(params, "weeks") if "weeks" in params else 4,
                from_date=_query_str(params, "from"),
                to_date=_query_str(params, "to"),
                focus_key=_query_str(params, "focus_key"),
                location_mode_id=_query_int(params, "location_mode_id"),
                detail=_query_str(params, "detail") or "standard",
                tz_name=_query_str(params, "tz") or "UTC",
                version=_query_int(params, "version"),
            )
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/agent/muscle-volume":
            if self._require_auth("analytics_read") is None:
                return
            inc_live = True if "include_live" not in params else _query_bool(params, "include_live")
            res = self.server.agent_analytics.get_muscle_volume(
                weeks=_query_int(params, "weeks") if "weeks" in params else 1,
                from_date=_query_str(params, "from"),
                to_date=_query_str(params, "to"),
                include_live=inc_live,
                detail=_query_str(params, "detail") or "standard",
                tz_name=_query_str(params, "tz") or "UTC",
                version=_query_int(params, "version"),
            )
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/agent/compare-workouts":
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.agent_analytics.compare_workouts(
                workout_a=_query_str(params, "workout_a") or "latest",
                workout_b=_query_str(params, "workout_b") or "previous_similar",
                detail=_query_str(params, "detail") or "standard",
                tz_name=_query_str(params, "tz") or "UTC",
                version=_query_int(params, "version"),
            )
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/agent/query":
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.agent_analytics.query_training_data(
                mode=_query_str(params, "mode") or "sessions",
                weeks=_query_int(params, "weeks") if "weeks" in params else 8,
                from_date=_query_str(params, "from"),
                to_date=_query_str(params, "to"),
                exercise_id=_query_int(params, "exercise_id"),
                exercise_name=_query_str(params, "exercise_name"),
                muscle_group=_query_str(params, "muscle_group"),
                focus_key=_query_str(params, "focus_key"),
                location_mode_id=_query_int(params, "location_mode_id"),
                min_rir=_query_int(params, "min_rir"),
                max_rir=_query_int(params, "max_rir"),
                limit=_query_int(params, "limit") or 25,
                detail=_query_str(params, "detail") or "standard",
                tz_name=_query_str(params, "tz") or "UTC",
                version=_query_int(params, "version"),
            )
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/agent/sync-status":
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.agent_analytics.get_sync_status(
                tz_name=_query_str(params, "tz") or "UTC",
            )
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/snapshots":
            if self._require_auth("analytics_read", "backup_admin") is None:
                return
            snaps = self.server.store.list_snapshots(include_deleted=_query_bool(params, "include_deleted"))
            self._send_json(HTTPStatus.OK, {"snapshots": snaps})
            return

        if path == "/v1/snapshots/latest":
            if self._require_auth("analytics_read", "backup_admin") is None:
                return
            self._send_json(HTTPStatus.OK, self.server.store.get_snapshot_metadata(None))
            return

        m = re.fullmatch(r"/v1/snapshots/(\d+)", path)
        if m:
            if self._require_auth("analytics_read", "backup_admin") is None:
                return
            self._send_json(HTTPStatus.OK, self.server.store.get_snapshot_metadata(int(m.group(1))))
            return

        if path == "/v1/summary":
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.queries.get_summary(
                version=_query_int(params, "version"),
                weeks=_query_int(params, "weeks"),
                from_date=_query_str(params, "from"),
                to_date=_query_str(params, "to"),
                tz_name=_query_str(params, "tz") or "UTC",
                location_mode_id=_query_int(params, "location_mode_id"),
                template_id=_query_str(params, "template_id"),
                focus_key=_query_str(params, "focus_key"),
            )
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/sessions":
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.queries.list_sessions(
                version=_query_int(params, "version"),
                from_date=_query_str(params, "from"),
                to_date=_query_str(params, "to"),
                tz_name=_query_str(params, "tz") or "UTC",
                location_mode_id=_query_int(params, "location_mode_id"),
                template_id=_query_str(params, "template_id"),
                focus_key=_query_str(params, "focus_key"),
                exercise_id=_query_int(params, "exercise_id"),
                limit=_query_int(params, "limit") or 50,
                offset=_query_int(params, "offset") or 0,
            )
            self._send_json(HTTPStatus.OK, res)
            return

        m = re.fullmatch(r"/v1/sessions/(\d+)", path)
        if m:
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.queries.get_session_detail(
                int(m.group(1)),
                version=_query_int(params, "version"),
            )
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/exercises":
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.queries.list_exercises(
                version=_query_int(params, "version"),
                from_date=_query_str(params, "from"),
                to_date=_query_str(params, "to"),
                tz_name=_query_str(params, "tz") or "UTC",
                location_mode_id=_query_int(params, "location_mode_id"),
                template_id=_query_str(params, "template_id"),
                focus_key=_query_str(params, "focus_key"),
            )
            self._send_json(HTTPStatus.OK, res)
            return

        m = re.fullmatch(r"/v1/exercises/(\d+)/trends", path)
        if m:
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.queries.get_exercise_trends(
                int(m.group(1)),
                version=_query_int(params, "version"),
                from_date=_query_str(params, "from"),
                to_date=_query_str(params, "to"),
                tz_name=_query_str(params, "tz") or "UTC",
                location_mode_id=_query_int(params, "location_mode_id"),
                template_id=_query_str(params, "template_id"),
                focus_key=_query_str(params, "focus_key"),
            )
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/templates":
            if self._require_auth("analytics_read") is None:
                return
            res = self.server.queries.list_templates(version=_query_int(params, "version"))
            self._send_json(HTTPStatus.OK, res)
            return

        if path == "/v1/events":
            if self._require_auth("analytics_read", "backup_admin") is None:
                return
            events = self.server.store.list_events(limit=_query_int(params, "limit") or 50)
            self._send_json(HTTPStatus.OK, {"events": events})
            return

        if path == "/v1/backups":
            if self._require_auth("backup_admin") is None:
                return
            status = self.server.store.get_status()
            status["backups"] = self.server.store.list_snapshots()
            self._send_json(HTTPStatus.OK, status)
            return

        m = re.fullmatch(r"/v1/backups/(\d+)/download", path)
        if m:
            principal = self._require_auth("backup_admin")
            if principal is None:
                return
            raw_bytes, snap = self.server.store.download_backup_bytes(
                int(m.group(1)),
                actor=f"token:{principal.label}",
            )
            self._send_bytes(
                HTTPStatus.OK,
                raw_bytes,
                "application/json; charset=utf-8",
                extra_headers={
                    "X-ToastLift-Snapshot-Version": str(snap["snapshot_version"]),
                    "X-ToastLift-Payload-Sha256": snap["payload_sha256"],
                    "Content-Disposition": f'attachment; filename="toastlift-backup-v{snap["snapshot_version"]}.json"',
                },
            )
            return

        self._send_json(HTTPStatus.NOT_FOUND, {"error": "not_found", "message": f"Unknown route: {path}"})

    def _dispatch_put(self) -> None:
        parsed = urlparse(self.path)
        path = parsed.path.rstrip("/") or "/"
        params = parse_qs(parsed.query)

        if path == "/v1/snapshot":
            principal = self._require_auth("upload")
            if principal is None:
                return
            body = self._read_body()
            source_device = (
                self.headers.get("X-ToastLift-Device-Id")
                or _query_str(params, "source_device")
                or principal.device_id
                or principal.label
            )
            raw_rev = self.headers.get("X-ToastLift-Source-Revision") or _query_str(params, "source_revision")
            source_revision = None
            if raw_rev is not None and raw_rev.strip():
                try:
                    source_revision = int(raw_rev.strip())
                except ValueError as exc:
                    raise ValidationError("X-ToastLift-Source-Revision must be an integer.") from exc
            event_type = (
                self.headers.get("X-ToastLift-Event-Type")
                or _query_str(params, "event_type")
                or "snapshot_upload"
            )
            res = self.server.store.ingest_bytes(
                body,
                source_device=source_device,
                source_revision=source_revision,
                event_type=event_type,
                content_encoding=self.headers.get("Content-Encoding", ""),
                actor=f"token:{principal.label}",
            )
            if res.snapshot_version is not None:
                try:
                    self.server.notifier.on_snapshot_ingested(res.snapshot_version)
                except Exception as exc:
                    sys.stderr.write(f"[toastlift-sync] notifier enqueue error: {exc}\n")
            http_status = HTTPStatus.OK if res.disposition == "deduplicated" else HTTPStatus.CREATED
            self._send_json(http_status, res.to_dict())
            return

        if path == "/v1/live-workout":
            principal = self._require_auth("upload")
            if principal is None:
                return
            body = self._read_body()
            device_id = (
                self.headers.get("X-ToastLift-Device-Id")
                or _query_str(params, "device_id")
                or principal.device_id
                or principal.label
            )
            raw_seq = (
                self.headers.get("X-ToastLift-Client-Sequence")
                or _query_str(params, "client_sequence")
            )
            client_seq = None
            if raw_seq is not None and raw_seq.strip():
                try:
                    client_seq = int(raw_seq.strip())
                except ValueError as exc:
                    raise ValidationError("X-ToastLift-Client-Sequence must be an integer.") from exc
            res = self.server.store.upsert_live_workout(
                body,
                device_id=device_id,
                client_sequence=client_seq,
                content_encoding=self.headers.get("Content-Encoding", ""),
                actor=f"token:{principal.label}",
            )
            self._send_json(HTTPStatus.OK, res)
            return

        self._send_json(HTTPStatus.NOT_FOUND, {"error": "not_found", "message": f"Unknown route: {path}"})

    def _dispatch_post(self) -> None:
        parsed = urlparse(self.path)
        path = parsed.path.rstrip("/") or "/"
        params = parse_qs(parsed.query)

        if path == "/v1/backups/verify":
            principal = self._require_auth("backup_admin")
            if principal is None:
                return
            report = self.server.store.verify_backups(
                version=_query_int(params, "version"),
                actor=f"token:{principal.label}",
            )
            self._send_json(HTTPStatus.OK if report["ok"] else HTTPStatus.CONFLICT, report)
            return

        if path == "/v1/backups/prune":
            principal = self._require_auth("backup_admin")
            if principal is None:
                return
            report = self.server.store.prune_backups(
                actor=f"token:{principal.label}",
                dry_run=_query_bool(params, "dry_run"),
            )
            self._send_json(HTTPStatus.OK, report)
            return

        if path == "/v1/backups/rebuild":
            principal = self._require_auth("backup_admin")
            if principal is None:
                return
            report = self.server.store.rebuild_derived_views(actor=f"token:{principal.label}")
            self._send_json(HTTPStatus.OK, report)
            return

        self._send_json(HTTPStatus.NOT_FOUND, {"error": "not_found", "message": f"Unknown route: {path}"})

    def _dispatch_delete(self) -> None:
        parsed = urlparse(self.path)
        path = parsed.path.rstrip("/") or "/"
        params = parse_qs(parsed.query)

        if path == "/v1/live-workout":
            principal = self._require_auth("upload")
            if principal is None:
                return
            device_id = (
                self.headers.get("X-ToastLift-Device-Id")
                or _query_str(params, "device_id")
                or principal.device_id
                or principal.label
            )
            session_id = (
                self.headers.get("X-ToastLift-Session-Id")
                or _query_str(params, "session_id")
            )
            raw_seq = (
                self.headers.get("X-ToastLift-Client-Sequence")
                or _query_str(params, "client_sequence")
            )
            client_seq = None
            if raw_seq is not None and raw_seq.strip():
                try:
                    client_seq = int(raw_seq.strip())
                except ValueError as exc:
                    raise ValidationError("X-ToastLift-Client-Sequence must be an integer.") from exc
            reason = _query_str(params, "reason") or "abandoned"
            res = self.server.store.clear_live_workout(
                device_id=device_id,
                session_id=session_id,
                client_sequence=client_seq,
                reason=reason,
                actor=f"token:{principal.label}",
            )
            self._send_json(HTTPStatus.OK, res)
            return

        m = re.fullmatch(r"/v1/backups/(\d+)", path)
        if m:
            principal = self._require_auth("backup_admin")
            if principal is None:
                return
            report = self.server.store.delete_backup(
                int(m.group(1)),
                allow_delete_latest=_query_bool(params, "allow_delete_latest"),
                actor=f"token:{principal.label}",
            )
            self._send_json(HTTPStatus.OK, report)
            return

        self._send_json(HTTPStatus.NOT_FOUND, {"error": "not_found", "message": f"Unknown route: {path}"})


def create_server(
    config: SyncHostConfig,
    *,
    start_verifier_thread: bool = True,
) -> ToastLiftSyncServer:
    store = SyncStore(config)
    return ToastLiftSyncServer(
        (config.host, config.port),
        store,
        start_verifier_thread=start_verifier_thread,
    )
