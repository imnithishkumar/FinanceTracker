// app/src/main/java/com/nerdants/financetracker/ui/design/Palettes.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.ui.graphics.Color

/**
 * Colour themes the user can pick in Settings, each with a light and a dark version.
 * To add one, add an entry here: ThemeContrastTest then checks that all its text stays readable.
 */
enum class AppPalette(val label: String, val description: String, val light: AppColors, val dark: AppColors) {
    MEADOW(
        "Spring Meadow", "Fresh greens with a lime glow",
        light = tone(dark = false, window = 0xFFF3FFC4 to 0xFFFFFFFF, glow = 0xFFC6FA5F to 0xFFF3FF99, card = 0xFFFFFFFF to 0xFFF9FEEE,
            input = 0xFFF9FEEE, border = 0xFFDCEBBF, outline = 0xFF7A9160, text = 0xFF16240B, muted = 0xFF475A35, strong = 0xFF467326,
            accent = longArrayOf(0xFFC6FA5F, 0xFF7FBF3F, 0xFF6EA637), onAccent = 0xFF14220A),
        dark = tone(dark = true, window = 0xFF22390F to 0xFF080F03, glow = 0xFF6EA637 to 0xFFC6FA5F, card = 0xFF1C2C10 to 0xFF0F1909,
            input = 0xFF1E2F12, border = 0xFF3F5A28, outline = 0xFF84A35F, text = 0xFFF8FFE8, muted = 0xFFCFDEB8, strong = 0xFFC6FA5F,
            accent = longArrayOf(0xFFC6FA5F, 0xFF7FBF3F, 0xFF6EA637), onAccent = 0xFF14220A)
    ),
    OCEAN(
        "Deep Ocean", "Midnight black, bright blue and aqua",
        light = tone(dark = false, window = 0xFFC4F2F2 to 0xFFF4FCFF, glow = 0xFF66E4F2 to 0xFF36BBD9, card = 0xFFFFFFFF to 0xFFF8FDFE,
            input = 0xFFF7FDFE, border = 0xFFC5E6EE, outline = 0xFF5F8AA0, text = 0xFF00010D, muted = 0xFF35505F, strong = 0xFF0678BF,
            accent = longArrayOf(0xFF66E4F2, 0xFF36BBD9, 0xFF0C7FC7), onAccent = 0xFF00010D),
        dark = tone(dark = true, window = 0xFF05304F to 0xFF00010D, glow = 0xFF0678BF to 0xFF36BBD9, card = 0xFF07253D to 0xFF030D1D,
            input = 0xFF082840, border = 0xFF1C5273, outline = 0xFF4F93B5, text = 0xFFF1FDFF, muted = 0xFFB9DCE6, strong = 0xFF66E4F2,
            accent = longArrayOf(0xFF66E4F2, 0xFF36BBD9, 0xFF0C7FC7), onAccent = 0xFF00010D)
    ),
    AURORA(
        "Aurora", "Mint, sky and lilac, like northern lights",
        light = tone(dark = false, window = 0xFFE2FBF6 to 0xFFF3EDFF, glow = 0xFF8FF0DC to 0xFFC9B2FF, card = 0xFFFFFFFF to 0xFFF2FBFB,
            input = 0xFFF3FBFB, border = 0xFFCDE6E8, outline = 0xFF688A92, text = 0xFF0B2027, muted = 0xFF3C555D, strong = 0xFF00626F,
            accent = longArrayOf(0xFF8DF5D2, 0xFF7FD8F7, 0xFFC3B4FF), onAccent = 0xFF06222A),
        dark = tone(dark = true, window = 0xFF0B2433 to 0xFF0B0A1C, glow = 0xFF0E9E84 to 0xFF8B6BFF, card = 0xFF122A39 to 0xFF0D1B2B,
            input = 0xFF173342, border = 0xFF2F5566, outline = 0xFF6796A8, text = 0xFFF1FDFF, muted = 0xFFC6DCE5, strong = 0xFF7DEBD8,
            accent = longArrayOf(0xFF7DF0CC, 0xFF72D0F2, 0xFFB9A8FF), onAccent = 0xFF06222A)
    ),
    LIME(
        "Carbon Lime", "Electric lime on carbon black or white",
        light = tone(dark = false, window = 0xFFF1F7DC to 0xFFFFFFFF, glow = 0xFFD3F06A to 0xFFB9E8C4, card = 0xFFFFFFFF to 0xFFF7FAEC,
            input = 0xFFF7FAEC, border = 0xFFDDE6C0, outline = 0xFF7B8763, text = 0xFF151A0A, muted = 0xFF4A5238, strong = 0xFF465C00,
            accent = longArrayOf(0xFFDCFA6A, 0xFFC2EC3A, 0xFFA5D61E), onAccent = 0xFF141A02),
        dark = tone(dark = true, window = 0xFF15180F to 0xFF070805, glow = 0xFF9CCB1A to 0xFF2F7A4B, card = 0xFF22261A to 0xFF121510,
            input = 0xFF23281A, border = 0xFF424B30, outline = 0xFF8A9670, text = 0xFFF8FCEB, muted = 0xFFC6CEB3, strong = 0xFFCDF24E,
            accent = longArrayOf(0xFFDCFA6A, 0xFFC2EC3A, 0xFFA5D61E), onAccent = 0xFF141A02)
    ),
    CORAL(
        "Sunset Coral", "Apricot to pink, warm and bright",
        light = tone(dark = false, window = 0xFFFFEBDF to 0xFFFFF6F8, glow = 0xFFFFB38A to 0xFFFF9FC0, card = 0xFFFFFFFF to 0xFFFFF5F0,
            input = 0xFFFFF6F2, border = 0xFFF5D6CA, outline = 0xFFA67969, text = 0xFF2F130D, muted = 0xFF6B463C, strong = 0xFFA83216,
            accent = longArrayOf(0xFFFFC27A, 0xFFFF9470, 0xFFFF86A0), onAccent = 0xFF3A0C08),
        dark = tone(dark = true, window = 0xFF30141A to 0xFF10070B, glow = 0xFFFF6A3D to 0xFFE0357A, card = 0xFF3A1D24 to 0xFF201016,
            input = 0xFF3B1F26, border = 0xFF6B3B44, outline = 0xFFB77E82, text = 0xFFFFF5F1, muted = 0xFFE3C4BF, strong = 0xFFFFB294,
            accent = longArrayOf(0xFFFFC27A, 0xFFFF9470, 0xFFFF86A0), onAccent = 0xFF3A0C08)
    ),
    PEACOCK(
        "Peacock", "Deep teal with a cool glow",
        light = tone(dark = false, window = 0xFFDDF3F5 to 0xFFF4FBF4, glow = 0xFF6FCFD9 to 0xFFA7DDB0, card = 0xFFFFFFFF to 0xFFEFF9FA,
            input = 0xFFF0F9FA, border = 0xFFC7E2E5, outline = 0xFF64878C, text = 0xFF08232A, muted = 0xFF3B565C, strong = 0xFF005F6E,
            accent = longArrayOf(0xFF00485C, 0xFF00687A, 0xFF0F6E68), onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF06262F to 0xFF030D11, glow = 0xFF00A0B4 to 0xFF1E8F6A, card = 0xFF0F303A to 0xFF08191F,
            input = 0xFF12333D, border = 0xFF28545F, outline = 0xFF5C93A0, text = 0xFFEFFCFF, muted = 0xFFB2D0D6, strong = 0xFF74DCE8,
            accent = longArrayOf(0xFF00485C, 0xFF00687A, 0xFF0F6E68), onAccent = 0xFFFFFFFF)
    ),
    BORDEAUX(
        "Bordeaux", "Rich wine red with cream",
        light = tone(dark = false, window = 0xFFF9E8EA to 0xFFFFFAF4, glow = 0xFFE59AA8 to 0xFFEBCB9C, card = 0xFFFFFFFF to 0xFFFCF5F4,
            input = 0xFFFCF6F5, border = 0xFFEBD2D5, outline = 0xFF9C7A80, text = 0xFF2A0D15, muted = 0xFF644650, strong = 0xFF7E1233,
            accent = longArrayOf(0xFF5C0A26, 0xFF8A1538, 0xFFA3244A), onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF2B0913 to 0xFF0E0306, glow = 0xFFB01746 to 0xFF8A5A2B, card = 0xFF361420 to 0xFF1D0A11,
            input = 0xFF381722, border = 0xFF67303F, outline = 0xFFAC7987, text = 0xFFFFF3F5, muted = 0xFFDDBBC3, strong = 0xFFFFB3C2,
            accent = longArrayOf(0xFF5C0A26, 0xFF8A1538, 0xFFA3244A), onAccent = 0xFFFFFFFF)
    ),
    MOCHA(
        "Mocha", "Espresso, caramel and cream",
        light = tone(dark = false, window = 0xFFF4EADF to 0xFFFFFCF7, glow = 0xFFD9B48F to 0xFFE9C9B0, card = 0xFFFFFFFF to 0xFFFAF5EE,
            input = 0xFFFAF5EF, border = 0xFFE6D6C5, outline = 0xFF8F7B69, text = 0xFF25180F, muted = 0xFF5B4839, strong = 0xFF6D401F,
            accent = longArrayOf(0xFF4A2A18, 0xFF6B4028, 0xFF835236), onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF231811 to 0xFF0A0705, glow = 0xFF8A5732 to 0xFF5E4636, card = 0xFF33251B to 0xFF1B130D,
            input = 0xFF35271D, border = 0xFF5C4636, outline = 0xFFA08873, text = 0xFFFFF8F0, muted = 0xFFD8C6B5, strong = 0xFFE9C4A0,
            accent = longArrayOf(0xFFF3DDC4, 0xFFD9B48F, 0xFFBD9068), onAccent = 0xFF2A1709)
    );

    fun colors(isDark: Boolean): AppColors = if (isDark) dark else light

    companion object {
        val DEFAULT = OCEAN
        fun parse(name: String?): AppPalette = entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/** Income, expense and warning colours are the same in every palette, so their meaning never changes. */
private fun tone(
    dark: Boolean, window: Pair<Long, Long>, glow: Pair<Long, Long>, card: Pair<Long, Long>,
    input: Long, border: Long, outline: Long, text: Long, muted: Long, strong: Long, accent: LongArray, onAccent: Long
) = AppColors(
    isDark = dark,
    background = Color(window.first), backgroundEnd = Color(window.second),
    glowA = Color(glow.first), glowB = Color(glow.second),
    card = Color(card.first), cardEnd = Color(card.second),
    inputFill = Color(input), border = Color(border),
    edge = if (dark) Color(0x66FFFFFF) else Color.White, outline = Color(outline),
    sheen = if (dark) 0.07f else 0f,
    text = Color(text), muted = Color(muted), accentText = Color(strong),
    accent = accent.map { Color(it) }, onAccent = Color(onAccent),
    income = if (dark) Color(0xFF4BE8A8) else Color(0xFF005C41),
    expense = if (dark) Color(0xFFFF9DB3) else Color(0xFFA80F38),
    warning = if (dark) Color(0xFFFFD166) else Color(0xFF6E4600)
)
