package com.voicebudget.domain.usecase

import com.voicebudget.domain.model.Category
import com.voicebudget.domain.model.RecurrenceFrequency
import com.voicebudget.domain.model.RecurringTransaction
import com.voicebudget.domain.model.TransactionType
import com.voicebudget.domain.repository.RecurringTransactionRepository
import com.voicebudget.fakes.FakeTransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class MaterializeDueRecurringTransactionsUseCaseTest {

    private class FakeRecurringRepository(rule: RecurringTransaction) : RecurringTransactionRepository {
        val rules = MutableStateFlow(listOf(rule))
        override fun observeForActiveWallet(): Flow<List<RecurringTransaction>> = rules
        override suspend fun create(recurring: RecurringTransaction): Long = 0
        override suspend fun update(recurring: RecurringTransaction) {
            rules.value = rules.value.map { if (it.id == recurring.id) recurring else it }
        }
        override suspend fun delete(recurring: RecurringTransaction) = Unit
        override suspend fun getDue(nowMillis: Long) = rules.value.filter { it.active && it.nextRunAt <= nowMillis }
        val rule get() = rules.value.single()
    }

    private fun millis(date: String, time: String = "10:00"): Long =
        LocalDateTime.parse("${date}T$time").atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun dateOf(millis: Long): LocalDate = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate()

    private fun rule(start: String, frequency: RecurrenceFrequency, nextRunAt: Long = millis(start), endDate: Long? = null) =
        RecurringTransaction(
            id = 1,
            amount = 500.0,
            type = TransactionType.EXPENSE,
            category = Category.UTILITIES,
            description = "Sub",
            walletId = 1,
            frequency = frequency,
            startDate = millis(start),
            nextRunAt = nextRunAt,
            endDate = endDate,
        )

    private suspend fun run(rule: RecurringTransaction, now: Long): Pair<List<LocalDate>, FakeRecurringRepository> {
        val recurring = FakeRecurringRepository(rule)
        val transactions = FakeTransactionRepository()
        MaterializeDueRecurringTransactionsUseCase(recurring, transactions)(now)
        return transactions.getAll().first().map { dateOf(it.createdAt) }.sorted() to recurring
    }

    @Test
    fun `daily rule crosses New Year without gaps or duplicates`() = runTest {
        val (dates, repo) = run(rule("2026-12-30", RecurrenceFrequency.DAILY), now = millis("2027-01-02", "12:00"))
        assertEquals(
            listOf("2026-12-30", "2026-12-31", "2027-01-01", "2027-01-02").map(LocalDate::parse),
            dates,
        )
        assertEquals(LocalDate.parse("2027-01-03"), dateOf(repo.rule.nextRunAt))
    }

    @Test
    fun `monthly rule on the 31st keeps month ends instead of drifting to the 28th`() = runTest {
        val (dates, _) = run(rule("2026-10-31", RecurrenceFrequency.MONTHLY), now = millis("2027-03-31", "12:00"))
        assertEquals(
            listOf("2026-10-31", "2026-11-30", "2026-12-31", "2027-01-31", "2027-02-28", "2027-03-31").map(LocalDate::parse),
            dates,
        )
    }

    @Test
    fun `rule saved with a drifted date by an old version continues on the right schedule`() = runTest {
        // Old code advanced Jan 31 -> Feb 28 -> Mar 28; next run must be Mar 31, not Mar 28.
        val drifted = rule("2027-01-31", RecurrenceFrequency.MONTHLY, nextRunAt = millis("2027-03-28"))
        val (dates, repo) = run(drifted, now = millis("2027-04-01"))
        assertEquals(listOf(LocalDate.parse("2027-03-31")), dates)
        assertEquals(LocalDate.parse("2027-04-30"), dateOf(repo.rule.nextRunAt))
    }

    @Test
    fun `nothing is created after the end date even when catching up`() = runTest {
        val r = rule("2026-12-29", RecurrenceFrequency.DAILY, endDate = millis("2026-12-31", "23:59"))
        val (dates, repo) = run(r, now = millis("2027-01-10"))
        assertEquals(listOf("2026-12-29", "2026-12-30", "2026-12-31").map(LocalDate::parse), dates)
        assertFalse(repo.rule.active)
    }

    @Test
    fun `weekly rule spans the year boundary`() = runTest {
        val (dates, _) = run(rule("2026-12-24", RecurrenceFrequency.WEEKLY), now = millis("2027-01-08", "12:00"))
        assertEquals(listOf("2026-12-24", "2026-12-31", "2027-01-07").map(LocalDate::parse), dates)
    }
}
