package ke.pesatrack.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import ke.pesatrack.app.R
import ke.pesatrack.app.data.db.AiInsightEntity
import ke.pesatrack.app.data.db.InsightKeywordRuleEntity
import ke.pesatrack.app.domain.insights.InsightsDashboard

private val keywordPalette = listOf(
    "#EF6C00", "#2E7D32", "#1565C0", "#6A1B9A", "#C62828", "#00838F", "#AD1457"
)

@Composable
internal fun NeedsWantsPanel(
    dashboard: InsightsDashboard,
    months: List<java.time.YearMonth>
) {
    val totals = remember(dashboard, months) { dashboard.needsWantsFor(months) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(R.string.insights_needs_wants_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                stringResource(R.string.insights_needs_wants_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!totals.hasData) {
                Text(
                    stringResource(R.string.insights_needs_wants_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val segments = listOf(
                    Triple(stringResource(R.string.insights_needs_wants_needs), totals.needsCents, Color(0xFF2E7D32)),
                    Triple(stringResource(R.string.insights_needs_wants_wants), totals.wantsCents, Color(0xFFEF6C00)),
                    Triple(stringResource(R.string.insights_needs_wants_savings), totals.savingsCents, Color(0xFF1565C0)),
                    Triple(stringResource(R.string.insights_needs_wants_other), totals.otherCents, Color(0xFF78909C))
                ).filter { it.second > 0L }
                val caption = stringResource(
                    R.string.insights_needs_wants_chart_caption,
                    formatKesNumber(totals.needsCents),
                    formatKesNumber(totals.wantsCents),
                    formatKesNumber(totals.savingsCents),
                    formatKesNumber(totals.otherCents)
                )
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(30.dp)
                        .semantics { contentDescription = caption }
                ) {
                    val radius = CornerRadius(size.height / 2f, size.height / 2f)
                    var x = 0f
                    segments.forEach { (_, cents, color) ->
                        val width = (size.width * totals.share(cents)).toFloat()
                        if (width > 0f) {
                            drawRoundRect(
                                color = color,
                                topLeft = Offset(x, 0f),
                                size = Size(width, size.height),
                                cornerRadius = radius
                            )
                            x += width
                        }
                    }
                }
                val large = LocalDensity.current.fontScale >= 1.5f
                segments.forEach { (label, cents, color) ->
                    if (large) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).let {
                                    it
                                })
                                Canvas(Modifier.size(10.dp)) {
                                    drawCircle(color = color)
                                }
                                Text(
                                    label,
                                    modifier = Modifier.padding(start = 6.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Text(
                                "${formatKes(cents)} · ${(totals.share(cents) * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Canvas(Modifier.size(10.dp)) { drawCircle(color = color) }
                                Text(
                                    label,
                                    modifier = Modifier.padding(start = 6.dp),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Text(
                                "${formatKes(cents)} · ${(totals.share(cents) * 100).toInt()}%",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun KeywordInsightsPanel(
    dashboard: InsightsDashboard,
    months: List<java.time.YearMonth>,
    rules: List<InsightKeywordRuleEntity>,
    onAddRule: (String, String, String) -> Unit,
    onDeleteRule: (InsightKeywordRuleEntity) -> Unit
) {
    var showDialog by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(R.string.insights_keywords_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                stringResource(R.string.insights_keywords_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (rules.isEmpty()) {
                Text(
                    stringResource(R.string.insights_keywords_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            rules.forEach { rule ->
                val stats = remember(dashboard, rule, months) {
                    dashboard.keywordStatsFor(rule.label, rule.keywords, rule.colorHex, months)
                }
                val color = categoryColor(rule.colorHex)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Canvas(Modifier.size(12.dp)) { drawCircle(color = color) }
                        Text(
                            rule.label,
                            modifier = Modifier.padding(start = 8.dp).weight(1f),
                            style = MaterialTheme.typography.titleSmall
                        )
                        if (!rule.builtIn) {
                            IconButton(onClick = { onDeleteRule(rule) }) {
                                Icon(
                                    painterResource(R.drawable.ic_delete),
                                    contentDescription = stringResource(R.string.remove)
                                )
                            }
                        }
                    }
                    Text(
                        stringResource(
                            R.string.insights_keyword_summary,
                            formatKes(stats.kesCents),
                            stats.count
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    if (stats.monthly.isNotEmpty()) {
                        val monthText = stats.monthly.entries.sortedBy { it.key }.joinToString(" · ") {
                            "${monthShortLabel(it.key)} ${formatKesNumber(it.value)}"
                        }
                        Text(
                            stringResource(R.string.insights_keyword_monthly, monthText),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        stringResource(R.string.insights_keyword_matches, rule.keywords),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            OutlinedButton(
                onClick = { showDialog = true },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.insights_keywords_add)) }
        }
    }
    if (showDialog) {
        AddKeywordRuleDialog(
            onDismiss = { showDialog = false },
            onSave = { label, keywords, color ->
                showDialog = false
                onAddRule(label, keywords, color)
            }
        )
    }
}

@Composable
private fun AddKeywordRuleDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var keywords by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(keywordPalette.first()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.insights_keywords_add)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.insights_keyword_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = keywords,
                    onValueChange = { keywords = it },
                    label = { Text(stringResource(R.string.insights_keyword_terms)) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    keywordPalette.forEach { hex ->
                        FilterChip(
                            selected = color == hex,
                            onClick = { color = hex },
                            label = { Text(hex) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(label.trim(), keywords.trim(), color) },
                enabled = label.isNotBlank() && keywords.isNotBlank()
            ) { Text(stringResource(R.string.save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
internal fun AiAgentPanel(
    aiInsights: List<AiInsightEntity>,
    awaitingReply: Boolean,
    onAsk: () -> Unit,
    onDeleteInsight: (AiInsightEntity) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            Modifier.fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                stringResource(R.string.insights_ai_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                stringResource(R.string.insights_ai_caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                stringResource(
                    if (awaitingReply) R.string.insights_ai_awaiting
                    else R.string.insights_ai_steps
                ),
                style = MaterialTheme.typography.bodySmall,
                color = if (awaitingReply) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onAsk,
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.insights_ai_ask)) }
            if (aiInsights.isNotEmpty()) {
                Text(
                    stringResource(R.string.insights_ai_saved_title),
                    style = MaterialTheme.typography.titleSmall
                )
                val formatter = remember { SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault()) }
                aiInsights.forEach { insight ->
                    Column(
                        Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                formatter.format(Date(insight.createdAt)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = { onDeleteInsight(insight) }) {
                                Icon(
                                    painterResource(R.drawable.ic_delete),
                                    contentDescription = stringResource(R.string.remove)
                                )
                            }
                        }
                        Text(
                            insight.response,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

private fun monthShortLabel(month: java.time.YearMonth): String =
    "${month.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())} ${month.year}"
