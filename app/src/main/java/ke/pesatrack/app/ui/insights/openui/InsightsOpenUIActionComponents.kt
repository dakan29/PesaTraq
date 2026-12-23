package ke.pesatrack.app.ui.insights.openui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.openui.annotations.OpenUIComponent
import com.openui.compose.LocalOpenUIIsStreaming
import com.openui.compose.OpenUIActionPlan
import com.openui.compose.OpenUIChildren
import ke.pesatrack.app.R
import ke.pesatrack.app.ui.formatKes

/** A titled group of components laid out without an extra card around them. */
@OpenUIComponent
@Composable
fun InsightSection(
    title: String,
    children: OpenUIChildren,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        children.forEach { child -> child.Content() }
    }
}

/** A category total with share, trend and an optional tap action to open its transactions. */
@OpenUIComponent
@Composable
fun InsightCategory(
    name: String,
    totalCents: Long,
    percent: Int,
    modifier: Modifier = Modifier,
    trendPercent: Int = 0,
    colorHex: String? = null,
    onOpen: OpenUIActionPlan? = null,
) {
    val action = onOpen
    val cardModifier = if (action != null) {
        modifier.clickable { action.invoke() }
    } else {
        modifier
    }
    InsightCard(modifier = cardModifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .background(insightCategoryColor(colorHex), CircleShape),
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = formatKes(totalCents),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
        if (trendPercent != 0) {
            val up = trendPercent > 0
            val trendText = stringResource(
                if (up) R.string.insights_brief_trend_up else R.string.insights_brief_trend_down,
                kotlin.math.abs(trendPercent),
            )
            Text(
                text = trendText,
                style = MaterialTheme.typography.labelSmall,
                color = if (up) MaterialTheme.colorScheme.error else insightPositiveColor(),
            )
        }
    }
}

/** A full-width button that runs its action plan when pressed. */
@OpenUIComponent
@Composable
fun InsightAction(
    label: String,
    modifier: Modifier = Modifier,
    onPress: OpenUIActionPlan? = null,
) {
    val action = onPress
    val streaming = LocalOpenUIIsStreaming.current
    Button(
        onClick = { action?.invoke() },
        enabled = action != null && !streaming,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
    ) {
        Text(text = label)
    }
}

/** Parses a "#RRGGBB" or "#AARRGGBB" category colour without Android framework calls. */
internal fun insightCategoryColor(hex: String?): Color {
    val cleaned = hex.orEmpty().removePrefix("#")
    return runCatching {
        when (cleaned.length) {
            6 -> Color(0xFF000000L or cleaned.toLong(16))
            8 -> Color(cleaned.toLong(16))
            else -> Color(0xFF90A4AE)
        }
    }.getOrElse { Color(0xFF90A4AE) }
}
