// app/src/main/java/com/nerdants/financetracker/ui/theme/Theme.kt   (REPLACE)
package com.nerdants.financetracker.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.nerdants.financetracker.ui.design.AppColors
import com.nerdants.financetracker.ui.design.LocalAppColors

/** Material components (date pickers, switches, menus) take their colours from the same palette. */
internal fun schemeOf(c: AppColors): ColorScheme {
    val base = if (c.isDark) darkColorScheme() else lightColorScheme()
    fun soft(color: Color, share: Float) = color.copy(alpha = share).compositeOver(c.card)
    val container = soft(c.accentText, if (c.isDark) 0.28f else 0.18f)
    val on = if (c.isDark) c.background else Color.White        // text on the strong, single-colour fills
    return base.copy(
        primary = c.accentText, onPrimary = on, primaryContainer = container, onPrimaryContainer = c.text,
        secondary = c.income, onSecondary = on, secondaryContainer = container, onSecondaryContainer = c.text,
        tertiary = c.expense, onTertiary = on, tertiaryContainer = soft(c.expense, 0.2f), onTertiaryContainer = c.text,
        error = c.expense, onError = on, errorContainer = soft(c.expense, 0.2f), onErrorContainer = c.text,
        background = c.background, onBackground = c.text,
        surface = c.card, onSurface = c.text,
        surfaceVariant = soft(c.accentText, if (c.isDark) 0.14f else 0.08f), onSurfaceVariant = c.muted,
        surfaceTint = Color.Transparent, outline = c.outline, outlineVariant = c.border,
        surfaceContainerLowest = c.card, surfaceContainerLow = c.card, surfaceContainer = c.card,
        surfaceContainerHigh = c.card, surfaceContainerHighest = soft(c.accentText, 0.12f)
    )
}

/**
 * Liquid glass theme. Material You dynamic color is intentionally NOT used so the brand palette
 * and the contrast ratios stay predictable.
 */
@Composable
fun FinanceTheme(controller: ThemeController, content: @Composable () -> Unit) {
    val dark = when (controller.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = controller.palette.colors(dark)
    val scheme = remember(colors) { schemeOf(colors) }

    // Status/navigation bar icons must follow the chosen theme, not only the system theme.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    // The window starts with the launch colour. From here on it is the palette's, for the moments the app does not cover it.
    LaunchedEffect(view, colors.background) {
        (view.context as? Activity)?.window?.setBackgroundDrawable(ColorDrawable(colors.background.toArgb()))
    }

    CompositionLocalProvider(
        LocalThemeController provides controller,
        LocalAppColors provides colors
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
