package com.voicebudget.domain.repository

import java.io.InputStream
import java.io.OutputStream

data class BackupSummary(val wallets: Int, val transactions: Int)

/** Full backup of the user's data as one file, and an all-or-nothing restore from it. */
interface BackupRepository {
    suspend fun exportTo(output: OutputStream): BackupSummary

    /** Replaces ALL current data with the backup; nothing changes if the file is invalid. */
    suspend fun restoreFrom(input: InputStream): BackupSummary
}
