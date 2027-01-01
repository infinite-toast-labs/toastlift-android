package dev.toastlabs.toastlift.config

import android.content.Context
import android.util.Log
import dev.toastlabs.toastlift.BuildConfig
import org.json.JSONObject

/**
 * A deliberately small, build-time selected product surface.
 *
 * The checked-in JSON files are the source of truth. Debug selects the complete
 * development surface; staging and release select the Play Store surface. Keep
 * defaults aligned with [BuildConfig.PRODUCTION_FEATURE_CONFIG] so a malformed
 * asset never accidentally enables AI or program features in production.
 */
data class AppFeatureConfig(
    val releaseName: String,
    val navigation: Navigation = Navigation(),
    val global: Global = Global(),
    val home: Home = Home(),
    val generate: Generate = Generate(),
    val library: Library = Library(),
    val history: History = History(),
    val profile: Profile = Profile(),
) {
    data class Navigation(
        val home: Boolean = true,
        val generate: Boolean = true,
        val explore: Boolean = true,
        val profile: Boolean = true,
    )

    data class Global(
        val ai: Boolean = true,
        val customExercises: Boolean = true,
        val workoutPrograms: Boolean = true,
        val workoutTemplates: Boolean = true,
        val manualWorkoutBuilder: Boolean = true,
        val setEffort: Boolean = true,
    )

    data class Home(
        val adHocGenerator: Boolean = true,
        val trainingFreshness: Boolean = true,
        val recoveryStory: Boolean = true,
        val completionReceipt: Boolean = true,
        val programs: Boolean = true,
        val templates: Boolean = true,
        val dailyCoach: Boolean = true,
    )

    data class Generate(
        val adHocGenerator: Boolean = true,
        val workoutEditing: Boolean = true,
        val swapHistory: Boolean = false,
        val manualBuilder: Boolean = true,
        val savedTemplates: Boolean = true,
        val exerciseTemplates: Boolean = false,
        val customExercises: Boolean = true,
        val aiSearch: Boolean = true,
        val aiDiscovery: Boolean = true,
    )

    data class Library(
        val search: Boolean = true,
        val favorites: Boolean = true,
        val filters: Boolean = true,
        val exerciseFamily: Boolean = true,
        val customExercises: Boolean = true,
        val aiSearch: Boolean = true,
        val aiDiscovery: Boolean = true,
    )

    data class History(
        val workouts: Boolean = true,
        val tokenSystem: Boolean = true,
        val weeklyMuscleTargets: Boolean = true,
        val overviewDashboard: Boolean = true,
        val advancedStats: Boolean = true,
        val muscleIndex: Boolean = true,
        val movementBalance: Boolean = true,
        val bountyCards: Boolean = true,
    )

    data class Profile(
        val aiSettings: Boolean = true,
        val programSettings: Boolean = true,
        val smartPickerTarget: Boolean = true,
        val restTimerSound: Boolean = true,
        val developerSettings: Boolean = true,
        val dataControls: Boolean = true,
    )

    val aiEnabled: Boolean
        get() = global.ai
}

object FeatureConfigLoader {
    private const val tag = "ToastLiftFeatureConfig"

    fun load(context: Context): AppFeatureConfig {
        val config = runCatching {
            context.assets.open(BuildConfig.FEATURE_CONFIG_ASSET)
                .bufferedReader()
                .use { reader -> fromJson(reader.readText(), productionDefaults = BuildConfig.PRODUCTION_FEATURE_CONFIG) }
        }.getOrElse { error ->
            Log.e(tag, "Could not load ${BuildConfig.FEATURE_CONFIG_ASSET}; using safe defaults.", error)
            defaults(production = BuildConfig.PRODUCTION_FEATURE_CONFIG)
        }
        Log.i(
            tag,
            "Loaded ${BuildConfig.FEATURE_CONFIG_ASSET}: ${config.releaseName}; " +
                "ai=${config.aiEnabled}, programs=${config.global.workoutPrograms}, templates=${config.global.workoutTemplates}",
        )
        return config
    }

    internal fun fromJson(json: String, productionDefaults: Boolean): AppFeatureConfig {
        val root = JSONObject(json)
        require(root.optInt("schemaVersion") == 1) { "Unsupported feature config schema." }
        val fallback = defaults(productionDefaults)
        val navigation = root.objectOrEmpty("navigation")
        val global = root.objectOrEmpty("global")
        val screens = root.objectOrEmpty("screens")
        val home = screens.objectOrEmpty("home")
        val generate = screens.objectOrEmpty("generate")
        val explore = screens.objectOrEmpty("explore")
        val library = explore.objectOrEmpty("library")
        val history = explore.objectOrEmpty("history")
        val profile = screens.objectOrEmpty("profile")

        return AppFeatureConfig(
            releaseName = root.optString("releaseName").ifBlank { fallback.releaseName },
            navigation = AppFeatureConfig.Navigation(
                home = navigation.boolean("home", fallback.navigation.home),
                generate = navigation.boolean("generate", fallback.navigation.generate),
                explore = navigation.boolean("explore", fallback.navigation.explore),
                profile = navigation.boolean("profile", fallback.navigation.profile),
            ),
            global = AppFeatureConfig.Global(
                ai = global.boolean("ai", fallback.global.ai),
                customExercises = global.boolean("customExercises", fallback.global.customExercises),
                workoutPrograms = global.boolean("workoutPrograms", fallback.global.workoutPrograms),
                workoutTemplates = global.boolean("workoutTemplates", fallback.global.workoutTemplates),
                setEffort = global.boolean("setEffort", fallback.global.setEffort),
                manualWorkoutBuilder = global.boolean("manualWorkoutBuilder", fallback.global.manualWorkoutBuilder),
            ),
            home = AppFeatureConfig.Home(
                adHocGenerator = home.boolean("adHocGenerator", fallback.home.adHocGenerator),
                trainingFreshness = home.boolean("trainingFreshness", fallback.home.trainingFreshness),
                recoveryStory = home.boolean("recoveryStory", fallback.home.recoveryStory),
                completionReceipt = home.boolean("completionReceipt", fallback.home.completionReceipt),
                programs = home.boolean("programs", fallback.home.programs),
                templates = home.boolean("templates", fallback.home.templates),
                dailyCoach = home.boolean("dailyCoach", fallback.home.dailyCoach),
            ),
            generate = AppFeatureConfig.Generate(
                adHocGenerator = generate.boolean("adHocGenerator", fallback.generate.adHocGenerator),
                workoutEditing = generate.boolean("workoutEditing", fallback.generate.workoutEditing),
                swapHistory = generate.boolean("swapHistory", fallback.generate.swapHistory),
                manualBuilder = generate.boolean("manualBuilder", fallback.generate.manualBuilder),
                exerciseTemplates = generate.boolean("exerciseTemplates", fallback.generate.exerciseTemplates),
                savedTemplates = generate.boolean("savedTemplates", fallback.generate.savedTemplates),
                customExercises = generate.boolean("customExercises", fallback.generate.customExercises),
                aiSearch = generate.boolean("aiSearch", fallback.generate.aiSearch),
                aiDiscovery = generate.boolean("aiDiscovery", fallback.generate.aiDiscovery),
            ),
            library = AppFeatureConfig.Library(
                search = library.boolean("search", fallback.library.search),
                favorites = library.boolean("favorites", fallback.library.favorites),
                filters = library.boolean("filters", fallback.library.filters),
                exerciseFamily = library.boolean("exerciseFamily", fallback.library.exerciseFamily),
                customExercises = library.boolean("customExercises", fallback.library.customExercises),
                aiSearch = library.boolean("aiSearch", fallback.library.aiSearch),
                aiDiscovery = library.boolean("aiDiscovery", fallback.library.aiDiscovery),
            ),
            history = AppFeatureConfig.History(
                workouts = history.boolean("workouts", fallback.history.workouts),
                tokenSystem = history.boolean("tokenSystem", fallback.history.tokenSystem),
                weeklyMuscleTargets = history.boolean("weeklyMuscleTargets", fallback.history.weeklyMuscleTargets),
                overviewDashboard = history.boolean("overviewDashboard", fallback.history.overviewDashboard),
                advancedStats = history.boolean("advancedStats", fallback.history.advancedStats),
                muscleIndex = history.boolean("muscleIndex", fallback.history.muscleIndex),
                movementBalance = history.boolean("movementBalance", fallback.history.movementBalance),
                bountyCards = history.boolean("bountyCards", fallback.history.bountyCards),
            ),
            profile = AppFeatureConfig.Profile(
                aiSettings = profile.boolean("aiSettings", fallback.profile.aiSettings),
                programSettings = profile.boolean("programSettings", fallback.profile.programSettings),
                smartPickerTarget = profile.boolean("smartPickerTarget", fallback.profile.smartPickerTarget),
                restTimerSound = profile.boolean("restTimerSound", fallback.profile.restTimerSound),
                developerSettings = profile.boolean("developerSettings", fallback.profile.developerSettings),
                dataControls = profile.boolean("dataControls", fallback.profile.dataControls),
            ),
        )
    }

    private fun JSONObject.objectOrEmpty(name: String): JSONObject = optJSONObject(name) ?: JSONObject()

    private fun JSONObject.boolean(name: String, defaultValue: Boolean): Boolean =
        if (has(name)) optBoolean(name, defaultValue) else defaultValue

    private fun defaults(production: Boolean): AppFeatureConfig {
        if (!production) return AppFeatureConfig(releaseName = "development")
        return AppFeatureConfig(
            releaseName = "safe-production-defaults",
            global = AppFeatureConfig.Global(
                ai = false,
                customExercises = false,
                workoutPrograms = false,
                workoutTemplates = false,
                manualWorkoutBuilder = false,
                setEffort = false,
            ),
            home = AppFeatureConfig.Home(
                recoveryStory = false,
                programs = false,
                templates = false,
                dailyCoach = false,
            ),
            generate = AppFeatureConfig.Generate(
                manualBuilder = false,
                savedTemplates = false,
                customExercises = false,
                aiSearch = false,
                aiDiscovery = false,
            ),
            library = AppFeatureConfig.Library(
                exerciseFamily = false,
                customExercises = false,
                aiSearch = false,
                aiDiscovery = false,
            ),
            history = AppFeatureConfig.History(
                overviewDashboard = false,
                advancedStats = false,
                muscleIndex = false,
                movementBalance = false,
                bountyCards = false,
            ),
            profile = AppFeatureConfig.Profile(
                aiSettings = false,
                programSettings = false,
                smartPickerTarget = false,
                restTimerSound = false,
                developerSettings = false,
            ),
        )
    }
}

enum class FeatureFlagSection(
    val title: String,
    val subtitle: String,
) {
    GLOBAL("Global", "Master switches that gate major capabilities across screens"),
    HOME("Today", "Cards and workflows shown on the Today screen"),
    GENERATE("Generate & Plan", "Workout builder, saved templates, and AI assistance"),
    LIBRARY("Exercise Library", "Search, filters, family explorer, and AI discovery"),
    HISTORY("History", "Dashboard, stats, targets, tokens, and bounty cards"),
    PROFILE("Profile & Settings", "Settings sections and experimental developer controls"),
    NAVIGATION("Navigation", "Top-level navigation tabs"),
}

enum class FeatureFlagKey(
    val storageKey: String,
    val section: FeatureFlagSection,
    val label: String,
    val description: String,
    val read: (AppFeatureConfig) -> Boolean,
    val write: (AppFeatureConfig, Boolean) -> AppFeatureConfig,
) {
    GLOBAL_AI(
        storageKey = "global.ai",
        section = FeatureFlagSection.GLOBAL,
        label = "AI Features",
        description = "Master switch for AI search, custom exercise generation, and daily coach.",
        read = { it.global.ai },
        write = { cfg, v -> cfg.copy(global = cfg.global.copy(ai = v)) },
    ),
    GLOBAL_CUSTOM_EXERCISES(
        storageKey = "global.customExercises",
        section = FeatureFlagSection.GLOBAL,
        label = "Custom Exercises",
        description = "Allow creating and using user-defined exercises.",
        read = { it.global.customExercises },
        write = { cfg, v -> cfg.copy(global = cfg.global.copy(customExercises = v)) },
    ),
    GLOBAL_WORKOUT_PROGRAMS(
        storageKey = "global.workoutPrograms",
        section = FeatureFlagSection.GLOBAL,
        label = "Workout Programs",
        description = "Master switch for multi-week structured training programs.",
        read = { it.global.workoutPrograms },
        write = { cfg, v -> cfg.copy(global = cfg.global.copy(workoutPrograms = v)) },
    ),
    GLOBAL_WORKOUT_TEMPLATES(
        storageKey = "global.workoutTemplates",
        section = FeatureFlagSection.GLOBAL,
        label = "Workout Templates",
        description = "Master switch for saving and reusing workout templates.",
        read = { it.global.workoutTemplates },
        write = { cfg, v -> cfg.copy(global = cfg.global.copy(workoutTemplates = v)) },
    ),
    GLOBAL_MANUAL_WORKOUT_BUILDER(
        storageKey = "global.manualWorkoutBuilder",
        section = FeatureFlagSection.GLOBAL,
        label = "Manual Workout Builder",
        description = "Master switch for building custom workouts manually.",
        read = { it.global.manualWorkoutBuilder },
        write = { cfg, v -> cfg.copy(global = cfg.global.copy(manualWorkoutBuilder = v)) },
    ),

    HOME_AD_HOC_GENERATOR(
        storageKey = "screens.home.adHocGenerator",
        section = FeatureFlagSection.HOME,
        label = "Ad-Hoc Generator",
        description = "Generate quick workouts directly from Today.",
        read = { it.home.adHocGenerator },
        write = { cfg, v -> cfg.copy(home = cfg.home.copy(adHocGenerator = v)) },
    ),
    HOME_TRAINING_FRESHNESS(
        storageKey = "screens.home.trainingFreshness",
        section = FeatureFlagSection.HOME,
        label = "Training Freshness",
        description = "Show muscle readiness and freshness insights on Today.",
        read = { it.home.trainingFreshness },
        write = { cfg, v -> cfg.copy(home = cfg.home.copy(trainingFreshness = v)) },
    ),
    HOME_RECOVERY_STORY(
        storageKey = "screens.home.recoveryStory",
        section = FeatureFlagSection.HOME,
        label = "Recovery Story",
        description = "Show expanded recovery narrative cards on Today.",
        read = { it.home.recoveryStory },
        write = { cfg, v -> cfg.copy(home = cfg.home.copy(recoveryStory = v)) },
    ),
    HOME_COMPLETION_RECEIPT(
        storageKey = "screens.home.completionReceipt",
        section = FeatureFlagSection.HOME,
        label = "Completion Receipt",
        description = "Show post-workout completion recap and receipt on Today.",
        read = { it.home.completionReceipt },
        write = { cfg, v -> cfg.copy(home = cfg.home.copy(completionReceipt = v)) },
    ),
    HOME_PROGRAMS(
        storageKey = "screens.home.programs",
        section = FeatureFlagSection.HOME,
        label = "Programs on Today",
        description = "Show active program cards and schedule on Today (requires Global -> Workout Programs).",
        read = { it.home.programs },
        write = { cfg, v -> cfg.copy(home = cfg.home.copy(programs = v)) },
    ),
    HOME_TEMPLATES(
        storageKey = "screens.home.templates",
        section = FeatureFlagSection.HOME,
        label = "Templates on Today",
        description = "Show saved workout templates on Today (requires Global -> Workout Templates).",
        read = { it.home.templates },
        write = { cfg, v -> cfg.copy(home = cfg.home.copy(templates = v)) },
    ),
    HOME_DAILY_COACH(
        storageKey = "screens.home.dailyCoach",
        section = FeatureFlagSection.HOME,
        label = "Daily Coach",
        description = "Show AI daily coach briefing on Today (requires Global -> AI Features).",
        read = { it.home.dailyCoach },
        write = { cfg, v -> cfg.copy(home = cfg.home.copy(dailyCoach = v)) },
    ),

    GENERATE_AD_HOC_GENERATOR(
        storageKey = "screens.generate.adHocGenerator",
        section = FeatureFlagSection.GENERATE,
        label = "Ad-Hoc Generator",
        description = "Enable workout generation in the Generate tab.",
        read = { it.generate.adHocGenerator },
        write = { cfg, v -> cfg.copy(generate = cfg.generate.copy(adHocGenerator = v)) },
    ),
    GENERATE_WORKOUT_EDITING(
        storageKey = "screens.generate.workoutEditing",
        section = FeatureFlagSection.GENERATE,
        label = "Workout Editing",
        description = "Allow adding and removing exercises in generated workouts.",
        read = { it.generate.workoutEditing },
        write = { cfg, v -> cfg.copy(generate = cfg.generate.copy(workoutEditing = v)) },
    ),
    GENERATE_MANUAL_BUILDER(
        storageKey = "screens.generate.manualBuilder",
        section = FeatureFlagSection.GENERATE,
        label = "Manual Builder",
        description = "Show manual workout builder in Generate (requires Global -> Manual Workout Builder).",
        read = { it.generate.manualBuilder },
        write = { cfg, v -> cfg.copy(generate = cfg.generate.copy(manualBuilder = v)) },
    ),
    GENERATE_EXERCISE_TEMPLATES(
        storageKey = "screens.generate.exerciseTemplates",
        section = FeatureFlagSection.GENERATE,
        label = "Exercise Templates",
        description = "Use ordered exercise lists by split and location with fresh prescriptions.",
        read = { it.generate.exerciseTemplates },
        write = { cfg, v -> cfg.copy(generate = cfg.generate.copy(exerciseTemplates = v)) },
    ),
    GENERATE_SAVED_TEMPLATES(
        storageKey = "screens.generate.savedTemplates",
        section = FeatureFlagSection.GENERATE,
        label = "Saved Templates",
        description = "Save and launch workout templates from Generate (requires Global -> Workout Templates).",
        read = { it.generate.savedTemplates },
        write = { cfg, v -> cfg.copy(generate = cfg.generate.copy(savedTemplates = v)) },
    ),
    GENERATE_CUSTOM_EXERCISES(
        storageKey = "screens.generate.customExercises",
        section = FeatureFlagSection.GENERATE,
        label = "Custom Exercises",
        description = "Create custom exercises from the Generate picker (requires Global -> Custom Exercises).",
        read = { it.generate.customExercises },
        write = { cfg, v -> cfg.copy(generate = cfg.generate.copy(customExercises = v)) },
    ),
    GENERATE_AI_SEARCH(
        storageKey = "screens.generate.aiSearch",
        section = FeatureFlagSection.GENERATE,
        label = "AI Exercise Search",
        description = "Enable AI search in the Generate exercise picker (requires Global -> AI Features).",
        read = { it.generate.aiSearch },
        write = { cfg, v -> cfg.copy(generate = cfg.generate.copy(aiSearch = v)) },
    ),
    GENERATE_AI_DISCOVERY(
        storageKey = "screens.generate.aiDiscovery",
        section = FeatureFlagSection.GENERATE,
        label = "AI Discovery",
        description = "Enable AI exercise discovery suggestions in Generate (requires Global -> AI Features).",
        read = { it.generate.aiDiscovery },
        write = { cfg, v -> cfg.copy(generate = cfg.generate.copy(aiDiscovery = v)) },
    ),

    LIBRARY_SEARCH(
        storageKey = "screens.explore.library.search",
        section = FeatureFlagSection.LIBRARY,
        label = "Exercise Search",
        description = "Enable text search in the Exercise Library.",
        read = { it.library.search },
        write = { cfg, v -> cfg.copy(library = cfg.library.copy(search = v)) },
    ),
    LIBRARY_FAVORITES(
        storageKey = "screens.explore.library.favorites",
        section = FeatureFlagSection.LIBRARY,
        label = "Favorites",
        description = "Enable favoriting and favorites filter in the Exercise Library.",
        read = { it.library.favorites },
        write = { cfg, v -> cfg.copy(library = cfg.library.copy(favorites = v)) },
    ),
    LIBRARY_FILTERS(
        storageKey = "screens.explore.library.filters",
        section = FeatureFlagSection.LIBRARY,
        label = "Filters",
        description = "Enable muscle, equipment, and history filters in the Exercise Library.",
        read = { it.library.filters },
        write = { cfg, v -> cfg.copy(library = cfg.library.copy(filters = v)) },
    ),
    LIBRARY_EXERCISE_FAMILY(
        storageKey = "screens.explore.library.exerciseFamily",
        section = FeatureFlagSection.LIBRARY,
        label = "Exercise Family Explorer",
        description = "Show related exercise family graph and alternatives.",
        read = { it.library.exerciseFamily },
        write = { cfg, v -> cfg.copy(library = cfg.library.copy(exerciseFamily = v)) },
    ),
    LIBRARY_CUSTOM_EXERCISES(
        storageKey = "screens.explore.library.customExercises",
        section = FeatureFlagSection.LIBRARY,
        label = "Custom Exercises",
        description = "Allow adding custom exercises from the Exercise Library (requires Global -> Custom Exercises).",
        read = { it.library.customExercises },
        write = { cfg, v -> cfg.copy(library = cfg.library.copy(customExercises = v)) },
    ),
    LIBRARY_AI_SEARCH(
        storageKey = "screens.explore.library.aiSearch",
        section = FeatureFlagSection.LIBRARY,
        label = "AI Exercise Search",
        description = "Enable AI search in the Exercise Library (requires Global -> AI Features).",
        read = { it.library.aiSearch },
        write = { cfg, v -> cfg.copy(library = cfg.library.copy(aiSearch = v)) },
    ),
    LIBRARY_AI_DISCOVERY(
        storageKey = "screens.explore.library.aiDiscovery",
        section = FeatureFlagSection.LIBRARY,
        label = "AI Discovery",
        description = "Enable AI exercise discovery picks in the Exercise Library (requires Global -> AI Features).",
        read = { it.library.aiDiscovery },
        write = { cfg, v -> cfg.copy(library = cfg.library.copy(aiDiscovery = v)) },
    ),

    HISTORY_WORKOUTS(
        storageKey = "screens.explore.history.workouts",
        section = FeatureFlagSection.HISTORY,
        label = "Workouts History",
        description = "Show logged workouts in History.",
        read = { it.history.workouts },
        write = { cfg, v -> cfg.copy(history = cfg.history.copy(workouts = v)) },
    ),
    HISTORY_TOKEN_SYSTEM(
        storageKey = "screens.explore.history.tokenSystem",
        section = FeatureFlagSection.HISTORY,
        label = "Token System (TL Coins)",
        description = "Show adherence currency balance and trend card in History.",
        read = { it.history.tokenSystem },
        write = { cfg, v -> cfg.copy(history = cfg.history.copy(tokenSystem = v)) },
    ),
    HISTORY_WEEKLY_MUSCLE_TARGETS(
        storageKey = "screens.explore.history.weeklyMuscleTargets",
        section = FeatureFlagSection.HISTORY,
        label = "Weekly Muscle Targets",
        description = "Show weekly muscle set targets card in History.",
        read = { it.history.weeklyMuscleTargets },
        write = { cfg, v -> cfg.copy(history = cfg.history.copy(weeklyMuscleTargets = v)) },
    ),
    HISTORY_OVERVIEW_DASHBOARD(
        storageKey = "screens.explore.history.overviewDashboard",
        section = FeatureFlagSection.HISTORY,
        label = "Overview Dashboard & Calendar",
        description = "Enable full History dashboard with calendar, streaks, milestones, and rich workout cards.",
        read = { it.history.overviewDashboard },
        write = { cfg, v -> cfg.copy(history = cfg.history.copy(overviewDashboard = v)) },
    ),
    HISTORY_ADVANCED_STATS(
        storageKey = "screens.explore.history.advancedStats",
        section = FeatureFlagSection.HISTORY,
        label = "Advanced Stats",
        description = "Show advanced volume, streak, and milestone cards (requires Overview Dashboard).",
        read = { it.history.advancedStats },
        write = { cfg, v -> cfg.copy(history = cfg.history.copy(advancedStats = v)) },
    ),
    HISTORY_MUSCLE_INDEX(
        storageKey = "screens.explore.history.muscleIndex",
        section = FeatureFlagSection.HISTORY,
        label = "Muscle Index",
        description = "Show historical muscle exposure breakdown card (requires Overview Dashboard).",
        read = { it.history.muscleIndex },
        write = { cfg, v -> cfg.copy(history = cfg.history.copy(muscleIndex = v)) },
    ),
    HISTORY_MOVEMENT_BALANCE(
        storageKey = "screens.explore.history.movementBalance",
        section = FeatureFlagSection.HISTORY,
        label = "Movement Balance",
        description = "Show movement pattern, plane, and laterality balance card (requires Overview Dashboard).",
        read = { it.history.movementBalance },
        write = { cfg, v -> cfg.copy(history = cfg.history.copy(movementBalance = v)) },
    ),
    HISTORY_BOUNTY_CARDS(
        storageKey = "screens.explore.history.bountyCards",
        section = FeatureFlagSection.HISTORY,
        label = "Bounty Cards",
        description = "Show earned in-session bounty cards in History (requires Overview Dashboard).",
        read = { it.history.bountyCards },
        write = { cfg, v -> cfg.copy(history = cfg.history.copy(bountyCards = v)) },
    ),

    PROFILE_AI_SETTINGS(
        storageKey = "screens.profile.aiSettings",
        section = FeatureFlagSection.PROFILE,
        label = "AI Settings",
        description = "Show AI model selection controls in Settings (requires Global -> AI Features).",
        read = { it.profile.aiSettings },
        write = { cfg, v -> cfg.copy(profile = cfg.profile.copy(aiSettings = v)) },
    ),
    PROFILE_PROGRAM_SETTINGS(
        storageKey = "screens.profile.programSettings",
        section = FeatureFlagSection.PROFILE,
        label = "Program Settings",
        description = "Show split program and frequency controls in Settings (requires Global -> Workout Programs).",
        read = { it.profile.programSettings },
        write = { cfg, v -> cfg.copy(profile = cfg.profile.copy(programSettings = v)) },
    ),
    PROFILE_SMART_PICKER_TARGET(
        storageKey = "screens.profile.smartPickerTarget",
        section = FeatureFlagSection.PROFILE,
        label = "Smart Picker Target",
        description = "Show smart picker muscle target selector in Settings.",
        read = { it.profile.smartPickerTarget },
        write = { cfg, v -> cfg.copy(profile = cfg.profile.copy(smartPickerTarget = v)) },
    ),
    PROFILE_REST_TIMER_SOUND(
        storageKey = "screens.profile.restTimerSound",
        section = FeatureFlagSection.PROFILE,
        label = "Rest Timer Sound",
        description = "Show the rest timer sound switch and Android sound settings.",
        read = { it.profile.restTimerSound },
        write = { cfg, v -> cfg.copy(profile = cfg.profile.copy(restTimerSound = v)) },
    ),
    PROFILE_DEVELOPER_SETTINGS(
        storageKey = "screens.profile.developerSettings",
        section = FeatureFlagSection.PROFILE,
        label = "Experimental Dev Controls Card",
        description = "Show the legacy in-Settings experimental toggles (A/B flags, fruit icons, swipe-complete, bounties).",
        read = { it.profile.developerSettings },
        write = { cfg, v -> cfg.copy(profile = cfg.profile.copy(developerSettings = v)) },
    ),
    PROFILE_DATA_CONTROLS(
        storageKey = "screens.profile.dataControls",
        section = FeatureFlagSection.PROFILE,
        label = "Data & Privacy Controls",
        description = "Show export, import, and delete data controls in Settings.",
        read = { it.profile.dataControls },
        write = { cfg, v -> cfg.copy(profile = cfg.profile.copy(dataControls = v)) },
    ),

    NAV_HOME(
        storageKey = "navigation.home",
        section = FeatureFlagSection.NAVIGATION,
        label = "Today Tab",
        description = "Show the Today tab in bottom navigation.",
        read = { it.navigation.home },
        write = { cfg, v -> cfg.copy(navigation = cfg.navigation.copy(home = v)) },
    ),
    NAV_GENERATE(
        storageKey = "navigation.generate",
        section = FeatureFlagSection.NAVIGATION,
        label = "Generate Tab",
        description = "Show the Generate / Plan tab in bottom navigation.",
        read = { it.navigation.generate },
        write = { cfg, v -> cfg.copy(navigation = cfg.navigation.copy(generate = v)) },
    ),
    NAV_EXPLORE(
        storageKey = "navigation.explore",
        section = FeatureFlagSection.NAVIGATION,
        label = "History Tab",
        description = "Show the History / Explore tab in bottom navigation.",
        read = { it.navigation.explore },
        write = { cfg, v -> cfg.copy(navigation = cfg.navigation.copy(explore = v)) },
    ),
    NAV_PROFILE(
        storageKey = "navigation.profile",
        section = FeatureFlagSection.NAVIGATION,
        label = "Profile Navigation Flag",
        description = "Mark profile navigation surface as enabled in feature config.",
        read = { it.navigation.profile },
        write = { cfg, v -> cfg.copy(navigation = cfg.navigation.copy(profile = v)) },
    ),
    ;

    companion object {
        private val byStorageKey = entries.associateBy { it.storageKey }

        fun fromStorageKey(key: String): FeatureFlagKey? = byStorageKey[key]
    }
}

fun AppFeatureConfig.applyOverrides(overrides: Map<FeatureFlagKey, Boolean>): AppFeatureConfig {
    if (overrides.isEmpty()) return this
    return overrides.entries.fold(this) { config, (flag, value) -> flag.write(config, value) }
}

internal fun computeUpdatedFeatureFlagOverrides(
    defaults: AppFeatureConfig,
    currentOverrides: Map<FeatureFlagKey, Boolean>,
    flag: FeatureFlagKey,
    enabled: Boolean,
): Map<FeatureFlagKey, Boolean> {
    val updated = currentOverrides.toMutableMap()
    if (flag.read(defaults) == enabled) {
        updated.remove(flag)
    } else {
        updated[flag] = enabled
    }
    return updated.toMap()
}

internal class FeatureFlagOverrideStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(): Map<FeatureFlagKey, Boolean> {
        val result = linkedMapOf<FeatureFlagKey, Boolean>()
        prefs.all.forEach { (key, value) ->
            val flag = FeatureFlagKey.fromStorageKey(key) ?: return@forEach
            if (value is Boolean) {
                result[flag] = value
            }
        }
        return result
    }

    fun save(overrides: Map<FeatureFlagKey, Boolean>) {
        val editor = prefs.edit().clear()
        overrides.forEach { (flag, enabled) ->
            editor.putBoolean(flag.storageKey, enabled)
        }
        editor.apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val PREFS_NAME = "toastlift_feature_flag_overrides"
    }
}


data class HomeFeatureVisibility(
    val adHocGenerator: Boolean,
    val trainingFreshness: Boolean,
    val recoveryStory: Boolean,
    val completionReceipt: Boolean,
    val programs: Boolean,
    val templates: Boolean,
    val dailyCoach: Boolean,
    val manualBuilderEntry: Boolean,
) {
    val useMinimalLayout: Boolean
        get() = !programs && !templates
}

data class GenerateFeatureVisibility(
    val adHocGenerator: Boolean,
    val workoutEditing: Boolean,
    val manualBuilder: Boolean,
    val savedTemplates: Boolean,
    val customExercises: Boolean,
    val aiSearch: Boolean,
    val aiDiscovery: Boolean,
) {
    val useMinimalLayout: Boolean
        get() = !manualBuilder && !savedTemplates && !customExercises && !workoutEditing
}

data class LibraryFeatureVisibility(
    val search: Boolean,
    val favorites: Boolean,
    val filters: Boolean,
    val exerciseFamily: Boolean,
    val customExercises: Boolean,
    val aiSearch: Boolean,
    val aiDiscovery: Boolean,
    val builderAction: Boolean,
    val templateActions: Boolean,
)

data class HistoryFeatureVisibility(
    val overviewDashboard: Boolean,
    val workouts: Boolean,
    val tokenSystem: Boolean,
    val weeklyMuscleTargets: Boolean,
    val advancedStats: Boolean,
    val muscleIndex: Boolean,
    val movementBalance: Boolean,
    val bountyCards: Boolean,
)

data class ProfileFeatureVisibility(
    val aiSettings: Boolean,
    val programSettings: Boolean,
    val smartPickerTarget: Boolean,
    val restTimerSound: Boolean,
    val developerSettings: Boolean,
    val dataControls: Boolean,
)

internal fun resolveHomeFeatureVisibility(features: AppFeatureConfig): HomeFeatureVisibility =
    HomeFeatureVisibility(
        adHocGenerator = features.home.adHocGenerator,
        trainingFreshness = features.home.trainingFreshness,
        recoveryStory = features.home.recoveryStory,
        completionReceipt = features.home.completionReceipt,
        programs = features.global.workoutPrograms && features.home.programs,
        templates = features.global.workoutTemplates && features.home.templates,
        dailyCoach = features.aiEnabled && features.home.dailyCoach,
        manualBuilderEntry = features.global.manualWorkoutBuilder && features.generate.manualBuilder,
    )

internal fun resolveGenerateFeatureVisibility(features: AppFeatureConfig): GenerateFeatureVisibility =
    GenerateFeatureVisibility(
        adHocGenerator = features.generate.adHocGenerator,
        workoutEditing = features.generate.workoutEditing,
        manualBuilder = features.global.manualWorkoutBuilder && features.generate.manualBuilder,
        savedTemplates = features.global.workoutTemplates && features.generate.savedTemplates,
        customExercises = features.global.customExercises && features.generate.customExercises,
        aiSearch = features.aiEnabled && features.generate.aiSearch,
        aiDiscovery = features.aiEnabled && features.generate.aiDiscovery,
    )

internal fun resolveLibraryFeatureVisibility(features: AppFeatureConfig): LibraryFeatureVisibility =
    LibraryFeatureVisibility(
        search = features.library.search,
        favorites = features.library.favorites,
        filters = features.library.filters,
        exerciseFamily = features.library.exerciseFamily,
        customExercises = features.global.customExercises && features.library.customExercises,
        aiSearch = features.aiEnabled && features.library.aiSearch,
        aiDiscovery = features.aiEnabled && features.library.aiDiscovery,
        builderAction = features.global.manualWorkoutBuilder && features.generate.manualBuilder,
        templateActions = features.global.workoutTemplates,
    )

internal fun resolveHistoryFeatureVisibility(
    features: AppFeatureConfig,
    devInSessionBountiesEnabled: Boolean,
): HistoryFeatureVisibility =
    HistoryFeatureVisibility(
        overviewDashboard = features.history.overviewDashboard,
        workouts = features.history.workouts,
        tokenSystem = features.history.tokenSystem,
        weeklyMuscleTargets = features.history.weeklyMuscleTargets,
        advancedStats = features.history.overviewDashboard && features.history.advancedStats,
        muscleIndex = features.history.overviewDashboard && features.history.muscleIndex,
        movementBalance = features.history.overviewDashboard && features.history.movementBalance,
        bountyCards = features.history.overviewDashboard && features.history.bountyCards && devInSessionBountiesEnabled,
    )

internal fun resolveProfileFeatureVisibility(features: AppFeatureConfig): ProfileFeatureVisibility =
    ProfileFeatureVisibility(
        aiSettings = features.aiEnabled && features.profile.aiSettings,
        programSettings = features.global.workoutPrograms && features.profile.programSettings,
        smartPickerTarget = features.profile.smartPickerTarget,
        restTimerSound = features.profile.restTimerSound,
        developerSettings = features.profile.developerSettings,
        dataControls = features.profile.dataControls,
    )
