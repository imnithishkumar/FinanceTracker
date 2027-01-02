// app/src/main/java/com/nerdants/financetracker/ui/habits/HabitCharts.kt   (NEW)
package com.nerdants.financetracker.ui.habits

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.domain.habits.DayCell
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ProgressRing(
    progress: Float,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
    val color = MaterialTheme.colorScheme.primary
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val stroke = 10.dp.toPx()
            val d = size.minDimension - stroke
            val topLeft = Offset((size.width - d) / 2f, (size.height - d) / 2f)
            drawArc(track, 0f, 360f, false, topLeft, Size(d, d), style = Stroke(stroke))
            drawArc(
                color, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft, Size(d, d),
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
        content()
    }
}

private fun weekdayShort(d: LocalDate) = d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())

/** Seven bars, one per day: share of the expected habits that were done. Tap a bar to pick that day. */
@Composable
fun WeekChart(cells: List<DayCell>, selected: LocalDate, onSelect: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val bar = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
    val description = cells.joinToString(". ") { "${weekdayShort(it.date)} ${it.done} of ${it.due}" }
    Row(
        modifier.fillMaxWidth().semantics { contentDescription = "Habits done in the last 7 days. $description" },
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        cells.forEach { cell ->
            Column(
                Modifier.weight(1f).clickable { onSelect(cell.date) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(Modifier.fillMaxWidth().height(96.dp)) {
                    val corner = CornerRadius(6.dp.toPx())
                    drawRoundRect(track, Offset.Zero, size, corner)
                    val h = size.height * cell.ratio
                    if (h > 0f) drawRoundRect(bar, Offset(0f, size.height - h), Size(size.width, h), corner)
                }
                Text(
                    weekdayShort(cell.date).take(1),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (cell.date == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

/** Calendar grid for one month. Shade shows the share done; colors always come with a number and a text legend. */
@Composable
fun MonthHeatmap(cells: List<DayCell>, monthStart: LocalDate, onSelect: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val cs = MaterialTheme.colorScheme
    val lead = monthStart.dayOfWeek.value - 1                       // blanks before day 1 (weeks start on Monday)
    val slots: List<DayCell?> = List(lead) { null } + cells
    val rows = slots.chunked(7)
    val summary = "Month overview. " + cells.filter { !it.isFuture && it.due > 0 }
        .joinToString(". ") { "${it.date.dayOfMonth}: ${it.done} of ${it.due}" }

    Column(modifier.fillMaxWidth().semantics { contentDescription = summary }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach {
                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = cs.onSurfaceVariant)
            }
        }
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                (row + List(7 - row.size) { null }).forEach { cell ->
                    if (cell == null) {
                        Box(Modifier.weight(1f).aspectRatio(1f))
                    } else {
                        val (fill, text) = when {
                            cell.isFuture || cell.due == 0 -> Color.Transparent to cs.onSurfaceVariant
                            cell.ratio >= 0.5f -> cs.primary to cs.onPrimary
                            cell.ratio > 0f -> cs.primaryContainer to cs.onPrimaryContainer
                            else -> cs.surfaceVariant to cs.onSurfaceVariant
                        }
                        Box(
                            Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(fill)
                                .then(if (cell.isFuture) Modifier else Modifier.clickable { onSelect(cell.date) }),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(cell.date.dayOfMonth.toString(), style = MaterialTheme.typography.labelSmall, color = text)
                        }
                    }
                }
            }
        }
        Text(
            "Dark: half or more done. Light: some done. Grey: none done. Empty: nothing expected.",
            style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
        )
    }
}
