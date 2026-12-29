"""CLI for ToastLift host data layer and automated versioned backups."""

from __future__ import annotations

import argparse
import json
import os
from pathlib import Path
import signal
import sys
import threading
from typing import Any, Optional

from .analytics import TrainingQueryService
from .auth import TokenManager
from .config import SyncHostConfig
from .crypto import atomic_write_bytes
from .mcp_server import run_mcp_stdio
from .server import create_server
from .sns_notifier import SnsPublishError, WorkoutNotificationService
from .store import IntegrityError, SnapshotNotFoundError, StoreError, SyncStore
from .validation import ValidationError


def _print_json(data: Any) -> None:
    print(json.dumps(data, indent=2))


def _build_config(args: argparse.Namespace) -> SyncHostConfig:
    return SyncHostConfig.from_env(
        state_dir=getattr(args, "state_dir", None),
        key_file=getattr(args, "key_file", None),
        mirror_dir=getattr(args, "mirror_dir", None),
        catalog_db_path=getattr(args, "catalog_db", None),
        host=getattr(args, "host", None),
        port=getattr(args, "port", None),
    )


def _cmd_init(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    tokens = TokenManager(store)
    token_files = tokens.ensure_default_tokens()
    _print_json(
        {
            "ok": True,
            "state_dir": str(config.state_dir),
            "db_path": str(config.db_path),
            "key_file": str(config.key_file),
            "encryption_key_id": store.key_material.key_id,
            "mirror_dir": str(config.mirror_dir) if config.mirror_dir else None,
            "token_files": token_files,
        }
    )
    return 0


def _cmd_mcp(args: argparse.Namespace) -> int:
    cfg = _build_config(args)
    return run_mcp_stdio(cfg, default_tz=getattr(args, "tz", None))


def _cmd_serve(args: argparse.Namespace) -> int:
    config = _build_config(args)
    server = create_server(config, start_verifier_thread=not args.no_periodic_verify)
    TokenManager(server.store).ensure_default_tokens()

    shutdown_started = threading.Event()

    def _handle_signal(signum: int, _frame: Any) -> None:
        if shutdown_started.is_set():
            return
        shutdown_started.set()
        sys.stderr.write(f"[toastlift-sync] received signal {signum}, shutting down...\n")
        threading.Thread(target=server.shutdown, name="toastlift-sync-shutdown", daemon=True).start()

    signal.signal(signal.SIGINT, _handle_signal)
    signal.signal(signal.SIGTERM, _handle_signal)

    actual_host, actual_port = server.server_address
    sys.stderr.write(
        f"[toastlift-sync] listening on http://{actual_host}:{actual_port} "
        f"(state={config.state_dir}, mirror={config.mirror_dir or 'none'})\n"
    )
    try:
        server.serve_forever()
    finally:
        server.server_close()
    return 0


def _cmd_import(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    res = store.ingest_file(
        args.export_path,
        source_device=args.device,
        source_revision=args.source_revision,
        event_type=args.event_type,
        actor="cli",
        auto_prune=not args.no_prune,
    )
    _print_json(res.to_dict())
    return 0


def _cmd_status(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    status = store.get_status()
    _print_json(status)
    return 0


def _cmd_notify_status(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    notifier = WorkoutNotificationService(store)
    _print_json(notifier.get_status(limit=args.limit))
    return 0


def _cmd_notify_test(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    notifier = WorkoutNotificationService(store)
    _print_json(notifier.send_test_notification())
    return 0


def _cmd_snapshots(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    _print_json({"snapshots": store.list_snapshots(include_deleted=args.include_deleted)})
    return 0


def _cmd_summary(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    queries = TrainingQueryService(store)
    _print_json(
        queries.get_summary(
            version=args.version,
            weeks=args.weeks,
            from_date=args.from_date,
            to_date=args.to_date,
            tz_name=args.tz,
            location_mode_id=args.location_mode_id,
            template_id=args.template_id,
            focus_key=args.focus_key,
        )
    )
    return 0


def _cmd_sessions(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    queries = TrainingQueryService(store)
    _print_json(
        queries.list_sessions(
            version=args.version,
            from_date=args.from_date,
            to_date=args.to_date,
            tz_name=args.tz,
            location_mode_id=args.location_mode_id,
            template_id=args.template_id,
            focus_key=args.focus_key,
            exercise_id=args.exercise_id,
            limit=args.limit,
            offset=args.offset,
        )
    )
    return 0


def _cmd_session(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    queries = TrainingQueryService(store)
    _print_json(queries.get_session_detail(args.workout_id, version=args.version))
    return 0


def _cmd_exercises(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    queries = TrainingQueryService(store)
    _print_json(
        queries.list_exercises(
            version=args.version,
            from_date=args.from_date,
            to_date=args.to_date,
            tz_name=args.tz,
            location_mode_id=args.location_mode_id,
            template_id=args.template_id,
            focus_key=args.focus_key,
        )
    )
    return 0


def _cmd_trends(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    queries = TrainingQueryService(store)
    _print_json(
        queries.get_exercise_trends(
            args.exercise_id,
            version=args.version,
            from_date=args.from_date,
            to_date=args.to_date,
            tz_name=args.tz,
            location_mode_id=args.location_mode_id,
            template_id=args.template_id,
            focus_key=args.focus_key,
        )
    )
    return 0


def _cmd_templates(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    queries = TrainingQueryService(store)
    _print_json(queries.list_templates(version=args.version))
    return 0


def _cmd_events(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    _print_json({"events": store.list_events(limit=args.limit)})
    return 0


def _cmd_audit(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    _print_json({"audit": store.list_audit_log(limit=args.limit)})
    return 0


def _cmd_verify(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    report = store.verify_backups(version=args.version, actor="cli")
    _print_json(report)
    return 0 if report["ok"] else 2


def _cmd_download(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    raw_bytes, snap = store.download_backup_bytes(args.version, actor="cli")
    out_path = Path(args.output).expanduser()
    atomic_write_bytes(out_path, raw_bytes, mode=0o600)
    _print_json(
        {
            "ok": True,
            "snapshot_version": snap["snapshot_version"],
            "exported_at_utc": snap["exported_at_utc"],
            "payload_sha256": snap["payload_sha256"],
            "output_path": str(out_path),
            "bytes": len(raw_bytes),
            "counts": snap["counts"],
        }
    )
    return 0


def _cmd_delete(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    report = store.delete_backup(
        args.version,
        allow_delete_latest=args.allow_delete_latest,
        actor="cli",
    )
    _print_json(report)
    return 0


def _cmd_protect(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    snap = store.set_protected(args.version, not args.unprotect, actor="cli")
    _print_json(snap)
    return 0


def _cmd_prune(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    report = store.prune_backups(actor="cli", dry_run=args.dry_run)
    _print_json(report)
    return 0


def _cmd_rebuild(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    report = store.rebuild_derived_views(actor="cli")
    _print_json(report)
    return 0


def _cmd_recover_mirror(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    report = store.recover_from_mirror(args.source_mirror, actor="cli")
    _print_json(report)
    return 0


def _cmd_token(args: argparse.Namespace) -> int:
    config = _build_config(args)
    store = SyncStore(config)
    tm = TokenManager(store)
    if args.token_action == "list":
        _print_json({"tokens": tm.list_tokens()})
        return 0
    if args.token_action == "create":
        out_file = Path(args.output_file).expanduser() if args.output_file else None
        created = tm.create_token(
            label=args.label,
            scopes=args.scopes,
            device_id=args.device_id,
            write_to_file=out_file,
        )
        if not args.print_token:
            created = {k: v for k, v in created.items() if k != "token"}
        _print_json(created)
        return 0
    if args.token_action == "revoke":
        revoked = tm.revoke_token(args.token_id)
        _print_json({"token_id": args.token_id, "revoked": revoked})
        return 0 if revoked else 1
    return 1


def build_parser() -> argparse.ArgumentParser:
    parser = argparse.ArgumentParser(
        prog="toastlift-sync",
        description="ToastLift Option 1 host data layer and automated versioned backups.",
    )
    parser.add_argument("--state-dir", help="Host state directory (default: ~/.local/state/toastlift-sync)")
    parser.add_argument("--key-file", help="AES-256-GCM master key file (default: ~/.config/toastlift-sync/master.key)")
    parser.add_argument("--mirror-dir", help="Optional independent encrypted mirror directory")
    parser.add_argument("--catalog-db", help="Optional read-only exercise catalog SQLite path")

    sub = parser.add_subparsers(dest="command", required=True)

    p_init = sub.add_parser("init", help="Initialize host data directory, encryption key, and scoped tokens")
    p_init.set_defaults(func=_cmd_init)

    p_serve = sub.add_parser("serve", help="Run the authenticated host HTTP service")
    p_serve.add_argument("--host", help="Bind host (default: 127.0.0.1)")
    p_serve.add_argument("--port", type=int, help="Bind port (default: 8390)")
    p_serve.add_argument("--no-periodic-verify", action="store_true", help="Disable background verification thread")
    p_serve.set_defaults(func=_cmd_serve)

    p_mcp = sub.add_parser("mcp", help="Run the read-only ToastLift Analytics MCP server over stdio")
    p_mcp.add_argument("--host", help="Sync host address (default: 127.0.0.1)")
    p_mcp.add_argument("--port", type=int, help="Sync host port (default: 8390)")
    p_mcp.add_argument("--tz", help="Default IANA timezone (or TOASTLIFT_DEFAULT_TZ)")
    p_mcp.set_defaults(func=_cmd_mcp)

    p_imp = sub.add_parser("import", help="Validate, encrypt, store, and index a local ToastLift export")
    p_imp.add_argument("export_path", help="Path to ToastLift personal-data export (.json or .json.gz)")
    p_imp.add_argument("--device", default="manual-import", help="Source device identifier")
    p_imp.add_argument("--source-revision", type=int, help="Optional monotonic per-device source revision")
    p_imp.add_argument("--event-type", default="manual_import", help="Host event type")
    p_imp.add_argument("--no-prune", action="store_true", help="Skip automatic retention pruning after import")
    p_imp.set_defaults(func=_cmd_import)

    p_status = sub.add_parser("status", help="Show host status, latest snapshot, retention, and integrity health")
    p_status.set_defaults(func=_cmd_status)

    p_snaps = sub.add_parser("snapshots", help="List retained snapshots")
    p_snaps.add_argument("--include-deleted", action="store_true")
    p_snaps.set_defaults(func=_cmd_snapshots)

    def _add_query_filters(p: argparse.ArgumentParser) -> None:
        p.add_argument("--version", type=int, help="Pin query to a specific snapshot_version")
        p.add_argument("--from", dest="from_date", help="Start date YYYY-MM-DD")
        p.add_argument("--to", dest="to_date", help="End date YYYY-MM-DD")
        p.add_argument("--tz", default="UTC", help="IANA timezone (default: UTC)")
        p.add_argument("--location-mode-id", type=int)
        p.add_argument("--template-id")
        p.add_argument("--focus-key")

    p_sum = sub.add_parser("summary", help="Query training summary and weekly breakdown")
    _add_query_filters(p_sum)
    p_sum.add_argument("--weeks", type=int, help="Number of Monday-based weeks (e.g. 4 or 12)")
    p_sum.set_defaults(func=_cmd_summary)

    p_sess = sub.add_parser("sessions", help="List completed workout sessions")
    _add_query_filters(p_sess)
    p_sess.add_argument("--exercise-id", type=int)
    p_sess.add_argument("--limit", type=int, default=50)
    p_sess.add_argument("--offset", type=int, default=0)
    p_sess.set_defaults(func=_cmd_sessions)

    p_detail = sub.add_parser("session", help="Inspect one completed workout session")
    p_detail.add_argument("workout_id", type=int)
    p_detail.add_argument("--version", type=int)
    p_detail.set_defaults(func=_cmd_session)

    p_ex = sub.add_parser("exercises", help="Query exercise summary table")
    _add_query_filters(p_ex)
    p_ex.set_defaults(func=_cmd_exercises)

    p_tr = sub.add_parser("trends", help="Query exercise progression series")
    p_tr.add_argument("exercise_id", type=int)
    _add_query_filters(p_tr)
    p_tr.set_defaults(func=_cmd_trends)

    p_tpl = sub.add_parser("templates", help="Query exercise templates and workout templates")
    p_tpl.add_argument("--version", type=int)
    p_tpl.set_defaults(func=_cmd_templates)

    p_ev = sub.add_parser("events", help="List committed host events")
    p_ev.add_argument("--limit", type=int, default=50)
    p_ev.set_defaults(func=_cmd_events)

    p_aud = sub.add_parser("audit", help="List secret-free audit log entries")
    p_aud.add_argument("--limit", type=int, default=50)
    p_aud.set_defaults(func=_cmd_audit)

    p_ver = sub.add_parser("verify", help="Verify backup integrity (crypto, checksums, schema, derived DB, mirror)")
    p_ver.add_argument("--version", type=int, help="Verify a single snapshot version (default: all retained)")
    p_ver.set_defaults(func=_cmd_verify)

    p_dl = sub.add_parser("download", help="Decrypt and export a retained backup to a 0600 JSON file")
    p_dl.add_argument("--version", type=int, help="Snapshot version to download (default: latest)")
    p_dl.add_argument("--output", "-o", required=True, help="Output JSON file path")
    p_dl.set_defaults(func=_cmd_download)

    p_del = sub.add_parser("delete", help="Explicitly delete a retained backup")
    p_del.add_argument("version", type=int)
    p_del.add_argument("--allow-delete-latest", action="store_true")
    p_del.set_defaults(func=_cmd_delete)

    p_prot = sub.add_parser("protect", help="Protect or unprotect a snapshot from automatic retention pruning")
    p_prot.add_argument("version", type=int)
    p_prot.add_argument("--unprotect", action="store_true")
    p_prot.set_defaults(func=_cmd_protect)

    p_prune = sub.add_parser("prune", help="Run bounded retention pruning")
    p_prune.add_argument("--dry-run", action="store_true")
    p_prune.set_defaults(func=_cmd_prune)

    p_reb = sub.add_parser("rebuild", help="Rebuild derived query tables strictly from preserved encrypted backups")
    p_reb.set_defaults(func=_cmd_rebuild)

    p_rec = sub.add_parser("recover-mirror", help="Recover primary store from an independent encrypted mirror directory")
    p_rec.add_argument("source_mirror", help="Path to mirror directory containing encrypted blobs and sidecars")
    p_rec.set_defaults(func=_cmd_recover_mirror)

    p_tok = sub.add_parser("token", help="Manage scoped bearer tokens")
    tok_sub = p_tok.add_subparsers(dest="token_action", required=True)
    tok_list = tok_sub.add_parser("list", help="List active and revoked tokens (metadata only)")
    tok_list.set_defaults(func=_cmd_token)

    tok_create = tok_sub.add_parser("create", help="Create a new scoped bearer token")
    tok_create.add_argument("--label", required=True)
    tok_create.add_argument("--scopes", nargs="+", required=True, help="upload analytics_read backup_admin or all")
    tok_create.add_argument("--device-id")
    tok_create.add_argument("--output-file", help="Write raw token to 0600 file")
    tok_create.add_argument("--print-token", action="store_true", help="Include raw token in stdout JSON")
    tok_create.set_defaults(func=_cmd_token)

    tok_rev = tok_sub.add_parser("revoke", help="Revoke a token by token_id")
    tok_rev.add_argument("token_id")
    tok_rev.set_defaults(func=_cmd_token)

    p_ns = sub.add_parser("notify-status", help="Show AWS SNS delayed workout notifier status and queue")
    p_ns.add_argument("--limit", type=int, default=10)
    p_ns.set_defaults(func=_cmd_notify_status)

    p_nt = sub.add_parser("notify-test", help="Send a test AWS SNS trigger email immediately")
    p_nt.set_defaults(func=_cmd_notify_test)

    return parser


def main(argv: Optional[list[str]] = None) -> int:
    parser = build_parser()
    args = parser.parse_args(argv)
    try:
        return int(args.func(args))
    except (ValidationError, SnapshotNotFoundError, IntegrityError, StoreError, SnsPublishError, FileNotFoundError, ValueError) as exc:
        print(json.dumps({"error": type(exc).__name__, "message": str(exc)}, indent=2), file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
