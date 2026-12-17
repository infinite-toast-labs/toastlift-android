package dev.toastlabs.toastlift.data

import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.util.UUID

internal class TemplateConflict(val reasons: Map<Long, String>) : IllegalArgumentException("Review template exercises")

internal data class TemplateScope(val split: Long, val location: Long, val focus: String) {
    val key get() = "$split/$location/$focus"

    companion object {
        fun parse(key: String): TemplateScope? {
            val parts = key.split("/", limit = 3)
            if (parts.size != 3) return null
            val split = parts[0].toLongOrNull() ?: return null
            val location = parts[1].toLongOrNull() ?: return null
            val focus = parts[2].trim()
            if (focus.isEmpty()) return null
            return TemplateScope(split, location, focus)
        }
    }
}

private fun JSONObject.idList(field: String = "ids"): List<Long> =
    getJSONArray(field).let { array -> List(array.length()) { array.getLong(it) } }

internal data class TemplateRevision(
    val revision: Int,
    val name: String,
    val ids: List<Long>,
    val savedAtUtc: String? = null,
    val observedAtUtc: String? = null,
) {
    init {
        require(revision > 0 && name.isNotBlank() && ids.isNotEmpty() && ids.distinct() == ids)
    }

    fun json(): JSONObject = JSONObject()
        .put("revision", revision)
        .put("name", name)
        .put("ids", JSONArray(ids))
        .apply {
            if (!savedAtUtc.isNullOrBlank()) put("savedAtUtc", savedAtUtc)
            if (!observedAtUtc.isNullOrBlank()) put("observedAtUtc", observedAtUtc)
        }

    companion object {
        fun read(row: JSONObject) = TemplateRevision(
            revision = row.getInt("revision"),
            name = row.getString("name"),
            ids = row.idList(),
            savedAtUtc = row.optString("savedAtUtc").ifBlank { null },
            observedAtUtc = row.optString("observedAtUtc").ifBlank { null },
        )
    }
}

internal data class TemplateRevisionHistoryItem(
    val revisionNumber: Int,
    val entry: TemplateRevision?,
)

internal data class ExerciseTemplate(
    val name: String,
    val ids: List<Long>,
    val id: String = UUID.randomUUID().toString(),
    val revision: Int = 1,
    val revisions: List<TemplateRevision> = listOf(TemplateRevision(revision, name, ids)),
    val archivedAtUtc: String? = null,
) {
    init {
        require(name.isNotBlank() && ids.isNotEmpty() && ids.distinct() == ids && revision > 0)
        require(revisions.isNotEmpty())
        require(revisions.distinctBy { it.revision }.size == revisions.size)
        require(revisions.all { it.revision in 1..revision })
        val current = revisions.firstOrNull { it.revision == revision }
        require(current != null && current.name == name && current.ids == ids)
    }

    fun revisionHistory(): List<TemplateRevisionHistoryItem> {
        val byNumber = revisions.associateBy { it.revision }
        return (revision downTo 1).map { num -> TemplateRevisionHistoryItem(num, byNumber[num]) }
    }

    fun json(): JSONObject = JSONObject()
        .put("id", id)
        .put("revision", revision)
        .put("name", name)
        .put("ids", JSONArray(ids))
        .put("revisions", JSONArray(revisions.sortedBy { it.revision }.map { it.json() }))
        .apply {
            if (!archivedAtUtc.isNullOrBlank()) put("archivedAtUtc", archivedAtUtc)
        }

    companion object {
        fun read(row: JSONObject): ExerciseTemplate {
            val name = row.getString("name")
            val ids = row.idList()
            val id = row.getString("id")
            val revision = row.getInt("revision")
            val archivedAtUtc = row.optString("archivedAtUtc").ifBlank { null }
            val rawRevs = row.optJSONArray("revisions")
            val revisions = if (rawRevs != null && rawRevs.length() > 0) {
                List(rawRevs.length()) { TemplateRevision.read(rawRevs.getJSONObject(it)) }
                    .sortedBy { it.revision }
            } else {
                listOf(TemplateRevision(revision = revision, name = name, ids = ids, savedAtUtc = null))
            }
            return ExerciseTemplate(
                name = name,
                ids = ids,
                id = id,
                revision = revision,
                revisions = revisions,
                archivedAtUtc = archivedAtUtc,
            )
        }
    }
}

internal data class TemplateSessionSnapshot(
    val id: String,
    val revision: Int,
    val name: String,
    val ids: List<Long>,
    val scope: String,
    val focus: String,
    val startedIds: List<Long>,
    val loadUnit: String? = null,
) {
    init {
        require(id.isNotBlank() && revision > 0 && name.isNotBlank())
        require(ids.isNotEmpty() && ids.distinct() == ids)
        require(startedIds.isNotEmpty() && startedIds.distinct() == startedIds)
        require(loadUnit == null || loadUnit == "imperial" || loadUnit == "metric")
    }

    fun json(): JSONObject = JSONObject()
        .put("id", id)
        .put("revision", revision)
        .put("name", name)
        .put("ids", JSONArray(ids))
        .put("scope", scope)
        .put("focus", focus)
        .put("startedIds", JSONArray(startedIds))
        .apply {
            if (loadUnit != null) put("loadUnit", loadUnit)
        }

    companion object {
        fun read(row: JSONObject): TemplateSessionSnapshot {
            val ids = row.idList()
            val startedIds = if (row.has("startedIds") && !row.isNull("startedIds")) {
                row.idList("startedIds")
            } else {
                ids
            }
            val rawUnit = row.optString("loadUnit").ifBlank { null }
            return TemplateSessionSnapshot(
                id = row.getString("id"),
                revision = row.getInt("revision"),
                name = row.getString("name"),
                ids = ids,
                scope = row.optString("scope"),
                focus = row.optString("focus"),
                startedIds = startedIds,
                loadUnit = rawUnit,
            )
        }
    }
}

internal data class TemplateDraft(
    val name: String,
    val ids: List<Long>,
    val editing: String? = null,
    val today: Boolean = false,
    val focus: String = "",
    val baseRevision: Int? = null,
    val assignToDay: String? = null,
) {
    fun json(): JSONObject = JSONObject()
        .put("name", name)
        .put("ids", JSONArray(ids))
        .put("editing", editing)
        .put("today", today)
        .put("focus", focus)
        .apply {
            if (baseRevision != null) put("baseRevision", baseRevision)
            if (!assignToDay.isNullOrBlank()) put("assignToDay", assignToDay)
        }

    companion object {
        fun read(row: JSONObject) = TemplateDraft(
            name = row.getString("name"),
            ids = row.idList(),
            editing = row.optString("editing").ifBlank { null },
            today = row.optBoolean("today", false),
            focus = row.optString("focus"),
            baseRevision = if (row.has("baseRevision") && !row.isNull("baseRevision")) row.getInt("baseRevision") else null,
            assignToDay = row.optString("assignToDay").ifBlank { null },
        )
    }
}

internal data class TemplateExerciseMove(
    val exerciseId: Long,
    val fromIndex: Int,
    val toIndex: Int,
)

internal data class TemplateDiff(
    val beforeName: String?,
    val afterName: String?,
    val addedIds: List<Long>,
    val removedIds: List<Long>,
    val moved: List<TemplateExerciseMove>,
    val beforeIds: List<Long>,
    val afterIds: List<Long>,
) {
    val nameChanged: Boolean get() = beforeName != null && afterName != null && beforeName != afterName
    val hasChanges: Boolean get() = nameChanged || beforeIds != afterIds
}

internal fun computeTemplateDiff(
    beforeName: String?,
    beforeIds: List<Long>,
    afterName: String?,
    afterIds: List<Long>,
): TemplateDiff {
    val beforeSet = beforeIds.toSet()
    val afterSet = afterIds.toSet()
    val added = afterIds.filter { it !in beforeSet }
    val removed = beforeIds.filter { it !in afterSet }
    val commonBefore = beforeIds.filter { it in afterSet }
    val commonAfter = afterIds.filter { it in beforeSet }
    val moved = if (commonBefore == commonAfter) {
        emptyList()
    } else {
        commonAfter.mapNotNull { id ->
            val relBefore = commonBefore.indexOf(id)
            val relAfter = commonAfter.indexOf(id)
            if (relBefore != relAfter) {
                TemplateExerciseMove(
                    exerciseId = id,
                    fromIndex = beforeIds.indexOf(id),
                    toIndex = afterIds.indexOf(id),
                )
            } else {
                null
            }
        }
    }
    return TemplateDiff(
        beforeName = beforeName,
        afterName = afterName,
        addedIds = added,
        removedIds = removed,
        moved = moved,
        beforeIds = beforeIds,
        afterIds = afterIds,
    )
}

internal enum class TemplateSaveSourceStatus {
    FRESH,
    STALE,
    ARCHIVED,
    DELETED,
}

internal data class TemplateSaveCheck(
    val status: TemplateSaveSourceStatus,
    val sourceTemplate: ExerciseTemplate?,
    val diff: TemplateDiff,
    val affectedDays: List<String>,
    val unavailableIds: List<Long>,
)

internal data class CompletedTemplateWorkoutSource(
    val workoutId: Long,
    val title: String,
    val startedAtUtc: String,
    val scope: TemplateScope,
    val snapshot: TemplateSessionSnapshot,
    val orderedExerciseIds: List<Long>,
)

// The first active list is the shared default. Day assignments override specific raw scheduled days within the scope.
// Sessions always keep the raw scheduled focus even when sibling days share a scope.
internal data class TemplateShelf(
    val lists: List<ExerciseTemplate> = emptyList(),
    val archived: List<ExerciseTemplate> = emptyList(),
    val dayAssignments: Map<String, String> = emptyMap(),
    val todayDrafts: Map<String, TemplateDraft> = emptyMap(),
    val editDrafts: Map<String, TemplateDraft> = emptyMap(),
    val newDrafts: Map<String, TemplateDraft> = emptyMap(),
) {
    init {
        val all = lists + archived
        require(all.distinctBy { it.id }.size == all.size) { "Duplicate template IDs are not allowed." }
        require(lists.map { it.name.lowercase() }.distinct().size == lists.size) { "Duplicate active template names are not allowed." }
        require(editDrafts.keys.all { id -> lists.any { it.id == id } }) { "Edit draft references unknown active template." }
        require(todayDrafts.values.all { it.today }) { "Temporary drafts must be marked for today." }
        require(editDrafts.all { (id, d) -> !d.today && d.editing == id }) { "Edit draft key must match editing ID." }
        require(newDrafts.values.all { !it.today && it.editing == null }) { "New draft must not reference an existing template." }
    }

    val sharedDefault: ExerciseTemplate? get() = lists.firstOrNull()

    fun isOrphanedAssignment(day: String): Boolean {
        val assignedId = dayAssignments[day] ?: return false
        return lists.none { it.id == assignedId }
    }

    fun resolvedDefaultForDay(day: String): ExerciseTemplate? =
        dayAssignments[day]?.let { id -> lists.find { it.id == id } } ?: lists.firstOrNull()

    fun resolve(day: String, oneSessionSelectionId: String? = null): ExerciseTemplate? =
        oneSessionSelectionId?.let { id -> lists.find { it.id == id } } ?: resolvedDefaultForDay(day)

    fun activeDraft(day: String, resolved: ExerciseTemplate?): TemplateDraft? =
        newDrafts[day] ?: todayDrafts[day] ?: resolved?.let { editDrafts[it.id] }

    fun affectedDays(templateId: String, siblingDays: List<String>): List<String> {
        if (siblingDays.isEmpty()) return emptyList()
        return siblingDays.filter { day -> resolvedDefaultForDay(day)?.id == templateId }
    }

    fun explicitlyAssignedDays(templateId: String): List<String> =
        dayAssignments.filterValues { it == templateId }.keys.toList()

    fun hasPendingDraftForTemplate(templateId: String): Boolean =
        editDrafts.containsKey(templateId) || todayDrafts.values.any { it.editing == templateId }

    fun assignDay(day: String, templateId: String): TemplateShelf {
        require(day.isNotBlank()) { "Scheduled day is required." }
        require(lists.any { it.id == templateId }) { "Template is not active." }
        return copy(dayAssignments = dayAssignments + (day to templateId))
    }

    fun clearDayAssignment(day: String): TemplateShelf =
        copy(dayAssignments = dayAssignments - day)

    fun makeDefault(id: String): TemplateShelf {
        val target = lists.first { it.id == id }
        return copy(lists = listOf(target) + lists.filterNot { it.id == id })
    }

    fun putDraft(draft: TemplateDraft): TemplateShelf = when {
        draft.today -> {
            require(draft.focus.isNotBlank()) { "Scheduled day is required for today's draft." }
            copy(todayDrafts = todayDrafts + (draft.focus to draft))
        }
        draft.editing != null -> {
            require(lists.any { it.id == draft.editing }) { "Template not found for edit draft." }
            copy(editDrafts = editDrafts + (draft.editing to draft))
        }
        else -> {
            require(draft.focus.isNotBlank()) { "Creating day is required for a new template draft." }
            copy(newDrafts = newDrafts + (draft.focus to draft))
        }
    }

    fun removeDraft(draft: TemplateDraft): TemplateShelf = when {
        draft.today -> copy(todayDrafts = todayDrafts - draft.focus)
        draft.editing != null -> copy(editDrafts = editDrafts - draft.editing)
        else -> copy(newDrafts = newDrafts - draft.focus)
    }

    fun save(
        edit: TemplateDraft,
        nowUtc: String = Instant.now().toString(),
    ): Pair<TemplateShelf, ExerciseTemplate> {
        require(!edit.today) { "Temporary edits cannot be saved as a draft edit." }
        val trimmed = edit.name.trim()
        require(trimmed.isNotBlank()) { "Enter a template name." }
        require(edit.ids.isNotEmpty()) { "Add at least one exercise." }
        require(edit.ids.distinct() == edit.ids) { "Remove duplicate exercises before saving." }
        require(lists.none { it.id != edit.editing && it.name.equals(trimmed, ignoreCase = true) }) {
            "Choose a different name"
        }
        val previous = edit.editing?.let { id ->
            lists.find { it.id == id } ?: throw IllegalArgumentException("Template not found.")
        }
        val updated = when {
            previous == null -> ExerciseTemplate(
                name = trimmed,
                ids = edit.ids,
                id = UUID.randomUUID().toString(),
                revision = 1,
                revisions = listOf(TemplateRevision(1, trimmed, edit.ids, savedAtUtc = nowUtc)),
            )
            previous.name == trimmed && previous.ids == edit.ids -> previous
            else -> {
                val nextRev = previous.revision + 1
                previous.copy(
                    name = trimmed,
                    ids = edit.ids,
                    revision = nextRev,
                    revisions = previous.revisions + TemplateRevision(nextRev, trimmed, edit.ids, savedAtUtc = nowUtc),
                )
            }
        }
        val nextLists = if (previous == null) lists + updated else lists.map { if (it.id == updated.id) updated else it }
        val nextAssignments = if (previous == null && !edit.assignToDay.isNullOrBlank()) {
            dayAssignments + (edit.assignToDay to updated.id)
        } else {
            dayAssignments
        }
        val nextEditDrafts = if (edit.editing != null) editDrafts - edit.editing else editDrafts
        val nextNewDrafts = if (edit.editing == null) newDrafts - edit.focus else newDrafts
        return copy(
            lists = nextLists,
            dayAssignments = nextAssignments,
            editDrafts = nextEditDrafts,
            newDrafts = nextNewDrafts,
        ) to updated
    }

    fun archive(
        id: String,
        replacementSharedDefaultId: String? = null,
        dayReplacementId: String? = null,
        nowUtc: String = Instant.now().toString(),
    ): TemplateShelf {
        val target = lists.find { it.id == id } ?: throw IllegalArgumentException("Template not found.")
        require(!editDrafts.containsKey(id)) { "Finish or discard the template draft before archiving." }
        val remaining = lists.filterNot { it.id == id }
        if (target == lists.first() && remaining.isNotEmpty()) {
            require(replacementSharedDefaultId != null && remaining.any { it.id == replacementSharedDefaultId }) {
                "Choose a replacement default template."
            }
        }
        val orderedRemaining = if (replacementSharedDefaultId != null && remaining.any { it.id == replacementSharedDefaultId }) {
            listOf(remaining.first { it.id == replacementSharedDefaultId }) + remaining.filterNot { it.id == replacementSharedDefaultId }
        } else {
            remaining
        }
        val validDayReplacement = dayReplacementId?.takeIf { rep -> orderedRemaining.any { it.id == rep } }
        val nextAssignments = buildMap {
            dayAssignments.forEach { (day, assignedId) ->
                val resolved = if (assignedId == id) validDayReplacement else assignedId
                if (resolved != null) {
                    put(day, resolved)
                }
            }
        }
        return copy(
            lists = orderedRemaining,
            archived = archived + target.copy(archivedAtUtc = nowUtc),
            dayAssignments = nextAssignments,
        )
    }

    fun unarchive(
        id: String,
        newName: String? = null,
        nowUtc: String = Instant.now().toString(),
    ): Pair<TemplateShelf, ExerciseTemplate> {
        val target = archived.find { it.id == id } ?: throw IllegalArgumentException("Archived template not found.")
        val resolvedName = (newName ?: target.name).trim()
        require(resolvedName.isNotBlank()) { "Enter a template name." }
        require(lists.none { it.name.equals(resolvedName, ignoreCase = true) }) { "Choose a different name" }
        val restored = if (resolvedName == target.name) {
            target.copy(archivedAtUtc = null)
        } else {
            val nextRev = target.revision + 1
            target.copy(
                name = resolvedName,
                revision = nextRev,
                revisions = target.revisions + TemplateRevision(nextRev, resolvedName, target.ids, savedAtUtc = nowUtc),
                archivedAtUtc = null,
            )
        }
        return copy(
            lists = lists + restored,
            archived = archived.filterNot { it.id == id },
        ) to restored
    }

    fun restoreRevision(
        id: String,
        revisionNumber: Int,
        overrideName: String? = null,
        nowUtc: String = Instant.now().toString(),
    ): Pair<TemplateShelf, ExerciseTemplate> {
        val target = lists.find { it.id == id } ?: throw IllegalArgumentException("Template not found.")
        require(!editDrafts.containsKey(id)) { "Finish or discard the current edit draft before restoring a revision." }
        val rev = target.revisions.find { it.revision == revisionNumber }
            ?: throw IllegalArgumentException("Revision $revisionNumber is unavailable.")
        val nextName = (overrideName ?: rev.name).trim()
        require(nextName.isNotBlank()) { "Enter a template name." }
        require(lists.none { it.id != id && it.name.equals(nextName, ignoreCase = true) }) {
            "Choose a different name"
        }
        if (nextName == target.name && rev.ids == target.ids) {
            return this to target
        }
        val nextRev = target.revision + 1
        val updated = target.copy(
            name = nextName,
            ids = rev.ids,
            revision = nextRev,
            revisions = target.revisions + TemplateRevision(nextRev, nextName, rev.ids, savedAtUtc = nowUtc),
        )
        return copy(lists = lists.map { if (it.id == id) updated else it }) to updated
    }

    fun delete(
        id: String,
        replacementSharedDefaultId: String? = null,
        dayReplacementId: String? = null,
    ): TemplateShelf {
        require(!hasPendingDraftForTemplate(id)) {
            "Finish or discard pending drafts before deleting this template."
        }
        if (archived.any { it.id == id }) {
            return copy(
                archived = archived.filterNot { it.id == id },
                dayAssignments = dayAssignments.filterValues { it != id },
            )
        }
        val target = lists.find { it.id == id } ?: throw IllegalArgumentException("Template not found.")
        val remaining = lists.filterNot { it.id == id }
        if (target == lists.first() && remaining.isNotEmpty()) {
            require(replacementSharedDefaultId != null && remaining.any { it.id == replacementSharedDefaultId }) {
                "Choose a replacement default template."
            }
        }
        val orderedRemaining = if (replacementSharedDefaultId != null && remaining.any { it.id == replacementSharedDefaultId }) {
            listOf(remaining.first { it.id == replacementSharedDefaultId }) + remaining.filterNot { it.id == replacementSharedDefaultId }
        } else {
            remaining
        }
        val validDayReplacement = dayReplacementId?.takeIf { rep -> orderedRemaining.any { it.id == rep } }
        val nextAssignments = buildMap {
            dayAssignments.forEach { (day, assignedId) ->
                val resolved = if (assignedId == id) validDayReplacement else assignedId
                if (resolved != null) {
                    put(day, resolved)
                }
            }
        }
        return copy(
            lists = orderedRemaining,
            dayAssignments = nextAssignments,
        )
    }

    fun inspectSaveBack(
        sourceId: String?,
        baseRevision: Int?,
        candidateIds: List<Long>,
        fallbackBeforeIds: List<Long>,
        fallbackName: String?,
        siblingDays: List<String>,
        unavailableIds: List<Long> = emptyList(),
    ): TemplateSaveCheck {
        require(candidateIds.isNotEmpty()) { "Add at least one exercise before saving." }
        require(candidateIds.distinct() == candidateIds) { "Duplicate exercises cannot be saved to a template." }
        val active = sourceId?.let { id -> lists.find { it.id == id } }
        val archivedItem = if (active == null) sourceId?.let { id -> archived.find { it.id == id } } else null
        return when {
            active != null && (baseRevision == null || active.revision == baseRevision) -> TemplateSaveCheck(
                status = TemplateSaveSourceStatus.FRESH,
                sourceTemplate = active,
                diff = computeTemplateDiff(active.name, active.ids, active.name, candidateIds),
                affectedDays = affectedDays(active.id, siblingDays),
                unavailableIds = unavailableIds,
            )
            active != null -> TemplateSaveCheck(
                status = TemplateSaveSourceStatus.STALE,
                sourceTemplate = active,
                diff = computeTemplateDiff(active.name, active.ids, active.name, candidateIds),
                affectedDays = affectedDays(active.id, siblingDays),
                unavailableIds = unavailableIds,
            )
            archivedItem != null -> TemplateSaveCheck(
                status = TemplateSaveSourceStatus.ARCHIVED,
                sourceTemplate = archivedItem,
                diff = computeTemplateDiff(archivedItem.name, archivedItem.ids, archivedItem.name, candidateIds),
                affectedDays = emptyList(),
                unavailableIds = unavailableIds,
            )
            else -> TemplateSaveCheck(
                status = TemplateSaveSourceStatus.DELETED,
                sourceTemplate = null,
                diff = computeTemplateDiff(fallbackName, fallbackBeforeIds, fallbackName, candidateIds),
                affectedDays = emptyList(),
                unavailableIds = unavailableIds,
            )
        }
    }

    fun updateFromChanges(
        sourceId: String,
        baseRevision: Int?,
        candidateIds: List<Long>,
        allowStale: Boolean = false,
        allowArchived: Boolean = false,
        unarchiveName: String? = null,
        consumeTodayDraftFocus: String? = null,
        nowUtc: String = Instant.now().toString(),
    ): Pair<TemplateShelf, ExerciseTemplate> {
        require(candidateIds.isNotEmpty()) { "Add at least one exercise before saving." }
        require(candidateIds.distinct() == candidateIds) { "Duplicate exercises cannot be saved to a template." }
        val nextTodayDrafts = if (consumeTodayDraftFocus != null) todayDrafts - consumeTodayDraftFocus else todayDrafts
        val active = lists.find { it.id == sourceId }
        if (active != null) {
            if (baseRevision != null && active.revision != baseRevision && !allowStale) {
                throw IllegalStateException("This template changed since your session started. Review the latest version before updating.")
            }
            val updated = if (active.ids == candidateIds) {
                active
            } else {
                val nextRev = active.revision + 1
                active.copy(
                    ids = candidateIds,
                    revision = nextRev,
                    revisions = active.revisions + TemplateRevision(nextRev, active.name, candidateIds, savedAtUtc = nowUtc),
                )
            }
            return copy(
                lists = lists.map { if (it.id == updated.id) updated else it },
                todayDrafts = nextTodayDrafts,
            ) to updated
        }
        val archivedItem = archived.find { it.id == sourceId }
        if (archivedItem != null) {
            require(allowArchived) { "This template is archived. Review before restoring and updating, or save as a new template." }
            val resolvedName = (unarchiveName ?: archivedItem.name).trim()
            require(resolvedName.isNotBlank()) { "Enter a template name." }
            require(lists.none { it.name.equals(resolvedName, ignoreCase = true) }) { "Choose a different name" }
            val updated = if (resolvedName == archivedItem.name && archivedItem.ids == candidateIds) {
                archivedItem.copy(archivedAtUtc = null)
            } else {
                val nextRev = archivedItem.revision + 1
                archivedItem.copy(
                    name = resolvedName,
                    ids = candidateIds,
                    revision = nextRev,
                    revisions = archivedItem.revisions + TemplateRevision(nextRev, resolvedName, candidateIds, savedAtUtc = nowUtc),
                    archivedAtUtc = null,
                )
            }
            return copy(
                lists = lists + updated,
                archived = archived.filterNot { it.id == sourceId },
                todayDrafts = nextTodayDrafts,
            ) to updated
        }
        throw IllegalStateException("The original template was deleted. Save these exercises as a new template instead.")
    }

    fun saveChangesAsNew(
        name: String,
        candidateIds: List<Long>,
        consumeTodayDraftFocus: String? = null,
        nowUtc: String = Instant.now().toString(),
    ): Pair<TemplateShelf, ExerciseTemplate> {
        val trimmed = name.trim()
        require(trimmed.isNotBlank()) { "Enter a template name." }
        require(candidateIds.isNotEmpty()) { "Add at least one exercise before saving." }
        require(candidateIds.distinct() == candidateIds) { "Duplicate exercises cannot be saved to a template." }
        require(lists.none { it.name.equals(trimmed, ignoreCase = true) }) { "Choose a different name" }
        val created = ExerciseTemplate(
            name = trimmed,
            ids = candidateIds,
            id = UUID.randomUUID().toString(),
            revision = 1,
            revisions = listOf(TemplateRevision(1, trimmed, candidateIds, savedAtUtc = nowUtc)),
        )
        val nextTodayDrafts = if (consumeTodayDraftFocus != null) todayDrafts - consumeTodayDraftFocus else todayDrafts
        return copy(
            lists = lists + created,
            todayDrafts = nextTodayDrafts,
        ) to created
    }

    fun json(): JSONObject = JSONObject()
        .put("lists", JSONArray(lists.map { it.json() }))
        .put("archived", JSONArray(archived.map { it.json() }))
        .put("dayAssignments", JSONObject().apply { dayAssignments.forEach { (k, v) -> put(k, v) } })
        .put("todayDrafts", JSONObject().apply { todayDrafts.forEach { (k, v) -> put(k, v.json()) } })
        .put("editDrafts", JSONObject().apply { editDrafts.forEach { (k, v) -> put(k, v.json()) } })
        .put("newDrafts", JSONObject().apply { newDrafts.forEach { (k, v) -> put(k, v.json()) } })

    companion object {
        fun read(row: JSONObject): TemplateShelf {
            val listsJson = row.getJSONArray("lists")
            val lists = List(listsJson.length()) { ExerciseTemplate.read(listsJson.getJSONObject(it)) }
            val archivedJson = row.optJSONArray("archived")
            val archived = if (archivedJson != null) {
                List(archivedJson.length()) { ExerciseTemplate.read(archivedJson.getJSONObject(it)) }
            } else {
                emptyList()
            }
            val dayAssignments = buildMap {
                val obj = row.optJSONObject("dayAssignments")
                obj?.keys()?.forEach { key ->
                    val value = obj.optString(key).trim()
                    if (key.isNotBlank() && value.isNotEmpty()) put(key, value)
                }
            }
            val todayDrafts = mutableMapOf<String, TemplateDraft>()
            val editDrafts = mutableMapOf<String, TemplateDraft>()
            val newDrafts = mutableMapOf<String, TemplateDraft>()

            row.optJSONObject("todayDrafts")?.let { obj ->
                obj.keys().forEach { key ->
                    val draft = TemplateDraft.read(obj.getJSONObject(key))
                    todayDrafts[key] = draft.copy(today = true, focus = draft.focus.ifBlank { key })
                }
            }
            row.optJSONObject("editDrafts")?.let { obj ->
                obj.keys().forEach { key ->
                    val draft = TemplateDraft.read(obj.getJSONObject(key))
                    if (lists.any { it.id == key }) {
                        editDrafts[key] = draft.copy(today = false, editing = key)
                    }
                }
            }
            row.optJSONObject("newDrafts")?.let { obj ->
                obj.keys().forEach { key ->
                    val draft = TemplateDraft.read(obj.getJSONObject(key))
                    newDrafts[key] = draft.copy(today = false, editing = null, focus = draft.focus.ifBlank { key })
                }
            }

            // Migrate Phase 1 single "draft" field into the appropriate keyed draft map.
            val legacyObj = row.optJSONObject("draft")
            if (legacyObj != null) {
                val legacy = TemplateDraft.read(legacyObj)
                when {
                    legacy.today -> {
                        todayDrafts.putIfAbsent(legacy.focus, legacy)
                    }
                    legacy.editing != null -> {
                        if (lists.any { it.id == legacy.editing }) {
                            editDrafts.putIfAbsent(legacy.editing, legacy)
                        }
                    }
                    else -> {
                        newDrafts.putIfAbsent(legacy.focus, legacy)
                    }
                }
            }

            return TemplateShelf(
                lists = lists,
                archived = archived,
                dayAssignments = dayAssignments,
                todayDrafts = todayDrafts,
                editDrafts = editDrafts,
                newDrafts = newDrafts,
            )
        }
    }
}

internal data class TrustworthySessionObservation(
    val startedAtUtc: String,
    val snapshot: TemplateSessionSnapshot,
)

internal fun seedTemplateRevisionsFromSnapshots(
    template: ExerciseTemplate,
    scopeKey: String,
    observations: List<TrustworthySessionObservation>,
): ExerciseTemplate {
    val matching = observations.filter { obs ->
        obs.snapshot.id == template.id &&
            obs.snapshot.scope == scopeKey &&
            obs.snapshot.revision in 1..template.revision
    }
    if (matching.isEmpty()) return template

    val byRev = template.revisions.associateBy { it.revision }.toMutableMap()
    val grouped = matching.groupBy { it.snapshot.revision }
    grouped.forEach { (revNum, group) ->
        val distinctPayloads = group.map { it.snapshot.name to it.snapshot.ids }.distinct()
        if (distinctPayloads.size != 1) return@forEach // Conflicting snapshots for same revision are untrustworthy.
        val (snapName, snapIds) = distinctPayloads.single()
        val earliestObserved = group.map { it.startedAtUtc }.filter { it.isNotBlank() }.minOrNull()
        val existing = byRev[revNum]
        if (existing == null) {
            // A workout start time only proves a revision was used then; never invent a saved date.
            byRev[revNum] = TemplateRevision(
                revision = revNum,
                name = snapName,
                ids = snapIds,
                savedAtUtc = null,
                observedAtUtc = earliestObserved,
            )
        } else if (existing.name == snapName && existing.ids == snapIds && existing.observedAtUtc == null && earliestObserved != null) {
            byRev[revNum] = existing.copy(observedAtUtc = earliestObserved)
        }
    }
    return template.copy(revisions = byRev.values.sortedBy { it.revision })
}

internal class ExerciseTemplateStore(
    private val database: ToastLiftDatabase,
    private val onMutated: () -> Unit = {},
) {
    private val _externalChanges = MutableSharedFlow<TemplateScope>(extraBufferCapacity = 16)
    val externalChanges: SharedFlow<TemplateScope> = _externalChanges.asSharedFlow()

    fun notifyExternalChange(scope: TemplateScope) {
        _externalChanges.tryEmit(scope)
    }
    private fun read(db: SQLiteDatabase, key: String): JSONObject? = db.rawQuery(
        "SELECT payload FROM exercise_template_data WHERE entry_key = ?", arrayOf(key),
    ).use { if (it.moveToFirst()) JSONObject(it.getString(0)) else null }

    fun load(scope: TemplateScope): TemplateShelf {
        val db = database.open()
        val raw = read(db, scope.key) ?: return TemplateShelf()
        val parsed = TemplateShelf.read(raw)
        if (!needsLegacyRevisionMigration(raw)) return parsed
        val observations = loadTrustworthyObservationsForScope(db, scope)
        return parsed.copy(
            lists = parsed.lists.map { seedTemplateRevisionsFromSnapshots(it, scope.key, observations) },
            archived = parsed.archived.map { seedTemplateRevisionsFromSnapshots(it, scope.key, observations) },
        )
    }

    fun save(scope: TemplateScope, shelf: TemplateShelf) {
        val db = database.open()
        db.beginTransaction()
        try {
            write(db, scope.key, shelf.json())
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun <T> mutate(scope: TemplateScope, transform: (TemplateShelf) -> Pair<TemplateShelf, T>): T {
        val db = database.open()
        var committed = false
        val outcome: T
        db.beginTransaction()
        try {
            val raw = read(db, scope.key)
            val current = if (raw == null) {
                TemplateShelf()
            } else {
                val parsed = TemplateShelf.read(raw)
                if (needsLegacyRevisionMigration(raw)) {
                    val obs = loadTrustworthyObservationsForScope(db, scope)
                    parsed.copy(
                        lists = parsed.lists.map { seedTemplateRevisionsFromSnapshots(it, scope.key, obs) },
                        archived = parsed.archived.map { seedTemplateRevisionsFromSnapshots(it, scope.key, obs) },
                    )
                } else {
                    parsed
                }
            }
            val (next, result) = transform(current)
            write(db, scope.key, next.json())
            db.setTransactionSuccessful()
            committed = true
            outcome = result
        } finally {
            db.endTransaction()
        }
        if (committed) {
            onMutated()
        }
        return outcome
    }

    fun preferTemplates(): Boolean = read(database.open(), "settings")?.optBoolean("prefer") == true

    fun preferTemplates(value: Boolean) {
        val db = database.open()
        db.beginTransaction()
        try {
            write(db, "settings", JSONObject().put("prefer", value))
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun loadSessionSnapshot(startedAtUtc: String): TemplateSessionSnapshot? {
        val raw = read(database.open(), "session/$startedAtUtc") ?: return null
        return runCatching { TemplateSessionSnapshot.read(raw) }.getOrNull()
    }

    fun loadCompletedWorkoutForSaveToTemplate(workoutId: Long): CompletedTemplateWorkoutSource? {
        val db = database.open()
        val header = db.rawQuery(
            """
            SELECT
                pw.title,
                pw.origin_type,
                pw.location_mode_id,
                pw.focus_key,
                pw.started_at_utc,
                (SELECT COUNT(*) FROM performed_workouts dup WHERE dup.started_at_utc = pw.started_at_utc) AS dup_count
            FROM performed_workouts pw
            WHERE pw.performed_workout_id = ?
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { c ->
            if (!c.moveToFirst()) return null
            val title = c.getString(0)
            val origin = c.getString(1)
            val locationId = c.getLong(2)
            val focusKey = if (c.isNull(3)) null else c.getString(3)
            val startedAtUtc = c.getString(4)
            val dupCount = c.getInt(5)
            if (origin != "exercise_template" || dupCount != 1 || focusKey.isNullOrBlank()) return null
            Triple(title, Triple(locationId, focusKey, startedAtUtc), dupCount)
        }
        val title = header.first
        val (locationId, focusKey, startedAtUtc) = header.second
        val snap = loadSessionSnapshot(startedAtUtc) ?: return null
        val scope = TemplateScope.parse(snap.scope) ?: return null
        if (scope.location != locationId) return null
        if (snap.focus != focusKey || normalizeFocusKey(focusKey) != scope.focus) return null

        // Preserve ALL rows in saved sort_order including skipped rows with 0 completed sets.
        val orderedIds = db.rawQuery(
            """
            SELECT exercise_id
            FROM performed_exercises
            WHERE performed_workout_id = ?
            ORDER BY sort_order ASC, performed_exercise_id ASC
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(c.getLong(0))
            }
        }
        return CompletedTemplateWorkoutSource(
            workoutId = workoutId,
            title = title,
            startedAtUtc = startedAtUtc,
            scope = scope,
            snapshot = snap,
            orderedExerciseIds = orderedIds,
        )
    }

    fun loadLastSimilarSession(
        templateId: String,
        scope: TemplateScope,
        rawDay: String,
        currentTemplate: ExerciseTemplate,
        todayIds: List<Long>,
        todayPlan: WorkoutPlan?,
        todayRows: Map<Long, ExerciseSummary>,
        profileUnits: String,
    ): LastSimilarSessionComparison? {
        val db = database.open()
        data class RawHeader(
            val workoutId: Long,
            val origin: String,
            val locationId: Long,
            val focusKey: String?,
            val startedAtUtc: String,
            val completedAtUtc: String,
            val dupCount: Int,
            val snapshot: TemplateSessionSnapshot,
        )
        val headers = db.rawQuery(
            """
            SELECT
                pw.performed_workout_id,
                pw.origin_type,
                pw.location_mode_id,
                pw.focus_key,
                pw.started_at_utc,
                pw.completed_at_utc,
                (SELECT COUNT(*) FROM performed_workouts dup WHERE dup.started_at_utc = pw.started_at_utc) AS dup_count,
                etd.payload
            FROM performed_workouts pw
            INNER JOIN exercise_template_data etd ON etd.entry_key = 'session/' || pw.started_at_utc
            WHERE pw.origin_type = 'exercise_template'
              AND pw.location_mode_id = ?
              AND pw.focus_key = ?
            ORDER BY pw.completed_at_utc DESC, pw.started_at_utc DESC, pw.performed_workout_id DESC
            """.trimIndent(),
            arrayOf(scope.location.toString(), rawDay),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val dupCount = c.getInt(6)
                    if (dupCount != 1) continue
                    val snap = runCatching { TemplateSessionSnapshot.read(JSONObject(c.getString(7))) }.getOrNull() ?: continue
                    if (snap.id != templateId || snap.scope != scope.key || snap.focus != rawDay) continue
                    add(
                        RawHeader(
                            workoutId = c.getLong(0),
                            origin = c.getString(1),
                            locationId = c.getLong(2),
                            focusKey = if (c.isNull(3)) null else c.getString(3),
                            startedAtUtc = c.getString(4),
                            completedAtUtc = c.getString(5),
                            dupCount = dupCount,
                            snapshot = snap,
                        ),
                    )
                }
            }
        }
        if (headers.isEmpty()) return null

        for (header in headers) {
            val exercises = loadComparableExercisesForWorkout(db, header.workoutId)
            val candidate = ComparableWorkoutCandidate(
                workoutId = header.workoutId,
                origin = header.origin,
                locationModeId = header.locationId,
                focusKey = header.focusKey,
                startedAtUtc = header.startedAtUtc,
                completedAtUtc = header.completedAtUtc,
                duplicateStartedAtCount = header.dupCount,
                snapshot = header.snapshot,
                exercises = exercises,
            )
            val match = findLastSimilarSessionCandidate(listOf(candidate), templateId, scope, rawDay)
            if (match != null) {
                return buildLastSimilarSessionComparison(
                    candidate = match,
                    currentTemplate = currentTemplate,
                    todayIds = todayIds,
                    rawDay = rawDay,
                    todayPlan = todayPlan,
                    todayRows = todayRows,
                    profileUnits = profileUnits,
                )
            }
        }
        return null
    }

    private fun loadComparableExercisesForWorkout(
        db: SQLiteDatabase,
        workoutId: Long,
    ): List<ComparableExerciseRecord> {
        data class ExRow(
            val performedExerciseId: Long,
            val sortOrder: Int,
            val exerciseId: Long,
            val exerciseName: String,
            val intensityCategory: ExerciseIntensityCategory,
            val equipment: String?,
        )
        val exRows = db.rawQuery(
            """
            SELECT
                pe.performed_exercise_id,
                pe.sort_order,
                pe.exercise_id,
                pe.exercise_name,
                pe.intensity_category,
                e.primary_equipment
            FROM performed_exercises pe
            LEFT JOIN exercises e ON e.exercise_id = pe.exercise_id
            WHERE pe.performed_workout_id = ?
            ORDER BY pe.sort_order ASC, pe.performed_exercise_id ASC
            """.trimIndent(),
            arrayOf(workoutId.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        ExRow(
                            performedExerciseId = c.getLong(0),
                            sortOrder = c.getInt(1),
                            exerciseId = c.getLong(2),
                            exerciseName = c.getString(3),
                            intensityCategory = parseExerciseIntensityCategory(if (c.isNull(4)) null else c.getString(4)),
                            equipment = if (c.isNull(5)) null else c.getString(5),
                        ),
                    )
                }
            }
        }
        if (exRows.isEmpty()) return emptyList()

        val setsByExId = mutableMapOf<Long, MutableList<ComparableSetRecord>>()
        val peIds = exRows.map { it.performedExerciseId }
        val pePlaceholders = peIds.joinToString(",") { "?" }
        db.rawQuery(
            """
            SELECT
                performed_exercise_id,
                set_number,
                actual_reps,
                weight_value,
                is_completed,
                work_unit_values_json
            FROM performed_sets
            WHERE performed_exercise_id IN ($pePlaceholders)
            ORDER BY performed_exercise_id ASC, set_number ASC, performed_set_id ASC
            """.trimIndent(),
            peIds.map { it.toString() }.toTypedArray(),
        ).use { c ->
            while (c.moveToNext()) {
                val peId = c.getLong(0)
                val list = setsByExId.getOrPut(peId) { mutableListOf() }
                list += ComparableSetRecord(
                    setNumber = c.getInt(1),
                    actualReps = if (c.isNull(2)) null else c.getInt(2),
                    weightValue = if (c.isNull(3)) null else c.getDouble(3),
                    completed = c.getInt(4) == 1,
                    workUnitValues = decodeWorkUnitValues(if (c.isNull(5)) null else c.getString(5)),
                )
            }
        }

        val workUnitsByExerciseId = loadWorkUnitsForExerciseIds(db, exRows.map { it.exerciseId }.distinct())

        return exRows.map { row ->
            ComparableExerciseRecord(
                sortOrder = row.sortOrder,
                exerciseId = row.exerciseId,
                exerciseName = row.exerciseName,
                intensityCategory = row.intensityCategory,
                isAssisted = isCounterweight(row.exerciseName, row.equipment),
                workUnits = workUnitsByExerciseId[row.exerciseId].orEmpty(),
                sets = setsByExId[row.performedExerciseId].orEmpty(),
            )
        }
    }

    internal fun loadWorkUnitsForExerciseIds(
        db: SQLiteDatabase,
        exerciseIds: List<Long>,
    ): Map<Long, List<WorkUnitDefinition>> {
        if (exerciseIds.isEmpty()) return emptyMap()
        val placeholders = exerciseIds.joinToString(",") { "?" }
        return db.rawQuery(
            """
            SELECT
                exercise_id,
                unit_key,
                display_label,
                value_type,
                unit_label,
                default_value,
                min_value,
                max_value,
                step_value,
                is_primary,
                is_required,
                tracks_effort
            FROM exercise_work_units
            WHERE exercise_id IN ($placeholders)
            ORDER BY exercise_id ASC, sequence_no ASC
            """.trimIndent(),
            exerciseIds.map { it.toString() }.toTypedArray(),
        ).use { c ->
            val map = linkedMapOf<Long, MutableList<WorkUnitDefinition>>()
            while (c.moveToNext()) {
                val exId = c.getLong(0)
                map.getOrPut(exId) { mutableListOf() } += WorkUnitDefinition(
                    key = c.getString(1),
                    label = c.getString(2),
                    valueType = c.getString(3),
                    unitLabel = if (c.isNull(4)) null else c.getString(4),
                    defaultValue = if (c.isNull(5)) null else c.getString(5),
                    minValue = if (c.isNull(6)) null else c.getDouble(6),
                    maxValue = if (c.isNull(7)) null else c.getDouble(7),
                    stepValue = if (c.isNull(8)) null else c.getDouble(8),
                    isPrimary = c.getInt(9) == 1,
                    isRequired = c.getInt(10) == 1,
                    tracksEffort = c.getInt(11) == 1,
                )
            }
            map
        }
    }

    companion object {
        fun create(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS exercise_template_data (entry_key TEXT PRIMARY KEY, payload TEXT NOT NULL)")
        }

        fun write(db: SQLiteDatabase, key: String, payload: JSONObject) {
            db.execSQL("INSERT OR REPLACE INTO exercise_template_data(entry_key, payload) VALUES (?, ?)", arrayOf(key, payload.toString()))
        }

        private fun needsLegacyRevisionMigration(raw: JSONObject): Boolean {
            val lists = raw.optJSONArray("lists")
            if (lists != null) {
                for (i in 0 until lists.length()) {
                    val item = lists.optJSONObject(i) ?: continue
                    val revs = item.optJSONArray("revisions")
                    if (revs == null || revs.length() == 0) return true
                }
            }
            val archived = raw.optJSONArray("archived")
            if (archived != null) {
                for (i in 0 until archived.length()) {
                    val item = archived.optJSONObject(i) ?: continue
                    val revs = item.optJSONArray("revisions")
                    if (revs == null || revs.length() == 0) return true
                }
            }
            return false
        }

        private fun loadTrustworthyObservationsForScope(
            db: SQLiteDatabase,
            scope: TemplateScope,
        ): List<TrustworthySessionObservation> {
            val observations = mutableListOf<TrustworthySessionObservation>()
            // Trustworthy completed workout snapshots (uniquely linked, origin/location/scope verified).
            db.rawQuery(
                """
                SELECT
                    pw.started_at_utc,
                    pw.location_mode_id,
                    pw.focus_key,
                    (SELECT COUNT(*) FROM performed_workouts dup WHERE dup.started_at_utc = pw.started_at_utc) AS dup_count,
                    etd.payload
                FROM performed_workouts pw
                INNER JOIN exercise_template_data etd ON etd.entry_key = 'session/' || pw.started_at_utc
                WHERE pw.origin_type = 'exercise_template'
                  AND pw.location_mode_id = ?
                """.trimIndent(),
                arrayOf(scope.location.toString()),
            ).use { c ->
                while (c.moveToNext()) {
                    if (c.getInt(3) != 1) continue
                    val startedAtUtc = c.getString(0)
                    val focusKey = if (c.isNull(2)) null else c.getString(2)
                    if (focusKey.isNullOrBlank() || normalizeFocusKey(focusKey) != scope.focus) continue
                    val snap = runCatching { TemplateSessionSnapshot.read(JSONObject(c.getString(4))) }.getOrNull() ?: continue
                    if (snap.scope != scope.key || snap.focus != focusKey) continue
                    observations += TrustworthySessionObservation(startedAtUtc, snap)
                }
            }
            // Also inspect active and abandoned session snapshots that match origin/location/scope.
            listOf("active_workouts", "abandoned_workouts").forEach { table ->
                db.rawQuery(
                    """
                    SELECT
                        w.started_at_utc,
                        w.focus_key,
                        etd.payload
                    FROM $table w
                    INNER JOIN exercise_template_data etd ON etd.entry_key = 'session/' || w.started_at_utc
                    WHERE w.origin_type = 'exercise_template'
                      AND w.location_mode_id = ?
                    """.trimIndent(),
                    arrayOf(scope.location.toString()),
                ).use { c ->
                    while (c.moveToNext()) {
                        val startedAtUtc = c.getString(0)
                        val focusKey = if (c.isNull(1)) null else c.getString(1)
                        if (focusKey.isNullOrBlank() || normalizeFocusKey(focusKey) != scope.focus) continue
                        val snap = runCatching { TemplateSessionSnapshot.read(JSONObject(c.getString(2))) }.getOrNull() ?: continue
                        if (snap.scope != scope.key || snap.focus != focusKey) continue
                        observations += TrustworthySessionObservation(startedAtUtc, snap)
                    }
                }
            }
            return observations
        }

        fun seedMigratedRevisions(db: SQLiteDatabase) {
            val pending = db.rawQuery(
                """
                SELECT entry_key, payload
                FROM exercise_template_data
                WHERE entry_key != 'settings' AND entry_key NOT LIKE 'session/%'
                """.trimIndent(),
                null,
            ).use { c ->
                buildList {
                    while (c.moveToNext()) {
                        val key = c.getString(0)
                        val raw = JSONObject(c.getString(1))
                        if (needsLegacyRevisionMigration(raw) || raw.has("draft")) {
                            add(key to raw)
                        }
                    }
                }
            }
            pending.forEach { (key, raw) ->
                val scope = TemplateScope.parse(key) ?: return@forEach
                val parsed = TemplateShelf.read(raw)
                val obs = loadTrustworthyObservationsForScope(db, scope)
                val migrated = parsed.copy(
                    lists = parsed.lists.map { seedTemplateRevisionsFromSnapshots(it, scope.key, obs) },
                    archived = parsed.archived.map { seedTemplateRevisionsFromSnapshots(it, scope.key, obs) },
                )
                write(db, key, migrated.json())
            }
        }

        fun export(db: SQLiteDatabase) = JSONObject().apply {
            // Discarded workouts no longer have an active, recoverable or completed session.
            db.rawQuery(
                """
                SELECT entry_key, payload FROM exercise_template_data
                WHERE entry_key NOT LIKE 'session/%' OR entry_key IN (
                    SELECT 'session/' || started_at_utc FROM performed_workouts
                    UNION SELECT 'session/' || started_at_utc FROM active_workouts
                    UNION SELECT 'session/' || started_at_utc FROM abandoned_workouts
                )
                """.trimIndent(), null,
            ).use { cursor ->
                while (cursor.moveToNext()) put(cursor.getString(0), JSONObject(cursor.getString(1)))
            }
        }

        fun restore(db: SQLiteDatabase, data: JSONObject?) {
            db.execSQL("DELETE FROM exercise_template_data")
            data?.keys()?.forEach { key ->
                val value = data.getJSONObject(key)
                when {
                    key == "settings" -> {
                        value.getBoolean("prefer")
                        write(db, key, value)
                    }
                    key.startsWith("session/") -> {
                        TemplateSessionSnapshot.read(value)
                        write(db, key, value)
                    }
                    else -> {
                        require(TemplateScope.parse(key) != null) { "Invalid exercise template scope key." }
                        TemplateShelf.read(value)
                        write(db, key, value)
                    }
                }
            }
        }
    }
}

internal fun templateCoverage(focus: String, exercises: List<ExerciseSummary>): List<String> {
    val counts = exercises.groupingBy { it.targetMuscleGroup }.eachCount()
    val regions = exercises.map { it.bodyRegion.lowercase() }
    val muscles = counts.keys.map { it.lowercase() }
    val push = muscles.any { it in setOf("chest", "triceps", "shoulders") }
    val pull = muscles.any { it in setOf("back", "biceps", "lats", "upper back") }
    return buildList {
        if (counts.isEmpty()) return@buildList
        add(counts.entries.joinToString(" · ") { (name, count) -> "$name × $count" })
        if (focus in setOf("upper_body", "full_body")) {
            if (push && !pull) add("Mostly pressing targets. Consider a row or pulldown if pulling is missing elsewhere.")
            if (pull && !push) add("Mostly pulling targets. Check where pressing fits in your split.")
        }
        if (focus == "full_body") {
            if (regions.none { it == "lower body" || it == "full body" }) add("No lower-body movement listed.")
            if (regions.none { it == "upper body" || it == "full body" }) add("No upper-body movement listed.")
        }
        if (focus in setOf("lower_body", "legs_day", "full_body") &&
            muscles.any { it.contains("quad") } && muscles.none { it.contains("hamstring") || it.contains("glute") }
        ) add("Check whether your split includes a hip hinge or leg curl.")
        if (exercises.size >= 4 && counts.size == 1) add("All movements share a primary target. Check for unintended overlap.")
        add("Based on primary targets for this list only. Other days may cover these areas.")
    }
}
