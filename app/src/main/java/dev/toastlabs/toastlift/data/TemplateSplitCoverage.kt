package dev.toastlabs.toastlift.data

internal data class ProgressMovement(
    val name: String,
    val targets: List<MuscleTargetContribution>,
    val patterns: List<String>,
    val units: List<WorkUnitDefinition> = emptyList(),
) {
    // The taxonomy adds parent rollups after direct targets. Choose the first
    // direct primary so one appearance never becomes two primary exercises.
    val primary = targets.firstOrNull { it.weight == 1.0 }?.subcategoryLabel
    val secondary = targets.filter { it.weight < 1.0 }.map { it.subcategoryLabel }.distinct()
    val mappedPattern = patterns.any { it.isNotBlank() && it !in setOf("Other", "Unsorted*") }
}

internal data class RotationDay(val day: String, val list: ExerciseTemplate?, val orphaned: Boolean)
internal data class TargetCounts(
    val primary: Map<String, Int>,
    val days: Map<String, Int>,
    val secondary: Map<String, Int>,
    val unmapped: Set<Long>,
)
internal data class CoveragePrompt(val title: String, val evidence: String, val day: String)
internal data class SplitCoverage(
    val rotation: List<RotationDay>,
    val planned: TargetCounts,
    val logged: TargetCounts,
    val prompts: List<CoveragePrompt>,
    val unknownPatterns: Set<Long>,
    val loggedSessions: Int,
    val firstLogged: ProgressSession?,
) {
    val completeness = ProgressRatio(rotation.count { it.list != null }, rotation.size)
}

private fun ProgressHistory.countTargets(groups: List<List<Long>>): TargetCounts {
    val ids = groups.flatten()
    fun primaries(group: List<Long>) = group.mapNotNull { catalog[it]?.primary }
    return TargetCounts(
        primaries(ids).groupingBy { it }.eachCount().toSortedMap(),
        groups.flatMap { primaries(it).distinct() }.groupingBy { it }.eachCount(),
        ids.flatMap { catalog[it]?.secondary.orEmpty() }.groupingBy { it }.eachCount().toSortedMap(),
        ids.filter { catalog[it]?.primary == null }.toSet(),
    )
}

internal fun ProgressHistory.coverage(
    split: TrainingSplitProgram,
    location: Long,
    window: ProgressWindow,
): SplitCoverage {
    val days = if (split.name == "Adaptive") emptyList() else splitSequenceForName(split.name)
    val rotation = days.map { day ->
        val shelf = shelves[TemplateScope(split.id, location, normalizeFocusKey(day))]
        val orphaned = shelf?.isOrphanedAssignment(day) == true
        RotationDay(day, if (orphaned) null else shelf?.resolvedDefaultForDay(day), orphaned)
    }
    val groups = rotation.map { it.list?.ids.orEmpty() }
    val planned = countTargets(groups)
    val loggedSessions = sessions.filter { it.key.scope.split == split.id && it.key.scope.location == location && it in window }
    val logged = countTargets(loggedSessions.map { session -> session.sets.map { it.exerciseId } })
    val unknown = groups.flatten().filter { catalog[it]?.mappedPattern != true }.toSet()
    val prompts = buildList {
        rotation.filter { it.list == null }.forEach {
            add(CoveragePrompt("Review ${generatedWorkoutFocusDisplayName(it.day)}",
                if (it.orphaned) "The assigned list is unavailable." else "No default list is saved.", it.day))
        }
        if (rotation.isEmpty() || rotation.any { it.list == null } || planned.unmapped.isNotEmpty() || unknown.isNotEmpty()) {
            return@buildList
        }
        val patterns = groups.flatten().flatMap { catalog[it]?.patterns.orEmpty() }.map { it.lowercase() }
        val push = patterns.any { it in setOf("horizontal push", "vertical push", "vertical press") }
        val pull = patterns.any { it in setOf("horizontal pull", "vertical pull") }
        fun dayFor(focus: String) = days.firstOrNull { normalizeFocusKey(it) == focus }
        val pushDay = dayFor("push_day")
        val pullDay = dayFor("pull_day")
        if (pushDay != null && pullDay != null) {
            if (push && !pull) add(CoveragePrompt("Review pulling coverage",
                "Presses are mapped across the rotation, but no horizontal or vertical pull is mapped.", pullDay))
            if (pull && !push) add(CoveragePrompt("Review pressing coverage",
                "Pulls are mapped across the rotation, but no horizontal or vertical press is mapped.", pushDay))
        }
        for ((target, count) in planned.days) {
            if (count < 2) continue
            val day = rotation.last { it.list?.ids.orEmpty().any { id -> catalog[id]?.primary == target } }
            add(CoveragePrompt("Review repeated $target work",
                "$target is primary on $count scheduled days. Check whether that overlap is intentional.", day.day))
        }
    }
    return SplitCoverage(rotation, planned, logged, prompts, unknown, loggedSessions.size, loggedSessions.firstOrNull())
}
