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
import ke.pesatrack.app.data.db.AlertStateEntity
import ke.pesatrack.app.data.db.DebtEntity
import ke.pesatrack.app.data.db.FreedomProfileEntity
import ke.pesatrack.app.data.db.IncomeDocumentEntity
import ke.pesatrack.app.data.db.IncomeEntryEntity
import ke.pesatrack.app.domain.IncomeCategory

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

    @Test
    fun roundTripsIncomeFreedomAndAlertData() {
        val snapshot = BackupSnapshot(
            transactions = listOf(transaction()),
            incomeDocuments = listOf(
                IncomeDocumentEntity(
                    id = 7,
                    type = "PAYSLIP",
                    issuer = "Acme Kenya Ltd",
                    periodStart = 1_700_000_000_000,
                    periodEnd = 1_702_592_000_000,
                    fileName = "payslip.txt",
                    contentHash = "abc123",
                    ocrConfidence = 0.98,
                    status = "SAVED",
                    source = "FILE",
                    entryCount = 1,
                    createdAt = 123
                )
            ),
            incomeEntries = listOf(
                IncomeEntryEntity(
                    id = 9,
                    category = IncomeCategory.SALARY,
                    amountCents = 7_467_000,
                    timestamp = 1_700_000_000_000,
                    description = "May salary",
                    recurring = true,
                    includedInIncome = true,
                    source = "PAYSLIP",
                    documentId = 7,
                    sourceText = "Net Pay: 74,670.00",
                    confidence = 0.98,
                    createdAt = 123
                )
            ),
            freedomProfile = FreedomProfileEntity(
                age = 34,
                targetAge = 55,
                savingsCents = 5_000_000,
                investmentsCents = 15_000_000,
                targetMonthlySpendCents = 8_000_000,
                updatedAt = 456
            ),
            debts = listOf(
                DebtEntity(id = 2, name = "Car loan", balanceCents = 20_000_000, annualRatePercent = 14.5, minimumPaymentCents = 1_200_000, createdAt = 123)
            ),
            alertStates = listOf(
                AlertStateEntity(alertKey = "income:exceeded", level = "RED", snoozedUntil = 999, snoozeCount = 1, updatedAt = 888)
            )
        )
        val output = ByteArrayOutputStream()

        EncryptedTransactionBackup.write(snapshot, "offline income password".toCharArray(), output)
        val restored = EncryptedTransactionBackup.readSnapshot(
            ByteArrayInputStream(output.toByteArray()),
            "offline income password".toCharArray()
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
