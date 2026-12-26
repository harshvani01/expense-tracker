package com.harshvani.expensetracker.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.harshvani.expensetracker.data.Category
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private val COLORS = mapOf(
    Category.FOOD to Color(0xFFE06A1B),
    Category.GROCERIES to Color(0xFF3F9A4B),
    Category.SHOPPING to Color(0xFFD4478F),
    Category.ENTERTAINMENT to Color(0xFF8A5BD6),
    Category.TRANSPORT to Color(0xFFB58A00),
    Category.TRAVEL to Color(0xFF1A95A8),
    Category.BILLS to Color(0xFF3C74D9),
    Category.HEALTH to Color(0xFFD8433F),
    Category.CASH to Color(0xFF8C6A5A),
    Category.TRANSFERS to Color(0xFF7C8794),
    Category.MISC to Color(0xFF7C8794),
)

/** For the categories that the user made, in the order they were made. */
private val OWN_COLORS = listOf(
    Color(0xFF2FA58A), Color(0xFFB04CC4), Color(0xFF7E9A1C), Color(0xFFE0786A), Color(0xFF5563C7), Color(0xFF3FA2DB), Color(0xFFC9568A), Color(0xFF6E7B3A),
)

/** Readable on light and dark backgrounds, so both themes use the same ones. [all] are the categories to tell it apart from. */
fun Category.color(all: List<Category>): Color =
    COLORS[this] ?: OWN_COLORS[all.filter { it.isOwn }.indexOf(this).mod(OWN_COLORS.size)]
/** Part of a circle, in degrees clockwise from the top. */
data class Slice(val start: Float, val sweep: Float) {
    val middle get() = start + sweep / 2

    /** Whether it has no room for an emoji. */
    val isNarrow get() = sweep < 26
}

/**
 * Divides a circle between values that go from high to low.
 *
 * The narrow slices are the last ones. The circle is turned so that they are on the right, next to their emojis.
 */
fun slicesOf(values: List<Long>): List<Slice> {
    val total = values.sum().toFloat()
    val slices = values.runningFold(0L, Long::plus).zip(values) { before, value -> Slice(before * 360 / total, value * 360 / total) }
    val narrow = slices.filter { it.isNarrow }.map { it.sweep }.sum()
    val turn = if (narrow == 0f) 0f else 90 + narrow / 2
    return slices.map { it.copy(start = it.start + turn) }
}

/** The index of the slice at a point relative to the centre, or null if the point is outside the circle. */
fun List<Slice>.indexAt(point: Offset, radius: Float): Int? {
    if (point.getDistance() > radius) return null
    val fromTop = Math.toDegrees(atan2(point.x, -point.y).toDouble()).toFloat()
    val first = first().start
    val fromFirst = (fromTop - first).mod(360f)
    return indexOfLast { fromFirst >= it.start - first }
}

/** Moves positions that are too close at least [gap] apart, equally in both directions. */
fun spread(positions: List<Float>, gap: Float): List<Float> {
    val down = positions.runningReduce { previous, position -> max(position, previous + gap) }
    val up = positions.reversed().runningReduce { next, position -> min(position, next - gap) }.reversed()
    return down.zip(up) { a, b -> (a + b) / 2 }
}

private val RADIUS = 104.dp

private fun pointAt(degrees: Float, distance: Float): Offset {
    val angle = Math.toRadians(degrees.toDouble())
    return Offset(sin(angle).toFloat(), -cos(angle).toFloat()) * distance
}

/** Where the emojis of the narrow slices go, relative to the centre: in a column to the right of the circle. */
private fun Density.emojisBeside(slices: List<Slice>): Map<Int, Offset> {
    val narrow = slices.indices.filter { slices[it].isNarrow }
    if (narrow.isEmpty()) return emptyMap()
    val heights = spread(narrow.map { pointAt(slices[it].middle, RADIUS.toPx()).y }, gap = 24.dp.toPx())
    return narrow.zip(heights) { index, y -> index to Offset((RADIUS + 42.dp).toPx(), y) }.toMap()
}

/** The categories as slices of a circle. [totals] go from high to low. Tapping a slice or its emoji calls [onPick]. */
@Composable
fun PieChart(totals: List<CategoryTotal>, colorOf: (Category) -> Color, onPick: (Category) -> Unit, modifier: Modifier = Modifier) {
    val slices = remember(totals) { slicesOf(totals.map { it.amountPaise }) }
    val pick by rememberUpdatedState(onPick)
    val gapColor = MaterialTheme.colorScheme.surface
    val measurer = rememberTextMeasurer()
    // In dp, because the circle doesn't grow with the text size either.
    val insideStyle = TextStyle(fontSize = with(LocalDensity.current) { 22.dp.toSp() })
    val besideStyle = TextStyle(fontSize = with(LocalDensity.current) { 18.dp.toSp() })

    Canvas(
        modifier.fillMaxWidth().height(248.dp)
            // The rows below the chart say the same in words.
            .clearAndSetSemantics {}
            .pointerInput(totals) {
                detectTapGestures { tap ->
                    val point = tap - size.toSize().center
                    val emoji = emojisBeside(slices).entries.find { (_, position) ->
                        abs(point.x - position.x) < 24.dp.toPx() && abs(point.y - position.y) < 12.dp.toPx()
                    }
                    (emoji?.key ?: slices.indexAt(point, RADIUS.toPx()))?.let { pick(totals[it].category) }
                }
            },
    ) {
        val radius = RADIUS.toPx()
        fun drawEmoji(index: Int, position: Offset, style: TextStyle) {
            val emoji = measurer.measure(totals[index].category.emoji, style)
            drawText(emoji, topLeft = position - emoji.size.toSize().center)
        }

        slices.forEachIndexed { index, slice ->
            drawArc(
                color = colorOf(totals[index].category),
                // Android counts from the right instead of the top.
                startAngle = slice.start - 90,
                sweepAngle = slice.sweep,
                useCenter = true,
                topLeft = center - Offset(radius, radius),
                size = Size(radius * 2, radius * 2),
            )
        }
        if (slices.size > 1) {
            slices.forEach {
                // Thinner next to narrow slices, which would disappear under it.
                val width = if (it.isNarrow) 1.dp else 2.dp
                drawLine(gapColor, center, center + pointAt(it.start, radius), width.toPx())
            }
        }
        slices.forEachIndexed { index, slice ->
            if (!slice.isNarrow) {
                val distance = if (slices.size == 1) 0f else radius * 0.68f
                drawEmoji(index, center + pointAt(slice.middle, distance), insideStyle)
            }
        }
        emojisBeside(slices).forEach { (index, position) ->
            val emoji = center + position
            val line = listOf(
                center + pointAt(slices[index].middle, radius),
                center + pointAt(slices[index].middle, radius + 6.dp.toPx()),
                emoji - Offset(18.dp.toPx(), 0f),
                emoji - Offset(13.dp.toPx(), 0f),
            )
            drawPoints(line, PointMode.Polygon, colorOf(totals[index].category), 1.5.dp.toPx(), StrokeCap.Round)
            drawEmoji(index, emoji, besideStyle)
        }
    }
}
