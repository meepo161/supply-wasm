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
import org.springframework.web.bind.annotation.PutMapping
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
import org.supply.procurement.api.InvoiceCheckResultDto
import org.supply.procurement.api.InvoiceParseTextRequest
import org.supply.procurement.api.ParsedInvoiceDraftDto
import org.supply.procurement.api.SupplierInvoiceCancelRequest
import org.supply.procurement.api.SupplierInvoiceConfirmCheckRequest
import org.supply.procurement.api.SupplierInvoiceCreateRequest
import org.supply.procurement.api.SupplierInvoiceDto
import org.supply.procurement.api.SupplierInvoiceLineDto
import org.supply.procurement.api.SupplierInvoiceLineRequest
import org.supply.procurement.api.SupplierInvoiceUpdateRequest
import org.supply.procurement.api.SupplierInvoiceVersionRequest
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.OffsetDateTime

@Service
class SupplierInvoiceService(
    private val dsl: DSLContext,
    private val support: ProcurementSupport
) {
    fun list(status: String?, supplierIdRaw: String?, purchaseOrderIdRaw: String?): List<SupplierInvoiceDto> {
        var cond = DSL.noCondition()
        if (!status.isNullOrBlank()) cond = cond.and(INV_STATUS.eq(status.trim().uppercase()))
        support.parseOptionalId(supplierIdRaw, "supplierId")?.let { cond = cond.and(INV_SUPPLIER_ID.eq(it)) }
        support.parseOptionalId(purchaseOrderIdRaw, "purchaseOrderId")?.let { cond = cond.and(INV_PO_ID.eq(it)) }

        val rows = dsl.select(
            INV_ID, INV_NUMBER, INV_DATE, INV_SUPPLIER_ID, INV_PO_ID, INV_CURRENCY, INV_VAT_INCLUDED,
            INV_PRINTED_SUB, INV_PRINTED_VAT, INV_PRINTED_TOTAL, INV_CALC_SUB, INV_CALC_VAT, INV_CALC_TOTAL,
            INV_CHECK_STATUS, INV_CHECK_REASON, INV_RECEIPT_ID, INV_FILE_NAME, INV_FILE_BLOB_ID,
            INV_STATUS, INV_NOTES, INV_CANCEL_REASON, INV_CREATED_BY, INV_CREATED_AT, INV_UPDATED_AT, INV_VERSION
        )
            .from(INVOICES)
            .where(cond)
            .orderBy(INV_ID.desc())
            .limit(200)
            .fetch()

        val supplierNames = if (rows.isEmpty()) emptyMap() else {
            dsl.select(CP_ID, CP_NAME)
                .from(COUNTERPARTIES)
                .where(CP_ID.`in`(rows.map { it.get(INV_SUPPLIER_ID) }.distinct()))
                .fetchMap(CP_ID, CP_NAME)
        }
        return rows.map { r -> mapHeader(r, supplierNames[r.get(INV_SUPPLIER_ID)], emptyList()) }
    }

    fun get(idRaw: String): SupplierInvoiceDto {
        val id = support.parseId(idRaw, "invoiceId")
        val r = dsl.select(
            INV_ID, INV_NUMBER, INV_DATE, INV_SUPPLIER_ID, INV_PO_ID, INV_CURRENCY, INV_VAT_INCLUDED,
            INV_PRINTED_SUB, INV_PRINTED_VAT, INV_PRINTED_TOTAL, INV_CALC_SUB, INV_CALC_VAT, INV_CALC_TOTAL,
            INV_CHECK_STATUS, INV_CHECK_REASON, INV_RECEIPT_ID, INV_FILE_NAME, INV_FILE_BLOB_ID,
            INV_STATUS, INV_NOTES, INV_CANCEL_REASON, INV_CREATED_BY, INV_CREATED_AT, INV_UPDATED_AT, INV_VERSION
        )
            .from(INVOICES)
            .where(INV_ID.eq(id))
            .fetchOne()
            ?: throw NotFoundException("Счёт поставщика $id не найден")

        val supplierName = dsl.select(CP_NAME).from(COUNTERPARTIES)
            .where(CP_ID.eq(r.get(INV_SUPPLIER_ID))).fetchOne(CP_NAME)

        val lines = dsl.select(
            INVL_ID, INVL_INV_ID, INVL_PO_LINE_ID, INVL_NOM_ID, INVL_DESC, INVL_QTY, INVL_UNIT,
            INVL_PRICE, INVL_VAT_RATE, INVL_PRINTED_TOTAL, INVL_PRINTED_VAT, INVL_CALC_TOTAL, INVL_CALC_VAT
        )
            .from(INVOICE_LINES)
            .where(INVL_INV_ID.eq(id))
            .orderBy(INVL_ID.asc())
            .fetch()
            .map { l ->
                SupplierInvoiceLineDto(
                    id = l.get(INVL_ID).toString(),
                    invoiceId = l.get(INVL_INV_ID).toString(),
                    purchaseOrderLineId = l.get(INVL_PO_LINE_ID)?.toString(),
                    nomenclatureId = l.get(INVL_NOM_ID)?.toString(),
                    description = l.get(INVL_DESC),
                    quantity = support.formatDecimal(l.get(INVL_QTY)) ?: "0",
                    unit = l.get(INVL_UNIT),
                    unitPrice = support.formatDecimal(l.get(INVL_PRICE)) ?: "0",
                    vatRate = support.formatDecimal(l.get(INVL_VAT_RATE)) ?: "0",
                    printedLineTotal = l.get(INVL_PRINTED_TOTAL)?.let { support.formatMoney(it) },
                    printedVatAmount = l.get(INVL_PRINTED_VAT)?.let { support.formatMoney(it) },
                    calculatedLineTotal = support.formatMoney(l.get(INVL_CALC_TOTAL)),
                    calculatedVatAmount = support.formatMoney(l.get(INVL_CALC_VAT))
                )
            }
        return mapHeader(r, supplierName, lines)
    }

    @Transactional
    fun create(
        request: SupplierInvoiceCreateRequest,
        idempotencyKey: String?,
        actor: SubjectPrincipal,
        traceId: String
    ): SupplierInvoiceDto = support.executeIdempotent(
        actorId = actor.userId,
        operation = "procurement.invoices.create",
        clientKey = idempotencyKey,
        method = "POST",
        path = "/api/v1/supplier-invoices",
        body = request,
        status = 201,
        responseType = SupplierInvoiceDto::class.java
    ) {
        if (request.lines.isEmpty()) {
            throw ValidationException("Счёт должен содержать хотя бы одну строку")
        }
        val invoiceNumber = support.requireNonBlank(request.invoiceNumber, "invoiceNumber")
        val invoiceDate = support.parseDate(request.invoiceDate, "invoiceDate")
        val supplierId = support.parseId(request.supplierId, "supplierId")
        val poId = support.parseOptionalId(request.purchaseOrderId, "purchaseOrderId")
        val now = support.nowUtc()

        val id = dsl.insertInto(INVOICES)
            .set(INV_NUMBER, invoiceNumber)
            .set(INV_DATE, invoiceDate)
            .set(INV_SUPPLIER_ID, supplierId)
            .set(INV_PO_ID, poId)
            .set(INV_CURRENCY, request.currency.trim().ifEmpty { "RUB" }.uppercase())
            .set(INV_VAT_INCLUDED, request.vatIncluded)
            .set(INV_PRINTED_SUB, support.parseOptionalDecimal(request.printedSubtotal, "printedSubtotal"))
            .set(INV_PRINTED_VAT, support.parseOptionalDecimal(request.printedVatTotal, "printedVatTotal"))
            .set(INV_PRINTED_TOTAL, support.parseOptionalDecimal(request.printedTotal, "printedTotal"))
            .set(INV_CALC_SUB, BigDecimal.ZERO)
            .set(INV_CALC_VAT, BigDecimal.ZERO)
            .set(INV_CALC_TOTAL, BigDecimal.ZERO)
            .set(INV_STATUS, "DRAFT")
            .set(INV_NOTES, request.notes?.trim())
            .set(INV_CREATED_BY, actor.userId)
            .set(INV_CREATED_AT, now)
            .set(INV_UPDATED_AT, now)
            .set(INV_VERSION, 0L)
            .returning(INV_ID)
            .fetchOne()!!.get(INV_ID)

        val (sub, vat, total) = insertLines(id, request.lines, request.vatIncluded)
        dsl.update(INVOICES)
            .set(INV_CALC_SUB, sub)
            .set(INV_CALC_VAT, vat)
            .set(INV_CALC_TOTAL, total)
            .where(INV_ID.eq(id))
            .execute()

        recordHistory(id, "CREATED", null, "DRAFT", null, actor.userId, now)
        support.audit(actor.userId, "SUPPLIER_INVOICE_CREATED", "supplier_invoice", id, traceId, mapOf("invoiceNumber" to invoiceNumber))
        get(id.toString())
    }

    @Transactional
    fun update(
        idRaw: String,
        request: SupplierInvoiceUpdateRequest,
        actor: SubjectPrincipal,
        traceId: String
    ): SupplierInvoiceDto {
        val id = support.parseId(idRaw, "invoiceId")
        val version = support.parseVersion(request.version)
        val current = get(id.toString())
        if (current.status != "DRAFT") {
            throw ConflictException("Редактировать можно только счёт в статусе DRAFT", code = "INVALID_STATUS")
        }
        val vatIncluded = request.vatIncluded ?: current.vatIncluded
        var sub = current.calculatedSubtotal.toBigDecimal()
        var vat = current.calculatedVatTotal.toBigDecimal()
        var total = current.calculatedTotal.toBigDecimal()
        if (request.lines != null) {
            if (request.lines.isEmpty()) throw ValidationException("Счёт должен содержать хотя бы одну строку")
            dsl.deleteFrom(INVOICE_LINES).where(INVL_INV_ID.eq(id)).execute()
            val calc = insertLines(id, request.lines, vatIncluded)
            sub = calc.first
            vat = calc.second
            total = calc.third
        }
        val now = support.nowUtc()
        val updated = dsl.update(INVOICES)
            .set(INV_NUMBER, request.invoiceNumber?.trim()?.takeIf { it.isNotEmpty() } ?: current.invoiceNumber)
            .set(INV_DATE, request.invoiceDate?.let { support.parseDate(it, "invoiceDate") } ?: LocalDate.parse(current.invoiceDate))
            .set(INV_PO_ID, if (request.purchaseOrderId != null) support.parseOptionalId(request.purchaseOrderId, "purchaseOrderId") else current.purchaseOrderId?.toLong())
            .set(INV_CURRENCY, request.currency?.trim()?.ifEmpty { "RUB" }?.uppercase() ?: current.currency)
            .set(INV_VAT_INCLUDED, vatIncluded)
            .set(INV_PRINTED_SUB, if (request.printedSubtotal != null) support.parseOptionalDecimal(request.printedSubtotal, "printedSubtotal") else current.printedSubtotal?.toBigDecimal())
            .set(INV_PRINTED_VAT, if (request.printedVatTotal != null) support.parseOptionalDecimal(request.printedVatTotal, "printedVatTotal") else current.printedVatTotal?.toBigDecimal())
            .set(INV_PRINTED_TOTAL, if (request.printedTotal != null) support.parseOptionalDecimal(request.printedTotal, "printedTotal") else current.printedTotal?.toBigDecimal())
            .set(INV_CALC_SUB, sub)
            .set(INV_CALC_VAT, vat)
            .set(INV_CALC_TOTAL, total)
            .set(INV_NOTES, request.notes ?: current.notes)
            .set(INV_UPDATED_AT, now)
            .set(INV_VERSION, INV_VERSION.plus(1))
            .where(INV_ID.eq(id).and(INV_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Счёт изменён другим пользователем", code = "VERSION_CONFLICT")
        recordHistory(id, "UPDATED", current.status, current.status, null, actor.userId, now)
        support.audit(actor.userId, "SUPPLIER_INVOICE_UPDATED", "supplier_invoice", id, traceId)
        return get(id.toString())
    }

    fun check(idRaw: String): InvoiceCheckResultDto {
        val invoice = get(idRaw)
        val poId = invoice.purchaseOrderId?.toLong()
        var poStatus: String? = null
        var poExpectedTotal: BigDecimal? = null
        var otherInvoicesTotal = BigDecimal.ZERO
        val poLineSnapshots = mutableMapOf<Long, InvoiceReconciliationCalculator.PoLineSnapshot>()

        if (poId != null) {
            val poRow = dsl.select(PO_STATUS, PO_TOTAL_AMOUNT)
                .from(PURCHASE_ORDERS)
                .where(PO_ID.eq(poId))
                .fetchOne()
            if (poRow != null) {
                poStatus = poRow.get(PO_STATUS)
                poExpectedTotal = poRow.get(PO_TOTAL_AMOUNT)
            }
            otherInvoicesTotal = dsl.select(DSL.coalesce(DSL.sum(INV_CALC_TOTAL), BigDecimal.ZERO))
                .from(INVOICES)
                .where(INV_PO_ID.eq(poId).and(INV_ID.ne(invoice.id.toLong())).and(INV_STATUS.ne("CANCELLED")))
                .fetchOne()?.value1() ?: BigDecimal.ZERO

            val poLines = dsl.select(POL_ID, POL_PO_ID, POL_QTY, POL_UNIT, POL_UNIT_PRICE, POL_VAT_RATE)
                .from(PO_LINES)
                .where(POL_PO_ID.eq(poId))
                .fetch()
            for (pl in poLines) {
                val plId = pl.get(POL_ID)
                val otherQty = dsl.select(DSL.coalesce(DSL.sum(INVL_QTY), BigDecimal.ZERO))
                    .from(INVOICE_LINES)
                    .join(INVOICES).on(
                        DSL.field(DSL.name("procurement", "supplier_invoice_lines", "invoice_id"), Long::class.javaObjectType)
                            .eq(DSL.field(DSL.name("procurement", "supplier_invoices", "id"), Long::class.javaObjectType))
                    )
                    .where(
                        INVL_PO_LINE_ID.eq(plId)
                            .and(INVL_INV_ID.ne(invoice.id.toLong()))
                            .and(INV_STATUS.ne("CANCELLED"))
                    )
                    .fetchOne()?.value1() ?: BigDecimal.ZERO

                poLineSnapshots[plId] = InvoiceReconciliationCalculator.PoLineSnapshot(
                    id = plId,
                    purchaseOrderId = pl.get(POL_PO_ID),
                    quantity = pl.get(POL_QTY),
                    unit = pl.get(POL_UNIT),
                    unitPriceExVat = pl.get(POL_UNIT_PRICE),
                    vatRate = pl.get(POL_VAT_RATE),
                    otherInvoicedQty = otherQty
                )
            }
        }

        val lineInputs = invoice.lines.map { l ->
            InvoiceReconciliationCalculator.InvoiceLineInput(
                id = l.id.toLong(),
                purchaseOrderLineId = l.purchaseOrderLineId?.toLong(),
                description = l.description,
                quantity = l.quantity.toBigDecimal(),
                unit = l.unit,
                unitPrice = l.unitPrice.toBigDecimal(),
                vatRate = l.vatRate.toBigDecimal(),
                printedLineTotal = l.printedLineTotal?.toBigDecimal(),
                printedVatAmount = l.printedVatAmount?.toBigDecimal()
            )
        }

        val result = InvoiceReconciliationCalculator.reconcile(
            purchaseOrderId = poId,
            purchaseOrderStatus = poStatus,
            poExpectedTotalWithVat = poExpectedTotal,
            existingOtherInvoicesTotal = otherInvoicesTotal,
            vatIncluded = invoice.vatIncluded,
            printedTotal = invoice.printedTotal?.toBigDecimal(),
            lines = lineInputs,
            poLinesById = poLineSnapshots
        )

        return InvoiceCheckResultDto(
            invoiceId = invoice.id,
            status = result.status,
            calculatedSubtotal = support.formatMoney(result.calculatedSubtotal),
            calculatedVatTotal = support.formatMoney(result.calculatedVatTotal),
            calculatedTotal = support.formatMoney(result.calculatedTotal),
            findings = result.findings
        )
    }

    @Transactional
    fun confirmCheck(
        idRaw: String,
        request: SupplierInvoiceConfirmCheckRequest,
        actor: SubjectPrincipal,
        traceId: String
    ): SupplierInvoiceDto {
        val id = support.parseId(idRaw, "invoiceId")
        val version = support.parseVersion(request.version)
        val current = get(id.toString())
        if (current.status != "DRAFT") {
            throw ConflictException("Подтвердить сверку можно только для черновика (DRAFT)", code = "INVALID_STATUS")
        }
        val checkResult = check(id.toString())
        if (checkResult.status == "ERROR") {
            throw ConflictException("Сверка выявила блокирующие ошибки (ERROR)", code = "INVOICE_CHECK_ERROR")
        }
        val reason = request.reason?.trim()
        if (checkResult.status == "REQUIRES_REASON" && reason.isNullOrEmpty()) {
            throw ValidationException("Для подтверждения расхождений требуется указать причину (reason)")
        }
        val now = support.nowUtc()
        val updated = dsl.update(INVOICES)
            .set(INV_STATUS, "CHECKED")
            .set(INV_CHECK_STATUS, checkResult.status)
            .set(INV_CHECK_REASON, reason)
            .set(INV_CHECKED_BY, actor.userId)
            .set(INV_CHECKED_AT, now)
            .set(INV_UPDATED_AT, now)
            .set(INV_VERSION, INV_VERSION.plus(1))
            .where(INV_ID.eq(id).and(INV_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Счёт изменён другим пользователем", code = "VERSION_CONFLICT")
        recordHistory(id, "CHECK_CONFIRMED", "DRAFT", "CHECKED", reason ?: checkResult.status, actor.userId, now)
        support.audit(actor.userId, "SUPPLIER_INVOICE_CHECKED", "supplier_invoice", id, traceId, mapOf("checkStatus" to checkResult.status))
        return get(id.toString())
    }

    @Transactional
    fun reopen(idRaw: String, request: SupplierInvoiceVersionRequest, actor: SubjectPrincipal, traceId: String): SupplierInvoiceDto {
        val id = support.parseId(idRaw, "invoiceId")
        val version = support.parseVersion(request.version)
        val current = get(id.toString())
        if (current.status != "CHECKED") {
            throw ConflictException("Вернуть в черновик можно только проверенный счёт (CHECKED)", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val updated = dsl.update(INVOICES)
            .set(INV_STATUS, "DRAFT")
            .set(INV_UPDATED_AT, now)
            .set(INV_VERSION, INV_VERSION.plus(1))
            .where(INV_ID.eq(id).and(INV_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Счёт изменён другим пользователем", code = "VERSION_CONFLICT")
        recordHistory(id, "REOPENED", "CHECKED", "DRAFT", request.reason, actor.userId, now)
        support.audit(actor.userId, "SUPPLIER_INVOICE_REOPENED", "supplier_invoice", id, traceId)
        return get(id.toString())
    }

    @Transactional
    fun cancel(idRaw: String, request: SupplierInvoiceCancelRequest, actor: SubjectPrincipal, traceId: String): SupplierInvoiceDto {
        val id = support.parseId(idRaw, "invoiceId")
        val version = support.parseVersion(request.version)
        val reason = support.requireNonBlank(request.reason, "reason", "Причина отмены обязательна")
        val current = get(id.toString())
        if (current.status == "CANCELLED") {
            throw ConflictException("Счёт уже отменён", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val updated = dsl.update(INVOICES)
            .set(INV_STATUS, "CANCELLED")
            .set(INV_CANCEL_REASON, reason)
            .set(INV_CANCELLED_BY, actor.userId)
            .set(INV_CANCELLED_AT, now)
            .set(INV_UPDATED_AT, now)
            .set(INV_VERSION, INV_VERSION.plus(1))
            .where(INV_ID.eq(id).and(INV_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Счёт изменён другим пользователем", code = "VERSION_CONFLICT")
        recordHistory(id, "CANCELLED", current.status, "CANCELLED", reason, actor.userId, now)
        support.audit(actor.userId, "SUPPLIER_INVOICE_CANCELLED", "supplier_invoice", id, traceId, mapOf("reason" to reason))
        return get(id.toString())
    }

    fun getHistory(idRaw: String): List<HistoryEntryDto> {
        val id = support.parseId(idRaw, "invoiceId")
        return dsl.select(INVH_ID, INVH_INV_ID, INVH_ACTION, INVH_FROM, INVH_TO, INVH_COMMENT, INVH_ACTOR_ID, INVH_CREATED_AT)
            .from(INVOICE_HISTORY)
            .where(INVH_INV_ID.eq(id))
            .orderBy(INVH_ID.asc())
            .fetch()
            .map {
                HistoryEntryDto(
                    id = it.get(INVH_ID).toString(),
                    entityId = it.get(INVH_INV_ID).toString(),
                    action = it.get(INVH_ACTION),
                    fromStatus = it.get(INVH_FROM),
                    toStatus = it.get(INVH_TO),
                    comment = it.get(INVH_COMMENT),
                    actorId = it.get(INVH_ACTOR_ID).toString(),
                    createdAt = support.formatDateTime(it.get(INVH_CREATED_AT))!!
                )
            }
    }

    fun parseText(request: InvoiceParseTextRequest): ParsedInvoiceDraftDto =
        InvoiceReconciliationCalculator.parseInvoiceText(request.text, request.vatIncluded)

    private fun insertLines(invoiceId: Long, lines: List<SupplierInvoiceLineRequest>, vatIncluded: Boolean): Triple<BigDecimal, BigDecimal, BigDecimal> {
        var subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var vatTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        for (line in lines) {
            val qty = support.parsePositiveDecimal(line.quantity, "quantity")
            val price = support.parseNonNegativeDecimal(line.unitPrice, "unitPrice")
            val vatRate = support.parseNonNegativeDecimal(line.vatRate.ifBlank { "0" }, "vatRate")
            val calc = InvoiceReconciliationCalculator.calculateLineAmounts(qty, price, vatRate, vatIncluded)
            subtotal = subtotal.add(calc.lineTotal)
            vatTotal = vatTotal.add(calc.vatAmount)

            dsl.insertInto(INVOICE_LINES)
                .set(INVL_INV_ID, invoiceId)
                .set(INVL_PO_LINE_ID, support.parseOptionalId(line.purchaseOrderLineId, "purchaseOrderLineId"))
                .set(INVL_NOM_ID, support.parseOptionalId(line.nomenclatureId, "nomenclatureId"))
                .set(INVL_DESC, support.requireNonBlank(line.description, "description"))
                .set(INVL_QTY, qty)
                .set(INVL_UNIT, line.unit.trim().ifEmpty { "PCS" })
                .set(INVL_PRICE, price)
                .set(INVL_VAT_RATE, vatRate)
                .set(INVL_PRINTED_TOTAL, support.parseOptionalDecimal(line.printedLineTotal, "printedLineTotal"))
                .set(INVL_PRINTED_VAT, support.parseOptionalDecimal(line.printedVatAmount, "printedVatAmount"))
                .set(INVL_CALC_TOTAL, calc.lineTotal)
                .set(INVL_CALC_VAT, calc.vatAmount)
                .execute()
        }
        val total = if (vatIncluded) subtotal else subtotal.add(vatTotal).setScale(2, RoundingMode.HALF_UP)
        return Triple(subtotal, vatTotal, total)
    }

    private fun mapHeader(r: org.jooq.Record, supplierName: String?, lines: List<SupplierInvoiceLineDto>) =
        SupplierInvoiceDto(
            id = r.get(INV_ID).toString(),
            invoiceNumber = r.get(INV_NUMBER),
            invoiceDate = r.get(INV_DATE).toString(),
            supplierId = r.get(INV_SUPPLIER_ID).toString(),
            supplierName = supplierName,
            purchaseOrderId = r.get(INV_PO_ID)?.toString(),
            currency = r.get(INV_CURRENCY),
            vatIncluded = r.get(INV_VAT_INCLUDED),
            printedSubtotal = r.get(INV_PRINTED_SUB)?.let { support.formatMoney(it) },
            printedVatTotal = r.get(INV_PRINTED_VAT)?.let { support.formatMoney(it) },
            printedTotal = r.get(INV_PRINTED_TOTAL)?.let { support.formatMoney(it) },
            calculatedSubtotal = support.formatMoney(r.get(INV_CALC_SUB)),
            calculatedVatTotal = support.formatMoney(r.get(INV_CALC_VAT)),
            calculatedTotal = support.formatMoney(r.get(INV_CALC_TOTAL)),
            checkStatus = r.get(INV_CHECK_STATUS),
            checkReason = r.get(INV_CHECK_REASON),
            wmsReceiptId = r.get(INV_RECEIPT_ID)?.toString(),
            hasFile = r.get(INV_FILE_BLOB_ID) != null,
            fileName = r.get(INV_FILE_NAME),
            status = r.get(INV_STATUS),
            notes = r.get(INV_NOTES),
            cancelReason = r.get(INV_CANCEL_REASON),
            createdBy = r.get(INV_CREATED_BY).toString(),
            createdAt = support.formatDateTime(r.get(INV_CREATED_AT))!!,
            updatedAt = support.formatDateTime(r.get(INV_UPDATED_AT))!!,
            version = r.get(INV_VERSION).toString(),
            lines = lines
        )

    private fun recordHistory(invoiceId: Long, action: String, fromStatus: String?, toStatus: String?, comment: String?, actorId: Long, now: OffsetDateTime) {
        dsl.insertInto(INVOICE_HISTORY)
            .set(INVH_INV_ID, invoiceId)
            .set(INVH_ACTION, action)
            .set(INVH_FROM, fromStatus)
            .set(INVH_TO, toStatus)
            .set(INVH_COMMENT, comment)
            .set(INVH_ACTOR_ID, actorId)
            .set(INVH_CREATED_AT, now)
            .execute()
    }

    companion object {
        private val INVOICES = DSL.table(DSL.name("procurement", "supplier_invoices"))
        private val INV_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val INV_NUMBER = DSL.field(DSL.name("invoice_number"), String::class.java)
        private val INV_DATE = DSL.field(DSL.name("invoice_date"), LocalDate::class.java)
        private val INV_SUPPLIER_ID = DSL.field(DSL.name("supplier_id"), Long::class.javaObjectType)
        private val INV_PO_ID = DSL.field(DSL.name("purchase_order_id"), Long::class.javaObjectType)
        private val INV_CURRENCY = DSL.field(DSL.name("currency"), String::class.java)
        private val INV_VAT_INCLUDED = DSL.field(DSL.name("vat_included"), Boolean::class.javaObjectType)
        private val INV_PRINTED_SUB = DSL.field(DSL.name("printed_subtotal"), BigDecimal::class.java)
        private val INV_PRINTED_VAT = DSL.field(DSL.name("printed_vat_total"), BigDecimal::class.java)
        private val INV_PRINTED_TOTAL = DSL.field(DSL.name("printed_total"), BigDecimal::class.java)
        private val INV_CALC_SUB = DSL.field(DSL.name("calculated_subtotal"), BigDecimal::class.java)
        private val INV_CALC_VAT = DSL.field(DSL.name("calculated_vat_total"), BigDecimal::class.java)
        private val INV_CALC_TOTAL = DSL.field(DSL.name("calculated_total"), BigDecimal::class.java)
        private val INV_CHECK_STATUS = DSL.field(DSL.name("check_status"), String::class.java)
        private val INV_CHECK_REASON = DSL.field(DSL.name("check_reason"), String::class.java)
        private val INV_CHECKED_BY = DSL.field(DSL.name("checked_by"), Long::class.javaObjectType)
        private val INV_CHECKED_AT = DSL.field(DSL.name("checked_at"), OffsetDateTime::class.java)
        private val INV_RECEIPT_ID = DSL.field(DSL.name("wms_receipt_id"), Long::class.javaObjectType)
        private val INV_FILE_BLOB_ID = DSL.field(DSL.name("file_blob_id"), Long::class.javaObjectType)
        private val INV_FILE_NAME = DSL.field(DSL.name("file_name"), String::class.java)
        private val INV_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val INV_NOTES = DSL.field(DSL.name("notes"), String::class.java)
        private val INV_CANCEL_REASON = DSL.field(DSL.name("cancel_reason"), String::class.java)
        private val INV_CANCELLED_BY = DSL.field(DSL.name("cancelled_by"), Long::class.javaObjectType)
        private val INV_CANCELLED_AT = DSL.field(DSL.name("cancelled_at"), OffsetDateTime::class.java)
        private val INV_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val INV_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)
        private val INV_UPDATED_AT = DSL.field(DSL.name("updated_at"), OffsetDateTime::class.java)
        private val INV_VERSION = DSL.field(DSL.name("version"), Long::class.javaObjectType)

        private val INVOICE_LINES = DSL.table(DSL.name("procurement", "supplier_invoice_lines"))
        private val INVL_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val INVL_INV_ID = DSL.field(DSL.name("invoice_id"), Long::class.javaObjectType)
        private val INVL_PO_LINE_ID = DSL.field(DSL.name("purchase_order_line_id"), Long::class.javaObjectType)
        private val INVL_NOM_ID = DSL.field(DSL.name("nomenclature_id"), Long::class.javaObjectType)
        private val INVL_DESC = DSL.field(DSL.name("description"), String::class.java)
        private val INVL_QTY = DSL.field(DSL.name("quantity"), BigDecimal::class.java)
        private val INVL_UNIT = DSL.field(DSL.name("unit"), String::class.java)
        private val INVL_PRICE = DSL.field(DSL.name("unit_price"), BigDecimal::class.java)
        private val INVL_VAT_RATE = DSL.field(DSL.name("vat_rate"), BigDecimal::class.java)
        private val INVL_PRINTED_TOTAL = DSL.field(DSL.name("printed_line_total"), BigDecimal::class.java)
        private val INVL_PRINTED_VAT = DSL.field(DSL.name("printed_vat_amount"), BigDecimal::class.java)
        private val INVL_CALC_TOTAL = DSL.field(DSL.name("calculated_line_total"), BigDecimal::class.java)
        private val INVL_CALC_VAT = DSL.field(DSL.name("calculated_vat_amount"), BigDecimal::class.java)

        private val INVOICE_HISTORY = DSL.table(DSL.name("procurement", "supplier_invoice_history"))
        private val INVH_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val INVH_INV_ID = DSL.field(DSL.name("invoice_id"), Long::class.javaObjectType)
        private val INVH_ACTION = DSL.field(DSL.name("action"), String::class.java)
        private val INVH_FROM = DSL.field(DSL.name("from_status"), String::class.java)
        private val INVH_TO = DSL.field(DSL.name("to_status"), String::class.java)
        private val INVH_COMMENT = DSL.field(DSL.name("comment"), String::class.java)
        private val INVH_ACTOR_ID = DSL.field(DSL.name("actor_id"), Long::class.javaObjectType)
        private val INVH_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val PURCHASE_ORDERS = DSL.table(DSL.name("procurement", "purchase_orders"))
        private val PO_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val PO_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val PO_TOTAL_AMOUNT = DSL.field(DSL.name("total_amount"), BigDecimal::class.java)

        private val PO_LINES = DSL.table(DSL.name("procurement", "purchase_order_lines"))
        private val POL_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val POL_PO_ID = DSL.field(DSL.name("purchase_order_id"), Long::class.javaObjectType)
        private val POL_QTY = DSL.field(DSL.name("quantity"), BigDecimal::class.java)
        private val POL_UNIT = DSL.field(DSL.name("unit"), String::class.java)
        private val POL_UNIT_PRICE = DSL.field(DSL.name("unit_price"), BigDecimal::class.java)
        private val POL_VAT_RATE = DSL.field(DSL.name("vat_rate"), BigDecimal::class.java)

        private val COUNTERPARTIES = DSL.table(DSL.name("crm", "counterparties"))
        private val CP_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val CP_NAME = DSL.field(DSL.name("name"), String::class.java)
    }
}

@RestController
@RequestMapping("/api/v1/supplier-invoices")
class SupplierInvoiceController(
    private val service: SupplierInvoiceService,
    private val permissionGuard: PermissionGuard
) {
    private fun traceId(req: HttpServletRequest): String = GlobalExceptionHandler.currentTraceId(req)

    @GetMapping
    fun list(
        @RequestParam(required = false) status: String?,
        @RequestParam(required = false) supplierId: String?,
        @RequestParam(required = false) purchaseOrderId: String?
    ): ApiResponse<List<SupplierInvoiceDto>> {
        permissionGuard.requireAnyPermission("invoices" to "read", "invoices" to "manage", "suppliers" to "read")
        return ApiResponse(data = service.list(status, supplierId, purchaseOrderId))
    }

    @PostMapping
    fun create(
        @RequestBody request: SupplierInvoiceCreateRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<SupplierInvoiceDto>> {
        val actor = permissionGuard.requireAnyPermission("invoices" to "manage", "suppliers" to "manage")
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse(data = service.create(request, idempotencyKey, actor, traceId(httpRequest))))
    }

    @GetMapping("/{id}")
    fun get(@PathVariable id: String): ApiResponse<SupplierInvoiceDto> {
        permissionGuard.requireAnyPermission("invoices" to "read", "invoices" to "manage", "suppliers" to "read")
        return ApiResponse(data = service.get(id))
    }

    @PutMapping("/{id}")
    fun update(
        @PathVariable id: String,
        @RequestBody request: SupplierInvoiceUpdateRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<SupplierInvoiceDto> {
        val actor = permissionGuard.requireAnyPermission("invoices" to "manage", "suppliers" to "manage")
        return ApiResponse(data = service.update(id, request, actor, traceId(httpRequest)))
    }

    @GetMapping("/{id}/check")
    fun check(@PathVariable id: String): ApiResponse<InvoiceCheckResultDto> {
        permissionGuard.requireAnyPermission("invoices" to "read", "invoices" to "manage")
        return ApiResponse(data = service.check(id))
    }

    @PostMapping("/{id}/confirm-check")
    fun confirmCheck(
        @PathVariable id: String,
        @RequestBody request: SupplierInvoiceConfirmCheckRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<SupplierInvoiceDto> {
        val actor = permissionGuard.requireAnyPermission("invoices" to "manage", "suppliers" to "manage")
        return ApiResponse(data = service.confirmCheck(id, request, actor, traceId(httpRequest)))
    }

    @PostMapping("/{id}/reopen")
    fun reopen(
        @PathVariable id: String,
        @RequestBody request: SupplierInvoiceVersionRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<SupplierInvoiceDto> {
        val actor = permissionGuard.requireAnyPermission("invoices" to "manage", "suppliers" to "manage")
        return ApiResponse(data = service.reopen(id, request, actor, traceId(httpRequest)))
    }

    @PostMapping("/{id}/cancel")
    fun cancel(
        @PathVariable id: String,
        @RequestBody request: SupplierInvoiceCancelRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<SupplierInvoiceDto> {
        val actor = permissionGuard.requireAnyPermission("invoices" to "manage", "suppliers" to "manage")
        return ApiResponse(data = service.cancel(id, request, actor, traceId(httpRequest)))
    }

    @GetMapping("/{id}/history")
    fun history(@PathVariable id: String): ApiResponse<List<HistoryEntryDto>> {
        permissionGuard.requireAnyPermission("invoices" to "read", "invoices" to "manage")
        return ApiResponse(data = service.getHistory(id))
    }

    @PostMapping("/parse-text")
    fun parseText(@RequestBody request: InvoiceParseTextRequest): ApiResponse<ParsedInvoiceDraftDto> {
        permissionGuard.requireAnyPermission("invoices" to "read", "invoices" to "manage")
        return ApiResponse(data = service.parseText(request))
    }
}
