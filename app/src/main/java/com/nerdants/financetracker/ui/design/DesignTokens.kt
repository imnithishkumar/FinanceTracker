// app/src/main/java/com/nerdants/financetracker/ui/design/DesignTokens.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Vibrant glossy palette: a violet-to-magenta accent gradient, coloured backdrop, and a light sheen on raised surfaces.
 * Surfaces are opaque, so text contrast does not depend on what is behind them. ThemeContrastTest checks every pair.
 */
@Immutable
class AppColors(
    val isDark: Boolean,
    val background: Color, val backgroundEnd: Color,      // window gradient, top to bottom
    val glowA: Color, val glowB: Color,                   // soft coloured light in the backdrop
    val card: Color, val cardEnd: Color,                  // cards and list rows, top to bottom
    val bar: Color, val barEnd: Color,                    // bottom bar, dialogs; menus use [bar]
    val inputFill: Color,     // text fields, chips, outlined buttons
    val border: Color,        // divider / menu border (decorative)
    val edge: Color,          // bright top edge of glossy surfaces
    val outline: Color,       // field / chip outline (>= 3:1 non-text contrast)
    val sheen: Float,         // strength of the light on cards (0..1)
    val buttonFill: Color,    // solid accent for dots and legends
    val income: Color, val expense: Color, val warning: Color, val accentText: Color
)

/** Primary buttons, selected chips and the balance card. White text stays above 4.5:1 with the gloss on top. */
val AccentGradient = listOf(Color(0xFF5B2EF0), Color(0xFF8E24D8), Color(0xFFB5179E))
val OnAccent = Color.White
/** Gloss strength where text sits. The brighter top edge ends before the text starts. */
const val GLOSS_AT_TEXT = 0.14f
/** Share of the income / expense / warning color mixed into tinted cards. */
const val TINT = 0.14f

val DarkColors = AppColors(
    isDark = true,
    background = Color(0xFF1B1040), backgroundEnd = Color(0xFF0C0820),
    glowA = Color(0xFF7A2BFF), glowB = Color(0xFFE0218A),
    card = Color(0xFF2B2150), cardEnd = Color(0xFF1A1436),
    bar = Color(0xFF2A1F52), barEnd = Color(0xFF181233),
    inputFill = Color(0xFF2A2152), border = Color(0xFF463A78), edge = Color(0x66FFFFFF), outline = Color(0xFF8577BC),
    sheen = 0.07f, buttonFill = Color(0xFFB9A8FF),
    income = Color(0xFF4BE8A8), expense = Color(0xFFFF9DB3),
    warning = Color(0xFFFFD166), accentText = Color(0xFFC4B6FF)
)

val LightColors = AppColors(
    isDark = false,
    background = Color(0xFFEFE7FF), backgroundEnd = Color(0xFFE6F1FF),
    glowA = Color(0xFFB79BFF), glowB = Color(0xFFFF9BD2),
    card = Color(0xFFFFFFFF), cardEnd = Color(0xFFF6F1FF),
    bar = Color(0xFFFFFFFF), barEnd = Color(0xFFF1EAFF),
    inputFill = Color(0xFFF6F1FF), border = Color(0xFFDDD2F7), edge = Color(0xFFFFFFFF), outline = Color(0xFF8478A8),
    sheen = 0f, buttonFill = Color(0xFF5B2EF0),
    income = Color(0xFF005C41), expense = Color(0xFFA80F38),
    warning = Color(0xFF6E4600), accentText = Color(0xFF5024DC)
)

val LocalAppColors = staticCompositionLocalOf { DarkColors }

object AppDesign {
    val colors: AppColors @Composable @ReadOnlyComposable get() = LocalAppColors.current
}
