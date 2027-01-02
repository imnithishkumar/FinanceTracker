// app/src/main/java/com/nerdants/financetracker/ui/habits/HabitEditorDialog.kt   (NEW)
package com.nerdants.financetracker.ui.habits

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.domain.model.FrequencyType
import com.nerdants.financetracker.domain.model.Habit
import com.nerdants.financetracker.domain.model.Schedule
import com.nerdants.financetracker.domain.usecase.HabitDraft
import com.nerdants.financetracker.domain.usecase.SaveHabitUseCase
import com.nerdants.financetracker.ui.components.ClickableField
import com.nerdants.financetracker.ui.design.AppAlertDialog
import com.nerdants.financetracker.ui.design.AppFilterChip
import com.nerdants.financetracker.ui.design.AppTextField
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HabitEditorDialog(
    initial: Habit?,
    onDismiss: () -> Unit,
    onSave: (HabitDraft, (SaveHabitUseCase.Result) -> Unit) -> Unit,
    onDelete: ((String) -> Unit)?
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var iconKey by remember { mutableStateOf(HabitStyle.iconKey(initial?.iconKey)) }
    var color by remember { mutableIntStateOf(initial?.colorArgb ?: HabitStyle.colors.first()) }
    var type by remember { mutableStateOf(initial?.schedule?.type ?: FrequencyType.DAILY) }
    var days by remember { mutableStateOf(initial?.schedule?.days ?: setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)) }
    var times by remember { mutableIntStateOf(initial?.schedule?.timesPerWeek ?: 3) }
    var reminderOn by remember { mutableStateOf(initial?.reminderMinuteOfDay != null) }
    var minute by remember { mutableIntStateOf(initial?.reminderMinuteOfDay ?: (8 * 60)) }
    var nameError by remember { mutableStateOf<String?>(null) }
    var scheduleError by remember { mutableStateOf<String?>(null) }
    var showTime by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New habit" else "Edit habit") },
        fullHeight = true,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AppTextField(
                    value = name, onValueChange = { if (it.length <= 40) name = it; nameError = null },
                    singleLine = true, label = { Text("Name") }, isError = nameError != null,
                    supportingText = nameError?.let { { Text(it) } }
                )

                Text("Icon", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HabitStyle.icons.forEach { (key, vector) ->
                        Box(
                            Modifier.size(44.dp).clip(CircleShape)
                                .background(if (key == iconKey) Color(color) else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { iconKey = key }
                                .semantics { contentDescription = "Icon $key" + if (key == iconKey) ", selected" else "" },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(vector, null, tint = if (key == iconKey) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Text("Colour", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HabitStyle.colors.forEach { c ->
                        Box(
                            Modifier.size(36.dp).clip(CircleShape).background(Color(c))
                                .then(if (c == color) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape) else Modifier)
                                .clickable { color = c }
                                .semantics { contentDescription = "Colour" + if (c == color) ", selected" else "" }
                        )
                    }
                }

                Text("How often", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppFilterChip(type == FrequencyType.DAILY, { type = FrequencyType.DAILY; scheduleError = null }, { Text("Daily") })
                    AppFilterChip(type == FrequencyType.WEEKLY, { type = FrequencyType.WEEKLY; scheduleError = null }, { Text("Weekly") })
                    AppFilterChip(type == FrequencyType.CUSTOM_DAYS, { type = FrequencyType.CUSTOM_DAYS; scheduleError = null }, { Text("Custom days") })
                }
                when (type) {
                    FrequencyType.CUSTOM_DAYS -> Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DayOfWeek.values().forEach { d ->
                            AppFilterChip(
                                selected = d in days,
                                onClick = { days = if (d in days) days - d else days + d; scheduleError = null },
                                label = { Text(d.getDisplayName(TextStyle.SHORT, Locale.getDefault())) }
                            )
                        }
                    }
                    FrequencyType.WEEKLY -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { if (times > 1) times-- }) { Text("-") }
                        Text("$times time${if (times == 1) "" else "s"} per week", style = MaterialTheme.typography.bodyLarge)
                        TextButton(onClick = { if (times < 7) times++ }) { Text("+") }
                    }
                    FrequencyType.DAILY -> Unit
                }
                scheduleError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Reminder", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                    Switch(checked = reminderOn, onCheckedChange = { reminderOn = it })
                }
                if (reminderOn) {
                    ClickableField(
                        label = "Reminder time",
                        value = LocalTime.of(minute / 60, minute % 60).format(DateTimeFormatter.ofPattern("h:mm a")),
                        onClick = { showTime = true }
                    )
                    Text(
                        "Reminders are approximate and may arrive a few minutes late when the phone is saving battery.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (initial != null && onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete habit", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val schedule = when (type) {
                    FrequencyType.DAILY -> Schedule.daily()
                    FrequencyType.WEEKLY -> Schedule.weekly(times)
                    FrequencyType.CUSTOM_DAYS -> Schedule.customDays(days)
                }
                val draft = HabitDraft(initial?.id, name, iconKey, color, schedule, if (reminderOn) minute else null)
                onSave(draft) { result ->
                    when (result) {
                        is SaveHabitUseCase.Result.Saved -> onDismiss()
                        is SaveHabitUseCase.Result.Invalid -> { nameError = result.nameError; scheduleError = result.scheduleError }
                    }
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showTime) TimeDialog(minute, onDismiss = { showTime = false }, onConfirm = { minute = it; showTime = false })

    if (confirmDelete && initial != null && onDelete != null) {
        AppAlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete \"${initial.name}\"?") },
            text = { Text("Its history and streaks will be removed too.") },
            confirmButton = { TextButton(onClick = { onDelete(initial.id); confirmDelete = false; onDismiss() }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(minuteOfDay: Int, onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    val context = LocalContext.current
    val state = rememberTimePickerState(
        initialHour = minuteOfDay / 60, initialMinute = minuteOfDay % 60, is24Hour = DateFormat.is24HourFormat(context)
    )
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reminder time") },
        text = { TimePicker(state = state) },
        confirmButton = { TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
