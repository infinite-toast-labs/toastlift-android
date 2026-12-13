package dev.toastlabs.toastlift.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.toastlabs.toastlift.data.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.roundToInt

internal data class ProgressEntry(val key: ProgressKey?, val day: String?)
private enum class Page(val title: String) {
    Dashboard("Progress"), Exercise("Exercise progress"), Compare("Compare templates"), Coverage("Split coverage")
}

private fun LocalDate.shortDate() = format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
private fun Double.display() = String.format(Locale.US, "%.2f", this).trimEnd('0').trimEnd('.')
private fun Double.signed() = (if (this > 0) "+" else "") + display()
private fun ProgressDelta.label(unit: String?) =
    "${difference.signed()} ${unit.orEmpty()}" + (percent?.let { " (${it.signed()}%)" } ?: "")
private fun ProgressRatio.label() = percent?.let { "$count/$total · ${it.roundToInt()}%" } ?: "Insufficient data"
private fun ProgressWindow.range(first: LocalDate?): String {
    val from = start ?: first ?: return "Through ${today.shortDate()}"
    return "${from.shortDate()} – ${today.shortDate()}"
}

private fun ProgressList.label(state: AppUiState): String {
    val scope = key.scope
    val split = state.splitPrograms.find { it.id == scope.split }?.name ?: "Split #${scope.split}"
    val location = state.locationModes.find { it.id == scope.location }?.displayName ?: "Location #${scope.location}"
    val status = when {
        template == null -> " · Deleted · last recorded"
        template.archivedAtUtc != null -> " · Archived"
        else -> ""
    }
    return "$name$status · Rev ${revision ?: "?"}\n$location · $split · ${generatedWorkoutFocusDisplayName(scope.focus)}"
}

@Composable
private fun Heading(text: String) {
    Text(text, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun Note(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun Block(body: @Composable ColumnScope.() -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = body)
    }
}

@Composable
private fun <T> Picker(label: String, selected: T, choices: List<T>, name: (T) -> String, select: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text("$label · ${name(selected)}", Modifier.weight(1f))
            Text(" ▾")
        }
        DropdownMenu(open, { open = false }, Modifier.heightIn(max = 380.dp)) {
            choices.forEach { choice ->
                DropdownMenuItem(text = { Text(name(choice)) }, onClick = { open = false; select(choice) })
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun TemplateProgressDialog(
    controller: ExerciseTemplateController,
    ctx: TemplateContext,
    state: AppUiState,
    entry: ProgressEntry,
    onWorkout: (Long) -> Unit,
    onEditor: (String) -> Unit,
    onClose: () -> Unit,
) {
    if (!controller.enabled || state.activeSession != null) return
    var history by remember { mutableStateOf<ProgressHistory?>(null) }
    var error by remember { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    var route by remember { mutableStateOf(Page.Dashboard) }
    // LazyColumn can remeasure the old content before recomposition. Freeze the
    // route and its inputs together so it never reads another screen's report.
    val page = route
    var selected by remember { mutableStateOf(entry.key) }
    var period by remember { mutableStateOf(ProgressPeriod.All) }
    var calendar by remember { mutableStateOf(ProgressWindow(period, Clock.systemDefaultZone())) }
    val window = calendar.copy(period = period)
    var selectedExercise by remember { mutableStateOf<Long?>(null) }
    val exercise = selectedExercise
    // No persisted summary or shared cache. Reload after history actions, including
    // deletions beyond the first page, and when the controller is rebound.
    LaunchedEffect(controller.epoch, controller.shelf, state.history, state.selectedHistoryDetail?.id, retry) {
        if (state.selectedHistoryDetail != null) return@LaunchedEffect
        error = false
        try {
            history = controller.loadProgress()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            history = null
            error = true
        }
    }
    LaunchedEffect(period) {
        while (true) {
            calendar = ProgressWindow(period, Clock.systemDefaultZone())
            delay(15_000)
        }
    }
    fun back() {
        if (page == Page.Dashboard) onClose() else route = Page.Dashboard
    }
    Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.safeDrawingPadding().fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = ::back) { Text(if (page == Page.Dashboard) "Close" else "Back") }
                    Text(page.title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
                }
                HorizontalDivider()
                val data = history
                if (data == null) {
                    if (error) Button(onClick = { retry++ }) { Text("Retry loading progress") }
                    else LinearProgressIndicator(Modifier.fillMaxWidth())
                    return@Column
                }
                val list = data.lists[selected] ?: data.lists.values.firstOrNull { it.key.scope == ctx.scope }
                    ?: data.lists.values.firstOrNull()
                val options = data.lists.values.filter { it.key.id != list?.key?.id }
                var other by remember { mutableStateOf<ProgressKey?>(null) }
                val second = options.find { it.key == other } ?: options.firstOrNull()
                val days = list?.let { item ->
                    val split = state.splitPrograms.find { it.id == item.key.scope.split }?.name.orEmpty()
                    (siblingDaysForScope(split, item.key.scope.focus) + item.sessions.map { it.day } +
                        listOfNotNull(entry.day.takeIf { item.key == entry.key })).distinct()
                }.orEmpty()
                var selectedDay by remember(list?.key) {
                    mutableStateOf(entry.day.takeIf { list?.key == entry.key } ?: list?.sessions?.lastOrNull()?.day ?: days.firstOrNull())
                }
                val day = selectedDay
                var currentOnly by remember(list?.key) { mutableStateOf(false) }
                val current = currentOnly
                var expanded by remember { mutableStateOf(false) }
                val dashboardScroll = rememberLazyListState()
                val scroll = if (page == Page.Dashboard) dashboardScroll else key(page) { rememberLazyListState() }
                val result = key(data, list?.key, second?.key, day, current, window, page, exercise) {
                    produceState<Report?>(null) {
                        value = withContext(Dispatchers.Default) {
                            buildReport(data, list, second, window, day, current, page, exercise, ctx)
                        }
                    }
                }.value
                LazyColumn(state = scroll, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (page == Page.Dashboard) {
                        item {
                            if (list != null) {
                                Picker("List", list, data.lists.values.toList(), { it.label(state) }) { selected = it.key }
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { route = Page.Compare }) { Text("Compare templates") }
                                TextButton(onClick = { route = Page.Coverage }) { Text("Split coverage") }
                            }
                        }
                    }
                    if (page == Page.Compare && list != null && second != null) {
                        item {
                            Picker("A", list, data.lists.values.filter { it.key.id != second.key.id }, { it.label(state) }) { other = second.key; selected = it.key }
                            Picker("B", second, options, { it.label(state) }) { other = it.key }
                        }
                    }
                    item {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ProgressPeriod.entries.forEach {
                                FilterChip(period == it, { period = it }, { Text(it.label) })
                            }
                        }
                        if ((page == Page.Dashboard || page == Page.Exercise) && list != null) {
                            Picker("Day", day, listOf(null) + days,
                                { it?.let(::generatedWorkoutFocusDisplayName) ?: "All days" }) { selectedDay = it }
                            if (list.template != null && list.revision != 1) {
                                FilterChip(current, { currentOnly = !current }, { Text("Current revision only · ${list.revision}") })
                            }
                        }
                    }
                    when {
                        result == null -> item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
                        page == Page.Coverage -> coverageContent(data, ctx, window, result.coverage!!, expanded,
                            { expanded = !expanded }, onEditor)
                        list == null -> item { Text("Save a template, then finish a workout with a logged set to see progress.") }
                        page == Page.Compare && second == null -> item { Text("Save a second list to compare templates.") }
                        page == Page.Compare -> compareContent(data, window, list, second!!, result)
                        page == Page.Exercise -> exerciseContent(data, window, list, exercise!!, result, onWorkout)
                        else -> dashboard(data, window, list, result) { selectedExercise = it; route = Page.Exercise }
                    }
                }
            }
        }
    }
}

private data class Report(
    val stats: Consistency? = null,
    val trends: Map<Long, List<ProgressSeries>> = emptyMap(),
    val adoption: List<ProgressSeries> = emptyList(),
    val otherStats: Consistency? = null,
    val otherTrends: Map<Long, List<ProgressSeries>> = emptyMap(),
    val coverage: SplitCoverage? = null,
)

private fun buildReport(
    data: ProgressHistory, list: ProgressList?, second: ProgressList?, window: ProgressWindow, day: String?,
    current: Boolean, page: Page, exercise: Long?, ctx: TemplateContext,
): Report {
    if (page == Page.Coverage) return Report(coverage = data.coverage(ctx.split, ctx.scope.location, window))
    if (list == null) return Report()
    val compare = page == Page.Compare
    val stats = if (compare) list.consistency(window) else list.consistency(window, day, current)
    val other = if (compare) second?.consistency(window) else null
    fun series(sessions: List<ProgressSession>) = progressSeries(sessions, data.catalog).groupBy { it.key.exercise }
    val adoption = if (page == Page.Exercise) {
        val saved = list.sessions.filter { exercise in it.saved.orEmpty() && (day == null || it.day == day) }
        progressSeries(saved, data.catalog, savedOnly = true).filter { it.key.exercise == exercise }
    } else emptyList()
    return Report(stats, series(stats.sessions), adoption, other, series(other?.sessions.orEmpty()))
}

@Composable
private fun Summary(stats: Consistency, window: ProgressWindow, title: String) {
    Block {
        Heading(title)
        Note(window.range(stats.firstUse))
        Text("${stats.sessions.size} sessions", style = MaterialTheme.typography.headlineSmall)
        Note("First use across all days · ${stats.firstUse?.shortDate() ?: "No history"}")
        stats.lastUse?.let { Note("Most recent use across all days · ${it.shortDate()}") }
        stats.sessions.firstOrNull()?.let { first ->
            if (window.date(first) != stats.firstUse || window.date(stats.sessions.last()) != stats.lastUse) {
                Note("In this view · ${window.date(first).shortDate()} – ${window.date(stats.sessions.last()).shortDate()}")
            }
        }
        if (stats.sessions.isEmpty()) {
            Note(if (stats.firstUse == null) "Start this template and finish a workout with at least one logged set."
                else "No sessions match this view. Try All time or another day.")
        }
        HorizontalDivider()
        Text("Active weeks · ${stats.activeWeeks.label()}")
        Note("Monday start · includes this partial week and the week of first use when in range.")
        stats.frequency?.let { Text("${it.display()} sessions per active week") }
        Text("Saved exercises completed · ${stats.completion.label()}")
        Text("Exact list sessions · ${stats.exact.label()}")
        if (stats.exact.total > 0) Note("Temporary additions · ${stats.additions}")
        if (stats.excluded > 0) Note("${stats.excluded} sessions missing a valid list were excluded from list matching.")
    }
}

private fun LazyListScope.dashboard(
    data: ProgressHistory, window: ProgressWindow, list: ProgressList, report: Report, open: (Long) -> Unit,
) {
    item { Summary(report.stats!!, window, "Consistency") }
    fun section(title: String, ids: List<Long>) {
        if (ids.isEmpty()) return
        item { Heading(title) }
        items(ids) { id ->
            val series = report.trends[id].orEmpty()
            val sessions = series.flatMap { it.points }.map { it.session }.distinctBy { it.workoutId }
            val temporary = sessions.count { id in it.temporary.orEmpty() }
            Column(Modifier.fillMaxWidth().clickable(onClickLabel = "View dated results") { open(id) }.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(data.name(id), fontWeight = FontWeight.SemiBold)
                Note(if (sessions.isEmpty()) "No logged sets in this view" else
                    "${sessions.size} sessions · ${sessions.count { id in it.saved.orEmpty() }} saved · $temporary temporary")
                series.forEach { Text("${it.caption()} · ${it.summary()}", style = MaterialTheme.typography.bodyMedium) }
            }
            HorizontalDivider()
        }
    }
    section(if (list.template == null) "Last recorded list" else "Saved exercises", list.ids)
    section("Previously used", list.previous)
}

private fun ProgressSeries.caption(): String {
    val measure = when (key.measure) {
        Measure.EstimatedMax -> "Estimated 1RM"
        Measure.Assistance -> "Assistance"
        Measure.Reps -> "Best set"
        Measure.Work -> key.protocol.orEmpty().replace('_', ' ')
        Measure.Recorded -> "Recorded values"
    }
    return "${generatedWorkoutFocusDisplayName(key.day)} · ${key.intensity.label} · $measure"
}

private fun ProgressSeries.summary(): String {
    if (points.size == 1) return if (key.comparable) "Baseline" else "Baseline · recorded values only"
    if (!key.comparable) return "Recorded values only · unit or protocol unknown"
    if (key.measure == Measure.Assistance && commonReps == null) return "No matching rep count"
    val reps = commonReps?.let { " at $it reps" }.orEmpty()
    return delta()?.let { it.label(key.unit) + reps } ?: "Insufficient data"
}

private fun ProgressSeries.reading(point: Observation, data: ProgressHistory): String {
    val unit = key.unit ?: "(unit unknown)"
    return when {
        point.raw.isNotEmpty() -> point.raw.joinToString(" · ") { set ->
            formatComparableSet(ComparableSetRecord(set.setNumber ?: 0, set.actualReps, set.weight, true,
                set.workUnitValues), set.isAssisted, data.catalog[set.exerciseId]?.units.orEmpty(), point.session.unit)
        }
        point.assistance.isNotEmpty() -> point.assistance.toSortedMap().entries.joinToString(" · ") {
            "${it.value.display()} $unit assistance × ${it.key} reps"
        }
        point.best != null -> "${point.best.weight!!.display()} $unit × ${point.best.actualReps} reps" +
            " · est. 1RM ${point.value!!.display()} $unit"
        else -> "${point.value?.display() ?: "Unknown"} $unit"
    }
}

@Composable
private fun Trend(series: ProgressSeries, window: ProgressWindow, data: ProgressHistory) {
    Block {
        Heading(series.caption())
        val values = remember(series) { series.values() }
        val defined = values.filterNotNull()
        if (series.delta() != null && defined.size > 1) {
            val low = defined.min()
            val span = defined.max() - low
            val ink = MaterialTheme.colorScheme.primary
            val guide = MaterialTheme.colorScheme.outlineVariant
            Canvas(Modifier.fillMaxWidth().height(86.dp).padding(6.dp)) {
                drawLine(guide, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                var previous: Offset? = null
                values.forEachIndexed { index, value ->
                    val point = value?.let {
                        val fraction = if (span == 0.0) 0.5f else ((it - low) / span).toFloat()
                        Offset(size.width * index / values.lastIndex, size.height * (1f - fraction))
                    }
                    if (point != null) {
                        previous?.let { drawLine(ink, it, point, 2.dp.toPx()) }
                        drawCircle(ink, 3.dp.toPx(), point)
                    }
                    previous = point
                }
            }
            Note("${values.first()?.display()} → ${values.last()?.display()} ${series.key.unit} · one point per comparable session")
        }
        Text(series.summary(), fontWeight = FontWeight.SemiBold)
        if (series.key.measure == Measure.Assistance) Note("Less assistance at the same reps means less counterweight.")
        val endpoints = if (series.points.size == 1) series.points else series.endpoints
        endpoints.forEach { point ->
            Note("${window.date(point.session).shortDate()} · ${series.reading(point, data)}")
        }
    }
}

private fun LazyListScope.exerciseContent(
    data: ProgressHistory, window: ProgressWindow, list: ProgressList, id: Long, report: Report, onWorkout: (Long) -> Unit,
) {
    item {
        Heading(data.name(id))
        Note("${list.name} · ${window.range(report.stats!!.firstUse)}")
        val changes = list.membership(id)
        if (changes.isNotEmpty()) Note(changes.joinToString("  /  "))
    }
    val trends = report.trends[id].orEmpty()
    if (trends.isEmpty()) item { Text("No logged sets in this view. Finish a session with this movement or change filters.") }
    trends.forEach { series ->
        item { Trend(series, window, data) }
        items(series.points.asReversed()) { point ->
            val session = point.session
            val status = when {
                session.saved == null -> "Saved list unknown"
                id !in session.saved -> "Temporary addition"
                session.changed -> "Session changes"
                else -> "Saved"
            }
            Column(Modifier.fillMaxWidth().clickable(onClickLabel = "Open source workout") { onWorkout(session.workoutId) }
                .padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${window.date(session).shortDate()} · Rev ${session.revision ?: "?"} · $status")
                Text(series.reading(point, data), fontWeight = FontWeight.SemiBold)
                Text("View workout · ${session.title}", color = MaterialTheme.colorScheme.primary)
            }
            HorizontalDivider()
        }
    }
    item {
        Heading("Since adoption")
        Note("All time · saved appearances across every revision for the selected day filter.")
    }
    if (report.adoption.isEmpty()) item { Text("No logged appearances on the saved list.") }
    items(report.adoption) { Trend(it, window, data) }
}

private fun LazyListScope.compareContent(
    data: ProgressHistory, window: ProgressWindow, a: ProgressList, b: ProgressList, report: Report,
) {
    val shared = a.ids.intersect(b.ids.toSet())
    fun names(ids: Collection<Long>) = ids.joinToString { data.name(it) }.ifBlank { "None" }
    item {
        Note("${window.range(listOfNotNull(report.stats?.firstUse, report.otherStats?.firstUse).minOrNull())} · all days and revisions")
        Note("Different schedules and sample sizes can affect results. These observations cannot establish cause.")
    }
    item { Summary(report.stats!!, window, "A · ${a.name}") }
    item { Summary(report.otherStats!!, window, "B · ${b.name}") }
    item {
        Block {
            Heading("List overlap")
            Text("Shared · ${names(shared)}")
            Text("Only A · ${names(a.ids - shared)}")
            Text("Only B · ${names(b.ids - shared)}")
            Note("Current or last recorded lists. Each trend uses matching days, units, equipment and intensity.")
        }
    }
    items(shared.toList()) { id ->
        val left = report.trends[id].orEmpty()
        val right = report.otherTrends[id].orEmpty()
        Block {
            Heading(data.name(id))
            for ((label, trends) in listOf("A" to left, "B" to right)) {
                if (trends.isEmpty()) Note("$label · No observations")
                for (series in trends) {
                    Text("$label · ${series.caption()} · ${series.points.size} sessions")
                    val endpoints = if (series.points.size == 1) series.points else series.endpoints
                    endpoints.forEach {
                        Note("${window.date(it.session).shortDate()} · ${series.reading(it, data)}")
                    }
                }
            }
            if (left.isEmpty() || right.isEmpty()) Note("Need two comparable sessions per list.")
            for (key in (left + right).map { it.key }.distinct()) {
                val x = left.find { it.key == key } ?: left.firstOrNull() ?: continue
                val y = right.find { it.key == key } ?: right.firstOrNull() ?: continue
                val reason = comparisonBarrier(x, y)
                if (reason != null) {
                    Note("${(if (key == x.key) x else y).caption()} · $reason")
                    continue
                }
                val reps = commonAssistedReps(x.endpoints + y.endpoints)
                val delta = progressDelta(x.values(reps).last(), y.values(reps).last())
                HorizontalDivider()
                Text(x.caption() + (reps?.let { " · $it reps" } ?: ""))
                Text("Change in A · ${x.delta(reps)?.label(key.unit)}")
                Text("Change in B · ${y.delta(reps)?.label(key.unit)}")
                Text("Latest B minus A · ${delta?.label(key.unit)}")
            }
        }
    }
}

@Composable
private fun TargetRows(counts: TargetCounts, data: ProgressHistory, planned: Boolean) {
    val unit = if (planned) "appearances" else "sets"
    if (counts.primary.isEmpty()) Note("No mapped primary targets.")
    counts.primary.forEach { (target, count) ->
        Text("$target · $count $unit" + if (planned) " · ${counts.days[target]} days" else "")
    }
    if (counts.secondary.isNotEmpty()) {
        HorizontalDivider()
        Note("Secondary only · excluded from primary counts")
        Note(counts.secondary.entries.joinToString("  /  ") { "${it.key} · ${it.value} $unit" })
    }
    if (counts.unmapped.isNotEmpty()) Note("Unmapped · ${counts.unmapped.joinToString { data.name(it) }}")
}

private fun LazyListScope.coverageContent(
    data: ProgressHistory, ctx: TemplateContext, window: ProgressWindow, coverage: SplitCoverage,
    expanded: Boolean, toggle: () -> Unit, onEditor: (String) -> Unit,
) {
    item { Heading("${ctx.locationName} · ${ctx.split.name}") }
    if (coverage.rotation.isEmpty()) {
        item { Note("Adaptive has no fixed rotation. Only logged work is shown.") }
    } else {
        item {
            Block {
                Heading("Planned rotation")
                Text("Days resolved · ${coverage.completeness.label()}")
                coverage.rotation.forEach { row ->
                    val label = row.list?.name ?: if (row.orphaned) "Assignment unavailable" else "No default"
                    Text("${generatedWorkoutFocusDisplayName(row.day)} · $label")
                }
                Note("One rotation of saved defaults. Appearances do not predict set volume.")
                HorizontalDivider()
                TargetRows(coverage.planned, data, true)
                if (coverage.unknownPatterns.isNotEmpty()) {
                    Note("Unknown movement pattern · ${coverage.unknownPatterns.joinToString { data.name(it) }}")
                }
            }
        }
    }
    item {
        Block {
            Heading("Logged work")
            Note(window.range(coverage.firstLogged?.let(window::date)))
            Note("${coverage.loggedSessions} linked template sessions · includes temporary movements. Other workouts have no verified template split.")
            TargetRows(coverage.logged, data, false)
        }
    }
    if (coverage.prompts.isNotEmpty()) {
        item { OutlinedButton(onClick = toggle) { Text(if (expanded) "Hide suggestions" else "Review suggestions") } }
        if (expanded) items(coverage.prompts) { prompt ->
            Block {
                Heading(prompt.title)
                Text(prompt.evidence)
                TextButton(onClick = { onEditor(prompt.day) }) {
                    Text("Open ${generatedWorkoutFocusDisplayName(prompt.day)} editor")
                }
            }
        }
    }
}
