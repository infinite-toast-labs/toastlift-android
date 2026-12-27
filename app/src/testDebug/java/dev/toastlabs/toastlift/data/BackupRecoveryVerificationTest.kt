package dev.toastlabs.toastlift.data

import android.app.Application
import android.content.ContentValues
import android.content.Context
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.UUID

/**
 * Verifies that ToastLift personal-data backups (including decrypted historical copies from
 * the Option 1 sync host) restore cleanly via PersonalDataImporter into an isolated database.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class BackupRecoveryVerificationTest {
    private val databases = mutableListOf<ToastLiftDatabase>()
    private val databaseFiles = mutableListOf<File>()

    @After
    fun tearDown() {
        databases.forEach(ToastLiftDatabase::close)
        databaseFiles.forEach { file ->
            listOf(file, File("${file.path}-journal"), File("${file.path}-shm"), File("${file.path}-wal"))
                .forEach(File::delete)
        }
    }

    @Test
    fun individualRatingsSurviveResumeAbandonAndFinish() {
        val db = newIsolatedDatabase(RuntimeEnvironment.getApplication(), "set-rir")
        val repo = WorkoutRepository(db, CatalogRepository(db))
        val id = firstBundledExerciseId(db)
        val ratings = listOf(0, null, 2)
        val sets = ratings.mapIndexed { i, rir ->
            SessionSet(setNumber = i + 1, targetReps = "6-10", weight = "90", reps = "6",
                completed = true, setRir = rir)
        }
        val exercise = SessionExercise(id, "Test row", "Upper Body", "Back", "Machine", 90, sets,
            lastSetRepsInReserve = 2)
        val session = ActiveSession("Pull", "manual", 1, "2026-12-01T14:00:00Z", exercises = listOf(exercise))
        repo.saveActiveSession(session, 0)
        val resumed = repo.loadActiveSession()!!.session
        assertEquals(ratings, resumed.exercises.single().sets.map { it.setRir })
        repo.saveAbandonedWorkout(resumed)
        val recovered = repo.loadAbandonedWorkout()!!
        assertEquals(ratings, recovered.exercises.single().sets.map { it.setRir })
        repo.saveCompletedWorkout(recovered)
        val logged = repo.loadExerciseHistory(id, "Test row").entries.single()
        assertEquals(ratings, logged.workingSets.sortedBy { it.setNumber }.map { it.setRir })
    }

    @Test
    fun earlierSnapshotRestoresCleanlyIntoIsolatedDatabase() {
        val context = RuntimeEnvironment.getApplication()
        val sourceDb = newIsolatedDatabase(context, "recovery-source")
        val sourceCatalog = CatalogRepository(sourceDb)
        val sourceUser = UserRepository(sourceDb)
        val sourceCustom = CustomExerciseRepository(context, sourceDb, sourceCatalog, sourceUser)

        sourceUser.saveProfile(OnboardingDraft(), activeLocationModeId = 1)
        val exerciseId = firstBundledExerciseId(sourceDb)

        insertCompletedWorkout(
            db = sourceDb,
            title = "Workout 1 - Push",
            startedAtUtc = "2026-12-01T14:00:00Z",
            completedAtUtc = "2026-12-01T14:45:00Z",
            exerciseId = exerciseId,
            exerciseName = "Bench Press",
            setCount = 3,
        )
        val exportV1 = sourceUser.exportPersonalDataJson(sourceCustom.exportCustomExercisesJson())

        insertCompletedWorkout(
            db = sourceDb,
            title = "Workout 2 - Pull",
            startedAtUtc = "2026-12-03T14:00:00Z",
            completedAtUtc = "2026-12-03T14:50:00Z",
            exerciseId = exerciseId,
            exerciseName = "Bench Press",
            setCount = 3,
        )
        val workouts = WorkoutRepository(sourceDb, sourceCatalog)
        val sets = workouts.loadExerciseHistory(exerciseId, "Bench").entries.first().workingSets.sortedBy { it.setNumber }
        workouts.updateHistoricalSetRir(exerciseId, sets.first().performedSetId!!, 0)
        workouts.updateHistoricalSetRir(exerciseId, sets.last().performedSetId!!, 5)
        val exportV2 = sourceUser.exportPersonalDataJson(sourceCustom.exportCustomExercisesJson())

        // Restore earlier v1 backup into a fresh isolated DB and verify v2 did not leak.
        val isolatedV1 = newIsolatedDatabase(context, "recovery-v1")
        val v1Catalog = CatalogRepository(isolatedV1)
        val v1User = UserRepository(isolatedV1)
        val v1Custom = CustomExerciseRepository(context, isolatedV1, v1Catalog, v1User)
        val v1Summary = PersonalDataImporter(isolatedV1, v1Custom).import(exportV1.contents)
        assertEquals(1, v1Summary.completedWorkouts)
        assertEquals(1, countRows(isolatedV1, "SELECT COUNT(*) FROM performed_workouts"))
        assertEquals(3, countRows(isolatedV1, "SELECT COUNT(*) FROM performed_sets WHERE is_completed = 1"))

        // Restore newer v2 backup into a separate isolated DB and verify full cumulative history.
        val isolatedV2 = newIsolatedDatabase(context, "recovery-v2")
        val v2Catalog = CatalogRepository(isolatedV2)
        val v2User = UserRepository(isolatedV2)
        val v2Custom = CustomExerciseRepository(context, isolatedV2, v2Catalog, v2User)
        val v2Summary = PersonalDataImporter(isolatedV2, v2Custom).import(exportV2.contents)
        assertEquals(2, v2Summary.completedWorkouts)
        val restored = WorkoutRepository(isolatedV2, v2Catalog)
        val entry = restored.loadExerciseHistory(exerciseId, "Bench").entries.first()
        assertEquals(5, entry.lastSetRepsInReserve)
        assertEquals(listOf(0, null, 5), entry.workingSets.sortedBy { it.setNumber }.map { it.setRir })
        val history = GeneratorRepository(isolatedV2, v2User).loadHistoricalSetsForRecommendations().take(3)
        assertEquals(listOf(0, null, 5), history.map { it.setRir })
        assertEquals(listOf(true, false, true), history.map { it.effortAppliesToSet })
        restored.updateHistoricalSetRir(exerciseId, entry.workingSets.maxBy { it.setNumber }.performedSetId!!, null)
        assertEquals(null, restored.loadExerciseHistory(exerciseId, "Bench").entries.first().lastSetRepsInReserve)
        assertEquals(2, countRows(isolatedV2, "SELECT COUNT(*) FROM performed_workouts"))
        assertEquals(6, countRows(isolatedV2, "SELECT COUNT(*) FROM performed_sets WHERE is_completed = 1"))
    }

    @Test
    fun verifyRecoveredHostBackupRestoresIntoIsolatedDatabase() {
        val jsonPath = System.getenv("TOASTLIFT_VERIFY_RESTORE_JSON")?.trim().orEmpty()
        if (jsonPath.isEmpty()) {
            // Only runs against an external decrypted host backup when invoked via sync-verify-restore.
            return
        }
        val backupFile = File(jsonPath)
        assertTrue("Decrypted backup file must exist: $jsonPath", backupFile.isFile)
        val contents = backupFile.readText(Charsets.UTF_8)

        val context = RuntimeEnvironment.getApplication()
        val isolatedDb = newIsolatedDatabase(context, "host-restore-verify")
        val catalog = CatalogRepository(isolatedDb)
        val user = UserRepository(isolatedDb)
        val custom = CustomExerciseRepository(context, isolatedDb, catalog, user)

        val summary = PersonalDataImporter(isolatedDb, custom).import(contents)
        val restoredWorkouts = countRows(isolatedDb, "SELECT COUNT(*) FROM performed_workouts")
        val restoredCompletedSets = countRows(isolatedDb, "SELECT COUNT(*) FROM performed_sets WHERE is_completed = 1")
        val restoredCustomExercises = countRows(
            isolatedDb,
            "SELECT COUNT(*) FROM exercises WHERE is_post_install_llm_generated = 1",
        )

        assertEquals(summary.completedWorkouts, restoredWorkouts)
        assertEquals(summary.customExercises, restoredCustomExercises)

        System.getenv("TOASTLIFT_VERIFY_EXPECTED_WORKOUTS")?.toIntOrNull()?.let { expected ->
            assertEquals("Restored workout count must match host derived store", expected, restoredWorkouts)
        }
        System.getenv("TOASTLIFT_VERIFY_EXPECTED_SETS")?.toIntOrNull()?.let { expected ->
            assertEquals("Restored completed set count must match host derived store", expected, restoredCompletedSets)
        }
        System.getenv("TOASTLIFT_VERIFY_EXPECTED_CUSTOM_EXERCISES")?.toIntOrNull()?.let { expected ->
            assertEquals("Restored custom exercise count must match host derived store", expected, restoredCustomExercises)
        }

        // Verify the restored isolated DB can cleanly re-export a valid schema-v10 backup.
        val reExport = user.exportPersonalDataJson(custom.exportCustomExercisesJson())
        val reExportRoot = JSONObject(reExport.contents)
        assertEquals("ToastLift", reExportRoot.getString("app"))
        assertEquals(PERSONAL_DATA_EXPORT_SCHEMA_VERSION, reExportRoot.getInt("schema_version"))
        assertEquals(
            restoredWorkouts,
            reExportRoot.getJSONObject("personal_data").getJSONArray("completed_workouts").length(),
        )
    }

    private fun newIsolatedDatabase(context: Context, label: String): ToastLiftDatabase {
        val file = File(context.cacheDir, "$label-${UUID.randomUUID()}.db")
        databaseFiles += file
        return ToastLiftDatabase(context, file).also { databases += it }
    }

    private fun firstBundledExerciseId(database: ToastLiftDatabase): Long = database.open().rawQuery(
        "SELECT exercise_id FROM exercises WHERE is_post_install_llm_generated = 0 ORDER BY exercise_id LIMIT 1",
        null,
    ).use { c ->
        check(c.moveToFirst()) { "Bundled exercise catalog is empty." }
        c.getLong(0)
    }

    private fun countRows(database: ToastLiftDatabase, sql: String): Int =
        database.open().rawQuery(sql, null).use { c ->
            check(c.moveToFirst())
            c.getInt(0)
        }

    private fun insertCompletedWorkout(
        db: ToastLiftDatabase,
        title: String,
        startedAtUtc: String,
        completedAtUtc: String,
        exerciseId: Long,
        exerciseName: String,
        setCount: Int,
    ) {
        val sqlDb = db.open()
        val workoutId = sqlDb.insertOrThrow(
            "performed_workouts",
            null,
            ContentValues().apply {
                put("title", title)
                put("origin_type", "generated")
                put("location_mode_id", 1L)
                put("focus_key", "upper_push_strength")
                put("started_at_utc", startedAtUtc)
                put("completed_at_utc", completedAtUtc)
                put("actual_duration_seconds", 2700)
            },
        )
        val peId = sqlDb.insertOrThrow(
            "performed_exercises",
            null,
            ContentValues().apply {
                put("performed_workout_id", workoutId)
                put("sort_order", 0)
                put("exercise_id", exerciseId)
                put("exercise_name", exerciseName)
                put("intensity_category", "STANDARD")
            },
        )
        for (setNumber in 1..setCount) {
            sqlDb.insertOrThrow(
                "performed_sets",
                null,
                ContentValues().apply {
                    put("performed_exercise_id", peId)
                    put("set_number", setNumber)
                    put("target_reps", "8-10")
                    put("recommended_reps", 8)
                    put("recommended_weight_value", 60.0)
                    put("actual_reps", 8)
                    put("weight_value", 60.0)
                    put("is_completed", 1)
                    put("completed_at_utc", completedAtUtc)
                },
            )
        }
    }
}
