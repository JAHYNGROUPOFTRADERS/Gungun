package com.gungun.music.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.KeyStore
import java.security.UnrecoverableKeyException
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Abstraction over authenticated encryption for credential persistence.
 * Allows pure-JVM unit testing of storage and migration semantics without
 * falsely claiming hardware-backed Android Keystore coverage.
 */
interface CredentialCipher {
    @Throws(CredentialCryptoException::class)
    fun encrypt(plaintext: String, associatedData: String): String

    @Throws(CredentialCryptoException::class)
    fun decrypt(payload: String, associatedData: String): String
}

enum class CryptoFailureReason {
    KEY_INVALIDATED,
    KEY_UNAVAILABLE,
    MALFORMED_PAYLOAD,
    UNSUPPORTED_VERSION,
    AUTHENTICATION_FAILED,
    ENCRYPTION_FAILED
}

class CredentialCryptoException(
    val reason: CryptoFailureReason,
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)

/**
 * Versioned wire-format codec for AES-GCM payloads:
 * `v1:<base64url-no-pad(iv)>:<base64url-no-pad(ciphertext-with-tag)>`
 */
object AesGcmPayloadCodec {
    const val CURRENT_VERSION = "v1"
    const val EXPECTED_IV_LENGTH_BYTES = 12
    const val GCM_TAG_BITS = 128
    private const val MIN_CIPHERTEXT_BYTES = GCM_TAG_BITS / 8

    data class EncodedPayload(
        val version: String,
        val iv: ByteArray,
        val ciphertext: ByteArray
    )

    fun encode(iv: ByteArray, ciphertext: ByteArray): String {
        if (iv.size != EXPECTED_IV_LENGTH_BYTES) {
            throw CredentialCryptoException(
                CryptoFailureReason.ENCRYPTION_FAILED,
                "Unexpected IV length: ${iv.size} bytes."
            )
        }
        val encoder = Base64.getUrlEncoder().withoutPadding()
        return "$CURRENT_VERSION:${encoder.encodeToString(iv)}:${encoder.encodeToString(ciphertext)}"
    }

    fun decode(payload: String): EncodedPayload {
        val parts = payload.split(':')
        if (parts.size != 3) {
            throw CredentialCryptoException(
                CryptoFailureReason.MALFORMED_PAYLOAD,
                "Encrypted credential payload does not match expected format."
            )
        }
        val version = parts[0]
        if (version != CURRENT_VERSION) {
            throw CredentialCryptoException(
                CryptoFailureReason.UNSUPPORTED_VERSION,
                "Unsupported encrypted credential format version."
            )
        }
        val decoder = Base64.getUrlDecoder()
        val iv = try {
            decoder.decode(parts[1])
        } catch (e: IllegalArgumentException) {
            throw CredentialCryptoException(
                CryptoFailureReason.MALFORMED_PAYLOAD,
                "Encrypted credential IV is not valid Base64.",
                e
            )
        }
        val ciphertext = try {
            decoder.decode(parts[2])
        } catch (e: IllegalArgumentException) {
            throw CredentialCryptoException(
                CryptoFailureReason.MALFORMED_PAYLOAD,
                "Encrypted credential ciphertext is not valid Base64.",
                e
            )
        }
        if (iv.size != EXPECTED_IV_LENGTH_BYTES) {
            throw CredentialCryptoException(
                CryptoFailureReason.MALFORMED_PAYLOAD,
                "Encrypted credential IV has invalid length."
            )
        }
        if (ciphertext.size < MIN_CIPHERTEXT_BYTES) {
            throw CredentialCryptoException(
                CryptoFailureReason.MALFORMED_PAYLOAD,
                "Encrypted credential ciphertext is truncated."
            )
        }
        return EncodedPayload(version = version, iv = iv, ciphertext = ciphertext)
    }
}

/**
 * Android Keystore-backed AES-256-GCM cipher.
 *
 * Security properties:
 * - Key material is generated and kept exclusively inside `AndroidKeyStore`.
 * - Uses `AES/GCM/NoPadding` with a 256-bit key and 128-bit authentication tag.
 * - Requires randomized encryption so the Keystore generates a fresh IV per encrypt call.
 * - Binds `associatedData` (format version + extension ID + key name) via AAD to prevent
 *   ciphertext substitution across extensions or preference keys.
 */
class AndroidKeystoreAesGcmCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : CredentialCipher {

    override fun encrypt(plaintext: String, associatedData: String): String {
        return try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val aadBytes = "${AesGcmPayloadCodec.CURRENT_VERSION}|$associatedData".toByteArray(Charsets.UTF_8)
            cipher.updateAAD(aadBytes)
            val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
            val iv = cipher.iv
            AesGcmPayloadCodec.encode(iv, ciphertext)
        } catch (e: KeyPermanentlyInvalidatedException) {
            throw CredentialCryptoException(
                CryptoFailureReason.KEY_INVALIDATED,
                "Keystore credential key was permanently invalidated.",
                e
            )
        } catch (e: UnrecoverableKeyException) {
            throw CredentialCryptoException(
                CryptoFailureReason.KEY_UNAVAILABLE,
                "Keystore credential key is unavailable.",
                e
            )
        } catch (e: CredentialCryptoException) {
            throw e
        } catch (e: GeneralSecurityException) {
            throw CredentialCryptoException(
                CryptoFailureReason.ENCRYPTION_FAILED,
                "Failed to encrypt credential material.",
                e
            )
        }
    }

    override fun decrypt(payload: String, associatedData: String): String {
        val decoded = AesGcmPayloadCodec.decode(payload)
        return try {
            val key = getExistingKey()
                ?: throw CredentialCryptoException(
                    CryptoFailureReason.KEY_UNAVAILABLE,
                    "Keystore credential key does not exist."
                )
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(AesGcmPayloadCodec.GCM_TAG_BITS, decoded.iv)
            cipher.init(Cipher.DECRYPT_MODE, key, spec)
            val aadBytes = "${decoded.version}|$associatedData".toByteArray(Charsets.UTF_8)
            cipher.updateAAD(aadBytes)
            val plaintextBytes = cipher.doFinal(decoded.ciphertext)
            String(plaintextBytes, Charsets.UTF_8)
        } catch (e: KeyPermanentlyInvalidatedException) {
            throw CredentialCryptoException(
                CryptoFailureReason.KEY_INVALIDATED,
                "Keystore credential key was permanently invalidated.",
                e
            )
        } catch (e: UnrecoverableKeyException) {
            throw CredentialCryptoException(
                CryptoFailureReason.KEY_UNAVAILABLE,
                "Keystore credential key is unavailable.",
                e
            )
        } catch (e: AEADBadTagException) {
            throw CredentialCryptoException(
                CryptoFailureReason.AUTHENTICATION_FAILED,
                "Credential ciphertext failed authentication check.",
                e
            )
        } catch (e: CredentialCryptoException) {
            throw e
        } catch (e: GeneralSecurityException) {
            throw CredentialCryptoException(
                CryptoFailureReason.AUTHENTICATION_FAILED,
                "Failed to decrypt credential material.",
                e
            )
        }
    }

    private fun getExistingKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        return keyStore.getKey(keyAlias, null) as? SecretKey
    }

    private fun getOrCreateKey(): SecretKey {
        getExistingKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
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

    companion object {
        const val DEFAULT_KEY_ALIAS = "gungun_credential_aes256_gcm_v1"
        private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
