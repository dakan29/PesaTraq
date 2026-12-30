package ke.pesatrack.app.domain

import ke.pesatrack.app.data.db.TransactionEntity

data class WalletSnapshot(
    val mpesaBalanceCents: Long? = null,
    val airtelBalanceCents: Long? = null,
    val fulizaOwedCents: Long = 0L
) {
    val hasData: Boolean
        get() = mpesaBalanceCents != null || airtelBalanceCents != null || fulizaOwedCents > 0L

    /**
     * Cash actually available after repaying an outstanding Fuliza balance. A Fuliza draw is
     * borrowed money, so it must never be presented as a positive M-PESA balance.
     */
    val netPositionCents: Long?
        get() = if (!hasData) null else ((mpesaBalanceCents ?: 0L) + (airtelBalanceCents ?: 0L) - fulizaOwedCents)
}

object WalletBalance {
    private val balanceTypes = setOf(
        TxType.RECEIVED,
        TxType.SENT,
        TxType.PAYBILL,
        TxType.TILL,
        TxType.WITHDRAWAL,
        TxType.DEPOSIT,
        TxType.AIRTIME,
        TxType.REVERSAL
    )

    /**
     * Fuliza alerts report the true cumulative outstanding balance including fees and interest.
     * Reconstructing it from individual draws can miss older activity, so prefer the latest
     * reported figure when the message carries it.
     */
    private val reportedOutstandingRegex = Regex(
        """Total\s+Fuliza(?:\s+M-PESA)?\s+outstanding\s+amount\s+is\s+(?:Kshs?|KES)\.?\s*(?<amount>[\d,\s]+(?:\.\d{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    private val NUMBER_SEPARATORS = Regex("""[\s,]""")

    fun compute(transactions: List<TransactionEntity>): WalletSnapshot {
        val mpesa = transactions.filter {
            it.source == TxSource.MPESA && it.duplicateOfId == null && !it.hidden
        }
        val ordered = mpesa.sortedWith(compareBy<TransactionEntity>({ it.timestamp }, { it.id }))
        val latestBalance = ordered.asSequence()
            .filter { it.type in balanceTypes && it.balanceCents != null }
            .lastOrNull()
            ?.balanceCents

        var owed = 0L
        ordered.forEach { transaction ->
            owed = when (transaction.type) {
                TxType.FULIZA_DRAW -> owed + transaction.amountCents + transaction.feeCents
                TxType.FULIZA_REPAY -> (owed - transaction.amountCents).coerceAtLeast(0L)
                else -> owed
            }
        }
        // Prefer the most recently stored message that reports an outstanding figure. Using id
        // rather than timestamp keeps this correct even for older rows whose date came from the
        // Fuliza due date.
        val reportedOwed = mpesa.sortedBy { it.id }
            .asSequence()
            .mapNotNull { outstandingFrom(it.rawBody) }
            .lastOrNull()
        val airtel = transactions.filter {
            it.source == TxSource.AIRTEL && it.duplicateOfId == null && !it.hidden
        }
        val latestAirtelBalance = airtel
            .sortedWith(compareBy<TransactionEntity>({ it.timestamp }, { it.id }))
            .asSequence()
            .filter { it.balanceCents != null }
            .lastOrNull()
            ?.balanceCents
        return WalletSnapshot(
            mpesaBalanceCents = latestBalance,
            airtelBalanceCents = latestAirtelBalance,
            fulizaOwedCents = reportedOwed ?: owed
        )
    }

    private fun outstandingFrom(body: String): Long? =
        reportedOutstandingRegex.find(body)?.groups?.get("amount")?.value?.let { raw ->
            runCatching {
                java.math.BigDecimal(raw.replace(NUMBER_SEPARATORS, ""))
                    .movePointRight(2)
                    .longValueExact()
            }.getOrNull()
        }
}
