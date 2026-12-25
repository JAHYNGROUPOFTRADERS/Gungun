package com.gungun.music.data.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.google.gson.JsonArray
import com.google.gson.JsonParser
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Simple key-value storage abstraction so [SecureCredentialStore] is pure-JVM testable. */
interface KeyValueBackend {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
    fun remove(key: String)
    fun allEntries(): Map<String, Any?>
    fun clear()
}

/** Encryption abstraction backed by Android Keystore in production. */
interface TextCipher {
    fun encrypt(plainText: String): String
    fun decrypt(encoded: String): String
    fun resetKey()
}

sealed class MigrationResult {
    data object AlreadyMigrated : MigrationResult()
    data class Migrated(val migratedKeys: Int) : MigrationResult()
    data class Failed(val reason: String) : MigrationResult()
}

/**
 * Stores extension settings, session tokens, and login cookies encrypted with AES-256-GCM.
 *
 * Security properties:
 * - Never logs keys or credential values.
 * - One-time migration from legacy plaintext SharedPreferences: only deletes legacy values
 *   after encrypted write AND round-trip decryption verification succeed.
 * - Gracefully handles corrupted entries and Keystore key invalidation without crashing.
 */
class SecureCredentialStore(
    private val secureBackend: KeyValueBackend,
    private val legacyBackend: KeyValueBackend? = null,
    private val cipher: TextCipher
) {
    /**
     * Migrates legacy plaintext values into encrypted storage once.
     * Preserves legacy data intact if encryption or verification fails.
     */
    fun migrateFromLegacyIfNeeded(): MigrationResult {
        if (secureBackend.getString(KEY_MIGRATION_DONE) == "1") {
            return MigrationResult.AlreadyMigrated
        }
        val legacy = legacyBackend ?: run {
            secureBackend.putString(KEY_MIGRATION_DONE, "1")
            return MigrationResult.Migrated(0)
        }
        val legacyEntries = legacy.allEntries()
        if (legacyEntries.isEmpty()) {
            secureBackend.putString(KEY_MIGRATION_DONE, "1")
            return MigrationResult.Migrated(0)
        }

        val stagedKeys = mutableListOf<String>()
        return try {
            for ((key, raw) in legacyEntries) {
                if (key == KEY_MIGRATION_DONE || raw == null) continue
                val serialized = serializeLegacyValue(raw)
                val encrypted = cipher.encrypt(serialized)
                secureBackend.putString(key, encrypted)
                // Verify round-trip before scheduling deletion of plaintext.
                val readBack = secureBackend.getString(key)
                    ?: error("Encrypted write verification failed.")
                if (cipher.decrypt(readBack) != serialized) {
                    error("Round-trip decrypt verification failed.")
                }
                stagedKeys += key
            }
            // Only remove legacy plaintext after ALL keys verified cleanly.
            for (key in stagedKeys) {
                legacy.remove(key)
            }
            secureBackend.putString(KEY_MIGRATION_DONE, "1")
            MigrationResult.Migrated(stagedKeys.size)
        } catch (t: Throwable) {
            // Roll back partial encrypted entries and keep legacy plaintext recoverable.
            for (key in stagedKeys) {
                secureBackend.remove(key)
            }
            MigrationResult.Failed(t.javaClass.simpleName)
        }
    }

    fun putString(key: String, value: String?): Boolean {
        if (value == null) {
            secureBackend.remove(key)
            return true
        }
        return try {
            val encrypted = cipher.encrypt(value)
            secureBackend.putString(key, encrypted)
            true
        } catch (_: Throwable) {
            // Handle potential Keystore invalidation once by resetting key and retrying.
            runCatching {
                cipher.resetKey()
                val encrypted = cipher.encrypt(value)
                secureBackend.putString(key, encrypted)
                true
            }.getOrDefault(false)
        }
    }

    fun getString(key: String): String? {
        val encoded = secureBackend.getString(key) ?: return null
        return runCatching { cipher.decrypt(encoded) }
            .getOrElse {
                // Do not crash on corrupted ciphertext or invalidated Keystore key.
                null
            }
    }

    fun putStringSet(key: String, value: Set<String>?): Boolean {
        if (value == null) return putString(key, null)
        val arr = JsonArray()
        value.forEach { arr.add(it) }
        return putString(key, "$PREFIX_SET${arr}")
    }

    fun getStringSet(key: String): Set<String>? {
        val raw = getString(key) ?: return null
        if (!raw.startsWith(PREFIX_SET)) return null
        return runCatching {
            val arr = JsonParser.parseString(raw.removePrefix(PREFIX_SET)).asJsonArray
            val out = LinkedHashSet<String>()
            for (element in arr) out += element.asString
            out
        }.getOrNull()
    }

    fun putInt(key: String, value: Int?): Boolean {
        return putString(key, value?.let { "$PREFIX_INT$it" })
    }

    fun getInt(key: String): Int? {
        val raw = getString(key) ?: return null
        return raw.removePrefix(PREFIX_INT).toIntOrNull()
    }

    fun putBoolean(key: String, value: Boolean?): Boolean {
        return putString(key, value?.let { "$PREFIX_BOOL$it" })
    }

    fun getBoolean(key: String): Boolean? {
        val raw = getString(key) ?: return null
        return when (raw.removePrefix(PREFIX_BOOL)) {
            "true" -> true
            "false" -> false
            else -> null
        }
    }

    fun remove(key: String) {
        secureBackend.remove(key)
    }

    /** Clears all stored credentials and preserves the migration marker. */
    fun clearCredentials() {
        secureBackend.clear()
        secureBackend.putString(KEY_MIGRATION_DONE, "1")
    }

    private fun serializeLegacyValue(raw: Any): String = when (raw) {
        is String -> raw
        is Int -> "$PREFIX_INT$raw"
        is Boolean -> "$PREFIX_BOOL$raw"
        is Set<*> -> {
            val arr = JsonArray()
            raw.filterIsInstance<String>().forEach { arr.add(it) }
            "$PREFIX_SET$arr"
        }
        else -> raw.toString()
    }

    companion object {
        const val KEY_MIGRATION_DONE = "__gungun_migrated_v1__"
        private const val PREFIX_SET = "__set__:"
        private const val PREFIX_INT = "__int__:"
        private const val PREFIX_BOOL = "__bool__:"

        /** Creates a production store backed by Android Keystore AES-256-GCM. */
        fun forExtension(context: Context, extensionId: String): SecureCredentialStore {
            val securePrefs = context.getSharedPreferences("echo_secure_$extensionId", Context.MODE_PRIVATE)
            val legacyPrefs = context.getSharedPreferences("echo_ext_$extensionId", Context.MODE_PRIVATE)
            return SecureCredentialStore(
                secureBackend = SharedPreferencesBackend(securePrefs),
                legacyBackend = SharedPreferencesBackend(legacyPrefs),
                cipher = AndroidKeystoreCipher("gungun_ext_key_v1")
            ).also { it.migrateFromLegacyIfNeeded() }
        }
    }
}

class SharedPreferencesBackend(private val prefs: SharedPreferences) : KeyValueBackend {
    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun remove(key: String) {
        prefs.edit().remove(key).apply()
    }

    override fun allEntries(): Map<String, Any?> = prefs.all

    override fun clear() {
        prefs.edit().clear().apply()
    }
}

/**
 * Hardware-backed (where available) Android Keystore AES-256-GCM cipher.
 * Replaces deprecated androidx.security.crypto EncryptedSharedPreferences.
 */
class AndroidKeystoreCipher(private val alias: String) : TextCipher {
    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    private fun getOrCreateKey(): SecretKey {
        val existing = runCatching { keyStore.getKey(alias, null) as? SecretKey }.getOrNull()
        if (existing != null) return existing
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    override fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$ivB64:$ctB64"
    }

    override fun decrypt(encoded: String): String {
        val parts = encoded.split(":", limit = 2)
        require(parts.size == 2) { "Invalid encrypted payload format." }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ciphertext = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    override fun resetKey() {
        runCatching {
            if (keyStore.containsAlias(alias)) keyStore.deleteEntry(alias)
        }
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
    }
}
