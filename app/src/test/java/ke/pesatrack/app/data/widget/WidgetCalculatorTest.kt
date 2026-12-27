package ke.pesatrack.app.data.widget

import java.time.LocalDate
import ke.pesatrack.app.data.db.BudgetEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WidgetCalculatorTest {
    @Test
    fun sumsPositiveCategoryBudgetsAndIgnoresEmptyOrZero() {
        val budgets = listOf(
            budget(categoryId = 1, limit = 20_000),
            budget(categoryId = 2, limit = 5_000),
            budget(categoryId = 3, limit = 0),
            budget(categoryId = 4, limit = -100)
        )

        assertEquals(25_000L, WidgetCalculator.totalMonthlyBudgetCents(budgets))
        assertNull(WidgetCalculator.totalMonthlyBudgetCents(emptyList()))
        assertNull(WidgetCalculator.totalMonthlyBudgetCents(listOf(budget(1, 0))))
    }

    @Test
    fun computesRemainingBudgetAndSafeDailySpendIncludingToday() {
        val snapshot = WidgetCalculator.compute(
            spentCents = 20_000,
            monthlyBudgetCents = 30_000,
            today = LocalDate.of(2026, 1, 10)
        )

        // 1–9 January have elapsed; 10–31 January are still available (22 days).
        assertEquals(20_000L, snapshot.spentCents)
        assertEquals(30_000L, snapshot.budgetCents)
        assertEquals(10_000L, snapshot.remainingBudgetCents)
        assertEquals(454L, snapshot.safeDailyCents)
    }

    @Test
    fun lastDayOfMonthUsesOneDayForSafeDailySpend() {
        val snapshot = WidgetCalculator.compute(
            spentCents = 12_000,
            monthlyBudgetCents = 31_000,
            today = LocalDate.of(2026, 4, 30)
        )

        assertEquals(19_000L, snapshot.remainingBudgetCents)
        assertEquals(19_000L, snapshot.safeDailyCents)
    }

    @Test
    fun overspendingClampsRemainingAndSafeDailyToZero() {
        val snapshot = WidgetCalculator.compute(
            spentCents = 45_000,
            monthlyBudgetCents = 30_000,
            today = LocalDate.of(2026, 12, 1)
        )

        assertEquals(0L, snapshot.remainingBudgetCents)
        assertEquals(0L, snapshot.safeDailyCents)
    }

    @Test
    fun noBudgetLeavesRemainingAndSafeDailyUnknown() {
        val snapshot = WidgetCalculator.compute(
            spentCents = 4_500,
            monthlyBudgetCents = null,
            today = LocalDate.of(2026, 12, 27)
        )

        assertEquals(4_500L, snapshot.spentCents)
        assertNull(snapshot.budgetCents)
        assertNull(snapshot.remainingBudgetCents)
        assertNull(snapshot.safeDailyCents)
    }

    @Test
    fun negativeSpendIsTreatedAsZero() {
        val snapshot = WidgetCalculator.compute(
            spentCents = -500,
            monthlyBudgetCents = 1_000,
            today = LocalDate.of(2026, 12, 27)
        )

        assertEquals(0L, snapshot.spentCents)
        assertEquals(1_000L, snapshot.remainingBudgetCents)
    }

    private fun budget(categoryId: Long, limit: Long) = BudgetEntity(
        categoryId = categoryId,
        monthlyLimitCents = limit
    )
}
