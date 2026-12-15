package dev.toastlabs.toastlift.data

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class GeminiSearchCredentialsTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun saveAndRead_persistsAcrossInstancesWithoutAndroidKeyStore() {
        val prefs = InMemorySharedPreferences()
        val mirror = File(tempFolder.root, "gemini_api_key.v2")
        var legacyDecryptCalled = false

        val writer = GeminiSearchCredentials(
            prefs = prefs,
            mirrorFile = mirror,
            legacyDecrypt = { _, _ ->
                legacyDecryptCalled = true
                null
            },
            legacyDeleteKey = {},
        )
        writer.save("  AIzaSyTestKey1234  ")

        val reader = GeminiSearchCredentials(
            prefs = prefs,
            mirrorFile = mirror,
            legacyDecrypt = { _, _ ->
                legacyDecryptCalled = true
                error("AndroidKeyStore must not be required after durable save")
            },
            legacyDeleteKey = {},
        )

        assertEquals("AIzaSyTestKey1234", reader.read())
        assertTrue(reader.isSaved())
        assertEquals("…1234", reader.maskedSuffix())
        assertFalse(legacyDecryptCalled)
        assertEquals("AIzaSyTestKey1234", mirror.readText())
    }

    @Test
    fun read_recoversFromMirrorFileWhenPrefsEntryMissing() {
        val prefs = InMemorySharedPreferences()
        val mirror = File(tempFolder.root, "gemini_api_key.v2").apply {
            writeText("AIzaSyMirrorRecovered9999")
        }

        val credentials = GeminiSearchCredentials(
            prefs = prefs,
            mirrorFile = mirror,
            legacyDecrypt = { _, _ -> null },
            legacyDeleteKey = {},
        )

        assertEquals("AIzaSyMirrorRecovered9999", credentials.read())
        assertEquals(
            "AIzaSyMirrorRecovered9999",
            prefs.getString(GeminiSearchCredentials.KEY_API_KEY, null),
        )
    }

    @Test
    fun read_migratesLegacyKeystoreEntryAndRemovesLegacyFields() {
        val prefs = InMemorySharedPreferences().apply {
            edit()
                .putString(GeminiSearchCredentials.LEGACY_KEY_IV, "ZmFrZS1pdg==")
                .putString(GeminiSearchCredentials.LEGACY_KEY_CIPHERTEXT, "ZmFrZS1jaXBoZXI=")
                .commit()
        }
        val mirror = File(tempFolder.root, "gemini_api_key.v2")
        var deletedLegacyKey = false

        val credentials = GeminiSearchCredentials(
            prefs = prefs,
            mirrorFile = mirror,
            legacyDecrypt = { iv, ciphertext ->
                assertEquals("ZmFrZS1pdg==", iv)
                assertEquals("ZmFrZS1jaXBoZXI=", ciphertext)
                "AIzaSyMigrated5678"
            },
            legacyDeleteKey = { deletedLegacyKey = true },
        )

        assertEquals("AIzaSyMigrated5678", credentials.read())
        assertTrue(deletedLegacyKey)
        assertNull(prefs.getString(GeminiSearchCredentials.LEGACY_KEY_IV, null))
        assertNull(prefs.getString(GeminiSearchCredentials.LEGACY_KEY_CIPHERTEXT, null))
        assertEquals("AIzaSyMigrated5678", prefs.getString(GeminiSearchCredentials.KEY_API_KEY, null))
        assertEquals("AIzaSyMigrated5678", mirror.readText())
    }

    @Test
    fun readAndSave_recoverCleanlyWhenLegacyKeystoreThrows() {
        val prefs = InMemorySharedPreferences().apply {
            edit()
                .putString(GeminiSearchCredentials.LEGACY_KEY_IV, "bad-iv")
                .putString(GeminiSearchCredentials.LEGACY_KEY_CIPHERTEXT, "bad-cipher")
                .commit()
        }
        val mirror = File(tempFolder.root, "gemini_api_key.v2")

        val credentials = GeminiSearchCredentials(
            prefs = prefs,
            mirrorFile = mirror,
            legacyDecrypt = { _, _ -> throw IllegalStateException("Keystore key invalidated") },
            legacyDeleteKey = { throw IllegalStateException("Keystore unavailable") },
        )

        assertNull(credentials.read())
        assertFalse(credentials.isSaved())
        assertNull(credentials.maskedSuffix())

        credentials.save("AIzaSyFreshKey4321")
        assertEquals("AIzaSyFreshKey4321", credentials.read())
        assertEquals("…4321", credentials.maskedSuffix())
        assertNull(prefs.getString(GeminiSearchCredentials.LEGACY_KEY_IV, null))
        assertNull(prefs.getString(GeminiSearchCredentials.LEGACY_KEY_CIPHERTEXT, null))
    }

    @Test
    fun clear_removesPrefsMirrorAndIgnoresKeystoreErrors() {
        val prefs = InMemorySharedPreferences()
        val mirror = File(tempFolder.root, "gemini_api_key.v2")
        var legacyDeleteAttempted = false

        val credentials = GeminiSearchCredentials(
            prefs = prefs,
            mirrorFile = mirror,
            legacyDecrypt = { _, _ -> null },
            legacyDeleteKey = {
                legacyDeleteAttempted = true
                throw IllegalStateException("Keystore unavailable")
            },
        )

        credentials.save("AIzaSyToDelete0000")
        assertTrue(mirror.exists())

        credentials.clear()

        assertTrue(legacyDeleteAttempted)
        assertNull(credentials.read())
        assertFalse(credentials.isSaved())
        assertFalse(mirror.exists())
    }

    @Test(expected = IllegalArgumentException::class)
    fun save_rejectsBlankKey() {
        val credentials = GeminiSearchCredentials(
            prefs = InMemorySharedPreferences(),
            mirrorFile = File(tempFolder.root, "gemini_api_key.v2"),
            legacyDecrypt = { _, _ -> null },
            legacyDeleteKey = {},
        )
        credentials.save("   ")
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = linkedMapOf<String, Any?>()

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(data)
        override fun getString(key: String?, defValue: String?): String? = data[key] as? String ?: defValue
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            @Suppress("UNCHECKED_CAST")
            (data[key] as? MutableSet<String>) ?: defValues
        override fun getInt(key: String?, defValue: Int): Int = data[key] as? Int ?: defValue
        override fun getLong(key: String?, defValue: Long): Long = data[key] as? Long ?: defValue
        override fun getFloat(key: String?, defValue: Float): Float = data[key] as? Float ?: defValue
        override fun getBoolean(key: String?, defValue: Boolean): Boolean = data[key] as? Boolean ?: defValue
        override fun contains(key: String?): Boolean = data.containsKey(key)
        override fun edit(): SharedPreferences.Editor = EditorImpl()
        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit

        private inner class EditorImpl : SharedPreferences.Editor {
            private val updates = linkedMapOf<String, Any?>()
            private val removals = linkedSetOf<String>()
            private var clearAll = false

            override fun putString(key: String?, value: String?): SharedPreferences.Editor = apply {
                if (key != null) updates[key] = value
            }

            override fun putStringSet(key: String?, values: MutableSet<String>?): SharedPreferences.Editor = apply {
                if (key != null) updates[key] = values?.toMutableSet()
            }

            override fun putInt(key: String?, value: Int): SharedPreferences.Editor = apply {
                if (key != null) updates[key] = value
            }

            override fun putLong(key: String?, value: Long): SharedPreferences.Editor = apply {
                if (key != null) updates[key] = value
            }

            override fun putFloat(key: String?, value: Float): SharedPreferences.Editor = apply {
                if (key != null) updates[key] = value
            }

            override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor = apply {
                if (key != null) updates[key] = value
            }

            override fun remove(key: String?): SharedPreferences.Editor = apply {
                if (key != null) removals.add(key)
            }

            override fun clear(): SharedPreferences.Editor = apply { clearAll = true }

            override fun commit(): Boolean {
                apply()
                return true
            }

            override fun apply() {
                if (clearAll) data.clear()
                removals.forEach { data.remove(it) }
                updates.forEach { (k, v) ->
                    if (v == null) data.remove(k) else data[k] = v
                }
            }
        }
    }
}
