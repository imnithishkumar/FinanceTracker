// app/src/main/java/com/nerdants/financetracker/ui/capture/ManageCategoriesDialog.kt
package com.nerdants.financetracker.ui.capture

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.nerdants.financetracker.domain.finance.isFixedCategory
import com.nerdants.financetracker.ui.components.AddCategoryDialog
import com.nerdants.financetracker.ui.components.DropdownField
import com.nerdants.financetracker.ui.design.AppAlertDialog

/** List of all categories with rename and delete. Entries are never lost: they follow a rename or move on delete. */
@Composable
internal fun ManageCategoriesDialog(
    categories: List<String>, uses: (String) -> Int, onAdd: (String) -> Unit,
    onRename: (String, String) -> Unit, onDelete: (String, String) -> Unit, onDismiss: () -> Unit
) {
    var adding by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf<String?>(null) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Categories") },
        text = {
            Column {
                categories.forEach { c ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(c, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        if (isFixedCategory(c)) {
                            Text("Always there", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        } else {
                            IconButton(onClick = { renaming = c }) { Icon(Icons.Default.Edit, "Rename $c") }
                            IconButton(onClick = { deleting = c }) { Icon(Icons.Default.Delete, "Delete $c") }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
        dismissButton = { TextButton(onClick = { adding = true }) { Text("Add new") } }
    )

    if (adding) AddCategoryDialog(categories, { adding = false }, { onAdd(it); adding = false })
    renaming?.let { old ->
        AddCategoryDialog(
            existing = categories.filter { !it.equals(old, ignoreCase = true) }, onDismiss = { renaming = null },
            onConfirm = { if (it != old) onRename(old, it); renaming = null }, initial = old
        )
    }
    deleting?.let { c ->
        val n = remember(c) { uses(c) }
        val others = categories.filter { it != c }
        var moveTo by remember(c) { mutableStateOf("Other") }
        AppAlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete $c?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (n > 0) Text("$n entr${if (n == 1) "y uses" else "ies use"} this category. Nothing is lost: choose where to move them.")
                    else Text("No entries use this category. Recurring entries that use it will move.")
                    DropdownField("Move to", moveTo, others, { moveTo = it })
                }
            },
            confirmButton = { TextButton(onClick = { onDelete(c, moveTo); deleting = null }) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } }
        )
    }
}
