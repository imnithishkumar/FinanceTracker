// app/src/main/java/com/nerdants/financetracker/ui/auth/ForgotPasswordViewModel.kt
package com.nerdants.financetracker.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nerdants.financetracker.data.repository.AuthRepository
import com.nerdants.financetracker.util.toFriendlyMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ForgotStep { EMAIL, OTP, DONE }

data class ForgotUiState(
    val step: ForgotStep = ForgotStep.EMAIL,
    val email: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val info: String? = null
)

class ForgotPasswordViewModel(private val repo: AuthRepository = AuthRepository()) : ViewModel() {
    private val _state = MutableStateFlow(ForgotUiState())
    val state: StateFlow<ForgotUiState> = _state.asStateFlow()

    /** Step 1: Cloud Function generates + emails the OTP (Blaze plan). */
    fun requestOtp(email: String) = run(
        onOk = { it.copy(step = ForgotStep.OTP, email = email.trim(), info = "If an account exists for this email, a 6-digit code was sent. It expires in 10 minutes.") }
    ) { repo.requestOtp(email) }

    fun resendOtp() = run(onOk = { it.copy(info = "A new code was requested (if the account exists).") }) { repo.requestOtp(_state.value.email) }

    /** Step 2: verify OTP + set new password. */
    fun resetPassword(otp: String, newPassword: String) = run(
        onOk = { it.copy(step = ForgotStep.DONE, info = "Password updated. You can now log in.") }
    ) { repo.resetWithOtp(_state.value.email, otp, newPassword) }

    /** Free-plan fallback: Firebase's built-in reset link. */
    fun sendResetLink(email: String) = run(
        onOk = { it.copy(step = ForgotStep.DONE, email = email.trim(), info = "If an account exists, a reset link was emailed. Open it, set a new password, then log in.") }
    ) { repo.sendResetLink(email) }

    private fun run(onOk: (ForgotUiState) -> ForgotUiState, block: suspend () -> Unit) {
        if (_state.value.loading) return
        _state.value = _state.value.copy(loading = true, error = null, info = null)
        viewModelScope.launch {
            try {
                block()
                _state.value = onOk(_state.value).copy(loading = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = _state.value.copy(loading = false, error = e.toFriendlyMessage())
            }
        }
    }
}
