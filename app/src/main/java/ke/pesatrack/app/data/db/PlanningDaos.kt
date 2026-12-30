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
interface BudgetItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(item: BudgetItemEntity): Long

    @Query("SELECT * FROM budget_items WHERE budgetId = :budgetId ORDER BY id")
    suspend fun forBudget(budgetId: Long): List<BudgetItemEntity>

    @Query("SELECT * FROM budget_items ORDER BY budgetId, id")
    suspend fun all(): List<BudgetItemEntity>

    @Query("DELETE FROM budget_items WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM budget_items WHERE budgetId = :budgetId")
    suspend fun deleteForBudget(budgetId: Long)
}

@Dao
interface PayoutPlanDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(plan: PayoutPlanEntity): Long

    @Query("SELECT * FROM payout_plans ORDER BY enabled DESC, nextDueAt")
    suspend fun all(): List<PayoutPlanEntity>

    @Query("SELECT * FROM payout_plans WHERE enabled = 1 ORDER BY nextDueAt")
    suspend fun active(): List<PayoutPlanEntity>

    @Query("DELETE FROM payout_plans WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface InsightKeywordRuleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(rule: InsightKeywordRuleEntity): Long

    @Query("SELECT * FROM insight_keyword_rules ORDER BY builtIn DESC, id")
    suspend fun all(): List<InsightKeywordRuleEntity>

    @Query("DELETE FROM insight_keyword_rules WHERE id = :id AND builtIn = 0")
    suspend fun delete(id: Long)
}

@Dao
interface AiInsightDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(insight: AiInsightEntity): Long

    @Query("SELECT * FROM ai_insights ORDER BY createdAt DESC, id DESC")
    suspend fun all(): List<AiInsightEntity>

    @Query("DELETE FROM ai_insights WHERE id = :id")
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
