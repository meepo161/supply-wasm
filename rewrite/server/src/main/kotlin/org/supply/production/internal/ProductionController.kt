package org.supply.production.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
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
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard
import org.supply.production.api.AddInstanceSoftwareRequest
import org.supply.production.api.AllocateProductionMaterialRequest
import org.supply.production.api.CancelProductionOrderRequest
import org.supply.production.api.CompleteProductionOrderRequest
import org.supply.production.api.ConsumeProductionMaterialRequest
import org.supply.production.api.CreateEngineeringChangeRequest
import org.supply.production.api.CreateNonconformityRequest
import org.supply.production.api.CreateProductionOrderRequest
import org.supply.production.api.DecideEngineeringChangeRequest
import org.supply.production.api.EngineeringChangeImpactDto
import org.supply.production.api.NonconformityDto
import org.supply.production.api.ProductInstanceDetailDto
import org.supply.production.api.ProductInstanceDto
import org.supply.production.api.ProductionOrderActionRequest
import org.supply.production.api.ProductionOrderDto
import org.supply.production.api.ProductionOrderMaterialDto
import org.supply.production.api.ProductionStageActionRequest
import org.supply.production.api.RecordInstanceRemarkRequest
import org.supply.production.api.RecordInstanceTestRequest
import org.supply.production.api.ResolveInstanceRemarkRequest
import org.supply.production.api.ShipInstanceRequest
import org.supply.production.api.TransitionNonconformityRequest

/**
 * Контроллер производства, отгрузки, материалов, инженерных изменений и несоответствий:
 * F190–F220 (docs/rewrite/02_FEATURE_INVENTORY.md, 09_API_SPECIFICATION.md).
 */
@RestController
@RequestMapping("/api/v1/production")
class ProductionController(
    private val productionService: ProductionService,
    private val extrasService: ProductionExtrasService,
    private val support: ProductionSupport,
    private val permissionGuard: PermissionGuard
) {

    // ---------- Orders (F200–F209) ----------

    @PostMapping("/orders")
    fun createOrder(
        @Valid @RequestBody request: CreateProductionOrderRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ProductionOrderDto>> {
        val principal = permissionGuard.requirePermission("production", "manage")
        val created = productionService.createOrder(
            request = request,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest),
            idempotencyKey = idempotencyKey
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @GetMapping("/orders")
    fun listOrders(
        @RequestParam(required = false) projectId: String?,
        @RequestParam(required = false) productModelId: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) cursor: String?,
        @RequestParam(defaultValue = "50") limit: Int
    ): ApiResponse<PageResponse<ProductionOrderDto>> {
        permissionGuard.requirePermission("production", "read")
        return ApiResponse(data = productionService.listOrders(projectId, productModelId, status, cursor, limit))
    }

    @GetMapping("/orders/{id}")
    fun getOrder(@PathVariable id: String): ApiResponse<ProductionOrderDto> {
        permissionGuard.requirePermission("production", "read")
        return ApiResponse(data = productionService.getOrder(support.parseId(id)))
    }

    @PostMapping("/orders/{id}/plan")
    fun planOrder(
        @PathVariable id: String,
        @Valid @RequestBody request: ProductionOrderActionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(data = productionService.planOrder(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest)))
    }

    @PostMapping("/orders/{id}/start")
    fun startOrder(
        @PathVariable id: String,
        @Valid @RequestBody request: ProductionOrderActionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(data = productionService.startOrder(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest)))
    }

    @PostMapping("/orders/{id}/hold")
    fun holdOrder(
        @PathVariable id: String,
        @Valid @RequestBody request: ProductionOrderActionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(data = productionService.holdOrder(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest)))
    }

    @PostMapping("/orders/{id}/resume")
    fun resumeOrder(
        @PathVariable id: String,
        @Valid @RequestBody request: ProductionOrderActionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(data = productionService.resumeOrder(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest)))
    }

    @PostMapping("/orders/{id}/complete")
    fun completeOrder(
        @PathVariable id: String,
        @Valid @RequestBody request: CompleteProductionOrderRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(data = productionService.completeOrder(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest)))
    }

    @PostMapping("/orders/{id}/close")
    fun closeOrder(
        @PathVariable id: String,
        @Valid @RequestBody request: ProductionOrderActionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(data = productionService.closeOrder(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest)))
    }

    @PostMapping("/orders/{id}/cancel")
    fun cancelOrder(
        @PathVariable id: String,
        @Valid @RequestBody request: CancelProductionOrderRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(data = productionService.cancelOrder(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest)))
    }

    // ---------- Stages (F211–F213) ----------

    @PostMapping("/orders/{id}/stages/{stageId}/start")
    fun startStage(
        @PathVariable id: String,
        @PathVariable stageId: String,
        @RequestBody(required = false) request: ProductionStageActionRequest?,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(
            data = productionService.startStage(
                support.parseId(id),
                support.parseId(stageId, "stageId"),
                request ?: ProductionStageActionRequest(),
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/orders/{id}/stages/{stageId}/complete")
    fun completeStage(
        @PathVariable id: String,
        @PathVariable stageId: String,
        @RequestBody(required = false) request: ProductionStageActionRequest?,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(
            data = productionService.completeStage(
                support.parseId(id),
                support.parseId(stageId, "stageId"),
                request ?: ProductionStageActionRequest(),
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/orders/{id}/stages/{stageId}/skip")
    fun skipStage(
        @PathVariable id: String,
        @PathVariable stageId: String,
        @RequestBody(required = false) request: ProductionStageActionRequest?,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(
            data = productionService.skipStage(
                support.parseId(id),
                support.parseId(stageId, "stageId"),
                request ?: ProductionStageActionRequest(),
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // ---------- Instances & Shipment (F210, F214–F220) ----------

    @GetMapping("/orders/{id}/instances")
    fun listInstances(@PathVariable id: String): ApiResponse<List<ProductInstanceDto>> {
        permissionGuard.requirePermission("production", "read")
        return ApiResponse(data = productionService.listInstances(support.parseId(id)))
    }

    @GetMapping("/instances/{id}")
    fun getInstance(@PathVariable id: String): ApiResponse<ProductInstanceDetailDto> {
        permissionGuard.requirePermission("production", "read")
        return ApiResponse(data = productionService.getInstanceDetail(support.parseId(id)))
    }

    @PostMapping("/instances/{id}/tests")
    fun recordTest(
        @PathVariable id: String,
        @Valid @RequestBody request: RecordInstanceTestRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ProductInstanceDetailDto>> {
        val principal = permissionGuard.requirePermission("production", "manage")
        val detail = productionService.recordTest(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = detail))
    }

    @PostMapping("/instances/{id}/remarks")
    fun recordRemark(
        @PathVariable id: String,
        @Valid @RequestBody request: RecordInstanceRemarkRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ProductInstanceDetailDto>> {
        val principal = permissionGuard.requirePermission("production", "manage")
        val detail = productionService.recordRemark(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = detail))
    }

    @PostMapping("/instances/{id}/software")
    fun addSoftware(
        @PathVariable id: String,
        @Valid @RequestBody request: AddInstanceSoftwareRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ProductInstanceDetailDto>> {
        val principal = permissionGuard.requirePermission("production", "manage")
        val detail = productionService.addSoftware(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = detail))
    }

    @PostMapping("/instances/{id}/remarks/{remarkId}/resolve")
    fun resolveRemark(
        @PathVariable id: String,
        @PathVariable remarkId: String,
        @RequestBody(required = false) request: ResolveInstanceRemarkRequest?,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductInstanceDetailDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(
            data = productionService.resolveRemark(
                support.parseId(id),
                support.parseId(remarkId, "remarkId"),
                request,
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/instances/{id}/accept")
    fun acceptInstance(
        @PathVariable id: String,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductInstanceDetailDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(data = productionService.acceptInstance(support.parseId(id), principal, GlobalExceptionHandler.currentTraceId(httpRequest)))
    }

    @PostMapping("/instances/{id}/ship")
    fun shipInstance(
        @PathVariable id: String,
        @RequestBody(required = false) request: ShipInstanceRequest?,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductInstanceDetailDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(data = productionService.shipInstance(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest)))
    }

    // ---------- Materials (F190–F193) ----------

    @GetMapping("/orders/{id}/materials")
    fun listMaterials(@PathVariable id: String): ApiResponse<List<ProductionOrderMaterialDto>> {
        permissionGuard.requirePermission("production", "read")
        return ApiResponse(data = extrasService.listMaterials(support.parseId(id)))
    }

    @PostMapping("/orders/{id}/materials/init-from-bom")
    fun initMaterialsFromBom(
        @PathVariable id: String,
        httpRequest: HttpServletRequest
    ): ApiResponse<List<ProductionOrderMaterialDto>> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(data = extrasService.initMaterialsFromBom(support.parseId(id), principal, GlobalExceptionHandler.currentTraceId(httpRequest)))
    }

    @PostMapping("/orders/{id}/materials/{materialId}/allocate")
    fun allocateMaterial(
        @PathVariable id: String,
        @PathVariable materialId: String,
        @Valid @RequestBody request: AllocateProductionMaterialRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderMaterialDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        permissionGuard.requirePermission("wms", "post")
        return ApiResponse(
            data = extrasService.allocateMaterial(
                support.parseId(id),
                support.parseId(materialId, "materialId"),
                request,
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/orders/{id}/materials/{materialId}/consume")
    fun consumeMaterial(
        @PathVariable id: String,
        @PathVariable materialId: String,
        @Valid @RequestBody request: ConsumeProductionMaterialRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProductionOrderMaterialDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(
            data = extrasService.consumeMaterial(
                support.parseId(id),
                support.parseId(materialId, "materialId"),
                request,
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // ---------- Engineering Changes (F194–F196) ----------

    @GetMapping("/orders/{id}/engineering-changes")
    fun listEngineeringChanges(@PathVariable id: String): ApiResponse<List<EngineeringChangeImpactDto>> {
        permissionGuard.requirePermission("production", "read")
        return ApiResponse(data = extrasService.listEngineeringChanges(support.parseId(id)))
    }

    @PostMapping("/orders/{id}/engineering-changes")
    fun createEngineeringChange(
        @PathVariable id: String,
        @Valid @RequestBody request: CreateEngineeringChangeRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<EngineeringChangeImpactDto>> {
        val principal = permissionGuard.requirePermission("production", "manage")
        val created = extrasService.createEngineeringChange(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @PostMapping("/engineering-changes/{changeId}/decide")
    fun decideEngineeringChange(
        @PathVariable changeId: String,
        @Valid @RequestBody request: DecideEngineeringChangeRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<EngineeringChangeImpactDto> {
        val principal = permissionGuard.requirePermission("bom", "approve")
        return ApiResponse(
            data = extrasService.decideEngineeringChange(
                support.parseId(changeId, "changeId"),
                request,
                principal,
                GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // ---------- Nonconformities (F197–F199) ----------

    @GetMapping("/nonconformities")
    fun listNonconformities(
        @RequestParam(required = false) objectType: String?,
        @RequestParam(required = false) objectId: String?,
        @RequestParam(required = false) status: String?
    ): ApiResponse<List<NonconformityDto>> {
        permissionGuard.requirePermission("production", "read")
        return ApiResponse(data = extrasService.listNonconformities(objectType, objectId, status))
    }

    @PostMapping("/nonconformities")
    fun createNonconformity(
        @Valid @RequestBody request: CreateNonconformityRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<NonconformityDto>> {
        val principal = permissionGuard.requirePermission("production", "manage")
        val created = extrasService.createNonconformity(request, principal, GlobalExceptionHandler.currentTraceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @PostMapping("/nonconformities/{id}/transition")
    fun transitionNonconformity(
        @PathVariable id: String,
        @Valid @RequestBody request: TransitionNonconformityRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<NonconformityDto> {
        val principal = permissionGuard.requirePermission("production", "manage")
        return ApiResponse(data = extrasService.transitionNonconformity(support.parseId(id), request, principal, GlobalExceptionHandler.currentTraceId(httpRequest)))
    }
}
