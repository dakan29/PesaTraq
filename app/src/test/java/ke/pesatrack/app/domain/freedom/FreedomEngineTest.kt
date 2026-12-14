package ke.pesatrack.app.domain.freedom

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FreedomEngineTest {
    @Test
    fun `freedom number uses annual spend over withdrawal rate`() {
        val cents = FreedomEngine.freedomNumberCents(
            monthlySpendCents = 10_000_000, // KES 100,000
            withdrawalRatePercent = 4.0
        )
        assertEquals(3_000_000_000L, cents) // KES 30,000,000
    }

    @Test
    fun `real return removes inflation`() {
        val real = FreedomEngine.realReturnPercent(10.0, 6.0)
        assertEquals(3.7735849, real, 0.0001)
    }

    @Test
    fun `months to target with no growth is simple division`() {
        val months = FreedomEngine.monthsToTarget(
            principalCents = 0,
            monthlySavingCents = 1_000_000, // KES 10,000
            realReturnPercent = 0.0,
            targetCents = 10_000_000 // KES 100,000
        )
        assertEquals(10, months)
    }

    @Test
    fun `monthly saving needed hits the target exactly`() {
        val saving = FreedomEngine.monthlySavingNeeded(
            principalCents = 0,
            realReturnPercent = 0.0,
            targetCents = 10_000_000,
            months = 10
        )
        assertEquals(1_000_000L, saving)
    }

    @Test
    fun `projection produces three scenarios and milestones`() {
        val today = LocalDate.of(2026, 6, 15)
        val projection = FreedomEngine.project(
            FreedomInputs(
                currentAge = 30,
                targetAge = 55,
                savingsCents = 5_000_000,
                investmentsCents = 15_000_000,
                monthlyIncomeCents = 20_000_000,
                monthlyExpensesCents = 15_000_000,
                monthlyFreedomSpendCents = 8_000_000,
                returnRatePercent = 10.0,
                inflationRatePercent = 6.0,
                withdrawalRatePercent = 4.0
            ),
            today = today
        )
        assertEquals(3, projection.scenarios.size)
        assertEquals(ScenarioKind.CURRENT, projection.scenarios[0].kind)
        assertNotNull(projection.scenarios[0].monthsToFreedom)
        assertNotNull(projection.scenarios[0].freedomDateEpochDay)
        assertTrue(projection.monthlySavingForTargetCents >= 0)
        assertEquals(7, projection.milestones.size)
        assertTrue(projection.progressFraction in 0.0..1.0)
        assertTrue(projection.savingsRatePercent > 0.0)
    }

    @Test
    fun `debt payoff orders avalanche by interest`() {
        val plan = FreedomEngine.payoff(
            debts = listOf(
                DebtPlan("Small cheap loan", 5_000_000, 5.0, 500_000),
                DebtPlan("Large expensive card", 10_000_000, 24.0, 1_000_000)
            ),
            monthlyBudgetCents = 5_000_000,
            strategy = PayoffStrategy.AVALANCHE
        )
        assertEquals("Large expensive card", plan.order.first())
        assertNotNull(plan.monthsToDebtFree)
        assertTrue(plan.monthsToDebtFree!! in 1..1_200)
    }

    @Test
    fun `debt payoff snowball orders by balance`() {
        val plan = FreedomEngine.payoff(
            debts = listOf(
                DebtPlan("Big", 20_000_000, 5.0, 1_000_000),
                DebtPlan("Small", 5_000_000, 30.0, 500_000)
            ),
            monthlyBudgetCents = 5_000_000,
            strategy = PayoffStrategy.SNOWBALL
        )
        assertEquals("Small", plan.order.first())
    }

    @Test
    fun `no debts is already debt free`() {
        val plan = FreedomEngine.payoff(emptyList(), 0, PayoffStrategy.AVALANCHE)
        assertEquals(0, plan.monthsToDebtFree)
        assertTrue(plan.order.isEmpty())
    }

    @Test
    fun `negative surplus does not create a false freedom date`() {
        val projection = FreedomEngine.project(
            FreedomInputs(
                currentAge = 30,
                targetAge = 55,
                savingsCents = 0,
                investmentsCents = 0,
                monthlyIncomeCents = 5_000_000,
                monthlyExpensesCents = 9_000_000,
                monthlyFreedomSpendCents = 4_000_000,
                returnRatePercent = 0.0,
                inflationRatePercent = 0.0,
                withdrawalRatePercent = 4.0
            ),
            today = LocalDate.of(2026, 1, 1)
        )
        assertEquals(-4_000_000L, projection.monthlySurplusCents)
        assertEquals(0L, projection.scenarios.first().monthlySavingCents)
        assertEquals(null, projection.scenarios.first().monthsToFreedom)
    }

    @Test
    fun `zero withdrawal rate is rejected safely`() {
        assertEquals(0L, FreedomEngine.freedomNumberCents(10_000_000, 0.0))
    }
}
