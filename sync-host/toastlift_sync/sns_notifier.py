"""Delayed AWS SNS workout-completion trigger publisher (pure stdlib HTTPS SigV4, no SMTP)."""

from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
import hashlib
import hmac
import os
from pathlib import Path
import re
import sys
import threading
from typing import Any, Callable, Optional
from urllib.error import HTTPError, URLError
from urllib.parse import quote, urlencode, urlparse
from urllib.request import Request, urlopen
import xml.etree.ElementTree as ET

from .store import SyncStore
from .validation import parse_utc_timestamp


HIGH_WATER_META_KEY = "notify_high_water_workout_id"
MAX_PUBLISH_ATTEMPTS = 5
SNS_SUBJECT_MAX_LEN = 100

NOTIFIER_SCHEMA_SQL = """
CREATE TABLE IF NOT EXISTS workout_completion_notifications (
    performed_workout_id INTEGER PRIMARY KEY,
    workout_title TEXT,
    completed_at_utc TEXT NOT NULL,
    scheduled_send_at_utc TEXT NOT NULL,
    status TEXT NOT NULL,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_retry_at_utc TEXT,
    last_error TEXT,
    sns_message_id TEXT,
    created_at_utc TEXT NOT NULL,
    sent_at_utc TEXT
);
CREATE INDEX IF NOT EXISTS idx_workout_notifications_status_due
    ON workout_completion_notifications (status, scheduled_send_at_utc);
"""


def _utc_now() -> datetime:
    return datetime.now(timezone.utc)


def _fmt_utc(dt: datetime) -> str:
    return dt.astimezone(timezone.utc).isoformat().replace("+00:00", "Z")


def _parse_bool(raw: Optional[str], default: bool = False) -> bool:
    if raw is None:
        return default
    return raw.strip().lower() in ("1", "true", "yes", "on")


def _parse_env_file(path: Path) -> dict[str, str]:
    values: dict[str, str] = {}
    if not path.is_file():
        return values
    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        key = k.strip()
        val = v.strip()
        if len(val) >= 2 and val[0] == val[-1] and val[0] in ("\"", "\x27"):
            val = val[1:-1]
        if key:
            values[key] = val
    return values


def _sanitize_sns_subject(prefix: str, workout_id: int, title: Optional[str]) -> str:
    clean_prefix = re.sub(r"[\r\n\t]+", " ", (prefix or "[ToastLift] Workout Completed").strip())
    clean_title = re.sub(r"[\r\n\t]+", " ", (title or "").strip())
    # AWS SNS email subjects must be <= 100 printable ASCII characters.
    base = f"{clean_prefix} #{workout_id}"
    full = f"{base} - {clean_title}" if clean_title else base
    ascii_only = full.encode("ascii", errors="ignore").decode("ascii")
    ascii_only = re.sub(r"\s+", " ", ascii_only).strip()
    if not ascii_only:
        ascii_only = f"ToastLift Workout Completed #{workout_id}"
    if len(ascii_only) <= SNS_SUBJECT_MAX_LEN:
        return ascii_only
    return ascii_only[: SNS_SUBJECT_MAX_LEN - 3].rstrip() + "..."


def _hmac_sha256(key: bytes, msg: str) -> bytes:
    return hmac.new(key, msg.encode("utf-8"), hashlib.sha256).digest()


def sign_aws_v4_post(
    *,
    service: str,
    region: str,
    endpoint_url: str,
    body_bytes: bytes,
    content_type: str,
    access_key_id: str,
    secret_access_key: str,
    now_utc: Optional[datetime] = None,
) -> dict[str, str]:
    """Compute AWS Signature Version 4 headers for an HTTP POST request."""
    dt = (now_utc or _utc_now()).astimezone(timezone.utc)
    amz_date = dt.strftime("%Y%m%dT%H%M%SZ")
    date_stamp = dt.strftime("%Y%m%d")

    parsed = urlparse(endpoint_url)
    host = parsed.netloc
    canonical_uri = quote(parsed.path or "/", safe="/~")
    canonical_querystring = parsed.query or ""

    payload_hash = hashlib.sha256(body_bytes).hexdigest()
    canonical_headers = (
        f"content-type:{content_type}\n"
        f"host:{host}\n"
        f"x-amz-date:{amz_date}\n"
    )
    signed_headers = "content-type;host;x-amz-date"
    canonical_request = "\n".join(
        [
            "POST",
            canonical_uri,
            canonical_querystring,
            canonical_headers,
            signed_headers,
            payload_hash,
        ]
    )

    algorithm = "AWS4-HMAC-SHA256"
    credential_scope = f"{date_stamp}/{region}/{service}/aws4_request"
    string_to_sign = "\n".join(
        [
            algorithm,
            amz_date,
            credential_scope,
            hashlib.sha256(canonical_request.encode("utf-8")).hexdigest(),
        ]
    )

    k_date = _hmac_sha256(("AWS4" + secret_access_key).encode("utf-8"), date_stamp)
    k_region = _hmac_sha256(k_date, region)
    k_service = _hmac_sha256(k_region, service)
    k_signing = _hmac_sha256(k_service, "aws4_request")
    signature = hmac.new(k_signing, string_to_sign.encode("utf-8"), hashlib.sha256).hexdigest()

    authorization = (
        f"{algorithm} Credential={access_key_id}/{credential_scope}, "
        f"SignedHeaders={signed_headers}, Signature={signature}"
    )
    return {
        "Content-Type": content_type,
        "Host": host,
        "X-Amz-Date": amz_date,
        "Authorization": authorization,
    }


class SnsPublishError(RuntimeError):
    def __init__(self, message: str, *, retryable: bool = True, status_code: Optional[int] = None) -> None:
        super().__init__(message)
        self.retryable = retryable
        self.status_code = status_code


@dataclass(frozen=True)
class NotifyConfig:
    enabled: bool = False
    aws_region: str = "us-east-1"
    sns_topic_arn: str = ""
    aws_access_key_id: str = ""
    aws_secret_access_key: str = ""
    delay_minutes: int = 12
    max_age_minutes: int = 180
    subject_prefix: str = "[ToastLift] Workout Completed"
    endpoint_url: Optional[str] = None
    env_file: Optional[Path] = None

    @property
    def is_configured(self) -> bool:
        return bool(
            self.enabled
            and self.aws_region
            and self.sns_topic_arn
            and self.aws_access_key_id
            and self.aws_secret_access_key
        )

    @property
    def resolved_endpoint_url(self) -> str:
        if self.endpoint_url:
            return self.endpoint_url
        return f"https://sns.{self.aws_region}.amazonaws.com/"

    @classmethod
    def from_env(cls, config_dir: Optional[Path] = None) -> "NotifyConfig":
        raw_env_file = os.environ.get("TOASTLIFT_NOTIFY_ENV_FILE", "").strip()
        if raw_env_file:
            env_path = Path(raw_env_file).expanduser()
        elif config_dir is not None:
            env_path = config_dir / "notify.env"
        else:
            env_path = Path.home() / ".config" / "toastlift-sync" / "notify.env"

        file_vals = _parse_env_file(env_path)

        def _get(name: str, default: str = "") -> str:
            if name in os.environ and os.environ[name].strip():
                return os.environ[name].strip()
            return file_vals.get(name, default).strip()

        delay_raw = _get("TOASTLIFT_NOTIFY_DELAY_MINUTES", "12")
        max_age_raw = _get("TOASTLIFT_NOTIFY_MAX_AGE_MINUTES", "180")
        endpoint = _get("TOASTLIFT_NOTIFY_ENDPOINT_URL", "") or None

        return cls(
            enabled=_parse_bool(_get("TOASTLIFT_NOTIFY_ENABLED", "false"), default=False),
            aws_region=_get("TOASTLIFT_NOTIFY_AWS_REGION", "us-east-1") or "us-east-1",
            sns_topic_arn=_get("TOASTLIFT_NOTIFY_SNS_TOPIC_ARN", ""),
            aws_access_key_id=_get("TOASTLIFT_NOTIFY_AWS_ACCESS_KEY_ID", ""),
            aws_secret_access_key=_get("TOASTLIFT_NOTIFY_AWS_SECRET_ACCESS_KEY", ""),
            delay_minutes=max(0, int(delay_raw)),
            max_age_minutes=max(1, int(max_age_raw)),
            subject_prefix=_get("TOASTLIFT_NOTIFY_SUBJECT_PREFIX", "[ToastLift] Workout Completed"),
            endpoint_url=endpoint,
            env_file=env_path if env_path.is_file() else None,
        )


class SnsClient:
    """Minimal HTTPS AWS SNS Publish client using pure Python stdlib."""

    def __init__(self, config: NotifyConfig, *, timeout_seconds: float = 15.0) -> None:
        self.config = config
        self.timeout_seconds = timeout_seconds

    def publish(self, *, subject: str, message: str, now_utc: Optional[datetime] = None) -> str:
        if not self.config.is_configured:
            raise SnsPublishError("SNS notification client is not configured.", retryable=False)

        form_params = {
            "Action": "Publish",
            "Version": "2010-03-31",
            "TopicArn": self.config.sns_topic_arn,
            "Subject": subject[:SNS_SUBJECT_MAX_LEN],
            "Message": message,
        }
        body_bytes = urlencode(form_params).encode("utf-8")
        content_type = "application/x-www-form-urlencoded; charset=utf-8"
        url = self.config.resolved_endpoint_url
        headers = sign_aws_v4_post(
            service="sns",
            region=self.config.aws_region,
            endpoint_url=url,
            body_bytes=body_bytes,
            content_type=content_type,
            access_key_id=self.config.aws_access_key_id,
            secret_access_key=self.config.aws_secret_access_key,
            now_utc=now_utc,
        )
        req = Request(url=url, data=body_bytes, headers=headers, method="POST")
        try:
            with urlopen(req, timeout=self.timeout_seconds) as resp:
                resp_body = resp.read().decode("utf-8", errors="replace")
        except HTTPError as exc:
            err_body = ""
            try:
                err_body = exc.read().decode("utf-8", errors="replace")[:400]
            except Exception:
                pass
            retryable = exc.code >= 500 or exc.code == 429
            raise SnsPublishError(
                f"SNS HTTP {exc.code}: {err_body or exc.reason}",
                retryable=retryable,
                status_code=exc.code,
            ) from exc
        except URLError as exc:
            raise SnsPublishError(f"SNS network error: {exc.reason}", retryable=True) from exc
        except OSError as exc:
            raise SnsPublishError(f"SNS I/O error: {exc}", retryable=True) from exc

        try:
            root = ET.fromstring(resp_body)
            for elem in root.iter():
                if elem.tag.endswith("MessageId") and elem.text:
                    return elem.text.strip()
        except ET.ParseError:
            pass
        return "published"


class WorkoutNotificationService:
    """Persistent delayed queue that fires an AWS SNS trigger after new workouts complete."""

    def __init__(
        self,
        store: SyncStore,
        *,
        notify_config: Optional[NotifyConfig] = None,
        publisher: Optional[Callable[[str, str], str]] = None,
        poll_interval_seconds: float = 15.0,
    ) -> None:
        self.store = store
        self.config = notify_config or NotifyConfig.from_env(store.config.key_file.parent)
        self._client = SnsClient(self.config)
        self._publisher = publisher or (lambda subj, msg: self._client.publish(subject=subj, message=msg))
        self.poll_interval_seconds = max(1.0, float(poll_interval_seconds))
        self._wake_event = threading.Event()
        self._stop_event = threading.Event()
        self._thread: Optional[threading.Thread] = None
        self._lock = threading.Lock()
        self._ensure_schema_and_baseline()

    def _ensure_schema_and_baseline(self) -> None:
        conn = self.store.connect()
        try:
            conn.executescript(NOTIFIER_SCHEMA_SQL)
            existing = conn.execute(
                "SELECT value FROM store_meta WHERE key = ?",
                (HIGH_WATER_META_KEY,),
            ).fetchone()
            if existing is None:
                latest_snap = conn.execute(
                    "SELECT MAX(snapshot_version) AS ver FROM snapshots"
                ).fetchone()
                max_wid = 0
                if latest_snap and latest_snap["ver"] is not None:
                    row = conn.execute(
                        "SELECT COALESCE(MAX(performed_workout_id), 0) AS max_id FROM snapshot_workouts WHERE snapshot_version = ?",
                        (int(latest_snap["ver"]),),
                    ).fetchone()
                    if row is not None:
                        max_wid = int(row["max_id"])
                conn.execute(
                    "INSERT INTO store_meta(key, value) VALUES (?, ?)",
                    (HIGH_WATER_META_KEY, str(max_wid)),
                )
            conn.commit()
        finally:
            conn.close()

    def start(self) -> None:
        if not self.config.is_configured:
            return
        if self._thread is not None and self._thread.is_alive():
            return
        self._stop_event.clear()
        self._thread = threading.Thread(
            target=self._run_loop,
            name="toastlift-sns-notifier",
            daemon=True,
        )
        self._thread.start()

    def stop(self) -> None:
        self._stop_event.set()
        self._wake_event.set()

    def _run_loop(self) -> None:
        while not self._stop_event.is_set():
            try:
                self.process_due()
            except Exception as exc:
                sys.stderr.write(f"[toastlift-sync] sns notifier error: {exc}\n")
            self._wake_event.wait(self.poll_interval_seconds)
            self._wake_event.clear()

    def on_snapshot_ingested(
        self,
        snapshot_version: int,
        *,
        now_utc: Optional[datetime] = None,
    ) -> list[dict[str, Any]]:
        """Enqueue notifications for any newly completed workouts in snapshot_version."""
        now = (now_utc or _utc_now()).astimezone(timezone.utc)
        now_iso = _fmt_utc(now)
        enqueued: list[dict[str, Any]] = []
        with self._lock:
            conn = self.store.connect()
            try:
                conn.executescript(NOTIFIER_SCHEMA_SQL)
                hw_row = conn.execute(
                    "SELECT value FROM store_meta WHERE key = ?",
                    (HIGH_WATER_META_KEY,),
                ).fetchone()
                high_water = int(hw_row["value"]) if hw_row is not None else 0

                rows = conn.execute(
                    """
                    SELECT performed_workout_id, title, completed_at_utc
                    FROM snapshot_workouts
                    WHERE snapshot_version = ? AND performed_workout_id > ?
                    ORDER BY performed_workout_id ASC
                    """,
                    (int(snapshot_version), high_water),
                ).fetchall()

                if not rows:
                    return []

                new_high_water = max(high_water, max(int(r["performed_workout_id"]) for r in rows))
                conn.execute(
                    "INSERT INTO store_meta(key, value) VALUES (?, ?) "
                    "ON CONFLICT(key) DO UPDATE SET value = excluded.value",
                    (HIGH_WATER_META_KEY, str(new_high_water)),
                )

                for r in rows:
                    wid = int(r["performed_workout_id"])
                    title = r["title"] or "Workout"
                    completed_str = r["completed_at_utc"]
                    if not completed_str:
                        continue
                    parsed_ts = parse_utc_timestamp(completed_str)
                    if parsed_ts is not None:
                        completed_dt = datetime.fromtimestamp(parsed_ts[1] / 1_000_000.0, tz=timezone.utc)
                    else:
                        completed_dt = now

                    elapsed_sec = max(0.0, (now - completed_dt).total_seconds())
                    max_age_sec = self.config.max_age_minutes * 60.0
                    if elapsed_sec > max_age_sec:
                        status = "skipped_stale"
                        scheduled_dt = now
                    else:
                        status = "pending"
                        target_dt = completed_dt + timedelta(minutes=self.config.delay_minutes)
                        scheduled_dt = target_dt if target_dt > now else now

                    scheduled_iso = _fmt_utc(scheduled_dt)
                    cur = conn.execute(
                        """
                        INSERT OR IGNORE INTO workout_completion_notifications (
                            performed_workout_id,
                            workout_title,
                            completed_at_utc,
                            scheduled_send_at_utc,
                            status,
                            attempts,
                            created_at_utc
                        ) VALUES (?, ?, ?, ?, ?, 0, ?)
                        """,
                        (wid, title, completed_str, scheduled_iso, status, now_iso),
                    )
                    if cur.rowcount > 0:
                        enqueued.append(
                            {
                                "workout_id": wid,
                                "title": title,
                                "status": status,
                                "scheduled_send_at_utc": scheduled_iso,
                            }
                        )
                conn.commit()
            finally:
                conn.close()

        if any(item["status"] == "pending" for item in enqueued):
            self._wake_event.set()
        return enqueued

    def process_due(self, *, now_utc: Optional[datetime] = None) -> list[dict[str, Any]]:
        """Publish any pending notifications whose scheduled send time has arrived."""
        if not self.config.is_configured:
            return []
        now = (now_utc or _utc_now()).astimezone(timezone.utc)
        now_iso = _fmt_utc(now)
        processed: list[dict[str, Any]] = []

        with self._lock:
            conn = self.store.connect()
            try:
                due_rows = conn.execute(
                    """
                    SELECT performed_workout_id, workout_title, completed_at_utc,
                           scheduled_send_at_utc, attempts
                    FROM workout_completion_notifications
                    WHERE status = \x27pending\x27
                      AND COALESCE(next_retry_at_utc, scheduled_send_at_utc) <= ?
                    ORDER BY performed_workout_id ASC
                    """,
                    (now_iso,),
                ).fetchall()
            finally:
                conn.close()

            for row in due_rows:
                wid = int(row["performed_workout_id"])
                title = row["workout_title"] or "Workout"
                completed_str = row["completed_at_utc"]
                attempts = int(row["attempts"]) + 1
                subject = _sanitize_sns_subject(self.config.subject_prefix, wid, title)
                body = (
                    "ToastLift workout completed.\n"
                    f"workout_id: {wid}\n"
                    f"title: {title}\n"
                    f"completed_at_utc: {completed_str}\n\n"
                    f"Gemini Agent: call get_workout_context(workout=\"{wid}\", detail=\"standard\") "
                    "on Toastlift Analytics and post the post-workout breakdown in chat.\n"
                )
                try:
                    msg_id = self._publisher(subject, body)
                    conn = self.store.connect()
                    try:
                        conn.execute(
                            """
                            UPDATE workout_completion_notifications
                            SET status = \x27sent\x27,
                                attempts = ?,
                                sns_message_id = ?,
                                sent_at_utc = ?,
                                last_error = NULL,
                                next_retry_at_utc = NULL
                            WHERE performed_workout_id = ?
                            """,
                            (attempts, msg_id, now_iso, wid),
                        )
                        conn.commit()
                    finally:
                        conn.close()
                    sys.stderr.write(
                        f"[toastlift-sync] sns notification sent workout_id={wid} message_id={msg_id}\n"
                    )
                    processed.append({"workout_id": wid, "status": "sent", "sns_message_id": msg_id})
                except Exception as exc:
                    retryable = getattr(exc, "retryable", True)
                    err_text = str(exc)[:500]
                    if retryable and attempts < MAX_PUBLISH_ATTEMPTS:
                        backoff_sec = 30 * (2 ** (attempts - 1))
                        next_retry_iso = _fmt_utc(now + timedelta(seconds=backoff_sec))
                        new_status = "pending"
                    else:
                        next_retry_iso = None
                        new_status = "failed"
                    conn = self.store.connect()
                    try:
                        conn.execute(
                            """
                            UPDATE workout_completion_notifications
                            SET status = ?,
                                attempts = ?,
                                next_retry_at_utc = ?,
                                last_error = ?
                            WHERE performed_workout_id = ?
                            """,
                            (new_status, attempts, next_retry_iso, err_text, wid),
                        )
                        conn.commit()
                    finally:
                        conn.close()
                    sys.stderr.write(
                        f"[toastlift-sync] sns notification {new_status} workout_id={wid} attempt={attempts}: {err_text}\n"
                    )
                    processed.append({"workout_id": wid, "status": new_status, "error": err_text})
        return processed

    def send_test_notification(self) -> dict[str, Any]:
        """Send an immediate test notification through SNS to verify wiring."""
        now_iso = _fmt_utc(_utc_now())
        subject = f"{self.config.subject_prefix} - Test"[:SNS_SUBJECT_MAX_LEN]
        message = (
            "ToastLift AWS SNS trigger test.\n"
            f"sent_at_utc: {now_iso}\n"
            "If you received this email from no-reply@sns.amazonaws.com, "
            "your delayed workout trigger pipeline is working.\n"
        )
        msg_id = self._publisher(subject, message)
        return {
            "ok": True,
            "aws_region": self.config.aws_region,
            "sns_message_id": msg_id,
            "sent_at_utc": now_iso,
        }

    def get_status(self, *, limit: int = 10) -> dict[str, Any]:
        conn = self.store.connect()
        try:
            conn.executescript(NOTIFIER_SCHEMA_SQL)
            hw_row = conn.execute(
                "SELECT value FROM store_meta WHERE key = ?",
                (HIGH_WATER_META_KEY,),
            ).fetchone()
            recent = conn.execute(
                """
                SELECT performed_workout_id, workout_title, completed_at_utc,
                       scheduled_send_at_utc, status, attempts, sns_message_id,
                       sent_at_utc, last_error
                FROM workout_completion_notifications
                ORDER BY performed_workout_id DESC
                LIMIT ?
                """,
                (max(1, int(limit)),),
            ).fetchall()
        finally:
            conn.close()
        return {
            "enabled": self.config.enabled,
            "configured": self.config.is_configured,
            "aws_region": self.config.aws_region,
            "delay_minutes": self.config.delay_minutes,
            "max_age_minutes": self.config.max_age_minutes,
            "subject_prefix": self.config.subject_prefix,
            "env_file_loaded": self.config.env_file is not None,
            "high_water_workout_id": int(hw_row["value"]) if hw_row is not None else 0,
            "recent": [dict(r) for r in recent],
        }
