package dev.toastlabs.toastlift.ui

import dev.toastlabs.toastlift.data.HistorySummary
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class SwapHistoryTest {
    private val zone = ZoneId.of("America/Chicago")
    private val today = LocalDate.of(2026, 12, 27)

    private fun session(key: String?, end: String, start: String = end) = HistorySummary(
        id = 1, title = "Same title", focusKey = key, startedAtUtc = start, completedAtUtc = end,
        durationSeconds = 900, totalVolume = 0.0, exerciseCount = 1, exerciseNames = emptyList(),
    )

    @Test fun comparesFinishInstantsOnlyWithinThisSplitAndKeepsSiblingDaysSeparate() {
        val captions = swapHistoryCaptions(
            listOf("upper_body", "upper_body_2", "lower_body"),
            listOf(
                session("upper_body", "2026-12-25T05:59:00Z"),
                session("push_day", "2026-12-27T18:00:00Z"),
                session("upper_body_2", "2026-12-26T06:10:00Z", "2026-12-26T05:50:00Z"),
                session("upper_body", "2026-12-20T20:00:00Z"),
                session("lower_body", "invalid"),
                session("lower_body", "2026-12-30T12:00:00Z"),
                session(null, "2026-12-27T21:00:00Z"),
            ), today, zone,
        )
        assertEquals(mapOf(
            "upper_body" to "Last on Dec 24 · 3 days ago",
            "upper_body_2" to "Most recent · Dec 26 · 1 day ago",
            "lower_body" to "Not yet completed",
        ), captions)
    }

    @Test fun showsPriorYearAndUsesTimeToDistinguishTwoCompletionsToday() {
        val captions = swapHistoryCaptions(
            listOf("a", "b", "c"),
            listOf(
                session("a", "2025-12-27T12:00:00Z"),
                session("b", "2026-12-27T09:00:00Z"),
                session("c", "2026-12-27T10:00:00Z"),
            ), today, zone,
        )
        assertEquals("Last on Dec 27, 2025 · 365 days ago", captions["a"])
        assertEquals("Last on Dec 27 · today", captions["b"])
        assertEquals("Most recent · Dec 27 · today", captions["c"])
    }

    @Test fun countsCalendarDaysAcrossSpringForward() {
        val captions = swapHistoryCaptions(
            listOf("a"), listOf(session("a", "2026-03-08T05:59:00Z")),
            LocalDate.of(2026, 3, 9), zone,
        )
        assertEquals("Most recent · Mar 7 · 2 days ago", captions["a"])
    }
}
