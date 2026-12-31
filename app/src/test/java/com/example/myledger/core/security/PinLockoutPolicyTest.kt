package com.example.myledger.core.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinLockoutPolicyTest {
    @Test
    fun firstFailuresAreFree() {
        for (attempts in 0 until PinLockoutPolicy.FREE_ATTEMPTS) {
            assertEquals(0L, PinLockoutPolicy.lockMillisFor(attempts))
            assertEquals(0L, PinLockoutPolicy.lockedUntil(attempts, nowEpochMillis = 1_000L))
        }
        assertEquals(5, PinLockoutPolicy.attemptsBeforeLockout(0))
        assertEquals(1, PinLockoutPolicy.attemptsBeforeLockout(4))
        assertEquals(0, PinLockoutPolicy.attemptsBeforeLockout(5))
    }

    @Test
    fun lockoutDoublesAfterFreeAttempts() {
        assertEquals(30_000L, PinLockoutPolicy.lockMillisFor(5))
        assertEquals(60_000L, PinLockoutPolicy.lockMillisFor(6))
        assertEquals(120_000L, PinLockoutPolicy.lockMillisFor(7))
        assertEquals(240_000L, PinLockoutPolicy.lockMillisFor(8))
    }

    @Test
    fun lockoutIsCapped() {
        assertEquals(
            PinLockoutPolicy.MAX_LOCK_MILLIS,
            PinLockoutPolicy.lockMillisFor(50),
        )
        assertEquals(
            PinLockoutPolicy.MAX_LOCK_MILLIS,
            PinLockoutPolicy.lockMillisFor(10_000),
        )
    }

    @Test
    fun lockedUntilAndRemaining() {
        val now = 1_700_000_000_000L
        val until = PinLockoutPolicy.lockedUntil(failedAttempts = 5, nowEpochMillis = now)

        assertEquals(now + 30_000L, until)
        assertTrue(PinLockoutPolicy.isLocked(until, now))
        assertEquals(30_000L, PinLockoutPolicy.remainingMillis(until, now))
        assertEquals(1L, PinLockoutPolicy.remainingMillis(until, until - 1L))
        assertFalse(PinLockoutPolicy.isLocked(until, until))
        assertEquals(0L, PinLockoutPolicy.remainingMillis(until, until + 5_000L))
        assertFalse(PinLockoutPolicy.isLocked(lockedUntilEpochMillis = 0L, nowEpochMillis = now))
    }
}
