package ke.pesatrack.app.data.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test
import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType
import ke.pesatrack.app.data.db.BudgetEntity
import ke.pesatrack.app.data.db.SavingsGoalEntity

class EncryptedTransactionBackupTest {
    @Test
    fun roundTripsTransactionDataWithoutExposingPlaintext() {
        val transaction = transaction()
        val output = ByteArrayOutputStream()

        EncryptedTransactionBackup.write(listOf(transaction), "correct horse battery".toCharArray(), output)
        val backup = output.toByteArray()
        val restored = EncryptedTransactionBackup.read(
            ByteArrayInputStream(backup),
            "correct horse battery".toCharArray()
        )

        assertFalse(backup.toString(Charsets.ISO_8859_1).contains(transaction.rawBody))
        assertEquals(transaction, restored.single())
    }

    @Test
    fun wrongPasswordAndTamperingAreRejected() {
        val output = ByteArrayOutputStream()
        EncryptedTransactionBackup.write(listOf(transaction()), "correct horse battery".toCharArray(), output)

        assertThrows(IllegalArgumentException::class.java) {
            EncryptedTransactionBackup.read(
                ByteArrayInputStream(output.toByteArray()),
                "incorrect horse battery".toCharArray()
            )
        }

        val tampered = output.toByteArray().also { it[it.lastIndex] = (it.last() + 1).toByte() }
        assertThrows(IllegalArgumentException::class.java) {
            EncryptedTransactionBackup.read(
                ByteArrayInputStream(tampered),
                "correct horse battery".toCharArray()
            )
        }
    }

    @Test
    fun roundTripsPlanningAndSenderPreferences() {
        val snapshot = BackupSnapshot(
            transactions = listOf(transaction()),
            budgets = listOf(BudgetEntity(categoryId = 1, monthlyLimitCents = 50_000)),
            goals = listOf(
                SavingsGoalEntity(name = "Emergency fund", targetCents = 100_000, savedCents = 20_000, deadline = null, createdAt = 123)
            ),
            senderNames = listOf("MPESA", "EQUITY"),
            budgetAlertsEnabled = true
        )
        val output = ByteArrayOutputStream()

        EncryptedTransactionBackup.write(snapshot, "another strong password".toCharArray(), output)
        val restored = EncryptedTransactionBackup.readSnapshot(
            ByteArrayInputStream(output.toByteArray()),
            "another strong password".toCharArray()
        )

        assertEquals(snapshot, restored)
    }

    private fun transaction() = TransactionEntity(
        code = "SHK1A2B3C4D",
        sender = "MPESA",
        source = TxSource.MPESA,
        type = TxType.PAYBILL,
        amountCents = 12_345,
        feeCents = 250,
        balanceCents = 900_000,
        counterparty = "Naivas",
        counterpartyKey = "NAIVAS",
        reference = "Invoice 12",
        categoryId = 1,
        note = "Family groceries",
        timestamp = 1_700_000_000_000,
        smsId = 55,
        rawBody = "You have paid Ksh12,345 to Naivas.",
        dedupeKey = "MPESA|SHK1A2B3C4D",
        hidden = true,
        userEdited = true,
        createdAt = 1_700_000_000_100
    )
}
