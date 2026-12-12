package dev.toastlabs.toastlift.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

class ProgressiveOverloadPresentationTest {

    private val now = Instant.parse("2026-12-09T18:00:00Z")

    @Test
    fun counterweightWinsOnlyForLessAssistanceAndNeverCountsAsLiftedMass() {
        val name = "Assisted Dip Machine"
        val prior = listOf(makeSet(1, 7, exerciseName = name, equipment = "Machine", weight = 75.0))
        fun ledger(weight: String): CompletionReceiptOverloadRowSnapshot {
            val session = ActiveSession(title = "Push", origin = "generated", locationModeId = 2,
                startedAtUtc = now.toString(), exercises = listOf(
                    SessionExercise(exerciseId = 10, name = name, bodyRegion = "Upper Body", targetMuscleGroup = "Chest",
                        equipment = "Machine", restSeconds = 90, intensityCategory = ExerciseIntensityCategory.HEAVY,
                        sets = listOf(SessionSet(id = 1, setNumber = 1, targetReps = "6-8", reps = "8",
                            weight = weight, completed = true)))
                ))
            return buildCompletionReceiptOverloadLedger(session, prior)!!.rows.single()
        }
        assertEquals(OverloadLedgerAxis.LOAD, ledger("70").axis)
        assertEquals(OverloadLedgerAxis.HELD_CONTEXT, ledger("80").axis)
        val trends = buildExerciseTrendPresentation(10, name, prior, ExerciseIntensityFilter.ALL, "Machine")
        assertNull(trends.rungCaliper)
        assertNull(trends.activePoints.single().rawTopE1Rm)
        assertEquals(0.0, trends.activePoints.single().totalVolume, 0.0)
        val history = listOf(75.0, 80.0, 70.0).mapIndexed { i, load ->
            ExerciseHistoryRow(now.plusSeconds(i.toLong()).toString(), "Push", "6-8", 2, 8.0,
                1, 8, load, true, assisted = true)
        }
        val entries = buildExerciseHistoryDetail(10, name, history, false).entries
        assertTrue(entries.first().workingSets.single().isWeightPr)
        assertFalse(entries[1].workingSets.single().isWeightPr)
    }

    private fun makeSet(
        workoutId: Long,
        daysAgo: Long,
        exerciseId: Long = 10L,
        exerciseName: String = "Incline Dumbbell Press",
        setNumber: Int = 1,
        reps: Int = 8,
        weight: Double? = 100.0,
        rir: Int? = 2,
        lane: ExerciseIntensityCategory = ExerciseIntensityCategory.HEAVY,
        targetReps: String = "6-8",
        equipment: String = "Dumbbell",
        targetMuscleGroup: String = "Chest",
        sortOrder: Int = 0,
        setOffsetSeconds: Long = setNumber * 120L,
    ): HistoricalExerciseSet {
        val sessionTime = now.minus(daysAgo, ChronoUnit.DAYS)
        return HistoricalExerciseSet(
            completedAtUtc = sessionTime,
            exerciseId = exerciseId,
            exerciseName = exerciseName,
            targetReps = targetReps,
            actualReps = reps,
            weight = weight,
            completed = true,
            lastSetRir = rir,
            lastSetRpe = rir?.let { 10.0 - it },
            targetMuscleGroup = targetMuscleGroup,
            primeMover = targetMuscleGroup,
            secondaryMuscle = null,
            tertiaryMuscle = null,
            mechanics = "Compound",
            laterality = "Bilateral",
            classification = "Strength",
            movementPatterns = listOf("Push"),
            planesOfMotion = listOf("Sagittal"),
            equipment = equipment,
            setNumber = setNumber,
            intensityCategory = lane,
            setCompletedAtUtc = sessionTime.plusSeconds(setOffsetSeconds),
            performedWorkoutId = workoutId,
            exerciseSortOrder = sortOrder,
        )
    }

    @Test
    fun `horizon verdicts compute rolling deltas and refuse to fake insufficient spans`() {
        val history = buildList {
            // Spans 45 days (enough for 1W and 1M, NOT enough for 3M or 6M)
            val weights = listOf(100.0, 102.5, 105.0, 107.5, 110.0, 112.5, 115.0)
            val days = listOf(45L, 38L, 31L, 24L, 17L, 10L, 2L)
            weights.indices.forEach { i ->
                for (setNum in 1..3) {
                    add(
                        makeSet(
                            workoutId = (i + 1).toLong(),
                            daysAgo = days[i],
                            setNumber = setNum,
                            reps = 8,
                            weight = weights[i],
                            rir = 2,
                        ),
                    )
                }
            }
        }

        val presentation = buildExerciseTrendPresentation(
            exerciseId = 10L,
            exerciseName = "Incline Dumbbell Press",
            historySets = history,
            intensityFilter = ExerciseIntensityFilter.HEAVY,
            equipment = "Dumbbell",
            nowUtc = now,
            zoneId = ZoneOffset.UTC,
        )

        assertFalse(presentation.isSparseLane)
        assertTrue(presentation.verdictsByHorizon.getValue(OverloadHorizon.ONE_WEEK).hasSufficientSpan)
        assertTrue(presentation.verdictsByHorizon.getValue(OverloadHorizon.ONE_MONTH).hasSufficientSpan)
        assertTrue((presentation.verdictsByHorizon.getValue(OverloadHorizon.ONE_MONTH).percentDelta ?: 0.0) > 8.0)
        assertFalse(presentation.verdictsByHorizon.getValue(OverloadHorizon.THREE_MONTHS).hasSufficientSpan)
        assertNull(presentation.verdictsByHorizon.getValue(OverloadHorizon.THREE_MONTHS).percentDelta)
        assertFalse(presentation.verdictsByHorizon.getValue(OverloadHorizon.SIX_MONTHS).hasSufficientSpan)
    }

    @Test
    fun `effort-honest curve reflects hidden RIR reserve gain and catches effort creep`() {
        // Hidden strength reserve: same weight & reps, RIR improves 1 -> 1 -> 3
        val reserveHistory = listOf(
            makeSet(1L, 14L, reps = 8, weight = 185.0, rir = 1),
            makeSet(2L, 7L, reps = 8, weight = 185.0, rir = 1),
            makeSet(3L, 1L, reps = 8, weight = 185.0, rir = 3),
        )
        val reserve = buildExerciseTrendPresentation(
            exerciseId = 10L,
            exerciseName = "Bench Press",
            historySets = reserveHistory,
            intensityFilter = ExerciseIntensityFilter.HEAVY,
            nowUtc = now,
            zoneId = ZoneOffset.UTC,
        )
        assertTrue(reserve.activePoints.last().rirAdjustedTopE1Rm!! > reserve.activePoints.first().rirAdjustedTopE1Rm!!)
        assertTrue(reserve.diagnostics.any { it.title == "Hidden strength reserve" })

        // Effort creep: +1 rep only by dropping RIR 3 -> 0
        val creepHistory = listOf(
            makeSet(1L, 14L, reps = 8, weight = 185.0, rir = 3),
            makeSet(2L, 7L, reps = 8, weight = 185.0, rir = 3),
            makeSet(3L, 1L, reps = 9, weight = 185.0, rir = 0),
        )
        val creep = buildExerciseTrendPresentation(
            exerciseId = 10L,
            exerciseName = "Bench Press",
            historySets = creepHistory,
            intensityFilter = ExerciseIntensityFilter.HEAVY,
            nowUtc = now,
            zoneId = ZoneOffset.UTC,
        )
        assertTrue(creep.activePoints.last().rawTopE1Rm!! > creep.activePoints.first().rawTopE1Rm!!)
        assertTrue(creep.activePoints.last().rirAdjustedTopE1Rm!! < creep.activePoints.first().rirAdjustedTopE1Rm!!)
        assertTrue(creep.diagnostics.any { it.title == "Effort creep watch" })
    }

    @Test
    fun `dual lane harmony separates heavy and high rep tracks without sawtooth`() {
        val history = listOf(
            makeSet(1L, 28L, reps = 6, weight = 100.0, rir = 2, lane = ExerciseIntensityCategory.HEAVY),
            makeSet(2L, 25L, reps = 12, weight = 70.0, rir = 1, lane = ExerciseIntensityCategory.HIGH_REPS),
            makeSet(3L, 14L, reps = 6, weight = 105.0, rir = 2, lane = ExerciseIntensityCategory.HEAVY),
            makeSet(4L, 11L, reps = 12, weight = 75.0, rir = 1, lane = ExerciseIntensityCategory.HIGH_REPS),
            makeSet(5L, 4L, reps = 6, weight = 110.0, rir = 2, lane = ExerciseIntensityCategory.HEAVY),
            makeSet(6L, 1L, reps = 12, weight = 80.0, rir = 1, lane = ExerciseIntensityCategory.HIGH_REPS),
        )
        val presentation = buildExerciseTrendPresentation(
            exerciseId = 10L,
            exerciseName = "Incline Press",
            historySets = history,
            intensityFilter = ExerciseIntensityFilter.ALL,
            nowUtc = now,
            zoneId = ZoneOffset.UTC,
        )
        val harmony = presentation.dualLaneHarmony
        assertNotNull(harmony)
        assertEquals(3, harmony!!.heavyPoints.size)
        assertEquals(3, harmony.highRepsPoints.size)
        assertTrue((harmony.heavyDeltaPercent ?: 0.0) > 5.0)
        assertTrue((harmony.highRepsDeltaPercent ?: 0.0) > 8.0)
        assertEquals(80.0 / 110.0, harmony.empiricalHighToHeavyRatio!!, 0.01)
        assertNotNull(harmony.ratioInterpretation)
    }

    @Test
    fun `rung caliper activates for light dumbbell rep climb and dynamic set migration`() {
        // State A: uniform 20 lb lateral raise (25% step to 25 lb)
        val repClimbHistory = listOf(
            makeSet(1L, 7L, setNumber = 1, reps = 14, weight = 20.0, lane = ExerciseIntensityCategory.HIGH_REPS, targetReps = "10-12"),
            makeSet(1L, 7L, setNumber = 2, reps = 13, weight = 20.0, lane = ExerciseIntensityCategory.HIGH_REPS, targetReps = "10-12"),
            makeSet(1L, 7L, setNumber = 3, reps = 12, weight = 20.0, lane = ExerciseIntensityCategory.HIGH_REPS, targetReps = "10-12"),
        )
        val climbPres = buildExerciseTrendPresentation(
            exerciseId = 10L,
            exerciseName = "Lateral Raise",
            historySets = repClimbHistory,
            intensityFilter = ExerciseIntensityFilter.HIGH_REPS,
            equipment = "Dumbbell",
            nowUtc = now,
            zoneId = ZoneOffset.UTC,
        )
        val climbCaliper = climbPres.rungCaliper
        assertNotNull(climbCaliper)
        assertEquals(RungCaliperMode.REP_CLIMB, climbCaliper!!.mode)
        assertEquals(20.0, climbCaliper.currentWeight, 0.01)
        assertEquals(25.0, climbCaliper.nextWeight, 0.01)
        assertTrue(climbCaliper.unlockReps > 12)

        // State B: Set-1-first migration [25, 20, 20]
        val migrationHistory = listOf(
            makeSet(2L, 1L, setNumber = 1, reps = 10, weight = 25.0, lane = ExerciseIntensityCategory.HIGH_REPS, targetReps = "10-12"),
            makeSet(2L, 1L, setNumber = 2, reps = 15, weight = 20.0, lane = ExerciseIntensityCategory.HIGH_REPS, targetReps = "10-12"),
            makeSet(2L, 1L, setNumber = 3, reps = 14, weight = 20.0, lane = ExerciseIntensityCategory.HIGH_REPS, targetReps = "10-12"),
        )
        val migrationPres = buildExerciseTrendPresentation(
            exerciseId = 10L,
            exerciseName = "Lateral Raise",
            historySets = migrationHistory,
            intensityFilter = ExerciseIntensityFilter.HIGH_REPS,
            equipment = "Dumbbell",
            nowUtc = now,
            zoneId = ZoneOffset.UTC,
        )
        val migrationCaliper = migrationPres.rungCaliper
        assertNotNull(migrationCaliper)
        assertEquals(RungCaliperMode.SET_MIGRATION, migrationCaliper!!.mode)
        assertEquals(1, migrationCaliper.graduatedSetCount)
        assertEquals(3, migrationCaliper.totalSetCount)

        // Heavy barbell (200 lb, 2.5% step) should not show rung caliper
        val heavyBarbell = buildExerciseTrendPresentation(
            exerciseId = 10L,
            exerciseName = "Squat",
            historySets = listOf(makeSet(3L, 1L, reps = 5, weight = 200.0, equipment = "Barbell")),
            intensityFilter = ExerciseIntensityFilter.HEAVY,
            equipment = "Barbell",
            nowUtc = now,
            zoneId = ZoneOffset.UTC,
        )
        assertNull(heavyBarbell.rungCaliper)
    }

    @Test
    fun `sparse data grace triggers below three sessions in active lane`() {
        val twoSessions = listOf(
            makeSet(1L, 10L, reps = 6, weight = 135.0),
            makeSet(2L, 3L, reps = 6, weight = 140.0),
        )
        val pres = buildExerciseTrendPresentation(
            exerciseId = 10L,
            exerciseName = "Bench Press",
            historySets = twoSessions,
            intensityFilter = ExerciseIntensityFilter.HEAVY,
            nowUtc = now,
            zoneId = ZoneOffset.UTC,
        )
        assertTrue(pres.isSparseLane)
        assertEquals(2, pres.loggedLaneSessions)
        assertEquals(3, pres.requiredLaneSessions)
    }

    @Test
    fun `diagnostics stay silent when clean and trigger on rest creep`() {
        val cleanHistory = listOf(
            makeSet(1L, 21L, setNumber = 1, reps = 10, weight = 100.0, setOffsetSeconds = 0),
            makeSet(1L, 21L, setNumber = 2, reps = 10, weight = 100.0, setOffsetSeconds = 90),
            makeSet(2L, 14L, setNumber = 1, reps = 10, weight = 105.0, setOffsetSeconds = 0),
            makeSet(2L, 14L, setNumber = 2, reps = 10, weight = 105.0, setOffsetSeconds = 95),
            makeSet(3L, 7L, setNumber = 1, reps = 10, weight = 110.0, setOffsetSeconds = 0),
            makeSet(3L, 7L, setNumber = 2, reps = 10, weight = 110.0, setOffsetSeconds = 90),
            makeSet(4L, 1L, setNumber = 1, reps = 10, weight = 115.0, setOffsetSeconds = 0),
            makeSet(4L, 1L, setNumber = 2, reps = 10, weight = 115.0, setOffsetSeconds = 92),
        )
        val clean = buildExerciseTrendPresentation(
            exerciseId = 10L,
            exerciseName = "Row",
            historySets = cleanHistory,
            intensityFilter = ExerciseIntensityFilter.HEAVY,
            nowUtc = now,
            zoneId = ZoneOffset.UTC,
        )
        assertTrue(clean.diagnostics.isEmpty())

        val restCreepHistory = listOf(
            makeSet(1L, 21L, setNumber = 1, reps = 10, weight = 100.0, setOffsetSeconds = 0),
            makeSet(1L, 21L, setNumber = 2, reps = 10, weight = 100.0, setOffsetSeconds = 90),
            makeSet(2L, 14L, setNumber = 1, reps = 10, weight = 100.0, setOffsetSeconds = 0),
            makeSet(2L, 14L, setNumber = 2, reps = 10, weight = 100.0, setOffsetSeconds = 95),
            makeSet(3L, 7L, setNumber = 1, reps = 11, weight = 100.0, setOffsetSeconds = 0),
            makeSet(3L, 7L, setNumber = 2, reps = 11, weight = 100.0, setOffsetSeconds = 160),
            makeSet(4L, 1L, setNumber = 1, reps = 11, weight = 100.0, setOffsetSeconds = 0),
            makeSet(4L, 1L, setNumber = 2, reps = 11, weight = 100.0, setOffsetSeconds = 165),
        )
        val creep = buildExerciseTrendPresentation(
            exerciseId = 10L,
            exerciseName = "Row",
            historySets = restCreepHistory,
            intensityFilter = ExerciseIntensityFilter.HEAVY,
            nowUtc = now,
            zoneId = ZoneOffset.UTC,
        )
        assertTrue(creep.diagnostics.any { it.title == "Rest creep detected" })
    }

    @Test
    fun `strength horizon builds base-100 index and diverging clusters with stall tags`() {
        val history = listOf(
            // Chest climbs +10%
            makeSet(1L, 40L, exerciseId = 1L, exerciseName = "Incline Press", weight = 100.0, reps = 8, targetMuscleGroup = "Chest"),
            makeSet(2L, 20L, exerciseId = 1L, exerciseName = "Incline Press", weight = 105.0, reps = 8, targetMuscleGroup = "Chest"),
            makeSet(3L, 2L, exerciseId = 1L, exerciseName = "Incline Press", weight = 110.0, reps = 8, targetMuscleGroup = "Chest"),
            // Back stays flat for 5+ weeks -> stall tag
            makeSet(1L, 40L, exerciseId = 2L, exerciseName = "Chest Supported Row", weight = 120.0, reps = 8, targetMuscleGroup = "Back"),
            makeSet(2L, 20L, exerciseId = 2L, exerciseName = "Chest Supported Row", weight = 120.0, reps = 8, targetMuscleGroup = "Back"),
            makeSet(3L, 2L, exerciseId = 2L, exerciseName = "Chest Supported Row", weight = 120.0, reps = 8, targetMuscleGroup = "Back"),
        )

        val summary = buildStrengthHorizonSummary(historySets = history, nowUtc = now, zoneId = ZoneOffset.UTC)
        assertNotNull(summary)
        val monthWindow = summary!!.windows[OverloadHorizon.ONE_MONTH]
        assertNotNull(monthWindow)
        assertEquals(100.0, monthWindow!!.timeline.first().indexValue, 0.01)
        assertTrue(monthWindow.currentIndex > 100.0)

        val chest = monthWindow.clusterRows.first { it.clusterKey == "chest" }
        val back = monthWindow.clusterRows.first { it.clusterKey == "back" }
        assertTrue(chest.medianPercentDelta > 5.0)
        assertNull(chest.stallWeeks)
        assertNotNull(back.stallWeeks)
        assertTrue(back.stallWeeks!! >= 4)
    }

    @Test
    fun `micro sparklines emit direction for lifts with three or more sessions`() {
        val history = listOf(
            makeSet(1L, 21L, exerciseId = 1L, weight = 100.0, reps = 8),
            makeSet(2L, 14L, exerciseId = 1L, weight = 105.0, reps = 8),
            makeSet(3L, 7L, exerciseId = 1L, weight = 110.0, reps = 8),
            // Only 2 sessions -> omitted
            makeSet(1L, 14L, exerciseId = 2L, weight = 50.0, reps = 10),
            makeSet(2L, 7L, exerciseId = 2L, weight = 55.0, reps = 10),
        )
        val sparklines = buildExerciseMicroSparklines(history, zoneId = ZoneOffset.UTC)
        assertEquals(OverloadTrendDirection.UP, sparklines[1L]?.direction)
        assertNull(sparklines[2L])
    }

    @Test
    fun `active target rationale explains load jump and light dumbbell runway`() {
        val prior = listOf(
            makeSet(1L, 7L, exerciseId = 10L, weight = 135.0, reps = 8, rir = 2, lane = ExerciseIntensityCategory.HEAVY, targetReps = "6-8"),
        )
        val activeExercise = SessionExercise(
            exerciseId = 10L,
            name = "Bench Press",
            bodyRegion = "Upper Body",
            targetMuscleGroup = "Chest",
            equipment = "Barbell",
            restSeconds = 150,
            sets = listOf(
                SessionSet(id = 1, setNumber = 1, targetReps = "6-8", reps = "6", weight = "140", completed = false, recommendedReps = 6, recommendedWeight = "140"),
            ),
            intensityCategory = ExerciseIntensityCategory.HEAVY,
        )
        val rationale = buildActiveExerciseTargetRationale(
            exercise = activeExercise,
            exerciseIndex = 0,
            allSessionExercises = listOf(activeExercise),
            historySets = prior,
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(TargetRationaleTone.PROGRESS, rationale.tone)
        assertTrue(rationale.collapsedHeadline.contains("+5 lb earned"))
        assertTrue(rationale.overloadMarkLine.contains("140"))

        val lightPrior = listOf(
            makeSet(2L, 5L, exerciseId = 20L, exerciseName = "Lateral Raise", weight = 20.0, reps = 13, rir = 1, lane = ExerciseIntensityCategory.HIGH_REPS, targetReps = "10-12", equipment = "Dumbbell"),
        )
        val lightExercise = SessionExercise(
            exerciseId = 20L,
            name = "Lateral Raise",
            bodyRegion = "Upper Body",
            targetMuscleGroup = "Shoulders",
            equipment = "Dumbbell",
            restSeconds = 75,
            sets = listOf(
                SessionSet(id = 2, setNumber = 1, targetReps = "10-12", reps = "14", weight = "20", completed = false, recommendedReps = 14, recommendedWeight = "20"),
            ),
            intensityCategory = ExerciseIntensityCategory.HIGH_REPS,
        )
        val lightRationale = buildActiveExerciseTargetRationale(
            exercise = lightExercise,
            exerciseIndex = 0,
            allSessionExercises = listOf(lightExercise),
            historySets = lightPrior,
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(TargetRationaleTone.RUNWAY, lightRationale.tone)
        assertTrue(lightRationale.collapsedHeadline.contains("climb to"))
    }

    @Test
    fun `completion receipt overload ledger classifies load reps control density and held`() {
        val priorHistory = listOf(
            // Exercise 1: will win on LOAD
            makeSet(1L, 7L, exerciseId = 1L, exerciseName = "Bench", setNumber = 1, reps = 6, weight = 135.0, rir = 2),
            // Exercise 2: will win on REPS
            makeSet(1L, 7L, exerciseId = 2L, exerciseName = "Lateral Raise", setNumber = 1, reps = 12, weight = 20.0, rir = 1, lane = ExerciseIntensityCategory.HIGH_REPS),
            // Exercise 3: will win on CONTROL (+1 RIR easier at same work)
            makeSet(1L, 7L, exerciseId = 3L, exerciseName = "RDL", setNumber = 1, reps = 8, weight = 185.0, rir = 1),
            // Exercise 4: will win on DENSITY (-30s median rest at same work)
            makeSet(1L, 7L, exerciseId = 4L, exerciseName = "Leg Curl", setNumber = 1, reps = 12, weight = 90.0, rir = 1, lane = ExerciseIntensityCategory.HIGH_REPS, setOffsetSeconds = 0),
            makeSet(1L, 7L, exerciseId = 4L, exerciseName = "Leg Curl", setNumber = 2, reps = 12, weight = 90.0, rir = 1, lane = ExerciseIntensityCategory.HIGH_REPS, setOffsetSeconds = 120),
        )

        val session = ActiveSession(
            title = "Upper/Lower Mix",
            origin = "generated",
            locationModeId = 1L,
            startedAtUtc = now.minus(45, ChronoUnit.MINUTES).toString(),
            exercises = listOf(
                SessionExercise(
                    exerciseId = 1L, name = "Bench", bodyRegion = "Upper Body", targetMuscleGroup = "Chest", equipment = "Barbell", restSeconds = 150,
                    sets = listOf(SessionSet(id = 1, setNumber = 1, targetReps = "6-8", reps = "6", weight = "140", completed = true)), lastSetRepsInReserve = 2, intensityCategory = ExerciseIntensityCategory.HEAVY,
                ),
                SessionExercise(
                    exerciseId = 2L, name = "Lateral Raise", bodyRegion = "Upper Body", targetMuscleGroup = "Shoulders", equipment = "Dumbbell", restSeconds = 75,
                    sets = listOf(SessionSet(id = 2, setNumber = 1, targetReps = "10-12", reps = "15", weight = "20", completed = true)), lastSetRepsInReserve = 1, intensityCategory = ExerciseIntensityCategory.HIGH_REPS,
                ),
                SessionExercise(
                    exerciseId = 3L, name = "RDL", bodyRegion = "Lower Body", targetMuscleGroup = "Hamstrings", equipment = "Barbell", restSeconds = 150,
                    sets = listOf(SessionSet(id = 3, setNumber = 1, targetReps = "6-8", reps = "8", weight = "185", completed = true)), lastSetRepsInReserve = 2, intensityCategory = ExerciseIntensityCategory.HEAVY,
                ),
                SessionExercise(
                    exerciseId = 4L, name = "Leg Curl", bodyRegion = "Lower Body", targetMuscleGroup = "Hamstrings", equipment = "Machine", restSeconds = 75,
                    sets = listOf(
                        SessionSet(id = 4, setNumber = 1, targetReps = "10-12", reps = "12", weight = "90", completed = true, completedAtUtc = now.minusSeconds(180).toString()),
                        SessionSet(id = 5, setNumber = 2, targetReps = "10-12", reps = "12", weight = "90", completed = true, completedAtUtc = now.minusSeconds(95).toString()),
                    ),
                    lastSetRepsInReserve = 1, intensityCategory = ExerciseIntensityCategory.HIGH_REPS,
                ),
            ),
        )

        val ledger = buildCompletionReceiptOverloadLedger(
            session = session,
            priorHistorySets = priorHistory,
            zoneId = ZoneOffset.UTC,
        )
        assertNotNull(ledger)
        assertEquals(4, ledger!!.rows.size)
        assertEquals(OverloadLedgerAxis.LOAD, ledger.rows[0].axis)
        assertEquals(OverloadLedgerAxis.REPS, ledger.rows[1].axis)
        assertEquals(OverloadLedgerAxis.CONTROL, ledger.rows[2].axis)
        assertEquals(OverloadLedgerAxis.DENSITY, ledger.rows[3].axis)
    }
}
