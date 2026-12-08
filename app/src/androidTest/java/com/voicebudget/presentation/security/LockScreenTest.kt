package com.voicebudget.presentation.security

import android.os.SystemClock
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.voicebudget.domain.repository.SecurityRepository
import com.voicebudget.domain.security.AutoLockTimeout
import com.voicebudget.domain.security.ElapsedClock
import com.voicebudget.domain.security.PinLockoutState
import com.voicebudget.domain.usecase.GetPinLockoutRemainingUseCase
import com.voicebudget.domain.usecase.ObserveSecuritySettingsUseCase
import com.voicebudget.domain.usecase.ResetPinLockoutUseCase
import com.voicebudget.domain.usecase.SetBiometricEnabledUseCase
import com.voicebudget.domain.usecase.VerifyPinUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LockScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private class InMemorySecurityRepository : SecurityRepository {
        private val pin = MutableStateFlow<String?>("1234")
        var lockout = PinLockoutState()
        override fun isPinSet(): Flow<Boolean> = pin.map { it != null }
        override fun isBiometricEnabled(): Flow<Boolean> = MutableStateFlow(false)
        override fun autoLockTimeout(): Flow<AutoLockTimeout> = MutableStateFlow(AutoLockTimeout.DEFAULT)
        override suspend fun setPin(pin: String) { this.pin.value = pin }
        override suspend fun clearPin() { pin.value = null }
        override suspend fun verifyPin(pin: String) = this.pin.value == pin
        override suspend fun setBiometricEnabled(enabled: Boolean) = Unit
        override suspend fun setAutoLockTimeout(timeout: AutoLockTimeout) = Unit
        override suspend fun getPinLockoutState() = lockout
        override suspend fun savePinLockoutState(state: PinLockoutState) { lockout = state }
    }

    private fun buildViewModel(repository: InMemorySecurityRepository): Pair<AppLockViewModel, AppLockState> {
        val clock = ElapsedClock { SystemClock.elapsedRealtime() }
        lateinit var result: Pair<AppLockViewModel, AppLockState>
        // AppLockState touches Dispatchers.Main — create it on the main thread.
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val state = AppLockState(repository, clock)
            result = AppLockViewModel(
                state,
                VerifyPinUseCase(repository, clock),
                GetPinLockoutRemainingUseCase(repository, clock),
                ResetPinLockoutUseCase(repository),
                SetBiometricEnabledUseCase(repository),
                clock,
                ObserveSecuritySettingsUseCase(repository),
            ) to state
        }
        return result
    }

    private fun enterPin(pin: String) {
        compose.onNode(hasSetTextAction()).performTextReplacement(pin)
        compose.waitForIdle()
    }

    @Test
    fun wrongPinShowsErrorAndCorrectPinUnlocks() {
        val (viewModel, state) = buildViewModel(InMemorySecurityRepository())
        compose.setContent { LockScreen(viewModel) }

        enterPin("0000")
        compose.waitUntil(5_000) {
            viewModel.error.value
        }

        enterPin("1234")
        compose.waitUntil(5_000) { state.isLocked.value == false }
        assertEquals(false, state.isLocked.value)
    }

    @Test
    fun fiveWrongPinsDisableInputAndShowCountdown() {
        val repository = InMemorySecurityRepository()
        val (viewModel, _) = buildViewModel(repository)
        compose.setContent { LockScreen(viewModel) }

        listOf("0000", "1111", "2222", "3333", "5555").forEach { wrong ->
            enterPin(wrong)
            compose.waitUntil(5_000) { viewModel.pin.value.isEmpty() }
            compose.waitForIdle() // let the cleared field recompose before the next input
        }

        assertEquals("attempts counted", 5, repository.lockout.failedAttempts)
        compose.waitUntil(5_000) { viewModel.lockoutSecondsLeft.value > 0 }
        // Countdown "0:2x" is shown (language-independent check).
        compose.waitUntil(5_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasText("0:", substring = true)).fetchSemanticsNodes().isNotEmpty()
        }
        // A disabled TextField exposes no SetText action: typing is impossible during the pause.
        compose.onAllNodes(hasSetTextAction()).assertCountEquals(0)
        assertEquals(5, repository.lockout.failedAttempts)
    }

    @Test
    fun pinFieldIsEnabledWithoutLockout() {
        val (viewModel, _) = buildViewModel(InMemorySecurityRepository())
        compose.setContent { LockScreen(viewModel) }
        compose.onNode(hasSetTextAction()).assertIsEnabled()
    }
}
