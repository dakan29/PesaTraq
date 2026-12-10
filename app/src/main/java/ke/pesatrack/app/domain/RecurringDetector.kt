package ke.pesatrack.app.domain

import ke.pesatrack.app.data.db.CategoryEntity
import ke.pesatrack.app.data.db.RecurringItemEntity
import ke.pesatrack.app.data.db.TransactionEntity

object RecurringDetector {
    private const val MIN_OCCURRENCES = 3
    private const val MIN_INTERVAL_DAYS = 20
    private const val MAX_INTERVAL_DAYS = 40
    private const val DAY_MILLIS = 86_400_000L

    /**
     * "Likely recurring" is intentionally narrow: only subscriptions and utilities
     * are stable enough to predict. Everyday spending such as groceries or transport
     * can repeat every month without being a bill worth surfacing.
     */
    private val RECURRING_CATEGORY_NAMES = setOf("Subscriptions", "Utilities")

    fun isRecurringCategory(category: CategoryEntity): Boolean =
        category.kind == CategoryKind.EXPENSE && category.name in RECURRING_CATEGORY_NAMES

    fun detect(
        transactions: List<TransactionEntity>,
        categories: List<CategoryEntity>
    ): List<RecurringItemEntity> {
        val recurringCategories = categories.filter(::isRecurringCategory)
            .mapTo(hashSetOf()) { it.id }
        return transactions.asSequence()
            .filter {
                !it.hidden && it.duplicateOfId == null && it.categoryId in recurringCategories &&
                    it.amountCents > 0
            }
            .groupBy { it.counterpartyKey }
            .mapNotNull { (key, items) ->
                val ordered = items.sortedBy { it.timestamp }
                if (ordered.size < MIN_OCCURRENCES) return@mapNotNull null
                val intervals = ordered.zipWithNext { first, second ->
                    (second.timestamp - first.timestamp) / DAY_MILLIS
                }
                val typicalInterval = intervals.sorted()[intervals.size / 2]
                if (typicalInterval !in MIN_INTERVAL_DAYS..MAX_INTERVAL_DAYS ||
                    intervals.any { it !in MIN_INTERVAL_DAYS..MAX_INTERVAL_DAYS }
                ) return@mapNotNull null

                val amounts = ordered.map { it.amountCents }
                val average = amounts.average().toLong()
                if (amounts.any { amount -> amount < average * 0.8 || amount > average * 1.2 }) {
                    return@mapNotNull null
                }
                val latest = ordered.last()
                RecurringItemEntity(
                    counterpartyKey = key,
                    displayName = latest.counterparty,
                    categoryId = latest.categoryId,
                    averageAmountCents = average,
                    periodDays = typicalInterval.toInt(),
                    lastSeen = latest.timestamp,
                    nextExpected = latest.timestamp + typicalInterval * DAY_MILLIS,
                    active = true
                )
            }
    }
}
