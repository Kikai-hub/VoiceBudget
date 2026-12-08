package com.voicebudget.domain.usecase

import com.voicebudget.domain.model.Transaction
import com.voicebudget.domain.model.TransactionType
import com.voicebudget.domain.model.TransferDirection

/** Signed cash-flow impact of one transaction on its wallet (positive = money in). */
internal fun Transaction.signedAmount(): Double = when (type) {
    TransactionType.INCOME -> amount
    TransactionType.EXPENSE -> -amount
    TransactionType.TRANSFER -> if (transferDirection == TransferDirection.IN) amount else -amount
}
