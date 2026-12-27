# ToastLift Analytics Data Semantics

## Strength Metrics

- **Estimated 1RM (`e1rm`)**: ToastLift uses a clamped Epley formula with actual reps and no assumed RIR:
  `effective_reps = reps if reps <= 12 else 12 + (reps - 12) * 0.65`
  `e1rm = weight * (1 + effective_reps / 30)`
- **Working-Set Filter**: Warmup sets below 80% of a session's peak weight (occurring before the peak set) are excluded from e1RM calculations on standard weighted lifts.
- **Assisted Counterweight (`assistance_lower_is_better`)**: Assisted pull-up, chin-up, and dip machines report the counterweight assistance. Lower assistance at equal or higher reps is an improvement; all-time PR is the **minimum** assistance weight.
- **Rep / Work-Unit Exercises**: Bodyweight movements use max completed reps; timed or distance work uses work-unit values (`hold_sec`, `meters`, etc.).

## Comparability Flags

- `assisted_counterweight_lower_is_better`: Invert weight direction when interpreting progress.
- `machine_or_cable_identity_untracked`: Machines and cable stacks vary substantially by leverage, pulley ratio, and brand; ToastLift does not distinguish two different machines sharing one exercise entry.
- `large_load_change_check_equipment`: Session metric shifted >= 25% vs. previous comparable session; verify machine/unit/pin setup before diagnosing strength regression.
- `previous_from_different_location`: No prior session at the current location mode existed, so comparison fell back to another location (e.g. Home vs. Gym).
- `added_or_substituted_vs_template`: Exercise was not in the template's saved exercise order.

## Ephemeral Live Sessions

- Live workouts are stored per device in an isolated table (`live_workouts`) with automatic expiration (default 18 hours) and staleness warning (default 15 minutes since last update).
- Abandoning a workout tombstones the live session so delayed uploads cannot resurrect it; resuming an abandoned workout uploads fresh state with a higher monotonic `client_sequence`.
- Finishing a workout commits the permanent encrypted backup and atomically clears the temporary live session.

## Plateau Detection (`query_training_data(mode="plateaus")`)

- Requires at least 3 logged sessions of an exercise inside the requested window.
- Flags exercises whose recent trend over up to the last 4 sessions is `flat` (< 2.5% move) or `down`, with no new best performance on the latest session.
