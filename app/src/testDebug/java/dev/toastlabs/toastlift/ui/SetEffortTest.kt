package dev.toastlabs.toastlift.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import dev.toastlabs.toastlift.data.ExerciseIntensityCategory
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h740dp")
class SetEffortTest {
    @get:Rule val compose = createComposeRule()

    @Test fun changesTargetAndAllowsZeroChangeAndClear() {
        val lane = mutableStateOf(ExerciseIntensityCategory.HEAVY)
        val rating = mutableStateOf<Int?>(null)
        compose.setContent {
            MaterialTheme {
                Column {
                    EffortTarget(lane.value, "Hypertrophy")
                    SetEffortChoices(1, rating.value) { rating.value = it }
                }
            }
        }
        compose.onNodeWithText("Heavy · Target 2 RIR").assertIsDisplayed()
        compose.onNodeWithText("0").performClick().assertIsSelected()
        compose.runOnIdle { assertEquals(0, rating.value) }
        compose.onNodeWithText("5+").performClick().assertIsSelected()
        compose.runOnIdle { assertEquals(5, rating.value) }
        compose.onNodeWithText("5+").performClick().assertIsNotSelected()
        compose.runOnIdle {
            assertEquals(null, rating.value)
            lane.value = ExerciseIntensityCategory.HIGH_REPS
        }
        compose.onNodeWithText("High Rep · Target 1 RIR").assertIsDisplayed()
    }
}
