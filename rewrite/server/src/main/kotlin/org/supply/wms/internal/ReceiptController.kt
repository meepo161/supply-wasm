package org.supply.wms.internal

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.security.PermissionGuard
import org.supply.wms.api.*

@RestController
@RequestMapping("/api/v1/wms")
class ReceiptController(
    private val service: ReceiptService,
    private val support: WmsSupport,
    private val guard: PermissionGuard
) {
    // F275
    @GetMapping("/receipts")
    fun listReceipts(
        @RequestParam(required = false) warehouseId: String?,
        @RequestParam(required = false) purchaseOrderId: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) limit: Int?,
        @RequestParam(required = false) cursor: String?
    ): ApiResponse<PageResponse<ReceiptDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(
            data = service.listReceipts(
                support.parseOptionalId(warehouseId, "warehouseId"),
                support.parseOptionalId(purchaseOrderId, "purchaseOrderId"),
                status,
                limit,
                cursor
            )
        )
    }

    // F276
    @PostMapping("/receipts")
    @ResponseStatus(HttpStatus.CREATED)
    fun createReceipt(
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: CreateReceiptRequest
    ): ApiResponse<ReceiptDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.createReceipt(request, subject.userId, idempotencyKey))
    }

    // F277
    @GetMapping("/receipts/expected")
    fun listExpected(@RequestParam(required = false) purchaseOrderId: String?): ApiResponse<List<ExpectedReceiptLineDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.getExpectedReceipts(support.parseOptionalId(purchaseOrderId, "purchaseOrderId")))
    }

    // F286
    @GetMapping("/expected-receipts")
    fun listExpectedAlias(@RequestParam(required = false) purchaseOrderId: String?): ApiResponse<List<ExpectedReceiptLineDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.getExpectedReceipts(support.parseOptionalId(purchaseOrderId, "purchaseOrderId")))
    }

    // F278
    @PostMapping("/receipts/quick-receive-order")
    fun quickReceiveOrder(
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: QuickReceiveOrderRequest
    ): ApiResponse<ReceiptDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.quickReceiveOrder(request, subject.userId, idempotencyKey))
    }

    // F279
    @PostMapping("/receipts/receive-order")
    fun receiveOrderItems(
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: QuickReceiveOrderRequest
    ): ApiResponse<ReceiptDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.quickReceiveOrder(request, subject.userId, idempotencyKey))
    }

    // F280
    @GetMapping("/receipts/{id}")
    fun getReceipt(@PathVariable id: String): ApiResponse<ReceiptDto> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.getReceipt(support.parseId(id, "id")))
    }

    // F281
    @PutMapping("/receipts/{id}/acceptance")
    fun acceptLines(
        @PathVariable id: String,
        @RequestBody request: AcceptReceiptLinesRequest
    ): ApiResponse<ReceiptDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.acceptLines(support.parseId(id, "id"), request, subject.userId))
    }

    // F282
    @PostMapping("/receipts/{id}/post")
    fun postReceipt(
        @PathVariable id: String,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: PostReceiptRequest
    ): ApiResponse<ReceiptDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.postReceipt(support.parseId(id, "id"), request, subject.userId, idempotencyKey))
    }

    // F283
    @PostMapping("/receipts/{id}/links")
    fun linkReceipt(
        @PathVariable id: String,
        @RequestBody request: LinkReceiptRequest
    ): ApiResponse<ReceiptDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.linkReceipt(support.parseId(id, "id"), request, subject.userId))
    }

    // F284
    @GetMapping("/receipts/{id}/qc")
    fun getQc(@PathVariable id: String): ApiResponse<ReceiptQcDto> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.getQcProjection(support.parseId(id, "id")))
    }

    // F285
    @PostMapping("/receipts/{id}/qc")
    fun inspectQc(
        @PathVariable id: String,
        @RequestBody request: InspectReceiptQcRequest
    ): ApiResponse<ReceiptQcDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.inspectQcResult(support.parseId(id, "id"), request, subject.userId))
    }
}
