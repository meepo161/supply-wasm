package org.supply.wms.internal

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.security.PermissionGuard
import org.supply.wms.api.*

@RestController
@RequestMapping("/api/v1/wms/reservations")
class ReservationController(
    private val service: ReservationService,
    private val support: WmsSupport,
    private val guard: PermissionGuard
) {
    // F407
    @GetMapping
    fun listReservations(
        @RequestParam(required = false) warehouseId: String?,
        @RequestParam(required = false) nomenclatureId: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) limit: Int?,
        @RequestParam(required = false) cursor: String?
    ): ApiResponse<PageResponse<ReservationDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(
            data = service.listReservations(
                support.parseOptionalId(warehouseId, "warehouseId"),
                support.parseOptionalId(nomenclatureId, "nomenclatureId"),
                status,
                limit,
                cursor
            )
        )
    }

    // F406
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    fun createReservation(
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        @RequestBody request: CreateReservationRequest
    ): ApiResponse<ReservationDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.createReservation(request, subject.userId, idempotencyKey))
    }

    // F408
    @GetMapping("/{id}")
    fun getReservation(@PathVariable id: String): ApiResponse<ReservationDto> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.getReservation(support.parseId(id, "id")))
    }

    // F409
    @PostMapping("/{id}/release")
    fun releaseReservation(
        @PathVariable id: String,
        @RequestBody request: ReleaseReservationRequest
    ): ApiResponse<ReservationDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.releaseReservation(support.parseId(id, "id"), request, subject.userId))
    }
}
