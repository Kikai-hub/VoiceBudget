package com.voicebudget.domain.usecase

import com.voicebudget.domain.model.Category
import com.voicebudget.domain.model.Transaction
import com.voicebudget.domain.model.TransactionType
import com.voicebudget.fakes.FakeTransactionRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class GetYearSummaryUseCaseTest {

    private fun at(text: String) = LocalDateTime.parse(text).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun tx(type: TransactionType, amount: Double, date: String, category: Category = Category.FOOD, goalId: Long? = null) =
        Transaction(amount = amount, type = type, category = category, description = "", createdAt = at(date), goalId = goalId)

    @Test
    fun `New Year Eve and New Year Day land in different years`() = runTest {
        val repo = FakeTransactionRepository(
            listOf(
                tx(TransactionType.EXPENSE, 1000.0, "2026-12-31T23:59:59"),
                tx(TransactionType.EXPENSE, 2000.0, "2027-01-01T00:00:00"),
            ),
        )
        val y2026 = GetYearSummaryUseCase(repo)(2026).first()
        val y2027 = GetYearSummaryUseCase(repo)(2027).first()
        assertEquals(1000.0, y2026.totals.expense, 0.0)
        assertEquals(2000.0, y2027.totals.expense, 0.0)
        assertEquals(1000.0, y2027.previous.expense, 0.0)
        assertEquals(100, y2027.expenseChangePercent())
    }

    @Test
    fun `totals, savings and top category - goal contributions are not spending`() = runTest {
        val repo = FakeTransactionRepository(
            listOf(
                tx(TransactionType.INCOME, 120000.0, "2026-03-01T10:00:00", Category.SALARY),
                tx(TransactionType.EXPENSE, 3000.0, "2026-03-02T10:00:00", Category.CAFE),
                tx(TransactionType.EXPENSE, 5000.0, "2026-04-02T10:00:00", Category.FOOD),
                tx(TransactionType.EXPENSE, 50000.0, "2026-05-02T10:00:00", Category.SAVINGS, goalId = 1),
            ),
        )
        val summary = GetYearSummaryUseCase(repo)(2026).first()
        assertEquals(120000.0, summary.totals.income, 0.0)
        assertEquals(8000.0, summary.totals.expense, 0.0)
        assertEquals(112000.0, summary.totals.saved, 0.0)
        assertEquals(Category.FOOD, summary.topExpenseCategory)
        assertNull(summary.incomeChangePercent()) // nothing in 2025 to compare with
    }
}
