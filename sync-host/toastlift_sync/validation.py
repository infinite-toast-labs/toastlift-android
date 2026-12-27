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
