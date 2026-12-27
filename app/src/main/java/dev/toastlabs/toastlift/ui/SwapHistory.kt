package dev.toastlabs.toastlift.ui

import dev.toastlabs.toastlift.data.HistorySummary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit
import java.util.Locale

private val shortDate = DateTimeFormatter.ofPattern("MMM d", Locale.US)
private val datedYear = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)

internal fun swapHistoryCaptions(
    focuses: List<String>,
    history: List<HistorySummary>,
    today: LocalDate,
    zone: ZoneId,
): Map<String, String> {
    // The raw day key is shared across locations. Normalization would merge heavy and high-rep days.
    val latest = mutableMapOf<String, Instant>()
    for (session in history) {
        val key = session.focusKey ?: continue
        if (key !in focuses) continue
        val completed = try {
            Instant.parse(session.completedAtUtc)
        } catch (_: DateTimeParseException) {
            continue
        }
        if (completed.atZone(zone).toLocalDate() > today) continue
        if (completed > (latest[key] ?: Instant.MIN)) latest[key] = completed
    }
    val mostRecent = latest.maxByOrNull { it.value }?.key
    return focuses.associateWith { key ->
        val date = latest[key]?.atZone(zone)?.toLocalDate() ?: return@associateWith "Not yet completed"
        val formatted = date.format(if (date.year == today.year) shortDate else datedYear)
        val offset = when (val days = ChronoUnit.DAYS.between(date, today)) {
            0L -> "today"
            1L -> "1 day ago"
            else -> "$days days ago"
        }
        val prefix = if (key == mostRecent) "Most recent ·" else "Last on"
        "$prefix $formatted · $offset"
    }
}
