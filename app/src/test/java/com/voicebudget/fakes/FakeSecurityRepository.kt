package com.voicebudget.fakes

import com.voicebudget.domain.repository.SecurityRepository
import com.voicebudget.domain.security.AutoLockTimeout
import com.voicebudget.domain.security.PinLockoutState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeSecurityRepository(pin: String? = null) : SecurityRepository {
    private val pin = MutableStateFlow(pin)
    private val biometric = MutableStateFlow(false)
    private val timeout = MutableStateFlow(AutoLockTimeout.DEFAULT)
    var lockoutState = PinLockoutState()
    var verifyCalls = 0
        private set

    override fun isPinSet(): Flow<Boolean> = pin.map { it != null }
    override fun isBiometricEnabled(): Flow<Boolean> = biometric
    override fun autoLockTimeout(): Flow<AutoLockTimeout> = timeout

    override suspend fun setPin(pin: String) {
        this.pin.value = pin
        lockoutState = PinLockoutState()
    }

    override suspend fun clearPin() {
        pin.value = null
        lockoutState = PinLockoutState()
    }

    override suspend fun verifyPin(pin: String): Boolean {
        verifyCalls++
        return this.pin.value == pin
    }

    override suspend fun setBiometricEnabled(enabled: Boolean) {
        biometric.value = enabled
    }

    override suspend fun setAutoLockTimeout(timeout: AutoLockTimeout) {
        this.timeout.value = timeout
    }

    override suspend fun getPinLockoutState(): PinLockoutState = lockoutState

    override suspend fun savePinLockoutState(state: PinLockoutState) {
        lockoutState = state
    }
}
