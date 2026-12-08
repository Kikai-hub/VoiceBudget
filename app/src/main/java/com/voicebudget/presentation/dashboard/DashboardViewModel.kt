package com.voicebudget.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voicebudget.domain.usecase.ContributeToGoalUseCase
import com.voicebudget.domain.usecase.GetCombinedBalanceUseCase
import com.voicebudget.domain.usecase.GetFinancialAdviceUseCase
import com.voicebudget.domain.usecase.GetGoalsWithStrategyUseCase
import com.voicebudget.domain.usecase.GetMonthlySummaryUseCase
import com.voicebudget.domain.usecase.GetRunningBalanceUseCase
import com.voicebudget.domain.usecase.GetTransactionsUseCase
import com.voicebudget.domain.usecase.ObserveCustomCategoriesUseCase
import com.voicebudget.domain.usecase.ObserveSettingsUseCase
import com.voicebudget.domain.usecase.ObserveWalletsUseCase
import com.voicebudget.domain.usecase.toEpochMillis
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

private const val RECENT_TRANSACTIONS_LIMIT = 5
private const val TOP_ADVICE_LIMIT = 3

@HiltViewModel
class DashboardViewModel @Inject constructor(
    getMonthlySummaryUseCase: GetMonthlySummaryUseCase,
    getRunningBalanceUseCase: GetRunningBalanceUseCase,
    getTransactionsUseCase: GetTransactionsUseCase,
    getFinancialAdviceUseCase: GetFinancialAdviceUseCase,
    getGoalsWithStrategyUseCase: GetGoalsWithStrategyUseCase,
    observeSettingsUseCase: ObserveSettingsUseCase,
    observeCustomCategoriesUseCase: ObserveCustomCategoriesUseCase,
    getCombinedBalanceUseCase: GetCombinedBalanceUseCase,
    observeWalletsUseCase: ObserveWalletsUseCase,
    private val contributeToGoalUseCase: ContributeToGoalUseCase,
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(YearMonth.now())

    @OptIn(ExperimentalCoroutinesApi::class)
    private val monthlyData = selectedMonth.flatMapLatest { month ->
        val referenceMillis = month.toEpochMillis()
        combine(
            getMonthlySummaryUseCase(referenceMillis),
            getRunningBalanceUseCase(referenceMillis),
        ) { summary, balance -> MonthlyData(month, summary, balance) }
    }

    val uiState: StateFlow<DashboardUiState> = combine(
        combine(
            monthlyData,
            getTransactionsUseCase().map { it.take(RECENT_TRANSACTIONS_LIMIT) },
            getFinancialAdviceUseCase().map { advice ->
                advice.filterNot { it.dismissed }.take(TOP_ADVICE_LIMIT)
            },
            getGoalsWithStrategyUseCase(),
        ) { monthly, recent, topAdvice, goals -> DashboardCore(monthly, recent, topAdvice, goals) },
        observeSettingsUseCase(),
        observeCustomCategoriesUseCase(),
        getCombinedBalanceUseCase(),
        observeWalletsUseCase().map { it.size },
    ) { core, settings, customCategories, combinedBalance, walletCount ->
        DashboardUiState(
            isLoading = false,
            summary = core.monthly.summary,
            runningBalance = core.monthly.balance,
            selectedMonth = core.monthly.month,
            canGoToNextMonth = core.monthly.month.isBefore(YearMonth.now()),
            recentTransactions = core.recentTransactions,
            topAdvice = core.topAdvice,
            goals = core.goals,
            currencySymbol = settings.currency.symbol,
            customCategories = customCategories,
            combinedBalance = combinedBalance,
            walletCount = walletCount,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUiState())

    fun contributeToGoal(goalId: Long, amount: Double) {
        viewModelScope.launch { contributeToGoalUseCase(goalId, amount) }
    }

    fun selectPreviousMonth() {
        selectedMonth.value = selectedMonth.value.minusMonths(1)
    }

    fun selectCurrentMonth() {
        selectedMonth.value = YearMonth.now()
    }

    fun selectNextMonth() {
        val next = selectedMonth.value.plusMonths(1)
        if (!next.isAfter(YearMonth.now())) {
            selectedMonth.value = next
        }
    }
}

private data class MonthlyData(
    val month: YearMonth,
    val summary: com.voicebudget.domain.model.MonthlySummary,
    val balance: Double,
)

private data class DashboardCore(
    val monthly: MonthlyData,
    val recentTransactions: List<com.voicebudget.domain.model.Transaction>,
    val topAdvice: List<com.voicebudget.domain.advisor.FinancialAdvice>,
    val goals: List<com.voicebudget.domain.goals.GoalWithStrategy>,
)
