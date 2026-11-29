package app.kirinbok.engine.extensions

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtensionSigningFingerprintTest {
    @Test
    fun normalizesUppercaseAndColonSeparatedFingerprints() {
        val fingerprint = "AA:BB:" + "CC".repeat(28) + "DD:EE"
        val normalized = ExtensionSigningFingerprint.normalize(fingerprint)
        assertEquals("aabb" + "cc".repeat(28) + "ddee", normalized)
    }

    @Test
    fun rejectsMissingOrMalformedFingerprints() {
        assertNull(ExtensionSigningFingerprint.normalize(null))
        assertNull(ExtensionSigningFingerprint.normalize(""))
        assertNull(ExtensionSigningFingerprint.normalize("not-a-fingerprint"))
    }

    @Test
    fun verifiesCertificateBytesAgainstPublishedFingerprint() {
        val certificate = "kirinbok-test-certificate".toByteArray()
        val expected = ExtensionSigningFingerprint.sha256(certificate)

        assertTrue(expected.matches(Regex("[0-9a-f]{64}")))
        assertEquals(
            expected,
            ExtensionSigningFingerprint.verify(expected, listOf(certificate)),
        )
    }

    @Test
    fun rejectsWrongSigningKey() {
        val certificate = "different-test-certificate".toByteArray()
        val expected = ExtensionSigningFingerprint.sha256("trusted-certificate".toByteArray())
        val result = runCatching {
            ExtensionSigningFingerprint.verify(expected, listOf(certificate))
        }
        assertTrue(result.isFailure)
    }

    @Test
    fun rejectsMultipleSigningCertificates() {
        val certificate = "trusted-certificate".toByteArray()
        val expected = ExtensionSigningFingerprint.sha256(certificate)
        val result = runCatching {
            ExtensionSigningFingerprint.verify(expected, listOf(certificate, certificate))
        }
        assertTrue(result.isFailure)
    }
}
