package org.supply.production.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard
import org.supply.production.api.BomExplodeReportDto
import org.supply.production.api.BomExplodeRequest
import org.supply.production.api.BomLineDto
import org.supply.production.api.BomRevisionDiffDto
import org.supply.production.api.BomRevisionDto
import org.supply.production.api.BomRevisionTransitionRequest
import org.supply.production.api.BomWhereUsedItemDto
import org.supply.production.api.CopyBomRevisionRequest
import org.supply.production.api.CreateBomLineRequest
import org.supply.production.api.CreateBomRevisionRequest
import org.supply.production.api.CreateProductModelRequest
import org.supply.production.api.ProductModelDto
import org.supply.production.api.UpdateBomLineRequest
import org.supply.production.api.UpdateProductModelRequest

/**
 * Контроллер BOM: F049–F067 (docs/rewrite/02_FEATURE_INVENTORY.md, 09_API_SPECIFICATION.md).
 */
@RestController
@RequestMapping("/api/v1/bom")
class BomController(
    private val bomService: BomService,
    private val support: ProductionSupport,
    private val permissionGuard: PermissionGuard
) {

    // F049
    @PostMapping("/models")
    fun createModel(
        @Valid @RequestBody request: CreateProductModelRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ProductModelDto>> {
        val principal = permissionGuard.requirePermission("bom", "create")
        val created = bomService.createModel(request, principal, GlobalExceptionHandler.currentTraceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // F050
    @GetMapping("/models")
    fun listModels(
        @RequestParam(required = false) search: String?,
        @RequestParam(required = false) active: Boolean?,
        @RequestParam(required = false) cursor: String?,
        @RequestParam(defaultValue = "50") limit: Int
    ): ApiResponse<PageResponse<ProductModelDto>> {
        permissionGuard.requirePermission("bom", "read_any")
        return ApiResponse(data = bomService.listModels(search, active, cursor, limit))
    }

    // F051
    @GetMapping("/models/{id}")
    fun getModel(@PathVariable id: String): ApiResponse<ProductModelDto> {
        permissionGuard.requirePermission("bom", "read_any")
        return ApiResponse(data = bomService.getModel(support.parseId(id)))
    }

    // F052
    @PutMapping("/models/{id}")
    fun updateModel(
        @PathVariable id: String,
        @Valid @RequestBody request: UpdateProductModelRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductModelDto> {
        val principal = permissionGuard.requirePermission("bom", "update")
        return ApiResponse(
            data = bomService.updateModel(
                support.parseId(id),
                request,
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // F053
    @PostMapping("/models/{id}/revisions")
    fun createRevision(
        @PathVariable id: String,
        @Valid @RequestBody request: CreateBomRevisionRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<BomRevisionDto>> {
        val principal = permissionGuard.requirePermission("bom", "create")
        val created = bomService.createRevision(
            support.parseId(id),
            request,
            principal,
            GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // F054
    @GetMapping("/models/{id}/revisions")
    fun listRevisions(@PathVariable id: String): ApiResponse<List<BomRevisionDto>> {
        permissionGuard.requirePermission("bom", "read_any")
        return ApiResponse(data = bomService.listRevisions(support.parseId(id)))
    }

    // F055
    @GetMapping("/revisions/{id}")
    fun getRevision(@PathVariable id: String): ApiResponse<BomRevisionDto> {
        permissionGuard.requirePermission("bom", "read_any")
        return ApiResponse(data = bomService.getRevision(support.parseId(id)))
    }

    // F056
    @PostMapping("/revisions/{id}/copy")
    fun copyRevision(
        @PathVariable id: String,
        @Valid @RequestBody request: CopyBomRevisionRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<BomRevisionDto>> {
        val principal = permissionGuard.requirePermission("bom", "create")
        val created = bomService.copyRevision(
            support.parseId(id),
            request,
            principal,
            GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // F057
    @PostMapping("/revisions/{id}/approve")
    fun approveRevision(
        @PathVariable id: String,
        @Valid @RequestBody request: BomRevisionTransitionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<BomRevisionDto> {
        val principal = permissionGuard.requirePermission("bom", "approve")
        return ApiResponse(
            data = bomService.approveRevision(
                support.parseId(id),
                request,
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // F058
    @PostMapping("/revisions/{id}/activate")
    fun activateRevision(
        @PathVariable id: String,
        @Valid @RequestBody request: BomRevisionTransitionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<BomRevisionDto> {
        val principal = permissionGuard.requirePermission("bom", "approve")
        return ApiResponse(
            data = bomService.activateRevision(
                support.parseId(id),
                request,
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // F059
    @PostMapping("/revisions/{id}/replace")
    fun replaceRevision(
        @PathVariable id: String,
        @Valid @RequestBody request: BomRevisionTransitionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<BomRevisionDto> {
        val principal = permissionGuard.requirePermission("bom", "approve")
        return ApiResponse(
            data = bomService.replaceRevision(
                support.parseId(id),
                request,
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // F060
    @PostMapping("/revisions/{id}/cancel")
    fun cancelRevision(
        @PathVariable id: String,
        @Valid @RequestBody request: BomRevisionTransitionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<BomRevisionDto> {
        val principal = permissionGuard.requirePermission("bom", "delete_draft")
        return ApiResponse(
            data = bomService.cancelRevision(
                support.parseId(id),
                request,
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // F061
    @GetMapping("/revisions/{id}/lines")
    fun listLines(@PathVariable id: String): ApiResponse<List<BomLineDto>> {
        permissionGuard.requirePermission("bom", "read_any")
        return ApiResponse(data = bomService.listLines(support.parseId(id)))
    }

    // F062
    @PostMapping("/revisions/{id}/lines")
    fun createLine(
        @PathVariable id: String,
        @Valid @RequestBody request: CreateBomLineRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<BomLineDto>> {
        val principal = permissionGuard.requirePermission("bom", "update")
        val created = bomService.createLine(
            support.parseId(id),
            request,
            principal,
            GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // F063
    @PutMapping("/revisions/{id}/lines/{lineId}")
    fun updateLine(
        @PathVariable id: String,
        @PathVariable lineId: String,
        @Valid @RequestBody request: UpdateBomLineRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<BomLineDto> {
        val principal = permissionGuard.requirePermission("bom", "update")
        return ApiResponse(
            data = bomService.updateLine(
                support.parseId(id),
                support.parseId(lineId, "lineId"),
                request,
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // F064
    @DeleteMapping("/revisions/{id}/lines/{lineId}")
    fun deleteLine(
        @PathVariable id: String,
        @PathVariable lineId: String,
        httpRequest: HttpServletRequest
    ): ApiResponse<Map<String, String>> {
        val principal = permissionGuard.requirePermission("bom", "update")
        bomService.deleteLine(
            support.parseId(id),
            support.parseId(lineId, "lineId"),
            principal,
            GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ApiResponse(data = mapOf("deleted" to lineId))
    }

    // F065
    @PostMapping("/revisions/{id}/explode")
    fun explodeRevision(
        @PathVariable id: String,
        @RequestBody(required = false) request: BomExplodeRequest?
    ): ApiResponse<BomExplodeReportDto> {
        permissionGuard.requirePermission("bom", "explode")
        return ApiResponse(data = bomService.explodeRevision(support.parseId(id), request ?: BomExplodeRequest()))
    }

    // F066
    @GetMapping("/revisions/{id}/diff")
    fun diffRevisions(
        @PathVariable id: String,
        @RequestParam otherId: String
    ): ApiResponse<BomRevisionDiffDto> {
        permissionGuard.requirePermission("bom", "read_any")
        return ApiResponse(data = bomService.diffRevisions(support.parseId(id), support.parseId(otherId, "otherId")))
    }

    // F067
    @GetMapping("/nomenclature/{id}/where-used")
    fun whereUsed(@PathVariable id: String): ApiResponse<List<BomWhereUsedItemDto>> {
        permissionGuard.requirePermission("bom", "read_any")
        return ApiResponse(data = bomService.whereUsed(support.parseId(id)))
    }
}
