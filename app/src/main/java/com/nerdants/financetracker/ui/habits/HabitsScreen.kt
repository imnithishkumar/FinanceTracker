// app/src/main/java/com/nerdants/financetracker/ui/habits/HabitsScreen.kt   (REPLACE the old Firestore HabitsScreen.kt)
package com.nerdants.financetracker.ui.habits

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nerdants.financetracker.domain.habits.DashboardData
import com.nerdants.financetracker.domain.habits.HabitDayStatus
import com.nerdants.financetracker.domain.model.FrequencyType
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.ui.design.AppButton
import com.nerdants.financetracker.ui.design.AppCard
import com.nerdants.financetracker.ui.design.AppFilterChip
import com.nerdants.financetracker.ui.design.screenPadding
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private sealed interface EditorTarget {
    data object New : EditorTarget
    data class Existing(val habit: Habit) : EditorTarget
}

/** [header] scrolls with the list, so it can never push the habits off the screen. */
@Composable
fun HabitsScreen(vm: HabitsViewModel, header: @Composable () -> Unit = {}) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    var editor by remember { mutableStateOf<EditorTarget?>(null) }

    // the app may have been in the background across midnight
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refreshToday() }

    when (val s = state) {
        HabitsUiState.Loading -> Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(screenPadding())) {
            header()
            Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        }
        is HabitsUiState.Error -> Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(screenPadding()), horizontalAlignment = Alignment.CenterHorizontally
        ) {
            header()
            Spacer(Modifier.height(24.dp))
            Text("Couldn't load your habits", style = MaterialTheme.typography.titleMedium)
            Text(s.message, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 8.dp))
            AppButton(onClick = vm::retry) { Text("Try again") }
        }
        is HabitsUiState.Content -> DashboardContent(
            data = s.data, vm = vm, header = header,
            onAdd = { editor = EditorTarget.New },
            onEdit = { editor = EditorTarget.Existing(it) }
        )
    }

    editor?.let { target ->
        HabitEditorDialog(
            initial = (target as? EditorTarget.Existing)?.habit,
            onDismiss = { editor = null },
            onSave = { draft, report -> vm.save(draft, report) },
            onDelete = { id -> vm.delete(id) }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DashboardContent(data: DashboardData, vm: HabitsViewModel, header: @Composable () -> Unit, onAdd: () -> Unit, onEdit: (Habit) -> Unit) {
    val cs = MaterialTheme.colorScheme
    var pickDate by remember { mutableStateOf(false) }
    val isToday = data.focusDate == data.today

    LazyColumn(contentPadding = screenPadding(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { header() }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(if (isToday) "Today" else "Earlier day", style = MaterialTheme.typography.titleLarge)
                    Text(
                        data.focusDate.format(DateTimeFormatter.ofPattern("EEEE, d MMM")),
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant
                    )
                }
                AppButton(onClick = onAdd) { Text("Add habit") }
            }
        }

        item {
            // Oldest day first, so open scrolled to the end where Today is.
            Row(Modifier.horizontalScroll(rememberScrollState(Int.MAX_VALUE)), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (6 downTo 0).map { data.today.minusDays(it.toLong()) }.forEach { day ->
                    AppFilterChip(
                        selected = day == data.focusDate,
                        onClick = { vm.selectDate(day) },
                        label = { Text(if (day == data.today) "Today" else day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + day.dayOfMonth) }
                    )
                }
                AppFilterChip(selected = false, onClick = { pickDate = true }, label = { Text("Pick date") })
            }
        }

        if (data.items.isEmpty()) {
            item {
                AppCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No habits yet", style = MaterialTheme.typography.titleMedium)
                        Text("Add one, such as \"Drink 2L water\" or \"Read 20 minutes\", and tick it off each day to build a streak.")
                        AppButton(onClick = onAdd) { Text("Create your first habit") }
                    }
                }
            }
            return@LazyColumn
        }

        // ---- progress
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    ProgressRing(data.progress, Modifier.size(96.dp)) {
                        Text("${(data.progress * 100).roundToInt()}%", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${data.doneOnDay} of ${data.dueOnDay} done", style = MaterialTheme.typography.titleMedium)
                        Text(
                            if (data.doneOnDay >= data.dueOnDay && data.dueOnDay > 0) "All done. Nice work!" else "Keep going",
                            color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium
                        )
                        Text("Best current streak: ${data.bestCurrentStreak}", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }

        // ---- the checklist
        item {
            AppCard(Modifier.fillMaxWidth()) {
                data.items.forEachIndexed { i, status ->
                    HabitRow(status, onToggle = { vm.toggle(status.habit.id, it) }, onEdit = { onEdit(status.habit) })
                    if (i < data.items.lastIndex) HorizontalDivider(color = cs.outlineVariant)
                }
            }
        }

        // ---- weekly chart
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Last 7 days", style = MaterialTheme.typography.titleMedium)
                    WeekChart(data.week, data.focusDate, vm::selectDate)
                    Text("Tap a bar to review or tick that day.", style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant)
                }
            }
        }

        // ---- monthly chart
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        IconButton(onClick = { vm.shiftMonth(-1) }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month") }
                        Text(data.monthStart.format(DateTimeFormatter.ofPattern("MMMM yyyy")), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                        IconButton(onClick = { vm.shiftMonth(1) }, enabled = data.monthStart.plusMonths(1).isBefore(data.today.plusDays(1))) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month")
                        }
                    }
                    MonthHeatmap(data.month, data.monthStart, vm::selectDate)
                }
            }
        }

        // ---- statistics
        item {
            AppCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Statistics", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("Current streak", data.bestCurrentStreak.toString(), Modifier.weight(1f))
                        StatTile("Longest streak", data.longestEver.toString(), Modifier.weight(1f))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatTile("30-day rate", "${(data.rate30 * 100).roundToInt()}%", Modifier.weight(1f))
                        StatTile("Total ticks", data.totalCompletions.toString(), Modifier.weight(1f))
                    }
                }
            }
        }
    }

    if (pickDate) {
        val zone = ZoneOffset.UTC
        val todayMillis = data.today.atStartOfDay(zone).toInstant().toEpochMilli()
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = data.focusDate.atStartOfDay(zone).toInstant().toEpochMilli(),
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis       // no future days
            }
        )
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { vm.selectDate(Instant.ofEpochMilli(it).atZone(zone).toLocalDate()) }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } }
        ) { DatePicker(state = picker) }
    }
}

@Composable
private fun StatTile(label: String, value: String, modifier: Modifier) {
    Column(
        modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp))
            .background(com.nerdants.financetracker.ui.design.AppDesign.colors.inputFill).padding(12.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun HabitRow(status: HabitDayStatus, onToggle: (Boolean) -> Unit, onEdit: () -> Unit) {
    val habit = status.habit
    val weekly = habit.schedule.type == FrequencyType.WEEKLY
    val unit = if (weekly) "week" else "day"
    val subtitle = buildList {
        when {
            weekly -> add("${status.weekCount}/${status.weekTarget} this week")
            !status.due -> add("Rest day")
        }
        if (status.streaks.current > 0) add("${status.streaks.current}-$unit streak")
    }.joinToString(" · ")

    Row(
        Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(habit.colorArgb)), contentAlignment = Alignment.Center) {
            Icon(HabitStyle.icon(habit.iconKey), null, tint = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(habit.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Checkbox(
            checked = status.completed, onCheckedChange = onToggle,
            modifier = Modifier.semantics { contentDescription = "Mark ${habit.name} complete" }
        )
    }
}
