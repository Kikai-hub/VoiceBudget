package com.voicebudget.domain.usecase

import com.voicebudget.domain.model.Transaction
import com.voicebudget.domain.repository.TransactionRepository
import com.voicebudget.domain.repository.TransactionRunner
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import kotlin.math.roundToLong

data class ImportReport(val imported: Int, val duplicates: Int, val invalid: Int)

/**
 * Adds imported transactions to the active wallet in one database transaction (all or nothing),
 * skipping rows that already exist — same time, amount (to the cent), type, category and
 * description — so importing the same file twice doesn't double the data.
 */
class ImportTransactionsUseCase @Inject constructor(
    private val repository: TransactionRepository,
    private val transactionRunner: TransactionRunner,
) {
    /**
     * [exportedDescription] maps an existing transaction to the description its CSV export
     * carries (export replaces a blank description with the category label), so re-importing
     * an exported file is recognised as duplicates.
     */
    suspend operator fun invoke(
        transactions: List<Transaction>,
        invalidRows: Int = 0,
        exportedDescription: (Transaction) -> String = { it.description },
    ): ImportReport =
        transactionRunner.run {
            val seen = repository.getAll().first()
                .mapTo(HashSet()) { it.copy(description = exportedDescription(it)).dedupKey() }
            var imported = 0
            var duplicates = 0
            transactions.forEach { transaction ->
                if (seen.add(transaction.dedupKey())) {
                    repository.add(transaction)
                    imported++
                } else {
                    duplicates++
                }
            }
            ImportReport(imported, duplicates, invalidRows)
        }

    private data class Key(
        val createdAtSeconds: Long,
        val cents: Long,
        val type: String,
        val category: String,
        val description: String,
    )

    // CSV stores time to the second and amounts to the cent, so compare at that precision.
    private fun Transaction.dedupKey() = Key(
        createdAtSeconds = Math.floorDiv(createdAt, 1000L),
        cents = (amount * 100).roundToLong(),
        type = type.name,
        category = category.name,
        description = description.trim(),
    )
}
