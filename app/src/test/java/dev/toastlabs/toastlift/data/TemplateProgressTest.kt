package dev.toastlabs.toastlift.data

import org.junit.Assert.*
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.roundToInt

class TemplateProgressTest {
    private val scope = TemplateScope(1, 1, "upper_body")
    private val key = ProgressKey(scope, "a")
    private val now = Instant.parse("2026-01-07T17:00:00Z")
    private val window = ProgressWindow(ProgressPeriod.All, Clock.fixed(now, ZoneOffset.UTC))
    private fun set(id: Long = 1, reps: Int? = 8, weight: Double? = 20.0, number: Int = 1) =
        HistoricalExerciseSet(now, id, "Bench", "", reps, weight, true, null, null, "Chest",
            null, null, null, null, null, null, emptyList(), emptyList(), equipment = "Barbell",
            setNumber = number, performedWorkoutId = 1)

    private fun session(id: Long, vararg logged: HistoricalExerciseSet) =
        ProgressSession(id, "Workout", now.minusSeconds(60 - id), key, "upper_body", 1, "Main",
            listOf(1, 2, 3), listOf(1, 2, 3), "metric", logged.toList())

    @Test fun historicalDenominatorsSubstitutionAndReorder() {
        val one = session(1, set(), set(), set(2), set(9)).copy(started = listOf(1, 2, 9))
        val two = session(2, set(4), set(2), set(3), set()).copy(saved = listOf(1, 2, 3, 4), revision = 2)
        val stats = ProgressList(key, null, listOf(one, two)).consistency(window)
        assertEquals(ProgressRatio(6, 7), stats.completion)
        assertEquals(86, stats.completion.percent!!.roundToInt())
        assertEquals(ProgressRatio(1, 2), stats.exact)
        assertEquals(1, stats.additions)
        assertTrue(one.changed)
        assertEquals(listOf(9L), one.temporary!!.toList())
        val missing = ProgressList(key, null, listOf(one.copy(saved = null))).consistency(window)
        assertEquals(1, missing.excluded)
        assertNull(missing.completion.percent)
        assertNull(missing.exact.percent)
    }

    @Test fun requireExactAttributionAndActualTrainingSignal() {
        val snap = TemplateSessionSnapshot("a", 2, "Main", listOf(1), scope.key, "upper_body_2", listOf(1))
        val row = ProgressHeader(1, "Main", now.toString(), now.toString(), "exercise_template", 1,
            snap.focus, snap.json().toString(), true)
        for (bad in listOf(row.copy(unique = false), row.copy(day = "upper_body"), row.copy(location = 2),
            row.copy(origin = "generated"), row.copy(snapshot = null), row.copy(start = "broken"),
            row.copy(completed = ""), row.copy(snapshot = snap.copy(scope = "1/1/lower_body").json().toString()))) {
            assertNull(bad.attribute(listOf(set())))
        }
        assertNull(row.attribute(listOf(set().copy(completed = false), set(reps = 0), set(reps = null),
            set().copy(performedWorkoutId = 2), set(reps = null).copy(workUnitValues = mapOf("time" to " ")))))
        val good = row.attribute(listOf(set(), set(reps = 0)))!!
        assertEquals(1, good.sets.size)
        assertNull(good.unit)
        val damaged = snap.json().apply { remove("ids") }
        assertNull(row.copy(snapshot = damaged.toString()).attribute(listOf(set()))!!.saved)
    }

    @Test fun sameNamesAreIndependentAndArchivedOrDeletedHistoryRemains() {
        val archived = ExerciseTemplate("Main", listOf(1), "a", archivedAtUtc = now.toString())
        val gymKey = key.copy(scope = scope.copy(location = 2))
        val other = key.copy(id = "b")
        val data = ProgressHistory(mapOf(scope to TemplateShelf(archived = listOf(archived))),
            listOf(session(1, set()), session(2, set()).copy(key = gymKey), session(3, set()).copy(key = other)), emptyMap())
        assertEquals(3, data.lists.size)
        assertEquals(archived, data.lists[key]!!.template)
        assertNull(data.lists[other]!!.template)
        assertEquals(3L, data.lists[other]!!.sessions.single().workoutId)
        assertEquals(2L, data.lists[gymKey]!!.sessions.single().workoutId)
        assertTrue(data.copy(sessions = emptyList()).lists[key]!!.sessions.isEmpty())
    }

    @Test fun localMondayAndPartialWeeksAcrossYearAndDst() {
        val chicago = ZoneId.of("America/Chicago")
        val four = ProgressWindow(ProgressPeriod.Four, Clock.fixed(now, chicago))
        assertEquals(LocalDate.parse("2025-12-15"), four.start)
        val before = session(1, set()).copy(start = Instant.parse("2025-12-15T05:59:59Z"))
        val inside = before.copy(workoutId = 2, start = before.start.plusSeconds(1))
        val list = ProgressList(key, null, listOf(before, inside, session(3, set())))
        assertEquals(ProgressRatio(2, 4), list.consistency(four).activeWeeks)
        assertEquals(ProgressRatio(3, 5), list.consistency(window.copy(zone = chicago)).activeWeeks)
        assertEquals(ProgressRatio(1, 1), list.copy(sessions = listOf(session(3, set()))).consistency(four).activeWeeks)
        val spring = ProgressWindow(ProgressPeriod.Twelve, Clock.fixed(Instant.parse("2026-03-09T05:00:00Z"), chicago))
        assertEquals(LocalDate.parse("2025-12-22"), spring.start)
        assertEquals(LocalDate.parse("2026-03-08"), spring.date(before.copy(start = Instant.parse("2026-03-09T04:59:59Z"))))
        val fall = listOf("2026-11-01T06:30:00Z", "2026-11-01T07:30:00Z").map { before.copy(start = Instant.parse(it)) }
        assertEquals(1, fall.map(spring::date).distinct().size)
    }

    @Test fun loadedWorkingSetsTieBreakAndUnknownUnits() {
        val first = session(1, set(reps = 60, weight = 10.0), set(number = 3), set(number = 2))
        val next = session(2, set(weight = 25.0))
        val series = progressSeries(listOf(first, next), emptyMap()).single()
        assertEquals(2, series.points.first().best!!.setNumber)
        assertEquals(estimatedOneRepMax(20.0, 8), series.points.first().value!!, 0.001)
        assertEquals(25.0, series.delta()!!.percent!!, 0.001)
        assertNull(progressSeries(listOf(first, next).map { it.copy(unit = null) }, emptyMap()).single().delta())
        assertEquals(2, progressSeries(listOf(first, next.copy(unit = "imperial")), emptyMap()).size)
        assertNull(progressSeries(listOf(first), emptyMap()).single().delta())
    }

    @Test fun assistanceRequiresHighestSharedCountAndPreservesZero() {
        fun assisted(reps: Int, weight: Double) = set(reps = reps, weight = weight)
            .copy(exerciseName = "Assisted Pull-Up Machine", equipment = "Machine")
        val one = session(1, assisted(6, 5.0), assisted(8, 18.0), assisted(8, 10.0), assisted(12, 24.0))
        val two = session(2, assisted(6, 2.0), assisted(8, 0.0))
        val series = progressSeries(listOf(one, two), emptyMap()).single()
        assertEquals(Measure.Assistance, series.key.measure)
        assertEquals(8, series.commonReps)
        assertEquals(listOf(10.0, 0.0), series.values())
        assertEquals(-10.0, series.delta()!!.difference, 0.0)
        assertNull(progressSeries(listOf(one, session(3, assisted(7, 4.0))), emptyMap()).single().delta())
        assertNull(progressDelta(0.0, 2.0)!!.percent)
    }

    @Test fun workAndRepsStaySeparateFromLoadAndEachOther() {
        val def = WorkUnitDefinition("duration_min", "Time", "duration", "min", null, null, null, null, true, true, false)
        val catalog = mapOf(1L to ProgressMovement("Move", emptyList(), emptyList(), listOf(def)))
        val time = set(reps = null, weight = null).copy(workUnitValues = mapOf("duration_min" to "2.5"))
        val reps = set(reps = 10, weight = null).copy(equipment = "Bodyweight")
        val series = progressSeries(listOf(session(1, time, time, reps, reps.copy(actualReps = 12), set())), catalog)
        assertEquals(3, series.size)
        assertEquals(5.0, series.single { it.key.unit == "min" }.points.single().value!!, 0.0)
        assertEquals(12.0, series.single { it.key.measure == Measure.Reps }.points.single().value!!, 0.0)
    }

    @Test fun dayIntensityAdoptionAndRevisionBoundaries() {
        val heavy = session(1, set().copy(intensityCategory = ExerciseIntensityCategory.HEAVY))
        val high = session(2, set().copy(intensityCategory = ExerciseIntensityCategory.HIGH_REPS)).copy(revision = 2, saved = listOf(2))
        val otherDay = heavy.copy(workoutId = 3, day = "upper_body_2", revision = 3, name = "Renamed")
        val all = listOf(heavy, high, otherDay)
        assertEquals(3, progressSeries(all, emptyMap()).size)
        assertEquals(2, progressSeries(all, emptyMap(), true).size)
        val list = ProgressList(key, null, all)
        assertEquals(listOf(otherDay), list.consistency(window, currentOnly = true).sessions)
        assertEquals(2, list.consistency(window, "upper_body").sessions.size)
        assertTrue(list.membership(1).last().contains("returned"))
        assertTrue(list.membership(1)[1].contains("removed"))
    }

    @Test fun comparisonNeedsTwoMatchingExposuresOnEachSide() {
        val a = progressSeries(listOf(session(1, set()), session(2, set())), emptyMap()).single()
        val b = a.copy(points = a.points.map { it.copy(session = it.session.copy(key = key.copy(id = "b"))) })
        assertNull(comparisonBarrier(a, b))
        assertNotNull(comparisonBarrier(a, b.copy(points = b.points.take(1))))
        assertNotNull(comparisonBarrier(a, b.copy(key = b.key.copy(day = "upper_body_2"))))
        assertNotNull(comparisonBarrier(a, b.copy(key = b.key.copy(unit = null))))
        assertNotNull(comparisonBarrier(a, b.copy(key = b.key.copy(equipment = "Machine"))))
        val gym = key.copy(scope = scope.copy(location = 2))
        assertNotNull(comparisonBarrier(a, b.copy(points = b.points.map { it.copy(session = it.session.copy(key = gym)) })))
    }

    private fun movement(pattern: String = "Horizontal Push") = ProgressMovement("Press",
        resolveMuscleTargetContributions("Chest", "Chest", "Triceps", null, listOf(pattern)), listOf(pattern))

    @Test fun rotationCountsSharedDaysAndExplicitOverridesButIgnoresDrafts() {
        val split = TrainingSplitProgram(1, "Upper/Lower", "")
        val main = ExerciseTemplate("Main", listOf(1))
        val alt = ExerciseTemplate("Other", listOf(2))
        val shelf = TemplateShelf(lists = listOf(main, alt)).putDraft(TemplateDraft("Draft", listOf(2), focus = "upper_body"))
        val data = ProgressHistory(mapOf(scope to shelf), listOf(session(1, set(), set()), session(2, set()).copy(
            key = key.copy(scope = scope.copy(location = 2)))), mapOf(1L to movement()))
        val view = data.coverage(split, 1, window)
        assertEquals(ProgressRatio(2, 5), view.completeness)
        assertEquals(2, view.planned.primary["Chest"])
        assertEquals(2, view.planned.days["Chest"])
        assertEquals(2, view.planned.secondary["Triceps"])
        assertEquals(2, view.logged.primary["Chest"])
        assertEquals(3, view.prompts.size)
        val changed = data.copy(shelves = mapOf(scope to shelf.assignDay("upper_body_2", alt.id))).coverage(split, 1, window)
        assertEquals(1, changed.planned.primary["Chest"])
        assertEquals(setOf(2L), changed.planned.unmapped)
        val orphan = data.copy(shelves = mapOf(scope to shelf.copy(dayAssignments = mapOf("upper_body" to "missing"))))
        assertEquals(1, orphan.coverage(split, 1, window).completeness.count)
        assertTrue(data.coverage(split.copy(name = "Adaptive"), 1, window).rotation.isEmpty())
    }

    @Test fun opposingMovementPromptRequiresCompleteMappingAndDays() {
        val split = TrainingSplitProgram(1, "Push Pull Legs", "")
        val shelves = splitSequenceForName(split.name).associate { day ->
            scope.copy(focus = day) to TemplateShelf(lists = listOf(ExerciseTemplate("Main", listOf(1))))
        }
        val data = ProgressHistory(shelves, emptyList(), mapOf(1L to movement()))
        assertTrue(data.coverage(split, 1, window).prompts.any { it.title == "Review pulling coverage" })
        assertTrue(data.copy(catalog = mapOf(1L to movement("Other"))).coverage(split, 1, window).prompts.isEmpty())
        assertTrue(data.copy(catalog = emptyMap()).coverage(split, 1, window).prompts.isEmpty())
    }
}
