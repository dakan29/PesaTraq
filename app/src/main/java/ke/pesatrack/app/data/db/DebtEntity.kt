package ke.pesatrack.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "debts")
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val balanceCents: Long,
    val annualRatePercent: Double,
    val minimumPaymentCents: Long,
    val createdAt: Long = 0,
    val lender: String = "",
    val dueDayOfMonth: Int = 1,
    val lastPaymentAt: Long? = null
)
