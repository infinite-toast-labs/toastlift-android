package dev.toastlabs.toastlift.ui

import dev.toastlabs.toastlift.data.ActiveSession
import dev.toastlabs.toastlift.data.ExerciseHistoryDetail
import dev.toastlabs.toastlift.data.ExerciseHistoryEntry
import dev.toastlabs.toastlift.data.ExerciseHistorySet
import dev.toastlabs.toastlift.data.ExerciseIntensityCategory
import dev.toastlabs.toastlift.data.ExerciseIntensityFilter
import dev.toastlabs.toastlift.data.SessionExercise
import dev.toastlabs.toastlift.data.SessionSet
import org.junit.Assert.assertEquals
import org.junit.Test

class ExerciseHistoryPresentationTest {
    @Test
    fun exerciseHistorySummary_describesPrOnlyMode() {
        val detail = historyDetail(
            entries = listOf(historyEntry(hasPersonalRecord = true)),
            isPrOnlyFilterEnabled = true,
            totalEntries = 4,
            prEntryCount = 1,
        )

        assertEquals("Showing 1 PR session", exerciseHistorySummary(detail))
    }

    @Test
    fun exerciseHistorySummary_describesIntensityFilteredMode() {
        val detail = historyDetail(
            entries = listOf(
                historyEntry(hasPersonalRecord = true),
                historyEntry(hasPersonalRecord = false),
            ),
            isPrOnlyFilterEnabled = false,
            totalEntries = 5,
            prEntryCount = 1,
            intensityFilter = ExerciseIntensityFilter.HEAVY,
            categoryEntryCount = 2,
        )

        assertEquals("2 Heavy sessions · 1 with PR", exerciseHistorySummary(detail))

        val emptyHeavy = historyDetail(
            entries = emptyList(),
            isPrOnlyFilterEnabled = false,
            totalEntries = 5,
            prEntryCount = 0,
            intensityFilter = ExerciseIntensityFilter.HEAVY,
            categoryEntryCount = 0,
        )
        assertEquals("No Heavy sessions yet", exerciseHistorySummary(emptyHeavy))
    }

    @Test
    fun exerciseHistoryEmptyState_usesPrSpecificCopyWhenFilterHidesResults() {
        val detail = historyDetail(
            entries = emptyList(),
            isPrOnlyFilterEnabled = true,
            totalEntries = 3,
            prEntryCount = 0,
        )

        assertEquals(
            ExerciseHistoryEmptyStateContent(
                title = "No PR entries yet",
                subtitle = "Turn off PRs only to view every logged session for this exercise.",
            ),
            exerciseHistoryEmptyState(detail),
        )
    }

    @Test
    fun exerciseHistoryEmptyState_usesIntensitySpecificCopyWhenCategoryHasNoSessions() {
        val detail = historyDetail(
            entries = emptyList(),
            isPrOnlyFilterEnabled = false,
            totalEntries = 4,
            prEntryCount = 0,
            intensityFilter = ExerciseIntensityFilter.HIGH_REPS,
            categoryEntryCount = 0,
        )

        assertEquals(
            ExerciseHistoryEmptyStateContent(
                title = "No High Rep sessions yet",
                subtitle = "Switch to All to view every logged session for this exercise.",
            ),
            exerciseHistoryEmptyState(detail),
        )
    }

    @Test
    fun defaultExerciseHistoryIntensityFilter_autoSelectsActiveCategoryAndDefaultsToAllOutsideWorkout() {
        assertEquals(
            ExerciseIntensityFilter.ALL,
            defaultExerciseHistoryIntensityFilter(exerciseId = 9L, activeSession = null),
        )

        val heavySession = ActiveSession(
            title = "Heavy Push",
            origin = "generated",
            locationModeId = 2L,
            startedAtUtc = "2026-07-01T12:00:00Z",
            focusKey = "upper_push_strength",
            exercises = listOf(
                SessionExercise(
                    exerciseId = 9L,
                    name = "Bench Press",
                    bodyRegion = "Upper Body",
                    targetMuscleGroup = "Chest",
                    equipment = "Barbell",
                    restSeconds = 120,
                    sets = listOf(SessionSet(setNumber = 1, targetReps = "4-8")),
                    intensityCategory = ExerciseIntensityCategory.HEAVY,
                ),
                SessionExercise(
                    exerciseId = 10L,
                    name = "Cable Fly",
                    bodyRegion = "Upper Body",
                    targetMuscleGroup = "Chest",
                    equipment = "Cable",
                    restSeconds = 60,
                    sets = listOf(SessionSet(setNumber = 1, targetReps = "13-18")),
                    intensityCategory = ExerciseIntensityCategory.HIGH_REPS,
                ),
            ),
        )

        assertEquals(
            ExerciseIntensityFilter.HEAVY,
            defaultExerciseHistoryIntensityFilter(exerciseId = 9L, activeSession = heavySession),
        )
        assertEquals(
            ExerciseIntensityFilter.HIGH_REPS,
            defaultExerciseHistoryIntensityFilter(exerciseId = 10L, activeSession = heavySession),
        )
        assertEquals(
            ExerciseIntensityFilter.ALL,
            defaultExerciseHistoryIntensityFilter(exerciseId = 999L, activeSession = heavySession),
        )
    }

    private fun historyDetail(
        entries: List<ExerciseHistoryEntry>,
        isPrOnlyFilterEnabled: Boolean,
        totalEntries: Int,
        prEntryCount: Int,
        intensityFilter: ExerciseIntensityFilter = ExerciseIntensityFilter.ALL,
        categoryEntryCount: Int = totalEntries,
    ): ExerciseHistoryDetail {
        return ExerciseHistoryDetail(
            exerciseId = 9L,
            exerciseName = "Bench Press",
            entries = entries,
            isPrOnlyFilterEnabled = isPrOnlyFilterEnabled,
            totalEntries = totalEntries,
            prEntryCount = prEntryCount,
            intensityFilter = intensityFilter,
            categoryEntryCount = categoryEntryCount,
        )
    }

    private fun historyEntry(hasPersonalRecord: Boolean): ExerciseHistoryEntry {
        return ExerciseHistoryEntry(
            completedAtUtc = "2026-03-05T12:00:00Z",
            workoutTitle = "Heavy Day",
            targetReps = "5",
            estimatedOneRepMax = 200.0,
            totalVolume = 1500.0,
            bestWeight = 150.0,
            lastSetRepsInReserve = 1,
            lastSetRpe = 9.0,
            workingSets = listOf(
                ExerciseHistorySet(
                    setNumber = 1,
                    reps = 5,
                    weight = 150.0,
                    isRepPr = hasPersonalRecord,
                    isWeightPr = hasPersonalRecord,
                    isVolumePr = hasPersonalRecord,
                ),
            ),
            hasPersonalRecord = hasPersonalRecord,
        )
    }
}
