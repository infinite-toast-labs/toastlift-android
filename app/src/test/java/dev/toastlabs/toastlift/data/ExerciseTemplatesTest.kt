package dev.toastlabs.toastlift.data

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ExerciseTemplatesTest {
    @Test fun independentDefaultsAndSavedDraftRoundTrip() {
        val gym = TemplateScope(2, 1, "push_day")
        val home = gym.copy(location = 2)
        assertNotEquals(gym.key, home.key)
        assertNotEquals(gym.key, gym.copy(split = 1).key)
        assertNotEquals(gym.key, gym.copy(focus = "pull_day").key)
        val (first, main) = TemplateShelf().save(TemplateDraft("Main", listOf(3L, 2L, 3L)))
        assertEquals(listOf(3L, 2L), main.ids)
        val (second, alternative) = first.save(TemplateDraft("Extra", listOf(5L)))
        assertEquals(main, second.lists.first())
        val draft = TemplateDraft("Today", listOf(2L), main.id, true, "upper_body_2")
        val changed = second.makeDefault(alternative.id).copy(draft = draft)
        val backup = JSONObject().put(home.key, first.json()).put(gym.key, changed.json())
        val restored = JSONObject(backup.toString())
        assertEquals(first, TemplateShelf.read(restored.getJSONObject(home.key)))
        assertEquals(changed, TemplateShelf.read(restored.getJSONObject(gym.key)))
        assertEquals(alternative, changed.lists.first())
        assertThrows(IllegalArgumentException::class.java) { changed.save(draft) }
    }

    @Test fun revisionDoesNotRewriteSavedSnapshot() {
        val (shelf, item) = TemplateShelf().save(TemplateDraft("Main", listOf(1L)))
        val snapshot = item.json()
        val (_, edited) = shelf.save(TemplateDraft("New", listOf(2L), item.id))
        assertEquals(item.id, edited.id)
        assertEquals(2, edited.revision)
        assertEquals(item, ExerciseTemplate.read(snapshot))
        assertThrows(IllegalArgumentException::class.java) { shelf.save(TemplateDraft("Main", listOf(4L))) }
        assertThrows(IllegalArgumentException::class.java) { shelf.save(TemplateDraft("Empty", emptyList())) }
    }

    @Test fun coverageRespectsWorkoutFocus() {
        val press = ExerciseSummary(1L, "Press", "Easy", "Upper Body", "Chest", "Cable", null, null, false)
        val upper = templateCoverage("upper_body", listOf(press))
        assertTrue(upper.any { it.contains("row or pulldown") })
        assertFalse(templateCoverage("push_day", listOf(press)).any { it.contains("row or pulldown") })
        assertTrue(templateCoverage("full_body", listOf(press)).any { it.contains("lower-body") })
        assertTrue(templateCoverage("full_body", emptyList()).isEmpty())
    }
}
