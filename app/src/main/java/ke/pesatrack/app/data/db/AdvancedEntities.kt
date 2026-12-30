package ke.pesatrack.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A scheduled payout, payment or expected incoming transfer. [recurrenceDays] = 0 means
 * a monthly plan on [dueDayOfMonth]; any positive value repeats every N days.
 */
@Entity(tableName = "payout_plans", indices = [Index(value = ["nextDueAt"])])
data class PayoutPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val counterparty: String,
    val amountCents: Long,
    /** PAYOUT, PAYMENT or INCOME. */
    val direction: String,
    val recurrenceDays: Int = 0,
    val dueDayOfMonth: Int = 1,
    val nextDueAt: Long,
    val enabled: Boolean = true,
    val note: String = "",
    val lastMatchedTransactionId: Long? = null,
    val lastMatchedAt: Long? = null,
    val createdAt: Long = 0
)

/** User-defined keyword groups for personalised Insights analytics. */
@Entity(tableName = "insight_keyword_rules")
data class InsightKeywordRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    /** Comma-separated keywords matched case-insensitively against merchant, note and SMS body. */
    val keywords: String,
    val colorHex: String = "#26A69A",
    val enabled: Boolean = true,
    val builtIn: Boolean = false,
    val createdAt: Long = 0
)

/** Replies returned by the user's installed AI agent after sharing an Insights prompt. */
@Entity(tableName = "ai_insights", indices = [Index(value = ["createdAt"])])
data class AiInsightEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val prompt: String,
    val response: String,
    val createdAt: Long
)
