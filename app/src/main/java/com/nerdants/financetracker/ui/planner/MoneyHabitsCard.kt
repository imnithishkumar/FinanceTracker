// app/src/main/java/com/nerdants/financetracker/ui/planner/MoneyHabitsCard.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.domain.finance.MoneyHabits
import com.nerdants.financetracker.ui.design.*
import com.nerdants.financetracker.ui.main.MainViewModel
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

/**
 * Two money habits shown above the Habits list:
 *  - logging streak: days you recorded something (or confirmed "no spend")
 *  - no-spend days: days you confirmed you spent nothing
 * Entries added by recurring rules or CSV import do not count, only what you type yourself.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoneyHabitsCard(vm: MainViewModel, planner: PlannerViewModel) {
    val rows by vm.rows.collectAsStateWithLifecycle()
    val marks by planner.noSpendDays.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(true) }
    val today = LocalDate.now()
    val stats = remember(rows, marks, today) { MoneyHabits.stats(rows, marks, today) }
    val c = AppDesign.colors
    val markedToday = today in marks
    val spentToday = remember(rows, today) { rows.any { it.isExpense && !it.automatic && it.date == today } }

    AppCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MoneyHabitsHeading("Logging ${stats.loggingCurrent}d · No-spend ${stats.noSpendCurrent}d  " + if (expanded) "▲" else "▼") { expanded = !expanded }
            if (expanded) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StreakBox("Logging streak", stats.loggingCurrent, stats.loggingLongest)
                    StreakBox("No-spend streak", stats.noSpendCurrent, stats.noSpendLongest)
                    Column {
                        Text("No-spend this month", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${stats.noSpendThisMonth} days", fontWeight = FontWeight.Bold)
                    }
                }
                val description = "Last ${stats.recent.size} days. " + stats.recent.joinToString(", ") {
                    "${it.date.dayOfMonth} ${it.date.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}: " +
                        if (it.noSpend) "no-spend day" else if (it.logged) "logged" else "nothing logged"
                }
                Row(Modifier.fillMaxWidth().semantics { contentDescription = description }, horizontalArrangement = Arrangement.SpaceBetween) {
                    stats.recent.forEach { d ->
                        DayDot(if (d.noSpend) DayKind.NO_SPEND else if (d.logged) DayKind.LOGGED else DayKind.NOTHING, 16.dp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Legend(DayKind.NO_SPEND, "No-spend"); Legend(DayKind.LOGGED, "Logged"); Legend(DayKind.NOTHING, "Nothing")
                }
                if (markedToday && !stats.noSpendToday)
                    Text("You added an expense today, so today no longer counts as a no-spend day.", style = MaterialTheme.typography.bodySmall)
                if (!spentToday) AppButton(
                    onClick = { planner.setNoSpend(today, !markedToday) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (markedToday) "Undo \"no spend today\"" else "I spent nothing today") }
            }
        }
    }
}

/** The summary moves below the title when both do not fit on one line. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MoneyHabitsHeading(summary: String, onClick: () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().clickable(onClick = onClick), horizontalArrangement = Arrangement.SpaceBetween) {
        Text("Money habits", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(summary, style = MaterialTheme.typography.labelMedium)
    }
}

private enum class DayKind { NO_SPEND, LOGGED, NOTHING }

/** Told apart by shape, not only by colour: a tick, a filled dot, an empty ring. */
@Composable
private fun DayDot(kind: DayKind, size: Dp) {
    val c = AppDesign.colors
    Canvas(Modifier.size(size)) {
        when (kind) {
            DayKind.NO_SPEND -> {
                drawCircle(c.income)
                val w = this.size.width
                val tick = Path().apply { moveTo(w * 0.28f, w * 0.52f); lineTo(w * 0.44f, w * 0.68f); lineTo(w * 0.74f, w * 0.34f) }
                drawPath(tick, c.card, style = Stroke(w * 0.13f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            DayKind.LOGGED -> drawCircle(c.buttonFill, radius = this.size.width * 0.32f)
            DayKind.NOTHING -> drawCircle(c.outline, radius = this.size.width / 2 - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
        }
    }
}

@Composable
private fun StreakBox(label: String, current: Int, best: Int) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("$current day${if (current == 1) "" else "s"}", fontWeight = FontWeight.Bold)
        Text("best $best", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Legend(kind: DayKind, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        DayDot(kind, 14.dp)
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}
