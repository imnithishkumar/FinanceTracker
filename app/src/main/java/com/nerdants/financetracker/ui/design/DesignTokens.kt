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
    val background: Color, val backgroundEnd: Color,      // window gradient, top to bottom
    val glowA: Color, val glowB: Color,                   // soft coloured light in the backdrop
    val card: Color, val cardEnd: Color,                  // raised surfaces, top to bottom
    val inputFill: Color,     // text fields, chips, outlined buttons
    val border: Color,        // divider / menu border (decorative)
    val edge: Color,          // bright top edge of glossy surfaces
    val outline: Color,       // field / chip outline (>= 3:1 non-text contrast)
    val sheen: Float,         // strength of the light on cards (0..1)
    val text: Color, val muted: Color,
    val accentText: Color,    // accent for text buttons, switches, progress
    val accent: List<Color>,  // gradient of primary buttons, selected chips and the balance card
    val onAccent: Color,      // text on [accent]
    val income: Color, val expense: Color, val warning: Color
) {
    val bar: Color get() = card
    val barEnd: Color get() = cardEnd
    val buttonFill: Color get() = accentText
}

/** Gloss strength where text sits. The brighter top edge ends before the text starts. */
const val GLOSS_AT_TEXT = 0.14f
/** Share of the income / expense / warning color mixed into tinted cards. */
const val TINT = 0.14f

val LocalAppColors = staticCompositionLocalOf { AppPalette.DEFAULT.dark }

object AppDesign {
    val colors: AppColors @Composable @ReadOnlyComposable get() = LocalAppColors.current
}
