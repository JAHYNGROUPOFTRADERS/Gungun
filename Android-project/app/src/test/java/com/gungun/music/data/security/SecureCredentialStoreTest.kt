package com.gungun.music.data.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class SecureCredentialStoreTest {

    private class InMemoryBackend : KeyValueBackend {
        val map = LinkedHashMap<String, Any?>()
        override fun getString(key: String): String? = map[key] as? String
        override fun putString(key: String, value: String) {
            map[key] = value
        }
        override fun remove(key: String) {
            map.remove(key)
        }
        override fun allEntries(): Map<String, Any?> = LinkedHashMap(map)
        override fun clear() {
            map.clear()
        }
    }

    private class ReversibleTestCipher(
        var failEncrypt: Boolean = false,
        var failDecrypt: Boolean = false
    ) : TextCipher {
        var keyVersion = 1
        override fun encrypt(plainText: String): String {
            if (failEncrypt) error("Simulated encryption failure")
            val encoded = Base64.getEncoder().encodeToString("v$keyVersion:$plainText".toByteArray(Charsets.UTF_8))
            return "ENC:$encoded"
        }
        override fun decrypt(encoded: String): String {
            if (failDecrypt) error("Simulated decrypt failure")
            require(encoded.startsWith("ENC:")) { "Corrupted format" }
            val decoded = String(Base64.getDecoder().decode(encoded.removePrefix("ENC:")), Charsets.UTF_8)
            val prefix = "v$keyVersion:"
            require(decoded.startsWith(prefix)) { "Key invalidated" }
            return decoded.removePrefix(prefix)
        }
        override fun resetKey() {
            keyVersion++
            failEncrypt = false
        }
    }

    @Test
    fun legacyPlaintextMigration_encryptsAndDeletesLegacyOnlyAfterVerification() {
        val secure = InMemoryBackend()
        val legacy = InMemoryBackend().apply {
            map["auth_cookie"] = "SAPISID=secret_token_123"
            map["quality"] = 320
            map["enabled"] = true
            map["tags"] = setOf("a", "b")
        }
        val cipher = ReversibleTestCipher()
        val store = SecureCredentialStore(secure, legacy, cipher)

        val result = store.migrateFromLegacyIfNeeded()
        assertTrue(result is MigrationResult.Migrated)
        assertEquals(4, (result as MigrationResult.Migrated).migratedKeys)

        // Plaintext legacy entries removed after verified migration.
        assertTrue(legacy.map.isEmpty())
        // Stored value is encrypted, not plaintext.
        assertFalse(secure.getString("auth_cookie")!!.contains("SAPISID"))
        // Values read back accurately.
        assertEquals("SAPISID=secret_token_123", store.getString("auth_cookie"))
        assertEquals(320, store.getInt("quality"))
        assertEquals(true, store.getBoolean("enabled"))
        assertEquals(setOf("a", "b"), store.getStringSet("tags"))
    }

    @Test
    fun migrationRunsOnlyOnce() {
        val secure = InMemoryBackend()
        val legacy = InMemoryBackend().apply { map["tok"] = "first" }
        val store = SecureCredentialStore(secure, legacy, ReversibleTestCipher())

        assertTrue(store.migrateFromLegacyIfNeeded() is MigrationResult.Migrated)
        legacy.putString("tok", "should_not_overwrite")
        assertEquals(MigrationResult.AlreadyMigrated, store.migrateFromLegacyIfNeeded())
        assertEquals("first", store.getString("tok"))
    }

    @Test
    fun loginPersistence_survivesAppRestart() {
        val secure = InMemoryBackend()
        val cipher = ReversibleTestCipher()
        val beforeRestart = SecureCredentialStore(secure, null, cipher)
        assertTrue(beforeRestart.putString("__gungun_saved_user__", "{\"id\":\"u1\",\"name\":\"Tester\"}"))

        // Simulate app restart with a fresh store instance over the same backend.
        val afterRestart = SecureCredentialStore(secure, null, cipher)
        assertEquals("{\"id\":\"u1\",\"name\":\"Tester\"}", afterRestart.getString("__gungun_saved_user__"))
    }

    @Test
    fun logout_clearsCredentialsWithoutBreakingMigrationMarker() {
        val secure = InMemoryBackend()
        val store = SecureCredentialStore(secure, null, ReversibleTestCipher())
        store.migrateFromLegacyIfNeeded()
        store.putString("session", "abc")
        store.clearCredentials()

        assertNull(store.getString("session"))
        assertEquals("1", secure.getString(SecureCredentialStore.KEY_MIGRATION_DONE))
    }

    @Test
    fun encryptionFailure_preservesLegacyPlaintext() {
        val secure = InMemoryBackend()
        val legacy = InMemoryBackend().apply { map["cookie"] = "important_legacy_value" }
        val failingCipher = ReversibleTestCipher(failEncrypt = true)
        val store = SecureCredentialStore(secure, legacy, failingCipher)

        val result = store.migrateFromLegacyIfNeeded()
        assertTrue(result is MigrationResult.Failed)
        // Legacy value must remain untouched for recovery.
        assertEquals("important_legacy_value", legacy.getString("cookie"))
        assertNull(secure.getString(SecureCredentialStore.KEY_MIGRATION_DONE))
    }

    @Test
    fun corruptedStoredCredentials_returnNullWithoutCrashing() {
        val secure = InMemoryBackend().apply {
            map["session"] = "NOT_VALID_BASE64_CIPHERTEXT"
        }
        val store = SecureCredentialStore(secure, null, ReversibleTestCipher())
        assertNull(store.getString("session"))
    }

    @Test
    fun keystoreInvalidation_recoversOnNextWriteAndReturnsNullForUnreadableOldValue() {
        val secure = InMemoryBackend()
        val cipher = ReversibleTestCipher()
        val store = SecureCredentialStore(secure, null, cipher)
        assertTrue(store.putString("session", "old_token"))

        // Simulate key invalidation.
        cipher.resetKey()
        assertNull(store.getString("session"))

        // New writes succeed with the fresh key.
        assertTrue(store.putString("session", "new_token"))
        assertEquals("new_token", store.getString("session"))
    }

    @Test
    fun putNull_removesStoredCredential() {
        val secure = InMemoryBackend()
        val store = SecureCredentialStore(secure, null, ReversibleTestCipher())
        assertTrue(store.putString("k", "v"))
        assertTrue(store.putString("k", null))
        assertNull(store.getString("k"))
    }
}
