package app.kirinbok.engine.extensions

import java.security.MessageDigest

/**
 * Normalizes repository-published SHA-256 signing fingerprints and checks
 * the certificate bytes extracted from an APK archive.
 */
object ExtensionSigningFingerprint {
    fun normalize(value: String?): String? {
        if (value.isNullOrBlank()) return null
        val normalized = value.filterNot { it == ':' || it.isWhitespace() }.lowercase()
        return normalized.takeIf {
            it.length == 64 && it.all { char -> char in '0'..'9' || char in 'a'..'f' }
        }
    }

    fun sha256(certificateBytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(certificateBytes)
        return digest.joinToString(separator = "") { byte ->
            "%02x".format(byte.toInt() and 0xff)
        }
    }

    fun verify(expectedFingerprint: String?, certificateBytes: List<ByteArray>): String {
        val expected = normalize(expectedFingerprint)
            ?: throw SecurityException("Repository signing key has not been explicitly trusted.")
        if (certificateBytes.size != 1) {
            throw SecurityException("Extension APK must have exactly one signing certificate.")
        }

        val actual = sha256(certificateBytes.single())
        if (actual != expected) {
            throw SecurityException("Extension APK signature does not match the trusted repository key.")
        }
        return actual
    }
}
