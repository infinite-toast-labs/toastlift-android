"""Build a private JVM fixture from the seed catalog and an unmodified personal backup."""
import hashlib
import json
import os
from pathlib import Path
import sqlite3
import subprocess
import sys


def read_backup(path):
    data = json.loads(Path(path).read_bytes())
    if data.get("app") != "ToastLift" or data.get("schema_version") not in (8, 9, 10):
        raise ValueError("Expected a ToastLift schema 8 through 10 JSON backup. Review adapter before using a new format.")
    return data


def catalog(data):
    db = sqlite3.connect(":memory:")
    with sqlite3.connect("file:functional_fitness_workout_generator.sqlite?mode=ro", uri=True) as source:
        source.backup(db)
    db.row_factory = sqlite3.Row
    db.execute("CREATE TABLE exercise_preferences (exercise_id INTEGER PRIMARY KEY, is_favorite, preference_score_delta)")
    db.executemany("INSERT INTO exercise_preferences VALUES (:exercise_id,:is_favorite,:preference_score_delta)",
                   data["exercise_preferences"])
    for table, key in [("exercises", None), ("exercise_equipment", "equipment"),
                       ("exercise_movement_patterns", "movement_patterns"),
                       ("exercise_planes_of_motion", "planes_of_motion")]:
        columns = [row[1] for row in db.execute(f"PRAGMA table_info({table})")]
        for ex in data["custom_exercises"]:
            db.execute(f"DELETE FROM {table} WHERE exercise_id=?", (ex["exercise_id"],))
            for row in ex[key] if key else [ex]:
                values = [ex["exercise_id"] if c == "exercise_id" else row.get(c) for c in columns]
                db.execute(f"INSERT INTO {table} VALUES ({','.join('?' * len(columns))})", values)
    return db


def candidate_sql(query):
    # The replay requests a generated pool without template IDs.
    template_filter = '${if (templateIds == null) "$bodyRegionFilter $focusFilter" else "e.exercise_id IN (${templateIds.joinToString(",") { "?" }})"}'
    return query.replace(template_filter, "$bodyRegionFilter $focusFilter")


def prepare(path, out):
    backup = read_backup(path)
    data = backup["personal_data"]
    profile = data["profile"]
    if (profile["preferred_split_program_name"] != "6-Day PPL Intensity"
            or profile["weekly_frequency_target"] != 5):
        raise ValueError("Expected 6-Day PPL Intensity with five sessions per week")
    if int(os.getenv("WEEKS", "27")) < 27:
        raise ValueError("Use 27 or more weeks")
    db = catalog(data)
    equipment = sorted({x["equipment_name"].strip() for x in data["equipment_inventory"]
                        if x["location_mode_id"] == profile["active_location_mode_id"] and x["is_available"]})
    if not equipment:
        raise ValueError("No active equipment available")
    source = Path("app/src/main/java/dev/toastlabs/toastlift/data/GeneratorRepository.kt").read_text()
    query = source.split("private fun queryCandidateExercises(", 1)[1].split("return db.rawQuery(", 1)[1].split('"""')[1]
    query = candidate_sql(query)
    # The application binds a Kotlin Set union. Android pads missing SQLite parameters with NULL.
    # Fail on an unfamiliar adapter instead of silently simulating stale binding behavior.
    if "(availableEquipment + availableEquipment + availableEquipment).toTypedArray()" in source:
        args = equipment + [None] * (2 * len(equipment))
    elif "availableEquipment.toList() + availableEquipment + availableEquipment).toTypedArray()" in source:
        args = equipment * 3
    else:
        raise ValueError("Review candidate SQL bindings in GeneratorRepository before replay")
    omit = {r[0] for r in db.execute("SELECT exercise_id FROM exercises WHERE lower(primary_exercise_classification)='cardio'")}
    omit.update(x["exercise_id"] for x in data["custom_exercises"] if x["work_units"])
    omit.update(x[0] for x in db.execute("SELECT DISTINCT exercise_id FROM exercise_work_units"))
    pools, audit = {}, {}
    for region in ["Upper Body", "Lower Body"]:
        sql = (query.replace("$bodyRegionFilter", f"e.body_region IN ('{region}', 'Full Body', 'Core')")
               .replace("$focusFilter", "").replace("$placeholders", ",".join("?" * len(equipment))))
        current, complete = [[r[0] for r in db.execute(sql, params) if r[0] not in omit]
                             for params in (args, equipment * 3)]
        pools[region] = current
        pools["bound " + region] = complete
        missing = set(complete) - set(current)
        audit[region] = dict(current=len(current), fully_bound=len(complete), missing=len(missing),
                             extra=len(set(current)-set(complete)),
                             missing_examples=[r[0] for r in db.execute("SELECT name,exercise_id FROM exercises ORDER BY name")
                                               if r[1] in missing][:4])
    rows = {}
    for row in db.execute(query.split("WHERE $bodyRegionFilter")[0]):
        if row[0] not in omit:
            rows[row[0]] = list(row)
    history, responses = [], []
    for w in sorted(data["completed_workouts"], key=lambda x: x["started_at_utc"], reverse=True):
        for ex in sorted(w["exercises"], key=lambda x: x["sort_order"]):
            eid = ex["exercise_id"]
            sets = [s for s in ex["sets"] if s["is_completed"] and (s["actual_reps"] or 0) > 0]
            if eid in omit or not sets:
                continue
            if eid not in rows:
                raise ValueError(f"Unknown exercise {eid}, check seed database")
            if ex["last_set_reps_in_reserve"] is not None and all(
                s["recommended_reps"] and (s["weight_value"] or 0) > 0
                and s["weight_value"] == s["recommended_weight_value"] for s in sets
            ):
                responses.append(dict(rir=ex["last_set_reps_in_reserve"],
                                      errors=[s["actual_reps"] - s["recommended_reps"] for s in sets]))
            for s in sorted(sets, key=lambda s: s["set_number"]):
                history.append(dict(id=eid, start=w["started_at_utc"], workout=w["performed_workout_id"],
                                    order=ex["sort_order"], lane=ex["intensity_category"], number=s["set_number"],
                                    target=s["target_reps"] or "", reps=s["actual_reps"], load=s["weight_value"],
                                    rir=ex["last_set_reps_in_reserve"], set_rir=s.get("set_rir"), rpe=ex["last_set_rpe"], end=s["completed_at_utc"],
                                    last=s["set_number"] == max(x["set_number"] for x in sets)))
    if not history or not responses:
        raise ValueError("Need completed resistance sets with ratings at recommended loads")
    keep = set(sum(pools.values(), [])) | {s["id"] for s in history}
    fixture = dict(profile=profile, equipment=equipment, catalog=[rows[k] for k in sorted(keep)], pools=pools,
                   history=history, responses=responses, restrictions=data["movement_restrictions"], preferences=data["exercise_preferences"],
                   exported=backup["exported_at_utc"])
    (out / "input.json").write_text(json.dumps(fixture))
    meta = dict(exported=backup["exported_at_utc"], version=backup["metadata"]["app_version_name"],
                weeks=int(os.getenv('WEEKS', '27')), sha256=hashlib.sha256(Path(path).read_bytes()).hexdigest(), sets=len(history), response_pool=len(responses),
                sessions=len({x["workout"] for x in history}), pools=audit, omitted_ids=sorted(omit),
                commit=subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip(),
                dirty=bool(subprocess.check_output(["git", "status", "--porcelain"])))
    (out / "manifest.json").write_text(json.dumps(meta, indent=2))


if __name__ == "__main__":
    os.umask(0o077)
    output = Path(sys.argv[2])
    output.mkdir(parents=True, exist_ok=False)
    prepare(sys.argv[1], output)
