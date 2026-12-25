package org.supply.approval.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.supply.approval.api.CreateDelegationRequest
import org.supply.approval.api.DelegationDto
import org.supply.approval.api.RevokeDelegationResponse
import org.supply.platform.api.ApiResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

/**
 * Контроллер делегирования полномочий: F160–F162 (docs/rewrite/09_API_SPECIFICATION.md).
 */
@RestController
@RequestMapping("/api/v1/delegations")
class DelegationController(
    private val approvalService: ApprovalService,
    private val permissionGuard: PermissionGuard
) {

    // --- F160: GET /api/v1/delegations ---
    @GetMapping
    fun listDelegations(): ApiResponse<List<DelegationDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = approvalService.listDelegations(principal))
    }

    // --- F161: POST /api/v1/delegations ---
    @PostMapping
    fun createDelegation(
        @Valid @RequestBody request: CreateDelegationRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<DelegationDto>> {
        val principal = permissionGuard.currentSubject()
        val created = approvalService.createDelegation(
            request = request,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // --- F162: POST /api/v1/delegations/{id}/revoke ---
    @PostMapping("/{id}/revoke")
    fun revokeDelegation(
        @PathVariable id: Long,
        httpRequest: HttpServletRequest
    ): ApiResponse<RevokeDelegationResponse> {
        val principal = permissionGuard.currentSubject()
        approvalService.revokeDelegation(
            id = id,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ApiResponse(data = RevokeDelegationResponse(revoked = true))
    }
}
