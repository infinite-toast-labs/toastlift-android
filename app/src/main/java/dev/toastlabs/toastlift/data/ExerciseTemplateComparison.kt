package dev.toastlabs.toastlift.data

internal data class ComparableSetRecord(
    val setNumber: Int,
    val actualReps: Int?,
    val weightValue: Double?,
    val completed: Boolean,
    val workUnitValues: Map<String, String> = emptyMap(),
) {
    val hasLoggedSignal: Boolean
        get() = completed && ((actualReps ?: 0) > 0 || workUnitValues.isNotEmpty())
}

internal data class ComparableExerciseRecord(
    val sortOrder: Int,
    val exerciseId: Long,
    val exerciseName: String,
    val intensityCategory: ExerciseIntensityCategory,
    val isAssisted: Boolean,
    val workUnits: List<WorkUnitDefinition> = emptyList(),
    val sets: List<ComparableSetRecord>,
) {
    val completedSets: List<ComparableSetRecord>
        get() = sets.filter { it.hasLoggedSignal }.sortedBy { it.setNumber }
}

internal data class ComparableWorkoutCandidate(
    val workoutId: Long,
    val origin: String,
    val locationModeId: Long,
    val focusKey: String?,
    val startedAtUtc: String,
    val completedAtUtc: String,
    val duplicateStartedAtCount: Int = 1,
    val snapshot: TemplateSessionSnapshot?,
    val exercises: List<ComparableExerciseRecord>,
)

internal enum class ComparisonRowStatus {
    MATCHED,
    SKIPPED,
    NEW,
    SUBSTITUTED,
    REMOVED,
    INTENSITY_MISMATCH,
}

internal data class ComparisonRow(
    val exerciseId: Long,
    val exerciseName: String,
    val status: ComparisonRowStatus,
    val todayTargetSummary: String? = null,
    val previousActualSets: List<String> = emptyList(),
    val substitutedWithName: String? = null,
    val substitutedWithId: Long? = null,
    val note: String? = null,
)

internal data class LastSimilarSessionComparison(
    val workoutId: Long,
    val startedAtUtc: String,
    val completedAtUtc: String,
    val previousRevision: Int,
    val currentRevision: Int,
    val previousName: String,
    val currentName: String,
    val loadUnit: String?,
    val includedSessionChanges: Boolean,
    val rows: List<ComparisonRow>,
    val removedRows: List<ComparisonRow>,
) {
    val isOlderRevision: Boolean get() = previousRevision != currentRevision
}

internal fun findLastSimilarSessionCandidate(
    candidatesNewestFirst: List<ComparableWorkoutCandidate>,
    templateId: String,
    scope: TemplateScope,
    rawDay: String,
): ComparableWorkoutCandidate? {
    return candidatesNewestFirst.firstOrNull { candidate ->
        if (candidate.duplicateStartedAtCount != 1) return@firstOrNull false
        if (candidate.origin != "exercise_template") return@firstOrNull false
        if (candidate.locationModeId != scope.location) return@firstOrNull false
        if (candidate.focusKey != rawDay) return@firstOrNull false
        val snap = candidate.snapshot ?: return@firstOrNull false
        if (snap.id != templateId) return@firstOrNull false
        if (snap.scope != scope.key) return@firstOrNull false
        if (snap.focus != rawDay) return@firstOrNull false
        candidate.exercises.any { it.completedSets.isNotEmpty() }
    }
}

internal fun buildLastSimilarSessionComparison(
    candidate: ComparableWorkoutCandidate,
    currentTemplate: ExerciseTemplate,
    todayIds: List<Long>,
    rawDay: String,
    todayPlan: WorkoutPlan?,
    todayRows: Map<Long, ExerciseSummary>,
    profileUnits: String,
): LastSimilarSessionComparison {
    val snap = requireNotNull(candidate.snapshot)
    val expectedIntensity = exerciseIntensityCategoryForFocusKey(rawDay)
    val orderedPerformed = candidate.exercises.sortedBy { it.sortOrder }
    val matchingById = linkedMapOf<Long, ComparableExerciseRecord>()
    val mismatchedById = linkedMapOf<Long, ComparableExerciseRecord>()
    orderedPerformed.forEach { rec ->
        if (rec.intensityCategory == expectedIntensity) {
            matchingById.putIfAbsent(rec.exerciseId, rec)
        } else {
            mismatchedById.putIfAbsent(rec.exerciseId, rec)
        }
    }

    val performedIds = orderedPerformed.map { it.exerciseId }
    val performedIdSet = performedIds.toSet()
    val todayIdSet = todayIds.toSet()
    val snapshotIdSet = snap.ids.toSet()

    // Detect unambiguous 1-to-1 slot substitutions supported by the session record.
    val substitutions = linkedMapOf<Long, ComparableExerciseRecord>()
    val substitutedSubIds = mutableSetOf<Long>()
    if (snap.ids.size == performedIds.size && snap.ids.distinct().size == snap.ids.size && performedIds.distinct().size == performedIds.size) {
        for (i in snap.ids.indices) {
            val origId = snap.ids[i]
            val subId = performedIds[i]
            if (origId == subId) continue
            if (origId in todayIdSet && origId !in performedIdSet &&
                subId !in todayIdSet && subId !in snapshotIdSet
            ) {
                val subRec = matchingById[subId]
                if (subRec != null) {
                    substitutions[origId] = subRec
                    substitutedSubIds += subId
                }
            }
        }
    }

    val movesById = todayPlan?.exercises?.associateBy { it.exerciseId }.orEmpty()
    val rows = todayIds.map { id ->
        val name = todayRows[id]?.name ?: movesById[id]?.name ?: matchingById[id]?.exerciseName ?: "Exercise #$id"
        val targetSummary = movesById[id]?.let { formatTodayTargetSummary(it, profileUnits) }
        val matched = matchingById[id]
        val sub = substitutions[id]
        val mismatch = mismatchedById[id]
        when {
            matched != null -> {
                val completed = matched.completedSets
                if (completed.isNotEmpty()) {
                    ComparisonRow(
                        exerciseId = id,
                        exerciseName = name,
                        status = ComparisonRowStatus.MATCHED,
                        todayTargetSummary = targetSummary,
                        previousActualSets = completed.map {
                            formatComparableSet(it, matched.isAssisted, matched.workUnits, snap.loadUnit)
                        },
                    )
                } else {
                    ComparisonRow(
                        exerciseId = id,
                        exerciseName = name,
                        status = ComparisonRowStatus.SKIPPED,
                        todayTargetSummary = targetSummary,
                        note = "Skipped last time",
                    )
                }
            }
            sub != null -> {
                val completed = sub.completedSets
                ComparisonRow(
                    exerciseId = id,
                    exerciseName = name,
                    status = ComparisonRowStatus.SUBSTITUTED,
                    todayTargetSummary = targetSummary,
                    previousActualSets = completed.map {
                        formatComparableSet(it, sub.isAssisted, sub.workUnits, snap.loadUnit)
                    },
                    substitutedWithName = sub.exerciseName,
                    substitutedWithId = sub.exerciseId,
                    note = if (completed.isEmpty()) {
                        "Substituted last time with ${sub.exerciseName} (skipped)"
                    } else {
                        "Substituted last time with ${sub.exerciseName}"
                    },
                )
            }
            mismatch != null -> {
                ComparisonRow(
                    exerciseId = id,
                    exerciseName = name,
                    status = ComparisonRowStatus.INTENSITY_MISMATCH,
                    todayTargetSummary = targetSummary,
                    note = "Recorded as ${mismatch.intensityCategory.label} last time",
                )
            }
            id in snapshotIdSet -> {
                ComparisonRow(
                    exerciseId = id,
                    exerciseName = name,
                    status = ComparisonRowStatus.SKIPPED,
                    todayTargetSummary = targetSummary,
                    note = "Omitted from last session",
                )
            }
            else -> {
                ComparisonRow(
                    exerciseId = id,
                    exerciseName = name,
                    status = ComparisonRowStatus.NEW,
                    todayTargetSummary = targetSummary,
                    note = "New in current template",
                )
            }
        }
    }

    val removedRows = orderedPerformed
        .filter { it.exerciseId !in todayIdSet && it.exerciseId !in substitutedSubIds && it.intensityCategory == expectedIntensity }
        .map { prev ->
            val completed = prev.completedSets
            ComparisonRow(
                exerciseId = prev.exerciseId,
                exerciseName = prev.exerciseName,
                status = ComparisonRowStatus.REMOVED,
                previousActualSets = completed.map {
                    formatComparableSet(it, prev.isAssisted, prev.workUnits, snap.loadUnit)
                },
                note = if (completed.isEmpty()) "Removed · Skipped last time" else "Removed from current template",
            )
        }

    val includedSessionChanges = snap.ids != snap.startedIds || snap.startedIds != performedIds
    return LastSimilarSessionComparison(
        workoutId = candidate.workoutId,
        startedAtUtc = candidate.startedAtUtc,
        completedAtUtc = candidate.completedAtUtc,
        previousRevision = snap.revision,
        currentRevision = currentTemplate.revision,
        previousName = snap.name,
        currentName = currentTemplate.name,
        loadUnit = snap.loadUnit,
        includedSessionChanges = includedSessionChanges,
        rows = rows,
        removedRows = removedRows,
    )
}

internal fun formatTodayTargetSummary(move: WorkoutExercise, profileUnits: String): String {
    val reps = if (move.startingSets.firstOrNull()?.workUnitValues.isNullOrEmpty()) "${move.repRange} reps" else move.repRange
    val unitSuffix = if (profileUnits == "metric") "kg" else "lb"
    val assisted = isCounterweight(move.name, move.equipment)
    val weight = move.suggestedWeight?.let {
        val num = formatTemplateWeight(it)
        if (assisted) " · $num $unitSuffix assistance" else " · $num $unitSuffix"
    }.orEmpty()
    val rest = if (move.restSeconds > 0) " · ${move.restSeconds}s rest" else ""
    return "${move.sets} sets · $reps$weight$rest"
}

internal fun formatComparableSet(
    set: ComparableSetRecord,
    isAssisted: Boolean,
    workUnits: List<WorkUnitDefinition>,
    loadUnit: String?,
): String {
    val unitSuffix = when (loadUnit) {
        "metric" -> "kg"
        "imperial" -> "lb"
        else -> null
    }
    val parts = mutableListOf<String>()
    val reps = set.actualReps
    if (set.workUnitValues.isNotEmpty()) {
        val usedKeys = mutableSetOf<String>()
        workUnits.forEach { def ->
            val value = set.workUnitValues[def.key]?.trim().orEmpty()
            if (value.isNotEmpty()) {
                usedKeys += def.key
                parts += formatWorkUnitReading(def.key, def.label, def.unitLabel, value)
            }
        }
        set.workUnitValues.entries
            .filter { it.key !in usedKeys && it.value.isNotBlank() }
            .sortedBy { it.key }
            .forEach { (key, value) ->
                parts += formatWorkUnitReading(key, null, null, value.trim())
            }
        if (reps != null && reps > 0) {
            parts.add(0, "$reps reps")
        }
    } else if (reps != null && reps > 0) {
        parts += "$reps reps"
    }

    val weight = set.weightValue
    if (isAssisted) {
        if (weight != null) {
            val num = formatTemplateWeight(weight)
            val suffix = unitSuffix?.let { " $it" }.orEmpty()
            parts += "$num$suffix assistance"
        } else {
            parts += "assisted"
        }
    } else if (weight != null && weight > 0.0) {
        val num = formatTemplateWeight(weight)
        val suffix = unitSuffix?.let { " $it" }.orEmpty()
        if (parts.isEmpty()) {
            parts += "$num$suffix"
        } else {
            val first = parts.removeAt(0)
            parts.add(0, "$first @ $num$suffix")
        }
    }

    return parts.joinToString(" · ")
}

private fun formatWorkUnitReading(
    key: String,
    label: String?,
    unitLabel: String?,
    value: String,
): String {
    if (!unitLabel.isNullOrBlank()) return "$value $unitLabel"
    return when (key) {
        "duration_sec", "hold_sec", "seconds" -> "$value sec"
        "duration_min", "minutes" -> "$value min"
        "distance_m", "meters" -> "$value m"
        "distance_km", "kilometers" -> "$value km"
        "distance_mi", "miles" -> "$value mi"
        "distance_ft", "feet" -> "$value ft"
        "distance_yd", "yards" -> "$value yd"
        else -> if (!label.isNullOrBlank()) "$label $value" else "$key $value"
    }
}

private fun formatTemplateWeight(value: Double): String {
    val asLong = value.toLong()
    return if (value == asLong.toDouble()) asLong.toString() else value.toString()
}
