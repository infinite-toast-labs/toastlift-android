package dev.toastlabs.toastlift.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Random
import kotlin.math.roundToInt

private fun JSONObject.rows(key: String) = getJSONArray(key).let { list ->
    List(list.length()) { list.getJSONObject(it) }
}

private fun JSONArray.stringOrNull(index: Int) = if (isNull(index)) null else getString(index)
private fun JSONArray.strings(index: Int) = stringOrNull(index)?.split('|').orEmpty()
private fun JSONObject.number(key: String) = if (isNull(key)) null else getDouble(key)
private fun JSONObject.text(key: String) = if (isNull(key)) null else getString(key)

// Preserve long exercise IDs. Some custom IDs exceed the exact range of a Double.
private fun JSONArray.exercise() = GeneratorCatalogExercise(
    getLong(0), getString(1), getString(2), getString(3), getString(4), getString(5),
    stringOrNull(6), stringOrNull(7), getInt(8) == 1, getDouble(9), stringOrNull(10),
    stringOrNull(11), stringOrNull(12), getString(13), getString(14), getString(15), strings(16), strings(17),
)

private fun GeneratorCatalogExercise.detail() = ExerciseDetail(
    ExerciseSummary(id, name, difficulty, bodyRegion, targetMuscleGroup, equipment, secondaryEquipment, mechanics, favorite),
    null, primeMover, secondaryMuscle, tertiaryMuscle, posture, laterality, classification, movementPatterns,
    planesOfMotion, null, null, synonyms = emptyList(),
)

private fun JSONObject.profile() = UserProfile(
    goal = getString("goal_primary"), experience = getString("experience_level"),
    durationMinutes = getInt("default_duration_minutes"), weeklyFrequency = getInt("weekly_frequency_target"),
    splitProgramId = getLong("preferred_split_program_id"), units = getString("units"),
    activeLocationModeId = getLong("active_location_mode_id"), workoutStyle = getString("preferred_workout_style"),
    themePreference = ThemePreference.fromStorageValue(text("theme_preference")),
    smartPickerBodyFilter = SmartPickerMuscleBodyFilter.fromStorageValue(text("smart_picker_body_filter")),
    smartPickerTargetMuscle = text("smart_picker_target_muscle"),
    gymMachineCableBiasEnabled = getBoolean("gym_machine_cable_bias_enabled"),
    trainingFreshnessThresholdDays = getInt("training_freshness_threshold_days"),
    trainingFreshnessMinimumBucketExercises = getInt("training_freshness_min_bucket_exercises"),
)

private fun GeneratorCatalogExercise.logged(
    start: Instant, workout: Long, order: Int, lane: ExerciseIntensityCategory, number: Int,
    target: String, reps: Int, load: Double?, rir: Int?, rpe: Double?, end: Instant?, last: Boolean,
) = HistoricalExerciseSet(
    start, id, name, target, reps, load, true, rir, rpe, targetMuscleGroup, primeMover, secondaryMuscle,
    tertiaryMuscle, mechanics, laterality, classification, movementPatterns, planesOfMotion, equipment,
    number, last, intensityCategory = lane, setCompletedAtUtc = end, performedWorkoutId = workout, exerciseSortOrder = order,
)

private class Checkpoint(input: JSONObject) {
    private val settings = input.getJSONObject("profile")
    val profile = settings.profile()
    val samples = input.rows("responses").map { row ->
        val errors = row.getJSONArray("errors")
        List(errors.length()) { errors.getInt(it) } to row.getInt("rir")
    }
    val location = settings.getString("active_location_mode_name")
    val split = settings.getString("preferred_split_program_name")
    val sequence = splitSequenceForName(split)
    val first = sequence.indexOf(settings.optString("next_focus")).coerceAtLeast(0)
    val start = Instant.parse(input.getString("exported")).atZone(ZoneId.of("America/Chicago"))
        .toLocalDate().with(TemporalAdjusters.next(DayOfWeek.MONDAY)).atTime(10, 0).atZone(ZoneId.of("America/Chicago"))
    val equipment = resolveAvailableEquipmentForGeneration(input.getJSONArray("equipment").let { a ->
        List(a.length()) { a.getString(it) }.toSet()
    })
    val preferences = input.rows("preferences").associate { row ->
        val id = row.getLong("exercise_id")
        id to GeneratorPreferenceState(id, row.getBoolean("is_favorite"), row.getBoolean("is_hidden"),
            row.getBoolean("is_banned"), row.getDouble("preference_score_delta"), row.text("notes"))
    }
    val restrictions = input.rows("restrictions").map {
        GeneratorRestriction(it.getString("restriction_scope"), it.getString("restriction_value"),
            it.getString("severity"), it.text("notes"))
    }
    val catalog = input.getJSONArray("catalog").let { list ->
        List(list.length()) { list.getJSONArray(it).exercise() }.associateBy { it.id }
    }
    val pools = input.getJSONObject("pools").let { pools ->
        val bias = buildGymEquipmentBiasPlan(profile, equipment, targetExerciseCountForDuration(profile.durationMinutes))
        pools.keySet().associateWith { key ->
            val ids = pools.getJSONArray(key)
            limitCandidatesForSelectionWindow(List(ids.length()) { catalog.getValue(ids.getLong(it)) }, bias, 240)
        }
    }
    val history = input.rows("history").map { s ->
        catalog.getValue(s.getLong("id")).logged(
            Instant.parse(s.getString("start")), s.getLong("workout"), s.getInt("order"),
            parseExerciseIntensityCategory(s.text("lane")), s.getInt("number"), s.getString("target"),
            s.getInt("reps"), s.number("load"), s.number("rir")?.toInt(), s.number("rpe"),
            s.text("end")?.let(Instant::parse), s.getBoolean("last") || !s.isNull("set_rir"),
        ).copy(setRir = s.number("set_rir")?.toInt())
    }.sortedByDescending { it.completedAtUtc }

    init {
        require(split == FORMULA_A_SPLIT_PROGRAM_NAME && sequence.size == 6 && profile.weeklyFrequency == 5)
        require(history.all { it.completedAtUtc < start.toInstant() })
    }
}

private enum class Scenario { SAMPLE1, SAMPLE2, SAMPLE3, TAP_RIR, TAP, CAPACITY, CEILING, BOUND }

// A deliberately simple stress model. Capacity changes with calendar time, never because
// the engine requested a higher load. Missing histories are marked separately in the trace.
private class Responses(c: Checkpoint, val scenario: Scenario) {
    private val history = c.history
    private val samples = c.samples
    private val draws = Random(12000L + scenario.name.last().code)
    private val anchors = history.filter { (it.weight ?: 0.0) > 0 && it.actualReps in 1..30 }
        .groupBy { it.exerciseId }.mapValues { (_, sets) ->
            val recent = sets.groupBy { it.completedAtUtc }.values.take(3).map { day ->
                day.maxOf { it.weight!! * (1 + (it.actualReps!! + if (it.effortAppliesToSet) it.lastSetRir ?: 0 else 0) / 30.0) }
            }.sorted()
            recent[recent.size / 2]
        }
    private val capacity = anchors.toMutableMap()
    fun anchored(id: Long) = id in anchors

    fun perform(id: Long, load: Double?, reps: Int, ceiling: Int, count: Int, day: Int): Pair<List<Int>, Int?> {
        if (scenario.name.startsWith("SAMPLE")) {
            val (errors, rir) = samples[draws.nextInt(samples.size)]
            return List(count) { (reps + errors[minOf(it, errors.lastIndex)]).coerceAtLeast(1) } to rir
        }
        if (scenario == Scenario.CEILING) return List(count) { ceiling } to 3
        if (scenario != Scenario.CAPACITY || load == null || load <= 0) {
            return List(count) { reps } to if (scenario == Scenario.TAP_RIR || scenario == Scenario.BOUND) 2 else null
        }
        val base = capacity.getOrPut(id) { load * (1 + (reps + 2) / 30.0) }
        val noise = Random(317L + day * 100003L + id).nextGaussian().coerceIn(-2.0, 2.0)
        val available = base * (1 + 0.002 * day / 5.0 + 0.025 * noise)
        val possible = List(count) { set -> (30 * (available / load - 1) - set).roundToInt().coerceAtLeast(0) }
        return possible.map { minOf(reps, it) } to (possible.last() - reps).coerceIn(0, 4)
    }
}

class PplReplayTest {
    @Test fun simulate() {
        val dir = System.getenv("TOASTLIFT_REPLAY")?.let(::File) ?: return
        val checkpoint = Checkpoint(JSONObject(File(dir, "input.json").readText()))
        val weeks = requireNotNull(System.getenv("WEEKS")).toInt()
        require(weeks >= 27)
        require(checkpoint.samples.isNotEmpty()) { "No rated exercises at recommended loads for resampling" }
        val workers = java.util.concurrent.Executors.newFixedThreadPool(3)
        try {
            Scenario.entries.map { scenario ->
                workers.submit { replay(dir, checkpoint, weeks, scenario) }
            }.forEach { it.get() }
        } finally {
            workers.shutdownNow()
        }
    }

    private fun replay(dir: File, c: Checkpoint, weeks: Int, scenario: Scenario) {
        val facade = WorkoutGenerationFacade()
        val engine = ExercisePrescriptionEngine()
        val history = c.history.toMutableList()
        val response = Responses(c, scenario)
        val random = Random(if (scenario.name.startsWith("SAMPLE")) 61210L + scenario.name.last().digitToInt() else 61211L)
        val baseId = history.maxOf { it.performedWorkoutId!! } + 1
        File(dir, scenario.name + ".jsonl").bufferedWriter().use { writer ->
            repeat(weeks * 5) { day ->
                val date = c.start.plusDays(7L * (day / 5) + listOf(0, 1, 2, 4, 5)[day % 5])
                val now = date.toInstant()
                val raw = c.sequence[(c.first + day) % c.sequence.size]
                val focus = when {
                    raw.startsWith("lower_") -> "lower_body"
                    raw.startsWith("upper_push_") -> "push_day"
                    raw.startsWith("upper_pull_") -> "pull_day"
                    else -> error("Unexpected PPL focus: $raw")
                }
                val lane = exerciseIntensityCategoryForFocusKey(raw)
                val region = if (focus == "lower_body") "Lower Body" else "Upper Body"
                val pool = c.pools.getValue(if (scenario == Scenario.BOUND) "bound $region" else region)
                val plan = facade.generate(WorkoutGenerationRequest(
                    c.profile, c.split, focus, raw, intensityPrescriptionIntentForFocusKey(raw), c.location,
                    c.equipment, pool, history, c.restrictions, c.preferences, emptySet(), random.nextLong(), now,
                ))
                check(plan.exercises.isNotEmpty()) { "No plan. Review repository fallback before using results" }
                check(plan.exercises.distinctBy { it.exerciseId }.size == plan.exercises.size)
                val completed = mutableListOf<HistoricalExerciseSet>()
                var elapsed = 0L
                val rows = plan.exercises.mapIndexed { order, e ->
                    val ex = c.catalog.getValue(e.exerciseId)
                    check(c.preferences[ex.id]?.let { it.banned || it.hidden } != true)
                    val workout = WorkoutExercise(e.exerciseId, e.name, e.bodyRegion, e.targetMuscleGroup, e.equipment,
                        e.setCount, e.repRange, e.restSeconds, e.rationale, e.suggestedWeight, e.overloadStrategy, e.decisionTrace)
                    val rx = engine.prescribe(ExercisePrescriptionRequest(workout, ex.detail(), c.profile, history,
                        plannedLoadTarget = e.suggestedWeight, plannedSetCount = e.setCount, intensityCategory = lane))
                    val target = requireNotNull(rx.recommendedRepCount)
                    val ceiling = e.repRange.substringAfter('-').toInt()
                    check(target in e.repRange.substringBefore('-').toInt()..ceiling)
                    val (reps, rir) = response.perform(ex.id, rx.recommendedWeight, target, ceiling, rx.setCount, day)
                    val last = reps.indexOfLast { it > 0 }
                    reps.forEachIndexed { index, actual ->
                        elapsed += 40L
                        if (actual > 0) completed += ex.logged(now, baseId + day, order, lane, index + 1, e.repRange,
                            actual, rx.recommendedWeight, rir, rir?.let { 10.0 - it }, now.plusSeconds(elapsed), index == last)
                        elapsed += e.restSeconds
                    }
                    JSONObject().put("id", ex.id).put("name", ex.name).put("muscle", ex.targetMuscleGroup)
                        .put("assisted", isCounterweight(ex.name, ex.equipment))
                        .put("equipment", ex.equipment).put("strategy", e.overloadStrategy).put("range", e.repRange)
                        .put("load", rx.recommendedWeight).put("target", target).put("actual", JSONArray(reps))
                        .put("rir", rir).put("source", rx.source.name).put("confidence", rx.confidence)
                        .put("anchored", response.anchored(ex.id)).put("trace", JSONArray(e.decisionTrace))
                }
                check(completed.isNotEmpty())
                history.addAll(0, completed)
                writer.appendLine(JSONObject().put("day", day + 1).put("date", date.toLocalDate().toString())
                    .put("focus", raw).put("lane", lane.name).put("minutes", plan.estimatedMinutes)
                    .put("exercises", JSONArray(rows)).toString())
                if (day % 5 == 4) writer.flush()
            }
        }
    }
}
