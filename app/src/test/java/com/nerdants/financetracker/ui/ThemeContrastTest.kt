package com.nerdants.financetracker.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.nerdants.financetracker.ui.design.AppColors
import com.nerdants.financetracker.ui.design.AppPalette
import com.nerdants.financetracker.ui.theme.schemeOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Every palette, light and dark: WCAG AA is 4.5:1 for text and 3:1 for outlines. */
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

    @Test fun textOnTheAccent() = everyTone { name, c -> check("$name text on accent", c.onAccent, c.accent) }

    /** The window colour and each light: everything else behind the glass is a mix of these. */
    private fun AppColors.behind() = lights + background
    private fun AppColors.glasses(behind: Color) =
        listOf(glassTop, glassBottom).map { it.compositeOver(behind) }.flatMap { listOf(it, sheen.compositeOver(it)) }

    @Test fun textOnGlassOverEveryLight() = everyTone { name, c ->
        for (b in c.behind()) for (s in c.glasses(b)) {
            check("$name text", c.text, s); check("$name muted", c.muted, s); check("$name accent", c.accentText, s)
            for ((k, v) in mapOf("income" to c.income, "expense" to c.expense, "warning" to c.warning)) {
                val tinted = v.copy(alpha = c.tintShare).compositeOver(s)
                check("$name $k", v, s); check("$name $k on its tint", v, tinted); check("$name muted on $k tint", c.muted, tinted)
            }
            val field = c.inputFill.compositeOver(s)
            check("$name text in a field", c.text, field); check("$name label in a field", c.muted, field)
            check("$name field outline", c.outline, field, 3f)
        }
    }

    @Test fun textDirectlyOnTheLights() = everyTone { name, c ->
        for (b in c.behind()) {
            check("$name text", c.text, b); check("$name muted", c.muted, b); check("$name accent", c.accentText, b)
            check("$name chip outline", c.outline, c.inputFill.compositeOver(b), 3f)
        }
    }

    /** Dialogs and menus can lie over anything, so the worst cases are black and white. */
    @Test fun textOnThickGlassOverAnything() = everyTone { name, c ->
        for (b in listOf(Color.Black, Color.White)) c.panel.compositeOver(b).let {
            check("$name text on a panel", c.text, it); check("$name muted on a panel", c.muted, it); check("$name accent on a panel", c.accentText, it)
        }
    }

    /** The tab bar blurs what is behind it, so that is a mix of glass and lights. */
    @Test fun tabLabels() = everyTone { name, c ->
        for (b in c.behind()) for (s in c.glasses(b) + b) {
            val bar = c.bar.compositeOver(s)
            check("$name tab", c.text, bar); check("$name selected tab", c.accentText, c.drop.compositeOver(bar))
        }
        // The section strip is a piece of glass itself, so its drop never lies straight on a light.
        for (b in c.behind()) for (s in c.glasses(b)) check("$name selected section", c.accentText, c.drop.compositeOver(s))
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
