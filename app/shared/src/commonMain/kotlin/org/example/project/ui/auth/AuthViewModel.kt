package org.example.project.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.example.project.data.ApiResult
import org.example.project.data.AuthRepository
import org.example.project.dto.ApiError
import org.example.project.dto.BootstrapRequest
import org.example.project.dto.ChangePasswordRequest
import org.example.project.dto.LoginRequest

class AuthViewModel(private val repository: AuthRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState(isLoading = true))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        checkSession()
    }

    fun checkSession() {
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val result = repository.me()
            _uiState.value = when (result) {
                is ApiResult.Success -> AuthUiState(
                    currentUser = result.data.user,
                    permissions = result.data.user.permissions.toSet(),
                    isLoading = false,
                    error = null
                )
                is ApiResult.Error -> AuthUiState(
                    currentUser = null,
                    permissions = emptySet(),
                    isLoading = false,
                    error = if (result.statusCode == 401) null else result.error
                )
            }
            if (_uiState.value.currentUser == null) loadBootstrapStatus()
        }
    }

    private suspend fun loadBootstrapStatus() {
        val required = (repository.bootstrapStatus() as? ApiResult.Success)?.data?.required ?: false
        _uiState.value = _uiState.value.copy(bootstrapRequired = required)
    }

    fun login(login: String, password: String, rememberMe: Boolean = false) {
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val result = repository.login(LoginRequest(login, password, rememberMe))
            _uiState.value = when (result) {
                is ApiResult.Success -> AuthUiState(
                    currentUser = result.data.user,
                    permissions = result.data.user.permissions.toSet(),
                    isLoading = false,
                    error = null
                )
                is ApiResult.Error -> _uiState.value.copy(
                    isLoading = false,
                    error = result.error
                )
            }
        }
    }

    fun logout() {
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            repository.logout()
            _uiState.value = AuthUiState(currentUser = null, permissions = emptySet(), isLoading = false, error = null)
        }
    }

    fun bootstrap(login: String, password: String, fullName: String) {
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        viewModelScope.launch {
            val result = repository.bootstrap(
                BootstrapRequest(login, password, fullName)
            )
            _uiState.value = when (result) {
                is ApiResult.Success -> AuthUiState(
                    currentUser = result.data.user,
                    permissions = result.data.user.permissions.toSet(),
                    isLoading = false,
                    error = null
                )
                is ApiResult.Error -> _uiState.value.copy(
                    isLoading = false,
                    error = result.error
                )
            }
        }
    }

    fun dismissError() {
        _uiState.value = _uiState.value.copy(error = null, passwordChangeError = null, passwordChangeSuccess = false)
    }

    fun changePassword(currentPassword: String, newPassword: String, confirmPassword: String) {
        when {
            currentPassword.isBlank() -> {
                _uiState.value = _uiState.value.copy(
                    passwordChangeError = ApiError("VALIDATION_ERROR", "Введите текущий пароль")
                )
                return
            }
            newPassword.length < 6 -> {
                _uiState.value = _uiState.value.copy(
                    passwordChangeError = ApiError("VALIDATION_ERROR", "Новый пароль должен быть не короче 6 символов")
                )
                return
            }
            newPassword != confirmPassword -> {
                _uiState.value = _uiState.value.copy(
                    passwordChangeError = ApiError("VALIDATION_ERROR", "Новый пароль и подтверждение не совпадают")
                )
                return
            }
        }
        _uiState.value = _uiState.value.copy(
            passwordChangeLoading = true,
            passwordChangeError = null,
            passwordChangeSuccess = false
        )
        viewModelScope.launch {
            when (val result = repository.changePassword(ChangePasswordRequest(currentPassword, newPassword))) {
                is ApiResult.Success -> _uiState.value = AuthUiState(
                    currentUser = null,
                    permissions = emptySet(),
                    isLoading = false,
                    passwordChangeSuccess = true
                )
                is ApiResult.Error -> _uiState.value = _uiState.value.copy(
                    passwordChangeLoading = false,
                    passwordChangeError = result.error
                )
            }
        }
    }

    fun clearPasswordChangeState() {
        _uiState.value = _uiState.value.copy(
            passwordChangeError = null,
            passwordChangeSuccess = false
        )
    }
}
