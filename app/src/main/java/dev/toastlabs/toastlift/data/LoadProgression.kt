package dev.toastlabs.toastlift.data

import kotlin.math.floor
import kotlin.math.round

// Counterweight is not lifted mass. Limit recognition to machine dips and pull-ups.
// Keep historical numbers in their original units, including zero assistance.
private val assistedMachineNames = setOf(
    "assisteddipmachine", "assistedpullupmachine", "assistedchinupmachine",
    "machineassisteddip", "machineassistedpullup", "machineassistedchinup",
    "assisteddip", "assistedpullup", "assistedchinup",
)

// Same closed vocabulary for aggregate history queries. Only trusted constants enter the SQL.
internal val counterweightSql = """
    lower(replace(replace(pe.exercise_name, ' ', ''), '-', '')) IN
        (${assistedMachineNames.joinToString { "'$it'" }})
    AND EXISTS (SELECT 1 FROM exercises machine WHERE machine.exercise_id = pe.exercise_id
        AND lower(machine.primary_equipment) = 'machine')
""".trimIndent()

internal fun isCounterweight(name: String, equipment: String?): Boolean =
    equipment.equals("Machine", ignoreCase = true) &&
        name.lowercase().replace(" ", "").replace("-", "") in assistedMachineNames

internal val HistoricalExerciseSet.isAssisted: Boolean
    get() = isCounterweight(exerciseName, equipment)

internal const val MAX_AUTOMATIC_STEP = 0.10

internal data class LoadDecision(val strategy: String, val weight: Double?)

internal fun resetRepRange(band: IntRange, lastAverage: Double?): IntRange {
    val achieved = lastAverage?.toInt() ?: band.first
    return minOf(achieved, band.first - 1).coerceAtLeast(1)..band.last
}

// Keep a known fractional setting instead of re-rounding it to a different machine pin.
// Only use a smaller step if the exercise's own history demonstrates that setting.
internal fun resolveLoad(
    strategy: String,
    anchor: Double,
    desired: Double,
    increment: Double,
    assisted: Boolean,
    settings: List<Double> = emptyList(),
): LoadDecision {
    require(increment > 0)
    val harder = strategy == "INCREASE_LOAD"
    val easier = strategy == "REGRESS_LOAD"
    val hold = LoadDecision("HOLD_STEADY", anchor)
    if (assisted) {
        return when {
            easier -> LoadDecision("ADD_ASSISTANCE", anchor + increment)
            harder && anchor >= increment -> LoadDecision("REDUCE_ASSISTANCE", anchor - increment)
            harder -> hold
            else -> LoadDecision(strategy, anchor)
        }
    }
    if (anchor <= 0.0) return hold
    val rounded = round(desired / increment) * increment
    val below = floor((anchor - 1e-6) / increment) * increment
    if (easier) {
        val lower = settings.filter { it > 0 && it < anchor }.maxOrNull() ?: 0.0
        val reset = minOf(maxOf(lower, below), rounded.takeIf { it > 0 && it < anchor } ?: anchor)
        return if (reset > 0 && reset >= anchor * 0.75) LoadDecision(strategy, reset)
        else LoadDecision("REDUCE_REPS", anchor)
    }
    val limit = anchor * (1 + MAX_AUTOMATIC_STEP)
    if (harder) {
        val next = minOf((floor(anchor / increment) + 1) * increment, settings.filter { it > anchor }.minOrNull() ?: Double.MAX_VALUE)
        if (next > limit) return LoadDecision("HOLD_AT_CEILING", anchor)
        return LoadDecision(strategy, if (rounded in next..limit) rounded else next)
    }
    // Cross-lane conversions and program multipliers also pass through the step ceiling.
    val weight = when {
        desired == anchor || rounded <= 0.0 -> anchor
        rounded > limit -> maxOf(anchor, floor(limit / increment) * increment)
        else -> rounded
    }
    return LoadDecision(strategy, weight)
}
