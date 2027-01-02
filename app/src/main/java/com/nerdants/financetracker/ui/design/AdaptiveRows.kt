// app/src/main/java/com/nerdants/financetracker/ui/design/AdaptiveRows.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Figures with their labels. They share one line while they fit with a clear gap. With large text, long amounts or a narrow
 * phone they fall into fewer, equally wide columns, so two numbers never touch and no label is squeezed.
 * [columns] asks for a grid from the start; fewer are used when they don't fit.
 */
@Composable
fun AmountRow(modifier: Modifier = Modifier, columns: Int? = null, gap: Dp = 16.dp, content: @Composable () -> Unit) =
    Layout(content, modifier) { measurables, constraints ->
        val width = constraints.maxWidth
        val space = gap.roundToPx()
        val natural = measurables.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        if (measurables.isEmpty()) return@Layout layout(width, 0) {}
        if (columns == null && natural.sum() + space * (natural.size - 1) <= width) {
            val items = measurables.map { it.measure(Constraints(maxWidth = width)) }
            val between = if (items.size > 1) (width - items.sumOf { it.width }) / (items.size - 1) else 0
            return@Layout layout(width, items.maxOf { it.height }) {
                var x = 0
                items.forEach { it.placeRelative(x, 0); x += it.width + between }
            }
        }
        val widest = natural.max()
        var n = (columns ?: (measurables.size - 1)).coerceIn(1, measurables.size)
        while (n > 2 && widest * n + space * (n - 1) > width) n--
        // Two columns may wrap their labels, but never split a word or an amount.
        if (n == 2 && measurables.any { it.minIntrinsicWidth(Constraints.Infinity) > (width - space) / 2 }) n = 1
        val cell = (width - space * (n - 1)) / n
        val rows = measurables.map { it.measure(Constraints(maxWidth = cell)) }.chunked(n)
        val line = 8.dp.roundToPx()
        layout(width, rows.sumOf { r -> r.maxOf { it.height } } + line * (rows.size - 1)) {
            var y = 0
            rows.forEach { r ->
                val h = r.maxOf { it.height }
                r.forEachIndexed { i, p -> p.placeRelative(i * (cell + space), y + h - p.height) }      // the amounts line up
                y += h + line
            }
        }
    }

/** [side] (an amount, a status) stands at the end of the line, or below [main] when a word of [main] would have to be split. */
@Composable
fun SideOrBelow(modifier: Modifier = Modifier, gap: Dp = 12.dp, side: @Composable () -> Unit, main: @Composable () -> Unit) =
    Layout(listOf(main, side), modifier) { (mains, sides), constraints ->
        val width = constraints.maxWidth
        val space = gap.roundToPx()
        val end = sides.single().measure(Constraints(maxWidth = width))
        val rest = width - end.width - space
        val beside = rest > 0 && mains.single().minIntrinsicWidth(Constraints.Infinity) <= rest
        val start = mains.single().measure(Constraints.fixedWidth(if (beside) rest else width))
        if (beside) {
            val h = maxOf(start.height, end.height)
            layout(width, h) { start.placeRelative(0, (h - start.height) / 2); end.placeRelative(width - end.width, (h - end.height) / 2) }
        } else {
            val line = 6.dp.roundToPx()
            layout(width, start.height + line + end.height) { start.placeRelative(0, 0); end.placeRelative(0, start.height + line) }
        }
    }

/** True from the moment the keyboard starts to open until it is closed. */
@Composable
fun isTyping(): Boolean {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val open by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    return open
}
