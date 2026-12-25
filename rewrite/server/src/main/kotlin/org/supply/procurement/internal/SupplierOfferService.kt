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
import org.supply.procurement.api.SupplierOfferComparisonDto
import org.supply.procurement.api.SupplierOfferComparisonItemDto
import org.supply.procurement.api.SupplierOfferCreateRequest
import org.supply.procurement.api.SupplierOfferDecisionRequest
import org.supply.procurement.api.SupplierOfferDto
import org.supply.procurement.api.SupplierOfferLineDto
import org.supply.procurement.api.SupplierOfferStatusRequest
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.OffsetDateTime

@Service
class SupplierOfferService(
    private val dsl: DSLContext,
    private val support: ProcurementSupport
) {
    fun list(demandIdRaw: String?, supplierIdRaw: String?, status: String?): List<SupplierOfferDto> {
        var cond = DSL.noCondition()
        support.parseOptionalId(demandIdRaw, "demandId")?.let { cond = cond.and(SO_DEMAND_ID.eq(it)) }
        support.parseOptionalId(supplierIdRaw, "supplierId")?.let { cond = cond.and(SO_SUPPLIER_ID.eq(it)) }
        if (!status.isNullOrBlank()) cond = cond.and(SO_STATUS.eq(status.trim().uppercase()))

        val rows = dsl.select(
            SO_ID, SO_DEMAND_ID, SO_SUPPLIER_ID, SO_NUMBER, SO_CURRENCY, SO_TOTAL_AMOUNT,
            SO_DELIVERY_DAYS, SO_PROMISED_DATE, SO_PAYMENT_TERMS, SO_INVOICE_BLOB_ID, SO_INVOICE_FILE_NAME,
            SO_STATUS, SO_DECISION_COMMENT, SO_SELECTED_AT, SO_NOTES, SO_CREATED_BY, SO_CREATED_AT,
            SO_UPDATED_AT, SO_VERSION
        )
            .from(OFFERS)
            .where(cond)
            .orderBy(SO_ID.desc())
            .limit(200)
            .fetch()

        val supplierNames = if (rows.isEmpty()) emptyMap() else {
            dsl.select(CP_ID, CP_NAME)
                .from(COUNTERPARTIES)
                .where(CP_ID.`in`(rows.map { it.get(SO_SUPPLIER_ID) }.distinct()))
                .fetchMap(CP_ID, CP_NAME)
        }
        return rows.map { r -> mapHeader(r, supplierNames[r.get(SO_SUPPLIER_ID)], emptyList()) }
    }

    fun get(idRaw: String): SupplierOfferDto {
        val id = support.parseId(idRaw, "offerId")
        val r = dsl.select(
            SO_ID, SO_DEMAND_ID, SO_SUPPLIER_ID, SO_NUMBER, SO_CURRENCY, SO_TOTAL_AMOUNT,
            SO_DELIVERY_DAYS, SO_PROMISED_DATE, SO_PAYMENT_TERMS, SO_INVOICE_BLOB_ID, SO_INVOICE_FILE_NAME,
            SO_STATUS, SO_DECISION_COMMENT, SO_SELECTED_AT, SO_NOTES, SO_CREATED_BY, SO_CREATED_AT,
            SO_UPDATED_AT, SO_VERSION
        )
            .from(OFFERS)
            .where(SO_ID.eq(id))
            .fetchOne()
            ?: throw NotFoundException("Предложение поставщика $id не найдено")

        val supplierName = dsl.select(CP_NAME).from(COUNTERPARTIES)
            .where(CP_ID.eq(r.get(SO_SUPPLIER_ID))).fetchOne(CP_NAME)

        val lines = dsl.select(
            SOL_ID, SOL_OFFER_ID, SOL_DEMAND_LINE_ID, SOL_NOM_ID, SOL_QTY, SOL_UNIT,
            SOL_PRICE, SOL_VAT_RATE, SOL_VAT_INCLUDED, SOL_TOTAL, SOL_NOTES
        )
            .from(OFFER_LINES)
            .where(SOL_OFFER_ID.eq(id))
            .orderBy(SOL_ID.asc())
            .fetch()
            .map { l ->
                SupplierOfferLineDto(
                    id = l.get(SOL_ID).toString(),
                    offerId = l.get(SOL_OFFER_ID).toString(),
                    demandLineId = l.get(SOL_DEMAND_LINE_ID)?.toString(),
                    nomenclatureId = l.get(SOL_NOM_ID).toString(),
                    quantity = support.formatDecimal(l.get(SOL_QTY)) ?: "0",
                    unit = l.get(SOL_UNIT),
                    unitPrice = support.formatDecimal(l.get(SOL_PRICE)) ?: "0",
                    vatRate = support.formatDecimal(l.get(SOL_VAT_RATE)) ?: "0",
                    vatIncluded = l.get(SOL_VAT_INCLUDED),
                    lineTotal = support.formatMoney(l.get(SOL_TOTAL)),
                    notes = l.get(SOL_NOTES)
                )
            }
        return mapHeader(r, supplierName, lines)
    }

    @Transactional
    fun create(
        request: SupplierOfferCreateRequest,
        idempotencyKey: String?,
        actor: SubjectPrincipal,
        traceId: String
    ): SupplierOfferDto = support.executeIdempotent(
        actorId = actor.userId,
        operation = "procurement.offers.create",
        clientKey = idempotencyKey,
        method = "POST",
        path = "/api/v1/supplier-offers",
        body = request,
        status = 201,
        responseType = SupplierOfferDto::class.java
    ) {
        if (request.lines.isEmpty()) {
            throw ValidationException("Предложение должно содержать хотя бы одну строку")
        }
        val demandId = support.parseId(request.demandId, "demandId")
        val supplierId = support.parseId(request.supplierId, "supplierId")
        val now = support.nowUtc()

        val id = dsl.insertInto(OFFERS)
            .set(SO_DEMAND_ID, demandId)
            .set(SO_SUPPLIER_ID, supplierId)
            .set(SO_NUMBER, request.offerNumber?.trim())
            .set(SO_CURRENCY, request.currency.trim().ifEmpty { "RUB" }.uppercase())
            .set(SO_TOTAL_AMOUNT, BigDecimal.ZERO)
            .set(SO_DELIVERY_DAYS, request.deliveryDays)
            .set(SO_PROMISED_DATE, support.parseOptionalDate(request.promisedDeliveryDate, "promisedDeliveryDate"))
            .set(SO_PAYMENT_TERMS, request.paymentTerms?.trim())
            .set(SO_STATUS, "RECEIVED")
            .set(SO_NOTES, request.notes?.trim())
            .set(SO_CREATED_BY, actor.userId)
            .set(SO_CREATED_AT, now)
            .set(SO_UPDATED_AT, now)
            .set(SO_VERSION, 0L)
            .returning(SO_ID)
            .fetchOne()!!.get(SO_ID)

        var total = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        for (line in request.lines) {
            val qty = support.parsePositiveDecimal(line.quantity, "quantity")
            val price = support.parseNonNegativeDecimal(line.unitPrice, "unitPrice")
            val vatRate = support.parseNonNegativeDecimal(line.vatRate.ifBlank { "0" }, "vatRate")
            val calc = InvoiceReconciliationCalculator.calculateLineAmounts(qty, price, vatRate, line.vatIncluded)
            total = total.add(if (line.vatIncluded) calc.lineTotal else calc.lineTotal.add(calc.vatAmount))

            dsl.insertInto(OFFER_LINES)
                .set(SOL_OFFER_ID, id)
                .set(SOL_DEMAND_LINE_ID, support.parseOptionalId(line.demandLineId, "demandLineId"))
                .set(SOL_NOM_ID, support.parseId(line.nomenclatureId, "nomenclatureId"))
                .set(SOL_QTY, qty)
                .set(SOL_UNIT, line.unit.trim().ifEmpty { "PCS" })
                .set(SOL_PRICE, price)
                .set(SOL_VAT_RATE, vatRate)
                .set(SOL_VAT_INCLUDED, line.vatIncluded)
                .set(SOL_TOTAL, calc.lineTotal)
                .set(SOL_NOTES, line.notes?.trim())
                .execute()
        }

        dsl.update(OFFERS).set(SO_TOTAL_AMOUNT, total).where(SO_ID.eq(id)).execute()
        recordHistory(id, "CREATED", null, "RECEIVED", null, actor.userId, now)
        support.audit(actor.userId, "SUPPLIER_OFFER_CREATED", "supplier_offer", id, traceId)
        get(id.toString())
    }

    @Transactional
    fun select(idRaw: String, request: SupplierOfferDecisionRequest, actor: SubjectPrincipal, traceId: String): SupplierOfferDto {
        val id = support.parseId(idRaw, "offerId")
        val version = support.parseVersion(request.version)
        val current = get(id.toString())
        val demandId = current.demandId.toLong()
        val now = support.nowUtc()

        // Сбрасываем предыдущий SELECTED по той же потребности
        dsl.update(OFFERS)
            .set(SO_STATUS, "SHORTLISTED")
            .set(SO_UPDATED_AT, now)
            .set(SO_VERSION, SO_VERSION.plus(1))
            .where(SO_DEMAND_ID.eq(demandId).and(SO_STATUS.eq("SELECTED")).and(SO_ID.ne(id)))
            .execute()

        val updated = dsl.update(OFFERS)
            .set(SO_STATUS, "SELECTED")
            .set(SO_DECISION_COMMENT, request.comment)
            .set(SO_SELECTED_BY, actor.userId)
            .set(SO_SELECTED_AT, now)
            .set(SO_UPDATED_AT, now)
            .set(SO_VERSION, SO_VERSION.plus(1))
            .where(SO_ID.eq(id).and(SO_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Предложение изменено другим пользователем", code = "VERSION_CONFLICT")
        recordHistory(id, "SELECTED", current.status, "SELECTED", request.comment, actor.userId, now)
        support.audit(actor.userId, "SUPPLIER_OFFER_SELECTED", "supplier_offer", id, traceId)
        return get(id.toString())
    }

    @Transactional
    fun updateStatus(idRaw: String, request: SupplierOfferStatusRequest, actor: SubjectPrincipal, traceId: String): SupplierOfferDto {
        val id = support.parseId(idRaw, "offerId")
        val version = support.parseVersion(request.version)
        val target = request.status.trim().uppercase()
        if (target !in setOf("RECEIVED", "SHORTLISTED", "NEEDS_REVISION", "REJECTED")) {
            throw ValidationException("Недопустимый статус предложения: $target")
        }
        val current = get(id.toString())
        val now = support.nowUtc()
        val updated = dsl.update(OFFERS)
            .set(SO_STATUS, target)
            .set(SO_DECISION_COMMENT, request.reason)
            .set(SO_UPDATED_AT, now)
            .set(SO_VERSION, SO_VERSION.plus(1))
            .where(SO_ID.eq(id).and(SO_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Предложение изменено другим пользователем", code = "VERSION_CONFLICT")
        recordHistory(id, "STATUS_$target", current.status, target, request.reason, actor.userId, now)
        support.audit(actor.userId, "SUPPLIER_OFFER_STATUS", "supplier_offer", id, traceId, mapOf("status" to target))
        return get(id.toString())
    }

    fun compareForDemand(demandIdRaw: String): SupplierOfferComparisonDto {
        val demandId = support.parseId(demandIdRaw, "demandId")
        val requiredDate = dsl.select(D_REQUIRED_DATE).from(DEMANDS).where(D_ID.eq(demandId)).fetchOne(D_REQUIRED_DATE)
        val offers = list(demandId.toString(), null, null)
        val minPrice = offers.mapNotNull { it.totalAmount.toBigDecimalOrNull() }.minOrNull()
        val minDays = offers.mapNotNull { it.deliveryDays }.minOrNull()

        val items = offers.map { o ->
            val promised = o.promisedDeliveryDate?.let { LocalDate.parse(it) }
            val late = requiredDate != null && promised != null && promised.isAfter(requiredDate)
            val price = o.totalAmount.toBigDecimalOrNull()
            SupplierOfferComparisonItemDto(
                offerId = o.id,
                supplierId = o.supplierId,
                supplierName = o.supplierName ?: "Поставщик #${o.supplierId}",
                status = o.status,
                currency = o.currency,
                totalAmount = o.totalAmount,
                deliveryDays = o.deliveryDays,
                promisedDeliveryDate = o.promisedDeliveryDate,
                paymentTerms = o.paymentTerms,
                lateDeliveryWarning = late,
                isLowestPrice = minPrice != null && price != null && price.compareTo(minPrice) == 0,
                isFastestDelivery = minDays != null && o.deliveryDays == minDays,
                version = o.version
            )
        }
        return SupplierOfferComparisonDto(
            demandId = demandId.toString(),
            requiredDate = requiredDate?.toString(),
            items = items
        )
    }

    fun getHistory(idRaw: String): List<HistoryEntryDto> {
        val id = support.parseId(idRaw, "offerId")
        return dsl.select(SOH_ID, SOH_OFFER_ID, SOH_ACTION, SOH_FROM, SOH_TO, SOH_COMMENT, SOH_ACTOR_ID, SOH_CREATED_AT)
            .from(OFFER_HISTORY)
            .where(SOH_OFFER_ID.eq(id))
            .orderBy(SOH_ID.asc())
            .fetch()
            .map {
                HistoryEntryDto(
                    id = it.get(SOH_ID).toString(),
                    entityId = it.get(SOH_OFFER_ID).toString(),
                    action = it.get(SOH_ACTION),
                    fromStatus = it.get(SOH_FROM),
                    toStatus = it.get(SOH_TO),
                    comment = it.get(SOH_COMMENT),
                    actorId = it.get(SOH_ACTOR_ID).toString(),
                    createdAt = support.formatDateTime(it.get(SOH_CREATED_AT))!!
                )
            }
    }

    private fun mapHeader(r: org.jooq.Record, supplierName: String?, lines: List<SupplierOfferLineDto>) =
        SupplierOfferDto(
            id = r.get(SO_ID).toString(),
            demandId = r.get(SO_DEMAND_ID).toString(),
            supplierId = r.get(SO_SUPPLIER_ID).toString(),
            supplierName = supplierName,
            offerNumber = r.get(SO_NUMBER),
            currency = r.get(SO_CURRENCY),
            totalAmount = support.formatMoney(r.get(SO_TOTAL_AMOUNT)),
            deliveryDays = r.get(SO_DELIVERY_DAYS),
            promisedDeliveryDate = r.get(SO_PROMISED_DATE)?.toString(),
            paymentTerms = r.get(SO_PAYMENT_TERMS),
            hasInvoiceFile = r.get(SO_INVOICE_BLOB_ID) != null,
            invoiceFileName = r.get(SO_INVOICE_FILE_NAME),
            status = r.get(SO_STATUS),
            decisionComment = r.get(SO_DECISION_COMMENT),
            selectedAt = support.formatDateTime(r.get(SO_SELECTED_AT)),
            notes = r.get(SO_NOTES),
            createdBy = r.get(SO_CREATED_BY).toString(),
            createdAt = support.formatDateTime(r.get(SO_CREATED_AT))!!,
            updatedAt = support.formatDateTime(r.get(SO_UPDATED_AT))!!,
            version = r.get(SO_VERSION).toString(),
            lines = lines
        )

    private fun recordHistory(offerId: Long, action: String, fromStatus: String?, toStatus: String?, comment: String?, actorId: Long, now: OffsetDateTime) {
        dsl.insertInto(OFFER_HISTORY)
            .set(SOH_OFFER_ID, offerId)
            .set(SOH_ACTION, action)
            .set(SOH_FROM, fromStatus)
            .set(SOH_TO, toStatus)
            .set(SOH_COMMENT, comment)
            .set(SOH_ACTOR_ID, actorId)
            .set(SOH_CREATED_AT, now)
            .execute()
    }

    companion object {
        private val OFFERS = DSL.table(DSL.name("procurement", "supplier_offers"))
        private val SO_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val SO_DEMAND_ID = DSL.field(DSL.name("demand_id"), Long::class.javaObjectType)
        private val SO_SUPPLIER_ID = DSL.field(DSL.name("supplier_id"), Long::class.javaObjectType)
        private val SO_NUMBER = DSL.field(DSL.name("offer_number"), String::class.java)
        private val SO_CURRENCY = DSL.field(DSL.name("currency"), String::class.java)
        private val SO_TOTAL_AMOUNT = DSL.field(DSL.name("total_amount"), BigDecimal::class.java)
        private val SO_DELIVERY_DAYS = DSL.field(DSL.name("delivery_days"), Int::class.javaObjectType)
        private val SO_PROMISED_DATE = DSL.field(DSL.name("promised_delivery_date"), LocalDate::class.java)
        private val SO_PAYMENT_TERMS = DSL.field(DSL.name("payment_terms"), String::class.java)
        private val SO_INVOICE_BLOB_ID = DSL.field(DSL.name("invoice_blob_id"), Long::class.javaObjectType)
        private val SO_INVOICE_FILE_NAME = DSL.field(DSL.name("invoice_file_name"), String::class.java)
        private val SO_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val SO_DECISION_COMMENT = DSL.field(DSL.name("decision_comment"), String::class.java)
        private val SO_SELECTED_BY = DSL.field(DSL.name("selected_by"), Long::class.javaObjectType)
        private val SO_SELECTED_AT = DSL.field(DSL.name("selected_at"), OffsetDateTime::class.java)
        private val SO_NOTES = DSL.field(DSL.name("notes"), String::class.java)
        private val SO_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val SO_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)
        private val SO_UPDATED_AT = DSL.field(DSL.name("updated_at"), OffsetDateTime::class.java)
        private val SO_VERSION = DSL.field(DSL.name("version"), Long::class.javaObjectType)

        private val OFFER_LINES = DSL.table(DSL.name("procurement", "supplier_offer_lines"))
        private val SOL_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val SOL_OFFER_ID = DSL.field(DSL.name("offer_id"), Long::class.javaObjectType)
        private val SOL_DEMAND_LINE_ID = DSL.field(DSL.name("demand_line_id"), Long::class.javaObjectType)
        private val SOL_NOM_ID = DSL.field(DSL.name("nomenclature_id"), Long::class.javaObjectType)
        private val SOL_QTY = DSL.field(DSL.name("quantity"), BigDecimal::class.java)
        private val SOL_UNIT = DSL.field(DSL.name("unit"), String::class.java)
        private val SOL_PRICE = DSL.field(DSL.name("unit_price"), BigDecimal::class.java)
        private val SOL_VAT_RATE = DSL.field(DSL.name("vat_rate"), BigDecimal::class.java)
        private val SOL_VAT_INCLUDED = DSL.field(DSL.name("vat_included"), Boolean::class.javaObjectType)
        private val SOL_TOTAL = DSL.field(DSL.name("line_total"), BigDecimal::class.java)
        private val SOL_NOTES = DSL.field(DSL.name("notes"), String::class.java)

        private val OFFER_HISTORY = DSL.table(DSL.name("procurement", "supplier_offer_history"))
        private val SOH_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val SOH_OFFER_ID = DSL.field(DSL.name("offer_id"), Long::class.javaObjectType)
        private val SOH_ACTION = DSL.field(DSL.name("action"), String::class.java)
        private val SOH_FROM = DSL.field(DSL.name("from_status"), String::class.java)
        private val SOH_TO = DSL.field(DSL.name("to_status"), String::class.java)
        private val SOH_COMMENT = DSL.field(DSL.name("comment"), String::class.java)
        private val SOH_ACTOR_ID = DSL.field(DSL.name("actor_id"), Long::class.javaObjectType)
        private val SOH_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val DEMANDS = DSL.table(DSL.name("procurement", "demands"))
        private val D_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val D_REQUIRED_DATE = DSL.field(DSL.name("required_date"), LocalDate::class.java)

        private val COUNTERPARTIES = DSL.table(DSL.name("crm", "counterparties"))
        private val CP_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val CP_NAME = DSL.field(DSL.name("name"), String::class.java)
    }
}

@RestController
@RequestMapping("/api/v1")
class SupplierOfferController(
    private val service: SupplierOfferService,
    private val permissionGuard: PermissionGuard
) {
    private fun traceId(req: HttpServletRequest): String = GlobalExceptionHandler.currentTraceId(req)

    @GetMapping("/supplier-offers")
    fun list(
        @RequestParam(required = false) demandId: String?,
        @RequestParam(required = false) supplierId: String?,
        @RequestParam(required = false) status: String?
    ): ApiResponse<List<SupplierOfferDto>> {
        permissionGuard.requireAnyPermission("suppliers" to "read", "suppliers" to "offer", "demands" to "read_any")
        return ApiResponse(data = service.list(demandId, supplierId, status))
    }

    @PostMapping("/supplier-offers")
    fun create(
        @RequestBody request: SupplierOfferCreateRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<SupplierOfferDto>> {
        val actor = permissionGuard.requireAnyPermission("suppliers" to "offer", "suppliers" to "manage")
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse(data = service.create(request, idempotencyKey, actor, traceId(httpRequest))))
    }

    @GetMapping("/supplier-offers/{id}")
    fun get(@PathVariable id: String): ApiResponse<SupplierOfferDto> {
        permissionGuard.requireAnyPermission("suppliers" to "read", "suppliers" to "offer", "demands" to "read_any")
        return ApiResponse(data = service.get(id))
    }

    @PostMapping("/supplier-offers/{id}/select")
    fun select(
        @PathVariable id: String,
        @RequestBody request: SupplierOfferDecisionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<SupplierOfferDto> {
        val actor = permissionGuard.requireAnyPermission("suppliers" to "manage", "demands" to "manage")
        return ApiResponse(data = service.select(id, request, actor, traceId(httpRequest)))
    }

    @PostMapping("/supplier-offers/{id}/status")
    fun status(
        @PathVariable id: String,
        @RequestBody request: SupplierOfferStatusRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<SupplierOfferDto> {
        val actor = permissionGuard.requireAnyPermission("suppliers" to "offer", "suppliers" to "manage")
        return ApiResponse(data = service.updateStatus(id, request, actor, traceId(httpRequest)))
    }

    @GetMapping("/supplier-offers/{id}/history")
    fun history(@PathVariable id: String): ApiResponse<List<HistoryEntryDto>> {
        permissionGuard.requireAnyPermission("suppliers" to "read", "suppliers" to "offer")
        return ApiResponse(data = service.getHistory(id))
    }

    @GetMapping("/demands/{demandId}/supplier-offers/comparison")
    fun comparison(@PathVariable demandId: String): ApiResponse<SupplierOfferComparisonDto> {
        permissionGuard.requireAnyPermission("suppliers" to "read", "suppliers" to "offer", "demands" to "read_any")
        return ApiResponse(data = service.compareForDemand(demandId))
    }
}
