package ke.pesatrack.app.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import ke.pesatrack.app.domain.TxType

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long?,
    val monthlyLimitCents: Long,
    /** Number of months shown together when checking spending against this budget. */
    val periodMonths: Int = 1
)

@Entity(tableName = "budget_items", indices = [Index(value = ["budgetId"])])
data class BudgetItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val budgetId: Long,
    val name: String,
    val amountCents: Long
)

@Entity(tableName = "savings_goals")
data class SavingsGoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetCents: Long,
    val savedCents: Long,
    val deadline: Long?,
    val createdAt: Long
)

@Entity(
    tableName = "goal_contributions",
    indices = [Index(value = ["goalId"]), Index(value = ["timestamp"])]
)
data class GoalContributionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val goalId: Long,
    val amountCents: Long,
    val timestamp: Long,
    val note: String
)

@Entity(tableName = "recurring_items", indices = [Index(value = ["counterpartyKey"])])
data class RecurringItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val counterpartyKey: String,
    val displayName: String,
    val categoryId: Long,
    val averageAmountCents: Long,
    val periodDays: Int,
    val lastSeen: Long,
    val nextExpected: Long,
    val active: Boolean
)

@Entity(tableName = "parser_templates")
data class ParserTemplateEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val senderPattern: String,
    val bodyRegex: String,
    val type: TxType,
    val amountGroup: Int,
    val feeGroup: Int?,
    val balanceGroup: Int?,
    val counterpartyGroup: Int?,
    val referenceGroup: Int?,
    val codeGroup: Int?,
    val dateGroup: Int?,
    val dateFormat: String?,
    val enabled: Boolean,
    val builtIn: Boolean
)

@Entity(tableName = "unparsed_messages", indices = [Index(value = ["timestamp"])])
data class UnparsedMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String,
    val body: String,
    val timestamp: Long,
    val reason: String,
    val resolved: Boolean
)
