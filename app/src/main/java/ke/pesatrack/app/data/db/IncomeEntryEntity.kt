package ke.pesatrack.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ke.pesatrack.app.domain.IncomeCategory

/**
 * One verified income line. Amounts are stored as cents, like every other money value
 * in PesaTraQ. Loan inflows and transfers between the user's own accounts are kept for
 * completeness but excluded from planning income.
 */
@Entity(
    tableName = "income_entries",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["documentId"])
    ]
)
data class IncomeEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: IncomeCategory,
    val amountCents: Long,
    val currency: String = "KES",
    val timestamp: Long,
    val description: String = "",
    val recurring: Boolean = false,
    val includedInIncome: Boolean = true,
    /** MANUAL, STATEMENT, PAYSLIP or PROFIT_LOSS. */
    val source: String = "MANUAL",
    val documentId: Long? = null,
    val sourceText: String = "",
    val confidence: Double = 1.0,
    val createdAt: Long = 0
)
