package ke.pesatrack.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface BudgetDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(budget: BudgetEntity): Long

    @Query("SELECT * FROM budgets ORDER BY categoryId")
    suspend fun all(): List<BudgetEntity>

    @Query("SELECT * FROM budgets WHERE categoryId = :categoryId LIMIT 1")
    suspend fun forCategory(categoryId: Long): BudgetEntity?

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface SavingsGoalDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(goal: SavingsGoalEntity): Long

    @Query("SELECT * FROM savings_goals ORDER BY createdAt DESC")
    suspend fun all(): List<SavingsGoalEntity>

    @Query("DELETE FROM savings_goals WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE savings_goals SET savedCents = savedCents + :amountCents WHERE id = :id")
    suspend fun addContribution(id: Long, amountCents: Long)
}

@Dao
interface GoalContributionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(contribution: GoalContributionEntity): Long

    @Query("SELECT * FROM goal_contributions WHERE goalId = :goalId ORDER BY timestamp DESC")
    suspend fun forGoal(goalId: Long): List<GoalContributionEntity>

    @Query("DELETE FROM goal_contributions WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface RecurringItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(item: RecurringItemEntity): Long

    @Query("SELECT * FROM recurring_items WHERE active = 1 ORDER BY nextExpected")
    suspend fun active(): List<RecurringItemEntity>

    @Query("SELECT * FROM recurring_items WHERE counterpartyKey = :key LIMIT 1")
    suspend fun byCounterpartyKey(key: String): RecurringItemEntity?
}

@Dao
interface ParserTemplateDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(template: ParserTemplateEntity): Long

    @Query("SELECT * FROM parser_templates WHERE enabled = 1 ORDER BY builtIn DESC, name")
    suspend fun enabled(): List<ParserTemplateEntity>

    @Query("SELECT * FROM parser_templates ORDER BY builtIn DESC, name")
    suspend fun all(): List<ParserTemplateEntity>
}
