package com.nerdants.financetracker.ui

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nerdants.financetracker.ui.design.GlassSections
import com.nerdants.financetracker.ui.theme.FinanceTheme
import com.nerdants.financetracker.ui.theme.ThemeController
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GlassSectionsTest {
    @get:Rule val rule = createComposeRule()
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val labels = listOf("Accounts", "Goals", "Recurring", "Import")

    private fun show(start: Int) {
        var selected by mutableIntStateOf(start)
        rule.setContent {
            FinanceTheme(ThemeController(ctx)) { Box(Modifier.width(220.dp)) { GlassSections(labels, selected, { selected = it }) } }
        }
    }

    @Test fun theSelectedSectionIsInViewEvenWhenTheStripIsTooNarrow() {
        show(labels.lastIndex)
        rule.onNodeWithText("Import").assertIsSelected().assertIsDisplayed()
        rule.onNodeWithText("Accounts").assertIsNotDisplayed()
    }

    @Test fun aTapSelectsASection() {
        show(0)
        rule.onNodeWithText("Goals").performClick()
        rule.onNodeWithText("Goals").assertIsSelected()
        rule.onNodeWithText("Accounts").assertIsNotSelected()
    }
}
