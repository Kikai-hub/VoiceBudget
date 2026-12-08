package com.voicebudget.domain.repository

import com.voicebudget.domain.security.AutoLockTimeout
import com.voicebudget.domain.security.PinLockoutState
import kotlinx.coroutines.flow.Flow

interface SecurityRepository {
    fun isPinSet(): Flow<Boolean>
    fun isBiometricEnabled(): Flow<Boolean>
    fun autoLockTimeout(): Flow<AutoLockTimeout>

    suspend fun setPin(pin: String)
    suspend fun clearPin()
    suspend fun verifyPin(pin: String): Boolean
    suspend fun setBiometricEnabled(enabled: Boolean)
    suspend fun setAutoLockTimeout(timeout: AutoLockTimeout)

    /** Wrong-PIN counter and current pause; persisted so an app restart doesn't reset it. */
    suspend fun getPinLockoutState(): PinLockoutState
    suspend fun savePinLockoutState(state: PinLockoutState)
}
