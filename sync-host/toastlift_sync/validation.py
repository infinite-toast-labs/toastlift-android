"""Shared ToastLift personal-data export validation for file imports and HTTP uploads."""

from __future__ import annotations

from dataclasses import dataclass
from datetime import datetime, timezone
import gzip
import io
import json
import re
from typing import Any, Optional


APP_NAME = "ToastLift"
BACKUP_KIND = "full_personal_data_backup"
MIN_SCHEMA_VERSION = 1
MAX_SCHEMA_VERSION = 10
# CatalogRepository.kt writes this value and PersonalDataImporter requires it.
USER_CONFIRMED_SYNONYM_SOURCE = "user_confirmed_ai_search"
MAX_DECOMPRESSED_BYTES = 64 * 1024 * 1024  # 64 MiB safety limit
MAX_LIVE_WORKOUT_BYTES = 2 * 1024 * 1024  # 2 MiB safety limit for ephemeral live workouts
LIVE_WORKOUT_SCHEMA_VERSION = 1
GZIP_MAGIC = b"\x1f\x8b"


class ValidationError(ValueError):
    """Raised when an uploaded or imported ToastLift export is invalid or corrupt."""


@dataclass(frozen=True)
class ValidatedExport:
    raw_bytes: bytes
    payload: dict[str, Any]
    schema_version: int
    backup_kind: str
    exported_at_utc: Optional[str]
    exported_at_epoch_us: Optional[int]
    exported_at_ambiguous: bool
    app_version_name: Optional[str]
    app_version_code: Optional[int]
    completed_workouts_count: int
    completed_sets_count: int
    total_sets_count: int
    custom_exercises_count: int
    workout_templates_count: int
    exercise_templates_count: int


_FRACTION_RE = re.compile(r"^(.+T\d{2}:\d{2}:\d{2})\.(\d+)([Zz]|[+-]\d{2}:?\d{2})$")


def parse_utc_timestamp(value: Any) -> Optional[tuple[str, int]]:
    """Parse an ISO-8601 timestamp (including nanosecond precision) with explicit timezone into (normalized_iso_z, epoch_us)."""
    if not isinstance(value, str):
        return None
    raw = value.strip()
    if not raw:
        return None
    m = _FRACTION_RE.match(raw)
    if m:
        prefix, frac, tz_part = m.group(1), m.group(2), m.group(3)
        # Normalize 1..9 fractional digits (e.g. Android/Java Instant nanoseconds) to 6 microsecond digits for Python 3.10.
        frac_us = (frac[:6]).ljust(6, "0")
        tz_norm = "+00:00" if tz_part in ("Z", "z") else tz_part
        if len(tz_norm) == 5 and tz_norm[0] in ("+", "-"):
            tz_norm = f"{tz_norm[:3]}:{tz_norm[3:]}"
        candidate = f"{prefix}.{frac_us}{tz_norm}"
    else:
        candidate = raw[:-1] + "+00:00" if raw.endswith(("Z", "z")) else raw
    try:
        dt = datetime.fromisoformat(candidate)
    except ValueError:
        return None
    if dt.tzinfo is None:
        # Require explicit timezone (Z or offset) to avoid ambiguous wall-clock timestamps.
        return None
    dt_utc = dt.astimezone(timezone.utc)
    epoch_us = int(dt_utc.timestamp() * 1_000_000)
    normalized = dt_utc.isoformat().replace("+00:00", "Z")
    return normalized, epoch_us


def _is_int(value: Any) -> bool:
    return isinstance(value, int) and not isinstance(value, bool)


def _is_number(value: Any) -> bool:
    return isinstance(value, (int, float)) and not isinstance(value, bool)


def maybe_gunzip(data: bytes, content_encoding: str = "") -> bytes:
    """Decompress gzipped payload safely with a bounded size limit."""
    encoding = (content_encoding or "").strip().lower()
    is_gzip = encoding == "gzip" or data[:2] == GZIP_MAGIC
    if not is_gzip:
        if len(data) > MAX_DECOMPRESSED_BYTES:
            raise ValidationError(f"Payload exceeds maximum allowed size ({MAX_DECOMPRESSED_BYTES} bytes).")
        return data
    try:
        with gzip.GzipFile(fileobj=io.BytesIO(data), mode="rb") as gz:
            chunks: list[bytes] = []
            total = 0
            while True:
                chunk = gz.read(65536)
                if not chunk:
                    break
                total += len(chunk)
                if total > MAX_DECOMPRESSED_BYTES:
                    raise ValidationError(
                        f"Decompressed payload exceeds maximum allowed size ({MAX_DECOMPRESSED_BYTES} bytes)."
                    )
                chunks.append(chunk)
            return b"".join(chunks)
    except ValidationError:
        raise
    except Exception as exc:
        raise ValidationError("Payload is not valid gzip data.") from exc


def _reject_non_finite_constant(token: str) -> Any:
    raise ValidationError(f"Invalid non-finite JSON token: {token}")


def _validate_object_array(personal: dict[str, Any], key: str) -> list[dict[str, Any]]:
    raw = personal.get(key)
    if raw is None:
        return []
    if not isinstance(raw, list):
        raise ValidationError(f"personal_data.{key} must be a JSON array.")
    for idx, item in enumerate(raw):
        if not isinstance(item, dict):
            raise ValidationError(f"personal_data.{key}[{idx}] must be a JSON object.")
    return raw


def _validate_template_scope_key(scope_key: str) -> None:
    parts = scope_key.split("/", 2)
    if len(parts) != 3:
        raise ValidationError(f"Invalid exercise template scope key: {scope_key!r}")
    try:
        int(parts[0])
        int(parts[1])
    except ValueError as exc:
        raise ValidationError(f"Invalid exercise template scope key: {scope_key!r}") from exc
    if not parts[2].strip():
        raise ValidationError(f"Invalid exercise template scope key: {scope_key!r}")


def _validate_exercise_templates(raw: Any) -> int:
    """Validate personal_data.exercise_templates matching ExerciseTemplateStore.restore rules."""
    if raw is None:
        return 0
    if not isinstance(raw, dict):
        raise ValidationError("personal_data.exercise_templates must be a JSON object.")
    template_count = 0
    for key, value in raw.items():
        if not isinstance(key, str) or not isinstance(value, dict):
            raise ValidationError("Each entry in personal_data.exercise_templates must map string -> object.")
        if key == "settings":
            if not isinstance(value.get("prefer"), bool):
                raise ValidationError("exercise_templates.settings.prefer must be a boolean.")
        elif key.startswith("session/"):
            snap_id = value.get("id")
            snap_rev = value.get("revision")
            snap_name = value.get("name")
            snap_ids = value.get("ids")
            snap_scope = value.get("scope")
            snap_focus = value.get("focus")
            load_unit = value.get("loadUnit")
            if not isinstance(snap_id, str) or not snap_id.strip():
                raise ValidationError(f"exercise_templates[{key!r}].id must be a non-empty string.")
            if not _is_int(snap_rev) or snap_rev <= 0:
                raise ValidationError(f"exercise_templates[{key!r}].revision must be a positive integer.")
            if not isinstance(snap_name, str) or not snap_name.strip():
                raise ValidationError(f"exercise_templates[{key!r}].name must be a non-empty string.")
            if not isinstance(snap_ids, list) or not snap_ids or not all(_is_int(x) for x in snap_ids):
                raise ValidationError(f"exercise_templates[{key!r}].ids must be a non-empty integer array.")
            if len(set(snap_ids)) != len(snap_ids):
                raise ValidationError(f"exercise_templates[{key!r}].ids must not contain duplicates.")
            if not isinstance(snap_scope, str) or not snap_scope.strip():
                raise ValidationError(f"exercise_templates[{key!r}].scope must be a non-empty string.")
            if not isinstance(snap_focus, str) or not snap_focus.strip():
                raise ValidationError(f"exercise_templates[{key!r}].focus must be a non-empty string.")
            if load_unit is not None and load_unit not in ("", "imperial", "metric"):
                raise ValidationError(f"exercise_templates[{key!r}].loadUnit is invalid: {load_unit!r}")
        else:
            _validate_template_scope_key(key)
            for list_field in ("lists", "archived"):
                entries = value.get(list_field)
                if entries is not None:
                    if not isinstance(entries, list):
                        raise ValidationError(f"exercise_templates[{key!r}].{list_field} must be a list.")
                    for item in entries:
                        if not isinstance(item, dict):
                            raise ValidationError(f"exercise_templates[{key!r}].{list_field} items must be objects.")
                        if not isinstance(item.get("id"), str) or not item["id"].strip():
                            raise ValidationError(f"exercise_templates[{key!r}] template missing string id.")
                        if not isinstance(item.get("name"), str) or not item["name"].strip():
                            raise ValidationError(f"exercise_templates[{key!r}] template missing string name.")
                        ids = item.get("ids")
                        if not isinstance(ids, list) or not ids or not all(_is_int(x) for x in ids):
                            raise ValidationError(f"exercise_templates[{key!r}] template ids must be non-empty ints.")
                        if list_field == "lists":
                            template_count += 1
    return template_count


def _validate_aliases(aliases: list[dict[str, Any]]) -> None:
    """Match PersonalDataImporter.importUserConfirmedExerciseAliases validation."""
    for idx, alias in enumerate(aliases):
        source = alias.get("source", USER_CONFIRMED_SYNONYM_SOURCE)
        if source != USER_CONFIRMED_SYNONYM_SOURCE:
            raise ValidationError(
                f"personal_data.user_confirmed_exercise_aliases[{idx}] has unsupported source {source!r}."
            )
        name = alias.get("synonym_name")
        if not isinstance(name, str) or not name.strip():
            raise ValidationError(
                f"personal_data.user_confirmed_exercise_aliases[{idx}] has blank synonym_name."
            )
        normalized = alias.get("synonym_name_normalized")
        if not isinstance(normalized, str) or not normalized.strip():
            raise ValidationError(
                f"personal_data.user_confirmed_exercise_aliases[{idx}] has blank synonym_name_normalized."
            )
        if not _is_int(alias.get("exercise_id")):
            raise ValidationError(
                f"personal_data.user_confirmed_exercise_aliases[{idx}] missing integer exercise_id."
            )


def _validate_completed_workouts(workouts: list[dict[str, Any]]) -> tuple[int, int]:
    """Validate completed_workouts structure and return (completed_sets_count, total_sets_count)."""
    seen_workout_ids: set[int] = set()
    completed_sets = 0
    total_sets = 0
    for idx, workout in enumerate(workouts):
        wid = workout.get("performed_workout_id")
        if not _is_int(wid):
            raise ValidationError(f"completed_workouts[{idx}].performed_workout_id must be an integer.")
        if wid in seen_workout_ids:
            raise ValidationError(f"Duplicate performed_workout_id {wid} in completed_workouts.")
        seen_workout_ids.add(wid)

        for req_str in ("title", "started_at_utc", "completed_at_utc"):
            val = workout.get(req_str)
            if not isinstance(val, str) or not val.strip():
                raise ValidationError(f"completed_workouts[{idx}].{req_str} must be a non-empty string.")

        exercises = workout.get("exercises", [])
        if not isinstance(exercises, list):
            raise ValidationError(f"completed_workouts[{idx}].exercises must be a JSON array.")
        for e_idx, ex in enumerate(exercises):
            if not isinstance(ex, dict):
                raise ValidationError(f"completed_workouts[{idx}].exercises[{e_idx}] must be a JSON object.")
            if not _is_int(ex.get("exercise_id")):
                raise ValidationError(
                    f"completed_workouts[{idx}].exercises[{e_idx}].exercise_id must be an integer."
                )
            sets = ex.get("sets", [])
            if not isinstance(sets, list):
                raise ValidationError(
                    f"completed_workouts[{idx}].exercises[{e_idx}].sets must be a JSON array."
                )
            for s_idx, s in enumerate(sets):
                if not isinstance(s, dict):
                    raise ValidationError(
                        f"completed_workouts[{idx}].exercises[{e_idx}].sets[{s_idx}] must be a JSON object."
                    )
                if not _is_int(s.get("set_number")):
                    raise ValidationError(
                        f"completed_workouts[{idx}].exercises[{e_idx}].sets[{s_idx}].set_number must be an integer."
                    )
                weight = s.get("weight_value")
                if weight is not None and not _is_number(weight):
                    raise ValidationError(
                        f"completed_workouts[{idx}].exercises[{e_idx}].sets[{s_idx}].weight_value must be numeric."
                    )
                rir = s.get("set_rir")
                if rir is not None and (not _is_int(rir) or not 0 <= rir <= 5):
                    raise ValidationError("set_rir must be an integer between 0 and 5.")
                actual_reps = s.get("actual_reps")
                if actual_reps is not None and not _is_int(actual_reps):
                    raise ValidationError(
                        f"completed_workouts[{idx}].exercises[{e_idx}].sets[{s_idx}].actual_reps must be an integer."
                    )
                is_completed = s.get("is_completed", False)
                if not isinstance(is_completed, bool) and not _is_int(is_completed):
                    raise ValidationError(
                        f"completed_workouts[{idx}].exercises[{e_idx}].sets[{s_idx}].is_completed must be boolean."
                    )
                total_sets += 1
                if bool(is_completed):
                    completed_sets += 1
    return completed_sets, total_sets


def validate_export_bytes(
    data: bytes,
    content_encoding: str = "",
) -> ValidatedExport:
    """Validate raw JSON or gzipped JSON bytes against ToastLift personal-data backup rules."""
    if not data:
        raise ValidationError("Export payload is empty.")
    raw_bytes = maybe_gunzip(data, content_encoding=content_encoding)
    if not raw_bytes.strip():
        raise ValidationError("Export JSON payload is empty.")
    try:
        text = raw_bytes.decode("utf-8")
    except UnicodeDecodeError as exc:
        raise ValidationError("Export payload is not valid UTF-8.") from exc

    try:
        root = json.loads(text, parse_constant=_reject_non_finite_constant)
    except ValidationError:
        raise
    except Exception as exc:
        raise ValidationError("Export payload is not valid JSON.") from exc

    if not isinstance(root, dict):
        raise ValidationError("Export JSON root must be an object.")

    if root.get("app") != APP_NAME:
        raise ValidationError("This is not a ToastLift backup (expected app=ToastLift).")

    backup_kind = root.get("backup_kind")
    if backup_kind != BACKUP_KIND:
        raise ValidationError(
            f"Unsupported backup_kind {backup_kind!r} (expected {BACKUP_KIND!r})."
        )

    schema_version = root.get("schema_version")
    if not _is_int(schema_version) or not (MIN_SCHEMA_VERSION <= schema_version <= MAX_SCHEMA_VERSION):
        raise ValidationError(
            f"Unsupported schema_version {schema_version!r} "
            f"(supported: {MIN_SCHEMA_VERSION}..{MAX_SCHEMA_VERSION})."
        )

    personal = root.get("personal_data")
    if not isinstance(personal, dict):
        raise ValidationError("This backup has no personal_data object.")

    profile = personal.get("profile")
    if not isinstance(profile, dict):
        raise ValidationError("This backup does not contain a profile object.")

    # Validate array sections
    completed_workouts = _validate_object_array(personal, "completed_workouts")
    custom_exercises = _validate_object_array(personal, "custom_exercises")
    workout_templates = _validate_object_array(personal, "workout_templates")
    aliases = _validate_object_array(personal, "user_confirmed_exercise_aliases")
    for other_array in (
        "equipment_inventory",
        "experiment_assignments",
        "earned_bounty_cards",
        "exercise_preferences",
        "exercise_generated_descriptions",
        "exercise_user_video_links",
        "movement_restrictions",
        "workout_feedback_signals",
        "programs",
    ):
        _validate_object_array(personal, other_array)

    for session_key in ("active_workout", "abandoned_workout"):
        sess = personal.get(session_key)
        if sess is not None and not isinstance(sess, dict):
            raise ValidationError(f"personal_data.{session_key} must be an object or null.")

    _validate_aliases(aliases)
    completed_sets_count, total_sets_count = _validate_completed_workouts(completed_workouts)
    exercise_templates_count = _validate_exercise_templates(personal.get("exercise_templates"))

    parsed_ts = parse_utc_timestamp(root.get("exported_at_utc"))
    if parsed_ts is not None:
        exported_at_utc, exported_at_epoch_us = parsed_ts
        exported_at_ambiguous = False
    else:
        exported_at_utc = None
        exported_at_epoch_us = None
        exported_at_ambiguous = True

    metadata = root.get("metadata") if isinstance(root.get("metadata"), dict) else {}
    app_version_name = metadata.get("app_version_name") if isinstance(metadata.get("app_version_name"), str) else None
    raw_vc = metadata.get("app_version_code")
    app_version_code = raw_vc if _is_int(raw_vc) else None

    return ValidatedExport(
        raw_bytes=raw_bytes,
        payload=root,
        schema_version=schema_version,
        backup_kind=backup_kind,
        exported_at_utc=exported_at_utc,
        exported_at_epoch_us=exported_at_epoch_us,
        exported_at_ambiguous=exported_at_ambiguous,
        app_version_name=app_version_name,
        app_version_code=app_version_code,
        completed_workouts_count=len(completed_workouts),
        completed_sets_count=completed_sets_count,
        total_sets_count=total_sets_count,
        custom_exercises_count=len(custom_exercises),
        workout_templates_count=len(workout_templates),
        exercise_templates_count=exercise_templates_count,
    )


def _maybe_gunzip_bounded(data: bytes, content_encoding: str, max_bytes: int) -> bytes:
    if not data:
        raise ValidationError("Request payload is empty.")
    is_gz = (
        "gzip" in (content_encoding or "").lower()
        or (len(data) >= 2 and data[:2] == GZIP_MAGIC)
    )
    if not is_gz:
        if len(data) > max_bytes:
            raise ValidationError(f"Payload exceeds maximum allowed size ({max_bytes} bytes).")
        return data
    try:
        with gzip.GzipFile(fileobj=io.BytesIO(data), mode="rb") as gz:
            decompressed = gz.read(max_bytes + 1)
    except OSError as exc:
        raise ValidationError("Invalid gzip-compressed payload.") from exc
    if len(decompressed) > max_bytes:
        raise ValidationError(f"Decompressed payload exceeds maximum allowed size ({max_bytes} bytes).")
    if not decompressed:
        raise ValidationError("Decompressed payload is empty.")
    return decompressed


def validate_live_workout_bytes(data: bytes, content_encoding: str = "") -> dict[str, Any]:
    """Validate an ephemeral live workout payload and return a normalized dict."""
    raw_bytes = _maybe_gunzip_bounded(data, content_encoding, MAX_LIVE_WORKOUT_BYTES)
    try:
        root = json.loads(raw_bytes.decode("utf-8"))
    except (UnicodeDecodeError, json.JSONDecodeError) as exc:
        raise ValidationError("Live workout payload is not valid UTF-8 JSON.") from exc
    if not isinstance(root, dict):
        raise ValidationError("Live workout payload must be a JSON object.")

    schema_version = root.get("schema_version", LIVE_WORKOUT_SCHEMA_VERSION)
    if not _is_int(schema_version) or schema_version < 1 or schema_version > 5:
        raise ValidationError(f"Unsupported live workout schema_version: {schema_version!r}.")

    session_id = root.get("session_id")
    if not isinstance(session_id, str) or not session_id.strip():
        raise ValidationError("live workout session_id must be a non-empty string.")
    session_id = session_id.strip()
    if len(session_id) > 128:
        raise ValidationError("live workout session_id is too long.")

    client_sequence = root.get("client_sequence", 0)
    if not _is_int(client_sequence) or client_sequence < 0:
        raise ValidationError("live workout client_sequence must be a non-negative integer.")

    title = root.get("title")
    if not isinstance(title, str) or not title.strip():
        raise ValidationError("live workout title must be a non-empty string.")

    started_parsed = parse_utc_timestamp(root.get("started_at_utc"))
    if started_parsed is None:
        raise ValidationError("live workout started_at_utc must be a valid UTC ISO-8601 timestamp.")
    started_at_utc = started_parsed[0]

    updated_raw = root.get("updated_at_utc")
    if updated_raw is not None:
        updated_parsed = parse_utc_timestamp(updated_raw)
        if updated_parsed is None:
            raise ValidationError("live workout updated_at_utc must be a valid UTC ISO-8601 timestamp.")
        updated_at_utc = updated_parsed[0]
    else:
        updated_at_utc = datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")

    is_paused = bool(root.get("is_paused", False))
    paused_at_utc = None
    if root.get("paused_at_utc") is not None:
        paused_parsed = parse_utc_timestamp(root.get("paused_at_utc"))
        if paused_parsed is None:
            raise ValidationError("live workout paused_at_utc must be a valid UTC ISO-8601 timestamp.")
        paused_at_utc = paused_parsed[0]

    raw_accum_paused = root.get("accumulated_paused_seconds", 0)
    if not _is_int(raw_accum_paused) or raw_accum_paused < 0:
        raise ValidationError("live workout accumulated_paused_seconds must be a non-negative integer.")

    raw_elapsed = root.get("elapsed_duration_seconds", 0)
    if not _is_int(raw_elapsed) or raw_elapsed < 0:
        raise ValidationError("live workout elapsed_duration_seconds must be a non-negative integer.")

    exercises_raw = root.get("exercises")
    if not isinstance(exercises_raw, list):
        raise ValidationError("live workout exercises must be a JSON array.")
    if len(exercises_raw) > 200:
        raise ValidationError("live workout has too many exercises.")

    normalized_exercises: list[dict[str, Any]] = []
    for e_idx, ex in enumerate(exercises_raw):
        if not isinstance(ex, dict):
            raise ValidationError(f"live workout exercises[{e_idx}] must be an object.")
        ex_id = ex.get("exercise_id")
        if not _is_int(ex_id):
            raise ValidationError(f"live workout exercises[{e_idx}].exercise_id must be an integer.")
        ex_name = ex.get("exercise_name")
        if not isinstance(ex_name, str) or not ex_name.strip():
            raise ValidationError(f"live workout exercises[{e_idx}].exercise_name must be a non-empty string.")
        sets_raw = ex.get("sets")
        if not isinstance(sets_raw, list):
            raise ValidationError(f"live workout exercises[{e_idx}].sets must be an array.")
        if len(sets_raw) > 100:
            raise ValidationError(f"live workout exercises[{e_idx}].sets has too many sets.")
        normalized_sets: list[dict[str, Any]] = []
        for s_idx, s in enumerate(sets_raw):
            if not isinstance(s, dict):
                raise ValidationError(f"live workout exercises[{e_idx}].sets[{s_idx}] must be an object.")
            set_num = s.get("set_number", s_idx + 1)
            if not _is_int(set_num) or set_num < 1:
                raise ValidationError(f"live workout exercises[{e_idx}].sets[{s_idx}].set_number must be positive.")
            actual_reps = s.get("actual_reps")
            if actual_reps is not None and (not _is_int(actual_reps) or actual_reps < 0):
                raise ValidationError(f"live workout exercises[{e_idx}].sets[{s_idx}].actual_reps invalid.")
            weight_val = s.get("weight_value")
            if weight_val is not None and not _is_number(weight_val):
                raise ValidationError(f"live workout exercises[{e_idx}].sets[{s_idx}].weight_value invalid.")
            rec_reps = s.get("recommended_reps")
            if rec_reps is not None and not _is_int(rec_reps):
                raise ValidationError(f"live workout exercises[{e_idx}].sets[{s_idx}].recommended_reps invalid.")
            rec_weight = s.get("recommended_weight_value")
            if rec_weight is not None and not _is_number(rec_weight):
                raise ValidationError(f"live workout exercises[{e_idx}].sets[{s_idx}].recommended_weight_value invalid.")
            set_rir = s.get("set_rir")
            if set_rir is not None and (not _is_int(set_rir) or set_rir < 0 or set_rir > 10):
                raise ValidationError(f"live workout exercises[{e_idx}].sets[{s_idx}].set_rir invalid.")
            wuv = s.get("work_unit_values")
            if wuv is None:
                wuv = {}
            elif not isinstance(wuv, dict):
                raise ValidationError(f"live workout exercises[{e_idx}].sets[{s_idx}].work_unit_values must be an object.")
            comp_ts = None
            if s.get("completed_at_utc") is not None:
                p = parse_utc_timestamp(s.get("completed_at_utc"))
                if p is not None:
                    comp_ts = p[0]
            normalized_sets.append(
                {
                    "set_number": int(set_num),
                    "target_reps": str(s.get("target_reps") or ""),
                    "recommended_reps": int(rec_reps) if rec_reps is not None else None,
                    "recommended_weight_value": float(rec_weight) if rec_weight is not None else None,
                    "recommended_weight_text": str(s.get("recommended_weight_text") or ""),
                    "actual_reps": int(actual_reps) if actual_reps is not None else None,
                    "weight_value": float(weight_val) if weight_val is not None else None,
                    "work_unit_values": {str(k): str(v) for k, v in wuv.items() if v is not None and str(v).strip() != ""},
                    "is_completed": bool(s.get("is_completed", False)),
                    "completed_at_utc": comp_ts,
                    "set_rir": int(set_rir) if set_rir is not None else None,
                }
            )
        last_rir = ex.get("last_set_reps_in_reserve")
        if last_rir is not None and (not _is_int(last_rir) or last_rir < 0 or last_rir > 10):
            raise ValidationError(f"live workout exercises[{e_idx}].last_set_reps_in_reserve invalid.")
        normalized_exercises.append(
            {
                "sort_order": int(ex.get("sort_order", e_idx)) if _is_int(ex.get("sort_order", e_idx)) else e_idx,
                "exercise_id": int(ex_id),
                "exercise_name": ex_name.strip(),
                "body_region": str(ex.get("body_region") or "").strip() or None,
                "target_muscle_group": str(ex.get("target_muscle_group") or "").strip() or None,
                "equipment": str(ex.get("equipment") or "").strip() or None,
                "intensity_category": str(ex.get("intensity_category") or "STANDARD").strip() or "STANDARD",
                "rest_seconds": int(ex["rest_seconds"]) if _is_int(ex.get("rest_seconds")) else None,
                "last_set_reps_in_reserve": int(last_rir) if last_rir is not None else None,
                "notes": str(ex.get("notes") or "")[:1000],
                "sets": normalized_sets,
            }
        )

    loc_id = root.get("location_mode_id")
    if loc_id is not None and not _is_int(loc_id):
        raise ValidationError("live workout location_mode_id must be an integer or null.")

    est_min = root.get("estimated_minutes")
    if est_min is not None and not _is_int(est_min):
        raise ValidationError("live workout estimated_minutes must be an integer or null.")

    return {
        "schema_version": int(schema_version),
        "session_id": session_id,
        "client_sequence": int(client_sequence),
        "title": title.strip(),
        "origin_type": str(root.get("origin_type") or "").strip() or None,
        "location_mode_id": int(loc_id) if loc_id is not None else None,
        "location_mode_name": str(root.get("location_mode_name") or "").strip() or None,
        "focus_key": str(root.get("focus_key") or "").strip() or None,
        "intensity_category": str(root.get("intensity_category") or "STANDARD").strip() or "STANDARD",
        "load_unit": str(root.get("load_unit") or "").strip() or None,
        "started_at_utc": started_at_utc,
        "updated_at_utc": updated_at_utc,
        "is_paused": is_paused,
        "paused_at_utc": paused_at_utc,
        "accumulated_paused_seconds": int(raw_accum_paused),
        "elapsed_duration_seconds": int(raw_elapsed),
        "estimated_minutes": int(est_min) if est_min is not None else None,
        "exercises": normalized_exercises,
    }
