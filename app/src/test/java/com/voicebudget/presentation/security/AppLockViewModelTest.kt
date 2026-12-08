package com.voicebudget.presentation.security

import com.voicebudget.domain.security.ElapsedClock
import com.voicebudget.domain.usecase.GetPinLockoutRemainingUseCase
import com.voicebudget.domain.usecase.ObserveSecuritySettingsUseCase
import com.voicebudget.domain.usecase.ResetPinLockoutUseCase
import com.voicebudget.domain.usecase.SetBiometricEnabledUseCase
import com.voicebudget.domain.usecase.VerifyPinUseCase
import com.voicebudget.fakes.FakeSecurityRepository
import com.voicebudget.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppLockViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeSecurityRepository(pin = "1234")
    private val appLockState by lazy { AppLockState(repository, ElapsedClock { 0L }) }

    private fun TestScope.buildViewModel(): AppLockViewModel {
        // Virtual time drives both delay() and the "monotonic" clock.
        val clock = ElapsedClock { testScheduler.currentTime + 1_000_000L }
        return AppLockViewModel(
            appLockState,
            VerifyPinUseCase(repository, clock),
            GetPinLockoutRemainingUseCase(repository, clock),
            ResetPinLockoutUseCase(repository),
            SetBiometricEnabledUseCase(repository),
            clock,
            ObserveSecuritySettingsUseCase(repository),
        )
    }

    private fun TestScope.enterWrongPin(viewModel: AppLockViewModel) {
        viewModel.onPinChange("0000")
        runCurrent()
    }

    @Test
    fun `correct PIN unlocks`() = runTest {
        val viewModel = buildViewModel()
        runCurrent()
        viewModel.onPinChange("1234")
        runCurrent()
        assertEquals(false, appLockState.isLocked.value)
        assertEquals("", viewModel.pin.value) // next lock must start empty
    }

    @Test
    fun `fifth wrong PIN disables input and counts down 30 seconds`() = runTest {
        val viewModel = buildViewModel()
        runCurrent()
        repeat(5) { enterWrongPin(viewModel) }
        assertEquals(30L, viewModel.lockoutSecondsLeft.value)

        viewModel.onPinChange("1")
        assertEquals("", viewModel.pin.value)

        advanceTimeBy(10_000L)
        runCurrent()
        assertEquals(20L, viewModel.lockoutSecondsLeft.value)

        advanceTimeBy(20_000L)
        runCurrent()
        assertEquals(0L, viewModel.lockoutSecondsLeft.value)
        assertFalse(viewModel.error.value)

        viewModel.onPinChange("1234")
        runCurrent()
        assertEquals(false, appLockState.isLocked.value)
    }

    @Test
    fun `pause persisted by a previous session is shown on open`() = runTest {
        val first = buildViewModel()
        runCurrent()
        repeat(5) { enterWrongPin(first) }

        val reopened = buildViewModel()
        runCurrent()
        assertTrue(reopened.lockoutSecondsLeft.value in 29L..30L)
    }

    @Test
    fun `biometric unlock resets the wrong-PIN counter`() = runTest {
        val viewModel = buildViewModel()
        runCurrent()
        repeat(3) { enterWrongPin(viewModel) }
        viewModel.onBiometricSuccess()
        runCurrent()
        assertEquals(0, repository.lockoutState.failedAttempts)
        assertEquals(false, appLockState.isLocked.value)
    }
}
