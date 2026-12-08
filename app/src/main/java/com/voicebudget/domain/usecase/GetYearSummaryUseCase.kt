package com.voicebudget.domain.usecase

import com.voicebudget.domain.model.Category
import com.voicebudget.domain.model.Transaction
import com.voicebudget.domain.model.TransactionType
import com.voicebudget.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneId
import javax.inject.Inject

data class YearTotals(val income: Double, val expense: Double) {
    val saved: Double get() = income - expense
    val isEmpty: Boolean get() = income == 0.0 && expense == 0.0
}

/**
 * One calendar year of the active wallet next to the year before it — the "year in review"
 * card. Income/expense only (goal contributions and transfers are moves, not spending).
 */
data class YearSummary(
    val year: Int,
    val totals: YearTotals,
    val previous: YearTotals,
    val topExpenseCategory: Category?,
) {
    /** Percent change vs the previous year; null when there is nothing to compare with. */
    fun incomeChangePercent(): Int? = changePercent(previous.income, totals.income)
    fun expenseChangePercent(): Int? = changePercent(previous.expense, totals.expense)

    private fun changePercent(before: Double, now: Double): Int? =
        if (before <= 0.0) null else Math.round((now - before) / before * 100).toInt()
}

class GetYearSummaryUseCase @Inject constructor(
    private val repository: TransactionRepository,
) {
    operator fun invoke(year: Int): Flow<YearSummary> = repository.getAll().map { transactions ->
        val byYear = transactions.groupBy { it.year() }
        val current = byYear[year].orEmpty()
        YearSummary(
            year = year,
            totals = current.totals(),
            previous = byYear[year - 1].orEmpty().totals(),
            topExpenseCategory = current
                .filter { it.type == TransactionType.EXPENSE && it.goalId == null }
                .groupBy { it.category }
                .maxByOrNull { (_, items) -> items.sumOf { it.amount } }
                ?.key,
        )
    }

    private fun Transaction.year(): Int = Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault()).year

    private fun List<Transaction>.totals() = YearTotals(
        income = filter { it.type == TransactionType.INCOME }.sumOf { it.amount },
        expense = filter { it.type == TransactionType.EXPENSE && it.goalId == null }.sumOf { it.amount },
    )
}
