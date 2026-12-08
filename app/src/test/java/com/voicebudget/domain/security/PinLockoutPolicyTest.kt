package com.voicebudget.domain.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinLockoutPolicyTest {

    private fun failTimes(n: Int, now: Long = 1_000L): PinLockoutState =
        (1..n).fold(PinLockoutState()) { state, _ -> PinLockoutPolicy.onFailedAttempt(state, now) }

    @Test
    fun `first four wrong PINs do not pause`() {
        val state = failTimes(4)
        assertEquals(4, state.failedAttempts)
        assertFalse(PinLockoutPolicy.isLockedOut(state, now = 1_000L))
    }

    @Test
    fun `pauses escalate 30s, 1m, 5m, then 15m`() {
        assertEquals(30_000L, PinLockoutPolicy.lockoutDurationFor(5))
        assertEquals(60_000L, PinLockoutPolicy.lockoutDurationFor(6))
        assertEquals(300_000L, PinLockoutPolicy.lockoutDurationFor(7))
        assertEquals(900_000L, PinLockoutPolicy.lockoutDurationFor(8))
        assertEquals(900_000L, PinLockoutPolicy.lockoutDurationFor(50))
    }

    @Test
    fun `fifth wrong PIN locks for 30 seconds`() {
        val state = failTimes(5, now = 10_000L)
        assertEquals(30_000L, PinLockoutPolicy.remainingMillis(state, now = 10_000L))
        assertEquals(1L, PinLockoutPolicy.remainingMillis(state, now = 39_999L))
        assertFalse(PinLockoutPolicy.isLockedOut(state, now = 40_000L))
    }

    @Test
    fun `reboot does not skip a pause - it restarts in full`() {
        val state = failTimes(5, now = 500_000L)
        // After reboot elapsedRealtime is back near zero, below the stored start.
        val afterReboot = 2_000L
        assertEquals(30_000L, PinLockoutPolicy.remainingMillis(state, afterReboot))
        val normalized = PinLockoutPolicy.normalize(state, afterReboot)
        assertEquals(afterReboot, normalized.lockoutStartedAt)
        assertTrue(PinLockoutPolicy.isLockedOut(normalized, afterReboot + 29_999L))
    }

    @Test
    fun `normalize leaves states without a pause untouched`() {
        val state = failTimes(2, now = 500_000L)
        assertEquals(state, PinLockoutPolicy.normalize(state, now = 10L))
    }
}
