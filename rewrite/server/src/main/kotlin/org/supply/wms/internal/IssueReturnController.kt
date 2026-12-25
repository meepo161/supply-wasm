package org.supply.wms.internal

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.security.PermissionGuard
import org.supply.wms.api.*

@RestController
@RequestMapping("/api/v1/wms")
class IssueReturnController(
    private val service: IssueReturnService,
    private val support: WmsSupport,
    private val guard: PermissionGuard
) {
    // F369
    @GetMapping("/issues")
    fun listIssues(
        @RequestParam(required = false) warehouseId: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) limit: Int?,
        @RequestParam(required = false) cursor: String?
    ): ApiResponse<PageResponse<IssueOrderDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(
            data = service.listIssues(support.parseOptionalId(warehouseId, "warehouseId"), status, limit, cursor)
        )
    }

    // F368
    @PostMapping("/issues")
    @ResponseStatus(HttpStatus.CREATED)
    fun createIssue(
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: CreateIssueOrderRequest
    ): ApiResponse<IssueOrderDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.createIssue(request, subject.userId, idempotencyKey))
    }

    // F370
    @GetMapping("/issues/{id}")
    fun getIssue(@PathVariable id: String): ApiResponse<IssueOrderDto> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.getIssue(support.parseId(id, "id")))
    }

    // F371
    @PostMapping("/issues/{id}/picks")
    fun addPick(
        @PathVariable id: String,
        @RequestBody request: PickIssueRequest
    ): ApiResponse<IssueOrderDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.addPick(support.parseId(id, "id"), request, subject.userId))
    }

    // F372
    @PostMapping("/issues/{id}/issue")
    fun issueOrder(
        @PathVariable id: String,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: IssueActionRequest
    ): ApiResponse<IssueOrderDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.issueOrder(support.parseId(id, "id"), request, subject.userId, idempotencyKey))
    }

    // F373
    @PostMapping("/issues/{id}/confirm")
    fun confirmIssue(
        @PathVariable id: String,
        @RequestBody request: IssueActionRequest
    ): ApiResponse<IssueOrderDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.confirmIssue(support.parseId(id, "id"), request, subject.userId))
    }

    // F374
    @PostMapping("/issues/{id}/refuse")
    fun refuseIssue(
        @PathVariable id: String,
        @RequestBody request: RefuseIssueRequest
    ): ApiResponse<IssueOrderDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.refuseIssue(support.parseId(id, "id"), request, subject.userId))
    }

    // F375
    @PostMapping("/issues/{id}/cancel")
    fun cancelIssue(
        @PathVariable id: String,
        @RequestBody request: IssueActionRequest
    ): ApiResponse<IssueOrderDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.cancelIssue(support.parseId(id, "id"), request, subject.userId))
    }

    // F377
    @GetMapping("/returns")
    fun listReturns(
        @RequestParam(required = false) warehouseId: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) limit: Int?,
        @RequestParam(required = false) cursor: String?
    ): ApiResponse<PageResponse<ReturnOrderDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(
            data = service.listReturns(support.parseOptionalId(warehouseId, "warehouseId"), status, limit, cursor)
        )
    }

    // F376
    @PostMapping("/returns")
    @ResponseStatus(HttpStatus.CREATED)
    fun createReturn(
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: CreateReturnOrderRequest
    ): ApiResponse<ReturnOrderDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.createReturn(request, subject.userId, idempotencyKey))
    }

    // F378
    @GetMapping("/returns/{id}")
    fun getReturn(@PathVariable id: String): ApiResponse<ReturnOrderDto> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.getReturn(support.parseId(id, "id")))
    }

    // F379
    @PostMapping("/returns/{id}/receive")
    fun receiveReturn(
        @PathVariable id: String,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: ReturnActionRequest
    ): ApiResponse<ReturnOrderDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.receiveReturn(support.parseId(id, "id"), request, subject.userId, idempotencyKey))
    }

    // F380
    @PostMapping("/returns/{id}/lines/{lineId}/inspect")
    fun inspectReturnLine(
        @PathVariable id: String,
        @PathVariable lineId: String,
        @RequestBody request: InspectReturnLineRequest
    ): ApiResponse<ReturnOrderDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(
            data = service.inspectReturnLine(
                support.parseId(id, "id"),
                support.parseId(lineId, "lineId"),
                request,
                subject.userId
            )
        )
    }
}
