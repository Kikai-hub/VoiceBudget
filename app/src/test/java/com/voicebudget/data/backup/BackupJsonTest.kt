package com.voicebudget.data.backup

import com.voicebudget.data.database.CategoryBudgetLimitEntity
import com.voicebudget.data.database.CustomCategoryEntity
import com.voicebudget.data.database.FinancialGoalEntity
import com.voicebudget.data.database.RecurringTransactionEntity
import com.voicebudget.data.database.TransactionEntity
import com.voicebudget.data.database.WalletEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupJsonTest {

    private val snapshot = BackupSnapshot(
        wallets = listOf(
            WalletEntity(id = 1, name = "Основной", currency = "RUB", createdAt = 10, orderIndex = 0),
            WalletEntity(id = 2, name = "Travel", currency = "EUR", createdAt = 20, orderIndex = 1),
        ),
        transactions = listOf(
            TransactionEntity(id = 5, amount = 1500.5, type = "EXPENSE", category = "CAFE", description = "Обед, \"Пушкин\"\nс коллегами", createdAt = 100, walletId = 1),
            TransactionEntity(id = 6, amount = 300.0, type = "EXPENSE", category = "OTHER_EXPENSE", description = "", createdAt = 101, walletId = 2, customCategoryId = 3),
            TransactionEntity(id = 7, amount = 1000.0, type = "EXPENSE", category = "SAVINGS", description = "Отпуск", createdAt = 102, walletId = 1, goalId = 4),
            TransactionEntity(id = 8, amount = 50.0, type = "TRANSFER", category = "TRANSFER", description = "", createdAt = 103, walletId = 1, transferGroupId = "g1", transferDirection = "OUT"),
        ),
        goals = listOf(FinancialGoalEntity(id = 4, name = "Отпуск", targetAmount = 100000.0, targetYear = 2027, targetMonth = 7, createdAt = 50, savedAmount = 1000.0, walletId = 1)),
        customCategories = listOf(CustomCategoryEntity(id = 3, name = "Кот", type = "EXPENSE", icon = "PETS", color = 0xFF00AA00)),
        budgetLimits = listOf(CategoryBudgetLimitEntity(id = 9, category = "CAFE", monthlyLimit = 5000.0, walletId = 1)),
        recurring = listOf(RecurringTransactionEntity(id = 11, amount = 299.0, type = "EXPENSE", category = "ENTERTAINMENT", description = "Music", walletId = 1, frequency = "MONTHLY", startDate = 1, nextRunAt = 2, endDate = null, active = true)),
    )

    @Test
    fun `round trip keeps every table, id and reference`() {
        val decoded = BackupJson.decode(BackupJson.encode(snapshot, createdAt = 123))
        assertEquals(snapshot, decoded)
    }

    private fun assertInvalid(text: String) {
        assertTrue(runCatching { BackupJson.decode(text) }.exceptionOrNull() is InvalidBackupException)
    }

    @Test
    fun `foreign or broken files are rejected`() {
        assertInvalid("not json")
        assertInvalid("""{"format":"something-else","version":1}""")
        assertInvalid("""{"format":"voicebudget-backup","version":99,"wallets":[]}""")
        assertInvalid("""{"format":"voicebudget-backup","version":1,"wallets":[]}""") // no wallets
    }

    @Test
    fun `broken references are rejected as a whole`() {
        val orphan = snapshot.copy(transactions = snapshot.transactions + TransactionEntity(id = 99, amount = 1.0, type = "EXPENSE", category = "CAFE", description = "", createdAt = 1, walletId = 42))
        assertInvalid(BackupJson.encode(orphan, 0))
    }

    @Test
    fun `invalid enum or amount is rejected`() {
        val badCategory = snapshot.copy(transactions = listOf(snapshot.transactions[0].copy(category = "NOPE")))
        assertInvalid(BackupJson.encode(badCategory, 0))
        val negative = snapshot.copy(transactions = listOf(snapshot.transactions[0].copy(amount = -5.0)))
        assertInvalid(BackupJson.encode(negative, 0))
    }
}
