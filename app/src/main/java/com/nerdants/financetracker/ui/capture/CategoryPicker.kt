// app/src/main/java/com/nerdants/financetracker/ui/capture/CategoryPicker.kt
package com.nerdants.financetracker.ui.capture

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.design.AppFilterChip

/** One tap for the usual categories; "More" opens the full, searchable list. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CategoryPicker(
    quick: List<String>, all: List<String>, selected: String,
    onSelect: (String) -> Unit, onAddNew: () -> Unit, isError: Boolean, onManage: () -> Unit = {}
) {
    var showAll by remember { mutableStateOf(false) }
    val chips = if (selected.isBlank() || quick.any { it.equals(selected, ignoreCase = true) }) quick else listOf(selected) + quick
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Category", style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = onManage) { Text("Edit categories") }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            chips.forEach { c ->
                AppFilterChip(selected = c.equals(selected, ignoreCase = true), onClick = { onSelect(c); showAll = false }, label = { Text(c) })
            }
            AppFilterChip(selected = false, onClick = { showAll = !showAll }, label = { Text(if (showAll) "Less" else "More…") })
        }
        if (showAll) DropdownField(
            label = "All categories", value = selected, options = all,
            onSelect = { onSelect(it); showAll = false }, isError = isError, onAddNew = onAddNew
        )
        if (isError) Text("Choose a category", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    }
}
