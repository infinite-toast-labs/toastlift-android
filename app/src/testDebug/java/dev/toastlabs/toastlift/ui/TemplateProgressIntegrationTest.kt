package dev.toastlabs.toastlift.ui

import android.app.Application
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.toastlabs.toastlift.data.*
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h740dp")
class TemplateProgressIntegrationTest {
    @get:Rule val compose = createComposeRule()
    private val app by lazy { AppContainer(RuntimeEnvironment.getApplication()) }
    private val user get() = app.userRepository
    private val store get() = app.exerciseTemplates
    private val workouts get() = app.workoutRepository
    private val scope = TemplateScope(2, 1, "upper_body")
    private val reader get() = TemplateProgressReader(app.toastLiftDatabase, store, app.generatorRepository)

    private val controllerScope = MainScope()

    @After fun close() {
        controllerScope.cancel()
        app.toastLiftDatabase.close()
    }

    private fun seed(count: Int): ExerciseTemplate {
        user.saveProfile(OnboardingDraft(splitProgramId = 2), 1)
        val exercise = app.toastLiftDatabase.open().rawQuery(
            "SELECT exercise_id, name FROM exercises WHERE primary_equipment = 'Dumbbell' ORDER BY exercise_id LIMIT 1", null,
        ).use { it.moveToFirst(); it.getLong(0) to it.getString(1) }
        val list = ExerciseTemplate("Press day", listOf(exercise.first))
        val old = ExerciseTemplate("Previous", list.ids, archivedAtUtc = "2025-01-01T00:00:00Z")
        store.save(scope, TemplateShelf(lists = listOf(list), archived = listOf(old)))
        val snapshot = TemplateSessionSnapshot(list.id, 1, list.name, list.ids, scope.key, "upper_body_2", list.ids, "metric")
        repeat(count + 1) { index ->
            val session = ActiveSession(
                title = "Session $index", origin = "exercise_template", locationModeId = 1,
                startedAtUtc = Instant.parse("2025-01-01T10:00:00Z").plusSeconds(86400L * index).toString(),
                focusKey = snapshot.focus, exercises = listOf(SessionExercise(
                    exercise.first, exercise.second, "Upper Body", "Chest", "Dumbbell", 60,
                    listOf(SessionSet(setNumber = 1, targetReps = "10", reps = "8", weight = "${10 + index}", completed = true)),
                )),
            )
            workouts.saveActiveSession(session, null, snapshot.json())
            if (index < count) {
                workouts.saveCompletedWorkout(session)
                workouts.clearActiveSession()
            }
        }
        return list
    }

    @Test fun realDatabaseBatchesBackupDeletionAndReadOnlyAccess() {
        val list = seed(102)
        val profile = user.loadProfile()!!
        val active = workouts.loadActiveSession()!!
        val shelf = store.load(scope)
        val generator = app.generatorRepository
        fun plan() = generator.generateWorkout(profile, user.loadSplitPrograms().first { it.id == scope.split }, user.loadLocationModes(),
            requestedFocus = "upper_body", variationSeed = 41L)
        val before = plan()
        val data = reader.read()
        assertEquals(102, data.sessions.size)
        assertEquals(102, data.lists[ProgressKey(scope, list.id)]!!.sessions.size)
        assertEquals(before, plan())
        assertEquals(shelf, store.load(scope))
        assertEquals(active.session.startedAtUtc, workouts.loadActiveSession()!!.session.startedAtUtc)
        assertEquals(profile, user.loadProfile())
        val backup = user.exportPersonalDataJson()
        user.deleteAllPersonalData()
        assertTrue(reader.read().sessions.isEmpty())
        app.personalDataImporter.import(backup.contents)
        val restored = reader.read()
        assertEquals(data.sessions.map { it.start to it.logged }, restored.sessions.map { it.start to it.logged })
        assertTrue(restored.sessions.all { it.unit == "metric" })
        workouts.deleteHistoryWorkout(restored.sessions.first().workoutId)
        assertEquals(101, reader.read().sessions.size)
        store.save(scope, TemplateShelf())
        assertNull(reader.read().lists.getValue(ProgressKey(scope, list.id)).template)
        user.deleteAllPersonalData()
        assertTrue(reader.read().lists.isEmpty())
    }

    @Test fun narrowLayoutManagementDayComparisonCoverageAndSourceLink() {
        val list = seed(2)
        workouts.clearActiveSession()
        val profile = user.loadProfile()!!
        val state = AppUiState(profile = profile, splitPrograms = user.loadSplitPrograms(), locationModes = user.loadLocationModes())
        val ctx = TemplateContext(profile, state.splitPrograms.first { it.id == scope.split }, state.locationModes, "upper_body", scope)
        val first = reader.read().sessions.first()
        var opened: Long? = null
        val controller = ExerciseTemplateController(
            app, controllerScope, { plan, _ -> plan }, { _, _ -> error("Unexpected launch") },
        )
        compose.setContent {
            MaterialTheme {
                TemplateProgressDialog(controller, ctx, state, ProgressEntry(ProgressKey(scope, list.id), null),
                    { opened = it }, { error("Unexpected edit") }, {})
            }
        }
        fun visible(text: String) {
            compose.waitUntil(20000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }
        }
        visible("Day · Upper Day 2")
        compose.onNodeWithText("Compare templates").performClick()
        visible("Previous · Archived")
        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("Split coverage").performClick()
        visible("Planned rotation")
        compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Logged work"))
        compose.onNodeWithText("Back").performClick()
        visible("Consistency")
        val scroll = compose.onNode(hasScrollToIndexAction())
        scroll.performScrollToNode(hasText(first.sets.first().exerciseName))
        compose.onNodeWithText(first.sets.first().exerciseName).performClick()
        visible("Exercise progress")
        compose.waitUntil(20000) { compose.onAllNodesWithText("Estimated 1RM", substring = true).fetchSemanticsNodes().isNotEmpty() }
        scroll.performScrollToNode(hasText("View workout · Session 0"))
        compose.onNodeWithText("View workout · Session 0").performClick()
        compose.runOnIdle { assertEquals(first.workoutId, opened) }
    }
}
