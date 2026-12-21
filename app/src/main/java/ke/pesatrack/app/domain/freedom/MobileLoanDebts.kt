package ke.pesatrack.app.domain.freedom

import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.domain.SenderDirectory
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType
import ke.pesatrack.app.domain.WalletBalance

/** An outstanding mobile loan balance reconstructed from the imported messages. */
data class MobileLoanDebt(
    val key: String,
    val name: String,
    val outstandingCents: Long
)

/**
 * Turns Fuliza and mobile-lender draws and repayments into automatic debt balances.
 * Fuliza uses the latest reported outstanding amount when one is present; other
 * mobile lenders are grouped by sender and use draws minus repayments.
 */
object MobileLoanDebts {
    private const val FULIZA_KEY = "FULIZA"
    private const val FULIZA_NAME = "Fuliza"
    private val loanTypes = setOf(TxType.LOAN_DRAW, TxType.LOAN_REPAY)

    fun compute(transactions: List<TransactionEntity>): List<MobileLoanDebt> {
        val rows = transactions.filter {
            it.hidden.not() &&
                it.duplicateOfId == null &&
                it.currency.equals("KES", ignoreCase = true)
        }
        val debts = mutableListOf<MobileLoanDebt>()

        val fulizaOwed = WalletBalance.compute(rows).fulizaOwedCents
        if (fulizaOwed > 0L) {
            debts += MobileLoanDebt(FULIZA_KEY, FULIZA_NAME, fulizaOwed)
        }

        rows.asSequence()
            .filter { it.type in loanTypes && it.source != TxSource.MPESA }
            .groupBy { lenderKey(it) }
            .forEach { (key, lenderRows) ->
                // Fuliza is handled above from the reported/reconstructed M-Pesa balance.
                if (key == FULIZA_KEY && fulizaOwed > 0L) return@forEach
                val drawn = lenderRows
                    .filter { it.type == TxType.LOAN_DRAW }
                    .sumOf { it.amountCents }
                val repaid = lenderRows
                    .filter { it.type == TxType.LOAN_REPAY }
                    .sumOf { it.amountCents }
                val outstanding = (drawn - repaid).coerceAtLeast(0L)
                if (outstanding > 0L) {
                    val name = SenderDirectory.profile(lenderDisplaySource(lenderRows.first())).displayName
                    debts += MobileLoanDebt(
                        if (key == FULIZA_KEY) FULIZA_KEY else key,
                        if (key == FULIZA_KEY) FULIZA_NAME else name,
                        outstanding
                    )
                }
            }

        return debts.sortedWith(compareBy<MobileLoanDebt> { it.name })
    }

    private fun lenderKey(transaction: TransactionEntity): String =
        SenderDirectory.compact(lenderDisplaySource(transaction))
            .ifEmpty { "MOBILE_LOAN" }

    private fun lenderDisplaySource(transaction: TransactionEntity): String =
        transaction.sender.trim().takeIf {
            it.isNotEmpty() && !it.equals("M-PESA", ignoreCase = true) && !it.equals("MPESA", ignoreCase = true)
        } ?: transaction.counterparty.trim().ifEmpty { "Mobile loan" }
}
