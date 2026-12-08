package com.voicebudget.presentation.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voicebudget.domain.model.CategoryAmount
import com.voicebudget.domain.model.MonthlyTrendPoint
import com.voicebudget.domain.usecase.GetCategoryBreakdownUseCase
import com.voicebudget.domain.usecase.GetMonthlyTrendUseCase
import com.voicebudget.domain.usecase.GetYearSummaryUseCase
import com.voicebudget.domain.usecase.ObserveSettingsUseCase
import com.voicebudget.domain.usecase.YearSummary
import com.voicebudget.domain.usecase.toEpochMillis
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import javax.inject.Inject

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    getCategoryBreakdownUseCase: GetCategoryBreakdownUseCase,
    getMonthlyTrendUseCase: GetMonthlyTrendUseCase,
    getYearSummaryUseCase: GetYearSummaryUseCase,
    observeSettingsUseCase: ObserveSettingsUseCase,
) : ViewModel() {

    private val selectedMonth = MutableStateFlow(YearMonth.now())

    private data class PeriodData(
        val month: YearMonth,
        val breakdown: List<CategoryAmount>,
        val trend: List<MonthlyTrendPoint>,
        val year: YearSummary,
    )

    // The year card follows the selected month, so paging back past January shows last year's totals.
    @OptIn(ExperimentalCoroutinesApi::class)
    private val periodData = selectedMonth.flatMapLatest { month ->
        val referenceMillis = month.toEpochMillis()
        combine(
            getCategoryBreakdownUseCase(referenceTimeMillis = referenceMillis),
            getMonthlyTrendUseCase(referenceTimeMillis = referenceMillis),
            getYearSummaryUseCase(month.year),
        ) { breakdown, trend, year -> PeriodData(month, breakdown, trend, year) }
    }

    val uiState: StateFlow<StatisticsUiState> = combine(
        periodData,
        observeSettingsUseCase(),
    ) { data, settings ->
        StatisticsUiState(
            isLoading = false,
            categoryBreakdown = data.breakdown,
            monthlyTrend = data.trend,
            currencySymbol = settings.currency.symbol,
            selectedMonth = data.month,
            canGoToNextMonth = data.month.isBefore(YearMonth.now()),
            yearSummary = data.year,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatisticsUiState())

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
