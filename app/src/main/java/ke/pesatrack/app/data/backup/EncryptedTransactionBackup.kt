package ke.pesatrack.app.data.backup

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.data.db.BudgetEntity
import ke.pesatrack.app.data.db.SavingsGoalEntity
import ke.pesatrack.app.data.db.GoalContributionEntity
import ke.pesatrack.app.data.db.RecurringItemEntity
import ke.pesatrack.app.data.db.AlertStateEntity
import ke.pesatrack.app.data.db.DebtEntity
import ke.pesatrack.app.data.db.FreedomProfileEntity
import ke.pesatrack.app.data.db.IncomeDocumentEntity
import ke.pesatrack.app.data.db.IncomeEntryEntity
import ke.pesatrack.app.domain.IncomeCategory
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType

data class BackupSnapshot(
    val transactions: List<TransactionEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val goals: List<SavingsGoalEntity> = emptyList(),
    val goalContributions: List<GoalContributionEntity> = emptyList(),
    val recurring: List<RecurringItemEntity> = emptyList(),
    val senderNames: List<String> = emptyList(),
    val budgetAlertsEnabled: Boolean = false,
    val incomeEntries: List<IncomeEntryEntity> = emptyList(),
    val incomeDocuments: List<IncomeDocumentEntity> = emptyList(),
    val freedomProfile: FreedomProfileEntity? = null,
    val debts: List<DebtEntity> = emptyList(),
    val alertStates: List<AlertStateEntity> = emptyList()
)

object EncryptedTransactionBackup {
    private const val VERSION = 4
    private const val SALT_SIZE = 16
    private const val IV_SIZE = 12
    private const val TAG_BITS = 128
    private const val KEY_BITS = 256
    private const val ITERATIONS = 210_000
    /** New backups are capped lower so encryption never needs multi-megabyte buffers. */
    private const val MAX_BACKUP_SIZE = 8 * 1024 * 1024

    /** Older, larger backups are still accepted when restoring. */
    private const val MAX_BACKUP_READ_SIZE = 64 * 1024 * 1024
    private const val MAX_TRANSACTIONS = 200_000
    private const val MAX_TEXT_BYTES = 1_000_000
    private val MAGIC = "PESATRAQ".toByteArray(Charsets.US_ASCII)

    fun write(transactions: List<TransactionEntity>, passphrase: CharArray, output: OutputStream) {
        write(BackupSnapshot(transactions = transactions), passphrase, output)
    }

    fun write(snapshot: BackupSnapshot, passphrase: CharArray, output: OutputStream) {
        try {
            require(passphrase.size >= 8) { "Backup password must contain at least 8 characters" }
            require(snapshot.transactions.size <= MAX_TRANSACTIONS) { "Too many transactions for a backup" }
            val salt = ByteArray(SALT_SIZE).also(SecureRandom()::nextBytes)
            val iv = ByteArray(IV_SIZE).also(SecureRandom()::nextBytes)
            val cipher = cipher(Cipher.ENCRYPT_MODE, passphrase, salt, iv)
            val payload = BoundedByteArrayOutputStream(
                MAX_BACKUP_SIZE - SALT_SIZE - IV_SIZE - MAGIC.size - 4 - TAG_BITS / 8
            )
            DataOutputStream(payload).use { data ->
                data.writeInt(snapshot.transactions.size)
                snapshot.transactions.forEach { transaction -> data.writeTransaction(transaction) }
                data.writeInt(snapshot.budgets.size)
                snapshot.budgets.forEach { data.writeBudget(it) }
                data.writeInt(snapshot.goals.size)
                snapshot.goals.forEach { data.writeGoal(it) }
                data.writeInt(snapshot.goalContributions.size)
                snapshot.goalContributions.forEach { data.writeGoalContribution(it) }
                data.writeInt(snapshot.recurring.size)
                snapshot.recurring.forEach { data.writeRecurring(it) }
                data.writeInt(snapshot.senderNames.size)
                snapshot.senderNames.forEach { data.writeString(it) }
                data.writeBoolean(snapshot.budgetAlertsEnabled)
                // Version 4: income ledger, documents, freedom plan and alert state.
                data.writeInt(snapshot.incomeDocuments.size)
                snapshot.incomeDocuments.forEach { data.writeIncomeDocument(it) }
                data.writeInt(snapshot.incomeEntries.size)
                snapshot.incomeEntries.forEach { data.writeIncomeEntry(it) }
                data.writeBoolean(snapshot.freedomProfile != null)
                snapshot.freedomProfile?.let { data.writeFreedomProfile(it) }
                data.writeInt(snapshot.debts.size)
                snapshot.debts.forEach { data.writeDebt(it) }
                data.writeInt(snapshot.alertStates.size)
                snapshot.alertStates.forEach { data.writeAlertState(it) }
            }
            require(payload.size() + SALT_SIZE + IV_SIZE + MAGIC.size + 4 + TAG_BITS / 8 <= MAX_BACKUP_SIZE) {
                "Backup file is too large"
            }
            val plaintext = payload.toByteArray()
            val encrypted = try {
                cipher.doFinal(plaintext)
            } finally {
                plaintext.fill(0)
                payload.clear()
            }
            DataOutputStream(output).use { data ->
                data.write(MAGIC)
                data.writeInt(VERSION)
                data.write(salt)
                data.write(iv)
                data.write(encrypted)
                data.flush()
            }
        } finally {
            passphrase.fill('\u0000')
        }
    }

    fun read(input: InputStream, passphrase: CharArray): List<TransactionEntity> {
        return readSnapshot(input, passphrase).transactions
    }

    fun readSnapshot(input: InputStream, passphrase: CharArray): BackupSnapshot {
        try {
            require(passphrase.size >= 8) { "Backup password must contain at least 8 characters" }
            val bytes = input.readBounded()
            require(bytes.size >= MAGIC.size + 4 + SALT_SIZE + IV_SIZE + TAG_BITS / 8) {
                "Backup file is incomplete"
            }
            val data = DataInputStream(ByteArrayInputStream(bytes))
            val magic = ByteArray(MAGIC.size).also(data::readFully)
            require(magic.contentEquals(MAGIC)) { "This is not a PesaTraQ backup" }
            val version = data.readInt()
            require(version in 1..VERSION) { "This backup version is not supported" }
            val salt = ByteArray(SALT_SIZE).also(data::readFully)
            val iv = ByteArray(IV_SIZE).also(data::readFully)
            val encrypted = ByteArray(data.available()).also(data::readFully)
            val plaintext = try {
                cipher(Cipher.DECRYPT_MODE, passphrase, salt, iv).doFinal(encrypted)
            } catch (error: AEADBadTagException) {
                throw IllegalArgumentException("The password is incorrect or the backup is damaged", error)
            }
            try {
                DataInputStream(ByteArrayInputStream(plaintext)).use { payload ->
                    val count = payload.readInt()
                    require(count in 0..MAX_TRANSACTIONS) { "Backup transaction count is invalid" }
                    val transactions = List(count) { payload.readTransaction(version) }
                    if (version == 1) {
                        require(payload.available() == 0) { "Backup contains invalid trailing data" }
                        return BackupSnapshot(transactions = transactions)
                    }
                    val budgetCount = payload.readInt()
                    require(budgetCount in 0..MAX_TRANSACTIONS) { "Backup budget count is invalid" }
                    val budgets = List(budgetCount) { payload.readBudget() }
                    val goalCount = payload.readInt()
                    require(goalCount in 0..MAX_TRANSACTIONS) { "Backup goal count is invalid" }
                    val goals = List(goalCount) { payload.readGoal() }
                    val contributionCount = payload.readInt()
                    require(contributionCount in 0..MAX_TRANSACTIONS) { "Backup contribution count is invalid" }
                    val goalContributions = List(contributionCount) { payload.readGoalContribution() }
                    val recurringCount = payload.readInt()
                    require(recurringCount in 0..MAX_TRANSACTIONS) { "Backup recurring count is invalid" }
                    val recurring = List(recurringCount) { payload.readRecurring() }
                    val senderCount = payload.readInt()
                    require(senderCount in 0..1_000) { "Backup sender count is invalid" }
                    val senderNames = List(senderCount) { payload.readString() }
                    val budgetAlertsEnabled = payload.readBoolean()
                    if (version < 4) {
                        require(payload.available() == 0) { "Backup contains invalid trailing data" }
                        return BackupSnapshot(
                            transactions = transactions,
                            budgets = budgets,
                            goals = goals,
                            goalContributions = goalContributions,
                            recurring = recurring,
                            senderNames = senderNames,
                            budgetAlertsEnabled = budgetAlertsEnabled
                        )
                    }
                    val documentCount = payload.readInt()
                    require(documentCount in 0..MAX_TRANSACTIONS) { "Backup document count is invalid" }
                    val incomeDocuments = List(documentCount) { payload.readIncomeDocument() }
                    val incomeEntryCount = payload.readInt()
                    require(incomeEntryCount in 0..MAX_TRANSACTIONS) { "Backup income count is invalid" }
                    val incomeEntries = List(incomeEntryCount) { payload.readIncomeEntry() }
                    val hasProfile = payload.readBoolean()
                    val freedomProfile = if (hasProfile) payload.readFreedomProfile() else null
                    val debtCount = payload.readInt()
                    require(debtCount in 0..MAX_TRANSACTIONS) { "Backup debt count is invalid" }
                    val debts = List(debtCount) { payload.readDebt() }
                    val alertCount = payload.readInt()
                    require(alertCount in 0..MAX_TRANSACTIONS) { "Backup alert count is invalid" }
                    val alertStates = List(alertCount) { payload.readAlertState() }
                    require(payload.available() == 0) { "Backup contains invalid trailing data" }
                    return BackupSnapshot(
                        transactions = transactions,
                        budgets = budgets,
                        goals = goals,
                        goalContributions = goalContributions,
                        recurring = recurring,
                        senderNames = senderNames,
                        budgetAlertsEnabled = budgetAlertsEnabled,
                        incomeEntries = incomeEntries,
                        incomeDocuments = incomeDocuments,
                        freedomProfile = freedomProfile,
                        debts = debts,
                        alertStates = alertStates
                    )
                }
            } finally {
                plaintext.fill(0)
            }
        } finally {
            passphrase.fill('\u0000')
        }
    }

    private fun cipher(mode: Int, passphrase: CharArray, salt: ByteArray, iv: ByteArray): Cipher {
        val spec = PBEKeySpec(passphrase, salt, ITERATIONS, KEY_BITS)
        val key = try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, iv))
            key.fill(0)
        }
    }

    private fun DataOutputStream.writeTransaction(transaction: TransactionEntity) {
        writeNullableString(transaction.code)
        writeString(transaction.sender)
        writeString(transaction.source.name)
        writeString(transaction.type.name)
        writeLong(transaction.amountCents)
        writeLong(transaction.feeCents)
        writeNullableLong(transaction.balanceCents)
        writeString(transaction.counterparty)
        writeString(transaction.counterpartyKey)
        writeNullableString(transaction.reference)
        writeLong(transaction.categoryId)
        writeString(transaction.note)
        writeLong(transaction.timestamp)
        writeNullableLong(transaction.smsId)
        writeString(transaction.rawBody)
        writeString(transaction.dedupeKey)
        writeBoolean(transaction.hidden)
        writeBoolean(transaction.userEdited)
        writeLong(transaction.createdAt)
        // Version 3 and later record the currency. Older backups default to KES.
        writeString(transaction.currency)
    }

    private fun DataInputStream.readTransaction(version: Int) = TransactionEntity(
        code = readNullableString(),
        sender = readString(),
        source = enumValueOf<TxSource>(readString()),
        type = enumValueOf<TxType>(readString()),
        amountCents = readLong(),
        feeCents = readLong(),
        balanceCents = readNullableLong(),
        counterparty = readString(),
        counterpartyKey = readString(),
        reference = readNullableString(),
        categoryId = readLong(),
        note = readString(),
        timestamp = readLong(),
        smsId = readNullableLong(),
        rawBody = readString(),
        dedupeKey = readString(),
        hidden = readBoolean(),
        userEdited = readBoolean(),
        createdAt = readLong(),
        currency = if (version >= 3) readString() else "KES"
    )

    private fun DataOutputStream.writeString(value: String) {
        val bytes = value.toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_TEXT_BYTES) { "A transaction field is too long to back up" }
        writeInt(bytes.size)
        write(bytes)
    }

    private fun DataInputStream.readString(): String {
        val size = readInt()
        require(size in 0..MAX_TEXT_BYTES && size <= available()) { "Backup text field is invalid" }
        return ByteArray(size).also(::readFully).toString(Charsets.UTF_8)
    }

    private fun DataOutputStream.writeNullableString(value: String?) {
        writeBoolean(value != null)
        if (value != null) writeString(value)
    }

    private fun DataInputStream.readNullableString(): String? =
        if (readBoolean()) readString() else null

    private fun DataOutputStream.writeNullableLong(value: Long?) {
        writeBoolean(value != null)
        if (value != null) writeLong(value)
    }

    private fun DataInputStream.readNullableLong(): Long? =
        if (readBoolean()) readLong() else null

    private fun DataOutputStream.writeBudget(value: BudgetEntity) {
        writeLong(value.id)
        writeNullableLong(value.categoryId)
        writeLong(value.monthlyLimitCents)
    }

    private fun DataInputStream.readBudget() = BudgetEntity(
        id = readLong(),
        categoryId = readNullableLong(),
        monthlyLimitCents = readLong()
    )

    private fun DataOutputStream.writeGoal(value: SavingsGoalEntity) {
        writeLong(value.id)
        writeString(value.name)
        writeLong(value.targetCents)
        writeLong(value.savedCents)
        writeNullableLong(value.deadline)
        writeLong(value.createdAt)
    }

    private fun DataInputStream.readGoal() = SavingsGoalEntity(
        id = readLong(),
        name = readString(),
        targetCents = readLong(),
        savedCents = readLong(),
        deadline = readNullableLong(),
        createdAt = readLong()
    )

    private fun DataOutputStream.writeGoalContribution(value: GoalContributionEntity) {
        writeLong(value.id)
        writeLong(value.goalId)
        writeLong(value.amountCents)
        writeLong(value.timestamp)
        writeString(value.note)
    }

    private fun DataInputStream.readGoalContribution() = GoalContributionEntity(
        id = readLong(),
        goalId = readLong(),
        amountCents = readLong(),
        timestamp = readLong(),
        note = readString()
    )

    private fun DataOutputStream.writeRecurring(value: RecurringItemEntity) {
        writeLong(value.id)
        writeString(value.counterpartyKey)
        writeString(value.displayName)
        writeLong(value.categoryId)
        writeLong(value.averageAmountCents)
        writeInt(value.periodDays)
        writeLong(value.lastSeen)
        writeLong(value.nextExpected)
        writeBoolean(value.active)
    }

    private fun DataInputStream.readRecurring() = RecurringItemEntity(
        id = readLong(),
        counterpartyKey = readString(),
        displayName = readString(),
        categoryId = readLong(),
        averageAmountCents = readLong(),
        periodDays = readInt(),
        lastSeen = readLong(),
        nextExpected = readLong(),
        active = readBoolean()
    )

    private fun DataOutputStream.writeIncomeDocument(value: IncomeDocumentEntity) {
        writeLong(value.id)
        writeString(value.type)
        writeString(value.issuer)
        writeNullableLong(value.periodStart)
        writeNullableLong(value.periodEnd)
        writeString(value.fileName)
        writeString(value.contentHash)
        writeDouble(value.ocrConfidence)
        writeString(value.status)
        writeString(value.source)
        writeInt(value.entryCount)
        writeLong(value.createdAt)
    }

    private fun DataInputStream.readIncomeDocument() = IncomeDocumentEntity(
        id = readLong(),
        type = readString(),
        issuer = readString(),
        periodStart = readNullableLong(),
        periodEnd = readNullableLong(),
        fileName = readString(),
        contentHash = readString(),
        ocrConfidence = readDouble(),
        status = readString(),
        source = readString(),
        entryCount = readInt(),
        createdAt = readLong()
    )

    private fun DataOutputStream.writeIncomeEntry(value: IncomeEntryEntity) {
        writeLong(value.id)
        writeString(value.category.name)
        writeLong(value.amountCents)
        writeString(value.currency)
        writeLong(value.timestamp)
        writeString(value.description)
        writeBoolean(value.recurring)
        writeBoolean(value.includedInIncome)
        writeString(value.source)
        writeNullableLong(value.documentId)
        writeString(value.sourceText)
        writeDouble(value.confidence)
        writeLong(value.createdAt)
    }

    private fun DataInputStream.readIncomeEntry(): IncomeEntryEntity {
        val id = readLong()
        val category = runCatching { IncomeCategory.valueOf(readString()) }
            .getOrDefault(IncomeCategory.OTHER)
        return IncomeEntryEntity(
            id = id,
            category = category,
            amountCents = readLong(),
            currency = readString(),
            timestamp = readLong(),
            description = readString(),
            recurring = readBoolean(),
            includedInIncome = readBoolean(),
            source = readString(),
            documentId = readNullableLong(),
            sourceText = readString(),
            confidence = readDouble(),
            createdAt = readLong()
        )
    }

    private fun DataOutputStream.writeFreedomProfile(value: FreedomProfileEntity) {
        writeLong(value.id)
        writeInt(value.age)
        writeInt(value.targetAge)
        writeLong(value.savingsCents)
        writeLong(value.investmentsCents)
        writeLong(value.targetMonthlySpendCents)
        writeDouble(value.returnRatePercent)
        writeDouble(value.inflationRatePercent)
        writeDouble(value.withdrawalRatePercent)
        writeInt(value.needsPercent)
        writeInt(value.wantsPercent)
        writeInt(value.savingsPercent)
        writeInt(value.emergencyMonths)
        writeString(value.payoffStrategy)
        writeBoolean(value.alertsEnabled)
        writeInt(value.quietStartHour)
        writeInt(value.quietEndHour)
        writeLong(value.updatedAt)
    }

    private fun DataInputStream.readFreedomProfile() = FreedomProfileEntity(
        id = readLong(),
        age = readInt(),
        targetAge = readInt(),
        savingsCents = readLong(),
        investmentsCents = readLong(),
        targetMonthlySpendCents = readLong(),
        returnRatePercent = readDouble(),
        inflationRatePercent = readDouble(),
        withdrawalRatePercent = readDouble(),
        needsPercent = readInt(),
        wantsPercent = readInt(),
        savingsPercent = readInt(),
        emergencyMonths = readInt(),
        payoffStrategy = readString(),
        alertsEnabled = readBoolean(),
        quietStartHour = readInt(),
        quietEndHour = readInt(),
        updatedAt = readLong()
    )

    private fun DataOutputStream.writeDebt(value: DebtEntity) {
        writeLong(value.id)
        writeString(value.name)
        writeLong(value.balanceCents)
        writeDouble(value.annualRatePercent)
        writeLong(value.minimumPaymentCents)
        writeLong(value.createdAt)
    }

    private fun DataInputStream.readDebt() = DebtEntity(
        id = readLong(),
        name = readString(),
        balanceCents = readLong(),
        annualRatePercent = readDouble(),
        minimumPaymentCents = readLong(),
        createdAt = readLong()
    )

    private fun DataOutputStream.writeAlertState(value: AlertStateEntity) {
        writeString(value.alertKey)
        writeString(value.level)
        writeLong(value.snoozedUntil)
        writeInt(value.snoozeCount)
        writeLong(value.updatedAt)
    }

    private fun DataInputStream.readAlertState() = AlertStateEntity(
        alertKey = readString(),
        level = readString(),
        snoozedUntil = readLong(),
        snoozeCount = readInt(),
        updatedAt = readLong()
    )

    private fun InputStream.readBounded(): ByteArray {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val count = read(buffer)
            if (count < 0) break
            total += count
            require(total <= MAX_BACKUP_READ_SIZE) { "Backup file is too large" }
            output.write(buffer, 0, count)
        }
        return output.toByteArray()
    }

    private class BoundedByteArrayOutputStream(private val maximumSize: Int) : ByteArrayOutputStream() {
        override fun write(value: Int) {
            require(count < maximumSize) { "Backup file is too large" }
            super.write(value)
        }

        override fun write(buffer: ByteArray, offset: Int, length: Int) {
            require(length <= maximumSize - count) { "Backup file is too large" }
            super.write(buffer, offset, length)
        }

        fun clear() {
            buf.fill(0)
            reset()
        }
    }
}
