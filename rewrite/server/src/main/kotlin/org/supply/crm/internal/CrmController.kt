package org.supply.crm.internal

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
import org.supply.crm.api.CounterpartyContactDto
import org.supply.crm.api.CounterpartyDto
import org.supply.crm.api.CreateCounterpartyContactRequest
import org.supply.crm.api.CreateCounterpartyRequest
import org.supply.crm.api.UpdateCounterpartyRequest
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

/**
 * Контроллер вертикального среза crm: контрагенты и контакты (F149–F152).
 * Чтение: suppliers:read, изменение: suppliers:manage (docs/rewrite/02_FEATURE_INVENTORY.md).
 */
@RestController
@RequestMapping("/api/v1/crm")
class CrmController(
    private val crmService: CrmService,
    private val permissionGuard: PermissionGuard
) {

    @GetMapping("/counterparties")
    fun listCounterparties(
        @RequestParam(required = false) kind: String?,
        @RequestParam(required = false) search: String?,
        @RequestParam(required = false) archived: Boolean?,
        @RequestParam(defaultValue = "50") limit: Int,
        @RequestParam(required = false) cursor: String?
    ): ApiResponse<PageResponse<CounterpartyDto>> {
        permissionGuard.requirePermission("suppliers", "read")
        return ApiResponse(
            data = crmService.listCounterparties(
                kind = kind,
                search = search,
                archived = archived,
                limit = limit,
                cursor = cursor
            )
        )
    }

    @GetMapping("/counterparties/{id}")
    fun getCounterparty(@PathVariable id: Long): ApiResponse<CounterpartyDto> {
        permissionGuard.requirePermission("suppliers", "read")
        return ApiResponse(data = crmService.getCounterparty(id))
    }

    @PostMapping("/counterparties")
    fun createCounterparty(
        @Valid @RequestBody request: CreateCounterpartyRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<CounterpartyDto>> {
        val principal = permissionGuard.requirePermission("suppliers", "manage")
        val created = crmService.createCounterparty(
            request = request,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @PutMapping("/counterparties/{id}")
    fun updateCounterparty(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateCounterpartyRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<CounterpartyDto> {
        val principal = permissionGuard.requirePermission("suppliers", "manage")
        return ApiResponse(
            data = crmService.updateCounterparty(
                id = id,
                request = request,
                principal = principal,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @GetMapping("/counterparties/{id}/contacts")
    fun listContacts(@PathVariable id: Long): ApiResponse<List<CounterpartyContactDto>> {
        permissionGuard.requirePermission("suppliers", "read")
        return ApiResponse(data = crmService.listContacts(id))
    }

    @PostMapping("/counterparties/{id}/contacts")
    fun addContact(
        @PathVariable id: Long,
        @Valid @RequestBody request: CreateCounterpartyContactRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<CounterpartyContactDto>> {
        val principal = permissionGuard.requirePermission("suppliers", "manage")
        val created = crmService.addContact(
            counterpartyId = id,
            request = request,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }
}
