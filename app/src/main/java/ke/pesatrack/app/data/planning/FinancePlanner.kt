package ke.pesatrack.app.data.planning

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.BudgetEntity
import ke.pesatrack.app.data.db.CategoryEntity
import ke.pesatrack.app.data.db.FreedomProfileEntity
import ke.pesatrack.app.domain.alerts.AlertAction
import ke.pesatrack.app.domain.alerts.AlertEngine
import ke.pesatrack.app.domain.alerts.AlertInput
import ke.pesatrack.app.domain.alerts.AlertLevel
import ke.pesatrack.app.domain.alerts.AlertSnooze
import ke.pesatrack.app.domain.alerts.AlertType
import ke.pesatrack.app.domain.alerts.BudgetCategoryInput
import ke.pesatrack.app.domain.alerts.MoneyAlert
import ke.pesatrack.app.domain.alerts.SpendingGroup
import ke.pesatrack.app.domain.alerts.SpendingGroups
import ke.pesatrack.app.domain.freedom.DebtPlan
import ke.pesatrack.app.domain.freedom.FreedomEngine
import ke.pesatrack.app.domain.freedom.FreedomInputs
import ke.pesatrack.app.domain.freedom.FreedomProjection
import ke.pesatrack.app.domain.freedom.MobileLoanDebts
import ke.pesatrack.app.domain.freedom.PayoffStrategy
import ke.pesatrack.app.domain.income.IncomeAnalytics
import ke.pesatrack.app.domain.income.IncomeSummary

enum class IncomeSource { LEDGER, SMS }

data class PlannerDebt(
    val id: Long?,
    val name: String,
    val balanceCents: Long,
    val annualRatePercent: Double,
    val minimumPaymentCents: Long,
    val automatic: Boolean,
    val lender: String = "",
    val dueDayOfMonth: Int = 1
)

data class PlannerSnapshot(
    val profile: FreedomProfileEntity,
    val hasPlan: Boolean,
    val incomeSummary: IncomeSummary,
    val incomeSource: IncomeSource,
    val planningIncomeCents: Long,
    val currentMonthIncomeCents: Long,
    val monthlyExpensesCents: Long,
    val currentMonthExpensesCents: Long,
    val fixedCostsCents: Long,
    val needsCents: Long,
    val wantsCents: Long,
    val savingsCents: Long,
    val debtMinimumsCents: Long,
    val debts: List<PlannerDebt>,
    val budgets: List<BudgetEntity>,
    val categories: List<CategoryEntity>,
    val categorySpend: Map<Long, Long>,
    val projection: FreedomProjection,
    val alerts: List<MoneyAlert>,
    val today: LocalDate
) {
    val freedomSpendCents: Long
        get() = if (profile.targetMonthlySpendCents > 0) profile.targetMonthlySpendCents
        else (monthlyExpensesCents.takeIf { it > 0 }
            ?: (planningIncomeCents * 40 / 100)).coerceAtLeast(0)
}

/**
 * Builds the single planning snapshot used by the dashboard, the alerts center and the
 * daily notification worker. All queries run on the caller's coroutine dispatcher.
 */
object FinancePlanner {
    suspend fun load(
        database: AppDatabase,
        today: LocalDate = LocalDate.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): PlannerSnapshot {
        val profile = database.freedomDao().profile() ?: FreedomProfileEntity()
        val hasPlan = profile.updatedAt > 0
        val incomeEntries = database.incomeDao().all()
        val incomeSummary = IncomeAnalytics.summarize(incomeEntries, today, zone)
        val ledgerHasIncome = incomeEntries.any {
            it.includedInIncome && it.category.countsAsIncome && it.amountCents > 0
        }
        val month = YearMonth.from(today)
        val currentRange = monthRange(month, zone)
        val smsCurrent = database.transactionDao().summary(currentRange.first, currentRange.second)
        val smsHistory = (1..3).map { offset ->
            val range = monthRange(month.minusMonths(offset.toLong()), zone)
            database.transactionDao().summary(range.first, range.second)
        }
        val smsAverageIncome = smsHistory.sumOf { it.incomeCents } / 3
        val planningIncome = when {
            incomeSummary.planningCents > 0 -> incomeSummary.planningCents
            smsAverageIncome > 0 -> smsAverageIncome
            else -> smsCurrent.incomeCents
        }
        val incomeSource = when {
            incomeSummary.planningCents > 0 -> IncomeSource.LEDGER
            smsAverageIncome > 0 || smsCurrent.incomeCents > 0 -> IncomeSource.SMS
            else -> IncomeSource.LEDGER
        }
        val currentMonthIncome = if (ledgerHasIncome) incomeSummary.currentMonthCents else smsCurrent.incomeCents
        val historyExpenses = (listOf(smsCurrent) + smsHistory).sumOf { it.expenseCents }
        val monthlyExpenses = if (historyExpenses > 0) historyExpenses / 4 else 0
        val categories = database.categoryDao().all()
        val categoryById = categories.associateBy { it.id }
        val currentCategoryTotals = database.transactionDao().categoryTotals(
            currentRange.first,
            currentRange.second
        ).associate { it.categoryId to it.totalCents }
        val previousCategoryTotals = (1..3).flatMap { offset ->
            val range = monthRange(month.minusMonths(offset.toLong()), zone)
            database.transactionDao().categoryTotals(range.first, range.second)
        }.groupBy { it.categoryId }.mapValues { (_, rows) -> rows.sumOf { it.totalCents } / 3 }
        val expenseCategories = categories.filter { it.kind == ke.pesatrack.app.domain.CategoryKind.EXPENSE }
        val needs = expenseCategories.filter { SpendingGroups.of(it.name) == SpendingGroup.NEEDS }
            .sumOf { currentCategoryTotals[it.id] ?: 0L }
        val wants = expenseCategories.filter { SpendingGroups.of(it.name) == SpendingGroup.WANTS }
            .sumOf { currentCategoryTotals[it.id] ?: 0L }
        val savingsFromExpenses = expenseCategories
            .filter { SpendingGroups.of(it.name) == SpendingGroup.SAVINGS }
            .sumOf { currentCategoryTotals[it.id] ?: 0L }
        val fixed = expenseCategories.filter { SpendingGroups.isFixed(it.name) }
            .sumOf { currentCategoryTotals[it.id] ?: 0L }
        val goalContributions = database.savingsGoalDao().all().sumOf { goal ->
            database.goalContributionDao().forGoal(goal.id)
                .filter { it.timestamp >= currentRange.first && it.timestamp < currentRange.second }
                .sumOf { it.amountCents }
        }
        val savingsThisMonth = savingsFromExpenses + goalContributions
        val manualDebts = database.freedomDao().debts()
        val automaticDebts = MobileLoanDebts
            .compute(database.transactionDao().mobileLoanRows())
            .filter { mobile ->
                manualDebts.none { it.name.trim().equals(mobile.name.trim(), ignoreCase = true) }
            }
        val debts = manualDebts.map {
            PlannerDebt(
                id = it.id,
                name = it.name,
                balanceCents = it.balanceCents,
                annualRatePercent = it.annualRatePercent,
                minimumPaymentCents = it.minimumPaymentCents,
                automatic = false,
                lender = it.lender.orEmpty(),
                dueDayOfMonth = it.dueDayOfMonth
            )
        } + automaticDebts.map {
            PlannerDebt(
                id = null,
                name = it.name,
                balanceCents = it.outstandingCents,
                annualRatePercent = 0.0,
                minimumPaymentCents = 0L,
                automatic = true,
                lender = "",
                dueDayOfMonth = 1
            )
        }
        val budgets = database.budgetDao().all()
        val budgetInputs = buildList {
            budgets.forEach { budget ->
                val id = budget.categoryId
                val name = id?.let { categoryById[it]?.name } ?: "All categories"
                add(
                    BudgetCategoryInput(
                        categoryId = id,
                        name = name,
                        limitCents = budget.monthlyLimitCents,
                        spentCents = id?.let { currentCategoryTotals[it] ?: 0L }
                            ?: currentCategoryTotals.values.sum(),
                        threeMonthAverageCents = id?.let { previousCategoryTotals[it] ?: 0L }
                            ?: (previousCategoryTotals.values.sum() / 3)
                    )
                )
            }
        }
        val snoozes = database.alertStateDao().all().associate {
            it.alertKey to AlertSnooze(it.snoozedUntil, it.snoozeCount)
        }
        val dayOfMonth = today.dayOfMonth
        val monthDays = month.lengthOfMonth()
        val alerts = AlertEngine.evaluate(
            AlertInput(
                today = today,
                monthDays = monthDays,
                nowMillis = System.currentTimeMillis(),
                incomeCents = planningIncome,
                expensesCents = smsCurrent.expenseCents,
                fixedCostsCents = fixed,
                debtMinimumsCents = debts.sumOf { it.minimumPaymentCents },
                needsCents = needs,
                wantsCents = wants,
                savingsCents = savingsThisMonth,
                savingsTargetCents = planningIncome * profile.savingsPercent / 100,
                needsPercent = profile.needsPercent,
                wantsPercent = profile.wantsPercent,
                savingsPercent = profile.savingsPercent,
                currentMonthIncomeCents = currentMonthIncome,
                incomeThreeMonthAverageCents = if (incomeSummary.average3Cents > 0) {
                    incomeSummary.average3Cents
                } else smsAverageIncome,
                categories = budgetInputs,
                snoozes = snoozes
            )
        )
        val freedomSpend = if (profile.targetMonthlySpendCents > 0) {
            profile.targetMonthlySpendCents
        } else {
            monthlyExpenses.takeIf { it > 0 } ?: (planningIncome * 40 / 100)
        }
        val projection = FreedomEngine.project(
            FreedomInputs(
                currentAge = profile.age,
                targetAge = profile.targetAge,
                savingsCents = profile.savingsCents,
                investmentsCents = profile.investmentsCents,
                monthlyIncomeCents = planningIncome,
                monthlyExpensesCents = monthlyExpenses,
                monthlyFreedomSpendCents = freedomSpend,
                returnRatePercent = profile.returnRatePercent,
                inflationRatePercent = profile.inflationRatePercent,
                withdrawalRatePercent = profile.withdrawalRatePercent,
                emergencyMonths = profile.emergencyMonths,
                payoffStrategy = when (profile.payoffStrategy) {
                    "SNOWBALL" -> PayoffStrategy.SNOWBALL
                    else -> PayoffStrategy.AVALANCHE
                },
                debts = debts.map {
                    DebtPlan(it.name, it.balanceCents, it.annualRatePercent, it.minimumPaymentCents)
                }
            ),
            today = today
        )
        return PlannerSnapshot(
            profile = profile,
            hasPlan = hasPlan,
            incomeSummary = incomeSummary,
            incomeSource = incomeSource,
            planningIncomeCents = planningIncome,
            currentMonthIncomeCents = currentMonthIncome,
            monthlyExpensesCents = monthlyExpenses,
            currentMonthExpensesCents = smsCurrent.expenseCents,
            fixedCostsCents = fixed,
            needsCents = needs,
            wantsCents = wants,
            savingsCents = savingsThisMonth,
            debtMinimumsCents = debts.sumOf { it.minimumPaymentCents },
            debts = debts,
            budgets = budgets,
            categories = categories,
            categorySpend = currentCategoryTotals,
            projection = projection,
            alerts = alerts,
            today = today
        )
    }

    private fun monthRange(month: YearMonth, zone: ZoneId): Pair<Long, Long> {
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return start to end
    }
}
