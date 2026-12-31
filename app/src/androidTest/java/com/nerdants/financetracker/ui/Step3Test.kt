package com.nerdants.financetracker.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nerdants.financetracker.ui.capture.CategoryPicker
import com.nerdants.financetracker.ui.main.ExportDialog
import com.nerdants.financetracker.ui.theme.FinanceTheme
import com.nerdants.financetracker.ui.theme.ThemeController
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Step3Test {
    @get:Rule val rule = createComposeRule()

    private fun show(content: @Composable () -> Unit) = rule.setContent {
        FinanceTheme(ThemeController(ApplicationProvider.getApplicationContext())) { content() }
    }

    @Test fun oneTapPicksACategory() {
        var picked by mutableStateOf("")
        show { CategoryPicker(listOf("Food", "Rent"), listOf("Food", "Rent", "Pets"), picked, { picked = it }, {}, isError = false) }
        rule.onNodeWithText("Food").assertIsNotSelected().performClick()
        rule.onNodeWithText("Food").assertIsSelected()
        rule.onNodeWithText("Rent").assertIsNotSelected()
        assertEquals("Food", picked)
    }

    @Test fun moreOpensTheFullListAndARareCategoryStaysVisible() {
        show { CategoryPicker(listOf("Food"), listOf("Food", "Pets"), "Pets", {}, {}, isError = false) }
        rule.onNodeWithText("Pets").assertIsSelected()
        rule.onNodeWithText("More…").performClick()
        rule.onNodeWithText("All categories").assertIsDisplayed()
    }

    @Test fun exportSharesThePeriodShown() {
        var shared = 0
        show { ExportDialog("1 Dec 2026 – 31 Dec 2026", 3, { shared++ }, {}, {}) }
        rule.onNodeWithText("1 Dec 2026 – 31 Dec 2026").assertIsDisplayed()
        rule.onNodeWithText("Share CSV").performClick()
        assertEquals(1, shared)
    }

    @Test fun anEmptyPeriodCannotBeExported() {
        var shared = 0
        show { ExportDialog("Jan", 0, { shared++ }, { shared++ }, {}) }
        rule.onNodeWithText("Share CSV").performClick()
        assertEquals(0, shared)
    }
}
