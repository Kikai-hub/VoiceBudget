package com.voicebudget.presentation.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voicebudget.domain.model.Category
import com.voicebudget.domain.model.Transaction
import com.voicebudget.domain.usecase.DeleteTransactionUseCase
import com.voicebudget.domain.usecase.GetTransactionsUseCase
import com.voicebudget.domain.usecase.ObserveCustomCategoriesUseCase
import com.voicebudget.domain.usecase.ObserveSettingsUseCase
import com.voicebudget.domain.usecase.UpdateTransactionUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    getTransactionsUseCase: GetTransactionsUseCase,
    observeSettingsUseCase: ObserveSettingsUseCase,
    observeCustomCategoriesUseCase: ObserveCustomCategoriesUseCase,
    private val updateTransactionUseCase: UpdateTransactionUseCase,
    private val deleteTransactionUseCase: DeleteTransactionUseCase,
) : ViewModel() {

    private val filters = MutableStateFlow(TransactionFilters())
    private val editingTransaction = MutableStateFlow<Transaction?>(null)

    /**
     * Deleted but not yet committed: hidden from the list while the undo snackbar is up. Deleting
     * for real only on commit avoids having to re-create the row (and undo goal contributions or
     * transfer pairs) when the user taps Undo.
     */
    private val pendingDeletion = MutableStateFlow<Transaction?>(null)

    val uiState: StateFlow<TransactionsUiState> = combine(
        getTransactionsUseCase(),
        filters,
        editingTransaction,
        observeSettingsUseCase(),
        observeCustomCategoriesUseCase(),
        pendingDeletion,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val transactions = values[0] as List<Transaction>
        val currentFilters = values[1] as TransactionFilters
        val editing = values[2] as Transaction?
        val settings = values[3] as com.voicebudget.domain.model.AppSettings
        @Suppress("UNCHECKED_CAST")
        val customCategories = values[4] as List<com.voicebudget.domain.model.CustomCategory>
        val pending = values[5] as Transaction?
        val range = currentFilters.dateRange.toTimeRange()
        val filtered = transactions.filter { transaction ->
            transaction.id != pending?.id &&
                (currentFilters.category == null || transaction.category == currentFilters.category) &&
                (range == null || transaction.createdAt in range)
        }
        TransactionsUiState(
            isLoading = false,
            transactions = filtered,
            filters = currentFilters,
            editingTransaction = editing,
            currencySymbol = settings.currency.symbol,
            customCategories = customCategories,
            pendingDeletion = pending,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TransactionsUiState())

    fun setCategoryFilter(category: Category?) {
        filters.update { it.copy(category = category) }
    }

    fun setDateRangeFilter(range: DateRangeFilter) {
        filters.update { it.copy(dateRange = range) }
    }

    fun startEditing(transaction: Transaction) {
        editingTransaction.value = transaction
    }

    fun cancelEditing() {
        editingTransaction.value = null
    }

    fun saveEdit(updated: Transaction) {
        viewModelScope.launch {
            updateTransactionUseCase(updated)
            editingTransaction.value = null
        }
    }

    /** Hides [transaction] at once; it is deleted for real by [commitPendingDeletion]. */
    fun delete(transaction: Transaction) {
        commitPendingDeletion()
        pendingDeletion.value = transaction
    }

    fun undoDelete() {
        pendingDeletion.value = null
    }

    fun commitPendingDeletion() {
        val transaction = pendingDeletion.value ?: return
        pendingDeletion.value = null
        // Also called from onCleared(), when viewModelScope is already cancelled: UNDISPATCHED runs
        // the body right away and NonCancellable lets the delete finish instead of being dropped.
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) { deleteTransactionUseCase(transaction) }
        }
    }

    override fun onCleared() {
        commitPendingDeletion()
        super.onCleared()
    }
}
