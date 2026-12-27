---
name: toastlift-analytics
description: >-
  Analyze ToastLift lifting history and active in-progress workouts through the
  read-only toastlift MCP server. Activate whenever the user asks about recent
  workouts, live mid-workout coaching, next-set weight targets, exercise
  progression, plateaus, PRs, or weekly muscle volume.
---

# ToastLift Workout Analytics & Live Coaching

Use the `toastlift` MCP server directly. **Never** search repositories, inspect Docker containers, read credentials, write ad-hoc retrieval scripts, or query SQLite directly for routine training analysis.

## Tool Selection (One Call First)

| User intent | First MCP call |
|---|---|
| "Analyze my last workout" / review a completed session | `get_workout_context(workout="latest", detail="standard")` |
| Live workout coaching / "what weight next?" / "how am I doing today?" | `get_live_workout(detail="standard")` |
| Weekly volume ("enough bicep volume this week?") | `get_muscle_volume(weeks=1, include_live=true)` |
| Single-exercise trend / PR history | `get_exercise_progress(exercise_name="...", detail="standard")` |
| Consistency, frequency, or weekly summary | `get_training_summary(weeks=4, detail="standard")` |
| Compare two workouts (including `live` vs `previous_similar`) | `compare_workouts(workout_a="...", workout_b="...")` |
| Plateaus, recent PRs, or filtered RIR/set/session queries | `query_training_data(mode="plateaus"\|"prs"\|"sessions"\|"sets", ...)` |
| Freshness / sync check | `get_sync_status()` |

## Progressive Disclosure

- Start with `detail="standard"` (or `"brief"` for quick factual checks).
- Only call `get_exercise_progress` or `detail="detailed"` for a specific exercise if the initial response reveals an anomaly worth investigating.

## Critical Interpretation Rules

1. **Live vs. Permanent History:**
   - `get_live_workout` returns **temporary, provisional** session state (`is_live: true`, `is_provisional: true`, `excluded_from_history: true`). It may be abandoned and never committed.
   - Never treat live sets as permanent PRs or mix `provisional_live_sets_by_muscle` into completed totals without labeling them separately.
   - Check `freshness.live_is_stale` and `freshness.live_age_seconds`; mention if live data is stale or if the workout is `paused`.
2. **Assisted Counterweight Machines:**
   - When `metric == "assistance_lower_is_better"` or flag `assisted_counterweight_lower_is_better` is present (e.g., Assisted Pull-Up / Dip Machine), **lower weight means stronger performance** (less assistance).
3. **Equipment & Comparability Caution:**
   - When `machine_or_cable_identity_untracked` or `large_load_change_check_equipment` is flagged, **do not assume strength loss or gain**—ask whether a different machine, cable stack/pulley ratio, or pin setup was used.
   - Note `previous_from_different_location` (e.g., Home vs. Gym) before comparing loads.
4. **RIR & Effort:**
   - RIR = Reps in Reserve (`0` = failure, `1-2` = hard working set, `3+` = submaximal/warmup). Absence of RIR means it was not logged, not that effort was zero.
5. **No Unsupported Claims:**
   - Cite actual logged numbers, units (`lb`/`kg`), dates, and training gaps (`days_since_prev_workout`). If data is missing or skipped, say so plainly.

For deeper metric definitions (clamped Epley e1RM, working-set cutoff, plateau criteria), read [references/data-semantics.md](./references/data-semantics.md).
