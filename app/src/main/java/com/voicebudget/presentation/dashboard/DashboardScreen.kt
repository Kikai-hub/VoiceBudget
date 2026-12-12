package com.voicebudget.presentation.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.voicebudget.domain.goals.GoalWithStrategy
import com.voicebudget.domain.model.Category
import com.voicebudget.domain.model.MonthlySummary
import com.voicebudget.domain.model.Transaction
import com.voicebudget.domain.model.TransactionType
import com.voicebudget.presentation.components.AnimatedAmountText
import com.voicebudget.presentation.components.EmptyState
import com.voicebudget.presentation.components.GoalContributionDialog
import com.voicebudget.presentation.components.LoadingState
import com.voicebudget.presentation.components.MonthNavigator
import com.voicebudget.presentation.components.TransactionItem
import com.voicebudget.presentation.theme.AmountHeroStyle
import com.voicebudget.presentation.theme.HeroCardShape
import com.voicebudget.presentation.theme.PillShape
import com.voicebudget.presentation.theme.VoiceBudgetColors
import com.voicebudget.presentation.theme.VoiceBudgetTheme
import com.voicebudget.presentation.theme.tabular
import com.voicebudget.utils.formatAmount

@Composable
fun DashboardScreen(
    onNavigateToAdvisor: () -> Unit = {},
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    var showContributionDialog by remember { mutableStateOf(false) }

    DashboardContent(
        uiState = uiState,
        onNavigateToAdvisor = onNavigateToAdvisor,
        onSetAsideClick = { showContributionDialog = true },
        onPreviousMonth = viewModel::selectPreviousMonth,
        onNextMonth = viewModel::selectNextMonth,
        onCurrentMonth = viewModel::selectCurrentMonth,
        modifier = modifier,
    )

    if (showContributionDialog) {
        GoalContributionDialog(
            goals = uiState.goals.map { it.goal },
            onConfirm = { goalId, amount ->
                viewModel.contributeToGoal(goalId, amount)
                showContributionDialog = false
            },
            onDismiss = { showContributionDialog = false },
        )
    }
}

@Composable
private fun DashboardContent(
    uiState: DashboardUiState,
    onNavigateToAdvisor: () -> Unit = {},
    onSetAsideClick: () -> Unit = {},
    onPreviousMonth: () -> Unit = {},
    onNextMonth: () -> Unit = {},
    onCurrentMonth: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    if (uiState.isLoading) {
        LoadingState(modifier = modifier)
        return
    }

    // Bottom padding clears the stacked mic + manual-entry FABs so the last rows stay readable.
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = FabStackClearance),
    ) {
        item {
            SummaryCard(
                selectedMonth = uiState.selectedMonth,
                canGoToNextMonth = uiState.canGoToNextMonth,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onCurrentMonth = onCurrentMonth,
                income = uiState.summary.totalIncome,
                expense = uiState.summary.totalExpense,
                balance = uiState.runningBalance,
                currencySymbol = uiState.currencySymbol,
                combinedBalance = uiState.combinedBalance?.takeIf { uiState.walletCount > 1 },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
            )
        }

        if (uiState.goals.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.goals_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(onClick = onSetAsideClick) {
                        Icon(Icons.Filled.Savings, contentDescription = null)
                        Text(stringResource(R.string.goals_set_aside))
                    }
                }
            }
            items(uiState.goals, key = { "goal_${it.goal.id}" }) { goal ->
                DashboardGoalRow(
                    item = goal,
                    currencySymbol = uiState.currencySymbol,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }

        if (uiState.topAdvice.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.advisor_section_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(onClick = onNavigateToAdvisor) {
                        Text(stringResource(R.string.advisor_view_all))
                    }
                }
            }
            items(uiState.topAdvice, key = { "advice_${it.id}" }) { advice ->
                DashboardAdviceCard(
                    advice = advice,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        }

        item {
            Text(
                text = stringResource(R.string.dashboard_recent_transactions),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }

        if (uiState.recentTransactions.isEmpty()) {
            item {
                EmptyState(message = stringResource(R.string.dashboard_empty))
            }
        } else {
            items(uiState.recentTransactions, key = { it.id }) { transaction ->
                Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                    TransactionItem(
                        transaction = transaction,
                        currencySymbol = uiState.currencySymbol,
                        customCategories = uiState.customCategories,
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardGoalRow(
    item: GoalWithStrategy,
    currencySymbol: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = item.goal.name,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${item.strategy.progressPercent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            LinearProgressIndicator(
                progress = { item.strategy.progressPercent / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
            )
            Text(
                text = stringResource(
                    R.string.goals_saved_of_target,
                    formatAmount(item.strategy.savedAmount, currencySymbol),
                    formatAmount(item.goal.targetAmount, currencySymbol),
                    item.strategy.progressPercent,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
    }
}

@Composable
private fun DashboardAdviceCard(
    advice: com.voicebudget.domain.advisor.FinancialAdvice,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = com.voicebudget.presentation.advisor.adviceIcon(advice.icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = advice.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                Text(
                    text = advice.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                    maxLines = 2,
                )
            }
        }
    }
}

@Composable
private fun SummaryCard(
    selectedMonth: java.time.YearMonth,
    canGoToNextMonth: Boolean,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onCurrentMonth: () -> Unit,
    income: Double,
    expense: Double,
    balance: Double,
    currencySymbol: String,
    combinedBalance: com.voicebudget.domain.usecase.CombinedBalance?,
    modifier: Modifier = Modifier,
) {
    val colors = VoiceBudgetColors.current
    Box(
        modifier = modifier
            .clip(HeroCardShape)
            .background(colors.heroGradient)
            .padding(20.dp),
    ) {
        Column {
            MonthNavigator(
                month = selectedMonth,
                canGoNext = canGoToNextMonth,
                onPrevious = onPreviousMonth,
                onNext = onNextMonth,
                onCurrent = onCurrentMonth,
                contentColor = colors.onHero,
            )
            Text(
                text = stringResource(R.string.balance),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onHeroMuted,
                modifier = Modifier.padding(top = 4.dp),
            )
            AnimatedAmountText(
                amount = balance,
                currencySymbol = currencySymbol,
                style = AmountHeroStyle,
                color = colors.onHero,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatPill(
                    icon = Icons.Filled.ArrowUpward,
                    label = stringResource(R.string.income),
                    amount = income,
                    currencySymbol = currencySymbol,
                )
                StatPill(
                    icon = Icons.Filled.ArrowDownward,
                    label = stringResource(R.string.expenses),
                    amount = expense,
                    currencySymbol = currencySymbol,
                )
            }
            if (combinedBalance != null) {
                Text(
                    text = "${stringResource(R.string.dashboard_combined_balance_label)}: " +
                        formatAmount(combinedBalance.amount, combinedBalance.currency.symbol),
                    style = MaterialTheme.typography.bodyMedium.tabular(),
                    color = colors.onHeroMuted,
                    modifier = Modifier.padding(top = 12.dp),
                )
                if (combinedBalance.hasUnavailableConversion) {
                    Text(
                        text = stringResource(R.string.dashboard_combined_balance_unavailable),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onHeroMuted,
                    )
                }
            }
        }
    }
}

@Composable
private fun StatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    amount: Double,
    currencySymbol: String,
) {
    val colors = VoiceBudgetColors.current
    Row(
        modifier = Modifier
            .clip(PillShape)
            .background(colors.onHeroPill)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = colors.onHero, modifier = Modifier.padding(end = 6.dp))
        Column {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onHeroMuted)
            AnimatedAmountText(
                amount = amount,
                currencySymbol = currencySymbol,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onHero,
            )
        }
    }
}

private val sampleDashboardTransactions = listOf(
    Transaction(id = 1, amount = 350.0, type = TransactionType.EXPENSE, category = Category.CAFE, description = "Coffee", createdAt = System.currentTimeMillis()),
    Transaction(id = 2, amount = 850.0, type = TransactionType.EXPENSE, category = Category.TRANSPORT, description = "Taxi", createdAt = System.currentTimeMillis()),
    Transaction(id = 3, amount = 120000.0, type = TransactionType.INCOME, category = Category.SALARY, description = "Salary", createdAt = System.currentTimeMillis()),
)

@Preview(showBackground = true)
@Composable
private fun DashboardScreenPreview() {
    VoiceBudgetTheme {
        DashboardContent(
            uiState = DashboardUiState(
                isLoading = false,
                summary = MonthlySummary(totalIncome = 120000.0, totalExpense = 1200.0),
                recentTransactions = sampleDashboardTransactions,
            ),
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun DashboardScreenEmptyPreview() {
    VoiceBudgetTheme {
        DashboardContent(uiState = DashboardUiState(isLoading = false))
    }
}

/** Height of the mic (64dp) + manual (48dp) FAB stack with spacing and margin. */
private val FabStackClearance = 160.dp
