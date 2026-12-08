package com.voicebudget.presentation.security

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voicebudget.domain.security.ElapsedClock
import com.voicebudget.domain.usecase.GetPinLockoutRemainingUseCase
import com.voicebudget.domain.usecase.ObserveSecuritySettingsUseCase
import com.voicebudget.domain.usecase.PinCheckResult
import com.voicebudget.domain.usecase.ResetPinLockoutUseCase
import com.voicebudget.domain.usecase.SetBiometricEnabledUseCase
import com.voicebudget.domain.usecase.VerifyPinUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

const val PIN_LENGTH = 4

@HiltViewModel
class AppLockViewModel @Inject constructor(
    private val appLockState: AppLockState,
    private val verifyPinUseCase: VerifyPinUseCase,
    private val getPinLockoutRemainingUseCase: GetPinLockoutRemainingUseCase,
    private val resetPinLockoutUseCase: ResetPinLockoutUseCase,
    private val setBiometricEnabledUseCase: SetBiometricEnabledUseCase,
    private val clock: ElapsedClock,
    observeSecuritySettingsUseCase: ObserveSecuritySettingsUseCase,
) : ViewModel() {

    val isBiometricEnabled: StateFlow<Boolean> = observeSecuritySettingsUseCase()
        .map { it.isBiometricEnabled }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _pin = MutableStateFlow("")
    val pin: StateFlow<String> = _pin.asStateFlow()

    private val _error = MutableStateFlow(false)
    val error: StateFlow<Boolean> = _error.asStateFlow()

    /** Seconds left in the current wrong-PIN pause; 0 when input is allowed. */
    private val _lockoutSecondsLeft = MutableStateFlow(0L)
    val lockoutSecondsLeft: StateFlow<Long> = _lockoutSecondsLeft.asStateFlow()

    private var countdownJob: Job? = null
    private var checking = false

    init {
        viewModelScope.launch {
            startCountdown(getPinLockoutRemainingUseCase())
        }
    }

    fun onPinChange(value: String) {
        if (_lockoutSecondsLeft.value > 0 || checking) return
        if (value.length > PIN_LENGTH || value.any { !it.isDigit() }) return
        _error.value = false
        _pin.value = value
        if (value.length == PIN_LENGTH) tryUnlock()
    }

    fun onBiometricSuccess() {
        viewModelScope.launch {
            _pin.value = ""
            _error.value = false
            resetPinLockoutUseCase()
            appLockState.unlock()
        }
    }

    /** New fingerprint/face enrolled since setup: the key is gone, biometrics off until re-enabled. */
    fun onBiometricInvalidated() {
        viewModelScope.launch { setBiometricEnabledUseCase(false) }
    }

    private fun tryUnlock() {
        checking = true
        viewModelScope.launch {
            when (val result = verifyPinUseCase(_pin.value)) {
                PinCheckResult.Success -> {
                    // The ViewModel outlives the lock screen (activity-scoped): clear the PIN so the
                    // next lock starts with an empty field.
                    _pin.value = ""
                    _error.value = false
                    appLockState.unlock()
                }
                is PinCheckResult.Wrong -> {
                    _error.value = true
                    _pin.value = ""
                    startCountdown(result.lockoutMillis)
                }
                is PinCheckResult.LockedOut -> {
                    _pin.value = ""
                    startCountdown(result.remainingMillis)
                }
            }
            checking = false
        }
    }

    private fun startCountdown(remainingMillis: Long) {
        countdownJob?.cancel()
        if (remainingMillis <= 0) {
            _lockoutSecondsLeft.value = 0
            return
        }
        val endsAt = clock.elapsedRealtime() + remainingMillis
        countdownJob = viewModelScope.launch {
            while (true) {
                val left = endsAt - clock.elapsedRealtime()
                if (left <= 0) break
                _lockoutSecondsLeft.value = (left + 999) / 1000
                delay(minOf(left, 1_000L))
            }
            _lockoutSecondsLeft.value = 0
            _error.value = false
        }
    }
}
