package org.supply.catalog.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.catalog.api.CatalogDocumentDto
import org.supply.catalog.api.CreateNomenclatureCategoryRequest
import org.supply.catalog.api.NomenclatureCardDto
import org.supply.catalog.api.NomenclatureCategoryDto
import org.supply.catalog.api.NomenclatureHistoryEntryDto
import org.supply.catalog.api.NomenclatureMovementsPageDto
import org.supply.catalog.api.NomenclatureReservationRowDto
import org.supply.catalog.api.NomenclatureStockPointDto
import org.supply.catalog.api.NomenclatureUsageDto
import org.supply.catalog.api.UpdateNomenclatureCategoryRequest
import org.supply.catalog.api.UpdateNomenclatureRequest
import org.supply.platform.api.ApiResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

/**
 * Контроллер вертикального среза catalog (F172–F182, docs/rewrite/09_API_SPECIFICATION.md).
 * Чтение: wms:read, изменение: wms:manage.
 */
@RestController
@RequestMapping("/api/v1/wms")
class CatalogController(
    private val catalogService: CatalogService,
    private val permissionGuard: PermissionGuard
) {

    @GetMapping("/nomenclature/{id}/card")
    fun getCard(@PathVariable id: Long): ApiResponse<NomenclatureCardDto> {
        permissionGuard.requirePermission("wms", "read")
        return ApiResponse(data = catalogService.getCard(id))
    }

    @PutMapping("/nomenclature/{id}")
    fun updateCard(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateNomenclatureRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<NomenclatureCardDto> {
        val principal = permissionGuard.requirePermission("wms", "manage")
        return ApiResponse(
            data = catalogService.updateCard(
                id = id,
                request = request,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @GetMapping("/nomenclature/{id}/stock-history")
    fun stockHistory(
        @PathVariable id: Long,
        @RequestParam(defaultValue = "90") days: Int
    ): ApiResponse<List<NomenclatureStockPointDto>> {
        permissionGuard.requirePermission("wms", "read")
        return ApiResponse(data = catalogService.stockHistory(id, days))
    }

    @GetMapping("/nomenclature/{id}/movements")
    fun movements(
        @PathVariable id: Long,
        @RequestParam(required = false) type: String?,
        @RequestParam(required = false) from: String?,
        @RequestParam(required = false) to: String?,
        @RequestParam(required = false) before: String?,
        @RequestParam(defaultValue = "50") limit: Int
    ): ApiResponse<NomenclatureMovementsPageDto> {
        permissionGuard.requirePermission("wms", "read")
        return ApiResponse(
            data = catalogService.movements(
                id = id,
                type = type,
                from = from,
                to = to,
                before = before,
                limit = limit
            )
        )
    }

    @GetMapping("/nomenclature/{id}/reservations")
    fun reservations(@PathVariable id: Long): ApiResponse<List<NomenclatureReservationRowDto>> {
        permissionGuard.requirePermission("wms", "read")
        return ApiResponse(data = catalogService.reservations(id))
    }

    @GetMapping("/nomenclature/{id}/usage")
    fun usage(@PathVariable id: Long): ApiResponse<NomenclatureUsageDto> {
        permissionGuard.requirePermission("wms", "read")
        return ApiResponse(data = catalogService.usage(id))
    }

    @GetMapping("/nomenclature/{id}/history")
    fun history(@PathVariable id: Long): ApiResponse<List<NomenclatureHistoryEntryDto>> {
        permissionGuard.requirePermission("wms", "read")
        return ApiResponse(data = catalogService.history(id))
    }

    @GetMapping("/nomenclature/{id}/documents")
    fun documents(@PathVariable id: Long): ApiResponse<List<CatalogDocumentDto>> {
        permissionGuard.requirePermission("wms", "read")
        return ApiResponse(data = catalogService.documents(id))
    }

    @GetMapping("/nomenclature-categories")
    fun listCategories(): ApiResponse<List<NomenclatureCategoryDto>> {
        permissionGuard.requirePermission("wms", "read")
        return ApiResponse(data = catalogService.listCategories())
    }

    @PostMapping("/nomenclature-categories")
    fun createCategory(
        @Valid @RequestBody request: CreateNomenclatureCategoryRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<NomenclatureCategoryDto>> {
        val principal = permissionGuard.requirePermission("wms", "manage")
        val created = catalogService.createCategory(
            request = request,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @PutMapping("/nomenclature-categories/{categoryId}")
    fun updateCategory(
        @PathVariable categoryId: Long,
        @Valid @RequestBody request: UpdateNomenclatureCategoryRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<NomenclatureCategoryDto> {
        val principal = permissionGuard.requirePermission("wms", "manage")
        return ApiResponse(
            data = catalogService.updateCategory(
                categoryId = categoryId,
                request = request,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }
}
