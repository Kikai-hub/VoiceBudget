package com.voicebudget.presentation.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.voicebudget.R
import com.voicebudget.domain.model.Category
import com.voicebudget.domain.model.CustomCategory
import com.voicebudget.domain.model.Transaction
import com.voicebudget.domain.model.TransactionType
import com.voicebudget.presentation.components.EmptyState
import com.voicebudget.presentation.components.TransactionEditorDialog
import com.voicebudget.presentation.components.TransactionItem
import com.voicebudget.presentation.components.categoryLabel
import com.voicebudget.presentation.theme.VoiceBudgetTheme

@Composable
fun TransactionsScreen(
    modifier: Modifier = Modifier,
    viewModel: TransactionsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    TransactionsContent(
        uiState = uiState,
        onCategorySelected = viewModel::setCategoryFilter,
        onDateRangeSelected = viewModel::setDateRangeFilter,
        onStartEditing = viewModel::startEditing,
        onSaveEdit = viewModel::saveEdit,
        onCancelEditing = viewModel::cancelEditing,
        onDelete = viewModel::delete,
        onUndoDelete = viewModel::undoDelete,
        onCommitDelete = viewModel::commitPendingDeletion,
        modifier = modifier,
    )
}

@Composable
private fun TransactionsContent(
    uiState: TransactionsUiState,
    onCategorySelected: (Category?) -> Unit,
    onDateRangeSelected: (DateRangeFilter) -> Unit,
    onStartEditing: (Transaction) -> Unit,
    onSaveEdit: (Transaction) -> Unit,
    onCancelEditing: () -> Unit,
    onDelete: (Transaction) -> Unit,
    onUndoDelete: () -> Unit = {},
    onCommitDelete: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val deletedMessage = stringResource(R.string.transaction_deleted)
    val undoLabel = stringResource(R.string.action_undo)
    val currentOnUndo by rememberUpdatedState(onUndoDelete)
    val currentOnCommit by rememberUpdatedState(onCommitDelete)

    // Undo instead of a confirm dialog: delete is one gesture, and a mistake is one tap to revert.
    LaunchedEffect(uiState.pendingDeletion?.id) {
        if (uiState.pendingDeletion == null) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = deletedMessage,
            actionLabel = undoLabel,
            withDismissAction = true,
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) currentOnUndo() else currentOnCommit()
    }
    // Leaving the screen with the snackbar still up commits the delete.
    DisposableEffect(Unit) { onDispose { currentOnCommit() } }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            FilterRow(
                filters = uiState.filters,
                onCategorySelected = onCategorySelected,
                onDateRangeSelected = onDateRangeSelected,
            )

            if (uiState.transactions.isEmpty()) {
                EmptyState(message = stringResource(R.string.transactions_empty_filtered))
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(uiState.transactions, key = { it.id }) { transaction ->
                        SwipeToDeleteItem(onDelete = { onDelete(transaction) }) {
                            TransactionItem(
                                transaction = transaction,
                                currencySymbol = uiState.currencySymbol,
                                customCategories = uiState.customCategories,
                                onClick = onStartEditing,
                                // The trash button stays as the non-gesture alternative to swiping.
                                onDelete = onDelete,
                            )
                        }
                    }
                }
            }
        }
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }

    uiState.editingTransaction?.let { editing ->
        EditTransactionDialog(
            transaction = editing,
            customCategories = uiState.customCategories,
            onSave = onSaveEdit,
            onDismiss = onCancelEditing,
        )
    }
}

@Composable
private fun SwipeToDeleteItem(onDelete: () -> Unit, content: @Composable () -> Unit) {
    val currentOnDelete by rememberUpdatedState(onDelete)
    // Plain remember, not rememberSwipeToDismissBoxState(): that one is saveable, so after Undo the
    // row would be restored with its saved "dismissed" value and SwipeToDismissBox would call
    // onDismiss again, deleting the row a second time.
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }
    SwipeToDismissBox(
        state = state,
        onDismiss = { currentOnDelete() },
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(MaterialTheme.shapes.medium)
                    .background(MaterialTheme.colorScheme.error)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onError,
                )
            }
        },
    ) { content() }
}

@Composable
private fun FilterRow(
    filters: TransactionFilters,
    onCategorySelected: (Category?) -> Unit,
    onDateRangeSelected: (DateRangeFilter) -> Unit,
) {
    var categoryMenuExpanded by remember { mutableStateOf(false) }
    var dateMenuExpanded by remember { mutableStateOf(false) }

    Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Box {
            FilterChip(
                selected = filters.category != null,
                onClick = { categoryMenuExpanded = true },
                label = { Text(filters.category?.let { categoryLabel(it) } ?: stringResource(R.string.category_all)) },
            )
            DropdownMenu(expanded = categoryMenuExpanded, onDismissRequest = { categoryMenuExpanded = false }) {
                DropdownMenuItem(text = { Text(stringResource(R.string.category_all)) }, onClick = {
                    onCategorySelected(null)
                    categoryMenuExpanded = false
                })
                Category.entries.forEach { category ->
                    DropdownMenuItem(text = { Text(categoryLabel(category)) }, onClick = {
                        onCategorySelected(category)
                        categoryMenuExpanded = false
                    })
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        Box {
            FilterChip(
                selected = filters.dateRange != DateRangeFilter.ALL_TIME,
                onClick = { dateMenuExpanded = true },
                label = { Text(dateRangeLabel(filters.dateRange)) },
            )
            DropdownMenu(expanded = dateMenuExpanded, onDismissRequest = { dateMenuExpanded = false }) {
                DateRangeFilter.entries.forEach { range ->
                    DropdownMenuItem(text = { Text(dateRangeLabel(range)) }, onClick = {
                        onDateRangeSelected(range)
                        dateMenuExpanded = false
                    })
                }
            }
        }
    }
}

@Composable
private fun dateRangeLabel(range: DateRangeFilter): String = stringResource(
    when (range) {
        DateRangeFilter.ALL_TIME -> R.string.date_range_all_time
        DateRangeFilter.THIS_MONTH -> R.string.this_month
        DateRangeFilter.LAST_MONTH -> R.string.date_range_last_month
        DateRangeFilter.LAST_7_DAYS -> R.string.date_range_last_7_days
    },
)

@Composable
private fun EditTransactionDialog(
    transaction: Transaction,
    customCategories: List<CustomCategory>,
    onSave: (Transaction) -> Unit,
    onDismiss: () -> Unit,
) {
    var amountText by remember(transaction.id) { mutableStateOf(transaction.amount.toPlainString()) }
    var type by remember(transaction.id) { mutableStateOf(transaction.type) }
    var category by remember(transaction.id) { mutableStateOf(transaction.category) }
    var customCategoryId by remember(transaction.id) { mutableStateOf(transaction.customCategoryId) }
    var description by remember(transaction.id) { mutableStateOf(transaction.description) }

    TransactionEditorDialog(
        title = stringResource(R.string.edit_transaction_title),
        amountText = amountText,
        type = type,
        category = category,
        description = description,
        customCategoryId = customCategoryId,
        customCategories = customCategories,
        onAmountChange = { amountText = it },
        onTypeChange = { newType ->
            type = newType
            category = Category.other(newType)
            customCategoryId = null
        },
        onCategoryChange = { category = it },
        onCustomCategoryChange = { customCategoryId = it },
        onDescriptionChange = { description = it },
        onConfirm = {
            val amount = amountText.replace(',', '.').toDoubleOrNull()
            if (amount != null && amount > 0.0) {
                onSave(
                    transaction.copy(
                        amount = amount,
                        type = type,
                        category = category,
                        description = description,
                        customCategoryId = customCategoryId,
                    ),
                )
            }
        },
        onDismiss = onDismiss,
    )
}

private fun Double.toPlainString(): String =
    if (this == Math.floor(this)) toLong().toString() else toString()

private val sampleTransactionsList = listOf(
    Transaction(id = 1, amount = 350.0, type = TransactionType.EXPENSE, category = Category.CAFE, description = "Coffee", createdAt = System.currentTimeMillis()),
    Transaction(id = 2, amount = 850.0, type = TransactionType.EXPENSE, category = Category.TRANSPORT, description = "Taxi", createdAt = System.currentTimeMillis()),
    Transaction(id = 3, amount = 120000.0, type = TransactionType.INCOME, category = Category.SALARY, description = "Salary", createdAt = System.currentTimeMillis()),
)

@Preview(showBackground = true)
@Composable
private fun TransactionsScreenPreview() {
    VoiceBudgetTheme {
        TransactionsContent(
            uiState = TransactionsUiState(isLoading = false, transactions = sampleTransactionsList),
            onCategorySelected = {},
            onDateRangeSelected = {},
            onStartEditing = {},
            onSaveEdit = {},
            onCancelEditing = {},
            onDelete = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun TransactionsScreenEmptyPreview() {
    VoiceBudgetTheme {
        TransactionsContent(
            uiState = TransactionsUiState(isLoading = false),
            onCategorySelected = {},
            onDateRangeSelected = {},
            onStartEditing = {},
            onSaveEdit = {},
            onCancelEditing = {},
            onDelete = {},
        )
    }
}
