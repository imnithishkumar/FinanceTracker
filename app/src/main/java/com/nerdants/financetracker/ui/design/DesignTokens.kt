// app/src/main/java/com/nerdants/financetracker/ui/design/DesignTokens.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Colours of one palette in one mode (see Palettes.kt). Surfaces are opaque, so text contrast does not depend on what
 * is behind them. ThemeContrastTest checks every palette.
 */
@Immutable
class AppColors(
    val isDark: Boolean,
    val background: Color,    // window
    val card: Color,          // raised surfaces: cards, bars, dialogs
    val inputFill: Color,     // text fields, chips, outlined buttons
    val border: Color,        // card edge, divider, menu border (decorative)
    val outline: Color,       // field / chip outline (>= 3:1 non-text contrast)
    val text: Color, val muted: Color,
    val accentText: Color,    // accent for text buttons, switches, progress
    val accent: Color,        // primary buttons, selected chips and the balance card
    val onAccent: Color,      // text on [accent]
    val income: Color, val expense: Color, val warning: Color
) {
    val bar: Color get() = card
    val buttonFill: Color get() = accentText
}

/** Share of the income / expense / warning color mixed into tinted cards. */
const val TINT = 0.14f

val LocalAppColors = staticCompositionLocalOf { AppPalette.DEFAULT.dark }

object AppDesign {
    val colors: AppColors @Composable @ReadOnlyComposable get() = LocalAppColors.current
}
