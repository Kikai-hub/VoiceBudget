package com.voicebudget.presentation.security

import androidx.lifecycle.LifecycleOwner
import com.voicebudget.domain.security.AutoLockTimeout
import com.voicebudget.domain.security.ElapsedClock
import com.voicebudget.fakes.FakeSecurityRepository
import com.voicebudget.util.MainDispatcherRule
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppLockStateTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val owner: LifecycleOwner = mockk(relaxed = true)
    private var now = 1_000_000L
    private val clock = ElapsedClock { now }

    private suspend fun unlockedState(timeout: AutoLockTimeout, pin: String? = "1234"): Pair<AppLockState, FakeSecurityRepository> {
        val repository = FakeSecurityRepository(pin)
        repository.setAutoLockTimeout(timeout)
        return AppLockState(repository, clock) to repository
    }

    @Test
    fun `cold start locks when a PIN is set`() = runTest {
        val (state, _) = unlockedState(AutoLockTimeout.SECONDS_30)
        state.onStart(owner)
        runCurrent()
        assertEquals(true, state.isLocked.value)
    }

    @Test
    fun `returning within the timeout keeps the app unlocked`() = runTest {
        val (state, _) = unlockedState(AutoLockTimeout.MINUTE_1)
        state.onStart(owner); runCurrent(); state.unlock()
        state.onStop(owner)
        now += 59_000L
        state.onStart(owner); runCurrent()
        assertEquals(false, state.isLocked.value)
    }

    @Test
    fun `returning after the timeout locks synchronously`() = runTest {
        val (state, _) = unlockedState(AutoLockTimeout.MINUTE_1)
        state.onStart(owner); runCurrent(); state.unlock()
        state.onStop(owner)
        now += 60_000L
        state.onStart(owner) // no runCurrent: must already be locked before the first frame
        assertEquals(true, state.isLocked.value)
    }

    @Test
    fun `immediately locks on any return`() = runTest {
        val (state, _) = unlockedState(AutoLockTimeout.IMMEDIATELY)
        state.onStart(owner); runCurrent(); state.unlock()
        state.onStop(owner)
        now += 1L
        state.onStart(owner)
        assertEquals(true, state.isLocked.value)
    }

    @Test
    fun `changed timeout applies without restart`() = runTest {
        val (state, repository) = unlockedState(AutoLockTimeout.MINUTES_5)
        state.onStart(owner); runCurrent(); state.unlock()
        repository.setAutoLockTimeout(AutoLockTimeout.SECONDS_30); runCurrent()
        state.onStop(owner)
        now += 31_000L
        state.onStart(owner)
        assertEquals(true, state.isLocked.value)
    }

    @Test
    fun `no PIN never locks`() = runTest {
        val (state, _) = unlockedState(AutoLockTimeout.IMMEDIATELY, pin = null)
        state.onStart(owner); runCurrent()
        assertEquals(false, state.isLocked.value)
        state.onStop(owner)
        now += 10 * 60_000L
        state.onStart(owner); runCurrent()
        assertEquals(false, state.isLocked.value)
    }
}
