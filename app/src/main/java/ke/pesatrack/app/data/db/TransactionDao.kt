package ke.pesatrack.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface TransactionDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(transactions: List<TransactionEntity>): List<Long>

    @Query("SELECT * FROM transactions WHERE timestamp >= :start AND timestamp < :end ORDER BY timestamp, id")
    suspend fun byRange(start: Long, end: Long): List<TransactionEntity>

    @Query(
        """SELECT * FROM transactions
           WHERE timestamp >= :start AND timestamp < :end
             AND hidden = 0 AND duplicateOfId IS NULL
           ORDER BY timestamp DESC, id DESC"""
    )
    suspend fun visibleByRange(start: Long, end: Long): List<TransactionEntity>

    @Query(
        """SELECT * FROM transactions
           WHERE hidden = 0 AND duplicateOfId IS NULL
           ORDER BY timestamp DESC, id DESC
           LIMIT :limit"""
    )
    suspend fun recentVisible(limit: Int): List<TransactionEntity>

    /**
     * The Activity tab lists the full history, but it never renders the original SMS body.
     * Blanking it in SQL keeps a few thousand message bodies out of the Java heap.
     */
    @Query(
        """SELECT id, code, sender, source, type, amountCents, feeCents, balanceCents,
                  counterparty, counterpartyKey, reference, categoryId, note, timestamp,
                  smsId, '' AS rawBody, dedupeKey, duplicateOfId, userEdited, hidden,
                  createdAt, currency, simSubscriptionId, simSlotIndex, simLabel
           FROM transactions
           WHERE hidden = 0 AND duplicateOfId IS NULL
           ORDER BY timestamp DESC, id DESC"""
    )
    suspend fun visibleForUi(): List<TransactionEntity>

    /**
     * Full-text transaction search including the original SMS body, sender, amount,
     * reference, note, counterparty and SIM label. Only used when the user types a query.
     */
    @Query(
        """SELECT * FROM transactions
           WHERE hidden = 0 AND duplicateOfId IS NULL
             AND (
                 :query = ''
                 OR counterparty LIKE '%' || :query || '%' COLLATE NOCASE
                 OR note LIKE '%' || :query || '%' COLLATE NOCASE
                 OR reference LIKE '%' || :query || '%' COLLATE NOCASE
                 OR rawBody LIKE '%' || :query || '%' COLLATE NOCASE
                 OR sender LIKE '%' || :query || '%' COLLATE NOCASE
                 OR type LIKE '%' || :query || '%' COLLATE NOCASE
                 OR simLabel LIKE '%' || :query || '%' COLLATE NOCASE
                 OR printf('%.2f', amountCents / 100.0) LIKE '%' || :query || '%'
             )
           ORDER BY timestamp DESC, id DESC"""
    )
    suspend fun searchVisible(query: String): List<TransactionEntity>

    /**
     * Wallet classification looks at the SMS body for PesaLink notices, so this on-demand
     * query keeps it only for the wallet breakdown screen.
     */
    @Query(
        """SELECT * FROM transactions
           WHERE hidden = 0 AND duplicateOfId IS NULL
           ORDER BY timestamp DESC, id DESC"""
    )
    suspend fun visibleForWalletBreakdown(): List<TransactionEntity>

    /**
     * Only the rows WalletBalance needs: balance snapshots, Fuliza activity and messages
     * that report an outstanding balance. This avoids loading the whole MPESA history.
     */
    @Query(
        """SELECT * FROM transactions
           WHERE source IN ('MPESA', 'AIRTEL') AND hidden = 0 AND duplicateOfId IS NULL
             AND (balanceCents IS NOT NULL
                  OR type IN ('FULIZA_DRAW', 'FULIZA_REPAY')
                  OR rawBody LIKE '%outstanding%')
           ORDER BY timestamp, id"""
    )
    suspend fun walletBalanceRows(): List<TransactionEntity>

    /**
     * Rows needed to track Fuliza and other mobile loan balances automatically: draws,
     * repayments and Fuliza messages that report a total outstanding amount.
     */
    @Query(
        """SELECT * FROM transactions
           WHERE hidden = 0 AND duplicateOfId IS NULL
             AND (type IN ('FULIZA_DRAW', 'FULIZA_REPAY', 'LOAN_DRAW', 'LOAN_REPAY')
                  OR source = 'LOAN_APP'
                  OR rawBody LIKE '%Fuliza%outstanding%')
           ORDER BY timestamp, id"""
    )
    suspend fun mobileLoanRows(): List<TransactionEntity>

    /**
     * Recurring detection only considers the Subscriptions and Utilities categories, so
     * narrow the scan in SQL instead of walking every transaction.
     */
    @Query(
        """SELECT transactions.* FROM transactions
           INNER JOIN categories ON categories.id = transactions.categoryId
           WHERE categories.kind = 'EXPENSE'
             AND categories.name IN ('Subscriptions', 'Utilities')
             AND transactions.hidden = 0 AND transactions.duplicateOfId IS NULL
             AND transactions.amountCents > 0
           ORDER BY transactions.timestamp, transactions.id"""
    )
    suspend fun recurringCandidates(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE duplicateOfId IS NULL ORDER BY timestamp DESC, id DESC")
    suspend fun forBackup(): List<TransactionEntity>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun countAll(): Int

    @Query(
        """SELECT
             COALESCE(SUM(CASE WHEN categories.kind = 'INCOME' AND transactions.currency = 'KES' THEN transactions.amountCents ELSE 0 END), 0) AS incomeCents,
             COALESCE(SUM(CASE WHEN categories.kind = 'EXPENSE' AND transactions.currency = 'KES' THEN transactions.amountCents + transactions.feeCents ELSE 0 END), 0) AS expenseCents,
             COUNT(transactions.id) AS transactionCount
           FROM transactions
           INNER JOIN categories ON categories.id = transactions.categoryId
           WHERE transactions.timestamp >= :start AND transactions.timestamp < :end
             AND transactions.hidden = 0 AND transactions.duplicateOfId IS NULL"""
    )
    suspend fun summary(start: Long, end: Long): PeriodSummary

    @Query(
        """SELECT categories.id AS categoryId, categories.name AS categoryName,
                  categories.nameSw AS categoryNameSw, categories.colorHex AS colorHex,
                  SUM(transactions.amountCents + transactions.feeCents) AS totalCents
           FROM transactions
           INNER JOIN categories ON categories.id = transactions.categoryId
           WHERE transactions.timestamp >= :start AND transactions.timestamp < :end
             AND categories.kind = 'EXPENSE'
             AND transactions.currency = 'KES'
             AND transactions.hidden = 0 AND transactions.duplicateOfId IS NULL
           GROUP BY categories.id
           ORDER BY totalCents DESC"""
    )
    suspend fun expenseTotalsByCategory(start: Long, end: Long): List<CategorySpend>

    @Query(
        """SELECT categoryId, SUM(amountCents) AS totalCents
           FROM transactions
           WHERE timestamp >= :start AND timestamp < :end
             AND currency = 'KES'
             AND hidden = 0 AND duplicateOfId IS NULL
           GROUP BY categoryId"""
    )
    suspend fun categoryTotals(start: Long, end: Long): List<CategoryTotal>

    @Query("SELECT * FROM transactions WHERE dedupeKey = :key LIMIT 1")
    suspend fun byDedupeKey(key: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE smsId = :smsId LIMIT 1")
    suspend fun bySmsId(smsId: Long): TransactionEntity?

    /**
     * Older imports stored some rows without an SMS id. Matching the original body lets a
     * re-parse hide an advert that was previously mistaken for a transaction, even when the
     * user later adjusted its category.
     */
    @Query(
        """SELECT * FROM transactions
           WHERE rawBody = :rawBody AND hidden = 0
           ORDER BY id
           LIMIT 1"""
    )
    suspend fun autoEntryByRawBody(rawBody: String): TransactionEntity?

    /**
     * Finds the M-PESA payment that paid for a prepaid utility token so the token SMS
     * does not create a second, double-counted expense.
     */
    @Query(
        """SELECT * FROM transactions
           WHERE amountCents = :amountCents AND currency = :currency
             AND timestamp BETWEEN :start AND :end
             AND hidden = 0 AND duplicateOfId IS NULL
             AND (UPPER(counterparty) LIKE '%KPLC%' OR UPPER(counterparty) LIKE '%KENYA POWER%')
           ORDER BY ABS(timestamp - :anchor)
           LIMIT 1"""
    )
    suspend fun matchingUtilityPayment(
        amountCents: Long,
        currency: String,
        start: Long,
        end: Long,
        anchor: Long
    ): TransactionEntity?

    @Query("UPDATE transactions SET reference = :reference WHERE id = :id AND userEdited = 0")
    suspend fun updateReference(id: Long, reference: String)

    @Query("SELECT * FROM transactions WHERE source = :source AND code = :code AND type = :type LIMIT 1")
    suspend fun byCodeType(
        source: ke.pesatrack.app.domain.TxSource,
        code: String,
        type: ke.pesatrack.app.domain.TxType
    ): TransactionEntity?

    @Query("UPDATE transactions SET timestamp = :timestamp WHERE id = :id")
    suspend fun updateTimestamp(id: Long, timestamp: Long)

    @Query(
        """SELECT * FROM transactions
           WHERE source = :source AND type = :type AND amountCents = :amountCents
             AND currency = :currency AND timestamp = :timestamp
           LIMIT 1"""
    )
    suspend fun sameEvent(
        source: ke.pesatrack.app.domain.TxSource,
        type: ke.pesatrack.app.domain.TxType,
        amountCents: Long,
        currency: String,
        timestamp: Long
    ): TransactionEntity?

    @Query("UPDATE transactions SET categoryId = :categoryId, userEdited = 1 WHERE id = :id")
    suspend fun updateCategory(id: Long, categoryId: Long)

    @Query(
        """UPDATE transactions SET categoryId = :categoryId
           WHERE counterpartyKey = :counterpartyKey AND userEdited = 0"""
    )
    suspend fun updateCategoryForCounterparty(counterpartyKey: String, categoryId: Long): Int

    @Query("UPDATE transactions SET categoryId = :categoryId WHERE id = :id AND userEdited = 0")
    suspend fun assignCategory(id: Long, categoryId: Long)

    @Query("UPDATE transactions SET hidden = 1 WHERE id = :id")
    suspend fun hide(id: Long)

    @Query(
        """UPDATE transactions SET simLabel = :label
           WHERE (simSlotIndex = :slot OR (:slot = -1 AND simLabel = :oldLabel))
             AND (:subId IS NULL OR simSubscriptionId = :subId OR simSubscriptionId IS NULL)"""
    )
    suspend fun updateSimLabel(label: String, slot: Int, subId: Int?, oldLabel: String)

    @Query("UPDATE transactions SET simLabel = :label WHERE simSlotIndex = :slot")
    suspend fun updateSimLabelBySlot(slot: Int, label: String)

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun byId(id: Long): TransactionEntity?
}

data class PeriodSummary(
    val incomeCents: Long,
    val expenseCents: Long,
    val transactionCount: Int
)

data class CategorySpend(
    val categoryId: Long,
    val categoryName: String,
    val categoryNameSw: String,
    val colorHex: String,
    val totalCents: Long
)
