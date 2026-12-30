package ke.pesatrack.app.ui
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalConfiguration

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ke.pesatrack.app.R
import ke.pesatrack.app.data.db.AiInsightEntity
import ke.pesatrack.app.data.db.AppDatabase
import ke.pesatrack.app.data.db.InsightKeywordRuleEntity
import ke.pesatrack.app.data.settings.AiInsightsPreferences
import ke.pesatrack.app.domain.insights.AiInsightsPrompt
import ke.pesatrack.app.domain.insights.DefaultInsightRules
import ke.pesatrack.app.domain.insights.HeatCell
import ke.pesatrack.app.domain.insights.HOME_CURRENCY
import ke.pesatrack.app.domain.insights.INSIGHTS_ZONE
import ke.pesatrack.app.domain.insights.InsightsAggregator
import ke.pesatrack.app.domain.insights.InsightsDashboard
import ke.pesatrack.app.ui.insights.SpendPieCanvas
import ke.pesatrack.app.ui.insights.SpendPieSlice
import ke.pesatrack.app.ui.insights.openui.InsightBriefRecurring
import ke.pesatrack.app.ui.insights.openui.InsightsOpenUIBrief
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JavaTextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val INSIGHTS_PREFS = "insights_dashboard"
private const val KEY_BUDGET_CENTS = "monthly_budget_cents"
private const val CHART_MAX_SCALE = 1.4f

private val kesNumberFormat = object : ThreadLocal<NumberFormat>() {
    override fun initialValue(): NumberFormat = NumberFormat.getIntegerInstance(Locale("en", "KE"))
}
private val countNumberFormat = object : ThreadLocal<NumberFormat>() {
    override fun initialValue(): NumberFormat = NumberFormat.getIntegerInstance(Locale.US)
}

internal fun formatKesNumber(cents: Long): String {
    val amount = BigDecimal.valueOf(cents, 2).setScale(0, RoundingMode.HALF_UP)
    return kesNumberFormat.get()!!.format(amount)
}

internal fun formatKes(cents: Long): String = "${formatKesNumber(cents)} KES"

internal fun formatForeign(cents: Long, currency: String): String {
    val amount = BigDecimal.valueOf(cents, 2).setScale(2, RoundingMode.HALF_UP).toPlainString()
    return "${currency.uppercase(Locale.US)} $amount"
}

internal fun foreignLine(totals: Map<String, Long>): String =
    totals.filterValues { it != 0L }
        .toSortedMap()
        .entries
        .joinToString(" · ") { formatForeign(it.value, it.key) }

internal fun formatCount(value: Int): String = countNumberFormat.get()!!.format(value)

internal fun formatPercent(fraction: Double): String =
    "${(fraction * 100.0).roundToInt()}%"

private fun monthShort(month: YearMonth): String =
    month.month.getDisplayName(JavaTextStyle.SHORT, Locale.getDefault())

private fun monthLong(month: YearMonth): String =
    month.month.getDisplayName(JavaTextStyle.FULL, Locale.getDefault())

private fun monthYear(month: YearMonth): String = "${monthShort(month)} ${month.year}"

private fun formatHour(hour: Int): String =
    LocalTime.of(hour, 0).format(DateTimeFormatter.ofPattern("h a", Locale.getDefault()))

private fun formatLocalDate(local: ZonedDateTime): String =
    local.format(DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()))

private fun niceMax(value: Double): Double {
    if (value <= 0.0 || value.isNaN()) return 1.0
    val power = 10.0.pow(floor(log10(value)))
    val fraction = value / power
    val rounded = when {
        fraction <= 1.0 -> 1.0
        fraction <= 2.0 -> 2.0
        fraction <= 2.5 -> 2.5
        fraction <= 5.0 -> 5.0
        else -> 10.0
    }
    return rounded * power
}

private fun kShort(value: Double): String =
    if (value >= 1000.0) "${(value / 1000.0).roundToInt()}k" else value.roundToInt().toString()

private fun categoryColor(hex: String, fallback: Color): Color =
    runCatching { Color(android.graphics.Color.parseColor(hex)) }.getOrDefault(fallback)

private data class InsightColors(
    val card: Color,
    val card2: Color,
    val ink: Color,
    val ink2: Color,
    val line: Color,
    val grid: Color,
    val accent: Color,
    val accent2: Color,
    val good: Color,
    val bad: Color,
    val warn: Color,
    val heat0: Color
)

@Composable
private fun insightColors(): InsightColors {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    return InsightColors(
        card = scheme.surface,
        card2 = scheme.surfaceVariant.copy(alpha = if (dark) 0.42f else 0.55f),
        ink = scheme.onSurface,
        ink2 = scheme.onSurfaceVariant,
        line = scheme.outlineVariant,
        grid = scheme.outlineVariant.copy(alpha = 0.45f),
        accent = scheme.primary,
        accent2 = scheme.tertiary,
        good = if (dark) Color(0xFF0AAC23) else Color(0xFF008A17),
        bad = scheme.error,
        warn = if (dark) Color(0xFFD28E05) else Color(0xFFB97A00),
        heat0 = scheme.surfaceVariant.copy(alpha = 0.55f)
    )
}

@Composable
internal fun InsightsDashboardScreen(
    data: HomeData,
    loading: Boolean,
    database: AppDatabase,
    refreshToken: Int,
    onOpenTransactions: () -> Unit,
    onRefresh: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences(INSIGHTS_PREFS, Context.MODE_PRIVATE)
    }
    var dashboard by remember { mutableStateOf<InsightsDashboard?>(null) }
    var dashboardLoading by remember { mutableStateOf(true) }
    var loadFailed by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf<YearMonth?>(null) }
    var budgetCents by remember { mutableStateOf(0L) }
    var budgetText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val aiPrefs = remember(context) { AiInsightsPreferences(context) }
    var keywordRules by remember { mutableStateOf<List<InsightKeywordRuleEntity>>(emptyList()) }
    var aiInsights by remember { mutableStateOf<List<AiInsightEntity>>(emptyList()) }
    var awaitingReply by remember { mutableStateOf(aiPrefs.awaitingReply()) }
    var extrasReload by remember { mutableIntStateOf(0) }
    val briefRecurring = remember(data.recurring) {
        data.recurring.map { InsightBriefRecurring(it.displayName, it.averageAmountCents) }
    }

    LaunchedEffect(refreshToken, extrasReload) {
        awaitingReply = aiPrefs.awaitingReply()
        val loaded = withContext(Dispatchers.IO) {
            val dao = database.insightKeywordRuleDao()
            var rules = dao.all()
            if (rules.isEmpty()) {
                DefaultInsightRules.builtIn.forEachIndexed { index, seed ->
                    dao.save(
                        InsightKeywordRuleEntity(
                            label = seed.label,
                            keywords = seed.keywords,
                            colorHex = seed.colorHex,
                            builtIn = true,
                            createdAt = index.toLong()
                        )
                    )
                }
                rules = dao.all()
            }
            rules to database.aiInsightDao().all()
        }
        keywordRules = loaded.first
        aiInsights = loaded.second
    }

    LaunchedEffect(refreshToken, loading) {
        if (loading) return@LaunchedEffect
        dashboardLoading = true
        loadFailed = false
        try {
            val built = withContext(Dispatchers.IO) {
                val transactions = database.transactionDao().visibleForWalletBreakdown()
                val categories = database.categoryDao().all()
                InsightsAggregator.build(transactions, categories, transactions.size)
            }
            dashboard = built
            val defaultBudget = built.defaultBudgetCents()
            val saved = prefs.getLong(KEY_BUDGET_CENTS, -1L)
            val chosen = if (saved > 0L) saved else defaultBudget
            budgetCents = if (saved > 0L) saved else 0L
            budgetText = if (chosen > 0L) (chosen / 100L).toString() else ""
            filter = filter?.takeIf { it in built.months }
        } catch (error: Exception) {
            Log.e("PesaTrack", "Could not build insights dashboard", error)
            loadFailed = true
        } finally {
            dashboardLoading = false
        }
    }

    ScreenColumn {
        InsightsHeader(
            dashboard = dashboard,
            loading = loading || dashboardLoading
        )
        when {
            loading || dashboardLoading -> CenterProgress()
            loadFailed -> Text(
                stringResource(R.string.load_data_failed),
                color = MaterialTheme.colorScheme.error
            )
            dashboard == null || dashboard!!.isEmpty -> InsightsEmptyState()
            else -> {
                val d = dashboard!!
                val effectiveBudget = budgetCents.takeIf { it > 0L } ?: d.defaultBudgetCents()
                MonthChips(
                    dashboard = d,
                    selected = filter,
                    onSelect = { filter = it }
                )
                BudgetField(
                    value = budgetText,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit).take(9)
                        budgetText = digits
                        val cents = (digits.toLongOrNull() ?: 0L) * 100L
                        budgetCents = cents
                        val editor = prefs.edit()
                        if (cents > 0L) editor.putLong(KEY_BUDGET_CENTS, cents) else editor.remove(KEY_BUDGET_CENTS)
                        editor.apply()
                    },
                    defaultBudgetCents = d.defaultBudgetCents(),
                    onUseAverage = {
                        val default = d.defaultBudgetCents()
                        budgetCents = 0L
                        budgetText = if (default > 0L) (default / 100L).toString() else ""
                        prefs.edit().remove(KEY_BUDGET_CENTS).apply()
                    }
                )
                InsightsOpenUIBrief(
                    dashboard = d,
                    filter = filter,
                    budgetCents = effectiveBudget,
                    recurring = briefRecurring,
                    onOpenTransactions = onOpenTransactions,
                    onRefresh = onRefresh,
                    modifier = Modifier.fillMaxWidth(),
                    onError = { errors ->
                        if (errors.isNotEmpty()) {
                            Log.w("PesaTrack", "OpenUI brief error: $errors")
                        }
                    }
                )
                Tiles(d, filter, effectiveBudget)
                DecisionCards(d, effectiveBudget)
                DashboardPanels(
                    dashboard = d,
                    filter = filter,
                    budgetCents = effectiveBudget
                )
                val activeMonths = if (filter == null) d.months else listOf(filter!!)
                NeedsWantsPanel(dashboard = d, months = activeMonths)
                KeywordInsightsPanel(
                    dashboard = d,
                    months = activeMonths,
                    rules = keywordRules,
                    onAddRule = { label, keywords, color ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                database.insightKeywordRuleDao().save(
                                    InsightKeywordRuleEntity(
                                        label = label,
                                        keywords = keywords,
                                        colorHex = color,
                                        createdAt = System.currentTimeMillis()
                                    )
                                )
                            }
                            extrasReload++
                        }
                    },
                    onDeleteRule = { rule ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                database.insightKeywordRuleDao().delete(rule.id)
                            }
                            extrasReload++
                        }
                    }
                )
                AiAgentPanel(
                    aiInsights = aiInsights,
                    awaitingReply = awaitingReply,
                    onAsk = {
                        val activeRules = keywordRules
                            .filter { it.enabled }
                            .map { it.label to it.keywords }
                        val prompt = AiInsightsPrompt.build(
                            dashboard = d,
                            filter = filter,
                            rules = activeRules,
                            swahili = Locale.getDefault().language == "sw"
                        )
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.insights_ai_title))
                            putExtra(Intent.EXTRA_TEXT, prompt)
                        }
                        val chooser = Intent.createChooser(
                            send,
                            context.getString(R.string.insights_ai_chooser_title)
                        )
                        aiPrefs.markAwaitingReply(prompt)
                        try {
                            context.startActivity(chooser)
                            awaitingReply = true
                        } catch (error: ActivityNotFoundException) {
                            aiPrefs.consumeAwaitingReply()
                            awaitingReply = false
                            Log.w("PesaTrack", "No app available to receive AI insights prompt", error)
                        }
                    },
                    onDeleteInsight = { insight ->
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                database.aiInsightDao().delete(insight.id)
                            }
                            extrasReload++
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun InsightsHeader(dashboard: InsightsDashboard?, loading: Boolean) {
    val c = insightColors()
    val scheme = MaterialTheme.colorScheme
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val title = stringResource(R.string.insights_dashboard_title)
    val subtitle = if (dashboard != null && dashboard.months.isNotEmpty()) {
        val first = dashboard.months.first()
        val last = dashboard.months.last()
        val elapsed = dashboard.stats[last]?.elapsedDays ?: last.lengthOfMonth()
        stringResource(
            R.string.insights_dashboard_subtitle,
            first.atDay(1).toString(),
            last.atDay(elapsed).toString(),
            formatCount(dashboard.rawRows)
        )
    } else {
        stringResource(R.string.insights_loading)
    }
    val locale = LocalConfiguration.current.locales[0]
    val clockFormatter = remember(locale) { DateTimeFormatter.ofPattern("HH:mm", locale) }
    val fullFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy, HH:mm", locale)
    }
    val deviceFormatter = remember(locale) {
        DateTimeFormatter.ofPattern("EEE, d MMM, HH:mm", locale)
    }
    var nairobiNow by remember { mutableStateOf(ZonedDateTime.now(INSIGHTS_ZONE)) }
    var showNairobiInfo by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = ZonedDateTime.now(INSIGHTS_ZONE)
            nairobiNow = current
            val millisToNextMinute =
                60_000L - current.second * 1_000L - current.nano / 1_000_000L + 200L
            delay(millisToNextMinute.coerceAtLeast(1_000L))
        }
    }
    val badge: @Composable () -> Unit = {
        Surface(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.insights_nairobi_open)
                ) { showNairobiInfo = true },
            shape = CircleShape,
            color = scheme.surface.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, c.line)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                ClockGlyph(color = c.ink2, modifier = Modifier.size(12.dp))
                Text(
                    stringResource(
                        R.string.insights_nairobi_clock,
                        nairobiNow.format(clockFormatter)
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.ink2
                )
            }
        }
    }
    if (showNairobiInfo) {
        val deviceNow = ZonedDateTime.now()
        AlertDialog(
            onDismissRequest = { showNairobiInfo = false },
            title = { Text(stringResource(R.string.insights_nairobi_time)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(
                            R.string.insights_nairobi_dialog_now,
                            nairobiNow.format(fullFormatter)
                        )
                    )
                    Text(stringResource(R.string.insights_nairobi_dialog_body))
                    if (deviceNow.zone.id != INSIGHTS_ZONE.id) {
                        Text(
                            stringResource(
                                R.string.insights_nairobi_dialog_device,
                                deviceNow.format(deviceFormatter),
                                deviceNow.zone.id
                            )
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNairobiInfo = false }) {
                    Text(stringResource(R.string.close))
                }
            }
        )
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            scheme.primaryContainer.copy(alpha = 0.55f),
                            scheme.surface.copy(alpha = 0.95f)
                        )
                    )
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (largeText) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = c.ink
                    )
                    badge()
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.ink2
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = c.ink
                        )
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.ink2
                        )
                    }
                    badge()
                }
            }
            if (!loading && dashboard != null && dashboard.months.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(c.accent)
                    )
                    Text(
                        stringResource(
                            R.string.insights_header_hint
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.ink2
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthChips(
    dashboard: InsightsDashboard,
    selected: YearMonth?,
    onSelect: (YearMonth?) -> Unit
) {
    val sameYear = dashboard.months.first().year == dashboard.months.last().year
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selected == null,
            onClick = { onSelect(null) },
            label = {
                Text(
                    stringResource(
                        R.string.insights_month_range,
                        monthShort(dashboard.months.first()),
                        monthShort(dashboard.months.last())
                    )
                )
            }
        )
        dashboard.months.forEach { month ->
            FilterChip(
                selected = selected == month,
                onClick = { onSelect(month) },
                label = {
                    Text(
                        if (sameYear) monthShort(month) else monthYear(month)
                    )
                }
            )
        }
    }
}

@Composable
private fun BudgetField(
    value: String,
    onValueChange: (String) -> Unit,
    defaultBudgetCents: Long,
    onUseAverage: () -> Unit
) {
    val c = insightColors()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = c.card),
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val largeText = LocalDensity.current.fontScale >= 1.5f
            if (largeText) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        stringResource(R.string.insights_budget_label),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = c.ink
                    )
                    Text(
                        stringResource(R.string.insights_budget_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = c.ink2
                    )
                    TextButton(
                        onClick = onUseAverage,
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
                    ) {
                        Text(stringResource(R.string.insights_use_average))
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.insights_budget_label),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = c.ink
                        )
                        Text(
                            stringResource(R.string.insights_budget_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.ink2
                        )
                    }
                    TextButton(onClick = onUseAverage) {
                        Text(stringResource(R.string.insights_use_average))
                    }
                }
            }
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                leadingIcon = { Text("KES", style = MaterialTheme.typography.labelMedium) },
                placeholder = {
                    if (defaultBudgetCents > 0L) {
                        Text(formatKesNumber(defaultBudgetCents))
                    }
                },
                supportingText = if (defaultBudgetCents > 0L) {
                    {
                        Text(
                            stringResource(
                                R.string.insights_budget_default_hint,
                                formatKesNumber(defaultBudgetCents)
                            )
                        )
                    }
                } else null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun Tiles(
    dashboard: InsightsDashboard,
    filter: YearMonth?,
    budgetCents: Long
) {
    val months = if (filter == null) dashboard.months else listOf(filter)
    val stats = months.mapNotNull { dashboard.stats[it] }
    if (stats.isEmpty()) return
    val spend = stats.sumOf { it.kesSpend }
    val fuliza = stats.sumOf { it.fulizaKes }
    val draws = stats.sumOf { it.fulizaCount }
    val fees = stats.sumOf { it.txFeesKes + it.fulizaFeeKes }
    val days = stats.sumOf { it.elapsedDays }.coerceAtLeast(1)
    val share = if (spend > 0L) fuliza.toDouble() / spend.toDouble() else 0.0
    val foreign = LinkedHashMap<String, Long>()
    stats.forEach { month ->
        month.foreignSpend.forEach { (currency, amount) ->
            foreign[currency] = (foreign[currency] ?: 0L) + amount
        }
    }

    val lastMonth = dashboard.months.lastOrNull()
    val lastStats = lastMonth?.let { dashboard.stats[it] }
    val viewLabel = if (filter == null) {
        stringResource(
            R.string.insights_tile_spent_note,
            monthShort(dashboard.months.first()),
            monthShort(dashboard.months.last())
        )
    } else {
        monthShort(filter)
    }
    val foreignNote = if (foreign.isNotEmpty()) {
        stringResource(R.string.insights_tile_foreign_line, foreignLine(foreign))
    } else {
        null
    }
    val spentNote = if (foreignNote != null) "$viewLabel\n$foreignNote" else viewLabel

    val fourth = if (filter != null && filter == lastMonth && lastStats != null) {
        val left = budgetCents - spend
        val daysLeft = lastStats.daysInMonth - lastStats.elapsedDays
        TileData(
            label = stringResource(R.string.insights_tile_safe_daily),
            value = if (left > 0L && daysLeft > 0) formatKes(left / daysLeft) else "0 KES",
            note = if (left > 0L) {
                stringResource(R.string.insights_tile_safe_daily_note, formatKes(left), daysLeft)
            } else {
                stringResource(R.string.insights_tile_over_budget_note, formatKes(-left))
            }
        )
    } else {
        TileData(
            label = stringResource(R.string.insights_tile_average_day),
            value = formatKes(spend / days),
            note = stringResource(R.string.insights_tile_average_day_note, days)
        )
    }

    val tiles = listOf(
        TileData(
            label = stringResource(R.string.insights_tile_spent),
            value = formatKes(spend),
            note = spentNote
        ),
        TileData(
            label = stringResource(R.string.insights_tile_fuliza),
            value = formatKes(fuliza),
            note = stringResource(R.string.insights_tile_fuliza_note, draws, formatKes(fees))
        ),
        TileData(
            label = stringResource(R.string.insights_tile_fuliza_share),
            value = formatPercent(share),
            note = if (share > 0.3) {
                stringResource(R.string.insights_tile_fuliza_share_note_above)
            } else {
                stringResource(R.string.insights_tile_fuliza_share_note_below)
            }
        ),
        fourth
    )

    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val singleColumn = maxWidth < 360.dp || fontScale >= 1.5f
        if (singleColumn) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.forEachIndexed { index, tile ->
                    Tile(tile, tileAccent(index), Modifier.fillMaxWidth())
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(2).forEachIndexed { rowIndex, pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEachIndexed { pairIndex, tile ->
                            val index = rowIndex * 2 + pairIndex
                            Tile(tile, tileAccent(index), Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

private data class TileData(
    val label: String,
    val value: String,
    val note: String
)

@Composable
private fun tileAccent(index: Int): Color {
    val c = insightColors()
    return when (index % 4) {
        0 -> c.accent
        1 -> c.accent2
        2 -> c.warn
        else -> c.good
    }
}

@Composable
private fun Tile(tile: TileData, accent: Color, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val c = insightColors()
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = c.card),
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent)
                )
                Text(
                    tile.label.uppercase(locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = c.ink2,
                    letterSpacing = 0.6.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                tile.value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = c.ink,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                tile.note,
                style = MaterialTheme.typography.bodySmall,
                color = c.ink2
            )
        }
    }
}

private enum class DecisionSeverity { BAD, WARN, GOOD }

private data class DecisionUi(
    val severity: DecisionSeverity,
    val label: String,
    val title: String,
    val body: String,
    val action: String
)

@Composable
private fun DecisionCards(dashboard: InsightsDashboard, budgetCents: Long) {
    val cards = rememberDecisionCards(dashboard, budgetCents)
    val c = insightColors()
    Text(
        stringResource(R.string.insights_decisions_title, monthLong(dashboard.months.last())),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold,
        color = c.ink
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 840.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                cards.forEach { card ->
                    DecisionCard(card, Modifier.weight(1f))
                }
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                cards.forEach { card ->
                    DecisionCard(card, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun rememberDecisionCards(
    dashboard: InsightsDashboard,
    budgetCents: Long
): List<DecisionUi> {
    val currentMonth = dashboard.months.last()
    val stats = dashboard.stats[currentMonth] ?: return emptyList()
    val firstStats = dashboard.stats[dashboard.months.first()] ?: stats
    val previousMonths = dashboard.months.dropLast(1)
    val cards = ArrayList<DecisionUi>(3)

    // 1. Fuliza dependence
    val share = stats.fulizaShare
    val rate = stats.fulizaCount.toDouble() / stats.elapsedDays.coerceAtLeast(1)
    val baseRate = firstStats.fulizaCount.toDouble() / firstStats.elapsedDays.coerceAtLeast(1)
    val projectedFees = ((stats.fulizaFeeKes + stats.txFeesKes).toDouble() /
        stats.elapsedDays.coerceAtLeast(1) * stats.daysInMonth).roundToLong()
    val dailyRide = if (dashboard.smRideDays > 0) {
        val averageRide = dashboard.smRideKes.toDouble() / dashboard.smRideDays
        (ceil(averageRide / 100_000.0) * 100_000.0).roundToLong()
    } else {
        0L
    }
    val severeFuliza = share > 0.3
    if (stats.fulizaKes <= 0L) {
        cards += DecisionUi(
            severity = DecisionSeverity.GOOD,
            label = stringResource(R.string.insights_decision_on_track),
            title = stringResource(R.string.insights_fuliza_none_title),
            body = stringResource(R.string.insights_fuliza_none_body, monthLong(currentMonth)),
            action = stringResource(R.string.insights_fuliza_none_action)
        )
    } else {
        cards += DecisionUi(
            severity = if (severeFuliza) DecisionSeverity.BAD else DecisionSeverity.GOOD,
            label = stringResource(
                if (severeFuliza) R.string.insights_decision_act_now
                else R.string.insights_decision_on_track
            ),
            title = stringResource(R.string.insights_fuliza_title),
            body = stringResource(
                R.string.insights_fuliza_body,
                (share * 100.0).roundToInt(),
                monthLong(currentMonth),
                formatKesNumber(stats.fulizaKes),
                formatKesNumber(stats.kesSpend),
                rate,
                baseRate,
                monthLong(dashboard.months.first())
            ),
            action = if (dailyRide > 0L) {
                stringResource(
                    R.string.insights_fuliza_action,
                    formatKesNumber(dailyRide),
                    dashboard.smRideCount,
                    formatKesNumber(dashboard.smRideKes),
                    formatKesNumber(projectedFees)
                )
            } else {
                stringResource(R.string.insights_fuliza_action_no_ride)
            }
        )
    }

    // 2. Month pace against budget
    val projectedMonthCents = stats.projectedKes
    val difference = budgetCents - projectedMonthCents
    val left = budgetCents - stats.kesSpend
    val daysLeft = stats.daysInMonth - stats.elapsedDays
    val paceSeverity = when {
        difference < 0L -> DecisionSeverity.BAD
        budgetCents > 0L && difference < budgetCents * 0.05 -> DecisionSeverity.WARN
        else -> DecisionSeverity.GOOD
    }
    val paceLabel = when (paceSeverity) {
        DecisionSeverity.BAD -> stringResource(R.string.insights_decision_over_pace)
        DecisionSeverity.WARN -> stringResource(R.string.insights_decision_watch)
        DecisionSeverity.GOOD -> stringResource(R.string.insights_decision_on_track)
    }
    val paceAction = when {
        left > 0L && daysLeft > 0 -> stringResource(
            R.string.insights_pace_action_remaining,
            formatKesNumber(left / daysLeft),
            daysLeft
        )
        left > 0L -> stringResource(R.string.insights_pace_action_complete)
        else -> stringResource(R.string.insights_pace_action_used)
    }
    cards += DecisionUi(
        severity = paceSeverity,
        label = paceLabel,
        title = stringResource(R.string.insights_pace_title),
        body = stringResource(
            R.string.insights_pace_body,
            formatKesNumber(projectedMonthCents),
            formatKesNumber(abs(difference)),
            stringResource(
                if (difference < 0L) R.string.insights_pace_over
                else R.string.insights_pace_under
            ),
            formatKesNumber(budgetCents)
        ),
        action = paceAction
    )

    // 3. Biggest rising category (only categories with a meaningful earlier average)
    data class Rise(
        val id: Long,
        val name: String,
        val averageCents: Long,
        val projectedCents: Long
    ) {
        val changeCents: Long get() = projectedCents - averageCents
    }
    val rises = dashboard.categoryTotals.mapNotNull { (categoryId, byMonth) ->
        val average = if (previousMonths.isEmpty()) {
            0L
        } else {
            previousMonths.sumOf { byMonth[it]?.get(HOME_CURRENCY) ?: 0L } / previousMonths.size
        }
        if (average < 150_000L) return@mapNotNull null
        val current = byMonth[currentMonth]?.get(HOME_CURRENCY) ?: 0L
        val projectedCategory = if (stats.elapsedDays > 0) {
            current * stats.daysInMonth / stats.elapsedDays
        } else {
            current
        }
        Rise(
            id = categoryId,
            name = dashboard.categoryName(categoryId, isSwahili()),
            averageCents = average,
            projectedCents = projectedCategory
        )
    }
    val biggestRise = rises.maxByOrNull { it.changeCents }
    if (biggestRise != null && biggestRise.changeCents > 200_000L) {
        cards += DecisionUi(
            severity = DecisionSeverity.WARN,
            label = stringResource(R.string.insights_decision_watch),
            title = stringResource(R.string.insights_category_rising_title, biggestRise.name),
            body = stringResource(
                R.string.insights_category_rising_body,
                biggestRise.name,
                formatKesNumber(biggestRise.projectedCents),
                formatKesNumber(biggestRise.changeCents),
                formatKesNumber(biggestRise.averageCents)
            ),
            action = stringResource(
                R.string.insights_category_rising_action,
                formatKesNumber(biggestRise.averageCents)
            )
        )
    } else {
        cards += DecisionUi(
            severity = DecisionSeverity.GOOD,
            label = stringResource(R.string.insights_decision_on_track),
            title = stringResource(R.string.insights_category_steady_title),
            body = stringResource(R.string.insights_category_steady_body),
            action = stringResource(R.string.insights_category_steady_action)
        )
    }
    return cards
}

@Composable
private fun DecisionCard(card: DecisionUi, modifier: Modifier) {
    val c = insightColors()
    val severityColor = when (card.severity) {
        DecisionSeverity.BAD -> c.bad
        DecisionSeverity.WARN -> c.warn
        DecisionSeverity.GOOD -> c.good
    }
    val icon = when (card.severity) {
        DecisionSeverity.BAD -> "▲"
        DecisionSeverity.WARN -> "●"
        DecisionSeverity.GOOD -> "✓"
    }
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = c.card),
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .background(severityColor)
            )
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = severityColor.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, severityColor.copy(alpha = 0.35f))
                ) {
                    Text(
                        "$icon ${card.label}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = severityColor
                    )
                }
                Text(
                    card.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = c.ink
                )
                Text(
                    card.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.ink
                )
                Text(
                    card.action,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = c.ink
                )
            }
        }
    }
}

@Composable
private fun DashboardPanels(
    dashboard: InsightsDashboard,
    filter: YearMonth?,
    budgetCents: Long
) {
    val c = insightColors()
    val selectedMonth = filter ?: dashboard.months.last()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 840.dp
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            PanelPair(
                wide = wide,
                first = {
                    InsightPanel(
                        title = stringResource(R.string.insights_panel_pie_title),
                        caption = stringResource(R.string.insights_panel_pie_caption)
                    ) {
                        TopSpendingPieChart(
                            dashboard = dashboard,
                            filter = filter
                        )
                    }
                },
                second = {
                    InsightPanel(
                        title = stringResource(R.string.insights_panel_fuliza_title),
                        caption = stringResource(R.string.insights_panel_fuliza_caption),
                        accent = c.accent2
                    ) {
                        FulizaChart(dashboard, filter)
                    }
                }
            )

            PanelPair(
                wide = wide,
                first = {
                    InsightPanel(
                        title = if (filter == null) {
                            stringResource(R.string.insights_panel_categories_title)
                        } else {
                            stringResource(
                                R.string.insights_panel_categories_title_filtered,
                                monthShort(filter)
                            )
                        },
                        caption = if (filter == null) {
                            stringResource(R.string.insights_panel_categories_caption_all)
                        } else {
                            stringResource(R.string.insights_panel_categories_caption_filtered)
                        }
                    ) {
                        CategoryChart(dashboard, filter)
                    }
                },
                second = {
                    InsightPanel(
                        title = stringResource(
                            R.string.insights_panel_burndown_title,
                            monthShort(selectedMonth)
                        ),
                        caption = stringResource(
                            R.string.insights_panel_burndown_caption,
                            formatKesNumber(budgetCents)
                        ),
                        accent = c.accent2
                    ) {
                        BurnDownChart(dashboard, selectedMonth, budgetCents)
                    }
                }
            )

            PanelPair(
                wide = wide,
                first = {
                    InsightPanel(
                        title = stringResource(R.string.insights_panel_heat_title),
                        caption = heatSummary(dashboard, filter)
                    ) {
                        HeatmapChart(dashboard, filter)
                    }
                },
                second = {
                    InsightPanel(
                        title = stringResource(
                            R.string.insights_panel_payees_title,
                            monthShort(dashboard.months.first()),
                            monthShort(dashboard.months.last())
                        ),
                        caption = stringResource(R.string.insights_panel_payees_caption)
                    ) {
                        PayeeList(dashboard)
                    }
                }
            )

            ForeignPanel(dashboard)
            DataTables(dashboard)
            Notes(dashboard)
        }
    }
}

@Composable
private fun PanelPair(
    wide: Boolean,
    first: @Composable () -> Unit,
    second: @Composable () -> Unit
) {
    if (wide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(Modifier.weight(1f)) { first() }
            Box(Modifier.weight(1f)) { second() }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            first()
            second()
        }
    }
}

@Composable
private fun InsightPanel(
    title: String,
    caption: String? = null,
    accent: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val c = insightColors()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = c.card),
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent ?: c.accent)
                )
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = c.ink
                )
            }
            if (caption != null) {
                Text(
                    caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = c.ink2
                )
            }
            content()
        }
    }
}

@Composable
private fun ClockGlyph(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = 1.5.dp.toPx()
        val radius = size.minDimension / 2f - stroke / 2f
        val center = Offset(size.width / 2f, size.height / 2f)
        drawCircle(color = color, radius = radius, style = Stroke(width = stroke))
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x, center.y - radius * 0.55f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = center,
            end = Offset(center.x + radius * 0.42f, center.y),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun ChartCaption(text: String) {
    val c = insightColors()
    Text(
        text.ifBlank { stringResource(R.string.insights_caption_hint) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 34.dp),
        style = MaterialTheme.typography.bodySmall,
        color = c.ink2
    )
}

private fun DrawScope.drawChartLabel(
    measurer: TextMeasurer,
    text: String,
    x: Float,
    y: Float,
    color: Color,
    size: Float = 11f,
    center: Boolean = false,
    right: Boolean = false,
    bold: Boolean = false,
    maxWidth: Float? = null
) {
    val style = TextStyle(
        color = color,
        fontSize = size.sp,
        fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal
    )
    var label = text
    var measured = measurer.measure(label, style, maxLines = 1, softWrap = false)
    if (maxWidth != null && measured.size.width > maxWidth && label.length > 2) {
        while (label.length > 2 && measured.size.width > maxWidth) {
            label = label.dropLast(2) + "…"
            measured = measurer.measure(label, style, maxLines = 1, softWrap = false)
        }
    }
    val dx = if (center) measured.size.width / 2f else if (right) measured.size.width.toFloat() else 0f
    drawText(measured, topLeft = Offset(x - dx, y - measured.size.height / 2f))
}

@Composable
private fun TopSpendingPieChart(
    dashboard: InsightsDashboard,
    filter: YearMonth?
) {
    val c = insightColors()
    val resources = LocalResources.current
    val swahili = isSwahili()
    val months = if (filter == null) dashboard.months else listOf(filter)
    val slices = remember(dashboard, filter) { dashboard.spendSlicesFor(months) }
    val total = slices.sumOf { it.kesCents }
    if (slices.isEmpty() || total <= 0L) {
        ChartCaption(stringResource(R.string.insights_pie_empty))
        return
    }
    var selected by remember(dashboard, filter) { mutableStateOf<Int?>(null) }
    val fallbackColors = listOf(c.accent, c.accent2, c.warn, c.good, c.bad)
    val names = slices.map { slice ->
        slice.categoryId?.let { dashboard.categoryName(it, swahili) }
            ?: stringResource(R.string.insights_chart_other_categories)
    }
    val percents = slices.map { slice ->
        ((slice.kesCents * 100.0) / total).roundToInt()
    }
    val visualSlices = slices.mapIndexed { index, slice ->
        SpendPieSlice(
            label = names[index],
            valueCents = slice.kesCents,
            color = categoryColor(slice.colorHex, fallbackColors[index % fallbackColors.size])
        )
    }
    val description = names.mapIndexed { index, name ->
        resources.getString(
            R.string.insights_pie_detail,
            name,
            formatKesNumber(slices[index].kesCents),
            percents[index]
        )
    }.joinToString("; ")
    val selectedCaption = selected?.let { index ->
        resources.getString(
            R.string.insights_pie_detail,
            names[index],
            formatKesNumber(slices[index].kesCents),
            percents[index]
        )
    }.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.insights_pie_total, formatKesNumber(total)),
            style = MaterialTheme.typography.labelLarge,
            color = c.ink2
        )
        SpendPieCanvas(
            slices = visualSlices,
            selectedIndex = selected,
            onSelect = { index -> selected = if (selected == index) null else index },
            separatorColor = c.card,
            description = description,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            slices.forEachIndexed { index, slice ->
                val isSelected = selected == index
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSelected) c.card2 else Color.Transparent)
                        .clickable(role = Role.Button) {
                            selected = if (isSelected) null else index
                        }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(visualSlices[index].color)
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            names[index],
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = c.ink
                        )
                        Text(
                            stringResource(
                                R.string.insights_pie_legend,
                                formatKesNumber(slice.kesCents),
                                percents[index]
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.ink2
                        )
                    }
                }
            }
        }
        ChartCaption(selectedCaption.ifBlank { stringResource(R.string.insights_pie_hint) })
    }
}

@Composable
private fun FulizaChart(dashboard: InsightsDashboard, selected: YearMonth?) {
    val resources = LocalResources.current
    val c = insightColors()
    val context = LocalContext.current
    val measurer = rememberTextMeasurer()
    var caption by remember { mutableStateOf("") }
    val months = dashboard.months
    if (months.isEmpty()) {
        ChartCaption("")
        return
    }
    val maxValue = niceMax(
        months.maxOf { (dashboard.stats[it]?.fulizaKes ?: 0L) / 100.0 } * 1.12
    ).coerceAtLeast(1.0)
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
    val chartScale = fontScale.coerceAtMost(CHART_MAX_SCALE)
    fun chartSp(base: Float): Float = base * chartScale / fontScale
    val density = LocalDensity.current
    val axisStyle = TextStyle(fontSize = chartSp(10.5f).sp)
    val monthStyle = TextStyle(fontSize = chartSp(10.5f).sp)
    val axisLabelWidth = (0..4).maxOf { i ->
        measurer.measure(
            kShort(maxValue * i / 4),
            axisStyle,
            maxLines = 1,
            softWrap = false
        ).size.width
    }
    val leftPx = axisLabelWidth + with(density) { (8.dp * chartScale).toPx() }
    val rightPx = with(density) { (8.dp * chartScale).toPx() }
    val topPx = with(density) { (38.dp * chartScale).toPx() }
    val bottomPx = with(density) { (32.dp * chartScale).toPx() }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(260.dp * chartScale)
            .pointerInput(dashboard, selected, leftPx, rightPx) {
                detectTapGestures { offset ->
                    val slot = (size.width - leftPx - rightPx) / months.size
                    val index = ((offset.x - leftPx) / slot).toInt().coerceIn(0, months.lastIndex)
                    val month = months[index]
                    val stats = dashboard.stats[month] ?: return@detectTapGestures
                    caption = resources.getString(
                        R.string.insights_chart_fuliza_detail,
                        monthShort(month),
                        formatKesNumber(stats.fulizaKes),
                        stats.fulizaCount,
                        stats.fulizaCount.toDouble() / stats.elapsedDays.coerceAtLeast(1),
                        formatKesNumber(stats.fulizaRepaidKes),
                        formatKesNumber(stats.fulizaFeeKes),
                        (stats.fulizaShare * 100.0).roundToInt()
                    )
                }
            }
    ) {
        val left = leftPx
        val right = rightPx
        val top = topPx
        val bottom = bottomPx
        val chartWidth = size.width - left - right
        val chartHeight = size.height - top - bottom
        fun y(value: Double): Float = (top + chartHeight - (value / maxValue) * chartHeight).toFloat()

        for (i in 0..4) {
            val value = maxValue * i / 4
            drawLine(c.grid, Offset(left, y(value)), Offset(size.width - right, y(value)), 1.dp.toPx())
            drawChartLabel(
                measurer, kShort(value), left - (6.dp * chartScale).toPx(), y(value), c.ink2,
                size = chartSp(10.5f), right = true
            )
        }
        val slot = chartWidth / months.size
        val barWidth = min((58.dp * chartScale).toPx(), slot * 0.56f)
        val narrow = slot < (110.dp * chartScale).toPx()
        val valueMaxWidth = slot - (4.dp * chartScale).toPx()
        val subMaxWidth = slot - (2.dp * chartScale).toPx()
        months.forEachIndexed { index, month ->
            val stats = dashboard.stats[month] ?: return@forEachIndexed
            val value = stats.fulizaKes / 100.0
            val centerX = left + slot * index + slot / 2f
            val alpha = if (selected == null || selected == month) 1f else 0.35f
            drawRoundRect(
                color = c.accent2.copy(alpha = alpha),
                topLeft = Offset(centerX - barWidth / 2f, y(value)),
                size = Size(barWidth, y(0.0) - y(value)),
                cornerRadius = CornerRadius((5.dp * chartScale).toPx())
            )
            drawChartLabel(
                measurer, kShort(value), centerX, y(value) - (23.dp * chartScale).toPx(), c.ink,
                size = chartSp(10.5f), center = true, bold = true, maxWidth = valueMaxWidth
            )
            val share = (stats.fulizaShare * 100.0).roundToInt()
            val subLabel = if (narrow) {
                resources.getString(R.string.insights_chart_share_only, share)
            } else {
                resources.getString(R.string.insights_chart_draws_share, stats.fulizaCount, share)
            }
            drawChartLabel(
                measurer, subLabel, centerX, y(value) - (9.dp * chartScale).toPx(), c.ink2,
                size = chartSp(9.5f), center = true, maxWidth = subMaxWidth
            )
            val shortMonth = monthShort(month)
            val fullMonthLabel = if (stats.elapsedDays < stats.daysInMonth) {
                resources.getString(
                    R.string.insights_month_to,
                    shortMonth,
                    stats.elapsedDays
                )
            } else {
                shortMonth
            }
            val monthLabel = if (
                measurer.measure(fullMonthLabel, monthStyle, maxLines = 1, softWrap = false)
                    .size.width > subMaxWidth
            ) {
                shortMonth
            } else {
                fullMonthLabel
            }
            drawChartLabel(
                measurer, monthLabel, centerX, size.height - (12.dp * chartScale).toPx(), c.ink2,
                size = chartSp(10.5f), center = true, maxWidth = subMaxWidth
            )
        }
    }
    ChartCaption(caption)
}

@Composable
private fun BurnDownChart(
    dashboard: InsightsDashboard,
    month: YearMonth,
    budgetCents: Long
) {
    val resources = LocalResources.current
    val c = insightColors()
    val context = LocalContext.current
    val measurer = rememberTextMeasurer()
    var caption by remember { mutableStateOf("") }
    val stats = dashboard.stats[month] ?: return
    val days = stats.daysInMonth.coerceAtLeast(1)
    val elapsed = stats.elapsedDays.coerceIn(1, days)
    val cumulative = DoubleArray(days)
    var running = 0.0
    val daily = dashboard.dailyKes[month]
    for (day in 0 until days) {
        running += (daily?.getOrNull(day) ?: 0L) / 100.0
        cumulative[day] = running
    }
    val total = cumulative[elapsed - 1]
    val projectedEnd = if (elapsed < days) total / elapsed * days else total
    val budget = budgetCents / 100.0
    val maxValue = niceMax(max(budget, max(projectedEnd, total)) * 1.05).coerceAtLeast(1.0)
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
    val chartScale = fontScale.coerceAtMost(CHART_MAX_SCALE)
    fun chartSp(base: Float): Float = base * chartScale / fontScale
    val density = LocalDensity.current
    val axisStyle = TextStyle(fontSize = chartSp(10.5f).sp)
    val axisLabelWidth = (0..4).maxOf { i ->
        measurer.measure(
            kShort(maxValue * i / 4),
            axisStyle,
            maxLines = 1,
            softWrap = false
        ).size.width
    }
    val leftPx = axisLabelWidth + with(density) { (8.dp * chartScale).toPx() }
    val rightPx = with(density) { (10.dp * chartScale).toPx() }
    val topPx = with(density) { (20.dp * chartScale).toPx() }
    val bottomPx = with(density) { (32.dp * chartScale).toPx() }
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(250.dp * chartScale)
            .pointerInput(dashboard, month, budgetCents, elapsed, leftPx, rightPx) {
                detectTapGestures { offset ->
                    val chartWidth = size.width - leftPx - rightPx
                    val day = (((offset.x - leftPx) / chartWidth) * (days - 1) + 1)
                        .roundToInt()
                        .coerceIn(1, days)
                    val pace = budget * (day - 1) / (days - 1).coerceAtLeast(1)
                    caption = if (day <= elapsed) {
                        val spent = cumulative[day - 1]
                        val difference = spent - pace
                        resources.getString(
                            R.string.insights_chart_burndown_detail,
                            monthShort(month),
                            day,
                            formatKesNumber((spent * 100.0).roundToLong()),
                            formatKesNumber((pace * 100.0).roundToLong()),
                            if (difference >= 0.0) {
                                resources.getString(
                                    R.string.insights_chart_ahead,
                                    formatKesNumber((difference * 100.0).roundToLong())
                                )
                            } else {
                                resources.getString(
                                    R.string.insights_chart_behind,
                                    formatKesNumber((-difference * 100.0).roundToLong())
                                )
                            }
                        )
                    } else {
                        val projected = total / elapsed * day
                        resources.getString(
                            R.string.insights_chart_burndown_projected,
                            monthShort(month),
                            day,
                            formatKesNumber((projected * 100.0).roundToLong()),
                            formatKesNumber((pace * 100.0).roundToLong())
                        )
                    }
                }
            }
    ) {
        val left = leftPx
        val right = rightPx
        val top = topPx
        val bottom = bottomPx
        val chartWidth = size.width - left - right
        val chartHeight = size.height - top - bottom
        val divisor = (days - 1).coerceAtLeast(1).toFloat()
        fun x(day: Int): Float = left + (day - 1f) / divisor * chartWidth
        fun y(value: Double): Float = (top + chartHeight - (value / maxValue) * chartHeight).toFloat()

        for (i in 0..4) {
            val value = maxValue * i / 4
            drawLine(c.grid, Offset(left, y(value)), Offset(size.width - right, y(value)), 1.dp.toPx())
            drawChartLabel(
                measurer, kShort(value), left - (6.dp * chartScale).toPx(), y(value), c.ink2,
                size = chartSp(10.5f), right = true
            )
        }
        listOf(1, 5, 10, 15, 20, 25, days)
            .distinct()
            .filter { it in 1..days }
            .forEach { day ->
                drawChartLabel(
                    measurer, day.toString(), x(day), size.height - (12.dp * chartScale).toPx(), c.ink2,
                    size = chartSp(10f), center = true
                )
            }
        drawLine(
            c.ink2,
            Offset(x(1), y(0.0)),
            Offset(x(days), y(budget)),
            1.5.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 10f))
        )
        if (elapsed < days) {
            drawLine(
                c.accent.copy(alpha = 0.65f),
                Offset(x(elapsed), y(total)),
                Offset(x(days), y(projectedEnd)),
                2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f))
            )
        }
        val path = Path()
        for (day in 0 until elapsed) {
            if (day == 0) {
                path.moveTo(x(1), y(cumulative[0]))
            } else {
                path.lineTo(x(day + 1), y(cumulative[day]))
            }
        }
        drawPath(
            path,
            c.accent,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
        drawCircle(c.card, (6.dp * chartScale).toPx(), Offset(x(elapsed), y(total)))
        drawCircle(c.accent, (4.dp * chartScale).toPx(), Offset(x(elapsed), y(total)))
        drawChartLabel(
            measurer,
            if (elapsed < days) {
                resources.getString(
                    R.string.insights_projected,
                    formatKesNumber((projectedEnd * 100.0).roundToLong())
                )
            } else {
                resources.getString(
                    R.string.insights_total,
                    formatKesNumber((total * 100.0).roundToLong())
                )
            },
            size.width - right,
            max(
                top + (10.dp * chartScale).toPx(),
                y(if (elapsed < days) projectedEnd else total) - (10.dp * chartScale).toPx()
            ),
            c.ink,
            size = chartSp(10.5f),
            right = true,
            bold = true
        )
    }
    ChartCaption(caption)
}

@Composable
private fun CategoryChart(dashboard: InsightsDashboard, filter: YearMonth?) {
    val c = insightColors()
    val months = if (filter == null) dashboard.months else listOf(filter)
    val previous = dashboard.months.dropLast(1).ifEmpty { dashboard.months }
    val rows = dashboard.categoryTotals.mapNotNull { (categoryId, byMonth) ->
        val kes = months.sumOf { byMonth[it]?.get(HOME_CURRENCY) ?: 0L }
        val foreign = sortedMapOf<String, Long>()
        months.forEach { month ->
            byMonth[month]?.forEach { (currency, amount) ->
                if (currency != HOME_CURRENCY) {
                    foreign[currency] = (foreign[currency] ?: 0L) + amount
                }
            }
        }
        val hasForeign = foreign.values.any { it != 0L }
        if (kes <= 0L && !hasForeign) return@mapNotNull null
        val average = if (previous.isEmpty()) 0L else {
            previous.sumOf { byMonth[it]?.get(HOME_CURRENCY) ?: 0L } / previous.size
        }
        val info = dashboard.categories[categoryId]
        CategoryBarData(
            name = dashboard.categoryName(categoryId, isSwahili()),
            kesCents = kes,
            averageCents = average,
            foreign = foreign.filterValues { it != 0L },
            color = categoryColor(info?.colorHex ?: "", c.accent)
        )
    }.sortedByDescending { it.kesCents }

    val top = rows.take(9).toMutableList()
    val rest = rows.drop(9)
    if (rest.isNotEmpty()) {
        top += CategoryBarData(
            name = stringResource(R.string.insights_chart_other_categories),
            kesCents = rest.sumOf { it.kesCents },
            averageCents = rest.sumOf { it.averageCents },
            foreign = emptyMap(),
            color = c.ink2
        )
    }
    if (top.isEmpty()) {
        Text(
            stringResource(R.string.detail_empty),
            style = MaterialTheme.typography.bodySmall,
            color = c.ink2
        )
        return
    }
    val maxValue = max(
        top.maxOfOrNull { it.kesCents } ?: 1L,
        if (filter != null) top.maxOfOrNull { it.averageCents } ?: 0L else 0L
    ).coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        top.forEach { row ->
            CategoryBar(row, maxValue, showAverage = filter != null)
        }
    }
}

private data class CategoryBarData(
    val name: String,
    val kesCents: Long,
    val averageCents: Long,
    val foreign: Map<String, Long>,
    val color: Color
)

@Composable
private fun CategoryBar(
    row: CategoryBarData,
    maxValue: Long,
    showAverage: Boolean
) {
    val c = insightColors()
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val targetFraction = (row.kesCents.toFloat() / maxValue.toFloat()).coerceIn(0.01f, 1f)
    val fraction by animateFloatAsState(targetFraction, label = "categoryBar")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    row.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.ink
                )
                if (row.foreign.isNotEmpty()) {
                    if (largeText) {
                        row.foreign.toSortedMap().forEach { (currency, cents) ->
                            Text(
                                "+ ${formatForeign(cents, currency)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.ink2
                            )
                        }
                    } else {
                        Text(
                            "+ ${foreignLine(row.foreign)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.ink2
                        )
                    }
                }
            }
            Text(
                formatKesNumber(row.kesCents),
                modifier = Modifier.padding(start = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = c.ink
            )
        }
        BoxWithConstraints(
            Modifier
                .fillMaxWidth()
                .height(10.dp)
                .clip(RoundedCornerShape(5.dp))
                .background(c.card2)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(5.dp))
                    .background(row.color)
            )
            if (showAverage && row.averageCents > 0L) {
                val averageFraction = (row.averageCents.toFloat() / maxValue.toFloat()).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .offset(x = maxWidth * averageFraction)
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(c.ink)
                )
            }
        }
    }
}

@Composable
private fun PayeeList(dashboard: InsightsDashboard) {
    val c = insightColors()
    if (dashboard.payees.isEmpty()) {
        Text(
            stringResource(R.string.insights_no_payees),
            style = MaterialTheme.typography.bodySmall,
            color = c.ink2
        )
        return
    }
    val largeText = LocalDensity.current.fontScale >= 1.5f
    val maxValue = dashboard.payees.first().kesCents.coerceAtLeast(1L)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        dashboard.payees.forEach { payee ->
            val targetFraction = (payee.kesCents.toFloat() / maxValue.toFloat()).coerceIn(0.01f, 1f)
            val fraction by animateFloatAsState(targetFraction, label = "payeeBar")
            val stats = "${formatKesNumber(payee.kesCents)} · ${payee.count}×"
            val badge: @Composable () -> Unit = {
                if (payee.months >= 3) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            stringResource(R.string.insights_every_month),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (largeText) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            payee.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.ink
                        )
                        Text(
                            stats,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = c.ink
                        )
                        badge()
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                payee.name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            badge()
                        }
                        Text(
                            stats,
                            modifier = Modifier.padding(start = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = c.ink
                        )
                    }
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(c.card2)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(c.accent)
                    )
                }
            }
        }
    }
}

@Composable
private fun ForeignPanel(dashboard: InsightsDashboard) {
    val c = insightColors()
    val largeText = LocalDensity.current.fontScale >= 1.5f
    InsightPanel(
        title = stringResource(R.string.insights_panel_foreign_title),
        caption = stringResource(R.string.insights_panel_foreign_caption)
    ) {
        if (dashboard.foreignTxns.isEmpty()) {
            Text(
                stringResource(R.string.insights_foreign_none),
                style = MaterialTheme.typography.bodySmall,
                color = c.ink2
            )
        } else {
            dashboard.months.forEach { month ->
                val foreign = (dashboard.stats[month]?.foreignSpend ?: emptyMap())
                    .filterValues { it != 0L }
                    .toSortedMap()
                val amount = if (foreign.isEmpty()) {
                    stringResource(R.string.insights_foreign_none_month)
                } else {
                    foreignLine(foreign)
                }
                if (largeText) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            monthShort(month),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.ink
                        )
                        if (foreign.isEmpty()) {
                            Text(
                                amount,
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.ink
                            )
                        } else {
                            foreign.forEach { (currency, cents) ->
                                Text(
                                    formatForeign(cents, currency),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.ink
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            monthShort(month),
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.ink
                        )
                        Text(
                            amount,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.ink,
                            textAlign = TextAlign.End,
                            maxLines = 2
                        )
                    }
                }
            }
            HorizontalDivider(color = c.line)
            dashboard.foreignTxns.forEach { transaction ->
                val label = "${formatLocalDate(transaction.local)}  ${transaction.name}"
                val amount = formatForeign(transaction.amountCents, transaction.currency)
                if (largeText) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.ink2
                        )
                        Text(
                            amount,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = c.ink
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            label,
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = c.ink2,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            amount,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = c.ink
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DataTables(dashboard: InsightsDashboard) {
    val c = insightColors()
    var open by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().clickable { open = !open },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = c.card),
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (open) {
                        stringResource(R.string.insights_data_tables_close)
                    } else {
                        stringResource(R.string.insights_data_tables_open)
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = c.ink
                )
                Text(
                    if (open) "▴" else "▾",
                    style = MaterialTheme.typography.titleMedium,
                    color = c.ink2
                )
            }
            AnimatedVisibility(visible = open) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TableRow(
                        listOf(
                            stringResource(R.string.insights_table_month),
                            stringResource(R.string.insights_table_spent),
                            stringResource(R.string.insights_table_payments),
                            stringResource(R.string.insights_table_fuliza),
                            stringResource(R.string.insights_table_draws),
                            stringResource(R.string.insights_table_fees),
                            stringResource(R.string.insights_table_foreign)
                        ),
                        bold = true
                    )
                    dashboard.months.forEach { month ->
                        val stats = dashboard.stats[month] ?: return@forEach
                        TableRow(
                            listOf(
                                monthShort(month),
                                formatKesNumber(stats.kesSpend),
                                stats.payments.toString(),
                                formatKesNumber(stats.fulizaKes),
                                stats.fulizaCount.toString(),
                                formatKesNumber(stats.txFeesKes + stats.fulizaFeeKes),
                                foreignLine(stats.foreignSpend).ifEmpty { "-" }
                            )
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    TableRow(
                        listOf(stringResource(R.string.insights_table_category)) +
                            dashboard.months.map { monthShort(it) },
                        bold = true
                    )
                    dashboard.categoryTotals.entries
                        .sortedByDescending { entry ->
                            entry.value.values.sumOf { month ->
                                month[HOME_CURRENCY] ?: 0L
                            }
                        }
                        .forEach { (categoryId, byMonth) ->
                            TableRow(
                                listOf(dashboard.categoryName(categoryId, isSwahili())) +
                                    dashboard.months.map { month ->
                                        formatKesNumber(byMonth[month]?.get(HOME_CURRENCY) ?: 0L)
                                    }
                            )
                        }
                }
            }
        }
    }
}

@Composable
private fun TableRow(cells: List<String>, bold: Boolean = false) {
    val c = insightColors()
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
    val largeText = scale >= 1.5f
    val firstWidth = (if (largeText) 118.dp else 160.dp) * scale
    val cellWidth = (if (largeText) 88.dp else 98.dp) * scale
    Row {
        cells.forEachIndexed { index, value ->
            Text(
                value,
                modifier = Modifier
                    .width(if (index == 0) firstWidth else cellWidth)
                    .padding(end = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
                color = if (bold) c.ink2 else c.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Notes(dashboard: InsightsDashboard) {
    val c = insightColors()
    InsightPanel(title = stringResource(R.string.insights_notes_title)) {
        Text(
            stringResource(
                R.string.insights_notes_built,
                formatCount(dashboard.rawRows),
                dashboard.removedFuliza,
                dashboard.removedTopups,
                dashboard.removedIgnored
            ),
            style = MaterialTheme.typography.bodySmall,
            color = c.ink2
        )
        Text(
            stringResource(R.string.insights_notes_currency),
            style = MaterialTheme.typography.bodySmall,
            color = c.ink2
        )
        Text(
            stringResource(R.string.insights_notes_income),
            style = MaterialTheme.typography.bodySmall,
            color = c.ink2
        )
    }
}

@Composable
private fun heatSummary(dashboard: InsightsDashboard, filter: YearMonth?): String {
    val months = if (filter == null) dashboard.months else listOf(filter)
    val hours = IntArray(24)
    months.forEach { month ->
        dashboard.heat[month]?.forEach { row ->
            row.forEachIndexed { hour, cell ->
                hours[hour] += cell.count
            }
        }
    }
    val total = hours.sum().coerceAtLeast(1)
    val top = hours.withIndex()
        .sortedByDescending { it.value }
        .take(3)
        .sortedBy { it.index }
    val labels = top.joinToString(", ") { formatHour(it.index) }
    val percentage = (top.sumOf { it.value } * 100.0 / total).roundToInt()
    return stringResource(R.string.insights_panel_heat_caption, labels, percentage)
}

@Composable
private fun HeatmapChart(dashboard: InsightsDashboard, filter: YearMonth?) {
    val resources = LocalResources.current
    val locale = LocalConfiguration.current.locales[0]
    val c = insightColors()
    val context = LocalContext.current
    val measurer = rememberTextMeasurer()
    var caption by remember { mutableStateOf("") }
    val months = if (filter == null) dashboard.months else listOf(filter)
    val grid = Array(7) { Array(24) { HeatCell() } }
    months.forEach { month ->
        val monthGrid = dashboard.heat[month] ?: return@forEach
        for (day in 0..6) {
            for (hour in 0..23) {
                val cell = monthGrid[day][hour]
                val combined = grid[day][hour]
                grid[day][hour] = HeatCell(
                    count = combined.count + cell.count,
                    kesCents = combined.kesCents + cell.kesCents,
                    foreignCount = combined.foreignCount + cell.foreignCount
                )
            }
        }
    }
    val maxCount = max(1, grid.maxOf { row -> row.maxOf { it.count } })
    val dayNames = (1..7).map {
        java.time.DayOfWeek.of(it).getDisplayName(JavaTextStyle.SHORT, locale)
    }
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
    val chartScale = fontScale.coerceAtMost(CHART_MAX_SCALE)
    fun chartSp(base: Float): Float = base * chartScale / fontScale
    val density = LocalDensity.current
    val dayStyle = TextStyle(fontSize = chartSp(9.5f).sp)
    val dayLabelWidth = dayNames.maxOf { day ->
        measurer.measure(day, dayStyle, maxLines = 1, softWrap = false).size.width
    }
    val leftPx = dayLabelWidth + with(density) { (8.dp * chartScale).toPx() }
    val topDp = 20.dp * chartScale
    val cellDp = 23.dp * chartScale
    val bottomDp = 6.dp * chartScale
    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(topDp + cellDp * 7f + bottomDp)
            .pointerInput(dashboard, filter, leftPx, topDp, cellDp) {
                detectTapGestures { offset ->
                    val cellWidth = (size.width - leftPx) / 24f
                    val cellHeight = cellDp.toPx()
                    val top = topDp.toPx()
                    val hour = ((offset.x - leftPx) / cellWidth).toInt().coerceIn(0, 23)
                    val day = ((offset.y - top) / cellHeight).toInt().coerceIn(0, 6)
                    val cell = grid[day][hour]
                    val base = resources.getString(
                        R.string.insights_chart_heat_detail,
                        dayNames[day],
                        formatHour(hour),
                        cell.count,
                        formatKesNumber(cell.kesCents)
                    )
                    caption = if (cell.foreignCount > 0) {
                        base + " " + resources.getString(R.string.insights_chart_heat_foreign, cell.foreignCount)
                    } else {
                        base
                    }
                }
            }
    ) {
        val cellWidth = (size.width - leftPx) / 24f
        val cellHeight = cellDp.toPx()
        val top = topDp.toPx()
        for (hour in 0 until 24 step 3) {
            drawChartLabel(
                measurer,
                "%02d".format(Locale.US, hour),
                leftPx + hour * cellWidth + cellWidth / 2f,
                top / 2f,
                c.ink2,
                size = chartSp(9.5f),
                center = true
            )
        }
        for (day in 0..6) {
            drawChartLabel(
                measurer,
                dayNames[day],
                0f,
                top + day * cellHeight + cellHeight / 2f,
                c.ink2,
                size = chartSp(9.5f)
            )
            for (hour in 0..23) {
                val cell = grid[day][hour]
                val color = if (cell.count == 0) {
                    c.heat0
                } else {
                    c.accent.copy(alpha = 0.18f + 0.82f * cell.count / maxCount)
                }
                val gap = 1.dp.toPx()
                drawRoundRect(
                    color = color,
                    topLeft = Offset(leftPx + hour * cellWidth + gap, top + day * cellHeight + gap),
                    size = Size(cellWidth - gap * 2, cellHeight - gap * 2),
                    cornerRadius = CornerRadius((3.dp * chartScale).toPx())
                )
            }
        }
    }
    ChartCaption(caption)
}

@Composable
private fun InsightsEmptyState() {
    val c = insightColors()
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = c.card),
        border = BorderStroke(1.dp, c.line)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Canvas(Modifier.size(84.dp)) {
                val barWidth = size.width / 7f
                val heights = listOf(0.35f, 0.55f, 0.42f, 0.78f, 0.62f)
                heights.forEachIndexed { index, height ->
                    drawRoundRect(
                        color = c.accent.copy(alpha = if (index == 3) 1f else 0.45f),
                        topLeft = Offset(barWidth * (index * 1.2f + 1f), size.height * (1f - height)),
                        size = Size(barWidth * 0.72f, size.height * height),
                        cornerRadius = CornerRadius(4.dp.toPx())
                    )
                }
            }
            Text(
                stringResource(R.string.insights_empty_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = c.ink
            )
            Text(
                stringResource(R.string.insights_empty_message),
                style = MaterialTheme.typography.bodyMedium,
                color = c.ink2,
                textAlign = TextAlign.Center
            )
        }
    }
}
