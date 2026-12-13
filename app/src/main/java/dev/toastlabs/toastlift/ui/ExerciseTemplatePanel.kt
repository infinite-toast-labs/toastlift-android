package dev.toastlabs.toastlift.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.toastlabs.toastlift.data.*

@Composable
internal fun TemplateModeSelector(controller: ExerciseTemplateController, onGenerated: (String?) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("Generated", "Template").forEachIndexed { index, label ->
            val template = index == 1
            FilterChip(
                selected = controller.visible == template,
                enabled = !controller.starting,
                onClick = {
                    val day = controller.context?.day
                    if (controller.visible != template) {
                        controller.switch(template)
                        if (!template) onGenerated(day)
                    }
                },
                label = { Text(label) }, modifier = Modifier.weight(1f),
            )
        }
    }
}

private enum class ListDialog {
    History,
    Manage,
    DaySettings,
    Archive,
    Unarchive,
    Revisions,
    Delete,
    Discard,
    Duration,
}

@Composable
internal fun ExerciseTemplatePanel(
    c: ExerciseTemplateController,
    state: AppUiState,
    onProgressWorkout: (Long) -> Unit,
    onSwap: () -> Unit,
    onPick: (Long?) -> Unit,
    onDetails: (Long) -> Unit,
    onHistory: (Long, String) -> Unit,
) {
    val ctx = c.context
    if (ctx == null) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    val draft = c.draft
    val current = c.selected
    val preview = c.preview
    val plan = preview.plan
    val ids = c.ids
    val editing = draft != null
    val temporary = draft?.today == true
    val over = plan != null && plan.estimatedMinutes > ctx.profile.durationMinutes
    var coverageExpanded by remember(ctx, draft?.editing, draft?.today) { mutableStateOf(false) }
    var comparisonExpanded by remember(ctx, current?.id) { mutableStateOf(false) }
    var menu by remember(ctx) { mutableStateOf(false) }
    var todayMenu by remember(ctx) { mutableStateOf(false) }
    var dialog by remember(ctx) { mutableStateOf<ListDialog?>(null) }
    var progress by remember(ctx) { mutableStateOf<ProgressEntry?>(null) }
    var target by remember(ctx) { mutableStateOf<ExerciseTemplate?>(null) }
    var targetIsArchived by remember(ctx) { mutableStateOf(false) }
    val generated = state.generatedWorkout?.takeIf {
        it.exercises.isNotEmpty() && it.locationModeId == ctx.scope.location &&
            (it.origin != "generated" || it.focusKey == ctx.day)
    }
    val heading = generatedWorkoutFocusDisplayName(ctx.day)

    fun edit(item: ExerciseTemplate, today: Boolean = false) =
        c.begin(TemplateDraft(item.name, item.ids, item.id, today, ctx.day, baseRevision = item.revision))

    fun copyGenerated() {
        generated?.let {
            c.begin(
                TemplateDraft(
                    name = uniqueTemplateName("Main", c.shelf.lists),
                    ids = it.exercises.map { row -> row.exerciseId }.distinct(),
                    focus = ctx.day,
                ),
            )
        }
    }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${ctx.split.name} · ${ctx.locationName}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(heading, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (ctx.split.name != "Adaptive") TextButton(onClick = onSwap) { Text("Swap") }
            }
            c.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            if (!editing && c.isOrphanedDayAssignment) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "The template assigned to $heading is no longer available." +
                                (c.shelf.sharedDefault?.let { " Using shared default: ${it.name}." } ?: ""),
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { c.returnDayToSharedDefault(ctx.day) }) {
                                Text("Return to shared default")
                            }
                            if (c.shelf.lists.isNotEmpty() && ctx.hasMultipleDays) {
                                TextButton(onClick = { dialog = ListDialog.DaySettings }) {
                                    Text("Choose template")
                                }
                            }
                        }
                    }
                }
            }

            if (!editing && current == null) {
                Text("Choose the exercises you want to repeat here. ToastLift updates your targets each session.")
                Button(onClick = { c.begin(TemplateDraft(uniqueTemplateName("Main", c.shelf.lists), emptyList(), focus = ctx.day)); onPick(null) }) {
                    Text("Add exercises")
                }
                if (generated != null) TextButton(onClick = { copyGenerated() }) { Text("Use current workout") }
                if (state.history.isNotEmpty()) TextButton(onClick = { dialog = ListDialog.History }) { Text("Choose from history") }
                TextButton(onClick = { progress = ProgressEntry(null, null) }) { Text("Progress") }
                if (c.shelf.archived.isNotEmpty()) {
                    TextButton(onClick = { dialog = ListDialog.Manage }) {
                        Text("View archived templates (${c.shelf.archived.size})")
                    }
                }
            } else if (draft != null) {
                if (temporary) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Today only · ${draft.name}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                        Box {
                            IconButton(
                                onClick = { todayMenu = true },
                                modifier = Modifier.semantics { contentDescription = "Today's workout options" },
                            ) {
                                Text("⋮", style = MaterialTheme.typography.headlineMedium)
                            }
                            DropdownMenu(todayMenu, { todayMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text("Save changes to template") },
                                    enabled = draft.ids.isNotEmpty(),
                                    onClick = {
                                        todayMenu = false
                                        c.openSaveFromTodayDraft()
                                    },
                                )
                            }
                        }
                    }
                    Text("Changes won't affect your saved list.", style = MaterialTheme.typography.bodySmall)
                } else {
                    OutlinedTextField(
                        value = draft.name, onValueChange = c::rename, singleLine = true,
                        label = { Text("Template name") }, modifier = Modifier.fillMaxWidth(),
                    )
                    val sharedNote = when {
                        !draft.assignToDay.isNullOrBlank() ->
                            "Will be saved as the separate default for ${generatedWorkoutFocusDisplayName(draft.assignToDay)}."
                        draft.editing != null && ctx.hasMultipleDays -> {
                            val affected = c.affectedDaysFor(draft.editing)
                            when {
                                affected.size > 1 -> "Shared edit — changes apply to ${affected.joinToString(" and ") { generatedWorkoutFocusDisplayName(it) }}."
                                affected.size == 1 -> "Applies to ${generatedWorkoutFocusDisplayName(affected.single())}."
                                else -> "Changes apply wherever this template is used."
                            }
                        }
                        draft.editing == null && c.shelf.lists.isEmpty() && ctx.hasMultipleDays ->
                            "Will become the shared default for ${ctx.siblingDays.joinToString(" and ") { generatedWorkoutFocusDisplayName(it) }}."
                        else -> ""
                    }
                    if (sharedNote.isNotEmpty()) Text(sharedNote, style = MaterialTheme.typography.bodySmall)
                }
            } else if (current != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(current.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    when {
                        c.isOneSessionOverride -> Text("Today only", style = MaterialTheme.typography.labelSmall)
                        ctx.hasMultipleDays && c.shelf.dayAssignments[ctx.day] == current.id ->
                            Text("This day", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Template options" }) {
                            Text("⋮", style = MaterialTheme.typography.headlineMedium)
                        }
                        DropdownMenu(menu, { menu = false }) {
                            fun close(action: () -> Unit) { menu = false; action() }
                            DropdownMenuItem({ Text("Edit today's workout") }, { close { edit(current, true) } })
                            DropdownMenuItem({ Text("Edit or rename template") }, { close { edit(current) } })
                            DropdownMenuItem({ Text("View progress") }, {
                                close { progress = ProgressEntry(ProgressKey(ctx.scope, current.id), ctx.day) }
                            })
                            if (ctx.hasMultipleDays) {
                                DropdownMenuItem({ Text("Day settings") }, { close { dialog = ListDialog.DaySettings } })
                            }
                            DropdownMenuItem({ Text("Switch or manage templates") }, { close { dialog = ListDialog.Manage } })
                            DropdownMenuItem({ Text("New template") }, { close { c.begin(TemplateDraft("", emptyList(), focus = ctx.day)) } })
                            DropdownMenuItem({ Text("Duplicate template") }, {
                                close { c.begin(TemplateDraft(uniqueTemplateName(current.name + " copy", c.shelf.lists), current.ids, focus = ctx.day)) }
                            })
                            if (generated != null) DropdownMenuItem({ Text("Copy current workout") }, { close { copyGenerated() } })
                            if (state.history.isNotEmpty()) DropdownMenuItem({ Text("Copy from history") }, { close { dialog = ListDialog.History } })
                        }
                    }
                }
            }

            if (editing || current != null) {
                Text("${ids.size} exercises" + (plan?.let { " · ~${it.estimatedMinutes} min" } ?: ""))
                if (over) Text("Above your ${ctx.profile.durationMinutes} min target. All exercises kept.", color = MaterialTheme.colorScheme.primary)
                if (editing && ids.isNotEmpty()) {
                    val hints = templateCoverage(ctx.scope.focus, ids.mapNotNull(preview.rows::get))
                    TextButton(onClick = { coverageExpanded = !coverageExpanded }) {
                        Text(if (coverageExpanded) "Hide muscle coverage" else "Muscle coverage & tips  ▾")
                    }
                    if (coverageExpanded) hints.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
                }
                if (preview.problems.isNotEmpty() && !editing && current != null) {
                    Text("Review unavailable exercises before starting.", color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = { edit(current, true) }) { Text("Adjust for today") }
                }

                val moves = plan?.exercises?.associateBy { it.exerciseId }.orEmpty()
                ids.forEachIndexed { index, id ->
                    val row = preview.rows[id]
                    val move = moves[id]
                    val problem = preview.problems[id]
                    HorizontalDivider()
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "${index + 1}. ${row?.name ?: if (problem != null) "Missing exercise #$id" else "Loading…"}",
                                Modifier.weight(1f).clickable(enabled = row != null) { onDetails(id) },
                                fontWeight = FontWeight.Medium,
                            )
                            if (!editing && row != null) TextButton(onClick = { onHistory(id, row.name) }) { Text("History") }
                        }
                        if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)
                        if (move != null) {
                            Text(formatTodayTargetSummary(move, ctx.profile.units), style = MaterialTheme.typography.bodyMedium)
                        }
                        if (editing) Row(verticalAlignment = Alignment.CenterVertically) {
                            listOf(-1, 1).forEach { offset ->
                                val direction = if (offset < 0) "up" else "down"
                                IconButton(
                                    onClick = { c.change(ids.toMutableList().apply { add(index + offset, removeAt(index)) }) },
                                    enabled = index + offset in ids.indices,
                                    modifier = Modifier.semantics { contentDescription = "Move ${row?.name} $direction" },
                                ) { Text(if (offset < 0) "↑" else "↓", style = MaterialTheme.typography.titleLarge) }
                            }
                            TextButton(onClick = { onPick(id) }) { Text("Replace") }
                            TextButton(onClick = { c.change(ids - id) }) { Text(if (temporary) "Skip" else "Remove") }
                        }
                    }
                }

                if (!editing && current != null && plan != null) {
                    HorizontalDivider()
                    TextButton(onClick = {
                        comparisonExpanded = !comparisonExpanded
                        if (comparisonExpanded) c.loadComparisonIfNeeded()
                    }) {
                        Text(if (comparisonExpanded) "Hide last similar session" else "Last similar session  ▾")
                    }
                    if (comparisonExpanded) {
                        LastSimilarSessionSection(c.comparisonState)
                    }
                }

                if (editing) OutlinedButton(onClick = { onPick(null) }, modifier = Modifier.fillMaxWidth()) { Text("Add exercises") }
                if (draft != null && !temporary) {
                    Button(onClick = c::save, enabled = ids.isNotEmpty() && draft.name.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                        Text("Save template")
                    }
                } else {
                    Button(
                        onClick = {
                            if (over) dialog = ListDialog.Duration else c.launchWorkout()
                        },
                        enabled = plan != null && preview.problems.isEmpty() && !c.starting,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Start Workout")
                    }
                }
                if (editing) TextButton(onClick = { dialog = ListDialog.Discard }) {
                    Text(if (temporary) "Undo today's changes" else "Discard draft")
                }
            }
        }
    }

    @Composable
    fun ProgressOverlay() {
        progress?.let { entry ->
            TemplateProgressDialog(c, ctx, state, entry, onProgressWorkout,
                onEditor = { day ->
                    progress = null
                    dialog = null
                    c.bind(state, requestedDay = day, reviewDay = true)
                },
                onClose = { progress = null },
            )
        }
    }
    if (dialog == null) ProgressOverlay()
    val active = dialog ?: return
    when (active) {
        ListDialog.DaySettings -> DaySettingsDialog(c = c, ctx = ctx, onDismiss = { dialog = null })
        ListDialog.Manage -> ManageTemplatesDialog(
            c = c,
            ctx = ctx,
            onDismiss = { dialog = null },
            onProgress = { item -> progress = ProgressEntry(ProgressKey(ctx.scope, item.id), null) },
            onOpenRevisions = { item, archived ->
                target = item
                targetIsArchived = archived
                dialog = ListDialog.Revisions
            },
            onOpenArchive = { item ->
                target = item
                targetIsArchived = false
                dialog = ListDialog.Archive
            },
            onOpenUnarchive = { item ->
                target = item
                targetIsArchived = true
                dialog = ListDialog.Unarchive
            },
            onOpenDelete = { item, archived ->
                target = item
                targetIsArchived = archived
                dialog = ListDialog.Delete
            },
        )
        ListDialog.Archive -> target?.let { item ->
            ArchiveOrDeleteTemplateDialog(
                c = c,
                ctx = ctx,
                target = item,
                isArchived = false,
                isDelete = false,
                onDismiss = { dialog = null },
            )
        }
        ListDialog.Delete -> target?.let { item ->
            ArchiveOrDeleteTemplateDialog(
                c = c,
                ctx = ctx,
                target = item,
                isArchived = targetIsArchived,
                isDelete = true,
                onDismiss = { dialog = null },
            )
        }
        ListDialog.Unarchive -> target?.let { item ->
            UnarchiveTemplateDialog(c = c, target = item, onDismiss = { dialog = null })
        }
        ListDialog.Revisions -> target?.let { item ->
            RevisionHistoryDialog(
                c = c,
                ctx = ctx,
                template = item,
                isArchived = targetIsArchived,
                onDismiss = { dialog = null },
            )
        }
        ListDialog.History, ListDialog.Discard, ListDialog.Duration -> AlertDialog(
            onDismissRequest = { dialog = null },
            title = {
                Text(
                    when (active) {
                        ListDialog.History -> "Copy exercises"
                        ListDialog.Discard -> "Discard these edits?"
                        ListDialog.Duration -> "Allow extra time?"
                        else -> ""
                    },
                )
            },
            text = {
                when (active) {
                    ListDialog.History -> LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(state.history, key = { it.id }) { workout ->
                            TextButton(onClick = { dialog = null; c.fromHistory(workout.id) }) {
                                Text("${workout.startedAtUtc.take(10)} · ${workout.title}\n${workout.exerciseNames.take(3).joinToString()}")
                            }
                        }
                    }
                    ListDialog.Discard -> Text("Your saved templates will stay unchanged.")
                    ListDialog.Duration -> Text("Estimated ${plan?.estimatedMinutes} minutes. Your target is ${ctx.profile.durationMinutes} minutes.")
                    else -> Unit
                }
            },
            confirmButton = {
                when (active) {
                    ListDialog.Discard -> TextButton(onClick = { c.discard(); dialog = null }) { Text("Discard") }
                    ListDialog.Duration -> TextButton(onClick = { dialog = null; c.launchWorkout() }) { Text("Start anyway") }
                    else -> Unit
                }
            },
            dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
        )
    }
    ProgressOverlay()
}

@Composable
private fun LastSimilarSessionSection(state: ComparisonLoadState) {
    when (state) {
        ComparisonLoadState.Idle, ComparisonLoadState.Loading -> {
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        ComparisonLoadState.FirstComparable -> {
            Text(
                "First comparable session",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        is ComparisonLoadState.Loaded -> {
            val comp = state.comparison
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    buildString {
                        append(comp.completedAtUtc.take(10))
                        append(" · Rev ${comp.previousRevision}")
                        if (comp.isOlderRevision) append(" (current: Rev ${comp.currentRevision})")
                        if (comp.previousName != comp.currentName) append(" · Saved as ${comp.previousName}")
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
                if (comp.loadUnit == null) {
                    Text(
                        "Load unit was not recorded for this earlier workout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (comp.includedSessionChanges) {
                    Text(
                        "Previous workout included session changes.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                comp.rows.forEach { row ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        val tag = when (row.status) {
                            ComparisonRowStatus.MATCHED -> null
                            ComparisonRowStatus.NEW -> "New"
                            ComparisonRowStatus.SKIPPED -> "Skipped"
                            ComparisonRowStatus.SUBSTITUTED -> "Substituted"
                            ComparisonRowStatus.REMOVED -> "Removed"
                            ComparisonRowStatus.INTENSITY_MISMATCH -> "Different intensity"
                        }
                        Text(
                            row.exerciseName + (tag?.let { " · $it" }.orEmpty()),
                            fontWeight = FontWeight.Medium,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        row.todayTargetSummary?.let {
                            Text("Today: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                        row.note?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (row.previousActualSets.isNotEmpty()) {
                            Text(
                                "Last: " + row.previousActualSets.mapIndexed { idx, s -> "S${idx + 1} $s" }.joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
                if (comp.removedRows.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Removed from current template", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    comp.removedRows.forEach { rem ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${rem.exerciseName} · Removed", style = MaterialTheme.typography.bodyMedium)
                            rem.note?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (rem.previousActualSets.isNotEmpty()) {
                                Text(
                                    "Last: " + rem.previousActualSets.mapIndexed { idx, s -> "S${idx + 1} $s" }.joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
