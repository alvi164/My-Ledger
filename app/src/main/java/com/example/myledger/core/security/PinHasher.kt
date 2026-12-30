package com.example.myledger.core.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PIN hashing for the app lock.
 *
 * Current format (stored in the `pin_hash` preference, self-describing so the
 * cost factor can be raised later without another schema change):
 *
 *     pbkdf2-sha256$v1$<iterations>$<base64 salt>$<base64 derived key>
 *
 * Legacy format (pre-1.1.0): `pin_hash` held base64(SHA-256("<pin_salt>:<pin>"))
 * with the base64 salt kept separately in `pin_salt`. A single fast SHA-256
 * round is cheap to brute-force offline, so legacy values are only ever
 * *verified* here; on a successful verify the caller must re-hash with
 * [hash] and persist the result (verify-then-rehash migration).
 *
 * This object is pure JVM (no Android APIs) so it is unit-testable.
 * Hashing/verification at [DEFAULT_ITERATIONS] is deliberately expensive:
 * call it off the main thread.
 */
object PinHasher {
    /** OWASP-recommended cost for PBKDF2-HMAC-SHA256. Stored per-hash, so it can grow. */
    const val DEFAULT_ITERATIONS = 600_000

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PREFIX = "pbkdf2-sha256"
    private const val FORMAT_VERSION = "v1"
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256

    // Upper bound so a tampered/corrupt preference cannot make unlock hang forever.
    private const val MAX_ITERATIONS = 2_000_000

    data class HashedPin(
        /** Self-describing encoded hash to store in `pin_hash`. */
        val encoded: String,
        /** Base64 salt, also mirrored into `pin_salt` for downgrade detection. */
        val saltBase64: String,
    )

    data class Verification(
        val matches: Boolean,
        /** True when [matches] and the stored value uses the legacy format or a lower cost. */
        val needsUpgrade: Boolean,
    )

    fun hash(pin: String, iterations: Int = DEFAULT_ITERATIONS): HashedPin {
        require(iterations in 1..MAX_ITERATIONS) { "iterations out of range" }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val derived = derive(pin, salt, iterations)
        val encoder = Base64.getEncoder()
        val saltBase64 = encoder.encodeToString(salt)
        val encoded = listOf(
            PREFIX,
            FORMAT_VERSION,
            iterations.toString(),
            saltBase64,
            encoder.encodeToString(derived),
        ).joinToString("\$")
        return HashedPin(encoded = encoded, saltBase64 = saltBase64)
    }

    /**
     * Verifies [pin] against a stored value in either format.
     *
     * @param storedHash the `pin_hash` preference (current or legacy format).
     * @param legacySalt the `pin_salt` preference; only used for legacy values.
     * Malformed stored values never match and never throw.
     */
    fun verify(pin: String, storedHash: String, legacySalt: String): Verification {
        if (pin.isEmpty() || storedHash.isBlank()) return Verification(false, false)
        return if (isCurrentFormat(storedHash)) {
            verifyCurrent(pin, storedHash)
        } else {
            verifyLegacy(pin, storedHash, legacySalt)
        }
    }

    fun isCurrentFormat(storedHash: String): Boolean =
        storedHash.startsWith("$PREFIX\$")

    /**
     * Reproduces the pre-1.1.0 hash exactly: base64(SHA-256("<salt>:<pin>")),
     * where [salt] is the base64 string as stored, not the decoded bytes.
     * Kept only so existing PINs keep working until their first unlock
     * migrates them. Never use this to store a new PIN.
     */
    fun legacyHashBase64(salt: String, pin: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(bytes)
    }

    private fun verifyCurrent(pin: String, storedHash: String): Verification {
        val parts = storedHash.split("\$")
        if (parts.size != 5 || parts[0] != PREFIX || parts[1] != FORMAT_VERSION) {
            return Verification(false, false)
        }
        val iterations = parts[2].toIntOrNull() ?: return Verification(false, false)
        if (iterations !in 1..MAX_ITERATIONS) return Verification(false, false)
        val salt = decodeBase64(parts[3]) ?: return Verification(false, false)
        val expected = decodeBase64(parts[4]) ?: return Verification(false, false)
        if (salt.isEmpty() || expected.isEmpty()) return Verification(false, false)
        val actual = derive(pin, salt, iterations)
        val matches = MessageDigest.isEqual(expected, actual)
        return Verification(
            matches = matches,
            needsUpgrade = matches && iterations < DEFAULT_ITERATIONS,
        )
    }

    private fun verifyLegacy(pin: String, storedHash: String, legacySalt: String): Verification {
        if (legacySalt.isBlank()) return Verification(false, false)
        val expected = decodeBase64(storedHash) ?: return Verification(false, false)
        val actual = decodeBase64(legacyHashBase64(legacySalt, pin))
            ?: return Verification(false, false)
        val matches = MessageDigest.isEqual(expected, actual)
        return Verification(matches = matches, needsUpgrade = matches)
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val password = pin.toCharArray()
        val spec = PBEKeySpec(password, salt, iterations, KEY_BITS)
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            password.fill('\u0000')
        }
    }

    private fun decodeBase64(value: String): ByteArray? =
        runCatching { Base64.getDecoder().decode(value) }.getOrNull()
}

/**
 * Failed-PIN lockout schedule. Pure functions over persisted counters
 * (failed attempts + locked-until epoch millis) so the policy is
 * unit-testable and survives process death / reboot.
 *
 * The first [FREE_ATTEMPTS] failures are free; from then on each failure
 * locks PIN entry for a doubling delay, capped at [MAX_LOCK_MILLIS].
 * A successful PIN or biometric unlock resets the counters.
 *
 * Note: the deadline is wall-clock based, so changing the device clock can
 * shorten a lockout. That is accepted for an offline app lock (the PBKDF2
 * cost is the real offline defence); it still stops casual on-device guessing.
 */
object PinLockoutPolicy {
    const val FREE_ATTEMPTS = 5
    const val BASE_LOCK_MILLIS = 30_000L
    const val MAX_LOCK_MILLIS = 30 * 60_000L

    /** Lock duration to apply after [failedAttempts] consecutive failures (0 = no lock). */
    fun lockMillisFor(failedAttempts: Int): Long {
        if (failedAttempts < FREE_ATTEMPTS) return 0L
        val doublings = (failedAttempts - FREE_ATTEMPTS).coerceAtMost(20)
        return (BASE_LOCK_MILLIS shl doublings).coerceAtMost(MAX_LOCK_MILLIS)
    }

    /** Epoch millis until which PIN entry is locked, or 0 if not locked. */
    fun lockedUntil(failedAttempts: Int, nowEpochMillis: Long): Long {
        val lock = lockMillisFor(failedAttempts)
        return if (lock == 0L) 0L else nowEpochMillis + lock
    }

    fun remainingMillis(lockedUntilEpochMillis: Long, nowEpochMillis: Long): Long =
        (lockedUntilEpochMillis - nowEpochMillis).coerceAtLeast(0L)

    fun isLocked(lockedUntilEpochMillis: Long, nowEpochMillis: Long): Boolean =
        remainingMillis(lockedUntilEpochMillis, nowEpochMillis) > 0L

    /** Attempts left before the next lockout starts; 0 once lockouts have begun. */
    fun attemptsBeforeLockout(failedAttempts: Int): Int =
        (FREE_ATTEMPTS - failedAttempts).coerceAtLeast(0)
}
