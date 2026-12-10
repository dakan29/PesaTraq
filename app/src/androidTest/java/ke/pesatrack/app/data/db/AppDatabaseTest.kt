package ke.pesatrack.app.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import ke.pesatrack.app.domain.TxSource
import ke.pesatrack.app.domain.TxType
import ke.pesatrack.app.domain.CategoryKind
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AppDatabaseTest {
    private lateinit var database: AppDatabase

    @Before
    fun createDatabase() {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            AppDatabase::class.java
        )
            .addCallback(SeedDatabaseCallback())
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun seedsCategoriesAndMerchantRules() = runBlocking {
        val categories = database.categoryDao().all()
        val rules = database.merchantRuleDao().all()

        assertEquals(DefaultSeedData.categories.size, categories.size)
        assertEquals(DefaultSeedData.rules.size, rules.size)
        assertEquals("Groceries", categories.first().name)
        assertTrue(rules.any { it.pattern == "NAIVAS" })
        assertEquals(CategoryKind.TRANSFER, categories.single { it.name == "Loan to" }.kind)
        assertEquals(CategoryKind.TRANSFER, categories.single { it.name == "Loan from" }.kind)
        assertEquals(CategoryKind.EXPENSE, categories.single { it.name == "Gift to" }.kind)
        assertEquals(CategoryKind.INCOME, categories.single { it.name == "Gift from" }.kind)
    }

    @Test
    fun addsNewDefaultCategoriesWhenOpeningAnExistingDatabase() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val databaseName = "category-seed-upgrade-test.db"
        val existing = Room.databaseBuilder(context, AppDatabase::class.java, databaseName).build()
        existing.categoryDao().insertAll(DefaultSeedData.categories.take(25))
        existing.close()

        val upgraded = Room.databaseBuilder(context, AppDatabase::class.java, databaseName)
            .addCallback(SeedDatabaseCallback())
            .build()
        try {
            val categories = upgraded.categoryDao().all()
            assertEquals(29, categories.size)
            assertTrue(categories.any { it.name == "Loan to" })
            assertTrue(categories.any { it.name == "Gift from" })
        } finally {
            upgraded.close()
            context.deleteDatabase(databaseName)
        }
    }

    @Test
    fun transactionsPersistAndCategoryTotalsExcludeHiddenAndDuplicates() = runBlocking {
        val dao = database.transactionDao()
        val originalId = dao.insert(transaction(timestamp = 100, amountCents = 1_250, dedupeKey = "original"))
        assertTrue(originalId > 0)
        assertEquals(-1L, dao.insert(transaction(timestamp = 100, amountCents = 1_250, dedupeKey = "original")))
        dao.insert(transaction(timestamp = 150, amountCents = 500, dedupeKey = "hidden", hidden = true))
        dao.insert(
            transaction(
                timestamp = 200,
                amountCents = 750,
                dedupeKey = "duplicate",
                duplicateOfId = originalId
            )
        )
        dao.insert(transaction(timestamp = 300, amountCents = 900, dedupeKey = "end-boundary"))

        assertNotNull(dao.byDedupeKey("original"))
        assertEquals(3, dao.byRange(start = 100, end = 300).size)
        assertEquals(1_250L, dao.categoryTotals(start = 100, end = 300).single().totalCents)
    }

    private fun transaction(
        timestamp: Long,
        amountCents: Long,
        dedupeKey: String,
        hidden: Boolean = false,
        duplicateOfId: Long? = null
    ) = TransactionEntity(
        sender = "MPESA",
        source = TxSource.MPESA,
        type = TxType.SENT,
        amountCents = amountCents,
        counterparty = "Test merchant",
        counterpartyKey = "test-merchant",
        categoryId = 1,
        timestamp = timestamp,
        rawBody = "Test transaction",
        dedupeKey = dedupeKey,
        duplicateOfId = duplicateOfId,
        hidden = hidden,
        createdAt = timestamp
    )
}
