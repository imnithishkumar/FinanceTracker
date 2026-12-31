// app/src/main/java/com/nerdants/financetracker/ui/design/Palettes.kt
package com.nerdants.financetracker.ui.design

import androidx.compose.ui.graphics.Color

/**
 * Colour themes the user can pick in Settings, each with a light and a dark version.
 * To add one, add an entry here: ThemeContrastTest then checks that all its text stays readable.
 */
enum class AppPalette(val label: String, val description: String, val light: AppColors, val dark: AppColors) {
    VIOLET(
        "Royal Violet", "Violet to magenta",
        light = tone(dark = false, window = 0xFFEFE7FF to 0xFFE6F1FF, glow = 0xFFB79BFF to 0xFFFF9BD2, card = 0xFFFFFFFF to 0xFFF6F1FF,
            input = 0xFFF6F1FF, border = 0xFFDDD2F7, outline = 0xFF8478A8, text = 0xFF1A1130, muted = 0xFF504A68, strong = 0xFF5024DC,
            accent = longArrayOf(0xFF5B2EF0, 0xFF8E24D8, 0xFFB5179E), onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF1B1040 to 0xFF0C0820, glow = 0xFF7A2BFF to 0xFFE0218A, card = 0xFF2B2150 to 0xFF1A1436,
            input = 0xFF2A2152, border = 0xFF463A78, outline = 0xFF8577BC, text = 0xFFF7F4FF, muted = 0xFFCDC5E6, strong = 0xFFC4B6FF,
            accent = longArrayOf(0xFF5B2EF0, 0xFF8E24D8, 0xFFB5179E), onAccent = 0xFFFFFFFF)
    ),
    GOLD(
        "Black Gold", "Polished gold on black or ivory",
        light = tone(dark = false, window = 0xFFFBF3DF to 0xFFFFFDF7, glow = 0xFFF0CF7E to 0xFFE8B7A0, card = 0xFFFFFFFF to 0xFFFDF8EC,
            input = 0xFFFDF8EC, border = 0xFFEBDCB6, outline = 0xFF93804F, text = 0xFF231A06, muted = 0xFF5E5231, strong = 0xFF775200,
            accent = longArrayOf(0xFFF3D98B, 0xFFDDB04A, 0xFFC8952B), onAccent = 0xFF241A03),
        dark = tone(dark = true, window = 0xFF1D170A to 0xFF080705, glow = 0xFFB8862B to 0xFF7A4A1E, card = 0xFF2C2614 to 0xFF171309,
            input = 0xFF2A2413, border = 0xFF574A25, outline = 0xFF9C8650, text = 0xFFFFF9EA, muted = 0xFFD3C7A4, strong = 0xFFF2CF75,
            accent = longArrayOf(0xFFF6DF9A, 0xFFDDB04A, 0xFFB98524), onAccent = 0xFF241A03)
    ),
    EMERALD(
        "Emerald", "Deep green with a warm gold glow",
        light = tone(dark = false, window = 0xFFE3F5EC to 0xFFFFF8E6, glow = 0xFF6FD9AE to 0xFFF2CF7A, card = 0xFFFFFFFF to 0xFFF0FAF5,
            input = 0xFFF1FAF6, border = 0xFFCBE6DA, outline = 0xFF6B8A7D, text = 0xFF0C241B, muted = 0xFF435C51, strong = 0xFF00694A,
            accent = longArrayOf(0xFF00523B, 0xFF00694B, 0xFF006C66), onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF07291F to 0xFF03110D, glow = 0xFF00A877 to 0xFFD9A63A, card = 0xFF0E2F25 to 0xFF08201A,
            input = 0xFF14382C, border = 0xFF2A5C4A, outline = 0xFF5F9A84, text = 0xFFF1FFF9, muted = 0xFFB5D3C6, strong = 0xFF6FE3B6,
            accent = longArrayOf(0xFF00523B, 0xFF00694B, 0xFF006C66), onAccent = 0xFFFFFFFF)
    ),
    SAPPHIRE(
        "Sapphire", "Midnight blue",
        light = tone(dark = false, window = 0xFFE1ECFF to 0xFFEEF9FF, glow = 0xFF86B4FF to 0xFF7FE0F5, card = 0xFFFFFFFF to 0xFFEFF5FF,
            input = 0xFFF1F6FF, border = 0xFFCBDCF7, outline = 0xFF6A7FA6, text = 0xFF0B1B36, muted = 0xFF43536F, strong = 0xFF0B4FC4,
            accent = longArrayOf(0xFF0B2F9E, 0xFF1450D2, 0xFF0A62AA), onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF0A1C46 to 0xFF040A1A, glow = 0xFF1E6BFF to 0xFF00B4D8, card = 0xFF15295A to 0xFF0C1838,
            input = 0xFF152857, border = 0xFF2C4784, outline = 0xFF6483C4, text = 0xFFF3F7FF, muted = 0xFFB7C6E6, strong = 0xFF9CC2FF,
            accent = longArrayOf(0xFF0B2F9E, 0xFF1450D2, 0xFF0A62AA), onAccent = 0xFFFFFFFF)
    ),
    ROSE(
        "Rose Gold", "Metallic rose on wine or blush",
        light = tone(dark = false, window = 0xFFFDECEA to 0xFFFFF7F1, glow = 0xFFF5B5B0 to 0xFFF3C99B, card = 0xFFFFFFFF to 0xFFFFF4F2,
            input = 0xFFFFF5F3, border = 0xFFF1D3CE, outline = 0xFFA5787A, text = 0xFF2E1216, muted = 0xFF6A4A4D, strong = 0xFF9A3149,
            accent = longArrayOf(0xFFF7CFC2, 0xFFE3A092, 0xFFD08682), onAccent = 0xFF3A0F18),
        dark = tone(dark = true, window = 0xFF2C141B to 0xFF10070A, glow = 0xFFC4566A to 0xFFC98A5A, card = 0xFF3A1E26 to 0xFF221117,
            input = 0xFF3E212A, border = 0xFF6E414C, outline = 0xFFB07F88, text = 0xFFFFF4F3, muted = 0xFFDDBDC0, strong = 0xFFF5B7AE,
            accent = longArrayOf(0xFFF8D3C6, 0xFFE3A092, 0xFFCC7F7E), onAccent = 0xFF3A0F18)
    ),
    PLATINUM(
        "Platinum", "Graphite and brushed silver",
        light = tone(dark = false, window = 0xFFE9EDF3 to 0xFFF8FAFC, glow = 0xFFB9C6D8 to 0xFFD6CDE6, card = 0xFFFFFFFF to 0xFFF3F6FA,
            input = 0xFFF4F6FA, border = 0xFFD3DBE6, outline = 0xFF75818F, text = 0xFF141A22, muted = 0xFF4A5563, strong = 0xFF34465E,
            accent = longArrayOf(0xFF232E3D, 0xFF3B4C63, 0xFF4A5D76), onAccent = 0xFFFFFFFF),
        dark = tone(dark = true, window = 0xFF1A2029 to 0xFF07090C, glow = 0xFF5D7391 to 0xFF6B5E86, card = 0xFF232A35 to 0xFF141920,
            input = 0xFF28303B, border = 0xFF4A5667, outline = 0xFF8593A6, text = 0xFFF6F9FC, muted = 0xFFBFC9D6, strong = 0xFFD5E0EE,
            accent = longArrayOf(0xFFF2F6FB, 0xFFC3CEDC, 0xFF9DABBD), onAccent = 0xFF141A22)
    );

    fun colors(isDark: Boolean): AppColors = if (isDark) dark else light

    companion object {
        val DEFAULT = VIOLET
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
