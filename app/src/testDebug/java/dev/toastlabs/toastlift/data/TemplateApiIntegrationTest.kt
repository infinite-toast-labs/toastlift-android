package dev.toastlabs.toastlift.data

import android.app.Application
import android.os.Bundle
import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TemplateApiIntegrationTest {

    private val container by lazy { AppContainer(RuntimeEnvironment.getApplication()) }
    private val service by lazy { TemplateApiService(container) }

    @After
    fun tearDown() {
        container.toastLiftDatabase.close()
    }

    private fun seedProfileAndPickExercises(): Pair<Long, List<Pair<Long, String>>> {
        val pplSplit = container.userRepository.loadSplitPrograms()
            .first { it.name == FORMULA_A_SPLIT_PROGRAM_NAME }
        val gymLoc = container.userRepository.loadLocationModes()
            .first { it.name.equals("gym", ignoreCase = true) }
        container.userRepository.saveProfile(
            OnboardingDraft(splitProgramId = pplSplit.id),
            gymLoc.id,
        )
        val picks = container.toastLiftDatabase.open().rawQuery(
            "SELECT exercise_id, name FROM exercises WHERE body_region = 'Upper Body' ORDER BY exercise_id LIMIT 3",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(c.getLong(0) to c.getString(1))
            }
        }
        assertEquals(3, picks.size)
        return pplSplit.id to picks
    }

    @Test
    fun pingListScopesAndSearchWorkAgainstRealDatabase() {
        val (splitId, picks) = seedProfileAndPickExercises()

        val ping = service.dispatch("ping", null)
        assertTrue(ping.getBoolean("ok"))
        val active = ping.getJSONObject("data").getJSONObject("activeProfile")
        assertEquals(splitId, active.getLong("splitId"))
        assertEquals("gym", active.getString("locationKey"))

        val scopes = service.dispatch("list_scopes", null)
        assertTrue(scopes.getBoolean("ok"))
        assertTrue(scopes.getJSONObject("data").getJSONArray("splits").length() >= 4)

        val search = service.dispatch(
            "search_exercises",
            JSONObject().put("query", picks.first().second).put("limit", 5).toString(),
        )
        assertTrue(search.getBoolean("ok"))
        val found = search.getJSONObject("data").getJSONArray("exercises")
        assertTrue(found.length() >= 1)
    }

    @Test
    fun upsertListSetDefaultArchiveAndDeleteFullLifecycle() {
        val (_, picks) = seedProfileAndPickExercises()
        val (e1, e2, e3) = picks

        // Create Main by mixing exact exercise names and numeric IDs
        val createMain = service.dispatch(
            "upsert_template",
            JSONObject()
                .put("focus", FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY)
                .put("name", "Main")
                .put("exercises", JSONArray().put(e1.second).put(e2.first))
                .put("setSharedDefault", true)
                .toString(),
        )
        assertTrue(createMain.toString(), createMain.getBoolean("ok"))
        val mainData = createMain.getJSONObject("data")
        assertTrue(mainData.getBoolean("created"))
        assertEquals("push_day", mainData.getJSONObject("scope").getString("focus"))
        assertEquals(1, mainData.getJSONObject("template").getInt("revision"))
        assertTrue(mainData.getJSONObject("template").getBoolean("isSharedDefault"))

        // Create second template and assign it specifically to HEAVY day
        val createAlt = service.dispatch(
            "upsert_template",
            JSONObject()
                .put("focus", "push_day")
                .put("name", "Incline & Dip")
                .put("exercises", JSONArray().put(e3.second).put(e1.second))
                .put("assignDays", JSONArray().put(FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY))
                .toString(),
        )
        assertTrue(createAlt.toString(), createAlt.getBoolean("ok"))
        val altTemplate = createAlt.getJSONObject("data").getJSONObject("template")
        assertFalse(altTemplate.getBoolean("isSharedDefault"))
        assertEquals(
            FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY,
            altTemplate.getJSONArray("assignedDays").getString(0),
        )

        // Idempotent update bumps revision when exercise list changes
        val updateAlt = service.dispatch(
            "upsert_template",
            JSONObject()
                .put("focus", "push_day")
                .put("name", "Incline & Dip")
                .put("exercises", JSONArray().put(e3.second).put(e2.second).put(e1.second))
                .toString(),
        )
        assertTrue(updateAlt.toString(), updateAlt.getBoolean("ok"))
        assertFalse(updateAlt.getJSONObject("data").getBoolean("created"))
        assertEquals(2, updateAlt.getJSONObject("data").getJSONObject("template").getInt("revision"))

        // Clear day assignment and list templates
        val clearDay = service.dispatch(
            "set_default",
            JSONObject()
                .put("focus", "push_day")
                .put("mode", "clear_day")
                .put("day", FORMULA_A_UPPER_PUSH_STRENGTH_FOCUS_KEY)
                .toString(),
        )
        assertTrue(clearDay.getBoolean("ok"))
        assertEquals(0, clearDay.getJSONObject("data").getJSONObject("dayAssignments").length())

        // Unknown exercise fails cleanly without partial write
        val bad = service.dispatch(
            "upsert_template",
            JSONObject()
                .put("focus", "push_day")
                .put("name", "Broken")
                .put("exercises", JSONArray().put("Definitely Not A Real Exercise 999"))
                .toString(),
        )
        assertFalse(bad.getBoolean("ok"))
        assertTrue(bad.getString("error").contains("not found", ignoreCase = true))

        // Archive and delete work cleanly
        val archived = service.dispatch(
            "archive_template",
            JSONObject().put("focus", "push_day").put("name", "Incline & Dip").toString(),
        )
        assertTrue(archived.toString(), archived.getBoolean("ok"))
        assertEquals(1, archived.getJSONObject("data").getJSONArray("archived").length())

        val deleted = service.dispatch(
            "delete_template",
            JSONObject().put("focus", "push_day").put("name", "Incline & Dip").toString(),
        )
        assertTrue(deleted.toString(), deleted.getBoolean("ok"))
        assertEquals(0, deleted.getJSONObject("data").getJSONArray("archived").length())
    }

    @Test
    fun providerCallHandlesBase64PayloadAndReturnsBase64Json() {
        val provider = Robolectric.setupContentProvider(TemplateApiProvider::class.java)
        val req = JSONObject().put("query", "Bench").put("limit", 3).toString()
        val extras = Bundle().apply {
            putString("payload_b64", Base64.encodeToString(req.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP))
        }
        val result = provider.call("search_exercises", null, extras)
        assertTrue(result.getBoolean("ok"))
        val decoded = String(Base64.decode(result.getString("json_b64"), Base64.DEFAULT), StandardCharsets.UTF_8)
        val parsed = JSONObject(decoded)
        assertTrue(parsed.getBoolean("ok"))
        assertEquals("search_exercises", parsed.getString("method"))
    }
}
