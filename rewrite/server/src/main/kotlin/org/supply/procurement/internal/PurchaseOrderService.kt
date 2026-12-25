package org.supply.procurement.internal

import org.jooq.DSLContext
import org.jooq.Record
import org.jooq.impl.DSL
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.api.PageResponse
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import org.supply.procurement.api.DeliveryCancelRequest
import org.supply.procurement.api.DeliveryCreateRequest
import org.supply.procurement.api.DeliveryDto
import org.supply.procurement.api.DeliveryLineDto
import org.supply.procurement.api.HistoryEntryDto
import org.supply.procurement.api.PurchaseOrderCancelRequest
import org.supply.procurement.api.PurchaseOrderCreateRequest
import org.supply.procurement.api.PurchaseOrderDto
import org.supply.procurement.api.PurchaseOrderLineDto
import org.supply.procurement.api.PurchaseOrderLineRequest
import org.supply.procurement.api.PurchaseOrderMarkPaidRequest
import org.supply.procurement.api.PurchaseOrderUpdateRequest
import org.supply.procurement.api.PurchaseOrderVersionRequest
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.OffsetDateTime

@Service
class PurchaseOrderService(
    private val dsl: DSLContext,
    private val support: ProcurementSupport
) {
    fun list(
        supplierIdRaw: String?,
        status: String?,
        search: String?,
        limitRaw: Int,
        cursor: String?
    ): PageResponse<PurchaseOrderDto> {
        val limit = support.normalizeLimit(limitRaw)
        val afterId = support.decodeCursor(cursor)
        val supplierId = support.parseOptionalId(supplierIdRaw, "supplierId")

        var cond = DSL.noCondition()
        if (supplierId != null) cond = cond.and(PO_SUPPLIER_ID.eq(supplierId))
        if (!status.isNullOrBlank()) cond = cond.and(PO_STATUS.eq(status.trim().uppercase()))
        if (!search.isNullOrBlank()) {
            val pat = "%${search.trim().lowercase()}%"
            cond = cond.and(DSL.lower(PO_NUMBER).like(pat))
        }
        if (afterId != null) cond = cond.and(PO_ID.lt(afterId))

        val rows = dsl.select(
            PO_ID, PO_NUMBER, PO_SUPPLIER_ID, PO_SOURCE_OFFER_ID, PO_CURRENCY, PO_TOTAL_AMOUNT,
            PO_EXPECTED_DATE, PO_PAYMENT_TERMS, PO_DELIVERY_ADDRESS, PO_NOTES, PO_STATUS,
            PO_IS_PAID, PO_PAID_AT, PO_PAYMENT_REF, PO_APPROVED_AT, PO_SENT_AT, PO_CLOSED_AT,
            PO_CANCEL_REASON, PO_CREATED_BY, PO_CREATED_AT, PO_UPDATED_AT, PO_VERSION
        )
            .from(PURCHASE_ORDERS)
            .where(cond)
            .orderBy(PO_ID.desc())
            .limit(limit + 1)
            .fetch()

        val hasMore = rows.size > limit
        val pageRows = if (hasMore) rows.take(limit) else rows
        val supplierNames = loadSupplierNames(pageRows.map { it.get(PO_SUPPLIER_ID) }.toSet())
        val items = pageRows.map { r ->
            mapPoHeader(r, supplierNames[r.get(PO_SUPPLIER_ID)], emptyList(), emptyList())
        }
        val nextCursor = if (hasMore) support.encodeCursor(pageRows.last().get(PO_ID)) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    fun get(idRaw: String): PurchaseOrderDto {
        val id = support.parseId(idRaw, "purchaseOrderId")
        return loadPo(id)
    }

    @Transactional
    fun create(
        request: PurchaseOrderCreateRequest,
        idempotencyKey: String? = null,
        actor: SubjectPrincipal,
        traceId: String
    ): PurchaseOrderDto = support.executeIdempotent(
        actorId = actor.userId,
        operation = "procurement.purchase_orders.create",
        clientKey = idempotencyKey,
        method = "POST",
        path = "/api/v1/purchase-orders",
        body = request,
        status = 201,
        responseType = PurchaseOrderDto::class.java
    ) {
        val now = support.nowUtc()
        val number = request.number?.trim()?.takeIf { it.isNotEmpty() } ?: support.generateNumber("PO")
        val supplierId = support.parseId(request.supplierId, "supplierId")
        val sourceOfferId = support.parseOptionalId(request.sourceOfferId, "sourceOfferId")
        val expectedDate = support.parseOptionalDate(request.expectedDeliveryDate, "expectedDeliveryDate")
        val currency = request.currency.trim().ifEmpty { "RUB" }.uppercase()

        val poId = dsl.insertInto(PURCHASE_ORDERS)
            .set(PO_NUMBER, number)
            .set(PO_SUPPLIER_ID, supplierId)
            .set(PO_SOURCE_OFFER_ID, sourceOfferId)
            .set(PO_CURRENCY, currency)
            .set(PO_TOTAL_AMOUNT, BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
            .set(PO_EXPECTED_DATE, expectedDate)
            .set(PO_PAYMENT_TERMS, request.paymentTerms?.trim())
            .set(PO_DELIVERY_ADDRESS, request.deliveryAddress?.trim())
            .set(PO_NOTES, request.notes?.trim())
            .set(PO_STATUS, "DRAFT")
            .set(PO_CREATED_BY, actor.userId)
            .set(PO_CREATED_AT, now)
            .set(PO_UPDATED_AT, now)
            .set(PO_VERSION, 0L)
            .returning(PO_ID)
            .fetchOne()
            ?.get(PO_ID)
            ?: throw IllegalStateException("Не удалось создать заказ поставщику")

        for (rawDemandId in request.demandIds.distinct()) {
            val demandId = support.parseId(rawDemandId, "demandIds")
            dsl.insertInto(PO_DEMANDS)
                .set(POD_PO_ID, poId)
                .set(POD_DEMAND_ID, demandId)
                .onConflictDoNothing()
                .execute()
        }

        val total = insertPoLines(poId, request.lines)
        if (total.compareTo(BigDecimal.ZERO) > 0) {
            dsl.update(PURCHASE_ORDERS)
                .set(PO_TOTAL_AMOUNT, total)
                .where(PO_ID.eq(poId))
                .execute()
        }

        recordPoHistory(poId, "CREATED", null, "DRAFT", request.notes, actor.userId, now)
        support.audit(actor.userId, "PURCHASE_ORDER_CREATED", "purchase_order", poId, traceId, mapOf("number" to number))
        loadPo(poId)
    }

    @Transactional
    fun update(
        idRaw: String,
        request: PurchaseOrderUpdateRequest,
        actor: SubjectPrincipal,
        traceId: String
    ): PurchaseOrderDto {
        val poId = support.parseId(idRaw, "purchaseOrderId")
        val version = support.parseVersion(request.version)
        val current = loadPo(poId)
        if (current.status != "DRAFT") {
            throw ConflictException("Редактировать можно только заказ в статусе DRAFT", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val expectedDate = if (request.expectedDeliveryDate != null) {
            support.parseOptionalDate(request.expectedDeliveryDate, "expectedDeliveryDate")
        } else {
            current.expectedDeliveryDate?.let { LocalDate.parse(it) }
        }

        var total = current.totalAmount.toBigDecimal()
        if (request.lines != null) {
            dsl.deleteFrom(PO_LINES).where(POL_PO_ID.eq(poId)).execute()
            total = insertPoLines(poId, request.lines)
        }

        val updated = dsl.update(PURCHASE_ORDERS)
            .set(PO_EXPECTED_DATE, expectedDate)
            .set(PO_PAYMENT_TERMS, request.paymentTerms ?: current.paymentTerms)
            .set(PO_DELIVERY_ADDRESS, request.deliveryAddress ?: current.deliveryAddress)
            .set(PO_NOTES, request.notes ?: current.notes)
            .set(PO_TOTAL_AMOUNT, total)
            .set(PO_UPDATED_AT, now)
            .set(PO_VERSION, PO_VERSION.plus(1))
            .where(PO_ID.eq(poId).and(PO_VERSION.eq(version)))
            .execute()
        if (updated == 0) {
            throw ConflictException("Заказ изменён другим пользователем", code = "VERSION_CONFLICT")
        }
        recordPoHistory(poId, "UPDATED", current.status, current.status, request.reason, actor.userId, now)
        support.audit(actor.userId, "PURCHASE_ORDER_UPDATED", "purchase_order", poId, traceId)
        return loadPo(poId)
    }

    @Transactional
    fun submit(idRaw: String, request: PurchaseOrderVersionRequest, actor: SubjectPrincipal, traceId: String): PurchaseOrderDto =
        transition(idRaw, request.version, setOf("DRAFT"), "PENDING_APPROVAL", "SUBMITTED", request.comment, actor, traceId)

    @Transactional
    fun approve(idRaw: String, request: PurchaseOrderVersionRequest, actor: SubjectPrincipal, traceId: String): PurchaseOrderDto {
        val poId = support.parseId(idRaw, "purchaseOrderId")
        val version = support.parseVersion(request.version)
        val current = loadPo(poId)
        if (current.status !in setOf("DRAFT", "PENDING_APPROVAL")) {
            throw ConflictException("Недопустимый переход из статуса ${current.status} в APPROVED", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val updated = dsl.update(PURCHASE_ORDERS)
            .set(PO_STATUS, "APPROVED")
            .set(PO_APPROVED_BY, actor.userId)
            .set(PO_APPROVED_AT, now)
            .set(PO_UPDATED_AT, now)
            .set(PO_VERSION, PO_VERSION.plus(1))
            .where(PO_ID.eq(poId).and(PO_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Заказ изменён другим пользователем", code = "VERSION_CONFLICT")
        recordPoHistory(poId, "APPROVED", current.status, "APPROVED", request.comment, actor.userId, now)
        support.audit(actor.userId, "PURCHASE_ORDER_APPROVED", "purchase_order", poId, traceId)
        return loadPo(poId)
    }

    @Transactional
    fun send(idRaw: String, request: PurchaseOrderVersionRequest, actor: SubjectPrincipal, traceId: String): PurchaseOrderDto {
        val poId = support.parseId(idRaw, "purchaseOrderId")
        val version = support.parseVersion(request.version)
        val current = loadPo(poId)
        if (current.status != "APPROVED") {
            throw ConflictException("Отправить поставщику можно только утверждённый заказ (APPROVED)", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val updated = dsl.update(PURCHASE_ORDERS)
            .set(PO_STATUS, "SENT")
            .set(PO_SENT_BY, actor.userId)
            .set(PO_SENT_AT, now)
            .set(PO_UPDATED_AT, now)
            .set(PO_VERSION, PO_VERSION.plus(1))
            .where(PO_ID.eq(poId).and(PO_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Заказ изменён другим пользователем", code = "VERSION_CONFLICT")
        recordPoHistory(poId, "SENT", current.status, "SENT", request.comment, actor.userId, now)
        support.audit(actor.userId, "PURCHASE_ORDER_SENT", "purchase_order", poId, traceId)
        return loadPo(poId)
    }

    @Transactional
    fun close(idRaw: String, request: PurchaseOrderVersionRequest, actor: SubjectPrincipal, traceId: String): PurchaseOrderDto {
        val poId = support.parseId(idRaw, "purchaseOrderId")
        val version = support.parseVersion(request.version)
        val current = loadPo(poId)
        if (current.status !in setOf("SENT", "PARTIALLY_DELIVERED", "DELIVERED")) {
            throw ConflictException("Нельзя закрыть заказ в статусе ${current.status}", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val updated = dsl.update(PURCHASE_ORDERS)
            .set(PO_STATUS, "CLOSED")
            .set(PO_CLOSED_BY, actor.userId)
            .set(PO_CLOSED_AT, now)
            .set(PO_UPDATED_AT, now)
            .set(PO_VERSION, PO_VERSION.plus(1))
            .where(PO_ID.eq(poId).and(PO_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Заказ изменён другим пользователем", code = "VERSION_CONFLICT")
        recordPoHistory(poId, "CLOSED", current.status, "CLOSED", request.comment, actor.userId, now)
        support.audit(actor.userId, "PURCHASE_ORDER_CLOSED", "purchase_order", poId, traceId)
        return loadPo(poId)
    }

    @Transactional
    fun cancel(idRaw: String, request: PurchaseOrderCancelRequest, actor: SubjectPrincipal, traceId: String): PurchaseOrderDto {
        val poId = support.parseId(idRaw, "purchaseOrderId")
        val version = support.parseVersion(request.version)
        val reason = support.requireNonBlank(request.reason, "reason", "Причина отмены обязательна")
        val current = loadPo(poId)
        if (current.status in setOf("CLOSED", "CANCELLED")) {
            throw ConflictException("Заказ уже в статусе ${current.status}", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val updated = dsl.update(PURCHASE_ORDERS)
            .set(PO_STATUS, "CANCELLED")
            .set(PO_CANCEL_REASON, reason)
            .set(PO_CANCELLED_BY, actor.userId)
            .set(PO_CANCELLED_AT, now)
            .set(PO_UPDATED_AT, now)
            .set(PO_VERSION, PO_VERSION.plus(1))
            .where(PO_ID.eq(poId).and(PO_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Заказ изменён другим пользователем", code = "VERSION_CONFLICT")
        recordPoHistory(poId, "CANCELLED", current.status, "CANCELLED", reason, actor.userId, now)
        support.audit(actor.userId, "PURCHASE_ORDER_CANCELLED", "purchase_order", poId, traceId, mapOf("reason" to reason))
        return loadPo(poId)
    }

    @Transactional
    fun markPaid(idRaw: String, request: PurchaseOrderMarkPaidRequest, actor: SubjectPrincipal, traceId: String): PurchaseOrderDto {
        val poId = support.parseId(idRaw, "purchaseOrderId")
        val version = support.parseVersion(request.version)
        val current = loadPo(poId)
        if (current.status == "CANCELLED") {
            throw ConflictException("Нельзя отметить оплату отменённого заказа", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val updated = dsl.update(PURCHASE_ORDERS)
            .set(PO_IS_PAID, true)
            .set(PO_PAID_BY, actor.userId)
            .set(PO_PAID_AT, now)
            .set(PO_PAYMENT_REF, request.paymentRef?.trim())
            .set(PO_UPDATED_AT, now)
            .set(PO_VERSION, PO_VERSION.plus(1))
            .where(PO_ID.eq(poId).and(PO_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Заказ изменён другим пользователем", code = "VERSION_CONFLICT")
        recordPoHistory(poId, "MARKED_PAID", current.status, current.status, request.comment ?: request.paymentRef, actor.userId, now)
        support.audit(actor.userId, "PURCHASE_ORDER_PAID", "purchase_order", poId, traceId, mapOf("paymentRef" to request.paymentRef))
        return loadPo(poId)
    }

    fun getHistory(idRaw: String): List<HistoryEntryDto> {
        val poId = support.parseId(idRaw, "purchaseOrderId")
        return dsl.select(POH_ID, POH_PO_ID, POH_ACTION, POH_FROM, POH_TO, POH_COMMENT, POH_ACTOR_ID, POH_CREATED_AT)
            .from(PO_HISTORY)
            .where(POH_PO_ID.eq(poId))
            .orderBy(POH_ID.asc())
            .fetch()
            .map {
                HistoryEntryDto(
                    id = it.get(POH_ID).toString(),
                    entityId = it.get(POH_PO_ID).toString(),
                    action = it.get(POH_ACTION),
                    fromStatus = it.get(POH_FROM),
                    toStatus = it.get(POH_TO),
                    comment = it.get(POH_COMMENT),
                    actorId = it.get(POH_ACTOR_ID).toString(),
                    createdAt = support.formatDateTime(it.get(POH_CREATED_AT))!!
                )
            }
    }

    fun listDeliveries(poIdRaw: String?): List<DeliveryDto> {
        val cond = if (!poIdRaw.isNullOrBlank()) {
            DEL_PO_ID.eq(support.parseId(poIdRaw, "purchaseOrderId"))
        } else {
            DSL.noCondition()
        }
        val rows = dsl.select(
            DEL_ID, DEL_PO_ID, DEL_NUMBER, DEL_DATE, DEL_STATUS, DEL_NOTES,
            DEL_CANCEL_REASON, DEL_CREATED_BY, DEL_CREATED_AT
        )
            .from(DELIVERIES)
            .where(cond)
            .orderBy(DEL_ID.desc())
            .limit(200)
            .fetch()
        if (rows.isEmpty()) return emptyList()
        val ids = rows.map { it.get(DEL_ID) }
        val linesByDel = dsl.select(DL_ID, DL_DEL_ID, DL_PO_LINE_ID, DL_QTY, DL_NOTES)
            .from(DELIVERY_LINES)
            .where(DL_DEL_ID.`in`(ids))
            .orderBy(DL_ID.asc())
            .fetch()
            .groupBy { it.get(DL_DEL_ID) }
        val poNumbers = dsl.select(PO_ID, PO_NUMBER)
            .from(PURCHASE_ORDERS)
            .where(PO_ID.`in`(rows.map { it.get(DEL_PO_ID) }.distinct()))
            .fetchMap(PO_ID, PO_NUMBER)

        return rows.map { r ->
            val id = r.get(DEL_ID)
            DeliveryDto(
                id = id.toString(),
                purchaseOrderId = r.get(DEL_PO_ID).toString(),
                purchaseOrderNumber = poNumbers[r.get(DEL_PO_ID)],
                deliveryNumber = r.get(DEL_NUMBER),
                deliveredDate = r.get(DEL_DATE).toString(),
                status = r.get(DEL_STATUS),
                notes = r.get(DEL_NOTES),
                cancelReason = r.get(DEL_CANCEL_REASON),
                createdBy = r.get(DEL_CREATED_BY).toString(),
                createdAt = support.formatDateTime(r.get(DEL_CREATED_AT))!!,
                lines = linesByDel[id].orEmpty().map { l ->
                    DeliveryLineDto(
                        id = l.get(DL_ID).toString(),
                        deliveryId = l.get(DL_DEL_ID).toString(),
                        purchaseOrderLineId = l.get(DL_PO_LINE_ID).toString(),
                        quantity = support.formatDecimal(l.get(DL_QTY)) ?: "0",
                        notes = l.get(DL_NOTES)
                    )
                }
            )
        }
    }

    @Transactional
    fun createDelivery(
        poIdRaw: String,
        request: DeliveryCreateRequest,
        idempotencyKey: String?,
        actor: SubjectPrincipal,
        traceId: String
    ): DeliveryDto = support.executeIdempotent(
        actorId = actor.userId,
        operation = "procurement.deliveries.create",
        clientKey = idempotencyKey,
        method = "POST",
        path = "/api/v1/purchase-orders/$poIdRaw/deliveries",
        body = request,
        status = 201,
        responseType = DeliveryDto::class.java
    ) {
        val poId = support.parseId(poIdRaw, "purchaseOrderId")
        if (request.lines.isEmpty()) {
            throw ValidationException("Поставка должна содержать хотя бы одну строку")
        }
        val po = loadPo(poId)
        if (po.status !in setOf("APPROVED", "SENT", "PARTIALLY_DELIVERED")) {
            throw ConflictException("Регистрация поставки недоступна в статусе ${po.status}", code = "INVALID_STATUS")
        }
        val deliveredDate = support.parseDate(request.deliveredDate, "deliveredDate")
        val number = request.deliveryNumber?.trim()?.takeIf { it.isNotEmpty() } ?: support.generateNumber("DLV")
        val now = support.nowUtc()

        val poLineRows = dsl.select(POL_ID, POL_QTY, POL_DELIVERED_QTY)
            .from(PO_LINES)
            .where(POL_PO_ID.eq(poId))
            .forUpdate()
            .fetch()
            .associateBy { it.get(POL_ID) }

        val deliveryId = dsl.insertInto(DELIVERIES)
            .set(DEL_PO_ID, poId)
            .set(DEL_NUMBER, number)
            .set(DEL_DATE, deliveredDate)
            .set(DEL_STATUS, "REGISTERED")
            .set(DEL_NOTES, request.notes?.trim())
            .set(DEL_CREATED_BY, actor.userId)
            .set(DEL_CREATED_AT, now)
            .returning(DEL_ID)
            .fetchOne()?.get(DEL_ID)
            ?: throw IllegalStateException("Не удалось создать поставку по заказу #$poId")

        for (line in request.lines) {
            val poLineId = support.parseId(line.purchaseOrderLineId, "purchaseOrderLineId")
            val qty = support.parsePositiveDecimal(line.quantity, "quantity")
            val poLine = poLineRows[poLineId]
                ?: throw NotFoundException("Строка заказа $poLineId не найдена")
            val ordered = poLine.get(POL_QTY)
            val already = poLine.get(POL_DELIVERED_QTY)
            if (already.add(qty) > ordered) {
                throw ConflictException("Поставка превышает заказанное количество по строке $poLineId", code = "OVER_DELIVERY")
            }
            dsl.insertInto(DELIVERY_LINES)
                .set(DL_DEL_ID, deliveryId)
                .set(DL_PO_LINE_ID, poLineId)
                .set(DL_QTY, qty)
                .set(DL_NOTES, line.notes?.trim())
                .execute()
            dsl.update(PO_LINES)
                .set(POL_DELIVERED_QTY, POL_DELIVERED_QTY.plus(qty))
                .where(POL_ID.eq(poLineId))
                .execute()
        }

        recomputePoDeliveryStatus(poId, po.status, actor.userId, now)
        support.audit(actor.userId, "DELIVERY_CREATED", "purchase_delivery", deliveryId, traceId, mapOf("purchaseOrderId" to poId, "number" to number))
        listDeliveries(poId.toString()).first { it.id == deliveryId.toString() }
    }

    @Transactional
    fun cancelDelivery(
        deliveryIdRaw: String,
        request: DeliveryCancelRequest,
        actor: SubjectPrincipal,
        traceId: String
    ): DeliveryDto {
        val deliveryId = support.parseId(deliveryIdRaw, "deliveryId")
        val reason = support.requireNonBlank(request.reason, "reason", "Причина отмены обязательна")
        val delRow = dsl.select(DEL_ID, DEL_PO_ID, DEL_STATUS)
            .from(DELIVERIES)
            .where(DEL_ID.eq(deliveryId))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Поставка $deliveryId не найдена")

        if (delRow.get(DEL_STATUS) == "CANCELLED") {
            throw ConflictException("Поставка уже отменена", code = "INVALID_STATUS")
        }
        val poId = delRow.get(DEL_PO_ID)
        val now = support.nowUtc()

        val lines = dsl.select(DL_PO_LINE_ID, DL_QTY)
            .from(DELIVERY_LINES)
            .where(DL_DEL_ID.eq(deliveryId))
            .fetch()
        for (l in lines) {
            val poLineId = l.get(DL_PO_LINE_ID)
            val qty = l.get(DL_QTY)
            dsl.update(PO_LINES)
                .set(
                    POL_DELIVERED_QTY,
                    DSL.field("GREATEST({0} - {1}, 0)", BigDecimal::class.java, POL_DELIVERED_QTY, DSL.`val`(qty))
                )
                .where(POL_ID.eq(poLineId))
                .execute()
        }

        dsl.update(DELIVERIES)
            .set(DEL_STATUS, "CANCELLED")
            .set(DEL_CANCEL_REASON, reason)
            .set(DEL_CANCELLED_BY, actor.userId)
            .set(DEL_CANCELLED_AT, now)
            .where(DEL_ID.eq(deliveryId))
            .execute()

        val poStatus = dsl.select(PO_STATUS).from(PURCHASE_ORDERS).where(PO_ID.eq(poId)).fetchOne(PO_STATUS) ?: "SENT"
        recomputePoDeliveryStatus(poId, poStatus, actor.userId, now)
        support.audit(actor.userId, "DELIVERY_CANCELLED", "purchase_delivery", deliveryId, traceId, mapOf("reason" to reason))
        return listDeliveries(poId.toString()).first { it.id == deliveryId.toString() }
    }

    private fun recomputePoDeliveryStatus(poId: Long, currentStatus: String, actorId: Long, now: OffsetDateTime) {
        if (currentStatus in setOf("CLOSED", "CANCELLED")) return
        val lines = dsl.select(POL_QTY, POL_DELIVERED_QTY)
            .from(PO_LINES)
            .where(POL_PO_ID.eq(poId))
            .fetch()
        if (lines.isEmpty()) return
        val totalOrdered = lines.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.get(POL_QTY)) }
        val totalDelivered = lines.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.get(POL_DELIVERED_QTY)) }
        val newStatus = when {
            totalDelivered <= BigDecimal.ZERO -> "SENT"
            totalDelivered >= totalOrdered -> "DELIVERED"
            else -> "PARTIALLY_DELIVERED"
        }
        if (newStatus != currentStatus) {
            dsl.update(PURCHASE_ORDERS)
                .set(PO_STATUS, newStatus)
                .set(PO_UPDATED_AT, now)
                .set(PO_VERSION, PO_VERSION.plus(1))
                .where(PO_ID.eq(poId))
                .execute()
            recordPoHistory(poId, "DELIVERY_STATUS", currentStatus, newStatus, null, actorId, now)
        }
    }

    private fun transition(
        idRaw: String,
        versionRaw: String,
        allowedFrom: Set<String>,
        targetStatus: String,
        action: String,
        comment: String?,
        actor: SubjectPrincipal,
        traceId: String
    ): PurchaseOrderDto {
        val poId = support.parseId(idRaw, "purchaseOrderId")
        val version = support.parseVersion(versionRaw)
        val current = loadPo(poId)
        if (current.status !in allowedFrom) {
            throw ConflictException("Недопустимый переход из ${current.status} в $targetStatus", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val updated = dsl.update(PURCHASE_ORDERS)
            .set(PO_STATUS, targetStatus)
            .set(PO_UPDATED_AT, now)
            .set(PO_VERSION, PO_VERSION.plus(1))
            .where(PO_ID.eq(poId).and(PO_VERSION.eq(version)))
            .execute()
        if (updated == 0) throw ConflictException("Заказ изменён другим пользователем", code = "VERSION_CONFLICT")
        recordPoHistory(poId, action, current.status, targetStatus, comment, actor.userId, now)
        support.audit(actor.userId, "PURCHASE_ORDER_$action", "purchase_order", poId, traceId)
        return loadPo(poId)
    }

    private fun insertPoLines(poId: Long, lines: List<PurchaseOrderLineRequest>): BigDecimal {
        var total = BigDecimal.ZERO
        for (line in lines) {
            val nomId = support.parseId(line.nomenclatureId, "nomenclatureId")
            val demandLineId = support.parseOptionalId(line.demandLineId, "demandLineId")
            val qty = support.parsePositiveDecimal(line.quantity, "quantity")
            val price = support.parseNonNegativeDecimal(line.unitPrice, "unitPrice")
            val vatRate = support.parseNonNegativeDecimal(line.vatRate.ifBlank { "0" }, "vatRate")
            val lineTotal = qty.multiply(price).setScale(4, RoundingMode.HALF_UP)
            total = total.add(lineTotal)

            dsl.insertInto(PO_LINES)
                .set(POL_PO_ID, poId)
                .set(POL_DEMAND_LINE_ID, demandLineId)
                .set(POL_NOM_ID, nomId)
                .set(POL_QTY, qty)
                .set(POL_DELIVERED_QTY, BigDecimal.ZERO)
                .set(POL_UNIT, line.unit.trim().ifEmpty { "PCS" })
                .set(POL_UNIT_PRICE, price)
                .set(POL_VAT_RATE, vatRate)
                .set(POL_LINE_TOTAL, lineTotal)
                .set(POL_NOTES, line.notes?.trim())
                .execute()
        }
        return total.setScale(2, RoundingMode.HALF_UP)
    }

    private fun loadPo(poId: Long): PurchaseOrderDto {
        val r = dsl.select(
            PO_ID, PO_NUMBER, PO_SUPPLIER_ID, PO_SOURCE_OFFER_ID, PO_CURRENCY, PO_TOTAL_AMOUNT,
            PO_EXPECTED_DATE, PO_PAYMENT_TERMS, PO_DELIVERY_ADDRESS, PO_NOTES, PO_STATUS,
            PO_IS_PAID, PO_PAID_AT, PO_PAYMENT_REF, PO_APPROVED_AT, PO_SENT_AT, PO_CLOSED_AT,
            PO_CANCEL_REASON, PO_CREATED_BY, PO_CREATED_AT, PO_UPDATED_AT, PO_VERSION
        )
            .from(PURCHASE_ORDERS)
            .where(PO_ID.eq(poId))
            .fetchOne()
            ?: throw NotFoundException("Заказ поставщику $poId не найден")

        val supplierName = loadSupplierNames(setOf(r.get(PO_SUPPLIER_ID)))[r.get(PO_SUPPLIER_ID)]
        val demandIds = dsl.select(POD_DEMAND_ID)
            .from(PO_DEMANDS)
            .where(POD_PO_ID.eq(poId))
            .fetch(POD_DEMAND_ID)
            .map { it.toString() }

        val lineRows = dsl.select(
            POL_ID, POL_PO_ID, POL_DEMAND_LINE_ID, POL_NOM_ID, POL_QTY, POL_DELIVERED_QTY,
            POL_UNIT, POL_UNIT_PRICE, POL_VAT_RATE, POL_LINE_TOTAL, POL_NOTES
        )
            .from(PO_LINES)
            .where(POL_PO_ID.eq(poId))
            .orderBy(POL_ID.asc())
            .fetch()

        val nomIds = lineRows.map { it.get(POL_NOM_ID) }.toSet()
        val noms = if (nomIds.isEmpty()) emptyMap() else {
            dsl.select(NOM_ID, NOM_CODE, NOM_NAME)
                .from(NOMENCLATURE)
                .where(NOM_ID.`in`(nomIds))
                .fetch()
                .associateBy { it.get(NOM_ID) }
        }

        val lines = lineRows.map { l ->
            val nom = noms[l.get(POL_NOM_ID)]
            val qty = l.get(POL_QTY)
            val delivered = l.get(POL_DELIVERED_QTY)
            PurchaseOrderLineDto(
                id = l.get(POL_ID).toString(),
                purchaseOrderId = l.get(POL_PO_ID).toString(),
                demandLineId = l.get(POL_DEMAND_LINE_ID)?.toString(),
                nomenclatureId = l.get(POL_NOM_ID).toString(),
                nomenclatureCode = nom?.get(NOM_CODE),
                nomenclatureName = nom?.get(NOM_NAME),
                quantity = support.formatDecimal(qty) ?: "0",
                deliveredQty = support.formatDecimal(delivered) ?: "0",
                remainingQty = support.formatDecimal(qty.subtract(delivered).max(BigDecimal.ZERO)) ?: "0",
                unit = l.get(POL_UNIT),
                unitPrice = support.formatDecimal(l.get(POL_UNIT_PRICE)) ?: "0",
                vatRate = support.formatDecimal(l.get(POL_VAT_RATE)) ?: "0",
                lineTotal = support.formatMoney(l.get(POL_LINE_TOTAL)),
                notes = l.get(POL_NOTES)
            )
        }
        return mapPoHeader(r, supplierName, demandIds, lines)
    }

    private fun mapPoHeader(
        r: Record,
        supplierName: String?,
        demandIds: List<String>,
        lines: List<PurchaseOrderLineDto>
    ) = PurchaseOrderDto(
        id = r.get(PO_ID).toString(),
        number = r.get(PO_NUMBER),
        supplierId = r.get(PO_SUPPLIER_ID).toString(),
        supplierName = supplierName,
        sourceOfferId = r.get(PO_SOURCE_OFFER_ID)?.toString(),
        demandIds = demandIds,
        currency = r.get(PO_CURRENCY),
        totalAmount = support.formatMoney(r.get(PO_TOTAL_AMOUNT)),
        expectedDeliveryDate = r.get(PO_EXPECTED_DATE)?.toString(),
        paymentTerms = r.get(PO_PAYMENT_TERMS),
        deliveryAddress = r.get(PO_DELIVERY_ADDRESS),
        notes = r.get(PO_NOTES),
        status = r.get(PO_STATUS),
        isPaid = r.get(PO_IS_PAID),
        paidAt = support.formatDateTime(r.get(PO_PAID_AT)),
        paymentRef = r.get(PO_PAYMENT_REF),
        approvedAt = support.formatDateTime(r.get(PO_APPROVED_AT)),
        sentAt = support.formatDateTime(r.get(PO_SENT_AT)),
        closedAt = support.formatDateTime(r.get(PO_CLOSED_AT)),
        cancelReason = r.get(PO_CANCEL_REASON),
        createdBy = r.get(PO_CREATED_BY).toString(),
        createdAt = support.formatDateTime(r.get(PO_CREATED_AT))!!,
        updatedAt = support.formatDateTime(r.get(PO_UPDATED_AT))!!,
        version = r.get(PO_VERSION).toString(),
        lines = lines
    )

    private fun loadSupplierNames(ids: Set<Long>): Map<Long, String> {
        if (ids.isEmpty()) return emptyMap()
        return dsl.select(CP_ID, CP_NAME)
            .from(COUNTERPARTIES)
            .where(CP_ID.`in`(ids))
            .fetchMap(CP_ID, CP_NAME)
    }

    private fun recordPoHistory(
        poId: Long,
        action: String,
        fromStatus: String?,
        toStatus: String?,
        comment: String?,
        actorId: Long,
        now: OffsetDateTime
    ) {
        dsl.insertInto(PO_HISTORY)
            .set(POH_PO_ID, poId)
            .set(POH_ACTION, action)
            .set(POH_FROM, fromStatus)
            .set(POH_TO, toStatus)
            .set(POH_COMMENT, comment)
            .set(POH_ACTOR_ID, actorId)
            .set(POH_CREATED_AT, now)
            .execute()
    }

    companion object {
        private val PURCHASE_ORDERS = DSL.table(DSL.name("procurement", "purchase_orders"))
        private val PO_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val PO_NUMBER = DSL.field(DSL.name("number"), String::class.java)
        private val PO_SUPPLIER_ID = DSL.field(DSL.name("supplier_id"), Long::class.javaObjectType)
        private val PO_SOURCE_OFFER_ID = DSL.field(DSL.name("source_offer_id"), Long::class.javaObjectType)
        private val PO_CURRENCY = DSL.field(DSL.name("currency"), String::class.java)
        private val PO_TOTAL_AMOUNT = DSL.field(DSL.name("total_amount"), BigDecimal::class.java)
        private val PO_EXPECTED_DATE = DSL.field(DSL.name("expected_delivery_date"), LocalDate::class.java)
        private val PO_PAYMENT_TERMS = DSL.field(DSL.name("payment_terms"), String::class.java)
        private val PO_DELIVERY_ADDRESS = DSL.field(DSL.name("delivery_address"), String::class.java)
        private val PO_NOTES = DSL.field(DSL.name("notes"), String::class.java)
        private val PO_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val PO_IS_PAID = DSL.field(DSL.name("is_paid"), Boolean::class.javaObjectType)
        private val PO_PAID_BY = DSL.field(DSL.name("paid_by"), Long::class.javaObjectType)
        private val PO_PAID_AT = DSL.field(DSL.name("paid_at"), OffsetDateTime::class.java)
        private val PO_PAYMENT_REF = DSL.field(DSL.name("payment_ref"), String::class.java)
        private val PO_APPROVED_BY = DSL.field(DSL.name("approved_by"), Long::class.javaObjectType)
        private val PO_APPROVED_AT = DSL.field(DSL.name("approved_at"), OffsetDateTime::class.java)
        private val PO_SENT_BY = DSL.field(DSL.name("sent_by"), Long::class.javaObjectType)
        private val PO_SENT_AT = DSL.field(DSL.name("sent_at"), OffsetDateTime::class.java)
        private val PO_CLOSED_BY = DSL.field(DSL.name("closed_by"), Long::class.javaObjectType)
        private val PO_CLOSED_AT = DSL.field(DSL.name("closed_at"), OffsetDateTime::class.java)
        private val PO_CANCEL_REASON = DSL.field(DSL.name("cancel_reason"), String::class.java)
        private val PO_CANCELLED_BY = DSL.field(DSL.name("cancelled_by"), Long::class.javaObjectType)
        private val PO_CANCELLED_AT = DSL.field(DSL.name("cancelled_at"), OffsetDateTime::class.java)
        private val PO_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val PO_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)
        private val PO_UPDATED_AT = DSL.field(DSL.name("updated_at"), OffsetDateTime::class.java)
        private val PO_VERSION = DSL.field(DSL.name("version"), Long::class.javaObjectType)

        private val PO_DEMANDS = DSL.table(DSL.name("procurement", "purchase_order_demands"))
        private val POD_PO_ID = DSL.field(DSL.name("purchase_order_id"), Long::class.javaObjectType)
        private val POD_DEMAND_ID = DSL.field(DSL.name("demand_id"), Long::class.javaObjectType)

        private val PO_LINES = DSL.table(DSL.name("procurement", "purchase_order_lines"))
        private val POL_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val POL_PO_ID = DSL.field(DSL.name("purchase_order_id"), Long::class.javaObjectType)
        private val POL_DEMAND_LINE_ID = DSL.field(DSL.name("demand_line_id"), Long::class.javaObjectType)
        private val POL_NOM_ID = DSL.field(DSL.name("nomenclature_id"), Long::class.javaObjectType)
        private val POL_QTY = DSL.field(DSL.name("quantity"), BigDecimal::class.java)
        private val POL_DELIVERED_QTY = DSL.field(DSL.name("delivered_qty"), BigDecimal::class.java)
        private val POL_UNIT = DSL.field(DSL.name("unit"), String::class.java)
        private val POL_UNIT_PRICE = DSL.field(DSL.name("unit_price"), BigDecimal::class.java)
        private val POL_VAT_RATE = DSL.field(DSL.name("vat_rate"), BigDecimal::class.java)
        private val POL_LINE_TOTAL = DSL.field(DSL.name("line_total"), BigDecimal::class.java)
        private val POL_NOTES = DSL.field(DSL.name("notes"), String::class.java)

        private val PO_HISTORY = DSL.table(DSL.name("procurement", "purchase_order_history"))
        private val POH_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val POH_PO_ID = DSL.field(DSL.name("purchase_order_id"), Long::class.javaObjectType)
        private val POH_ACTION = DSL.field(DSL.name("action"), String::class.java)
        private val POH_FROM = DSL.field(DSL.name("from_status"), String::class.java)
        private val POH_TO = DSL.field(DSL.name("to_status"), String::class.java)
        private val POH_COMMENT = DSL.field(DSL.name("comment"), String::class.java)
        private val POH_ACTOR_ID = DSL.field(DSL.name("actor_id"), Long::class.javaObjectType)
        private val POH_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val DELIVERIES = DSL.table(DSL.name("procurement", "purchase_deliveries"))
        private val DEL_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val DEL_PO_ID = DSL.field(DSL.name("purchase_order_id"), Long::class.javaObjectType)
        private val DEL_NUMBER = DSL.field(DSL.name("delivery_number"), String::class.java)
        private val DEL_DATE = DSL.field(DSL.name("delivered_date"), LocalDate::class.java)
        private val DEL_STATUS = DSL.field(DSL.name("status"), String::class.java)
        private val DEL_NOTES = DSL.field(DSL.name("notes"), String::class.java)
        private val DEL_CANCEL_REASON = DSL.field(DSL.name("cancel_reason"), String::class.java)
        private val DEL_CANCELLED_BY = DSL.field(DSL.name("cancelled_by"), Long::class.javaObjectType)
        private val DEL_CANCELLED_AT = DSL.field(DSL.name("cancelled_at"), OffsetDateTime::class.java)
        private val DEL_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val DEL_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val DELIVERY_LINES = DSL.table(DSL.name("procurement", "purchase_delivery_lines"))
        private val DL_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val DL_DEL_ID = DSL.field(DSL.name("delivery_id"), Long::class.javaObjectType)
        private val DL_PO_LINE_ID = DSL.field(DSL.name("purchase_order_line_id"), Long::class.javaObjectType)
        private val DL_QTY = DSL.field(DSL.name("quantity"), BigDecimal::class.java)
        private val DL_NOTES = DSL.field(DSL.name("notes"), String::class.java)

        private val COUNTERPARTIES = DSL.table(DSL.name("crm", "counterparties"))
        private val CP_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val CP_NAME = DSL.field(DSL.name("name"), String::class.java)

        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("name"), String::class.java)
    }
}
