// app/src/main/java/com/example/financetracker/ui/AppNav.kt
package com.nerdants.financetracker.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.nerdants.financetracker.ui.auth.ForgotPasswordScreen
import com.nerdants.financetracker.ui.auth.LoginScreen
import com.nerdants.financetracker.ui.auth.SignUpScreen
import com.nerdants.financetracker.ui.main.MainScaffold
import com.nerdants.financetracker.ui.main.MainViewModel
import com.google.firebase.auth.FirebaseAuth

private object Route {
    const val LOGIN = "login"
    const val SIGNUP = "signup"
    const val FORGOT = "forgot"
    const val MAIN = "main"
}

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val auth = remember { FirebaseAuth.getInstance() }
    val start = if (auth.currentUser != null) Route.MAIN else Route.LOGIN

    // If the session ends (sign-out, token revoked after password reset elsewhere) go back to login.
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { fa ->
            if (fa.currentUser == null && nav.currentDestination?.route == Route.MAIN) {
                nav.navigate(Route.LOGIN) { popUpTo(0) { inclusive = true } }
            }
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val toMain: () -> Unit = { nav.navigate(Route.MAIN) { popUpTo(0) { inclusive = true } } }

    NavHost(navController = nav, startDestination = start) {
        composable(Route.LOGIN) {
            LoginScreen(
                onLoggedIn = toMain,
                onSignUp = { nav.navigate(Route.SIGNUP) },
                onForgot = { nav.navigate(Route.FORGOT) }
            )
        }
        composable(Route.SIGNUP) {
            SignUpScreen(onSignedUp = toMain, onBack = { nav.popBackStack() })
        }
        composable(Route.FORGOT) {
            ForgotPasswordScreen(onDone = { nav.popBackStack() })
        }
        composable(Route.MAIN) {
            val vm: MainViewModel = viewModel()   // scoped to this back-stack entry, cleared on logout
            MainScaffold(vm = vm, onSignOut = { auth.signOut() })
        }
    }
}
