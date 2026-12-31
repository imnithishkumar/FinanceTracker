package com.nerdants.financetracker.ui

import android.content.Context
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nerdants.financetracker.ui.design.AppPalette
import com.nerdants.financetracker.ui.main.PalettePicker
import com.nerdants.financetracker.ui.theme.FinanceTheme
import com.nerdants.financetracker.ui.theme.ThemeController
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PalettePickerTest {
    @get:Rule val rule = createComposeRule()
    private val ctx: Context = ApplicationProvider.getApplicationContext()

    @Test fun everyPaletteCanBePickedAndTheChoiceIsRemembered() {
        val controller = ThemeController(ctx)
        val before = controller.palette
        try {
            rule.setContent { FinanceTheme(controller) { PalettePicker(controller.palette, controller::updatePalette) } }
            for (p in AppPalette.entries) {
                rule.onNodeWithText(p.label).performClick()
                rule.onNodeWithText(p.label).assertIsSelected()
                assertEquals(p, ThemeController(ctx).palette)
            }
        } finally { controller.updatePalette(before) }
    }
}
