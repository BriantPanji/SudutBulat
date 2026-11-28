package com.sudutcorp.sudutbulat.feature.auth

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sudutcorp.sudutbulat.data.auth.AuthRepository
import com.sudutcorp.sudutbulat.data.model.Role
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ForgotPasswordUiState(
    val isSheetVisible: Boolean = false,
    val email: String = "",
    val isSubmitting: Boolean = false,
    val isEmailSent: Boolean = false,
    val errorMessage: String? = null
)

@Immutable
data class AuthUiState(
    val loginInput: String = "",
    val passwordInput: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val isSuccess: Boolean = false,
    val userRole: Role = Role.OWNER,
    val forgotPassword: ForgotPasswordUiState = ForgotPasswordUiState()
)

class AuthViewModel(
    private val repository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        AuthUiState(userRole = repository.getInitialRole())
    )
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        if (repository.isUserLoggedIn()) {
            repository.fetchCurrentUserRole { role ->
                _uiState.update { it.copy(userRole = role) }
            }
        }
    }

    fun onLoginChanged(value: String) {
        _uiState.update { it.copy(loginInput = value, errorMessage = null) }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { it.copy(passwordInput = value, errorMessage = null) }
    }

    fun login(onSuccess: (Role) -> Unit) {
        val loginText = _uiState.value.loginInput.trim()
        val passwordText = _uiState.value.passwordInput

        if (loginText.isBlank() || passwordText.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Kode Login/Email dan password wajib diisi.") }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }

        repository.loginWithCodeOrEmail(
            login = loginText,
            password = passwordText,
            onSuccess = { role ->
                _uiState.update { it.copy(isLoading = false, isSuccess = true, userRole = role) }
                onSuccess(role)
            },
            onError = { error ->
                _uiState.update { it.copy(isLoading = false, errorMessage = error) }
            }
        )
    }

    fun isUserLoggedIn(): Boolean {
        return repository.isUserLoggedIn()
    }

    fun logout() {
        repository.logout()
        resetState()
    }

    fun resetState() {
        _uiState.update { AuthUiState() }
    }

    fun openForgotPasswordSheet() {
        val prefilledEmail = _uiState.value.loginInput.trim().takeIf { it.contains("@") }.orEmpty()
        _uiState.update {
            it.copy(
                forgotPassword = ForgotPasswordUiState(
                    isSheetVisible = true,
                    email = prefilledEmail
                )
            )
        }
    }

    fun dismissForgotPasswordSheet() {
        if (_uiState.value.forgotPassword.isSubmitting) return
        _uiState.update { it.copy(forgotPassword = ForgotPasswordUiState()) }
    }

    fun onForgotPasswordEmailChanged(value: String) {
        _uiState.update {
            it.copy(
                forgotPassword = it.forgotPassword.copy(
                    email = value,
                    errorMessage = null,
                    isEmailSent = false
                )
            )
        }
    }

    fun submitForgotPassword() {
        val current = _uiState.value.forgotPassword
        if (current.isSubmitting) return
        val email = current.email.trim()
        if (email.isBlank()) {
            _uiState.update {
                it.copy(forgotPassword = it.forgotPassword.copy(errorMessage = "Alamat email wajib diisi."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    forgotPassword = it.forgotPassword.copy(
                        isSubmitting = true,
                        errorMessage = null
                    )
                )
            }
            repository.sendPasswordResetEmail(email)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            forgotPassword = it.forgotPassword.copy(
                                email = email,
                                isSubmitting = false,
                                isEmailSent = true,
                                errorMessage = null
                            )
                        )
                    }
                }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(
                            forgotPassword = it.forgotPassword.copy(
                                isSubmitting = false,
                                isEmailSent = false,
                                errorMessage = e.localizedMessage ?: "Gagal mengirim tautan reset kata sandi."
                            )
                        )
                    }
                }
        }
    }
}
