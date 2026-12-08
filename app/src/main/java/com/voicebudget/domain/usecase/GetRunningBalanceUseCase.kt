package com.voicebudget.domain.usecase

import com.voicebudget.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/**
 * Real balance of the active wallet as of the end of the reference month: every transaction
 * ever recorded up to that point (including goal contributions and transfers), not just the
 * reference month's. Unlike [com.voicebudget.domain.model.MonthlySummary.balance], this carries
 * forward across months instead of resetting each month.
 */
class GetRunningBalanceUseCase @Inject constructor(
    private val repository: TransactionRepository,
) {
    operator fun invoke(referenceTimeMillis: Long = System.currentTimeMillis()): Flow<Double> {
        val referenceMonth = referenceTimeMillis.toYearMonth()
        return repository.getAll().map { transactions ->
            transactions
                .filter { it.createdAt.toYearMonth() <= referenceMonth }
                .sumOf { it.signedAmount() }
        }
    }
}
