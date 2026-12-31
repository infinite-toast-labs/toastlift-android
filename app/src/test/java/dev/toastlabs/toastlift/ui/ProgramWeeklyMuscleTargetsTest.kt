package dev.toastlabs.toastlift.ui

import dev.toastlabs.toastlift.data.ExerciseDetail
import dev.toastlabs.toastlift.data.ExerciseSummary
import dev.toastlabs.toastlift.data.ThemePreference
import dev.toastlabs.toastlift.data.UserProfile
import dev.toastlabs.toastlift.data.WeeklyMuscleTargetWorkoutRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ProgramWeeklyMuscleTargetsTest {

    @Test
    fun buildWeeklyMuscleTargetSummary_aggregatesAllCompletedWorkoutsIntoWeeklyProgress() {
        val summary = buildWeeklyMuscleTargetSummary(
            profile = profile(),
            rows = listOf(
                row("2026-03-16T10:00:00Z", 101L, 4),
                row("2026-03-17T10:00:00Z", 102L, 3),
                row("2026-03-18T10:00:00Z", 201L, 5),
                row("2026-03-19T10:00:00Z", 301L, 4),
                row("2026-03-20T10:00:00Z", 302L, 3),
                row("2026-03-10T10:00:00Z", 202L, 3),
                row("2026-03-12T10:00:00Z", 303L, 2),
            ),
            exerciseDetailsById = mapOf(
                101L to detail(exerciseId = 101L, target = "Chest", prime = "Chest", secondary = "Triceps"),
                102L to detail(exerciseId = 102L, target = "Shoulders", prime = "Shoulders", secondary = "Triceps"),
                201L to detail(exerciseId = 201L, target = "Back", prime = "Lats", secondary = "Biceps"),
                202L to detail(exerciseId = 202L, target = "Biceps", prime = "Biceps"),
                301L to detail(exerciseId = 301L, target = "Quadriceps", prime = "Quadriceps", secondary = "Glutes"),
                302L to detail(exerciseId = 302L, target = "Glutes", prime = "Glutes", secondary = "Hamstrings"),
                303L to detail(exerciseId = 303L, target = "Hamstrings", prime = "Hamstrings"),
            ),
            now = LocalDate.of(2026, 3, 20),
            zoneId = ZoneOffset.UTC,
            historyLimit = 2,
        )

        assertEquals("15 Mar - 21 Mar", weeklyMuscleTargetRangeLabel(summary.range))
        assertEquals(33.5, summary.completedSets, 0.001)
        assertEquals(117.0, summary.targetSets, 0.001)
        assertEquals(2, summary.history.size)
        assertEquals(summary.overallCompletionRatio, summary.history.last().completionRatio, 0.001)
        assertEquals(5.0 / 117.0, summary.history.first().completionRatio, 0.001)

        val push = summary.groupSummaries.first { it.key == "push" }
        assertEquals(10.5, push.completedSets, 0.001)
        assertEquals(35.4, push.targetSets, 0.001)

        val pull = summary.groupSummaries.first { it.key == "pull" }
        assertEquals(12.5, pull.completedSets, 0.001)
        assertEquals(33.6, pull.targetSets, 0.001)

        val legs = summary.groupSummaries.first { it.key == "legs" }
        assertEquals(10.5, legs.completedSets, 0.001)
        assertEquals(48.0, legs.targetSets, 0.001)
    }

    @Test
    fun buildWeeklyMuscleTargetSummary_keepsTargetsEvenWithoutWorkoutRows() {
        val summary = buildWeeklyMuscleTargetSummary(
            profile = profile(),
            rows = emptyList(),
            exerciseDetailsById = emptyMap(),
            now = LocalDate.of(2026, 3, 20),
            zoneId = ZoneOffset.UTC,
            historyLimit = 1,
        )

        assertEquals(0.0, summary.completedSets, 0.001)
        assertTrue(summary.targetSets > 0.0)
        assertEquals(1, summary.history.size)
        assertEquals(0.0, summary.overallCompletionRatio, 0.001)
    }

    @Test
    fun buildWeeklyMuscleTargetSummary_attributesStaleFinishToStartWeek() {
        val summary = buildWeeklyMuscleTargetSummary(
            profile = profile(),
            rows = listOf(
                row(
                    startedAtUtc = "2026-03-14T10:00:00Z",
                    completedAtUtc = "2026-03-20T10:00:00Z",
                    exerciseId = 101L,
                    completedSetCount = 4,
                ),
            ),
            exerciseDetailsById = mapOf(
                101L to detail(exerciseId = 101L, target = "Chest", prime = "Chest"),
            ),
            now = LocalDate.of(2026, 3, 20),
            zoneId = ZoneOffset.UTC,
            historyLimit = 2,
        )

        assertEquals(0.0, summary.completedSets, 0.001)
        assertTrue(summary.history.first().completionRatio > 0.0)
        assertEquals(0.0, summary.history.last().completionRatio, 0.001)
    }

    @Test
    fun buildWeeklyMuscleTargetSummary_populatesCollectiveHypertrophyZonesAndOrder() {
        val summary = buildWeeklyMuscleTargetSummary(
            profile = profile(),
            rows = listOf(
                // 10 sets Bench Press -> Chest 10 direct, Shoulders 5 synergist, Triceps 5 synergist
                row("2026-03-16T10:00:00Z", 101L, 10),
                // 6 sets Rear Delt Fly -> Shoulders +6 direct (total 11 -> HypertrophyZone), Back 0
                row("2026-03-17T10:00:00Z", 102L, 6),
                // 22 sets Lat Pulldown -> Back 22 direct (DiminishingReturns), Biceps 11 synergist (HypertrophyZone)
                row("2026-03-18T10:00:00Z", 201L, 22),
                // 8 sets Squat -> Quads 8 direct (BelowBaseline), Glutes 4 synergist
                row("2026-03-19T10:00:00Z", 301L, 8),
            ),
            exerciseDetailsById = mapOf(
                101L to detail(exerciseId = 101L, target = "Chest", prime = "Pectoralis Major", secondary = "Anterior Deltoids", tertiary = "Triceps Brachii"),
                102L to detail(exerciseId = 102L, target = "Shoulders", prime = "Posterior Deltoids"),
                201L to detail(exerciseId = 201L, target = "Back", prime = "Latissimus Dorsi", secondary = "Rhomboids", tertiary = "Biceps Brachii"),
                301L to detail(exerciseId = 301L, target = "Quadriceps", prime = "Quadriceps Femoris", secondary = "Gluteus Maximus"),
            ),
            now = LocalDate.of(2026, 3, 20),
            zoneId = ZoneOffset.UTC,
            historyLimit = 1,
        )

        assertEquals(
            listOf(
                "back", "shoulders", "triceps", "chest", "biceps", "forearms",
                "quadriceps", "glutes", "adductors", "hamstrings", "calves", "abductors",
            ),
            summary.collectiveMuscleSummaries.map { it.key },
        )

        val byKey = summary.collectiveMuscleSummaries.associateBy { it.key }

        val back = byKey.getValue("back")
        assertEquals(22.0, back.completedSets, 0.001)
        assertEquals(22.0, back.directSets, 0.001)
        assertEquals(0.0, back.indirectWeightedSets, 0.001)
        assertEquals(WeeklyMuscleHypertrophyZone.DiminishingReturns, back.zone)

        val shoulders = byKey.getValue("shoulders")
        assertEquals(11.0, shoulders.completedSets, 0.001)
        assertEquals(6.0, shoulders.directSets, 0.001)
        assertEquals(5.0, shoulders.indirectWeightedSets, 0.001)
        assertEquals(WeeklyMuscleHypertrophyZone.HypertrophyZone, shoulders.zone)

        val chest = byKey.getValue("chest")
        assertEquals(10.0, chest.completedSets, 0.001)
        assertEquals(WeeklyMuscleHypertrophyZone.HypertrophyZone, chest.zone)

        val biceps = byKey.getValue("biceps")
        assertEquals(11.0, biceps.completedSets, 0.001)
        assertEquals(0.0, biceps.directSets, 0.001)
        assertEquals(11.0, biceps.indirectWeightedSets, 0.001)
        assertEquals(WeeklyMuscleHypertrophyZone.HypertrophyZone, biceps.zone)

        val quads = byKey.getValue("quadriceps")
        assertEquals(8.0, quads.completedSets, 0.001)
        assertEquals(WeeklyMuscleHypertrophyZone.BelowBaseline, quads.zone)

        val latestHistory = summary.history.last()
        assertEquals(4, latestHistory.collectiveBaselineHitCount)
        assertEquals(12, latestHistory.collectiveMuscleCount)
        assertEquals(4, latestHistory.collectiveRegionBaselineHitCounts["upper"])
        assertEquals(0, latestHistory.collectiveRegionBaselineHitCounts["lower"])
    }

    private fun row(
        startedAtUtc: String,
        exerciseId: Long,
        completedSetCount: Int,
        completedAtUtc: String = startedAtUtc,
    ): WeeklyMuscleTargetWorkoutRow {
        return WeeklyMuscleTargetWorkoutRow(
            startedAtUtc = startedAtUtc,
            completedAtUtc = completedAtUtc,
            exerciseId = exerciseId,
            completedSetCount = completedSetCount,
        )
    }

    private fun profile(): UserProfile {
        return UserProfile(
            goal = "Hypertrophy",
            experience = "Intermediate",
            durationMinutes = 60,
            weeklyFrequency = 4,
            splitProgramId = 3L,
            units = "imperial",
            activeLocationModeId = 1L,
            workoutStyle = "balanced",
            themePreference = ThemePreference.Dark,
        )
    }

    private fun detail(
        exerciseId: Long,
        target: String,
        prime: String? = null,
        secondary: String? = null,
        tertiary: String? = null,
    ): ExerciseDetail {
        return ExerciseDetail(
            summary = ExerciseSummary(
                id = exerciseId,
                name = "Exercise $exerciseId",
                difficulty = "Intermediate",
                bodyRegion = "Upper Body",
                targetMuscleGroup = target,
                equipment = "Barbell",
                secondaryEquipment = null,
                mechanics = "Compound",
                favorite = false,
            ),
            notes = null,
            primeMover = prime,
            secondaryMuscle = secondary,
            tertiaryMuscle = tertiary,
            posture = "Standing",
            laterality = "Bilateral",
            classification = "Compound",
            movementPatterns = emptyList(),
            planesOfMotion = emptyList(),
            demoUrl = null,
            explanationUrl = null,
            synonyms = emptyList(),
        )
    }
}
