package dev.toastlabs.toastlift.data

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.os.Process
import android.util.Base64
import dev.toastlabs.toastlift.BuildConfig
import dev.toastlabs.toastlift.ToastLiftApplication
import java.nio.charset.StandardCharsets

/**
 * Zero-battery, on-demand native ADB template API exposed only on debug and zstore builds.
 *
 * Uses Android Binder IPC via `adb shell content call`:
 * - No background services, no open sockets, no polling, and zero idle battery cost.
 * - Rejects all callers except adb shell (UID 2000), root (UID 0), or the app itself.
 */
class TemplateApiProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        if (!TemplateApiPolicy.isBuildTypeAllowed(BuildConfig.BUILD_TYPE)) {
            throw SecurityException("Template API is disabled on ${BuildConfig.BUILD_TYPE} builds.")
        }
        val callingUid = Binder.getCallingUid()
        if (!TemplateApiPolicy.isCallerUidAllowed(callingUid, Process.myUid())) {
            throw SecurityException("Template API is restricted to adb shell (caller UID=$callingUid).")
        }

        val appContext = context?.applicationContext
            ?: throw IllegalStateException("Application context unavailable.")

        val payloadJson = decodePayload(arg, extras)
        val token = Binder.clearCallingIdentity()
        return try {
            val container = (appContext as? ToastLiftApplication)?.container
                ?: AppContainer(appContext)
            val response = TemplateApiService(container).dispatch(method, payloadJson)
            val jsonText = response.toString()
            val jsonB64 = Base64.encodeToString(jsonText.toByteArray(StandardCharsets.UTF_8), Base64.NO_WRAP)
            Bundle().apply {
                putBoolean("ok", response.optBoolean("ok", false))
                putString("json", jsonText)
                putString("json_b64", jsonB64)
                if (!response.optBoolean("ok", false)) {
                    putString("error", response.optString("error"))
                }
            }
        } finally {
            Binder.restoreCallingIdentity(token)
        }
    }

    private fun decodePayload(arg: String?, extras: Bundle?): String? {
        val b64 = extras?.getString("payload_b64")?.trim()
        if (!b64.isNullOrEmpty()) {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            return String(bytes, StandardCharsets.UTF_8)
        }
        val rawExtra = extras?.getString("payload")
        if (!rawExtra.isNullOrBlank()) return rawExtra
        return arg
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = throw UnsupportedOperationException("Use content call() instead of query().")

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? =
        throw UnsupportedOperationException("Use content call() instead of insert().")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Use content call() instead of delete().")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = throw UnsupportedOperationException("Use content call() instead of update().")
}
