// app/src/main/java/com/nerdants/financetracker/ui/design/DesignTokens.kt   (NEW)
package com.nerdants.financetracker.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Vibrant-minimal palette: flat solid fills, one violet accent, hairline borders. No gradients, glows, shadows or blur. */
@Immutable
class AppColors(
    val isDark: Boolean,
    val background: Color,
    val card: Color,          // cards, list rows
    val bar: Color,           // top bar, bottom bar, dialogs, menus
    val inputFill: Color,     // text fields, chips, outlined buttons
    val border: Color,        // 1dp card / bar border (decorative)
    val outline: Color,       // field / chip outline (>= 3:1 non-text contrast)
    val buttonFill: Color,    // solid primary button
    val onButton: Color,
    val income: Color, val expense: Color, val warning: Color, val accentText: Color
)

val DarkColors = AppColors(
    isDark = true,
    background = Color(0xFF0D0D14), card = Color(0xFF16161F), bar = Color(0xFF1B1B27),
    inputFill = Color(0xFF22223A), border = Color(0xFF2A2A3A), outline = Color(0xFF6A6A85),
    buttonFill = Color(0xFF9B8CFF), onButton = Color(0xFF0D0D14),
    income = Color(0xFF3DDC97), expense = Color(0xFFFF6B8E),
    warning = Color(0xFFFFC857), accentText = Color(0xFF9B8CFF)
)

val LightColors = AppColors(
    isDark = false,
    background = Color(0xFFF7F7FB), card = Color(0xFFFFFFFF), bar = Color(0xFFFFFFFF),
    inputFill = Color(0xFFEEEAFF), border = Color(0xFFE6E6F0), outline = Color(0xFF8A8AA3),
    buttonFill = Color(0xFF5B3DF5), onButton = Color(0xFFFFFFFF),
    income = Color(0xFF00724D), expense = Color(0xFFD61F4F),
    warning = Color(0xFF8A5A00), accentText = Color(0xFF5B3DF5)
)

val LocalAppColors = staticCompositionLocalOf { DarkColors }

object AppDesign {
    val colors: AppColors @Composable @ReadOnlyComposable get() = LocalAppColors.current
}
