package dev.toastlabs.toastlift.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import dev.toastlabs.toastlift.BuildConfig
import dev.toastlabs.toastlift.config.FeatureFlagKey
import dev.toastlabs.toastlift.config.applyOverrides
import dev.toastlabs.toastlift.config.computeUpdatedFeatureFlagOverrides
import dev.toastlabs.toastlift.data.ActiveSession
import dev.toastlabs.toastlift.data.AbandonedWorkoutSummary
import dev.toastlabs.toastlift.data.AdherenceCurrencyTrend
import dev.toastlabs.toastlift.data.AppContainer
import dev.toastlabs.toastlift.data.ActiveWorkoutBounty
import dev.toastlabs.toastlift.data.EarnedBountyCard
import dev.toastlabs.toastlift.data.CheckpointAction
import dev.toastlabs.toastlift.data.CheckpointResult
import dev.toastlabs.toastlift.data.CompletionReceiptAccountingSnapshot
import dev.toastlabs.toastlift.data.CompletionReceiptAchievementSnapshot
import dev.toastlabs.toastlift.data.CompletionReceiptBridgeSnapshot
import dev.toastlabs.toastlift.data.CompletionReceiptEvidenceSnapshot
import dev.toastlabs.toastlift.data.CompletionReceiptExperimentSnapshot
import dev.toastlabs.toastlift.data.CompletionReceiptExperienceVariant
import dev.toastlabs.toastlift.data.CompletionReceiptHeroSnapshot
import dev.toastlabs.toastlift.data.CompletionReceiptLearningSnapshot
import dev.toastlabs.toastlift.data.CompletionReceiptMeaningKind
import dev.toastlabs.toastlift.data.CompletionReceiptMeaningRowSnapshot
import dev.toastlabs.toastlift.data.CompletionReceiptMeaningSnapshot
import dev.toastlabs.toastlift.data.ActiveExerciseTargetRationale
import dev.toastlabs.toastlift.data.CompletionReceiptOverloadLedgerSnapshot
import dev.toastlabs.toastlift.data.CompletionReceiptSnapshot
import dev.toastlabs.toastlift.data.ExerciseMicroSparkline
import dev.toastlabs.toastlift.data.ExerciseTrendPresentation
import dev.toastlabs.toastlift.data.StrengthHorizonSummary
import dev.toastlabs.toastlift.data.buildActiveExerciseTargetRationale
import dev.toastlabs.toastlift.data.buildCompletionReceiptOverloadLedger
import dev.toastlabs.toastlift.data.buildExerciseMicroSparklines
import dev.toastlabs.toastlift.data.buildExerciseTrendPresentation
import dev.toastlabs.toastlift.data.buildStrengthHorizonSummary
import dev.toastlabs.toastlift.data.CompletionReceiptSplitProgressSnapshot
import dev.toastlabs.toastlift.data.CompletionReceiptStatSnapshot
import dev.toastlabs.toastlift.data.CompletionReceiptStatsRailSnapshot
import dev.toastlabs.toastlift.data.CustomExerciseDraft
import dev.toastlabs.toastlift.data.DailyCoachMessage
import dev.toastlabs.toastlift.data.EquipmentConflictItem
import dev.toastlabs.toastlift.data.AdherenceSessionSignal
import dev.toastlabs.toastlift.data.EvolutionSuggestion
import dev.toastlabs.toastlift.data.ExerciseDetail
import dev.toastlabs.toastlift.data.ExerciseAiSearchResult
import dev.toastlabs.toastlift.data.ExerciseDiscoveryResult
import dev.toastlabs.toastlift.data.ExerciseFamily
import dev.toastlabs.toastlift.data.ExerciseHistoryDetail
import dev.toastlabs.toastlift.data.ExerciseHistoryEntry
import dev.toastlabs.toastlift.data.ExerciseHistorySet
import dev.toastlabs.toastlift.data.ExerciseIntensityCategory
import dev.toastlabs.toastlift.data.ExerciseIntensityFilter
import dev.toastlabs.toastlift.data.resolvedIntensityCategory
import dev.toastlabs.toastlift.data.toHistoryFilter
import dev.toastlabs.toastlift.data.withIntensityCategory
import dev.toastlabs.toastlift.data.ExercisePerformanceStats
import dev.toastlabs.toastlift.data.ExerciseSummary
import dev.toastlabs.toastlift.data.ExerciseVideoLinks
import dev.toastlabs.toastlift.data.FORMULA_A_LOWER_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_A_LOWER_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_A_UPPER_PULL_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_A_UPPER_PULL_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_GLUTES_HAMSTRINGS_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_GLUTES_HAMSTRINGS_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_REAR_SIDE_DELTS_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_REAR_SIDE_DELTS_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_UPPER_CHEST_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_UPPER_CHEST_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.FreshnessPenaltyAdherenceSignal
import dev.toastlabs.toastlift.data.HistoricalExerciseSet
import dev.toastlabs.toastlift.data.HistoryShareFormat
import dev.toastlabs.toastlift.data.HistoryReuseMode
import dev.toastlabs.toastlift.data.HistorySummary
import dev.toastlabs.toastlift.data.LiveSyncUiState
import dev.toastlabs.toastlift.data.HistoryDetail
import dev.toastlabs.toastlift.data.HistoryExerciseDetail
import dev.toastlabs.toastlift.data.HistoryWorkoutMetric
import dev.toastlabs.toastlift.data.LibraryFacets
import dev.toastlabs.toastlift.data.LibraryEquipmentLocation
import dev.toastlabs.toastlift.data.LibraryFilters
import dev.toastlabs.toastlift.data.LocationMode
import dev.toastlabs.toastlift.data.MuscleTargetBucketKey
import dev.toastlabs.toastlift.data.muscleTargetBucketLabel
import dev.toastlabs.toastlift.data.muscleTargetBuckets
import dev.toastlabs.toastlift.data.muscleTargetFilterLabel
import dev.toastlabs.toastlift.data.muscleTargetSubcategories
import dev.toastlabs.toastlift.data.muscleTargetSubcategoriesForBucket
import dev.toastlabs.toastlift.data.muscleTargetSubcategory
import dev.toastlabs.toastlift.data.muscleTargetSubcategoryLabel
import dev.toastlabs.toastlift.data.normalizeMuscleTargetBucketKey
import dev.toastlabs.toastlift.data.normalizeMuscleTargetSubcategoryKey
import dev.toastlabs.toastlift.data.normalizeExerciseNote
import dev.toastlabs.toastlift.data.normalizeExerciseVideoLinkLabel
import dev.toastlabs.toastlift.data.normalizeExerciseVideoLinkUrl
import dev.toastlabs.toastlift.data.normalizeTrainingFreshnessBucketExercises
import dev.toastlabs.toastlift.data.normalizeTrainingFreshnessThresholdDays
import dev.toastlabs.toastlift.data.normalizeWeeklyFrequency
import dev.toastlabs.toastlift.data.normalizeWorkoutDurationMinutes
import dev.toastlabs.toastlift.data.OnboardingDraft
import dev.toastlabs.toastlift.data.PersonalDataExportPayload
import dev.toastlabs.toastlift.data.PendingWorkoutShare
import dev.toastlabs.toastlift.data.PlannedSession
import dev.toastlabs.toastlift.data.PlannedSessionExercise
import dev.toastlabs.toastlift.data.ProgramCheckpoint
import dev.toastlabs.toastlift.data.ProgramCompletionTruth
import dev.toastlabs.toastlift.data.ProgramOverview
import dev.toastlabs.toastlift.data.ProgramSetupDraft
import dev.toastlabs.toastlift.data.ProgramStatus
import dev.toastlabs.toastlift.data.ReadinessContext
import dev.toastlabs.toastlift.data.RecommendationBias
import dev.toastlabs.toastlift.data.pause
import dev.toastlabs.toastlift.data.resume
import dev.toastlabs.toastlift.data.SessionExercise
import dev.toastlabs.toastlift.data.SessionFocus
import dev.toastlabs.toastlift.data.SessionSet
import dev.toastlabs.toastlift.data.SessionStatus
import dev.toastlabs.toastlift.data.SkippedExerciseFeedbackPrompt
import dev.toastlabs.toastlift.data.SmartPickerMuscleTargetOption
import dev.toastlabs.toastlift.data.SfrDebriefExercise
import dev.toastlabs.toastlift.data.SfrTag
import dev.toastlabs.toastlift.data.StrengthScoreSummary
import dev.toastlabs.toastlift.data.TemplateSummary
import dev.toastlabs.toastlift.data.TodayCompletionFeedbackVariant
import dev.toastlabs.toastlift.data.ThemePreference
import dev.toastlabs.toastlift.data.TrainingProgram
import dev.toastlabs.toastlift.data.TrainingSplitProgram
import dev.toastlabs.toastlift.data.UserProfile
import dev.toastlabs.toastlift.data.WeeklyPromiseSnapshot
import dev.toastlabs.toastlift.data.WeeklyMuscleTargetWorkoutRow
import dev.toastlabs.toastlift.data.WorkoutExercise
import dev.toastlabs.toastlift.data.WorkoutFeedbackSignalType
import dev.toastlabs.toastlift.data.WorkoutMovementInsight
import dev.toastlabs.toastlift.data.WorkoutMuscleInsight
import dev.toastlabs.toastlift.data.WorkoutPlan
import dev.toastlabs.toastlift.data.WorkoutExerciseSetDraft
import dev.toastlabs.toastlift.data.buildCompletionReceiptAbFlags
import dev.toastlabs.toastlift.data.buildTodayCompletionFeedbackAbFlags
import dev.toastlabs.toastlift.data.buildAdherenceCurrencySnapshot
import dev.toastlabs.toastlift.data.buildGlobalAdherenceCurrencyTrend
import dev.toastlabs.toastlift.data.defaultWorkUnitValues
import dev.toastlabs.toastlift.data.evaluateBountyAfterSetCompletion
import dev.toastlabs.toastlift.data.appendDistinctTemplateExercise
import dev.toastlabs.toastlift.data.resolveMuscleTargetContributions
import dev.toastlabs.toastlift.data.CollectiveMuscleRegion
import dev.toastlabs.toastlift.data.HYPERTROPHY_BASELINE_SETS_PER_WEEK
import dev.toastlabs.toastlift.data.HYPERTROPHY_OPTIMAL_UPPER_SETS_PER_WEEK
import dev.toastlabs.toastlift.data.collectiveMuscleTargetSpecs
import dev.toastlabs.toastlift.data.resolveCollectiveMuscleTargetContributions
import dev.toastlabs.toastlift.data.toPendingWorkoutShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Duration
import java.time.Instant
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

enum class MainTab(val label: String) {
    // DESIGN.md §2: 3-tab structure replacing the old 5-tab layout.
    // Home = Today; Generate = one-off generator + builder; Explore = Library + History.
    Home("Home"),
    Generate("Generate"),
    Explore("Explore"),
}

enum class CustomExerciseDestination {
    ActiveSession,
    ManualBuilder,
    GeneratedWorkout,
    TodayTemplate,
    Library,
}

enum class ActiveSessionAddExerciseMode {
    Choice,
    Manual,
    Generated,
}

internal data class ActiveSessionGeneratedExerciseState(
    val exercise: WorkoutExercise? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val seenExerciseIds: Set<Long> = emptySet(),
)

internal enum class RestTimerStatus {
    Running,
    Finished,
}

internal data class RestTimerUiState(
    val exerciseId: Long,
    val exerciseName: String,
    val durationSeconds: Int,
    val startedAtEpochMillis: Long,
    val endsAtEpochMillis: Long,
    val status: RestTimerStatus = RestTimerStatus.Running,
    val autoDismissAtEpochMillis: Long? = null,
) {
    fun remainingSeconds(nowEpochMillis: Long = System.currentTimeMillis()): Int {
        val remainingMillis = (endsAtEpochMillis - nowEpochMillis).coerceAtLeast(0L)
        return ((remainingMillis + 999L) / 1000L).toInt()
    }
}

private const val UPCOMING_PROGRAM_SESSIONS_LIMIT = 4
internal const val PROFILE_SAVED_MESSAGE = "Profile saved."
private const val ANALYTICS_ROLE_WEIGHT_PRIME = 1.0
private const val ANALYTICS_ROLE_WEIGHT_SECONDARY = 0.55
private const val ANALYTICS_ROLE_WEIGHT_TERTIARY = 0.3
private const val ANALYTICS_UNILATERAL_TARGET_SHARE = 0.33
private const val REST_TIMER_DONE_AUTO_DISMISS_MS = 15_000L

private val ANALYTICS_BASE_WEEKLY_STIMULUS = mapOf(
    "Strength" to 8.5,
    "Hypertrophy" to 12.0,
    "Conditioning" to 7.0,
    "Fat Loss" to 9.0,
    "General Fitness" to 9.5,
)

private val ANALYTICS_EXPERIENCE_VOLUME_FACTOR = mapOf(
    "Beginner" to 0.85,
    "Intermediate" to 1.0,
    "Advanced" to 1.12,
)

private val ANALYTICS_PATTERN_WEIGHTS = linkedMapOf(
    "Horizontal Push" to 1.0,
    "Vertical Push" to 1.0,
    "Horizontal Pull" to 1.0,
    "Vertical Pull" to 1.0,
    "Knee Dominant" to 1.0,
    "Hip Hinge" to 1.0,
    "Loaded Carry" to 0.8,
    "Rotational" to 0.7,
    "Anti-Rotational" to 0.8,
    "Anti-Extension" to 0.8,
    "Locomotion" to 0.6,
)

private val ANALYTICS_PLANE_WEIGHTS = linkedMapOf(
    "Sagittal Plane" to 1.0,
    "Frontal Plane" to 1.1,
    "Transverse Plane" to 1.1,
)

private data class AnalyticsMuscleAccumulator(
    var weeklyStimulus: Double = 0.0,
    var decayedFatigue: Double = 0.0,
)

private data class ProjectedContributionAccumulator(
    var exposure: Double = 0.0,
    val exerciseIds: MutableSet<Long> = linkedSetOf(),
)

private data class HistoricalAnalytics(
    val muscles: List<WorkoutMuscleInsight>,
    val movements: List<WorkoutMovementInsight>,
)

private data class ProjectedAnalytics(
    val muscles: List<ProjectedMuscleInsight>,
    val movements: List<ProjectedMovementInsight>,
)

data class UpcomingProgramSessionSummary(
    val sessionId: Long,
    val weekNumber: Int,
    val dayNumber: Int,
    val sequenceOffset: Int,
    val focusLabel: String,
    val plannedSets: Int,
    val timeBudgetMinutes: Int?,
    val exerciseNames: List<String>,
)

data class ProgramWeekProgressSummary(
    val weekNumber: Int,
    val weekTypeLabel: String?,
    val statusLabel: String,
    val isCurrentWeek: Boolean,
    val completedSessions: Int,
    val skippedSessions: Int,
    val totalSessions: Int,
    val sessionStatuses: List<SessionStatus>,
    val checkpointStatus: dev.toastlabs.toastlift.data.CheckpointStatus?,
)

data class ProgramProgressSummary(
    val currentWeekNumber: Int,
    val totalWeeks: Int,
    val completedSessions: Int,
    val skippedSessions: Int,
    val remainingSessions: Int,
    val totalSessions: Int,
    val completedWeeks: Int,
    val completedCheckpoints: Int,
    val totalCheckpoints: Int,
    val weekSummaries: List<ProgramWeekProgressSummary>,
)

data class WeeklyMuscleTargetRange(
    val start: LocalDate,
    val end: LocalDate,
)

data class WeeklyMuscleTargetMuscleSummary(
    val key: String = "",
    val bucketKey: String = "",
    val label: String,
    val completedSets: Double,
    val targetSets: Double,
)

data class WeeklyMuscleTargetGroupSummary(
    val key: String,
    val label: String,
    val completedSets: Double,
    val targetSets: Double,
    val muscleSummaries: List<WeeklyMuscleTargetMuscleSummary>,
)

enum class WeeklyMuscleHypertrophyZone {
    BelowBaseline,
    HypertrophyZone,
    DiminishingReturns,
}

data class WeeklyCollectiveMuscleSummary(
    val key: String,
    val label: String,
    val subtitle: String? = null,
    val region: CollectiveMuscleRegion,
    val completedSets: Double,
    val directSets: Double = 0.0,
    val indirectWeightedSets: Double = 0.0,
    val baselineTargetSets: Double = HYPERTROPHY_BASELINE_SETS_PER_WEEK,
    val upperTargetSets: Double = HYPERTROPHY_OPTIMAL_UPPER_SETS_PER_WEEK,
) {
    val zone: WeeklyMuscleHypertrophyZone
        get() = when {
            completedSets > upperTargetSets -> WeeklyMuscleHypertrophyZone.DiminishingReturns
            completedSets >= baselineTargetSets -> WeeklyMuscleHypertrophyZone.HypertrophyZone
            else -> WeeklyMuscleHypertrophyZone.BelowBaseline
        }
}

data class WeeklyMuscleTargetHistorySummary(
    val weekNumber: Int,
    val completionRatio: Double,
    val range: WeeklyMuscleTargetRange,
    val bucketCompletionRatios: Map<String, Double> = emptyMap(),
    val collectiveBaselineHitCount: Int = 0,
    val collectiveMuscleCount: Int = 0,
    val collectiveRegionBaselineHitCounts: Map<String, Int> = emptyMap(),
)

data class WeeklyMuscleTargetSummary(
    val weekNumber: Int,
    val overallCompletionRatio: Double,
    val completedSets: Double,
    val targetSets: Double,
    val range: WeeklyMuscleTargetRange,
    val groupSummaries: List<WeeklyMuscleTargetGroupSummary>,
    val history: List<WeeklyMuscleTargetHistorySummary>,
    val balanceInsight: String? = null,
    val collectiveMuscleSummaries: List<WeeklyCollectiveMuscleSummary> = emptyList(),
)

data class ProjectedMuscleInsight(
    val muscle: String,
    val contribution: Double,
    val share: Double,
    val exerciseCount: Int,
)

data class ProjectedMovementInsight(
    val kind: String,
    val label: String,
    val exposure: Double,
    val share: Double,
    val exerciseCount: Int,
)

internal data class AppUiState(
    val isLoading: Boolean = true,
    val selectedTab: MainTab = MainTab.Home,
    val themePreference: ThemePreference = ThemePreference.Dark,
    val onboardingDraft: OnboardingDraft = OnboardingDraft(),
    val profile: UserProfile? = null,
    val smartPickerTargetOptions: List<SmartPickerMuscleTargetOption> = emptyList(),
    val splitPrograms: List<TrainingSplitProgram> = emptyList(),
    val locationModes: List<LocationMode> = emptyList(),
    val equipmentOptions: List<String> = emptyList(),
    val equipmentByLocation: Map<Long, Set<String>> = emptyMap(),
    val recommendationBiasByExerciseId: Map<Long, RecommendationBias> = emptyMap(),
    val libraryQuery: String = "",
    val librarySearchVisible: Boolean = false,
    val libraryFilters: LibraryFilters = LibraryFilters(),
    val libraryNavigationRevision: Long = 0L,
    val libraryFacets: LibraryFacets = LibraryFacets(),
    val libraryResults: List<ExerciseSummary> = emptyList(),
    val exerciseDiscoveryResult: ExerciseDiscoveryResult? = null,
    val exerciseDiscoveryLoading: Boolean = false,
    val exerciseDiscoveryError: String? = null,
    val exerciseDiscoverySignature: String? = null,
    val exerciseAiSearchResult: ExerciseAiSearchResult? = null,
    val exerciseAiSearchLoading: Boolean = false,
    val exerciseAiSearchError: String? = null,
    val exerciseAiSearchQuery: String? = null,
    val selectedExerciseFamily: ExerciseFamily? = null,
    val exerciseFamilyLoadingSeed: ExerciseSummary? = null,
    val exerciseFamilyError: String? = null,
    val exerciseFamilyTrail: List<ExerciseSummary> = emptyList(),
    val selectedExerciseDetail: ExerciseDetail? = null,
    val generatingExerciseDescriptionId: Long? = null,
    val selectedExerciseHistory: ExerciseHistoryDetail? = null,
    val selectedExerciseTrend: ExerciseTrendPresentation? = null,
    val exerciseHistoryViewMode: ExerciseHistoryViewMode = ExerciseHistoryViewMode.BirdsEye,
    val exerciseHistoryBirdsEyeSortOrder: BirdsEyeSortOrder = BirdsEyeSortOrder.OldestFirst,
    val selectedExerciseVideos: ExerciseVideoLinks? = null,
    val generatedWorkout: WorkoutPlan? = null,
    val manualWorkoutName: String = "Custom Workout",
    val manualWorkoutIntensityCategory: ExerciseIntensityCategory = ExerciseIntensityCategory.STANDARD,
    val manualWorkoutItems: List<WorkoutExercise> = emptyList(),
    val editingTemplateId: Long? = null,
    val editingTemplateOrigin: String? = null,
    val todayEditingTemplateId: Long? = null,
    val todayEditingTemplateOrigin: String? = null,
    val todayEditingTemplateName: String = "",
    val todayEditingTemplateItems: List<WorkoutExercise> = emptyList(),
    val templates: List<TemplateSummary> = emptyList(),
    val templateExerciseIds: Map<Long, Set<Long>> = emptyMap(),
    val history: List<HistorySummary> = emptyList(),
    val historyWorkoutMetrics: List<HistoryWorkoutMetric> = emptyList(),
    val historyTopExercise: String? = null,
    val historyTopEquipment: String? = null,
    val historyStrengthScore: StrengthScoreSummary? = null,
    val historyStrengthHorizon: StrengthHorizonSummary? = null,
    val exerciseSparklinesById: Map<Long, ExerciseMicroSparkline> = emptyMap(),
    val historicalMuscleInsights: List<WorkoutMuscleInsight> = emptyList(),
    val historicalMovementInsights: List<WorkoutMovementInsight> = emptyList(),
    val projectedMuscleInsights: List<ProjectedMuscleInsight> = emptyList(),
    val projectedMovementInsights: List<ProjectedMovementInsight> = emptyList(),
    val abandonedWorkout: AbandonedWorkoutSummary? = null,
    val selectedHistoryDetail: HistoryDetail? = null,
    val completionReceipt: CompletionReceiptUiState? = null,
    val activeBounty: ActiveWorkoutBounty? = null,
    val revealedBountyCard: EarnedBountyCard? = null,
    val bountyEligibleMissCount: Int = 0,
    val bountyCards: List<EarnedBountyCard> = emptyList(),
    val activeSession: ActiveSession? = null,
    val liveSyncUiState: LiveSyncUiState = LiveSyncUiState(),
    val activeSessionExerciseDetailsById: Map<Long, ExerciseDetail> = emptyMap(),
    val activeSessionExerciseIndex: Int? = null,
    val activeExercisePerformanceStatsById: Map<Long, ExercisePerformanceStats> = emptyMap(),
    val activeExerciseTargetRationaleById: Map<Long, ActiveExerciseTargetRationale> = emptyMap(),
    val restTimer: RestTimerUiState? = null,
    val activeSessionAddExerciseVisible: Boolean = false,
    val activeSessionAddExerciseMode: ActiveSessionAddExerciseMode = ActiveSessionAddExerciseMode.Choice,
    val activeSessionGeneratedExercise: ActiveSessionGeneratedExerciseState = ActiveSessionGeneratedExerciseState(),
    val skippedExerciseFeedbackPrompt: SkippedExerciseFeedbackPrompt? = null,
    val customExerciseDraft: CustomExerciseDraft? = null,
    val customExerciseDestination: CustomExerciseDestination? = null,
    val pendingAddExercisePickerSelection: ExerciseSummary? = null,
    val pendingPersonalDataExport: PersonalDataExportPayload? = null,
    val pendingWorkoutShare: PendingWorkoutShare? = null,
    val message: String? = null,
    val dailyCoachMessage: DailyCoachMessage? = null,
    val todayCompletionFeedbackVariant: TodayCompletionFeedbackVariant = TodayCompletionFeedbackVariant.DONE_TODAY_BADGE,
    val todayWorkoutCompletion: TodayWorkoutCompletionState = TodayWorkoutCompletionState(
        isCompletedToday = false,
        progressFraction = 0f,
    ),
    val todayReceiptRecap: TodayReceiptRecapState? = null,
    val debugReceiptLaunch: CompletionReceiptDebugLaunch? = null,
    // ── Adaptive Program Engine state ──
    val activeProgram: TrainingProgram? = null,
    val programOverview: ProgramOverview? = null,
    val tokenBalanceTrend: AdherenceCurrencyTrend? = null,
    val programProgress: ProgramProgressSummary? = null,
    val weeklyMuscleTargets: WeeklyMuscleTargetSummary? = null,
    val trainingFreshness: TrainingFreshnessSummary? = null,
    val freshnessReEntry: FreshnessReEntryState? = null,
    val trainingFreshnessFilter: TrainingFreshnessFilter = TrainingFreshnessFilter.All,
    val trainingFreshnessSort: TrainingFreshnessSort = TrainingFreshnessSort.MostUrgent,
    val nextPlannedSession: PlannedSession? = null,
    val recoverableSkippedSession: PlannedSession? = null,
    val nextSessionExercises: List<PlannedSessionExercise> = emptyList(),
    val upcomingProgramSessions: List<UpcomingProgramSessionSummary> = emptyList(),
    val pendingCheckpoint: ProgramCheckpoint? = null,
    val showProgramSetup: Boolean = false,
    val showCheckpointReview: Boolean = false,
    val showSfrDebrief: Boolean = false,
    val showProgramWrapUp: Boolean = false,
    val programSetupDraft: ProgramSetupDraft = ProgramSetupDraft(),
    val checkpointResult: CheckpointResult? = null,
    val sfrDebriefExercises: List<SfrDebriefExercise> = emptyList(),
    val equipmentConflicts: List<EquipmentConflictItem> = emptyList(),
    val programReadiness: ReadinessContext = ReadinessContext(),
)

private fun AppUiState.withoutExerciseDiscovery(): AppUiState =
    copy(
        exerciseDiscoveryResult = null,
        exerciseDiscoveryLoading = false,
        exerciseDiscoveryError = null,
        exerciseDiscoverySignature = null,
    )

private fun AppUiState.withoutExerciseAiSearch(): AppUiState =
    copy(
        exerciseAiSearchResult = null,
        exerciseAiSearchLoading = false,
        exerciseAiSearchError = null,
        exerciseAiSearchQuery = null,
    )

private fun List<ExerciseSummary>.replaceLastFamilySeed(seed: ExerciseSummary): List<ExerciseSummary> {
    if (isEmpty()) return listOf(seed)
    return dropLast(1) + seed
}

private fun ExerciseFamily.withUpdatedExerciseSummary(updated: ExerciseSummary): ExerciseFamily =
    copy(
        anchor = if (anchor.summary.id == updated.id) {
            anchor.copy(summary = updated)
        } else {
            anchor
        },
        sections = sections.map { section ->
            section.copy(
                candidates = section.candidates.map { candidate ->
                    if (candidate.exercise.id == updated.id) {
                        candidate.copy(exercise = updated)
                    } else {
                        candidate
                    }
                },
            )
        },
    )

private fun List<ExerciseSummary>.withUpdatedExerciseSummary(updated: ExerciseSummary): List<ExerciseSummary> =
    map { if (it.id == updated.id) updated else it }

internal data class WorkoutGenerationRequestContext(
    val previousExerciseIds: Set<Long> = emptySet(),
    val requestedFocus: String? = null,
)

internal fun workoutGenerationRequestContext(currentWorkout: WorkoutPlan?): WorkoutGenerationRequestContext {
    return WorkoutGenerationRequestContext(
        previousExerciseIds = currentWorkout?.exercises?.map { it.exerciseId }?.toSet().orEmpty(),
        requestedFocus = currentWorkout?.focusKey,
    )
}

internal fun workoutGenerationRequestContext(session: ActiveSession?): WorkoutGenerationRequestContext {
    return WorkoutGenerationRequestContext(
        previousExerciseIds = session?.exercises?.map(SessionExercise::exerciseId)?.toSet().orEmpty(),
        requestedFocus = session?.focusKey,
    )
}

internal fun generatedActiveSessionExerciseExclusionIds(
    session: ActiveSession?,
    generatedState: ActiveSessionGeneratedExerciseState,
): Set<Long> {
    return session?.exercises?.map(SessionExercise::exerciseId)?.toSet().orEmpty() + generatedState.seenExerciseIds
}

internal fun generatedAdditionalSessionExercise(
    workout: WorkoutPlan,
    excludedExerciseIds: Set<Long>,
): WorkoutExercise? {
    return workout.exercises.firstOrNull { it.exerciseId !in excludedExerciseIds }
}

internal fun syncProgramSetupDraftWithProfileDuration(
    currentDraft: ProgramSetupDraft,
    profile: UserProfile?,
): ProgramSetupDraft {
    val profileDurationMinutes = profile?.durationMinutes ?: return currentDraft
    val normalizedProfileDurationMinutes = normalizeWorkoutDurationMinutes(profileDurationMinutes)
    val defaultSessionTimeMinutes = ProgramSetupDraft().sessionTimeMinutes
    return if (currentDraft.sessionTimeMinutes == defaultSessionTimeMinutes) {
        currentDraft.copy(sessionTimeMinutes = normalizedProfileDurationMinutes)
    } else {
        currentDraft
    }
}

internal fun activeSessionSelectionAfterExerciseRemoval(
    selectedExerciseIndex: Int?,
    removedExerciseIndex: Int,
    remainingExerciseCount: Int,
): Int? {
    val adjustedSelection = when {
        selectedExerciseIndex == null -> null
        selectedExerciseIndex == removedExerciseIndex -> null
        selectedExerciseIndex > removedExerciseIndex -> selectedExerciseIndex - 1
        else -> selectedExerciseIndex
    }
    return adjustedSelection?.takeIf { it in 0 until remainingExerciseCount }
}

private fun SessionExercise.isFullyCompletedInActiveWorkout(): Boolean {
    return sets.isNotEmpty() && sets.all(SessionSet::completed)
}

private fun SessionExercise.hasLoggedSetInActiveWorkout(): Boolean {
    return sets.any(SessionSet::completed)
}

private fun SessionExercise.isNotStartedInActiveWorkout(): Boolean {
    return sets.none(SessionSet::completed)
}

private fun SessionExercise.isLoggedButIncompleteInActiveWorkout(): Boolean {
    return hasLoggedSetInActiveWorkout() && !isFullyCompletedInActiveWorkout()
}

private fun SessionExercise.latestCompletedSetAtUtc(): String {
    return sets
        .asSequence()
        .filter(SessionSet::completed)
        .mapNotNull(SessionSet::completedAtUtc)
        .maxOrNull()
        .orEmpty()
}

private fun activeSessionExerciseStatusSortBucket(exercise: SessionExercise): Int {
    return when {
        exercise.isLoggedButIncompleteInActiveWorkout() -> 0
        exercise.isFullyCompletedInActiveWorkout() -> 1
        else -> 2
    }
}

internal fun orderedSessionExercises(session: ActiveSession): List<IndexedValue<SessionExercise>> {
    return session.exercises
        .withIndex()
        .sortedWith(
            compareBy<IndexedValue<SessionExercise>> { activeSessionExerciseStatusSortBucket(it.value) }
                .thenByDescending {
                    if (it.value.isLoggedButIncompleteInActiveWorkout()) {
                        it.value.latestCompletedSetAtUtc()
                    } else {
                        ""
                    }
                }
                .thenByDescending {
                    if (it.value.isLoggedButIncompleteInActiveWorkout()) {
                        it.value.activitySequence ?: Int.MIN_VALUE
                    } else {
                        Int.MIN_VALUE
                    }
                }
                .thenByDescending {
                    if (it.value.isFullyCompletedInActiveWorkout()) {
                        it.value.latestCompletedSetAtUtc()
                    } else {
                        ""
                    }
                }
                .thenByDescending {
                    if (it.value.isFullyCompletedInActiveWorkout()) {
                        it.value.completionSequence ?: Int.MIN_VALUE
                    } else {
                        Int.MIN_VALUE
                    }
                }
                .thenBy { it.index },
        )
}

internal fun activeSessionEquipmentOptions(session: ActiveSession): List<String> {
    return equipmentSelectionOptions(session.exercises.map(SessionExercise::equipment))
}

internal data class ActiveSessionBodyRegionFilterOption(
    val key: String,
    val label: String,
    val matchingExerciseCount: Int,
)

internal data class ActiveSessionMuscleFilterOption(
    val key: String,
    val label: String,
    val matchingExerciseCount: Int,
)

internal data class ActiveSessionMuscleTargetFilterOption(
    val key: String,
    val label: String,
    val bucketKey: String,
    val matchingExerciseCount: Int,
)

internal data class LibraryMuscleTargetFilterSelection(
    val bucketKeys: Set<String>,
    val subcategoryKeys: Set<String>,
)

private val activeSessionBodyRegionFilterDefinitions = listOf(
    "upper" to "Upper",
    "lower" to "Lower",
    "core" to "Core",
    "full_body" to "Full Body",
)

private fun activeSessionBodyRegionFilterKey(value: String?): String? {
    return when (
        value
            ?.trim()
            ?.lowercase()
            ?.replace('-', ' ')
            ?.replace('_', ' ')
            ?.replace(Regex("\\s+"), " ")
            ?.takeIf(String::isNotEmpty)
    ) {
        "upper", "upper body" -> "upper"
        "lower", "lower body" -> "lower"
        "core" -> "core"
        "full", "full body" -> "full_body"
        else -> null
    }
}

internal fun activeSessionBodyRegionFilterOptions(
    session: ActiveSession,
): List<ActiveSessionBodyRegionFilterOption> {
    return activeSessionBodyRegionFilterDefinitions.map { (key, label) ->
        ActiveSessionBodyRegionFilterOption(
            key = key,
            label = label,
            matchingExerciseCount = session.exercises.count { exercise ->
                activeSessionExerciseMatchesBodyRegion(
                    exercise = exercise,
                    bodyRegionFilterKey = key,
                )
            },
        )
    }
}

internal fun activeSessionMuscleFilterOptions(
    session: ActiveSession,
    exerciseDetailsById: Map<Long, ExerciseDetail>,
): List<ActiveSessionMuscleFilterOption> {
    return trainingFreshnessMuscleSlots().map { slot ->
        ActiveSessionMuscleFilterOption(
            key = slot.key,
            label = slot.label,
            matchingExerciseCount = session.exercises.count { exercise ->
                activeSessionExerciseMatchesMuscleFilter(
                    exercise = exercise,
                    detail = exerciseDetailsById[exercise.exerciseId],
                    muscleFilterKey = slot.key,
                )
            },
        )
    }
}

internal fun activeSessionMuscleTargetBucketOptions(
    session: ActiveSession,
    exerciseDetailsById: Map<Long, ExerciseDetail>,
): List<ActiveSessionMuscleTargetFilterOption> {
    return muscleTargetBuckets().map { bucket ->
        ActiveSessionMuscleTargetFilterOption(
            key = bucket.key,
            label = bucket.label,
            bucketKey = bucket.key,
            matchingExerciseCount = session.exercises.count { exercise ->
                activeSessionExerciseMatchesMuscleTarget(
                    exercise = exercise,
                    detail = exerciseDetailsById[exercise.exerciseId],
                    bucketKey = bucket.key,
                    subcategoryKey = null,
                )
            },
        )
    }
}

internal fun activeSessionMuscleTargetSubcategoryOptions(
    session: ActiveSession,
    exerciseDetailsById: Map<Long, ExerciseDetail>,
    bucketKey: String? = null,
): List<ActiveSessionMuscleTargetFilterOption> {
    val resolvedBucket = normalizeMuscleTargetBucketKey(bucketKey)
    val subcategories = if (resolvedBucket == null) {
        muscleTargetSubcategories()
    } else {
        muscleTargetSubcategoriesForBucket(resolvedBucket)
    }
    return subcategories.map { subcategory ->
        ActiveSessionMuscleTargetFilterOption(
            key = subcategory.key,
            label = subcategory.label,
            bucketKey = subcategory.bucketKey,
            matchingExerciseCount = session.exercises.count { exercise ->
                activeSessionExerciseMatchesMuscleTarget(
                    exercise = exercise,
                    detail = exerciseDetailsById[exercise.exerciseId],
                    bucketKey = null,
                    subcategoryKey = subcategory.key,
                )
            },
        )
    }
}

internal fun resolveActiveSessionEquipmentFilter(
    session: ActiveSession,
    equipmentFilter: String?,
): String? {
    val normalizedFilter = equipmentFilter?.trim()?.takeIf(String::isNotEmpty) ?: return null
    return activeSessionEquipmentOptions(session)
        .firstOrNull { option -> option.equals(normalizedFilter, ignoreCase = true) }
}

internal fun resolveActiveSessionBodyRegionFilter(bodyRegionFilterKey: String?): ActiveSessionBodyRegionFilterOption? {
    val normalizedFilter = activeSessionBodyRegionFilterKey(bodyRegionFilterKey) ?: return null
    return activeSessionBodyRegionFilterDefinitions
        .firstOrNull { (key, _) -> key == normalizedFilter }
        ?.let { (key, label) ->
            ActiveSessionBodyRegionFilterOption(
                key = key,
                label = label,
                matchingExerciseCount = 0,
            )
        }
}

internal fun resolveActiveSessionMuscleFilter(muscleFilterKey: String?): TrainingFreshnessSlot? {
    val normalizedFilter = muscleFilterKey
        ?.trim()
        ?.lowercase()
        ?.takeIf(String::isNotEmpty)
        ?: return null
    return trainingFreshnessMuscleSlots()
        .firstOrNull { slot ->
            slot.key.equals(normalizedFilter, ignoreCase = true) ||
                slot.label.lowercase() == normalizedFilter
        }
}

internal fun resolveActiveSessionMuscleTargetBucket(bucketKey: String?): String? {
    return normalizeMuscleTargetBucketKey(bucketKey)
}

internal fun resolveActiveSessionMuscleTargetSubcategory(subcategoryKey: String?): String? {
    return normalizeMuscleTargetSubcategoryKey(subcategoryKey)
}

internal fun activeSessionExerciseMatchesBodyRegion(
    exercise: SessionExercise,
    bodyRegionFilterKey: String?,
): Boolean {
    val resolvedFilter = resolveActiveSessionBodyRegionFilter(bodyRegionFilterKey) ?: return true
    return activeSessionBodyRegionFilterKey(exercise.bodyRegion) == resolvedFilter.key
}

internal fun activeSessionExerciseMatchesMuscleFilter(
    exercise: SessionExercise,
    detail: ExerciseDetail?,
    muscleFilterKey: String?,
): Boolean {
    val slot = resolveActiveSessionMuscleFilter(muscleFilterKey) ?: return true
    return resolveTrainingFreshnessContributions(
        exercise = exercise,
        detail = detail,
    ).any { contribution -> contribution.key == slot.key }
}

internal fun activeSessionExerciseMatchesMuscleTarget(
    exercise: SessionExercise,
    detail: ExerciseDetail?,
    bucketKey: String?,
    subcategoryKey: String?,
): Boolean {
    val resolvedBucket = normalizeMuscleTargetBucketKey(bucketKey)
    val resolvedSubcategory = normalizeMuscleTargetSubcategoryKey(subcategoryKey)
    if (resolvedBucket == null && resolvedSubcategory == null) return true
    return resolveMuscleTargetContributions(
        exercise = exercise,
        detail = detail,
    ).any { contribution ->
        (resolvedBucket == null || contribution.bucketKey == resolvedBucket) &&
            (resolvedSubcategory == null || contribution.subcategoryKey == resolvedSubcategory)
    }
}

private fun activeSessionPickNextFilterLabel(
    equipment: String?,
    bodyRegion: String?,
    muscle: String?,
    muscleTarget: String?,
): String? {
    return listOfNotNull(equipment, bodyRegion, muscle, muscleTarget)
        .takeIf { it.isNotEmpty() }
        ?.joinToString(" and ")
}

internal fun activeSessionFreshnessLibraryFilters(
    muscleKey: String,
    muscleLabel: String,
): LibraryFilters {
    val normalizedKey = normalizeLibraryFreshnessMuscleKey(muscleKey)
    val fallbackLabel = muscleLabel.trim().takeIf { it.isNotEmpty() } ?: muscleKey
    return LibraryFilters(
        freshnessMuscleKeys = setOf(normalizedKey ?: fallbackLabel),
    )
}

internal fun libraryFreshnessMuscleFilterKeys(filters: LibraryFilters): Set<String> {
    return filters.freshnessMuscleKeys
        .mapNotNull(::normalizeLibraryFreshnessMuscleKey)
        .toSet()
}

internal fun libraryFreshnessMuscleFilterLabels(filters: LibraryFilters): List<String> {
    return libraryFreshnessMuscleFilterKeys(filters)
        .map(::libraryFreshnessMuscleFilterLabel)
        .filter { it.isNotBlank() }
        .distinct()
}

internal fun libraryFreshnessMuscleFilterLabel(muscleKey: String): String {
    val normalizedKey = normalizeLibraryFreshnessMuscleKey(muscleKey) ?: muscleKey.trim()
    return resolveActiveSessionMuscleFilter(normalizedKey)?.label
        ?: normalizedKey.toReadableFreshnessMuscleLabel()
}

internal fun muscleTargetLibraryFilters(
    bucketKey: String?,
    subcategoryKey: String?,
): LibraryFilters {
    val resolvedBucket = normalizeMuscleTargetBucketKey(bucketKey)
    val resolvedSubcategory = normalizeMuscleTargetSubcategoryKey(subcategoryKey)
    return LibraryFilters(
        muscleTargetBucketKeys = listOfNotNull(resolvedBucket).toSet(),
        muscleTargetSubcategoryKeys = listOfNotNull(resolvedSubcategory).toSet(),
    )
}

internal fun activeSessionMuscleTargetLibraryFilters(
    bucketKey: String?,
    subcategoryKey: String?,
): LibraryFilters = muscleTargetLibraryFilters(
    bucketKey = bucketKey,
    subcategoryKey = subcategoryKey,
)

internal fun libraryFiltersWithEquipmentLocation(
    filters: LibraryFilters,
    locationModes: List<LocationMode>,
    equipmentByLocation: Map<Long, Set<String>>,
): LibraryFilters {
    val location = filters.equipmentLocation ?: return filters.copy(equipmentLocationEquipment = emptySet())
    val locationModeId = libraryEquipmentLocationModeId(
        location = location,
        locationModes = locationModes,
    )
    return filters.copy(
        equipmentLocationEquipment = locationModeId
            ?.let { equipmentByLocation[it] }
            .orEmpty(),
    )
}

internal fun libraryFiltersWithActiveEquipmentLocation(
    filters: LibraryFilters,
    activeLocationModeId: Long?,
    locationModes: List<LocationMode>,
): LibraryFilters {
    val activeMode = activeLocationModeId
        ?.let { id -> locationModes.firstOrNull { it.id == id } }
        ?: return filters
    val equipmentLocation = libraryEquipmentLocationForMode(activeMode) ?: return filters
    return filters.copy(
        equipmentLocation = equipmentLocation,
        equipmentLocationEquipment = emptySet(),
    )
}

private fun libraryEquipmentLocationModeId(
    location: LibraryEquipmentLocation,
    locationModes: List<LocationMode>,
): Long? {
    return locationModes.firstOrNull { mode ->
        libraryEquipmentLocationForMode(mode) == location
    }?.id
}

private fun libraryEquipmentLocationForMode(mode: LocationMode): LibraryEquipmentLocation? {
    return LibraryEquipmentLocation.entries.firstOrNull { location ->
        mode.name.equals(location.name, ignoreCase = true) ||
            mode.displayName.equals(location.displayName, ignoreCase = true)
    }
}

internal fun libraryMuscleTargetFilterSelection(filters: LibraryFilters): LibraryMuscleTargetFilterSelection {
    return LibraryMuscleTargetFilterSelection(
        bucketKeys = filters.muscleTargetBucketKeys
            .mapNotNull(::normalizeMuscleTargetBucketKey)
            .toSet(),
        subcategoryKeys = filters.muscleTargetSubcategoryKeys
            .mapNotNull(::normalizeMuscleTargetSubcategoryKey)
            .toSet(),
    )
}

internal fun libraryMuscleTargetFilterLabels(filters: LibraryFilters): List<String> {
    val selection = libraryMuscleTargetFilterSelection(filters)
    val bucketLabels = selection.bucketKeys.map(::muscleTargetBucketLabel)
    val subcategoryLabels = selection.subcategoryKeys
        .filter { subcategoryKey ->
            val parentBucket = muscleTargetSubcategory(subcategoryKey)?.bucketKey
            parentBucket == null || parentBucket !in selection.bucketKeys
        }
        .map { subcategoryKey ->
            muscleTargetFilterLabel(
                bucketKey = muscleTargetSubcategory(subcategoryKey)?.bucketKey,
                subcategoryKey = subcategoryKey,
            )
        }
    return (bucketLabels + subcategoryLabels)
        .filter { it.isNotBlank() }
        .distinct()
}

internal fun libraryMuscleTargetFilterLabel(bucketKey: String?, subcategoryKey: String?): String {
    return muscleTargetFilterLabel(bucketKey = bucketKey, subcategoryKey = subcategoryKey)
}

private fun normalizeLibraryFreshnessMuscleKey(muscleKey: String): String? {
    val trimmed = muscleKey.trim()
    if (trimmed.isEmpty()) return null
    return resolveActiveSessionMuscleFilter(trimmed)?.key ?: trimmed.lowercase()
}

private fun String.toReadableFreshnessMuscleLabel(): String {
    return replace('_', ' ')
        .replace('-', ' ')
        .split(' ')
        .filter { it.isNotBlank() }
        .joinToString(" ") { word ->
            word.replaceFirstChar { char ->
                if (char.isLowerCase()) char.titlecase() else char.toString()
            }
        }
}

internal fun orderedSessionExercises(
    session: ActiveSession,
    equipmentFilter: String?,
    bodyRegionFilterKey: String? = null,
    muscleFilterKey: String? = null,
    muscleTargetBucketKey: String? = null,
    muscleTargetSubcategoryKey: String? = null,
    exerciseDetailsById: Map<Long, ExerciseDetail> = emptyMap(),
): List<IndexedValue<SessionExercise>> {
    val resolvedFilter = resolveActiveSessionEquipmentFilter(
        session = session,
        equipmentFilter = equipmentFilter,
    )
    val resolvedBodyRegionFilterKey = resolveActiveSessionBodyRegionFilter(bodyRegionFilterKey)?.key
    val resolvedMuscleFilterKey = resolveActiveSessionMuscleFilter(muscleFilterKey)?.key
    val resolvedTargetBucketKey = resolveActiveSessionMuscleTargetBucket(muscleTargetBucketKey)
    val resolvedTargetSubcategoryKey = resolveActiveSessionMuscleTargetSubcategory(muscleTargetSubcategoryKey)
    return orderedSessionExercises(session).filter { indexedExercise ->
        val exercise = indexedExercise.value
        (resolvedFilter == null || exercise.equipment.equals(resolvedFilter, ignoreCase = true)) &&
            activeSessionExerciseMatchesBodyRegion(
                exercise = exercise,
                bodyRegionFilterKey = resolvedBodyRegionFilterKey,
            ) &&
            activeSessionExerciseMatchesMuscleFilter(
                exercise = exercise,
                detail = exerciseDetailsById[exercise.exerciseId],
                muscleFilterKey = resolvedMuscleFilterKey,
            ) &&
            activeSessionExerciseMatchesMuscleTarget(
                exercise = exercise,
                detail = exerciseDetailsById[exercise.exerciseId],
                bucketKey = resolvedTargetBucketKey,
                subcategoryKey = resolvedTargetSubcategoryKey,
            )
    }
}

private fun nextSessionExerciseActivitySequence(exercises: List<SessionExercise>): Int {
    return (exercises.mapNotNull(SessionExercise::activitySequence).maxOrNull() ?: 0) + 1
}

private fun nextSessionExerciseCompletionSequence(exercises: List<SessionExercise>): Int {
    return (exercises.mapNotNull(SessionExercise::completionSequence).maxOrNull() ?: 0) + 1
}

internal fun pickNextSessionExerciseIndex(
    session: ActiveSession,
    random: Random = Random.Default,
    equipmentFilter: String? = null,
    bodyRegionFilterKey: String? = null,
    muscleFilterKey: String? = null,
    muscleTargetBucketKey: String? = null,
    muscleTargetSubcategoryKey: String? = null,
): Int? {
    return pickNextSessionExerciseIndex(
        session = session,
        smartTargetMuscle = null,
        exerciseDetailsById = emptyMap(),
        random = random,
        equipmentFilter = equipmentFilter,
        bodyRegionFilterKey = bodyRegionFilterKey,
        muscleFilterKey = muscleFilterKey,
        muscleTargetBucketKey = muscleTargetBucketKey,
        muscleTargetSubcategoryKey = muscleTargetSubcategoryKey,
    )
}

internal fun pickNextSessionExerciseIndex(
    session: ActiveSession,
    smartTargetMuscle: String?,
    exerciseDetailsById: Map<Long, ExerciseDetail>,
    random: Random = Random.Default,
    equipmentFilter: String? = null,
    bodyRegionFilterKey: String? = null,
    muscleFilterKey: String? = null,
    muscleTargetBucketKey: String? = null,
    muscleTargetSubcategoryKey: String? = null,
): Int? {
    val normalizedEquipmentFilter = equipmentFilter?.trim()?.takeIf(String::isNotEmpty)
    val resolvedEquipmentFilter = normalizedEquipmentFilter?.let { filter ->
        resolveActiveSessionEquipmentFilter(
            session = session,
            equipmentFilter = filter,
        ) ?: filter
    }
    val resolvedBodyRegionFilterKey = resolveActiveSessionBodyRegionFilter(bodyRegionFilterKey)?.key
    val resolvedMuscleFilterKey = resolveActiveSessionMuscleFilter(muscleFilterKey)?.key
    val resolvedTargetBucketKey = resolveActiveSessionMuscleTargetBucket(muscleTargetBucketKey)
    val resolvedTargetSubcategoryKey = resolveActiveSessionMuscleTargetSubcategory(muscleTargetSubcategoryKey)
    val unstartedExercises = session.exercises
        .withIndex()
        .filter { (_, exercise) -> exercise.isNotStartedInActiveWorkout() }
        .filter { (_, exercise) ->
            resolvedEquipmentFilter == null || exercise.equipment.equals(resolvedEquipmentFilter, ignoreCase = true)
        }
        .filter { (_, exercise) ->
            activeSessionExerciseMatchesBodyRegion(
                exercise = exercise,
                bodyRegionFilterKey = resolvedBodyRegionFilterKey,
            )
        }
        .filter { (_, exercise) ->
            activeSessionExerciseMatchesMuscleFilter(
                exercise = exercise,
                detail = exerciseDetailsById[exercise.exerciseId],
                muscleFilterKey = resolvedMuscleFilterKey,
            )
        }
        .filter { (_, exercise) ->
            activeSessionExerciseMatchesMuscleTarget(
                exercise = exercise,
                detail = exerciseDetailsById[exercise.exerciseId],
                bucketKey = resolvedTargetBucketKey,
                subcategoryKey = resolvedTargetSubcategoryKey,
            )
        }
    if (unstartedExercises.isEmpty()) return null

    if (resolvedTargetBucketKey != null || resolvedTargetSubcategoryKey != null) {
        val rankedTargetMatches = unstartedExercises
            .map { indexedExercise ->
                indexedExercise to smartMuscleTargetPickScore(
                    exercise = indexedExercise.value,
                    detail = exerciseDetailsById[indexedExercise.value.exerciseId],
                    bucketKey = resolvedTargetBucketKey,
                    subcategoryKey = resolvedTargetSubcategoryKey,
                )
            }
            .filter { (_, score) -> score > 0.0 }
            .sortedWith(
                compareByDescending<Pair<IndexedValue<SessionExercise>, Double>> { it.second }
                    .thenBy { it.first.index },
            )
        rankedTargetMatches.firstOrNull()?.let { return it.first.index }
    }

    val normalizedTarget = normalizeMuscleToken(smartTargetMuscle)
    if (normalizedTarget.isBlank()) return unstartedExercises.random(random).index

    val rankedMatches = unstartedExercises
        .map { indexedExercise ->
            indexedExercise to smartPickExerciseScore(
                exercise = indexedExercise.value,
                detail = exerciseDetailsById[indexedExercise.value.exerciseId],
                normalizedTargetMuscle = normalizedTarget,
            )
        }
        .filter { (_, score) -> score > 0.0 }
        .sortedWith(
            compareByDescending<Pair<IndexedValue<SessionExercise>, Double>> { it.second }
                .thenBy { it.first.index },
        )

    return rankedMatches.firstOrNull()?.first?.index ?: unstartedExercises.random(random).index
}

private fun smartMuscleTargetPickScore(
    exercise: SessionExercise,
    detail: ExerciseDetail?,
    bucketKey: String?,
    subcategoryKey: String?,
): Double {
    val resolvedBucket = normalizeMuscleTargetBucketKey(bucketKey)
    val resolvedSubcategory = normalizeMuscleTargetSubcategoryKey(subcategoryKey)
    if (resolvedBucket == null && resolvedSubcategory == null) return 0.0
    val contributions = resolveMuscleTargetContributions(
        exercise = exercise,
        detail = detail,
    )
    return contributions.sumOf { contribution ->
        when {
            resolvedSubcategory != null && contribution.subcategoryKey == resolvedSubcategory ->
                10.0 * contribution.weight
            resolvedSubcategory == null && resolvedBucket != null && contribution.bucketKey == resolvedBucket ->
                4.0 * contribution.weight
            else -> 0.0
        }
    }
}

internal fun reconcileSessionExerciseCompletionState(
    exercises: List<SessionExercise>,
    exerciseIndex: Int,
    updatedExercise: SessionExercise,
    promoteForLoggedSet: Boolean = false,
): SessionExercise {
    val previousExercise = exercises.getOrNull(exerciseIndex)
    val activityAdjustedExercise = when {
        promoteForLoggedSet && updatedExercise.hasLoggedSetInActiveWorkout() -> updatedExercise.copy(
            activitySequence = nextSessionExerciseActivitySequence(exercises),
        )
        !updatedExercise.hasLoggedSetInActiveWorkout() && updatedExercise.activitySequence != null -> updatedExercise.copy(activitySequence = null)
        else -> updatedExercise
    }
    val wasCompleted = previousExercise?.isFullyCompletedInActiveWorkout() == true
    val isCompleted = activityAdjustedExercise.isFullyCompletedInActiveWorkout()
    return when {
        isCompleted && !wasCompleted -> activityAdjustedExercise.copy(
            completionSequence = nextSessionExerciseCompletionSequence(exercises),
        )
        isCompleted -> activityAdjustedExercise
        activityAdjustedExercise.completionSequence != null -> activityAdjustedExercise.copy(completionSequence = null)
        else -> activityAdjustedExercise
    }
}

internal fun SessionExercise.withLoggedSets(updated: List<SessionSet>): SessionExercise {
    val last = updated.lastOrNull { it.completed }
    return copy(sets = updated, lastSetRepsInReserve = last?.setRir)
}

internal fun reorderActiveSessionSets(
    sets: List<SessionSet>,
    prioritizedCompletedSetId: Long? = null,
): List<SessionSet> {
    val prioritizedCompletedSet = prioritizedCompletedSetId?.let { setId ->
        sets.firstOrNull { it.id == setId && it.completed }
    }
    val orderedSets = buildList {
        addAll(
            sets.filter { set ->
                set.completed && set.id != prioritizedCompletedSetId
            },
        )
        prioritizedCompletedSet?.let { add(it) }
        addAll(sets.filterNot(SessionSet::completed))
    }
    return orderedSets.mapIndexed { index, set ->
        set.copy(setNumber = index + 1)
    }
}

internal fun toggleSessionSetCompleteInActiveSession(
    session: ActiveSession,
    exerciseIndex: Int,
    setIndex: Int,
    at: Instant = Instant.now(),
): ActiveSession {
    val exercise = session.exercises.getOrNull(exerciseIndex) ?: return session
    val targetSet = exercise.sets.getOrNull(setIndex) ?: return session
    val willCompleteSet = !targetSet.completed
    val baseSession = if (willCompleteSet) session.resume(at) else session
    val updatedExercises = baseSession.exercises.toMutableList()
    val updatedSets = updatedExercises[exerciseIndex].sets.toMutableList()
    updatedSets[setIndex] = targetSet.copy(
        completed = willCompleteSet,
        setRir = null,
        completedAtUtc = if (willCompleteSet) at.toString() else null,
    )
    val prioritizedSetId = updatedSets[setIndex].id.takeIf { updatedSets[setIndex].completed }
    val reorderedSets = reorderActiveSessionSets(
        sets = updatedSets,
        prioritizedCompletedSetId = prioritizedSetId,
    )
    updatedExercises[exerciseIndex] = updatedExercises[exerciseIndex].withLoggedSets(reorderedSets)
    updatedExercises[exerciseIndex] = reconcileSessionExerciseCompletionState(
        exercises = baseSession.exercises,
        exerciseIndex = exerciseIndex,
        updatedExercise = updatedExercises[exerciseIndex],
        promoteForLoggedSet = prioritizedSetId != null,
    )
    return baseSession.copy(exercises = updatedExercises)
}

internal fun logNextSessionSetInActiveSession(
    session: ActiveSession,
    exerciseIndex: Int,
    loggedAt: Instant = Instant.now(),
): ActiveSession {
    val resumedSession = session.resume(loggedAt)
    val updatedExercises = resumedSession.exercises.toMutableList()
    val exercise = updatedExercises[exerciseIndex]
    val updatedSets = exercise.sets.toMutableList()
    val nextIndex = updatedSets.indexOfFirst { !it.completed }
    if (nextIndex == -1) return resumedSession
    val nextSet = updatedSets[nextIndex]
    updatedSets[nextIndex] = nextSet.copy(
        completed = true,
        completedAtUtc = loggedAt.toString(),
        reps = nextSet.resolvedRepsForLogging(),
        weight = nextSet.resolvedWeightForLogging(),
    )
    val reorderedSets = reorderActiveSessionSets(
        sets = updatedSets,
        prioritizedCompletedSetId = nextSet.id,
    )
    updatedExercises[exerciseIndex] = reconcileSessionExerciseCompletionState(
        exercises = resumedSession.exercises,
        exerciseIndex = exerciseIndex,
        updatedExercise = exercise.withLoggedSets(reorderedSets),
        promoteForLoggedSet = true,
    )
    return resumedSession.copy(exercises = updatedExercises)
}

internal fun logAllSessionSetsInActiveSession(
    session: ActiveSession,
    exerciseIndex: Int,
    loggedAt: Instant = Instant.now(),
): ActiveSession {
    val resumedSession = session.resume(loggedAt)
    val updatedExercises = resumedSession.exercises.toMutableList()
    val exercise = updatedExercises[exerciseIndex]
    val updatedSets = exercise.sets.map { set ->
        set.copy(
            completed = true,
            completedAtUtc = set.completedAtUtc ?: loggedAt.toString(),
            reps = set.resolvedRepsForLogging(),
            weight = set.resolvedWeightForLogging(),
        )
    }
    updatedExercises[exerciseIndex] = reconcileSessionExerciseCompletionState(
        exercises = resumedSession.exercises,
        exerciseIndex = exerciseIndex,
        updatedExercise = exercise.withLoggedSets(updatedSets),
        promoteForLoggedSet = updatedSets.any(SessionSet::completed),
    )
    return resumedSession.copy(exercises = updatedExercises)
}

private fun sanitizeActiveSessionCompletionState(session: ActiveSession): ActiveSession {
    val fruitIconSession = ensureSessionFruitIcons(session)
    val normalizedExercises = fruitIconSession.exercises.map { exercise ->
        when {
            !exercise.hasLoggedSetInActiveWorkout() && exercise.activitySequence != null && exercise.completionSequence != null ->
                exercise.copy(activitySequence = null, completionSequence = null)
            !exercise.hasLoggedSetInActiveWorkout() && exercise.activitySequence != null ->
                exercise.copy(activitySequence = null)
            !exercise.isFullyCompletedInActiveWorkout() && exercise.completionSequence != null ->
                exercise.copy(completionSequence = null)
            else -> exercise
        }
    }
    return if (normalizedExercises == fruitIconSession.exercises) {
        fruitIconSession
    } else {
        fruitIconSession.copy(exercises = normalizedExercises)
    }
}

private fun buildHistoricalAnalytics(
    history: List<HistoricalExerciseSet>,
    profile: UserProfile?,
    nowUtc: Instant,
): HistoricalAnalytics {
    if (history.isEmpty()) {
        return HistoricalAnalytics(
            muscles = emptyList(),
            movements = emptyList(),
        )
    }

    val muscles = linkedMapOf<String, AnalyticsMuscleAccumulator>()
    val patternExposure = linkedMapOf<String, Double>()
    val planeExposure = linkedMapOf<String, Double>()
    var unilateralExposure = 0.0
    var totalLateralityExposure = 0.0

    history.forEach { set ->
        val stimulus = historicalStimulus(set)
        if (stimulus <= 0.0) return@forEach
        historicalMuscleContributions(set).forEach { (muscle, roleWeight) ->
            val accumulator = muscles.getOrPut(muscle) { AnalyticsMuscleAccumulator() }
            val weightedStimulus = stimulus * roleWeight
            val ageDays = Duration.between(set.completedAtUtc, nowUtc).toHours().toDouble() / 24.0
            if (ageDays <= 7.0) accumulator.weeklyStimulus += weightedStimulus
            accumulator.decayedFatigue += weightedStimulus * historicalDecayFactor(ageDays, set.classification)
        }
        set.movementPatterns
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { pattern ->
                patternExposure[pattern] = (patternExposure[pattern] ?: 0.0) + stimulus
            }
        set.planesOfMotion
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { plane ->
                planeExposure[plane] = (planeExposure[plane] ?: 0.0) + stimulus
            }
        val laterality = normalizeAnalyticsValue(set.laterality)
        if (laterality.isNotBlank()) {
            totalLateralityExposure += stimulus
            if (laterality != "bilateral") {
                unilateralExposure += stimulus
            }
        }
    }

    val goalVolume = ANALYTICS_BASE_WEEKLY_STIMULUS[profile?.goal] ?: ANALYTICS_BASE_WEEKLY_STIMULUS.getValue("General Fitness")
    val experienceFactor = ANALYTICS_EXPERIENCE_VOLUME_FACTOR[profile?.experience] ?: 1.0
    val muscleInsights = muscles.entries
        .map { (muscle, accumulator) ->
            val weeklyTarget = goalVolume * experienceFactor * analyticsMuscleMultiplier(muscle)
            val mev = weeklyTarget * 0.6
            val mrv = weeklyTarget * 1.45
            val readiness = analyticsClamp(1.0 - (accumulator.decayedFatigue / max(mrv, 1.0)), 0.05, 1.0)
            val volumeNeed = analyticsClamp((weeklyTarget - accumulator.weeklyStimulus) / max(weeklyTarget, 1.0), 0.0, 1.0)
            val volumeStatus = when {
                accumulator.weeklyStimulus < mev -> "BELOW_MEV"
                accumulator.weeklyStimulus > mrv -> "ABOVE_MRV"
                else -> "WITHIN_MAV"
            }
            WorkoutMuscleInsight(
                muscle = muscle,
                weeklyStimulus = accumulator.weeklyStimulus,
                readinessScore = readiness,
                priorityScore = volumeNeed * readiness,
                volumeStatus = volumeStatus,
            )
        }
        .sortedWith(
            compareByDescending<WorkoutMuscleInsight> { it.priorityScore }
                .thenByDescending { it.weeklyStimulus },
        )

    val maxPatternExposure = max(patternExposure.values.maxOrNull() ?: 0.0, 1.0)
    val maxPlaneExposure = max(planeExposure.values.maxOrNull() ?: 0.0, 1.0)
    val patternInsights = ANALYTICS_PATTERN_WEIGHTS.map { (pattern, weight) ->
        val exposure = patternExposure[pattern] ?: 0.0
        WorkoutMovementInsight(
            kind = "pattern",
            label = pattern,
            currentExposure = exposure,
            needScore = analyticsClamp(((maxPatternExposure * weight) - exposure) / max(maxPatternExposure * weight, 1.0), 0.0, 1.0),
        )
    }
    val planeInsights = ANALYTICS_PLANE_WEIGHTS.map { (plane, weight) ->
        val exposure = planeExposure[plane] ?: 0.0
        WorkoutMovementInsight(
            kind = "plane",
            label = plane,
            currentExposure = exposure,
            needScore = analyticsClamp(((maxPlaneExposure * weight) - exposure) / max(maxPlaneExposure * weight, 1.0), 0.0, 1.0),
        )
    }
    val unilateralShare = if (totalLateralityExposure <= 0.0) 0.0 else unilateralExposure / totalLateralityExposure
    val lateralityInsight = WorkoutMovementInsight(
        kind = "laterality",
        label = "Unilateral balance",
        currentExposure = unilateralShare,
        needScore = analyticsClamp(
            (ANALYTICS_UNILATERAL_TARGET_SHARE - unilateralShare) / max(ANALYTICS_UNILATERAL_TARGET_SHARE, 0.01),
            0.0,
            1.0,
        ),
    )

    return HistoricalAnalytics(
        muscles = muscleInsights,
        movements = (patternInsights + planeInsights + lateralityInsight)
            .sortedWith(
                compareByDescending<WorkoutMovementInsight> { it.needScore }
                    .thenByDescending { it.currentExposure },
            ),
    )
}

private fun buildProjectedAnalytics(
    workout: WorkoutPlan,
    exerciseDetailsById: Map<Long, ExerciseDetail>,
): ProjectedAnalytics {
    if (workout.exercises.isEmpty()) {
        return ProjectedAnalytics(
            muscles = emptyList(),
            movements = emptyList(),
        )
    }

    val muscleExposure = linkedMapOf<String, ProjectedContributionAccumulator>()
    val patternExposure = linkedMapOf<String, ProjectedContributionAccumulator>()
    val planeExposure = linkedMapOf<String, ProjectedContributionAccumulator>()
    var unilateralExposure = 0.0
    var totalLateralityExposure = 0.0

    workout.exercises.forEach { exercise ->
        val detail = exerciseDetailsById[exercise.exerciseId]
        projectedMuscleContributions(exercise, detail).forEach { (muscle, weight) ->
            val accumulator = muscleExposure.getOrPut(muscle) { ProjectedContributionAccumulator() }
            accumulator.exposure += exercise.sets * weight
            accumulator.exerciseIds += exercise.exerciseId
        }
        detail?.movementPatterns
            .orEmpty()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { pattern ->
                val accumulator = patternExposure.getOrPut(pattern) { ProjectedContributionAccumulator() }
                accumulator.exposure += exercise.sets.toDouble()
                accumulator.exerciseIds += exercise.exerciseId
            }
        detail?.planesOfMotion
            .orEmpty()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .forEach { plane ->
                val accumulator = planeExposure.getOrPut(plane) { ProjectedContributionAccumulator() }
                accumulator.exposure += exercise.sets.toDouble()
                accumulator.exerciseIds += exercise.exerciseId
            }
        val laterality = normalizeAnalyticsValue(detail?.laterality)
        if (laterality.isNotBlank()) {
            totalLateralityExposure += exercise.sets
            if (laterality != "bilateral") {
                unilateralExposure += exercise.sets
            }
        }
    }

    val totalMuscleExposure = muscleExposure.values.sumOf { it.exposure }.takeIf { it > 0.0 } ?: 1.0
    val projectedMuscles = muscleExposure.entries
        .map { (muscle, accumulator) ->
            ProjectedMuscleInsight(
                muscle = muscle,
                contribution = accumulator.exposure,
                share = accumulator.exposure / totalMuscleExposure,
                exerciseCount = accumulator.exerciseIds.size,
            )
        }
        .sortedWith(
            compareByDescending<ProjectedMuscleInsight> { it.contribution }
                .thenByDescending { it.exerciseCount },
        )

    val projectedMovements = buildList {
        val totalPatternExposure = patternExposure.values.sumOf { it.exposure }.takeIf { it > 0.0 } ?: 1.0
        patternExposure.entries
            .sortedByDescending { it.value.exposure }
            .forEach { (pattern, accumulator) ->
                add(
                    ProjectedMovementInsight(
                        kind = "pattern",
                        label = pattern,
                        exposure = accumulator.exposure,
                        share = accumulator.exposure / totalPatternExposure,
                        exerciseCount = accumulator.exerciseIds.size,
                    ),
                )
            }

        val totalPlaneExposure = planeExposure.values.sumOf { it.exposure }.takeIf { it > 0.0 } ?: 1.0
        planeExposure.entries
            .sortedByDescending { it.value.exposure }
            .forEach { (plane, accumulator) ->
                add(
                    ProjectedMovementInsight(
                        kind = "plane",
                        label = plane,
                        exposure = accumulator.exposure,
                        share = accumulator.exposure / totalPlaneExposure,
                        exerciseCount = accumulator.exerciseIds.size,
                    ),
                )
            }

        if (totalLateralityExposure > 0.0) {
            add(
                ProjectedMovementInsight(
                    kind = "laterality",
                    label = "Unilateral balance",
                    exposure = unilateralExposure / totalLateralityExposure,
                    share = unilateralExposure / totalLateralityExposure,
                    exerciseCount = workout.exercises.count {
                        normalizeAnalyticsValue(exerciseDetailsById[it.exerciseId]?.laterality).isNotBlank()
                    },
                ),
            )
        }
    }

    return ProjectedAnalytics(
        muscles = projectedMuscles,
        movements = projectedMovements,
    )
}

private fun projectedMuscleContributions(
    exercise: WorkoutExercise,
    detail: ExerciseDetail?,
): List<Pair<String, Double>> {
    return buildList {
        add(exercise.targetMuscleGroup to ANALYTICS_ROLE_WEIGHT_PRIME)
        detail?.primeMover
            ?.takeIf { !it.equals(exercise.targetMuscleGroup, ignoreCase = true) }
            ?.takeIf { it.isNotBlank() }
            ?.let { add(it to ANALYTICS_ROLE_WEIGHT_PRIME) }
        detail?.secondaryMuscle
            ?.takeIf { it.isNotBlank() }
            ?.let { add(it to ANALYTICS_ROLE_WEIGHT_SECONDARY) }
        detail?.tertiaryMuscle
            ?.takeIf { it.isNotBlank() }
            ?.let { add(it to ANALYTICS_ROLE_WEIGHT_TERTIARY) }
    }.distinctBy { it.first.lowercase() }
}

private fun historicalMuscleContributions(set: HistoricalExerciseSet): List<Pair<String, Double>> {
    return buildList {
        set.targetMuscleGroup?.takeIf { it.isNotBlank() }?.let { add(it to ANALYTICS_ROLE_WEIGHT_PRIME) }
        set.secondaryMuscle?.takeIf { it.isNotBlank() }?.let { add(it to ANALYTICS_ROLE_WEIGHT_SECONDARY) }
        set.tertiaryMuscle?.takeIf { it.isNotBlank() }?.let { add(it to ANALYTICS_ROLE_WEIGHT_TERTIARY) }
    }
}

private fun historicalStimulus(set: HistoricalExerciseSet): Double {
    val reps = set.actualReps ?: parseRepRangeMidpoint(set.targetReps)
    val repWeight = reps?.let(::historicalRepStimulusWeight) ?: 0.8
    val effortWeight = historicalEffortWeight(set.setRir ?: set.lastSetRir.takeIf { set.effortAppliesToSet })
    val completionWeight = if (set.completed) 1.0 else 0.35
    val compoundBonus = if (normalizeAnalyticsValue(set.classification).contains("compound")) 1.08 else 1.0
    return repWeight * effortWeight * completionWeight * compoundBonus
}

private fun historicalEffortWeight(rir: Int?): Double {
    return when {
        rir == null -> 0.85
        rir <= 2 -> 1.0
        rir == 3 -> 0.9
        rir == 4 -> 0.72
        else -> 0.45
    }
}

private fun historicalRepStimulusWeight(reps: Int): Double {
    return when (reps) {
        in 1..2 -> 0.65
        in 3..5 -> 0.95
        in 6..12 -> 1.0
        in 13..20 -> 0.88
        else -> 0.75
    }
}

private fun historicalDecayFactor(ageDays: Double, classification: String?): Double {
    val halfLife = if (normalizeAnalyticsValue(classification).contains("compound")) 2.5 else 1.8
    return 0.5.pow(ageDays / halfLife)
}

private fun parseRepRangeMidpoint(raw: String): Int? {
    val digits = raw
        .split("-", "to", "–")
        .mapNotNull { token -> token.trim().toIntOrNull() }
    return when (digits.size) {
        0 -> null
        1 -> digits.first()
        else -> (digits.first() + digits.last()) / 2
    }
}

private fun analyticsMuscleMultiplier(muscle: String): Double {
    return when (muscle) {
        "Quadriceps", "Glutes", "Hamstrings", "Back", "Chest" -> 1.15
        "Shoulders", "Trapezius" -> 1.0
        "Calves", "Biceps", "Triceps", "Forearms", "Abdominals", "Adductors", "Abductors" -> 0.8
        else -> 0.95
    }
}

private fun analyticsClamp(value: Double, minValue: Double, maxValue: Double): Double {
    return when {
        value < minValue -> minValue
        value > maxValue -> maxValue
        else -> value
    }
}

private fun normalizeAnalyticsValue(value: String?): String {
    return value
        ?.trim()
        ?.lowercase()
        ?.replace("_", " ")
        ?.replace("-", " ")
        ?.replace(Regex("\\s+"), " ")
        .orEmpty()
}

internal fun canFinishActiveSession(exerciseCount: Int): Boolean = exerciseCount > 0

internal fun historyReusePlanTitle(originalTitle: String, mode: HistoryReuseMode): String = when (mode) {
    HistoryReuseMode.ExactCopy -> "$originalTitle Replay"
    HistoryReuseMode.RefreshPrescription -> "$originalTitle Refreshed"
}

internal fun historyReusePlanSubtitle(mode: HistoryReuseMode): String = when (mode) {
    HistoryReuseMode.ExactCopy -> "History reuse • Exact copy • Edit before starting"
    HistoryReuseMode.RefreshPrescription -> "History reuse • Refreshed prescription • Edit before starting"
}

internal fun historyReusePlanOrigin(mode: HistoryReuseMode): String = when (mode) {
    HistoryReuseMode.ExactCopy -> "history_reuse_exact"
    HistoryReuseMode.RefreshPrescription -> "history_reuse_refreshed"
}

internal fun historyReuseConfirmationMessage(workoutTitle: String, mode: HistoryReuseMode): String = when (mode) {
    HistoryReuseMode.ExactCopy -> "$workoutTitle added to My Plan as an exact copy."
    HistoryReuseMode.RefreshPrescription -> "$workoutTitle added to My Plan with refreshed prescriptions."
}

internal fun sessionSetFromHistoryReuseDraft(
    draft: WorkoutExerciseSetDraft,
    fallbackTargetReps: String,
): SessionSet {
    if (draft.workUnitValues.isNotEmpty()) {
        return SessionSet(
            setNumber = draft.setNumber,
            targetReps = "",
            workUnitValues = draft.workUnitValues,
            recommendationSource = draft.recommendationSource,
            recommendationConfidence = draft.recommendationConfidence,
        )
    }
    val targetReps = draft.targetReps.ifBlank { fallbackTargetReps }
    val recommendedReps = draft.recommendedReps ?: draft.reps
    return SessionSet(
        setNumber = draft.setNumber,
        targetReps = targetReps,
        recommendedReps = recommendedReps,
        recommendedWeight = dev.toastlabs.toastlift.data.formatRecommendedWeight(draft.recommendedWeight ?: draft.weight),
        reps = draft.reps?.toString()
            ?: recommendedReps?.toString()
            ?: targetReps.substringBefore('-').trim().ifBlank { targetReps.trim() },
        weight = dev.toastlabs.toastlift.data.formatRecommendedWeight(draft.weight ?: draft.recommendedWeight),
        workUnitValues = draft.workUnitValues,
        recommendationSource = draft.recommendationSource,
        recommendationConfidence = draft.recommendationConfidence,
    )
}

internal fun generatedSessionSetNumbers(plannedSetCount: Int): IntRange =
    1..plannedSetCount.coerceAtLeast(1)

internal fun firstSkippedExerciseFeedbackPrompt(session: ActiveSession): SkippedExerciseFeedbackPrompt? {
    val skippedExercise = session.exercises.firstOrNull { exercise -> exercise.sets.none(SessionSet::completed) } ?: return null
    return SkippedExerciseFeedbackPrompt(
        exerciseId = skippedExercise.exerciseId,
        exerciseName = skippedExercise.name,
        workoutTitle = session.title,
        workoutOrigin = session.origin,
        workoutFocusKey = session.focusKey,
        sessionStartedAtUtc = session.startedAtUtc,
    )
}

internal fun redistributedSetsForSkippedSession(plannedSets: Int): Int {
    return (plannedSets * 0.15).toInt().coerceIn(1, 2)
}

internal fun unskipSessionMenuLabel(session: PlannedSession): String {
    return "Unskip Week ${session.weekNumber} Day ${session.dayIndex + 1}"
}

internal fun programFocusLabel(focus: SessionFocus): String = when (SessionFocus.toFocusKey(focus)) {
    "upper_body" -> "Upper Body"
    "lower_body" -> "Lower Body"
    "push_day" -> "Push"
    "pull_day" -> "Pull"
    "legs_day" -> "Legs"
    "chest_day" -> "Chest"
    "back_day" -> "Back"
    "shoulders_arms_day" -> "Shoulders + Arms"
    FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY -> "UPPER-PUSH-S (chest/delts/tri HEAVY)"
    FORMULA_A_LOWER_HIGH_REPS_FOCUS_KEY -> "LOWER-H (legs/abs HIGH REPS)"
    FORMULA_A_UPPER_PULL_STRENGTH_FOCUS_KEY -> "UPPER-PULL-S (back/biceps HEAVY)"
    FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY -> "UPPER-PUSH-H (chest/delts/tri HIGH REPS)"
    FORMULA_A_LOWER_STRENGTH_FOCUS_KEY -> "LOWER-S (legs/abs HEAVY)"
    FORMULA_A_UPPER_PULL_HIGH_REPS_FOCUS_KEY -> "UPPER-PULL-H (back/biceps HIGH REPS)"
    FORMULA_B_GLUTES_HAMSTRINGS_STRENGTH_FOCUS_KEY -> "GLUTES+HAMSTRINGS-S (HEAVY)"
    FORMULA_B_UPPER_CHEST_HIGH_REPS_FOCUS_KEY -> "UPPER CHEST-H (HIGH REPS)"
    FORMULA_B_REAR_SIDE_DELTS_STRENGTH_FOCUS_KEY -> "REAR DELTS + SIDE DELTS-S (HEAVY)"
    FORMULA_B_GLUTES_HAMSTRINGS_HIGH_REPS_FOCUS_KEY -> "GLUTES+HAMSTRINGS-H (HIGH REPS)"
    FORMULA_B_UPPER_CHEST_STRENGTH_FOCUS_KEY -> "UPPER CHEST-S (HEAVY)"
    FORMULA_B_REAR_SIDE_DELTS_HIGH_REPS_FOCUS_KEY -> "REAR DELTS + SIDE DELTS-H (HIGH REPS)"
    else -> "Full Body"
}

internal fun isClosedProgramSession(status: SessionStatus): Boolean = when (status) {
    SessionStatus.COMPLETED,
    SessionStatus.SKIPPED,
    SessionStatus.MIGRATED,
    -> true
    SessionStatus.UPCOMING,
    SessionStatus.IN_PROGRESS,
    -> false
}

internal fun weekTypeLabel(weekType: dev.toastlabs.toastlift.data.WeekType?): String? = when (weekType) {
    dev.toastlabs.toastlift.data.WeekType.ACCUMULATION -> "Accumulation"
    dev.toastlabs.toastlift.data.WeekType.INTENSIFICATION -> "Intensification"
    dev.toastlabs.toastlift.data.WeekType.DELOAD -> "Deload"
    dev.toastlabs.toastlift.data.WeekType.TEST -> "Test"
    null -> null
}

internal fun buildUpcomingProgramSessionSummaries(
    sessions: List<PlannedSession>,
    exercisesBySessionId: Map<Long, List<PlannedSessionExercise>>,
    exerciseNameById: Map<Long, String>,
    limit: Int = UPCOMING_PROGRAM_SESSIONS_LIMIT,
): List<UpcomingProgramSessionSummary> {
    return sessions
        .sortedBy { it.sequenceNumber }
        .take(limit)
        .mapIndexed { index, session ->
            val exerciseNames = exercisesBySessionId[session.id]
                .orEmpty()
                .sortedBy { it.sortOrder }
                .mapNotNull { exerciseNameById[it.exerciseId] }
                .distinct()
            UpcomingProgramSessionSummary(
                sessionId = session.id,
                weekNumber = session.weekNumber,
                dayNumber = session.dayIndex + 1,
                sequenceOffset = index,
                focusLabel = programFocusLabel(session.focusKey),
                plannedSets = session.plannedSets,
                timeBudgetMinutes = session.timeBudgetMinutes,
                exerciseNames = exerciseNames,
            )
        }
}

internal fun buildProgramProgressSummary(
    program: TrainingProgram,
    weeks: List<dev.toastlabs.toastlift.data.PlannedWeek>,
    sessions: List<PlannedSession>,
    checkpoints: List<ProgramCheckpoint>,
    nextSession: PlannedSession?,
): ProgramProgressSummary {
    val orderedSessions = sessions.sortedBy { it.sequenceNumber }
    val highestWeekNumber = maxOf(
        program.totalWeeks,
        orderedSessions.maxOfOrNull { it.weekNumber } ?: 0,
        weeks.maxOfOrNull { it.weekNumber } ?: 0,
    ).coerceAtLeast(1)
    val sessionsByWeek = orderedSessions.groupBy { it.weekNumber }
    val weeksByNumber = weeks.associateBy { it.weekNumber }
    val checkpointsByWeek = checkpoints.groupBy { it.weekNumber }
    val currentWeekNumber = nextSession?.weekNumber
        ?: orderedSessions.firstOrNull { !isClosedProgramSession(it.status) }?.weekNumber
        ?: orderedSessions.maxOfOrNull { it.weekNumber }
        ?: highestWeekNumber

    val weekSummaries = (1..highestWeekNumber).map { weekNumber ->
        val weekSessions = sessionsByWeek[weekNumber].orEmpty()
        val checkpointStatus = checkpointsByWeek[weekNumber]
            ?.map { it.status }
            ?.let { statuses ->
                when {
                    statuses.all { it == dev.toastlabs.toastlift.data.CheckpointStatus.COMPLETED } -> dev.toastlabs.toastlift.data.CheckpointStatus.COMPLETED
                    statuses.any { it == dev.toastlabs.toastlift.data.CheckpointStatus.PENDING } -> dev.toastlabs.toastlift.data.CheckpointStatus.PENDING
                    else -> dev.toastlabs.toastlift.data.CheckpointStatus.SKIPPED
                }
            }
        val completedSessions = weekSessions.count { it.status == SessionStatus.COMPLETED }
        val skippedSessions = weekSessions.count { it.status == SessionStatus.SKIPPED }
        ProgramWeekProgressSummary(
            weekNumber = weekNumber,
            weekTypeLabel = weekTypeLabel(weeksByNumber[weekNumber]?.weekType),
            statusLabel = when {
                weekSessions.isEmpty() && weekNumber == currentWeekNumber -> "Current"
                weekSessions.isEmpty() && weekNumber < currentWeekNumber -> "Closed"
                weekSessions.isEmpty() -> "Queued"
                weekSessions.all { isClosedProgramSession(it.status) } -> "Done"
                weekNumber == currentWeekNumber -> "Current"
                weekNumber < currentWeekNumber -> "Closed"
                else -> "Queued"
            },
            isCurrentWeek = weekNumber == currentWeekNumber,
            completedSessions = completedSessions,
            skippedSessions = skippedSessions,
            totalSessions = weekSessions.size,
            sessionStatuses = weekSessions.map { it.status },
            checkpointStatus = checkpointStatus,
        )
    }

    return ProgramProgressSummary(
        currentWeekNumber = currentWeekNumber,
        totalWeeks = highestWeekNumber,
        completedSessions = orderedSessions.count { it.status == SessionStatus.COMPLETED },
        skippedSessions = orderedSessions.count { it.status == SessionStatus.SKIPPED },
        remainingSessions = orderedSessions.count { !isClosedProgramSession(it.status) },
        totalSessions = orderedSessions.size,
        completedWeeks = weekSummaries.count { it.totalSessions > 0 && it.sessionStatuses.all(::isClosedProgramSession) },
        completedCheckpoints = checkpoints.count { it.status == dev.toastlabs.toastlift.data.CheckpointStatus.COMPLETED },
        totalCheckpoints = checkpoints.size,
        weekSummaries = weekSummaries,
    )
}

private data class MuscleContribution(
    val bucketKey: String,
    val muscleKey: String,
    val weight: Double,
)

private data class WeeklyMuscleTargetAccumulator(
    val key: String,
    val label: String,
    val muscles: LinkedHashMap<String, MuscleAccumulator>,
)

private data class MuscleAccumulator(
    val key: String,
    val label: String,
    val targetMultiplier: Double,
    var targetSets: Double = 0.0,
    var completedSets: Double = 0.0,
)

private data class CollectiveMuscleAccumulator(
    val key: String,
    val label: String,
    val subtitle: String?,
    val region: CollectiveMuscleRegion,
    val baselineTargetSets: Double,
    val upperTargetSets: Double,
    var directSets: Double = 0.0,
    var indirectWeightedSets: Double = 0.0,
) {
    val completedSets: Double get() = directSets + indirectWeightedSets
}

private val weeklyMuscleTargetDateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM")
private val weeklyMuscleTargetBaseByGoal = mapOf(
    "Strength" to 8.5,
    "Hypertrophy" to 12.0,
    "Conditioning" to 7.0,
    "Fat Loss" to 9.0,
    "General Fitness" to 9.5,
)
private val weeklyMuscleTargetExperienceFactorByLevel = mapOf(
    "Beginner" to 0.85,
    "Intermediate" to 1.0,
    "Advanced" to 1.12,
)

internal fun buildWeeklyMuscleTargetSummary(
    profile: UserProfile,
    rows: List<WeeklyMuscleTargetWorkoutRow>,
    exerciseDetailsById: Map<Long, ExerciseDetail>,
    now: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
    historyLimit: Int = 4,
): WeeklyMuscleTargetSummary {
    val currentWeekStart = now.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
    val weekStarts = (historyLimit - 1 downTo 0).map { offset ->
        currentWeekStart.minusWeeks(offset.toLong())
    }
    val rowsByWeekStart = rows.mapNotNull { row ->
        runCatching {
            Instant.parse(row.workoutOccurredAtUtc)
                .atZone(zoneId)
                .toLocalDate()
                .with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        }.getOrNull()?.let { weekStart -> weekStart to row }
    }.groupBy(keySelector = { it.first }, valueTransform = { it.second })
    val weekSummaries = weekStarts.mapIndexed { index, weekStart ->
        buildWeeklyMuscleTargetWeekSummary(
            profile = profile,
            weekIndex = index + 1,
            weekStart = weekStart,
            rows = rowsByWeekStart[weekStart].orEmpty(),
            exerciseDetailsById = exerciseDetailsById,
        )
    }

    val currentWeek = weekSummaries.last()
    val history = weekSummaries
        .map {
            WeeklyMuscleTargetHistorySummary(
                weekNumber = it.weekNumber,
                completionRatio = it.overallCompletionRatio,
                range = it.range,
                bucketCompletionRatios = it.groupSummaries.associate { group ->
                    group.key to if (group.targetSets > 0.0) group.completedSets / group.targetSets else 0.0
                },
                collectiveBaselineHitCount = it.collectiveMuscleSummaries.count { muscle ->
                    muscle.completedSets >= muscle.baselineTargetSets
                },
                collectiveMuscleCount = it.collectiveMuscleSummaries.size,
                collectiveRegionBaselineHitCounts = CollectiveMuscleRegion.entries.associate { region ->
                    region.storageKey to it.collectiveMuscleSummaries.count { muscle ->
                        muscle.region == region && muscle.completedSets >= muscle.baselineTargetSets
                    }
                },
            )
        }

    return currentWeek.copy(history = history)
}

private fun buildWeeklyMuscleTargetWeekSummary(
    profile: UserProfile,
    weekIndex: Int,
    weekStart: LocalDate,
    rows: List<WeeklyMuscleTargetWorkoutRow>,
    exerciseDetailsById: Map<Long, ExerciseDetail>,
): WeeklyMuscleTargetSummary {
    val accumulators = muscleTargetBuckets().associate { bucket ->
        bucket.key to WeeklyMuscleTargetAccumulator(
            key = bucket.key,
            label = "${bucket.label} Muscles",
            muscles = LinkedHashMap<String, MuscleAccumulator>().apply {
                muscleTargetSubcategoriesForBucket(bucket.key).forEach { subcategory ->
                    put(
                        subcategory.key,
                        MuscleAccumulator(
                            key = subcategory.key,
                            label = subcategory.label,
                            targetMultiplier = subcategory.targetMultiplier,
                            targetSets = weeklyTargetSetsForMuscle(
                                profile = profile,
                                targetMultiplier = subcategory.targetMultiplier,
                            ),
                        ),
                    )
                }
            },
        )
    }

    val collectiveAccumulators = linkedMapOf<String, CollectiveMuscleAccumulator>().apply {
        collectiveMuscleTargetSpecs().forEach { spec ->
            put(
                spec.key,
                CollectiveMuscleAccumulator(
                    key = spec.key,
                    label = spec.label,
                    subtitle = spec.subtitle,
                    region = spec.region,
                    baselineTargetSets = spec.baselineSetsPerWeek,
                    upperTargetSets = spec.optimalUpperSetsPerWeek,
                ),
            )
        }
    }

    rows.forEach rowLoop@{ row ->
        if (row.completedSetCount <= 0) return@rowLoop
        val detail = exerciseDetailsById[row.exerciseId]
        val setCount = row.completedSetCount.toDouble()
        val contributions = resolveMuscleContributions(detail = detail)
        applyMuscleContributions(
            accumulators = accumulators,
            contributions = contributions,
            setCount = setCount,
        )
        resolveCollectiveMuscleTargetContributions(detail = detail).forEach { contribution ->
            val collective = collectiveAccumulators[contribution.key] ?: return@forEach
            val weightedSets = setCount * contribution.weight
            if (contribution.weight >= 1.0) {
                collective.directSets += weightedSets
            } else {
                collective.indirectWeightedSets += weightedSets
            }
        }
    }

    val groupSummaries = muscleTargetBuckets().mapNotNull { bucket ->
        val group = accumulators.getValue(bucket.key)
        val muscles = group.muscles.values
            .filter { it.targetSets > 0.0 || it.completedSets > 0.0 }
            .map {
                WeeklyMuscleTargetMuscleSummary(
                    key = it.key,
                    bucketKey = group.key,
                    label = it.label,
                    completedSets = it.completedSets,
                    targetSets = it.targetSets,
                )
            }
        val targetSets = muscles.sumOf { it.targetSets }
        val completedSets = muscles.sumOf { it.completedSets }
        if (targetSets <= 0.0 && completedSets <= 0.0) {
            null
        } else {
            WeeklyMuscleTargetGroupSummary(
                key = group.key,
                label = group.label,
                completedSets = completedSets,
                targetSets = targetSets,
                muscleSummaries = muscles,
            )
        }
    }

    val targetSets = groupSummaries.sumOf { it.targetSets }
    val completedSets = groupSummaries.sumOf { it.completedSets }
    val collectiveMuscleSummaries = collectiveAccumulators.values.map { collective ->
        WeeklyCollectiveMuscleSummary(
            key = collective.key,
            label = collective.label,
            subtitle = collective.subtitle,
            region = collective.region,
            completedSets = collective.completedSets,
            directSets = collective.directSets,
            indirectWeightedSets = collective.indirectWeightedSets,
            baselineTargetSets = collective.baselineTargetSets,
            upperTargetSets = collective.upperTargetSets,
        )
    }

    return WeeklyMuscleTargetSummary(
        weekNumber = weekIndex,
        overallCompletionRatio = if (targetSets > 0.0) completedSets / targetSets else 0.0,
        completedSets = completedSets,
        targetSets = targetSets,
        range = WeeklyMuscleTargetRange(
            start = weekStart,
            end = weekStart.plusDays(6),
        ),
        groupSummaries = groupSummaries,
        history = emptyList(),
        balanceInsight = weeklyMuscleTargetBalanceInsight(groupSummaries),
        collectiveMuscleSummaries = collectiveMuscleSummaries,
    )
}

private fun applyMuscleContributions(
    accumulators: Map<String, WeeklyMuscleTargetAccumulator>,
    contributions: List<MuscleContribution>,
    setCount: Double,
) {
    contributions.forEach { contribution ->
        val group = accumulators[contribution.bucketKey] ?: return@forEach
        val accumulator = group.muscles[contribution.muscleKey] ?: return@forEach
        accumulator.completedSets += setCount * contribution.weight
    }
}

private fun weeklyMuscleTargetBalanceInsight(groups: List<WeeklyMuscleTargetGroupSummary>): String? {
    val groupsByKey = groups.associateBy { it.key }
    val push = groupsByKey[MuscleTargetBucketKey.Push.storageKey]
    val pull = groupsByKey[MuscleTargetBucketKey.Pull.storageKey]
    if (push != null && pull != null && (push.completedSets > 0.0 || pull.completedSets > 0.0)) {
        val lead = if (push.completedSets >= pull.completedSets) push else pull
        val lag = if (lead == push) pull else push
        val difference = (lead.completedSets - lag.completedSets).coerceAtLeast(0.0)
        return if (difference < 2.0) {
            "Push and pull work are balanced within 2 weighted sets this week."
        } else {
            "${lag.label.removeSuffix(" Muscles")} is trailing ${lead.label.removeSuffix(" Muscles")} by ${weeklyTargetSetCountLabel(difference)}."
        }
    }

    val legs = groupsByKey[MuscleTargetBucketKey.Legs.storageKey] ?: return null
    val legPrimaries = legs.muscleSummaries
        .filter { muscle -> muscle.key in setOf("quadriceps", "hamstrings", "glutes") }
        .filter { muscle -> muscle.completedSets > 0.0 || muscle.targetSets > 0.0 }
    if (legPrimaries.size < 2) return null
    val lead = legPrimaries.maxByOrNull { it.completedSets } ?: return null
    val lag = legPrimaries.minByOrNull { it.completedSets } ?: return null
    val difference = (lead.completedSets - lag.completedSets).coerceAtLeast(0.0)
    return if (difference < 2.0) {
        "Quadriceps, hamstrings, and glutes are balanced within 2 weighted sets this week."
    } else {
        "${lag.label} is trailing ${lead.label} by ${weeklyTargetSetCountLabel(difference)}."
    }
}

private fun weeklyTargetSetCountLabel(value: Double): String {
    val formatted = if (value % 1.0 == 0.0) {
        value.roundToInt().toString()
    } else {
        "%.1f".format(value)
    }
    return "$formatted weighted set${if (formatted == "1") "" else "s"}"
}

private fun weeklyTargetSetsForMuscle(profile: UserProfile, targetMultiplier: Double): Double {
    val base = weeklyMuscleTargetBaseByGoal[profile.goal] ?: weeklyMuscleTargetBaseByGoal.getValue("General Fitness")
    val experienceFactor = weeklyMuscleTargetExperienceFactorByLevel[profile.experience] ?: 1.0
    return base * experienceFactor * targetMultiplier
}

internal fun weeklyMuscleTargetRangeLabel(range: WeeklyMuscleTargetRange): String {
    return "${range.start.format(weeklyMuscleTargetDateFormatter)} - ${range.end.format(weeklyMuscleTargetDateFormatter)}"
}

private fun resolveMuscleContributions(
    detail: ExerciseDetail?,
): List<MuscleContribution> {
    return resolveMuscleTargetContributions(detail).map { contribution ->
        MuscleContribution(
            bucketKey = contribution.bucketKey,
            muscleKey = contribution.subcategoryKey,
            weight = contribution.weight,
        )
    }
}

private fun normalizeMuscleToken(value: String?): String {
    return value
        .orEmpty()
        .trim()
        .lowercase()
        .replace("-", " ")
        .replace(Regex("\\s+"), " ")
}

private fun String.containsMuscleTokenTerm(term: String): Boolean {
    val normalizedTerm = normalizeMuscleToken(term)
    return Regex("(^|\\s)${Regex.escape(normalizedTerm)}($|\\s)").containsMatchIn(this)
}

private fun muscleFamilyKey(value: String?): String? {
    val normalized = normalizeMuscleToken(value)
    if (normalized.isBlank()) return null
    normalizeMuscleTargetSubcategoryKey(value)?.let { return it }
    return when {
        normalized.contains("rear delt") || normalized.contains("posterior delt") -> "rear_delts"
        normalized.contains("front delt") || normalized.contains("anterior delt") -> "front_delts"
        normalized.contains("side delt") || normalized.contains("lateral delt") || normalized.contains("middle delt") ||
            normalized.contains("medial delt") -> "side_delts"
        normalized.contains("delt") || normalized.contains("shoulder") -> "shoulders"
        normalized.containsMuscleTokenTerm("lat") || normalized.containsMuscleTokenTerm("latissimus") ||
            normalized.containsMuscleTokenTerm("lats") -> "lats"
        normalized.contains("rhomboid") -> "rhomboids"
        normalized.contains("trap") -> "traps"
        normalized.contains("tricep") -> "triceps"
        normalized.contains("pec") || normalized.contains("chest") -> "chest"
        normalized.contains("glute") -> "glutes"
        normalized.contains("hamstring") || normalized.contains("biceps femoris") || normalized.contains("semitendinosus") ||
            normalized.contains("semimembranosus") -> "hamstrings"
        normalized.contains("forearm") || normalized.contains("brachioradialis") ||
            normalized.contains("flexor carpi") -> "forearms"
        normalized.contains("bicep") || normalized.contains("brachialis") -> "biceps"
        normalized.contains("quad") || normalized.contains("vastus") || normalized.contains("rectus femoris") -> "quadriceps"
        normalized.contains("calf") || normalized.contains("gastrocnemius") || normalized.contains("soleus") -> "calves"
        normalized.contains("adductor") -> "adductors"
        normalized.contains("abductor") -> "abductors"
        normalized.contains("abdom") || normalized.contains("oblique") || normalized.contains("transverse abdominis") -> "core"
        normalized.contains("erector") || normalized.contains("lower back") -> "erector_spinae"
        else -> null
    }
}

private fun muscleMatchScore(targetMuscle: String, candidateMuscle: String?): Double {
    val normalizedCandidate = normalizeMuscleToken(candidateMuscle)
    if (normalizedCandidate.isBlank()) return 0.0
    if (normalizedCandidate == targetMuscle) return 1.0

    val targetFamily = muscleFamilyKey(targetMuscle)
    val candidateFamily = muscleFamilyKey(normalizedCandidate)
    if (targetFamily != null && targetFamily == candidateFamily) return 0.72

    return if (
        normalizedCandidate.contains(targetMuscle) ||
        targetMuscle.contains(normalizedCandidate)
    ) {
        0.4
    } else {
        0.0
    }
}

internal fun smartPickExerciseScore(
    exercise: SessionExercise,
    detail: ExerciseDetail?,
    normalizedTargetMuscle: String,
): Double {
    val roleScore = listOf(
        muscleMatchScore(normalizedTargetMuscle, detail?.primeMover) * 4.0,
        muscleMatchScore(normalizedTargetMuscle, exercise.targetMuscleGroup) * 3.1,
        muscleMatchScore(normalizedTargetMuscle, detail?.secondaryMuscle) * 1.9,
        muscleMatchScore(normalizedTargetMuscle, detail?.tertiaryMuscle) * 1.2,
    ).sum()
    if (roleScore <= 0.0) return 0.0

    val compoundBonus = when (exercise.equipment.lowercase()) {
        "barbell", "machine", "cable", "smith machine", "lever machine" -> 0.18
        else -> 0.0
    }
    return roleScore + compoundBonus
}

class ToastLiftViewModel(private val container: AppContainer) : ViewModel() {
    internal val exerciseTemplates = ExerciseTemplateController(container, viewModelScope, ::finalizeTemplatePreview) { workout, snapshot ->
        val session = buildActiveSession(workout)
        container.workoutRepository.saveActiveSession(session, null, snapshot)
        container.workoutRepository.clearAbandonedWorkout()
        syncActiveWorkoutNotification(session)
        uiState = uiState.copy(
            activeSession = session,
            generatedWorkout = null,
            activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(session),
            activeSessionExerciseIndex = null,
            activeSessionAddExerciseVisible = false,
            skippedExerciseFeedbackPrompt = null,
            customExerciseDraft = null,
            message = null,
        )
        refreshAll()
    }

    internal val defaultFeatureConfig = container.defaultFeatureConfig
    internal var featureFlagOverrides by mutableStateOf(container.featureFlagOverrideStore.load())
        private set
    internal var featureConfig by mutableStateOf(container.featureConfig)
        private set

    fun setFeatureFlagOverride(flag: FeatureFlagKey, enabled: Boolean) {
        val updatedOverrides = computeUpdatedFeatureFlagOverrides(
            defaults = defaultFeatureConfig,
            currentOverrides = featureFlagOverrides,
            flag = flag,
            enabled = enabled,
        )
        applyFeatureFlagOverrides(updatedOverrides)
    }

    fun resetFeatureFlagOverrides() {
        container.featureFlagOverrideStore.clear()
        applyFeatureFlagOverrides(emptyMap())
    }

    private fun applyFeatureFlagOverrides(overrides: Map<FeatureFlagKey, Boolean>) {
        if (overrides.isEmpty()) {
            container.featureFlagOverrideStore.clear()
        } else {
            container.featureFlagOverrideStore.save(overrides)
        }
        val effective = defaultFeatureConfig.applyOverrides(overrides)
        featureFlagOverrides = overrides
        container.featureConfig = effective
        featureConfig = effective
        refreshAll()
        viewModelScope.launch(Dispatchers.IO) {
            if (effective.global.workoutPrograms && effective.home.programs) {
                loadProgramState()
            }
            if (effective.aiEnabled && effective.home.dailyCoach) {
                refreshDailyCoachMessage(force = true)
            }
        }
    }

    internal var uiState by mutableStateOf(AppUiState())
        private set

    private var customExerciseNameLookupJob: Job? = null
    private var customExerciseGenerationRequestId = 0L
    private var exerciseDiscoveryJob: Job? = null
    private var exerciseAiSearchJob: Job? = null
    private var exerciseFamilyJob: Job? = null
    private var restTimerJob: Job? = null
    private var restTimerSoundJob: Job? = null
    private val exercisePrescriptionEngine = dev.toastlabs.toastlift.data.ExercisePrescriptionEngine()

    init {
        viewModelScope.launch {
            container.liveWorkoutSyncClient.uiState.collect { liveState ->
                uiState = uiState.copy(liveSyncUiState = liveState)
            }
        }
        refreshAll()
        viewModelScope.launch(Dispatchers.IO) {
            val restoredCustomExercises = container.customExerciseRepository.restoreSnapshotIfNeeded()
            container.catalogRepository.ensureSynonymsSeeded()
            if (restoredCustomExercises) {
                refreshAll()
            }
            if (featureConfig.global.workoutPrograms && featureConfig.home.programs) {
                loadProgramState()
            }
            if (featureConfig.aiEnabled && featureConfig.home.dailyCoach) {
                refreshDailyCoachMessage(force = true)
            }
        }
    }

    private fun loadExerciseDetailsById(exerciseIds: Collection<Long>): Map<Long, ExerciseDetail> {
        return exerciseIds
            .distinct()
            .mapNotNull { exerciseId ->
                container.catalogRepository.getExerciseDetail(exerciseId)?.let { detail -> exerciseId to detail }
            }
            .toMap()
    }

    private fun loadActiveSessionExerciseDetails(session: ActiveSession?): Map<Long, ExerciseDetail> {
        return session
            ?.exercises
            ?.map(SessionExercise::exerciseId)
            ?.let(::loadExerciseDetailsById)
            .orEmpty()
    }

    private fun projectedAnalyticsFor(workout: WorkoutPlan?): ProjectedAnalytics {
        if (workout == null) {
            return ProjectedAnalytics(
                muscles = emptyList(),
                movements = emptyList(),
            )
        }
        val exerciseDetailsById = loadExerciseDetailsById(workout.exercises.map { it.exerciseId })
        return buildProjectedAnalytics(
            workout = workout,
            exerciseDetailsById = exerciseDetailsById,
        )
    }

    fun onAppOpened() {
        refreshDailyCoachMessage()
        container.hostSnapshotSyncClient.enqueuePendingDrainIfNeeded()
        container.liveWorkoutSyncClient.onAppForegrounded(uiState.activeSession)
    }

    fun forceLiveSyncNow() {
        container.liveWorkoutSyncClient.forceSyncNow(uiState.activeSession)
    }

    fun refreshAll() {
        viewModelScope.launch(Dispatchers.IO) {
            val splitPrograms = container.userRepository.loadSplitPrograms()
            val locationModes = container.userRepository.loadLocationModes()
            val equipmentOptions = container.catalogRepository.loadEquipmentOptions()
            val equipmentByLocation = locationModes.associate { mode ->
                mode.id to container.userRepository.loadEquipmentForLocation(mode.id)
            }
            val recommendationBiasByExerciseId = container.catalogRepository.loadRecommendationBiases()
            val profile = container.userRepository.loadProfile()
            val smartPickerTargetOptions = container.catalogRepository.loadSmartPickerTargetOptions()
            val onboardingDraft = profile?.let {
                OnboardingDraft(
                    goal = it.goal,
                    experience = it.experience,
                    durationMinutes = it.durationMinutes,
                    weeklyFrequency = it.weeklyFrequency,
                    splitProgramId = it.splitProgramId,
                    units = it.units,
                    workoutStyle = it.workoutStyle,
                    smartPickerBodyFilter = it.smartPickerBodyFilter,
                    smartPickerTargetMuscle = it.smartPickerTargetMuscle,
                )
            } ?: OnboardingDraft()
            val programSetupDraft = syncProgramSetupDraftWithProfileDuration(
                currentDraft = uiState.programSetupDraft,
                profile = profile,
            )

            val query = uiState.libraryQuery
            val filters = libraryFiltersWithEquipmentLocation(
                filters = uiState.libraryFilters,
                locationModes = locationModes,
                equipmentByLocation = equipmentByLocation,
            )
            val selectedHistoryDetail = uiState.selectedHistoryDetail
            val libraryPayload = container.catalogRepository.loadLibraryPayload(query, filters)
            val templates = container.workoutRepository.loadTemplates()
            val templateExerciseIds = container.workoutRepository.loadTemplateExerciseIds()
            val historyStrengthScore = container.workoutRepository.loadStrengthScoreSummary()
            val history = container.workoutRepository.loadHistory(historyStrengthScore)
            val historyWorkoutMetrics = container.workoutRepository.loadHistoryWorkoutMetrics()
            val recommendationHistory = container.generatorRepository.loadHistoricalSetsForRecommendations()
            val historyTopExercise = container.workoutRepository.loadTopPerformedExercise()
            val historyTopEquipment = container.workoutRepository.loadTopPerformedEquipment()
            val abandonedWorkout = container.workoutRepository.loadAbandonedWorkoutSummary()
            val nowInstant = Instant.now()
            val historicalAnalytics = buildHistoricalAnalytics(
                history = recommendationHistory,
                profile = profile,
                nowUtc = nowInstant,
            )
            val unitsLabel = profile?.units ?: "imperial"
            val historyStrengthHorizon = buildStrengthHorizonSummary(
                historySets = recommendationHistory,
                units = unitsLabel,
                nowUtc = nowInstant,
            )
            val exerciseSparklinesById = buildExerciseMicroSparklines(
                historySets = recommendationHistory,
            )
            val projectedAnalytics = projectedAnalyticsFor(uiState.generatedWorkout)
            val weeklyMuscleTargets = profile?.let { activeProfile ->
                val now = LocalDate.now()
                val zoneId = ZoneId.systemDefault()
                val historyStart = now
                    .with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
                    .minusWeeks(3)
                    .atStartOfDay(zoneId)
                    .toInstant()
                    .toString()
                val weeklyTargetRows = container.workoutRepository.loadWeeklyMuscleTargetRows(historyStart)
                val exerciseDetailsById = weeklyTargetRows
                    .map { it.exerciseId }
                    .distinct()
                    .mapNotNull { exerciseId ->
                        container.catalogRepository.getExerciseDetail(exerciseId)?.let { detail -> exerciseId to detail }
                    }
                    .toMap()
                buildWeeklyMuscleTargetSummary(
                    profile = activeProfile,
                    rows = weeklyTargetRows,
                    exerciseDetailsById = exerciseDetailsById,
                    now = now,
                    zoneId = zoneId,
                )
            }
            val trainingFreshness = profile?.let { activeProfile ->
                val zoneId = ZoneId.systemDefault()
                val freshnessRows = container.workoutRepository.loadWeeklyMuscleTargetRows(Instant.EPOCH.toString())
                val exerciseDetailsById = freshnessRows
                    .map { it.exerciseId }
                    .distinct()
                    .mapNotNull { exerciseId ->
                        container.catalogRepository.getExerciseDetail(exerciseId)?.let { detail -> exerciseId to detail }
                    }
                    .toMap()
                buildTrainingFreshnessSummary(
                    profile = activeProfile,
                    rows = freshnessRows,
                    exerciseDetailsById = exerciseDetailsById,
                    nowUtc = Instant.now(),
                    zoneId = zoneId,
                )
            }
            val freshnessReEntry = buildFreshnessReEntryState(
                profile = profile,
                history = history,
                trainingFreshness = trainingFreshness,
                locationLabel = profile
                    ?.activeLocationModeId
                    ?.let { locationModeId -> locationModes.firstOrNull { it.id == locationModeId }?.displayName }
                    .orEmpty(),
            )
            val tokenBalanceTrend = buildTokenBalanceTrend(profile)
            val restoredActiveSession = uiState.activeSession?.let {
                null
            } ?: container.workoutRepository.loadActiveSession()?.let { persisted ->
                persisted.copy(session = sanitizeActiveSessionCompletionState(persisted.session))
            }
            val effectiveActiveSession = uiState.activeSession ?: restoredActiveSession?.session
            if (restoredActiveSession != null) {
                container.liveWorkoutSyncClient.onAppForegrounded(restoredActiveSession.session)
            }
            val effectiveActiveSessionExerciseIndex = uiState.activeSessionExerciseIndex ?: restoredActiveSession?.selectedExerciseIndex
            val bountyFeatureEnabled = profile?.devInSessionBountiesEnabled == true
            if (!bountyFeatureEnabled) {
                if (container.dataEnvironment.isDebugEphemeral) {
                    runCatching { container.workoutRepository.saveActiveBounty(null) }
                } else {
                    container.workoutRepository.saveActiveBounty(null)
                }
            }
            val activeBounty = if (bountyFeatureEnabled) {
                container.workoutRepository.loadActiveBounty()
                    ?.takeIf { bounty -> bounty.sessionStartedAtUtc == effectiveActiveSession?.startedAtUtc }
            } else {
                null
            }
            val bountyCards = if (bountyFeatureEnabled) {
                container.workoutRepository.loadEarnedBountyCards()
            } else {
                emptyList()
            }
            val activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(effectiveActiveSession)
            val activeExercisePerformanceStatsById = effectiveActiveSession
                ?.exercises
                ?.getOrNull(effectiveActiveSessionExerciseIndex ?: -1)
                ?.let { exercise ->
                    container.workoutRepository.loadExercisePerformanceStats(exercise.exerciseId)?.let { stats ->
                        uiState.activeExercisePerformanceStatsById + (exercise.exerciseId to stats)
                    }
                }
                ?: uiState.activeExercisePerformanceStatsById
            val activeExerciseTargetRationaleById = effectiveActiveSession
                ?.exercises
                ?.mapIndexed { idx, exercise ->
                    exercise.exerciseId to buildActiveExerciseTargetRationale(
                        exercise = exercise,
                        exerciseIndex = idx,
                        allSessionExercises = effectiveActiveSession.exercises,
                        historySets = recommendationHistory,
                        units = unitsLabel,
                        goal = profile?.goal,
                    )
                }
                ?.toMap()
                ?: emptyMap()
            val todayCompletionFeedbackVariant = if (profile != null) {
                container.experimentRepository.loadTodayCompletionFeedbackVariant()
            } else {
                TodayCompletionFeedbackVariant.DONE_TODAY_BADGE
            }
            val todayWorkoutCompletion = buildTodayWorkoutCompletionState(history = history)
            val todayReceiptRecap = uiState.debugReceiptLaunch
                ?.takeIf { it.surface.equals("today_receipt_recap", ignoreCase = true) }
                ?.let { buildDebugReceiptFixture(it).recap }
                ?: buildTodayReceiptRecapState(history = history)
            uiState = uiState.copy(
                isLoading = false,
                themePreference = profile?.themePreference ?: ThemePreference.Dark,
                onboardingDraft = onboardingDraft,
                profile = profile,
                smartPickerTargetOptions = smartPickerTargetOptions,
                splitPrograms = splitPrograms,
                locationModes = locationModes,
                equipmentOptions = equipmentOptions,
                equipmentByLocation = equipmentByLocation,
                recommendationBiasByExerciseId = recommendationBiasByExerciseId,
                libraryResults = libraryPayload.results,
                libraryFacets = libraryPayload.facets,
                templates = templates,
                templateExerciseIds = templateExerciseIds,
                history = history,
                historyWorkoutMetrics = historyWorkoutMetrics,
                historyTopExercise = historyTopExercise,
                historyTopEquipment = historyTopEquipment,
                historyStrengthScore = historyStrengthScore,
                historyStrengthHorizon = historyStrengthHorizon,
                exerciseSparklinesById = exerciseSparklinesById,
                historicalMuscleInsights = historicalAnalytics.muscles,
                historicalMovementInsights = historicalAnalytics.movements,
                projectedMuscleInsights = projectedAnalytics.muscles,
                projectedMovementInsights = projectedAnalytics.movements,
                tokenBalanceTrend = tokenBalanceTrend,
                weeklyMuscleTargets = weeklyMuscleTargets,
                trainingFreshness = trainingFreshness,
                freshnessReEntry = freshnessReEntry,
                abandonedWorkout = abandonedWorkout,
                todayCompletionFeedbackVariant = todayCompletionFeedbackVariant,
                todayWorkoutCompletion = todayWorkoutCompletion,
                todayReceiptRecap = todayReceiptRecap,
                activeSession = effectiveActiveSession,
                activeBounty = activeBounty,
                bountyCards = bountyCards,
                revealedBountyCard = uiState.revealedBountyCard.takeIf { bountyFeatureEnabled },
                activeSessionExerciseDetailsById = activeSessionExerciseDetailsById,
                activeSessionExerciseIndex = effectiveActiveSessionExerciseIndex,
                activeExercisePerformanceStatsById = activeExercisePerformanceStatsById,
                activeExerciseTargetRationaleById = activeExerciseTargetRationaleById,
                selectedHistoryDetail = if (selectedHistoryDetail != null) {
                    container.workoutRepository.loadHistoryDetail(selectedHistoryDetail.id)
                } else {
                    null
                },
                selectedExerciseHistory = uiState.selectedExerciseHistory?.let {
                    container.workoutRepository.loadExerciseHistory(
                        exerciseId = it.exerciseId,
                        fallbackName = it.exerciseName,
                        prOnly = it.isPrOnlyFilterEnabled,
                        intensityFilter = it.intensityFilter,
                    )
                },
                selectedExerciseTrend = uiState.selectedExerciseHistory?.let {
                    buildExerciseTrendPresentation(
                        exerciseId = it.exerciseId,
                        exerciseName = it.exerciseName,
                        historySets = recommendationHistory,
                        intensityFilter = it.intensityFilter,
                        units = unitsLabel,
                        nowUtc = nowInstant,
                    )
                },
                programSetupDraft = programSetupDraft,
                debugReceiptLaunch = uiState.debugReceiptLaunch,
                message = null,
            )
            syncActiveWorkoutNotification(effectiveActiveSession)
        }
    }

    fun selectTab(tab: MainTab) {
        uiState = uiState.copy(selectedTab = tab, message = null)
    }

    private fun refreshDailyCoachMessage(force: Boolean = false) {
        if (!featureConfig.aiEnabled || !featureConfig.home.dailyCoach) return
        viewModelScope.launch(Dispatchers.IO) {
            val today = LocalDate.now()
            if (!force && uiState.dailyCoachMessage?.generatedForDate == today) {
                return@launch
            }
            val coachMessage = container.dailyCoachService.generateForToday()
            uiState = uiState.copy(dailyCoachMessage = coachMessage)
        }
    }

    fun setThemePreference(themePreference: ThemePreference) {
        uiState = uiState.copy(
            themePreference = themePreference,
            profile = uiState.profile?.copy(themePreference = themePreference),
            message = null,
        )
        viewModelScope.launch(Dispatchers.IO) {
            if (uiState.profile != null) {
                container.userRepository.saveThemePreference(themePreference)
            }
        }
    }

    fun updateOnboardingDraft(transform: (OnboardingDraft) -> OnboardingDraft) {
        val updatedDraft = transform(uiState.onboardingDraft)
        uiState = uiState.copy(
            onboardingDraft = updatedDraft.copy(
                durationMinutes = normalizeWorkoutDurationMinutes(updatedDraft.durationMinutes),
                weeklyFrequency = normalizeWeeklyFrequency(updatedDraft.weeklyFrequency),
            ),
        )
    }

    fun setGymMachineCableBiasEnabled(enabled: Boolean) {
        val profile = uiState.profile ?: return
        uiState = uiState.copy(
            profile = profile.copy(gymMachineCableBiasEnabled = enabled),
            message = if (enabled) {
                "Gym machine/cable bias enabled."
            } else {
                "Gym machine/cable bias disabled."
            },
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveGymMachineCableBiasEnabled(enabled)
        }
    }

    fun setHistoryWorkoutAbFlagsVisible(enabled: Boolean) {
        val profile = uiState.profile ?: return
        uiState = uiState.copy(
            profile = profile.copy(historyWorkoutAbFlagsVisible = enabled),
            message = if (enabled) {
                "History A/B flag details enabled."
            } else {
                "History A/B flag details hidden."
            },
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveHistoryWorkoutAbFlagsVisible(enabled)
        }
    }

    fun setDevPickNextExerciseEnabled(enabled: Boolean) {
        val profile = uiState.profile ?: return
        uiState = uiState.copy(
            profile = profile.copy(devPickNextExerciseEnabled = enabled),
            message = if (enabled) {
                "Pick Next Exercise dev toggle enabled."
            } else {
                "Pick Next Exercise dev toggle disabled."
            },
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveDevPickNextExerciseEnabled(enabled)
        }
    }

    fun setDevFruitExerciseIconsEnabled(enabled: Boolean) {
        val profile = uiState.profile ?: return
        uiState = uiState.copy(
            profile = profile.copy(devFruitExerciseIconsEnabled = enabled),
            message = if (enabled) {
                "Fruit icon workout badges enabled."
            } else {
                "Fruit icon workout badges disabled."
            },
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveDevFruitExerciseIconsEnabled(enabled)
        }
    }

    fun setDevExerciseDetailPersonalNoteVisible(enabled: Boolean) {
        val profile = uiState.profile ?: return
        uiState = uiState.copy(
            profile = profile.copy(devExerciseDetailPersonalNoteVisible = enabled),
            message = if (enabled) {
                "Exercise detail personal note card visible."
            } else {
                "Exercise detail personal note card hidden."
            },
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveDevExerciseDetailPersonalNoteVisible(enabled)
        }
    }

    fun setDevExerciseDetailLearnedPreferenceVisible(enabled: Boolean) {
        val profile = uiState.profile ?: return
        uiState = uiState.copy(
            profile = profile.copy(devExerciseDetailLearnedPreferenceVisible = enabled),
            message = if (enabled) {
                "Exercise detail learned preference card visible."
            } else {
                "Exercise detail learned preference card hidden."
            },
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveDevExerciseDetailLearnedPreferenceVisible(enabled)
        }
    }

    fun setDevRestTimerSoundDisabled(disabled: Boolean) {
        if (!featureConfig.profile.restTimerSound) return
        val profile = uiState.profile ?: return
        uiState = uiState.copy(
            profile = profile.copy(devRestTimerSoundDisabled = disabled),
            message = if (disabled) {
                "Rest timer sound disabled."
            } else {
                "Rest timer sound enabled."
            },
        )
        if (disabled) {
            restTimerSoundJob?.cancel()
        }
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveDevRestTimerSoundDisabled(disabled)
        }
    }

    fun setDevSessionSetSwipeCompleteEnabled(enabled: Boolean) {
        val profile = uiState.profile ?: return
        uiState = uiState.copy(
            profile = profile.copy(devSessionSetSwipeCompleteEnabled = enabled),
            message = if (enabled) {
                "Swipe-to-complete enabled."
            } else {
                "Swipe-to-complete disabled."
            },
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveDevSessionSetSwipeCompleteEnabled(enabled)
        }
    }

    fun setDevInSessionBountiesEnabled(enabled: Boolean) {
        val profile = uiState.profile ?: return
        uiState = uiState.copy(
            profile = profile.copy(devInSessionBountiesEnabled = enabled),
            activeBounty = if (enabled) uiState.activeBounty else null,
            revealedBountyCard = if (enabled) uiState.revealedBountyCard else null,
            bountyCards = if (enabled) uiState.bountyCards else emptyList(),
            bountyEligibleMissCount = if (enabled) uiState.bountyEligibleMissCount else 0,
            message = if (enabled) {
                "In-session bounty cards enabled."
            } else {
                "In-session bounty cards disabled."
            },
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveDevInSessionBountiesEnabled(enabled)
            if (!enabled) {
                container.workoutRepository.saveActiveBounty(null)
            } else {
                refreshAll()
            }
        }
    }

    fun setCustomExerciseAiModelId(modelId: String) {
        val profile = uiState.profile ?: return
        val option = dev.toastlabs.toastlift.data.customExerciseAiModelOptionForId(modelId)
        uiState = uiState.copy(
            profile = profile.copy(customExerciseAiModelId = option.id),
            message = "Custom exercise AI set to ${option.label}.",
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveCustomExerciseAiModelId(option.id)
        }
    }

    internal fun setTrainingFreshnessFilter(filter: TrainingFreshnessFilter) {
        uiState = uiState.copy(trainingFreshnessFilter = filter)
    }

    internal fun setTrainingFreshnessSort(sort: TrainingFreshnessSort) {
        uiState = uiState.copy(trainingFreshnessSort = sort)
    }

    fun setTrainingFreshnessThresholdDays(days: Int) {
        val profile = uiState.profile ?: return
        val normalizedDays = normalizeTrainingFreshnessThresholdDays(days)
        uiState = uiState.copy(
            profile = profile.copy(trainingFreshnessThresholdDays = normalizedDays),
            message = "Training freshness target set to $normalizedDays days.",
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveTrainingFreshnessThresholdDays(normalizedDays)
            refreshAll()
        }
    }

    fun setTrainingFreshnessMinimumBucketExercises(exercises: Int) {
        val profile = uiState.profile ?: return
        val normalizedExercises = normalizeTrainingFreshnessBucketExercises(exercises)
        uiState = uiState.copy(
            profile = profile.copy(trainingFreshnessMinimumBucketExercises = normalizedExercises),
            message = "Training freshness minimum set to $normalizedExercises exercises.",
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.saveTrainingFreshnessMinimumBucketExercises(normalizedExercises)
            refreshAll()
        }
    }

    fun toggleEquipment(locationModeId: Long, equipment: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val before = container.userRepository.loadEquipmentForLocation(locationModeId)
            container.userRepository.toggleEquipment(locationModeId, equipment)
            val after = container.userRepository.loadEquipmentForLocation(locationModeId)
            val wasRemoved = equipment in before && equipment !in after

            val conflicts = if (wasRemoved && uiState.activeProgram != null) {
                val program = uiState.activeProgram!!
                val slots = container.programRepository.loadSlotsForProgram(program.id)
                slots.mapNotNull { slot ->
                    val detail = container.catalogRepository.exerciseById(slot.exerciseId) ?: return@mapNotNull null
                    val needsEquipment = detail.equipment.equals(equipment, ignoreCase = true) ||
                        detail.secondaryEquipment?.equals(equipment, ignoreCase = true) == true
                    if (needsEquipment) {
                        EquipmentConflictItem(
                            exerciseId = slot.exerciseId,
                            exerciseName = detail.name,
                            role = slot.role,
                            missingEquipment = equipment,
                        )
                    } else null
                }
            } else emptyList()

            uiState = uiState.copy(
                equipmentByLocation = uiState.equipmentByLocation + (locationModeId to after),
                equipmentConflicts = conflicts,
                message = if (conflicts.isNotEmpty()) {
                    "${conflicts.size} program exercise(s) need ${equipment.lowercase()}."
                } else {
                    "Updated ${equipment.lowercase()} for ${locationName(locationModeId)}."
                },
            )
            val selectedLibraryLocationId = uiState.libraryFilters.equipmentLocation?.let { location ->
                libraryEquipmentLocationModeId(location, uiState.locationModes)
            }
            if (selectedLibraryLocationId == locationModeId) {
                exerciseDiscoveryJob?.cancel()
                uiState = uiState.withoutExerciseDiscovery()
                refreshLibrary()
            }
        }
    }

    fun saveProfile() {
        if (exerciseTemplates.enabled && uiState.onboardingDraft.splitProgramId != uiState.profile?.splitProgramId) {
            exerciseTemplates.reset()
            uiState = uiState.copy(generatedWorkout = null)
        }
        viewModelScope.launch(Dispatchers.IO) {
            val activeLocationId = uiState.profile?.activeLocationModeId ?: 1L
            val previousProfile = container.userRepository.loadProfile()
            container.userRepository.saveProfile(uiState.onboardingDraft, activeLocationId)
            val updatedProfile = container.userRepository.loadProfile()
            val activeProgram = container.programRepository.loadActiveProgram()
            if (
                activeProgram != null &&
                previousProfile != null &&
                updatedProfile != null &&
                previousProfile.durationMinutes != updatedProfile.durationMinutes
            ) {
                container.programRepository.updateUpcomingSessionTimeBudgets(
                    programId = activeProgram.id,
                    previousTimeBudgetMinutes = previousProfile.durationMinutes,
                    newTimeBudgetMinutes = updatedProfile.durationMinutes,
                )
            }
            refreshAll()
            refreshDailyCoachMessage(force = true)
            uiState = uiState.copy(message = PROFILE_SAVED_MESSAGE)
        }
    }

    fun setActiveLocationMode(locationModeId: Long) {
        if (exerciseTemplates.enabled) exerciseTemplates.reset()
        viewModelScope.launch(Dispatchers.IO) {
            container.userRepository.setActiveLocation(locationModeId)
            val profile = container.userRepository.loadProfile()
            uiState = uiState.copy(
                profile = profile,
                generatedWorkout = uiState.generatedWorkout?.takeIf { it.locationModeId == locationModeId },
                message = "Active mode set to ${locationName(locationModeId)}.",
            )
        }
    }

    fun deleteAllPersonalData() {
        exerciseTemplates.reset()
        exerciseAiSearchJob?.cancel()
        cancelRestTimer()
        viewModelScope.launch(Dispatchers.IO) {
            exerciseTemplates.flushEdits()
            container.hostSnapshotSyncClient.cancelPendingOnLocalDelete()
            container.liveWorkoutSyncClient.onLocalDataDeleted()
            container.geminiSearchCredentials.clear()
            container.userRepository.deleteAllPersonalData()
            container.customExerciseRepository.deleteAllCustomExercisesAndSnapshot()
            container.workoutRepository.clearActiveSession()
            syncActiveWorkoutNotification(null)
            container.workoutRepository.clearAbandonedWorkout()
            val splitPrograms = container.userRepository.loadSplitPrograms()
            val locationModes = container.userRepository.loadLocationModes()
            val equipmentOptions = container.catalogRepository.loadEquipmentOptions()
            val smartPickerTargetOptions = container.catalogRepository.loadSmartPickerTargetOptions()
            val libraryPayload = container.catalogRepository.loadLibraryPayload("", LibraryFilters())
            uiState = AppUiState(
                isLoading = false,
                themePreference = ThemePreference.Dark,
                smartPickerTargetOptions = smartPickerTargetOptions,
                splitPrograms = splitPrograms,
                locationModes = locationModes,
                equipmentOptions = equipmentOptions,
                libraryResults = libraryPayload.results,
                libraryFacets = libraryPayload.facets,
                activeSession = null,
                activeSessionExerciseIndex = null,
                activeSessionAddExerciseVisible = false,
                customExerciseDraft = null,
                pendingPersonalDataExport = null,
                pendingWorkoutShare = null,
                message = "All personal data deleted from this device.",
            )
        }
    }

    fun preparePersonalDataExport() {
        viewModelScope.launch(Dispatchers.IO) {
            exerciseTemplates.flushEdits()
            val payload = container.userRepository.exportPersonalDataJson(
                customExercises = container.customExerciseRepository.exportCustomExercisesJson(),
            )
            uiState = uiState.copy(
                pendingPersonalDataExport = payload,
                message = null,
            )
        }
    }

    fun importPersonalData(contents: String) {
        exerciseTemplates.reset()
        cancelRestTimer()
        viewModelScope.launch(Dispatchers.IO) {
            exerciseTemplates.flushEdits()
            runCatching { container.personalDataImporter.import(contents) }
                .onSuccess { summary ->
                    syncActiveWorkoutNotification(null)
                    uiState = uiState.copy(
                        generatedWorkout = null,
                        activeSession = null,
                        activeSessionExerciseIndex = null,
                        pendingPersonalDataExport = null,
                        message = "Imported ${summary.completedWorkouts} workouts and ${summary.customExercises} custom exercises.",
                    )
                    refreshAll()
                    refreshDailyCoachMessage(force = true)
                }
                .onFailure { error ->
                    android.util.Log.e("ToastLiftImport", "Personal-data import failed", error)
                    uiState = uiState.copy(message = error.message ?: "Could not import this backup.")
                }
        }
    }

    fun reportPersonalDataImportReadFailure(error: Throwable) {
        android.util.Log.e("ToastLiftImport", "Could not read selected personal-data export", error)
        uiState = uiState.copy(
            message = "Could not read the selected export: ${error.message ?: "unknown error"}",
        )
    }

    fun cancelPendingPersonalDataExport() {
        uiState = uiState.copy(pendingPersonalDataExport = null)
    }

    fun completePendingPersonalDataExport() {
        uiState = uiState.copy(
            pendingPersonalDataExport = null,
            message = "Personal data exported as JSON.",
        )
    }

    fun failPendingPersonalDataExport() {
        uiState = uiState.copy(
            pendingPersonalDataExport = null,
            message = "Could not export personal data.",
        )
    }

    fun prepareHistoryWorkoutShare(workoutId: Long, format: HistoryShareFormat) {
        viewModelScope.launch(Dispatchers.IO) {
            val detail = container.workoutRepository.loadHistoryWorkoutShareDetail(workoutId)
            if (detail == null) {
                uiState = uiState.copy(message = "Could not load workout to share.")
                return@launch
            }
            uiState = uiState.copy(
                pendingWorkoutShare = detail.toPendingWorkoutShare(format),
                message = null,
            )
        }
    }

    fun completePendingWorkoutShare() {
        uiState = uiState.copy(pendingWorkoutShare = null)
    }

    fun failPendingWorkoutShare() {
        uiState = uiState.copy(
            pendingWorkoutShare = null,
            message = "Could not open the share sheet.",
        )
    }

    fun generateExerciseDiscovery() {
        if (!featureConfig.aiEnabled || (!featureConfig.generate.aiDiscovery && !featureConfig.library.aiDiscovery)) {
            uiState = uiState.withoutExerciseDiscovery().copy(message = "AI discovery is not available in this build.")
            return
        }
        val query = uiState.libraryQuery
        val filters = libraryFiltersWithEquipmentLocation(
            filters = uiState.libraryFilters,
            locationModes = uiState.locationModes,
            equipmentByLocation = uiState.equipmentByLocation,
        )
        val signature = exerciseDiscoverySignature(query, filters)
        exerciseDiscoveryJob?.cancel()
        uiState = uiState.copy(
            exerciseDiscoveryLoading = true,
            exerciseDiscoveryError = null,
            exerciseDiscoverySignature = signature,
        )
        exerciseDiscoveryJob = viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val context = container.catalogRepository.loadExerciseDiscoveryContext(
                    query = query,
                    filters = filters,
                )
                container.exerciseDiscoveryService.generate(context)
            }
            if (uiState.exerciseDiscoverySignature != signature) return@launch
            uiState = result.fold(
                onSuccess = { discovery ->
                    uiState.copy(
                        exerciseDiscoveryResult = discovery,
                        exerciseDiscoveryLoading = false,
                        exerciseDiscoveryError = null,
                    )
                },
                onFailure = {
                    uiState.copy(
                        exerciseDiscoveryResult = null,
                        exerciseDiscoveryLoading = false,
                        exerciseDiscoveryError = "Could not rank exercises. Try again after broadening the filters.",
                    )
                },
            )
        }
    }

    fun clearExerciseDiscovery() {
        exerciseDiscoveryJob?.cancel()
        uiState = uiState.withoutExerciseDiscovery()
    }

    fun runExerciseAiSearch() {
        if (!featureConfig.aiEnabled || (!featureConfig.generate.aiSearch && !featureConfig.library.aiSearch)) {
            uiState = uiState.withoutExerciseAiSearch().copy(message = "AI search is not available in this build.")
            return
        }
        val query = uiState.libraryQuery.trim()
        if (query.isBlank()) {
            uiState = uiState.copy(message = "Enter an exercise name or description first, then run AI search.")
            return
        }
        exerciseAiSearchJob?.cancel()
        uiState = uiState.copy(
            exerciseAiSearchResult = null,
            exerciseAiSearchLoading = true,
            exerciseAiSearchError = null,
            exerciseAiSearchQuery = query,
        )
        exerciseAiSearchJob = viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                val catalog = container.catalogRepository.loadExerciseAiSearchCatalog()
                val serviceResult = container.exerciseAiSearchService.search(query, catalog)
                val summariesById = container.catalogRepository.getExerciseSummariesByIds(
                    serviceResult.matches.map { it.exerciseId },
                )
                ExerciseAiSearchResult(
                    query = serviceResult.query,
                    generatedAtUtc = serviceResult.generatedAtUtc,
                    matches = serviceResult.matches.mapNotNull { match ->
                        summariesById[match.exerciseId]?.let { summary ->
                            dev.toastlabs.toastlift.data.ExerciseAiSearchMatch(
                                rank = match.rank,
                                exercise = summary,
                                matchType = match.matchType,
                                confidence = match.confidence,
                                explanation = match.explanation,
                            )
                        }
                    },
                    model = serviceResult.model,
                    promptVersion = serviceResult.promptVersion,
                )
            }
            if (uiState.exerciseAiSearchQuery != query) return@launch
            uiState = result.fold(
                onSuccess = { search ->
                    uiState.copy(
                        exerciseAiSearchResult = search,
                        exerciseAiSearchLoading = false,
                        exerciseAiSearchError = null,
                    )
                },
                onFailure = {
                    uiState.copy(
                        exerciseAiSearchResult = null,
                        exerciseAiSearchLoading = false,
                        exerciseAiSearchError = "AI search failed. Check your connection and try again.",
                    )
                },
            )
        }
    }

    fun clearExerciseAiSearch() {
        exerciseAiSearchJob?.cancel()
        uiState = uiState.withoutExerciseAiSearch()
    }

    fun saveExerciseSynonym(exerciseId: Long, synonym: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val added = runCatching {
                container.catalogRepository.addExerciseSynonym(exerciseId, synonym)
            }.getOrDefault(false)
            val refreshedDetail = if (added) container.catalogRepository.getExerciseDetail(exerciseId) else null
            uiState = uiState.copy(
                selectedExerciseDetail = if (added && uiState.selectedExerciseDetail?.summary?.id == exerciseId) {
                    refreshedDetail ?: uiState.selectedExerciseDetail
                } else {
                    uiState.selectedExerciseDetail
                },
                message = if (added) {
                    "Saved \"${synonym.trim()}\" as a synonym."
                } else {
                    "Could not save the synonym. It may already exist."
                },
            )
        }
    }

    private fun updateLibraryContext(transform: (AppUiState) -> AppUiState) {
        exerciseDiscoveryJob?.cancel()
        exerciseAiSearchJob?.cancel()
        uiState = transform(uiState).withoutExerciseDiscovery().withoutExerciseAiSearch()
    }

    private fun exerciseDiscoverySignature(query: String, filters: LibraryFilters): String {
        return buildList {
            add(query.trim())
            add("equipment=${filters.equipment.sorted().joinToString(",")}")
            add("location=${filters.equipmentLocation?.name.orEmpty()}")
            add("locationEquipment=${filters.equipmentLocationEquipment.sorted().joinToString(",")}")
            add("targets=${filters.targetMuscles.sorted().joinToString(",")}")
            add("prime=${filters.primeMovers.sorted().joinToString(",")}")
            add("fresh=${filters.freshnessMuscleKeys.sorted().joinToString(",")}")
            add("buckets=${filters.muscleTargetBucketKeys.sorted().joinToString(",")}")
            add("subcategories=${filters.muscleTargetSubcategoryKeys.sorted().joinToString(",")}")
            add("bias=${filters.recommendationBiases.sortedBy { it.name }.joinToString(",") { it.name }}")
            add("logged=${filters.hasLoggedHistoryOnly}")
            add("favorites=${filters.favoritesOnly}")
        }.joinToString("|")
    }

    fun updateLibraryQuery(query: String) {
        if (query == uiState.libraryQuery) return
        updateLibraryContext { it.copy(libraryQuery = query) }
        refreshLibrary()
    }

    fun toggleLibrarySearch() {
        val shouldShow = !uiState.librarySearchVisible
        if (shouldShow) {
            uiState = uiState.copy(librarySearchVisible = true)
            return
        }

        if (uiState.libraryQuery.isBlank()) {
            uiState = uiState.copy(librarySearchVisible = false)
            return
        }

        updateLibraryContext {
            it.copy(
                librarySearchVisible = false,
                libraryQuery = "",
            )
        }
        refreshLibrary()
    }

    fun toggleLibraryFavoritesOnly() {
        updateLibraryContext { state ->
            state.copy(
                libraryFilters = state.libraryFilters.copy(
                    favoritesOnly = !state.libraryFilters.favoritesOnly,
                ),
            )
        }
        refreshLibrary()
    }

    fun toggleLibraryEquipmentFilter(equipment: String) {
        val updated = uiState.libraryFilters.equipment.toMutableSet().apply {
            if (!add(equipment)) remove(equipment)
        }
        updateLibraryContext { it.copy(libraryFilters = it.libraryFilters.copy(equipment = updated)) }
        refreshLibrary()
    }

    fun toggleLibraryEquipmentLocationFilter(location: LibraryEquipmentLocation?) {
        val updatedLocation = location?.takeUnless { it == uiState.libraryFilters.equipmentLocation }
        updateLibraryContext { state ->
            state.copy(
                libraryFilters = state.libraryFilters.copy(
                    equipmentLocation = updatedLocation,
                    equipmentLocationEquipment = emptySet(),
                ),
            )
        }
        refreshLibrary()
    }

    fun toggleLibraryTargetMuscleFilter(targetMuscle: String) {
        val updated = uiState.libraryFilters.targetMuscles.toMutableSet().apply {
            if (!add(targetMuscle)) remove(targetMuscle)
        }
        updateLibraryContext { it.copy(libraryFilters = it.libraryFilters.copy(targetMuscles = updated)) }
        refreshLibrary()
    }

    fun toggleLibraryPrimeMoverFilter(primeMover: String) {
        val updated = uiState.libraryFilters.primeMovers.toMutableSet().apply {
            if (!add(primeMover)) remove(primeMover)
        }
        updateLibraryContext { it.copy(libraryFilters = it.libraryFilters.copy(primeMovers = updated)) }
        refreshLibrary()
    }

    fun toggleLibraryFreshnessMuscleFilter(muscleKey: String) {
        val key = normalizeLibraryFreshnessMuscleKey(muscleKey) ?: return
        val selectedKeys = libraryFreshnessMuscleFilterKeys(uiState.libraryFilters)
        val updated = if (key in selectedKeys) {
            selectedKeys - key
        } else {
            selectedKeys + key
        }
        updateLibraryContext { it.copy(libraryFilters = it.libraryFilters.copy(freshnessMuscleKeys = updated)) }
        refreshLibrary()
    }

    fun toggleLibraryMuscleTargetBucketFilter(bucketKey: String) {
        val key = normalizeMuscleTargetBucketKey(bucketKey) ?: return
        val filters = uiState.libraryFilters
        val selectedBuckets = libraryMuscleTargetFilterSelection(filters).bucketKeys
        val selectedSubcategories = libraryMuscleTargetFilterSelection(filters).subcategoryKeys
        val updatedBuckets = if (key in selectedBuckets) selectedBuckets - key else selectedBuckets + key
        val updatedSubcategories = if (key in selectedBuckets) {
            val bucketSubcategories = muscleTargetSubcategoriesForBucket(key).map { it.key }.toSet()
            selectedSubcategories - bucketSubcategories
        } else {
            selectedSubcategories
        }
        updateLibraryContext {
            it.copy(
                libraryFilters = filters.copy(
                    muscleTargetBucketKeys = updatedBuckets,
                    muscleTargetSubcategoryKeys = updatedSubcategories,
                ),
            )
        }
        refreshLibrary()
    }

    fun toggleLibraryMuscleTargetSubcategoryFilter(subcategoryKey: String) {
        val key = normalizeMuscleTargetSubcategoryKey(subcategoryKey) ?: return
        val filters = uiState.libraryFilters
        val selection = libraryMuscleTargetFilterSelection(filters)
        val updated = if (key in selection.subcategoryKeys) {
            selection.subcategoryKeys - key
        } else {
            selection.subcategoryKeys + key
        }
        updateLibraryContext {
            it.copy(libraryFilters = filters.copy(muscleTargetSubcategoryKeys = updated))
        }
        refreshLibrary()
    }

    fun toggleLibraryRecommendationBiasFilter(bias: RecommendationBias) {
        if (bias == RecommendationBias.Neutral) return
        val updated = uiState.libraryFilters.recommendationBiases.toMutableSet().apply {
            if (!add(bias)) remove(bias)
        }
        updateLibraryContext { it.copy(libraryFilters = it.libraryFilters.copy(recommendationBiases = updated)) }
        refreshLibrary()
    }

    fun toggleLibraryLoggedHistoryFilter() {
        updateLibraryContext { state ->
            state.copy(
                libraryFilters = state.libraryFilters.copy(
                    hasLoggedHistoryOnly = !state.libraryFilters.hasLoggedHistoryOnly,
                ),
            )
        }
        refreshLibrary()
    }

    fun openLibraryForMuscleTarget(subcategoryKey: String) {
        val targetFilters = muscleTargetLibraryFilters(
            bucketKey = null,
            subcategoryKey = subcategoryKey,
        )
        if (targetFilters.muscleTargetBucketKeys.isEmpty() && targetFilters.muscleTargetSubcategoryKeys.isEmpty()) return
        val filters = libraryFiltersWithActiveEquipmentLocation(
            filters = targetFilters,
            activeLocationModeId = uiState.profile?.activeLocationModeId,
            locationModes = uiState.locationModes,
        )
        updateLibraryContext {
            it.copy(
                selectedTab = MainTab.Explore,
                librarySearchVisible = false,
                libraryQuery = "",
                libraryFilters = filters,
                libraryNavigationRevision = it.libraryNavigationRevision + 1,
                message = null,
            )
        }
        refreshLibrary()
    }

    fun openLibraryForFreshnessMuscle(muscleKey: String, muscleLabel: String) {
        val filters = libraryFiltersWithActiveEquipmentLocation(
            filters = activeSessionFreshnessLibraryFilters(
                muscleKey = muscleKey,
                muscleLabel = muscleLabel,
            ),
            activeLocationModeId = uiState.profile?.activeLocationModeId,
            locationModes = uiState.locationModes,
        )
        updateLibraryContext {
            it.copy(
                selectedTab = MainTab.Explore,
                librarySearchVisible = false,
                libraryQuery = "",
                libraryFilters = filters,
                libraryNavigationRevision = it.libraryNavigationRevision + 1,
                message = null,
            )
        }
        refreshLibrary()
    }

    fun clearLibraryFilters() {
        updateLibraryContext { it.copy(libraryFilters = LibraryFilters()) }
        refreshLibrary()
    }

    fun clearLibraryMuscleTargetFilters() {
        val filters = uiState.libraryFilters
        if (filters.muscleTargetBucketKeys.isEmpty() && filters.muscleTargetSubcategoryKeys.isEmpty()) return
        updateLibraryContext {
            it.copy(
                libraryFilters = filters.copy(
                    muscleTargetBucketKeys = emptySet(),
                    muscleTargetSubcategoryKeys = emptySet(),
                ),
            )
        }
        refreshLibrary()
    }

    fun clearLibraryFreshnessMuscleFilters() {
        val filters = uiState.libraryFilters
        if (filters.freshnessMuscleKeys.isEmpty()) return
        updateLibraryContext {
            it.copy(libraryFilters = filters.copy(freshnessMuscleKeys = emptySet()))
        }
        refreshLibrary()
    }

    private fun refreshLibrary() {
        val query = uiState.libraryQuery
        val filters = libraryFiltersWithEquipmentLocation(
            filters = uiState.libraryFilters,
            locationModes = uiState.locationModes,
            equipmentByLocation = uiState.equipmentByLocation,
        )
        viewModelScope.launch(Dispatchers.IO) {
            val payload = container.catalogRepository.loadLibraryPayload(
                query = query,
                filters = filters,
            )
            uiState = uiState.copy(
                libraryResults = payload.results,
                libraryFacets = payload.facets,
            )
        }
    }

    fun openExerciseFamily(exercise: ExerciseSummary) {
        if (!featureConfig.library.exerciseFamily) return
        loadExerciseFamily(
            seed = exercise,
            trail = listOf(exercise),
        )
    }

    fun openExerciseFamily(exerciseId: Long) {
        if (!featureConfig.library.exerciseFamily) return
        viewModelScope.launch(Dispatchers.IO) {
            val exercise = container.catalogRepository.exerciseById(exerciseId)
            if (exercise == null) {
                uiState = uiState.copy(message = "Could not load that exercise family.")
                return@launch
            }
            loadExerciseFamily(
                seed = exercise,
                trail = listOf(exercise),
            )
        }
    }

    fun exploreExerciseFamily(exercise: ExerciseSummary) {
        val currentTrail = uiState.exerciseFamilyTrail
        val existingIndex = currentTrail.indexOfFirst { it.id == exercise.id }
        val nextTrail = if (existingIndex >= 0) {
            currentTrail.take(existingIndex + 1)
        } else {
            currentTrail + exercise
        }
        loadExerciseFamily(
            seed = exercise,
            trail = nextTrail.ifEmpty { listOf(exercise) },
        )
    }

    fun retryExerciseFamily() {
        val seed = uiState.exerciseFamilyLoadingSeed
            ?: uiState.selectedExerciseFamily?.anchor?.summary
            ?: uiState.exerciseFamilyTrail.lastOrNull()
            ?: return
        val trail = uiState.exerciseFamilyTrail.ifEmpty { listOf(seed) }
        loadExerciseFamily(
            seed = seed,
            trail = trail,
        )
    }

    fun goBackExerciseFamily() {
        val previousTrail = uiState.exerciseFamilyTrail.dropLast(1)
        val seed = previousTrail.lastOrNull() ?: return
        loadExerciseFamily(
            seed = seed,
            trail = previousTrail,
        )
    }

    fun dismissExerciseFamily() {
        exerciseFamilyJob?.cancel()
        uiState = uiState.copy(
            selectedExerciseFamily = null,
            exerciseFamilyLoadingSeed = null,
            exerciseFamilyError = null,
            exerciseFamilyTrail = emptyList(),
        )
    }

    private fun loadExerciseFamily(
        seed: ExerciseSummary,
        trail: List<ExerciseSummary>,
    ) {
        if (!featureConfig.library.exerciseFamily) {
            dismissExerciseFamily()
            return
        }
        exerciseFamilyJob?.cancel()
        uiState = uiState.copy(
            selectedExerciseDetail = null,
            selectedExerciseFamily = null,
            exerciseFamilyLoadingSeed = seed,
            exerciseFamilyError = null,
            exerciseFamilyTrail = trail,
        )
        exerciseFamilyJob = viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching {
                container.catalogRepository.loadExerciseFamily(seed.id)
                    ?: error("Could not load ${seed.name}.")
            }
            if (uiState.exerciseFamilyLoadingSeed?.id != seed.id) return@launch
            uiState = result.fold(
                onSuccess = { family ->
                    uiState.copy(
                        selectedExerciseFamily = family,
                        exerciseFamilyLoadingSeed = null,
                        exerciseFamilyError = null,
                        exerciseFamilyTrail = trail.replaceLastFamilySeed(family.anchor.summary),
                    )
                },
                onFailure = { error ->
                    uiState.copy(
                        selectedExerciseFamily = null,
                        exerciseFamilyLoadingSeed = seed,
                        exerciseFamilyError = error.message ?: "Could not build that exercise family.",
                    )
                },
            )
        }
    }

    fun showExerciseDetail(exerciseId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            uiState = uiState.copy(selectedExerciseDetail = container.catalogRepository.getExerciseDetail(exerciseId))
        }
    }

    fun dismissExerciseDetail() {
        uiState = uiState.copy(
            selectedExerciseDetail = null,
            generatingExerciseDescriptionId = null,
        )
    }

    fun generateExerciseDescription(exerciseId: Long) {
        if (!featureConfig.aiEnabled) {
            uiState = uiState.copy(message = "AI exercise descriptions are not available in this build.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val existingDetail = uiState.selectedExerciseDetail
            val detail = if (existingDetail?.summary?.id == exerciseId) {
                existingDetail
            } else {
                container.catalogRepository.getExerciseDetail(exerciseId)
            } ?: run {
                uiState = uiState.copy(message = "Could not load the exercise description context.")
                return@launch
            }

            uiState = uiState.copy(generatingExerciseDescriptionId = exerciseId)
            runCatching {
                val generated = container.exerciseDescriptionService.generate(exerciseId)
                container.catalogRepository.saveGeneratedExerciseDescription(
                    exerciseId = exerciseId,
                    description = generated.description,
                    generationModel = generated.generationModel,
                    generationPromptVersion = generated.generationPromptVersion,
                )
                generated
            }.onSuccess {
                val refreshedDetail = container.catalogRepository.getExerciseDetail(exerciseId)
                uiState = uiState.copy(
                    selectedExerciseDetail = if (uiState.selectedExerciseDetail?.summary?.id == exerciseId) {
                        refreshedDetail
                    } else {
                        uiState.selectedExerciseDetail
                    },
                    generatingExerciseDescriptionId = null,
                    message = if (detail.generatedDescription == null) {
                        "Generated description for ${detail.summary.name}."
                    } else {
                        "Replaced generated description for ${detail.summary.name}."
                    },
                )
            }.onFailure { error ->
                uiState = uiState.copy(
                    generatingExerciseDescriptionId = null,
                    message = error.message ?: "Could not generate a description for ${detail.summary.name}.",
                )
            }
        }
    }

    fun openExerciseHistory(exerciseId: Long, exerciseName: String) {
        val initialIntensityFilter = defaultExerciseHistoryIntensityFilter(
            exerciseId = exerciseId,
            activeSession = uiState.activeSession,
        )
        val units = uiState.profile?.units ?: "imperial"
        viewModelScope.launch(Dispatchers.IO) {
            val detail = container.workoutRepository.loadExerciseHistory(
                exerciseId = exerciseId,
                fallbackName = exerciseName,
                prOnly = false,
                intensityFilter = initialIntensityFilter,
            )
            val allSets = container.generatorRepository.loadHistoricalSetsForRecommendations()
            val exerciseDetail = container.catalogRepository.getExerciseDetail(exerciseId)
            val trend = buildExerciseTrendPresentation(
                exerciseId = exerciseId,
                exerciseName = exerciseName,
                historySets = allSets,
                intensityFilter = initialIntensityFilter,
                equipment = exerciseDetail?.summary?.equipment,
                units = units,
            )
            uiState = uiState.copy(
                selectedExerciseHistory = detail,
                selectedExerciseTrend = trend,
            )
        }
    }

    fun setExerciseHistoryPrOnly(prOnly: Boolean) {
        val currentDetail = uiState.selectedExerciseHistory ?: return
        if (currentDetail.isPrOnlyFilterEnabled == prOnly) return
        viewModelScope.launch(Dispatchers.IO) {
            val detail = container.workoutRepository.loadExerciseHistory(
                exerciseId = currentDetail.exerciseId,
                fallbackName = currentDetail.exerciseName,
                prOnly = prOnly,
                intensityFilter = currentDetail.intensityFilter,
            )
            uiState = uiState.copy(selectedExerciseHistory = detail)
        }
    }

    fun setExerciseHistoryIntensityFilter(intensityFilter: ExerciseIntensityFilter) {
        val currentDetail = uiState.selectedExerciseHistory ?: return
        if (currentDetail.intensityFilter == intensityFilter) return
        reloadExerciseHistory(currentDetail, intensityFilter)
    }

    fun editHistoricalSetRir(setId: Long, rir: Int?) {
        val detail = uiState.selectedExerciseHistory ?: return
        if (!featureConfig.global.setEffort || (rir != null && rir !in 0..5)) return
        if (detail.entries.none { entry -> entry.workingSets.any { it.performedSetId == setId } }) return
        viewModelScope.launch(Dispatchers.IO) {
            container.workoutRepository.updateHistoricalSetRir(detail.exerciseId, setId, rir)
            container.hostSnapshotSyncClient.enqueueUpload("workout_edited")
            val current = uiState.selectedExerciseHistory ?: return@launch
            if (current.exerciseId == detail.exerciseId) reloadExerciseHistory(current, current.intensityFilter)
            if (uiState.activeSession != null) loadActiveExercisePerformanceStats(detail.exerciseId)
        }
    }

    private fun reloadExerciseHistory(currentDetail: ExerciseHistoryDetail, intensityFilter: ExerciseIntensityFilter) {
        val units = uiState.profile?.units ?: "imperial"
        viewModelScope.launch(Dispatchers.IO) {
            val detail = container.workoutRepository.loadExerciseHistory(
                exerciseId = currentDetail.exerciseId,
                fallbackName = currentDetail.exerciseName,
                prOnly = currentDetail.isPrOnlyFilterEnabled,
                intensityFilter = intensityFilter,
            )
            val allSets = container.generatorRepository.loadHistoricalSetsForRecommendations()
            val exerciseDetail = container.catalogRepository.getExerciseDetail(currentDetail.exerciseId)
            val trend = buildExerciseTrendPresentation(
                exerciseId = currentDetail.exerciseId,
                exerciseName = currentDetail.exerciseName,
                historySets = allSets,
                intensityFilter = intensityFilter,
                equipment = exerciseDetail?.summary?.equipment,
                units = units,
            )
            if (uiState.selectedExerciseHistory?.exerciseId != currentDetail.exerciseId) return@launch
            uiState = uiState.copy(
                selectedExerciseHistory = detail,
                selectedExerciseTrend = trend,
            )
        }
    }

    fun setExerciseHistoryViewMode(mode: ExerciseHistoryViewMode) {
        if (uiState.exerciseHistoryViewMode == mode) return
        uiState = uiState.copy(exerciseHistoryViewMode = mode)
    }

    fun toggleExerciseHistoryBirdsEyeSortOrder() {
        val next = when (uiState.exerciseHistoryBirdsEyeSortOrder) {
            BirdsEyeSortOrder.NewestFirst -> BirdsEyeSortOrder.OldestFirst
            BirdsEyeSortOrder.OldestFirst -> BirdsEyeSortOrder.NewestFirst
        }
        uiState = uiState.copy(exerciseHistoryBirdsEyeSortOrder = next)
    }

    fun closeExerciseHistory() {
        uiState = uiState.copy(
            selectedExerciseHistory = null,
            selectedExerciseTrend = null,
        )
    }

    fun openExerciseVideos(exerciseId: Long, exerciseName: String) {
        val query = "${exerciseName.trim()} exercise tutorial"
        val encoded = java.net.URLEncoder.encode(query, Charsets.UTF_8.name())
        uiState = uiState.copy(
            selectedExerciseVideos = ExerciseVideoLinks(
                exerciseId = exerciseId,
                exerciseName = exerciseName,
                youtubeAppUri = "vnd.youtube://results?search_query=$encoded",
                youtubeWebUrl = "https://www.youtube.com/results?search_query=$encoded",
                tiktokAppUri = "snssdk1233://search/result?keyword=$encoded",
                tiktokWebUrl = "https://www.tiktok.com/search?q=$encoded",
            ),
        )
    }

    fun closeExerciseVideos() {
        uiState = uiState.copy(selectedExerciseVideos = null)
    }

    fun toggleFavorite(exercise: ExerciseSummary) {
        viewModelScope.launch(Dispatchers.IO) {
            container.catalogRepository.toggleFavorite(exercise.id, !exercise.favorite)
            exerciseDiscoveryJob?.cancel()
            val updatedExercise = exercise.copy(favorite = !exercise.favorite)
            val stateWithoutDiscovery = uiState.withoutExerciseDiscovery()
            uiState = stateWithoutDiscovery.copy(
                selectedExerciseFamily = stateWithoutDiscovery.selectedExerciseFamily?.withUpdatedExerciseSummary(updatedExercise),
                exerciseFamilyTrail = stateWithoutDiscovery.exerciseFamilyTrail.withUpdatedExerciseSummary(updatedExercise),
            )
            refreshAll()
            if (uiState.selectedExerciseDetail?.summary?.id == exercise.id) {
                uiState = uiState.copy(
                    selectedExerciseDetail = container.catalogRepository.getExerciseDetail(exercise.id),
                )
            }
        }
    }

    fun toggleFavorite(exerciseId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val exercise = container.catalogRepository.exerciseById(exerciseId)
            if (exercise == null) {
                uiState = uiState.copy(message = "Could not load that exercise.")
                return@launch
            }
            container.catalogRepository.toggleFavorite(exercise.id, !exercise.favorite)
            exerciseDiscoveryJob?.cancel()
            val updatedExercise = exercise.copy(favorite = !exercise.favorite)
            val stateWithoutDiscovery = uiState.withoutExerciseDiscovery()
            uiState = stateWithoutDiscovery.copy(
                selectedExerciseFamily = stateWithoutDiscovery.selectedExerciseFamily?.withUpdatedExerciseSummary(updatedExercise),
                exerciseFamilyTrail = stateWithoutDiscovery.exerciseFamilyTrail.withUpdatedExerciseSummary(updatedExercise),
            )
            refreshAll()
            if (uiState.selectedExerciseDetail?.summary?.id == exercise.id) {
                uiState = uiState.copy(
                    selectedExerciseDetail = container.catalogRepository.getExerciseDetail(exercise.id),
                )
            }
        }
    }

    fun saveExerciseNote(exercise: ExerciseSummary, noteInput: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val normalizedNote = normalizeExerciseNote(noteInput)
            container.catalogRepository.setExerciseNote(exercise.id, normalizedNote)
            if (uiState.selectedExerciseDetail?.summary?.id == exercise.id) {
                uiState = uiState.copy(
                    selectedExerciseDetail = container.catalogRepository.getExerciseDetail(exercise.id),
                )
            }
            uiState = uiState.copy(
                message = if (normalizedNote == null) {
                    "${exercise.name} note cleared."
                } else {
                    "Saved note for ${exercise.name}."
                },
            )
        }
    }

    fun saveExerciseVideoLink(
        exercise: ExerciseSummary,
        linkId: Long?,
        labelInput: String,
        urlInput: String,
    ) {
        viewModelScope.launch(Dispatchers.IO) {
            val normalizedLabel = normalizeExerciseVideoLinkLabel(labelInput)
            val normalizedUrl = normalizeExerciseVideoLinkUrl(urlInput)
            if (normalizedLabel == null || normalizedUrl == null) {
                uiState = uiState.copy(message = "Enter a label and a valid YouTube or TikTok URL.")
                return@launch
            }
            container.catalogRepository.saveExerciseVideoLink(
                exerciseId = exercise.id,
                linkId = linkId,
                labelInput = normalizedLabel,
                urlInput = normalizedUrl,
            )
            if (uiState.selectedExerciseDetail?.summary?.id == exercise.id) {
                uiState = uiState.copy(
                    selectedExerciseDetail = container.catalogRepository.getExerciseDetail(exercise.id),
                )
            }
            uiState = uiState.copy(
                message = if (linkId == null) {
                    "Saved video link for ${exercise.name}."
                } else {
                    "Updated video link for ${exercise.name}."
                },
            )
        }
    }

    fun deleteExerciseVideoLink(exercise: ExerciseSummary, linkId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            container.catalogRepository.deleteExerciseVideoLink(exercise.id, linkId)
            if (uiState.selectedExerciseDetail?.summary?.id == exercise.id) {
                uiState = uiState.copy(
                    selectedExerciseDetail = container.catalogRepository.getExerciseDetail(exercise.id),
                )
            }
            uiState = uiState.copy(message = "Removed video link for ${exercise.name}.")
        }
    }

    fun setRecommendationBias(exerciseId: Long, selectedBias: RecommendationBias, currentBias: RecommendationBias) {
        viewModelScope.launch(Dispatchers.IO) {
            val nextBias = if (selectedBias == currentBias) RecommendationBias.Neutral else selectedBias
            container.catalogRepository.setRecommendationBias(exerciseId, nextBias)
            exerciseDiscoveryJob?.cancel()
            uiState = uiState.withoutExerciseDiscovery()
            refreshLibrary()
            refreshRecommendationBiasState(exerciseId)
        }
    }

    fun resetRecommendationPreferenceScore(exercise: ExerciseSummary) {
        if (exercise.preferenceScoreDelta == 0.0) return
        viewModelScope.launch(Dispatchers.IO) {
            container.catalogRepository.resetRecommendationPreferenceScore(exercise.id)
            exerciseDiscoveryJob?.cancel()
            uiState = uiState.withoutExerciseDiscovery()
            refreshLibrary()
            refreshRecommendationBiasState(exercise.id)
            if (uiState.selectedExerciseDetail?.summary?.id == exercise.id) {
                uiState = uiState.copy(
                    selectedExerciseDetail = container.catalogRepository.getExerciseDetail(exercise.id),
                )
            }
            uiState = uiState.copy(message = "${exercise.name} recommendation score reset.")
        }
    }

    fun addExerciseToBuilder(exercise: ExerciseSummary) {
        val updated = uiState.manualWorkoutItems + exercise.toWorkoutExercise(
            goal = uiState.onboardingDraft.goal,
            rationale = "Added manually from the exercise library.",
        )
        uiState = uiState.copy(
            manualWorkoutItems = updated,
            selectedTab = MainTab.Generate,
            message = "${exercise.name} added to the manual builder.",
        )
    }

    fun addWorkoutExerciseToBuilder(exercise: WorkoutExercise) {
        val updated = appendDistinctTemplateExercise(
            uiState.manualWorkoutItems,
            exercise.copy(rationale = "Added manually from a saved template."),
        )
        uiState = uiState.copy(
            manualWorkoutItems = updated,
            selectedTab = MainTab.Generate,
            message = if (updated.size == uiState.manualWorkoutItems.size) {
                "${exercise.name} is already in the manual builder."
            } else {
                "${exercise.name} added to the manual builder."
            },
        )
    }

    fun addExercisesToBuilder(exercises: List<ExerciseSummary>) {
        if (exercises.isEmpty()) return
        val existingIds = uiState.manualWorkoutItems.map { it.exerciseId }.toSet()
        val additions = exercises
            .distinctBy { it.id }
            .filterNot { it.id in existingIds }
            .map {
                it.toWorkoutExercise(
                    goal = uiState.onboardingDraft.goal,
                    rationale = "Added manually from the exercise library.",
                )
            }
        if (additions.isEmpty()) {
            uiState = uiState.copy(message = "Those exercises are already in the manual builder.")
            return
        }
        uiState = uiState.copy(
            manualWorkoutItems = uiState.manualWorkoutItems + additions,
            selectedTab = MainTab.Generate,
            message = "Added ${additions.size} exercise${if (additions.size == 1) "" else "s"} to the manual builder.",
        )
    }

    fun removeBuilderExercise(exerciseId: Long) {
        uiState = uiState.copy(
            manualWorkoutItems = uiState.manualWorkoutItems.filterNot { it.exerciseId == exerciseId },
        )
    }

    fun addExerciseToGeneratedWorkout(exercise: ExerciseSummary) {
        viewModelScope.launch(Dispatchers.IO) {
            val workout = uiState.generatedWorkout
            if (workout == null) {
                uiState = uiState.copy(message = "Generate a workout before adding to My Plan.")
                return@launch
            }
            if (workout.exercises.any { it.exerciseId == exercise.id }) {
                uiState = uiState.copy(message = "${exercise.name} is already in My Plan.")
                return@launch
            }
            val updatedExercises = workout.exercises + exercise.toWorkoutExercise(
                goal = uiState.onboardingDraft.goal,
                rationale = "Added to My Plan from the exercise library.",
            )
            val updatedWorkout = workout.withExercises(updatedExercises, uiState.profile?.durationMinutes)
            val projectedAnalytics = projectedAnalyticsFor(updatedWorkout)
            uiState = uiState.copy(
                generatedWorkout = updatedWorkout,
                projectedMuscleInsights = projectedAnalytics.muscles,
                projectedMovementInsights = projectedAnalytics.movements,
                selectedTab = MainTab.Generate,
                message = "${exercise.name} added to My Plan.",
            )
            if (workout.origin == "generated") {
                container.workoutRepository.recordGeneratedWorkoutFeedbackSignal(
                    workout = workout,
                    exercise = updatedExercises.last(),
                    signalType = WorkoutFeedbackSignalType.GENERATED_PLAN_MANUAL_ADD,
                )
                refreshRecommendationBiasState(exercise.id)
            }
        }
    }

    fun addWorkoutExerciseToGeneratedWorkout(exercise: WorkoutExercise) {
        viewModelScope.launch(Dispatchers.IO) {
            val workout = uiState.generatedWorkout
            if (workout == null) {
                uiState = uiState.copy(message = "Generate a workout before adding to My Plan.")
                return@launch
            }
            if (workout.exercises.any { it.exerciseId == exercise.exerciseId }) {
                uiState = uiState.copy(message = "${exercise.name} is already in My Plan.")
                return@launch
            }
            val addedExercise = exercise.copy(rationale = "Added to My Plan from a saved template.")
            val updatedWorkout = workout.withExercises(
                exercises = workout.exercises + addedExercise,
                fallbackMinutes = uiState.profile?.durationMinutes,
            )
            val projectedAnalytics = projectedAnalyticsFor(updatedWorkout)
            uiState = uiState.copy(
                generatedWorkout = updatedWorkout,
                projectedMuscleInsights = projectedAnalytics.muscles,
                projectedMovementInsights = projectedAnalytics.movements,
                selectedTab = MainTab.Generate,
                message = "${exercise.name} added to My Plan.",
            )
            if (workout.origin == "generated") {
                container.workoutRepository.recordGeneratedWorkoutFeedbackSignal(
                    workout = workout,
                    exercise = addedExercise,
                    signalType = WorkoutFeedbackSignalType.GENERATED_PLAN_MANUAL_ADD,
                )
                refreshRecommendationBiasState(exercise.exerciseId)
            }
        }
    }

    fun addExercisesToGeneratedWorkout(exercises: List<ExerciseSummary>) {
        if (exercises.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val workout = uiState.generatedWorkout
            if (workout == null) {
                uiState = uiState.copy(message = "Generate a workout before adding to My Plan.")
                return@launch
            }
            val existingIds = workout.exercises.map { it.exerciseId }.toSet()
            val additions = exercises
                .distinctBy { it.id }
                .filterNot { it.id in existingIds }
                .map {
                    it.toWorkoutExercise(
                        goal = uiState.onboardingDraft.goal,
                        rationale = "Added to My Plan from the exercise library.",
                    )
                }
            if (additions.isEmpty()) {
                uiState = uiState.copy(message = "Those exercises are already in My Plan.")
                return@launch
            }
            val updatedWorkout = workout.withExercises(
                exercises = workout.exercises + additions,
                fallbackMinutes = uiState.profile?.durationMinutes,
            )
            val projectedAnalytics = projectedAnalyticsFor(updatedWorkout)
            uiState = uiState.copy(
                generatedWorkout = updatedWorkout,
                projectedMuscleInsights = projectedAnalytics.muscles,
                projectedMovementInsights = projectedAnalytics.movements,
                selectedTab = MainTab.Generate,
                message = "Added ${additions.size} exercise${if (additions.size == 1) "" else "s"} to My Plan.",
            )
            if (workout.origin == "generated") {
                additions.forEach { addedExercise ->
                    container.workoutRepository.recordGeneratedWorkoutFeedbackSignal(
                        workout = workout,
                        exercise = addedExercise,
                        signalType = WorkoutFeedbackSignalType.GENERATED_PLAN_MANUAL_ADD,
                    )
                }
                refreshRecommendationBiasState()
            }
        }
    }

    fun removeGeneratedExercise(exerciseId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val workout = uiState.generatedWorkout ?: return@launch
            val removedExercise = workout.exercises.firstOrNull { it.exerciseId == exerciseId } ?: return@launch
            val updatedWorkout = workout.withExercises(
                exercises = workout.exercises.filterNot { it.exerciseId == exerciseId },
                fallbackMinutes = uiState.profile?.durationMinutes,
            )
            val projectedAnalytics = projectedAnalyticsFor(updatedWorkout)
            uiState = uiState.copy(
                generatedWorkout = updatedWorkout,
                projectedMuscleInsights = projectedAnalytics.muscles,
                projectedMovementInsights = projectedAnalytics.movements,
                message = "${removedExercise.name} removed from My Plan.",
            )
            if (workout.origin == "generated") {
                container.workoutRepository.recordGeneratedWorkoutFeedbackSignal(
                    workout = workout,
                    exercise = removedExercise,
                    signalType = WorkoutFeedbackSignalType.GENERATED_PLAN_REMOVE,
                )
                refreshRecommendationBiasState(exerciseId)
            }
        }
    }

    fun updateManualWorkoutName(value: String) {
        uiState = uiState.copy(manualWorkoutName = value)
    }

    fun updateManualWorkoutIntensityCategory(category: ExerciseIntensityCategory) {
        if (uiState.manualWorkoutIntensityCategory == category) return
        uiState = uiState.copy(manualWorkoutIntensityCategory = category)
    }

    fun updateActiveSessionIntensityCategory(category: ExerciseIntensityCategory) {
        val session = uiState.activeSession ?: return
        val previousCategory = session.resolvedIntensityCategory()
        if (
            session.intensityCategory == category &&
            session.exercises.all { it.intensityCategory == category }
        ) {
            return
        }
        val immediateSession = session.withIntensityCategory(category)
        uiState = uiState.copy(activeSession = immediateSession)
        persistActiveSessionState(
            session = immediateSession,
            selectedExerciseIndex = uiState.activeSessionExerciseIndex,
        )

        val sessionStartedAtUtc = session.startedAtUtc
        viewModelScope.launch(Dispatchers.IO) {
            val profile = container.userRepository.loadProfile()
            val history = container.generatorRepository.loadHistoricalSetsForRecommendations()
            val currentSession = uiState.activeSession ?: return@launch
            if (currentSession.startedAtUtc != sessionStartedAtUtc) return@launch
            if (currentSession.resolvedIntensityCategory() != category) return@launch

            val represcribed = represcribeActiveSessionForIntensityCategory(
                session = currentSession,
                previousCategory = previousCategory,
                targetCategory = category,
                profile = profile,
                history = history,
                detailLookup = { exerciseId -> container.catalogRepository.getExerciseDetail(exerciseId) },
                prescriptionEngine = exercisePrescriptionEngine,
            )
            val latestSession = uiState.activeSession ?: return@launch
            if (latestSession.startedAtUtc != sessionStartedAtUtc) return@launch
            if (latestSession.resolvedIntensityCategory() != category) return@launch

            val refreshedRationales = represcribed.exercises.mapIndexed { idx, exercise ->
                exercise.exerciseId to buildActiveExerciseTargetRationale(
                    exercise = exercise,
                    exerciseIndex = idx,
                    allSessionExercises = represcribed.exercises,
                    historySets = history,
                    units = profile?.units ?: "imperial",
                    goal = profile?.goal,
                )
            }.toMap()
            uiState = uiState.copy(
                activeSession = represcribed,
                activeExerciseTargetRationaleById = refreshedRationales,
            )
            persistActiveSessionState(
                session = represcribed,
                selectedExerciseIndex = uiState.activeSessionExerciseIndex,
            )
        }
    }

    fun saveManualTemplate() {
        viewModelScope.launch(Dispatchers.IO) {
            if (uiState.manualWorkoutItems.isEmpty()) {
                uiState = uiState.copy(message = "Add exercises before saving a template.")
                return@launch
            }
            val editingTemplateId = uiState.editingTemplateId
            if (editingTemplateId != null) {
                container.workoutRepository.updateTemplate(
                    templateId = editingTemplateId,
                    name = uiState.manualWorkoutName,
                    origin = uiState.editingTemplateOrigin ?: "manual",
                    exercises = uiState.manualWorkoutItems,
                )
            } else {
                container.workoutRepository.saveTemplate(
                    name = uiState.manualWorkoutName,
                    origin = "manual",
                    exercises = uiState.manualWorkoutItems,
                )
            }
            container.hostSnapshotSyncClient.enqueueUpload("template_changed")
            refreshAll()
            uiState = uiState.copy(
                message = if (editingTemplateId != null) "Template updated." else "Manual template saved.",
            )
        }
    }

    fun saveGeneratedTemplate(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val workout = uiState.generatedWorkout ?: return@launch
            container.workoutRepository.saveTemplate(
                name = name,
                origin = "generated",
                exercises = workout.exercises,
            )
            container.hostSnapshotSyncClient.enqueueUpload("template_changed")
            refreshAll()
            uiState = uiState.copy(message = "Generated workout saved as a template.")
        }
    }

    fun addExerciseToExistingTemplate(templateId: Long, exercise: ExerciseSummary) {
        viewModelScope.launch(Dispatchers.IO) {
            val template = container.workoutRepository.loadEditableTemplate(templateId)
            if (template == null) {
                uiState = uiState.copy(message = "Could not load that template.")
                return@launch
            }
            val templateExercise = exercise.toWorkoutExercise(
                goal = uiState.profile?.goal ?: uiState.onboardingDraft.goal,
                rationale = "Added from the exercise library.",
            )
            val draftExercises = when (template.id) {
                uiState.todayEditingTemplateId -> uiState.todayEditingTemplateItems
                uiState.editingTemplateId -> uiState.manualWorkoutItems
                else -> template.exercises
            }
            val updatedExercises = appendDistinctTemplateExercise(draftExercises, templateExercise)
            if (updatedExercises.size == draftExercises.size) {
                uiState = uiState.copy(message = "${exercise.name} is already in ${template.name}.")
                return@launch
            }
            if (template.id == uiState.todayEditingTemplateId) {
                uiState = uiState.copy(
                    todayEditingTemplateItems = updatedExercises,
                    message = "${exercise.name} added to ${template.name}.",
                )
                return@launch
            }
            if (template.id == uiState.editingTemplateId) {
                uiState = uiState.copy(
                    manualWorkoutItems = updatedExercises,
                    message = "${exercise.name} added to ${template.name}.",
                )
                return@launch
            }
            container.workoutRepository.updateTemplate(
                templateId = template.id,
                name = template.name,
                origin = template.origin,
                exercises = updatedExercises,
            )
            uiState = uiState.copy(
                templates = container.workoutRepository.loadTemplates(),
                templateExerciseIds = container.workoutRepository.loadTemplateExerciseIds(),
                message = "${exercise.name} added to ${template.name}.",
            )
        }
    }

    fun createTemplateFromExercise(name: String, exercise: ExerciseSummary) {
        val trimmedName = name.trim()
        if (trimmedName.isBlank()) {
            uiState = uiState.copy(message = "Template name cannot be blank.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            container.workoutRepository.saveTemplate(
                name = trimmedName,
                origin = "manual",
                exercises = listOf(
                    exercise.toWorkoutExercise(
                        goal = uiState.profile?.goal ?: uiState.onboardingDraft.goal,
                        rationale = "Started this template from the exercise library.",
                    ),
                ),
            )
            uiState = uiState.copy(
                templates = container.workoutRepository.loadTemplates(),
                templateExerciseIds = container.workoutRepository.loadTemplateExerciseIds(),
                message = "Created $trimmedName with ${exercise.name}.",
            )
        }
    }

    fun generateWorkout() {
        generateForDay(null)
    }

    internal fun generateForDay(day: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            val profile = container.userRepository.loadProfile()
            if (profile == null) {
                uiState = uiState.copy(message = "Finish onboarding before generating.")
                return@launch
            }
            val splitProgram = uiState.splitPrograms.firstOrNull { it.id == profile.splitProgramId } ?: uiState.splitPrograms.first()
            val requestContext = workoutGenerationRequestContext(uiState.generatedWorkout)
            val workout = container.generatorRepository.generateWorkout(
                profile = profile,
                splitProgram = splitProgram,
                locationModes = uiState.locationModes,
                previousExerciseIds = requestContext.previousExerciseIds,
                variationSeed = System.currentTimeMillis(),
                requestedFocus = day ?: requestContext.requestedFocus,
            )
            val projectedAnalytics = projectedAnalyticsFor(workout)
            uiState = uiState.copy(
                generatedWorkout = workout,
                projectedMuscleInsights = projectedAnalytics.muscles,
                projectedMovementInsights = projectedAnalytics.movements,
                selectedTab = MainTab.Generate,
                message = "Generated a ${workout.title.lowercase()} workout.",
            )
        }
    }

    fun swapGeneratedWorkoutToFocus(targetFocus: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val currentWorkout = uiState.generatedWorkout ?: return@launch
            val profile = container.userRepository.loadProfile() ?: return@launch
            val splitProgram = uiState.splitPrograms.firstOrNull { it.id == profile.splitProgramId } ?: return@launch
            if (currentWorkout.focusKey == targetFocus) return@launch
            val workout = container.generatorRepository.generateWorkout(
                profile = profile,
                splitProgram = splitProgram,
                locationModes = uiState.locationModes,
                previousExerciseIds = currentWorkout.exercises.map { it.exerciseId }.toSet(),
                variationSeed = System.currentTimeMillis(),
                requestedFocus = targetFocus,
            )
            val projectedAnalytics = projectedAnalyticsFor(workout)
            uiState = uiState.copy(
                generatedWorkout = workout,
                projectedMuscleInsights = projectedAnalytics.muscles,
                projectedMovementInsights = projectedAnalytics.movements,
                selectedTab = MainTab.Generate,
                message = "Swapped to ${workout.title.lowercase()}.",
            )
        }
    }

    fun startGeneratedWorkout() {
        val workout = uiState.generatedWorkout ?: return
        exerciseTemplates.resetIfNeeded()
        if (workout.exercises.isEmpty()) {
            uiState = uiState.copy(message = "Add at least one exercise to My Plan first.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val session = buildActiveSession(workout)
            container.workoutRepository.clearAbandonedWorkout()
            container.workoutRepository.saveActiveSession(session, null)
            syncActiveWorkoutNotification(session)
            refreshAll()
            val activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(session)
            uiState = uiState.copy(
                activeSession = session,
                activeSessionExerciseDetailsById = activeSessionExerciseDetailsById,
                activeSessionExerciseIndex = null,
                activeSessionAddExerciseVisible = false,
                skippedExerciseFeedbackPrompt = null,
                customExerciseDraft = null,
                message = null,
            )
        }
    }

    fun startFreshnessReEntryWorkout() {
        viewModelScope.launch(Dispatchers.IO) {
            val profile = container.userRepository.loadProfile()
            if (profile == null) {
                uiState = uiState.copy(message = "Finish onboarding before starting re-entry.")
                return@launch
            }
            val trainingFreshness = uiState.trainingFreshness
            if (trainingFreshness == null) {
                uiState = uiState.copy(message = "Log a workout before re-entry mode can build from freshness.")
                return@launch
            }
            val splitPrograms = uiState.splitPrograms.ifEmpty { container.userRepository.loadSplitPrograms() }
            val splitProgram = splitPrograms.firstOrNull { it.id == profile.splitProgramId }
                ?: splitPrograms.firstOrNull()
                ?: run {
                    uiState = uiState.copy(message = "No split programs are available for generation.")
                    return@launch
                }
            val locationModes = uiState.locationModes.ifEmpty { container.userRepository.loadLocationModes() }
            val reEntry = buildFreshnessReEntryState(
                profile = profile,
                history = container.workoutRepository.loadHistory(),
                trainingFreshness = trainingFreshness,
                locationLabel = locationModes.firstOrNull { it.id == profile.activeLocationModeId }?.displayName.orEmpty(),
            ) ?: run {
                uiState = uiState.copy(message = "Re-entry mode is not needed right now.")
                return@launch
            }
            val generated = container.generatorRepository.generateWorkout(
                profile = profile.copy(durationMinutes = reEntry.suggestedDurationMinutes),
                splitProgram = splitProgram,
                locationModes = locationModes,
                previousExerciseIds = emptySet(),
                variationSeed = System.currentTimeMillis(),
                requestedFocus = reEntry.focusKey,
            )
            val workout = shapeFreshnessReEntryWorkout(generated, reEntry)
            if (workout.exercises.isEmpty()) {
                uiState = uiState.copy(message = "No ${reEntry.locationLabel.lowercase()} exercises matched re-entry mode.")
                return@launch
            }
            val session = buildActiveSession(workout)
            container.workoutRepository.clearAbandonedWorkout()
            container.workoutRepository.saveActiveSession(session, null)
            syncActiveWorkoutNotification(session)
            val activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(session)
            uiState = uiState.copy(
                activeSession = session,
                activeSessionExerciseDetailsById = activeSessionExerciseDetailsById,
                activeSessionExerciseIndex = null,
                activeSessionAddExerciseVisible = false,
                skippedExerciseFeedbackPrompt = null,
                customExerciseDraft = null,
                generatedWorkout = null,
                projectedMuscleInsights = emptyList(),
                projectedMovementInsights = emptyList(),
                message = null,
            )
        }
    }

    fun startManualWorkout() {
        if (uiState.manualWorkoutItems.isEmpty()) {
            uiState = uiState.copy(message = "Add exercises to the builder first.")
            return
        }
        val profile = uiState.profile ?: return
        val workout = WorkoutPlan(
            title = uiState.manualWorkoutName.ifBlank { "Manual Workout" },
            subtitle = "Manual builder • ${profile.durationMinutes} min",
            locationModeId = profile.activeLocationModeId,
            estimatedMinutes = profile.durationMinutes,
            origin = "manual",
            intensityCategory = uiState.manualWorkoutIntensityCategory,
            exercises = uiState.manualWorkoutItems,
        )
        viewModelScope.launch(Dispatchers.IO) {
            val session = buildActiveSession(workout)
            container.workoutRepository.clearAbandonedWorkout()
            container.workoutRepository.saveActiveSession(session, null)
            syncActiveWorkoutNotification(session)
            refreshAll()
            val activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(session)
            uiState = uiState.copy(
                activeSession = session,
                activeSessionExerciseDetailsById = activeSessionExerciseDetailsById,
                activeSessionExerciseIndex = null,
                activeSessionAddExerciseVisible = false,
                skippedExerciseFeedbackPrompt = null,
                customExerciseDraft = null,
                message = null,
            )
        }
    }

    fun startTemplate(templateId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val workout = container.workoutRepository.loadTemplate(templateId)
            if (workout == null) {
                uiState = uiState.copy(message = "Could not load that template.")
                return@launch
            }
            container.workoutRepository.clearAbandonedWorkout()
            val session = buildActiveSession(workout)
            container.workoutRepository.saveActiveSession(session, null)
            syncActiveWorkoutNotification(session)
            refreshAll()
            val activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(session)
            uiState = uiState.copy(
                activeSession = session,
                activeSessionExerciseDetailsById = activeSessionExerciseDetailsById,
                activeSessionExerciseIndex = null,
                activeSessionAddExerciseVisible = false,
                skippedExerciseFeedbackPrompt = null,
                customExerciseDraft = null,
                message = null,
            )
        }
    }

    fun editTemplate(templateId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val template = container.workoutRepository.loadEditableTemplate(templateId)
            if (template == null) {
                uiState = uiState.copy(message = "Could not load that template for editing.")
                return@launch
            }
            uiState = uiState.copy(
                todayEditingTemplateId = template.id,
                todayEditingTemplateOrigin = template.origin,
                todayEditingTemplateName = template.name,
                todayEditingTemplateItems = template.exercises,
                message = "Editing ${template.name}.",
            )
        }
    }

    fun closeTodayTemplateEditor() {
        uiState = uiState.copy(
            todayEditingTemplateId = null,
            todayEditingTemplateOrigin = null,
            todayEditingTemplateName = "",
            todayEditingTemplateItems = emptyList(),
            message = null,
        )
    }

    fun updateTodayTemplateName(value: String) {
        uiState = uiState.copy(todayEditingTemplateName = value)
    }

    fun removeTodayTemplateExercise(exerciseId: Long) {
        uiState = uiState.copy(
            todayEditingTemplateItems = uiState.todayEditingTemplateItems.filterNot { it.exerciseId == exerciseId },
        )
    }

    fun addExercisesToTodayTemplate(exercises: List<ExerciseSummary>) {
        if (exercises.isEmpty()) return
        val existingIds = uiState.todayEditingTemplateItems.map { it.exerciseId }.toSet()
        val additions = exercises
            .distinctBy { it.id }
            .filterNot { it.id in existingIds }
            .map {
                it.toWorkoutExercise(
                    goal = uiState.onboardingDraft.goal,
                    rationale = "Added manually from the exercise library.",
                )
            }
        if (additions.isEmpty()) {
            uiState = uiState.copy(message = "Those exercises are already in this template.")
            return
        }
        uiState = uiState.copy(
            todayEditingTemplateItems = uiState.todayEditingTemplateItems + additions,
            message = "Added ${additions.size} exercise${if (additions.size == 1) "" else "s"} to the template.",
        )
    }

    fun addWorkoutExerciseToExistingTemplate(templateId: Long, exercise: WorkoutExercise) {
        viewModelScope.launch(Dispatchers.IO) {
            val template = container.workoutRepository.loadEditableTemplate(templateId)
            if (template == null) {
                uiState = uiState.copy(message = "Could not load that template.")
                return@launch
            }
            val draftExercises = when (template.id) {
                uiState.todayEditingTemplateId -> uiState.todayEditingTemplateItems
                uiState.editingTemplateId -> uiState.manualWorkoutItems
                else -> template.exercises
            }
            val updatedExercises = appendDistinctTemplateExercise(draftExercises, exercise)
            if (updatedExercises.size == draftExercises.size) {
                uiState = uiState.copy(message = "${exercise.name} is already in ${template.name}.")
                return@launch
            }
            if (template.id == uiState.todayEditingTemplateId) {
                uiState = uiState.copy(
                    todayEditingTemplateItems = updatedExercises,
                    message = "${exercise.name} added to ${template.name}.",
                )
                return@launch
            }
            if (template.id == uiState.editingTemplateId) {
                uiState = uiState.copy(
                    manualWorkoutItems = updatedExercises,
                    message = "${exercise.name} added to ${template.name}.",
                )
                return@launch
            }
            container.workoutRepository.updateTemplate(
                templateId = template.id,
                name = template.name,
                origin = template.origin,
                exercises = updatedExercises,
            )
            refreshAll()
            uiState = uiState.copy(message = "${exercise.name} added to ${template.name}.")
        }
    }

    fun createTemplateFromWorkoutExercise(name: String, exercise: WorkoutExercise) {
        viewModelScope.launch(Dispatchers.IO) {
            val trimmedName = name.trim()
            if (trimmedName.isBlank()) {
                uiState = uiState.copy(message = "Template name cannot be blank.")
                return@launch
            }
            container.workoutRepository.saveTemplate(
                name = trimmedName,
                origin = "manual",
                exercises = listOf(exercise.copy(rationale = "Started this template from a saved template exercise.")),
            )
            refreshAll()
            uiState = uiState.copy(message = "Template created.")
        }
    }

    fun saveTodayTemplate() {
        viewModelScope.launch(Dispatchers.IO) {
            val editingTemplateId = uiState.todayEditingTemplateId
            if (editingTemplateId == null) return@launch
            if (uiState.todayEditingTemplateItems.isEmpty()) {
                uiState = uiState.copy(message = "Add exercises before updating this template.")
                return@launch
            }
            container.workoutRepository.updateTemplate(
                templateId = editingTemplateId,
                name = uiState.todayEditingTemplateName,
                origin = uiState.todayEditingTemplateOrigin ?: "manual",
                exercises = uiState.todayEditingTemplateItems,
            )
            refreshAll()
            uiState = uiState.copy(
                todayEditingTemplateId = null,
                todayEditingTemplateOrigin = null,
                todayEditingTemplateName = "",
                todayEditingTemplateItems = emptyList(),
                message = "Template updated.",
            )
        }
    }

    fun saveTodayTemplateAs(name: String, exercises: List<WorkoutExercise>) {
        viewModelScope.launch(Dispatchers.IO) {
            val trimmedName = name.trim()
            if (trimmedName.isBlank()) {
                uiState = uiState.copy(message = "Template name cannot be blank.")
                return@launch
            }
            if (exercises.isEmpty()) {
                uiState = uiState.copy(message = "No filtered exercises to save.")
                return@launch
            }
            container.workoutRepository.saveTemplate(
                name = trimmedName,
                origin = uiState.todayEditingTemplateOrigin ?: "manual",
                exercises = exercises,
            )
            refreshAll()
            uiState = uiState.copy(message = "Template saved as $trimmedName.")
        }
    }

    fun startTodayTemplateWorkout() {
        uiState.todayEditingTemplateId ?: return
        val profile = uiState.profile ?: return
        if (uiState.todayEditingTemplateItems.isEmpty()) {
            uiState = uiState.copy(message = "Add exercises before starting this template.")
            return
        }
        val workout = WorkoutPlan(
            title = uiState.todayEditingTemplateName.ifBlank { "Template Workout" },
            subtitle = "Saved template • ${profile.durationMinutes} min",
            locationModeId = profile.activeLocationModeId,
            estimatedMinutes = profile.durationMinutes,
            origin = uiState.todayEditingTemplateOrigin ?: "manual",
            exercises = uiState.todayEditingTemplateItems,
        )
        viewModelScope.launch(Dispatchers.IO) {
            val session = buildActiveSession(workout)
            container.workoutRepository.clearAbandonedWorkout()
            container.workoutRepository.saveActiveSession(session, null)
            syncActiveWorkoutNotification(session)
            refreshAll()
            val activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(session)
            uiState = uiState.copy(
                todayEditingTemplateId = null,
                todayEditingTemplateOrigin = null,
                todayEditingTemplateName = "",
                todayEditingTemplateItems = emptyList(),
                activeSession = session,
                activeSessionExerciseDetailsById = activeSessionExerciseDetailsById,
                activeSessionExerciseIndex = null,
                activeSessionAddExerciseVisible = false,
                skippedExerciseFeedbackPrompt = null,
                customExerciseDraft = null,
                message = "Starting ${workout.title}.",
            )
        }
    }

    fun startTodayTemplateViewWorkout(exercises: List<WorkoutExercise>) {
        uiState.todayEditingTemplateId ?: return
        val profile = uiState.profile ?: return
        val visibleExercises = exercises.distinctBy { it.exerciseId }
        if (visibleExercises.isEmpty()) {
            uiState = uiState.copy(message = "No filtered exercises to start.")
            return
        }
        val workout = WorkoutPlan(
            title = uiState.todayEditingTemplateName.ifBlank { "Template Workout" },
            subtitle = "Filtered template • ${profile.durationMinutes} min",
            locationModeId = profile.activeLocationModeId,
            estimatedMinutes = profile.durationMinutes,
            origin = uiState.todayEditingTemplateOrigin ?: "manual",
            exercises = visibleExercises,
        )
        viewModelScope.launch(Dispatchers.IO) {
            val session = buildActiveSession(workout)
            container.workoutRepository.clearAbandonedWorkout()
            container.workoutRepository.saveActiveSession(session, null)
            syncActiveWorkoutNotification(session)
            refreshAll()
            val activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(session)
            uiState = uiState.copy(
                todayEditingTemplateId = null,
                todayEditingTemplateOrigin = null,
                todayEditingTemplateName = "",
                todayEditingTemplateItems = emptyList(),
                activeSession = session,
                activeSessionExerciseDetailsById = activeSessionExerciseDetailsById,
                activeSessionExerciseIndex = null,
                activeSessionAddExerciseVisible = false,
                skippedExerciseFeedbackPrompt = null,
                customExerciseDraft = null,
                message = "Starting ${workout.title}.",
            )
        }
    }

    fun renameTemplate(templateId: Long, name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val trimmedName = name.trim()
            if (trimmedName.isBlank()) {
                uiState = uiState.copy(message = "Template name cannot be blank.")
                return@launch
            }
            container.workoutRepository.renameTemplate(templateId, trimmedName)
            if (uiState.editingTemplateId == templateId) {
                uiState = uiState.copy(manualWorkoutName = trimmedName)
            }
            if (uiState.todayEditingTemplateId == templateId) {
                uiState = uiState.copy(todayEditingTemplateName = trimmedName)
            }
            refreshAll()
            uiState = uiState.copy(message = "Template renamed.")
        }
    }

    fun deleteTemplate(templateId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            container.workoutRepository.deleteTemplate(templateId)
            container.hostSnapshotSyncClient.enqueueUpload("template_changed")
            val clearBuilderEdit = uiState.editingTemplateId == templateId
            val clearTodayEdit = uiState.todayEditingTemplateId == templateId
            refreshAll()
            uiState = uiState.copy(
                editingTemplateId = if (clearBuilderEdit) null else uiState.editingTemplateId,
                editingTemplateOrigin = if (clearBuilderEdit) null else uiState.editingTemplateOrigin,
                manualWorkoutName = if (clearBuilderEdit) "Custom Workout" else uiState.manualWorkoutName,
                manualWorkoutIntensityCategory = if (clearBuilderEdit) {
                    ExerciseIntensityCategory.STANDARD
                } else {
                    uiState.manualWorkoutIntensityCategory
                },
                manualWorkoutItems = if (clearBuilderEdit) emptyList() else uiState.manualWorkoutItems,
                todayEditingTemplateId = if (clearTodayEdit) null else uiState.todayEditingTemplateId,
                todayEditingTemplateOrigin = if (clearTodayEdit) null else uiState.todayEditingTemplateOrigin,
                todayEditingTemplateName = if (clearTodayEdit) "" else uiState.todayEditingTemplateName,
                todayEditingTemplateItems = if (clearTodayEdit) emptyList() else uiState.todayEditingTemplateItems,
                message = "Template deleted.",
            )
        }
    }

    fun openSessionExercise(exerciseIndex: Int) {
        uiState = uiState.copy(activeSessionExerciseIndex = exerciseIndex)
        persistActiveSessionState(selectedExerciseIndex = exerciseIndex)
        uiState.activeSession?.let { session ->
            session.exercises.getOrNull(exerciseIndex)?.let { exercise ->
                loadActiveExercisePerformanceStats(exercise.exerciseId)
                loadActiveExerciseTargetRationale(session, exerciseIndex)
            }
        }
    }

    private fun loadActiveExerciseTargetRationale(session: ActiveSession, exerciseIndex: Int) {
        val exercise = session.exercises.getOrNull(exerciseIndex) ?: return
        val units = uiState.profile?.units ?: "imperial"
        val goal = uiState.profile?.goal
        viewModelScope.launch(Dispatchers.IO) {
            val historySets = container.generatorRepository.loadHistoricalSetsForRecommendations()
            val rationale = buildActiveExerciseTargetRationale(
                exercise = exercise,
                exerciseIndex = exerciseIndex,
                allSessionExercises = session.exercises,
                historySets = historySets,
                units = units,
                goal = goal,
            )
            uiState = uiState.copy(
                activeExerciseTargetRationaleById = uiState.activeExerciseTargetRationaleById + (exercise.exerciseId to rationale),
            )
        }
    }

    private fun loadActiveExercisePerformanceStats(exerciseId: Long) {
        if (uiState.activeExercisePerformanceStatsById.containsKey(exerciseId)) return
        viewModelScope.launch(Dispatchers.IO) {
            val stats = container.workoutRepository.loadExercisePerformanceStats(exerciseId) ?: return@launch
            uiState = uiState.copy(
                activeExercisePerformanceStatsById = uiState.activeExercisePerformanceStatsById + (exerciseId to stats),
            )
        }
    }

    fun toggleSessionPause() {
        val session = uiState.activeSession ?: return
        val updatedSession = if (session.isPaused) {
            session.resume()
        } else {
            session.pause()
        }
        uiState = uiState.copy(activeSession = updatedSession)
        persistActiveSessionState(session = updatedSession)
    }

    fun closeSessionExercise() {
        uiState = uiState.copy(activeSessionExerciseIndex = null)
        persistActiveSessionState(selectedExerciseIndex = null)
    }

    fun pickNextSessionExercise(
        equipmentFilter: String? = null,
        bodyRegionFilterKey: String? = null,
        muscleFilterKey: String? = null,
        muscleTargetBucketKey: String? = null,
        muscleTargetSubcategoryKey: String? = null,
    ) {
        val session = uiState.activeSession ?: return
        val smartTargetMuscle = uiState.profile?.smartPickerTargetMuscle
        val resolvedEquipmentFilter = resolveActiveSessionEquipmentFilter(
            session = session,
            equipmentFilter = equipmentFilter,
        )
        val resolvedBodyRegionFilter = resolveActiveSessionBodyRegionFilter(bodyRegionFilterKey)
        val resolvedMuscleFilter = resolveActiveSessionMuscleFilter(muscleFilterKey)
        val resolvedTargetBucket = resolveActiveSessionMuscleTargetBucket(muscleTargetBucketKey)
        val resolvedTargetSubcategory = resolveActiveSessionMuscleTargetSubcategory(muscleTargetSubcategoryKey)
        viewModelScope.launch(Dispatchers.IO) {
            val untouchedExerciseIds = session.exercises
                .filter(SessionExercise::isNotStartedInActiveWorkout)
                .filter { exercise ->
                    resolvedEquipmentFilter == null || exercise.equipment.equals(resolvedEquipmentFilter, ignoreCase = true)
                }
                .filter { exercise ->
                    activeSessionExerciseMatchesBodyRegion(
                        exercise = exercise,
                        bodyRegionFilterKey = resolvedBodyRegionFilter?.key,
                    )
                }
                .map(SessionExercise::exerciseId)
            val exerciseDetailsById = loadExerciseDetailsById(untouchedExerciseIds)
            val pickedExerciseIndex = pickNextSessionExerciseIndex(
                session = session,
                smartTargetMuscle = smartTargetMuscle,
                exerciseDetailsById = exerciseDetailsById,
                equipmentFilter = resolvedEquipmentFilter,
                bodyRegionFilterKey = resolvedBodyRegionFilter?.key,
                muscleFilterKey = resolvedMuscleFilter?.key,
                muscleTargetBucketKey = resolvedTargetBucket,
                muscleTargetSubcategoryKey = resolvedTargetSubcategory,
            ) ?: run {
                val filterLabel = activeSessionPickNextFilterLabel(
                    equipment = resolvedEquipmentFilter,
                    bodyRegion = resolvedBodyRegionFilter?.label,
                    muscle = resolvedMuscleFilter?.label,
                    muscleTarget = libraryMuscleTargetFilterLabel(
                        bucketKey = resolvedTargetBucket,
                        subcategoryKey = resolvedTargetSubcategory,
                    ).takeIf { it.isNotBlank() },
                )
                uiState = uiState.copy(
                    message = if (filterLabel == null) {
                        "No untouched exercises left. Pick an exercise already in progress."
                    } else {
                        "No untouched exercises match $filterLabel. Clear filters or pick an exercise already in progress."
                    },
                )
                return@launch
            }
            val pickedExercise = session.exercises[pickedExerciseIndex]
            uiState = uiState.copy(
                activeSessionExerciseIndex = pickedExerciseIndex,
                message = "Next up: ${pickedExercise.name}.",
            )
            persistActiveSessionState(selectedExerciseIndex = pickedExerciseIndex)
        }
    }

    fun updateSessionValue(exerciseIndex: Int, setIndex: Int, value: String, isWeight: Boolean) {
        val session = uiState.activeSession ?: return
        val updatedExercises = session.exercises.toMutableList()
        val exercise = updatedExercises[exerciseIndex]
        val updatedSets = exercise.sets.toMutableList()
        val targetSet = updatedSets[setIndex]
        val propagationSource = if (isWeight) targetSet.weight else targetSet.reps
        updatedSets[setIndex] = if (isWeight) {
            targetSet.copy(weight = value)
        } else {
            targetSet.copy(reps = value)
        }
        for (index in (setIndex + 1) until updatedSets.size) {
            val set = updatedSets[index]
            if (set.completed) continue
            updatedSets[index] = if (isWeight) {
                if (set.weight == propagationSource) {
                    set.copy(weight = value)
                } else {
                    set
                }
            } else {
                if (set.reps == propagationSource) {
                    set.copy(reps = value)
                } else {
                    set
                }
            }
        }
        updatedExercises[exerciseIndex] = exercise.copy(sets = updatedSets)
        val updatedSession = session.copy(exercises = updatedExercises)
        uiState = uiState.copy(activeSession = updatedSession)
        persistActiveSessionState(session = updatedSession)
    }

    fun updateSessionWorkUnitValue(exerciseIndex: Int, setIndex: Int, unitKey: String, value: String) {
        val session = uiState.activeSession ?: return
        val updatedExercises = session.exercises.toMutableList()
        val exercise = updatedExercises[exerciseIndex]
        val updatedSets = exercise.sets.toMutableList()
        val targetSet = updatedSets[setIndex]
        val propagationSource = targetSet.workUnitValues[unitKey].orEmpty()
        updatedSets[setIndex] = targetSet.copy(
            workUnitValues = targetSet.workUnitValues + (unitKey to value),
        )
        for (index in (setIndex + 1) until updatedSets.size) {
            val set = updatedSets[index]
            if (set.completed) continue
            if (set.workUnitValues[unitKey].orEmpty() == propagationSource) {
                updatedSets[index] = set.copy(
                    workUnitValues = set.workUnitValues + (unitKey to value),
                )
            }
        }
        updatedExercises[exerciseIndex] = exercise.copy(sets = updatedSets)
        val updatedSession = session.copy(exercises = updatedExercises)
        uiState = uiState.copy(activeSession = updatedSession)
        persistActiveSessionState(session = updatedSession)
    }

    fun applyWeightToNextIncompleteSet(exerciseIndex: Int, weight: Double) {
        val session = uiState.activeSession ?: return
        val updatedExercises = session.exercises.toMutableList()
        val exercise = updatedExercises.getOrNull(exerciseIndex) ?: return
        val updatedSets = exercise.sets.toMutableList()
        val nextIndex = updatedSets.indexOfFirst { !it.completed }
        if (nextIndex == -1) return
        updatedSets[nextIndex] = updatedSets[nextIndex].copy(
            weight = formatSessionWeightValue(weight),
        )
        updatedExercises[exerciseIndex] = exercise.copy(sets = updatedSets)
        val updatedSession = session.copy(exercises = updatedExercises)
        uiState = uiState.copy(
            activeSession = updatedSession,
            message = "Next set weight set to ${formatSessionWeightValue(weight)} lb.",
        )
        persistActiveSessionState(session = updatedSession)
    }

    fun toggleSessionSetComplete(exerciseIndex: Int, setIndex: Int) {
        val session = uiState.activeSession ?: return
        val exercise = session.exercises.getOrNull(exerciseIndex) ?: return
        val targetSet = exercise.sets.getOrNull(setIndex) ?: return
        val completedSetId = targetSet.id
        val willCompleteSet = !targetSet.completed
        val updatedSession = toggleSessionSetCompleteInActiveSession(
            session = session,
            exerciseIndex = exerciseIndex,
            setIndex = setIndex,
            at = Instant.now(),
        )
        uiState = uiState.copy(activeSession = updatedSession)
        persistActiveSessionState(session = updatedSession)
        if (willCompleteSet) {
            handleBountyAfterSetCompletion(
                afterSession = updatedSession,
                exerciseIndex = exerciseIndex,
                completedSetId = completedSetId,
            )
            startRestTimerForExercise(exercise)
        }
    }

    private fun handleBountyAfterSetCompletion(
        afterSession: ActiveSession,
        exerciseIndex: Int,
        completedSetId: Long,
    ) {
        if (uiState.profile?.devInSessionBountiesEnabled != true) return
        val earnedCardsThisSession = uiState.bountyCards.count { it.sessionStartedAtUtc == afterSession.startedAtUtc }
        val result = evaluateBountyAfterSetCompletion(
            afterSession = afterSession,
            exerciseIndex = exerciseIndex,
            completedSetId = completedSetId,
            activeBounty = uiState.activeBounty,
            eligibleMissCount = uiState.bountyEligibleMissCount,
            earnedCardsThisSessionCount = earnedCardsThisSession,
        )
        val provisionalCard = result.earnedCard
        uiState = uiState.copy(
            activeBounty = result.activeBounty,
            revealedBountyCard = provisionalCard ?: uiState.revealedBountyCard,
            bountyEligibleMissCount = result.eligibleMissCount,
            bountyCards = provisionalCard?.let { card ->
                listOf(card) + uiState.bountyCards
            } ?: uiState.bountyCards,
            message = when {
                provisionalCard != null -> null
                result.activeBounty != null && result.activeBounty != uiState.activeBounty -> "Bounty revealed: ${result.activeBounty.title}."
                else -> uiState.message
            },
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.workoutRepository.saveActiveBounty(result.activeBounty)
            provisionalCard?.let { card ->
                val savedCard = container.workoutRepository.saveEarnedBountyCard(card)
                uiState = uiState.copy(
                    revealedBountyCard = uiState.revealedBountyCard?.let { visible ->
                        if (visible.bountyId == card.bountyId && visible.cardId == 0L) savedCard else visible
                    },
                    bountyCards = listOf(savedCard) + uiState.bountyCards.filterNot { existing ->
                        existing.cardId == 0L && existing.bountyId == card.bountyId
                    },
                )
            }
        }
    }

    fun dismissBountyCardReveal() {
        uiState = uiState.copy(revealedBountyCard = null)
    }

    private fun persistClearedActiveBounty() {
        viewModelScope.launch(Dispatchers.IO) {
            container.workoutRepository.saveActiveBounty(null)
        }
    }

    fun addSessionSet(exerciseIndex: Int) {
        val session = uiState.activeSession ?: return
        val updatedExercises = session.exercises.toMutableList()
        val exercise = updatedExercises[exerciseIndex]
        val newSetNumber = exercise.sets.size + 1
        val template = exercise.sets.lastOrNull()
        val updatedSets = exercise.sets + SessionSet(
            setNumber = newSetNumber,
            targetReps = template?.targetReps ?: "8-12",
            recommendedReps = template?.recommendedReps,
            recommendedWeight = template?.recommendedWeight.orEmpty(),
            weight = template?.weight.orEmpty(),
            reps = template?.reps.orEmpty(),
            workUnitValues = template?.workUnitValues ?: defaultWorkUnitValues(exercise.workUnits),
            recommendationSource = template?.recommendationSource ?: dev.toastlabs.toastlift.data.RecommendationSource.NONE,
            recommendationConfidence = template?.recommendationConfidence,
            completed = false,
        )
        updatedExercises[exerciseIndex] = exercise.withLoggedSets(updatedSets)
        updatedExercises[exerciseIndex] = reconcileSessionExerciseCompletionState(
            exercises = session.exercises,
            exerciseIndex = exerciseIndex,
            updatedExercise = updatedExercises[exerciseIndex],
        )
        val updatedSession = session.copy(exercises = updatedExercises)
        uiState = uiState.copy(activeSession = updatedSession)
        persistActiveSessionState(session = updatedSession)
    }

    fun deleteSessionSet(exerciseIndex: Int, setIndex: Int) {
        val session = uiState.activeSession ?: return
        val updatedExercises = session.exercises.toMutableList()
        val exercise = updatedExercises[exerciseIndex]
        val removedSet = exercise.sets.getOrNull(setIndex) ?: return
        val shouldClearActiveBounty = uiState.activeBounty?.targetSetId == removedSet.id
        val activeBountyAfterDeletion = if (shouldClearActiveBounty) null else uiState.activeBounty
        val updatedSets = exercise.sets
            .filterIndexed { index, _ -> index != setIndex }
            .mapIndexed { index, set -> set.copy(setNumber = index + 1) }
        updatedExercises[exerciseIndex] = exercise.withLoggedSets(updatedSets)
        updatedExercises[exerciseIndex] = reconcileSessionExerciseCompletionState(
            exercises = session.exercises,
            exerciseIndex = exerciseIndex,
            updatedExercise = updatedExercises[exerciseIndex],
        )
        val updatedSession = session.copy(exercises = updatedExercises)
        uiState = uiState.copy(
            activeSession = updatedSession,
            activeBounty = activeBountyAfterDeletion,
        )
        persistActiveSessionState(session = updatedSession)
        if (shouldClearActiveBounty) {
            persistClearedActiveBounty()
        }
    }

    fun removeSessionExercise(
        exerciseIndex: Int,
        pickNextAfterRemoval: Boolean = false,
        equipmentFilter: String? = null,
        bodyRegionFilterKey: String? = null,
        muscleFilterKey: String? = null,
        muscleTargetBucketKey: String? = null,
        muscleTargetSubcategoryKey: String? = null,
    ) {
        val session = uiState.activeSession ?: return
        val removedExercise = session.exercises.getOrNull(exerciseIndex) ?: return
        val shouldClearActiveBounty = uiState.activeBounty?.exerciseId == removedExercise.exerciseId
        val activeBountyAfterRemoval = if (shouldClearActiveBounty) null else uiState.activeBounty
        val updatedExercises = session.exercises.filterIndexed { index, _ -> index != exerciseIndex }
        val updatedSession = session.copy(exercises = updatedExercises)
        if (pickNextAfterRemoval) {
            val smartTargetMuscle = uiState.profile?.smartPickerTargetMuscle
            val resolvedEquipmentFilter = resolveActiveSessionEquipmentFilter(
                session = session,
                equipmentFilter = equipmentFilter,
            ) ?: equipmentFilter?.trim()?.takeIf(String::isNotEmpty)
            val resolvedBodyRegionFilter = resolveActiveSessionBodyRegionFilter(bodyRegionFilterKey)
            val resolvedMuscleFilter = resolveActiveSessionMuscleFilter(muscleFilterKey)
            val resolvedTargetBucket = resolveActiveSessionMuscleTargetBucket(muscleTargetBucketKey)
            val resolvedTargetSubcategory = resolveActiveSessionMuscleTargetSubcategory(muscleTargetSubcategoryKey)
            viewModelScope.launch(Dispatchers.IO) {
                val untouchedExerciseIds = updatedSession.exercises
                    .filter(SessionExercise::isNotStartedInActiveWorkout)
                    .filter { exercise ->
                        resolvedEquipmentFilter == null || exercise.equipment.equals(resolvedEquipmentFilter, ignoreCase = true)
                    }
                    .filter { exercise ->
                        activeSessionExerciseMatchesBodyRegion(
                            exercise = exercise,
                            bodyRegionFilterKey = resolvedBodyRegionFilter?.key,
                        )
                    }
                    .map(SessionExercise::exerciseId)
                val exerciseDetailsById = loadExerciseDetailsById(untouchedExerciseIds)
                val pickedExerciseIndex = pickNextSessionExerciseIndex(
                    session = updatedSession,
                    smartTargetMuscle = smartTargetMuscle,
                    exerciseDetailsById = exerciseDetailsById,
                    equipmentFilter = resolvedEquipmentFilter,
                    bodyRegionFilterKey = resolvedBodyRegionFilter?.key,
                    muscleFilterKey = resolvedMuscleFilter?.key,
                    muscleTargetBucketKey = resolvedTargetBucket,
                    muscleTargetSubcategoryKey = resolvedTargetSubcategory,
                )
                val pickedExercise = pickedExerciseIndex?.let(updatedSession.exercises::getOrNull)
                uiState = uiState.copy(
                    activeSession = updatedSession,
                    activeSessionExerciseIndex = pickedExerciseIndex,
                    activeBounty = activeBountyAfterRemoval,
                    message = when {
                        pickedExercise != null -> "${removedExercise.name} deleted. Next up: ${pickedExercise.name}."
                        updatedExercises.isEmpty() -> "${removedExercise.name} deleted. Add another exercise or abandon the workout."
                        else -> "${removedExercise.name} deleted from this workout."
                    },
                )
                persistActiveSessionState(session = updatedSession, selectedExerciseIndex = pickedExerciseIndex)
                if (shouldClearActiveBounty) {
                    container.workoutRepository.saveActiveBounty(null)
                }
                if (session.origin == "generated") {
                    container.workoutRepository.recordActiveSessionFeedbackSignal(
                        session = session,
                        exercise = removedExercise,
                        signalType = WorkoutFeedbackSignalType.ACTIVE_SESSION_REMOVE,
                    )
                    refreshRecommendationBiasState(removedExercise.exerciseId)
                }
            }
            return
        }
        val updatedSelection = activeSessionSelectionAfterExerciseRemoval(
            selectedExerciseIndex = uiState.activeSessionExerciseIndex,
            removedExerciseIndex = exerciseIndex,
            remainingExerciseCount = updatedExercises.size,
        )
        uiState = uiState.copy(
            activeSession = updatedSession,
            activeSessionExerciseIndex = updatedSelection,
            activeBounty = activeBountyAfterRemoval,
            message = if (updatedExercises.isEmpty()) {
                "${removedExercise.name} deleted. Add another exercise or abandon the workout."
            } else {
                "${removedExercise.name} deleted from this workout."
            },
        )
        persistActiveSessionState(session = updatedSession, selectedExerciseIndex = updatedSelection)
        if (shouldClearActiveBounty) {
            persistClearedActiveBounty()
        }
        if (session.origin == "generated") {
            viewModelScope.launch(Dispatchers.IO) {
                container.workoutRepository.recordActiveSessionFeedbackSignal(
                    session = session,
                    exercise = removedExercise,
                    signalType = WorkoutFeedbackSignalType.ACTIVE_SESSION_REMOVE,
                )
                refreshRecommendationBiasState(removedExercise.exerciseId)
            }
        }
    }

    fun logNextSessionSet(exerciseIndex: Int) {
        val session = uiState.activeSession ?: return
        val exercise = session.exercises.getOrNull(exerciseIndex) ?: return
        val completedBefore = exercise.sets.count(SessionSet::completed)
        val completedSetId = exercise.sets.firstOrNull { !it.completed }?.id
        val updatedSession = logNextSessionSetInActiveSession(session, exerciseIndex)
        uiState = uiState.copy(activeSession = updatedSession)
        persistActiveSessionState(session = updatedSession)
        val completedAfter = updatedSession.exercises.getOrNull(exerciseIndex)?.sets?.count(SessionSet::completed) ?: completedBefore
        if (completedAfter > completedBefore) {
            completedSetId?.let { setId ->
                handleBountyAfterSetCompletion(
                    afterSession = updatedSession,
                    exerciseIndex = exerciseIndex,
                    completedSetId = setId,
                )
            }
            startRestTimerForExercise(exercise)
        }
    }

    fun logAllSessionSets(exerciseIndex: Int) {
        val session = uiState.activeSession ?: return
        val exercise = session.exercises.getOrNull(exerciseIndex) ?: return
        val completedBefore = exercise.sets.count(SessionSet::completed)
        val incompleteSetIdsBefore = exercise.sets
            .filterNot(SessionSet::completed)
            .map(SessionSet::id)
            .toSet()
        val completedBountySetId = uiState.activeBounty
            ?.takeIf { bounty -> bounty.exerciseId == exercise.exerciseId }
            ?.targetSetId
            ?.takeIf(incompleteSetIdsBefore::contains)
        val updatedSession = logAllSessionSetsInActiveSession(session, exerciseIndex)
        uiState = uiState.copy(activeSession = updatedSession)
        persistActiveSessionState(session = updatedSession)
        val completedAfter = updatedSession.exercises.getOrNull(exerciseIndex)?.sets?.count(SessionSet::completed) ?: completedBefore
        if (completedAfter > completedBefore) {
            completedBountySetId?.let { setId ->
                handleBountyAfterSetCompletion(
                    afterSession = updatedSession,
                    exerciseIndex = exerciseIndex,
                    completedSetId = setId,
                )
            }
            startRestTimerForExercise(exercise)
        }
    }

    fun cancelRestTimer() {
        restTimerJob?.cancel()
        restTimerSoundJob?.cancel()
        uiState = uiState.copy(restTimer = null)
    }

    fun dismissFinishedRestTimer() {
        restTimerSoundJob?.cancel()
        uiState = uiState.copy(restTimer = null)
    }

    fun updateSetRir(exerciseIndex: Int, setId: Long, rir: Int?) {
        if (!featureConfig.global.setEffort || (rir != null && rir !in 0..5)) return
        val session = uiState.activeSession ?: return
        val updatedExercises = session.exercises.toMutableList()
        val exercise = updatedExercises.getOrNull(exerciseIndex) ?: return
        if (exercise.workUnits.isNotEmpty() || exercise.sets.none { it.id == setId && it.completed }) return
        updatedExercises[exerciseIndex] = exercise.withLoggedSets(exercise.sets.map {
            if (it.id == setId) it.copy(setRir = rir) else it
        })
        val updatedSession = session.copy(exercises = updatedExercises)
        uiState = uiState.copy(activeSession = updatedSession)
        persistActiveSessionState(session = updatedSession)
    }

    fun finishSessionExercise(exerciseIndex: Int) {
        val session = uiState.activeSession ?: return
        val exercise = session.exercises.getOrNull(exerciseIndex) ?: return
        if (exercise.sets.isEmpty() || exercise.sets.any { !it.completed }) return
        uiState = uiState.copy(activeSessionExerciseIndex = null)
        persistActiveSessionState(selectedExerciseIndex = null)
    }

    fun openCustomExerciseFlow() {
        openCustomExerciseFlow(
            destination = CustomExerciseDestination.ActiveSession,
            seedName = uiState.libraryQuery,
        )
    }

    fun openCustomExerciseForBuilder() {
        openCustomExerciseFlow(
            destination = CustomExerciseDestination.ManualBuilder,
            seedName = uiState.libraryQuery,
        )
    }

    fun openCustomExerciseForGeneratedWorkout() {
        openCustomExerciseFlow(
            destination = CustomExerciseDestination.GeneratedWorkout,
            seedName = uiState.libraryQuery,
        )
    }

    fun openCustomExerciseForTodayTemplate() {
        openCustomExerciseFlow(
            destination = CustomExerciseDestination.TodayTemplate,
            seedName = uiState.libraryQuery,
        )
    }

    fun openCustomExerciseForLibrary() {
        openCustomExerciseFlow(
            destination = CustomExerciseDestination.Library,
            seedName = uiState.libraryQuery,
        )
    }

    fun openActiveSessionAddExercise() {
        uiState = uiState.copy(
            activeSessionAddExerciseVisible = true,
            activeSessionAddExerciseMode = ActiveSessionAddExerciseMode.Choice,
            activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(),
            customExerciseDraft = null,
            customExerciseDestination = null,
            pendingAddExercisePickerSelection = null,
            librarySearchVisible = false,
            libraryQuery = "",
            libraryFilters = LibraryFilters(),
            message = null,
        )
        refreshLibrary()
    }

    fun openActiveSessionAddExerciseForFreshnessMuscle(muscleKey: String, muscleLabel: String) {
        val targetMuscle = muscleLabel.trim().takeIf { it.isNotEmpty() }
        if (targetMuscle == null) {
            openActiveSessionAddExercise()
            return
        }
        val freshnessFilters = activeSessionFreshnessLibraryFilters(
            muscleKey = muscleKey,
            muscleLabel = targetMuscle,
        )
        uiState = uiState.copy(
            activeSessionAddExerciseVisible = true,
            activeSessionAddExerciseMode = ActiveSessionAddExerciseMode.Manual,
            activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(),
            customExerciseDraft = null,
            customExerciseDestination = null,
            pendingAddExercisePickerSelection = null,
            librarySearchVisible = false,
            libraryQuery = "",
            libraryFilters = freshnessFilters,
            message = null,
        )
        refreshLibrary()
    }

    fun openActiveSessionAddExerciseForMuscleTarget(bucketKey: String?, subcategoryKey: String?) {
        val targetFilters = activeSessionMuscleTargetLibraryFilters(
            bucketKey = bucketKey,
            subcategoryKey = subcategoryKey,
        )
        if (targetFilters.muscleTargetBucketKeys.isEmpty() && targetFilters.muscleTargetSubcategoryKeys.isEmpty()) {
            openActiveSessionAddExercise()
            return
        }
        uiState = uiState.copy(
            activeSessionAddExerciseVisible = true,
            activeSessionAddExerciseMode = ActiveSessionAddExerciseMode.Manual,
            activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(),
            customExerciseDraft = null,
            customExerciseDestination = null,
            pendingAddExercisePickerSelection = null,
            librarySearchVisible = false,
            libraryQuery = "",
            libraryFilters = targetFilters,
            message = null,
        )
        refreshLibrary()
    }

    fun closeActiveSessionAddExercise() {
        customExerciseNameLookupJob?.cancel()
        uiState = uiState.copy(
            activeSessionAddExerciseVisible = false,
            activeSessionAddExerciseMode = ActiveSessionAddExerciseMode.Choice,
            activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(),
            customExerciseDraft = null,
            customExerciseDestination = null,
            pendingAddExercisePickerSelection = null,
            librarySearchVisible = false,
            libraryQuery = "",
            libraryFilters = LibraryFilters(),
        )
        refreshLibrary()
    }

    fun openManualActiveSessionExercisePicker() {
        uiState = uiState.copy(
            activeSessionAddExerciseMode = ActiveSessionAddExerciseMode.Manual,
            activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(),
            customExerciseDraft = null,
            customExerciseDestination = null,
            pendingAddExercisePickerSelection = null,
            librarySearchVisible = false,
            libraryQuery = "",
            libraryFilters = LibraryFilters(),
            message = null,
        )
        refreshLibrary()
    }

    fun openGeneratedActiveSessionExercisePicker() {
        uiState = uiState.copy(
            activeSessionAddExerciseMode = ActiveSessionAddExerciseMode.Generated,
            activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(isLoading = true),
            customExerciseDraft = null,
            customExerciseDestination = null,
            pendingAddExercisePickerSelection = null,
            message = null,
        )
        generateActiveSessionExerciseSuggestion()
    }

    fun pickAgainGeneratedActiveSessionExercise() {
        val current = uiState.activeSessionGeneratedExercise
        if (current.isLoading) return
        uiState = uiState.copy(
            activeSessionAddExerciseMode = ActiveSessionAddExerciseMode.Generated,
            activeSessionGeneratedExercise = current.copy(
                exercise = null,
                isLoading = true,
                errorMessage = null,
            ),
            message = null,
        )
        generateActiveSessionExerciseSuggestion()
    }

    private fun openCustomExerciseFlow(
        destination: CustomExerciseDestination,
        seedName: String,
    ) {
        if (!featureConfig.global.customExercises) {
            uiState = uiState.copy(message = "Custom exercises are not available in this build.")
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val draft = container.customExerciseRepository.newDraft(seedName)
            uiState = uiState.copy(
                customExerciseDraft = draft,
                customExerciseDestination = destination,
                pendingAddExercisePickerSelection = null,
                message = null,
            )
        }
    }

    fun closeCustomExerciseFlow() {
        customExerciseNameLookupJob?.cancel()
        customExerciseGenerationRequestId++
        uiState = uiState.copy(
            customExerciseDraft = null,
            customExerciseDestination = null,
        )
    }

    fun clearPendingAddExercisePickerSelection() {
        uiState = uiState.copy(pendingAddExercisePickerSelection = null)
    }

    fun updateCustomExerciseDraft(draft: CustomExerciseDraft) {
        if (uiState.customExerciseDraft?.isGenerating == true) {
            customExerciseGenerationRequestId++
        }
        uiState = uiState.copy(
            customExerciseDraft = draft.copy(
                isGenerating = false,
                errorMessage = null,
            ),
        )
    }

    fun updateCustomExerciseName(name: String) {
        val current = uiState.customExerciseDraft ?: return
        val trimmed = name.trimStart()
        if (current.isGenerating) {
            customExerciseGenerationRequestId++
        }
        uiState = uiState.copy(
            customExerciseDraft = current.copy(
                name = trimmed,
                isGenerating = false,
                generationReport = null,
                errorMessage = null,
            ),
        )
        customExerciseNameLookupJob?.cancel()
        customExerciseNameLookupJob = viewModelScope.launch(Dispatchers.IO) {
            delay(120)
            val matches = container.customExerciseRepository.loadExistingMatches(trimmed)
            val latest = uiState.customExerciseDraft ?: return@launch
            if (latest.name != trimmed) return@launch
            uiState = uiState.copy(
                customExerciseDraft = latest.copy(
                    existingMatches = matches,
                    errorMessage = null,
                ),
            )
        }
    }

    fun generateCustomExerciseDetails() {
        if (!featureConfig.aiEnabled || !featureConfig.global.customExercises) {
            val current = uiState.customExerciseDraft ?: return
            uiState = uiState.copy(
                customExerciseDraft = current.copy(errorMessage = "AI exercise generation is not available in this build."),
            )
            return
        }
        val current = uiState.customExerciseDraft ?: return
        if (current.name.isBlank()) {
            uiState = uiState.copy(customExerciseDraft = current.copy(errorMessage = "Enter an exercise name first."))
            return
        }
        val requestId = ++customExerciseGenerationRequestId
        uiState = uiState.copy(customExerciseDraft = current.copy(isGenerating = true, errorMessage = null))
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                container.customExerciseRepository.generateDetails(current)
            }.onSuccess { updated ->
                if (requestId == customExerciseGenerationRequestId) {
                    uiState = uiState.copy(customExerciseDraft = updated.copy(isGenerating = false))
                }
            }.onFailure { error ->
                if (requestId == customExerciseGenerationRequestId) {
                    uiState = uiState.copy(
                        customExerciseDraft = current.copy(
                            isGenerating = false,
                            errorMessage = error.message ?: "Could not generate exercise details.",
                        ),
                    )
                }
            }
        }
    }

    fun addExistingExerciseToActiveSession(exercise: ExerciseSummary) {
        appendExerciseToActiveSession(exercise)
        uiState = uiState.copy(
            activeSessionAddExerciseVisible = false,
            librarySearchVisible = false,
            libraryQuery = "",
            libraryFilters = LibraryFilters(),
            customExerciseDraft = null,
            message = "${exercise.name} added to the workout.",
        )
        refreshLibrary()
    }

    fun addExercisesToActiveSession(exercises: List<ExerciseSummary>) {
        if (exercises.isEmpty()) return
        val additions = exercises.distinctBy { it.id }
        appendExercisesToActiveSession(additions)
        uiState = uiState.copy(
            activeSessionAddExerciseVisible = false,
            activeSessionAddExerciseMode = ActiveSessionAddExerciseMode.Choice,
            activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(),
            librarySearchVisible = false,
            libraryQuery = "",
            libraryFilters = LibraryFilters(),
            customExerciseDraft = null,
            message = "Added ${additions.size} exercise${if (additions.size == 1) "" else "s"} to the workout.",
        )
        refreshLibrary()
    }

    fun addGeneratedExerciseToActiveSession() {
        val generatedExercise = uiState.activeSessionGeneratedExercise.exercise ?: return
        appendWorkoutExercisesToActiveSession(listOf(generatedExercise))
        uiState = uiState.copy(
            activeSessionAddExerciseVisible = false,
            activeSessionAddExerciseMode = ActiveSessionAddExerciseMode.Choice,
            activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(),
            librarySearchVisible = false,
            libraryQuery = "",
            libraryFilters = LibraryFilters(),
            customExerciseDraft = null,
            customExerciseDestination = null,
            pendingAddExercisePickerSelection = null,
            message = "${generatedExercise.name} added to the workout.",
        )
        refreshLibrary()
    }

    fun saveCustomExercise() {
        val current = uiState.customExerciseDraft ?: return
        val destination = uiState.customExerciseDestination
        uiState = uiState.copy(customExerciseDraft = current.copy(isSaving = true, errorMessage = null))
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                container.customExerciseRepository.saveCustomExercise(current)
            }.onSuccess { saved ->
                container.hostSnapshotSyncClient.enqueueUpload("custom_exercise_changed")
                if (destination == CustomExerciseDestination.Library) {
                    finishLibraryCustomExerciseSave(saved)
                } else {
                    queueExerciseForPickerSelection(saved)
                }
            }.onFailure { error ->
                uiState = uiState.copy(
                    customExerciseDraft = current.copy(
                        isSaving = false,
                        errorMessage = error.message ?: "Could not save custom exercise.",
                    ),
                )
            }
        }
    }

    private fun finishLibraryCustomExerciseSave(saved: ExerciseSummary) {
        uiState = uiState.copy(
            customExerciseDraft = null,
            customExerciseDestination = null,
            librarySearchVisible = false,
            libraryQuery = "",
            libraryFilters = LibraryFilters(),
            message = "${saved.name} added to your library.",
        )
        refreshLibrary()
    }

    fun completeSession() {
        cancelRestTimer()
        viewModelScope.launch(Dispatchers.IO) {
            val session = uiState.activeSession ?: return@launch
            if (!canFinishActiveSession(session.exercises.size)) {
                uiState = uiState.copy(message = "Add at least one exercise before finishing the workout.")
                return@launch
            }
            val skippedExercisePrompt = firstSkippedExerciseFeedbackPrompt(session)
            val splitName = uiState.profile
                ?.let { profile -> uiState.splitPrograms.firstOrNull { it.id == profile.splitProgramId }?.name }
            val profile = uiState.profile
            val activeProgram = uiState.activeProgram
            val plannedSession = uiState.nextPlannedSession
            val beforeHistory = uiState.history
            val beforeStrengthScore = uiState.historyStrengthScore
            val beforeWeeklyTargets = uiState.weeklyMuscleTargets
            val beforeProgramSessions = activeProgram?.let { container.programRepository.loadSessionsForProgram(it.id) }.orEmpty()
            val beforeTokenTrend = buildTokenBalanceTrend(profile)
            val beforeWeekCredit = if (plannedSession != null) {
                weekCreditForProgramSessions(beforeProgramSessions, plannedSession.weekNumber)
            } else {
                null
            }
            val priorHistorySetsForLedger = container.generatorRepository.loadHistoricalSetsForRecommendations()
            val receiptVariant = container.experimentRepository.loadCompletionReceiptVariant()
            val workoutId = container.workoutRepository.saveCompletedWorkout(
                session = session,
                abFlags = buildCompletionReceiptAbFlags(
                    variant = receiptVariant,
                    legacyTodayVariant = uiState.todayCompletionFeedbackVariant,
                ),
            )
            if (workoutId != null) {
                container.workoutRepository.linkEarnedBountyCardsToWorkout(session.startedAtUtc, workoutId)
                container.liveWorkoutSyncClient.onWorkoutFinished(session)
                container.hostSnapshotSyncClient.enqueueUpload("workout_finished")
            } else {
                container.liveWorkoutSyncClient.onWorkoutFinished(session)
            }
            container.workoutRepository.clearActiveSession()
            syncActiveWorkoutNotification(null)
            if (session.focusKey != null && splitName != null) {
                container.userRepository.saveNextFocus(
                    container.generatorRepository.nextFocusAfter(splitName, session.focusKey),
                )
            }
            if (activeProgram != null && plannedSession != null && workoutId != null) {
                val accounting = computeProgramCompletionAccounting(session, plannedSession)
                container.programRepository.updateSessionCompletionAccounting(
                    sessionId = plannedSession.id,
                    actualWorkoutId = workoutId,
                    completionRatio = accounting.completionRatio,
                    completionCredit = accounting.completionCredit,
                    completionTruth = accounting.truth ?: ProgramCompletionTruth.MINIMUM_DOSE,
                )
                container.programRepository.logEvent(
                    dev.toastlabs.toastlift.data.ProgramEvent(
                        programId = activeProgram.id,
                        eventType = dev.toastlabs.toastlift.data.ProgramEventType.SESSION_REALIZED,
                        payloadJson = """{"sessionId":${plannedSession.id},"workoutId":$workoutId}""",
                        createdAt = System.currentTimeMillis(),
                    ),
                )
                completeProgramIfFinished(activeProgram.id)
            }
            val currentDetail = workoutId?.let { container.workoutRepository.loadHistoryDetail(it) }
            val afterStrengthScore = container.workoutRepository.loadStrengthScoreSummary()
            val afterHistory = container.workoutRepository.loadHistory(afterStrengthScore)
            val afterHistoryWorkoutMetrics = container.workoutRepository.loadHistoryWorkoutMetrics()
            val afterBountyCards = if (profile?.devInSessionBountiesEnabled == true) {
                container.workoutRepository.loadEarnedBountyCards()
            } else {
                emptyList()
            }
            val todayReceiptRecap = buildTodayReceiptRecapState(afterHistory)
            val afterWeeklyTargets = profile?.let { loadWeeklyMuscleTargetSummary(it) }
            val afterProgramSessions = activeProgram?.let { container.programRepository.loadSessionsForProgram(it.id) }.orEmpty()
            val afterTokenTrend = buildTokenBalanceTrend(profile)
            val afterNextPlannedSession = activeProgram?.let { container.programRepository.currentPosition(it.id) }
            val afterWeekCredit = if (plannedSession != null) {
                weekCreditForProgramSessions(afterProgramSessions, plannedSession.weekNumber)
            } else {
                null
            }
            val referenceCandidate = workoutId?.let {
                selectReceiptReferenceCandidate(
                    session = session,
                    candidates = container.workoutRepository.loadRecentReceiptReferenceCandidates(it),
                )
            }
            val referenceDetail = referenceCandidate?.let { candidate ->
                container.workoutRepository.loadHistoryDetail(candidate.workoutId)
            }
            val programExerciseIds = activeProgram?.let { loadProgramExerciseIds(it.id) }.orEmpty()
            val accounting = if (activeProgram != null && plannedSession != null) {
                computeProgramCompletionAccounting(session, plannedSession)
            } else {
                null
            }
            val receiptSnapshot = if (workoutId != null && currentDetail != null) {
                val exerciseHistories = session.exercises
                    .distinctBy(SessionExercise::exerciseId)
                    .map { exercise ->
                        container.workoutRepository.loadExerciseHistory(
                            exerciseId = exercise.exerciseId,
                            fallbackName = exercise.name,
                        )
                    }
                buildCompletionReceiptSnapshot(
                    workoutId = workoutId,
                    session = session,
                    durationSeconds = currentDetail.durationSeconds,
                    totalVolume = currentDetail.totalVolume.takeIf { it > 0.0 },
                    profile = profile,
                    activeProgram = activeProgram,
                    plannedSession = plannedSession,
                    beforeHistory = beforeHistory,
                    afterHistory = afterHistory,
                    beforeStrengthScore = beforeStrengthScore,
                    afterStrengthScore = afterStrengthScore,
                    beforeWeeklyTargets = beforeWeeklyTargets,
                    afterWeeklyTargets = afterWeeklyTargets,
                    beforeTokenTrend = beforeTokenTrend,
                    afterTokenTrend = afterTokenTrend,
                    afterNextPlannedSession = afterNextPlannedSession,
                    beforeWeekCredit = beforeWeekCredit,
                    afterWeekCredit = afterWeekCredit,
                    accounting = accounting,
                    comparison = buildComparisonSnapshot(
                        session = session,
                        durationSeconds = currentDetail.durationSeconds,
                        candidate = referenceCandidate,
                        referenceDetail = referenceDetail,
                    ),
                    exerciseHistories = exerciseHistories,
                    programExerciseIds = programExerciseIds,
                    skippedExercisePrompt = skippedExercisePrompt,
                    receiptVariant = receiptVariant,
                    overloadLedger = buildCompletionReceiptOverloadLedger(
                        session = session,
                        priorHistorySets = priorHistorySetsForLedger,
                        units = profile?.units ?: "imperial",
                    ),
                )
            } else {
                null
            }
            if (workoutId != null && receiptSnapshot != null) {
                container.workoutRepository.updateCompletionReceiptSnapshot(workoutId, receiptSnapshot)
            }

            uiState = uiState.copy(
                activeSession = null,
                activeSessionExerciseDetailsById = emptyMap(),
                activeExerciseTargetRationaleById = emptyMap(),
                activeSessionExerciseIndex = null,
                activeSessionAddExerciseVisible = false,
                skippedExerciseFeedbackPrompt = null,
                customExerciseDraft = null,
                generatedWorkout = null,
                projectedMuscleInsights = emptyList(),
                projectedMovementInsights = emptyList(),
                showSfrDebrief = false,
                sfrDebriefExercises = emptyList(),
                history = afterHistory,
                historyWorkoutMetrics = afterHistoryWorkoutMetrics,
                historyStrengthScore = afterStrengthScore,
                activeBounty = null,
                bountyCards = afterBountyCards,
                bountyEligibleMissCount = 0,
                todayReceiptRecap = todayReceiptRecap,
                completionReceipt = receiptSnapshot?.let { CompletionReceiptUiState(snapshot = it) },
                message = "${session.title} logged.",
            )
            refreshAll()
            loadProgramState()
        }
    }

    fun dismissCompletionReceipt() {
        uiState = uiState.copy(completionReceipt = null)
    }

    fun openHistoryReceipt(workoutId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val detail = container.workoutRepository.loadHistoryDetail(workoutId)
            val snapshot = detail?.completionReceipt
            if (detail == null || snapshot == null) {
                uiState = uiState.copy(message = "No saved receipt for this workout.")
                return@launch
            }
            uiState = uiState.copy(
                selectedHistoryDetail = null,
                completionReceipt = CompletionReceiptUiState(
                    snapshot = snapshot,
                    isReplay = true,
                ),
            )
        }
    }

    fun shareVisibleCompletionReceipt() {
        val receipt = uiState.completionReceipt ?: return
        prepareHistoryWorkoutShare(receipt.snapshot.workoutId, HistoryShareFormat.FormattedText)
    }

    fun tagCompletionReceiptProgramFeel(exerciseId: Long, tag: SfrTag) {
        val receipt = uiState.completionReceipt ?: return
        if (receipt.isReplay) return
        submitSfrFeedback(exerciseId, tag)
        updateVisibleCompletionReceiptSnapshot { snapshot ->
            val updatedLearning = snapshot.learning?.copy(
                programFeelRows = snapshot.learning.programFeelRows.map { row ->
                    if (row.exerciseId == exerciseId) {
                        row.copy(selectedTag = tag)
                    } else {
                        row
                    }
                },
            )
            snapshot.copy(learning = updatedLearning)
        }
    }

    fun tagCompletionReceiptFriction(
        reason: dev.toastlabs.toastlift.data.CompletionFrictionReason,
        biasAwaySelected: Boolean = false,
    ) {
        val receipt = uiState.completionReceipt ?: return
        if (receipt.isReplay) return
        val frictionPrompt = receipt.snapshot.learning?.frictionPrompt ?: return
        val prompt = skippedExerciseFeedbackPromptFromReceipt(receipt.snapshot) ?: return

        viewModelScope.launch(Dispatchers.IO) {
            val signalType = if (biasAwaySelected || reason == dev.toastlabs.toastlift.data.CompletionFrictionReason.WRONG_EXERCISE) {
                WorkoutFeedbackSignalType.SKIPPED_EXERCISE_DISLIKED
            } else {
                WorkoutFeedbackSignalType.SKIPPED_EXERCISE_DISMISSED
            }
            container.workoutRepository.recordSkippedExerciseFeedback(prompt, signalType)
            if (signalType == WorkoutFeedbackSignalType.SKIPPED_EXERCISE_DISLIKED) {
                refreshRecommendationBiasState(prompt.exerciseId)
            }
            updateVisibleCompletionReceiptSnapshot { snapshot ->
                snapshot.copy(
                    learning = snapshot.learning?.copy(
                        frictionPrompt = frictionPrompt.copy(
                            selectedReason = reason,
                            biasAwaySelected = biasAwaySelected,
                        ),
                    ),
                )
            }
        }
    }

    private fun updateVisibleCompletionReceiptSnapshot(
        transform: (CompletionReceiptSnapshot) -> CompletionReceiptSnapshot,
    ) {
        val receipt = uiState.completionReceipt ?: return
        if (receipt.isReplay) return
        val updatedSnapshot = transform(receipt.snapshot)
        uiState = uiState.copy(
            completionReceipt = receipt.copy(snapshot = updatedSnapshot),
            history = uiState.history.map { entry ->
                if (entry.id == updatedSnapshot.workoutId) {
                    entry.copy(completionReceipt = updatedSnapshot)
                } else {
                    entry
                }
            },
            todayReceiptRecap = buildTodayReceiptRecapState(
                history = uiState.history.map { entry ->
                    if (entry.id == updatedSnapshot.workoutId) {
                        entry.copy(completionReceipt = updatedSnapshot)
                    } else {
                        entry
                    }
                },
            ),
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.workoutRepository.updateCompletionReceiptSnapshot(updatedSnapshot.workoutId, updatedSnapshot)
        }
    }

    private fun buildCompletionReceiptSnapshot(
        workoutId: Long,
        session: ActiveSession,
        durationSeconds: Int,
        totalVolume: Double?,
        profile: UserProfile?,
        activeProgram: TrainingProgram?,
        plannedSession: PlannedSession?,
        beforeHistory: List<HistorySummary>,
        afterHistory: List<HistorySummary>,
        beforeStrengthScore: StrengthScoreSummary?,
        afterStrengthScore: StrengthScoreSummary?,
        beforeWeeklyTargets: WeeklyMuscleTargetSummary?,
        afterWeeklyTargets: WeeklyMuscleTargetSummary?,
        beforeTokenTrend: AdherenceCurrencyTrend?,
        afterTokenTrend: AdherenceCurrencyTrend?,
        afterNextPlannedSession: PlannedSession?,
        beforeWeekCredit: Double?,
        afterWeekCredit: Double?,
        accounting: CompletionReceiptAccountingSnapshot?,
        comparison: dev.toastlabs.toastlift.data.CompletionReceiptComparisonSnapshot?,
        exerciseHistories: List<ExerciseHistoryDetail>,
        programExerciseIds: Set<Long>,
        skippedExercisePrompt: SkippedExerciseFeedbackPrompt?,
        receiptVariant: CompletionReceiptExperienceVariant,
        overloadLedger: CompletionReceiptOverloadLedgerSnapshot? = null,
    ): CompletionReceiptSnapshot {
        val completedSets = computeCompletedSetCount(session)
        val plannedSets = plannedSession?.plannedSets ?: computePlannedSetCount(session)
        val completedExercises = computeCompletedExerciseCount(session)
        val totalExercises = session.exercises.size
        val receiptAccounting = (accounting ?: computeSessionCompletionAccounting(session)).copy(
            tokenDelta = completionReceiptTokenDelta(
                beforeTokenTrend = beforeTokenTrend,
                afterTokenTrend = afterTokenTrend,
            ),
        )
        val outcomeTier = determineOutcomeTier(session, receiptAccounting)
        val achievements = buildReceiptAchievementSnapshot(
            session = session,
            workoutTitle = session.title,
            workoutStartedAtUtc = session.startedAtUtc,
            exerciseHistories = exerciseHistories,
        )
        val splitProgress = buildReceiptSplitProgressSnapshot(
            beforeWeeklyTargets = beforeWeeklyTargets,
            afterWeeklyTargets = afterWeeklyTargets,
        )
        val statsRail = buildReceiptStatsRailSnapshot(
            session = session,
            durationSeconds = durationSeconds,
            volume = totalVolume,
        )
        val evidence = CompletionReceiptEvidenceSnapshot(
            completedSets = completedSets,
            plannedSets = plannedSets,
            completedExercises = completedExercises,
            totalExercises = totalExercises,
            durationSeconds = durationSeconds,
            volume = totalVolume,
            highlights = buildEvidenceHighlights(session, comparison),
        )
        val learning = buildDefaultLearningSnapshot(
            session = session,
            programExerciseIds = programExerciseIds,
            skippedPrompt = skippedExercisePrompt,
        )
        val meaning = if (activeProgram != null && plannedSession != null) {
            buildProgramReceiptMeaningSnapshot(
                plannedSession = plannedSession,
                accounting = receiptAccounting,
                comparison = comparison,
                beforeWeekCredit = beforeWeekCredit,
                afterWeekCredit = afterWeekCredit,
                beforeWeeklyTargets = beforeWeeklyTargets,
                afterWeeklyTargets = afterWeeklyTargets,
                beforeTokenTrend = beforeTokenTrend,
                afterTokenTrend = afterTokenTrend,
            )
        } else {
            buildNonProgramReceiptMeaningSnapshot(
                session = session,
                profile = profile,
                beforeHistory = beforeHistory,
                afterHistory = afterHistory,
                accounting = receiptAccounting,
                beforeTokenTrend = beforeTokenTrend,
                afterTokenTrend = afterTokenTrend,
                beforeStrengthScore = beforeStrengthScore,
                afterStrengthScore = afterStrengthScore,
                comparison = comparison,
            )
        }
        return CompletionReceiptSnapshot(
            workoutId = workoutId,
            createdAtUtc = Instant.now().toString(),
            origin = session.origin,
            focusKey = session.focusKey,
            experiment = CompletionReceiptExperimentSnapshot(
                experimentKey = dev.toastlabs.toastlift.data.COMPLETION_RECEIPT_EXPERIMENT_KEY,
                variantKey = receiptVariant.storageKey,
                variantName = dev.toastlabs.toastlift.data.completionReceiptVariantName(receiptVariant),
            ),
            accounting = receiptAccounting,
            comparison = comparison,
            achievements = achievements,
            splitProgress = splitProgress,
            statsRail = statsRail,
            hero = CompletionReceiptHeroSnapshot(
                title = session.title,
                subtitle = "${formatMinutesCompact(durationSeconds)} • $completedSets/$plannedSets sets • ${receiptOriginLabel(session.origin)}",
                outcomeTier = outcomeTier,
                accentKey = session.title,
            ),
            evidence = evidence,
            meaning = meaning,
            bridge = buildReceiptBridgeSnapshot(
                session = session,
                activeProgram = activeProgram,
                nextPlannedSession = afterNextPlannedSession,
            ),
            learning = learning,
            overloadLedger = overloadLedger,
        )
    }

    private fun buildProgramReceiptMeaningSnapshot(
        plannedSession: PlannedSession,
        accounting: CompletionReceiptAccountingSnapshot?,
        comparison: dev.toastlabs.toastlift.data.CompletionReceiptComparisonSnapshot?,
        beforeWeekCredit: Double?,
        afterWeekCredit: Double?,
        beforeWeeklyTargets: WeeklyMuscleTargetSummary?,
        afterWeeklyTargets: WeeklyMuscleTargetSummary?,
        beforeTokenTrend: AdherenceCurrencyTrend?,
        afterTokenTrend: AdherenceCurrencyTrend?,
    ): CompletionReceiptMeaningSnapshot {
        val rows = mutableListOf<CompletionReceiptMeaningRowSnapshot>()
        val totalSessionsThisWeek = uiState.programProgress?.weekSummaries
            ?.firstOrNull { it.weekNumber == plannedSession.weekNumber }
            ?.totalSessions
            ?.coerceAtLeast(1)
            ?: 1
        if (beforeWeekCredit != null && afterWeekCredit != null) {
            rows += CompletionReceiptMeaningRowSnapshot(
                kind = CompletionReceiptMeaningKind.PROGRAM_CREDIT,
                label = "Week ${plannedSession.weekNumber} credit",
                value = "${"%.1f".format(beforeWeekCredit)} -> ${"%.1f".format(afterWeekCredit)} of ${"%.1f".format(totalSessionsThisWeek.toDouble())}",
                supportingText = programTruthSupportingText(accounting?.truth),
            )
        }
        if (beforeTokenTrend != null && afterTokenTrend != null) {
            rows += CompletionReceiptMeaningRowSnapshot(
                kind = CompletionReceiptMeaningKind.TOKEN_BALANCE,
                label = "Token balance",
                value = "${beforeTokenTrend.snapshot.displayValue} -> ${afterTokenTrend.snapshot.displayValue}",
                supportingText = afterTokenTrend.snapshot.statusLabel,
            )
        }
        if (beforeWeeklyTargets != null && afterWeeklyTargets != null) {
            rows += CompletionReceiptMeaningRowSnapshot(
                kind = CompletionReceiptMeaningKind.WEEKLY_TARGET,
                label = "Weekly target coverage",
                value = "${percentLabel(beforeWeeklyTargets.overallCompletionRatio)} -> ${percentLabel(afterWeeklyTargets.overallCompletionRatio)}",
            )
        }
        val summaryLine = when (accounting?.truth) {
            ProgramCompletionTruth.ON_PLAN -> "This session moved week ${plannedSession.weekNumber} forward."
            ProgramCompletionTruth.PARTIAL_CREDIT -> "This session partially advanced week ${plannedSession.weekNumber}."
            ProgramCompletionTruth.MINIMUM_DOSE -> "This session kept continuity without overstating program progress."
            null -> comparison?.headline ?: "This session counted."
        }
        return CompletionReceiptMeaningSnapshot(
            summaryLine = comparison?.headline ?: summaryLine,
            rows = rows.take(3),
        )
    }

    private fun buildNonProgramReceiptMeaningSnapshot(
        session: ActiveSession,
        profile: UserProfile?,
        beforeHistory: List<HistorySummary>,
        afterHistory: List<HistorySummary>,
        accounting: CompletionReceiptAccountingSnapshot?,
        beforeTokenTrend: AdherenceCurrencyTrend?,
        afterTokenTrend: AdherenceCurrencyTrend?,
        beforeStrengthScore: StrengthScoreSummary?,
        afterStrengthScore: StrengthScoreSummary?,
        comparison: dev.toastlabs.toastlift.data.CompletionReceiptComparisonSnapshot?,
    ): CompletionReceiptMeaningSnapshot {
        val weeklyTarget = profile?.weeklyFrequency ?: 3
        val beforePromise = buildWeeklyPromiseSnapshot(beforeHistory, weeklyTarget)
        val afterPromise = buildWeeklyPromiseSnapshot(afterHistory, weeklyTarget)
        val rows = mutableListOf<CompletionReceiptMeaningRowSnapshot>()
        if (session.origin == FRESHNESS_REENTRY_ORIGIN) {
            rows += CompletionReceiptMeaningRowSnapshot(
                kind = CompletionReceiptMeaningKind.STREAK,
                label = "Return streak",
                value = currentReturnStreak(afterHistory).coerceAtLeast(1).toString(),
                supportingText = "Consecutive re-entry sessions",
            )
        }
        rows += CompletionReceiptMeaningRowSnapshot(
            kind = CompletionReceiptMeaningKind.WEEKLY_PROMISE,
            label = "Weekly promise",
            value = "${beforePromise.completedSessions}/${beforePromise.targetSessions} -> ${afterPromise.completedSessions}/${afterPromise.targetSessions}",
            supportingText = "Current local week",
        )
        if (afterTokenTrend != null) {
            rows += CompletionReceiptMeaningRowSnapshot(
                kind = CompletionReceiptMeaningKind.TOKEN_BALANCE,
                label = "Token balance",
                value = "${beforeTokenTrend?.snapshot?.displayValue ?: "0"} -> ${afterTokenTrend.snapshot.displayValue}",
                supportingText = afterTokenTrend.snapshot.statusLabel,
            )
        }
        if (beforeStrengthScore != null && afterStrengthScore != null) {
            rows += CompletionReceiptMeaningRowSnapshot(
                kind = CompletionReceiptMeaningKind.STRENGTH_SCORE,
                label = "Strength score",
                value = "${beforeStrengthScore.currentScore} -> ${afterStrengthScore.currentScore}",
                supportingText = signedIntLabel(afterStrengthScore.deltaFromPrevious),
            )
        }
        rows += CompletionReceiptMeaningRowSnapshot(
            kind = CompletionReceiptMeaningKind.MILESTONE,
            label = "Lifetime workouts",
            value = "${beforeHistory.size} -> ${afterHistory.size}",
        )
        val summaryLine = when {
            session.origin == FRESHNESS_REENTRY_ORIGIN ->
                "You restarted. This was real training, not catch-up work."
            comparison != null -> comparison.headline
            accounting?.tokenDelta != null && accounting.tokenDelta > 0 ->
                "This banked ${signedIntLabel(accounting.tokenDelta)} TL and counted toward your weekly training target."
            else -> "This counted toward your weekly training target."
        }
        return CompletionReceiptMeaningSnapshot(
            summaryLine = summaryLine,
            rows = rows.take(3),
        )
    }

    private fun buildReceiptBridgeSnapshot(
        session: ActiveSession,
        activeProgram: TrainingProgram?,
        nextPlannedSession: PlannedSession?,
    ): CompletionReceiptBridgeSnapshot? {
        val suggestedNextLabel = when {
            session.origin == FRESHNESS_REENTRY_ORIGIN ->
                "Next: one ordinary session in the next 1-2 days"
            activeProgram != null && nextPlannedSession != null ->
                "Next: Week ${nextPlannedSession.weekNumber} Day ${nextPlannedSession.dayIndex + 1} • ${programFocusLabel(nextPlannedSession.focusKey)}"
            session.origin.contains("template", ignoreCase = true) ->
                "Next: repeat this template in 2-3 days"
            session.focusKey != null ->
                "Next: rotate to a different focus in the next 2-3 days"
            else -> "Next: keep the next workout small and easy to start"
        }
        val fallbackLabel = if (session.origin == FRESHNESS_REENTRY_ORIGIN) {
            "If that slips: repeat a 10-min maintenance session"
        } else {
            "If that slips: 20-min minimum dose"
        }
        return CompletionReceiptBridgeSnapshot(
            suggestedNextLabel = suggestedNextLabel,
            fallbackLabel = fallbackLabel,
        )
    }

    private fun loadProgramExerciseIds(programId: String): Set<Long> {
        return container.programRepository.loadSlotsForProgram(programId)
            .map { it.exerciseId }
            .toSet()
    }

    private fun buildTokenBalanceTrend(
        profile: UserProfile? = container.userRepository.loadProfile(),
    ): AdherenceCurrencyTrend? {
        return buildGlobalAdherenceCurrencyTrend(
            completedWorkouts = container.workoutRepository.loadCompletedWorkoutAdherenceSignals(),
            skippedSessions = container.programRepository.loadSessionsByStatus(SessionStatus.SKIPPED),
            freshnessPenalties = profile?.let(::loadFreshnessPenaltySignals).orEmpty(),
        )
    }

    private fun loadFreshnessPenaltySignals(profile: UserProfile): List<FreshnessPenaltyAdherenceSignal> {
        val rows = container.workoutRepository.loadWeeklyMuscleTargetRows(Instant.EPOCH.toString())
        if (rows.isEmpty()) return emptyList()
        val exerciseDetailsById = rows
            .map { it.exerciseId }
            .distinct()
            .mapNotNull { exerciseId ->
                container.catalogRepository.getExerciseDetail(exerciseId)?.let { detail -> exerciseId to detail }
            }
            .toMap()
        return buildTrainingFreshnessPenaltySignals(
            profile = profile,
            rows = rows,
            exerciseDetailsById = exerciseDetailsById,
            nowUtc = Instant.now(),
            zoneId = ZoneId.systemDefault(),
        )
    }

    private fun weekCreditForProgramSessions(
        sessions: List<PlannedSession>,
        weekNumber: Int,
    ): Double {
        return sessions
            .filter { it.weekNumber == weekNumber }
            .sumOf { programSession ->
                programSession.completionCredit ?: if (programSession.status == SessionStatus.COMPLETED) 1.0 else 0.0
            }
    }

    private fun loadWeeklyMuscleTargetSummary(profile: UserProfile): WeeklyMuscleTargetSummary? {
        val now = LocalDate.now()
        val zoneId = ZoneId.systemDefault()
        val historyStart = now
            .with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
            .minusWeeks(3)
            .atStartOfDay(zoneId)
            .toInstant()
            .toString()
        val weeklyTargetRows = container.workoutRepository.loadWeeklyMuscleTargetRows(historyStart)
        val exerciseDetailsById = weeklyTargetRows
            .map(WeeklyMuscleTargetWorkoutRow::exerciseId)
            .distinct()
            .mapNotNull { exerciseId ->
                container.catalogRepository.getExerciseDetail(exerciseId)?.let { detail -> exerciseId to detail }
            }
            .toMap()
        return buildWeeklyMuscleTargetSummary(
            profile = profile,
            rows = weeklyTargetRows,
            exerciseDetailsById = exerciseDetailsById,
            now = now,
            zoneId = zoneId,
        )
    }

    private fun skippedExerciseFeedbackPromptFromReceipt(
        snapshot: CompletionReceiptSnapshot,
    ): SkippedExerciseFeedbackPrompt? {
        val frictionPrompt = snapshot.learning?.frictionPrompt ?: return null
        val skippedExerciseId = frictionPrompt.skippedExerciseId ?: return null
        val skippedExerciseName = frictionPrompt.skippedExerciseName ?: return null
        return SkippedExerciseFeedbackPrompt(
            exerciseId = skippedExerciseId,
            exerciseName = skippedExerciseName,
            workoutTitle = snapshot.hero.title,
            workoutOrigin = snapshot.origin,
            workoutFocusKey = snapshot.focusKey,
            sessionStartedAtUtc = snapshot.createdAtUtc,
        )
    }

    fun openDebugSheetSurface(surface: String?) {
        if (!BuildConfig.INTERNAL_TOOLS_ENABLED) return
        when (surface?.lowercase()) {
            "sheet.exercise_detail",
            "sheet.exercise_description",
            -> openDebugExerciseDetail()
            "sheet.exercise_family" -> openDebugExerciseFamily()
            "sheet.exercise_history" -> openDebugExerciseHistory()
            "sheet.exercise_videos" -> openDebugExerciseVideos()
            "sheet.history_detail" -> openDebugHistoryDetail()
            "sheet.active_workout_details",
            "sheet.active_session_filters",
            -> ensureDebugActiveSession(selectFirstExercise = false)
            "active.workout_overview" -> ensureDebugActiveSession(
                selectFirstExercise = false,
                startUnstartedOverviewFixture = true,
            )
            "active.exercise_logging" -> ensureDebugActiveSession(selectFirstExercise = true)
            "sheet.skipped_exercise_feedback" -> openDebugSkippedExerciseFeedback()
            "sheet.sfr_debrief" -> openDebugSfrDebrief()
            "sheet.checkpoint_review" -> openDebugCheckpointReview()
            "sheet.generated_workout_swap" -> ensureDebugGeneratedWorkout()
            "sheet.manual_builder" -> ensureDebugManualBuilder()
        }
    }

    fun openDebugHistorySurface(surface: String?) {
        if (!BuildConfig.INTERNAL_TOOLS_ENABLED) return
        when (surface?.lowercase()) {
            "history.calendar" -> ensureDebugHistoryFixture()
        }
    }

    private fun ensureDebugHistoryFixture() {
        if (uiState.history.isNotEmpty()) return
        val exercises = debugCatalogExercises(limit = 4)
        fun names(offset: Int, count: Int): List<String> =
            exercises
                .drop(offset)
                .take(count)
                .ifEmpty { exercises.take(count.coerceAtLeast(1)) }
                .map(ExerciseSummary::name)

        uiState = uiState.copy(
            history = listOf(
                HistorySummary(
                    id = 9101L,
                    title = "upper push",
                    origin = "appreveal_debug",
                    completedAtUtc = "2026-07-03T11:46:00Z",
                    startedAtUtc = "2026-07-03T11:00:00Z",
                    durationSeconds = 46 * 60,
                    totalVolume = 2480.0,
                    exerciseCount = 3,
                    setCount = 9,
                    exerciseNames = names(offset = 0, count = 3),
                    focusKey = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
                    strengthScore = 584,
                    averageTimeBetweenSetCompletionsSeconds = 155,
                ),
                HistorySummary(
                    id = 9102L,
                    title = "lower strength",
                    origin = "appreveal_debug",
                    completedAtUtc = "2026-06-30T18:42:00Z",
                    startedAtUtc = "2026-06-30T18:00:00Z",
                    durationSeconds = 42 * 60,
                    totalVolume = 3120.0,
                    exerciseCount = 4,
                    setCount = 12,
                    exerciseNames = names(offset = 0, count = 4),
                    focusKey = FORMULA_A_LOWER_STRENGTH_FOCUS_KEY,
                    strengthScore = 612,
                    averageTimeBetweenSetCompletionsSeconds = 142,
                ),
                HistorySummary(
                    id = 9103L,
                    title = "upper back",
                    origin = "appreveal_debug",
                    completedAtUtc = "2026-06-30T10:32:00Z",
                    startedAtUtc = "2026-06-30T09:46:00Z",
                    durationSeconds = 46 * 60,
                    totalVolume = 5670.0,
                    exerciseCount = 4,
                    setCount = 12,
                    exerciseNames = names(offset = 0, count = 4),
                    focusKey = FORMULA_A_UPPER_PULL_STRENGTH_FOCUS_KEY,
                    strengthScore = 567,
                    averageTimeBetweenSetCompletionsSeconds = 138,
                ),
            ),
        )
    }

    private fun openDebugExerciseDetail() {
        viewModelScope.launch(Dispatchers.IO) {
            val exercise = debugCatalogExercise()
            uiState = uiState.copy(selectedExerciseDetail = container.catalogRepository.getExerciseDetail(exercise.id))
        }
    }

    private fun openDebugExerciseFamily() {
        debugCatalogExerciseOrNull()?.let(::openExerciseFamily)
    }

    private fun openDebugExerciseHistory() {
        val exercise = debugCatalogExerciseOrNull() ?: return
        uiState = uiState.copy(selectedExerciseHistory = debugExerciseHistoryDetail(exercise))
    }

    private fun openDebugExerciseVideos() {
        val exercise = debugCatalogExerciseOrNull() ?: return
        openExerciseVideos(exercise.id, exercise.name)
    }

    private fun openDebugHistoryDetail() {
        uiState = uiState.copy(selectedHistoryDetail = debugHistoryDetail())
    }

    private fun openDebugSkippedExerciseFeedback() {
        val exercise = debugCatalogExerciseOrFallback()
        uiState = uiState.copy(
            skippedExerciseFeedbackPrompt = SkippedExerciseFeedbackPrompt(
                exerciseId = exercise.id,
                exerciseName = exercise.name,
                workoutTitle = "Debug Workout",
                workoutOrigin = "debug",
                workoutFocusKey = "debug",
                sessionStartedAtUtc = Instant.now().toString(),
            ),
        )
    }

    private fun openDebugSfrDebrief() {
        val exercises = debugCatalogExercises(limit = 3)
        uiState = uiState.copy(
            showSfrDebrief = true,
            sfrDebriefExercises = exercises.map { exercise ->
                SfrDebriefExercise(
                    exerciseId = exercise.id,
                    exerciseName = exercise.name,
                )
            },
        )
    }

    private fun openDebugCheckpointReview() {
        val exercises = debugCatalogExercises(limit = 2)
        uiState = uiState.copy(
            showCheckpointReview = true,
            checkpointResult = CheckpointResult(
                action = CheckpointAction.PIVOT_EXERCISES,
                newConfidenceScore = 0.58,
                summaryText = "Debug checkpoint: adherence is good, but one slot is ready for an exercise evolution.",
                exerciseEvolutionSuggestions = exercises.take(1).map { exercise ->
                    EvolutionSuggestion(
                        slotId = 1L,
                        currentExerciseId = exercise.id,
                        currentExerciseName = exercise.name,
                        suggestedExerciseId = exercises.getOrNull(1)?.id ?: exercise.id,
                        suggestedExerciseName = exercises.getOrNull(1)?.name ?: exercise.name,
                        reason = "Debug fixture for visual review.",
                    )
                },
                pivotRequired = false,
            ),
        )
    }

    private fun ensureDebugGeneratedWorkout() {
        if (uiState.generatedWorkout != null) return
        val exercises = debugCatalogExercises(limit = 3)
        uiState = uiState.copy(
            generatedWorkout = debugWorkoutPlan(exercises),
            projectedMuscleInsights = exercises.mapIndexed { index, exercise ->
                ProjectedMuscleInsight(
                    muscle = exercise.targetMuscleGroup,
                    contribution = 3.0 - index,
                    share = (0.42 - index * 0.08).coerceAtLeast(0.12),
                    exerciseCount = 1,
                )
            },
            projectedMovementInsights = emptyList(),
        )
    }

    private fun ensureDebugManualBuilder() {
        if (uiState.manualWorkoutItems.isNotEmpty()) return
        uiState = uiState.copy(
            manualWorkoutName = "Debug Builder",
            manualWorkoutItems = debugCatalogExercises(limit = 3).map(::debugWorkoutExercise),
        )
    }

    private fun ensureDebugActiveSession(
        selectFirstExercise: Boolean,
        startUnstartedOverviewFixture: Boolean = false,
    ) {
        if (uiState.activeSession != null) {
            if (selectFirstExercise) {
                uiState = uiState.copy(activeSessionExerciseIndex = 0)
            }
            return
        }
        val exercises = if (startUnstartedOverviewFixture) {
            debugActiveOverviewCatalogExercises()
        } else {
            debugCatalogExercises(limit = 2)
        }
        val session = debugActiveSession(
            exercises = exercises,
            includeInitialCompletedSet = !startUnstartedOverviewFixture,
        )
        val debugBiasOverrides = if (startUnstartedOverviewFixture) {
            exercises.take(2).associate { it.id to RecommendationBias.MoreOften }
        } else {
            emptyMap()
        }
        uiState = uiState.copy(
            activeSession = session,
            activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(session),
            activeSessionExerciseIndex = if (selectFirstExercise) 0 else null,
            recommendationBiasByExerciseId = uiState.recommendationBiasByExerciseId + debugBiasOverrides,
        )
    }

    private fun debugActiveOverviewCatalogExercises(): List<ExerciseSummary> {
        val preferredQueries = listOf(
            "Machine Shoulder (Military) Press",
            "Leverage Decline Chest Press",
            "Single Arm Cable Reverse Grip Tricep Pushdown",
        )
        val matched = preferredQueries.mapNotNull { query ->
            val results = container.catalogRepository.searchExercises(query = query, limit = 5)
            results.firstOrNull { it.name.equals(query, ignoreCase = true) } ?: results.firstOrNull()
        }.distinctBy(ExerciseSummary::id)
        if (matched.size >= 3) return matched
        val fallback = debugCatalogExercises(limit = 3)
        return (matched + fallback).distinctBy(ExerciseSummary::id).take(3)
    }

    private fun debugActiveSession(
        exercises: List<ExerciseSummary>,
        includeInitialCompletedSet: Boolean = true,
    ): ActiveSession {
        val startedAt = Instant.now().minusSeconds(95).toString()
        val setCounts = listOf(4, 3, 4)
        val repTargets = listOf("8-12", "10-14", "13-18")
        val targetWeights = listOf("135", "185", "42.5")
        return ActiveSession(
            title = "Debug Workout",
            origin = "appreveal_debug",
            locationModeId = uiState.profile?.activeLocationModeId ?: 1L,
            startedAtUtc = startedAt,
            focusKey = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
            subtitle = if (includeInitialCompletedSet) "1/4 sets complete" else "Upper Push",
            estimatedMinutes = 45,
            sessionFormat = "Debug",
            exercises = exercises.mapIndexed { exerciseIndex, exercise ->
                val setCount = setCounts.getOrElse(exerciseIndex) { 3 }
                val targetReps = if (includeInitialCompletedSet) "8-10" else repTargets.getOrElse(exerciseIndex) { "8-12" }
                val presetWeight = if (includeInitialCompletedSet) "45" else targetWeights.getOrElse(exerciseIndex) { "65" }
                SessionExercise(
                    exerciseId = exercise.id,
                    name = exercise.name,
                    bodyRegion = exercise.bodyRegion,
                    targetMuscleGroup = exercise.targetMuscleGroup,
                    equipment = exercise.equipment,
                    restSeconds = 90,
                    sets = (1..setCount).map { setNumber ->
                        val completed = includeInitialCompletedSet && exerciseIndex == 0 && setNumber == 1
                        SessionSet(
                            setNumber = setNumber,
                            targetReps = targetReps,
                            recommendedReps = 10,
                            recommendedWeight = presetWeight,
                            reps = if (completed) "8" else "",
                            weight = if (completed || !includeInitialCompletedSet) presetWeight else "",
                            completed = completed,
                            completedAtUtc = if (completed) Instant.now().minusSeconds(20).toString() else null,
                        )
                    },
                    activitySequence = exerciseIndex + 1,
                    notes = if (includeInitialCompletedSet && exerciseIndex == 0) "Debug fixture: one completed set." else "",
                )
            },
        )
    }

    private fun debugHistoryDetail(): HistoryDetail {
        val exercises = debugCatalogExercises(limit = 2)
        val startedAt = "2026-07-03T11:00:00Z"
        return HistoryDetail(
            id = 9001L,
            title = "Debug Completed Workout",
            origin = "appreveal_debug",
            focusKey = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
            completedAtUtc = "2026-07-03T11:46:00Z",
            startedAtUtc = startedAt,
            durationSeconds = 46 * 60,
            totalVolume = 4320.0,
            exerciseCount = exercises.size,
            exercises = exercises.mapIndexed { index, exercise ->
                HistoryExerciseDetail(
                    exerciseId = exercise.id,
                    name = exercise.name,
                    targetReps = if (index == 0) "8-10" else "10-12",
                    loggedSets = if (index == 0) 4 else 3,
                    totalSets = if (index == 0) 4 else 3,
                    totalVolume = if (index == 0) 2480.0 else 1840.0,
                    bestWeight = if (index == 0) 80.0 else 55.0,
                    bestReps = if (index == 0) 10 else 12,
                    lastSetRepsInReserve = if (index == 0) 2 else 1,
                    lastSetRpe = if (index == 0) 8.0 else 8.5,
                )
            },
            averageTimeBetweenSetCompletionsSeconds = 155,
        )
    }

    private fun debugExerciseHistoryDetail(exercise: ExerciseSummary): ExerciseHistoryDetail =
        buildRepresentativeDebugExerciseHistoryDetail(exercise)

    private fun debugWorkoutPlan(exercises: List<ExerciseSummary>): WorkoutPlan =
        WorkoutPlan(
            title = "Debug Generated Workout",
            subtitle = "45 min • AppReveal fixture",
            locationModeId = uiState.profile?.activeLocationModeId ?: 1L,
            estimatedMinutes = 45,
            origin = "generated",
            focusKey = FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
            exercises = exercises.map(::debugWorkoutExercise),
            sessionFormat = "Debug",
            decisionSummary = listOf(
                "Deterministic debug workout for bottom-sheet capture.",
                "Uses local catalog exercises and does not call AI services.",
            ),
        )

    private fun debugWorkoutExercise(exercise: ExerciseSummary): WorkoutExercise =
        WorkoutExercise(
            exerciseId = exercise.id,
            name = exercise.name,
            bodyRegion = exercise.bodyRegion,
            targetMuscleGroup = exercise.targetMuscleGroup,
            equipment = exercise.equipment,
            sets = 3,
            repRange = "8-10",
            restSeconds = 90,
            rationale = "Debug fixture exercise.",
            suggestedWeight = 45.0,
            overloadStrategy = "steady_progression",
        )

    private fun debugCatalogExercise(): ExerciseSummary =
        debugCatalogExerciseOrFallback()

    private fun debugCatalogExerciseOrNull(): ExerciseSummary? =
        container.catalogRepository.searchExercises(query = "", limit = 1).firstOrNull()

    private fun debugCatalogExerciseOrFallback(): ExerciseSummary =
        debugCatalogExerciseOrNull()
            ?: ExerciseSummary(
                id = 1L,
                name = "Goblet Squat",
                difficulty = "Beginner",
                bodyRegion = "Lower Body",
                targetMuscleGroup = "Quadriceps",
                equipment = "Dumbbell",
                secondaryEquipment = null,
                mechanics = null,
                favorite = false,
            )

    private fun debugCatalogExercises(limit: Int): List<ExerciseSummary> =
        container.catalogRepository.searchExercises(query = "", limit = limit)
            .ifEmpty { listOf(debugCatalogExerciseOrFallback()) }

    private fun receiptOriginLabel(origin: String): String {
        return when {
            origin == FRESHNESS_REENTRY_ORIGIN -> "Re-entry"
            origin.contains("program", ignoreCase = true) -> "Program day"
            origin.contains("template", ignoreCase = true) -> "Template"
            origin.contains("history_reuse", ignoreCase = true) -> "History replay"
            origin.contains("manual", ignoreCase = true) -> "Manual workout"
            else -> origin.replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
    }

    private fun programTruthSupportingText(truth: ProgramCompletionTruth?): String = when (truth) {
        ProgramCompletionTruth.ON_PLAN -> "On-plan session credit."
        ProgramCompletionTruth.PARTIAL_CREDIT -> "Progress banked without overstating compliance."
        ProgramCompletionTruth.MINIMUM_DOSE -> "Continuity preserved."
        null -> ""
    }

    private fun percentLabel(ratio: Double): String {
        return "${(ratio * 100).roundToInt()}%"
    }

    private fun signedIntLabel(value: Int): String {
        return when {
            value > 0 -> "+$value"
            value < 0 -> value.toString()
            else -> "Flat"
        }
    }

    fun applyDebugReceiptLaunch(launch: CompletionReceiptDebugLaunch) {
        if (!BuildConfig.INTERNAL_TOOLS_ENABLED) return
        val fixture = buildDebugReceiptFixture(launch)
        uiState = uiState.copy(
            completionReceipt = fixture.receipt,
            todayReceiptRecap = fixture.recap,
            debugReceiptLaunch = launch,
            selectedHistoryDetail = null,
            activeSession = null,
            activeSessionExerciseDetailsById = emptyMap(),
            activeSessionExerciseIndex = null,
            skippedExerciseFeedbackPrompt = null,
            showSfrDebrief = false,
            sfrDebriefExercises = emptyList(),
            message = null,
        )
    }

    private data class DebugReceiptFixture(
        val receipt: CompletionReceiptUiState? = null,
        val recap: TodayReceiptRecapState? = null,
    )

    private fun buildDebugReceiptFixture(launch: CompletionReceiptDebugLaunch): DebugReceiptFixture {
        val scenario = launch.scenario
        return when (launch.surface.lowercase()) {
            "completion_receipt" -> {
                val snapshot = when (scenario) {
                    "program_clean_comparison" -> debugCompletionReceiptSnapshot(
                        title = "Upper Push",
                        subtitle = "46 min • 21/24 sets • Program day",
                        outcomeTier = dev.toastlabs.toastlift.data.SessionOutcomeTier.SOLID_SESSION,
                        tokenDelta = 3,
                        summaryLine = "More work closed than last time.",
                        meaningRows = listOf(
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.PROGRAM_CREDIT,
                                label = "Week 2 credit",
                                value = "2.0 -> 2.9 of 4.0",
                                supportingText = "On-plan session credit.",
                            ),
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.TOKEN_BALANCE,
                                label = "Token balance",
                                value = "+4 -> +7",
                                supportingText = "Steady",
                            ),
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.WEEKLY_TARGET,
                                label = "Weekly target coverage",
                                value = "62% -> 81%",
                            ),
                        ),
                        comparison = dev.toastlabs.toastlift.data.CompletionReceiptComparisonSnapshot(
                            reference = dev.toastlabs.toastlift.data.CompletionReceiptReferenceSnapshot(
                                workoutId = 41L,
                                type = dev.toastlabs.toastlift.data.CompletionReceiptReferenceType.SAME_PROGRAM_FOCUS,
                                label = "Upper Push",
                                completedAtUtc = "2026-03-22T18:30:00Z",
                            ),
                            headline = "More work closed than last time.",
                            rows = listOf(
                                dev.toastlabs.toastlift.data.CompletionReceiptComparisonRowSnapshot(
                                    kind = dev.toastlabs.toastlift.data.CompletionReceiptComparisonKind.COMPLETED_SETS,
                                    label = "Completed sets",
                                    currentValue = "21",
                                    previousValue = "18",
                                    deltaLabel = "+3 sets",
                                ),
                                dev.toastlabs.toastlift.data.CompletionReceiptComparisonRowSnapshot(
                                    kind = dev.toastlabs.toastlift.data.CompletionReceiptComparisonKind.TOP_SET,
                                    label = "Bench Press",
                                    currentValue = "185 x 6",
                                    previousValue = "180 x 6",
                                    deltaLabel = "+5 lb",
                                ),
                            ),
                        ),
                        bridge = CompletionReceiptBridgeSnapshot(
                            suggestedNextLabel = "Next: Week 2 Day 4 • Pull",
                            fallbackLabel = "If that slips: 20-min minimum dose",
                        ),
                    )

                    "program_partial_friction" -> debugCompletionReceiptSnapshot(
                        title = "Lower Body",
                        subtitle = "39 min • 12/24 sets • Program day",
                        outcomeTier = dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL,
                        tokenDelta = 1,
                        summaryLine = "This session partially advanced week 2.",
                        meaningRows = listOf(
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.PROGRAM_CREDIT,
                                label = "Week 2 credit",
                                value = "1.8 -> 2.3 of 4.0",
                                supportingText = "Progress banked without overstating compliance.",
                            ),
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.TOKEN_BALANCE,
                                label = "Token balance",
                                value = "+1 -> +2",
                                supportingText = "Steady",
                            ),
                        ),
                        comparison = null,
                        bridge = CompletionReceiptBridgeSnapshot(
                            suggestedNextLabel = "Next: return with a shorter lower session",
                            fallbackLabel = "If that slips: 20-min minimum dose",
                        ),
                        learning = CompletionReceiptLearningSnapshot(
                            programFeelRows = listOf(
                                dev.toastlabs.toastlift.data.CompletionReceiptProgramFeelRowSnapshot(
                                    exerciseId = 10L,
                                    exerciseName = "Leg Press",
                                    selectedTag = null,
                                ),
                            ),
                            frictionPrompt = dev.toastlabs.toastlift.data.CompletionReceiptFrictionPromptSnapshot(
                                skippedExerciseId = 22L,
                                skippedExerciseName = "Bulgarian Split Squat",
                                selectedReason = dev.toastlabs.toastlift.data.CompletionFrictionReason.TOO_LONG,
                                biasAwaySelected = true,
                            ),
                        ),
                    )

                    "generated_clean_comparison" -> debugCompletionReceiptSnapshot(
                        title = "Upper Focus Generator",
                        subtitle = "42 min • 18/18 sets • Generated workout",
                        outcomeTier = dev.toastlabs.toastlift.data.SessionOutcomeTier.CLOSED_CLEAN,
                        summaryLine = "This counted toward your weekly training target.",
                        meaningRows = listOf(
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.WEEKLY_PROMISE,
                                label = "Weekly promise",
                                value = "1/3 -> 2/3",
                                supportingText = "Current local week",
                            ),
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.MILESTONE,
                                label = "Lifetime workouts",
                                value = "19 -> 20",
                            ),
                        ),
                        comparison = dev.toastlabs.toastlift.data.CompletionReceiptComparisonSnapshot(
                            reference = dev.toastlabs.toastlift.data.CompletionReceiptReferenceSnapshot(
                                workoutId = 32L,
                                type = dev.toastlabs.toastlift.data.CompletionReceiptReferenceType.SAME_GENERATED_FOCUS,
                                label = "Upper Focus Generator",
                                completedAtUtc = "2026-03-19T17:00:00Z",
                            ),
                            headline = "Matched the work in less time.",
                            rows = listOf(
                                dev.toastlabs.toastlift.data.CompletionReceiptComparisonRowSnapshot(
                                    kind = dev.toastlabs.toastlift.data.CompletionReceiptComparisonKind.DURATION,
                                    label = "Duration",
                                    currentValue = "42 min",
                                    previousValue = "48 min",
                                    deltaLabel = "-6 mins",
                                ),
                            ),
                        ),
                        bridge = CompletionReceiptBridgeSnapshot(
                            suggestedNextLabel = "Next: rotate to a different focus in the next 2-3 days",
                            fallbackLabel = "If that slips: 20-min minimum dose",
                        ),
                    )

                    "template_replay_comparison", "history_replay" -> debugCompletionReceiptSnapshot(
                        title = "Posterior Chain Replay",
                        subtitle = "44 min • 16/18 sets • History replay",
                        outcomeTier = dev.toastlabs.toastlift.data.SessionOutcomeTier.SOLID_SESSION,
                        summaryLine = "A close match to the last comparable session.",
                        meaningRows = listOf(
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.MILESTONE,
                                label = "Lifetime workouts",
                                value = "24 -> 25",
                            ),
                        ),
                        comparison = dev.toastlabs.toastlift.data.CompletionReceiptComparisonSnapshot(
                            reference = dev.toastlabs.toastlift.data.CompletionReceiptReferenceSnapshot(
                                workoutId = 27L,
                                type = dev.toastlabs.toastlift.data.CompletionReceiptReferenceType.HISTORY_REPLAY_SOURCE,
                                label = "Posterior Chain Replay",
                                completedAtUtc = "2026-03-10T17:00:00Z",
                            ),
                            headline = "A close match to the last comparable session.",
                            rows = listOf(
                                dev.toastlabs.toastlift.data.CompletionReceiptComparisonRowSnapshot(
                                    kind = dev.toastlabs.toastlift.data.CompletionReceiptComparisonKind.COMPLETED_SETS,
                                    label = "Completed sets",
                                    currentValue = "16",
                                    previousValue = "15",
                                    deltaLabel = "+1 set",
                                ),
                            ),
                        ),
                        bridge = CompletionReceiptBridgeSnapshot(
                            suggestedNextLabel = "Next: repeat this template in 2-3 days",
                            fallbackLabel = "If that slips: 20-min minimum dose",
                        ),
                    )

                    "no_comparison_fallback" -> debugCompletionReceiptSnapshot(
                        title = "Travel Circuit",
                        subtitle = "28 min • 10/12 sets • Manual workout",
                        outcomeTier = dev.toastlabs.toastlift.data.SessionOutcomeTier.SOLID_SESSION,
                        summaryLine = "This counted toward your weekly training target.",
                        meaningRows = listOf(
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.WEEKLY_PROMISE,
                                label = "Weekly promise",
                                value = "0/3 -> 1/3",
                                supportingText = "Current local week",
                            ),
                        ),
                        comparison = null,
                        bridge = CompletionReceiptBridgeSnapshot(
                            suggestedNextLabel = "Next: keep the next workout small and easy to start",
                            fallbackLabel = "If that slips: 20-min minimum dose",
                        ),
                    )

                    "program_learning_card" -> debugCompletionReceiptSnapshot(
                        title = "Upper Pull",
                        subtitle = "41 min • 18/20 sets • Program day",
                        outcomeTier = dev.toastlabs.toastlift.data.SessionOutcomeTier.SOLID_SESSION,
                        tokenDelta = 2,
                        summaryLine = "This session moved week 3 forward.",
                        meaningRows = listOf(
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.PROGRAM_CREDIT,
                                label = "Week 3 credit",
                                value = "0.9 -> 1.8 of 4.0",
                                supportingText = "On-plan session credit.",
                            ),
                        ),
                        comparison = null,
                        bridge = CompletionReceiptBridgeSnapshot(
                            suggestedNextLabel = "Next: Week 3 Day 2 • Lower",
                            fallbackLabel = "If that slips: 20-min minimum dose",
                        ),
                        learning = CompletionReceiptLearningSnapshot(
                            programFeelRows = listOf(
                                dev.toastlabs.toastlift.data.CompletionReceiptProgramFeelRowSnapshot(
                                    exerciseId = 31L,
                                    exerciseName = "Chest-Supported Row",
                                    selectedTag = dev.toastlabs.toastlift.data.SfrTag.GREAT_STIMULUS,
                                ),
                                dev.toastlabs.toastlift.data.CompletionReceiptProgramFeelRowSnapshot(
                                    exerciseId = 32L,
                                    exerciseName = "Lat Pulldown",
                                    selectedTag = null,
                                ),
                            ),
                        ),
                    )

                    else -> debugCompletionReceiptSnapshot(
                        title = "Workout Logged",
                        subtitle = "36 min • 14/16 sets • Receipt debug",
                        outcomeTier = dev.toastlabs.toastlift.data.SessionOutcomeTier.SOLID_SESSION,
                        summaryLine = "Debug receipt fixture.",
                        meaningRows = listOf(
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.MILESTONE,
                                label = "Fixture",
                                value = scenario,
                            ),
                        ),
                        comparison = null,
                        bridge = CompletionReceiptBridgeSnapshot(
                            suggestedNextLabel = "Next: debug fixture",
                            fallbackLabel = "If that slips: 20-min minimum dose",
                        ),
                    )
                }
                DebugReceiptFixture(
                    receipt = CompletionReceiptUiState(
                        snapshot = if (scenario == "history_replay") snapshot.copy(origin = "history_reuse_exact") else snapshot,
                        isReplay = scenario == "history_replay",
                        debugSurface = launch.surface,
                        debugScenario = scenario,
                    ),
                    recap = null,
                )
            }

            "today_receipt_recap" -> {
                val recap = when (scenario) {
                    "today_recap_multi" -> TodayReceiptRecapState(
                        todayWorkoutIds = listOf(81L, 82L),
                        latestWorkoutId = 82L,
                        latestWorkoutTitle = "Lower Body",
                        latestEvidenceLine = "Completed sets: +3 sets",
                        latestMeaningLine = "This session partially advanced week 2.",
                        workoutCountToday = 2,
                        debugSurface = launch.surface,
                        debugScenario = scenario,
                    )

                    else -> TodayReceiptRecapState(
                        todayWorkoutIds = listOf(80L),
                        latestWorkoutId = 80L,
                        latestWorkoutTitle = "Upper Push",
                        latestEvidenceLine = "Bench Press: +5 lb",
                        latestMeaningLine = "This session moved week 2 forward.",
                        workoutCountToday = 1,
                        debugSurface = launch.surface,
                        debugScenario = scenario,
                    )
                }
                DebugReceiptFixture(recap = recap)
            }

            "history_receipt_replay" -> DebugReceiptFixture(
                    receipt = CompletionReceiptUiState(
                        snapshot = debugCompletionReceiptSnapshot(
                        title = "Posterior Chain Replay",
                        subtitle = "44 min • 16/18 sets • History replay",
                        outcomeTier = dev.toastlabs.toastlift.data.SessionOutcomeTier.SOLID_SESSION,
                        summaryLine = "A close match to the last comparable session.",
                        meaningRows = listOf(
                            CompletionReceiptMeaningRowSnapshot(
                                kind = CompletionReceiptMeaningKind.MILESTONE,
                                label = "Lifetime workouts",
                                value = "24 -> 25",
                            ),
                        ),
                        comparison = null,
                        bridge = CompletionReceiptBridgeSnapshot(
                            suggestedNextLabel = "Next: repeat this template in 2-3 days",
                            fallbackLabel = "If that slips: 20-min minimum dose",
                        ),
                        ),
                        isReplay = true,
                        debugSurface = launch.surface,
                        debugScenario = scenario,
                    ),
                )

            else -> DebugReceiptFixture()
        }
    }

    private fun debugCompletionReceiptSnapshot(
        title: String,
        subtitle: String,
        outcomeTier: dev.toastlabs.toastlift.data.SessionOutcomeTier,
        summaryLine: String,
        meaningRows: List<CompletionReceiptMeaningRowSnapshot>,
        comparison: dev.toastlabs.toastlift.data.CompletionReceiptComparisonSnapshot?,
        bridge: CompletionReceiptBridgeSnapshot,
        learning: CompletionReceiptLearningSnapshot? = null,
        achievements: CompletionReceiptAchievementSnapshot? = null,
        splitProgress: CompletionReceiptSplitProgressSnapshot? = null,
        statsRail: CompletionReceiptStatsRailSnapshot? = null,
        tokenDelta: Int? = null,
    ): CompletionReceiptSnapshot {
        val debugDurationSeconds = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) {
            39 * 60
        } else {
            46 * 60
        }
        val debugVolume = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) {
            5400.0
        } else {
            9400.0
        }
        return CompletionReceiptSnapshot(
            workoutId = 999L,
            createdAtUtc = "2026-03-28T12:00:00Z",
            origin = "debug",
            focusKey = "upper_push_strength",
            experiment = CompletionReceiptExperimentSnapshot(
                experimentKey = dev.toastlabs.toastlift.data.COMPLETION_RECEIPT_EXPERIMENT_KEY,
                variantKey = CompletionReceiptExperienceVariant.MULTI_LAYER_RECEIPT.storageKey,
                variantName = dev.toastlabs.toastlift.data.completionReceiptVariantName(
                    CompletionReceiptExperienceVariant.MULTI_LAYER_RECEIPT,
                ),
            ),
            accounting = CompletionReceiptAccountingSnapshot(
                completionRatio = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) 0.5 else 0.92,
                completionCredit = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) 0.5 else 1.0,
                truth = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) {
                    ProgramCompletionTruth.PARTIAL_CREDIT
                } else {
                    ProgramCompletionTruth.ON_PLAN
                },
                tokenDelta = tokenDelta,
            ),
            comparison = comparison,
            achievements = achievements ?: if (comparison != null) {
                CompletionReceiptAchievementSnapshot(
                    title = "2 PRs Broken",
                    prCount = 2,
                    chips = listOf("Bench 185 lb PR", "Chest-Supported Row Rep PR"),
                    supportingText = "New bests from this workout are now saved to history.",
                )
            } else {
                CompletionReceiptAchievementSnapshot(
                    title = "Best Set Today",
                    fallbackLabel = "Bench Press",
                    fallbackValue = "185 x 6",
                    supportingText = "No new PRs, but this was the strongest set you logged today.",
                )
            },
            splitProgress = splitProgress ?: CompletionReceiptSplitProgressSnapshot(
                overallBeforeCompletedSets = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) 11.0 else 18.5,
                overallAfterCompletedSets = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) 14.0 else 24.5,
                overallTargetSets = 30.0,
                groupRows = listOf(
                    dev.toastlabs.toastlift.data.CompletionReceiptSplitProgressRowSnapshot(
                        key = "push",
                        label = "Push Muscles",
                        beforeCompletedSets = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) 4.0 else 6.5,
                        afterCompletedSets = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) 5.5 else 10.5,
                        targetSets = 10.0,
                    ),
                    dev.toastlabs.toastlift.data.CompletionReceiptSplitProgressRowSnapshot(
                        key = "pull",
                        label = "Pull Muscles",
                        beforeCompletedSets = 6.0,
                        afterCompletedSets = 8.0,
                        targetSets = 10.0,
                    ),
                    dev.toastlabs.toastlift.data.CompletionReceiptSplitProgressRowSnapshot(
                        key = "legs",
                        label = "Legs Muscles",
                        beforeCompletedSets = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) 1.0 else 6.0,
                        afterCompletedSets = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) 3.0 else 6.0,
                        targetSets = 10.0,
                    ),
                ),
            ),
            statsRail = statsRail ?: CompletionReceiptStatsRailSnapshot(
                items = listOf(
                    CompletionReceiptStatSnapshot(
                        label = "Volume",
                        value = formatVolumeShort(debugVolume),
                        supportingText = "Completed load",
                    ),
                    CompletionReceiptStatSnapshot(
                        label = "Time",
                        value = formatMinutesCompact(debugDurationSeconds),
                        supportingText = "Elapsed",
                    ),
                    CompletionReceiptStatSnapshot(
                        label = "Sets",
                        value = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) "12" else "21",
                        supportingText = "Completed",
                    ),
                    CompletionReceiptStatSnapshot(
                        label = "Closed",
                        value = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) "3/6" else "5/6",
                        supportingText = "Exercises",
                    ),
                ),
            ),
            hero = CompletionReceiptHeroSnapshot(
                title = title,
                subtitle = subtitle,
                outcomeTier = outcomeTier,
                accentKey = title,
            ),
            evidence = CompletionReceiptEvidenceSnapshot(
                completedSets = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) 12 else 21,
                plannedSets = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) 24 else 24,
                completedExercises = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) 3 else 5,
                totalExercises = 6,
                durationSeconds = debugDurationSeconds,
                volume = debugVolume,
                highlights = listOfNotNull(
                    dev.toastlabs.toastlift.data.CompletionReceiptHighlightSnapshot(
                        kind = dev.toastlabs.toastlift.data.CompletionReceiptHighlightKind.LOAD_GAIN,
                        label = "Bench Press",
                        deltaLabel = "+5 lb",
                        detail = "Compared to last time",
                    ),
                    dev.toastlabs.toastlift.data.CompletionReceiptHighlightSnapshot(
                        kind = dev.toastlabs.toastlift.data.CompletionReceiptHighlightKind.FIRST_COMPLETION,
                        label = "Exercises closed",
                        deltaLabel = if (outcomeTier == dev.toastlabs.toastlift.data.SessionOutcomeTier.MEANINGFUL_PARTIAL) "3/6" else "5/6",
                        detail = "Most useful view of finished work",
                    ),
                ),
            ),
            meaning = CompletionReceiptMeaningSnapshot(
                summaryLine = summaryLine,
                rows = meaningRows,
            ),
            bridge = bridge,
            learning = learning,
        )
    }

    fun markSkippedExerciseAsDisliked() {
        val prompt = uiState.skippedExerciseFeedbackPrompt ?: return
        uiState = uiState.copy(
            skippedExerciseFeedbackPrompt = null,
            message = "${prompt.exerciseName} will show up less often next time.",
        )
        viewModelScope.launch(Dispatchers.IO) {
            container.workoutRepository.recordSkippedExerciseFeedback(
                prompt = prompt,
                signalType = WorkoutFeedbackSignalType.SKIPPED_EXERCISE_DISLIKED,
            )
            refreshRecommendationBiasState(prompt.exerciseId)
        }
    }

    fun dismissSkippedExerciseFeedbackPrompt() {
        val prompt = uiState.skippedExerciseFeedbackPrompt ?: return
        uiState = uiState.copy(skippedExerciseFeedbackPrompt = null)
        viewModelScope.launch(Dispatchers.IO) {
            container.workoutRepository.recordSkippedExerciseFeedback(
                prompt = prompt,
                signalType = WorkoutFeedbackSignalType.SKIPPED_EXERCISE_DISMISSED,
            )
        }
    }

    fun cancelSession() {
        val session = uiState.activeSession ?: return
        cancelRestTimer()
        viewModelScope.launch(Dispatchers.IO) {
            container.workoutRepository.saveAbandonedWorkout(session)
            container.liveWorkoutSyncClient.onWorkoutAbandoned(session)
            container.workoutRepository.clearActiveSession()
            syncActiveWorkoutNotification(null)
            refreshAll()
            uiState = uiState.copy(
                activeSession = null,
                activeSessionExerciseDetailsById = emptyMap(),
                activeSessionExerciseIndex = null,
                activeSessionAddExerciseVisible = false,
                skippedExerciseFeedbackPrompt = null,
                customExerciseDraft = null,
                message = "Workout abandoned. You can restore the latest abandoned workout from Today.",
            )
        }
    }

    fun restoreAbandonedWorkout() {
        viewModelScope.launch(Dispatchers.IO) {
            val abandoned = container.workoutRepository.loadAbandonedWorkout() ?: return@launch
            val restoredSession = ensureSessionFruitIcons(abandoned)
            container.workoutRepository.clearAbandonedWorkout()
            container.workoutRepository.saveActiveSession(restoredSession, null)
            syncActiveWorkoutNotification(restoredSession)
            refreshAll()
            val activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(restoredSession)
            uiState = uiState.copy(
                activeSession = restoredSession,
                activeSessionExerciseDetailsById = activeSessionExerciseDetailsById,
                activeSessionExerciseIndex = null,
                activeSessionAddExerciseVisible = false,
                skippedExerciseFeedbackPrompt = null,
                customExerciseDraft = null,
                message = "Restored ${restoredSession.title}.",
            )
        }
    }

    // ── Adaptive Program Engine methods ──

    fun loadProgramState() {
        viewModelScope.launch(Dispatchers.IO) {
            val program = container.programRepository.loadActiveProgram()
            if (program == null) {
                uiState = uiState.copy(
                    activeProgram = null,
                    programOverview = null,
                    programProgress = null,
                    nextPlannedSession = null,
                    recoverableSkippedSession = null,
                    nextSessionExercises = emptyList(),
                    upcomingProgramSessions = emptyList(),
                    pendingCheckpoint = null,
                )
                return@launch
            }

            val allWeeks = container.programRepository.loadWeeksForProgram(program.id)
            val allSessions = container.programRepository.loadSessionsForProgram(program.id)
            val allCheckpoints = container.programRepository.loadAllCheckpoints(program.id)
            val completedSetCountsByWorkoutId = container.workoutRepository.loadCompletedSetCountsForWorkouts(
                allSessions.mapNotNull { it.actualWorkoutId },
            )
            val workoutOccurrenceTimestampsById = container.workoutRepository.loadWorkoutOccurrenceTimestamps(
                allSessions.mapNotNull { it.actualWorkoutId },
            )
            val adherenceSignals = allSessions.map { session ->
                AdherenceSessionSignal(
                    sequenceNumber = session.sequenceNumber,
                    status = session.status,
                    plannedSets = session.plannedSets,
                    completedSetCount = session.actualWorkoutId?.let { completedSetCountsByWorkoutId[it] } ?: 0,
                    occurredAtUtc = session.actualWorkoutId?.let { workoutOccurrenceTimestampsById[it] }
                        ?: session.statusUpdatedAtUtc,
                )
            }
            val adherenceSnapshot = buildAdherenceCurrencySnapshot(
                adherenceSignals,
            )
            val upcomingSessions = allSessions
                .asSequence()
                .filter { it.status == SessionStatus.UPCOMING }
                .sortedBy { it.sequenceNumber }
                .take(UPCOMING_PROGRAM_SESSIONS_LIMIT)
                .toList()
            val nextSession = upcomingSessions.firstOrNull()
            val recoverableSkippedSession = container.programRepository.loadMostRecentSkippedSession(program.id)
            val allSessionExerciseIds = allSessions.associate { session ->
                session.id to container.programRepository.loadExercisesForSession(session.id)
            }
            val exercisesBySessionId = upcomingSessions.associate { session ->
                session.id to allSessionExerciseIds[session.id].orEmpty()
            }
            val exerciseNameById = container.catalogRepository.searchExercisesByIds(
                exercisesBySessionId.values
                    .flatten()
                    .map { it.exerciseId }
                    .distinct(),
            ).associate { it.id to it.name }
            val exercises = nextSession?.let { exercisesBySessionId[it.id] }.orEmpty()
            val pendingCheckpoints = allCheckpoints.filter { it.status == dev.toastlabs.toastlift.data.CheckpointStatus.PENDING }
            val nextCheckpoint = pendingCheckpoints.firstOrNull { it.weekNumber <= (nextSession?.weekNumber ?: Int.MAX_VALUE) }
            val progressSummary = buildProgramProgressSummary(
                program = program,
                weeks = allWeeks,
                sessions = allSessions,
                checkpoints = allCheckpoints,
                nextSession = nextSession,
            )

            val confidenceLabel = when {
                program.confidenceScore >= 0.7 -> "Stable"
                program.confidenceScore >= 0.4 -> "Adjusting"
                else -> "Needs Review"
            }
            val overview = ProgramOverview(
                title = program.title,
                weekNumber = progressSummary.currentWeekNumber,
                totalWeeks = progressSummary.totalWeeks,
                confidenceLabel = confidenceLabel,
                adherenceSnapshot = adherenceSnapshot,
                nextSessionFocus = nextSession?.let { focusDisplayName(SessionFocus.toFocusKey(it.focusKey)) },
                coachBrief = nextSession?.coachBrief ?: if (program.status == ProgramStatus.PAUSED) {
                    "Program paused. Resume when you're ready for the next session."
                } else {
                    null
                },
            )

            uiState = uiState.copy(
                activeProgram = program,
                programOverview = overview,
                programProgress = progressSummary,
                nextPlannedSession = nextSession,
                recoverableSkippedSession = recoverableSkippedSession,
                nextSessionExercises = exercises,
                upcomingProgramSessions = buildUpcomingProgramSessionSummaries(
                    sessions = upcomingSessions,
                    exercisesBySessionId = exercisesBySessionId,
                    exerciseNameById = exerciseNameById,
                ),
                pendingCheckpoint = nextCheckpoint,
            )
        }
    }

    fun showProgramSetup() {
        uiState = uiState.copy(
            showProgramSetup = true,
            programSetupDraft = syncProgramSetupDraftWithProfileDuration(
                currentDraft = uiState.programSetupDraft,
                profile = uiState.profile,
            ),
        )
    }

    fun dismissProgramSetup() {
        uiState = uiState.copy(showProgramSetup = false)
    }

    fun updateProgramSetupDraft(transform: (ProgramSetupDraft) -> ProgramSetupDraft) {
        val updatedDraft = transform(uiState.programSetupDraft)
        uiState = uiState.copy(
            programSetupDraft = updatedDraft.copy(
                sessionsPerWeek = normalizeWeeklyFrequency(updatedDraft.sessionsPerWeek),
            ),
        )
    }

    fun startProgram(draft: ProgramSetupDraft) {
        viewModelScope.launch(Dispatchers.IO) {
            val profile = container.userRepository.loadProfile()
            if (profile == null) {
                uiState = uiState.copy(message = "Complete your profile first.")
                return@launch
            }
            val sessionsPerWeek = normalizeWeeklyFrequency(draft.sessionsPerWeek)

            val locationModeId = profile.activeLocationModeId
            val availableEquipment = dev.toastlabs.toastlift.data.resolveAvailableEquipmentForGeneration(
                container.userRepository.loadEquipmentForLocation(locationModeId),
            )

            // Infer recent consistency from history
            val history = container.workoutRepository.loadHistory()
            val recentConsistency = if (history.size >= 4) {
                val recentWeeks = 4
                val recentCount = history.take(recentWeeks * sessionsPerWeek).size.toDouble()
                (recentCount / (recentWeeks * sessionsPerWeek)).coerceIn(0.0, 1.0)
            } else {
                0.5
            }

            val program = container.programEngine.generatePlan(
                profile = profile,
                goal = draft.goal,
                durationWeeks = draft.durationWeeks,
                sessionsPerWeek = sessionsPerWeek,
                splitProgramId = draft.splitProgramId,
                availableEquipment = availableEquipment,
                sessionTimeMinutes = draft.sessionTimeMinutes,
                equipmentStability = draft.equipmentStability,
                recentConsistencyPercent = recentConsistency,
            )

            uiState = uiState.copy(
                showProgramSetup = false,
                message = "Started ${program.title}.",
            )
            loadProgramState()
        }
    }

    fun realizeNextSession(readinessContext: ReadinessContext) {
        viewModelScope.launch(Dispatchers.IO) {
            val session = uiState.nextPlannedSession ?: return@launch
            val profile = container.userRepository.loadProfile() ?: return@launch
            val locationModeId = profile.activeLocationModeId
            val availableEquipment = dev.toastlabs.toastlift.data.resolveAvailableEquipmentForGeneration(
                container.userRepository.loadEquipmentForLocation(locationModeId),
            )
            val history = container.generatorRepository.loadHistoricalSetsForRecommendations()

            val workout = container.programEngine.realizeSession(
                plannedSession = session,
                readinessContext = readinessContext,
                history = history,
                profile = profile,
                availableEquipment = availableEquipment,
            )

            // Start the workout immediately using the existing active session flow
            val activeSession = buildActiveSession(workout)
            container.workoutRepository.clearAbandonedWorkout()
            container.workoutRepository.saveActiveSession(activeSession, null)
            syncActiveWorkoutNotification(activeSession)
            val activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(activeSession)

            uiState = uiState.copy(
                activeSession = activeSession,
                activeSessionExerciseDetailsById = activeSessionExerciseDetailsById,
                activeSessionExerciseIndex = null,
                activeSessionAddExerciseVisible = false,
                customExerciseDraft = null,
                message = null,
            )
        }
    }

    fun skipPlannedSession(sessionId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val program = uiState.activeProgram ?: return@launch
            container.programRepository.updateSessionStatus(sessionId, SessionStatus.SKIPPED, null)

            // Check if volume can be migrated to next session
            val nextSession = container.programRepository.currentPosition(program.id)
            if (nextSession != null) {
                val skippedSession = uiState.nextPlannedSession
                if (skippedSession != null) {
                    val extraSets = redistributedSetsForSkippedSession(skippedSession.plannedSets)
                    container.programRepository.updateSessionPlannedSets(
                        nextSession.id,
                        nextSession.plannedSets + extraSets,
                    )
                }
            }

            // Check for program inactivity (would be based on dates in production)
            val skippedCount = container.programRepository.countSessionsByStatus(program.id, SessionStatus.SKIPPED)
            if (skippedCount >= program.adaptationPolicy.triggerReviewAfterMissedSessions) {
                uiState = uiState.copy(message = "Session skipped. Consider reviewing your program.")
            } else {
                uiState = uiState.copy(message = "Session skipped. Volume redistributed to next session.")
            }
            completeProgramIfFinished(program.id)
            refreshAll()
            loadProgramState()
        }
    }

    fun unskipMostRecentSession() {
        viewModelScope.launch(Dispatchers.IO) {
            val skippedSession = uiState.recoverableSkippedSession ?: return@launch
            val currentUpcomingSession = uiState.nextPlannedSession

            if (
                currentUpcomingSession != null &&
                currentUpcomingSession.sequenceNumber > skippedSession.sequenceNumber
            ) {
                val redistributedSets = redistributedSetsForSkippedSession(skippedSession.plannedSets)
                container.programRepository.updateSessionPlannedSets(
                    currentUpcomingSession.id,
                    (currentUpcomingSession.plannedSets - redistributedSets).coerceAtLeast(1),
                )
            }

            container.programRepository.updateSessionStatus(skippedSession.id, SessionStatus.UPCOMING, null)
            uiState = uiState.copy(message = "Skipped session restored.")
            refreshAll()
            loadProgramState()
        }
    }

    fun pauseProgram() {
        viewModelScope.launch(Dispatchers.IO) {
            val program = uiState.activeProgram ?: return@launch
            if (program.status != ProgramStatus.ACTIVE) return@launch

            container.programRepository.updateProgramStatus(program.id, ProgramStatus.PAUSED)
            uiState = uiState.copy(message = "Program paused.")
            loadProgramState()
        }
    }

    fun resumeProgram() {
        viewModelScope.launch(Dispatchers.IO) {
            val program = uiState.activeProgram ?: return@launch
            if (program.status != ProgramStatus.PAUSED) return@launch

            container.programRepository.updateProgramStatus(program.id, ProgramStatus.ACTIVE)

            // Insert re-entry session at reduced volume
            val nextSession = container.programRepository.currentPosition(program.id)
            val insertBeforeSequence = nextSession?.sequenceNumber
            val fallbackSequence = insertBeforeSequence ?: (container.programRepository.maxSequenceNumber(program.id) + 1)
            val reentrySession = PlannedSession(
                programId = program.id,
                weekNumber = nextSession?.weekNumber ?: program.totalWeeks,
                dayIndex = nextSession?.dayIndex ?: 0,
                sequenceNumber = fallbackSequence,
                focusKey = nextSession?.focusKey ?: SessionFocus.FULL_BODY,
                plannedSets = ((nextSession?.plannedSets ?: 16) * 0.65).roundToInt().coerceAtLeast(6),
                timeBudgetMinutes = nextSession?.timeBudgetMinutes,
                coachBrief = "Welcome back! This session eases you in with reduced volume and load.",
            )
            val reentrySessionId = container.programRepository.insertReentrySession(reentrySession, insertBeforeSequence)
            if (nextSession != null && reentrySessionId > 0) {
                val templateExercises = container.programRepository.loadExercisesForSession(nextSession.id)
                val reentryExercises = templateExercises.map { exercise ->
                    PlannedSessionExercise(
                        plannedSessionId = reentrySessionId,
                        exerciseId = exercise.exerciseId,
                        sortOrder = exercise.sortOrder,
                        executionStyle = exercise.executionStyle,
                    )
                }
                container.programRepository.saveSessionExercises(reentryExercises)
            }

            uiState = uiState.copy(message = "Program resumed. Starting with a lighter session.")
            loadProgramState()
        }
    }

    fun endProgram(programId: String) {
        viewModelScope.launch(Dispatchers.IO) {
            container.programRepository.updateProgramStatus(programId, ProgramStatus.COMPLETED)
            uiState = uiState.copy(
                showProgramWrapUp = true,
                message = "Program completed.",
            )
            loadProgramState()
        }
    }

    fun dismissProgramWrapUp() {
        uiState = uiState.copy(showProgramWrapUp = false)
    }

    fun runPendingCheckpoint() {
        viewModelScope.launch(Dispatchers.IO) {
            val program = uiState.activeProgram ?: return@launch
            val checkpoint = uiState.pendingCheckpoint ?: return@launch
            val completedSessions = container.programRepository.loadSessionsForProgram(program.id)
                .filter { it.status == SessionStatus.COMPLETED }
            val performedWorkoutIds = container.programRepository.loadCompletedSessionIds(program.id)
            val history = container.generatorRepository.loadHistoricalSetsForRecommendations()

            val result = container.reviewEngine.runCheckpoint(
                program = program,
                checkpoint = checkpoint,
                completedSessions = completedSessions,
                performedWorkoutIds = performedWorkoutIds,
                history = history,
            )
            applyCheckpointAction(program, checkpoint, result)

            uiState = uiState.copy(
                showCheckpointReview = true,
                checkpointResult = result,
            )
            loadProgramState()
        }
    }

    fun dismissCheckpointReview() {
        val programId = uiState.activeProgram?.id
        uiState = uiState.copy(
            showCheckpointReview = false,
            checkpointResult = null,
        )
        if (programId != null) {
            viewModelScope.launch(Dispatchers.IO) {
                completeProgramIfFinished(programId)
                loadProgramState()
            }
        }
    }

    fun submitSfrFeedback(exerciseId: Long, tag: SfrTag) {
        viewModelScope.launch(Dispatchers.IO) {
            val program = uiState.activeProgram ?: return@launch
            val slots = container.programRepository.loadSlotsForProgram(program.id)
            val slot = slots.firstOrNull { it.exerciseId == exerciseId } ?: return@launch

            val currentScore = slot.sfrScore ?: 0.0
            val delta = when (tag) {
                SfrTag.GREAT_STIMULUS -> 1.0
                SfrTag.JOINT_DISCOMFORT -> -2.0
                SfrTag.NO_OPINION -> 0.0
            }
            // Running average: (old * sessions + delta) / (sessions + 1)
            // Simplified: adjust by a fraction
            val newScore = (currentScore + delta * 0.2).coerceIn(-1.0, 1.0)
            container.programRepository.updateSfrScore(slot.id, newScore)

            container.programRepository.logEvent(
                dev.toastlabs.toastlift.data.ProgramEvent(
                    programId = program.id,
                    eventType = dev.toastlabs.toastlift.data.ProgramEventType.SFR_UPDATED,
                    payloadJson = """{"exerciseId":$exerciseId,"tag":"${tag.name}","newScore":$newScore}""",
                    createdAt = System.currentTimeMillis(),
                ),
            )
        }
    }

    fun dismissSfrDebrief() {
        uiState = uiState.copy(
            showSfrDebrief = false,
            sfrDebriefExercises = emptyList(),
        )
    }

    fun acceptEvolutionSuggestion(slotId: Long, newExerciseId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            val program = uiState.activeProgram ?: return@launch
            val slot = container.programRepository.loadSlotsForProgram(program.id)
                .firstOrNull { it.id == slotId }
                ?: return@launch

            container.programRepository.updateSlotExercise(slotId, newExerciseId)
            container.programRepository.replaceUpcomingSessionExercise(
                programId = program.id,
                currentExerciseId = slot.exerciseId,
                replacementExerciseId = newExerciseId,
            )
            container.programRepository.logEvent(
                dev.toastlabs.toastlift.data.ProgramEvent(
                    programId = program.id,
                    eventType = dev.toastlabs.toastlift.data.ProgramEventType.EXERCISE_EVOLVED,
                    payloadJson = """{"slotId":$slotId,"newExerciseId":$newExerciseId,"reason":"evolution_accepted"}""",
                    createdAt = System.currentTimeMillis(),
                ),
            )
            uiState = uiState.copy(message = "Exercise evolution accepted.")
            loadProgramState()
        }
    }

    private fun applyCheckpointAction(
        program: TrainingProgram,
        checkpoint: ProgramCheckpoint,
        result: CheckpointResult,
    ) {
        val sessions = container.programRepository.loadSessionsForProgram(program.id)
        val upcomingSessions = sessions.filter { it.status == SessionStatus.UPCOMING }
        val nextUpcomingWeek = upcomingSessions.minByOrNull { it.sequenceNumber }?.weekNumber ?: return

        when (result.action) {
            CheckpointAction.CONTINUE -> Unit
            CheckpointAction.INTENSIFY -> {
                val week = container.programRepository.loadWeeksForProgram(program.id)
                    .firstOrNull { it.weekNumber == nextUpcomingWeek }
                    ?: return
                container.programRepository.updateWeekProgression(
                    programId = program.id,
                    weekNumber = nextUpcomingWeek,
                    intensityModifier = (week.intensityModifier + 0.05).coerceAtMost(1.3),
                )
            }
            CheckpointAction.TRIGGER_DELOAD -> {
                val week = container.programRepository.loadWeeksForProgram(program.id)
                    .firstOrNull { it.weekNumber == nextUpcomingWeek }
                    ?: return
                container.programRepository.updateWeekProgression(
                    programId = program.id,
                    weekNumber = nextUpcomingWeek,
                    volumeMultiplier = minOf(week.volumeMultiplier, 0.7),
                    intensityModifier = minOf(week.intensityModifier, 0.9),
                )
                upcomingSessions
                    .filter { it.weekNumber == nextUpcomingWeek }
                    .forEach { session ->
                        container.programRepository.updateSessionPlannedSets(
                            session.id,
                            (session.plannedSets * 0.7).roundToInt().coerceAtLeast(8),
                        )
                    }
            }
            CheckpointAction.REDUCE_TO_MAINTAIN -> {
                upcomingSessions.forEach { session ->
                    container.programRepository.updateSessionPlannedSets(
                        session.id,
                        (session.plannedSets * 0.6).roundToInt().coerceAtLeast(6),
                    )
                }
            }
            CheckpointAction.PIVOT_EXERCISES -> {
                result.exerciseEvolutionSuggestions.firstOrNull()?.let { suggestion ->
                    container.programRepository.logEvent(
                        dev.toastlabs.toastlift.data.ProgramEvent(
                            programId = program.id,
                            eventType = dev.toastlabs.toastlift.data.ProgramEventType.PLAN_PIVOTED,
                            payloadJson = """{"checkpointId":${checkpoint.id},"slotId":${suggestion.slotId},"suggestedExerciseId":${suggestion.suggestedExerciseId}}""",
                            createdAt = System.currentTimeMillis(),
                        ),
                    )
                }
            }
            CheckpointAction.EXTEND_BLOCK -> Unit
        }
    }

    private fun completeProgramIfFinished(programId: String) {
        val hasUpcoming = container.programRepository.currentPosition(programId) != null
        val hasPendingCheckpoint = container.programRepository.loadPendingCheckpoints(programId).isNotEmpty()
        if (hasUpcoming || hasPendingCheckpoint) return

        container.programRepository.updateProgramStatus(programId, ProgramStatus.COMPLETED)
        uiState = uiState.copy(
            showProgramWrapUp = true,
            message = "Program completed.",
        )
    }

    fun updateReadiness(transform: (ReadinessContext) -> ReadinessContext) {
        uiState = uiState.copy(programReadiness = transform(uiState.programReadiness))
    }

    private fun focusDisplayName(focus: String): String = programFocusLabel(SessionFocus.fromFocusKey(focus))

    fun openHistoryWorkout(workoutId: Long) {
        exerciseTemplates.checkCompletedWorkoutTemplateSource(null)
        viewModelScope.launch(Dispatchers.IO) {
            val detail = container.workoutRepository.loadHistoryDetail(workoutId) ?: return@launch
            uiState = uiState.copy(selectedHistoryDetail = detail)
            exerciseTemplates.checkCompletedWorkoutTemplateSource(detail.id)
        }
    }

    fun closeHistoryWorkout() {
        exerciseTemplates.checkCompletedWorkoutTemplateSource(null)
        uiState = uiState.copy(selectedHistoryDetail = null)
    }

    fun openSaveCompletedWorkoutToTemplate(workoutId: Long) {
        exerciseTemplates.openSaveFromCompletedWorkout(
            workoutId = workoutId,
            splitPrograms = uiState.splitPrograms,
            onError = { text -> uiState = uiState.copy(message = text) },
        )
    }

    fun notifyTemplateMessage(text: String) {
        uiState = uiState.copy(message = text)
    }

    fun deleteHistoryWorkout(workoutId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            container.workoutRepository.deleteHistoryWorkout(workoutId)
            refreshAll()
            uiState = uiState.copy(
                selectedHistoryDetail = uiState.selectedHistoryDetail?.takeUnless { it.id == workoutId },
                message = "Workout deleted from history.",
            )
        }
    }

    fun reuseHistoryWorkout(workoutId: Long, mode: HistoryReuseMode) {
        if (exerciseTemplates.enabled) exerciseTemplates.switch(false)
        viewModelScope.launch(Dispatchers.IO) {
            val reusableWorkout = container.workoutRepository.loadHistoryWorkoutForReuse(workoutId)
            if (reusableWorkout == null) {
                uiState = uiState.copy(message = "Could not reuse that workout.")
                return@launch
            }
            val profile = container.userRepository.loadProfile()
            val history = container.generatorRepository.loadHistoricalSetsForRecommendations()
            val locationModeId = profile?.activeLocationModeId ?: reusableWorkout.locationModeId
            val exercises = when (mode) {
                HistoryReuseMode.ExactCopy -> reusableWorkout.exercises
                HistoryReuseMode.RefreshPrescription -> reusableWorkout.exercises.map { exercise ->
                    refreshWorkoutExerciseForMyPlan(
                        exercise = exercise,
                        profile = profile,
                        history = history,
                        intensityCategory = reusableWorkout.resolvedIntensityCategory(),
                    )
                }
            }
            val workoutTitle = historyReusePlanTitle(reusableWorkout.title, mode)
            val generatedWorkout = reusableWorkout.copy(
                title = workoutTitle,
                subtitle = historyReusePlanSubtitle(mode),
                locationModeId = locationModeId,
                origin = historyReusePlanOrigin(mode),
                exercises = exercises,
            )
            val projectedAnalytics = projectedAnalyticsFor(generatedWorkout)
            uiState = uiState.copy(
                generatedWorkout = generatedWorkout,
                projectedMuscleInsights = projectedAnalytics.muscles,
                projectedMovementInsights = projectedAnalytics.movements,
                selectedHistoryDetail = null,
                selectedTab = MainTab.Generate,
                message = historyReuseConfirmationMessage(workoutTitle, mode),
            )
        }
    }

    fun dismissMessage() {
        uiState = uiState.copy(message = null)
    }

    private fun persistActiveSessionState(
        session: ActiveSession? = uiState.activeSession,
        selectedExerciseIndex: Int? = uiState.activeSessionExerciseIndex,
    ) {
        syncActiveWorkoutNotification(session)
        viewModelScope.launch(Dispatchers.IO) {
            if (session == null) {
                container.workoutRepository.clearActiveSession()
            } else {
                container.workoutRepository.saveActiveSession(session, selectedExerciseIndex)
            }
        }
    }

    private fun syncActiveWorkoutNotification(session: ActiveSession?) {
        if (session == null) {
            container.workoutNotificationNotifier.cancelActiveWorkout()
        } else {
            container.workoutNotificationNotifier.showActiveWorkout(session.title)
            container.liveWorkoutSyncClient.onSessionUpdated(session)
        }
    }

    private fun startRestTimerForExercise(exercise: SessionExercise) {
        val durationSeconds = exercise.restSeconds.coerceAtLeast(1)
        val now = System.currentTimeMillis()
        val timer = RestTimerUiState(
            exerciseId = exercise.exerciseId,
            exerciseName = exercise.name,
            durationSeconds = durationSeconds,
            startedAtEpochMillis = now,
            endsAtEpochMillis = now + durationSeconds * 1000L,
        )
        restTimerJob?.cancel()
        restTimerSoundJob?.cancel()
        uiState = uiState.copy(restTimer = timer)
        restTimerJob = viewModelScope.launch {
            delay((timer.endsAtEpochMillis - System.currentTimeMillis()).coerceAtLeast(0L))
            finishRestTimer(timer)
        }
    }

    private suspend fun finishRestTimer(timer: RestTimerUiState) {
        val current = uiState.restTimer ?: return
        if (current.startedAtEpochMillis != timer.startedAtEpochMillis || current.exerciseId != timer.exerciseId) {
            return
        }
        val now = System.currentTimeMillis()
        val finishedTimer = current.copy(
            status = RestTimerStatus.Finished,
            autoDismissAtEpochMillis = now + REST_TIMER_DONE_AUTO_DISMISS_MS,
        )
        uiState = uiState.copy(restTimer = finishedTimer)
        if (uiState.profile?.devRestTimerSoundDisabled != true) {
            restTimerSoundJob = viewModelScope.launch {
                container.restTimerNotifier.playCompletionBeeps()
            }
        }
        delay(REST_TIMER_DONE_AUTO_DISMISS_MS)
        val pending = uiState.restTimer
        if (
            pending?.startedAtEpochMillis == finishedTimer.startedAtEpochMillis &&
            pending.status == RestTimerStatus.Finished
        ) {
            uiState = uiState.copy(restTimer = null)
        }
    }

    private fun generateActiveSessionExerciseSuggestion() {
        viewModelScope.launch(Dispatchers.IO) {
            val session = uiState.activeSession
            if (session == null) {
                uiState = uiState.copy(
                    activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(
                        errorMessage = "Start a workout before asking for a generated exercise.",
                    ),
                )
                return@launch
            }
            val profile = container.userRepository.loadProfile()
            if (profile == null) {
                uiState = uiState.copy(
                    activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(
                        errorMessage = "Finish onboarding before generating an exercise.",
                    ),
                )
                return@launch
            }
            val splitProgram = uiState.splitPrograms.firstOrNull { it.id == profile.splitProgramId }
                ?: uiState.splitPrograms.firstOrNull()
            if (splitProgram == null) {
                uiState = uiState.copy(
                    activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(
                        errorMessage = "Could not load your split program.",
                    ),
                )
                return@launch
            }
            val requestContext = workoutGenerationRequestContext(session)
            val excludedExerciseIds = generatedActiveSessionExerciseExclusionIds(
                session = session,
                generatedState = uiState.activeSessionGeneratedExercise,
            )
            val generatedWorkout = runCatching {
                container.generatorRepository.generateWorkout(
                    profile = profile.copy(activeLocationModeId = session.locationModeId),
                    splitProgram = splitProgram,
                    locationModes = uiState.locationModes,
                    previousExerciseIds = excludedExerciseIds,
                    variationSeed = System.currentTimeMillis(),
                    requestedFocus = requestContext.requestedFocus,
                )
            }.getOrElse { error ->
                uiState = uiState.copy(
                    activeSessionGeneratedExercise = ActiveSessionGeneratedExerciseState(
                        errorMessage = error.message ?: "Could not generate an exercise right now.",
                    ),
                )
                return@launch
            }
            val suggestedExercise = generatedAdditionalSessionExercise(
                workout = generatedWorkout,
                excludedExerciseIds = excludedExerciseIds,
            )
            val currentGeneratedState = uiState.activeSessionGeneratedExercise
            uiState = uiState.copy(
                activeSessionGeneratedExercise = if (suggestedExercise != null) {
                    currentGeneratedState.copy(
                        exercise = suggestedExercise,
                        isLoading = false,
                        errorMessage = null,
                        seenExerciseIds = currentGeneratedState.seenExerciseIds + suggestedExercise.exerciseId,
                    )
                } else {
                    currentGeneratedState.copy(
                        exercise = null,
                        isLoading = false,
                        errorMessage = "No matching exercise was generated for this workout.",
                    )
                },
            )
        }
    }

    private fun appendExerciseToActiveSession(exercise: ExerciseSummary) {
        appendExercisesToActiveSession(listOf(exercise))
    }

    fun useExistingExerciseFromCustomFlow(exercise: ExerciseSummary) {
        if (uiState.customExerciseDestination == CustomExerciseDestination.Library) {
            uiState = uiState.copy(
                customExerciseDraft = null,
                customExerciseDestination = null,
                message = "${exercise.name} is already in your library.",
            )
            return
        }
        queueExerciseForPickerSelection(exercise)
    }

    private fun queueExerciseForPickerSelection(exercise: ExerciseSummary) {
        uiState = uiState.copy(
            customExerciseDraft = null,
            customExerciseDestination = null,
            pendingAddExercisePickerSelection = exercise,
            message = "${exercise.name} ready to add.",
        )
        refreshLibrary()
    }

    private fun appendExercisesToActiveSession(exercises: List<ExerciseSummary>) {
        if (exercises.isEmpty()) return
        val goal = uiState.profile?.goal ?: uiState.onboardingDraft.goal
        appendWorkoutExercisesToActiveSession(
            exercises = exercises.map { exercise ->
                exercise.toWorkoutExercise(
                    goal = goal,
                    rationale = if (exercise.id >= 9_000_000_000_000_000L) {
                        "Custom exercise created during the active workout."
                    } else {
                        "Added manually from the exercise library."
                    },
                )
            },
        )
    }

    private fun appendWorkoutExercisesToActiveSession(exercises: List<WorkoutExercise>) {
        if (exercises.isEmpty()) return
        val session = uiState.activeSession ?: return
        val sessionIntensity = session.resolvedIntensityCategory()
        viewModelScope.launch(Dispatchers.IO) {
            val profile = uiState.profile
            val history = container.generatorRepository.loadHistoricalSetsForRecommendations()
            val additions = exercises.map { exercise ->
                buildSessionExercise(exercise, profile, history, intensityCategory = sessionIntensity)
            }
            val updatedSession = ensureSessionFruitIcons(
                session.copy(exercises = session.exercises + additions),
            )
            val activeSessionExerciseDetailsById = loadActiveSessionExerciseDetails(updatedSession)
            uiState = uiState.copy(
                activeSession = updatedSession,
                activeSessionExerciseDetailsById = activeSessionExerciseDetailsById,
                activeSessionExerciseIndex = null,
            )
            persistActiveSessionState(session = updatedSession, selectedExerciseIndex = null)
            if (session.origin == "generated") {
                additions.forEach { addedExercise ->
                    container.workoutRepository.recordActiveSessionFeedbackSignal(
                        session = session,
                        exercise = addedExercise,
                        signalType = WorkoutFeedbackSignalType.ACTIVE_SESSION_MANUAL_ADD,
                    )
                }
                refreshRecommendationBiasState()
            }
        }
    }

    private fun locationName(locationModeId: Long): String =
        uiState.locationModes.firstOrNull { it.id == locationModeId }?.displayName ?: "location"

    private fun ExerciseSummary.toWorkoutExercise(
        goal: String,
        rationale: String,
    ): WorkoutExercise {
        val repRange = when (goal) {
            "Strength" -> "4-6"
            "Hypertrophy" -> "8-12"
            "Conditioning" -> "12-20"
            else -> "6-10"
        }
        return WorkoutExercise(
            exerciseId = id,
            name = name,
            bodyRegion = bodyRegion,
            targetMuscleGroup = targetMuscleGroup,
            equipment = equipment,
            sets = 3,
            repRange = repRange,
            restSeconds = 75,
            rationale = rationale,
        )
    }

    private fun WorkoutPlan.withExercises(
        exercises: List<WorkoutExercise>,
        fallbackMinutes: Int?,
    ): WorkoutPlan {
        val updatedMinutes = when {
            exercises.isEmpty() -> 0
            this.exercises.isEmpty() -> fallbackMinutes ?: estimatedMinutes
            else -> ((estimatedMinutes.toDouble() / this.exercises.size) * exercises.size)
                .roundToInt()
                .coerceAtLeast(5)
        }
        return copy(
            exercises = exercises,
            estimatedMinutes = updatedMinutes,
        )
    }

    // Resolve the same history and similarity recommendations as Start, then freeze only this session.
    private fun finalizeTemplatePreview(workout: WorkoutPlan, profile: UserProfile): WorkoutPlan {
        val history = container.generatorRepository.loadHistoricalSetsForRecommendations()
        return workout.copy(exercises = workout.exercises.map { exercise ->
            if (exercise.startingSets.isNotEmpty()) return@map exercise
            val target = prescribeExercise(exercise, profile, history, workout.resolvedIntensityCategory())
            exercise.copy(
                repRange = target.repRange,
                suggestedWeight = target.recommendedWeight,
                startingSets = generatedSessionSetNumbers(exercise.sets).map { number ->
                    WorkoutExerciseSetDraft(
                        setNumber = number,
                        targetReps = target.repRange,
                        recommendedReps = target.recommendedRepCount,
                        recommendedWeight = target.recommendedWeight,
                        recommendationSource = target.source,
                        recommendationConfidence = target.confidence,
                    )
                },
            )
        })
    }

    private fun buildActiveSession(workout: WorkoutPlan): ActiveSession {
        val profile = container.userRepository.loadProfile()
        val history = container.generatorRepository.loadHistoricalSetsForRecommendations()
        val sessionIntensity = workout.resolvedIntensityCategory()
        return ensureSessionFruitIcons(
            ActiveSession(
                title = workout.title,
                origin = workout.origin,
                locationModeId = workout.locationModeId,
                startedAtUtc = Instant.now().toString(),
                focusKey = workout.focusKey,
                intensityCategory = sessionIntensity,
                subtitle = workout.subtitle,
                estimatedMinutes = workout.estimatedMinutes,
                sessionFormat = workout.sessionFormat,
                exercises = workout.exercises.map { exercise ->
                    buildSessionExercise(exercise, profile, history, intensityCategory = sessionIntensity)
                },
            ),
        )
    }

    private fun buildSessionExercise(
        exercise: WorkoutExercise,
        profile: UserProfile?,
        history: List<dev.toastlabs.toastlift.data.HistoricalExerciseSet>,
        intensityCategory: ExerciseIntensityCategory = ExerciseIntensityCategory.STANDARD,
    ): SessionExercise {
        val workUnits = container.catalogRepository.loadExerciseWorkUnits(exercise.exerciseId)
        if (exercise.startingSets.isNotEmpty()) {
            return SessionExercise(
                exerciseId = exercise.exerciseId,
                name = exercise.name,
                bodyRegion = exercise.bodyRegion,
                targetMuscleGroup = exercise.targetMuscleGroup,
                equipment = exercise.equipment,
                restSeconds = exercise.restSeconds,
                workUnits = workUnits,
                intensityCategory = intensityCategory,
                sets = exercise.startingSets
                    .sortedBy(WorkoutExerciseSetDraft::setNumber)
                    .map { draft -> sessionSetFromHistoryReuseDraft(draft, exercise.repRange) },
            )
        }
        val prescription = prescribeExercise(
            exercise = exercise,
            profile = profile,
            history = history,
            intensityCategory = intensityCategory,
        )
        return SessionExercise(
            exerciseId = exercise.exerciseId,
            name = exercise.name,
            bodyRegion = exercise.bodyRegion,
            targetMuscleGroup = exercise.targetMuscleGroup,
            equipment = exercise.equipment,
            restSeconds = exercise.restSeconds,
            workUnits = workUnits,
            intensityCategory = intensityCategory,
            sets = generatedSessionSetNumbers(exercise.sets).map { setNo ->
                val initialWeight = dev.toastlabs.toastlift.data.formatRecommendedWeight(prescription.recommendedWeight)
                SessionSet(
                    setNumber = setNo,
                    targetReps = if (workUnits.isEmpty()) prescription.repRange else "",
                    recommendedReps = prescription.recommendedRepCount.takeIf { workUnits.isEmpty() },
                    recommendedWeight = initialWeight.takeIf { workUnits.isEmpty() }.orEmpty(),
                    reps = initialSessionRepsValue(
                        targetReps = prescription.repRange,
                        recommendedReps = prescription.recommendedRepCount,
                    ).takeIf { workUnits.isEmpty() }.orEmpty(),
                    weight = initialWeight.takeIf { workUnits.isEmpty() }.orEmpty(),
                    workUnitValues = defaultWorkUnitValues(workUnits),
                    recommendationSource = prescription.source,
                    recommendationConfidence = prescription.confidence,
                )
            },
        )
    }

    private fun refreshWorkoutExerciseForMyPlan(
        exercise: WorkoutExercise,
        profile: UserProfile?,
        history: List<dev.toastlabs.toastlift.data.HistoricalExerciseSet>,
        intensityCategory: ExerciseIntensityCategory = ExerciseIntensityCategory.STANDARD,
    ): WorkoutExercise {
        val baseExercise = exercise.copy(
            startingSets = emptyList(),
            suggestedWeight = null,
        )
        val prescription = prescribeExercise(
            exercise = baseExercise,
            profile = profile,
            history = history,
            intensityCategory = intensityCategory,
        )
        return baseExercise.copy(
            sets = prescription.setCount,
            repRange = prescription.repRange,
            suggestedWeight = prescription.recommendedWeight,
            rationale = "Refreshed from workout history using the current prescription path.",
        )
    }

    private fun prescribeExercise(
        exercise: WorkoutExercise,
        profile: UserProfile?,
        history: List<dev.toastlabs.toastlift.data.HistoricalExerciseSet>,
        intensityCategory: ExerciseIntensityCategory = ExerciseIntensityCategory.STANDARD,
    ): dev.toastlabs.toastlift.data.ExercisePrescription {
        val detail = container.catalogRepository.getExerciseDetail(exercise.exerciseId)
        return exercisePrescriptionEngine.prescribe(
            dev.toastlabs.toastlift.data.ExercisePrescriptionRequest(
                workoutExercise = exercise,
                exerciseDetail = detail,
                profile = profile,
                history = history,
                plannedLoadTarget = exercise.suggestedWeight,
                plannedSetCount = exercise.sets,
                intensityCategory = intensityCategory,
            ),
        )
    }

    private fun initialSessionRepsValue(targetReps: String, recommendedReps: Int?): String {
        return recommendedReps?.toString()
            ?: targetReps.substringBefore('-').trim().ifBlank { targetReps.trim() }
    }

    private fun formatSessionWeightValue(weight: Double): String {
        return if (weight % 1.0 == 0.0) {
            weight.roundToInt().toString()
        } else {
            "%.1f".format(weight)
        }
    }

    private fun refreshRecommendationBiasState(exerciseId: Long? = null) {
        val refreshedBiases = container.catalogRepository.loadRecommendationBiases()
        val selectedDetail = uiState.selectedExerciseDetail
        uiState = uiState.copy(
            recommendationBiasByExerciseId = refreshedBiases,
            selectedExerciseDetail = when {
                selectedDetail == null -> null
                exerciseId == null || selectedDetail.summary.id == exerciseId -> {
                    container.catalogRepository.getExerciseDetail(selectedDetail.summary.id)
                }
                else -> selectedDetail
            },
        )
    }
}

class ToastLiftViewModelFactory(
    private val container: AppContainer,
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ToastLiftViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ToastLiftViewModel(container) as T
        }
        error("Unknown ViewModel class: ${modelClass.name}")
    }
}

internal fun defaultExerciseHistoryIntensityFilter(
    exerciseId: Long,
    activeSession: ActiveSession?,
): ExerciseIntensityFilter {
    val liveExercise = activeSession?.exercises?.firstOrNull { it.exerciseId == exerciseId }
        ?: return ExerciseIntensityFilter.ALL
    return liveExercise.intensityCategory.toHistoryFilter()
}


internal fun represcribeActiveSessionForIntensityCategory(
    session: ActiveSession,
    previousCategory: ExerciseIntensityCategory,
    targetCategory: ExerciseIntensityCategory,
    profile: UserProfile?,
    history: List<dev.toastlabs.toastlift.data.HistoricalExerciseSet>,
    detailLookup: (Long) -> ExerciseDetail?,
    prescriptionEngine: dev.toastlabs.toastlift.data.ExercisePrescriptionEngine = dev.toastlabs.toastlift.data.ExercisePrescriptionEngine(),
): ActiveSession {
    if (previousCategory == targetCategory) {
        return session.withIntensityCategory(targetCategory)
    }
    val updatedExercises = session.exercises.map { exercise ->
        if (exercise.workUnits.isNotEmpty() || exercise.sets.isEmpty() || exercise.sets.all { it.completed }) {
            return@map exercise.copy(intensityCategory = targetCategory)
        }
        val baseRepRange = exercise.sets.firstOrNull { !it.completed }?.targetReps
            ?.takeIf { it.isNotBlank() }
            ?: exercise.sets.firstOrNull()?.targetReps.orEmpty()
        val shiftedRepRange = shiftRepRangeBetweenIntensities(
            repRange = baseRepRange,
            from = previousCategory,
            to = targetCategory,
        )
        val shiftedRestSeconds = shiftRestBetweenIntensities(
            restSeconds = exercise.restSeconds,
            from = previousCategory,
            to = targetCategory,
        )
        val workoutExercise = WorkoutExercise(
            exerciseId = exercise.exerciseId,
            name = exercise.name,
            bodyRegion = exercise.bodyRegion,
            targetMuscleGroup = exercise.targetMuscleGroup,
            equipment = exercise.equipment,
            sets = exercise.sets.size,
            repRange = shiftedRepRange,
            restSeconds = shiftedRestSeconds,
            rationale = "",
            suggestedWeight = null,
            overloadStrategy = null,
        )
        val prescription = prescriptionEngine.prescribe(
            dev.toastlabs.toastlift.data.ExercisePrescriptionRequest(
                workoutExercise = workoutExercise,
                exerciseDetail = detailLookup(exercise.exerciseId),
                profile = profile,
                history = history,
                plannedLoadTarget = null,
                plannedSetCount = exercise.sets.size,
                intensityCategory = targetCategory,
            ),
        )
        val newRecommendedWeight = dev.toastlabs.toastlift.data.formatRecommendedWeight(prescription.recommendedWeight)
        val newInitialReps = prescription.recommendedRepCount?.toString()
            ?: prescription.repRange.substringBefore('-').trim().ifBlank { prescription.repRange.trim() }

        exercise.copy(
            intensityCategory = targetCategory,
            restSeconds = shiftedRestSeconds,
            sets = exercise.sets.map { set ->
                if (set.completed) {
                    set
                } else {
                    val weightUnmodified = set.weight.isBlank() || set.weight.trim() == set.recommendedWeight.trim()
                    val previousDefaultReps = set.recommendedReps?.toString()
                        ?: set.targetReps.substringBefore('-').trim()
                    val repsUnmodified = set.reps.isBlank() || set.reps.trim() == previousDefaultReps
                    set.copy(
                        targetReps = prescription.repRange,
                        recommendedReps = prescription.recommendedRepCount,
                        recommendedWeight = newRecommendedWeight,
                        weight = if (weightUnmodified) newRecommendedWeight else set.weight,
                        reps = if (repsUnmodified) newInitialReps else set.reps,
                        recommendationSource = prescription.source,
                        recommendationConfidence = prescription.confidence,
                    )
                }
            },
        )
    }
    return session.copy(
        intensityCategory = targetCategory,
        exercises = updatedExercises,
    )
}

internal fun shiftRepRangeBetweenIntensities(
    repRange: String,
    from: ExerciseIntensityCategory,
    to: ExerciseIntensityCategory,
): String {
    val start = repRange.substringBefore('-').trim().toIntOrNull() ?: return repRange
    val end = repRange.substringAfter('-', missingDelimiterValue = repRange).trim().toIntOrNull() ?: start
    val offset = intensityRepOffset(to) - intensityRepOffset(from)
    if (offset == 0) return repRange
    val newStart = (minOf(start, end) + offset).coerceAtLeast(3)
    val newEnd = (maxOf(start, end) + offset).coerceAtLeast(newStart)
    return if (newStart == newEnd) "$newStart" else "$newStart-$newEnd"
}

private fun intensityRepOffset(category: ExerciseIntensityCategory): Int = when (category) {
    ExerciseIntensityCategory.HEAVY -> -2
    ExerciseIntensityCategory.STANDARD -> 0
    ExerciseIntensityCategory.HIGH_REPS -> 2
}

internal fun shiftRestBetweenIntensities(
    restSeconds: Int,
    from: ExerciseIntensityCategory,
    to: ExerciseIntensityCategory,
): Int {
    if (restSeconds <= 0 || from == to) return restSeconds
    val multiplier = intensityRestMultiplier(to) / intensityRestMultiplier(from)
    val scaled = (restSeconds * multiplier / 5.0).roundToInt() * 5
    return scaled.coerceIn(30, 240)
}

private fun intensityRestMultiplier(category: ExerciseIntensityCategory): Double = when (category) {
    ExerciseIntensityCategory.HEAVY -> 1.2
    ExerciseIntensityCategory.STANDARD -> 1.0
    ExerciseIntensityCategory.HIGH_REPS -> 0.85
}
