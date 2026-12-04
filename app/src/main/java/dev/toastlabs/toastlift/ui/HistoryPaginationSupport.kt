package dev.toastlabs.toastlift.ui

import dev.toastlabs.toastlift.data.HistorySummary

internal const val HISTORY_WORKOUTS_PAGE_SIZE = 5

internal data class HistoryWorkoutPage(
    val entries: List<HistorySummary>,
    val pageIndex: Int,
    val totalPages: Int,
    val totalWorkouts: Int,
    val rangeStart: Int,
    val rangeEnd: Int,
) {
    val hasPrevious: Boolean
        get() = pageIndex > 0

    val hasNext: Boolean
        get() = pageIndex < totalPages - 1
}

internal fun paginateHistoryWorkouts(
    history: List<HistorySummary>,
    requestedPageIndex: Int,
    pageSize: Int = HISTORY_WORKOUTS_PAGE_SIZE,
): HistoryWorkoutPage {
    val safePageSize = pageSize.coerceAtLeast(1)
    val totalWorkouts = history.size
    if (totalWorkouts == 0) {
        return HistoryWorkoutPage(
            entries = emptyList(),
            pageIndex = 0,
            totalPages = 1,
            totalWorkouts = 0,
            rangeStart = 0,
            rangeEnd = 0,
        )
    }
    val totalPages = ((totalWorkouts - 1) / safePageSize) + 1
    val clampedPageIndex = requestedPageIndex.coerceIn(0, totalPages - 1)
    val startIndex = clampedPageIndex * safePageSize
    val endIndexExclusive = (startIndex + safePageSize).coerceAtMost(totalWorkouts)
    return HistoryWorkoutPage(
        entries = history.subList(startIndex, endIndexExclusive),
        pageIndex = clampedPageIndex,
        totalPages = totalPages,
        totalWorkouts = totalWorkouts,
        rangeStart = startIndex + 1,
        rangeEnd = endIndexExclusive,
    )
}

internal fun historyWorkoutsSummarySubtitle(page: HistoryWorkoutPage): String {
    if (page.totalWorkouts == 0) return "Your completed sessions will appear here."
    val sessionLabel = if (page.totalWorkouts == 1) "logged session" else "logged sessions"
    return if (page.totalPages > 1) {
        "${page.totalWorkouts} $sessionLabel • Showing ${page.rangeStart}–${page.rangeEnd}"
    } else {
        "${page.totalWorkouts} $sessionLabel"
    }
}
