package ke.pesatrack.app.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** One drawn slice of the spending pie chart. [valueCents] is always in KES cents. */
internal data class SpendPieSlice(
    val label: String,
    val valueCents: Long,
    val color: Color
)

/**
 * Draws a filled pie chart with a small tap target per slice. Slices start at 12 o'clock
 * and run clockwise. The whole chart exposes one readable description for accessibility.
 */
@Composable
internal fun SpendPieCanvas(
    slices: List<SpendPieSlice>,
    selectedIndex: Int?,
    onSelect: ((Int) -> Unit)?,
    separatorColor: Color,
    description: String,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.valueCents.coerceAtLeast(0L) }
    if (total <= 0L) return

    val select = onSelect
    val tapModifier = if (select != null) {
        Modifier.pointerInput(slices, select) {
            detectTapGestures { offset ->
                val center = Offset(size.width / 2f, size.height / 2f)
                val radius = min(size.width, size.height) / 2f
                val dx = offset.x - center.x
                val dy = offset.y - center.y
                if (dx * dx + dy * dy > radius * radius) return@detectTapGestures
                val rawAngle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                val angle = ((rawAngle + 90f) + 360f) % 360f
                var accumulated = 0f
                slices.forEachIndexed { index, slice ->
                    val sweep =
                        slice.valueCents.coerceAtLeast(0L).toFloat() / total.toFloat() * 360f
                    if (sweep > 0f && angle >= accumulated && angle < accumulated + sweep) {
                        select(index)
                        return@detectTapGestures
                    }
                    accumulated += sweep
                }
            }
        }
    } else {
        Modifier
    }

    Canvas(
        modifier = modifier
            .semantics { contentDescription = description }
            .then(tapModifier)
    ) {
        val padding = 7.dp.toPx()
        val radius = min(size.width, size.height) / 2f - padding
        if (radius <= 0f) return@Canvas
        val center = Offset(size.width / 2f, size.height / 2f)
        var startAngle = -90f

        slices.forEachIndexed { index, slice ->
            val sweep = slice.valueCents.coerceAtLeast(0L).toFloat() / total.toFloat() * 360f
            if (sweep <= 0f) return@forEachIndexed
            val selected = selectedIndex == index
            val midRadians = Math.toRadians((startAngle + sweep / 2f).toDouble())
            val shiftPx = if (selected) 4.dp.toPx() else 0f
            val arcCenter = Offset(
                center.x + cos(midRadians).toFloat() * shiftPx,
                center.y + sin(midRadians).toFloat() * shiftPx
            )
            val topLeft = Offset(arcCenter.x - radius, arcCenter.y - radius)
            val diameter = Size(radius * 2f, radius * 2f)
            val alpha = if (selectedIndex == null || selected) 1f else 0.55f

            drawArc(
                color = slice.color.copy(alpha = alpha),
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = true,
                topLeft = topLeft,
                size = diameter
            )
            // A thin separator and an outline on the selected slice keep adjacent
            // colours readable in both light and dark themes.
            drawArc(
                color = separatorColor,
                startAngle = startAngle,
                sweepAngle = sweep,
                useCenter = true,
                topLeft = topLeft,
                size = diameter,
                style = Stroke(width = 1.5.dp.toPx())
            )
            if (selected) {
                drawArc(
                    color = slice.color,
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = true,
                    topLeft = topLeft,
                    size = diameter,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            startAngle += sweep
        }
    }
}
