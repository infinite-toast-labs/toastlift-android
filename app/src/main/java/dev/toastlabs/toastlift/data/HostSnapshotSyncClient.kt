package dev.toastlabs.toastlift.data

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.Instant
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.zip.GZIPOutputStream

internal data class SnapshotUploadRequest(
    val serverUrl: String,
    val bearerToken: String,
    val deviceId: String,
    val sourceRevision: Long,
    val eventType: String,
    val gzippedBody: ByteArray,
)

internal data class SnapshotUploadResponse(
    val httpCode: Int,
    val body: String,
)

internal interface SnapshotUploadTransport {
    @Throws(IOException::class)
    fun putSnapshot(request: SnapshotUploadRequest): SnapshotUploadResponse
}

internal interface HostSyncRetryScheduler {
    fun scheduleRetry()
    fun cancelRetry()
}

internal class HttpUrlConnectionSnapshotTransport(
    private val connectTimeoutMs: Int = 10_000,
    private val readTimeoutMs: Int = 20_000,
) : SnapshotUploadTransport {
    override fun putSnapshot(request: SnapshotUploadRequest): SnapshotUploadResponse {
        val endpoint = URL("${request.serverUrl.trimEnd('/')}/v1/snapshot")
        val conn = (endpoint.openConnection() as HttpURLConnection).apply {
            requestMethod = "PUT"
            connectTimeout = connectTimeoutMs
            readTimeout = readTimeoutMs
            doOutput = true
            useCaches = false
            setRequestProperty("Authorization", "Bearer ${request.bearerToken}")
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Content-Encoding", "gzip")
            setRequestProperty("X-ToastLift-Device-Id", request.deviceId)
            setRequestProperty("X-ToastLift-Source-Revision", request.sourceRevision.toString())
            setRequestProperty("X-ToastLift-Event-Type", request.eventType)
            setFixedLengthStreamingMode(request.gzippedBody.size)
        }
        try {
            conn.outputStream.use { out ->
                out.write(request.gzippedBody)
                out.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            return SnapshotUploadResponse(code, body)
        } finally {
            conn.disconnect()
        }
    }
}

internal class JobSchedulerHostSyncRetryScheduler(
    private val context: Context,
) : HostSyncRetryScheduler {
    override fun scheduleRetry() {
        if (!HostSyncAvailability.isEnabledForBuildType()) return
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        val component = ComponentName(context, HostSyncRetryJobService::class.java)
        val info = JobInfo.Builder(JOB_ID, component)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setBackoffCriteria(INITIAL_BACKOFF_MS, JobInfo.BACKOFF_POLICY_EXPONENTIAL)
            .setPersisted(false)
            .build()
        scheduler.schedule(info)
    }

    override fun cancelRetry() {
        val scheduler = context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
        scheduler.cancel(JOB_ID)
    }

    internal companion object {
        internal const val JOB_ID = 7401
        private const val INITIAL_BACKOFF_MS = 30_000L
    }
}

internal sealed class HostSyncOutcome(val shouldRetry: Boolean) {
    data object Disabled : HostSyncOutcome(shouldRetry = false)
    data object NotConfigured : HostSyncOutcome(shouldRetry = false)
    data object NothingPending : HostSyncOutcome(shouldRetry = false)
    data object SkippedNoProfile : HostSyncOutcome(shouldRetry = false)
    data class Uploaded(
        val snapshotVersion: Long,
        val disposition: String,
        val isLatest: Boolean,
        val latestSnapshotVersion: Long?,
        val payloadSha256: String,
    ) : HostSyncOutcome(shouldRetry = false)

    data class RetryableFailure(val reason: String) : HostSyncOutcome(shouldRetry = true)
    data class PermanentFailure(val httpCode: Int, val reason: String) : HostSyncOutcome(shouldRetry = false)
}

/**
 * Coordinates in-memory JSON export, gzip compression, authenticated PUT /v1/snapshot uploads,
 * and network-constrained offline retries for private Zstore/debug builds.
 */
internal class HostSnapshotSyncClient(
    internal val credentials: HostSyncCredentialsStore,
    private val exportPayload: () -> PersonalDataExportPayload,
    private val hasProfile: () -> Boolean,
    private val transport: SnapshotUploadTransport = HttpUrlConnectionSnapshotTransport(),
    private val retryScheduler: HostSyncRetryScheduler,
    private val enabled: Boolean = HostSyncAvailability.isEnabledForBuildType(),
    private val nowUtc: () -> String = { Instant.now().toString() },
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "toastlift-host-sync").apply { isDaemon = true }
    },
) {
    private val uploadLock = Any()

    fun isEnabled(): Boolean = enabled

    fun statusSnapshot(): HostSyncStatusSnapshot = credentials.statusSnapshot()

    fun saveConfig(serverUrl: String, uploadToken: String, customDeviceId: String? = null) {
        credentials.saveConfig(serverUrl, uploadToken, customDeviceId)
    }

    fun clearConfig() {
        credentials.clearConfig()
        retryScheduler.cancelRetry()
    }

    fun cancelPendingOnLocalDelete() {
        credentials.clearPending()
        retryScheduler.cancelRetry()
    }

    /**
     * Marks a durable pending upload and launches an immediate background attempt.
     * If offline or the host is unreachable, schedules a network-constrained retry job.
     */
    fun enqueueUpload(eventType: String) {
        if (!enabled || !credentials.isConfigured()) return
        credentials.markPending(eventType)
        executor.execute {
            runCatching { drainPendingNow() }
        }
    }

    /** Drains any previously queued offline upload on app open or network reconnect. */
    fun enqueuePendingDrainIfNeeded() {
        if (!enabled || !credentials.isConfigured() || !credentials.hasPendingUpload()) return
        executor.execute {
            runCatching { drainPendingNow() }
        }
    }

    /** Synchronously uploads the current full personal-data snapshot right now. */
    fun syncNow(eventType: String = "manual_sync"): HostSyncOutcome {
        if (!enabled) return HostSyncOutcome.Disabled
        if (!credentials.isConfigured()) return HostSyncOutcome.NotConfigured
        credentials.markPending(eventType)
        return drainPendingNow()
    }

    /** Synchronously drains the pending upload (if any), looping once if a mid-flight edit arrived. */
    fun drainPendingNow(): HostSyncOutcome = synchronized(uploadLock) {
        if (!enabled) return HostSyncOutcome.Disabled
        val serverUrl = credentials.readServerUrl()
        val token = credentials.readUploadToken()
        if (serverUrl == null || token == null) return HostSyncOutcome.NotConfigured

        var lastOutcome: HostSyncOutcome = HostSyncOutcome.NothingPending
        var attempts = 0
        while (attempts < 3) {
            val eventType = credentials.pendingEventType() ?: break
            attempts++
            if (!hasProfile()) {
                credentials.clearPending()
                retryScheduler.cancelRetry()
                return HostSyncOutcome.SkippedNoProfile
            }

            val capturedGen = credentials.currentMutationGeneration()
            val payload = try {
                exportPayload()
            } catch (error: Exception) {
                val msg = "Export failed: ${error.message ?: error.javaClass.simpleName}"
                credentials.recordFailure(nowUtc(), msg)
                retryScheduler.scheduleRetry()
                return HostSyncOutcome.RetryableFailure(msg)
            }

            val rawBytes = payload.contents.toByteArray(Charsets.UTF_8)
            val payloadSha256 = sha256Hex(rawBytes)
            val gzipped = gzip(rawBytes)
            val revision = credentials.nextSourceRevision()
            val deviceId = credentials.deviceId()

            val response = try {
                transport.putSnapshot(
                    SnapshotUploadRequest(
                        serverUrl = serverUrl,
                        bearerToken = token,
                        deviceId = deviceId,
                        sourceRevision = revision,
                        eventType = eventType,
                        gzippedBody = gzipped,
                    ),
                )
            } catch (io: IOException) {
                val msg = sanitizeError("Offline or host unreachable (${io.javaClass.simpleName})", token)
                credentials.recordFailure(nowUtc(), msg)
                retryScheduler.scheduleRetry()
                return HostSyncOutcome.RetryableFailure(msg)
            } catch (error: Exception) {
                val msg = sanitizeError("Upload error (${error.javaClass.simpleName})", token)
                credentials.recordFailure(nowUtc(), msg)
                retryScheduler.scheduleRetry()
                return HostSyncOutcome.RetryableFailure(msg)
            }

            if (response.httpCode in 200..299) {
                val parsed = runCatching { JSONObject(response.body) }.getOrNull()
                val version = parsed?.optLong("snapshot_version", 0L)?.takeIf { it > 0L } ?: revision
                val disposition = parsed?.optString("disposition").orEmpty().ifBlank { "uploaded" }
                val isLatest = parsed?.optBoolean("is_latest", true) ?: true
                val latestVer = parsed?.optLong("latest_snapshot_version", -1L)?.takeIf { it > 0L }
                credentials.recordSuccess(
                    snapshotVersion = version,
                    syncedAtUtc = nowUtc(),
                    payloadSha256 = payloadSha256,
                    capturedMutationGeneration = capturedGen,
                )
                lastOutcome = HostSyncOutcome.Uploaded(
                    snapshotVersion = version,
                    disposition = disposition,
                    isLatest = isLatest,
                    latestSnapshotVersion = latestVer,
                    payloadSha256 = payloadSha256,
                )
                if (!credentials.hasPendingUpload()) {
                    retryScheduler.cancelRetry()
                    return lastOutcome
                }
                // Otherwise another edit happened mid-flight; loop and upload the freshest state.
            } else if (response.httpCode == 400 || response.httpCode == 401 || response.httpCode == 403) {
                val serverMsg = runCatching { JSONObject(response.body).optString("message") }
                    .getOrNull()
                    ?.takeIf { it.isNotBlank() }
                val msg = sanitizeError(
                    when (response.httpCode) {
                        401 -> "Upload token rejected (401). Check your sync token."
                        403 -> "Token lacks upload permission (403)."
                        else -> serverMsg ?: "Host rejected backup (HTTP ${response.httpCode})."
                    },
                    token,
                )
                credentials.recordFailure(nowUtc(), msg, clearPending = true)
                retryScheduler.cancelRetry()
                return HostSyncOutcome.PermanentFailure(response.httpCode, msg)
            } else {
                val msg = sanitizeError("Host returned HTTP ${response.httpCode}; will retry.", token)
                credentials.recordFailure(nowUtc(), msg)
                retryScheduler.scheduleRetry()
                return HostSyncOutcome.RetryableFailure(msg)
            }
        }
        return lastOutcome
    }

    internal companion object {
        internal fun gzip(bytes: ByteArray): ByteArray {
            val out = ByteArrayOutputStream()
            GZIPOutputStream(out).use { gz -> gz.write(bytes) }
            return out.toByteArray()
        }

        internal fun sha256Hex(bytes: ByteArray): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            val sb = StringBuilder(digest.size * 2)
            for (b in digest) {
                sb.append(String.format("%02x", b))
            }
            return sb.toString()
        }

        private fun sanitizeError(message: String, token: String): String =
            if (token.isNotBlank()) message.replace(token, "[redacted]") else message
    }
}
