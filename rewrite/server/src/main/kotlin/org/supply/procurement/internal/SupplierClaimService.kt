package org.supply.procurement.internal

import jakarta.servlet.http.HttpServletRequest
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.platform.api.ApiResponse
import org.supply.platform.error.ConflictException
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.PermissionGuard
import org.supply.platform.security.SubjectPrincipal
import org.supply.procurement.api.HistoryEntryDto
import org.supply.procurement.api.SupplierClaimCreateRequest
import org.supply.procurement.api.SupplierClaimDto
import org.supply.procurement.api.SupplierClaimTransitionRequest
import java.math.BigDecimal
import java.time.OffsetDateTime

@Service
class SupplierClaimService(
    private val dsl: DSLContext,
    private val support: ProcurementSupport
) {
    private val allowedTransitions = mapOf(
        "OPEN" to setOf("SENT", "IN_REVIEW", "CANCELLED"),
        "SENT" to setOf("IN_REVIEW", "RESOLVED", "REJECTED", "CANCELLED"),
        "IN_REVIEW" to setOf("RESOLVED", "REJECTED", "CLOSED", "CANCELLED"),
        "RESOLVED" to setOf("CLOSED"),
        "REJECTED" to setOf("CLOSED", "IN_REVIEW")
    )

    private val allowedTypes = setOf("SHORTAGE", "DEFECT", "DELAY", "PRICE_DISCREPANCY", "WRONG_ITEM", "OTHER")

    fun list(status: String?): List<SupplierClaimDto> {
        val cond = if (!status.isNullOrBlank()) {
            C_STATUS.eq(status.trim().uppercase())
        } else {
            DSL.noCondition()
        }
        val rows = dsl.select(
            C_ID, C_NUMBER, C_SUPPLIER_ID, C_PO_ID, C_RECEIPT_ID, C_TYPE, C_TITLE, C_DESC,
            C_AMOUNT, C_CURRENCY, C_RESOLUTION, C_STATUS, C_CLOSED_AT, C_CREATED_BY,
            C_CREATED_AT, C_UPDATED_AT, C_VERSION
        )
            .from(CLAIMS)
            .where(cond)
            .orderBy(C_ID.desc())
            .limit(200)
            .fetch()
        val supplierNames = if (rows.isEmpty()) emptyMap() else {
            dsl.select(CP_ID, CP_NAME)
                .from(COUNTERPARTIES)
                .where(CP_ID.`in`(rows.map { it.get(C_SUPPLIER_ID) }.distinct()))
                .fetchMap(CP_ID, CP_NAME)
        }
        return rows.map { r ->
            SupplierClaimDto(
                id = r.get(C_ID).toString(),
                number = r.get(C_NUMBER),
                supplierId = r.get(C_SUPPLIER_ID).toString(),
                supplierName = supplierNames[r.get(C_SUPPLIER_ID)],
                purchaseOrderId = r.get(C_PO_ID)?.toString(),
                wmsReceiptId = r.get(C_RECEIPT_ID)?.toString(),
                claimType = r.get(C_TYPE),
                title = r.get(C_TITLE),
                description = r.get(C_DESC),
                claimedAmount = r.get(C_AMOUNT)?.let { support.formatMoney(it) },
                currency = r.get(C_CURRENCY),
                resolution = r.get(C_RESOLUTION),
                status = r.get(C_STATUS),
                closedAt = support.formatDateTime(r.get(C_CLOSED_AT)),
                createdBy = r.get(C_CREATED_BY).toString(),
                createdAt = support.formatDateTime(r.get(C_CREATED_AT))!!,
                updatedAt = support.formatDateTime(r.get(C_UPDATED_AT))!!,
                version = r.get(C_VERSION).toString()
            )
        }
    }

    fun get(idRaw: String): SupplierClaimDto {
        val id = support.parseId(idRaw, "claimId")
        val r = dsl.select(
            C_ID, C_NUMBER, C_SUPPLIER_ID, C_PO_ID, C_RECEIPT_ID, C_TYPE, C_TITLE, C_DESC,
            C_AMOUNT, C_CURRENCY, C_RESOLUTION, C_STATUS, C_CLOSED_AT, C_CREATED_BY,
            C_CREATED_AT, C_UPDATED_AT, C_VERSION
        )
            .from(CLAIMS)
            .where(C_ID.eq(id))
            .fetchOne()
            ?: throw NotFoundException("Претензия $id не найдена")

        val supplierName = dsl.select(CP_NAME).from(COUNTERPARTIES)
            .where(CP_ID.eq(r.get(C_SUPPLIER_ID))).fetchOne(CP_NAME)

        val history = dsl.select(CH_ID, CH_CLAIM_ID, CH_ACTION, CH_FROM, CH_TO, CH_COMMENT, CH_ACTOR_ID, CH_CREATED_AT)
            .from(CLAIM_HISTORY)
            .where(CH_CLAIM_ID.eq(id))
            .orderBy(CH_ID.asc())
            .fetch()
            .map {
                HistoryEntryDto(
                    id = it.get(CH_ID).toString(),
                    entityId = it.get(CH_CLAIM_ID).toString(),
                    action = it.get(CH_ACTION),
                    fromStatus = it.get(CH_FROM),
                    toStatus = it.get(CH_TO),
                    comment = it.get(CH_COMMENT),
                    actorId = it.get(CH_ACTOR_ID).toString(),
                    createdAt = support.formatDateTime(it.get(CH_CREATED_AT))!!
                )
            }

        return SupplierClaimDto(
            id = r.get(C_ID).toString(),
            number = r.get(C_NUMBER),
            supplierId = r.get(C_SUPPLIER_ID).toString(),
            supplierName = supplierName,
            purchaseOrderId = r.get(C_PO_ID)?.toString(),
            wmsReceiptId = r.get(C_RECEIPT_ID)?.toString(),
            claimType = r.get(C_TYPE),
            title = r.get(C_TITLE),
            description = r.get(C_DESC),
            claimedAmount = r.get(C_AMOUNT)?.let { support.formatMoney(it) },
            currency = r.get(C_CURRENCY),
            resolution = r.get(C_RESOLUTION),
            status = r.get(C_STATUS),
            closedAt = support.formatDateTime(r.get(C_CLOSED_AT)),
            createdBy = r.get(C_CREATED_BY).toString(),
            createdAt = support.formatDateTime(r.get(C_CREATED_AT))!!,
            updatedAt = support.formatDateTime(r.get(C_UPDATED_AT))!!,
            version = r.get(C_VERSION).toString(),
            history = history
        )
    }

    @Transactional
    fun create(
        request: SupplierClaimCreateRequest,
        idempotencyKey: String?,
        actor: SubjectPrincipal,
        traceId: String
    ): SupplierClaimDto = support.executeIdempotent(
        actorId = actor.userId,
        operation = "procurement.claims.create",
        clientKey = idempotencyKey,
        method = "POST",
        path = "/api/v1/supplier-claims",
        body = request,
        status = 201,
        responseType = SupplierClaimDto::class.java
    ) {
        val claimType = request.claimType.trim().uppercase()
        if (claimType !in allowedTypes) {
            throw ValidationException("Недопустимый тип претензии: $claimType")
        }
        val title = support.requireNonBlank(request.title, "title")
        val description = support.requireNonBlank(request.description, "description")
        val supplierId = support.parseId(request.supplierId, "supplierId")
        val poId = support.parseOptionalId(request.purchaseOrderId, "purchaseOrderId")
        val receiptId = support.parseOptionalId(request.wmsReceiptId, "wmsReceiptId")
        val amount = support.parseOptionalDecimal(request.claimedAmount, "claimedAmount")
        val number = request.number?.trim()?.takeIf { it.isNotEmpty() } ?: support.generateNumber("CLM")
        val now = support.nowUtc()

        val id = dsl.insertInto(CLAIMS)
            .set(C_NUMBER, number)
            .set(C_SUPPLIER_ID, supplierId)
            .set(C_PO_ID, poId)
            .set(C_RECEIPT_ID, receiptId)
            .set(C_TYPE, claimType)
            .set(C_TITLE, title)
            .set(C_DESC, description)
            .set(C_AMOUNT, amount)
            .set(C_CURRENCY, request.currency.trim().ifEmpty { "RUB" }.uppercase())
            .set(C_STATUS, "OPEN")
            .set(C_CREATED_BY, actor.userId)
            .set(C_CREATED_AT, now)
            .set(C_UPDATED_AT, now)
            .set(C_VERSION, 0L)
            .returning(C_ID)
            .fetchOne()!!.get(C_ID)

        recordHistory(id, "CREATED", null, "OPEN", description, actor.userId, now)
        support.audit(actor.userId, "SUPPLIER_CLAIM_CREATED", "supplier_claim", id, traceId, mapOf("number" to number))
        get(id.toString())
    }

    @Transactional
    fun transition(
        idRaw: String,
        request: SupplierClaimTransitionRequest,
        actor: SubjectPrincipal,
        traceId: String
    ): SupplierClaimDto {
        val id = support.parseId(idRaw, "claimId")
        val version = support.parseVersion(request.version)
        val toStatus = request.toStatus.trim().uppercase()
        val current = get(id.toString())
        val allowed = allowedTransitions[current.status].orEmpty()
        if (toStatus !in allowed) {
            throw ConflictException("Недопустимый переход претензии из ${current.status} в $toStatus", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val isClosing = toStatus in setOf("CLOSED", "CANCELLED")
        val updated = dsl.update(CLAIMS)
            .set(C_STATUS, toStatus)
            .set(C_RESOLUTION, request.resolution ?: current.resolution)
            .set(C_CLOSED_BY, if (isClosing) actor.userId else null)
            .set(C_CLOSED_AT, if (isClosing) now else null)
            .set(C_UPDATED_AT, now)
            .set(C_VERSION, C_VERSION.plus(1))
            .where(C_ID.eq(id).and(C_VERSION.eq(version)))
            .execute()
        if (updated == 0) {
            throw ConflictException("Претензия изменена другим пользователем", code = "VERSION_CONFLICT")
        }
        recordHistory(id, "STATUS_$toStatus", current.status, toStatus, request.comment ?: request.resolution, actor.userId, now)
        support.audit(actor.userId, "SUPPLIER_CLAIM_TRANSITION", "supplier_claim", id, traceId, mapOf("toStatus" to toStatus))
        return get(id.toString())
    }

    private fun recordHistory(
        claimId: Long,
        action: String,
        fromStatus: String?,
        toStatus: String?,
        comment: String?,
        actorId: Long,
        now: OffsetDateTime
    ) {
        dsl.insertInto(CLAIM_HISTORY)
            .set(CH_CLAIM_ID, claimId)
            .set(CH_ACTION, action)
            .set(CH_FROM, fromStatus)
            .set(CH_TO, toStatus)
            .set(CH_COMMENT, comment)
            .set(CH_ACTOR_ID, actorId)
            .set(CH_CREATED_AT, now)
            .execute()
    }

    companion object {
        private val CLAIMS = DSL.table(DSL.name("procurement", "supplier_claims"))
        private val C_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val C_NUMBER = DSL.field(DSL.name("number"), String::class.java)
        private val C_SUPPLIER_ID = DSL.field(DSL.name("supplier_id"), Long::class.javaObjectType)
        private val C_PO_ID = DSL.field(DSL.name("purchase_order_id"), Long::class.javaObjectType)
        private val C_RECEIPT_ID = DSL.field(DSL.name("wms_receipt_id"), Long::class.javaObjectType)
        private val C_TYPE = DSL.field(DSL.name("claim_type"), String::class.java)
        private val C_TITLE = DSL.field(DSL.name("title"), String::class.java)
        private val C_DESC = DSL.field(DSL.name("description"), String::class.java)
        private val C_AMOUNT = DSL.field(DSL.name("claimed_amount"), BigDecimal::class.java)
        private val C_CURRENCY = DSL.field(DSL.name("currency"), String::class.java)
        private val C_RESOLUTION = DSL.field(DSL.name("resolution"), String::class.java)
        private val C_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val C_CLOSED_BY = DSL.field(DSL.name("closed_by"), Long::class.javaObjectType)
        private val C_CLOSED_AT = DSL.field(DSL.name("closed_at"), OffsetDateTime::class.java)
        private val C_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val C_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)
        private val C_UPDATED_AT = DSL.field(DSL.name("updated_at"), OffsetDateTime::class.java)
        private val C_VERSION = DSL.field(DSL.name("version"), Long::class.javaObjectType)

        private val CLAIM_HISTORY = DSL.table(DSL.name("procurement", "supplier_claim_history"))
        private val CH_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val CH_CLAIM_ID = DSL.field(DSL.name("claim_id"), Long::class.javaObjectType)
        private val CH_ACTION = DSL.field(DSL.name("action"), String::class.java)
        private val CH_FROM = DSL.field(DSL.name("from_status"), String::class.java)
        private val CH_TO = DSL.field(DSL.name("to_status"), String::class.java)
        private val CH_COMMENT = DSL.field(DSL.name("comment"), String::class.java)
        private val CH_ACTOR_ID = DSL.field(DSL.name("actor_id"), Long::class.javaObjectType)
        private val CH_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val COUNTERPARTIES = DSL.table(DSL.name("crm", "counterparties"))
        private val CP_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val CP_NAME = DSL.field(DSL.name("name"), String::class.java)
    }
}

@RestController
@RequestMapping("/api/v1/supplier-claims")
class SupplierClaimController(
    private val service: SupplierClaimService,
    private val permissionGuard: PermissionGuard
) {
    private fun traceId(req: HttpServletRequest): String = GlobalExceptionHandler.currentTraceId(req)

    @GetMapping
    fun list(@RequestParam(required = false) status: String?): ApiResponse<List<SupplierClaimDto>> {
        permissionGuard.requireAnyPermission("suppliers" to "read", "suppliers" to "manage", "demands" to "manage")
        return ApiResponse(data = service.list(status))
    }

    @PostMapping
    fun create(
        @RequestBody request: SupplierClaimCreateRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<SupplierClaimDto>> {
        val actor = permissionGuard.requireAnyPermission("suppliers" to "update", "suppliers" to "manage")
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse(data = service.create(request, idempotencyKey, actor, traceId(httpRequest))))
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: String): ApiResponse<SupplierClaimDto> {
        permissionGuard.requireAnyPermission("suppliers" to "read", "suppliers" to "manage", "demands" to "manage")
        return ApiResponse(data = service.get(id))
    }

    @PostMapping("/{id}/transition")
    fun transition(
        @PathVariable id: String,
        @RequestBody request: SupplierClaimTransitionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<SupplierClaimDto> {
        val actor = permissionGuard.requireAnyPermission("suppliers" to "update", "suppliers" to "manage")
        return ApiResponse(data = service.transition(id, request, actor, traceId(httpRequest)))
    }
}
