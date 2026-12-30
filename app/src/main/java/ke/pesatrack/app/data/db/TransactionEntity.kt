package ke.pesatrack.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["categoryId"]),
        Index(value = ["counterpartyKey"]),
        Index(value = ["type"]),
        Index(value = ["dedupeKey"], unique = true)
    ]
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String? = null,
    val sender: String,
    val source: TxSource,
    val type: TxType,
    val amountCents: Long,
    val feeCents: Long = 0,
    val balanceCents: Long? = null,
    val counterparty: String,
    val counterpartyKey: String,
    val reference: String? = null,
    val categoryId: Long,
    val note: String = "",
    val timestamp: Long,
    val smsId: Long? = null,
    val rawBody: String,
    val dedupeKey: String,
    val duplicateOfId: Long? = null,
    val userEdited: Boolean = false,
    val hidden: Boolean = false,
    val createdAt: Long,
    /**
     * ISO-ish currency code for the amount. Almost every alert is KES, but bank card
     * authorisations can be in USD, ZAR, EUR or GBP. Keeping the code lets the UI show
     * each transaction in its own currency instead of mislabelling it as shillings.
     */
    val currency: String = "KES",
    /** Subscription id reported by the phone for dual-SIM SMS delivery, when available. */
    val simSubscriptionId: Int? = null,
    /** Zero-based SIM slot that received the message, when available. */
    val simSlotIndex: Int? = null,
    /** Friendly SIM name captured or renamed by the user. */
    val simLabel: String? = null
)

data class CategoryTotal(
    val categoryId: Long,
    val totalCents: Long
)
