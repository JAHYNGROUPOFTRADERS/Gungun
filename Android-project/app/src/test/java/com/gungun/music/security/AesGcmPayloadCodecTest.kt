package com.gungun.music.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.security.SecureRandom

class AesGcmPayloadCodecTest {

    @Test
    fun encodesAndDecodesVersionedPayload() {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val ciphertext = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val encoded = AesGcmPayloadCodec.encode(iv, ciphertext)
        assertEquals(true, encoded.startsWith("v1:"))

        val decoded = AesGcmPayloadCodec.decode(encoded)
        assertEquals("v1", decoded.version)
        assertArrayEquals(iv, decoded.iv)
        assertArrayEquals(ciphertext, decoded.ciphertext)
    }

    @Test
    fun rejectsMalformedPayloadFormat() {
        try {
            AesGcmPayloadCodec.decode("not-a-valid-payload")
            fail("Expected MALFORMED_PAYLOAD exception")
        } catch (e: CredentialCryptoException) {
            assertEquals(CryptoFailureReason.MALFORMED_PAYLOAD, e.reason)
        }
    }

    @Test
    fun rejectsUnsupportedVersion() {
        try {
            AesGcmPayloadCodec.decode("v99:AAAAAAAAAAAAAAAA:BBBBBBBBBBBBBBBBBBBBBB")
            fail("Expected UNSUPPORTED_VERSION exception")
        } catch (e: CredentialCryptoException) {
            assertEquals(CryptoFailureReason.UNSUPPORTED_VERSION, e.reason)
        }
    }

    @Test
    fun rejectsInvalidIvLengthAndTruncatedCiphertext() {
        val shortIv = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(8))
        val validCt = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(24))
        try {
            AesGcmPayloadCodec.decode("v1:$shortIv:$validCt")
            fail("Expected MALFORMED_PAYLOAD for short IV")
        } catch (e: CredentialCryptoException) {
            assertEquals(CryptoFailureReason.MALFORMED_PAYLOAD, e.reason)
        }

        val validIv = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(12))
        val shortCt = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(8))
        try {
            AesGcmPayloadCodec.decode("v1:$validIv:$shortCt")
            fail("Expected MALFORMED_PAYLOAD for truncated ciphertext")
        } catch (e: CredentialCryptoException) {
            assertEquals(CryptoFailureReason.MALFORMED_PAYLOAD, e.reason)
        }
    }
}
