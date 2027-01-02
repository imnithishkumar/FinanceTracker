// app/src/main/java/com/nerdants/financetracker/ui/design/DesignComponents.kt   (NEW)
package com.nerdants.financetracker.ui.design

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider

// =====================================================================================
// Surfaces: a sheet of glass on the lights behind the app (see Glass.kt)
// =====================================================================================

/** [tint] is mixed into the surface color. Tinted cards sit inside other cards. */
@Composable
fun AppBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    tint: Color? = null,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier.glass(shape, tint),
        content = content
    )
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

/** Primary action: a drop of glass in the accent colour. */
@Composable
fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .liquidPress(source)
            .defaultMinSize(minHeight = 48.dp)
            .tintedGlass(CircleShape, alpha = if (enabled) 1f else 0.4f)
            .clickable(source, ripple(), enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides AppDesign.colors.onAccent) {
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
    val source = remember { MutableInteractionSource() }
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.liquidPress(source),
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = c.inputFill,
            contentColor = MaterialTheme.colorScheme.primary
        ),
        border = BorderStroke(1.dp, c.outline),
        interactionSource = source,
        content = content
    )
}

/** Single-choice chip. The selected one is a drop of accent glass, so it is obvious in both themes. */
@Composable
fun AppFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val c = AppDesign.colors
    val shape = CircleShape
    val source = remember { MutableInteractionSource() }
    Box(
        modifier
            .minimumInteractiveComponentSize()
            .liquidPress(source)
            .then(
                if (selected) Modifier.tintedGlass(shape)
                else Modifier.clip(shape).background(c.inputFill).border(1.dp, c.outline, shape)
            )
            .selectable(selected = selected, interactionSource = source, indication = ripple(), role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        CompositionLocalProvider(LocalContentColor provides if (selected) c.onAccent else MaterialTheme.colorScheme.onSurface) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge, label)
        }
    }
}

/** Replacement for `OutlinedTextField` (covers the parameters this app uses). */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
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
        shape = RoundedCornerShape(20.dp),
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
// Dialogs: thick glass, with the app blurred behind it where the phone can do that
// =====================================================================================

@Composable
fun AppPanel(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.panelGlass(RoundedCornerShape(34.dp)), content = content)
}

/** Blurs the app behind the dialog (Android 12+, if the phone allows it) and dims it only a little, so it stays glassy. */
@Composable
private fun BlurBehindDialog() {
    val window = (LocalView.current.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        window.setDimAmount(0.32f)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
            window.attributes = window.attributes.apply { blurBehindRadius = 48 }
        }
    }
}

/** The content fades out at an edge behind which there is more to scroll to. */
private fun Modifier.fadeWhereMore(scroll: ScrollState): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val h = 36.dp.toPx()
        if (scroll.canScrollForward) drawRect(
            Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - h, size.height),
            Offset(0f, size.height - h), Size(size.width, h), blendMode = BlendMode.DstIn
        )
        if (scroll.canScrollBackward) drawRect(
            Brush.verticalGradient(listOf(Color.Transparent, Color.Black), 0f, h), Offset.Zero, Size(size.width, h), blendMode = BlendMode.DstIn
        )
    }

/**
 * Replacement for Material `AlertDialog` (same parameter names). A dialog with a Cancel button closes only through its
 * buttons or Back: a stray tap outside must not throw away a half-filled form.
 * [fullHeight]: for long forms. The panel uses the whole screen, so most fields are in view at once.
 */
@Composable
fun AppAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    fullHeight: Boolean = false,
    text: (@Composable () -> Unit)? = null
) {
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = dismissButton == null)) {
        BlurBehindDialog()
        // Never taller than most of the screen: a long list scrolls and the buttons stay in view.
        val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
        val size = if (fullHeight) Modifier.safeDrawingPadding().padding(8.dp).widthIn(max = 560.dp).fillMaxSize()
            else Modifier.fillMaxWidth(0.92f).widthIn(max = 420.dp).heightIn(max = maxHeight)
        AppPanel(modifier.then(size)) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                Column(Modifier.padding(24.dp)) {
                    title?.let {
                        ProvideTextStyle(MaterialTheme.typography.headlineSmall) { it() }
                        Spacer(Modifier.height(16.dp))
                    }
                    text?.let {
                        ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
                            val scroll = rememberScrollState()
                            Box(Modifier.weight(1f, fill = fullHeight).fadeWhereMore(scroll).verticalScroll(scroll)) { it() }
                        }
                        Spacer(Modifier.height(if (fullHeight) 12.dp else 24.dp))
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
