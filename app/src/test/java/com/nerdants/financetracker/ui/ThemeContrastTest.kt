package com.nerdants.financetracker.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.nerdants.financetracker.ui.design.AccentGradient
import com.nerdants.financetracker.ui.design.AppColors
import com.nerdants.financetracker.ui.design.DarkColors
import com.nerdants.financetracker.ui.design.GLOSS_AT_TEXT
import com.nerdants.financetracker.ui.design.LightColors
import com.nerdants.financetracker.ui.design.OnAccent
import com.nerdants.financetracker.ui.design.TINT
import org.junit.Assert.assertTrue
import org.junit.Test

/** The gloss must never make text hard to read: WCAG AA is 4.5:1 for text and 3:1 for outlines. */
class ThemeContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }
    private fun check(what: String, fg: Color, bg: Color, min: Float) =
        contrast(fg, bg).let { assertTrue("$what is only $it:1", it >= min) }

    @Test fun whiteTextOnGlossyAccent() = AccentGradient.forEach { c ->
        check("white on accent", OnAccent, c, 4.5f)
        check("white on accent with gloss", OnAccent, Color.White.copy(alpha = GLOSS_AT_TEXT).compositeOver(c), 4.5f)
    }

    @Test fun lightTheme() = theme("light", LightColors)
    @Test fun darkTheme() = theme("dark", DarkColors)

    private fun theme(name: String, c: AppColors) {
        val sheen = Color.White.copy(alpha = c.sheen)
        val surfaces = listOf(c.card, c.cardEnd, c.bar, c.barEnd).flatMap { listOf(it, sheen.compositeOver(it)) }
        val texts = mapOf("income" to c.income, "expense" to c.expense, "warning" to c.warning, "accent" to c.accentText)
        for ((t, color) in texts) for (s in surfaces) {
            check("$name $t on surface", color, s, 4.5f)
            if (t != "accent") check("$name $t on its tint", color, color.copy(alpha = TINT).compositeOver(s), 4.5f)
        }
        check("$name outline", c.outline, c.inputFill, 3f)
    }
}
