package com.nerdants.financetracker.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.nerdants.financetracker.ui.design.AppColors
import com.nerdants.financetracker.ui.design.AppPalette
import com.nerdants.financetracker.ui.design.GLOSS_AT_TEXT
import com.nerdants.financetracker.ui.design.TINT
import com.nerdants.financetracker.ui.theme.schemeOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every palette, light and dark: WCAG AA is 4.5:1 for text and 3:1 for outlines, gloss included. */
class ThemeContrastTest {
    private fun contrast(a: Color, b: Color): Float {
        val (hi, lo) = listOf(a.luminance(), b.luminance()).sortedDescending()
        return (hi + 0.05f) / (lo + 0.05f)
    }
    private fun check(what: String, fg: Color, bg: Color, min: Float = 4.5f) =
        contrast(fg, bg).let { assertTrue("$what is only $it:1", it >= min) }

    private fun everyTone(block: (String, AppColors) -> Unit) = AppPalette.entries.forEach { p ->
        assertTrue(!p.light.isDark && p.dark.isDark)
        block("${p.label} light", p.light); block("${p.label} dark", p.dark)
    }

    private fun AppColors.surfaces() = listOf(card, cardEnd).flatMap { listOf(it, Color.White.copy(alpha = sheen).compositeOver(it)) }

    @Test fun textOnGlossyAccent() = everyTone { name, c ->
        c.accent.forEach {
            check("$name text on accent", c.onAccent, it)
            check("$name text on glossy accent", c.onAccent, Color.White.copy(alpha = GLOSS_AT_TEXT).compositeOver(it))
        }
    }

    @Test fun textOnCards() = everyTone { name, c ->
        for (s in c.surfaces()) {
            check("$name text", c.text, s); check("$name muted", c.muted, s); check("$name accent", c.accentText, s)
            for ((k, v) in mapOf("income" to c.income, "expense" to c.expense, "warning" to c.warning)) {
                val tinted = v.copy(alpha = TINT).compositeOver(s)
                check("$name $k", v, s); check("$name $k on its tint", v, tinted); check("$name muted on $k tint", c.muted, tinted)
            }
        }
    }

    @Test fun textOnTheBackdrop() = everyTone { name, c ->
        for (b in listOf(c.background, c.backgroundEnd, c.glowA.copy(alpha = 0.38f).compositeOver(c.background), c.glowB.copy(alpha = 0.24f).compositeOver(c.background))) {
            check("$name text on backdrop", c.text, b); check("$name muted on backdrop", c.muted, b)
        }
        check("$name outline", c.outline, c.inputFill, 3f)
    }

    @Test fun materialComponents() = everyTone { name, c ->
        val s = schemeOf(c)
        check("$name onPrimary", s.onPrimary, s.primary); check("$name onError", s.onError, s.error)
        check("$name onPrimaryContainer", s.onPrimaryContainer, s.primaryContainer)
        check("$name onSurfaceVariant", s.onSurfaceVariant, s.surfaceVariant)
    }

    @Test fun anUnknownSavedPaletteFallsBackToTheDefault() {
        assertEquals(AppPalette.DEFAULT, AppPalette.parse(null))
        assertEquals(AppPalette.DEFAULT, AppPalette.parse("VIOLET"))  // removed palette
        assertEquals(AppPalette.MOCHA, AppPalette.parse("MOCHA"))
    }
}
