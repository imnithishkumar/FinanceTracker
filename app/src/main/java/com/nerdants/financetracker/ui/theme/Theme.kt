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
    primary = Color(0xFF9B8CFF), onPrimary = Color(0xFF0D0D14),
    primaryContainer = Color(0xFF26204D), onPrimaryContainer = Color(0xFFE6E1FF),
    secondary = Color(0xFF3DDC97), onSecondary = Color(0xFF00210F),
    secondaryContainer = Color(0xFF123A29), onSecondaryContainer = Color(0xFFC3F5DC),
    tertiary = Color(0xFFFF6B8E), onTertiary = Color(0xFF3F0016),
    tertiaryContainer = Color(0xFF4A1A2A), onTertiaryContainer = Color(0xFFFFD9E1),
    error = Color(0xFFFF6B8E), onError = Color(0xFF3F0016),
    errorContainer = Color(0xFF4A1A2A), onErrorContainer = Color(0xFFFFD9E1),
    background = Color(0xFF0D0D14), onBackground = Color(0xFFF5F5FA),
    surface = Color(0xFF16161F), onSurface = Color(0xFFF5F5FA),
    surfaceVariant = Color(0xFF22223A), onSurfaceVariant = Color(0xFFA8A8BD),
    outline = Color(0xFF6A6A85), outlineVariant = Color(0xFF2A2A3A),
    surfaceContainerLowest = Color(0xFF0D0D14), surfaceContainerLow = Color(0xFF16161F),
    surfaceContainer = Color(0xFF1B1B27), surfaceContainerHigh = Color(0xFF22222F),
    surfaceContainerHighest = Color(0xFF2A2A3A)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF5B3DF5), onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEEEAFF), onPrimaryContainer = Color(0xFF1B0B66),
    secondary = Color(0xFF00724D), onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD5F5E6), onSecondaryContainer = Color(0xFF00210F),
    tertiary = Color(0xFFD61F4F), onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE1E8), onTertiaryContainer = Color(0xFF3F0016),
    error = Color(0xFFD61F4F), onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFE1E8), onErrorContainer = Color(0xFF3F0016),
    background = Color(0xFFF7F7FB), onBackground = Color(0xFF14141F),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF14141F),
    surfaceVariant = Color(0xFFEEEAFF), onSurfaceVariant = Color(0xFF5B5B70),
    outline = Color(0xFF8A8AA3), outlineVariant = Color(0xFFE6E6F0),
    surfaceContainerLowest = Color(0xFFFFFFFF), surfaceContainerLow = Color(0xFFFAFAFD),
    surfaceContainer = Color(0xFFF3F3F9), surfaceContainerHigh = Color(0xFFEEEEF6),
    surfaceContainerHighest = Color(0xFFE6E6F0)
)

/**
 * Flat solid theme. Material You dynamic color is intentionally NOT used so the brand palette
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
