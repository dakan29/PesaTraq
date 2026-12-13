package ke.pesatrack.app.data.db

import java.time.LocalDate
import java.time.ZoneId
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import ke.pesatrack.app.domain.CalendarDateRanges
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DatabaseDaoTest {
    private lateinit var database: AppDatabase

    @Before
    fun createDatabase() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .openHelperFactory(SupportOpenHelperFactory("instrumentation-key".toByteArray()))
            .allowMainThreadQueries()
            .build()
        runBlocking { database.categoryDao().insertAll(DefaultSeedData.categories) }
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    @Test
    fun insertsAndQueriesTransactionsByRange() = runBlocking {
        val dao = database.transactionDao()
        assertNotEquals(-1L, dao.insert(transaction("range-1", timestamp = 100)))
        assertNotEquals(-1L, dao.insert(transaction("range-2", timestamp = 200)))

        assertEquals(listOf("range-2"), dao.byRange(150, 300).map { it.dedupeKey })
    }

    @Test
    fun ignoresDuplicateDedupeKey() = runBlocking {
        val dao = database.transactionDao()
        assertTrue(dao.insert(transaction("same-key")) > 0)
        assertEquals(-1L, dao.insert(transaction("same-key", amount = 999)))
        assertEquals(1, dao.byRange(0, 1000).size)
    }

    @Test
    fun computesCategoryTotalsAndExcludesHiddenRows() = runBlocking {
        val dao = database.transactionDao()
        dao.insert(transaction("visible-a", category = 1, amount = 100))
        dao.insert(transaction("visible-b", category = 1, amount = 250))
        dao.insert(transaction("hidden", category = 1, amount = 900, hidden = true))
        dao.insert(transaction("category-b", category = 2, amount = 350))

        val totals = dao.categoryTotals(0, 1000).associate { it.categoryId to it.totalCents }
        assertEquals(mapOf(1L to 350L, 2L to 350L), totals)
    }

    @Test
    fun summaryAndExpenseBreakdownExcludeHiddenAndDuplicateTransactions() = runBlocking {
        val dao = database.transactionDao()
        dao.insert(transaction("salary", category = 19, amount = 250_000))
        dao.insert(transaction("food", category = 2, amount = 10_000).copy(feeCents = 250))
        dao.insert(transaction("hidden-food", category = 2, amount = 90_000, hidden = true))
        dao.insert(transaction("duplicate", category = 2, amount = 50_000).copy(duplicateOfId = 2))
        dao.insert(transaction("outside-period", category = 2, amount = 30_000, timestamp = 2_000))

        assertEquals(250_000L, dao.summary(0, 1_000).incomeCents)
        assertEquals(10_250L, dao.summary(0, 1_000).expenseCents)
        assertEquals(2, dao.summary(0, 1_000).transactionCount)
        assertEquals(listOf(10_250L), dao.expenseTotalsByCategory(0, 1_000).map { it.totalCents })
    }

    @Test
    fun categoryEditingMarksTransactionAsUserEdited() = runBlocking {
        val dao = database.transactionDao()
        val id = dao.insert(transaction("editable"))

        dao.updateCategory(id, 3)

        val edited = dao.byRange(0, 1_000).single()
        assertEquals(3L, edited.categoryId)
        assertTrue(edited.userEdited)
    }

    @Test
    fun applyCategoryForCounterpartyUpdatesOnlyMatchingUneditedRows() = runBlocking {
        val dao = database.transactionDao()
        val matchingFirst = dao.insert(transaction("merchant-1", counterpartyKey = "SAME MERCHANT"))
        val matchingEdited = dao.insert(
            transaction("merchant-2", counterpartyKey = "SAME MERCHANT").copy(userEdited = true)
        )
        val otherSender = dao.insert(transaction("merchant-3", counterpartyKey = "OTHER MERCHANT"))

        assertEquals(1, dao.updateCategoryForCounterparty("SAME MERCHANT", 3))

        val transactions = dao.visibleForUi().associateBy { it.id }
        assertEquals(3L, transactions[matchingFirst]?.categoryId)
        assertEquals(1L, transactions[matchingEdited]?.categoryId)
        assertEquals(1L, transactions[otherSender]?.categoryId)
        assertTrue(transactions[matchingEdited]?.userEdited == true)
    }

    @Test
    fun allVisibleReturnsTransactionsAcrossDifferentYears() = runBlocking {
        val dao = database.transactionDao()
        dao.insert(transaction("old", timestamp = 1_577_836_800_000L))
        dao.insert(transaction("recent", timestamp = 1_798_761_600_000L))

        assertEquals(
            listOf("recent", "old"),
            dao.visibleForUi().map { it.dedupeKey }
        )
    }

    @Test
    fun customInsightsRangeIncludesBothDatesAcrossMonths() = runBlocking {
        val dao = database.transactionDao()
        val range = CalendarDateRanges.inclusiveDates(
            LocalDate.of(2026, 10, 25),
            LocalDate.of(2026, 11, 3),
            ZoneId.of("Africa/Nairobi")
        )
        val endOfSelectedRange = range.endExclusiveMillis - 1
        dao.insert(transaction("before", category = 19, amount = 100_000, timestamp = range.startInclusiveMillis - 1))
        dao.insert(transaction("income-start", category = 19, amount = 10_000, timestamp = range.startInclusiveMillis))
        dao.insert(transaction("gift-end", category = 28, amount = 2_500, timestamp = endOfSelectedRange))
        dao.insert(transaction("loan-transfer", category = 27, amount = 50_000, timestamp = endOfSelectedRange))
        dao.insert(transaction("after", category = 28, amount = 99_000, timestamp = range.endExclusiveMillis))

        val totals = dao.summary(range.startInclusiveMillis, range.endExclusiveMillis)
        assertEquals(10_000L, totals.incomeCents)
        assertEquals(2_500L, totals.expenseCents)
        assertEquals(3, totals.transactionCount)
        assertEquals(
            listOf(2_500L),
            dao.expenseTotalsByCategory(range.startInclusiveMillis, range.endExclusiveMillis)
                .map { it.totalCents }
        )
    }

    private fun transaction(
        key: String,
        timestamp: Long = 100,
        category: Long = 1,
        amount: Long = 100,
        hidden: Boolean = false,
        counterpartyKey: String = "TEST MERCHANT"
    ) = TransactionEntity(
        sender = "MPESA",
        source = ke.pesatrack.app.domain.TxSource.MPESA,
        type = ke.pesatrack.app.domain.TxType.SENT,
        amountCents = amount,
        counterparty = "Test Merchant",
        counterpartyKey = counterpartyKey,
        categoryId = category,
        timestamp = timestamp,
        rawBody = "test message",
        dedupeKey = key,
        hidden = hidden,
        createdAt = timestamp
    )
}
