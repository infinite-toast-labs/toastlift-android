package dev.toastlabs.toastlift.data

import android.app.Application
import android.content.ContentValues
import android.content.Context
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.GZIPInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class HostSnapshotSyncClientTest {
    private val databases = mutableListOf<ToastLiftDatabase>()
    private val tempFiles = mutableListOf<File>()

    @After
    fun tearDown() {
        databases.forEach(ToastLiftDatabase::close)
        tempFiles.forEach { file ->
            listOf(file, File("${file.path}-journal"), File("${file.path}-shm"), File("${file.path}-wal"))
                .forEach(File::delete)
        }
    }

    @Test
    fun buildTypeGatingKeepsReleaseAndStagingOffline() {
        assertTrue(HostSyncAvailability.isEnabledForBuildType("zstore"))
        assertTrue(HostSyncAvailability.isEnabledForBuildType("debug"))
        assertFalse(HostSyncAvailability.isEnabledForBuildType("release"))
        assertFalse(HostSyncAvailability.isEnabledForBuildType("staging"))
    }

    @Test
    fun credentialsStorePersistsMirrorAndMonotonicRevisions() {
        val context = RuntimeEnvironment.getApplication()
        val prefsName = "test_sync_prefs_${UUID.randomUUID()}"
        val mirrorFile = File(context.cacheDir, "test_sync_mirror_${UUID.randomUUID()}.json").also { tempFiles += it }

        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val store = HostSyncCredentialsStore(prefs, mirrorFile)
        assertFalse(store.isConfigured())

        store.saveConfig("https://sync.example.ts.net/", "tlsync_abc123.secret9876", customDeviceId = "pixel-9")
        assertTrue(store.isConfigured())
        assertEquals("https://sync.example.ts.net", store.readServerUrl())
        assertEquals("…9876", store.maskedTokenSuffix())
        assertEquals("pixel-9", store.deviceId())
        assertEquals(1L, store.nextSourceRevision())
        assertEquals(2L, store.nextSourceRevision())
        assertTrue(mirrorFile.isFile)

        // Simulate SharedPreferences wiped during reinstall while noBackup mirror survives.
        prefs.edit().clear().commit()
        val restored = HostSyncCredentialsStore(prefs, mirrorFile)
        assertTrue(restored.isConfigured())
        assertEquals("https://sync.example.ts.net", restored.readServerUrl())
        assertEquals("pixel-9", restored.deviceId())
        assertEquals(3L, restored.nextSourceRevision())
    }

    @Test
    fun offlineWorkoutRetriesOnReconnectAndUploadsValidGzippedSchemaV10Export() {
        val context = RuntimeEnvironment.getApplication()
        val db = newIsolatedDatabase(context, "sync-offline")
        val catalog = CatalogRepository(db)
        val user = UserRepository(db)
        val custom = CustomExerciseRepository(context, db, catalog, user)
        user.saveProfile(OnboardingDraft(), activeLocationModeId = 1)
        val exerciseId = firstBundledExerciseId(db)

        val prefs = context.getSharedPreferences("sync_offline_${UUID.randomUUID()}", Context.MODE_PRIVATE)
        val creds = HostSyncCredentialsStore(prefs, mirrorFile = null)
        creds.saveConfig("https://sync.tailnet.ts.net", "tlsync_test.tok1234", customDeviceId = "pixel-test")

        var isOnline = false
        var nextServerVersion = 1L
        val receivedRequests = mutableListOf<SnapshotUploadRequest>()
        val fakeScheduler = FakeRetryScheduler()

        val client = HostSnapshotSyncClient(
            credentials = creds,
            exportPayload = { user.exportPersonalDataJson(custom.exportCustomExercisesJson()) },
            hasProfile = { user.loadProfile() != null },
            transport = object : SnapshotUploadTransport {
                override fun putSnapshot(request: SnapshotUploadRequest): SnapshotUploadResponse {
                    if (!isOnline) throw IOException("Network unreachable")
                    receivedRequests += request
                    val ver = nextServerVersion++
                    return SnapshotUploadResponse(
                        201,
                        """{"snapshot_version":$ver,"disposition":"promoted_latest","is_latest":true,"latest_snapshot_version":$ver}""",
                    )
                }
            },
            retryScheduler = fakeScheduler,
            enabled = true,
        )

        // 1. Finish Workout 1 while offline -> fails retryably, marks pending, schedules retry job.
        insertCompletedWorkout(db, "Offline Push 1", "2026-12-01T14:00:00Z", "2026-12-01T14:45:00Z", exerciseId)
        val offlineOutcome = client.syncNow("workout_finished")
        assertTrue(offlineOutcome is HostSyncOutcome.RetryableFailure)
        assertTrue(offlineOutcome.shouldRetry)
        assertTrue(creds.hasPendingUpload())
        assertEquals(1, fakeScheduler.scheduleCount)
        assertFalse(creds.statusSnapshot().lastError.orEmpty().contains("tok1234"))

        // 2. Network reconnects -> retry job drains pending upload with real gzipped schema-v10 JSON.
        isOnline = true
        val reconnectOutcome = client.drainPendingNow()
        assertTrue(reconnectOutcome is HostSyncOutcome.Uploaded)
        val uploaded1 = reconnectOutcome as HostSyncOutcome.Uploaded
        assertEquals(1L, uploaded1.snapshotVersion)
        assertFalse(creds.hasPendingUpload())
        assertTrue(fakeScheduler.cancelCount >= 1)
        assertEquals(1, receivedRequests.size)

        val req1 = receivedRequests.first()
        assertEquals("pixel-test", req1.deviceId)
        assertEquals("workout_finished", req1.eventType)
        assertEquals(2L, req1.sourceRevision)
        val json1 = JSONObject(gunzipToString(req1.gzippedBody))
        assertEquals("ToastLift", json1.getString("app"))
        assertEquals(PERSONAL_DATA_EXPORT_KIND, json1.getString("backup_kind"))
        assertEquals(PERSONAL_DATA_EXPORT_SCHEMA_VERSION, json1.getInt("schema_version"))
        assertEquals(1, json1.getJSONObject("personal_data").getJSONArray("completed_workouts").length())

        // 3. Finish Workout 2 while online -> monotonic revision advances and cumulative history contains both.
        insertCompletedWorkout(db, "Online Pull 2", "2026-12-03T14:00:00Z", "2026-12-03T14:50:00Z", exerciseId)
        val secondOutcome = client.syncNow("workout_finished")
        assertTrue(secondOutcome is HostSyncOutcome.Uploaded)
        assertEquals(2L, (secondOutcome as HostSyncOutcome.Uploaded).snapshotVersion)
        assertEquals(3L, receivedRequests.last().sourceRevision)
        val json2 = JSONObject(gunzipToString(receivedRequests.last().gzippedBody))
        assertEquals(2, json2.getJSONObject("personal_data").getJSONArray("completed_workouts").length())
    }

    @Test
    fun midFlightMutationTriggersImmediateFollowUpUpload() {
        val context = RuntimeEnvironment.getApplication()
        val db = newIsolatedDatabase(context, "sync-midflight")
        val catalog = CatalogRepository(db)
        val user = UserRepository(db)
        val custom = CustomExerciseRepository(context, db, catalog, user)
        user.saveProfile(OnboardingDraft(), activeLocationModeId = 1)

        val prefs = context.getSharedPreferences("sync_midflight_${UUID.randomUUID()}", Context.MODE_PRIVATE)
        val creds = HostSyncCredentialsStore(prefs, mirrorFile = null)
        creds.saveConfig("https://sync.tailnet.ts.net", "tlsync_mid.tok9999")

        val injectedEdit = AtomicBoolean(false)
        val eventsSent = mutableListOf<String>()
        var ver = 1L

        val client = HostSnapshotSyncClient(
            credentials = creds,
            exportPayload = { user.exportPersonalDataJson(custom.exportCustomExercisesJson()) },
            hasProfile = { user.loadProfile() != null },
            transport = object : SnapshotUploadTransport {
                override fun putSnapshot(request: SnapshotUploadRequest): SnapshotUploadResponse {
                    eventsSent += request.eventType
                    if (injectedEdit.compareAndSet(false, true)) {
                        // Simulate a template edit arriving while the first upload is in flight.
                        creds.markPending("template_changed")
                    }
                    val v = ver++
                    return SnapshotUploadResponse(201, """{"snapshot_version":$v,"disposition":"promoted_latest","is_latest":true}""")
                }
            },
            retryScheduler = FakeRetryScheduler(),
            enabled = true,
        )

        val outcome = client.syncNow("workout_finished")
        assertTrue(outcome is HostSyncOutcome.Uploaded)
        assertEquals(listOf("workout_finished", "template_changed"), eventsSent)
        assertFalse(creds.hasPendingUpload())
    }

    @Test
    fun unauthorized401StopsRetriesAndRedactsToken() {
        val context = RuntimeEnvironment.getApplication()
        val db = newIsolatedDatabase(context, "sync-401")
        val catalog = CatalogRepository(db)
        val user = UserRepository(db)
        val custom = CustomExerciseRepository(context, db, catalog, user)
        user.saveProfile(OnboardingDraft(), activeLocationModeId = 1)

        val prefs = context.getSharedPreferences("sync_401_${UUID.randomUUID()}", Context.MODE_PRIVATE)
        val creds = HostSyncCredentialsStore(prefs, mirrorFile = null)
        creds.saveConfig("https://sync.tailnet.ts.net", "tlsync_secret.supersecret123")
        val fakeScheduler = FakeRetryScheduler()

        val client = HostSnapshotSyncClient(
            credentials = creds,
            exportPayload = { user.exportPersonalDataJson(custom.exportCustomExercisesJson()) },
            hasProfile = { user.loadProfile() != null },
            transport = object : SnapshotUploadTransport {
                override fun putSnapshot(request: SnapshotUploadRequest): SnapshotUploadResponse =
                    SnapshotUploadResponse(401, """{"error":"unauthorized","message":"bad token"}""")
            },
            retryScheduler = fakeScheduler,
            enabled = true,
        )

        val outcome = client.syncNow("manual_sync")
        assertTrue(outcome is HostSyncOutcome.PermanentFailure)
        assertFalse(outcome.shouldRetry)
        assertFalse(creds.hasPendingUpload())
        assertEquals(0, fakeScheduler.scheduleCount)
        assertNotNull(creds.statusSnapshot().lastError)
        assertFalse(creds.statusSnapshot().lastError!!.contains("supersecret123"))
    }

    @Test
    fun liveEndToEndUploadToRunningPythonSyncHostWhenConfigured() {
        val liveUrl = System.getenv("TOASTLIFT_LIVE_SYNC_HOST_URL")?.trim().orEmpty()
        val liveToken = System.getenv("TOASTLIFT_LIVE_SYNC_UPLOAD_TOKEN")?.trim().orEmpty()
        if (liveUrl.isEmpty() || liveToken.isEmpty()) return

        val context = RuntimeEnvironment.getApplication()
        val db = newIsolatedDatabase(context, "sync-live-host")
        val catalog = CatalogRepository(db)
        val user = UserRepository(db)
        val custom = CustomExerciseRepository(context, db, catalog, user)
        user.saveProfile(OnboardingDraft(), activeLocationModeId = 1)
        val exerciseId = firstBundledExerciseId(db)

        val prefs = context.getSharedPreferences("sync_live_${UUID.randomUUID()}", Context.MODE_PRIVATE)
        val creds = HostSyncCredentialsStore(prefs, mirrorFile = null)
        creds.saveConfig(liveUrl, liveToken, customDeviceId = "android-live-e2e")

        val client = HostSnapshotSyncClient(
            credentials = creds,
            exportPayload = { user.exportPersonalDataJson(custom.exportCustomExercisesJson()) },
            hasProfile = { user.loadProfile() != null },
            transport = HttpUrlConnectionSnapshotTransport(),
            retryScheduler = FakeRetryScheduler(),
            enabled = true,
        )

        insertCompletedWorkout(db, "Live Sync Workout 1", "2026-12-01T14:00:00Z", "2026-12-01T14:45:00Z", exerciseId)
        val out1 = client.syncNow("workout_finished")
        assertTrue("Expected Uploaded for v1, got $out1", out1 is HostSyncOutcome.Uploaded)
        assertEquals(1L, (out1 as HostSyncOutcome.Uploaded).snapshotVersion)

        Thread.sleep(50)
        insertCompletedWorkout(db, "Live Sync Workout 2", "2026-12-03T14:00:00Z", "2026-12-03T14:50:00Z", exerciseId)
        val out2 = client.syncNow("workout_finished")
        assertTrue("Expected Uploaded for v2, got $out2", out2 is HostSyncOutcome.Uploaded)
        assertEquals(2L, (out2 as HostSyncOutcome.Uploaded).snapshotVersion)
        assertNull(creds.statusSnapshot().lastError)
    }

    private class FakeRetryScheduler : HostSyncRetryScheduler {
        var scheduleCount = 0
        var cancelCount = 0
        override fun scheduleRetry() { scheduleCount++ }
        override fun cancelRetry() { cancelCount++ }
    }

    private fun newIsolatedDatabase(context: Context, label: String): ToastLiftDatabase {
        val file = File(context.cacheDir, "$label-${UUID.randomUUID()}.db").also { tempFiles += it }
        return ToastLiftDatabase(context, file).also { databases += it }
    }

    private fun firstBundledExerciseId(database: ToastLiftDatabase): Long = database.open().rawQuery(
        "SELECT exercise_id FROM exercises WHERE is_post_install_llm_generated = 0 ORDER BY exercise_id LIMIT 1",
        null,
    ).use { c ->
        check(c.moveToFirst())
        c.getLong(0)
    }

    private fun insertCompletedWorkout(
        db: ToastLiftDatabase,
        title: String,
        startedAtUtc: String,
        completedAtUtc: String,
        exerciseId: Long,
    ) {
        val sqlDb = db.open()
        val wid = sqlDb.insertOrThrow(
            "performed_workouts",
            null,
            ContentValues().apply {
                put("title", title)
                put("origin_type", "generated")
                put("location_mode_id", 1L)
                put("focus_key", "upper_push_strength")
                put("started_at_utc", startedAtUtc)
                put("completed_at_utc", completedAtUtc)
                put("actual_duration_seconds", 2400)
            },
        )
        val peId = sqlDb.insertOrThrow(
            "performed_exercises",
            null,
            ContentValues().apply {
                put("performed_workout_id", wid)
                put("sort_order", 0)
                put("exercise_id", exerciseId)
                put("exercise_name", "Bench Press")
                put("intensity_category", "STANDARD")
            },
        )
        for (setNumber in 1..3) {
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

    private fun gunzipToString(bytes: ByteArray): String =
        GZIPInputStream(ByteArrayInputStream(bytes)).bufferedReader(Charsets.UTF_8).use { it.readText() }
}
