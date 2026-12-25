package org.supply.wms.internal

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.security.PermissionGuard
import org.supply.wms.api.*

@RestController
@RequestMapping("/api/v1/wms/inventories")
class InventoryController(
    private val service: InventoryService,
    private val support: WmsSupport,
    private val guard: PermissionGuard
) {
    // F359
    @GetMapping
    fun listInventories(
        @RequestParam(required = false) warehouseId: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) limit: Int?,
        @RequestParam(required = false) cursor: String?
    ): ApiResponse<PageResponse<InventoryDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(
            data = service.listInventories(support.parseOptionalId(warehouseId, "warehouseId"), status, limit, cursor)
        )
    }

    // F358
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun createInventory(
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: CreateInventoryRequest
    ): ApiResponse<InventoryDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.createInventory(request, subject.userId, idempotencyKey))
    }

    // F360
    @GetMapping("/{id}")
    fun getInventory(@PathVariable id: String): ApiResponse<InventoryDto> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.getInventory(support.parseId(id, "id")))
    }

    // F361
    @PostMapping("/{id}/book")
    fun bookInventory(
        @PathVariable id: String,
        @RequestBody request: InventoryActionRequest
    ): ApiResponse<InventoryDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.bookInventory(support.parseId(id, "id"), request, subject.userId))
    }

    // F362
    @PostMapping("/{id}/counts")
    fun submitCounts(
        @PathVariable id: String,
        @RequestBody request: SubmitInventoryCountsRequest
    ): ApiResponse<InventoryDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.submitCounts(support.parseId(id, "id"), request, subject.userId))
    }

    // F363
    @PostMapping("/{id}/approve")
    fun approveInventory(
        @PathVariable id: String,
        @RequestBody request: InventoryActionRequest
    ): ApiResponse<InventoryDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.approveInventory(support.parseId(id, "id"), request, subject.userId))
    }

    // F364
    @PostMapping("/{id}/post")
    fun postInventory(
        @PathVariable id: String,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: InventoryActionRequest
    ): ApiResponse<InventoryDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.postInventory(support.parseId(id, "id"), request, subject.userId, idempotencyKey))
    }

    // F365
    @PostMapping("/{id}/pause")
    fun pauseInventory(
        @PathVariable id: String,
        @RequestBody request: InventoryActionRequest
    ): ApiResponse<InventoryDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.pauseInventory(support.parseId(id, "id"), request, subject.userId))
    }

    // F366
    @PostMapping("/{id}/resume")
    fun resumeInventory(
        @PathVariable id: String,
        @RequestBody request: InventoryActionRequest
    ): ApiResponse<InventoryDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.resumeInventory(support.parseId(id, "id"), request, subject.userId))
    }

    // F367
    @PostMapping("/{id}/cancel")
    fun cancelInventory(
        @PathVariable id: String,
        @RequestBody request: CancelInventoryRequest
    ): ApiResponse<InventoryDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.cancelInventory(support.parseId(id, "id"), request, subject.userId))
    }
}
