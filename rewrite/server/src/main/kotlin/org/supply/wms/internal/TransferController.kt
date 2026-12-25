package org.supply.wms.internal

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.security.PermissionGuard
import org.supply.wms.api.*

@RestController
@RequestMapping("/api/v1/wms/transfers")
class TransferController(
    private val service: TransferService,
    private val support: WmsSupport,
    private val guard: PermissionGuard
) {
    // F411
    @GetMapping
    fun listTransfers(
        @RequestParam(required = false) warehouseId: String?,
        @RequestParam(required = false) nomenclatureId: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) limit: Int?,
        @RequestParam(required = false) cursor: String?
    ): ApiResponse<PageResponse<TransferDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(
            data = service.listTransfers(
                support.parseOptionalId(warehouseId, "warehouseId"),
                support.parseOptionalId(nomenclatureId, "nomenclatureId"),
                status,
                limit,
                cursor
            )
        )
    }

    // F410
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun createTransfer(
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: CreateTransferRequest
    ): ApiResponse<TransferDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.createTransfer(request, subject.userId, idempotencyKey))
    }

    // F412
    @GetMapping("/{id}")
    fun getTransfer(@PathVariable id: String): ApiResponse<TransferDto> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.getTransfer(support.parseId(id, "id")))
    }

    // F413
    @PostMapping("/{id}/ship")
    fun shipTransfer(
        @PathVariable id: String,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: ShipTransferRequest
    ): ApiResponse<TransferDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.shipTransfer(support.parseId(id, "id"), request, subject.userId, idempotencyKey))
    }

    // F414
    @PostMapping("/{id}/in-transit")
    fun markInTransit(
        @PathVariable id: String,
        @RequestBody request: MarkTransferInTransitRequest
    ): ApiResponse<TransferDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.markInTransit(support.parseId(id, "id"), request, subject.userId))
    }

    // F415
    @PostMapping("/{id}/receive")
    fun receiveTransfer(
        @PathVariable id: String,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: ReceiveTransferRequest
    ): ApiResponse<TransferDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.receiveTransfer(support.parseId(id, "id"), request, subject.userId, idempotencyKey))
    }

    // F416
    @PostMapping("/{id}/cancel")
    fun cancelTransfer(
        @PathVariable id: String,
        @RequestBody request: CancelTransferRequest
    ): ApiResponse<TransferDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.cancelTransfer(support.parseId(id, "id"), request, subject.userId))
    }
}
