package dev.toastlabs.toastlift.data

import android.database.sqlite.SQLiteDatabase
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

internal class TemplateConflict(val reasons: Map<Long, String>) : IllegalArgumentException("Review template exercises")

internal data class TemplateScope(val split: Long, val location: Long, val focus: String) {
    val key get() = "$split/$location/$focus"
}

internal data class ExerciseTemplate(
    val name: String,
    val ids: List<Long>,
    val id: String = UUID.randomUUID().toString(),
    val revision: Int = 1,
) {
    init {
        require(name.isNotBlank() && ids.isNotEmpty() && ids.distinct() == ids && revision > 0)
    }

    fun json() = JSONObject().put("id", id).put("revision", revision).put("name", name).put("ids", JSONArray(ids))

    companion object {
        fun read(row: JSONObject) = ExerciseTemplate(
            row.getString("name"), row.idList(), row.getString("id"), row.getInt("revision"),
        )
    }
}

private fun JSONObject.idList() = getJSONArray("ids").let { array -> List(array.length()) { array.getLong(it) } }

internal data class TemplateDraft(
    val name: String,
    val ids: List<Long>,
    val editing: String? = null,
    val today: Boolean = false,
    val focus: String = "",
) {
    fun json() = JSONObject().put("name", name).put("ids", JSONArray(ids))
        .put("editing", editing).put("today", today).put("focus", focus)
}

// The first list is the default. Sessions keep the raw scheduled focus even when two days share a scope.
internal data class TemplateShelf(
    val lists: List<ExerciseTemplate> = emptyList(),
    val draft: TemplateDraft? = null,
) {
    init {
        require(lists.distinctBy { it.id }.size == lists.size)
        require(draft?.editing == null || lists.any { it.id == draft.editing })
    }

    fun save(edit: TemplateDraft): Pair<TemplateShelf, ExerciseTemplate> {
        require(!edit.today && edit.name.isNotBlank() && edit.ids.isNotEmpty())
        require(lists.none { it.id != edit.editing && it.name.equals(edit.name.trim(), true) }) { "Choose a different name" }
        val previous = lists.find { it.id == edit.editing }
        val updated = ExerciseTemplate(
            edit.name.trim(), edit.ids.distinct(), previous?.id ?: UUID.randomUUID().toString(),
            (previous?.revision ?: 0) + 1,
        )
        val result = if (previous == null) lists + updated else lists.map { if (it.id == updated.id) updated else it }
        return TemplateShelf(result) to updated
    }

    fun makeDefault(id: String) = copy(lists = listOf(lists.first { it.id == id }) + lists.filterNot { it.id == id })

    fun json() = JSONObject().put("lists", JSONArray(lists.map { it.json() })).put("draft", draft?.json())

    companion object {
        fun read(row: JSONObject): TemplateShelf {
            val lists = row.getJSONArray("lists")
            val draft = row.optJSONObject("draft")?.let {
                TemplateDraft(it.getString("name"), it.idList(), it.optString("editing").ifBlank { null },
                    it.getBoolean("today"), it.getString("focus"))
            }
            return TemplateShelf(List(lists.length()) { ExerciseTemplate.read(lists.getJSONObject(it)) }, draft)
        }
    }
}

internal class ExerciseTemplateStore(private val database: ToastLiftDatabase) {
    private fun read(key: String) = database.open().rawQuery(
        "SELECT payload FROM exercise_template_data WHERE entry_key = ?", arrayOf(key),
    ).use { if (it.moveToFirst()) JSONObject(it.getString(0)) else null }

    fun load(scope: TemplateScope) = read(scope.key)?.let(TemplateShelf::read) ?: TemplateShelf()
    fun save(scope: TemplateScope, shelf: TemplateShelf) = write(database.open(), scope.key, shelf.json())
    fun preferTemplates() = read("settings")?.optBoolean("prefer") == true
    fun preferTemplates(value: Boolean) = write(database.open(), "settings", JSONObject().put("prefer", value))

    companion object {
        fun create(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE IF NOT EXISTS exercise_template_data (entry_key TEXT PRIMARY KEY, payload TEXT NOT NULL)")
        }

        fun write(db: SQLiteDatabase, key: String, payload: JSONObject) {
            db.execSQL("INSERT OR REPLACE INTO exercise_template_data(entry_key, payload) VALUES (?, ?)", arrayOf(key, payload.toString()))
        }

        fun export(db: SQLiteDatabase) = JSONObject().apply {
            // Discarded workouts no longer have an active, recoverable or completed session.
            db.rawQuery(
                """
                SELECT entry_key, payload FROM exercise_template_data
                WHERE entry_key NOT LIKE 'session/%' OR entry_key IN (
                    SELECT 'session/' || started_at_utc FROM performed_workouts
                    UNION SELECT 'session/' || started_at_utc FROM active_workouts
                    UNION SELECT 'session/' || started_at_utc FROM abandoned_workouts
                )
                """.trimIndent(), null,
            ).use { cursor ->
                while (cursor.moveToNext()) put(cursor.getString(0), JSONObject(cursor.getString(1)))
            }
        }

        fun restore(db: SQLiteDatabase, data: JSONObject?) {
            db.execSQL("DELETE FROM exercise_template_data")
            data?.keys()?.forEach { key ->
                val value = data.getJSONObject(key)
                when {
                    key == "settings" -> value.getBoolean("prefer")
                    key.startsWith("session/") -> ExerciseTemplate.read(value)
                    else -> TemplateShelf.read(value)
                }
                write(db, key, value)
            }
        }
    }
}

internal fun templateCoverage(focus: String, exercises: List<ExerciseSummary>): List<String> {
    val counts = exercises.groupingBy { it.targetMuscleGroup }.eachCount()
    val regions = exercises.map { it.bodyRegion.lowercase() }
    val muscles = counts.keys.map { it.lowercase() }
    val push = muscles.any { it in setOf("chest", "triceps", "shoulders") }
    val pull = muscles.any { it in setOf("back", "biceps", "lats", "upper back") }
    return buildList {
        if (counts.isEmpty()) return@buildList
        add(counts.entries.joinToString(" · ") { (name, count) -> "$name × $count" })
        if (focus in setOf("upper_body", "full_body")) {
            if (push && !pull) add("Mostly pressing targets. Consider a row or pulldown if pulling is missing elsewhere.")
            if (pull && !push) add("Mostly pulling targets. Check where pressing fits in your split.")
        }
        if (focus == "full_body") {
            if (regions.none { it == "lower body" || it == "full body" }) add("No lower-body movement listed.")
            if (regions.none { it == "upper body" || it == "full body" }) add("No upper-body movement listed.")
        }
        if (focus in setOf("lower_body", "legs_day", "full_body") &&
            muscles.any { it.contains("quad") } && muscles.none { it.contains("hamstring") || it.contains("glute") }
        ) add("Check whether your split includes a hip hinge or leg curl.")
        if (exercises.size >= 4 && counts.size == 1) add("All movements share a primary target. Check for unintended overlap.")
        add("Based on primary targets for this list only. Other days may cover these areas.")
    }
}
