package ke.pesatrack.app.ui.insights.openui

import com.openui.annotations.OpenUIAction
import com.openui.annotations.OpenUIModel

/** One named series of chart values, aligned with the chart's labels. Values are in cents. */
@OpenUIModel
data class InsightSeries(val name: String, val values: List<Double>)

/** One slice of the top-spending pie chart. Values are KES cents; percent is 0..100. */
@OpenUIModel
data class InsightSlice(
    val name: String,
    val valueCents: Long,
    val percent: Int,
    val colorHex: String
)

/** One label/value row in a facts card. */
@OpenUIModel
data class InsightFact(val label: String, val value: String)

/** Visual weight for a summary value or note. */
enum class InsightTone { neutral, positive, warning, negative }

/** Opens the full transactions ledger. */
@OpenUIAction
data class OpenInsightTransactions(val destination: String)

/** Rebuilds the locally generated brief from current data. */
@OpenUIAction
data class RefreshInsights(val reason: String)

/** Plain recurring-payment row passed from the home snapshot to the brief builder. */
data class InsightBriefRecurring(val name: String, val averageCents: Long)
