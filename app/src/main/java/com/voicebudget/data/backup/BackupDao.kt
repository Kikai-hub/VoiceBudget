package com.voicebudget.data.backup

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.voicebudget.data.database.CategoryBudgetLimitEntity
import com.voicebudget.data.database.CustomCategoryEntity
import com.voicebudget.data.database.FinancialGoalEntity
import com.voicebudget.data.database.RecurringTransactionEntity
import com.voicebudget.data.database.TransactionEntity
import com.voicebudget.data.database.WalletEntity

/** Whole-table reads and writes for full backup/restore; ids are kept so cross-table references survive. */
@Dao
interface BackupDao {
    @Query("SELECT * FROM wallets") suspend fun wallets(): List<WalletEntity>
    @Query("SELECT * FROM transactions") suspend fun transactions(): List<TransactionEntity>
    @Query("SELECT * FROM financial_goals") suspend fun goals(): List<FinancialGoalEntity>
    @Query("SELECT * FROM custom_categories") suspend fun customCategories(): List<CustomCategoryEntity>
    @Query("SELECT * FROM category_budget_limits") suspend fun budgetLimits(): List<CategoryBudgetLimitEntity>
    @Query("SELECT * FROM recurring_transactions") suspend fun recurring(): List<RecurringTransactionEntity>

    @Query("DELETE FROM wallets") suspend fun clearWallets()
    @Query("DELETE FROM transactions") suspend fun clearTransactions()
    @Query("DELETE FROM financial_goals") suspend fun clearGoals()
    @Query("DELETE FROM custom_categories") suspend fun clearCustomCategories()
    @Query("DELETE FROM category_budget_limits") suspend fun clearBudgetLimits()
    @Query("DELETE FROM recurring_transactions") suspend fun clearRecurring()

    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertWallets(items: List<WalletEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertTransactions(items: List<TransactionEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertGoals(items: List<FinancialGoalEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertCustomCategories(items: List<CustomCategoryEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertBudgetLimits(items: List<CategoryBudgetLimitEntity>)
    @Insert(onConflict = OnConflictStrategy.ABORT) suspend fun insertRecurring(items: List<RecurringTransactionEntity>)
}
