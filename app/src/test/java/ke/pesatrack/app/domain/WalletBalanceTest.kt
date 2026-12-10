package ke.pesatrack.app.domain

import ke.pesatrack.app.data.db.TransactionEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WalletBalanceTest {
    @Test
    fun latestWalletBalanceIgnoresFulizaOutstandingAsBalance() {
        val snapshot = WalletBalance.compute(
            listOf(
                transaction(TxType.RECEIVED, 2_750_50, 1_000L, balance = 2_750_50),
                transaction(TxType.FULIZA_DRAW, 19_195_39, 2_000L, balance = 19_195_39),
                transaction(TxType.PAYBILL, 25_000_00, 3_000L, balance = 0L)
            )
        )

        assertEquals(0L, snapshot.mpesaBalanceCents)
        assertEquals(19_195_39L, snapshot.fulizaOwedCents)
        assertEquals(-19_195_39L, snapshot.netPositionCents)
    }

    @Test
    fun fulizaRepaymentsReduceTheOwedAmountWithoutGoingNegative() {
        val snapshot = WalletBalance.compute(
            listOf(
                transaction(TxType.FULIZA_DRAW, 1_000_00, 1_000L, fee = 10_00),
                transaction(TxType.FULIZA_REPAY, 400_00, 2_000L),
                transaction(TxType.FULIZA_DRAW, 500_00, 3_000L),
                transaction(TxType.FULIZA_REPAY, 5_000_00, 4_000L)
            )
        )

        assertEquals(0L, snapshot.fulizaOwedCents)
    }

    @Test
    fun negativeNetPositionIsReportedWhenMpesaBalanceIsUnknown() {
        val snapshot = WalletBalance.compute(
            listOf(transaction(TxType.FULIZA_DRAW, 5_000_00, 1_000L))
        )

        assertNull(snapshot.mpesaBalanceCents)
        assertEquals(-5_000_00L, snapshot.netPositionCents)
    }

    @Test
    fun reportedFulizaOutstandingOverridesReconstructedDrawTotal() {
        val snapshot = WalletBalance.compute(
            listOf(
                transaction(
                    TxType.FULIZA_DRAW,
                    200_00,
                    1_000L,
                    rawBody = "Fuliza M-PESA amount is Ksh 200.00. Access Fee charged Ksh 2.00. " +
                        "Total Fuliza M-PESA outstanding amount is Ksh5,566.95 due on 30/12/26."
                ),
                transaction(TxType.RECEIVED, 0L, 2_000L, balance = 0L)
            )
        )

        assertEquals(556_695L, snapshot.fulizaOwedCents)
        assertEquals(-556_695L, snapshot.netPositionCents)
    }

    private fun transaction(
        type: TxType,
        amountCents: Long,
        timestamp: Long,
        balance: Long? = null,
        fee: Long = 0,
        rawBody: String = ""
    ) = TransactionEntity(
        sender = "MPESA",
        source = TxSource.MPESA,
        type = type,
        amountCents = amountCents,
        feeCents = fee,
        balanceCents = balance,
        counterparty = "Fuliza",
        counterpartyKey = "FULIZA",
        categoryId = 25,
        timestamp = timestamp,
        rawBody = rawBody,
        dedupeKey = "key-$timestamp",
        createdAt = 0
    )
}
