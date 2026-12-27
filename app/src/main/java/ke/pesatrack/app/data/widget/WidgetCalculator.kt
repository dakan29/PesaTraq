package ke.pesatrack.app.data.widget

import java.time.LocalDate
import ke.pesatrack.app.data.db.BudgetEntity

data class WidgetSnapshot(
    val spentCents: Long,
    val budgetCents: Long?,
    val remainingBudgetCents: Long?,
    val safeDailyCents: Long?
)

object WidgetCalculator {
    /**
     * Sums the configured monthly budgets. The widget is a KES-only overview, so callers
     * pass the KES expense total for the current Nairobi calendar month.
     */
    fun totalMonthlyBudgetCents(budgets: List<BudgetEntity>): Long? =
        budgets.sumOf { it.monthlyLimitCents.coerceAtLeast(0L) }.takeIf { it > 0L }

    fun compute(
        spentCents: Long,
        monthlyBudgetCents: Long?,
        today: LocalDate
    ): WidgetSnapshot {
        val spent = spentCents.coerceAtLeast(0L)
        val budget = monthlyBudgetCents?.takeIf { it > 0L }
        val daysLeftIncludingToday =
            (today.lengthOfMonth() - today.dayOfMonth + 1).coerceAtLeast(1)
        val remaining = budget?.let { (it - spent).coerceAtLeast(0L) }
        val safeDaily = remaining?.div(daysLeftIncludingToday)
        return WidgetSnapshot(
            spentCents = spent,
            budgetCents = budget,
            remainingBudgetCents = remaining,
            safeDailyCents = safeDaily
        )
    }
}
