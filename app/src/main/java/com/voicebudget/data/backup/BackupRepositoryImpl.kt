package com.voicebudget.data.backup

import androidx.room.withTransaction
import com.voicebudget.data.csv.LimitedInputStream
import com.voicebudget.data.database.AppDatabase
import com.voicebudget.domain.repository.BackupRepository
import com.voicebudget.domain.repository.BackupSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.io.OutputStream
import javax.inject.Inject

class BackupRepositoryImpl @Inject constructor(
    private val database: AppDatabase,
) : BackupRepository {

    private val dao get() = database.backupDao()

    override suspend fun exportTo(output: OutputStream): BackupSummary = withContext(Dispatchers.IO) {
        val snapshot = database.withTransaction {
            BackupSnapshot(
                wallets = dao.wallets(),
                transactions = dao.transactions(),
                goals = dao.goals(),
                customCategories = dao.customCategories(),
                budgetLimits = dao.budgetLimits(),
                recurring = dao.recurring(),
            )
        }
        output.bufferedWriter(Charsets.UTF_8).use { it.write(BackupJson.encode(snapshot, System.currentTimeMillis())) }
        BackupSummary(snapshot.wallets.size, snapshot.transactions.size)
    }

    override suspend fun restoreFrom(input: InputStream): BackupSummary = withContext(Dispatchers.IO) {
        // Parse + validate fully before touching the database.
        val text = LimitedInputStream(input, MAX_BACKUP_BYTES).reader(Charsets.UTF_8).use { it.readText() }
        val snapshot = BackupJson.decode(text.removePrefix("﻿"))
        database.withTransaction {
            dao.clearTransactions()
            dao.clearRecurring()
            dao.clearBudgetLimits()
            dao.clearGoals()
            dao.clearCustomCategories()
            dao.clearWallets()
            dao.insertWallets(snapshot.wallets)
            dao.insertCustomCategories(snapshot.customCategories)
            dao.insertGoals(snapshot.goals)
            dao.insertTransactions(snapshot.transactions)
            dao.insertBudgetLimits(snapshot.budgetLimits)
            dao.insertRecurring(snapshot.recurring)
        }
        BackupSummary(snapshot.wallets.size, snapshot.transactions.size)
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 50L * 1024 * 1024
    }
}
