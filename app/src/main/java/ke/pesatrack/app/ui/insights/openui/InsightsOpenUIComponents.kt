package ke.pesatrack.app.ui.insights.openui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.openui.annotations.OpenUIComponent
import com.openui.compose.OpenUIChildren
import ke.pesatrack.app.R
import ke.pesatrack.app.ui.formatKes
import ke.pesatrack.app.ui.insights.SpendPieCanvas
import ke.pesatrack.app.ui.insights.SpendPieSlice

/** The root of the offline money brief. Its children stack as scrollable cards and sections. */
@OpenUIComponent
@Composable
fun InsightsBrief(
    title: String,
    subtitle: String,
    children: OpenUIChildren,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        children.forEach { child -> child.Content() }
    }
}

/** Shared card frame matching the Insights dashboard tiles. */
@Composable
internal fun InsightCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = scheme.surface),
        border = BorderStroke(1.dp, scheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            content()
        }
    }
}

/** A headline number with a short caption and a tone for its colour. */
@OpenUIComponent
@Composable
fun InsightSummary(
    title: String,
    value: String,
    modifier: Modifier = Modifier,
    caption: String = "",
    tone: InsightTone = InsightTone.neutral,
) {
    InsightCard(modifier = modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = insightToneColor(tone),
        )
        if (caption.isNotBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A grouped bar chart card. Series align with labels; values are in cents. */
@OpenUIComponent
@Composable
fun InsightChart(
    title: String,
    labels: List<String>,
    series: List<InsightSeries>,
    modifier: Modifier = Modifier,
    caption: String = "",
) {
    InsightCard(modifier = modifier, title = title) {
        if (labels.isEmpty() || series.isEmpty()) {
            Text(
                text = stringResource(R.string.insights_brief_no_data),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@InsightCard
        }
        val colors = listOf(
            insightPositiveColor(),
            MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.tertiary,
        )
        val description = labels.mapIndexed { index, label ->
            val parts = series.joinToString(", ") { item ->
                val value = item.values.getOrElse(index) { 0.0 }.toLong()
                "${item.name} ${formatKes(value)}"
            }
            "$label: $parts"
        }.joinToString("; ")
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
                .semantics { contentDescription = description },
        ) {
            val maxValue = series.flatMap { it.values }.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
            val slot = size.width / labels.size
            val groupWidth = slot * 0.6f
            val barWidth = groupWidth / series.size
            labels.indices.forEach { index ->
                val start = index * slot + (slot - groupWidth) / 2f
                series.forEachIndexed { seriesIndex, item ->
                    val value = item.values.getOrElse(index) { 0.0 }.coerceAtLeast(0.0)
                    val barHeight = (value / maxValue * size.height * 0.94).toFloat()
                    drawRect(
                        color = colors[seriesIndex % colors.size],
                        topLeft = Offset(
                            x = start + seriesIndex * barWidth + barWidth * 0.08f,
                            y = size.height - barHeight,
                        ),
                        size = Size(barWidth * 0.84f, barHeight),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            labels.forEach { label ->
                Text(
                    text = label.take(3),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            series.forEachIndexed { index, item ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(colors[index % colors.size], CircleShape),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(text = item.name, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (caption.isNotBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A top-spending pie chart card. Slices are ranked by KES cents and sum to total KES spend. */
@OpenUIComponent
@Composable
fun InsightPieChart(
    title: String,
    slices: List<InsightSlice>,
    modifier: Modifier = Modifier,
    caption: String = "",
) {
    InsightCard(modifier = modifier, title = title) {
        val total = slices.sumOf { it.valueCents.coerceAtLeast(0L) }
        if (slices.isEmpty() || total <= 0L) {
            Text(
                text = stringResource(R.string.insights_brief_no_data),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@InsightCard
        }
        val description = slices.joinToString("; ") { slice ->
            "${slice.name}: ${formatKes(slice.valueCents)} (${slice.percent}%)"
        }
        val visualSlices = slices.map { slice ->
            SpendPieSlice(
                label = slice.name,
                valueCents = slice.valueCents,
                color = insightCategoryColor(slice.colorHex),
            )
        }
        SpendPieCanvas(
            slices = visualSlices,
            selectedIndex = null,
            onSelect = null,
            separatorColor = MaterialTheme.colorScheme.surface,
            description = description,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            slices.forEachIndexed { index, slice ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(visualSlices[index].color, CircleShape),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = slice.name,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "${formatKes(slice.valueCents)} · ${slice.percent}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        if (caption.isNotBlank()) {
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** A card of label/value rows. */
@OpenUIComponent
@Composable
fun InsightFacts(
    title: String,
    rows: List<InsightFact>,
    modifier: Modifier = Modifier,
) {
    InsightCard(modifier = modifier, title = title) {
        if (rows.isEmpty()) {
            Text(
                text = stringResource(R.string.insights_brief_no_data),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            rows.forEach { row ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = row.label,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(0.45f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = row.value,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.weight(0.55f),
                    )
                }
            }
        }
    }
}

/** A short note or tip. Warning tones use the tertiary warning colour. */
@OpenUIComponent
@Composable
fun InsightNote(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    tone: InsightTone = InsightTone.neutral,
) {
    InsightCard(modifier = modifier, title = title.ifBlank { null }) {
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = if (tone == InsightTone.neutral) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                insightToneColor(tone)
            },
        )
    }
}

@Composable
internal fun insightPositiveColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color(0xFF0AAC23) else Color(0xFF008A17)
}

@Composable
internal fun insightWarningColor(): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    return if (dark) Color(0xFFD28E05) else Color(0xFFB97A00)
}

@Composable
internal fun insightToneColor(tone: InsightTone): Color = when (tone) {
    InsightTone.neutral -> MaterialTheme.colorScheme.onSurface
    InsightTone.positive -> insightPositiveColor()
    InsightTone.warning -> insightWarningColor()
    InsightTone.negative -> MaterialTheme.colorScheme.error
}
