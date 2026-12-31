// app/src/main/java/com/nerdants/financetracker/ui/planner/PlannerCommon.kt   (NEW)
package com.nerdants.financetracker.ui.planner

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.ui.components.ClickableField
import com.nerdants.financetracker.ui.design.*
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy")
fun LocalDate.pretty(): String = format(DATE_FMT)

/** A scrolling row of single-choice chips used as the sub-navigation inside a tab. */
@Composable
fun <T> ChipRow(items: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { item ->
            AppFilterChip(selected = item == selected, onClick = { onSelect(item) }, label = { Text(label(item)) })
        }
    }
}

/** Read-only date field that opens the Material date picker. [onChange] gets null when cleared (only if [allowClear]). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String, date: LocalDate?, onChange: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier, allowClear: Boolean = false, placeholder: String = "Not set"
) {
    var show by remember { mutableStateOf(false) }
    Column(modifier) {
        ClickableField(label, date?.pretty() ?: placeholder, { show = true })
        if (allowClear && date != null) TextButton(onClick = { onChange(null) }) { Text("Clear $label") }
    }
    if (show) {
        val st = rememberDatePickerState(
            initialSelectedDateMillis = (date ?: LocalDate.now()).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    st.selectedDateMillis?.let { onChange(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                    show = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Cancel") } }
        ) { DatePicker(state = st) }
    }
}

@Composable
fun EmptyState(title: String, body: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Solid progress bar (no gradient or glow, like the rest of the flat design). */
@Composable
fun SolidProgress(fraction: Float, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    val track = AppDesign.colors.inputFill
    androidx.compose.foundation.layout.Box(
        modifier.fillMaxWidth().height(10.dp)
            .background(track, androidx.compose.foundation.shape.RoundedCornerShape(5.dp))
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.fillMaxWidth(fraction.coerceIn(0f, 1f)).height(10.dp)
                .background(color, androidx.compose.foundation.shape.RoundedCornerShape(5.dp))
        )
    }
}
