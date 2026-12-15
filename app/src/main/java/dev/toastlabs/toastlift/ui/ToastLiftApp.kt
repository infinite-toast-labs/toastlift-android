package dev.toastlabs.toastlift.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CenterFocusWeak
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import dev.toastlabs.toastlift.config.AppFeatureConfig
import dev.toastlabs.toastlift.config.FeatureFlagKey
import dev.toastlabs.toastlift.config.FeatureFlagSection
import dev.toastlabs.toastlift.config.resolveGenerateFeatureVisibility
import dev.toastlabs.toastlift.config.resolveHistoryFeatureVisibility
import dev.toastlabs.toastlift.config.resolveHomeFeatureVisibility
import dev.toastlabs.toastlift.config.resolveLibraryFeatureVisibility
import dev.toastlabs.toastlift.config.resolveProfileFeatureVisibility
import dev.toastlabs.toastlift.data.ActiveSession
import dev.toastlabs.toastlift.data.ActiveWorkoutBounty
import dev.toastlabs.toastlift.data.AbandonedWorkoutSummary
import dev.toastlabs.toastlift.data.BountyCardFamily
import dev.toastlabs.toastlift.data.BountyType
import dev.toastlabs.toastlift.data.BountyCardRarity
import dev.toastlabs.toastlift.data.BountyResolutionScope
import dev.toastlabs.toastlift.data.CustomExerciseDraft
import dev.toastlabs.toastlift.data.CustomExerciseAiModelOption
import dev.toastlabs.toastlift.data.CustomExerciseGenerationReport
import dev.toastlabs.toastlift.data.DailyCoachMessage
import dev.toastlabs.toastlift.data.EarnedBountyCard
import dev.toastlabs.toastlift.data.formatBountySeconds
import dev.toastlabs.toastlift.data.ExerciseDetail
import dev.toastlabs.toastlift.data.ActiveExerciseTargetRationale
import dev.toastlabs.toastlift.data.ExerciseHistoryDetail
import dev.toastlabs.toastlift.data.ExerciseMicroSparkline
import dev.toastlabs.toastlift.data.ExerciseTrendPresentation
import dev.toastlabs.toastlift.data.StrengthHorizonSummary
import dev.toastlabs.toastlift.data.ExerciseIntensityCategory
import dev.toastlabs.toastlift.data.ExerciseIntensityFilter
import dev.toastlabs.toastlift.data.resolvedIntensityCategory
import dev.toastlabs.toastlift.data.ExercisePerformanceStats
import dev.toastlabs.toastlift.data.ExercisePreviousSetPerformance
import dev.toastlabs.toastlift.data.AdherenceCurrencyTrend
import dev.toastlabs.toastlift.data.AdherenceCurrencyTrendPoint
import dev.toastlabs.toastlift.data.elapsedDurationSeconds
import dev.toastlabs.toastlift.data.averageTimeBetweenSetCompletionsSeconds
import dev.toastlabs.toastlift.data.HistoryShareFormat
import dev.toastlabs.toastlift.data.ExerciseAiSearchMatch
import dev.toastlabs.toastlift.data.ExerciseAiSearchResult
import dev.toastlabs.toastlift.data.exerciseAiSearchMatchTypeLabel
import dev.toastlabs.toastlift.data.ExerciseDiscoveryPick
import dev.toastlabs.toastlift.data.ExerciseDiscoveryResult
import dev.toastlabs.toastlift.data.ExerciseDiscoverySource
import dev.toastlabs.toastlift.data.ExerciseFamily
import dev.toastlabs.toastlift.data.ExerciseFamilyCandidate
import dev.toastlabs.toastlift.data.ExerciseFamilySection
import dev.toastlabs.toastlift.data.ExerciseSummary
import dev.toastlabs.toastlift.data.ExerciseVideoLinks
import dev.toastlabs.toastlift.data.FORMULA_A_LOWER_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_A_LOWER_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_A_SPLIT_PROGRAM_NAME
import dev.toastlabs.toastlift.data.FORMULA_A_UPPER_PULL_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_A_UPPER_PULL_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_GLUTES_HAMSTRINGS_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_GLUTES_HAMSTRINGS_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_REAR_SIDE_DELTS_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_REAR_SIDE_DELTS_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_SPLIT_PROGRAM_NAME
import dev.toastlabs.toastlift.data.FORMULA_B_UPPER_CHEST_HIGH_REPS_FOCUS_KEY
import dev.toastlabs.toastlift.data.FORMULA_B_UPPER_CHEST_STRENGTH_FOCUS_KEY
import dev.toastlabs.toastlift.data.HistoryDetail
import dev.toastlabs.toastlift.data.HistoryReuseMode
import dev.toastlabs.toastlift.data.HistorySummary
import dev.toastlabs.toastlift.data.HistoryWorkoutMetric
import dev.toastlabs.toastlift.data.LibraryFacets
import dev.toastlabs.toastlift.data.LibraryEquipmentLocation
import dev.toastlabs.toastlift.data.LibraryFilters
import dev.toastlabs.toastlift.data.LocationMode
import dev.toastlabs.toastlift.data.MAX_TRAINING_FRESHNESS_BUCKET_EXERCISES
import dev.toastlabs.toastlift.data.MAX_WEEKLY_FREQUENCY
import dev.toastlabs.toastlift.data.MAX_WORKOUT_DURATION_MINUTES
import dev.toastlabs.toastlift.data.MIN_TRAINING_FRESHNESS_BUCKET_EXERCISES
import dev.toastlabs.toastlift.data.MIN_WEEKLY_FREQUENCY
import dev.toastlabs.toastlift.data.MIN_WORKOUT_DURATION_MINUTES
import dev.toastlabs.toastlift.data.OnboardingDraft
import dev.toastlabs.toastlift.data.RecommendationBias
import dev.toastlabs.toastlift.data.RestTimerNotificationContract
import dev.toastlabs.toastlift.data.SessionExercise
import dev.toastlabs.toastlift.data.SessionSet
import dev.toastlabs.toastlift.data.SessionOutcomeTier
import dev.toastlabs.toastlift.data.SkippedExerciseFeedbackPrompt
import dev.toastlabs.toastlift.data.TemplateSummary
import dev.toastlabs.toastlift.data.ThemePreference
import dev.toastlabs.toastlift.data.TrainingSplitProgram
import dev.toastlabs.toastlift.data.UserProfile
import dev.toastlabs.toastlift.data.WorkoutExercise
import dev.toastlabs.toastlift.data.WorkUnitDefinition
import dev.toastlabs.toastlift.data.WorkoutPlan
import dev.toastlabs.toastlift.data.CheckpointResult
import dev.toastlabs.toastlift.data.CheckpointStatus
import dev.toastlabs.toastlift.data.EvolutionSuggestion
import dev.toastlabs.toastlift.data.PlannedSession
import dev.toastlabs.toastlift.data.PlannedSessionExercise
import dev.toastlabs.toastlift.data.ProgramOverview
import dev.toastlabs.toastlift.data.ProgramSetupDraft
import dev.toastlabs.toastlift.data.ProgramStatus
import dev.toastlabs.toastlift.data.ReadinessContext
import dev.toastlabs.toastlift.data.SessionFocus
import dev.toastlabs.toastlift.data.SessionStatus
import dev.toastlabs.toastlift.data.SfrDebriefExercise
import dev.toastlabs.toastlift.data.SfrTag
import dev.toastlabs.toastlift.data.SmartPickerMuscleBodyFilter
import dev.toastlabs.toastlift.data.SmartPickerMuscleTargetOption
import dev.toastlabs.toastlift.data.StrengthScoreSummary
import dev.toastlabs.toastlift.data.WorkoutAbFlagSnapshot
import dev.toastlabs.toastlift.data.WorkoutMovementInsight
import dev.toastlabs.toastlift.data.WorkoutMuscleInsight
import dev.toastlabs.toastlift.data.customExerciseAiModelOptionForId
import dev.toastlabs.toastlift.data.customExerciseAiModelOptions
import dev.toastlabs.toastlift.data.formatCustomExerciseGenerationReportForClipboard
import dev.toastlabs.toastlift.data.TemplateDraft
import dev.toastlabs.toastlift.data.generatedWorkoutFocusDisplayName
import dev.toastlabs.toastlift.data.isValidWorkoutDurationMinutes
import dev.toastlabs.toastlift.data.intensityPrescriptionIntentForFocusKey
import dev.toastlabs.toastlift.data.muscleTargetBuckets
import dev.toastlabs.toastlift.data.muscleTargetSubcategoriesForBucket
import dev.toastlabs.toastlift.data.normalizeExerciseVideoLinkLabel
import dev.toastlabs.toastlift.data.normalizeExerciseVideoLinkUrl
import dev.toastlabs.toastlift.data.resolveMuscleTargetContributions
import dev.toastlabs.toastlift.R
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

// DESIGN.md §2: 3 nav tabs with custom VectorDrawable icons.
private val MainTab.navIconRes: Int
    get() = when (this) {
        MainTab.Home -> R.drawable.ic_nav_home
        MainTab.Generate -> R.drawable.ic_nav_generate
        MainTab.Explore -> R.drawable.ic_nav_explore
    }

/**
 * Custom floating bottom nav bar per DESIGN.md §5 "Bottom Bar (Custom, replaces NavigationBar)".
 *
 * - Floating pill shape: RoundedCornerShape(28.dp)
 * - 16dp horizontal margin, 16dp bottom margin
 * - 72dp height
 * - surface color @ 90% alpha background
 * - 3 items only, icon-only
 * - Active item: accent color + 4dp top indicator line
 * - Inactive item: muted (onSurfaceVariant) color
 */
@Composable
private fun ToastLiftBottomBar(
    selectedTab: MainTab,
    tabs: List<MainTab>,
    onSelectTab: (MainTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val surface = MaterialTheme.colorScheme.surface
    val accent = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.onSurfaceVariant
    val barShape = RoundedCornerShape(28.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .navigationBarsPadding()
            .padding(bottom = 16.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = barShape,
            color = surface.copy(alpha = 0.9f),
            modifier = Modifier
                .fillMaxWidth()
                .height(72.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val isSelected = selectedTab == tab
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) accent else inactive,
                        animationSpec = tween(180),
                        label = "nav-icon-tint-${tab.label}",
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(1f)
                            .clickable { onSelectTab(tab) }
                            .padding(top = 9.dp, bottom = 8.dp),
                    ) {
                        // 4dp top indicator line on active item.
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (isSelected) accent else Color.Transparent),
                        )
                        Icon(
                            painter = painterResource(tab.navIconRes),
                            contentDescription = tab.label,
                            tint = iconTint,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun AppFeatureConfig.mainTabs(): List<MainTab> = buildList {
    if (navigation.home) add(MainTab.Home)
    if (navigation.generate) add(MainTab.Generate)
    if (navigation.explore) add(MainTab.Explore)
}.ifEmpty { listOf(MainTab.Home) }

@Composable
private fun GlobalOverflowMenu(
    onOpenProfile: () -> Unit,
    onOpenLibrary: () -> Unit,
    onSaveProfile: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Text(
                "⋮",
                modifier = Modifier.semantics { contentDescription = "More actions" },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (onSaveProfile != null) {
                DropdownMenuItem(
                    text = { Text("Save changes") },
                    onClick = {
                        expanded = false
                        onSaveProfile()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Settings") },
                onClick = {
                    expanded = false
                    onOpenProfile()
                },
            )
            DropdownMenuItem(
                text = { Text("Library") },
                onClick = {
                    expanded = false
                    onOpenLibrary()
                },
            )
        }
    }
}

private data class GlowAccent(
    val color: Color,
    val textOnAccent: Color = Color(0xFF0E0E0E),
) {
    // Compatibility shims for migration — map old fields to flat color
    val start: Color get() = color
    val end: Color get() = color
    val glow: Color get() = color.copy(alpha = 0.12f)
}

@Composable
private fun LibraryToolbarIconButton(
    onClick: () -> Unit,
    imageVector: ImageVector,
    contentDescription: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
) {
    val container = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    val content = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    Surface(
        onClick = onClick,
        modifier = modifier.size(48.dp),
        shape = RoundedCornerShape(16.dp),
        color = container,
        contentColor = content,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = if (selected) 0f else 0.32f)),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = imageVector,
                contentDescription = contentDescription,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

private val DarkEmberAccent = GlowAccent(
    color = Color(0xFFFF3D3D),
)

private val DarkSurgeAccent = GlowAccent(
    color = Color(0xFF3DFFA0),
    textOnAccent = Color(0xFF082624),
)

private val DarkMomentumAccent = GlowAccent(
    color = Color(0xFFFFC940),
    textOnAccent = Color(0xFF1A1400),
)

private val ACTIVE_SESSION_HEADER_TOP_PADDING = 5.dp
private const val SESSION_SET_RENUMBER_DELAY_MS = 280L
private const val SESSION_WEIGHT_JUMP_LB = 5.0
private const val EXTRA_DEBUG_SURFACE = "dev.toastlabs.toastlift.extra.DEBUG_SURFACE"

private val DarkAmethystAccent = GlowAccent(
    color = Color(0xFF3D9FFF),
)

private val DarkHeatAccent = GlowAccent(
    color = Color(0xFFFF7A1A),
)

// Set logging is a dense, repeat-use surface. Keep its state colors cool and
// quiet: blue means ready for input, lilac means the set has been recorded.
// The app's high-energy lime stays reserved for the next primary action.
private val DarkSetPendingAccent = GlowAccent(
    color = Color(0xFF7795C7),
    textOnAccent = Color(0xFF101A2B),
)

private val DarkSetLoggedAccent = GlowAccent(
    color = Color(0xFFC7A8F5),
    textOnAccent = Color(0xFF241633),
)

private val DarkSetPendingSurface = Color(0xFF1C222C)
private val DarkSetLoggedSurface = Color(0xFF292536)

private val LightEmberAccent = GlowAccent(
    color = Color(0xFFBA3E47),
    textOnAccent = Color(0xFFFFFFFF),
)

private val LightSurgeAccent = GlowAccent(
    color = Color(0xFF4E5C9D),
    textOnAccent = Color(0xFFFFFFFF),
)

private val LightMomentumAccent = GlowAccent(
    color = Color(0xFF695A91),
    textOnAccent = Color(0xFFFFFFFF),
)

private val LightAmethystAccent = GlowAccent(
    color = Color(0xFF5B4FA3),
    textOnAccent = Color(0xFFFFFFFF),
)

private val LightHeatAccent = GlowAccent(
    color = Color(0xFFA24F68),
    textOnAccent = Color(0xFFFFFFFF),
)

private val emberAccent: GlowAccent
    @Composable get() = if (LocalToastLiftIsDarkTheme.current) DarkEmberAccent else LightEmberAccent

private val surgeAccent: GlowAccent
    @Composable get() = if (LocalToastLiftIsDarkTheme.current) DarkSurgeAccent else LightSurgeAccent

private val momentumAccent: GlowAccent
    @Composable get() = if (LocalToastLiftIsDarkTheme.current) DarkMomentumAccent else LightMomentumAccent

private val amethystAccent: GlowAccent
    @Composable get() = if (LocalToastLiftIsDarkTheme.current) DarkAmethystAccent else LightAmethystAccent

private val heatAccent: GlowAccent
    @Composable get() = if (LocalToastLiftIsDarkTheme.current) DarkHeatAccent else LightHeatAccent

private val activeExerciseInProgressColor: Color
    @Composable get() = if (LocalToastLiftIsDarkTheme.current) Color(0xFF20D6FF) else MaterialTheme.colorScheme.primary

private val activeExerciseCompletedColor: Color
    @Composable get() = if (LocalToastLiftIsDarkTheme.current) surgeAccent.start else Color(0xFF3F765C)

private val LightActiveExerciseBadgeContainer = Color(0xFFF0ECE9)
private val LightActiveExerciseBadgeBorder = Color(0xFFD8D1CC)

@Composable
private fun accentForKey(key: String): GlowAccent {
    val normalized = key.lowercase()
    return when {
        listOf("history", "streak", "calendar", "rest", "recovery", "readiness", "schedule").any(normalized::contains) -> surgeAccent
        listOf("goal", "template", "volume", "milestone", "plan", "builder", "pr", "strength", "progress", "target", "muscle", "movement", "review").any(normalized::contains) -> momentumAccent
        listOf("profile", "split", "generate", "adaptive", "equipment", "gym", "home", "smart", "appearance", "theme", "privacy", "workout", "session", "library").any(normalized::contains) -> amethystAccent
        else -> emberAccent
    }
}

@Composable
private fun fallbackAccentForContainer(containerColor: Color): GlowAccent {
    return when {
        containerColor.green > containerColor.red && containerColor.green > containerColor.blue -> surgeAccent
        containerColor.blue > containerColor.red && containerColor.blue >= containerColor.green -> amethystAccent
        containerColor.red > containerColor.green && containerColor.red > containerColor.blue -> emberAccent
        containerColor.luminance() > 0.7f -> momentumAccent
        else -> amethystAccent
    }
}

private enum class TokenBalanceWindow(val label: String, val days: Int, val labelStep: Int) {
    Last7Days("7D", 7, 2),
    Last30Days("30D", 30, 6),
}

private data class TokenWalletPalette(
    val shellTop: Color,
    val shellBottom: Color,
    val shellStroke: Color,
    val coin: Color,
    val positive: Color,
    val negative: Color,
    val graphGrid: Color,
    val graphLabel: Color,
)

@Composable
private fun rememberTokenWalletPalette(): TokenWalletPalette {
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    return if (LocalToastLiftIsDarkTheme.current) {
        TokenWalletPalette(
            shellTop = Color(0xFF201A0A),
            shellBottom = Color(0xFF0E1418),
            shellStroke = Color(0xFF5D4A17),
            coin = Color(0xFFFFD15C),
            positive = Color(0xFF45E08E),
            negative = Color(0xFFFF6B61),
            graphGrid = Color(0x33FFD15C),
            graphLabel = onSurfaceVariant,
        )
    } else {
        TokenWalletPalette(
            shellTop = Color(0xFFF7F4FA),
            shellBottom = Color(0xFFEFEAF6),
            shellStroke = Color(0xFFB6ADCB),
            coin = Color(0xFF695A91),
            positive = Color(0xFF4E5C9D),
            negative = Color(0xFFC24B42),
            graphGrid = Color(0x33695A91),
            graphLabel = onSurfaceVariant,
        )
    }
}

private fun AdherenceCurrencyTrend.pointsFor(window: TokenBalanceWindow): List<AdherenceCurrencyTrendPoint> {
    return dailyPoints.takeLast(window.days)
}

private fun AdherenceCurrencyTrend.windowDelta(window: TokenBalanceWindow): Int {
    return pointsFor(window).sumOf(AdherenceCurrencyTrendPoint::delta)
}

private fun AdherenceCurrencyTrend.windowEarned(window: TokenBalanceWindow): Int {
    return pointsFor(window).sumOf { point -> point.delta.coerceAtLeast(0) }
}

private fun AdherenceCurrencyTrend.windowSpent(window: TokenBalanceWindow): Int {
    return pointsFor(window).sumOf { point -> (-point.delta).coerceAtLeast(0) }
}

private fun AdherenceCurrencyTrend.windowBestBalance(window: TokenBalanceWindow): Int {
    return pointsFor(window).maxOfOrNull(AdherenceCurrencyTrendPoint::balance) ?: snapshot.balance
}

private fun AdherenceCurrencyTrend.windowWorstBalance(window: TokenBalanceWindow): Int {
    return pointsFor(window).minOfOrNull(AdherenceCurrencyTrendPoint::balance) ?: snapshot.balance
}

private fun signedCompactNumber(value: Int): String {
    return when {
        value > 0 -> "+$value"
        else -> value.toString()
    }
}

private fun sessionTokenLabel(value: Int): String {
    val suffix = if (kotlin.math.abs(value) == 1) "token" else "tokens"
    return "${signedCompactNumber(value)} $suffix"
}

internal fun tokenChartNearestPointIndex(
    pointCount: Int,
    touchX: Float,
    chartWidth: Float,
): Int {
    if (pointCount <= 0 || chartWidth <= 0f) return -1
    if (pointCount == 1) return 0
    val denominator = pointCount - 1
    return ((touchX.coerceIn(0f, chartWidth) / chartWidth) * denominator)
        .roundToInt()
        .coerceIn(0, pointCount - 1)
}

internal fun tokenBalancePointActivityLabel(point: AdherenceCurrencyTrendPoint): String {
    val parts = mutableListOf<String>()
    if (point.completedSessions > 0) {
        parts += "${point.completedSessions} workout${if (point.completedSessions == 1) "" else "s"}"
    }
    if (point.skippedSessions > 0) {
        parts += "${point.skippedSessions} skip${if (point.skippedSessions == 1) "" else "s"}"
    }
    if (point.freshnessPenalties > 0) {
        parts += "${point.freshnessPenalties} freshness"
    }
    return when {
        parts.isNotEmpty() -> parts.joinToString(" • ")
        point.delta != 0 -> "Wallet adjustment"
        else -> "No wallet movement"
    }
}

private fun tokenTrendDirection(delta: Int): ImageVector = when {
    delta > 0 -> Icons.Rounded.KeyboardArrowUp
    delta < 0 -> Icons.Rounded.KeyboardArrowDown
    else -> Icons.Rounded.QueryStats
}

private fun tokenTrendColor(delta: Int, palette: TokenWalletPalette): Color = when {
    delta > 0 -> palette.positive
    delta < 0 -> palette.negative
    else -> palette.coin
}

@Composable
private fun readableTextColorFor(background: Color): Color {
    return if (background.luminance() < 0.34f) {
        MaterialTheme.colorScheme.onSurface
    } else {
        LocalUiColors.current.inkOnLightSurface
    }
}

@Composable
private fun readableMutedTextColorFor(background: Color): Color {
    val primary = readableTextColorFor(background)
    val alpha = if (background.luminance() < 0.34f) 0.78f else 0.72f
    return primary.copy(alpha = alpha)
}

private data class ToneChipColors(
    val container: Color,
    val content: Color,
    val border: Color,
)

@Composable
private fun toneChipColors(
    tint: Color,
    base: Color = MaterialTheme.colorScheme.surface,
    defaultOverlayAlpha: Float = if (LocalToastLiftIsDarkTheme.current) 0.22f else 0.16f,
): ToneChipColors {
    val overlayAlpha = if (tint.alpha < 0.999f) tint.alpha else defaultOverlayAlpha
    val opaqueTint = tint.copy(alpha = 1f)
    val container = opaqueTint.copy(alpha = overlayAlpha).compositeOver(base)
    return ToneChipColors(
        container = container,
        content = readableTextColorFor(container),
        border = opaqueTint.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.38f else 0.22f).compositeOver(base),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToastLiftFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val surface = MaterialTheme.colorScheme.surface
    val unselected = toneChipColors(
        tint = MaterialTheme.colorScheme.surfaceVariant,
        base = surface,
        defaultOverlayAlpha = if (LocalToastLiftIsDarkTheme.current) 0.92f else 1f,
    )
    val selectedColors = toneChipColors(
        tint = MaterialTheme.colorScheme.primaryContainer,
        base = surface,
        defaultOverlayAlpha = if (LocalToastLiftIsDarkTheme.current) 0.82f else 1f,
    )
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.58f else 0.34f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.54f else 0.28f)
    }
    FilterChip(
        modifier = modifier,
        selected = selected,
        onClick = onClick,
        enabled = enabled,
        label = label,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = unselected.container,
            labelColor = unselected.content,
            iconColor = unselected.content,
            selectedContainerColor = selectedColors.container,
            selectedLabelColor = selectedColors.content,
            selectedLeadingIconColor = selectedColors.content,
            selectedTrailingIconColor = selectedColors.content,
        ),
        border = BorderStroke(1.dp, borderColor),
    )
}

internal enum class TodayProgramActionConfirmation {
    SkipSession,
    PauseProgram,
    EndProgram,
}

internal data class ActionConfirmationContent(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val isDestructive: Boolean,
)

internal fun programActionConfirmationContent(
    action: TodayProgramActionConfirmation,
    nextSession: PlannedSession?,
): ActionConfirmationContent {
    return when (action) {
        TodayProgramActionConfirmation.SkipSession -> {
            val sessionLabel = nextSession?.let { "Week ${it.weekNumber} Day ${it.dayIndex + 1}" }
            ActionConfirmationContent(
                title = if (sessionLabel != null) "Skip $sessionLabel?" else "Skip this session?",
                message = "This marks the session skipped and shifts a small amount of volume onto the next planned session.",
                confirmLabel = "Skip session",
                isDestructive = true,
            )
        }

        TodayProgramActionConfirmation.PauseProgram -> ActionConfirmationContent(
            title = "Pause program?",
            message = "Your next session stays saved. When you resume, a lighter re-entry session is inserted ahead of the block.",
            confirmLabel = "Pause program",
            isDestructive = false,
        )

        TodayProgramActionConfirmation.EndProgram -> ActionConfirmationContent(
            title = "End program?",
            message = "This marks the current program complete and removes it from Today. Your workout history stays intact.",
            confirmLabel = "End program",
            isDestructive = true,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ToastLiftModalBottomSheet(
    onDismissRequest: () -> Unit,
    skipPartiallyExpanded: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val debugSurface = LocalActivity.current
        ?.intent
        ?.getStringExtra(EXTRA_DEBUG_SURFACE)
    val forceExpandedForDebugSurface = debugSurface?.startsWith("sheet.", ignoreCase = true) == true
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = skipPartiallyExpanded || forceExpandedForDebugSurface,
    )
    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismissRequest,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        SheetSystemBarAppearanceEffect()
        content()
    }
}

@Composable
private fun ProtectWorkInProgressBackGesture(enabled: Boolean = true) {
    BackHandler(enabled = enabled, onBack = {})
}

@Composable
private fun SheetSystemBarAppearanceEffect() {
    val view = LocalView.current
    val isDarkTheme = LocalToastLiftIsDarkTheme.current

    DisposableEffect(view, isDarkTheme) {
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val controller = dialogWindow?.let { WindowCompat.getInsetsController(it, view) }
        val previousLightStatusBars = controller?.isAppearanceLightStatusBars
        val previousLightNavigationBars = controller?.isAppearanceLightNavigationBars

        if (controller != null) {
            controller.isAppearanceLightStatusBars = !isDarkTheme
            controller.isAppearanceLightNavigationBars = !isDarkTheme
        }

        onDispose {
            if (controller != null) {
                previousLightStatusBars?.let { controller.isAppearanceLightStatusBars = it }
                previousLightNavigationBars?.let { controller.isAppearanceLightNavigationBars = it }
            }
        }
    }
}

private fun ThemePreference.label(): String = when (this) {
    ThemePreference.Dark -> "Dark"
    ThemePreference.Light -> "Light"
    ThemePreference.System -> "Use device"
}

private fun SmartPickerMuscleBodyFilter.label(): String = when (this) {
    SmartPickerMuscleBodyFilter.ALL -> "All"
    SmartPickerMuscleBodyFilter.UPPER -> "Upper"
    SmartPickerMuscleBodyFilter.LOWER -> "Lower"
    SmartPickerMuscleBodyFilter.CORE -> "Core"
}

private val weeklyFrequencyOptionValues = (MIN_WEEKLY_FREQUENCY..MAX_WEEKLY_FREQUENCY).map(Int::toString)
private val weeklySessionCountOptions = (MIN_WEEKLY_FREQUENCY..MAX_WEEKLY_FREQUENCY).toList()

private fun compactSplitLabel(name: String): String = when (name) {
    "Push Pull Legs" -> "PPL"
    else -> name
}

internal fun snackbarDurationFor(message: String): SnackbarDuration = when (message) {
    PROFILE_SAVED_MESSAGE -> SnackbarDuration.Short
    else -> SnackbarDuration.Short
}

internal fun snackbarMessages(messages: Flow<String?>): Flow<String> = messages.filterNotNull()

private fun String.isDebugProfileSurface(): Boolean =
    equals("profile", ignoreCase = true) ||
        equals("profile.main", ignoreCase = true) ||
        isDebugDeleteDataSurface() ||
        debugEquipmentSheetModeNameOrNull() != null

private fun String.isDebugLibrarySurface(): Boolean =
    equals("library", ignoreCase = true) ||
        equals("explore.library", ignoreCase = true) ||
        isDebugLibraryFilterSurface()

private fun String?.historyDestinationOrNull(): String? {
    return when (this?.lowercase()) {
        "history", "history.dashboard" -> "dashboard"
        "history.workouts" -> "workouts"
        "history.stats" -> "stats"
        "history.milestones" -> "milestones"
        "history.streak" -> "streak"
        "history.calendar" -> "calendar"
        "history.weekly-muscles" -> "weekly-muscles"
        "history.token-balance" -> "token-balance"
        "history.bounty-cards" -> "bounty-cards"
        else -> null
    }
}

private fun String?.isDebugLibraryFilterSurface(): Boolean =
    equals("sheet.library_filters", ignoreCase = true)

private fun String?.isDebugActiveWorkoutDetailsSurface(): Boolean =
    equals("sheet.active_workout_details", ignoreCase = true)

private fun String?.isDebugActiveSessionFiltersSurface(): Boolean =
    equals("sheet.active_session_filters", ignoreCase = true)

private fun String?.isDebugActiveWorkoutOverviewSurface(): Boolean =
    equals("active.workout_overview", ignoreCase = true)

private fun String?.isDebugExerciseDetailSurface(): Boolean =
    equals("sheet.exercise_detail", ignoreCase = true)

private fun String?.isDebugExerciseDescriptionSurface(): Boolean =
    equals("sheet.exercise_description", ignoreCase = true)

private fun String?.isDebugManualBuilderSurface(): Boolean =
    equals("sheet.manual_builder", ignoreCase = true)

private fun String?.isDebugGeneratedSwapSurface(): Boolean =
    equals("sheet.generated_workout_swap", ignoreCase = true)

private fun String?.isDebugDeleteDataSurface(): Boolean =
    equals("sheet.profile_delete_data", ignoreCase = true)

private fun String?.isDebugTopLevelSheetSurface(): Boolean =
    when (this?.lowercase()) {
        "sheet.exercise_family",
        "sheet.exercise_history",
        "sheet.exercise_videos",
        "sheet.history_detail",
        "sheet.skipped_exercise_feedback",
        "sheet.program_setup",
        "sheet.sfr_debrief",
        "sheet.checkpoint_review",
        -> true
        else -> false
    }

private fun String?.debugEquipmentSheetModeNameOrNull(): String? =
    when (this?.lowercase()) {
        "sheet.profile_equipment_home" -> "home"
        "sheet.profile_equipment_gym" -> "gym"
        else -> null
    }

internal fun workoutDurationValidationMessage(input: String): String? {
    if (input.isBlank()) {
        return "Enter a duration from $MIN_WORKOUT_DURATION_MINUTES to $MAX_WORKOUT_DURATION_MINUTES minutes."
    }
    val minutes = input.toIntOrNull()
        ?: return "Enter whole minutes only."
    return if (isValidWorkoutDurationMinutes(minutes)) {
        null
    } else {
        "Enter a duration from $MIN_WORKOUT_DURATION_MINUTES to $MAX_WORKOUT_DURATION_MINUTES minutes."
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToastLiftApp(
    viewModel: ToastLiftViewModel,
    selectedTabOverride: MainTab? = null,
    themePreferenceOverride: ThemePreference? = null,
    completionReceiptDebugLaunch: CompletionReceiptDebugLaunch? = null,
    debugSurfaceOverride: String? = null,
) {
    val state = viewModel.uiState
    val featureConfig = viewModel.featureConfig
    val availableTabs = featureConfig.mainTabs()
    val requestedTab = selectedTabOverride ?: state.selectedTab
    val displayedTab = requestedTab.takeIf { it in availableTabs } ?: availableTabs.first()
    val effectiveThemePreference = themePreferenceOverride ?: state.themePreference
    val debugHistoryDestination = debugSurfaceOverride.historyDestinationOrNull()
    val snackbars = remember { SnackbarHostState() }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val latestMessage = rememberUpdatedState(state.message)
    val latestPendingExport = rememberUpdatedState(state.pendingPersonalDataExport)
    val latestPendingWorkoutShare = rememberUpdatedState(state.pendingWorkoutShare)
    var isGenerateFullscreenFlow by remember { mutableStateOf(false) }
    var isTodayFullscreenFlow by remember { mutableStateOf(false) }
    var isProfileHiddenScreen by remember { mutableStateOf(false) }
    var isLibraryHiddenScreen by remember { mutableStateOf(false) }
    val historyNavigationState = rememberHistoryNavigationState()
    val createExportDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val export = latestPendingExport.value ?: return@rememberLauncherForActivityResult
        if (uri == null) {
            viewModel.cancelPendingPersonalDataExport()
            return@rememberLauncherForActivityResult
        }
        coroutineScope.launch(Dispatchers.IO) {
            runCatching {
                val output = context.contentResolver.openOutputStream(uri)
                    ?: error("Could not open export destination.")
                output.bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.write(export.contents)
                }
            }.onSuccess {
                viewModel.completePendingPersonalDataExport()
            }.onFailure {
                viewModel.failPendingPersonalDataExport()
            }
        }
    }
    val openImportDocument = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        coroutineScope.launch(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
                    ?: error("Could not open the selected backup.")
            }.onSuccess(viewModel::importPersonalData)
                .onFailure(viewModel::reportPersonalDataImportReadFailure)
        }
    }

    LaunchedEffect(Unit) {
        snackbarMessages(snapshotFlow { latestMessage.value }).collectLatest { message ->
            snackbars.currentSnackbarData?.dismiss()
            snackbars.showSnackbar(
                message = message,
                duration = snackbarDurationFor(message),
            )
            if (viewModel.uiState.message == message) {
                viewModel.dismissMessage()
            }
        }
    }

    LaunchedEffect(state.pendingPersonalDataExport?.fileName) {
        state.pendingPersonalDataExport?.let { export ->
            createExportDocument.launch(export.fileName)
        }
    }

    LaunchedEffect(state.pendingWorkoutShare?.requestId) {
        val share = latestPendingWorkoutShare.value ?: return@LaunchedEffect
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = share.mimeType
                putExtra(Intent.EXTRA_SUBJECT, share.subject)
                putExtra(Intent.EXTRA_TEXT, share.contents)
            }
            context.startActivity(Intent.createChooser(intent, share.chooserTitle))
            viewModel.completePendingWorkoutShare()
        } catch (_: ActivityNotFoundException) {
            viewModel.failPendingWorkoutShare()
        }
    }

    LaunchedEffect(selectedTabOverride, state.selectedTab) {
        if (selectedTabOverride != null && state.selectedTab != selectedTabOverride) {
            viewModel.selectTab(selectedTabOverride)
        }
    }

    LaunchedEffect(themePreferenceOverride, state.themePreference) {
        if (themePreferenceOverride != null && state.themePreference != themePreferenceOverride) {
            viewModel.setThemePreference(themePreferenceOverride)
        }
    }

    LaunchedEffect(completionReceiptDebugLaunch) {
        completionReceiptDebugLaunch?.let { launch ->
            viewModel.applyDebugReceiptLaunch(launch)
        }
    }

    LaunchedEffect(debugSurfaceOverride) {
        debugSurfaceOverride?.let { surface ->
            isProfileHiddenScreen = surface.isDebugProfileSurface()
            isLibraryHiddenScreen = surface.isDebugLibrarySurface()
        }
    }

    LaunchedEffect(state.libraryNavigationRevision) {
        if (state.libraryNavigationRevision > 0L) {
            isProfileHiddenScreen = false
            isLibraryHiddenScreen = true
            historyNavigationState.destination = "dashboard"
        }
    }

    LaunchedEffect(debugSurfaceOverride, state.libraryResults) {
        if (
            debugSurfaceOverride.isDebugExerciseDetailSurface() &&
            state.selectedExerciseDetail == null &&
            state.libraryResults.isNotEmpty()
        ) {
            viewModel.showExerciseDetail(state.libraryResults.first().id)
        }
    }

    LaunchedEffect(debugSurfaceOverride, state.libraryResults, state.history) {
        if (
            debugSurfaceOverride?.startsWith("sheet.", ignoreCase = true) == true ||
            debugSurfaceOverride.equals("active.exercise_logging", ignoreCase = true) ||
            debugSurfaceOverride.equals("active.workout_overview", ignoreCase = true)
        ) {
            viewModel.openDebugSheetSurface(debugSurfaceOverride)
        }
    }

    LaunchedEffect(debugHistoryDestination, state.history) {
        if (debugHistoryDestination != null) {
            viewModel.openDebugHistorySurface(debugSurfaceOverride)
        }
    }

    ToastLiftTheme(themePreference = effectiveThemePreference) {
        CompositionLocalProvider(
            LocalExerciseFamilyEnabled provides featureConfig.library.exerciseFamily,
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            DopamineBackdrop()
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Transparent,
            ) {
            when {
                state.isLoading -> LoadingScreen()
                state.profile == null -> OnboardingScreen(
                    state = state,
                    viewModel = viewModel,
                    features = featureConfig,
                    onImportPersonalData = { openImportDocument.launch(arrayOf("application/json")) },
                )
                state.activeSession != null -> ActiveSessionScreen(
                    state = state,
                    allowCustomExercises = featureConfig.global.customExercises,
                    allowAiSearch = featureConfig.aiEnabled && featureConfig.library.aiSearch,
                    session = requireNotNull(state.activeSession),
                    exerciseDetailsById = state.activeSessionExerciseDetailsById,
                    trainingFreshness = state.trainingFreshness,
                    snackbarHostState = snackbars,
                    selectedExerciseIndex = state.activeSessionExerciseIndex,
                    activeSessionAddExerciseVisible = state.activeSessionAddExerciseVisible,
                    customExerciseDraft = state.customExerciseDraft,
                    onOpenExercise = viewModel::openSessionExercise,
                    onShowExerciseDetail = viewModel::showExerciseDetail,
                    onOpenExerciseHistory = viewModel::openExerciseHistory,
                    onCloseExercise = viewModel::closeSessionExercise,
                    onPickNextExercise = viewModel::pickNextSessionExercise,
                    onOpenAddExercise = viewModel::openActiveSessionAddExercise,
                    onOpenFreshnessTargetPicker = viewModel::openActiveSessionAddExerciseForFreshnessMuscle,
                    onOpenMuscleTargetPicker = viewModel::openActiveSessionAddExerciseForMuscleTarget,
                    onOpenManualAddExercise = viewModel::openManualActiveSessionExercisePicker,
                    onOpenGeneratedAddExercise = viewModel::openGeneratedActiveSessionExercisePicker,
                    onCloseAddExercise = viewModel::closeActiveSessionAddExercise,
                    onToggleAddExerciseSearch = viewModel::toggleLibrarySearch,
                    onAddExerciseQueryChange = viewModel::updateLibraryQuery,
                    onToggleAddExerciseFavoritesOnly = viewModel::toggleLibraryFavoritesOnly,
                    onToggleAddExerciseEquipmentFilter = viewModel::toggleLibraryEquipmentFilter,
                    onToggleAddExerciseEquipmentLocationFilter = viewModel::toggleLibraryEquipmentLocationFilter,
                    onToggleAddExerciseTargetMuscleFilter = viewModel::toggleLibraryTargetMuscleFilter,
                    onToggleAddExercisePrimeMoverFilter = viewModel::toggleLibraryPrimeMoverFilter,
                    onToggleAddExerciseFreshnessMuscleFilter = viewModel::toggleLibraryFreshnessMuscleFilter,
                    onToggleAddExerciseMuscleTargetBucketFilter = viewModel::toggleLibraryMuscleTargetBucketFilter,
                    onToggleAddExerciseMuscleTargetSubcategoryFilter = viewModel::toggleLibraryMuscleTargetSubcategoryFilter,
                    onToggleAddExerciseRecommendationBiasFilter = viewModel::toggleLibraryRecommendationBiasFilter,
                    onToggleAddExerciseLoggedHistoryFilter = viewModel::toggleLibraryLoggedHistoryFilter,
                    onClearAddExerciseFilters = viewModel::clearLibraryFilters,
                    onClearAddExerciseFreshnessMuscleFilters = viewModel::clearLibraryFreshnessMuscleFilters,
                    onClearAddExerciseMuscleTargetFilters = viewModel::clearLibraryMuscleTargetFilters,
                    onShowAddExerciseDetail = viewModel::showExerciseDetail,
                    onRunAiSearch = viewModel::runExerciseAiSearch,
                    onClearAiSearch = viewModel::clearExerciseAiSearch,
                    onOpenCustomExercise = viewModel::openCustomExerciseFlow,
                    onCloseCustomExercise = viewModel::closeCustomExerciseFlow,
                    onCustomExerciseDraftChange = viewModel::updateCustomExerciseDraft,
                    onCustomExerciseNameChange = viewModel::updateCustomExerciseName,
                    onGenerateCustomExercise = viewModel::generateCustomExerciseDetails,
                    onAddExerciseToExistingTemplate = viewModel::addExerciseToExistingTemplate,
                    onCreateTemplateFromExercise = viewModel::createTemplateFromExercise,
                    onAddExercises = viewModel::addExercisesToActiveSession,
                    onAddGeneratedExercise = viewModel::addGeneratedExerciseToActiveSession,
                    onPickAgainGeneratedExercise = viewModel::pickAgainGeneratedActiveSessionExercise,
                    onUseExistingExercise = viewModel::useExistingExerciseFromCustomFlow,
                    onSaveCustomExercise = viewModel::saveCustomExercise,
                    onPendingSelectionConsumed = viewModel::clearPendingAddExercisePickerSelection,
                    onValueChange = viewModel::updateSessionValue,
                    onWorkUnitValueChange = viewModel::updateSessionWorkUnitValue,
                    onApplyWeightToNextIncompleteSet = viewModel::applyWeightToNextIncompleteSet,
                    onToggleComplete = viewModel::toggleSessionSetComplete,
                    onAddSet = viewModel::addSessionSet,
                    onDeleteSet = viewModel::deleteSessionSet,
                    onDeleteExercise = viewModel::removeSessionExercise,
                    onLogSet = viewModel::logNextSessionSet,
                    onLogAllSets = viewModel::logAllSessionSets,
                    onCancelRestTimer = viewModel::cancelRestTimer,
                    onDismissRestTimer = viewModel::dismissFinishedRestTimer,
                    onTogglePauseSession = viewModel::toggleSessionPause,
                    onUpdateIntensityCategory = viewModel::updateActiveSessionIntensityCategory,
                    onUpdateExerciseRir = viewModel::updateSessionExerciseRepsInReserve,
                    onFinishExercise = viewModel::finishSessionExercise,
                    onCompleteSession = viewModel::completeSession,
                    onCancel = viewModel::cancelSession,
                    debugSurfaceOverride = debugSurfaceOverride,
                )
                else -> {
                    Scaffold(
                        containerColor = Color.Transparent,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        snackbarHost = { SnackbarHost(snackbars) },
                        bottomBar = {
                            if (!isTodayFullscreenFlow && !isGenerateFullscreenFlow && !isProfileHiddenScreen && !isLibraryHiddenScreen) {
                                // DESIGN.md §5 custom Bottom Bar (replaces NavigationBar):
                                // floating pill, 3 icon-only tabs.
                                ToastLiftBottomBar(
                                    selectedTab = displayedTab,
                                    tabs = availableTabs,
                                    onSelectTab = viewModel::selectTab,
                                )
                            }
                        },
                    ) { padding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.background)
                                .padding(padding)
                                .then(
                                    if (!isTodayFullscreenFlow && !isGenerateFullscreenFlow) {
                                        Modifier.statusBarsPadding()
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            AnimatedContent(
                                targetState = displayedTab,
                                transitionSpec = {
                                    slideInHorizontally(
                                        initialOffsetX = { it / 6 },
                                        animationSpec = tween(280, easing = FastOutSlowInEasing),
                                    ) + fadeIn(animationSpec = tween(220)) togetherWith
                                        slideOutHorizontally(
                                            targetOffsetX = { -it / 8 },
                                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                                        ) + fadeOut(animationSpec = tween(180))
                                },
                                label = "main-tab-transition",
                            ) { tab ->
                                    if (isProfileHiddenScreen) {
                                        BackHandler { isProfileHiddenScreen = false }
                                    ProfileScreen(
                                        state = state,
                                        viewModel = viewModel,
                                        features = featureConfig,
                                        onImportPersonalData = { openImportDocument.launch(arrayOf("application/json")) },
                                        debugSurfaceOverride = debugSurfaceOverride,
                                    )
                                } else if (isLibraryHiddenScreen) {
                                    BackHandler { isLibraryHiddenScreen = false }
                                    LibraryScreen(
                                        state = state,
                                        features = featureConfig,
                                        onToggleSearch = viewModel::toggleLibrarySearch,
                                        onQueryChange = viewModel::updateLibraryQuery,
                                        onToggleFavoritesOnly = viewModel::toggleLibraryFavoritesOnly,
                                        onToggleEquipmentFilter = viewModel::toggleLibraryEquipmentFilter,
                                        onToggleEquipmentLocationFilter = viewModel::toggleLibraryEquipmentLocationFilter,
                                        onToggleTargetMuscleFilter = viewModel::toggleLibraryTargetMuscleFilter,
                                        onTogglePrimeMoverFilter = viewModel::toggleLibraryPrimeMoverFilter,
                                        onToggleFreshnessMuscleFilter = viewModel::toggleLibraryFreshnessMuscleFilter,
                                        onToggleMuscleTargetBucketFilter = viewModel::toggleLibraryMuscleTargetBucketFilter,
                                        onToggleMuscleTargetSubcategoryFilter = viewModel::toggleLibraryMuscleTargetSubcategoryFilter,
                                        onToggleRecommendationBiasFilter = viewModel::toggleLibraryRecommendationBiasFilter,
                                        onToggleLoggedHistoryFilter = viewModel::toggleLibraryLoggedHistoryFilter,
                                        onClearFreshnessMuscleFilters = viewModel::clearLibraryFreshnessMuscleFilters,
                                        onClearMuscleTargetFilters = viewModel::clearLibraryMuscleTargetFilters,
                                        onClearFilters = viewModel::clearLibraryFilters,
                                        onDiscoverExercises = viewModel::generateExerciseDiscovery,
                                        onClearExerciseDiscovery = viewModel::clearExerciseDiscovery,
                                        onRunAiSearch = viewModel::runExerciseAiSearch,
                                        onClearAiSearch = viewModel::clearExerciseAiSearch,
                                        onShowDetail = viewModel::showExerciseDetail,
                                        onAddToBuilder = viewModel::addExerciseToBuilder,
                                        onAddToMyPlan = viewModel::addExerciseToGeneratedWorkout,
                                        onExploreFamily = viewModel::openExerciseFamily,
                                        onToggleFavorite = viewModel::toggleFavorite,
                                        onOpenExerciseHistory = viewModel::openExerciseHistory,
                                        onOpenExerciseVideos = viewModel::openExerciseVideos,
                                        onAddExerciseToExistingTemplate = viewModel::addExerciseToExistingTemplate,
                                        onCreateTemplateFromExercise = viewModel::createTemplateFromExercise,
                                        onOpenCustomExercise = viewModel::openCustomExerciseForLibrary,
                                        onCloseCustomExercise = viewModel::closeCustomExerciseFlow,
                                        onCustomExerciseDraftChange = viewModel::updateCustomExerciseDraft,
                                        onCustomExerciseNameChange = viewModel::updateCustomExerciseName,
                                        onGenerateCustomExercise = viewModel::generateCustomExerciseDetails,
                                        onUseExistingExercise = viewModel::useExistingExerciseFromCustomFlow,
                                        onSaveCustomExercise = viewModel::saveCustomExercise,
                                        onBack = { isLibraryHiddenScreen = false },
                                        debugSurfaceOverride = debugSurfaceOverride,
                                    )
                                } else when (tab) {
                                    // Home owns today's plan/program surface. Generate
                                    // now lives in its own main tab.
                                    MainTab.Home -> {
                                        if (isGenerateFullscreenFlow) {
                                            BackHandler { isGenerateFullscreenFlow = false }
                                            GenerateScreen(
                                                templates = viewModel.exerciseTemplates,
                                                generateForDay = viewModel::generateForDay,
                                                onProgressWorkout = viewModel::openHistoryWorkout,
                                                state = state,
                                                features = featureConfig,
                                                onGenerate = viewModel::generateWorkout,
                                                onSwapGenerated = viewModel::swapGeneratedWorkoutToFocus,
                                                onStartGenerated = viewModel::startGeneratedWorkout,
                                                onSaveGenerated = viewModel::saveGeneratedTemplate,
                                                onShowExerciseDetail = viewModel::showExerciseDetail,
                                                onRemoveGeneratedExercise = viewModel::removeGeneratedExercise,
                                                onAddExercisesToGeneratedWorkout = viewModel::addExercisesToGeneratedWorkout,
                                                onRunAiSearch = viewModel::runExerciseAiSearch,
                                                onClearAiSearch = viewModel::clearExerciseAiSearch,
                                                onOpenExerciseHistory = viewModel::openExerciseHistory,
                                                onOpenExerciseVideos = viewModel::openExerciseVideos,
                                                onLibraryQueryChange = viewModel::updateLibraryQuery,
                                                onToggleLibrarySearch = viewModel::toggleLibrarySearch,
                                                onToggleLibraryFavoritesOnly = viewModel::toggleLibraryFavoritesOnly,
                                                onToggleLibraryEquipmentFilter = viewModel::toggleLibraryEquipmentFilter,
                                                onToggleLibraryEquipmentLocationFilter = viewModel::toggleLibraryEquipmentLocationFilter,
                                                onToggleLibraryTargetMuscleFilter = viewModel::toggleLibraryTargetMuscleFilter,
                                                onToggleLibraryPrimeMoverFilter = viewModel::toggleLibraryPrimeMoverFilter,
                                                onToggleLibraryFreshnessMuscleFilter = viewModel::toggleLibraryFreshnessMuscleFilter,
                                                onToggleLibraryMuscleTargetBucketFilter = viewModel::toggleLibraryMuscleTargetBucketFilter,
                                                onToggleLibraryMuscleTargetSubcategoryFilter = viewModel::toggleLibraryMuscleTargetSubcategoryFilter,
                                                onToggleLibraryRecommendationBiasFilter = viewModel::toggleLibraryRecommendationBiasFilter,
                                                onToggleLibraryLoggedHistoryFilter = viewModel::toggleLibraryLoggedHistoryFilter,
                                                onClearLibraryFreshnessMuscleFilters = viewModel::clearLibraryFreshnessMuscleFilters,
                                                onClearLibraryMuscleTargetFilters = viewModel::clearLibraryMuscleTargetFilters,
                                                onClearLibraryFilters = viewModel::clearLibraryFilters,
                                                onOpenCustomExerciseForGeneratedWorkout = viewModel::openCustomExerciseForGeneratedWorkout,
                                                onOpenCustomExerciseForBuilder = viewModel::openCustomExerciseForBuilder,
                                                onCloseCustomExercise = viewModel::closeCustomExerciseFlow,
                                                onCustomExerciseDraftChange = viewModel::updateCustomExerciseDraft,
                                                onCustomExerciseNameChange = viewModel::updateCustomExerciseName,
                                                onGenerateCustomExercise = viewModel::generateCustomExerciseDetails,
                                                onUseExistingExercise = viewModel::useExistingExerciseFromCustomFlow,
                                                onSaveCustomExercise = viewModel::saveCustomExercise,
                                                onPendingSelectionConsumed = viewModel::clearPendingAddExercisePickerSelection,
                                                onAddExerciseToExistingTemplate = viewModel::addExerciseToExistingTemplate,
                                                onCreateTemplateFromExercise = viewModel::createTemplateFromExercise,
                                                onManualNameChange = viewModel::updateManualWorkoutName,
                                                onManualIntensityCategoryChange = viewModel::updateManualWorkoutIntensityCategory,
                                                onRemoveManualExercise = viewModel::removeBuilderExercise,
                                                onAddExercisesToBuilder = viewModel::addExercisesToBuilder,
                                                onStartManualWorkout = viewModel::startManualWorkout,
                                                onSaveManualTemplate = viewModel::saveManualTemplate,
                                                onFullscreenFlowChange = { isGenerateFullscreenFlow = it },
                                            )
                                        } else {
                                            TodayScreen(
                                                state = state,
                                                features = featureConfig,
                                                onGenerate = {
                                                    viewModel.selectTab(MainTab.Generate)
                                                    viewModel.generateWorkout()
                                                },
                                                onOpenGenerate = {
                                                    viewModel.selectTab(MainTab.Generate)
                                                    viewModel.generateWorkout()
                                                },
                                                onStartFreshnessReEntry = viewModel::startFreshnessReEntryWorkout,
                                                onStartTemplate = viewModel::startTemplate,
                                                onEditTemplate = viewModel::editTemplate,
                                                onRenameTemplate = viewModel::renameTemplate,
                                                onDeleteTemplate = viewModel::deleteTemplate,
                                                onTemplateNameChange = viewModel::updateTodayTemplateName,
                                                onRemoveTemplateExercise = viewModel::removeTodayTemplateExercise,
                                                onAddExercisesToTemplate = viewModel::addExercisesToTodayTemplate,
                                                onRunAiSearch = viewModel::runExerciseAiSearch,
                                                onClearAiSearch = viewModel::clearExerciseAiSearch,
                                                onSaveTemplateEdits = viewModel::saveTodayTemplate,
                                                onSaveFilteredTemplate = viewModel::saveTodayTemplateAs,
                                                onStartEditedTemplate = viewModel::startTodayTemplateWorkout,
                                                onStartFilteredTemplate = viewModel::startTodayTemplateViewWorkout,
                                                onCloseTemplateEditor = viewModel::closeTodayTemplateEditor,
                                                onLibraryQueryChange = viewModel::updateLibraryQuery,
                                                onToggleLibrarySearch = viewModel::toggleLibrarySearch,
                                                onToggleLibraryFavoritesOnly = viewModel::toggleLibraryFavoritesOnly,
                                                onToggleLibraryEquipmentFilter = viewModel::toggleLibraryEquipmentFilter,
                                                onToggleLibraryEquipmentLocationFilter = viewModel::toggleLibraryEquipmentLocationFilter,
                                                onToggleLibraryTargetMuscleFilter = viewModel::toggleLibraryTargetMuscleFilter,
                                                onToggleLibraryPrimeMoverFilter = viewModel::toggleLibraryPrimeMoverFilter,
                                                onToggleLibraryFreshnessMuscleFilter = viewModel::toggleLibraryFreshnessMuscleFilter,
                                                onToggleLibraryMuscleTargetBucketFilter = viewModel::toggleLibraryMuscleTargetBucketFilter,
                                                onToggleLibraryMuscleTargetSubcategoryFilter = viewModel::toggleLibraryMuscleTargetSubcategoryFilter,
                                                onToggleLibraryRecommendationBiasFilter = viewModel::toggleLibraryRecommendationBiasFilter,
                                                onToggleLibraryLoggedHistoryFilter = viewModel::toggleLibraryLoggedHistoryFilter,
                                                onClearLibraryFreshnessMuscleFilters = viewModel::clearLibraryFreshnessMuscleFilters,
                                                onClearLibraryMuscleTargetFilters = viewModel::clearLibraryMuscleTargetFilters,
                                                onClearLibraryFilters = viewModel::clearLibraryFilters,
                                                onShowExerciseDetail = viewModel::showExerciseDetail,
                                                onOpenCustomExercise = viewModel::openCustomExerciseForTodayTemplate,
                                                onCloseCustomExercise = viewModel::closeCustomExerciseFlow,
                                                onCustomExerciseDraftChange = viewModel::updateCustomExerciseDraft,
                                                onCustomExerciseNameChange = viewModel::updateCustomExerciseName,
                                                onGenerateCustomExercise = viewModel::generateCustomExerciseDetails,
                                                onUseExistingExercise = viewModel::useExistingExerciseFromCustomFlow,
                                                onSaveCustomExercise = viewModel::saveCustomExercise,
                                                onPendingSelectionConsumed = viewModel::clearPendingAddExercisePickerSelection,
                                                onAddExerciseToExistingTemplate = viewModel::addExerciseToExistingTemplate,
                                                onCreateTemplateFromExercise = viewModel::createTemplateFromExercise,
                                                onAddWorkoutExerciseToExistingTemplate = viewModel::addWorkoutExerciseToExistingTemplate,
                                                onCreateTemplateFromWorkoutExercise = viewModel::createTemplateFromWorkoutExercise,
                                                onAddTemplateExerciseToBuilder = viewModel::addWorkoutExerciseToBuilder,
                                                onAddTemplateExerciseToMyPlan = viewModel::addWorkoutExerciseToGeneratedWorkout,
                                                onOpenExerciseFamily = viewModel::openExerciseFamily,
                                                onToggleFavorite = viewModel::toggleFavorite,
                                                onOpenExerciseHistory = viewModel::openExerciseHistory,
                                                onOpenExerciseVideos = viewModel::openExerciseVideos,
                                                onOpenHistoryWorkout = viewModel::openHistoryWorkout,
                                                onViewReceipt = viewModel::openHistoryReceipt,
                                                onRestoreAbandonedWorkout = viewModel::restoreAbandonedWorkout,
                                                onFullscreenFlowChange = { isTodayFullscreenFlow = it },
                                                onShowProgramSetup = viewModel::showProgramSetup,
                                                onRealizeSession = { viewModel.realizeNextSession(state.programReadiness) },
                                                onSkipSession = { state.nextPlannedSession?.id?.let { viewModel.skipPlannedSession(it) } },
                                                onUnskipSession = viewModel::unskipMostRecentSession,
                                                onPauseProgram = viewModel::pauseProgram,
                                                onResumeProgram = viewModel::resumeProgram,
                                                onEndProgram = { state.activeProgram?.id?.let { viewModel.endProgram(it) } },
                                                onUpdateReadiness = viewModel::updateReadiness,
                                                onRunCheckpoint = viewModel::runPendingCheckpoint,
                                                onTrainingFreshnessFilterChange = viewModel::setTrainingFreshnessFilter,
                                                onTrainingFreshnessSortChange = viewModel::setTrainingFreshnessSort,
                                                onOpenLibraryFreshnessMuscle = viewModel::openLibraryForFreshnessMuscle,
                                            )
                                        }
                                    }

                                    MainTab.Generate -> {
                                        GenerateScreen(
                                            templates = viewModel.exerciseTemplates,
                                            generateForDay = viewModel::generateForDay,
                                            onProgressWorkout = viewModel::openHistoryWorkout,
                                            state = state,
                                            features = featureConfig,
                                            onGenerate = viewModel::generateWorkout,
                                            onSwapGenerated = viewModel::swapGeneratedWorkoutToFocus,
                                            onStartGenerated = viewModel::startGeneratedWorkout,
                                            onSaveGenerated = viewModel::saveGeneratedTemplate,
                                            onShowExerciseDetail = viewModel::showExerciseDetail,
                                            onRemoveGeneratedExercise = viewModel::removeGeneratedExercise,
                                            onAddExercisesToGeneratedWorkout = viewModel::addExercisesToGeneratedWorkout,
                                            onRunAiSearch = viewModel::runExerciseAiSearch,
                                            onClearAiSearch = viewModel::clearExerciseAiSearch,
                                            onOpenExerciseHistory = viewModel::openExerciseHistory,
                                            onOpenExerciseVideos = viewModel::openExerciseVideos,
                                            onLibraryQueryChange = viewModel::updateLibraryQuery,
                                            onToggleLibrarySearch = viewModel::toggleLibrarySearch,
                                            onToggleLibraryFavoritesOnly = viewModel::toggleLibraryFavoritesOnly,
                                            onToggleLibraryEquipmentFilter = viewModel::toggleLibraryEquipmentFilter,
                                            onToggleLibraryEquipmentLocationFilter = viewModel::toggleLibraryEquipmentLocationFilter,
                                            onToggleLibraryTargetMuscleFilter = viewModel::toggleLibraryTargetMuscleFilter,
                                            onToggleLibraryPrimeMoverFilter = viewModel::toggleLibraryPrimeMoverFilter,
                                            onToggleLibraryFreshnessMuscleFilter = viewModel::toggleLibraryFreshnessMuscleFilter,
                                            onToggleLibraryMuscleTargetBucketFilter = viewModel::toggleLibraryMuscleTargetBucketFilter,
                                            onToggleLibraryMuscleTargetSubcategoryFilter = viewModel::toggleLibraryMuscleTargetSubcategoryFilter,
                                            onToggleLibraryRecommendationBiasFilter = viewModel::toggleLibraryRecommendationBiasFilter,
                                            onToggleLibraryLoggedHistoryFilter = viewModel::toggleLibraryLoggedHistoryFilter,
                                            onClearLibraryFreshnessMuscleFilters = viewModel::clearLibraryFreshnessMuscleFilters,
                                            onClearLibraryMuscleTargetFilters = viewModel::clearLibraryMuscleTargetFilters,
                                            onClearLibraryFilters = viewModel::clearLibraryFilters,
                                            onOpenCustomExerciseForGeneratedWorkout = viewModel::openCustomExerciseForGeneratedWorkout,
                                            onOpenCustomExerciseForBuilder = viewModel::openCustomExerciseForBuilder,
                                            onCloseCustomExercise = viewModel::closeCustomExerciseFlow,
                                            onCustomExerciseDraftChange = viewModel::updateCustomExerciseDraft,
                                            onCustomExerciseNameChange = viewModel::updateCustomExerciseName,
                                            onGenerateCustomExercise = viewModel::generateCustomExerciseDetails,
                                            onUseExistingExercise = viewModel::useExistingExerciseFromCustomFlow,
                                            onSaveCustomExercise = viewModel::saveCustomExercise,
                                            onPendingSelectionConsumed = viewModel::clearPendingAddExercisePickerSelection,
                                            onAddExerciseToExistingTemplate = viewModel::addExerciseToExistingTemplate,
                                            onCreateTemplateFromExercise = viewModel::createTemplateFromExercise,
                                            onManualNameChange = viewModel::updateManualWorkoutName,
                                            onManualIntensityCategoryChange = viewModel::updateManualWorkoutIntensityCategory,
                                            onRemoveManualExercise = viewModel::removeBuilderExercise,
                                            onAddExercisesToBuilder = viewModel::addExercisesToBuilder,
                                            onStartManualWorkout = viewModel::startManualWorkout,
                                            onSaveManualTemplate = viewModel::saveManualTemplate,
                                            onFullscreenFlowChange = { isGenerateFullscreenFlow = it },
                                            debugSurfaceOverride = debugSurfaceOverride,
                                        )
                                    }

                                    // 3rd nav tab shows History directly; Library lives in GlobalOverflowMenu.
                                    MainTab.Explore -> {
                                        LaunchedEffect(debugHistoryDestination) {
                                            debugHistoryDestination?.let { destination ->
                                                historyNavigationState.destination = destination
                                            }
                                        }
                                        LaunchedEffect(debugHistoryDestination, state.history) {
                                            if (debugHistoryDestination != "calendar") return@LaunchedEffect
                                            val latestWorkoutDate = state.history
                                                .mapNotNull { historyStartedLocalDate(it) }
                                                .maxOrNull()
                                                ?: return@LaunchedEffect
                                            val latestDateKey = latestWorkoutDate.toString()
                                            val weekPages = buildHistoryCalendarWeekPages(state.history)
                                            val monthPages = buildHistoryCalendarMonthPages(state.history)
                                            historyNavigationState.calendarModeName = HistoryCalendarMode.Week.name
                                            historyNavigationState.selectedWeekDateKey = latestDateKey
                                            historyNavigationState.selectedMonthDateKey = latestDateKey
                                            historyNavigationState.calendarWeekPage = weekPages.indexOfFirst { page ->
                                                page.days.any { day -> day.date == latestWorkoutDate }
                                            }.takeIf { it >= 0 }
                                            historyNavigationState.calendarMonthPage = monthPages.indexOfFirst { page ->
                                                page.weeks.flatten().any { cell -> cell.date == latestWorkoutDate && cell.isInMonth }
                                            }.takeIf { it >= 0 }
                                        }
                                        HistoryScreen(
                                            navigationState = historyNavigationState,
                                            features = featureConfig,
                                            profile = state.profile,
                                            history = state.history,
                                            bountyCards = state.bountyCards,
                                            historyWorkoutMetrics = state.historyWorkoutMetrics,
                                            tokenBalanceTrend = state.tokenBalanceTrend,
                                            weeklyMuscleTargets = state.weeklyMuscleTargets,
                                            topExercise = state.historyTopExercise,
                                            topEquipment = state.historyTopEquipment,
                                            strengthScore = state.historyStrengthScore,
                                            strengthHorizon = state.historyStrengthHorizon,
                                            historicalMuscleInsights = state.historicalMuscleInsights,
                                            historicalMovementInsights = state.historicalMovementInsights,
                                            onOpenWorkout = viewModel::openHistoryWorkout,
                                            onShareWorkout = viewModel::prepareHistoryWorkoutShare,
                                            onDeleteWorkout = viewModel::deleteHistoryWorkout,
                                            onOpenLibraryMuscleTarget = viewModel::openLibraryForMuscleTarget,
                                            onOpenExerciseHistory = viewModel::openExerciseHistory,
                                        )
                                    }
                                }
                            }
                            if (!isTodayFullscreenFlow && !isGenerateFullscreenFlow) {
                                GlobalOverflowMenu(
                                    onOpenProfile = {
                                        isLibraryHiddenScreen = false
                                        isProfileHiddenScreen = true
                                    },
                                    onOpenLibrary = {
                                        isProfileHiddenScreen = false
                                        isLibraryHiddenScreen = true
                                    },
                                    onSaveProfile = (viewModel::saveProfile).takeIf { isProfileHiddenScreen },
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 4.dp, end = 20.dp),
                                )
                            }
                        }
                    }
                }
            }

            state.selectedExerciseDetail?.let { detail ->
                ExerciseDetailSheet(
                    detail = detail,
                    profile = state.profile,
                    isGeneratingDescription = state.generatingExerciseDescriptionId == detail.summary.id,
                    forceExpanded = debugSurfaceOverride.isDebugExerciseDetailSurface() ||
                        debugSurfaceOverride.isDebugExerciseDescriptionSurface(),
                    openDescriptionInitially = debugSurfaceOverride.isDebugExerciseDescriptionSurface(),
                    onDismiss = viewModel::dismissExerciseDetail,
                    onGenerateDescription = { viewModel.generateExerciseDescription(detail.summary.id) },
                    recommendationBias = state.recommendationBiasByExerciseId[detail.summary.id] ?: detail.summary.recommendationBias,
                    onSetRecommendationBias = { bias ->
                        viewModel.setRecommendationBias(
                            exerciseId = detail.summary.id,
                            selectedBias = bias,
                            currentBias = state.recommendationBiasByExerciseId[detail.summary.id] ?: detail.summary.recommendationBias,
                        )
                    },
                    onResetRecommendationPreferenceScore = { viewModel.resetRecommendationPreferenceScore(detail.summary) },
                    onToggleFavorite = { viewModel.toggleFavorite(detail.summary) },
                    onOpenExerciseHistory = { viewModel.openExerciseHistory(detail.summary.id, detail.summary.name) },
                    onSaveExerciseNote = { note -> viewModel.saveExerciseNote(detail.summary, note) },
                    onSaveExerciseVideoLink = { linkId, label, url ->
                        viewModel.saveExerciseVideoLink(detail.summary, linkId, label, url)
                    },
                    onDeleteExerciseVideoLink = { linkId -> viewModel.deleteExerciseVideoLink(detail.summary, linkId) },
                    onAddToBuilder = { viewModel.addExerciseToBuilder(detail.summary) },
                    onExploreFamily = { viewModel.openExerciseFamily(detail.summary) },
                    onAddToMyPlan = if (state.generatedWorkout != null) {
                        { viewModel.addExerciseToGeneratedWorkout(detail.summary) }
                    } else {
                        null
                    },
                    aiSearchQueryToSave = state.exerciseAiSearchResult
                        ?.takeIf { result -> result.matches.any { it.exercise.id == detail.summary.id } }
                        ?.query,
                    onSaveSynonym = { synonym -> viewModel.saveExerciseSynonym(detail.summary.id, synonym) },
                )
            }
            if (featureConfig.library.exerciseFamily && (
                state.selectedExerciseFamily != null ||
                state.exerciseFamilyLoadingSeed != null ||
                state.exerciseFamilyError != null
            )) {
                ExerciseFamilySheet(
                    family = state.selectedExerciseFamily,
                    loadingSeed = state.exerciseFamilyLoadingSeed,
                    errorMessage = state.exerciseFamilyError,
                    trail = state.exerciseFamilyTrail,
                    templates = state.templates,
                    templateExerciseIds = effectiveTemplateExerciseIds(state),
                    onDismiss = viewModel::dismissExerciseFamily,
                    onRetry = viewModel::retryExerciseFamily,
                    onBack = viewModel::goBackExerciseFamily,
                    onExplore = viewModel::exploreExerciseFamily,
                    onShowDetail = { exerciseId ->
                        viewModel.dismissExerciseFamily()
                        viewModel.showExerciseDetail(exerciseId)
                    },
                    onAddToBuilder = viewModel::addExerciseToBuilder,
                    onAddToMyPlan = viewModel::addExerciseToGeneratedWorkout,
                    onToggleFavorite = viewModel::toggleFavorite,
                    onOpenExerciseHistory = viewModel::openExerciseHistory,
                    onOpenExerciseVideos = viewModel::openExerciseVideos,
                    onAddExerciseToExistingTemplate = viewModel::addExerciseToExistingTemplate,
                    onCreateTemplateFromExercise = viewModel::createTemplateFromExercise,
                )
            }
            state.selectedExerciseHistory?.let { detail ->
                val liveSessionExercise = state.activeSession?.exercises?.firstOrNull {
                    it.exerciseId == detail.exerciseId
                }
                ExerciseHistorySheet(
                    detail = detail,
                    trend = state.selectedExerciseTrend?.takeIf { it.exerciseId == detail.exerciseId },
                    sparkline = state.exerciseSparklinesById[detail.exerciseId],
                    liveExercise = liveSessionExercise,
                    viewMode = state.exerciseHistoryViewMode,
                    onSelectViewMode = viewModel::setExerciseHistoryViewMode,
                    birdsEyeSortOrder = state.exerciseHistoryBirdsEyeSortOrder,
                    onToggleBirdsEyeSortOrder = viewModel::toggleExerciseHistoryBirdsEyeSortOrder,
                    onTogglePrOnly = viewModel::setExerciseHistoryPrOnly,
                    onSelectIntensityFilter = viewModel::setExerciseHistoryIntensityFilter,
                    onDismiss = viewModel::closeExerciseHistory,
                )
            }
            state.selectedExerciseVideos?.let { detail ->
                ExerciseVideosSheet(detail = detail, onDismiss = viewModel::closeExerciseVideos)
            }
            state.selectedHistoryDetail?.let { detail ->
                HistoryDetailSheet(
                    detail = detail,
                    showAbFlags = state.profile?.historyWorkoutAbFlagsVisible == true,
                    canSaveToTemplate = featureConfig.generate.exerciseTemplates &&
                        featureConfig.generate.adHocGenerator &&
                        viewModel.exerciseTemplates.completedWorkoutHasTemplateSource,
                    onSaveToTemplate = { viewModel.openSaveCompletedWorkoutToTemplate(detail.id) },
                    onDismiss = viewModel::closeHistoryWorkout,
                    onViewReceipt = { viewModel.openHistoryReceipt(detail.id) },
                    onReuseWorkout = { mode -> viewModel.reuseHistoryWorkout(detail.id, mode) },
                    onDeleteWorkout = { viewModel.deleteHistoryWorkout(detail.id) },
                    onShowExerciseDetail = viewModel::showExerciseDetail,
                    onOpenExerciseHistory = viewModel::openExerciseHistory,
                    onOpenExerciseVideos = viewModel::openExerciseVideos,
                )
            }
            SaveChangesToTemplateDialog(
                controller = viewModel.exerciseTemplates,
                onMessage = viewModel::notifyTemplateMessage,
            )
            if (state.activeSession == null) state.skippedExerciseFeedbackPrompt?.let { prompt ->
                SkippedExerciseFeedbackSheet(
                    prompt = prompt,
                    onDismiss = viewModel::dismissSkippedExerciseFeedbackPrompt,
                    onDislikeExercise = viewModel::markSkippedExerciseAsDisliked,
                )
            }

            // ── Program overlays ──
            if (featureConfig.global.workoutPrograms && featureConfig.home.programs && state.showProgramSetup) {
                ProgramSetupScreen(
                    draft = state.programSetupDraft,
                    splitPrograms = state.splitPrograms,
                    onDraftChange = viewModel::updateProgramSetupDraft,
                    onStart = { viewModel.startProgram(state.programSetupDraft) },
                    onDismiss = viewModel::dismissProgramSetup,
                )
            }
            if (featureConfig.global.workoutPrograms && featureConfig.home.programs && state.showCheckpointReview && state.checkpointResult != null) {
                CheckpointReviewSheet(
                    result = state.checkpointResult,
                    onAccept = viewModel::dismissCheckpointReview,
                    onAcceptEvolution = viewModel::acceptEvolutionSuggestion,
                    onDismiss = viewModel::dismissCheckpointReview,
                )
            }
            if (featureConfig.global.workoutPrograms && featureConfig.home.programs && state.showSfrDebrief) {
                SfrDebriefSheet(
                    exercises = state.sfrDebriefExercises,
                    onSubmit = viewModel::submitSfrFeedback,
                    onDismiss = viewModel::dismissSfrDebrief,
                )
            }
            if (featureConfig.global.workoutPrograms && featureConfig.home.programs && state.showProgramWrapUp) {
                ProgramWrapUpScreen(
                    onStartNext = {
                        viewModel.dismissProgramWrapUp()
                        viewModel.showProgramSetup()
                    },
                    onDismiss = viewModel::dismissProgramWrapUp,
                )
            }
            state.revealedBountyCard?.let { card ->
                BountyCardRevealOverlay(
                    card = card,
                    onDismiss = viewModel::dismissBountyCardReveal,
                )
            }
            state.completionReceipt?.let { receipt ->
                CompletionReceiptScreen(
                    receipt = receipt,
                    onDismiss = viewModel::dismissCompletionReceipt,
                    onShare = viewModel::shareVisibleCompletionReceipt,
                    onTagProgramFeel = viewModel::tagCompletionReceiptProgramFeel,
                    onTagFriction = viewModel::tagCompletionReceiptFriction,
                )
            }
            }
        }
        }
    }
}

@Composable
private fun LoadingScreen() {
    val pulse = rememberInfiniteTransition(label = "loading-pulse")
        .animateFloat(
            initialValue = 0.55f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "loading-alpha",
        )
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        FeatureCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = pulse.value)) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SkeletonLine(width = 220.dp, height = 28.dp)
                SkeletonLine(width = 180.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    SkeletonBlock(88.dp, 40.dp)
                    SkeletonBlock(88.dp, 40.dp)
                }
            }
        }
        repeat(3) {
            FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = pulse.value)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkeletonLine(width = 140.dp, height = 22.dp)
                    SkeletonLine(width = 200.dp)
                    SkeletonLine(width = 260.dp)
                }
            }
        }
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun ActiveBountyCardStrip(bounty: ActiveWorkoutBounty) {
    val accent = bountyRarityAccent(bounty.rarity)
    val isDark = LocalToastLiftIsDarkTheme.current
    val base = MaterialTheme.colorScheme.surface
    // Opaque tinted container: composite the accent over a solid surface so the
    // workout list never bleeds through the card. The accent shows up only in the
    // border/icon/text, not as a translucent body.
    val containerColor = accent.color.copy(alpha = if (isDark) 0.18f else 0.12f).compositeOver(base)
    val iconTileColor = accent.color.copy(alpha = if (isDark) 0.22f else 0.16f).compositeOver(base)
    var expanded by remember(bounty.bountyId) { mutableStateOf(false) }
    FeatureCard(
        containerColor = containerColor,
        border = BorderStroke(1.dp, accent.color.copy(alpha = if (isDark) 0.55f else 0.42f)),
        modifier = Modifier.clickable { expanded = !expanded },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(iconTileColor)
                        .border(1.dp, accent.color.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(bountyFamilyIcon(bounty.family)),
                        contentDescription = null,
                        tint = accent.color,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        MiniTag(bounty.rarity.label, accent = accent.color.copy(alpha = if (isDark) 0.22f else 0.16f))
                        if (bounty.targetSetNumber != null) {
                            MiniTag("Set ${bounty.targetSetNumber}", accent = MaterialTheme.colorScheme.surfaceVariant)
                        }
                    }
                    Text(
                        bounty.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        bounty.guidance,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        bounty.proofPrompt,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = accent.color,
                    )
                }
            }
            if (expanded) {
                Text(
                    bounty.flavorText,
                    style = MaterialTheme.typography.bodySmall,
                    fontStyle = FontStyle.Italic,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Tap to collapse",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    "Tap for details",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BountyCardRevealOverlay(
    card: EarnedBountyCard,
    onDismiss: () -> Unit,
) {
    BackHandler(onBack = onDismiss)
    val haptics = LocalHapticFeedback.current
    val scale = remember { Animatable(0.6f) }
    LaunchedEffect(card.cardId, card.bountyId) {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        )
    }
    // Hosted in a Dialog so the scrim is the same theme-aware Material3 dim used by
    // the app's AlertDialog / ModalBottomSheet — no pure-black overlay in light mode.
    // The card itself stays fully opaque (see BountyCollectibleCard).
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .semantics {
                    role = Role.Button
                    contentDescription = "Bounty card earned. ${card.title}. ${card.proofLine}. Tap back to workout."
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 18.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniTag("Bounty Cashed", accent = bountyRarityAccent(card.rarity).color)
                    Text(
                        "Card Earned",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        color = Color.White,
                    )
                }
                BountyCollectibleCard(
                    card = card,
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .height(460.dp)
                        .graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                        },
                )
                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(0.82f),
                ) {
                    Text("Back to workout")
                }
            }
        }
    }
}

@Composable
private fun BountyCollectibleCard(
    card: EarnedBountyCard,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val accent = bountyRarityAccent(card.rarity)
    val isDark = LocalToastLiftIsDarkTheme.current
    val surface = MaterialTheme.colorScheme.surface
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val shape = RoundedCornerShape(if (compact) 8.dp else 14.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        // Fully opaque: composite accent over a solid surface so the
                        // black scrim never shows through the card body.
                        accent.color.copy(alpha = if (isDark) 0.42f else 0.28f).compositeOver(surface),
                        surface,
                        surfaceVariant,
                    ),
                ),
            )
            .border(if (compact) 1.dp else 2.dp, accent.color, shape)
            .padding(if (compact) 10.dp else 14.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    card.title,
                    modifier = Modifier.weight(1f),
                    style = if (compact) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Black,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                MiniTag(card.rarity.label, accent = accent.color)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(if (compact) 6.dp else 10.dp))
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                accent.color.copy(alpha = 0.34f).compositeOver(surface),
                                accent.color.copy(alpha = 0.16f).compositeOver(surface),
                                surface,
                            ),
                        ),
                    )
                    .border(1.dp, accent.color.copy(alpha = 0.40f).compositeOver(surface), RoundedCornerShape(if (compact) 6.dp else 10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(bountyFamilyIcon(card.family)),
                    contentDescription = null,
                    tint = accent.color,
                    modifier = Modifier.size(if (compact) 52.dp else 112.dp),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                MiniTag(card.family.label, accent = MaterialTheme.colorScheme.surfaceVariant)
                MiniTag(card.resolutionScope.label, accent = MaterialTheme.colorScheme.surfaceVariant)
            }
            Text(
                card.proofLine,
                style = if (compact) MaterialTheme.typography.bodySmall else MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (!compact) {
                Text(
                    card.flavorText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun bountyRarityAccent(rarity: BountyCardRarity): GlowAccent = when (rarity) {
    // Ascending warmth/vibrancy; red is reserved for the rarest tier so it reads
    // as "legendary" rather than a mid-workout danger signal.
    BountyCardRarity.CHALK -> amethystAccent
    BountyCardRarity.STEEL -> surgeAccent
    BountyCardRarity.EMBER -> heatAccent
    BountyCardRarity.GOLD -> momentumAccent
    BountyCardRarity.PRISM -> emberAccent
}

private fun bountyFamilyIcon(family: BountyCardFamily): Int = when (family) {
    BountyCardFamily.CLOSEOUT -> R.drawable.ic_trophy
    BountyCardFamily.REST_WINDOW -> R.drawable.ic_timer
    BountyCardFamily.CONTINUITY -> R.drawable.ic_settings
    BountyCardFamily.CONSISTENCY -> R.drawable.ic_target
    BountyCardFamily.HONESTY -> R.drawable.ic_settings
}

@Composable
private fun DopamineBackdrop() {
    // Minimal single radial glow — replaces the three overlapping gradient blobs
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(200.dp)
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.04f),
                        Color.Transparent,
                    ),
                    radius = 800f,
                ),
            ),
    )
}

@Composable
private fun OnboardingScreen(
    state: AppUiState,
    viewModel: ToastLiftViewModel,
    features: AppFeatureConfig,
    onImportPersonalData: () -> Unit,
) {
    val programsEnabled = features.global.workoutPrograms && features.profile.programSettings
    ProfileEditor(
        title = "Build your ToastLift profile",
        subtitle = if (programsEnabled) {
            "Choose a split program, then configure Home and Gym in bottom sheets instead of one endless form."
        } else {
            "Set a few defaults, then let the generator create your next workout."
        },
        draft = state.onboardingDraft,
        smartPickerTargetOptions = state.smartPickerTargetOptions,
        splitPrograms = state.splitPrograms.takeIf { programsEnabled }.orEmpty(),
        locationModes = state.locationModes,
        equipmentOptions = state.equipmentOptions,
        equipmentByLocation = state.equipmentByLocation,
        onDraftChange = viewModel::updateOnboardingDraft,
        onToggleEquipment = viewModel::toggleEquipment,
        onSave = viewModel::saveProfile,
        onImportPersonalData = onImportPersonalData,
        saveLabel = "Finish setup",
        showProgramSettings = programsEnabled,
        showSmartPickerTarget = features.profile.smartPickerTarget,
    )
}

@Composable
private fun TodayScreen(
    state: AppUiState,
    features: AppFeatureConfig,
    onGenerate: () -> Unit,
    onOpenGenerate: () -> Unit,
    onStartFreshnessReEntry: () -> Unit,
    onStartTemplate: (Long) -> Unit,
    onEditTemplate: (Long) -> Unit,
    onRenameTemplate: (Long, String) -> Unit,
    onDeleteTemplate: (Long) -> Unit,
    onTemplateNameChange: (String) -> Unit,
    onRemoveTemplateExercise: (Long) -> Unit,
    onAddExercisesToTemplate: (List<ExerciseSummary>) -> Unit,
    onRunAiSearch: () -> Unit,
    onClearAiSearch: () -> Unit,
    onSaveTemplateEdits: () -> Unit,
    onSaveFilteredTemplate: (String, List<WorkoutExercise>) -> Unit,
    onStartEditedTemplate: () -> Unit,
    onStartFilteredTemplate: (List<WorkoutExercise>) -> Unit,
    onCloseTemplateEditor: () -> Unit,
    onLibraryQueryChange: (String) -> Unit,
    onToggleLibrarySearch: () -> Unit,
    onToggleLibraryFavoritesOnly: () -> Unit,
    onToggleLibraryEquipmentFilter: (String) -> Unit,
    onToggleLibraryEquipmentLocationFilter: (LibraryEquipmentLocation?) -> Unit,
    onToggleLibraryTargetMuscleFilter: (String) -> Unit,
    onToggleLibraryPrimeMoverFilter: (String) -> Unit,
    onToggleLibraryFreshnessMuscleFilter: (String) -> Unit,
    onToggleLibraryMuscleTargetBucketFilter: (String) -> Unit,
    onToggleLibraryMuscleTargetSubcategoryFilter: (String) -> Unit,
    onToggleLibraryRecommendationBiasFilter: (RecommendationBias) -> Unit,
    onToggleLibraryLoggedHistoryFilter: () -> Unit,
    onClearLibraryFreshnessMuscleFilters: () -> Unit,
    onClearLibraryMuscleTargetFilters: () -> Unit,
    onClearLibraryFilters: () -> Unit,
    onShowExerciseDetail: (Long) -> Unit,
    onOpenCustomExercise: () -> Unit,
    onCloseCustomExercise: () -> Unit,
    onCustomExerciseDraftChange: (CustomExerciseDraft) -> Unit,
    onCustomExerciseNameChange: (String) -> Unit,
    onGenerateCustomExercise: () -> Unit,
    onUseExistingExercise: (ExerciseSummary) -> Unit,
    onSaveCustomExercise: () -> Unit,
    onPendingSelectionConsumed: () -> Unit,
    onAddExerciseToExistingTemplate: (Long, ExerciseSummary) -> Unit,
    onCreateTemplateFromExercise: (String, ExerciseSummary) -> Unit,
    onAddWorkoutExerciseToExistingTemplate: (Long, WorkoutExercise) -> Unit,
    onCreateTemplateFromWorkoutExercise: (String, WorkoutExercise) -> Unit,
    onAddTemplateExerciseToBuilder: (WorkoutExercise) -> Unit,
    onAddTemplateExerciseToMyPlan: (WorkoutExercise) -> Unit,
    onOpenExerciseFamily: (Long) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onOpenExerciseVideos: (Long, String) -> Unit,
    onOpenHistoryWorkout: (Long) -> Unit,
    onViewReceipt: (Long) -> Unit,
    onRestoreAbandonedWorkout: () -> Unit,
    onFullscreenFlowChange: (Boolean) -> Unit,
    onShowProgramSetup: () -> Unit,
    onRealizeSession: () -> Unit,
    onSkipSession: () -> Unit,
    onUnskipSession: () -> Unit,
    onPauseProgram: () -> Unit,
    onResumeProgram: () -> Unit,
    onEndProgram: () -> Unit,
    onUpdateReadiness: ((dev.toastlabs.toastlift.data.ReadinessContext) -> dev.toastlabs.toastlift.data.ReadinessContext) -> Unit,
    onRunCheckpoint: () -> Unit,
    onTrainingFreshnessFilterChange: (TrainingFreshnessFilter) -> Unit,
    onTrainingFreshnessSortChange: (TrainingFreshnessSort) -> Unit,
    onOpenLibraryFreshnessMuscle: (String, String) -> Unit,
) {
    var renameTarget by remember { mutableStateOf<TemplateSummary?>(null) }
    var deleteTarget by remember { mutableStateOf<TemplateSummary?>(null) }
    var pendingProgramAction by remember { mutableStateOf<TodayProgramActionConfirmation?>(null) }
    var showTemplateAddScreen by remember { mutableStateOf(false) }
    var showTrainingFreshnessDashboard by remember { mutableStateOf(false) }
    var showTemplatesListScreen by remember { mutableStateOf(false) }
    val profile = state.profile
    val templates = state.templates
    val history = state.history
    val totalMinutes = history.sumOf { it.durationSeconds } / 60

    LaunchedEffect(showTemplateAddScreen, state.todayEditingTemplateId) {
        onFullscreenFlowChange(showTemplateAddScreen || state.todayEditingTemplateId != null)
    }

    DisposableEffect(Unit) {
        onDispose { onFullscreenFlowChange(false) }
    }

    if (showTemplateAddScreen && state.todayEditingTemplateId != null) {
        AddExercisesFlowScreen(
            state = state,
            onPendingSelectionConsumed = onPendingSelectionConsumed,
            onDismiss = { showTemplateAddScreen = false },
            onConfirmAdd = { selected ->
                showTemplateAddScreen = false
                onAddExercisesToTemplate(selected)
            },
            onQueryChange = onLibraryQueryChange,
            onToggleSearch = onToggleLibrarySearch,
            onToggleFavoritesOnly = onToggleLibraryFavoritesOnly,
            onToggleEquipmentFilter = onToggleLibraryEquipmentFilter,
            onToggleEquipmentLocationFilter = onToggleLibraryEquipmentLocationFilter,
            onToggleTargetMuscleFilter = onToggleLibraryTargetMuscleFilter,
            onTogglePrimeMoverFilter = onToggleLibraryPrimeMoverFilter,
            onToggleFreshnessMuscleFilter = onToggleLibraryFreshnessMuscleFilter,
            onToggleMuscleTargetBucketFilter = onToggleLibraryMuscleTargetBucketFilter,
            onToggleMuscleTargetSubcategoryFilter = onToggleLibraryMuscleTargetSubcategoryFilter,
            onToggleRecommendationBiasFilter = onToggleLibraryRecommendationBiasFilter,
            onToggleLoggedHistoryFilter = onToggleLibraryLoggedHistoryFilter,
            onClearFreshnessMuscleFilters = onClearLibraryFreshnessMuscleFilters,
            onClearMuscleTargetFilters = onClearLibraryMuscleTargetFilters,
            onClearFilters = onClearLibraryFilters,
            onShowDetail = onShowExerciseDetail,
            onOpenCustomExercise = onOpenCustomExercise,
            onCloseCustomExercise = onCloseCustomExercise,
            onCustomExerciseDraftChange = onCustomExerciseDraftChange,
            onCustomExerciseNameChange = onCustomExerciseNameChange,
            onGenerateCustomExercise = onGenerateCustomExercise,
            onUseExistingExercise = onUseExistingExercise,
            onSaveCustomExercise = onSaveCustomExercise,
            onAddExerciseToExistingTemplate = onAddExerciseToExistingTemplate,
            onCreateTemplateFromExercise = onCreateTemplateFromExercise,
            onRunAiSearch = onRunAiSearch,
            onClearAiSearch = onClearAiSearch,
            allowCustomExercises = features.global.customExercises && features.library.customExercises,
            allowAiSearch = features.aiEnabled && features.library.aiSearch,
        )
        return
    }

    val homeVisibility = remember(features) { resolveHomeFeatureVisibility(features) }

    if (homeVisibility.trainingFreshness && showTrainingFreshnessDashboard && state.trainingFreshness != null) {
        TrainingFreshnessDashboardScreen(
            summary = state.trainingFreshness,
            filter = state.trainingFreshnessFilter,
            sort = state.trainingFreshnessSort,
            onFilterChange = onTrainingFreshnessFilterChange,
            onSortChange = onTrainingFreshnessSortChange,
            onOpenLibraryFreshnessMuscle = onOpenLibraryFreshnessMuscle,
            onBack = { showTrainingFreshnessDashboard = false },
        )
        return
    }

    if (homeVisibility.useMinimalLayout) {
        MinimalTodayScreen(
            state = state,
            showAdHocGenerator = homeVisibility.adHocGenerator,
            showTrainingFreshness = homeVisibility.trainingFreshness,
            showCompletionReceipt = homeVisibility.completionReceipt,
            onGenerate = onGenerate,
            onStartFreshnessReEntry = onStartFreshnessReEntry,
            onOpenFreshness = { showTrainingFreshnessDashboard = true },
            onViewReceipt = onViewReceipt,
            onRestoreAbandonedWorkout = onRestoreAbandonedWorkout,
        )
        return
    }

    if (homeVisibility.templates) state.todayEditingTemplateId?.let { templateId ->
        TodayTemplateEditorScreen(
            templateId = templateId,
            title = state.todayEditingTemplateName,
            items = state.todayEditingTemplateItems,
            templates = state.templates,
            templateExerciseIds = effectiveTemplateExerciseIds(state),
            recommendationBiasByExerciseId = state.recommendationBiasByExerciseId,
            hasMyPlan = state.generatedWorkout != null,
            onBack = onCloseTemplateEditor,
            onTitleChange = onTemplateNameChange,
            onRemoveExercise = onRemoveTemplateExercise,
            onAddExercise = { showTemplateAddScreen = true },
            onSaveTemplate = onSaveTemplateEdits,
            onSaveFilteredTemplate = onSaveFilteredTemplate,
            onStartWorkout = onStartEditedTemplate,
            onStartFilteredWorkout = onStartFilteredTemplate,
            onShowExerciseDetail = onShowExerciseDetail,
            onOpenExerciseHistory = onOpenExerciseHistory,
            onOpenExerciseVideos = onOpenExerciseVideos,
            onOpenExerciseFamily = onOpenExerciseFamily,
            onToggleFavorite = onToggleFavorite,
            onAddToBuilder = onAddTemplateExerciseToBuilder,
            onAddToMyPlan = onAddTemplateExerciseToMyPlan,
            onAddToExistingTemplate = onAddWorkoutExerciseToExistingTemplate,
            onCreateTemplateFromExercise = onCreateTemplateFromWorkoutExercise,
        )
        return
    }

    if (homeVisibility.templates && showTemplatesListScreen) {
        TodayTemplatesListScreen(
            templates = templates,
            onBack = { showTemplatesListScreen = false },
            onStartTemplate = onStartTemplate,
            onEditTemplate = onEditTemplate,
            onRenameTemplate = { renameTarget = it },
            onDeleteTemplate = { deleteTarget = it },
        )
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
        if (homeVisibility.programs && state.activeProgram != null && state.programOverview != null) {
            // ── Active Program UI ──
            ProgramOverviewCard(
                overview = state.programOverview,
                status = state.activeProgram.status,
                onPauseProgram = { pendingProgramAction = TodayProgramActionConfirmation.PauseProgram },
                onResumeProgram = onResumeProgram,
                onEndProgram = { pendingProgramAction = TodayProgramActionConfirmation.EndProgram },
            )
            if (homeVisibility.trainingFreshness) {
                state.freshnessReEntry?.let { reEntry ->
                    FreshnessReEntryCard(
                        state = reEntry,
                        onStart = onStartFreshnessReEntry,
                        onOpenFreshness = { showTrainingFreshnessDashboard = true },
                    )
                }
                state.trainingFreshness?.let { freshness ->
                    TrainingFreshnessCard(
                        summary = freshness,
                        onOpen = { showTrainingFreshnessDashboard = true },
                    )
                }
            }
            if (homeVisibility.completionReceipt) {
                TodayCompletionFeedbackSection(
                    variant = state.todayCompletionFeedbackVariant,
                    completion = state.todayWorkoutCompletion,
                    recap = state.todayReceiptRecap,
                    onViewReceipt = onViewReceipt,
                )
            }
            if (homeVisibility.dailyCoach) {
                state.dailyCoachMessage?.let { coach ->
                    DailyCoachCard(message = coach)
                }
            }
            state.nextPlannedSession?.coachBrief?.let { brief ->
                CoachBriefCard(brief = brief)
            }
            if (state.activeProgram.status == ProgramStatus.ACTIVE) {
                ReadinessChipRow(
                    readiness = state.programReadiness,
                    onUpdateReadiness = onUpdateReadiness,
                )
                state.nextPlannedSession?.let { session ->
                    PlannedSessionCard(
                        session = session,
                        exercises = state.nextSessionExercises,
                        onStart = onRealizeSession,
                        onSkip = { pendingProgramAction = TodayProgramActionConfirmation.SkipSession },
                        recoverableSkippedSession = state.recoverableSkippedSession,
                        onUnskip = onUnskipSession,
                    )
                }
            } else {
                FeatureCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Program paused", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Your next session is saved. Resume when you want the lighter re-entry workout inserted ahead of the block.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            state.programProgress?.let { progress ->
                ProgramProgressCard(summary = progress)
            }
            if (state.pendingCheckpoint != null && state.activeProgram.status == ProgramStatus.ACTIVE) {
                OutlinedButton(
                    onClick = onRunCheckpoint,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Review checkpoint")
                }
            }
            if (homeVisibility.adHocGenerator) {
                TextButton(onClick = onGenerate) {
                    Text("Generate a one-off workout")
                }
            }
            TodaySecondarySections(
                profile = profile,
                templates = templates,
                history = history,
                totalMinutes = totalMinutes,
                abandonedWorkout = state.abandonedWorkout,
                hasActiveProgram = true,
                showAdHocGenerator = homeVisibility.adHocGenerator,
                showManualBuilder = homeVisibility.manualBuilderEntry,
                showTemplates = homeVisibility.templates,
                showRecoveryStory = homeVisibility.recoveryStory,
                onGenerate = onGenerate,
                onOpenGenerate = onOpenGenerate,
                onStartTemplate = onStartTemplate,
                onEditTemplate = onEditTemplate,
                onRenameTemplate = { renameTarget = it },
                onDeleteTemplate = { deleteTarget = it },
                onOpenTemplates = { showTemplatesListScreen = true },
                onOpenHistoryWorkout = onOpenHistoryWorkout,
                onRestoreAbandonedWorkout = onRestoreAbandonedWorkout,
            )
        } else {
            // ── Standard Today UI ──
            val reEntry = state.freshnessReEntry.takeIf { homeVisibility.trainingFreshness }
            if (reEntry != null) {
                FreshnessReEntryCard(
                    state = reEntry,
                    onStart = onStartFreshnessReEntry,
                    onOpenFreshness = { showTrainingFreshnessDashboard = true },
                )
            } else if (homeVisibility.adHocGenerator || homeVisibility.manualBuilderEntry) {
                RichHeroCard(
                    eyebrow = "My Plan",
                    title = profile?.goal ?: "Build your next workout",
                    subtitle = profile?.let { "${it.durationMinutes} min • ${it.weeklyFrequency} days/week • ${it.experience}" }
                        ?: "Adaptive sessions tuned to your recent work.",
                ) {
                    Text("Quick start a generated session or jump into the builder.")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        if (homeVisibility.adHocGenerator) {
                            Button(onClick = onGenerate) { Text("Generate") }
                        }
                        if (homeVisibility.manualBuilderEntry) {
                            OutlinedButton(onClick = onOpenGenerate) { Text("Builder") }
                        }
                    }
                }
            }
            if (homeVisibility.trainingFreshness) {
                state.trainingFreshness?.let { freshness ->
                    TrainingFreshnessCard(
                        summary = freshness,
                        onOpen = { showTrainingFreshnessDashboard = true },
                    )
                }
            }
            if (homeVisibility.completionReceipt) {
                TodayCompletionFeedbackSection(
                    variant = state.todayCompletionFeedbackVariant,
                    completion = state.todayWorkoutCompletion,
                    recap = state.todayReceiptRecap,
                    onViewReceipt = onViewReceipt,
                )
            }
            if (homeVisibility.dailyCoach) {
                state.dailyCoachMessage?.let { coach ->
                    DailyCoachCard(message = coach)
                }
            }

            if (homeVisibility.programs) {
                ProgramLaunchCard(
                    profile = profile,
                    onStartProgram = onShowProgramSetup,
                )
            }
            TodaySecondarySections(
                profile = profile,
                templates = templates,
                history = history,
                totalMinutes = totalMinutes,
                abandonedWorkout = state.abandonedWorkout,
                hasActiveProgram = false,
                showAdHocGenerator = homeVisibility.adHocGenerator,
                showManualBuilder = homeVisibility.manualBuilderEntry,
                showTemplates = homeVisibility.templates,
                showRecoveryStory = homeVisibility.recoveryStory,
                onGenerate = onGenerate,
                onOpenGenerate = onOpenGenerate,
                onStartTemplate = onStartTemplate,
                onEditTemplate = onEditTemplate,
                onRenameTemplate = { renameTarget = it },
                onDeleteTemplate = { deleteTarget = it },
                onOpenTemplates = { showTemplatesListScreen = true },
                onOpenHistoryWorkout = onOpenHistoryWorkout,
                onRestoreAbandonedWorkout = onRestoreAbandonedWorkout,
            )
        }
        }
    }

    renameTarget?.let { template ->
        TemplateNameDialog(
            title = "Rename template",
            initialValue = template.name,
            confirmLabel = "Save",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                onRenameTemplate(template.id, name)
            },
        )
    }

    deleteTarget?.let { template ->
        ConfirmActionDialog(
            title = "Delete template?",
            message = "This removes ${template.name} from Today.",
            confirmLabel = "Delete",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                onDeleteTemplate(template.id)
            },
        )
    }

    pendingProgramAction?.let { action ->
        val content = programActionConfirmationContent(action, state.nextPlannedSession)
        ConfirmActionDialog(
            title = content.title,
            message = content.message,
            confirmLabel = content.confirmLabel,
            isDestructive = content.isDestructive,
            onDismiss = { pendingProgramAction = null },
            onConfirm = {
                pendingProgramAction = null
                when (action) {
                    TodayProgramActionConfirmation.SkipSession -> onSkipSession()
                    TodayProgramActionConfirmation.PauseProgram -> onPauseProgram()
                    TodayProgramActionConfirmation.EndProgram -> onEndProgram()
                }
            },
        )
    }

}

@Composable
private fun MinimalTodayScreen(
    state: AppUiState,
    showAdHocGenerator: Boolean,
    showTrainingFreshness: Boolean,
    showCompletionReceipt: Boolean,
    onGenerate: () -> Unit,
    onStartFreshnessReEntry: () -> Unit,
    onOpenFreshness: () -> Unit,
    onViewReceipt: (Long) -> Unit,
    onRestoreAbandonedWorkout: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (showAdHocGenerator) {
            RichHeroCard(
                eyebrow = "Next workout",
                title = "Train what matters now",
                subtitle = "A focused session, shaped by your recent work.",
            ) {
                Button(onClick = onGenerate, modifier = Modifier.fillMaxWidth()) {
                    Text("Generate workout")
                }
            }
        }
        if (showTrainingFreshness) {
            val reEntry = state.freshnessReEntry
            if (reEntry != null) {
                FreshnessReEntryCard(
                    state = reEntry,
                    onStart = onStartFreshnessReEntry,
                    onOpenFreshness = onOpenFreshness,
                )
            } else {
                state.trainingFreshness?.let { freshness ->
                    TrainingFreshnessCard(summary = freshness, onOpen = onOpenFreshness)
                }
            }
        }
        if (showCompletionReceipt) {
            TodayCompletionFeedbackSection(
                variant = state.todayCompletionFeedbackVariant,
                completion = state.todayWorkoutCompletion,
                recap = state.todayReceiptRecap,
                onViewReceipt = onViewReceipt,
            )
        }
        state.abandonedWorkout?.let { abandoned ->
            CompactSectionCard(
                title = "Resume workout",
                subtitle = "Your latest in-progress session is saved on this device.",
            ) {
                WorkoutListRow(
                    title = abandoned.title,
                    subtitle = "${abandoned.exerciseCount} exercises",
                    detail = "${abandoned.completedSetCount} logged sets",
                    actionLabel = "Resume",
                    onAction = onRestoreAbandonedWorkout,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodayTemplateEditorScreen(
    templateId: Long,
    title: String,
    items: List<WorkoutExercise>,
    templates: List<TemplateSummary>,
    templateExerciseIds: Map<Long, Set<Long>>,
    recommendationBiasByExerciseId: Map<Long, RecommendationBias>,
    hasMyPlan: Boolean,
    onBack: () -> Unit,
    onTitleChange: (String) -> Unit,
    onRemoveExercise: (Long) -> Unit,
    onAddExercise: () -> Unit,
    onSaveTemplate: () -> Unit,
    onSaveFilteredTemplate: (String, List<WorkoutExercise>) -> Unit,
    onStartWorkout: () -> Unit,
    onStartFilteredWorkout: (List<WorkoutExercise>) -> Unit,
    onShowExerciseDetail: (Long) -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onOpenExerciseVideos: (Long, String) -> Unit,
    onOpenExerciseFamily: (Long) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onAddToBuilder: (WorkoutExercise) -> Unit,
    onAddToMyPlan: (WorkoutExercise) -> Unit,
    onAddToExistingTemplate: (Long, WorkoutExercise) -> Unit,
    onCreateTemplateFromExercise: (String, WorkoutExercise) -> Unit,
) {
    BackHandler(onBack = onBack)
    var query by rememberSaveable(templateId) { mutableStateOf("") }
    var selectedRegions by remember(templateId) { mutableStateOf(emptySet<String>()) }
    var selectedTargets by remember(templateId) { mutableStateOf(emptySet<String>()) }
    var selectedEquipment by remember(templateId) { mutableStateOf(emptySet<String>()) }
    var saveAsDialogItems by remember { mutableStateOf<List<WorkoutExercise>?>(null) }
    var existingTemplateTarget by remember { mutableStateOf<WorkoutExercise?>(null) }
    var newTemplateTarget by remember { mutableStateOf<WorkoutExercise?>(null) }
    val regionOptions = remember(items) {
        items.map { it.bodyRegion }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val targetOptions = remember(items) {
        items.map { it.targetMuscleGroup }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val equipmentOptions = remember(items) {
        items.map { it.equipment }.filter { it.isNotBlank() }.distinct().sorted()
    }
    val filteredItems = remember(items, query, selectedRegions, selectedTargets, selectedEquipment) {
        filterTemplateExercises(
            exercises = items,
            query = query,
            selectedRegions = selectedRegions,
            selectedTargets = selectedTargets,
            selectedEquipment = selectedEquipment,
        )
    }
    val hasFilters = query.isNotBlank() ||
        selectedRegions.isNotEmpty() ||
        selectedTargets.isNotEmpty() ||
        selectedEquipment.isNotEmpty()
    val activeFilterCount = selectedRegions.size + selectedTargets.size + selectedEquipment.size +
        if (query.isNotBlank()) 1 else 0

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            HistoryDetailHeader(title = "Edit template", onBack = onBack)
        }
        item {
            FeatureCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = onTitleChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Template name") },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(onClick = onAddExercise, modifier = Modifier.weight(1f)) {
                            Text("Add Exercise")
                        }
                        Button(
                            onClick = onStartWorkout,
                            modifier = Modifier.weight(1f),
                            enabled = items.isNotEmpty(),
                        ) {
                            Text("Start")
                        }
                    }
                }
            }
        }
        item {
            TemplateEditorFilterPanel(
                query = query,
                onQueryChange = { query = it },
                regionOptions = regionOptions,
                selectedRegions = selectedRegions,
                onToggleRegion = { selectedRegions = selectedRegions.toggleValue(it) },
                targetOptions = targetOptions,
                selectedTargets = selectedTargets,
                onToggleTarget = { selectedTargets = selectedTargets.toggleValue(it) },
                equipmentOptions = equipmentOptions,
                selectedEquipment = selectedEquipment,
                onToggleEquipment = { selectedEquipment = selectedEquipment.toggleValue(it) },
                activeFilterCount = activeFilterCount,
                onClear = {
                    query = ""
                    selectedRegions = emptySet()
                    selectedTargets = emptySet()
                    selectedEquipment = emptySet()
                },
            )
        }
        if (hasFilters && filteredItems.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = { saveAsDialogItems = filteredItems },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Save as")
                    }
                    Button(
                        onClick = { onStartFilteredWorkout(filteredItems) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Start view")
                    }
                }
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${filteredItems.size} of ${items.size} exercises",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                OutlinedButton(
                    onClick = onSaveTemplate,
                    enabled = items.isNotEmpty(),
                ) {
                    Text("Update")
                }
            }
        }
        if (filteredItems.isEmpty()) {
            item {
                FeatureCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("No exercises match", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Clear the search or filters to show this template's exercises.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(filteredItems, key = { it.exerciseId }) { item ->
                TemplateEditorExerciseRow(
                    exercise = item,
                    recommendationBias = recommendationBiasByExerciseId[item.exerciseId] ?: RecommendationBias.Neutral,
                    hasMyPlan = hasMyPlan,
                    onShowDetail = { onShowExerciseDetail(item.exerciseId) },
                    onRemove = { onRemoveExercise(item.exerciseId) },
                    onOpenExerciseHistory = { onOpenExerciseHistory(item.exerciseId, item.name) },
                    onOpenExerciseVideos = { onOpenExerciseVideos(item.exerciseId, item.name) },
                    onOpenExerciseFamily = { onOpenExerciseFamily(item.exerciseId) },
                    onToggleFavorite = { onToggleFavorite(item.exerciseId) },
                    onAddToBuilder = { onAddToBuilder(item) },
                    onAddToMyPlan = { onAddToMyPlan(item) },
                    onAddToExistingTemplate = { existingTemplateTarget = item },
                    onCreateTemplateFromExercise = { newTemplateTarget = item },
                )
            }
        }
        item {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    saveAsDialogItems?.let { visibleItems ->
        TemplateNameDialog(
            title = "Save filtered template",
            initialValue = filteredTemplateName(title, visibleItems),
            confirmLabel = "Save",
            onDismiss = { saveAsDialogItems = null },
            onConfirm = { name ->
                saveAsDialogItems = null
                onSaveFilteredTemplate(name, visibleItems)
            },
        )
    }

    existingTemplateTarget?.let { exercise ->
        WorkoutExerciseTemplatePickerDialog(
            exercise = exercise,
            templates = templates,
            templateExerciseIds = templateExerciseIds,
            onDismiss = { existingTemplateTarget = null },
            onSelectTemplate = { template ->
                existingTemplateTarget = null
                onAddToExistingTemplate(template.id, exercise)
            },
            onCreateNewTemplate = {
                existingTemplateTarget = null
                newTemplateTarget = exercise
            },
        )
    }

    newTemplateTarget?.let { exercise ->
        TemplateNameDialog(
            title = "Add to new template",
            initialValue = "",
            confirmLabel = "Create",
            onDismiss = { newTemplateTarget = null },
            onConfirm = { name ->
                newTemplateTarget = null
                onCreateTemplateFromExercise(name, exercise)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateEditorFilterPanel(
    query: String,
    onQueryChange: (String) -> Unit,
    regionOptions: List<String>,
    selectedRegions: Set<String>,
    onToggleRegion: (String) -> Unit,
    targetOptions: List<String>,
    selectedTargets: Set<String>,
    onToggleTarget: (String) -> Unit,
    equipmentOptions: List<String>,
    selectedEquipment: Set<String>,
    onToggleEquipment: (String) -> Unit,
    activeFilterCount: Int,
    onClear: () -> Unit,
) {
    CompactSectionCard(
        title = if (activeFilterCount == 0) "Filters" else "Filters $activeFilterCount",
        subtitle = "Search and narrow this template's current exercises.",
        menuItems = if (activeFilterCount == 0) emptyList() else listOf("Clear filters" to onClear),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("Search template exercises") },
            leadingIcon = {
                Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(imageVector = Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
        )
        TemplateEditorChipGroup(
            title = "Body",
            options = regionOptions,
            selected = selectedRegions,
            onToggle = onToggleRegion,
        )
        TemplateEditorChipGroup(
            title = "Target",
            options = targetOptions,
            selected = selectedTargets,
            onToggle = onToggleTarget,
        )
        TemplateEditorChipGroup(
            title = "Equipment",
            options = equipmentOptions,
            selected = selectedEquipment,
            onToggle = onToggleEquipment,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TemplateEditorChipGroup(
    title: String,
    options: List<String>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
) {
    if (options.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                ToastLiftFilterChip(
                    selected = option in selected,
                    onClick = { onToggle(option) },
                    label = { Text(option) },
                )
            }
        }
    }
}

@Composable
private fun TemplateEditorExerciseRow(
    exercise: WorkoutExercise,
    recommendationBias: RecommendationBias,
    hasMyPlan: Boolean,
    onShowDetail: () -> Unit,
    onRemove: () -> Unit,
    onOpenExerciseHistory: () -> Unit,
    onOpenExerciseVideos: () -> Unit,
    onOpenExerciseFamily: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToBuilder: () -> Unit,
    onAddToMyPlan: () -> Unit,
    onAddToExistingTemplate: () -> Unit,
    onCreateTemplateFromExercise: () -> Unit,
) {
    FeatureCard(
        modifier = Modifier.clickable(onClick = onShowDetail),
        accentKey = exercise.name,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LeadingBadge(label = equipmentBadgeLabel(exercise.equipment), accent = accentForKey(exercise.equipment))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(exercise.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        "${exercise.sets} sets • ${exercise.repRange} reps • ${exercise.equipment}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        listOf(exercise.bodyRegion, exercise.targetMuscleGroup).filter { it.isNotBlank() }.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                text = "Remove",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onRemove)
                    .padding(8.dp),
            )
            TemplateExerciseOverflow(
                recommendationBias = recommendationBias,
                hasMyPlan = hasMyPlan,
                onShowDetail = onShowDetail,
                onOpenExerciseHistory = onOpenExerciseHistory,
                onOpenExerciseVideos = onOpenExerciseVideos,
                onOpenExerciseFamily = onOpenExerciseFamily,
                onToggleFavorite = onToggleFavorite,
                onAddToBuilder = onAddToBuilder,
                onAddToMyPlan = onAddToMyPlan,
                onAddToExistingTemplate = onAddToExistingTemplate,
                onCreateTemplateFromExercise = onCreateTemplateFromExercise,
            )
        }
    }
}

@Composable
private fun TemplateExerciseOverflow(
    recommendationBias: RecommendationBias,
    hasMyPlan: Boolean,
    onShowDetail: () -> Unit,
    onOpenExerciseHistory: () -> Unit,
    onOpenExerciseVideos: () -> Unit,
    onOpenExerciseFamily: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAddToBuilder: () -> Unit,
    onAddToMyPlan: () -> Unit,
    onAddToExistingTemplate: () -> Unit,
    onCreateTemplateFromExercise: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RecommendationBiasIndicator(recommendationBias)
            IconButton(onClick = { expanded = true }) {
                Text(
                    "⋮",
                    modifier = Modifier.semantics { contentDescription = "Exercise actions" },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Details") }, onClick = { expanded = false; onShowDetail() })
            if (LocalExerciseFamilyEnabled.current) {
                DropdownMenuItem(text = { Text("Explore family") }, onClick = { expanded = false; onOpenExerciseFamily() })
            }
            DropdownMenuItem(text = { Text("Add to builder") }, onClick = { expanded = false; onAddToBuilder() })
            if (hasMyPlan) {
                DropdownMenuItem(text = { Text("Add to My Plan") }, onClick = { expanded = false; onAddToMyPlan() })
            }
            DropdownMenuItem(text = { Text("Add to existing template") }, onClick = { expanded = false; onAddToExistingTemplate() })
            DropdownMenuItem(text = { Text("Add to new template") }, onClick = { expanded = false; onCreateTemplateFromExercise() })
            DropdownMenuItem(text = { Text("Exercise history") }, onClick = { expanded = false; onOpenExerciseHistory() })
            DropdownMenuItem(text = { Text("Videos") }, onClick = { expanded = false; onOpenExerciseVideos() })
            DropdownMenuItem(text = { Text("Toggle favorite") }, onClick = { expanded = false; onToggleFavorite() })
        }
    }
}

@Composable
private fun WorkoutExerciseTemplatePickerDialog(
    exercise: WorkoutExercise,
    templates: List<TemplateSummary>,
    templateExerciseIds: Map<Long, Set<Long>>,
    onDismiss: () -> Unit,
    onSelectTemplate: (TemplateSummary) -> Unit,
    onCreateNewTemplate: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to existing template") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    exercise.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (templates.isEmpty()) {
                    Text(
                        "No saved templates yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    templates.forEach { template ->
                        val alreadyPresent = templateExerciseIds[template.id]?.contains(exercise.exerciseId) == true
                        OutlinedButton(
                            onClick = { onSelectTemplate(template) },
                            enabled = !alreadyPresent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Text(template.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (alreadyPresent) {
                                        "Already contains this exercise"
                                    } else {
                                        "${template.exerciseCount} exercise${if (template.exerciseCount == 1) "" else "s"}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = onCreateNewTemplate, modifier = Modifier.fillMaxWidth()) {
                    Text("Create new template")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

private fun filterTemplateExercises(
    exercises: List<WorkoutExercise>,
    query: String,
    selectedRegions: Set<String>,
    selectedTargets: Set<String>,
    selectedEquipment: Set<String>,
): List<WorkoutExercise> {
    val normalizedQuery = query.trim()
    return exercises.filter { exercise ->
        val matchesQuery = normalizedQuery.isBlank() ||
            exercise.name.contains(normalizedQuery, ignoreCase = true) ||
            exercise.bodyRegion.contains(normalizedQuery, ignoreCase = true) ||
            exercise.targetMuscleGroup.contains(normalizedQuery, ignoreCase = true) ||
            exercise.equipment.contains(normalizedQuery, ignoreCase = true)
        matchesQuery &&
            (selectedRegions.isEmpty() || exercise.bodyRegion in selectedRegions) &&
            (selectedTargets.isEmpty() || exercise.targetMuscleGroup in selectedTargets) &&
            (selectedEquipment.isEmpty() || exercise.equipment in selectedEquipment)
    }
}

private fun Set<String>.toggleValue(value: String): Set<String> {
    return if (value in this) this - value else this + value
}

private fun filteredTemplateName(baseName: String, exercises: List<WorkoutExercise>): String {
    val bodyRegion = exercises.map { it.bodyRegion }.filter { it.isNotBlank() }.distinct().singleOrNull()
    val target = exercises.map { it.targetMuscleGroup }.filter { it.isNotBlank() }.distinct().singleOrNull()
    val suffix = bodyRegion ?: target ?: "Filtered"
    return "${baseName.ifBlank { "Template" }} - $suffix"
}

@Composable
private fun TodayCompletionFeedbackSection(
    variant: dev.toastlabs.toastlift.data.TodayCompletionFeedbackVariant,
    completion: TodayWorkoutCompletionState,
    recap: TodayReceiptRecapState?,
    onViewReceipt: (Long) -> Unit,
) {
    if (recap != null) {
        TodayReceiptRecapCard(
            recap = recap,
            onViewReceipt = onViewReceipt,
        )
        return
    }
    val model = buildTodayCompletionFeedbackModel(
        variant = variant,
        completion = completion,
    )
    when (variant) {
        dev.toastlabs.toastlift.data.TodayCompletionFeedbackVariant.DONE_TODAY_BADGE -> {
            AnimatedVisibility(visible = model.showDoneBadge) {
                TodayDoneBadgeCard(model = model)
            }
        }

        dev.toastlabs.toastlift.data.TodayCompletionFeedbackVariant.PROGRESS_METER -> {
            TodayCompletionMeterCard(model = model)
        }
    }
}

@Composable
private fun TodayReceiptRecapCard(
    recap: TodayReceiptRecapState,
    onViewReceipt: (Long) -> Unit,
) {
    LaunchedEffect(recap.debugSurface, recap.debugScenario, recap.workoutCountToday) {
        val debugSurface = recap.debugSurface ?: return@LaunchedEffect
        val debugScenario = recap.debugScenario ?: return@LaunchedEffect
        Log.d("ToastLiftE2E", "TOASTLIFT_E2E_READY surface=$debugSurface scenario=$debugScenario")
        Log.d("ToastLiftE2E", "TOASTLIFT_E2E_ASSERT today_count=${recap.workoutCountToday}")
    }
    FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = recap.latestWorkoutTitle ?: "Workout logged",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    recap.latestEvidenceLine?.let { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    recap.latestMeaningLine?.let { line ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                MiniTag(
                    text = if (recap.workoutCountToday > 1) "${recap.workoutCountToday} today" else "Today",
                    accent = momentumAccent.start.copy(alpha = 0.18f),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (recap.workoutCountToday > 1) {
                        "${recap.workoutCountToday} workouts logged today."
                    } else {
                        "Latest receipt stays available from Today and History."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                recap.latestWorkoutId?.let { workoutId ->
                    TextButton(onClick = { onViewReceipt(workoutId) }) {
                        Text("View Receipt")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun CompletionReceiptScreen(
    receipt: CompletionReceiptUiState,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onTagProgramFeel: (Long, SfrTag) -> Unit,
    onTagFriction: (dev.toastlabs.toastlift.data.CompletionFrictionReason, Boolean) -> Unit,
) {
    val snapshot = receipt.snapshot
    LaunchedEffect(receipt.debugSurface, receipt.debugScenario, receipt.isReplay, snapshot.workoutId) {
        val debugSurface = receipt.debugSurface ?: return@LaunchedEffect
        val debugScenario = receipt.debugScenario ?: return@LaunchedEffect
        Log.d("ToastLiftE2E", "TOASTLIFT_E2E_READY surface=$debugSurface scenario=$debugScenario")
        Log.d(
            "ToastLiftE2E",
            "TOASTLIFT_E2E_ASSERT comparison=${if (snapshot.comparison != null) "present" else "absent"}",
        )
        Log.d("ToastLiftE2E", "TOASTLIFT_E2E_ASSERT replay=${receipt.isReplay}")
    }
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.98f),
    ) {
        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (receipt.isReplay) "Workout Receipt" else "Workout Logged",
                        style = MaterialTheme.typography.displaySmall,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close receipt",
                        )
                    }
                }
            },
            bottomBar = {
                Surface(
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp,
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = onDismiss,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (receipt.isReplay) "Close" else "Done")
                        }
                        OutlinedButton(
                            onClick = onShare,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Share")
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CompletionReceiptHeroCard(
                    snapshot = snapshot,
                    isReplay = receipt.isReplay,
                )

                snapshot.achievements?.let { achievements ->
                    CompletionReceiptAchievementsCard(achievements = achievements)
                }

                snapshot.statsRail?.takeIf { it.items.isNotEmpty() }?.let { statsRail ->
                    StatRail(
                        items = statsRail.items.map { item ->
                            Triple(item.label, item.value, item.supportingText.orEmpty())
                        },
                    )
                }

                snapshot.splitProgress?.let { splitProgress ->
                    CompletionReceiptSplitProgressCard(splitProgress = splitProgress)
                }

                CompactSectionCard(
                    title = "Evidence",
                    subtitle = "${snapshot.evidence.completedSets}/${snapshot.evidence.plannedSets} sets • ${snapshot.evidence.completedExercises}/${snapshot.evidence.totalExercises} exercises",
                ) {
                    snapshot.evidence.highlights.forEach { highlight ->
                        ReceiptInfoRow(
                            title = highlight.label,
                            value = highlight.deltaLabel,
                            supporting = highlight.detail,
                        )
                    }
                    if (snapshot.evidence.highlights.isEmpty()) {
                        ReceiptInfoRow(
                            title = "Duration",
                            value = formatMinutesCompact(snapshot.evidence.durationSeconds),
                            supporting = "Workout logged",
                        )
                    }
                }

                snapshot.overloadLedger?.takeIf { it.rows.isNotEmpty() }?.let { ledger ->
                    CompletionReceiptOverloadLedgerCard(ledger = ledger)
                }

                snapshot.comparison?.let { comparison ->
                    CompactSectionCard(
                        title = "Compared To Last Time",
                        subtitle = comparison.headline,
                    ) {
                        comparison.rows.forEach { row ->
                            ReceiptInfoRow(
                                title = row.label,
                                value = row.deltaLabel,
                                supporting = "${row.previousValue} -> ${row.currentValue}",
                            )
                        }
                    }
                }

                CompactSectionCard(
                    title = "Why This Mattered",
                    subtitle = snapshot.meaning.summaryLine,
                ) {
                    snapshot.meaning.rows.forEach { row ->
                        ReceiptInfoRow(
                            title = row.label,
                            value = row.value,
                            supporting = row.supportingText,
                        )
                    }
                }

                snapshot.bridge?.let { bridge ->
                    CompactSectionCard(
                        title = "What Next",
                        subtitle = bridge.suggestedNextLabel ?: "Pick the next easy re-entry point now.",
                    ) {
                        bridge.suggestedNextLabel?.let { label ->
                            ReceiptInfoRow(
                                title = "Suggested",
                                value = label,
                                supporting = bridge.fallbackLabel,
                            )
                        }
                        if (bridge.suggestedNextLabel == null && bridge.fallbackLabel != null) {
                            ReceiptInfoRow(
                                title = "Fallback",
                                value = bridge.fallbackLabel,
                                supporting = null,
                            )
                        }
                    }
                }

                snapshot.learning?.let { learning ->
                    CompactSectionCard(
                        title = "Learning",
                        subtitle = if (receipt.isReplay) "Saved feedback from the original receipt." else "Optional feedback that improves the next session.",
                    ) {
                        if (learning.programFeelRows.isNotEmpty()) {
                            Text(
                                text = "How did these feel?",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            learning.programFeelRows.forEach { row ->
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(row.exerciseName, fontWeight = FontWeight.Medium)
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        SfrTag.entries.forEach { tag ->
                                            ToastLiftFilterChip(
                                                selected = row.selectedTag == tag,
                                                onClick = {
                                                    if (!receipt.isReplay) {
                                                        onTagProgramFeel(row.exerciseId, tag)
                                                    }
                                                },
                                                enabled = !receipt.isReplay,
                                                label = { Text(sfrTagLabel(tag)) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        learning.frictionPrompt?.let { frictionPrompt ->
                            if (learning.programFeelRows.isNotEmpty()) {
                                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                            }
                            Text(
                                text = "Anything here felt off?",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                            frictionPrompt.skippedExerciseName?.let { name ->
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                dev.toastlabs.toastlift.data.CompletionFrictionReason.entries.forEach { reason ->
                                    ToastLiftFilterChip(
                                        selected = frictionPrompt.selectedReason == reason,
                                        onClick = {
                                            if (!receipt.isReplay) {
                                                onTagFriction(reason, frictionPrompt.biasAwaySelected)
                                            }
                                        },
                                        enabled = !receipt.isReplay,
                                        label = { Text(frictionReasonLabel(reason)) },
                                    )
                                }
                            }
                            if (frictionPrompt.skippedExerciseId != null) {
                                OutlinedButton(
                                    onClick = {
                                        if (!receipt.isReplay) {
                                            onTagFriction(
                                                frictionPrompt.selectedReason
                                                    ?: dev.toastlabs.toastlift.data.CompletionFrictionReason.WRONG_EXERCISE,
                                                true,
                                            )
                                        }
                                    },
                                    enabled = !receipt.isReplay,
                                ) {
                                    Text(
                                        if (frictionPrompt.biasAwaySelected) {
                                            "Bias Away Next Time: Saved"
                                        } else {
                                            "Bias Away Next Time"
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(88.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompletionReceiptHeroCard(
    snapshot: dev.toastlabs.toastlift.data.CompletionReceiptSnapshot,
    isReplay: Boolean,
) {
    val accent = accentForKey("${snapshot.hero.accentKey} ${snapshot.achievements?.title.orEmpty()}")
    val splitProgress = snapshot.splitProgress
    val weeklyProgressLabel = splitProgress
        ?.takeIf { it.overallTargetSets > 0.0 }
        ?.let { percentString((it.overallAfterCompletedSets / it.overallTargetSets).coerceIn(0.0, 1.0)) }
    val medalValue = when {
        (snapshot.achievements?.prCount ?: 0) > 0 -> "+${snapshot.achievements?.prCount}"
        !weeklyProgressLabel.isNullOrBlank() -> weeklyProgressLabel
        else -> null
    }

    FeatureCard(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, accent.start.copy(alpha = 0.24f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.glow.copy(alpha = 0.18f),
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.0f),
                        ),
                    ),
                ),
        ) {
            Row(
                modifier = Modifier.padding(18.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiniTag(
                            text = outcomeTierLabel(snapshot.hero.outcomeTier),
                            accent = accent.start.copy(alpha = 0.18f),
                        )
                        if ((snapshot.achievements?.prCount ?: 0) > 0) {
                            MiniTag(
                                text = snapshot.achievements?.title.orEmpty(),
                                accent = momentumAccent.start.copy(alpha = 0.18f),
                            )
                        }
                        snapshot.accounting?.tokenDelta?.let { tokenDelta ->
                            val tokenAccent = when {
                                tokenDelta > 0 -> surgeAccent.start.copy(alpha = 0.18f)
                                tokenDelta < 0 -> emberAccent.start.copy(alpha = 0.18f)
                                else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            }
                            MiniTag(
                                text = sessionTokenLabel(tokenDelta),
                                accent = tokenAccent,
                            )
                        }
                        if (isReplay) {
                            MiniTag(
                                text = "Read only",
                                accent = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            )
                        }
                    }
                    Text(
                        text = snapshot.hero.title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                    )
                    Text(
                        text = snapshot.hero.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    accent.start.copy(alpha = 0.95f),
                                    accent.end.copy(alpha = 0.78f),
                                ),
                            ),
                        )
                        .border(
                            BorderStroke(1.dp, accent.textOnAccent.copy(alpha = 0.22f)),
                            CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            painter = painterResource(completionReceiptOutcomeIcon(snapshot.hero.outcomeTier)),
                            contentDescription = null,
                            tint = accent.textOnAccent,
                            modifier = Modifier.size(24.dp),
                        )
                        medalValue?.let { value ->
                            Text(
                                text = value,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                color = accent.textOnAccent,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CompletionReceiptAchievementsCard(
    achievements: dev.toastlabs.toastlift.data.CompletionReceiptAchievementSnapshot,
) {
    CompactSectionCard(
        title = achievements.title,
        subtitle = achievements.supportingText ?: "Session highlights",
    ) {
        if (achievements.chips.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                achievements.chips.take(6).forEach { chip ->
                    MiniTag(
                        text = chip,
                        accent = momentumAccent.start.copy(alpha = 0.18f),
                    )
                }
            }
        } else if (!achievements.fallbackLabel.isNullOrBlank() && !achievements.fallbackValue.isNullOrBlank()) {
            ReceiptInfoRow(
                title = achievements.fallbackLabel,
                value = achievements.fallbackValue,
                supporting = null,
            )
        }
    }
}

@Composable
private fun CompletionReceiptSplitProgressCard(
    splitProgress: dev.toastlabs.toastlift.data.CompletionReceiptSplitProgressSnapshot,
) {
    val overallRatio = if (splitProgress.overallTargetSets > 0.0) {
        (splitProgress.overallAfterCompletedSets / splitProgress.overallTargetSets).coerceIn(0.0, 1.0)
    } else {
        0.0
    }
    CompactSectionCard(
        title = "Weekly Push / Pull / Legs",
        subtitle = "${decimalString(splitProgress.overallAfterCompletedSets)} / ${decimalString(splitProgress.overallTargetSets)} weighted sets • ${percentString(overallRatio)} cleared",
    ) {
        splitProgress.groupRows.forEach { row ->
            CompletionReceiptSplitProgressRow(row = row)
        }
    }
}

@Composable
private fun CompletionReceiptSplitProgressRow(
    row: dev.toastlabs.toastlift.data.CompletionReceiptSplitProgressRowSnapshot,
) {
    val accent = weeklyMuscleAccent(row.key)
    val beforeRatio = if (row.targetSets > 0.0) (row.beforeCompletedSets / row.targetSets).coerceIn(0.0, 1.0) else 0.0
    val afterRatio = if (row.targetSets > 0.0) (row.afterCompletedSets / row.targetSets).coerceIn(0.0, 1.0) else 0.0
    val deltaSets = row.afterCompletedSets - row.beforeCompletedSets

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = row.label.removeSuffix(" Muscles"),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${percentString(beforeRatio)} -> ${percentString(afterRatio)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            MiniTag(
                text = deltaSetLabel(deltaSets),
                accent = accent.start.copy(alpha = 0.18f),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(afterRatio.toFloat())
                    .fillMaxHeight()
                    .background(accent.start.copy(alpha = 0.24f)),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(beforeRatio.toFloat())
                    .fillMaxHeight()
                    .background(accent.color),
            )
        }
    }
}

@Composable
private fun ReceiptInfoRow(
    title: String,
    value: String,
    supporting: String?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            supporting?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun completionReceiptOutcomeIcon(tier: SessionOutcomeTier): Int = when (tier) {
    SessionOutcomeTier.CLOSED_CLEAN -> R.drawable.ic_trophy
    SessionOutcomeTier.SOLID_SESSION -> R.drawable.ic_trophy
    SessionOutcomeTier.MEANINGFUL_PARTIAL -> R.drawable.ic_lift
    SessionOutcomeTier.SHOWED_UP -> R.drawable.ic_flame
}

private fun deltaSetLabel(delta: Double): String = when {
    delta > 0.0 -> "+${decimalString(delta)} sets"
    delta < 0.0 -> "${decimalString(delta)} sets"
    else -> "Flat"
}

private fun sfrTagLabel(tag: SfrTag): String = when (tag) {
    SfrTag.GREAT_STIMULUS -> "Great stimulus"
    SfrTag.JOINT_DISCOMFORT -> "Joint discomfort"
    SfrTag.NO_OPINION -> "No opinion"
}

private fun frictionReasonLabel(reason: dev.toastlabs.toastlift.data.CompletionFrictionReason): String = when (reason) {
    dev.toastlabs.toastlift.data.CompletionFrictionReason.TOO_LONG -> "Too long"
    dev.toastlabs.toastlift.data.CompletionFrictionReason.WRONG_EXERCISE -> "Wrong exercise"
    dev.toastlabs.toastlift.data.CompletionFrictionReason.ENERGY_CRASHED -> "Energy crashed"
    dev.toastlabs.toastlift.data.CompletionFrictionReason.ALL_GOOD -> "All good"
}

@Composable
private fun TodayDoneBadgeCard(model: TodayCompletionFeedbackModel) {
    CompactSectionCard(
        title = model.title,
        subtitle = model.subtitle,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "✅",
                fontSize = 28.sp,
            )
            if (!model.statusLabel.equals(model.title, ignoreCase = true)) {
                MiniTag(model.statusLabel, accent = momentumAccent.start.copy(alpha = 0.18f))
            }
        }
    }
}

@Composable
private fun TodayCompletionMeterCard(model: TodayCompletionFeedbackModel) {
    val accent = if (model.progressFraction >= 1f) momentumAccent else surgeAccent
    val animatedProgress by animateFloatAsState(
        targetValue = model.progressFraction.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "todayCompletionMeter",
    )
    FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = model.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = model.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MiniTag(
                    text = model.statusLabel,
                    accent = accent.start.copy(alpha = 0.18f),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(LocalUiColors.current.progressTrack),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedProgress)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(2.dp))
                        .background(accent.color),
                )
            }
            Text(
                text = "${(animatedProgress * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = accent.start,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FreshnessReEntryCard(
    state: FreshnessReEntryState,
    onStart: () -> Unit,
    onOpenFreshness: () -> Unit,
) {
    val accent = when (state.mode) {
        FreshnessReEntryMode.ReEntry -> emberAccent
        FreshnessReEntryMode.MaintenanceSave -> momentumAccent
    }
    val label = when (state.mode) {
        FreshnessReEntryMode.ReEntry -> "Re-entry mode"
        FreshnessReEntryMode.MaintenanceSave -> "Momentum save"
    }
    val isDark = LocalToastLiftIsDarkTheme.current
    val washShape = RoundedCornerShape(12.dp)
    FeatureCard(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        accentKey = "freshness reentry ${state.mode.name}",
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(washShape)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.glow.copy(alpha = if (isDark) 0.44f else 0.18f),
                            accent.glow.copy(alpha = if (isDark) 0.16f else 0.06f),
                            Color.Transparent,
                        ),
                        endY = 720f,
                    ),
                ),
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val upperGlowRadius = size.maxDimension * 0.62f
                val upperGlowCenter = Offset(size.width * 0.14f, size.height * 0.04f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.start.copy(alpha = if (isDark) 0.18f else 0.08f),
                            Color.Transparent,
                        ),
                        center = upperGlowCenter,
                        radius = upperGlowRadius,
                    ),
                    radius = upperGlowRadius,
                    center = upperGlowCenter,
                )
                val sideGlowRadius = size.maxDimension * 0.54f
                val sideGlowCenter = Offset(size.width * 1.02f, size.height * 0.42f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accent.glow.copy(alpha = if (isDark) 0.16f else 0.06f),
                            Color.Transparent,
                        ),
                        center = sideGlowCenter,
                        radius = sideGlowRadius,
                    ),
                    radius = sideGlowRadius,
                    center = sideGlowCenter,
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "$label. ${state.headline} ${state.supportingText}. ${state.ctaLabel}"
                    }
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = accent.start.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.18f else 0.12f),
                    ) {
                        Box(
                            modifier = Modifier.size(44.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (state.mode == FreshnessReEntryMode.ReEntry) {
                                    Icons.Rounded.PlayArrow
                                } else {
                                    Icons.Rounded.Schedule
                                },
                                contentDescription = null,
                                tint = accent.start,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniTag(
                                text = label,
                                accent = accent.start.copy(alpha = 0.16f),
                            )
                            MiniTag(
                                text = state.locationLabel,
                                accent = accent.start.copy(alpha = 0.16f),
                            )
                            MiniTag(
                                text = "${state.suggestedDurationMinutes} min",
                                accent = accent.start.copy(alpha = 0.16f),
                            )
                        }
                        Text(
                            state.headline,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Black,
                        )
                        Text(
                            state.supportingText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (state.targetLabels.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        state.targetLabels.forEach { target ->
                            MiniTag(
                                text = "$target ready",
                                accent = surgeAccent.start.copy(alpha = 0.14f),
                            )
                        }
                    }
                }
                Button(
                    onClick = onStart,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.start,
                        contentColor = accent.textOnAccent,
                    ),
                ) {
                    Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(state.ctaLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onOpenFreshness,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                .compositeOver(MaterialTheme.colorScheme.surface),
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QueryStats,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Freshness",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrainingFreshnessCard(
    summary: TrainingFreshnessSummary,
    onOpen: () -> Unit,
) {
    val primaryRows = summary.bucketRows.filter { it.family != TrainingFreshnessFamily.Core }
    val accent = trainingFreshnessAccent(
        primaryRows.firstOrNull { it.status == TrainingFreshnessStatus.Overdue }?.status
            ?: primaryRows.firstOrNull { it.status == TrainingFreshnessStatus.DueSoon }?.status
            ?: summary.bucketRows.firstOrNull()?.status
            ?: TrainingFreshnessStatus.Untracked,
    )
    FeatureCard(
        modifier = Modifier
            .clickable(onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = "Open training freshness dashboard. ${summary.headline}"
                role = Role.Button
            },
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Training Freshness",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    MiniTag(
                        text = trainingFreshnessCardLabel(summary.cardMode),
                        accent = accent.start.copy(alpha = 0.18f),
                    )
                }
                Text(
                    summary.headline,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            primaryRows.take(2).forEach { row ->
                TrainingFreshnessBucketMiniRow(row = row)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    summary.supportingText,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TrainingFreshnessBucketMiniRow(row: TrainingFreshnessBucketRow) {
    val accent = trainingFreshnessAccent(row.status)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                row.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                "${trainingFreshnessStatusLabel(row.status)} • ${trainingFreshnessTimingLabel(row)}",
                style = MaterialTheme.typography.bodySmall,
                color = accent.start,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(row.progressFraction.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(accent.color, RoundedCornerShape(999.dp)),
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrainingFreshnessDashboardScreen(
    summary: TrainingFreshnessSummary,
    filter: TrainingFreshnessFilter,
    sort: TrainingFreshnessSort,
    onFilterChange: (TrainingFreshnessFilter) -> Unit,
    onSortChange: (TrainingFreshnessSort) -> Unit,
    onOpenLibraryFreshnessMuscle: (String, String) -> Unit,
    onBack: () -> Unit,
) {
    val filteredRows = remember(summary, filter, sort) {
        filterTrainingFreshnessMuscles(
            rows = summary.muscleRows,
            filter = filter,
            sort = sort,
        )
    }
    BackHandler(onBack = onBack)
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            HistoryDetailHeader(
                title = "Training Freshness",
                onBack = onBack,
            )
        }
        item {
            CompactSectionCard(
                title = trainingFreshnessCardLabel(summary.cardMode),
                subtitle = "${summary.thresholdDays}-day refresh target • final ${summary.dueSoonHours}h counts as due soon",
            ) {
                Text(
                    summary.headline,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "This is a training cadence helper, not a muscle-loss timer. Completed logged sets reset the view; planned exercises do not.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        item {
            CompactSectionCard(
                title = "Filters",
                subtitle = "Narrow the muscle list without changing the underlying calculation.",
            ) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TrainingFreshnessFilter.entries.forEach { option ->
                        ToastLiftFilterChip(
                            selected = filter == option,
                            onClick = { onFilterChange(option) },
                            label = { Text(option.label) },
                        )
                    }
                }
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                Text("Sort", fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TrainingFreshnessSort.entries.forEach { option ->
                        ToastLiftFilterChip(
                            selected = sort == option,
                            onClick = { onSortChange(option) },
                            label = { Text(option.label) },
                        )
                    }
                }
            }
        }
        if (filteredRows.isEmpty()) {
            item {
                FeatureCard {
                    Text(
                        "No muscles match this filter yet.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            items(filteredRows, key = { it.key }) { row ->
                TrainingFreshnessMuscleCard(
                    row = row,
                    onOpenLibraryFreshnessMuscle = onOpenLibraryFreshnessMuscle,
                )
            }
        }
        item {
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun TrainingFreshnessMuscleCard(
    row: TrainingFreshnessMuscleRow,
    onOpenLibraryFreshnessMuscle: (String, String) -> Unit,
) {
    val accent = trainingFreshnessAccent(row.status)
    FeatureCard(
        modifier = Modifier
            .clickable { onOpenLibraryFreshnessMuscle(row.key, row.label) }
            .semantics(mergeDescendants = true) {
                contentDescription = "Open Library filtered to ${row.label}"
                role = Role.Button
            },
        border = BorderStroke(1.dp, accent.start.copy(alpha = 0.16f)),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        row.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        trainingFreshnessMuscleSupportingText(row),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MiniTag(
                    text = trainingFreshnessStatusLabel(row.status),
                    accent = accent.start.copy(alpha = 0.18f),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(row.progressFraction.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(accent.color, RoundedCornerShape(999.dp)),
                )
            }
            if (row.lastExerciseNames.isNotEmpty()) {
                Text(
                    "Last refreshed by ${row.lastExerciseNames.joinToString()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun trainingFreshnessCardLabel(mode: TrainingFreshnessCardMode): String = when (mode) {
    TrainingFreshnessCardMode.NoHistory -> "Tracking starts after logging"
    TrainingFreshnessCardMode.OnTrack -> "Fresh"
    TrainingFreshnessCardMode.DueSoon -> "Due today"
    TrainingFreshnessCardMode.Overdue -> "Past target"
}

@Composable
private fun trainingFreshnessAccent(status: TrainingFreshnessStatus): GlowAccent = when (status) {
    TrainingFreshnessStatus.Fresh -> surgeAccent
    TrainingFreshnessStatus.DueSoon -> momentumAccent
    TrainingFreshnessStatus.Overdue -> emberAccent
    TrainingFreshnessStatus.Untracked -> amethystAccent
}

private fun trainingFreshnessMuscleSupportingText(row: TrainingFreshnessMuscleRow): String {
    return when (row.status) {
        TrainingFreshnessStatus.Untracked -> "No logged stimulus yet."
        else -> "Last trained ${formatTrainingFreshnessDuration(row.hoursSinceStimulus ?: 0)} ago • ${trainingFreshnessTimingLabel(row)}"
    }
}

@Composable
private fun TodaySecondarySections(
    profile: UserProfile?,
    templates: List<TemplateSummary>,
    history: List<HistorySummary>,
    totalMinutes: Int,
    abandonedWorkout: AbandonedWorkoutSummary?,
    hasActiveProgram: Boolean,
    showAdHocGenerator: Boolean = true,
    showManualBuilder: Boolean = true,
    showTemplates: Boolean = true,
    showRecoveryStory: Boolean = true,
    onGenerate: () -> Unit,
    onOpenGenerate: () -> Unit,
    onStartTemplate: (Long) -> Unit,
    onEditTemplate: (Long) -> Unit,
    onRenameTemplate: (TemplateSummary) -> Unit,
    onDeleteTemplate: (TemplateSummary) -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenHistoryWorkout: (Long) -> Unit,
    onRestoreAbandonedWorkout: () -> Unit,
) {
    StatRail(
        items = buildList {
            add(Triple("Weekly target", "${profile?.weeklyFrequency ?: 0}", "days"))
            if (showTemplates) add(Triple("Templates", templates.size.toString(), "saved"))
            add(Triple("Recent work", totalMinutes.toString(), "min"))
        },
    )

    CompactSectionCard(
        title = "Suggested next move",
        subtitle = if (hasActiveProgram) {
            "Keep your plan moving or branch into a one-off session."
        } else {
            profile?.let { "${it.goal} for ${it.durationMinutes} minutes" } ?: "Use onboarding to create a profile"
        },
        menuItems = buildList {
            if (showAdHocGenerator) add("Generate now" to onGenerate)
            if (showManualBuilder) add("Open builder" to onOpenGenerate)
        },
    ) {
        SuggestionRow(
            title = if (hasActiveProgram) "Your plan is already live" else "Train with intent",
            subtitle = if (hasActiveProgram) {
                "Your planned session stays pinned above, but one-off workouts and the builder remain available."
            } else if (history.isEmpty()) {
                "No history yet. Start with a balanced full-body day."
            } else {
                "Use your recent history to bias the next generated session."
            },
            badge = if (hasActiveProgram) "Program" else "Smart",
        )
        Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
        SuggestionRow(
            title = "Keep density high",
            subtitle = "Save templates from workouts you repeat often and launch them from Today.",
            badge = "Tip",
        )
    }

    if (showTemplates) {
        TodayTemplatesSection(
            templates = templates,
            onGenerate = onGenerate,
            onStartTemplate = onStartTemplate,
            onEditTemplate = onEditTemplate,
            onRenameTemplate = onRenameTemplate,
            onDeleteTemplate = onDeleteTemplate,
            onOpenTemplates = onOpenTemplates,
            subtitle = if (hasActiveProgram && templates.isEmpty()) {
                "Saved templates stay available while your program is in progress."
            } else if (templates.isEmpty()) {
                "No templates saved yet."
            } else {
                "${templates.size} saved templates"
            },
        )
    }

    if (showRecoveryStory) {
        CompactSectionCard(
            title = "Recent history",
            subtitle = if (history.isEmpty()) "No sessions logged yet." else "Recent sessions and trends",
        ) {
            if (history.isEmpty()) {
                SuggestionRow(
                    title = "Your recovery story starts here",
                    subtitle = "Complete one workout and this area will fill with recent volume and session summaries.",
                    badge = "Next",
                )
            } else {
                history.take(3).forEach { item ->
                    WorkoutListRow(
                        title = item.title,
                        subtitle = item.exerciseNames.joinToString(limit = 3),
                        detail = "${formatMinutes(item.durationSeconds)} • ${formatVolume(item.totalVolume)}",
                        actionLabel = "View",
                        onAction = { onOpenHistoryWorkout(item.id) },
                    )
                }
            }
        }
    }

    CompactSectionCard(
        title = "Abandoned workouts",
        subtitle = if (abandonedWorkout == null) {
            "Only the latest abandoned workout can be restored."
        } else {
            "Resume the most recent workout you left in progress."
        },
    ) {
        if (abandonedWorkout == null) {
            SuggestionRow(
                title = "Nothing to restore",
                subtitle = "If you abandon a workout in progress, the latest one will appear here.",
                badge = "Resume",
            )
        } else {
            WorkoutListRow(
                title = abandonedWorkout.title,
                subtitle = "${abandonedWorkout.exerciseCount} exercises",
                detail = "${abandonedWorkout.completedSetCount} logged sets",
                actionLabel = "Restore",
                onAction = onRestoreAbandonedWorkout,
            )
        }
    }
}

@Composable
private fun TodayTemplatesSection(
    templates: List<TemplateSummary>,
    onGenerate: () -> Unit,
    onStartTemplate: (Long) -> Unit,
    onEditTemplate: (Long) -> Unit,
    onRenameTemplate: (TemplateSummary) -> Unit,
    onDeleteTemplate: (TemplateSummary) -> Unit,
    onOpenTemplates: () -> Unit,
    subtitle: String,
) {
    CompactSectionCard(
        modifier = Modifier
            .clickable(onClick = onOpenTemplates)
            .semantics {
                contentDescription = "Open templates"
                role = Role.Button
            },
        title = "Templates",
        subtitle = subtitle,
        menuItems = listOf("View all templates" to onOpenTemplates, "Generate instead" to onGenerate),
    ) {
        TodayTemplatesSectionContent(
            templates = templates,
            onStartTemplate = onStartTemplate,
            onEditTemplate = onEditTemplate,
            onRenameTemplate = onRenameTemplate,
            onDeleteTemplate = onDeleteTemplate,
            onOpenTemplates = onOpenTemplates,
        )
    }
}

@Composable
private fun TodayTemplatesSectionContent(
    templates: List<TemplateSummary>,
    onStartTemplate: (Long) -> Unit,
    onEditTemplate: (Long) -> Unit,
    onRenameTemplate: (TemplateSummary) -> Unit,
    onDeleteTemplate: (TemplateSummary) -> Unit,
    onOpenTemplates: () -> Unit,
) {
    if (templates.isEmpty()) {
        SuggestionRow(
            title = "No templates yet",
            subtitle = "Generate or build a workout, then save it for one-tap reuse here.",
            badge = "Empty",
        )
    } else {
        templates.take(3).forEach { template ->
            TemplateListRow(
                template = template,
                onStart = { onStartTemplate(template.id) },
                onEdit = { onEditTemplate(template.id) },
                onRename = { onRenameTemplate(template) },
                onDelete = { onDeleteTemplate(template) },
            )
        }
        if (templates.size > 3) {
            Text(
                text = "View all ${templates.size} templates",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onOpenTemplates)
                    .padding(vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun TodayTemplatesListScreen(
    templates: List<TemplateSummary>,
    onBack: () -> Unit,
    onStartTemplate: (Long) -> Unit,
    onEditTemplate: (Long) -> Unit,
    onRenameTemplate: (TemplateSummary) -> Unit,
    onDeleteTemplate: (TemplateSummary) -> Unit,
) {
    BackHandler(onBack = onBack)
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            HistoryDetailHeader(title = "Templates", onBack = onBack)
        }
        if (templates.isEmpty()) {
            item {
                FeatureCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("No templates yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Generate or build a workout, then save it for reuse here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(templates, key = { it.id }) { template ->
                TemplateListRow(
                    template = template,
                    onStart = { onStartTemplate(template.id) },
                    onEdit = { onEditTemplate(template.id) },
                    onRename = { onRenameTemplate(template) },
                    onDelete = { onDeleteTemplate(template) },
                )
            }
        }
    }
}

@Composable
private fun GenerateScreen(
    templates: ExerciseTemplateController,
    generateForDay: (String?) -> Unit,
    onProgressWorkout: (Long) -> Unit,
    state: AppUiState,
    features: AppFeatureConfig,
    onGenerate: () -> Unit,
    onSwapGenerated: (String) -> Unit,
    onStartGenerated: () -> Unit,
    onSaveGenerated: (String) -> Unit,
    onShowExerciseDetail: (Long) -> Unit,
    onRemoveGeneratedExercise: (Long) -> Unit,
    onAddExercisesToGeneratedWorkout: (List<ExerciseSummary>) -> Unit,
    onRunAiSearch: () -> Unit,
    onClearAiSearch: () -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onOpenExerciseVideos: (Long, String) -> Unit,
    onLibraryQueryChange: (String) -> Unit,
    onToggleLibrarySearch: () -> Unit,
    onToggleLibraryFavoritesOnly: () -> Unit,
    onToggleLibraryEquipmentFilter: (String) -> Unit,
    onToggleLibraryEquipmentLocationFilter: (LibraryEquipmentLocation?) -> Unit,
    onToggleLibraryTargetMuscleFilter: (String) -> Unit,
    onToggleLibraryPrimeMoverFilter: (String) -> Unit,
    onToggleLibraryFreshnessMuscleFilter: (String) -> Unit,
    onToggleLibraryMuscleTargetBucketFilter: (String) -> Unit,
    onToggleLibraryMuscleTargetSubcategoryFilter: (String) -> Unit,
    onToggleLibraryRecommendationBiasFilter: (RecommendationBias) -> Unit,
    onToggleLibraryLoggedHistoryFilter: () -> Unit,
    onClearLibraryFreshnessMuscleFilters: () -> Unit,
    onClearLibraryMuscleTargetFilters: () -> Unit,
    onClearLibraryFilters: () -> Unit,
    onOpenCustomExerciseForGeneratedWorkout: () -> Unit,
    onOpenCustomExerciseForBuilder: () -> Unit,
    onCloseCustomExercise: () -> Unit,
    onCustomExerciseDraftChange: (CustomExerciseDraft) -> Unit,
    onCustomExerciseNameChange: (String) -> Unit,
    onGenerateCustomExercise: () -> Unit,
    onUseExistingExercise: (ExerciseSummary) -> Unit,
    onSaveCustomExercise: () -> Unit,
    onPendingSelectionConsumed: () -> Unit,
    onAddExerciseToExistingTemplate: (Long, ExerciseSummary) -> Unit,
    onCreateTemplateFromExercise: (String, ExerciseSummary) -> Unit,
    onManualNameChange: (String) -> Unit,
    onManualIntensityCategoryChange: (ExerciseIntensityCategory) -> Unit,
    onRemoveManualExercise: (Long) -> Unit,
    onAddExercisesToBuilder: (List<ExerciseSummary>) -> Unit,
    onStartManualWorkout: () -> Unit,
    onSaveManualTemplate: () -> Unit,
    onFullscreenFlowChange: (Boolean) -> Unit,
    debugSurfaceOverride: String? = null,
) {
    val generateVisibility = remember(features) { resolveGenerateFeatureVisibility(features) }
    val useTemplates = features.generate.exerciseTemplates && generateVisibility.adHocGenerator
    if (generateVisibility.useMinimalLayout && !useTemplates) {
        MinimalGenerateScreen(
            state = state,
            showAdHocGenerator = generateVisibility.adHocGenerator,
            onGenerate = onGenerate,
            onStartGenerated = onStartGenerated,
            onShowExerciseDetail = onShowExerciseDetail,
        )
        return
    }

    var showBuilderSheet by remember { mutableStateOf(false) }
    var showSwapSheet by remember { mutableStateOf(false) }
    var showBuilderAddSheet by remember { mutableStateOf(false) }
    var showGeneratedAddScreen by remember { mutableStateOf(false) }
    var showGeneratedSaveDialog by remember { mutableStateOf(false) }
    val activeProfile = state.profile
    val generated = state.generatedWorkout
    val inTemplate = useTemplates && templates.visible
    var templatePicker by remember { mutableStateOf(false) }
    var substitute by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(useTemplates, activeProfile, generated, state.equipmentByLocation,
        state.history, state.activeSession?.startedAtUtc, templates.epoch, state.recommendationBiasByExerciseId) {
        if (useTemplates) templates.bind(state, fallback = generateForDay) else templates.resetIfNeeded()
    }
    val coveredTargets = generated?.exercises?.map { it.targetMuscleGroup }?.distinct().orEmpty()
    val projectedMuscleInsights = state.projectedMuscleInsights
    val projectedMovementInsights = state.projectedMovementInsights
    val splitName = activeProfile?.let { profile ->
        state.splitPrograms.firstOrNull { it.id == profile.splitProgramId }?.name
    }.orEmpty()
    val builderCardTitle = if (state.editingTemplateId != null) "${state.manualWorkoutName} (Editing)" else state.manualWorkoutName
    val builderCardSubtitle = when {
        state.manualWorkoutItems.isEmpty() -> "Manual builder is empty."
        state.editingTemplateId != null -> "${state.manualWorkoutItems.size} exercises in saved template"
        else -> "${state.manualWorkoutItems.size} exercises queued"
    }

    DisposableEffect(Unit) {
        onDispose { onFullscreenFlowChange(false) }
    }

    LaunchedEffect(debugSurfaceOverride, state.manualWorkoutItems, generateVisibility.manualBuilder) {
        if (generateVisibility.manualBuilder && debugSurfaceOverride.isDebugManualBuilderSurface()) {
            showBuilderSheet = true
        }
    }

    LaunchedEffect(debugSurfaceOverride, generated, generateVisibility.workoutEditing) {
        if (generateVisibility.workoutEditing && debugSurfaceOverride.isDebugGeneratedSwapSurface() && generated != null) {
            showSwapSheet = true
        }
    }

    if ((showGeneratedAddScreen && generateVisibility.workoutEditing) || (templatePicker && inTemplate)) {
        AddExercisesFlowScreen(
            state = state,
            onDismiss = { showGeneratedAddScreen = false; templatePicker = false },
            onConfirmAdd = { selected ->
                showGeneratedAddScreen = false
                if (templatePicker && inTemplate) {
                    templatePicker = false
                    val replacement = substitute
                    val additions = selected.map { it.id }.distinct()
                    if (replacement == null) templates.change(templates.ids + additions)
                    else if (additions.size == 1 && additions.first() !in templates.ids) {
                        templates.change(templates.ids.map { if (it == replacement) additions.first() else it })
                    } else templates.showError("Choose one exercise that isn't already in this list.")
                } else onAddExercisesToGeneratedWorkout(selected)
            },
            onQueryChange = onLibraryQueryChange,
            onToggleSearch = onToggleLibrarySearch,
            onToggleFavoritesOnly = onToggleLibraryFavoritesOnly,
            onToggleEquipmentFilter = onToggleLibraryEquipmentFilter,
            onToggleEquipmentLocationFilter = onToggleLibraryEquipmentLocationFilter,
            onToggleTargetMuscleFilter = onToggleLibraryTargetMuscleFilter,
            onTogglePrimeMoverFilter = onToggleLibraryPrimeMoverFilter,
            onToggleFreshnessMuscleFilter = onToggleLibraryFreshnessMuscleFilter,
            onToggleMuscleTargetBucketFilter = onToggleLibraryMuscleTargetBucketFilter,
            onToggleMuscleTargetSubcategoryFilter = onToggleLibraryMuscleTargetSubcategoryFilter,
            onToggleRecommendationBiasFilter = onToggleLibraryRecommendationBiasFilter,
            onToggleLoggedHistoryFilter = onToggleLibraryLoggedHistoryFilter,
            onClearFreshnessMuscleFilters = onClearLibraryFreshnessMuscleFilters,
            onClearMuscleTargetFilters = onClearLibraryMuscleTargetFilters,
            onClearFilters = onClearLibraryFilters,
            onShowDetail = onShowExerciseDetail,
            onOpenCustomExercise = onOpenCustomExerciseForGeneratedWorkout,
            onCloseCustomExercise = onCloseCustomExercise,
            onCustomExerciseDraftChange = onCustomExerciseDraftChange,
            onCustomExerciseNameChange = onCustomExerciseNameChange,
            onGenerateCustomExercise = onGenerateCustomExercise,
            onUseExistingExercise = onUseExistingExercise,
            onSaveCustomExercise = onSaveCustomExercise,
            onPendingSelectionConsumed = onPendingSelectionConsumed,
            onAddExerciseToExistingTemplate = onAddExerciseToExistingTemplate,
            onCreateTemplateFromExercise = onCreateTemplateFromExercise,
            onRunAiSearch = onRunAiSearch,
            onClearAiSearch = onClearAiSearch,
            allowCustomExercises = generateVisibility.customExercises,
            allowAiSearch = generateVisibility.aiSearch,
        )
        return
    }

    if (showBuilderAddSheet && generateVisibility.manualBuilder) {
        AddExercisesFlowScreen(
            state = state,
            onDismiss = { showBuilderAddSheet = false },
            onConfirmAdd = { selected ->
                showBuilderAddSheet = false
                onAddExercisesToBuilder(selected)
            },
            onQueryChange = onLibraryQueryChange,
            onToggleSearch = onToggleLibrarySearch,
            onToggleFavoritesOnly = onToggleLibraryFavoritesOnly,
            onToggleEquipmentFilter = onToggleLibraryEquipmentFilter,
            onToggleEquipmentLocationFilter = onToggleLibraryEquipmentLocationFilter,
            onToggleTargetMuscleFilter = onToggleLibraryTargetMuscleFilter,
            onTogglePrimeMoverFilter = onToggleLibraryPrimeMoverFilter,
            onToggleFreshnessMuscleFilter = onToggleLibraryFreshnessMuscleFilter,
            onToggleMuscleTargetBucketFilter = onToggleLibraryMuscleTargetBucketFilter,
            onToggleMuscleTargetSubcategoryFilter = onToggleLibraryMuscleTargetSubcategoryFilter,
            onToggleRecommendationBiasFilter = onToggleLibraryRecommendationBiasFilter,
            onToggleLoggedHistoryFilter = onToggleLibraryLoggedHistoryFilter,
            onClearFreshnessMuscleFilters = onClearLibraryFreshnessMuscleFilters,
            onClearMuscleTargetFilters = onClearLibraryMuscleTargetFilters,
            onClearFilters = onClearLibraryFilters,
            onShowDetail = onShowExerciseDetail,
            onOpenCustomExercise = onOpenCustomExerciseForBuilder,
            onCloseCustomExercise = onCloseCustomExercise,
            onCustomExerciseDraftChange = onCustomExerciseDraftChange,
            onCustomExerciseNameChange = onCustomExerciseNameChange,
            onGenerateCustomExercise = onGenerateCustomExercise,
            onUseExistingExercise = onUseExistingExercise,
            onSaveCustomExercise = onSaveCustomExercise,
            onPendingSelectionConsumed = onPendingSelectionConsumed,
            onAddExerciseToExistingTemplate = onAddExerciseToExistingTemplate,
            onCreateTemplateFromExercise = onCreateTemplateFromExercise,
            onRunAiSearch = onRunAiSearch,
            onClearAiSearch = onClearAiSearch,
            allowCustomExercises = generateVisibility.customExercises,
            allowAiSearch = generateVisibility.aiSearch,
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (useTemplates) {
            TemplateModeSelector(templates) { day ->
                if (day != null && generated?.focusKey != day) generateForDay(day)
            }
        }
        if (inTemplate) {
            ExerciseTemplatePanel(
                templates, state,
                onProgressWorkout = onProgressWorkout,
                onSwap = { showSwapSheet = true },
                onPick = { id -> substitute = id; templatePicker = true },
                onDetails = onShowExerciseDetail,
                onHistory = onOpenExerciseHistory,
            )
        }
        if (!inTemplate && generateVisibility.adHocGenerator) {
            RichHeroCard(
                eyebrow = "Smart Generator",
                title = activeProfile?.let { state.splitPrograms.firstOrNull { split -> split.id == it.splitProgramId }?.name ?: "Adaptive" } ?: "Adaptive",
                subtitle = activeProfile?.let { "${it.goal} • ${it.durationMinutes} min • ${it.workoutStyle}" } ?: "Profile-driven workout generation",
            ) {
                Text("The workout detail lives in a bottom sheet so the generator screen stays compact.")
                Button(onClick = onGenerate) { Text("Generate workout") }
            }

            StatRail(
                items = listOf(
                    Triple("Generated", (generated?.exercises?.size ?: 0).toString(), "exercises"),
                    Triple("Targets", (if (projectedMuscleInsights.isNotEmpty()) projectedMuscleInsights.size else coveredTargets.size).toString(), "tracked"),
                    Triple("Duration", (generated?.estimatedMinutes ?: activeProfile?.durationMinutes ?: 0).toString(), "min"),
                ),
            )

            if (generated == null) {
                CompactSectionCard(title = "Suggestions", subtitle = "Keep the screen useful before generation") {
                    SuggestionRow(
                        title = "Use your active location mode",
                        subtitle = "Equipment availability is already constraining generation behind the scenes.",
                        badge = "Mode",
                    )
                    if (generateVisibility.manualBuilder) {
                        Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                        SuggestionRow(
                            title = "Manual and smart can coexist",
                            subtitle = "Search the library, add a few anchor lifts, then generate around them later.",
                            badge = "Mix",
                        )
                    }
                }
            }
        }

        if (!inTemplate && generateVisibility.adHocGenerator) state.generatedWorkout?.let { workout ->
            if (useTemplates && templates.context != null && workout.exercises.isNotEmpty()) {
                TextButton(onClick = {
                    templates.begin(
                        TemplateDraft(
                            name = uniqueTemplateName("Main", templates.shelf.lists),
                            ids = workout.exercises.map { it.exerciseId }.distinct(),
                            focus = templates.context?.day.orEmpty(),
                        ),
                    )
                }) { Text("Use these exercises as a template") }
            }
            GeneratedWorkoutCard(
                workout = workout,
                recommendationBiasByExerciseId = state.recommendationBiasByExerciseId,
                onSwapGenerated = if (generateVisibility.workoutEditing) ({ showSwapSheet = true }) else null,
                onSaveGenerated = if (generateVisibility.savedTemplates) ({ showGeneratedSaveDialog = true }) else null,
                onStartGenerated = onStartGenerated,
                onShowExerciseDetail = onShowExerciseDetail,
                onAddExercise = if (generateVisibility.workoutEditing) ({ showGeneratedAddScreen = true }) else null,
                onRemoveExercise = if (generateVisibility.workoutEditing) onRemoveGeneratedExercise else null,
                onOpenExerciseHistory = onOpenExerciseHistory,
                onOpenExerciseVideos = onOpenExerciseVideos,
            )

            CompactSectionCard(
                title = "Projected Muscle Contribution",
                subtitle = "What this workout is set up to hit",
            ) {
                if (projectedMuscleInsights.isNotEmpty()) {
                    projectedMuscleInsights.take(8).forEach { insight ->
                        WorkoutListRow(
                            title = insight.muscle,
                            subtitle = "Projected share ${percentString(insight.share)} • ${insight.exerciseCount} exercise${if (insight.exerciseCount == 1) "" else "s"}",
                            detail = "Contribution ${decimalString(insight.contribution)}",
                            actionLabel = "",
                            onAction = {},
                            showAction = false,
                        )
                    }
                } else {
                    coveredTargets.forEach { target ->
                        val count = workout.exercises.count { it.targetMuscleGroup == target }
                        WorkoutListRow(
                            title = target,
                            subtitle = "$count exercise${if (count == 1) "" else "s"}",
                            detail = workout.exercises.filter { it.targetMuscleGroup == target }.joinToString(limit = 2) { it.name },
                            actionLabel = "",
                            onAction = {},
                            showAction = false,
                        )
                    }
                }
            }

            if (projectedMovementInsights.isNotEmpty()) {
                CompactSectionCard(
                    title = "Projected Movement Coverage",
                    subtitle = "Pattern and plane coverage for this session",
                ) {
                    projectedMovementInsights.take(8).forEach { insight ->
                        WorkoutListRow(
                            title = insight.label,
                            subtitle = when (insight.kind) {
                                "laterality" -> "Projected unilateral share ${percentString(insight.share)}"
                                else -> "Projected share ${percentString(insight.share)}"
                            },
                            detail = when (insight.kind) {
                                "laterality" -> "${insight.exerciseCount} tagged exercise${if (insight.exerciseCount == 1) "" else "s"}"
                                else -> "Exposure ${decimalString(insight.exposure)} • ${insight.exerciseCount} exercise${if (insight.exerciseCount == 1) "" else "s"}"
                            },
                            actionLabel = "",
                            onAction = {},
                            showAction = false,
                        )
                    }
                }
            }
        }

        if (!inTemplate && generateVisibility.manualBuilder) {
            CompactSectionCard(
                title = builderCardTitle,
                subtitle = builderCardSubtitle,
                menuItems = buildList {
                    add("Open builder" to { showBuilderSheet = true })
                    add("Start manual workout" to onStartManualWorkout)
                    if (generateVisibility.savedTemplates) {
                        add((if (state.editingTemplateId != null) "Update template" else "Save template") to onSaveManualTemplate)
                    }
                },
            ) {
                OutlinedTextField(
                    value = state.manualWorkoutName,
                    onValueChange = onManualNameChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Workout name") },
                )
                WorkoutIntensityCategorySelector(
                    label = "Workout intensity",
                    selected = state.manualWorkoutIntensityCategory,
                    onSelect = onManualIntensityCategoryChange,
                )
                if (state.manualWorkoutItems.isEmpty()) {
                    SuggestionRow(
                        title = "Builder is empty",
                        subtitle = "Use Library > Add to send exercises here, then start your workout from the sheet.",
                        badge = "Build",
                    )
                } else {
                    WorkoutPreviewStack(
                        exercises = state.manualWorkoutItems,
                        footer = "${state.manualWorkoutItems.size} exercises queued",
                        recommendationBiasByExerciseId = state.recommendationBiasByExerciseId,
                        onOpenExerciseHistory = onOpenExerciseHistory,
                        onOpenExerciseVideos = onOpenExerciseVideos,
                    )
                }
            }
        }
    }

    if (showBuilderSheet && generateVisibility.manualBuilder) {
        ManualBuilderSheet(
            title = state.manualWorkoutName,
            intensityCategory = state.manualWorkoutIntensityCategory,
            isEditingTemplate = state.editingTemplateId != null,
            items = state.manualWorkoutItems,
            recommendationBiasByExerciseId = state.recommendationBiasByExerciseId,
            onDismiss = { showBuilderSheet = false },
            onTitleChange = onManualNameChange,
            onIntensityCategoryChange = onManualIntensityCategoryChange,
            onRemoveExercise = onRemoveManualExercise,
            onAddExercise = {
                showBuilderSheet = false
                showBuilderAddSheet = true
            },
            onOpenExerciseHistory = onOpenExerciseHistory,
            onOpenExerciseVideos = onOpenExerciseVideos,
            onSaveTemplate = if (generateVisibility.savedTemplates) ({
                showBuilderSheet = false
                onSaveManualTemplate()
            }) else null,
            onStartWorkout = {
                showBuilderSheet = false
                onStartManualWorkout()
            },
        )
    }

    if (showSwapSheet && ((generateVisibility.workoutEditing && generated != null) || inTemplate)) {
        SwapWorkoutSheet(
            splitName = splitName,
            currentFocus = if (inTemplate) templates.context?.day else generated?.focusKey,
            onDismiss = { showSwapSheet = false },
            onSelectFocus = { focus ->
                showSwapSheet = false
                if (inTemplate) templates.bind(state, focus) else onSwapGenerated(focus)
            },
        )
    }

    if (showGeneratedSaveDialog && generated != null) {
        TemplateNameDialog(
            title = "Save generated workout",
            initialValue = generated.title,
            confirmLabel = "Save",
            onDismiss = { showGeneratedSaveDialog = false },
            onConfirm = { name ->
                showGeneratedSaveDialog = false
                onSaveGenerated(name)
            },
        )
    }
}

@Composable
private fun MinimalGenerateScreen(
    state: AppUiState,
    showAdHocGenerator: Boolean,
    onGenerate: () -> Unit,
    onStartGenerated: () -> Unit,
    onShowExerciseDetail: (Long) -> Unit,
) {
    val workout = state.generatedWorkout.takeIf { showAdHocGenerator }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 132.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (showAdHocGenerator) {
            item {
                RichHeroCard(
                    eyebrow = "Generator",
                    title = if (workout == null) "Your next workout" else "Try a different session",
                    subtitle = state.profile?.let { "${it.durationMinutes} min • ${it.goal}" }
                        ?: "One focused workout at a time.",
                ) {
                    Button(onClick = onGenerate, modifier = Modifier.fillMaxWidth()) {
                        Text(if (workout == null) "Generate workout" else "Generate another")
                    }
                }
            }
        }
        workout?.let { generated ->
            item {
                FeatureCard {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(generated.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${generated.exercises.size} exercises • ${generated.estimatedMinutes} min",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        generated.exercises.forEach { exercise ->
                            WorkoutListRow(
                                title = exercise.name,
                                subtitle = "${exercise.sets} sets • ${exercise.repRange}",
                                detail = exercise.targetMuscleGroup,
                                actionLabel = "Details",
                                onAction = { onShowExerciseDetail(exercise.exerciseId) },
                            )
                        }
                        Button(onClick = onStartGenerated, modifier = Modifier.fillMaxWidth()) {
                            Text("Start workout")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LibraryScreen(
    state: AppUiState,
    features: AppFeatureConfig,
    onToggleSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onToggleEquipmentFilter: (String) -> Unit,
    onToggleEquipmentLocationFilter: (LibraryEquipmentLocation?) -> Unit,
    onToggleTargetMuscleFilter: (String) -> Unit,
    onTogglePrimeMoverFilter: (String) -> Unit,
    onToggleFreshnessMuscleFilter: (String) -> Unit,
    onToggleMuscleTargetBucketFilter: (String) -> Unit,
    onToggleMuscleTargetSubcategoryFilter: (String) -> Unit,
    onToggleRecommendationBiasFilter: (RecommendationBias) -> Unit,
    onToggleLoggedHistoryFilter: () -> Unit,
    onClearFreshnessMuscleFilters: () -> Unit,
    onClearMuscleTargetFilters: () -> Unit,
    onClearFilters: () -> Unit,
    onDiscoverExercises: () -> Unit,
    onClearExerciseDiscovery: () -> Unit,
    onRunAiSearch: () -> Unit,
    onClearAiSearch: () -> Unit,
    onShowDetail: (Long) -> Unit,
    onAddToBuilder: (ExerciseSummary) -> Unit,
    onAddToMyPlan: (ExerciseSummary) -> Unit,
    onExploreFamily: (ExerciseSummary) -> Unit,
    onToggleFavorite: (ExerciseSummary) -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onOpenExerciseVideos: (Long, String) -> Unit,
    onAddExerciseToExistingTemplate: (Long, ExerciseSummary) -> Unit,
    onCreateTemplateFromExercise: (String, ExerciseSummary) -> Unit,
    onOpenCustomExercise: () -> Unit,
    onCloseCustomExercise: () -> Unit,
    onCustomExerciseDraftChange: (CustomExerciseDraft) -> Unit,
    onCustomExerciseNameChange: (String) -> Unit,
    onGenerateCustomExercise: () -> Unit,
    onUseExistingExercise: (ExerciseSummary) -> Unit,
    onSaveCustomExercise: () -> Unit,
    onBack: (() -> Unit)? = null,
    debugSurfaceOverride: String? = null,
) {
    if (
        features.global.customExercises &&
            features.library.customExercises &&
            state.customExerciseDraft != null &&
            state.customExerciseDestination == CustomExerciseDestination.Library
    ) {
        CustomExerciseEditorScreen(
            draft = state.customExerciseDraft,
            onBack = onCloseCustomExercise,
            onDraftChange = onCustomExerciseDraftChange,
            onNameChange = onCustomExerciseNameChange,
            onGenerate = onGenerateCustomExercise,
            onUseExistingExercise = onUseExistingExercise,
            onSave = onSaveCustomExercise,
        )
        return
    }

    var showFilterSheet by remember { mutableStateOf(false) }
    var existingTemplateTarget by remember { mutableStateOf<ExerciseSummary?>(null) }
    var newTemplateTarget by remember { mutableStateOf<ExerciseSummary?>(null) }

    LaunchedEffect(debugSurfaceOverride) {
        if (debugSurfaceOverride.isDebugLibraryFilterSurface()) {
            showFilterSheet = true
        }
    }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = 16.dp,
                    top = if (onBack != null) 4.dp else 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (onBack != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 52.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowLeft,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Text(
                        "Library",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontFamily = DisplayFamily,
                        fontSize = 28.sp,
                        letterSpacing = 0.02.em,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (state.librarySearchVisible) {
                    OutlinedTextField(
                        value = state.libraryQuery,
                        onValueChange = onQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        singleLine = true,
                        placeholder = { Text("Search exercises") },
                        trailingIcon = {
                            IconButton(onClick = onToggleSearch) {
                                Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close search")
                            }
                        },
                    )
                } else {
                    if (features.global.customExercises && features.library.customExercises) {
                        LibraryToolbarIconButton(
                            onClick = onOpenCustomExercise,
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Add custom exercise",
                        )
                    }
                    if (features.library.filters) {
                        OutlinedButton(
                            onClick = { showFilterSheet = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                        ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = "Open filters",
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (state.libraryFilters.activeCount() == 0) {
                                "Filters"
                            } else {
                                "Filters ${state.libraryFilters.activeCount()}"
                            },
                        )
                        }
                    }
                    if (features.library.favorites) {
                        LibraryToolbarIconButton(
                            onClick = onToggleFavoritesOnly,
                            imageVector = if (state.libraryFilters.favoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = if (state.libraryFilters.favoritesOnly) "Show all exercises" else "Show favorites only",
                            selected = state.libraryFilters.favoritesOnly,
                        )
                    }
                    if (features.library.search) {
                        LibraryToolbarIconButton(
                            onClick = onToggleSearch,
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search exercises",
                        )
                    }
                }
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 132.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (state.librarySearchVisible && features.aiEnabled && features.library.aiSearch) {
                    item(key = "exercise-ai-search") {
                        val libraryVisibility = resolveLibraryFeatureVisibility(features)
                        ExerciseAiSearchPanel(
                            query = state.libraryQuery,
                            result = state.exerciseAiSearchResult,
                            isLoading = state.exerciseAiSearchLoading,
                            errorMessage = state.exerciseAiSearchError,
                            onSearch = onRunAiSearch,
                            onClear = onClearAiSearch,
                        ) { match ->
                            ExerciseListCard(
                                exercise = match.exercise,
                                sparkline = state.exerciseSparklinesById[match.exercise.id],
                                onDetails = { onShowDetail(match.exercise.id) },
                                onAdd = { onAddToBuilder(match.exercise) },
                                onExploreFamily = { onExploreFamily(match.exercise) },
                                onToggleFavorite = { onToggleFavorite(match.exercise) },
                                onOpenExerciseHistory = { onOpenExerciseHistory(match.exercise.id, match.exercise.name) },
                                onOpenExerciseVideos = { onOpenExerciseVideos(match.exercise.id, match.exercise.name) },
                                onAddToExistingTemplate = { existingTemplateTarget = match.exercise },
                                onCreateTemplateFromExercise = { newTemplateTarget = match.exercise },
                                showBuilderAction = libraryVisibility.builderAction,
                                showTemplateActions = libraryVisibility.templateActions,
                                showFavoriteAction = libraryVisibility.favorites,
                            )
                        }
                    }
                }
                if (features.aiEnabled && features.library.aiDiscovery) item(key = "exercise-discovery") {
                    ExerciseDiscoveryPanel(
                        result = state.exerciseDiscoveryResult,
                        isLoading = state.exerciseDiscoveryLoading,
                        errorMessage = state.exerciseDiscoveryError,
                        activeFilterCount = state.libraryFilters.activeCount(),
                        onDiscover = onDiscoverExercises,
                        onClear = onClearExerciseDiscovery,
                        onClearFilters = onClearFilters,
                        onShowDetail = onShowDetail,
                        onAddToBuilder = onAddToBuilder,
                        onAddToMyPlan = onAddToMyPlan,
                        onExploreFamily = onExploreFamily,
                        onToggleFavorite = onToggleFavorite,
                        onOpenExerciseHistory = onOpenExerciseHistory,
                        onOpenExerciseVideos = onOpenExerciseVideos,
                        onAddToExistingTemplate = { existingTemplateTarget = it },
                        onCreateTemplateFromExercise = { newTemplateTarget = it },
                    )
                }
                items(state.libraryResults, key = { it.id }) { exercise ->
                    val libraryVisibility = resolveLibraryFeatureVisibility(features)
                    ExerciseListCard(
                        exercise = exercise,
                        sparkline = state.exerciseSparklinesById[exercise.id],
                        onDetails = { onShowDetail(exercise.id) },
                        onAdd = { onAddToBuilder(exercise) },
                        onExploreFamily = { onExploreFamily(exercise) },
                        onToggleFavorite = { onToggleFavorite(exercise) },
                        onOpenExerciseHistory = { onOpenExerciseHistory(exercise.id, exercise.name) },
                        onOpenExerciseVideos = { onOpenExerciseVideos(exercise.id, exercise.name) },
                        onAddToExistingTemplate = { existingTemplateTarget = exercise },
                        onCreateTemplateFromExercise = { newTemplateTarget = exercise },
                        showBuilderAction = libraryVisibility.builderAction,
                        showTemplateActions = libraryVisibility.templateActions,
                        showFavoriteAction = libraryVisibility.favorites,
                    )
                }
            }
        }
    }

    if (showFilterSheet && features.library.filters) {
        LibraryFilterSheet(
            facets = state.libraryFacets,
            filters = state.libraryFilters,
            forceExpanded = debugSurfaceOverride.isDebugLibraryFilterSurface(),
            onDismiss = { showFilterSheet = false },
            onClearFilters = onClearFilters,
            onToggleEquipment = onToggleEquipmentFilter,
            onToggleEquipmentLocation = onToggleEquipmentLocationFilter,
            onToggleTargetMuscle = onToggleTargetMuscleFilter,
            onTogglePrimeMover = onTogglePrimeMoverFilter,
            onToggleFreshnessMuscle = onToggleFreshnessMuscleFilter,
            onToggleMuscleTargetBucket = onToggleMuscleTargetBucketFilter,
            onToggleMuscleTargetSubcategory = onToggleMuscleTargetSubcategoryFilter,
            onToggleRecommendationBias = onToggleRecommendationBiasFilter,
            onToggleLoggedHistory = onToggleLoggedHistoryFilter,
            onClearFreshnessMuscleFilters = onClearFreshnessMuscleFilters,
            onClearMuscleTargetFilters = onClearMuscleTargetFilters,
        )
    }

    existingTemplateTarget?.let { exercise ->
        ExerciseTemplatePickerDialog(
            exercise = exercise,
            templates = state.templates,
            templateExerciseIds = effectiveTemplateExerciseIds(state),
            onDismiss = { existingTemplateTarget = null },
            onSelectTemplate = { template ->
                existingTemplateTarget = null
                onAddExerciseToExistingTemplate(template.id, exercise)
            },
            onCreateNewTemplate = {
                existingTemplateTarget = null
                newTemplateTarget = exercise
            },
        )
    }

    newTemplateTarget?.let { exercise ->
        TemplateNameDialog(
            title = "Add to new template",
            initialValue = "",
            confirmLabel = "Create",
            onDismiss = { newTemplateTarget = null },
            onConfirm = { name ->
                newTemplateTarget = null
                onCreateTemplateFromExercise(name, exercise)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseFamilySheet(
    family: ExerciseFamily?,
    loadingSeed: ExerciseSummary?,
    errorMessage: String?,
    trail: List<ExerciseSummary>,
    templates: List<TemplateSummary>,
    templateExerciseIds: Map<Long, Set<Long>>,
    onDismiss: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onExplore: (ExerciseSummary) -> Unit,
    onShowDetail: (Long) -> Unit,
    onAddToBuilder: (ExerciseSummary) -> Unit,
    onAddToMyPlan: (ExerciseSummary) -> Unit,
    onToggleFavorite: (ExerciseSummary) -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onOpenExerciseVideos: (Long, String) -> Unit,
    onAddExerciseToExistingTemplate: (Long, ExerciseSummary) -> Unit,
    onCreateTemplateFromExercise: (String, ExerciseSummary) -> Unit,
) {
    var existingTemplateTarget by remember { mutableStateOf<ExerciseSummary?>(null) }
    var newTemplateTarget by remember { mutableStateOf<ExerciseSummary?>(null) }
    val activeExercise = family?.anchor?.summary ?: loadingSeed ?: trail.lastOrNull()

    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (trail.size > 1) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowLeft,
                            contentDescription = "Back to previous family",
                        )
                    }
                }
                LeadingBadge(
                    label = "FAM",
                    accent = accentForKey(activeExercise?.equipment ?: "family"),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        activeExercise?.name ?: "Exercise family",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        familySubtitle(family, loadingSeed, errorMessage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close family explorer")
                }
            }

            if (trail.size > 1) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    trail.takeLast(4).forEachIndexed { index, exercise ->
                        val isCurrent = index == trail.takeLast(4).lastIndex
                        MiniTag(
                            exercise.name,
                            accent = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        )
                    }
                }
            }

            when {
                errorMessage != null -> ExerciseFamilyMessageState(
                    title = "Could not build this family",
                    message = errorMessage,
                    primaryLabel = "Retry",
                    onPrimary = onRetry,
                    secondaryLabel = "Close",
                    onSecondary = onDismiss,
                )
                loadingSeed != null -> ExerciseFamilyLoadingState(seed = loadingSeed)
                family != null && family.sections.isEmpty() -> ExerciseFamilyMessageState(
                    title = "No close relatives yet",
                    message = "This exercise does not have enough shared muscle, equipment, or movement data to build a useful family.",
                    primaryLabel = "Details",
                    onPrimary = { onShowDetail(family.anchor.summary.id) },
                    secondaryLabel = "Close",
                    onSecondary = onDismiss,
                )
                family != null -> {
                    FamilyAnchorSnapshot(family = family)
                    family.sections.forEach { section ->
                        ExerciseFamilySectionBlock(
                            section = section,
                            onExplore = onExplore,
                            onShowDetail = onShowDetail,
                            onAddToBuilder = onAddToBuilder,
                            onAddToMyPlan = onAddToMyPlan,
                            onToggleFavorite = onToggleFavorite,
                            onOpenExerciseHistory = onOpenExerciseHistory,
                            onOpenExerciseVideos = onOpenExerciseVideos,
                            onAddToExistingTemplate = { existingTemplateTarget = it },
                            onCreateTemplateFromExercise = { newTemplateTarget = it },
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
        }
    }

    existingTemplateTarget?.let { exercise ->
        ExerciseTemplatePickerDialog(
            exercise = exercise,
            templates = templates,
            templateExerciseIds = templateExerciseIds,
            onDismiss = { existingTemplateTarget = null },
            onSelectTemplate = { template ->
                existingTemplateTarget = null
                onAddExerciseToExistingTemplate(template.id, exercise)
            },
            onCreateNewTemplate = {
                existingTemplateTarget = null
                newTemplateTarget = exercise
            },
        )
    }

    newTemplateTarget?.let { exercise ->
        TemplateNameDialog(
            title = "Add to new template",
            initialValue = "",
            confirmLabel = "Create",
            onDismiss = { newTemplateTarget = null },
            onConfirm = { name ->
                newTemplateTarget = null
                onCreateTemplateFromExercise(name, exercise)
            },
        )
    }
}

private fun familySubtitle(
    family: ExerciseFamily?,
    loadingSeed: ExerciseSummary?,
    errorMessage: String?,
): String {
    return when {
        errorMessage != null -> "Relationship map paused"
        loadingSeed != null -> "Building related exercise branches"
        family == null -> "Progressions, regressions, and cousins"
        family.relatedExerciseCount == 0 -> "No close catalog relatives"
        else -> "${family.relatedExerciseCount} related exercises across ${family.sections.size} branch${if (family.sections.size == 1) "" else "es"}"
    }
}

@Composable
private fun ExerciseFamilyLoadingState(seed: ExerciseSummary) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f), RoundedCornerShape(8.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(
            "Mapping ${seed.targetMuscleGroup}, ${seed.equipment}, and movement-pattern relatives.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ExerciseFamilyMessageState(
    title: String,
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String,
    onSecondary: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f), RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onPrimary) {
                Text(primaryLabel)
            }
            TextButton(onClick = onSecondary) {
                Text(secondaryLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FamilyAnchorSnapshot(family: ExerciseFamily) {
    val anchor = family.anchor
    FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Current branch", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            ExerciseAttributeText(exercise = anchor.summary)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniTag(anchor.summary.difficulty)
                MiniTag(anchor.summary.mechanics ?: "Open chain")
                anchor.primeMover?.let { MiniTag("Prime: $it", accent = MaterialTheme.colorScheme.primaryContainer) }
                anchor.movementPatterns.take(2).forEach { MiniTag(it) }
            }
        }
    }
}

@Composable
private fun ExerciseFamilySectionBlock(
    section: ExerciseFamilySection,
    onExplore: (ExerciseSummary) -> Unit,
    onShowDetail: (Long) -> Unit,
    onAddToBuilder: (ExerciseSummary) -> Unit,
    onAddToMyPlan: (ExerciseSummary) -> Unit,
    onToggleFavorite: (ExerciseSummary) -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onOpenExerciseVideos: (Long, String) -> Unit,
    onAddToExistingTemplate: (ExerciseSummary) -> Unit,
    onCreateTemplateFromExercise: (ExerciseSummary) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(section.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(section.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        section.candidates.forEach { candidate ->
            ExerciseFamilyCandidateCard(
                candidate = candidate,
                onExplore = { onExplore(candidate.exercise) },
                onShowDetail = { onShowDetail(candidate.exercise.id) },
                onAddToBuilder = { onAddToBuilder(candidate.exercise) },
                onAddToMyPlan = { onAddToMyPlan(candidate.exercise) },
                onToggleFavorite = { onToggleFavorite(candidate.exercise) },
                onOpenExerciseHistory = { onOpenExerciseHistory(candidate.exercise.id, candidate.exercise.name) },
                onOpenExerciseVideos = { onOpenExerciseVideos(candidate.exercise.id, candidate.exercise.name) },
                onAddToExistingTemplate = { onAddToExistingTemplate(candidate.exercise) },
                onCreateTemplateFromExercise = { onCreateTemplateFromExercise(candidate.exercise) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseFamilyCandidateCard(
    candidate: ExerciseFamilyCandidate,
    onExplore: () -> Unit,
    onShowDetail: () -> Unit,
    onAddToBuilder: () -> Unit,
    onAddToMyPlan: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenExerciseHistory: () -> Unit,
    onOpenExerciseVideos: () -> Unit,
    onAddToExistingTemplate: () -> Unit,
    onCreateTemplateFromExercise: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f), shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.26f))
            .clickable(onClick = onShowDetail)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            LeadingBadge(
                label = equipmentBadgeLabel(candidate.exercise.equipment),
                accent = accentForKey(candidate.exercise.equipment),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(candidate.exercise.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(candidate.relationshipLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                ExerciseAttributeText(exercise = candidate.exercise)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onExplore()
                },
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountTree,
                    contentDescription = "Explore ${candidate.exercise.name} family",
                )
            }
            IconButton(onClick = onAddToBuilder) {
                Icon(
                    imageVector = Icons.Rounded.FitnessCenter,
                    contentDescription = "Add ${candidate.exercise.name} to builder",
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (candidate.exercise.favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = if (candidate.exercise.favorite) {
                        "Unfavorite ${candidate.exercise.name}"
                    } else {
                        "Favorite ${candidate.exercise.name}"
                    },
                    tint = if (candidate.exercise.favorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box {
                IconButton(onClick = { expanded = true }) {
                    Text(
                        "⋮",
                        modifier = Modifier.semantics { contentDescription = "Exercise actions" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(text = { Text("Explore family") }, onClick = { expanded = false; onExplore() })
                    DropdownMenuItem(text = { Text("Details") }, onClick = { expanded = false; onShowDetail() })
                    DropdownMenuItem(text = { Text("Add to builder") }, onClick = { expanded = false; onAddToBuilder() })
                    DropdownMenuItem(text = { Text("Add to My Plan") }, onClick = { expanded = false; onAddToMyPlan() })
                    DropdownMenuItem(text = { Text("Add to existing template") }, onClick = { expanded = false; onAddToExistingTemplate() })
                    DropdownMenuItem(text = { Text("Add to new template") }, onClick = { expanded = false; onCreateTemplateFromExercise() })
                    DropdownMenuItem(text = { Text("Exercise history") }, onClick = { expanded = false; onOpenExerciseHistory() })
                    DropdownMenuItem(text = { Text("Videos") }, onClick = { expanded = false; onOpenExerciseVideos() })
                    DropdownMenuItem(
                        text = { Text(if (candidate.exercise.favorite) "Unfavorite" else "Favorite") },
                        onClick = { expanded = false; onToggleFavorite() },
                    )
                }
            }
        }
        Text(candidate.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            candidate.sharedSignals.take(4).forEach { MiniTag(it) }
            if (candidate.exercise.loggedSessionCount == 0) {
                MiniTag("New to you")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseDiscoveryPanel(
    result: ExerciseDiscoveryResult?,
    isLoading: Boolean,
    errorMessage: String?,
    activeFilterCount: Int,
    onDiscover: () -> Unit,
    onClear: () -> Unit,
    onClearFilters: () -> Unit,
    onShowDetail: (Long) -> Unit,
    onAddToBuilder: (ExerciseSummary) -> Unit,
    onAddToMyPlan: (ExerciseSummary) -> Unit,
    onExploreFamily: (ExerciseSummary) -> Unit,
    onToggleFavorite: (ExerciseSummary) -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onOpenExerciseVideos: (Long, String) -> Unit,
    onAddToExistingTemplate: (ExerciseSummary) -> Unit,
    onCreateTemplateFromExercise: (ExerciseSummary) -> Unit,
) {
    FeatureCard(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        accentKey = "exercise discovery",
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                LeadingBadge(
                    label = "AI",
                    accent = accentForKey("exercise discovery"),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Exercise discovery", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(
                        discoveryHeaderSubtitle(result, activeFilterCount),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.dp)
                }
            }
            if (!isLoading && result == null) {
                Button(
                    onClick = onDiscover,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Discover")
                }
            } else if (result != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDiscover) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Refresh discovery picks",
                        )
                    }
                    IconButton(onClick = onClear) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear discovery picks",
                        )
                    }
                }
            }

            result?.let { discovery ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiniTag(discoverySourceLabel(discovery.source))
                    MiniTag("${discovery.picks.size} ranked")
                    MiniTag("${discovery.zeroSessionCandidateCount} new matches")
                    if (discovery.appliedFilterLabels.isNotEmpty()) {
                        MiniTag(compactDiscoveryFilterLabel(discovery.appliedFilterLabels))
                    }
                }
            }

            when {
                isLoading -> ExerciseDiscoveryLoadingState()
                errorMessage != null -> ExerciseDiscoveryMessageState(
                    title = "Discovery paused",
                    message = errorMessage,
                    primaryLabel = "Retry",
                    onPrimary = onDiscover,
                    secondaryLabel = if (activeFilterCount > 0) "Clear filters" else null,
                    onSecondary = onClearFilters,
                )
                result != null && result.picks.isEmpty() -> ExerciseDiscoveryMessageState(
                    title = "No good matches",
                    message = result.emptyReason ?: "No eligible discovery picks match this Library context.",
                    primaryLabel = "Retry",
                    onPrimary = onDiscover,
                    secondaryLabel = if (activeFilterCount > 0) "Clear filters" else null,
                    onSecondary = onClearFilters,
                )
                result != null -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    result.picks.forEachIndexed { index, pick ->
                        ExerciseDiscoveryPickRow(
                            pick = pick,
                            onShowDetail = { onShowDetail(pick.exercise.id) },
                            onAddToBuilder = { onAddToBuilder(pick.exercise) },
                            onAddToMyPlan = { onAddToMyPlan(pick.exercise) },
                            onExploreFamily = { onExploreFamily(pick.exercise) },
                            onToggleFavorite = { onToggleFavorite(pick.exercise) },
                            onOpenExerciseHistory = { onOpenExerciseHistory(pick.exercise.id, pick.exercise.name) },
                            onOpenExerciseVideos = { onOpenExerciseVideos(pick.exercise.id, pick.exercise.name) },
                            onAddToExistingTemplate = { onAddToExistingTemplate(pick.exercise) },
                            onCreateTemplateFromExercise = { onCreateTemplateFromExercise(pick.exercise) },
                        )
                        if (index < result.picks.lastIndex) {
                            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExerciseDiscoveryLoadingState() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f), RoundedCornerShape(8.dp))
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        Text(
            "Ranking unseen and low-exposure exercises against your history.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ExerciseDiscoveryMessageState(
    title: String,
    message: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String?,
    onSecondary: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f), RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onPrimary) {
                Text(primaryLabel)
            }
            secondaryLabel?.let { label ->
                TextButton(onClick = onSecondary) {
                    Text(label)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseDiscoveryPickRow(
    pick: ExerciseDiscoveryPick,
    onShowDetail: () -> Unit,
    onAddToBuilder: () -> Unit,
    onAddToMyPlan: () -> Unit,
    onExploreFamily: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenExerciseHistory: () -> Unit,
    onOpenExerciseVideos: () -> Unit,
    onAddToExistingTemplate: () -> Unit,
    onCreateTemplateFromExercise: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f), shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
            .clickable(onClick = onShowDetail)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.82f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "#${pick.rank}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(pick.exercise.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                ExerciseAttributeText(exercise = pick.exercise)
            }
            Box {
                IconButton(onClick = { expanded = true }) {
                    Text(
                        "⋮",
                        modifier = Modifier.semantics { contentDescription = "Exercise actions" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(text = { Text("Details") }, onClick = { expanded = false; onShowDetail() })
                    if (LocalExerciseFamilyEnabled.current) {
                        DropdownMenuItem(text = { Text("Explore family") }, onClick = { expanded = false; onExploreFamily() })
                    }
                    DropdownMenuItem(text = { Text("Add to builder") }, onClick = { expanded = false; onAddToBuilder() })
                    DropdownMenuItem(text = { Text("Add to My Plan") }, onClick = { expanded = false; onAddToMyPlan() })
                    DropdownMenuItem(text = { Text("Add to existing template") }, onClick = { expanded = false; onAddToExistingTemplate() })
                    DropdownMenuItem(text = { Text("Add to new template") }, onClick = { expanded = false; onCreateTemplateFromExercise() })
                    DropdownMenuItem(text = { Text("Exercise history") }, onClick = { expanded = false; onOpenExerciseHistory() })
                    DropdownMenuItem(text = { Text("Videos") }, onClick = { expanded = false; onOpenExerciseVideos() })
                    DropdownMenuItem(
                        text = { Text(if (pick.exercise.favorite) "Unfavorite" else "Favorite") },
                        onClick = { expanded = false; onToggleFavorite() },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onAddToBuilder) {
                Icon(
                    imageVector = Icons.Rounded.FitnessCenter,
                    contentDescription = "Add ${pick.exercise.name} to builder",
                )
            }
            IconButton(onClick = onAddToMyPlan) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = "Add ${pick.exercise.name} to My Plan",
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (pick.exercise.favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                    contentDescription = if (pick.exercise.favorite) {
                        "Unfavorite ${pick.exercise.name}"
                    } else {
                        "Favorite ${pick.exercise.name}"
                    },
                    tint = if (pick.exercise.favorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Text(
            pick.reason,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            pick.whyNow,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniTag(exerciseDiscoveryAngleLabel(pick.discoveryAngle))
            MiniTag(if (pick.exercise.loggedSessionCount == 0) "0 sessions" else "${pick.exercise.loggedSessionCount} sessions")
            MiniTag("${(pick.confidence * 100).roundToInt()}% fit")
            pick.evidence.take(2).forEach { MiniTag(it) }
        }
    }
}

private fun discoveryHeaderSubtitle(result: ExerciseDiscoveryResult?, activeFilterCount: Int): String {
    return when {
        result == null && activeFilterCount == 0 -> "Fresh picks from your full Library context."
        result == null -> "Fresh picks using $activeFilterCount active filter${if (activeFilterCount == 1) "" else "s"}."
        result.appliedFilterLabels.isEmpty() -> "${result.performedExerciseCount} logged exercises compared against the Library."
        else -> compactDiscoveryFilterLabel(result.appliedFilterLabels)
    }
}

private fun discoverySourceLabel(source: ExerciseDiscoverySource): String = when (source) {
    ExerciseDiscoverySource.GEMINI -> "Gemini ranked"
    ExerciseDiscoverySource.DETERMINISTIC_FALLBACK -> "Offline ranked"
}

private fun compactDiscoveryFilterLabel(labels: List<String>): String {
    if (labels.isEmpty()) return "Whole Library"
    val visible = labels.take(2).joinToString(", ")
    val remaining = labels.size - 2
    return if (remaining > 0) "$visible +$remaining" else visible
}

private fun exerciseDiscoveryAngleLabel(angle: String): String {
    return when (angle) {
        "new_to_you" -> "New to you"
        "undertrained_mover" -> "Underused mover"
        "equipment_variety" -> "Equipment variety"
        "movement_pattern_gap" -> "Pattern gap"
        "low_exposure_rotation" -> "Low exposure"
        else -> "Discovery"
    }
}

/**
 * Explicit-trigger AI name matching for the search flows. Renders the trigger
 * button, progress, errors, and matches. Match cards are supplied by the
 * caller so each surface keeps its existing card style and tap targets.
 */
@Composable
private fun GeminiApiKeyDialog(
    credentials: dev.toastlabs.toastlift.data.GeminiSearchCredentials,
    description: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onSaved: () -> Unit,
    onCleared: () -> Unit = {},
) {
    var keyInput by remember { mutableStateOf("") }
    var keyError by remember { mutableStateOf<String?>(null) }
    val savedSuffix = remember(credentials) { credentials.maskedSuffix() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Gemini API key") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(description)
                Text(
                    text = if (savedSuffix != null) {
                        "Key saved on this device ($savedSuffix). Enter a new key below to replace it."
                    } else {
                        "No Gemini API key is saved on this device yet."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = keyInput,
                    onValueChange = {
                        keyInput = it
                        keyError = null
                    },
                    label = { Text(if (savedSuffix != null) "New API key" else "API key") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                )
                keyError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (runCatching { credentials.save(keyInput) }.isSuccess) {
                        onSaved()
                    } else {
                        keyError = "Could not save the key. Check the value and try again."
                    }
                },
                enabled = keyInput.isNotBlank(),
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            Row {
                if (savedSuffix != null) {
                    TextButton(
                        onClick = {
                            if (runCatching { credentials.clear() }.isSuccess) {
                                onCleared()
                            } else {
                                keyError = "Could not remove the key. Try again."
                            }
                        },
                    ) { Text("Remove key") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseAiSearchPanel(
    query: String,
    result: ExerciseAiSearchResult?,
    isLoading: Boolean,
    errorMessage: String?,
    onSearch: () -> Unit,
    onClear: () -> Unit,
    matchCard: @Composable (ExerciseAiSearchMatch) -> Unit,
) {
    val trimmedQuery = query.trim()
    val context = LocalContext.current
    val credentials = remember(context) { dev.toastlabs.toastlift.data.GeminiSearchCredentials(context) }
    val requiresOwnKey = dev.toastlabs.toastlift.BuildConfig.BUILD_TYPE == "zstore"
    var showKeyDialog by remember { mutableStateOf(false) }
    var runAfterKeySave by remember { mutableStateOf(false) }
    val startSearch = {
        if (requiresOwnKey && !credentials.isSaved()) {
            runAfterKeySave = true
            showKeyDialog = true
        } else {
            onSearch()
        }
    }
    if (showKeyDialog) {
        GeminiApiKeyDialog(
            credentials = credentials,
            description = "AI search sends your search text and the exercise catalog to Google Gemini. Your key is stored privately on this device and kept across app updates.",
            confirmLabel = if (runAfterKeySave) "Save and search" else "Save",
            onDismiss = { showKeyDialog = false },
            onSaved = {
                showKeyDialog = false
                if (runAfterKeySave) onSearch()
            },
            onCleared = {
                showKeyDialog = false
                onClear()
            },
        )
    }
    if (trimmedQuery.isBlank() && result == null && !isLoading && errorMessage == null) return
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (requiresOwnKey && !isLoading) {
            TextButton(onClick = { runAfterKeySave = false; showKeyDialog = true }) { Text("Set or change Gemini key") }
        }
        when {
            isLoading -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text(
                        "Matching \"${result?.query ?: trimmedQuery}\" against the full exercise catalog.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            errorMessage != null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f), RoundedCornerShape(8.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        errorMessage,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = startSearch) {
                        Text("Retry")
                    }
                }
            }
            result == null -> {
                OutlinedButton(
                    onClick = startSearch,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = trimmedQuery.isNotBlank(),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("AI search: find exercises for \"$trimmedQuery\"")
                }
            }
            else -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "AI matches for \"${result.query}\"",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniTag(result.model?.let { "Gemini matched" } ?: "AI matched")
                            MiniTag("${result.matches.size} match${if (result.matches.size == 1) "" else "es"}")
                        }
                    }
                    IconButton(onClick = startSearch) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Run AI search again",
                        )
                    }
                    IconButton(onClick = onClear) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Clear AI search matches",
                        )
                    }
                }
                if (result.matches.isEmpty()) {
                    Text(
                        "Not in the library under any known name. Try a different description or add it as a custom exercise.",
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f), RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    result.matches.forEach { match ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            matchCard(match)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MiniTag(exerciseAiSearchMatchTypeLabel(match.matchType))
                                MiniTag("${(match.confidence * 100).roundToInt()}%")
                                Text(
                                    match.explanation,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private enum class HistoryMuscleFilter(val label: String) {
    All("All"),
    Upper("Upper"),
    Lower("Lower"),
    Core("Core"),
}

private enum class HistoryMovementFilter(val label: String) {
    All("All"),
    Patterns("Patterns"),
    Planes("Planes"),
    Laterality("Laterality"),
}

private enum class HistoryBountyCardSort(val label: String) {
    Newest("Newest"),
    Rarity("Rarity"),
    Exercise("Exercise"),
    Type("Type"),
}

private enum class HistoryBountyCardGroup(val label: String) {
    None("None"),
    Rarity("Rarity"),
    Family("Family"),
    Exercise("Exercise"),
    Workout("Workout"),
}

private fun historyMuscleFilterFor(muscle: String): HistoryMuscleFilter? = when (muscle) {
    "Chest", "Back", "Shoulders", "Trapezius", "Biceps", "Triceps", "Forearms" -> HistoryMuscleFilter.Upper
    "Quadriceps", "Glutes", "Hamstrings", "Calves", "Adductors", "Abductors" -> HistoryMuscleFilter.Lower
    "Abdominals" -> HistoryMuscleFilter.Core
    else -> null
}

@Composable
private fun rememberHistoryNavigationState(): HistoryNavigationState {
    val dashboardListState = rememberLazyListState()
    val weeklyMuscleTargetsListState = rememberLazyListState()
    val workoutStatsScrollState = rememberScrollState()
    val statsScrollState = rememberScrollState()
    val milestonesScrollState = rememberScrollState()
    val streakScrollState = rememberScrollState()
    val calendarScrollState = rememberScrollState()
    val tokenBalanceScrollState = rememberScrollState()
    val bountyCardsListState = rememberLazyListState()

    return remember {
        HistoryNavigationState(
            dashboardListState = dashboardListState,
            weeklyMuscleTargetsListState = weeklyMuscleTargetsListState,
            workoutStatsScrollState = workoutStatsScrollState,
            statsScrollState = statsScrollState,
            milestonesScrollState = milestonesScrollState,
            streakScrollState = streakScrollState,
            calendarScrollState = calendarScrollState,
            tokenBalanceScrollState = tokenBalanceScrollState,
            bountyCardsListState = bountyCardsListState,
        )
    }
}

private class HistoryNavigationState(
    val dashboardListState: LazyListState,
    val weeklyMuscleTargetsListState: LazyListState,
    val workoutStatsScrollState: ScrollState,
    val statsScrollState: ScrollState,
    val milestonesScrollState: ScrollState,
    val streakScrollState: ScrollState,
    val calendarScrollState: ScrollState,
    val tokenBalanceScrollState: ScrollState,
    val bountyCardsListState: LazyListState,
) {
    var destination by mutableStateOf("dashboard")
    var selectedMuscleFilter by mutableStateOf(HistoryMuscleFilter.All)
    var selectedMovementFilter by mutableStateOf(HistoryMovementFilter.All)
    var calendarModeName by mutableStateOf(HistoryCalendarMode.Week.name)
    var calendarWeekPage by mutableStateOf<Int?>(null)
    var calendarMonthPage by mutableStateOf<Int?>(null)
    var selectedWeekDateKey by mutableStateOf<String?>(null)
    var selectedMonthDateKey by mutableStateOf<String?>(null)
    var statsFilterName by mutableStateOf(HistoryStatsFilter.AllTime.name)
    var tokenBalanceWindow by mutableStateOf(TokenBalanceWindow.Last7Days)
    var bountyCardSortName by mutableStateOf(HistoryBountyCardSort.Newest.name)
    var bountyCardGroupName by mutableStateOf(HistoryBountyCardGroup.Rarity.name)
    var bountyCardRarityName by mutableStateOf("All")
    var bountyCardFamilyName by mutableStateOf("All")
    var bountyCardScopeName by mutableStateOf("All")
    var workoutsPageIndex by mutableStateOf(0)
    val weeklyMuscleTargetExpandedGroups: SnapshotStateMap<String, Boolean> = mutableStateMapOf()
}

@Composable
private fun HistoryScreen(
    navigationState: HistoryNavigationState,
    features: AppFeatureConfig,
    profile: UserProfile?,
    history: List<HistorySummary>,
    bountyCards: List<EarnedBountyCard>,
    historyWorkoutMetrics: List<HistoryWorkoutMetric>,
    tokenBalanceTrend: AdherenceCurrencyTrend?,
    weeklyMuscleTargets: WeeklyMuscleTargetSummary?,
    topExercise: String?,
    topEquipment: String?,
    strengthScore: StrengthScoreSummary?,
    strengthHorizon: StrengthHorizonSummary?,
    historicalMuscleInsights: List<WorkoutMuscleInsight>,
    historicalMovementInsights: List<WorkoutMovementInsight>,
    onOpenWorkout: (Long) -> Unit,
    onShareWorkout: (Long, HistoryShareFormat) -> Unit,
    onDeleteWorkout: (Long) -> Unit,
    onOpenLibraryMuscleTarget: (String) -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
) {
    val historyVisibility = remember(features, profile?.devInSessionBountiesEnabled) {
        resolveHistoryFeatureVisibility(
            features = features,
            devInSessionBountiesEnabled = profile?.devInSessionBountiesEnabled == true,
        )
    }
    if (!historyVisibility.overviewDashboard) {
        MinimalHistoryScreen(
            navigationState = navigationState,
            history = history,
            showWorkouts = historyVisibility.workouts,
            tokenBalanceTrend = tokenBalanceTrend.takeIf { historyVisibility.tokenSystem },
            weeklyMuscleTargets = weeklyMuscleTargets.takeIf { historyVisibility.weeklyMuscleTargets },
            onOpenWorkout = onOpenWorkout,
            onDeleteWorkout = onDeleteWorkout,
            onOpenLibraryMuscleTarget = onOpenLibraryMuscleTarget,
        )
        return
    }

    var deleteTarget by remember { mutableStateOf<HistorySummary?>(null) }
    var shareTarget by remember { mutableStateOf<HistorySummary?>(null) }
    val workoutPage = remember(history, navigationState.workoutsPageIndex) {
        paginateHistoryWorkouts(
            history = history,
            requestedPageIndex = navigationState.workoutsPageIndex,
        )
    }
    LaunchedEffect(workoutPage.pageIndex) {
        if (navigationState.workoutsPageIndex != workoutPage.pageIndex) {
            navigationState.workoutsPageIndex = workoutPage.pageIndex
        }
    }
    val dashboard = remember(history, historyWorkoutMetrics, profile, topExercise, topEquipment, strengthScore) {
        buildHistoryDashboardData(
            history = history,
            historyWorkoutMetrics = historyWorkoutMetrics,
            weeklyGoal = profile?.weeklyFrequency ?: 4,
            topExercise = topExercise,
            topEquipment = topEquipment,
            strengthScore = strengthScore,
        )
    }
    val filteredHistoricalMuscles = remember(historicalMuscleInsights, navigationState.selectedMuscleFilter) {
        historicalMuscleInsights.filter { insight ->
            navigationState.selectedMuscleFilter == HistoryMuscleFilter.All ||
                historyMuscleFilterFor(insight.muscle) == navigationState.selectedMuscleFilter
        }
    }
    val filteredHistoricalMovements = remember(historicalMovementInsights, navigationState.selectedMovementFilter) {
        historicalMovementInsights.filter { insight ->
            when (navigationState.selectedMovementFilter) {
                HistoryMovementFilter.All -> true
                HistoryMovementFilter.Patterns -> insight.kind == "pattern"
                HistoryMovementFilter.Planes -> insight.kind == "plane"
                HistoryMovementFilter.Laterality -> insight.kind == "laterality"
            }
        }
    }
    val bountyCardsEnabled = historyVisibility.bountyCards
    LaunchedEffect(historyVisibility, navigationState.destination) {
        val destinationAllowed = when (navigationState.destination) {
            "workouts" -> historyVisibility.workouts
            "stats", "milestones", "streak" -> historyVisibility.advancedStats
            "weekly-muscles" -> historyVisibility.weeklyMuscleTargets
            "token-balance" -> historyVisibility.tokenSystem
            "bounty-cards" -> bountyCardsEnabled
            else -> true
        }
        if (!destinationAllowed) {
            navigationState.destination = "dashboard"
        }
    }
    BackHandler(enabled = navigationState.destination != "dashboard") {
        navigationState.destination = "dashboard"
    }

    if (navigationState.destination == "workouts" && historyVisibility.workouts) {
        HistoryWorkoutStatsScreen(
            data = dashboard,
            scrollState = navigationState.workoutStatsScrollState,
            onBack = { navigationState.destination = "dashboard" },
        )
        return
    }
    if (navigationState.destination == "stats" && historyVisibility.advancedStats) {
        HistoryStatsScreen(
            data = dashboard,
            selectedFilterName = navigationState.statsFilterName,
            onSelectedFilterNameChange = { navigationState.statsFilterName = it },
            scrollState = navigationState.statsScrollState,
            onBack = { navigationState.destination = "dashboard" },
        )
        return
    }
    if (navigationState.destination == "milestones" && historyVisibility.advancedStats) {
        HistoryMilestonesScreen(
            data = dashboard,
            scrollState = navigationState.milestonesScrollState,
            onBack = { navigationState.destination = "dashboard" },
        )
        return
    }
    if (navigationState.destination == "streak" && historyVisibility.advancedStats) {
        HistoryStreakScreen(
            data = dashboard,
            scrollState = navigationState.streakScrollState,
            onBack = { navigationState.destination = "dashboard" },
        )
        return
    }
    if (navigationState.destination == "calendar") {
        HistoryCalendarDetailScreen(
            navigationState = navigationState,
            history = history,
            onBack = { navigationState.destination = "dashboard" },
            onOpenWorkout = onOpenWorkout,
            onShareWorkout = onShareWorkout,
            onDeleteWorkout = onDeleteWorkout,
        )
        return
    }
    if (navigationState.destination == "weekly-muscles" && historyVisibility.weeklyMuscleTargets && weeklyMuscleTargets != null) {
        WeeklyMuscleTargetsDetailScreen(
            summary = weeklyMuscleTargets,
            listState = navigationState.weeklyMuscleTargetsListState,
            expandedByGroup = navigationState.weeklyMuscleTargetExpandedGroups,
            onBack = { navigationState.destination = "dashboard" },
            onOpenLibraryMuscleTarget = onOpenLibraryMuscleTarget,
        )
        return
    }
    if (navigationState.destination == "token-balance" && historyVisibility.tokenSystem && tokenBalanceTrend != null) {
        TokenBalanceDetailScreen(
            trend = tokenBalanceTrend,
            selectedWindow = navigationState.tokenBalanceWindow,
            onSelectedWindowChange = { navigationState.tokenBalanceWindow = it },
            scrollState = navigationState.tokenBalanceScrollState,
            onBack = { navigationState.destination = "dashboard" },
        )
        return
    }
    if (navigationState.destination == "bounty-cards" && bountyCardsEnabled) {
        HistoryBountyCardsScreen(
            cards = bountyCards,
            navigationState = navigationState,
            onBack = { navigationState.destination = "dashboard" },
            onOpenWorkout = onOpenWorkout,
        )
        return
    }

    LazyColumn(
        state = navigationState.dashboardListState,
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            HistoryOverviewHeader(
                data = dashboard,
                strengthHorizon = strengthHorizon,
                showWorkouts = historyVisibility.workouts,
                showAdvancedStats = historyVisibility.advancedStats,
                onOpenWorkouts = { navigationState.destination = "workouts" },
                onOpenStats = { navigationState.destination = "stats" },
                onOpenMilestones = { navigationState.destination = "milestones" },
                onOpenStreak = { navigationState.destination = "streak" },
                onOpenCalendar = { navigationState.destination = "calendar" },
                onOpenExerciseHistory = onOpenExerciseHistory,
                bountyCardCount = bountyCards.size,
                onOpenBountyCards = if (bountyCardsEnabled) {
                    { navigationState.destination = "bounty-cards" }
                } else {
                    null
                },
            )
        }
        if (historyVisibility.tokenSystem) {
            item {
                TokenBalanceOverviewCard(
                    trend = tokenBalanceTrend,
                    onOpen = { navigationState.destination = "token-balance" },
                )
            }
        }
        if (historyVisibility.weeklyMuscleTargets) {
            weeklyMuscleTargets?.let { summary ->
                item {
                    WeeklyMuscleTargetsOverviewCard(
                        summary = summary,
                        onOpen = { navigationState.destination = "weekly-muscles" },
                    )
                }
            }
        }
        if (historyVisibility.muscleIndex && historicalMuscleInsights.isNotEmpty()) {
            item {
                CompactSectionCard(
                    title = "Muscle Index",
                    subtitle = "Historical training state with stable filters",
                ) {
                    ChoiceChipRow(
                        values = HistoryMuscleFilter.entries.map(HistoryMuscleFilter::label),
                        selected = navigationState.selectedMuscleFilter.label,
                        onSelect = { label ->
                            navigationState.selectedMuscleFilter =
                                HistoryMuscleFilter.entries.firstOrNull { it.label == label } ?: HistoryMuscleFilter.All
                        },
                    )
                    if (filteredHistoricalMuscles.isEmpty()) {
                        Text(
                            text = "No completed-workout data for this filter yet.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        filteredHistoricalMuscles.take(8).forEach { insight ->
                            WorkoutListRow(
                                title = insight.muscle,
                                subtitle = "Readiness ${percentString(insight.readinessScore)} • ${insight.volumeStatus}",
                                detail = "Weekly stimulus ${decimalString(insight.weeklyStimulus)} • Priority ${decimalString(insight.priorityScore)}",
                                actionLabel = "",
                                onAction = {},
                                showAction = false,
                            )
                        }
                    }
                }
            }
        }
        if (historyVisibility.movementBalance && historicalMovementInsights.isNotEmpty()) {
            item {
                CompactSectionCard(
                    title = "Movement Balance",
                    subtitle = "Historical exposure with stable filters",
                ) {
                    ChoiceChipRow(
                        values = HistoryMovementFilter.entries.map(HistoryMovementFilter::label),
                        selected = navigationState.selectedMovementFilter.label,
                        onSelect = { label ->
                            navigationState.selectedMovementFilter =
                                HistoryMovementFilter.entries.firstOrNull { it.label == label } ?: HistoryMovementFilter.All
                        },
                    )
                    if (filteredHistoricalMovements.isEmpty()) {
                        Text(
                            text = "No completed-workout movement data for this filter yet.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        filteredHistoricalMovements.take(8).forEach { insight ->
                            WorkoutListRow(
                                title = insight.label,
                                subtitle = "Need ${percentString(insight.needScore)}",
                                detail = when (insight.kind) {
                                    "laterality" -> "Current share ${percentString(insight.currentExposure)}"
                                    else -> "Current exposure ${decimalString(insight.currentExposure)}"
                                },
                                actionLabel = "",
                                onAction = {},
                                showAction = false,
                            )
                        }
                    }
                }
            }
        }
        if (historyVisibility.workouts) {
            if (history.isEmpty()) {
                item {
                    CompactSectionCard(title = "How this fills in", subtitle = "History should always explain its future value") {
                        SuggestionRow(
                            title = "Volume tracking",
                            subtitle = "Completed workouts will surface recent exercises, duration trends, and future recovery context here.",
                            badge = "Soon",
                        )
                    }
                }
            } else {
                item(key = "history-workouts-header") {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Workouts",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = historyWorkoutsSummarySubtitle(workoutPage),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            buildHistoryDateSections(workoutPage.entries).forEach { section ->
                item(key = "history-date-${section.dateKey}") {
                    HistoryDateSeparator(section.label)
                }
                items(section.entries, key = { it.id }) { entry ->
                    HistoryEntryCard(
                        entry = entry,
                        onOpen = { onOpenWorkout(entry.id) },
                        onShare = { shareTarget = entry },
                        onDelete = { deleteTarget = entry },
                    )
                }
            }
                if (workoutPage.totalPages > 1) {
                    item(key = "history-workouts-pagination") {
                        HistoryPaginationBar(
                            page = workoutPage,
                            onPrevious = {
                                navigationState.workoutsPageIndex = (workoutPage.pageIndex - 1).coerceAtLeast(0)
                            },
                            onNext = {
                                navigationState.workoutsPageIndex = (workoutPage.pageIndex + 1).coerceAtMost(workoutPage.totalPages - 1)
                            },
                        )
                    }
                }
            }
        }
    }

    shareTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { shareTarget = null },
            title = { Text("Share workout") },
            text = { Text("Choose how ${entry.title} should be shared.") },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = {
                            shareTarget = null
                            onShareWorkout(entry.id, HistoryShareFormat.FormattedText)
                        },
                    ) {
                        Text(HistoryShareFormat.FormattedText.optionLabel)
                    }
                    TextButton(
                        onClick = {
                            shareTarget = null
                            onShareWorkout(entry.id, HistoryShareFormat.Json)
                        },
                    ) {
                        Text(HistoryShareFormat.Json.optionLabel)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { shareTarget = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    deleteTarget?.let { entry ->
        ConfirmActionDialog(
            title = "Delete workout?",
            message = "This removes ${entry.title} from history.",
            confirmLabel = "Delete",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                onDeleteWorkout(entry.id)
            },
        )
    }
}

@Composable
private fun MinimalHistoryScreen(
    navigationState: HistoryNavigationState,
    history: List<HistorySummary>,
    showWorkouts: Boolean,
    tokenBalanceTrend: AdherenceCurrencyTrend?,
    weeklyMuscleTargets: WeeklyMuscleTargetSummary?,
    onOpenWorkout: (Long) -> Unit,
    onDeleteWorkout: (Long) -> Unit,
    onOpenLibraryMuscleTarget: (String) -> Unit,
) {
    var deleteTarget by remember { mutableStateOf<HistorySummary?>(null) }
    val workoutPage = remember(history, navigationState.workoutsPageIndex) {
        paginateHistoryWorkouts(
            history = history,
            requestedPageIndex = navigationState.workoutsPageIndex,
        )
    }
    LaunchedEffect(workoutPage.pageIndex) {
        if (navigationState.workoutsPageIndex != workoutPage.pageIndex) {
            navigationState.workoutsPageIndex = workoutPage.pageIndex
        }
    }
    BackHandler(enabled = navigationState.destination != "dashboard") {
        navigationState.destination = "dashboard"
    }
    if (navigationState.destination == "weekly-muscles" && weeklyMuscleTargets != null) {
        WeeklyMuscleTargetsDetailScreen(
            summary = weeklyMuscleTargets,
            listState = navigationState.weeklyMuscleTargetsListState,
            expandedByGroup = navigationState.weeklyMuscleTargetExpandedGroups,
            onBack = { navigationState.destination = "dashboard" },
            onOpenLibraryMuscleTarget = onOpenLibraryMuscleTarget,
        )
        return
    }
    if (navigationState.destination == "token-balance" && tokenBalanceTrend != null) {
        TokenBalanceDetailScreen(
            trend = tokenBalanceTrend,
            selectedWindow = navigationState.tokenBalanceWindow,
            onSelectedWindowChange = { navigationState.tokenBalanceWindow = it },
            scrollState = navigationState.tokenBalanceScrollState,
            onBack = { navigationState.destination = "dashboard" },
        )
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 132.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        tokenBalanceTrend?.let { trend ->
            item(key = "production-token-system") {
                TokenBalanceOverviewCard(trend = trend, onOpen = { navigationState.destination = "token-balance" })
            }
        }
        weeklyMuscleTargets?.let { targets ->
            item(key = "production-weekly-muscles") {
                WeeklyMuscleTargetsOverviewCard(summary = targets, onOpen = { navigationState.destination = "weekly-muscles" })
            }
        }
        if (showWorkouts) item(key = "production-workouts") {
            CompactSectionCard(
                title = "Workouts",
                subtitle = historyWorkoutsSummarySubtitle(workoutPage),
            ) {
                if (workoutPage.entries.isEmpty()) {
                    Text(
                        "Complete a generated workout to start building your training record.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    workoutPage.entries.forEachIndexed { index, entry ->
                        MinimalHistoryWorkoutRow(
                            entry = entry,
                            onOpen = { onOpenWorkout(entry.id) },
                            onDelete = { deleteTarget = entry },
                        )
                        if (index < workoutPage.entries.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                        }
                    }
                    if (workoutPage.totalPages > 1) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                        HistoryPaginationBar(
                            page = workoutPage,
                            onPrevious = {
                                navigationState.workoutsPageIndex = (workoutPage.pageIndex - 1).coerceAtLeast(0)
                            },
                            onNext = {
                                navigationState.workoutsPageIndex = (workoutPage.pageIndex + 1).coerceAtMost(workoutPage.totalPages - 1)
                            },
                        )
                    }
                }
            }
        }
    }

    deleteTarget?.let { entry ->
        ConfirmActionDialog(
            title = "Delete workout?",
            message = "This removes ${entry.title} from history.",
            confirmLabel = "Delete",
            onDismiss = { deleteTarget = null },
            onConfirm = {
                deleteTarget = null
                onDeleteWorkout(entry.id)
            },
        )
    }
}

@Composable
private fun MinimalHistoryWorkoutRow(
    entry: HistorySummary,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val detail = "${formatHistoryEntryTime(entry)} • ${formatMinutes(entry.durationSeconds)} • ${formatVolume(entry.totalVolume)}"
    val accent = accentForKey("${entry.title} $detail")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LeadingBadge(label = entry.title.take(2).uppercase(), accent = accent)
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    entry.title,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    entry.exerciseNames.joinToString(limit = 3),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "View",
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(onClick = onOpen)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
            )
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Text(
                        "⋮",
                        modifier = Modifier.semantics { contentDescription = "Workout actions" },
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("View") },
                        onClick = {
                            menuExpanded = false
                            onOpen()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryPaginationBar(
    page: HistoryWorkoutPage,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OutlinedButton(
            onClick = onPrevious,
            enabled = page.hasPrevious,
        ) {
            Text("Previous")
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Page ${page.pageIndex + 1} of ${page.totalPages}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "${page.rangeStart}–${page.rangeEnd} of ${page.totalWorkouts}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedButton(
            onClick = onNext,
            enabled = page.hasNext,
        ) {
            Text("Next")
        }
    }
}

@Composable
private fun HistoryBountyCardsScreen(
    cards: List<EarnedBountyCard>,
    navigationState: HistoryNavigationState,
    onBack: () -> Unit,
    onOpenWorkout: (Long) -> Unit,
) {
    var selectedCard by remember { mutableStateOf<EarnedBountyCard?>(null) }
    val selectedSort = HistoryBountyCardSort.entries.firstOrNull { it.name == navigationState.bountyCardSortName }
        ?: HistoryBountyCardSort.Newest
    val selectedGroup = HistoryBountyCardGroup.entries.firstOrNull { it.name == navigationState.bountyCardGroupName }
        ?: HistoryBountyCardGroup.Rarity
    val filteredCards = remember(
        cards,
        selectedSort,
        selectedGroup,
        navigationState.bountyCardRarityName,
        navigationState.bountyCardFamilyName,
        navigationState.bountyCardScopeName,
    ) {
        sortBountyCards(
            cards = cards.filter { card ->
                (navigationState.bountyCardRarityName == "All" || card.rarity.label == navigationState.bountyCardRarityName) &&
                    (navigationState.bountyCardFamilyName == "All" || card.family.label == navigationState.bountyCardFamilyName) &&
                    (navigationState.bountyCardScopeName == "All" || card.resolutionScope.label == navigationState.bountyCardScopeName)
            },
            sort = selectedSort,
        )
    }

    selectedCard?.let { card ->
        HistoryBountyCardDetailScreen(
            card = card,
            onBack = { selectedCard = null },
            onOpenWorkout = card.workoutId?.let { workoutId ->
                {
                    selectedCard = null
                    onOpenWorkout(workoutId)
                }
            },
        )
        return
    }

    LazyColumn(
        state = navigationState.bountyCardsListState,
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            HistoryDetailHeader(title = "Cards", onBack = onBack)
        }
        item {
            CompactSectionCard(
                title = "Bounty Binder",
                subtitle = if (cards.isEmpty()) {
                    "Earned bounty cards will collect here after in-session challenges."
                } else {
                    "${cards.size} earned card${if (cards.size == 1) "" else "s"} saved from workouts."
                },
            ) {
                Text("Sort", fontWeight = FontWeight.SemiBold)
                ChoiceChipRow(
                    values = HistoryBountyCardSort.entries.map(HistoryBountyCardSort::label),
                    selected = selectedSort.label,
                    onSelect = { label ->
                        navigationState.bountyCardSortName = HistoryBountyCardSort.entries.first { it.label == label }.name
                    },
                )
                Text("Group", fontWeight = FontWeight.SemiBold)
                ChoiceChipRow(
                    values = HistoryBountyCardGroup.entries.map(HistoryBountyCardGroup::label),
                    selected = selectedGroup.label,
                    onSelect = { label ->
                        navigationState.bountyCardGroupName = HistoryBountyCardGroup.entries.first { it.label == label }.name
                    },
                )
                Text("Filters", fontWeight = FontWeight.SemiBold)
                ChoiceChipRow(
                    values = listOf("All") + BountyCardRarity.entries.map(BountyCardRarity::label),
                    selected = navigationState.bountyCardRarityName,
                    onSelect = { navigationState.bountyCardRarityName = it },
                )
                ChoiceChipRow(
                    values = listOf("All") + BountyCardFamily.entries.map(BountyCardFamily::label),
                    selected = navigationState.bountyCardFamilyName,
                    onSelect = { navigationState.bountyCardFamilyName = it },
                )
                ChoiceChipRow(
                    values = listOf("All") + BountyResolutionScope.entries.map(BountyResolutionScope::label),
                    selected = navigationState.bountyCardScopeName,
                    onSelect = { navigationState.bountyCardScopeName = it },
                )
            }
        }

        if (filteredCards.isEmpty()) {
            item {
                CompactSectionCard(title = "No matching cards", subtitle = "Adjust filters or earn new bounty cards during active workouts.") {
                    Text(
                        "Cards are earned only from successful in-session bounties. Turning the dev flag off hides this binder without deleting saved cards.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            val groupedCards = groupBountyCards(filteredCards, selectedGroup)
            groupedCards.forEach { (groupLabel, groupCards) ->
                item(key = "bounty-group-$groupLabel") {
                    HistoryDateSeparator(groupLabel)
                }
                items(
                    items = groupCards.chunked(2),
                    key = { row -> row.joinToString("-") { it.cardId.toString() } },
                ) { rowCards ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        rowCards.forEach { card ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(236.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { selectedCard = card },
                            ) {
                                BountyCollectibleCard(
                                    card = card,
                                    compact = true,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                        if (rowCards.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
}

@Composable
private fun HistoryBountyCardDetailScreen(
    card: EarnedBountyCard,
    onBack: () -> Unit,
    onOpenWorkout: (() -> Unit)?,
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            HistoryDetailHeader(title = card.title, onBack = onBack)
        }
        item {
            BountyCollectibleCard(
                card = card,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(500.dp),
            )
        }
        item {
            CompactSectionCard(title = "Card proof", subtitle = card.exerciseName) {
                BountyCardFactRow(title = "Proof", subtitle = card.proofLine)
                BountyCardFactRow(title = "Rarity", subtitle = card.rarity.label)
                BountyCardFactRow(title = "Family", subtitle = card.family.label)
                BountyCardFactRow(title = "Earned", subtitle = formatBountyCardEarnedAt(card.earnedAtUtc))
                onOpenWorkout?.let { openWorkout ->
                    Button(onClick = openWorkout, modifier = Modifier.fillMaxWidth()) {
                        Text("Open source workout")
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
}

@Composable
private fun BountyCardFactRow(title: String, subtitle: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LeadingBadge(label = title.take(2).uppercase(), accent = accentForKey(title))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun sortBountyCards(
    cards: List<EarnedBountyCard>,
    sort: HistoryBountyCardSort,
): List<EarnedBountyCard> {
    val rarityRank = BountyCardRarity.entries.mapIndexed { index, rarity -> rarity to index }.toMap()
    return when (sort) {
        HistoryBountyCardSort.Newest -> cards.sortedWith(compareByDescending<EarnedBountyCard> { it.earnedAtUtc }.thenByDescending { it.cardId })
        HistoryBountyCardSort.Rarity -> cards.sortedWith(
            compareByDescending<EarnedBountyCard> { rarityRank[it.rarity] ?: 0 }
                .thenByDescending { it.earnedAtUtc },
        )
        HistoryBountyCardSort.Exercise -> cards.sortedWith(compareBy<EarnedBountyCard> { it.exerciseName.lowercase() }.thenByDescending { it.earnedAtUtc })
        HistoryBountyCardSort.Type -> cards.sortedWith(compareBy<EarnedBountyCard> { it.bountyType.title }.thenByDescending { it.earnedAtUtc })
    }
}

private fun groupBountyCards(
    cards: List<EarnedBountyCard>,
    group: HistoryBountyCardGroup,
): List<Pair<String, List<EarnedBountyCard>>> {
    if (group == HistoryBountyCardGroup.None) return listOf("All Cards" to cards)
    return cards.groupBy { card ->
        when (group) {
            HistoryBountyCardGroup.None -> "All Cards"
            HistoryBountyCardGroup.Rarity -> card.rarity.label
            HistoryBountyCardGroup.Family -> card.family.label
            HistoryBountyCardGroup.Exercise -> card.exerciseName
            HistoryBountyCardGroup.Workout -> card.workoutId?.let { "Workout #$it" } ?: "Unlinked Session"
        }
    }.toList()
}

private fun formatBountyCardEarnedAt(earnedAtUtc: String): String {
    return runCatching {
        Instant.parse(earnedAtUtc)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("MMM d, yyyy h:mm a", Locale.US))
    }.getOrElse {
        earnedAtUtc.replace("T", " ").removeSuffix("Z")
    }
}

internal data class HistoryDashboardData(
    val totalWorkouts: Int,
    val totalMinutes: Int,
    val totalVolume: Double,
    val totalSets: Int,
    val totalExercises: Int,
    val activeDayCount: Int,
    val weeklyGoal: Int,
    val currentWeekCount: Int,
    val currentStreakWeeks: Int,
    val longestStreakWeeks: Int,
    val topExercise: String?,
    val topEquipment: String?,
    val currentWeekDays: List<HistoryCalendarDay>,
    val streakWeeks: List<HistoryWeekSnapshot>,
    val monthlyVolume: List<Pair<YearMonth, Double>>,
    val milestoneProgress: List<MilestoneProgress>,
    val strengthScore: StrengthScoreSummary?,
    val workoutMetrics: List<HistoryWorkoutMetric>,
)

internal data class HistoryCalendarDay(
    val date: LocalDate,
    val workoutCount: Int,
)

internal data class HistoryWeekSnapshot(
    val weekStart: LocalDate,
    val days: List<HistoryCalendarDay>,
    val workoutCount: Int,
)

internal data class MilestoneProgress(
    val title: String,
    val current: Int,
    val target: Int,
    val unit: String,
    val achievedCount: Int,
    val thresholds: List<Int>,
    val awardedThresholds: List<Int>,
    val celebrationThreshold: Int?,
    val celebrationDaysRemaining: Int,
)

internal enum class HistoryStatsFilter(val label: String, val days: Long?) {
    AllTime("All time", null),
    Last7Days("Last 7 days", 7L),
    Last30Days("Last 30 days", 30L),
}

internal data class HistoryStatsPeriodData(
    val workoutCount: Int,
    val activeDayCount: Int,
    val totalMinutes: Int,
    val totalVolume: Double,
    val completedSets: Int,
    val loggedExercises: Int,
    val averageDurationSeconds: Int,
    val averageVolumePerWorkout: Double,
    val averageSetsPerWorkout: Double,
    val averageExercisesPerWorkout: Double,
    val workoutsPerActiveDay: Double,
    val weeklyPace: Double,
    val longestWorkoutSeconds: Int,
    val highestVolumeWorkout: Double,
    val busiestDayWorkoutCount: Int,
)

private enum class HistoryCalendarMode(val label: String) {
    Week("Week"),
    Month("Month"),
}

internal data class HistoryCalendarWeekPage(
    val weekStart: LocalDate,
    val days: List<HistoryCalendarDay>,
    val workouts: List<HistorySummary>,
    val totalVolume: Double,
)

internal data class HistoryCalendarMonthCell(
    val date: LocalDate,
    val workoutCount: Int,
    val isInMonth: Boolean,
)

internal data class HistoryCalendarMonthPage(
    val month: YearMonth,
    val weeks: List<List<HistoryCalendarMonthCell>>,
    val workouts: List<HistorySummary>,
    val totalVolume: Double,
)

private data class RewardVisualSpec(
    val icon: ImageVector,
    val accent: GlowAccent,
    val token: String,
    val message: String,
)

@Composable
private fun milestoneRewardSpec(milestone: MilestoneProgress): RewardVisualSpec {
    val achieved = milestone.current >= milestone.target
    return when (milestone.title) {
        "Volume" -> RewardVisualSpec(
            icon = Icons.Rounded.FitnessCenter,
            accent = momentumAccent,
            token = if (achieved) "Iron Medal" else "Next Medal",
            message = if (achieved) {
                "Lifetime load crossed this benchmark. Your volume work now carries real weight."
            } else {
                "Each logged pound pushes you toward the next strength medal."
            },
        )

        "Workouts" -> RewardVisualSpec(
            icon = Icons.Rounded.EmojiEvents,
            accent = emberAccent,
            token = if (achieved) "Session Trophy" else "Trophy Track",
            message = if (achieved) {
                "This reward marks repeatable execution, not a one-off burst."
            } else {
                "String together more sessions and this trophy unlocks on schedule."
            },
        )

        "Minutes" -> RewardVisualSpec(
            icon = Icons.Rounded.Schedule,
            accent = surgeAccent,
            token = if (achieved) "Endurance Ribbon" else "Clocking In",
            message = if (achieved) {
                "Your training time has stacked into a meaningful block of work."
            } else {
                "Consistent minutes build the kind of momentum that compounds."
            },
        )

        else -> RewardVisualSpec(
            icon = Icons.Rounded.WorkspacePremium,
            accent = accentForKey(milestone.title),
            token = if (achieved) "Reward Earned" else "Reward Loading",
            message = if (achieved) {
                "This benchmark is complete and now sits in your history."
            } else {
                "Keep stacking sessions to bring this reward into reach."
            },
        )
    }
}

@Composable
private fun streakRewardSpec(currentStreakWeeks: Int): RewardVisualSpec = when {
    currentStreakWeeks >= 12 -> RewardVisualSpec(
        icon = Icons.Rounded.LocalFireDepartment,
        accent = momentumAccent,
        token = "Gold Streak",
        message = "This run is deep enough to feel like a real training rhythm, not a hot start.",
    )

    currentStreakWeeks >= 4 -> RewardVisualSpec(
        icon = Icons.Rounded.LocalFireDepartment,
        accent = emberAccent,
        token = "Heat Building",
        message = "You are past the fragile phase. Keep the cadence and protect the streak.",
    )

    currentStreakWeeks > 0 -> RewardVisualSpec(
        icon = Icons.Rounded.LocalFireDepartment,
        accent = surgeAccent,
        token = "Spark Lit",
        message = "The streak is alive. Another solid week starts turning it into a habit.",
    )

    else -> RewardVisualSpec(
        icon = Icons.Rounded.WorkspacePremium,
        accent = amethystAccent,
        token = "Next Run",
        message = "Hit your weekly goal to light up the next streak badge.",
    )
}

@Composable
private fun HistoryOverviewHeader(
    data: HistoryDashboardData,
    strengthHorizon: StrengthHorizonSummary?,
    showWorkouts: Boolean,
    showAdvancedStats: Boolean,
    onOpenWorkouts: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenMilestones: () -> Unit,
    onOpenStreak: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
    bountyCardCount: Int,
    onOpenBountyCards: (() -> Unit)?,
) {
    val completedMilestones = data.milestoneProgress.sumOf { it.achievedCount }
    val hasLoggedHistory = data.totalWorkouts > 0
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        FeatureCard(containerColor = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("History", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                Text(
                    if (hasLoggedHistory) {
                        "Review completed sessions, weekly momentum, streaks, milestones, and trends."
                    } else {
                        "Log your first workout to unlock weekly progress, streaks, milestones, and trend lines."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                    fontWeight = FontWeight.Medium,
                )
                if (showWorkouts || showAdvancedStats) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        if (showWorkouts) {
                            HistoryStatTile(
                                title = "Workouts",
                                value = data.totalWorkouts.toString(),
                                supportingText = if (hasLoggedHistory) {
                                    "${data.totalMinutes} min • ${data.totalSets} sets"
                                } else {
                                    "Completed sessions appear here."
                                },
                                onClick = onOpenWorkouts,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (showAdvancedStats) {
                            HistoryStatTile(
                                title = "Milestones",
                                value = completedMilestones.toString(),
                                supportingText = if (completedMilestones > 0) {
                                    "Unlocked strength markers."
                                } else {
                                    "Earn badges from logged effort."
                                },
                                onClick = onOpenMilestones,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    HistoryStatTile(
                        title = "Weekly",
                        value = "${data.currentWeekCount}/${data.weeklyGoal}",
                        supportingText = if (data.currentWeekCount > 0) {
                            "Sessions logged this week."
                        } else {
                            "Complete ${data.weeklyGoal} to hit goal."
                        },
                        modifier = Modifier.weight(1f),
                    )
                    if (showAdvancedStats) {
                        HistoryStatTile(
                            title = "Streak",
                            value = "${data.currentStreakWeeks} week${if (data.currentStreakWeeks == 1) "" else "s"}",
                            supportingText = if (data.currentStreakWeeks > 0) {
                                "Best ${data.longestStreakWeeks} week${if (data.longestStreakWeeks == 1) "" else "s"}."
                            } else {
                                "Hit weekly goal to start one."
                            },
                            onClick = onOpenStreak,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                onOpenBountyCards?.let { openCards ->
                    HistoryStatTile(
                        title = "Cards",
                        value = bountyCardCount.toString(),
                        supportingText = if (bountyCardCount > 0) {
                            "Open earned bounty cards."
                        } else {
                            "Challenge rewards land here."
                        },
                        onClick = openCards,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (showAdvancedStats) {
                    HistoryStatTile(
                        title = "Stats",
                        value = "Range view",
                        supportingText = "Compare all-time, 7-day, and 30-day trends.",
                        onClick = onOpenStats,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        if (showAdvancedStats) {
            if (strengthHorizon != null) {
                StrengthHorizonCard(
                    summary = strengthHorizon,
                    onOpenExerciseHistory = onOpenExerciseHistory,
                )
            } else {
                data.strengthScore?.let { score ->
                    StrengthScoreCard(summary = score)
                }
            }
        }
        FeatureCard(
            modifier = Modifier
                .clickable(onClick = onOpenCalendar)
                .semantics { role = Role.Button },
            containerColor = MaterialTheme.colorScheme.surface,
            accentKey = "calendar",
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Calendar", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                        Text(
                            "Open weekly and monthly history",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f),
                            fontWeight = FontWeight.Medium,
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiniTag(
                            text = LocalDate.now().format(DateTimeFormatter.ofPattern("MMM")),
                            accent = MaterialTheme.colorScheme.primaryContainer,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { label ->
                        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    data.currentWeekDays.forEach { day ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(day.date.dayOfMonth.toString(), fontWeight = FontWeight.SemiBold)
                            Box(
                                modifier = Modifier
                                    .size(width = 26.dp, height = 6.dp)
                                    .background(
                                        if (day.workoutCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(10.dp),
                                    ),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HistoryCalendarDetailScreen(
    navigationState: HistoryNavigationState,
    history: List<HistorySummary>,
    onBack: () -> Unit,
    onOpenWorkout: (Long) -> Unit,
    onShareWorkout: (Long, HistoryShareFormat) -> Unit,
    onDeleteWorkout: (Long) -> Unit,
) {
    val mode = HistoryCalendarMode.entries.firstOrNull { it.name == navigationState.calendarModeName }
        ?: HistoryCalendarMode.Week
    val weekPages = remember(history) { buildHistoryCalendarWeekPages(history) }
    val monthPages = remember(history) { buildHistoryCalendarMonthPages(history) }
    val initialWeekPage = (navigationState.calendarWeekPage ?: weekPages.lastIndex)
        .coerceIn(0, weekPages.lastIndex.coerceAtLeast(0))
    val initialMonthPage = (navigationState.calendarMonthPage ?: monthPages.lastIndex)
        .coerceIn(0, monthPages.lastIndex.coerceAtLeast(0))
    val weekPagerState = rememberPagerState(
        initialPage = initialWeekPage,
        pageCount = { weekPages.size.coerceAtLeast(1) },
    )
    val monthPagerState = rememberPagerState(
        initialPage = initialMonthPage,
        pageCount = { monthPages.size.coerceAtLeast(1) },
    )
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(initialWeekPage) {
        if (weekPagerState.currentPage != initialWeekPage) {
            weekPagerState.scrollToPage(initialWeekPage)
        }
    }

    LaunchedEffect(initialMonthPage) {
        if (monthPagerState.currentPage != initialMonthPage) {
            monthPagerState.scrollToPage(initialMonthPage)
        }
    }

    LaunchedEffect(weekPagerState) {
        snapshotFlow { weekPagerState.currentPage }.collectLatest { page ->
            navigationState.calendarWeekPage = page
        }
    }

    LaunchedEffect(monthPagerState) {
        snapshotFlow { monthPagerState.currentPage }.collectLatest { page ->
            navigationState.calendarMonthPage = page
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(navigationState.calendarScrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HistoryDetailHeader(title = "Calendar", onBack = onBack)

        FeatureCard(
            containerColor = MaterialTheme.colorScheme.surface,
            accentKey = "history calendar detail",
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text("Browse completed training blocks", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                Text(
                    "Swipe horizontally to move between periods, or use the arrows to jump one page at a time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ChoiceChipRow(
                    values = HistoryCalendarMode.entries.map(HistoryCalendarMode::label),
                    selected = mode.label,
                    onSelect = { label ->
                        navigationState.calendarModeName = (HistoryCalendarMode.entries.firstOrNull { it.label == label }
                            ?: HistoryCalendarMode.Week).name
                    },
                )
                if (mode == HistoryCalendarMode.Week) {
                    val selectedPage = weekPages.getOrElse(weekPagerState.currentPage) { weekPages.last() }
                    val selectedDate = navigationState.selectedWeekDateKey?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    val selectedWorkouts = selectedDate
                        ?.let { date -> historyCalendarWorkoutsForDate(selectedPage.workouts, date) }
                        .orEmpty()
                    val hasSelectedDay = selectedWorkouts.isNotEmpty()
                    HistoryCalendarPagerHeader(
                        title = formatHistoryCalendarWeekTitle(selectedPage.weekStart),
                        detail = historyCalendarPeriodDetail(
                            workoutCount = selectedPage.workouts.size,
                            activeDayCount = selectedPage.days.count { it.workoutCount > 0 },
                            periodLabel = "7-day view",
                        ),
                        canMoveBackward = weekPagerState.currentPage > 0,
                        canMoveForward = weekPagerState.currentPage < weekPages.lastIndex,
                        onMoveBackward = {
                            coroutineScope.launch {
                                weekPagerState.animateScrollToPage(weekPagerState.currentPage - 1)
                            }
                        },
                        onMoveForward = {
                            coroutineScope.launch {
                                weekPagerState.animateScrollToPage(weekPagerState.currentPage + 1)
                            }
                        },
                    )
                    HorizontalPager(
                        state = weekPagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(196.dp),
                    ) { page ->
                        HistoryWeekPagerPage(
                            page = weekPages[page],
                            selectedDate = selectedDate,
                            onToggleDate = { date ->
                                val key = date.toString()
                                navigationState.selectedWeekDateKey =
                                    if (navigationState.selectedWeekDateKey == key) null else key
                            },
                        )
                    }
                    if (hasSelectedDay && selectedDate != null) {
                        HistoryCalendarSelectedDayGroup(
                            date = selectedDate,
                            workouts = selectedWorkouts,
                            onOpenWorkout = onOpenWorkout,
                            onShareWorkout = onShareWorkout,
                            onDeleteWorkout = onDeleteWorkout,
                        )
                    } else {
                        HistoryCalendarPeriodSummary(
                            title = "Weekly Summary",
                            items = listOf(
                                Triple("Workouts", selectedPage.workouts.size.toString(), "in this week"),
                                Triple("Active days", selectedPage.days.count { it.workoutCount > 0 }.toString(), "with logged training"),
                                Triple("Volume", formatVolume(selectedPage.totalVolume), "completed"),
                            ),
                        )
                        HistoryCalendarWorkoutsCard(
                            title = "Week Workouts",
                            subtitle = "Completed sessions from ${formatHistoryCalendarWeekTitle(selectedPage.weekStart)}",
                            workouts = selectedPage.workouts,
                            onOpenWorkout = onOpenWorkout,
                            onShareWorkout = onShareWorkout,
                            onDeleteWorkout = onDeleteWorkout,
                        )
                    }
                } else {
                    val selectedPage = monthPages.getOrElse(monthPagerState.currentPage) { monthPages.last() }
                    val selectedDate = navigationState.selectedMonthDateKey?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    val selectedWorkouts = selectedDate
                        ?.let { date -> historyCalendarWorkoutsForDate(selectedPage.workouts, date) }
                        .orEmpty()
                    val hasSelectedDay = selectedWorkouts.isNotEmpty()
                    HistoryCalendarPagerHeader(
                        title = formatHistoryCalendarMonthTitle(selectedPage.month),
                        detail = historyCalendarPeriodDetail(
                            workoutCount = selectedPage.workouts.size,
                            activeDayCount = selectedPage.weeks.flatten().count { it.workoutCount > 0 && it.isInMonth },
                            periodLabel = "month view",
                        ),
                        canMoveBackward = monthPagerState.currentPage > 0,
                        canMoveForward = monthPagerState.currentPage < monthPages.lastIndex,
                        onMoveBackward = {
                            coroutineScope.launch {
                                monthPagerState.animateScrollToPage(monthPagerState.currentPage - 1)
                            }
                        },
                        onMoveForward = {
                            coroutineScope.launch {
                                monthPagerState.animateScrollToPage(monthPagerState.currentPage + 1)
                            }
                        },
                    )
                    HorizontalPager(
                        state = monthPagerState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp),
                    ) { page ->
                        HistoryMonthPagerPage(
                            page = monthPages[page],
                            selectedDate = selectedDate,
                            onToggleDate = { date ->
                                val key = date.toString()
                                navigationState.selectedMonthDateKey =
                                    if (navigationState.selectedMonthDateKey == key) null else key
                            },
                        )
                    }
                    if (hasSelectedDay && selectedDate != null) {
                        HistoryCalendarSelectedDayGroup(
                            date = selectedDate,
                            workouts = selectedWorkouts,
                            onOpenWorkout = onOpenWorkout,
                            onShareWorkout = onShareWorkout,
                            onDeleteWorkout = onDeleteWorkout,
                        )
                    } else {
                        HistoryCalendarPeriodSummary(
                            title = "Monthly Summary",
                            items = listOf(
                                Triple("Workouts", selectedPage.workouts.size.toString(), "in this month"),
                                Triple("Active days", selectedPage.weeks.flatten().count { it.workoutCount > 0 && it.isInMonth }.toString(), "with logged training"),
                                Triple("Volume", formatVolume(selectedPage.totalVolume), "completed"),
                            ),
                        )
                        HistoryCalendarWorkoutsCard(
                            title = "Month Workouts",
                            subtitle = "Completed sessions from ${formatHistoryCalendarMonthTitle(selectedPage.month)}",
                            workouts = selectedPage.workouts,
                            onOpenWorkout = onOpenWorkout,
                            onShareWorkout = onShareWorkout,
                            onDeleteWorkout = onDeleteWorkout,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCalendarPagerHeader(
    title: String,
    detail: String,
    canMoveBackward: Boolean,
    canMoveForward: Boolean,
    onMoveBackward: () -> Unit,
    onMoveForward: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMoveBackward, enabled = canMoveBackward) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous period",
                )
            }
            IconButton(onClick = onMoveForward, enabled = canMoveForward) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowRight,
                    contentDescription = "Next period",
                )
            }
        }
    }
}

@Composable
private fun HistoryWeekPagerPage(
    page: HistoryCalendarWeekPage,
    selectedDate: LocalDate?,
    onToggleDate: (LocalDate) -> Unit,
) {
    val today = LocalDate.now()
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            page.days.forEach { day ->
                Text(
                    text = day.date.format(DateTimeFormatter.ofPattern("EE")).take(2),
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            page.days.forEach { day ->
                HistoryWeekDayCell(
                    modifier = Modifier.weight(1f),
                    day = day,
                    isToday = day.date == today,
                    isSelected = day.date == selectedDate,
                    onClick = { onToggleDate(day.date) },
                )
            }
        }
        if (page.workouts.isEmpty()) {
            Text(
                "No workouts logged in this week.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(
                "${page.workouts.size} completed workout${if (page.workouts.size == 1) "" else "s"} in this week.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HistoryWeekDayCell(
    modifier: Modifier,
    day: HistoryCalendarDay,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val hasWorkout = day.workoutCount > 0
    Surface(
        modifier = modifier.clickable(enabled = hasWorkout, onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (hasWorkout) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.62f),
        border = when {
            isSelected -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            isToday -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            else -> null
        },
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(day.date.dayOfMonth.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                if (hasWorkout) "${day.workoutCount}x" else "Rest",
                style = MaterialTheme.typography.labelSmall,
                color = if (hasWorkout) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun HistoryMonthPagerPage(
    page: HistoryCalendarMonthPage,
    selectedDate: LocalDate?,
    onToggleDate: (LocalDate) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("Su", "Mo", "Tu", "We", "Th", "Fr", "Sa").forEach { label ->
                Text(
                    text = label,
                    modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            page.weeks.forEach { week ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    week.forEach { cell ->
                        HistoryMonthDayCell(
                            modifier = Modifier.weight(1f),
                            cell = cell,
                            isSelected = cell.date == selectedDate,
                            onClick = { onToggleDate(cell.date) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryMonthDayCell(
    modifier: Modifier,
    cell: HistoryCalendarMonthCell,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val isToday = cell.date == LocalDate.now()
    val hasWorkout = cell.workoutCount > 0
    Surface(
        modifier = modifier
            .height(48.dp)
            .clickable(enabled = hasWorkout && cell.isInMonth, onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = when {
            !cell.isInMonth -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
            hasWorkout -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)
        },
        border = when {
            isSelected && cell.isInMonth -> BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            isToday -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            else -> null
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                cell.date.dayOfMonth.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (cell.isInMonth) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (hasWorkout) cell.workoutCount.toString() else "",
                style = MaterialTheme.typography.labelSmall,
                color = if (hasWorkout) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

internal data class HistoryCalendarDailySummary(
    val workoutCount: Int,
    val exerciseCount: Int,
    val setCount: Int,
    val totalVolume: Double,
)

internal fun buildHistoryCalendarDailySummary(workouts: List<HistorySummary>): HistoryCalendarDailySummary {
    return HistoryCalendarDailySummary(
        workoutCount = workouts.size,
        exerciseCount = workouts.sumOf(HistorySummary::exerciseCount),
        setCount = workouts.sumOf(HistorySummary::setCount),
        totalVolume = workouts.sumOf(HistorySummary::totalVolume),
    )
}

@Composable
private fun HistoryCalendarPeriodSummary(
    title: String,
    items: List<Triple<String, String, String>>,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        StatRail(items = items)
    }
}

@Composable
private fun HistoryCalendarSelectedDayGroup(
    date: LocalDate,
    workouts: List<HistorySummary>,
    onOpenWorkout: (Long) -> Unit,
    onShareWorkout: (Long, HistoryShareFormat) -> Unit,
    onDeleteWorkout: (Long) -> Unit,
) {
    if (workouts.isEmpty()) return

    val summary = remember(workouts) { buildHistoryCalendarDailySummary(workouts) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 2.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Daily Summary", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                formatHistoryDateSeparator(date),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        StatRail(
            items = listOf(
                Triple("Workouts", summary.workoutCount.toString(), "this day"),
                Triple("Sets", summary.setCount.toString(), "daily total"),
                Triple("Volume", formatVolume(summary.totalVolume), "daily total"),
            ),
        )
        Text(
            "${summary.exerciseCount} movements logged across ${summary.workoutCount} ${if (summary.workoutCount == 1) "workout" else "workouts"}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                "Workout Details",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Logged sessions for this day.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HistoryCalendarWorkoutThread(
            workouts = workouts,
            onOpenWorkout = onOpenWorkout,
            onShareWorkout = onShareWorkout,
            onDeleteWorkout = onDeleteWorkout,
        )
    }
}

@Composable
private fun HistoryCalendarWorkoutThread(
    workouts: List<HistorySummary>,
    onOpenWorkout: (Long) -> Unit,
    onShareWorkout: (Long, HistoryShareFormat) -> Unit,
    onDeleteWorkout: (Long) -> Unit,
) {
    val railColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f)
    val nodeContainer = MaterialTheme.colorScheme.primaryContainer
    val nodeContent = MaterialTheme.colorScheme.onPrimaryContainer
    Column(modifier = Modifier.fillMaxWidth()) {
        workouts.forEachIndexed { index, workout ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min),
            ) {
                Box(
                    modifier = Modifier
                        .width(30.dp)
                        .fillMaxHeight(),
                ) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .width(2.dp)
                            .fillMaxHeight()
                            .background(railColor),
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 20.dp)
                            .size(20.dp)
                            .clip(CircleShape)
                            .background(nodeContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            (index + 1).toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = nodeContent,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    HistoryEntryCard(
                        entry = workout,
                        onOpen = { onOpenWorkout(workout.id) },
                        onShare = { onShareWorkout(workout.id, HistoryShareFormat.FormattedText) },
                        onDelete = { onDeleteWorkout(workout.id) },
                        embedded = true,
                        statItems = listOf(
                            Triple("Exercises", workout.exerciseCount.toString(), "logged"),
                            Triple("Sets", workout.setCount.toString(), "logged"),
                            Triple("Volume", formatVolume(workout.totalVolume), "logged"),
                        ),
                    )
                    if (index < workouts.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryCalendarWorkoutsCard(
    title: String,
    subtitle: String,
    workouts: List<HistorySummary>,
    onOpenWorkout: (Long) -> Unit,
    onShareWorkout: (Long, HistoryShareFormat) -> Unit,
    onDeleteWorkout: (Long) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (workouts.isEmpty()) {
            Text(
                "No completed workouts in this period yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            buildHistoryDateSections(workouts).forEach { section ->
                HistoryDateSeparator(section.label)
                section.entries.forEach { workout ->
                    HistoryEntryCard(
                        entry = workout,
                        onOpen = { onOpenWorkout(workout.id) },
                        onShare = { onShareWorkout(workout.id, HistoryShareFormat.FormattedText) },
                        onDelete = { onDeleteWorkout(workout.id) },
                        embedded = true,
                    )
                }
            }
        }
    }
}

@Composable
private fun TokenBalanceOverviewCard(
    trend: AdherenceCurrencyTrend?,
    onOpen: () -> Unit,
) {
    val palette = rememberTokenWalletPalette()
    val modifier = if (trend != null) Modifier.clickable(onClick = onOpen) else Modifier
    val quickPoints = trend?.pointsFor(TokenBalanceWindow.Last7Days).orEmpty()
    val quickDelta = trend?.windowDelta(TokenBalanceWindow.Last7Days) ?: 0
    val trendColor = tokenTrendColor(quickDelta, palette)

    FeatureCard(
        modifier = modifier,
        containerColor = palette.shellBottom.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.82f else 0.98f),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            palette.shellTop.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.92f else 0.98f),
                            palette.shellBottom.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.98f else 1f),
                        ),
                    ),
                ),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Token Balance", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                        Text(
                            "Shared across workouts and program adherence",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    MiniTag(
                        text = if (trend != null) "Tap for breakdown" else "Starts after your first workout",
                        accent = palette.coin.copy(alpha = 0.18f),
                    )
                }

                if (trend == null) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TokenCoinBadge(
                            modifier = Modifier.size(72.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "No wallet yet",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                "Completed workouts bank tokens here. Program skips and stale freshness spend from the same wallet with capped downside.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TokenCoinBadge(
                            modifier = Modifier.size(78.dp),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    trend.snapshot.displayValue,
                                    style = MaterialTheme.typography.displaySmall,
                                    fontWeight = FontWeight.Black,
                                )
                                MiniTag(
                                    text = trend.snapshot.statusLabel,
                                    accent = palette.coin.copy(alpha = 0.18f),
                                )
                            }
                            Text(
                                trend.snapshot.detail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(trendColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = tokenTrendDirection(quickDelta),
                                        contentDescription = null,
                                        tint = trendColor,
                                    )
                                }
                                Text(
                                    "${signedCompactNumber(quickDelta)} in the last 7 days",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = trendColor,
                                )
                            }
                        }
                    }

                    TokenBalanceChart(
                        points = quickPoints,
                        delta = quickDelta,
                        palette = palette,
                        showSelectionReadout = false,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TokenBalanceDetailScreen(
    trend: AdherenceCurrencyTrend,
    selectedWindow: TokenBalanceWindow,
    onSelectedWindowChange: (TokenBalanceWindow) -> Unit,
    scrollState: ScrollState,
    onBack: () -> Unit,
) {
    val palette = rememberTokenWalletPalette()
    val windowPoints = trend.pointsFor(selectedWindow)
    val windowDelta = trend.windowDelta(selectedWindow)
    val windowEarned = trend.windowEarned(selectedWindow)
    val windowSpent = trend.windowSpent(selectedWindow)
    val windowBest = trend.windowBestBalance(selectedWindow)
    val windowWorst = trend.windowWorstBalance(selectedWindow)
    val deltaColor = tokenTrendColor(windowDelta, palette)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        HistoryDetailHeader(title = "Token Balance", onBack = onBack)

        FeatureCard(
            containerColor = palette.shellBottom.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.82f else 0.98f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                palette.shellTop.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.94f else 0.98f),
                                palette.shellBottom.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.98f else 1f),
                            ),
                        ),
                    ),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniTag(text = "ToastLift wallet", accent = palette.coin.copy(alpha = 0.18f))
                            Text(
                                trend.snapshot.displayValue,
                                style = MaterialTheme.typography.displayLarge,
                                fontWeight = FontWeight.Black,
                            )
                            Text(
                                trend.snapshot.detail,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TokenCoinBadge(
                            modifier = Modifier.size(104.dp),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MiniTag(text = trend.snapshot.statusLabel, accent = palette.coin.copy(alpha = 0.18f))
                        MiniTag(
                            text = "Floor ${trend.snapshot.floor}",
                            accent = palette.negative.copy(alpha = 0.16f),
                        )
                        MiniTag(
                            text = "Upside uncapped",
                            accent = palette.positive.copy(alpha = 0.16f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(deltaColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = tokenTrendDirection(windowDelta),
                                contentDescription = null,
                                tint = deltaColor,
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                "${signedCompactNumber(windowDelta)} over ${selectedWindow.days} days",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = deltaColor,
                            )
                            Text(
                                "Completed workouts grow the wallet without an upside cap. Program skips and stale freshness spend it, with downside floored.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        FeatureCard(
            containerColor = MaterialTheme.colorScheme.surface,
            accentKey = "token trend",
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("Balance Trend", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                ChoiceChipRow(
                    values = TokenBalanceWindow.entries.map(TokenBalanceWindow::label),
                    selected = selectedWindow.label,
                    onSelect = { label ->
                        onSelectedWindowChange(
                            TokenBalanceWindow.entries.firstOrNull { it.label == label }
                                ?: TokenBalanceWindow.Last7Days,
                        )
                    },
                )
                TokenBalanceChart(
                    points = windowPoints,
                    delta = windowDelta,
                    palette = palette,
                    showSelectionReadout = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(232.dp),
                )
                TokenBalanceAxisLabels(points = windowPoints, labelStep = selectedWindow.labelStep)
            }
        }

        StatRail(
            items = listOf(
                Triple("Earned", signedCompactNumber(windowEarned), "positive tokens"),
                Triple("Spent", signedCompactNumber(-windowSpent), "penalties"),
                Triple("Range", "$windowWorst to $windowBest", "${selectedWindow.days}-day band"),
            ),
        )

        StatRail(
            items = listOf(
                Triple("Last swing", signedCompactNumber(trend.latestDelta), trend.latestDate?.format(DateTimeFormatter.ofPattern("MMM d")) ?: "No dated swing"),
                Triple("Monthly", signedCompactNumber(trend.monthlyDelta), "last 30 days"),
                Triple("Downside", trend.snapshot.floor.toString(), "only hard limit"),
            ),
        )

        if (trend.undatedSignalCount > 0) {
            FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                Text(
                    text = "${
                        trend.undatedSignalCount
                    } older wallet event${if (trend.undatedSignalCount == 1) "" else "s"} are folded into the balance without a chart timestamp. New dated events now plot directly.",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun TokenBalanceAxisLabels(
    points: List<AdherenceCurrencyTrendPoint>,
    labelStep: Int,
) {
    if (points.isEmpty()) {
        Text(
            "No dated sessions plotted yet.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
        return
    }
    val labelIndices = points.indices.filter { index ->
        index == 0 || index == points.lastIndex || index % labelStep == 0
    }.distinct()
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        labelIndices.forEach { index ->
            Text(
                text = points[index].date.format(DateTimeFormatter.ofPattern(if (points.size > 14) "MMM d" else "E")),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TokenCoinBadge(
    modifier: Modifier = Modifier,
) {
    val isDark = LocalToastLiftIsDarkTheme.current
    val dropShadowColor = if (isDark) Color(0x70000000) else Color(0x3D6E480A)
    val rimLight = if (isDark) Color(0xFFFFF6CC) else Color(0xFFFFF3BE)
    val rimBrightGold = Color(0xFFF3C64F)
    val rimMidGold = Color(0xFFCD9120)
    val rimDeepBronze = Color(0xFF8F5E0E)
    val rimBounceGold = Color(0xFFD69F2E)
    val outerEdgeStroke = Color(0xFF7D510B).copy(alpha = if (isDark) 0.85f else 0.72f)
    val faceHighlight = if (isDark) Color(0xFFFFF0A8) else Color(0xFFFFEC9E)
    val faceGold = Color(0xFFF4C144)
    val faceHoney = Color(0xFFD99A22)
    val faceDeepGold = Color(0xFFBA7C14)
    val monogramColor = Color(0xFF4F3005)
    val monogramEmbossHighlight = Color(0x99FFF5C8)

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val monogramSize = (maxWidth.value * 0.30f).coerceIn(18f, 34f).sp

        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerRadius = size.minDimension * 0.45f
            val innerFaceRadius = outerRadius * 0.79f
            val engravedRingRadius = outerRadius * 0.70f

            // Grounded coin drop shadow
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0.0f to dropShadowColor,
                        0.72f to dropShadowColor.copy(alpha = dropShadowColor.alpha * 0.55f),
                        1.0f to Color.Transparent,
                    ),
                    center = Offset(center.x + outerRadius * 0.04f, center.y + outerRadius * 0.09f),
                    radius = outerRadius * 1.10f,
                ),
                radius = outerRadius * 1.10f,
                center = Offset(center.x + outerRadius * 0.04f, center.y + outerRadius * 0.09f),
            )

            // Outer beveled gold rim
            drawCircle(
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to rimLight,
                        0.28f to rimBrightGold,
                        0.62f to rimMidGold,
                        0.86f to rimDeepBronze,
                        1.00f to rimBounceGold,
                    ),
                    start = Offset(center.x - outerRadius, center.y - outerRadius),
                    end = Offset(center.x + outerRadius, center.y + outerRadius),
                ),
                radius = outerRadius,
                center = center,
            )

            // Milled / reeded edge notches around the coin perimeter
            val notchCount = 36
            val notchInner = outerRadius * 0.87f
            val notchOuter = outerRadius * 0.975f
            val notchStrokeWidth = (outerRadius * 0.032f).coerceAtLeast(1f)
            for (i in 0 until notchCount) {
                val angleRad = (i * (2.0 * PI / notchCount)).toFloat()
                val cosA = cos(angleRad)
                val sinA = sin(angleRad)
                val start = Offset(center.x + notchInner * cosA, center.y + notchInner * sinA)
                val end = Offset(center.x + notchOuter * cosA, center.y + notchOuter * sinA)
                val isLitSide = (cosA + sinA) < 0f
                drawLine(
                    color = if (i % 2 == 0) {
                        if (isLitSide) Color(0x8AFFF8D6) else Color(0x4DFFF0B3)
                    } else {
                        Color(0x52734707)
                    },
                    start = start,
                    end = end,
                    strokeWidth = notchStrokeWidth,
                    cap = StrokeCap.Round,
                )
            }

            // Crisp outer edge outline
            drawCircle(
                color = outerEdgeStroke,
                radius = outerRadius - outerRadius * 0.015f,
                center = center,
                style = Stroke(width = (outerRadius * 0.032f).coerceAtLeast(1f)),
            )

            // Recessed collar bevel separating rim from inner face
            val bevelRadius = innerFaceRadius + outerRadius * 0.025f
            val bevelRectTopLeft = Offset(center.x - bevelRadius, center.y - bevelRadius)
            val bevelRectSize = Size(bevelRadius * 2f, bevelRadius * 2f)
            val bevelStroke = Stroke(width = (outerRadius * 0.045f).coerceAtLeast(1.2f), cap = StrokeCap.Round)
            drawArc(
                color = Color(0x7A734707),
                startAngle = 140f,
                sweepAngle = 175f,
                useCenter = false,
                topLeft = bevelRectTopLeft,
                size = bevelRectSize,
                style = bevelStroke,
            )
            drawArc(
                color = Color(0xB8FFF5C4),
                startAngle = 320f,
                sweepAngle = 175f,
                useCenter = false,
                topLeft = bevelRectTopLeft,
                size = bevelRectSize,
                style = bevelStroke,
            )

            // Recessed brushed-gold inner face
            drawCircle(
                brush = Brush.linearGradient(
                    colorStops = arrayOf(
                        0.00f to faceHighlight,
                        0.38f to faceGold,
                        0.78f to faceHoney,
                        1.00f to faceDeepGold,
                    ),
                    start = Offset(center.x - innerFaceRadius * 0.85f, center.y - innerFaceRadius * 0.85f),
                    end = Offset(center.x + innerFaceRadius * 0.90f, center.y + innerFaceRadius * 0.90f),
                ),
                radius = innerFaceRadius,
                center = center,
            )

            // Subtle static diagonal bullion sheen clipped inside the inner face
            val innerClipPath = Path().apply {
                addOval(
                    Rect(
                        left = center.x - innerFaceRadius,
                        top = center.y - innerFaceRadius,
                        right = center.x + innerFaceRadius,
                        bottom = center.y + innerFaceRadius,
                    ),
                )
            }
            clipPath(innerClipPath) {
                val primarySheen = Path().apply {
                    moveTo(center.x - innerFaceRadius * 1.05f, center.y + innerFaceRadius * 0.15f)
                    lineTo(center.x + innerFaceRadius * 0.15f, center.y - innerFaceRadius * 1.05f)
                    lineTo(center.x + innerFaceRadius * 0.60f, center.y - innerFaceRadius * 1.05f)
                    lineTo(center.x - innerFaceRadius * 1.05f, center.y + innerFaceRadius * 0.60f)
                    close()
                }
                drawPath(
                    path = primarySheen,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.04f),
                            Color.White.copy(alpha = 0.24f),
                            Color.White.copy(alpha = 0.04f),
                        ),
                        start = Offset(center.x - innerFaceRadius * 0.8f, center.y - innerFaceRadius * 0.8f),
                        end = Offset(center.x + innerFaceRadius * 0.2f, center.y + innerFaceRadius * 0.2f),
                    ),
                )
                val secondarySheen = Path().apply {
                    moveTo(center.x - innerFaceRadius * 1.05f, center.y + innerFaceRadius * 0.78f)
                    lineTo(center.x + innerFaceRadius * 0.78f, center.y - innerFaceRadius * 1.05f)
                    lineTo(center.x + innerFaceRadius * 0.96f, center.y - innerFaceRadius * 1.05f)
                    lineTo(center.x - innerFaceRadius * 1.05f, center.y + innerFaceRadius * 0.96f)
                    close()
                }
                drawPath(
                    path = secondarySheen,
                    color = Color.White.copy(alpha = 0.11f),
                )
            }

            // Engraved inner mint ring and top/bottom registration dots
            drawCircle(
                color = Color(0x527A4C09),
                radius = engravedRingRadius,
                center = center,
                style = Stroke(width = (outerRadius * 0.028f).coerceAtLeast(1f)),
            )
            drawCircle(
                color = Color(0x5EFFF7D1),
                radius = engravedRingRadius - outerRadius * 0.028f,
                center = center,
                style = Stroke(width = (outerRadius * 0.020f).coerceAtLeast(0.8f)),
            )
            val pipOffsetY = outerRadius * 0.56f
            val pipRadius = (outerRadius * 0.036f).coerceAtLeast(1.2f)
            listOf(-pipOffsetY, pipOffsetY).forEach { dy ->
                drawCircle(
                    color = Color(0x70FFF5C8),
                    radius = pipRadius,
                    center = Offset(center.x, center.y + dy + pipRadius * 0.35f),
                )
                drawCircle(
                    color = Color(0x9E6E4306),
                    radius = pipRadius,
                    center = Offset(center.x, center.y + dy),
                )
            }

            // Crisp top-left metallic rim glint
            val glintRadius = outerRadius * 0.94f
            drawArc(
                color = Color(0xCCFFF9DC),
                startAngle = 205f,
                sweepAngle = 76f,
                useCenter = false,
                topLeft = Offset(center.x - glintRadius, center.y - glintRadius),
                size = Size(glintRadius * 2f, glintRadius * 2f),
                style = Stroke(width = (outerRadius * 0.038f).coerceAtLeast(1.2f), cap = StrokeCap.Round),
            )
        }

        Text(
            text = "TL",
            style = MaterialTheme.typography.titleLarge.copy(
                fontSize = monogramSize,
                letterSpacing = 0.8.sp,
                shadow = Shadow(
                    color = monogramEmbossHighlight,
                    offset = Offset(0f, 1.5f),
                    blurRadius = 0.5f,
                ),
            ),
            fontWeight = FontWeight.Black,
            color = monogramColor,
        )
    }
}

@Composable
private fun TokenBalanceChart(
    points: List<AdherenceCurrencyTrendPoint>,
    delta: Int,
    palette: TokenWalletPalette,
    modifier: Modifier = Modifier,
    showSelectionReadout: Boolean = true,
) {
    val chartColor = tokenTrendColor(delta, palette)
    val selectedPointSurface = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    val haptic = LocalHapticFeedback.current
    var selectedIndex by remember(points) { mutableIntStateOf(points.lastIndex.coerceAtLeast(0)) }
    val selectedPoint = points.getOrNull(selectedIndex)
    val chartAlpha by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "tokenChartAlpha",
    )

    if (points.isEmpty()) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "Dated token swings will appear here.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    fun updateSelectedIndex(index: Int) {
        if (index !in points.indices || index == selectedIndex) return
        selectedIndex = index
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = chartAlpha
                translationY = (1f - chartAlpha) * 18f
            }
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surface.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.22f else 0.84f),
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                    ),
                ),
            )
            .semantics {
                contentDescription = selectedPoint?.let { point ->
                    "Token balance ${point.balance}, ${signedCompactNumber(point.delta)} on ${
                        point.date.format(DateTimeFormatter.ofPattern("MMM d"))
                    }"
                } ?: "Token balance chart"
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showSelectionReadout && selectedPoint != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            selectedPoint.date.format(DateTimeFormatter.ofPattern("MMM d")),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            "Balance ${selectedPoint.balance}",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        MiniTag(
                            text = signedCompactNumber(selectedPoint.delta),
                            accent = tokenTrendColor(selectedPoint.delta, palette).copy(alpha = 0.16f),
                        )
                        Text(
                            tokenBalancePointActivityLabel(selectedPoint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .pointerInput(points.size) {
                        detectTapGestures { offset ->
                            updateSelectedIndex(tokenChartNearestPointIndex(points.size, offset.x, size.width.toFloat()))
                        }
                    }
                    .pointerInput(points.size) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                updateSelectedIndex(tokenChartNearestPointIndex(points.size, offset.x, size.width.toFloat()))
                            },
                            onDrag = { change, _ ->
                                updateSelectedIndex(tokenChartNearestPointIndex(points.size, change.position.x, size.width.toFloat()))
                            },
                        )
                    },
            ) {
                val minBalance = minOf(points.minOfOrNull { it.balance } ?: 0, 0)
                val maxBalance = maxOf(points.maxOfOrNull { it.balance } ?: 0, 0)
                val balanceRange = (maxBalance - minBalance).coerceAtLeast(1)
                val width = size.width
                val height = size.height
                val verticalInset = 8.dp.toPx()
                val usableHeight = (height - (verticalInset * 2f)).coerceAtLeast(1f)

                repeat(4) { index ->
                    val y = verticalInset + ((usableHeight / 3f) * index)
                    drawLine(
                        color = palette.graphGrid,
                        start = androidx.compose.ui.geometry.Offset(0f, y),
                        end = androidx.compose.ui.geometry.Offset(width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)),
                    )
                }

                fun pointOffset(index: Int, point: AdherenceCurrencyTrendPoint): androidx.compose.ui.geometry.Offset {
                    val denominator = (points.size - 1).coerceAtLeast(1)
                    val x = if (points.size == 1) width / 2f else (index.toFloat() / denominator.toFloat()) * width
                    val normalized = (point.balance - minBalance).toFloat() / balanceRange.toFloat()
                    val y = verticalInset + usableHeight - (normalized * usableHeight)
                    return androidx.compose.ui.geometry.Offset(x, y)
                }

                if (minBalance < 0 && maxBalance > 0) {
                    val zeroY = pointOffset(0, points.first().copy(balance = 0)).y
                    drawLine(
                        color = palette.graphLabel.copy(alpha = 0.28f),
                        start = androidx.compose.ui.geometry.Offset(0f, zeroY),
                        end = androidx.compose.ui.geometry.Offset(width, zeroY),
                        strokeWidth = 1.dp.toPx(),
                    )
                }

                val linePath = Path()
                val areaPath = Path()
                points.forEachIndexed { index, point ->
                    val offset = pointOffset(index, point)
                    if (index == 0) {
                        linePath.moveTo(offset.x, offset.y)
                        areaPath.moveTo(offset.x, height)
                        areaPath.lineTo(offset.x, offset.y)
                    } else {
                        linePath.lineTo(offset.x, offset.y)
                        areaPath.lineTo(offset.x, offset.y)
                    }
                }
                val lastOffset = pointOffset(points.lastIndex, points.last())
                areaPath.lineTo(lastOffset.x, height)
                areaPath.close()

                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            chartColor.copy(alpha = 0.32f),
                            chartColor.copy(alpha = 0.02f),
                        ),
                    ),
                )
                drawPath(
                    path = linePath,
                    color = chartColor.copy(alpha = 0.22f),
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                )
                drawPath(
                    path = linePath,
                    color = chartColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )

                points.forEachIndexed { index, point ->
                    if (point.delta == 0 && index != selectedIndex) return@forEachIndexed
                    val offset = pointOffset(index, point)
                    val pointColor = tokenTrendColor(point.delta, palette)
                    val isSelected = index == selectedIndex
                    drawCircle(
                        color = pointColor.copy(alpha = if (isSelected) 0.24f else 0.18f),
                        radius = if (isSelected) 11.dp.toPx() else 7.dp.toPx(),
                        center = offset,
                    )
                    drawCircle(
                        color = pointColor,
                        radius = if (isSelected) 4.8.dp.toPx() else 3.4.dp.toPx(),
                        center = offset,
                    )
                }

                selectedPoint?.let { point ->
                    val selectedOffset = pointOffset(selectedIndex, point)
                    val selectedColor = tokenTrendColor(point.delta, palette)
                    drawLine(
                        color = palette.graphLabel.copy(alpha = 0.42f),
                        start = androidx.compose.ui.geometry.Offset(selectedOffset.x, verticalInset),
                        end = androidx.compose.ui.geometry.Offset(selectedOffset.x, height),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 7f)),
                    )
                    drawLine(
                        color = palette.graphLabel.copy(alpha = 0.18f),
                        start = androidx.compose.ui.geometry.Offset(0f, selectedOffset.y),
                        end = androidx.compose.ui.geometry.Offset(width, selectedOffset.y),
                        strokeWidth = 1.dp.toPx(),
                    )
                    drawCircle(
                        color = selectedColor.copy(alpha = 0.18f),
                        radius = 15.dp.toPx(),
                        center = selectedOffset,
                    )
                    drawCircle(
                        color = selectedPointSurface,
                        radius = 8.dp.toPx(),
                        center = selectedOffset,
                    )
                    drawCircle(
                        color = selectedColor,
                        radius = 5.dp.toPx(),
                        center = selectedOffset,
                    )
                }
            }
        }
    }
}

internal fun strengthScoreDeltaLabel(summary: StrengthScoreSummary): String = when {
    summary.previousScore == null -> "First tracked workout"
    summary.deltaFromPrevious > 0 -> "+${summary.deltaFromPrevious} vs last"
    summary.deltaFromPrevious < 0 -> "${summary.deltaFromPrevious} vs last"
    else -> "Flat vs last"
}

private fun strengthScoreTrendIcon(summary: StrengthScoreSummary): ImageVector = when {
    summary.previousScore == null -> Icons.Rounded.QueryStats
    summary.deltaFromPrevious > 0 -> Icons.Rounded.FitnessCenter
    summary.deltaFromPrevious < 0 -> Icons.Rounded.Schedule
    else -> Icons.Rounded.QueryStats
}

@Composable
private fun strengthScoreTrendAccent(summary: StrengthScoreSummary): GlowAccent = when {
    summary.previousScore == null -> amethystAccent
    summary.deltaFromPrevious > 0 -> surgeAccent
    summary.deltaFromPrevious < 0 -> emberAccent
    else -> momentumAccent
}

@Composable
private fun StrengthScoreCard(summary: StrengthScoreSummary) {
    val accent = strengthScoreTrendAccent(summary)
    val recentTimeline = summary.timeline.takeLast(6)
    val maxScore = recentTimeline.maxOfOrNull { it.runningScore }?.coerceAtLeast(1) ?: 1

    FeatureCard(containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Strength Score", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                    Text(
                        "Smoothed from recent estimated max effort and completed workload.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = strengthScoreTrendIcon(summary),
                    contentDescription = null,
                    tint = accent.start,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        formatCompactNumber(summary.currentScore.toDouble()),
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Black,
                    )
                    MiniTag(
                        text = strengthScoreDeltaLabel(summary),
                        accent = accent.start.copy(alpha = 0.18f),
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Peak ${formatCompactNumber(summary.bestScore.toDouble())}", fontWeight = FontWeight.SemiBold)
                    Text(
                        "${summary.totalTrackedWorkouts} tracked workout${if (summary.totalTrackedWorkouts == 1) "" else "s"}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (recentTimeline.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    recentTimeline.forEach { point ->
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(68.dp),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(((point.runningScore.toFloat() / maxScore) * 68f).coerceAtLeast(12f).dp)
                                        .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 2.dp))
                                        .background(accent.color),
                                )
                            }
                            Text(
                                formatCompactNumber(point.runningScore.toDouble()),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryStatTile(
    title: String,
    value: String,
    supportingText: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
) {
    val accent = accentForKey(title)
    Surface(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .then(if (onClick != null) Modifier.semantics { role = Role.Button } else Modifier)
            .heightIn(min = 116.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f),
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    MiniTag(text = title, accent = accent.color)
                }
                if (onClick != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.62f),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
            Text(
                supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.74f),
                fontWeight = FontWeight.Medium,
                lineHeight = 16.sp,
            )
        }
    }
}

@Composable
private fun HistoryStatsScreen(
    data: HistoryDashboardData,
    selectedFilterName: String,
    onSelectedFilterNameChange: (String) -> Unit,
    scrollState: ScrollState,
    onBack: () -> Unit,
) {
    val selectedFilter = remember(selectedFilterName) {
        HistoryStatsFilter.entries.firstOrNull { it.name == selectedFilterName } ?: HistoryStatsFilter.AllTime
    }
    val stats = remember(data.workoutMetrics, selectedFilter) {
        buildHistoryStatsPeriodData(data.workoutMetrics, selectedFilter)
    }

    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HistoryDetailHeader(title = "Stats", onBack = onBack)
            FeatureCard(containerColor = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Stats", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Black)
                            Text(
                                "${stats.workoutCount} workout${if (stats.workoutCount == 1) "" else "s"}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.QueryStats,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    ChoiceChipRow(
                        values = HistoryStatsFilter.entries.map(HistoryStatsFilter::label),
                        selected = selectedFilter.label,
                        onSelect = { label ->
                            onSelectedFilterNameChange(
                                HistoryStatsFilter.entries
                                    .firstOrNull { it.label == label }
                                    ?.name
                                    ?: HistoryStatsFilter.AllTime.name,
                            )
                        },
                    )
                }
            }

            if (stats.workoutCount == 0) {
                FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)) {
                    Text(
                        text = "No completed workouts in this range yet.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                StatRail(
                    items = listOf(
                        Triple("Workouts", stats.workoutCount.toString(), selectedFilter.label),
                        Triple("Active days", stats.activeDayCount.toString(), "training days"),
                        Triple("Weekly pace", "${decimalString(stats.weeklyPace)}/wk", "average"),
                    ),
                )
                StatRail(
                    items = listOf(
                        Triple("Total time", formatMinutes(stats.totalMinutes * 60), "logged"),
                        Triple("Avg duration", formatMinutes(stats.averageDurationSeconds), "per workout"),
                        Triple("Longest", formatMinutes(stats.longestWorkoutSeconds), "single workout"),
                    ),
                )
                StatRail(
                    items = listOf(
                        Triple("Volume", formatVolume(stats.totalVolume), "total"),
                        Triple("Avg volume", formatVolume(stats.averageVolumePerWorkout), "per workout"),
                        Triple("Best volume", formatVolume(stats.highestVolumeWorkout), "single workout"),
                    ),
                )
                StatRail(
                    items = listOf(
                        Triple("Sets", stats.completedSets.toString(), "completed"),
                        Triple("Avg sets", decimalString(stats.averageSetsPerWorkout), "per workout"),
                        Triple("Exercises", stats.loggedExercises.toString(), "logged"),
                    ),
                )
                StatRail(
                    items = listOf(
                        Triple("Avg exercises", decimalString(stats.averageExercisesPerWorkout), "per workout"),
                        Triple("Density", decimalString(stats.workoutsPerActiveDay), "workouts/day"),
                        Triple("Busiest day", stats.busiestDayWorkoutCount.toString(), "workouts"),
                    ),
                )
            }
        }
    }
}

@Composable
private fun HistoryWorkoutStatsScreen(
    data: HistoryDashboardData,
    scrollState: ScrollState,
    onBack: () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HistoryDetailHeader(title = "Workouts", onBack = onBack)
            FeatureCard(containerColor = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    StatRail(
                        items = listOf(
                            Triple("Total workouts", data.totalWorkouts.toString(), ""),
                            Triple("Total time", formatMinutes(data.totalMinutes * 60), ""),
                            Triple("Longest streak", "${data.longestStreakWeeks} wk", ""),
                        ),
                    )
                    StatRail(
                        items = listOf(
                            Triple("Completed sets", data.totalSets.toString(), ""),
                            Triple("Logged exercises", data.totalExercises.toString(), ""),
                            Triple("Active days", data.activeDayCount.toString(), ""),
                        ),
                    )
                    StatRail(
                        items = listOf(
                            Triple("Top exercise", data.topExercise ?: "N/A", ""),
                            Triple("Top equipment", data.topEquipment ?: "N/A", ""),
                            Triple("Volume", formatVolume(data.totalVolume), ""),
                        ),
                    )
                    Text("Past 6 months volume", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                        val maxVolume = data.monthlyVolume.maxOfOrNull { it.second }?.takeIf { it > 0 } ?: 1.0
                        data.monthlyVolume.forEach { (month, volume) ->
                            Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height((120 * (volume / maxVolume)).coerceAtLeast(8.0).dp)
                                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)),
                                )
                                Text(month.format(DateTimeFormatter.ofPattern("M")), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryMilestonesScreen(
    data: HistoryDashboardData,
    scrollState: ScrollState,
    onBack: () -> Unit,
) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HistoryDetailHeader(title = "Milestones", onBack = onBack)
            FeatureCard(containerColor = MaterialTheme.colorScheme.surface) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RewardMedallion(
                        icon = Icons.Rounded.WorkspacePremium,
                        accent = momentumAccent,
                        achieved = data.milestoneProgress.any { it.current >= it.target },
                        modifier = Modifier.size(76.dp),
                        iconSize = 28.dp,
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Milestones", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Track your workout consistency, training time, and total volume.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            data.milestoneProgress.forEach { milestone ->
                MilestoneRewardCard(milestone = milestone)
            }
        }
    }
}

@Composable
private fun HistoryStreakScreen(
    data: HistoryDashboardData,
    scrollState: ScrollState,
    onBack: () -> Unit,
) {
    val streakSpec = streakRewardSpec(data.currentStreakWeeks)
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            HistoryDetailHeader(title = "Streak", onBack = onBack)
            FeatureCard(
                containerColor = MaterialTheme.colorScheme.surface,
                accentKey = "streak history ${streakSpec.token}",
            ) {
                Column {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RewardMedallion(
                            icon = streakSpec.icon,
                            accent = streakSpec.accent,
                            achieved = data.currentStreakWeeks > 0,
                            modifier = Modifier.size(84.dp),
                            iconSize = 30.dp,
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            MiniTag(streakSpec.token, accent = streakSpec.accent.color.copy(alpha = 0.18f))
                            Text("${data.currentStreakWeeks}-Week Streak", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                            Text(
                                streakSpec.message,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Goal: ${data.weeklyGoal} or more workouts per week",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "Longest streak: ${data.longestStreakWeeks} week${if (data.longestStreakWeeks == 1) "" else "s"}",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
            FeatureCard(containerColor = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    data.streakWeeks.forEach { week ->
                        val hitGoal = week.workoutCount >= data.weeklyGoal
                        val weekAccent = if (hitGoal) momentumAccent else surgeAccent
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RewardMedallion(
                                    icon = if (hitGoal) Icons.Rounded.EmojiEvents else Icons.Rounded.WorkspacePremium,
                                    accent = weekAccent,
                                    achieved = hitGoal,
                                    showRibbons = false,
                                    modifier = Modifier.size(34.dp),
                                    iconSize = 16.dp,
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "Week of ${week.weekStart.format(DateTimeFormatter.ofPattern("MMM d"))}",
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        if (hitGoal) {
                                            "Goal met with ${week.workoutCount} workout${if (week.workoutCount == 1) "" else "s"}."
                                        } else {
                                            "${week.workoutCount} workout${if (week.workoutCount == 1) "" else "s"} logged."
                                        },
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                week.days.forEach { day ->
                                    val dayFill = if (day.workoutCount > 0) LocalUiColors.current.workoutDayFill else MaterialTheme.colorScheme.surfaceVariant
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(day.date.format(DateTimeFormatter.ofPattern("E")).take(2))
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .background(dayFill, RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                day.date.dayOfMonth.toString(),
                                                fontWeight = FontWeight.Bold,
                                                color = readableTextColorFor(dayFill),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryDetailHeader(title: String, onBack: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowLeft,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Text(
            title,
            color = MaterialTheme.colorScheme.onBackground,
            fontFamily = DisplayFamily,
            fontSize = 28.sp,
            letterSpacing = 0.02.em,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MilestoneRewardCard(milestone: MilestoneProgress) {
    val achieved = milestone.current >= milestone.target
    val spec = milestoneRewardSpec(milestone)
    val isCelebrating = milestone.celebrationThreshold != null
    val celebrationPulse by rememberInfiniteTransition(label = "milestone-celebration-pulse")
        .animateFloat(
            initialValue = 0.34f,
            targetValue = 0.86f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "milestone-celebration-alpha",
        )
    var showAwardedMedals by remember { mutableStateOf(false) }
    FeatureCard(
        modifier = Modifier
            .clickable { showAwardedMedals = true }
            .semantics(mergeDescendants = true) {
                contentDescription = "View ${milestone.title} milestone medals"
                role = Role.Button
            },
        containerColor = MaterialTheme.colorScheme.surface,
        border = if (isCelebrating) BorderStroke(1.dp, spec.accent.start.copy(alpha = celebrationPulse)) else null,
        elevation = if (isCelebrating) 8.dp else 0.dp,
        accentKey = "milestone ${milestone.title}",
    ) {
        Column {
            if (isCelebrating) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(spec.accent.glow.copy(alpha = 0.58f))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = spec.accent.start,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        "Medal week",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        "${milestone.celebrationDaysRemaining} day${if (milestone.celebrationDaysRemaining == 1) "" else "s"} left",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RewardMedallion(
                    icon = spec.icon,
                    accent = spec.accent,
                    achieved = achieved,
                    modifier = Modifier.size(68.dp),
                    iconSize = 25.dp,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MiniTag(spec.token, accent = spec.accent.start.copy(alpha = 0.18f))
                        if (achieved) {
                            MiniTag("Unlocked", accent = spec.accent.end.copy(alpha = 0.2f))
                        }
                        milestone.celebrationThreshold?.let {
                            MiniTag("Celebrating ${formatMilestoneValue(it, milestone.unit)}", accent = spec.accent.glow.copy(alpha = 0.72f))
                        }
                    }
                    Text(milestone.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        spec.message,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${milestone.awardedThresholds.size} of ${milestone.thresholds.size} medals awarded",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    ProgressPill(
                        current = milestone.current,
                        target = milestone.target,
                        label = milestone.celebrationThreshold?.let { "Medal earned: ${formatMilestoneValue(it, milestone.unit)}" }
                            ?: formatMilestoneProgressLabel(
                                current = milestone.current,
                                target = milestone.target,
                                unit = milestone.unit,
                            ),
                        accent = spec.accent,
                    )
                }
            }
        }
    }
    if (showAwardedMedals) {
        MilestoneAwardsDialog(
            milestone = milestone,
            spec = spec,
            onDismiss = { showAwardedMedals = false },
        )
    }
}

@Composable
private fun MilestoneAwardsDialog(
    milestone: MilestoneProgress,
    spec: RewardVisualSpec,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${milestone.title} medals") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    "Current: ${formatMilestoneValue(milestone.current, milestone.unit)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                milestone.thresholds.forEach { threshold ->
                    val awarded = threshold in milestone.awardedThresholds
                    val isCurrentTarget = !awarded && threshold == milestone.target
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                if (awarded) spec.accent.glow.copy(alpha = 0.42f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.36f),
                                RoundedCornerShape(8.dp),
                            )
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RewardMedallion(
                            icon = spec.icon,
                            accent = spec.accent,
                            achieved = awarded,
                            showRibbons = false,
                            modifier = Modifier.size(34.dp),
                            iconSize = 16.dp,
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                formatMilestoneValue(threshold, milestone.unit),
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                when {
                                    awarded -> "Awarded"
                                    isCurrentTarget -> "Current target"
                                    else -> "Locked"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
    )
}

@Composable
private fun RewardMedallion(
    icon: ImageVector,
    accent: GlowAccent,
    modifier: Modifier = Modifier,
    achieved: Boolean,
    showRibbons: Boolean = true,
    iconSize: androidx.compose.ui.unit.Dp = 24.dp,
) {
    val uiColors = LocalUiColors.current
    val colorScheme = MaterialTheme.colorScheme
    val isDarkTheme = LocalToastLiftIsDarkTheme.current
    val faceColor = if (achieved) {
        accent.color.copy(alpha = if (isDarkTheme) 0.22f else 0.13f).compositeOver(colorScheme.surface)
    } else {
        colorScheme.surfaceVariant.copy(alpha = if (isDarkTheme) 0.28f else 0.42f).compositeOver(colorScheme.surface)
    }
    val ringColor = accent.color.copy(alpha = if (achieved) 0.9f else 0.68f)
    val ribbonLeftColor = accent.color.copy(alpha = if (achieved) 0.76f else 0.5f)
    val ribbonRightColor = accent.color.copy(alpha = if (achieved) 0.92f else 0.6f)
    val shadowColor = Color.Black.copy(alpha = if (isDarkTheme) 0.26f else 0.08f)
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val badgeCenter = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height * if (showRibbons) 0.42f else 0.5f)
            val outerRadius = size.minDimension * if (showRibbons) 0.31f else 0.39f
            val faceRadius = outerRadius * 0.74f
            val symbolRadius = outerRadius * 0.57f
            if (showRibbons) {
                val ribbonTop = badgeCenter.y + outerRadius * 0.48f
                val ribbonBottom = size.height * 0.92f
                val ribbonNotch = outerRadius * 0.24f
                val leftRibbon = Path().apply {
                    moveTo(badgeCenter.x - outerRadius * 0.72f, ribbonTop)
                    lineTo(badgeCenter.x - outerRadius * 0.14f, ribbonTop + outerRadius * 0.06f)
                    lineTo(badgeCenter.x - outerRadius * 0.24f, ribbonBottom)
                    lineTo(badgeCenter.x - outerRadius * 0.58f, ribbonBottom - ribbonNotch)
                    lineTo(badgeCenter.x - outerRadius * 0.92f, ribbonBottom)
                    close()
                }
                val rightRibbon = Path().apply {
                    moveTo(badgeCenter.x + outerRadius * 0.14f, ribbonTop + outerRadius * 0.06f)
                    lineTo(badgeCenter.x + outerRadius * 0.72f, ribbonTop)
                    lineTo(badgeCenter.x + outerRadius * 0.92f, ribbonBottom)
                    lineTo(badgeCenter.x + outerRadius * 0.58f, ribbonBottom - ribbonNotch)
                    lineTo(badgeCenter.x + outerRadius * 0.24f, ribbonBottom)
                    close()
                }
                drawPath(leftRibbon, color = ribbonLeftColor)
                drawPath(rightRibbon, color = ribbonRightColor)
                drawLine(
                    color = shadowColor,
                    start = androidx.compose.ui.geometry.Offset(badgeCenter.x, ribbonTop + outerRadius * 0.08f),
                    end = androidx.compose.ui.geometry.Offset(badgeCenter.x, ribbonBottom - ribbonNotch * 0.4f),
                    strokeWidth = outerRadius * 0.08f,
                    cap = StrokeCap.Round,
                )
            }
            drawCircle(
                color = accent.color.copy(alpha = if (achieved) 0.13f else 0.08f),
                radius = outerRadius * 1.22f,
                center = badgeCenter,
            )
            drawCircle(
                color = shadowColor,
                radius = outerRadius * 1.02f,
                center = badgeCenter.copy(y = badgeCenter.y + outerRadius * 0.08f),
            )
            drawCircle(
                color = ringColor,
                radius = outerRadius,
                center = badgeCenter,
            )
            drawCircle(
                color = uiColors.highlight.copy(alpha = if (achieved) 0.36f else 0.22f),
                radius = outerRadius * 0.84f,
                center = badgeCenter,
            )
            drawCircle(
                color = faceColor,
                radius = faceRadius,
                center = badgeCenter,
            )
            drawCircle(
                color = ringColor,
                radius = faceRadius,
                center = badgeCenter,
                style = Stroke(width = outerRadius * 0.1f),
            )
            drawCircle(
                color = accent.color.copy(alpha = if (achieved) 0.96f else 0.82f),
                radius = symbolRadius,
                center = badgeCenter,
            )
            drawArc(
                color = uiColors.highlight.copy(alpha = if (achieved) 0.68f else 0.38f),
                startAngle = 218f,
                sweepAngle = 88f,
                useCenter = false,
                topLeft = androidx.compose.ui.geometry.Offset(
                    badgeCenter.x - faceRadius * 0.78f,
                    badgeCenter.y - faceRadius * 0.78f,
                ),
                size = androidx.compose.ui.geometry.Size(faceRadius * 1.56f, faceRadius * 1.56f),
                style = Stroke(width = outerRadius * 0.09f, cap = StrokeCap.Round),
            )
            if (achieved) {
                val sealCenter = androidx.compose.ui.geometry.Offset(
                    badgeCenter.x + outerRadius * 0.68f,
                    badgeCenter.y - outerRadius * 0.68f,
                )
                val sealRadius = outerRadius * 0.27f
                drawCircle(color = colorScheme.surface, radius = sealRadius * 1.12f, center = sealCenter)
                drawCircle(color = ringColor, radius = sealRadius, center = sealCenter)
                drawLine(
                    color = accent.textOnAccent,
                    start = androidx.compose.ui.geometry.Offset(sealCenter.x - sealRadius * 0.38f, sealCenter.y),
                    end = androidx.compose.ui.geometry.Offset(sealCenter.x - sealRadius * 0.08f, sealCenter.y + sealRadius * 0.32f),
                    strokeWidth = sealRadius * 0.24f,
                    cap = StrokeCap.Round,
                )
                drawLine(
                    color = accent.textOnAccent,
                    start = androidx.compose.ui.geometry.Offset(sealCenter.x - sealRadius * 0.08f, sealCenter.y + sealRadius * 0.32f),
                    end = androidx.compose.ui.geometry.Offset(sealCenter.x + sealRadius * 0.46f, sealCenter.y - sealRadius * 0.38f),
                    strokeWidth = sealRadius * 0.24f,
                    cap = StrokeCap.Round,
                )
            }
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent.textOnAccent,
            modifier = Modifier
                .size(iconSize)
                .offset(y = if (showRibbons) (-6).dp else 0.dp),
        )
    }
}

@Composable
private fun ProgressPill(current: Int, target: Int, label: String, accent: GlowAccent? = null) {
    val resolvedAccent = accent ?: accentForKey(label)
    val progress = (current.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                label,
                modifier = Modifier.weight(1f),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                "${(progress * 100).roundToInt()}%",
                modifier = Modifier.widthIn(min = 52.dp),
                color = resolvedAccent.color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(LocalUiColors.current.progressTrack),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .fillMaxSize()
                    .clip(RoundedCornerShape(2.dp))
                    .background(resolvedAccent.color),
            )
        }
    }
}

internal fun buildHistoryDashboardData(
    history: List<HistorySummary>,
    historyWorkoutMetrics: List<HistoryWorkoutMetric>,
    weeklyGoal: Int,
    topExercise: String?,
    topEquipment: String?,
    strengthScore: StrengthScoreSummary?,
    today: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): HistoryDashboardData {
    val metrics = effectiveHistoryWorkoutMetrics(history = history, historyWorkoutMetrics = historyWorkoutMetrics)
    val workoutDates = metrics.mapNotNull { historyWorkoutMetricStartedLocalDate(it, zoneId) }
    val workoutCountsByDate = workoutDates.groupingBy { it }.eachCount()
    val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.SUNDAY))
    val currentWeekDays = (0L..6L).map { offset ->
        val date = currentWeekStart.plusDays(offset)
        HistoryCalendarDay(date = date, workoutCount = workoutCountsByDate[date] ?: 0)
    }
    val workoutsByWeek = workoutDates.groupingBy { it.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.SUNDAY)) }.eachCount().toSortedMap()
    val longestStreak = calculateLongestStreak(workoutsByWeek, weeklyGoal)
    val currentStreak = calculateCurrentStreak(workoutsByWeek, weeklyGoal, currentWeekStart)
    val streakWeeks = buildList {
        val weeksToShow = maxOf(currentStreak, 1)
        repeat(weeksToShow.coerceAtMost(4)) { index ->
            val weekStart = currentWeekStart.minusWeeks((weeksToShow - index - 1).toLong())
            add(
                HistoryWeekSnapshot(
                    weekStart = weekStart,
                    workoutCount = workoutsByWeek[weekStart] ?: 0,
                    days = (0L..6L).map { offset ->
                        val date = weekStart.plusDays(offset)
                        HistoryCalendarDay(date = date, workoutCount = workoutCountsByDate[date] ?: 0)
                    },
                ),
            )
        }
    }
    val monthlyVolume = (-5L..0L).map { offset ->
        val month = YearMonth.from(today).plusMonths(offset)
        month to metrics.filter {
            historyWorkoutMetricStartedLocalDate(it, zoneId)?.let(YearMonth::from) == month
        }.sumOf { it.totalVolume }
    }
    val totalWorkouts = metrics.size
    val totalMinutes = metrics.sumOf { it.durationSeconds } / 60
    val totalVolume = metrics.sumOf { it.totalVolume }
    val totalSets = metrics.sumOf { it.setCount }
    val totalExercises = metrics.sumOf { it.exerciseCount }
    return HistoryDashboardData(
        totalWorkouts = totalWorkouts,
        totalMinutes = totalMinutes,
        totalVolume = totalVolume,
        totalSets = totalSets,
        totalExercises = totalExercises,
        activeDayCount = workoutDates.toSet().size,
        weeklyGoal = weeklyGoal,
        currentWeekCount = currentWeekDays.sumOf { it.workoutCount },
        currentStreakWeeks = currentStreak,
        longestStreakWeeks = longestStreak,
        topExercise = topExercise,
        topEquipment = topEquipment,
        currentWeekDays = currentWeekDays,
        streakWeeks = streakWeeks,
        monthlyVolume = monthlyVolume,
        milestoneProgress = listOf(
            buildMilestoneProgress(
                title = "Volume",
                current = totalVolume.toInt(),
                thresholds = listOf(50_000, 100_000, 500_000, 750_000, 1_000_000, 2_000_000, 5_000_000, 10_000_000),
                unit = "lb",
                reachedDates = milestoneReachedDates(
                    metrics = metrics,
                    thresholds = listOf(50_000, 100_000, 500_000, 750_000, 1_000_000, 2_000_000, 5_000_000, 10_000_000),
                    zoneId = zoneId,
                    contribution = { it.totalVolume },
                ),
                today = today,
            ),
            buildMilestoneProgress(
                title = "Workouts",
                current = totalWorkouts,
                thresholds = listOf(1, 10, 25, 50, 100, 250, 500, 1_000, 2_500, 5_000, 10_000),
                unit = "workouts",
                reachedDates = milestoneReachedDates(
                    metrics = metrics,
                    thresholds = listOf(1, 10, 25, 50, 100, 250, 500, 1_000, 2_500, 5_000, 10_000),
                    zoneId = zoneId,
                    contribution = { 1.0 },
                ),
                today = today,
            ),
            buildMilestoneProgress(
                title = "Minutes",
                current = totalMinutes,
                thresholds = listOf(300, 600, 1_200, 2_400),
                unit = "min",
                reachedDates = milestoneReachedDates(
                    metrics = metrics,
                    thresholds = listOf(300, 600, 1_200, 2_400),
                    zoneId = zoneId,
                    contribution = { it.durationSeconds / 60.0 },
                ),
                today = today,
            ),
        ),
        strengthScore = strengthScore,
        workoutMetrics = metrics,
    )
}

private fun buildMilestoneProgress(
    title: String,
    current: Int,
    thresholds: List<Int>,
    unit: String,
    reachedDates: Map<Int, LocalDate> = emptyMap(),
    today: LocalDate = LocalDate.now(),
): MilestoneProgress {
    val awardedThresholds = thresholds.filter { current >= it }
    val latestAwardedThreshold = awardedThresholds.lastOrNull()
    val latestAwardedDate = latestAwardedThreshold?.let(reachedDates::get)
    val daysSinceAward = latestAwardedDate?.let { today.toEpochDay() - it.toEpochDay() }
    val isCelebrating = latestAwardedThreshold != null && daysSinceAward != null && daysSinceAward in 0L..6L
    val target = if (isCelebrating && latestAwardedThreshold != null) latestAwardedThreshold else nextMilestone(current, thresholds)
    return MilestoneProgress(
        title = title,
        current = current,
        target = target,
        unit = unit,
        achievedCount = awardedThresholds.size,
        thresholds = thresholds,
        awardedThresholds = awardedThresholds,
        celebrationThreshold = latestAwardedThreshold.takeIf { isCelebrating },
        celebrationDaysRemaining = if (isCelebrating) (7 - daysSinceAward!!.toInt()).coerceIn(1, 7) else 0,
    )
}

private fun milestoneReachedDates(
    metrics: List<HistoryWorkoutMetric>,
    thresholds: List<Int>,
    zoneId: ZoneId,
    contribution: (HistoryWorkoutMetric) -> Double,
): Map<Int, LocalDate> {
    if (metrics.isEmpty() || thresholds.isEmpty()) return emptyMap()
    val sortedThresholds = thresholds.sorted()
    val reachedDates = linkedMapOf<Int, LocalDate>()
    var thresholdIndex = 0
    var cumulative = 0.0
    metrics
        .mapNotNull { metric ->
            historyWorkoutMetricStartedLocalDate(metric, zoneId)?.let { date -> metric to date }
        }
        .sortedWith(compareBy<Pair<HistoryWorkoutMetric, LocalDate>> { it.second }.thenBy { it.first.id })
        .forEach { (metric, date) ->
            cumulative += contribution(metric)
            while (thresholdIndex < sortedThresholds.size && cumulative >= sortedThresholds[thresholdIndex]) {
                reachedDates[sortedThresholds[thresholdIndex]] = date
                thresholdIndex += 1
            }
        }
    return reachedDates
}

private fun effectiveHistoryWorkoutMetrics(
    history: List<HistorySummary>,
    historyWorkoutMetrics: List<HistoryWorkoutMetric>,
): List<HistoryWorkoutMetric> {
    if (historyWorkoutMetrics.isNotEmpty() || history.isEmpty()) return historyWorkoutMetrics
    return history.map { summary ->
        HistoryWorkoutMetric(
            id = summary.id,
            completedAtUtc = summary.completedAtUtc,
            startedAtUtc = summary.startedAtUtc,
            durationSeconds = summary.durationSeconds,
            totalVolume = summary.totalVolume,
            exerciseCount = summary.exerciseCount,
            setCount = summary.setCount,
        )
    }
}

internal fun buildHistoryStatsPeriodData(
    metrics: List<HistoryWorkoutMetric>,
    filter: HistoryStatsFilter,
    today: LocalDate = LocalDate.now(),
    zoneId: ZoneId = ZoneId.systemDefault(),
): HistoryStatsPeriodData {
    val datedMetrics = metrics.mapNotNull { metric ->
        historyWorkoutMetricStartedLocalDate(metric, zoneId)?.let { date -> metric to date }
    }
    val filteredMetrics = filter.days?.let { days ->
        val startDate = today.minusDays(days - 1L)
        datedMetrics
            .filter { (_, date) -> !date.isBefore(startDate) && !date.isAfter(today) }
            .map { (metric, _) -> metric }
    } ?: metrics
    val filteredDates = filter.days?.let { days ->
        val startDate = today.minusDays(days - 1L)
        datedMetrics
            .map { (_, date) -> date }
            .filter { date -> !date.isBefore(startDate) && !date.isAfter(today) }
    } ?: datedMetrics.map { (_, date) -> date }

    val workoutCount = filteredMetrics.size
    val totalSeconds = filteredMetrics.sumOf { it.durationSeconds }
    val totalVolume = filteredMetrics.sumOf { it.totalVolume }
    val completedSets = filteredMetrics.sumOf { it.setCount }
    val loggedExercises = filteredMetrics.sumOf { it.exerciseCount }
    val activeDayCount = filteredDates.toSet().size
    val busiestDayWorkoutCount = filteredDates.groupingBy { it }.eachCount().values.maxOrNull() ?: 0
    val activeWeekCount = filteredDates
        .map { it.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.SUNDAY)) }
        .toSet()
        .size
        .coerceAtLeast(1)
    val weeklyPace = filter.days?.let { days ->
        workoutCount.toDouble() * 7.0 / days.toDouble()
    } ?: if (workoutCount == 0) {
        0.0
    } else {
        workoutCount.toDouble() / activeWeekCount.toDouble()
    }

    return HistoryStatsPeriodData(
        workoutCount = workoutCount,
        activeDayCount = activeDayCount,
        totalMinutes = totalSeconds / 60,
        totalVolume = totalVolume,
        completedSets = completedSets,
        loggedExercises = loggedExercises,
        averageDurationSeconds = if (workoutCount == 0) 0 else totalSeconds / workoutCount,
        averageVolumePerWorkout = if (workoutCount == 0) 0.0 else totalVolume / workoutCount.toDouble(),
        averageSetsPerWorkout = if (workoutCount == 0) 0.0 else completedSets.toDouble() / workoutCount.toDouble(),
        averageExercisesPerWorkout = if (workoutCount == 0) 0.0 else loggedExercises.toDouble() / workoutCount.toDouble(),
        workoutsPerActiveDay = if (activeDayCount == 0) 0.0 else workoutCount.toDouble() / activeDayCount.toDouble(),
        weeklyPace = weeklyPace,
        longestWorkoutSeconds = filteredMetrics.maxOfOrNull { it.durationSeconds } ?: 0,
        highestVolumeWorkout = filteredMetrics.maxOfOrNull { it.totalVolume } ?: 0.0,
        busiestDayWorkoutCount = busiestDayWorkoutCount,
    )
}

private data class HistoryCalendarWorkoutSnapshot(
    val summary: HistorySummary,
    val date: LocalDate,
)

internal data class HistoryDateSection(
    val date: LocalDate?,
    val label: String,
    val entries: List<HistorySummary>,
) {
    val dateKey: String
        get() = date?.toString() ?: label
}

internal fun historyStartedLocalDate(
    summary: HistorySummary,
    zoneId: ZoneId = ZoneId.systemDefault(),
): LocalDate? {
    return runCatching {
        Instant.parse(summary.workoutOccurredAtUtc).atZone(zoneId).toLocalDate()
    }.getOrNull()
}

internal fun historyWorkoutMetricStartedLocalDate(
    metric: HistoryWorkoutMetric,
    zoneId: ZoneId = ZoneId.systemDefault(),
): LocalDate? {
    return runCatching {
        Instant.parse(metric.startedAtUtc).atZone(zoneId).toLocalDate()
    }.getOrNull() ?: runCatching {
        Instant.parse(metric.completedAtUtc).atZone(zoneId).toLocalDate()
    }.getOrNull()
}

internal fun buildHistoryDateSections(
    history: List<HistorySummary>,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<HistoryDateSection> {
    val buckets = linkedMapOf<LocalDate?, MutableList<HistorySummary>>()
    history.forEach { entry ->
        val date = historyStartedLocalDate(entry, zoneId)
        buckets.getOrPut(date) { mutableListOf() } += entry
    }
    return buckets.map { (date, entries) ->
        HistoryDateSection(
            date = date,
            label = date?.let(::formatHistoryDateSeparator) ?: "Undated",
            entries = entries,
        )
    }
}

internal fun formatHistoryDateSeparator(date: LocalDate): String {
    return date.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.US))
}

internal fun formatHistoryEntryTime(
    entry: HistorySummary,
    zoneId: ZoneId = ZoneId.systemDefault(),
): String {
    return runCatching {
        Instant.parse(entry.startedAtUtc)
            .atZone(zoneId)
            .format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
    }.getOrElse {
        entry.startedAtUtc.ifBlank { entry.completedAtUtc }.replace("T", " ").removeSuffix("Z")
    }
}

private fun historyStartedInstant(summary: HistorySummary): Instant? {
    return runCatching { Instant.parse(summary.startedAtUtc) }.getOrNull()
        ?: runCatching { Instant.parse(summary.completedAtUtc) }.getOrNull()
}

internal fun historyCalendarWorkoutsForDate(
    workouts: List<HistorySummary>,
    date: LocalDate,
    zoneId: ZoneId = ZoneId.systemDefault(),
): List<HistorySummary> {
    return workouts.filter { workout -> historyStartedLocalDate(workout, zoneId) == date }
}

internal fun buildHistoryCalendarWeekPages(
    history: List<HistorySummary>,
    zoneId: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zoneId),
): List<HistoryCalendarWeekPage> {
    val workouts = history.mapNotNull { summary ->
        historyStartedLocalDate(summary, zoneId)?.let { date ->
            HistoryCalendarWorkoutSnapshot(summary = summary, date = date)
        }
    }
    val currentWeekStart = today.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.SUNDAY))
    val workoutsByWeek = workouts.groupBy { it.date.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.SUNDAY)) }
    val firstWeekStart = workoutsByWeek.keys.minOrNull() ?: currentWeekStart
    val lastWeekStart = maxOf(workoutsByWeek.keys.maxOrNull() ?: currentWeekStart, currentWeekStart)
    val pages = mutableListOf<HistoryCalendarWeekPage>()
    var cursor = firstWeekStart
    while (cursor <= lastWeekStart) {
        val weekWorkouts = workoutsByWeek[cursor].orEmpty().sortedByDescending { historyStartedInstant(it.summary) }
        val workoutCountsByDate = weekWorkouts.groupingBy(HistoryCalendarWorkoutSnapshot::date).eachCount()
        pages += HistoryCalendarWeekPage(
            weekStart = cursor,
            days = (0L..6L).map { offset ->
                val date = cursor.plusDays(offset)
                HistoryCalendarDay(date = date, workoutCount = workoutCountsByDate[date] ?: 0)
            },
            workouts = weekWorkouts.map(HistoryCalendarWorkoutSnapshot::summary),
            totalVolume = weekWorkouts.sumOf { it.summary.totalVolume },
        )
        cursor = cursor.plusWeeks(1)
    }
    return pages
}

internal fun buildHistoryCalendarMonthPages(
    history: List<HistorySummary>,
    zoneId: ZoneId = ZoneId.systemDefault(),
    today: LocalDate = LocalDate.now(zoneId),
): List<HistoryCalendarMonthPage> {
    val workouts = history.mapNotNull { summary ->
        historyStartedLocalDate(summary, zoneId)?.let { date ->
            HistoryCalendarWorkoutSnapshot(summary = summary, date = date)
        }
    }
    val currentMonth = YearMonth.from(today)
    val workoutsByMonth = workouts.groupBy { YearMonth.from(it.date) }
    val firstMonth = workoutsByMonth.keys.minOrNull() ?: currentMonth
    val lastMonth = maxOf(workoutsByMonth.keys.maxOrNull() ?: currentMonth, currentMonth)
    val pages = mutableListOf<HistoryCalendarMonthPage>()
    var cursor = firstMonth
    while (cursor <= lastMonth) {
        val monthWorkouts = workoutsByMonth[cursor].orEmpty().sortedByDescending { historyStartedInstant(it.summary) }
        val workoutCountsByDate = monthWorkouts.groupingBy(HistoryCalendarWorkoutSnapshot::date).eachCount()
        val monthStart = cursor.atDay(1)
        val gridStart = monthStart.with(TemporalAdjusters.previousOrSame(java.time.DayOfWeek.SUNDAY))
        val gridEnd = cursor.atEndOfMonth().with(TemporalAdjusters.nextOrSame(java.time.DayOfWeek.SATURDAY))
        val cells = mutableListOf<HistoryCalendarMonthCell>()
        var dayCursor = gridStart
        while (!dayCursor.isAfter(gridEnd)) {
            cells += HistoryCalendarMonthCell(
                date = dayCursor,
                workoutCount = workoutCountsByDate[dayCursor] ?: 0,
                isInMonth = YearMonth.from(dayCursor) == cursor,
            )
            dayCursor = dayCursor.plusDays(1)
        }
        pages += HistoryCalendarMonthPage(
            month = cursor,
            weeks = cells.chunked(7),
            workouts = monthWorkouts.map(HistoryCalendarWorkoutSnapshot::summary),
            totalVolume = monthWorkouts.sumOf { it.summary.totalVolume },
        )
        cursor = cursor.plusMonths(1)
    }
    return pages
}

private fun formatHistoryCalendarWeekTitle(weekStart: LocalDate): String {
    val weekEnd = weekStart.plusDays(6)
    val sameMonth = weekStart.month == weekEnd.month && weekStart.year == weekEnd.year
    return if (sameMonth) {
        "${weekStart.format(DateTimeFormatter.ofPattern("MMM d"))}-${weekEnd.dayOfMonth}"
    } else {
        "${weekStart.format(DateTimeFormatter.ofPattern("MMM d"))} - ${weekEnd.format(DateTimeFormatter.ofPattern("MMM d"))}"
    }
}

private fun formatHistoryCalendarMonthTitle(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern("MMMM yyyy"))

private fun historyCalendarPeriodDetail(
    workoutCount: Int,
    activeDayCount: Int,
    periodLabel: String,
): String {
    val workoutLabel = "$workoutCount workout${if (workoutCount == 1) "" else "s"}"
    val dayLabel = "$activeDayCount active day${if (activeDayCount == 1) "" else "s"}"
    return "$workoutLabel • $dayLabel • $periodLabel"
}

private fun calculateCurrentStreak(
    workoutsByWeek: Map<LocalDate, Int>,
    weeklyGoal: Int,
    currentWeekStart: LocalDate,
): Int {
    var cursor = currentWeekStart
    var streak = 0
    while ((workoutsByWeek[cursor] ?: 0) >= weeklyGoal) {
        streak += 1
        cursor = cursor.minusWeeks(1)
    }
    return streak
}

private fun calculateLongestStreak(workoutsByWeek: Map<LocalDate, Int>, weeklyGoal: Int): Int {
    val qualifyingWeeks = workoutsByWeek.filterValues { it >= weeklyGoal }.keys.sorted()
    if (qualifyingWeeks.isEmpty()) return 0
    var best = 1
    var current = 1
    for (index in 1 until qualifyingWeeks.size) {
        current = if (qualifyingWeeks[index - 1].plusWeeks(1) == qualifyingWeeks[index]) current + 1 else 1
        best = maxOf(best, current)
    }
    return best
}

private fun nextMilestone(current: Int, thresholds: List<Int>): Int =
    thresholds.firstOrNull { current < it } ?: thresholds.last()

private fun formatMilestoneValue(value: Int, unit: String): String {
    return when (unit) {
        "lb" -> "${formatCompactNumber(value.toDouble())} lb"
        "workouts" -> "${formatCompactNumber(value.toDouble())} workout${if (value == 1) "" else "s"}"
        "min" -> "${formatCompactNumber(value.toDouble())} min"
        else -> "${formatCompactNumber(value.toDouble())} $unit"
    }
}

private fun formatMilestoneProgressLabel(current: Int, target: Int, unit: String): String {
    val currentText = formatCompactNumberForMilestone(current)
    val targetText = formatCompactNumberForMilestone(target)
    return when (unit) {
        "lb" -> "$currentText / $targetText lb"
        "workouts" -> "$currentText / $targetText workouts"
        "min" -> "$currentText / $targetText min"
        else -> "$currentText / $targetText $unit"
    }
}

private fun formatCompactNumberForMilestone(value: Int): String {
    return when {
        value >= 1_000_000 && value % 1_000_000 == 0 -> "${value / 1_000_000}M"
        value >= 1_000_000 -> String.format(Locale.ROOT, "%.1fM", value / 1_000_000.0)
        value >= 1_000 && value % 1_000 == 0 -> "${value / 1_000}k"
        value >= 1_000 -> String.format(Locale.ROOT, "%.1fk", value / 1_000.0)
        else -> value.toString()
    }
}

@Composable
private fun HistoryDateSeparator(label: String) {
    Text(
        text = label,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
    )
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun HistoryEntryCard(
    entry: HistorySummary,
    onOpen: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
    embedded: Boolean = false,
    statItems: List<Triple<String, String, String>>? = null,
) {
    var expanded by remember { mutableStateOf(false) }

    @Composable
    fun HistoryEntryContent(modifier: Modifier) {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        formatHistoryEntryTime(entry),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    IconButton(onClick = { expanded = true }) {
                        Text(
                            "⋮",
                            modifier = Modifier.semantics { contentDescription = "History entry actions" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(
                            text = { Text("View") },
                            onClick = {
                                expanded = false
                                onOpen()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            onClick = {
                                expanded = false
                                onShare()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Delete") },
                            onClick = {
                                expanded = false
                                onDelete()
                            },
                        )
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MiniTag("${entry.exerciseCount} exercises", accent = MaterialTheme.colorScheme.primaryContainer)
                entry.strengthScore?.let { score ->
                    MiniTag("Strength ${formatCompactNumber(score.toDouble())}", accent = MaterialTheme.colorScheme.tertiaryContainer)
                }
            }
            StatRail(
                items = statItems ?: listOf(
                    Triple("Time", formatMinutes(entry.durationSeconds), ""),
                    Triple("Volume", formatVolume(entry.totalVolume), ""),
                    Triple("Moves", entry.exerciseNames.distinct().size.toString(), "logged"),
                ),
            )
            Text(
                entry.exerciseNames.joinToString(limit = 4),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (embedded) {
        HistoryEntryContent(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(vertical = 12.dp),
        )
    } else {
        FeatureCard(
            modifier = Modifier.clickable(onClick = onOpen),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            HistoryEntryContent(modifier = Modifier.padding(16.dp))
        }
    }
}

@Composable
private fun ProfileScreen(
    state: AppUiState,
    viewModel: ToastLiftViewModel,
    features: AppFeatureConfig,
    onImportPersonalData: () -> Unit,
    debugSurfaceOverride: String? = null,
) {
    val context = LocalContext.current
    var showDeveloperSettingsScreen by remember { mutableStateOf(false) }

    if (showDeveloperSettingsScreen) {
        BackHandler { showDeveloperSettingsScreen = false }
        DeveloperSettingsScreen(
            templates = viewModel.exerciseTemplates,
            features = features,
            defaultFeatures = viewModel.defaultFeatureConfig,
            overrides = viewModel.featureFlagOverrides,
            onToggleFlag = viewModel::setFeatureFlagOverride,
            onResetAll = viewModel::resetFeatureFlagOverrides,
            onBack = { showDeveloperSettingsScreen = false },
        )
        return
    }

    ProfileEditor(
        title = "Profile",
        subtitle = "Settings are grouped into compact cards. Equipment configuration lives in bottom sheets.",
        themePreference = state.themePreference,
        draft = state.onboardingDraft,
        smartPickerTargetOptions = state.smartPickerTargetOptions,
        splitPrograms = state.splitPrograms,
        locationModes = state.locationModes,
        equipmentOptions = state.equipmentOptions,
        equipmentByLocation = state.equipmentByLocation,
        onThemePreferenceChange = viewModel::setThemePreference,
        onDraftChange = viewModel::updateOnboardingDraft,
        onToggleEquipment = viewModel::toggleEquipment,
        onSave = viewModel::saveProfile,
        saveLabel = "Save changes",
        profile = state.profile,
        onSetActiveLocation = viewModel::setActiveLocationMode,
        onSetGymMachineCableBiasEnabled = viewModel::setGymMachineCableBiasEnabled,
        onSetHistoryWorkoutAbFlagsVisible = viewModel::setHistoryWorkoutAbFlagsVisible,
        onSetDevPickNextExerciseEnabled = viewModel::setDevPickNextExerciseEnabled,
        onSetDevFruitExerciseIconsEnabled = viewModel::setDevFruitExerciseIconsEnabled,
        onSetDevExerciseDetailPersonalNoteVisible = viewModel::setDevExerciseDetailPersonalNoteVisible,
        onSetDevExerciseDetailLearnedPreferenceVisible = viewModel::setDevExerciseDetailLearnedPreferenceVisible,
        onSetDevRestTimerSoundDisabled = viewModel::setDevRestTimerSoundDisabled,
        onSetDevSessionSetSwipeCompleteEnabled = viewModel::setDevSessionSetSwipeCompleteEnabled,
        onSetDevInSessionBountiesEnabled = viewModel::setDevInSessionBountiesEnabled,
        onSetCustomExerciseAiModelId = viewModel::setCustomExerciseAiModelId.takeIf {
            resolveProfileFeatureVisibility(features).aiSettings
        },
        onSetTrainingFreshnessThresholdDays = viewModel::setTrainingFreshnessThresholdDays,
        onSetTrainingFreshnessMinimumBucketExercises = viewModel::setTrainingFreshnessMinimumBucketExercises,
        onOpenRestTimerSoundSettings = { openRestTimerSoundSettings(context) },
        onExportPersonalData = viewModel::preparePersonalDataExport.takeIf {
            resolveProfileFeatureVisibility(features).dataControls
        },
        onImportPersonalData = onImportPersonalData.takeIf {
            resolveProfileFeatureVisibility(features).dataControls
        },
        onDeletePersonalData = viewModel::deleteAllPersonalData.takeIf {
            resolveProfileFeatureVisibility(features).dataControls
        },
        onOpenPrivacyPolicy = {
            openExternalUrl(context, "https://www.toastlabs.dev/toastlift/privacy/")
        },
        onOpenDeveloperSettings = { showDeveloperSettingsScreen = true },
        activeFeatureOverrideCount = viewModel.featureFlagOverrides.size,
        showAppearanceSettings = true,
        showProgramSettings = resolveProfileFeatureVisibility(features).programSettings,
        showSmartPickerTarget = resolveProfileFeatureVisibility(features).smartPickerTarget,
        showDeveloperSettings = resolveProfileFeatureVisibility(features).developerSettings,
        debugSurfaceOverride = debugSurfaceOverride,
    )
}

@Composable
private fun DeveloperSettingsScreen(
    templates: ExerciseTemplateController,
    features: AppFeatureConfig,
    defaultFeatures: AppFeatureConfig,
    overrides: Map<FeatureFlagKey, Boolean>,
    onToggleFlag: (FeatureFlagKey, Boolean) -> Unit,
    onResetAll: () -> Unit,
    onBack: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        HistoryDetailHeader(title = "Developer Settings", onBack = onBack)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 132.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (features.generate.exerciseTemplates && features.generate.adHocGenerator) {
                item(key = "template-preference") {
                    LaunchedEffect(templates) { templates.loadPreference() }
                    CompactSectionCard(
                        title = "Default exercise selection",
                        subtitle = "Use the default for this workout and location when available. Otherwise generate a workout.",
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Prefer Templates", Modifier.weight(1f))
                            Switch(checked = templates.prefer, onCheckedChange = templates::changePreference)
                        }
                    }
                }
            }
            item(key = "dev-flags-summary") {
                CompactSectionCard(
                    title = "Feature Flags",
                    subtitle = "Base config: ${defaultFeatures.releaseName} • ${overrides.size} modified",
                ) {
                    Text(
                        "All flags default to this build's settings. Toggle any feature to test it live across the app without code changes.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onResetAll,
                        enabled = overrides.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Reset All to Defaults")
                    }
                }
            }
            FeatureFlagSection.entries.forEach { section ->
                val sectionFlags = FeatureFlagKey.entries.filter { it.section == section }
                item(key = "dev-flags-section-${section.name}") {
                    CompactSectionCard(
                        title = section.title,
                        subtitle = section.subtitle,
                    ) {
                        sectionFlags.forEach { flag ->
                            val currentValue = flag.read(features)
                            val defaultValue = flag.read(defaultFeatures)
                            val isModified = overrides.containsKey(flag)
                            val defaultTag = if (defaultValue) "Default: On" else "Default: Off"
                            val statusTag = if (isModified) "$defaultTag • Modified" else defaultTag
                            SettingsSwitchRow(
                                label = flag.label,
                                checked = currentValue,
                                onCheckedChange = { enabled -> onToggleFlag(flag, enabled) },
                                supportingText = "${flag.description} ($statusTag)",
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun openRestTimerSoundSettings(context: Context) {
    val channelIntent = Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        .putExtra(Settings.EXTRA_CHANNEL_ID, RestTimerNotificationContract.CHANNEL_ID)
    val fallbackIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
    try {
        context.startActivity(channelIntent)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(fallbackIntent)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileEditor(
    title: String,
    subtitle: String,
    themePreference: ThemePreference = ThemePreference.Dark,
    draft: OnboardingDraft,
    smartPickerTargetOptions: List<SmartPickerMuscleTargetOption>,
    splitPrograms: List<TrainingSplitProgram>,
    locationModes: List<LocationMode>,
    equipmentOptions: List<String>,
    equipmentByLocation: Map<Long, Set<String>>,
    onThemePreferenceChange: (ThemePreference) -> Unit = {},
    onDraftChange: ((OnboardingDraft) -> OnboardingDraft) -> Unit,
    onToggleEquipment: (Long, String) -> Unit,
    onSave: () -> Unit,
    saveLabel: String,
    profile: UserProfile? = null,
    onSetActiveLocation: ((Long) -> Unit)? = null,
    onSetGymMachineCableBiasEnabled: ((Boolean) -> Unit)? = null,
    onSetHistoryWorkoutAbFlagsVisible: ((Boolean) -> Unit)? = null,
    onSetDevPickNextExerciseEnabled: ((Boolean) -> Unit)? = null,
    onSetDevFruitExerciseIconsEnabled: ((Boolean) -> Unit)? = null,
    onSetDevExerciseDetailPersonalNoteVisible: ((Boolean) -> Unit)? = null,
    onSetDevExerciseDetailLearnedPreferenceVisible: ((Boolean) -> Unit)? = null,
    onSetDevRestTimerSoundDisabled: ((Boolean) -> Unit)? = null,
    onSetDevSessionSetSwipeCompleteEnabled: ((Boolean) -> Unit)? = null,
    onSetDevInSessionBountiesEnabled: ((Boolean) -> Unit)? = null,
    onSetCustomExerciseAiModelId: ((String) -> Unit)? = null,
    onSetTrainingFreshnessThresholdDays: ((Int) -> Unit)? = null,
    onSetTrainingFreshnessMinimumBucketExercises: ((Int) -> Unit)? = null,
    onOpenRestTimerSoundSettings: (() -> Unit)? = null,
    onExportPersonalData: (() -> Unit)? = null,
    onImportPersonalData: (() -> Unit)? = null,
    onDeletePersonalData: (() -> Unit)? = null,
    onOpenPrivacyPolicy: (() -> Unit)? = null,
    onOpenDeveloperSettings: (() -> Unit)? = null,
    activeFeatureOverrideCount: Int = 0,
    showAppearanceSettings: Boolean = false,
    showProgramSettings: Boolean = true,
    showSmartPickerTarget: Boolean = true,
    showDeveloperSettings: Boolean = true,
    debugSurfaceOverride: String? = null,
) {
    var equipmentSheetMode by remember { mutableStateOf<LocationMode?>(null) }
    var showDeleteSheet by remember { mutableStateOf(false) }
    var showImportConfirmation by remember { mutableStateOf(false) }

    LaunchedEffect(debugSurfaceOverride, locationModes) {
        val requestedModeName = debugSurfaceOverride.debugEquipmentSheetModeNameOrNull() ?: return@LaunchedEffect
        equipmentSheetMode = locationModes.firstOrNull { mode ->
            mode.name.equals(requestedModeName, ignoreCase = true) ||
                mode.displayName.equals(requestedModeName, ignoreCase = true)
        }
    }
    LaunchedEffect(debugSurfaceOverride, onDeletePersonalData) {
        if (debugSurfaceOverride.isDebugDeleteDataSurface() && onDeletePersonalData != null) {
            showDeleteSheet = true
        }
    }
    val splitName = splitPrograms.firstOrNull { it.id == draft.splitProgramId }?.name ?: ""
    val activeLocationMode = profile?.let { activeProfile ->
        locationModes.firstOrNull { it.id == activeProfile.activeLocationModeId }
    }
    val activeLocationLabel = activeLocationMode?.displayName.orEmpty()
    val activeLocationEquipmentCount = activeLocationMode?.let { mode ->
        equipmentByLocation[mode.id]?.size ?: 0
    } ?: 0
    val durationPresets = listOf(30, 45, 60, 75)
    var durationInput by rememberSaveable(draft.durationMinutes) {
        mutableStateOf(draft.durationMinutes.toString())
    }
    val durationValidationMessage = workoutDurationValidationMessage(durationInput)
    val filteredSmartPickerTargetOptions = remember(draft.smartPickerBodyFilter, smartPickerTargetOptions) {
        smartPickerTargetOptions.filter { it.matches(draft.smartPickerBodyFilter) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        if (profile != null && onSetActiveLocation != null) {
            CompactSectionCard(
                title = "Home or Gym",
                subtitle = if (activeLocationLabel.isNotBlank()) {
                    "Active mode: $activeLocationLabel"
                } else {
                    "Choose the equipment context to use right now"
                },
            ) {
                Text("Active setup", fontWeight = FontWeight.SemiBold)
                ChoiceChipRow(
                    values = locationModes.map { it.displayName },
                    selected = activeLocationLabel,
                    onSelect = { selected ->
                        locationModes.firstOrNull { it.displayName == selected }?.let { onSetActiveLocation(it.id) }
                    },
                )
                if (activeLocationLabel.isNotBlank()) {
                    Text(
                        "$activeLocationLabel currently has $activeLocationEquipmentCount enabled tool${if (activeLocationEquipmentCount == 1) "" else "s"}. Equipment details stay available below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        RichHeroCard(
            eyebrow = "Profile",
            title = title,
            subtitle = subtitle,
        ) {
            StatRail(
                items = buildList {
                    if (showProgramSettings) {
                        add(Triple("Split", compactSplitLabel(splitName), "program"))
                    }
                    addAll(listOf(
                    Triple("Duration", draft.durationMinutes.toString(), "min"),
                    Triple("Freq", draft.weeklyFrequency.toString(), "days"),
                    ))
                },
            )
        }

        CompactSectionCard(title = "Training defaults", subtitle = "${draft.goal} • ${draft.experience} • ${draft.durationMinutes} min") {
            Text("Goal", fontWeight = FontWeight.SemiBold)
            ChoiceChipRow(
                values = listOf("General Fitness", "Strength", "Hypertrophy", "Conditioning", "Fat Loss"),
                selected = draft.goal,
                onSelect = { selected -> onDraftChange { it.copy(goal = selected) } },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text("Experience", fontWeight = FontWeight.SemiBold)
            ChoiceChipRow(
                values = listOf("Beginner", "Novice", "Intermediate", "Advanced"),
                selected = draft.experience,
                onSelect = { selected -> onDraftChange { it.copy(experience = selected) } },
            )
        }

        if (showSmartPickerTarget) CompactSectionCard(
            title = "Pick Next Exercise target",
            subtitle = draft.smartPickerTargetMuscle?.let { target ->
                "Current target: $target. The helper will front matching untouched exercises first."
            } ?: "Optional. Save a muscle target to make the workout helper prioritize it before fatigue builds.",
        ) {
            Text("Body filter", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SmartPickerMuscleBodyFilter.entries.forEach { filter ->
                    ToastLiftFilterChip(
                        selected = draft.smartPickerBodyFilter == filter,
                        onClick = { onDraftChange { it.copy(smartPickerBodyFilter = filter) } },
                        label = { Text(filter.label()) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text("Muscle target", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ToastLiftFilterChip(
                    selected = draft.smartPickerTargetMuscle == null,
                    onClick = { onDraftChange { it.copy(smartPickerTargetMuscle = null) } },
                    label = { Text("None") },
                )
                filteredSmartPickerTargetOptions.forEach { option ->
                    ToastLiftFilterChip(
                        selected = draft.smartPickerTargetMuscle == option.name,
                        onClick = { onDraftChange { it.copy(smartPickerTargetMuscle = option.name) } },
                        label = { Text(option.name) },
                    )
                }
            }
            if (filteredSmartPickerTargetOptions.isEmpty()) {
                Text(
                    "No muscles were found for this filter in the current catalog.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    "Uses the detailed exercise-muscle mapping already in the catalog. More specific targets get more precise ranking.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        CompactSectionCard(title = "Schedule", subtitle = "${draft.weeklyFrequency} days per week") {
            Text("Duration", fontWeight = FontWeight.SemiBold)
            ChoiceChipRow(
                values = durationPresets.map(Int::toString),
                selected = durationPresets.firstOrNull { it == draft.durationMinutes }?.toString().orEmpty(),
                onSelect = { selected ->
                    val minutes = selected.toInt()
                    durationInput = minutes.toString()
                    onDraftChange { it.copy(durationMinutes = minutes) }
                },
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = durationInput,
                onValueChange = { updated ->
                    val sanitized = updated.filter(Char::isDigit)
                    durationInput = sanitized
                    val minutes = sanitized.toIntOrNull()
                    if (minutes != null && isValidWorkoutDurationMinutes(minutes)) {
                        onDraftChange { it.copy(durationMinutes = minutes) }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Session minutes") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                singleLine = true,
                suffix = { Text("min") },
                isError = durationValidationMessage != null,
                supportingText = {
                    Text(
                        durationValidationMessage
                            ?: "Choose a preset or enter any duration from $MIN_WORKOUT_DURATION_MINUTES to $MAX_WORKOUT_DURATION_MINUTES minutes.",
                    )
                },
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text("Weekly frequency", fontWeight = FontWeight.SemiBold)
            ChoiceChipRow(
                values = weeklyFrequencyOptionValues,
                selected = draft.weeklyFrequency.toString(),
                onSelect = { selected -> onDraftChange { it.copy(weeklyFrequency = selected.toInt()) } },
            )
        }

        if (showProgramSettings) CompactSectionCard(title = "Split program", subtitle = splitPrograms.firstOrNull { it.id == draft.splitProgramId }?.name ?: "") {
            ChoiceChipRow(
                values = splitPrograms.map { it.name },
                selected = splitPrograms.firstOrNull { it.id == draft.splitProgramId }?.name ?: "",
                onSelect = { selected ->
                    splitPrograms.firstOrNull { it.name == selected }?.let { split ->
                        onDraftChange { it.copy(splitProgramId = split.id) }
                    }
                },
            )
        }

        if (showAppearanceSettings) {
            CompactSectionCard(
                title = "Appearance",
                subtitle = "Dark stays the default until you pick Light or follow the device setting.",
            ) {
                Text("Theme", fontWeight = FontWeight.SemiBold)
                ChoiceChipRow(
                    values = ThemePreference.entries.map { it.label() },
                    selected = themePreference.label(),
                    onSelect = { selected ->
                        ThemePreference.entries.firstOrNull { it.label() == selected }?.let(onThemePreferenceChange)
                    },
                )
            }
        }

        CompactSectionCard(title = "Equipment", subtitle = "Fine-tune enabled tools for Home and Gym in sheets") {
            locationModes.forEach { mode ->
                CompactRow(
                    title = mode.displayName,
                    subtitle = "${equipmentByLocation[mode.id]?.size ?: 0} enabled tools",
                    actionLabel = "Configure",
                    onAction = { equipmentSheetMode = mode },
                )
            }
        }

        if (
            showDeveloperSettings &&
            profile != null && (
                onSetGymMachineCableBiasEnabled != null ||
                onSetHistoryWorkoutAbFlagsVisible != null ||
                    onSetDevPickNextExerciseEnabled != null ||
                    onSetDevFruitExerciseIconsEnabled != null ||
                    onSetDevExerciseDetailPersonalNoteVisible != null ||
                    onSetDevExerciseDetailLearnedPreferenceVisible != null ||
                    onSetDevRestTimerSoundDisabled != null ||
                    onSetDevSessionSetSwipeCompleteEnabled != null ||
                    onSetDevInSessionBountiesEnabled != null ||
                    onSetCustomExerciseAiModelId != null ||
                    onSetTrainingFreshnessThresholdDays != null ||
                    onSetTrainingFreshnessMinimumBucketExercises != null ||
                    onOpenRestTimerSoundSettings != null
            )
        ) {
            CompactSectionCard(
                title = "Dev",
                subtitle = "Debug generator preference behavior and history experiment visibility.",
            ) {
                onSetGymMachineCableBiasEnabled?.let { onToggle ->
                    SettingsSwitchRow(
                        label = "Bias toward machine and cable in gym mode",
                        supportingText = "Only applies when Gym is active and both Machine and Cable are enabled. The generator then targets roughly two-thirds of the workout from those categories.",
                        checked = profile.gymMachineCableBiasEnabled,
                        onCheckedChange = onToggle,
                    )
                }
                onSetHistoryWorkoutAbFlagsVisible?.let { onToggle ->
                    SettingsSwitchRow(
                        label = "Show History workout A/B flags",
                        supportingText = "Shows each completed workout's persisted Today completion feedback experiment snapshot in History detail. Export JSON always includes the snapshot.",
                        checked = profile.historyWorkoutAbFlagsVisible,
                        onCheckedChange = onToggle,
                    )
                }
                onSetCustomExerciseAiModelId?.let { onSelect ->
                    val selectedModel = customExerciseAiModelOptionForId(profile.customExerciseAiModelId)
                    SettingsDropdownRow(
                        label = "Custom exercise AI model",
                        selected = selectedModel,
                        options = customExerciseAiModelOptions,
                        supportingText = selectedModel.supportingText,
                        onSelect = { option -> onSelect(option.id) },
                    )
                }
                onSetDevPickNextExerciseEnabled?.let { onToggle ->
                    SettingsSwitchRow(
                        label = "Show Pick Next Exercise helper",
                        supportingText = "Adds a prominent workout button that prioritizes untouched exercises matching your saved muscle target, then falls back when today's plan does not cover it.",
                        checked = profile.devPickNextExerciseEnabled,
                        onCheckedChange = onToggle,
                    )
                }
                onSetDevFruitExerciseIconsEnabled?.let { onToggle ->
                    SettingsSwitchRow(
                        label = "Use fruit workout badges",
                        supportingText = "Swaps the active workout exercise list from equipment initials to memorized fruit icons while the workout is in progress.",
                        checked = profile.devFruitExerciseIconsEnabled,
                        onCheckedChange = onToggle,
                    )
                }
                onSetDevExerciseDetailPersonalNoteVisible?.let { onToggle ->
                    SettingsSwitchRow(
                        label = "Show detail Personal Note card",
                        supportingText = "Controls the Personal note card on the shared exercise detail sheet used across the app.",
                        checked = profile.devExerciseDetailPersonalNoteVisible,
                        onCheckedChange = onToggle,
                    )
                }
                onSetDevExerciseDetailLearnedPreferenceVisible?.let { onToggle ->
                    SettingsSwitchRow(
                        label = "Show detail Learned Preference card",
                        supportingText = "Controls the Learned preference card on the shared exercise detail sheet used across the app.",
                        checked = profile.devExerciseDetailLearnedPreferenceVisible,
                        onCheckedChange = onToggle,
                    )
                }
                onSetDevRestTimerSoundDisabled?.let { onToggle ->
                    SettingsSwitchRow(
                        label = "Disable rest timer sound",
                        supportingText = "Keeps automatic rest timers visible but suppresses the completion beeps entirely.",
                        checked = profile.devRestTimerSoundDisabled,
                        onCheckedChange = onToggle,
                    )
                }
                onSetDevSessionSetSwipeCompleteEnabled?.let { onToggle ->
                    SettingsSwitchRow(
                        label = "Swipe right to complete sets",
                        supportingText = "Lets active workout set rows complete or undo a set when swiped right. Turn this off if it feels too easy to trigger.",
                        checked = profile.devSessionSetSwipeCompleteEnabled,
                        onCheckedChange = onToggle,
                    )
                }
                onSetDevInSessionBountiesEnabled?.let { onToggle ->
                    SettingsSwitchRow(
                        label = "Enable in-session bounty cards",
                        supportingText = "Shows optional set-to-set bounty challenges and collectible card reveals during workouts. Turning this off removes live bounty cards, reveal overlays, and the History card binder without deleting earned cards.",
                        checked = profile.devInSessionBountiesEnabled,
                        onCheckedChange = onToggle,
                    )
                }
                onSetTrainingFreshnessThresholdDays?.let { onChange ->
                    Text("Training freshness target", fontWeight = FontWeight.SemiBold)
                    ChoiceChipRow(
                        values = (2..7).map { it.toString() },
                        selected = profile.trainingFreshnessThresholdDays.toString(),
                        onSelect = { selected -> onChange(selected.toInt()) },
                    )
                    Text(
                        "Used by the Today Training Freshness card. Default is 3 days; this is a cadence target, not a muscle-loss timer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                onSetTrainingFreshnessMinimumBucketExercises?.let { onChange ->
                    Text("Freshness bucket minimum", fontWeight = FontWeight.SemiBold)
                    ChoiceChipRow(
                        values = (MIN_TRAINING_FRESHNESS_BUCKET_EXERCISES..MAX_TRAINING_FRESHNESS_BUCKET_EXERCISES).map { it.toString() },
                        selected = profile.trainingFreshnessMinimumBucketExercises.toString(),
                        onSelect = { selected -> onChange(selected.toInt()) },
                    )
                    Text(
                        "Upper/lower freshness only refreshes after this many distinct completed exercises. Individual muscle freshness still uses logged stimulus.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                onOpenRestTimerSoundSettings?.let { openSettings ->
                    CompactRow(
                        title = "Rest timer sound",
                        subtitle = "Change the default completion sound in Android notification settings.",
                        actionLabel = "Open",
                        onAction = openSettings,
                    )
                }
            }
        }

        if (dev.toastlabs.toastlift.BuildConfig.BUILD_TYPE == "zstore") {
            val profileContext = LocalContext.current
            val profileCredentials = remember(profileContext) {
                dev.toastlabs.toastlift.data.GeminiSearchCredentials(profileContext)
            }
            var showProfileKeyDialog by remember { mutableStateOf(false) }
            var profileKeySuffix by remember(profileCredentials) {
                mutableStateOf(profileCredentials.maskedSuffix())
            }
            CompactSectionCard(
                title = "Gemini AI Key",
                subtitle = if (profileKeySuffix != null) {
                    "Saved on this device ($profileKeySuffix) and kept across app updates"
                } else {
                    "Set once for AI search, custom exercises, and exercise descriptions"
                },
            ) {
                OutlinedButton(
                    onClick = { showProfileKeyDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (profileKeySuffix != null) "Change or remove Gemini key" else "Set Gemini API key")
                }
            }
            if (showProfileKeyDialog) {
                GeminiApiKeyDialog(
                    credentials = profileCredentials,
                    description = "Used for Gemini AI search, custom exercise generation, and exercise descriptions. Your key is stored privately on this device and kept across app updates.",
                    confirmLabel = "Save",
                    onDismiss = { showProfileKeyDialog = false },
                    onSaved = {
                        profileKeySuffix = profileCredentials.maskedSuffix()
                        showProfileKeyDialog = false
                    },
                    onCleared = {
                        profileKeySuffix = profileCredentials.maskedSuffix()
                        showProfileKeyDialog = false
                    },
                )
            }
        }

        if (onExportPersonalData != null || onImportPersonalData != null || onDeletePersonalData != null || onOpenPrivacyPolicy != null) {
            CompactSectionCard(
                title = "Privacy",
                subtitle = "Export or delete personal data stored on this device",
            ) {
                Text(
                    "Export your personal data as JSON in a structured, machine-readable format before deleting it or moving it elsewhere.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (dev.toastlabs.toastlift.BuildConfig.SOURCE_REVISION.isNotBlank()) {
                    Text(
                        "ToastLift ${dev.toastlabs.toastlift.BuildConfig.VERSION_NAME} · ${dev.toastlabs.toastlift.BuildConfig.SOURCE_REVISION}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                onOpenPrivacyPolicy?.let { openPrivacyPolicy ->
                    OutlinedButton(
                        onClick = openPrivacyPolicy,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Read Privacy Policy")
                    }
                }
                onExportPersonalData?.let { exportPersonalData ->
                    Button(
                        onClick = exportPersonalData,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Export My Data (JSON)")
                    }
                }
                onImportPersonalData?.let { importPersonalData ->
                    OutlinedButton(
                        onClick = {
                            if (profile == null) importPersonalData() else showImportConfirmation = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (profile == null) "Import Previous Export" else "Replace Data from Export")
                    }
                    Text(
                        if (profile == null) {
                            "Already have ToastLift data? Import its JSON export to finish setup without choosing any options."
                        } else {
                            "This replaces the personal data currently stored in this app with the selected ToastLift export."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (onDeletePersonalData != null) {
                    OutlinedButton(
                        onClick = { showDeleteSheet = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Delete My Data", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        Button(
            onClick = onSave,
            modifier = Modifier.fillMaxWidth(),
            enabled = durationValidationMessage == null,
        ) {
            Text(saveLabel)
        }

        if (onOpenDeveloperSettings != null) {
            CompactSectionCard(
                title = "Developer Settings",
                subtitle = if (activeFeatureOverrideCount > 0) {
                    "$activeFeatureOverrideCount feature flag override${if (activeFeatureOverrideCount == 1) "" else "s"} active"
                } else {
                    "Toggle feature flags locally to test capabilities before enabling them in production."
                },
            ) {
                OutlinedButton(
                    onClick = onOpenDeveloperSettings,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Developer Settings")
                }
            }
        }
    }

    equipmentSheetMode?.let { mode ->
        EquipmentSheet(
            mode = mode,
            equipmentOptions = equipmentOptions,
            selectedEquipment = equipmentByLocation[mode.id].orEmpty(),
            onDismiss = { equipmentSheetMode = null },
            onToggleEquipment = { equipment -> onToggleEquipment(mode.id, equipment) },
        )
    }

    if (showDeleteSheet && onDeletePersonalData != null) {
        DeleteDataSheet(
            onDismiss = { showDeleteSheet = false },
            onConfirm = {
                showDeleteSheet = false
                onDeletePersonalData()
            },
        )
    }
    if (showImportConfirmation && onImportPersonalData != null) {
        ImportDataSheet(
            onDismiss = { showImportConfirmation = false },
            onConfirm = {
                showImportConfirmation = false
                onImportPersonalData()
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChoiceChipRow(values: List<String>, selected: String, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { value ->
            ToastLiftFilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                label = { Text(value) },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseListCard(
    exercise: ExerciseSummary,
    sparkline: ExerciseMicroSparkline? = null,
    onDetails: () -> Unit,
    onAdd: () -> Unit,
    onExploreFamily: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenExerciseHistory: () -> Unit,
    onOpenExerciseVideos: () -> Unit,
    onAddToExistingTemplate: () -> Unit,
    onCreateTemplateFromExercise: () -> Unit,
    showBuilderAction: Boolean = true,
    showTemplateActions: Boolean = true,
    showFavoriteAction: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    FeatureCard(modifier = Modifier.clickable(onClick = onDetails)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    LeadingBadge(
                        label = equipmentBadgeLabel(exercise.equipment),
                        accent = accentForKey(exercise.equipment),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(exercise.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        ExerciseAttributeText(exercise = exercise)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniTag(exercise.difficulty)
                            MiniTag(exercise.mechanics ?: "Open chain")
                            if (showFavoriteAction && exercise.favorite) MiniTag("Favorite", accent = MaterialTheme.colorScheme.primaryContainer)
                            when (exercise.recommendationBias) {
                                RecommendationBias.MoreOften ->
                                    MiniTag("Preference up", accent = MaterialTheme.colorScheme.primaryContainer)
                                RecommendationBias.LessOften ->
                                    MiniTag("Preference down", accent = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f))
                                RecommendationBias.Neutral -> Unit
                            }
                        }
                    }
                }
                Box {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        sparkline?.let {
                            ExerciseMicroSparklineCanvas(sparkline = it)
                        }
                        RecommendationBiasIndicator(exercise.recommendationBias)
                        IconButton(onClick = { expanded = true }) {
                            Text(
                                "⋮",
                                modifier = Modifier.semantics { contentDescription = "Exercise actions" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        DropdownMenuItem(text = { Text("Details") }, onClick = { expanded = false; onDetails() })
                        if (LocalExerciseFamilyEnabled.current) {
                            DropdownMenuItem(text = { Text("Explore family") }, onClick = { expanded = false; onExploreFamily() })
                        }
                        if (showBuilderAction) {
                            DropdownMenuItem(text = { Text("Add to builder") }, onClick = { expanded = false; onAdd() })
                        }
                        if (showTemplateActions) {
                            DropdownMenuItem(text = { Text("Add to existing template") }, onClick = { expanded = false; onAddToExistingTemplate() })
                            DropdownMenuItem(text = { Text("Add to new template") }, onClick = { expanded = false; onCreateTemplateFromExercise() })
                        }
                        DropdownMenuItem(text = { Text("Exercise history") }, onClick = { expanded = false; onOpenExerciseHistory() })
                        DropdownMenuItem(text = { Text("Videos") }, onClick = { expanded = false; onOpenExerciseVideos() })
                        if (showFavoriteAction) {
                            DropdownMenuItem(
                                text = { Text(if (exercise.favorite) "Unfavorite" else "Favorite") },
                                onClick = { expanded = false; onToggleFavorite() },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun CompactSectionCard(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    menuItems: List<Pair<String, () -> Unit>> = emptyList(),
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    FeatureCard(modifier = modifier, accentKey = "$title $subtitle") {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    if (subtitle.isNotBlank()) {
                        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (menuItems.isNotEmpty()) {
                    Box {
                        IconButton(onClick = { expanded = true }) {
                            Text(
                                "⋮",
                                modifier = Modifier.semantics { contentDescription = "Section actions" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            menuItems.forEach { (label, action) ->
                                DropdownMenuItem(
                                    text = { Text(label) },
                                    onClick = {
                                        expanded = false
                                        action()
                                    },
                                )
                            }
                        }
                    }
                }
            }
            content()
        }
    }
}

@Composable
private fun CompactRow(
    title: String,
    subtitle: String,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LeadingBadge(label = title.take(2).uppercase())
            Column {
            Text(title, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            text = actionLabel,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onAction).padding(8.dp),
        )
    }
}

@Composable
private fun GeneratedWorkoutCard(
    workout: WorkoutPlan,
    recommendationBiasByExerciseId: Map<Long, RecommendationBias>,
    onSwapGenerated: (() -> Unit)?,
    onSaveGenerated: (() -> Unit)?,
    onStartGenerated: () -> Unit,
    onShowExerciseDetail: (Long) -> Unit,
    onAddExercise: (() -> Unit)?,
    onRemoveExercise: ((Long) -> Unit)?,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onOpenExerciseVideos: (Long, String) -> Unit,
) {
    val accent = accentForKey("${workout.title} ${workout.subtitle}")
    val canSwapWorkout = workout.origin == "generated" && workout.focusKey != null
    FeatureCard(
        containerColor = MaterialTheme.colorScheme.surface,
        accentKey = "${workout.title} ${workout.subtitle}",
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("My Plan", style = MaterialTheme.typography.labelLarge, color = accent.start, fontWeight = FontWeight.Bold)
                    Text(workout.title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        workout.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${workout.exercises.size} exercises • ${workout.estimatedMinutes} min",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canSwapWorkout && onSwapGenerated != null) {
                        OutlinedButton(onClick = onSwapGenerated) {
                            Text("Swap")
                        }
                    }
                    if (onSaveGenerated != null) {
                        OutlinedButton(onClick = onSaveGenerated) {
                            Text("Save")
                        }
                    }
                }
            }
            workout.decisionSummary.take(3).forEach { summary ->
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            workout.exercises.forEach { exercise ->
                val weightLabel = exercise.suggestedWeight?.let { " • ${decimalString(it)} suggested" }.orEmpty()
                val detail = listOfNotNull(
                    exercise.equipment,
                    exercise.overloadStrategy?.replace('_', ' ')?.lowercase()?.replaceFirstChar { it.uppercase() },
                ).joinToString(" • ")
                WorkoutExerciseHistoryRow(
                    title = exercise.name,
                    subtitle = "${exercise.sets} sets • ${exercise.repRange}$weightLabel",
                    detail = detail,
                    equipment = exercise.equipment,
                    recommendationBias = recommendationBiasByExerciseId[exercise.exerciseId] ?: RecommendationBias.Neutral,
                    onShowDetail = { onShowExerciseDetail(exercise.exerciseId) },
                    onRemove = onRemoveExercise?.let { remove -> { remove(exercise.exerciseId) } },
                    removeLabel = "Remove from My Plan",
                    onOpenExerciseHistory = { onOpenExerciseHistory(exercise.exerciseId, exercise.name) },
                    onOpenExerciseVideos = { onOpenExerciseVideos(exercise.exerciseId, exercise.name) },
                )
            }
            onAddExercise?.let { addExercise ->
                TextButtonLike(
                    text = "Add Exercise",
                    onClick = addExercise,
                )
            }
            Button(
                onClick = onStartGenerated,
                modifier = Modifier.fillMaxWidth(),
                enabled = workout.exercises.isNotEmpty(),
            ) {
                Text("Start Workout")
            }
        }
    }
}

private fun percentString(value: Double): String = "${(value * 100).roundToInt()}%"

private fun decimalString(value: Double): String = if (value % 1.0 == 0.0) {
    value.roundToInt().toString()
} else {
    "%.1f".format(value)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WorkoutSheet(
    title: String,
    subtitle: String,
    exercises: List<WorkoutExercise>,
    onDismiss: () -> Unit,
    primaryActionLabel: String,
    onPrimaryAction: () -> Unit,
) {
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            exercises.forEach { exercise ->
                FeatureCard(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f),
                    accentKey = exercise.name,
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(exercise.name, fontWeight = FontWeight.SemiBold)
                        Text("${exercise.sets} sets • ${exercise.repRange} reps • ${exercise.restSeconds}s rest")
                        Text(exercise.rationale, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Button(onClick = onPrimaryAction, modifier = Modifier.fillMaxWidth()) {
                Text(primaryActionLabel)
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwapWorkoutSheet(
    splitName: String,
    currentFocus: String?,
    onDismiss: () -> Unit,
    onSelectFocus: (String) -> Unit,
) {
    val options = swapOptionsForSplit(splitName)
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Swap Workout", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Within training split", color = MaterialTheme.colorScheme.onSurfaceVariant)
            options.forEach { (focusKey, label) ->
                val selected = focusKey == currentFocus
                FeatureCard(
                    modifier = Modifier.clickable(enabled = !selected) { onSelectFocus(focusKey) },
                    containerColor = if (selected) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f) else MaterialTheme.colorScheme.surface,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            LeadingBadge(label = label.take(2).uppercase())
                            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        Text(
                            if (selected) "●" else "○",
                            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleLarge,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualBuilderSheet(
    title: String,
    intensityCategory: ExerciseIntensityCategory = ExerciseIntensityCategory.STANDARD,
    isEditingTemplate: Boolean,
    items: List<WorkoutExercise>,
    recommendationBiasByExerciseId: Map<Long, RecommendationBias>,
    onDismiss: () -> Unit,
    protectBackGesture: Boolean = false,
    onTitleChange: ((String) -> Unit)? = null,
    onIntensityCategoryChange: ((ExerciseIntensityCategory) -> Unit)? = null,
    onRemoveExercise: (Long) -> Unit,
    onAddExercise: () -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onOpenExerciseVideos: (Long, String) -> Unit,
    onSaveTemplate: (() -> Unit)?,
    onStartWorkout: () -> Unit,
) {
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        ProtectWorkInProgressBackGesture(enabled = protectBackGesture)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Button(onClick = onAddExercise) {
                    Text("Add Exercise")
                }
            }
            onTitleChange?.let { updateTitle ->
                OutlinedTextField(
                    value = title,
                    onValueChange = updateTitle,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Workout name") },
                )
            }
            onIntensityCategoryChange?.let { updateIntensityCategory ->
                WorkoutIntensityCategorySelector(
                    label = "Workout intensity",
                    selected = intensityCategory,
                    onSelect = updateIntensityCategory,
                )
            }
            if (items.isEmpty()) {
                Text("No builder exercises yet.")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(items, key = { it.exerciseId }) { item ->
                        BuilderExerciseRow(
                            title = item.name,
                            subtitle = "${item.sets} sets • ${item.repRange} reps • ${item.equipment}",
                            equipment = item.equipment,
                            recommendationBias = recommendationBiasByExerciseId[item.exerciseId] ?: RecommendationBias.Neutral,
                            onRemove = { onRemoveExercise(item.exerciseId) },
                            onOpenExerciseHistory = { onOpenExerciseHistory(item.exerciseId, item.name) },
                            onOpenExerciseVideos = { onOpenExerciseVideos(item.exerciseId, item.name) },
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                if (onSaveTemplate != null) {
                    OutlinedButton(onClick = onSaveTemplate, modifier = Modifier.weight(1f)) {
                        Text(if (isEditingTemplate) "Update" else "Save")
                    }
                }
                Button(onClick = onStartWorkout, modifier = Modifier.weight(1f)) {
                    Text("Start")
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EquipmentSheet(
    mode: LocationMode,
    equipmentOptions: List<String>,
    selectedEquipment: Set<String>,
    onDismiss: () -> Unit,
    onToggleEquipment: (String) -> Unit,
) {
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("${mode.displayName} equipment", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            item {
                Text("${selectedEquipment.size} enabled items", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    equipmentSelectionOptions(equipmentOptions).forEach { equipment ->
                        ToastLiftFilterChip(
                            selected = selectedEquipment.contains(equipment),
                            onClick = { onToggleEquipment(equipment) },
                            label = { Text(equipment) },
                        )
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeleteDataSheet(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Delete my data", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "This permanently deletes your personal information stored in the app on this device, including workout history, templates, profile preferences, favorites, and equipment setup.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                "This action cannot be undone.",
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(onClick = onConfirm, modifier = Modifier.weight(1f)) {
                    Text("Delete")
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportDataSheet(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Replace data from an export?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Selecting an export replaces this app's current profile, workout history, custom exercises, templates, and preferences.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("Cancel") }
                Button(onClick = onConfirm, modifier = Modifier.weight(1f)) { Text("Choose export") }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SkippedExerciseFeedbackSheet(
    prompt: SkippedExerciseFeedbackPrompt,
    onDismiss: () -> Unit,
    onDislikeExercise: () -> Unit,
) {
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Skipped exercise", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "You skipped ${prompt.exerciseName}. If that exercise felt like friction, ToastLift can bias away from it next time.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Ignore")
                }
                Button(onClick = onDislikeExercise, modifier = Modifier.weight(1f)) {
                    Text("Don't like it")
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ActiveSessionAddExerciseModeScreen(
    onDismiss: () -> Unit,
    onPickManually: () -> Unit,
    onPickForMe: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close add exercise",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Add Exercise", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Choose a manual search or let the workout engine pick the next add-on.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        ActiveSessionAddExerciseModeCard(
            title = "Pick Manually",
            subtitle = "Use the existing library search, filters, favorites, and custom exercise flow.",
            actionLabel = "Open Manual Picker",
            accentKey = "manual add exercise",
            onClick = onPickManually,
        )
        ActiveSessionAddExerciseModeCard(
            title = "Pick for Me",
            subtitle = "Generate one exercise from the same workout logic used to build this session, then confirm it or reroll.",
            actionLabel = "Generate Exercise",
            accentKey = "generated add exercise",
            onClick = onPickForMe,
        )
    }
}

@Composable
private fun ActiveSessionAddExerciseModeCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    accentKey: String,
    onClick: () -> Unit,
) {
    FeatureCard(
        modifier = Modifier.clickable(onClick = onClick),
        accentKey = accentKey,
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
private fun GeneratedActiveSessionExerciseScreen(
    state: AppUiState,
    onDismiss: () -> Unit,
    onShowDetail: (Long) -> Unit,
    onAddExercise: () -> Unit,
    onPickAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val generatedState = state.activeSessionGeneratedExercise
    val exercise = generatedState.exercise
    val recommendationBias = exercise?.let { state.recommendationBiasByExerciseId[it.exerciseId] } ?: RecommendationBias.Neutral
    Column(
        modifier = modifier
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close generated exercise picker",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Pick for Me", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    "Review one generated exercise, reroll it, or add it to the workout.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        when {
            generatedState.isLoading -> {
                FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        CircularProgressIndicator()
                        Text("Generating an exercise...", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            "This uses the current workout generation logic for your active session.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            exercise != null -> {
                GeneratedActiveSessionExerciseCard(
                    exercise = exercise,
                    recommendationBias = recommendationBias,
                    onShowDetail = { onShowDetail(exercise.exerciseId) },
                )
            }
            else -> {
                FeatureCard(containerColor = emberAccent.glow.copy(alpha = 0.18f)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text("Couldn’t generate an exercise", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            generatedState.errorMessage ?: "Try again to get another generated exercise.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onPickAgain,
                enabled = !generatedState.isLoading,
                modifier = Modifier.weight(1f),
            ) {
                Text("Pick Again")
            }
            Button(
                onClick = onAddExercise,
                enabled = exercise != null && !generatedState.isLoading,
                modifier = Modifier.weight(1f),
            ) {
                Text("Add Exercise")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeneratedActiveSessionExerciseCard(
    exercise: WorkoutExercise,
    recommendationBias: RecommendationBias,
    onShowDetail: () -> Unit,
) {
    FeatureCard(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
        elevation = 10.dp,
        accentKey = exercise.name,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExerciseDetailBadge(
                    label = equipmentBadgeLabel(exercise.equipment),
                    accent = accentForKey(exercise.equipment),
                    onClick = onShowDetail,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(exercise.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${exercise.bodyRegion} • ${exercise.targetMuscleGroup} • ${exercise.equipment}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                RecommendationBiasIndicator(recommendationBias)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniTag("${exercise.sets} sets")
                MiniTag("${exercise.repRange} reps")
                MiniTag("${exercise.restSeconds}s rest")
            }
            Text(
                exercise.rationale,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AddExercisesFlowScreen(
    state: AppUiState,
    onDismiss: () -> Unit,
    onConfirmAdd: (List<ExerciseSummary>) -> Unit,
    onQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onToggleEquipmentFilter: (String) -> Unit,
    onToggleEquipmentLocationFilter: (LibraryEquipmentLocation?) -> Unit,
    onToggleTargetMuscleFilter: (String) -> Unit,
    onTogglePrimeMoverFilter: (String) -> Unit,
    onToggleFreshnessMuscleFilter: (String) -> Unit,
    onToggleMuscleTargetBucketFilter: (String) -> Unit,
    onToggleMuscleTargetSubcategoryFilter: (String) -> Unit,
    onToggleRecommendationBiasFilter: (RecommendationBias) -> Unit,
    onToggleLoggedHistoryFilter: () -> Unit,
    onClearFilters: () -> Unit,
    modifier: Modifier = Modifier,
    onClearFreshnessMuscleFilters: () -> Unit = onClearFilters,
    onClearMuscleTargetFilters: () -> Unit = onClearFilters,
    onShowDetail: (Long) -> Unit,
    onOpenCustomExercise: () -> Unit,
    onCloseCustomExercise: () -> Unit,
    onCustomExerciseDraftChange: (CustomExerciseDraft) -> Unit,
    onCustomExerciseNameChange: (String) -> Unit,
    onGenerateCustomExercise: () -> Unit,
    onUseExistingExercise: (ExerciseSummary) -> Unit,
    onSaveCustomExercise: () -> Unit,
    onPendingSelectionConsumed: () -> Unit,
    onAddExerciseToExistingTemplate: (Long, ExerciseSummary) -> Unit,
    onCreateTemplateFromExercise: (String, ExerciseSummary) -> Unit,
    onRunAiSearch: () -> Unit,
    onClearAiSearch: () -> Unit,
    allowCustomExercises: Boolean = true,
    allowAiSearch: Boolean = true,
) {
    val selectedExercises = remember { mutableStateMapOf<Long, ExerciseSummary>() }
    val listState = rememberLazyListState()
    var scrollTargetId by remember { mutableStateOf<Long?>(null) }
    var existingTemplateTarget by remember { mutableStateOf<ExerciseSummary?>(null) }
    var newTemplateTarget by remember { mutableStateOf<ExerciseSummary?>(null) }
    val displayedExercises = remember(state.libraryResults, selectedExercises.keys.toSet(), scrollTargetId) {
        buildList {
            val libraryIds = state.libraryResults.map { it.id }.toSet()
            scrollTargetId?.let { targetId ->
                selectedExercises[targetId]
                    ?.takeIf { it.id !in libraryIds }
                    ?.let(::add)
            }
            selectedExercises.values
                .filter { it.id !in libraryIds && it.id != scrollTargetId }
                .forEach(::add)
            addAll(state.libraryResults)
        }
    }

    LaunchedEffect(state.pendingAddExercisePickerSelection?.id) {
        val pending = state.pendingAddExercisePickerSelection ?: return@LaunchedEffect
        selectedExercises[pending.id] = pending
        scrollTargetId = pending.id
        onPendingSelectionConsumed()
    }

    LaunchedEffect(scrollTargetId, displayedExercises) {
        val targetId = scrollTargetId ?: return@LaunchedEffect
        val targetIndex = displayedExercises.indexOfFirst { it.id == targetId }
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
        scrollTargetId = null
    }

    if (allowCustomExercises && state.customExerciseDraft != null) {
        CustomExerciseEditorScreen(
            draft = state.customExerciseDraft,
            onBack = onCloseCustomExercise,
            onDraftChange = onCustomExerciseDraftChange,
            onNameChange = onCustomExerciseNameChange,
            onGenerate = onGenerateCustomExercise,
            onUseExistingExercise = onUseExistingExercise,
            onSave = onSaveCustomExercise,
        )
        return
    }

    Box(modifier = modifier) {
        BuilderAddExercisesScreen(
            state = state,
            displayedExercises = displayedExercises,
            selectedExercises = selectedExercises,
            listState = listState,
            onDismiss = onDismiss,
            onConfirmAdd = { onConfirmAdd(selectedExercises.values.toList()) },
            onQueryChange = onQueryChange,
            onToggleSearch = onToggleSearch,
            onToggleFavoritesOnly = onToggleFavoritesOnly,
            onToggleEquipmentFilter = onToggleEquipmentFilter,
            onToggleEquipmentLocationFilter = onToggleEquipmentLocationFilter,
            onToggleTargetMuscleFilter = onToggleTargetMuscleFilter,
            onTogglePrimeMoverFilter = onTogglePrimeMoverFilter,
            onToggleFreshnessMuscleFilter = onToggleFreshnessMuscleFilter,
            onToggleMuscleTargetBucketFilter = onToggleMuscleTargetBucketFilter,
            onToggleMuscleTargetSubcategoryFilter = onToggleMuscleTargetSubcategoryFilter,
            onToggleRecommendationBiasFilter = onToggleRecommendationBiasFilter,
            onToggleLoggedHistoryFilter = onToggleLoggedHistoryFilter,
            onClearFilters = onClearFilters,
            onClearFreshnessMuscleFilters = onClearFreshnessMuscleFilters,
            onClearMuscleTargetFilters = onClearMuscleTargetFilters,
            onShowDetail = onShowDetail,
            onAddToExistingTemplate = { exercise -> existingTemplateTarget = exercise },
            onCreateTemplateFromExercise = { exercise -> newTemplateTarget = exercise },
            onRunAiSearch = onRunAiSearch,
            onClearAiSearch = onClearAiSearch,
            showAiSearch = allowAiSearch,
            overflowActionLabel = if (allowCustomExercises) "Add custom exercise" else null,
            onOverflowActionClick = onOpenCustomExercise.takeIf { allowCustomExercises },
        )
    }

    existingTemplateTarget?.let { exercise ->
        ExerciseTemplatePickerDialog(
            exercise = exercise,
            templates = state.templates,
            templateExerciseIds = effectiveTemplateExerciseIds(state),
            onDismiss = { existingTemplateTarget = null },
            onSelectTemplate = { template ->
                existingTemplateTarget = null
                onAddExerciseToExistingTemplate(template.id, exercise)
            },
            onCreateNewTemplate = {
                existingTemplateTarget = null
                newTemplateTarget = exercise
            },
        )
    }

    newTemplateTarget?.let { exercise ->
        TemplateNameDialog(
            title = "Add to new template",
            initialValue = "",
            confirmLabel = "Create",
            onDismiss = { newTemplateTarget = null },
            onConfirm = { name ->
                newTemplateTarget = null
                onCreateTemplateFromExercise(name, exercise)
            },
        )
    }
}

@Composable
private fun BuilderAddExercisesScreen(
    state: AppUiState,
    displayedExercises: List<ExerciseSummary>,
    selectedExercises: SnapshotStateMap<Long, ExerciseSummary>,
    listState: LazyListState,
    onDismiss: () -> Unit,
    onConfirmAdd: () -> Unit,
    onQueryChange: (String) -> Unit,
    onToggleSearch: () -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onToggleEquipmentFilter: (String) -> Unit,
    onToggleEquipmentLocationFilter: (LibraryEquipmentLocation?) -> Unit,
    onToggleTargetMuscleFilter: (String) -> Unit,
    onTogglePrimeMoverFilter: (String) -> Unit,
    onToggleFreshnessMuscleFilter: (String) -> Unit,
    onToggleMuscleTargetBucketFilter: (String) -> Unit,
    onToggleMuscleTargetSubcategoryFilter: (String) -> Unit,
    onToggleRecommendationBiasFilter: (RecommendationBias) -> Unit,
    onToggleLoggedHistoryFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onClearFreshnessMuscleFilters: () -> Unit,
    onClearMuscleTargetFilters: () -> Unit,
    onShowDetail: (Long) -> Unit,
    onAddToExistingTemplate: (ExerciseSummary) -> Unit,
    onCreateTemplateFromExercise: (ExerciseSummary) -> Unit,
    onRunAiSearch: () -> Unit,
    onClearAiSearch: () -> Unit,
    showAiSearch: Boolean = true,
    overflowActionLabel: String? = null,
    onOverflowActionClick: (() -> Unit)? = null,
) {
    var showFilterScreen by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val freshnessFilterLabels = libraryFreshnessMuscleFilterLabels(state.libraryFilters)
    val muscleTargetFilterLabels = libraryMuscleTargetFilterLabels(state.libraryFilters)
    ProtectWorkInProgressBackGesture(enabled = !showFilterScreen)

    if (showFilterScreen) {
        BuilderFilterScreen(
            facets = state.libraryFacets,
            filters = state.libraryFilters,
            onDismiss = { showFilterScreen = false },
            onApplyFilters = { showFilterScreen = false },
            onClearFilters = onClearFilters,
            onToggleEquipment = onToggleEquipmentFilter,
            onToggleEquipmentLocation = onToggleEquipmentLocationFilter,
            onToggleTargetMuscle = onToggleTargetMuscleFilter,
            onTogglePrimeMover = onTogglePrimeMoverFilter,
            onToggleFreshnessMuscle = onToggleFreshnessMuscleFilter,
            onToggleMuscleTargetBucket = onToggleMuscleTargetBucketFilter,
            onToggleMuscleTargetSubcategory = onToggleMuscleTargetSubcategoryFilter,
            onToggleRecommendationBias = onToggleRecommendationBiasFilter,
            onToggleLoggedHistory = onToggleLoggedHistoryFilter,
            onClearFreshnessMuscleFilters = onClearFreshnessMuscleFilters,
            onClearMuscleTargetFilters = onClearMuscleTargetFilters,
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close add exercises",
                    tint = MaterialTheme.colorScheme.onBackground,
                )
            }
            if (state.librarySearchVisible) {
                OutlinedTextField(
                    value = state.libraryQuery,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp),
                    singleLine = true,
                    placeholder = { Text("Search exercises") },
                    trailingIcon = {
                        IconButton(onClick = onToggleSearch) {
                            Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close search")
                        }
                    },
                )
                IconButton(onClick = { showFilterScreen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = if (state.libraryFilters.activeCount() == 0) {
                            "Open filters"
                        } else {
                            "Open filters, ${state.libraryFilters.activeCount()} active"
                        },
                        tint = if (state.libraryFilters.activeCount() == 0) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
            } else {
                OutlinedButton(onClick = { showFilterScreen = true }) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = "Open filters",
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (state.libraryFilters.activeCount() == 0) "Filters"
                        else "Filters ${state.libraryFilters.activeCount()}",
                    )
                }
                IconButton(onClick = onToggleFavoritesOnly) {
                    Icon(
                        imageVector = if (state.libraryFilters.favoritesOnly) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                        contentDescription = if (state.libraryFilters.favoritesOnly) "Show all exercises" else "Show favorites only",
                        tint = if (state.libraryFilters.favoritesOnly) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onToggleSearch) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search exercises",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Text(
                            "⋮",
                            modifier = Modifier.semantics { contentDescription = "Add exercise options" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        if (overflowActionLabel != null && onOverflowActionClick != null) {
                            DropdownMenuItem(
                                text = { Text(overflowActionLabel) },
                                onClick = {
                                    showMenu = false
                                    onOverflowActionClick()
                                },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Clear selected exercises") },
                            enabled = selectedExercises.isNotEmpty(),
                            onClick = {
                                showMenu = false
                                selectedExercises.clear()
                            },
                        )
                    }
                }
            }
        }
        FreshnessMuscleFilterBanner(
            labels = freshnessFilterLabels,
            onClear = onClearFreshnessMuscleFilters,
        )
        MuscleTargetFilterBanner(
            labels = muscleTargetFilterLabels,
            onClear = onClearMuscleTargetFilters,
        )
        Button(
            onClick = onConfirmAdd,
            modifier = Modifier.fillMaxWidth(),
            enabled = selectedExercises.isNotEmpty(),
        ) {
            Text("Add ${selectedExercises.size} Exercise${if (selectedExercises.size == 1) "" else "s"}")
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (state.librarySearchVisible && showAiSearch) {
                item(key = "exercise-ai-search") {
                    ExerciseAiSearchPanel(
                        query = state.libraryQuery,
                        result = state.exerciseAiSearchResult,
                        isLoading = state.exerciseAiSearchLoading,
                        errorMessage = state.exerciseAiSearchError,
                        onSearch = onRunAiSearch,
                        onClear = onClearAiSearch,
                    ) { match ->
                        val matchSelected = selectedExercises.containsKey(match.exercise.id)
                        SelectableExerciseCard(
                            exercise = match.exercise,
                            selected = matchSelected,
                            onToggleSelected = {
                                if (matchSelected) {
                                    selectedExercises.remove(match.exercise.id)
                                } else {
                                    selectedExercises[match.exercise.id] = match.exercise
                                }
                            },
                            onShowDetail = { onShowDetail(match.exercise.id) },
                            onAddToExistingTemplate = { onAddToExistingTemplate(match.exercise) },
                            onCreateTemplateFromExercise = { onCreateTemplateFromExercise(match.exercise) },
                        )
                    }
                }
            }
            if (displayedExercises.isEmpty()) {
                item {
                    AddExerciseLibraryEmptyState(
                        activeFilterCount = state.libraryFilters.activeCount(),
                        freshnessLabels = freshnessFilterLabels,
                        muscleTargetLabels = muscleTargetFilterLabels,
                        onClearFreshness = onClearFreshnessMuscleFilters,
                        onClearMuscleTarget = onClearMuscleTargetFilters,
                        onClearAll = onClearFilters,
                    )
                }
            } else {
                items(displayedExercises, key = { it.id }) { exercise ->
                    val selected = selectedExercises.containsKey(exercise.id)
                    SelectableExerciseCard(
                        exercise = exercise,
                        selected = selected,
                        onToggleSelected = {
                            if (selected) selectedExercises.remove(exercise.id) else selectedExercises[exercise.id] = exercise
                        },
                        onShowDetail = { onShowDetail(exercise.id) },
                        onAddToExistingTemplate = { onAddToExistingTemplate(exercise) },
                        onCreateTemplateFromExercise = { onCreateTemplateFromExercise(exercise) },
                    )
                }
            }
            item {
                Spacer(
                    modifier = Modifier.height(24.dp),
                )
            }
        }
    }
}

@Composable
private fun FreshnessMuscleFilterBanner(
    labels: List<String>,
    onClear: () -> Unit,
) {
    if (labels.isEmpty()) return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.38f else 0.7f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.QueryStats,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(7.dp)
                        .size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Matches ${freshnessMuscleFilterSummary(labels)} freshness",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Primary, secondary, and tertiary muscle matches",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onClear) {
                Text("Clear")
            }
        }
    }
}

@Composable
private fun MuscleTargetFilterBanner(
    labels: List<String>,
    onClear: () -> Unit,
) {
    if (labels.isEmpty()) return
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = momentumAccent.glow.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.34f else 0.58f),
        border = BorderStroke(1.dp, momentumAccent.start.copy(alpha = 0.22f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = momentumAccent.start.copy(alpha = 0.14f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FitnessCenter,
                    contentDescription = null,
                    tint = momentumAccent.start,
                    modifier = Modifier
                        .padding(7.dp)
                        .size(18.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "Matches ${muscleTargetFilterSummary(labels)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Push, Pull, and Leg target taxonomy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            TextButton(onClick = onClear) {
                Text("Clear")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddExerciseLibraryEmptyState(
    activeFilterCount: Int,
    freshnessLabels: List<String>,
    muscleTargetLabels: List<String>,
    onClearFreshness: () -> Unit,
    onClearMuscleTarget: () -> Unit,
    onClearAll: () -> Unit,
) {
    val hasFreshnessFilter = freshnessLabels.isNotEmpty()
    val hasMuscleTargetFilter = muscleTargetLabels.isNotEmpty()
    val hasOtherFilters = activeFilterCount > freshnessLabels.size + muscleTargetLabels.size
    val title = when {
        hasFreshnessFilter -> "No ${freshnessMuscleFilterSummary(freshnessLabels)} freshness matches"
        hasMuscleTargetFilter -> "No ${muscleTargetFilterSummary(muscleTargetLabels)} matches"
        activeFilterCount > 0 -> "No exercises match these filters"
        else -> "No exercises found"
    }
    val message = when {
        hasFreshnessFilter -> "Clear the freshness match or reset filters to widen the picker."
        hasMuscleTargetFilter -> "Clear the muscle target or reset filters to widen the picker."
        activeFilterCount > 0 -> "Reset filters to widen the picker."
        else -> "Try a different search."
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(9.dp)
                        .size(20.dp),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasFreshnessFilter) {
                    OutlinedButton(onClick = onClearFreshness) {
                        Text("Clear freshness")
                    }
                }
                if (hasMuscleTargetFilter) {
                    OutlinedButton(onClick = onClearMuscleTarget) {
                        Text("Clear target")
                    }
                }
                if (activeFilterCount > 0 && (!hasFreshnessFilter && !hasMuscleTargetFilter || hasOtherFilters)) {
                    Button(onClick = onClearAll) {
                        Text("Reset filters")
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectableExerciseCard(
    exercise: ExerciseSummary,
    selected: Boolean,
    onToggleSelected: () -> Unit,
    onShowDetail: () -> Unit,
    onAddToExistingTemplate: () -> Unit,
    onCreateTemplateFromExercise: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    }
    FeatureCard(
        modifier = Modifier.clickable(onClick = onToggleSelected),
        containerColor = containerColor,
        border = if (selected) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
        },
        elevation = if (selected) 6.dp else 10.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExerciseDetailBadge(
                label = equipmentBadgeLabel(exercise.equipment),
                accent = accentForKey(exercise.equipment),
                onClick = onShowDetail,
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(exercise.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                ExerciseAttributeText(exercise = exercise)
            }
            Box {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SelectionIndicatorSlot(selected = selected)
                    IconButton(onClick = { expanded = true }) {
                        Text(
                            "⋮",
                            modifier = Modifier.semantics { contentDescription = "Exercise actions" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Details") },
                        onClick = {
                            expanded = false
                            onShowDetail()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to existing template") },
                        onClick = {
                            expanded = false
                            onAddToExistingTemplate()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to new template") },
                        onClick = {
                            expanded = false
                            onCreateTemplateFromExercise()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseAttributeText(exercise: ExerciseSummary) {
    val baseColor = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        text = buildAnnotatedString {
            append("${exercise.bodyRegion} • ${exercise.targetMuscleGroup} • ${exercise.equipment}")
            append(" • ")
            withStyle(
                SpanStyle(
                    color = surgeAccent.start,
                    fontWeight = FontWeight.SemiBold,
                ),
            ) {
                append(exerciseLoggedSessionLabel(exercise.loggedSessionCount))
            }
        },
        style = MaterialTheme.typography.bodyMedium,
        color = baseColor,
    )
}

private fun exerciseLoggedSessionLabel(count: Int): String {
    return "$count ${if (count == 1) "session" else "sessions"}"
}

@Composable
private fun SelectionIndicatorSlot(selected: Boolean) {
    Box(
        modifier = Modifier
            .width(36.dp)
            .padding(start = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Surface(
                modifier = Modifier.size(22.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun BuilderFilterScreen(
    facets: LibraryFacets,
    filters: LibraryFilters,
    onDismiss: () -> Unit,
    onApplyFilters: () -> Unit,
    onClearFilters: () -> Unit,
    onToggleEquipment: (String) -> Unit,
    onToggleEquipmentLocation: (LibraryEquipmentLocation?) -> Unit,
    onToggleTargetMuscle: (String) -> Unit,
    onTogglePrimeMover: (String) -> Unit,
    onToggleFreshnessMuscle: (String) -> Unit,
    onToggleMuscleTargetBucket: (String) -> Unit,
    onToggleMuscleTargetSubcategory: (String) -> Unit,
    onToggleRecommendationBias: (RecommendationBias) -> Unit,
    onToggleLoggedHistory: () -> Unit,
    onClearFreshnessMuscleFilters: () -> Unit,
    onClearMuscleTargetFilters: () -> Unit,
) {
    ProtectWorkInProgressBackGesture()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onDismiss) {
                Icon(imageVector = Icons.Rounded.Close, contentDescription = "Close filters")
            }
            OutlinedButton(
                onClick = onClearFilters,
                enabled = filters.activeCount() > 0,
            ) {
                Text("Reset All Filters")
            }
            Button(onClick = onApplyFilters) {
                Text("Apply Filters")
            }
        }
        FreshnessMuscleFilterSection(
            filters = filters,
            onToggle = onToggleFreshnessMuscle,
            onClear = onClearFreshnessMuscleFilters,
        )
        MuscleTargetFilterSection(
            filters = filters,
            onToggleBucket = onToggleMuscleTargetBucket,
            onToggleSubcategory = onToggleMuscleTargetSubcategory,
            onClear = onClearMuscleTargetFilters,
        )
        EquipmentLocationFilterSection(
            selected = filters.equipmentLocation,
            onToggle = onToggleEquipmentLocation,
        )
        FilterFacetSection(
            title = "Equipment",
            options = facets.equipment,
            selected = filters.equipment,
            onToggle = onToggleEquipment,
        )
        FilterFacetSection(
            title = "Target Muscle Group",
            options = facets.targetMuscles,
            selected = filters.targetMuscles,
            onToggle = onToggleTargetMuscle,
        )
        FilterFacetSection(
            title = "Prime Mover Muscle",
            options = facets.primeMovers,
            selected = filters.primeMovers,
            onToggle = onTogglePrimeMover,
        )
        ToggleFilterSection(
            title = "Training History",
            label = "Has logged history",
            count = facets.loggedHistoryCount,
            selected = filters.hasLoggedHistoryOnly,
            onToggle = onToggleLoggedHistory,
        )
        RecommendationBiasFacetSection(
            title = "Workout Recommendation",
            options = facets.recommendationBiases,
            selected = filters.recommendationBiases,
            onToggle = onToggleRecommendationBias,
        )
        Spacer(modifier = Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun LibraryFilterSheet(
    facets: LibraryFacets,
    filters: LibraryFilters,
    forceExpanded: Boolean = false,
    onDismiss: () -> Unit,
    onClearFilters: () -> Unit,
    onToggleEquipment: (String) -> Unit,
    onToggleEquipmentLocation: (LibraryEquipmentLocation?) -> Unit,
    onToggleTargetMuscle: (String) -> Unit,
    onTogglePrimeMover: (String) -> Unit,
    onToggleFreshnessMuscle: (String) -> Unit,
    onToggleMuscleTargetBucket: (String) -> Unit,
    onToggleMuscleTargetSubcategory: (String) -> Unit,
    onToggleRecommendationBias: (RecommendationBias) -> Unit,
    onToggleLoggedHistory: () -> Unit,
    onClearFreshnessMuscleFilters: () -> Unit = onClearFilters,
    onClearMuscleTargetFilters: () -> Unit = onClearFilters,
) {
    ToastLiftModalBottomSheet(
        onDismissRequest = onDismiss,
        skipPartiallyExpanded = forceExpanded,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Library filters", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Combine equipment, muscle, history, and recommendation filters.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = onClearFilters,
                        enabled = filters.activeCount() > 0,
                        modifier = Modifier.align(Alignment.Start),
                    ) {
                        Text("Reset All Filters")
                    }
                }
            }
            item {
                FreshnessMuscleFilterSection(
                    filters = filters,
                    onToggle = onToggleFreshnessMuscle,
                    onClear = onClearFreshnessMuscleFilters,
                )
            }
            item {
                MuscleTargetFilterSection(
                    filters = filters,
                    onToggleBucket = onToggleMuscleTargetBucket,
                    onToggleSubcategory = onToggleMuscleTargetSubcategory,
                    onClear = onClearMuscleTargetFilters,
                )
            }
            item {
                EquipmentLocationFilterSection(
                    selected = filters.equipmentLocation,
                    onToggle = onToggleEquipmentLocation,
                )
            }
            item {
                FilterFacetSection(
                    title = "Equipment",
                    options = facets.equipment,
                    selected = filters.equipment,
                    onToggle = onToggleEquipment,
                )
            }
            item {
                FilterFacetSection(
                    title = "Target Muscle Group",
                    options = facets.targetMuscles,
                    selected = filters.targetMuscles,
                    onToggle = onToggleTargetMuscle,
                )
            }
            item {
                FilterFacetSection(
                    title = "Prime Mover Muscle",
                    options = facets.primeMovers,
                    selected = filters.primeMovers,
                    onToggle = onTogglePrimeMover,
                )
            }
            item {
                ToggleFilterSection(
                    title = "Training History",
                    label = "Has logged history",
                    count = facets.loggedHistoryCount,
                    selected = filters.hasLoggedHistoryOnly,
                    onToggle = onToggleLoggedHistory,
                )
            }
            item {
                RecommendationBiasFacetSection(
                    title = "Workout Recommendation",
                    options = facets.recommendationBiases,
                    selected = filters.recommendationBiases,
                    onToggle = onToggleRecommendationBias,
                )
            }
            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FreshnessMuscleFilterSection(
    filters: LibraryFilters,
    onToggle: (String) -> Unit,
    onClear: () -> Unit,
) {
    val selectedKeys = libraryFreshnessMuscleFilterKeys(filters)
    val slots = trainingFreshnessMuscleSlots()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Training Freshness", fontWeight = FontWeight.SemiBold)
            if (selectedKeys.isNotEmpty()) {
                TextButton(onClick = onClear) {
                    Text("Clear")
                }
            }
        }
        Text(
            "Find exercises that count toward freshness slots, including supporting muscles.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            slots.forEach { slot ->
                ToastLiftFilterChip(
                    selected = slot.key in selectedKeys,
                    onClick = { onToggle(slot.key) },
                    label = { Text(slot.label) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MuscleTargetFilterSection(
    filters: LibraryFilters,
    onToggleBucket: (String) -> Unit,
    onToggleSubcategory: (String) -> Unit,
    onClear: () -> Unit,
) {
    val selection = libraryMuscleTargetFilterSelection(filters)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Muscle Targets", fontWeight = FontWeight.SemiBold)
            if (selection.bucketKeys.isNotEmpty() || selection.subcategoryKeys.isNotEmpty()) {
                TextButton(onClick = onClear) {
                    Text("Clear")
                }
            }
        }
        Text(
            "Find exercises by Push, Pull, and Leg target buckets or a specific subcategory.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            muscleTargetBuckets().forEach { bucket ->
                ToastLiftFilterChip(
                    selected = bucket.key in selection.bucketKeys,
                    onClick = { onToggleBucket(bucket.key) },
                    label = { Text(bucket.label) },
                )
            }
        }
        muscleTargetBuckets().forEach { bucket ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    bucket.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    muscleTargetSubcategoriesForBucket(bucket.key).forEach { subcategory ->
                        ToastLiftFilterChip(
                            selected = subcategory.key in selection.subcategoryKeys,
                            onClick = { onToggleSubcategory(subcategory.key) },
                            label = { Text(subcategory.label) },
                        )
                    }
                }
            }
        }
    }
}

private fun freshnessMuscleFilterSummary(labels: List<String>): String {
    return when (labels.size) {
        0 -> "Training Freshness"
        1 -> labels.first()
        2 -> labels.joinToString(" and ")
        else -> labels.take(2).joinToString(", ") + " +${labels.size - 2}"
    }
}

private fun muscleTargetFilterSummary(labels: List<String>): String {
    return when (labels.size) {
        0 -> "Muscle Targets"
        1 -> labels.first()
        2 -> labels.joinToString(" and ")
        else -> labels.take(2).joinToString(", ") + " +${labels.size - 2}"
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EquipmentLocationFilterSection(
    selected: LibraryEquipmentLocation?,
    onToggle: (LibraryEquipmentLocation?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Location equipment", fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LibraryEquipmentLocation.entries.forEach { location ->
                ToastLiftFilterChip(
                    selected = selected == location,
                    onClick = { onToggle(location) },
                    label = { Text(location.displayName) },
                )
            }
            ToastLiftFilterChip(
                selected = false,
                onClick = { onToggle(null) },
                label = { Text("All") },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToggleFilterSection(
    title: String,
    label: String,
    count: Int,
    selected: Boolean,
    onToggle: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        ToastLiftFilterChip(
            selected = selected,
            onClick = onToggle,
            enabled = selected || count > 0,
            label = { Text("$label ($count)") },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterFacetSection(
    title: String,
    options: List<dev.toastlabs.toastlift.data.FilterOptionCount>,
    selected: Set<String>,
    onToggle: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                val isSelected = option.label in selected
                ToastLiftFilterChip(
                    selected = isSelected,
                    onClick = { onToggle(option.label) },
                    enabled = isSelected || option.count > 0,
                    label = { Text("${option.label} (${option.count})") },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecommendationBiasFacetSection(
    title: String,
    options: List<dev.toastlabs.toastlift.data.RecommendationBiasFilterOptionCount>,
    selected: Set<RecommendationBias>,
    onToggle: (RecommendationBias) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, fontWeight = FontWeight.SemiBold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                val isSelected = option.bias in selected
                ToastLiftFilterChip(
                    selected = isSelected,
                    onClick = { onToggle(option.bias) },
                    enabled = isSelected || option.count > 0,
                    label = { Text("${option.bias.filterLabel} (${option.count})") },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ActiveSessionAddExerciseScreen(
    state: AppUiState,
    allowCustomExercises: Boolean,
    allowAiSearch: Boolean,
    onBack: () -> Unit,
    onOpenManualPicker: () -> Unit,
    onOpenGeneratedPicker: () -> Unit,
    onToggleSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
    onToggleFavoritesOnly: () -> Unit,
    onToggleEquipmentFilter: (String) -> Unit,
    onToggleEquipmentLocationFilter: (LibraryEquipmentLocation?) -> Unit,
    onToggleTargetMuscleFilter: (String) -> Unit,
    onTogglePrimeMoverFilter: (String) -> Unit,
    onToggleFreshnessMuscleFilter: (String) -> Unit,
    onToggleMuscleTargetBucketFilter: (String) -> Unit,
    onToggleMuscleTargetSubcategoryFilter: (String) -> Unit,
    onToggleRecommendationBiasFilter: (RecommendationBias) -> Unit,
    onToggleLoggedHistoryFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onClearFreshnessMuscleFilters: () -> Unit,
    onClearMuscleTargetFilters: () -> Unit,
    onConfirmAdd: (List<ExerciseSummary>) -> Unit,
    onAddCustomExercise: () -> Unit,
    onCloseCustomExercise: () -> Unit,
    onCustomExerciseDraftChange: (CustomExerciseDraft) -> Unit,
    onCustomExerciseNameChange: (String) -> Unit,
    onGenerateCustomExercise: () -> Unit,
    onUseExistingExercise: (ExerciseSummary) -> Unit,
    onSaveCustomExercise: () -> Unit,
    onAddExerciseToExistingTemplate: (Long, ExerciseSummary) -> Unit,
    onCreateTemplateFromExercise: (String, ExerciseSummary) -> Unit,
    onAddGeneratedExercise: () -> Unit,
    onPickAgainGeneratedExercise: () -> Unit,
    onPendingSelectionConsumed: () -> Unit,
    onShowDetail: (Long) -> Unit,
    onRunAiSearch: () -> Unit,
    onClearAiSearch: () -> Unit,
) {
    BackHandler(
        enabled = state.activeSessionAddExerciseMode == ActiveSessionAddExerciseMode.Choice,
        onBack = onBack,
    )
    ProtectWorkInProgressBackGesture(
        enabled = state.activeSessionAddExerciseMode == ActiveSessionAddExerciseMode.Generated,
    )
    when (state.activeSessionAddExerciseMode) {
        ActiveSessionAddExerciseMode.Choice -> ActiveSessionAddExerciseModeScreen(
            onDismiss = onBack,
            onPickManually = onOpenManualPicker,
            onPickForMe = onOpenGeneratedPicker,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        )
        ActiveSessionAddExerciseMode.Manual -> AddExercisesFlowScreen(
            state = state,
            onDismiss = onBack,
            onConfirmAdd = onConfirmAdd,
            onQueryChange = onQueryChange,
            onToggleSearch = onToggleSearch,
            onToggleFavoritesOnly = onToggleFavoritesOnly,
            onToggleEquipmentFilter = onToggleEquipmentFilter,
            onToggleEquipmentLocationFilter = onToggleEquipmentLocationFilter,
            onToggleTargetMuscleFilter = onToggleTargetMuscleFilter,
            onTogglePrimeMoverFilter = onTogglePrimeMoverFilter,
            onToggleFreshnessMuscleFilter = onToggleFreshnessMuscleFilter,
            onToggleMuscleTargetBucketFilter = onToggleMuscleTargetBucketFilter,
            onToggleMuscleTargetSubcategoryFilter = onToggleMuscleTargetSubcategoryFilter,
            onToggleRecommendationBiasFilter = onToggleRecommendationBiasFilter,
            onToggleLoggedHistoryFilter = onToggleLoggedHistoryFilter,
            onClearFilters = onClearFilters,
            onClearFreshnessMuscleFilters = onClearFreshnessMuscleFilters,
            onClearMuscleTargetFilters = onClearMuscleTargetFilters,
            onShowDetail = onShowDetail,
            onOpenCustomExercise = onAddCustomExercise,
            onCloseCustomExercise = onCloseCustomExercise,
            onCustomExerciseDraftChange = onCustomExerciseDraftChange,
            onCustomExerciseNameChange = onCustomExerciseNameChange,
            onGenerateCustomExercise = onGenerateCustomExercise,
            onUseExistingExercise = onUseExistingExercise,
            onSaveCustomExercise = onSaveCustomExercise,
            onPendingSelectionConsumed = onPendingSelectionConsumed,
            onAddExerciseToExistingTemplate = onAddExerciseToExistingTemplate,
            onCreateTemplateFromExercise = onCreateTemplateFromExercise,
            onRunAiSearch = onRunAiSearch,
            onClearAiSearch = onClearAiSearch,
            allowCustomExercises = allowCustomExercises,
            allowAiSearch = allowAiSearch,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        )
        ActiveSessionAddExerciseMode.Generated -> GeneratedActiveSessionExerciseScreen(
            state = state,
            onDismiss = onBack,
            onShowDetail = onShowDetail,
            onAddExercise = onAddGeneratedExercise,
            onPickAgain = onPickAgainGeneratedExercise,
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ActiveSessionScreen(
    state: AppUiState,
    allowCustomExercises: Boolean,
    allowAiSearch: Boolean,
    session: ActiveSession,
    exerciseDetailsById: Map<Long, ExerciseDetail>,
    trainingFreshness: TrainingFreshnessSummary?,
    snackbarHostState: SnackbarHostState,
    selectedExerciseIndex: Int?,
    activeSessionAddExerciseVisible: Boolean,
    customExerciseDraft: CustomExerciseDraft?,
    onOpenExercise: (Int) -> Unit,
    onShowExerciseDetail: (Long) -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onCloseExercise: () -> Unit,
    onPickNextExercise: (String?, String?, String?, String?, String?) -> Unit,
    onOpenAddExercise: () -> Unit,
    onOpenFreshnessTargetPicker: (String, String) -> Unit,
    onOpenMuscleTargetPicker: (String?, String?) -> Unit,
    onOpenManualAddExercise: () -> Unit,
    onOpenGeneratedAddExercise: () -> Unit,
    onCloseAddExercise: () -> Unit,
    onToggleAddExerciseSearch: () -> Unit,
    onAddExerciseQueryChange: (String) -> Unit,
    onToggleAddExerciseFavoritesOnly: () -> Unit,
    onToggleAddExerciseEquipmentFilter: (String) -> Unit,
    onToggleAddExerciseEquipmentLocationFilter: (LibraryEquipmentLocation?) -> Unit,
    onToggleAddExerciseTargetMuscleFilter: (String) -> Unit,
    onToggleAddExercisePrimeMoverFilter: (String) -> Unit,
    onToggleAddExerciseFreshnessMuscleFilter: (String) -> Unit,
    onToggleAddExerciseMuscleTargetBucketFilter: (String) -> Unit,
    onToggleAddExerciseMuscleTargetSubcategoryFilter: (String) -> Unit,
    onToggleAddExerciseRecommendationBiasFilter: (RecommendationBias) -> Unit,
    onToggleAddExerciseLoggedHistoryFilter: () -> Unit,
    onClearAddExerciseFilters: () -> Unit,
    onClearAddExerciseFreshnessMuscleFilters: () -> Unit,
    onClearAddExerciseMuscleTargetFilters: () -> Unit,
    onShowAddExerciseDetail: (Long) -> Unit,
    onRunAiSearch: () -> Unit,
    onClearAiSearch: () -> Unit,
    onOpenCustomExercise: () -> Unit,
    onCloseCustomExercise: () -> Unit,
    onCustomExerciseDraftChange: (CustomExerciseDraft) -> Unit,
    onCustomExerciseNameChange: (String) -> Unit,
    onGenerateCustomExercise: () -> Unit,
    onAddExerciseToExistingTemplate: (Long, ExerciseSummary) -> Unit,
    onCreateTemplateFromExercise: (String, ExerciseSummary) -> Unit,
    onAddExercises: (List<ExerciseSummary>) -> Unit,
    onAddGeneratedExercise: () -> Unit,
    onPickAgainGeneratedExercise: () -> Unit,
    onUseExistingExercise: (ExerciseSummary) -> Unit,
    onSaveCustomExercise: () -> Unit,
    onPendingSelectionConsumed: () -> Unit,
    onValueChange: (Int, Int, String, Boolean) -> Unit,
    onWorkUnitValueChange: (Int, Int, String, String) -> Unit,
    onApplyWeightToNextIncompleteSet: (Int, Double) -> Unit,
    onToggleComplete: (Int, Int) -> Unit,
    onAddSet: (Int) -> Unit,
    onDeleteSet: (Int, Int) -> Unit,
    onDeleteExercise: (Int, Boolean, String?, String?, String?, String?, String?) -> Unit,
    onLogSet: (Int) -> Unit,
    onLogAllSets: (Int) -> Unit,
    onCancelRestTimer: () -> Unit,
    onDismissRestTimer: () -> Unit,
    onTogglePauseSession: () -> Unit,
    onUpdateIntensityCategory: (ExerciseIntensityCategory) -> Unit,
    onUpdateExerciseRir: (Int, Int) -> Unit,
    onFinishExercise: (Int) -> Unit,
    onCompleteSession: () -> Unit,
    onCancel: () -> Unit,
    debugSurfaceOverride: String? = null,
) {
    var showDiscardDialog by remember { mutableStateOf(false) }
    var showFinishConfirmDialog by remember { mutableStateOf(false) }
    var showWorkoutDetailsSheet by remember { mutableStateOf(false) }
    var focusMode by remember { mutableStateOf(true) }
    var showExerciseFilterSheet by rememberSaveable(session.startedAtUtc) { mutableStateOf(false) }
    var pendingExerciseDeletionIndex by remember { mutableStateOf<Int?>(null) }
    var selectedEquipmentFilter by rememberSaveable(session.startedAtUtc) { mutableStateOf<String?>(null) }
    var selectedBodyRegionFilterKey by rememberSaveable(session.startedAtUtc) { mutableStateOf<String?>(null) }
    var selectedMuscleFilterKey by rememberSaveable(session.startedAtUtc) { mutableStateOf<String?>(null) }
    var selectedMuscleTargetBucketKey by rememberSaveable(session.startedAtUtc) { mutableStateOf<String?>(null) }
    var selectedMuscleTargetSubcategoryKey by rememberSaveable(session.startedAtUtc) { mutableStateOf<String?>(null) }

    LaunchedEffect(debugSurfaceOverride, session.startedAtUtc) {
        if (debugSurfaceOverride.isDebugActiveWorkoutDetailsSurface()) {
            showWorkoutDetailsSheet = true
        }
        if (debugSurfaceOverride.isDebugActiveSessionFiltersSurface()) {
            showExerciseFilterSheet = true
        }
    }

    LaunchedEffect(debugSurfaceOverride, selectedExerciseIndex, session.startedAtUtc) {
        if (debugSurfaceOverride.isDebugActiveWorkoutOverviewSurface() && selectedExerciseIndex != null) {
            onCloseExercise()
        }
    }

    val equipmentOptions = remember(session.exercises) { activeSessionEquipmentOptions(session) }
    val bodyRegionOptions = remember(session.exercises) { activeSessionBodyRegionFilterOptions(session) }
    val muscleFilterOptions = remember(session.exercises, exerciseDetailsById) {
        activeSessionMuscleFilterOptions(session, exerciseDetailsById)
    }
    val muscleTargetBucketOptions = remember(session.exercises, exerciseDetailsById) {
        activeSessionMuscleTargetBucketOptions(session, exerciseDetailsById)
    }
    val muscleTargetSubcategoryOptions = remember(session.exercises, exerciseDetailsById, selectedMuscleTargetBucketKey) {
        activeSessionMuscleTargetSubcategoryOptions(
            session = session,
            exerciseDetailsById = exerciseDetailsById,
            bucketKey = selectedMuscleTargetBucketKey,
        )
    }
    LaunchedEffect(session, selectedEquipmentFilter, selectedBodyRegionFilterKey, selectedMuscleFilterKey, selectedMuscleTargetBucketKey, selectedMuscleTargetSubcategoryKey) {
        selectedEquipmentFilter = resolveActiveSessionEquipmentFilter(
            session = session,
            equipmentFilter = selectedEquipmentFilter,
        )
        selectedBodyRegionFilterKey = resolveActiveSessionBodyRegionFilter(selectedBodyRegionFilterKey)?.key
        selectedMuscleFilterKey = resolveActiveSessionMuscleFilter(selectedMuscleFilterKey)?.key
        selectedMuscleTargetBucketKey = resolveActiveSessionMuscleTargetBucket(selectedMuscleTargetBucketKey)
        selectedMuscleTargetSubcategoryKey = resolveActiveSessionMuscleTargetSubcategory(selectedMuscleTargetSubcategoryKey)
    }
    if (allowCustomExercises && customExerciseDraft != null && !activeSessionAddExerciseVisible) {
        CustomExerciseEditorScreen(
            draft = customExerciseDraft,
            onBack = onCloseCustomExercise,
            onDraftChange = onCustomExerciseDraftChange,
            onNameChange = onCustomExerciseNameChange,
            onGenerate = onGenerateCustomExercise,
            onUseExistingExercise = onUseExistingExercise,
            onSave = onSaveCustomExercise,
        )
        return
    }
    if (activeSessionAddExerciseVisible) {
        ActiveSessionAddExerciseScreen(
            state = state,
            allowCustomExercises = allowCustomExercises,
            allowAiSearch = allowAiSearch,
            onBack = onCloseAddExercise,
            onOpenManualPicker = onOpenManualAddExercise,
            onOpenGeneratedPicker = onOpenGeneratedAddExercise,
            onToggleSearch = onToggleAddExerciseSearch,
            onQueryChange = onAddExerciseQueryChange,
            onToggleFavoritesOnly = onToggleAddExerciseFavoritesOnly,
            onToggleEquipmentFilter = onToggleAddExerciseEquipmentFilter,
            onToggleEquipmentLocationFilter = onToggleAddExerciseEquipmentLocationFilter,
            onToggleTargetMuscleFilter = onToggleAddExerciseTargetMuscleFilter,
            onTogglePrimeMoverFilter = onToggleAddExercisePrimeMoverFilter,
            onToggleFreshnessMuscleFilter = onToggleAddExerciseFreshnessMuscleFilter,
            onToggleMuscleTargetBucketFilter = onToggleAddExerciseMuscleTargetBucketFilter,
            onToggleMuscleTargetSubcategoryFilter = onToggleAddExerciseMuscleTargetSubcategoryFilter,
            onToggleRecommendationBiasFilter = onToggleAddExerciseRecommendationBiasFilter,
            onToggleLoggedHistoryFilter = onToggleAddExerciseLoggedHistoryFilter,
            onClearFilters = onClearAddExerciseFilters,
            onClearFreshnessMuscleFilters = onClearAddExerciseFreshnessMuscleFilters,
            onClearMuscleTargetFilters = onClearAddExerciseMuscleTargetFilters,
            onConfirmAdd = onAddExercises,
            onAddCustomExercise = onOpenCustomExercise,
            onCloseCustomExercise = onCloseCustomExercise,
            onCustomExerciseDraftChange = onCustomExerciseDraftChange,
            onCustomExerciseNameChange = onCustomExerciseNameChange,
            onGenerateCustomExercise = onGenerateCustomExercise,
            onUseExistingExercise = onUseExistingExercise,
            onSaveCustomExercise = onSaveCustomExercise,
            onAddExerciseToExistingTemplate = onAddExerciseToExistingTemplate,
            onCreateTemplateFromExercise = onCreateTemplateFromExercise,
            onAddGeneratedExercise = onAddGeneratedExercise,
            onPickAgainGeneratedExercise = onPickAgainGeneratedExercise,
            onPendingSelectionConsumed = onPendingSelectionConsumed,
            onShowDetail = onShowAddExerciseDetail,
            onRunAiSearch = onRunAiSearch,
            onClearAiSearch = onClearAiSearch,
        )
        return
    }
    val muscleTargetSummary = remember(session, exerciseDetailsById) {
        buildActiveWorkoutMuscleTargetCoverageSummary(
            session = session,
            exerciseDetailsById = exerciseDetailsById,
        )
    }
    val activeSessionWeeklyMuscleTargets = remember(state.weeklyMuscleTargets, state.profile) {
        state.weeklyMuscleTargets ?: state.profile?.let { profile ->
            buildWeeklyMuscleTargetSummary(
                profile = profile,
                rows = emptyList(),
                exerciseDetailsById = emptyMap(),
            )
        }
    }
    val selectedExercise = selectedExerciseIndex?.let(session.exercises::getOrNull)
    if (selectedExercise != null) {
        SessionExerciseDetailScreen(
            exercise = selectedExercise,
            exerciseDetail = exerciseDetailsById[selectedExercise.exerciseId],
            performanceStats = state.activeExercisePerformanceStatsById[selectedExercise.exerciseId],
            targetRationale = state.activeExerciseTargetRationaleById[selectedExercise.exerciseId],
            muscleTargetSummary = muscleTargetSummary,
            weeklyMuscleTargets = activeSessionWeeklyMuscleTargets,
            activeBounty = state.activeBounty?.takeIf { it.exerciseId == selectedExercise.exerciseId },
            exerciseIndex = requireNotNull(selectedExerciseIndex),
            onBack = onCloseExercise,
            onShowExerciseDetail = { onShowExerciseDetail(selectedExercise.exerciseId) },
            onOpenExerciseHistory = { onOpenExerciseHistory(selectedExercise.exerciseId, selectedExercise.name) },
            onValueChange = onValueChange,
            onWorkUnitValueChange = onWorkUnitValueChange,
            onApplyWeightToNextIncompleteSet = onApplyWeightToNextIncompleteSet,
            onToggleComplete = onToggleComplete,
            onAddSet = onAddSet,
            onDeleteSet = onDeleteSet,
            onDeleteExercise = { exerciseIndexToDelete ->
                onDeleteExercise(
                    exerciseIndexToDelete,
                    true,
                    selectedEquipmentFilter,
                    selectedBodyRegionFilterKey,
                    selectedMuscleFilterKey,
                    selectedMuscleTargetBucketKey,
                    selectedMuscleTargetSubcategoryKey,
                )
            },
            snackbarHostState = snackbarHostState,
            onLogSet = onLogSet,
            onLogAllSets = onLogAllSets,
            restTimer = state.restTimer?.takeIf { timer -> timer.exerciseId == selectedExercise.exerciseId },
            swipeCompleteEnabled = state.profile?.devSessionSetSwipeCompleteEnabled != false,
            onCancelRestTimer = onCancelRestTimer,
            onDismissRestTimer = onDismissRestTimer,
            onUpdateExerciseRir = onUpdateExerciseRir,
            onFinishExercise = onFinishExercise,
        )
        return
    }

    val elapsed by produceState(
        formatElapsedTime(session),
        session.startedAtUtc,
        session.isPaused,
        session.pausedAtUtc,
        session.accumulatedPausedSeconds,
    ) {
        while (true) {
            value = formatElapsedTime(session)
            delay(1000)
        }
    }
    val progressMetrics = activeWorkoutProgressMetrics(session)
    val muscleRefreshSummary = remember(session, exerciseDetailsById, trainingFreshness) {
        buildActiveWorkoutMuscleRefreshSummary(
            session = session,
            exerciseDetailsById = exerciseDetailsById,
            trainingFreshness = trainingFreshness,
        )
    }
    val freshnessAction = remember(session, exerciseDetailsById, muscleRefreshSummary) {
        buildActiveWorkoutFreshnessAction(
            session = session,
            summary = muscleRefreshSummary,
            exerciseDetailsById = exerciseDetailsById,
        )
    }
    val muscleTargetAction = remember(session, exerciseDetailsById, muscleTargetSummary) {
        buildActiveWorkoutMuscleTargetAction(
            session = session,
            summary = muscleTargetSummary,
            exerciseDetailsById = exerciseDetailsById,
        )
    }
    val haptics = LocalHapticFeedback.current
    val previousRefreshStateByKey = remember(session.startedAtUtc) { mutableStateMapOf<String, ActiveWorkoutMuscleRefreshState>() }
    val announcedRefreshByKey = remember(session.startedAtUtc) { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(session.startedAtUtc, muscleRefreshSummary.rows) {
        val newlyRefreshed = muscleRefreshSummary.rows.firstOrNull { row ->
            val wasPending = previousRefreshStateByKey[row.key] == ActiveWorkoutMuscleRefreshState.Pending
            val isFreshnessRelevant = row.freshnessStatus == TrainingFreshnessStatus.DueSoon ||
                row.freshnessStatus == TrainingFreshnessStatus.Overdue
            row.state == ActiveWorkoutMuscleRefreshState.Refreshed &&
                wasPending &&
                isFreshnessRelevant &&
                announcedRefreshByKey[row.key] != true
        }
        muscleRefreshSummary.rows.forEach { row ->
            previousRefreshStateByKey[row.key] = row.state
        }
        newlyRefreshed?.let { row ->
            announcedRefreshByKey[row.key] = true
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            snackbarHostState.showSnackbar(
                message = "${row.label} refreshed.",
                duration = SnackbarDuration.Short,
            )
        }
    }
    val completionFraction = if (progressMetrics.totalSets == 0) {
        0f
    } else {
        progressMetrics.completedSets / progressMetrics.totalSets.toFloat()
    }
    val selectedBodyRegionFilterLabel = resolveActiveSessionBodyRegionFilter(selectedBodyRegionFilterKey)?.label
    val selectedMuscleFilterLabel = resolveActiveSessionMuscleFilter(selectedMuscleFilterKey)?.label
    val selectedMuscleTargetLabel = libraryMuscleTargetFilterLabel(
        bucketKey = selectedMuscleTargetBucketKey,
        subcategoryKey = selectedMuscleTargetSubcategoryKey,
    ).takeIf { it.isNotBlank() }
    val orderedExercises = orderedSessionExercises(
        session = session,
        equipmentFilter = selectedEquipmentFilter,
        bodyRegionFilterKey = selectedBodyRegionFilterKey,
        muscleFilterKey = selectedMuscleFilterKey,
        muscleTargetBucketKey = selectedMuscleTargetBucketKey,
        muscleTargetSubcategoryKey = selectedMuscleTargetSubcategoryKey,
        exerciseDetailsById = exerciseDetailsById,
    )
    val shouldShowPickNextExercise = state.profile?.devPickNextExerciseEnabled == true
    val shouldShowFruitWorkoutBadges = state.profile?.devFruitExerciseIconsEnabled == true
    val untouchedExerciseCount = orderedExercises.count { (_, exercise) -> exercise.sets.none(SessionSet::completed) }
    val splitName = state.profile?.let { profile ->
        state.splitPrograms.firstOrNull { it.id == profile.splitProgramId }?.name
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            Button(
                onClick = { showFinishConfirmDialog = true },
                enabled = canFinishActiveSession(session.exercises.size),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            ) {
                Text("Finish Workout")
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .statusBarsPadding()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SessionMomentumHeader(
                    modifier = Modifier.padding(top = ACTIVE_SESSION_HEADER_TOP_PADDING),
                    elapsed = elapsed,
                    isPaused = session.isPaused,
                    focusMode = focusMode,
                    progressMetrics = progressMetrics,
                    completionFraction = completionFraction,
                    onTogglePause = onTogglePauseSession,
                    onToggleFocus = { focusMode = !focusMode },
                    onExitWorkout = { showDiscardDialog = true },
                    onOpenWorkoutDetails = { showWorkoutDetailsSheet = true },
                    equipmentFilterLabel = selectedEquipmentFilter,
                    bodyRegionFilterLabel = selectedBodyRegionFilterLabel,
                    muscleFilterLabel = selectedMuscleFilterLabel,
                    muscleTargetFilterLabel = selectedMuscleTargetLabel,
                    muscleTargetCueLabel = muscleTargetSummary.cueLabel,
                    onOpenFilters = { showExerciseFilterSheet = true },
                )
            }
            val activeEquipmentFilter = selectedEquipmentFilter
            val activeBodyRegionFilterLabel = selectedBodyRegionFilterLabel
            val activeMuscleFilterLabel = selectedMuscleFilterLabel
            val activeMuscleTargetFilterLabel = selectedMuscleTargetLabel
            state.activeBounty?.let { bounty ->
                item {
                    ActiveBountyCardStrip(bounty = bounty)
                }
            }
            if (activeEquipmentFilter != null || activeBodyRegionFilterLabel != null || activeMuscleFilterLabel != null || activeMuscleTargetFilterLabel != null) {
                item {
                    ActiveSessionFilterBanner(
                        equipment = activeEquipmentFilter,
                        bodyRegion = activeBodyRegionFilterLabel,
                        muscle = activeMuscleFilterLabel,
                        muscleTarget = activeMuscleTargetFilterLabel,
                        matchingExerciseCount = orderedExercises.size,
                        onClearEquipment = { selectedEquipmentFilter = null },
                        onClearBodyRegion = { selectedBodyRegionFilterKey = null },
                        onClearMuscle = { selectedMuscleFilterKey = null },
                        onClearMuscleTarget = {
                            selectedMuscleTargetBucketKey = null
                            selectedMuscleTargetSubcategoryKey = null
                        },
                        onClearAll = {
                            selectedEquipmentFilter = null
                            selectedBodyRegionFilterKey = null
                            selectedMuscleFilterKey = null
                            selectedMuscleTargetBucketKey = null
                            selectedMuscleTargetSubcategoryKey = null
                        },
                    )
                }
            }
            if (!focusMode) {
                muscleTargetAction?.let { action ->
                    item {
                        ActiveWorkoutMuscleTargetActionStrip(
                            action = action,
                            onAction = {
                                when (action.type) {
                                    ActiveWorkoutMuscleTargetActionType.OpenExercise -> {
                                        action.exerciseIndex?.let(onOpenExercise)
                                    }
                                    ActiveWorkoutMuscleTargetActionType.OpenFilteredPicker -> {
                                        onOpenMuscleTargetPicker(action.bucketKey, action.subcategoryKey)
                                    }
                                }
                            },
                        )
                    }
                }
                freshnessAction?.let { action ->
                    item {
                        ActiveWorkoutFreshnessActionStrip(
                            action = action,
                            onAction = {
                                when (action.type) {
                                    ActiveWorkoutFreshnessActionType.OpenExercise -> {
                                        action.exerciseIndex?.let(onOpenExercise)
                                    }
                                    ActiveWorkoutFreshnessActionType.OpenFilteredPicker -> {
                                        onOpenFreshnessTargetPicker(action.muscleKey, action.muscleLabel)
                                    }
                                }
                            },
                        )
                    }
                }
            }
            if (orderedExercises.isEmpty() && (activeEquipmentFilter != null || activeBodyRegionFilterLabel != null || activeMuscleFilterLabel != null || activeMuscleTargetFilterLabel != null)) {
                item {
                    FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
                        Text(
                            "No exercises match the current filters.",
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(
                items = orderedExercises,
                key = { orderedExercise -> "${orderedExercise.index}:${orderedExercise.value.exerciseId}" },
            ) { orderedExercise ->
                val exerciseIndex = orderedExercise.index
                val exercise = orderedExercise.value
                SessionExerciseRow(
                    exercise = exercise,
                    fruitIconsEnabled = shouldShowFruitWorkoutBadges,
                    recommendationBias = state.recommendationBiasByExerciseId[exercise.exerciseId] ?: RecommendationBias.Neutral,
                    onOpen = { onOpenExercise(exerciseIndex) },
                    onShowDetail = { onShowExerciseDetail(exercise.exerciseId) },
                    onDelete = { pendingExerciseDeletionIndex = exerciseIndex },
                )
            }
            item {
                AddExerciseCallToAction(onAddExercise = onOpenAddExercise)
            }
            if (!focusMode && shouldShowPickNextExercise) {
                item {
                    PickNextExerciseCallToAction(
                        untouchedExerciseCount = untouchedExerciseCount,
                        smartTargetMuscle = state.profile?.smartPickerTargetMuscle,
                        onPickNextExercise = {
                            onPickNextExercise(
                                selectedEquipmentFilter,
                                selectedBodyRegionFilterKey,
                                selectedMuscleFilterKey,
                                selectedMuscleTargetBucketKey,
                                selectedMuscleTargetSubcategoryKey,
                            )
                        },
                    )
                }
            }
            item { Spacer(modifier = Modifier.height(96.dp)) }
        }
    }

    if (showFinishConfirmDialog) {
        val skippedSets = progressMetrics.totalSets - progressMetrics.completedSets
        val finishMessage = if (skippedSets > 0) {
            "You have $skippedSets incomplete set${if (skippedSets == 1) "" else "s"}. Are you sure you want to finish?"
        } else {
            "Are you sure you want to finish this workout?"
        }
        ConfirmActionDialog(
            title = "Finish workout?",
            message = finishMessage,
            confirmLabel = "Finish",
            onDismiss = { showFinishConfirmDialog = false },
            onConfirm = {
                showFinishConfirmDialog = false
                onCompleteSession()
            },
        )
    }

    if (showDiscardDialog) {
        ConfirmActionDialog(
            title = "Abandon workout?",
            message = "Leaving now can lose progress. The latest abandoned workout will be saved under Today so you can restore it later.",
            confirmLabel = "Abandon workout",
            onDismiss = { showDiscardDialog = false },
            onConfirm = {
                showDiscardDialog = false
                onCancel()
            },
        )
    }

    if (showWorkoutDetailsSheet) {
        ActiveWorkoutDetailsSheet(
            session = session,
            exerciseDetailsById = exerciseDetailsById,
            trainingFreshness = trainingFreshness,
            muscleTargetSummary = muscleTargetSummary,
            muscleTargetAction = muscleTargetAction,
            weeklyMuscleTargets = activeSessionWeeklyMuscleTargets,
            splitName = splitName,
            elapsed = elapsed,
            isPaused = session.isPaused,
            progressMetrics = progressMetrics,
            onUpdateIntensityCategory = onUpdateIntensityCategory,
            onOpenExercise = { index ->
                showWorkoutDetailsSheet = false
                onOpenExercise(index)
            },
            onOpenMuscleTargetPicker = { bucketKey, subcategoryKey ->
                showWorkoutDetailsSheet = false
                onOpenMuscleTargetPicker(bucketKey, subcategoryKey)
            },
            forceExpanded = debugSurfaceOverride.isDebugActiveWorkoutDetailsSurface(),
            onDismiss = { showWorkoutDetailsSheet = false },
        )
    }

    if (showExerciseFilterSheet) {
        ActiveSessionFiltersSheet(
            selectedEquipment = selectedEquipmentFilter,
            equipmentOptions = equipmentOptions,
            selectedBodyRegionKey = selectedBodyRegionFilterKey,
            bodyRegionOptions = bodyRegionOptions,
            selectedMuscleKey = selectedMuscleFilterKey,
            muscleOptions = muscleFilterOptions,
            selectedMuscleTargetBucketKey = selectedMuscleTargetBucketKey,
            selectedMuscleTargetSubcategoryKey = selectedMuscleTargetSubcategoryKey,
            muscleTargetBucketOptions = muscleTargetBucketOptions,
            muscleTargetSubcategoryOptions = muscleTargetSubcategoryOptions,
            onDismiss = { showExerciseFilterSheet = false },
            onSelectEquipment = { equipment ->
                selectedEquipmentFilter = if (selectedEquipmentFilter.equals(equipment, ignoreCase = true)) {
                    null
                } else {
                    equipment
                }
            },
            onClear = { selectedEquipmentFilter = null },
            onSelectBodyRegion = { bodyRegionKey ->
                selectedBodyRegionFilterKey = if (selectedBodyRegionFilterKey.equals(bodyRegionKey, ignoreCase = true)) {
                    null
                } else {
                    bodyRegionKey
                }
            },
            onClearBodyRegion = { selectedBodyRegionFilterKey = null },
            onSelectMuscle = { muscleKey ->
                selectedMuscleFilterKey = if (selectedMuscleFilterKey.equals(muscleKey, ignoreCase = true)) {
                    null
                } else {
                    muscleKey
                }
            },
            onClearMuscle = { selectedMuscleFilterKey = null },
            onSelectMuscleTargetBucket = { bucketKey ->
                selectedMuscleTargetBucketKey = if (selectedMuscleTargetBucketKey.equals(bucketKey, ignoreCase = true)) {
                    null
                } else {
                    bucketKey
                }
                selectedMuscleTargetSubcategoryKey = null
            },
            onClearMuscleTargetBucket = {
                selectedMuscleTargetBucketKey = null
                selectedMuscleTargetSubcategoryKey = null
            },
            onSelectMuscleTargetSubcategory = { subcategoryKey ->
                selectedMuscleTargetSubcategoryKey = if (selectedMuscleTargetSubcategoryKey.equals(subcategoryKey, ignoreCase = true)) {
                    null
                } else {
                    subcategoryKey
                }
            },
            onClearMuscleTargetSubcategory = { selectedMuscleTargetSubcategoryKey = null },
            onClearAll = {
                selectedEquipmentFilter = null
                selectedBodyRegionFilterKey = null
                selectedMuscleFilterKey = null
                selectedMuscleTargetBucketKey = null
                selectedMuscleTargetSubcategoryKey = null
            },
        )
    }

    pendingExerciseDeletionIndex?.let { exerciseIndex ->
        session.exercises.getOrNull(exerciseIndex)?.let { exercise ->
            val exerciseCompletedSets = exercise.sets.count { it.completed }
            val deleteMessage = if (exerciseCompletedSets > 0) {
                "This removes ${exercise.name} and its $exerciseCompletedSets logged set${if (exerciseCompletedSets == 1) "" else "s"} from the workout."
            } else {
                "This removes ${exercise.name} from the workout."
            }
            ConfirmActionDialog(
                title = "Delete exercise?",
                message = deleteMessage,
                confirmLabel = "Delete exercise",
                onDismiss = { pendingExerciseDeletionIndex = null },
                onConfirm = {
                    pendingExerciseDeletionIndex = null
                    onDeleteExercise(exerciseIndex, false, null, null, null, null, null)
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveSessionFilterBanner(
    equipment: String?,
    bodyRegion: String?,
    muscle: String?,
    muscleTarget: String?,
    matchingExerciseCount: Int,
    onClearEquipment: () -> Unit,
    onClearBodyRegion: () -> Unit,
    onClearMuscle: () -> Unit,
    onClearMuscleTarget: () -> Unit,
    onClearAll: () -> Unit,
) {
    FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Filtered exercises", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    equipment?.let {
                        MiniTag("Equipment: $it")
                    }
                    bodyRegion?.let {
                        MiniTag("Area: $it")
                    }
                    muscle?.let {
                        MiniTag("Muscle: $it")
                    }
                    muscleTarget?.let {
                        MiniTag("Target: $it")
                    }
                }
                Text(
                    "$matchingExerciseCount exercise${if (matchingExerciseCount == 1) "" else "s"} match.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    equipment?.let {
                        TextButton(onClick = onClearEquipment, modifier = Modifier.height(32.dp)) {
                            Text("Clear equipment")
                        }
                    }
                    bodyRegion?.let {
                        TextButton(onClick = onClearBodyRegion, modifier = Modifier.height(32.dp)) {
                            Text("Clear area")
                        }
                    }
                    muscle?.let {
                        TextButton(onClick = onClearMuscle, modifier = Modifier.height(32.dp)) {
                            Text("Clear muscle")
                        }
                    }
                    muscleTarget?.let {
                        TextButton(onClick = onClearMuscleTarget, modifier = Modifier.height(32.dp)) {
                            Text("Clear target")
                        }
                    }
                }
            }
            TextButton(onClick = onClearAll) {
                Text("Show all")
            }
        }
    }
}

private fun activeSessionFilterSummaryLabel(equipment: String?, bodyRegion: String?, muscle: String?, muscleTarget: String?): String? {
    return listOfNotNull(equipment, bodyRegion, muscle, muscleTarget).takeIf { it.isNotEmpty() }?.joinToString(" and ")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveWorkoutMuscleTargetActionStrip(
    action: ActiveWorkoutMuscleTargetAction,
    onAction: () -> Unit,
) {
    val accent = weeklyMuscleAccent(action.bucketKey)
    FeatureCard(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        border = BorderStroke(1.dp, accent.start.copy(alpha = 0.26f)),
        accentKey = "muscle target ${action.bucketKey} ${action.subcategoryKey.orEmpty()}",
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.glow.copy(alpha = 0.58f),
                            Color.Transparent,
                        ),
                    ),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${action.title}. ${action.body}. ${action.ctaLabel}"
                        stateDescription = action.targetLabel
                    }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = accent.start.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.18f else 0.12f),
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QueryStats,
                                contentDescription = null,
                                tint = accent.start,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniTag(
                                text = "Target balance",
                                accent = accent.start.copy(alpha = 0.16f),
                            )
                            MiniTag(
                                text = action.targetLabel,
                                accent = accent.start.copy(alpha = 0.16f),
                            )
                        }
                        Text(
                            action.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            action.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.start,
                        contentColor = accent.textOnAccent,
                    ),
                ) {
                    val icon = when (action.type) {
                        ActiveWorkoutMuscleTargetActionType.OpenExercise -> Icons.Rounded.FitnessCenter
                        ActiveWorkoutMuscleTargetActionType.OpenFilteredPicker -> Icons.Rounded.Search
                    }
                    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(action.ctaLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveWorkoutFreshnessActionStrip(
    action: ActiveWorkoutFreshnessAction,
    onAction: () -> Unit,
) {
    val accent = trainingFreshnessAccent(action.freshnessStatus)
    val statusLabel = when (action.freshnessStatus) {
        TrainingFreshnessStatus.Overdue -> "Past target"
        TrainingFreshnessStatus.DueSoon -> "Due soon"
        TrainingFreshnessStatus.Fresh -> "Fresh"
        TrainingFreshnessStatus.Untracked -> "Tracking"
    }
    FeatureCard(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
        border = BorderStroke(1.dp, accent.start.copy(alpha = 0.28f)),
        accentKey = "freshness gap ${action.muscleKey}",
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.glow.copy(alpha = 0.72f),
                            Color.Transparent,
                        ),
                    ),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics(mergeDescendants = true) {
                        contentDescription = "${action.title}. ${action.body}. ${action.ctaLabel}"
                        stateDescription = statusLabel
                    }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = accent.start.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.18f else 0.12f),
                    ) {
                        Box(
                            modifier = Modifier.size(42.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = accent.start,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            MiniTag(
                                text = "Freshness gap",
                                accent = accent.start.copy(alpha = 0.16f),
                            )
                            MiniTag(
                                text = statusLabel,
                                accent = accent.start.copy(alpha = 0.16f),
                            )
                        }
                        Text(
                            action.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            action.body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = onAction,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.start,
                        contentColor = accent.textOnAccent,
                    ),
                ) {
                    val icon = when (action.type) {
                        ActiveWorkoutFreshnessActionType.OpenExercise -> Icons.Rounded.FitnessCenter
                        ActiveWorkoutFreshnessActionType.OpenFilteredPicker -> Icons.Rounded.Search
                    }
                    Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(action.ctaLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun PickNextExerciseCallToAction(
    untouchedExerciseCount: Int,
    smartTargetMuscle: String?,
    onPickNextExercise: () -> Unit,
) {
    FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Need a starting point?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                if (untouchedExerciseCount > 0) {
                    smartTargetMuscle?.let { target ->
                        "$untouchedExerciseCount untouched exercise${if (untouchedExerciseCount == 1) "" else "s"} left. This fronts the ones that best hit $target so you can attack it before fatigue. If today's plan does not cover it, the picker falls back automatically."
                    } ?: "$untouchedExerciseCount untouched exercise${if (untouchedExerciseCount == 1) "" else "s"} left. Save a muscle target in Profile to make this smart. Until then it falls back to the normal untouched picker."
                } else {
                    "Every exercise has already been started. Pick one from the list to continue logging."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onPickNextExercise,
                enabled = untouchedExerciseCount > 0,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(imageVector = Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Pick Next Exercise")
            }
        }
    }
}

@Composable
private fun AddExerciseCallToAction(onAddExercise: () -> Unit) {
    FeatureCard(
        modifier = Modifier.clickable(onClick = onAddExercise),
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("+", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("+ Add Exercise", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Browse the existing library first, then create a custom exercise only if you need one.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(imageVector = Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomExerciseEditorScreen(
    draft: CustomExerciseDraft,
    onBack: () -> Unit,
    onDraftChange: (CustomExerciseDraft) -> Unit,
    onNameChange: (String) -> Unit,
    onGenerate: () -> Unit,
    onUseExistingExercise: (ExerciseSummary) -> Unit,
    onSave: () -> Unit,
) {
    ProtectWorkInProgressBackGesture()
    val context = LocalContext.current
    val credentials = remember(context) { dev.toastlabs.toastlift.data.GeminiSearchCredentials(context) }
    val requiresOwnKey = dev.toastlabs.toastlift.BuildConfig.BUILD_TYPE == "zstore"
    var showKeyDialog by remember { mutableStateOf(false) }
    var runAfterKeySave by remember { mutableStateOf(false) }
    val startGenerate = {
        if (requiresOwnKey && !credentials.isSaved()) {
            runAfterKeySave = true
            showKeyDialog = true
        } else {
            onGenerate()
        }
    }
    if (showKeyDialog) {
        GeminiApiKeyDialog(
            credentials = credentials,
            description = "AI exercise generation sends the exercise name and exercise taxonomy to Google Gemini. Your key is stored privately on this device and kept across app updates.",
            confirmLabel = if (runAfterKeySave) "Save and generate" else "Save",
            onDismiss = { showKeyDialog = false },
            onSaved = {
                showKeyDialog = false
                if (runAfterKeySave) onGenerate()
            },
            onCleared = { showKeyDialog = false },
        )
    }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Row(
                modifier = Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Back to workout")
                }
                Text("Custom Exercise", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.width(48.dp))
            }
        },
        bottomBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = startGenerate,
                    enabled = draft.name.isNotBlank() && !draft.isGenerating && !draft.isSaving,
                    modifier = Modifier.weight(1f),
                ) {
                    if (draft.isGenerating) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(imageVector = Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (draft.generatedWithAi) "Regenerate" else "Generate")
                }
                Button(
                    onClick = onSave,
                    enabled = !draft.isSaving,
                    modifier = Modifier.weight(1f),
                ) {
                    if (draft.isSaving) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Save")
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Name", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = draft.name,
                        onValueChange = onNameChange,
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Exercise name") },
                        placeholder = { Text("Hammerstrength Incline Chest Press") },
                    )
                    Text(
                        "Start with the exercise name, then use AI to draft the rest. You can still edit everything before saving.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (requiresOwnKey && !draft.isGenerating) {
                        TextButton(onClick = { runAfterKeySave = false; showKeyDialog = true }) {
                            Text("Set or change Gemini key")
                        }
                    }
                }
            }

            if (!requiresOwnKey) {
                FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
                    val selectedModel = customExerciseAiModelOptionForId(draft.aiModelId)
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Model Selection", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        SettingsDropdownRow(
                            label = "Model",
                            selected = selectedModel,
                            options = customExerciseAiModelOptions,
                            onSelect = { option ->
                                onDraftChange(
                                    draft.copy(
                                        aiModelId = option.id,
                                        generatedWithAi = false,
                                        generationReport = null,
                                        errorMessage = null,
                                    ),
                                )
                            },
                            supportingText = "Defaults to the Profile dev model for this draft. Changes here apply only to this custom exercise.",
                        )
                    }
                }
            }

            if (draft.errorMessage != null) {
                FeatureCard(containerColor = emberAccent.glow.copy(alpha = 0.22f)) {
                    Text(
                        draft.errorMessage,
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            if (draft.existingMatches.isNotEmpty()) {
                FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Close Matches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Use an existing exercise if one already describes what you’re about to add.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        draft.existingMatches.forEach { exercise ->
                            ExistingExerciseMatchCard(
                                exercise = exercise,
                                onUseExisting = { onUseExistingExercise(exercise) },
                            )
                        }
                    }
                }
            }

            CustomExerciseSection(title = "Basics") {
                DraftField(
                    label = "Difficulty",
                    value = draft.difficultyLevel,
                    onValueChange = { onDraftChange(draft.copy(difficultyLevel = it)) },
                    supporting = optionHint("Options", draft.taxonomy.difficultyLevels),
                )
                DraftField(
                    label = "Body Region",
                    value = draft.bodyRegion,
                    onValueChange = { onDraftChange(draft.copy(bodyRegion = it)) },
                    supporting = optionHint("Options", draft.taxonomy.bodyRegions),
                )
                DraftField(
                    label = "Target Muscle Group",
                    value = draft.targetMuscleGroup,
                    onValueChange = { onDraftChange(draft.copy(targetMuscleGroup = it)) },
                    supporting = optionHint("Options", draft.taxonomy.targetMuscles),
                )
                DraftField(
                    label = "Prime Mover Muscle",
                    value = draft.primeMoverMuscle,
                    onValueChange = { onDraftChange(draft.copy(primeMoverMuscle = it)) },
                    supporting = optionHint("Existing", draft.taxonomy.primeMovers),
                )
                DraftField(label = "Secondary Muscle", value = draft.secondaryMuscle, onValueChange = { onDraftChange(draft.copy(secondaryMuscle = it)) })
                DraftField(label = "Tertiary Muscle", value = draft.tertiaryMuscle, onValueChange = { onDraftChange(draft.copy(tertiaryMuscle = it)) })
            }

            CustomExerciseSection(title = "Equipment") {
                DraftField(
                    label = "Primary Equipment",
                    value = draft.primaryEquipment,
                    onValueChange = { onDraftChange(draft.copy(primaryEquipment = it)) },
                    supporting = optionHint("Options", draft.taxonomy.equipmentOptions),
                )
                DraftField(
                    label = "Primary Item Count",
                    value = draft.primaryItemCount,
                    onValueChange = { onDraftChange(draft.copy(primaryItemCount = it)) },
                    keyboardType = KeyboardType.Number,
                )
                DraftField(
                    label = "Secondary Equipment",
                    value = draft.secondaryEquipment,
                    onValueChange = { onDraftChange(draft.copy(secondaryEquipment = it)) },
                    supporting = optionHint("Optional", draft.taxonomy.equipmentOptions),
                )
                DraftField(
                    label = "Secondary Item Count",
                    value = draft.secondaryItemCount,
                    onValueChange = { onDraftChange(draft.copy(secondaryItemCount = it)) },
                    keyboardType = KeyboardType.Number,
                )
            }

            CustomExerciseSection(title = "Movement") {
                DraftField(label = "Mechanics", value = draft.mechanics, onValueChange = { onDraftChange(draft.copy(mechanics = it)) }, supporting = optionHint("Options", draft.taxonomy.mechanicsOptions))
                DraftField(label = "Laterality", value = draft.laterality, onValueChange = { onDraftChange(draft.copy(laterality = it)) }, supporting = optionHint("Options", draft.taxonomy.lateralityOptions))
                DraftField(label = "Posture", value = draft.posture, onValueChange = { onDraftChange(draft.copy(posture = it)) }, supporting = optionHint("Examples", draft.taxonomy.postures))
                DraftField(label = "Force Type", value = draft.forceType, onValueChange = { onDraftChange(draft.copy(forceType = it)) }, supporting = optionHint("Options", draft.taxonomy.forceTypeOptions))
                DraftField(label = "Classification", value = draft.classification, onValueChange = { onDraftChange(draft.copy(classification = it)) }, supporting = optionHint("Options", draft.taxonomy.classificationOptions))
                DraftField(label = "Movement Patterns", value = draft.movementPatternsInput, onValueChange = { onDraftChange(draft.copy(movementPatternsInput = it)) }, supporting = optionHint("Comma separated", draft.taxonomy.movementPatternOptions))
                DraftField(label = "Planes Of Motion", value = draft.planesOfMotionInput, onValueChange = { onDraftChange(draft.copy(planesOfMotionInput = it)) }, supporting = optionHint("Comma separated", draft.taxonomy.planeOfMotionOptions))
            }

            CustomExerciseSection(title = "Technical") {
                DraftField(label = "Arm Usage", value = draft.armUsage, onValueChange = { onDraftChange(draft.copy(armUsage = it)) }, supporting = optionHint("Options", draft.taxonomy.armUsageOptions))
                DraftField(label = "Arm Pattern", value = draft.armPattern, onValueChange = { onDraftChange(draft.copy(armPattern = it)) }, supporting = optionHint("Options", draft.taxonomy.armPatternOptions))
                DraftField(label = "Grip", value = draft.grip, onValueChange = { onDraftChange(draft.copy(grip = it)) }, supporting = optionHint("Examples", draft.taxonomy.gripOptions))
                DraftField(label = "Load Position Ending", value = draft.loadPositionEnding, onValueChange = { onDraftChange(draft.copy(loadPositionEnding = it)) }, supporting = optionHint("Examples", draft.taxonomy.loadPositionOptions))
                DraftField(label = "Leg Pattern", value = draft.legPattern, onValueChange = { onDraftChange(draft.copy(legPattern = it)) }, supporting = optionHint("Options", draft.taxonomy.legPatternOptions))
                DraftField(label = "Foot Elevation", value = draft.footElevation, onValueChange = { onDraftChange(draft.copy(footElevation = it)) }, supporting = optionHint("Examples", draft.taxonomy.footElevationOptions))
                DraftField(label = "Combination Type", value = draft.combinationType, onValueChange = { onDraftChange(draft.copy(combinationType = it)) }, supporting = optionHint("Options", draft.taxonomy.combinationTypeOptions))
            }

            CustomExerciseSection(title = "Links And Aliases") {
                DraftField(label = "Short Demo Label", value = draft.shortDemoLabel, onValueChange = { onDraftChange(draft.copy(shortDemoLabel = it)) })
                DraftField(label = "Short Demo URL", value = draft.shortDemoUrl, onValueChange = { onDraftChange(draft.copy(shortDemoUrl = it)) }, keyboardType = KeyboardType.Uri)
                DraftField(label = "In-Depth Label", value = draft.inDepthLabel, onValueChange = { onDraftChange(draft.copy(inDepthLabel = it)) })
                DraftField(label = "In-Depth URL", value = draft.inDepthUrl, onValueChange = { onDraftChange(draft.copy(inDepthUrl = it)) }, keyboardType = KeyboardType.Uri)
                DraftField(label = "Synonyms", value = draft.synonymsInput, onValueChange = { onDraftChange(draft.copy(synonymsInput = it)) }, supporting = "Comma separated aliases")
            }

            draft.generationReport?.let { report ->
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
                CustomExerciseGenerationReportSection(report = report)
            }

            Spacer(modifier = Modifier.height(96.dp))
        }
    }
}

@Composable
private fun ExistingExerciseMatchCard(
    exercise: ExerciseSummary,
    onUseExisting: () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(exercise.name, fontWeight = FontWeight.Bold)
                Text(
                    "${exercise.targetMuscleGroup} • ${exercise.equipment}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Button(onClick = onUseExisting) {
                Text("Use")
            }
        }
    }
}

@Composable
private fun CustomExerciseSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                content()
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomExerciseGenerationReportSection(report: CustomExerciseGenerationReport) {
    val context = LocalContext.current
    val clipboardText = remember(report) { formatCustomExerciseGenerationReportForClipboard(report) }
    val usage = report.tokenUsage
    FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("AI Generation Report", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Read-only provider response details for external analysis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("Custom exercise AI generation report", clipboardText))
                        Toast.makeText(context, "AI generation report copied.", Toast.LENGTH_SHORT).show()
                    },
                ) {
                    Text("Copy")
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                GenerationReportPill(label = "Provider", value = report.providerLabel)
                GenerationReportPill(label = "Model", value = report.model)
                GenerationReportPill(label = "Prompt", value = report.promptVersion)
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GenerationReportRow("Endpoint", report.endpoint ?: "Not returned")
                GenerationReportRow("Input tokens", usage?.inputTokens?.toString() ?: "Not returned")
                GenerationReportRow("Output tokens", usage?.outputTokens?.toString() ?: "Not returned")
                GenerationReportRow("Cached input tokens", usage?.cachedInputTokens?.toString() ?: "Not returned")
                GenerationReportRow("Reasoning tokens", usage?.reasoningTokens?.toString() ?: "Not returned")
                GenerationReportRow("Total tokens", usage?.totalTokens?.toString() ?: "Not returned")
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                GenerationReportRow("Cost source", usage?.costSource ?: "Not returned")
                GenerationReportRow("Input USD cost", formatGenerationUsd(usage?.inputCostUsd))
                GenerationReportRow("Output USD cost", formatGenerationUsd(usage?.outputCostUsd))
                GenerationReportRow("Cached input USD cost", formatGenerationUsd(usage?.cachedInputCostUsd))
                GenerationReportRow("Total token USD cost", formatGenerationUsd(usage?.totalCostUsd))
            }

            if (!usage?.rawUsageJson.isNullOrBlank()) {
                GenerationReportCodeBlock(title = "Raw usage JSON", text = usage?.rawUsageJson.orEmpty())
            }

            GenerationReportCodeBlock(
                title = "Model response",
                text = report.prettyModelResponse.ifBlank { report.rawModelResponse },
            )
        }
    }
}

@Composable
private fun GenerationReportPill(label: String, value: String) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.14f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun GenerationReportRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            modifier = Modifier.widthIn(min = 116.dp, max = 152.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun GenerationReportCodeBlock(title: String, text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)),
        ) {
            SelectionContainer {
                Text(
                    text = text,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = MonoFamily,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

private fun formatGenerationUsd(value: Double?): String {
    return value?.let { String.format(Locale.US, "USD $%.6f", it) } ?: "Not returned"
}

@Composable
private fun DraftField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    supporting: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Next),
        supportingText = supporting?.let { { Text(it) } },
        singleLine = keyboardType != KeyboardType.Text,
    )
}

private fun optionHint(label: String, options: List<String>, limit: Int = 6): String {
    if (options.isEmpty()) return ""
    val preview = options.take(limit).joinToString(", ")
    val suffix = if (options.size > limit) ", …" else ""
    return "$label: $preview$suffix"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SessionMomentumHeader(
    modifier: Modifier = Modifier,
    elapsed: String,
    isPaused: Boolean,
    focusMode: Boolean,
    progressMetrics: ActiveWorkoutProgressMetrics,
    completionFraction: Float,
    onTogglePause: () -> Unit,
    onToggleFocus: () -> Unit,
    onExitWorkout: () -> Unit,
    onOpenWorkoutDetails: () -> Unit,
    equipmentFilterLabel: String?,
    bodyRegionFilterLabel: String?,
    muscleFilterLabel: String?,
    muscleTargetFilterLabel: String?,
    muscleTargetCueLabel: String?,
    onOpenFilters: () -> Unit,
) {
    val activeFilterLabel = activeSessionFilterSummaryLabel(
        equipment = equipmentFilterLabel,
        bodyRegion = bodyRegionFilterLabel,
        muscle = muscleFilterLabel,
        muscleTarget = muscleTargetFilterLabel,
    )
    FeatureCard(
        modifier = modifier
            .semantics {
                contentDescription = "Workout timer"
                role = Role.Button
                stateDescription = if (isPaused) "Paused" else "Running"
            }
            .clickable(onClick = onOpenWorkoutDetails),
        containerColor = MaterialTheme.colorScheme.surface,
        accentKey = "workout progress momentum",
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onOpenFilters) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = if (activeFilterLabel == null) {
                            "Filter exercises"
                        } else {
                            "Filter exercises, currently $activeFilterLabel"
                        },
                        tint = if (activeFilterLabel == null) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                    )
                }
                IconButton(onClick = onToggleFocus) {
                    Icon(
                        imageVector = if (focusMode) Icons.Rounded.CenterFocusWeak else Icons.Rounded.CenterFocusStrong,
                        contentDescription = if (focusMode) "Exit focus mode" else "Enter focus mode",
                        tint = if (focusMode) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onExitWorkout) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Exit workout")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = elapsed,
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                OutlinedButton(onClick = onTogglePause) {
                    Icon(
                        imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isPaused) "Resume" else "Pause")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                if (isPaused) {
                    MiniTag("Paused")
                }
                MiniTag(progressMetrics.exerciseProgressLabel)
                MiniTag(progressMetrics.setProgressLabel)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                MiniTag(progressMetrics.volumeLabel)
                bodyRegionFilterLabel?.let { MiniTag("Area: $it") }
                muscleTargetFilterLabel?.let { MiniTag("Target: $it") }
                muscleTargetCueLabel?.let { MiniTag(it) }
            }
            ProgressPill(
                current = progressMetrics.completedSets.coerceAtMost(progressMetrics.totalSets),
                target = progressMetrics.totalSets.coerceAtLeast(1),
                label = if (completionFraction >= 0.66f) "Momentum" else "Workout flow",
                accent = if (LocalToastLiftIsDarkTheme.current) {
                    amethystAccent
                } else {
                    GlowAccent(
                        color = MaterialTheme.colorScheme.primary,
                        textOnAccent = MaterialTheme.colorScheme.onPrimary,
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ActiveSessionFiltersSheet(
    selectedEquipment: String?,
    equipmentOptions: List<String>,
    selectedBodyRegionKey: String?,
    bodyRegionOptions: List<ActiveSessionBodyRegionFilterOption>,
    selectedMuscleKey: String?,
    muscleOptions: List<ActiveSessionMuscleFilterOption>,
    selectedMuscleTargetBucketKey: String?,
    selectedMuscleTargetSubcategoryKey: String?,
    muscleTargetBucketOptions: List<ActiveSessionMuscleTargetFilterOption>,
    muscleTargetSubcategoryOptions: List<ActiveSessionMuscleTargetFilterOption>,
    onDismiss: () -> Unit,
    onSelectEquipment: (String) -> Unit,
    onClear: () -> Unit,
    onSelectBodyRegion: (String) -> Unit,
    onClearBodyRegion: () -> Unit,
    onSelectMuscle: (String) -> Unit,
    onClearMuscle: () -> Unit,
    onSelectMuscleTargetBucket: (String) -> Unit,
    onClearMuscleTargetBucket: () -> Unit,
    onSelectMuscleTargetSubcategory: (String) -> Unit,
    onClearMuscleTargetSubcategory: () -> Unit,
    onClearAll: () -> Unit,
) {
    val selectedBodyRegion = resolveActiveSessionBodyRegionFilter(selectedBodyRegionKey)
    val selectedMuscle = resolveActiveSessionMuscleFilter(selectedMuscleKey)
    val selectedMuscleTargetLabel = libraryMuscleTargetFilterLabel(
        bucketKey = selectedMuscleTargetBucketKey,
        subcategoryKey = selectedMuscleTargetSubcategoryKey,
    ).takeIf { it.isNotBlank() }
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("Exercise filters", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        "Filter the active workout list by equipment, body area, or muscle.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (selectedEquipment != null || selectedBodyRegion != null || selectedMuscle != null || selectedMuscleTargetLabel != null) {
                        TextButton(
                            onClick = onClearAll,
                            modifier = Modifier.align(Alignment.Start),
                        ) {
                            Text("Show all exercises")
                        }
                    }
                }
            }
            item {
                Text("Equipment", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ToastLiftFilterChip(
                        selected = selectedEquipment == null,
                        onClick = onClear,
                        label = { Text("All") },
                    )
                    equipmentOptions.forEach { equipment ->
                        ToastLiftFilterChip(
                            selected = selectedEquipment.equals(equipment, ignoreCase = true),
                            onClick = { onSelectEquipment(equipment) },
                            label = { Text(equipment) },
                        )
                    }
                }
            }
            item {
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
            }
            item {
                Text("Body area", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ToastLiftFilterChip(
                        selected = selectedBodyRegion == null,
                        onClick = onClearBodyRegion,
                        label = { Text("All") },
                    )
                    bodyRegionOptions.forEach { option ->
                        ToastLiftFilterChip(
                            selected = selectedBodyRegion?.key == option.key,
                            onClick = { onSelectBodyRegion(option.key) },
                            label = { Text("${option.label} ${option.matchingExerciseCount}") },
                        )
                    }
                }
            }
            item {
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
            }
            item {
                Text("Muscle target bucket", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ToastLiftFilterChip(
                        selected = selectedMuscleTargetBucketKey == null,
                        onClick = onClearMuscleTargetBucket,
                        label = { Text("All") },
                    )
                    muscleTargetBucketOptions.forEach { option ->
                        ToastLiftFilterChip(
                            selected = selectedMuscleTargetBucketKey == option.key,
                            onClick = { onSelectMuscleTargetBucket(option.key) },
                            label = { Text("${option.label} ${option.matchingExerciseCount}") },
                        )
                    }
                }
            }
            item {
                Text("Muscle target", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ToastLiftFilterChip(
                        selected = selectedMuscleTargetSubcategoryKey == null,
                        onClick = onClearMuscleTargetSubcategory,
                        label = { Text("All") },
                    )
                    muscleTargetSubcategoryOptions.forEach { option ->
                        ToastLiftFilterChip(
                            selected = selectedMuscleTargetSubcategoryKey == option.key,
                            onClick = { onSelectMuscleTargetSubcategory(option.key) },
                            label = { Text("${option.label} ${option.matchingExerciseCount}") },
                        )
                    }
                }
            }
            item {
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
            }
            item {
                Text("Freshness muscle", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ToastLiftFilterChip(
                        selected = selectedMuscle == null,
                        onClick = onClearMuscle,
                        label = { Text("All") },
                    )
                    muscleOptions.forEach { option ->
                        ToastLiftFilterChip(
                            selected = selectedMuscle?.key == option.key,
                            onClick = { onSelectMuscle(option.key) },
                            label = { Text("${option.label} ${option.matchingExerciseCount}") },
                        )
                    }
                }
            }
            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ActiveWorkoutDetailsSheet(
    session: ActiveSession,
    exerciseDetailsById: Map<Long, ExerciseDetail>,
    trainingFreshness: TrainingFreshnessSummary?,
    muscleTargetSummary: ActiveWorkoutMuscleTargetCoverageSummary,
    muscleTargetAction: ActiveWorkoutMuscleTargetAction?,
    weeklyMuscleTargets: WeeklyMuscleTargetSummary?,
    splitName: String?,
    elapsed: String,
    isPaused: Boolean,
    progressMetrics: ActiveWorkoutProgressMetrics,
    onUpdateIntensityCategory: (ExerciseIntensityCategory) -> Unit,
    onOpenExercise: (Int) -> Unit,
    onOpenMuscleTargetPicker: (String?, String?) -> Unit,
    forceExpanded: Boolean = false,
    onDismiss: () -> Unit,
) {
    val expectedVolume = activeSessionExpectedLoadVolume(session)
    val muscleRefreshSummary = remember(session, exerciseDetailsById, trainingFreshness) {
        buildActiveWorkoutMuscleRefreshSummary(
            session = session,
            exerciseDetailsById = exerciseDetailsById,
            trainingFreshness = trainingFreshness,
        )
    }
    val focusLabel = session.focusKey?.let { generatedWorkoutFocusDisplayName(it) }
    val splitDay = focusLabel?.let { label ->
        listOfNotNull(splitName, label).joinToString(" • ")
    }
    val startedLabel = runCatching {
        Instant.parse(session.startedAtUtc)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("MMM d, h:mm a"))
    }.getOrElse {
        session.startedAtUtc.replace("T", " ").removeSuffix("Z")
    }
    ToastLiftModalBottomSheet(
        onDismissRequest = onDismiss,
        skipPartiallyExpanded = forceExpanded,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("Workout details", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(session.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (session.subtitle.isNotBlank()) {
                Text(session.subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniTag(progressMetrics.exerciseProgressLabel)
                MiniTag(progressMetrics.setProgressLabel)
                MiniTag(progressMetrics.volumeLabel)
            }

            StatRail(
                items = listOf(
                    Triple("Elapsed", elapsed, if (isPaused) "paused" else "live"),
                    Triple("Plan", (session.estimatedMinutes ?: activeSessionFallbackEstimatedMinutes(session)).toString(), "target min"),
                    Triple(
                        "Avg Set Gap",
                        progressMetrics.averageTimeBetweenSetCompletionsSeconds?.let(::formatMinutesSecondsLong) ?: "-",
                        "between sets",
                    ),
                    Triple("Exercises", session.exercises.size.toString(), "in session"),
                ),
            )

            FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Plan snapshot", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    ActiveWorkoutDetailRow(label = "Workout name", value = session.title)
                    splitDay?.let { ActiveWorkoutDetailRow(label = "Split day", value = it) }
                    ActiveWorkoutDetailRow(label = "Expected reps", value = activeSessionExpectedRepSummary(session))
                    ActiveWorkoutDetailRow(
                        label = "Expected volume",
                        value = expectedVolume?.let(::formatVolume) ?: "Not enough weight targets yet",
                    )
                    WorkoutIntensityCategorySelector(
                        label = "Expected intensity",
                        selected = session.resolvedIntensityCategory(),
                        onSelect = onUpdateIntensityCategory,
                    )
                    session.sessionFormat?.takeIf { it.isNotBlank() }?.let {
                        ActiveWorkoutDetailRow(label = "Session format", value = it)
                    }
                    ActiveWorkoutDetailRow(label = "Started", value = startedLabel)
                    ActiveWorkoutDetailRow(
                        label = "Workout source",
                        value = session.origin.replaceFirstChar { it.uppercase() },
                    )
                }
            }

            ActiveWorkoutMuscleTargetOverviewCard(
                summary = muscleTargetSummary,
                action = muscleTargetAction,
                weeklyMuscleTargets = weeklyMuscleTargets,
                onAction = { action ->
                    when (action.type) {
                        ActiveWorkoutMuscleTargetActionType.OpenExercise -> {
                            action.exerciseIndex?.let(onOpenExercise)
                        }
                        ActiveWorkoutMuscleTargetActionType.OpenFilteredPicker -> {
                            onOpenMuscleTargetPicker(action.bucketKey, action.subcategoryKey)
                        }
                    }
                },
            )

            ActiveWorkoutMuscleRefreshCard(summary = muscleRefreshSummary)

            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Close")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveWorkoutMuscleTargetLiveCard(
    summary: ActiveWorkoutMuscleTargetCoverageSummary,
    weeklyMuscleTargets: WeeklyMuscleTargetSummary?,
    spotlightExercise: SessionExercise,
    spotlightExerciseDetail: ExerciseDetail?,
) {
    val weeklyGroupsByKey = remember(weeklyMuscleTargets) {
        weeklyMuscleTargets?.groupSummaries?.associateBy { it.key }.orEmpty()
    }
    val orderedBucketRows = remember(summary.bucketRows, weeklyGroupsByKey) {
        sortedActiveWorkoutMuscleTargetBucketRows(summary.bucketRows, weeklyGroupsByKey)
    }
    val spotlightRows = remember(spotlightExercise, spotlightExerciseDetail) {
        activeWorkoutMuscleTargetSpotlightRows(
            exercise = spotlightExercise,
            detail = spotlightExerciseDetail,
        )
    }
    val spotlightBucketKeys = remember(spotlightRows) {
        spotlightRows.mapTo(linkedSetOf()) { it.bucketKey }
    }
    val headline = when {
        spotlightRows.isNotEmpty() -> spotlightRows.take(3).joinToString(" + ") { it.label }
        else -> summary.balanceLabel
    }
    val subhead = when {
        spotlightRows.any { it.completedWeightedSets > 0.0 } ->
            "+${decimalString(spotlightRows.sumOf { it.completedWeightedSets })} weighted sets from logged work"
        spotlightRows.any { it.plannedWeightedSets > 0.0 } ->
            "${decimalString(spotlightRows.sumOf { it.plannedWeightedSets })} weighted sets planned here"
        else -> summary.cueLabel ?: summary.lens.label
    }
    val headerAccent = spotlightBucketKeys.firstOrNull()?.let { bucketKey -> weeklyMuscleAccent(bucketKey) } ?: momentumAccent
    FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LeadingBadge(
                    label = "MT",
                    accent = headerAccent,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Target Impact", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        weeklyMuscleTargets?.let { "This Week • ${weeklyMuscleTargetRangeLabel(it.range)}" } ?: summary.lens.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MiniTag(
                    weeklyMuscleTargets?.let { percentString(it.overallCompletionRatio.coerceIn(0.0, 1.0)) }
                        ?: "${summary.coveredBucketCount}/${summary.plannedBucketCount}",
                )
            }

            ActiveWorkoutMuscleTargetImpactHero(
                headline = headline,
                subhead = subhead,
                spotlightRows = spotlightRows,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                orderedBucketRows.forEach { row ->
                    ActiveWorkoutMuscleTargetBucketTile(
                        row = row,
                        weeklyGroup = weeklyGroupsByKey[row.key],
                        highlighted = row.key in spotlightBucketKeys,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (summary.cueLabel != null && spotlightRows.isEmpty()) {
                Text(
                    summary.cueLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

        }
    }
}

@Composable
private fun ActiveWorkoutMuscleTargetOverviewCard(
    summary: ActiveWorkoutMuscleTargetCoverageSummary,
    action: ActiveWorkoutMuscleTargetAction?,
    onAction: (ActiveWorkoutMuscleTargetAction) -> Unit,
    weeklyMuscleTargets: WeeklyMuscleTargetSummary?,
) {
    val weeklyGroupsByKey = remember(weeklyMuscleTargets) {
        weeklyMuscleTargets?.groupSummaries?.associateBy { it.key }.orEmpty()
    }
    val orderedBucketRows = remember(summary.bucketRows, weeklyGroupsByKey) {
        sortedActiveWorkoutMuscleTargetBucketRows(summary.bucketRows, weeklyGroupsByKey)
    }
    FeatureCard(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LeadingBadge(label = "MT", accent = momentumAccent)
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("Target Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        weeklyMuscleTargets?.let { "This Week • ${weeklyMuscleTargetRangeLabel(it.range)}" } ?: summary.lens.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                MiniTag(
                    weeklyMuscleTargets?.let { percentString(it.overallCompletionRatio.coerceIn(0.0, 1.0)) }
                        ?: "${summary.coveredBucketCount}/${summary.plannedBucketCount}",
                )
            }

            ActiveWorkoutMuscleTargetOverviewHero(summary)

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                orderedBucketRows.forEach { row ->
                    ActiveWorkoutMuscleTargetOverviewBucketSection(
                        row = row,
                        weeklyGroup = weeklyGroupsByKey[row.key],
                    )
                }
            }

            action?.let { targetAction ->
                ActiveWorkoutMuscleTargetActionCallout(
                    action = targetAction,
                    onAction = onAction,
                )
            }
        }
    }
}

@Composable
private fun ActiveWorkoutMuscleTargetOverviewHero(
    summary: ActiveWorkoutMuscleTargetCoverageSummary,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            summary.balanceLabel,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        summary.cueLabel?.let { cue ->
            Text(
                cue,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MiniTag("${summary.coveredBucketCount}/${summary.plannedBucketCount} covered")
            MiniTag(summary.lens.label)
        }
    }
}

@Composable
private fun ActiveWorkoutMuscleTargetOverviewBucketSection(
    row: ActiveWorkoutMuscleTargetBucketRow,
    weeklyGroup: WeeklyMuscleTargetGroupSummary?,
) {
    val weeklyMusclesByKey = remember(weeklyGroup) {
        weeklyGroup?.muscleSummaries?.associateBy { it.key }.orEmpty()
    }
    val sortedSubcategories = remember(row.subcategories, weeklyMusclesByKey) {
        sortedActiveWorkoutMuscleTargetSubcategoryRows(row.subcategories, weeklyMusclesByKey)
    }
    val weeklyProgress = activeWorkoutMuscleTargetWeeklyProgress(
        weeklyCompletedSets = weeklyGroup?.completedSets,
        weeklyTargetSets = weeklyGroup?.targetSets,
        activeCompletedWeightedSets = row.completedWeightedSets,
    )
    val progress = activeWorkoutMuscleTargetProgressFraction(
        rowProgressFraction = row.progressFraction,
        weeklyProgress = weeklyProgress,
    )
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        label = "activeWorkoutMuscleTargetOverviewBucket",
    )
    val accent = weeklyMuscleAccent(row.key)
    val shape = RoundedCornerShape(8.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f))
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f), shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent.start),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    row.label.removeSuffix(" Muscles"),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    activeWorkoutMuscleTargetProgressLabel(
                        state = row.state,
                        completedWeightedSets = row.completedWeightedSets,
                        plannedWeightedSets = row.plannedWeightedSets,
                        weeklyProgress = weeklyProgress,
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        ActiveWorkoutMuscleTargetOverviewProgressBar(
            progress = animatedProgress,
            accent = accent,
            height = 6.dp,
        )
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            sortedSubcategories.forEach { subcategory ->
                ActiveWorkoutMuscleTargetOverviewSubcategoryRow(
                    row = subcategory,
                    weeklyMuscle = weeklyMusclesByKey[subcategory.key],
                    accent = accent,
                )
            }
        }
    }
}

@Composable
private fun ActiveWorkoutMuscleTargetOverviewSubcategoryRow(
    row: ActiveWorkoutMuscleTargetSubcategoryRow,
    weeklyMuscle: WeeklyMuscleTargetMuscleSummary?,
    accent: GlowAccent,
) {
    val weeklyProgress = activeWorkoutMuscleTargetWeeklyProgress(
        weeklyCompletedSets = weeklyMuscle?.completedSets,
        weeklyTargetSets = weeklyMuscle?.targetSets,
        activeCompletedWeightedSets = row.completedWeightedSets,
    )
    val progress = activeWorkoutMuscleTargetProgressFraction(
        rowProgressFraction = row.progressFraction,
        weeklyProgress = weeklyProgress,
    )
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        label = "activeWorkoutMuscleTargetOverviewSubcategory",
    )
    val expectedInCurrentWorkout = row.plannedWeightedSets > 0.0
    val shape = RoundedCornerShape(6.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(shape)
            .background(
                if (expectedInCurrentWorkout) {
                    accent.start.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.16f else 0.08f)
                } else {
                    Color.Transparent
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(if (expectedInCurrentWorkout) accent.start else Color.Transparent),
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 8.dp, top = 3.dp, bottom = 3.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (expectedInCurrentWorkout) "⭐ ${row.label}" else row.label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    activeWorkoutMuscleTargetProgressLabel(
                        state = row.state,
                        completedWeightedSets = row.completedWeightedSets,
                        plannedWeightedSets = row.plannedWeightedSets,
                        weeklyProgress = weeklyProgress,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                )
            }
            ActiveWorkoutMuscleTargetOverviewProgressBar(
                progress = animatedProgress,
                accent = accent,
                height = 4.dp,
            )
        }
    }
}

@Composable
private fun ActiveWorkoutMuscleTargetOverviewProgressBar(
    progress: Float,
    accent: GlowAccent,
    height: Dp,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .background(accent.start),
        )
    }
}

private fun activeWorkoutMuscleTargetProgressFraction(
    rowProgressFraction: Float,
    weeklyProgress: ActiveWorkoutMuscleTargetWeeklyProgress?,
): Float {
    return weeklyProgress?.progressFraction ?: rowProgressFraction.coerceIn(0f, 1f)
}

private fun activeWorkoutMuscleTargetProgressLabel(
    state: ActiveWorkoutMuscleTargetState,
    completedWeightedSets: Double,
    plannedWeightedSets: Double,
    weeklyProgress: ActiveWorkoutMuscleTargetWeeklyProgress?,
): String {
    weeklyProgress?.let { return it.label }
    return when (state) {
        ActiveWorkoutMuscleTargetState.NotPlanned -> "--"
        ActiveWorkoutMuscleTargetState.Planned,
        ActiveWorkoutMuscleTargetState.InProgress,
        ActiveWorkoutMuscleTargetState.Covered,
        ActiveWorkoutMuscleTargetState.OverCovered,
        -> "${decimalString(completedWeightedSets)} / ${decimalString(plannedWeightedSets)}"
    }
}

internal data class ActiveWorkoutMuscleTargetSpotlightRow(
    val key: String,
    val label: String,
    val bucketKey: String,
    val plannedWeightedSets: Double,
    val completedWeightedSets: Double,
    val progressFraction: Float,
)

internal fun activeWorkoutMuscleTargetSpotlightRows(
    exercise: SessionExercise?,
    detail: ExerciseDetail?,
): List<ActiveWorkoutMuscleTargetSpotlightRow> {
    if (exercise == null) return emptyList()
    val plannedSetCount = exercise.sets.size
    if (plannedSetCount <= 0) return emptyList()
    val completedSetCount = exercise.sets.count(SessionSet::completed)
    return resolveMuscleTargetContributions(exercise = exercise, detail = detail)
        .filter { contribution -> contribution.weight > 0.0 }
        .sortedWith(
            compareBy<dev.toastlabs.toastlift.data.MuscleTargetContribution> { contribution ->
                activeWorkoutMuscleTargetSpotlightPriority(contribution.subcategoryKey)
            }.thenByDescending { contribution -> contribution.weight }
                .thenBy { contribution -> contribution.subcategoryLabel },
        )
        .map { contribution ->
            val planned = plannedSetCount * contribution.weight
            val completed = completedSetCount * contribution.weight
            ActiveWorkoutMuscleTargetSpotlightRow(
                key = contribution.subcategoryKey,
                label = contribution.subcategoryLabel,
                bucketKey = contribution.bucketKey,
                plannedWeightedSets = planned,
                completedWeightedSets = completed,
                progressFraction = if (planned > 0.0) (completed / planned).coerceIn(0.0, 1.0).toFloat() else 0f,
            )
        }
}

private fun activeWorkoutMuscleTargetSpotlightPriority(key: String): Int {
    return when (key) {
        "chest" -> 0
        "back" -> 1
        "shoulders" -> 2
        "quadriceps" -> 3
        "hamstrings" -> 4
        "glutes" -> 5
        "triceps" -> 6
        "biceps" -> 7
        "lats" -> 8
        "upper_back" -> 9
        "front_delts" -> 10
        "side_delts" -> 11
        "rear_delts" -> 12
        else -> 20
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveWorkoutMuscleTargetImpactHero(
    headline: String,
    subhead: String,
    spotlightRows: List<ActiveWorkoutMuscleTargetSpotlightRow>,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                headline,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                subhead,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (spotlightRows.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                spotlightRows.take(5).forEach { row ->
                    ActiveWorkoutMuscleTargetImpactChip(row)
                }
            }
        }
    }
}

@Composable
private fun ActiveWorkoutMuscleTargetImpactChip(row: ActiveWorkoutMuscleTargetSpotlightRow) {
    val accent = weeklyMuscleAccent(row.bucketKey)
    val progress by animateFloatAsState(
        targetValue = row.progressFraction.coerceIn(0f, 1f),
        label = "activeWorkoutMuscleTargetImpactChip",
    )
    Column(
        modifier = Modifier
            .width(132.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(accent.glow.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.62f else 0.42f))
            .border(1.dp, accent.start.copy(alpha = 0.26f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accent.start),
            )
            Text(
                row.label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .background(accent.start),
            )
        }
        Text(
            "${decimalString(row.completedWeightedSets)} / ${decimalString(row.plannedWeightedSets)}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun ActiveWorkoutMuscleTargetBucketTile(
    row: ActiveWorkoutMuscleTargetBucketRow,
    weeklyGroup: WeeklyMuscleTargetGroupSummary?,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val weeklyProgress = activeWorkoutMuscleTargetWeeklyProgress(
        weeklyCompletedSets = weeklyGroup?.completedSets,
        weeklyTargetSets = weeklyGroup?.targetSets,
        activeCompletedWeightedSets = row.completedWeightedSets,
    )
    val targetProgress = if (weeklyProgress != null && row.state != ActiveWorkoutMuscleTargetState.NotPlanned) {
        weeklyProgress.progressFraction
    } else {
        row.progressFraction.coerceIn(0f, 1f)
    }
    val progress by animateFloatAsState(
        targetValue = targetProgress,
        label = "activeWorkoutMuscleTargetBucketTile",
    )
    val accent = weeklyMuscleAccent(row.key)
    val shape = RoundedCornerShape(8.dp)
    val title = row.label.removeSuffix(" Muscles")
    val valueLabel = weeklyProgress?.label ?: when (row.state) {
        ActiveWorkoutMuscleTargetState.NotPlanned -> "--"
        ActiveWorkoutMuscleTargetState.Planned,
        ActiveWorkoutMuscleTargetState.InProgress,
        ActiveWorkoutMuscleTargetState.Covered,
        ActiveWorkoutMuscleTargetState.OverCovered,
        -> "${decimalString(row.completedWeightedSets)} / ${decimalString(row.plannedWeightedSets)}"
    }
    val containerColor = if (highlighted) {
        accent.glow.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.7f else 0.42f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f)
    }
    Column(
        modifier = modifier
            .height(82.dp)
            .clip(shape)
            .background(containerColor)
            .border(
                width = 1.dp,
                color = if (highlighted) accent.start.copy(alpha = 0.36f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                shape = shape,
            )
            .padding(9.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .background(accent.start),
            )
        }
        Text(
            valueLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ActiveWorkoutMuscleTargetActionCallout(
    action: ActiveWorkoutMuscleTargetAction,
    onAction: (ActiveWorkoutMuscleTargetAction) -> Unit,
) {
    val accent = weeklyMuscleAccent(action.bucketKey)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(accent.glow.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.66f else 0.42f))
            .border(1.dp, accent.start.copy(alpha = 0.24f), RoundedCornerShape(8.dp))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = when (action.type) {
                ActiveWorkoutMuscleTargetActionType.OpenExercise -> Icons.Rounded.FitnessCenter
                ActiveWorkoutMuscleTargetActionType.OpenFilteredPicker -> Icons.Rounded.Search
            },
            contentDescription = null,
            tint = accent.start,
            modifier = Modifier.size(22.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                action.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                action.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Button(
            onClick = { onAction(action) },
            modifier = Modifier.width(126.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accent.start,
                contentColor = accent.textOnAccent,
            ),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Text(action.ctaLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

internal data class ActiveWorkoutMuscleTargetWeeklyProgress(
    val remainingSets: Double,
    val activeContributionSets: Double,
    val progressFraction: Float,
    val label: String,
)

internal fun activeWorkoutMuscleTargetWeeklyProgress(
    weeklyCompletedSets: Double?,
    weeklyTargetSets: Double?,
    activeCompletedWeightedSets: Double,
): ActiveWorkoutMuscleTargetWeeklyProgress? {
    if (weeklyCompletedSets == null || weeklyTargetSets == null) return null
    val safeCompleted = weeklyCompletedSets.coerceAtLeast(0.0)
    val safeTarget = weeklyTargetSets.coerceAtLeast(0.0)
    val activeContribution = activeCompletedWeightedSets.coerceAtLeast(0.0)
    val completedWithActive = safeCompleted + activeContribution
    val remaining = (safeTarget - completedWithActive).coerceAtLeast(0.0)
    val progress = if (safeTarget > 0.0) {
        (completedWithActive / safeTarget).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }
    return ActiveWorkoutMuscleTargetWeeklyProgress(
        remainingSets = remaining,
        activeContributionSets = activeContribution,
        progressFraction = progress,
        label = weeklyMuscleTargetRemainingLabel(
            completedSets = safeCompleted,
            targetSets = safeTarget,
            activeContributionSets = activeContribution,
        ),
    )
}

internal fun sortedActiveWorkoutMuscleTargetBucketRows(
    rows: List<ActiveWorkoutMuscleTargetBucketRow>,
    weeklyGroupsByKey: Map<String, WeeklyMuscleTargetGroupSummary>,
): List<ActiveWorkoutMuscleTargetBucketRow> {
    return rows.sortedWith(
        compareByDescending<ActiveWorkoutMuscleTargetBucketRow> { row ->
            activeWorkoutMuscleTargetWeeklyProgress(
                weeklyCompletedSets = weeklyGroupsByKey[row.key]?.completedSets,
                weeklyTargetSets = weeklyGroupsByKey[row.key]?.targetSets,
                activeCompletedWeightedSets = row.completedWeightedSets,
            )?.remainingSets ?: row.remainingPlannedWeightedSets
        }.thenBy { row -> row.label },
    )
}

internal fun sortedActiveWorkoutMuscleTargetSubcategoryRows(
    rows: List<ActiveWorkoutMuscleTargetSubcategoryRow>,
    weeklyMusclesByKey: Map<String, WeeklyMuscleTargetMuscleSummary>,
): List<ActiveWorkoutMuscleTargetSubcategoryRow> {
    return rows.sortedWith(
        compareByDescending<ActiveWorkoutMuscleTargetSubcategoryRow> { row ->
            activeWorkoutMuscleTargetWeeklyProgress(
                weeklyCompletedSets = weeklyMusclesByKey[row.key]?.completedSets,
                weeklyTargetSets = weeklyMusclesByKey[row.key]?.targetSets,
                activeCompletedWeightedSets = row.completedWeightedSets,
            )?.remainingSets ?: row.remainingPlannedWeightedSets
        }.thenBy { row -> row.label },
    )
}

internal fun weeklyMuscleTargetRemainingLabel(
    completedSets: Double,
    targetSets: Double,
    activeContributionSets: Double = 0.0,
): String {
    val contribution = activeContributionSets.coerceAtLeast(0.0)
    val label = "${decimalString((targetSets - completedSets - contribution).coerceAtLeast(0.0))} to go"
    return if (contribution > 0.0) {
        "$label • +${decimalString(contribution)} done"
    } else {
        label
    }
}

internal fun weeklyMuscleTargetOverageLabel(completedSets: Double, targetSets: Double): String? {
    val overage = (completedSets.coerceAtLeast(0.0) - targetSets.coerceAtLeast(0.0)).coerceAtLeast(0.0)
    return overage.takeIf { it > 0.0 }?.let { "${decimalString(it)} over" }
}

internal enum class ActiveWorkoutMuscleRefreshState {
    NotTargeted,
    Pending,
    Refreshed,
}

internal data class ActiveWorkoutMuscleRefreshRow(
    val key: String,
    val label: String,
    val family: TrainingFreshnessFamily,
    val expectedWeightedSets: Double,
    val completedWeightedSets: Double,
    val progressFraction: Float,
    val state: ActiveWorkoutMuscleRefreshState,
    val freshnessStatus: TrainingFreshnessStatus,
)

internal data class ActiveWorkoutMuscleRefreshSummary(
    val rows: List<ActiveWorkoutMuscleRefreshRow>,
) {
    val expectedCount: Int = rows.count { it.state != ActiveWorkoutMuscleRefreshState.NotTargeted }
    val refreshedCount: Int = rows.count { it.state == ActiveWorkoutMuscleRefreshState.Refreshed }
}

private data class ActiveWorkoutMuscleRefreshAccumulator(
    var expectedWeightedSets: Double = 0.0,
    var completedWeightedSets: Double = 0.0,
)

internal fun buildActiveWorkoutMuscleRefreshSummary(
    session: ActiveSession,
    exerciseDetailsById: Map<Long, ExerciseDetail>,
    trainingFreshness: TrainingFreshnessSummary?,
): ActiveWorkoutMuscleRefreshSummary {
    val accumulators = trainingFreshnessMuscleSlots()
        .associate { slot -> slot.key to ActiveWorkoutMuscleRefreshAccumulator() }
        .toMutableMap()

    session.exercises.forEach { exercise ->
        val expectedSetCount = exercise.sets.size
        val completedSetCount = exercise.sets.count(SessionSet::completed)
        val contributions = resolveTrainingFreshnessContributions(
            exercise = exercise,
            detail = exerciseDetailsById[exercise.exerciseId],
        )
        contributions.forEach { contribution ->
            accumulators[contribution.key]?.let { accumulator ->
                accumulator.expectedWeightedSets += expectedSetCount * contribution.weight
                accumulator.completedWeightedSets += completedSetCount * contribution.weight
            }
        }
    }

    val freshnessStatusByKey = trainingFreshness
        ?.muscleRows
        ?.associate { row -> row.key to row.status }
        .orEmpty()

    return ActiveWorkoutMuscleRefreshSummary(
        rows = trainingFreshnessMuscleSlots().map { slot ->
            val accumulator = accumulators.getValue(slot.key)
            val state = when {
                accumulator.expectedWeightedSets <= 0.0 -> ActiveWorkoutMuscleRefreshState.NotTargeted
                accumulator.completedWeightedSets >= TRAINING_FRESHNESS_MUSCLE_RESET_WEIGHTED_SETS -> ActiveWorkoutMuscleRefreshState.Refreshed
                else -> ActiveWorkoutMuscleRefreshState.Pending
            }
            ActiveWorkoutMuscleRefreshRow(
                key = slot.key,
                label = slot.label,
                family = slot.family,
                expectedWeightedSets = accumulator.expectedWeightedSets,
                completedWeightedSets = accumulator.completedWeightedSets,
                progressFraction = if (accumulator.expectedWeightedSets <= 0.0) {
                    0f
                } else {
                    (accumulator.completedWeightedSets / TRAINING_FRESHNESS_MUSCLE_RESET_WEIGHTED_SETS)
                        .toFloat()
                        .coerceIn(0f, 1f)
                },
                state = state,
                freshnessStatus = freshnessStatusByKey[slot.key] ?: TrainingFreshnessStatus.Untracked,
            )
        },
    )
}

internal fun filterActiveWorkoutMuscleRefreshRows(
    rows: List<ActiveWorkoutMuscleRefreshRow>,
    filter: TrainingFreshnessFilter,
): List<ActiveWorkoutMuscleRefreshRow> {
    return rows.filter { row ->
        when (filter) {
            TrainingFreshnessFilter.All -> true
            TrainingFreshnessFilter.Upper -> row.family == TrainingFreshnessFamily.Upper
            TrainingFreshnessFilter.Lower -> row.family == TrainingFreshnessFamily.Lower
            TrainingFreshnessFilter.Core -> row.family == TrainingFreshnessFamily.Core
            TrainingFreshnessFilter.Due -> row.freshnessStatus == TrainingFreshnessStatus.DueSoon ||
                row.freshnessStatus == TrainingFreshnessStatus.Overdue
            TrainingFreshnessFilter.Overdue -> row.freshnessStatus == TrainingFreshnessStatus.Overdue
        }
    }.sortedBy { row -> row.state == ActiveWorkoutMuscleRefreshState.NotTargeted }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveWorkoutMuscleRefreshCard(summary: ActiveWorkoutMuscleRefreshSummary) {
    var selectedFilterName by rememberSaveable { mutableStateOf(TrainingFreshnessFilter.All.name) }
    val selectedFilter = TrainingFreshnessFilter.entries.firstOrNull { it.name == selectedFilterName }
        ?: TrainingFreshnessFilter.All
    val filteredRows = remember(summary, selectedFilter) {
        filterActiveWorkoutMuscleRefreshRows(summary.rows, selectedFilter)
    }

    FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Muscle Refresh", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Training Freshness projection",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MiniTag("${summary.refreshedCount}/${summary.expectedCount}")
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TrainingFreshnessFilter.entries.forEach { option ->
                    ToastLiftFilterChip(
                        selected = selectedFilter == option,
                        onClick = { selectedFilterName = option.name },
                        label = { Text(option.label) },
                    )
                }
            }

            if (filteredRows.isEmpty()) {
                Text(
                    "No muscles match this filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    filteredRows.forEach { row ->
                        ActiveWorkoutMuscleRefreshBarRow(row = row)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveWorkoutMuscleRefreshBarRow(row: ActiveWorkoutMuscleRefreshRow) {
    val progress by animateFloatAsState(
        targetValue = row.progressFraction.coerceIn(0f, 1f),
        label = "activeWorkoutMuscleRefreshProgress",
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ActiveWorkoutMuscleRefreshBar(
            row = row,
            progress = progress,
            modifier = Modifier.weight(1f),
        )
        ActiveWorkoutFreshnessShield(row = row, modifier = Modifier.width(30.dp))
    }
}

@Composable
private fun ActiveWorkoutMuscleRefreshBar(
    row: ActiveWorkoutMuscleRefreshRow,
    progress: Float,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(5.dp)
    val trackColor = activeWorkoutMuscleRefreshTrackColor(row.state)
    val fillColor = activeWorkoutMuscleRefreshFillColor(row.state)
    val borderColor = activeWorkoutMuscleRefreshBorderColor(row.state)
    val trailingText = activeWorkoutMuscleRefreshTrailingText(row)

    Box(
        modifier = modifier
            .height(28.dp)
            .clip(shape)
            .background(trackColor)
            .border(1.dp, borderColor, shape),
    ) {
        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress)
                    .background(fillColor),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                row.label,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = activeWorkoutMuscleRefreshTextColor(row.state),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                trailingText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = activeWorkoutMuscleRefreshTextColor(row.state),
                maxLines = 1,
                softWrap = false,
            )
            if (row.state == ActiveWorkoutMuscleRefreshState.Refreshed) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = activeWorkoutMuscleRefreshTextColor(row.state),
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun ActiveWorkoutFreshnessShield(
    row: ActiveWorkoutMuscleRefreshRow,
    modifier: Modifier = Modifier,
) {
    val shieldLabel = activeWorkoutFreshnessShieldLabel(row.freshnessStatus)
    val context = LocalContext.current
    val shieldModifier = if (shieldLabel == null) {
        modifier.height(28.dp)
    } else {
        modifier
            .height(28.dp)
            .semantics {
                role = Role.Button
                contentDescription = "${row.label} $shieldLabel"
            }
            .clickable {
                Toast.makeText(context, "${row.label}: $shieldLabel", Toast.LENGTH_SHORT).show()
            }
    }
    Box(
        modifier = shieldModifier,
        contentAlignment = Alignment.Center,
    ) {
        if (shieldLabel != null) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = activeWorkoutFreshnessShieldColor(row),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun activeWorkoutMuscleRefreshTrackColor(state: ActiveWorkoutMuscleRefreshState): Color {
    return when (state) {
        ActiveWorkoutMuscleRefreshState.NotTargeted -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.46f)
        ActiveWorkoutMuscleRefreshState.Pending -> heatAccent.glow.copy(alpha = 0.42f)
        ActiveWorkoutMuscleRefreshState.Refreshed -> surgeAccent.glow.copy(alpha = 0.48f)
    }
}

@Composable
private fun activeWorkoutMuscleRefreshFillColor(state: ActiveWorkoutMuscleRefreshState): Color {
    return when (state) {
        ActiveWorkoutMuscleRefreshState.NotTargeted -> Color.Transparent
        ActiveWorkoutMuscleRefreshState.Pending -> heatAccent.start.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.72f else 0.58f)
        ActiveWorkoutMuscleRefreshState.Refreshed -> surgeAccent.start.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.82f else 0.64f)
    }
}

@Composable
private fun activeWorkoutMuscleRefreshBorderColor(state: ActiveWorkoutMuscleRefreshState): Color {
    return when (state) {
        ActiveWorkoutMuscleRefreshState.NotTargeted -> MaterialTheme.colorScheme.outline.copy(alpha = 0.24f)
        ActiveWorkoutMuscleRefreshState.Pending -> heatAccent.start.copy(alpha = 0.34f)
        ActiveWorkoutMuscleRefreshState.Refreshed -> surgeAccent.start.copy(alpha = 0.38f)
    }
}

@Composable
private fun activeWorkoutMuscleRefreshTextColor(state: ActiveWorkoutMuscleRefreshState): Color {
    return when (state) {
        ActiveWorkoutMuscleRefreshState.NotTargeted -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
        ActiveWorkoutMuscleRefreshState.Pending,
        ActiveWorkoutMuscleRefreshState.Refreshed,
        -> MaterialTheme.colorScheme.onSurface
    }
}

@Composable
private fun activeWorkoutFreshnessShieldColor(row: ActiveWorkoutMuscleRefreshRow): Color {
    val isExpected = row.state != ActiveWorkoutMuscleRefreshState.NotTargeted
    return when (row.freshnessStatus) {
        TrainingFreshnessStatus.DueSoon -> if (isExpected) {
            emberAccent.start.copy(alpha = 0.78f)
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.54f)
        }
        TrainingFreshnessStatus.Overdue -> if (isExpected) {
            emberAccent.start
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f)
        }
        TrainingFreshnessStatus.Fresh,
        TrainingFreshnessStatus.Untracked,
        -> Color.Transparent
    }
}

private fun activeWorkoutFreshnessShieldLabel(status: TrainingFreshnessStatus): String? {
    return when (status) {
        TrainingFreshnessStatus.DueSoon -> "Due"
        TrainingFreshnessStatus.Overdue -> "Late"
        TrainingFreshnessStatus.Fresh,
        TrainingFreshnessStatus.Untracked,
        -> null
    }
}

private fun activeWorkoutMuscleRefreshTrailingText(row: ActiveWorkoutMuscleRefreshRow): String {
    return when (row.state) {
        ActiveWorkoutMuscleRefreshState.NotTargeted -> "--"
        ActiveWorkoutMuscleRefreshState.Pending -> "${(row.progressFraction.coerceIn(0f, 1f) * 100).roundToInt()}%"
        ActiveWorkoutMuscleRefreshState.Refreshed -> ""
    }
}

internal data class ActiveWorkoutProgressMetrics(
    val completedExercises: Int,
    val totalExercises: Int,
    val completedSets: Int,
    val totalSets: Int,
    val completedVolume: Double,
    val averageTimeBetweenSetCompletionsSeconds: Int?,
) {
    val exerciseProgressLabel: String = "$completedExercises/$totalExercises exercises"
    val setProgressLabel: String = "$completedSets/$totalSets sets"
    val volumeLabel: String = "Volume ${formatVolume(completedVolume)}"
}

internal fun activeWorkoutProgressMetrics(session: ActiveSession): ActiveWorkoutProgressMetrics {
    return ActiveWorkoutProgressMetrics(
        completedExercises = session.exercises.count { exercise ->
            exercise.sets.isNotEmpty() && exercise.sets.all(SessionSet::completed)
        },
        totalExercises = session.exercises.size,
        completedSets = session.exercises.sumOf { exercise -> exercise.sets.count(SessionSet::completed) },
        totalSets = session.exercises.sumOf { exercise -> exercise.sets.size },
        completedVolume = computeSessionVolume(session),
        averageTimeBetweenSetCompletionsSeconds = session.averageTimeBetweenSetCompletionsSeconds(),
    )
}

@Composable
private fun ActiveWorkoutDetailRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(value, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}

@Composable
internal fun WorkoutIntensityCategorySelector(
    label: String,
    selected: ExerciseIntensityCategory,
    onSelect: (ExerciseIntensityCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val surface = MaterialTheme.colorScheme.surface
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ExerciseIntensityCategory.entries.forEach { category ->
                val isSelected = selected == category
                val container = if (isSelected) {
                    accent.copy(alpha = 0.14f).compositeOver(surface)
                } else {
                    surface
                }
                val contentColor = if (isSelected) {
                    accent
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
                val borderColor = if (isSelected) {
                    accent.copy(alpha = 0.56f)
                } else {
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.30f)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(container)
                        .border(BorderStroke(1.dp, borderColor), RoundedCornerShape(10.dp))
                        .clickable(role = Role.Tab) { onSelect(category) }
                        .semantics {
                            this.selected = isSelected
                            contentDescription = "${category.label} workout intensity"
                        }
                        .heightIn(min = 36.dp)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = category.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = contentColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

internal fun activeSessionExpectedRepSummary(session: ActiveSession): String {
    val totals = session.exercises
        .flatMap(SessionExercise::sets)
        .mapNotNull { set -> parseSessionRepRange(set.targetReps) }
        .fold(0 to 0) { acc, range -> (acc.first + range.first) to (acc.second + range.second) }
    if (totals.first > 0 && totals.second > 0) {
        return if (totals.first == totals.second) {
            "${totals.first} total reps"
        } else {
            "${totals.first}-${totals.second} total reps"
        }
    }

    val distinctRanges = session.exercises
        .flatMap(SessionExercise::sets)
        .map(SessionSet::targetReps)
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinct()
    return distinctRanges.joinToString(", ").ifBlank { "Targets not set" }
}

internal fun activeSessionExpectedLoadVolume(session: ActiveSession): Double? {
    val volume = session.exercises
        .flatMap(SessionExercise::sets)
        .sumOf { set ->
            val weight = set.recommendedWeight.trim().toDoubleOrNull() ?: return@sumOf 0.0
            val reps = set.recommendedReps ?: parseSessionRepRange(set.targetReps)?.let { (min, max) ->
                if (min == max) min else (min + max) / 2
            } ?: return@sumOf 0.0
            weight * reps
        }
    return volume.takeIf { it > 0.0 }
}

internal fun activeSessionIntensityLabel(session: ActiveSession): String {
    session.intensityCategory?.let { return it.label }
    return when (intensityPrescriptionIntentForFocusKey(session.focusKey)) {
        dev.toastlabs.toastlift.data.IntensityPrescriptionIntent.HEAVY -> "Heavy"
        dev.toastlabs.toastlift.data.IntensityPrescriptionIntent.HIGH_REPS -> "High reps"
        dev.toastlabs.toastlift.data.IntensityPrescriptionIntent.STANDARD -> {
            val repMids = session.exercises
                .flatMap(SessionExercise::sets)
                .mapNotNull { set -> parseSessionRepRange(set.targetReps) }
                .map { (min, max) -> (min + max) / 2.0 }
            val averageMidpoint = if (repMids.isEmpty()) null else repMids.average()
            when {
                averageMidpoint == null -> "Standard"
                averageMidpoint <= 6.5 -> "Heavy"
                averageMidpoint >= 12.0 -> "High reps"
                else -> "Standard"
            }
        }
    }
}

internal fun activeSessionFallbackEstimatedMinutes(session: ActiveSession): Int {
    return (session.exercises.sumOf { it.sets.size } * 2).coerceAtLeast(5)
}

private fun parseSessionRepRange(targetReps: String): Pair<Int, Int>? {
    val digits = targetReps
        .split("-", "to", "–")
        .mapNotNull { token -> token.trim().toIntOrNull() }
    return when (digits.size) {
        0 -> null
        1 -> digits.first() to digits.first()
        else -> digits.first() to digits.last()
    }
}

@Composable
private fun SessionExerciseRow(
    exercise: SessionExercise,
    fruitIconsEnabled: Boolean,
    recommendationBias: RecommendationBias,
    onOpen: () -> Unit,
    onShowDetail: () -> Unit,
    onDelete: () -> Unit,
) {
    val completedSets = exercise.sets.count { it.completed }
    val totalSets = exercise.sets.size
    val progressFraction = if (totalSets > 0) completedSets / totalSets.toFloat() else 0f
    val isCompleted = totalSets > 0 && completedSets == totalSets
    val isInProgress = completedSets > 0 && !isCompleted
    val actionWidth = 64.dp
    val actionWidthPx = with(LocalDensity.current) { actionWidth.toPx() }
    val badgeLabel = sessionExerciseBadgeLabel(
        exercise = exercise,
        fruitIconsEnabled = fruitIconsEnabled,
    )
    val badgeAccentKey = sessionExerciseBadgeAccentKey(
        exercise = exercise,
        fruitIconsEnabled = fruitIconsEnabled,
    )
    val summaryLine = if (completedSets > 0) {
        buildString {
            append(if (isCompleted) "Completed" else "In Progress")
            append(" • ")
            append("$completedSets/$totalSets ")
            append(if (exercise.workUnits.isEmpty()) "sets" else "intervals")
            if (isCompleted) {
                exercise.lastSetRepsInReserve?.let {
                    append(" • RIR ")
                    append(formatRirLabel(it))
                }
            }
        }
    } else if (exercise.workUnits.isNotEmpty()) {
        val primaryUnit = exercise.workUnits.firstOrNull { it.isPrimary } ?: exercise.workUnits.firstOrNull()
        val primaryValue = primaryUnit
            ?.let { unit -> exercise.sets.firstOrNull()?.workUnitValues?.get(unit.key)?.takeIf { it.isNotBlank() }?.let { "${unit.label} $it${unit.unitLabel?.let { label -> " $label" }.orEmpty()}" } }
        listOfNotNull("$totalSets Interval".let { if (totalSets == 1) it else "${totalSets} Intervals" }, primaryValue)
            .joinToString(" • ")
    } else {
        "Not Started • $totalSets×${exercise.sets.firstOrNull()?.targetReps ?: "--"}" +
            exercise.sets.firstOrNull()?.displayedWeight()?.takeIf { it.isNotBlank() }?.let { " • $it lb" }.orEmpty()
    }
    val summaryColor = when {
        isCompleted -> activeExerciseCompletedColor
        isInProgress -> activeExerciseInProgressColor
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    var horizontalOffset by remember(exercise.exerciseId) { mutableFloatStateOf(0f) }
    val settledOffset by animateFloatAsState(
        targetValue = horizontalOffset,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "sessionExerciseSwipeOffset",
    )
    LaunchedEffect(exercise.exerciseId) {
        horizontalOffset = 0f
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp)),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(start = 12.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Surface(
                onClick = {
                    horizontalOffset = 0f
                    onDelete()
                },
                modifier = Modifier
                    .width(actionWidth)
                    .fillMaxSize(),
                color = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete exercise",
                    )
                }
            }
        }
        FeatureCard(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(settledOffset.roundToInt(), 0) }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        horizontalOffset = (horizontalOffset + delta).coerceIn(-actionWidthPx, 0f)
                    },
                    onDragStopped = {
                        horizontalOffset = if (horizontalOffset <= -actionWidthPx * 0.45f) {
                            -actionWidthPx
                        } else {
                            0f
                        }
                    },
                )
                .clickable {
                    if (horizontalOffset < 0f) {
                        horizontalOffset = 0f
                    } else {
                        onOpen()
                    }
                },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SessionExerciseProgressBadge(
                    label = badgeLabel,
                    progressFraction = progressFraction,
                    isCompleted = isCompleted,
                    accent = accentForKey(badgeAccentKey),
                    onClick = onShowDetail,
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        exercise.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isCompleted) {
                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.84f)
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                    )
                    Text(
                        summaryLine,
                        color = summaryColor,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (completedSets > 0) FontWeight.SemiBold else FontWeight.Medium,
                        softWrap = true,
                    )
                }
                RecommendationBiasIndicator(recommendationBias)
            }
        }
    }
}

@Composable
private fun SessionExerciseProgressBadge(
    label: String,
    progressFraction: Float,
    isCompleted: Boolean,
    accent: GlowAccent,
    onClick: () -> Unit,
) {
    val clampedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "sessionExerciseProgress",
    )
    val isDarkTheme = LocalToastLiftIsDarkTheme.current
    val progressRingColor = if (isCompleted) activeExerciseCompletedColor else activeExerciseInProgressColor
    val progressTrackColor = progressRingColor.copy(alpha = if (isDarkTheme) 0.26f else 0.14f)
    Box(
        modifier = Modifier
            .size(58.dp)
            .semantics { contentDescription = "Show exercise details" }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val hasProgress = clampedProgress > 0f
        val badgeContainerColor = if (hasProgress) {
            if (isDarkTheme) {
                lerp(MaterialTheme.colorScheme.surfaceVariant, accent.color, 0.46f)
            } else {
                LightActiveExerciseBadgeContainer
            }
        } else {
            if (isDarkTheme) {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.58f)
            } else {
                LightActiveExerciseBadgeContainer
            }
        }
        val badgeBorderColor = if (hasProgress) {
            if (isDarkTheme) accent.color.copy(alpha = 0.58f) else progressRingColor.copy(alpha = 0.28f)
        } else {
            if (isDarkTheme) MaterialTheme.colorScheme.outline.copy(alpha = 0.72f) else LightActiveExerciseBadgeBorder
        }
        LeadingBadge(
            label = label,
            accent = accent,
            textColor = if (hasProgress) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            shape = if (hasProgress) CircleShape else RoundedCornerShape(10.dp),
            containerColor = badgeContainerColor,
            borderColor = badgeBorderColor,
        )
        if (hasProgress) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val strokeWidth = 7.dp.toPx()
                val glowStrokeWidth = 13.dp.toPx()
                val inset = glowStrokeWidth / 2
                val arcSize = size.minDimension - glowStrokeWidth
                if (isDarkTheme) {
                    drawArc(
                        color = progressRingColor.copy(alpha = 0.18f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(arcSize, arcSize),
                        style = Stroke(width = glowStrokeWidth, cap = StrokeCap.Round),
                    )
                }
                if (clampedProgress < 1f) {
                    drawArc(
                        color = progressTrackColor,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                        size = androidx.compose.ui.geometry.Size(arcSize, arcSize),
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
                val sweepAngle = 360f * clampedProgress
                drawArc(
                    color = progressRingColor,
                    startAngle = -90f,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
                    size = androidx.compose.ui.geometry.Size(arcSize, arcSize),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                if (clampedProgress < 1f) {
                    val angle = Math.toRadians((-90f + 360f * clampedProgress).toDouble())
                    val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
                    val radius = arcSize / 2f
                    drawCircle(
                        color = progressRingColor,
                        radius = strokeWidth * (if (isDarkTheme) 0.72f else 0.48f),
                        center = androidx.compose.ui.geometry.Offset(
                            x = center.x + cos(angle).toFloat() * radius,
                            y = center.y + sin(angle).toFloat() * radius,
                        ),
                    )
                }
            }
        }
        if (isCompleted) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 3.dp, y = (-3).dp)
                    .size(21.dp)
                    .clip(CircleShape)
                    .background(progressRingColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                    tint = if (isDarkTheme) surgeAccent.textOnAccent else Color.White,
                )
            }
        }
    }
}

@Composable
private fun ExerciseDetailBadge(
    label: String,
    accent: GlowAccent,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .semantics { contentDescription = "Show exercise details" }
            .clickable(onClick = onClick),
    ) {
        LeadingBadge(label = label, accent = accent)
    }
}

@Composable
private fun ExerciseEffortPromptCard(
    selectedRepsInReserve: Int?,
    onSelect: (Int) -> Unit,
) {
    val choices = listOf(4, 3, 2, 1, 0)
    val uiColors = LocalUiColors.current
    FeatureCard(containerColor = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Rate Your Last Set", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "How many more reps could you do?",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                choices.forEach { value ->
                    val selected = selectedRepsInReserve == value
                    val containerColor = when (value) {
                        4, 3 -> uiColors.rirEasy
                        2 -> uiColors.rirChallenge
                        1 -> uiColors.rirHard
                        else -> uiColors.rirMax
                    }
                    Surface(
                        onClick = { onSelect(value) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) containerColor.copy(alpha = 0.95f) else containerColor.copy(alpha = 0.82f),
                        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface) else null,
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                formatRirLabel(value),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = if (value >= 3) uiColors.rirOnEasy else uiColors.rirOnIntense,
                            )
                        }
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("Too Easy", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                Text("Max Effort", color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun SessionExerciseDetailScreen(
    exercise: SessionExercise,
    exerciseDetail: ExerciseDetail?,
    performanceStats: ExercisePerformanceStats?,
    targetRationale: ActiveExerciseTargetRationale?,
    muscleTargetSummary: ActiveWorkoutMuscleTargetCoverageSummary,
    weeklyMuscleTargets: WeeklyMuscleTargetSummary?,
    activeBounty: ActiveWorkoutBounty?,
    exerciseIndex: Int,
    onBack: () -> Unit,
    onShowExerciseDetail: () -> Unit,
    onOpenExerciseHistory: () -> Unit,
    onValueChange: (Int, Int, String, Boolean) -> Unit,
    onWorkUnitValueChange: (Int, Int, String, String) -> Unit,
    onApplyWeightToNextIncompleteSet: (Int, Double) -> Unit,
    onToggleComplete: (Int, Int) -> Unit,
    onAddSet: (Int) -> Unit,
    onDeleteSet: (Int, Int) -> Unit,
    onDeleteExercise: (Int) -> Unit,
    snackbarHostState: SnackbarHostState,
    onLogSet: (Int) -> Unit,
    onLogAllSets: (Int) -> Unit,
    restTimer: RestTimerUiState?,
    swipeCompleteEnabled: Boolean,
    onCancelRestTimer: () -> Unit,
    onDismissRestTimer: () -> Unit,
    onUpdateExerciseRir: (Int, Int) -> Unit,
    onFinishExercise: (Int) -> Unit,
) {
    val allSetsCompleted = exercise.sets.isNotEmpty() && exercise.sets.all { it.completed }
    val completedSets = exercise.sets.count { it.completed }
    val usesCustomWorkUnits = exercise.workUnits.isNotEmpty()
    val closeExerciseEnabled = !allSetsCompleted || usesCustomWorkUnits || exercise.lastSetRepsInReserve != null
    val heroUtilityColor = if (LocalToastLiftIsDarkTheme.current) {
        DarkSetPendingAccent.start
    } else {
        MaterialTheme.colorScheme.primary
    }
    val heroMetadataColor = MaterialTheme.colorScheme.onSurfaceVariant
    val currentSetNumbers = exercise.sets.associate { it.id to it.setNumber }
    val currentSetNumberSnapshot = exercise.sets.map { it.id to it.setNumber }
    var animatedSetNumbers by remember(exercise.exerciseId) { mutableStateOf(currentSetNumbers) }
    var committedSetNumbers by remember(exercise.exerciseId) { mutableStateOf(currentSetNumbers) }
    var showMenu by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var hideTargetImpact by remember { mutableStateOf(true) }
    LaunchedEffect(exercise.exerciseId, currentSetNumberSnapshot) {
        val sameSetIds = committedSetNumbers.keys == currentSetNumbers.keys
        val numbersChanged = committedSetNumbers != currentSetNumbers
        if (sameSetIds && numbersChanged) {
            animatedSetNumbers = committedSetNumbers
            delay(SESSION_SET_RENUMBER_DELAY_MS)
        }
        animatedSetNumbers = currentSetNumbers
        committedSetNumbers = currentSetNumbers
    }
    ProtectWorkInProgressBackGesture()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (allSetsCompleted) {
                Button(
                    onClick = { onFinishExercise(exerciseIndex) },
                    enabled = usesCustomWorkUnits || exercise.lastSetRepsInReserve != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Text("Done")
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(onClick = { onLogAllSets(exerciseIndex) }, modifier = Modifier.weight(1f)) {
                        Text(if (usesCustomWorkUnits) "Log All" else "Log All Sets")
                    }
                    Button(onClick = { onLogSet(exerciseIndex) }, modifier = Modifier.weight(1f)) {
                        Text(if (usesCustomWorkUnits) "Log Interval" else "Log Set")
                    }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Box(
                modifier = Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                IconButton(
                    onClick = {
                        if (allSetsCompleted) {
                            onFinishExercise(exerciseIndex)
                        } else {
                            onBack()
                        }
                    },
                    enabled = closeExerciseEnabled,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                ) {
                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Back to workout")
                }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { hideTargetImpact = !hideTargetImpact }) {
                        Icon(
                            imageVector = if (hideTargetImpact) Icons.Rounded.CenterFocusWeak else Icons.Rounded.CenterFocusStrong,
                            contentDescription = if (hideTargetImpact) "Show Target Impact" else "Hide Target Impact",
                            tint = if (hideTargetImpact) heroUtilityColor else MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onOpenExerciseHistory) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Exercise history",
                            tint = heroUtilityColor,
                        )
                    }
                    OutlinedButton(
                        onClick = onShowExerciseDetail,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = heroUtilityColor),
                        border = BorderStroke(1.dp, heroUtilityColor.copy(alpha = 0.58f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Details")
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Text(
                                "⋮",
                                modifier = Modifier.semantics { contentDescription = "Exercise actions" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Delete exercise") },
                                onClick = {
                                    showMenu = false
                                    showDeleteConfirm = true
                                },
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Text(exercise.name, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiniTag("${exercise.restSeconds}s rest", accent = heroMetadataColor)
                        MiniTag(exercise.targetMuscleGroup, accent = heroMetadataColor)
                        MiniTag(exercise.equipment, accent = heroMetadataColor)
                    }
                    performanceStats?.let { stats ->
                        ActiveExercisePerformanceStatsRow(
                            stats = stats,
                            hasPendingSets = exercise.sets.any { !it.completed },
                            onApplyBeatMaxWeight = {
                                onApplyWeightToNextIncompleteSet(
                                    exerciseIndex,
                                    stats.maxWeight + SESSION_WEIGHT_JUMP_LB,
                                )
                            },
                        )
                    }
                }
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (targetRationale != null && !usesCustomWorkUnits) {
                    item(key = "active-target-rationale") {
                        ActiveExerciseTargetRationalePill(rationale = targetRationale)
                    }
                }
                val restSniperBounty = activeBounty?.takeIf {
                    it.type == BountyType.REST_SNIPER && restTimer != null
                }
                if (activeBounty != null && restSniperBounty == null) {
                    item {
                        ActiveBountyCardStrip(bounty = activeBounty)
                    }
                }
                restTimer?.let { activeRestTimer ->
                    item {
                        RestTimerCard(
                            timer = activeRestTimer,
                            bounty = restSniperBounty,
                            onCancel = onCancelRestTimer,
                            onDone = onDismissRestTimer,
                        )
                    }
                }
                if (!hideTargetImpact) {
                    item {
                        ActiveWorkoutMuscleTargetLiveCard(
                            summary = muscleTargetSummary,
                            weeklyMuscleTargets = weeklyMuscleTargets,
                            spotlightExercise = exercise,
                            spotlightExerciseDetail = exerciseDetail,
                        )
                    }
                }
                itemsIndexed(
                    items = exercise.sets,
                    key = { _, set -> set.id },
                ) { setIndex: Int, set: SessionSet ->
                    DismissibleSessionSetRow(
                        modifier = Modifier.animateItemPlacement(
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow,
                            ),
                        ),
                        set = set,
                        displaySetNumber = animatedSetNumbers[set.id] ?: set.setNumber,
                        previousSetPerformance = performanceStats?.previousSessionSetsBySetNumber?.get(set.setNumber),
                        workUnits = exercise.workUnits,
                        exerciseIndex = exerciseIndex,
                        setIndex = setIndex,
                        swipeCompleteEnabled = swipeCompleteEnabled,
                        onValueChange = onValueChange,
                        onWorkUnitValueChange = onWorkUnitValueChange,
                        onToggleComplete = onToggleComplete,
                        onDeleteSet = onDeleteSet,
                    )
                }
                item {
                    Text(
                        text = if (exercise.workUnits.isEmpty()) "Add Set" else "Add Interval",
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable { onAddSet(exerciseIndex) }.padding(top = 6.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                if (allSetsCompleted && !usesCustomWorkUnits) {
                    item {
                        ExerciseEffortPromptCard(
                            selectedRepsInReserve = exercise.lastSetRepsInReserve,
                            onSelect = { onUpdateExerciseRir(exerciseIndex, it) },
                        )
                    }
                }
                item {
                    Spacer(modifier = Modifier.height(90.dp))
                }
            }
        }
    }
    if (showDeleteConfirm) {
        val deleteMessage = if (completedSets > 0) {
            "This removes ${exercise.name} and its $completedSets logged set${if (completedSets == 1) "" else "s"} from the workout."
        } else {
            "This removes ${exercise.name} from the workout."
        }
        ConfirmActionDialog(
            title = "Delete exercise?",
            message = deleteMessage,
            confirmLabel = "Delete",
            onDismiss = { showDeleteConfirm = false },
            onConfirm = {
                showDeleteConfirm = false
                onDeleteExercise(exerciseIndex)
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveExercisePerformanceStatsRow(
    stats: ExercisePerformanceStats,
    hasPendingSets: Boolean,
    onApplyBeatMaxWeight: () -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        MiniTag(
            text = (if (stats.assisted) "Least assistance " else "Max: ") +
                "${formatExercisePerformanceWeight(stats.maxWeight)} x ${stats.maxWeightReps}",
        )
        stats.averageWeightLastFiveSessions?.let { averageWeight ->
            MiniTag(
                text = "Avg: ${formatExercisePerformanceWeight(averageWeight)}",
            )
        }
        if (hasPendingSets && !stats.assisted &&
            SESSION_WEIGHT_JUMP_LB <= stats.maxWeight * dev.toastlabs.toastlift.data.MAX_AUTOMATIC_STEP
        ) {
            ClickableMiniTag(
                text = "Try ${formatExercisePerformanceWeight(stats.maxWeight + SESSION_WEIGHT_JUMP_LB)}",
                onClick = onApplyBeatMaxWeight,
                accessibilityLabel = "Set next incomplete set to ${formatExercisePerformanceWeight(stats.maxWeight + SESSION_WEIGHT_JUMP_LB)}",
            )
        }
    }
}

@Composable
private fun ClickableMiniTag(
    text: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
    accessibilityLabel: String,
) {
    val colors = toneChipColors(tint = accent)
    Surface(
        modifier = Modifier
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = accessibilityLabel
                role = Role.Button
            },
        shape = RoundedCornerShape(999.dp),
        color = colors.container,
        contentColor = colors.content,
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

private fun formatExercisePerformanceWeight(weight: Double): String {
    return "${decimalString(weight)}lb"
}

@Composable
private fun RestTimerCard(
    timer: RestTimerUiState,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    bounty: ActiveWorkoutBounty? = null,
) {
    val nowMillis by produceState(System.currentTimeMillis(), timer.startedAtEpochMillis, timer.status) {
        while (true) {
            value = System.currentTimeMillis()
            delay(if (timer.status == RestTimerStatus.Running) 250L else 1_000L)
        }
    }
    val remainingSeconds = when (timer.status) {
        RestTimerStatus.Running -> timer.remainingSeconds(nowMillis)
        RestTimerStatus.Finished -> 0
    }
    val progress = if (timer.durationSeconds <= 0) {
        1f
    } else {
        1f - (remainingSeconds / timer.durationSeconds.toFloat())
    }.coerceIn(0f, 1f)
    val title = when (timer.status) {
        RestTimerStatus.Running -> "Rest Timer"
        RestTimerStatus.Finished -> "Rest Complete"
    }
    val subtitle = when (timer.status) {
        RestTimerStatus.Running -> "Prescribed rest for ${timer.exerciseName}"
        RestTimerStatus.Finished -> "Ready for the next set"
    }
    val bountyAccent = bounty?.let { bountyRarityAccent(it.rarity) }
    val bountyWindow = bounty?.let {
        val lower = it.lowerRestSeconds ?: return@let null
        val upper = it.upperRestSeconds ?: return@let null
        val startFraction = (lower.toFloat() / timer.durationSeconds).coerceIn(0f, 1f)
        val endFraction = (upper.toFloat() / timer.durationSeconds).coerceIn(0f, 1f)
        if (endFraction <= startFraction) null else Triple(startFraction, endFraction, formatBountySeconds(lower) to formatBountySeconds(upper))
    }
    // Opaque container so the workout list never bleeds through. When a bounty is
    // merged in, tint toward the bounty accent; otherwise use primaryContainer.
    val containerColor = if (bountyAccent != null) {
        bountyAccent.color.copy(alpha = if (LocalToastLiftIsDarkTheme.current) 0.18f else 0.12f)
            .compositeOver(MaterialTheme.colorScheme.primaryContainer)
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    FeatureCard(containerColor = containerColor) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f),
                    )
                }
                Text(
                    formatRestTimerTime(remainingSeconds),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            if (bounty != null && bountyWindow != null) {
                val (_, _, windowLabels) = bountyWindow
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        painter = painterResource(bountyFamilyIcon(bounty.family)),
                        contentDescription = null,
                        tint = bountyAccent!!.color,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        bounty.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "Bounty window ${windowLabels.first}–${windowLabels.second}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = bountyAccent.color,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.16f)),
            ) {
                if (bountyWindow != null && bountyAccent != null) {
                    val (startFraction, endFraction, _) = bountyWindow
                    val bandWidth = (endFraction - startFraction).coerceAtLeast(0f)
                    val remainingFraction = (1f - endFraction).coerceAtLeast(0f)
                    if (bandWidth > 0f && (startFraction + bandWidth + remainingFraction) > 0f) {
                        Row(modifier = Modifier.matchParentSize()) {
                            if (startFraction > 0f) {
                                Spacer(Modifier.fillMaxHeight().weight(startFraction))
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .weight(bandWidth)
                                    .background(bountyAccent.color.copy(alpha = 0.55f)),
                            )
                            if (remainingFraction > 0f) {
                                Spacer(Modifier.fillMaxHeight().weight(remainingFraction))
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(progress)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.primary),
                )
            }
            when (timer.status) {
                RestTimerStatus.Running -> {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                        Text("Cancel Timer")
                    }
                }
                RestTimerStatus.Finished -> {
                    Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                        Text("Done")
                    }
                }
            }
        }
    }
}

private fun formatRestTimerTime(totalSeconds: Int): String {
    val safeSeconds = totalSeconds.coerceAtLeast(0)
    val minutes = safeSeconds / 60
    val seconds = safeSeconds % 60
    return "%d:%02d".format(Locale.US, minutes, seconds)
}

@Composable
private fun DismissibleSessionSetRow(
    modifier: Modifier = Modifier,
    set: SessionSet,
    displaySetNumber: Int,
    previousSetPerformance: ExercisePreviousSetPerformance?,
    workUnits: List<WorkUnitDefinition>,
    exerciseIndex: Int,
    setIndex: Int,
    swipeCompleteEnabled: Boolean,
    onValueChange: (Int, Int, String, Boolean) -> Unit,
    onWorkUnitValueChange: (Int, Int, String, String) -> Unit,
    onToggleComplete: (Int, Int) -> Unit,
    onDeleteSet: (Int, Int) -> Unit,
) {
    val actionWidth = 64.dp
    val actionWidthPx = with(LocalDensity.current) { actionWidth.toPx() }
    val focusManager = LocalFocusManager.current
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val rowAccent = if (isDarkTheme) {
        if (set.completed) DarkSetLoggedAccent else DarkSetPendingAccent
    } else {
        if (set.completed) surgeAccent else heatAccent
    }
    val completedRowColor = if (isDarkTheme) {
        DarkSetLoggedSurface
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val pendingRowColor = if (isDarkTheme) {
        DarkSetPendingSurface
    } else {
        MaterialTheme.colorScheme.surface
    }
    val completedTextColor = if (set.completed) {
        if (isDarkTheme) rowAccent.start else MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val rowBorderColor = if (set.completed) {
        rowAccent.start.copy(alpha = if (isDarkTheme) 0.5f else 0.42f)
    } else {
        rowAccent.start.copy(alpha = if (isDarkTheme) 0.38f else 0.26f)
    }
    val rowBottomDepthColor = if (isDarkTheme) {
        Color.Black.copy(alpha = if (set.completed) 0.32f else 0.22f)
    } else {
        Color.Black.copy(alpha = if (set.completed) 0.08f else 0.045f)
    }
    val rowTopDepthColor = if (set.completed) {
        rowAccent.start.copy(alpha = if (isDarkTheme) 0.16f else 0.12f)
    } else {
        rowAccent.start.copy(alpha = if (isDarkTheme) 0.1f else 0.72f)
    }
    var horizontalOffset by remember { mutableFloatStateOf(0f) }
    val rowScale = remember(set.id) { Animatable(1f) }
    val completionBurst = remember(set.id) { Animatable(0f) }
    var previousCompleted by remember(set.id) { mutableStateOf(set.completed) }
    val rowColor by animateColorAsState(
        targetValue = if (set.completed) {
            completedRowColor
        } else {
            pendingRowColor
        },
        label = "setRowColor",
    )
    LaunchedEffect(set.id) {
        horizontalOffset = 0f
    }
    LaunchedEffect(set.completed) {
        if (set.completed && !previousCompleted) {
            coroutineScope {
                launch {
                    completionBurst.snapTo(0f)
                    completionBurst.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing),
                    )
                }
                launch {
                    rowScale.snapTo(0.97f)
                    rowScale.animateTo(
                        targetValue = 1.02f,
                        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                    )
                    rowScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    )
                }
            }
        } else if (!set.completed) {
            completionBurst.snapTo(0f)
            rowScale.snapTo(1f)
        }
        previousCompleted = set.completed
    }
    val settledOffset by animateFloatAsState(
        targetValue = horizontalOffset,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "setRowSwipeOffset",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
    ) {
        if (swipeCompleteEnabled) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .padding(end = 12.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Surface(
                    modifier = Modifier
                        .width(actionWidth)
                        .fillMaxSize(),
                    color = if (set.completed) momentumAccent.start else surgeAccent.start,
                    contentColor = if (set.completed) momentumAccent.textOnAccent else surgeAccent.textOnAccent,
                    shape = RoundedCornerShape(topStart = 18.dp, bottomStart = 18.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                        )
                        Text(
                            if (set.completed) "Undo" else "Done",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(start = 12.dp),
            contentAlignment = Alignment.CenterEnd,
        ) {
            Surface(
                onClick = { onDeleteSet(exerciseIndex, setIndex) },
                modifier = Modifier
                    .width(actionWidth)
                    .fillMaxSize(),
                color = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                shape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = "Delete set",
                    )
                }
            }
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(settledOffset.roundToInt(), 0) }
                .graphicsLayer {
                    scaleX = rowScale.value
                    scaleY = rowScale.value
                }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        val maxOffset = if (swipeCompleteEnabled) actionWidthPx else 0f
                        horizontalOffset = (horizontalOffset + delta).coerceIn(-actionWidthPx, maxOffset)
                    },
                    onDragStopped = {
                        horizontalOffset = when {
                            swipeCompleteEnabled && horizontalOffset >= actionWidthPx * 0.45f -> {
                                focusManager.clearFocus(force = true)
                                onToggleComplete(exerciseIndex, setIndex)
                                0f
                            }
                            horizontalOffset <= -actionWidthPx * 0.45f -> -actionWidthPx
                            else -> 0f
                        }
                    },
            ),
            shape = RoundedCornerShape(10.dp),
            color = rowColor,
            border = BorderStroke(1.dp, rowBorderColor),
            tonalElevation = if (set.completed) 2.dp else 0.dp,
            shadowElevation = if (set.completed) 2.dp else 0.5.dp,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                val highlightAlpha = ((1f - completionBurst.value) * 0.16f).coerceIn(0f, 0.16f)
                if (highlightAlpha > 0f) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(rowAccent.start.copy(alpha = highlightAlpha)),
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .fillMaxHeight()
                        .width(if (set.completed) 5.dp else 3.dp)
                        .background(
                            if (set.completed) {
                                rowAccent.start.copy(alpha = if (isDarkTheme) 0.82f else 0.68f)
                            } else {
                                MaterialTheme.colorScheme.outline.copy(alpha = if (isDarkTheme) 0.16f else 0.18f)
                            },
                        ),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .padding(horizontal = 1.dp)
                        .background(rowTopDepthColor),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .padding(horizontal = 1.dp)
                        .background(rowBottomDepthColor),
                )
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 16.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LeadingBadge(
                        label = displaySetNumber.toString(),
                        accent = rowAccent,
                        textColor = rowAccent.textOnAccent,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (workUnits.isEmpty()) {
                            StrengthSessionSetFields(
                                set = set,
                                completedTextColor = completedTextColor,
                                outlineColor = rowAccent.start.copy(alpha = if (isDarkTheme) 0.56f else 0.48f),
                                exerciseIndex = exerciseIndex,
                                setIndex = setIndex,
                                onValueChange = onValueChange,
                            )
                        } else {
                            WorkUnitSessionSetFields(
                                set = set,
                                workUnits = workUnits,
                                completedTextColor = completedTextColor,
                                outlineColor = rowAccent.start.copy(alpha = if (isDarkTheme) 0.56f else 0.48f),
                                exerciseIndex = exerciseIndex,
                                setIndex = setIndex,
                                onWorkUnitValueChange = onWorkUnitValueChange,
                            )
                        }
                        previousSetPerformance?.let { previous ->
                            val lastPerformanceText = buildString {
                                append("Last: ${formatExercisePerformanceWeight(previous.weight)} x ${previous.reps}")
                                previous.repsInReserve?.let {
                                    append(" • RIR ")
                                    append(formatRirLabel(it))
                                }
                            }
                            Text(
                                lastPerformanceText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    SessionSetCompletionAction(
                        completed = set.completed,
                        accent = rowAccent,
                        burstProgress = completionBurst.value,
                        onClick = {
                            focusManager.clearFocus(force = true)
                            onToggleComplete(exerciseIndex, setIndex)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StrengthSessionSetFields(
    set: SessionSet,
    completedTextColor: Color,
    outlineColor: Color,
    exerciseIndex: Int,
    setIndex: Int,
    onValueChange: (Int, Int, String, Boolean) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PersistentLabelOutlinedTextField(
                value = set.displayedReps(),
                onValueChange = { value -> onValueChange(exerciseIndex, setIndex, value, false) },
                modifier = Modifier.weight(1f),
                label = "Reps",
                textColor = completedTextColor,
                outlineColor = outlineColor,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next,
                ),
            )
            PersistentLabelOutlinedTextField(
                value = set.displayedWeight(),
                onValueChange = { value -> onValueChange(exerciseIndex, setIndex, value, true) },
                modifier = Modifier.weight(1f),
                label = "Weight",
                suffixText = "lb",
                textColor = completedTextColor,
                outlineColor = outlineColor,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next,
                ),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SetValueStepper(
                label = "Reps",
                decrementLabel = "-1",
                incrementLabel = "+1",
                modifier = Modifier.weight(1f),
                onDecrement = {
                    val current = currentSessionSetReps(set)
                    onValueChange(exerciseIndex, setIndex, (current - 1).coerceAtLeast(0).toString(), false)
                },
                onIncrement = {
                    val current = currentSessionSetReps(set)
                    onValueChange(exerciseIndex, setIndex, (current + 1).toString(), false)
                },
            )
            SetValueStepper(
                label = "Weight",
                decrementLabel = "-5",
                incrementLabel = "+5",
                modifier = Modifier.weight(1f),
                onDecrement = {
                    val current = currentSessionSetWeight(set)
                    onValueChange(
                        exerciseIndex,
                        setIndex,
                        formatSetStepperWeight((current - SESSION_WEIGHT_JUMP_LB).coerceAtLeast(0.0)),
                        true,
                    )
                },
                onIncrement = {
                    val current = currentSessionSetWeight(set)
                    onValueChange(
                        exerciseIndex,
                        setIndex,
                        formatSetStepperWeight(current + SESSION_WEIGHT_JUMP_LB),
                        true,
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkUnitSessionSetFields(
    set: SessionSet,
    workUnits: List<WorkUnitDefinition>,
    completedTextColor: Color,
    outlineColor: Color,
    exerciseIndex: Int,
    setIndex: Int,
    onWorkUnitValueChange: (Int, Int, String, String) -> Unit,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        workUnits.forEach { unit ->
            PersistentLabelOutlinedTextField(
                value = set.workUnitValues[unit.key].orEmpty(),
                onValueChange = { value -> onWorkUnitValueChange(exerciseIndex, setIndex, unit.key, value) },
                modifier = Modifier
                    .weight(1f)
                    .width(132.dp),
                label = workUnitLabel(unit),
                textColor = completedTextColor,
                outlineColor = outlineColor,
                keyboardOptions = KeyboardOptions(
                    keyboardType = keyboardTypeForWorkUnit(unit),
                    imeAction = ImeAction.Next,
                ),
            )
        }
    }
}

private fun workUnitLabel(unit: WorkUnitDefinition): String =
    unit.unitLabel?.takeIf { it.isNotBlank() }?.let { "${unit.label} ($it)" } ?: unit.label

private fun keyboardTypeForWorkUnit(unit: WorkUnitDefinition): KeyboardType = when (unit.valueType) {
    "integer" -> KeyboardType.Number
    "decimal", "duration" -> KeyboardType.Decimal
    else -> KeyboardType.Text
}

@Composable
private fun SetValueStepper(
    label: String,
    decrementLabel: String,
    incrementLabel: String,
    modifier: Modifier = Modifier,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
) {
    val shape = RoundedCornerShape(8.dp)
    Row(
        modifier = modifier
            .height(38.4f.dp)
            .clip(shape)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)), shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onDecrement)
                .semantics { contentDescription = "Decrease $label" },
            contentAlignment = Alignment.Center,
        ) {
            Text(decrementLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .width(1.dp)
                .fillMaxHeight()
                .padding(vertical = 7.dp)
                .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.22f)),
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .clickable(onClick = onIncrement)
                .semantics { contentDescription = "Increase $label" },
            contentAlignment = Alignment.Center,
        ) {
            Text(incrementLabel, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
    }
}

private fun currentSessionSetReps(set: SessionSet): Int {
    return set.displayedReps().toIntOrNull()
        ?: set.recommendedReps
        ?: parseSessionRepRange(set.targetReps)?.first
        ?: 0
}

private fun currentSessionSetWeight(set: SessionSet): Double {
    return set.displayedWeight().toDoubleOrNull()
        ?: set.recommendedWeight.toDoubleOrNull()
        ?: 0.0
}

private fun formatSetStepperWeight(weight: Double): String {
    return if (weight % 1.0 == 0.0) {
        weight.roundToInt().toString()
    } else {
        "%.1f".format(weight)
    }
}

@Composable
private fun SessionSetCompletionAction(
    completed: Boolean,
    accent: GlowAccent,
    burstProgress: Float,
    onClick: () -> Unit,
) {
    val isDarkTheme = LocalToastLiftIsDarkTheme.current
    val completionProgress by animateFloatAsState(
        targetValue = if (completed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "sessionSetCompletionProgress",
    )
    val idleContainer = if (isDarkTheme) {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.86f)
    }
    val activeContainer = if (isDarkTheme) {
        accent.start.copy(alpha = 0.3f).compositeOver(MaterialTheme.colorScheme.surfaceVariant)
    } else {
        accent.start.copy(alpha = 0.2f).compositeOver(MaterialTheme.colorScheme.surface)
    }
    val buttonContainer = lerp(idleContainer, activeContainer, completionProgress)
    val buttonDepthColor = if (isDarkTheme) {
        Color.Black.copy(alpha = 0.28f + (completionProgress * 0.1f))
    } else {
        Color.Black.copy(alpha = 0.05f + (completionProgress * 0.03f))
    }
    val borderColor = lerp(
        MaterialTheme.colorScheme.outline.copy(alpha = 0.22f),
        accent.start.copy(alpha = if (isDarkTheme) 0.55f else 0.68f),
        completionProgress,
    )
    val iconBackground = lerp(
        MaterialTheme.colorScheme.surfaceVariant,
        accent.start,
        completionProgress,
    )
    val iconTint = lerp(
        MaterialTheme.colorScheme.onSurfaceVariant,
        accent.textOnAccent,
        completionProgress,
    )
    val shape = RoundedCornerShape(10.dp)

    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(shape)
            .background(buttonContainer)
            .border(BorderStroke(1.dp, borderColor), shape)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = if (completed) "Undo completed set" else "Mark set done"
                stateDescription = if (completed) "Completed" else "Pending"
                role = Role.Button
            },
    ) {
        val shimmerAlpha = ((1f - burstProgress) * 0.42f).coerceIn(0f, 0.42f)
        val uiColors = LocalUiColors.current
        if (shimmerAlpha > 0f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(uiColors.highlight.copy(alpha = shimmerAlpha * 0.2f)),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(1.dp)
                .padding(horizontal = 1.dp)
                .background(buttonDepthColor),
        )
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .graphicsLayer {
                        val pulse = (1f - burstProgress).coerceIn(0f, 1f)
                        scaleX = 0.92f + (completionProgress * 0.08f) + (pulse * 0.12f)
                        scaleY = 0.92f + (completionProgress * 0.08f) + (pulse * 0.12f)
                    }
                    .clip(CircleShape)
                    .background(iconBackground),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    val ringAlpha = ((1f - burstProgress) * 0.5f).coerceIn(0f, 0.5f)
                    if (ringAlpha > 0f) {
                        drawCircle(
                            color = accent.end.copy(alpha = ringAlpha),
                            radius = size.minDimension * (0.42f + (burstProgress * 0.38f)),
                            style = Stroke(width = size.minDimension * 0.1f),
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersistentLabelOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    suffixText: String? = null,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    outlineColor: Color = MaterialTheme.colorScheme.outlineVariant,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    enabled: Boolean = true,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val colors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = outlineColor,
        disabledBorderColor = outlineColor.copy(alpha = 0.56f),
        focusedLabelColor = textColor,
        unfocusedLabelColor = textColor,
        disabledLabelColor = textColor.copy(alpha = 0.56f),
    )
    var draftValue by remember { mutableStateOf(value) }
    var isFocused by remember { mutableStateOf(false) }
    val fieldValue = if (isFocused) draftValue else value

    LaunchedEffect(value, isFocused) {
        if (draftValue != value) {
            draftValue = value
        }
    }

    BasicTextField(
        value = fieldValue,
        onValueChange = {
            draftValue = it
            onValueChange(it)
        },
        modifier = modifier.onFocusChanged { focusState ->
            val nowFocused = focusState.isFocused
            if (nowFocused && !isFocused) {
                draftValue = value
            }
            if (!nowFocused && isFocused) {
                draftValue = value
            }
            isFocused = nowFocused
        },
        enabled = enabled,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = textColor,
        ),
        keyboardOptions = keyboardOptions,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        interactionSource = interactionSource,
        decorationBox = { innerTextField ->
            OutlinedTextFieldDefaults.DecorationBox(
                value = fieldValue.ifEmpty { " " },
                innerTextField = innerTextField,
                enabled = enabled,
                singleLine = true,
                visualTransformation = VisualTransformation.None,
                interactionSource = interactionSource,
                isError = false,
                label = {
                    Text(
                        text = label,
                        color = textColor,
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                placeholder = null,
                leadingIcon = null,
                trailingIcon = null,
                prefix = null,
                suffix = suffixText?.let { suffix ->
                    {
                        Text(
                            text = suffix,
                            style = MaterialTheme.typography.bodySmall,
                            color = textColor.copy(alpha = 0.72f),
                            maxLines = 1,
                        )
                    }
                },
                supportingText = null,
                colors = colors,
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 8.dp),
                container = {
                    OutlinedTextFieldDefaults.Container(
                        enabled = enabled,
                        isError = false,
                        interactionSource = interactionSource,
                        colors = colors,
                    )
                },
            )
        },
    )
}

private fun formatElapsedTime(session: ActiveSession): String {
    val elapsed = session.elapsedDurationSeconds().toLong()
    val hours = elapsed / 3600
    val minutes = (elapsed % 3600) / 60
    val seconds = elapsed % 60
    return if (hours > 0) {
        String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.ROOT, "%d:%02d:%02d", 0, minutes, seconds)
    }
}

private fun formatMinutes(durationSeconds: Int): String {
    val hours = durationSeconds / 3600
    val minutes = (durationSeconds % 3600) / 60
    return if (hours > 0) {
        "${hours}h ${minutes}m"
    } else {
        "${minutes}m"
    }
}

private fun formatVolume(volume: Double): String {
    val whole = volume.toLong()
    return if (whole >= 1000L) "${formatCompactNumber(volume)} lb" else "$whole lb"
}

private fun formatCompactNumber(value: Double): String {
    return when {
        value >= 1_000_000 -> String.format(Locale.ROOT, "%.1fM", value / 1_000_000.0)
        value >= 1_000 -> String.format(Locale.ROOT, "%.1fk", value / 1_000.0)
        else -> value.toLong().toString()
    }
}

private fun formatEntryDate(completedAtUtc: String): String =
    runCatching {
        Instant.parse(completedAtUtc)
            .atZone(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("MMM d, yyyy"))
    }.getOrElse { completedAtUtc.replace("T", " ").removeSuffix("Z") }

private fun formatRirLabel(repsInReserve: Int): String = if (repsInReserve >= 4) "4+" else repsInReserve.toString()

private fun formatRpeLabel(rpe: Double): String {
    val rounded = kotlin.math.round(rpe * 10.0) / 10.0
    return if (rounded % 1.0 == 0.0) rounded.toInt().toString() else rounded.toString()
}

private fun swapOptionsForSplit(splitName: String): List<Pair<String, String>> {
    return when (splitName) {
        "Upper/Lower" -> listOf(
            "upper_body" to "Upper Body Day 1",
            "lower_body" to "Lower Body Day 1",
            "upper_body_2" to "Upper Body Day 2",
            "lower_body_2" to "Lower Body Day 2",
            "full_body" to "Full Body Day",
        )
        "Push Pull Legs" -> listOf(
            "push_day" to "Push Day",
            "pull_day" to "Pull Day",
            "legs_day" to "Leg Day",
        )
        "Body Part Split" -> listOf(
            "chest_day" to "Chest Day",
            "back_day" to "Back Day",
            "shoulders_arms_day" to "Shoulders + Arms Day",
            "lower_body" to "Lower Body Day",
        )
        FORMULA_A_SPLIT_PROGRAM_NAME -> listOf(
            FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY to "UPPER-PUSH-S (chest/delts/tri HEAVY)",
            FORMULA_A_LOWER_HIGH_REPS_FOCUS_KEY to "LOWER-H (legs/abs HIGH REPS)",
            FORMULA_A_UPPER_PULL_STRENGTH_FOCUS_KEY to "UPPER-PULL-S (back/biceps HEAVY)",
            FORMULA_A_UPPER_PUSH_HIGH_REPS_FOCUS_KEY to "UPPER-PUSH-H (chest/delts/tri HIGH REPS)",
            FORMULA_A_LOWER_STRENGTH_FOCUS_KEY to "LOWER-S (legs/abs HEAVY)",
            FORMULA_A_UPPER_PULL_HIGH_REPS_FOCUS_KEY to "UPPER-PULL-H (back/biceps HIGH REPS)",
        )
        FORMULA_B_SPLIT_PROGRAM_NAME -> listOf(
            FORMULA_B_GLUTES_HAMSTRINGS_STRENGTH_FOCUS_KEY to "GLUTES+HAMSTRINGS-S (HEAVY)",
            FORMULA_B_UPPER_CHEST_HIGH_REPS_FOCUS_KEY to "UPPER CHEST-H (HIGH REPS)",
            FORMULA_B_REAR_SIDE_DELTS_STRENGTH_FOCUS_KEY to "REAR DELTS + SIDE DELTS-S (HEAVY)",
            FORMULA_B_GLUTES_HAMSTRINGS_HIGH_REPS_FOCUS_KEY to "GLUTES+HAMSTRINGS-H (HIGH REPS)",
            FORMULA_B_UPPER_CHEST_STRENGTH_FOCUS_KEY to "UPPER CHEST-S (HEAVY)",
            FORMULA_B_REAR_SIDE_DELTS_HIGH_REPS_FOCUS_KEY to "REAR DELTS + SIDE DELTS-H (HIGH REPS)",
        )
        else -> listOf("full_body" to "Full Body Day")
    }
}

private fun openPreferredExternalLink(
    context: android.content.Context,
    appUri: String,
    appPackage: String,
    webUrl: String,
) {
    val nativeIntent = Intent(Intent.ACTION_VIEW, Uri.parse(appUri))
        .setPackage(appPackage)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    try {
        context.startActivity(nativeIntent)
    } catch (_: ActivityNotFoundException) {
        context.startActivity(webIntent)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ExerciseSynonymsCard(
    exerciseId: Long,
    synonyms: List<String>,
    aiSearchQueryToSave: String?,
    onSaveSynonym: (String) -> Unit,
) {
    val suggestedSynonym = aiSearchQueryToSave
        ?.trim()
        ?.takeIf { candidate ->
            candidate.isNotBlank() && synonyms.none { it.equals(candidate, ignoreCase = true) }
        }
    var isEditingSynonym by rememberSaveable(exerciseId) { mutableStateOf(false) }
    var synonymDraft by rememberSaveable(exerciseId, suggestedSynonym) { mutableStateOf(suggestedSynonym.orEmpty()) }
    FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Synonyms", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Alternative names that make this exercise findable in search.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            if (synonyms.isEmpty()) {
                Text(
                    "No synonyms saved yet.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            } else {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    synonyms.forEach { MiniTag(it) }
                }
            }
            if (isEditingSynonym) {
                OutlinedTextField(
                    value = synonymDraft,
                    onValueChange = { synonymDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("New synonym") },
                    placeholder = { Text("e.g. reverse pec deck") },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                ) {
                    TextButton(
                        onClick = {
                            isEditingSynonym = false
                            synonymDraft = suggestedSynonym.orEmpty()
                        },
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            onSaveSynonym(synonymDraft)
                            isEditingSynonym = false
                            synonymDraft = ""
                        },
                        enabled = synonymDraft.isNotBlank(),
                    ) {
                        Text("Save synonym")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (suggestedSynonym != null) {
                        OutlinedButton(
                            onClick = { onSaveSynonym(suggestedSynonym) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                "Add \"$suggestedSynonym\"",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { isEditingSynonym = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Edit synonym before saving",
                            )
                        }
                    } else {
                        TextButton(onClick = { isEditingSynonym = true }) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add synonym")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ExerciseDetailSheet(
    detail: ExerciseDetail,
    profile: UserProfile?,
    isGeneratingDescription: Boolean,
    forceExpanded: Boolean = false,
    openDescriptionInitially: Boolean = false,
    onDismiss: () -> Unit,
    onGenerateDescription: () -> Unit,
    recommendationBias: RecommendationBias,
    onSetRecommendationBias: (RecommendationBias) -> Unit,
    onResetRecommendationPreferenceScore: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenExerciseHistory: () -> Unit,
    onSaveExerciseNote: (String) -> Unit,
    onSaveExerciseVideoLink: (Long?, String, String) -> Unit,
    onDeleteExerciseVideoLink: (Long) -> Unit,
    onAddToBuilder: () -> Unit,
    onExploreFamily: () -> Unit,
    onAddToMyPlan: (() -> Unit)?,
    aiSearchQueryToSave: String? = null,
    onSaveSynonym: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    val showPersonalNoteCard = profile?.devExerciseDetailPersonalNoteVisible != false
    val showLearnedPreferenceCard = profile?.devExerciseDetailLearnedPreferenceVisible != false
    var noteDraft by rememberSaveable(detail.summary.id, detail.notes) { mutableStateOf(detail.notes.orEmpty()) }
    var showDescriptionSheet by rememberSaveable(detail.summary.id) { mutableStateOf(false) }
    var isAddingVideoLink by rememberSaveable(detail.summary.id) { mutableStateOf(false) }
    var newVideoLabelDraft by rememberSaveable(detail.summary.id) { mutableStateOf("") }
    var newVideoUrlDraft by rememberSaveable(detail.summary.id) { mutableStateOf("") }
    val persistedNote = detail.notes.orEmpty()
    val hasUnsavedNoteChanges = noteDraft != persistedNote
    val encodedQuery = remember(detail.summary.name) {
        java.net.URLEncoder.encode("${detail.summary.name.trim()} exercise tutorial", Charsets.UTF_8.name())
    }
    LaunchedEffect(openDescriptionInitially, detail.summary.id) {
        if (openDescriptionInitially) {
            showDescriptionSheet = true
        }
    }
    ToastLiftModalBottomSheet(
        onDismissRequest = onDismiss,
        skipPartiallyExpanded = forceExpanded,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    LeadingBadge(
                        label = equipmentBadgeLabel(detail.summary.equipment),
                        accent = accentForKey(detail.summary.equipment),
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SelectionContainer {
                            Text(
                                detail.summary.name,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            "${detail.summary.bodyRegion} • ${detail.summary.targetMuscleGroup} • ${detail.summary.equipment}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (detail.summary.favorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                            contentDescription = if (detail.summary.favorite) "Remove favorite" else "Add favorite",
                            tint = if (detail.summary.favorite) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onOpenExerciseHistory) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = "Open exercise history",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniTag(detail.summary.difficulty)
                MiniTag(detail.classification)
                MiniTag(detail.summary.mechanics ?: "Open chain")
                MiniTag(detail.posture)
                MiniTag(detail.laterality)
                detail.primeMover?.let { MiniTag("Prime: $it", accent = MaterialTheme.colorScheme.primaryContainer) }
                when (detail.summary.recommendationBias) {
                    RecommendationBias.MoreOften ->
                        MiniTag("Preference up", accent = MaterialTheme.colorScheme.primaryContainer)
                    RecommendationBias.LessOften ->
                        MiniTag("Preference down", accent = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f))
                    RecommendationBias.Neutral -> Unit
                }
            }

            FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CompactRow(
                        title = "YouTube",
                        subtitle = "Search ${detail.summary.name} exercise tutorial",
                        actionLabel = "Open",
                        onAction = {
                            openPreferredExternalLink(
                                context = context,
                                appUri = "vnd.youtube://results?search_query=$encodedQuery",
                                appPackage = "com.google.android.youtube",
                                webUrl = "https://www.youtube.com/results?search_query=$encodedQuery",
                            )
                        },
                    )
                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                    CompactRow(
                        title = "TikTok",
                        subtitle = "Search ${detail.summary.name} exercise tutorial",
                        actionLabel = "Open",
                        onAction = {
                            openPreferredExternalLink(
                                context = context,
                                appUri = "snssdk1233://search/result?keyword=$encodedQuery",
                                appPackage = "com.zhiliaoapp.musically",
                                webUrl = "https://www.tiktok.com/search?q=$encodedQuery",
                            )
                        },
                    )
                }
            }

            FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Quick details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        buildString {
                            append("Equipment: ")
                            append(detail.summary.equipment)
                            detail.summary.secondaryEquipment?.takeIf { it.isNotBlank() }?.let {
                                append(" + ")
                                append(it)
                            }
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (detail.movementPatterns.isNotEmpty()) {
                        Text("Patterns: ${detail.movementPatterns.take(3).joinToString()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (detail.planesOfMotion.isNotEmpty()) {
                        Text("Planes: ${detail.planesOfMotion.take(3).joinToString()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (detail.synonyms.isNotEmpty()) {
                        Text("Also called: ${detail.synonyms.take(4).joinToString()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TextButton(
                        onClick = { showDescriptionSheet = true },
                        modifier = Modifier.align(Alignment.Start),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Description")
                    }
                    if (LocalExerciseFamilyEnabled.current) {
                        OutlinedButton(
                            onClick = onExploreFamily,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountTree,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Explore family")
                        }
                    }
                }
            }

            FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Video links", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Only YouTube and TikTok links are supported. Bundled video links, when present, stay read-only. Added links stay on-device, are included in personal data export, and can be edited or removed.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (detail.defaultVideoLinks.isEmpty() && detail.userVideoLinks.isEmpty()) {
                        Text(
                            "No saved YouTube or TikTok links yet. Add one when you need it or use the quick search card.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    detail.defaultVideoLinks.forEachIndexed { index, link ->
                        CompactRow(
                            title = link.label,
                            subtitle = "RO default • ${link.url}",
                            actionLabel = "Open",
                            onAction = { openExternalUrl(context, link.url) },
                        )
                        if (index != detail.defaultVideoLinks.lastIndex || detail.userVideoLinks.isNotEmpty()) {
                            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                        }
                    }
                    detail.userVideoLinks.forEachIndexed { index, link ->
                        EditableExerciseVideoLinkCard(
                            link = link,
                            onOpen = { openExternalUrl(context, link.url) },
                            onSave = { label, url -> onSaveExerciseVideoLink(link.id, label, url) },
                            onDelete = {
                                link.id?.let(onDeleteExerciseVideoLink)
                            },
                        )
                        if (index != detail.userVideoLinks.lastIndex) {
                            Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                        }
                    }
                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                    if (!isAddingVideoLink) {
                        OutlinedButton(
                            onClick = { isAddingVideoLink = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Add link")
                        }
                    } else {
                        Text("Add link", fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = newVideoLabelDraft,
                            onValueChange = { newVideoLabelDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("Label") },
                            placeholder = { Text("Coach cue video") },
                        )
                        OutlinedTextField(
                            value = newVideoUrlDraft,
                            onValueChange = { newVideoUrlDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text("URL") },
                            placeholder = { Text("https://youtube.com/...") },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        ) {
                            OutlinedButton(
                                onClick = {
                                    newVideoLabelDraft = ""
                                    newVideoUrlDraft = ""
                                    isAddingVideoLink = false
                                },
                            ) {
                                Text("Cancel")
                            }
                            Button(
                                onClick = {
                                    onSaveExerciseVideoLink(null, newVideoLabelDraft, newVideoUrlDraft)
                                    if (
                                        normalizeExerciseVideoLinkLabel(newVideoLabelDraft) != null &&
                                        normalizeExerciseVideoLinkUrl(newVideoUrlDraft) != null
                                    ) {
                                        newVideoLabelDraft = ""
                                        newVideoUrlDraft = ""
                                        isAddingVideoLink = false
                                    }
                                },
                            ) {
                                Text("Save link")
                            }
                        }
                    }
                }
            }

            if (showPersonalNoteCard) {
                FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Personal note", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Private note for this exercise. It stays on-device and is included in personal data export.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 4,
                            maxLines = 6,
                            label = { Text("Notes") },
                            placeholder = { Text("Technique cues, pain triggers, setup reminders...") },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                        ) {
                            OutlinedButton(
                                onClick = { noteDraft = persistedNote },
                                enabled = hasUnsavedNoteChanges,
                            ) {
                                Text("Reset")
                            }
                            Button(
                                onClick = { onSaveExerciseNote(noteDraft) },
                                enabled = hasUnsavedNoteChanges,
                            ) {
                                Text(if (persistedNote.isBlank() && noteDraft.isBlank()) "Save" else "Save note")
                            }
                        }
                    }
                }
            }

            if (showLearnedPreferenceCard) {
                FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Learned preference", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            "Read-only score from workout feedback signals. Adding an exercise pushes it up. Removals do not change it.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "Status: ${preferenceScoreStatus(detail.summary.preferenceScoreDelta)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            "RO score: ${formatPreferenceScore(detail.summary.preferenceScoreDelta)}",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        OutlinedButton(
                            onClick = onResetRecommendationPreferenceScore,
                            enabled = detail.summary.preferenceScoreDelta != 0.0,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text("Reset to default")
                        }
                    }
                }
            }

            FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Workout recommendations", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Biases workout generation without hiding the exercise.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    RecommendationBiasToggleRow(
                        selectedBias = recommendationBias,
                        onSelect = onSetRecommendationBias,
                    )
                }
            }

            onSaveSynonym?.let { saveSynonym ->
                ExerciseSynonymsCard(
                    exerciseId = detail.summary.id,
                    synonyms = detail.synonyms,
                    aiSearchQueryToSave = aiSearchQueryToSave,
                    onSaveSynonym = saveSynonym,
                )
            }

            OutlinedButton(onClick = onAddToBuilder, modifier = Modifier.fillMaxWidth()) {
                Text("Add to Builder")
            }
            onAddToMyPlan?.let { addToMyPlan ->
                OutlinedButton(onClick = addToMyPlan, modifier = Modifier.fillMaxWidth()) {
                    Text("Add to My Plan")
                }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Close")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showDescriptionSheet) {
        ExerciseDescriptionSheet(
            exerciseName = detail.summary.name,
            description = detail.description,
            hasGeneratedDescription = detail.generatedDescription != null,
            isGeneratingDescription = isGeneratingDescription,
            onGenerateDescription = onGenerateDescription,
            onDismiss = { showDescriptionSheet = false },
        )
    }
}

@Composable
private fun ExerciseDescriptionSheet(
    exerciseName: String,
    description: String?,
    hasGeneratedDescription: Boolean,
    isGeneratingDescription: Boolean,
    onGenerateDescription: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val credentials = remember(context) { dev.toastlabs.toastlift.data.GeminiSearchCredentials(context) }
    val requiresOwnKey = dev.toastlabs.toastlift.BuildConfig.BUILD_TYPE == "zstore"
    val canGenerateDescription = description == null || hasGeneratedDescription
    var showReplaceDialog by rememberSaveable(exerciseName, hasGeneratedDescription) { mutableStateOf(false) }
    var showKeyDialog by remember { mutableStateOf(false) }
    var runAfterKeySave by remember { mutableStateOf(false) }
    val startGenerateDescription = {
        if (requiresOwnKey && !credentials.isSaved()) {
            runAfterKeySave = true
            showKeyDialog = true
        } else {
            onGenerateDescription()
        }
    }

    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Description", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                if (canGenerateDescription) {
                    OutlinedButton(
                        onClick = {
                            if (hasGeneratedDescription) {
                                showReplaceDialog = true
                            } else {
                                startGenerateDescription()
                            }
                        },
                        enabled = !isGeneratingDescription,
                    ) {
                        if (isGeneratingDescription) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (hasGeneratedDescription) "Generate again" else "Generate")
                    }
                }
            }
            Text(
                exerciseName,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (description == null) {
                        Text(
                            text = if (isGeneratingDescription) {
                                "Generating a step-by-step description."
                            } else {
                                "No description yet. Generate one ad hoc with Gemini."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        SelectionContainer {
                            Text(
                                text = description,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    if (hasGeneratedDescription) {
                        Text(
                            "RO generated description. Saved in personal data export and kept across app restarts and upgrades.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (requiresOwnKey && canGenerateDescription && !isGeneratingDescription) {
                TextButton(onClick = { runAfterKeySave = false; showKeyDialog = true }) {
                    Text("Set or change Gemini key")
                }
            }
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Close")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }

    if (showReplaceDialog) {
        ConfirmActionDialog(
            title = "Replace generated description?",
            message = "Generating again will replace the current generated description for $exerciseName.",
            confirmLabel = "Replace",
            isDestructive = false,
            onDismiss = { showReplaceDialog = false },
            onConfirm = {
                showReplaceDialog = false
                startGenerateDescription()
            },
        )
    }

    if (showKeyDialog) {
        GeminiApiKeyDialog(
            credentials = credentials,
            description = "AI descriptions send the exercise context to Google Gemini. Your key is stored privately on this device and kept across app updates.",
            confirmLabel = if (runAfterKeySave) "Save and generate" else "Save",
            onDismiss = { showKeyDialog = false },
            onSaved = {
                showKeyDialog = false
                if (runAfterKeySave) onGenerateDescription()
            },
            onCleared = { showKeyDialog = false },
        )
    }
}

private fun openExternalUrl(
    context: android.content.Context,
    webUrl: String,
) {
    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(webUrl))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(webIntent)
}

@Composable
private fun EditableExerciseVideoLinkCard(
    link: dev.toastlabs.toastlift.data.ExerciseVideoLink,
    onOpen: () -> Unit,
    onSave: (String, String) -> Unit,
    onDelete: () -> Unit,
) {
    var labelDraft by rememberSaveable(link.id, link.label) { mutableStateOf(link.label) }
    var urlDraft by rememberSaveable(link.id, link.url) { mutableStateOf(link.url) }
    val hasChanges = labelDraft != link.label || urlDraft != link.url

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Saved link", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(
            value = labelDraft,
            onValueChange = { labelDraft = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Label") },
        )
        OutlinedTextField(
            value = urlDraft,
            onValueChange = { urlDraft = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("URL") },
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        ) {
            TextButton(onClick = onOpen) {
                Text("Open")
            }
            TextButton(onClick = onDelete) {
                Text("Remove")
            }
            OutlinedButton(
                onClick = {
                    labelDraft = link.label
                    urlDraft = link.url
                },
                enabled = hasChanges,
            ) {
                Text("Reset")
            }
            Button(
                onClick = { onSave(labelDraft, urlDraft) },
                enabled = hasChanges,
            ) {
                Text("Save")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryDetailSheet(
    detail: HistoryDetail,
    showAbFlags: Boolean,
    canSaveToTemplate: Boolean = false,
    onSaveToTemplate: () -> Unit = {},
    onDismiss: () -> Unit,
    onViewReceipt: () -> Unit,
    onReuseWorkout: (HistoryReuseMode) -> Unit,
    onDeleteWorkout: () -> Unit,
    onShowExerciseDetail: (Long) -> Unit,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onOpenExerciseVideos: (Long, String) -> Unit,
) {
    var infoFlag by remember { mutableStateOf<WorkoutAbFlagSnapshot?>(null) }
    var showReuseDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showOverflowMenu by remember(detail.id) { mutableStateOf(false) }
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    detail.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                if (canSaveToTemplate) {
                    Box {
                        IconButton(
                            onClick = { showOverflowMenu = true },
                            modifier = Modifier.semantics { contentDescription = "Workout options" },
                        ) {
                            Text("⋮", style = MaterialTheme.typography.headlineMedium)
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Save changes to template") },
                                onClick = {
                                    showOverflowMenu = false
                                    onSaveToTemplate()
                                },
                            )
                        }
                    }
                }
            }
            Text(
                "${detail.startedAtUtc.replace("T", " ").removeSuffix("Z")} • ${detail.origin.replaceFirstChar { it.uppercase() }}",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StatRail(
                items = listOf(
                    Triple("Elapsed", formatMinutes(detail.durationSeconds), ""),
                    Triple("Volume", formatVolume(detail.totalVolume), ""),
                    Triple(
                        "Avg Set Gap",
                        detail.averageTimeBetweenSetCompletionsSeconds?.let(::formatMinutesSecondsLong) ?: "-",
                        "between sets",
                    ),
                    Triple("Exercises", detail.exerciseCount.toString(), "logged"),
                ),
            )
            OutlinedButton(
                onClick = { showReuseDialog = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Reuse in My Plan")
            }
            if (detail.completionReceipt != null) {
                OutlinedButton(
                    onClick = onViewReceipt,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("View Receipt")
                }
            }
            if (showAbFlags) {
                listOfNotNull(
                    detail.abFlags?.receiptExperienceFlag,
                    detail.abFlags?.completionFeedbackFlag,
                ).forEach { flag ->
                    FeatureCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f),
                        accentKey = "${flag.flagName} ${flag.variantName}",
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Applied A/B flags", fontWeight = FontWeight.SemiBold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(flag.flagName, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MiniTag(flag.variantName)
                                        MiniTag(flag.enabledStatus.replaceFirstChar { it.uppercase() })
                                    }
                                    Text(
                                        "${flag.variantKey} • ${flag.experimentKey}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { infoFlag = flag }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = "A/B flag description",
                                    )
                                }
                            }
                        }
                    }
                }
            }
            detail.exercises.forEach { exercise ->
                FeatureCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f),
                    accentKey = exercise.name,
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                ExerciseDetailBadge(
                                    label = exercise.name.trim().take(2).uppercase(),
                                    accent = accentForKey(exercise.name),
                                    onClick = { onShowExerciseDetail(exercise.exerciseId) },
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(exercise.name, fontWeight = FontWeight.SemiBold)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        MiniTag("${exercise.loggedSets}/${exercise.totalSets} sets")
                                        if (exercise.targetReps.isNotBlank()) MiniTag("${exercise.targetReps} reps")
                                    }
                                }
                            }
                            ExerciseHistoryOverflow(
                                onOpenExerciseHistory = { onOpenExerciseHistory(exercise.exerciseId, exercise.name) },
                                onOpenExerciseVideos = { onOpenExerciseVideos(exercise.exerciseId, exercise.name) },
                            )
                        }
                        Text(
                            "Volume ${formatVolume(exercise.totalVolume)} • Best ${exercise.bestReps} reps @ ${exercise.bestWeight.toLong()} lb",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            OutlinedButton(
                onClick = { showDeleteConfirmation = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Delete Workout", color = MaterialTheme.colorScheme.error)
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Close")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
    if (showDeleteConfirmation) {
        ConfirmActionDialog(
            title = "Delete workout?",
            message = "This removes ${detail.title} from history.",
            confirmLabel = "Delete",
            onDismiss = { showDeleteConfirmation = false },
            onConfirm = {
                showDeleteConfirmation = false
                onDeleteWorkout()
            },
        )
    }
    infoFlag?.let { flag ->
        AlertDialog(
            onDismissRequest = { infoFlag = null },
            title = { Text(flag.variantName) },
            text = { Text(flag.flagDescription) },
            confirmButton = {
                TextButton(onClick = { infoFlag = null }) {
                    Text("Close")
                }
            },
        )
    }
    if (showReuseDialog) {
        HistoryReuseModeDialog(
            workoutTitle = detail.title,
            onDismiss = { showReuseDialog = false },
            onSelectMode = { mode ->
                showReuseDialog = false
                onReuseWorkout(mode)
            },
        )
    }
}

internal data class ExerciseHistoryEmptyStateContent(
    val title: String,
    val subtitle: String,
)

internal fun exerciseHistorySummary(detail: ExerciseHistoryDetail): String {
    if (detail.totalEntries == 0) return "No sessions logged yet"

    val isCategoryFiltered = detail.intensityFilter != ExerciseIntensityFilter.ALL
    val categoryPrefix = if (isCategoryFiltered) "${detail.intensityFilter.label} " else ""
    val visibleTotal = if (isCategoryFiltered) detail.categoryEntryCount else detail.totalEntries
    val sessionLabel = if (visibleTotal == 1) "session" else "sessions"
    val prLabel = if (detail.entries.size == 1) "PR session" else "PR sessions"
    val withPrLabel = if (detail.prEntryCount == 1) "with PR" else "with PRs"

    return when {
        isCategoryFiltered && detail.categoryEntryCount == 0 -> "No ${detail.intensityFilter.label} sessions yet"
        detail.isPrOnlyFilterEnabled && detail.prEntryCount == 0 -> "No ${categoryPrefix}PR sessions yet"
        detail.isPrOnlyFilterEnabled -> "Showing ${detail.entries.size} ${categoryPrefix}$prLabel"
        detail.prEntryCount > 0 -> "$visibleTotal ${categoryPrefix}$sessionLabel · ${detail.prEntryCount} $withPrLabel"
        else -> "$visibleTotal ${categoryPrefix}$sessionLabel"
    }
}

internal fun exerciseHistoryEmptyState(detail: ExerciseHistoryDetail): ExerciseHistoryEmptyStateContent {
    return when {
        detail.totalEntries == 0 -> ExerciseHistoryEmptyStateContent(
            title = "No exercise history yet",
            subtitle = "Complete a workout with this exercise and the performed sets will appear here.",
        )

        detail.intensityFilter != ExerciseIntensityFilter.ALL && detail.categoryEntryCount == 0 ->
            ExerciseHistoryEmptyStateContent(
                title = "No ${detail.intensityFilter.label} sessions yet",
                subtitle = "Switch to All to view every logged session for this exercise.",
            )

        detail.isPrOnlyFilterEnabled -> ExerciseHistoryEmptyStateContent(
            title = "No PR entries yet",
            subtitle = "Turn off PRs only to view every logged session for this exercise.",
        )

        else -> ExerciseHistoryEmptyStateContent(
            title = "No exercise history yet",
            subtitle = "Complete a workout with this exercise and the performed sets will appear here.",
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ExerciseHistorySheet(
    detail: ExerciseHistoryDetail,
    trend: ExerciseTrendPresentation?,
    sparkline: ExerciseMicroSparkline?,
    liveExercise: SessionExercise?,
    viewMode: ExerciseHistoryViewMode,
    onSelectViewMode: (ExerciseHistoryViewMode) -> Unit,
    birdsEyeSortOrder: BirdsEyeSortOrder,
    onToggleBirdsEyeSortOrder: () -> Unit,
    onTogglePrOnly: (Boolean) -> Unit,
    onSelectIntensityFilter: (ExerciseIntensityFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    val emptyState = if (detail.entries.isEmpty()) exerciseHistoryEmptyState(detail) else null
    val hasHistoryOrLive = detail.totalEntries > 0 || liveExercise != null
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    detail.exerciseName,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    exerciseHistorySummary(detail),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExerciseHistoryViewModeToggle(
                    selected = viewMode,
                    enabled = hasHistoryOrLive,
                    onSelect = onSelectViewMode,
                )
                ExerciseHistoryPrFilter(
                    selected = detail.isPrOnlyFilterEnabled,
                    onClick = { onTogglePrOnly(!detail.isPrOnlyFilterEnabled) },
                    enabled = detail.totalEntries > 0,
                )
            }
            ExerciseHistoryIntensityFilterRow(
                selected = detail.intensityFilter,
                enabled = hasHistoryOrLive,
                onSelect = onSelectIntensityFilter,
            )
            if (trend != null && detail.totalEntries > 0) {
                ExerciseTrendHeaderCard(presentation = trend)
            }
            if (emptyState != null) {
                SuggestionRow(
                    title = emptyState.title,
                    subtitle = emptyState.subtitle,
                    badge = if (detail.totalEntries == 0) "New" else "Filter",
                )
            }
            if (viewMode == ExerciseHistoryViewMode.BirdsEye) {
                if (detail.entries.isNotEmpty() || liveExercise != null) {
                    ExerciseHistoryBirdsEyeTable(
                        entries = detail.entries,
                        sortOrder = birdsEyeSortOrder,
                        onToggleSortOrder = onToggleBirdsEyeSortOrder,
                        liveExercise = liveExercise,
                        showRowIntensityLabels = detail.intensityFilter == ExerciseIntensityFilter.ALL,
                        sparkline = sparkline,
                    )
                }
            } else {
                detail.entries.forEach { entry ->
                    ExerciseHistoryEntryCard(entry = entry)
                }
                if (liveExercise != null) {
                    ExerciseHistoryLiveEntryCard(
                        liveExercise = liveExercise,
                        entries = detail.entries,
                    )
                }
            }
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                ),
            ) {
                Text("Close")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun ExerciseHistoryPrFilter(
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val surface = MaterialTheme.colorScheme.surface
    val accent = MaterialTheme.colorScheme.primary
    val container = if (selected) {
        accent.copy(alpha = 0.12f).compositeOver(surface)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.24f).compositeOver(surface)
    }
    val content = if (selected) {
        accent
    } else {
        MaterialTheme.colorScheme.onSurface
    }.copy(alpha = if (enabled) 1f else 0.48f)
    val border = if (selected) accent.copy(alpha = 0.48f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.32f)
    val checkboxBorder = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.72f else 0.38f)

    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(container)
            .border(BorderStroke(1.dp, border), RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, role = Role.Checkbox, onClick = onClick)
            .semantics {
                contentDescription = "PRs only"
                stateDescription = if (selected) "On" else "Off"
            }
            .heightIn(min = 38.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(if (selected) accent else Color.Transparent)
                .border(BorderStroke(1.5.dp, checkboxBorder), RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Text(
            text = "PRs only",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = content,
            maxLines = 1,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExerciseVideosSheet(detail: ExerciseVideoLinks, onDismiss: () -> Unit) {
    val context = LocalContext.current
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(detail.exerciseName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "Open native YouTube or TikTok search if installed. Otherwise fall back to the browser.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CompactRow(
                        title = "YouTube",
                        subtitle = "Search ${detail.exerciseName} exercise tutorial",
                        actionLabel = "Open",
                        onAction = {
                            openPreferredExternalLink(
                                context = context,
                                appUri = detail.youtubeAppUri,
                                appPackage = "com.google.android.youtube",
                                webUrl = detail.youtubeWebUrl,
                            )
                        },
                    )
                    Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f))
                    CompactRow(
                        title = "TikTok",
                        subtitle = "Search ${detail.exerciseName} exercise tutorial",
                        actionLabel = "Open",
                        onAction = {
                            openPreferredExternalLink(
                                context = context,
                                appUri = detail.tiktokAppUri,
                                appPackage = "com.zhiliaoapp.musically",
                                webUrl = detail.tiktokWebUrl,
                            )
                        },
                    )
                }
            }
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                Text("Close")
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseHistoryEntryCard(entry: dev.toastlabs.toastlift.data.ExerciseHistoryEntry) {
    FeatureCard(containerColor = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(formatEntryDate(entry.workoutOccurredAtUtc), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            val prCount = entry.workingSets.sumOf { set ->
                listOf(set.isRepPr, set.isWeightPr, set.isVolumePr).count { it }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MiniTag(entry.intensityCategory.label, accent = MaterialTheme.colorScheme.surfaceVariant)
                if (prCount > 0) {
                    MiniTag("$prCount personal record${if (prCount == 1) "" else "s"}", accent = MaterialTheme.colorScheme.tertiaryContainer)
                }
                entry.lastSetRepsInReserve?.let {
                    MiniTag("RIR ${formatRirLabel(it)}", accent = MaterialTheme.colorScheme.primaryContainer)
                }
                entry.lastSetRpe?.let {
                    MiniTag("RPE ${formatRpeLabel(it)}", accent = MaterialTheme.colorScheme.secondaryContainer)
                }
            }
            Text("Working sets", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            entry.workingSets.forEach { set ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    LeadingBadge(label = set.setNumber.toString())
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            buildString {
                                append(set.reps?.toString() ?: "--")
                                append(" reps")
                                set.weight?.takeIf { it > 0 }?.let {
                                    append(" x ")
                                    append(it.toLong())
                                    append(" lb")
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (set.isRepPr) MiniTag("Rep PR", accent = MaterialTheme.colorScheme.primaryContainer)
                            if (set.isWeightPr) MiniTag("Weight PR", accent = MaterialTheme.colorScheme.primaryContainer)
                            if (set.isVolumePr) MiniTag("Volume PR", accent = MaterialTheme.colorScheme.primaryContainer)
                        }
                    }
                }
            }
            if (entry.estimatedOneRepMax != null) {
                Text("Est. 1RM", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Text(
                    "${entry.estimatedOneRepMax.toLong()} lb",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
            }
            StatRail(
                items = listOf(
                    Triple("Weight", "${entry.bestWeight.toLong()}", "lb"),
                    Triple("Volume", formatCompactNumber(entry.totalVolume), "lb"),
                    Triple("Sets", entry.workingSets.size.toString(), "logged"),
                ),
                valueFontWeight = FontWeight.Medium,
                compactValues = true,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExerciseHistoryLiveEntryCard(
    liveExercise: SessionExercise,
    entries: List<dev.toastlabs.toastlift.data.ExerciseHistoryEntry>,
) {
    val liveRow = remember(liveExercise, entries) {
        buildExerciseHistoryLiveRow(liveExercise = liveExercise, entries = entries)
    }
    val orderedSets = remember(liveExercise) {
        liveExercise.sets.sortedBy { it.setNumber }
    }
    val accent = MaterialTheme.colorScheme.primary
    FeatureCard(
        containerColor = accent.copy(alpha = 0.08f).compositeOver(MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Current workout",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                MiniTag("LIVE", accent = MaterialTheme.colorScheme.primaryContainer)
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MiniTag(liveRow.intensityCategory.label, accent = MaterialTheme.colorScheme.surfaceVariant)
                if (liveRow.isModifiedFromPrescription) {
                    MiniTag("Edited", accent = MaterialTheme.colorScheme.secondaryContainer)
                }
                liveRow.deltaLabel?.let { delta ->
                    MiniTag("vs last: $delta", accent = MaterialTheme.colorScheme.tertiaryContainer)
                }
            }
            Text("Current sets", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            orderedSets.forEach { set ->
                val resolvedWeight = set.weight.trim().toDoubleOrNull()
                    ?: set.recommendedWeight.trim().toDoubleOrNull()
                val resolvedReps = set.reps.trim().toIntOrNull()
                    ?: set.recommendedReps
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    LeadingBadge(label = set.setNumber.toString())
                    Text(
                        buildString {
                            append(resolvedReps?.toString() ?: "--")
                            append(" reps")
                            resolvedWeight?.takeIf { it > 0.0 }?.let {
                                append(" x ")
                                append(formatBirdsEyeWeightValue(it))
                                append(" lb")
                            }
                            if (set.completed) {
                                append(" · Done")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun RichHeroCard(
    eyebrow: String,
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    val accentSet = accentForKey("$eyebrow $title")
    val heroContainer = MaterialTheme.colorScheme.surface
    val heroPrimary = readableTextColorFor(heroContainer)
    val heroSecondary = readableMutedTextColorFor(heroContainer)
    val uiColors = LocalUiColors.current
    FeatureCard(
        containerColor = heroContainer,
        contentColor = heroPrimary,
        accentKey = "$eyebrow $title",
    ) {
        CompositionLocalProvider(LocalContentColor provides heroPrimary) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = {
                Text(eyebrow.uppercase(), style = MaterialTheme.typography.labelLarge, color = accentSet.color, fontWeight = FontWeight.Bold)
                Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = heroPrimary)
                Text(subtitle, color = heroSecondary)
                Divider(color = uiColors.chromeDivider)
                content()
            })
        }
    }
}

@Composable
private fun StatRail(
    items: List<Triple<String, String, String>>,
    valueFontWeight: FontWeight = FontWeight.Bold,
    compactValues: Boolean = false,
) {
    val valueStyle = if (compactValues) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleLarge
    val metricLabelAccent = MaterialTheme.colorScheme.primary.copy(
        alpha = if (LocalToastLiftIsDarkTheme.current) 0.28f else 0.18f,
    )
    val rows = if (items.size >= 4) items.chunked(2) else listOf(items)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
        rows.forEach { rowItems ->
            val isThreeCol = rowItems.size >= 3
            val cardPadding = if (isThreeCol) 8.dp else 12.dp
            val rowSpacing = if (isThreeCol) 8.dp else 10.dp
            val rowHasSuffix = rowItems.any { it.third.isNotBlank() }
            Row(horizontalArrangement = Arrangement.spacedBy(rowSpacing), modifier = Modifier.fillMaxWidth()) {
                rowItems.forEach { (label, value, suffix) ->
                    val cardContainer = MaterialTheme.colorScheme.surface
                    val cardPrimary = readableTextColorFor(cardContainer)
                    val cardSecondary = readableMutedTextColorFor(cardContainer)
                    Card(
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = cardContainer,
                            contentColor = cardPrimary,
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                    ) {
                        Column(
                            modifier = Modifier.padding(cardPadding),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StatRailMetricTag(label = label, accent = metricLabelAccent)
                            Text(
                                value,
                                style = valueStyle,
                                fontWeight = valueFontWeight,
                                softWrap = true,
                                color = cardPrimary,
                            )
                            if (rowHasSuffix) {
                                Text(
                                    suffix,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cardSecondary,
                                    softWrap = true,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatRailMetricTag(
    label: String,
    accent: Color,
) {
    val colors = toneChipColors(tint = accent)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(colors.container)
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = compactStatRailLabel(label).uppercase(),
            color = colors.content,
            fontFamily = MonoFamily,
            fontSize = 8.sp,
            lineHeight = 10.sp,
            letterSpacing = 0.02.em,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            softWrap = true,
        )
    }
}

private fun compactStatRailLabel(label: String): String {
    return when (label.lowercase(Locale.US)) {
        "weekly target" -> "Target"
        "recent work" -> "Recent"
        "active days" -> "Active"
        "weekly pace" -> "Pace"
        "total workouts" -> "Workouts"
        "total time" -> "Time"
        "avg duration" -> "Avg dur."
        "avg volume" -> "Avg vol."
        "best volume" -> "Best vol."
        "completed sets" -> "Sets"
        "logged exercises" -> "Exercises"
        "avg exercises" -> "Avg moves"
        "busiest day" -> "Busiest"
        "top exercise" -> "Top move"
        "top equipment" -> "Equipment"
        "last swing" -> "Swing"
        else -> if (label.length <= 11) {
            label
        } else {
            label.split(' ', '-', '/')
                .firstOrNull { it.isNotBlank() }
                ?.take(11)
                ?: label.take(11)
        }
    }
}

@Composable
private fun SuggestionRow(title: String, subtitle: String, badge: String) {
    val accent = accentForKey("$title $badge")
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        LeadingBadge(label = badge.take(2).uppercase(), accent = accent)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun WorkoutPreviewStack(
    exercises: List<WorkoutExercise>,
    footer: String,
    recommendationBiasByExerciseId: Map<Long, RecommendationBias>,
    onOpenExerciseHistory: (Long, String) -> Unit,
    onOpenExerciseVideos: (Long, String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        exercises.take(3).forEach { exercise ->
            WorkoutExerciseHistoryRow(
                title = exercise.name,
                subtitle = "${exercise.sets} sets • ${exercise.repRange} reps",
                detail = exercise.targetMuscleGroup.ifBlank { exercise.equipment },
                equipment = exercise.equipment,
                recommendationBias = recommendationBiasByExerciseId[exercise.exerciseId] ?: RecommendationBias.Neutral,
                onOpenExerciseHistory = { onOpenExerciseHistory(exercise.exerciseId, exercise.name) },
                onOpenExerciseVideos = { onOpenExerciseVideos(exercise.exerciseId, exercise.name) },
            )
        }
        Text(footer, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun TemplateListRow(
    template: TemplateSummary,
    onStart: () -> Unit,
    onEdit: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val accent = accentForKey(template.name)
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onEdit)
                .semantics(mergeDescendants = true) {
                    contentDescription = "Edit ${template.name}"
                    role = Role.Button
                }
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LeadingBadge(label = template.name.take(2).uppercase(), accent = accent)
            Column(modifier = Modifier.weight(1f)) {
                Text(template.name, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text("${template.exerciseCount} exercises", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Reusable template", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(text = "Start", color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(onClick = onStart).padding(8.dp))
        Box {
            IconButton(onClick = { expanded = true }) {
                Text(
                    "⋮",
                    modifier = Modifier.semantics { contentDescription = "Template actions" },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                DropdownMenuItem(text = { Text("Start") }, onClick = { expanded = false; onStart() })
                DropdownMenuItem(text = { Text("Edit") }, onClick = { expanded = false; onEdit() })
                DropdownMenuItem(text = { Text("Rename") }, onClick = { expanded = false; onRename() })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { expanded = false; onDelete() })
            }
        }
    }
}

@Composable
private fun WorkoutListRow(
    title: String,
    subtitle: String,
    detail: String,
    actionLabel: String,
    onAction: () -> Unit,
    showAction: Boolean = true,
) {
    val accent = accentForKey("$title $detail")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(modifier = Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            LeadingBadge(label = title.take(2).uppercase(), accent = accent)
            Column {
                Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (detail.isNotBlank()) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (showAction) {
            Text(text = actionLabel, color = MaterialTheme.colorScheme.primary, modifier = Modifier.clickable(onClick = onAction).padding(8.dp))
        }
    }
}

private fun effectiveTemplateExerciseIds(state: AppUiState): Map<Long, Set<Long>> {
    val idsByTemplate = state.templateExerciseIds.mapValues { (_, ids) -> ids.toMutableSet() }.toMutableMap()
    state.todayEditingTemplateId?.let { templateId ->
        idsByTemplate[templateId] = state.todayEditingTemplateItems.mapTo(linkedSetOf()) { it.exerciseId }
    }
    state.editingTemplateId?.let { templateId ->
        idsByTemplate[templateId] = state.manualWorkoutItems.mapTo(linkedSetOf()) { it.exerciseId }
    }
    return idsByTemplate
}

@Composable
private fun ExerciseTemplatePickerDialog(
    exercise: ExerciseSummary,
    templates: List<TemplateSummary>,
    templateExerciseIds: Map<Long, Set<Long>>,
    onDismiss: () -> Unit,
    onSelectTemplate: (TemplateSummary) -> Unit,
    onCreateNewTemplate: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to existing template") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    exercise.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (templates.isEmpty()) {
                    Text(
                        "No saved templates yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    templates.forEach { template ->
                        val alreadyPresent = templateExerciseIds[template.id]?.contains(exercise.id) == true
                        OutlinedButton(
                            onClick = { onSelectTemplate(template) },
                            enabled = !alreadyPresent,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Text(template.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    if (alreadyPresent) {
                                        "Already contains this exercise"
                                    } else {
                                        "${template.exerciseCount} exercise${if (template.exerciseCount == 1) "" else "s"}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                    }
                }
                TextButton(onClick = onCreateNewTemplate, modifier = Modifier.fillMaxWidth()) {
                    Text("Create new template")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun TemplateNameDialog(
    title: String,
    initialValue: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember(initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                singleLine = true,
                label = { Text("Name") },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }, enabled = value.isNotBlank()) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun HistoryReuseModeDialog(
    workoutTitle: String,
    onDismiss: () -> Unit,
    onSelectMode: (HistoryReuseMode) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reuse in My Plan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Choose how $workoutTitle should land in My Plan before you start it.")
                OutlinedButton(
                    onClick = { onSelectMode(HistoryReuseMode.ExactCopy) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("Exact copy", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Keep the same exercises and prefill the logged sets, reps, and weights.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Button(
                    onClick = { onSelectMode(HistoryReuseMode.RefreshPrescription) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(horizontalAlignment = Alignment.Start) {
                        Text("Refresh through engine", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Keep the exercise list but recompute the current prescription before editing.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    isDestructive: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    confirmLabel,
                    color = if (isDestructive) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun WorkoutExerciseHistoryRow(
    title: String,
    subtitle: String,
    detail: String,
    equipment: String,
    recommendationBias: RecommendationBias = RecommendationBias.Neutral,
    onShowDetail: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String = "Remove",
    onOpenExerciseHistory: () -> Unit,
    onOpenExerciseVideos: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onShowDetail != null) Modifier.clickable(onClick = onShowDetail) else Modifier),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LeadingBadge(label = equipmentBadgeLabel(equipment), accent = accentForKey(equipment))
            Column {
                Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (detail.isNotBlank()) {
                    Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        ExerciseHistoryOverflow(
            recommendationBias = recommendationBias,
            onShowDetail = onShowDetail,
            onRemove = onRemove,
            removeLabel = removeLabel,
            onOpenExerciseHistory = onOpenExerciseHistory,
            onOpenExerciseVideos = onOpenExerciseVideos,
        )
    }
}

@Composable
private fun BuilderExerciseRow(
    title: String,
    subtitle: String,
    equipment: String,
    recommendationBias: RecommendationBias,
    onRemove: () -> Unit,
    onOpenExerciseHistory: () -> Unit,
    onOpenExerciseVideos: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LeadingBadge(label = equipmentBadgeLabel(equipment), accent = accentForKey(equipment))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Text(
            text = "Remove",
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.clickable(onClick = onRemove).padding(8.dp),
        )
        ExerciseHistoryOverflow(
            recommendationBias = recommendationBias,
            onOpenExerciseHistory = onOpenExerciseHistory,
            onOpenExerciseVideos = onOpenExerciseVideos,
        )
    }
}

@Composable
private fun ExerciseHistoryOverflow(
    recommendationBias: RecommendationBias = RecommendationBias.Neutral,
    onShowDetail: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String = "Remove",
    onOpenExerciseHistory: () -> Unit,
    onOpenExerciseVideos: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RecommendationBiasIndicator(recommendationBias)
            IconButton(onClick = { expanded = true }) {
                Text(
                    "⋮",
                    modifier = Modifier.semantics { contentDescription = "Exercise row actions" },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            onShowDetail?.let { showDetail ->
                DropdownMenuItem(
                    text = { Text("Details") },
                    onClick = {
                        expanded = false
                        showDetail()
                    },
                )
            }
            onRemove?.let { remove ->
                DropdownMenuItem(
                    text = { Text(removeLabel) },
                    onClick = {
                        expanded = false
                        remove()
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Exercise history") },
                onClick = {
                    expanded = false
                    onOpenExerciseHistory()
                },
            )
            DropdownMenuItem(
                text = { Text("Videos") },
                onClick = {
                    expanded = false
                    onOpenExerciseVideos()
                },
            )
        }
    }
}

private fun preferenceScoreStatus(score: Double): String = when {
    score > 0.0 -> "Upgraded in preference"
    score < 0.0 -> "Downgraded in preference"
    else -> "Default"
}

private fun formatPreferenceScore(score: Double): String =
    String.format(java.util.Locale.US, "%+.1f", score)

@Composable
private fun RecommendationBiasToggleRow(
    selectedBias: RecommendationBias,
    onSelect: (RecommendationBias) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        RecommendationBiasSwitchRow(
            label = "Recommend more often",
            checked = selectedBias == RecommendationBias.MoreOften,
            onCheckedChange = { checked ->
                onSelect(if (checked) RecommendationBias.MoreOften else RecommendationBias.Neutral)
            },
        )
        RecommendationBiasSwitchRow(
            label = "Recommend less often",
            checked = selectedBias == RecommendationBias.LessOften,
            onCheckedChange = { checked ->
                onSelect(if (checked) RecommendationBias.LessOften else RecommendationBias.Neutral)
            },
        )
    }
}

@Composable
private fun RecommendationBiasSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    SettingsSwitchRow(
        label = label,
        checked = checked,
        onCheckedChange = onCheckedChange,
    )
}

@Composable
private fun SettingsDropdownRow(
    label: String,
    selected: CustomExerciseAiModelOption,
    options: List<CustomExerciseAiModelOption>,
    onSelect: (CustomExerciseAiModelOption) -> Unit,
    supportingText: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)),
    ) {
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .heightIn(min = 56.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = if (supportingText == null) 1 else 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!supportingText.isNullOrBlank()) {
                        Text(
                            text = supportingText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.widthIn(min = 116.dp, max = 172.dp),
                ) {
                    Text(
                        text = selected.label,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = selected.providerLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = option.label,
                                    fontWeight = if (option.id == selected.id) FontWeight.SemiBold else FontWeight.Normal,
                                )
                                Text(
                                    text = "${option.providerLabel} / ${option.modelLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                        onClick = {
                            expanded = false
                            onSelect(option)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    supportingText: String? = null,
) {
    Surface(
        color = if (checked) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(
            1.dp,
            if (checked) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
            },
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onCheckedChange(!checked) }
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .heightIn(min = 56.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = if (supportingText == null) 1 else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!supportingText.isNullOrBlank()) {
                    Text(
                        text = supportingText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
            )
        }
    }
}

@Composable
private fun RecommendationBiasIndicator(bias: RecommendationBias) {
    if (bias == RecommendationBias.Neutral) return
    val uiColors = LocalUiColors.current
    val tint = when (bias) {
        RecommendationBias.MoreOften -> uiColors.recommendationMoreOften
        RecommendationBias.LessOften -> uiColors.recommendationLessOften
        RecommendationBias.Neutral -> Color.Unspecified
    }
    Text(
        text = if (bias == RecommendationBias.MoreOften) "^" else "v",
        modifier = Modifier.width(16.dp),
        color = tint,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun LeadingBadge(
    label: String,
    accent: GlowAccent? = null,
    textColor: Color = Color.Unspecified,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(10.dp),
    containerColor: Color = Color.Unspecified,
    borderColor: Color = Color.Unspecified,
) {
    val resolvedAccent = accent ?: emberAccent
    val resolvedContainerColor = if (containerColor == Color.Unspecified) resolvedAccent.color else containerColor
    val resolvedBorderColor = if (borderColor == Color.Unspecified) {
        resolvedAccent.color.copy(alpha = 0.2f)
    } else {
        borderColor
    }
    Card(
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        border = BorderStroke(1.dp, resolvedBorderColor),
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .background(resolvedContainerColor, shape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                fontSize = when {
                    label.length >= 4 -> 12.sp
                    label.length == 3 -> 13.sp
                    else -> 15.sp
                },
                fontWeight = FontWeight.Black,
                color = if (textColor == Color.Unspecified) resolvedAccent.textOnAccent else textColor,
            )
        }
    }
}

@Composable
internal fun MiniTag(
    text: String,
    accent: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val colors = toneChipColors(tint = accent)
    // DESIGN.md §5 MiniTag shape/spacing with contrast-safe text over
    // the composited accent tint. Uses a 12.dp radius so single-line tags
    // stay pill-shaped while long cues wrap cleanly without ellipsis.
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.container)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text.uppercase(),
            color = colors.content,
            fontFamily = MonoFamily,
            fontSize = 9.sp,
            lineHeight = 12.sp,
            letterSpacing = 0.08.em,
            fontWeight = FontWeight.Medium,
            softWrap = true,
        )
    }
}

@Composable
private fun TextButtonLike(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    )
}

@Composable
private fun SkeletonLine(width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp = 14.dp) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .background(MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small),
    )
}

@Composable
private fun SkeletonBlock(width: androidx.compose.ui.unit.Dp, height: androidx.compose.ui.unit.Dp) {
    Box(
        modifier = Modifier
            .width(width)
            .height(height)
            .background(MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.medium),
    )
}

/**
 * Card variant per DESIGN.md §5.
 * - Flat: surface color, no border, no elevation, RoundedCornerShape(16.dp), 20dp padding
 * - Tinted: surface + 8% accent color tint, no border
 * - Hero: gradient background, 28dp padding, no border, larger
 * - Outlined: 1dp outline in surfaceVariant color
 *
 * The 2dp top accent bar from the old Settings-style design is GONE.
 * To indicate an accent, place a [MiniTag] pill in card content instead.
 */
enum class FeatureCardVariant {
    Flat,
    Tinted,
    Hero,
    Outlined,
}

@Composable
internal fun FeatureCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    contentColor: Color = Color.Unspecified,
    border: BorderStroke? = null,
    elevation: androidx.compose.ui.unit.Dp = 0.dp,
    fullWidth: Boolean = true,
    accentKey: String? = null,
    variant: FeatureCardVariant = FeatureCardVariant.Flat,
    content: @Composable () -> Unit,
) {
    val accent = if (accentKey != null) accentForKey(accentKey) else fallbackAccentForContainer(containerColor)
    val resolvedContentColor = if (contentColor == Color.Unspecified) {
        readableTextColorFor(containerColor)
    } else {
        contentColor
    }
    val cardShape = RoundedCornerShape(16.dp)
    val cardPadding = if (variant == FeatureCardVariant.Hero) 28.dp else 20.dp

    // Resolve container color per variant.
    val resolvedContainerColor = when (variant) {
        FeatureCardVariant.Tinted -> accent.color.copy(alpha = 0.08f).compositeOver(containerColor)
        else -> containerColor
    }

    // Resolve border per variant — the top accent bar is GONE.
    val resolvedBorder: BorderStroke? = when {
        border != null -> border
        variant == FeatureCardVariant.Outlined -> BorderStroke(1.dp, MaterialTheme.colorScheme.surfaceVariant)
        else -> null
    }

    // Hero variant gets a gradient background drawn beneath the surface.
    val heroGradient = if (variant == FeatureCardVariant.Hero) {
        Brush.linearGradient(
            colors = if (LocalToastLiftIsDarkTheme.current) {
                listOf(Color(0xFF0A0A0B), Color(0xFF1A1A0E))
            } else {
                listOf(Color(0xFFFAF8F5), Color(0xFFEFEAF6))
            },
        )
    } else {
        null
    }

    Box(
        modifier = if (fullWidth) modifier.fillMaxWidth() else modifier,
    ) {
        if (heroGradient != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(cardShape)
                    .background(heroGradient),
            )
        }
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = cardShape,
            colors = CardDefaults.cardColors(
                containerColor = if (heroGradient != null) Color.Transparent else resolvedContainerColor,
                contentColor = resolvedContentColor,
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = elevation),
            border = resolvedBorder,
        ) {
            Box(modifier = Modifier.padding(cardPadding)) {
                content()
            }
        }
    }
}

// ── Adaptive Program Engine Composables ──

@Composable
private fun ProgramLaunchCard(
    profile: UserProfile?,
    onStartProgram: () -> Unit,
) {
    val accent = accentForKey("guided program")
    FeatureCard(
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            MiniTag(
                text = "Adaptive Program",
                accent = accent.start.copy(alpha = 0.18f),
            )
            Text(
                "Build a guided training block",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                profile?.let {
                    "Get a 4-6 week plan with scheduled sessions, checkpoint reviews, and day-to-day readiness adjustments."
                } ?: "Create a guided multi-week block with scheduled sessions, checkpoint reviews, and readiness-aware adjustments.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SuggestionRow(
                    title = "Progress over randomization",
                    subtitle = "Hold onto your core lifts across the block instead of generating each workout from scratch.",
                    badge = "Plan",
                )
                SuggestionRow(
                    title = "Adjust when life gets messy",
                    subtitle = "Low energy, short time, and weekly checkpoints can steer the block without restarting it.",
                    badge = "Adaptive",
                )
            }
            Button(
                onClick = onStartProgram,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Start a Program")
            }
        }
    }
}

@Composable
private fun ProgramOverviewCard(
    overview: ProgramOverview,
    status: ProgramStatus,
    onPauseProgram: () -> Unit,
    onResumeProgram: () -> Unit,
    onEndProgram: () -> Unit,
) {
    val accent = accentForKey("program ${overview.title}")
    val progress = if (overview.totalWeeks > 0) overview.weekNumber.toFloat() / overview.totalWeeks else 0f
    val confidenceColor = when (overview.confidenceLabel) {
        "Stable" -> surgeAccent.start
        "Adjusting" -> momentumAccent.start
        else -> emberAccent.start
    }
    val adherenceColor = when {
        (overview.adherenceSnapshot?.balance ?: 0) > 0 -> surgeAccent.start
        (overview.adherenceSnapshot?.balance ?: 0) < 0 -> emberAccent.start
        else -> momentumAccent.start
    }
    FeatureCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        overview.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Week ${overview.weekNumber} of ${overview.totalWeeks}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    MiniTag(text = overview.confidenceLabel, accent = confidenceColor.copy(alpha = 0.2f))
                    overview.adherenceSnapshot?.let { snapshot ->
                        MiniTag(
                            text = "Adherence ${snapshot.displayValue}",
                            accent = adherenceColor.copy(alpha = 0.2f),
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction = progress.coerceIn(0f, 1f))
                        .height(6.dp)
                        .background(
                            accent.color,
                            shape = RoundedCornerShape(3.dp),
                        ),
                )
            }
            overview.nextSessionFocus?.let { focus ->
                Text(
                    "Next: $focus",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            overview.adherenceSnapshot?.let { snapshot ->
                Text(
                    "${snapshot.statusLabel} adherence. ${snapshot.detail}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (status == ProgramStatus.ACTIVE) {
                    OutlinedButton(onClick = onPauseProgram) {
                        Text("Pause")
                    }
                } else if (status == ProgramStatus.PAUSED) {
                    Button(onClick = onResumeProgram) {
                        Text("Resume")
                    }
                }
                TextButton(onClick = onEndProgram) {
                    Text("End program", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun CoachBriefCard(brief: String) {
    FeatureCard(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Coach Brief", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Text(brief, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun DailyCoachCard(message: DailyCoachMessage) {
    CompactSectionCard(
        title = "✨ Daily Coach",
        subtitle = "",
    ) {
        Text(
            message.text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ReadinessChipRow(
    readiness: ReadinessContext,
    onUpdateReadiness: ((ReadinessContext) -> ReadinessContext) -> Unit,
) {
    FeatureCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                "Readiness",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ReadinessChip(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                    label = "Low Energy",
                    selected = readiness.energyLevel <= 2,
                    onClick = {
                        onUpdateReadiness { it.copy(energyLevel = if (it.energyLevel <= 2) 3 else 1) }
                    },
                )
                ReadinessChip(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                    label = "Short on Time",
                    selected = readiness.timeBudgetMinutes != null && readiness.timeBudgetMinutes < 40,
                    onClick = {
                        onUpdateReadiness {
                            it.copy(timeBudgetMinutes = if (it.timeBudgetMinutes != null && it.timeBudgetMinutes < 40) null else 30)
                        }
                    },
                )
                ReadinessChip(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                    label = "Sore",
                    selected = readiness.sorenessLevel >= 4,
                    onClick = {
                        onUpdateReadiness { it.copy(sorenessLevel = if (it.sorenessLevel >= 4) 2 else 4) }
                    },
                )
            }
        }
    }
}

@Composable
private fun ReadinessChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ToastLiftFilterChip(
        modifier = modifier,
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                text = label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
    )
}

@Composable
private fun PlannedSessionCard(
    session: PlannedSession,
    exercises: List<PlannedSessionExercise>,
    onStart: () -> Unit,
    onSkip: () -> Unit,
    recoverableSkippedSession: PlannedSession?,
    onUnskip: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val focusLabel = programFocusLabel(session.focusKey)
    FeatureCard {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Up Next: $focusLabel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                if (recoverableSkippedSession != null) {
                    Box {
                        IconButton(onClick = { expanded = true }) {
                            Text(
                                "⋮",
                                modifier = Modifier.semantics { contentDescription = "Planned session actions" },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                            DropdownMenuItem(
                                text = { Text(unskipSessionMenuLabel(recoverableSkippedSession)) },
                                onClick = {
                                    expanded = false
                                    onUnskip()
                                },
                            )
                        }
                    }
                }
            }
            Text(
                "Week ${session.weekNumber} • Day ${session.dayIndex + 1} • ${session.plannedSets} sets",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            session.timeBudgetMinutes?.let { mins ->
                Text(
                    "$mins min session",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (exercises.isNotEmpty()) {
                Text(
                    "${exercises.size} planned exercises",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onStart) { Text("Start Session") }
                OutlinedButton(onClick = onSkip) { Text("Skip") }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyMuscleTargetsOverviewCard(
    summary: WeeklyMuscleTargetSummary,
    onOpen: () -> Unit,
) {
    FeatureCard(
        modifier = Modifier
            .clickable(onClick = onOpen)
            .semantics(mergeDescendants = true) {
                contentDescription = "Open weekly muscle targets"
                role = Role.Button
            },
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WeeklyMuscleTargetHexagon(
                summary = summary,
                modifier = Modifier.size(124.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MiniTag(
                    text = "This Week",
                    accent = momentumAccent.start.copy(alpha = 0.18f),
                )
                Text(
                    "Weekly Muscle Targets",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    weeklyMuscleTargetRangeLabel(summary.range),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                summary.groupSummaries.forEach { group ->
                    val progress = if (group.targetSets > 0.0) {
                        (group.completedSets / group.targetSets).coerceIn(0.0, 1.0)
                    } else {
                        0.0
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            group.label.removeSuffix(" Muscles"),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            percentString(progress),
                            style = MaterialTheme.typography.bodySmall,
                            color = weeklyMuscleAccent(group.key).start,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
                Text(
                    "All completed workouts count toward this week. Tap for the full breakdown.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WeeklyMuscleTargetHexagon(
    summary: WeeklyMuscleTargetSummary,
    modifier: Modifier = Modifier,
) {
    val uiColors = LocalUiColors.current
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)
    val outlineStrong = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)
    val outlineSoft = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f)
    val progressGradientColors = listOf(
        momentumAccent.start.copy(alpha = 0.72f),
        surgeAccent.start.copy(alpha = 0.58f),
        emberAccent.start.copy(alpha = 0.68f),
    )
    val pushRatio = summary.groupSummaries.firstOrNull { it.key == "push" }
        ?.let { if (it.targetSets > 0.0) (it.completedSets / it.targetSets).coerceIn(0.0, 1.0) else 0.0 }
        ?: 0.0
    val pullRatio = summary.groupSummaries.firstOrNull { it.key == "pull" }
        ?.let { if (it.targetSets > 0.0) (it.completedSets / it.targetSets).coerceIn(0.0, 1.0) else 0.0 }
        ?: 0.0
    val legsRatio = summary.groupSummaries.firstOrNull { it.key == "legs" }
        ?.let { if (it.targetSets > 0.0) (it.completedSets / it.targetSets).coerceIn(0.0, 1.0) else 0.0 }
        ?: 0.0
    val segmentRatios = listOf(pushRatio, pushRatio, pullRatio, pullRatio, legsRatio, legsRatio)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
            val radius = size.minDimension * 0.42f

            fun point(index: Int, scale: Double): androidx.compose.ui.geometry.Offset {
                val angle = Math.toRadians((-90.0) + (index * 60.0))
                return androidx.compose.ui.geometry.Offset(
                    x = center.x + (kotlin.math.cos(angle) * radius * scale).toFloat(),
                    y = center.y + (kotlin.math.sin(angle) * radius * scale).toFloat(),
                )
            }

            fun hexPath(scale: Double): Path = Path().apply {
                moveTo(point(0, scale).x, point(0, scale).y)
                for (index in 1 until 6) {
                    val target = point(index, scale)
                    lineTo(target.x, target.y)
                }
                close()
            }

            drawPath(
                path = hexPath(1.0),
                color = surfaceVariant,
            )
            drawPath(
                path = hexPath(1.0),
                color = outlineStrong,
                style = Stroke(width = 2.dp.toPx()),
            )
            drawPath(
                path = hexPath(0.68),
                color = outlineSoft,
                style = Stroke(width = 1.5.dp.toPx()),
            )
            drawPath(
                path = hexPath(0.36),
                color = outlineSoft,
                style = Stroke(width = 1.5.dp.toPx()),
            )

            val filledPath = Path().apply {
                moveTo(point(0, segmentRatios[0]).x, point(0, segmentRatios[0]).y)
                for (index in 1 until 6) {
                    val target = point(index, segmentRatios[index])
                    lineTo(target.x, target.y)
                }
                close()
            }
            drawPath(
                path = filledPath,
                brush = Brush.linearGradient(
                    colors = progressGradientColors,
                ),
            )
            drawPath(
                path = filledPath,
                color = uiColors.highlight.copy(alpha = 0.16f),
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                percentString(summary.overallCompletionRatio.coerceIn(0.0, 1.0)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
            )
            Text(
                "cleared",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WeeklyMuscleTargetsDetailScreen(
    summary: WeeklyMuscleTargetSummary,
    listState: LazyListState,
    expandedByGroup: SnapshotStateMap<String, Boolean>,
    onBack: () -> Unit,
    onOpenLibraryMuscleTarget: (String) -> Unit,
) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            HistoryDetailHeader(
                title = "Weekly Muscle Targets",
                onBack = onBack,
            )
        }
        item {
            Text(
                "Every completed workout, whether guided, generated, or manual, feeds these weekly targets.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        item {
            WeeklyMuscleTargetsCard(
                summary = summary,
                expandedByGroup = expandedByGroup,
                onOpenLibraryMuscleTarget = onOpenLibraryMuscleTarget,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun WeeklyMuscleTargetsCard(
    summary: WeeklyMuscleTargetSummary,
    expandedByGroup: SnapshotStateMap<String, Boolean>,
    onOpenLibraryMuscleTarget: (String) -> Unit,
) {
    val groupKeys = remember(summary.weekNumber, summary.groupSummaries) {
        summary.groupSummaries.map { it.key }.toSet()
    }
    LaunchedEffect(groupKeys) {
        expandedByGroup.keys.toList().filterNot(groupKeys::contains).forEach { key ->
            expandedByGroup.remove(key)
        }
        groupKeys.forEach { key ->
            if (!expandedByGroup.containsKey(key)) {
                expandedByGroup[key] = false
            }
        }
    }
    val progress = summary.overallCompletionRatio.coerceIn(0.0, 1.0).toFloat()

    FeatureCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Weekly Muscle Targets",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "This Week • ${weeklyMuscleTargetRangeLabel(summary.range)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                MiniTag(
                    text = percentString(summary.overallCompletionRatio.coerceIn(0.0, 1.0)),
                    accent = momentumAccent.start.copy(alpha = 0.2f),
                )
            }
            Text(
                "${decimalString(summary.completedSets)} / ${decimalString(summary.targetSets)} weighted sets cleared this week.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            summary.balanceInsight?.let { insight ->
                Text(
                    insight,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(8.dp)
                        .background(
                            momentumAccent.color,
                            shape = RoundedCornerShape(999.dp),
                        ),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                summary.groupSummaries.forEach { group ->
                    WeeklyMuscleTargetGroupCard(
                        summary = group,
                        expanded = expandedByGroup[group.key] == true,
                        onToggle = { expandedByGroup[group.key] = expandedByGroup[group.key] != true },
                        onOpenLibraryMuscleTarget = onOpenLibraryMuscleTarget,
                    )
                }
            }
            if (summary.history.isNotEmpty()) {
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Recent Weeks",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        summary.history.forEach { history ->
                            WeeklyMuscleTargetHistoryChip(
                                summary = history,
                                isCurrentWeek = history.weekNumber == summary.weekNumber,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeeklyMuscleTargetGroupCard(
    summary: WeeklyMuscleTargetGroupSummary,
    expanded: Boolean,
    onToggle: () -> Unit,
    onOpenLibraryMuscleTarget: (String) -> Unit,
) {
    val accent = weeklyMuscleAccent(summary.key)
    val progress = if (summary.targetSets > 0.0) {
        (summary.completedSets / summary.targetSets).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }

    FeatureCard(
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, accent.start.copy(alpha = 0.18f)),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LeadingBadge(
                    label = when (summary.key) {
                        "push" -> "PU"
                        "pull" -> "PL"
                        "legs" -> "LG"
                        else -> summary.label.take(2).uppercase()
                    },
                    accent = accent,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        summary.label,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "${decimalString(summary.completedSets)} / ${decimalString(summary.targetSets)} sets",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        weeklyMuscleTargetRemainingLabel(summary.completedSets, summary.targetSets),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    weeklyMuscleTargetOverageLabel(summary.completedSets, summary.targetSets)?.let { overageLabel ->
                        Text(
                            overageLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = accent.start,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse ${summary.label}" else "Expand ${summary.label}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .padding(horizontal = 14.dp)
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.7f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .height(6.dp)
                        .background(
                            accent.color,
                            shape = RoundedCornerShape(999.dp),
                        ),
                )
            }
            if (expanded) {
                Divider(
                    modifier = Modifier.padding(top = 12.dp),
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.14f),
                )
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    summary.muscleSummaries.forEach { muscle ->
                        val rowModifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .let { base ->
                                if (muscle.key.isBlank()) {
                                    base
                                } else {
                                    base
                                        .clickable(onClick = { onOpenLibraryMuscleTarget(muscle.key) })
                                        .semantics {
                                            contentDescription = "Open Library filtered to ${muscle.label}"
                                            role = Role.Button
                                        }
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                        Row(
                            modifier = rowModifier,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    muscle.label,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    "${decimalString(muscle.completedSets)} / ${decimalString(muscle.targetSets)} sets",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    weeklyMuscleTargetRemainingLabel(muscle.completedSets, muscle.targetSets),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                weeklyMuscleTargetOverageLabel(muscle.completedSets, muscle.targetSets)?.let { overageLabel ->
                                    Text(
                                        overageLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = accent.start,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        "Primary muscles = 1 set. Secondary muscles = 0.5 sets.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeeklyMuscleTargetHistoryChip(
    summary: WeeklyMuscleTargetHistorySummary,
    isCurrentWeek: Boolean,
) {
    val accent = if (isCurrentWeek) momentumAccent else surgeAccent
    FeatureCard(
        fullWidth = false,
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f),
        border = BorderStroke(
            1.dp,
            if (isCurrentWeek) accent.start.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.14f),
        ),
        elevation = 4.dp,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                percentString(summary.completionRatio.coerceIn(0.0, 1.0)),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Black,
            )
            Text(
                weeklyMuscleTargetRangeLabel(summary.range),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (summary.bucketCompletionRatios.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    muscleTargetBuckets().forEach { bucket ->
                        summary.bucketCompletionRatios[bucket.key]?.let { ratio ->
                            MiniTag(
                                text = "${bucket.label.take(2).uppercase()} ${percentString(ratio.coerceIn(0.0, 1.0))}",
                                accent = weeklyMuscleAccent(bucket.key).start.copy(alpha = 0.16f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun weeklyMuscleAccent(key: String): GlowAccent = when (key) {
    "push" -> momentumAccent
    "pull" -> emberAccent
    "legs" -> surgeAccent
    else -> amethystAccent
}

@Composable
private fun ProgramProgressCard(summary: ProgramProgressSummary) {
    val clearedSessions = summary.totalSessions - summary.remainingSessions
    val progress = if (summary.totalSessions > 0) clearedSessions.toFloat() / summary.totalSessions else 0f
    val reviewValue = if (summary.totalCheckpoints > 0) {
        "${summary.completedCheckpoints}/${summary.totalCheckpoints}"
    } else {
        "None"
    }

    FeatureCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Program Progress",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "$clearedSessions of ${summary.totalSessions} sessions cleared across ${summary.totalWeeks} weeks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .height(8.dp)
                        .background(
                            surgeAccent.color,
                            shape = RoundedCornerShape(999.dp),
                        ),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ProgramProgressMetric(
                    label = "Cleared",
                    value = "$clearedSessions/${summary.totalSessions}",
                    accent = surgeAccent,
                    modifier = Modifier.weight(1f),
                )
                ProgramProgressMetric(
                    label = "Weeks",
                    value = "${summary.completedWeeks}/${summary.totalWeeks}",
                    accent = momentumAccent,
                    modifier = Modifier.weight(1f),
                )
                ProgramProgressMetric(
                    label = "Reviews",
                    value = reviewValue,
                    accent = amethystAccent,
                    modifier = Modifier.weight(1f),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                summary.weekSummaries.forEach { week ->
                    ProgramProgressWeekRow(week = week)
                }
            }
        }
    }
}

@Composable
private fun ProgramProgressMetric(
    label: String,
    value: String,
    accent: GlowAccent,
    modifier: Modifier = Modifier,
) {
    FeatureCard(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            MiniTag(text = label, accent = accent.color)
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
            )
        }
    }
}

@Composable
private fun ProgramProgressWeekRow(week: ProgramWeekProgressSummary) {
    val closedSessions = week.sessionStatuses.count(::isClosedProgramSession)
    val statusAccent = when (week.statusLabel) {
        "Done", "Closed" -> surgeAccent.start.copy(alpha = 0.18f)
        "Current" -> momentumAccent.start.copy(alpha = 0.18f)
        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f)
    }
    val checkpointLabel = when (week.checkpointStatus) {
        CheckpointStatus.COMPLETED -> "Review done"
        CheckpointStatus.PENDING -> "Review ahead"
        CheckpointStatus.SKIPPED -> "Review skipped"
        null -> null
    }
    val checkpointAccent = when (week.checkpointStatus) {
        CheckpointStatus.COMPLETED -> amethystAccent.start.copy(alpha = 0.18f)
        CheckpointStatus.PENDING -> momentumAccent.start.copy(alpha = 0.18f)
        CheckpointStatus.SKIPPED -> emberAccent.start.copy(alpha = 0.18f)
        null -> Color.Transparent
    }
    val detailLine = buildList {
        week.weekTypeLabel?.let { add(it) }
        if (week.totalSessions > 0) {
            add("$closedSessions/${week.totalSessions} cleared")
        }
        if (week.skippedSessions > 0) {
            add("${week.skippedSessions} skipped")
        }
    }.ifEmpty { listOf("Waiting for sessions") }.joinToString(" • ")

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    "Week ${week.weekNumber}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    detailLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                checkpointLabel?.let {
                    MiniTag(text = it, accent = checkpointAccent)
                }
                MiniTag(text = week.statusLabel, accent = statusAccent)
            }
        }
        ProgramProgressSessionStrip(week = week)
    }
}

@Composable
private fun ProgramProgressSessionStrip(week: ProgramWeekProgressSummary) {
    if (week.sessionStatuses.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        )
        return
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        week.sessionStatuses.forEach { status ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        when (status) {
                            SessionStatus.COMPLETED -> surgeAccent.start
                            SessionStatus.SKIPPED -> emberAccent.start
                            SessionStatus.MIGRATED -> amethystAccent.start.copy(alpha = 0.72f)
                            SessionStatus.IN_PROGRESS -> momentumAccent.end
                            SessionStatus.UPCOMING -> if (week.isCurrentWeek) {
                                momentumAccent.start.copy(alpha = 0.82f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.88f)
                            }
                        },
                    ),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ProgramSetupScreen(
    draft: ProgramSetupDraft,
    splitPrograms: List<TrainingSplitProgram>,
    onDraftChange: ((ProgramSetupDraft) -> ProgramSetupDraft) -> Unit,
    onStart: () -> Unit,
    onDismiss: () -> Unit,
) {
    ProtectWorkInProgressBackGesture()
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Build Your Program", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            // Goal
            Text("Goal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Strength", "Hypertrophy", "Conditioning", "Fat Loss", "General Fitness").forEach { goal ->
                    ToastLiftFilterChip(
                        selected = draft.goal == goal,
                        onClick = { onDraftChange { it.copy(goal = goal) } },
                        label = { Text(goal) },
                    )
                }
            }

            // Duration
            Text("Duration", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(4 to "4 weeks", 6 to "6 weeks", 0 to "Auto").forEach { (weeks, label) ->
                    ToastLiftFilterChip(
                        selected = draft.durationWeeks == weeks,
                        onClick = { onDraftChange { it.copy(durationWeeks = weeks) } },
                        label = { Text(label) },
                    )
                }
            }

            // Sessions per week
            Text("Sessions per week", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                weeklySessionCountOptions.forEach { count ->
                    ToastLiftFilterChip(
                        selected = draft.sessionsPerWeek == count,
                        onClick = { onDraftChange { it.copy(sessionsPerWeek = count) } },
                        label = { Text("$count") },
                    )
                }
            }

            // Split
            Text("Split", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                splitPrograms.forEach { split ->
                    ToastLiftFilterChip(
                        selected = draft.splitProgramId == split.id,
                        onClick = { onDraftChange { it.copy(splitProgramId = split.id) } },
                        label = { Text(compactSplitLabel(split.name)) },
                    )
                }
            }

            // Session time
            Text("Session time: ${draft.sessionTimeMinutes} min", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30, 45, 60, 75, 90).forEach { mins ->
                    ToastLiftFilterChip(
                        selected = draft.sessionTimeMinutes == mins,
                        onClick = { onDraftChange { it.copy(sessionTimeMinutes = mins) } },
                        label = { Text("${mins}m") },
                    )
                }
            }

            // Equipment stability
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Same gym/equipment each session?", style = MaterialTheme.typography.bodyMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ToastLiftFilterChip(
                        selected = draft.equipmentStability,
                        onClick = { onDraftChange { it.copy(equipmentStability = true) } },
                        label = { Text("Yes") },
                    )
                    ToastLiftFilterChip(
                        selected = !draft.equipmentStability,
                        onClick = { onDraftChange { it.copy(equipmentStability = false) } },
                        label = { Text("No") },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onStart,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Build My Program")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SfrDebriefSheet(
    exercises: List<SfrDebriefExercise>,
    onSubmit: (Long, SfrTag) -> Unit,
    onDismiss: () -> Unit,
) {
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("How did each exercise feel?", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(
                "Quick feedback helps the program learn which exercises work best for you.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            exercises.forEach { exercise ->
                SfrExerciseRow(
                    exerciseName = exercise.exerciseName,
                    onTag = { tag -> onSubmit(exercise.exerciseId, tag) },
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Done")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SfrExerciseRow(
    exerciseName: String,
    onTag: (SfrTag) -> Unit,
) {
    var selected by remember { mutableStateOf<SfrTag?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(exerciseName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SfrTag.entries.forEach { tag ->
                val label = when (tag) {
                    SfrTag.GREAT_STIMULUS -> "Great stimulus"
                    SfrTag.JOINT_DISCOMFORT -> "Joint discomfort"
                    SfrTag.NO_OPINION -> "No opinion"
                }
                ToastLiftFilterChip(
                    selected = selected == tag,
                    onClick = {
                        selected = tag
                        onTag(tag)
                    },
                    label = { Text(label) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CheckpointReviewSheet(
    result: CheckpointResult,
    onAccept: () -> Unit,
    onAcceptEvolution: (Long, Long) -> Unit,
    onDismiss: () -> Unit,
) {
    ToastLiftModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Checkpoint Review", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(result.summaryText, style = MaterialTheme.typography.bodyMedium)
            val actionLabel = when (result.action) {
                dev.toastlabs.toastlift.data.CheckpointAction.CONTINUE -> "Continue as planned"
                dev.toastlabs.toastlift.data.CheckpointAction.INTENSIFY -> "Increase intensity"
                dev.toastlabs.toastlift.data.CheckpointAction.EXTEND_BLOCK -> "Extend this block"
                dev.toastlabs.toastlift.data.CheckpointAction.TRIGGER_DELOAD -> "Deload recommended"
                dev.toastlabs.toastlift.data.CheckpointAction.PIVOT_EXERCISES -> "Exercise changes recommended"
                dev.toastlabs.toastlift.data.CheckpointAction.REDUCE_TO_MAINTAIN -> "Reduce to maintenance"
            }
            FeatureCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Text("Recommendation", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Text(actionLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                }
            }
            val confidenceLabel = when {
                result.newConfidenceScore >= 0.7 -> "Stable"
                result.newConfidenceScore >= 0.4 -> "Adjusting"
                else -> "Needs Review"
            }
            Text("Confidence: $confidenceLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (result.exerciseEvolutionSuggestions.isNotEmpty()) {
                Divider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                Text("Exercise Progressions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                result.exerciseEvolutionSuggestions.forEach { suggestion ->
                    EvolutionSuggestionRow(
                        suggestion = suggestion,
                        onAccept = { onAcceptEvolution(suggestion.slotId, suggestion.suggestedExerciseId) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onAccept, modifier = Modifier.fillMaxWidth()) {
                Text("Got it")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun EvolutionSuggestionRow(
    suggestion: EvolutionSuggestion,
    onAccept: () -> Unit,
) {
    FeatureCard {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                "${suggestion.currentExerciseName} → ${suggestion.suggestedExerciseName}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
            )
            Text(suggestion.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAccept) { Text("Accept") }
                OutlinedButton(onClick = {}) { Text("Defer") }
            }
        }
    }
}

@Composable
private fun ProgramWrapUpScreen(
    onStartNext: () -> Unit,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(40.dp))
            Text("Program Complete", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
            Text(
                "Great work finishing your training block.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onStartNext,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Start Next Block")
            }
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Back to Today")
            }
        }
    }
}
