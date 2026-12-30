package ke.pesatrack.app.di

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.DbKeyProvider
import ke.pesatrack.app.data.db.SeedDatabaseCallback
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import kotlinx.coroutines.runBlocking

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDbKeyProvider(@ApplicationContext context: Context) = DbKeyProvider(context)

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        keyProvider: DbKeyProvider
    ): AppDatabase {
        val passphrase = runBlocking { keyProvider.passphrase() }
        return Room.databaseBuilder(context, AppDatabase::class.java, DATABASE_NAME)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
            .addCallback(SeedDatabaseCallback())
            .build()
    }

    /**
     * Adds the currency column. Existing rows are all shilling transactions, so they
     * default to KES and keep their current amounts untouched. The table is rebuilt so the
     * resulting schema matches Room's expectation exactly (no column-level SQL default).
     */
    private val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `transactions_new` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `code` TEXT,
                    `sender` TEXT NOT NULL,
                    `source` TEXT NOT NULL,
                    `type` TEXT NOT NULL,
                    `amountCents` INTEGER NOT NULL,
                    `feeCents` INTEGER NOT NULL,
                    `balanceCents` INTEGER,
                    `counterparty` TEXT NOT NULL,
                    `counterpartyKey` TEXT NOT NULL,
                    `reference` TEXT,
                    `categoryId` INTEGER NOT NULL,
                    `note` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    `smsId` INTEGER,
                    `rawBody` TEXT NOT NULL,
                    `dedupeKey` TEXT NOT NULL,
                    `duplicateOfId` INTEGER,
                    `userEdited` INTEGER NOT NULL,
                    `hidden` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `currency` TEXT NOT NULL
                )"""
            )
            db.execSQL(
                """INSERT INTO `transactions_new` (
                    `id`, `code`, `sender`, `source`, `type`, `amountCents`, `feeCents`,
                    `balanceCents`, `counterparty`, `counterpartyKey`, `reference`,
                    `categoryId`, `note`, `timestamp`, `smsId`, `rawBody`, `dedupeKey`,
                    `duplicateOfId`, `userEdited`, `hidden`, `createdAt`, `currency`
                ) SELECT
                    `id`, `code`, `sender`, `source`, `type`, `amountCents`, `feeCents`,
                    `balanceCents`, `counterparty`, `counterpartyKey`, `reference`,
                    `categoryId`, `note`, `timestamp`, `smsId`, `rawBody`, `dedupeKey`,
                    `duplicateOfId`, `userEdited`, `hidden`, `createdAt`, 'KES'
                FROM `transactions`"""
            )
            db.execSQL("DROP TABLE `transactions`")
            db.execSQL("ALTER TABLE `transactions_new` RENAME TO `transactions`")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_timestamp` " +
                    "ON `transactions` (`timestamp`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` " +
                    "ON `transactions` (`categoryId`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_counterpartyKey` " +
                    "ON `transactions` (`counterpartyKey`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_type` " +
                    "ON `transactions` (`type`)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_transactions_dedupeKey` " +
                    "ON `transactions` (`dedupeKey`)"
            )
        }
    }

    /** Adds the income ledger, freedom plan, debts and alert snooze state. */
    private val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `income_entries` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `category` TEXT NOT NULL,
                    `amountCents` INTEGER NOT NULL,
                    `currency` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    `description` TEXT NOT NULL,
                    `recurring` INTEGER NOT NULL,
                    `includedInIncome` INTEGER NOT NULL,
                    `source` TEXT NOT NULL,
                    `documentId` INTEGER,
                    `sourceText` TEXT NOT NULL,
                    `confidence` REAL NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )"""
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_income_entries_timestamp` " +
                    "ON `income_entries` (`timestamp`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_income_entries_documentId` " +
                    "ON `income_entries` (`documentId`)"
            )
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `income_documents` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `type` TEXT NOT NULL,
                    `issuer` TEXT NOT NULL,
                    `periodStart` INTEGER,
                    `periodEnd` INTEGER,
                    `fileName` TEXT NOT NULL,
                    `contentHash` TEXT NOT NULL,
                    `ocrConfidence` REAL NOT NULL,
                    `status` TEXT NOT NULL,
                    `source` TEXT NOT NULL,
                    `entryCount` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )"""
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_income_documents_contentHash` " +
                    "ON `income_documents` (`contentHash`)"
            )
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `freedom_profile` (
                    `id` INTEGER PRIMARY KEY NOT NULL,
                    `age` INTEGER NOT NULL,
                    `targetAge` INTEGER NOT NULL,
                    `savingsCents` INTEGER NOT NULL,
                    `investmentsCents` INTEGER NOT NULL,
                    `targetMonthlySpendCents` INTEGER NOT NULL,
                    `returnRatePercent` REAL NOT NULL,
                    `inflationRatePercent` REAL NOT NULL,
                    `withdrawalRatePercent` REAL NOT NULL,
                    `needsPercent` INTEGER NOT NULL,
                    `wantsPercent` INTEGER NOT NULL,
                    `savingsPercent` INTEGER NOT NULL,
                    `emergencyMonths` INTEGER NOT NULL,
                    `payoffStrategy` TEXT NOT NULL,
                    `alertsEnabled` INTEGER NOT NULL,
                    `quietStartHour` INTEGER NOT NULL,
                    `quietEndHour` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL
                )"""
            )
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `debts` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `balanceCents` INTEGER NOT NULL,
                    `annualRatePercent` REAL NOT NULL,
                    `minimumPaymentCents` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )"""
            )
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `alert_states` (
                    `alertKey` TEXT PRIMARY KEY NOT NULL,
                    `level` TEXT NOT NULL,
                    `snoozedUntil` INTEGER NOT NULL,
                    `snoozeCount` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL
                )"""
            )
        }
    }

    /**
     * Adds dual-SIM transaction metadata, budget items and periods, richer debt details,
     * scheduled payout plans, custom keyword insight rules and AI insight results. Existing
     * user data is copied row-for-row; nothing is dropped except rebuilt table shells.
     */
    private val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `transactions_new` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `code` TEXT,
                    `sender` TEXT NOT NULL,
                    `source` TEXT NOT NULL,
                    `type` TEXT NOT NULL,
                    `amountCents` INTEGER NOT NULL,
                    `feeCents` INTEGER NOT NULL,
                    `balanceCents` INTEGER,
                    `counterparty` TEXT NOT NULL,
                    `counterpartyKey` TEXT NOT NULL,
                    `reference` TEXT,
                    `categoryId` INTEGER NOT NULL,
                    `note` TEXT NOT NULL,
                    `timestamp` INTEGER NOT NULL,
                    `smsId` INTEGER,
                    `rawBody` TEXT NOT NULL,
                    `dedupeKey` TEXT NOT NULL,
                    `duplicateOfId` INTEGER,
                    `userEdited` INTEGER NOT NULL,
                    `hidden` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `currency` TEXT NOT NULL,
                    `simSubscriptionId` INTEGER,
                    `simSlotIndex` INTEGER,
                    `simLabel` TEXT
                )"""
            )
            db.execSQL(
                """INSERT INTO `transactions_new` (
                    `id`, `code`, `sender`, `source`, `type`, `amountCents`, `feeCents`,
                    `balanceCents`, `counterparty`, `counterpartyKey`, `reference`,
                    `categoryId`, `note`, `timestamp`, `smsId`, `rawBody`, `dedupeKey`,
                    `duplicateOfId`, `userEdited`, `hidden`, `createdAt`, `currency`,
                    `simSubscriptionId`, `simSlotIndex`, `simLabel`
                ) SELECT
                    `id`, `code`, `sender`, `source`, `type`, `amountCents`, `feeCents`,
                    `balanceCents`, `counterparty`, `counterpartyKey`, `reference`,
                    `categoryId`, `note`, `timestamp`, `smsId`, `rawBody`, `dedupeKey`,
                    `duplicateOfId`, `userEdited`, `hidden`, `createdAt`, `currency`,
                    NULL, NULL, NULL
                FROM `transactions`"""
            )
            db.execSQL("DROP TABLE `transactions`")
            db.execSQL("ALTER TABLE `transactions_new` RENAME TO `transactions`")
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_timestamp` " +
                    "ON `transactions` (`timestamp`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` " +
                    "ON `transactions` (`categoryId`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_counterpartyKey` " +
                    "ON `transactions` (`counterpartyKey`)"
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_transactions_type` " +
                    "ON `transactions` (`type`)"
            )
            db.execSQL(
                "CREATE UNIQUE INDEX IF NOT EXISTS `index_transactions_dedupeKey` " +
                    "ON `transactions` (`dedupeKey`)"
            )

            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `budgets_new` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `categoryId` INTEGER,
                    `monthlyLimitCents` INTEGER NOT NULL,
                    `periodMonths` INTEGER NOT NULL
                )"""
            )
            db.execSQL(
                """INSERT INTO `budgets_new` (`id`, `categoryId`, `monthlyLimitCents`, `periodMonths`)
                   SELECT `id`, `categoryId`, `monthlyLimitCents`, 1 FROM `budgets`"""
            )
            db.execSQL("DROP TABLE `budgets`")
            db.execSQL("ALTER TABLE `budgets_new` RENAME TO `budgets`")

            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `debts_new` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `balanceCents` INTEGER NOT NULL,
                    `annualRatePercent` REAL NOT NULL,
                    `minimumPaymentCents` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `lender` TEXT NOT NULL,
                    `dueDayOfMonth` INTEGER NOT NULL,
                    `lastPaymentAt` INTEGER
                )"""
            )
            db.execSQL(
                """INSERT INTO `debts_new` (
                       `id`, `name`, `balanceCents`, `annualRatePercent`,
                       `minimumPaymentCents`, `createdAt`, `lender`, `dueDayOfMonth`, `lastPaymentAt`
                   ) SELECT `id`, `name`, `balanceCents`, `annualRatePercent`,
                       `minimumPaymentCents`, `createdAt`, '', 1, NULL
                   FROM `debts`"""
            )
            db.execSQL("DROP TABLE `debts`")
            db.execSQL("ALTER TABLE `debts_new` RENAME TO `debts`")

            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `budget_items` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `budgetId` INTEGER NOT NULL,
                    `name` TEXT NOT NULL,
                    `amountCents` INTEGER NOT NULL
                )"""
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_budget_items_budgetId` " +
                    "ON `budget_items` (`budgetId`)"
            )
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `payout_plans` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `name` TEXT NOT NULL,
                    `counterparty` TEXT NOT NULL,
                    `amountCents` INTEGER NOT NULL,
                    `direction` TEXT NOT NULL,
                    `recurrenceDays` INTEGER NOT NULL,
                    `dueDayOfMonth` INTEGER NOT NULL,
                    `nextDueAt` INTEGER NOT NULL,
                    `enabled` INTEGER NOT NULL,
                    `note` TEXT NOT NULL,
                    `lastMatchedTransactionId` INTEGER,
                    `lastMatchedAt` INTEGER,
                    `createdAt` INTEGER NOT NULL
                )"""
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_payout_plans_nextDueAt` " +
                    "ON `payout_plans` (`nextDueAt`)"
            )
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `insight_keyword_rules` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `label` TEXT NOT NULL,
                    `keywords` TEXT NOT NULL,
                    `colorHex` TEXT NOT NULL,
                    `enabled` INTEGER NOT NULL,
                    `builtIn` INTEGER NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )"""
            )
            db.execSQL(
                """CREATE TABLE IF NOT EXISTS `ai_insights` (
                    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    `prompt` TEXT NOT NULL,
                    `response` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL
                )"""
            )
            db.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_ai_insights_createdAt` " +
                    "ON `ai_insights` (`createdAt`)"
            )
        }
    }

    private const val DATABASE_NAME = "pesatrack.db"
}
