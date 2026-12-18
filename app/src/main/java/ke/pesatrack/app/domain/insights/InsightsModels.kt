package ke.pesatrack.app.domain.insights

import ke.pesatrack.app.data.db.TransactionEntity
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime

/** Every date, month, day and hour on the dashboard uses Nairobi time. */
val INSIGHTS_ZONE: ZoneId = ZoneId.of("Africa/Nairobi")

const val HOME_CURRENCY = "KES"

enum class InsightRole {
    SPEND,
    REFUND,
    FULIZA_DRAW,
    FULIZA_REPAY,
    TOPUP,
    INCOME,
    IGNORED
}

data class InsightRow(
    val txn: TransactionEntity,
    val role: InsightRole,
    val categoryId: Long,
    val categoryName: String,
    val categoryNameSw: String,
    val local: ZonedDateTime
) {
    val month: YearMonth get() = YearMonth.from(local)
    val currency: String get() = txn.currency.ifBlank { HOME_CURRENCY }.uppercase()
    val amountCents: Long get() = txn.amountCents
    val feeCents: Long get() = txn.feeCents
}

data class InsightCategory(
    val id: Long,
    val name: String,
    val nameSw: String,
    val colorHex: String
)

data class InsightMonthStats(
    val month: YearMonth,
    val elapsedDays: Int,
    val daysInMonth: Int,
    /** Spend per currency in that currency's cents. KES is the only currency that drives rules. */
    val spendByCurrency: Map<String, Long>,
    val payments: Int,
    val txFeesKes: Long,
    val fulizaKes: Long,
    val fulizaCount: Int,
    val fulizaFeeKes: Long,
    val fulizaRepaidKes: Long,
    val topupsKes: Long
) {
    val kesSpend: Long get() = spendByCurrency[HOME_CURRENCY] ?: 0L

    val foreignSpend: Map<String, Long>
        get() = spendByCurrency
            .filterKeys { it != HOME_CURRENCY }
            .filterValues { it != 0L }

    /** Long arithmetic keeps the projection exact enough without storing money as a Double. */
    val projectedKes: Long
        get() {
            val elapsed = elapsedDays.coerceAtLeast(1)
            return if (elapsed < daysInMonth) {
                (kesSpend * daysInMonth + elapsed / 2) / elapsed
            } else {
                kesSpend
            }
        }

    val fulizaShare: Double
        get() = if (kesSpend > 0L) fulizaKes.toDouble() / kesSpend.toDouble() else 0.0
}

data class HeatCell(
    val count: Int = 0,
    val kesCents: Long = 0L,
    val foreignCount: Int = 0
)

data class InsightPayee(
    val name: String,
    val kesCents: Long,
    val count: Int,
    val months: Int,
    val categoryName: String,
    val categoryNameSw: String
)

data class InsightForeignTxn(
    val local: ZonedDateTime,
    val currency: String,
    val amountCents: Long,
    val name: String,
    val categoryName: String,
    val categoryNameSw: String
)

data class InsightsDashboard(
    val months: List<YearMonth>,
    val stats: Map<YearMonth, InsightMonthStats>,
    val categories: Map<Long, InsightCategory>,
    val categoryTotals: Map<Long, Map<YearMonth, Map<String, Long>>>,
    val dailyKes: Map<YearMonth, LongArray>,
    val heat: Map<YearMonth, Array<Array<HeatCell>>>,
    val payees: List<InsightPayee>,
    val foreignTxns: List<InsightForeignTxn>,
    val rawRows: Int,
    val removedFuliza: Int,
    val removedTopups: Int,
    val removedIgnored: Int,
    val smRideCount: Int,
    val smRideKes: Long,
    val smRideDays: Int
) {
    val isEmpty: Boolean get() = months.isEmpty()

    /**
     * The web dashboard defaults to the average KES spend of every month except the latest,
     * rounded to the nearest 1,000 KES. A single month falls back to that month's spend.
     */
    fun defaultBudgetCents(): Long {
        if (months.isEmpty()) return 0L
        val prior = months.dropLast(1)
        val average = if (prior.isNotEmpty()) {
            prior.sumOf { stats[it]?.kesSpend ?: 0L } / prior.size
        } else {
            stats[months.last()]?.kesSpend ?: 0L
        }
        if (average <= 0L) return 0L
        val oneThousandKes = 100_000L
        return ((average + oneThousandKes / 2) / oneThousandKes) * oneThousandKes
    }

    fun categoryName(id: Long, swahili: Boolean): String {
        val category = categories[id] ?: return if (swahili) "Nyingine" else "Other"
        return if (swahili) category.nameSw else category.name
    }

    companion object {
        fun empty(rawRows: Int = 0) = InsightsDashboard(
            months = emptyList(),
            stats = emptyMap(),
            categories = emptyMap(),
            categoryTotals = emptyMap(),
            dailyKes = emptyMap(),
            heat = emptyMap(),
            payees = emptyList(),
            foreignTxns = emptyList(),
            rawRows = rawRows,
            removedFuliza = 0,
            removedTopups = 0,
            removedIgnored = 0,
            smRideCount = 0,
            smRideKes = 0L,
            smRideDays = 0
        )
    }
}
