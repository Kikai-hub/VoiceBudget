package com.voicebudget.domain.usecase

import com.voicebudget.domain.security.ElapsedClock
import com.voicebudget.domain.security.PinLockoutState
import com.voicebudget.fakes.FakeSecurityRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class VerifyPinUseCaseTest {

    private var now = 100_000L
    private val clock = ElapsedClock { now }
    private val repository = FakeSecurityRepository(pin = "1234")
    private val verify = VerifyPinUseCase(repository, clock)

    @Test
    fun `correct PIN succeeds and resets the counter`() = runTest {
        repeat(3) { verify("0000") }
        assertEquals(PinCheckResult.Success, verify("1234"))
        assertEquals(PinLockoutState(), repository.lockoutState)
    }

    @Test
    fun `fifth wrong PIN starts a 30 second pause`() = runTest {
        repeat(4) { assertEquals(PinCheckResult.Wrong(0L), verify("0000")) }
        assertEquals(PinCheckResult.Wrong(30_000L), verify("0000"))
    }

    @Test
    fun `during a pause even the correct PIN is not checked`() = runTest {
        repeat(5) { verify("0000") }
        val callsBefore = repository.verifyCalls
        now += 10_000L
        assertEquals(PinCheckResult.LockedOut(20_000L), verify("1234"))
        assertEquals(callsBefore, repository.verifyCalls)
    }

    @Test
    fun `after the pause the next wrong PIN escalates to one minute`() = runTest {
        repeat(5) { verify("0000") }
        now += 30_000L
        assertEquals(PinCheckResult.Wrong(60_000L), verify("0000"))
    }

    @Test
    fun `counter survives a restart - new use case instance reads persisted state`() = runTest {
        repeat(5) { verify("0000") }
        val afterRestart = VerifyPinUseCase(repository, clock)
        assertEquals(PinCheckResult.LockedOut(30_000L), afterRestart("1234"))
    }

    @Test
    fun `remaining-time use case re-anchors a pause after reboot`() = runTest {
        repeat(5) { verify("0000") }
        now = 5_000L // elapsedRealtime restarted from zero
        val remaining = GetPinLockoutRemainingUseCase(repository, clock)()
        assertEquals(30_000L, remaining)
        assertEquals(5_000L, repository.lockoutState.lockoutStartedAt)
    }

    @Test
    fun `reset clears the counter`() = runTest {
        repeat(5) { verify("0000") }
        ResetPinLockoutUseCase(repository)()
        assertEquals(PinCheckResult.Success, verify("1234"))
    }
}
