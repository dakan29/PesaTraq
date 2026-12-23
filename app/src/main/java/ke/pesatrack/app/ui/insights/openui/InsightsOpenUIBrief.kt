package ke.pesatrack.app.ui.insights.openui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import com.openui.compose.OpenUIView
import com.openui.compose.openUIActions
import com.openui.lang.OpenUIError
import java.time.YearMonth
import ke.pesatrack.app.domain.insights.InsightsDashboard

/**
 * Draws the Insights brief from a locally generated OpenUI Lang program.
 *
 * All data comes from [dashboard] and all actions call back into the existing Insights flow.
 * Nothing is sent over the network.
 */
@Composable
@Suppress("LongParameterList")
fun InsightsOpenUIBrief(
    dashboard: InsightsDashboard,
    filter: YearMonth?,
    budgetCents: Long,
    recurring: List<InsightBriefRecurring>,
    onOpenTransactions: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    onError: (List<OpenUIError>) -> Unit = {},
) {
    val labels = rememberInsightsBriefLabels()
    val locale = LocalConfiguration.current.locales[0]
    val program = remember(dashboard, filter, budgetCents, recurring, labels, locale) {
        InsightsProgramBuilder.build(
            dashboard = dashboard,
            filter = filter,
            budgetCents = budgetCents,
            recurring = recurring,
            labels = labels,
            locale = locale,
        )
    }
    val latestOpenTransactions = rememberUpdatedState(onOpenTransactions)
    val latestRefresh = rememberUpdatedState(onRefresh)
    val actions = remember {
        openUIActions {
            on(OpenInsightTransactionsAction) {
                latestOpenTransactions.value()
            }
            on(RefreshInsightsAction) {
                latestRefresh.value()
            }
        }
    }
    OpenUIView(
        source = program,
        isStreaming = false,
        library = AppLibrary,
        modifier = modifier,
        actions = actions,
        onError = onError,
    )
}
