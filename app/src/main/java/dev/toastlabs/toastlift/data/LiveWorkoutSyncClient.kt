package dev.toastlabs.toastlift.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit

enum class LiveSyncConnectionStatus {
    UNCONFIGURED,
    CHECKING,
    CONNECTED,
    DISCONNECTED,
}

data class LiveSyncUiState(
    val enabled: Boolean = false,
    val status: LiveSyncConnectionStatus = LiveSyncConnectionStatus.UNCONFIGURED,
    val isSyncing: Boolean = false,
    val lastSyncedAtUtc: String? = null,
    val lastErrorMessage: String? = null,
    val pendingChanges: Boolean = false,
    val nextRetryDelaySeconds: Int? = null,
)

internal data class LiveWorkoutHttpResponse(
    val httpCode: Int,
    val body: String,
)

internal interface LiveWorkoutTransport {
    @Throws(IOException::class)
    fun ping(serverUrl: String, bearerToken: String): LiveWorkoutHttpResponse

    @Throws(IOException::class)
    fun putLiveWorkout(
        serverUrl: String,
        bearerToken: String,
        deviceId: String,
        clientSequence: Long,
        gzippedBody: ByteArray,
    ): LiveWorkoutHttpResponse

    @Throws(IOException::class)
    fun deleteLiveWorkout(
        serverUrl: String,
        bearerToken: String,
        deviceId: String,
        sessionId: String,
        clientSequence: Long,
        reason: String,
    ): LiveWorkoutHttpResponse
}

internal class HttpUrlConnectionLiveWorkoutTransport(
    private val connectTimeoutMs: Int = 5_000,
    private val readTimeoutMs: Int = 10_000,
) : LiveWorkoutTransport {

    override fun ping(serverUrl: String, bearerToken: String): LiveWorkoutHttpResponse {
        val endpoint = URL("${serverUrl.trimEnd('/')}/v1/sync-ping")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            useCaches = false
            setRequestProperty("Authorization", "Bearer $bearerToken")
            setRequestProperty("Accept", "application/json")
        }
        return readResponse(conn)
    }

    override fun putLiveWorkout(
        serverUrl: String,
        bearerToken: String,
        deviceId: String,
        clientSequence: Long,
        gzippedBody: ByteArray,
    ): LiveWorkoutHttpResponse {
        val endpoint = URL("${serverUrl.trimEnd('/')}/v1/live-workout")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doOutput = true
            useCaches = false
            setRequestProperty("Authorization", "Bearer $bearerToken")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Content-Encoding", "gzip")
            setRequestProperty("X-ToastLift-Device-Id", deviceId)
            setRequestProperty("X-ToastLift-Client-Sequence", clientSequence.toString())
            setFixedLengthStreamingMode(gzippedBody.size)
        }
        try {
            conn.outputStream.use { out ->
                out.write(gzippedBody)
                out.flush()
            }
            return readResponse(conn)
        } catch (io: IOException) {
            conn.disconnect()
            throw io
        }
    }

    override fun deleteLiveWorkout(
        serverUrl: String,
        bearerToken: String,
        deviceId: String,
        sessionId: String,
        clientSequence: Long,
        reason: String,
    ): LiveWorkoutHttpResponse {
        val encodedReason = URLEncoder.encode(reason, Charsets.UTF_8.name())
        val endpoint = URL("${serverUrl.trimEnd('/')}/v1/live-workout?reason=$encodedReason")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "DELETE"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            useCaches = false
            setRequestProperty("Authorization", "Bearer $bearerToken")
            setRequestProperty("X-ToastLift-Device-Id", deviceId)
            setRequestProperty("X-ToastLift-Session-Id", sessionId)
            setRequestProperty("X-ToastLift-Client-Sequence", clientSequence.toString())
        }
        return readResponse(conn)
    }

    private fun readResponse(conn: HttpURLConnection): LiveWorkoutHttpResponse {
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return LiveWorkoutHttpResponse(code, body)
        } finally {
            conn.disconnect()
        }
    }
}

/**
 * Coordinates ephemeral live-workout synchronization, authenticated connectivity health,
 * debounced full-state updates, exponential backoff (capped at 60s), and resurrection-safe
 * abandon/finish cleanup for Zstore and debug builds. Play release builds remain offline.
 */
internal class LiveWorkoutSyncClient(
    private val credentials: HostSyncCredentialsStore,
    private val resolveLocationName: (Long) -> String? = { null },
    private val resolveLoadUnit: () -> String = { "imperial" },
    private val transport: LiveWorkoutTransport = HttpUrlConnectionLiveWorkoutTransport(),
    private val enabled: Boolean = HostSyncAvailability.isEnabledForBuildType(),
    private val debounceMs: Long = DEFAULT_DEBOUNCE_MS,
    private val initialRetryDelayMs: Long = DEFAULT_INITIAL_RETRY_MS,
    private val maxRetryDelayMs: Long = DEFAULT_MAX_RETRY_MS,
    private val heartbeatIntervalMs: Long = DEFAULT_HEARTBEAT_MS,
    private val nowUtc: () -> String = { Instant.now().toString() },
    private val scheduler: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor { runnable ->
        Thread(runnable, "toastlift-live-sync").apply { isDaemon = true }
    },
) {
    private val stateLock = Any()

    @Volatile
    private var currentSession: ActiveSession? = null

    private var lastSyncedSessionId: String? = null
    private var lastSyncedPayloadHash: String? = null
    private var dirty: Boolean = false
    private var consecutiveFailures: Int = 0
    private var pendingUploadTask: ScheduledFuture<*>? = null
    private var retryTask: ScheduledFuture<*>? = null
    private var heartbeatTask: ScheduledFuture<*>? = null
    private var networkCallbackRegistered: Boolean = false

    private val _uiState = MutableStateFlow(
        LiveSyncUiState(
            enabled = enabled,
            status = if (enabled && credentials.isConfigured()) {
                LiveSyncConnectionStatus.CHECKING
            } else {
                LiveSyncConnectionStatus.UNCONFIGURED
            },
        ),
    )
    val uiState: StateFlow<LiveSyncUiState> = _uiState.asStateFlow()

    fun isEnabled(): Boolean = enabled

    fun startNetworkMonitoring(context: Context) {
        if (!enabled) return
        synchronized(stateLock) {
            if (networkCallbackRegistered) return
            networkCallbackRegistered = true
        }
        runCatching {
            val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(
                request,
                object : ConnectivityManager.NetworkCallback() {
                    override fun onAvailable(network: Network) {
                        onConnectivityChanged(available = true)
                    }

                    override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                        if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ||
                            networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                        ) {
                            onConnectivityChanged(available = true)
                        }
                    }

                    override fun onLost(network: Network) {
                        onConnectivityChanged(available = false)
                    }
                },
            )
        }
    }

    internal fun onConnectivityChanged(available: Boolean) {
        if (!enabled || !credentials.isConfigured()) return
        val hasWork = synchronized(stateLock) {
            currentSession != null || credentials.pendingLiveDelete() != null
        }
        if (!hasWork) return
        if (!available) {
            synchronized(stateLock) {
                if (currentSession != null) {
                    _uiState.value = _uiState.value.copy(
                        status = LiveSyncConnectionStatus.DISCONNECTED,
                        lastErrorMessage = "No internet or Tailscale VPN connection.",
                    )
                }
            }
            return
        }
        // Network or VPN came up: reset backoff and immediately sync/verify!
        synchronized(stateLock) {
            consecutiveFailures = 0
            cancelRetryLocked()
        }
        scheduler.execute { runCatching { syncOrPingNow(forceUpload = false) } }
    }

    fun refreshConfigurationState() {
        if (!enabled) {
            _uiState.value = LiveSyncUiState(enabled = false, status = LiveSyncConnectionStatus.UNCONFIGURED)
            return
        }
        if (!credentials.isConfigured()) {
            synchronized(stateLock) {
                cancelAllTimersLocked()
                consecutiveFailures = 0
                dirty = false
            }
            _uiState.value = LiveSyncUiState(
                enabled = true,
                status = LiveSyncConnectionStatus.UNCONFIGURED,
            )
            return
        }
        val active = synchronized(stateLock) { currentSession }
        if (active != null) {
            onAppForegrounded(active)
        } else {
            _uiState.value = _uiState.value.copy(
                enabled = true,
                status = LiveSyncConnectionStatus.CHECKING,
                lastErrorMessage = null,
            )
        }
    }

    fun onAppForegrounded(activeSession: ActiveSession?) {
        if (!enabled) return
        if (!credentials.isConfigured()) {
            _uiState.value = LiveSyncUiState(enabled = true, status = LiveSyncConnectionStatus.UNCONFIGURED)
            return
        }
        synchronized(stateLock) {
            if (activeSession != null) {
                currentSession = activeSession
                if (lastSyncedSessionId != activeSession.startedAtUtc) {
                    dirty = true
                }
            }
            consecutiveFailures = 0
            cancelRetryLocked()
        }
        val shouldRun = synchronized(stateLock) {
            currentSession != null || credentials.pendingLiveDelete() != null
        }
        if (shouldRun) {
            if (_uiState.value.status == LiveSyncConnectionStatus.UNCONFIGURED) {
                _uiState.value = _uiState.value.copy(status = LiveSyncConnectionStatus.CHECKING)
            }
            scheduler.execute { runCatching { syncOrPingNow(forceUpload = false) } }
        }
    }

    /**
     * Records a live workout creation, resume, pause, set log/edit/delete, or exercise change.
     * New sessions or explicit immediate actions sync right away; rapid edits debounce cleanly.
     */
    fun onSessionUpdated(session: ActiveSession, immediate: Boolean = false) {
        if (!enabled) return
        if (!credentials.isConfigured()) {
            synchronized(stateLock) { currentSession = session }
            _uiState.value = LiveSyncUiState(enabled = true, status = LiveSyncConnectionStatus.UNCONFIGURED)
            return
        }
        val shouldSyncImmediately = synchronized(stateLock) {
            val prevSession = currentSession
            val prevId = lastSyncedSessionId
            currentSession = session
            credentials.clearPendingLiveDelete()
            dirty = true
            immediate ||
                prevId != session.startedAtUtc ||
                prevSession == null ||
                prevSession.isPaused != session.isPaused ||
                prevSession.exercises.map { it.exerciseId } != session.exercises.map { it.exerciseId } ||
                prevSession.exercises.sumOf { it.sets.size } != session.exercises.sumOf { it.sets.size } ||
                prevSession.exercises.sumOf { ex -> ex.sets.count { it.completed } } !=
                    session.exercises.sumOf { ex -> ex.sets.count { it.completed } }
        }
        _uiState.value = _uiState.value.copy(
            enabled = true,
            status = if (_uiState.value.status == LiveSyncConnectionStatus.UNCONFIGURED) {
                LiveSyncConnectionStatus.CHECKING
            } else {
                _uiState.value.status
            },
            pendingChanges = true,
        )
        val delay = if (shouldSyncImmediately) 0L else debounceMs
        scheduleUpload(delay)
    }

    fun onWorkoutAbandoned(session: ActiveSession) {
        if (!enabled) return
        val seq = credentials.nextLiveClientSequence()
        synchronized(stateLock) {
            currentSession = null
            lastSyncedSessionId = null
            lastSyncedPayloadHash = null
            dirty = false
            consecutiveFailures = 0
            cancelAllTimersLocked()
        }
        if (!credentials.isConfigured()) return
        credentials.markPendingLiveDelete(
            sessionId = session.startedAtUtc,
            clientSequence = seq,
            reason = "abandoned",
        )
        scheduler.execute { runCatching { drainPendingDeleteNow() } }
    }

    fun onWorkoutFinished(session: ActiveSession) {
        if (!enabled) return
        val seq = credentials.nextLiveClientSequence()
        synchronized(stateLock) {
            currentSession = null
            lastSyncedSessionId = null
            lastSyncedPayloadHash = null
            dirty = false
            consecutiveFailures = 0
            cancelAllTimersLocked()
        }
        if (!credentials.isConfigured()) return
        // Permanent snapshot upload atomically tombstones the live workout on the backend;
        // also send best-effort immediate DELETE so live state clears even before full backup completes.
        credentials.markPendingLiveDelete(
            sessionId = session.startedAtUtc,
            clientSequence = seq,
            reason = "finished",
        )
        scheduler.execute { runCatching { drainPendingDeleteNow() } }
    }

    fun onLocalDataDeleted() {
        if (!enabled) return
        val prevSession = synchronized(stateLock) {
            val s = currentSession
            currentSession = null
            lastSyncedSessionId = null
            lastSyncedPayloadHash = null
            dirty = false
            consecutiveFailures = 0
            cancelAllTimersLocked()
            s
        }
        if (credentials.isConfigured() && prevSession != null) {
            val seq = credentials.nextLiveClientSequence()
            credentials.markPendingLiveDelete(prevSession.startedAtUtc, seq, "cleared")
            scheduler.execute { runCatching { drainPendingDeleteNow() } }
        } else {
            credentials.clearPendingLiveDelete()
        }
    }

    /** Manual "Sync now" / "Retry now" — bypasses debounce and exponential backoff. */
    fun forceSyncNow(activeSession: ActiveSession? = currentSession) {
        if (!enabled) return
        if (!credentials.isConfigured()) {
            _uiState.value = LiveSyncUiState(enabled = true, status = LiveSyncConnectionStatus.UNCONFIGURED)
            return
        }
        synchronized(stateLock) {
            if (activeSession != null) {
                currentSession = activeSession
                dirty = true
            }
            consecutiveFailures = 0
            cancelRetryLocked()
            pendingUploadTask?.cancel(false)
            pendingUploadTask = null
        }
        _uiState.value = _uiState.value.copy(
            enabled = true,
            status = if (_uiState.value.status == LiveSyncConnectionStatus.UNCONFIGURED) {
                LiveSyncConnectionStatus.CHECKING
            } else {
                _uiState.value.status
            },
            isSyncing = true,
            nextRetryDelaySeconds = null,
        )
        scheduler.execute { runCatching { syncOrPingNow(forceUpload = true) } }
    }

    private fun scheduleUpload(delayMs: Long) {
        synchronized(stateLock) {
            pendingUploadTask?.cancel(false)
            pendingUploadTask = scheduler.schedule(
                { runCatching { syncOrPingNow(forceUpload = false) } },
                delayMs.coerceAtLeast(0L),
                TimeUnit.MILLISECONDS,
            )
        }
    }

    internal fun syncOrPingNow(forceUpload: Boolean): Boolean {
        if (!enabled) return false
        val serverUrl = credentials.readServerUrl()
        val token = credentials.readUploadToken()
        if (serverUrl == null || token == null) {
            _uiState.value = LiveSyncUiState(enabled = true, status = LiveSyncConnectionStatus.UNCONFIGURED)
            return false
        }

        val sessionSnapshot: ActiveSession?
        val needsUpload: Boolean
        synchronized(stateLock) {
            sessionSnapshot = currentSession
            needsUpload = sessionSnapshot != null && (dirty || forceUpload)
        }

        if (sessionSnapshot == null) {
            return drainPendingDeleteNow()
        }

        _uiState.value = _uiState.value.copy(isSyncing = true)

        return if (needsUpload) {
            uploadSessionNow(serverUrl, token, sessionSnapshot)
        } else {
            pingNow(serverUrl, token)
        }
    }

    private fun uploadSessionNow(serverUrl: String, token: String, session: ActiveSession): Boolean {
        val seq = credentials.nextLiveClientSequence()
        val updatedAt = nowUtc()
        val jsonText = serializeLiveWorkoutJson(
            session = session,
            clientSequence = seq,
            updatedAtUtc = updatedAt,
            locationName = resolveLocationName(session.locationModeId),
            loadUnit = resolveLoadUnit(),
        )
        val rawBytes = jsonText.toByteArray(Charsets.UTF_8)
        val payloadHash = HostSnapshotSyncClient.sha256Hex(rawBytes)
        val gzipped = HostSnapshotSyncClient.gzip(rawBytes)
        val deviceId = credentials.deviceId()

        return try {
            val resp = transport.putLiveWorkout(
                serverUrl = serverUrl,
                bearerToken = token,
                deviceId = deviceId,
                clientSequence = seq,
                gzippedBody = gzipped,
            )
            if (resp.httpCode in 200..299) {
                val syncedAt = nowUtc()
                synchronized(stateLock) {
                    lastSyncedSessionId = session.startedAtUtc
                    lastSyncedPayloadHash = payloadHash
                    // Clear dirty only if session hasn't changed while in flight
                    if (currentSession == session) {
                        dirty = false
                    }
                    consecutiveFailures = 0
                    cancelRetryLocked()
                    scheduleHeartbeatLocked()
                }
                _uiState.value = LiveSyncUiState(
                    enabled = true,
                    status = LiveSyncConnectionStatus.CONNECTED,
                    isSyncing = false,
                    lastSyncedAtUtc = syncedAt,
                    lastErrorMessage = null,
                    pendingChanges = synchronized(stateLock) { dirty },
                    nextRetryDelaySeconds = null,
                )
                if (synchronized(stateLock) { dirty && currentSession != null }) {
                    scheduleUpload(debounceMs)
                }
                true
            } else {
                handleFailure(
                    reason = classifyHttpError(resp.httpCode, token),
                    permanent = resp.httpCode == 400 || resp.httpCode == 401 || resp.httpCode == 403,
                )
                false
            }
        } catch (io: IOException) {
            handleFailure(
                reason = "Can't reach sync server — check internet or Tailscale VPN.",
                permanent = false,
            )
            false
        }
    }

    private fun pingNow(serverUrl: String, token: String): Boolean {
        return try {
            val resp = transport.ping(serverUrl, token)
            if (resp.httpCode in 200..299) {
                synchronized(stateLock) {
                    consecutiveFailures = 0
                    cancelRetryLocked()
                    scheduleHeartbeatLocked()
                }
                _uiState.value = _uiState.value.copy(
                    enabled = true,
                    status = LiveSyncConnectionStatus.CONNECTED,
                    isSyncing = false,
                    lastErrorMessage = null,
                    nextRetryDelaySeconds = null,
                )
                true
            } else {
                handleFailure(
                    reason = classifyHttpError(resp.httpCode, token),
                    permanent = resp.httpCode == 401 || resp.httpCode == 403,
                )
                false
            }
        } catch (_: IOException) {
            handleFailure(
                reason = "Can't reach sync server — check internet or Tailscale VPN.",
                permanent = false,
            )
            false
        }
    }

    internal fun drainPendingDeleteNow(): Boolean {
        val pending = credentials.pendingLiveDelete() ?: return true
        val serverUrl = credentials.readServerUrl() ?: return false
        val token = credentials.readUploadToken() ?: return false
        return try {
            val resp = transport.deleteLiveWorkout(
                serverUrl = serverUrl,
                bearerToken = token,
                deviceId = credentials.deviceId(),
                sessionId = pending.sessionId,
                clientSequence = pending.clientSequence,
                reason = pending.reason,
            )
            if (resp.httpCode in 200..299 || resp.httpCode == 404) {
                credentials.clearPendingLiveDelete()
                true
            } else {
                false
            }
        } catch (_: IOException) {
            false
        }
    }

    private fun handleFailure(reason: String, permanent: Boolean) {
        val nextRetrySec: Int? = synchronized(stateLock) {
            cancelHeartbeatLocked()
            if (currentSession == null || permanent) {
                cancelRetryLocked()
                null
            } else {
                consecutiveFailures = (consecutiveFailures + 1).coerceAtMost(10)
                val shift = (consecutiveFailures - 1).coerceAtMost(6)
                val delayMs = (initialRetryDelayMs shl shift).coerceAtMost(maxRetryDelayMs)
                cancelRetryLocked()
                retryTask = scheduler.schedule(
                    { runCatching { syncOrPingNow(forceUpload = false) } },
                    delayMs,
                    TimeUnit.MILLISECONDS,
                )
                (delayMs / 1000L).toInt().coerceAtLeast(1)
            }
        }
        _uiState.value = _uiState.value.copy(
            enabled = true,
            status = LiveSyncConnectionStatus.DISCONNECTED,
            isSyncing = false,
            lastErrorMessage = reason,
            pendingChanges = synchronized(stateLock) { dirty },
            nextRetryDelaySeconds = nextRetrySec,
        )
    }

    private fun scheduleHeartbeatLocked() {
        cancelHeartbeatLocked()
        if (currentSession == null || heartbeatIntervalMs <= 0L) return
        heartbeatTask = scheduler.schedule(
            { runCatching { syncOrPingNow(forceUpload = false) } },
            heartbeatIntervalMs,
            TimeUnit.MILLISECONDS,
        )
    }

    private fun cancelRetryLocked() {
        retryTask?.cancel(false)
        retryTask = null
    }

    private fun cancelHeartbeatLocked() {
        heartbeatTask?.cancel(false)
        heartbeatTask = null
    }

    private fun cancelAllTimersLocked() {
        pendingUploadTask?.cancel(false)
        pendingUploadTask = null
        cancelRetryLocked()
        cancelHeartbeatLocked()
    }

    private fun classifyHttpError(httpCode: Int, token: String): String {
        val raw = when (httpCode) {
            401 -> "Sync token rejected (401). Re-pair in Profile → Private Backup Sync."
            403 -> "Sync token lacks permission (403)."
            400 -> "Sync server couldn't validate the live workout update."
            else -> "Sync server returned HTTP $httpCode — retrying."
        }
        return if (token.isNotBlank()) raw.replace(token, "[redacted]") else raw
    }

    fun shutdown() {
        synchronized(stateLock) { cancelAllTimersLocked() }
        scheduler.shutdownNow()
    }

    internal companion object {
        internal const val DEFAULT_DEBOUNCE_MS = 1_500L
        internal const val DEFAULT_INITIAL_RETRY_MS = 5_000L
        internal const val DEFAULT_MAX_RETRY_MS = 60_000L
        internal const val DEFAULT_HEARTBEAT_MS = 60_000L

        internal fun serializeLiveWorkoutJson(
            session: ActiveSession,
            clientSequence: Long,
            updatedAtUtc: String,
            locationName: String?,
            loadUnit: String,
        ): String {
            val exercisesArray = JSONArray()
            session.exercises.forEachIndexed { index, ex ->
                val setsArray = JSONArray()
                ex.sets.forEach { set ->
                    val wuvObj = JSONObject()
                    set.workUnitValues.forEach { (k, v) ->
                        if (v.isNotBlank()) wuvObj.put(k, v)
                    }
                    val actualReps = set.reps.trim().toIntOrNull()
                    val weightVal = set.weight.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
                    val recWeightVal = set.recommendedWeight.trim().toDoubleOrNull()?.takeIf { it.isFinite() }
                    setsArray.put(
                        JSONObject()
                            .put("set_number", set.setNumber)
                            .put("target_reps", set.targetReps)
                            .put("recommended_reps", set.recommendedReps ?: JSONObject.NULL)
                            .put("recommended_weight_value", recWeightVal ?: JSONObject.NULL)
                            .put("recommended_weight_text", set.recommendedWeight)
                            .put("actual_reps", actualReps ?: JSONObject.NULL)
                            .put("weight_value", weightVal ?: JSONObject.NULL)
                            .put("work_unit_values", wuvObj)
                            .put("is_completed", set.completed)
                            .put("completed_at_utc", set.completedAtUtc ?: JSONObject.NULL)
                            .put("set_rir", set.setRir ?: JSONObject.NULL),
                    )
                }
                exercisesArray.put(
                    JSONObject()
                        .put("sort_order", index)
                        .put("exercise_id", ex.exerciseId)
                        .put("exercise_name", ex.name)
                        .put("body_region", ex.bodyRegion)
                        .put("target_muscle_group", ex.targetMuscleGroup)
                        .put("equipment", ex.equipment)
                        .put("intensity_category", ex.intensityCategory.name)
                        .put("rest_seconds", ex.restSeconds)
                        .put("last_set_reps_in_reserve", ex.lastSetRepsInReserve ?: JSONObject.NULL)
                        .put("notes", ex.notes)
                        .put("sets", setsArray),
                )
            }
            return JSONObject()
                .put("schema_version", 1)
                .put("session_id", session.startedAtUtc)
                .put("client_sequence", clientSequence)
                .put("title", session.title)
                .put("origin_type", session.origin)
                .put("location_mode_id", session.locationModeId)
                .put("location_mode_name", locationName ?: JSONObject.NULL)
                .put("focus_key", session.focusKey ?: JSONObject.NULL)
                .put("intensity_category", session.resolvedIntensityCategory().name)
                .put("load_unit", loadUnit)
                .put("started_at_utc", session.startedAtUtc)
                .put("updated_at_utc", updatedAtUtc)
                .put("is_paused", session.isPaused)
                .put("paused_at_utc", session.pausedAtUtc ?: JSONObject.NULL)
                .put("accumulated_paused_seconds", session.accumulatedPausedSeconds)
                .put("elapsed_duration_seconds", session.elapsedDurationSeconds())
                .put("estimated_minutes", session.estimatedMinutes ?: JSONObject.NULL)
                .put("exercises", exercisesArray)
                .toString()
        }
    }
}
