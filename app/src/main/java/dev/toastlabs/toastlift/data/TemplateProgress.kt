package dev.toastlabs.toastlift.data

import java.time.Clock
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

internal data class ProgressKey(val scope: TemplateScope, val id: String)

internal data class ProgressSession(
    val workoutId: Long,
    val title: String,
    val start: Instant,
    val key: ProgressKey,
    val day: String,
    val revision: Int?,
    val name: String?,
    val saved: List<Long>?,
    val started: List<Long>?,
    val unit: String?,
    val sets: List<HistoricalExerciseSet>,
) {
    val logged = sets.mapTo(linkedSetOf()) { it.exerciseId }
    val temporary = saved?.let { logged - it.toSet() }
    val changed = saved != null && ((started != null && saved != started) || saved.toSet() != logged)
}

internal data class ProgressList(
    val key: ProgressKey,
    val template: ExerciseTemplate?,
    val sessions: List<ProgressSession>,
) {
    val name = template?.name ?: sessions.lastOrNull()?.name ?: "Unnamed list"
    val revision = template?.revision ?: sessions.lastOrNull()?.revision
    val ids = template?.ids ?: sessions.lastOrNull()?.saved.orEmpty()
    val previous = (template?.revisions.orEmpty().flatMap { it.ids } +
        sessions.flatMap { it.saved.orEmpty() + it.logged }).distinct() - ids.toSet()

    fun membership(id: Long): List<String> {
        val versions = sessions.mapNotNull { session ->
            session.revision?.let { n -> session.saved?.let { n to it } }
        }.toMap() + template?.revisions.orEmpty().associate { it.revision to it.ids }
        var present: Boolean? = null
        var seen = false
        var previousNumber: Int? = null
        return buildList {
            for ((number, list) in versions.toSortedMap()) {
                val included = id in list
                val gap = previousNumber?.let { it + 1 != number } == true
                if (included != present || gap) {
                    val status = when {
                        gap && included -> "present after history gap"
                        gap -> "absent after history gap"
                        included && seen -> "returned"
                        included -> "on list"
                        present == true -> "removed"
                        else -> null
                    }
                    if (status != null) add("Rev $number · $status")
                }
                seen = seen || included
                present = included
                previousNumber = number
            }
        }
    }
}

internal data class ProgressHistory(
    val shelves: Map<TemplateScope, TemplateShelf>,
    val sessions: List<ProgressSession>,
    val catalog: Map<Long, ProgressMovement>,
) {
    val lists: Map<ProgressKey, ProgressList> = run {
        val saved = shelves.flatMap { (scope, shelf) ->
            (shelf.lists + shelf.archived).map { ProgressKey(scope, it.id) to it }
        }.toMap()
        val used = sessions.groupBy { it.key }
        (saved.keys + used.keys).associateWith { key -> ProgressList(key, saved[key], used[key].orEmpty()) }
    }
    private val recordedNames = sessions.flatMap { it.sets }.associate { it.exerciseId to it.exerciseName }
    fun name(id: Long) = catalog[id]?.name ?: recordedNames[id] ?: "Exercise #$id"
}

internal enum class ProgressPeriod(val label: String, val weeks: Long?) {
    All("All time", null), Four("Last 4 weeks", 4), Twelve("Last 12 weeks", 12)
}

private fun LocalDate.monday() = with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

internal data class ProgressWindow(val period: ProgressPeriod, val today: LocalDate, val zone: ZoneId) {
    constructor(period: ProgressPeriod, clock: Clock) : this(period, LocalDate.now(clock), clock.zone)
    val start = period.weeks?.let { today.monday().minusWeeks(it - 1) }
    fun date(session: ProgressSession): LocalDate = session.start.atZone(zone).toLocalDate()
    operator fun contains(session: ProgressSession): Boolean {
        val date = date(session)
        return date <= today && (start == null || date >= start)
    }
}

internal data class ProgressRatio(val count: Int, val total: Int) {
    val percent get() = if (total == 0) null else 100.0 * count / total
}

internal data class Consistency(
    val firstUse: LocalDate?,
    val lastUse: LocalDate?,
    val sessions: List<ProgressSession>,
    val activeWeeks: ProgressRatio,
    val completion: ProgressRatio,
    val exact: ProgressRatio,
    val additions: Int,
) {
    val excluded get() = sessions.size - exact.total
    val frequency get() = activeWeeks.count.takeIf { it > 0 }?.let { sessions.size.toDouble() / it }
}

internal fun ProgressList.consistency(
    window: ProgressWindow,
    day: String? = null,
    currentOnly: Boolean = false,
): Consistency {
    val first = sessions.firstOrNull()?.let(window::date)
    val selected = sessions.filter {
        it in window && (day == null || it.day == day) && (!currentOnly || it.revision == revision)
    }
    val valid = selected.filter { it.saved != null }
    val since = listOfNotNull(first, window.start).maxOrNull()
    val weeks = if (first == null || since == null || since > window.today) 0 else
        ChronoUnit.WEEKS.between(since.monday(), window.today.monday()).toInt() + 1
    return Consistency(
        first, sessions.lastOrNull()?.let(window::date), selected,
        ProgressRatio(selected.map { window.date(it).monday() }.distinct().size, weeks),
        ProgressRatio(valid.sumOf { it.saved.orEmpty().count(it.logged::contains) }, valid.sumOf { it.saved.orEmpty().size }),
        ProgressRatio(valid.count { it.logged == it.saved.orEmpty().toSet() }, valid.size),
        valid.sumOf { it.temporary.orEmpty().size },
    )
}

internal enum class Measure { EstimatedMax, Assistance, Reps, Work, Recorded }

internal data class SeriesKey(
    val exercise: Long,
    val day: String,
    val intensity: ExerciseIntensityCategory,
    val equipment: String?,
    val measure: Measure,
    val unit: String?,
    val protocol: String? = null,
) {
    val comparable get() = unit != null && measure != Measure.Recorded
}

internal data class Observation(
    val session: ProgressSession,
    val value: Double?,
    val best: HistoricalExerciseSet? = null,
    val assistance: Map<Int, Double> = emptyMap(),
    val raw: List<HistoricalExerciseSet> = emptyList(),
)

internal data class ProgressSeries(val key: SeriesKey, val points: List<Observation>) {
    val endpoints get() = listOf(points.first(), points.last())
    val commonReps get() = commonAssistedReps(endpoints)
    private fun value(point: Observation, reps: Int?): Double? =
        if (key.measure == Measure.Assistance) point.assistance[reps] else point.value
    fun values(reps: Int? = commonReps): List<Double?> = points.map { value(it, reps) }
    fun delta(reps: Int? = commonReps): ProgressDelta? {
        if (points.size < 2 || !key.comparable) return null
        return progressDelta(value(points.first(), reps), value(points.last(), reps))
    }
}

internal data class ProgressDelta(val difference: Double, val percent: Double?)

internal fun progressDelta(first: Double?, last: Double?): ProgressDelta? {
    if (first == null || last == null) return null
    return ProgressDelta(last - first, if (first > 0) (last - first) * 100 / first else null)
}

internal fun commonAssistedReps(points: List<Observation>): Int? =
    points.map { it.assistance.keys }.reduceOrNull { a, b -> a intersect b }?.maxOrNull()

private fun HistoricalExerciseSet.seriesKey(session: ProgressSession, units: List<WorkUnitDefinition>): SeriesKey {
    val equipment = this.equipment?.takeIf(String::isNotBlank)
    fun key(measure: Measure, unit: String?, protocol: String? = null) =
        SeriesKey(exerciseId, session.day, intensityCategory, equipment, measure, unit, protocol)
    val loadUnit = when (session.unit) {
        "metric" -> "kg"
        "imperial" -> "lb"
        else -> null
    }
    if (workUnitValues.isNotEmpty()) {
        val primary = units.firstOrNull { it.isPrimary && it.key in workUnitValues }
            ?: units.singleOrNull { it.key in workUnitValues && units.none(WorkUnitDefinition::isPrimary) }
        if (primary != null && workUnitValues[primary.key]?.toDoubleOrNull()?.isFinite() == true) {
            return key(Measure.Work, primary.unitLabel ?: primary.label, primary.key)
        }
        return key(Measure.Recorded, null, workUnitValues.keys.sorted().joinToString())
    }
    return when {
        !hasLoggedRepSignal() -> key(Measure.Recorded, null)
        isAssisted && weight != null && weight.isFinite() && weight >= 0 -> key(Measure.Assistance, loadUnit)
        isAssisted || equipment == null -> key(Measure.Recorded, null)
        weight != null && weight.isFinite() && weight > 0 -> key(Measure.EstimatedMax, loadUnit)
        weight == 0.0 || (weight == null && equipment in setOf("Bodyweight", "Pull Up Bar", "Gymnastic Rings", "Parallette Bars")) ->
            key(Measure.Reps, "reps")
        else -> key(Measure.Recorded, null)
    }
}

internal fun progressSeries(
    sessions: List<ProgressSession>,
    catalog: Map<Long, ProgressMovement>,
    savedOnly: Boolean = false,
): List<ProgressSeries> {
    val series = linkedMapOf<SeriesKey, MutableList<Observation>>()
    for (session in sessions) {
        val sets = session.sets.filter { !savedOnly || it.exerciseId in session.saved.orEmpty() }
        for ((key, group) in sets.groupBy { it.seriesKey(session, catalog[it.exerciseId]?.units.orEmpty()) }) {
            val point = when (key.measure) {
                Measure.EstimatedMax -> {
                    fun estimate(set: HistoricalExerciseSet) = estimatedOneRepMax(set.weight!!, set.actualReps!!)
                    val best = filterWorkingHistoricalSets(group).sortedBy { it.setNumber }.maxBy(::estimate)
                    Observation(session, estimate(best), best)
                }
                Measure.Assistance -> Observation(session, null,
                    assistance = group.groupBy { it.actualReps!! }.mapValues { (_, rows) -> rows.minOf { it.weight!! } })
                Measure.Reps -> Observation(session, group.maxOf { it.actualReps!! }.toDouble())
                Measure.Work -> {
                    val protocol = requireNotNull(key.protocol)
                    val values = group.map { it.workUnitValues.getValue(protocol).toDouble() }
                    val additive = protocol.startsWith("distance") || protocol.startsWith("duration") ||
                        protocol in setOf("hold_sec", "seconds", "minutes", "meters", "kilometers", "miles", "feet", "yards") ||
                        catalog[key.exercise]?.units?.any { it.key == protocol && it.valueType in setOf("duration", "distance") } == true
                    if (additive || values.size == 1) Observation(session, values.sum())
                    else Observation(session, null, raw = group)
                }
                Measure.Recorded -> Observation(session, null, raw = group)
            }
            series.getOrPut(key) { mutableListOf() }.add(point)
        }
    }
    return series.map { (key, points) -> ProgressSeries(key, points) }
}

internal fun comparisonBarrier(left: ProgressSeries, right: ProgressSeries): String? = when {
    left.points.first().session.key.scope.location != right.points.first().session.key.scope.location -> "Different locations"
    left.key.exercise != right.key.exercise -> "Different movements"
    left.key.day != right.key.day -> "Different scheduled days"
    left.key.intensity != right.key.intensity -> "Different intensities"
    left.key.equipment == null || left.key.equipment != right.key.equipment -> "Equipment differs or is unknown"
    !left.key.comparable || !right.key.comparable -> "Unit or measurement unknown"
    left.key != right.key -> "Different units or protocols"
    left.points.size < 2 || right.points.size < 2 -> "Need two comparable sessions per list"
    left.key.measure == Measure.Assistance && commonAssistedReps(left.endpoints + right.endpoints) == null ->
        "No shared rep count across both trends"
    left.delta() == null || right.delta() == null -> "No comparable endpoints"
    else -> null
}
