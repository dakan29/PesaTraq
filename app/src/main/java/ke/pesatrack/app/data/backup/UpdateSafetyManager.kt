package ke.pesatrack.app.data.backup

import android.content.Context
import android.util.Base64
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import ke.pesatrack.app.BuildConfig
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.DbKeyProvider
import ke.pesatrack.app.data.sms.BudgetNotifications
import ke.pesatrack.app.data.sms.SenderAllowlist

enum class UpdateRecoveryResult { NONE, VERIFIED, RESTORED, FAILED }

/**
 * Protects local data around in-app updates. Before launching the installer the app writes
 * an encrypted snapshot into private storage. On the next launch it checks that the
 * database still holds every saved row; if an update damaged or emptied it, the snapshot is
 * restored. In both cases the snapshot is deleted only after the check or restore succeeds,
 * so this safety copy never lingers on disk.
 */
class UpdateSafetyManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val keyProvider: DbKeyProvider
) {
    private val snapshotFile: File get() = File(context.filesDir, SNAPSHOT_NAME)
    private val metaFile: File get() = File(context.filesDir, META_NAME)

    suspend fun hasPendingSnapshot(): Boolean = snapshotFile.isFile

    suspend fun saveBeforeUpdate(
        database: AppDatabase,
        senderAllowlist: SenderAllowlist,
        budgetNotifications: BudgetNotifications
    ): Boolean {
        return try {
            val snapshot = BackupRepository.load(database, senderAllowlist, budgetNotifications)
            val key = passphraseChars()
            try {
                val temp = File(context.filesDir, "$SNAPSHOT_NAME.tmp")
                temp.outputStream().use { output ->
                    EncryptedTransactionBackup.write(snapshot, key, output)
                }
                if (snapshotFile.exists()) snapshotFile.delete()
                if (!temp.renameTo(snapshotFile)) {
                    temp.delete()
                    error("Could not keep the update safety snapshot")
                }
                metaFile.writeText(
                    "${BuildConfig.VERSION_CODE}\n${BuildConfig.VERSION_NAME}\n${System.currentTimeMillis()}"
                )
            } finally {
                key.fill('\u0000')
            }
            true
        } catch (error: Exception) {
            Log.e(TAG, "Could not save pre-update safety snapshot", error)
            false
        }
    }

    suspend fun verifyAndRecover(
        database: AppDatabase,
        senderAllowlist: SenderAllowlist,
        budgetNotifications: BudgetNotifications
    ): UpdateRecoveryResult {
        if (!snapshotFile.isFile) return UpdateRecoveryResult.NONE
        val key = passphraseChars()
        return try {
            val snapshot = snapshotFile.inputStream().use { input ->
                EncryptedTransactionBackup.readSnapshot(input, key)
            }
            val counts = BackupRepository.counts(database)
            val savedTransactions = snapshot.transactions.size
            val currentTransactions = counts["transactions"] ?: 0
            val savedBudgets = snapshot.budgets.size
            val currentBudgets = counts["budgets"] ?: 0
            val savedDebts = snapshot.debts.size
            val currentDebts = counts["debts"] ?: 0
            val savedIncome = snapshot.incomeEntries.size
            val currentIncome = counts["incomes"] ?: 0
            val dataMissing = currentTransactions < savedTransactions ||
                currentBudgets < savedBudgets ||
                currentDebts < savedDebts ||
                currentIncome < savedIncome
            if (dataMissing) {
                BackupRepository.restore(database, snapshot, senderAllowlist, budgetNotifications)
                deleteSnapshot()
                UpdateRecoveryResult.RESTORED
            } else {
                deleteSnapshot()
                UpdateRecoveryResult.VERIFIED
            }
        } catch (error: Exception) {
            Log.e(TAG, "Could not verify the update safety snapshot", error)
            UpdateRecoveryResult.FAILED
        } finally {
            key.fill('\u0000')
        }
    }

    private suspend fun passphraseChars(): CharArray =
        Base64.encodeToString(keyProvider.passphrase(), Base64.NO_WRAP).toCharArray()

    private fun deleteSnapshot() {
        runCatching { snapshotFile.delete() }
        runCatching { metaFile.delete() }
    }

    private companion object {
        const val TAG = "PesaTraQ.UpdateSafety"
        const val SNAPSHOT_NAME = "update_safety_snapshot.pqt"
        const val META_NAME = "update_safety_snapshot.meta"
    }
}
