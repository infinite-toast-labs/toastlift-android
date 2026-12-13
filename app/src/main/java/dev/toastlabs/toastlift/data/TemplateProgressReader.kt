package dev.toastlabs.toastlift.data

import org.json.JSONObject
import java.time.Instant

// Keep attribution independent from the validity of the saved order. A damaged list
// cannot contribute a denominator, but does not erase an otherwise identifiable use.
internal data class ProgressHeader(
    val id: Long,
    val title: String,
    val start: String,
    val completed: String,
    val origin: String,
    val location: Long,
    val day: String?,
    val snapshot: String?,
    val unique: Boolean,
)

private fun JSONObject.order(field: String): List<Long>? {
    val array = optJSONArray(field) ?: return null
    val ids = List(array.length()) { array.opt(it)?.toString()?.toLongOrNull() ?: return null }
    return ids.takeIf { it.isNotEmpty() && it.distinct().size == it.size }
}

internal fun ProgressHeader.attribute(sets: List<HistoricalExerciseSet>): ProgressSession? {
    if (!unique || origin != "exercise_template" || day.isNullOrBlank()) return null
    val payload = snapshot ?: return null
    val instant = runCatching { Instant.parse(start) }.getOrNull() ?: return null
    if (runCatching { Instant.parse(completed) }.isFailure) return null
    val row = runCatching { JSONObject(payload) }.getOrNull() ?: return null
    val scope = TemplateScope.parse(row.optString("scope")) ?: return null
    if (scope.location != location || scope.focus != normalizeFocusKey(day) ||
        scope.key != row.optString("scope") || day != row.optString("focus")) return null
    val templateId = (row.opt("id") as? String)?.takeIf { it.isNotBlank() } ?: return null
    val logged = sets.filter { it.performedWorkoutId == id && it.hasHistoricalTrainingSignal() }
    if (logged.isEmpty()) return null
    return ProgressSession(
        id, title, instant, ProgressKey(scope, templateId), day,
        row.optInt("revision").takeIf { it > 0 }, (row.opt("name") as? String)?.takeIf { it.isNotBlank() },
        row.order("ids"), row.order("startedIds"),
        row.optString("loadUnit").takeIf { it == "metric" || it == "imperial" }, logged,
    )
}

internal class TemplateProgressReader(
    private val database: ToastLiftDatabase,
    private val store: ExerciseTemplateStore,
    private val generator: GeneratorRepository,
) {
    fun read(): ProgressHistory {
        val db = database.open()
        val scopes = db.rawQuery(
            "SELECT entry_key FROM exercise_template_data WHERE entry_key != 'settings' AND entry_key NOT LIKE 'session/%'",
            null,
        ).use { c -> buildList { while (c.moveToNext()) TemplateScope.parse(c.getString(0))?.let(::add) } }
        val shelves = scopes.associateWith(store::load)
        // The equality is on the original timestamp string, before parsing or zoning.
        // Check collisions against every origin, even those outside the selected scope.
        val sessions = mutableListOf<ProgressSession>()
        db.rawQuery(
            """
            SELECT w.performed_workout_id, w.title, w.started_at_utc, w.completed_at_utc,
                   w.origin_type, w.location_mode_id, w.focus_key, t.payload
            FROM performed_workouts w
            JOIN exercise_template_data t ON t.entry_key = 'session/' || w.started_at_utc
            JOIN (SELECT started_at_utc FROM performed_workouts GROUP BY started_at_utc HAVING COUNT(*) = 1) u
              ON u.started_at_utc = w.started_at_utc
            WHERE w.origin_type = 'exercise_template'
            ORDER BY w.performed_workout_id
            """.trimIndent(), null,
        ).use { c ->
            while (!c.isAfterLast) {
                val batch = buildList {
                    while (size < 100 && c.moveToNext()) {
                        add(ProgressHeader(c.getLong(0), c.getString(1), c.getString(2), c.getString(3),
                            c.getString(4), c.getLong(5), c.getStringOrNull(6), c.getString(7), true))
                    }
                }
                if (batch.isEmpty()) break
                val sets = generator.loadHistoricalSets(batch.map { it.id }).groupBy { it.performedWorkoutId }
                batch.mapNotNullTo(sessions) { it.attribute(sets[it.id].orEmpty()) }
            }
        }
        sessions.sortWith(compareBy({ it.start }, { it.workoutId }))
        val ids = buildSet {
            shelves.values.forEach { shelf ->
                (shelf.lists + shelf.archived).forEach { list -> list.revisions.forEach { addAll(it.ids) } }
            }
            sessions.forEach { addAll(it.logged); addAll(it.saved.orEmpty()) }
        }
        val catalog = mutableMapOf<Long, ProgressMovement>()
        ids.chunked(400).forEach { batch ->
            val units = store.loadWorkUnitsForExerciseIds(db, batch)
            db.rawQuery(
                """
                SELECT e.exercise_id, e.name, e.target_muscle_group, e.prime_mover_muscle,
                       e.secondary_muscle, e.tertiary_muscle,
                       (SELECT group_concat(movement_pattern, '|') FROM exercise_movement_patterns p
                        WHERE p.exercise_id = e.exercise_id)
                FROM exercises e WHERE e.exercise_id IN (${batch.joinToString { "?" }})
                """.trimIndent(), batch.map(Long::toString).toTypedArray(),
            ).use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val patterns = c.getStringOrNull(6)?.split('|').orEmpty()
                    val targets = resolveMuscleTargetContributions(
                        c.getStringOrNull(2), c.getStringOrNull(3), c.getStringOrNull(4), c.getStringOrNull(5), patterns,
                    )
                    catalog[id] = ProgressMovement(c.getString(1), targets, patterns, units[id].orEmpty())
                }
            }
        }
        return ProgressHistory(shelves, sessions, catalog)
    }
}
