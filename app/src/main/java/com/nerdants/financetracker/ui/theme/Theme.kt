// app/src/main/java/com/nerdants/financetracker/ui/theme/Theme.kt   (REPLACE)
package com.nerdants.financetracker.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.nerdants.financetracker.ui.design.DarkColors
import com.nerdants.financetracker.ui.design.LightColors
import com.nerdants.financetracker.ui.design.LocalAppColors

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFC4B6FF), onPrimary = Color(0xFF1C0F4D),
    primaryContainer = Color(0xFF4A36A8), onPrimaryContainer = Color(0xFFF3EEFF),
    secondary = Color(0xFF4BE8A8), onSecondary = Color(0xFF00210F),
    secondaryContainer = Color(0xFF125039), onSecondaryContainer = Color(0xFFC9FBE3),
    tertiary = Color(0xFFFF9DB3), onTertiary = Color(0xFF3F0016),
    tertiaryContainer = Color(0xFF6A1F3C), onTertiaryContainer = Color(0xFFFFDDE5),
    error = Color(0xFFFF9DB3), onError = Color(0xFF3F0016),
    errorContainer = Color(0xFF6A1F3C), onErrorContainer = Color(0xFFFFDDE5),
    background = Color(0xFF0C0820), onBackground = Color(0xFFF7F4FF),
    surface = Color(0xFF1F1840), onSurface = Color(0xFFF7F4FF),
    surfaceVariant = Color(0xFF332862), onSurfaceVariant = Color(0xFFCDC5E6),
    outline = Color(0xFF8577BC), outlineVariant = Color(0xFF463A78),
    surfaceContainerLowest = Color(0xFF0C0820), surfaceContainerLow = Color(0xFF1A1436),
    surfaceContainer = Color(0xFF221A45), surfaceContainerHigh = Color(0xFF2A1F52),
    surfaceContainerHighest = Color(0xFF382C6B)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF5024DC), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2D7FF), onPrimaryContainer = Color(0xFF210A73),
    secondary = Color(0xFF005C41), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFC4F5DF), onSecondaryContainer = Color(0xFF00210F),
    tertiary = Color(0xFFA80F38), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDCE5), onTertiaryContainer = Color(0xFF3F0016),
    error = Color(0xFFA80F38), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDCE5), onErrorContainer = Color(0xFF3F0016),
    background = Color(0xFFEFE7FF), onBackground = Color(0xFF1A1130),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1A1130),
    surfaceVariant = Color(0xFFEBE3FF), onSurfaceVariant = Color(0xFF504A68),
    outline = Color(0xFF8478A8), outlineVariant = Color(0xFFDDD2F7),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFBF9FF),
    surfaceContainer = Color(0xFFF6F1FF), surfaceContainerHigh = Color(0xFFF1EAFF),
    surfaceContainerHighest = Color(0xFFE8DEFF)
)

/**
 * Vibrant glossy theme. Material You dynamic color is intentionally NOT used so the brand palette
 * and the contrast ratios stay predictable.
 */
@Composable
fun FinanceTheme(controller: ThemeController, content: @Composable () -> Unit) {
    val dark = when (controller.mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (dark) DarkColors else LightColors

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

    CompositionLocalProvider(
        LocalThemeController provides controller,
        LocalAppColors provides colors
    ) {
        MaterialTheme(colorScheme = if (dark) DarkScheme else LightScheme, content = content)
    }
}
