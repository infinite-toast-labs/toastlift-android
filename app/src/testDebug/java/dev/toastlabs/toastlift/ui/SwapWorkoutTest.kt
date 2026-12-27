package dev.toastlabs.toastlift.ui

import android.app.Application
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.toastlabs.toastlift.data.*
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w320dp-h560dp")
class SwapWorkoutTest {
    @get:Rule val compose = createComposeRule()
    private val app by lazy { AppContainer(RuntimeEnvironment.getApplication()) }

    @After fun close() = app.toastLiftDatabase.close()

    @Test fun sharesGymAndHomeHistoryAndKeepsTheSelectedDayDistinctFromMostRecent() {
        app.userRepository.saveProfile(OnboardingDraft(splitProgramId = FORMULA_A_SPLIT_PROGRAM_ID), 2)
        val db = app.toastLiftDatabase.open()
        val exercise = db.rawQuery("SELECT exercise_id, name FROM exercises LIMIT 1", null).use {
            it.moveToFirst()
            it.getLong(0) to it.getString(1)
        }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        fun finish(key: String, location: Long, daysAgo: Long) {
            val end = today.minusDays(daysAgo).atTime(12, 0).atZone(zone).toInstant()
            val session = ActiveSession(
                title = "Session", origin = if (location == 1L) "exercise_template" else "generated",
                locationModeId = location, focusKey = key, startedAtUtc = end.minusSeconds(600).toString(),
                exercises = listOf(SessionExercise(
                    exercise.first, exercise.second, "Upper Body", "Chest", "Dumbbell", 60,
                    listOf(SessionSet(setNumber = 1, targetReps = "10", reps = "8", weight = "10", completed = true)),
                )),
            )
            val id = checkNotNull(app.workoutRepository.saveCompletedWorkout(session))
            db.execSQL("UPDATE performed_workouts SET completed_at_utc = ? WHERE performed_workout_id = ?", arrayOf(end.toString(), id))
        }
        val selected = FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY
        finish(selected, 2, 9)
        finish(FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY, 1, 1)
        finish(FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY, 2, 5)
        val history = app.workoutRepository.loadHistory()
        assertEquals(3, history.size)
        var tapped: String? = null
        compose.setContent {
            ToastLiftTheme(ThemePreference.Light) {
                SwapWorkoutContent(FORMULA_A_SPLIT_PROGRAM_NAME, selected, history) { tapped = it }
            }
        }
        fun date(days: Long): String {
            val day = today.minusDays(days)
            return day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "MMM d" else "MMM d, yyyy", Locale.US))
        }
        compose.onNodeWithText("Most recent · ${date(1)} · 1 day ago").assertIsDisplayed().assertIsNotSelected()
        compose.onNodeWithText("Last on ${date(9)} · 9 days ago").performScrollTo().assertIsDisplayed().assertIsSelected().assertIsNotEnabled()
        compose.onAllNodesWithText("Not yet completed").assertCountEquals(4)
        compose.onNodeWithText("UPPER-PULL-H (back/biceps HIGH REPS)").performScrollTo().assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals(FORMULA_A_UPPER_PULL_HIGH_REPS_FOCUS_KEY, tapped) }
    }
}
