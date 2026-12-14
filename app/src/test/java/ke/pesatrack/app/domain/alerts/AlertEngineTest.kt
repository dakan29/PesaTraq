package ke.pesatrack.app.domain.alerts

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertEngineTest {
    private val today = LocalDate.of(2026, 6, 20) // June has 30 days
    private val income = 10_000_000L // KES 100,000

    private fun baseInput(
        income: Long = 10_000_000,
        expenses: Long = 4_000_000,
        fixed: Long = 2_000_000,
        debt: Long = 1_000_000,
        categories: List<BudgetCategoryInput> = emptyList(),
        snoozes: Map<String, AlertSnooze> = emptyMap(),
        currentIncome: Long = income,
        avgIncome: Long = income
    ) = AlertInput(
        today = today,
        monthDays = 30,
        nowMillis = 1_000_000,
        incomeCents = income,
        expensesCents = expenses,
        fixedCostsCents = fixed,
        debtMinimumsCents = debt,
        needsCents = 4_000_000,
        wantsCents = 1_000_000,
        savingsCents = 2_000_000,
        savingsTargetCents = 2_000_000,
        needsPercent = 50,
        wantsPercent = 30,
        savingsPercent = 20,
        currentMonthIncomeCents = currentIncome,
        incomeThreeMonthAverageCents = avgIncome,
        categories = categories,
        snoozes = snoozes
    )

    @Test
    fun `category budget is amber at eighty percent and red at full`() {
        val amber = AlertEngine.evaluate(
            baseInput(
                categories = listOf(BudgetCategoryInput(1, "Transport", 1_000_000, 850_000, 0))
            )
        )
        assertTrue(amber.any { it.type == AlertType.CATEGORY_BUDGET && it.level == AlertLevel.AMBER })

        val red = AlertEngine.evaluate(
            baseInput(
                categories = listOf(BudgetCategoryInput(1, "Transport", 1_000_000, 1_200_000, 0))
            )
        )
        val alert = red.first { it.type == AlertType.CATEGORY_BUDGET }
        assertEquals(AlertLevel.RED, alert.level)
        assertEquals(200_000L, alert.overByCents)
        assertTrue(alert.dailyCutCents > 0)
    }

    @Test
    fun `spend over income is red and snooze is limited to twice`() {
        val alerts = AlertEngine.evaluate(baseInput(expenses = 12_000_000))
        val alert = alerts.first { it.type == AlertType.INCOME_EXCEEDED }
        assertEquals(AlertLevel.RED, alert.level)
        assertEquals(2_000_000L, alert.overByCents)
        assertTrue(alert.canSnooze)

        val limited = AlertEngine.evaluate(
            baseInput(
                expenses = 12_000_000,
                snoozes = mapOf("income:exceeded" to AlertSnooze(0, 2))
            )
        ).first { it.type == AlertType.INCOME_EXCEEDED }
        assertFalse(limited.canSnooze)
    }

    @Test
    fun `snoozed alert is hidden until expiry`() {
        val alerts = AlertEngine.evaluate(
            baseInput(
                expenses = 12_000_000,
                snoozes = mapOf("income:exceeded" to AlertSnooze(2_000_000, 1))
            )
        )
        assertTrue(alerts.none { it.type == AlertType.INCOME_EXCEEDED })
        val expired = AlertEngine.evaluate(
            baseInput(
                expenses = 12_000_000,
                snoozes = mapOf("income:exceeded" to AlertSnooze(500_000, 1))
            )
        )
        assertTrue(expired.any { it.type == AlertType.INCOME_EXCEEDED })
    }

    @Test
    fun `spending ninety percent before month end is red`() {
        val alerts = AlertEngine.evaluate(baseInput(expenses = 9_200_000))
        assertTrue(alerts.any { it.type == AlertType.INCOME_PACE && it.level == AlertLevel.RED })
    }

    @Test
    fun `fixed costs above sixty percent warn`() {
        val alerts = AlertEngine.evaluate(baseInput(fixed = 6_500_000))
        assertTrue(alerts.any { it.type == AlertType.FIXED_COSTS_HIGH })
    }

    @Test
    fun `debt payments above forty percent warn`() {
        val alerts = AlertEngine.evaluate(baseInput(debt = 4_500_000))
        assertTrue(alerts.any { it.type == AlertType.DEBT_PAYMENTS_HIGH })
    }

    @Test
    fun `category growth above thirty percent warns`() {
        val alerts = AlertEngine.evaluate(
            baseInput(
                categories = listOf(
                    BudgetCategoryInput(2, "Food", 0, 1_500_000, 1_000_000)
                )
            )
        )
        assertTrue(alerts.any { it.type == AlertType.CATEGORY_GROWTH })
    }

    @Test
    fun `income drop above fifteen percent warns`() {
        val alerts = AlertEngine.evaluate(baseInput(currentIncome = 8_000_000, avgIncome = 10_000_000))
        assertTrue(alerts.any { it.type == AlertType.INCOME_DROP })
    }

    @Test
    fun `pace projection catches month end overspend`() {
        val alerts = AlertEngine.evaluate(
            baseInput(
                categories = listOf(
                    BudgetCategoryInput(3, "Groceries", 1_000_000, 800_000, 0)
                )
            )
        )
        assertTrue(alerts.any { it.type == AlertType.CATEGORY_PACE })
    }

    @Test
    fun `no income and no expenses yields no alerts`() {
        val alerts = AlertEngine.evaluate(
            baseInput(income = 0, expenses = 0, fixed = 0, debt = 0, currentIncome = 0, avgIncome = 0)
        )
        assertTrue(alerts.isEmpty())
    }
}
