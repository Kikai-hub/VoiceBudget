package com.voicebudget.domain.usecase

import com.voicebudget.domain.model.Category
import com.voicebudget.domain.model.Transaction
import com.voicebudget.domain.model.TransactionType
import com.voicebudget.domain.repository.TransactionRunner
import com.voicebudget.fakes.FakeTransactionRepository
import com.voicebudget.fakes.FakeTransactionRunner
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ImportTransactionsUseCaseTest {

    private fun tx(description: String, amount: Double = 250.0, createdAt: Long = 1_700_000_000_000L) = Transaction(
        amount = amount,
        type = TransactionType.EXPENSE,
        category = Category.CAFE,
        description = description,
        createdAt = createdAt,
    )

    @Test
    fun `imports new rows and skips ones already present`() = runTest {
        val repository = FakeTransactionRepository()
        repository.add(tx("Coffee"))
        val useCase = ImportTransactionsUseCase(repository, FakeTransactionRunner())

        val report = useCase(listOf(tx("Coffee"), tx("Tea")), invalidRows = 2)

        assertEquals(ImportReport(imported = 1, duplicates = 1, invalid = 2), report)
        assertEquals(listOf("Coffee", "Tea"), repository.getAll().first().map { it.description }.sorted())
    }

    @Test
    fun `importing the same file twice adds nothing the second time`() = runTest {
        val repository = FakeTransactionRepository()
        val useCase = ImportTransactionsUseCase(repository, FakeTransactionRunner())
        val file = listOf(tx("A"), tx("B", amount = 10.0))

        useCase(file)
        val second = useCase(file)

        assertEquals(ImportReport(0, 2, 0), second)
        assertEquals(2, repository.getAll().first().size)
    }

    @Test
    fun `duplicates inside one file are collapsed`() = runTest {
        val repository = FakeTransactionRepository()
        val report = ImportTransactionsUseCase(repository, FakeTransactionRunner())(listOf(tx("A"), tx("A")))
        assertEquals(ImportReport(1, 1, 0), report)
    }

    @Test
    fun `sub-second time and sub-cent amount differences still count as duplicates`() = runTest {
        val repository = FakeTransactionRepository()
        repository.add(tx("A", amount = 99.999, createdAt = 1_700_000_000_456L))
        val report = ImportTransactionsUseCase(repository, FakeTransactionRunner())(listOf(tx("A", amount = 100.0)))
        assertEquals(ImportReport(0, 1, 0), report)
    }

    @Test
    fun `blank existing description matches its exported category label`() = runTest {
        val repository = FakeTransactionRepository()
        repository.add(tx(""))
        val report = ImportTransactionsUseCase(repository, FakeTransactionRunner())(
            listOf(tx("Cafe")),
            exportedDescription = { it.description.ifBlank { "Cafe" } },
        )
        assertEquals(ImportReport(0, 1, 0), report)
    }

    @Test
    fun `all inserts run inside one database transaction`() = runTest {
        var runs = 0
        val runner = object : TransactionRunner {
            override suspend fun <T> run(block: suspend () -> T): T {
                runs++
                return block()
            }
        }
        ImportTransactionsUseCase(FakeTransactionRepository(), runner)(listOf(tx("A"), tx("B"), tx("C")))
        assertEquals(1, runs)
    }
}
