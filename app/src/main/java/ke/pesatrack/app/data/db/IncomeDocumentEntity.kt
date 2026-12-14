package ke.pesatrack.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A document the user imported. The original file is not retained: statement text is
 * parsed on device and only the reviewable income lines plus this metadata are stored.
 */
@Entity(
    tableName = "income_documents",
    indices = [Index(value = ["contentHash"])]
)
data class IncomeDocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** PAYSLIP, BANK_STATEMENT, PROFIT_LOSS or OTHER. */
    val type: String = "OTHER",
    val issuer: String = "",
    val periodStart: Long? = null,
    val periodEnd: Long? = null,
    val fileName: String = "",
    val contentHash: String = "",
    val ocrConfidence: Double = 0.0,
    /** SAVED, REVIEW or REJECTED. */
    val status: String = "SAVED",
    /** FILE, PHOTO or TEXT. */
    val source: String = "FILE",
    val entryCount: Int = 0,
    val createdAt: Long = 0
)
