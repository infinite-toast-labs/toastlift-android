package dev.toastlabs.toastlift.data

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class OverloadHorizon(val label: String, val days: Long) {
    ONE_WEEK("1W", 7L),
    ONE_MONTH("1M", 30L),
    THREE_MONTHS("3M", 90L),
    SIX_MONTHS("6M", 180L),
}

enum class TrendMetricLens(val label: String) {
    STRENGTH("Strength"),
    TOP_LOAD("Top Load"),
    VOLUME("Volume"),
    DENSITY("Density"),
}

enum class OverloadTrendDirection {
    UP,
    FLAT,
    DOWN,
}

data class ExerciseTrendSessionPoint(
    val occurredAtUtc: Instant,
    val dateLabel: String,
    val workoutTitle: String,
    val intensityCategory: ExerciseIntensityCategory,
    val rawTopE1Rm: Double?,
    val rirAdjustedTopE1Rm: Double?,
    val smoothedAdjustedE1Rm: Double?,
    val topWeight: Double?,
    val totalVolume: Double,
    val totalWorkingReps: Int,
    val repRetentionRatio: Double?,
    val medianRestSeconds: Double?,
    val workDensityPerMin: Double?,
    val lastSetRir: Int?,
    val workingSetsSummary: String,
    val workingWeights: List<Double>,
    val workingReps: List<Int>,
    val targetReps: String,
    val exerciseSortOrder: Int?,
)

data class HorizonVerdictItem(
    val horizon: OverloadHorizon,
    val percentDelta: Double?,
    val absoluteDelta: Double?,
    val baselineValue: Double?,
    val currentValue: Double?,
    val hasSufficientSpan: Boolean,
)

data class NormalizedLanePoint(
    val occurredAtUtc: Instant,
    val dateLabel: String,
    val percentFromBaseline: Double,
    val value: Double,
    val workingSetsSummary: String,
    val lastSetRir: Int?,
)

data class DualLaneHarmonySummary(
    val heavyPoints: List<NormalizedLanePoint>,
    val highRepsPoints: List<NormalizedLanePoint>,
    val heavyDeltaPercent: Double?,
    val highRepsDeltaPercent: Double?,
    val empiricalHighToHeavyRatio: Double?,
    val ratioInterpretation: String?,
)

enum class RungCaliperMode {
    REP_CLIMB,
    SET_MIGRATION,
}

data class RungSetBlock(
    val setNumber: Int,
    val weight: Double,
    val reps: Int,
    val isGraduated: Boolean,
)

data class LoadRungCaliper(
    val mode: RungCaliperMode,
    val currentWeight: Double,
    val nextWeight: Double,
    val increment: Double,
    val relativeJumpPercent: Double,
    val floorReps: Int,
    val currentBestReps: Int,
    val unlockReps: Int,
    val progressFraction: Float,
    val setBlocks: List<RungSetBlock> = emptyList(),
    val graduatedSetCount: Int = 0,
    val totalSetCount: Int = 0,
    val unitLabel: String = "lb",
)

enum class DiagnosticSeverity {
    POSITIVE,
    CAUTION,
    NEUTRAL,
}

data class OverloadDiagnosticCallout(
    val title: String,
    val detail: String,
    val severity: DiagnosticSeverity,
)

data class ExerciseTrendPresentation(
    val exerciseId: Long,
    val exerciseName: String,
    val intensityFilter: ExerciseIntensityFilter,
    val unitLabel: String,
    val activePoints: List<ExerciseTrendSessionPoint>,
    val verdictsByHorizon: Map<OverloadHorizon, HorizonVerdictItem>,
    val dualLaneHarmony: DualLaneHarmonySummary?,
    val rungCaliper: LoadRungCaliper?,
    val diagnostics: List<OverloadDiagnosticCallout>,
    val isSparseLane: Boolean,
    val loggedLaneSessions: Int,
    val requiredLaneSessions: Int = 3,
    val hasWeightedData: Boolean,
)

data class ExerciseMicroSparkline(
    val exerciseId: Long,
    val points: List<Double>,
    val percentDelta: Double?,
    val direction: OverloadTrendDirection,
    val lane: ExerciseIntensityCategory,
)

data class StrengthHorizonPoint(
    val occurredAtUtc: Instant,
    val dateLabel: String,
    val indexValue: Double,
    val percentFromStart: Double,
    val trackedAnchorCount: Int,
)

data class StrengthClusterAnchorLift(
    val exerciseId: Long,
    val exerciseName: String,
    val intensityCategory: ExerciseIntensityCategory,
    val percentDelta: Double,
    val latestValueLabel: String,
    val sparklinePoints: List<Double>,
    val direction: OverloadTrendDirection,
)

data class StrengthClusterDeltaRow(
    val clusterKey: String,
    val label: String,
    val medianPercentDelta: Double,
    val heavyPercentDelta: Double?,
    val highRepsPercentDelta: Double?,
    val stallWeeks: Int?,
    val anchorLifts: List<StrengthClusterAnchorLift>,
)

data class StrengthHorizonWindowData(
    val horizon: OverloadHorizon,
    val currentIndex: Double,
    val percentDelta: Double,
    val activeAnchorCount: Int,
    val timeline: List<StrengthHorizonPoint>,
    val clusterRows: List<StrengthClusterDeltaRow>,
)

data class StrengthHorizonSummary(
    val windows: Map<OverloadHorizon, StrengthHorizonWindowData>,
    val defaultHorizon: OverloadHorizon,
    val totalTrackedAnchors: Int,
)

enum class TargetRationaleTone {
    PROGRESS,
    RUNWAY,
    HOLD,
    BASELINE,
}

data class ActiveExerciseTargetRationale(
    val laneLabel: String,
    val collapsedHeadline: String,
    val lastSessionLine: String,
    val ruleLine: String,
    val overloadMarkLine: String,
    val tone: TargetRationaleTone,
)

enum class OverloadLedgerAxis {
    LOAD,
    REPS,
    CONTROL,
    DENSITY,
    HELD_CONTEXT,
}

data class CompletionReceiptOverloadRowSnapshot(
    val exerciseId: Long,
    val exerciseName: String,
    val intensityCategory: ExerciseIntensityCategory,
    val axis: OverloadLedgerAxis,
    val badgeLabel: String,
    val deltaLabel: String,
    val detailLabel: String,
)

data class CompletionReceiptOverloadLedgerSnapshot(
    val headline: String,
    val rows: List<CompletionReceiptOverloadRowSnapshot> = emptyList(),
)

private val TREND_DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

internal fun presentationWeightIncrement(
    equipment: String?,
    units: String = "imperial",
): Double {
    val config = GeneratorAlgorithmConfig.default()
    val increments = if (units.equals("metric", ignoreCase = true)) config.metricRounding else config.imperialRounding
    return increments[equipment.orEmpty()] ?: increments.getValue("default")
}

internal fun presentationUnitLabel(units: String?): String =
    if (units.equals("metric", ignoreCase = true)) "kg" else "lb"

internal fun buildExerciseTrendPresentation(
    exerciseId: Long,
    exerciseName: String,
    historySets: List<HistoricalExerciseSet>,
    intensityFilter: ExerciseIntensityFilter,
    equipment: String? = null,
    units: String = "imperial",
    nowUtc: Instant = Instant.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): ExerciseTrendPresentation {
    val unitLabel = presentationUnitLabel(units)
    val allSessions = buildSessionPoints(
        sets = historySets.filter { it.exerciseId == exerciseId && it.hasLoggedRepSignal() },
        unitLabel = unitLabel,
        zoneId = zoneId,
    )
    val activeSessions = when (intensityFilter) {
        ExerciseIntensityFilter.ALL -> allSessions
        ExerciseIntensityFilter.HEAVY -> allSessions.filter { it.intensityCategory == ExerciseIntensityCategory.HEAVY }
        ExerciseIntensityFilter.HIGH_REPS -> allSessions.filter { it.intensityCategory == ExerciseIntensityCategory.HIGH_REPS }
        ExerciseIntensityFilter.STANDARD -> allSessions.filter { it.intensityCategory == ExerciseIntensityCategory.STANDARD }
    }
    val smoothedActive = applyRollingSignalSmoothing(activeSessions)
    val hasWeightedData = smoothedActive.any { (it.topWeight ?: 0.0) > 0.0 }

    val verdicts = OverloadHorizon.entries.associateWith { horizon ->
        computeHorizonVerdict(
            points = smoothedActive,
            horizon = horizon,
            hasWeightedData = hasWeightedData,
            nowUtc = nowUtc,
        )
    }

    val dualLaneHarmony = if (intensityFilter == ExerciseIntensityFilter.ALL) {
        buildDualLaneHarmony(allSessions = allSessions)
    } else {
        null
    }

    val resolvedEquipment = equipment
        ?: historySets.firstOrNull { it.exerciseId == exerciseId && !it.equipment.isNullOrBlank() }?.equipment
    val increment = presentationWeightIncrement(resolvedEquipment, units)
    val rungCaliper = if (isCounterweight(exerciseName, resolvedEquipment)) null else buildLoadRungCaliper(
        points = smoothedActive,
        intensityFilter = intensityFilter,
        increment = increment,
        unitLabel = unitLabel,
    )

    val diagnostics = buildOverloadDiagnostics(
        points = smoothedActive,
        allExercisePoints = allSessions,
    )

    val isDualLaneReady = dualLaneHarmony != null &&
        (dualLaneHarmony.heavyPoints.size >= 2 || dualLaneHarmony.highRepsPoints.size >= 2)
    val isSparse = !isDualLaneReady && smoothedActive.size < 3

    return ExerciseTrendPresentation(
        exerciseId = exerciseId,
        exerciseName = exerciseName,
        intensityFilter = intensityFilter,
        unitLabel = unitLabel,
        activePoints = smoothedActive,
        verdictsByHorizon = verdicts,
        dualLaneHarmony = dualLaneHarmony,
        rungCaliper = rungCaliper,
        diagnostics = diagnostics,
        isSparseLane = isSparse,
        loggedLaneSessions = smoothedActive.size,
        requiredLaneSessions = 3,
        hasWeightedData = hasWeightedData,
    )
}

internal fun metricValueForPoint(
    point: ExerciseTrendSessionPoint,
    lens: TrendMetricLens,
    hasWeightedData: Boolean,
    smoothed: Boolean = false,
): Double? = when (lens) {
    TrendMetricLens.STRENGTH -> if (hasWeightedData) {
        if (smoothed) point.smoothedAdjustedE1Rm ?: point.rirAdjustedTopE1Rm else point.rirAdjustedTopE1Rm
    } else {
        point.totalWorkingReps.toDouble().takeIf { it > 0.0 }
    }
    TrendMetricLens.TOP_LOAD -> if (hasWeightedData) {
        point.topWeight?.takeIf { it > 0.0 }
    } else {
        point.workingReps.maxOrNull()?.toDouble()
    }
    TrendMetricLens.VOLUME -> if (hasWeightedData) {
        point.totalVolume.takeIf { it > 0.0 }
    } else {
        point.totalWorkingReps.toDouble().takeIf { it > 0.0 }
    }
    TrendMetricLens.DENSITY -> point.workDensityPerMin
        ?: point.medianRestSeconds?.takeIf { it > 0.0 }?.let { 60.0 / it * point.totalWorkingReps.coerceAtLeast(1) }
}

internal fun computeHorizonWindowPoints(
    points: List<ExerciseTrendSessionPoint>,
    horizon: OverloadHorizon,
    nowUtc: Instant = Instant.now(),
): List<ExerciseTrendSessionPoint> {
    if (points.isEmpty()) return emptyList()
    val anchorReference = maxOfInstant(nowUtc, points.last().occurredAtUtc)
    val cutoff = anchorReference.minus(Duration.ofDays(horizon.days))
    val inWindow = points.filter { !it.occurredAtUtc.isBefore(cutoff) }
    return if (inWindow.size >= 2) inWindow else points.takeLast(min(points.size, 6))
}

internal fun buildExerciseMicroSparklines(
    historySets: List<HistoricalExerciseSet>,
    zoneId: ZoneId = ZoneId.systemDefault(),
): Map<Long, ExerciseMicroSparkline> {
    val logged = historySets.filter { it.hasLoggedRepSignal() && !it.isAssisted }
    if (logged.isEmpty()) return emptyMap()
    return logged.groupBy { it.exerciseId }.mapNotNull { (exerciseId, sets) ->
        val sessions = buildSessionPoints(sets = sets, unitLabel = "lb", zoneId = zoneId)
        if (sessions.size < 3) return@mapNotNull null

        val primaryLane = sessions
            .groupBy { it.intensityCategory }
            .entries
            .filter { it.value.size >= 3 }
            .maxByOrNull { (_, laneSessions) ->
                laneSessions.last().occurredAtUtc.epochSecond
            }
            ?.key
            ?: sessions.last().intensityCategory

        val laneSessions = sessions.filter { it.intensityCategory == primaryLane }.let {
            if (it.size >= 3) it else sessions
        }
        val smoothed = applyRollingSignalSmoothing(laneSessions).takeLast(8)
        val hasWeighted = smoothed.any { (it.topWeight ?: 0.0) > 0.0 }
        val values = smoothed.mapNotNull { point ->
            metricValueForPoint(point, TrendMetricLens.STRENGTH, hasWeightedData = hasWeighted, smoothed = true)
        }
        if (values.size < 3) return@mapNotNull null

        val first = values.first()
        val last = values.last()
        val pct = if (first > 0.0) ((last - first) / first) * 100.0 else null
        val direction = when {
            pct == null -> OverloadTrendDirection.FLAT
            pct >= 1.5 -> OverloadTrendDirection.UP
            pct <= -1.5 -> OverloadTrendDirection.DOWN
            else -> OverloadTrendDirection.FLAT
        }
        exerciseId to ExerciseMicroSparkline(
            exerciseId = exerciseId,
            points = values,
            percentDelta = pct,
            direction = direction,
            lane = primaryLane,
        )
    }.toMap()
}

internal fun buildStrengthHorizonSummary(
    historySets: List<HistoricalExerciseSet>,
    units: String = "imperial",
    nowUtc: Instant = Instant.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): StrengthHorizonSummary? {
    val logged = historySets.filter { it.hasLoggedRepSignal() && !it.isAssisted }
    if (logged.isEmpty()) return null
    val unitLabel = presentationUnitLabel(units)

    data class AnchorTrack(
        val exerciseId: Long,
        val exerciseName: String,
        val intensityCategory: ExerciseIntensityCategory,
        val clusterKey: String,
        val clusterLabel: String,
        val points: List<ExerciseTrendSessionPoint>,
        val hasWeighted: Boolean,
    )

    val tracks = logged
        .groupBy { it.exerciseId to it.intensityCategory }
        .mapNotNull { (key, sets) ->
            val points = applyRollingSignalSmoothing(
                buildSessionPoints(sets = sets, unitLabel = unitLabel, zoneId = zoneId),
            )
            if (points.size < 2) return@mapNotNull null
            val sample = sets.first()
            val (clusterKey, clusterLabel) = resolveMuscleCluster(
                targetMuscleGroup = sample.targetMuscleGroup,
                primeMover = sample.primeMover,
            )
            AnchorTrack(
                exerciseId = key.first,
                exerciseName = sample.exerciseName,
                intensityCategory = key.second,
                clusterKey = clusterKey,
                clusterLabel = clusterLabel,
                points = points,
                hasWeighted = points.any { (it.topWeight ?: 0.0) > 0.0 },
            )
        }

    if (tracks.isEmpty()) return null

    val latestOverall = tracks.maxOf { it.points.last().occurredAtUtc }
    val referenceNow = maxOfInstant(nowUtc, latestOverall)

    val windows = buildMap {
        OverloadHorizon.entries.forEach { horizon ->
            val cutoff = referenceNow.minus(Duration.ofDays(horizon.days))

            data class ActiveAnchorEvaluation(
                val track: AnchorTrack,
                val baseline: Double,
                val current: Double,
                val percentDelta: Double,
                val datedPercents: List<Pair<Instant, Double>>,
                val windowPoints: List<ExerciseTrendSessionPoint>,
                val spanDays: Long,
            )

            val evaluations = tracks.mapNotNull { track ->
                val valueOf: (ExerciseTrendSessionPoint) -> Double? = { p ->
                    metricValueForPoint(p, TrendMetricLens.STRENGTH, track.hasWeighted, smoothed = true)
                }
                val validPoints = track.points.filter { valueOf(it) != null }
                if (validPoints.size < 2) return@mapNotNull null

                val inWindow = validPoints.filter { !it.occurredAtUtc.isBefore(cutoff) }
                if (inWindow.isEmpty()) return@mapNotNull null

                val preWindow = validPoints.filter { it.occurredAtUtc.isBefore(cutoff) }
                val baselinePoints = when {
                    preWindow.isNotEmpty() -> preWindow.takeLast(min(3, preWindow.size))
                    inWindow.size >= 2 -> inWindow.take(min(2, inWindow.size - 1))
                    else -> return@mapNotNull null
                }
                val baseline = baselinePoints.mapNotNull(valueOf).average().takeIf { it > 0.0 }
                    ?: return@mapNotNull null
                val latestRolling = valueOf(validPoints.last()) ?: return@mapNotNull null
                val pctDelta = ((latestRolling - baseline) / baseline) * 100.0
                val spanDays = Duration.between(
                    baselinePoints.last().occurredAtUtc,
                    validPoints.last().occurredAtUtc,
                ).toDays().coerceAtLeast(0L)

                val datedPercents = inWindow.mapNotNull inner@{ point ->
                    val v = valueOf(point) ?: return@inner null
                    point.occurredAtUtc to (((v - baseline) / baseline) * 100.0)
                }
                if (datedPercents.isEmpty()) return@mapNotNull null

                ActiveAnchorEvaluation(
                    track = track,
                    baseline = baseline,
                    current = latestRolling,
                    percentDelta = pctDelta,
                    datedPercents = datedPercents,
                    windowPoints = inWindow,
                    spanDays = spanDays,
                )
            }

            if (evaluations.isEmpty()) return@forEach

            val allEventInstants = evaluations
                .flatMap { eval -> eval.datedPercents.map { it.first } }
                .distinct()
                .sorted()

            val rawTimeline = allEventInstants.mapNotNull { instant ->
                val activePercents = evaluations.mapNotNull { eval ->
                    eval.datedPercents.lastOrNull { !it.first.isAfter(instant) }?.second
                }
                if (activePercents.isEmpty()) return@mapNotNull null
                val medPct = median(activePercents)
                StrengthHorizonPoint(
                    occurredAtUtc = instant,
                    dateLabel = instant.atZone(zoneId).format(TREND_DATE_FORMATTER),
                    indexValue = 100.0 + medPct,
                    percentFromStart = medPct,
                    trackedAnchorCount = activePercents.size,
                )
            }

            val timeline = buildList {
                val startInstant = rawTimeline.firstOrNull()?.occurredAtUtc ?: cutoff
                add(
                    StrengthHorizonPoint(
                        occurredAtUtc = cutoff.takeIf { it.isBefore(startInstant) } ?: startInstant,
                        dateLabel = (cutoff.takeIf { it.isBefore(startInstant) } ?: startInstant)
                            .atZone(zoneId)
                            .format(TREND_DATE_FORMATTER),
                        indexValue = 100.0,
                        percentFromStart = 0.0,
                        trackedAnchorCount = evaluations.size,
                    ),
                )
                addAll(rawTimeline)
            }

            val clusterRows = evaluations
                .groupBy { it.track.clusterKey to it.track.clusterLabel }
                .map { (cluster, clusterEvals) ->
                    val clusterMed = median(clusterEvals.map { it.percentDelta })
                    val heavyMed = clusterEvals
                        .filter { it.track.intensityCategory == ExerciseIntensityCategory.HEAVY }
                        .takeIf { it.isNotEmpty() }
                        ?.let { median(it.map { e -> e.percentDelta }) }
                    val highRepMed = clusterEvals
                        .filter { it.track.intensityCategory == ExerciseIntensityCategory.HIGH_REPS }
                        .takeIf { it.isNotEmpty() }
                        ?.let { median(it.map { e -> e.percentDelta }) }
                    val longestSpanDays = clusterEvals.maxOfOrNull { it.spanDays } ?: 0L
                    val stallWeeks = if (abs(clusterMed) < 1.5 && longestSpanDays >= 28L) {
                        (longestSpanDays / 7L).toInt().coerceAtLeast(4)
                    } else {
                        null
                    }
                    val anchors = clusterEvals
                        .sortedByDescending { it.track.points.size }
                        .take(5)
                        .map { eval ->
                            val spark = eval.track.points.takeLast(8).mapNotNull { p ->
                                metricValueForPoint(p, TrendMetricLens.STRENGTH, eval.track.hasWeighted, smoothed = true)
                            }
                            val latestPoint = eval.track.points.last()
                            val latestLabel = if (eval.track.hasWeighted && latestPoint.rirAdjustedTopE1Rm != null) {
                                "${formatCleanDecimal(latestPoint.rirAdjustedTopE1Rm)} $unitLabel e1RM"
                            } else {
                                "${latestPoint.totalWorkingReps} reps"
                            }
                            StrengthClusterAnchorLift(
                                exerciseId = eval.track.exerciseId,
                                exerciseName = eval.track.exerciseName,
                                intensityCategory = eval.track.intensityCategory,
                                percentDelta = eval.percentDelta,
                                latestValueLabel = latestLabel,
                                sparklinePoints = spark,
                                direction = when {
                                    eval.percentDelta >= 1.5 -> OverloadTrendDirection.UP
                                    eval.percentDelta <= -1.5 -> OverloadTrendDirection.DOWN
                                    else -> OverloadTrendDirection.FLAT
                                },
                            )
                        }
                    StrengthClusterDeltaRow(
                        clusterKey = cluster.first,
                        label = cluster.second,
                        medianPercentDelta = clusterMed,
                        heavyPercentDelta = heavyMed,
                        highRepsPercentDelta = highRepMed,
                        stallWeeks = stallWeeks,
                        anchorLifts = anchors,
                    )
                }
                .sortedByDescending { it.medianPercentDelta }

            val overallPercent = median(evaluations.map { it.percentDelta })
            put(
                horizon,
                StrengthHorizonWindowData(
                    horizon = horizon,
                    currentIndex = 100.0 + overallPercent,
                    percentDelta = overallPercent,
                    activeAnchorCount = evaluations.size,
                    timeline = timeline,
                    clusterRows = clusterRows,
                ),
            )
        }
    }

    if (windows.isEmpty()) return null
    val defaultHorizon = listOf(
        OverloadHorizon.THREE_MONTHS,
        OverloadHorizon.ONE_MONTH,
        OverloadHorizon.SIX_MONTHS,
        OverloadHorizon.ONE_WEEK,
    ).firstOrNull { windows.containsKey(it) } ?: windows.keys.first()

    return StrengthHorizonSummary(
        windows = windows,
        defaultHorizon = defaultHorizon,
        totalTrackedAnchors = tracks.size,
    )
}

internal fun buildActiveExerciseTargetRationale(
    exercise: SessionExercise,
    exerciseIndex: Int,
    allSessionExercises: List<SessionExercise>,
    historySets: List<HistoricalExerciseSet>,
    units: String = "imperial",
    goal: String? = null,
    zoneId: ZoneId = ZoneId.systemDefault(),
): ActiveExerciseTargetRationale {
    val unitLabel = presentationUnitLabel(units)
    val lane = exercise.intensityCategory
    val laneLabel = when (lane) {
        ExerciseIntensityCategory.HEAVY -> "HEAVY"
        ExerciseIntensityCategory.HIGH_REPS -> "HIGH REP"
        ExerciseIntensityCategory.STANDARD -> "STANDARD"
    }
    val intent = lane.toPrescriptionIntent()
    val targetRir = laneTargetRir(intent, goal)
    val increment = presentationWeightIncrement(exercise.equipment, units)

    val firstSet = exercise.sets.firstOrNull()
    val prescribedWeight = firstSet?.recommendedWeight?.toDoubleOrNull() ?: firstSet?.weight?.toDoubleOrNull()
    val prescribedReps = firstSet?.recommendedReps ?: firstSet?.reps?.toIntOrNull()
    val repRange = parseRepRangeSafe(firstSet?.targetReps.orEmpty())

    val exerciseHistory = historySets.filter { it.exerciseId == exercise.exerciseId && it.hasLoggedRepSignal() }
    val allPoints = buildSessionPoints(exerciseHistory, unitLabel, zoneId)
    val sameLanePoints = allPoints.filter { it.intensityCategory == lane }
    val latestSameLane = sameLanePoints.lastOrNull()
    val latestAny = allPoints.lastOrNull()

    val priorSynergistSets = allSessionExercises
        .take(exerciseIndex.coerceAtLeast(0))
        .filter { prior ->
            prior.targetMuscleGroup.equals(exercise.targetMuscleGroup, ignoreCase = true) ||
                prior.bodyRegion.equals(exercise.bodyRegion, ignoreCase = true)
        }
        .sumOf { it.sets.size }

    if (isCounterweight(exercise.name, exercise.equipment)) {
        val previous = latestSameLane?.workingWeights?.maxOrNull()
        val change = if (previous != null && prescribedWeight != null) previous - prescribedWeight else null
        val amount = prescribedWeight?.let { "${formatCleanDecimal(it)} $unitLabel assistance" } ?: "Set assistance"
        return ActiveExerciseTargetRationale(
            laneLabel, "$laneLabel · $amount",
            latestSameLane?.let { "Last assistance · ${it.workingSetsSummary}" } ?: "Establish your assistance setting.",
            "Log the counterweight. Less assistance means more resistance.",
            when {
                change == null -> "Choose a starting setting for the target reps."
                change > 0 -> "Use less assistance and restart at the lower rep target."
                change < 0 -> "Use more assistance to rebuild reps."
                else -> "Build reps at this assistance setting."
            },
            if (change != null && change > 0) TargetRationaleTone.PROGRESS else TargetRationaleTone.HOLD,
        )
    }
    if (latestSameLane == null) {
        val targetSnippet = buildTargetSnippet(prescribedWeight, prescribedReps, unitLabel)
        val lastLine = if (latestAny != null) {
            "No prior $laneLabel log yet (last ${latestAny.intensityCategory.shortLabel()}: ${latestAny.workingSetsSummary})."
        } else {
            "First logged $laneLabel session for this exercise."
        }
        val ruleLine = if (latestAny != null) {
            "Prescribed fresh $laneLabel baseline anchored from your ${latestAny.intensityCategory.shortLabel()} lane (target RIR $targetRir)."
        } else {
            "Establishing $laneLabel baseline at target RIR $targetRir — clean form sets your starting benchmark."
        }
        val markLine = if (prescribedWeight != null && prescribedWeight > 0.0 && prescribedReps != null) {
            "Complete ${formatCleanDecimal(prescribedWeight)} $unitLabel × $prescribedReps @ RIR $targetRir to lock in your lane anchor."
        } else {
            "Log clean working sets @ RIR $targetRir to unlock progressive targets next session."
        }
        return ActiveExerciseTargetRationale(
            laneLabel = laneLabel,
            collapsedHeadline = "$laneLabel · $targetSnippet (new lane baseline)",
            lastSessionLine = lastLine,
            ruleLine = ruleLine,
            overloadMarkLine = markLine,
            tone = TargetRationaleTone.BASELINE,
        )
    }

    val lastWeight = latestSameLane.topWeight
    val lastAvgReps = latestSameLane.workingReps.takeIf { it.isNotEmpty() }?.average()
    val lastBestReps = latestSameLane.workingReps.maxOrNull() ?: 0
    val lastRirText = latestSameLane.lastSetRir?.let { " @ RIR $it" }.orEmpty()
    val lastLine = "Last $laneLabel (${latestSameLane.dateLabel}): ${latestSameLane.workingSetsSummary}$lastRirText"

    val weightDelta = if (prescribedWeight != null && lastWeight != null && lastWeight > 0.0) {
        prescribedWeight - lastWeight
    } else {
        null
    }
    val relativeJump = if (lastWeight != null && lastWeight > 0.0) increment / lastWeight else 0.0
    val (effectiveRange, stepExtended) = if (repRange != null && lastWeight != null && lastWeight > 0.0) {
        computeEffectiveRepRangeForStepEconomics(
            baseRange = repRange,
            anchorWeight = lastWeight,
            increment = increment,
            intent = intent,
        )
    } else {
        (repRange ?: (8..12)) to false
    }

    val targetSnippet = buildTargetSnippet(prescribedWeight, prescribedReps, unitLabel)
    val isPreFatigued = priorSynergistSets >= 6 &&
        (latestSameLane.exerciseSortOrder == null || exerciseIndex >= latestSameLane.exerciseSortOrder + 2)

    val evidence = prescriptionEvidence(
        exerciseHistory.filter { it.completedAtUtc == latestSameLane.occurredAtUtc && it.intensityCategory == lane },
        targetRir,
    )
    val (collapsed, ruleLine, tone) = when {
        evidence.corrected && weightDelta != null && weightDelta < 0 -> Triple(
            "$laneLabel · $targetSnippet",
            "The heavier attempt was followed by lighter sets. Those sets guide this target of $targetRir RIR.",
            TargetRationaleTone.HOLD,
        )
        evidence.hardAttempt && weightDelta != null && weightDelta <= 0 -> Triple(
            "$laneLabel · $targetSnippet",
            "You logged fewer than $targetRir reps in reserve. Aim for $targetRir RIR before adding weight.",
            TargetRationaleTone.HOLD,
        )
        weightDelta != null && weightDelta >= 0.5 -> {
            val pct = (weightDelta / (lastWeight ?: 1.0)) * 100.0
            Triple(
                "$laneLabel · $targetSnippet (+${formatCleanDecimal(weightDelta)} $unitLabel earned)",
                "Cleared prior $laneLabel reps at target RIR ($targetRir) → +${formatCleanDecimal(weightDelta)} $unitLabel (+${formatCleanDecimal(pct)}%) step.",
                TargetRationaleTone.PROGRESS,
            )
        }
        relativeJump > MAX_AUTOMATIC_STEP && weightDelta == 0.0 && prescribedReps == repRange?.last -> Triple(
            "$laneLabel · Hold $targetSnippet",
            "The next standard step exceeds 10%. Keep this weight or log a smaller available step.",
            TargetRationaleTone.HOLD,
        )
        stepExtended && relativeJump > MAX_AUTOMATIC_STEP && weightDelta == 0.0 -> Triple(
            "$laneLabel · $targetSnippet (climb to ${effectiveRange.last})",
            "Build reps at this weight. The standard step exceeds 10%, so a larger jump needs a manual choice.",
            TargetRationaleTone.RUNWAY,
        )
        stepExtended && prescribedReps != null && lastWeight != null -> {
            val jumpPct = (relativeJump * 100.0).roundToInt()
            val nextWeight = lastWeight + increment
            Triple(
                "$laneLabel · $targetSnippet (climb to ${effectiveRange.last} before +${formatCleanDecimal(increment)} $unitLabel)",
                "Next load (+${formatCleanDecimal(increment)} $unitLabel → ${formatCleanDecimal(nextWeight)} $unitLabel) is a +$jumpPct% jump — extending rep runway to ${effectiveRange.last} first.",
                TargetRationaleTone.RUNWAY,
            )
        }
        prescribedReps != null && lastAvgReps != null && prescribedReps > lastAvgReps.roundToInt() -> {
            val repDelta = prescribedReps - lastAvgReps.roundToInt()
            Triple(
                "$laneLabel · $targetSnippet (+$repDelta rep overload)",
                "Building reps inside $laneLabel range before next weight jump (target RIR $targetRir).",
                TargetRationaleTone.PROGRESS,
            )
        }
        isPreFatigued -> {
            Triple(
                "$laneLabel · Hold $targetSnippet (${ordinalLabel(exerciseIndex + 1)} lift pre-fatigue)",
                "Logged after $priorSynergistSets prior synergist sets — holding load steady to protect form and force quality.",
                TargetRationaleTone.HOLD,
            )
        }
        weightDelta != null && weightDelta <= -0.5 -> {
            Triple(
                "$laneLabel · Reset $targetSnippet (${formatCleanDecimal(weightDelta)} $unitLabel)",
                "Re-anchoring load after missed target or extended gap so you can rebuild cleanly at RIR $targetRir.",
                TargetRationaleTone.HOLD,
            )
        }
        else -> {
            Triple(
                "$laneLabel · Hold $targetSnippet (consolidate @ RIR $targetRir)",
                "Repeating load to tighten rep retention and hit target RIR ($targetRir) before advancing.",
                TargetRationaleTone.HOLD,
            )
        }
    }

    val overloadMarkLine = buildOverloadMarkLine(
        prescribedWeight = prescribedWeight,
        prescribedReps = prescribedReps,
        lastWeight = lastWeight,
        lastBestReps = lastBestReps,
        targetRir = targetRir,
        unitLabel = unitLabel,
    )

    return ActiveExerciseTargetRationale(
        laneLabel = laneLabel,
        collapsedHeadline = collapsed,
        lastSessionLine = lastLine,
        ruleLine = ruleLine,
        overloadMarkLine = overloadMarkLine,
        tone = tone,
    )
}

internal fun buildCompletionReceiptOverloadLedger(
    session: ActiveSession,
    priorHistorySets: List<HistoricalExerciseSet>,
    units: String = "imperial",
    zoneId: ZoneId = ZoneId.systemDefault(),
): CompletionReceiptOverloadLedgerSnapshot? {
    val unitLabel = presentationUnitLabel(units)
    val rows = mutableListOf<CompletionReceiptOverloadRowSnapshot>()

    session.exercises.forEachIndexed { index, exercise ->
        val completedSets = exercise.sets.filter { it.hasLoggedRepSignal() }
        if (completedSets.isEmpty()) return@forEachIndexed

        val assisted = isCounterweight(exercise.name, exercise.equipment)
        val currentWorking = if (assisted) completedSets else filterWorkingSessionSets(completedSets)
        val currentTopWeight = currentWorking.mapNotNull { it.weight.toDoubleOrNull()?.takeIf { w -> w > 0.0 } }.maxOrNull()
        val currentTotalReps = currentWorking.sumOf { it.reps.toIntOrNull() ?: 0 }
        val currentRir = exercise.lastSetRepsInReserve
        val currentRawE1Rm = currentWorking.mapNotNull { set ->
            val r = set.reps.toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            val w = set.weight.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@mapNotNull null
            estimatedOneRepMax(w, r, rir = null)
        }.maxOrNull()
        val currentAdjE1Rm = currentWorking.mapNotNull { set ->
            val r = set.reps.toIntOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            val w = set.weight.toDoubleOrNull()?.takeIf { it > 0.0 } ?: return@mapNotNull null
            estimatedOneRepMax(w, r, rir = currentRir)
        }.maxOrNull()
        val currentRetention = computeRepRetention(currentWorking.mapNotNull { it.reps.toIntOrNull()?.takeIf { r -> r > 0 } })
        val currentMedianRest = computeMedianRestFromInstants(
            completedSets.mapNotNull { set ->
                set.completedAtUtc?.let { runCatching { Instant.parse(it) }.getOrNull() }
            },
        )

        val priorPoints = buildSessionPoints(
            sets = priorHistorySets.filter {
                it.exerciseId == exercise.exerciseId &&
                    it.intensityCategory == exercise.intensityCategory &&
                    it.hasLoggedRepSignal()
            },
            unitLabel = unitLabel,
            zoneId = zoneId,
        )
        val prior = priorPoints.lastOrNull() ?: return@forEachIndexed

        if (assisted) {
            val before = prior.workingWeights.maxOrNull() ?: return@forEachIndexed
            val after = currentWorking.mapNotNull { it.weight.toDoubleOrNull() }.maxOrNull() ?: return@forEachIndexed
            if (after != before) {
                val progressed = after < before
                rows += CompletionReceiptOverloadRowSnapshot(
                    exercise.exerciseId, exercise.name, exercise.intensityCategory,
                    if (progressed) OverloadLedgerAxis.LOAD else OverloadLedgerAxis.HELD_CONTEXT,
                    if (progressed) "Less assistance" else "More assistance",
                    "${formatCleanDecimal(after - before)} $unitLabel",
                    "Counterweight ${formatCleanDecimal(before)} → ${formatCleanDecimal(after)} $unitLabel",
                )
                return@forEachIndexed
            }
        }
        val priorWeight = prior.topWeight
        val weightDiff = if (currentTopWeight != null && priorWeight != null && priorWeight > 0.0) {
            currentTopWeight - priorWeight
        } else {
            null
        }
        val repsDiff = currentTotalReps - prior.totalWorkingReps
        val rirDiff = if (currentRir != null && prior.lastSetRir != null) currentRir - prior.lastSetRir else null
        val restDiff = if (currentMedianRest != null && prior.medianRestSeconds != null) {
            currentMedianRest - prior.medianRestSeconds
        } else {
            null
        }
        val adjE1RmPct = if (currentAdjE1Rm != null && prior.rirAdjustedTopE1Rm != null && prior.rirAdjustedTopE1Rm > 0.0) {
            ((currentAdjE1Rm - prior.rirAdjustedTopE1Rm) / prior.rirAdjustedTopE1Rm) * 100.0
        } else {
            null
        }
        val rawE1RmPct = if (currentRawE1Rm != null && prior.rawTopE1Rm != null && prior.rawTopE1Rm > 0.0) {
            ((currentRawE1Rm - prior.rawTopE1Rm) / prior.rawTopE1Rm) * 100.0
        } else {
            null
        }

        val priorSynergistSets = session.exercises
            .take(index)
            .filter { it.targetMuscleGroup.equals(exercise.targetMuscleGroup, ignoreCase = true) }
            .sumOf { it.sets.count { s -> s.hasLoggedRepSignal() } }

        val row = when {
            weightDiff != null && weightDiff >= 0.5 && (adjE1RmPct == null || adjE1RmPct >= -0.5) -> {
                val detail = adjE1RmPct?.let { "e1RM ${formatSignedPercent(it)}" }
                    ?: "Top load ${formatCleanDecimal(currentTopWeight!!)} $unitLabel"
                CompletionReceiptOverloadRowSnapshot(
                    exerciseId = exercise.exerciseId,
                    exerciseName = exercise.name,
                    intensityCategory = exercise.intensityCategory,
                    axis = OverloadLedgerAxis.LOAD,
                    badgeLabel = "▲ Load",
                    deltaLabel = "+${formatCleanDecimal(weightDiff)} $unitLabel",
                    detailLabel = detail,
                )
            }
            (weightDiff == null || weightDiff >= -0.5) && repsDiff >= 1 -> {
                val retentionLabel = currentRetention?.let { "Retention ${(it * 100.0).roundToInt()}%" }
                val detail = listOfNotNull(
                    retentionLabel,
                    rawE1RmPct?.takeIf { abs(it) >= 0.5 }?.let { "e1RM ${formatSignedPercent(it)}" },
                ).joinToString(" · ").ifBlank { "${prior.totalWorkingReps} → $currentTotalReps working reps" }
                CompletionReceiptOverloadRowSnapshot(
                    exerciseId = exercise.exerciseId,
                    exerciseName = exercise.name,
                    intensityCategory = exercise.intensityCategory,
                    axis = OverloadLedgerAxis.REPS,
                    badgeLabel = "▲ Reps",
                    deltaLabel = "+$repsDiff rep${if (repsDiff == 1) "" else "s"}",
                    detailLabel = detail,
                )
            }
            (weightDiff == null || abs(weightDiff) < 0.5) && repsDiff >= 0 && rirDiff != null && rirDiff >= 1 -> {
                val detail = adjE1RmPct?.let { "Adj e1RM ${formatSignedPercent(it)}" }
                    ?: "RIR ${prior.lastSetRir} → $currentRir at matched work"
                CompletionReceiptOverloadRowSnapshot(
                    exerciseId = exercise.exerciseId,
                    exerciseName = exercise.name,
                    intensityCategory = exercise.intensityCategory,
                    axis = OverloadLedgerAxis.CONTROL,
                    badgeLabel = "▲ Control",
                    deltaLabel = "+$rirDiff RIR easier",
                    detailLabel = detail,
                )
            }
            (weightDiff == null || abs(weightDiff) < 0.5) && repsDiff >= 0 && restDiff != null && restDiff <= -15.0 -> {
                val savedSec = abs(restDiff).roundToInt()
                CompletionReceiptOverloadRowSnapshot(
                    exerciseId = exercise.exerciseId,
                    exerciseName = exercise.name,
                    intensityCategory = exercise.intensityCategory,
                    axis = OverloadLedgerAxis.DENSITY,
                    badgeLabel = "▲ Density",
                    deltaLabel = "-${savedSec}s rest",
                    detailLabel = "Matched work with tighter inter-set recovery",
                )
            }
            else -> {
                val contextDetail = when {
                    priorSynergistSets >= 6 || (prior.exerciseSortOrder != null && index >= prior.exerciseSortOrder + 2) ->
                        "Logged ${ordinalLabel(index + 1)} (pre-fatigued) — steady hold counts"
                    adjE1RmPct != null && abs(adjE1RmPct) < 2.0 ->
                        "Matched prior ${exercise.intensityCategory.shortLabel()} baseline"
                    else ->
                        "Consolidating ${exercise.intensityCategory.shortLabel()} lane"
                }
                CompletionReceiptOverloadRowSnapshot(
                    exerciseId = exercise.exerciseId,
                    exerciseName = exercise.name,
                    intensityCategory = exercise.intensityCategory,
                    axis = OverloadLedgerAxis.HELD_CONTEXT,
                    badgeLabel = "≈ Held",
                    deltaLabel = if (priorSynergistSets >= 6) "Pre-fatigued" else "Steady",
                    detailLabel = contextDetail,
                )
            }
        }
        rows += row
    }

    if (rows.isEmpty()) return null
    val progressionWins = rows.count { it.axis != OverloadLedgerAxis.HELD_CONTEXT }
    val headline = when {
        progressionWins == rows.size -> "Overload logged on all $progressionWins tracked lift${if (progressionWins == 1) "" else "s"}"
        progressionWins > 0 -> "$progressionWins of ${rows.size} tracked lifts moved an overload axis"
        else -> "Held steady across ${rows.size} tracked lift${if (rows.size == 1) "" else "s"}"
    }
    return CompletionReceiptOverloadLedgerSnapshot(
        headline = headline,
        rows = rows,
    )
}

// ── Internal Computation Helpers ─────────────────────────────────────────────

private fun buildSessionPoints(
    sets: List<HistoricalExerciseSet>,
    unitLabel: String,
    zoneId: ZoneId,
): List<ExerciseTrendSessionPoint> {
    if (sets.isEmpty()) return emptyList()
    return sets
        .groupBy { set ->
            Triple(
                set.performedWorkoutId ?: set.completedAtUtc.epochSecond,
                set.completedAtUtc,
                set.intensityCategory,
            )
        }
        .values
        .mapNotNull { sessionSets ->
            val orderedAll = sessionSets.sortedBy { it.setNumber ?: Int.MAX_VALUE }
            val working = filterWorkingHistoricalSets(orderedAll)
            if (working.isEmpty()) return@mapNotNull null

            val first = orderedAll.first()
            val sessionRir = orderedAll.firstNotNullOfOrNull { it.lastSetRir }
            val rawE1Rm = if (first.isAssisted) null else working.mapNotNull e1rm@{ set ->
                val r = set.actualReps?.takeIf { it > 0 } ?: return@e1rm null
                val w = set.weight?.takeIf { it > 0.0 } ?: return@e1rm null
                estimatedOneRepMax(w, r, rir = null)
            }.maxOrNull()
            val adjE1Rm = if (first.isAssisted) null else working.mapNotNull e1rm@{ set ->
                val r = set.actualReps?.takeIf { it > 0 } ?: return@e1rm null
                val w = set.weight?.takeIf { it > 0.0 } ?: return@e1rm null
                estimatedOneRepMax(w, r, rir = set.setRir ?: sessionRir.takeIf { set.effortAppliesToSet })
            }.maxOrNull()
            val topWeight = if (first.isAssisted) null else working.mapNotNull { it.weight?.takeIf { w -> w > 0.0 } }.maxOrNull()
            val totalVolume = if (first.isAssisted) 0.0 else working.sumOf { (it.actualReps ?: 0) * (it.weight ?: 0.0) }
            val workingReps = working.mapNotNull { it.actualReps?.takeIf { r -> r > 0 } }
            val workingWeights = working.mapNotNull { it.weight?.takeIf { w -> w > 0.0 || (first.isAssisted && w == 0.0) } }
            val totalWorkingReps = workingReps.sum()
            val retention = computeRepRetention(workingReps)
            val medianRest = computeMedianRestFromInstants(orderedAll.mapNotNull { it.setCompletedAtUtc })
            val workDensity = computeWorkDensityPerMinute(
                workingSets = working,
                allSetTimestamps = orderedAll.mapNotNull { it.setCompletedAtUtc },
                totalVolume = totalVolume,
                totalWorkingReps = totalWorkingReps,
            )
            val setsSummary = formatWorkingSetsSummary(working, unitLabel)

            ExerciseTrendSessionPoint(
                occurredAtUtc = first.completedAtUtc,
                dateLabel = first.completedAtUtc.atZone(zoneId).format(TREND_DATE_FORMATTER),
                workoutTitle = first.exerciseName,
                intensityCategory = first.intensityCategory,
                rawTopE1Rm = rawE1Rm,
                rirAdjustedTopE1Rm = adjE1Rm,
                smoothedAdjustedE1Rm = adjE1Rm,
                topWeight = topWeight,
                totalVolume = totalVolume,
                totalWorkingReps = totalWorkingReps,
                repRetentionRatio = retention,
                medianRestSeconds = medianRest,
                workDensityPerMin = workDensity,
                lastSetRir = sessionRir,
                workingSetsSummary = setsSummary,
                workingWeights = workingWeights,
                workingReps = workingReps,
                targetReps = first.targetReps,
                exerciseSortOrder = first.exerciseSortOrder,
            )
        }
        .sortedBy { it.occurredAtUtc }
}

private fun applyRollingSignalSmoothing(
    points: List<ExerciseTrendSessionPoint>,
): List<ExerciseTrendSessionPoint> {
    if (points.isEmpty()) return emptyList()
    return points.mapIndexed { index, point ->
        val window = points
            .subList(max(0, index - 2), index + 1)
            .mapNotNull { it.rirAdjustedTopE1Rm }
        val smoothed = when (window.size) {
            0 -> null
            1 -> window[0]
            2 -> (window[0] * 0.35) + (window[1] * 0.65)
            else -> (window[0] * 0.20) + (window[1] * 0.30) + (window[2] * 0.50)
        }
        point.copy(smoothedAdjustedE1Rm = smoothed)
    }
}

private fun computeHorizonVerdict(
    points: List<ExerciseTrendSessionPoint>,
    horizon: OverloadHorizon,
    hasWeightedData: Boolean,
    nowUtc: Instant,
): HorizonVerdictItem {
    val valid = points.mapNotNull { point ->
        val v = metricValueForPoint(point, TrendMetricLens.STRENGTH, hasWeightedData, smoothed = false)
        if (v != null && v > 0.0) point to v else null
    }
    if (valid.size < 2) {
        return HorizonVerdictItem(
            horizon = horizon,
            percentDelta = null,
            absoluteDelta = null,
            baselineValue = null,
            currentValue = valid.lastOrNull()?.second,
            hasSufficientSpan = false,
        )
    }

    val latestInstant = valid.last().first.occurredAtUtc
    val referenceNow = maxOfInstant(nowUtc, latestInstant)
    val cutoff = referenceNow.minus(Duration.ofDays(horizon.days))
    val totalHistorySpanDays = Duration.between(valid.first().first.occurredAtUtc, latestInstant).toDays()
    val minRequiredSpanDays = when (horizon) {
        OverloadHorizon.ONE_WEEK -> 4L
        OverloadHorizon.ONE_MONTH -> 18L
        OverloadHorizon.THREE_MONTHS -> 55L
        OverloadHorizon.SIX_MONTHS -> 120L
    }
    if (totalHistorySpanDays < minRequiredSpanDays) {
        return HorizonVerdictItem(
            horizon = horizon,
            percentDelta = null,
            absoluteDelta = null,
            baselineValue = null,
            currentValue = valid.takeLast(min(3, valid.size)).map { it.second }.average(),
            hasSufficientSpan = false,
        )
    }

    val currentWindow = valid.takeLast(min(3, valid.size))
    val currentBaseline = currentWindow.map { it.second }.average()

    val preCutoff = valid.filter { !it.first.occurredAtUtc.isAfter(cutoff) }
    val anchorWindow = if (preCutoff.isNotEmpty()) {
        preCutoff.takeLast(min(3, preCutoff.size))
    } else {
        // Earliest sessions when history spans >= minRequiredSpanDays
        valid.take(min(3, max(1, valid.size - currentWindow.size)))
    }
    val horizonBaseline = anchorWindow.map { it.second }.average()
    if (horizonBaseline <= 0.0) {
        return HorizonVerdictItem(
            horizon = horizon,
            percentDelta = null,
            absoluteDelta = null,
            baselineValue = null,
            currentValue = currentBaseline,
            hasSufficientSpan = false,
        )
    }
    val absDelta = currentBaseline - horizonBaseline
    val pctDelta = (absDelta / horizonBaseline) * 100.0
    return HorizonVerdictItem(
        horizon = horizon,
        percentDelta = pctDelta,
        absoluteDelta = absDelta,
        baselineValue = horizonBaseline,
        currentValue = currentBaseline,
        hasSufficientSpan = true,
    )
}

private fun buildDualLaneHarmony(
    allSessions: List<ExerciseTrendSessionPoint>,
): DualLaneHarmonySummary? {
    val heavyRaw = applyRollingSignalSmoothing(allSessions.filter { it.intensityCategory == ExerciseIntensityCategory.HEAVY })
    val highRaw = applyRollingSignalSmoothing(allSessions.filter { it.intensityCategory == ExerciseIntensityCategory.HIGH_REPS })
    if (heavyRaw.isEmpty() || highRaw.isEmpty()) return null
    if (heavyRaw.size < 2 && highRaw.size < 2) return null

    val hasWeighted = allSessions.any { (it.topWeight ?: 0.0) > 0.0 }
    val heavyNormalized = normalizeLaneSeries(heavyRaw.takeLast(12), hasWeighted)
    val highNormalized = normalizeLaneSeries(highRaw.takeLast(12), hasWeighted)

    val heavyDelta = heavyNormalized.takeIf { it.size >= 2 }?.last()?.percentFromBaseline
    val highDelta = highNormalized.takeIf { it.size >= 2 }?.last()?.percentFromBaseline

    val latestHeavyLoad = heavyRaw.lastOrNull()?.topWeight?.takeIf { it > 0.0 }
    val latestHighLoad = highRaw.lastOrNull()?.topWeight?.takeIf { it > 0.0 }
    val ratio = if (latestHeavyLoad != null && latestHighLoad != null) {
        latestHighLoad / latestHeavyLoad
    } else {
        null
    }
    val ratioInterpretation = ratio?.let { r ->
        val pct = (r * 100.0).roundToInt()
        val qualifier = when {
            r < 0.72 -> "stronger top-end force than rep endurance"
            r > 0.84 -> "stronger rep capacity than top-end"
            else -> "balanced force & rep capacity"
        }
        "High-Rep tracks at $pct% of Heavy — $qualifier"
    }

    return DualLaneHarmonySummary(
        heavyPoints = heavyNormalized,
        highRepsPoints = highNormalized,
        heavyDeltaPercent = heavyDelta,
        highRepsDeltaPercent = highDelta,
        empiricalHighToHeavyRatio = ratio,
        ratioInterpretation = ratioInterpretation,
    )
}

private fun normalizeLaneSeries(
    points: List<ExerciseTrendSessionPoint>,
    hasWeighted: Boolean,
): List<NormalizedLanePoint> {
    val paired = points.mapNotNull { point ->
        val v = metricValueForPoint(point, TrendMetricLens.STRENGTH, hasWeighted, smoothed = true)
            ?: return@mapNotNull null
        if (v <= 0.0) return@mapNotNull null
        point to v
    }
    val baseline = paired.firstOrNull()?.second ?: return emptyList()
    return paired.map { (point, value) ->
        NormalizedLanePoint(
            occurredAtUtc = point.occurredAtUtc,
            dateLabel = point.dateLabel,
            percentFromBaseline = ((value - baseline) / baseline) * 100.0,
            value = value,
            workingSetsSummary = point.workingSetsSummary,
            lastSetRir = point.lastSetRir,
        )
    }
}

private fun buildLoadRungCaliper(
    points: List<ExerciseTrendSessionPoint>,
    intensityFilter: ExerciseIntensityFilter,
    increment: Double,
    unitLabel: String,
): LoadRungCaliper? {
    val latest = points.lastOrNull() ?: return null
    val weights = latest.workingWeights
    val reps = latest.workingReps
    if (weights.isEmpty() || reps.isEmpty() || increment <= 0.0) return null

    val minWeight = weights.min()
    val maxWeight = weights.max()
    val baseWeight = minWeight
    val relativeStep = increment / baseWeight
    if (relativeStep <= 0.08) return null

    val laneIntent = when (intensityFilter) {
        ExerciseIntensityFilter.HEAVY -> IntensityPrescriptionIntent.HEAVY
        ExerciseIntensityFilter.HIGH_REPS -> IntensityPrescriptionIntent.HIGH_REPS
        ExerciseIntensityFilter.STANDARD -> IntensityPrescriptionIntent.STANDARD
        ExerciseIntensityFilter.ALL -> latest.intensityCategory.toPrescriptionIntent()
    }
    val baseRange = parseRepRangeSafe(latest.targetReps) ?: when (laneIntent) {
        IntensityPrescriptionIntent.HEAVY -> 5..8
        IntensityPrescriptionIntent.HIGH_REPS -> 10..14
        IntensityPrescriptionIntent.STANDARD -> 8..12
    }
    val (effectiveRange, _) = computeEffectiveRepRangeForStepEconomics(
        baseRange = baseRange,
        anchorWeight = baseWeight,
        increment = increment,
        intent = laneIntent,
    )

    val isSetMigration = maxWeight >= baseWeight + (increment * 0.5) && weights.size >= 2
    if (isSetMigration) {
        val blocks = weights.indices.map { idx ->
            val w = weights[idx]
            val r = reps.getOrElse(idx) { reps.last() }
            RungSetBlock(
                setNumber = idx + 1,
                weight = w,
                reps = r,
                isGraduated = w >= maxWeight - 0.01,
            )
        }
        val graduated = blocks.count { it.isGraduated }
        return LoadRungCaliper(
            mode = RungCaliperMode.SET_MIGRATION,
            currentWeight = baseWeight,
            nextWeight = maxWeight,
            increment = maxWeight - baseWeight,
            relativeJumpPercent = ((maxWeight - baseWeight) / baseWeight) * 100.0,
            floorReps = effectiveRange.first,
            currentBestReps = reps.max(),
            unlockReps = effectiveRange.last,
            progressFraction = (graduated.toFloat() / blocks.size.toFloat()).coerceIn(0f, 1f),
            setBlocks = blocks,
            graduatedSetCount = graduated,
            totalSetCount = blocks.size,
            unitLabel = unitLabel,
        )
    }

    val floor = effectiveRange.first
    val unlock = max(effectiveRange.last, floor + 2)
    val bestReps = reps.max()
    val progress = ((bestReps - floor).toFloat() / (unlock - floor).toFloat()).coerceIn(0f, 1f)
    return LoadRungCaliper(
        mode = RungCaliperMode.REP_CLIMB,
        currentWeight = baseWeight,
        nextWeight = baseWeight + increment,
        increment = increment,
        relativeJumpPercent = relativeStep * 100.0,
        floorReps = floor,
        currentBestReps = bestReps,
        unlockReps = unlock,
        progressFraction = progress,
        unitLabel = unitLabel,
    )
}

private fun buildOverloadDiagnostics(
    points: List<ExerciseTrendSessionPoint>,
    allExercisePoints: List<ExerciseTrendSessionPoint>,
): List<OverloadDiagnosticCallout> {
    if (points.size < 3) return emptyList()
    val callouts = mutableListOf<OverloadDiagnosticCallout>()

    // 1. Rest creep / density surge
    val restPoints = points.filter { it.medianRestSeconds != null }
    if (restPoints.size >= 4) {
        val recentRest = restPoints.takeLast(2).mapNotNull { it.medianRestSeconds }.average()
        val earlierRest = restPoints.dropLast(2).takeLast(3).mapNotNull { it.medianRestSeconds }.average()
        val recentReps = restPoints.takeLast(2).map { it.totalWorkingReps }.average()
        val earlierReps = restPoints.dropLast(2).takeLast(3).map { it.totalWorkingReps }.average()
        if (earlierRest > 0.0) {
            val restDiff = recentRest - earlierRest
            val restPct = restDiff / earlierRest
            if (restDiff >= 25.0 && restPct >= 0.20 && recentReps >= earlierReps - 0.5) {
                callouts += OverloadDiagnosticCallout(
                    title = "Rest creep detected",
                    detail = "Median rest drifted ${formatRestMmSs(earlierRest)} → ${formatRestMmSs(recentRest)} — raw reps up, density flat.",
                    severity = DiagnosticSeverity.CAUTION,
                )
            } else if (restDiff <= -20.0 && restPct <= -0.15 && recentReps >= earlierReps - 0.5) {
                callouts += OverloadDiagnosticCallout(
                    title = "Work density improving",
                    detail = "Median rest tightened ${formatRestMmSs(earlierRest)} → ${formatRestMmSs(recentRest)} at matched or higher output.",
                    severity = DiagnosticSeverity.POSITIVE,
                )
            }
        }
    }

    // 2. Effort creep vs RIR headroom gain
    val effortPoints = points.filter { it.rawTopE1Rm != null && it.rirAdjustedTopE1Rm != null && it.lastSetRir != null }
    if (effortPoints.size >= 3) {
        val earlier = effortPoints.dropLast(1).takeLast(2)
        val latest = effortPoints.last()
        val earlierRaw = earlier.mapNotNull { it.rawTopE1Rm }.average()
        val earlierAdj = earlier.mapNotNull { it.rirAdjustedTopE1Rm }.average()
        val earlierRir = earlier.mapNotNull { it.lastSetRir }.average()
        val rawPct = if (earlierRaw > 0.0) ((latest.rawTopE1Rm!! - earlierRaw) / earlierRaw) * 100.0 else 0.0
        val adjPct = if (earlierAdj > 0.0) ((latest.rirAdjustedTopE1Rm!! - earlierAdj) / earlierAdj) * 100.0 else 0.0
        val rirShift = latest.lastSetRir!! - earlierRir

        if (rawPct >= 2.0 && rirShift <= -1.5 && adjPct < 1.0) {
            callouts += OverloadDiagnosticCallout(
                title = "Effort creep watch",
                detail = "Raw output rose ${formatSignedPercent(rawPct)}, but RIR fell to ${latest.lastSetRir} — true strength ceiling held flat.",
                severity = DiagnosticSeverity.CAUTION,
            )
        } else if (abs(rawPct) < 1.5 && rirShift >= 1.5 && adjPct >= 2.5) {
            callouts += OverloadDiagnosticCallout(
                title = "Hidden strength reserve",
                detail = "Same bar output at RIR ${latest.lastSetRir} (+${formatCleanDecimal(rirShift)} easier) — adjusted strength up ${formatSignedPercent(adjPct)}.",
                severity = DiagnosticSeverity.POSITIVE,
            )
        }
    }

    // 3. Rep retention surge
    val retentionPoints = points.filter { it.repRetentionRatio != null && it.workingReps.size >= 3 }
    if (retentionPoints.size >= 4) {
        val recentRet = retentionPoints.takeLast(2).mapNotNull { it.repRetentionRatio }.average()
        val earlierRet = retentionPoints.dropLast(2).takeLast(3).mapNotNull { it.repRetentionRatio }.average()
        val recentDrop = ((1.0 - recentRet) * 100.0).roundToInt().coerceAtLeast(0)
        val earlierDrop = ((1.0 - earlierRet) * 100.0).roundToInt().coerceAtLeast(0)
        if (recentRet - earlierRet >= 0.12 && earlierDrop - recentDrop >= 10) {
            callouts += OverloadDiagnosticCallout(
                title = "Rep retention climbing",
                detail = "Set 1→last drop-off tightened from -$earlierDrop% to -$recentDrop%.",
                severity = DiagnosticSeverity.POSITIVE,
            )
        }
    }

    // 4. Exercise-order pre-fatigue shift
    val orderedHistory = allExercisePoints.mapNotNull { it.exerciseSortOrder }
    val latestOrder = points.lastOrNull()?.exerciseSortOrder
    if (orderedHistory.size >= 4 && latestOrder != null) {
        val baselineOrder = median(orderedHistory.dropLast(1).map { it.toDouble() }).roundToInt()
        if (latestOrder >= baselineOrder + 2) {
            callouts += OverloadDiagnosticCallout(
                title = "Pre-fatigue slot shift",
                detail = "Logged ${ordinalLabel(latestOrder + 1)} recently (usually ${ordinalLabel(baselineOrder + 1)}) — ~10% fatigue offset expected.",
                severity = DiagnosticSeverity.NEUTRAL,
            )
        }
    }

    return callouts.take(2)
}

private fun filterWorkingSessionSets(sets: List<SessionSet>): List<SessionSet> {
    if (sets.size <= 1) return sets
    val peak = sets.mapNotNull { it.weight.toDoubleOrNull()?.takeIf { w -> w > 0.0 } }.maxOrNull() ?: return sets
    return sets.filter { set ->
        val w = set.weight.toDoubleOrNull()
        w == null || w >= peak * 0.80
    }.ifEmpty { sets }
}

private fun computeRepRetention(workingReps: List<Int>): Double? {
    if (workingReps.size < 2) return null
    val first = workingReps.first().takeIf { it > 0 } ?: return null
    val last = workingReps.last().coerceAtLeast(0)
    return (last.toDouble() / first.toDouble()).coerceIn(0.0, 1.25)
}

private fun computeMedianRestFromInstants(timestamps: List<Instant>): Double? {
    if (timestamps.size < 2) return null
    val sorted = timestamps.sorted()
    val gaps = sorted.zipWithNext { a, b ->
        Duration.between(a, b).seconds.toDouble()
    }.filter { it in 20.0..600.0 }
    if (gaps.isEmpty()) return null
    return median(gaps)
}

private fun computeWorkDensityPerMinute(
    workingSets: List<HistoricalExerciseSet>,
    allSetTimestamps: List<Instant>,
    totalVolume: Double,
    totalWorkingReps: Int,
): Double? {
    if (allSetTimestamps.size < 2) return null
    val sorted = allSetTimestamps.sorted()
    val validGapsSeconds = sorted.zipWithNext { a, b ->
        Duration.between(a, b).seconds.toDouble()
    }.filter { it in 15.0..600.0 }
    if (validGapsSeconds.isEmpty()) return null
    val activeMinutes = (validGapsSeconds.sum() + (workingSets.size * 25.0)) / 60.0
    if (activeMinutes <= 0.25) return null
    return if (totalVolume > 0.0) {
        totalVolume / activeMinutes
    } else {
        totalWorkingReps.toDouble() / activeMinutes
    }
}

private fun formatWorkingSetsSummary(
    working: List<HistoricalExerciseSet>,
    unitLabel: String,
): String {
    val repsText = working.mapNotNull { it.actualReps }.joinToString(", ")
    val weights = working.mapNotNull { it.weight?.takeIf { w -> w > 0.0 } }.distinct()
    return when {
        weights.isEmpty() -> "BW × $repsText"
        weights.size == 1 -> "${formatCleanDecimal(weights.first())} $unitLabel × $repsText"
        else -> "${formatCleanDecimal(weights.min())}–${formatCleanDecimal(weights.max())} $unitLabel × $repsText"
    }
}

private fun buildTargetSnippet(
    weight: Double?,
    reps: Int?,
    unitLabel: String,
): String = when {
    weight != null && weight > 0.0 && reps != null -> "${formatCleanDecimal(weight)} $unitLabel × $reps"
    weight != null && weight > 0.0 -> "${formatCleanDecimal(weight)} $unitLabel"
    reps != null -> "BW × $reps"
    else -> "Target set"
}

private fun buildOverloadMarkLine(
    prescribedWeight: Double?,
    prescribedReps: Int?,
    lastWeight: Double?,
    lastBestReps: Int,
    targetRir: Int,
    unitLabel: String,
): String = when {
    prescribedWeight != null && prescribedWeight > 0.0 && prescribedReps != null &&
        lastWeight != null && prescribedWeight > lastWeight + 0.4 ->
        "Hit ${formatCleanDecimal(prescribedWeight)} $unitLabel × $prescribedReps @ RIR $targetRir (or ${formatCleanDecimal(lastWeight)} × ${lastBestReps + 1}) to log overload."
    prescribedWeight != null && prescribedWeight > 0.0 && prescribedReps != null ->
        "Hit ${formatCleanDecimal(prescribedWeight)} $unitLabel × $prescribedReps @ RIR $targetRir (or match reps at +1 easier RIR) to beat last time."
    prescribedReps != null ->
        "Hit $prescribedReps+ clean reps @ RIR $targetRir to progress this lane."
    else ->
        "Match or beat prior working reps at RIR $targetRir."
}

private fun resolveMuscleCluster(
    targetMuscleGroup: String?,
    primeMover: String?,
): Pair<String, String> {
    val raw = listOfNotNull(targetMuscleGroup, primeMover).joinToString(" ").lowercase(Locale.US)
    return when {
        "chest" in raw || "pectoral" in raw -> "chest" to "Chest"
        "glute" in raw || "hamstring" in raw || "adductor" in raw || "abductor" in raw -> "glutes_hams" to "Glutes & Hams"
        "quad" in raw || "calf" in raw || "calves" in raw || "leg" in raw -> "quads_legs" to "Quads & Legs"
        "shoulder" in raw || "delt" in raw -> "shoulders" to "Shoulders"
        "back" in raw || "lat" in raw || "trap" in raw || "rhomboid" in raw || "erector" in raw -> "back" to "Back"
        "bicep" in raw || "tricep" in raw || "forearm" in raw || "arm" in raw -> "arms" to "Arms"
        "ab" in raw || "core" in raw || "oblique" in raw -> "core" to "Core"
        else -> "other" to (targetMuscleGroup?.takeIf { it.isNotBlank() } ?: "Other")
    }
}

private fun parseRepRangeSafe(raw: String): IntRange? {
    val matches = Regex("\\d+").findAll(raw).mapNotNull { it.value.toIntOrNull() }.toList()
    return when {
        matches.size >= 2 -> {
            val lo = min(matches[0], matches[1]).coerceAtLeast(1)
            val hi = max(matches[0], matches[1]).coerceAtLeast(lo)
            lo..hi
        }
        matches.size == 1 -> matches[0].coerceAtLeast(1)..matches[0].coerceAtLeast(1)
        else -> null
    }
}

private fun ExerciseIntensityCategory.shortLabel(): String = when (this) {
    ExerciseIntensityCategory.HEAVY -> "Heavy"
    ExerciseIntensityCategory.HIGH_REPS -> "High Rep"
    ExerciseIntensityCategory.STANDARD -> "Standard"
}

private fun median(values: List<Double>): Double {
    if (values.isEmpty()) return 0.0
    val sorted = values.sorted()
    val mid = sorted.size / 2
    return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) / 2.0
}

private fun maxOfInstant(a: Instant, b: Instant): Instant = if (a.isAfter(b)) a else b

internal fun formatCleanDecimal(value: Double): String {
    val rounded = (value * 10.0).roundToInt() / 10.0
    return if (abs(rounded - rounded.roundToInt()) < 0.001) {
        rounded.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}

internal fun formatSignedPercent(value: Double): String {
    val prefix = if (value > 0.05) "+" else ""
    return "$prefix${String.format(Locale.US, "%.1f", value)}%"
}

internal fun formatRestMmSs(seconds: Double): String {
    val total = seconds.roundToInt().coerceAtLeast(0)
    val mins = total / 60
    val secs = total % 60
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

private fun ordinalLabel(number: Int): String = when {
    number % 100 in 11..13 -> "${number}th"
    number % 10 == 1 -> "${number}st"
    number % 10 == 2 -> "${number}nd"
    number % 10 == 3 -> "${number}rd"
    else -> "${number}th"
}
