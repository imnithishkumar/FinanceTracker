// app/src/main/java/com/nerdants/financetracker/ui/theme/ThemeController.kt   (REPLACE)
package com.nerdants.financetracker.ui.theme

import android.content.Context
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import com.nerdants.financetracker.ui.design.AppPalette

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

/** Persists the light/dark choice and the palette in SharedPreferences (no extra dependency). */
@Stable
class ThemeController(context: Context) {
    private val prefs = context.getSharedPreferences("theme_prefs", Context.MODE_PRIVATE)

    var mode by mutableStateOf(
        runCatching { ThemeMode.valueOf(prefs.getString("mode", ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM)
    )
        private set

    fun updateMode(m: ThemeMode) { mode = m; prefs.edit().putString("mode", m.name).apply() }

    var palette by mutableStateOf(AppPalette.parse(prefs.getString("palette", null)))
        private set

    fun updatePalette(p: AppPalette) { palette = p; prefs.edit().putString("palette", p.name).apply() }
}

val LocalThemeController = staticCompositionLocalOf<ThemeController> { error("ThemeController not provided") }
