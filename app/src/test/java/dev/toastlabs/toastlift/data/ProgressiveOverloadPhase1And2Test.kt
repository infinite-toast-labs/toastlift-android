package dev.toastlabs.toastlift.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ProgressiveOverloadPhase1And2Test {
    private val facade = WorkoutGenerationFacade()
    private val prescriptionEngine = ExercisePrescriptionEngine()
    private val now = Instant.parse("2026-12-09T18:00:00Z")

    @Test
    fun heavyLaneIsNotContaminatedByInterveningHighRepsSession() {
        val bench = candidate(
            id = 101L,
            name = "Machine Chest Press",
            targetMuscle = "Chest",
            equipment = "Machine",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
        )
        // Monday: HEAVY 185 x 8,8,8 @ RIR 2 (top of 4-8 range) -> deserves INCREASE_LOAD
        // Thursday: HIGH_REPS 135 x 12,12,7 @ RIR 0 (missed floor 8 on last set, hard burn)
        val history = listOf(
            historySet(bench.id, bench.name, "2026-12-02T18:00:00Z", 1, "4-8", 8, 185.0, 2, ExerciseIntensityCategory.HEAVY),
            historySet(bench.id, bench.name, "2026-12-02T18:00:00Z", 2, "4-8", 8, 185.0, 2, ExerciseIntensityCategory.HEAVY),
            historySet(bench.id, bench.name, "2026-12-02T18:00:00Z", 3, "4-8", 8, 185.0, 2, ExerciseIntensityCategory.HEAVY),
            historySet(bench.id, bench.name, "2026-12-05T18:00:00Z", 1, "8-12", 12, 135.0, 0, ExerciseIntensityCategory.HIGH_REPS),
            historySet(bench.id, bench.name, "2026-12-05T18:00:00Z", 2, "8-12", 12, 135.0, 0, ExerciseIntensityCategory.HIGH_REPS),
            historySet(bench.id, bench.name, "2026-12-05T18:00:00Z", 3, "8-12", 7, 135.0, 0, ExerciseIntensityCategory.HIGH_REPS),
        )

        val result = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                rawFocusKey = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HEAVY,
                candidates = listOf(bench),
                history = history,
            ),
        )

        val prescribed = result.exercises.single()
        assertEquals("INCREASE_LOAD", prescribed.overloadStrategy)
        assertEquals(190.0, prescribed.suggestedWeight ?: 0.0, 0.01)
        assertTrue(prescribed.decisionTrace.contains("lane=heavy"))
    }

    @Test
    fun noStructuralDeflationOnHeavyOrHypertrophyLoadIncreaseAndHold() {
        val press = candidate(
            id = 102L,
            name = "Barbell Bench Press",
            targetMuscle = "Chest",
            equipment = "Barbell",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
        )
        // Heavy 4-6: hit 100 x 6,6,6 @ RIR 2 -> INCREASE_LOAD must step UP to 105 lb (previously dropped to 95 lb!)
        val heavyHistory = listOf(
            historySet(press.id, press.name, "2026-12-02T18:00:00Z", 1, "4-6", 6, 100.0, 2, ExerciseIntensityCategory.HEAVY),
            historySet(press.id, press.name, "2026-12-02T18:00:00Z", 2, "4-6", 6, 100.0, 2, ExerciseIntensityCategory.HEAVY),
            historySet(press.id, press.name, "2026-12-02T18:00:00Z", 3, "4-6", 6, 100.0, 2, ExerciseIntensityCategory.HEAVY),
        )
        val heavyResult = facade.generate(
            request(
                profile = profile(goal = "Strength", units = "imperial"),
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                rawFocusKey = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HEAVY,
                candidates = listOf(press),
                history = heavyHistory,
            ),
        ).exercises.single()

        assertEquals("INCREASE_LOAD", heavyResult.overloadStrategy)
        assertEquals(105.0, heavyResult.suggestedWeight ?: 0.0, 0.01)

        // Hold steady: 100 x 8 @ RIR 1 in Hypertrophy STANDARD (target RIR 2) must hold at 100 lb (not deflate to 90 lb!)
        val holdHistory = listOf(
            historySet(press.id, press.name, "2026-12-05T18:00:00Z", 1, "6-10", 8, 100.0, 1, ExerciseIntensityCategory.STANDARD),
            historySet(press.id, press.name, "2026-12-05T18:00:00Z", 2, "6-10", 8, 100.0, 1, ExerciseIntensityCategory.STANDARD),
        )
        val holdResult = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                splitProgramName = "Push Pull Legs",
                focus = "push_day",
                intensityIntent = IntensityPrescriptionIntent.STANDARD,
                candidates = listOf(press),
                history = holdHistory,
            ),
        ).exercises.single()

        assertEquals("HOLD_STEADY", holdResult.overloadStrategy)
        assertEquals(100.0, holdResult.suggestedWeight ?: 0.0, 0.01)
    }

    @Test
    fun addRepsStrategyPrescribesLastRepsPlusOneAndIgnoresCrossLaneTargetMiss() {
        val exercise = WorkoutExercise(
            exerciseId = 103L,
            name = "Incline Dumbbell Press",
            bodyRegion = "Upper Body",
            targetMuscleGroup = "Chest",
            equipment = "Dumbbell",
            sets = 3,
            repRange = "8-12",
            restSeconds = 75,
            rationale = "",
            suggestedWeight = 50.0,
            overloadStrategy = "ADD_REPS",
        )
        val detail = detail(exercise.exerciseId, exercise.name, "Chest", "Dumbbell", "Compound")
        val history = listOf(
            // Most recent overall is a HEAVY 6-rep session (would falsely trigger latestTargetMiss < 8 if unfiltered!)
            historySet(exercise.exerciseId, exercise.name, "2026-12-07T18:00:00Z", 1, "4-8", 6, 70.0, 2, ExerciseIntensityCategory.HEAVY),
            // Same-lane HIGH_REPS session did 10, 10, 9 (avg 9.67 -> rounds to 10 -> ADD_REPS prescribes 11!)
            historySet(exercise.exerciseId, exercise.name, "2026-12-04T18:00:00Z", 1, "8-12", 10, 50.0, 2, ExerciseIntensityCategory.HIGH_REPS),
            historySet(exercise.exerciseId, exercise.name, "2026-12-04T18:00:00Z", 2, "8-12", 10, 50.0, 2, ExerciseIntensityCategory.HIGH_REPS),
            historySet(exercise.exerciseId, exercise.name, "2026-12-04T18:00:00Z", 3, "8-12", 9, 50.0, 2, ExerciseIntensityCategory.HIGH_REPS),
        )

        val prescription = prescriptionEngine.prescribe(
            ExercisePrescriptionRequest(
                workoutExercise = exercise,
                exerciseDetail = detail,
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                history = history,
                plannedLoadTarget = 50.0,
                plannedSetCount = 3,
                intensityCategory = ExerciseIntensityCategory.HIGH_REPS,
            ),
        )

        assertEquals(11, prescription.recommendedRepCount)
        assertEquals(50.0, prescription.recommendedWeight ?: 0.0, 0.01)
    }

    @Test
    fun warmInSetsAndFatiguedFinalSetDoNotTriggerFalseRegression() {
        val press = candidate(
            id = 104L,
            name = "Barbell Incline Bench Press",
            targetMuscle = "Chest",
            equipment = "Barbell",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
        )
        // Warm-in 95 x 5 (< 80% of 185), then working 185 x 12, 11, 7 (avg 10.0 >= 8 floor!)
        val history = listOf(
            historySet(press.id, press.name, "2026-12-05T18:00:00Z", 1, "8-12", 5, 95.0, 2, ExerciseIntensityCategory.HIGH_REPS),
            historySet(press.id, press.name, "2026-12-05T18:00:00Z", 2, "8-12", 12, 185.0, 2, ExerciseIntensityCategory.HIGH_REPS),
            historySet(press.id, press.name, "2026-12-05T18:00:00Z", 3, "8-12", 11, 185.0, 2, ExerciseIntensityCategory.HIGH_REPS),
            historySet(press.id, press.name, "2026-12-05T18:00:00Z", 4, "8-12", 7, 185.0, 2, ExerciseIntensityCategory.HIGH_REPS),
        )

        val result = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                rawFocusKey = FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HIGH_REPS,
                candidates = listOf(press),
                history = history,
            ),
        ).exercises.single()

        assertEquals("ADD_REPS", result.overloadStrategy)
        assertEquals(185.0, result.suggestedWeight ?: 0.0, 0.01)
    }

    @Test
    fun lightDumbbellStepEconomicsExtendsRepCeilingAndHoldsWhenNextStepIsTooLarge() {
        val lateralRaise = candidate(
            id = 105L,
            name = "Dumbbell Lateral Raise",
            targetMuscle = "Shoulders",
            equipment = "Dumbbell",
            classification = "Isolation",
            movementPatterns = listOf("Shoulder Abduction"),
        )
        // At 20 lb with 5 lb DB steps (25% jump!), 12 reps is NOT yet enough to jump to 25 lb -> extends rep ceiling & ADD_REPS
        val midProgressHistory = listOf(
            historySet(lateralRaise.id, lateralRaise.name, "2026-12-05T18:00:00Z", 1, "8-12", 12, 20.0, 2, ExerciseIntensityCategory.HIGH_REPS, targetMuscle = "Shoulders"),
            historySet(lateralRaise.id, lateralRaise.name, "2026-12-05T18:00:00Z", 2, "8-12", 12, 20.0, 2, ExerciseIntensityCategory.HIGH_REPS, targetMuscle = "Shoulders"),
        )
        val extendedResult = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                splitProgramName = FORMULA_B_SPLIT_PROGRAM_NAME,
                focus = FORMULA_B_REAR_SIDE_DELTS_DAY_FOCUS_KEY,
                rawFocusKey = FORMULA_B_REAR_SIDE_DELTS_HIGH_REPS_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HIGH_REPS,
                candidates = listOf(lateralRaise),
                history = midProgressHistory,
            ),
        ).exercises.single()

        assertTrue(extendedResult.decisionTrace.contains("step_economics=extended_rep_band"))
        val ceiling = extendedResult.repRange.substringAfter('-').toInt()
        assertTrue("Expected extended ceiling > 12, got ${extendedResult.repRange}", ceiling > 12)
        assertEquals("ADD_REPS", extendedResult.overloadStrategy)
        assertEquals(20.0, extendedResult.suggestedWeight ?: 0.0, 0.01)

        // Reaching the extended ceiling does not make a 25% jump an appropriate automatic setting.
        val readyHistory = listOf(
            historySet(lateralRaise.id, lateralRaise.name, "2026-12-05T18:00:00Z", 1, "8-18", 18, 20.0, 2, ExerciseIntensityCategory.HIGH_REPS, targetMuscle = "Shoulders"),
            historySet(lateralRaise.id, lateralRaise.name, "2026-12-05T18:00:00Z", 2, "8-18", 18, 20.0, 2, ExerciseIntensityCategory.HIGH_REPS, targetMuscle = "Shoulders"),
        )
        val jumpResult = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                splitProgramName = FORMULA_B_SPLIT_PROGRAM_NAME,
                focus = FORMULA_B_REAR_SIDE_DELTS_DAY_FOCUS_KEY,
                rawFocusKey = FORMULA_B_REAR_SIDE_DELTS_HIGH_REPS_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HIGH_REPS,
                candidates = listOf(lateralRaise),
                history = readyHistory,
            ),
        ).exercises.single()

        assertEquals("HOLD_AT_CEILING", jumpResult.overloadStrategy)
        assertEquals(20.0, jumpResult.suggestedWeight ?: 0.0, 0.01)
    }

    @Test
    fun effortCreepGuardBlocksPrematureLoadJumpAndRirImprovementCreditsProgress() {
        val press = candidate(
            id = 106L,
            name = "Machine Chest Press",
            targetMuscle = "Chest",
            equipment = "Machine",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
        )
        // Effort creep: went from 185 x 8 @ RIR 3 down to 185 x 8 @ RIR 0 (true RIR-adjusted e1RM dropped)
        val creepHistory = listOf(
            historySet(press.id, press.name, "2026-11-28T18:00:00Z", 1, "4-8", 8, 185.0, 3, ExerciseIntensityCategory.HEAVY),
            historySet(press.id, press.name, "2026-11-28T18:00:00Z", 2, "4-8", 8, 185.0, 3, ExerciseIntensityCategory.HEAVY),
            historySet(press.id, press.name, "2026-12-05T18:00:00Z", 1, "4-8", 8, 185.0, 0, ExerciseIntensityCategory.HEAVY),
            historySet(press.id, press.name, "2026-12-05T18:00:00Z", 2, "4-8", 8, 185.0, 0, ExerciseIntensityCategory.HEAVY),
        )
        val creepResult = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                rawFocusKey = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HEAVY,
                candidates = listOf(press),
                history = creepHistory,
            ),
        ).exercises.single()

        assertEquals("HOLD_STEADY", creepResult.overloadStrategy)
        assertTrue(creepResult.decisionTrace.contains("effort_creep_guard=true"))

        // RIR improvement: 185 x 6 @ RIR 1 -> 185 x 6 @ RIR 2 -> credited as rir_improved and ADD_REPS
        val rirGainHistory = listOf(
            historySet(press.id, press.name, "2026-11-28T18:00:00Z", 1, "4-8", 6, 185.0, 1, ExerciseIntensityCategory.HEAVY),
            historySet(press.id, press.name, "2026-11-28T18:00:00Z", 2, "4-8", 6, 185.0, 1, ExerciseIntensityCategory.HEAVY),
            historySet(press.id, press.name, "2026-12-05T18:00:00Z", 1, "4-8", 6, 185.0, 2, ExerciseIntensityCategory.HEAVY),
            historySet(press.id, press.name, "2026-12-05T18:00:00Z", 2, "4-8", 6, 185.0, 2, ExerciseIntensityCategory.HEAVY),
        )
        val rirGainResult = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                rawFocusKey = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HEAVY,
                candidates = listOf(press),
                history = rirGainHistory,
            ),
        ).exercises.single()

        assertTrue(rirGainResult.decisionTrace.contains("rir_improved=true"))
        assertEquals("ADD_REPS", rirGainResult.overloadStrategy)
    }

    @Test
    fun restCreepBlocksLoadJumpAndShorterRestCreditsHighRepDensity() {
        val fly = candidate(
            id = 107L,
            name = "Cable Chest Fly",
            targetMuscle = "Chest",
            equipment = "Cable",
            classification = "Isolation",
            movementPatterns = listOf("Horizontal Push"),
        )
        // Baseline rests ~90s; latest session rested ~200s to hit top of range -> rest_creep_guard -> HOLD_STEADY
        val tPrev = Instant.parse("2026-11-28T18:00:00Z")
        val tLast = Instant.parse("2026-12-05T18:00:00Z")
        val restCreepHistory = listOf(
            historySet(fly.id, fly.name, tPrev.toString(), 1, "8-12", 11, 100.0, 1, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tPrev),
            historySet(fly.id, fly.name, tPrev.toString(), 2, "8-12", 11, 100.0, 1, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tPrev.plusSeconds(90)),
            historySet(fly.id, fly.name, tPrev.toString(), 3, "8-12", 11, 100.0, 1, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tPrev.plusSeconds(180)),
            historySet(fly.id, fly.name, tLast.toString(), 1, "8-12", 12, 100.0, 1, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tLast),
            historySet(fly.id, fly.name, tLast.toString(), 2, "8-12", 12, 100.0, 1, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tLast.plusSeconds(200)),
            historySet(fly.id, fly.name, tLast.toString(), 3, "8-12", 12, 100.0, 1, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tLast.plusSeconds(400)),
        )
        val restCreepResult = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                rawFocusKey = FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HIGH_REPS,
                candidates = listOf(fly),
                history = restCreepHistory,
            ),
        ).exercises.single()

        assertTrue(restCreepResult.decisionTrace.contains("rest_creep_guard=true"))
        assertEquals("HOLD_STEADY", restCreepResult.overloadStrategy)

        // Density improved: baseline 120s -> latest 80s at same 100 lb x 10 @ RIR 0 -> density_improved=true -> ADD_REPS
        val densityHistory = listOf(
            historySet(fly.id, fly.name, tPrev.toString(), 1, "8-12", 10, 100.0, 0, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tPrev),
            historySet(fly.id, fly.name, tPrev.toString(), 2, "8-12", 10, 100.0, 0, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tPrev.plusSeconds(120)),
            historySet(fly.id, fly.name, tPrev.toString(), 3, "8-12", 10, 100.0, 0, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tPrev.plusSeconds(240)),
            historySet(fly.id, fly.name, tLast.toString(), 1, "8-12", 10, 100.0, 0, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tLast),
            historySet(fly.id, fly.name, tLast.toString(), 2, "8-12", 10, 100.0, 0, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tLast.plusSeconds(80)),
            historySet(fly.id, fly.name, tLast.toString(), 3, "8-12", 10, 100.0, 0, ExerciseIntensityCategory.HIGH_REPS, setCompletedAt = tLast.plusSeconds(160)),
        )
        val densityResult = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                rawFocusKey = FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HIGH_REPS,
                candidates = listOf(fly),
                history = densityHistory,
            ),
        ).exercises.single()

        assertTrue(densityResult.decisionTrace.contains("density_improved=true"))
        assertEquals("ADD_REPS", densityResult.overloadStrategy)
    }

    @Test
    fun heavyPreFatigueProtectsMissedRepsFromUnnecessaryLoadRegression() {
        val incline = candidate(
            id = 108L,
            name = "Incline Machine Chest Press",
            targetMuscle = "Chest",
            equipment = "Machine",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
        )
        val history = listOf(
            // Earlier session: done 1st (sortOrder=0, 0 prior chest sets) -> hit 150 x 10
            historySet(incline.id, incline.name, "2026-11-28T18:00:00Z", 1, "8-12", 10, 150.0, 2, ExerciseIntensityCategory.HIGH_REPS, workoutId = 1L, sortOrder = 0),
            historySet(incline.id, incline.name, "2026-11-28T18:00:00Z", 2, "8-12", 10, 150.0, 2, ExerciseIntensityCategory.HIGH_REPS, workoutId = 1L, sortOrder = 0),
            // Latest session: 6 prior chest sets (sortOrder=0 and 1), then incline at sortOrder=2 misses floor (7 in 8-12)
            historySet(999L, "Flat Bench", "2026-12-05T18:00:00Z", 1, "6-8", 8, 185.0, 1, ExerciseIntensityCategory.HIGH_REPS, workoutId = 2L, sortOrder = 0),
            historySet(999L, "Flat Bench", "2026-12-05T18:00:00Z", 2, "6-8", 8, 185.0, 1, ExerciseIntensityCategory.HIGH_REPS, workoutId = 2L, sortOrder = 0),
            historySet(999L, "Flat Bench", "2026-12-05T18:00:00Z", 3, "6-8", 8, 185.0, 1, ExerciseIntensityCategory.HIGH_REPS, workoutId = 2L, sortOrder = 0),
            historySet(998L, "Dips", "2026-12-05T18:00:00Z", 1, "8-12", 10, 45.0, 1, ExerciseIntensityCategory.HIGH_REPS, workoutId = 2L, sortOrder = 1),
            historySet(998L, "Dips", "2026-12-05T18:00:00Z", 2, "8-12", 10, 45.0, 1, ExerciseIntensityCategory.HIGH_REPS, workoutId = 2L, sortOrder = 1),
            historySet(998L, "Dips", "2026-12-05T18:00:00Z", 3, "8-12", 10, 45.0, 1, ExerciseIntensityCategory.HIGH_REPS, workoutId = 2L, sortOrder = 1),
            historySet(incline.id, incline.name, "2026-12-05T18:00:00Z", 1, "8-12", 7, 150.0, 0, ExerciseIntensityCategory.HIGH_REPS, workoutId = 2L, sortOrder = 2),
            historySet(incline.id, incline.name, "2026-12-05T18:00:00Z", 2, "8-12", 7, 150.0, 0, ExerciseIntensityCategory.HIGH_REPS, workoutId = 2L, sortOrder = 2),
        )

        val result = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                rawFocusKey = FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HIGH_REPS,
                candidates = listOf(incline),
                history = history,
            ),
        ).exercises.single()

        assertTrue(result.decisionTrace.contains("pre_fatigue_protected=true"))
        assertEquals("HOLD_STEADY", result.overloadStrategy)
        assertEquals(150.0, result.suggestedWeight ?: 0.0, 0.01)
    }

    @Test
    fun rollingTrendWindowDetectsRecentPlateauDespiteOldHistoricalGains() {
        val press = candidate(
            id = 109L,
            name = "Machine Chest Press",
            targetMuscle = "Chest",
            equipment = "Machine",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
        )
        // Old gains 3+ months ago (135 -> 155), then 7 flat sessions at 185 x 6 @ RIR 1 (completely stalled!)
        val dates = listOf(
            "2026-08-01T18:00:00Z" to 135.0,
            "2026-08-15T18:00:00Z" to 155.0,
            "2026-10-10T18:00:00Z" to 185.0,
            "2026-10-20T18:00:00Z" to 185.0,
            "2026-11-01T18:00:00Z" to 185.0,
            "2026-11-10T18:00:00Z" to 185.0,
            "2026-11-20T18:00:00Z" to 185.0,
            "2026-11-28T18:00:00Z" to 185.0,
            "2026-12-03T18:00:00Z" to 185.0,
        )
        val history = dates.map { (ts, w) ->
            historySet(press.id, press.name, ts, 1, "4-8", 6, w, 1, ExerciseIntensityCategory.HEAVY)
        }

        val result = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial"),
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                rawFocusKey = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HEAVY,
                candidates = listOf(press),
                history = history,
            ),
        ).exercises.single()

        assertEquals("ADD_SET", result.overloadStrategy)
        assertNotNull(result.suggestedWeight)
    }

    @Test
    fun sameLaneWeeklyContinuityPreservesAnchorLiftInFormulaASplit() {
        val anchorBench = candidate(
            id = 201L,
            name = "Machine Chest Press",
            targetMuscle = "Chest",
            equipment = "Machine",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
        )
        val peerBench = candidate(
            id = 202L,
            name = "Incline Machine Press",
            targetMuscle = "Chest",
            equipment = "Machine",
            classification = "Compound",
            movementPatterns = listOf("Horizontal Push"),
        )
        // Logged anchorBench 7 days ago in HEAVY lane -> returning to HEAVY Push should keep anchorBench on top
        val history = listOf(
            historySet(anchorBench.id, anchorBench.name, "2026-12-02T18:00:00Z", 1, "4-8", 6, 185.0, 2, ExerciseIntensityCategory.HEAVY),
            historySet(anchorBench.id, anchorBench.name, "2026-11-25T18:00:00Z", 1, "4-8", 6, 180.0, 2, ExerciseIntensityCategory.HEAVY),
        )

        val result = facade.generate(
            request(
                profile = profile(goal = "Hypertrophy", units = "imperial", durationMinutes = 20),
                splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                focus = "push_day",
                rawFocusKey = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
                intensityIntent = IntensityPrescriptionIntent.HEAVY,
                candidates = listOf(peerBench, anchorBench),
                history = history,
            ),
        )

        assertEquals(anchorBench.id, result.exercises.first().exerciseId)
    }

    @Test
    fun stepEconomicsNeverCrashesWhenBaseRepCeilingExceedsCapAcrossAllGoalsAndIntents() {
        val goals = listOf("Strength", "Hypertrophy", "Conditioning", "Fat Loss", "General Fitness")
        val intents = IntensityPrescriptionIntent.values()
        val candidates = listOf(
            candidate(301L, "Barbell Bench Press", "Chest", "Barbell", "Compound", listOf("Horizontal Push")),
            candidate(302L, "Incline Machine Press", "Chest", "Machine", "Compound", listOf("Horizontal Push")),
            candidate(303L, "Dumbbell Lateral Raise", "Shoulders", "Dumbbell", "Isolation", listOf("Shoulder Abduction")),
            candidate(304L, "Cable Tricep Pushdown", "Triceps", "Cable", "Isolation", listOf("Elbow Extension")),
            GeneratorCatalogExercise(
                id = 305L,
                name = "Cable Woodchop",
                difficulty = "Intermediate",
                bodyRegion = "Core",
                targetMuscleGroup = "Abdominals",
                equipment = "Cable",
                secondaryEquipment = null,
                mechanics = "Isolation",
                favorite = false,
                preferenceScoreDelta = 0.0,
                primeMover = "Abdominals",
                secondaryMuscle = null,
                tertiaryMuscle = null,
                posture = "Standing",
                laterality = "Unilateral",
                classification = "Isolation",
                movementPatterns = listOf("Rotational"),
                planesOfMotion = listOf("Transverse Plane"),
            ),
        )
        // Light weights (10-20 lb) trigger relativeStep > 0.08 on every slot including Core (11-15 HEAVY) and Conditioning Accessories (15-23 HIGH_REPS)
        val history = candidates.flatMap { ex ->
            listOf(
                historySet(ex.id, ex.name, "2026-12-03T18:00:00Z", 1, "10-15", 12, 15.0, 2, ExerciseIntensityCategory.HEAVY, targetMuscle = ex.targetMuscleGroup),
                historySet(ex.id, ex.name, "2026-12-06T18:00:00Z", 1, "12-20", 16, 10.0, 1, ExerciseIntensityCategory.HIGH_REPS, targetMuscle = ex.targetMuscleGroup),
                historySet(ex.id, ex.name, "2026-12-05T18:00:00Z", 1, "10-15", 12, 12.5, 2, ExerciseIntensityCategory.STANDARD, targetMuscle = ex.targetMuscleGroup),
            )
        }

        for (goal in goals) {
            for (intent in intents) {
                val result = facade.generate(
                    request(
                        profile = profile(goal = goal, units = "imperial", durationMinutes = 60),
                        splitProgramName = FORMULA_A_SPLIT_PROGRAM_NAME,
                        focus = "push_day",
                        rawFocusKey = when (intent) {
                            IntensityPrescriptionIntent.HEAVY -> FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY
                            IntensityPrescriptionIntent.HIGH_REPS -> FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY
                            IntensityPrescriptionIntent.STANDARD -> "push_day"
                        },
                        intensityIntent = intent,
                        candidates = candidates,
                        history = history,
                    ),
                )
                assertTrue("Expected exercises for $goal/$intent", result.exercises.isNotEmpty())
            }
        }
    }

    @Test
    fun machineAssistanceProgressesDownAndRecoversUp() {
        val machine = candidate(201, "Assisted Pull-Up Machine", "Back", "Machine", "Compound", listOf("Vertical Pull"))
        fun plan(reps: Int, weight: Double) = facade.generate(
            request(profile(), FORMULA_A_SPLIT_PROGRAM_NAME, "pull_day",
                intensityIntent = IntensityPrescriptionIntent.HEAVY, candidates = listOf(machine),
                history = (1..3).map {
                    historySet(machine.id, machine.name, "2026-12-05T18:00:00Z", it, "4-8", reps, weight, 2,
                        ExerciseIntensityCategory.HEAVY, "Back")
                })
        ).exercises.single()
        val win = plan(8, 70.0)
        assertEquals("REDUCE_ASSISTANCE", win.overloadStrategy)
        assertEquals(65.0, win.suggestedWeight!!, 0.001)
        assertEquals(75.0, plan(3, 70.0).suggestedWeight!!, 0.001)
        assertEquals(0.0, plan(8, 0.0).suggestedWeight!!, 0.001)
        assertEquals(5.0, plan(3, 0.0).suggestedWeight!!, 0.001)
        assertTrue(!isCounterweight("Dip Machine", "Machine"))
        assertTrue(!isCounterweight("Assisted Dip", "Bodyweight"))
    }

    @Test
    fun assistedColdStartNeedsOwnHistoryAndNeverBorrowsResistance() {
        val dip = WorkoutExercise(202, "Assisted Dip Machine", "Upper Body", "Chest", "Machine", 3, "8-12", 75, "")
        val history = listOf(historySet(203, "Chest Press", "2026-12-05T18:00:00Z", 1, "8-12", 10, 180.0,
            2, ExerciseIntensityCategory.STANDARD))
        val cold = prescriptionEngine.prescribe(ExercisePrescriptionRequest(dip, null, profile(), history))
        assertEquals(null, cold.recommendedWeight)
        val direct = history.single().copy(exerciseId = dip.exerciseId, exerciseName = dip.name, weight = 65.0)
        val otherLane = prescriptionEngine.prescribe(ExercisePrescriptionRequest(dip.copy(repRange = "4-6"),
            null, profile(), listOf(direct), intensityCategory = ExerciseIntensityCategory.HEAVY))
        assertEquals(65.0, otherLane.recommendedWeight!!, 0.001)
    }

    @Test
    fun lightStepsRespectKnownSettingsAndNeverRoundResetsBackUp() {
        for (load in listOf(5.0, 10.0, 15.0, 20.0, 45.0)) {
            val decision = resolveLoad("INCREASE_LOAD", load, load * 1.025, 5.0, false)
            assertEquals(LoadDecision("HOLD_AT_CEILING", load), decision)
        }
        assertEquals(LoadDecision("INCREASE_LOAD", 27.5),
            resolveLoad("INCREASE_LOAD", 25.0, 25.625, 5.0, false, listOf(27.5, 30.0)))
        assertEquals(LoadDecision("REGRESS_LOAD", 20.0), resolveLoad("REGRESS_LOAD", 25.0, 23.5, 5.0, false))
        assertEquals(LoadDecision("REDUCE_REPS", 5.0), resolveLoad("REGRESS_LOAD", 5.0, 4.7, 5.0, false))
        for (step in listOf(1.0, 2.0, 2.5, 5.0)) {
            for (i in 1..200) {
                val anchor = i * 0.5
                for (action in listOf("INCREASE_LOAD", "HOLD_STEADY", "ADD_REPS", "REGRESS_LOAD")) {
                    val result = resolveLoad(action, anchor, anchor * 1.5, step, false)
                    val weight = requireNotNull(result.weight)
                    assertTrue(weight > 0 && weight <= anchor * 1.1)
                    if (result.strategy == "INCREASE_LOAD") assertTrue(weight > anchor)
                    if (result.strategy == "REGRESS_LOAD") assertTrue(weight < anchor)
                }
            }
        }
    }

    @Test
    fun missedFloorOnLightCableResetsPrefilledReps() {
        val curl = candidate(204, "Cable Curl", "Biceps", "Cable", "Isolation", listOf("Elbow Flexion"))
        val prior = (1..4).map { day ->
            historySet(curl.id, curl.name, "2026-12-0${day}T18:00:00Z", 1, "13-20", 11, 15.0, 1,
                ExerciseIntensityCategory.HIGH_REPS, "Biceps").copy(equipment = "Cable")
        }
        val e = facade.generate(request(profile(), FORMULA_A_SPLIT_PROGRAM_NAME, "pull_day",
            intensityIntent = IntensityPrescriptionIntent.HIGH_REPS, candidates = listOf(curl), history = prior))
            .exercises.single()
        assertEquals("REDUCE_REPS", e.overloadStrategy)
        val exercise = WorkoutExercise(e.exerciseId, e.name, e.bodyRegion, e.targetMuscleGroup, e.equipment,
            e.setCount, e.repRange, e.restSeconds, e.rationale, e.suggestedWeight, e.overloadStrategy)
        val rx = prescriptionEngine.prescribe(ExercisePrescriptionRequest(exercise, null, profile(), prior,
            plannedLoadTarget = e.suggestedWeight, intensityCategory = ExerciseIntensityCategory.HIGH_REPS))
        assertEquals(15.0, rx.recommendedWeight!!, 0.001)
        assertTrue(rx.recommendedRepCount!! <= 11)
        val direct = prescriptionEngine.prescribe(ExercisePrescriptionRequest(
            exercise.copy(repRange = "13-20", overloadStrategy = "REGRESS_LOAD"), null, profile(), prior,
            intensityCategory = ExerciseIntensityCategory.HIGH_REPS))
        assertEquals("11-20", direct.repRange)
        assertEquals(11, direct.recommendedRepCount)
        assertEquals(15.0, direct.recommendedWeight!!, 0.001)
    }

    private fun request(
        profile: UserProfile,
        splitProgramName: String,
        focus: String,
        rawFocusKey: String? = focus,
        intensityIntent: IntensityPrescriptionIntent,
        candidates: List<GeneratorCatalogExercise>,
        history: List<HistoricalExerciseSet>,
    ) = WorkoutGenerationRequest(
        profile = profile,
        splitProgramName = splitProgramName,
        focus = focus,
        rawFocusKey = rawFocusKey,
        intensityIntent = intensityIntent,
        locationName = "Gym",
        availableEquipment = setOf("Barbell", "Dumbbell", "Cable", "Machine", "Bodyweight"),
        candidates = candidates,
        history = history,
        restrictions = emptyList(),
        preferences = emptyMap(),
        previousExerciseIds = emptySet(),
        variationSeed = 42L,
        nowUtc = now,
    )

    private fun profile(
        goal: String = "Hypertrophy",
        units: String = "imperial",
        durationMinutes: Int = 45,
    ) = UserProfile(
        goal = goal,
        experience = "Intermediate",
        durationMinutes = durationMinutes,
        weeklyFrequency = 6,
        splitProgramId = FORMULA_A_SPLIT_PROGRAM_ID,
        units = units,
        activeLocationModeId = GYM_LOCATION_MODE_ID,
        workoutStyle = "balanced",
        themePreference = ThemePreference.Dark,
    )

    private fun candidate(
        id: Long,
        name: String,
        targetMuscle: String,
        equipment: String,
        classification: String,
        movementPatterns: List<String>,
    ) = GeneratorCatalogExercise(
        id = id,
        name = name,
        difficulty = "Intermediate",
        bodyRegion = "Upper Body",
        targetMuscleGroup = targetMuscle,
        equipment = equipment,
        secondaryEquipment = null,
        mechanics = classification,
        favorite = false,
        preferenceScoreDelta = 0.0,
        primeMover = targetMuscle,
        secondaryMuscle = null,
        tertiaryMuscle = null,
        posture = "Seated",
        laterality = "Bilateral",
        classification = classification,
        movementPatterns = movementPatterns,
        planesOfMotion = listOf("Sagittal Plane"),
    )

    private fun detail(
        id: Long,
        name: String,
        targetMuscle: String,
        equipment: String,
        classification: String,
    ) = ExerciseDetail(
        summary = ExerciseSummary(
            id = id,
            name = name,
            difficulty = "Intermediate",
            bodyRegion = "Upper Body",
            targetMuscleGroup = targetMuscle,
            equipment = equipment,
            secondaryEquipment = null,
            mechanics = classification,
            favorite = false,
        ),
        notes = null,
        primeMover = targetMuscle,
        secondaryMuscle = null,
        tertiaryMuscle = null,
        posture = "Seated",
        laterality = "Bilateral",
        classification = classification,
        movementPatterns = listOf("Horizontal Push"),
        planesOfMotion = listOf("Sagittal Plane"),
        demoUrl = null,
        explanationUrl = null,
        synonyms = emptyList(),
    )

    private fun historySet(
        exerciseId: Long,
        exerciseName: String,
        completedAtUtc: String,
        setNumber: Int,
        targetReps: String,
        actualReps: Int,
        weight: Double,
        lastSetRir: Int?,
        intensityCategory: ExerciseIntensityCategory,
        targetMuscle: String = "Chest",
        setCompletedAt: Instant? = null,
        workoutId: Long? = null,
        sortOrder: Int? = null,
    ) = HistoricalExerciseSet(
        completedAtUtc = Instant.parse(completedAtUtc),
        exerciseId = exerciseId,
        exerciseName = exerciseName,
        targetReps = targetReps,
        actualReps = actualReps,
        weight = weight,
        completed = true,
        lastSetRir = lastSetRir,
        lastSetRpe = lastSetRir?.let { 10.0 - it },
        targetMuscleGroup = targetMuscle,
        primeMover = targetMuscle,
        secondaryMuscle = null,
        tertiaryMuscle = null,
        mechanics = "Compound",
        laterality = "Bilateral",
        classification = "Compound",
        movementPatterns = listOf("Horizontal Push"),
        planesOfMotion = listOf("Sagittal Plane"),
        equipment = "Machine",
        setNumber = setNumber,
        effortAppliesToSet = true,
        intensityCategory = intensityCategory,
        setCompletedAtUtc = setCompletedAt,
        performedWorkoutId = workoutId,
        exerciseSortOrder = sortOrder,
    )
}
