package dev.toastlabs.toastlift.ui

import dev.toastlabs.toastlift.data.HistorySummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryPaginationTest {

    @Test
    fun paginateHistoryWorkouts_capsAtFivePerPageWhilePreservingCumulativeTotal() {
        val workouts = (1L..12L).map { id ->
            HistorySummary(
                id = id,
                title = "Workout $id",
                completedAtUtc = "2026-11-01T12:00:00Z",
                durationSeconds = 1800,
                totalVolume = 1000.0,
                exerciseCount = 3,
                exerciseNames = listOf("Bench", "Row"),
            )
        }

        val page0 = paginateHistoryWorkouts(workouts, requestedPageIndex = 0)
        assertEquals(5, page0.entries.size)
        assertEquals(listOf(1L, 2L, 3L, 4L, 5L), page0.entries.map { it.id })
        assertEquals(0, page0.pageIndex)
        assertEquals(3, page0.totalPages)
        assertEquals(12, page0.totalWorkouts)
        assertEquals(1, page0.rangeStart)
        assertEquals(5, page0.rangeEnd)
        assertFalse(page0.hasPrevious)
        assertTrue(page0.hasNext)
        assertEquals("12 logged sessions • Showing 1–5", historyWorkoutsSummarySubtitle(page0))

        val page2 = paginateHistoryWorkouts(workouts, requestedPageIndex = 2)
        assertEquals(2, page2.entries.size)
        assertEquals(listOf(11L, 12L), page2.entries.map { it.id })
        assertEquals(2, page2.pageIndex)
        assertEquals(12, page2.totalWorkouts)
        assertEquals(11, page2.rangeStart)
        assertEquals(12, page2.rangeEnd)
        assertTrue(page2.hasPrevious)
        assertFalse(page2.hasNext)
        assertEquals("12 logged sessions • Showing 11–12", historyWorkoutsSummarySubtitle(page2))
    }

    @Test
    fun paginateHistoryWorkouts_clampsPageIndexAfterDeletingLastItemOnFinalPage() {
        val remainingTenWorkouts = (1L..10L).map { id ->
            HistorySummary(
                id = id,
                title = "Workout $id",
                completedAtUtc = "2026-11-01T12:00:00Z",
                durationSeconds = 1800,
                totalVolume = 1000.0,
                exerciseCount = 2,
                exerciseNames = listOf("Squat"),
            )
        }

        val clamped = paginateHistoryWorkouts(remainingTenWorkouts, requestedPageIndex = 2)
        assertEquals(1, clamped.pageIndex)
        assertEquals(2, clamped.totalPages)
        assertEquals(10, clamped.totalWorkouts)
        assertEquals(6, clamped.rangeStart)
        assertEquals(10, clamped.rangeEnd)
        assertEquals(listOf(6L, 7L, 8L, 9L, 10L), clamped.entries.map { it.id })
    }

    @Test
    fun paginateHistoryWorkouts_handlesEmptyAndSinglePageHistory() {
        val empty = paginateHistoryWorkouts(emptyList(), requestedPageIndex = 3)
        assertEquals(0, empty.totalWorkouts)
        assertEquals(1, empty.totalPages)
        assertEquals(0, empty.pageIndex)
        assertFalse(empty.hasPrevious)
        assertFalse(empty.hasNext)
        assertEquals("Your completed sessions will appear here.", historyWorkoutsSummarySubtitle(empty))

        val single = paginateHistoryWorkouts(
            listOf(
                HistorySummary(
                    id = 1L,
                    title = "Only Session",
                    completedAtUtc = "2026-11-01T12:00:00Z",
                    durationSeconds = 1800,
                    totalVolume = 1000.0,
                    exerciseCount = 1,
                    exerciseNames = listOf("Press"),
                ),
            ),
            requestedPageIndex = -1,
        )
        assertEquals(1, single.totalWorkouts)
        assertEquals(1, single.totalPages)
        assertEquals(0, single.pageIndex)
        assertEquals("1 logged session", historyWorkoutsSummarySubtitle(single))
    }
}
