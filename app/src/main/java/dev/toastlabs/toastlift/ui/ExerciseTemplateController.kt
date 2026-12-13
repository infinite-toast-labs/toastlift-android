package dev.toastlabs.toastlift.ui

import androidx.compose.runtime.*
import dev.toastlabs.toastlift.data.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

internal data class TemplateContext(
    val profile: UserProfile,
    val split: TrainingSplitProgram,
    val locations: List<LocationMode>,
    val day: String,
    val scope: TemplateScope,
) {
    val locationName get() = locations.firstOrNull { it.id == scope.location }?.displayName.orEmpty()
    val siblingDays: List<String> get() = siblingDaysForScope(split.name, scope.focus)
    val hasMultipleDays: Boolean get() = siblingDays.size > 1
}

internal data class TemplatePreview(
    val rows: Map<Long, ExerciseSummary> = emptyMap(),
    val problems: Map<Long, String> = emptyMap(),
    val plan: WorkoutPlan? = null,
)

internal sealed interface ComparisonLoadState {
    data object Idle : ComparisonLoadState
    data object Loading : ComparisonLoadState
    data object FirstComparable : ComparisonLoadState
    data class Loaded(val comparison: LastSimilarSessionComparison) : ComparisonLoadState
}

internal data class SaveToTemplateDialogState(
    val scope: TemplateScope,
    val splitName: String,
    val sourceTemplateId: String?,
    val baseRevision: Int?,
    val candidateIds: List<Long>,
    val fallbackBeforeIds: List<Long>,
    val fallbackName: String?,
    val consumeTodayDraftFocus: String?,
    val check: TemplateSaveCheck,
    val exerciseNames: Map<Long, ExerciseSummary>,
)

internal class ExerciseTemplateController(
    private val container: AppContainer,
    private val scope: CoroutineScope,
    private val finalizePreview: (WorkoutPlan, UserProfile) -> WorkoutPlan,
    private val start: suspend (WorkoutPlan, JSONObject) -> Unit,
) {
    private val store = container.exerciseTemplates
    private val writes = Mutex()
    private var loading: Job? = null
    private var previewJob: Job? = null
    private var comparisonJob: Job? = null
    private var bindGeneration = 0L
    private var chosenMode: Boolean? = null
    private var attemptedFallback: TemplateScope? = null
    private var comparisonCacheKey: String? = null
    private var selectedId by mutableStateOf<String?>(null)

    var context by mutableStateOf<TemplateContext?>(null)
        private set
    var shelf by mutableStateOf(TemplateShelf())
        private set
    var preview by mutableStateOf(TemplatePreview())
        private set
    var comparisonState by mutableStateOf<ComparisonLoadState>(ComparisonLoadState.Idle)
        private set
    var visible by mutableStateOf(false)
        private set
    var prefer by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var starting by mutableStateOf(false)
        private set
    var epoch by mutableIntStateOf(0)
        private set

    var saveToTemplateDialog by mutableStateOf<SaveToTemplateDialogState?>(null)
        private set
    var saveToTemplateBusy by mutableStateOf(false)
        private set
    var saveToTemplateError by mutableStateOf<String?>(null)
        private set
    var completedWorkoutHasTemplateSource by mutableStateOf(false)
        private set

    init {
        scope.launch {
            store.externalChanges.collect { changedScope ->
                val current = context ?: return@collect
                if (current.scope != changedScope) return@collect
                val gen = bindGeneration
                val reloaded = withContext(Dispatchers.IO) {
                    writes.withLock { store.load(changedScope) }
                }
                if (gen != bindGeneration || context?.scope != changedScope) return@collect
                shelf = reloaded
                if (visible) {
                    refresh()
                }
                epoch++
            }
        }
    }

    val resolvedDefault: ExerciseTemplate?
        get() = context?.let { shelf.resolvedDefaultForDay(it.day) }

    val selected: ExerciseTemplate?
        get() = context?.let { shelf.resolve(it.day, selectedId) } ?: shelf.lists.firstOrNull()

    val isOneSessionOverride: Boolean
        get() = selectedId != null && selected?.id == selectedId && selectedId != resolvedDefault?.id

    val isOrphanedDayAssignment: Boolean
        get() = context?.let { shelf.isOrphanedAssignment(it.day) } == true

    val draft: TemplateDraft?
        get() = context?.let { shelf.activeDraft(it.day, selected) }

    val ids: List<Long>
        get() = draft?.ids ?: selected?.ids.orEmpty()

    val enabled: Boolean
        get() = container.featureConfig.generate.run { exerciseTemplates && adHocGenerator }

    suspend fun loadProgress(): ProgressHistory {
        check(enabled)
        return withContext(Dispatchers.IO) {
            writes.withLock {
                TemplateProgressReader(container.toastLiftDatabase, store, container.generatorRepository).read()
            }
        }
    }

    fun affectedDaysFor(templateId: String): List<String> =
        context?.let { shelf.affectedDays(templateId, it.siblingDays) }.orEmpty()

    fun resetIfNeeded() {
        if (context != null || visible) reset()
    }

    fun showError(text: String) {
        message = text
    }

    fun clearSaveDialog() {
        if (saveToTemplateBusy) return
        saveToTemplateDialog = null
        saveToTemplateError = null
    }

    suspend fun flushEdits() = writes.withLock { Unit }

    fun reset() {
        bindGeneration++
        loading?.cancel()
        previewJob?.cancel()
        comparisonJob?.cancel()
        chosenMode = null
        attemptedFallback = null
        visible = false
        context = null
        shelf = TemplateShelf()
        preview = TemplatePreview()
        comparisonState = ComparisonLoadState.Idle
        comparisonCacheKey = null
        selectedId = null
        epoch++
    }

    fun loadPreference() {
        scope.launch {
            prefer = withContext(Dispatchers.IO) { writes.withLock { store.preferTemplates() } }
        }
    }

    fun changePreference(value: Boolean) {
        if (!enabled) return
        prefer = value
        chosenMode = null
        scope.launch {
            writes.withLock { withContext(Dispatchers.IO) { store.preferTemplates(value) } }
            epoch++
        }
    }

    fun bind(state: AppUiState, requestedDay: String? = null, fallback: ((String?) -> Unit)? = null, reviewDay: Boolean = false) {
        if (!enabled || state.activeSession != null) return
        val profile = state.profile ?: return
        val split = state.splitPrograms.find { it.id == profile.splitProgramId } ?: return
        val generated = state.generatedWorkout?.takeIf { it.locationModeId == profile.activeLocationModeId }
        val old = context
        val sameSplit = old?.split?.id == split.id
        val requested = requestedDay ?: old?.day?.takeIf { sameSplit && visible && chosenMode == true }
            ?: generated?.takeIf { it.origin == "generated" }?.focusKey
        val gen = ++bindGeneration
        loading?.cancel()
        previewJob?.cancel()
        comparisonJob?.cancel()
        preview = TemplatePreview()
        comparisonState = ComparisonLoadState.Idle
        comparisonCacheKey = null
        context = null
        loading = scope.launch {
            val generator = container.generatorRepository
            val (next, saved, preference) = withContext(Dispatchers.IO) {
                val day = requested ?: generator.scheduledFocus(profile, split)
                val key = TemplateScope(split.id, profile.activeLocationModeId, generator.normalizeFocus(day))
                writes.withLock {
                    Triple(
                        TemplateContext(profile, split, state.locationModes, day, key),
                        store.load(key),
                        store.preferTemplates(),
                    )
                }
            }
            if (gen != bindGeneration) return@launch
            context = next
            prefer = preference
            shelf = saved
            // Clear one-session selection whenever scope or raw scheduled day changes.
            if (old?.scope != next.scope || old.day != next.day) selectedId = null
            // If an edit draft exists for the currently resolved template or today's draft exists, keep resolution intact.
            visible = chosenMode ?: (!generated?.origin.orEmpty().startsWith("history_") &&
                ((prefer && (selected != null || isOrphanedDayAssignment)) || draft != null))
            if (prefer && chosenMode == null && !visible && generated == null &&
                fallback != null && attemptedFallback != next.scope && state.selectedTab == MainTab.Generate) {
                attemptedFallback = next.scope
                fallback(next.day)
            }
            message = null
            if (reviewDay) {
                selectedId = null
                chosenMode = true
                visible = true
                // Open only on the user's explicit editor action. Preserve any pending draft.
                if (draft == null && !isOrphanedDayAssignment) {
                    val item = resolvedDefault
                    begin(TemplateDraft(item?.name ?: "Main", item?.ids.orEmpty(), item?.id,
                        focus = next.day, baseRevision = item?.revision))
                    return@launch
                }
            }
            refresh()
        }
    }

    fun switch(value: Boolean) {
        if (!enabled || starting) return
        chosenMode = value
        visible = value
        refresh()
    }

    private fun invalidateComparison() {
        comparisonJob?.cancel()
        comparisonState = ComparisonLoadState.Idle
        comparisonCacheKey = null
    }

    private fun mutateShelf(
        refreshPreview: Boolean = true,
        onError: (String) -> Unit = { message = it },
        onApplied: (TemplateShelf) -> Unit = {},
        transform: (TemplateShelf) -> TemplateShelf,
    ) {
        val current = context ?: return
        val key = current.scope
        val gen = bindGeneration
        if (!enabled || starting) return
        message = null
        scope.launch {
            val outcome = runCatching {
                writes.withLock {
                    withContext(Dispatchers.IO) {
                        store.mutate(key) { latest ->
                            val next = transform(latest)
                            next to next
                        }
                    }
                }
            }
            if (gen != bindGeneration || context?.scope != key) return@launch
            outcome.onSuccess { persisted ->
                shelf = persisted
                invalidateComparison()
                onApplied(persisted)
                if (refreshPreview) refresh()
            }.onFailure { err ->
                onError(err.message ?: "Could not save changes. Check device storage and try again.")
            }
        }
    }

    fun begin(edit: TemplateDraft) {
        val current = context ?: return
        val normalized = edit.copy(
            focus = edit.focus.ifBlank { current.day },
            baseRevision = if (edit.today) edit.baseRevision ?: selected?.revision else edit.baseRevision,
        )
        switch(true)
        mutateShelf { latest -> latest.putDraft(normalized) }
    }

    fun beginDuplicateForDay(source: ExerciseTemplate, day: String) {
        val current = context ?: return
        val suggested = uniqueTemplateName("${source.name} (${generatedWorkoutFocusDisplayName(day)})", shelf.lists)
        begin(
            TemplateDraft(
                name = suggested,
                ids = source.ids,
                editing = null,
                today = false,
                focus = day.ifBlank { current.day },
                assignToDay = day.ifBlank { current.day },
            ),
        )
    }

    fun fromHistory(id: Long) {
        val current = context ?: return
        val gen = bindGeneration
        scope.launch {
            val plan = withContext(Dispatchers.IO) { container.workoutRepository.loadHistoryWorkoutForReuse(id) }
            if (gen != bindGeneration || context != current) return@launch
            if (plan == null || plan.exercises.isEmpty()) message = "This workout has no available exercises."
            else begin(TemplateDraft(plan.title, plan.exercises.map { it.exerciseId }.distinct(), focus = current.day))
        }
    }

    fun rename(value: String) {
        val active = draft ?: return
        mutateShelf(refreshPreview = false) { latest -> latest.putDraft(active.copy(name = value)) }
    }

    fun change(ids: List<Long>) {
        val active = draft ?: return
        val deduped = ids.distinct()
        mutateShelf { latest -> latest.putDraft(active.copy(ids = deduped)) }
    }

    fun discard() {
        val active = draft ?: return
        mutateShelf { latest -> latest.removeDraft(active) }
    }

    fun save() {
        val edit = draft ?: return
        val current = context ?: return
        val gen = bindGeneration
        if (!enabled || starting) return
        message = null
        scope.launch {
            val outcome = runCatching {
                writes.withLock {
                    withContext(Dispatchers.IO) {
                        store.mutate(current.scope) { latest ->
                            val (next, savedItem) = latest.save(edit)
                            next to (next to savedItem)
                        }
                    }
                }
            }
            if (gen != bindGeneration || context?.scope != current.scope) return@launch
            outcome.onSuccess { (persisted, savedItem) ->
                shelf = persisted
                // If this saved template became the day's default (or matches resolvedDefault), clear one-session override.
                val dayDefault = persisted.resolvedDefaultForDay(current.day)
                selectedId = if (dayDefault?.id == savedItem.id) null else savedItem.id
                invalidateComparison()
                refresh()
            }.onFailure { err ->
                message = err.message ?: "Could not save changes. Check device storage and try again."
            }
        }
    }

    fun select(id: String) {
        selectedId = if (id == resolvedDefault?.id) null else id
        invalidateComparison()
        refresh()
    }

    fun makeDefault(id: String) {
        mutateShelf { latest -> latest.makeDefault(id) }
    }

    fun assignDay(day: String, templateId: String) {
        mutateShelf(
            onApplied = {
                if (day == context?.day) selectedId = null
            },
        ) { latest ->
            latest.assignDay(day, templateId)
        }
    }

    fun returnDayToSharedDefault(day: String) {
        mutateShelf(
            onApplied = {
                if (day == context?.day) selectedId = null
            },
        ) { latest ->
            latest.clearDayAssignment(day)
        }
    }

    fun archive(
        id: String,
        replacementSharedDefaultId: String?,
        dayReplacementId: String?,
        onError: (String) -> Unit = { message = it },
        onSuccess: () -> Unit = {},
    ) {
        mutateShelf(
            onError = onError,
            onApplied = {
                if (selectedId == id) selectedId = null
                onSuccess()
            },
        ) { latest ->
            latest.archive(id, replacementSharedDefaultId, dayReplacementId)
        }
    }

    fun unarchive(
        id: String,
        newName: String? = null,
        onError: (String) -> Unit = { message = it },
        onSuccess: () -> Unit = {},
    ) {
        mutateShelf(
            onError = onError,
            onApplied = { onSuccess() },
        ) { latest ->
            latest.unarchive(id, newName).first
        }
    }

    fun restoreRevision(
        id: String,
        revisionNumber: Int,
        overrideName: String? = null,
        onError: (String) -> Unit = { message = it },
        onSuccess: () -> Unit = {},
    ) {
        mutateShelf(
            onError = onError,
            onApplied = { onSuccess() },
        ) { latest ->
            latest.restoreRevision(id, revisionNumber, overrideName).first
        }
    }

    fun delete(
        id: String,
        replacementSharedDefaultId: String?,
        dayReplacementId: String? = null,
        onError: (String) -> Unit = { message = it },
        onSuccess: () -> Unit = {},
    ) {
        mutateShelf(
            onError = onError,
            onApplied = {
                if (selectedId == id) selectedId = null
                onSuccess()
            },
        ) { latest ->
            latest.delete(id, replacementSharedDefaultId, dayReplacementId)
        }
    }

    fun loadExerciseSummaries(ids: Collection<Long>, onLoaded: (Map<Long, ExerciseSummary>) -> Unit) {
        val unique = ids.distinct()
        if (unique.isEmpty()) {
            onLoaded(emptyMap())
            return
        }
        scope.launch {
            val map = withContext(Dispatchers.IO) { container.catalogRepository.getExerciseSummariesByIds(unique) }
            onLoaded(map)
        }
    }

    fun checkCompletedWorkoutTemplateSource(workoutId: Long?) {
        if (!enabled || workoutId == null) {
            completedWorkoutHasTemplateSource = false
            return
        }
        scope.launch {
            val hasSource = withContext(Dispatchers.IO) {
                store.loadCompletedWorkoutForSaveToTemplate(workoutId) != null
            }
            completedWorkoutHasTemplateSource = hasSource
        }
    }

    fun openSaveFromTodayDraft() {
        val current = context ?: return
        val active = draft?.takeIf { it.today } ?: return
        if (active.ids.isEmpty()) {
            message = "Add at least one exercise before saving."
            return
        }
        if (active.ids.distinct() != active.ids) {
            message = "Duplicate exercises cannot be saved to a template."
            return
        }
        saveToTemplateError = null
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val latest = writes.withLock { store.load(current.scope) }
                    val source = active.editing?.let { id ->
                        latest.lists.find { it.id == id } ?: latest.archived.find { it.id == id }
                    }
                    val allIds = (active.ids + source?.ids.orEmpty()).distinct()
                    val names = container.catalogRepository.getExerciseSummariesByIds(allIds)
                    val unavailable = active.ids.filterNot(names::containsKey)
                    val check = latest.inspectSaveBack(
                        sourceId = active.editing,
                        baseRevision = active.baseRevision,
                        candidateIds = active.ids,
                        fallbackBeforeIds = source?.ids ?: emptyList(),
                        fallbackName = active.name,
                        siblingDays = current.siblingDays,
                        unavailableIds = unavailable,
                    )
                    SaveToTemplateDialogState(
                        scope = current.scope,
                        splitName = current.split.name,
                        sourceTemplateId = active.editing,
                        baseRevision = active.baseRevision,
                        candidateIds = active.ids,
                        fallbackBeforeIds = source?.ids ?: emptyList(),
                        fallbackName = active.name,
                        consumeTodayDraftFocus = active.focus.ifBlank { current.day },
                        check = check,
                        exerciseNames = names,
                    )
                }
            }
            result.onSuccess { saveToTemplateDialog = it }
                .onFailure { message = it.message ?: "Could not prepare template update." }
        }
    }

    fun openSaveFromCompletedWorkout(
        workoutId: Long,
        splitPrograms: List<TrainingSplitProgram>,
        onError: (String) -> Unit,
    ) {
        if (!enabled) return
        saveToTemplateError = null
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val source = store.loadCompletedWorkoutForSaveToTemplate(workoutId)
                        ?: throw IllegalStateException("This workout is not linked to an editable template.")
                    val candidateIds = source.orderedExerciseIds
                    require(candidateIds.isNotEmpty()) { "This workout has no exercises to save." }
                    require(candidateIds.distinct() == candidateIds) {
                        "This workout contains duplicate exercises and cannot be saved directly to a template."
                    }
                    val splitName = splitPrograms.firstOrNull { it.id == source.scope.split }?.name.orEmpty()
                    val siblingDays = siblingDaysForScope(splitName, source.scope.focus)
                    val latest = writes.withLock { store.load(source.scope) }
                    val existing = latest.lists.find { it.id == source.snapshot.id }
                        ?: latest.archived.find { it.id == source.snapshot.id }
                    val allIds = (candidateIds + source.snapshot.ids + existing?.ids.orEmpty()).distinct()
                    val names = container.catalogRepository.getExerciseSummariesByIds(allIds)
                    val unavailable = candidateIds.filterNot(names::containsKey)
                    val check = latest.inspectSaveBack(
                        sourceId = source.snapshot.id,
                        baseRevision = source.snapshot.revision,
                        candidateIds = candidateIds,
                        fallbackBeforeIds = source.snapshot.ids,
                        fallbackName = source.snapshot.name,
                        siblingDays = siblingDays,
                        unavailableIds = unavailable,
                    )
                    SaveToTemplateDialogState(
                        scope = source.scope,
                        splitName = splitName,
                        sourceTemplateId = source.snapshot.id,
                        baseRevision = source.snapshot.revision,
                        candidateIds = candidateIds,
                        fallbackBeforeIds = source.snapshot.ids,
                        fallbackName = source.snapshot.name,
                        consumeTodayDraftFocus = null,
                        check = check,
                        exerciseNames = names,
                    )
                }
            }
            result.onSuccess { saveToTemplateDialog = it }
                .onFailure { onError(it.message ?: "Could not load template changes.") }
        }
    }

    fun confirmUpdateFromSaveDialog(
        allowStale: Boolean,
        allowArchived: Boolean,
        unarchiveName: String? = null,
        onCompleted: (String) -> Unit = {},
    ) {
        val dialog = saveToTemplateDialog ?: return
        val sourceId = dialog.sourceTemplateId ?: return
        if (saveToTemplateBusy) return
        saveToTemplateBusy = true
        saveToTemplateError = null
        scope.launch {
            try {
                val persisted = writes.withLock {
                    withContext(Dispatchers.IO) {
                        store.mutate(dialog.scope) { latest ->
                            val (next, updated) = latest.updateFromChanges(
                                sourceId = sourceId,
                                baseRevision = dialog.baseRevision,
                                candidateIds = dialog.candidateIds,
                                allowStale = allowStale,
                                allowArchived = allowArchived,
                                unarchiveName = unarchiveName,
                                consumeTodayDraftFocus = dialog.consumeTodayDraftFocus,
                            )
                            next to (next to updated)
                        }
                    }
                }
                if (context?.scope == dialog.scope) {
                    shelf = persisted.first
                    invalidateComparison()
                    refresh()
                }
                saveToTemplateDialog = null
                epoch++
                onCompleted("Updated ${persisted.second.name}.")
            } catch (err: Exception) {
                saveToTemplateError = err.message ?: "Could not save changes. Check device storage and try again."
                // Refresh dialog check if source became stale/archived/deleted while dialog was open.
                refreshSaveDialogCheck(dialog)
            } finally {
                saveToTemplateBusy = false
            }
        }
    }

    fun confirmSaveAsNewFromDialog(
        name: String,
        onCompleted: (String) -> Unit = {},
    ) {
        val dialog = saveToTemplateDialog ?: return
        if (saveToTemplateBusy) return
        saveToTemplateBusy = true
        saveToTemplateError = null
        scope.launch {
            try {
                val persisted = writes.withLock {
                    withContext(Dispatchers.IO) {
                        store.mutate(dialog.scope) { latest ->
                            val (next, created) = latest.saveChangesAsNew(
                                name = name,
                                candidateIds = dialog.candidateIds,
                                consumeTodayDraftFocus = dialog.consumeTodayDraftFocus,
                            )
                            next to (next to created)
                        }
                    }
                }
                if (context?.scope == dialog.scope) {
                    shelf = persisted.first
                    invalidateComparison()
                    refresh()
                }
                saveToTemplateDialog = null
                epoch++
                onCompleted("Saved ${persisted.second.name}.")
            } catch (err: Exception) {
                saveToTemplateError = err.message ?: "Could not save changes. Check device storage and try again."
            } finally {
                saveToTemplateBusy = false
            }
        }
    }

    private suspend fun refreshSaveDialogCheck(dialog: SaveToTemplateDialogState) {
        runCatching {
            withContext(Dispatchers.IO) {
                val latest = writes.withLock { store.load(dialog.scope) }
                val siblingDays = siblingDaysForScope(dialog.splitName, dialog.scope.focus)
                val nextCheck = latest.inspectSaveBack(
                    sourceId = dialog.sourceTemplateId,
                    baseRevision = dialog.baseRevision,
                    candidateIds = dialog.candidateIds,
                    fallbackBeforeIds = dialog.fallbackBeforeIds,
                    fallbackName = dialog.fallbackName,
                    siblingDays = siblingDays,
                    unavailableIds = dialog.check.unavailableIds,
                )
                dialog.copy(check = nextCheck)
            }
        }.onSuccess { updated ->
            if (saveToTemplateDialog != null) saveToTemplateDialog = updated
        }
    }

    // Opening comparison NEVER regenerates prescriptions or calls refresh().
    fun loadComparisonIfNeeded() {
        val current = context ?: return
        val item = selected ?: return
        val ordered = ids
        if (!enabled || !visible || ordered.isEmpty() || draft != null) return
        val key = "${current.scope.key}|${current.day}|${item.id}|${item.revision}|${ordered.joinToString(",")}"
        if (comparisonCacheKey == key && (comparisonState is ComparisonLoadState.Loaded || comparisonState is ComparisonLoadState.FirstComparable)) {
            return
        }
        comparisonJob?.cancel()
        comparisonCacheKey = key
        comparisonState = ComparisonLoadState.Loading
        val gen = bindGeneration
        val frozenPlan = preview.plan
        val frozenRows = preview.rows
        comparisonJob = scope.launch {
            val loaded = withContext(Dispatchers.IO) {
                store.loadLastSimilarSession(
                    templateId = item.id,
                    scope = current.scope,
                    rawDay = current.day,
                    currentTemplate = item,
                    todayIds = ordered,
                    todayPlan = frozenPlan,
                    todayRows = frozenRows,
                    profileUnits = current.profile.units,
                )
            }
            if (gen != bindGeneration || context != current || selected?.id != item.id) return@launch
            comparisonState = if (loaded == null) {
                ComparisonLoadState.FirstComparable
            } else {
                ComparisonLoadState.Loaded(loaded)
            }
        }
    }

    private fun refresh() {
        previewJob?.cancel()
        preview = TemplatePreview()
        invalidateComparison()
        val current = context ?: return
        val ordered = ids
        val gen = bindGeneration
        message = null
        if (!enabled || !visible || ordered.isEmpty()) return
        previewJob = scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    val rows = container.catalogRepository.getExerciseSummariesByIds(ordered)
                    val missing = ordered.filterNot(rows::containsKey).associateWith { "Exercise unavailable" }
                    try {
                        val plan = container.generatorRepository.generateWorkout(
                            current.profile, current.split, current.locations,
                            requestedFocus = current.day, templateIds = ordered,
                        )
                        TemplatePreview(rows, missing, finalizePreview(plan.copy(origin = "exercise_template"), current.profile))
                    } catch (conflict: TemplateConflict) {
                        TemplatePreview(rows, conflict.reasons + missing)
                    }
                }
                if (gen != bindGeneration || context != current) return@launch
                preview = result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (gen != bindGeneration) return@launch
                message = "Couldn't prepare this list. Check your exercise selection."
            }
        }
    }

    fun launchWorkout() {
        val item = selected ?: return
        val plan = preview.plan ?: return
        val current = context ?: return
        if (starting || !enabled || !visible || draft?.today == false || preview.problems.isNotEmpty()) return
        val startedIds = ids
        val hadTodayDraft = draft?.today == true
        starting = true
        scope.launch {
            try {
                val snapshot = TemplateSessionSnapshot(
                    id = item.id,
                    revision = item.revision,
                    name = item.name,
                    ids = item.ids,
                    scope = current.scope.key,
                    focus = current.day,
                    startedIds = startedIds,
                    loadUnit = current.profile.units,
                ).json()
                val named = plan.copy(title = "${plan.title} · ${item.name}")
                withContext(Dispatchers.IO) {
                    writes.withLock {
                        check(container.userRepository.loadProfile() == current.profile)
                        check(container.workoutRepository.loadActiveSession() == null)
                        start(named, snapshot)
                        if (hadTodayDraft) {
                            store.mutate(current.scope) { latest ->
                                val next = latest.copy(todayDrafts = latest.todayDrafts - current.day)
                                next to Unit
                            }
                        }
                    }
                }
                starting = false
                reset()
            } catch (e: Exception) {
                message = "Couldn't start this workout. Check your current plan and try again."
            } finally {
                starting = false
            }
        }
    }
}

internal fun uniqueTemplateName(base: String, activeLists: List<ExerciseTemplate>): String {
    val trimmed = base.trim().ifBlank { "Template" }
    if (activeLists.none { it.name.equals(trimmed, ignoreCase = true) }) return trimmed
    var n = 2
    while (activeLists.any { it.name.equals("$trimmed $n", ignoreCase = true) }) n++
    return "$trimmed $n"
}
