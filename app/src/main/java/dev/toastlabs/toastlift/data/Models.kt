package dev.toastlabs.toastlift.data

import java.time.Duration
import java.time.Instant
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.roundToInt

private val sessionSetIdGenerator = AtomicLong(1L)

fun nextSessionSetId(): Long = sessionSetIdGenerator.getAndIncrement()

internal fun parseWorkoutOccurrenceAtUtc(startedAtUtc: String, completedAtUtc: String): Instant? =
    runCatching { Instant.parse(startedAtUtc) }.getOrNull()
        ?: runCatching { Instant.parse(completedAtUtc) }.getOrNull()

internal fun resolveWorkoutOccurrenceAtUtc(startedAtUtc: String, completedAtUtc: String): String =
    parseWorkoutOccurrenceAtUtc(startedAtUtc, completedAtUtc)?.toString() ?: completedAtUtc

internal const val RECOMMENDATION_BIAS_THRESHOLD = 0.5

enum class RecommendationBias(val scoreDelta: Double) {
    LessOften(-1.0),
    Neutral(0.0),
    MoreOften(1.0),
    ;

    val filterLabel: String
        get() = when (this) {
            MoreOften -> "Upgraded in preference"
            LessOften -> "Downgraded in preference"
            Neutral -> "Neutral"
        }

    companion object {
        val filterableEntries: List<RecommendationBias> = listOf(MoreOften, LessOften)

        fun fromScoreDelta(value: Double?): RecommendationBias {
            return when {
                value == null -> Neutral
                value <= -RECOMMENDATION_BIAS_THRESHOLD -> LessOften
                value >= RECOMMENDATION_BIAS_THRESHOLD -> MoreOften
                else -> Neutral
            }
        }
    }
}

enum class RecommendationSource {
    DIRECT_HISTORY,
    SIMILAR_EXERCISE_HISTORY,
    COLD_START_HEURISTIC,
    BODYWEIGHT,
    GENERATED_PLAN,
    NONE,
}

enum class HistoryReuseMode {
    ExactCopy,
    RefreshPrescription,
}

enum class WorkoutFeedbackSignalType(
    val storageValue: String,
    val recommendationDelta: Double,
) {
    GENERATED_PLAN_MANUAL_ADD("generated_plan_manual_add", 1.0),
    GENERATED_PLAN_REMOVE("generated_plan_remove", 0.0),
    ACTIVE_SESSION_MANUAL_ADD("active_session_manual_add", 1.0),
    ACTIVE_SESSION_REMOVE("active_session_remove", 0.0),
    SKIPPED_EXERCISE_DISLIKED("skipped_exercise_disliked", -1.0),
    SKIPPED_EXERCISE_DISMISSED("skipped_exercise_dismissed", 0.0),
    ;
}

data class SkippedExerciseFeedbackPrompt(
    val exerciseId: Long,
    val exerciseName: String,
    val workoutTitle: String,
    val workoutOrigin: String,
    val workoutFocusKey: String?,
    val sessionStartedAtUtc: String,
)

data class ExerciseSummary(
    val id: Long,
    val name: String,
    val difficulty: String,
    val bodyRegion: String,
    val targetMuscleGroup: String,
    val equipment: String,
    val secondaryEquipment: String?,
    val mechanics: String?,
    val favorite: Boolean,
    val hidden: Boolean = false,
    val banned: Boolean = false,
    val preferenceScoreDelta: Double = 0.0,
    val recommendationBias: RecommendationBias = RecommendationBias.Neutral,
    val loggedSessionCount: Int = 0,
)

data class LibraryFilters(
    val equipment: Set<String> = emptySet(),
    val equipmentLocation: LibraryEquipmentLocation? = null,
    val equipmentLocationEquipment: Set<String> = emptySet(),
    val targetMuscles: Set<String> = emptySet(),
    val primeMovers: Set<String> = emptySet(),
    val freshnessMuscleKeys: Set<String> = emptySet(),
    val muscleTargetBucketKeys: Set<String> = emptySet(),
    val muscleTargetSubcategoryKeys: Set<String> = emptySet(),
    val recommendationBiases: Set<RecommendationBias> = emptySet(),
    val hasLoggedHistoryOnly: Boolean = false,
    val favoritesOnly: Boolean = false,
) {
    fun activeCount(): Int =
        equipment.size +
            (if (equipmentLocation != null) 1 else 0) +
            targetMuscles.size +
            primeMovers.size +
            freshnessMuscleKeys.size +
            muscleTargetBucketKeys.size +
            muscleTargetSubcategoryKeys.size +
            recommendationBiases.size +
            (if (hasLoggedHistoryOnly) 1 else 0) +
            (if (favoritesOnly) 1 else 0)
}

enum class LibraryEquipmentLocation(val displayName: String) {
    Home("Home"),
    Gym("Gym"),
}

data class FilterOptionCount(
    val label: String,
    val count: Int,
)

data class RecommendationBiasFilterOptionCount(
    val bias: RecommendationBias,
    val count: Int,
)

data class LibraryFacets(
    val equipment: List<FilterOptionCount> = emptyList(),
    val targetMuscles: List<FilterOptionCount> = emptyList(),
    val primeMovers: List<FilterOptionCount> = emptyList(),
    val recommendationBiases: List<RecommendationBiasFilterOptionCount> = emptyList(),
    val loggedHistoryCount: Int = 0,
)

data class LibrarySearchPayload(
    val results: List<ExerciseSummary>,
    val facets: LibraryFacets,
)

data class ExerciseDetail(
    val summary: ExerciseSummary,
    val notes: String?,
    val primeMover: String?,
    val secondaryMuscle: String?,
    val tertiaryMuscle: String?,
    val posture: String,
    val laterality: String,
    val classification: String,
    val movementPatterns: List<String>,
    val planesOfMotion: List<String>,
    val demoUrl: String?,
    val explanationUrl: String?,
    val canonicalDescription: String? = null,
    val generatedDescription: UserGeneratedExerciseDescription? = null,
    val synonyms: List<String>,
    val defaultVideoLinks: List<ExerciseVideoLink> = emptyList(),
    val userVideoLinks: List<ExerciseVideoLink> = emptyList(),
) {
    val description: String?
        get() = generatedDescription?.description ?: canonicalDescription
}

data class UserGeneratedExerciseDescription(
    val description: String,
    val generationModel: String?,
    val generationPromptVersion: String?,
    val createdAtUtc: String,
    val updatedAtUtc: String,
)

data class TrainingSplitProgram(
    val id: Long,
    val name: String,
    val description: String,
)

data class LocationMode(
    val id: Long,
    val name: String,
    val displayName: String,
)

enum class ThemePreference(val storageValue: String) {
    Dark("dark"),
    Light("light"),
    System("system");

    companion object {
        fun fromStorageValue(value: String?): ThemePreference {
            return entries.firstOrNull { it.storageValue.equals(value, ignoreCase = true) } ?: Dark
        }
    }
}

enum class SmartPickerMuscleBodyFilter(val storageValue: String) {
    ALL("all"),
    UPPER("upper"),
    LOWER("lower"),
    CORE("core");

    companion object {
        fun fromStorageValue(value: String?): SmartPickerMuscleBodyFilter {
            return entries.firstOrNull { it.storageValue.equals(value, ignoreCase = true) } ?: ALL
        }
    }
}

data class SmartPickerMuscleTargetOption(
    val name: String,
    val exerciseCount: Int,
    val upperBodyExerciseCount: Int,
    val lowerBodyExerciseCount: Int,
    val coreExerciseCount: Int,
) {
    fun matches(filter: SmartPickerMuscleBodyFilter): Boolean {
        return when (filter) {
            SmartPickerMuscleBodyFilter.ALL -> true
            SmartPickerMuscleBodyFilter.UPPER ->
                upperBodyExerciseCount > 0 || (upperBodyExerciseCount == 0 && lowerBodyExerciseCount == 0 && coreExerciseCount == 0 && !looksLowerBody() && !looksCore())
            SmartPickerMuscleBodyFilter.LOWER ->
                lowerBodyExerciseCount > 0 || (upperBodyExerciseCount == 0 && lowerBodyExerciseCount == 0 && coreExerciseCount == 0 && looksLowerBody())
            SmartPickerMuscleBodyFilter.CORE ->
                coreExerciseCount > 0 || (upperBodyExerciseCount == 0 && lowerBodyExerciseCount == 0 && coreExerciseCount == 0 && looksCore())
        }
    }

    private fun looksLowerBody(): Boolean {
        val normalized = name.lowercase()
        return normalized.contains("quad") ||
            normalized.contains("glute") ||
            normalized.contains("hamstring") ||
            normalized.contains("calf") ||
            normalized.contains("adductor") ||
            normalized.contains("abductor") ||
            normalized.contains("femoris") ||
            normalized.contains("vastus")
    }

    private fun looksCore(): Boolean {
        val normalized = name.lowercase()
        return normalized.contains("abdom") ||
            normalized.contains("oblique") ||
            normalized.contains("transverse abdominis") ||
            normalized.contains("rectus abdominis") ||
            normalized.contains("serratus") ||
            normalized.contains("core")
    }
}

const val MIN_WORKOUT_DURATION_MINUTES = 15
const val MAX_WORKOUT_DURATION_MINUTES = 300
const val MIN_WEEKLY_FREQUENCY = 1
const val MAX_WEEKLY_FREQUENCY = 7
const val MIN_TRAINING_FRESHNESS_THRESHOLD_DAYS = 2
const val MAX_TRAINING_FRESHNESS_THRESHOLD_DAYS = 7
const val DEFAULT_TRAINING_FRESHNESS_THRESHOLD_DAYS = 3
const val MIN_TRAINING_FRESHNESS_BUCKET_EXERCISES = 1
const val MAX_TRAINING_FRESHNESS_BUCKET_EXERCISES = 6
const val DEFAULT_TRAINING_FRESHNESS_BUCKET_EXERCISES = 2
const val FORMULA_A_SPLIT_PROGRAM_ID = 6L
const val FORMULA_A_SPLIT_PROGRAM_NAME = "6-Day PPL Intensity"
const val FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY = "upper_push_strength"
const val FORMULA_A_LOWER_HIGH_REPS_FOCUS_KEY = "lower_high_reps"
const val FORMULA_A_UPPER_PULL_STRENGTH_FOCUS_KEY = "upper_pull_strength"
const val FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY = "upper_push_high_reps"
const val FORMULA_A_LOWER_STRENGTH_FOCUS_KEY = "lower_strength"
const val FORMULA_A_UPPER_PULL_HIGH_REPS_FOCUS_KEY = "upper_pull_high_reps"
const val FORMULA_B_SPLIT_PROGRAM_ID = 7L
const val FORMULA_B_SPLIT_PROGRAM_NAME = "6-Day Glutes/Chest/Delts Intensity"
const val FORMULA_B_GLUTES_HAMSTRINGS_STRENGTH_FOCUS_KEY = "glutes_hamstrings_strength"
const val FORMULA_B_UPPER_CHEST_HIGH_REPS_FOCUS_KEY = "upper_chest_high_reps"
const val FORMULA_B_REAR_SIDE_DELTS_STRENGTH_FOCUS_KEY = "rear_side_delts_strength"
const val FORMULA_B_GLUTES_HAMSTRINGS_HIGH_REPS_FOCUS_KEY = "glutes_hamstrings_high_reps"
const val FORMULA_B_UPPER_CHEST_STRENGTH_FOCUS_KEY = "upper_chest_strength"
const val FORMULA_B_REAR_SIDE_DELTS_HIGH_REPS_FOCUS_KEY = "rear_side_delts_high_reps"
const val FORMULA_B_GLUTES_HAMSTRINGS_DAY_FOCUS_KEY = "glutes_hamstrings_day"
const val FORMULA_B_UPPER_CHEST_DAY_FOCUS_KEY = "upper_chest_day"
const val FORMULA_B_REAR_SIDE_DELTS_DAY_FOCUS_KEY = "rear_side_delts_day"

fun isValidWorkoutDurationMinutes(durationMinutes: Int): Boolean {
    return durationMinutes in MIN_WORKOUT_DURATION_MINUTES..MAX_WORKOUT_DURATION_MINUTES
}

fun normalizeWorkoutDurationMinutes(durationMinutes: Int): Int {
    return durationMinutes.coerceIn(MIN_WORKOUT_DURATION_MINUTES, MAX_WORKOUT_DURATION_MINUTES)
}

fun isValidWeeklyFrequency(frequency: Int): Boolean {
    return frequency in MIN_WEEKLY_FREQUENCY..MAX_WEEKLY_FREQUENCY
}

fun normalizeWeeklyFrequency(frequency: Int): Int {
    return frequency.coerceIn(MIN_WEEKLY_FREQUENCY, MAX_WEEKLY_FREQUENCY)
}

fun normalizeTrainingFreshnessThresholdDays(days: Int): Int {
    return days.coerceIn(MIN_TRAINING_FRESHNESS_THRESHOLD_DAYS, MAX_TRAINING_FRESHNESS_THRESHOLD_DAYS)
}

fun normalizeTrainingFreshnessBucketExercises(exercises: Int): Int {
    return exercises.coerceIn(MIN_TRAINING_FRESHNESS_BUCKET_EXERCISES, MAX_TRAINING_FRESHNESS_BUCKET_EXERCISES)
}

data class UserProfile(
    val goal: String,
    val experience: String,
    val durationMinutes: Int,
    val weeklyFrequency: Int,
    val splitProgramId: Long,
    val units: String,
    val activeLocationModeId: Long,
    val workoutStyle: String,
    val themePreference: ThemePreference,
    val smartPickerBodyFilter: SmartPickerMuscleBodyFilter = SmartPickerMuscleBodyFilter.ALL,
    val smartPickerTargetMuscle: String? = null,
    val gymMachineCableBiasEnabled: Boolean = true,
    val historyWorkoutAbFlagsVisible: Boolean = false,
    val devPickNextExerciseEnabled: Boolean = false,
    val devFruitExerciseIconsEnabled: Boolean = false,
    val devExerciseDetailPersonalNoteVisible: Boolean = true,
    val devExerciseDetailLearnedPreferenceVisible: Boolean = true,
    val devRestTimerSoundDisabled: Boolean = false,
    val trainingFreshnessThresholdDays: Int = DEFAULT_TRAINING_FRESHNESS_THRESHOLD_DAYS,
    val trainingFreshnessMinimumBucketExercises: Int = DEFAULT_TRAINING_FRESHNESS_BUCKET_EXERCISES,
    val devSessionSetSwipeCompleteEnabled: Boolean = true,
    val devInSessionBountiesEnabled: Boolean = false,
    val customExerciseAiModelId: String = DEFAULT_CUSTOM_EXERCISE_AI_MODEL_ID,
)

data class WorkoutExercise(
    val exerciseId: Long,
    val name: String,
    val bodyRegion: String,
    val targetMuscleGroup: String,
    val equipment: String,
    val sets: Int,
    val repRange: String,
    val restSeconds: Int,
    val rationale: String,
    val suggestedWeight: Double? = null,
    val overloadStrategy: String? = null,
    val decisionTrace: List<String> = emptyList(),
    val startingSets: List<WorkoutExerciseSetDraft> = emptyList(),
)

data class WorkUnitDefinition(
    val key: String,
    val label: String,
    val valueType: String,
    val unitLabel: String?,
    val defaultValue: String?,
    val minValue: Double?,
    val maxValue: Double?,
    val stepValue: Double?,
    val isPrimary: Boolean,
    val isRequired: Boolean,
    val tracksEffort: Boolean,
)

data class WorkoutExerciseSetDraft(
    val setNumber: Int,
    val targetReps: String,
    val recommendedReps: Int? = null,
    val recommendedWeight: Double? = null,
    val reps: Int? = null,
    val weight: Double? = null,
    val workUnitValues: Map<String, String> = emptyMap(),
    val recommendationSource: RecommendationSource = RecommendationSource.NONE,
    val recommendationConfidence: Double? = null,
)

data class ExercisePrescription(
    val repRange: String,
    val recommendedRepCount: Int?,
    val recommendedWeight: Double?,
    val setCount: Int,
    val source: RecommendationSource,
    val confidence: Double,
    val rationale: List<String> = emptyList(),
)

data class WorkoutMuscleInsight(
    val muscle: String,
    val weeklyStimulus: Double,
    val readinessScore: Double,
    val priorityScore: Double,
    val volumeStatus: String,
)

data class WorkoutMovementInsight(
    val kind: String,
    val label: String,
    val currentExposure: Double,
    val needScore: Double,
)

data class WorkoutPlan(
    val title: String,
    val subtitle: String,
    val locationModeId: Long,
    val estimatedMinutes: Int,
    val origin: String,
    val focusKey: String? = null,
    val intensityCategory: ExerciseIntensityCategory? = null,
    val exercises: List<WorkoutExercise>,
    val sessionFormat: String? = null,
    val muscleInsights: List<WorkoutMuscleInsight> = emptyList(),
    val movementInsights: List<WorkoutMovementInsight> = emptyList(),
    val decisionSummary: List<String> = emptyList(),
)

fun WorkoutPlan.resolvedIntensityCategory(): ExerciseIntensityCategory =
    intensityCategory ?: exerciseIntensityCategoryForFocusKey(focusKey)

data class TemplateSummary(
    val id: Long,
    val name: String,
    val exerciseCount: Int,
)

data class EditableTemplate(
    val id: Long,
    val name: String,
    val origin: String,
    val exercises: List<WorkoutExercise>,
)

data class HistorySummary(
    val id: Long,
    val title: String,
    val origin: String = "",
    val completedAtUtc: String,
    val startedAtUtc: String = completedAtUtc,
    val durationSeconds: Int,
    val totalVolume: Double,
    val exerciseCount: Int,
    val setCount: Int = 0,
    val exerciseNames: List<String>,
    val focusKey: String? = null,
    val completionReceipt: CompletionReceiptSnapshot? = null,
    val strengthScore: Int? = null,
    val averageTimeBetweenSetCompletionsSeconds: Int? = null,
) {
    val workoutOccurredAtUtc: String
        get() = resolveWorkoutOccurrenceAtUtc(startedAtUtc, completedAtUtc)
}

data class HistoryWorkoutMetric(
    val id: Long,
    val completedAtUtc: String,
    val startedAtUtc: String = completedAtUtc,
    val durationSeconds: Int,
    val totalVolume: Double,
    val exerciseCount: Int,
    val setCount: Int,
)

data class HistoryExerciseDetail(
    val exerciseId: Long,
    val name: String,
    val targetReps: String,
    val loggedSets: Int,
    val totalSets: Int,
    val totalVolume: Double,
    val bestWeight: Double,
    val bestReps: Int,
    val lastSetRepsInReserve: Int?,
    val lastSetRpe: Double?,
)

data class WorkoutAbFlagSnapshot(
    val experimentKey: String,
    val flagName: String,
    val flagDescription: String,
    val variantKey: String,
    val variantName: String,
    val enabledStatus: String,
)

data class CompletedWorkoutAbFlags(
    val completionFeedbackFlag: WorkoutAbFlagSnapshot? = null,
    val receiptExperienceFlag: WorkoutAbFlagSnapshot? = null,
)

data class HistoryDetail(
    val id: Long,
    val title: String,
    val origin: String,
    val focusKey: String? = null,
    val completedAtUtc: String,
    val startedAtUtc: String = completedAtUtc,
    val durationSeconds: Int,
    val totalVolume: Double,
    val exerciseCount: Int,
    val exercises: List<HistoryExerciseDetail>,
    val abFlags: CompletedWorkoutAbFlags? = null,
    val completionReceipt: CompletionReceiptSnapshot? = null,
    val averageTimeBetweenSetCompletionsSeconds: Int? = null,
)

enum class SessionOutcomeTier {
    CLOSED_CLEAN,
    SOLID_SESSION,
    MEANINGFUL_PARTIAL,
    SHOWED_UP,
}

enum class ProgramCompletionTruth {
    ON_PLAN,
    PARTIAL_CREDIT,
    MINIMUM_DOSE,
}

enum class CompletionReceiptHighlightKind {
    PR,
    REP_GAIN,
    LOAD_GAIN,
    FIRST_COMPLETION,
    CONSISTENCY,
}

enum class CompletionReceiptMeaningKind {
    PROGRAM_CREDIT,
    TOKEN_BALANCE,
    WEEKLY_TARGET,
    WEEKLY_PROMISE,
    STREAK,
    STRENGTH_SCORE,
    MILESTONE,
    CHECKPOINT,
}

enum class CompletionReceiptReferenceType {
    SAME_PROGRAM_FOCUS,
    SAME_TEMPLATE,
    SAME_GENERATED_FOCUS,
    SAME_ORIGIN_FALLBACK,
    HISTORY_REPLAY_SOURCE,
}

enum class CompletionReceiptComparisonKind {
    COMPLETION_CREDIT,
    COMPLETED_SETS,
    DURATION,
    TOP_SET,
    STRENGTH_SCORE,
}

enum class CompletionFrictionReason {
    TOO_LONG,
    WRONG_EXERCISE,
    ENERGY_CRASHED,
    ALL_GOOD,
}

data class CompletionReceiptSnapshot(
    val version: Int = 2,
    val workoutId: Long,
    val createdAtUtc: String,
    val origin: String,
    val focusKey: String? = null,
    val experiment: CompletionReceiptExperimentSnapshot? = null,
    val accounting: CompletionReceiptAccountingSnapshot? = null,
    val comparison: CompletionReceiptComparisonSnapshot? = null,
    val achievements: CompletionReceiptAchievementSnapshot? = null,
    val splitProgress: CompletionReceiptSplitProgressSnapshot? = null,
    val statsRail: CompletionReceiptStatsRailSnapshot? = null,
    val hero: CompletionReceiptHeroSnapshot,
    val evidence: CompletionReceiptEvidenceSnapshot,
    val meaning: CompletionReceiptMeaningSnapshot,
    val bridge: CompletionReceiptBridgeSnapshot? = null,
    val learning: CompletionReceiptLearningSnapshot? = null,
    val overloadLedger: CompletionReceiptOverloadLedgerSnapshot? = null,
)

data class CompletionReceiptExperimentSnapshot(
    val experimentKey: String,
    val variantKey: String,
    val variantName: String,
)

data class CompletionReceiptAccountingSnapshot(
    val completionRatio: Double,
    val completionCredit: Double,
    val truth: ProgramCompletionTruth? = null,
    val tokenDelta: Int? = null,
)

data class CompletionReceiptAchievementSnapshot(
    val title: String,
    val prCount: Int = 0,
    val chips: List<String> = emptyList(),
    val fallbackLabel: String? = null,
    val fallbackValue: String? = null,
    val supportingText: String? = null,
)

data class CompletionReceiptSplitProgressSnapshot(
    val overallBeforeCompletedSets: Double,
    val overallAfterCompletedSets: Double,
    val overallTargetSets: Double,
    val groupRows: List<CompletionReceiptSplitProgressRowSnapshot> = emptyList(),
)

data class CompletionReceiptSplitProgressRowSnapshot(
    val key: String,
    val label: String,
    val beforeCompletedSets: Double,
    val afterCompletedSets: Double,
    val targetSets: Double,
)

data class CompletionReceiptStatsRailSnapshot(
    val items: List<CompletionReceiptStatSnapshot> = emptyList(),
)

data class CompletionReceiptStatSnapshot(
    val label: String,
    val value: String,
    val supportingText: String? = null,
)

data class CompletionReceiptHeroSnapshot(
    val title: String,
    val subtitle: String,
    val outcomeTier: SessionOutcomeTier,
    val accentKey: String,
)

data class CompletionReceiptEvidenceSnapshot(
    val completedSets: Int,
    val plannedSets: Int,
    val completedExercises: Int,
    val totalExercises: Int,
    val durationSeconds: Int,
    val volume: Double?,
    val highlights: List<CompletionReceiptHighlightSnapshot> = emptyList(),
)

data class CompletionReceiptHighlightSnapshot(
    val kind: CompletionReceiptHighlightKind,
    val label: String,
    val deltaLabel: String,
    val detail: String,
)

data class CompletionReceiptMeaningSnapshot(
    val summaryLine: String,
    val rows: List<CompletionReceiptMeaningRowSnapshot> = emptyList(),
)

data class CompletionReceiptMeaningRowSnapshot(
    val kind: CompletionReceiptMeaningKind,
    val label: String,
    val value: String,
    val supportingText: String? = null,
)

data class CompletionReceiptBridgeSnapshot(
    val suggestedNextLabel: String? = null,
    val fallbackLabel: String? = null,
)

data class CompletionReceiptComparisonSnapshot(
    val reference: CompletionReceiptReferenceSnapshot,
    val headline: String,
    val rows: List<CompletionReceiptComparisonRowSnapshot> = emptyList(),
)

data class CompletionReceiptReferenceSnapshot(
    val workoutId: Long,
    val type: CompletionReceiptReferenceType,
    val label: String,
    val completedAtUtc: String,
)

data class CompletionReceiptComparisonRowSnapshot(
    val kind: CompletionReceiptComparisonKind,
    val label: String,
    val currentValue: String,
    val previousValue: String,
    val deltaLabel: String,
)

data class CompletionReceiptLearningSnapshot(
    val programFeelRows: List<CompletionReceiptProgramFeelRowSnapshot> = emptyList(),
    val frictionPrompt: CompletionReceiptFrictionPromptSnapshot? = null,
)

data class CompletionReceiptProgramFeelRowSnapshot(
    val exerciseId: Long,
    val exerciseName: String,
    val selectedTag: SfrTag? = null,
)

data class CompletionReceiptFrictionPromptSnapshot(
    val skippedExerciseId: Long? = null,
    val skippedExerciseName: String? = null,
    val selectedReason: CompletionFrictionReason? = null,
    val biasAwaySelected: Boolean = false,
)

data class WeeklyPromiseSnapshot(
    val weekStartLocal: String,
    val targetSessions: Int,
    val completedSessions: Int,
)

data class ReceiptReferenceCandidate(
    val workoutId: Long,
    val title: String,
    val origin: String,
    val focusKey: String?,
    val startedAtUtc: String,
    val completedAtUtc: String,
    val durationSeconds: Int,
    val completedSetCount: Int,
    val exerciseIds: List<Long>,
) {
    val workoutOccurredAtUtc: String
        get() = resolveWorkoutOccurrenceAtUtc(startedAtUtc, completedAtUtc)
}

data class ExerciseHistorySet(
    val setNumber: Int,
    val reps: Int?,
    val weight: Double?,
    val isRepPr: Boolean,
    val isWeightPr: Boolean,
    val isVolumePr: Boolean,
    val performedSetId: Long? = null,
    val setRir: Int? = null,
)

enum class ExerciseIntensityCategory(
    val storageKey: String,
    val label: String,
) {
    STANDARD("STANDARD", "Standard"),
    HEAVY("HEAVY", "Heavy"),
    HIGH_REPS("HIGH_REPS", "High Rep"),
}

enum class ExerciseIntensityFilter(val label: String) {
    ALL("All"),
    STANDARD("Standard"),
    HEAVY("Heavy"),
    HIGH_REPS("High Rep"),
}

fun parseOptionalExerciseIntensityCategory(raw: String?): ExerciseIntensityCategory? {
    return when (raw?.trim()?.uppercase()) {
        "STANDARD" -> ExerciseIntensityCategory.STANDARD
        "HEAVY" -> ExerciseIntensityCategory.HEAVY
        "HIGH_REPS", "HIGH_REP" -> ExerciseIntensityCategory.HIGH_REPS
        else -> null
    }
}

fun parseExerciseIntensityCategory(raw: String?): ExerciseIntensityCategory =
    parseOptionalExerciseIntensityCategory(raw) ?: ExerciseIntensityCategory.STANDARD

fun exerciseIntensityCategoryForFocusKey(focusKey: String?): ExerciseIntensityCategory {
    return when (intensityPrescriptionIntentForFocusKey(focusKey)) {
        IntensityPrescriptionIntent.HEAVY -> ExerciseIntensityCategory.HEAVY
        IntensityPrescriptionIntent.HIGH_REPS -> ExerciseIntensityCategory.HIGH_REPS
        IntensityPrescriptionIntent.STANDARD -> ExerciseIntensityCategory.STANDARD
    }
}

fun ExerciseIntensityCategory.toHistoryFilter(): ExerciseIntensityFilter {
    return when (this) {
        ExerciseIntensityCategory.STANDARD -> ExerciseIntensityFilter.STANDARD
        ExerciseIntensityCategory.HEAVY -> ExerciseIntensityFilter.HEAVY
        ExerciseIntensityCategory.HIGH_REPS -> ExerciseIntensityFilter.HIGH_REPS
    }
}

fun ExerciseIntensityFilter.matches(category: ExerciseIntensityCategory): Boolean {
    return when (this) {
        ExerciseIntensityFilter.ALL -> true
        ExerciseIntensityFilter.STANDARD -> category == ExerciseIntensityCategory.STANDARD
        ExerciseIntensityFilter.HEAVY -> category == ExerciseIntensityCategory.HEAVY
        ExerciseIntensityFilter.HIGH_REPS -> category == ExerciseIntensityCategory.HIGH_REPS
    }
}

data class ExerciseHistoryEntry(
    val completedAtUtc: String,
    val workoutTitle: String,
    val targetReps: String,
    val estimatedOneRepMax: Double?,
    val totalVolume: Double,
    val bestWeight: Double,
    val lastSetRepsInReserve: Int?,
    val lastSetRpe: Double?,
    val workingSets: List<ExerciseHistorySet>,
    val hasPersonalRecord: Boolean,
    val startedAtUtc: String = completedAtUtc,
    val intensityCategory: ExerciseIntensityCategory = ExerciseIntensityCategory.STANDARD,
    val assisted: Boolean = false,
) {
    val workoutOccurredAtUtc: String
        get() = resolveWorkoutOccurrenceAtUtc(startedAtUtc, completedAtUtc)
}

data class ExerciseHistoryDetail(
    val exerciseId: Long,
    val exerciseName: String,
    val entries: List<ExerciseHistoryEntry>,
    val isPrOnlyFilterEnabled: Boolean,
    val totalEntries: Int,
    val prEntryCount: Int,
    val intensityFilter: ExerciseIntensityFilter = ExerciseIntensityFilter.ALL,
    val categoryEntryCount: Int = totalEntries,
)

data class ExercisePreviousSetPerformance(
    val setNumber: Int,
    val weight: Double,
    val reps: Int,
    val repsInReserve: Int? = null,
)

data class ExercisePerformanceStats(
    val maxWeight: Double,
    val maxWeightReps: Int,
    val averageWeightLastFiveSessions: Double?,
    val previousSessionSetsBySetNumber: Map<Int, ExercisePreviousSetPerformance> = emptyMap(),
    val assisted: Boolean = false,
)

data class ExerciseVideoLinks(
    val exerciseId: Long,
    val exerciseName: String,
    val youtubeAppUri: String,
    val youtubeWebUrl: String,
    val tiktokAppUri: String,
    val tiktokWebUrl: String,
)

data class ExerciseVideoLink(
    val id: Long? = null,
    val label: String,
    val url: String,
    val isReadOnly: Boolean = false,
)

data class CustomExerciseTaxonomy(
    val difficultyLevels: List<String> = emptyList(),
    val bodyRegions: List<String> = emptyList(),
    val targetMuscles: List<String> = emptyList(),
    val primeMovers: List<String> = emptyList(),
    val equipmentOptions: List<String> = emptyList(),
    val postures: List<String> = emptyList(),
    val armUsageOptions: List<String> = emptyList(),
    val armPatternOptions: List<String> = emptyList(),
    val gripOptions: List<String> = emptyList(),
    val loadPositionOptions: List<String> = emptyList(),
    val legPatternOptions: List<String> = emptyList(),
    val footElevationOptions: List<String> = emptyList(),
    val combinationTypeOptions: List<String> = emptyList(),
    val forceTypeOptions: List<String> = emptyList(),
    val mechanicsOptions: List<String> = emptyList(),
    val lateralityOptions: List<String> = emptyList(),
    val classificationOptions: List<String> = emptyList(),
    val movementPatternOptions: List<String> = emptyList(),
    val planeOfMotionOptions: List<String> = emptyList(),
)

data class CustomExerciseDraft(
    val name: String = "",
    val aiModelId: String = DEFAULT_CUSTOM_EXERCISE_AI_MODEL_ID,
    val difficultyLevel: String = "",
    val bodyRegion: String = "",
    val targetMuscleGroup: String = "",
    val primeMoverMuscle: String = "",
    val secondaryMuscle: String = "",
    val tertiaryMuscle: String = "",
    val primaryEquipment: String = "",
    val primaryItemCount: String = "1",
    val secondaryEquipment: String = "",
    val secondaryItemCount: String = "",
    val posture: String = "",
    val armUsage: String = "",
    val armPattern: String = "",
    val grip: String = "",
    val loadPositionEnding: String = "",
    val legPattern: String = "",
    val footElevation: String = "",
    val combinationType: String = "",
    val forceType: String = "",
    val mechanics: String = "",
    val laterality: String = "",
    val classification: String = "",
    val movementPatternsInput: String = "",
    val planesOfMotionInput: String = "",
    val shortDemoLabel: String = "",
    val shortDemoUrl: String = "",
    val inDepthLabel: String = "",
    val inDepthUrl: String = "",
    val synonymsInput: String = "",
    val taxonomy: CustomExerciseTaxonomy = CustomExerciseTaxonomy(),
    val existingMatches: List<ExerciseSummary> = emptyList(),
    val isGenerating: Boolean = false,
    val isSaving: Boolean = false,
    val generatedWithAi: Boolean = false,
    val generationReport: CustomExerciseGenerationReport? = null,
    val errorMessage: String? = null,
)

data class SessionSet(
    val id: Long = nextSessionSetId(),
    val setNumber: Int,
    val targetReps: String,
    val recommendedReps: Int? = null,
    val recommendedWeight: String = "",
    val reps: String = "",
    val weight: String = "",
    val workUnitValues: Map<String, String> = emptyMap(),
    val recommendationSource: RecommendationSource = RecommendationSource.NONE,
    val recommendationConfidence: Double? = null,
    val completed: Boolean = false,
    val completedAtUtc: String? = null,
    val setRir: Int? = null,
) {
    fun displayedReps(): String = reps

    fun displayedWeight(): String = weight

    fun resolvedRepsForLogging(): String = reps

    fun resolvedWeightForLogging(): String = weight
}

internal fun SessionSet.hasLoggedRepSignal(): Boolean =
    completed && (reps.toIntOrNull() ?: 0) > 0

fun ActiveSession.averageTimeBetweenSetCompletionsSeconds(): Int? =
    averageTimeBetweenSetCompletionsSeconds(
        sessionSetCompletionGroups = exercises.map { exercise ->
            exercise.sets.map { set ->
                set.completedAtUtc.takeIf { set.completed }
            }
        },
    )

fun averageTimeBetweenSetCompletionsSeconds(sessionSetCompletionGroups: List<List<String?>>): Int? {
    val intervals = sessionSetCompletionGroups.flatMap { completedAtValues ->
        completedAtValues
            .mapNotNull { completedAtUtc -> completedAtUtc?.let { runCatching { Instant.parse(it) }.getOrNull() } }
            .sorted()
            .zipWithNext { previous, next ->
                Duration.between(previous, next).seconds.coerceAtLeast(0)
            }
    }
    if (intervals.isEmpty()) return null
    return intervals.average().roundToInt()
}

data class SessionExercise(
    val exerciseId: Long,
    val name: String,
    val bodyRegion: String,
    val targetMuscleGroup: String,
    val equipment: String,
    val restSeconds: Int,
    val sets: List<SessionSet>,
    val workUnits: List<WorkUnitDefinition> = emptyList(),
    val activitySequence: Int? = null,
    val completionSequence: Int? = null,
    val lastSetRepsInReserve: Int? = null,
    val notes: String = "",
    val fruitIcon: String? = null,
    val intensityCategory: ExerciseIntensityCategory = ExerciseIntensityCategory.STANDARD,
)

data class ActiveSession(
    val title: String,
    val origin: String,
    val locationModeId: Long,
    val startedAtUtc: String,
    val focusKey: String? = null,
    val intensityCategory: ExerciseIntensityCategory? = null,
    val subtitle: String = "",
    val estimatedMinutes: Int? = null,
    val sessionFormat: String? = null,
    val exercises: List<SessionExercise>,
    val isPaused: Boolean = false,
    val pausedAtUtc: String? = null,
    val accumulatedPausedSeconds: Int = 0,
)

fun ActiveSession.resolvedIntensityCategory(): ExerciseIntensityCategory {
    intensityCategory?.let { return it }
    val focusCategory = exerciseIntensityCategoryForFocusKey(focusKey)
    if (focusCategory != ExerciseIntensityCategory.STANDARD) return focusCategory
    val exerciseCategories = exercises.map { it.intensityCategory }.distinct()
    if (exerciseCategories.size == 1 && exerciseCategories.first() != ExerciseIntensityCategory.STANDARD) {
        return exerciseCategories.first()
    }
    return ExerciseIntensityCategory.STANDARD
}

fun ActiveSession.withIntensityCategory(category: ExerciseIntensityCategory): ActiveSession =
    copy(
        intensityCategory = category,
        exercises = exercises.map { exercise ->
            exercise.copy(intensityCategory = category)
        },
    )

fun ActiveSession.elapsedDurationSeconds(at: Instant = Instant.now()): Int {
    val startedAt = runCatching { Instant.parse(startedAtUtc) }.getOrNull() ?: return 0
    val rawElapsedSeconds = Duration.between(startedAt, at).seconds.coerceAtLeast(0)
    val inFlightPauseSeconds = if (isPaused) {
        pausedAtUtc?.let { pausedAt ->
            runCatching { Duration.between(Instant.parse(pausedAt), at).seconds.coerceAtLeast(0) }.getOrDefault(0)
        } ?: 0
    } else {
        0
    }
    return (rawElapsedSeconds - accumulatedPausedSeconds.toLong() - inFlightPauseSeconds)
        .coerceAtLeast(0)
        .toInt()
}

fun ActiveSession.pause(at: Instant = Instant.now()): ActiveSession {
    if (isPaused) return this
    return copy(
        isPaused = true,
        pausedAtUtc = at.toString(),
    )
}

fun ActiveSession.resume(at: Instant = Instant.now()): ActiveSession {
    if (!isPaused) return this
    val additionalPausedSeconds = pausedAtUtc?.let { pausedAt ->
        runCatching { Duration.between(Instant.parse(pausedAt), at).seconds.coerceAtLeast(0) }.getOrDefault(0)
    } ?: 0
    return copy(
        isPaused = false,
        pausedAtUtc = null,
        accumulatedPausedSeconds = (accumulatedPausedSeconds.toLong() + additionalPausedSeconds).coerceAtLeast(0).toInt(),
    )
}

data class PersistedActiveSessionState(
    val session: ActiveSession,
    val selectedExerciseIndex: Int?,
)

data class AbandonedWorkoutSummary(
    val title: String,
    val startedAtUtc: String,
    val exerciseCount: Int,
    val completedSetCount: Int,
)

data class OnboardingDraft(
    val goal: String = "General Fitness",
    val experience: String = "Intermediate",
    val durationMinutes: Int = 45,
    val weeklyFrequency: Int = 4,
    val splitProgramId: Long = 1,
    val units: String = "imperial",
    val workoutStyle: String = "balanced",
    val smartPickerBodyFilter: SmartPickerMuscleBodyFilter = SmartPickerMuscleBodyFilter.ALL,
    val smartPickerTargetMuscle: String? = null,
)

// ── Adaptive Program Engine Models ──

enum class ProgramStatus { ACTIVE, PAUSED, COMPLETED, ABANDONED }
enum class OutcomeMetric { STRENGTH, HYPERTROPHY, CONSISTENCY, WORK_CAPACITY }

enum class ProgramArchetype {
    LINEAR_RAMP,
    UNDULATING_WAVE,
    COMEBACK,
    CONSTRAINED_TIME,
    TRAVEL_PROOF,
}

enum class PeriodizationModel { LINEAR, UNDULATING, BLOCK, AUTO_REGULATED }

data class SuccessCriteria(
    val targetLifts: Map<Long, TargetOutcome>,
    val targetSessionCompletionRate: Double,
)

data class TargetOutcome(
    val metric: String,
    val targetValue: Double,
)

data class AdaptationPolicy(
    val allowExerciseRepinning: Boolean = false,
    val maxWeeklySetDeltaPercent: Double = 0.2,
    val confidenceFloorForAutonomousChanges: Double = 0.4,
    val triggerReviewAfterMissedSessions: Int = 2,
)

data class TrainingProgram(
    val id: String,
    val title: String,
    val goal: String,
    val primaryOutcomeMetric: OutcomeMetric,
    val programArchetype: ProgramArchetype,
    val periodizationModel: PeriodizationModel,
    val splitProgramId: Long,
    val totalWeeks: Int,
    val sessionsPerWeek: Int,
    val successCriteria: SuccessCriteria,
    val adaptationPolicy: AdaptationPolicy,
    val confidenceScore: Double = 1.0,
    val lastReviewedAt: Long? = null,
    val createdAt: Long,
    val status: ProgramStatus = ProgramStatus.ACTIVE,
)

enum class WeekType { ACCUMULATION, INTENSIFICATION, DELOAD, TEST }

data class PlannedWeek(
    val id: Long = 0,
    val programId: String,
    val weekNumber: Int,
    val weekType: WeekType,
    val volumeMultiplier: Double = 1.0,
    val intensityModifier: Double = 1.0,
)

enum class SessionFocus {
    UPPER_PUSH,
    UPPER_PULL,
    UPPER,
    LOWER,
    FULL_BODY,
    PUSH,
    PULL,
    LEGS,
    UPPER_PUSH_STRENGTH,
    LOWER_HIGH_REPS,
    UPPER_PULL_STRENGTH,
    UPPER_PUSH_HIGH_REPS,
    LOWER_STRENGTH,
    UPPER_PULL_HIGH_REPS,
    GLUTES_HAMSTRINGS_STRENGTH,
    UPPER_CHEST_HIGH_REPS,
    REAR_SIDE_DELTS_STRENGTH,
    GLUTES_HAMSTRINGS_HIGH_REPS,
    UPPER_CHEST_STRENGTH,
    REAR_SIDE_DELTS_HIGH_REPS,
    ;

    companion object {
        fun fromFocusKey(key: String): SessionFocus = when (key) {
            "upper_body" -> UPPER
            "lower_body" -> LOWER
            "push_day" -> PUSH
            "pull_day" -> PULL
            "legs_day" -> LEGS
            "full_body" -> FULL_BODY
            "chest_day" -> UPPER_PUSH
            "back_day" -> UPPER_PULL
            "shoulders_arms_day" -> UPPER_PUSH
            FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY -> UPPER_PUSH_STRENGTH
            FORMULA_A_LOWER_HIGH_REPS_FOCUS_KEY -> LOWER_HIGH_REPS
            FORMULA_A_UPPER_PULL_STRENGTH_FOCUS_KEY -> UPPER_PULL_STRENGTH
            FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY -> UPPER_PUSH_HIGH_REPS
            FORMULA_A_LOWER_STRENGTH_FOCUS_KEY -> LOWER_STRENGTH
            FORMULA_A_UPPER_PULL_HIGH_REPS_FOCUS_KEY -> UPPER_PULL_HIGH_REPS
            FORMULA_B_GLUTES_HAMSTRINGS_STRENGTH_FOCUS_KEY -> GLUTES_HAMSTRINGS_STRENGTH
            FORMULA_B_UPPER_CHEST_HIGH_REPS_FOCUS_KEY -> UPPER_CHEST_HIGH_REPS
            FORMULA_B_REAR_SIDE_DELTS_STRENGTH_FOCUS_KEY -> REAR_SIDE_DELTS_STRENGTH
            FORMULA_B_GLUTES_HAMSTRINGS_HIGH_REPS_FOCUS_KEY -> GLUTES_HAMSTRINGS_HIGH_REPS
            FORMULA_B_UPPER_CHEST_STRENGTH_FOCUS_KEY -> UPPER_CHEST_STRENGTH
            FORMULA_B_REAR_SIDE_DELTS_HIGH_REPS_FOCUS_KEY -> REAR_SIDE_DELTS_HIGH_REPS
            else -> FULL_BODY
        }

        fun toFocusKey(focus: SessionFocus): String = when (focus) {
            UPPER -> "upper_body"
            LOWER -> "lower_body"
            PUSH -> "push_day"
            PULL -> "pull_day"
            LEGS -> "legs_day"
            FULL_BODY -> "full_body"
            UPPER_PUSH -> "push_day"
            UPPER_PULL -> "pull_day"
            UPPER_PUSH_STRENGTH -> FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY
            LOWER_HIGH_REPS -> FORMULA_A_LOWER_HIGH_REPS_FOCUS_KEY
            UPPER_PULL_STRENGTH -> FORMULA_A_UPPER_PULL_STRENGTH_FOCUS_KEY
            UPPER_PUSH_HIGH_REPS -> FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY
            LOWER_STRENGTH -> FORMULA_A_LOWER_STRENGTH_FOCUS_KEY
            UPPER_PULL_HIGH_REPS -> FORMULA_A_UPPER_PULL_HIGH_REPS_FOCUS_KEY
            GLUTES_HAMSTRINGS_STRENGTH -> FORMULA_B_GLUTES_HAMSTRINGS_STRENGTH_FOCUS_KEY
            UPPER_CHEST_HIGH_REPS -> FORMULA_B_UPPER_CHEST_HIGH_REPS_FOCUS_KEY
            REAR_SIDE_DELTS_STRENGTH -> FORMULA_B_REAR_SIDE_DELTS_STRENGTH_FOCUS_KEY
            GLUTES_HAMSTRINGS_HIGH_REPS -> FORMULA_B_GLUTES_HAMSTRINGS_HIGH_REPS_FOCUS_KEY
            UPPER_CHEST_STRENGTH -> FORMULA_B_UPPER_CHEST_STRENGTH_FOCUS_KEY
            REAR_SIDE_DELTS_HIGH_REPS -> FORMULA_B_REAR_SIDE_DELTS_HIGH_REPS_FOCUS_KEY
        }
    }
}

enum class SessionStatus { UPCOMING, IN_PROGRESS, COMPLETED, SKIPPED, MIGRATED }

data class PlannedSession(
    val id: Long = 0,
    val programId: String,
    val weekNumber: Int,
    val dayIndex: Int,
    val sequenceNumber: Int,
    val focusKey: SessionFocus,
    val plannedSets: Int,
    val timeBudgetMinutes: Int? = null,
    val status: SessionStatus = SessionStatus.UPCOMING,
    val actualWorkoutId: Long? = null,
    val statusUpdatedAtUtc: String? = null,
    val coachBrief: String? = null,
    val completionRatio: Double? = null,
    val completionCredit: Double? = null,
    val completionTruth: ProgramCompletionTruth? = null,
)

enum class ExecutionStyle { NORMAL, SUPERSET, REST_PAUSE, DROP_SET }

data class PlannedSessionExercise(
    val id: Long = 0,
    val plannedSessionId: Long,
    val exerciseId: Long,
    val sortOrder: Int,
    val executionStyle: ExecutionStyle = ExecutionStyle.NORMAL,
)

enum class ExerciseRole { PRIMARY, ACCESSORY, FINISHER }

data class ProgressionTrack(
    val startingSets: Int,
    val setsPerWeekIncrement: Int = 0,
    val loadProgressionPercent: Double = 0.025,
    val repRangeShift: Boolean = false,
    val evolutionTargetExerciseId: Long? = null,
)

data class ProgramExerciseSlot(
    val id: Long = 0,
    val programId: String,
    val exerciseId: Long,
    val role: ExerciseRole,
    val baselineWeeklySetTarget: Int,
    val progressionTrack: ProgressionTrack,
    val sfrScore: Double? = null,
)

enum class CheckpointType { READINESS_REVIEW, PROGRESS_REVIEW, DELOAD_DECISION, BLOCK_WRAP }
enum class CheckpointStatus { PENDING, COMPLETED, SKIPPED }

data class ProgramCheckpoint(
    val id: Long = 0,
    val programId: String,
    val weekNumber: Int,
    val checkpointType: CheckpointType,
    val status: CheckpointStatus = CheckpointStatus.PENDING,
    val completedAt: Long? = null,
    val summary: String? = null,
)

enum class ProgramEventType {
    PLAN_CREATED, SESSION_REALIZED, BRANCH_SELECTED,
    REVIEW_COMPLETED, PLAN_PIVOTED, SFR_UPDATED, EXERCISE_EVOLVED,
}

data class ProgramEvent(
    val id: Long = 0,
    val programId: String,
    val eventType: ProgramEventType,
    val payloadJson: String,
    val createdAt: Long,
)

data class ReadinessContext(
    val energyLevel: Int = 3,
    val sorenessLevel: Int = 2,
    val timeBudgetMinutes: Int? = null,
)

enum class BranchType { NORMAL, LOW_READINESS, COMPRESSED_TIME, EQUIPMENT_LIMITED }

data class SessionBranch(
    val branchType: BranchType,
    val deltaInstructions: String,
)

data class ProgramPosition(
    val programId: String,
    val weekNumber: Int,
    val sessionSequenceNumber: Int,
)

data class ProgramOverview(
    val title: String,
    val weekNumber: Int,
    val totalWeeks: Int,
    val confidenceLabel: String,
    val adherenceSnapshot: AdherenceCurrencySnapshot? = null,
    val nextSessionFocus: String?,
    val coachBrief: String?,
)

enum class SfrTag { GREAT_STIMULUS, JOINT_DISCOMFORT, NO_OPINION }

data class SfrDebriefExercise(
    val exerciseId: Long,
    val exerciseName: String,
)

data class ProgramSetupDraft(
    val goal: String = "Hypertrophy",
    val durationWeeks: Int = 4,
    val sessionsPerWeek: Int = 4,
    val splitProgramId: Long = 2,
    val sessionTimeMinutes: Int = 60,
    val energyLevel: Int = 3,
    val equipmentStability: Boolean = true,
)

data class EquipmentConflictItem(
    val exerciseId: Long,
    val exerciseName: String,
    val role: ExerciseRole,
    val missingEquipment: String,
)
