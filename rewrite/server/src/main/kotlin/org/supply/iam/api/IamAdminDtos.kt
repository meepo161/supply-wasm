package org.supply.iam.api

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

// ---- Departments (F125–F128) ----

data class DepartmentDto(
    val id: String,
    val code: String,
    val name: String,
    val parentId: String? = null,
    val headId: String? = null,
    val version: String = "0"
)

data class CreateDepartmentRequest(
    @field:NotBlank(message = "Код подразделения обязателен")
    @field:Size(max = 64, message = "Код подразделения не должен превышать 64 символа")
    val code: String,
    @field:NotBlank(message = "Название подразделения обязательно")
    @field:Size(max = 255, message = "Название подразделения не должно превышать 255 символов")
    val name: String,
    val parentId: String? = null,
    val headId: String? = null
)

data class UpdateDepartmentRequest(
    @field:NotBlank(message = "Название подразделения обязательно")
    @field:Size(max = 255, message = "Название подразделения не должно превышать 255 символов")
    val name: String,
    val parentId: String? = null,
    val headId: String? = null,
    val version: String? = null
)

// ---- Permissions (F187–F189) ----

data class PermissionDto(
    val id: String,
    val roleId: String,
    val resource: String,
    val action: String,
    val scope: String? = null,
    val createdAt: String? = null
)

data class CreatePermissionRequest(
    @field:NotBlank(message = "Ресурс права обязателен")
    @field:Size(max = 64, message = "Ресурс права не должен превышать 64 символа")
    val resource: String,
    @field:NotBlank(message = "Действие права обязательно")
    @field:Size(max = 64, message = "Действие права не должно превышать 64 символа")
    val action: String,
    @field:Size(max = 64, message = "Область действия не должна превышать 64 символа")
    val scope: String? = null
)

data class CreatePermissionWithRoleRequest(
    @field:NotBlank(message = "Роль обязательна")
    val roleId: String,
    @field:NotBlank(message = "Ресурс права обязателен")
    @field:Size(max = 64, message = "Ресурс права не должен превышать 64 символа")
    val resource: String,
    @field:NotBlank(message = "Действие права обязательно")
    @field:Size(max = 64, message = "Действие права не должно превышать 64 символа")
    val action: String,
    @field:Size(max = 64, message = "Область действия не должна превышать 64 символа")
    val scope: String? = null
)

// ---- Roles (F287–F291) ----

data class RoleDto(
    val id: String,
    val code: String,
    val name: String,
    val description: String? = null,
    val version: String = "0",
    val permissions: List<PermissionDto> = emptyList()
)

data class CreateRoleRequest(
    @field:NotBlank(message = "Код роли обязателен")
    @field:Size(max = 64, message = "Код роли не должен превышать 64 символа")
    val code: String,
    @field:NotBlank(message = "Название роли обязательно")
    @field:Size(max = 255, message = "Название роли не должно превышать 255 символов")
    val name: String,
    val description: String? = null,
    @field:Valid
    val permissions: List<CreatePermissionRequest> = emptyList()
)

data class UpdateRoleRequest(
    @field:NotBlank(message = "Код роли обязателен")
    @field:Size(max = 64, message = "Код роли не должен превышать 64 символа")
    val code: String,
    @field:NotBlank(message = "Название роли обязательно")
    @field:Size(max = 255, message = "Название роли не должно превышать 255 символов")
    val name: String,
    val description: String? = null,
    @field:Valid
    val permissions: List<CreatePermissionRequest> = emptyList(),
    val version: String? = null
)

// ---- Users (F350–F357) ----

data class UserOptionDto(
    val id: String,
    val fullName: String
)

data class CreateUserRequest(
    @field:NotBlank(message = "Логин обязателен")
    @field:Size(min = 3, max = 64, message = "Логин должен содержать от 3 до 64 символов")
    val login: String,
    @field:NotBlank(message = "Пароль обязателен")
    @field:Size(min = 8, max = 128, message = "Пароль должен содержать от 8 до 128 символов")
    val password: String,
    @field:NotBlank(message = "ФИО обязательно")
    @field:Size(min = 2, max = 255, message = "ФИО должно содержать от 2 до 255 символов")
    val fullName: String,
    @field:Size(max = 255, message = "Email не должен превышать 255 символов")
    val email: String? = null,
    val departmentId: String? = null,
    val roleIds: List<String> = emptyList()
)

data class UpdateUserRequest(
    @field:NotBlank(message = "ФИО обязательно")
    @field:Size(min = 2, max = 255, message = "ФИО должно содержать от 2 до 255 символов")
    val fullName: String,
    @field:Size(max = 255, message = "Email не должен превышать 255 символов")
    val email: String? = null,
    val departmentId: String? = null,
    val roleIds: List<String>? = null,
    @field:NotBlank(message = "Версия обязательна")
    val version: String
)

data class UpdateOwnProfileRequest(
    @field:NotBlank(message = "ФИО обязательно")
    @field:Size(min = 2, max = 255, message = "ФИО должно содержать от 2 до 255 символов")
    val fullName: String,
    @field:Size(max = 255, message = "Email не должен превышать 255 символов")
    val email: String? = null,
    @field:NotBlank(message = "Версия обязательна")
    val version: String
)

data class SetUserActiveRequest(
    val active: Boolean,
    @field:NotBlank(message = "Версия обязательна")
    val version: String
)

data class AdminResetPasswordRequest(
    @field:NotBlank(message = "Новый пароль обязателен")
    @field:Size(min = 8, max = 128, message = "Пароль должен содержать от 8 до 128 символов")
    val newPassword: String,
    @field:NotBlank(message = "Версия обязательна")
    val version: String
)

// ---- Audit (F042) ----

data class AuditLogEntryDto(
    val id: String,
    val userId: String? = null,
    val userLogin: String? = null,
    val action: String,
    val entityType: String,
    val entityId: String,
    val payload: String? = null,
    val createdAt: String
)
