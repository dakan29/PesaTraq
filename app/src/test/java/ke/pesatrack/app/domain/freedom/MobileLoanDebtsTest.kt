package ke.pesatrack.app.domain.freedom

import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MobileLoanDebtsTest {
    @Test
    fun `fuliza outstanding is derived from draws fees and repayments`() {
        val debts = MobileLoanDebts.compute(
            listOf(
                transaction(TxType.FULIZA_DRAW, 1_000_00, sender = "MPESA"),
                transaction(TxType.FULIZA_DRAW, 500_00, sender = "MPESA", feeCents = 10_00),
                transaction(TxType.FULIZA_REPAY, 400_00, sender = "MPESA")
            )
        )

        assertEquals(1, debts.size)
        assertEquals("Fuliza", debts.single().name)
        assertEquals(1_110_00L, debts.single().outstandingCents)
    }

    @Test
    fun `fuliza is not added twice when both reported and loan-app rows exist`() {
        val debts = MobileLoanDebts.compute(
            listOf(
                transaction(
                    type = TxType.FULIZA_DRAW,
                    amountCents = 200_00,
                    sender = "MPESA",
                    rawBody = "Total Fuliza M-PESA outstanding amount is Ksh202.00 due on 6/12/26."
                ),
                transaction(
                    type = TxType.LOAN_DRAW,
                    amountCents = 300_00,
                    sender = "FULIZA",
                    source = TxSource.LOAN_APP
                )
            )
        )

        assertEquals(1, debts.size)
        assertEquals("Fuliza", debts.single().name)
        assertEquals(202_00L, debts.single().outstandingCents)
    }

    @Test
    fun `reported fuliza outstanding overrides reconstructed draws`() {
        val debts = MobileLoanDebts.compute(
            listOf(
                transaction(
                    type = TxType.FULIZA_DRAW,
                    amountCents = 200_00,
                    sender = "MPESA",
                    rawBody = "Fuliza M-PESA amount is Ksh 200.00. Access Fee charged Ksh 2.00. " +
                        "Total Fuliza M-PESA outstanding amount is Ksh5,566.95 due on 30/12/26."
                )
            )
        )

        assertEquals(556_695L, debts.single().outstandingCents)
    }

    @Test
    fun `other mobile loans are grouped by lender and net repayments`() {
        val debts = MobileLoanDebts.compute(
            listOf(
                transaction(TxType.LOAN_DRAW, 5_000_00, sender = "TALA", source = TxSource.LOAN_APP),
                transaction(TxType.LOAN_REPAY, 1_000_00, sender = "TALA", source = TxSource.LOAN_APP),
                transaction(TxType.LOAN_DRAW, 2_000_00, sender = "BRANCH", source = TxSource.LOAN_APP),
                transaction(TxType.LOAN_REPAY, 2_500_00, sender = "BRANCH", source = TxSource.LOAN_APP),
                transaction(TxType.LOAN_DRAW, 300_00, sender = "MSHWARI", source = TxSource.LOAN_APP)
            )
        )

        assertEquals(listOf("M-Shwari", "Tala"), debts.map { it.name })
        assertEquals(300_00L, debts.first { it.name == "M-Shwari" }.outstandingCents)
        assertEquals(4_000_00L, debts.first { it.name == "Tala" }.outstandingCents)
    }

    @Test
    fun `fully repaid loans and non-loan messages are ignored`() {
        val debts = MobileLoanDebts.compute(
            listOf(
                transaction(TxType.LOAN_DRAW, 1_000_00, sender = "TALA", source = TxSource.LOAN_APP),
                transaction(TxType.LOAN_REPAY, 1_000_00, sender = "TALA", source = TxSource.LOAN_APP),
                transaction(TxType.SENT, 2_000_00, sender = "MPESA", source = TxSource.MPESA),
                transaction(TxType.FULIZA_DRAW, 500_00, sender = "MPESA", hidden = true),
                transaction(TxType.LOAN_DRAW, 400_00, sender = "TALA", source = TxSource.LOAN_APP, duplicateOfId = 7L)
            )
        )

        assertTrue(debts.isEmpty())
    }

    private fun transaction(
        type: TxType,
        amountCents: Long,
        sender: String,
        source: TxSource = TxSource.MPESA,
        counterparty: String = sender,
        feeCents: Long = 0L,
        rawBody: String = "",
        hidden: Boolean = false,
        duplicateOfId: Long? = null,
        currency: String = "KES"
    ) = TransactionEntity(
        sender = sender,
        source = source,
        type = type,
        amountCents = amountCents,
        feeCents = feeCents,
        counterparty = counterparty,
        counterpartyKey = counterparty.uppercase(),
        categoryId = 1,
        timestamp = 1_000L,
        rawBody = rawBody,
        dedupeKey = "key-${type.name}-$amountCents-$sender-$hidden-$duplicateOfId",
        duplicateOfId = duplicateOfId,
        hidden = hidden,
        createdAt = 0,
        currency = currency
    )
}
