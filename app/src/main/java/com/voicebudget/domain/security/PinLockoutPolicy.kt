package com.voicebudget.domain.security

/**
 * Persisted brute-force state for the PIN lock screen.
 *
 * Times are on the monotonic [ElapsedClock] (`SystemClock.elapsedRealtime`), so moving the
 * system clock forward does not shorten a lockout. That clock restarts at zero on reboot, which
 * [PinLockoutPolicy.normalize] detects (`now < lockoutStartedAt`) and treats conservatively by
 * restarting the full pause — rebooting never skips a lockout.
 */
data class PinLockoutState(
    val failedAttempts: Int = 0,
    val lockoutStartedAt: Long = 0L,
    val lockoutDurationMillis: Long = 0L,
) {
    val lockoutEndsAt: Long get() = lockoutStartedAt + lockoutDurationMillis
}

object PinLockoutPolicy {

    /** Wrong PINs allowed before the first pause. */
    const val FREE_ATTEMPTS = 5

    private val ESCALATION_MILLIS = longArrayOf(
        30_000L, // 5th failure
        60_000L, // 6th
        5 * 60_000L, // 7th
        15 * 60_000L, // 8th and every one after
    )

    fun lockoutDurationFor(failedAttempts: Int): Long {
        if (failedAttempts < FREE_ATTEMPTS) return 0L
        val index = (failedAttempts - FREE_ATTEMPTS).coerceAtMost(ESCALATION_MILLIS.lastIndex)
        return ESCALATION_MILLIS[index]
    }

    /** Re-anchors a pause that was started before a reboot so it runs in full from [now]. */
    fun normalize(state: PinLockoutState, now: Long): PinLockoutState =
        if (state.lockoutDurationMillis > 0 && now < state.lockoutStartedAt) {
            state.copy(lockoutStartedAt = now)
        } else {
            state
        }

    fun remainingMillis(state: PinLockoutState, now: Long): Long {
        val normalized = normalize(state, now)
        if (normalized.lockoutDurationMillis <= 0) return 0L
        return (normalized.lockoutEndsAt - now).coerceAtLeast(0L)
    }

    fun isLockedOut(state: PinLockoutState, now: Long): Boolean = remainingMillis(state, now) > 0

    fun onFailedAttempt(state: PinLockoutState, now: Long): PinLockoutState {
        val attempts = state.failedAttempts + 1
        val duration = lockoutDurationFor(attempts)
        return if (duration > 0) {
            PinLockoutState(attempts, lockoutStartedAt = now, lockoutDurationMillis = duration)
        } else {
            PinLockoutState(attempts)
        }
    }
}
