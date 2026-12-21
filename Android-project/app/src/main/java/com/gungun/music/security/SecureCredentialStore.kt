package com.gungun.music.security

import android.content.Context
import android.content.SharedPreferences
import java.util.Base64

/**
 * Non-sensitive diagnostic snapshot of credential storage & migration health.
 * Never contains secret values, cookies, or tokens.
 */
data class CredentialMigrationReport(
    val status: MigrationStatus,
    val migratedCount: Int = 0,
    val failedCount: Int = 0,
    val lastErrorReason: CryptoFailureReason? = null
)

enum class MigrationStatus {
    NOT_STARTED,
    COMPLETED,
    PARTIAL_RETRY,
    FAILED
}

/**
 * Encrypted, Keystore-backed key/value store for Echo extension credentials and settings.
 *
 * Isolation & Backup:
 * - Encrypted values are written to a dedicated file (`gungun_secure_ext_<id>`), separate
 *   from legacy plaintext `echo_ext_<id>`.
 * - Both prefixes are excluded from Android Auto Backup and device transfer via
 *   `res/xml/backup_rules.xml` and `res/xml/data_extraction_rules.xml`.
 *
 * Legacy Migration:
 * - Idempotent: runs once per extension until [MigrationStatus.COMPLETED].
 * - For each legacy key: read -> encrypt -> persist (commit) -> read back -> decrypt -> verify
 *   equality -> ONLY then remove the legacy plaintext entry.
 * - If migration fails for a key, the legacy plaintext value is preserved and readable as a
 *   fallback so the user is not silently logged out.
 *
 * Failure Handling:
 * - Corrupted ciphertext, unsupported version, invalid IV, GCM auth failure, or invalidated
 *   Keystore key are caught safely and recorded via [lastCryptoErrorReason] without logging
 *   secret values or wiping potentially recoverable data.
 */
class SecureCredentialStore(
    private val extensionId: String,
    private val securePrefs: SharedPreferences,
    private val legacyPrefs: SharedPreferences?,
    private val cipher: CredentialCipher
) {
    @Volatile
    var lastCryptoErrorReason: CryptoFailureReason? = null
        private set

    @Volatile
    var migrationReport: CredentialMigrationReport = loadInitialReport()
        private set

    private val lock = Any()

    private fun aadFor(key: String): String = "ext:$extensionId|key:$key"

    private fun loadInitialReport(): CredentialMigrationReport {
        val statusName = securePrefs.getString(META_MIGRATION_STATUS, null)
        val status = statusName
            ?.let { runCatching { MigrationStatus.valueOf(it) }.getOrNull() }
            ?: MigrationStatus.NOT_STARTED
        return CredentialMigrationReport(status = status)
    }

    /**
     * Migrates any plaintext entries from [legacyPrefs] into [securePrefs].
     * Safe to call repeatedly; returns immediately once [MigrationStatus.COMPLETED].
     */
    fun migrateLegacyIfNeeded(): CredentialMigrationReport = synchronized(lock) {
        if (securePrefs.getBoolean(META_MIGRATION_COMPLETE, false)) {
            return migrationReport
        }
        val legacy = legacyPrefs
        if (legacy == null) {
            markMigrationCompleted(migrated = 0)
            return migrationReport
        }

        val snapshot = try {
            legacy.all.toMap()
        } catch (_: Throwable) {
            val report = CredentialMigrationReport(
                status = MigrationStatus.FAILED,
                lastErrorReason = CryptoFailureReason.KEY_UNAVAILABLE
            )
            persistMigrationStatus(report)
            return report
        }

        if (snapshot.isEmpty()) {
            markMigrationCompleted(migrated = 0)
            return migrationReport
        }

        var migrated = 0
        var failed = 0
        var lastReason: CryptoFailureReason? = null

        for ((key, rawValue) in snapshot) {
            if (isMetaKey(key)) continue
            val encoded = encodeTypedValue(rawValue) ?: continue
            val aad = aadFor(key)

            val ok = try {
                val ciphertext = cipher.encrypt(encoded, aad)
                val stored = securePrefs.edit().putString(key, ciphertext).commit()
                if (!stored) {
                    lastReason = CryptoFailureReason.ENCRYPTION_FAILED
                    false
                } else {
                    val readBack = securePrefs.getString(key, null)
                    if (readBack == null) {
                        lastReason = CryptoFailureReason.ENCRYPTION_FAILED
                        false
                    } else {
                        val decrypted = cipher.decrypt(readBack, aad)
                        if (decrypted == encoded) {
                            // Verified round-trip: safe to delete legacy plaintext key.
                            legacy.edit().remove(key).commit()
                            true
                        } else {
                            lastReason = CryptoFailureReason.AUTHENTICATION_FAILED
                            false
                        }
                    }
                }
            } catch (e: CredentialCryptoException) {
                lastReason = e.reason
                false
            } catch (_: Throwable) {
                lastReason = CryptoFailureReason.ENCRYPTION_FAILED
                false
            }

            if (ok) migrated++ else failed++
        }

        val report = if (failed == 0) {
            CredentialMigrationReport(
                status = MigrationStatus.COMPLETED,
                migratedCount = migrated,
                failedCount = 0
            ).also { markMigrationCompleted(migrated) }
        } else {
            CredentialMigrationReport(
                status = if (migrated > 0) MigrationStatus.PARTIAL_RETRY else MigrationStatus.FAILED,
                migratedCount = migrated,
                failedCount = failed,
                lastErrorReason = lastReason
            ).also {
                lastCryptoErrorReason = lastReason
                persistMigrationStatus(it)
            }
        }
        return report
    }

    private fun markMigrationCompleted(migrated: Int) {
        val report = CredentialMigrationReport(
            status = MigrationStatus.COMPLETED,
            migratedCount = migrated,
            failedCount = 0
        )
        securePrefs.edit()
            .putBoolean(META_MIGRATION_COMPLETE, true)
            .putString(META_MIGRATION_STATUS, report.status.name)
            .remove(META_LAST_ERROR)
            .commit()
        migrationReport = report
    }

    private fun persistMigrationStatus(report: CredentialMigrationReport) {
        securePrefs.edit()
            .putBoolean(META_MIGRATION_COMPLETE, false)
            .putString(META_MIGRATION_STATUS, report.status.name)
            .apply {
                if (report.lastErrorReason != null) {
                    putString(META_LAST_ERROR, report.lastErrorReason.name)
                }
            }
            .commit()
        migrationReport = report
    }

    fun getString(key: String): String? = readTyped(key, TYPE_STRING) as? String

    fun putString(key: String, value: String?) {
        if (value == null) {
            remove(key)
        } else {
            writeTyped(key, encodeTypedValue(value)!!)
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun getStringSet(key: String): Set<String>? = readTyped(key, TYPE_STRING_SET) as? Set<String>

    fun putStringSet(key: String, value: Set<String>?) {
        if (value == null) {
            remove(key)
        } else {
            writeTyped(key, encodeTypedValue(value)!!)
        }
    }

    fun getInt(key: String): Int? = readTyped(key, TYPE_INT) as? Int

    fun putInt(key: String, value: Int?) {
        if (value == null) {
            remove(key)
        } else {
            writeTyped(key, encodeTypedValue(value)!!)
        }
    }

    fun getBoolean(key: String): Boolean? = readTyped(key, TYPE_BOOLEAN) as? Boolean

    fun putBoolean(key: String, value: Boolean?) {
        if (value == null) {
            remove(key)
        } else {
            writeTyped(key, encodeTypedValue(value)!!)
        }
    }

    /**
     * Removes a credential entry from both encrypted storage and any unmigrated legacy copy.
     * Used during logout and explicit clearing.
     */
    fun remove(key: String) = synchronized(lock) {
        securePrefs.edit().remove(key).commit()
        legacyPrefs?.edit()?.remove(key)?.commit()
        Unit
    }

    /**
     * Clears all credentials for this extension without disturbing migration metadata.
     */
    fun clearCredentials() = synchronized(lock) {
        val editor = securePrefs.edit()
        for (k in securePrefs.all.keys) {
            if (!isMetaKey(k)) editor.remove(k)
        }
        editor.commit()
        legacyPrefs?.edit()?.clear()?.commit()
        Unit
    }

    private fun writeTyped(key: String, encodedJson: String) = synchronized(lock) {
        try {
            val ciphertext = cipher.encrypt(encodedJson, aadFor(key))
            val saved = securePrefs.edit().putString(key, ciphertext).commit()
            if (saved) {
                // Remove any stale legacy plaintext copy only after encrypted write succeeded.
                legacyPrefs?.let { lp ->
                    if (lp.contains(key)) {
                        lp.edit().remove(key).commit()
                    }
                }
                lastCryptoErrorReason = null
            } else {
                lastCryptoErrorReason = CryptoFailureReason.ENCRYPTION_FAILED
            }
        } catch (e: CredentialCryptoException) {
            lastCryptoErrorReason = e.reason
        }
    }

    private fun readTyped(key: String, expectedType: String): Any? = synchronized(lock) {
        val encrypted = securePrefs.getString(key, null)
        if (encrypted != null) {
            return try {
                val raw = cipher.decrypt(encrypted, aadFor(key))
                decodeTypedValue(raw, expectedType)
            } catch (e: CredentialCryptoException) {
                // Preserve ciphertext (do not silently wipe potentially recoverable data).
                lastCryptoErrorReason = e.reason
                recordErrorReason(e.reason)
                readLegacyFallback(key, expectedType)
            } catch (_: Throwable) {
                lastCryptoErrorReason = CryptoFailureReason.MALFORMED_PAYLOAD
                recordErrorReason(CryptoFailureReason.MALFORMED_PAYLOAD)
                readLegacyFallback(key, expectedType)
            }
        }
        return readLegacyFallback(key, expectedType)
    }

    private fun readLegacyFallback(key: String, expectedType: String): Any? {
        val legacy = legacyPrefs ?: return null
        if (!legacy.contains(key)) return null
        val raw = legacy.all[key] ?: return null
        return when (expectedType) {
            TYPE_STRING -> raw as? String
            TYPE_INT -> raw as? Int
            TYPE_BOOLEAN -> raw as? Boolean
            TYPE_STRING_SET -> (raw as? Set<*>)?.filterIsInstance<String>()?.toSet()
            else -> null
        }
    }

    private fun recordErrorReason(reason: CryptoFailureReason) {
        securePrefs.edit().putString(META_LAST_ERROR, reason.name).apply()
    }

    /**
     * Dependency-free typed wire encoding (works identically on Android and JVM tests):
     * - String:    `s:<value>`
     * - Int:       `i:<decimal>`
     * - Boolean:   `b:<true|false>`
     * - StringSet: `ss:<base64url(item1)>,<base64url(item2)>,...`
     */
    private fun encodeTypedValue(value: Any?): String? = when (value) {
        is String -> "$TYPE_STRING:$value"
        is Int -> "$TYPE_INT:$value"
        is Boolean -> "$TYPE_BOOLEAN:$value"
        is Set<*> -> {
            val encoder = Base64.getUrlEncoder().withoutPadding()
            val joined = value.filterIsInstance<String>()
                .joinToString(",") { encoder.encodeToString(it.toByteArray(Charsets.UTF_8)) }
            "$TYPE_STRING_SET:$joined"
        }
        else -> null
    }

    private fun decodeTypedValue(encoded: String, expectedType: String): Any? {
        val sep = encoded.indexOf(':')
        if (sep <= 0) return null
        val type = encoded.substring(0, sep)
        if (type != expectedType) return null
        val payload = encoded.substring(sep + 1)
        return when (type) {
            TYPE_STRING -> payload
            TYPE_INT -> payload.toIntOrNull()
            TYPE_BOOLEAN -> when (payload) {
                "true" -> true
                "false" -> false
                else -> null
            }
            TYPE_STRING_SET -> {
                if (payload.isEmpty()) return emptySet<String>()
                val decoder = Base64.getUrlDecoder()
                val out = LinkedHashSet<String>()
                for (item in payload.split(',')) {
                    out.add(String(decoder.decode(item), Charsets.UTF_8))
                }
                out
            }
            else -> null
        }
    }

    private fun isMetaKey(key: String): Boolean = key.startsWith(META_PREFIX)

    companion object {
        const val SECURE_PREFS_PREFIX = "gungun_secure_ext_"
        const val LEGACY_PREFS_PREFIX = "echo_ext_"

        private const val META_PREFIX = "__gungun_crypto_meta__"
        private const val META_MIGRATION_COMPLETE = "${META_PREFIX}migrated_v1"
        private const val META_MIGRATION_STATUS = "${META_PREFIX}status"
        private const val META_LAST_ERROR = "${META_PREFIX}last_error"

        private const val TYPE_STRING = "s"
        private const val TYPE_STRING_SET = "ss"
        private const val TYPE_INT = "i"
        private const val TYPE_BOOLEAN = "b"

        fun createForExtension(
            context: Context,
            extensionId: String,
            cipher: CredentialCipher = AndroidKeystoreAesGcmCipher()
        ): SecureCredentialStore {
            val safeId = sanitizeId(extensionId)
            val appCtx = context.applicationContext
            val securePrefs = appCtx.getSharedPreferences(
                "$SECURE_PREFS_PREFIX$safeId",
                Context.MODE_PRIVATE
            )
            val legacyPrefs = appCtx.getSharedPreferences(
                "$LEGACY_PREFS_PREFIX$extensionId",
                Context.MODE_PRIVATE
            )
            return SecureCredentialStore(
                extensionId = extensionId,
                securePrefs = securePrefs,
                legacyPrefs = legacyPrefs,
                cipher = cipher
            ).also { it.migrateLegacyIfNeeded() }
        }

        internal fun sanitizeId(extensionId: String): String =
            extensionId.lowercase().replace(Regex("[^a-z0-9._-]"), "_")
    }
}
