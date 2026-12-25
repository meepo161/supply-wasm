package org.supply.wms.internal

import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.api.PageResponse
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.wms.api.*
import java.math.BigDecimal
import java.time.OffsetDateTime

@Service
class TransferService(
    private val dsl: DSLContext,
    private val ledger: WmsLedgerService,
    private val warehouseService: WarehouseService,
    private val support: WmsSupport
) {
    @Transactional(readOnly = true)
    fun listTransfers(
        warehouseId: Long?,
        nomenclatureId: Long?,
        status: String?,
        limit: Int?,
        cursor: String?
    ): PageResponse<TransferDto> {
        val pageSize = support.normalizeLimit(limit)
        val scope = "transfers|wh=${warehouseId ?: ""}|nom=${nomenclatureId ?: ""}|st=${status ?: ""}"
        val lastId = support.decodeCursor(cursor, scope)

        var condition: org.jooq.Condition = DSL.trueCondition()
        if (warehouseId != null) {
            condition = condition.and(T_FROM_WH_ID.eq(warehouseId).or(T_TO_WH_ID.eq(warehouseId)))
        }
        if (nomenclatureId != null) condition = condition.and(T_NOM_ID.eq(nomenclatureId))
        if (!status.isNullOrBlank()) condition = condition.and(T_STATUS.eq(status.trim().uppercase()))
        if (lastId != null) condition = condition.and(T_ID.lt(lastId))

        val rows = dsl.selectFrom(TRANSFERS)
            .where(condition)
            .orderBy(T_ID.desc())
            .limit(pageSize + 1)
            .fetch()

        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.subList(0, pageSize) else rows
        val items = pageRows.map { loadTransferDto(it.get(T_ID)!!) }
        val nextCursor = if (hasMore && items.isNotEmpty()) support.encodeCursor(items.last().id.toLong(), scope) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    @Transactional(readOnly = true)
    fun getTransfer(id: Long): TransferDto = loadTransferDto(id)

    @Transactional
    fun createTransfer(request: CreateTransferRequest, actorId: Long, idempotencyKey: String?): TransferDto =
        support.executeIdempotent(
            actorId = actorId,
            operation = "WMS_TRANSFER_CREATE",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/transfers",
            requestBody = request,
            statusCode = 201,
            resultType = TransferDto::class.java
        ) {
            val kind = request.transferKind.trim().uppercase()
            val fromWh = support.parseId(request.fromWarehouseId, "fromWarehouseId")
            val fromLoc = support.parseId(request.fromLocationId, "fromLocationId")
            val toWh = support.parseId(request.toWarehouseId, "toWarehouseId")
            val toLoc = support.parseId(request.toLocationId, "toLocationId")
            val nomId = support.parseId(request.nomenclatureId, "nomenclatureId")
            val lotId = support.parseOptionalId(request.lotId, "lotId")
            val serialId = support.parseOptionalId(request.serialId, "serialId")
            val qty = support.parseDecimal(request.quantity, "quantity")

            warehouseService.ensureWarehouseExists(fromWh)
            warehouseService.ensureWarehouseExists(toWh)

            when (kind) {
                "INTERNAL" -> if (fromWh != toWh || fromLoc == toLoc) {
                    throw ValidationException("Для INTERNAL перемещения склады должны совпадать, а ячейки различаться")
                }
                "INTER_WAREHOUSE" -> if (fromWh == toWh) {
                    throw ValidationException("Для INTER_WAREHOUSE перемещения склады должны различаться")
                }
                else -> throw ValidationException("Недопустимый вид перемещения '$kind'")
            }
            if (serialId != null && qty.compareTo(BigDecimal.ONE) != 0) {
                throw ValidationException("Для серийного товара количество должно быть равно 1")
            }

            val id = dsl.insertInto(TRANSFERS)
                .set(T_NUMBER, support.nextDocNumber("TRF"))
                .set(T_KIND, kind)
                .set(T_FROM_WH_ID, fromWh)
                .set(T_FROM_LOC_ID, fromLoc)
                .set(T_TO_WH_ID, toWh)
                .set(T_TO_LOC_ID, toLoc)
                .set(T_NOM_ID, nomId)
                .set(T_LOT_ID, lotId)
                .set(T_SERIAL_ID, serialId)
                .set(T_QTY, qty)
                .set(T_STATUS, "CREATED")
                .set(T_NOTE, request.note?.trim()?.takeIf { it.isNotEmpty() })
                .set(T_CREATED_AT, support.nowUtc())
                .set(T_CREATED_BY, actorId)
                .returningResult(T_ID)
                .fetchOne()!!
                .value1()!!

            insertEvent(id, "CREATED", null, "CREATED", qty, null, request.note, actorId)
            support.audit(actorId, "WMS_TRANSFER_CREATED", "transfer", id, mapOf("kind" to kind))
            loadTransferDto(id)
        }

    @Transactional
    fun shipTransfer(id: Long, request: ShipTransferRequest, actorId: Long, idempotencyKey: String?): TransferDto =
        support.executeIdempotentWithCommandRow(
            actorId = actorId,
            operation = "WMS_TRANSFER_SHIP",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/transfers/$id/ship",
            requestBody = request,
            statusCode = 200,
            resultType = TransferDto::class.java
        ) { commandId ->
            val t = lockTransfer(id)
            if (t.status != "CREATED") {
                throw ConflictException("Отгрузка возможна только из статуса CREATED (текущий ${t.status})", code = "INVALID_STATUS")
            }
            checkVersion(t.version, request.version)
            val transitLocId = support.parseId(request.transitLocationId, "transitLocationId")

            ledger.postTransfer(
                commandId = commandId,
                ordinal = 0,
                documentId = id,
                fromLocationId = t.fromLocationId,
                toLocationId = transitLocId,
                nomenclatureId = t.nomenclatureId,
                lotId = t.lotId,
                serialId = t.serialId,
                quantity = t.quantity,
                actorId = actorId,
                note = request.note ?: "Отгрузка перемещения"
            )

            dsl.update(TRANSFERS)
                .set(T_STATUS, "SHIPPED")
                .set(T_TRANSIT_LOC_ID, transitLocId)
                .set(T_SHIPPED_AT, support.nowUtc())
                .set(T_SHIPPED_BY, actorId)
                .set(T_VERSION, t.version + 1L)
                .where(T_ID.eq(id))
                .execute()

            insertEvent(id, "SHIPPED", "CREATED", "SHIPPED", t.quantity, null, request.note, actorId)
            support.audit(actorId, "WMS_TRANSFER_SHIPPED", "transfer", id)
            loadTransferDto(id)
        }

    @Transactional
    fun markInTransit(id: Long, request: MarkTransferInTransitRequest, actorId: Long): TransferDto {
        val t = lockTransfer(id)
        if (t.status != "SHIPPED") {
            throw ConflictException("Перевод в путь возможен только из статуса SHIPPED", code = "INVALID_STATUS")
        }
        checkVersion(t.version, request.version)

        dsl.update(TRANSFERS)
            .set(T_STATUS, "IN_TRANSIT")
            .set(T_VERSION, t.version + 1L)
            .where(T_ID.eq(id))
            .execute()

        insertEvent(id, "IN_TRANSIT", "SHIPPED", "IN_TRANSIT", t.quantity, null, request.note, actorId)
        support.audit(actorId, "WMS_TRANSFER_IN_TRANSIT", "transfer", id)
        return loadTransferDto(id)
    }

    @Transactional
    fun receiveTransfer(id: Long, request: ReceiveTransferRequest, actorId: Long, idempotencyKey: String?): TransferDto =
        support.executeIdempotentWithCommandRow(
            actorId = actorId,
            operation = "WMS_TRANSFER_RECEIVE",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/transfers/$id/receive",
            requestBody = request,
            statusCode = 200,
            resultType = TransferDto::class.java
        ) { commandId ->
            val t = lockTransfer(id)
            checkVersion(t.version, request.version)

            val receivedQty = request.receivedQuantity?.takeIf { it.isNotBlank() }?.let {
                support.parseDecimal(it, "receivedQuantity", allowZero = true)
            } ?: t.quantity
            if (receivedQty > t.quantity) {
                throw ValidationException("Принятое количество не может превышать отправленное (${support.fmtQty(t.quantity)})")
            }

            val sourceLocId = when {
                t.kind == "INTERNAL" && t.status == "CREATED" -> t.fromLocationId
                t.status == "SHIPPED" || t.status == "IN_TRANSIT" -> t.transitLocationId
                    ?: throw ConflictException("Отсутствует транзитная ячейка для перемещения #$id")
                else -> throw ConflictException("Приёмка перемещения невозможна в статусе ${t.status}", code = "INVALID_STATUS")
            }

            if (receivedQty > BigDecimal.ZERO) {
                ledger.postTransfer(
                    commandId = commandId,
                    ordinal = 0,
                    documentId = id,
                    fromLocationId = sourceLocId,
                    toLocationId = t.toLocationId,
                    nomenclatureId = t.nomenclatureId,
                    lotId = t.lotId,
                    serialId = t.serialId,
                    quantity = receivedQty,
                    actorId = actorId,
                    note = request.note ?: "Приёмка перемещения"
                )
            }

            val discrepancy = t.quantity.subtract(receivedQty)
            val newStatus = if (discrepancy.compareTo(BigDecimal.ZERO) == 0) "RECEIVED" else "DISCREPANCY"
            if (newStatus == "DISCREPANCY" && t.status == "CREATED") {
                throw ValidationException("Расхождение при перемещении требует предварительной отгрузки (SHIPPED)")
            }

            dsl.update(TRANSFERS)
                .set(T_STATUS, newStatus)
                .set(T_RECEIVED_QTY, receivedQty)
                .set(T_DISC_QTY, if (discrepancy > BigDecimal.ZERO) discrepancy else null)
                .set(T_DISC_REASON, request.discrepancyReason?.trim()?.takeIf { it.isNotEmpty() })
                .set(T_RECEIVED_AT, support.nowUtc())
                .set(T_RECEIVED_BY, actorId)
                .set(T_VERSION, t.version + 1L)
                .where(T_ID.eq(id))
                .execute()

            insertEvent(
                id,
                newStatus,
                t.status,
                newStatus,
                receivedQty,
                if (discrepancy > BigDecimal.ZERO) discrepancy else null,
                request.note ?: request.discrepancyReason,
                actorId
            )
            support.audit(actorId, "WMS_TRANSFER_$newStatus", "transfer", id)
            loadTransferDto(id)
        }

    @Transactional
    fun cancelTransfer(id: Long, request: CancelTransferRequest, actorId: Long): TransferDto {
        val t = lockTransfer(id)
        if (t.status != "CREATED") {
            throw ConflictException("Отмена возможна только из статуса CREATED (текущий ${t.status})", code = "INVALID_STATUS")
        }
        checkVersion(t.version, request.version)

        dsl.update(TRANSFERS)
            .set(T_STATUS, "CANCELLED")
            .set(T_CANCELLED_AT, support.nowUtc())
            .set(T_CANCELLED_BY, actorId)
            .set(T_CANCEL_REASON, request.reason?.trim()?.takeIf { it.isNotEmpty() })
            .set(T_VERSION, t.version + 1L)
            .where(T_ID.eq(id))
            .execute()

        insertEvent(id, "CANCELLED", "CREATED", "CANCELLED", null, null, request.reason, actorId)
        support.audit(actorId, "WMS_TRANSFER_CANCELLED", "transfer", id)
        return loadTransferDto(id)
    }

    private data class LockedTransfer(
        val id: Long,
        val kind: String,
        val status: String,
        val fromLocationId: Long,
        val toLocationId: Long,
        val transitLocationId: Long?,
        val nomenclatureId: Long,
        val lotId: Long?,
        val serialId: Long?,
        val quantity: BigDecimal,
        val version: Long
    )

    private fun lockTransfer(id: Long): LockedTransfer {
        val row = dsl.select(
            T_ID, T_KIND, T_STATUS, T_FROM_LOC_ID, T_TO_LOC_ID, T_TRANSIT_LOC_ID,
            T_NOM_ID, T_LOT_ID, T_SERIAL_ID, T_QTY, T_VERSION
        )
            .from(TRANSFERS)
            .where(T_ID.eq(id))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Перемещение #$id не найдено")
        return LockedTransfer(
            id = row.get(T_ID)!!,
            kind = row.get(T_KIND)!!,
            status = row.get(T_STATUS)!!,
            fromLocationId = row.get(T_FROM_LOC_ID)!!,
            toLocationId = row.get(T_TO_LOC_ID)!!,
            transitLocationId = row.get(T_TRANSIT_LOC_ID),
            nomenclatureId = row.get(T_NOM_ID)!!,
            lotId = row.get(T_LOT_ID),
            serialId = row.get(T_SERIAL_ID),
            quantity = row.get(T_QTY)!!,
            version = row.get(T_VERSION)!!
        )
    }

    private fun checkVersion(actual: Long, expected: Long) {
        if (actual != expected) {
            throw ConflictException("Перемещение изменено", code = "VERSION_CONFLICT", details = mapOf("version" to actual.toString()))
        }
    }

    private fun insertEvent(
        transferId: Long,
        action: String,
        fromStatus: String?,
        toStatus: String?,
        qty: BigDecimal?,
        discQty: BigDecimal?,
        note: String?,
        actorId: Long
    ) {
        dsl.insertInto(TRANSFER_EVENTS)
            .set(TE_TRANSFER_ID, transferId)
            .set(TE_ACTION, action)
            .set(TE_FROM_STATUS, fromStatus)
            .set(TE_TO_STATUS, toStatus)
            .set(TE_QTY, qty)
            .set(TE_DISC_QTY, discQty)
            .set(TE_NOTE, note?.trim()?.takeIf { it.isNotEmpty() })
            .set(TE_CHANGED_BY, actorId)
            .set(TE_CREATED_AT, support.nowUtc())
            .execute()
    }

    private fun loadTransferDto(id: Long): TransferDto {
        val r = dsl.select(
            T_ID, T_NUMBER, T_KIND, T_FROM_WH_ID, T_FROM_LOC_ID, T_TO_WH_ID, T_TO_LOC_ID,
            T_TRANSIT_LOC_ID, T_NOM_ID, NOM_CODE, NOM_NAME, T_LOT_ID, T_SERIAL_ID,
            T_QTY, T_RECEIVED_QTY, T_DISC_QTY, T_DISC_REASON, T_STATUS, T_NOTE,
            T_SHIPPED_AT, T_SHIPPED_BY, T_RECEIVED_AT, T_RECEIVED_BY,
            T_CANCELLED_AT, T_CANCELLED_BY, T_CANCEL_REASON,
            T_CREATED_AT, T_CREATED_BY, T_VERSION
        )
            .from(TRANSFERS)
            .join(NOMENCLATURE).on(NOM_ID.eq(T_NOM_ID))
            .where(T_ID.eq(id))
            .fetchOne()
            ?: throw NotFoundException("Перемещение #$id не найдено")

        val events = dsl.select(
            TE_ID, TE_ACTION, TE_FROM_STATUS, TE_TO_STATUS, TE_QTY, TE_DISC_QTY, TE_NOTE, TE_CHANGED_BY, TE_CREATED_AT
        )
            .from(TRANSFER_EVENTS)
            .where(TE_TRANSFER_ID.eq(id))
            .orderBy(TE_ID.asc())
            .fetch()
            .map {
                TransferEventDto(
                    id = it.get(TE_ID).toString(),
                    action = it.get(TE_ACTION)!!,
                    fromStatus = it.get(TE_FROM_STATUS),
                    toStatus = it.get(TE_TO_STATUS),
                    quantity = it.get(TE_QTY)?.let { q -> support.fmtQty(q) },
                    discrepancyQuantity = it.get(TE_DISC_QTY)?.let { q -> support.fmtQty(q) },
                    note = it.get(TE_NOTE),
                    changedBy = it.get(TE_CHANGED_BY).toString(),
                    createdAt = support.fmtTs(it.get(TE_CREATED_AT))
                )
            }

        return TransferDto(
            id = r.get(T_ID).toString(),
            number = r.get(T_NUMBER)!!,
            transferKind = r.get(T_KIND)!!,
            fromWarehouseId = r.get(T_FROM_WH_ID).toString(),
            fromLocationId = r.get(T_FROM_LOC_ID).toString(),
            toWarehouseId = r.get(T_TO_WH_ID).toString(),
            toLocationId = r.get(T_TO_LOC_ID).toString(),
            transitLocationId = r.get(T_TRANSIT_LOC_ID)?.toString(),
            nomenclatureId = r.get(T_NOM_ID).toString(),
            nomenclatureCode = r.get(NOM_CODE),
            nomenclatureName = r.get(NOM_NAME),
            lotId = r.get(T_LOT_ID)?.toString(),
            serialId = r.get(T_SERIAL_ID)?.toString(),
            quantity = support.fmtQty(r.get(T_QTY)),
            receivedQuantity = r.get(T_RECEIVED_QTY)?.let { support.fmtQty(it) },
            discrepancyQuantity = r.get(T_DISC_QTY)?.let { support.fmtQty(it) },
            discrepancyReason = r.get(T_DISC_REASON),
            status = r.get(T_STATUS)!!,
            note = r.get(T_NOTE),
            shippedAt = support.fmtTsOrNull(r.get(T_SHIPPED_AT)),
            shippedBy = r.get(T_SHIPPED_BY)?.toString(),
            receivedAt = support.fmtTsOrNull(r.get(T_RECEIVED_AT)),
            receivedBy = r.get(T_RECEIVED_BY)?.toString(),
            cancelledAt = support.fmtTsOrNull(r.get(T_CANCELLED_AT)),
            cancelledBy = r.get(T_CANCELLED_BY)?.toString(),
            cancelReason = r.get(T_CANCEL_REASON),
            createdAt = support.fmtTs(r.get(T_CREATED_AT)),
            createdBy = r.get(T_CREATED_BY).toString(),
            version = r.get(T_VERSION)!!,
            events = events
        )
    }

    companion object {
        private val TRANSFERS = DSL.table(DSL.name("wms", "transfers"))
        private val T_ID = DSL.field(DSL.name("wms", "transfers", "id"), Long::class.javaObjectType)
        private val T_NUMBER = DSL.field(DSL.name("wms", "transfers", "number"), String::class.java)
        private val T_KIND = DSL.field(DSL.name("wms", "transfers", "transfer_kind"), String::class.java)
        private val T_FROM_WH_ID = DSL.field(DSL.name("wms", "transfers", "from_warehouse_id"), Long::class.javaObjectType)
        private val T_FROM_LOC_ID = DSL.field(DSL.name("wms", "transfers", "from_location_id"), Long::class.javaObjectType)
        private val T_TO_WH_ID = DSL.field(DSL.name("wms", "transfers", "to_warehouse_id"), Long::class.javaObjectType)
        private val T_TO_LOC_ID = DSL.field(DSL.name("wms", "transfers", "to_location_id"), Long::class.javaObjectType)
        private val T_TRANSIT_LOC_ID = DSL.field(DSL.name("wms", "transfers", "transit_location_id"), Long::class.javaObjectType)
        private val T_NOM_ID = DSL.field(DSL.name("wms", "transfers", "nomenclature_id"), Long::class.javaObjectType)
        private val T_LOT_ID = DSL.field(DSL.name("wms", "transfers", "lot_id"), Long::class.javaObjectType)
        private val T_SERIAL_ID = DSL.field(DSL.name("wms", "transfers", "serial_id"), Long::class.javaObjectType)
        private val T_QTY = DSL.field(DSL.name("wms", "transfers", "quantity"), BigDecimal::class.java)
        private val T_RECEIVED_QTY = DSL.field(DSL.name("wms", "transfers", "received_quantity"), BigDecimal::class.java)
        private val T_DISC_QTY = DSL.field(DSL.name("wms", "transfers", "discrepancy_quantity"), BigDecimal::class.java)
        private val T_DISC_REASON = DSL.field(DSL.name("wms", "transfers", "discrepancy_reason"), String::class.java)
        private val T_STATUS = DSL.field(DSL.name("wms", "transfers", "status"), String::class.java)
        private val T_NOTE = DSL.field(DSL.name("wms", "transfers", "note"), String::class.java)
        private val T_SHIPPED_AT = DSL.field(DSL.name("wms", "transfers", "shipped_at"), OffsetDateTime::class.java)
        private val T_SHIPPED_BY = DSL.field(DSL.name("wms", "transfers", "shipped_by"), Long::class.javaObjectType)
        private val T_RECEIVED_AT = DSL.field(DSL.name("wms", "transfers", "received_at"), OffsetDateTime::class.java)
        private val T_RECEIVED_BY = DSL.field(DSL.name("wms", "transfers", "received_by"), Long::class.javaObjectType)
        private val T_CANCELLED_AT = DSL.field(DSL.name("wms", "transfers", "cancelled_at"), OffsetDateTime::class.java)
        private val T_CANCELLED_BY = DSL.field(DSL.name("wms", "transfers", "cancelled_by"), Long::class.javaObjectType)
        private val T_CANCEL_REASON = DSL.field(DSL.name("wms", "transfers", "cancel_reason"), String::class.java)
        private val T_CREATED_AT = DSL.field(DSL.name("wms", "transfers", "created_at"), OffsetDateTime::class.java)
        private val T_CREATED_BY = DSL.field(DSL.name("wms", "transfers", "created_by"), Long::class.javaObjectType)
        private val T_VERSION = DSL.field(DSL.name("wms", "transfers", "version"), Long::class.javaObjectType)

        private val TRANSFER_EVENTS = DSL.table(DSL.name("wms", "transfer_events"))
        private val TE_ID = DSL.field(DSL.name("wms", "transfer_events", "id"), Long::class.javaObjectType)
        private val TE_TRANSFER_ID = DSL.field(DSL.name("wms", "transfer_events", "transfer_id"), Long::class.javaObjectType)
        private val TE_ACTION = DSL.field(DSL.name("wms", "transfer_events", "action"), String::class.java)
        private val TE_FROM_STATUS = DSL.field(DSL.name("wms", "transfer_events", "from_status"), String::class.java)
        private val TE_TO_STATUS = DSL.field(DSL.name("wms", "transfer_events", "to_status"), String::class.java)
        private val TE_QTY = DSL.field(DSL.name("wms", "transfer_events", "quantity"), BigDecimal::class.java)
        private val TE_DISC_QTY = DSL.field(DSL.name("wms", "transfer_events", "discrepancy_quantity"), BigDecimal::class.java)
        private val TE_NOTE = DSL.field(DSL.name("wms", "transfer_events", "note"), String::class.java)
        private val TE_CHANGED_BY = DSL.field(DSL.name("wms", "transfer_events", "changed_by"), Long::class.javaObjectType)
        private val TE_CREATED_AT = DSL.field(DSL.name("wms", "transfer_events", "created_at"), OffsetDateTime::class.java)

        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("catalog", "nomenclature", "code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("catalog", "nomenclature", "name"), String::class.java)
    }
}
