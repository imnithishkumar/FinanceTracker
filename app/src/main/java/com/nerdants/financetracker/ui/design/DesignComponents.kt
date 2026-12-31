// app/src/main/java/com/nerdants/financetracker/ui/design/DesignComponents.kt   (NEW)
package com.nerdants.financetracker.ui.design

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

// =====================================================================================
// Surfaces: solid fill + 1dp solid border. No shadow, blur, gradient or glow.
// =====================================================================================

/** [tint] is mixed into the surface color at 14% and the result is one solid color. */
@Composable
fun AppBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    strong: Boolean = false,
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val c = AppDesign.colors
    val base = if (strong) c.bar else c.card
    val fill = tint?.copy(alpha = 0.14f)?.compositeOver(base) ?: base
    Box(modifier.clip(shape).background(fill).border(1.dp, c.border, shape), content = content)
}

/** Replacement for Material `Card { }`. */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    tint: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    AppBox(modifier, tint = tint) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
            Column(content = content)
        }
    }
}

// =====================================================================================
// Buttons, chips, fields
// =====================================================================================

/** Primary action: one solid color, dark text (AA). */
@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val c = AppDesign.colors
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier
            .defaultMinSize(minHeight = 40.dp)
            .clip(shape)
            .background(c.buttonFill.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides c.onButton) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    content = content
                )
            }
        }
    }
}

@Composable
fun AppOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val c = AppDesign.colors
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.inputFill,
            contentColor = MaterialTheme.colorScheme.primary
        ),
        border = BorderStroke(1.dp, c.outline),
        content = content
    )
}

@Composable
fun AppFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AppDesign.colors
    val cs = MaterialTheme.colorScheme
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = c.inputFill,
            labelColor = cs.onSurface,
            selectedContainerColor = cs.primary,          // solid, so the active chip is obvious in both themes
            selectedLabelColor = cs.onPrimary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true, selected = selected,
            borderColor = c.outline, selectedBorderColor = cs.primary
        )
    )
}

/** Replacement for `OutlinedTextField` (covers the parameters this app uses). */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false,
    label: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    supportingText: (@Composable () -> Unit)? = null,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    singleLine: Boolean = false,
    minLines: Int = 1
) {
    val c = AppDesign.colors
    val cs = MaterialTheme.colorScheme
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        readOnly = readOnly,
        label = label,
        trailingIcon = trailingIcon,
        supportingText = supportingText,
        isError = isError,
        keyboardOptions = keyboardOptions,
        visualTransformation = visualTransformation,
        singleLine = singleLine,
        minLines = minLines,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = c.inputFill,
            unfocusedContainerColor = c.inputFill,
            errorContainerColor = c.inputFill,
            focusedBorderColor = cs.primary,
            unfocusedBorderColor = c.outline,
            errorBorderColor = cs.error,
            focusedLabelColor = cs.primary,
            unfocusedLabelColor = cs.onSurfaceVariant,
            cursorColor = cs.primary
        )
    )
}

// =====================================================================================
// Dialogs: solid panel on the standard dim scrim
// =====================================================================================

@Composable
fun AppPanel(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val c = AppDesign.colors
    val shape = RoundedCornerShape(28.dp)
    Box(modifier.clip(shape).background(c.bar).border(1.dp, c.border, shape), content = content)
}

/**
 * Replacement for Material `AlertDialog` (same parameter names). A dialog with a Cancel button closes only through its
 * buttons or Back: a stray tap outside must not throw away a half-filled form.
 */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = dismissButton == null)) {
        AppPanel(modifier.fillMaxWidth(0.92f).widthIn(max = 420.dp)) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                Column(Modifier.padding(24.dp)) {
                    title?.let {
                        ProvideTextStyle(MaterialTheme.typography.headlineSmall) { it() }
                        Spacer(Modifier.height(16.dp))
                    }
                    text?.let {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                            Box(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) { it() }
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        dismissButton?.let { it(); Spacer(Modifier.width(8.dp)) }
                        confirmButton()
                    }
                }
            }
        }
    }
}
