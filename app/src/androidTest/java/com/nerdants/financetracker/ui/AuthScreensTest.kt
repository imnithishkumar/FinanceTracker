package com.nerdants.financetracker.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.nerdants.financetracker.ui.auth.LoginScreen
import com.nerdants.financetracker.ui.auth.SignUpScreen
import com.nerdants.financetracker.ui.theme.FinanceTheme
import com.nerdants.financetracker.ui.theme.ThemeController
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Drives the real screens like a user would. Only invalid input is submitted, so nothing is sent to Firebase. */
@RunWith(AndroidJUnit4::class)
class AuthScreensTest {
    @get:Rule val rule = createComposeRule()

    private fun type(label: String, text: String) =
        rule.onNode(hasSetTextAction() and hasText(label)).performScrollTo().performTextInput(text)
    private fun tap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()
    private fun sees(text: String) = rule.onNodeWithText(text).performScrollTo().assertIsDisplayed()

    private fun login(onSignUp: () -> Unit = {}, onForgot: () -> Unit = {}) = rule.setContent {
        FinanceTheme(ThemeController(ApplicationProvider.getApplicationContext())) {
            LoginScreen(onLoggedIn = {}, onSignUp = onSignUp, onForgot = onForgot)
        }
    }

    @Test fun emptyLoginShowsBothErrors() {
        login()
        tap("Log in")
        sees("Email is required")
        sees("Password is required")
    }

    @Test fun badEmailAndShortPasswordAreRejected() {
        login()
        type("Email", "not-an-email")
        type("Password", "123")
        tap("Log in")
        sees("Enter a valid email address")
        sees("Password must be at least 6 characters")
    }

    @Test fun linksOpenSignUpAndForgotPassword() {
        var signUp = false
        var forgot = false
        login(onSignUp = { signUp = true }, onForgot = { forgot = true })
        tap("Forgot password?")
        tap("New here? Create an account")
        assertTrue(signUp && forgot)
    }

    @Test fun signUpRejectsDifferentPasswords() {
        rule.setContent {
            FinanceTheme(ThemeController(ApplicationProvider.getApplicationContext())) { SignUpScreen(onSignedUp = {}, onBack = {}) }
        }
        type("Email", "qa@example.com")
        type("Password", "secret1")
        type("Confirm password", "secret2")
        tap("Sign up")
        sees("Passwords do not match")
    }
}
