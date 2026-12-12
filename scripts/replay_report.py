"""Summarize private six-day split traces and evaluate recorded predictions out of time."""
import hashlib
import json
import os
import random
import sys
from collections import Counter, defaultdict
from datetime import date, datetime, timedelta
from pathlib import Path
from statistics import mean, median

from replay_input import read_backup

SPLIT = ("upper_push_strength", "lower_high_reps", "upper_pull_strength",
         "upper_push_high_reps", "lower_strength", "upper_pull_high_reps")
SCENARIOS = "SAMPLE1 SAMPLE2 SAMPLE3 TAP_RIR TAP CAPACITY CEILING BOUND".split()


def instant(value):
    return datetime.fromisoformat(value.replace("Z", "+00:00"))


def summarize(trace, weeks, first, budget):
    if len(trace) != weeks * 5:
        raise ValueError("Incomplete trace")
    history, counts, muscle_sets = {}, Counter(), Counter()
    names = set()
    for i, w in enumerate(trace):
        focus = w["focus"]
        when = date.fromisoformat(w["date"])
        if (focus != SPLIT[(first+i) % 6] or w["day"] != i+1 or
                when != date.fromisoformat(trace[0]["date"]) + timedelta(days=7*(i//5)+(0, 1, 2, 4, 5)[i % 5]) or
                w["lane"] != ("HEAVY" if focus.endswith("_strength") else "HIGH_REPS")):
            raise ValueError("Wrong split rotation, dates or intensity")
        counts["over_budget"] += w["minutes"] > budget
        for e in w["exercises"]:
            key = e["id"], w["lane"]
            names.add(e["name"])
            action = e["strategy"]
            counts[action] += 1
            counts["slots"] += 1
            counts["preferred_equipment"] += e["equipment"] in ("Machine", "Cable")
            counts["anchored"] += e["anchored"]
            counts["beyond_ceiling"] += max(e["actual"]) > int(e["range"].split("-")[-1])
            counts["sets"] += len(e["actual"])
            counts["zero_reps"] += e["actual"].count(0)
            counts["missed_floor"] += min(e["actual"]) < int(e["range"].split("-")[0])
            counts["below_prefill"] += min(e["actual"]) < e["target"]
            assisted = e.get("assisted", "assisted" in e["name"].lower() and e["equipment"] == "Machine")
            counts["assisted"] += assisted
            counts["similar_regress"] += action == "REGRESS_LOAD" and e["source"] == "SIMILAR_EXERCISE_HISTORY"
            muscle_sets[e["muscle"]] += len(e["actual"])
            prev = history.get(key)
            if prev:
                counts["repeat"] += 1
                load, old = e.get("load"), prev.get("load")
                if assisted and load is not None and old is not None:
                    if action in ("INCREASE_LOAD", "REDUCE_ASSISTANCE", "REGRESS_LOAD", "ADD_ASSISTANCE"):
                        counts["assistance_changes"] += 1
                        harder = action in ("INCREASE_LOAD", "REDUCE_ASSISTANCE")
                        counts["wrong_assistance"] += (load >= old if harder else load <= old)
                if action == "REDUCE_REPS":
                    counts["rep_resets"] += 1
                    counts["no_rep_reset"] += e["target"] >= prev["target"]
                if load and old and not assisted:
                    counts["loaded_repeat"] += 1
                    counts["higher_load"] += load > old
                    counts["lower_load"] += load < old
                    counts["same_load_reps_up"] += load == old and e["target"] > prev["target"]
                    counts["unchanged"] += (load == old and e["target"] == prev["target"] and
                                            len(e["actual"]) == len(prev["actual"]))
                    counts["other_increase"] += load > old and action != "INCREASE_LOAD"
                    if action == "INCREASE_LOAD":
                        counts["jump"] += 1
                        counts["jump_gt25"] += load > old * 1.25
                        counts["jump_gt10"] += load > old * 1.10
                        counts["jump_miss"] += min(e["actual"]) < int(e["range"].split("-")[0])
                    if action == "REGRESS_LOAD":
                        counts["reduction"] += 1
                        counts["same_range_load"] += load == old and e["range"] == prev["range"]
                        counts["no_reduction"] += load >= old
                if action == "ADD_SET":
                    counts["add_set_repeat"] += 1
                    counts["no_extra_set"] += len(e["actual"]) <= len(prev["actual"])
                if action == "ADD_REPS":
                    counts["add_reps_repeat"] += 1
                    counts["no_extra_reps"] += e["target"] <= mean(prev["actual"])
                counts["after_miss_add_set"] += (action == "ADD_SET" and
                    mean(prev["actual"]) < int(prev["range"].split("-")[0]))
            if max(e["actual"]) > 0:
                history[key] = e
    return dict(counts=counts, sessions=len(trace), distinct=len(names), muscle_sets=muscle_sets,
                median_minutes=median(w["minutes"] for w in trace), first=trace[0]["date"], last=trace[-1]["date"],
                rotation=Counter(w["focus"] for w in trace))


def paired(rows):
    """Errors in native load units. Resample adjacent pairs of calendar weeks, including gaps."""
    if not rows:
        return dict(n=0)
    buckets = defaultdict(list)
    for day, rx, baseline, actual in rows:
        buckets[day - timedelta(days=day.weekday())].append(abs(rx-actual) - abs(baseline-actual))
    stats = dict(n=len(rows), active_weeks=len(buckets),
                 rx_mae=mean(abs(rx-y) for _, rx, _, y in rows),
                 prior_mae=mean(abs(b-y) for _, _, b, y in rows),
                 delta=mean(d for v in buckets.values() for d in v))
    if len(buckets) >= 12 and len(rows) >= 30:
        rng = random.Random(1211)
        span = (max(buckets)-min(buckets)).days//7 + 1
        calendar = [buckets.get(min(buckets) + timedelta(weeks=i), []) for i in range(span)]
        draws = []
        for _ in range(3000):
            indices = [rng.randrange(span) for _ in range((span+1)//2)]
            sample = [k for i in indices for k in (i, (i+1) % span)][:span]
            differences = [d for k in sample for d in calendar[k]]
            if differences:
                draws.append(mean(differences))
        draws.sort()
        stats["interval95"] = [draws[int(len(draws)*p)] for p in (.025, .975)]
    return stats


def observations(backup, omit, cutoff=None, end=None, simulations=None):
    # Score first completed rep set per exercise, with prior-session baseline frozen until session end.
    last, occurrence, counts = {}, Counter(), Counter()
    pairs, generated, ppl, projected = [], [], [], []
    for w in sorted(backup["personal_data"]["completed_workouts"], key=lambda x: instant(x["started_at_utc"])):
        now = instant(w["started_at_utc"])
        if end and now >= end:
            continue
        eligible = cutoff is None or now > cutoff
        updates = {}
        for e in sorted(w["exercises"], key=lambda e: e["sort_order"]):
            if e["exercise_id"] in omit:
                continue
            sets = sorted([s for s in e["sets"] if s["is_completed"] and (s["actual_reps"] or 0) > 0],
                          key=lambda s: s["set_number"])
            if not sets:
                continue
            key = e["exercise_id"], e["intensity_category"]
            if eligible:
                counts["logged_exercises"] += 1
                counts["rated"] += e["last_set_reps_in_reserve"] is not None
            s = sets[0]
            y, rx = s["weight_value"], s["recommended_weight_value"]
            if (y or 0) <= 0 or key in updates:
                continue
            updates[key] = (y, instant(w["completed_at_utc"]))
            if not eligible:
                continue
            is_ppl = w["focus_key"] in SPLIT and w["origin_type"] == "generated"
            if is_ppl and simulations:
                counts["future_loaded"] += 1
                values = [pred[key][occurrence[key]] for pred in simulations if occurrence[key] < len(pred[key])]
                occurrence[key] += 1
                if len(values) == len(simulations):
                    counts["matched"] += 1
                    if key in last and last[key][1] <= now:
                        projected.append((now.date(), median(values), last[key][0], y))
            if (rx or 0) <= 0:
                continue
            counts["weighted"] += 1
            counts["edited"] += rx != y
            if s["recommendation_source"] == "GENERATED_PLAN":
                counts["generated_weighted"] += 1
                counts["generated_edited"] += rx != y
            counts["high_confidence"] += (s["recommendation_confidence"] or 0) >= .9
            counts["high_confidence_edit"] += rx != y and (s["recommendation_confidence"] or 0) >= .9
            if key in last and last[key][1] <= now:
                pair = now.date(), rx, last[key][0], y
                pairs.append(pair)
                if s["recommendation_source"] == "GENERATED_PLAN":
                    generated.append(pair)
                if is_ppl:
                    ppl.append(pair)
        last.update(updates)
    return dict(counts=counts, all_sources=paired(pairs), generated_plan=paired(generated),
                ppl=paired(ppl), simulation_vs_followup=paired(projected))


def matched_reps(backup, omit, cutoff, end):
    """One pair per lift and lane at a common load, target range and reported effort."""
    before, after = {}, {}
    for w in sorted(backup["personal_data"]["completed_workouts"], key=lambda x: instant(x["started_at_utc"])):
        t = instant(w["started_at_utc"])
        if t >= end or t < cutoff - (end - cutoff) or w["focus_key"] not in SPLIT or w["origin_type"] != "generated":
            continue
        for e in w["exercises"]:
            if e["exercise_id"] in omit or e["last_set_reps_in_reserve"] is None:
                continue
            logged = [s for s in e["sets"] if s["is_completed"] and (s["actual_reps"] or 0) > 0]
            if not logged:
                continue
            s = max(logged, key=lambda x: x["set_number"])
            if (s["weight_value"] or 0) <= 0:
                continue
            key = (e["exercise_id"], e["intensity_category"], s["weight_value"], s["target_reps"],
                   e["last_set_reps_in_reserve"], len(logged))
            if instant(w["completed_at_utc"]) <= cutoff:
                before[key] = s["actual_reps"]
            elif t > cutoff and key in before:
                after[key[:2]] = s["actual_reps"] - before[key]
    return dict(matched_lanes=len(after), median_rep_change=median(after.values()) if after else None,
                improved=sum(d > 0 for d in after.values()), declined=sum(d < 0 for d in after.values()))


def report(folder, export, followup, weeks):
    manifest = json.loads((folder / "manifest.json").read_text())
    if hashlib.sha256(Path(export).read_bytes()).hexdigest() != manifest["sha256"]:
        raise ValueError("Use the same starting export as the saved run")
    backup = read_backup(export)
    profile = backup["personal_data"]["profile"]
    focus = profile["next_focus"]
    first = SPLIT.index(focus) if focus in SPLIT else 0
    out = dict(manifest=manifest, observations=observations(backup, manifest["omitted_ids"]), scenarios={})
    predictions = []
    choice = {}
    for scenario in SCENARIOS:
        trace = [json.loads(x) for x in (folder / f"{scenario}.jsonl").read_text().splitlines()]
        result = summarize(trace, weeks, first, profile["default_duration_minutes"])
        out["scenarios"][scenario] = result
        if scenario in ("TAP_RIR", "BOUND"):
            choice[scenario] = [set(e["id"] for e in w["exercises"]) for w in trace]
        if scenario.startswith("SAMPLE"):
            forecast = defaultdict(list)
            for w in trace:
                for e in w["exercises"]:
                    if e.get("load"):
                        forecast[e["id"], w["lane"]].append(e["load"])
            predictions.append(forecast)
        c = result["counts"]
        print(f"{scenario:9} {len(trace)} sessions  {c['slots']} exercises  {c['INCREASE_LOAD']} load increases  "
              f"{c['HOLD_AT_CEILING']} ceiling holds  {c['wrong_assistance']}/{c['assistance_changes']} wrong assistance  "
              f"{c['no_extra_set']}/{c['add_set_repeat']} add-set calls without more sets")
    out["equipment_changed_sessions"] = sum(a != b for a, b in zip(choice["TAP_RIR"], choice["BOUND"]))
    if followup:
        future = read_backup(followup)
        cutoff = instant(backup["exported_at_utc"])
        if instant(future["exported_at_utc"]) <= cutoff or future["personal_data"]["profile"]["units"] != profile["units"]:
            raise ValueError("Follow-up must be newer and in the same units")
        earlier = {x["started_at_utc"] for x in backup["personal_data"]["completed_workouts"]}
        later = {x["started_at_utc"] for x in future["personal_data"]["completed_workouts"]}
        if not earlier.intersection(later):
            raise ValueError("Expected a cumulative backup with matching workout history")
        end = instant(result["last"] + "T00:00:00+00:00") + timedelta(days=1)
        out["followup_exported"] = future["exported_at_utc"]
        out["followup"] = observations(future, manifest["omitted_ids"], cutoff, end, predictions)
        out["followup"]["matched_last_set"] = matched_reps(
            future, manifest["omitted_ids"], cutoff, min(end, instant(future["exported_at_utc"])))
        print("Follow-up", out["followup"])
    suffix = hashlib.sha256(Path(followup).read_bytes()).hexdigest()[:12] if followup else None
    result_file = folder / (f"backtest-{suffix}.json" if followup else "results.json")
    result_file.write_text(json.dumps(out, indent=2))
    print("Recorded first-set comparisons", out["observations"])
    print("Private results", result_file)


if __name__ == "__main__":
    path = Path(sys.argv[1])
    report(path, os.environ["EXPORT"], os.getenv("FOLLOWUP"), json.loads((path / "manifest.json").read_text())["weeks"])
