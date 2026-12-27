package dev.toastlabs.toastlift.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Delayed
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveWorkoutSyncClientTest {

    /** Captures scheduled tasks without running them asynchronously so tests drive execution deterministically. */
    private class ManualScheduler : ScheduledThreadPoolExecutor(1) {
        val scheduledDelaysMs = mutableListOf<Long>()

        override fun execute(command: Runnable) {
            scheduledDelaysMs.add(0L)
        }

        override fun schedule(command: Runnable, delay: Long, unit: TimeUnit): ScheduledFuture<*> {
            scheduledDelaysMs.add(unit.toMillis(delay))
            return object : ScheduledFuture<Any?> {
                private var cancelled = false
                override fun cancel(mayInterruptIfRunning: Boolean): Boolean {
                    cancelled = true
                    return true
                }
                override fun isCancelled(): Boolean = cancelled
                override fun isDone(): Boolean = cancelled
                override fun get(): Any? = null
                override fun get(timeout: Long, unit: TimeUnit): Any? = null
                override fun getDelay(targetUnit: TimeUnit): Long = targetUnit.convert(delay, unit)
                override fun compareTo(other: Delayed): Int = 0
            }
        }
    }

    private class FakeLiveTransport : LiveWorkoutTransport {
        val pings = CopyOnWriteArrayList<String>()
        val puts = CopyOnWriteArrayList<Pair<Long, JSONObject>>()
        val deletes = CopyOnWriteArrayList<Triple<String, Long, String>>()
        @Volatile var failNetwork: Boolean = false
        @Volatile var httpCode: Int = 200

        override fun ping(serverUrl: String, bearerToken: String): LiveWorkoutHttpResponse {
            pings.add(serverUrl)
            if (failNetwork) throw IOException("Tailscale offline")
            return LiveWorkoutHttpResponse(httpCode, """{"ok":true}""")
        }

        override fun putLiveWorkout(
            serverUrl: String,
            bearerToken: String,
            deviceId: String,
            clientSequence: Long,
            gzippedBody: ByteArray,
        ): LiveWorkoutHttpResponse {
            if (failNetwork) throw IOException("Tailscale offline")
            val json = GZIPInputStream(ByteArrayInputStream(gzippedBody)).bufferedReader().use { it.readText() }
            puts.add(clientSequence to JSONObject(json))
            return LiveWorkoutHttpResponse(httpCode, """{"disposition":"updated"}""")
        }

        override fun deleteLiveWorkout(
            serverUrl: String,
            bearerToken: String,
            deviceId: String,
            sessionId: String,
            clientSequence: Long,
            reason: String,
        ): LiveWorkoutHttpResponse {
            if (failNetwork) throw IOException("Tailscale offline")
            deletes.add(Triple(sessionId, clientSequence, reason))
            return LiveWorkoutHttpResponse(httpCode, """{"disposition":"cleared"}""")
        }
    }

    private fun sampleSession(
        startedAtUtc: String = "2026-12-27T14:00:00Z",
        completed: Boolean = false,
        isPaused: Boolean = false,
        weight: String = "120",
    ): ActiveSession = ActiveSession(
        title = "Upper Pull Strength",
        origin = "exercise_template",
        locationModeId = 2L,
        startedAtUtc = startedAtUtc,
        focusKey = "upper_pull_strength",
        isPaused = isPaused,
        pausedAtUtc = if (isPaused) "2026-12-27T14:05:00Z" else null,
        exercises = listOf(
            SessionExercise(
                exerciseId = 101L,
                name = "Seated Row Machine",
                bodyRegion = "Upper Body",
                targetMuscleGroup = "Back",
                equipment = "Machine",
                restSeconds = 90,
                sets = listOf(
                    SessionSet(
                        setNumber = 1,
                        targetReps = "6-8",
                        recommendedReps = 6,
                        recommendedWeight = "120",
                        reps = if (completed) "6" else "",
                        weight = weight,
                        completed = completed,
                        completedAtUtc = if (completed) "2026-12-27T14:03:00Z" else null,
                        setRir = if (completed) 2 else null,
                    ),
                ),
            ),
        ),
    )

    private fun newStore(name: String): HostSyncCredentialsStore {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences(name, Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        return HostSyncCredentialsStore(prefs = prefs, mirrorFile = null)
    }

    @Test
    fun offlineWorkoutReconnectsOnAppForegroundAndClearsOnAbandonAndFinish() {
        val store = newStore("live_sync_test_1")
        store.saveConfig("https://mac.tail.ts.net:8443", "a".repeat(64), "pixel-test")
        val transport = FakeLiveTransport().apply { failNetwork = true }
        val scheduler = ManualScheduler()
        val client = LiveWorkoutSyncClient(
            credentials = store,
            resolveLocationName = { "Gym" },
            resolveLoadUnit = { "imperial" },
            transport = transport,
            enabled = true,
            debounceMs = 1_500L,
            initialRetryDelayMs = 5_000L,
            maxRetryDelayMs = 60_000L,
            heartbeatIntervalMs = 60_000L,
            scheduler = scheduler,
        )
        try {
            val s1 = sampleSession(completed = false)
            client.onSessionUpdated(s1)
            // New workout starts with immediate (0ms) sync
            assertEquals(0L, scheduler.scheduledDelaysMs.last())

            // Failure 1 -> DISCONNECTED + 5s exponential backoff
            assertFalse(client.syncOrPingNow(forceUpload = false))
            assertEquals(LiveSyncConnectionStatus.DISCONNECTED, client.uiState.value.status)
            assertEquals(5, client.uiState.value.nextRetryDelaySeconds)

            // Failure 2 -> 10s exponential backoff
            assertFalse(client.syncOrPingNow(forceUpload = false))
            assertEquals(10, client.uiState.value.nextRetryDelaySeconds)

            // User reconnects Tailscale and switches back to ToastLift -> turns green immediately
            transport.failNetwork = false
            client.onAppForegrounded(s1)
            assertTrue(client.syncOrPingNow(forceUpload = false))
            assertEquals(LiveSyncConnectionStatus.CONNECTED, client.uiState.value.status)
            assertNull(client.uiState.value.lastErrorMessage)

            // Typing a weight edit debounces 1500ms; completing a set syncs immediately (0ms)
            client.onSessionUpdated(sampleSession(completed = false, weight = "125"))
            assertEquals(1_500L, scheduler.scheduledDelaysMs.last())

            val s2 = sampleSession(completed = true, weight = "125")
            client.onSessionUpdated(s2)
            assertEquals(0L, scheduler.scheduledDelaysMs.last())
            assertTrue(client.syncOrPingNow(forceUpload = false))
            assertEquals(LiveSyncConnectionStatus.CONNECTED, client.uiState.value.status)
            assertEquals(2, transport.puts.size)
            val uploaded = transport.puts.last().second
            assertEquals("Gym", uploaded.getString("location_mode_name"))
            assertEquals(125.0, uploaded.getJSONArray("exercises").getJSONObject(0).getJSONArray("sets").getJSONObject(0).getDouble("weight_value"), 0.01)

            // Abandon workout queues and sends DELETE with strictly higher monotonic sequence
            val seqBeforeAbandon = transport.puts.last().first
            client.onWorkoutAbandoned(s2)
            assertTrue(client.drainPendingDeleteNow())
            assertEquals(1, transport.deletes.size)
            assertEquals("abandoned", transport.deletes[0].third)
            assertTrue(transport.deletes[0].second > seqBeforeAbandon)

            // Resume abandoned workout uploads with sequence > abandon sequence
            client.onSessionUpdated(s2)
            assertTrue(client.syncOrPingNow(forceUpload = false))
            assertTrue(transport.puts.last().first > transport.deletes[0].second)

            // Offline finish queues finished delete and clears pending live state cleanly when online
            transport.failNetwork = true
            client.onWorkoutFinished(s2)
            assertFalse(client.drainPendingDeleteNow())
            assertEquals("finished", store.pendingLiveDelete()?.reason)
            transport.failNetwork = false
            assertTrue(client.drainPendingDeleteNow())
            assertNull(store.pendingLiveDelete())
        } finally {
            client.shutdown()
        }
    }

    @Test
    fun disabledBuildTypeNeverPerformsNetworkCalls() {
        val store = newStore("live_sync_test_disabled")
        store.saveConfig("https://mac.tail.ts.net:8443", "b".repeat(64), "pixel-test")
        val transport = FakeLiveTransport()
        val client = LiveWorkoutSyncClient(
            credentials = store,
            transport = transport,
            enabled = false,
            heartbeatIntervalMs = 0L,
            scheduler = ManualScheduler(),
        )
        try {
            assertFalse(client.uiState.value.enabled)
            client.onSessionUpdated(sampleSession(completed = true), immediate = true)
            client.forceSyncNow(sampleSession(completed = true))
            assertFalse(client.syncOrPingNow(forceUpload = true))
            assertTrue(transport.puts.isEmpty())
            assertTrue(transport.pings.isEmpty())
            assertTrue(transport.deletes.isEmpty())
        } finally {
            client.shutdown()
        }
    }
}
