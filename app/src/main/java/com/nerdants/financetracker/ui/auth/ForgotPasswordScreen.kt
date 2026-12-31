// app/src/main/java/com/example/financetracker/ui/auth/ForgotPasswordScreen.kt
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.nerdants.financetracker.Features
import com.nerdants.financetracker.util.Validators

@Composable
fun ForgotPasswordScreen(onDone: () -> Unit, vm: ForgotPasswordViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var otp by rememberSaveable { mutableStateOf("") }
    var pw by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize(), color = androidx.compose.ui.graphics.Color.Transparent) {
        Column(
            Modifier.systemBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Reset password", style = MaterialTheme.typography.headlineMedium)

            AppCard(Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            when (state.step) {
                ForgotStep.EMAIL -> {
                    val err = if (submitted) Validators.emailError(email) else null
                    Text("Enter your registered email and we'll send you " + (if (Features.CLOUD_FUNCTIONS) "a 6-digit code." else "a link to set a new password."))
                    AppTextField(
                        value = email, onValueChange = { email = it }, singleLine = true,
                        label = { Text("Email") }, isError = err != null,
                        supportingText = { err?.let { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Message(state)
                    val sendLink = { submitted = true; if (Validators.emailError(email) == null) vm.sendResetLink(email) }
                    if (Features.CLOUD_FUNCTIONS) {
                        AppButton(
                            onClick = { submitted = true; if (Validators.emailError(email) == null) vm.requestOtp(email) },
                            enabled = !state.loading, modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Busy(state.loading, "Send OTP") }
                        AppOutlinedButton(
                            onClick = sendLink, enabled = !state.loading, modifier = Modifier.fillMaxWidth()
                        ) { Text("Email me a reset link instead") }
                    } else {
                        AppButton(
                            onClick = sendLink, enabled = !state.loading, modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) { Busy(state.loading, "Email me a reset link") }
                    }
                }

                ForgotStep.OTP -> {
                    val otpErr = if (submitted) Validators.otpError(otp) else null
                    val pwErr = if (submitted) Validators.passwordError(pw) else null
                    val cErr = if (submitted) Validators.confirmError(pw, confirm) else null
                    Message(state)
                    AppTextField(
                        value = otp, onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) otp = it },
                        singleLine = true, label = { Text("6-digit code") }, isError = otpErr != null,
                        supportingText = { otpErr?.let { Text(it) } },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppTextField(
                        value = pw, onValueChange = { pw = it }, singleLine = true,
                        label = { Text("New password") }, isError = pwErr != null,
                        supportingText = { pwErr?.let { Text(it) } },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppTextField(
                        value = confirm, onValueChange = { confirm = it }, singleLine = true,
                        label = { Text("Confirm new password") }, isError = cErr != null,
                        supportingText = { cErr?.let { Text(it) } },
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    AppButton(
                        onClick = {
                            submitted = true
                            if (Validators.otpError(otp) == null && Validators.passwordError(pw) == null &&
                                Validators.confirmError(pw, confirm) == null) vm.resetPassword(otp, pw)
                        },
                        enabled = !state.loading, modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Busy(state.loading, "Reset password") }
                    TextButton(onClick = { vm.resendOtp() }, enabled = !state.loading) { Text("Resend code") }
                }

                ForgotStep.DONE -> {
                    Message(state)
                    AppButton(onClick = onDone, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text("Back to login") }
                }
            }

            if (state.step != ForgotStep.DONE) TextButton(onClick = onDone) { Text("Cancel") }
            }
            }
        }
    }
}

@Composable
private fun Message(state: ForgotUiState) {
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    state.info?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
}

@Composable
private fun Busy(loading: Boolean, label: String) {
    if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = LocalContentColor.current) else Text(label)
}
