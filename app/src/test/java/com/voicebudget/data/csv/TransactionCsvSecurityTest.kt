package com.voicebudget.data.csv

import com.voicebudget.domain.model.Category
import com.voicebudget.domain.model.Transaction
import com.voicebudget.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.StringReader

class TransactionCsvSecurityTest {

    private fun tx(description: String, amount: Double = 100.0) = Transaction(
        amount = amount,
        type = TransactionType.EXPENSE,
        category = Category.CAFE,
        description = description,
        createdAt = 1_700_000_000_000L,
    )

    @Test
    fun `formula-like descriptions are neutralised on export`() {
        listOf("=HYPERLINK(\"http://x\")", "+1+1", "-2+3", "@SUM(A1)", "\tcmd").forEach { text ->
            val csv = TransactionCsv.toCsv(listOf(tx(text)))
            val descriptionCell = csv.lines()[1].split(',')[3].trimStart('"')
            assertTrue("not guarded: $text", descriptionCell.startsWith("'"))
        }
    }

    @Test
    fun `formula guard round trips exactly, including leading apostrophes`() {
        val texts = listOf("=1+1", "+7 999 123", "-sale", "@home", "'quoted", "'=already", "normal")
        val parsed = TransactionCsv.fromCsv(TransactionCsv.toCsv(texts.map { tx(it) }))
        assertEquals(texts, parsed.map { it.description })
    }

    @Test
    fun `multi-line descriptions survive a round trip`() {
        val texts = listOf("line one\nline two", "with\r\nCRLF", "comma, \"quote\"\nand newline")
        val parsed = TransactionCsv.fromCsv(TransactionCsv.toCsv(texts.map { tx(it) }))
        assertEquals(texts, parsed.map { it.description })
    }

    @Test
    fun `utf-8 BOM and CRLF line endings are accepted`() {
        val csv = "﻿" + TransactionCsv.toCsv(listOf(tx("Кофе"), tx("Чай"))).replace("\n", "\r\n") + "\r\n"
        val parsed = TransactionCsv.fromCsv(csv)
        assertEquals(listOf("Кофе", "Чай"), parsed.map { it.description })
    }

    @Test
    fun `stray quotes inside an unquoted field are kept literally`() {
        val csv = TransactionCsv.HEADER + "\n" +
            "2026-01-01T10:00:00,EXPENSE,CAFE,'=HYPERLINK(\"http://x\"),10.00\n" +
            "2026-01-01T11:00:00,EXPENSE,CAFE,next,20.00\n"
        val parsed = TransactionCsv.fromCsv(csv)
        assertEquals(listOf("=HYPERLINK(\"http://x\")", "next"), parsed.map { it.description })
    }

    @Test
    fun `invalid rows are counted, valid rows kept`() {
        val csv = TransactionCsv.HEADER + "\n" +
            "2026-01-01T10:00:00,EXPENSE,CAFE,ok,10.00\n" +
            "not-a-date,EXPENSE,CAFE,bad,10.00\n" +
            "2026-01-01T10:00:00,EXPENSE,NO_SUCH,bad,10.00\n" +
            "2026-01-01T10:00:00,EXPENSE,CAFE,bad,NaN\n" +
            "2026-01-01T10:00:00,EXPENSE,CAFE,bad,-5\n" +
            "too,few\n"
        val result = TransactionCsv.parse(StringReader(csv))
        assertEquals(listOf("ok"), result.transactions.map { it.description })
        assertEquals(5, result.invalidRows)
    }

    @Test
    fun `row limit is enforced`() {
        val csv = TransactionCsv.toCsv(List(3) { tx("row $it") })
        var thrown = false
        try {
            TransactionCsv.parse(StringReader(csv), maxRows = 2)
        } catch (e: CsvTooLargeException) {
            thrown = true
        }
        assertTrue(thrown)
        assertEquals(3, TransactionCsv.parse(StringReader(csv), maxRows = 3).transactions.size)
    }

    @Test
    fun `byte limit is enforced while streaming`() {
        val data = ByteArray(2_000) { 'a'.code.toByte() }
        var thrown = false
        try {
            LimitedInputStream(ByteArrayInputStream(data), maxBytes = 1_000).readBytes()
        } catch (e: CsvTooLargeException) {
            thrown = true
        }
        assertTrue(thrown)
        assertFalse(LimitedInputStream(ByteArrayInputStream(data), maxBytes = 2_000).readBytes().isEmpty())
    }
}
