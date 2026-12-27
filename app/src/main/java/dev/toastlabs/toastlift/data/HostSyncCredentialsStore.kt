package dev.toastlabs.toastlift.data

import android.content.Context
import android.content.SharedPreferences
import dev.toastlabs.toastlift.BuildConfig
import org.json.JSONObject
import java.io.File
import java.util.UUID

internal object HostSyncAvailability {
    fun isEnabledForBuildType(buildType: String = BuildConfig.BUILD_TYPE): Boolean =
        buildType == "zstore" || buildType == "debug"
}

internal data class PendingLiveDelete(
    val sessionId: String,
    val clientSequence: Long,
    val reason: String,
)

internal data class HostSyncStatusSnapshot(
    val configured: Boolean,
    val serverUrl: String?,
    val tokenSuffix: String?,
    val deviceId: String,
    val sourceRevision: Long,
    val pendingEventType: String?,
    val lastSyncedVersion: Long?,
    val lastSyncedAtUtc: String?,
    val lastSyncedSha256: String?,
    val lastAttemptAtUtc: String?,
    val lastError: String?,
)

/**
 * Stores private host backup configuration, bearer token, monotonic per-device revision,
 * and pending-upload state in app-private storage (MODE_PRIVATE SharedPreferences plus an
 * owner-only mirror in noBackupFilesDir) so config survives app updates without leaving
 * the device via Android cloud backup.
 */
internal class HostSyncCredentialsStore internal constructor(
    private val prefs: SharedPreferences,
    private val mirrorFile: File? = null,
) {
    constructor(context: Context) : this(
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        mirrorFile = File(context.applicationContext.noBackupFilesDir, MIRROR_FILE_NAME),
    )

    private val lock = Any()

    fun isConfigured(): Boolean = readServerUrl() != null && readUploadToken() != null

    fun readServerUrl(): String? = synchronized(lock) {
        ensureRestoredFromMirrorLocked()
        prefs.getString(KEY_SERVER_URL, null)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun readUploadToken(): String? = synchronized(lock) {
        ensureRestoredFromMirrorLocked()
        prefs.getString(KEY_UPLOAD_TOKEN, null)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun maskedTokenSuffix(): String? {
        val value = readUploadToken() ?: return null
        return if (value.length <= 4) "••••" else "…${value.takeLast(4)}"
    }

    fun deviceId(): String = synchronized(lock) {
        ensureRestoredFromMirrorLocked()
        val existing = prefs.getString(KEY_DEVICE_ID, null)?.trim()?.takeIf { it.isNotEmpty() }
        if (existing != null) return existing
        val generated = "android-${UUID.randomUUID().toString().replace("-", "").take(12)}"
        prefs.edit().putString(KEY_DEVICE_ID, generated).commit()
        writeMirrorLocked()
        generated
    }

    fun currentSourceRevision(): Long = synchronized(lock) {
        ensureRestoredFromMirrorLocked()
        prefs.getLong(KEY_SOURCE_REVISION, 0L)
    }

    /** Atomically allocates and persists the next monotonically increasing revision for this device. */
    fun nextSourceRevision(): Long = synchronized(lock) {
        ensureRestoredFromMirrorLocked()
        val next = prefs.getLong(KEY_SOURCE_REVISION, 0L) + 1L
        check(prefs.edit().putLong(KEY_SOURCE_REVISION, next).commit())
        writeMirrorLocked()
        next
    }

    fun currentLiveClientSequence(): Long = synchronized(lock) {
        ensureRestoredFromMirrorLocked()
        prefs.getLong(KEY_LIVE_CLIENT_SEQ, 0L)
    }

    /** Atomically allocates and persists the next monotonic live-workout sequence for resurrection protection. */
    fun nextLiveClientSequence(): Long = synchronized(lock) {
        ensureRestoredFromMirrorLocked()
        val next = prefs.getLong(KEY_LIVE_CLIENT_SEQ, 0L) + 1L
        check(prefs.edit().putLong(KEY_LIVE_CLIENT_SEQ, next).commit())
        writeMirrorLocked()
        next
    }

    fun markPendingLiveDelete(sessionId: String, clientSequence: Long, reason: String) = synchronized(lock) {
        check(
            prefs.edit()
                .putString(KEY_PENDING_LIVE_DELETE_SESSION_ID, sessionId)
                .putLong(KEY_PENDING_LIVE_DELETE_SEQ, clientSequence)
                .putString(KEY_PENDING_LIVE_DELETE_REASON, reason)
                .commit(),
        )
    }

    fun pendingLiveDelete(): PendingLiveDelete? = synchronized(lock) {
        val sid = prefs.getString(KEY_PENDING_LIVE_DELETE_SESSION_ID, null)?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null
        val seq = prefs.getLong(KEY_PENDING_LIVE_DELETE_SEQ, 0L)
        val reason = prefs.getString(KEY_PENDING_LIVE_DELETE_REASON, "abandoned")?.trim()?.ifEmpty { "abandoned" } ?: "abandoned"
        PendingLiveDelete(sessionId = sid, clientSequence = seq, reason = reason)
    }

    fun clearPendingLiveDelete() = synchronized(lock) {
        prefs.edit()
            .remove(KEY_PENDING_LIVE_DELETE_SESSION_ID)
            .remove(KEY_PENDING_LIVE_DELETE_SEQ)
            .remove(KEY_PENDING_LIVE_DELETE_REASON)
            .commit()
    }

    fun saveConfig(serverUrl: String, uploadToken: String, customDeviceId: String? = null) {
        val normalizedUrl = normalizeServerUrl(serverUrl)
        val normalizedToken = uploadToken.trim()
        require(normalizedToken.isNotEmpty()) { "Upload bearer token cannot be blank." }
        synchronized(lock) {
            ensureRestoredFromMirrorLocked()
            val resolvedDeviceId = customDeviceId?.trim()?.takeIf { it.isNotEmpty() }
                ?: prefs.getString(KEY_DEVICE_ID, null)?.trim()?.takeIf { it.isNotEmpty() }
                ?: "android-${UUID.randomUUID().toString().replace("-", "").take(12)}"
            check(
                prefs.edit()
                    .putString(KEY_SERVER_URL, normalizedUrl)
                    .putString(KEY_UPLOAD_TOKEN, normalizedToken)
                    .putString(KEY_DEVICE_ID, resolvedDeviceId)
                    .remove(KEY_LAST_ERROR)
                    .commit(),
            )
            writeMirrorLocked()
        }
    }

    fun clearConfig() = synchronized(lock) {
        check(
            prefs.edit()
                .remove(KEY_SERVER_URL)
                .remove(KEY_UPLOAD_TOKEN)
                .remove(KEY_PENDING_EVENT_TYPE)
                .remove(KEY_LAST_ERROR)
                .commit(),
        )
        runCatching { mirrorFile?.delete() }
    }

    fun markPending(eventType: String): Long = synchronized(lock) {
        val nextGen = prefs.getLong(KEY_MUTATION_GEN, 0L) + 1L
        check(
            prefs.edit()
                .putString(KEY_PENDING_EVENT_TYPE, eventType.trim().ifEmpty { "snapshot_upload" })
                .putLong(KEY_MUTATION_GEN, nextGen)
                .commit(),
        )
        nextGen
    }

    fun clearPending() = synchronized(lock) {
        prefs.edit().remove(KEY_PENDING_EVENT_TYPE).commit()
    }

    fun pendingEventType(): String? = synchronized(lock) {
        prefs.getString(KEY_PENDING_EVENT_TYPE, null)?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun hasPendingUpload(): Boolean = pendingEventType() != null

    fun currentMutationGeneration(): Long = synchronized(lock) {
        prefs.getLong(KEY_MUTATION_GEN, 0L)
    }

    fun recordSuccess(
        snapshotVersion: Long,
        syncedAtUtc: String,
        payloadSha256: String,
        capturedMutationGeneration: Long,
    ) = synchronized(lock) {
        val editor = prefs.edit()
            .putLong(KEY_LAST_SYNCED_VERSION, snapshotVersion)
            .putString(KEY_LAST_SYNCED_AT_UTC, syncedAtUtc)
            .putString(KEY_LAST_SYNCED_SHA256, payloadSha256)
            .putString(KEY_LAST_ATTEMPT_AT_UTC, syncedAtUtc)
            .remove(KEY_LAST_ERROR)
        // Only clear pending state if no new mutation arrived while this upload was in flight.
        if (prefs.getLong(KEY_MUTATION_GEN, 0L) == capturedMutationGeneration) {
            editor.remove(KEY_PENDING_EVENT_TYPE)
        }
        check(editor.commit())
    }

    fun recordFailure(attemptAtUtc: String, errorMessage: String, clearPending: Boolean = false) = synchronized(lock) {
        val sanitized = errorMessage.trim().take(240)
        val editor = prefs.edit()
            .putString(KEY_LAST_ATTEMPT_AT_UTC, attemptAtUtc)
            .putString(KEY_LAST_ERROR, sanitized)
        if (clearPending) {
            editor.remove(KEY_PENDING_EVENT_TYPE)
        }
        check(editor.commit())
    }

    fun statusSnapshot(): HostSyncStatusSnapshot = synchronized(lock) {
        ensureRestoredFromMirrorLocked()
        val url = prefs.getString(KEY_SERVER_URL, null)?.trim()?.takeIf { it.isNotEmpty() }
        val token = prefs.getString(KEY_UPLOAD_TOKEN, null)?.trim()?.takeIf { it.isNotEmpty() }
        val devId = prefs.getString(KEY_DEVICE_ID, null)?.trim()?.takeIf { it.isNotEmpty() }
            ?: deviceId()
        val lastVer = if (prefs.contains(KEY_LAST_SYNCED_VERSION)) {
            prefs.getLong(KEY_LAST_SYNCED_VERSION, -1L).takeIf { it > 0L }
        } else {
            null
        }
        HostSyncStatusSnapshot(
            configured = url != null && token != null,
            serverUrl = url,
            tokenSuffix = token?.let { if (it.length <= 4) "••••" else "…${it.takeLast(4)}" },
            deviceId = devId,
            sourceRevision = prefs.getLong(KEY_SOURCE_REVISION, 0L),
            pendingEventType = prefs.getString(KEY_PENDING_EVENT_TYPE, null)?.trim()?.takeIf { it.isNotEmpty() },
            lastSyncedVersion = lastVer,
            lastSyncedAtUtc = prefs.getString(KEY_LAST_SYNCED_AT_UTC, null),
            lastSyncedSha256 = prefs.getString(KEY_LAST_SYNCED_SHA256, null),
            lastAttemptAtUtc = prefs.getString(KEY_LAST_ATTEMPT_AT_UTC, null),
            lastError = prefs.getString(KEY_LAST_ERROR, null),
        )
    }

    private fun ensureRestoredFromMirrorLocked() {
        val hasUrl = !prefs.getString(KEY_SERVER_URL, null).isNullOrBlank()
        val hasToken = !prefs.getString(KEY_UPLOAD_TOKEN, null).isNullOrBlank()
        if (hasUrl && hasToken) return
        val file = mirrorFile ?: return
        if (!file.isFile) return
        runCatching {
            val doc = JSONObject(file.readText(Charsets.UTF_8))
            val url = doc.optString("server_url").trim().takeIf { it.isNotEmpty() }
            val token = doc.optString("upload_token").trim().takeIf { it.isNotEmpty() }
            val devId = doc.optString("device_id").trim().takeIf { it.isNotEmpty() }
            val rev = doc.optLong("source_revision", 0L)
            val liveSeq = doc.optLong("live_client_sequence", 0L)
            val editor = prefs.edit()
            if (url != null) editor.putString(KEY_SERVER_URL, url)
            if (token != null) editor.putString(KEY_UPLOAD_TOKEN, token)
            if (devId != null) editor.putString(KEY_DEVICE_ID, devId)
            if (rev > prefs.getLong(KEY_SOURCE_REVISION, 0L)) editor.putLong(KEY_SOURCE_REVISION, rev)
            if (liveSeq > prefs.getLong(KEY_LIVE_CLIENT_SEQ, 0L)) editor.putLong(KEY_LIVE_CLIENT_SEQ, liveSeq)
            editor.commit()
        }
    }

    private fun writeMirrorLocked() {
        val file = mirrorFile ?: return
        val url = prefs.getString(KEY_SERVER_URL, null)?.trim().orEmpty()
        val token = prefs.getString(KEY_UPLOAD_TOKEN, null)?.trim().orEmpty()
        if (url.isEmpty() || token.isEmpty()) return
        runCatching {
            val payload = JSONObject()
                .put("server_url", url)
                .put("upload_token", token)
                .put("device_id", prefs.getString(KEY_DEVICE_ID, "").orEmpty())
                .put("source_revision", prefs.getLong(KEY_SOURCE_REVISION, 0L))
                .put("live_client_sequence", prefs.getLong(KEY_LIVE_CLIENT_SEQ, 0L))
                .toString()
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "$MIRROR_FILE_NAME.tmp")
            temp.writeText(payload, Charsets.UTF_8)
            restrictOwnerOnly(temp)
            if (!temp.renameTo(file)) {
                file.writeText(payload, Charsets.UTF_8)
                restrictOwnerOnly(file)
                temp.delete()
            } else {
                restrictOwnerOnly(file)
            }
        }
    }

    private fun restrictOwnerOnly(file: File) {
        file.setReadable(false, false)
        file.setReadable(true, true)
        file.setWritable(false, false)
        file.setWritable(true, true)
    }

    internal companion object {
        internal const val PREFS_NAME = "host_snapshot_sync"
        private const val MIRROR_FILE_NAME = "host_snapshot_sync.v1.json"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_UPLOAD_TOKEN = "upload_token"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_SOURCE_REVISION = "source_revision"
        private const val KEY_PENDING_EVENT_TYPE = "pending_event_type"
        private const val KEY_MUTATION_GEN = "mutation_generation"
        private const val KEY_LAST_SYNCED_VERSION = "last_synced_version"
        private const val KEY_LAST_SYNCED_AT_UTC = "last_synced_at_utc"
        private const val KEY_LAST_SYNCED_SHA256 = "last_synced_sha256"
        private const val KEY_LAST_ATTEMPT_AT_UTC = "last_attempt_at_utc"
        private const val KEY_LAST_ERROR = "last_error"
        private const val KEY_LIVE_CLIENT_SEQ = "live_client_sequence"
        private const val KEY_PENDING_LIVE_DELETE_SESSION_ID = "pending_live_delete_session_id"
        private const val KEY_PENDING_LIVE_DELETE_SEQ = "pending_live_delete_sequence"
        private const val KEY_PENDING_LIVE_DELETE_REASON = "pending_live_delete_reason"

        internal fun normalizeServerUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            require(trimmed.startsWith("https://") || trimmed.startsWith("http://")) {
                "Sync host URL must start with https:// or http://"
            }
            require(trimmed.length > "http://".length) {
                "Sync host URL is incomplete."
            }
            return trimmed
        }
    }
}
