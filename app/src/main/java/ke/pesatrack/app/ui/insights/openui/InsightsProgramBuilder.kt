package ke.pesatrack.app.ui.insights.openui

import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import ke.pesatrack.app.domain.insights.HOME_CURRENCY
import ke.pesatrack.app.domain.insights.InsightsDashboard
import ke.pesatrack.app.ui.formatCount
import ke.pesatrack.app.ui.formatForeign
import ke.pesatrack.app.ui.formatKes

/**
 * Builds the OpenUI Lang program for the Insights brief from local analytics data.
 *
 * The program is deterministic and generated entirely on device: no network, model provider,
 * API key, or extra permission is involved. OpenUI's renderer parses and draws it with
 * PesaTraQ's Compose theme.
 */
object InsightsProgramBuilder {
    private const val MAX_CATEGORIES = 4
    private const val MAX_CHART_MONTHS = 6
    private const val MAX_ROWS = 3

    @Suppress("LongParameterList")
    fun build(
        dashboard: InsightsDashboard,
        filter: YearMonth? = null,
        budgetCents: Long = 0L,
        recurring: List<InsightBriefRecurring> = emptyList(),
        labels: InsightsBriefLabels = InsightsBriefLabels(),
        locale: Locale = Locale.getDefault(),
    ): String {
        val draft = OpenUILangDraft()
        val rootChildren = mutableListOf<String>()

        fun money(cents: Long): String = formatKes(cents)

        fun monthShort(month: YearMonth): String =
            month.month.getDisplayName(TextStyle.SHORT, locale)

        fun monthYear(month: YearMonth): String =
            "${month.month.getDisplayName(TextStyle.FULL, locale)} ${month.year}"

        fun addSummary(
            title: String,
            value: String,
            caption: String = "",
            tone: InsightTone = InsightTone.neutral,
        ): String {
            val name = draft.name("summary")
            val args = buildString {
                append(draft.string(title)).append(", ").append(draft.string(value))
                if (caption.isNotEmpty() || tone != InsightTone.neutral) {
                    append(", ").append(draft.string(caption))
                }
                if (tone != InsightTone.neutral) append(", ").append(draft.string(tone.name))
            }
            draft.line("$name = InsightSummary($args)")
            return name
        }

        fun addFacts(title: String, rows: List<Pair<String, String>>): String? {
            if (rows.isEmpty()) return null
            val factNames = rows.map { (label, value) ->
                val fact = draft.name("fact")
                draft.line("$fact = InsightFact(${draft.string(label)}, ${draft.string(value)})")
                fact
            }
            val name = draft.name("facts")
            draft.line("$name = InsightFacts(${draft.string(title)}, [${factNames.joinToString(", ")}])")
            return name
        }

        fun addChart(
            title: String,
            labelsList: List<String>,
            series: List<Pair<String, List<Long>>>,
            caption: String = "",
        ): String? {
            if (labelsList.isEmpty() || series.isEmpty()) return null
            val seriesNames = series.map { (seriesName, values) ->
                val name = draft.name("series")
                val valuesList = values.joinToString(", ") { value -> value.toString() }
                draft.line(
                    "$name = InsightSeries(${draft.string(seriesName)}, [${valuesList}])",
                )
                name
            }
            val name = draft.name("chart")
            val labelsArg = labelsList.joinToString(", ") { draft.string(it) }
            val captionArg = if (caption.isNotEmpty()) ", ${draft.string(caption)}" else ""
            draft.line(
                "$name = InsightChart(${draft.string(title)}, [$labelsArg], " +
                    "[${seriesNames.joinToString(", ")}]$captionArg)",
            )
            return name
        }

        fun addNote(
            title: String,
            body: String,
            tone: InsightTone = InsightTone.neutral,
        ): String {
            val name = draft.name("note")
            val toneArg = if (tone != InsightTone.neutral) ", ${draft.string(tone.name)}" else ""
            draft.line("$name = InsightNote(${draft.string(title)}, ${draft.string(body)}$toneArg)")
            return name
        }

        fun addAction(label: String, plan: String): String {
            val name = draft.name("action")
            draft.line("$name = InsightAction(${draft.string(label)}, $plan)")
            return name
        }

        val available = dashboard.months
        val filtered = filter != null && filter in available
        val activeMonths = if (filtered) listOf(filter!!) else available
        val activeStats = activeMonths.mapNotNull { dashboard.stats[it] }

        if (activeStats.isEmpty()) {
            rootChildren += addNote(
                title = labels.noData,
                body = if (dashboard.isEmpty) labels.emptyBrief else labels.noData,
            )
        } else {
            val spend = activeStats.sumOf { it.kesSpend }
            val payments = activeStats.sumOf { it.payments }
            val days = activeStats.sumOf { it.elapsedDays }.coerceAtLeast(1)
            val txFees = activeStats.sumOf { it.txFeesKes }
            val fulizaFees = activeStats.sumOf { it.fulizaFeeKes }
            val fees = txFees + fulizaFees
            val fuliza = activeStats.sumOf { it.fulizaKes }
            val draws = activeStats.sumOf { it.fulizaCount }
            val repaid = activeStats.sumOf { it.fulizaRepaidKes }
            val projected = activeStats.sumOf { it.projectedKes }
            val foreign = LinkedHashMap<String, Long>()
            activeStats.forEach { stats ->
                stats.foreignSpend.forEach { (currency, amount) ->
                    foreign[currency] = (foreign[currency] ?: 0L) + amount
                }
            }

            val periodText = when {
                !filtered && activeMonths.size > 1 -> {
                    val first = activeMonths.first()
                    val last = activeMonths.last()
                    val firstLabel = if (first.year == last.year) monthShort(first) else "${monthShort(first)} ${first.year}"
                    val lastLabel = if (first.year == last.year) monthShort(last) else "${monthShort(last)} ${last.year}"
                    String.format(locale, labels.periodRangeFormat, firstLabel, lastLabel)
                }
                activeMonths.isNotEmpty() -> monthYear(activeMonths.last())
                else -> ""
            }
            val foreignText = foreign.entries.sortedBy { it.key }
                .joinToString(" · ") { formatForeign(it.value, it.key) }
            val spentCaption = if (foreignText.isNotEmpty()) "$periodText · $foreignText" else periodText
            val fulizaPct = if (spend > 0L) ((fuliza * 100L) / spend).toInt() else 0
            val feesPct = if (spend > 0L) ((fees * 100L) / spend).toInt() else 0

            rootChildren += addSummary(
                title = labels.spentThisPeriod,
                value = money(spend),
                caption = spentCaption,
            )
            if (fuliza > 0L) {
                rootChildren += addSummary(
                    title = labels.fulizaBorrowed,
                    value = money(fuliza),
                    caption = "${labels.fulizaDraws}: ${formatCount(draws)} · " +
                        "${labels.fulizaFees}: ${money(fulizaFees)}",
                    tone = if (fulizaPct > 30) InsightTone.warning else InsightTone.neutral,
                )
            }
            if (fees > 0L) {
                rootChildren += addSummary(
                    title = labels.feesTitle,
                    value = money(fees),
                    caption = String.format(locale, labels.feesPercentFormat, "$feesPct%"),
                    tone = if (feesPct >= 5) InsightTone.warning else InsightTone.neutral,
                )
            }

            val glanceRows = buildList {
                add(labels.averageDailySpend to money(spend / days))
                add(labels.projectedSpend to money(projected))
                add(labels.payments to formatCount(payments))
                if (budgetCents > 0L) add(labels.monthlyBudget to money(budgetCents))
                val lastMonth = dashboard.months.lastOrNull()
                val lastStats = lastMonth?.let { dashboard.stats[it] }
                if (filtered && filter == lastMonth && budgetCents > 0L && lastStats != null) {
                    val left = budgetCents - spend
                    val daysLeft = lastStats.daysInMonth - lastStats.elapsedDays
                    val safe = if (left > 0L && daysLeft > 0) money(left / daysLeft) else "0 KES"
                    add(labels.safeDailySpend to safe)
                }
            }
            addFacts(labels.glanceTitle, glanceRows)?.let { rootChildren += it }

            val chartMonths = dashboard.months.takeLast(MAX_CHART_MONTHS)
            addChart(
                title = labels.spendByMonth,
                labelsList = chartMonths.map { monthShort(it) },
                series = listOf(
                    labels.spentSeries to chartMonths.map { dashboard.stats[it]?.kesSpend ?: 0L },
                ),
            )?.let { rootChildren += it }

            val latestMonth = dashboard.months.lastOrNull()
            val priorMonths = if (filtered && filter == latestMonth) {
                dashboard.months.filter { it < filter!! }
            } else {
                emptyList()
            }
            val swahili = locale.language == "sw"
            val categories = dashboard.categoryTotals.mapNotNull { (categoryId, byMonth) ->
                val current = activeMonths.sumOf { byMonth[it]?.get(HOME_CURRENCY) ?: 0L }
                if (current <= 0L) return@mapNotNull null
                val priorAverage = if (priorMonths.isNotEmpty()) {
                    priorMonths.sumOf { byMonth[it]?.get(HOME_CURRENCY) ?: 0L } / priorMonths.size
                } else {
                    0L
                }
                val trend = if (priorAverage > 0L) {
                    ((current - priorAverage) * 100L / priorAverage).toInt()
                } else {
                    0
                }
                CategoryRow(
                    id = categoryId,
                    name = dashboard.categoryName(categoryId, swahili),
                    colorHex = dashboard.categories[categoryId]?.colorHex ?: "#90A4AE",
                    totalCents = current,
                    percent = if (spend > 0L) ((current * 100L) / spend).toInt() else 0,
                    trendPercent = trend,
                )
            }.sortedByDescending { it.totalCents }.take(MAX_CATEGORIES)

            if (categories.isNotEmpty()) {
                val categoryNames = categories.map { row ->
                    val name = draft.name("category")
                    draft.line(
                        "$name = InsightCategory(" +
                            "${draft.string(row.name)}, ${row.totalCents}, ${row.percent}, " +
                            "${row.trendPercent}, ${draft.string(row.colorHex)})",
                    )
                    name
                }
                val section = draft.name("section")
                draft.line(
                    "$section = InsightSection(" +
                        "${draft.string(labels.categoryRanking)}, [${categoryNames.joinToString(", ")}])",
                )
                rootChildren += section
            }

            val payees = dashboard.payees.take(MAX_ROWS).map { it.name to money(it.kesCents) }
            addFacts(labels.topPayees, payees)?.let { rootChildren += it }

            val foreignRows = foreign.entries.sortedBy { it.key }.map { (currency, cents) ->
                currency to formatForeign(cents, currency).substringAfter(' ')
            }
            addFacts(labels.foreignTitle, foreignRows)?.let { rootChildren += it }

            val feeRows = buildList {
                if (txFees > 0L) add(labels.transactionFees to money(txFees))
                if (fulizaFees > 0L) add(labels.fulizaFees to money(fulizaFees))
                add(labels.totalFees to money(fees))
            }
            if (fees > 0L) addFacts(labels.feeBreakdownTitle, feeRows)?.let { rootChildren += it }

            val fulizaRows = buildList {
                add(labels.fulizaDraws to formatCount(draws))
                add(labels.fulizaRepaid to money(repaid))
                add(labels.fulizaBorrowed to money(fuliza))
                add(
                    labels.fulizaTitle to String.format(
                        locale,
                        labels.shareOfSpendFormat,
                        fulizaPct,
                    ),
                )
            }
            if (fuliza > 0L) addFacts(labels.fulizaTitle, fulizaRows)?.let { rootChildren += it }

            val recurringRows = recurring.take(MAX_ROWS).map { it.name to money(it.averageCents) }
            addFacts(labels.recurringBills, recurringRows)?.let { rootChildren += it }
        }

        rootChildren += addAction(
            label = labels.refreshAction,
            plan = "@RefreshInsights(\"refresh\")",
        )
        rootChildren += addAction(
            label = labels.openTransactionsAction,
            plan = "@OpenInsightTransactions(\"transactions\")",
        )

        val root = "root = InsightsBrief(${draft.string(labels.title)}, " +
            "${draft.string(labels.subtitle)}, [${rootChildren.joinToString(", ")}])"
        return draft.render(root)
    }

    private data class CategoryRow(
        val id: Long,
        val name: String,
        val colorHex: String,
        val totalCents: Long,
        val percent: Int,
        val trendPercent: Int,
    )
}
