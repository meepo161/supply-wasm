package org.supply.iam.api

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class UserDto(
    val id: String,
    val login: String,
    val fullName: String,
    val email: String? = null,
    val departmentId: String? = null,
    val active: Boolean = true,
    val createdAt: String? = null,
    val version: String = "0",
    val permissions: List<String> = emptyList(),
    val roleIds: List<String> = emptyList()
)

data class BootstrapStatusDto(
    val required: Boolean
)

data class BootstrapRequest(
    @field:NotBlank(message = "Логин обязателен")
    @field:Size(min = 3, max = 64, message = "Логин должен содержать от 3 до 64 символов")
    val login: String,
    @field:NotBlank(message = "Пароль обязателен")
    @field:Size(min = 8, max = 128, message = "Пароль должен содержать от 8 до 128 символов")
    val password: String,
    @field:NotBlank(message = "ФИО обязательно")
    @field:Size(min = 2, max = 255, message = "ФИО должно содержать от 2 до 255 символов")
    val fullName: String
)

data class LoginRequest(
    @field:NotBlank(message = "Логин обязателен")
    @field:Size(max = 64, message = "Логин не должен превышать 64 символа")
    val login: String,
    @field:NotBlank(message = "Пароль обязателен")
    @field:Size(max = 128, message = "Пароль не должен превышать 128 символов")
    val password: String,
    val rememberMe: Boolean = false
)

data class LoginResponse(
    val user: UserDto,
    val csrfToken: String? = null
)

data class MeResponse(
    val user: UserDto
)

data class LogoutResponse(
    val loggedOut: Boolean = true
)

data class ChangePasswordRequest(
    @field:NotBlank(message = "Текущий пароль обязателен")
    @field:Size(max = 128, message = "Пароль не должен превышать 128 символов")
    val currentPassword: String,
    @field:NotBlank(message = "Новый пароль обязателен")
    @field:Size(min = 8, max = 128, message = "Новый пароль должен содержать от 8 до 128 символов")
    val newPassword: String
)
