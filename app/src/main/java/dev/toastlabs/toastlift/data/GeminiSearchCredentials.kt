package dev.toastlabs.toastlift.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Stores the device-local Gemini API key in app-private storage (MODE_PRIVATE SharedPreferences
 * plus a redundant app-private mirror in noBackupFilesDir) without depending on AndroidKeyStore
 * availability across app or OS updates.
 *
 * Existing installs that previously stored AndroidKeyStore-backed AES-GCM ciphertext are
 * transparently migrated on first successful read.
 */
internal class GeminiSearchCredentials internal constructor(
    private val prefs: SharedPreferences,
    private val mirrorFile: File? = null,
    private val legacyDecrypt: (ivBase64: String, ciphertextBase64: String) -> String? = ::decryptLegacyKeystore,
    private val legacyDeleteKey: () -> Unit = ::deleteLegacyKeystoreEntry,
) {
    constructor(context: Context) : this(
        prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        mirrorFile = File(context.applicationContext.noBackupFilesDir, MIRROR_FILE_NAME),
    )

    fun read(): String? {
        prefs.getString(KEY_API_KEY, null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.let { key ->
                ensureMirror(key)
                return key
            }

        readMirror()?.let { key ->
            prefs.edit()
                .putString(KEY_API_KEY, key)
                .remove(LEGACY_KEY_IV)
                .remove(LEGACY_KEY_CIPHERTEXT)
                .commit()
            return key
        }

        val legacyIv = prefs.getString(LEGACY_KEY_IV, null)
        val legacyCiphertext = prefs.getString(LEGACY_KEY_CIPHERTEXT, null)
        if (!legacyIv.isNullOrBlank() && !legacyCiphertext.isNullOrBlank()) {
            val migrated = runCatching { legacyDecrypt(legacyIv, legacyCiphertext) }
                .getOrNull()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            if (migrated != null) {
                persistDurable(migrated)
                return migrated
            }
        }
        return null
    }

    fun isSaved(): Boolean = !read().isNullOrBlank()

    fun maskedSuffix(): String? {
        val value = read()?.trim().orEmpty()
        if (value.isEmpty()) return null
        return if (value.length <= 4) "••••" else "…${value.takeLast(4)}"
    }

    fun save(value: String) {
        val trimmed = value.trim()
        require(trimmed.isNotBlank())
        persistDurable(trimmed)
    }

    fun clear() {
        check(prefs.edit().clear().commit())
        runCatching { mirrorFile?.delete() }
        runCatching { legacyDeleteKey() }
    }

    private fun persistDurable(trimmed: String) {
        check(
            prefs.edit()
                .putString(KEY_API_KEY, trimmed)
                .remove(LEGACY_KEY_IV)
                .remove(LEGACY_KEY_CIPHERTEXT)
                .commit(),
        )
        ensureMirror(trimmed)
        runCatching { legacyDeleteKey() }
    }

    private fun readMirror(): String? = runCatching {
        val file = mirrorFile ?: return null
        if (!file.isFile) return null
        file.readText(Charsets.UTF_8).trim().takeIf { it.isNotEmpty() }
    }.getOrNull()

    private fun ensureMirror(value: String) {
        val file = mirrorFile ?: return
        runCatching {
            val current = if (file.isFile) file.readText(Charsets.UTF_8).trim() else null
            if (current == value) return
            file.parentFile?.mkdirs()
            val temp = File(file.parentFile, "$MIRROR_FILE_NAME.tmp")
            temp.writeText(value, Charsets.UTF_8)
            restrictOwnerOnly(temp)
            if (!temp.renameTo(file)) {
                file.writeText(value, Charsets.UTF_8)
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
        internal const val PREFS_NAME = "gemini_search"
        internal const val KEY_API_KEY = "api_key_v2"
        internal const val LEGACY_KEY_IV = "iv"
        internal const val LEGACY_KEY_CIPHERTEXT = "ciphertext"
        internal const val LEGACY_KEYSTORE_ALIAS = "toastlift.gemini.search.v1"
        private const val MIRROR_FILE_NAME = "gemini_api_key.v2"

        private fun decryptLegacyKeystore(ivBase64: String, ciphertextBase64: String): String? {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val key = store.getKey(LEGACY_KEYSTORE_ALIAS, null) as? SecretKey ?: return null
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
            val encrypted = Base64.decode(ciphertextBase64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            return String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }

        private fun deleteLegacyKeystoreEntry() {
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (store.containsAlias(LEGACY_KEYSTORE_ALIAS)) {
                store.deleteEntry(LEGACY_KEYSTORE_ALIAS)
            }
        }
    }
}
