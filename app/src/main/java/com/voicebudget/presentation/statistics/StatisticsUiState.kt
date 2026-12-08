package com.voicebudget.presentation.statistics

import com.voicebudget.domain.model.CategoryAmount
import com.voicebudget.domain.model.MonthlyTrendPoint
import com.voicebudget.domain.usecase.YearSummary
import java.time.YearMonth

data class StatisticsUiState(
    val isLoading: Boolean = true,
    val categoryBreakdown: List<CategoryAmount> = emptyList(),
    val monthlyTrend: List<MonthlyTrendPoint> = emptyList(),
    val currencySymbol: String = "₽",
    val selectedMonth: YearMonth = YearMonth.now(),
    val canGoToNextMonth: Boolean = false,
    val yearSummary: YearSummary? = null,
)
