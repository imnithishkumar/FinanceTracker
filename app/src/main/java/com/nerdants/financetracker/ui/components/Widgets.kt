// app/src/main/java/com/example/financetracker/ui/components/Widgets.kt
package com.nerdants.financetracker.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.nerdants.financetracker.util.Validators

/** Read-only text field that behaves like a button (used for dates). */
@Composable
fun ClickableField(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) {
        OutlinedTextField(
            value = value, onValueChange = {}, readOnly = true,
            label = { Text(label) }, modifier = Modifier.fillMaxWidth()
        )
        Box(Modifier.matchParentSize().clickable(onClick = onClick))
    }
}

/** Simple dropdown without experimental APIs. [onAddNew] adds a "+ Add new category" entry. */
@Composable
fun DropdownField(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    onAddNew: (() -> Unit)? = null
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = value, onValueChange = {}, readOnly = true, isError = isError,
            label = { Text(label) }, trailingIcon = { Text("▾") },
            modifier = Modifier.fillMaxWidth()
        )
        Box(Modifier.matchParentSize().clickable { expanded = true })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt ->
                DropdownMenuItem(text = { Text(opt) }, onClick = { onSelect(opt); expanded = false })
            }
            if (onAddNew != null) {
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("+ Add new category…") },
                    onClick = { expanded = false; onAddNew() }
                )
            }
        }
    }
}

@Composable
fun AddCategoryDialog(existing: List<String>, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var submitted by remember { mutableStateOf(false) }
    val error = if (submitted) Validators.categoryError(name, existing) else null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New category") },
        text = {
            OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                label = { Text("Category name") }, isError = error != null,
                supportingText = { error?.let { Text(it) } }
            )
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (Validators.categoryError(name, existing) == null) onConfirm(name.trim())
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
