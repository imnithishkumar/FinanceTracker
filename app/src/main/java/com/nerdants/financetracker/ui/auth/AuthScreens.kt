// app/src/main/java/com/example/financetracker/ui/auth/AuthScreens.kt
package com.nerdants.financetracker.ui.auth

import com.nerdants.financetracker.ui.design.*

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nerdants.financetracker.util.Validators

@Composable
fun LoginScreen(
    onLoggedIn: () -> Unit,
    onSignUp: () -> Unit,
    onForgot: () -> Unit,
    vm: AuthViewModel = viewModel()
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.success) { if (state.success) { vm.consumeSuccess(); onLoggedIn() } }

    AuthForm(
        title = "Welcome back", subtitle = "Sign in to track your money",
        actionLabel = "Log in", askConfirm = false, state = state,
        onSubmit = { e, p -> vm.signIn(e, p) }
    ) {
        TextButton(onClick = onForgot) { Text("Forgot password?") }
        TextButton(onClick = onSignUp) { Text("New here? Create an account") }
    }
}

@Composable
fun SignUpScreen(onSignedUp: () -> Unit, onBack: () -> Unit, vm: AuthViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.success) { if (state.success) { vm.consumeSuccess(); onSignedUp() } }

    AuthForm(
        title = "Create account", subtitle = "It takes less than a minute",
        actionLabel = "Sign up", askConfirm = true, state = state,
        onSubmit = { e, p -> vm.signUp(e, p) }
    ) {
        TextButton(onClick = onBack) { Text("Already have an account? Log in") }
    }
}

@Composable
private fun AuthForm(
    title: String,
    subtitle: String,
    actionLabel: String,
    askConfirm: Boolean,
    state: AuthUiState,
    onSubmit: (String, String) -> Unit,
    footer: @Composable ColumnScope.() -> Unit
) {
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var showPw by rememberSaveable { mutableStateOf(false) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    val emailErr = if (submitted) Validators.emailError(email) else null
    val pwErr = if (submitted) Validators.passwordError(password) else null
    val confirmErr = if (submitted && askConfirm) Validators.confirmError(password, confirm) else null

    val launchReady = LocalLaunchReady.current
    LaunchedEffect(Unit) { launchReady() }
    Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Transparent) {
        Column(
            Modifier.systemBarsPadding().imePadding().verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            AppLogo()
            Text(title, style = MaterialTheme.typography.headlineMedium)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))

            AppCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

            AppTextField(
                value = email, onValueChange = { email = it }, singleLine = true,
                label = { Text("Email") }, isError = emailErr != null,
                supportingText = emailErr?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                modifier = Modifier.fillMaxWidth()
            )
            AppTextField(
                value = password, onValueChange = { password = it }, singleLine = true,
                label = { Text("Password") }, isError = pwErr != null,
                supportingText = pwErr?.let { { Text(it) } },
                visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = { TextButton(onClick = { showPw = !showPw }) { Text(if (showPw) "Hide" else "Show") } },
                modifier = Modifier.fillMaxWidth()
            )
            if (askConfirm) {
                AppTextField(
                    value = confirm, onValueChange = { confirm = it }, singleLine = true,
                    label = { Text("Confirm password") }, isError = confirmErr != null,
                    supportingText = confirmErr?.let { { Text(it) } },
                    visualTransformation = if (showPw) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            state.error?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            AppButton(
                onClick = {
                    submitted = true
                    val ok = Validators.emailError(email) == null &&
                        Validators.passwordError(password) == null &&
                        (!askConfirm || Validators.confirmError(password, confirm) == null)
                    if (ok) onSubmit(email, password)
                },
                enabled = !state.loading,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                if (state.loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = LocalContentColor.current)
                else Text(actionLabel)
            }
            footer()
            }
            }
        }
    }
}
