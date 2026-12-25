package org.supply.iam.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.iam.api.CreatePermissionWithRoleRequest
import org.supply.iam.api.PermissionDto
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

@RestController
@RequestMapping("/api/v1/permissions")
class PermissionController(
    private val permissionService: PermissionService,
    private val permissionGuard: PermissionGuard
) {
    @GetMapping
    fun list(
        @RequestParam(required = false) roleId: String?,
        @RequestParam(required = false) cursor: String?,
        @RequestParam(required = false) limit: Int?
    ): ApiResponse<PageResponse<PermissionDto>> {
        permissionGuard.requirePermission("permissions", "read")
        return ApiResponse(data = permissionService.list(roleId = roleId, cursor = cursor, limit = limit))
    }

    @PostMapping
    fun create(
        @Valid @RequestBody request: CreatePermissionWithRoleRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<PermissionDto>> {
        val actor = permissionGuard.requirePermission("permissions", "create")
        val created = permissionService.create(
            request = request,
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @DeleteMapping("/{id}")
    fun delete(
        @PathVariable id: String,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val actor = permissionGuard.requirePermission("permissions", "delete")
        permissionService.delete(
            id = IamParsing.parseId(id),
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.noContent().build()
    }
}
