// app/src/main/java/com/nerdants/financetracker/ui/design/DesignTokens.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/**
 * Liquid glass: three soft lights on a window colour, and translucent glass on top. The glass is clear enough to show
 * the lights and solid enough to read on: ThemeContrastTest checks all text on every mix of the two.
 */
@Immutable
class AppColors(
    val isDark: Boolean,
    val background: Color,        // window colour between the lights
    val lights: List<Color>,      // three lights behind the glass
    val border: Color,            // dividers and the quiet part of a glass edge
    val outline: Color,           // field / chip outline (>= 3:1 non-text contrast)
    val text: Color, val muted: Color,
    val accentText: Color,        // accent for text buttons, switches, progress
    val accent: Color,            // tinted glass: primary buttons and selected chips
    val onAccent: Color,          // text on [accent]
    val income: Color, val expense: Color, val warning: Color
) {
    private fun white(share: Float) = Color.White.copy(alpha = share).compositeOver(background)

    // ---- glass, from top to bottom of a card
    val glassTop = if (isDark) white(0.10f).copy(alpha = 0.66f) else Color.White.copy(alpha = 0.62f)
    val glassBottom = if (isDark) white(0.06f).copy(alpha = 0.52f) else Color.White.copy(alpha = 0.44f)
    /** Light caught by the upper part of the glass. */
    val sheen = if (isDark) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.30f)
    /** Pressed into the glass: text fields, unselected chips, tiles. */
    val inputFill = if (isDark) Color.Black.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.50f)
    /** Thick glass for things that float over other content: dialogs, menus, messages. */
    val panel = (if (isDark) white(0.09f) else white(0.72f)).copy(alpha = 0.93f)
    /** Menus cannot blur what is behind them, so hardly anything shines through. */
    val menu = panel.copy(alpha = 0.985f)
    /** The tab bar: thinner than a panel, because what is behind it is blurred. */
    val bar = panel.copy(alpha = if (isDark) 0.62f else 0.66f)
    /** The sliding drop that marks the selected tab or section. */
    val drop = Color.White.copy(alpha = if (isDark) 0.12f else 0.78f)
    val rimBright = Color.White.copy(alpha = if (isDark) 0.50f else 0.95f)
    val rimDim = if (isDark) Color.White.copy(alpha = 0.10f) else border.copy(alpha = 0.75f)
    val rimLow = Color.White.copy(alpha = if (isDark) 0.24f else 0.70f)
    /** Share of the income / expense / warning colour mixed into tinted glass. */
    val tintShare = if (isDark) 0.10f else 0.14f

    /** Opaque look-alike of the glass, for Material parts that cannot be translucent (date pickers). */
    val card = glassTop.compositeOver(background)
    val buttonFill: Color get() = accentText
}

val LocalAppColors = staticCompositionLocalOf { AppPalette.DEFAULT.dark }

object AppDesign {
    val colors: AppColors @Composable @ReadOnlyComposable get() = LocalAppColors.current
}
