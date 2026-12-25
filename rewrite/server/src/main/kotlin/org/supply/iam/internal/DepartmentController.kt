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
import org.supply.iam.api.CreateDepartmentRequest
import org.supply.iam.api.DepartmentDto
import org.supply.iam.api.UpdateDepartmentRequest
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

@RestController
@RequestMapping("/api/v1/departments")
class DepartmentController(
    private val departmentService: DepartmentService,
    private val permissionGuard: PermissionGuard
) {
    @GetMapping
    fun list(
        @RequestParam(required = false) cursor: String?,
        @RequestParam(required = false) limit: Int?
    ): ApiResponse<PageResponse<DepartmentDto>> {
        permissionGuard.requirePermission("departments", "read")
        return ApiResponse(data = departmentService.list(cursor = cursor, limit = limit))
    }

    @PostMapping
    fun create(
        @Valid @RequestBody request: CreateDepartmentRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<DepartmentDto>> {
        val actor = permissionGuard.requirePermission("departments", "create")
        val created = departmentService.create(
            request = request,
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: String): ApiResponse<DepartmentDto> {
        permissionGuard.requirePermission("departments", "read")
        return ApiResponse(data = departmentService.get(IamParsing.parseId(id)))
    }

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: String,
        @Valid @RequestBody request: UpdateDepartmentRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<DepartmentDto> {
        val actor = permissionGuard.requirePermission("departments", "update")
        val updated = departmentService.update(
            id = IamParsing.parseId(id),
            request = request,
            actor = actor,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ApiResponse(data = updated)
    }
}
