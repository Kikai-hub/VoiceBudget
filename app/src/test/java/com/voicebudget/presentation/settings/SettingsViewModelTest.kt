package com.voicebudget.presentation.settings

import android.content.Context
import android.net.Uri
import app.cash.turbine.test
import com.voicebudget.R
import com.voicebudget.domain.model.Currency
import com.voicebudget.domain.model.ThemeMode
import com.voicebudget.domain.usecase.ClearAllDataUseCase
import com.voicebudget.domain.usecase.GetTransactionsUseCase
import com.voicebudget.domain.usecase.ImportTransactionsUseCase
import com.voicebudget.domain.usecase.ObserveExchangeRateLastUpdatedUseCase
import com.voicebudget.domain.usecase.ObserveSettingsUseCase
import com.voicebudget.domain.usecase.RefreshExchangeRatesUseCase
import com.voicebudget.domain.usecase.UpdateCurrencyUseCase
import com.voicebudget.domain.usecase.UpdateRecognitionLanguageUseCase
import com.voicebudget.domain.usecase.UpdateThemeModeUseCase
import com.voicebudget.fakes.FakeExchangeRateRepository
import com.voicebudget.fakes.FakeSettingsRepository
import com.voicebudget.fakes.FakeTransactionRepository
import com.voicebudget.fakes.FakeTransactionRunner
import com.voicebudget.util.MainDispatcherRule
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private fun fakeContext(): Context {
        val context: Context = mockk(relaxed = true)
        every { context.getString(R.string.msg_all_data_cleared) } returns "All data cleared."
        every { context.getString(R.string.msg_export_success) } returns "Exported successfully."
        every { context.getString(R.string.msg_export_failed, any()) } answers { "Export failed: ${secondArg<Array<Any?>>()[0]}" }
        every { context.getString(R.string.msg_import_success, any()) } answers { "Imported ${secondArg<Array<Any?>>()[0]} transactions." }
        every { context.getString(R.string.msg_import_failed, any()) } answers { "Import failed: ${secondArg<Array<Any?>>()[0]}" }
        return context
    }

    private fun buildViewModel(
        settingsRepository: FakeSettingsRepository = FakeSettingsRepository(),
        transactionRepository: FakeTransactionRepository = FakeTransactionRepository(),
        context: Context = fakeContext(),
    ): SettingsViewModel = SettingsViewModel(
        context,
        ObserveSettingsUseCase(settingsRepository),
        ObserveExchangeRateLastUpdatedUseCase(FakeExchangeRateRepository()),
        UpdateCurrencyUseCase(settingsRepository),
        UpdateThemeModeUseCase(settingsRepository),
        UpdateRecognitionLanguageUseCase(settingsRepository),
        ClearAllDataUseCase(transactionRepository),
        GetTransactionsUseCase(transactionRepository),
        ImportTransactionsUseCase(transactionRepository, FakeTransactionRunner()),
        RefreshExchangeRatesUseCase(FakeExchangeRateRepository()),
        object : com.voicebudget.domain.repository.BackupRepository {
            override suspend fun exportTo(output: java.io.OutputStream) = com.voicebudget.domain.repository.BackupSummary(0, 0)
            override suspend fun restoreFrom(input: java.io.InputStream) = com.voicebudget.domain.repository.BackupSummary(0, 0)
        },
        com.voicebudget.domain.usecase.UpdatePreferOfflineRecognitionUseCase(settingsRepository),
    )

    @Test
    fun `setCurrency updates settings state`() = runTest {
        val viewModel = buildViewModel()

        viewModel.uiState.test {
            skipItems(1)
            awaitItem()
            viewModel.setCurrency(Currency.USD)
            assertEquals(Currency.USD, awaitItem().settings.currency)
        }
    }

    @Test
    fun `setThemeMode updates settings state`() = runTest {
        val viewModel = buildViewModel()

        viewModel.uiState.test {
            skipItems(1)
            awaitItem()
            viewModel.setThemeMode(ThemeMode.DARK)
            assertEquals(ThemeMode.DARK, awaitItem().settings.themeMode)
        }
    }

    @Test
    fun `clearAllData empties the transaction repository and reports a message`() = runTest {
        val transactionRepository = FakeTransactionRepository()
        val viewModel = buildViewModel(transactionRepository = transactionRepository)

        viewModel.message.test {
            assertEquals(null, awaitItem())
            viewModel.clearAllData()
            assertEquals("All data cleared.", awaitItem())
        }
    }

    @Test
    fun `export failure surfaces a message when the output stream cannot be opened`() = runTest {
        val context: Context = fakeContext()
        val uri: Uri = mockk(relaxed = true)
        every { context.contentResolver.openOutputStream(uri) } returns null
        val viewModel = buildViewModel(context = context)

        viewModel.message.test {
            assertEquals(null, awaitItem())
            viewModel.exportToCsv(uri)
            assertTrue(awaitItem()!!.startsWith("Export failed"))
        }
    }

    @Test
    fun `export for a year writes only that year with a UTF-8 BOM`() = runTest {
        fun at(date: String) = java.time.LocalDateTime.parse(date).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        val repository = FakeTransactionRepository(
            listOf(
                com.voicebudget.domain.model.Transaction(amount = 100.0, type = com.voicebudget.domain.model.TransactionType.EXPENSE, category = com.voicebudget.domain.model.Category.CAFE, description = "old", createdAt = at("2025-12-31T23:00:00")),
                com.voicebudget.domain.model.Transaction(amount = 200.0, type = com.voicebudget.domain.model.TransactionType.EXPENSE, category = com.voicebudget.domain.model.Category.CAFE, description = "new", createdAt = at("2026-01-01T01:00:00")),
            ),
        )
        val context: Context = fakeContext()
        val uri: Uri = mockk(relaxed = true)
        val out = java.io.ByteArrayOutputStream()
        every { context.contentResolver.openOutputStream(uri) } returns out
        val viewModel = buildViewModel(transactionRepository = repository, context = context)

        viewModel.message.test {
            assertEquals(null, awaitItem())
            viewModel.exportToCsv(uri, year = 2026)
            assertEquals("Exported successfully.", awaitItem())
        }
        val text = out.toByteArray().toString(Charsets.UTF_8)
        assertTrue(text.startsWith("\uFEFF"))
        assertTrue(text.contains(",new,"))
        assertTrue(!text.contains(",old,"))
    }
}
