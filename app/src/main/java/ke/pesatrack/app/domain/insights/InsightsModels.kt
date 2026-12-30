package ke.pesatrack.app.domain.insights

import ke.pesatrack.app.data.db.TransactionEntity
import ke.pesatrack.app.domain.alerts.SpendingGroup
import ke.pesatrack.app.domain.alerts.SpendingGroups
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

/**
 * One slice of the top-spending pie chart. [categoryId] is null for the rolled-up
 * "Other categories" slice; foreign currencies are never included because this is KES only.
 */
data class InsightSpendSlice(
    val categoryId: Long?,
    val kesCents: Long,
    val colorHex: String
)

data class NeedsWantsTotals(
    val needsCents: Long = 0L,
    val wantsCents: Long = 0L,
    val savingsCents: Long = 0L,
    val otherCents: Long = 0L
) {
    val totalCents: Long get() = needsCents + wantsCents + savingsCents + otherCents
    val hasData: Boolean get() = totalCents > 0L
    fun share(cents: Long): Double =
        if (totalCents > 0L) cents.toDouble() / totalCents.toDouble() else 0.0
}

data class KeywordSpendStats(
    val label: String,
    val keywords: String,
    val colorHex: String,
    val kesCents: Long = 0L,
    val count: Int = 0,
    val monthly: Map<YearMonth, Long> = emptyMap()
) {
    fun shareOf(totalCents: Long): Double =
        if (totalCents > 0L) kesCents.toDouble() / totalCents.toDouble() else 0.0
}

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
    val smRideDays: Int,
    /** Cleaned transaction rows, kept for personalised keyword and needs/wants analysis. */
    val rows: List<InsightRow> = emptyList()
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

    /**
     * Top KES spending categories for [months], largest first. If more than [limit]
     * categories have spending, the remainder is rolled into one "Other categories" slice
     * with a null [InsightSpendSlice.categoryId] so the pie still adds up to total KES spend.
     */
    fun spendSlicesFor(months: List<YearMonth>, limit: Int = 5): List<InsightSpendSlice> {
        if (months.isEmpty() || limit <= 0) return emptyList()
        val active = months.filter { it in this.months }.ifEmpty { return emptyList() }
        val rows = categoryTotals.mapNotNull { (categoryId, byMonth) ->
            val kes = active.sumOf { byMonth[it]?.get(HOME_CURRENCY) ?: 0L }
            if (kes <= 0L) return@mapNotNull null
            InsightSpendSlice(
                categoryId = categoryId,
                kesCents = kes,
                colorHex = categories[categoryId]?.colorHex ?: "#90A4AE"
            )
        }.sortedByDescending { it.kesCents }
        val top = rows.take(limit)
        val rest = rows.drop(limit)
        if (rest.isEmpty()) return top
        return top + InsightSpendSlice(
            categoryId = null,
            kesCents = rest.sumOf { it.kesCents },
            colorHex = "#90A4AE"
        )
    }

    /** Needs vs wants split from the 50/30/20 spending-group mapping, KES only. */
    fun needsWantsFor(selected: List<YearMonth>): NeedsWantsTotals {
        if (selected.isEmpty()) return NeedsWantsTotals()
        val selectedSet = selected.toHashSet()
        var needs = 0L
        var wants = 0L
        var savings = 0L
        var other = 0L
        rows.asSequence()
            .filter {
                it.month in selectedSet && it.currency == HOME_CURRENCY &&
                    (it.role == InsightRole.SPEND || it.role == InsightRole.REFUND)
            }
            .forEach { row ->
                val signed = if (row.role == InsightRole.REFUND) -row.amountCents else row.amountCents
                when (SpendingGroups.of(row.categoryName)) {
                    SpendingGroup.NEEDS -> needs += signed
                    SpendingGroup.WANTS -> wants += signed
                    SpendingGroup.SAVINGS -> savings += signed
                    SpendingGroup.OTHER -> other += signed
                }
            }
        return NeedsWantsTotals(
            needsCents = needs.coerceAtLeast(0L),
            wantsCents = wants.coerceAtLeast(0L),
            savingsCents = savings.coerceAtLeast(0L),
            otherCents = other.coerceAtLeast(0L)
        )
    }

    /**
     * Matches a user-defined keyword rule against merchant, note, reference and SMS body.
     * Keywords are comma-separated and matched case-insensitively.
     */
    fun keywordStatsFor(
        label: String,
        keywords: String,
        colorHex: String,
        selected: List<YearMonth>
    ): KeywordSpendStats {
        val terms = keywords.split(',', ';', '\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (terms.isEmpty() || selected.isEmpty()) {
            return KeywordSpendStats(label, keywords, colorHex)
        }
        val selectedSet = selected.toHashSet()
        var total = 0L
        var count = 0
        val monthly = LinkedHashMap<YearMonth, Long>()
        rows.asSequence()
            .filter {
                it.month in selectedSet && it.currency == HOME_CURRENCY &&
                    (it.role == InsightRole.SPEND || it.role == InsightRole.REFUND)
            }
            .forEach { row ->
                val haystack = buildString {
                    append(row.txn.counterparty).append(' ')
                    append(row.txn.note).append(' ')
                    append(row.txn.reference.orEmpty()).append(' ')
                    append(row.txn.rawBody)
                }
                if (terms.any { haystack.contains(it, ignoreCase = true) }) {
                    val signed = if (row.role == InsightRole.REFUND) -row.amountCents else row.amountCents
                    total += signed
                    count++
                    monthly[row.month] = (monthly[row.month] ?: 0L) + signed
                }
            }
        return KeywordSpendStats(
            label = label,
            keywords = keywords,
            colorHex = colorHex,
            kesCents = total,
            count = count,
            monthly = monthly
        )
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
