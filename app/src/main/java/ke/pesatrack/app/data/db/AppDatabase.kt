package ke.pesatrack.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        TransactionEntity::class,
        CategoryEntity::class,
        MerchantRuleEntity::class,
        TransactionSplitEntity::class,
        TagEntity::class,
        TransactionTagEntity::class,
        BudgetEntity::class,
        SavingsGoalEntity::class,
        GoalContributionEntity::class,
        RecurringItemEntity::class,
        ParserTemplateEntity::class,
        UnparsedMessageEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun merchantRuleDao(): MerchantRuleDao
    abstract fun transactionSplitDao(): TransactionSplitDao
    abstract fun tagDao(): TagDao
    abstract fun unparsedMessageDao(): UnparsedMessageDao
    abstract fun budgetDao(): BudgetDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun goalContributionDao(): GoalContributionDao
    abstract fun recurringItemDao(): RecurringItemDao
    abstract fun parserTemplateDao(): ParserTemplateDao
}
