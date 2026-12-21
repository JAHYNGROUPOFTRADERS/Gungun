package com.gungun.music.security

import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Pure-JVM unit tests for [SecureCredentialStore] using a real JVM AES-256-GCM cipher
 * and in-memory [SharedPreferences] fakes.
 *
 * NOTE: These tests verify storage, migration, AAD binding, corruption, and failure-handling
 * logic. They do NOT prove real Android hardware-backed Keystore/TEE/StrongBox behavior,
 * which must be verified on a physical device or emulator.
 */
class SecureCredentialStoreTest {

    @Test
    fun migratesLegacyPlaintextCredentialsAndRemovesPlaintextOnlyAfterVerification() {
        val legacy = InMemorySharedPreferences()
        legacy.edit()
            .putString("__gungun_saved_user__", """{"id":"u1","name":"Test","extras":{"cookie":"fake_session_123"}}""")
            .putStringSet("scopes", setOf("read", "library"))
            .putInt("retry_count", 3)
            .putBoolean("remember_me", true)
            .commit()

        val secure = InMemorySharedPreferences()
        val cipher = JvmAesGcmCipher()
        val store = SecureCredentialStore("youtube_music", secure, legacy, cipher)

        val report = store.migrateLegacyIfNeeded()
        assertEquals(MigrationStatus.COMPLETED, report.status)
        assertEquals(4, report.migratedCount)
        assertEquals(0, report.failedCount)

        // Legacy plaintext entries removed after verified round-trip.
        assertFalse(legacy.contains("__gungun_saved_user__"))
        assertFalse(legacy.contains("scopes"))
        assertFalse(legacy.contains("retry_count"))
        assertFalse(legacy.contains("remember_me"))

        // Stored ciphertext must not contain plaintext secrets.
        val rawStored = secure.getString("__gungun_saved_user__", null)!!
        assertTrue(rawStored.startsWith("v1:"))
        assertFalse(rawStored.contains("fake_session_123"))

        // Decrypted values match originals.
        assertTrue(store.getString("__gungun_saved_user__")!!.contains("fake_session_123"))
        assertEquals(setOf("read", "library"), store.getStringSet("scopes"))
        assertEquals(3, store.getInt("retry_count"))
        assertEquals(true, store.getBoolean("remember_me"))
    }

    @Test
    fun persistsAcrossSimulatedAppRestartAndMigrationRunsOnlyOnce() {
        val legacy = InMemorySharedPreferences()
        legacy.edit().putString("token_key", "fake_token_abc").commit()
        val secure = InMemorySharedPreferences()
        val cipher = JvmAesGcmCipher()

        val firstLaunch = SecureCredentialStore("saavn_music", secure, legacy, cipher)
        val firstReport = firstLaunch.migrateLegacyIfNeeded()
        assertEquals(MigrationStatus.COMPLETED, firstReport.status)
        assertEquals(1, firstReport.migratedCount)

        // Re-populate legacy to confirm completed migration does NOT re-run.
        legacy.edit().putString("token_key", "should_not_overwrite").commit()
        val secondLaunch = SecureCredentialStore("saavn_music", secure, legacy, cipher)
        val secondReport = secondLaunch.migrateLegacyIfNeeded()
        assertEquals(MigrationStatus.COMPLETED, secondReport.status)
        assertEquals("fake_token_abc", secondLaunch.getString("token_key"))
    }

    @Test
    fun failedMigrationPreservesLegacyPlaintextCredentials() {
        val legacy = InMemorySharedPreferences()
        legacy.edit().putString("cookie", "preserve_me_value").commit()
        val secure = InMemorySharedPreferences()
        val failingCipher = FailingCipher(CryptoFailureReason.ENCRYPTION_FAILED)

        val store = SecureCredentialStore("youtube_music", secure, legacy, failingCipher)
        val report = store.migrateLegacyIfNeeded()

        assertEquals(MigrationStatus.FAILED, report.status)
        assertEquals(0, report.migratedCount)
        assertEquals(1, report.failedCount)
        assertEquals(CryptoFailureReason.ENCRYPTION_FAILED, report.lastErrorReason)
        // Legacy plaintext preserved and still readable so user is not silently logged out.
        assertEquals("preserve_me_value", legacy.getString("cookie", null))
        assertEquals("preserve_me_value", store.getString("cookie"))
    }

    @Test
    fun logoutClearsBothSecureAndLegacyCredentials() {
        val legacy = InMemorySharedPreferences()
        val secure = InMemorySharedPreferences()
        val cipher = JvmAesGcmCipher()
        val store = SecureCredentialStore("youtube_music", secure, legacy, cipher)

        store.putString("__gungun_saved_user__", "fake_user_payload")
        legacy.edit().putString("__gungun_saved_user__", "stale_legacy_payload").commit()

        store.remove("__gungun_saved_user__")

        assertNull(store.getString("__gungun_saved_user__"))
        assertFalse(secure.contains("__gungun_saved_user__"))
        assertFalse(legacy.contains("__gungun_saved_user__"))
    }

    @Test
    fun multipleExtensionCredentialsRemainIsolatedViaAad() {
        val cipher = JvmAesGcmCipher()
        val secureA = InMemorySharedPreferences()
        val secureB = InMemorySharedPreferences()

        val extA = SecureCredentialStore("ext_alpha", secureA, null, cipher)
        val extB = SecureCredentialStore("ext_beta", secureB, null, cipher)

        extA.putString("session", "alpha_secret")
        extB.putString("session", "beta_secret")

        val ctA = secureA.getString("session", null)!!
        val ctB = secureB.getString("session", null)!!
        assertNotEquals(ctA, ctB)

        // Substituting ext_alpha's ciphertext into ext_beta must fail AAD authentication.
        secureB.edit().putString("session", ctA).commit()
        assertNull(extB.getString("session"))
        assertEquals(CryptoFailureReason.AUTHENTICATION_FAILED, extB.lastCryptoErrorReason)
    }

    @Test
    fun corruptedCiphertextAndKeyInvalidationAreHandledSafelyWithoutWipingData() {
        val secure = InMemorySharedPreferences()
        val cipher = JvmAesGcmCipher()
        val store = SecureCredentialStore("ext_test", secure, null, cipher)
        store.putString("auth", "secret_val")

        // Corrupt ciphertext.
        secure.edit().putString("auth", "v1:AAAAAAAAAAAAAAAA:corrupted!data!not!base64").commit()
        assertNull(store.getString("auth"))
        assertEquals(CryptoFailureReason.MALFORMED_PAYLOAD, store.lastCryptoErrorReason)
        // Corrupted payload is preserved (not silently deleted).
        assertTrue(secure.contains("auth"))

        // Simulate invalidated Keystore key.
        val invalidatedStore = SecureCredentialStore(
            "ext_test",
            secure,
            null,
            FailingCipher(CryptoFailureReason.KEY_INVALIDATED)
        )
        assertNull(invalidatedStore.getString("auth"))
        assertEquals(CryptoFailureReason.KEY_INVALIDATED, invalidatedStore.lastCryptoErrorReason)
        assertTrue(secure.contains("auth"))
    }

    private class JvmAesGcmCipher : CredentialCipher {
        private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        private val random = SecureRandom()

        override fun encrypt(plaintext: String, associatedData: String): String {
            val iv = ByteArray(12).also { random.nextBytes(it) }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
            cipher.updateAAD("${AesGcmPayloadCodec.CURRENT_VERSION}|$associatedData".toByteArray(Charsets.UTF_8))
            val ct = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            return AesGcmPayloadCodec.encode(iv, ct)
        }

        override fun decrypt(payload: String, associatedData: String): String {
            val decoded = AesGcmPayloadCodec.decode(payload)
            return try {
                val cipher = Cipher.getInstance("AES/GCM/NoPadding")
                cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, decoded.iv))
                cipher.updateAAD("${decoded.version}|$associatedData".toByteArray(Charsets.UTF_8))
                String(cipher.doFinal(decoded.ciphertext), Charsets.UTF_8)
            } catch (e: AEADBadTagException) {
                throw CredentialCryptoException(
                    CryptoFailureReason.AUTHENTICATION_FAILED,
                    "Tag mismatch",
                    e
                )
            }
        }
    }

    private class FailingCipher(private val reason: CryptoFailureReason) : CredentialCipher {
        override fun encrypt(plaintext: String, associatedData: String): String {
            throw CredentialCryptoException(reason, "Simulated encrypt failure: $reason")
        }

        override fun decrypt(payload: String, associatedData: String): String {
            throw CredentialCryptoException(reason, "Simulated decrypt failure: $reason")
        }
    }

    private class InMemorySharedPreferences : SharedPreferences {
        private val data = LinkedHashMap<String, Any?>()

        override fun getAll(): MutableMap<String, *> = LinkedHashMap(data)
        override fun getString(key: String?, defValue: String?): String? =
            if (key != null && data.containsKey(key)) data[key] as? String else defValue

        @Suppress("UNCHECKED_CAST")
        override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
            if (key != null && data.containsKey(key)) (data[key] as? Set<String>)?.toMutableSet() else defValues

        override fun getInt(key: String?, defValue: Int): Int =
            if (key != null && data.containsKey(key)) (data[key] as? Int) ?: defValue else defValue

        override fun getLong(key: String?, defValue: Long): Long =
            if (key != null && data.containsKey(key)) (data[key] as? Long) ?: defValue else defValue

        override fun getFloat(key: String?, defValue: Float): Float =
            if (key != null && data.containsKey(key)) (data[key] as? Float) ?: defValue else defValue

        override fun getBoolean(key: String?, defValue: Boolean): Boolean =
            if (key != null && data.containsKey(key)) (data[key] as? Boolean) ?: defValue else defValue

        override fun contains(key: String?): Boolean = key != null && data.containsKey(key)

        override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
            private val pending = LinkedHashMap<String, Any?>()
            private var clearAll = false

            override fun putString(key: String?, value: String?) = apply { if (key != null) pending[key] = value }
            override fun putStringSet(key: String?, values: MutableSet<String>?) = apply {
                if (key != null) pending[key] = values?.toSet()
            }
            override fun putInt(key: String?, value: Int) = apply { if (key != null) pending[key] = value }
            override fun putLong(key: String?, value: Long) = apply { if (key != null) pending[key] = value }
            override fun putFloat(key: String?, value: Float) = apply { if (key != null) pending[key] = value }
            override fun putBoolean(key: String?, value: Boolean) = apply { if (key != null) pending[key] = value }
            override fun remove(key: String?) = apply { if (key != null) pending[key] = REMOVED }
            override fun clear() = apply { clearAll = true }

            override fun commit(): Boolean {
                if (clearAll) data.clear()
                for ((k, v) in pending) {
                    if (v === REMOVED || v == null) data.remove(k) else data[k] = v
                }
                return true
            }

            override fun apply() {
                commit()
            }
        }

        override fun registerOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}
        override fun unregisterOnSharedPreferenceChangeListener(listener: SharedPreferences.OnSharedPreferenceChangeListener?) {}

        companion object {
            private val REMOVED = Any()
        }
    }
}
