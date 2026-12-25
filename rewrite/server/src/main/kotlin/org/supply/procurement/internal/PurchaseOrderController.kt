package org.supply.procurement.internal

import jakarta.servlet.http.HttpServletRequest
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard
import org.supply.procurement.api.DeliveryCancelRequest
import org.supply.procurement.api.DeliveryCreateRequest
import org.supply.procurement.api.DeliveryDto
import org.supply.procurement.api.HistoryEntryDto
import org.supply.procurement.api.PurchaseOrderCancelRequest
import org.supply.procurement.api.PurchaseOrderCreateRequest
import org.supply.procurement.api.PurchaseOrderDto
import org.supply.procurement.api.PurchaseOrderMarkPaidRequest
import org.supply.procurement.api.PurchaseOrderUpdateRequest
import org.supply.procurement.api.PurchaseOrderVersionRequest

@RestController
@RequestMapping("/api/v1")
class PurchaseOrderController(
    private val service: PurchaseOrderService,
    private val permissionGuard: PermissionGuard
) {
    private fun traceId(req: HttpServletRequest): String = GlobalExceptionHandler.currentTraceId(req)

    private fun requireRead() = permissionGuard.requireAnyPermission(
        "suppliers" to "read",
        "suppliers" to "order",
        "suppliers" to "manage",
        "demands" to "read_any",
        "demands" to "manage"
    )

    private fun requireManage() = permissionGuard.requireAnyPermission(
        "suppliers" to "order",
        "suppliers" to "manage",
        "demands" to "manage"
    )

    // F257
    @GetMapping("/purchase-orders")
    fun list(
        @RequestParam(required = false) supplierId: String?,
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) search: String?,
        @RequestParam(defaultValue = "50") limit: Int,
        @RequestParam(required = false) cursor: String?
    ): ApiResponse<PageResponse<PurchaseOrderDto>> {
        requireRead()
        return ApiResponse(data = service.list(supplierId, status, search, limit, cursor))
    }

    // F258
    @PostMapping("/purchase-orders")
    fun create(
        @RequestBody request: PurchaseOrderCreateRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<PurchaseOrderDto>> {
        val actor = requireManage()
        val created = service.create(request, idempotencyKey, actor, traceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // F259
    @GetMapping("/purchase-orders/{id}")
    fun get(@PathVariable id: String): ApiResponse<PurchaseOrderDto> {
        requireRead()
        return ApiResponse(data = service.get(id))
    }

    // F260
    @PutMapping("/purchase-orders/{id}")
    fun update(
        @PathVariable id: String,
        @RequestBody request: PurchaseOrderUpdateRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<PurchaseOrderDto> {
        val actor = requireManage()
        return ApiResponse(data = service.update(id, request, actor, traceId(httpRequest)))
    }

    // F261
    @PostMapping("/purchase-orders/{id}/submit")
    fun submit(
        @PathVariable id: String,
        @RequestBody request: PurchaseOrderVersionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<PurchaseOrderDto> {
        val actor = requireManage()
        return ApiResponse(data = service.submit(id, request, actor, traceId(httpRequest)))
    }

    // F262
    @PostMapping("/purchase-orders/{id}/approve")
    fun approve(
        @PathVariable id: String,
        @RequestBody request: PurchaseOrderVersionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<PurchaseOrderDto> {
        val actor = permissionGuard.requireAnyPermission("suppliers" to "manage", "demands" to "approve")
        return ApiResponse(data = service.approve(id, request, actor, traceId(httpRequest)))
    }

    // F263
    @PostMapping("/purchase-orders/{id}/send")
    fun send(
        @PathVariable id: String,
        @RequestBody request: PurchaseOrderVersionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<PurchaseOrderDto> {
        val actor = requireManage()
        return ApiResponse(data = service.send(id, request, actor, traceId(httpRequest)))
    }

    // F264
    @PostMapping("/purchase-orders/{id}/close")
    fun close(
        @PathVariable id: String,
        @RequestBody request: PurchaseOrderVersionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<PurchaseOrderDto> {
        val actor = requireManage()
        return ApiResponse(data = service.close(id, request, actor, traceId(httpRequest)))
    }

    // F265
    @PostMapping("/purchase-orders/{id}/cancel")
    fun cancel(
        @PathVariable id: String,
        @RequestBody request: PurchaseOrderCancelRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<PurchaseOrderDto> {
        val actor = requireManage()
        return ApiResponse(data = service.cancel(id, request, actor, traceId(httpRequest)))
    }

    // F266
    @PostMapping("/purchase-orders/{id}/mark-paid")
    fun markPaid(
        @PathVariable id: String,
        @RequestBody request: PurchaseOrderMarkPaidRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<PurchaseOrderDto> {
        val actor = requireManage()
        return ApiResponse(data = service.markPaid(id, request, actor, traceId(httpRequest)))
    }

    // F267
    @GetMapping("/purchase-orders/{id}/history")
    fun history(@PathVariable id: String): ApiResponse<List<HistoryEntryDto>> {
        requireRead()
        return ApiResponse(data = service.getHistory(id))
    }

    // F268
    @GetMapping("/purchase-orders/{id}/deliveries")
    fun deliveriesByOrder(@PathVariable id: String): ApiResponse<List<DeliveryDto>> {
        requireRead()
        return ApiResponse(data = service.listDeliveries(id))
    }

    // F269
    @PostMapping("/purchase-orders/{id}/deliveries")
    fun createDelivery(
        @PathVariable id: String,
        @RequestBody request: DeliveryCreateRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<DeliveryDto>> {
        val actor = requireManage()
        val created = service.createDelivery(id, request, idempotencyKey, actor, traceId(httpRequest))
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    // F270
    @GetMapping("/purchase-deliveries")
    fun allDeliveries(@RequestParam(required = false) purchaseOrderId: String?): ApiResponse<List<DeliveryDto>> {
        requireRead()
        return ApiResponse(data = service.listDeliveries(purchaseOrderId))
    }

    // F271
    @PostMapping("/purchase-deliveries/{id}/cancel")
    fun cancelDelivery(
        @PathVariable id: String,
        @RequestBody request: DeliveryCancelRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<DeliveryDto> {
        val actor = requireManage()
        return ApiResponse(data = service.cancelDelivery(id, request, actor, traceId(httpRequest)))
    }
}
