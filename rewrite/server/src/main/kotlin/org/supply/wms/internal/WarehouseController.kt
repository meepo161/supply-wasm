package org.supply.wms.internal

import org.springframework.http.HttpStatus
import org.springframework.web.bind.annotation.*
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.security.PermissionGuard
import org.supply.wms.api.*

@RestController
@RequestMapping("/api/v1/wms")
class WarehouseController(
    private val service: WarehouseService,
    private val support: WmsSupport,
    private val guard: PermissionGuard
) {
    // F382
    @GetMapping("/warehouses")
    fun listWarehouses(): ApiResponse<List<WarehouseDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.listWarehouses())
    }

    // F381
    @PostMapping("/warehouses")
    @ResponseStatus(HttpStatus.CREATED)
    fun createWarehouse(@RequestBody request: CreateWarehouseRequest): ApiResponse<WarehouseDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.createWarehouse(request, subject.userId))
    }

    // F384
    @GetMapping("/warehouses/{id}/locations")
    fun listLocations(@PathVariable id: String): ApiResponse<List<StorageLocationDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.listLocations(support.parseId(id, "id")))
    }

    // F383
    @PostMapping("/locations")
    @ResponseStatus(HttpStatus.CREATED)
    fun createLocation(@RequestBody request: CreateStorageLocationRequest): ApiResponse<StorageLocationDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.createLocation(request, subject.userId))
    }

    // F168
    @GetMapping("/locations/suggest")
    fun suggestLocationShort(
        @RequestParam warehouseId: String,
        @RequestParam nomenclatureId: String
    ): ApiResponse<String?> {
        guard.requirePermission("wms", "read")
        val suggestion = service.suggestLocation(
            support.parseId(warehouseId, "warehouseId"),
            support.parseId(nomenclatureId, "nomenclatureId")
        )
        return ApiResponse(data = suggestion.locationId)
    }

    // F405
    @GetMapping("/suggest-location")
    fun suggestLocation(
        @RequestParam warehouseId: String,
        @RequestParam nomenclatureId: String
    ): ApiResponse<SuggestLocationDto> {
        guard.requirePermission("wms", "read")
        return ApiResponse(
            data = service.suggestLocation(
                support.parseId(warehouseId, "warehouseId"),
                support.parseId(nomenclatureId, "nomenclatureId")
            )
        )
    }

    // F402
    @GetMapping("/lots")
    fun listLots(@RequestParam(required = false) nomenclatureId: String?): ApiResponse<List<LotDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.listLots(support.parseOptionalId(nomenclatureId, "nomenclatureId")))
    }

    // F403
    @GetMapping("/serials")
    fun listSerials(@RequestParam(required = false) nomenclatureId: String?): ApiResponse<List<SerialItemDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.listSerials(support.parseOptionalId(nomenclatureId, "nomenclatureId")))
    }

    // F404
    @PatchMapping("/serials/{id}/calibration")
    fun updateSerialCalibration(
        @PathVariable id: String,
        @RequestBody request: UpdateSerialCalibrationRequest
    ): ApiResponse<SerialItemDto> {
        val subject = guard.requirePermission("wms", "manage")
        return ApiResponse(data = service.updateSerialCalibration(support.parseId(id, "id"), request, subject.userId))
    }

    // F399
    @GetMapping("/stock")
    fun listStock(
        @RequestParam(required = false) warehouseId: String?,
        @RequestParam(required = false) nomenclatureId: String?,
        @RequestParam(required = false) locationId: String?
    ): ApiResponse<List<StockBalanceDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(
            data = service.listStock(
                support.parseOptionalId(warehouseId, "warehouseId"),
                support.parseOptionalId(nomenclatureId, "nomenclatureId"),
                support.parseOptionalId(locationId, "locationId")
            )
        )
    }

    // F400
    @GetMapping("/movements")
    fun listMovements(
        @RequestParam(required = false) warehouseId: String?,
        @RequestParam(required = false) nomenclatureId: String?,
        @RequestParam(required = false) type: String?,
        @RequestParam(required = false) limit: Int?,
        @RequestParam(required = false) cursor: String?
    ): ApiResponse<PageResponse<StockMovementDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(
            data = service.listMovements(
                support.parseOptionalId(warehouseId, "warehouseId"),
                support.parseOptionalId(nomenclatureId, "nomenclatureId"),
                type,
                limit,
                cursor
            )
        )
    }

    // F401
    @GetMapping("/reports/low-stock")
    fun listLowStock(): ApiResponse<List<LowStockItemDto>> {
        guard.requirePermission("wms", "read")
        return ApiResponse(data = service.listLowStock())
    }
}
