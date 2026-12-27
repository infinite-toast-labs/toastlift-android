"""Host data layer and automated versioned encrypted backup store."""

from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
import gzip
import json
import os
from pathlib import Path
import sqlite3
import threading
from typing import Any, Optional
import uuid

from .config import RetentionPolicy, SyncHostConfig
from .crypto import (
    CryptoError,
    KeyMaterial,
    atomic_write_bytes,
    decrypt_blob,
    encrypt_blob,
    ensure_owner_dir,
    load_or_create_key,
    sha256_bytes,
    sha256_file,
)
from .validation import (
    ValidatedExport,
    ValidationError,
    parse_utc_timestamp,
    validate_export_bytes,
    validate_live_workout_bytes,
)


STORE_SCHEMA_VERSION = 1


class StoreError(Exception):
    """Base error for host data layer operations."""


class SnapshotNotFoundError(StoreError):
    """Raised when a requested snapshot version does not exist."""


class IntegrityError(StoreError):
    """Raised when a backup fails cryptographic, checksum, or schema verification."""


@dataclass(frozen=True)
class IngestResult:
    snapshot_version: int
    disposition: str  # promoted_latest | deduplicated | stored_historical_older | stored_historical_stale_revision | stored_historical_ambiguous_date
    is_latest: bool
    latest_snapshot_version: Optional[int]
    payload_sha256: str
    exported_at_utc: Optional[str]
    received_at_utc: str
    event_id: Optional[str]
    completed_workouts_count: int
    completed_sets_count: int
    pruned_versions: tuple[int, ...] = ()

    def to_dict(self) -> dict[str, Any]:
        return {
            "snapshot_version": self.snapshot_version,
            "disposition": self.disposition,
            "is_latest": self.is_latest,
            "latest_snapshot_version": self.latest_snapshot_version,
            "payload_sha256": self.payload_sha256,
            "exported_at_utc": self.exported_at_utc,
            "received_at_utc": self.received_at_utc,
            "event_id": self.event_id,
            "completed_workouts_count": self.completed_workouts_count,
            "completed_sets_count": self.completed_sets_count,
            "pruned_versions": list(self.pruned_versions),
        }


def _utc_now_iso() -> str:
    return datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")


def _parse_iso_dt(value: Optional[str]) -> Optional[datetime]:
    parsed = parse_utc_timestamp(value)
    if parsed is None:
        return None
    norm, _ = parsed
    return datetime.fromisoformat(norm.replace("Z", "+00:00"))


def _json_dumps(obj: Any) -> str:
    return json.dumps(obj, separators=(",", ":"), sort_keys=True)


SCHEMA_SQL = """
PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS store_meta (
    key TEXT PRIMARY KEY,
    value TEXT
);

CREATE TABLE IF NOT EXISTS snapshots (
    snapshot_version INTEGER PRIMARY KEY AUTOINCREMENT,
    source_device TEXT NOT NULL,
    source_revision INTEGER,
    event_type TEXT NOT NULL,
    exported_at_utc TEXT,
    exported_at_epoch_us INTEGER,
    exported_at_ambiguous INTEGER NOT NULL DEFAULT 0,
    received_at_utc TEXT NOT NULL,
    schema_version INTEGER NOT NULL,
    backup_kind TEXT NOT NULL,
    app_version_name TEXT,
    app_version_code INTEGER,
    payload_sha256 TEXT NOT NULL,
    compressed_sha256 TEXT NOT NULL,
    encrypted_sha256 TEXT NOT NULL,
    raw_bytes INTEGER NOT NULL,
    compressed_bytes INTEGER NOT NULL,
    encrypted_bytes INTEGER NOT NULL,
    blob_relpath TEXT NOT NULL,
    key_id TEXT NOT NULL,
    disposition TEXT NOT NULL,
    protected INTEGER NOT NULL DEFAULT 0,
    completed_workouts_count INTEGER NOT NULL DEFAULT 0,
    completed_sets_count INTEGER NOT NULL DEFAULT 0,
    total_sets_count INTEGER NOT NULL DEFAULT 0,
    custom_exercises_count INTEGER NOT NULL DEFAULT 0,
    workout_templates_count INTEGER NOT NULL DEFAULT 0,
    exercise_templates_count INTEGER NOT NULL DEFAULT 0,
    mirror_synced_at_utc TEXT,
    deleted_at_utc TEXT
);

CREATE INDEX IF NOT EXISTS idx_snapshots_payload_sha256
    ON snapshots(payload_sha256) WHERE deleted_at_utc IS NULL;
CREATE INDEX IF NOT EXISTS idx_snapshots_device_rev
    ON snapshots(source_device, source_revision) WHERE deleted_at_utc IS NULL;

CREATE TABLE IF NOT EXISTS snapshot_profiles (
    snapshot_version INTEGER PRIMARY KEY REFERENCES snapshots(snapshot_version) ON DELETE CASCADE,
    goal_primary TEXT,
    experience_level TEXT,
    default_duration_minutes INTEGER,
    weekly_frequency_target INTEGER,
    preferred_split_program_id INTEGER,
    preferred_split_program_name TEXT,
    units TEXT,
    active_location_mode_id INTEGER,
    active_location_mode_key TEXT,
    active_location_mode_name TEXT,
    preferred_workout_style TEXT,
    next_focus TEXT,
    created_at_utc TEXT,
    updated_at_utc TEXT,
    raw_json TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS snapshot_locations (
    snapshot_version INTEGER NOT NULL REFERENCES snapshots(snapshot_version) ON DELETE CASCADE,
    location_mode_id INTEGER NOT NULL,
    location_key TEXT,
    display_name TEXT,
    is_default INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (snapshot_version, location_mode_id)
);

CREATE TABLE IF NOT EXISTS snapshot_custom_exercises (
    snapshot_version INTEGER NOT NULL REFERENCES snapshots(snapshot_version) ON DELETE CASCADE,
    exercise_id INTEGER NOT NULL,
    name TEXT NOT NULL,
    slug TEXT,
    target_muscle_group TEXT,
    body_region TEXT,
    primary_equipment TEXT,
    secondary_equipment TEXT,
    work_units_json TEXT,
    raw_json TEXT NOT NULL,
    PRIMARY KEY (snapshot_version, exercise_id)
);

CREATE TABLE IF NOT EXISTS snapshot_workouts (
    snapshot_version INTEGER NOT NULL REFERENCES snapshots(snapshot_version) ON DELETE CASCADE,
    performed_workout_id INTEGER NOT NULL,
    title TEXT NOT NULL,
    origin_type TEXT,
    location_mode_id INTEGER,
    location_mode_key TEXT,
    location_mode_name TEXT,
    focus_key TEXT,
    started_at_utc TEXT NOT NULL,
    started_at_epoch_us INTEGER,
    completed_at_utc TEXT NOT NULL,
    completed_at_epoch_us INTEGER,
    actual_duration_seconds INTEGER NOT NULL DEFAULT 0,
    exercise_count INTEGER NOT NULL DEFAULT 0,
    completed_sets_count INTEGER NOT NULL DEFAULT 0,
    total_sets_count INTEGER NOT NULL DEFAULT 0,
    template_id TEXT,
    template_name TEXT,
    template_revision INTEGER,
    template_scope TEXT,
    template_focus TEXT,
    template_load_unit TEXT,
    PRIMARY KEY (snapshot_version, performed_workout_id)
);

CREATE INDEX IF NOT EXISTS idx_snapshot_workouts_ver_completed
    ON snapshot_workouts(snapshot_version, completed_at_epoch_us DESC);
CREATE INDEX IF NOT EXISTS idx_snapshot_workouts_ver_started
    ON snapshot_workouts(snapshot_version, started_at_utc);

CREATE TABLE IF NOT EXISTS snapshot_workout_exercises (
    snapshot_version INTEGER NOT NULL REFERENCES snapshots(snapshot_version) ON DELETE CASCADE,
    performed_workout_id INTEGER NOT NULL,
    performed_exercise_id INTEGER NOT NULL,
    sort_order INTEGER NOT NULL,
    exercise_id INTEGER NOT NULL,
    exercise_name TEXT NOT NULL,
    last_set_reps_in_reserve INTEGER,
    last_set_rpe REAL,
    intensity_category TEXT NOT NULL DEFAULT 'STANDARD',
    completed_sets_count INTEGER NOT NULL DEFAULT 0,
    total_sets_count INTEGER NOT NULL DEFAULT 0,
    PRIMARY KEY (snapshot_version, performed_workout_id, performed_exercise_id)
);

CREATE INDEX IF NOT EXISTS idx_snapshot_we_ver_ex
    ON snapshot_workout_exercises(snapshot_version, exercise_id);

CREATE TABLE IF NOT EXISTS snapshot_workout_sets (
    snapshot_version INTEGER NOT NULL REFERENCES snapshots(snapshot_version) ON DELETE CASCADE,
    performed_workout_id INTEGER NOT NULL,
    performed_exercise_id INTEGER NOT NULL,
    set_number INTEGER NOT NULL,
    performed_set_id INTEGER,
    exercise_id INTEGER NOT NULL,
    target_reps TEXT,
    recommended_reps INTEGER,
    recommended_weight_value REAL,
    actual_reps INTEGER,
    weight_value REAL,
    is_completed INTEGER NOT NULL DEFAULT 0,
    recommendation_source TEXT,
    recommendation_confidence REAL,
    completed_at_utc TEXT,
    work_unit_values_json TEXT,
    set_rir INTEGER CHECK(set_rir BETWEEN 0 AND 5),
    PRIMARY KEY (snapshot_version, performed_workout_id, performed_exercise_id, set_number)
);

CREATE INDEX IF NOT EXISTS idx_snapshot_sets_ver_ex
    ON snapshot_workout_sets(snapshot_version, exercise_id);

CREATE TABLE IF NOT EXISTS snapshot_workout_templates (
    snapshot_version INTEGER NOT NULL REFERENCES snapshots(snapshot_version) ON DELETE CASCADE,
    template_id INTEGER NOT NULL,
    name TEXT NOT NULL,
    focus_key TEXT,
    location_mode_id INTEGER,
    location_mode_key TEXT,
    location_mode_name TEXT,
    estimated_minutes INTEGER,
    exercise_count INTEGER NOT NULL DEFAULT 0,
    raw_json TEXT NOT NULL,
    PRIMARY KEY (snapshot_version, template_id)
);

CREATE TABLE IF NOT EXISTS snapshot_exercise_templates (
    snapshot_version INTEGER NOT NULL REFERENCES snapshots(snapshot_version) ON DELETE CASCADE,
    scope_key TEXT NOT NULL,
    template_id TEXT NOT NULL,
    name TEXT NOT NULL,
    revision INTEGER NOT NULL DEFAULT 1,
    is_archived INTEGER NOT NULL DEFAULT 0,
    is_shared_default INTEGER NOT NULL DEFAULT 0,
    assigned_days_json TEXT NOT NULL DEFAULT '[]',
    exercise_ids_json TEXT NOT NULL,
    revisions_json TEXT NOT NULL DEFAULT '[]',
    PRIMARY KEY (snapshot_version, scope_key, template_id)
);

CREATE TABLE IF NOT EXISTS snapshot_template_sessions (
    snapshot_version INTEGER NOT NULL REFERENCES snapshots(snapshot_version) ON DELETE CASCADE,
    started_at_utc TEXT NOT NULL,
    template_id TEXT NOT NULL,
    template_name TEXT NOT NULL,
    revision INTEGER NOT NULL,
    scope_key TEXT NOT NULL,
    focus_key TEXT NOT NULL,
    load_unit TEXT,
    saved_ids_json TEXT NOT NULL,
    started_ids_json TEXT NOT NULL,
    PRIMARY KEY (snapshot_version, started_at_utc)
);

CREATE TABLE IF NOT EXISTS host_events (
    event_id TEXT PRIMARY KEY,
    snapshot_version INTEGER,
    event_type TEXT NOT NULL,
    source_device TEXT NOT NULL,
    disposition TEXT NOT NULL,
    details_json TEXT NOT NULL DEFAULT '{}',
    created_at_utc TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_host_events_created
    ON host_events(created_at_utc DESC);

CREATE TABLE IF NOT EXISTS audit_log (
    audit_id INTEGER PRIMARY KEY AUTOINCREMENT,
    actor TEXT NOT NULL,
    action TEXT NOT NULL,
    target TEXT,
    snapshot_version INTEGER,
    outcome TEXT NOT NULL,
    detail TEXT,
    created_at_utc TEXT NOT NULL
);

CREATE TABLE IF NOT EXISTS api_tokens (
    token_id TEXT PRIMARY KEY,
    label TEXT NOT NULL,
    scopes TEXT NOT NULL,
    token_salt TEXT NOT NULL,
    token_hash TEXT NOT NULL,
    device_id TEXT,
    created_at_utc TEXT NOT NULL,
    last_used_at_utc TEXT,
    revoked_at_utc TEXT
);

CREATE TABLE IF NOT EXISTS live_workouts (
    device_id TEXT PRIMARY KEY,
    session_id TEXT NOT NULL,
    client_sequence INTEGER NOT NULL DEFAULT 0,
    state TEXT NOT NULL DEFAULT 'active',
    updated_at_utc TEXT NOT NULL,
    received_at_utc TEXT NOT NULL,
    expires_at_utc TEXT NOT NULL,
    payload_json TEXT
);
"""


class SyncStore:
    """Thread-safe host data layer and versioned encrypted backup store."""

    def __init__(self, config: SyncHostConfig) -> None:
        self.config = config
        self._lock = threading.RLock()
        ensure_owner_dir(config.state_dir)
        ensure_owner_dir(config.blobs_dir)
        if config.mirror_dir is not None:
            ensure_owner_dir(config.mirror_dir)
            ensure_owner_dir(config.mirror_dir / "blobs")
        self.key_material: KeyMaterial = load_or_create_key(config.key_file)
        self._init_db()

    def connect(self) -> sqlite3.Connection:
        conn = sqlite3.connect(str(self.config.db_path), timeout=30.0, isolation_level=None)
        conn.row_factory = sqlite3.Row
        conn.execute("PRAGMA journal_mode = WAL")
        conn.execute("PRAGMA synchronous = FULL")
        conn.execute("PRAGMA foreign_keys = ON")
        conn.execute("PRAGMA busy_timeout = 5000")
        return conn

    def _init_db(self) -> None:
        with self._lock:
            conn = self.connect()
            try:
                conn.executescript(SCHEMA_SQL)
                columns = {row[1] for row in conn.execute("PRAGMA table_info(snapshot_workout_sets)")}
                if "set_rir" not in columns:
                    conn.execute("ALTER TABLE snapshot_workout_sets ADD COLUMN set_rir INTEGER CHECK(set_rir BETWEEN 0 AND 5)")
                conn.execute(
                    "INSERT OR IGNORE INTO store_meta(key, value) VALUES ('schema_version', ?)",
                    (str(STORE_SCHEMA_VERSION),),
                )
                conn.execute(
                    "INSERT OR IGNORE INTO store_meta(key, value) VALUES ('latest_snapshot_version', NULL)"
                )
            finally:
                conn.close()
            try:
                os.chmod(self.config.db_path, 0o600)
            except OSError:
                pass

    def _get_meta(self, conn: sqlite3.Connection, key: str) -> Optional[str]:
        row = conn.execute("SELECT value FROM store_meta WHERE key = ?", (key,)).fetchone()
        return row["value"] if row is not None else None

    def _set_meta(self, conn: sqlite3.Connection, key: str, value: Optional[str]) -> None:
        conn.execute(
            "INSERT INTO store_meta(key, value) VALUES (?, ?) "
            "ON CONFLICT(key) DO UPDATE SET value = excluded.value",
            (key, value),
        )

    def _get_latest_version_locked(self, conn: sqlite3.Connection) -> Optional[int]:
        raw = self._get_meta(conn, "latest_snapshot_version")
        return int(raw) if raw is not None and raw != "" else None

    def _log_audit(
        self,
        conn: sqlite3.Connection,
        actor: str,
        action: str,
        outcome: str,
        target: Optional[str] = None,
        snapshot_version: Optional[int] = None,
        detail: Optional[str] = None,
    ) -> None:
        conn.execute(
            """
            INSERT INTO audit_log(actor, action, target, snapshot_version, outcome, detail, created_at_utc)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """,
            (actor, action, target, snapshot_version, outcome, detail, _utc_now_iso()),
        )

    def _record_event(
        self,
        conn: sqlite3.Connection,
        snapshot_version: Optional[int],
        event_type: str,
        source_device: str,
        disposition: str,
        details: dict[str, Any],
    ) -> str:
        event_id = f"evt_{uuid.uuid4().hex[:16]}"
        conn.execute(
            """
            INSERT INTO host_events(event_id, snapshot_version, event_type, source_device, disposition, details_json, created_at_utc)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            """,
            (
                event_id,
                snapshot_version,
                event_type,
                source_device,
                disposition,
                _json_dumps(details),
                _utc_now_iso(),
            ),
        )
        return event_id

    def _allocate_next_version(self, conn: sqlite3.Connection) -> int:
        row = conn.execute(
            "SELECT COALESCE(MAX(snapshot_version), 0) AS max_ver FROM snapshots"
        ).fetchone()
        seq_row = conn.execute(
            "SELECT seq FROM sqlite_sequence WHERE name = 'snapshots'"
        ).fetchone()
        max_ver = int(row["max_ver"]) if row else 0
        seq_ver = int(seq_row["seq"]) if seq_row else 0
        return max(max_ver, seq_ver) + 1

    def _decide_disposition(
        self,
        conn: sqlite3.Connection,
        validated: ValidatedExport,
        source_device: str,
        source_revision: Optional[int],
    ) -> tuple[str, bool]:
        """Return (disposition, should_promote_latest) without overwriting newer data."""
        latest_ver = self._get_latest_version_locked(conn)

        # Enforce monotonic per-device source_revision if provided.
        if source_revision is not None:
            dev_row = conn.execute(
                """
                SELECT MAX(source_revision) AS max_rev
                FROM snapshots
                WHERE source_device = ? AND deleted_at_utc IS NULL AND source_revision IS NOT NULL
                """,
                (source_device,),
            ).fetchone()
            max_rev = dev_row["max_rev"] if dev_row else None
            if max_rev is not None and source_revision <= int(max_rev):
                return "stored_historical_stale_revision", False

        if latest_ver is None:
            return "promoted_latest", True

        latest_row = conn.execute(
            """
            SELECT snapshot_version, exported_at_epoch_us, exported_at_ambiguous,
                   source_device, source_revision
            FROM snapshots
            WHERE snapshot_version = ? AND deleted_at_utc IS NULL
            """,
            (latest_ver,),
        ).fetchone()
        if latest_row is None:
            return "promoted_latest", True

        if validated.exported_at_ambiguous or validated.exported_at_epoch_us is None:
            return "stored_historical_ambiguous_date", False

        latest_ambiguous = bool(latest_row["exported_at_ambiguous"])
        latest_epoch = latest_row["exported_at_epoch_us"]
        if latest_ambiguous or latest_epoch is None:
            return "promoted_latest", True

        if validated.exported_at_epoch_us > int(latest_epoch):
            return "promoted_latest", True

        if validated.exported_at_epoch_us < int(latest_epoch):
            return "stored_historical_older", False

        # Equal timestamp with different content: only promote if strictly higher revision on same device.
        if (
            source_revision is not None
            and latest_row["source_device"] == source_device
            and latest_row["source_revision"] is not None
            and source_revision > int(latest_row["source_revision"])
        ):
            return "promoted_latest", True

        return "stored_historical_ambiguous_date", False

    def _populate_derived_tables(
        self,
        conn: sqlite3.Connection,
        snapshot_version: int,
        payload: dict[str, Any],
    ) -> None:
        personal = payload["personal_data"]
        metadata = payload.get("metadata") if isinstance(payload.get("metadata"), dict) else {}

        # 1. Profile
        profile = personal["profile"]
        conn.execute(
            """
            INSERT INTO snapshot_profiles(
                snapshot_version, goal_primary, experience_level, default_duration_minutes,
                weekly_frequency_target, preferred_split_program_id, preferred_split_program_name,
                units, active_location_mode_id, active_location_mode_key, active_location_mode_name,
                preferred_workout_style, next_focus, created_at_utc, updated_at_utc, raw_json
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """,
            (
                snapshot_version,
                profile.get("goal_primary"),
                profile.get("experience_level"),
                profile.get("default_duration_minutes"),
                profile.get("weekly_frequency_target"),
                profile.get("preferred_split_program_id"),
                profile.get("preferred_split_program_name"),
                profile.get("units"),
                profile.get("active_location_mode_id"),
                profile.get("active_location_mode_key"),
                profile.get("active_location_mode_name"),
                profile.get("preferred_workout_style"),
                profile.get("next_focus"),
                profile.get("created_at_utc"),
                profile.get("updated_at_utc"),
                _json_dumps(profile),
            ),
        )

        # 2. Locations (from system_references, profile, and workouts)
        locations: dict[int, tuple[Optional[str], Optional[str], int]] = {}
        sys_refs = metadata.get("system_references") if isinstance(metadata.get("system_references"), dict) else {}
        for loc in sys_refs.get("location_modes") or []:
            if isinstance(loc, dict) and isinstance(loc.get("location_mode_id"), int):
                locations[loc["location_mode_id"]] = (
                    loc.get("name"),
                    loc.get("display_name"),
                    1 if loc.get("is_default") else 0,
                )
        if isinstance(profile.get("active_location_mode_id"), int):
            loc_id = profile["active_location_mode_id"]
            if loc_id not in locations:
                locations[loc_id] = (
                    profile.get("active_location_mode_key"),
                    profile.get("active_location_mode_name"),
                    0,
                )
        for workout in personal.get("completed_workouts") or []:
            loc_id = workout.get("location_mode_id")
            if isinstance(loc_id, int) and loc_id not in locations:
                locations[loc_id] = (
                    workout.get("location_mode_key"),
                    workout.get("location_mode_name"),
                    0,
                )
        for loc_id, (loc_key, disp_name, is_def) in locations.items():
            conn.execute(
                """
                INSERT INTO snapshot_locations(snapshot_version, location_mode_id, location_key, display_name, is_default)
                VALUES (?, ?, ?, ?, ?)
                """,
                (snapshot_version, loc_id, loc_key, disp_name, is_def),
            )

        # 3. Custom exercises
        for ex in personal.get("custom_exercises") or []:
            ex_id = ex.get("exercise_id")
            if not isinstance(ex_id, int):
                continue
            conn.execute(
                """
                INSERT OR REPLACE INTO snapshot_custom_exercises(
                    snapshot_version, exercise_id, name, slug, target_muscle_group, body_region,
                    primary_equipment, secondary_equipment, work_units_json, raw_json
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    snapshot_version,
                    ex_id,
                    str(ex.get("name") or f"Exercise #{ex_id}"),
                    ex.get("slug"),
                    ex.get("target_muscle_group"),
                    ex.get("body_region"),
                    ex.get("primary_equipment"),
                    ex.get("secondary_equipment"),
                    _json_dumps(ex.get("work_units") or []),
                    _json_dumps(ex),
                ),
            )

        # 4. Exercise templates & template session snapshots
        template_sessions_by_started: dict[str, dict[str, Any]] = {}
        exercise_templates = personal.get("exercise_templates")
        if isinstance(exercise_templates, dict):
            for key, value in exercise_templates.items():
                if not isinstance(value, dict):
                    continue
                if key == "settings":
                    continue
                if key.startswith("session/"):
                    started_at = key[len("session/") :]
                    started_ids = value.get("startedIds") if value.get("startedIds") is not None else value.get("ids")
                    load_unit = value.get("loadUnit") or None
                    template_sessions_by_started[started_at] = {
                        "template_id": value["id"],
                        "template_name": value["name"],
                        "revision": value["revision"],
                        "scope_key": value["scope"],
                        "focus_key": value["focus"],
                        "load_unit": load_unit,
                        "saved_ids": value["ids"],
                        "started_ids": started_ids,
                    }
                    conn.execute(
                        """
                        INSERT OR REPLACE INTO snapshot_template_sessions(
                            snapshot_version, started_at_utc, template_id, template_name,
                            revision, scope_key, focus_key, load_unit, saved_ids_json, started_ids_json
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                        (
                            snapshot_version,
                            started_at,
                            value["id"],
                            value["name"],
                            int(value["revision"]),
                            value["scope"],
                            value["focus"],
                            load_unit,
                            _json_dumps(value["ids"]),
                            _json_dumps(started_ids),
                        ),
                    )
                else:
                    day_assignments = value.get("dayAssignments") if isinstance(value.get("dayAssignments"), dict) else {}
                    days_for_template: dict[str, list[str]] = {}
                    for day_key, assigned_tpl_id in day_assignments.items():
                        if isinstance(assigned_tpl_id, str):
                            days_for_template.setdefault(assigned_tpl_id, []).append(str(day_key))
                    for archived_flag, list_key in ((0, "lists"), (1, "archived")):
                        items = value.get(list_key) or []
                        for idx, item in enumerate(items):
                            tpl_id = item["id"]
                            is_shared = 1 if (archived_flag == 0 and idx == 0) else 0
                            conn.execute(
                                """
                                INSERT OR REPLACE INTO snapshot_exercise_templates(
                                    snapshot_version, scope_key, template_id, name, revision,
                                    is_archived, is_shared_default, assigned_days_json,
                                    exercise_ids_json, revisions_json
                                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                                """,
                                (
                                    snapshot_version,
                                    key,
                                    tpl_id,
                                    item["name"],
                                    int(item.get("revision") or 1),
                                    archived_flag,
                                    is_shared,
                                    _json_dumps(sorted(days_for_template.get(tpl_id, []))),
                                    _json_dumps(item.get("ids") or []),
                                    _json_dumps(item.get("revisions") or []),
                                ),
                            )

        # 5. Legacy workout_templates
        for tpl in personal.get("workout_templates") or []:
            tid = tpl.get("template_id")
            if not isinstance(tid, int):
                continue
            exercises = tpl.get("exercises") if isinstance(tpl.get("exercises"), list) else []
            conn.execute(
                """
                INSERT OR REPLACE INTO snapshot_workout_templates(
                    snapshot_version, template_id, name, focus_key, location_mode_id,
                    location_mode_key, location_mode_name, estimated_minutes, exercise_count, raw_json
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    snapshot_version,
                    tid,
                    str(tpl.get("name") or f"Template #{tid}"),
                    tpl.get("focus_key"),
                    tpl.get("location_mode_id"),
                    tpl.get("location_mode_key"),
                    tpl.get("location_mode_name"),
                    tpl.get("estimated_minutes"),
                    len(exercises),
                    _json_dumps(tpl),
                ),
            )

        # 6. Completed workouts, exercises, and sets
        completed_workouts = personal.get("completed_workouts") or []
        started_counts: dict[str, int] = {}
        for w in completed_workouts:
            s = w.get("started_at_utc")
            if isinstance(s, str):
                started_counts[s] = started_counts.get(s, 0) + 1

        for workout in completed_workouts:
            wid = int(workout["performed_workout_id"])
            started_str = workout["started_at_utc"]
            completed_str = workout["completed_at_utc"]
            started_parsed = parse_utc_timestamp(started_str)
            completed_parsed = parse_utc_timestamp(completed_str)

            exercises = workout.get("exercises") or []
            w_completed_sets = 0
            w_total_sets = 0

            linked_tpl = None
            if (
                workout.get("origin_type") == "exercise_template"
                and started_counts.get(started_str, 0) == 1
                and started_str in template_sessions_by_started
            ):
                linked_tpl = template_sessions_by_started[started_str]

            for e_idx, ex in enumerate(exercises):
                pe_id = ex.get("performed_exercise_id")
                if not isinstance(pe_id, int):
                    pe_id = (wid * 1000) + e_idx + 1
                ex_id = int(ex["exercise_id"])
                ex_name = str(ex.get("exercise_name") or f"Exercise #{ex_id}")
                sets = ex.get("sets") or []
                ex_completed = sum(1 for s in sets if bool(s.get("is_completed", False)))
                ex_total = len(sets)
                w_completed_sets += ex_completed
                w_total_sets += ex_total

                conn.execute(
                    """
                    INSERT INTO snapshot_workout_exercises(
                        snapshot_version, performed_workout_id, performed_exercise_id,
                        sort_order, exercise_id, exercise_name,
                        last_set_reps_in_reserve, last_set_rpe, intensity_category,
                        completed_sets_count, total_sets_count
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        snapshot_version,
                        wid,
                        pe_id,
                        int(ex.get("sort_order", e_idx)),
                        ex_id,
                        ex_name,
                        ex.get("last_set_reps_in_reserve"),
                        ex.get("last_set_rpe"),
                        str(ex.get("intensity_category") or "STANDARD"),
                        ex_completed,
                        ex_total,
                    ),
                )

                for s in sets:
                    wuv = s.get("work_unit_values_json")
                    if wuv is not None and not isinstance(wuv, str):
                        wuv = _json_dumps(wuv)
                    conn.execute(
                        """
                        INSERT INTO snapshot_workout_sets(
                            snapshot_version, performed_workout_id, performed_exercise_id,
                            set_number, performed_set_id, exercise_id,
                            target_reps, recommended_reps, recommended_weight_value,
                            actual_reps, weight_value, is_completed,
                            recommendation_source, recommendation_confidence,
                            completed_at_utc, work_unit_values_json, set_rir
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """,
                        (
                            snapshot_version,
                            wid,
                            pe_id,
                            int(s["set_number"]),
                            s.get("performed_set_id"),
                            ex_id,
                            s.get("target_reps"),
                            s.get("recommended_reps"),
                            s.get("recommended_weight_value"),
                            s.get("actual_reps"),
                            s.get("weight_value"),
                            1 if bool(s.get("is_completed", False)) else 0,
                            s.get("recommendation_source"),
                            s.get("recommendation_confidence"),
                            s.get("completed_at_utc"),
                            wuv,
                            s.get("set_rir"),
                        ),
                    )

            loc_id = workout.get("location_mode_id")
            loc_key = workout.get("location_mode_key")
            loc_name = workout.get("location_mode_name")
            if isinstance(loc_id, int) and loc_id in locations:
                loc_key = loc_key or locations[loc_id][0]
                loc_name = loc_name or locations[loc_id][1]

            conn.execute(
                """
                INSERT INTO snapshot_workouts(
                    snapshot_version, performed_workout_id, title, origin_type,
                    location_mode_id, location_mode_key, location_mode_name, focus_key,
                    started_at_utc, started_at_epoch_us, completed_at_utc, completed_at_epoch_us,
                    actual_duration_seconds, exercise_count, completed_sets_count, total_sets_count,
                    template_id, template_name, template_revision, template_scope, template_focus, template_load_unit
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """,
                (
                    snapshot_version,
                    wid,
                    workout["title"],
                    workout.get("origin_type"),
                    loc_id,
                    loc_key,
                    loc_name,
                    workout.get("focus_key"),
                    started_str,
                    started_parsed[1] if started_parsed else None,
                    completed_str,
                    completed_parsed[1] if completed_parsed else None,
                    int(workout.get("actual_duration_seconds") or 0),
                    len(exercises),
                    w_completed_sets,
                    w_total_sets,
                    linked_tpl["template_id"] if linked_tpl else None,
                    linked_tpl["template_name"] if linked_tpl else None,
                    linked_tpl["revision"] if linked_tpl else None,
                    linked_tpl["scope_key"] if linked_tpl else None,
                    linked_tpl["focus_key"] if linked_tpl else None,
                    linked_tpl["load_unit"] if linked_tpl else None,
                ),
            )

    def _write_mirror_copy(
        self,
        snapshot_version: int,
        blob_relpath: str,
        encrypted_bytes: bytes,
        sidecar: dict[str, Any],
    ) -> Optional[str]:
        if self.config.mirror_dir is None:
            return None
        mirror_blob = self.config.mirror_dir / blob_relpath
        atomic_write_bytes(mirror_blob, encrypted_bytes, mode=0o600)
        mirror_meta = self.config.mirror_dir / "blobs" / f"v{snapshot_version:06d}.meta.json"
        atomic_write_bytes(
            mirror_meta,
            (json.dumps(sidecar, indent=2, sort_keys=True) + "\n").encode("utf-8"),
            mode=0o600,
        )
        return _utc_now_iso()

    def _remove_blob_files(self, snapshot_version: int, blob_relpath: str) -> None:
        primary = self.config.state_dir / blob_relpath
        try:
            primary.unlink()
        except FileNotFoundError:
            pass
        if self.config.mirror_dir is not None:
            for mirror_file in (
                self.config.mirror_dir / blob_relpath,
                self.config.mirror_dir / "blobs" / f"v{snapshot_version:06d}.meta.json",
            ):
                try:
                    mirror_file.unlink()
                except FileNotFoundError:
                    pass

    def ingest_bytes(
        self,
        data: bytes,
        *,
        source_device: str = "manual-import",
        source_revision: Optional[int] = None,
        event_type: str = "manual_import",
        content_encoding: str = "",
        actor: str = "cli",
        auto_prune: bool = True,
    ) -> IngestResult:
        """Validate, encrypt, store, index, and conditionally promote a ToastLift export."""
        source_device = (source_device or "manual-import").strip()
        event_type = (event_type or "manual_import").strip()

        validated = validate_export_bytes(data, content_encoding=content_encoding)
        payload_sha256 = sha256_bytes(validated.raw_bytes)
        received_at_utc = _utc_now_iso()

        with self._lock:
            conn = self.connect()
            written_primary: Optional[Path] = None
            written_mirror_ver: Optional[int] = None
            written_relpath: Optional[str] = None
            try:
                conn.execute("BEGIN IMMEDIATE")

                existing = conn.execute(
                    """
                    SELECT snapshot_version, exported_at_utc, received_at_utc,
                           completed_workouts_count, completed_sets_count
                    FROM snapshots
                    WHERE payload_sha256 = ? AND deleted_at_utc IS NULL
                    LIMIT 1
                    """,
                    (payload_sha256,),
                ).fetchone()
                if existing is not None:
                    latest_ver = self._get_latest_version_locked(conn)
                    existing_ver = int(existing["snapshot_version"])
                    self._finalize_live_workout_locked(
                        conn,
                        source_device=source_device,
                        event_type=event_type,
                        payload=validated.payload,
                        now_iso=received_at_utc,
                    )
                    self._log_audit(
                        conn,
                        actor=actor,
                        action="ingest",
                        target=source_device,
                        snapshot_version=existing_ver,
                        outcome="deduplicated",
                        detail=f"sha256={payload_sha256[:12]}",
                    )
                    conn.execute("COMMIT")
                    return IngestResult(
                        snapshot_version=existing_ver,
                        disposition="deduplicated",
                        is_latest=(latest_ver == existing_ver),
                        latest_snapshot_version=latest_ver,
                        payload_sha256=payload_sha256,
                        exported_at_utc=existing["exported_at_utc"],
                        received_at_utc=existing["received_at_utc"],
                        event_id=None,
                        completed_workouts_count=int(existing["completed_workouts_count"]),
                        completed_sets_count=int(existing["completed_sets_count"]),
                    )

                next_version = self._allocate_next_version(conn)
                disposition, should_promote = self._decide_disposition(
                    conn, validated, source_device, source_revision
                )

                compressed = gzip.compress(validated.raw_bytes, compresslevel=6, mtime=0)
                compressed_sha256 = sha256_bytes(compressed)
                encrypted = encrypt_blob(
                    compressed,
                    self.key_material,
                    snapshot_version=next_version,
                    payload_sha256=payload_sha256,
                )
                encrypted_sha256 = sha256_bytes(encrypted)
                blob_relpath = f"blobs/v{next_version:06d}-{payload_sha256[:12]}.tlbak.enc"
                primary_path = self.config.state_dir / blob_relpath

                atomic_write_bytes(primary_path, encrypted, mode=0o600)
                written_primary = primary_path
                written_relpath = blob_relpath

                sidecar = {
                    "snapshot_version": next_version,
                    "source_device": source_device,
                    "source_revision": source_revision,
                    "event_type": event_type,
                    "exported_at_utc": validated.exported_at_utc,
                    "received_at_utc": received_at_utc,
                    "schema_version": validated.schema_version,
                    "backup_kind": validated.backup_kind,
                    "payload_sha256": payload_sha256,
                    "compressed_sha256": compressed_sha256,
                    "encrypted_sha256": encrypted_sha256,
                    "blob_relpath": blob_relpath,
                    "key_id": self.key_material.key_id,
                }
                mirror_synced_at = self._write_mirror_copy(
                    next_version, blob_relpath, encrypted, sidecar
                )
                if mirror_synced_at is not None:
                    written_mirror_ver = next_version

                conn.execute(
                    """
                    INSERT INTO snapshots(
                        snapshot_version, source_device, source_revision, event_type,
                        exported_at_utc, exported_at_epoch_us, exported_at_ambiguous,
                        received_at_utc, schema_version, backup_kind,
                        app_version_name, app_version_code,
                        payload_sha256, compressed_sha256, encrypted_sha256,
                        raw_bytes, compressed_bytes, encrypted_bytes,
                        blob_relpath, key_id, disposition, protected,
                        completed_workouts_count, completed_sets_count, total_sets_count,
                        custom_exercises_count, workout_templates_count, exercise_templates_count,
                        mirror_synced_at_utc, deleted_at_utc
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?, ?, ?, ?, ?, ?, NULL)
                    """,
                    (
                        next_version,
                        source_device,
                        source_revision,
                        event_type,
                        validated.exported_at_utc,
                        validated.exported_at_epoch_us,
                        1 if validated.exported_at_ambiguous else 0,
                        received_at_utc,
                        validated.schema_version,
                        validated.backup_kind,
                        validated.app_version_name,
                        validated.app_version_code,
                        payload_sha256,
                        compressed_sha256,
                        encrypted_sha256,
                        len(validated.raw_bytes),
                        len(compressed),
                        len(encrypted),
                        blob_relpath,
                        self.key_material.key_id,
                        disposition,
                        validated.completed_workouts_count,
                        validated.completed_sets_count,
                        validated.total_sets_count,
                        validated.custom_exercises_count,
                        validated.workout_templates_count,
                        validated.exercise_templates_count,
                        mirror_synced_at,
                    ),
                )

                self._populate_derived_tables(conn, next_version, validated.payload)
                self._finalize_live_workout_locked(
                    conn,
                    source_device=source_device,
                    event_type=event_type,
                    payload=validated.payload,
                    now_iso=received_at_utc,
                )

                if should_promote:
                    self._set_meta(conn, "latest_snapshot_version", str(next_version))
                latest_ver = self._get_latest_version_locked(conn)

                event_id = self._record_event(
                    conn,
                    snapshot_version=next_version,
                    event_type=event_type,
                    source_device=source_device,
                    disposition=disposition,
                    details={
                        "promoted_latest": should_promote,
                        "latest_snapshot_version": latest_ver,
                        "completed_workouts_count": validated.completed_workouts_count,
                        "completed_sets_count": validated.completed_sets_count,
                    },
                )
                self._log_audit(
                    conn,
                    actor=actor,
                    action="ingest",
                    target=source_device,
                    snapshot_version=next_version,
                    outcome=disposition,
                    detail=f"workouts={validated.completed_workouts_count} sets={validated.completed_sets_count}",
                )
                conn.execute("COMMIT")
                written_primary = None
                written_mirror_ver = None
            except Exception:
                try:
                    conn.execute("ROLLBACK")
                except sqlite3.Error:
                    pass
                if written_primary is not None:
                    try:
                        written_primary.unlink()
                    except OSError:
                        pass
                if written_mirror_ver is not None and written_relpath is not None:
                    self._remove_blob_files(written_mirror_ver, written_relpath)
                raise
            finally:
                conn.close()

            pruned_versions: tuple[int, ...] = ()
            if auto_prune:
                prune_report = self.prune_backups(actor="auto-retention")
                pruned_versions = tuple(prune_report["pruned_versions"])

            return IngestResult(
                snapshot_version=next_version,
                disposition=disposition,
                is_latest=(latest_ver == next_version),
                latest_snapshot_version=latest_ver,
                payload_sha256=payload_sha256,
                exported_at_utc=validated.exported_at_utc,
                received_at_utc=received_at_utc,
                event_id=event_id,
                completed_workouts_count=validated.completed_workouts_count,
                completed_sets_count=validated.completed_sets_count,
                pruned_versions=pruned_versions,
            )

    def ingest_file(
        self,
        path: str | Path,
        *,
        source_device: str = "manual-import",
        source_revision: Optional[int] = None,
        event_type: str = "manual_import",
        actor: str = "cli",
        auto_prune: bool = True,
    ) -> IngestResult:
        file_path = Path(path).expanduser()
        if not file_path.is_file():
            raise FileNotFoundError(f"Export file not found: {file_path}")
        return self.ingest_bytes(
            file_path.read_bytes(),
            source_device=source_device,
            source_revision=source_revision,
            event_type=event_type,
            actor=actor,
            auto_prune=auto_prune,
        )

    def _row_to_snapshot_dict(self, row: sqlite3.Row, latest_ver: Optional[int]) -> dict[str, Any]:
        ver = int(row["snapshot_version"])
        return {
            "snapshot_version": ver,
            "is_latest": (latest_ver == ver and row["deleted_at_utc"] is None),
            "source_device": row["source_device"],
            "source_revision": row["source_revision"],
            "event_type": row["event_type"],
            "exported_at_utc": row["exported_at_utc"],
            "exported_at_ambiguous": bool(row["exported_at_ambiguous"]),
            "received_at_utc": row["received_at_utc"],
            "schema_version": int(row["schema_version"]),
            "backup_kind": row["backup_kind"],
            "app_version_name": row["app_version_name"],
            "app_version_code": row["app_version_code"],
            "payload_sha256": row["payload_sha256"],
            "compressed_sha256": row["compressed_sha256"],
            "encrypted_sha256": row["encrypted_sha256"],
            "raw_bytes": int(row["raw_bytes"]),
            "compressed_bytes": int(row["compressed_bytes"]),
            "encrypted_bytes": int(row["encrypted_bytes"]),
            "key_id": row["key_id"],
            "disposition": row["disposition"],
            "protected": bool(row["protected"]),
            "counts": {
                "completed_workouts": int(row["completed_workouts_count"]),
                "completed_sets": int(row["completed_sets_count"]),
                "total_sets": int(row["total_sets_count"]),
                "custom_exercises": int(row["custom_exercises_count"]),
                "workout_templates": int(row["workout_templates_count"]),
                "exercise_templates": int(row["exercise_templates_count"]),
            },
            "mirror_synced_at_utc": row["mirror_synced_at_utc"],
            "deleted_at_utc": row["deleted_at_utc"],
        }

    def list_snapshots(self, include_deleted: bool = False) -> list[dict[str, Any]]:
        conn = self.connect()
        try:
            latest_ver = self._get_latest_version_locked(conn)
            where = "" if include_deleted else "WHERE deleted_at_utc IS NULL"
            rows = conn.execute(
                f"SELECT * FROM snapshots {where} ORDER BY snapshot_version DESC"
            ).fetchall()
            return [self._row_to_snapshot_dict(r, latest_ver) for r in rows]
        finally:
            conn.close()

    def resolve_snapshot(self, version: Optional[int] = None) -> tuple[dict[str, Any], bool]:
        """Resolve a pinned version or current latest snapshot. Returns (snapshot_dict, pinned)."""
        conn = self.connect()
        try:
            latest_ver = self._get_latest_version_locked(conn)
            if version is None:
                if latest_ver is None:
                    raise SnapshotNotFoundError("No snapshots have been ingested yet.")
                target_ver = latest_ver
                pinned = False
            else:
                target_ver = int(version)
                pinned = True
            row = conn.execute(
                "SELECT * FROM snapshots WHERE snapshot_version = ? AND deleted_at_utc IS NULL",
                (target_ver,),
            ).fetchone()
            if row is None:
                raise SnapshotNotFoundError(f"Snapshot version {target_ver} not found.")
            return self._row_to_snapshot_dict(row, latest_ver), pinned
        finally:
            conn.close()

    def get_snapshot_metadata(self, version: Optional[int] = None) -> dict[str, Any]:
        snap, pinned = self.resolve_snapshot(version)
        conn = self.connect()
        try:
            prof = conn.execute(
                "SELECT * FROM snapshot_profiles WHERE snapshot_version = ?",
                (snap["snapshot_version"],),
            ).fetchone()
            profile_summary = None
            if prof is not None:
                profile_summary = {
                    "goal_primary": prof["goal_primary"],
                    "experience_level": prof["experience_level"],
                    "weekly_frequency_target": prof["weekly_frequency_target"],
                    "preferred_split_program_id": prof["preferred_split_program_id"],
                    "preferred_split_program_name": prof["preferred_split_program_name"],
                    "units": prof["units"],
                    "active_location_mode_id": prof["active_location_mode_id"],
                    "active_location_mode_name": prof["active_location_mode_name"],
                    "next_focus": prof["next_focus"],
                }
            return {
                "snapshot": {
                    "snapshot_version": snap["snapshot_version"],
                    "exported_at_utc": snap["exported_at_utc"],
                    "received_at_utc": snap["received_at_utc"],
                    "source_device": snap["source_device"],
                    "is_latest": snap["is_latest"],
                    "pinned": pinned,
                },
                "metadata": snap,
                "profile": profile_summary,
            }
        finally:
            conn.close()

    def download_backup_bytes(
        self,
        version: Optional[int] = None,
        *,
        actor: str = "owner",
    ) -> tuple[bytes, dict[str, Any]]:
        """Decrypt, verify, and return the exact original JSON bytes for a retained snapshot."""
        snap, _ = self.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        conn = self.connect()
        try:
            row = conn.execute(
                "SELECT * FROM snapshots WHERE snapshot_version = ? AND deleted_at_utc IS NULL",
                (ver,),
            ).fetchone()
            if row is None:
                raise SnapshotNotFoundError(f"Snapshot version {ver} not found.")
            blob_path = self.config.state_dir / row["blob_relpath"]
            if not blob_path.is_file():
                raise IntegrityError(f"Primary encrypted backup missing for v{ver}: {blob_path}")
            encrypted = blob_path.read_bytes()
            actual_enc_sha = sha256_bytes(encrypted)
            if actual_enc_sha != row["encrypted_sha256"]:
                raise IntegrityError(
                    f"Encrypted blob SHA-256 mismatch for v{ver}: expected {row['encrypted_sha256']}, got {actual_enc_sha}"
                )
            compressed = decrypt_blob(
                encrypted,
                self.key_material,
                snapshot_version=ver,
                payload_sha256=row["payload_sha256"],
            )
            actual_comp_sha = sha256_bytes(compressed)
            if actual_comp_sha != row["compressed_sha256"]:
                raise IntegrityError(f"Compressed blob SHA-256 mismatch for v{ver}")
            raw_bytes = gzip.decompress(compressed)
            actual_raw_sha = sha256_bytes(raw_bytes)
            if actual_raw_sha != row["payload_sha256"]:
                raise IntegrityError(f"Decrypted payload SHA-256 mismatch for v{ver}")
            with self._lock:
                conn.execute("BEGIN IMMEDIATE")
                self._log_audit(
                    conn,
                    actor=actor,
                    action="download_backup",
                    target=f"v{ver}",
                    snapshot_version=ver,
                    outcome="ok",
                    detail=f"bytes={len(raw_bytes)}",
                )
                conn.execute("COMMIT")
            return raw_bytes, snap
        finally:
            conn.close()

    def verify_backups(
        self,
        version: Optional[int] = None,
        *,
        actor: str = "system",
    ) -> dict[str, Any]:
        """Run full cryptographic, checksum, schema, derived-DB, and mirror integrity checks."""
        checked_at = _utc_now_iso()
        with self._lock:
            conn = self.connect()
            try:
                latest_ver = self._get_latest_version_locked(conn)
                if version is not None:
                    rows = conn.execute(
                        "SELECT * FROM snapshots WHERE snapshot_version = ? AND deleted_at_utc IS NULL",
                        (int(version),),
                    ).fetchall()
                    if not rows:
                        raise SnapshotNotFoundError(f"Snapshot version {version} not found.")
                else:
                    rows = conn.execute(
                        "SELECT * FROM snapshots WHERE deleted_at_utc IS NULL ORDER BY snapshot_version DESC"
                    ).fetchall()

                results: list[dict[str, Any]] = []
                all_ok = True
                for row in rows:
                    ver = int(row["snapshot_version"])
                    errors: list[str] = []
                    blob_path = self.config.state_dir / row["blob_relpath"]

                    if not blob_path.is_file():
                        errors.append(f"Primary backup blob missing: {row['blob_relpath']}")
                    else:
                        try:
                            encrypted = blob_path.read_bytes()
                            if sha256_bytes(encrypted) != row["encrypted_sha256"]:
                                errors.append("Primary encrypted SHA-256 mismatch")
                            compressed = decrypt_blob(
                                encrypted,
                                self.key_material,
                                snapshot_version=ver,
                                payload_sha256=row["payload_sha256"],
                            )
                            if sha256_bytes(compressed) != row["compressed_sha256"]:
                                errors.append("Compressed payload SHA-256 mismatch")
                            raw_bytes = gzip.decompress(compressed)
                            if sha256_bytes(raw_bytes) != row["payload_sha256"]:
                                errors.append("Decrypted payload SHA-256 mismatch")
                            validated = validate_export_bytes(raw_bytes)
                            if validated.completed_workouts_count != int(row["completed_workouts_count"]):
                                errors.append("Backup workout count differs from snapshot metadata")
                            if validated.completed_sets_count != int(row["completed_sets_count"]):
                                errors.append("Backup completed set count differs from snapshot metadata")

                            db_w = conn.execute(
                                "SELECT COUNT(*) AS c, COALESCE(SUM(completed_sets_count), 0) AS s "
                                "FROM snapshot_workouts WHERE snapshot_version = ?",
                                (ver,),
                            ).fetchone()
                            if int(db_w["c"]) != validated.completed_workouts_count:
                                errors.append(
                                    f"Derived workouts drift: db={db_w['c']} vs backup={validated.completed_workouts_count}"
                                )
                            if int(db_w["s"]) != validated.completed_sets_count:
                                errors.append(
                                    f"Derived completed sets drift: db={db_w['s']} vs backup={validated.completed_sets_count}"
                                )
                            db_ce = conn.execute(
                                "SELECT COUNT(*) AS c FROM snapshot_custom_exercises WHERE snapshot_version = ?",
                                (ver,),
                            ).fetchone()
                            if int(db_ce["c"]) != validated.custom_exercises_count:
                                errors.append(
                                    f"Derived custom exercises drift: db={db_ce['c']} vs backup={validated.custom_exercises_count}"
                                )
                        except (CryptoError, Exception) as exc:
                            errors.append(str(exc))

                    mirror_checked = False
                    if self.config.mirror_dir is not None:
                        mirror_checked = True
                        mirror_blob = self.config.mirror_dir / row["blob_relpath"]
                        if not mirror_blob.is_file():
                            errors.append(f"Mirror backup blob missing: {mirror_blob}")
                        elif sha256_file(mirror_blob) != row["encrypted_sha256"]:
                            errors.append("Mirror backup blob SHA-256 mismatch")

                    ok = len(errors) == 0
                    if not ok:
                        all_ok = False
                    results.append(
                        {
                            "snapshot_version": ver,
                            "is_latest": latest_ver == ver,
                            "ok": ok,
                            "payload_sha256": row["payload_sha256"],
                            "mirror_checked": mirror_checked,
                            "errors": errors,
                        }
                    )

                status_label = "ok" if all_ok else "failed"
                conn.execute("BEGIN IMMEDIATE")
                self._set_meta(conn, "last_integrity_check_utc", checked_at)
                self._set_meta(conn, "last_integrity_status", status_label)
                self._log_audit(
                    conn,
                    actor=actor,
                    action="verify_backups",
                    target=f"v{version}" if version is not None else "all",
                    snapshot_version=version,
                    outcome=status_label,
                    detail=f"checked={len(results)} failed={sum(1 for r in results if not r['ok'])}",
                )
                conn.execute("COMMIT")
                return {
                    "checked_at_utc": checked_at,
                    "ok": all_ok,
                    "checked_count": len(results),
                    "failed_count": sum(1 for r in results if not r["ok"]),
                    "mirror_configured": self.config.mirror_dir is not None,
                    "results": results,
                }
            finally:
                conn.close()

    def _compute_retention_keep_set(
        self,
        rows: list[sqlite3.Row],
        latest_ver: Optional[int],
        policy: RetentionPolicy,
        now_utc: datetime,
    ) -> set[int]:
        """Compute which snapshot versions survive bounded retention. Latest is always kept."""
        keep: set[int] = set()
        if not rows:
            return keep

        if latest_ver is not None:
            keep.add(latest_ver)

        for row in rows:
            if bool(row["protected"]):
                keep.add(int(row["snapshot_version"]))

        for row in rows[: policy.keep_latest]:
            keep.add(int(row["snapshot_version"]))

        if policy.keep_daily > 0:
            daily_cutoff = now_utc - timedelta(days=policy.keep_daily)
            seen_days: set[str] = set()
            for row in rows:
                dt = _parse_iso_dt(row["exported_at_utc"]) or _parse_iso_dt(row["received_at_utc"])
                if dt is None or dt < daily_cutoff:
                    continue
                day_key = dt.strftime("%Y-%m-%d")
                if day_key not in seen_days:
                    seen_days.add(day_key)
                    keep.add(int(row["snapshot_version"]))

        if policy.keep_weekly > 0:
            weekly_cutoff = now_utc - timedelta(weeks=policy.keep_weekly)
            seen_weeks: set[tuple[int, int]] = set()
            for row in rows:
                dt = _parse_iso_dt(row["exported_at_utc"]) or _parse_iso_dt(row["received_at_utc"])
                if dt is None or dt < weekly_cutoff:
                    continue
                iso = dt.isocalendar()
                week_key = (iso.year, iso.week)
                if week_key not in seen_weeks:
                    seen_weeks.add(week_key)
                    keep.add(int(row["snapshot_version"]))

        if policy.max_total_bytes is not None:
            kept_rows = [r for r in rows if int(r["snapshot_version"]) in keep]
            total_bytes = sum(int(r["encrypted_bytes"]) for r in kept_rows)
            if total_bytes > policy.max_total_bytes:
                for row in reversed(kept_rows):
                    ver = int(row["snapshot_version"])
                    if ver == latest_ver or bool(row["protected"]):
                        continue
                    keep.remove(ver)
                    total_bytes -= int(row["encrypted_bytes"])
                    if total_bytes <= policy.max_total_bytes:
                        break

        return keep

    def prune_backups(
        self,
        *,
        actor: str = "system",
        dry_run: bool = False,
        now_utc: Optional[datetime] = None,
    ) -> dict[str, Any]:
        """Apply bounded retention policy, always preserving latest good copy."""
        now = now_utc or datetime.now(timezone.utc)
        with self._lock:
            conn = self.connect()
            try:
                latest_ver = self._get_latest_version_locked(conn)
                rows = conn.execute(
                    "SELECT * FROM snapshots WHERE deleted_at_utc IS NULL ORDER BY snapshot_version DESC"
                ).fetchall()
                keep_set = self._compute_retention_keep_set(
                    rows, latest_ver, self.config.retention, now
                )
                to_prune = [r for r in rows if int(r["snapshot_version"]) not in keep_set]
                pruned_versions = [int(r["snapshot_version"]) for r in to_prune]
                reclaimed_bytes = sum(int(r["encrypted_bytes"]) for r in to_prune)

                if not dry_run and to_prune:
                    deleted_at = _utc_now_iso()
                    conn.execute("BEGIN IMMEDIATE")
                    for row in to_prune:
                        ver = int(row["snapshot_version"])
                        self._delete_derived_rows(conn, ver)
                        conn.execute(
                            "UPDATE snapshots SET deleted_at_utc = ? WHERE snapshot_version = ?",
                            (deleted_at, ver),
                        )
                    self._log_audit(
                        conn,
                        actor=actor,
                        action="prune_backups",
                        target=f"count={len(pruned_versions)}",
                        outcome="ok",
                        detail=f"pruned={pruned_versions} reclaimed_bytes={reclaimed_bytes}",
                    )
                    conn.execute("COMMIT")
                    for row in to_prune:
                        self._remove_blob_files(int(row["snapshot_version"]), row["blob_relpath"])

                return {
                    "dry_run": dry_run,
                    "retained_count": len(rows) - len(pruned_versions),
                    "pruned_versions": pruned_versions,
                    "reclaimed_bytes": reclaimed_bytes,
                    "latest_snapshot_version": latest_ver,
                }
            finally:
                conn.close()

    def _delete_derived_rows(self, conn: sqlite3.Connection, snapshot_version: int) -> None:
        for table in (
            "snapshot_workout_sets",
            "snapshot_workout_exercises",
            "snapshot_workouts",
            "snapshot_template_sessions",
            "snapshot_exercise_templates",
            "snapshot_workout_templates",
            "snapshot_custom_exercises",
            "snapshot_locations",
            "snapshot_profiles",
        ):
            conn.execute(f"DELETE FROM {table} WHERE snapshot_version = ?", (snapshot_version,))

    def set_protected(self, version: int, protected: bool, *, actor: str = "owner") -> dict[str, Any]:
        with self._lock:
            conn = self.connect()
            try:
                conn.execute("BEGIN IMMEDIATE")
                row = conn.execute(
                    "SELECT snapshot_version FROM snapshots WHERE snapshot_version = ? AND deleted_at_utc IS NULL",
                    (int(version),),
                ).fetchone()
                if row is None:
                    raise SnapshotNotFoundError(f"Snapshot version {version} not found.")
                conn.execute(
                    "UPDATE snapshots SET protected = ? WHERE snapshot_version = ?",
                    (1 if protected else 0, int(version)),
                )
                self._log_audit(
                    conn,
                    actor=actor,
                    action="set_protected",
                    target=f"v{version}",
                    snapshot_version=int(version),
                    outcome="ok",
                    detail=f"protected={protected}",
                )
                conn.execute("COMMIT")
                snap, _ = self.resolve_snapshot(int(version))
                return snap
            finally:
                conn.close()

    def delete_backup(
        self,
        version: int,
        *,
        allow_delete_latest: bool = False,
        actor: str = "owner",
    ) -> dict[str, Any]:
        """Explicitly delete a retained backup (refuses deleting latest unless explicitly allowed)."""
        with self._lock:
            conn = self.connect()
            try:
                conn.execute("BEGIN IMMEDIATE")
                latest_ver = self._get_latest_version_locked(conn)
                row = conn.execute(
                    "SELECT * FROM snapshots WHERE snapshot_version = ? AND deleted_at_utc IS NULL",
                    (int(version),),
                ).fetchone()
                if row is None:
                    raise SnapshotNotFoundError(f"Snapshot version {version} not found.")
                if latest_ver == int(version) and not allow_delete_latest:
                    raise StoreError(
                        f"Refusing to delete current latest snapshot v{version} without allow_delete_latest=True."
                    )

                deleted_at = _utc_now_iso()
                self._delete_derived_rows(conn, int(version))
                conn.execute(
                    "UPDATE snapshots SET deleted_at_utc = ? WHERE snapshot_version = ?",
                    (deleted_at, int(version)),
                )

                new_latest = latest_ver
                if latest_ver == int(version):
                    fallback = conn.execute(
                        """
                        SELECT snapshot_version FROM snapshots
                        WHERE deleted_at_utc IS NULL
                        ORDER BY
                            exported_at_ambiguous ASC,
                            COALESCE(exported_at_epoch_us, 0) DESC,
                            snapshot_version DESC
                        LIMIT 1
                        """
                    ).fetchone()
                    new_latest = int(fallback["snapshot_version"]) if fallback else None
                    self._set_meta(
                        conn,
                        "latest_snapshot_version",
                        str(new_latest) if new_latest is not None else None,
                    )

                self._log_audit(
                    conn,
                    actor=actor,
                    action="delete_backup",
                    target=f"v{version}",
                    snapshot_version=int(version),
                    outcome="deleted",
                    detail=f"new_latest={new_latest}",
                )
                conn.execute("COMMIT")
                self._remove_blob_files(int(version), row["blob_relpath"])
                return {
                    "deleted_version": int(version),
                    "latest_snapshot_version": new_latest,
                    "deleted_at_utc": deleted_at,
                }
            except Exception:
                try:
                    conn.execute("ROLLBACK")
                except sqlite3.Error:
                    pass
                raise
            finally:
                conn.close()

    def rebuild_derived_views(self, *, actor: str = "owner") -> dict[str, Any]:
        """Rebuild all queryable derived tables strictly from preserved encrypted backups."""
        with self._lock:
            conn = self.connect()
            try:
                rows = conn.execute(
                    "SELECT * FROM snapshots WHERE deleted_at_utc IS NULL ORDER BY snapshot_version ASC"
                ).fetchall()
                decoded: list[tuple[int, ValidatedExport]] = []
                for row in rows:
                    ver = int(row["snapshot_version"])
                    blob_path = self.config.state_dir / row["blob_relpath"]
                    if not blob_path.is_file():
                        raise IntegrityError(f"Cannot rebuild: missing backup blob for v{ver}")
                    encrypted = blob_path.read_bytes()
                    if sha256_bytes(encrypted) != row["encrypted_sha256"]:
                        raise IntegrityError(f"Cannot rebuild: encrypted SHA-256 mismatch for v{ver}")
                    compressed = decrypt_blob(
                        encrypted,
                        self.key_material,
                        snapshot_version=ver,
                        payload_sha256=row["payload_sha256"],
                    )
                    raw_bytes = gzip.decompress(compressed)
                    if sha256_bytes(raw_bytes) != row["payload_sha256"]:
                        raise IntegrityError(f"Cannot rebuild: payload SHA-256 mismatch for v{ver}")
                    validated = validate_export_bytes(raw_bytes)
                    decoded.append((ver, validated))

                conn.execute("BEGIN IMMEDIATE")
                for ver, validated in decoded:
                    self._delete_derived_rows(conn, ver)
                    self._populate_derived_tables(conn, ver, validated.payload)
                self._log_audit(
                    conn,
                    actor=actor,
                    action="rebuild_derived_views",
                    target="all",
                    outcome="ok",
                    detail=f"rebuilt_versions={len(decoded)}",
                )
                conn.execute("COMMIT")
                return {
                    "ok": True,
                    "rebuilt_versions": [ver for ver, _ in decoded],
                    "rebuilt_count": len(decoded),
                }
            except Exception:
                try:
                    conn.execute("ROLLBACK")
                except sqlite3.Error:
                    pass
                raise
            finally:
                conn.close()

    def recover_from_mirror(self, mirror_dir: str | Path, *, actor: str = "owner") -> dict[str, Any]:
        """Re-ingest preserved encrypted backups from an independent mirror directory."""
        m_dir = Path(mirror_dir).expanduser()
        blobs_dir = m_dir / "blobs"
        if not blobs_dir.is_dir():
            raise StoreError(f"Mirror blobs directory not found: {blobs_dir}")
        meta_files = sorted(blobs_dir.glob("v*.meta.json"))
        if not meta_files:
            raise StoreError(f"No backup sidecars found in mirror: {blobs_dir}")

        recovered: list[dict[str, Any]] = []
        for meta_file in meta_files:
            meta = json.loads(meta_file.read_text(encoding="utf-8"))
            ver = int(meta["snapshot_version"])
            blob_path = m_dir / meta["blob_relpath"]
            encrypted = blob_path.read_bytes()
            if sha256_bytes(encrypted) != meta["encrypted_sha256"]:
                raise IntegrityError(f"Mirror blob SHA-256 mismatch for v{ver}")
            compressed = decrypt_blob(
                encrypted,
                self.key_material,
                snapshot_version=ver,
                payload_sha256=meta["payload_sha256"],
            )
            raw_bytes = gzip.decompress(compressed)
            if sha256_bytes(raw_bytes) != meta["payload_sha256"]:
                raise IntegrityError(f"Mirror payload SHA-256 mismatch for v{ver}")
            res = self.ingest_bytes(
                raw_bytes,
                source_device=meta.get("source_device", "mirror-recovery"),
                source_revision=meta.get("source_revision"),
                event_type="mirror_recovery",
                actor=actor,
                auto_prune=False,
            )
            recovered.append(res.to_dict())
        return {"ok": True, "recovered_count": len(recovered), "recovered": recovered}

    def list_events(self, limit: int = 50) -> list[dict[str, Any]]:
        conn = self.connect()
        try:
            rows = conn.execute(
                """
                SELECT event_id, snapshot_version, event_type, source_device,
                       disposition, details_json, created_at_utc
                FROM host_events
                ORDER BY created_at_utc DESC, rowid DESC
                LIMIT ?
                """,
                (max(1, min(limit, 500)),),
            ).fetchall()
            return [
                {
                    "event_id": r["event_id"],
                    "snapshot_version": r["snapshot_version"],
                    "event_type": r["event_type"],
                    "source_device": r["source_device"],
                    "disposition": r["disposition"],
                    "details": json.loads(r["details_json"] or "{}"),
                    "created_at_utc": r["created_at_utc"],
                }
                for r in rows
            ]
        finally:
            conn.close()

    def list_audit_log(self, limit: int = 50) -> list[dict[str, Any]]:
        conn = self.connect()
        try:
            rows = conn.execute(
                """
                SELECT audit_id, actor, action, target, snapshot_version, outcome, detail, created_at_utc
                FROM audit_log
                ORDER BY audit_id DESC
                LIMIT ?
                """,
                (max(1, min(limit, 500)),),
            ).fetchall()
            return [dict(r) for r in rows]
        finally:
            conn.close()

    def get_status(self) -> dict[str, Any]:
        conn = self.connect()
        try:
            latest_ver = self._get_latest_version_locked(conn)
            counts_row = conn.execute(
                """
                SELECT
                    COUNT(*) AS retained_count,
                    COALESCE(SUM(encrypted_bytes), 0) AS total_encrypted_bytes,
                    COALESCE(SUM(raw_bytes), 0) AS total_raw_bytes
                FROM snapshots
                WHERE deleted_at_utc IS NULL
                """
            ).fetchone()
            latest_snap = None
            if latest_ver is not None:
                row = conn.execute(
                    "SELECT * FROM snapshots WHERE snapshot_version = ? AND deleted_at_utc IS NULL",
                    (latest_ver,),
                ).fetchone()
                if row is not None:
                    latest_snap = self._row_to_snapshot_dict(row, latest_ver)

            warnings: list[str] = []
            if self.config.mirror_dir is None:
                warnings.append(
                    "No independent mirror directory configured (TOASTLIFT_SYNC_MIRROR_DIR). "
                    "Configure an off-host or separate volume mirror to protect against host loss."
                )
            elif self.config.mirror_dir.resolve() == self.config.state_dir.resolve():
                warnings.append(
                    "Mirror directory points to the same directory as state_dir; "
                    "use an independent host/volume path."
                )

            return {
                "state_dir": str(self.config.state_dir),
                "db_path": str(self.config.db_path),
                "encryption_key_id": self.key_material.key_id,
                "mirror_dir": str(self.config.mirror_dir) if self.config.mirror_dir else None,
                "latest_snapshot_version": latest_ver,
                "latest_snapshot": latest_snap,
                "retained_backups": int(counts_row["retained_count"]),
                "total_encrypted_bytes": int(counts_row["total_encrypted_bytes"]),
                "total_raw_bytes": int(counts_row["total_raw_bytes"]),
                "retention_policy": {
                    "keep_latest": self.config.retention.keep_latest,
                    "keep_daily": self.config.retention.keep_daily,
                    "keep_weekly": self.config.retention.keep_weekly,
                    "max_total_bytes": self.config.retention.max_total_bytes,
                },
                "last_integrity_check_utc": self._get_meta(conn, "last_integrity_check_utc"),
                "last_integrity_status": self._get_meta(conn, "last_integrity_status"),
                "live_workout": self._get_live_status_locked(conn),
                "warnings": warnings,
            }
        finally:
            conn.close()

    # ── Ephemeral Live Workout Layer ─────────────────────────────────────────

    def _now_dt(self, now_utc: Optional[datetime] = None) -> datetime:
        if now_utc is None:
            return datetime.now(timezone.utc)
        if now_utc.tzinfo is None:
            return now_utc.replace(tzinfo=timezone.utc)
        return now_utc.astimezone(timezone.utc)

    def _finalize_live_workout_locked(
        self,
        conn: sqlite3.Connection,
        *,
        source_device: str,
        event_type: str,
        payload: dict[str, Any],
        now_iso: str,
    ) -> None:
        """Atomically clear/tombstone a device's live session when a finished workout commits."""
        row = conn.execute(
            "SELECT device_id, session_id, client_sequence, state FROM live_workouts WHERE device_id = ?",
            (source_device,),
        ).fetchone()
        if row is None or row["state"] not in ("active", "paused"):
            return

        should_finalize = event_type == "workout_finished"
        if not should_finalize:
            live_sid_parsed = parse_utc_timestamp(row["session_id"])
            live_sid_norm = live_sid_parsed[0] if live_sid_parsed else row["session_id"]
            completed = (
                payload.get("personal_data", {}).get("completed_workouts") or []
            )
            for w in completed:
                if not isinstance(w, dict):
                    continue
                ws = parse_utc_timestamp(w.get("started_at_utc"))
                if ws and ws[0] == live_sid_norm:
                    should_finalize = True
                    break

        if not should_finalize:
            return

        next_seq = int(row["client_sequence"]) + 1
        conn.execute(
            """
            UPDATE live_workouts
            SET state = 'finished',
                client_sequence = ?,
                updated_at_utc = ?,
                received_at_utc = ?,
                expires_at_utc = ?,
                payload_json = NULL
            WHERE device_id = ?
            """,
            (next_seq, now_iso, now_iso, now_iso, source_device),
        )

    def _get_live_status_locked(
        self, conn: sqlite3.Connection, now_utc: Optional[datetime] = None
    ) -> dict[str, Any]:
        now_dt = self._now_dt(now_utc)
        rows = conn.execute(
            """
            SELECT device_id, session_id, client_sequence, state,
                   updated_at_utc, received_at_utc, expires_at_utc, payload_json
            FROM live_workouts
            WHERE state IN ('active', 'paused') AND payload_json IS NOT NULL
            ORDER BY received_at_utc DESC
            """
        ).fetchall()
        for row in rows:
            exp_dt = _parse_iso_dt(row["expires_at_utc"])
            if exp_dt is not None and exp_dt <= now_dt:
                continue
            recv_dt = _parse_iso_dt(row["received_at_utc"]) or now_dt
            upd_dt = _parse_iso_dt(row["updated_at_utc"]) or recv_dt
            age_seconds = max(0, int((now_dt - recv_dt).total_seconds()))
            ttl_remaining = (
                max(0, int((exp_dt - now_dt).total_seconds())) if exp_dt else 0
            )
            payload = json.loads(row["payload_json"])
            return {
                "active": True,
                "session_id": row["session_id"],
                "state": row["state"],
                "title": payload.get("title"),
                "client_sequence": int(row["client_sequence"]),
                "updated_at_utc": upd_dt.isoformat().replace("+00:00", "Z"),
                "received_at_utc": row["received_at_utc"],
                "expires_at_utc": row["expires_at_utc"],
                "age_seconds": age_seconds,
                "is_stale": age_seconds >= self.config.live_stale_seconds,
                "ttl_remaining_seconds": ttl_remaining,
            }
        return {"active": False}

    def upsert_live_workout(
        self,
        data: bytes,
        *,
        device_id: str,
        client_sequence: Optional[int] = None,
        content_encoding: str = "",
        actor: str = "api",
        now_utc: Optional[datetime] = None,
    ) -> dict[str, Any]:
        """Store or replace the ephemeral live workout for a device with resurrection protection."""
        dev = (device_id or "").strip()
        if not dev or len(dev) > 128:
            raise ValidationError("device_id must be a non-empty string (<= 128 chars).")

        payload = validate_live_workout_bytes(data, content_encoding=content_encoding)
        seq = (
            int(client_sequence)
            if client_sequence is not None
            else int(payload.get("client_sequence") or 0)
        )
        if seq < 0:
            raise ValidationError("client_sequence must be non-negative.")
        payload["client_sequence"] = seq

        now_dt = self._now_dt(now_utc)
        now_iso = now_dt.isoformat().replace("+00:00", "Z")
        expires_iso = (
            (now_dt + timedelta(seconds=self.config.live_ttl_seconds))
            .isoformat()
            .replace("+00:00", "Z")
        )
        session_id = payload["session_id"]
        next_state = "paused" if payload["is_paused"] else "active"

        with self._lock:
            conn = self.connect()
            try:
                conn.execute("BEGIN IMMEDIATE")
                existing = conn.execute(
                    """
                    SELECT session_id, client_sequence, state, received_at_utc, expires_at_utc
                    FROM live_workouts
                    WHERE device_id = ?
                    """,
                    (dev,),
                ).fetchone()

                if existing is not None:
                    ex_seq = int(existing["client_sequence"])
                    ex_sid = existing["session_id"]
                    ex_state = existing["state"]
                    if seq > 0 and ex_seq > 0 and seq <= ex_seq:
                        conn.execute("COMMIT")
                        return {
                            "disposition": "stale_ignored",
                            "session_id": ex_sid,
                            "client_sequence": ex_seq,
                            "state": ex_state,
                            "received_at_utc": existing["received_at_utc"],
                            "expires_at_utc": existing["expires_at_utc"],
                        }

                disposition = (
                    "resumed"
                    if (existing is not None and existing["session_id"] == session_id and existing["state"] == "abandoned")
                    else ("updated" if (existing is not None and existing["session_id"] == session_id and existing["state"] in ("active", "paused")) else "created")
                )

                conn.execute(
                    """
                    INSERT INTO live_workouts(
                        device_id, session_id, client_sequence, state,
                        updated_at_utc, received_at_utc, expires_at_utc, payload_json
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    ON CONFLICT(device_id) DO UPDATE SET
                        session_id = excluded.session_id,
                        client_sequence = excluded.client_sequence,
                        state = excluded.state,
                        updated_at_utc = excluded.updated_at_utc,
                        received_at_utc = excluded.received_at_utc,
                        expires_at_utc = excluded.expires_at_utc,
                        payload_json = excluded.payload_json
                    """,
                    (
                        dev,
                        session_id,
                        seq,
                        next_state,
                        payload["updated_at_utc"],
                        now_iso,
                        expires_iso,
                        _json_dumps(payload),
                    ),
                )
                self._log_audit(
                    conn,
                    actor=actor,
                    action="live_upsert",
                    target=dev,
                    snapshot_version=None,
                    outcome=disposition,
                    detail=f"state={next_state} seq={seq} exercises={len(payload['exercises'])}",
                )
                conn.execute("COMMIT")
                return {
                    "disposition": disposition,
                    "session_id": session_id,
                    "client_sequence": seq,
                    "state": next_state,
                    "received_at_utc": now_iso,
                    "expires_at_utc": expires_iso,
                }
            except Exception:
                try:
                    conn.execute("ROLLBACK")
                except Exception:
                    pass
                raise
            finally:
                conn.close()

    def clear_live_workout(
        self,
        *,
        device_id: str,
        session_id: Optional[str] = None,
        client_sequence: Optional[int] = None,
        reason: str = "abandoned",
        actor: str = "api",
        now_utc: Optional[datetime] = None,
    ) -> dict[str, Any]:
        """Tombstone/delete an ephemeral live workout without creating permanent history."""
        dev = (device_id or "").strip()
        if not dev or len(dev) > 128:
            raise ValidationError("device_id must be a non-empty string (<= 128 chars).")

        norm_reason = (reason or "abandoned").strip().lower()
        tombstone_state = "finished" if norm_reason == "finished" else "abandoned"
        now_dt = self._now_dt(now_utc)
        now_iso = now_dt.isoformat().replace("+00:00", "Z")

        with self._lock:
            conn = self.connect()
            try:
                conn.execute("BEGIN IMMEDIATE")
                existing = conn.execute(
                    """
                    SELECT session_id, client_sequence, state
                    FROM live_workouts
                    WHERE device_id = ?
                    """,
                    (dev,),
                ).fetchone()

                if existing is not None:
                    ex_seq = int(existing["client_sequence"])
                    ex_sid = existing["session_id"]
                    if client_sequence is not None and client_sequence < ex_seq:
                        conn.execute("COMMIT")
                        return {
                            "disposition": "stale_ignored",
                            "state": existing["state"],
                            "session_id": ex_sid,
                            "client_sequence": ex_seq,
                        }
                    target_sid = session_id or ex_sid
                    target_seq = max(ex_seq, int(client_sequence) if client_sequence is not None else ex_seq + 1)
                else:
                    target_sid = session_id or f"cleared-{now_iso}"
                    target_seq = int(client_sequence) if client_sequence is not None else 1

                conn.execute(
                    """
                    INSERT INTO live_workouts(
                        device_id, session_id, client_sequence, state,
                        updated_at_utc, received_at_utc, expires_at_utc, payload_json
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, NULL)
                    ON CONFLICT(device_id) DO UPDATE SET
                        session_id = excluded.session_id,
                        client_sequence = excluded.client_sequence,
                        state = excluded.state,
                        updated_at_utc = excluded.updated_at_utc,
                        received_at_utc = excluded.received_at_utc,
                        expires_at_utc = excluded.expires_at_utc,
                        payload_json = NULL
                    """,
                    (dev, target_sid, target_seq, tombstone_state, now_iso, now_iso, now_iso),
                )
                self._log_audit(
                    conn,
                    actor=actor,
                    action="live_clear",
                    target=dev,
                    snapshot_version=None,
                    outcome=tombstone_state,
                    detail=f"reason={norm_reason} seq={target_seq}",
                )
                conn.execute("COMMIT")
                return {
                    "disposition": "cleared",
                    "state": tombstone_state,
                    "session_id": target_sid,
                    "client_sequence": target_seq,
                }
            except Exception:
                try:
                    conn.execute("ROLLBACK")
                except Exception:
                    pass
                raise
            finally:
                conn.close()

    def get_live_workout(
        self,
        *,
        device_id: Optional[str] = None,
        now_utc: Optional[datetime] = None,
    ) -> Optional[dict[str, Any]]:
        """Return the current non-expired ephemeral live workout (or None)."""
        now_dt = self._now_dt(now_utc)
        conn = self.connect()
        try:
            if device_id:
                rows = conn.execute(
                    """
                    SELECT device_id, session_id, client_sequence, state,
                           updated_at_utc, received_at_utc, expires_at_utc, payload_json
                    FROM live_workouts
                    WHERE device_id = ? AND state IN ('active', 'paused') AND payload_json IS NOT NULL
                    """,
                    (device_id.strip(),),
                ).fetchall()
            else:
                rows = conn.execute(
                    """
                    SELECT device_id, session_id, client_sequence, state,
                           updated_at_utc, received_at_utc, expires_at_utc, payload_json
                    FROM live_workouts
                    WHERE state IN ('active', 'paused') AND payload_json IS NOT NULL
                    ORDER BY received_at_utc DESC
                    """
                ).fetchall()

            for row in rows:
                exp_dt = _parse_iso_dt(row["expires_at_utc"])
                if exp_dt is not None and exp_dt <= now_dt:
                    continue
                recv_dt = _parse_iso_dt(row["received_at_utc"]) or now_dt
                upd_dt = _parse_iso_dt(row["updated_at_utc"]) or recv_dt
                age_seconds = max(0, int((now_dt - recv_dt).total_seconds()))
                ttl_remaining = (
                    max(0, int((exp_dt - now_dt).total_seconds())) if exp_dt else 0
                )
                payload = json.loads(row["payload_json"])
                return {
                    "device_id": row["device_id"],
                    "session_id": row["session_id"],
                    "client_sequence": int(row["client_sequence"]),
                    "state": row["state"],
                    "updated_at_utc": upd_dt.isoformat().replace("+00:00", "Z"),
                    "received_at_utc": row["received_at_utc"],
                    "expires_at_utc": row["expires_at_utc"],
                    "age_seconds": age_seconds,
                    "is_stale": age_seconds >= self.config.live_stale_seconds,
                    "ttl_remaining_seconds": ttl_remaining,
                    "workout": payload,
                }
            return None
        finally:
            conn.close()
