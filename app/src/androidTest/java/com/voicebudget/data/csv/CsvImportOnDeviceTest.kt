package com.voicebudget.data.csv

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The import path exactly as the app runs it on a device: file -> ContentResolver ->
 * LimitedInputStream -> UTF-8 reader -> TransactionCsv.parse. (The system file picker itself
 * can't be driven from a Compose test; this covers everything after the user picks a file.)
 */
@RunWith(AndroidJUnit4::class)
class CsvImportOnDeviceTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun fileUri(name: String, bytes: ByteArray): Uri {
        val file = File(context.cacheDir, name).apply { writeBytes(bytes) }
        return Uri.fromFile(file)
    }

    private fun importFrom(uri: Uri): CsvParseResult =
        context.contentResolver.openInputStream(uri)!!.let { input ->
            LimitedInputStream(input, MAX_CSV_IMPORT_BYTES).reader(Charsets.UTF_8).use { TransactionCsv.parse(it) }
        }

    @Test
    fun excelStyleFileWithBomCrlfAndCyrillicIsImported() {
        val csv = "﻿Date,Type,Category,Description,Amount\r\n" +
            "2026-12-02T08:00:00,EXPENSE,CAFE,Кофе,250.00\r\n" +
            "2026-11-10T13:00:00,EXPENSE,CAFE,\"Обед, \"\"Пушкин\"\"\r\nс коллегами\",1500.00\r\n" +
            "broken,row\r\n"
        val result = importFrom(fileUri("excel.csv", csv.toByteArray(Charsets.UTF_8)))
        assertEquals(listOf("Кофе", "Обед, \"Пушкин\"\r\nс коллегами"), result.transactions.map { it.description })
        assertEquals(1, result.invalidRows)
    }

    @Test
    fun oversizedFileIsRejectedWhileStreaming() {
        val big = ByteArray((MAX_CSV_IMPORT_BYTES + 1024).toInt()) { 'a'.code.toByte() }
        val error = runCatching { importFrom(fileUri("big.csv", big)) }.exceptionOrNull()
        assertTrue(error is CsvTooLargeException)
    }
}
