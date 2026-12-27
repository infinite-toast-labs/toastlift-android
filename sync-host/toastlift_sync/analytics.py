"""Queryable training history and ToastLift-aligned progression analytics."""

from __future__ import annotations

from datetime import date, datetime, timedelta, timezone
import json
import math
from pathlib import Path
import sqlite3
from typing import Any, Optional
from zoneinfo import ZoneInfo, ZoneInfoNotFoundError

from .store import SnapshotNotFoundError, SyncStore
from .validation import parse_utc_timestamp


ASSISTED_MACHINE_NAMES = frozenset(
    {
        "assisteddipmachine",
        "assistedpullupmachine",
        "assistedchinupmachine",
        "machineassisteddip",
        "machineassistedpullup",
        "machineassistedchinup",
        "assisteddip",
        "assistedpullup",
        "assistedchinup",
    }
)

BODYWEIGHT_EQUIPMENT = frozenset(
    {"Bodyweight", "Pull Up Bar", "Gymnastic Rings", "Parallette Bars"}
)

ADDITIVE_WORK_PROTOCOLS = frozenset(
    {"hold_sec", "seconds", "minutes", "meters", "kilometers", "miles", "feet", "yards"}
)


def is_counterweight(name: str, equipment: Optional[str]) -> bool:
    if not equipment or equipment.lower() != "machine":
        return False
    normalized = name.lower().replace(" ", "").replace("-", "")
    return normalized in ASSISTED_MACHINE_NAMES


def effective_epley_reps(reps: float) -> float:
    clamped = max(1.0, float(reps))
    return clamped if clamped <= 12.0 else 12.0 + ((clamped - 12.0) * 0.65)


def estimated_one_rep_max(weight: float, reps: int) -> float:
    """ToastLift e1RM formula with actual reps and no assumed RIR."""
    return float(weight) * (1.0 + (effective_epley_reps(float(reps)) / 30.0))


def filter_working_sets(sets: list[dict[str, Any]], is_assisted: bool) -> list[dict[str, Any]]:
    """Mirror WorkoutGenerationEngine.filterWorkingHistoricalSets (>= 80% peak weight)."""
    if len(sets) <= 1 or is_assisted:
        return sets
    weights = [
        float(s["weight_value"])
        for s in sets
        if s["weight_value"] is not None and math.isfinite(float(s["weight_value"])) and float(s["weight_value"]) > 0.0
    ]
    if not weights:
        return sets
    peak = max(weights)
    peak_index = next(i for i, s in enumerate(sets) if s["weight_value"] == peak)
    working = [
        s for i, s in enumerate(sets)
        if i >= peak_index or s["weight_value"] is None or float(s["weight_value"]) >= peak * 0.80
    ]
    return working if working else sets


def _resolve_zone(tz_name: Optional[str]) -> tuple[ZoneInfo, str]:
    name = (tz_name or "UTC").strip() or "UTC"
    try:
        return ZoneInfo(name), name
    except ZoneInfoNotFoundError:
        return ZoneInfo("UTC"), "UTC"


def _monday_of(d: date) -> date:
    return d - timedelta(days=d.weekday())


def _parse_iso_date(value: Optional[str]) -> Optional[date]:
    if not value:
        return None
    return date.fromisoformat(value.strip())


def _to_local_date(ts_utc: str, tz: ZoneInfo) -> Optional[date]:
    parsed = parse_utc_timestamp(ts_utc)
    if parsed is None:
        return None
    norm, _ = parsed
    dt = datetime.fromisoformat(norm.replace("Z", "+00:00"))
    return dt.astimezone(tz).date()


def _parse_work_units_json(raw: Optional[str]) -> dict[str, str]:
    if not raw:
        return {}
    try:
        parsed = json.loads(raw)
    except Exception:
        return {}
    if not isinstance(parsed, dict):
        return {}
    return {str(k): str(v) for k, v in parsed.items() if v is not None and str(v).strip() != ""}


def _parse_float(value: Any) -> Optional[float]:
    if value is None:
        return None
    try:
        f = float(value)
        return f if math.isfinite(f) else None
    except (TypeError, ValueError):
        return None


def _snapshot_envelope(snap: dict[str, Any], pinned: bool) -> dict[str, Any]:
    return {
        "snapshot_version": snap["snapshot_version"],
        "exported_at_utc": snap["exported_at_utc"],
        "received_at_utc": snap["received_at_utc"],
        "source_device": snap["source_device"],
        "is_latest": snap["is_latest"],
        "pinned": pinned,
    }


class CatalogLookup:
    """Optional read-only lookup against the bundled exercise catalog SQLite database."""

    def __init__(self, catalog_db_path: Optional[Path]) -> None:
        self._by_id: dict[int, dict[str, Any]] = {}
        if catalog_db_path is not None and catalog_db_path.is_file():
            try:
                conn = sqlite3.connect(f"file:{catalog_db_path}?mode=ro", uri=True)
                conn.row_factory = sqlite3.Row
                try:
                    rows = conn.execute(
                        "SELECT exercise_id, name, primary_equipment, target_muscle_group, body_region FROM exercises"
                    ).fetchall()
                    for r in rows:
                        self._by_id[int(r["exercise_id"])] = {
                            "name": r["name"],
                            "primary_equipment": r["primary_equipment"],
                            "target_muscle_group": r["target_muscle_group"],
                            "body_region": r["body_region"],
                            "work_units": [],
                        }
                finally:
                    conn.close()
            except sqlite3.Error:
                pass

    def merge_custom(self, conn: sqlite3.Connection, snapshot_version: int) -> dict[int, dict[str, Any]]:
        merged = dict(self._by_id)
        rows = conn.execute(
            """
            SELECT exercise_id, name, primary_equipment, target_muscle_group, body_region, work_units_json
            FROM snapshot_custom_exercises
            WHERE snapshot_version = ?
            """,
            (snapshot_version,),
        ).fetchall()
        for r in rows:
            try:
                units = json.loads(r["work_units_json"] or "[]")
            except Exception:
                units = []
            merged[int(r["exercise_id"])] = {
                "name": r["name"],
                "primary_equipment": r["primary_equipment"],
                "target_muscle_group": r["target_muscle_group"],
                "body_region": r["body_region"],
                "work_units": units if isinstance(units, list) else [],
            }
        return merged


class TrainingQueryService:
    """Read-only query engine over versioned ToastLift training snapshots."""

    def __init__(self, store: SyncStore) -> None:
        self.store = store
        self._catalog = CatalogLookup(store.config.catalog_db_path)

    def _load_filtered_workouts(
        self,
        conn: sqlite3.Connection,
        snapshot_version: int,
        *,
        location_mode_id: Optional[int] = None,
        template_id: Optional[str] = None,
        focus_key: Optional[str] = None,
        exercise_id: Optional[int] = None,
    ) -> list[sqlite3.Row]:
        clauses = ["w.snapshot_version = ?"]
        params: list[Any] = [snapshot_version]
        if location_mode_id is not None:
            clauses.append("w.location_mode_id = ?")
            params.append(int(location_mode_id))
        if template_id:
            clauses.append("w.template_id = ?")
            params.append(template_id)
        if focus_key:
            clauses.append("w.focus_key = ?")
            params.append(focus_key)
        if exercise_id is not None:
            clauses.append(
                "EXISTS (SELECT 1 FROM snapshot_workout_exercises we "
                "WHERE we.snapshot_version = w.snapshot_version "
                "AND we.performed_workout_id = w.performed_workout_id "
                "AND we.exercise_id = ?)"
            )
            params.append(int(exercise_id))
        sql = f"""
            SELECT w.*
            FROM snapshot_workouts w
            WHERE {' AND '.join(clauses)}
            ORDER BY COALESCE(w.completed_at_epoch_us, 0) DESC, w.performed_workout_id DESC
        """
        return conn.execute(sql, params).fetchall()

    def _compute_window(
        self,
        workouts: list[sqlite3.Row],
        tz: ZoneInfo,
        *,
        weeks: Optional[int] = None,
        from_date: Optional[str] = None,
        to_date: Optional[str] = None,
        anchor_today: Optional[date] = None,
    ) -> tuple[Optional[date], Optional[date], date]:
        today = anchor_today or datetime.now(tz).date()
        parsed_from = _parse_iso_date(from_date)
        parsed_to = _parse_iso_date(to_date)

        if parsed_from is not None or parsed_to is not None:
            end_d = parsed_to or today
            if parsed_from is not None:
                start_d = parsed_from
            elif weeks is not None and weeks > 0:
                start_d = _monday_of(end_d) - timedelta(weeks=weeks - 1)
            else:
                start_d = end_d - timedelta(days=27)
            return start_d, end_d, today

        if weeks is not None and weeks > 0:
            end_d = today
            start_d = _monday_of(end_d) - timedelta(weeks=weeks - 1)
            return start_d, end_d, today

        # All time: derive from workouts if any exist.
        dates = [
            d
            for d in (_to_local_date(w["started_at_utc"], tz) for w in workouts)
            if d is not None
        ]
        if not dates:
            return None, None, today
        return min(dates), max(dates), today

    def get_summary(
        self,
        *,
        version: Optional[int] = None,
        weeks: Optional[int] = None,
        from_date: Optional[str] = None,
        to_date: Optional[str] = None,
        tz_name: Optional[str] = "UTC",
        location_mode_id: Optional[int] = None,
        template_id: Optional[str] = None,
        focus_key: Optional[str] = None,
        anchor_today: Optional[date] = None,
    ) -> dict[str, Any]:
        snap, pinned = self.store.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        tz, resolved_tz = _resolve_zone(tz_name)

        conn = self.store.connect()
        try:
            all_unfiltered = self._load_filtered_workouts(conn, ver)
            filtered_all_time = self._load_filtered_workouts(
                conn,
                ver,
                location_mode_id=location_mode_id,
                template_id=template_id,
                focus_key=focus_key,
            )

            start_d, end_d, today = self._compute_window(
                filtered_all_time,
                tz,
                weeks=weeks,
                from_date=from_date,
                to_date=to_date,
                anchor_today=anchor_today,
            )

            def in_range(rows: list[sqlite3.Row], s: Optional[date], e: Optional[date]) -> list[tuple[sqlite3.Row, date]]:
                out: list[tuple[sqlite3.Row, date]] = []
                for r in rows:
                    ld = _to_local_date(r["started_at_utc"], tz)
                    if ld is None:
                        continue
                    if s is not None and ld < s:
                        continue
                    if e is not None and ld > e:
                        continue
                    out.append((r, ld))
                return out

            selected = in_range(filtered_all_time, start_d, end_d)
            selected_ids = [int(r["performed_workout_id"]) for r, _ in selected]

            distinct_exercises = 0
            if selected_ids:
                placeholders = ",".join("?" for _ in selected_ids)
                row = conn.execute(
                    f"""
                    SELECT COUNT(DISTINCT exercise_id) AS c
                    FROM snapshot_workout_exercises
                    WHERE snapshot_version = ? AND performed_workout_id IN ({placeholders})
                    """,
                    [ver, *selected_ids],
                ).fetchone()
                distinct_exercises = int(row["c"]) if row else 0

            totals = {
                "completed_workouts": len(selected),
                "completed_sets": sum(int(r["completed_sets_count"]) for r, _ in selected),
                "total_sets": sum(int(r["total_sets_count"]) for r, _ in selected),
                "distinct_exercises": distinct_exercises,
                "total_duration_seconds": sum(int(r["actual_duration_seconds"]) for r, _ in selected),
            }

            # Previous equal-length period comparison when a bounded window is active.
            previous_period = None
            if start_d is not None and end_d is not None and (weeks is not None or from_date is not None or to_date is not None):
                span_days = (end_d - start_d).days + 1
                prev_end = start_d - timedelta(days=1)
                prev_start = prev_end - timedelta(days=span_days - 1)
                prev_selected = in_range(filtered_all_time, prev_start, prev_end)
                prev_totals = {
                    "completed_workouts": len(prev_selected),
                    "completed_sets": sum(int(r["completed_sets_count"]) for r, _ in prev_selected),
                    "total_sets": sum(int(r["total_sets_count"]) for r, _ in prev_selected),
                    "total_duration_seconds": sum(int(r["actual_duration_seconds"]) for r, _ in prev_selected),
                }
                previous_period = {
                    "from_date": prev_start.isoformat(),
                    "to_date": prev_end.isoformat(),
                    "totals": prev_totals,
                    "delta": {
                        "completed_workouts": totals["completed_workouts"] - prev_totals["completed_workouts"],
                        "completed_sets": totals["completed_sets"] - prev_totals["completed_sets"],
                        "total_duration_seconds": totals["total_duration_seconds"] - prev_totals["total_duration_seconds"],
                    },
                }

            # Monday-based weekly breakdown, explicitly including zero-activity gap weeks.
            weekly_breakdown: list[dict[str, Any]] = []
            if start_d is not None and end_d is not None:
                by_week: dict[date, list[sqlite3.Row]] = {}
                for r, ld in selected:
                    by_week.setdefault(_monday_of(ld), []).append(r)

                cur_mon = _monday_of(start_d)
                last_mon = _monday_of(end_d)
                current_week_mon = _monday_of(today)
                while cur_mon <= last_mon:
                    wk_end = cur_mon + timedelta(days=6)
                    wk_rows = by_week.get(cur_mon, [])
                    is_partial = (cur_mon == current_week_mon and today < wk_end) or (
                        cur_mon < start_d or wk_end > end_d
                    )
                    weekly_breakdown.append(
                        {
                            "week_start": cur_mon.isoformat(),
                            "week_end": wk_end.isoformat(),
                            "is_partial": is_partial,
                            "completed_workouts": len(wk_rows),
                            "completed_sets": sum(int(r["completed_sets_count"]) for r in wk_rows),
                            "total_duration_seconds": sum(int(r["actual_duration_seconds"]) for r in wk_rows),
                        }
                    )
                    cur_mon += timedelta(days=7)

            latest_workout = None
            if all_unfiltered:
                lw = all_unfiltered[0]
                latest_workout = {
                    "performed_workout_id": int(lw["performed_workout_id"]),
                    "title": lw["title"],
                    "started_at_utc": lw["started_at_utc"],
                    "completed_at_utc": lw["completed_at_utc"],
                    "focus_key": lw["focus_key"],
                    "location_mode_id": lw["location_mode_id"],
                    "location_mode_name": lw["location_mode_name"],
                    "template_id": lw["template_id"],
                    "template_name": lw["template_name"],
                    "exercise_count": int(lw["exercise_count"]),
                    "completed_sets_count": int(lw["completed_sets_count"]),
                    "actual_duration_seconds": int(lw["actual_duration_seconds"]),
                }

            # Filter facets from snapshot.
            loc_rows = conn.execute(
                "SELECT location_mode_id, location_key, display_name FROM snapshot_locations "
                "WHERE snapshot_version = ? ORDER BY location_mode_id",
                (ver,),
            ).fetchall()
            tpl_rows = conn.execute(
                "SELECT DISTINCT template_id, template_name FROM snapshot_workouts "
                "WHERE snapshot_version = ? AND template_id IS NOT NULL ORDER BY template_name",
                (ver,),
            ).fetchall()
            focus_rows = conn.execute(
                "SELECT DISTINCT focus_key FROM snapshot_workouts "
                "WHERE snapshot_version = ? AND focus_key IS NOT NULL ORDER BY focus_key",
                (ver,),
            ).fetchall()

            return {
                "snapshot": _snapshot_envelope(snap, pinned),
                "latest_completed_workout": latest_workout,
                "period": {
                    "from_date": start_d.isoformat() if start_d else None,
                    "to_date": end_d.isoformat() if end_d else None,
                    "tz": resolved_tz,
                    "weeks": weeks,
                    "days": ((end_d - start_d).days + 1) if (start_d and end_d) else 0,
                    "current_week_partial": any(w["is_partial"] for w in weekly_breakdown),
                },
                "totals": totals,
                "previous_period": previous_period,
                "weekly_breakdown": weekly_breakdown,
                "filters": {
                    "locations": [dict(r) for r in loc_rows],
                    "templates": [dict(r) for r in tpl_rows],
                    "focus_keys": [r["focus_key"] for r in focus_rows],
                },
            }
        finally:
            conn.close()

    def list_sessions(
        self,
        *,
        version: Optional[int] = None,
        from_date: Optional[str] = None,
        to_date: Optional[str] = None,
        tz_name: Optional[str] = "UTC",
        location_mode_id: Optional[int] = None,
        template_id: Optional[str] = None,
        focus_key: Optional[str] = None,
        exercise_id: Optional[int] = None,
        limit: int = 50,
        offset: int = 0,
    ) -> dict[str, Any]:
        snap, pinned = self.store.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        tz, _ = _resolve_zone(tz_name)
        s_date = _parse_iso_date(from_date)
        e_date = _parse_iso_date(to_date)

        conn = self.store.connect()
        try:
            rows = self._load_filtered_workouts(
                conn,
                ver,
                location_mode_id=location_mode_id,
                template_id=template_id,
                focus_key=focus_key,
                exercise_id=exercise_id,
            )
            matched: list[dict[str, Any]] = []
            for r in rows:
                ld = _to_local_date(r["started_at_utc"], tz)
                if s_date is not None and (ld is None or ld < s_date):
                    continue
                if e_date is not None and (ld is None or ld > e_date):
                    continue
                matched.append(
                    {
                        "performed_workout_id": int(r["performed_workout_id"]),
                        "title": r["title"],
                        "origin_type": r["origin_type"],
                        "location_mode_id": r["location_mode_id"],
                        "location_mode_key": r["location_mode_key"],
                        "location_mode_name": r["location_mode_name"],
                        "focus_key": r["focus_key"],
                        "started_at_utc": r["started_at_utc"],
                        "completed_at_utc": r["completed_at_utc"],
                        "actual_duration_seconds": int(r["actual_duration_seconds"]),
                        "exercise_count": int(r["exercise_count"]),
                        "completed_sets_count": int(r["completed_sets_count"]),
                        "total_sets_count": int(r["total_sets_count"]),
                        "template_id": r["template_id"],
                        "template_name": r["template_name"],
                        "template_revision": r["template_revision"],
                        "template_load_unit": r["template_load_unit"],
                    }
                )
            total = len(matched)
            clamped_offset = max(0, int(offset))
            clamped_limit = max(1, min(int(limit), 500))
            return {
                "snapshot": _snapshot_envelope(snap, pinned),
                "total": total,
                "limit": clamped_limit,
                "offset": clamped_offset,
                "sessions": matched[clamped_offset : clamped_offset + clamped_limit],
            }
        finally:
            conn.close()

    def get_session_detail(
        self,
        performed_workout_id: int,
        *,
        version: Optional[int] = None,
    ) -> dict[str, Any]:
        snap, pinned = self.store.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        conn = self.store.connect()
        try:
            w = conn.execute(
                """
                SELECT * FROM snapshot_workouts
                WHERE snapshot_version = ? AND performed_workout_id = ?
                """,
                (ver, int(performed_workout_id)),
            ).fetchone()
            if w is None:
                raise SnapshotNotFoundError(
                    f"Workout {performed_workout_id} not found in snapshot v{ver}."
                )

            tpl_snap = conn.execute(
                """
                SELECT * FROM snapshot_template_sessions
                WHERE snapshot_version = ? AND started_at_utc = ?
                """,
                (ver, w["started_at_utc"]),
            ).fetchone()
            template_snapshot = None
            if tpl_snap is not None and w["origin_type"] == "exercise_template":
                template_snapshot = {
                    "template_id": tpl_snap["template_id"],
                    "template_name": tpl_snap["template_name"],
                    "revision": int(tpl_snap["revision"]),
                    "scope_key": tpl_snap["scope_key"],
                    "focus_key": tpl_snap["focus_key"],
                    "load_unit": tpl_snap["load_unit"],
                    "saved_order": json.loads(tpl_snap["saved_ids_json"]),
                    "starting_order": json.loads(tpl_snap["started_ids_json"]),
                }

            catalog = self._catalog.merge_custom(conn, ver)
            ex_rows = conn.execute(
                """
                SELECT * FROM snapshot_workout_exercises
                WHERE snapshot_version = ? AND performed_workout_id = ?
                ORDER BY sort_order ASC, performed_exercise_id ASC
                """,
                (ver, int(performed_workout_id)),
            ).fetchall()

            exercises: list[dict[str, Any]] = []
            for ex in ex_rows:
                set_rows = conn.execute(
                    """
                    SELECT * FROM snapshot_workout_sets
                    WHERE snapshot_version = ? AND performed_workout_id = ? AND performed_exercise_id = ?
                    ORDER BY set_number ASC
                    """,
                    (ver, int(performed_workout_id), int(ex["performed_exercise_id"])),
                ).fetchall()
                cat_info = catalog.get(int(ex["exercise_id"]), {})
                exercises.append(
                    {
                        "performed_exercise_id": int(ex["performed_exercise_id"]),
                        "sort_order": int(ex["sort_order"]),
                        "exercise_id": int(ex["exercise_id"]),
                        "exercise_name": ex["exercise_name"],
                        "primary_equipment": cat_info.get("primary_equipment"),
                        "target_muscle_group": cat_info.get("target_muscle_group"),
                        "intensity_category": ex["intensity_category"],
                        "last_set_reps_in_reserve": ex["last_set_reps_in_reserve"],
                        "last_set_rpe": ex["last_set_rpe"],
                        "completed_sets_count": int(ex["completed_sets_count"]),
                        "total_sets_count": int(ex["total_sets_count"]),
                        "sets": [
                            {
                                "set_number": int(s["set_number"]),
                                "target_reps": s["target_reps"],
                                "recommended_reps": s["recommended_reps"],
                                "recommended_weight_value": s["recommended_weight_value"],
                                "set_rir": s["set_rir"],
                                "actual_reps": s["actual_reps"],
                                "weight_value": s["weight_value"],
                                "is_completed": bool(s["is_completed"]),
                                "recommendation_source": s["recommendation_source"],
                                "recommendation_confidence": s["recommendation_confidence"],
                                "completed_at_utc": s["completed_at_utc"],
                                "work_unit_values": _parse_work_units_json(s["work_unit_values_json"]),
                            }
                            for s in set_rows
                        ],
                    }
                )

            return {
                "snapshot": _snapshot_envelope(snap, pinned),
                "session": {
                    "performed_workout_id": int(w["performed_workout_id"]),
                    "title": w["title"],
                    "origin_type": w["origin_type"],
                    "location_mode_id": w["location_mode_id"],
                    "location_mode_key": w["location_mode_key"],
                    "location_mode_name": w["location_mode_name"],
                    "focus_key": w["focus_key"],
                    "started_at_utc": w["started_at_utc"],
                    "completed_at_utc": w["completed_at_utc"],
                    "actual_duration_seconds": int(w["actual_duration_seconds"]),
                    "completed_sets_count": int(w["completed_sets_count"]),
                    "total_sets_count": int(w["total_sets_count"]),
                    "template_snapshot": template_snapshot,
                    "exercises": exercises,
                },
            }
        finally:
            conn.close()

    def list_exercises(
        self,
        *,
        version: Optional[int] = None,
        from_date: Optional[str] = None,
        to_date: Optional[str] = None,
        tz_name: Optional[str] = "UTC",
        location_mode_id: Optional[int] = None,
        template_id: Optional[str] = None,
        focus_key: Optional[str] = None,
    ) -> dict[str, Any]:
        snap, pinned = self.store.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        tz, _ = _resolve_zone(tz_name)
        s_date = _parse_iso_date(from_date)
        e_date = _parse_iso_date(to_date)

        conn = self.store.connect()
        try:
            catalog = self._catalog.merge_custom(conn, ver)
            workouts = self._load_filtered_workouts(
                conn,
                ver,
                location_mode_id=location_mode_id,
                template_id=template_id,
                focus_key=focus_key,
            )
            valid_wids: set[int] = set()
            workout_started: dict[int, str] = {}
            for w in workouts:
                ld = _to_local_date(w["started_at_utc"], tz)
                if s_date is not None and (ld is None or ld < s_date):
                    continue
                if e_date is not None and (ld is None or ld > e_date):
                    continue
                wid = int(w["performed_workout_id"])
                valid_wids.add(wid)
                workout_started[wid] = w["started_at_utc"]

            if not valid_wids:
                return {"snapshot": _snapshot_envelope(snap, pinned), "exercises": []}

            placeholders = ",".join("?" for _ in valid_wids)
            ex_rows = conn.execute(
                f"""
                SELECT performed_workout_id, exercise_id, exercise_name, completed_sets_count, total_sets_count
                FROM snapshot_workout_exercises
                WHERE snapshot_version = ? AND performed_workout_id IN ({placeholders})
                """,
                [ver, *valid_wids],
            ).fetchall()

            agg: dict[int, dict[str, Any]] = {}
            for r in ex_rows:
                ex_id = int(r["exercise_id"])
                wid = int(r["performed_workout_id"])
                started = workout_started[wid]
                entry = agg.get(ex_id)
                if entry is None:
                    cat = catalog.get(ex_id, {})
                    entry = {
                        "exercise_id": ex_id,
                        "exercise_name": cat.get("name") or r["exercise_name"],
                        "primary_equipment": cat.get("primary_equipment"),
                        "target_muscle_group": cat.get("target_muscle_group"),
                        "body_region": cat.get("body_region"),
                        "sessions_count": 0,
                        "completed_sets": 0,
                        "total_sets": 0,
                        "last_performed_at_utc": started,
                        "_wids": set(),
                    }
                    agg[ex_id] = entry
                if wid not in entry["_wids"]:
                    entry["_wids"].add(wid)
                    entry["sessions_count"] += 1
                entry["completed_sets"] += int(r["completed_sets_count"])
                entry["total_sets"] += int(r["total_sets_count"])
                if started > entry["last_performed_at_utc"]:
                    entry["last_performed_at_utc"] = started

            items = []
            for entry in agg.values():
                entry.pop("_wids", None)
                items.append(entry)
            items.sort(key=lambda x: (-x["completed_sets"], -x["sessions_count"], x["exercise_name"].lower()))
            return {
                "snapshot": _snapshot_envelope(snap, pinned),
                "exercises": items,
            }
        finally:
            conn.close()

    def _classify_series_key(
        self,
        ex_name: str,
        equipment: Optional[str],
        work_unit_defs: list[dict[str, Any]],
        day: str,
        intensity: str,
        load_unit: Optional[str],
        set_row: dict[str, Any],
    ) -> tuple[str, str, Optional[str], str, Optional[str], Optional[str]]:
        """Mirror TemplateProgress.kt seriesKey rules."""
        unit_label = "kg" if load_unit == "metric" else ("lb" if load_unit == "imperial" else None)
        wuv = set_row["work_unit_values"]
        if wuv:
            primary = None
            for u in work_unit_defs:
                if u.get("is_primary") and u.get("key") in wuv:
                    primary = u
                    break
            if primary is None:
                non_primary = [u for u in work_unit_defs if u.get("key") in wuv]
                if len(non_primary) == 1 and not any(u.get("is_primary") for u in work_unit_defs):
                    primary = non_primary[0]
            if primary is not None and _parse_float(wuv.get(primary["key"])) is not None:
                return (
                    day,
                    intensity,
                    equipment,
                    "work",
                    primary.get("unit_label") or primary.get("label"),
                    primary["key"],
                )
            return (day, intensity, equipment, "recorded", None, ",".join(sorted(wuv.keys())))

        reps = set_row["actual_reps"]
        weight = _parse_float(set_row["weight_value"])
        has_rep_signal = reps is not None and int(reps) > 0
        assisted = is_counterweight(ex_name, equipment)

        if not has_rep_signal:
            return (day, intensity, equipment, "recorded", None, None)
        if assisted and weight is not None and weight >= 0.0:
            return (day, intensity, equipment, "assistance", unit_label, None)
        if assisted or equipment is None:
            return (day, intensity, equipment, "recorded", None, None)
        if weight is not None and weight > 0.0:
            return (day, intensity, equipment, "estimated_max", unit_label, None)
        if weight == 0.0 or (weight is None and equipment in BODYWEIGHT_EQUIPMENT):
            return (day, intensity, equipment, "reps", "reps", None)
        return (day, intensity, equipment, "recorded", None, None)

    def get_exercise_trends(
        self,
        exercise_id: int,
        *,
        version: Optional[int] = None,
        from_date: Optional[str] = None,
        to_date: Optional[str] = None,
        tz_name: Optional[str] = "UTC",
        location_mode_id: Optional[int] = None,
        template_id: Optional[str] = None,
        focus_key: Optional[str] = None,
    ) -> dict[str, Any]:
        """Chronological progression series following ToastLift's progress rules."""
        snap, pinned = self.store.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        tz, _ = _resolve_zone(tz_name)
        s_date = _parse_iso_date(from_date)
        e_date = _parse_iso_date(to_date)

        conn = self.store.connect()
        try:
            catalog = self._catalog.merge_custom(conn, ver)
            prof_row = conn.execute(
                "SELECT units FROM snapshot_profiles WHERE snapshot_version = ?",
                (ver,),
            ).fetchone()
            profile_units = prof_row["units"] if prof_row is not None else None

            workouts = self._load_filtered_workouts(
                conn,
                ver,
                location_mode_id=location_mode_id,
                template_id=template_id,
                focus_key=focus_key,
                exercise_id=int(exercise_id),
            )
            # Chronological oldest -> newest for trend charts.
            workouts_asc = list(reversed(workouts))

            cat_info = catalog.get(int(exercise_id), {})
            work_unit_defs = cat_info.get("work_units") or []
            resolved_name = cat_info.get("name")
            equipment = cat_info.get("primary_equipment")

            series_map: dict[tuple[str, str, Optional[str], str, Optional[str], Optional[str]], list[dict[str, Any]]] = {}

            for w in workouts_asc:
                ld = _to_local_date(w["started_at_utc"], tz)
                if s_date is not None and (ld is None or ld < s_date):
                    continue
                if e_date is not None and (ld is None or ld > e_date):
                    continue
                wid = int(w["performed_workout_id"])
                load_unit = w["template_load_unit"] or profile_units
                day = w["template_focus"] or w["focus_key"] or "unscoped"

                ex_rows = conn.execute(
                    """
                    SELECT performed_exercise_id, exercise_name, intensity_category,
                           last_set_reps_in_reserve, last_set_rpe
                    FROM snapshot_workout_exercises
                    WHERE snapshot_version = ? AND performed_workout_id = ? AND exercise_id = ?
                    ORDER BY sort_order ASC
                    """,
                    (ver, wid, int(exercise_id)),
                ).fetchall()

                for ex in ex_rows:
                    if resolved_name is None:
                        resolved_name = ex["exercise_name"]
                    intensity = ex["intensity_category"] or "STANDARD"
                    set_rows = conn.execute(
                        """
                        SELECT set_number, actual_reps, weight_value, is_completed,
                               recommended_reps, recommended_weight_value, work_unit_values_json, set_rir
                        FROM snapshot_workout_sets
                        WHERE snapshot_version = ? AND performed_workout_id = ? AND performed_exercise_id = ?
                          AND is_completed = 1
                        ORDER BY set_number ASC
                        """,
                        (ver, wid, int(ex["performed_exercise_id"])),
                    ).fetchall()
                    if not set_rows:
                        continue

                    parsed_sets = [
                        {
                            "set_number": int(sr["set_number"]),
                            "set_rir": sr["set_rir"],
                            "actual_reps": sr["actual_reps"],
                            "weight_value": sr["weight_value"],
                            "recommended_reps": sr["recommended_reps"],
                            "recommended_weight_value": sr["recommended_weight_value"],
                            "work_unit_values": _parse_work_units_json(sr["work_unit_values_json"]),
                        }
                        for sr in set_rows
                    ]

                    grouped: dict[tuple[str, str, Optional[str], str, Optional[str], Optional[str]], list[dict[str, Any]]] = {}
                    for ps in parsed_sets:
                        skey = self._classify_series_key(
                            ex["exercise_name"],
                            equipment,
                            work_unit_defs,
                            day,
                            intensity,
                            load_unit,
                            ps,
                        )
                        grouped.setdefault(skey, []).append(ps)

                    for skey, group in grouped.items():
                        _, _, _, measure, _, protocol = skey
                        value: Optional[float] = None
                        best_set: Optional[dict[str, Any]] = None
                        assistance_by_reps: dict[int, float] = {}

                        if measure == "estimated_max":
                            working = filter_working_sets(group, is_assisted=False)
                            best = max(
                                working,
                                key=lambda s: (
                                    estimated_one_rep_max(float(s["weight_value"]), int(s["actual_reps"])),
                                    -int(s["set_number"]),
                                ),
                            )
                            value = round(
                                estimated_one_rep_max(float(best["weight_value"]), int(best["actual_reps"])),
                                2,
                            )
                            best_set = {
                                "set_number": best["set_number"],
                                "weight_value": best["weight_value"],
                                "actual_reps": best["actual_reps"],
                            }
                        elif measure == "assistance":
                            by_reps: dict[int, list[float]] = {}
                            for s in group:
                                by_reps.setdefault(int(s["actual_reps"]), []).append(float(s["weight_value"]))
                            assistance_by_reps = {r: min(ws) for r, ws in by_reps.items()}
                        elif measure == "reps":
                            value = float(max(int(s["actual_reps"]) for s in group))
                        elif measure == "work" and protocol is not None:
                            vals = [float(s["work_unit_values"][protocol]) for s in group]
                            additive = (
                                protocol.startswith("distance")
                                or protocol.startswith("duration")
                                or protocol in ADDITIVE_WORK_PROTOCOLS
                                or any(
                                    u.get("key") == protocol and u.get("value_type") in ("duration", "distance")
                                    for u in work_unit_defs
                                )
                            )
                            if additive or len(vals) == 1:
                                value = round(sum(vals), 3)

                        point = {
                            "performed_workout_id": wid,
                            "title": w["title"],
                            "started_at_utc": w["started_at_utc"],
                            "completed_at_utc": w["completed_at_utc"],
                            "location_mode_id": w["location_mode_id"],
                            "location_mode_name": w["location_mode_name"],
                            "template_id": w["template_id"],
                            "template_name": w["template_name"],
                            "value": value,
                            "best_set": best_set,
                            "assistance_by_reps": {str(k): v for k, v in sorted(assistance_by_reps.items())},
                            "last_set_reps_in_reserve": ex["last_set_reps_in_reserve"],
                            "last_set_rpe": ex["last_set_rpe"],
                            "completed_sets_count": len(group),
                        }
                        series_map.setdefault(skey, []).append(point)

            series_list: list[dict[str, Any]] = []
            for skey, points in series_map.items():
                day, intensity, eq, measure, unit, protocol = skey
                comparable = (unit is not None) and (measure != "recorded")
                common_reps: Optional[int] = None
                delta: Optional[dict[str, Any]] = None

                if len(points) >= 2 and comparable:
                    if measure == "assistance":
                        first_keys = {int(k) for k in points[0]["assistance_by_reps"].keys()}
                        last_keys = {int(k) for k in points[-1]["assistance_by_reps"].keys()}
                        shared = first_keys & last_keys
                        if shared:
                            common_reps = max(shared)
                            first_val = points[0]["assistance_by_reps"][str(common_reps)]
                            last_val = points[-1]["assistance_by_reps"][str(common_reps)]
                            diff = round(last_val - first_val, 3)
                            pct = round((diff * 100.0 / first_val), 2) if first_val > 0 else None
                            delta = {"difference": diff, "percent": pct, "at_reps": common_reps}
                    else:
                        first_val = points[0]["value"]
                        last_val = points[-1]["value"]
                        if first_val is not None and last_val is not None:
                            diff = round(last_val - first_val, 3)
                            pct = round((diff * 100.0 / first_val), 2) if first_val > 0 else None
                            delta = {"difference": diff, "percent": pct}

                series_list.append(
                    {
                        "key": {
                            "exercise_id": int(exercise_id),
                            "day": day,
                            "intensity_category": intensity,
                            "equipment": eq,
                            "measure": measure,
                            "unit": unit,
                            "protocol": protocol,
                            "comparable": comparable,
                        },
                        "common_reps": common_reps,
                        "delta": delta,
                        "points": points,
                    }
                )

            return {
                "snapshot": _snapshot_envelope(snap, pinned),
                "exercise": {
                    "exercise_id": int(exercise_id),
                    "exercise_name": resolved_name or f"Exercise #{exercise_id}",
                    "primary_equipment": equipment,
                    "target_muscle_group": cat_info.get("target_muscle_group"),
                    "body_region": cat_info.get("body_region"),
                },
                "series": series_list,
            }
        finally:
            conn.close()

    def list_templates(self, *, version: Optional[int] = None) -> dict[str, Any]:
        snap, pinned = self.store.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        conn = self.store.connect()
        try:
            et_rows = conn.execute(
                """
                SELECT * FROM snapshot_exercise_templates
                WHERE snapshot_version = ?
                ORDER BY scope_key ASC, is_archived ASC, is_shared_default DESC, name ASC
                """,
                (ver,),
            ).fetchall()
            wt_rows = conn.execute(
                """
                SELECT * FROM snapshot_workout_templates
                WHERE snapshot_version = ?
                ORDER BY name ASC, template_id ASC
                """,
                (ver,),
            ).fetchall()
            ts_count = conn.execute(
                "SELECT COUNT(*) AS c FROM snapshot_template_sessions WHERE snapshot_version = ?",
                (ver,),
            ).fetchone()["c"]
            return {
                "snapshot": _snapshot_envelope(snap, pinned),
                "exercise_templates": [
                    {
                        "scope_key": r["scope_key"],
                        "template_id": r["template_id"],
                        "name": r["name"],
                        "revision": int(r["revision"]),
                        "is_archived": bool(r["is_archived"]),
                        "is_shared_default": bool(r["is_shared_default"]),
                        "assigned_days": json.loads(r["assigned_days_json"]),
                        "exercise_ids": json.loads(r["exercise_ids_json"]),
                        "revisions": json.loads(r["revisions_json"]),
                    }
                    for r in et_rows
                ],
                "workout_templates": [
                    {
                        "template_id": int(r["template_id"]),
                        "name": r["name"],
                        "focus_key": r["focus_key"],
                        "location_mode_id": r["location_mode_id"],
                        "location_mode_name": r["location_mode_name"],
                        "estimated_minutes": r["estimated_minutes"],
                        "exercise_count": int(r["exercise_count"]),
                    }
                    for r in wt_rows
                ],
                "linked_template_session_count": int(ts_count),
            }
        finally:
            conn.close()
