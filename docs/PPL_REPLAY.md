# Replaying 6-Day PPL Intensity

Use this offline research tool to check what the app will ask for after repeated completions. It runs on the JVM inside the Android development sandbox. It never installs an app or writes to a live database.

## Run and preserve a checkpoint

From the repository root, put the schema 8 ToastLift JSON backup in a private directory. Use Python 3.10+, the standard Android build environment and the sibling AppReveal checkout used by `make test`. If that checkout is missing, use `make prepare-appreveal` first.

```sh
make simulate EXPORT=artifacts/replay/start.json RUN=baseline
make backtest RUN=baseline EXPORT=artifacts/replay/start.json FOLLOWUP=artifacts/replay/later.json
make simulate EXPORT=artifacts/replay/later.json RUN=next
```

Run the first command now and the others when you have a new cumulative export. Keep the original backup and run directory together in private storage. Git intentionally ignores them. Use a different RUN for each forecast. Omitting RUN generates a UTC timestamp. WEEKS defaults to 27 and can increase. To compare two engine versions, run the same starting export with the same horizon at each revision under distinct names. Preserve forecasts before seeing new outcomes.

Each directory under `artifacts/replay/` contains sensitive data. The manifest records the input SHA-256, version, Git revision, working tree status, weeks, catalog audit and sample counts. The normalized input and eight JSONL files support inspection by session and exercise. Each line records exercise order, lane, load, target, actual reps, effort, strategy and decision trace. The summary is in `results.json`. A later comparison writes `backtest-<hash>.json` keyed by the follow-up file. To simulate and immediately score historical data, add FOLLOWUP to the first command. Only the initial export enters the simulation.

## What is being replayed

The starting profile must select 6-Day PPL Intensity and five weekly visits. This exercises the free generated split flow in GeneratorRepository and ToastLiftViewModel. A separately scheduled TrainingProgram with pinned exercises, weekly multipliers, readiness branches and checkpoints follows another path. Use a checkpoint with no active block, and no in-progress workout you want to retain.

1. The Python adapter copies the committed SQLite seed into memory and overlays custom exercise metadata and preference scores by integer ID. It runs the repository candidate SQL for upper and lower body with active equipment. Cardio and work-unit movements are excluded. Only completed positive-rep sets enter history. Workout start time, individual set times, order, effort on the last logged set, exercise metadata and stored intensity categories are preserved. Legacy STANDARD sets remain STANDARD. The runner imports generation-relevant profile fields, current restrictions and saved preferences. It leaves UI flags, unrelated settings, old program state, templates and reward data out of decisions.
2. The six focuses rotate continuously from next_focus, with the first split entry as fallback. Visits occur Monday, Tuesday, Wednesday, Friday and Saturday at 10 am Chicago time, starting the first Monday after export. There is no Monday reset. Across 27 weeks each focus appears 22 or 23 times. No rerolls, edits, missed visits or new preference signals are simulated.
3. PplReplayTest calls production candidate windowing (240), WorkoutGenerationFacade.generate and ExercisePrescriptionEngine.prescribe. It passes the suggested weight as the planned target, just as the active session does. All exercises in a visit see the same prior history. After the session, completed rows are prepended in exercise and set order. Each set takes 40 seconds plus planned rest, and the last rating determines RPE as 10 minus reps in reserve (RIR). The runner models persistence in memory. Android storage, UI navigation, actual rest, timer behavior and training adaptations are outside this test. An empty plan fails instead of invoking the fallback.
4. The report validates the sequence, calendar and lanes independently. A repeat compares with the most recent simulated completion of the same exercise ID and lane, even if the slot or target range changed. An add-set mismatch means the final number of sets was equal or lower. An add-reps mismatch compares the target to prior mean actual reps. Load changes compare the final rounded numbers. Strategy and observed change are separate metrics. A change in slot, time budget or range can explain a difference. The engine caps automatic external load increases at 10%. Track HOLD_AT_CEILING alongside jump_gt10 to catch stalls when the smallest available step is too large. When the next lower load would drop more than 25%, track rep_resets and no_rep_reset against the previous target. These thresholds are product choices. The report scores machine assistance separately, including zero. A harder prescription must reduce assistance and an easier one must increase it. wrong_assistance counts equal or reversed settings among assistance_changes. Historical reports included assistance in external load totals.

## Eight independent runs

Each run starts with the same exported history. Each uses a deterministic Java Random sequence for variation seeds. The runs are sensitivity checks on a single profile. Their sessions are correlated.

| Run | Completion model |
|---|---|
| SAMPLE1–3 | Accept the prefilled weight. Sample with replacement one whole exercise's actual-minus-recommended rep differences and final RIR from rated historical completions where all logged sets used their positive recommended weights and had recommended reps. Repeat the last difference for extra sets, truncate excess sets, floor at one rep. Variation seeds 61211–61213, response seeds 12049–12051. |
| TAP_RIR | Complete every prefill at RIR 2. |
| TAP | Complete every prefill with effort missing. This tests absent signals, even though the normal exercise finish flow requests effort. |
| CAPACITY | Use a separate, deliberately simplified capacity constraint described below. |
| CEILING | Complete all sets at the upper limit and RIR 3. An intentionally extreme positive control. |
| BOUND | Repeat TAP_RIR with all three equipment lists bound. Compare exercise membership per day, ignoring order. Downstream differences accumulate. |

Controls use variation seed 61211. Sampling pools exercises and eras because lane-specific data can be sparse. It retains outliers and can exceed a target ceiling. It ignores the effect of changing the load on achievable reps and the likelihood of a manual substitution. Treat the output as engine behavior under the specified inputs. It cannot predict strength gains.

CAPACITY starts with the middle sorted value (upper middle for two) of up to three recent session maxima of weight × (1 + (reps + reserve)/30), using positive weights, 1–30 reps and only known final-set reserve. Without an anchor, initial capacity assumes the first prefill plus two reps. Capacity scales by 1 + 0.002 × zero-based visit/5 + 0.025 × a standard Gaussian clipped to ±2, seeded by 317 + visit × 100003 + exercise ID. Possible reps are rounded from 30 × (capacity/load − 1) minus the zero-based set number, floored at zero and capped at the prefill for logging. Final RIR is spare capacity clipped to 0–4. Zero-rep sets stay in the audit only. Unweighted sets use the prefill without effort. This stress test assumes ordinary external resistance and is unsuitable for interpreting assisted-machine performance.

Both production queries now bind three lists. BOUND should match TAP_RIR. The adapter also recognizes the earlier Kotlin Set union that supplied one list to three groups of placeholders. [Android SQLiteProgram](https://raw.githubusercontent.com/aosp-mirror/platform_frameworks_base/master/core/java/android/database/sqlite/SQLiteProgram.java) leaves omitted values null. [SQLite IN and NOT IN](https://www.sqlite.org/lang_expr.html#the_in_and_not_in_operators) then affect secondary and additional equipment filters. Review the adapter whenever the SQL, bindings, schema, focus normalization, history mapping, session creation or candidate limit changes. The tool stops on unknown bindings or backup schema.

## Backtesting and interpretation

For historical calibration, order workouts by start and use the first completed positive-rep set per exercise and intensity with positive recorded and recommended loads. Compare the stored recommendation with the first logged load from the preceding eligible workout in that lane. Hold all baseline updates until the session ends. Exclude overlaps. A nonmatching value is a discrepancy, which can reflect warmups, changed equipment or intentional edits. Recorded recommendations can span many engine versions. The all-source, GENERATED_PLAN and generated PPL subsets answer different questions.

The primary paired error is absolute recommendation error minus absolute previous-load error in the export's units. Negative favors the app. With at least 30 pairs over 12 active weeks, the report gives an exploratory percentile interval from 3,000 circular moving-block resamples of two adjacent UTC calendar weeks (seed 1211), including empty weeks. This is a reporting threshold, not a power guarantee. Compare estimates and coverage, not just whether zero lies outside an interval.

A follow-up must be newer, in the same units and share history. Use a cumulative export from the same person and device lineage. Only new starts after the cutoff through the final simulated UTC date are scored. Stored recommendation errors use the real history available at each visit. Simulation forecasts are frozen. Match the nth positive-load exposure per exercise and lane in generated PPL workouts to the median nth prediction across all three samples, requiring all three and a real prior for paired errors. Check future_loaded, matched and paired n for selection loss. This measures load agreement conditional on exercising that lift. It does not measure exercise selection or causal impact.

For a separate outcome, matched_last_set compares the last logged reps in equal windows before and after the cutoff, using the latest matched generated PPL observation per exercise and lane at identical load, target range, set count and RIR. Few matches, changes of machine or technique, and self-reported effort limit interpretation. For evidence about an engine change, record rollout dates, freeze the metric and comparison window in advance, and track missing sessions, substitutions and overrides. A randomized or counterbalanced comparison of eligible prescriptions would support stronger conclusions than a single before/after export.

Run `make test-replay` for the metric and time-boundary checks and `make test` for the debug unit suite. The private JVM replay only runs with the simulation environment set by Make.
