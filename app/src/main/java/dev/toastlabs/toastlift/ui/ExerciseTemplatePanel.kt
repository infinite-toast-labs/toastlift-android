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

private enum class ListDialog { History, Manage, Delete, Discard, Duration }

@Composable
internal fun ExerciseTemplatePanel(
    c: ExerciseTemplateController,
    state: AppUiState,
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
    var expanded by remember(ctx, draft?.editing) { mutableStateOf(false) }
    var menu by remember(ctx) { mutableStateOf(false) }
    var dialog by remember(ctx) { mutableStateOf<ListDialog?>(null) }
    var target by remember(ctx) { mutableStateOf<ExerciseTemplate?>(null) }
    val generated = state.generatedWorkout?.takeIf {
        it.exercises.isNotEmpty() && it.locationModeId == ctx.scope.location &&
            (it.origin != "generated" || it.focusKey == ctx.day)
    }
    val heading = generatedWorkoutFocusDisplayName(ctx.day)

    fun edit(item: ExerciseTemplate, today: Boolean = false) =
        c.begin(TemplateDraft(item.name, item.ids, item.id, today))
    fun copyGenerated() {
        generated?.let { c.begin(TemplateDraft("Main", it.exercises.map { row -> row.exerciseId }.distinct())) }
    }

    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("${ctx.split.name} · ${ctx.locationName}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(heading, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (ctx.split.name != "Adaptive") TextButton(onClick = onSwap) { Text("Swap") }
            }
            c.message?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (!editing && current == null) {
                Text("Choose the exercises you want to repeat here. ToastLift updates your targets each session.")
                Button(onClick = { c.begin(TemplateDraft("Main", emptyList())); onPick(null) }) { Text("Add exercises") }
                if (generated != null) TextButton(onClick = { copyGenerated() }) { Text("Use current workout") }
                if (state.history.isNotEmpty()) TextButton(onClick = { dialog = ListDialog.History }) { Text("Choose from history") }
            } else if (draft != null) {
                if (temporary) {
                    Text("Today only · ${draft.name}", fontWeight = FontWeight.Bold)
                    Text("Changes won't affect your saved list.", style = MaterialTheme.typography.bodySmall)
                } else {
                    OutlinedTextField(
                        value = draft.name, onValueChange = c::rename, singleLine = true,
                        label = { Text("Template name") }, modifier = Modifier.fillMaxWidth(),
                    )
                    val shared = when (ctx.split.name) {
                        "Upper/Lower" -> if (ctx.scope.focus != "full_body") "Shared by Day 1 and Day 2." else ""
                        FORMULA_A_SPLIT_PROGRAM_NAME, FORMULA_B_SPLIT_PROGRAM_NAME -> "Shared by Heavy and High Reps."
                        else -> ""
                    }
                    if (shared.isNotEmpty()) Text(shared, style = MaterialTheme.typography.bodySmall)
                }
            } else if (current != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(current.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    if (current != c.shelf.lists.first()) Text("Today only", style = MaterialTheme.typography.labelSmall)
                    Box {
                        IconButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Template options" }) {
                            Text("⋮", style = MaterialTheme.typography.headlineMedium)
                        }
                        DropdownMenu(menu, { menu = false }) {
                            fun close(action: () -> Unit) { menu = false; action() }
                            DropdownMenuItem({ Text("Edit today's workout") }, { close { edit(current, true) } })
                            DropdownMenuItem({ Text("Edit or rename template") }, { close { edit(current) } })
                            DropdownMenuItem({ Text("Switch or manage templates") }, { close { dialog = ListDialog.Manage } })
                            DropdownMenuItem({ Text("New template") }, { close { c.begin(TemplateDraft("", emptyList())) } })
                            DropdownMenuItem({ Text("Duplicate template") }, { close { c.begin(TemplateDraft(current.name + " copy", current.ids)) } })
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
                    TextButton(onClick = { expanded = !expanded }) {
                        Text(if (expanded) "Hide muscle coverage" else "Muscle coverage & tips  ▾")
                    }
                    if (expanded) hints.forEach { Text(it, style = MaterialTheme.typography.bodyMedium) }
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
                            Text("${index + 1}. ${row?.name ?: if (problem != null) "Missing exercise #$id" else "Loading…"}",
                                Modifier.weight(1f).clickable(enabled = row != null) { onDetails(id) }, fontWeight = FontWeight.Medium)
                            if (!editing && row != null) TextButton(onClick = { onHistory(id, row.name) }) { Text("History") }
                        }
                        if (problem != null) Text(problem, color = MaterialTheme.colorScheme.error)
                        if (move != null) {
                            val reps = if (move.startingSets.firstOrNull()?.workUnitValues.isNullOrEmpty()) "${move.repRange} reps" else move.repRange
                            val weight = move.suggestedWeight?.let { " · ${it.toString().removeSuffix(".0")} ${if (ctx.profile.units == "metric") "kg" else "lb"}" }.orEmpty()
                            val rest = if (move.restSeconds > 0) " · ${move.restSeconds}s rest" else ""
                            Text("${move.sets} sets · $reps$weight$rest", style = MaterialTheme.typography.bodyMedium)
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
                if (editing) OutlinedButton(onClick = { onPick(null) }, modifier = Modifier.fillMaxWidth()) { Text("Add exercises") }
                if (draft != null && !temporary) {
                    Button(onClick = c::save, enabled = ids.isNotEmpty() && draft.name.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                        Text("Save template")
                    }
                } else {
                    Button(onClick = {
                        if (over) dialog = ListDialog.Duration else c.launchWorkout()
                    }, enabled = plan != null && preview.problems.isEmpty() && !c.starting, modifier = Modifier.fillMaxWidth()) {
                        Text("Start Workout")
                    }
                }
                if (editing) TextButton(onClick = { dialog = ListDialog.Discard }) {
                    Text(if (temporary) "Undo today's changes" else "Discard draft")
                }
            }
        }
    }

    val active = dialog ?: return
    AlertDialog(
        onDismissRequest = { dialog = null },
        title = { Text(when (active) {
            ListDialog.Manage -> "Templates · ${ctx.locationName}"
            ListDialog.History -> "Copy exercises"
            ListDialog.Delete -> "Delete ${target?.name}?"
            ListDialog.Discard -> "Discard these edits?"
            ListDialog.Duration -> "Allow extra time?"
        }) },
        text = {
            when (active) {
                ListDialog.History -> LazyColumn {
                    items(state.history, key = { it.id }) { workout ->
                        TextButton(onClick = { dialog = null; c.fromHistory(workout.id) }) {
                            Text("${workout.startedAtUtc.take(10)} · ${workout.title}\n${workout.exerciseNames.take(3).joinToString()}")
                        }
                    }
                }
                ListDialog.Manage -> LazyColumn {
                    items(c.shelf.lists, key = { it.id }) { item ->
                        Column {
                            Text(item.name + if (item == c.shelf.lists.first()) " · Default" else "", fontWeight = FontWeight.Bold)
                            Row {
                                TextButton(onClick = { c.select(item.id); dialog = null }) { Text("Use") }
                                if (item != c.shelf.lists.first()) TextButton(onClick = { c.makeDefault(item.id); c.select(item.id); dialog = null }) { Text("Set default") }
                                TextButton(onClick = { target = item; dialog = ListDialog.Delete }) { Text("Delete") }
                            }
                        }
                    }
                }
                ListDialog.Delete -> {
                    if (target == c.shelf.lists.first() && c.shelf.lists.size > 1) {
                        LazyColumn {
                            item { Text("Choose the new default to confirm deletion.") }
                            items(c.shelf.lists.drop(1)) { item ->
                                TextButton(onClick = { c.delete(target!!.id, item.id); dialog = null }) { Text(item.name) }
                            }
                        }
                    } else Text("Workout history will be preserved.")
                }
                ListDialog.Discard -> Text("Your saved templates will stay unchanged.")
                ListDialog.Duration -> Text("Estimated ${plan?.estimatedMinutes} minutes. Your target is ${ctx.profile.durationMinutes} minutes.")
            }
        },
        confirmButton = {
            when (active) {
                ListDialog.Delete -> if (target != c.shelf.lists.first() || c.shelf.lists.size == 1) {
                    TextButton(onClick = { c.delete(target!!.id, null); dialog = null }) { Text("Delete") }
                }
                ListDialog.Discard -> TextButton(onClick = { c.discard(); dialog = null }) { Text("Discard") }
                ListDialog.Duration -> TextButton(onClick = { dialog = null; c.launchWorkout() }) { Text("Start anyway") }
                else -> Unit
            }
        },
        dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
    )
}
