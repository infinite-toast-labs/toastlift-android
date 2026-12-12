package dev.toastlabs.toastlift.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.toastlabs.toastlift.data.ActiveExerciseTargetRationale
import dev.toastlabs.toastlift.data.CompletionReceiptOverloadLedgerSnapshot
import dev.toastlabs.toastlift.data.DiagnosticSeverity
import dev.toastlabs.toastlift.data.DualLaneHarmonySummary
import dev.toastlabs.toastlift.data.ExerciseIntensityCategory
import dev.toastlabs.toastlift.data.ExerciseIntensityFilter
import dev.toastlabs.toastlift.data.ExerciseMicroSparkline
import dev.toastlabs.toastlift.data.ExerciseTrendPresentation
import dev.toastlabs.toastlift.data.ExerciseTrendSessionPoint
import dev.toastlabs.toastlift.data.HorizonVerdictItem
import dev.toastlabs.toastlift.data.LoadRungCaliper
import dev.toastlabs.toastlift.data.NormalizedLanePoint
import dev.toastlabs.toastlift.data.OverloadDiagnosticCallout
import dev.toastlabs.toastlift.data.OverloadHorizon
import dev.toastlabs.toastlift.data.OverloadLedgerAxis
import dev.toastlabs.toastlift.data.OverloadTrendDirection
import dev.toastlabs.toastlift.data.RungCaliperMode
import dev.toastlabs.toastlift.data.StrengthClusterDeltaRow
import dev.toastlabs.toastlift.data.StrengthHorizonPoint
import dev.toastlabs.toastlift.data.StrengthHorizonSummary
import dev.toastlabs.toastlift.data.TargetRationaleTone
import dev.toastlabs.toastlift.data.TrendMetricLens
import dev.toastlabs.toastlift.data.computeHorizonWindowPoints
import dev.toastlabs.toastlift.data.formatCleanDecimal
import dev.toastlabs.toastlift.data.formatRestMmSs
import dev.toastlabs.toastlift.data.formatSignedPercent
import dev.toastlabs.toastlift.data.metricValueForPoint
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

// ══════════════════════════════════════════════════════════════════════════════
// SLICE A — Exercise-Level Trend Card (Inside ExerciseHistorySheet)
// ══════════════════════════════════════════════════════════════════════════════

@Composable
internal fun ExerciseTrendHeaderCard(
    presentation: ExerciseTrendPresentation,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current
    val uiColors = LocalUiColors.current

    val defaultHorizon = remember(presentation.exerciseId, presentation.intensityFilter, presentation.verdictsByHorizon) {
        listOf(
            OverloadHorizon.THREE_MONTHS,
            OverloadHorizon.ONE_MONTH,
            OverloadHorizon.ONE_WEEK,
            OverloadHorizon.SIX_MONTHS,
        ).firstOrNull { presentation.verdictsByHorizon[it]?.hasSufficientSpan == true }
            ?: OverloadHorizon.ONE_MONTH
    }
    var selectedHorizon by remember(presentation.exerciseId, presentation.intensityFilter) {
        mutableStateOf(defaultHorizon)
    }
    var selectedLens by remember(presentation.exerciseId) {
        mutableStateOf(TrendMetricLens.STRENGTH)
    }
    var isExpanded by remember(presentation.exerciseId) { mutableStateOf(true) }

    val activeVerdict = presentation.verdictsByHorizon[selectedHorizon]
    val showDualLane = presentation.intensityFilter == ExerciseIntensityFilter.ALL &&
        presentation.dualLaneHarmony != null

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f),
        border = BorderStroke(1.dp, uiColors.chromeBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // #1 Horizon Verdict Strip — 1W · 1M · 3M · 6M with live rolling % inside each cell
            HorizonVerdictStrip(
                verdictsByHorizon = presentation.verdictsByHorizon,
                selectedHorizon = selectedHorizon,
                onSelectHorizon = { selectedHorizon = it },
            )

            // Compact collapsible header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { isExpanded = !isExpanded }
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val headlineText = buildVerdictHeadline(
                        verdict = activeVerdict,
                        presentation = presentation,
                        selectedHorizon = selectedHorizon,
                    )
                    val headlineColor = when {
                        activeVerdict?.percentDelta == null -> MaterialTheme.colorScheme.onSurface
                        activeVerdict.percentDelta >= 1.0 -> statusColors.surge
                        activeVerdict.percentDelta <= -1.0 -> statusColors.ember
                        else -> MaterialTheme.colorScheme.onSurface
                    }
                    Text(
                        text = headlineText,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFamily),
                        fontWeight = FontWeight.Bold,
                        color = headlineColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (showDualLane) {
                            "Normalized Heavy vs High Rep lanes"
                        } else if (presentation.isSparseLane) {
                            "Rolling trend unlocks at ${presentation.requiredLaneSessions} sessions"
                        } else {
                            "Rolling 3-session baseline · ${selectedLens.label}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (isExpanded) "Collapse trend chart" else "Expand trend chart",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    when {
                        // #9 Sparse-Data Grace Card
                        presentation.isSparseLane -> {
                            SparseDataGraceCard(
                                loggedSessions = presentation.loggedLaneSessions,
                                requiredSessions = presentation.requiredLaneSessions,
                                laneLabel = intensityFilterDisplayLabel(presentation.intensityFilter),
                            )
                        }
                        // #3 Twin-Track ALL-Lane Harmony View
                        showDualLane && presentation.dualLaneHarmony != null -> {
                            DualLaneHarmonyCanvasBlock(
                                harmony = presentation.dualLaneHarmony,
                            )
                        }
                        // #2 Effort-Honest Single-Line Chart + 4 Single-Row Metric Lenses
                        else -> {
                            EffortHonestTrendChartBlock(
                                presentation = presentation,
                                selectedHorizon = selectedHorizon,
                                selectedLens = selectedLens,
                                baselineValue = if (selectedLens == TrendMetricLens.STRENGTH) {
                                    activeVerdict?.baselineValue
                                } else {
                                    null
                                },
                                onSelectLens = { selectedLens = it },
                            )
                        }
                    }

                    // #4 Two-State Rung Caliper (for Δw/w > 8% light loads)
                    presentation.rungCaliper?.let { caliper ->
                        LoadRungCaliperBlock(caliper = caliper)
                    }

                    // #10 Silent-Until-Triggered Confounder Diagnostics
                    if (presentation.diagnostics.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            presentation.diagnostics.forEach { diagnostic ->
                                OverloadDiagnosticChip(diagnostic = diagnostic)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HorizonVerdictStrip(
    verdictsByHorizon: Map<OverloadHorizon, HorizonVerdictItem>,
    selectedHorizon: OverloadHorizon,
    onSelectHorizon: (OverloadHorizon) -> Unit,
) {
    val statusColors = LocalStatusColors.current
    val uiColors = LocalUiColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        OverloadHorizon.entries.forEach { horizon ->
            val verdict = verdictsByHorizon[horizon]
            val selected = horizon == selectedHorizon
            val pct = verdict?.percentDelta
            val valueColor = when {
                pct == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                pct >= 1.0 -> statusColors.surge
                pct <= -1.0 -> statusColors.ember
                else -> MaterialTheme.colorScheme.onSurface
            }
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onSelectHorizon(horizon) }
                    .semantics { role = Role.Tab },
                shape = RoundedCornerShape(10.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                } else {
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                    } else {
                        uiColors.chromeBorder.copy(alpha = 0.7f)
                    },
                ),
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = horizon.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                    Text(
                        text = pct?.let(::formatSignedPercent) ?: "—",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFamily,
                            fontSize = 11.sp,
                        ),
                        fontWeight = FontWeight.SemiBold,
                        color = valueColor,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SparseDataGraceCard(
    loggedSessions: Int,
    requiredSessions: Int,
    laneLabel: String,
) {
    val uiColors = LocalUiColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, uiColors.chromeBorder.copy(alpha = 0.6f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "$loggedSessions of $requiredSessions $laneLabel sessions logged",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFamily),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(requiredSessions) { idx ->
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx < loggedSessions) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        uiColors.progressTrack
                                    },
                                ),
                        )
                    }
                }
            }
            Text(
                text = if (loggedSessions == requiredSessions - 1) {
                    "Trend curve and rolling baselines unlock on your next $laneLabel session."
                } else {
                    "Log ${requiredSessions - loggedSessions} more $laneLabel session${if (requiredSessions - loggedSessions == 1) "" else "s"} to unlock rolling trend analytics."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EffortHonestTrendChartBlock(
    presentation: ExerciseTrendPresentation,
    selectedHorizon: OverloadHorizon,
    selectedLens: TrendMetricLens,
    baselineValue: Double?,
    onSelectLens: (TrendMetricLens) -> Unit,
) {
    val statusColors = LocalStatusColors.current
    val uiColors = LocalUiColors.current
    val haptic = LocalHapticFeedback.current

    val windowPoints = remember(presentation.activePoints, selectedHorizon) {
        computeHorizonWindowPoints(presentation.activePoints, selectedHorizon)
    }
    val plottedPoints = remember(windowPoints, selectedLens, presentation.hasWeightedData) {
        windowPoints.mapNotNull { point ->
            val rawVal = metricValueForPoint(point, selectedLens, presentation.hasWeightedData, smoothed = false)
            val smoothVal = metricValueForPoint(point, selectedLens, presentation.hasWeightedData, smoothed = true)
            val primaryVal = smoothVal ?: rawVal
            if (primaryVal != null && primaryVal > 0.0) {
                Triple(point, primaryVal, rawVal ?: primaryVal)
            } else {
                null
            }
        }
    }

    var selectedIndex by remember(plottedPoints) {
        mutableIntStateOf((plottedPoints.lastIndex).coerceAtLeast(0))
    }
    var pinnedBaselineIndex by remember(plottedPoints) { mutableStateOf<Int?>(null) }

    val selectedEntry = plottedPoints.getOrNull(selectedIndex)
    val pinnedEntry = pinnedBaselineIndex?.let { plottedPoints.getOrNull(it) }
    val effectiveBaseline = pinnedEntry?.second
        ?: baselineValue
        ?: plottedPoints.firstOrNull()?.second

    fun selectNearest(index: Int) {
        val clamped = index.coerceIn(0, plottedPoints.lastIndex.coerceAtLeast(0))
        if (clamped != selectedIndex) {
            selectedIndex = clamped
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (plottedPoints.size < 2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (selectedLens == TrendMetricLens.DENSITY) {
                        "Rest-density trend appears once multi-set timestamps are logged."
                    } else {
                        "Need at least 2 sessions with ${selectedLens.label.lowercase()} data."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        } else {
            // Pinned top scrub readout (TokenBalanceChart style — never under thumb)
            selectedEntry?.let { (point, smoothedVal, _) ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val rirSuffix = point.lastSetRir?.let { " · RIR $it" }.orEmpty()
                        Text(
                            text = "${point.dateLabel} · ${point.workingSetsSummary}$rirSuffix",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val detailLine = buildScrubMetricReadout(
                            point = point,
                            lens = selectedLens,
                            hasWeighted = presentation.hasWeightedData,
                            unitLabel = presentation.unitLabel,
                            pinnedEntry = pinnedEntry,
                            currentValue = smoothedVal,
                        )
                        Text(
                            text = detailLine,
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    val isPinnedHere = pinnedBaselineIndex == selectedIndex
                    val pinLabel = when {
                        isPinnedHere -> "Unpin"
                        pinnedBaselineIndex != null -> "Clear pin"
                        else -> "Pin base"
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                pinnedBaselineIndex = if (pinnedBaselineIndex != null) null else selectedIndex
                            },
                        shape = RoundedCornerShape(999.dp),
                        color = if (pinnedBaselineIndex != null) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (pinnedBaselineIndex != null) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                uiColors.chromeBorder
                            },
                        ),
                    ) {
                        Text(
                            text = pinLabel,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (pinnedBaselineIndex != null) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                }
            }

            // 148dp Bespoke Compose Canvas with horizontal drag & tap scrub
            val isDark = LocalToastLiftIsDarkTheme.current
            val primaryLineColor = if (effectiveBaseline != null && plottedPoints.last().second < effectiveBaseline * 0.99) {
                statusColors.ember
            } else {
                statusColors.surge
            }
            val surfaceBg = MaterialTheme.colorScheme.surface
            val outlineColor = uiColors.chromeDivider
            val selectedCrosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.42f)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                surfaceBg.copy(alpha = if (isDark) 0.34f else 0.9f),
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
                            ),
                        ),
                    )
                    .pointerInput(plottedPoints) {
                        detectTapGestures { offset ->
                            val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val idx = (frac * (plottedPoints.lastIndex)).roundToInt()
                            selectNearest(idx)
                        }
                    }
                    .pointerInput(plottedPoints) {
                        detectHorizontalDragGestures { change, _ ->
                            val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val idx = (frac * (plottedPoints.lastIndex)).roundToInt()
                            selectNearest(idx)
                        }
                    },
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp, vertical = 14.dp),
                ) {
                    val values = plottedPoints.map { it.second }
                    val rawValues = plottedPoints.map { it.third }
                    val allVals = buildList {
                        addAll(values)
                        addAll(rawValues)
                        effectiveBaseline?.let(::add)
                    }
                    val minVal = allVals.minOrNull() ?: 0.0
                    val maxVal = allVals.maxOrNull() ?: 1.0
                    val paddingSpan = max((maxVal - minVal) * 0.16, maxVal * 0.03).coerceAtLeast(1.0)
                    val yMin = (minVal - paddingSpan).coerceAtLeast(0.0)
                    val yMax = maxVal + paddingSpan
                    val ySpan = (yMax - yMin).coerceAtLeast(1.0)

                    fun xFor(idx: Int): Float =
                        if (plottedPoints.size <= 1) size.width / 2f
                        else (idx.toFloat() / plottedPoints.lastIndex.toFloat()) * size.width

                    fun yFor(value: Double): Float {
                        val norm = ((value - yMin) / ySpan).toFloat().coerceIn(0f, 1f)
                        return size.height * (1f - norm)
                    }

                    // Snapped horizontal baseline hairline
                    val baselineY = effectiveBaseline?.let(::yFor)
                    if (baselineY != null) {
                        drawLine(
                            color = outlineColor.copy(alpha = 0.85f),
                            start = Offset(0f, baselineY),
                            end = Offset(size.width, baselineY),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                        )
                    }

                    // Build smooth curve path
                    val coords = plottedPoints.mapIndexed { idx, (_, smoothVal, _) ->
                        Offset(xFor(idx), yFor(smoothVal))
                    }
                    val curvePath = buildSmoothCurvePath(coords)

                    // Subtle low-opacity gradient fill toward baseline (or bottom)
                    val fillAnchorY = baselineY ?: size.height
                    val fillPath = Path().apply {
                        addPath(curvePath)
                        lineTo(coords.last().x, fillAnchorY)
                        lineTo(coords.first().x, fillAnchorY)
                        close()
                    }
                    drawPath(
                        path = fillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                primaryLineColor.copy(alpha = 0.16f),
                                primaryLineColor.copy(alpha = 0.01f),
                            ),
                            startY = 0f,
                            endY = size.height,
                        ),
                    )

                    // Primary smoothed curve
                    drawPath(
                        path = curvePath,
                        color = primaryLineColor,
                        style = Stroke(
                            width = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        ),
                    )

                    // Selected vertical hairline
                    val selIdx = selectedIndex.coerceIn(0, coords.lastIndex)
                    val selCoord = coords[selIdx]
                    drawLine(
                        color = selectedCrosshairColor,
                        start = Offset(selCoord.x, 0f),
                        end = Offset(selCoord.x, size.height),
                        strokeWidth = 1.dp.toPx(),
                    )

                    // Session dots tinted by ToastLift RIR palette
                    plottedPoints.forEachIndexed { idx, (point, _, rawVal) ->
                        val dotCenter = Offset(
                            xFor(idx),
                            yFor(if (selectedLens == TrendMetricLens.STRENGTH) rawVal else point.let { values[idx] }),
                        )
                        val dotColor = rirDotColor(
                            rir = point.lastSetRir,
                            uiColors = uiColors,
                            statusColors = statusColors,
                            fallback = primaryLineColor,
                        )
                        val isSelected = idx == selIdx
                        val isPinned = idx == pinnedBaselineIndex
                        if (isSelected || isPinned) {
                            drawCircle(
                                color = dotColor.copy(alpha = 0.28f),
                                radius = 7.dp.toPx(),
                                center = dotCenter,
                            )
                        }
                        drawCircle(
                            color = dotColor,
                            radius = if (isSelected) 4.dp.toPx() else 2.8.dp.toPx(),
                            center = dotCenter,
                        )
                    }
                }
            }
        }

        // Single-row 4-pill lens bar (never dual-axis spaghetti, never wraps)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            TrendMetricLens.entries.forEach { lens ->
                val selected = lens == selectedLens
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onSelectLens(lens) }
                        .semantics { role = Role.Tab },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                    } else {
                        MaterialTheme.colorScheme.surface.copy(alpha = 0.52f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        } else {
                            uiColors.chromeBorder.copy(alpha = 0.65f)
                        },
                    ),
                ) {
                    Text(
                        text = lens.label,
                        modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun DualLaneHarmonyCanvasBlock(
    harmony: DualLaneHarmonySummary,
) {
    val statusColors = LocalStatusColors.current
    val uiColors = LocalUiColors.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 2-column delta readout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            LaneDeltaChip(
                label = "HEAVY",
                deltaPercent = harmony.heavyDeltaPercent,
                accent = statusColors.momentum,
                modifier = Modifier.weight(1f),
            )
            LaneDeltaChip(
                label = "HIGH REP",
                deltaPercent = harmony.highRepsDeltaPercent,
                accent = statusColors.surge,
                modifier = Modifier.weight(1f),
            )
        }

        // Stacked normalized twin tracks (0% hairline reference on each, zero Y-axis squashing)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.56f),
            border = BorderStroke(1.dp, uiColors.chromeBorder.copy(alpha = 0.65f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NormalizedLaneTrackRow(
                    label = "HEAVY",
                    points = harmony.heavyPoints,
                    accent = statusColors.momentum,
                )
                HorizontalDivider(color = uiColors.chromeDivider.copy(alpha = 0.55f))
                NormalizedLaneTrackRow(
                    label = "HIGH REP",
                    points = harmony.highRepsPoints,
                    accent = statusColors.surge,
                )
            }
        }

        harmony.ratioInterpretation?.let { interpretation ->
            Text(
                text = interpretation,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LaneDeltaChip(
    label: String,
    deltaPercent: Double?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    val uiColors = LocalUiColors.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.6f),
        border = BorderStroke(1.dp, uiColors.chromeBorder.copy(alpha = 0.7f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(accent),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = deltaPercent?.let(::formatSignedPercent) ?: "—",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily),
                fontWeight = FontWeight.Bold,
                color = accent,
            )
        }
    }
}

@Composable
private fun NormalizedLaneTrackRow(
    label: String,
    points: List<NormalizedLanePoint>,
    accent: Color,
) {
    val outlineColor = LocalUiColors.current.chromeDivider
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text = label,
            modifier = Modifier.width(62.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
            fontWeight = FontWeight.SemiBold,
            color = accent,
        )
        if (points.size < 2) {
            Text(
                text = "${points.size} session logged",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(vertical = 4.dp),
            ) {
                val vals = points.map { it.percentFromBaseline } + 0.0
                val minV = vals.minOrNull() ?: -5.0
                val maxV = vals.maxOrNull() ?: 5.0
                val span = max(maxV - minV, 4.0)
                val pad = span * 0.15
                val yMin = minV - pad
                val yMax = maxV + pad
                val ySpan = (yMax - yMin).coerceAtLeast(1.0)

                fun yFor(v: Double): Float {
                    val norm = ((v - yMin) / ySpan).toFloat().coerceIn(0f, 1f)
                    return size.height * (1f - norm)
                }

                // 0% baseline hairline
                val zeroY = yFor(0.0)
                drawLine(
                    color = outlineColor.copy(alpha = 0.75f),
                    start = Offset(0f, zeroY),
                    end = Offset(size.width, zeroY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                )

                val coords = points.mapIndexed { i, p ->
                    val x = (i.toFloat() / points.lastIndex.toFloat()) * size.width
                    Offset(x, yFor(p.percentFromBaseline))
                }
                val path = buildSmoothCurvePath(coords)
                drawPath(
                    path = path,
                    color = accent,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawCircle(
                    color = accent.copy(alpha = 0.25f),
                    radius = 5.5.dp.toPx(),
                    center = coords.last(),
                )
                drawCircle(
                    color = accent,
                    radius = 3.dp.toPx(),
                    center = coords.last(),
                )
            }
        }
    }
}

@Composable
private fun LoadRungCaliperBlock(
    caliper: LoadRungCaliper,
) {
    val statusColors = LocalStatusColors.current
    val uiColors = LocalUiColors.current
    val jumpPct = caliper.relativeJumpPercent.roundToInt()

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.62f),
        border = BorderStroke(1.dp, uiColors.chromeBorder.copy(alpha = 0.75f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (caliper.mode == RungCaliperMode.SET_MIGRATION) {
                        "LOAD MIGRATION · +$jumpPct% STEP"
                    } else {
                        "RUNG CALIPER · +$jumpPct% STEP"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                    fontWeight = FontWeight.Bold,
                    color = statusColors.momentum,
                )
                Text(
                    text = if (caliper.mode == RungCaliperMode.SET_MIGRATION) {
                        "${caliper.graduatedSetCount}/${caliper.totalSetCount} sets @ ${formatCleanDecimal(caliper.nextWeight)} ${caliper.unitLabel}"
                    } else if (caliper.relativeJumpPercent > dev.toastlabs.toastlift.data.MAX_AUTOMATIC_STEP * 100) {
                        "Manual step · ${caliper.unlockReps} rep goal"
                    } else {
                        "Unlocks ${formatCleanDecimal(caliper.nextWeight)} ${caliper.unitLabel} @ ${caliper.unlockReps} reps"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (caliper.mode == RungCaliperMode.SET_MIGRATION) {
                // Dynamic Double Progression working-set blocks: [25] [20] [20]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    caliper.setBlocks.forEach { block ->
                        Surface(
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(8.dp),
                            color = if (block.isGraduated) {
                                statusColors.surge.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (block.isGraduated) {
                                    statusColors.surge.copy(alpha = 0.65f)
                                } else {
                                    uiColors.chromeBorder
                                },
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "${formatCleanDecimal(block.weight)} ${caliper.unitLabel}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily),
                                    fontWeight = FontWeight.Bold,
                                    color = if (block.isGraduated) {
                                        statusColors.surge
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                                Text(
                                    text = "×${block.reps}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            } else {
                // Rep-climb horizontal caliper rail: 20 lb [ 10 ━━━●── 16 ]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${formatCleanDecimal(caliper.currentWeight)} ${caliper.unitLabel}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${caliper.floorReps}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(14.dp),
                    ) {
                        val cy = size.height / 2f
                        drawLine(
                            color = uiColors.progressTrack,
                            start = Offset(0f, cy),
                            end = Offset(size.width, cy),
                            strokeWidth = 4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        val fillX = size.width * caliper.progressFraction.coerceIn(0f, 1f)
                        drawLine(
                            color = statusColors.momentum,
                            start = Offset(0f, cy),
                            end = Offset(fillX, cy),
                            strokeWidth = 4.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                        drawCircle(
                            color = statusColors.momentum,
                            radius = 5.5.dp.toPx(),
                            center = Offset(fillX.coerceIn(5.dp.toPx(), (size.width - 5.dp.toPx()).coerceAtLeast(5.dp.toPx())), cy),
                        )
                    }
                    Text(
                        text = "${caliper.currentBestReps}/${caliper.unlockReps}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                        fontWeight = FontWeight.Bold,
                        color = statusColors.momentum,
                    )
                }
            }
        }
    }
}

@Composable
private fun OverloadDiagnosticChip(
    diagnostic: OverloadDiagnosticCallout,
) {
    val statusColors = LocalStatusColors.current
    val uiColors = LocalUiColors.current
    val accent = when (diagnostic.severity) {
        DiagnosticSeverity.POSITIVE -> statusColors.surge
        DiagnosticSeverity.CAUTION -> statusColors.heat
        DiagnosticSeverity.NEUTRAL -> statusColors.amethyst
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 5.dp)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(accent),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = diagnostic.title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Text(
                    text = diagnostic.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// SLICE B — Macro Strength Horizon Card + Ambient Micro-Sparklines
// ══════════════════════════════════════════════════════════════════════════════

@Composable
internal fun ExerciseMicroSparklineCanvas(
    sparkline: ExerciseMicroSparkline,
    modifier: Modifier = Modifier,
    showPercentLabel: Boolean = false,
) {
    val statusColors = LocalStatusColors.current
    val strokeColor = when (sparkline.direction) {
        OverloadTrendDirection.UP -> statusColors.surge
        OverloadTrendDirection.DOWN -> statusColors.ember
        OverloadTrendDirection.FLAT -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Canvas(
            modifier = Modifier
                .width(40.dp)
                .height(16.dp),
        ) {
            val pts = sparkline.points
            if (pts.size < 2) return@Canvas
            val minV = pts.minOrNull() ?: 0.0
            val maxV = pts.maxOrNull() ?: 1.0
            val span = max(maxV - minV, maxV * 0.04).coerceAtLeast(1.0)
            val coords = pts.mapIndexed { idx, value ->
                val x = (idx.toFloat() / pts.lastIndex.toFloat()) * (size.width - 4.dp.toPx()) + 1.dp.toPx()
                val norm = ((value - minV) / span).toFloat().coerceIn(0f, 1f)
                val y = (size.height - 3.dp.toPx()) * (1f - norm) + 1.5.dp.toPx()
                Offset(x, y)
            }
            val path = buildSmoothCurvePath(coords)
            drawPath(
                path = path,
                color = strokeColor,
                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawCircle(
                color = strokeColor,
                radius = 2.4.dp.toPx(),
                center = coords.last(),
            )
        }
        if (showPercentLabel) {
            sparkline.percentDelta?.let { pct ->
                Text(
                    text = formatSignedPercent(pct),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFamily,
                        fontSize = 11.sp,
                    ),
                    fontWeight = FontWeight.SemiBold,
                    color = strokeColor,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StrengthHorizonCard(
    summary: StrengthHorizonSummary,
    onOpenExerciseHistory: (Long, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current
    val uiColors = LocalUiColors.current
    val haptic = LocalHapticFeedback.current

    var selectedHorizon by remember(summary.defaultHorizon) { mutableStateOf(summary.defaultHorizon) }
    val windowData = summary.windows[selectedHorizon]
        ?: summary.windows[summary.defaultHorizon]
        ?: summary.windows.values.firstOrNull()
        ?: return
    var selectedCluster by remember { mutableStateOf<StrengthClusterDeltaRow?>(null) }

    val timeline = windowData.timeline
    var scrubbedIndex by remember(timeline) { mutableIntStateOf(timeline.lastIndex.coerceAtLeast(0)) }
    val scrubbedPoint = timeline.getOrNull(scrubbedIndex)

    val deltaColor = when {
        windowData.percentDelta >= 1.0 -> statusColors.surge
        windowData.percentDelta <= -1.0 -> statusColors.ember
        else -> MaterialTheme.colorScheme.onSurface
    }

    FeatureCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header + Horizon chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Strength Horizon",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Base-100 median index across ${windowData.activeAnchorCount} anchor lift${if (windowData.activeAnchorCount == 1) "" else "s"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Horizon pill row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OverloadHorizon.entries.forEach { horizon ->
                    val available = summary.windows.containsKey(horizon)
                    val selected = horizon == windowData.horizon
                    val hDelta = summary.windows[horizon]?.percentDelta
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = available) { selectedHorizon = horizon },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (available) 0.42f else 0.18f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.65f) else uiColors.chromeBorder,
                        ),
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = horizon.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = hDelta?.let(::formatSignedPercent) ?: "—",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily, fontSize = 10.sp),
                                color = when {
                                    hDelta == null -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                    hDelta >= 1.0 -> statusColors.surge
                                    hDelta <= -1.0 -> statusColors.ember
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                            )
                        }
                    }
                }
            }

            // Big Base-100 index + scrub readout
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    val displayedIndex = scrubbedPoint?.indexValue ?: windowData.currentIndex
                    val displayedPct = scrubbedPoint?.percentFromStart ?: windowData.percentDelta
                    Text(
                        text = String.format(java.util.Locale.US, "%.1f", displayedIndex),
                        style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFamily),
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    MiniTag(
                        text = "${formatSignedPercent(displayedPct)} vs ${windowData.horizon.label} start",
                        accent = deltaColor.copy(alpha = 0.18f),
                    )
                }
                scrubbedPoint?.let { point ->
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = point.dateLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily),
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${point.trackedAnchorCount} active anchors",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Base-100 scrubbable Canvas line chart
            if (timeline.size >= 2) {
                Base100IndexCanvas(
                    timeline = timeline,
                    selectedIndex = scrubbedIndex,
                    lineColor = deltaColor,
                    onSelectIndex = { nextIdx ->
                        if (nextIdx != scrubbedIndex) {
                            scrubbedIndex = nextIdx
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                    },
                )
            }

            // Diverging horizontal muscle/cluster % bars around 0% spine
            if (windowData.clusterRows.isNotEmpty()) {
                HorizontalDivider(color = uiColors.chromeDivider.copy(alpha = 0.65f))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Muscle Clusters (${windowData.horizon.label}) · Tap to inspect",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val maxAbsPct = windowData.clusterRows
                        .maxOfOrNull { abs(it.medianPercentDelta) }
                        ?.coerceAtLeast(5.0) ?: 10.0

                    windowData.clusterRows.forEach { row ->
                        DivergingClusterBarRow(
                            row = row,
                            maxAbsPercent = maxAbsPct,
                            onClick = { selectedCluster = row },
                        )
                    }
                }
            }
        }
    }

    selectedCluster?.let { cluster ->
        StrengthClusterDrilldownSheet(
            cluster = cluster,
            horizonLabel = windowData.horizon.label,
            onOpenExerciseHistory = { exerciseId, name ->
                selectedCluster = null
                onOpenExerciseHistory(exerciseId, name)
            },
            onDismiss = { selectedCluster = null },
        )
    }
}

@Composable
private fun Base100IndexCanvas(
    timeline: List<StrengthHorizonPoint>,
    selectedIndex: Int,
    lineColor: Color,
    onSelectIndex: (Int) -> Unit,
) {
    val uiColors = LocalUiColors.current
    val isDark = LocalToastLiftIsDarkTheme.current
    val crosshairColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (isDark) 0.34f else 0.55f),
            )
            .pointerInput(timeline) {
                detectTapGestures { offset ->
                    val frac = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSelectIndex((frac * timeline.lastIndex).roundToInt().coerceIn(0, timeline.lastIndex))
                }
            }
            .pointerInput(timeline) {
                detectHorizontalDragGestures { change, _ ->
                    val frac = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                    onSelectIndex((frac * timeline.lastIndex).roundToInt().coerceIn(0, timeline.lastIndex))
                }
            },
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 14.dp),
        ) {
            val vals = timeline.map { it.indexValue } + 100.0
            val minV = vals.minOrNull() ?: 95.0
            val maxV = vals.maxOrNull() ?: 105.0
            val span = max(maxV - minV, 4.0)
            val yMin = minV - span * 0.16
            val yMax = maxV + span * 0.16
            val ySpan = (yMax - yMin).coerceAtLeast(1.0)

            fun xFor(idx: Int): Float =
                if (timeline.size <= 1) size.width / 2f
                else (idx.toFloat() / timeline.lastIndex.toFloat()) * size.width

            fun yFor(v: Double): Float {
                val norm = ((v - yMin) / ySpan).toFloat().coerceIn(0f, 1f)
                return size.height * (1f - norm)
            }

            // Base 100.0 hairline
            val baseY = yFor(100.0)
            drawLine(
                color = uiColors.chromeDivider.copy(alpha = 0.85f),
                start = Offset(0f, baseY),
                end = Offset(size.width, baseY),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
            )

            val coords = timeline.mapIndexed { i, p -> Offset(xFor(i), yFor(p.indexValue)) }
            val curve = buildSmoothCurvePath(coords)
            val fill = Path().apply {
                addPath(curve)
                lineTo(coords.last().x, baseY)
                lineTo(coords.first().x, baseY)
                close()
            }
            drawPath(
                path = fill,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.16f), lineColor.copy(alpha = 0.01f)),
                ),
            )
            drawPath(
                path = curve,
                color = lineColor,
                style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )

            val selIdx = selectedIndex.coerceIn(0, coords.lastIndex)
            val sel = coords[selIdx]
            drawLine(
                color = crosshairColor,
                start = Offset(sel.x, 0f),
                end = Offset(sel.x, size.height),
                strokeWidth = 1.dp.toPx(),
            )
            drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 6.5.dp.toPx(), center = sel)
            drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = sel)
        }
    }
}

@Composable
private fun DivergingClusterBarRow(
    row: StrengthClusterDeltaRow,
    maxAbsPercent: Double,
    onClick: () -> Unit,
) {
    val statusColors = LocalStatusColors.current
    val uiColors = LocalUiColors.current
    val barColor = when {
        row.medianPercentDelta >= 1.0 -> statusColors.surge
        row.medianPercentDelta <= -1.0 -> statusColors.ember
        else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = row.label,
                modifier = Modifier.width(96.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            // Diverging bar anchored on a center 0% spine
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(14.dp),
            ) {
                val centerX = size.width * 0.36f
                val trackHeight = 6.dp.toPx()
                val topY = (size.height - trackHeight) / 2f
                drawRoundRect(
                    color = uiColors.progressTrack.copy(alpha = 0.55f),
                    topLeft = Offset(0f, topY),
                    size = Size(size.width, trackHeight),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                )
                // Center 0% spine
                drawLine(
                    color = uiColors.chromeBorder,
                    start = Offset(centerX, 0f),
                    end = Offset(centerX, size.height),
                    strokeWidth = 1.dp.toPx(),
                )
                val fraction = (abs(row.medianPercentDelta) / maxAbsPercent).toFloat().coerceIn(0.04f, 1f)
                if (row.medianPercentDelta >= 0.0) {
                    val barW = ((size.width - centerX) * fraction).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(centerX, topY),
                        size = Size(barW, trackHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                } else {
                    val barW = (centerX * fraction).coerceAtLeast(3.dp.toPx())
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(centerX - barW, topY),
                        size = Size(barW, trackHeight),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    )
                }
            }

            Text(
                text = formatSignedPercent(row.medianPercentDelta),
                modifier = Modifier.width(56.dp),
                textAlign = TextAlign.End,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily),
                fontWeight = FontWeight.Bold,
                color = barColor,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Inspect ${row.label} lifts",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(16.dp),
            )
        }

        val subPieces = buildList {
            row.heavyPercentDelta?.let { add("H ${formatSignedPercent(it)}") }
            row.highRepsPercentDelta?.let { add("HR ${formatSignedPercent(it)}") }
            row.stallWeeks?.let { add("${it}w flat") }
        }
        if (subPieces.isNotEmpty()) {
            Text(
                text = subPieces.joinToString(" · "),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily, fontSize = 10.sp),
                color = if (row.stallWeeks != null) {
                    statusColors.momentum
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StrengthClusterDrilldownSheet(
    cluster: StrengthClusterDeltaRow,
    horizonLabel: String,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val statusColors = LocalStatusColors.current
    val uiColors = LocalUiColors.current

    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = cluster.label,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = "Anchor lifts driving ${formatSignedPercent(cluster.medianPercentDelta)} ($horizonLabel)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            cluster.anchorLifts.forEach { lift ->
                val deltaColor = when (lift.direction) {
                    OverloadTrendDirection.UP -> statusColors.surge
                    OverloadTrendDirection.DOWN -> statusColors.ember
                    OverloadTrendDirection.FLAT -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenExerciseHistory(lift.exerciseId, lift.exerciseName) },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    border = BorderStroke(1.dp, uiColors.chromeBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = lift.exerciseName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${laneBadgeText(lift.intensityCategory)} · ${lift.latestValueLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        if (lift.sparklinePoints.size >= 2) {
                            ExerciseMicroSparklineCanvas(
                                sparkline = ExerciseMicroSparkline(
                                    exerciseId = lift.exerciseId,
                                    points = lift.sparklinePoints,
                                    percentDelta = lift.percentDelta,
                                    direction = lift.direction,
                                    lane = lift.intensityCategory,
                                ),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = formatSignedPercent(lift.percentDelta),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily),
                            fontWeight = FontWeight.Bold,
                            color = deltaColor,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// SLICE C — Live Glass-Box Target Rationale Pill + Post-Workout Overload Ledger
// ══════════════════════════════════════════════════════════════════════════════

@Composable
internal fun ActiveExerciseTargetRationalePill(
    rationale: ActiveExerciseTargetRationale,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current
    val uiColors = LocalUiColors.current
    var expanded by remember(rationale.collapsedHeadline) { mutableStateOf(false) }

    val accent = when (rationale.tone) {
        TargetRationaleTone.PROGRESS -> statusColors.surge
        TargetRationaleTone.RUNWAY -> statusColors.momentum
        TargetRationaleTone.HOLD -> statusColors.amethyst
        TargetRationaleTone.BASELINE -> MaterialTheme.colorScheme.primary
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable { expanded = !expanded },
        shape = RoundedCornerShape(12.dp),
        color = accent.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.34f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Text(
                        text = rationale.collapsedHeadline,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily),
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = if (expanded) "Hide engine derivation" else "Show engine derivation",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    HorizontalDivider(color = uiColors.chromeDivider.copy(alpha = 0.6f))
                    DerivationFactRow(label = "Last", value = rationale.lastSessionLine)
                    DerivationFactRow(label = "Why", value = rationale.ruleLine)
                    DerivationFactRow(label = "Mark", value = rationale.overloadMarkLine, accentValue = accent)
                }
            }
        }
    }
}

@Composable
private fun DerivationFactRow(
    label: String,
    value: String,
    accentValue: Color? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label.uppercase(),
            modifier = Modifier.width(38.dp),
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily, fontSize = 10.sp),
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = accentValue ?: MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f),
        )
    }
}

@Composable
internal fun CompletionReceiptOverloadLedgerCard(
    ledger: CompletionReceiptOverloadLedgerSnapshot,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current
    val uiColors = LocalUiColors.current

    CompactSectionCard(
        title = "Overload Ledger",
        subtitle = ledger.headline,
    ) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ledger.rows.forEachIndexed { index, row ->
                val badgeAccent = when (row.axis) {
                    OverloadLedgerAxis.LOAD -> statusColors.surge
                    OverloadLedgerAxis.REPS -> statusColors.momentum
                    OverloadLedgerAxis.CONTROL -> statusColors.amethyst
                    OverloadLedgerAxis.DENSITY -> statusColors.heat
                    OverloadLedgerAxis.HELD_CONTEXT -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = row.exerciseName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = laneBadgeText(row.intensityCategory),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFamily, fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = badgeAccent.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, badgeAccent.copy(alpha = 0.35f)),
                            ) {
                                Text(
                                    text = row.badgeLabel,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = badgeAccent,
                                )
                            }
                            Text(
                                text = row.deltaLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFamily),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    Text(
                        text = row.detailLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (index < ledger.rows.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(top = 6.dp),
                            color = uiColors.chromeDivider.copy(alpha = 0.5f),
                        )
                    }
                }
            }
        }
    }
}

// ── Shared Canvas & Formatting Helpers ───────────────────────────────────────

private fun buildSmoothCurvePath(coords: List<Offset>): Path {
    val path = Path()
    if (coords.isEmpty()) return path
    path.moveTo(coords.first().x, coords.first().y)
    if (coords.size == 1) return path
    if (coords.size == 2) {
        path.lineTo(coords[1].x, coords[1].y)
        return path
    }
    for (i in 0 until coords.lastIndex) {
        val p0 = coords[i]
        val p1 = coords[i + 1]
        val midX = (p0.x + p1.x) / 2f
        path.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
    }
    return path
}

private fun rirDotColor(
    rir: Int?,
    uiColors: UiColors,
    statusColors: StatusColors,
    fallback: Color,
): Color = when {
    rir == null -> fallback
    rir >= 3 -> uiColors.rirEasy
    rir == 2 -> statusColors.momentum
    rir == 1 -> uiColors.rirChallenge
    else -> uiColors.rirMax
}

private fun buildVerdictHeadline(
    verdict: HorizonVerdictItem?,
    presentation: ExerciseTrendPresentation,
    selectedHorizon: OverloadHorizon,
): String {
    if (presentation.isSparseLane) {
        return "${presentation.loggedLaneSessions}/${presentation.requiredLaneSessions} sessions logged"
    }
    val pct = verdict?.percentDelta
    val absDelta = verdict?.absoluteDelta
    if (pct == null || absDelta == null) {
        val latest = presentation.activePoints.lastOrNull()
        val latestVal = latest?.rirAdjustedTopE1Rm
        return if (latestVal != null) {
            "${formatCleanDecimal(latestVal)} ${presentation.unitLabel} e1RM · Building ${selectedHorizon.label} span"
        } else {
            "Building ${selectedHorizon.label} trend baseline"
        }
    }
    val deltaPrefix = if (absDelta > 0.05) "+" else ""
    val unitSuffix = if (presentation.hasWeightedData) "${presentation.unitLabel} e1RM" else "reps"
    return "${formatSignedPercent(pct)} ($deltaPrefix${formatCleanDecimal(absDelta)} $unitSuffix · ${selectedHorizon.label})"
}

private fun buildScrubMetricReadout(
    point: ExerciseTrendSessionPoint,
    lens: TrendMetricLens,
    hasWeighted: Boolean,
    unitLabel: String,
    pinnedEntry: Triple<ExerciseTrendSessionPoint, Double, Double>?,
    currentValue: Double,
): String {
    val pinDiffSuffix = pinnedEntry?.let { (pinPoint, pinVal, _) ->
        if (pinVal > 0.0 && pinPoint.occurredAtUtc != point.occurredAtUtc) {
            val pct = ((currentValue - pinVal) / pinVal) * 100.0
            " · vs ${pinPoint.dateLabel}: ${formatSignedPercent(pct)}"
        } else {
            " · pinned baseline"
        }
    }.orEmpty()

    val base = when (lens) {
        TrendMetricLens.STRENGTH -> if (hasWeighted) {
            val rawText = point.rawTopE1Rm?.let { "${formatCleanDecimal(it)}" } ?: "—"
            val adjText = point.rirAdjustedTopE1Rm?.let { "${formatCleanDecimal(it)}" } ?: "—"
            "Raw $rawText / Adj $adjText $unitLabel e1RM"
        } else {
            "${point.totalWorkingReps} working reps"
        }
        TrendMetricLens.TOP_LOAD -> if (hasWeighted && point.topWeight != null) {
            "Top load ${formatCleanDecimal(point.topWeight)} $unitLabel (${point.totalWorkingReps} reps)"
        } else {
            "Best set ${point.workingReps.maxOrNull() ?: 0} reps"
        }
        TrendMetricLens.VOLUME -> if (hasWeighted) {
            "Volume ${formatCleanDecimal(point.totalVolume)} $unitLabel · ${point.totalWorkingReps} reps"
        } else {
            "Total ${point.totalWorkingReps} working reps"
        }
        TrendMetricLens.DENSITY -> {
            val restLabel = point.medianRestSeconds?.let { "Rest ${formatRestMmSs(it)}" } ?: "Rest —"
            val densLabel = point.workDensityPerMin?.let { "${formatCleanDecimal(it)}/min" } ?: "—"
            "$restLabel · Density $densLabel"
        }
    }
    return base + pinDiffSuffix
}

private fun intensityFilterDisplayLabel(filter: ExerciseIntensityFilter): String = when (filter) {
    ExerciseIntensityFilter.ALL -> "lane"
    ExerciseIntensityFilter.HEAVY -> "Heavy"
    ExerciseIntensityFilter.HIGH_REPS -> "High Rep"
    ExerciseIntensityFilter.STANDARD -> "Standard"
}

private fun laneBadgeText(category: ExerciseIntensityCategory): String = when (category) {
    ExerciseIntensityCategory.HEAVY -> "HEAVY"
    ExerciseIntensityCategory.HIGH_REPS -> "HIGH REP"
    ExerciseIntensityCategory.STANDARD -> "STANDARD"
}
