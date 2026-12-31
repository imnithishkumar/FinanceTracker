// app/src/main/java/com/nerdants/financetracker/ui/design/Palettes.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.ui.graphics.Color

/**
 * Colour themes the user can pick in Settings, each with a light and a dark version. Every colour is solid, no gradients.
 * To add one, add an entry here: ThemeContrastTest then checks that all its text stays readable.
 */
enum class AppPalette(val label: String, val description: String, val light: AppColors, val dark: AppColors) {
    MEADOW(
        "Spring Meadow", "Leaf green with fresh lime",
        light = tone(dark = false, window = 0xFFF3FFC4, card = 0xFFFFFFFF, input = 0xFFF9FEEE, border = 0xFFDCEBBF, outline = 0xFF7A9160,
            text = 0xFF16240B, muted = 0xFF475A35, strong = 0xFF467326, accent = 0xFF467326, onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF0E1A07, card = 0xFF1C2C10, input = 0xFF24381A, border = 0xFF3F5A28, outline = 0xFF84A35F,
            text = 0xFFF8FFE8, muted = 0xFFCFDEB8, strong = 0xFFC6FA5F, accent = 0xFF7FBF3F, onAccent = 0xFF14220A)
    ),
    OCEAN(
        "Deep Ocean", "Midnight black, bright blue and aqua",
        light = tone(dark = false, window = 0xFFC4F2F2, card = 0xFFFFFFFF, input = 0xFFF7FDFE, border = 0xFFC5E6EE, outline = 0xFF5F8AA0,
            text = 0xFF00010D, muted = 0xFF35505F, strong = 0xFF055F99, accent = 0xFF0678BF, onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF00010D, card = 0xFF07203A, input = 0xFF0C2C4B, border = 0xFF1C5273, outline = 0xFF4F93B5,
            text = 0xFFF1FDFF, muted = 0xFFB9DCE6, strong = 0xFF66E4F2, accent = 0xFF36BBD9, onAccent = 0xFF00010D)
    ),
    AURORA(
        "Aurora", "Soft lilac with a teal accent",
        light = tone(dark = false, window = 0xFFEFEAFF, card = 0xFFFFFFFF, input = 0xFFF8F6FF, border = 0xFFDAD3F2, outline = 0xFF7F7AA0,
            text = 0xFF151027, muted = 0xFF4A4563, strong = 0xFF00626F, accent = 0xFFC3B4FF, onAccent = 0xFF1B1238),
        dark = tone(dark = true, window = 0xFF0F0C22, card = 0xFF1E1A38, input = 0xFF282347, border = 0xFF463F6E, outline = 0xFF8881B5,
            text = 0xFFF6F3FF, muted = 0xFFCFC9E8, strong = 0xFF7DEBD8, accent = 0xFFB9A8FF, onAccent = 0xFF1B1238)
    ),
    LIME(
        "Carbon Lime", "Electric lime on carbon black or white",
        light = tone(dark = false, window = 0xFFF1F5E4, card = 0xFFFFFFFF, input = 0xFFF7FAEC, border = 0xFFDDE6C0, outline = 0xFF7B8763,
            text = 0xFF151A0A, muted = 0xFF4A5238, strong = 0xFF465C00, accent = 0xFFC2EC3A, onAccent = 0xFF141A02),
        dark = tone(dark = true, window = 0xFF0C0E09, card = 0xFF1E2117, input = 0xFF282C1E, border = 0xFF424B30, outline = 0xFF8A9670,
            text = 0xFFF8FCEB, muted = 0xFFC6CEB3, strong = 0xFFCDF24E, accent = 0xFFC2EC3A, onAccent = 0xFF141A02)
    ),
    CORAL(
        "Sunset Coral", "Warm, bright coral",
        light = tone(dark = false, window = 0xFFFFEBDF, card = 0xFFFFFFFF, input = 0xFFFFF6F2, border = 0xFFF5D6CA, outline = 0xFFA67969,
            text = 0xFF2F130D, muted = 0xFF6B463C, strong = 0xFFA83216, accent = 0xFFFF9470, onAccent = 0xFF3A0C08),
        dark = tone(dark = true, window = 0xFF1D0C10, card = 0xFF341A21, input = 0xFF41232B, border = 0xFF6B3B44, outline = 0xFFB77E82,
            text = 0xFFFFF5F1, muted = 0xFFE3C4BF, strong = 0xFFFFB294, accent = 0xFFFF9470, onAccent = 0xFF3A0C08)
    ),
    PEACOCK(
        "Peacock", "Deep, calm teal",
        light = tone(dark = false, window = 0xFFDDF3F5, card = 0xFFFFFFFF, input = 0xFFF0F9FA, border = 0xFFC7E2E5, outline = 0xFF64878C,
            text = 0xFF08232A, muted = 0xFF3B565C, strong = 0xFF005F6E, accent = 0xFF00687A, onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF05171D, card = 0xFF0F303A, input = 0xFF163C48, border = 0xFF28545F, outline = 0xFF5C93A0,
            text = 0xFFEFFCFF, muted = 0xFFB2D0D6, strong = 0xFF74DCE8, accent = 0xFF2BB3C4, onAccent = 0xFF04181D)
    ),
    BORDEAUX(
        "Bordeaux", "Rich wine red with cream",
        light = tone(dark = false, window = 0xFFF9E8EA, card = 0xFFFFFFFF, input = 0xFFFCF6F5, border = 0xFFEBD2D5, outline = 0xFF9C7A80,
            text = 0xFF2A0D15, muted = 0xFF644650, strong = 0xFF7E1233, accent = 0xFF8A1538, onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF18060B, card = 0xFF341420, input = 0xFF421C2A, border = 0xFF67303F, outline = 0xFFAC7987,
            text = 0xFFFFF3F5, muted = 0xFFDDBBC3, strong = 0xFFFFB3C2, accent = 0xFFB8264F, onAccent = 0xFFFFFFFF)
    ),
    MOCHA(
        "Mocha", "Espresso, caramel and cream",
        light = tone(dark = false, window = 0xFFF4EADF, card = 0xFFFFFFFF, input = 0xFFFAF5EF, border = 0xFFE6D6C5, outline = 0xFF8F7B69,
            text = 0xFF25180F, muted = 0xFF5B4839, strong = 0xFF6D401F, accent = 0xFF6B4028, onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF140D08, card = 0xFF31231A, input = 0xFF3D2D22, border = 0xFF5C4636, outline = 0xFFA08873,
            text = 0xFFFFF8F0, muted = 0xFFD8C6B5, strong = 0xFFE9C4A0, accent = 0xFFD9B48F, onAccent = 0xFF2A1709)
    );

    fun colors(isDark: Boolean): AppColors = if (isDark) dark else light

    companion object {
        val DEFAULT = OCEAN
        fun parse(name: String?): AppPalette = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/** Income, expense and warning colours are the same in every palette, so their meaning never changes. */
private fun tone(
    dark: Boolean, window: Long, card: Long, input: Long, border: Long, outline: Long,
    text: Long, muted: Long, strong: Long, accent: Long, onAccent: Long
) = AppColors(
    isDark = dark,
    background = Color(window), card = Color(card), inputFill = Color(input), border = Color(border), outline = Color(outline),
    text = Color(text), muted = Color(muted), accentText = Color(strong),
    accent = Color(accent), onAccent = Color(onAccent),
    income = if (dark) Color(0xFF4BE8A8) else Color(0xFF005C41),
    expense = if (dark) Color(0xFFFF9DB3) else Color(0xFFA80F38),
    warning = if (dark) Color(0xFFFFD166) else Color(0xFF6E4600)
)
