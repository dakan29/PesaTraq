package ke.pesatrack.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ke.pesatrack.app.data.db.CategoryEntity
import ke.pesatrack.app.data.db.TransactionEntity

class RecurringDetectorTest {
    @Test
    fun detectsStableMonthlyExpense() {
        val transactions = listOf(1L, 31L, 61L).mapIndexed { index, day ->
            transaction(index.toString(), day * DAY, amount = 100_000 + index * 1_000L)
        }

        val recurring = RecurringDetector.detect(transactions, listOf(expenseCategory())).single()

        assertEquals(30, recurring.periodDays)
        assertEquals(101_000L, recurring.averageAmountCents)
        assertEquals(91 * DAY, recurring.nextExpected)
    }

    @Test
    fun ignoresIrregularOrHiddenTransactions() {
        val transactions = listOf(
            transaction("a", 1 * DAY),
            transaction("b", 31 * DAY, hidden = true),
            transaction("c", 61 * DAY)
        )

        assertTrue(RecurringDetector.detect(transactions, listOf(expenseCategory())).isEmpty())
    }

    @Test
    fun ignoresIncomeCategories() {
        val transactions = listOf(1L, 31L, 61L).mapIndexed { index, day ->
            transaction(index.toString(), day * DAY, categoryId = 19)
        }

        assertTrue(RecurringDetector.detect(transactions, listOf(incomeCategory())).isEmpty())
    }

    @Test
    fun ignoresCategoriesOutsideSubscriptionsAndUtilities() {
        val transactions = listOf(1L, 31L, 61L).mapIndexed { index, day ->
            transaction(index.toString(), day * DAY, categoryId = 1)
        }
        val groceries = expenseCategory().copy(id = 1, name = "Groceries", nameSw = "Vyakula")

        assertTrue(RecurringDetector.detect(transactions, listOf(groceries)).isEmpty())
    }

    private fun transaction(
        key: String,
        timestamp: Long,
        amount: Long = 100_000,
        hidden: Boolean = false,
        categoryId: Long = 2
    ) = TransactionEntity(
        sender = "MPESA",
        source = TxSource.MPESA,
        type = TxType.PAYBILL,
        amountCents = amount,
        counterparty = "Monthly provider",
        counterpartyKey = "MONTHLY PROVIDER",
        categoryId = categoryId,
        timestamp = timestamp,
        rawBody = "test",
        dedupeKey = key,
        hidden = hidden,
        createdAt = timestamp
    )

    private fun expenseCategory() = CategoryEntity(
        id = 2,
        name = "Utilities",
        nameSw = "Huduma",
        icon = "bolt",
        colorHex = "#000000",
        kind = CategoryKind.EXPENSE,
        isDefault = true,
        sortOrder = 2
    )

    private fun incomeCategory() = expenseCategory().copy(id = 19, kind = CategoryKind.INCOME)

    private companion object {
        const val DAY = 86_400_000L
    }
}
