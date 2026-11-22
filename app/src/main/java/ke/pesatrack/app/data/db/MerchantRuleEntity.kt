package ke.pesatrack.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ke.pesatrack.app.domain.MatchType
import ke.pesatrack.app.domain.RuleOrigin

@Entity(
    tableName = "merchant_rules",
    indices = [Index(value = ["pattern", "matchType", "origin"], unique = true)]
)
data class MerchantRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pattern: String,
    val matchType: MatchType,
    val categoryId: Long,
    val origin: RuleOrigin,
    val priority: Int
)
