package org.supply.iam.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.iam.api.CreateRoleRequest
import org.supply.iam.api.RoleDto
import org.supply.iam.api.UpdateRoleRequest
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

@RestController
@RequestMapping("/api/v1/roles")
class RoleController(
    private val roleService: RoleService,
    private val permissionGuard: PermissionGuard
) {
    @GetMapping
    fun list(
        @RequestParam(required = false) cursor: String?,
        @RequestParam(required = false) limit: Int?
    ): ApiResponse<PageResponse<RoleDto>> {
        permissionGuard.requirePermission("roles", "read")
        return ApiResponse(data = roleService.list(cursor = cursor, limit = limit))
    }

    @PostMapping
    fun create(
        @Valid @RequestBody request: CreateRoleRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<RoleDto>> {
        val actor = permissionGuard.requirePermission("roles", "create")
        val created = roleService.create(
            request = request,
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: String): ApiResponse<RoleDto> {
        permissionGuard.requirePermission("roles", "read")
        return ApiResponse(data = roleService.get(IamParsing.parseId(id)))
    }

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: String,
        @Valid @RequestBody request: UpdateRoleRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<RoleDto> {
        val actor = permissionGuard.requirePermission("roles", "update")
        val updated = roleService.update(
            id = IamParsing.parseId(id),
            request = request,
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ApiResponse(data = updated)
    }

    @DeleteMapping("/{id}")
    fun delete(
        @PathVariable id: String,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val actor = permissionGuard.requirePermission("roles", "delete")
        roleService.delete(
            id = IamParsing.parseId(id),
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.noContent().build()
    }
}
