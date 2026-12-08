package com.voicebudget.data.csv

import java.io.FilterInputStream
import java.io.InputStream

/** Max CSV file size accepted for import. */
const val MAX_CSV_IMPORT_BYTES: Long = 10L * 1024 * 1024

/** Fails with [CsvTooLargeException] once more than [maxBytes] have been read. */
class LimitedInputStream(input: InputStream, private val maxBytes: Long) : FilterInputStream(input) {
    private var count = 0L

    override fun read(): Int {
        val b = super.read()
        if (b != -1) add(1)
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val n = super.read(b, off, len)
        if (n > 0) add(n.toLong())
        return n
    }

    override fun skip(n: Long): Long {
        val skipped = super.skip(n)
        if (skipped > 0) add(skipped)
        return skipped
    }

    override fun markSupported(): Boolean = false

    private fun add(n: Long) {
        count += n
        if (count > maxBytes) throw CsvTooLargeException("File is larger than ${maxBytes / (1024 * 1024)} MB")
    }
}
