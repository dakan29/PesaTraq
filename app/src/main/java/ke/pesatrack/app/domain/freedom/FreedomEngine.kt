package ke.pesatrack.app.domain.freedom

import java.time.LocalDate
import kotlin.math.pow

enum class ScenarioKind { CURRENT, RECOMMENDED, AGGRESSIVE }

enum class PayoffStrategy { AVALANCHE, SNOWBALL }

enum class MilestoneKind {
    EMERGENCY_FUND,
    DEBT_FREE,
    FIRST_MILLION,
    QUARTER,
    HALF,
    THREE_QUARTERS,
    FREEDOM
}

data class DebtPlan(
    val name: String,
    val balanceCents: Long,
    val annualRatePercent: Double,
    val minimumPaymentCents: Long
)

data class FreedomInputs(
    val currentAge: Int,
    val targetAge: Int,
    val savingsCents: Long,
    val investmentsCents: Long,
    val monthlyIncomeCents: Long,
    val monthlyExpensesCents: Long,
    val monthlyFreedomSpendCents: Long,
    val returnRatePercent: Double,
    val inflationRatePercent: Double,
    val withdrawalRatePercent: Double,
    val emergencyMonths: Int = 6,
    val payoffStrategy: PayoffStrategy = PayoffStrategy.AVALANCHE,
    val debts: List<DebtPlan> = emptyList()
) {
    val currentPortfolioCents: Long
        get() = savingsCents + investmentsCents

    val monthlySurplusCents: Long
        get() = monthlyIncomeCents - monthlyExpensesCents
}

data class ScenarioProjection(
    val kind: ScenarioKind,
    val monthlySavingCents: Long,
    val monthsToFreedom: Int?,
    val freedomDateEpochDay: Long?
)

data class Milestone(
    val kind: MilestoneKind,
    val targetCents: Long,
    val currentCents: Long,
    val achieved: Boolean,
    val projectedMonths: Int?
)

data class DebtPayoffPlan(
    val strategy: PayoffStrategy,
    val monthlyPaymentCents: Long,
    val monthsToDebtFree: Int?,
    val totalInterestCents: Long,
    val order: List<String>
)

data class FreedomProjection(
    val freedomNumberCents: Long,
    val realReturnPercent: Double,
    val monthlySurplusCents: Long,
    val savingsRatePercent: Double,
    val currentPortfolioCents: Long,
    val progressFraction: Double,
    val targetMonths: Int,
    val monthlySavingForTargetCents: Long,
    val scenarios: List<ScenarioProjection>,
    val debtPayoff: DebtPayoffPlan,
    val milestones: List<Milestone>
)

/**
 * Pure projection maths from the PRD. All money is in cents and every rate is a
 * percentage, so callers never have to remember the unit. No Android imports here: the
 * engine is covered by plain JVM tests.
 */
object FreedomEngine {
    private const val MAX_MONTHS = 1_200
    private const val MAX_MONEY_CENTS = 100_000_000_000_000L

    fun freedomNumberCents(monthlySpendCents: Long, withdrawalRatePercent: Double): Long {
        if (monthlySpendCents <= 0 || withdrawalRatePercent <= 0.0) return 0
        val value = monthlySpendCents.toDouble() * 12.0 / (withdrawalRatePercent / 100.0)
        return value.coerceAtMost(MAX_MONEY_CENTS.toDouble()).toLong()
    }

    fun realReturnPercent(returnRatePercent: Double, inflationRatePercent: Double): Double {
        if (inflationRatePercent <= -100.0) return 0.0
        return ((1.0 + returnRatePercent / 100.0) / (1.0 + inflationRatePercent / 100.0) - 1.0) * 100.0
    }

    fun futureValueCents(
        principalCents: Long,
        monthlySavingCents: Long,
        realReturnPercent: Double,
        months: Int
    ): Long {
        if (months <= 0) return principalCents
        val monthlyRate = realReturnPercent / 100.0 / 12.0
        var value = principalCents.toDouble()
        repeat(months) {
            value = value * (1.0 + monthlyRate) + monthlySavingCents
            if (value >= MAX_MONEY_CENTS) return MAX_MONEY_CENTS
        }
        return value.toLong()
    }

    fun monthsToTarget(
        principalCents: Long,
        monthlySavingCents: Long,
        realReturnPercent: Double,
        targetCents: Long
    ): Int? {
        if (targetCents <= principalCents) return 0
        if (monthlySavingCents <= 0 && realReturnPercent <= 0.0) return null
        val monthlyRate = realReturnPercent / 100.0 / 12.0
        var value = principalCents.toDouble()
        repeat(MAX_MONTHS) { index ->
            value = value * (1.0 + monthlyRate) + monthlySavingCents
            if (value >= targetCents) return index + 1
        }
        return null
    }

    /** The level monthly saving needed to reach the target in exactly [months]. */
    fun monthlySavingNeeded(
        principalCents: Long,
        realReturnPercent: Double,
        targetCents: Long,
        months: Int
    ): Long {
        if (targetCents <= principalCents) return 0
        if (months <= 0) return targetCents - principalCents
        // At zero return the answer is exact; the binary search also works, but this
        // keeps the common case free of floating-point noise.
        if (realReturnPercent == 0.0) {
            val needed = (targetCents - principalCents) / months
            return if (needed * months < targetCents - principalCents) needed + 1 else needed
        }
        var low = 0.0
        var high = targetCents.toDouble().coerceAtLeast(1.0)
        repeat(100) {
            val mid = (low + high) / 2.0
            if (futureValue(principalCents, mid, realReturnPercent, months) >= targetCents) {
                high = mid
            } else {
                low = mid
            }
        }
        return kotlin.math.ceil(high).toLong()
    }

    fun project(
        inputs: FreedomInputs,
        today: LocalDate = LocalDate.now()
    ): FreedomProjection {
        val realReturn = realReturnPercent(inputs.returnRatePercent, inputs.inflationRatePercent)
        val freedomNumber = freedomNumberCents(
            inputs.monthlyFreedomSpendCents,
            inputs.withdrawalRatePercent
        )
        val surplus = inputs.monthlySurplusCents
        val currentSaving = surplus.coerceAtLeast(0)
        val recommendedSaving = maxOf(
            currentSaving,
            (inputs.monthlyIncomeCents * 20 / 100).coerceAtLeast(0)
        )
        val aggressiveSaving = maxOf(
            currentSaving,
            (inputs.monthlyIncomeCents * 30 / 100).coerceAtLeast(0)
        )
        val scenarios = listOf(
            scenario(inputs, today, ScenarioKind.CURRENT, currentSaving, realReturn, freedomNumber),
            scenario(inputs, today, ScenarioKind.RECOMMENDED, recommendedSaving, realReturn, freedomNumber),
            scenario(inputs, today, ScenarioKind.AGGRESSIVE, aggressiveSaving, realReturn, freedomNumber)
        )
        val targetMonths = ((inputs.targetAge - inputs.currentAge) * 12).coerceAtLeast(0)
        val monthlyForTarget = monthlySavingNeeded(
            inputs.currentPortfolioCents,
            realReturn,
            freedomNumber,
            targetMonths
        )
        val debtPayoff = payoff(
            inputs.debts,
            surplus.coerceAtLeast(0),
            inputs.payoffStrategy
        )
        val portfolio = inputs.currentPortfolioCents
        val savingForMilestones = currentSaving
        val targetFor = { fraction: Double ->
            (freedomNumber * fraction).toLong()
        }
        val milestones = listOf(
            milestone(
                MilestoneKind.EMERGENCY_FUND,
                inputs.monthlyExpensesCents * inputs.emergencyMonths,
                inputs.savingsCents,
                savingForMilestones,
                realReturn
            ),
            milestone(
                MilestoneKind.DEBT_FREE,
                inputs.debts.sumOf { it.balanceCents },
                0,
                savingForMilestones,
                realReturn,
                achievedOverride = inputs.debts.isEmpty(),
                projectedOverride = debtPayoff.monthsToDebtFree
            ),
            milestone(
                MilestoneKind.FIRST_MILLION,
                100_000_000,
                portfolio,
                savingForMilestones,
                realReturn
            ),
            milestone(
                MilestoneKind.QUARTER,
                targetFor(0.25),
                portfolio,
                savingForMilestones,
                realReturn
            ),
            milestone(
                MilestoneKind.HALF,
                targetFor(0.50),
                portfolio,
                savingForMilestones,
                realReturn
            ),
            milestone(
                MilestoneKind.THREE_QUARTERS,
                targetFor(0.75),
                portfolio,
                savingForMilestones,
                realReturn
            ),
            milestone(
                MilestoneKind.FREEDOM,
                freedomNumber,
                portfolio,
                savingForMilestones,
                realReturn
            )
        )
        val progress = if (freedomNumber <= 0) 0.0
        else (portfolio.toDouble() / freedomNumber).coerceIn(0.0, 1.0)
        return FreedomProjection(
            freedomNumberCents = freedomNumber,
            realReturnPercent = realReturn,
            monthlySurplusCents = surplus,
            savingsRatePercent = if (inputs.monthlyIncomeCents <= 0) 0.0
            else currentSaving.toDouble() * 100.0 / inputs.monthlyIncomeCents,
            currentPortfolioCents = portfolio,
            progressFraction = progress,
            targetMonths = targetMonths,
            monthlySavingForTargetCents = monthlyForTarget,
            scenarios = scenarios,
            debtPayoff = debtPayoff,
            milestones = milestones
        )
    }

    private fun milestone(
        kind: MilestoneKind,
        targetCents: Long,
        currentCents: Long,
        monthlySavingCents: Long,
        realReturnPercent: Double,
        achievedOverride: Boolean? = null,
        projectedOverride: Int? = null
    ): Milestone {
        val achieved = achievedOverride ?: (targetCents <= 0 || currentCents >= targetCents)
        val projected = if (achieved) 0 else projectedOverride ?: monthsToTarget(
            currentCents,
            monthlySavingCents,
            realReturnPercent,
            targetCents
        )
        return Milestone(kind, targetCents, currentCents, achieved, projected)
    }

    private fun scenario(
        inputs: FreedomInputs,
        today: LocalDate,
        kind: ScenarioKind,
        monthlySavingCents: Long,
        realReturnPercent: Double,
        freedomNumberCents: Long
    ): ScenarioProjection {
        val months = monthsToTarget(
            inputs.currentPortfolioCents,
            monthlySavingCents,
            realReturnPercent,
            freedomNumberCents
        )
        return ScenarioProjection(
            kind = kind,
            monthlySavingCents = monthlySavingCents,
            monthsToFreedom = months,
            freedomDateEpochDay = months?.let { today.plusMonths(it.toLong()).toEpochDay() }
        )
    }

    fun payoff(
        debts: List<DebtPlan>,
        monthlyBudgetCents: Long,
        strategy: PayoffStrategy
    ): DebtPayoffPlan {
        if (debts.isEmpty()) {
            return DebtPayoffPlan(strategy, 0, 0, 0, emptyList())
        }
        val minimums = debts.sumOf { it.minimumPaymentCents }
        val payment = monthlyBudgetCents.coerceAtLeast(minimums)
        val ordered = when (strategy) {
            PayoffStrategy.AVALANCHE -> debts.sortedWith(
                compareByDescending<DebtPlan> { it.annualRatePercent }.thenBy { it.balanceCents }
            )
            PayoffStrategy.SNOWBALL -> debts.sortedBy { it.balanceCents }
        }
        val balances = DoubleArray(ordered.size) { ordered[it].balanceCents.toDouble() }
        val rates = DoubleArray(ordered.size) { ordered[it].annualRatePercent / 100.0 / 12.0 }
        val minimumPayments = LongArray(ordered.size) { ordered[it].minimumPaymentCents }
        var totalInterest = 0.0
        repeat(MAX_MONTHS) { monthIndex ->
            var remainingBudget = payment
            var hadBalance = false
            // Interest first, then minimums, then every spare cent on the target debt.
            for (index in balances.indices) {
                if (balances[index] <= 0.0) continue
                hadBalance = true
                val interest = balances[index] * rates[index]
                balances[index] += interest
                totalInterest += interest
            }
            if (!hadBalance) {
                return DebtPayoffPlan(strategy, payment, monthIndex, totalInterest.toLong(), ordered.map { it.name })
            }
            for (index in balances.indices) {
                if (balances[index] <= 0.0) continue
                val owed = kotlin.math.ceil(balances[index]).toLong()
                val pay = minOf(minimumPayments[index], remainingBudget, owed)
                balances[index] -= pay
                remainingBudget -= pay
            }
            for (index in balances.indices) {
                if (remainingBudget <= 0) break
                if (balances[index] <= 0.0) continue
                val owed = kotlin.math.ceil(balances[index]).toLong()
                val pay = minOf(remainingBudget, owed)
                balances[index] -= pay
                remainingBudget -= pay
            }
            if (balances.all { it <= 0.005 }) {
                return DebtPayoffPlan(strategy, payment, monthIndex + 1, totalInterest.toLong(), ordered.map { it.name })
            }
        }
        return DebtPayoffPlan(strategy, payment, null, totalInterest.toLong(), ordered.map { it.name })
    }

    private fun futureValue(
        principalCents: Long,
        monthlySavingCents: Double,
        realReturnPercent: Double,
        months: Int
    ): Double {
        val monthlyRate = realReturnPercent / 100.0 / 12.0
        if (monthlyRate == 0.0) return principalCents + monthlySavingCents * months
        val growth = (1.0 + monthlyRate).pow(months)
        return principalCents * growth + monthlySavingCents * ((growth - 1.0) / monthlyRate)
    }
}
