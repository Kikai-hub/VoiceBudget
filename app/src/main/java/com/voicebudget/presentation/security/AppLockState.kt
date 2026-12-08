package com.voicebudget.presentation.security

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.voicebudget.domain.repository.SecurityRepository
import com.voicebudget.domain.security.AutoLockTimeout
import com.voicebudget.domain.security.ElapsedClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Tracks whether the app should show the PIN/biometric lock screen: on cold start, and again
 * after returning from the background past the user's auto-lock timeout (Settings → Security;
 * 30 s by default, so brief backgrounding — a permission dialog, copying a number — doesn't
 * force a re-unlock every time). Time is measured on the monotonic clock, so changing the
 * system time doesn't extend the grace period.
 *
 * [isLocked] starts `null` ("still checking") rather than `false`, so callers can hold the UI on
 * a blank/loading frame until the PIN-set check resolves — defaulting to `false` would let a
 * locked user's financial data flash on screen for one frame before the lock screen appears.
 */
@Singleton
class AppLockState @Inject constructor(
    private val securityRepository: SecurityRepository,
    private val clock: ElapsedClock,
) : DefaultLifecycleObserver {

    private val _isLocked = MutableStateFlow<Boolean?>(null)
    val isLocked: StateFlow<Boolean?> = _isLocked

    private var backgroundedAt: Long? = null
    private val scope = CoroutineScope(Dispatchers.Main.immediate)

    // Latest settings, kept warm so returning from the background can lock synchronously in
    // onStart — before the first frame — instead of flashing content while DataStore is read.
    @Volatile private var pinSet: Boolean? = null
    @Volatile private var timeout: AutoLockTimeout = AutoLockTimeout.DEFAULT

    init {
        scope.launch { securityRepository.isPinSet().collect { pinSet = it } }
        scope.launch { securityRepository.autoLockTimeout().collect { timeout = it } }
    }

    override fun onStart(owner: LifecycleOwner) {
        val backgrounded = backgroundedAt
        if (backgrounded == null) {
            // Cold start: hold the UI until we know whether a PIN is set.
            _isLocked.value = null
            scope.launch { _isLocked.value = securityRepository.isPinSet().first() }
            return
        }
        val elapsed = clock.elapsedRealtime() - backgrounded
        if (elapsed < timeout.millis) return
        when (pinSet) {
            true -> _isLocked.value = true
            false -> Unit
            null -> {
                _isLocked.value = null
                scope.launch { _isLocked.value = securityRepository.isPinSet().first() }
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        backgroundedAt = clock.elapsedRealtime()
    }

    fun unlock() {
        _isLocked.value = false
    }
}
