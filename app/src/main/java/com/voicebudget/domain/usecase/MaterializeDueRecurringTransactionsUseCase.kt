package com.voicebudget.domain.usecase

import com.voicebudget.domain.model.RecurrenceFrequency
import com.voicebudget.domain.model.RecurringTransaction
import com.voicebudget.domain.model.Transaction
import com.voicebudget.domain.repository.RecurringTransactionRepository
import com.voicebudget.domain.repository.TransactionRepository
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import javax.inject.Inject

/**
 * Turns every due recurring rule into real transactions, catching up on missed occurrences
 * (e.g. the app wasn't opened for a while) up to [MAX_CATCH_UP_OCCURRENCES] per rule so a
 * long-neglected rule can't generate an unbounded backlog.
 *
 * Occurrence n is always computed from the rule's start (start + n periods), never from the
 * previous occurrence: a monthly rule starting Jan 31 runs Feb 28, Mar 31, Apr 30… instead of
 * drifting to the 28th forever after February. Nothing is created after [RecurringTransaction.endDate].
 */
class MaterializeDueRecurringTransactionsUseCase @Inject constructor(
    private val recurringTransactionRepository: RecurringTransactionRepository,
    private val transactionRepository: TransactionRepository,
) {
    suspend operator fun invoke(nowMillis: Long = System.currentTimeMillis()) {
        recurringTransactionRepository.getDue(nowMillis).forEach { rule -> materializeOne(rule, nowMillis) }
    }

    private suspend fun materializeOne(rule: RecurringTransaction, nowMillis: Long) {
        val start = Instant.ofEpochMilli(rule.startDate).atZone(ZoneId.systemDefault())
        var index = occurrenceIndexOf(rule.nextRunAt, start, rule.frequency)
        var nextRunAt = occurrence(start, rule.frequency, index)
        var created = 0
        while (
            nextRunAt <= nowMillis &&
            created < MAX_CATCH_UP_OCCURRENCES &&
            (rule.endDate == null || nextRunAt <= rule.endDate)
        ) {
            transactionRepository.addToWallet(
                Transaction(
                    amount = rule.amount,
                    type = rule.type,
                    category = rule.category,
                    customCategoryId = rule.customCategoryId,
                    description = rule.description,
                    createdAt = nextRunAt,
                ),
                rule.walletId,
            )
            index++
            nextRunAt = occurrence(start, rule.frequency, index)
            created++
        }
        val stillActive = rule.active && (rule.endDate == null || nextRunAt <= rule.endDate)
        recurringTransactionRepository.update(rule.copy(nextRunAt = nextRunAt, active = stillActive))
    }

    /** First occurrence index whose time is >= [nextRunAt] (rules saved by older versions may hold a drifted date). */
    private fun occurrenceIndexOf(nextRunAt: Long, start: ZonedDateTime, frequency: RecurrenceFrequency): Long {
        if (nextRunAt <= start.toInstant().toEpochMilli()) return 0
        // Jump close to the answer, then step — avoids looping over years of daily rules.
        val approxPeriodMillis = when (frequency) {
            RecurrenceFrequency.DAILY -> DAY_MILLIS
            RecurrenceFrequency.WEEKLY -> 7 * DAY_MILLIS
            RecurrenceFrequency.MONTHLY -> 28 * DAY_MILLIS
        }
        var index = ((nextRunAt - start.toInstant().toEpochMilli()) / approxPeriodMillis - 2).coerceAtLeast(0)
        while (occurrence(start, frequency, index) > nextRunAt && index > 0) index--
        while (occurrence(start, frequency, index) < nextRunAt) index++
        return index
    }

    private fun occurrence(start: ZonedDateTime, frequency: RecurrenceFrequency, index: Long): Long {
        val zoned = when (frequency) {
            RecurrenceFrequency.DAILY -> start.plusDays(index)
            RecurrenceFrequency.WEEKLY -> start.plusWeeks(index)
            RecurrenceFrequency.MONTHLY -> start.plusMonths(index)
        }
        return zoned.toInstant().toEpochMilli()
    }

    private companion object {
        const val MAX_CATCH_UP_OCCURRENCES = 36
        const val DAY_MILLIS = 24L * 60 * 60 * 1000
    }
}
