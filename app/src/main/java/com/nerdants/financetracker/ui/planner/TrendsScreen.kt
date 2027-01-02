// app/src/main/java/com/nerdants/financetracker/ui/planner/TrendsScreen.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.domain.finance.CategoryPoint
import com.nerdants.financetracker.domain.finance.MonthTotal
import com.nerdants.financetracker.domain.finance.Trends
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.components.LARGE_TEXT
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.ui.main.MainViewModel
import com.nerdants.financetracker.util.Money
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Month-over-month income vs expense bars and a trend line for one category. Drawn with Canvas: no chart library. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrendsScreen(vm: MainViewModel) {
    val rows by vm.rows.collectAsStateWithLifecycle()
    var months by rememberSaveable { mutableIntStateOf(6) }
    var chosen by rememberSaveable { mutableStateOf<String?>(null) }
    val end = YearMonth.now()
    val totals = remember(rows, months) { Trends.monthlyTotals(rows, end, months) }
    val summary = remember(totals) { Trends.summary(totals) }
    val top = remember(rows, months) { Trends.topCategories(rows, end, months, 8) }
    val category = chosen?.takeIf { it in top } ?: top.firstOrNull()
    val line = remember(rows, months, category) { category?.let { Trends.categoryTrend(rows, it, end, months) }.orEmpty() }
    val c = AppDesign.colors

    LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(3, 6, 12).forEach { m ->
                    AppFilterChip(selected = months == m, onClick = { months = m }, label = { Text("$m months") })
                }
            }
        }
        if (totals.all { it.income == 0.0 && it.expense == 0.0 }) {
            item { EmptyState("Not enough data yet", "Add income and expenses and your monthly trends will appear here.") }
            return@LazyColumn
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Average per active month", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    AmountRow(Modifier.fillMaxWidth()) {
                        Column { Text("Income", style = MaterialTheme.typography.labelMedium); Text(Money.formatWhole(summary.avgIncome), color = c.income, fontWeight = FontWeight.Bold) }
                        Column { Text("Spending", style = MaterialTheme.typography.labelMedium); Text(Money.formatWhole(summary.avgExpense), color = c.expense, fontWeight = FontWeight.Bold) }
                        Column {
                            Text("This month vs last", style = MaterialTheme.typography.labelMedium)
                            val pct = summary.expenseChangePct
                            Text(
                                if (pct == null) "–" else (if (pct >= 0) "▲ " else "▼ ") + "${abs(pct).roundToInt()}% spending",
                                color = if (pct == null) MaterialTheme.colorScheme.onSurface else if (pct > 0) c.expense else c.income,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    summary.bestMonth?.let { Text("Best month: ${it.month.label()} (net ${Money.formatWhole(it.net)})", style = MaterialTheme.typography.bodySmall) }
                    summary.worstMonth?.takeIf { it != summary.bestMonth }?.let { Text("Toughest month: ${it.month.label()} (net ${Money.formatWhole(it.net)})", style = MaterialTheme.typography.bodySmall) }
                }
            }
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Income vs spending", style = MaterialTheme.typography.titleMedium)
                    MonthlyBars(totals, c.income, c.expense, MaterialTheme.colorScheme.outlineVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        LegendDot(c.income, "Income"); LegendDot(c.expense, "Spending")
                    }
                }
            }
        }
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Category trend", style = MaterialTheme.typography.titleMedium)
                    if (category == null) {
                        Text("No spending in this period.")
                    } else {
                        DropdownField("Category", category, top, { chosen = it })
                        CategoryLine(category, line, c.accentText, MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
        // The same numbers as text: readable by screen readers and easy to compare exactly.
        item { Text("Month by month", style = MaterialTheme.typography.titleMedium) }
        items(totals.reversed(), key = { it.month.toString() }) { m ->
            AppCard(Modifier.fillMaxWidth()) {
                if (LocalDensity.current.fontScale >= LARGE_TEXT) Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(m.month.label(long = true), fontWeight = FontWeight.SemiBold)
                    AmountRow(Modifier.fillMaxWidth()) {
                        Text("+" + Money.formatWhole(m.income), color = c.income)
                        Text("−" + Money.formatWhole(m.expense), color = c.expense)
                        Text(Money.formatWhole(m.net), color = if (m.net < 0) c.expense else MaterialTheme.colorScheme.onSurface)
                    }
                } else Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(m.month.label(long = true), Modifier.weight(1.2f), fontWeight = FontWeight.SemiBold)
                    Text("+" + Money.formatWhole(m.income), Modifier.weight(1f), color = c.income, textAlign = TextAlign.End, fontSize = 13.sp)
                    Text("−" + Money.formatWhole(m.expense), Modifier.weight(1f), color = c.expense, textAlign = TextAlign.End, fontSize = 13.sp)
                    Text(Money.formatWhole(m.net), Modifier.weight(1f), textAlign = TextAlign.End, fontSize = 13.sp,
                        color = if (m.net < 0) c.expense else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

private fun YearMonth.label(long: Boolean = false): String =
    if (long) format(DateTimeFormatter.ofPattern("MMM yyyy")) else month.getDisplayName(TextStyle.SHORT, Locale.getDefault())

/** A whole year of month names fits under a chart only as single letters when the text is large. */
@Composable
private fun axisLabel(m: YearMonth, count: Int): String =
    m.label().let { if (count > 6 && LocalDensity.current.fontScale > 1.15f) it.take(1) else it }

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(10.dp)) { drawRect(color) }
        Text(label, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun MonthlyBars(data: List<MonthTotal>, income: Color, expense: Color, grid: Color) {
    val max = (data.maxOfOrNull { maxOf(it.income, it.expense) } ?: 0.0).coerceAtLeast(1.0)
    val description = "Bar chart of income and spending per month. " +
        data.joinToString(". ") { "${it.month.label(true)}: income ${Money.formatWhole(it.income)}, spending ${Money.formatWhole(it.expense)}" }
    Column(Modifier.semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(160.dp)) {
            val slot = size.width / data.size
            val barW = (slot * 0.32f).coerceAtMost(28.dp.toPx())
            val h = size.height
            // baseline and a mid line
            drawLine(grid, Offset(0f, h), Offset(size.width, h), 2f)
            drawLine(grid, Offset(0f, h / 2), Offset(size.width, h / 2), 1f)
            data.forEachIndexed { i, m ->
                val cx = slot * i + slot / 2
                val ih = (m.income / max * (h - 4)).toFloat()
                val eh = (m.expense / max * (h - 4)).toFloat()
                drawRect(income, Offset(cx - barW - 2, h - ih), Size(barW, ih))
                drawRect(expense, Offset(cx + 2, h - eh), Size(barW, eh))
            }
        }
        Row(Modifier.fillMaxWidth()) {
            data.forEach { Text(axisLabel(it.month, data.size), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall) }
        }
        Text("Tallest bar: ${Money.formatWhole(max)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CategoryLine(category: String, points: List<CategoryPoint>, color: Color, grid: Color) {
    val max = (points.maxOfOrNull { it.amount } ?: 0.0).coerceAtLeast(1.0)
    val description = "Line chart of monthly spending on $category. " + points.joinToString(". ") { "${it.month.label(true)}: ${Money.formatWhole(it.amount)}" }
    Column(Modifier.semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val h = size.height - 8.dp.toPx()
            val top = 4.dp.toPx()
            val step = if (points.size > 1) size.width / points.size else 0f
            fun x(i: Int) = step * i + step / 2
            fun y(v: Double) = top + (h - (v / max * h)).toFloat()
            drawLine(grid, Offset(0f, top + h), Offset(size.width, top + h), 2f)
            val path = Path()
            points.forEachIndexed { i, p -> if (i == 0) path.moveTo(x(i), y(p.amount)) else path.lineTo(x(i), y(p.amount)) }
            drawPath(path, color, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
            points.forEachIndexed { i, p -> drawCircle(color, 5.dp.toPx(), Offset(x(i), y(p.amount))) }
        }
        Row(Modifier.fillMaxWidth()) {
            points.forEach { Text(axisLabel(it.month, points.size), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall) }
        }
        val last = points.lastOrNull()
        val prev = points.getOrNull(points.size - 2)
        Text(
            "This month ${Money.formatWhole(last?.amount ?: 0.0)}" + (prev?.let { " · last month ${Money.formatWhole(it.amount)}" } ?: "") +
                " · peak ${Money.formatWhole(max)}",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
