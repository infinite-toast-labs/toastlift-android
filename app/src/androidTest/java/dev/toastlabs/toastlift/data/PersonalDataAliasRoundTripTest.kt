package dev.toastlabs.toastlift.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class PersonalDataAliasRoundTripTest {
    private val databases = mutableListOf<ToastLiftDatabase>()
    private val databaseFiles = mutableListOf<File>()

    @After
    fun cleanUp() {
        databases.forEach(ToastLiftDatabase::close)
        databaseFiles.forEach { file ->
            listOf(file, File("${file.path}-journal"), File("${file.path}-shm"), File("${file.path}-wal"))
                .forEach(File::delete)
        }
    }

    @Test
    fun exportAndImportPreserveUserConfirmedExerciseAliases() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceDatabase = newDatabase(context, "alias-source")
        val sourceCatalog = CatalogRepository(sourceDatabase)
        val sourceUser = UserRepository(sourceDatabase)
        sourceUser.saveProfile(OnboardingDraft(), activeLocationModeId = 1)
        val exerciseId = firstBundledExerciseId(sourceDatabase)
        assertTrue(sourceCatalog.addExerciseSynonym(exerciseId, "  Incline   press test alias  "))

        val export = sourceUser.exportPersonalDataJson()
        val exportJson = JSONObject(export.contents)
        val aliases = exportJson
            .getJSONObject("personal_data")
            .getJSONArray("user_confirmed_exercise_aliases")

        assertEquals(PERSONAL_DATA_EXPORT_SCHEMA_VERSION, exportJson.getInt("schema_version"))
        assertEquals(1, aliases.length())
        assertEquals(exerciseId, aliases.getJSONObject(0).getLong("exercise_id"))
        assertEquals("Incline press test alias", aliases.getJSONObject(0).getString("synonym_name"))
        assertEquals(USER_CONFIRMED_EXERCISE_SYNONYM_SOURCE, aliases.getJSONObject(0).getString("source"))

        val destinationDatabase = newDatabase(context, "alias-destination")
        val destinationCatalog = CatalogRepository(destinationDatabase)
        assertTrue(destinationCatalog.addExerciseSynonym(exerciseId, "Alias that must be replaced"))
        val destinationUser = UserRepository(destinationDatabase)
        val destinationCustomExercises = CustomExerciseRepository(
            context = context,
            database = destinationDatabase,
            catalogRepository = destinationCatalog,
            userRepository = destinationUser,
        )

        PersonalDataImporter(destinationDatabase, destinationCustomExercises).import(export.contents)

        destinationDatabase.open().rawQuery(
            """
            SELECT synonym_name, synonym_name_normalized, synonym_type, source, confidence_score
            FROM exercise_synonyms
            WHERE source = ?
            """.trimIndent(),
            arrayOf(USER_CONFIRMED_EXERCISE_SYNONYM_SOURCE),
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Incline press test alias", cursor.getString(0))
            assertEquals("incline press test alias", cursor.getString(1))
            assertEquals("custom", cursor.getString(2))
            assertEquals(USER_CONFIRMED_EXERCISE_SYNONYM_SOURCE, cursor.getString(3))
            assertEquals(1.0, cursor.getDouble(4), 0.0)
            assertFalse(cursor.moveToNext())
        }
    }

    @Test
    fun exportAliasSectionMatchesTheInstalledAppDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = ToastLiftDatabase(context).also { databases += it }
        val expected = database.open().rawQuery(
            """
            SELECT exercise_id, synonym_name, synonym_name_normalized, synonym_type,
                   source, confidence_score, created_at_utc
            FROM exercise_synonyms
            WHERE source = ?
            ORDER BY synonym_id
            """.trimIndent(),
            arrayOf(USER_CONFIRMED_EXERCISE_SYNONYM_SOURCE),
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        listOf(
                            cursor.getLong(0),
                            cursor.getString(1),
                            cursor.getString(2),
                            cursor.getString(3),
                            cursor.getString(4),
                            cursor.getDouble(5),
                            cursor.getString(6),
                        ),
                    )
                }
            }
        }

        val exportJson = JSONObject(UserRepository(database).exportPersonalDataJson().contents)
        val aliases = exportJson
            .getJSONObject("personal_data")
            .getJSONArray("user_confirmed_exercise_aliases")
        val actual = buildList {
            for (index in 0 until aliases.length()) {
                val alias = aliases.getJSONObject(index)
                add(
                    listOf(
                        alias.getLong("exercise_id"),
                        alias.getString("synonym_name"),
                        alias.getString("synonym_name_normalized"),
                        alias.getString("synonym_type"),
                        alias.getString("source"),
                        alias.getDouble("confidence_score"),
                        alias.getString("created_at_utc"),
                    ),
                )
            }
        }

        assertEquals(PERSONAL_DATA_EXPORT_SCHEMA_VERSION, exportJson.getInt("schema_version"))
        assertEquals(expected, actual)
    }

    @Test
    fun legacyBackupDoesNotEraseAliasesThatItsSchemaCouldNotRepresent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceDatabase = newDatabase(context, "legacy-alias-source")
        val sourceUser = UserRepository(sourceDatabase)
        sourceUser.saveProfile(OnboardingDraft(), activeLocationModeId = 1)
        val legacyExport = JSONObject(sourceUser.exportPersonalDataJson().contents).apply {
            put("schema_version", 7)
            getJSONObject("personal_data").remove("user_confirmed_exercise_aliases")
        }

        val destinationDatabase = newDatabase(context, "legacy-alias-destination")
        val destinationCatalog = CatalogRepository(destinationDatabase)
        val exerciseId = firstBundledExerciseId(destinationDatabase)
        assertTrue(destinationCatalog.addExerciseSynonym(exerciseId, "Alias retained for legacy import"))
        val destinationUser = UserRepository(destinationDatabase)
        val destinationCustomExercises = CustomExerciseRepository(
            context = context,
            database = destinationDatabase,
            catalogRepository = destinationCatalog,
            userRepository = destinationUser,
        )

        PersonalDataImporter(destinationDatabase, destinationCustomExercises).import(legacyExport.toString())

        destinationDatabase.open().rawQuery(
            """
            SELECT synonym_name
            FROM exercise_synonyms
            WHERE source = ?
            """.trimIndent(),
            arrayOf(USER_CONFIRMED_EXERCISE_SYNONYM_SOURCE),
        ).use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals("Alias retained for legacy import", cursor.getString(0))
            assertFalse(cursor.moveToNext())
        }
    }

    @Test
    fun templateBackupPreservesLocationDefaultsDraftsArchivedRevisionsAndSnapshots() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = newDatabase(context, "template-source")
        val user = UserRepository(db)
        val catalog = CatalogRepository(db)
        val customSource = CustomExerciseRepository(context = context, database = db, catalogRepository = catalog, userRepository = user)
        user.saveProfile(OnboardingDraft(), activeLocationModeId = 1)
        val bundledId = firstBundledExerciseId(db)
        val customExercise = customSource.saveCustomExercise(
            customSource.newDraft("Template Custom Press").copy(
                bodyRegion = "Upper Body",
                targetMuscleGroup = "Chest",
                primaryEquipment = "Dumbbell",
            ),
        )
        val home = TemplateScope(1, 1, "upper_body")
        val gym = home.copy(location = 2)
        val source = ExerciseTemplateStore(db)
        val (s1, main) = TemplateShelf().save(
            TemplateDraft("Home Main", listOf(bundledId, customExercise.id), focus = "upper_body"),
            nowUtc = "2026-01-01T10:00:00Z",
        )
        val (s2, mainRev2) = s1.save(
            TemplateDraft("Home Main", listOf(customExercise.id, bundledId), editing = main.id, focus = "upper_body"),
            nowUtc = "2026-01-02T10:00:00Z",
        )
        val (s3, day2List) = s2.save(
            TemplateDraft("Upper 2", listOf(bundledId), focus = "upper_body_2", assignToDay = "upper_body_2"),
            nowUtc = "2026-01-03T10:00:00Z",
        )
        val (s4, toArchive) = s3.save(
            TemplateDraft("Old Routine", listOf(customExercise.id), focus = "upper_body"),
            nowUtc = "2026-01-04T10:00:00Z",
        )
        val savedHome = s4
            .archive(toArchive.id, nowUtc = "2026-01-05T10:00:00Z")
            .putDraft(TemplateDraft("Home Main", listOf(bundledId), editing = mainRev2.id, today = true, focus = "upper_body", baseRevision = 2))
            .putDraft(TemplateDraft("Upper 2 Edit", listOf(bundledId, customExercise.id), editing = day2List.id, today = false, focus = "upper_body_2"))
            .putDraft(TemplateDraft("New Idea", listOf(customExercise.id), editing = null, today = false, focus = "upper_body_2"))
        val gymDraft = TemplateShelf().putDraft(TemplateDraft("Gym", listOf(bundledId), focus = "upper_body"))

        source.save(home, savedHome)
        source.save(gym, gymDraft)
        source.preferTemplates(true)

        val snapshot = TemplateSessionSnapshot(
            id = mainRev2.id,
            revision = mainRev2.revision,
            name = mainRev2.name,
            ids = mainRev2.ids,
            scope = home.key,
            focus = "upper_body_2",
            startedIds = mainRev2.ids,
            loadUnit = "imperial",
        )
        val session = ActiveSession(
            title = "Template", origin = "exercise_template", locationModeId = 1,
            startedAtUtc = "2026-01-10T10:00:00Z", focusKey = "upper_body_2", exercises = emptyList(),
        )
        WorkoutRepository(db, catalog).saveActiveSession(session, null, snapshot.json())

        val backup = user.exportPersonalDataJson(customExercises = customSource.exportCustomExercisesJson())
        assertEquals(PERSONAL_DATA_EXPORT_SCHEMA_VERSION, JSONObject(backup.contents).getInt("schema_version"))

        val target = newDatabase(context, "template-destination")
        val targetUser = UserRepository(target)
        val targetCustom = CustomExerciseRepository(context = context, database = target,
            catalogRepository = CatalogRepository(target), userRepository = targetUser)
        PersonalDataImporter(target, targetCustom).import(backup.contents)

        val restored = ExerciseTemplateStore(target)
        assertEquals(savedHome, restored.load(home))
        assertEquals(gymDraft, restored.load(gym))
        assertTrue(restored.preferTemplates())
        assertEquals(
            snapshot,
            TemplateSessionSnapshot.read(ExerciseTemplateStore.export(target.open()).getJSONObject("session/${session.startedAtUtc}")),
        )

        // Verify v9 backup migration (legacy single draft + template without revisions + trustworthy snapshot).
        val v9Backup = JSONObject(backup.contents).apply {
            put("schema_version", 9)
            val personal = getJSONObject("personal_data")
            val legacyTemplates = JSONObject()
                .put("settings", JSONObject().put("prefer", true))
                .put(
                    home.key,
                    JSONObject()
                        .put("lists", org.json.JSONArray().put(
                            JSONObject()
                                .put("id", mainRev2.id)
                                .put("revision", 2)
                                .put("name", mainRev2.name)
                                .put("ids", org.json.JSONArray(mainRev2.ids)),
                        ))
                        .put(
                            "draft",
                            JSONObject()
                                .put("name", mainRev2.name)
                                .put("ids", org.json.JSONArray(listOf(bundledId)))
                                .put("editing", mainRev2.id)
                                .put("today", true)
                                .put("focus", "upper_body"),
                        ),
                )
                .put(
                    "session/${session.startedAtUtc}",
                    JSONObject()
                        .put("id", mainRev2.id)
                        .put("revision", 1)
                        .put("name", "Home Main v1")
                        .put("ids", org.json.JSONArray(listOf(bundledId)))
                        .put("scope", home.key)
                        .put("focus", "upper_body_2")
                        .put("startedIds", org.json.JSONArray(listOf(bundledId))),
                )
            personal.put("exercise_templates", legacyTemplates)
        }
        PersonalDataImporter(target, targetCustom).import(v9Backup.toString())
        val migratedHome = restored.load(home)
        assertEquals(1, migratedHome.todayDrafts.size)
        assertEquals(listOf(bundledId), migratedHome.todayDrafts["upper_body"]?.ids)
        val migratedItem = migratedHome.lists.single()
        assertEquals(2, migratedItem.revisions.size)
        assertNull(migratedItem.revisions.first { it.revision == 1 }.savedAtUtc)
        assertEquals(session.startedAtUtc, migratedItem.revisions.first { it.revision == 1 }.observedAtUtc)

        // Verify older backup without exercise_templates restores cleanly.
        val v8Backup = JSONObject(backup.contents).apply {
            put("schema_version", 8)
            getJSONObject("personal_data").remove("exercise_templates")
        }
        PersonalDataImporter(target, targetCustom).import(v8Backup.toString())
        assertTrue(restored.load(home).lists.isEmpty())
        assertFalse(restored.preferTemplates())

        // Verify delete-all wipes template store.
        source.preferTemplates(true)
        targetUser.deleteAllPersonalData()
        assertEquals(0, ExerciseTemplateStore.export(target.open()).length())
    }

    private fun newDatabase(context: Context, label: String): ToastLiftDatabase {
        val file = File(context.cacheDir, "$label-${UUID.randomUUID()}.db")
        databaseFiles += file
        return ToastLiftDatabase(context, file).also { databases += it }
    }

    private fun firstBundledExerciseId(database: ToastLiftDatabase): Long = database.open().rawQuery(
        """
        SELECT exercise_id
        FROM exercises
        WHERE is_post_install_llm_generated = 0
        ORDER BY exercise_id
        LIMIT 1
        """.trimIndent(),
        null,
    ).use { cursor ->
        check(cursor.moveToFirst()) { "Bundled exercise catalog is empty." }
        cursor.getLong(0)
    }
}
