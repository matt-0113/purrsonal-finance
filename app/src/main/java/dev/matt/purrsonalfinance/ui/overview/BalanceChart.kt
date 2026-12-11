package dev.matt.purrsonalfinance.ui.overview

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import dev.matt.purrsonalfinance.data.Money
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Currency
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Daily end-of-day balance from [from], one value per day. Days up to [today] are drawn with a
 * stronger wash than the projected days after it, as in the reference. Touch or drag to read a day.
 * Mark specs follow the dataviz skill: 2px line, ~10% area wash, 1px recessive gridlines.
 */
@Composable
fun BalanceChart(
    from: LocalDate,
    balances: List<Long>,
    today: LocalDate,
    currency: Currency,
    description: String,
    modifier: Modifier = Modifier,
) {
    val measurer = rememberTextMeasurer()
    val colors = MaterialTheme.colorScheme
    val axisStyle = MaterialTheme.typography.labelSmall.copy(color = colors.onSurfaceVariant)
    val tipStyle = MaterialTheme.typography.labelMedium.copy(color = colors.inverseOnSurface)
    val dayFormat = remember { DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()) }
    var selected by remember(balances) { mutableStateOf<Int?>(null) }
    val todayIndex = ChronoUnit.DAYS.between(from, today).toInt()

    // Whole-unit values for the axis; the tooltip shows full amounts.
    val digits = currency.defaultFractionDigits.coerceAtLeast(0)
    val unit = 10.0.pow(digits)
    val ticks = remember(balances) { niceTicks(balances.minOrNull() ?: 0L, balances.maxOrNull() ?: 0L, unit) }

    Canvas(
        modifier
            .fillMaxWidth()
            .height(248.dp)
            .semantics { contentDescription = description }
            .pointerInput(balances) {
                detectTapGestures { selected = indexAt(it.x, size.width.toFloat(), balances.size, leftInset(ticks, measurer, axisStyle, currency)) }
            }
            .pointerInput(balances) {
                detectDragGestures(
                    onDragEnd = { },
                    onDrag = { change, _ ->
                        selected = indexAt(change.position.x, size.width.toFloat(), balances.size, leftInset(ticks, measurer, axisStyle, currency))
                    },
                )
            },
    ) {
        if (balances.isEmpty()) return@Canvas
        val left = leftInset(ticks, measurer, axisStyle, currency)
        val bottom = size.height - 24.dp.toPx()
        // Room above the plot for the tooltip, so it never covers the line.
        val top = 36.dp.toPx()
        val width = size.width - left
        val yMin = ticks.first().toFloat()
        val yMax = ticks.last().toFloat()
        fun x(i: Int) = left + if (balances.size == 1) width / 2 else width * i / (balances.size - 1)
        fun y(v: Double) = bottom - ((v - yMin) / (yMax - yMin)).toFloat() * (bottom - top)
        fun yOf(i: Int) = y(balances[i] / unit)

        // Gridlines and y labels.
        ticks.forEach { t ->
            val ty = y(t)
            drawLine(colors.outlineVariant, Offset(left, ty), Offset(size.width, ty), strokeWidth = 1.dp.toPx())
            val label = measurer.measure(Money.formatWhole((t * unit).toLong(), currency), axisStyle)
            drawText(label, topLeft = Offset(left - label.size.width - 6.dp.toPx(), ty - label.size.height / 2))
        }

        // X labels: up to five evenly spaced days.
        val labelCount = minOf(5, balances.size)
        for (k in 0 until labelCount) {
            val i = if (labelCount == 1) 0 else k * (balances.size - 1) / (labelCount - 1)
            val label = measurer.measure(from.plusDays(i.toLong()).format(dayFormat), axisStyle)
            val lx = (x(i) - label.size.width / 2).coerceIn(left, size.width - label.size.width)
            drawText(label, topLeft = Offset(lx, bottom + 6.dp.toPx()))
        }

        // Area wash and line, split at today: past stronger, projected lighter.
        val split = todayIndex.coerceIn(-1, balances.lastIndex)
        fun area(range: IntRange, alpha: Float) {
            if (range.isEmpty()) return
            val path = Path().apply {
                moveTo(x(range.first), bottom)
                range.forEach { lineTo(x(it), yOf(it)) }
                lineTo(x(range.last), bottom)
                close()
            }
            drawPath(path, colors.primary.copy(alpha = alpha))
        }
        fun line(range: IntRange, alpha: Float) {
            if (range.isEmpty()) return
            val path = Path().apply {
                moveTo(x(range.first), yOf(range.first))
                range.drop(1).forEach { lineTo(x(it), yOf(it)) }
            }
            drawPath(
                path,
                colors.primary.copy(alpha = alpha),
                style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
        clipRect(left = left) {
            area(0..split, 0.18f)
            area(maxOf(split, 0)..balances.lastIndex, 0.08f)
            line(0..split, 1f)
            line(maxOf(split, 0)..balances.lastIndex, 0.55f)
        }
        if (balances.size == 1) drawCircle(colors.primary, 4.dp.toPx(), Offset(x(0), yOf(0)))

        // Crosshair and tooltip for the touched day.
        selected?.let { i ->
            val px = x(i)
            val py = yOf(i)
            drawLine(colors.onSurfaceVariant, Offset(px, top), Offset(px, bottom), strokeWidth = 1.dp.toPx())
            drawCircle(colors.surface, 6.dp.toPx(), Offset(px, py))
            drawCircle(colors.primary, 4.dp.toPx(), Offset(px, py))
            val text = measurer.measure(
                from.plusDays(i.toLong()).format(dayFormat) + "  " + Money.format(balances[i], currency),
                tipStyle,
            )
            val pad = 8.dp.toPx()
            val boxW = text.size.width + pad * 2
            val boxH = text.size.height + pad
            val bx = (px - boxW / 2).coerceIn(left, size.width - boxW)
            drawRoundRect(colors.inverseSurface, Offset(bx, 0f), Size(boxW, boxH), CornerRadius(6.dp.toPx()))
            drawText(text, topLeft = Offset(bx + pad, pad / 2))
        }
    }
}

private fun indexAt(px: Float, width: Float, count: Int, left: Float): Int? {
    if (count == 0) return null
    if (count == 1) return 0
    return (((px - left) / (width - left)) * (count - 1)).roundToInt().coerceIn(0, count - 1)
}

/** Room for the widest y label plus a gap. */
private fun leftInset(
    ticks: List<Double>,
    measurer: androidx.compose.ui.text.TextMeasurer,
    style: TextStyle,
    currency: Currency,
): Float {
    val unit = 10.0.pow(currency.defaultFractionDigits.coerceAtLeast(0))
    return ticks.maxOf { measurer.measure(Money.formatWhole((it * unit).toLong(), currency), style).size.width } + 30f
}

/** Three to five round tick values (in whole units) covering [minMinor]..[maxMinor]. */
internal fun niceTicks(minMinor: Long, maxMinor: Long, unit: Double): List<Double> {
    var lo = minMinor / unit
    var hi = maxMinor / unit
    if (hi - lo < 1e-9) {
        val pad = maxOf(abs(hi) * 0.1, 10.0)
        lo -= pad
        hi += pad
    }
    val raw = (hi - lo) / 4
    val magnitude = 10.0.pow(floor(log10(raw)))
    val step = listOf(1.0, 2.0, 2.5, 5.0, 10.0).map { it * magnitude }.first { it >= raw }
    val start = floor(lo / step) * step
    val end = ceil(hi / step) * step
    return generateSequence(start) { it + step }.takeWhile { it <= end + step / 2 }.toList()
}
