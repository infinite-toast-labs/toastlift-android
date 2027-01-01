package dev.toastlabs.toastlift.ui

import android.app.Application
import android.provider.Settings
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewModelScope
import dev.toastlabs.toastlift.config.FeatureConfigLoader
import dev.toastlabs.toastlift.data.AppContainer
import dev.toastlabs.toastlift.data.OnboardingDraft
import dev.toastlabs.toastlift.data.RestTimerNotificationContract
import dev.toastlabs.toastlift.data.ThemePreference
import java.io.File
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h740dp")
class RestTimerSettingsTest {
    @get:Rule val compose = createComposeRule()
    private val application get() = RuntimeEnvironment.getApplication()
    private val app by lazy { AppContainer(application) }
    private lateinit var viewModel: ToastLiftViewModel

    @After fun close() {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
        app.toastLiftDatabase.close()
    }

    @Test fun zstoreProfileRestoresMutePersistsChangesAndOpensRestTimerChannel() {
        app.featureConfig = FeatureConfigLoader.fromJson(
            File("src/zstore/assets/feature-config.zstore.json").readText(), productionDefaults = true,
        )
        val user = app.userRepository
        user.saveProfile(OnboardingDraft(splitProgramId = 2), 1)
        user.saveDevRestTimerSoundDisabled(true)
        viewModel = ToastLiftViewModel(app)
        compose.waitUntil(20_000) { viewModel.uiState.profile != null }
        compose.setContent {
            ToastLiftTheme(ThemePreference.Light) {
                ProfileScreen(viewModel.uiState, viewModel, viewModel.featureConfig, {})
            }
        }
        compose.onNodeWithText("Dev").assertDoesNotExist()
        val toggle = compose.onNodeWithText("Play sound after rest")
        val switch = compose.onNode(isToggleable() and hasAnyAncestor(hasText("Play sound after rest")))
        toggle.performScrollTo().assertIsDisplayed()
        switch.assertIsOff()
        toggle.performClick()
        compose.waitUntil(5_000) { user.loadProfile()?.devRestTimerSoundDisabled == false }
        switch.assertIsOn().performClick()
        compose.waitUntil(5_000) { user.loadProfile()?.devRestTimerSoundDisabled == true }
        switch.assertIsOff()
        compose.onNodeWithText("Choose sound in Android settings").performScrollTo().performClick()
        val intent = shadowOf(application).nextStartedActivity
        assertEquals(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS, intent.action)
        assertEquals(application.packageName, intent.getStringExtra(Settings.EXTRA_APP_PACKAGE))
        assertEquals(RestTimerNotificationContract.CHANNEL_ID, intent.getStringExtra(Settings.EXTRA_CHANNEL_ID))
    }
}
