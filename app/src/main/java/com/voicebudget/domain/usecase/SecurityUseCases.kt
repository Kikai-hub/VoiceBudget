package com.voicebudget.domain.usecase

import com.voicebudget.domain.repository.SecurityRepository
import com.voicebudget.domain.security.AutoLockTimeout
import com.voicebudget.domain.security.ElapsedClock
import com.voicebudget.domain.security.PinLockoutPolicy
import com.voicebudget.domain.security.PinLockoutState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject

data class SecuritySettings(
    val isPinSet: Boolean,
    val isBiometricEnabled: Boolean,
    val autoLockTimeout: AutoLockTimeout = AutoLockTimeout.DEFAULT,
)

class ObserveSecuritySettingsUseCase @Inject constructor(
    private val repository: SecurityRepository,
) {
    operator fun invoke(): Flow<SecuritySettings> =
        combine(
            repository.isPinSet(),
            repository.isBiometricEnabled(),
            repository.autoLockTimeout(),
        ) { pinSet, biometricEnabled, timeout ->
            SecuritySettings(pinSet, biometricEnabled, timeout)
        }
}

class SetPinUseCase @Inject constructor(private val repository: SecurityRepository) {
    suspend operator fun invoke(pin: String) = repository.setPin(pin)
}

class ClearPinUseCase @Inject constructor(private val repository: SecurityRepository) {
    suspend operator fun invoke() = repository.clearPin()
}

sealed interface PinCheckResult {
    data object Success : PinCheckResult

    /** Wrong PIN; [lockoutMillis] > 0 means this failure started a pause. */
    data class Wrong(val lockoutMillis: Long) : PinCheckResult

    /** Attempt rejected without checking the PIN: a pause is still running. */
    data class LockedOut(val remainingMillis: Long) : PinCheckResult
}

/**
 * Checks a PIN against the stored hash while enforcing [PinLockoutPolicy]: escalating pauses
 * after repeated wrong PINs, persisted across restarts, reset on a successful unlock.
 */
class VerifyPinUseCase @Inject constructor(
    private val repository: SecurityRepository,
    private val clock: ElapsedClock,
) {
    suspend operator fun invoke(pin: String): PinCheckResult {
        val now = clock.elapsedRealtime()
        val stored = repository.getPinLockoutState()
        val state = PinLockoutPolicy.normalize(stored, now)
        val remaining = PinLockoutPolicy.remainingMillis(state, now)
        if (remaining > 0) {
            if (state != stored) repository.savePinLockoutState(state)
            return PinCheckResult.LockedOut(remaining)
        }
        if (repository.verifyPin(pin)) {
            repository.savePinLockoutState(PinLockoutState())
            return PinCheckResult.Success
        }
        val next = PinLockoutPolicy.onFailedAttempt(state, now)
        repository.savePinLockoutState(next)
        return PinCheckResult.Wrong(lockoutMillis = PinLockoutPolicy.remainingMillis(next, now))
    }
}

/** Remaining pause in ms (0 if none); re-anchors a pause interrupted by a reboot. */
class GetPinLockoutRemainingUseCase @Inject constructor(
    private val repository: SecurityRepository,
    private val clock: ElapsedClock,
) {
    suspend operator fun invoke(): Long {
        val now = clock.elapsedRealtime()
        val stored = repository.getPinLockoutState()
        val normalized = PinLockoutPolicy.normalize(stored, now)
        if (normalized != stored) repository.savePinLockoutState(normalized)
        return PinLockoutPolicy.remainingMillis(normalized, now)
    }
}

/** Biometric unlock proves the owner is present, so it clears the wrong-PIN counter too. */
class ResetPinLockoutUseCase @Inject constructor(private val repository: SecurityRepository) {
    suspend operator fun invoke() = repository.savePinLockoutState(PinLockoutState())
}

class SetBiometricEnabledUseCase @Inject constructor(private val repository: SecurityRepository) {
    suspend operator fun invoke(enabled: Boolean) = repository.setBiometricEnabled(enabled)
}

class SetAutoLockTimeoutUseCase @Inject constructor(private val repository: SecurityRepository) {
    suspend operator fun invoke(timeout: AutoLockTimeout) = repository.setAutoLockTimeout(timeout)
}
