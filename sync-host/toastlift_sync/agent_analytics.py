"""Token-efficient, deterministic analytics service for LLM agents (MCP + HTTP API)."""

from __future__ import annotations

from datetime import date, datetime, timedelta, timezone
import json
import math
import sqlite3
from typing import Any, Optional
from zoneinfo import ZoneInfo

from .analytics import (
    ADDITIVE_WORK_PROTOCOLS,
    TrainingQueryService,
    _monday_of,
    _parse_iso_date,
    _parse_work_units_json,
    _resolve_zone,
    _to_local_date,
    estimated_one_rep_max,
    filter_working_sets,
    is_counterweight,
)
from .store import SnapshotNotFoundError, SyncStore
from .validation import ValidationError, parse_utc_timestamp

VALID_DETAILS = frozenset({"brief", "standard", "detailed"})
VALID_QUERY_MODES = frozenset({"sessions", "sets", "prs", "plateaus"})
MACHINE_OR_CABLE = frozenset({"machine", "cable", "pulley"})


def _normalize_detail(detail: Optional[str]) -> str:
    d = (detail or "standard").strip().lower()
    if d not in VALID_DETAILS:
        raise ValidationError(f"detail must be one of {sorted(VALID_DETAILS)}, got {detail!r}.")
    return d


def _fmt_num(val: Optional[float]) -> str:
    if val is None:
        return "?"
    if abs(val - round(val)) < 1e-6:
        return str(int(round(val)))
    return f"{val:.1f}".rstrip("0").rstrip(".")


def _unit_label(raw_unit: Optional[str]) -> str:
    if not raw_unit:
        return "lb"
    u = raw_unit.strip().lower()
    if u in ("metric", "kg", "kgs", "kilograms"):
        return "kg"
    if u in ("imperial", "lb", "lbs", "pounds"):
        return "lb"
    return u


def _format_set_compact(s: dict[str, Any], *, include_rx: bool = False) -> str:
    w = s.get("weight_value")
    r = s.get("actual_reps")
    wuv = s.get("work_unit_values") or {}
    parts: list[str] = []
    if w is not None and r is not None:
        parts.append(f"{_fmt_num(float(w))}x{int(r)}")
    elif r is not None:
        parts.append(f"BWx{int(r)}")
    elif wuv:
        parts.append(" ".join(f"{k}={v}" for k, v in sorted(wuv.items())))
    else:
        parts.append("logged")

    rir = s.get("set_rir")
    if rir is not None:
        parts.append(f"@RIR{int(rir)}")
    if not s.get("is_completed", True):
        parts.append("[incomplete]")
    if include_rx:
        rx_w = s.get("recommended_weight_value")
        rx_r = s.get("recommended_reps")
        if rx_w is not None and rx_r is not None:
            parts.append(f"(rx {_fmt_num(float(rx_w))}x{int(rx_r)})")
        elif rx_r is not None:
            parts.append(f"(rx {int(rx_r)})")
    return " ".join(parts)


def _format_prescribed_summary(sets: list[dict[str, Any]]) -> Optional[str]:
    rx_pairs: list[str] = []
    for s in sets:
        rx_w = s.get("recommended_weight_value")
        rx_r = s.get("recommended_reps")
        target_reps = (s.get("target_reps") or "").strip()
        if rx_w is not None and (rx_r is not None or target_reps):
            rep_s = str(int(rx_r)) if rx_r is not None else target_reps
            rx_pairs.append(f"{_fmt_num(float(rx_w))}x{rep_s}")
        elif rx_r is not None:
            rx_pairs.append(f"{int(rx_r)} reps")
        elif target_reps:
            rx_pairs.append(f"{target_reps} reps")
    if not rx_pairs:
        return None
    if len(set(rx_pairs)) == 1:
        return f"{len(rx_pairs)}x {rx_pairs[0]}"
    return ", ".join(rx_pairs)


def _compute_exercise_metric(
    name: str,
    equipment: Optional[str],
    sets: list[dict[str, Any]],
) -> dict[str, Any]:
    completed = [s for s in sets if s.get("is_completed")]
    assisted = is_counterweight(name, equipment)
    if assisted:
        weighted = [
            s for s in completed
            if s.get("weight_value") is not None and (s.get("actual_reps") or 0) > 0
        ]
        if not weighted:
            return {"metric": "assistance_lower_is_better", "value": None, "top_set": None}
        best = min(weighted, key=lambda s: (float(s["weight_value"]), -int(s["actual_reps"])))
        return {
            "metric": "assistance_lower_is_better",
            "value": round(float(best["weight_value"]), 2),
            "top_set": _format_set_compact(best),
            "top_weight": float(best["weight_value"]),
            "top_reps": int(best["actual_reps"]),
        }

    weighted = [
        s for s in completed
        if s.get("weight_value") is not None
        and float(s["weight_value"]) > 0
        and (s.get("actual_reps") or 0) > 0
    ]
    if weighted:
        working = filter_working_sets(weighted, is_assisted=False)
        best = max(
            working,
            key=lambda s: (
                estimated_one_rep_max(float(s["weight_value"]), int(s["actual_reps"])),
                -int(s.get("set_number") or 0),
            ),
        )
        e1rm = round(estimated_one_rep_max(float(best["weight_value"]), int(best["actual_reps"])), 1)
        return {
            "metric": "e1rm",
            "value": e1rm,
            "top_set": _format_set_compact(best),
            "top_weight": float(best["weight_value"]),
            "top_reps": int(best["actual_reps"]),
        }

    rep_only = [s for s in completed if (s.get("actual_reps") or 0) > 0]
    if rep_only:
        best = max(rep_only, key=lambda s: int(s["actual_reps"]))
        return {
            "metric": "reps",
            "value": float(best["actual_reps"]),
            "top_set": _format_set_compact(best),
            "top_weight": None,
            "top_reps": int(best["actual_reps"]),
        }

    # Check work units (e.g., hold_sec, meters)
    for s in completed:
        wuv = s.get("work_unit_values") or {}
        for k, v in wuv.items():
            try:
                num = float(v)
                if math.isfinite(num):
                    return {"metric": f"work:{k}", "value": round(num, 2), "top_set": _format_set_compact(s)}
            except (TypeError, ValueError):
                continue

    return {"metric": "none", "value": None, "top_set": None}


def _compute_trend(values: list[float], *, lower_is_better: bool = False) -> str:
    if len(values) < 2:
        return "insufficient_data"
    first, last = values[0], values[-1]
    if first == 0:
        return "flat"
    pct = (last - first) / abs(first)
    if abs(pct) < 0.025:
        return "flat"
    improved = (pct < 0) if lower_is_better else (pct > 0)
    return "up" if improved else "down"


def _iso_to_dt(ts: Optional[str]) -> Optional[datetime]:
    parsed = parse_utc_timestamp(ts)
    if not parsed:
        return None
    return datetime.fromisoformat(parsed[0].replace("Z", "+00:00"))


def _local_date_str(ts_utc: Optional[str], tz: ZoneInfo) -> Optional[str]:
    if not ts_utc:
        return None
    d = _to_local_date(ts_utc, tz)
    return d.isoformat() if d else None


def _age_seconds(ts_utc: Optional[str], now_dt: datetime) -> Optional[int]:
    dt = _iso_to_dt(ts_utc)
    if dt is None:
        return None
    return max(0, int((now_dt - dt).total_seconds()))


class AgentAnalyticsService:
    """Shared deterministic analytics engine for LLM agents (MCP and /v1/agent/*)."""

    def __init__(
        self,
        store: SyncStore,
        queries: Optional[TrainingQueryService] = None,
    ) -> None:
        self.store = store
        self.queries = queries or TrainingQueryService(store)

    def _freshness(
        self,
        snap: Optional[dict[str, Any]],
        *,
        live: Optional[dict[str, Any]] = None,
        now_dt: Optional[datetime] = None,
    ) -> dict[str, Any]:
        now = now_dt or datetime.now(timezone.utc)
        out: dict[str, Any] = {
            "snapshot_version": snap["snapshot_version"] if snap else None,
            "snapshot_exported_at_utc": snap["exported_at_utc"] if snap else None,
            "snapshot_age_seconds": _age_seconds(snap["exported_at_utc"], now) if snap else None,
            "live_workout_active": live is not None,
        }
        if live is not None:
            out["live_state"] = live["state"]
            out["live_updated_at_utc"] = live["updated_at_utc"]
            out["live_age_seconds"] = live["age_seconds"]
            out["live_is_stale"] = live["is_stale"]
        return out

    def _default_units(self, conn: sqlite3.Connection, ver: int) -> str:
        row = conn.execute(
            "SELECT units FROM snapshot_profiles WHERE snapshot_version = ?",
            (ver,),
        ).fetchone()
        return _unit_label(row["units"] if row else None)

    def _load_workout_exercises_and_sets(
        self,
        conn: sqlite3.Connection,
        ver: int,
        workout_id: int,
        catalog: dict[int, dict[str, Any]],
    ) -> list[dict[str, Any]]:
        ex_rows = conn.execute(
            """
            SELECT * FROM snapshot_workout_exercises
            WHERE snapshot_version = ? AND performed_workout_id = ?
            ORDER BY sort_order ASC, performed_exercise_id ASC
            """,
            (ver, workout_id),
        ).fetchall()
        exercises: list[dict[str, Any]] = []
        for ex in ex_rows:
            ex_id = int(ex["exercise_id"])
            meta = catalog.get(ex_id, {})
            set_rows = conn.execute(
                """
                SELECT set_number, target_reps, recommended_reps, recommended_weight_value,
                       actual_reps, weight_value, is_completed, completed_at_utc,
                       work_unit_values_json, set_rir
                FROM snapshot_workout_sets
                WHERE snapshot_version = ? AND performed_workout_id = ? AND performed_exercise_id = ?
                ORDER BY set_number ASC
                """,
                (ver, workout_id, int(ex["performed_exercise_id"])),
            ).fetchall()
            sets = [
                {
                    "set_number": int(sr["set_number"]),
                    "target_reps": sr["target_reps"],
                    "recommended_reps": sr["recommended_reps"],
                    "recommended_weight_value": sr["recommended_weight_value"],
                    "actual_reps": sr["actual_reps"],
                    "weight_value": sr["weight_value"],
                    "is_completed": bool(sr["is_completed"]),
                    "completed_at_utc": sr["completed_at_utc"],
                    "work_unit_values": _parse_work_units_json(sr["work_unit_values_json"]),
                    "set_rir": sr["set_rir"],
                }
                for sr in set_rows
            ]
            exercises.append(
                {
                    "sort_order": int(ex["sort_order"]),
                    "exercise_id": ex_id,
                    "exercise_name": ex["exercise_name"],
                    "target_muscle_group": meta.get("target_muscle_group"),
                    "body_region": meta.get("body_region"),
                    "equipment": meta.get("primary_equipment"),
                    "intensity_category": ex["intensity_category"] or "STANDARD",
                    "last_set_reps_in_reserve": ex["last_set_reps_in_reserve"],
                    "sets": sets,
                }
            )
        return exercises

    def _load_exercise_history_before(
        self,
        conn: sqlite3.Connection,
        ver: int,
        exercise_id: int,
        exercise_name: str,
        equipment: Optional[str],
        *,
        before_epoch_us: Optional[int] = None,
        exclude_workout_id: Optional[int] = None,
        tz: ZoneInfo,
    ) -> list[dict[str, Any]]:
        """Load historical completed appearances of an exercise (chronological oldest -> newest)."""
        sql = """
            SELECT w.performed_workout_id, w.title, w.started_at_utc, w.started_at_epoch_us,
                   w.completed_at_utc, w.location_mode_id, w.location_mode_name,
                   w.focus_key, w.template_load_unit,
                   e.performed_exercise_id, e.exercise_name, e.intensity_category,
                   e.last_set_reps_in_reserve
            FROM snapshot_workout_exercises e
            JOIN snapshot_workouts w
              ON w.snapshot_version = e.snapshot_version
             AND w.performed_workout_id = e.performed_workout_id
            WHERE e.snapshot_version = ? AND e.exercise_id = ?
        """
        params: list[Any] = [ver, int(exercise_id)]
        if before_epoch_us is not None:
            sql += " AND (w.started_at_epoch_us IS NULL OR w.started_at_epoch_us < ?)"
            params.append(int(before_epoch_us))
        if exclude_workout_id is not None:
            sql += " AND w.performed_workout_id != ?"
            params.append(int(exclude_workout_id))
        sql += " ORDER BY w.started_at_epoch_us ASC, w.performed_workout_id ASC"

        rows = conn.execute(sql, params).fetchall()
        history: list[dict[str, Any]] = []
        for r in rows:
            wid = int(r["performed_workout_id"])
            pe_id = int(r["performed_exercise_id"])
            set_rows = conn.execute(
                """
                SELECT set_number, actual_reps, weight_value, is_completed,
                       recommended_reps, recommended_weight_value,
                       work_unit_values_json, set_rir
                FROM snapshot_workout_sets
                WHERE snapshot_version = ? AND performed_workout_id = ? AND performed_exercise_id = ?
                  AND is_completed = 1
                ORDER BY set_number ASC
                """,
                (ver, wid, pe_id),
            ).fetchall()
            if not set_rows:
                continue
            sets = [
                {
                    "set_number": int(sr["set_number"]),
                    "actual_reps": sr["actual_reps"],
                    "weight_value": sr["weight_value"],
                    "is_completed": True,
                    "recommended_reps": sr["recommended_reps"],
                    "recommended_weight_value": sr["recommended_weight_value"],
                    "work_unit_values": _parse_work_units_json(sr["work_unit_values_json"]),
                    "set_rir": sr["set_rir"],
                }
                for sr in set_rows
            ]
            metric = _compute_exercise_metric(exercise_name, equipment, sets)
            history.append(
                {
                    "workout_id": wid,
                    "title": r["title"],
                    "date": _local_date_str(r["started_at_utc"], tz),
                    "started_at_utc": r["started_at_utc"],
                    "location_mode_id": r["location_mode_id"],
                    "location": r["location_mode_name"],
                    "intensity": r["intensity_category"] or "STANDARD",
                    "last_set_rir": r["last_set_reps_in_reserve"],
                    "sets": sets,
                    "sets_compact": [_format_set_compact(s) for s in sets],
                    "metric": metric["metric"],
                    "value": metric["value"],
                    "top_set": metric["top_set"],
                    "top_weight": metric.get("top_weight"),
                }
            )
        return history

    def _build_exercise_context(
        self,
        ex: dict[str, Any],
        history: list[dict[str, Any]],
        *,
        session_date: Optional[date],
        session_location_id: Optional[int],
        detail: str,
        is_live: bool = False,
        added_vs_template: bool = False,
    ) -> dict[str, Any]:
        sets = ex["sets"]
        completed_sets = [s for s in sets if s.get("is_completed")]
        total_sets = len(sets)
        completed_count = len(completed_sets)
        name = ex["exercise_name"]
        equipment = ex.get("equipment")
        assisted = is_counterweight(name, equipment)
        cur_metric = _compute_exercise_metric(name, equipment, sets)
        metric_kind = cur_metric["metric"]

        if completed_count == 0:
            status = "in_progress" if is_live else "skipped"
        elif completed_count < total_sets:
            status = "in_progress" if is_live else "partial"
        else:
            status = "completed"

        # Match comparable historical appearances (same metric first, prefer same location)
        same_metric = [h for h in history if h["value"] is not None and (metric_kind == "none" or h["metric"] == metric_kind)]
        comparable = [
            h for h in same_metric
            if session_location_id is None or h["location_mode_id"] == session_location_id
        ]
        location_fallback = False
        if not comparable and same_metric:
            comparable = same_metric
            location_fallback = True
        if not comparable and history:
            comparable = history

        prev = comparable[-1] if comparable else None
        all_time_pr: Optional[dict[str, Any]] = None
        pr_candidates = [h for h in comparable if h["value"] is not None]
        if pr_candidates:
            best_hist = (
                min(pr_candidates, key=lambda h: h["value"])
                if assisted
                else max(pr_candidates, key=lambda h: h["value"])
            )
            all_time_pr = {
                "value": best_hist["value"],
                "date": best_hist["date"],
                "top_set": best_hist["top_set"],
            }

        flags: list[str] = []
        if assisted:
            flags.append("assisted_counterweight_lower_is_better")
        if equipment and equipment.strip().lower() in MACHINE_OR_CABLE:
            flags.append("machine_or_cable_identity_untracked")
        if location_fallback:
            flags.append("previous_from_different_location")
        if added_vs_template:
            flags.append("added_or_substituted_vs_template")
        if status == "skipped":
            flags.append("skipped")
        elif status == "partial":
            flags.append(f"partial_sets_{completed_count}_of_{total_sets}")

        delta_obj: Optional[dict[str, Any]] = None
        if prev is not None and cur_metric["value"] is not None and prev["value"] is not None:
            diff = round(cur_metric["value"] - prev["value"], 2)
            pct = round((diff / abs(prev["value"])) * 100.0, 1) if prev["value"] else None
            improved = (diff < 0) if assisted else (diff > 0)
            delta_obj = {"diff": diff, "pct": pct, "improved": improved}
            if pct is not None and abs(pct) >= 25.0:
                flags.append("large_load_change_check_equipment")

        is_new_pr = False
        if not is_live and cur_metric["value"] is not None and all_time_pr is not None:
            if assisted:
                is_new_pr = cur_metric["value"] < all_time_pr["value"]
            else:
                is_new_pr = cur_metric["value"] > all_time_pr["value"]

        trend_vals = [h["value"] for h in comparable[-4:] if h["value"] is not None]
        if cur_metric["value"] is not None and not is_live:
            trend_vals.append(cur_metric["value"])
        trend = _compute_trend(trend_vals, lower_is_better=assisted)

        prescribed = _format_prescribed_summary(sets)

        entry: dict[str, Any] = {
            "exercise_id": ex["exercise_id"],
            "name": name,
            "muscle": ex.get("target_muscle_group"),
            "equipment": equipment,
            "status": status,
            "sets_done": f"{completed_count}/{total_sets}",
            "metric": metric_kind,
        }
        if cur_metric["value"] is not None:
            entry["value"] = cur_metric["value"]
        if cur_metric["top_set"]:
            entry["top_set"] = cur_metric["top_set"]
        if ex.get("last_set_reps_in_reserve") is not None:
            entry["last_set_rir"] = ex["last_set_reps_in_reserve"]
        if is_new_pr:
            entry["is_new_pr"] = True

        if detail == "brief":
            if prev is not None:
                entry["prev"] = {
                    "date": prev["date"],
                    "value": prev["value"],
                    "top_set": prev["top_set"],
                }
            if delta_obj is not None:
                entry["delta"] = delta_obj
            if flags:
                entry["flags"] = flags
            return entry

        # Standard and detailed
        if prescribed:
            entry["prescribed"] = prescribed
        entry["actual_sets"] = [_format_set_compact(s) for s in sets]
        if is_live:
            entry["remaining_sets"] = total_sets - completed_count
        if prev is not None:
            prev_date_obj = _parse_iso_date(prev["date"])
            days_ago = (session_date - prev_date_obj).days if (session_date and prev_date_obj) else None
            entry["previous_comparable"] = {
                "workout_id": prev["workout_id"],
                "date": prev["date"],
                "days_ago": days_ago,
                "location": prev["location"],
                "sets": prev["sets_compact"],
                "value": prev["value"],
            }
        if delta_obj is not None:
            entry["delta_vs_previous"] = delta_obj
        if all_time_pr is not None:
            entry["all_time_pr"] = all_time_pr
        entry["trend"] = trend
        if flags:
            entry["flags"] = flags
        if ex.get("notes"):
            entry["notes"] = ex["notes"]

        if detail == "detailed":
            entry["sets_detailed"] = [
                {
                    k: v
                    for k, v in s.items()
                    if v is not None and v != {} and v != ""
                }
                for s in sets
            ]
            entry["recent_history"] = [
                {
                    "workout_id": h["workout_id"],
                    "date": h["date"],
                    "location": h["location"],
                    "sets": h["sets_compact"],
                    "value": h["value"],
                    "last_set_rir": h["last_set_rir"],
                }
                for h in comparable[-5:]
            ]
        return entry

    def _resolve_workout_row(
        self,
        conn: sqlite3.Connection,
        ver: int,
        selector: str | int,
    ) -> sqlite3.Row:
        if isinstance(selector, int):
            row = conn.execute(
                "SELECT * FROM snapshot_workouts WHERE snapshot_version = ? AND performed_workout_id = ?",
                (ver, selector),
            ).fetchone()
            if row is None:
                raise SnapshotNotFoundError(f"Workout {selector} not found in snapshot v{ver}.")
            return row

        raw = str(selector or "latest").strip().lower()
        if raw in ("latest", "last", "0"):
            row = conn.execute(
                """
                SELECT * FROM snapshot_workouts
                WHERE snapshot_version = ?
                ORDER BY completed_at_epoch_us DESC, performed_workout_id DESC
                LIMIT 1
                """,
                (ver,),
            ).fetchone()
            if row is None:
                raise SnapshotNotFoundError(f"No completed workouts found in snapshot v{ver}.")
            return row
        if raw in ("previous", "prev", "-1"):
            row = conn.execute(
                """
                SELECT * FROM snapshot_workouts
                WHERE snapshot_version = ?
                ORDER BY completed_at_epoch_us DESC, performed_workout_id DESC
                LIMIT 1 OFFSET 1
                """,
                (ver,),
            ).fetchone()
            if row is None:
                raise SnapshotNotFoundError(f"No previous completed workout found in snapshot v{ver}.")
            return row
        if raw.startswith("-") and raw[1:].isdigit():
            offset = abs(int(raw))
            row = conn.execute(
                """
                SELECT * FROM snapshot_workouts
                WHERE snapshot_version = ?
                ORDER BY completed_at_epoch_us DESC, performed_workout_id DESC
                LIMIT 1 OFFSET ?
                """,
                (ver, offset),
            ).fetchone()
            if row is None:
                raise SnapshotNotFoundError(f"No workout at offset {raw} in snapshot v{ver}.")
            return row
        if raw.isdigit():
            return self._resolve_workout_row(conn, ver, int(raw))
        raise ValidationError(f"Invalid workout selector: {selector!r}. Use 'latest', 'previous', '-N', or workout_id.")

    # ── Tool 1: get_workout_context ──────────────────────────────────────────

    def get_workout_context(
        self,
        *,
        workout: str | int = "latest",
        detail: str = "standard",
        tz_name: Optional[str] = "UTC",
        version: Optional[int] = None,
    ) -> dict[str, Any]:
        norm_detail = _normalize_detail(detail)
        tz, resolved_tz = _resolve_zone(tz_name)
        snap, _ = self.store.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        live = self.store.get_live_workout()

        conn = self.store.connect()
        try:
            w = self._resolve_workout_row(conn, ver, workout)
            wid = int(w["performed_workout_id"])
            catalog = self.queries._catalog.merge_custom(conn, ver)
            units = _unit_label(w["template_load_unit"]) if w["template_load_unit"] else self._default_units(conn, ver)
            session_date = _to_local_date(w["started_at_utc"], tz)

            # Days since previous workout & previous same-focus workout
            prev_any = conn.execute(
                """
                SELECT performed_workout_id, title, started_at_utc
                FROM snapshot_workouts
                WHERE snapshot_version = ? AND performed_workout_id != ?
                  AND (started_at_epoch_us IS NULL OR started_at_epoch_us < ?)
                ORDER BY started_at_epoch_us DESC, performed_workout_id DESC
                LIMIT 1
                """,
                (ver, wid, w["started_at_epoch_us"] or 0),
            ).fetchone()
            days_since_prev = None
            if prev_any is not None and session_date:
                pd = _to_local_date(prev_any["started_at_utc"], tz)
                if pd:
                    days_since_prev = (session_date - pd).days

            days_since_same_focus = None
            prev_same_focus_id = None
            if w["focus_key"]:
                prev_focus = conn.execute(
                    """
                    SELECT performed_workout_id, started_at_utc
                    FROM snapshot_workouts
                    WHERE snapshot_version = ? AND performed_workout_id != ?
                      AND focus_key = ?
                      AND (started_at_epoch_us IS NULL OR started_at_epoch_us < ?)
                    ORDER BY started_at_epoch_us DESC, performed_workout_id DESC
                    LIMIT 1
                    """,
                    (ver, wid, w["focus_key"], w["started_at_epoch_us"] or 0),
                ).fetchone()
                if prev_focus is not None and session_date:
                    prev_same_focus_id = int(prev_focus["performed_workout_id"])
                    pfd = _to_local_date(prev_focus["started_at_utc"], tz)
                    if pfd:
                        days_since_same_focus = (session_date - pfd).days

            # Template snapshot for substitution / skipped template exercise detection
            tpl_snap = conn.execute(
                """
                SELECT template_name, saved_ids_json, started_ids_json
                FROM snapshot_template_sessions
                WHERE snapshot_version = ? AND started_at_utc = ?
                """,
                (ver, w["started_at_utc"]),
            ).fetchone()
            saved_ids: list[int] = json.loads(tpl_snap["saved_ids_json"]) if tpl_snap else []
            saved_id_set = set(saved_ids)

            raw_exercises = self._load_workout_exercises_and_sets(conn, ver, wid, catalog)
            performed_id_set = {e["exercise_id"] for e in raw_exercises}

            skipped_template_exercises: list[dict[str, Any]] = []
            for sid in saved_ids:
                if sid not in performed_id_set:
                    meta = catalog.get(int(sid), {})
                    skipped_template_exercises.append(
                        {
                            "exercise_id": int(sid),
                            "name": meta.get("name") or f"Exercise #{sid}",
                            "muscle": meta.get("target_muscle_group"),
                        }
                    )

            ex_contexts: list[dict[str, Any]] = []
            muscle_sets: dict[str, int] = {}
            for ex in raw_exercises:
                hist = self._load_exercise_history_before(
                    conn,
                    ver,
                    ex["exercise_id"],
                    ex["exercise_name"],
                    ex["equipment"],
                    before_epoch_us=w["started_at_epoch_us"],
                    exclude_workout_id=wid,
                    tz=tz,
                )
                added_vs_tpl = bool(saved_id_set and ex["exercise_id"] not in saved_id_set)
                ex_ctx = self._build_exercise_context(
                    ex,
                    hist,
                    session_date=session_date,
                    session_location_id=w["location_mode_id"],
                    detail=norm_detail,
                    is_live=False,
                    added_vs_template=added_vs_tpl,
                )
                ex_contexts.append(ex_ctx)
                m = ex.get("target_muscle_group") or "Other"
                done_c = sum(1 for s in ex["sets"] if s.get("is_completed"))
                if done_c > 0:
                    muscle_sets[m] = muscle_sets.get(m, 0) + done_c

            session_info: dict[str, Any] = {
                "workout_id": wid,
                "title": w["title"],
                "date": session_date.isoformat() if session_date else None,
                "started_at_utc": w["started_at_utc"],
                "completed_at_utc": w["completed_at_utc"],
                "duration_min": round(int(w["actual_duration_seconds"]) / 60.0, 1),
                "focus": w["focus_key"],
                "location": w["location_mode_name"],
                "units": units,
                "origin": w["origin_type"],
                "sets_completed": int(w["completed_sets_count"]),
                "sets_total": int(w["total_sets_count"]),
                "days_since_prev_workout": days_since_prev,
            }
            if w["template_name"]:
                session_info["template"] = w["template_name"]
            if days_since_same_focus is not None:
                session_info["days_since_same_focus"] = days_since_same_focus
                session_info["prev_same_focus_workout_id"] = prev_same_focus_id

            result: dict[str, Any] = {
                "is_live": False,
                "detail": norm_detail,
                "tz": resolved_tz,
                "session": session_info,
                "exercises": ex_contexts,
                "freshness": self._freshness(snap, live=live),
            }
            if skipped_template_exercises:
                result["skipped_template_exercises"] = skipped_template_exercises
            if norm_detail != "brief":
                result["muscle_sets"] = muscle_sets
            return result
        finally:
            conn.close()

    # ── Tool 2: get_live_workout ─────────────────────────────────────────────

    def get_live_workout(
        self,
        *,
        detail: str = "standard",
        tz_name: Optional[str] = "UTC",
        device_id: Optional[str] = None,
    ) -> dict[str, Any]:
        norm_detail = _normalize_detail(detail)
        tz, resolved_tz = _resolve_zone(tz_name)
        live = self.store.get_live_workout(device_id=device_id)

        snap: Optional[dict[str, Any]] = None
        try:
            snap, _ = self.store.resolve_snapshot(None)
        except SnapshotNotFoundError:
            snap = None

        if live is None:
            last_completed = None
            if snap is not None:
                conn = self.store.connect()
                try:
                    lw = conn.execute(
                        """
                        SELECT performed_workout_id, title, started_at_utc, completed_at_utc,
                               focus_key, location_mode_name, completed_sets_count, total_sets_count
                        FROM snapshot_workouts
                        WHERE snapshot_version = ?
                        ORDER BY completed_at_epoch_us DESC, performed_workout_id DESC
                        LIMIT 1
                        """,
                        (snap["snapshot_version"],),
                    ).fetchone()
                    if lw is not None:
                        last_completed = {
                            "workout_id": int(lw["performed_workout_id"]),
                            "title": lw["title"],
                            "date": _local_date_str(lw["started_at_utc"], tz),
                            "focus": lw["focus_key"],
                            "location": lw["location_mode_name"],
                            "sets": f"{lw['completed_sets_count']}/{lw['total_sets_count']}",
                        }
                finally:
                    conn.close()
            return {
                "active": False,
                "is_live": False,
                "tz": resolved_tz,
                "last_completed_workout": last_completed,
                "freshness": self._freshness(snap, live=None),
            }

        payload = live["workout"]
        session_date = _to_local_date(payload["started_at_utc"], tz)
        ex_contexts: list[dict[str, Any]] = []
        provisional_muscle_sets: dict[str, int] = {}
        completed_total = 0
        sets_total = 0
        units = _unit_label(payload.get("load_unit"))

        conn = self.store.connect()
        try:
            ver = snap["snapshot_version"] if snap is not None else None
            catalog = self.queries._catalog.merge_custom(conn, ver) if ver is not None else {}
            if not payload.get("load_unit") and ver is not None:
                units = self._default_units(conn, ver)

            for ex in payload.get("exercises", []):
                meta = catalog.get(int(ex["exercise_id"]), {})
                enriched_ex = {
                    **ex,
                    "target_muscle_group": ex.get("target_muscle_group") or meta.get("target_muscle_group"),
                    "equipment": ex.get("equipment") or meta.get("primary_equipment"),
                }
                hist = (
                    self._load_exercise_history_before(
                        conn,
                        ver,
                        int(ex["exercise_id"]),
                        ex["exercise_name"],
                        enriched_ex["equipment"],
                        tz=tz,
                    )
                    if ver is not None
                    else []
                )
                ex_ctx = self._build_exercise_context(
                    enriched_ex,
                    hist,
                    session_date=session_date,
                    session_location_id=payload.get("location_mode_id"),
                    detail=norm_detail,
                    is_live=True,
                )
                ex_contexts.append(ex_ctx)
                done_c = sum(1 for s in ex["sets"] if s.get("is_completed"))
                completed_total += done_c
                sets_total += len(ex["sets"])
                if done_c > 0:
                    m = enriched_ex.get("target_muscle_group") or "Other"
                    provisional_muscle_sets[m] = provisional_muscle_sets.get(m, 0) + done_c
        finally:
            conn.close()

        return {
            "active": True,
            "is_live": True,
            "is_provisional": True,
            "excluded_from_history": True,
            "detail": norm_detail,
            "tz": resolved_tz,
            "session": {
                "session_id": live["session_id"],
                "status": live["state"],
                "title": payload["title"],
                "date": session_date.isoformat() if session_date else None,
                "started_at_utc": payload["started_at_utc"],
                "updated_at_utc": live["updated_at_utc"],
                "elapsed_min": round(int(payload.get("elapsed_duration_seconds") or 0) / 60.0, 1),
                "is_paused": bool(payload.get("is_paused", False)),
                "focus": payload.get("focus_key"),
                "location": payload.get("location_mode_name"),
                "units": units,
                "sets_completed": completed_total,
                "sets_total": sets_total,
            },
            "exercises": ex_contexts,
            "provisional_muscle_sets": provisional_muscle_sets,
            "freshness": {
                **self._freshness(snap, live=live),
                "expires_at_utc": live["expires_at_utc"],
                "ttl_remaining_seconds": live["ttl_remaining_seconds"],
            },
        }

    # ── Tool 3: get_exercise_progress ────────────────────────────────────────

    def _resolve_exercise(
        self,
        conn: sqlite3.Connection,
        ver: int,
        catalog: dict[int, dict[str, Any]],
        exercise_id: Optional[int],
        exercise_name: Optional[str],
    ) -> tuple[int, str, Optional[str], Optional[str]]:
        if exercise_id is not None:
            row = conn.execute(
                """
                SELECT exercise_id, exercise_name FROM snapshot_workout_exercises
                WHERE snapshot_version = ? AND exercise_id = ?
                ORDER BY performed_workout_id DESC LIMIT 1
                """,
                (ver, int(exercise_id)),
            ).fetchone()
            meta = catalog.get(int(exercise_id), {})
            name = (row["exercise_name"] if row else None) or meta.get("name")
            if not name:
                raise SnapshotNotFoundError(f"Exercise {exercise_id} not found.")
            return int(exercise_id), str(name), meta.get("primary_equipment"), meta.get("target_muscle_group")

        if not exercise_name or not exercise_name.strip():
            raise ValidationError("Provide either exercise_id or exercise_name.")
        needle = exercise_name.strip().lower()
        rows = conn.execute(
            """
            SELECT exercise_id, exercise_name, COUNT(DISTINCT performed_workout_id) AS sessions
            FROM snapshot_workout_exercises
            WHERE snapshot_version = ?
            GROUP BY exercise_id
            ORDER BY sessions DESC
            """,
            (ver,),
        ).fetchall()
        exact = [r for r in rows if r["exercise_name"].strip().lower() == needle]
        partial = [r for r in rows if needle in r["exercise_name"].strip().lower()]
        match = (exact or partial)
        if not match:
            raise SnapshotNotFoundError(f"No logged exercise matching {exercise_name!r}.")
        r = match[0]
        eid = int(r["exercise_id"])
        meta = catalog.get(eid, {})
        return eid, str(r["exercise_name"]), meta.get("primary_equipment"), meta.get("target_muscle_group")

    def get_exercise_progress(
        self,
        *,
        exercise_id: Optional[int] = None,
        exercise_name: Optional[str] = None,
        weeks: Optional[int] = None,
        limit: int = 12,
        detail: str = "standard",
        tz_name: Optional[str] = "UTC",
        version: Optional[int] = None,
    ) -> dict[str, Any]:
        norm_detail = _normalize_detail(detail)
        tz, resolved_tz = _resolve_zone(tz_name)
        snap, _ = self.store.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        live = self.store.get_live_workout()

        conn = self.store.connect()
        try:
            catalog = self.queries._catalog.merge_custom(conn, ver)
            eid, name, equipment, muscle = self._resolve_exercise(conn, ver, catalog, exercise_id, exercise_name)
            assisted = is_counterweight(name, equipment)
            history = self._load_exercise_history_before(conn, ver, eid, name, equipment, tz=tz)

            if weeks is not None and weeks > 0:
                cutoff = datetime.now(tz).date() - timedelta(weeks=int(weeks))
                history = [
                    h for h in history
                    if h["date"] and (_parse_iso_date(h["date"]) or cutoff) >= cutoff
                ]

            valid_vals = [h for h in history if h["value"] is not None]
            best = (
                (min(valid_vals, key=lambda h: h["value"]) if assisted else max(valid_vals, key=lambda h: h["value"]))
                if valid_vals
                else None
            )
            recent = history[-max(1, min(int(limit), 50)):]
            trend_vals = [h["value"] for h in recent[-6:] if h["value"] is not None]
            trend = _compute_trend(trend_vals, lower_is_better=assisted)

            flags: list[str] = []
            if assisted:
                flags.append("assisted_counterweight_lower_is_better")
            if equipment and equipment.strip().lower() in MACHINE_OR_CABLE:
                flags.append("machine_or_cable_identity_untracked")

            points: list[dict[str, Any]] = []
            for h in recent:
                pt: dict[str, Any] = {
                    "workout_id": h["workout_id"],
                    "date": h["date"],
                    "value": h["value"],
                    "top_set": h["top_set"],
                }
                if norm_detail != "brief":
                    pt["location"] = h["location"]
                    pt["sets"] = h["sets_compact"]
                    if h["last_set_rir"] is not None:
                        pt["last_set_rir"] = h["last_set_rir"]
                if norm_detail == "detailed":
                    pt["title"] = h["title"]
                    pt["intensity"] = h["intensity"]
                points.append(pt)

            return {
                "exercise": {
                    "exercise_id": eid,
                    "name": name,
                    "muscle": muscle,
                    "equipment": equipment,
                    "metric": valid_vals[-1]["metric"] if valid_vals else ("assistance_lower_is_better" if assisted else "e1rm"),
                    "units": self._default_units(conn, ver),
                },
                "sessions_count": len(history),
                "trend": trend,
                "all_time_pr": (
                    {"value": best["value"], "date": best["date"], "top_set": best["top_set"]}
                    if best else None
                ),
                "flags": flags,
                "history": points,
                "tz": resolved_tz,
                "freshness": self._freshness(snap, live=live),
            }
        finally:
            conn.close()

    # ── Tool 4: get_training_summary ─────────────────────────────────────────

    def get_training_summary(
        self,
        *,
        weeks: Optional[int] = 4,
        from_date: Optional[str] = None,
        to_date: Optional[str] = None,
        focus_key: Optional[str] = None,
        location_mode_id: Optional[int] = None,
        detail: str = "standard",
        tz_name: Optional[str] = "UTC",
        version: Optional[int] = None,
    ) -> dict[str, Any]:
        norm_detail = _normalize_detail(detail)
        raw = self.queries.get_summary(
            version=version,
            weeks=weeks if (from_date is None and to_date is None) else weeks,
            from_date=from_date,
            to_date=to_date,
            tz_name=tz_name or "UTC",
            focus_key=focus_key,
            location_mode_id=location_mode_id,
        )
        live = self.store.get_live_workout()
        snap, _ = self.store.resolve_snapshot(version)

        totals = raw["totals"]
        wk_list = raw["weekly_breakdown"]
        active_weeks = sum(1 for w in wk_list if w["completed_workouts"] > 0)
        avg_per_week = round(totals["completed_workouts"] / max(1, len(wk_list)), 2) if wk_list else 0.0

        out: dict[str, Any] = {
            "detail": norm_detail,
            "period": raw["period"],
            "totals": {
                "workouts": totals["completed_workouts"],
                "sets": totals["completed_sets"],
                "distinct_exercises": totals["distinct_exercises"],
                "total_minutes": round(totals["total_duration_seconds"] / 60.0, 1),
                "avg_workouts_per_week": avg_per_week,
                "active_weeks": active_weeks,
                "total_weeks": len(wk_list),
            },
            "latest_completed_workout": raw["latest_completed_workout"],
            "freshness": self._freshness(snap, live=live),
        }
        if raw.get("previous_period"):
            pp = raw["previous_period"]["totals"]
            out["previous_period_totals"] = {
                "workouts": pp["completed_workouts"],
                "sets": pp["completed_sets"],
                "total_minutes": round(pp["total_duration_seconds"] / 60.0, 1),
            }
        if norm_detail != "brief":
            out["weekly"] = [
                {
                    "week": w["week_start"],
                    "workouts": w["completed_workouts"],
                    "sets": w["completed_sets"],
                    "min": round(w["total_duration_seconds"] / 60.0, 1),
                    **({"partial": True} if w["is_partial"] else {}),
                }
                for w in wk_list
            ]
        if norm_detail == "detailed":
            out["filters"] = raw["filters"]
        return out

    # ── Tool 5: get_muscle_volume ────────────────────────────────────────────

    def get_muscle_volume(
        self,
        *,
        weeks: Optional[int] = 1,
        from_date: Optional[str] = None,
        to_date: Optional[str] = None,
        include_live: bool = True,
        detail: str = "standard",
        tz_name: Optional[str] = "UTC",
        version: Optional[int] = None,
    ) -> dict[str, Any]:
        norm_detail = _normalize_detail(detail)
        tz, resolved_tz = _resolve_zone(tz_name)
        snap, _ = self.store.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        live = self.store.get_live_workout()

        today = datetime.now(tz).date()
        end_d = _parse_iso_date(to_date) or today
        if from_date:
            start_d = _parse_iso_date(from_date)
        else:
            w_cnt = max(1, int(weeks or 1))
            start_d = _monday_of(end_d) - timedelta(weeks=w_cnt - 1)

        conn = self.store.connect()
        try:
            catalog = self.queries._catalog.merge_custom(conn, ver)
            w_rows = conn.execute(
                "SELECT performed_workout_id, started_at_utc FROM snapshot_workouts WHERE snapshot_version = ?",
                (ver,),
            ).fetchall()
            wids = []
            for r in w_rows:
                ld = _to_local_date(r["started_at_utc"], tz)
                if ld and start_d <= ld <= end_d:
                    wids.append(int(r["performed_workout_id"]))

            by_muscle: dict[str, dict[str, Any]] = {}
            if wids:
                ph = ",".join("?" for _ in wids)
                ex_rows = conn.execute(
                    f"""
                    SELECT performed_workout_id, exercise_id, exercise_name, completed_sets_count
                    FROM snapshot_workout_exercises
                    WHERE snapshot_version = ? AND performed_workout_id IN ({ph})
                      AND completed_sets_count > 0
                    """,
                    [ver, *wids],
                ).fetchall()
                for r in ex_rows:
                    eid = int(r["exercise_id"])
                    muscle = catalog.get(eid, {}).get("target_muscle_group") or "Other"
                    bucket = by_muscle.setdefault(
                        muscle, {"sets": 0, "workouts": set(), "exercises": {}}
                    )
                    c = int(r["completed_sets_count"])
                    bucket["sets"] += c
                    bucket["workouts"].add(int(r["performed_workout_id"]))
                    en = r["exercise_name"]
                    bucket["exercises"][en] = bucket["exercises"].get(en, 0) + c

            span_weeks = max(1.0, ((end_d - start_d).days + 1) / 7.0)
            completed_muscles = []
            for m, data in sorted(by_muscle.items(), key=lambda kv: (-kv[1]["sets"], kv[0])):
                item: dict[str, Any] = {
                    "muscle": m,
                    "completed_sets": data["sets"],
                    "sets_per_week": round(data["sets"] / span_weeks, 1),
                    "workouts": len(data["workouts"]),
                }
                if norm_detail != "brief":
                    item["top_exercises"] = [
                        {"name": en, "sets": cnt}
                        for en, cnt in sorted(data["exercises"].items(), key=lambda x: (-x[1], x[0]))[: (6 if norm_detail == "detailed" else 3)]
                    ]
                completed_muscles.append(item)

            provisional_live: Optional[dict[str, int]] = None
            if include_live and live is not None:
                pm: dict[str, int] = {}
                for ex in live["workout"].get("exercises", []):
                    done_c = sum(1 for s in ex["sets"] if s.get("is_completed"))
                    if done_c <= 0:
                        continue
                    eid = int(ex["exercise_id"])
                    m = ex.get("target_muscle_group") or catalog.get(eid, {}).get("target_muscle_group") or "Other"
                    pm[m] = pm.get(m, 0) + done_c
                provisional_live = dict(sorted(pm.items(), key=lambda kv: (-kv[1], kv[0])))

            out: dict[str, Any] = {
                "period": {"from_date": start_d.isoformat(), "to_date": end_d.isoformat(), "tz": resolved_tz},
                "completed_workouts_in_period": len(wids),
                "completed_volume_by_muscle": completed_muscles,
                "freshness": self._freshness(snap, live=live),
            }
            if provisional_live is not None:
                out["provisional_live_sets_by_muscle"] = provisional_live
                out["note"] = "provisional_live_sets_by_muscle reflects the current unfinished workout and is kept separate from completed history."
            return out
        finally:
            conn.close()

    # ── Tool 6: compare_workouts ─────────────────────────────────────────────

    def compare_workouts(
        self,
        *,
        workout_a: str | int = "latest",
        workout_b: str | int = "previous_similar",
        detail: str = "standard",
        tz_name: Optional[str] = "UTC",
        version: Optional[int] = None,
    ) -> dict[str, Any]:
        norm_detail = _normalize_detail(detail)
        tz, resolved_tz = _resolve_zone(tz_name)
        snap, _ = self.store.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        live = self.store.get_live_workout()

        conn = self.store.connect()
        try:
            catalog = self.queries._catalog.merge_custom(conn, ver)

            def load_side(sel: str | int) -> tuple[dict[str, Any], list[dict[str, Any]], Optional[int], Optional[str]]:
                if isinstance(sel, str) and sel.strip().lower() == "live":
                    if live is None:
                        raise SnapshotNotFoundError("No active live workout to compare.")
                    p = live["workout"]
                    exs = []
                    for ex in p.get("exercises", []):
                        meta = catalog.get(int(ex["exercise_id"]), {})
                        exs.append(
                            {
                                **ex,
                                "target_muscle_group": ex.get("target_muscle_group") or meta.get("target_muscle_group"),
                                "equipment": ex.get("equipment") or meta.get("primary_equipment"),
                            }
                        )
                    info = {
                        "id": "live",
                        "is_live": True,
                        "title": p["title"],
                        "date": _local_date_str(p["started_at_utc"], tz),
                        "focus": p.get("focus_key"),
                        "location": p.get("location_mode_name"),
                        "sets_completed": sum(1 for e in exs for s in e["sets"] if s.get("is_completed")),
                    }
                    return info, exs, None, p.get("focus_key")

                row = self._resolve_workout_row(conn, ver, sel)
                wid = int(row["performed_workout_id"])
                exs = self._load_workout_exercises_and_sets(conn, ver, wid, catalog)
                info = {
                    "id": wid,
                    "is_live": False,
                    "title": row["title"],
                    "date": _local_date_str(row["started_at_utc"], tz),
                    "focus": row["focus_key"],
                    "location": row["location_mode_name"],
                    "duration_min": round(int(row["actual_duration_seconds"]) / 60.0, 1),
                    "sets_completed": int(row["completed_sets_count"]),
                }
                return info, exs, wid, row["focus_key"]

            info_a, exs_a, wid_a, focus_a = load_side(workout_a)

            if isinstance(workout_b, str) and workout_b.strip().lower() == "previous_similar":
                # Prefer same focus_key before workout_a, else previous workout
                row_b = None
                if focus_a:
                    if wid_a is not None:
                        w_a_row = self._resolve_workout_row(conn, ver, wid_a)
                        row_b = conn.execute(
                            """
                            SELECT performed_workout_id FROM snapshot_workouts
                            WHERE snapshot_version = ? AND performed_workout_id != ?
                              AND focus_key = ? AND (started_at_epoch_us IS NULL OR started_at_epoch_us < ?)
                            ORDER BY started_at_epoch_us DESC LIMIT 1
                            """,
                            (ver, wid_a, focus_a, w_a_row["started_at_epoch_us"] or 0),
                        ).fetchone()
                    else:
                        row_b = conn.execute(
                            """
                            SELECT performed_workout_id FROM snapshot_workouts
                            WHERE snapshot_version = ? AND focus_key = ?
                            ORDER BY started_at_epoch_us DESC LIMIT 1
                            """,
                            (ver, focus_a),
                        ).fetchone()
                if row_b is not None:
                    info_b, exs_b, _, _ = load_side(int(row_b["performed_workout_id"]))
                else:
                    fallback_sel: str | int = "latest" if wid_a is None else "previous"
                    info_b, exs_b, _, _ = load_side(fallback_sel)
            else:
                info_b, exs_b, _, _ = load_side(workout_b)

            map_a = {e["exercise_id"]: e for e in exs_a}
            map_b = {e["exercise_id"]: e for e in exs_b}
            shared_ids = [e["exercise_id"] for e in exs_a if e["exercise_id"] in map_b]

            shared_comparisons: list[dict[str, Any]] = []
            for eid in shared_ids:
                ea, eb = map_a[eid], map_b[eid]
                ma = _compute_exercise_metric(ea["exercise_name"], ea.get("equipment"), ea["sets"])
                mb = _compute_exercise_metric(eb["exercise_name"], eb.get("equipment"), eb["sets"])
                assisted = is_counterweight(ea["exercise_name"], ea.get("equipment"))
                diff = None
                improved = None
                if ma["value"] is not None and mb["value"] is not None:
                    diff = round(ma["value"] - mb["value"], 2)
                    improved = (diff < 0) if assisted else (diff > 0)
                item: dict[str, Any] = {
                    "exercise_id": eid,
                    "name": ea["exercise_name"],
                    "metric": ma["metric"],
                    "a_value": ma["value"],
                    "b_value": mb["value"],
                    "delta": diff,
                    "improved": improved,
                }
                if norm_detail != "brief":
                    item["a_sets"] = [_format_set_compact(s) for s in ea["sets"]]
                    item["b_sets"] = [_format_set_compact(s) for s in eb["sets"]]
                shared_comparisons.append(item)

            only_in_a = [e["exercise_name"] for e in exs_a if e["exercise_id"] not in map_b]
            only_in_b = [e["exercise_name"] for e in exs_b if e["exercise_id"] not in map_a]

            return {
                "workout_a": info_a,
                "workout_b": info_b,
                "shared_exercises": shared_comparisons,
                "only_in_a": only_in_a,
                "only_in_b": only_in_b,
                "tz": resolved_tz,
                "freshness": self._freshness(snap, live=live),
            }
        finally:
            conn.close()

    # ── Tool 7: query_training_data ──────────────────────────────────────────

    def query_training_data(
        self,
        *,
        mode: str = "sessions",
        weeks: Optional[int] = 8,
        from_date: Optional[str] = None,
        to_date: Optional[str] = None,
        exercise_id: Optional[int] = None,
        exercise_name: Optional[str] = None,
        muscle_group: Optional[str] = None,
        focus_key: Optional[str] = None,
        location_mode_id: Optional[int] = None,
        min_rir: Optional[int] = None,
        max_rir: Optional[int] = None,
        limit: int = 25,
        detail: str = "standard",
        tz_name: Optional[str] = "UTC",
        version: Optional[int] = None,
    ) -> dict[str, Any]:
        norm_mode = (mode or "sessions").strip().lower()
        if norm_mode not in VALID_QUERY_MODES:
            raise ValidationError(f"mode must be one of {sorted(VALID_QUERY_MODES)}, got {mode!r}.")
        norm_detail = _normalize_detail(detail)
        tz, resolved_tz = _resolve_zone(tz_name)
        snap, _ = self.store.resolve_snapshot(version)
        ver = snap["snapshot_version"]
        live = self.store.get_live_workout()
        clamped_limit = max(1, min(int(limit), 100))

        today = datetime.now(tz).date()
        end_d = _parse_iso_date(to_date) or today
        start_d = _parse_iso_date(from_date)
        if start_d is None and weeks is not None and weeks > 0:
            start_d = end_d - timedelta(weeks=int(weeks))

        conn = self.store.connect()
        try:
            catalog = self.queries._catalog.merge_custom(conn, ver)
            w_rows = conn.execute(
                """
                SELECT * FROM snapshot_workouts
                WHERE snapshot_version = ?
                ORDER BY completed_at_epoch_us DESC, performed_workout_id DESC
                """,
                (ver,),
            ).fetchall()

            filtered_w = []
            for w in w_rows:
                ld = _to_local_date(w["started_at_utc"], tz)
                if start_d and (ld is None or ld < start_d):
                    continue
                if end_d and (ld is None or ld > end_d):
                    continue
                if focus_key and (w["focus_key"] or "").lower() != focus_key.strip().lower():
                    continue
                if location_mode_id is not None and w["location_mode_id"] != int(location_mode_id):
                    continue
                filtered_w.append((w, ld))

            ex_needle = exercise_name.strip().lower() if exercise_name else None
            muscle_needle = muscle_group.strip().lower() if muscle_group else None

            if norm_mode == "sessions":
                items = []
                for w, ld in filtered_w:
                    wid = int(w["performed_workout_id"])
                    exs = self._load_workout_exercises_and_sets(conn, ver, wid, catalog)
                    if exercise_id is not None or ex_needle or muscle_needle:
                        matched_exs = [
                            e for e in exs
                            if (exercise_id is None or e["exercise_id"] == int(exercise_id))
                            and (not ex_needle or ex_needle in e["exercise_name"].lower())
                            and (not muscle_needle or muscle_needle in (e.get("target_muscle_group") or "").lower())
                        ]
                        if not matched_exs:
                            continue
                    entry: dict[str, Any] = {
                        "workout_id": wid,
                        "date": ld.isoformat() if ld else None,
                        "title": w["title"],
                        "focus": w["focus_key"],
                        "location": w["location_mode_name"],
                        "duration_min": round(int(w["actual_duration_seconds"]) / 60.0, 1),
                        "sets": f"{w['completed_sets_count']}/{w['total_sets_count']}",
                    }
                    if norm_detail != "brief":
                        entry["exercises"] = [e["exercise_name"] for e in exs]
                    items.append(entry)
                    if len(items) >= clamped_limit:
                        break
                return {
                    "mode": "sessions",
                    "count": len(items),
                    "period": {"from_date": start_d.isoformat() if start_d else None, "to_date": end_d.isoformat(), "tz": resolved_tz},
                    "results": items,
                    "freshness": self._freshness(snap, live=live),
                }

            if norm_mode == "sets":
                set_items = []
                for w, ld in filtered_w:
                    wid = int(w["performed_workout_id"])
                    exs = self._load_workout_exercises_and_sets(conn, ver, wid, catalog)
                    for e in exs:
                        if exercise_id is not None and e["exercise_id"] != int(exercise_id):
                            continue
                        if ex_needle and ex_needle not in e["exercise_name"].lower():
                            continue
                        if muscle_needle and muscle_needle not in (e.get("target_muscle_group") or "").lower():
                            continue
                        for s in e["sets"]:
                            if not s.get("is_completed"):
                                continue
                            rir = s.get("set_rir")
                            if min_rir is not None and (rir is None or rir < int(min_rir)):
                                continue
                            if max_rir is not None and (rir is None or rir > int(max_rir)):
                                continue
                            set_items.append(
                                {
                                    "workout_id": wid,
                                    "date": ld.isoformat() if ld else None,
                                    "exercise": e["exercise_name"],
                                    "muscle": e.get("target_muscle_group"),
                                    "set": _format_set_compact(s),
                                    "rir": rir,
                                }
                            )
                            if len(set_items) >= clamped_limit:
                                break
                        if len(set_items) >= clamped_limit:
                            break
                    if len(set_items) >= clamped_limit:
                        break
                return {
                    "mode": "sets",
                    "count": len(set_items),
                    "period": {"from_date": start_d.isoformat() if start_d else None, "to_date": end_d.isoformat(), "tz": resolved_tz},
                    "results": set_items,
                    "freshness": self._freshness(snap, live=live),
                }

            # For 'plateaus' and 'prs', aggregate per exercise across window (chronological)
            per_ex: dict[int, dict[str, Any]] = {}
            for w, ld in reversed(filtered_w):
                wid = int(w["performed_workout_id"])
                exs = self._load_workout_exercises_and_sets(conn, ver, wid, catalog)
                for e in exs:
                    if exercise_id is not None and e["exercise_id"] != int(exercise_id):
                        continue
                    if ex_needle and ex_needle not in e["exercise_name"].lower():
                        continue
                    if muscle_needle and muscle_needle not in (e.get("target_muscle_group") or "").lower():
                        continue
                    m = _compute_exercise_metric(e["exercise_name"], e.get("equipment"), e["sets"])
                    if m["value"] is None:
                        continue
                    bucket = per_ex.setdefault(
                        e["exercise_id"],
                        {
                            "exercise_id": e["exercise_id"],
                            "name": e["exercise_name"],
                            "muscle": e.get("target_muscle_group"),
                            "equipment": e.get("equipment"),
                            "metric": m["metric"],
                            "assisted": is_counterweight(e["exercise_name"], e.get("equipment")),
                            "points": [],
                        },
                    )
                    bucket["points"].append(
                        {"workout_id": wid, "date": ld.isoformat() if ld else None, "value": m["value"], "top_set": m["top_set"]}
                    )

            if norm_mode == "plateaus":
                plateaus = []
                for b in per_ex.values():
                    pts = b["points"]
                    if len(pts) < 3:
                        continue
                    vals = [p["value"] for p in pts]
                    assisted = b["assisted"]
                    trend = _compute_trend(vals[-4:], lower_is_better=assisted)
                    best_val = min(vals) if assisted else max(vals)
                    latest_val = vals[-1]
                    no_recent_pr = (
                        (latest_val >= best_val) if assisted else (latest_val <= best_val)
                    ) and (
                        (pts[-1]["value"] >= min(vals[:-1])) if assisted else (pts[-1]["value"] <= max(vals[:-1]))
                    )
                    if trend in ("flat", "down") and no_recent_pr:
                        plateaus.append(
                            {
                                "exercise_id": b["exercise_id"],
                                "name": b["name"],
                                "muscle": b["muscle"],
                                "metric": b["metric"],
                                "sessions_in_window": len(pts),
                                "trend": trend,
                                "first_value": vals[0],
                                "best_value": best_val,
                                "latest_value": latest_val,
                                "latest_date": pts[-1]["date"],
                                "latest_top_set": pts[-1]["top_set"],
                            }
                        )
                plateaus.sort(key=lambda x: (-x["sessions_in_window"], x["name"]))
                return {
                    "mode": "plateaus",
                    "count": len(plateaus[:clamped_limit]),
                    "period": {"from_date": start_d.isoformat() if start_d else None, "to_date": end_d.isoformat(), "tz": resolved_tz},
                    "results": plateaus[:clamped_limit],
                    "freshness": self._freshness(snap, live=live),
                }

            # norm_mode == "prs"
            prs = []
            for b in per_ex.values():
                pts = b["points"]
                assisted = b["assisted"]
                best = min(pts, key=lambda p: p["value"]) if assisted else max(pts, key=lambda p: p["value"])
                prs.append(
                    {
                        "exercise_id": b["exercise_id"],
                        "name": b["name"],
                        "muscle": b["muscle"],
                        "metric": b["metric"],
                        "best_value": best["value"],
                        "best_top_set": best["top_set"],
                        "date": best["date"],
                        "workout_id": best["workout_id"],
                        "sessions_in_window": len(pts),
                    }
                )
            prs.sort(key=lambda x: (x["date"] or "", x["name"]), reverse=True)
            return {
                "mode": "prs",
                "count": len(prs[:clamped_limit]),
                "period": {"from_date": start_d.isoformat() if start_d else None, "to_date": end_d.isoformat(), "tz": resolved_tz},
                "results": prs[:clamped_limit],
                "freshness": self._freshness(snap, live=live),
            }
        finally:
            conn.close()

    # ── Tool 8: get_sync_status ──────────────────────────────────────────────

    def get_sync_status(self, *, tz_name: Optional[str] = "UTC") -> dict[str, Any]:
        tz, resolved_tz = _resolve_zone(tz_name)
        st = self.store.get_status()
        live = st.get("live_workout") or {"active": False}
        latest_snap = st.get("latest_snapshot")
        latest_ver = st.get("latest_snapshot_version")
        now_dt = datetime.now(timezone.utc)
        latest_completed_workout: Optional[dict[str, Any]] = None
        if latest_ver is not None:
            conn = self.store.connect()
            try:
                lw = conn.execute(
                    """
                    SELECT performed_workout_id, title, started_at_utc, completed_at_utc
                    FROM snapshot_workouts
                    WHERE snapshot_version = ?
                    ORDER BY completed_at_epoch_us DESC, performed_workout_id DESC
                    LIMIT 1
                    """,
                    (latest_ver,),
                ).fetchone()
                if lw is not None:
                    age_sec = _age_seconds(lw["completed_at_utc"], now_dt)
                    latest_completed_workout = {
                        "workout_id": int(lw["performed_workout_id"]),
                        "title": lw["title"],
                        "date": _local_date_str(lw["started_at_utc"], tz),
                        "completed_at_utc": lw["completed_at_utc"],
                        "minutes_since_completed": round(age_sec / 60.0, 1) if age_sec is not None else None,
                    }
            finally:
                conn.close()
        return {
            "service": "toastlift-sync-host",
            "tz": resolved_tz,
            "latest_completed_workout": latest_completed_workout,
            "permanent_history": {
                "latest_snapshot_version": latest_ver,
                "retained_backups": st.get("retained_backups"),
                "exported_at_utc": latest_snap.get("exported_at_utc") if latest_snap else None,
                "received_at_utc": latest_snap.get("received_at_utc") if latest_snap else None,
                "age_seconds": _age_seconds(latest_snap.get("exported_at_utc"), now_dt) if latest_snap else None,
                "completed_workouts_count": (latest_snap.get("counts") or {}).get("completed_workouts", 0) if latest_snap else 0,
                "app_version": latest_snap.get("app_version_name") if latest_snap else None,
            },
            "live_workout": live,
            "integrity": {
                "last_check_utc": st.get("last_integrity_check_utc"),
                "status": st.get("last_integrity_status"),
            },
        }
