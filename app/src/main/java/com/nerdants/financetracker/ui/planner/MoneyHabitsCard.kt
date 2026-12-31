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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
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
@Composable
fun MoneyHabitsCard(vm: MainViewModel, planner: PlannerViewModel) {
    val rows by vm.rows.collectAsStateWithLifecycle()
    val marks by planner.noSpendDays.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(true) }
    val today = LocalDate.now()
    val stats = remember(rows, marks, today) { MoneyHabits.stats(rows, marks, today) }
    val c = AppDesign.colors
    val markedToday = today in marks

    AppCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth().clickable { expanded = !expanded }, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Money habits", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Logging ${stats.loggingCurrent}d · No-spend ${stats.noSpendCurrent}d  " + if (expanded) "▲" else "▼",
                    style = MaterialTheme.typography.labelMedium
                )
            }
            if (expanded) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    StreakBox("Logging streak", stats.loggingCurrent, stats.loggingLongest)
                    StreakBox("No-spend streak", stats.noSpendCurrent, stats.noSpendLongest)
                    Column(horizontalAlignment = Alignment.End) {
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
                        val fill = when { d.noSpend -> c.income; d.logged -> c.buttonFill; else -> null }
                        Canvas(Modifier.size(16.dp)) {
                            if (fill != null) drawCircle(fill) else drawCircle(c.outline, style = Stroke(2.dp.toPx()))
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Legend(c.income, "No-spend"); Legend(c.buttonFill, "Logged")
                }
                if (markedToday && !stats.noSpendToday)
                    Text("You added an expense today, so today no longer counts as a no-spend day.", style = MaterialTheme.typography.bodySmall)
                AppButton(
                    onClick = { planner.setNoSpend(today, !markedToday) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (markedToday) "Undo \"no spend today\"" else "I spent nothing today") }
            }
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
private fun Legend(color: androidx.compose.ui.graphics.Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(Modifier.size(10.dp)) { drawCircle(color) }
        Text(text, style = MaterialTheme.typography.bodySmall)
    }
}
