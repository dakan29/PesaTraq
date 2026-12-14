package ke.pesatrack.app.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Remembers how long a computed alert was snoozed. Alerts themselves are recalculated
 * from the ledger, so only the snooze state needs to be persisted.
 */
@Entity(tableName = "alert_states")
data class AlertStateEntity(
    @PrimaryKey val alertKey: String,
    val level: String,
    val snoozedUntil: Long = 0,
    val snoozeCount: Int = 0,
    val updatedAt: Long = 0
)
