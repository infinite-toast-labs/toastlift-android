package dev.toastlabs.toastlift.data

import dev.toastlabs.toastlift.BuildConfig
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant

internal object TemplateApiPolicy {
    const val SHELL_UID = 2000
    const val ROOT_UID = 0

    fun isBuildTypeAllowed(buildType: String): Boolean =
        buildType == "debug" || buildType == "zstore"

    fun isCallerUidAllowed(callingUid: Int, myUid: Int): Boolean =
        callingUid == SHELL_UID || callingUid == ROOT_UID || callingUid == myUid
}

internal class TemplateApiService(private val container: AppContainer) {

    fun dispatch(method: String, payloadJson: String?): JSONObject {
        return try {
            val payload = parsePayload(payloadJson)
            val data = when (method.trim()) {
                "ping" -> handlePing()
                "list_scopes" -> handleListScopes()
                "search_exercises" -> handleSearchExercises(payload)
                "list_templates" -> handleListTemplates(payload)
                "upsert_template" -> handleUpsertTemplate(payload)
                "set_default" -> handleSetDefault(payload)
                "archive_template" -> handleArchiveTemplate(payload)
                "delete_template" -> handleDeleteTemplate(payload)
                else -> throw IllegalArgumentException(
                    "Unknown method: $method. Supported: ping, list_scopes, search_exercises, " +
                        "list_templates, upsert_template, set_default, archive_template, delete_template",
                )
            }
            JSONObject()
                .put("ok", true)
                .put("method", method.trim())
                .put("data", data)
        } catch (t: Throwable) {
            JSONObject()
                .put("ok", false)
                .put("method", method.trim())
                .put("error", t.message ?: t.javaClass.simpleName)
        }
    }

    private fun parsePayload(payloadJson: String?): JSONObject {
        val raw = payloadJson?.trim().orEmpty()
        if (raw.isEmpty()) return JSONObject()
        return JSONObject(raw)
    }

    private fun handlePing(): JSONObject {
        val profile = container.userRepository.loadProfile()
        val splits = container.userRepository.loadSplitPrograms()
        val locations = container.userRepository.loadLocationModes()
        val activeSplit = profile?.let { p -> splits.firstOrNull { it.id == p.splitProgramId } }
        val activeLocation = profile?.let { p -> locations.firstOrNull { it.id == p.activeLocationModeId } }
        val focusKeys = activeSplit?.let { splitSequenceForName(it.name) }.orEmpty()

        return JSONObject()
            .put("applicationId", BuildConfig.APPLICATION_ID)
            .put("buildType", BuildConfig.BUILD_TYPE)
            .put("versionName", BuildConfig.VERSION_NAME)
            .put("versionCode", BuildConfig.VERSION_CODE)
            .put("templatesEnabled", container.featureConfig.generate.let { it.exerciseTemplates && it.adHocGenerator })
            .put("preferTemplates", container.exerciseTemplates.preferTemplates())
            .put(
                "activeProfile",
                if (profile == null) {
                    JSONObject.NULL
                } else {
                    JSONObject()
                        .put("splitId", profile.splitProgramId)
                        .put("splitName", activeSplit?.name.orEmpty())
                        .put("locationId", profile.activeLocationModeId)
                        .put("locationKey", activeLocation?.name.orEmpty())
                        .put("locationName", activeLocation?.displayName.orEmpty())
                        .put("units", profile.units)
                        .put("scheduledFocusKeys", JSONArray(focusKeys))
                },
            )
    }

    private fun handleListScopes(): JSONObject {
        val profile = container.userRepository.loadProfile()
        val splits = container.userRepository.loadSplitPrograms()
        val locations = container.userRepository.loadLocationModes()

        val splitRows = JSONArray()
        splits.forEach { split ->
            val seq = splitSequenceForName(split.name)
            val scopes = seq.map { normalizeFocusKey(it) }.distinct()
            val scopeRows = JSONArray()
            scopes.forEach { normFocus ->
                val siblings = siblingDaysForScope(split.name, normFocus)
                scopeRows.put(
                    JSONObject()
                        .put("focus", normFocus)
                        .put("siblingDays", JSONArray(siblings)),
                )
            }
            splitRows.put(
                JSONObject()
                    .put("id", split.id)
                    .put("name", split.name)
                    .put("active", profile?.splitProgramId == split.id)
                    .put("scheduledDays", JSONArray(seq))
                    .put("scopes", scopeRows),
            )
        }

        val locationRows = JSONArray()
        locations.forEach { loc ->
            locationRows.put(
                JSONObject()
                    .put("id", loc.id)
                    .put("key", loc.name)
                    .put("displayName", loc.displayName)
                    .put("active", profile?.activeLocationModeId == loc.id),
            )
        }

        return JSONObject()
            .put("splits", splitRows)
            .put("locations", locationRows)
    }

    private fun handleSearchExercises(payload: JSONObject): JSONObject {
        val query = payload.optString("query").trim()
        val limit = payload.optInt("limit", 25).coerceIn(1, 100)
        val matches = container.catalogRepository.searchExercises(query = query, limit = limit)
        val rows = JSONArray()
        matches.forEach { ex ->
            rows.put(
                JSONObject()
                    .put("id", ex.id)
                    .put("name", ex.name)
                    .put("targetMuscleGroup", ex.targetMuscleGroup)
                    .put("bodyRegion", ex.bodyRegion)
                    .put("equipment", ex.equipment)
                    .put("mechanics", ex.mechanics ?: JSONObject.NULL)
                    .put("favorite", ex.favorite)
                    .put("hidden", ex.hidden)
                    .put("banned", ex.banned),
            )
        }
        return JSONObject()
            .put("query", query)
            .put("count", rows.length())
            .put("exercises", rows)
    }

    private fun handleListTemplates(payload: JSONObject): JSONObject {
        val resolved = resolveScope(payload)
        val shelf = container.exerciseTemplates.load(resolved.scope)
        return shelfToJson(resolved, shelf)
    }

    private fun handleUpsertTemplate(payload: JSONObject): JSONObject {
        val resolved = resolveScope(payload)
        val name = payload.optString("name").trim()
        require(name.isNotBlank()) { "Template name is required." }

        val exercisesArray = payload.optJSONArray("exercises")
            ?: throw IllegalArgumentException("exercises array is required.")
        require(exercisesArray.length() > 0) { "At least one exercise is required." }

        val resolvedExercises = resolveExerciseList(exercisesArray)
        val orderedIds = resolvedExercises.map { it.first }
        require(orderedIds.distinct().size == orderedIds.size) {
            "Duplicate exercises are not allowed in a template."
        }

        val updateExisting = payload.optBoolean("updateExisting", true)
        val setSharedDefault = payload.optBoolean("setSharedDefault", false)
        val assignDays = parseStringList(payload.optJSONArray("assignDays"))
        val clearDays = parseStringList(payload.optJSONArray("clearDays"))
        val siblings = siblingDaysForScope(resolved.split.name, resolved.scope.focus)
        assignDays.forEach { day ->
            if (siblings.isNotEmpty()) {
                require(day in siblings) {
                    "Day '$day' is not in scope '${resolved.scope.focus}' for split '${resolved.split.name}'. Valid days: $siblings"
                }
            }
        }

        val nowUtc = Instant.now().toString()
        var created = false
        val savedTemplate = container.exerciseTemplates.mutate(resolved.scope) { current ->
            val existing = current.lists.firstOrNull { it.name.equals(name, ignoreCase = true) }
            if (existing != null && !updateExisting) {
                throw IllegalArgumentException("Active template '$name' already exists in this scope.")
            }
            created = existing == null
            val draft = TemplateDraft(
                name = name,
                ids = orderedIds,
                editing = existing?.id,
                today = false,
                focus = resolved.rawFocus,
                baseRevision = existing?.revision,
            )
            var (nextShelf, saved) = current.save(draft, nowUtc = nowUtc)
            if (setSharedDefault) {
                nextShelf = nextShelf.makeDefault(saved.id)
            }
            clearDays.forEach { day ->
                nextShelf = nextShelf.clearDayAssignment(day)
            }
            assignDays.forEach { day ->
                nextShelf = nextShelf.assignDay(day, saved.id)
            }
            nextShelf to saved
        }
        container.exerciseTemplates.notifyExternalChange(resolved.scope)

        val updatedShelf = container.exerciseTemplates.load(resolved.scope)
        val nameMap = resolvedExercises.toMap()
        return JSONObject()
            .put("created", created)
            .put("scope", scopeToJson(resolved))
            .put("template", templateToJson(savedTemplate, updatedShelf, siblings, nameMap))
    }

    private fun handleSetDefault(payload: JSONObject): JSONObject {
        val resolved = resolveScope(payload)
        val mode = payload.optString("mode").trim().lowercase()
        val siblings = siblingDaysForScope(resolved.split.name, resolved.scope.focus)

        val updatedShelf = container.exerciseTemplates.mutate(resolved.scope) { current ->
            val next = when (mode) {
                "shared" -> {
                    val target = findActiveTemplate(current, payload)
                    current.makeDefault(target.id)
                }
                "day" -> {
                    val day = payload.optString("day").trim()
                    require(day.isNotBlank()) { "day is required for mode='day'." }
                    if (siblings.isNotEmpty()) {
                        require(day in siblings) { "Invalid day '$day' for scope. Valid: $siblings" }
                    }
                    val target = findActiveTemplate(current, payload)
                    current.assignDay(day, target.id)
                }
                "clear_day" -> {
                    val day = payload.optString("day").trim()
                    require(day.isNotBlank()) { "day is required for mode='clear_day'." }
                    current.clearDayAssignment(day)
                }
                else -> throw IllegalArgumentException("Invalid mode '$mode'. Use 'shared', 'day', or 'clear_day'.")
            }
            next to next
        }
        container.exerciseTemplates.notifyExternalChange(resolved.scope)
        return shelfToJson(resolved, updatedShelf)
    }

    private fun handleArchiveTemplate(payload: JSONObject): JSONObject {
        val resolved = resolveScope(payload)
        val nowUtc = Instant.now().toString()
        val updatedShelf = container.exerciseTemplates.mutate(resolved.scope) { current ->
            val target = findActiveTemplate(current, payload)
            val replacementId = resolveOptionalReplacementId(current, payload, target.id)
            val next = current.archive(
                id = target.id,
                replacementSharedDefaultId = replacementId,
                nowUtc = nowUtc,
            )
            next to next
        }
        container.exerciseTemplates.notifyExternalChange(resolved.scope)
        return shelfToJson(resolved, updatedShelf)
    }

    private fun handleDeleteTemplate(payload: JSONObject): JSONObject {
        val resolved = resolveScope(payload)
        val updatedShelf = container.exerciseTemplates.mutate(resolved.scope) { current ->
            val target = findActiveOrArchivedTemplate(current, payload)
            val replacementId = resolveOptionalReplacementId(current, payload, target.id)
            val next = current.delete(
                id = target.id,
                replacementSharedDefaultId = replacementId,
            )
            next to next
        }
        container.exerciseTemplates.notifyExternalChange(resolved.scope)
        return shelfToJson(resolved, updatedShelf)
    }

    private data class ResolvedScope(
        val split: TrainingSplitProgram,
        val location: LocationMode,
        val rawFocus: String,
        val scope: TemplateScope,
    )

    private fun resolveScope(payload: JSONObject): ResolvedScope {
        val profile = container.userRepository.loadProfile()
        val splits = container.userRepository.loadSplitPrograms()
        val locations = container.userRepository.loadLocationModes()

        val split = if (payload.has("split") && !payload.isNull("split")) {
            val raw = payload.get("split")
            when (raw) {
                is Number -> splits.firstOrNull { it.id == raw.toLong() }
                is String -> raw.trim().let { q ->
                    q.toLongOrNull()?.let { id -> splits.firstOrNull { it.id == id } }
                        ?: splits.firstOrNull { it.name.equals(q, ignoreCase = true) }
                }
                else -> null
            } ?: throw IllegalArgumentException("Unknown split: $raw. Available: ${splits.map { "${it.id}:${it.name}" }}")
        } else {
            val defaultId = profile?.splitProgramId
                ?: throw IllegalArgumentException("No active profile; specify split explicitly.")
            splits.firstOrNull { it.id == defaultId }
                ?: throw IllegalArgumentException("Active split ID $defaultId not found.")
        }

        val location = if (payload.has("location") && !payload.isNull("location")) {
            val raw = payload.get("location")
            when (raw) {
                is Number -> locations.firstOrNull { it.id == raw.toLong() }
                is String -> raw.trim().let { q ->
                    q.toLongOrNull()?.let { id -> locations.firstOrNull { it.id == id } }
                        ?: locations.firstOrNull {
                            it.name.equals(q, ignoreCase = true) || it.displayName.equals(q, ignoreCase = true)
                        }
                }
                else -> null
            } ?: throw IllegalArgumentException(
                "Unknown location: $raw. Available: ${locations.map { "${it.id}:${it.name}(${it.displayName})" }}",
            )
        } else {
            val defaultId = profile?.activeLocationModeId
                ?: throw IllegalArgumentException("No active profile; specify location explicitly.")
            locations.firstOrNull { it.id == defaultId }
                ?: throw IllegalArgumentException("Active location ID $defaultId not found.")
        }

        val rawFocus = payload.optString("focus").trim()
        require(rawFocus.isNotBlank()) {
            "focus is required (e.g. 'push_day' or 'upper_push_strength'). Valid days for '${split.name}': ${splitSequenceForName(split.name)}"
        }
        val normalizedFocus = normalizeFocusKey(rawFocus)
        return ResolvedScope(
            split = split,
            location = location,
            rawFocus = rawFocus,
            scope = TemplateScope(split = split.id, location = location.id, focus = normalizedFocus),
        )
    }

    private fun resolveExerciseList(array: JSONArray): List<Pair<Long, String>> {
        val db = container.toastLiftDatabase.open()
        return List(array.length()) { idx ->
            val item = array.get(idx)
            when (item) {
                is Number -> {
                    val id = item.toLong()
                    db.rawQuery(
                        "SELECT exercise_id, name FROM exercises WHERE exercise_id = ? LIMIT 1",
                        arrayOf(id.toString()),
                    ).use { c ->
                        if (!c.moveToFirst()) {
                            throw IllegalArgumentException("Exercise ID $id not found in database.")
                        }
                        c.getLong(0) to c.getString(1)
                    }
                }
                is String -> {
                    val queryName = item.trim()
                    require(queryName.isNotEmpty()) { "Empty exercise name at index $idx." }
                    val matches = db.rawQuery(
                        """
                        SELECT exercise_id, name
                        FROM exercises
                        WHERE lower(trim(name)) = lower(trim(?))
                        ORDER BY CASE WHEN name = ? THEN 0 ELSE 1 END, exercise_id ASC
                        """.trimIndent(),
                        arrayOf(queryName, queryName),
                    ).use { c ->
                        buildList {
                            while (c.moveToNext()) add(c.getLong(0) to c.getString(1))
                        }
                    }
                    when {
                        matches.size == 1 -> matches.single()
                        matches.size > 1 -> {
                            val exactCase = matches.filter { it.second == queryName }
                            if (exactCase.size == 1) {
                                exactCase.single()
                            } else {
                                throw IllegalArgumentException(
                                    "Ambiguous exercise name '$queryName'; specify numeric ID instead. Matches: ${matches.map { "${it.first}:${it.second}" }}",
                                )
                            }
                        }
                        else -> {
                            val suggestions = container.catalogRepository.searchExercises(queryName, limit = 5)
                                .map { "${it.id}:${it.name}" }
                            throw IllegalArgumentException(
                                "Exercise '$queryName' not found. Closest matches: $suggestions",
                            )
                        }
                    }
                }
                else -> throw IllegalArgumentException("Exercise at index $idx must be a numeric ID or exact exercise name.")
            }
        }
    }

    private fun findActiveTemplate(shelf: TemplateShelf, payload: JSONObject): ExerciseTemplate {
        val id = payload.optString("templateId").trim()
        val name = payload.optString("name").trim()
        return when {
            id.isNotEmpty() -> shelf.lists.firstOrNull { it.id == id }
                ?: throw IllegalArgumentException("Active template ID '$id' not found.")
            name.isNotEmpty() -> shelf.lists.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?: throw IllegalArgumentException("Active template '$name' not found.")
            else -> throw IllegalArgumentException("Specify templateId or name.")
        }
    }

    private fun findActiveOrArchivedTemplate(shelf: TemplateShelf, payload: JSONObject): ExerciseTemplate {
        val id = payload.optString("templateId").trim()
        val name = payload.optString("name").trim()
        val all = shelf.lists + shelf.archived
        return when {
            id.isNotEmpty() -> all.firstOrNull { it.id == id }
                ?: throw IllegalArgumentException("Template ID '$id' not found.")
            name.isNotEmpty() -> all.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?: throw IllegalArgumentException("Template '$name' not found.")
            else -> throw IllegalArgumentException("Specify templateId or name.")
        }
    }

    private fun resolveOptionalReplacementId(
        shelf: TemplateShelf,
        payload: JSONObject,
        removingId: String,
    ): String? {
        val explicitId = payload.optString("replacementSharedDefaultId").trim()
        if (explicitId.isNotEmpty()) return explicitId
        val explicitName = payload.optString("replacementSharedDefaultName").trim()
        if (explicitName.isNotEmpty()) {
            return shelf.lists.firstOrNull {
                it.id != removingId && it.name.equals(explicitName, ignoreCase = true)
            }?.id ?: throw IllegalArgumentException("Replacement template '$explicitName' not found.")
        }
        return if (shelf.lists.firstOrNull()?.id == removingId) {
            shelf.lists.firstOrNull { it.id != removingId }?.id
        } else {
            null
        }
    }

    private fun parseStringList(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        return List(array.length()) { array.getString(it).trim() }.filter { it.isNotEmpty() }.distinct()
    }

    private fun scopeToJson(resolved: ResolvedScope): JSONObject = JSONObject()
        .put("key", resolved.scope.key)
        .put("splitId", resolved.split.id)
        .put("splitName", resolved.split.name)
        .put("locationId", resolved.location.id)
        .put("locationKey", resolved.location.name)
        .put("locationName", resolved.location.displayName)
        .put("focus", resolved.scope.focus)
        .put("siblingDays", JSONArray(siblingDaysForScope(resolved.split.name, resolved.scope.focus)))

    private fun shelfToJson(resolved: ResolvedScope, shelf: TemplateShelf): JSONObject {
        val allIds = (shelf.lists + shelf.archived).flatMap { it.ids }.distinct()
        val nameMap = loadExerciseNames(allIds)
        val siblings = siblingDaysForScope(resolved.split.name, resolved.scope.focus)
        val activeArr = JSONArray()
        shelf.lists.forEach { activeArr.put(templateToJson(it, shelf, siblings, nameMap)) }
        val archivedArr = JSONArray()
        shelf.archived.forEach { archivedArr.put(templateToJson(it, shelf, siblings, nameMap)) }
        val assignmentsObj = JSONObject()
        shelf.dayAssignments.forEach { (day, tid) -> assignmentsObj.put(day, tid) }
        return JSONObject()
            .put("scope", scopeToJson(resolved))
            .put("sharedDefaultId", shelf.sharedDefault?.id ?: JSONObject.NULL)
            .put("dayAssignments", assignmentsObj)
            .put("templates", activeArr)
            .put("archived", archivedArr)
    }

    private fun templateToJson(
        template: ExerciseTemplate,
        shelf: TemplateShelf,
        siblings: List<String>,
        nameMap: Map<Long, String>,
    ): JSONObject {
        val exArr = JSONArray()
        template.ids.forEach { id ->
            exArr.put(JSONObject().put("id", id).put("name", nameMap[id] ?: "Unknown ($id)"))
        }
        val assignedDays = shelf.dayAssignments.filterValues { it == template.id }.keys.sorted()
        val effectiveDays = if (template.archivedAtUtc == null) {
            shelf.affectedDays(template.id, siblings)
        } else {
            emptyList()
        }
        return JSONObject()
            .put("id", template.id)
            .put("name", template.name)
            .put("revision", template.revision)
            .put("isSharedDefault", shelf.sharedDefault?.id == template.id)
            .put("assignedDays", JSONArray(assignedDays))
            .put("effectiveDays", JSONArray(effectiveDays))
            .put("archivedAtUtc", template.archivedAtUtc ?: JSONObject.NULL)
            .put("exercises", exArr)
    }

    private fun loadExerciseNames(ids: List<Long>): Map<Long, String> {
        if (ids.isEmpty()) return emptyMap()
        val db = container.toastLiftDatabase.open()
        val placeholders = ids.joinToString(",") { "?" }
        return db.rawQuery(
            "SELECT exercise_id, name FROM exercises WHERE exercise_id IN ($placeholders)",
            ids.map { it.toString() }.toTypedArray(),
        ).use { c ->
            buildMap {
                while (c.moveToNext()) put(c.getLong(0), c.getString(1))
            }
        }
    }
}
