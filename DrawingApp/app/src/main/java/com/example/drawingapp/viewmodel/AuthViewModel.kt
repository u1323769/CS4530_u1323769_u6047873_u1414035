/**
 * File:         AuthViewModel.kt
 * Owner:        Caroline
 * Phase:        4
 *
 * Runs the sign-in screen: holds what the user typed, calls AuthRepository,
 * and tells the screen when sign-in worked or failed.
 */
package com.example.drawingapp.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.drawingapp.data.AuthRepository
import com.example.drawingapp.data.AuthUser
import com.example.drawingapp.data.FirebaseAuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val email: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null
)

class AuthViewModel(private val authRepository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    /** The signed-in user (null = signed out). */
    val currentUser: StateFlow<AuthUser?> = authRepository.currentUser

    fun onEmailChange(email: String) {
        _uiState.update { it.copy(email = email, errorMessage = null) }
    }

    fun onPasswordChange(password: String) {
        _uiState.update { it.copy(password = password, errorMessage = null) }
    }

    fun signIn() = submit(isSignUp = false)

    fun signUp() = submit(isSignUp = true)

    fun signOut() {
        authRepository.signOut()
        _uiState.value = AuthUiState()
    }

    private fun submit(isSignUp: Boolean) {
        val state = _uiState.value
        if (state.isLoading) return   // ignore double taps

        val problem = validate(state.email, state.password, isSignUp)
        if (problem != null) {
            _uiState.update { it.copy(errorMessage = problem) }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        viewModelScope.launch {
            val email = state.email.trim()
            val result = if (isSignUp) authRepository.signUp(email, state.password)
                         else authRepository.signIn(email, state.password)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    password = if (result.isSuccess) "" else it.password,
                    errorMessage = result.exceptionOrNull()?.let { e ->
                        e.message ?: "Something went wrong. Try again."
                    }
                )
            }
        }
    }

    companion object {
        const val MIN_PASSWORD_LENGTH = 6   // Firebase's minimum

        private val EMAIL_PATTERN = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

        fun validate(email: String, password: String, isSignUp: Boolean): String? = when {
            email.isBlank() -> "Enter your email."
            !EMAIL_PATTERN.matches(email.trim()) -> "Enter a valid email address."
            password.isEmpty() -> "Enter your password."
            isSignUp && password.length < MIN_PASSWORD_LENGTH ->
                "Password must be at least $MIN_PASSWORD_LENGTH characters."
            else -> null
        }

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { AuthViewModel(FirebaseAuthRepository.getInstance()) }
        }
    }
}
