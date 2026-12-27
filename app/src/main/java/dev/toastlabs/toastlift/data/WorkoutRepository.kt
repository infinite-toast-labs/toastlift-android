package dev.toastlabs.toastlift.data

import android.database.Cursor
import org.json.JSONArray
import org.json.JSONObject
import java.time.Duration
import java.time.Instant

private const val MAX_LEARNED_RECOMMENDATION_DELTA = 3.0

private fun List<SessionSet>.restoreLegacyEffort(lastRir: Int?): List<SessionSet> {
    if (lastRir == null || any { it.setRir != null }) return this
    val last = indexOfLast { it.completed }
    return mapIndexed { index, set -> if (index == last) set.copy(setRir = lastRir) else set }
}

internal data class ExerciseHistoryRow(
    val completedAtUtc: String,
    val workoutTitle: String,
    val targetReps: String,
    val lastSetRepsInReserve: Int?,
    val lastSetRpe: Double?,
    val setNumber: Int,
    val reps: Int?,
    val weight: Double?,
    val isCompleted: Boolean,
    val startedAtUtc: String = completedAtUtc,
    val intensityCategory: ExerciseIntensityCategory = ExerciseIntensityCategory.STANDARD,
    val assisted: Boolean = false,
    val performedSetId: Long? = null,
    val setRir: Int? = null,
) {
    val workoutOccurredAtUtc: String
        get() = resolveWorkoutOccurrenceAtUtc(startedAtUtc, completedAtUtc)
}

private fun ExerciseHistoryRow.hasLoggedRepSignal(): Boolean =
    isCompleted && (reps ?: 0) > 0

internal data class WeeklyMuscleTargetWorkoutRow(
    val startedAtUtc: String,
    val completedAtUtc: String,
    val exerciseId: Long,
    val completedSetCount: Int,
) {
    val workoutOccurredAtUtc: String
        get() = resolveWorkoutOccurrenceAtUtc(startedAtUtc, completedAtUtc)
}

internal fun buildExerciseHistoryDetail(
    exerciseId: Long,
    fallbackName: String,
    rows: List<ExerciseHistoryRow>,
    prOnly: Boolean,
    intensityFilter: ExerciseIntensityFilter = ExerciseIntensityFilter.ALL,
): ExerciseHistoryDetail {
    val loggedRows = rows.filter { it.hasLoggedRepSignal() }
    if (loggedRows.isEmpty()) {
        return ExerciseHistoryDetail(
            exerciseId = exerciseId,
            exerciseName = fallbackName,
            entries = emptyList(),
            isPrOnlyFilterEnabled = prOnly,
            totalEntries = 0,
            prEntryCount = 0,
            intensityFilter = intensityFilter,
            categoryEntryCount = 0,
        )
    }

    val assisted = loggedRows.first().assisted
    var maxReps = Double.NEGATIVE_INFINITY
    var maxWeight = Double.NEGATIVE_INFINITY
    var maxVolume = Double.NEGATIVE_INFINITY

    val allEntries = loggedRows
        .groupBy { Triple(it.workoutOccurredAtUtc, it.completedAtUtc, it.workoutTitle) }
        .map { (header, sets) ->
            val workingSets = sets
                .sortedBy { it.setNumber }
                .map { row ->
                    val reps = row.reps
                    val weight = row.weight
                    val volume = if (!assisted && reps != null && weight != null) reps * weight else null
                    val repPr = reps != null && reps.toDouble() > maxReps
                    val weightScore = weight?.let { if (assisted) -it else it }
                    val weightPr = weightScore != null && weightScore > maxWeight
                    val volumePr = volume != null && volume > maxVolume
                    if (reps != null && reps.toDouble() > maxReps) maxReps = reps.toDouble()
                    if (weightScore != null) maxWeight = maxOf(maxWeight, weightScore)
                    if (volume != null && volume > maxVolume) maxVolume = volume
                    ExerciseHistorySet(
                        setNumber = row.setNumber,
                        reps = reps,
                        weight = weight,
                        isRepPr = repPr,
                        isWeightPr = weightPr,
                        isVolumePr = volumePr,
                        performedSetId = row.performedSetId,
                        setRir = row.setRir ?: row.lastSetRepsInReserve.takeIf { row.setNumber == sets.maxOf { it.setNumber } },
                    )
                }
            val displayWorkingSets = workingSets.asReversed()
            val estimatedOneRepMax = if (assisted) null else workingSets.mapNotNull { set ->
                val reps = set.reps ?: return@mapNotNull null
                val weight = set.weight ?: return@mapNotNull null
                weight * (1.0 + reps / 30.0)
            }.maxOrNull()
            val hasPersonalRecord = workingSets.any { it.isRepPr || it.isWeightPr || it.isVolumePr }
            ExerciseHistoryEntry(
                completedAtUtc = header.second,
                workoutTitle = header.third,
                targetReps = sets.firstOrNull()?.targetReps.orEmpty(),
                estimatedOneRepMax = estimatedOneRepMax,
                totalVolume = if (assisted) 0.0 else workingSets.sumOf { (it.reps ?: 0) * (it.weight ?: 0.0) },
                bestWeight = if (assisted) workingSets.mapNotNull { it.weight }.minOrNull() ?: 0.0
                else workingSets.maxOfOrNull { it.weight ?: 0.0 } ?: 0.0,
                lastSetRepsInReserve = sets.firstOrNull()?.lastSetRepsInReserve,
                lastSetRpe = sets.firstOrNull()?.lastSetRpe,
                workingSets = displayWorkingSets,
                hasPersonalRecord = hasPersonalRecord,
                assisted = assisted,
                startedAtUtc = header.first,
                intensityCategory = sets.firstOrNull()?.intensityCategory ?: ExerciseIntensityCategory.STANDARD,
            )
        }
        .reversed()

    val categoryEntries = allEntries.filter { intensityFilter.matches(it.intensityCategory) }
    val prEntryCount = categoryEntries.count { it.hasPersonalRecord }
    val entries = if (prOnly) categoryEntries.filter { it.hasPersonalRecord } else categoryEntries

    return ExerciseHistoryDetail(
        exerciseId = exerciseId,
        exerciseName = fallbackName,
        entries = entries,
        isPrOnlyFilterEnabled = prOnly,
        totalEntries = allEntries.size,
        prEntryCount = prEntryCount,
        intensityFilter = intensityFilter,
        categoryEntryCount = categoryEntries.size,
    )
}

internal fun buildExercisePerformanceStats(
    rows: List<ExerciseHistoryRow>,
    recentSessionLimit: Int = 5,
): ExercisePerformanceStats? {
    val weightedRows = rows.filter { row ->
        row.hasLoggedRepSignal() && ((row.weight ?: 0.0) > 0.0 || (row.assisted && row.weight == 0.0))
    }
    if (weightedRows.isEmpty()) return null

    val maxRow = weightedRows.maxWith(
        compareBy<ExerciseHistoryRow> { (it.weight ?: 0.0) * if (it.assisted) -1 else 1 }
            .thenBy { it.reps ?: 0 }
            .thenBy { it.workoutOccurredAtUtc },
    )
    val recentSessionKeys = weightedRows
        .groupBy { it.workoutOccurredAtUtc to it.workoutTitle }
        .keys
        .sortedByDescending { it.first }
        .take(recentSessionLimit.coerceAtLeast(1))
        .toSet()
    val recentWeights = weightedRows
        .filter { row -> row.workoutOccurredAtUtc to row.workoutTitle in recentSessionKeys }
        .mapNotNull(ExerciseHistoryRow::weight)
        .filter { it > 0.0 }
    val previousSessionKey = weightedRows
        .groupBy { it.workoutOccurredAtUtc to it.workoutTitle }
        .keys
        .maxByOrNull { it.first }
    val previousSessionSets = previousSessionKey
        ?.let { sessionKey ->
            val finalNumber = rows.filter { it.hasLoggedRepSignal() && (it.workoutOccurredAtUtc to it.workoutTitle) == sessionKey }
                .maxOf { it.setNumber }
            weightedRows
                .filter { row -> row.workoutOccurredAtUtc to row.workoutTitle == sessionKey }
                .groupBy(ExerciseHistoryRow::setNumber)
                .mapValues { (setNumber, setRows) ->
                    val bestRow = setRows.maxWith(
                        compareBy<ExerciseHistoryRow> { (it.weight ?: 0.0) * if (it.assisted) -1 else 1 }
                            .thenBy { it.reps ?: 0 },
                    )
                    ExercisePreviousSetPerformance(
                        setNumber = setNumber,
                        weight = bestRow.weight ?: 0.0,
                        reps = bestRow.reps ?: 0,
                        repsInReserve = bestRow.setRir ?: bestRow.lastSetRepsInReserve.takeIf { setNumber == finalNumber },
                    )
                }
        }
        ?: emptyMap()
    return ExercisePerformanceStats(
        maxWeight = maxRow.weight ?: 0.0,
        assisted = maxRow.assisted,
        maxWeightReps = maxRow.reps ?: 0,
        averageWeightLastFiveSessions = recentWeights.takeIf { it.isNotEmpty() }?.average(),
        previousSessionSetsBySetNumber = previousSessionSets,
    )
}

internal fun historyReuseRepRange(startingSets: List<WorkoutExerciseSetDraft>): String {
    val explicitTarget = startingSets.firstOrNull { it.targetReps.isNotBlank() }?.targetReps?.trim()
    if (!explicitTarget.isNullOrBlank()) return explicitTarget

    val performedReps = startingSets.mapNotNull { it.reps?.takeIf { reps -> reps > 0 } }
    if (performedReps.isNotEmpty()) {
        val min = performedReps.minOrNull() ?: performedReps.first()
        val max = performedReps.maxOrNull() ?: performedReps.first()
        return if (min == max) min.toString() else "$min-$max"
    }

    val recommendedReps = startingSets.mapNotNull(WorkoutExerciseSetDraft::recommendedReps)
    if (recommendedReps.isNotEmpty()) {
        val min = recommendedReps.minOrNull() ?: recommendedReps.first()
        val max = recommendedReps.maxOrNull() ?: recommendedReps.first()
        return if (min == max) min.toString() else "$min-$max"
    }

    return "8-12"
}

internal fun historyReuseSuggestedWeight(startingSets: List<WorkoutExerciseSetDraft>): Double? {
    return startingSets.lastOrNull { (it.reps ?: 0) > 0 && it.weight != null }?.weight
        ?: startingSets.lastOrNull { it.recommendedWeight != null }?.recommendedWeight
}

internal fun historyReuseRestSeconds(repRange: String): Int {
    val lowerBound = repRange.substringBefore('-').trim().toIntOrNull()
    return when {
        lowerBound == null -> 75
        lowerBound <= 5 -> 120
        lowerBound <= 8 -> 90
        lowerBound <= 12 -> 75
        else -> 60
    }
}

internal fun historyReuseEstimatedMinutes(exercises: List<WorkoutExercise>): Int {
    return exercises.sumOf { exercise ->
        val setCount = exercise.startingSets.size.takeIf { it > 0 } ?: exercise.sets
        maxOf(1, setCount) * 2
    }.coerceAtLeast(5)
}

internal data class HistoryReuseWorkoutHeader(
    val title: String,
    val locationModeId: Long,
    val focusKey: String?,
)

internal fun historyReuseWorkoutPlan(
    header: HistoryReuseWorkoutHeader,
    exercises: List<WorkoutExercise>,
): WorkoutPlan {
    return WorkoutPlan(
        title = header.title,
        subtitle = "History reuse",
        locationModeId = header.locationModeId,
        estimatedMinutes = historyReuseEstimatedMinutes(exercises),
        origin = "history",
        focusKey = header.focusKey,
        exercises = exercises,
    )
}

internal fun distinctTemplateExercises(exercises: List<WorkoutExercise>): List<WorkoutExercise> {
    return exercises.distinctBy { it.exerciseId }
}

internal fun appendDistinctTemplateExercise(
    exercises: List<WorkoutExercise>,
    exercise: WorkoutExercise,
): List<WorkoutExercise> {
    return if (exercises.any { it.exerciseId == exercise.exerciseId }) {
        exercises
    } else {
        exercises + exercise
    }
}

internal data class WorkoutSetCompletionTimestampRow(
    val workoutId: Long,
    val performedExerciseId: Long,
    val completedAtUtc: String?,
)

internal fun computeAverageSetCompletionIntervalsByWorkout(
    rows: List<WorkoutSetCompletionTimestampRow>,
): Map<Long, Int?> {
    val groupedByWorkout = linkedMapOf<Long, LinkedHashMap<Long, MutableList<String?>>>()
    rows.forEach { row ->
        groupedByWorkout
            .getOrPut(row.workoutId) { linkedMapOf() }
            .getOrPut(row.performedExerciseId) { mutableListOf() } += row.completedAtUtc
    }
    return groupedByWorkout.mapValues { (_, exercises) ->
        averageTimeBetweenSetCompletionsSeconds(exercises.values.map { it.toList() })
    }
}

internal fun assembleHistorySummaries(
    rawSummaries: List<HistorySummary>,
    exerciseNamesByWorkoutId: Map<Long, List<String>>,
    averageSetCompletionIntervalsByWorkoutId: Map<Long, Int?>,
    strengthScoreSummary: StrengthScoreSummary? = null,
    limit: Int? = null,
): List<HistorySummary> {
    val ordered = rawSummaries
        .mapNotNull { summary ->
            parseWorkoutOccurrenceAtUtc(summary.startedAtUtc, summary.completedAtUtc)
                ?.let { occurredAt -> occurredAt to summary }
        }
        .sortedWith(
            compareByDescending<Pair<Instant, HistorySummary>> { (occurredAt, _) -> occurredAt }
                .thenByDescending { (_, summary) -> summary.id },
        )
    val selected = if (limit != null) ordered.take(limit.coerceAtLeast(0)) else ordered
    val enriched = selected.map { (_, summary) ->
        summary.copy(
            exerciseNames = exerciseNamesByWorkoutId[summary.id].orEmpty(),
            averageTimeBetweenSetCompletionsSeconds = averageSetCompletionIntervalsByWorkoutId[summary.id],
        )
    }
    return applyStrengthScores(
        history = enriched,
        strengthScoreSummary = strengthScoreSummary,
    )
}

class WorkoutRepository(private val database: ToastLiftDatabase, private val catalogRepository: CatalogRepository) {
    fun saveTemplate(name: String, origin: String, exercises: List<WorkoutExercise>) {
        val distinctExercises = distinctTemplateExercises(exercises)
        if (name.isBlank() || distinctExercises.isEmpty()) return
        val db = database.open()
        val now = Instant.now().toString()
        db.beginTransaction()
        try {
            db.execSQL(
                "INSERT INTO workout_templates (name, origin_type, created_at_utc) VALUES (?, ?, ?)",
                arrayOf(name.trim(), origin, now),
            )
            val templateId = db.rawQuery("SELECT last_insert_rowid()", null).use { cursor ->
                cursor.moveToFirst()
                cursor.getLong(0)
            }
            insertTemplateExercises(db, templateId, distinctExercises)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadTemplates(): List<TemplateSummary> {
        val db = database.open()
        return db.rawQuery(
            """
            SELECT t.template_id, t.name, COUNT(e.template_exercise_id)
            FROM workout_templates t
            LEFT JOIN workout_template_exercises e ON e.template_id = t.template_id
            GROUP BY t.template_id, t.name
            ORDER BY t.created_at_utc DESC
            """.trimIndent(),
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(TemplateSummary(cursor.getLong(0), cursor.getString(1), cursor.getInt(2)))
                }
            }
        }
    }

    fun loadTemplateExerciseIds(): Map<Long, Set<Long>> {
        val db = database.open()
        return db.rawQuery(
            """
            SELECT template_id, exercise_id
            FROM workout_template_exercises
            ORDER BY template_id, sort_order
            """.trimIndent(),
            null,
        ).use { cursor ->
            buildMap<Long, MutableSet<Long>> {
                while (cursor.moveToNext()) {
                    val templateId = cursor.getLong(0)
                    val exerciseId = cursor.getLong(1)
                    getOrPut(templateId) { linkedSetOf() }.add(exerciseId)
                }
            }
        }
    }

    fun loadTemplate(templateId: Long): WorkoutPlan? {
        val db = database.open()
        val header = db.rawQuery(
            "SELECT name, origin_type FROM workout_templates WHERE template_id = ?",
            arrayOf(templateId.toString()),
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            cursor.getString(0) to cursor.getString(1)
        }
        val exerciseRows = db.rawQuery(
            """
            SELECT exercise_id, set_count, rep_range, rest_seconds, rationale
            FROM workout_template_exercises
            WHERE template_id = ?
            ORDER BY sort_order
            """.trimIndent(),
            arrayOf(templateId.toString()),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        Triple(
                            cursor.getLong(0),
                            cursor.getInt(1) to cursor.getString(2),
                            cursor.getInt(3) to cursor.getString(4),
                        ),
                    )
                }
            }
        }
        val summaries = catalogRepository.searchExercisesByIds(exerciseRows.map { it.first })
        val byId = summaries.associateBy { it.id }
        val workoutExercises = exerciseRows.mapNotNull { (exerciseId, setAndRep, restAndRationale) ->
            val summary = byId[exerciseId] ?: return@mapNotNull null
            WorkoutExercise(
                exerciseId = summary.id,
                name = summary.name,
                bodyRegion = summary.bodyRegion,
                targetMuscleGroup = summary.targetMuscleGroup,
                equipment = summary.equipment,
                sets = setAndRep.first,
                repRange = setAndRep.second,
                restSeconds = restAndRationale.first,
                rationale = restAndRationale.second,
            )
        }
        return WorkoutPlan(
            title = header.first,
            subtitle = "Saved ${header.second.replaceFirstChar { it.uppercase() }} template",
            locationModeId = 1L,
            estimatedMinutes = workoutExercises.sumOf { it.sets * 2 },
            origin = "template",
            exercises = workoutExercises,
        )
    }

    fun loadEditableTemplate(templateId: Long): EditableTemplate? {
        val db = database.open()
        val header = db.rawQuery(
            "SELECT name, origin_type FROM workout_templates WHERE template_id = ?",
            arrayOf(templateId.toString()),
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            cursor.getString(0) to cursor.getString(1)
        }
        val exercises = loadTemplateExercises(templateId)
        return EditableTemplate(
            id = templateId,
            name = header.first,
            origin = header.second,
            exercises = exercises,
        )
    }

    fun renameTemplate(templateId: Long, name: String) {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) return
        database.open().execSQL(
            "UPDATE workout_templates SET name = ? WHERE template_id = ?",
            arrayOf(trimmedName, templateId),
        )
    }

    fun updateTemplate(templateId: Long, name: String, origin: String, exercises: List<WorkoutExercise>) {
        val trimmedName = name.trim()
        val distinctExercises = distinctTemplateExercises(exercises)
        if (trimmedName.isBlank() || distinctExercises.isEmpty()) return
        val db = database.open()
        db.beginTransaction()
        try {
            db.execSQL(
                "UPDATE workout_templates SET name = ?, origin_type = ? WHERE template_id = ?",
                arrayOf(trimmedName, origin, templateId),
            )
            db.execSQL(
                "DELETE FROM workout_template_exercises WHERE template_id = ?",
                arrayOf(templateId),
            )
            insertTemplateExercises(db, templateId, distinctExercises)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun deleteTemplate(templateId: Long) {
        database.open().execSQL(
            "DELETE FROM workout_templates WHERE template_id = ?",
            arrayOf(templateId),
        )
    }

    fun saveCompletedWorkout(
        session: ActiveSession,
        abFlags: CompletedWorkoutAbFlags? = null,
    ): Long? {
        val db = database.open()
        val completedAt = Instant.now()
        val durationSeconds = session.elapsedDurationSeconds(completedAt).coerceAtLeast(60)
        if (session.exercises.isEmpty()) return null

        val workoutId: Long
        db.beginTransaction()
        try {
            db.execSQL(
                """
                INSERT INTO performed_workouts (
                    title, origin_type, location_mode_id, focus_key, started_at_utc, completed_at_utc,
                    actual_duration_seconds, ab_flags_snapshot_json, completion_receipt_snapshot_json
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(
                    session.title,
                    session.origin,
                    session.locationModeId,
                    session.focusKey,
                    session.startedAtUtc,
                    completedAt.toString(),
                    durationSeconds,
                    serializeCompletedWorkoutAbFlags(abFlags),
                    null,
                ),
            )
            workoutId = db.rawQuery("SELECT last_insert_rowid()", null).use { cursor ->
                cursor.moveToFirst()
                cursor.getLong(0)
            }
            session.exercises.forEachIndexed { index, exercise ->
                db.execSQL(
                    """
                    INSERT INTO performed_exercises (
                        performed_workout_id, sort_order, exercise_id, exercise_name,
                        last_set_reps_in_reserve, last_set_rpe, intensity_category
                    )
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf(
                        workoutId,
                        index,
                        exercise.exerciseId,
                        exercise.name,
                        exercise.lastSetRepsInReserve,
                        exercise.lastSetRepsInReserve?.let { 10 - it.toDouble() },
                        exercise.intensityCategory.storageKey,
                    ),
                )
                val performedExerciseId = db.rawQuery("SELECT last_insert_rowid()", null).use { cursor ->
                    cursor.moveToFirst()
                    cursor.getLong(0)
                }
                exercise.sets.forEach { set ->
                    db.execSQL(
                        """
                        INSERT INTO performed_sets (
                            performed_exercise_id, set_number, target_reps, recommended_reps,
                            recommended_weight_value, actual_reps, weight_value, is_completed,
                            recommendation_source, recommendation_confidence, completed_at_utc, work_unit_values_json, set_rir
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                        arrayOf(
                            performedExerciseId,
                            set.setNumber,
                            set.targetReps,
                            set.recommendedReps,
                            set.recommendedWeight.toDoubleOrNull(),
                            set.reps.toIntOrNull(),
                            set.weight.toDoubleOrNull(),
                            if (set.completed) 1 else 0,
                            set.recommendationSource.name,
                            set.recommendationConfidence,
                            set.completedAtUtc,
                            encodeWorkUnitValues(set.workUnitValues),
                            set.setRir.takeIf { set.completed },
                        ),
                    )
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return workoutId
    }

    fun recordGeneratedWorkoutFeedbackSignal(
        workout: WorkoutPlan,
        exercise: WorkoutExercise,
        signalType: WorkoutFeedbackSignalType,
    ) {
        recordWorkoutFeedbackSignal(
            workoutOrigin = workout.origin,
            workoutTitle = workout.title,
            workoutFocusKey = workout.focusKey,
            sessionStartedAtUtc = null,
            exerciseId = exercise.exerciseId,
            exerciseName = exercise.name,
            signalType = signalType,
        )
    }

    fun recordActiveSessionFeedbackSignal(
        session: ActiveSession,
        exercise: SessionExercise,
        signalType: WorkoutFeedbackSignalType,
    ) {
        recordWorkoutFeedbackSignal(
            workoutOrigin = session.origin,
            workoutTitle = session.title,
            workoutFocusKey = session.focusKey,
            sessionStartedAtUtc = session.startedAtUtc,
            exerciseId = exercise.exerciseId,
            exerciseName = exercise.name,
            signalType = signalType,
        )
    }

    fun recordSkippedExerciseFeedback(prompt: SkippedExerciseFeedbackPrompt, signalType: WorkoutFeedbackSignalType) {
        recordWorkoutFeedbackSignal(
            workoutOrigin = prompt.workoutOrigin,
            workoutTitle = prompt.workoutTitle,
            workoutFocusKey = prompt.workoutFocusKey,
            sessionStartedAtUtc = prompt.sessionStartedAtUtc,
            exerciseId = prompt.exerciseId,
            exerciseName = prompt.exerciseName,
            signalType = signalType,
        )
    }

    fun saveActiveSession(session: ActiveSession, selectedExerciseIndex: Int?, templateSnapshot: JSONObject? = null) {
        val db = database.open()
        db.beginTransaction()
        try {
            if (templateSnapshot != null) {
                ExerciseTemplateStore.write(db, "session/${session.startedAtUtc}", templateSnapshot)
            }
            db.execSQL("DELETE FROM active_workouts")
            db.execSQL(
                """
                INSERT INTO active_workouts (
                    active_workout_id, title, origin_type, location_mode_id, started_at_utc, focus_key,
                    intensity_category, subtitle, estimated_minutes, session_format, selected_exercise_index,
                    is_paused, paused_at_utc, accumulated_paused_seconds
                ) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(
                    session.title,
                    session.origin,
                    session.locationModeId,
                    session.startedAtUtc,
                    session.focusKey,
                    session.intensityCategory?.storageKey,
                    session.subtitle,
                    session.estimatedMinutes,
                    session.sessionFormat,
                    selectedExerciseIndex,
                    if (session.isPaused) 1 else 0,
                    session.pausedAtUtc,
                    session.accumulatedPausedSeconds,
                ),
            )
            session.exercises.forEachIndexed { index, exercise ->
                db.execSQL(
                    """
                    INSERT INTO active_exercises (
                        active_workout_id, sort_order, exercise_id, exercise_name, body_region,
                        target_muscle_group, equipment, rest_seconds, notes, last_set_reps_in_reserve,
                        completion_sequence, fruit_icon, intensity_category
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf(
                        1,
                        index,
                        exercise.exerciseId,
                        exercise.name,
                        exercise.bodyRegion,
                        exercise.targetMuscleGroup,
                        exercise.equipment,
                        exercise.restSeconds,
                        exercise.notes,
                        exercise.lastSetRepsInReserve,
                        exercise.completionSequence,
                        exercise.fruitIcon,
                        exercise.intensityCategory.storageKey,
                    ),
                )
                val activeExerciseId = db.rawQuery("SELECT last_insert_rowid()", null).use { cursor ->
                    cursor.moveToFirst()
                    cursor.getLong(0)
                }
                exercise.sets.forEach { set ->
                    db.execSQL(
                        """
                        INSERT INTO active_sets (
                            active_exercise_id, set_stable_id, set_number, target_reps, recommended_reps,
                            recommended_weight_value, actual_reps, weight_value, is_completed,
                            recommendation_source, recommendation_confidence, completed_at_utc, work_unit_values_json, set_rir
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                        arrayOf(
                            activeExerciseId,
                            set.id,
                            set.setNumber,
                            set.targetReps,
                            set.recommendedReps,
                            set.recommendedWeight,
                            set.reps,
                            set.weight,
                            if (set.completed) 1 else 0,
                            set.recommendationSource.name,
                            set.recommendationConfidence,
                            set.completedAtUtc,
                            encodeWorkUnitValues(set.workUnitValues),
                            set.setRir.takeIf { set.completed },
                        ),
                    )
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadActiveSession(): PersistedActiveSessionState? {
        val db = database.open()
        val header = db.rawQuery(
            """
            SELECT
                title,
                origin_type,
                location_mode_id,
                started_at_utc,
                focus_key,
                intensity_category,
                subtitle,
                estimated_minutes,
                session_format,
                selected_exercise_index,
                is_paused,
                paused_at_utc,
                accumulated_paused_seconds
            FROM active_workouts
            WHERE active_workout_id = 1
            """.trimIndent(),
            null,
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            ActiveSession(
                title = cursor.getString(0),
                origin = cursor.getString(1),
                locationModeId = cursor.getLong(2),
                startedAtUtc = cursor.getString(3),
                focusKey = cursor.getString(4),
                intensityCategory = parseOptionalExerciseIntensityCategory(cursor.getStringOrNull(5)),
                subtitle = cursor.getString(6).orEmpty(),
                estimatedMinutes = if (cursor.isNull(7)) null else cursor.getInt(7),
                sessionFormat = cursor.getStringOrNull(8),
                exercises = emptyList(),
                isPaused = cursor.getInt(10) == 1,
                pausedAtUtc = cursor.getStringOrNull(11),
                accumulatedPausedSeconds = cursor.getInt(12),
            ) to if (cursor.isNull(9)) null else cursor.getInt(9)
        }
        val exercises = db.rawQuery(
            """
            SELECT active_exercise_id, exercise_id, exercise_name, body_region, target_muscle_group,
                   equipment, rest_seconds, notes, last_set_reps_in_reserve, completion_sequence,
                   fruit_icon, COALESCE(intensity_category, 'STANDARD')
            FROM active_exercises
            WHERE active_workout_id = 1
            ORDER BY sort_order
            """.trimIndent(),
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val activeExerciseId = cursor.getLong(0)
                    val sets = db.rawQuery(
                        """
                        SELECT
                            set_stable_id,
                            set_number,
                            target_reps,
                            recommended_reps,
                            recommended_weight_value,
                            actual_reps,
                            weight_value,
                            is_completed,
                            recommendation_source,
                            recommendation_confidence,
                            completed_at_utc,
                            work_unit_values_json, set_rir
                        FROM active_sets
                        WHERE active_exercise_id = ?
                        ORDER BY set_number
                        """.trimIndent(),
                        arrayOf(activeExerciseId.toString()),
                    ).use { setCursor ->
                        buildList {
                            while (setCursor.moveToNext()) {
                                add(
                                    SessionSet(
                                        id = setCursor.getLong(0),
                                        setNumber = setCursor.getInt(1),
                                        targetReps = setCursor.getString(2),
                                        recommendedReps = if (setCursor.isNull(3)) null else setCursor.getInt(3),
                                        recommendedWeight = setCursor.getString(4),
                                        reps = setCursor.getString(5),
                                        weight = setCursor.getString(6),
                                        completed = setCursor.getInt(7) == 1,
                                        recommendationSource = recommendationSourceFromStorage(setCursor.getStringOrNull(8)),
                                        recommendationConfidence = if (setCursor.isNull(9)) null else setCursor.getDouble(9),
                                        completedAtUtc = setCursor.getStringOrNull(10),
                                        workUnitValues = decodeWorkUnitValues(setCursor.getStringOrNull(11)),
                                        setRir = if (setCursor.isNull(12)) null else setCursor.getInt(12),
                                    ),
                                )
                            }
                        }
                    }
                    add(
                        SessionExercise(
                            exerciseId = cursor.getLong(1),
                            name = cursor.getString(2),
                            bodyRegion = cursor.getString(3),
                            targetMuscleGroup = cursor.getString(4),
                            equipment = cursor.getString(5),
                            restSeconds = cursor.getInt(6),
                            completionSequence = if (cursor.isNull(9)) null else cursor.getInt(9),
                            lastSetRepsInReserve = if (cursor.isNull(8)) null else cursor.getInt(8),
                            notes = cursor.getString(7),
                            fruitIcon = cursor.getStringOrNull(10),
                            intensityCategory = parseExerciseIntensityCategory(cursor.getStringOrNull(11)),
                            workUnits = catalogRepository.loadExerciseWorkUnits(cursor.getLong(1)),
                            sets = sets.restoreLegacyEffort(if (cursor.isNull(8)) null else cursor.getInt(8)),
                        ),
                    )
                }
            }
        }
        return PersistedActiveSessionState(
            session = header.first.copy(exercises = exercises),
            selectedExerciseIndex = header.second,
        )
    }

    fun clearActiveSession() {
        val db = database.open()
        db.execSQL("DELETE FROM active_workout_bounties")
        db.execSQL("DELETE FROM active_workouts")
    }

    fun loadActiveBounty(): ActiveWorkoutBounty? {
        return database.open().rawQuery(
            """
            SELECT bounty_id, bounty_type, title, family, rarity, resolution_scope,
                   session_started_at_utc, exercise_id, exercise_name, target_set_id,
                   target_set_number, created_at_utc, guidance, proof_prompt, flavor_text,
                   source_completed_at_utc, lower_rest_seconds, upper_rest_seconds, art_seed
            FROM active_workout_bounties
            WHERE active_bounty_id = 1
            """.trimIndent(),
            null,
        ).use { cursor ->
            if (!cursor.moveToFirst()) {
                null
            } else {
                ActiveWorkoutBounty(
                    bountyId = cursor.getString(0),
                    type = BountyType.fromStorageKey(cursor.getString(1)),
                    title = cursor.getString(2),
                    family = BountyCardFamily.fromStorageKey(cursor.getString(3)),
                    rarity = BountyCardRarity.fromStorageKey(cursor.getString(4)),
                    resolutionScope = BountyResolutionScope.fromStorageKey(cursor.getString(5)),
                    sessionStartedAtUtc = cursor.getString(6),
                    exerciseId = cursor.getLong(7),
                    exerciseName = cursor.getString(8),
                    targetSetId = if (cursor.isNull(9)) null else cursor.getLong(9),
                    targetSetNumber = if (cursor.isNull(10)) null else cursor.getInt(10),
                    createdAtUtc = cursor.getString(11),
                    guidance = cursor.getString(12),
                    proofPrompt = cursor.getString(13),
                    flavorText = cursor.getString(14),
                    sourceCompletedAtUtc = cursor.getStringOrNull(15),
                    lowerRestSeconds = if (cursor.isNull(16)) null else cursor.getInt(16),
                    upperRestSeconds = if (cursor.isNull(17)) null else cursor.getInt(17),
                    artSeed = cursor.getString(18),
                )
            }
        }
    }

    fun saveActiveBounty(bounty: ActiveWorkoutBounty?) {
        val db = database.open()
        if (bounty == null) {
            db.execSQL("DELETE FROM active_workout_bounties")
            return
        }
        db.execSQL(
            """
            INSERT OR REPLACE INTO active_workout_bounties (
                active_bounty_id, bounty_id, bounty_type, title, family, rarity, resolution_scope,
                session_started_at_utc, exercise_id, exercise_name, target_set_id, target_set_number,
                created_at_utc, guidance, proof_prompt, flavor_text, source_completed_at_utc,
                lower_rest_seconds, upper_rest_seconds, art_seed
            ) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            arrayOf(
                bounty.bountyId,
                bounty.type.storageKey,
                bounty.title,
                bounty.family.storageKey,
                bounty.rarity.storageKey,
                bounty.resolutionScope.storageKey,
                bounty.sessionStartedAtUtc,
                bounty.exerciseId,
                bounty.exerciseName,
                bounty.targetSetId,
                bounty.targetSetNumber,
                bounty.createdAtUtc,
                bounty.guidance,
                bounty.proofPrompt,
                bounty.flavorText,
                bounty.sourceCompletedAtUtc,
                bounty.lowerRestSeconds,
                bounty.upperRestSeconds,
                bounty.artSeed,
            ),
        )
    }

    fun saveEarnedBountyCard(card: EarnedBountyCard): EarnedBountyCard {
        val db = database.open()
        db.execSQL(
            """
            INSERT INTO earned_bounty_cards (
                bounty_id, bounty_type, title, family, rarity, resolution_scope,
                earned_at_utc, session_started_at_utc, workout_id, exercise_id, exercise_name,
                proof_line, flavor_text, art_seed, source_set_number
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """.trimIndent(),
            arrayOf(
                card.bountyId,
                card.bountyType.storageKey,
                card.title,
                card.family.storageKey,
                card.rarity.storageKey,
                card.resolutionScope.storageKey,
                card.earnedAtUtc,
                card.sessionStartedAtUtc,
                card.workoutId,
                card.exerciseId,
                card.exerciseName,
                card.proofLine,
                card.flavorText,
                card.artSeed,
                card.sourceSetNumber,
            ),
        )
        val cardId = db.rawQuery("SELECT last_insert_rowid()", null).use { cursor ->
            cursor.moveToFirst()
            cursor.getLong(0)
        }
        return card.copy(cardId = cardId)
    }

    fun linkEarnedBountyCardsToWorkout(sessionStartedAtUtc: String, workoutId: Long) {
        database.open().execSQL(
            """
            UPDATE earned_bounty_cards
            SET workout_id = ?
            WHERE session_started_at_utc = ? AND workout_id IS NULL
            """.trimIndent(),
            arrayOf(workoutId, sessionStartedAtUtc),
        )
    }

    fun loadEarnedBountyCards(): List<EarnedBountyCard> {
        return database.open().rawQuery(
            """
            SELECT card_id, bounty_id, bounty_type, title, family, rarity, resolution_scope,
                   earned_at_utc, session_started_at_utc, workout_id, exercise_id, exercise_name,
                   proof_line, flavor_text, art_seed, source_set_number
            FROM earned_bounty_cards
            ORDER BY earned_at_utc DESC, card_id DESC
            """.trimIndent(),
            null,
        ).use(::readEarnedBountyCards)
    }

    fun countEarnedBountyCardsForSession(sessionStartedAtUtc: String): Int {
        return database.open().rawQuery(
            """
            SELECT COUNT(*)
            FROM earned_bounty_cards
            WHERE session_started_at_utc = ?
            """.trimIndent(),
            arrayOf(sessionStartedAtUtc),
        ).use { cursor ->
            if (!cursor.moveToFirst()) 0 else cursor.getInt(0)
        }
    }

    private fun readEarnedBountyCards(cursor: Cursor): List<EarnedBountyCard> {
        return buildList {
            while (cursor.moveToNext()) {
                add(
                    EarnedBountyCard(
                        cardId = cursor.getLong(0),
                        bountyId = cursor.getString(1),
                        bountyType = BountyType.fromStorageKey(cursor.getString(2)),
                        title = cursor.getString(3),
                        family = BountyCardFamily.fromStorageKey(cursor.getString(4)),
                        rarity = BountyCardRarity.fromStorageKey(cursor.getString(5)),
                        resolutionScope = BountyResolutionScope.fromStorageKey(cursor.getString(6)),
                        earnedAtUtc = cursor.getString(7),
                        sessionStartedAtUtc = cursor.getString(8),
                        workoutId = if (cursor.isNull(9)) null else cursor.getLong(9),
                        exerciseId = cursor.getLong(10),
                        exerciseName = cursor.getString(11),
                        proofLine = cursor.getString(12),
                        flavorText = cursor.getString(13),
                        artSeed = cursor.getString(14),
                        sourceSetNumber = if (cursor.isNull(15)) null else cursor.getInt(15),
                    ),
                )
            }
        }
    }

    fun saveAbandonedWorkout(session: ActiveSession) {
        val db = database.open()
        db.beginTransaction()
        try {
            db.execSQL("DELETE FROM abandoned_workouts")
            db.execSQL(
                """
                INSERT INTO abandoned_workouts (
                    abandoned_workout_id, title, origin_type, location_mode_id, started_at_utc, focus_key,
                    intensity_category, subtitle, estimated_minutes, session_format, is_paused, paused_at_utc,
                    accumulated_paused_seconds
                ) VALUES (1, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(
                    session.title,
                    session.origin,
                    session.locationModeId,
                    session.startedAtUtc,
                    session.focusKey,
                    session.intensityCategory?.storageKey,
                    session.subtitle,
                    session.estimatedMinutes,
                    session.sessionFormat,
                    if (session.isPaused) 1 else 0,
                    session.pausedAtUtc,
                    session.accumulatedPausedSeconds,
                ),
            )
            session.exercises.forEachIndexed { index, exercise ->
                db.execSQL(
                    """
                    INSERT INTO abandoned_exercises (
                        abandoned_workout_id, sort_order, exercise_id, exercise_name, body_region,
                        target_muscle_group, equipment, rest_seconds, notes, last_set_reps_in_reserve,
                        fruit_icon, intensity_category
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """.trimIndent(),
                    arrayOf(
                        1,
                        index,
                        exercise.exerciseId,
                        exercise.name,
                        exercise.bodyRegion,
                        exercise.targetMuscleGroup,
                        exercise.equipment,
                        exercise.restSeconds,
                        exercise.notes,
                        exercise.lastSetRepsInReserve,
                        exercise.fruitIcon,
                        exercise.intensityCategory.storageKey,
                    ),
                )
                val abandonedExerciseId = db.rawQuery("SELECT last_insert_rowid()", null).use { cursor ->
                    cursor.moveToFirst()
                    cursor.getLong(0)
                }
                exercise.sets.forEach { set ->
                    db.execSQL(
                        """
                        INSERT INTO abandoned_sets (
                            abandoned_exercise_id, set_stable_id, set_number, target_reps, recommended_reps,
                            recommended_weight_value, actual_reps, weight_value, is_completed,
                            recommendation_source, recommendation_confidence, completed_at_utc, work_unit_values_json, set_rir
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                        """.trimIndent(),
                        arrayOf(
                            abandonedExerciseId,
                            set.id,
                            set.setNumber,
                            set.targetReps,
                            set.recommendedReps,
                            set.recommendedWeight,
                            set.reps,
                            set.weight,
                            if (set.completed) 1 else 0,
                            set.recommendationSource.name,
                            set.recommendationConfidence,
                            set.completedAtUtc,
                            encodeWorkUnitValues(set.workUnitValues),
                            set.setRir.takeIf { set.completed },
                        ),
                    )
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadAbandonedWorkout(): ActiveSession? {
        val db = database.open()
        val header = db.rawQuery(
            """
            SELECT
                title,
                origin_type,
                location_mode_id,
                started_at_utc,
                focus_key,
                intensity_category,
                subtitle,
                estimated_minutes,
                session_format,
                is_paused,
                paused_at_utc,
                accumulated_paused_seconds
            FROM abandoned_workouts
            WHERE abandoned_workout_id = 1
            """.trimIndent(),
            null,
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            listOf(
                cursor.getString(0),
                cursor.getString(1),
                cursor.getLong(2).toString(),
                cursor.getString(3),
                cursor.getString(4),
                cursor.getStringOrNull(5).orEmpty(),
                cursor.getString(6).orEmpty(),
                if (cursor.isNull(7)) "" else cursor.getInt(7).toString(),
                cursor.getStringOrNull(8).orEmpty(),
                if (cursor.getInt(9) == 1) "1" else "0",
                cursor.getStringOrNull(10).orEmpty(),
                cursor.getInt(11).toString(),
            )
        }
        val exercises = db.rawQuery(
            """
            SELECT abandoned_exercise_id, exercise_id, exercise_name, body_region, target_muscle_group,
                   equipment, rest_seconds, notes, last_set_reps_in_reserve, fruit_icon,
                   COALESCE(intensity_category, 'STANDARD')
            FROM abandoned_exercises
            WHERE abandoned_workout_id = 1
            ORDER BY sort_order
            """.trimIndent(),
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val abandonedExerciseId = cursor.getLong(0)
                    val sets = db.rawQuery(
                        """
                        SELECT
                            set_stable_id,
                            set_number,
                            target_reps,
                            recommended_reps,
                            recommended_weight_value,
                            actual_reps,
                            weight_value,
                            is_completed,
                            recommendation_source,
                            recommendation_confidence,
                            completed_at_utc,
                            work_unit_values_json, set_rir
                        FROM abandoned_sets
                        WHERE abandoned_exercise_id = ?
                        ORDER BY set_number
                        """.trimIndent(),
                        arrayOf(abandonedExerciseId.toString()),
                    ).use { setCursor ->
                        buildList {
                            while (setCursor.moveToNext()) {
                                add(
                                    SessionSet(
                                        id = setCursor.getLong(0),
                                        setNumber = setCursor.getInt(1),
                                        targetReps = setCursor.getString(2),
                                        recommendedReps = if (setCursor.isNull(3)) null else setCursor.getInt(3),
                                        recommendedWeight = setCursor.getString(4),
                                        reps = setCursor.getString(5),
                                        weight = setCursor.getString(6),
                                        completed = setCursor.getInt(7) == 1,
                                        recommendationSource = recommendationSourceFromStorage(setCursor.getStringOrNull(8)),
                                        recommendationConfidence = if (setCursor.isNull(9)) null else setCursor.getDouble(9),
                                        completedAtUtc = setCursor.getStringOrNull(10),
                                        workUnitValues = decodeWorkUnitValues(setCursor.getStringOrNull(11)),
                                        setRir = if (setCursor.isNull(12)) null else setCursor.getInt(12),
                                    ),
                                )
                            }
                        }
                    }
                    add(
                        SessionExercise(
                            exerciseId = cursor.getLong(1),
                            name = cursor.getString(2),
                            bodyRegion = cursor.getString(3),
                            targetMuscleGroup = cursor.getString(4),
                            equipment = cursor.getString(5),
                            restSeconds = cursor.getInt(6),
                            lastSetRepsInReserve = if (cursor.isNull(8)) null else cursor.getInt(8),
                            notes = cursor.getString(7),
                            fruitIcon = cursor.getStringOrNull(9),
                            intensityCategory = parseExerciseIntensityCategory(cursor.getStringOrNull(10)),
                            workUnits = catalogRepository.loadExerciseWorkUnits(cursor.getLong(1)),
                            sets = sets.restoreLegacyEffort(if (cursor.isNull(8)) null else cursor.getInt(8)),
                        ),
                    )
                }
            }
        }
        return ActiveSession(
            title = header[0],
            origin = header[1],
            locationModeId = header[2].toLong(),
            startedAtUtc = header[3],
            focusKey = header[4],
            intensityCategory = parseOptionalExerciseIntensityCategory(header[5]),
            subtitle = header[6],
            estimatedMinutes = header[7].toIntOrNull(),
            sessionFormat = header[8].ifBlank { null },
            exercises = exercises,
            isPaused = header[9] == "1",
            pausedAtUtc = header[10].ifBlank { null },
            accumulatedPausedSeconds = header[11].toIntOrNull() ?: 0,
        )
    }

    fun clearAbandonedWorkout() {
        database.open().execSQL("DELETE FROM abandoned_workouts")
    }

    fun loadHistory(strengthScoreSummary: StrengthScoreSummary? = null): List<HistorySummary> {
        val db = database.open()
        val rawSummaries = db.rawQuery(
            """
            SELECT
                pw.performed_workout_id,
                pw.title,
                pw.origin_type,
                pw.completed_at_utc,
                pw.started_at_utc,
                pw.actual_duration_seconds,
                COALESCE(SUM(
                    CASE
                        WHEN ${loggedRepSignalClause()} AND NOT ($counterweightSql) THEN ps.actual_reps * COALESCE(ps.weight_value, 0)
                        ELSE 0
                    END
                ), 0),
                COUNT(DISTINCT CASE WHEN ${loggedRepSignalClause()} THEN pe.performed_exercise_id END) AS logged_exercise_count,
                COUNT(CASE WHEN ${loggedRepSignalClause()} THEN ps.performed_set_id END) AS logged_set_count,
                pw.focus_key,
                pw.completion_receipt_snapshot_json
            FROM performed_workouts pw
            LEFT JOIN performed_exercises pe ON pe.performed_workout_id = pw.performed_workout_id
            LEFT JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            GROUP BY
                pw.performed_workout_id,
                pw.title,
                pw.origin_type,
                pw.completed_at_utc,
                pw.started_at_utc,
                pw.actual_duration_seconds,
                pw.focus_key,
                pw.completion_receipt_snapshot_json
            HAVING logged_exercise_count > 0
            """.trimIndent(),
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val workoutId = cursor.getLong(0)
                    add(
                        HistorySummary(
                            id = workoutId,
                            title = cursor.getString(1),
                            origin = cursor.getString(2),
                            completedAtUtc = cursor.getString(3),
                            startedAtUtc = cursor.getString(4),
                            durationSeconds = cursor.getInt(5),
                            totalVolume = cursor.getDouble(6),
                            exerciseCount = cursor.getInt(7),
                            setCount = cursor.getInt(8),
                            exerciseNames = emptyList(),
                            focusKey = cursor.getStringOrNull(9),
                            completionReceipt = deserializeCompletionReceiptSnapshot(cursor.getStringOrNull(10)),
                            averageTimeBetweenSetCompletionsSeconds = null,
                        ),
                    )
                }
            }
        }
        if (rawSummaries.isEmpty()) return emptyList()
        val exerciseNamesByWorkoutId = loadExerciseNamesByWorkout(db)
        val averageSetCompletionIntervalsByWorkoutId = loadAverageSetCompletionIntervalSecondsByWorkout(db)
        return assembleHistorySummaries(
            rawSummaries = rawSummaries,
            exerciseNamesByWorkoutId = exerciseNamesByWorkoutId,
            averageSetCompletionIntervalsByWorkoutId = averageSetCompletionIntervalsByWorkoutId,
            strengthScoreSummary = strengthScoreSummary,
        )
    }

    fun loadHistoryWorkoutMetrics(): List<HistoryWorkoutMetric> {
        val db = database.open()
        return db.rawQuery(
            """
            SELECT
                pw.performed_workout_id,
                pw.completed_at_utc,
                pw.started_at_utc,
                pw.actual_duration_seconds,
                COALESCE(SUM(
                    CASE
                        WHEN ${loggedRepSignalClause()} AND NOT ($counterweightSql) THEN ps.actual_reps * COALESCE(ps.weight_value, 0)
                        ELSE 0
                    END
                ), 0),
                COUNT(DISTINCT CASE WHEN ${loggedRepSignalClause()} THEN pe.performed_exercise_id END) AS logged_exercise_count,
                COUNT(CASE WHEN ${loggedRepSignalClause()} THEN ps.performed_set_id END) AS logged_set_count
            FROM performed_workouts pw
            LEFT JOIN performed_exercises pe ON pe.performed_workout_id = pw.performed_workout_id
            LEFT JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            GROUP BY
                pw.performed_workout_id,
                pw.completed_at_utc,
                pw.started_at_utc,
                pw.actual_duration_seconds
            HAVING logged_exercise_count > 0
            ORDER BY pw.started_at_utc DESC
            """.trimIndent(),
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        HistoryWorkoutMetric(
                            id = cursor.getLong(0),
                            completedAtUtc = cursor.getString(1),
                            startedAtUtc = cursor.getString(2),
                            durationSeconds = cursor.getInt(3),
                            totalVolume = cursor.getDouble(4),
                            exerciseCount = cursor.getInt(5),
                            setCount = cursor.getInt(6),
                        ),
                    )
                }
            }
        }
    }

    internal fun loadWeeklyMuscleTargetRows(sinceStartedAtUtcInclusive: String): List<WeeklyMuscleTargetWorkoutRow> {
        val db = database.open()
        val sinceInstant = Instant.parse(sinceStartedAtUtcInclusive)
        val rows = db.rawQuery(
            """
            SELECT
                pw.started_at_utc,
                pw.completed_at_utc,
                pe.exercise_id,
                COALESCE(SUM(CASE WHEN ${loggedRepSignalClause()} THEN 1 ELSE 0 END), 0) AS completed_set_count
            FROM performed_workouts pw
            INNER JOIN performed_exercises pe ON pe.performed_workout_id = pw.performed_workout_id
            INNER JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE pw.started_at_utc >= ? OR pw.completed_at_utc >= ?
            GROUP BY pw.started_at_utc, pw.completed_at_utc, pe.exercise_id
            HAVING completed_set_count > 0
            ORDER BY pw.started_at_utc DESC
            """.trimIndent(),
            arrayOf(sinceStartedAtUtcInclusive, sinceStartedAtUtcInclusive),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        WeeklyMuscleTargetWorkoutRow(
                            startedAtUtc = cursor.getString(0),
                            completedAtUtc = cursor.getString(1),
                            exerciseId = cursor.getLong(2),
                            completedSetCount = cursor.getInt(3),
                        ),
                    )
                }
            }
        }
        return rows.filter { row ->
            parseWorkoutOccurrenceAtUtc(row.startedAtUtc, row.completedAtUtc)
                ?.let { occurredAt -> !occurredAt.isBefore(sinceInstant) }
                ?: false
        }
    }

    fun loadStrengthScoreSummary(): StrengthScoreSummary? {
        return buildStrengthScoreSummary(loadStrengthScoreRows())
    }

    fun loadCompletedSetCountsForWorkouts(workoutIds: Collection<Long>): Map<Long, Int> {
        val distinctIds = workoutIds.distinct()
        if (distinctIds.isEmpty()) return emptyMap()

        val placeholders = distinctIds.joinToString(",") { "?" }
        val counts = database.open().rawQuery(
            """
            SELECT
                pw.performed_workout_id,
                COALESCE(SUM(CASE WHEN ${loggedRepSignalClause()} THEN 1 ELSE 0 END), 0) AS completed_set_count
            FROM performed_workouts pw
            LEFT JOIN performed_exercises pe ON pe.performed_workout_id = pw.performed_workout_id
            LEFT JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE pw.performed_workout_id IN ($placeholders)
            GROUP BY pw.performed_workout_id
            """.trimIndent(),
            distinctIds.map(Long::toString).toTypedArray(),
        ).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    put(cursor.getLong(0), cursor.getInt(1))
                }
            }
        }

        return distinctIds.associateWith { workoutId -> counts[workoutId] ?: 0 }
    }

    fun loadWorkoutOccurrenceTimestamps(workoutIds: Collection<Long>): Map<Long, String> {
        val distinctIds = workoutIds.distinct()
        if (distinctIds.isEmpty()) return emptyMap()

        val placeholders = distinctIds.joinToString(",") { "?" }
        return database.open().rawQuery(
            """
            SELECT performed_workout_id, started_at_utc, completed_at_utc
            FROM performed_workouts
            WHERE performed_workout_id IN ($placeholders)
            """.trimIndent(),
            distinctIds.map(Long::toString).toTypedArray(),
        ).use { cursor ->
            buildMap {
                while (cursor.moveToNext()) {
                    val occurredAt = parseWorkoutOccurrenceAtUtc(
                        startedAtUtc = cursor.getString(1),
                        completedAtUtc = cursor.getString(2),
                    ) ?: continue
                    put(cursor.getLong(0), occurredAt.toString())
                }
            }
        }
    }

    internal fun loadCompletedWorkoutAdherenceSignals(): List<CompletedWorkoutAdherenceSignal> {
        return database.open().rawQuery(
            """
            SELECT
                pw.performed_workout_id,
                pw.started_at_utc,
                pw.completed_at_utc,
                COALESCE(MAX(psn.planned_sets), COUNT(ps.performed_set_id)) AS planned_set_count,
                COALESCE(SUM(CASE WHEN ${loggedRepSignalClause()} THEN 1 ELSE 0 END), 0) AS completed_set_count
            FROM performed_workouts pw
            LEFT JOIN planned_sessions psn
                ON psn.actual_workout_id = pw.performed_workout_id
               AND psn.status = 'COMPLETED'
            LEFT JOIN performed_exercises pe ON pe.performed_workout_id = pw.performed_workout_id
            LEFT JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            GROUP BY pw.performed_workout_id, pw.started_at_utc, pw.completed_at_utc
            ORDER BY pw.started_at_utc ASC, pw.performed_workout_id ASC
            """.trimIndent(),
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val occurredAt = parseWorkoutOccurrenceAtUtc(
                        startedAtUtc = cursor.getString(1),
                        completedAtUtc = cursor.getString(2),
                    ) ?: continue
                    add(
                        CompletedWorkoutAdherenceSignal(
                            workoutId = cursor.getLong(0),
                            occurredAtUtc = occurredAt.toString(),
                            plannedSetCount = cursor.getInt(3),
                            completedSetCount = cursor.getInt(4),
                        ),
                    )
                }
            }
        }
    }

    fun loadCompletedSetCountsByWorkoutAndExercise(workoutIds: Collection<Long>): Map<Long, Map<Long, Int>> {
        val distinctIds = workoutIds.distinct()
        if (distinctIds.isEmpty()) return emptyMap()

        val placeholders = distinctIds.joinToString(",") { "?" }
        val groupedCounts = database.open().rawQuery(
            """
            SELECT
                pw.performed_workout_id,
                pe.exercise_id,
                COALESCE(SUM(CASE WHEN ${loggedRepSignalClause()} THEN 1 ELSE 0 END), 0) AS completed_set_count
            FROM performed_workouts pw
            INNER JOIN performed_exercises pe ON pe.performed_workout_id = pw.performed_workout_id
            LEFT JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE pw.performed_workout_id IN ($placeholders)
            GROUP BY pw.performed_workout_id, pe.exercise_id
            HAVING completed_set_count > 0
            """.trimIndent(),
            distinctIds.map(Long::toString).toTypedArray(),
        ).use { cursor ->
            buildMap<Long, MutableMap<Long, Int>> {
                while (cursor.moveToNext()) {
                    val workoutId = cursor.getLong(0)
                    val exerciseId = cursor.getLong(1)
                    val completedSetCount = cursor.getInt(2)
                    val byExercise = getOrPut(workoutId) { linkedMapOf() }
                    byExercise[exerciseId] = completedSetCount
                }
            }
        }

        return distinctIds.associateWith { workoutId -> groupedCounts[workoutId].orEmpty() }
    }

    fun loadAbandonedWorkoutSummary(): AbandonedWorkoutSummary? {
        val session = loadAbandonedWorkout() ?: return null
        return AbandonedWorkoutSummary(
            title = session.title,
            startedAtUtc = session.startedAtUtc,
            exerciseCount = session.exercises.size,
            completedSetCount = session.exercises.sumOf { exercise -> exercise.sets.count { it.hasLoggedRepSignal() } },
        )
    }

    fun loadTopPerformedExercise(): String? {
        val db = database.open()
        return db.rawQuery(
            """
            SELECT pe.exercise_name, COUNT(*) AS appearances
            FROM performed_exercises pe
            WHERE EXISTS (
                SELECT 1
                FROM performed_sets ps
                WHERE ps.performed_exercise_id = pe.performed_exercise_id
                  AND ${loggedRepSignalClause()}
            )
            GROUP BY pe.exercise_id, pe.exercise_name
            ORDER BY appearances DESC, pe.exercise_name ASC
            LIMIT 1
            """.trimIndent(),
            null,
        ).use { cursor ->
            if (!cursor.moveToFirst()) null else cursor.getString(0)
        }
    }

    fun loadTopPerformedEquipment(): String? {
        val db = database.open()
        return db.rawQuery(
            """
            SELECT COALESCE(e.primary_equipment, 'Bodyweight') AS equipment_name, COUNT(*) AS appearances
            FROM performed_exercises pe
            INNER JOIN exercises e ON e.exercise_id = pe.exercise_id
            WHERE EXISTS (
                SELECT 1
                FROM performed_sets ps
                WHERE ps.performed_exercise_id = pe.performed_exercise_id
                  AND ${loggedRepSignalClause()}
            )
            GROUP BY equipment_name
            ORDER BY appearances DESC, equipment_name ASC
            LIMIT 1
            """.trimIndent(),
            null,
        ).use { cursor ->
            if (!cursor.moveToFirst()) null else cursor.getString(0)
        }
    }

    fun loadHistoryDetail(workoutId: Long): HistoryDetail? {
        val db = database.open()
        val header = db.rawQuery(
            """
            SELECT
                pw.title,
                pw.origin_type,
                pw.focus_key,
                pw.completed_at_utc,
                pw.started_at_utc,
                pw.actual_duration_seconds,
                COALESCE(SUM(
                    CASE
                        WHEN ${loggedRepSignalClause()} AND NOT ($counterweightSql) THEN ps.actual_reps * COALESCE(ps.weight_value, 0)
                        ELSE 0
                    END
                ), 0),
                COUNT(DISTINCT CASE WHEN ${loggedRepSignalClause()} THEN pe.performed_exercise_id END),
                pw.ab_flags_snapshot_json,
                pw.completion_receipt_snapshot_json
            FROM performed_workouts pw
            LEFT JOIN performed_exercises pe ON pe.performed_workout_id = pw.performed_workout_id
            LEFT JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE pw.performed_workout_id = ?
            GROUP BY
                pw.performed_workout_id,
                pw.title,
                pw.origin_type,
                pw.focus_key,
                pw.completed_at_utc,
                pw.started_at_utc,
                pw.actual_duration_seconds,
                pw.ab_flags_snapshot_json,
                pw.completion_receipt_snapshot_json
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            HistoryDetail(
                id = workoutId,
                title = cursor.getString(0),
                origin = cursor.getString(1),
                focusKey = cursor.getStringOrNull(2),
                completedAtUtc = cursor.getString(3),
                startedAtUtc = cursor.getString(4),
                durationSeconds = cursor.getInt(5),
                totalVolume = cursor.getDouble(6),
                exerciseCount = cursor.getInt(7),
                exercises = emptyList(),
                abFlags = deserializeCompletedWorkoutAbFlags(cursor.getStringOrNull(8)),
                completionReceipt = deserializeCompletionReceiptSnapshot(cursor.getStringOrNull(9)),
                averageTimeBetweenSetCompletionsSeconds = loadAverageSetCompletionIntervalSeconds(db, workoutId),
            )
        }

        val exercises = db.rawQuery(
            """
            SELECT
                pe.exercise_id,
                pe.exercise_name,
                COALESCE(MIN(CASE WHEN ${loggedRepSignalClause()} THEN ps.target_reps END), ''),
                COALESCE(SUM(CASE WHEN ${loggedRepSignalClause()} THEN 1 ELSE 0 END), 0) AS logged_set_count,
                COALESCE(SUM(CASE WHEN ${loggedRepSignalClause()} THEN 1 ELSE 0 END), 0),
                COALESCE(SUM(
                    CASE
                        WHEN ${loggedRepSignalClause()} AND NOT ($counterweightSql) THEN ps.actual_reps * COALESCE(ps.weight_value, 0)
                        ELSE 0
                    END
                ), 0),
                COALESCE(CASE WHEN $counterweightSql
                    THEN MIN(CASE WHEN ${loggedRepSignalClause()} THEN ps.weight_value END)
                    ELSE MAX(CASE WHEN ${loggedRepSignalClause()} THEN ps.weight_value END) END, 0),
                COALESCE(MAX(CASE WHEN ${loggedRepSignalClause()} THEN ps.actual_reps END), 0),
                pe.last_set_reps_in_reserve,
                pe.last_set_rpe
            FROM performed_exercises pe
            LEFT JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE pe.performed_workout_id = ?
            GROUP BY pe.performed_exercise_id, pe.exercise_id, pe.exercise_name, pe.last_set_reps_in_reserve, pe.last_set_rpe
            HAVING logged_set_count > 0
            ORDER BY pe.sort_order
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        HistoryExerciseDetail(
                            exerciseId = cursor.getLong(0),
                            name = cursor.getString(1),
                            targetReps = cursor.getString(2),
                            loggedSets = cursor.getInt(3),
                            totalSets = cursor.getInt(4),
                            totalVolume = cursor.getDouble(5),
                            bestWeight = cursor.getDouble(6),
                            bestReps = cursor.getInt(7),
                            lastSetRepsInReserve = if (cursor.isNull(8)) null else cursor.getInt(8),
                            lastSetRpe = if (cursor.isNull(9)) null else cursor.getDouble(9),
                        ),
                    )
                }
            }
        }

        return header.copy(exercises = exercises)
    }

    fun updateCompletionReceiptSnapshot(
        workoutId: Long,
        snapshot: CompletionReceiptSnapshot,
    ) {
        database.open().execSQL(
            """
            UPDATE performed_workouts
            SET completion_receipt_snapshot_json = ?
            WHERE performed_workout_id = ?
            """.trimIndent(),
            arrayOf(serializeCompletionReceiptSnapshot(snapshot), workoutId),
        )
    }

    fun loadCompletionReceiptSnapshot(workoutId: Long): CompletionReceiptSnapshot? {
        return database.open().rawQuery(
            """
            SELECT completion_receipt_snapshot_json
            FROM performed_workouts
            WHERE performed_workout_id = ?
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { cursor ->
            if (!cursor.moveToFirst()) {
                null
            } else {
                deserializeCompletionReceiptSnapshot(cursor.getStringOrNull(0))
            }
        }
    }

    fun loadRecentReceiptReferenceCandidates(
        excludeWorkoutId: Long,
        limit: Int = 24,
    ): List<ReceiptReferenceCandidate> {
        val db = database.open()
        val candidates = db.rawQuery(
            """
            SELECT
                pw.performed_workout_id,
                pw.title,
                pw.origin_type,
                pw.focus_key,
                pw.started_at_utc,
                pw.completed_at_utc,
                pw.actual_duration_seconds,
                COALESCE(SUM(CASE WHEN ${loggedRepSignalClause()} THEN 1 ELSE 0 END), 0) AS completed_set_count
            FROM performed_workouts pw
            LEFT JOIN performed_exercises pe ON pe.performed_workout_id = pw.performed_workout_id
            LEFT JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE pw.performed_workout_id != ?
            GROUP BY
                pw.performed_workout_id,
                pw.title,
                pw.origin_type,
                pw.focus_key,
                pw.started_at_utc,
                pw.completed_at_utc,
                pw.actual_duration_seconds
            HAVING completed_set_count > 0
            """.trimIndent(),
            arrayOf(excludeWorkoutId.toString()),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val workoutId = cursor.getLong(0)
                    add(
                        ReceiptReferenceCandidate(
                            workoutId = workoutId,
                            title = cursor.getString(1),
                            origin = cursor.getString(2),
                            focusKey = cursor.getStringOrNull(3),
                            startedAtUtc = cursor.getString(4),
                            completedAtUtc = cursor.getString(5),
                            durationSeconds = cursor.getInt(6),
                            completedSetCount = cursor.getInt(7),
                            exerciseIds = emptyList(),
                        ),
                    )
                }
            }
        }
        return candidates.mapNotNull { candidate ->
            parseWorkoutOccurrenceAtUtc(candidate.startedAtUtc, candidate.completedAtUtc)
                ?.let { occurredAt -> occurredAt to candidate }
        }.sortedByDescending { (occurredAt, _) -> occurredAt }
            .take(limit.coerceAtLeast(0))
            .map { (_, candidate) ->
                candidate.copy(exerciseIds = loadExerciseIdsForWorkout(candidate.workoutId))
            }
    }

    fun loadHistoryWorkoutShareDetail(workoutId: Long): HistoryWorkoutShareDetail? {
        val db = database.open()
        val header = db.rawQuery(
            """
            SELECT
                pw.title,
                pw.origin_type,
                pw.location_mode_id,
                pw.started_at_utc,
                pw.completed_at_utc,
                pw.actual_duration_seconds,
                COALESCE(SUM(
                    CASE
                        WHEN ${loggedRepSignalClause()} AND NOT ($counterweightSql) THEN ps.actual_reps * COALESCE(ps.weight_value, 0)
                        ELSE 0
                    END
                ), 0),
                COUNT(DISTINCT CASE WHEN ${loggedRepSignalClause()} THEN pe.performed_exercise_id END),
                pw.ab_flags_snapshot_json
            FROM performed_workouts pw
            LEFT JOIN performed_exercises pe ON pe.performed_workout_id = pw.performed_workout_id
            LEFT JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE pw.performed_workout_id = ?
            GROUP BY
                pw.performed_workout_id,
                pw.title,
                pw.origin_type,
                pw.location_mode_id,
                pw.started_at_utc,
                pw.completed_at_utc,
                pw.actual_duration_seconds,
                pw.ab_flags_snapshot_json
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            HistoryWorkoutShareDetail(
                id = workoutId,
                title = cursor.getString(0),
                origin = cursor.getString(1),
                locationModeId = cursor.getLong(2),
                startedAtUtc = cursor.getString(3),
                completedAtUtc = cursor.getString(4),
                durationSeconds = cursor.getInt(5),
                totalVolume = cursor.getDouble(6),
                exerciseCount = cursor.getInt(7),
                exercises = emptyList(),
                abFlags = deserializeCompletedWorkoutAbFlags(cursor.getStringOrNull(8)),
            )
        }

        val exercises = db.rawQuery(
            """
            SELECT
                pe.performed_exercise_id,
                pe.exercise_id,
                pe.exercise_name,
                COALESCE(MIN(CASE WHEN ${loggedRepSignalClause()} THEN ps.target_reps END), ''),
                COALESCE(SUM(CASE WHEN ${loggedRepSignalClause()} THEN 1 ELSE 0 END), 0) AS logged_set_count,
                COALESCE(SUM(CASE WHEN ${loggedRepSignalClause()} THEN 1 ELSE 0 END), 0),
                COALESCE(SUM(
                    CASE
                        WHEN ${loggedRepSignalClause()} AND NOT ($counterweightSql) THEN ps.actual_reps * COALESCE(ps.weight_value, 0)
                        ELSE 0
                    END
                ), 0),
                COALESCE(CASE WHEN $counterweightSql
                    THEN MIN(CASE WHEN ${loggedRepSignalClause()} THEN ps.weight_value END)
                    ELSE MAX(CASE WHEN ${loggedRepSignalClause()} THEN ps.weight_value END) END, 0),
                COALESCE(MAX(CASE WHEN ${loggedRepSignalClause()} THEN ps.actual_reps END), 0),
                pe.last_set_reps_in_reserve,
                pe.last_set_rpe
            FROM performed_exercises pe
            LEFT JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE pe.performed_workout_id = ?
            GROUP BY pe.performed_exercise_id, pe.exercise_id, pe.exercise_name, pe.last_set_reps_in_reserve, pe.last_set_rpe
            HAVING logged_set_count > 0
            ORDER BY pe.sort_order
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val performedExerciseId = cursor.getLong(0)
                    add(
                        HistoryWorkoutShareExercise(
                            exerciseId = cursor.getLong(1),
                            name = cursor.getString(2),
                            targetReps = cursor.getString(3),
                            loggedSets = cursor.getInt(4),
                            totalSets = cursor.getInt(5),
                            totalVolume = cursor.getDouble(6),
                            bestWeight = cursor.getDouble(7),
                            bestReps = cursor.getInt(8),
                            lastSetRepsInReserve = if (cursor.isNull(9)) null else cursor.getInt(9),
                            lastSetRpe = if (cursor.isNull(10)) null else cursor.getDouble(10),
                            sets = loadHistoryWorkoutShareSets(db, performedExerciseId),
                        ),
                    )
                }
            }
        }

        return header.copy(exercises = exercises)
    }

    fun loadHistoryWorkoutForReuse(workoutId: Long): WorkoutPlan? {
        val db = database.open()
        val header = db.rawQuery(
            """
            SELECT title, location_mode_id, focus_key
            FROM performed_workouts
            WHERE performed_workout_id = ?
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { cursor ->
            if (!cursor.moveToFirst()) return null
            HistoryReuseWorkoutHeader(
                title = cursor.getString(0),
                locationModeId = cursor.getLong(1),
                focusKey = cursor.getStringOrNull(2),
            )
        }

        val exercises = mutableListOf<WorkoutExercise>()
        var currentPerformedExerciseId: Long? = null
        var currentExerciseId = 0L
        var currentName = ""
        var currentBodyRegion = "Full Body"
        var currentTargetMuscleGroup = "Unknown"
        var currentEquipment = "Bodyweight"
        val currentSets = mutableListOf<WorkoutExerciseSetDraft>()

        fun flushCurrentExercise() {
            val performedExerciseId = currentPerformedExerciseId ?: return
            val startingSets = currentSets.toList()
            if (startingSets.isEmpty()) return
            val repRange = historyReuseRepRange(startingSets)
            exercises += WorkoutExercise(
                exerciseId = currentExerciseId,
                name = currentName.ifBlank { "Exercise $performedExerciseId" },
                bodyRegion = currentBodyRegion,
                targetMuscleGroup = currentTargetMuscleGroup,
                equipment = currentEquipment,
                sets = startingSets.size.takeIf { it > 0 } ?: 1,
                repRange = repRange,
                restSeconds = historyReuseRestSeconds(repRange),
                rationale = "Reused from workout history.",
                suggestedWeight = historyReuseSuggestedWeight(startingSets),
                startingSets = startingSets,
            )
        }

        db.rawQuery(
            """
            SELECT
                pe.performed_exercise_id,
                pe.exercise_id,
                pe.exercise_name,
                COALESCE(e.body_region, 'Full Body'),
                COALESCE(e.target_muscle_group, 'Unknown'),
                COALESCE(e.primary_equipment, 'Bodyweight'),
                ps.set_number,
                COALESCE(ps.target_reps, ''),
                ps.recommended_reps,
                ps.recommended_weight_value,
                ps.actual_reps,
                ps.weight_value,
                ps.recommendation_source,
                ps.recommendation_confidence,
                ps.work_unit_values_json
            FROM performed_exercises pe
            LEFT JOIN exercises e ON e.exercise_id = pe.exercise_id
            INNER JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE pe.performed_workout_id = ?
              AND ${loggedRepSignalClause()}
            ORDER BY pe.sort_order, ps.set_number
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val performedExerciseId = cursor.getLong(0)
                if (currentPerformedExerciseId != performedExerciseId) {
                    flushCurrentExercise()
                    currentPerformedExerciseId = performedExerciseId
                    currentExerciseId = cursor.getLong(1)
                    currentName = cursor.getString(2)
                    currentBodyRegion = cursor.getString(3)
                    currentTargetMuscleGroup = cursor.getString(4)
                    currentEquipment = cursor.getString(5)
                    currentSets.clear()
                }
                if (!cursor.isNull(6)) {
                    currentSets += WorkoutExerciseSetDraft(
                        setNumber = cursor.getInt(6),
                        targetReps = cursor.getString(7),
                        recommendedReps = if (cursor.isNull(8)) null else cursor.getInt(8),
                        recommendedWeight = if (cursor.isNull(9)) null else cursor.getDouble(9),
                        reps = if (cursor.isNull(10)) null else cursor.getInt(10),
                        weight = if (cursor.isNull(11)) null else cursor.getDouble(11),
                        workUnitValues = decodeWorkUnitValues(cursor.getStringOrNull(14)),
                        recommendationSource = recommendationSourceFromStorage(cursor.getStringOrNull(12)),
                        recommendationConfidence = if (cursor.isNull(13)) null else cursor.getDouble(13),
                    )
                }
            }
        }
        flushCurrentExercise()

        return historyReuseWorkoutPlan(header, exercises)
    }

    private fun loadHistoryWorkoutShareSets(
        db: android.database.sqlite.SQLiteDatabase,
        performedExerciseId: Long,
    ): List<HistoryWorkoutShareSet> {
        return db.rawQuery(
            """
            SELECT
                set_number,
                target_reps,
                recommended_reps,
                recommended_weight_value,
                actual_reps,
                weight_value,
                is_completed,
                recommendation_source,
                recommendation_confidence
            FROM performed_sets
            WHERE performed_exercise_id = ?
              AND ${loggedRepSignalClause("performed_sets")}
            ORDER BY set_number, performed_set_id
            """.trimIndent(),
            arrayOf(performedExerciseId.toString()),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        HistoryWorkoutShareSet(
                            setNumber = cursor.getInt(0),
                            targetReps = cursor.getString(1),
                            recommendedReps = if (cursor.isNull(2)) null else cursor.getInt(2),
                            recommendedWeight = if (cursor.isNull(3)) null else cursor.getDouble(3),
                            actualReps = if (cursor.isNull(4)) null else cursor.getInt(4),
                            weight = if (cursor.isNull(5)) null else cursor.getDouble(5),
                            isCompleted = cursor.getInt(6) == 1,
                            recommendationSource = RecommendationSource.entries.firstOrNull {
                                it.name == cursor.getStringOrNull(7)
                            } ?: RecommendationSource.NONE,
                            recommendationConfidence = if (cursor.isNull(8)) null else cursor.getDouble(8),
                        ),
                    )
                }
            }
        }
    }

    fun deleteHistoryWorkout(workoutId: Long) {
        val db = database.open()
        db.beginTransaction()
        try {
            db.execSQL(
                "DELETE FROM exercise_template_data WHERE entry_key IN " +
                    "(SELECT 'session/' || started_at_utc FROM performed_workouts WHERE performed_workout_id = ?)",
                arrayOf(workoutId),
            )
            db.execSQL("DELETE FROM performed_workouts WHERE performed_workout_id = ?", arrayOf(workoutId))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun loadExerciseNamesByWorkout(
        db: android.database.sqlite.SQLiteDatabase,
    ): Map<Long, List<String>> = db.rawQuery(
        """
        SELECT pe.performed_workout_id, pe.exercise_name
        FROM performed_exercises pe
        WHERE EXISTS (
            SELECT 1
            FROM performed_sets ps
            WHERE ps.performed_exercise_id = pe.performed_exercise_id
              AND ${loggedRepSignalClause()}
        )
        ORDER BY pe.performed_workout_id, pe.sort_order, pe.performed_exercise_id
        """.trimIndent(),
        null,
    ).use { cursor ->
        val grouped = linkedMapOf<Long, MutableList<String>>()
        while (cursor.moveToNext()) {
            grouped.getOrPut(cursor.getLong(0)) { mutableListOf() } += cursor.getString(1)
        }
        grouped.mapValues { (_, names) -> names.toList() }
    }

    private fun loadExerciseIdsForWorkout(workoutId: Long): List<Long> {
        val db = database.open()
        return db.rawQuery(
            """
            SELECT exercise_id
            FROM performed_exercises pe
            WHERE pe.performed_workout_id = ?
              AND EXISTS (
                  SELECT 1
                  FROM performed_sets ps
                  WHERE ps.performed_exercise_id = pe.performed_exercise_id
                    AND ${loggedRepSignalClause()}
              )
            ORDER BY sort_order
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.getLong(0))
            }
        }
    }

    private fun loadAverageSetCompletionIntervalSeconds(
        db: android.database.sqlite.SQLiteDatabase,
        workoutId: Long,
    ): Int? {
        val groups = db.rawQuery(
            """
            SELECT
                pe.performed_exercise_id,
                ps.completed_at_utc
            FROM performed_exercises pe
            INNER JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE pe.performed_workout_id = ?
              AND ps.is_completed = 1
              AND ps.completed_at_utc IS NOT NULL
            ORDER BY pe.sort_order, ps.completed_at_utc, ps.performed_set_id
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { cursor ->
            val grouped = linkedMapOf<Long, MutableList<String?>>()
            while (cursor.moveToNext()) {
                grouped.getOrPut(cursor.getLong(0)) { mutableListOf() } += cursor.getStringOrNull(1)
            }
            grouped.values.map { it.toList() }
        }
        return averageTimeBetweenSetCompletionsSeconds(groups)
    }

    private fun loadAverageSetCompletionIntervalSecondsByWorkout(
        db: android.database.sqlite.SQLiteDatabase,
    ): Map<Long, Int?> {
        val rows = db.rawQuery(
            """
            SELECT
                pe.performed_workout_id,
                pe.performed_exercise_id,
                ps.completed_at_utc
            FROM performed_exercises pe
            INNER JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE ps.is_completed = 1
              AND ps.completed_at_utc IS NOT NULL
            ORDER BY pe.performed_workout_id, pe.sort_order, ps.completed_at_utc, ps.performed_set_id
            """.trimIndent(),
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        WorkoutSetCompletionTimestampRow(
                            workoutId = cursor.getLong(0),
                            performedExerciseId = cursor.getLong(1),
                            completedAtUtc = cursor.getStringOrNull(2),
                        ),
                    )
                }
            }
        }
        return computeAverageSetCompletionIntervalsByWorkout(rows)
    }

    private fun serializeCompletionReceiptSnapshot(snapshot: CompletionReceiptSnapshot): String {
        val root = JSONObject()
            .put("version", snapshot.version)
            .put("workoutId", snapshot.workoutId)
            .put("createdAtUtc", snapshot.createdAtUtc)
            .put("origin", snapshot.origin)
            .putNullable("focusKey", snapshot.focusKey)
            .putNullable("experiment", snapshot.experiment?.toJson())
            .putNullable("accounting", snapshot.accounting?.toJson())
            .putNullable("comparison", snapshot.comparison?.toJson())
            .putNullable("achievements", snapshot.achievements?.toJson())
            .putNullable("splitProgress", snapshot.splitProgress?.toJson())
            .putNullable("statsRail", snapshot.statsRail?.toJson())
            .put("hero", snapshot.hero.toJson())
            .put("evidence", snapshot.evidence.toJson())
            .put("meaning", snapshot.meaning.toJson())
            .putNullable("bridge", snapshot.bridge?.toJson())
            .putNullable("learning", snapshot.learning?.toJson())
            .putNullable("overloadLedger", snapshot.overloadLedger?.toJson())
        return root.toString()
    }

    private fun deserializeCompletionReceiptSnapshot(payload: String?): CompletionReceiptSnapshot? {
        if (payload.isNullOrBlank()) return null
        return runCatching {
            val root = JSONObject(payload)
            CompletionReceiptSnapshot(
                version = root.optInt("version", 1),
                workoutId = root.getLong("workoutId"),
                createdAtUtc = root.getString("createdAtUtc"),
                origin = root.getString("origin"),
                focusKey = root.toNullableString("focusKey"),
                experiment = root.optJSONObject("experiment")?.toCompletionReceiptExperimentSnapshot(),
                accounting = root.optJSONObject("accounting")?.toCompletionReceiptAccountingSnapshot(),
                comparison = root.optJSONObject("comparison")?.toCompletionReceiptComparisonSnapshot(),
                achievements = root.optJSONObject("achievements")?.toCompletionReceiptAchievementSnapshot(),
                splitProgress = root.optJSONObject("splitProgress")?.toCompletionReceiptSplitProgressSnapshot(),
                statsRail = root.optJSONObject("statsRail")?.toCompletionReceiptStatsRailSnapshot(),
                hero = root.getJSONObject("hero").toCompletionReceiptHeroSnapshot(),
                evidence = root.getJSONObject("evidence").toCompletionReceiptEvidenceSnapshot(),
                meaning = root.getJSONObject("meaning").toCompletionReceiptMeaningSnapshot(),
                bridge = root.optJSONObject("bridge")?.toCompletionReceiptBridgeSnapshot(),
                learning = root.optJSONObject("learning")?.toCompletionReceiptLearningSnapshot(),
                overloadLedger = root.optJSONObject("overloadLedger")?.toCompletionReceiptOverloadLedgerSnapshot(),
            )
        }.getOrNull()
    }

    private fun CompletionReceiptOverloadLedgerSnapshot.toJson(): JSONObject {
        val rowsArray = JSONArray()
        rows.forEach { row ->
            rowsArray.put(
                JSONObject()
                    .put("exerciseId", row.exerciseId)
                    .put("exerciseName", row.exerciseName)
                    .put("intensityCategory", row.intensityCategory.storageKey)
                    .put("axis", row.axis.name)
                    .put("badgeLabel", row.badgeLabel)
                    .put("deltaLabel", row.deltaLabel)
                    .put("detailLabel", row.detailLabel),
            )
        }
        return JSONObject()
            .put("headline", headline)
            .put("rows", rowsArray)
    }

    private fun JSONObject.toCompletionReceiptOverloadLedgerSnapshot(): CompletionReceiptOverloadLedgerSnapshot? {
        val headline = optString("headline").takeIf { it.isNotBlank() } ?: return null
        val rowsArray = optJSONArray("rows") ?: JSONArray()
        val parsedRows = buildList {
            for (i in 0 until rowsArray.length()) {
                val obj = rowsArray.optJSONObject(i) ?: continue
                val axis = runCatching { OverloadLedgerAxis.valueOf(obj.optString("axis")) }
                    .getOrDefault(OverloadLedgerAxis.HELD_CONTEXT)
                add(
                    CompletionReceiptOverloadRowSnapshot(
                        exerciseId = obj.optLong("exerciseId"),
                        exerciseName = obj.optString("exerciseName"),
                        intensityCategory = parseExerciseIntensityCategory(obj.optString("intensityCategory")),
                        axis = axis,
                        badgeLabel = obj.optString("badgeLabel"),
                        deltaLabel = obj.optString("deltaLabel"),
                        detailLabel = obj.optString("detailLabel"),
                    ),
                )
            }
        }
        if (parsedRows.isEmpty()) return null
        return CompletionReceiptOverloadLedgerSnapshot(
            headline = headline,
            rows = parsedRows,
        )
    }

    private fun CompletionReceiptExperimentSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("experimentKey", experimentKey)
            .put("variantKey", variantKey)
            .put("variantName", variantName)
    }

    private fun CompletionReceiptAccountingSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("completionRatio", completionRatio)
            .put("completionCredit", completionCredit)
            .putNullable("truth", truth?.name)
            .putNullable("tokenDelta", tokenDelta)
    }

    private fun CompletionReceiptAchievementSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("title", title)
            .put("prCount", prCount)
            .put("chips", JSONArray().apply { chips.forEach(::put) })
            .putNullable("fallbackLabel", fallbackLabel)
            .putNullable("fallbackValue", fallbackValue)
            .putNullable("supportingText", supportingText)
    }

    private fun CompletionReceiptSplitProgressSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("overallBeforeCompletedSets", overallBeforeCompletedSets)
            .put("overallAfterCompletedSets", overallAfterCompletedSets)
            .put("overallTargetSets", overallTargetSets)
            .put("groupRows", JSONArray().apply { groupRows.forEach { put(it.toJson()) } })
    }

    private fun CompletionReceiptSplitProgressRowSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("key", key)
            .put("label", label)
            .put("beforeCompletedSets", beforeCompletedSets)
            .put("afterCompletedSets", afterCompletedSets)
            .put("targetSets", targetSets)
    }

    private fun CompletionReceiptStatsRailSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("items", JSONArray().apply { items.forEach { put(it.toJson()) } })
    }

    private fun CompletionReceiptStatSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("label", label)
            .put("value", value)
            .putNullable("supportingText", supportingText)
    }

    private fun CompletionReceiptHeroSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("title", title)
            .put("subtitle", subtitle)
            .put("outcomeTier", outcomeTier.name)
            .put("accentKey", accentKey)
    }

    private fun CompletionReceiptEvidenceSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("completedSets", completedSets)
            .put("plannedSets", plannedSets)
            .put("completedExercises", completedExercises)
            .put("totalExercises", totalExercises)
            .put("durationSeconds", durationSeconds)
            .putNullable("volume", volume)
            .put("highlights", JSONArray().apply { highlights.forEach { put(it.toJson()) } })
    }

    private fun CompletionReceiptHighlightSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("kind", kind.name)
            .put("label", label)
            .put("deltaLabel", deltaLabel)
            .put("detail", detail)
    }

    private fun CompletionReceiptMeaningSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("summaryLine", summaryLine)
            .put("rows", JSONArray().apply { rows.forEach { put(it.toJson()) } })
    }

    private fun CompletionReceiptBridgeSnapshot.toJson(): JSONObject {
        return JSONObject()
            .putNullable("suggestedNextLabel", suggestedNextLabel)
            .putNullable("fallbackLabel", fallbackLabel)
    }

    private fun CompletionReceiptMeaningRowSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("kind", kind.name)
            .put("label", label)
            .put("value", value)
            .putNullable("supportingText", supportingText)
    }

    private fun CompletionReceiptComparisonSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("reference", reference.toJson())
            .put("headline", headline)
            .put("rows", JSONArray().apply { rows.forEach { put(it.toJson()) } })
    }

    private fun CompletionReceiptReferenceSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("workoutId", workoutId)
            .put("type", type.name)
            .put("label", label)
            .put("completedAtUtc", completedAtUtc)
    }

    private fun CompletionReceiptComparisonRowSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("kind", kind.name)
            .put("label", label)
            .put("currentValue", currentValue)
            .put("previousValue", previousValue)
            .put("deltaLabel", deltaLabel)
    }

    private fun CompletionReceiptLearningSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("programFeelRows", JSONArray().apply { programFeelRows.forEach { put(it.toJson()) } })
            .putNullable("frictionPrompt", frictionPrompt?.toJson())
    }

    private fun CompletionReceiptProgramFeelRowSnapshot.toJson(): JSONObject {
        return JSONObject()
            .put("exerciseId", exerciseId)
            .put("exerciseName", exerciseName)
            .putNullable("selectedTag", selectedTag?.name)
    }

    private fun CompletionReceiptFrictionPromptSnapshot.toJson(): JSONObject {
        return JSONObject()
            .putNullable("skippedExerciseId", skippedExerciseId)
            .putNullable("skippedExerciseName", skippedExerciseName)
            .putNullable("selectedReason", selectedReason?.name)
            .put("biasAwaySelected", biasAwaySelected)
    }

    private fun JSONObject.toCompletionReceiptExperimentSnapshot(): CompletionReceiptExperimentSnapshot {
        return CompletionReceiptExperimentSnapshot(
            experimentKey = getString("experimentKey"),
            variantKey = getString("variantKey"),
            variantName = optString("variantName", optString("variantKey")),
        )
    }

    private fun JSONObject.toCompletionReceiptAccountingSnapshot(): CompletionReceiptAccountingSnapshot {
        return CompletionReceiptAccountingSnapshot(
            completionRatio = getDouble("completionRatio"),
            completionCredit = getDouble("completionCredit"),
            truth = toNullableString("truth")?.let(ProgramCompletionTruth::valueOf),
            tokenDelta = if (has("tokenDelta") && !isNull("tokenDelta")) getInt("tokenDelta") else null,
        )
    }

    private fun JSONObject.toCompletionReceiptAchievementSnapshot(): CompletionReceiptAchievementSnapshot {
        return CompletionReceiptAchievementSnapshot(
            title = getString("title"),
            prCount = optInt("prCount", 0),
            chips = optJSONArray("chips").toStringList(),
            fallbackLabel = toNullableString("fallbackLabel"),
            fallbackValue = toNullableString("fallbackValue"),
            supportingText = toNullableString("supportingText"),
        )
    }

    private fun JSONObject.toCompletionReceiptSplitProgressSnapshot(): CompletionReceiptSplitProgressSnapshot {
        return CompletionReceiptSplitProgressSnapshot(
            overallBeforeCompletedSets = getDouble("overallBeforeCompletedSets"),
            overallAfterCompletedSets = getDouble("overallAfterCompletedSets"),
            overallTargetSets = getDouble("overallTargetSets"),
            groupRows = optJSONArray("groupRows").toCompletionReceiptSplitProgressRows(),
        )
    }

    private fun JSONArray?.toCompletionReceiptSplitProgressRows(): List<CompletionReceiptSplitProgressRowSnapshot> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            getJSONObject(index).let { json ->
                CompletionReceiptSplitProgressRowSnapshot(
                    key = json.getString("key"),
                    label = json.getString("label"),
                    beforeCompletedSets = json.getDouble("beforeCompletedSets"),
                    afterCompletedSets = json.getDouble("afterCompletedSets"),
                    targetSets = json.getDouble("targetSets"),
                )
            }
        }
    }

    private fun JSONObject.toCompletionReceiptStatsRailSnapshot(): CompletionReceiptStatsRailSnapshot {
        return CompletionReceiptStatsRailSnapshot(
            items = optJSONArray("items").toCompletionReceiptStats(),
        )
    }

    private fun JSONArray?.toCompletionReceiptStats(): List<CompletionReceiptStatSnapshot> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            getJSONObject(index).let { json ->
                CompletionReceiptStatSnapshot(
                    label = json.getString("label"),
                    value = json.getString("value"),
                    supportingText = json.toNullableString("supportingText"),
                )
            }
        }
    }

    private fun JSONObject.toCompletionReceiptHeroSnapshot(): CompletionReceiptHeroSnapshot {
        return CompletionReceiptHeroSnapshot(
            title = getString("title"),
            subtitle = getString("subtitle"),
            outcomeTier = SessionOutcomeTier.valueOf(getString("outcomeTier")),
            accentKey = getString("accentKey"),
        )
    }

    private fun JSONObject.toCompletionReceiptEvidenceSnapshot(): CompletionReceiptEvidenceSnapshot {
        return CompletionReceiptEvidenceSnapshot(
            completedSets = getInt("completedSets"),
            plannedSets = getInt("plannedSets"),
            completedExercises = getInt("completedExercises"),
            totalExercises = getInt("totalExercises"),
            durationSeconds = getInt("durationSeconds"),
            volume = if (isNull("volume")) null else getDouble("volume"),
            highlights = optJSONArray("highlights").toCompletionReceiptHighlightSnapshots(),
        )
    }

    private fun JSONArray?.toCompletionReceiptHighlightSnapshots(): List<CompletionReceiptHighlightSnapshot> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            getJSONObject(index).let { json ->
                CompletionReceiptHighlightSnapshot(
                    kind = CompletionReceiptHighlightKind.valueOf(json.getString("kind")),
                    label = json.getString("label"),
                    deltaLabel = json.getString("deltaLabel"),
                    detail = json.getString("detail"),
                )
            }
        }
    }

    private fun JSONObject.toCompletionReceiptMeaningSnapshot(): CompletionReceiptMeaningSnapshot {
        return CompletionReceiptMeaningSnapshot(
            summaryLine = getString("summaryLine"),
            rows = optJSONArray("rows").toCompletionReceiptMeaningRows(),
        )
    }

    private fun JSONObject.toCompletionReceiptBridgeSnapshot(): CompletionReceiptBridgeSnapshot {
        return CompletionReceiptBridgeSnapshot(
            suggestedNextLabel = toNullableString("suggestedNextLabel"),
            fallbackLabel = toNullableString("fallbackLabel"),
        )
    }

    private fun JSONArray?.toCompletionReceiptMeaningRows(): List<CompletionReceiptMeaningRowSnapshot> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            getJSONObject(index).let { json ->
                CompletionReceiptMeaningRowSnapshot(
                    kind = CompletionReceiptMeaningKind.valueOf(json.getString("kind")),
                    label = json.getString("label"),
                    value = json.getString("value"),
                    supportingText = json.toNullableString("supportingText"),
                )
            }
        }
    }

    private fun JSONObject.toCompletionReceiptComparisonSnapshot(): CompletionReceiptComparisonSnapshot {
        return CompletionReceiptComparisonSnapshot(
            reference = getJSONObject("reference").toCompletionReceiptReferenceSnapshot(),
            headline = getString("headline"),
            rows = optJSONArray("rows").toCompletionReceiptComparisonRows(),
        )
    }

    private fun JSONObject.toCompletionReceiptReferenceSnapshot(): CompletionReceiptReferenceSnapshot {
        return CompletionReceiptReferenceSnapshot(
            workoutId = getLong("workoutId"),
            type = CompletionReceiptReferenceType.valueOf(getString("type")),
            label = getString("label"),
            completedAtUtc = getString("completedAtUtc"),
        )
    }

    private fun JSONArray?.toCompletionReceiptComparisonRows(): List<CompletionReceiptComparisonRowSnapshot> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            getJSONObject(index).let { json ->
                CompletionReceiptComparisonRowSnapshot(
                    kind = CompletionReceiptComparisonKind.valueOf(json.getString("kind")),
                    label = json.getString("label"),
                    currentValue = json.getString("currentValue"),
                    previousValue = json.getString("previousValue"),
                    deltaLabel = json.getString("deltaLabel"),
                )
            }
        }
    }

    private fun JSONObject.toCompletionReceiptLearningSnapshot(): CompletionReceiptLearningSnapshot {
        return CompletionReceiptLearningSnapshot(
            programFeelRows = optJSONArray("programFeelRows").toCompletionReceiptProgramFeelRows(),
            frictionPrompt = optJSONObject("frictionPrompt")?.toCompletionReceiptFrictionPromptSnapshot(),
        )
    }

    private fun JSONArray?.toCompletionReceiptProgramFeelRows(): List<CompletionReceiptProgramFeelRowSnapshot> {
        if (this == null) return emptyList()
        return List(length()) { index ->
            getJSONObject(index).let { json ->
                CompletionReceiptProgramFeelRowSnapshot(
                    exerciseId = json.getLong("exerciseId"),
                    exerciseName = json.getString("exerciseName"),
                    selectedTag = json.toNullableString("selectedTag")?.let(SfrTag::valueOf),
                )
            }
        }
    }

    private fun JSONObject.toCompletionReceiptFrictionPromptSnapshot(): CompletionReceiptFrictionPromptSnapshot {
        return CompletionReceiptFrictionPromptSnapshot(
            skippedExerciseId = if (isNull("skippedExerciseId")) null else getLong("skippedExerciseId"),
            skippedExerciseName = toNullableString("skippedExerciseName"),
            selectedReason = toNullableString("selectedReason")?.let(CompletionFrictionReason::valueOf),
            biasAwaySelected = optBoolean("biasAwaySelected", false),
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return List(length()) { index -> getString(index) }
    }

    private fun JSONObject.putNullable(key: String, value: Any?): JSONObject {
        if (value == null) put(key, JSONObject.NULL) else put(key, value)
        return this
    }

    private fun JSONObject.toNullableString(key: String): String? {
        return if (has(key) && !isNull(key)) getString(key) else null
    }

    private fun loadStrengthScoreRows(): List<StrengthScoreSetRow> {
        val db = database.open()
        return db.rawQuery(
            """
            SELECT
                pw.performed_workout_id,
                pw.title,
                pw.started_at_utc,
                pe.exercise_id,
                ps.actual_reps,
                CASE WHEN $counterweightSql THEN NULL ELSE ps.weight_value END,
                ps.is_completed,
                pw.completed_at_utc
            FROM performed_workouts pw
            INNER JOIN performed_exercises pe ON pe.performed_workout_id = pw.performed_workout_id
            INNER JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE ${loggedRepSignalClause()}
            ORDER BY pw.started_at_utc ASC, pe.sort_order ASC, ps.set_number ASC
            """.trimIndent(),
            null,
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val occurredAt = parseWorkoutOccurrenceAtUtc(
                        startedAtUtc = cursor.getString(2),
                        completedAtUtc = cursor.getString(7),
                    ) ?: continue
                    add(
                        StrengthScoreSetRow(
                            workoutId = cursor.getLong(0),
                            workoutTitle = cursor.getString(1),
                            workoutOccurredAtUtc = occurredAt.toString(),
                            exerciseId = cursor.getLong(3),
                            reps = if (cursor.isNull(4)) null else cursor.getInt(4),
                            weight = if (cursor.isNull(5)) null else cursor.getDouble(5),
                            isCompleted = cursor.getInt(6) == 1,
                        ),
                    )
                }
            }
        }
    }

    fun loadExerciseHistory(
        exerciseId: Long,
        fallbackName: String,
        prOnly: Boolean = false,
        intensityFilter: ExerciseIntensityFilter = ExerciseIntensityFilter.ALL,
    ): ExerciseHistoryDetail {
        val rows = loadExerciseHistoryRows(exerciseId)
        return buildExerciseHistoryDetail(
            exerciseId = exerciseId,
            fallbackName = fallbackName,
            rows = rows,
            prOnly = prOnly,
            intensityFilter = intensityFilter,
        )
    }

    fun loadExercisePerformanceStats(exerciseId: Long): ExercisePerformanceStats? {
        return buildExercisePerformanceStats(loadExerciseHistoryRows(exerciseId))
    }

    fun updateHistoricalSetRir(exerciseId: Long, setId: Long, rir: Int?) {
        require(rir == null || rir in 0..5)
        val db = database.open()
        db.beginTransaction()
        try {
            val args = arrayOf(setId.toString(), exerciseId.toString())
            val performedId = db.rawQuery(
                """SELECT pe.performed_exercise_id FROM performed_sets ps
                   JOIN performed_exercises pe USING (performed_exercise_id)
                   WHERE ps.performed_set_id = ? AND pe.exercise_id = ? AND ps.is_completed = 1""",
                args,
            ).use { if (it.moveToFirst()) it.getLong(0) else return }
            db.execSQL("UPDATE performed_sets SET set_rir = ? WHERE performed_set_id = ?", arrayOf(rir, setId))
            // Older clients read only the exercise summary. Never copy an earlier set into it.
            db.execSQL(
                """UPDATE performed_exercises SET last_set_reps_in_reserve = ?, last_set_rpe = ?
                   WHERE performed_exercise_id = ? AND ? = (
                     SELECT ps.performed_set_id FROM performed_sets ps
                     WHERE ps.performed_exercise_id = ? AND ${loggedRepSignalClause()}
                     ORDER BY ps.set_number DESC LIMIT 1)""",
                arrayOf(rir, rir?.let { 10.0 - it }, performedId, setId, performedId),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun loadExerciseHistoryRows(exerciseId: Long): List<ExerciseHistoryRow> {
        val rows = database.open().rawQuery(
            """
            SELECT
                pw.started_at_utc,
                pw.completed_at_utc,
                pw.title,
                COALESCE(ps.target_reps, ''),
                pe.last_set_reps_in_reserve,
                pe.last_set_rpe,
                ps.set_number,
                ps.actual_reps,
                ps.weight_value,
                ps.is_completed,
                COALESCE(pe.intensity_category, 'STANDARD'),
                CASE WHEN $counterweightSql THEN 1 ELSE 0 END,
                ps.performed_set_id, ps.set_rir
            FROM performed_workouts pw
            INNER JOIN performed_exercises pe ON pe.performed_workout_id = pw.performed_workout_id
            INNER JOIN performed_sets ps ON ps.performed_exercise_id = pe.performed_exercise_id
            WHERE pe.exercise_id = ?
              AND ${loggedRepSignalClause()}
            ORDER BY pw.started_at_utc ASC, pe.sort_order ASC, ps.set_number ASC
            """.trimIndent(),
            arrayOf(exerciseId.toString()),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        ExerciseHistoryRow(
                            startedAtUtc = cursor.getString(0),
                            completedAtUtc = cursor.getString(1),
                            workoutTitle = cursor.getString(2),
                            targetReps = cursor.getString(3),
                            lastSetRepsInReserve = if (cursor.isNull(4)) null else cursor.getInt(4),
                            lastSetRpe = if (cursor.isNull(5)) null else cursor.getDouble(5),
                            setNumber = cursor.getInt(6),
                            reps = if (cursor.isNull(7)) null else cursor.getInt(7),
                            weight = if (cursor.isNull(8)) null else cursor.getDouble(8),
                            isCompleted = cursor.getInt(9) == 1,
                            assisted = cursor.getInt(11) == 1,
                            performedSetId = cursor.getLong(12),
                            setRir = if (cursor.isNull(13)) null else cursor.getInt(13),
                            intensityCategory = parseExerciseIntensityCategory(cursor.getStringOrNull(10)),
                        ),
                    )
                }
            }
        }
        return rows.mapNotNull { row ->
            parseWorkoutOccurrenceAtUtc(row.startedAtUtc, row.completedAtUtc)?.let { occurredAt -> occurredAt to row }
        }.sortedBy { (occurredAt, _) -> occurredAt }
            .map { (_, row) -> row }
    }

    private fun loadTemplateExercises(templateId: Long): List<WorkoutExercise> {
        val db = database.open()
        val exerciseRows = db.rawQuery(
            """
            SELECT exercise_id, set_count, rep_range, rest_seconds, rationale
            FROM workout_template_exercises
            WHERE template_id = ?
            ORDER BY sort_order
            """.trimIndent(),
            arrayOf(templateId.toString()),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        Triple(
                            cursor.getLong(0),
                            cursor.getInt(1) to cursor.getString(2),
                            cursor.getInt(3) to cursor.getString(4),
                        ),
                    )
                }
            }
        }
        val summaries = catalogRepository.searchExercisesByIds(exerciseRows.map { it.first })
        val byId = summaries.associateBy { it.id }
        return exerciseRows.mapNotNull { (exerciseId, setAndRep, restAndRationale) ->
            val summary = byId[exerciseId] ?: return@mapNotNull null
            WorkoutExercise(
                exerciseId = summary.id,
                name = summary.name,
                bodyRegion = summary.bodyRegion,
                targetMuscleGroup = summary.targetMuscleGroup,
                equipment = summary.equipment,
                sets = setAndRep.first,
                repRange = setAndRep.second,
                restSeconds = restAndRationale.first,
                rationale = restAndRationale.second,
            )
        }
    }

    private fun insertTemplateExercises(
        db: android.database.sqlite.SQLiteDatabase,
        templateId: Long,
        exercises: List<WorkoutExercise>,
    ) {
        distinctTemplateExercises(exercises).forEachIndexed { index, exercise ->
            db.execSQL(
                """
                INSERT INTO workout_template_exercises (
                    template_id, sort_order, exercise_id, set_count, rep_range, rest_seconds, rationale
                ) VALUES (?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(
                    templateId,
                    index,
                    exercise.exerciseId,
                    exercise.sets,
                    exercise.repRange,
                    exercise.restSeconds,
                    exercise.rationale,
                ),
            )
        }
    }

    private fun recordWorkoutFeedbackSignal(
        workoutOrigin: String,
        workoutTitle: String,
        workoutFocusKey: String?,
        sessionStartedAtUtc: String?,
        exerciseId: Long,
        exerciseName: String,
        signalType: WorkoutFeedbackSignalType,
    ) {
        val db = database.open()
        val now = Instant.now().toString()
        db.beginTransaction()
        try {
            val currentPreferenceDelta = db.rawQuery(
                """
                SELECT preference_score_delta
                FROM exercise_preferences
                WHERE exercise_id = ?
                """.trimIndent(),
                arrayOf(exerciseId.toString()),
            ).use { cursor ->
                if (cursor.moveToFirst()) cursor.getDouble(0) else 0.0
            }
            val resultingPreferenceDelta = (currentPreferenceDelta + signalType.recommendationDelta)
                .coerceIn(-MAX_LEARNED_RECOMMENDATION_DELTA, MAX_LEARNED_RECOMMENDATION_DELTA)

            if (signalType.recommendationDelta != 0.0) {
                db.execSQL(
                    """
                    INSERT INTO exercise_preferences (
                        exercise_id,
                        is_favorite,
                        is_hidden,
                        is_banned,
                        preference_score_delta,
                        notes,
                        updated_at_utc
                    ) VALUES (?, 0, 0, 0, ?, NULL, ?)
                    ON CONFLICT(exercise_id) DO UPDATE SET
                        preference_score_delta = excluded.preference_score_delta,
                        updated_at_utc = excluded.updated_at_utc
                    """.trimIndent(),
                    arrayOf(exerciseId, resultingPreferenceDelta, now),
                )
            }

            db.execSQL(
                """
                INSERT INTO workout_feedback_signals (
                    signal_type,
                    workout_origin_type,
                    workout_title,
                    workout_focus_key,
                    session_started_at_utc,
                    exercise_id,
                    exercise_name,
                    signal_value,
                    resulting_preference_score_delta,
                    created_at_utc
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """.trimIndent(),
                arrayOf(
                    signalType.storageValue,
                    workoutOrigin,
                    workoutTitle,
                    workoutFocusKey,
                    sessionStartedAtUtc,
                    exerciseId,
                    exerciseName,
                    signalType.recommendationDelta,
                    resultingPreferenceDelta,
                    now,
                ),
            )
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun recommendationSourceFromStorage(value: String?): RecommendationSource {
        return runCatching {
            RecommendationSource.valueOf(value.orEmpty())
        }.getOrDefault(RecommendationSource.NONE)
    }
}
