package dev.toastlabs.toastlift.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.toastlabs.toastlift.data.*

@Composable
internal fun DaySettingsDialog(
    c: ExerciseTemplateController,
    ctx: TemplateContext,
    onDismiss: () -> Unit,
) {
    val shelf = c.shelf
    val dayLabel = generatedWorkoutFocusDisplayName(ctx.day)
    val assignedId = shelf.dayAssignments[ctx.day]
    val orphaned = shelf.isOrphanedAssignment(ctx.day)
    val assignedTemplate = assignedId?.let { id -> shelf.lists.find { it.id == id } }
    val sharedDefault = shelf.sharedDefault
    var pendingAssignId by remember(ctx, shelf) { mutableStateOf<String?>(null) }
    var confirmReturnShared by remember(ctx, shelf) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Day settings · $dayLabel") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when {
                    orphaned -> {
                        Text(
                            "This day's assigned template is no longer available." +
                                (sharedDefault?.let { " Currently falling back to shared default: ${it.name}." } ?: ""),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    assignedTemplate != null -> {
                        Text("Using a separate template for $dayLabel: ${assignedTemplate.name}.")
                    }
                    sharedDefault != null -> {
                        Text("Using shared default: ${sharedDefault.name}.")
                    }
                    else -> {
                        Text("No active templates in this scope yet.")
                    }
                }

                if (assignedId != null) {
                    if (confirmReturnShared) {
                        Text(
                            "Return $dayLabel to shared default (${sharedDefault?.name ?: "none"})? The separate list stays available in your templates.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { c.returnDayToSharedDefault(ctx.day); onDismiss() }) {
                                Text("Confirm return")
                            }
                            TextButton(onClick = { confirmReturnShared = false }) { Text("Back") }
                        }
                    } else {
                        OutlinedButton(
                            onClick = { confirmReturnShared = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Return to shared default")
                        }
                    }
                } else {
                    Text(
                        "Use shared default is currently active.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                if (shelf.lists.isNotEmpty()) {
                    HorizontalDivider()
                    Text("Use a separate template for this day", fontWeight = FontWeight.SemiBold)
                    val baseForDuplicate = c.selected ?: sharedDefault
                    if (baseForDuplicate != null) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                c.beginDuplicateForDay(baseForDuplicate, ctx.day)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Duplicate ${baseForDuplicate.name} for $dayLabel")
                        }
                        Text(
                            "Creates an independent copy and assigns it to $dayLabel only after you save.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Text("Or select an active list in this scope:", style = MaterialTheme.typography.labelMedium)
                    shelf.lists.forEach { item ->
                        val isCurrent = assignedId == item.id
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = pendingAssignId == item.id || (pendingAssignId == null && isCurrent),
                                onClick = { pendingAssignId = item.id },
                            )
                            Column(Modifier.weight(1f)) {
                                Text(
                                    item.name + if (item == sharedDefault) " · Shared default" else "",
                                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal,
                                )
                            }
                        }
                    }

                    pendingAssignId?.let { chosenId ->
                        val chosen = shelf.lists.find { it.id == chosenId }
                        if (chosen != null) {
                            val linkedDays = (shelf.affectedDays(chosen.id, ctx.siblingDays) + ctx.day).distinct()
                            Text(
                                "Selecting ${chosen.name} links its future edits across ${linkedDays.joinToString(" and ") { generatedWorkoutFocusDisplayName(it) }}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val chosenId = pendingAssignId
            if (chosenId != null && chosenId != assignedId) {
                TextButton(onClick = { c.assignDay(ctx.day, chosenId); onDismiss() }) {
                    Text("Save assignment")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ManageTemplatesDialog(
    c: ExerciseTemplateController,
    ctx: TemplateContext,
    onDismiss: () -> Unit,
    onProgress: (ExerciseTemplate) -> Unit,
    onOpenRevisions: (ExerciseTemplate, Boolean) -> Unit,
    onOpenArchive: (ExerciseTemplate) -> Unit,
    onOpenUnarchive: (ExerciseTemplate) -> Unit,
    onOpenDelete: (ExerciseTemplate, Boolean) -> Unit,
) {
    var showArchived by remember { mutableStateOf(false) }
    var pendingDayAssign by remember { mutableStateOf<ExerciseTemplate?>(null) }
    val shelf = c.shelf
    val sharedDefault = shelf.sharedDefault
    val resolvedDefault = c.resolvedDefault

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Templates · ${ctx.locationName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showArchived,
                        onClick = { showArchived = false },
                        label = { Text("Active (${shelf.lists.size})") },
                    )
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = true },
                        label = { Text("Archived (${shelf.archived.size})") },
                    )
                }

                if (!showArchived) {
                    if (shelf.lists.isEmpty()) {
                        Text("No active templates in this scope.")
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(shelf.lists, key = { it.id }) { item ->
                                val isShared = item == sharedDefault
                                val isAssignedHere = shelf.dayAssignments[ctx.day] == item.id
                                val isUsingToday = c.isOneSessionOverride && c.selected?.id == item.id
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        buildString {
                                            append(item.name)
                                            append(" · Rev ${item.revision}")
                                            if (isShared) append(" · Shared default")
                                            if (isAssignedHere) append(" · Default for ${generatedWorkoutFocusDisplayName(ctx.day)}")
                                            if (isUsingToday) append(" · Using today")
                                        },
                                        fontWeight = FontWeight.Bold,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        TextButton(onClick = { c.select(item.id); onDismiss() }) { Text("Use today") }
                                        if (!isShared) {
                                            TextButton(onClick = { c.makeDefault(item.id) }) { Text("Set shared default") }
                                        }
                                        if (ctx.hasMultipleDays && !isAssignedHere) {
                                            TextButton(onClick = { pendingDayAssign = item }) { Text("Set default for this day") }
                                        }
                                        TextButton(onClick = { onProgress(item) }) { Text("Progress") }
                                        TextButton(onClick = { onOpenRevisions(item, false) }) { Text("Revision history") }
                                        TextButton(onClick = { onOpenArchive(item) }) { Text("Archive") }
                                        TextButton(onClick = { onOpenDelete(item, false) }) { Text("Delete") }
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                } else {
                    if (shelf.archived.isEmpty()) {
                        Text("No archived templates.")
                    } else {
                        LazyColumn(
                            modifier = Modifier.heightIn(max = 360.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(shelf.archived, key = { it.id }) { item ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "${item.name} · Rev ${item.revision} · ${item.ids.size} exercises",
                                        fontWeight = FontWeight.Bold,
                                    )
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        TextButton(onClick = { onOpenUnarchive(item) }) { Text("Unarchive") }
                                        TextButton(onClick = { onProgress(item) }) { Text("Progress") }
                                        TextButton(onClick = { onOpenRevisions(item, true) }) { Text("Revision history") }
                                        TextButton(onClick = { onOpenDelete(item, true) }) { Text("Delete") }
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )

    pendingDayAssign?.let { item ->
        val dayLabel = generatedWorkoutFocusDisplayName(ctx.day)
        AlertDialog(
            onDismissRequest = { pendingDayAssign = null },
            title = { Text("Set default for $dayLabel?") },
            text = {
                Text(
                    "Assign ${item.name} as the default for $dayLabel. Future edits to ${item.name} will apply to every day using it." +
                        if (resolvedDefault != null && resolvedDefault.id != item.id) " Other days keep their current defaults." else "",
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    c.assignDay(ctx.day, item.id)
                    pendingDayAssign = null
                    onDismiss()
                }) { Text("Confirm") }
            },
            dismissButton = { TextButton(onClick = { pendingDayAssign = null }) { Text("Cancel") } },
        )
    }
}

@Composable
internal fun ArchiveOrDeleteTemplateDialog(
    c: ExerciseTemplateController,
    ctx: TemplateContext,
    target: ExerciseTemplate,
    isArchived: Boolean,
    isDelete: Boolean,
    onDismiss: () -> Unit,
) {
    val shelf = c.shelf
    val remaining = if (isArchived) shelf.lists else shelf.lists.filterNot { it.id == target.id }
    val isSharedDefault = !isArchived && shelf.lists.firstOrNull()?.id == target.id
    val needsSharedReplacement = isSharedDefault && remaining.isNotEmpty()
    val affectedDays = if (isArchived) emptyList() else shelf.affectedDays(target.id, ctx.siblingDays)
    val explicitDays = shelf.explicitlyAssignedDays(target.id)
    val pendingDraftBlocked = if (isDelete) shelf.hasPendingDraftForTemplate(target.id) else shelf.editDrafts.containsKey(target.id)
    var chosenSharedReplacement by remember(target.id) { mutableStateOf(remaining.firstOrNull()?.id) }
    var dayRepairChoice by remember(target.id) { mutableStateOf<String?>(null) } // null = return to shared default
    var localError by remember(target.id) { mutableStateOf<String?>(null) }

    val actionVerb = if (isDelete) "Delete" else "Archive"
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("$actionVerb ${target.name}?") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                localError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (pendingDraftBlocked) {
                    Text(
                        "Finish or discard pending drafts for ${target.name} before ${actionVerb.lowercase()}ing it.",
                        color = MaterialTheme.colorScheme.error,
                    )
                } else {
                    if (isDelete) {
                        Text("Editable revision history for ${target.name} will be permanently removed. Historical workout records will be preserved.")
                    } else {
                        Text("${target.name} will be removed from active selection and defaults. Its ID, revisions, and history will be preserved.")
                    }
                    if (!isArchived && remaining.isEmpty()) {
                        Text(
                            "This is the last active template for this workout. Confirming leaves this scope empty until you create or unarchive a template.",
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    if (affectedDays.isNotEmpty()) {
                        Text("Affected days: ${affectedDays.joinToString(", ") { generatedWorkoutFocusDisplayName(it) }}")
                    }
                    if (needsSharedReplacement) {
                        Text("Choose the new shared default:", fontWeight = FontWeight.SemiBold)
                        remaining.forEach { item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(
                                    selected = chosenSharedReplacement == item.id,
                                    onClick = { chosenSharedReplacement = item.id },
                                )
                                Text(item.name)
                            }
                        }
                    }
                    if (explicitDays.isNotEmpty() && remaining.isNotEmpty()) {
                        Text(
                            "Day-specific assignments (${explicitDays.joinToString(", ") { generatedWorkoutFocusDisplayName(it) }}):",
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = dayRepairChoice == null, onClick = { dayRepairChoice = null })
                            Text("Return to shared default")
                        }
                        remaining.forEach { item ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                RadioButton(selected = dayRepairChoice == item.id, onClick = { dayRepairChoice = item.id })
                                Text("Assign ${item.name}")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (!pendingDraftBlocked) {
                val canConfirm = !needsSharedReplacement || chosenSharedReplacement != null
                TextButton(
                    enabled = canConfirm,
                    onClick = {
                        val rep = if (needsSharedReplacement) chosenSharedReplacement else null
                        if (isDelete) {
                            c.delete(target.id, rep, dayRepairChoice, onError = { localError = it }, onSuccess = onDismiss)
                        } else {
                            c.archive(target.id, rep, dayRepairChoice, onError = { localError = it }, onSuccess = onDismiss)
                        }
                    },
                ) { Text(actionVerb) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun UnarchiveTemplateDialog(
    c: ExerciseTemplateController,
    target: ExerciseTemplate,
    onDismiss: () -> Unit,
) {
    val hasCollision = c.shelf.lists.any { it.name.equals(target.name, ignoreCase = true) }
    var nameInput by remember(target.id, hasCollision) {
        mutableStateOf(if (hasCollision) uniqueTemplateName(target.name, c.shelf.lists) else target.name)
    }
    var localError by remember(target.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Unarchive ${target.name}?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                localError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                Text(
                    if (c.shelf.lists.isEmpty()) {
                        "Restores ${target.name} with its revision history as the shared default. Previous day-specific overrides remain cleared."
                    } else {
                        "Restores ${target.name} with its revision history without changing your current shared default or day assignments."
                    },
                )
                if (hasCollision) {
                    Text(
                        "An active template named \"${target.name}\" already exists. Choose a different name to restore it.",
                        color = MaterialTheme.colorScheme.error,
                    )
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it; localError = null },
                        label = { Text("Template name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !hasCollision || nameInput.isNotBlank(),
                onClick = {
                    val overrideName = if (hasCollision) nameInput else null
                    c.unarchive(target.id, overrideName, onError = { localError = it }, onSuccess = onDismiss)
                },
            ) { Text("Unarchive") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
internal fun RevisionHistoryDialog(
    c: ExerciseTemplateController,
    ctx: TemplateContext,
    template: ExerciseTemplate,
    isArchived: Boolean,
    onDismiss: () -> Unit,
) {
    val entries = remember(template) { template.revisionHistory() }
    var selectedRestore by remember(template) { mutableStateOf<TemplateRevision?>(null) }
    var exerciseMap by remember(template.id) { mutableStateOf<Map<Long, ExerciseSummary>>(emptyMap()) }

    LaunchedEffect(template) {
        val allIds = (template.ids + template.revisions.flatMap { it.ids }).distinct()
        c.loadExerciseSummaries(allIds) { exerciseMap = it }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Revision history · ${template.name}") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(entries, key = { it.revisionNumber }) { item ->
                    val rev = item.entry
                    if (rev == null) {
                        Column {
                            Text(
                                "Revision ${item.revisionNumber} · Unavailable",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            HorizontalDivider()
                        }
                    } else {
                        val isCurrent = rev.revision == template.revision
                        val timestampLabel = when {
                            rev.savedAtUtc != null -> rev.savedAtUtc.take(16).replace("T", " ")
                            rev.observedAtUtc != null -> "Date unknown · Used ${rev.observedAtUtc.take(10)}"
                            else -> "Date unknown"
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "Revision ${rev.revision}" + if (isCurrent) " · Current" else "",
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                if (!isArchived && !isCurrent) {
                                    TextButton(onClick = { selectedRestore = rev }) { Text("Restore") }
                                }
                            }
                            Text(timestampLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${rev.name} · ${rev.ids.size} exercises", style = MaterialTheme.typography.bodyMedium)
                            val previewNames = rev.ids.take(4).joinToString { id -> exerciseMap[id]?.name ?: "#$id" }
                            if (previewNames.isNotEmpty()) {
                                Text(previewNames + if (rev.ids.size > 4) "…" else "", style = MaterialTheme.typography.bodySmall)
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )

    selectedRestore?.let { rev ->
        val diff = remember(template, rev) { computeTemplateDiff(template.name, template.ids, rev.name, rev.ids) }
        val nameCollision = c.shelf.lists.any { it.id != template.id && it.name.equals(rev.name, ignoreCase = true) }
        var overrideName by remember(rev) {
            mutableStateOf(if (nameCollision) uniqueTemplateName(rev.name, c.shelf.lists) else rev.name)
        }
        var localError by remember(rev) { mutableStateOf<String?>(null) }
        val affected = c.affectedDaysFor(template.id)

        AlertDialog(
            onDismissRequest = { selectedRestore = null },
            title = { Text("Restore Revision ${rev.revision}?") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    localError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Text(
                        "Creates Revision ${template.revision + 1}. Completed and active workouts are unchanged.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (affected.isNotEmpty()) {
                        Text("Affected days: ${affected.joinToString(", ") { generatedWorkoutFocusDisplayName(it) }}")
                    }
                    TemplateDiffView(diff = diff, exerciseNames = exerciseMap)
                    if (nameCollision) {
                        Text(
                            "Another active template is named \"${rev.name}\". Choose a name for the restored revision:",
                            color = MaterialTheme.colorScheme.error,
                        )
                        OutlinedTextField(
                            value = overrideName,
                            onValueChange = { overrideName = it; localError = null },
                            label = { Text("Template name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !nameCollision || overrideName.isNotBlank(),
                    onClick = {
                        c.restoreRevision(
                            id = template.id,
                            revisionNumber = rev.revision,
                            overrideName = if (nameCollision) overrideName else null,
                            onError = { localError = it },
                            onSuccess = {
                                selectedRestore = null
                                onDismiss()
                            },
                        )
                    },
                ) { Text("Restore revision") }
            },
            dismissButton = { TextButton(onClick = { selectedRestore = null }) { Text("Cancel") } },
        )
    }
}

@Composable
internal fun TemplateDiffView(
    diff: TemplateDiff,
    exerciseNames: Map<Long, ExerciseSummary>,
) {
    fun label(id: Long) = exerciseNames[id]?.name ?: "Unavailable exercise #$id"

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (diff.nameChanged) {
            Text("Name: ${diff.beforeName} → ${diff.afterName}", fontWeight = FontWeight.Medium)
        }
        if (!diff.hasChanges) {
            Text("No exercise or order changes.", style = MaterialTheme.typography.bodySmall)
        } else {
            diff.addedIds.forEach { id ->
                Text("+ ${label(id)}", color = MaterialTheme.colorScheme.primary)
            }
            diff.removedIds.forEach { id ->
                Text("− ${label(id)}", color = MaterialTheme.colorScheme.error)
            }
            diff.moved.forEach { move ->
                Text("↕ ${label(move.exerciseId)} (#${move.fromIndex + 1} → #${move.toIndex + 1})")
            }
        }
        Text("Resulting order:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
        diff.afterIds.forEachIndexed { idx, id ->
            Text("${idx + 1}. ${label(id)}", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
internal fun SaveChangesToTemplateDialog(
    controller: ExerciseTemplateController,
    onMessage: (String) -> Unit,
) {
    val dialog = controller.saveToTemplateDialog ?: return
    val check = dialog.check
    var showSaveAsNew by remember(dialog) { mutableStateOf(check.status == TemplateSaveSourceStatus.DELETED) }
    var newName by remember(dialog) {
        val base = dialog.fallbackName?.ifBlank { null } ?: check.sourceTemplate?.name ?: "Template"
        mutableStateOf("$base copy")
    }
    var staleReviewed by remember(dialog) { mutableStateOf(false) }
    var archivedReviewed by remember(dialog) { mutableStateOf(false) }
    var unarchiveName by remember(dialog) { mutableStateOf(check.sourceTemplate?.name.orEmpty()) }

    AlertDialog(
        onDismissRequest = controller::clearSaveDialog,
        title = { Text("Save changes to template") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                controller.saveToTemplateError?.let { err ->
                    Text(err, color = MaterialTheme.colorScheme.error)
                }

                when (check.status) {
                    TemplateSaveSourceStatus.FRESH -> {
                        Text(
                            "Update ${check.sourceTemplate?.name ?: "template"} with this exercise list, or save as a new template. Sets, loads, reps, and rest stay calculated per session.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    TemplateSaveSourceStatus.STALE -> {
                        Text(
                            "This template changed since your session started (Rev ${dialog.baseRevision ?: "?"} → Rev ${check.sourceTemplate?.revision ?: "?"}). Review the diff against the latest version before updating, or save as a new template.",
                            color = MaterialTheme.colorScheme.error,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = staleReviewed, onCheckedChange = { staleReviewed = it })
                            Text("I reviewed the diff against Rev ${check.sourceTemplate?.revision}")
                        }
                    }
                    TemplateSaveSourceStatus.ARCHIVED -> {
                        Text(
                            "\"${check.sourceTemplate?.name}\" is archived. Review to restore and update it, or save as a new template.",
                            color = MaterialTheme.colorScheme.error,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = archivedReviewed, onCheckedChange = { archivedReviewed = it })
                            Text("Restore and update archived template")
                        }
                        if (archivedReviewed) {
                            OutlinedTextField(
                                value = unarchiveName,
                                onValueChange = { unarchiveName = it },
                                label = { Text("Restored template name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                    TemplateSaveSourceStatus.DELETED -> {
                        Text(
                            "The original template was deleted. Save these exercises as a new template instead.",
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                if (check.affectedDays.isNotEmpty() && !showSaveAsNew) {
                    Text(
                        "Affected days: ${check.affectedDays.joinToString(", ") { generatedWorkoutFocusDisplayName(it) }}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }

                if (check.unavailableIds.isNotEmpty()) {
                    Text(
                        "Some exercises are currently unavailable (${check.unavailableIds.joinToString { "#$it" }}). Their positions are preserved; replace or remove them later in Edit template.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }

                HorizontalDivider()
                TemplateDiffView(diff = check.diff, exerciseNames = dialog.exerciseNames)

                if (showSaveAsNew) {
                    HorizontalDivider()
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("New template name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        "Your current defaults and day assignments stay unchanged.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (showSaveAsNew) {
                    TextButton(
                        enabled = !controller.saveToTemplateBusy && newName.isNotBlank(),
                        onClick = {
                            controller.confirmSaveAsNewFromDialog(newName, onCompleted = onMessage)
                        },
                    ) { Text("Save as new") }
                } else {
                    TextButton(
                        enabled = !controller.saveToTemplateBusy,
                        onClick = { showSaveAsNew = true },
                    ) { Text("Save as new") }
                    if (check.status != TemplateSaveSourceStatus.DELETED) {
                        val updateEnabled = !controller.saveToTemplateBusy && when (check.status) {
                            TemplateSaveSourceStatus.FRESH -> true
                            TemplateSaveSourceStatus.STALE -> staleReviewed
                            TemplateSaveSourceStatus.ARCHIVED -> archivedReviewed && unarchiveName.isNotBlank()
                            TemplateSaveSourceStatus.DELETED -> false
                        }
                        TextButton(
                            enabled = updateEnabled,
                            onClick = {
                                controller.confirmUpdateFromSaveDialog(
                                    allowStale = check.status == TemplateSaveSourceStatus.STALE && staleReviewed,
                                    allowArchived = check.status == TemplateSaveSourceStatus.ARCHIVED && archivedReviewed,
                                    unarchiveName = if (check.status == TemplateSaveSourceStatus.ARCHIVED) unarchiveName else null,
                                    onCompleted = onMessage,
                                )
                            },
                        ) { Text("Update template") }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                enabled = !controller.saveToTemplateBusy,
                onClick = controller::clearSaveDialog,
            ) { Text("Cancel") }
        },
    )
}
