package ke.pesatrack.app.domain.insights

import java.time.YearMonth

object DefaultInsightRules {
    data class Seed(val label: String, val keywords: String, val colorHex: String)

    val builtIn: List<Seed> = listOf(
        Seed(
            label = "Fuel & transport",
            keywords = "petrol,fuel,shell,totalenergies,total energies,ola energy,rubis,petrol station,gas station,matatu,bus fare,uber,bolt,little cab",
            colorHex = "#EF6C00"
        ),
        Seed(
            label = "Groceries",
            keywords = "naivas,carrefour,quickmart,chandarana,eastmatt supermarket,cleanshelf,supermarket,grocery,greengrocer",
            colorHex = "#2E7D32"
        ),
        Seed(
            label = "Airtime & data",
            keywords = "airtime,data bundle,safaricom,airtel,telekom",
            colorHex = "#1565C0"
        )
    )
}

/** Builds a factual, aggregate-only prompt the user can share with an installed AI agent. */
object AiInsightsPrompt {
    fun build(
        dashboard: InsightsDashboard,
        filter: YearMonth?,
        rules: List<Pair<String, String>>,
        swahili: Boolean = false
    ): String {
        val months = if (filter == null) dashboard.months else listOf(filter)
        val totalSpend = months.sumOf { dashboard.stats[it]?.kesSpend ?: 0L }
        val needsWants = dashboard.needsWantsFor(months)
        val keywordLines = rules.mapNotNull { (label, keywords) ->
            val stats = dashboard.keywordStatsFor(label, keywords, "#000000", months)
            if (stats.count == 0) null else {
                "- $label: KES ${formatAmount(stats.kesCents)} (${stats.count} transactions)"
            }
        }
        val categoryLines = months
            .flatMap { month ->
                dashboard.categoryTotals.map { (categoryId, byMonth) ->
                    dashboard.categoryName(categoryId, false) to (byMonth[month]?.get(HOME_CURRENCY) ?: 0L)
                }
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, values) -> values.sum() }
            .filterValues { it > 0L }
            .entries
            .sortedByDescending { it.value }
            .take(10)
            .map { "- ${it.key}: KES ${formatAmount(it.value)}" }
        val payeeLines = dashboard.payees.take(8).map {
            "- ${it.name}: KES ${formatAmount(it.kesCents)} (${it.count} payments, ${it.categoryName})"
        }
        val range = if (months.isEmpty()) "no data" else {
            "${months.first()} to ${months.last()}"
        }
        return buildString {
            appendLine(
                if (swahili) {
                    "Tafadhali chambua muhtasari huu wa matumizi ya PesaTraQ (fedha zote ni KES; hakuna namba za akaunti au majina ya watu). Toa ushauri wa kibinafsi wa kupunguza matumizi na kuongeza akiba."
                } else {
                    "Please analyse this PesaTraQ spending summary (all amounts KES; no account numbers or personal names included). Give practical, personalised advice to reduce spending and build savings."
                }
            )
            appendLine("Period: $range")
            appendLine("Total spending: KES ${formatAmount(totalSpend)}")
            appendLine("Fuliza draws: KES ${formatAmount(months.sumOf { dashboard.stats[it]?.fulizaKes ?: 0L })}")
            appendLine(
                "Needs vs wants: needs KES ${formatAmount(needsWants.needsCents)}, " +
                    "wants KES ${formatAmount(needsWants.wantsCents)}, " +
                    "savings KES ${formatAmount(needsWants.savingsCents)}, " +
                    "other KES ${formatAmount(needsWants.otherCents)}"
            )
            if (categoryLines.isNotEmpty()) {
                appendLine("Top spending categories:")
                categoryLines.forEach(::appendLine)
            }
            if (keywordLines.isNotEmpty()) {
                appendLine("Keyword breakdowns:")
                keywordLines.forEach(::appendLine)
            }
            if (payeeLines.isNotEmpty()) {
                appendLine("Top payees:")
                payeeLines.forEach(::appendLine)
            }
            appendLine()
            appendLine(
                if (swahili) {
                    "Jibu kwa Kiswahili kwa vifupisho: 1) mwelekeo mkuu, 2) sehemu tatu za kukata, 3) lengo la akiba linalowezekana."
                } else {
                    "Reply concisely with: 1) the key trend, 2) three specific cuts, 3) one realistic savings target."
                }
            )
        }.trim()
    }

    private fun formatAmount(cents: Long): String {
        val whole = cents / 100
        val centsPart = kotlin.math.abs(cents % 100)
        return if (centsPart == 0L) whole.toString() else "$whole.${centsPart.toString().padStart(2, '0')}"
    }
}
