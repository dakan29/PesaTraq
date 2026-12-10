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
            .addMigrations(MIGRATION_1_2)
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

    private const val DATABASE_NAME = "pesatrack.db"
}
