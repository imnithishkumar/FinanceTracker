// app/src/main/java/com/nerdants/financetracker/ui/auth/AuthViewModel.kt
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

data class AuthUiState(val loading: Boolean = false, val error: String? = null, val success: Boolean = false)

class AuthViewModel(private val repo: AuthRepository = AuthRepository()) : ViewModel() {
    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun signIn(email: String, password: String) = launchAuth { repo.signIn(email, password) }
    fun signUp(email: String, password: String) = launchAuth { repo.signUp(email, password) }
    fun consumeSuccess() { _state.value = AuthUiState() }

    private fun launchAuth(block: suspend () -> Unit) {
        if (_state.value.loading) return
        _state.value = AuthUiState(loading = true)
        viewModelScope.launch {
            try {
                block()
                _state.value = AuthUiState(success = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.value = AuthUiState(error = e.toFriendlyMessage())
            }
        }
    }
}
