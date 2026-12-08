package com.voicebudget.presentation.settings

import android.content.Context
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import com.voicebudget.R
import androidx.lifecycle.viewModelScope
import com.voicebudget.data.csv.CsvTooLargeException
import com.voicebudget.data.csv.LimitedInputStream
import com.voicebudget.data.csv.MAX_CSV_IMPORT_BYTES
import com.voicebudget.data.csv.TransactionCsv
import com.voicebudget.domain.model.Currency
import com.voicebudget.presentation.components.categoryLabel
import com.voicebudget.domain.model.ThemeMode
import com.voicebudget.domain.usecase.ClearAllDataUseCase
import com.voicebudget.domain.usecase.GetTransactionsUseCase
import com.voicebudget.domain.usecase.ImportTransactionsUseCase
import com.voicebudget.data.backup.InvalidBackupException
import com.voicebudget.domain.repository.BackupRepository
import com.voicebudget.domain.usecase.ObserveExchangeRateLastUpdatedUseCase
import com.voicebudget.domain.usecase.ObserveSettingsUseCase
import com.voicebudget.domain.usecase.RefreshExchangeRatesUseCase
import com.voicebudget.domain.usecase.UpdateCurrencyUseCase
import com.voicebudget.domain.usecase.UpdateRecognitionLanguageUseCase
import com.voicebudget.domain.usecase.UpdatePreferOfflineRecognitionUseCase
import com.voicebudget.domain.usecase.UpdateThemeModeUseCase
import com.voicebudget.utils.withAppLocale
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    observeSettingsUseCase: ObserveSettingsUseCase,
    observeExchangeRateLastUpdatedUseCase: ObserveExchangeRateLastUpdatedUseCase,
    private val updateCurrencyUseCase: UpdateCurrencyUseCase,
    private val updateThemeModeUseCase: UpdateThemeModeUseCase,
    private val updateRecognitionLanguageUseCase: UpdateRecognitionLanguageUseCase,
    private val clearAllDataUseCase: ClearAllDataUseCase,
    private val getTransactionsUseCase: GetTransactionsUseCase,
    private val importTransactionsUseCase: ImportTransactionsUseCase,
    private val refreshExchangeRatesUseCase: RefreshExchangeRatesUseCase,
    private val backupRepository: BackupRepository,
    private val updatePreferOfflineRecognitionUseCase: UpdatePreferOfflineRecognitionUseCase,
) : ViewModel() {

    private val _isRefreshingRates = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        observeSettingsUseCase(),
        observeExchangeRateLastUpdatedUseCase(),
        _isRefreshingRates,
    ) { settings, ratesUpdatedAt, isRefreshing ->
        SettingsUiState(
            isLoading = false,
            settings = settings,
            exchangeRateUpdatedAt = ratesUpdatedAt,
            isRefreshingRates = isRefreshing,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun refreshExchangeRates() {
        viewModelScope.launch {
            _isRefreshingRates.value = true
            val result = refreshExchangeRatesUseCase()
            _isRefreshingRates.value = false
            if (result.isFailure) {
                _message.value = context.withAppLocale().getString(R.string.msg_exchange_rate_refresh_failed)
            }
        }
    }

    fun setCurrency(currency: Currency) {
        viewModelScope.launch { updateCurrencyUseCase(currency) }
    }

    fun setPreferOfflineRecognition(enabled: Boolean) {
        viewModelScope.launch { updatePreferOfflineRecognitionUseCase(enabled) }
    }

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch { updateThemeModeUseCase(themeMode) }
    }

    fun setRecognitionLanguage(languageTag: String) {
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(languageTag))
        viewModelScope.launch { updateRecognitionLanguageUseCase(languageTag) }
    }

    fun clearAllData() {
        viewModelScope.launch {
            clearAllDataUseCase()
            _message.value = context.withAppLocale().getString(R.string.msg_all_data_cleared)
        }
    }

    /** Years that have transactions, newest first — offered as CSV export periods. */
    val exportYears: StateFlow<List<Int>> = getTransactionsUseCase()
        .map { list -> list.map { java.time.Instant.ofEpochMilli(it.createdAt).atZone(java.time.ZoneId.systemDefault()).year }.distinct().sortedDescending() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** [year] null = all time. */
    fun exportToCsv(uri: Uri, year: Int? = null) {
        viewModelScope.launch {
            runCatching {
                val transactions = getTransactionsUseCase().first().filter { transaction ->
                    year == null ||
                        java.time.Instant.ofEpochMilli(transaction.createdAt).atZone(java.time.ZoneId.systemDefault()).year == year
                }
                val localizedContext = context.withAppLocale()
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri)
                        ?: error("Could not open file for writing")
                    output.bufferedWriter(Charsets.UTF_8).use { writer ->
                        // BOM so Excel opens non-Latin text (e.g. Cyrillic) as UTF-8.
                        writer.write(UTF8_BOM)
                        TransactionCsv.write(writer, transactions) { category -> categoryLabel(localizedContext, category) }
                    }
                }
            }.onSuccess {
                _message.value = context.withAppLocale().getString(R.string.msg_export_success)
            }.onFailure {
                _message.value = context.withAppLocale().getString(R.string.msg_export_failed, it.message.toString())
            }
        }
    }

    fun importFromCsv(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val parsed = withContext(Dispatchers.IO) {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: error("Could not open file for reading")
                    LimitedInputStream(input, MAX_CSV_IMPORT_BYTES).reader(Charsets.UTF_8).use { TransactionCsv.parse(it) }
                }
                val localizedContext = context.withAppLocale()
                importTransactionsUseCase(parsed.transactions, parsed.invalidRows) { transaction ->
                    transaction.description.ifBlank { categoryLabel(localizedContext, transaction.category) }
                }
            }.onSuccess { report ->
                val localized = context.withAppLocale()
                _message.value = if (report.duplicates == 0 && report.invalid == 0) {
                    localized.getString(R.string.msg_import_success, report.imported)
                } else {
                    localized.getString(R.string.msg_import_report, report.imported, report.duplicates, report.invalid)
                }
            }.onFailure {
                val localized = context.withAppLocale()
                _message.value = if (it is CsvTooLargeException) {
                    localized.getString(R.string.msg_import_too_large)
                } else {
                    localized.getString(R.string.msg_import_failed, it.message.toString())
                }
            }
        }
    }

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val output = withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri) }
                    ?: error("Could not open file for writing")
                backupRepository.exportTo(output)
            }.onSuccess { summary ->
                _message.value = context.withAppLocale()
                    .getString(R.string.msg_backup_saved, summary.wallets, summary.transactions)
            }.onFailure {
                _message.value = context.withAppLocale().getString(R.string.msg_backup_failed, it.message.toString())
            }
        }
    }

    /** Replaces all data with the backup — the screen asks for confirmation first. */
    fun restoreBackup(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val input = withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri) }
                    ?: error("Could not open file for reading")
                backupRepository.restoreFrom(input)
            }.onSuccess { summary ->
                _message.value = context.withAppLocale()
                    .getString(R.string.msg_backup_restored, summary.wallets, summary.transactions)
            }.onFailure {
                val localized = context.withAppLocale()
                _message.value = when (it) {
                    is InvalidBackupException -> localized.getString(R.string.msg_backup_invalid)
                    is CsvTooLargeException -> localized.getString(R.string.msg_backup_too_large)
                    else -> localized.getString(R.string.msg_backup_failed, it.message.toString())
                }
            }
        }
    }

    fun consumeMessage() {
        _message.value = null
    }
}
private const val UTF8_BOM = "\uFEFF"
