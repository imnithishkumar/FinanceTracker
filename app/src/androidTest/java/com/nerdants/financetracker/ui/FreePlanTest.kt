package com.nerdants.financetracker.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nerdants.financetracker.Features
import com.nerdants.financetracker.ui.auth.ForgotPasswordScreen
import com.nerdants.financetracker.ui.main.MainMenu
import com.nerdants.financetracker.ui.theme.FinanceTheme
import com.nerdants.financetracker.ui.theme.ThemeController
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** The app runs on the free Firebase plan: nothing that needs Cloud Functions may be offered to the user. */
@RunWith(AndroidJUnit4::class)
class FreePlanTest {
    @get:Rule val rule = createComposeRule()

    private fun show(content: @Composable () -> Unit) = rule.setContent {
        FinanceTheme(ThemeController(ApplicationProvider.getApplicationContext())) { content() }
    }

    @Test fun paidFeaturesAreSwitchedOff() = assertFalse(Features.CLOUD_FUNCTIONS)

    @Test fun forgotPasswordOffersOnlyTheResetLink() {
        show { ForgotPasswordScreen(onDone = {}) }
        rule.onNodeWithText("Send OTP").assertDoesNotExist()
        rule.onNodeWithText("Email me a reset link").performScrollTo().performClick()
        rule.onNodeWithText("Email is required").performScrollTo().assertIsDisplayed()
    }

    @Test fun menuHidesTheMonthlyReport() {
        var signedOut = false
        show { MainMenu(expanded = true, onDismiss = {}, onSettings = {}, onExport = {}, onReport = {}, onSignOut = { signedOut = true }) }
        rule.onNodeWithText("Settings").assertIsDisplayed()
        rule.onNodeWithText("Send monthly report").assertDoesNotExist()
        rule.onNodeWithText("Sign out").performClick()
        assertTrue(signedOut)
    }
}
