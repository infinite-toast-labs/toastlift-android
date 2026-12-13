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
}

internal data class TemplatePreview(
    val rows: Map<Long, ExerciseSummary> = emptyMap(),
    val problems: Map<Long, String> = emptyMap(),
    val plan: WorkoutPlan? = null,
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
    private var chosenMode: Boolean? = null
    private var attemptedFallback: TemplateScope? = null
    private var selectedId by mutableStateOf<String?>(null)
    var context by mutableStateOf<TemplateContext?>(null)
        private set
    var shelf by mutableStateOf(TemplateShelf())
        private set
    var preview by mutableStateOf(TemplatePreview())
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
    val selected get() = shelf.lists.find { it.id == selectedId } ?: shelf.lists.firstOrNull()
    val draft get() = shelf.draft?.takeIf { !it.today || it.focus == context?.day }
    val ids get() = draft?.ids ?: selected?.ids.orEmpty()
    val enabled get() = container.featureConfig.generate.run { exerciseTemplates && adHocGenerator }

    fun resetIfNeeded() {
        if (context != null || visible) reset()
    }

    fun showError(text: String) { message = text }

    suspend fun flushEdits() = writes.withLock { Unit }

    fun reset() {
        loading?.cancel()
        previewJob?.cancel()
        chosenMode = null
        attemptedFallback = null
        visible = false
        context = null
        shelf = TemplateShelf()
        preview = TemplatePreview()
        selectedId = null
        epoch++
    }

    fun loadPreference() {
        scope.launch { prefer = withContext(Dispatchers.IO) { writes.withLock { store.preferTemplates() } } }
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

    fun bind(state: AppUiState, requestedDay: String? = null, fallback: ((String?) -> Unit)? = null) {
        if (!enabled || state.activeSession != null) return
        val profile = state.profile ?: return
        val split = state.splitPrograms.find { it.id == profile.splitProgramId } ?: return
        val generated = state.generatedWorkout?.takeIf { it.locationModeId == profile.activeLocationModeId }
        val old = context
        val sameSplit = old?.split?.id == split.id
        val requested = requestedDay ?: old?.day?.takeIf { sameSplit && visible && chosenMode == true }
            ?: generated?.takeIf { it.origin == "generated" }?.focusKey
        loading?.cancel()
        previewJob?.cancel()
        preview = TemplatePreview()
        context = null
        loading = scope.launch {
            val generator = container.generatorRepository
            val (next, saved, preference) = withContext(Dispatchers.IO) {
                val day = requested ?: generator.scheduledFocus(profile, split)
                val key = TemplateScope(split.id, profile.activeLocationModeId, generator.normalizeFocus(day))
                writes.withLock {
                    Triple(TemplateContext(profile, split, state.locationModes, day, key), store.load(key), store.preferTemplates())
                }
            }
            context = next
            prefer = preference
            shelf = saved
            if (old?.scope != next.scope || old.day != next.day) selectedId = null
            draft?.editing?.let { selectedId = it }
            visible = chosenMode ?: (!generated?.origin.orEmpty().startsWith("history_") &&
                ((prefer && selected != null) || draft != null))
            if (prefer && chosenMode == null && !visible && generated == null &&
                fallback != null && attemptedFallback != next.scope && state.selectedTab == MainTab.Generate) {
                attemptedFallback = next.scope
                fallback(next.day)
            }
            message = null
            refresh()
        }
    }

    fun switch(value: Boolean) {
        if (!enabled || starting) return
        chosenMode = value
        visible = value
        refresh()
    }

    private fun update(shelfValue: TemplateShelf, refreshPreview: Boolean = true) {
        val key = context?.scope ?: return
        if (!enabled || starting) return
        message = null
        shelf = shelfValue
        scope.launch {
            runCatching {
                writes.withLock { withContext(Dispatchers.IO) { store.save(key, shelfValue) } }
            }.onFailure { message = "Could not save changes. Check device storage and try again." }
        }
        if (refreshPreview) refresh()
    }

    fun begin(edit: TemplateDraft) {
        if (context == null) return
        if (shelf.draft != null) {
            switch(true)
            message = "Finish the draft on ${generatedWorkoutFocusDisplayName(shelf.draft!!.focus)} first."
            return
        }
        switch(true)
        update(shelf.copy(draft = edit.copy(focus = context?.day.orEmpty())))
    }

    fun fromHistory(id: Long) {
        val current = context ?: return
        scope.launch {
            val plan = withContext(Dispatchers.IO) { container.workoutRepository.loadHistoryWorkoutForReuse(id) }
            if (context != current) return@launch
            if (plan == null || plan.exercises.isEmpty()) message = "This workout has no available exercises."
            else begin(TemplateDraft(plan.title, plan.exercises.map { it.exerciseId }.distinct()))
        }
    }

    fun rename(value: String) = update(shelf.copy(draft = draft?.copy(name = value)), false)
    fun change(ids: List<Long>) = update(shelf.copy(draft = draft?.copy(ids = ids.distinct())))
    fun discard() = update(shelf.copy(draft = null))
    fun save() {
        val edit = draft ?: return
        runCatching { shelf.save(edit) }.onSuccess { (result, item) ->
            selectedId = item.id
            update(result)
        }.onFailure { message = it.message }
    }

    fun select(id: String) {
        selectedId = id
        refresh()
    }
    fun makeDefault(id: String) = update(shelf.makeDefault(id))
    fun delete(id: String, replacement: String?) {
        if (shelf.draft?.editing == id) {
            message = "Finish the draft on ${generatedWorkoutFocusDisplayName(shelf.draft!!.focus)} before deleting this template."
            return
        }
        val remaining = shelf.copy(lists = shelf.lists.filterNot { it.id == id })
        if (selectedId == id) selectedId = null
        update(if (replacement == null) remaining else remaining.makeDefault(replacement))
    }

    private fun refresh() {
        previewJob?.cancel()
        preview = TemplatePreview()
        val current = context ?: return
        val ordered = ids
        message = null
        if (!enabled || !visible || ordered.isEmpty()) return
        previewJob = scope.launch {
            try {
                preview = withContext(Dispatchers.IO) {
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
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "Couldn't prepare this list. Check your exercise selection."
            }
        }
    }

    fun launchWorkout() {
        val item = selected ?: return
        val plan = preview.plan ?: return
        val current = context ?: return
        if (starting || !enabled || !visible || draft?.today == false || preview.problems.isNotEmpty()) return
        starting = true
        scope.launch {
            try {
                val snapshot = item.json().put("scope", current.scope.key).put("focus", current.day)
                    .put("startedIds", org.json.JSONArray(ids))
                val named = plan.copy(title = "${plan.title} · ${item.name}")
                withContext(Dispatchers.IO) {
                    writes.withLock {
                        check(container.userRepository.loadProfile() == current.profile)
                        check(container.workoutRepository.loadActiveSession() == null)
                        start(named, snapshot)
                    }
                }
                starting = false
                if (draft?.today == true) {
                    update(shelf.copy(draft = null), refreshPreview = false)
                }
                reset()
            } catch (e: Exception) {
                message = "Couldn't start this workout. Check your current plan and try again."
            } finally {
                starting = false
            }
        }
    }
}
