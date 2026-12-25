package org.supply.procurement.internal

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.config.TraceIdFilter
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.security.PermissionGuard
import org.supply.procurement.api.DemandCancelRequest
import org.supply.procurement.api.DemandCoverageDto
import org.supply.procurement.api.DemandCreateRequest
import org.supply.procurement.api.DemandDto
import org.supply.procurement.api.DemandFromBomRequest
import org.supply.procurement.api.DemandMarkPaidRequest
import org.supply.procurement.api.DemandMergeRequest
import org.supply.procurement.api.DemandPlaceOrderRequest
import org.supply.procurement.api.DemandReserveStockRequest
import org.supply.procurement.api.DemandReserveStockResponse
import org.supply.procurement.api.DemandVersionRequest
import org.supply.procurement.api.ProcurementPlanItemDto
import org.supply.procurement.api.ProjectDemandsResponse
import org.supply.procurement.api.PurchaseOrderDto

@RestController
@RequestMapping("/api/v1")
class DemandController(
    private val demandService: DemandService,
    private val permissionGuard: PermissionGuard
) {
    private fun traceId(req: HttpServletRequest): String =
        org.supply.platform.error.GlobalExceptionHandler.currentTraceId(req)

    private fun requireReadDemands() = permissionGuard.requireAnyPermission(
        "demands" to "read",
        "demands" to "create",
        "demands" to "approve",
        "demands" to "manage",
        "suppliers" to "read"
    )

    // F114
    @GetMapping("/demands")
    fun list(
        @RequestParam(required = false) projectId: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) search: String?,
        @RequestParam(defaultValue = "50") limit: Int,
        @RequestParam(required = false) cursor: String?
    ): ApiResponse<PageResponse<DemandDto>> {
        requireReadDemands()
        return ApiResponse(data = demandService.list(projectId, status, search, limit, cursor))
    }

    // F115
    @PostMapping("/demands")
    fun create(
        @RequestBody request: DemandCreateRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<DemandDto>> {
        val actor = permissionGuard.requirePermission("demands", "create")
        val created = demandService.create(request, idempotencyKey, actor, traceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // F116
    @PostMapping("/demands/from-bom")
    fun createFromBom(
        @RequestBody request: DemandFromBomRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<DemandDto>> {
        val actor = permissionGuard.requirePermission("demands", "create")
        val created = demandService.createFromBom(request, idempotencyKey, actor, traceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // F117
    @GetMapping("/demands/{id}")
    fun get(@PathVariable id: String): ApiResponse<DemandDto> {
        requireReadDemands()
        return ApiResponse(data = demandService.get(id))
    }

    // F118
    @PostMapping("/demands/{id}/submit")
    fun submit(
        @PathVariable id: String,
        @RequestBody request: DemandVersionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<DemandDto> {
        val actor = permissionGuard.requireAnyPermission("demands" to "create", "demands" to "manage")
        return ApiResponse(data = demandService.submit(id, request, actor, traceId(httpRequest)))
    }

    // F119
    @PostMapping("/demands/{id}/approve")
    fun approve(
        @PathVariable id: String,
        @RequestBody request: DemandVersionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<DemandDto> {
        val actor = permissionGuard.requirePermission("demands", "approve")
        return ApiResponse(data = demandService.approve(id, request, actor, traceId(httpRequest)))
    }

    // F120
    @PostMapping("/demands/{id}/cancel")
    fun cancel(
        @PathVariable id: String,
        @RequestBody request: DemandCancelRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<DemandDto> {
        val actor = permissionGuard.requireAnyPermission("demands" to "manage", "demands" to "approve")
        return ApiResponse(data = demandService.cancel(id, request, actor, traceId(httpRequest)))
    }

    // F121
    @GetMapping("/demands/{id}/coverage")
    fun coverage(@PathVariable id: String): ApiResponse<DemandCoverageDto> {
        requireReadDemands()
        return ApiResponse(data = demandService.getCoverage(id))
    }

    // F122
    @PostMapping("/demands/{id}/mark-paid")
    fun markPaid(
        @PathVariable id: String,
        @RequestBody request: DemandMarkPaidRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<DemandDto> {
        val actor = permissionGuard.requireAnyPermission("demands" to "manage", "suppliers" to "manage")
        return ApiResponse(data = demandService.markPaid(id, request, actor, traceId(httpRequest)))
    }

    // F123
    @PostMapping("/demands/{id}/lines/{lineId}/reserve-stock")
    fun reserveStock(
        @PathVariable id: String,
        @PathVariable lineId: String,
        @RequestBody request: DemandReserveStockRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<DemandReserveStockResponse> {
        val actor = permissionGuard.requirePermission("wms", "post")
        return ApiResponse(data = demandService.reserveStock(id, lineId, request, actor, traceId(httpRequest)))
    }

    // F124
    @PostMapping("/demands/{id}/place-order")
    fun placeOrder(
        @PathVariable id: String,
        @RequestBody request: DemandPlaceOrderRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<PurchaseOrderDto>> {
        val actor = permissionGuard.requireAnyPermission("suppliers" to "manage", "demands" to "manage")
        val po = demandService.placeOrder(id, request, idempotencyKey, actor, traceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = po))
    }

    // F153
    @PostMapping("/demands/merge")
    fun merge(
        @RequestBody request: DemandMergeRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<DemandDto>> {
        val actor = permissionGuard.requireAnyPermission("demands" to "create", "demands" to "manage")
        val merged = demandService.merge(request, idempotencyKey, actor, traceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = merged))
    }

    // F154
    @GetMapping("/procurement/plan")
    fun procurementPlan(
        @RequestParam(required = false) projectId: String?
    ): ApiResponse<List<ProcurementPlanItemDto>> {
        requireReadDemands()
        return ApiResponse(data = demandService.getProcurementPlan(projectId))
    }

    // F251
    @GetMapping("/projects/{id}/demands")
    fun projectDemands(@PathVariable id: String): ApiResponse<ProjectDemandsResponse> {
        requireReadDemands()
        return ApiResponse(data = demandService.getProjectDemands(id))
    }
}
