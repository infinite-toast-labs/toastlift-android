package dev.toastlabs.toastlift.data

import android.content.Context
import dev.toastlabs.toastlift.BuildConfig
import dev.toastlabs.toastlift.config.AppFeatureConfig
import dev.toastlabs.toastlift.config.FeatureConfigLoader
import dev.toastlabs.toastlift.config.FeatureFlagOverrideStore
import dev.toastlabs.toastlift.config.applyOverrides

private const val ZSTORE_GEMINI_MODEL = "gemini-3.5-flash-lite"

class AppContainer(
    context: Context,
    val dataEnvironment: DataEnvironment = DataEnvironment.real(),
) {
    val defaultFeatureConfig: AppFeatureConfig = FeatureConfigLoader.load(context.applicationContext)
    internal val featureFlagOverrideStore = FeatureFlagOverrideStore(context.applicationContext)
    var featureConfig: AppFeatureConfig = defaultFeatureConfig.applyOverrides(featureFlagOverrideStore.load())

    internal val toastLiftDatabase = ToastLiftDatabase(
        context = context.applicationContext,
        databaseFileOverride = dataEnvironment.databaseFile,
    )

    internal val hostSyncCredentials = HostSyncCredentialsStore(context.applicationContext)
    internal val exerciseTemplates = ExerciseTemplateStore(
        database = toastLiftDatabase,
        onMutated = { hostSnapshotSyncClient.enqueueUpload("template_changed") },
    )
    val catalogRepository = CatalogRepository(toastLiftDatabase)
    internal val geminiSearchCredentials = GeminiSearchCredentials(context.applicationContext)
    internal val exerciseDescriptionService = if (BuildConfig.BUILD_TYPE == "zstore") {
        ExerciseDescriptionService(
            catalogRepository = catalogRepository,
            remoteGenerator = object : ExerciseDescriptionRemoteGenerator {
                override val generationModel: String = ZSTORE_GEMINI_MODEL
                override val generationPromptVersion: String = EXERCISE_DESCRIPTION_PROMPT_VERSION
                override fun generate(
                    detail: ExerciseDetail,
                    nearbyExercises: List<ExerciseSummary>,
                ): GeneratedExerciseDescriptionContent = GeminiExerciseDescriptionRemoteGenerator(
                    apiKey = geminiSearchCredentials.read().orEmpty(),
                    model = ZSTORE_GEMINI_MODEL,
                ).generate(detail, nearbyExercises)
            },
        )
    } else {
        ExerciseDescriptionService(catalogRepository)
    }
    val userRepository = UserRepository(toastLiftDatabase)
    val customExerciseRepository = CustomExerciseRepository(
        context = context.applicationContext,
        database = toastLiftDatabase,
        catalogRepository = catalogRepository,
        userRepository = userRepository,
        metadataGeneratorFactory = if (BuildConfig.BUILD_TYPE == "zstore") {
            {
                GeminiExerciseMetadataGenerator(
                    apiKey = geminiSearchCredentials.read().orEmpty(),
                    model = ZSTORE_GEMINI_MODEL,
                )
            }
        } else {
            ::createExerciseMetadataGeneratorForOption
        },
    )
    val personalDataImporter = PersonalDataImporter(toastLiftDatabase, customExerciseRepository)
    internal val hostSnapshotSyncClient: HostSnapshotSyncClient by lazy {
        HostSnapshotSyncClient(
            credentials = hostSyncCredentials,
            exportPayload = {
                userRepository.exportPersonalDataJson(
                    customExercises = customExerciseRepository.exportCustomExercisesJson(),
                )
            },
            hasProfile = { userRepository.loadProfile() != null },
            retryScheduler = JobSchedulerHostSyncRetryScheduler(context.applicationContext),
        )
    }
    internal val liveWorkoutSyncClient: LiveWorkoutSyncClient by lazy {
        LiveWorkoutSyncClient(
            credentials = hostSyncCredentials,
            resolveLocationName = { locationModeId ->
                runCatching {
                    userRepository.loadLocationModes()
                        .firstOrNull { it.id == locationModeId }
                        ?.displayName
                }.getOrNull()
            },
            resolveLoadUnit = {
                runCatching { userRepository.loadProfile()?.units }.getOrNull()
                    ?.takeIf { it.isNotBlank() }
                    ?: "imperial"
            },
        ).also { client ->
            client.startNetworkMonitoring(context.applicationContext)
        }
    }
    internal val exerciseDiscoveryService = ExerciseDiscoveryService()
    internal val exerciseAiSearchService = if (BuildConfig.BUILD_TYPE == "zstore") {
        ExerciseAiSearchService(object : ExerciseAiSearchRemoteGenerator {
            override val model = ZSTORE_GEMINI_MODEL
            override fun generate(prompt: String): String = GeminiExerciseAiSearchRemoteGenerator(
                apiKey = geminiSearchCredentials.read().orEmpty(),
                configuredModel = model,
            ).generate(prompt)
        })
    } else ExerciseAiSearchService()
    val experimentRepository = ExperimentRepository(toastLiftDatabase)
    val workoutRepository = WorkoutRepository(toastLiftDatabase, catalogRepository)
    val restTimerNotifier = RestTimerNotifier(context.applicationContext).also { it.ensureNotificationChannel() }
    val workoutNotificationNotifier = WorkoutNotificationNotifier(context.applicationContext).also { it.ensureNotificationChannel() }
    val generatorRepository = GeneratorRepository(toastLiftDatabase, userRepository)
    val programRepository = ProgramRepository(toastLiftDatabase)
    val dailyCoachService = DailyCoachService(
        userRepository = userRepository,
        workoutRepository = workoutRepository,
        programRepository = programRepository,
        catalogRepository = catalogRepository,
    )
    val programEngine by lazy {
        ProgramEngine(
            programRepository = programRepository,
            generatorRepository = generatorRepository,
            userRepository = userRepository,
            toastLiftDatabase = toastLiftDatabase,
        )
    }
    val reviewEngine by lazy { ReviewEngine(programRepository) }
}
