package dev.toastlabs.toastlift.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.toastlabs.toastlift.data.ExerciseHistoryDetail
import dev.toastlabs.toastlift.data.ExerciseHistoryEntry
import dev.toastlabs.toastlift.data.ExerciseHistorySet
import dev.toastlabs.toastlift.data.ExerciseIntensityCategory
import dev.toastlabs.toastlift.data.ExerciseMicroSparkline
import dev.toastlabs.toastlift.data.ExerciseIntensityFilter
import dev.toastlabs.toastlift.data.ExerciseSummary
import dev.toastlabs.toastlift.data.SessionExercise
import dev.toastlabs.toastlift.data.SessionSet
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class ExerciseHistoryViewMode(val label: String) {
    BirdsEye("Bird\u2019s-eye"),
    Details("Details"),
}

enum class BirdsEyeSortOrder(val label: String) {
    OldestFirst("Oldest"),
    NewestFirst("Newest"),
}

internal const val BIRDS_EYE_PAGE_SIZE = 5

internal enum class OverloadDeltaKind {
    WeightUp,
    RepsUp,
    Maintained,
    Decreased,
    Baseline,
}

internal enum class BirdsEyeDeltaColumn {
    Weight,
    Reps,
}

internal data class ExerciseHistoryBirdsEyeRow(
    val sessionNumber: Int,
    val dateLabel: String,
    val weightLabel: String,
    val repsLabel: String,
    val perSetWeightsLabel: String?,
    val deltaLabel: String?,
    val deltaKind: OverloadDeltaKind,
    val deltaColumn: BirdsEyeDeltaColumn?,
    val hasPersonalRecord: Boolean,
    val isWeightJump: Boolean,
    val intensityCategory: ExerciseIntensityCategory = ExerciseIntensityCategory.STANDARD,
)

internal data class ExerciseHistoryLiveRow(
    val titleLabel: String,
    val badgeLabel: String,
    val intensityCategory: ExerciseIntensityCategory,
    val setCount: Int,
    val completedSetCount: Int,
    val weightLabel: String,
    val repsLabel: String,
    val perSetWeightsLabel: String?,
    val deltaLabel: String?,
    val deltaKind: OverloadDeltaKind,
    val deltaColumn: BirdsEyeDeltaColumn?,
    val isWeightJump: Boolean,
    val isModifiedFromPrescription: Boolean,
)

internal data class BirdsEyePagination(
    val pages: List<List<ExerciseHistoryBirdsEyeRow>>,
    val defaultPageIndex: Int,
)

internal data class ExerciseHistoryBirdsEyeSummary(
    val lastWorkoutDateLabel: String,
    val topSetLabel: String,
    val setsOverviewLabel: String,
    val comparisonDeltaLabel: String?,
    val comparisonContextLabel: String?,
    val comparisonPositive: Boolean,
)

private const val WEIGHT_EPSILON = 0.05

internal fun formatBirdsEyeWeightValue(weight: Double): String {
    val rounded = (weight * 10.0).roundToInt() / 10.0
    return if (abs(rounded - rounded.roundToInt().toDouble()) < 0.001) {
        rounded.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}

private fun chronologicalWorkingSets(entry: ExerciseHistoryEntry): List<ExerciseHistorySet> =
    entry.workingSets.sortedBy { it.setNumber }

private fun sessionPrimaryWeight(sets: List<ExerciseHistorySet>, assisted: Boolean): Double =
    if (assisted) sets.mapNotNull { it.weight }.minOrNull() ?: 0.0
    else sets.mapNotNull { it.weight?.takeIf { w -> w > 0.0 } }.maxOrNull() ?: 0.0

private fun assistanceDelta(diff: Double) = Triple(
    if (diff < 0) OverloadDeltaKind.WeightUp else OverloadDeltaKind.Decreased,
    (if (diff > 0) "+" else "") + formatBirdsEyeWeightValue(diff) + " lb",
    BirdsEyeDeltaColumn.Weight,
)

private fun sessionTotalReps(sets: List<ExerciseHistorySet>): Int =
    sets.sumOf { it.reps ?: 0 }

private fun formatSessionWeightSummary(sets: List<ExerciseHistorySet>): Pair<String, String?> {
    val weights = sets.map { it.weight?.takeIf { w -> w > 0.0 } ?: 0.0 }
    val positiveWeights = weights.filter { it > 0.0 }
    if (positiveWeights.isEmpty()) {
        return "BW" to null
    }
    val minWeight = weights.minOrNull() ?: 0.0
    val maxWeight = weights.maxOrNull() ?: 0.0
    val isUniform = abs(maxWeight - minWeight) < WEIGHT_EPSILON
    if (isUniform) {
        return "${formatBirdsEyeWeightValue(maxWeight)} lb" to null
    }
    val rangeLabel = if (minWeight <= WEIGHT_EPSILON) {
        "BW\u2013${formatBirdsEyeWeightValue(maxWeight)} lb"
    } else {
        "${formatBirdsEyeWeightValue(minWeight)}\u2013${formatBirdsEyeWeightValue(maxWeight)} lb"
    }
    val perSetLabel = weights.joinToString(" / ") { w ->
        if (w <= WEIGHT_EPSILON) "BW" else formatBirdsEyeWeightValue(w)
    } + " lb"
    return rangeLabel to perSetLabel
}

private fun formatSessionReps(sets: List<ExerciseHistorySet>): String {
    if (sets.isEmpty()) return "--"
    return sets.joinToString(" / ") { it.reps?.toString() ?: "--" }
}

private fun formatBirdsEyeDate(
    occurredAtUtc: String,
    includeYear: Boolean,
    zoneId: ZoneId,
): String = runCatching {
    val pattern = if (includeYear) "MMM d \u0027\u0027yy" else "MMM d"
    Instant.parse(occurredAtUtc)
        .atZone(zoneId)
        .format(DateTimeFormatter.ofPattern(pattern, Locale.US))
}.getOrElse {
    occurredAtUtc.substringBefore("T")
}

internal fun buildExerciseHistoryBirdsEyeRows(
    entries: List<ExerciseHistoryEntry>,
    sortOrder: BirdsEyeSortOrder = BirdsEyeSortOrder.OldestFirst,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<ExerciseHistoryBirdsEyeRow> {
    if (entries.isEmpty()) return emptyList()

    // ExerciseHistoryDetail.entries is newest-first; reverse for chronological overload comparison.
    val chronological = entries.asReversed()
    val distinctYears = chronological.mapNotNull { entry ->
        runCatching { Instant.parse(entry.workoutOccurredAtUtc).atZone(zoneId).year }.getOrNull()
    }.toSet()
    val includeYear = distinctYears.size > 1

    var previousWeight: Double? = null
    var previousTotalReps: Int? = null

    val rows = chronological.mapIndexed { index, entry ->
        val sets = chronologicalWorkingSets(entry)
        val primaryWeight = sessionPrimaryWeight(sets, entry.assisted)
        val totalReps = sessionTotalReps(sets)
        val (weightLabel, perSetWeightsLabel) = formatSessionWeightSummary(sets)
        val repsLabel = formatSessionReps(sets)

        val (deltaKind, deltaLabel, deltaColumn) = if (previousWeight == null || previousTotalReps == null) {
            Triple(OverloadDeltaKind.Baseline, null, null)
        } else {
            val weightDiff = primaryWeight - previousWeight!!
            val repDiff = totalReps - previousTotalReps!!
            when {
                entry.assisted && abs(weightDiff) > WEIGHT_EPSILON -> assistanceDelta(weightDiff)
                weightDiff > WEIGHT_EPSILON -> {
                    Triple(
                        OverloadDeltaKind.WeightUp,
                        "+${formatBirdsEyeWeightValue(weightDiff)} lb",
                        BirdsEyeDeltaColumn.Weight,
                    )
                }
                weightDiff < -WEIGHT_EPSILON -> {
                    Triple(
                        OverloadDeltaKind.Decreased,
                        "-${formatBirdsEyeWeightValue(abs(weightDiff))} lb",
                        BirdsEyeDeltaColumn.Weight,
                    )
                }
                repDiff > 0 -> {
                    val unit = if (repDiff == 1) "rep" else "reps"
                    Triple(OverloadDeltaKind.RepsUp, "+$repDiff $unit", BirdsEyeDeltaColumn.Reps)
                }
                repDiff < 0 -> {
                    val unit = if (repDiff == -1) "rep" else "reps"
                    Triple(OverloadDeltaKind.Decreased, "$repDiff $unit", BirdsEyeDeltaColumn.Reps)
                }
                else -> Triple(OverloadDeltaKind.Maintained, "=", BirdsEyeDeltaColumn.Reps)
            }
        }

        previousWeight = primaryWeight
        previousTotalReps = totalReps

        ExerciseHistoryBirdsEyeRow(
            sessionNumber = index + 1,
            dateLabel = formatBirdsEyeDate(entry.workoutOccurredAtUtc, includeYear, zoneId),
            weightLabel = weightLabel,
            repsLabel = repsLabel,
            perSetWeightsLabel = perSetWeightsLabel,
            deltaLabel = deltaLabel,
            deltaKind = deltaKind,
            deltaColumn = deltaColumn,
            hasPersonalRecord = entry.hasPersonalRecord,
            isWeightJump = deltaKind == OverloadDeltaKind.WeightUp,
            intensityCategory = entry.intensityCategory,
        )
    }

    return when (sortOrder) {
        BirdsEyeSortOrder.NewestFirst -> rows.asReversed()
        BirdsEyeSortOrder.OldestFirst -> rows
    }
}

private fun SessionSet.toLiveHistorySet(): ExerciseHistorySet {
    val resolvedWeight = weight.trim().toDoubleOrNull()
        ?: recommendedWeight.trim().toDoubleOrNull()
    val resolvedReps = reps.trim().toIntOrNull()
        ?: recommendedReps
    return ExerciseHistorySet(
        setNumber = setNumber,
        reps = resolvedReps,
        weight = resolvedWeight,
        isRepPr = false,
        isWeightPr = false,
        isVolumePr = false,
    )
}

private fun SessionSet.isModifiedFromPrescription(): Boolean {
    val recWeight = recommendedWeight.trim().toDoubleOrNull()
    val liveWeight = weight.trim().toDoubleOrNull()
    val weightChanged = when {
        recWeight != null && liveWeight != null -> abs(liveWeight - recWeight) > WEIGHT_EPSILON
        recWeight == null && liveWeight != null && liveWeight > WEIGHT_EPSILON -> true
        else -> false
    }
    val liveReps = reps.trim().toIntOrNull()
    val repsChanged = recommendedReps != null && liveReps != null && liveReps != recommendedReps
    return weightChanged || repsChanged
}

internal fun buildExerciseHistoryLiveRow(
    liveExercise: SessionExercise,
    entries: List<ExerciseHistoryEntry>,
): ExerciseHistoryLiveRow {
    val orderedSessionSets = liveExercise.sets.sortedBy { it.setNumber }
    val liveSets = orderedSessionSets.map { it.toLiveHistorySet() }
    val (weightLabel, perSetWeightsLabel) = if (liveSets.isEmpty()) {
        "--" to null
    } else {
        formatSessionWeightSummary(liveSets)
    }
    val repsLabel = formatSessionReps(liveSets)
    val assisted = dev.toastlabs.toastlift.data.isCounterweight(liveExercise.name, liveExercise.equipment)
    val livePrimaryWeight = sessionPrimaryWeight(liveSets, assisted)
    val liveTotalReps = sessionTotalReps(liveSets)

    val lastEntry = entries.firstOrNull()
    val (deltaKind, deltaLabel, deltaColumn) = if (lastEntry == null || liveSets.isEmpty()) {
        Triple(OverloadDeltaKind.Baseline, null, null)
    } else {
        val lastSets = chronologicalWorkingSets(lastEntry)
        val weightDiff = livePrimaryWeight - sessionPrimaryWeight(lastSets, assisted)
        val repDiff = liveTotalReps - sessionTotalReps(lastSets)
        when {
            assisted && abs(weightDiff) > WEIGHT_EPSILON -> assistanceDelta(weightDiff)
            weightDiff > WEIGHT_EPSILON -> Triple(
                OverloadDeltaKind.WeightUp,
                "+${formatBirdsEyeWeightValue(weightDiff)} lb",
                BirdsEyeDeltaColumn.Weight,
            )
            weightDiff < -WEIGHT_EPSILON -> Triple(
                OverloadDeltaKind.Decreased,
                "-${formatBirdsEyeWeightValue(abs(weightDiff))} lb",
                BirdsEyeDeltaColumn.Weight,
            )
            repDiff > 0 -> {
                val unit = if (repDiff == 1) "rep" else "reps"
                Triple(OverloadDeltaKind.RepsUp, "+$repDiff $unit", BirdsEyeDeltaColumn.Reps)
            }
            repDiff < 0 -> {
                val unit = if (repDiff == -1) "rep" else "reps"
                Triple(OverloadDeltaKind.Decreased, "$repDiff $unit", BirdsEyeDeltaColumn.Reps)
            }
            else -> Triple(OverloadDeltaKind.Maintained, "=", BirdsEyeDeltaColumn.Reps)
        }
    }

    return ExerciseHistoryLiveRow(
        titleLabel = "Today",
        badgeLabel = "LIVE",
        intensityCategory = liveExercise.intensityCategory,
        setCount = orderedSessionSets.size,
        completedSetCount = orderedSessionSets.count { it.completed },
        weightLabel = weightLabel,
        repsLabel = repsLabel,
        perSetWeightsLabel = perSetWeightsLabel,
        deltaLabel = deltaLabel,
        deltaKind = deltaKind,
        deltaColumn = deltaColumn,
        isWeightJump = deltaKind == OverloadDeltaKind.WeightUp,
        isModifiedFromPrescription = orderedSessionSets.any { it.isModifiedFromPrescription() },
    )
}

/**
 * Splits rows into pages of at most [pageSize] workouts, anchored to the most recent workouts:
 * - In [BirdsEyeSortOrder.OldestFirst] (default), chunks from the newest end so the last page
 *   holds the most recent up to [pageSize] workouts and earlier pages hold older workouts;
 *   [BirdsEyePagination.defaultPageIndex] points to the last page so swiping back reveals older history.
 * - In [BirdsEyeSortOrder.NewestFirst], chunks from the newest end (front) and opens on page 0.
 */
internal fun paginateBirdsEyeRows(
    rows: List<ExerciseHistoryBirdsEyeRow>,
    sortOrder: BirdsEyeSortOrder,
    pageSize: Int = BIRDS_EYE_PAGE_SIZE,
): BirdsEyePagination {
    require(pageSize > 0) { "pageSize must be positive" }
    if (rows.isEmpty()) {
        return BirdsEyePagination(pages = emptyList(), defaultPageIndex = 0)
    }
    return when (sortOrder) {
        BirdsEyeSortOrder.OldestFirst -> {
            val pages = mutableListOf<List<ExerciseHistoryBirdsEyeRow>>()
            var end = rows.size
            while (end > 0) {
                val start = maxOf(0, end - pageSize)
                pages.add(rows.subList(start, end))
                end = start
            }
            pages.reverse()
            BirdsEyePagination(pages = pages, defaultPageIndex = pages.lastIndex)
        }
        BirdsEyeSortOrder.NewestFirst -> {
            val pages = rows.chunked(pageSize)
            BirdsEyePagination(pages = pages, defaultPageIndex = 0)
        }
    }
}

private fun formatTopSetLabel(sets: List<ExerciseHistorySet>, assisted: Boolean): String {
    if (sets.isEmpty()) return "--"
    val topSet = sets.maxWithOrNull(
        compareBy<ExerciseHistorySet>(
            { if (assisted) -(it.weight ?: Double.MAX_VALUE) else it.weight ?: 0.0 },
            { it.reps ?: -1 },
            { -it.setNumber },
        ),
    ) ?: return "--"
    val topWeight = topSet.weight?.takeIf { it > WEIGHT_EPSILON }
    val weightPart = if (topWeight != null) {
        "${formatBirdsEyeWeightValue(topWeight)} lb"
    } else {
        "BW"
    }
    return topSet.reps?.let { reps -> "$weightPart × $reps" } ?: weightPart
}

internal fun buildExerciseHistoryBirdsEyeSummary(
    entries: List<ExerciseHistoryEntry>,
    zoneId: ZoneId = ZoneId.systemDefault(),
): ExerciseHistoryBirdsEyeSummary? {
    if (entries.isEmpty()) return null
    val newest = entries.first()
    val previous = entries.getOrNull(1)
    val newestSets = chronologicalWorkingSets(newest)

    val newestYear = runCatching { Instant.parse(newest.workoutOccurredAtUtc).atZone(zoneId).year }.getOrNull()
    val previousYear = previous?.let {
        runCatching { Instant.parse(it.workoutOccurredAtUtc).atZone(zoneId).year }.getOrNull()
    }
    val includeYearOnComparison = newestYear != null && previousYear != null && newestYear != previousYear

    val lastWorkoutDateLabel = formatBirdsEyeDate(
        occurredAtUtc = newest.workoutOccurredAtUtc,
        includeYear = false,
        zoneId = zoneId,
    )
    val topSetLabel = formatTopSetLabel(newestSets, newest.assisted)
    val setWord = if (newestSets.size == 1) "set" else "sets"
    val (weightRangeLabel, _) = formatSessionWeightSummary(newestSets)
    val setsOverviewLabel = "${newestSets.size} $setWord · $weightRangeLabel"

    if (previous == null) {
        return ExerciseHistoryBirdsEyeSummary(
            lastWorkoutDateLabel = lastWorkoutDateLabel,
            topSetLabel = topSetLabel,
            setsOverviewLabel = setsOverviewLabel,
            comparisonDeltaLabel = null,
            comparisonContextLabel = null,
            comparisonPositive = false,
        )
    }

    val previousSets = chronologicalWorkingSets(previous)
    val previousDateLabel = formatBirdsEyeDate(
        occurredAtUtc = previous.workoutOccurredAtUtc,
        includeYear = includeYearOnComparison,
        zoneId = zoneId,
    )
    val newestWeight = sessionPrimaryWeight(newestSets, newest.assisted)
    val previousWeight = sessionPrimaryWeight(previousSets, newest.assisted)
    val newestReps = sessionTotalReps(newestSets)
    val previousReps = sessionTotalReps(previousSets)

    val weightDiff = newestWeight - previousWeight
    val repDiff = newestReps - previousReps

    val (deltaLabel, contextLabel, positive) = when {
        newest.assisted && abs(weightDiff) > WEIGHT_EPSILON -> Triple(
            assistanceDelta(weightDiff).second, "in assistance since $previousDateLabel", weightDiff < 0,
        )
        weightDiff > WEIGHT_EPSILON -> Triple(
            "+${formatBirdsEyeWeightValue(weightDiff)} lb",
            "in top weight since $previousDateLabel",
            true,
        )
        weightDiff < -WEIGHT_EPSILON -> Triple(
            "-${formatBirdsEyeWeightValue(abs(weightDiff))} lb",
            "in top weight since $previousDateLabel",
            false,
        )
        repDiff > 0 -> Triple(
            "+$repDiff ${if (repDiff == 1) "rep" else "reps"}",
            "in total reps since $previousDateLabel",
            true,
        )
        repDiff < 0 -> Triple(
            "$repDiff ${if (repDiff == -1) "rep" else "reps"}",
            "in total reps since $previousDateLabel",
            false,
        )
        else -> Triple(
            "Steady",
            "since $previousDateLabel",
            false,
        )
    }

    return ExerciseHistoryBirdsEyeSummary(
        lastWorkoutDateLabel = lastWorkoutDateLabel,
        topSetLabel = topSetLabel,
        setsOverviewLabel = setsOverviewLabel,
        comparisonDeltaLabel = deltaLabel,
        comparisonContextLabel = contextLabel,
        comparisonPositive = positive,
    )
}

@Composable
internal fun ExerciseHistoryViewModeToggle(
    selected: ExerciseHistoryViewMode,
    enabled: Boolean,
    onSelect: (ExerciseHistoryViewMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    val surface = MaterialTheme.colorScheme.surface
    val trackContainer = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.52f).compositeOver(surface)
    val trackBorder = MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(trackContainer)
            .border(BorderStroke(1.dp, trackBorder), RoundedCornerShape(50))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExerciseHistoryViewMode.entries.forEach { mode ->
            val isSelected = selected == mode
            val pillColor = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                Color.Transparent
            }
            val textColor = if (isSelected) {
                MaterialTheme.colorScheme.onPrimary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }.copy(alpha = if (enabled) 1f else 0.48f)

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(pillColor)
                    .clickable(enabled = enabled, role = Role.Tab) { onSelect(mode) }
                    .semantics {
                        this.selected = isSelected
                        contentDescription = "${mode.label} view"
                    }
                    .heightIn(min = 30.dp)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = textColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
internal fun ExerciseHistoryIntensityFilterRow(
    selected: ExerciseIntensityFilter,
    enabled: Boolean,
    onSelect: (ExerciseIntensityFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    val surface = MaterialTheme.colorScheme.surface
    val accent = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ExerciseIntensityFilter.entries.forEach { filter ->
            val isSelected = selected == filter
            val container = if (isSelected) {
                accent.copy(alpha = 0.14f).compositeOver(surface)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f).compositeOver(surface)
            }
            val contentColor = if (isSelected) {
                accent
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }.copy(alpha = if (enabled) 1f else 0.48f)
            val borderColor = if (isSelected) {
                accent.copy(alpha = 0.52f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(container)
                    .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(10.dp))
                    .clickable(enabled = enabled, role = Role.Tab) { onSelect(filter) }
                    .semantics {
                        this.selected = isSelected
                        contentDescription = "${filter.label} intensity filter"
                    }
                    .heightIn(min = 34.dp)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = filter.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = contentColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
internal fun ExerciseHistoryBirdsEyeTable(
    entries: List<ExerciseHistoryEntry>,
    sortOrder: BirdsEyeSortOrder,
    onToggleSortOrder: () -> Unit,
    liveExercise: SessionExercise? = null,
    showRowIntensityLabels: Boolean = false,
    sparkline: ExerciseMicroSparkline? = null,
    modifier: Modifier = Modifier,
) {
    val rows = remember(entries, sortOrder) {
        buildExerciseHistoryBirdsEyeRows(entries = entries, sortOrder = sortOrder)
    }
    val pagination = remember(rows, sortOrder) {
        paginateBirdsEyeRows(rows = rows, sortOrder = sortOrder)
    }
    val summary = remember(entries) {
        buildExerciseHistoryBirdsEyeSummary(entries = entries)
    }
    val liveRow = remember(liveExercise, entries) {
        liveExercise?.let { buildExerciseHistoryLiveRow(liveExercise = it, entries = entries) }
    }
    val uiColors = LocalUiColors.current
    val statusColors = LocalStatusColors.current

    val pageCount = pagination.pages.size
    val pagerState = rememberPagerState(
        initialPage = pagination.defaultPageIndex.coerceIn(0, maxOf(0, pageCount - 1)),
        pageCount = { maxOf(1, pageCount) },
    )

    LaunchedEffect(entries, sortOrder, pagination.defaultPageIndex) {
        if (pageCount > 0) {
            val target = pagination.defaultPageIndex.coerceIn(0, pageCount - 1)
            if (pagerState.currentPage != target) {
                pagerState.scrollToPage(target)
            }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (summary != null) {
            BirdsEyeSummaryCard(
                summary = summary,
                positiveColor = statusColors.surge,
                sparkline = sparkline,
            )
        }

        if (pagination.pages.isNotEmpty() || liveRow != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Workout history",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (pagination.pages.isEmpty()) {
                BirdsEyePageCard(
                    rows = emptyList(),
                    liveRow = liveRow,
                    showRowIntensityLabels = showRowIntensityLabels,
                    sortOrder = sortOrder,
                    onToggleSortOrder = onToggleSortOrder,
                    uiColors = uiColors,
                    statusColors = statusColors,
                )
            } else {
                val density = LocalDensity.current
                var maxPageHeightPx by remember(entries, sortOrder, liveRow) { mutableIntStateOf(0) }
                val minPagerHeightDp = with(density) { maxPageHeightPx.toDp() }
                val isolateHorizontalFling = remember {
                    object : NestedScrollConnection {
                        override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity = available
                    }
                }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = minPagerHeightDp)
                        .nestedScroll(isolateHorizontalFling),
                    pageSpacing = 12.dp,
                    verticalAlignment = Alignment.Top,
                ) { pageIndex ->
                    val pageRows = pagination.pages.getOrElse(pageIndex) { emptyList() }
                    val pageLiveRow = liveRow.takeIf { pageIndex == pagination.defaultPageIndex }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .onSizeChanged { size ->
                                if (size.height > maxPageHeightPx) {
                                    maxPageHeightPx = size.height
                                }
                            },
                    ) {
                        BirdsEyePageCard(
                            rows = pageRows,
                            liveRow = pageLiveRow,
                            showRowIntensityLabels = showRowIntensityLabels,
                            sortOrder = sortOrder,
                            onToggleSortOrder = onToggleSortOrder,
                            uiColors = uiColors,
                            statusColors = statusColors,
                        )
                    }
                }

                if (pageCount > 1) {
                    BirdsEyePageIndicatorDots(
                        pageCount = pageCount,
                        currentPage = pagerState.currentPage,
                    )
                }
            }
        }
    }
}

@Composable
private fun BirdsEyePageCard(
    rows: List<ExerciseHistoryBirdsEyeRow>,
    liveRow: ExerciseHistoryLiveRow?,
    showRowIntensityLabels: Boolean,
    sortOrder: BirdsEyeSortOrder,
    onToggleSortOrder: () -> Unit,
    uiColors: UiColors,
    statusColors: StatusColors,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, uiColors.chromeBorder),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Column header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val sortArrow = if (sortOrder == BirdsEyeSortOrder.NewestFirst) "\u2193" else "\u2191"
                Row(
                    modifier = Modifier
                        .weight(0.95f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(role = Role.Button, onClick = onToggleSortOrder)
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "WORKOUT",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        letterSpacing = 0.6.sp,
                    )
                    Text(
                        text = sortArrow,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = "WEIGHT",
                    modifier = Modifier.weight(1.0f),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    letterSpacing = 0.6.sp,
                )
                Text(
                    text = "REPS",
                    modifier = Modifier.weight(1.3f),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    letterSpacing = 0.6.sp,
                )
            }

            HorizontalDivider(color = uiColors.chromeDivider)

            rows.forEachIndexed { index, row ->
                val rowHighlight = if (row.isWeightJump) {
                    statusColors.surge.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.06f else 0.05f)
                } else {
                    Color.Transparent
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .background(rowHighlight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Subtle left accent bar on weight-jump milestones
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .fillMaxHeight()
                            .background(
                                if (row.isWeightJump) statusColors.surge.copy(alpha = 0.85f) else Color.Transparent,
                            ),
                    )

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 11.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Workout column: date + #N + optional PR dot
                        Column(
                            modifier = Modifier.weight(0.95f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = row.dateLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (row.hasPersonalRecord) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.tertiary),
                                    )
                                }
                            }
                            val sessionSubtitle = if (showRowIntensityLabels && row.intensityCategory != ExerciseIntensityCategory.STANDARD) {
                                "#${row.sessionNumber} · ${row.intensityCategory.label}"
                            } else {
                                "#${row.sessionNumber}"
                            }
                            Text(
                                text = sessionSubtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Weight column (+ weight delta; shrink font slightly for wide decimal ranges like "92.5–107.5 lb")
                        val weightFontSize = if (row.weightLabel.length > 9) 12.sp else 14.sp
                        Column(
                            modifier = Modifier.weight(1.0f),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = row.weightLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = MonoFamily,
                                    fontSize = weightFontSize,
                                ),
                                fontWeight = FontWeight.SemiBold,
                                color = if (row.isWeightJump) {
                                    statusColors.surge
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.End,
                                maxLines = 1,
                                softWrap = false,
                            )
                            if (row.deltaColumn == BirdsEyeDeltaColumn.Weight) {
                                row.deltaLabel?.let { delta ->
                                    BirdsEyeDeltaBadge(
                                        label = delta,
                                        kind = row.deltaKind,
                                        positiveColor = statusColors.surge,
                                    )
                                }
                            }
                        }

                        // Reps column (+ rep delta & optional mixed-weight breakdown)
                        Column(
                            modifier = Modifier
                                .weight(1.3f)
                                .padding(start = 8.dp),
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = row.repsLabel,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFamily),
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.End,
                            )
                            if (row.perSetWeightsLabel != null) {
                                Text(
                                    text = row.perSetWeightsLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                                    textAlign = TextAlign.End,
                                )
                            }
                            if (row.deltaColumn == BirdsEyeDeltaColumn.Reps) {
                                row.deltaLabel?.let { delta ->
                                    BirdsEyeDeltaBadge(
                                        label = delta,
                                        kind = row.deltaKind,
                                        positiveColor = statusColors.surge,
                                    )
                                }
                            }
                        }
                    }
                }

                if (index < rows.lastIndex) {
                    HorizontalDivider(color = uiColors.chromeDivider.copy(alpha = 0.72f))
                }
            }

            if (liveRow != null) {
                if (rows.isNotEmpty()) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    )
                }
                BirdsEyeLiveRowItem(
                    liveRow = liveRow,
                    statusColors = statusColors,
                )
            }
        }
    }
}

@Composable
private fun BirdsEyeLiveRowItem(
    liveRow: ExerciseHistoryLiveRow,
    statusColors: StatusColors,
) {
    val isDark = LocalToastLiftIsDarkTheme.current
    val accent = MaterialTheme.colorScheme.primary
    val rowHighlight = accent.copy(alpha = if (isDark) 0.14f else 0.08f)
    val barColor = if (liveRow.isWeightJump) statusColors.surge else accent

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(rowHighlight)
            .semantics(mergeDescendants = true) {
                contentDescription = "Current live workout, ${liveRow.intensityCategory.label}, ${liveRow.weightLabel}, ${liveRow.repsLabel}"
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(barColor),
        )

        Row(
            modifier = Modifier
                .weight(1f)
                .padding(start = 11.dp, end = 14.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Workout column: Today + LIVE pill + intensity category
            Column(
                modifier = Modifier.weight(0.95f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = liveRow.titleLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(accent)
                            .padding(horizontal = 5.dp, vertical = 1.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = liveRow.badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.4.sp),
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                        )
                    }
                }
                val liveSubLabel = if (liveRow.isModifiedFromPrescription) {
                    "${liveRow.intensityCategory.label} · Edited"
                } else {
                    liveRow.intensityCategory.label
                }
                Text(
                    text = liveSubLabel,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                    color = accent.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Weight column (+ weight delta)
            val weightFontSize = if (liveRow.weightLabel.length > 9) 12.sp else 14.sp
            Column(
                modifier = Modifier.weight(1.0f),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = liveRow.weightLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = MonoFamily,
                        fontSize = weightFontSize,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = if (liveRow.isWeightJump) {
                        statusColors.surge
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    },
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false,
                )
                if (liveRow.deltaColumn == BirdsEyeDeltaColumn.Weight) {
                    liveRow.deltaLabel?.let { delta ->
                        BirdsEyeDeltaBadge(
                            label = delta,
                            kind = liveRow.deltaKind,
                            positiveColor = statusColors.surge,
                        )
                    }
                }
            }

            // Reps column (+ rep delta & optional per-set weights)
            Column(
                modifier = Modifier
                    .weight(1.3f)
                    .padding(start = 8.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = liveRow.repsLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFamily),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                )
                if (liveRow.perSetWeightsLabel != null) {
                    Text(
                        text = liveRow.perSetWeightsLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                        textAlign = TextAlign.End,
                    )
                }
                if (liveRow.deltaColumn == BirdsEyeDeltaColumn.Reps) {
                    liveRow.deltaLabel?.let { delta ->
                        BirdsEyeDeltaBadge(
                            label = delta,
                            kind = liveRow.deltaKind,
                            positiveColor = statusColors.surge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BirdsEyePageIndicatorDots(
    pageCount: Int,
    currentPage: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { index ->
            val isActive = index == currentPage
            val width by animateDpAsState(
                targetValue = if (isActive) 18.dp else 6.dp,
                label = "birdsEyeDotWidth",
            )
            val color by animateColorAsState(
                targetValue = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                },
                label = "birdsEyeDotColor",
            )
            Box(
                modifier = Modifier
                    .height(6.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

@Composable
private fun BirdsEyeSummaryCard(
    summary: ExerciseHistoryBirdsEyeSummary,
    positiveColor: Color,
    sparkline: ExerciseMicroSparkline? = null,
) {
    val uiColors = LocalUiColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        border = BorderStroke(1.dp, uiColors.chromeBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Last workout · ${summary.lastWorkoutDateLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                    modifier = Modifier.weight(1f),
                )
                sparkline?.let {
                    ExerciseMicroSparklineCanvas(
                        sparkline = it,
                        showPercentLabel = true,
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = summary.topSetLabel,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "Top set",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = summary.setsOverviewLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
            )
            if (summary.comparisonDeltaLabel != null && summary.comparisonContextLabel != null) {
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = uiColors.chromeDivider.copy(alpha = 0.72f))
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = summary.comparisonDeltaLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (summary.comparisonPositive) {
                            positiveColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = summary.comparisonContextLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun BirdsEyeDeltaBadge(
    label: String,
    kind: OverloadDeltaKind,
    positiveColor: Color,
) {
    val isPositive = kind == OverloadDeltaKind.WeightUp || kind == OverloadDeltaKind.RepsUp
    val textColor = when {
        isPositive -> positiveColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
    }
    val backgroundColor = when (kind) {
        OverloadDeltaKind.WeightUp -> positiveColor.copy(alpha = 0.16f)
        OverloadDeltaKind.RepsUp -> positiveColor.copy(alpha = 0.10f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(backgroundColor)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
            fontWeight = if (isPositive) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
            maxLines = 1,
        )
    }
}


/**
 * Representative, deterministic debug history fixture for visual validation of
 * `sheet.exercise_history` (Bird's-eye view). Covers:
 * - Multi-page pagination (8 workouts -> 2 pages of up to 5; page 2 is shown by default)
 * - Cross-year dates (2025 and 2026 -> forces year suffix formatting)
 * - All OverloadDeltaKind states: Baseline, WeightUp (integer + fractional), RepsUp, Maintained, Decreased
 * - Weight formatting edge cases: BW-only, mixed BW + weighted, uniform, fractional (.5), and 4-set pyramid range
 * - Rep edge cases: 3-set, 4-set, and missing rep (`null` -> `--`)
 * - Mixed PR and non-PR entries for PR badge and PR-only filter validation
 */
internal fun buildRepresentativeDebugExerciseHistoryDetail(
    exercise: ExerciseSummary,
): ExerciseHistoryDetail {
    val entries = listOf(
        // #8 (newest, Page 2): 4-set ramped/pyramid PR -> "135–155 lb", per-set sublabel, WeightUp (+25 lb)
        ExerciseHistoryEntry(
            completedAtUtc = "2026-11-22T17:30:00Z",
            workoutTitle = "Upper Strength Progression",
            targetReps = "8-10",
            estimatedOneRepMax = 191.0,
            totalVolume = 5000.0,
            bestWeight = 155.0,
            lastSetRepsInReserve = 1,
            lastSetRpe = 9.0,
            workingSets = listOf(
                ExerciseHistorySet(1, reps = 10, weight = 135.0, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(2, reps = 9, weight = 145.0, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(3, reps = 8, weight = 155.0, isRepPr = false, isWeightPr = true, isVolumePr = false),
                ExerciseHistorySet(4, reps = 7, weight = 155.0, isRepPr = false, isWeightPr = true, isVolumePr = true),
            ),
            hasPersonalRecord = true,
        ),
        // #7 (Page 2): Deload + missing rep edge case -> "130 lb", "10 / 9 / --", Decreased (-7.5 lb)
        ExerciseHistoryEntry(
            completedAtUtc = "2026-11-15T16:45:00Z",
            workoutTitle = "Deload Recovery Session",
            targetReps = "8-10",
            estimatedOneRepMax = 173.0,
            totalVolume = 2470.0,
            bestWeight = 130.0,
            lastSetRepsInReserve = 3,
            lastSetRpe = 7.0,
            workingSets = listOf(
                ExerciseHistorySet(1, reps = 10, weight = 130.0, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(2, reps = 9, weight = 130.0, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(3, reps = null, weight = 130.0, isRepPr = false, isWeightPr = false, isVolumePr = false),
            ),
            hasPersonalRecord = false,
        ),
        // #6 (Page 2): Maintained uniform fractional weight -> "137.5 lb", "10 / 10 / 9", Maintained ("=")
        ExerciseHistoryEntry(
            completedAtUtc = "2026-11-09T18:10:00Z",
            workoutTitle = "Upper Hypertrophy",
            targetReps = "8-10",
            estimatedOneRepMax = 183.0,
            totalVolume = 3987.5,
            bestWeight = 137.5,
            lastSetRepsInReserve = 2,
            lastSetRpe = 8.0,
            workingSets = listOf(
                ExerciseHistorySet(1, reps = 10, weight = 137.5, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(2, reps = 10, weight = 137.5, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(3, reps = 9, weight = 137.5, isRepPr = false, isWeightPr = false, isVolumePr = false),
            ),
            hasPersonalRecord = false,
        ),
        // #5 (Page 2): Rep progression at same fractional weight -> "137.5 lb", RepsUp (+3 reps)
        ExerciseHistoryEntry(
            completedAtUtc = "2026-11-03T17:20:00Z",
            workoutTitle = "Upper Volume Builder",
            targetReps = "8-10",
            estimatedOneRepMax = 183.0,
            totalVolume = 3987.5,
            bestWeight = 137.5,
            lastSetRepsInReserve = 2,
            lastSetRpe = 8.0,
            workingSets = listOf(
                ExerciseHistorySet(1, reps = 10, weight = 137.5, isRepPr = true, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(2, reps = 10, weight = 137.5, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(3, reps = 9, weight = 137.5, isRepPr = false, isWeightPr = false, isVolumePr = false),
            ),
            hasPersonalRecord = false,
        ),
        // #4 (Page 2, top row): Fractional weight jump PR -> "137.5 lb", WeightUp (+2.5 lb), PR
        ExerciseHistoryEntry(
            completedAtUtc = "2026-10-28T17:00:00Z",
            workoutTitle = "Micro-Load Progression",
            targetReps = "8-10",
            estimatedOneRepMax = 179.0,
            totalVolume = 3575.0,
            bestWeight = 137.5,
            lastSetRepsInReserve = 2,
            lastSetRpe = 8.5,
            workingSets = listOf(
                ExerciseHistorySet(1, reps = 9, weight = 137.5, isRepPr = false, isWeightPr = true, isVolumePr = false),
                ExerciseHistorySet(2, reps = 9, weight = 137.5, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(3, reps = 8, weight = 137.5, isRepPr = false, isWeightPr = false, isVolumePr = false),
            ),
            hasPersonalRecord = true,
        ),
        // #3 (Page 1): Uniform weighted -> "135 lb", WeightUp (+110 lb), PR
        ExerciseHistoryEntry(
            completedAtUtc = "2026-01-10T16:00:00Z",
            workoutTitle = "Winter Strength Block",
            targetReps = "8-10",
            estimatedOneRepMax = 171.0,
            totalVolume = 3240.0,
            bestWeight = 135.0,
            lastSetRepsInReserve = 2,
            lastSetRpe = 8.0,
            workingSets = listOf(
                ExerciseHistorySet(1, reps = 8, weight = 135.0, isRepPr = false, isWeightPr = true, isVolumePr = false),
                ExerciseHistorySet(2, reps = 8, weight = 135.0, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(3, reps = 8, weight = 135.0, isRepPr = false, isWeightPr = false, isVolumePr = false),
            ),
            hasPersonalRecord = true,
        ),
        // #2 (Page 1, 2025): Mixed BW + weighted -> "BW–25 lb", per-set "BW / 25 / 25 lb", WeightUp (+25 lb), PR
        ExerciseHistoryEntry(
            completedAtUtc = "2025-12-29T15:30:00Z",
            workoutTitle = "Loaded Warm-In",
            targetReps = "8-10",
            estimatedOneRepMax = 33.0,
            totalVolume = 450.0,
            bestWeight = 25.0,
            lastSetRepsInReserve = 3,
            lastSetRpe = 7.5,
            workingSets = listOf(
                ExerciseHistorySet(1, reps = 10, weight = 0.0, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(2, reps = 10, weight = 25.0, isRepPr = false, isWeightPr = true, isVolumePr = false),
                ExerciseHistorySet(3, reps = 8, weight = 25.0, isRepPr = false, isWeightPr = false, isVolumePr = false),
            ),
            hasPersonalRecord = true,
        ),
        // #1 (Page 1, oldest, 2025): Bodyweight baseline -> "BW", Baseline (null delta)
        ExerciseHistoryEntry(
            completedAtUtc = "2025-12-18T15:00:00Z",
            workoutTitle = "Baseline Technique Session",
            targetReps = "10-12",
            estimatedOneRepMax = 0.0,
            totalVolume = 0.0,
            bestWeight = 0.0,
            lastSetRepsInReserve = 3,
            lastSetRpe = 7.0,
            workingSets = listOf(
                ExerciseHistorySet(1, reps = 12, weight = null, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(2, reps = 12, weight = null, isRepPr = false, isWeightPr = false, isVolumePr = false),
                ExerciseHistorySet(3, reps = 10, weight = null, isRepPr = false, isWeightPr = false, isVolumePr = false),
            ),
            hasPersonalRecord = false,
        ),
    )

    return ExerciseHistoryDetail(
        exerciseId = exercise.id,
        exerciseName = exercise.name,
        entries = entries,
        isPrOnlyFilterEnabled = false,
        totalEntries = entries.size,
        prEntryCount = entries.count { it.hasPersonalRecord },
    )
}
