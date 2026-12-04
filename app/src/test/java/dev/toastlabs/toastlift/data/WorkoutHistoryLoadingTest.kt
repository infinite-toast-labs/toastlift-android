package dev.toastlabs.toastlift.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.temporal.ChronoUnit

class WorkoutHistoryLoadingTest {

    @Test
    fun assembleHistorySummaries_returnsAllWorkoutsBeyondTwentyInNewestFirstOrder() {
        val base = Instant.parse("2026-08-01T12:00:00Z")
        val rawSummaries = (1L..35L).map { id ->
            val started = base.plus(id, ChronoUnit.DAYS)
            val completed = started.plus(45, ChronoUnit.MINUTES)
            HistorySummary(
                id = id,
                title = "Workout $id",
                completedAtUtc = completed.toString(),
                startedAtUtc = started.toString(),
                durationSeconds = 2700,
                totalVolume = id * 1000.0,
                exerciseCount = 2,
                setCount = 6,
                exerciseNames = emptyList(),
            )
        }
        val exerciseNamesByWorkout = rawSummaries.associate { summary ->
            summary.id to listOf("Squat ${summary.id}", "Press ${summary.id}")
        }
        val averageIntervalsByWorkout = rawSummaries.associate { summary ->
            summary.id to (60 + summary.id.toInt())
        }
        val strengthScoreSummary = StrengthScoreSummary(
            currentScore = 335,
            previousScore = 334,
            bestScore = 335,
            totalTrackedWorkouts = 35,
            deltaFromPrevious = 1,
            timeline = rawSummaries.map { summary ->
                StrengthScorePoint(
                    workoutId = summary.id,
                    workoutTitle = summary.title,
                    workoutOccurredAtUtc = summary.startedAtUtc,
                    sessionScore = 300 + summary.id.toInt(),
                    runningScore = 300 + summary.id.toInt(),
                )
            },
        )

        val history = assembleHistorySummaries(
            rawSummaries = rawSummaries,
            exerciseNamesByWorkoutId = exerciseNamesByWorkout,
            averageSetCompletionIntervalsByWorkoutId = averageIntervalsByWorkout,
            strengthScoreSummary = strengthScoreSummary,
        )

        assertEquals(35, history.size)
        assertEquals((35L downTo 1L).toList(), history.map { it.id })
        assertEquals(listOf("Squat 35", "Press 35"), history.first().exerciseNames)
        assertEquals(95, history.first().averageTimeBetweenSetCompletionsSeconds)
        assertEquals(335, history.first().strengthScore)
        assertEquals(listOf("Squat 1", "Press 1"), history.last().exerciseNames)
        assertEquals(61, history.last().averageTimeBetweenSetCompletionsSeconds)
        assertEquals(301, history.last().strengthScore)
    }

    @Test
    fun assembleHistorySummaries_skipsUnparseableTimestampsAndSupportsOptionalLimit() {
        val rawSummaries = listOf(
            HistorySummary(
                id = 1L,
                title = "Oldest",
                startedAtUtc = "2026-08-01T10:00:00Z",
                completedAtUtc = "2026-08-01T10:30:00Z",
                durationSeconds = 1800,
                totalVolume = 1000.0,
                exerciseCount = 1,
                exerciseNames = emptyList(),
            ),
            HistorySummary(
                id = 2L,
                title = "Broken Timestamp",
                startedAtUtc = "not-a-timestamp",
                completedAtUtc = "also-not-a-timestamp",
                durationSeconds = 1800,
                totalVolume = 1000.0,
                exerciseCount = 1,
                exerciseNames = emptyList(),
            ),
            HistorySummary(
                id = 3L,
                title = "Newest",
                startedAtUtc = "2026-08-03T10:00:00Z",
                completedAtUtc = "2026-08-03T10:40:00Z",
                durationSeconds = 2400,
                totalVolume = 2000.0,
                exerciseCount = 2,
                exerciseNames = emptyList(),
            ),
        )

        val uncapped = assembleHistorySummaries(
            rawSummaries = rawSummaries,
            exerciseNamesByWorkoutId = mapOf(3L to listOf("Deadlift")),
            averageSetCompletionIntervalsByWorkoutId = emptyMap(),
        )
        assertEquals(listOf(3L, 1L), uncapped.map { it.id })
        assertEquals(listOf("Deadlift"), uncapped[0].exerciseNames)
        assertEquals(emptyList<String>(), uncapped[1].exerciseNames)
        assertNull(uncapped[0].averageTimeBetweenSetCompletionsSeconds)

        val capped = assembleHistorySummaries(
            rawSummaries = rawSummaries,
            exerciseNamesByWorkoutId = emptyMap(),
            averageSetCompletionIntervalsByWorkoutId = emptyMap(),
            limit = 1,
        )
        assertEquals(listOf(3L), capped.map { it.id })
    }

    @Test
    fun computeAverageSetCompletionIntervalsByWorkout_isolatesExercisesAndWorkouts() {
        val rows = listOf(
            // Workout 10, Exercise 100: 60s and 120s gaps -> avg 90s
            WorkoutSetCompletionTimestampRow(10L, 100L, "2026-08-01T10:00:00Z"),
            WorkoutSetCompletionTimestampRow(10L, 100L, "2026-08-01T10:01:00Z"),
            WorkoutSetCompletionTimestampRow(10L, 100L, "2026-08-01T10:03:00Z"),
            // Workout 10, Exercise 101 (starts 10 min later; should NOT create a cross-exercise gap): 90s gap
            WorkoutSetCompletionTimestampRow(10L, 101L, "2026-08-01T10:13:00Z"),
            WorkoutSetCompletionTimestampRow(10L, 101L, "2026-08-01T10:14:30Z"),
            // Workout 20, Exercise 200: single set -> null average
            WorkoutSetCompletionTimestampRow(20L, 200L, "2026-08-02T10:00:00Z"),
            // Workout 30, Exercise 300: 45s gap -> 45s
            WorkoutSetCompletionTimestampRow(30L, 300L, "2026-08-03T10:00:00Z"),
            WorkoutSetCompletionTimestampRow(30L, 300L, "2026-08-03T10:00:45Z"),
        )

        val intervals = computeAverageSetCompletionIntervalsByWorkout(rows)

        assertEquals(90, intervals[10L])
        assertNull(intervals[20L])
        assertEquals(45, intervals[30L])
        assertNull(intervals[999L])
    }
}
