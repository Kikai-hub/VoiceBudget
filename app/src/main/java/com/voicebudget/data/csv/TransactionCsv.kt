package com.voicebudget.data.csv

import com.voicebudget.domain.model.Category
import com.voicebudget.domain.model.Transaction
import com.voicebudget.domain.model.TransactionType
import java.io.Reader
import java.io.StringReader
import java.io.Writer
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Result of parsing a CSV file: the valid rows plus how many rows were rejected. */
data class CsvParseResult(
    val transactions: List<Transaction>,
    val invalidRows: Int,
)

class CsvTooLargeException(message: String) : IllegalArgumentException(message)

/**
 * Plain Kotlin (no Android dependency) CSV (de)serializer for transactions, so it can be
 * unit-tested without an Android runtime and reused by both export and import flows.
 *
 * - Export quotes any field containing `,` `"` `\n` or `\r` (RFC 4180), and neutralises
 *   spreadsheet formulas in free text by prefixing `'` (CSV/formula injection).
 * - Import is a streaming, quote-aware parser, so quoted multi-line descriptions survive a round
 *   trip; it strips a UTF-8 BOM and the `'` formula guard, and caps the number of rows.
 */
object TransactionCsv {

    const val HEADER = "Date,Type,Category,Description,Amount"
    const val MAX_ROWS = 100_000
    private const val BOM = '﻿'
    private val DATE_FORMATTER: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
    private val FORMULA_TRIGGERS = charArrayOf('=', '+', '-', '@', '\t', '\r')

    /**
     * [categoryLabel] resolves the same blank-description fallback the transaction list shows
     * (defaults to the raw enum name so this stays usable without an Android [android.content.Context]).
     */
    fun toCsv(transactions: List<Transaction>, categoryLabel: (Category) -> String = { it.name }): String {
        val rows = transactions.joinToString(separator = "\n") { toRow(it, categoryLabel) }
        return if (rows.isEmpty()) HEADER else "$HEADER\n$rows"
    }

    fun write(writer: Writer, transactions: List<Transaction>, categoryLabel: (Category) -> String = { it.name }) {
        writer.write(HEADER)
        transactions.forEach {
            writer.write("\n")
            writer.write(toRow(it, categoryLabel))
        }
        writer.flush()
    }

    fun fromCsv(content: String): List<Transaction> = parse(StringReader(content)).transactions

    fun parse(reader: Reader, maxRows: Int = MAX_ROWS): CsvParseResult {
        val transactions = mutableListOf<Transaction>()
        var invalid = 0
        var isHeader = true
        var dataRows = 0
        readRecords(reader) { fields ->
            if (isHeader) {
                isHeader = false
                return@readRecords
            }
            if (fields.size == 1 && fields[0].isBlank()) return@readRecords
            dataRows++
            if (dataRows > maxRows) throw CsvTooLargeException("More than $maxRows rows")
            val parsed = runCatching { parseRow(fields) }.getOrNull()
            if (parsed != null) transactions += parsed else invalid++
        }
        return CsvParseResult(transactions, invalid)
    }

    private fun toRow(transaction: Transaction, categoryLabel: (Category) -> String): String {
        val date = Instant.ofEpochMilli(transaction.createdAt).atZone(ZoneId.systemDefault()).toLocalDateTime()
        return listOf(
            date.format(DATE_FORMATTER),
            transaction.type.name,
            transaction.category.name,
            escape(guardFormula(transaction.description.ifBlank { categoryLabel(transaction.category) })),
            String.format(Locale.US, "%.2f", transaction.amount),
        ).joinToString(",")
    }

    private fun parseRow(fields: List<String>): Transaction {
        require(fields.size == 5) { "Expected 5 CSV columns, got ${fields.size}" }
        val (dateText, typeText, categoryText, description, amountText) = fields
        val createdAt = LocalDateTime.parse(dateText.trim(), DATE_FORMATTER)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()
        val amount = amountText.trim().toDouble()
        require(amount.isFinite() && amount >= 0) { "Invalid amount" }
        return Transaction(
            amount = amount,
            type = TransactionType.valueOf(typeText.trim()),
            category = Category.valueOf(categoryText.trim()),
            description = unguardFormula(description),
            createdAt = createdAt,
        )
    }

    // A leading apostrophe is escaped too, so guard/unguard is an exact round trip.
    private fun needsGuard(c: Char): Boolean = c in FORMULA_TRIGGERS || c == '\''

    private fun guardFormula(value: String): String =
        if (value.isNotEmpty() && needsGuard(value[0])) "'$value" else value

    private fun unguardFormula(value: String): String =
        if (value.length >= 2 && value[0] == '\'' && needsGuard(value[1])) value.substring(1) else value

    private fun escape(value: String): String =
        if (value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }

    /**
     * RFC 4180 record reader: commas and line breaks inside quotes belong to the field;
     * `""` inside quotes is a literal quote; records end at `\n`, `\r\n` or `\r` outside quotes.
     */
    private inline fun readRecords(reader: Reader, onRecord: (List<String>) -> Unit) {
        val input = reader.buffered()
        val fields = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var first = true
        var pendingCr = false
        var any = false

        while (true) {
            val code = input.read()
            if (code == -1) break
            val c = code.toChar()
            if (first) {
                first = false
                if (c == BOM) continue
            }
            if (pendingCr) {
                pendingCr = false
                if (c == '\n') continue // second half of \r\n, record already emitted
            }
            any = true
            if (inQuotes) {
                if (c == '"') {
                    input.mark(1)
                    val next = input.read()
                    if (next == '"'.code) {
                        current.append('"')
                    } else {
                        inQuotes = false
                        if (next != -1) input.reset()
                    }
                } else {
                    current.append(c)
                }
                continue
            }
            when (c) {
                // Quotes only open a quoted field at its start; a stray quote inside an
                // unquoted field (hand-edited files) is kept literally.
                '"' -> if (current.isEmpty()) inQuotes = true else current.append(c)
                ',' -> {
                    fields += current.toString()
                    current.clear()
                }
                '\r', '\n' -> {
                    if (c == '\r') pendingCr = true
                    fields += current.toString()
                    current.clear()
                    onRecord(fields.toList())
                    fields.clear()
                    any = false
                }
                else -> current.append(c)
            }
        }
        if (any || fields.isNotEmpty()) {
            fields += current.toString()
            onRecord(fields.toList())
        }
    }
}

private operator fun <T> List<T>.component4(): T = this[3]
private operator fun <T> List<T>.component5(): T = this[4]
