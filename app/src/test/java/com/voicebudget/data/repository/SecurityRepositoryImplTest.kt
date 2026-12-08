package com.voicebudget.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.voicebudget.domain.security.PinLockoutState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SecurityRepositoryImplTest {

    @get:Rule
    val tmp = TemporaryFolder()

    /** In-memory DataStore for logic tests that write repeatedly. */
    private class InMemoryDataStore : DataStore<Preferences> {
        private val state = MutableStateFlow(emptyPreferences())
        private val mutex = Mutex()
        override val data: Flow<Preferences> = state
        override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
            mutex.withLock { transform(state.value).also { state.value = it } }
    }

    /**
     * Opens the preferences file in a fresh file-backed DataStore, like a new app process would.
     * Only one write per file here: on a Windows host JVM DataStore can't replace an existing
     * file (File.renameTo doesn't overwrite there); Android and Linux CI are unaffected.
     */
    private fun <T> withFileRepository(file: File, block: suspend (SecurityRepositoryImpl) -> T): T {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(scope = scope) { file }
            return runBlocking { block(SecurityRepositoryImpl(dataStore)) }
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `verifyPin accepts the right PIN only`() = runTest {
        val repo = SecurityRepositoryImpl(InMemoryDataStore())
        repo.setPin("4321")
        assertTrue(repo.verifyPin("4321"))
        assertFalse(repo.verifyPin("4320"))
    }

    @Test
    fun `lockout state persists across process restarts`() {
        val file = File(tmp.root, "lockout.preferences_pb")
        val saved = PinLockoutState(failedAttempts = 6, lockoutStartedAt = 12_345L, lockoutDurationMillis = 60_000L)
        withFileRepository(file) { it.savePinLockoutState(saved) }
        val loaded = withFileRepository(file) { it.getPinLockoutState() }
        assertEquals(saved, loaded)
    }

    @Test
    fun `setting or clearing the PIN resets the lockout`() = runTest {
        val repo = SecurityRepositoryImpl(InMemoryDataStore())
        repo.savePinLockoutState(PinLockoutState(5, 1L, 30_000L))
        repo.setPin("1111")
        assertEquals(PinLockoutState(), repo.getPinLockoutState())
        repo.savePinLockoutState(PinLockoutState(5, 1L, 30_000L))
        repo.clearPin()
        assertEquals(PinLockoutState(), repo.getPinLockoutState())
    }
}
