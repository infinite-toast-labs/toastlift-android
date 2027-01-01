package dev.toastlabs.toastlift.config

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureConfigTest {
    @Test
    fun restTimerSound_isIndependentOfDeveloperSettings() {
        val fallback = FeatureConfigLoader.fromJson("""{"schemaVersion":1}""", productionDefaults = true)
        assertFalse(resolveProfileFeatureVisibility(fallback).restTimerSound)
        for ((variant, name) in listOf("main" to "production", "debug" to "debug", "zstore" to "zstore")) {
            val json = File("src/$variant/assets/feature-config.$name.json").readText()
            val config = FeatureConfigLoader.fromJson(json, productionDefaults = variant != "debug")
            val profile = resolveProfileFeatureVisibility(config)
            assertTrue(profile.restTimerSound)
            if (variant != "debug") assertFalse(profile.developerSettings)
            val disabled = config.applyOverrides(mapOf(FeatureFlagKey.PROFILE_REST_TIMER_SOUND to false))
            assertFalse(resolveProfileFeatureVisibility(disabled).restTimerSound)
        }
    }

    @Test
    fun swapHistory_isExplicitlyEnabledInEachAsset() {
        assertFalse(FeatureConfigLoader.fromJson("""{"schemaVersion":1}""", productionDefaults = true).generate.swapHistory)
        for ((variant, name) in listOf("main" to "production", "debug" to "debug", "zstore" to "zstore")) {
            val json = File("src/$variant/assets/feature-config.$name.json").readText()
            assertTrue(FeatureConfigLoader.fromJson(json, productionDefaults = variant != "debug").generate.swapHistory)
        }
    }

    @Test
    fun zstoreAsset_enablesGeminiSearchAndCustomExercises() {
        val config = FeatureConfigLoader.fromJson(
            File("src/zstore/assets/feature-config.zstore.json").readText(), productionDefaults = true,
        )
        assertTrue(config.generate.exerciseTemplates)
        assertTrue(config.aiEnabled)
        assertTrue(config.library.aiSearch)
        assertTrue(config.generate.aiSearch)
        assertTrue(config.global.setEffort)
        assertTrue(config.global.customExercises)
        assertTrue(config.generate.customExercises)
        assertTrue(config.library.customExercises)
        assertFalse(config.library.aiDiscovery)
        assertFalse(config.global.workoutTemplates)
    }

    @Test
    fun productionAsset_enablesManualBuilderWithoutTemplates() {
        val config = FeatureConfigLoader.fromJson(
            File("src/main/assets/feature-config.production.json").readText(),
            productionDefaults = true,
        )
        assertTrue(config.global.manualWorkoutBuilder)
        assertTrue(config.generate.manualBuilder)
        assertFalse(config.global.workoutTemplates)
        assertFalse(config.generate.savedTemplates)
        assertFalse(config.generate.exerciseTemplates)
    }

    @Test
    fun debugAsset_enablesExerciseTemplatesAndOverrideCanDisableIt() {
        val debug = FeatureConfigLoader.fromJson(
            File("src/debug/assets/feature-config.debug.json").readText(),
            productionDefaults = false,
        )
        assertTrue(debug.generate.exerciseTemplates)
        assertTrue(debug.generate.adHocGenerator)
        val disabled = debug.applyOverrides(mapOf(FeatureFlagKey.GENERATE_EXERCISE_TEMPLATES to false))
        assertFalse(disabled.generate.exerciseTemplates)
        assertTrue(disabled.generate.adHocGenerator)
    }

    @Test
    fun productionConfig_keepsCoreSignalsAndDisablesAiAndPlans() {
        val config = FeatureConfigLoader.fromJson(
            json = """
                {
                  "schemaVersion": 1,
                  "releaseName": "test",
                  "global": {
                    "ai": false,
                    "workoutPrograms": false,
                    "workoutTemplates": false,
                    "manualWorkoutBuilder": false
                  },
                  "screens": {
                    "home": { "trainingFreshness": true, "programs": false, "templates": false },
                    "explore": {
                      "library": { "exerciseFamily": false },
                      "history": { "tokenSystem": true, "weeklyMuscleTargets": true }
                    },
                    "profile": { "smartPickerTarget": false }
                  }
                }
            """.trimIndent(),
            productionDefaults = true,
        )

        assertFalse(config.aiEnabled)
        assertFalse(config.global.workoutPrograms)
        assertFalse(config.global.workoutTemplates)
        assertFalse(config.global.manualWorkoutBuilder)
        assertTrue(config.home.trainingFreshness)
        assertTrue(config.history.tokenSystem)
        assertTrue(config.history.weeklyMuscleTargets)
        assertFalse(config.library.exerciseFamily)
        assertFalse(config.profile.smartPickerTarget)
    }

    @Test
    fun developmentDefaults_keepTheExistingFullSurface() {
        val config = FeatureConfigLoader.fromJson(
            json = """{ "schemaVersion": 1, "releaseName": "debug" }""",
            productionDefaults = false,
        )

        assertTrue(config.aiEnabled)
        assertTrue(config.global.workoutPrograms)
        assertTrue(config.global.workoutTemplates)
        assertTrue(config.home.trainingFreshness)
        assertTrue(config.history.tokenSystem)
        assertTrue(config.history.weeklyMuscleTargets)
        assertTrue(config.library.exerciseFamily)
    }

    @Test
    fun featureFlagOverrides_roundTripAllFlagsAndPruneMatchingDefaults() {
        val base = FeatureConfigLoader.fromJson(
            File("src/zstore/assets/feature-config.zstore.json").readText(),
            productionDefaults = true,
        )
        var overrides = emptyMap<FeatureFlagKey, Boolean>()

        // Flip every single flag away from its default and verify applyOverrides reflects every flip
        FeatureFlagKey.entries.forEach { flag ->
            val flipped = !flag.read(base)
            overrides = computeUpdatedFeatureFlagOverrides(base, overrides, flag, flipped)
        }
        assertTrue(overrides.size == FeatureFlagKey.entries.size)
        val allFlipped = base.applyOverrides(overrides)
        FeatureFlagKey.entries.forEach { flag ->
            assertTrue(
                "Expected ${flag.storageKey} to be flipped",
                flag.read(allFlipped) == !flag.read(base),
            )
        }

        // Flip every flag back to its default and verify overrides become empty
        FeatureFlagKey.entries.forEach { flag ->
            val defaultVal = flag.read(base)
            overrides = computeUpdatedFeatureFlagOverrides(base, overrides, flag, defaultVal)
        }
        assertTrue(overrides.isEmpty())
        val restored = base.applyOverrides(overrides)
        assertTrue(restored == base)
    }

    @Test
    fun historyFeatureVisibility_gatesMuscleIndexMovementBalanceAndSubcardsIndependently() {
        val base = FeatureConfigLoader.fromJson(
            File("src/zstore/assets/feature-config.zstore.json").readText(),
            productionDefaults = true,
        )
        // Exact user repro: Overview Dashboard + Advanced Stats enabled, Muscle Index & Movement Balance left OFF
        val config = base.applyOverrides(
            mapOf(
                FeatureFlagKey.HISTORY_OVERVIEW_DASHBOARD to true,
                FeatureFlagKey.HISTORY_ADVANCED_STATS to true,
            ),
        )
        val visibility = resolveHistoryFeatureVisibility(config, devInSessionBountiesEnabled = true)
        assertTrue(visibility.overviewDashboard)
        assertTrue(visibility.advancedStats)
        assertTrue(visibility.workouts)
        assertTrue(visibility.tokenSystem)
        assertTrue(visibility.weeklyMuscleTargets)
        assertFalse(visibility.muscleIndex)
        assertFalse(visibility.movementBalance)
        assertFalse(visibility.bountyCards)

        // Turning off tokenSystem, weeklyMuscleTargets, workouts, advancedStats hides each while dashboard stays on
        val stripped = config.applyOverrides(
            mapOf(
                FeatureFlagKey.HISTORY_TOKEN_SYSTEM to false,
                FeatureFlagKey.HISTORY_WEEKLY_MUSCLE_TARGETS to false,
                FeatureFlagKey.HISTORY_WORKOUTS to false,
                FeatureFlagKey.HISTORY_ADVANCED_STATS to false,
            ),
        )
        val strippedVisibility = resolveHistoryFeatureVisibility(stripped, devInSessionBountiesEnabled = true)
        assertTrue(strippedVisibility.overviewDashboard)
        assertFalse(strippedVisibility.tokenSystem)
        assertFalse(strippedVisibility.weeklyMuscleTargets)
        assertFalse(strippedVisibility.workouts)
        assertFalse(strippedVisibility.advancedStats)

        // Turning off overviewDashboard cascades off dependent subcards even if individually true
        val dashboardOff = base.applyOverrides(
            mapOf(
                FeatureFlagKey.HISTORY_OVERVIEW_DASHBOARD to false,
                FeatureFlagKey.HISTORY_ADVANCED_STATS to true,
                FeatureFlagKey.HISTORY_MUSCLE_INDEX to true,
                FeatureFlagKey.HISTORY_MOVEMENT_BALANCE to true,
                FeatureFlagKey.HISTORY_BOUNTY_CARDS to true,
            ),
        )
        val offVisibility = resolveHistoryFeatureVisibility(dashboardOff, devInSessionBountiesEnabled = true)
        assertFalse(offVisibility.overviewDashboard)
        assertFalse(offVisibility.advancedStats)
        assertFalse(offVisibility.muscleIndex)
        assertFalse(offVisibility.movementBalance)
        assertFalse(offVisibility.bountyCards)
    }

    @Test
    fun screenFeatureVisibility_honorsGlobalMasterSwitchesAndPerScreenToggles() {
        val full = FeatureConfigLoader.fromJson("""{ "schemaVersion": 1, "releaseName": "debug" }""", productionDefaults = false)

        // Home: global switches override screen switches; per-screen flags hide cards independently
        val homeRestricted = full.applyOverrides(
            mapOf(
                FeatureFlagKey.GLOBAL_WORKOUT_PROGRAMS to false,
                FeatureFlagKey.GLOBAL_WORKOUT_TEMPLATES to false,
                FeatureFlagKey.GLOBAL_AI to false,
                FeatureFlagKey.HOME_AD_HOC_GENERATOR to false,
                FeatureFlagKey.HOME_TRAINING_FRESHNESS to false,
                FeatureFlagKey.HOME_RECOVERY_STORY to false,
                FeatureFlagKey.HOME_COMPLETION_RECEIPT to false,
            ),
        )
        val homeVis = resolveHomeFeatureVisibility(homeRestricted)
        assertFalse(homeVis.programs)
        assertFalse(homeVis.templates)
        assertFalse(homeVis.dailyCoach)
        assertFalse(homeVis.adHocGenerator)
        assertFalse(homeVis.trainingFreshness)
        assertFalse(homeVis.recoveryStory)
        assertFalse(homeVis.completionReceipt)
        assertTrue(homeVis.useMinimalLayout)

        // Generate: manualBuilder, workoutEditing, customExercises, aiSearch, adHocGenerator each respect flags
        val generateRestricted = full.applyOverrides(
            mapOf(
                FeatureFlagKey.GENERATE_MANUAL_BUILDER to false,
                FeatureFlagKey.GENERATE_WORKOUT_EDITING to false,
                FeatureFlagKey.GENERATE_CUSTOM_EXERCISES to false,
                FeatureFlagKey.GENERATE_AI_SEARCH to false,
                FeatureFlagKey.GENERATE_AD_HOC_GENERATOR to false,
            ),
        )
        val genVis = resolveGenerateFeatureVisibility(generateRestricted)
        assertFalse(genVis.manualBuilder)
        assertFalse(genVis.workoutEditing)
        assertFalse(genVis.customExercises)
        assertFalse(genVis.aiSearch)
        assertFalse(genVis.adHocGenerator)

        // Library: builderAction and templateActions separate cleanly; favorites gates favorite action
        val libRestricted = full.applyOverrides(
            mapOf(
                FeatureFlagKey.GLOBAL_MANUAL_WORKOUT_BUILDER to false,
                FeatureFlagKey.GLOBAL_WORKOUT_TEMPLATES to true,
                FeatureFlagKey.LIBRARY_FAVORITES to false,
            ),
        )
        val libVis = resolveLibraryFeatureVisibility(libRestricted)
        assertFalse(libVis.builderAction)
        assertTrue(libVis.templateActions)
        assertFalse(libVis.favorites)

        // Profile: dataControls toggle hides export/import/delete controls
        val profileRestricted = full.applyOverrides(
            mapOf(
                FeatureFlagKey.PROFILE_DATA_CONTROLS to false,
                FeatureFlagKey.GLOBAL_AI to false,
                FeatureFlagKey.GLOBAL_WORKOUT_PROGRAMS to false,
            ),
        )
        val profileVis = resolveProfileFeatureVisibility(profileRestricted)
        assertFalse(profileVis.dataControls)
        assertFalse(profileVis.aiSettings)
        assertFalse(profileVis.programSettings)
    }
}
