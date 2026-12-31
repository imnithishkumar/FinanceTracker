package com.nerdants.financetracker.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nerdants.financetracker.ui.habits.HabitStyle
import com.nerdants.financetracker.ui.main.LoadGate
import com.nerdants.financetracker.ui.main.MainHeader
import com.nerdants.financetracker.ui.main.SignOutDialog
import com.nerdants.financetracker.ui.theme.FinanceTheme
import com.nerdants.financetracker.ui.theme.ThemeController
import com.nerdants.financetracker.util.LoadState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainHeaderTest {
    @get:Rule val rule = createComposeRule()

    private fun show(content: @Composable () -> Unit) = rule.setContent {
        FinanceTheme(ThemeController(ApplicationProvider.getApplicationContext())) { content() }
    }

    @Test fun theBalanceIsShownWhenReady() {
        show { MainHeader(47700.0, LoadState.READY) {} }
        rule.onNodeWithText("₹47,700", substring = true).assertIsDisplayed()
    }

    @Test fun loadingNeverLooksLikeZero() {
        show { MainHeader(0.0, LoadState.LOADING) {} }
        rule.onNodeWithText("₹0", substring = true).assertDoesNotExist()
        rule.onNodeWithText("Loading…", substring = true).assertIsDisplayed()
    }

    @Test fun aFailedLoadHidesTheScreenAndOffersRetry() {
        var retries = 0
        show { LoadGate(LoadState.ERROR, { retries++ }) { Text("₹0") } }
        rule.onNodeWithText("₹0").assertDoesNotExist()
        rule.onNodeWithText("Try again").performClick()
        assertEquals(1, retries)
    }

    @Test fun signOutNeedsConfirmation() {
        var signedOut = false; var dismissed = false
        show { SignOutDialog(onDismiss = { dismissed = true }, onConfirm = { signedOut = true }) }
        rule.onNodeWithText("Cancel").performClick()
        assertEquals(listOf(true, false), listOf(dismissed, signedOut))
        rule.onNodeWithText("Sign out").performClick()
        assertEquals(true, signedOut)
    }

    @Test fun noHabitIconLooksLikeATick() {
        assertFalse(Icons.Default.CheckCircle in HabitStyle.icons.values)
        assertEquals(HabitStyle.DEFAULT_ICON, HabitStyle.iconKey("check"))
    }
}
