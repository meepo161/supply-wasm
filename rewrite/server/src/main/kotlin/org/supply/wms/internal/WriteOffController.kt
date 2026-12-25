package org.supply.wms.internal

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.security.PermissionGuard
import org.supply.wms.api.*

@RestController
@RequestMapping("/api/v1/wms")
class WriteOffController(
    private val service: WriteOffService,
    private val support: WmsSupport,
    private val guard: PermissionGuard
) {
    // F418
    @GetMapping("/write-offs")
    fun listWriteOffs(
        @RequestParam(required = false) warehouseId: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) limit: Int?,
        @RequestParam(required = false) cursor: String?
    ): ApiResponse<PageResponse<WriteOffDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(
            data = service.listWriteOffs(
                support.parseOptionalId(warehouseId, "warehouseId"),
                status,
                limit,
                cursor
            )
        )
    }

    // F417
    @PostMapping("/write-offs")
    @ResponseStatus(HttpStatus.CREATED)
    fun createWriteOff(
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: CreateWriteOffRequest
    ): ApiResponse<WriteOffDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.createWriteOff(request, subject.userId, idempotencyKey))
    }

    // F419
    @GetMapping("/write-offs/{id}")
    fun getWriteOff(@PathVariable id: String): ApiResponse<WriteOffDto> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.getWriteOff(support.parseId(id, "id")))
    }

    // F420
    @PostMapping("/write-offs/{id}/post")
    fun postWriteOff(
        @PathVariable id: String,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: WriteOffActionRequest
    ): ApiResponse<WriteOffDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.postWriteOff(support.parseId(id, "id"), request, subject.userId, idempotencyKey))
    }

    // F421
    @PostMapping("/write-offs/{id}/cancel")
    fun cancelWriteOff(
        @PathVariable id: String,
        @RequestBody request: CancelWriteOffRequest
    ): ApiResponse<WriteOffDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.cancelWriteOff(support.parseId(id, "id"), request, subject.userId))
    }

    // F422
    @GetMapping("/write-off-limit/{warehouseId}")
    fun getWriteOffLimit(@PathVariable warehouseId: String): ApiResponse<WriteOffLimitDto> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.getLimit(support.parseId(warehouseId, "warehouseId")))
    }

    // F423
    @PutMapping("/write-off-limit/{warehouseId}")
    fun setWriteOffLimit(
        @PathVariable warehouseId: String,
        @RequestBody request: SetWriteOffLimitRequest
    ): ApiResponse<WriteOffLimitDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.setLimit(support.parseId(warehouseId, "warehouseId"), request, subject.userId))
    }
}
