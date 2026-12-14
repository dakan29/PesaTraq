package ke.pesatrack.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * The single financial-freedom plan. Defaults follow the PRD: 10 % return,
 * 6 % inflation, a 4 % safe withdrawal rate and a 50/30/20 spending split.
 */
@Entity(tableName = "freedom_profile")
data class FreedomProfileEntity(
    @PrimaryKey val id: Long = 1,
    val age: Int = 30,
    val targetAge: Int = 55,
    val savingsCents: Long = 0,
    val investmentsCents: Long = 0,
    val targetMonthlySpendCents: Long = 0,
    val returnRatePercent: Double = 10.0,
    val inflationRatePercent: Double = 6.0,
    val withdrawalRatePercent: Double = 4.0,
    val needsPercent: Int = 50,
    val wantsPercent: Int = 30,
    val savingsPercent: Int = 20,
    val emergencyMonths: Int = 6,
    /** AVALANCHE (highest interest first) or SNOWBALL (smallest balance first). */
    val payoffStrategy: String = "AVALANCHE",
    val alertsEnabled: Boolean = false,
    val quietStartHour: Int = 22,
    val quietEndHour: Int = 7,
    val updatedAt: Long = 0
)
