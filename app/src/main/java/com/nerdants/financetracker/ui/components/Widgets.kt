// app/src/main/java/com/example/financetracker/ui/components/Widgets.kt
package com.nerdants.financetracker.ui.components

import com.nerdants.financetracker.ui.design.*

import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.nerdants.financetracker.util.Validators

/** Read-only text field that behaves like a button (used for dates). */
@Composable
fun ClickableField(label: String, value: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(modifier) {
        AppTextField(
            value = value, onValueChange = {}, readOnly = true,
            label = { Text(label) }, modifier = Modifier.fillMaxWidth()
        )
        Box(Modifier.matchParentSize().clickable(onClick = onClick))
    }
}

/**
 * Dropdown with a bounded, scrollable list (max [MENU_MAX_HEIGHT]), a scrollbar, a search box once the list is long
 * ([SEARCH_THRESHOLD]+ items), and it opens scrolled to the current value. [onAddNew] pins an "add new" row.
 *
 * Note: the list is a plain Column + verticalScroll, NOT a LazyColumn. DropdownMenu measures its content with
 * intrinsic sizes, which lazy lists do not support (they crash on open).
 */
private val MENU_MAX_HEIGHT = 260.dp
private val ITEM_HEIGHT = 48.dp
private const val SEARCH_THRESHOLD = 7

@Composable
fun DropdownField(
    label: String,
    value: String,
    options: List<String>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    onAddNew: (() -> Unit)? = null,
    addNewLabel: String = "+ Add new category…"
) {
    val c = AppDesign.colors
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var fieldWidth by remember { mutableStateOf(0.dp) }
    val filtered = remember(query, options) {
        if (query.isBlank()) options else options.filter { it.contains(query.trim(), ignoreCase = true) }
    }
    val scroll = rememberScrollState()

    // Open scrolled to the selected item (approximate: every row is ITEM_HEIGHT tall).
    LaunchedEffect(expanded) {
        if (expanded) {
            val i = options.indexOf(value)
            if (i > 0) scroll.scrollTo(with(density) { (ITEM_HEIGHT * i).roundToPx() })
        }
    }

    Box(modifier.onSizeChanged { fieldWidth = with(density) { it.width.toDp() } }) {
        AppTextField(
            value = value, onValueChange = {}, readOnly = true, isError = isError,
            label = { Text(label) }, trailingIcon = { Icon(Icons.Default.ArrowDropDown, null, Modifier.size(28.dp).rotate(if (expanded) 180f else 0f)) },
            modifier = Modifier.fillMaxWidth()
        )
        Box(Modifier.matchParentSize().clickable { query = ""; expanded = true })
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = fieldWidth),
            shape = RoundedCornerShape(22.dp),
            containerColor = c.menu,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, c.rimLow)
        ) {
            if (options.size >= SEARCH_THRESHOLD) {
                AppTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    label = { Text("Search") },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            if (filtered.isEmpty()) {
                Text(
                    "No matches", color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)
                )
            } else {
                Column(
                    Modifier.heightIn(max = MENU_MAX_HEIGHT).scrollbar(scroll, c.outline).verticalScroll(scroll)
                ) {
                    filtered.forEach { opt ->
                        val sel = opt == value
                        DropdownMenuItem(
                            text = {
                                Text(
                                    opt, color = if (sel) c.accentText else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            modifier = Modifier.background(if (sel) c.inputFill else Color.Transparent),
                            onClick = { onSelect(opt); expanded = false }
                        )
                    }
                }
            }
            if (onAddNew != null) {
                HorizontalDivider(color = c.border)
                DropdownMenuItem(
                    text = { Text(addNewLabel, color = c.accentText, fontWeight = FontWeight.SemiBold) },
                    onClick = { expanded = false; onAddNew() }
                )
            }
        }
    }
}

/** Thin scrollbar drawn from the scroll state; only visible when the content overflows. */
private fun Modifier.scrollbar(state: ScrollState, color: Color): Modifier = drawWithContent {
    drawContent()
    if (state.maxValue > 0 && state.maxValue != Int.MAX_VALUE) {
        val trackH = size.height
        val total = trackH + state.maxValue
        val thumbH = (trackH * trackH / total).coerceAtLeast(24.dp.toPx())
        val top = (trackH - thumbH) * state.value / state.maxValue
        val w = 3.dp.toPx()
        drawRoundRect(
            color = color, topLeft = Offset(size.width - w - 2.dp.toPx(), top),
            size = Size(w, thumbH), cornerRadius = CornerRadius(w / 2)
        )
    }
}

/** Also used to rename: [initial] is the current name. */
@Composable
fun AddCategoryDialog(existing: List<String>, onDismiss: () -> Unit, onConfirm: (String) -> Unit, initial: String = "") {
    var name by remember { mutableStateOf(initial) }
    var submitted by remember { mutableStateOf(false) }
    val error = if (submitted) Validators.categoryError(name, existing) else null
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.isEmpty()) "New category" else "Rename category") },
        text = {
            AppTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                label = { Text("Category name") }, isError = error != null,
                supportingText = error?.let { { Text(it) } }
            )
        },
        confirmButton = {
            TextButton(onClick = {
                submitted = true
                if (Validators.categoryError(name, existing) == null) onConfirm(name.trim())
            }) { Text(if (initial.isEmpty()) "Add" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
