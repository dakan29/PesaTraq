package ke.pesatrack.app.domain.alerts

import java.time.LocalDate

enum class SpendingGroup { NEEDS, WANTS, SAVINGS, OTHER }

/**
 * Maps the seeded English category names into the 50/30/20 planning groups. A category
 * that is not recognised falls into OTHER so it still counts towards total spending.
 */
object SpendingGroups {
    private val needs = setOf(
        "Groceries", "Transport", "Fuel", "Utilities", "Rent", "Education", "Health",
        "Insurance", "Family and Friends", "Fees and Charges"
    )
    private val wants = setOf(
        "Food and Dining", "Airtime and Data", "Entertainment", "Subscriptions", "Shopping",
        "Gift to", "Other", "Cash Withdrawal"
    )
    private val savings = setOf("Savings and Investments")
    private val fixed = setOf("Rent", "Utilities", "Education", "Insurance", "Fees and Charges")

    fun of(categoryName: String): SpendingGroup = when (categoryName.trim()) {
        in needs -> SpendingGroup.NEEDS
        in wants -> SpendingGroup.WANTS
        in savings -> SpendingGroup.SAVINGS
        else -> SpendingGroup.OTHER
    }

    fun isFixed(categoryName: String): Boolean = categoryName.trim() in fixed
}

enum class AlertLevel { AMBER, RED }

enum class AlertType {
    CATEGORY_BUDGET,
    CATEGORY_PACE,
    CATEGORY_GROWTH,
    NEEDS_BUDGET,
    WANTS_BUDGET,
    SAVINGS_SHORT,
    INCOME_PACE,
    INCOME_EXCEEDED,
    FIXED_COSTS_HIGH,
    DEBT_PAYMENTS_HIGH,
    INCOME_DROP
}

enum class AlertAction {
    CUT_DAILY,
    REVIEW_BUDGET,
    REDUCE_SPEND,
    PAY_DEBT,
    REVIEW_FIXED
}

data class BudgetCategoryInput(
    val categoryId: Long?,
    val name: String,
    val limitCents: Long,
    val spentCents: Long,
    val threeMonthAverageCents: Long
)

data class AlertSnooze(
    val snoozedUntilMillis: Long,
    val snoozeCount: Int
)

data class AlertInput(
    val today: LocalDate,
    val monthDays: Int,
    val nowMillis: Long,
    val incomeCents: Long,
    val expensesCents: Long,
    val fixedCostsCents: Long,
    val debtMinimumsCents: Long,
    val needsCents: Long,
    val wantsCents: Long,
    val savingsCents: Long,
    val savingsTargetCents: Long,
    val needsPercent: Int,
    val wantsPercent: Int,
    val savingsPercent: Int,
    val currentMonthIncomeCents: Long,
    val incomeThreeMonthAverageCents: Long,
    val categories: List<BudgetCategoryInput>,
    val snoozes: Map<String, AlertSnooze> = emptyMap()
)

data class MoneyAlert(
    val key: String,
    val level: AlertLevel,
    val type: AlertType,
    val categoryId: Long?,
    val categoryName: String?,
    val currentCents: Long,
    val limitCents: Long,
    val overByCents: Long,
    val dailyCutCents: Long,
    val progressFraction: Double,
    val action: AlertAction,
    val canSnooze: Boolean
)

object AlertEngine {
    private const val MIN_AMBER = 0.80
    private const val PACE_BUFFER = 1.0

    fun evaluate(input: AlertInput): List<MoneyAlert> {
        if (input.incomeCents <= 0 && input.expensesCents <= 0) return emptyList()
        val dayOfMonth = input.today.dayOfMonth.coerceIn(1, input.monthDays)
        val daysRemaining = (input.monthDays - dayOfMonth + 1).coerceAtLeast(1)
        val alerts = mutableListOf<MoneyAlert>()

        fun add(
            key: String,
            level: AlertLevel,
            type: AlertType,
            categoryId: Long? = null,
            categoryName: String? = null,
            current: Long,
            limit: Long,
            overBy: Long,
            action: AlertAction,
            cutBasis: Long = overBy,
            progress: Double = if (limit > 0) current.toDouble() / limit else 0.0
        ) {
            val snooze = input.snoozes[key]
            if (snooze != null && snooze.snoozedUntilMillis > input.nowMillis) return
            val maxSnoozes = if (level == AlertLevel.RED && type == AlertType.INCOME_EXCEEDED) 2 else Int.MAX_VALUE
            alerts += MoneyAlert(
                key = key,
                level = level,
                type = type,
                categoryId = categoryId,
                categoryName = categoryName,
                currentCents = current,
                limitCents = limit,
                overByCents = overBy.coerceAtLeast(0),
                dailyCutCents = (cutBasis / daysRemaining).coerceAtLeast(0),
                progressFraction = progress.coerceAtLeast(0.0),
                action = action,
                canSnooze = (snooze?.snoozeCount ?: 0) < maxSnoozes
            )
        }

        // Category limits, pace and growth.
        input.categories.forEach { category ->
            val keyPart = category.categoryId?.toString() ?: category.name
            if (category.limitCents > 0 && category.spentCents > 0) {
                val ratio = category.spentCents.toDouble() / category.limitCents
                if (ratio >= 1.0) {
                    add(
                        key = "budget:$keyPart",
                        level = AlertLevel.RED,
                        type = AlertType.CATEGORY_BUDGET,
                        categoryId = category.categoryId,
                        categoryName = category.name,
                        current = category.spentCents,
                        limit = category.limitCents,
                        overBy = category.spentCents - category.limitCents,
                        action = AlertAction.CUT_DAILY,
                        progress = ratio
                    )
                } else if (ratio >= MIN_AMBER) {
                    add(
                        key = "budget:$keyPart",
                        level = AlertLevel.AMBER,
                        type = AlertType.CATEGORY_BUDGET,
                        categoryId = category.categoryId,
                        categoryName = category.name,
                        current = category.spentCents,
                        limit = category.limitCents,
                        overBy = (category.spentCents - (category.limitCents * 0.8).toLong()).coerceAtLeast(0),
                        action = AlertAction.REVIEW_BUDGET,
                        progress = ratio
                    )
                }
                val projected = category.spentCents.toDouble() * input.monthDays / dayOfMonth
                if (ratio < 1.0 && projected > category.limitCents * PACE_BUFFER) {
                    val projectedOver = projected.toLong() - category.limitCents
                    add(
                        key = "pace:$keyPart",
                        level = AlertLevel.AMBER,
                        type = AlertType.CATEGORY_PACE,
                        categoryId = category.categoryId,
                        categoryName = category.name,
                        current = projected.toLong(),
                        limit = category.limitCents,
                        overBy = projectedOver,
                        action = AlertAction.CUT_DAILY,
                        progress = projected / category.limitCents.coerceAtLeast(1)
                    )
                }
            }
            if (category.threeMonthAverageCents > 0 && category.spentCents > 0) {
                val ratio = category.spentCents.toDouble() / category.threeMonthAverageCents
                if (ratio > 1.30) {
                    add(
                        key = "growth:$keyPart",
                        level = AlertLevel.AMBER,
                        type = AlertType.CATEGORY_GROWTH,
                        categoryId = category.categoryId,
                        categoryName = category.name,
                        current = category.spentCents,
                        limit = category.threeMonthAverageCents,
                        overBy = category.spentCents - category.threeMonthAverageCents,
                        action = AlertAction.REVIEW_BUDGET,
                        progress = ratio
                    )
                }
            }
        }

        if (input.incomeCents > 0) {
            val splitLimitNeeds = input.incomeCents * input.needsPercent / 100
            val splitLimitWants = input.incomeCents * input.wantsPercent / 100
            val splitLimitSavings = input.incomeCents * input.savingsPercent / 100
            listOf(
                Triple("needs", input.needsCents, splitLimitNeeds to AlertType.NEEDS_BUDGET),
                Triple("wants", input.wantsCents, splitLimitWants to AlertType.WANTS_BUDGET)
            ).forEach { (key, spent, target) ->
                val (limit, type) = target
                if (limit <= 0) return@forEach
                val ratio = spent.toDouble() / limit
                when {
                    ratio >= 1.0 -> add(
                        key = "split:$key",
                        level = AlertLevel.RED,
                        type = type,
                        categoryName = key,
                        current = spent,
                        limit = limit,
                        overBy = spent - limit,
                        action = AlertAction.CUT_DAILY,
                        progress = ratio
                    )
                    ratio >= MIN_AMBER -> add(
                        key = "split:$key",
                        level = AlertLevel.AMBER,
                        type = type,
                        categoryName = key,
                        current = spent,
                        limit = limit,
                        overBy = (spent - (limit * 0.8).toLong()).coerceAtLeast(0),
                        action = AlertAction.REVIEW_BUDGET,
                        progress = ratio
                    )
                }
            }
            if (splitLimitSavings > 0 && input.savingsCents < splitLimitSavings &&
                input.savingsCents < input.savingsTargetCents &&
                dayOfMonth >= 20
            ) {
                val shortfall = splitLimitSavings - input.savingsCents
                add(
                    key = "split:savings",
                    level = AlertLevel.AMBER,
                    type = AlertType.SAVINGS_SHORT,
                    categoryName = "savings",
                    current = input.savingsCents,
                    limit = splitLimitSavings,
                    overBy = shortfall,
                    action = AlertAction.REDUCE_SPEND,
                    cutBasis = shortfall,
                    progress = input.savingsCents.toDouble() / splitLimitSavings
                )
            }
            if (input.expensesCents > input.incomeCents) {
                add(
                    key = "income:exceeded",
                    level = AlertLevel.RED,
                    type = AlertType.INCOME_EXCEEDED,
                    current = input.expensesCents,
                    limit = input.incomeCents,
                    overBy = input.expensesCents - input.incomeCents,
                    action = AlertAction.REDUCE_SPEND,
                    progress = input.expensesCents.toDouble() / input.incomeCents
                )
            } else if (dayOfMonth < input.monthDays &&
                input.expensesCents >= input.incomeCents * 0.90
            ) {
                add(
                    key = "income:pace",
                    level = AlertLevel.RED,
                    type = AlertType.INCOME_PACE,
                    current = input.expensesCents,
                    limit = input.incomeCents,
                    overBy = input.expensesCents - (input.incomeCents * 0.90).toLong(),
                    action = AlertAction.REDUCE_SPEND,
                    progress = input.expensesCents.toDouble() / input.incomeCents
                )
            }
            if (input.fixedCostsCents > input.incomeCents * 60 / 100) {
                val over = input.fixedCostsCents - input.incomeCents * 60 / 100
                add(
                    key = "fixed:high",
                    level = AlertLevel.AMBER,
                    type = AlertType.FIXED_COSTS_HIGH,
                    current = input.fixedCostsCents,
                    limit = input.incomeCents * 60 / 100,
                    overBy = over,
                    action = AlertAction.REVIEW_FIXED,
                    progress = input.fixedCostsCents.toDouble() / input.incomeCents
                )
            }
            if (input.debtMinimumsCents > input.incomeCents * 40 / 100) {
                add(
                    key = "debt:high",
                    level = AlertLevel.AMBER,
                    type = AlertType.DEBT_PAYMENTS_HIGH,
                    current = input.debtMinimumsCents,
                    limit = input.incomeCents * 40 / 100,
                    overBy = input.debtMinimumsCents - input.incomeCents * 40 / 100,
                    action = AlertAction.PAY_DEBT,
                    progress = input.debtMinimumsCents.toDouble() / input.incomeCents
                )
            }
            if (input.incomeThreeMonthAverageCents > 0 && dayOfMonth >= 10 &&
                input.currentMonthIncomeCents < input.incomeThreeMonthAverageCents * 0.85
            ) {
                val drop = input.incomeThreeMonthAverageCents - input.currentMonthIncomeCents
                add(
                    key = "income:drop",
                    level = AlertLevel.AMBER,
                    type = AlertType.INCOME_DROP,
                    current = input.currentMonthIncomeCents,
                    limit = input.incomeThreeMonthAverageCents,
                    overBy = drop,
                    action = AlertAction.REVIEW_BUDGET,
                    progress = input.currentMonthIncomeCents.toDouble() / input.incomeThreeMonthAverageCents
                )
            }
        }
        return alerts.sortedWith(
            compareByDescending<MoneyAlert> { it.level.ordinal }
                .thenByDescending { it.overByCents }
        )
    }
}
