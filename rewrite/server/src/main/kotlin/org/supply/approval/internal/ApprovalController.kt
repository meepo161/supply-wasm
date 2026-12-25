package org.supply.approval.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.approval.api.AddApprovalAssigneeRequest
import org.supply.approval.api.ApprovalRouteDto
import org.supply.approval.api.ApprovalTemplateDto
import org.supply.approval.api.CancelApprovalRouteRequest
import org.supply.approval.api.CreateApprovalTemplateRequest
import org.supply.approval.api.StartApprovalRouteRequest
import org.supply.approval.api.SubmitApprovalDecisionRequest
import org.supply.platform.api.ApiResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.error.ValidationException
import org.supply.platform.security.PermissionGuard

/**
 * Контроллер согласований: F006–F016 (docs/rewrite/09_API_SPECIFICATION.md).
 */
@RestController
@RequestMapping("/api/v1/approvals")
class ApprovalController(
    private val approvalService: ApprovalService,
    private val permissionGuard: PermissionGuard
) {

    // --- F006: POST /api/v1/approvals/templates ---
    @PostMapping("/templates")
    fun createTemplate(
        @Valid @RequestBody request: CreateApprovalTemplateRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ApprovalTemplateDto>> {
        val principal = permissionGuard.currentSubject()
        val created = approvalService.createTemplate(
            request = request,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // --- F007: GET /api/v1/approvals/templates ---
    @GetMapping("/templates")
    fun listTemplates(
        @RequestParam(required = false) targetType: String?
    ): ApiResponse<List<ApprovalTemplateDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = approvalService.listTemplates(targetType, principal))
    }

    // --- F008: GET /api/v1/approvals/templates/{id} ---
    @GetMapping("/templates/{id}")
    fun getTemplate(@PathVariable id: Long): ApiResponse<ApprovalTemplateDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = approvalService.getTemplate(id, principal))
    }

    // --- F009: POST /api/v1/approvals/routes ---
    @PostMapping("/routes")
    fun startRoute(
        @Valid @RequestBody request: StartApprovalRouteRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ApprovalRouteDto>> {
        val principal = permissionGuard.currentSubject()
        val created = approvalService.startRoute(
            request = request,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest),
            headerIdempotencyKey = idempotencyKey
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // --- F010: GET /api/v1/approvals/routes ---
    @GetMapping("/routes")
    fun listRoutes(
        @RequestParam(required = false) targetType: String?,
        @RequestParam(required = false) targetId: String?
    ): ApiResponse<List<ApprovalRouteDto>> {
        val principal = permissionGuard.currentSubject()
        val type = targetType?.takeIf { it.isNotBlank() }
            ?: throw ValidationException("Параметр targetType обязателен", details = mapOf("targetType" to "required"))
        val parsedTargetId = targetId?.trim()?.toLongOrNull()?.takeIf { it > 0 }
            ?: throw ValidationException("Параметр targetId обязателен", details = mapOf("targetId" to "required"))
        return ApiResponse(data = approvalService.listRoutesForTarget(type, parsedTargetId, principal))
    }

    // --- F011: GET /api/v1/approvals/my-queue ---
    @GetMapping("/my-queue")
    fun myQueue(): ApiResponse<List<ApprovalRouteDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = approvalService.myQueue(principal))
    }

    // --- F012: GET /api/v1/approvals/routes/{id} ---
    @GetMapping("/routes/{id}")
    fun getRoute(@PathVariable id: Long): ApiResponse<ApprovalRouteDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = approvalService.getRoute(id, principal))
    }

    // --- F013: POST /api/v1/approvals/routes/{id}/decisions ---
    @PostMapping("/routes/{id}/decisions")
    fun decide(
        @PathVariable id: Long,
        @Valid @RequestBody request: SubmitApprovalDecisionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ApprovalRouteDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = approvalService.decide(
                routeId = id,
                request = request,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // --- F014: POST /api/v1/approvals/routes/{id}/cancel ---
    @PostMapping("/routes/{id}/cancel")
    fun cancelRoute(
        @PathVariable id: Long,
        @Valid @RequestBody request: CancelApprovalRouteRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ApprovalRouteDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = approvalService.cancelRoute(
                routeId = id,
                request = request,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // --- F015: POST /api/v1/approvals/routes/{id}/stages/{stageId}/assignees ---
    @PostMapping("/routes/{id}/stages/{stageId}/assignees")
    fun addAssignee(
        @PathVariable id: Long,
        @PathVariable stageId: Long,
        @Valid @RequestBody request: AddApprovalAssigneeRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ApprovalRouteDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = approvalService.addAssignee(
                routeId = id,
                stageId = stageId,
                request = request,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // --- F016: DELETE /api/v1/approvals/routes/{id}/stages/{stageId}/assignees/{assigneeId} ---
    @DeleteMapping("/routes/{id}/stages/{stageId}/assignees/{assigneeId}")
    fun removeAssignee(
        @PathVariable id: Long,
        @PathVariable stageId: Long,
        @PathVariable assigneeId: Long,
        httpRequest: HttpServletRequest
    ): ApiResponse<ApprovalRouteDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = approvalService.removeAssignee(
                routeId = id,
                stageId = stageId,
                assigneeId = assigneeId,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }
}
