package org.supply.iam.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.iam.api.AdminResetPasswordRequest
import org.supply.iam.api.CreateUserRequest
import org.supply.iam.api.SetUserActiveRequest
import org.supply.iam.api.UpdateOwnProfileRequest
import org.supply.iam.api.UpdateUserRequest
import org.supply.iam.api.UserDto
import org.supply.iam.api.UserOptionDto
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

@RestController
@RequestMapping("/api/v1/users")
class UserController(
    private val userAdminService: UserAdminService,
    private val permissionGuard: PermissionGuard
) {
    @GetMapping
    fun list(
        @RequestParam(required = false) cursor: String?,
        @RequestParam(required = false) limit: Int?,
        @RequestParam(required = false) search: String?,
        @RequestParam(required = false) active: Boolean?
    ): ApiResponse<PageResponse<UserDto>> {
        permissionGuard.requirePermission("users", "read_any")
        return ApiResponse(data = userAdminService.list(cursor = cursor, limit = limit, search = search, active = active))
    }

    @PostMapping
    fun create(
        @Valid @RequestBody request: CreateUserRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<UserDto>> {
        val actor = permissionGuard.requirePermission("users", "create")
        val created = userAdminService.create(
            request = request,
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @GetMapping("/options")
    fun options(): ApiResponse<List<UserOptionDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(data = userAdminService.listOptions())
    }

    @PutMapping("/me")
    fun updateOwnProfile(
        @Valid @RequestBody request: UpdateOwnProfileRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<UserDto> {
        val actor = permissionGuard.currentSubject()
        val updated = userAdminService.updateOwnProfile(
            request = request,
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ApiResponse(data = updated)
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: String): ApiResponse<UserDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = userAdminService.get(IamParsing.parseId(id), actor))
    }

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: String,
        @Valid @RequestBody request: UpdateUserRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<UserDto> {
        val actor = permissionGuard.currentSubject()
        val updated = userAdminService.update(
            id = IamParsing.parseId(id),
            request = request,
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ApiResponse(data = updated)
    }

    @PutMapping("/{id}/active")
    fun setActive(
        @PathVariable id: String,
        @Valid @RequestBody request: SetUserActiveRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<UserDto> {
        val actor = permissionGuard.requirePermission("users", "activate")
        val updated = userAdminService.setActive(
            id = IamParsing.parseId(id),
            request = request,
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ApiResponse(data = updated)
    }

    @PostMapping("/{id}/reset-password")
    fun resetPassword(
        @PathVariable id: String,
        @Valid @RequestBody request: AdminResetPasswordRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<UserDto> {
        val actor = permissionGuard.requirePermission("users", "reset_password")
        val updated = userAdminService.resetPassword(
            id = IamParsing.parseId(id),
            request = request,
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ApiResponse(data = updated)
    }
}
