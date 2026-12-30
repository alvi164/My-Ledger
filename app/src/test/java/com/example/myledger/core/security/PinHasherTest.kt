package com.example.myledger.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {
    // Low cost for tests; production uses PinHasher.DEFAULT_ITERATIONS.
    private val testIterations = 1_000

    @Test
    fun hashAndVerifyRoundTrip() {
        val hashed = PinHasher.hash("1234", iterations = testIterations)

        val result = PinHasher.verify("1234", hashed.encoded, hashed.saltBase64)

        assertTrue(result.matches)
        // Stored cost is below the current default, so it should be upgraded.
        assertTrue(result.needsUpgrade)
    }

    @Test
    fun wrongPinDoesNotMatch() {
        val hashed = PinHasher.hash("1234", iterations = testIterations)

        val result = PinHasher.verify("9999", hashed.encoded, hashed.saltBase64)

        assertFalse(result.matches)
        assertFalse(result.needsUpgrade)
    }

    @Test
    fun samePinHashesDifferentlyEachTime() {
        val first = PinHasher.hash("1234", iterations = testIterations)
        val second = PinHasher.hash("1234", iterations = testIterations)

        assertNotEquals(first.encoded, second.encoded)
        assertNotEquals(first.saltBase64, second.saltBase64)
        assertTrue(PinHasher.verify("1234", first.encoded, first.saltBase64).matches)
        assertTrue(PinHasher.verify("1234", second.encoded, second.saltBase64).matches)
    }

    @Test
    fun encodedFormatIsSelfDescribing() {
        val hashed = PinHasher.hash("1234", iterations = testIterations)

        val parts = hashed.encoded.split("\$")
        assertEquals(5, parts.size)
        assertEquals("pbkdf2-sha256", parts[0])
        assertEquals("v1", parts[1])
        assertEquals(testIterations.toString(), parts[2])
        assertEquals(hashed.saltBase64, parts[3])
        assertTrue(PinHasher.isCurrentFormat(hashed.encoded))
    }

    @Test
    fun legacySaltedSha256PinStillVerifiesAndNeedsUpgrade() {
        // Exactly what pre-1.1.0 setPin stored: base64 salt + base64 SHA-256.
        val legacySalt = "c2FsdHNhbHRzYWx0c2FsdA=="
        val legacyHash = PinHasher.legacyHashBase64(legacySalt, "4321")
        assertFalse(PinHasher.isCurrentFormat(legacyHash))

        val result = PinHasher.verify("4321", legacyHash, legacySalt)

        assertTrue(result.matches)
        assertTrue(result.needsUpgrade)
    }

    @Test
    fun legacyWrongPinDoesNotMatch() {
        val legacySalt = "c2FsdHNhbHRzYWx0c2FsdA=="
        val legacyHash = PinHasher.legacyHashBase64(legacySalt, "4321")

        val result = PinHasher.verify("0000", legacyHash, legacySalt)

        assertFalse(result.matches)
        assertFalse(result.needsUpgrade)
    }

    @Test
    fun legacyHashWithoutSaltDoesNotMatch() {
        val legacyHash = PinHasher.legacyHashBase64("c2FsdA==", "4321")

        assertFalse(PinHasher.verify("4321", legacyHash, legacySalt = "").matches)
    }

    @Test
    fun malformedStoredValuesNeverMatchOrThrow() {
        val malformed = listOf(
            "",
            "not-base64!!!",
            "pbkdf2-sha256\$v1\$notanumber\$c2FsdA==\$aGFzaA==",
            "pbkdf2-sha256\$v1\$0\$c2FsdA==\$aGFzaA==",
            "pbkdf2-sha256\$v1\$-5\$c2FsdA==\$aGFzaA==",
            "pbkdf2-sha256\$v1\$99999999\$c2FsdA==\$aGFzaA==",
            "pbkdf2-sha256\$v2\$1000\$c2FsdA==\$aGFzaA==",
            "pbkdf2-sha256\$v1\$1000\$!!!\$aGFzaA==",
            "pbkdf2-sha256\$v1\$1000\$c2FsdA==",
        )
        for (stored in malformed) {
            val result = PinHasher.verify("1234", stored, legacySalt = "c2FsdA==")
            assertFalse("expected no match for: $stored", result.matches)
            assertFalse(result.needsUpgrade)
        }
    }

    @Test
    fun tamperedHashDoesNotMatch() {
        val hashed = PinHasher.hash("1234", iterations = testIterations)
        val parts = hashed.encoded.split("\$").toMutableList()
        parts[4] = PinHasher.legacyHashBase64("x", "1234")
        val tampered = parts.joinToString("\$")

        assertFalse(PinHasher.verify("1234", tampered, hashed.saltBase64).matches)
    }

    @Test
    fun emptyPinNeverMatches() {
        val hashed = PinHasher.hash("1234", iterations = testIterations)

        assertFalse(PinHasher.verify("", hashed.encoded, hashed.saltBase64).matches)
    }
}
