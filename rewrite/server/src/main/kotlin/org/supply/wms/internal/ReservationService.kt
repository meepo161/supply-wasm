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
class ReservationService(
    private val dsl: DSLContext,
    private val ledger: WmsLedgerService,
    private val warehouseService: WarehouseService,
    private val support: WmsSupport
) {
    @Transactional(readOnly = true)
    fun listReservations(
        warehouseId: Long?,
        nomenclatureId: Long?,
        status: String?,
        limit: Int?,
        cursor: String?
    ): PageResponse<ReservationDto> {
        val pageSize = support.normalizeLimit(limit)
        val scope = "res|wh=${warehouseId ?: ""}|nom=${nomenclatureId ?: ""}|st=${status ?: ""}"
        val lastId = support.decodeCursor(cursor, scope)

        var condition: org.jooq.Condition = DSL.trueCondition()
        if (warehouseId != null) condition = condition.and(RES_WH_ID.eq(warehouseId))
        if (nomenclatureId != null) condition = condition.and(RES_NOM_ID.eq(nomenclatureId))
        if (!status.isNullOrBlank()) condition = condition.and(RES_STATUS.eq(status.trim().uppercase()))
        if (lastId != null) condition = condition.and(RES_ID.lt(lastId))

        val rows = dsl.selectFrom(RESERVATIONS)
            .where(condition)
            .orderBy(RES_ID.desc())
            .limit(pageSize + 1)
            .fetch()

        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.subList(0, pageSize) else rows
        val items = pageRows.map { loadReservationDto(it.get(RES_ID)!!) }
        val nextCursor = if (hasMore && items.isNotEmpty()) support.encodeCursor(items.last().id.toLong(), scope) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    @Transactional(readOnly = true)
    fun getReservation(id: Long): ReservationDto = loadReservationDto(id)

    @Transactional
    fun createReservation(request: CreateReservationRequest, actorId: Long, idempotencyKey: String?): ReservationDto =
        support.executeIdempotent(
            actorId = actorId,
            operation = "WMS_RESERVATION_CREATE",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/reservations",
            requestBody = request,
            statusCode = 201,
            resultType = ReservationDto::class.java
        ) {
            val whId = support.parseId(request.warehouseId, "warehouseId")
            val nomId = support.parseId(request.nomenclatureId, "nomenclatureId")
            val locId = support.parseOptionalId(request.locationId, "locationId")
            val lotId = support.parseOptionalId(request.lotId, "lotId")
            val serialId = support.parseOptionalId(request.serialId, "serialId")
            val projectId = support.parseOptionalId(request.projectId, "projectId")
            val taskId = support.parseOptionalId(request.taskId, "taskId")
            val qty = support.parseDecimal(request.quantity, "quantity")
            val ownerId = support.parseOptionalId(request.ownerId, "ownerId") ?: actorId
            val reasonType = request.reasonType.trim().uppercase()

            warehouseService.ensureWarehouseExists(whId)
            validateReason(reasonType, projectId, taskId)

            // Find candidate positions with available stock, ordered FIFO by expiry/location/id.
            var posCond = LOC_WH_ID.eq(whId)
                .and(POS_NOM_ID.eq(nomId))
                .and(BAL_PHYSICAL_QTY.gt(BAL_RESERVED_QTY))
            if (locId != null) posCond = posCond.and(POS_LOC_ID.eq(locId))
            if (lotId != null) posCond = posCond.and(POS_LOT_ID.eq(lotId))
            if (serialId != null) posCond = posCond.and(POS_SERIAL_ID.eq(serialId))

            val candidates = dsl.select(POS_ID, BAL_PHYSICAL_QTY, BAL_RESERVED_QTY)
                .from(BALANCE)
                .join(POSITION).on(POS_ID.eq(BAL_POSITION_ID))
                .join(LOCATIONS).on(LOC_ID.eq(POS_LOC_ID))
                .leftJoin(LOTS).on(LOT_ID.eq(POS_LOT_ID))
                .where(posCond)
                .orderBy(LOT_EXPIRY_DATE.asc().nullsLast(), POS_ID.asc())
                .forUpdate()
                .of(BALANCE)
                .fetch()

            val totalAvailable = candidates.fold(BigDecimal.ZERO) { acc, r ->
                acc.add(r.get(BAL_PHYSICAL_QTY)!!.subtract(r.get(BAL_RESERVED_QTY)!!))
            }
            if (totalAvailable < qty) {
                throw ConflictException(
                    "Недостаточно свободного остатка для резервирования (доступно ${support.fmtQty(totalAvailable)}, требуется ${support.fmtQty(qty)})",
                    code = "INSUFFICIENT_AVAILABLE_STOCK"
                )
            }

            val now = support.nowUtc()
            val resId = dsl.insertInto(RESERVATIONS)
                .set(RES_NUMBER, support.nextDocNumber("RES"))
                .set(RES_REASON_TYPE, reasonType)
                .set(RES_PROJECT_ID, projectId)
                .set(RES_TASK_ID, taskId)
                .set(RES_REASON_NOTE, request.reasonNote?.trim()?.takeIf { it.isNotEmpty() })
                .set(RES_NOM_ID, nomId)
                .set(RES_WH_ID, whId)
                .set(RES_LOC_ID, locId)
                .set(RES_LOT_ID, lotId)
                .set(RES_SERIAL_ID, serialId)
                .set(RES_QTY, qty)
                .set(RES_ISSUED_QTY, BigDecimal.ZERO)
                .set(RES_STATUS, "ACTIVE")
                .set(RES_OWNER_ID, ownerId)
                .set(RES_EXPIRES_AT, support.parseOptionalTimestamp(request.expiresAt, "expiresAt"))
                .set(RES_CREATED_AT, now)
                .set(RES_CREATED_BY, actorId)
                .returningResult(RES_ID)
                .fetchOne()!!
                .value1()!!

            var remainingToAllocate = qty
            for (c in candidates) {
                if (remainingToAllocate.compareTo(BigDecimal.ZERO) == 0) break
                val posId = c.get(POS_ID)!!
                val avail = c.get(BAL_PHYSICAL_QTY)!!.subtract(c.get(BAL_RESERVED_QTY)!!)
                if (avail <= BigDecimal.ZERO) continue
                val take = avail.min(remainingToAllocate)
                ledger.increaseReserved(posId, resId, take)
                remainingToAllocate = remainingToAllocate.subtract(take)
            }

            insertHistory(resId, "CREATED", null, "ACTIVE", null, qty, request.reasonNote, actorId)
            support.audit(actorId, "WMS_RESERVATION_CREATED", "reservation", resId, mapOf("qty" to support.fmtQty(qty)))
            loadReservationDto(resId)
        }

    @Transactional
    fun releaseReservation(id: Long, request: ReleaseReservationRequest, actorId: Long): ReservationDto {
        val row = dsl.select(RES_ID, RES_STATUS, RES_QTY, RES_ISSUED_QTY, RES_VERSION)
            .from(RESERVATIONS)
            .where(RES_ID.eq(id))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Резерв #$id не найден")

        val status = row.get(RES_STATUS)!!
        val version = row.get(RES_VERSION)!!
        if (status != "ACTIVE") {
            throw ConflictException("Невозможно снять резерв в статусе $status", code = "INVALID_STATUS")
        }
        if (version != request.version) {
            throw ConflictException("Резерв изменён", code = "VERSION_CONFLICT", details = mapOf("version" to version.toString()))
        }

        val allocs = dsl.select(ALLOC_POS_ID, ALLOC_REMAINING)
            .from(ALLOCATION)
            .where(ALLOC_RES_ID.eq(id).and(ALLOC_REMAINING.gt(BigDecimal.ZERO)))
            .orderBy(ALLOC_POS_ID.asc())
            .forUpdate()
            .fetch()

        for (a in allocs) {
            ledger.decreaseReserved(a.get(ALLOC_POS_ID)!!, id, a.get(ALLOC_REMAINING)!!)
        }

        dsl.update(RESERVATIONS)
            .set(RES_STATUS, "RELEASED")
            .set(RES_VERSION, version + 1L)
            .where(RES_ID.eq(id))
            .execute()

        val qty = row.get(RES_QTY)!!
        insertHistory(id, "RELEASED", "ACTIVE", "RELEASED", qty, row.get(RES_ISSUED_QTY), request.reason, actorId)
        support.audit(actorId, "WMS_RESERVATION_RELEASED", "reservation", id)
        return loadReservationDto(id)
    }

    /**
     * Releases up to `qty` from an active reservation during issue posting.
     * Transitions the reservation to FULFILLED when issued_quantity == quantity.
     */
    fun consumeForIssue(reservationId: Long, positionId: Long, qty: BigDecimal, actorId: Long) {
        val row = dsl.select(RES_STATUS, RES_QTY, RES_ISSUED_QTY, RES_VERSION)
            .from(RESERVATIONS)
            .where(RES_ID.eq(reservationId))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Резерв #$reservationId не найден")
        if (row.get(RES_STATUS) != "ACTIVE") {
            throw ConflictException("Резерв #$reservationId не активен", code = "INVALID_STATUS")
        }
        ledger.decreaseReserved(positionId, reservationId, qty)
        val totalQty = row.get(RES_QTY)!!
        val newIssued = row.get(RES_ISSUED_QTY)!!.add(qty)
        val newStatus = if (newIssued.compareTo(totalQty) == 0) "FULFILLED" else "ACTIVE"
        dsl.update(RESERVATIONS)
            .set(RES_ISSUED_QTY, newIssued)
            .set(RES_STATUS, newStatus)
            .set(RES_VERSION, row.get(RES_VERSION)!! + 1L)
            .where(RES_ID.eq(reservationId))
            .execute()
        insertHistory(
            reservationId,
            if (newStatus == "FULFILLED") "FULFILLED" else "ISSUED",
            "ACTIVE",
            newStatus,
            row.get(RES_ISSUED_QTY),
            newIssued,
            "Выдача со склада",
            actorId
        )
    }

    private fun validateReason(reasonType: String, projectId: Long?, taskId: Long?) {
        when (reasonType) {
            "PROJECT" -> if (projectId == null || taskId != null) {
                throw ValidationException("Для причины PROJECT требуется projectId (без taskId)")
            }
            "DEPARTMENT_TASK" -> if (taskId == null || projectId != null) {
                throw ValidationException("Для причины DEPARTMENT_TASK требуется taskId (без projectId)")
            }
            "PRODUCTION_ORDER", "STOCKPILE", "REPAIR", "OTHER" -> if (projectId != null || taskId != null) {
                throw ValidationException("Для причины $reasonType поля projectId и taskId должны быть пустыми")
            }
            else -> throw ValidationException("Недопустимый тип причины резерва '$reasonType'")
        }
    }

    private fun insertHistory(
        reservationId: Long,
        action: String,
        fromStatus: String?,
        toStatus: String?,
        qtyBefore: BigDecimal?,
        qtyAfter: BigDecimal?,
        reason: String?,
        actorId: Long
    ) {
        dsl.insertInto(RES_HISTORY)
            .set(RH_RES_ID, reservationId)
            .set(RH_ACTION, action)
            .set(RH_FROM_STATUS, fromStatus)
            .set(RH_TO_STATUS, toStatus)
            .set(RH_QTY_BEFORE, qtyBefore)
            .set(RH_QTY_AFTER, qtyAfter)
            .set(RH_REASON, reason?.trim()?.takeIf { it.isNotEmpty() })
            .set(RH_CHANGED_BY, actorId)
            .set(RH_CREATED_AT, support.nowUtc())
            .execute()
    }

    private fun loadReservationDto(id: Long): ReservationDto {
        val r = dsl.select(
            RES_ID, RES_NUMBER, RES_REASON_TYPE, RES_PROJECT_ID, RES_TASK_ID, RES_REASON_NOTE,
            RES_NOM_ID, NOM_CODE, NOM_NAME, RES_WH_ID, RES_LOC_ID, RES_LOT_ID, RES_SERIAL_ID,
            RES_QTY, RES_ISSUED_QTY, RES_STATUS, RES_OWNER_ID, RES_EXPIRES_AT,
            RES_CREATED_AT, RES_CREATED_BY, RES_VERSION
        )
            .from(RESERVATIONS)
            .join(NOMENCLATURE).on(NOM_ID.eq(RES_NOM_ID))
            .where(RES_ID.eq(id))
            .fetchOne()
            ?: throw NotFoundException("Резерв #$id не найден")

        val allocs = dsl.select(
            ALLOC_POS_ID, POS_LOC_ID, LOC_CODE, POS_LOT_ID, POS_SERIAL_ID, ALLOC_REMAINING
        )
            .from(ALLOCATION)
            .join(POSITION).on(POS_ID.eq(ALLOC_POS_ID))
            .join(LOCATIONS).on(LOC_ID.eq(POS_LOC_ID))
            .where(ALLOC_RES_ID.eq(id))
            .orderBy(ALLOC_POS_ID.asc())
            .fetch()
            .map {
                ReservationAllocationDto(
                    positionId = it.get(ALLOC_POS_ID).toString(),
                    locationId = it.get(POS_LOC_ID).toString(),
                    locationCode = it.get(LOC_CODE)!!,
                    lotId = it.get(POS_LOT_ID)?.toString(),
                    serialId = it.get(POS_SERIAL_ID)?.toString(),
                    remaining = support.fmtQty(it.get(ALLOC_REMAINING))
                )
            }

        val history = dsl.select(
            RH_ID, RH_ACTION, RH_FROM_STATUS, RH_TO_STATUS, RH_QTY_BEFORE, RH_QTY_AFTER, RH_REASON, RH_CHANGED_BY, RH_CREATED_AT
        )
            .from(RES_HISTORY)
            .where(RH_RES_ID.eq(id))
            .orderBy(RH_ID.asc())
            .fetch()
            .map {
                ReservationHistoryDto(
                    id = it.get(RH_ID).toString(),
                    action = it.get(RH_ACTION)!!,
                    fromStatus = it.get(RH_FROM_STATUS),
                    toStatus = it.get(RH_TO_STATUS),
                    quantityBefore = it.get(RH_QTY_BEFORE)?.let { q -> support.fmtQty(q) },
                    quantityAfter = it.get(RH_QTY_AFTER)?.let { q -> support.fmtQty(q) },
                    reason = it.get(RH_REASON),
                    changedBy = it.get(RH_CHANGED_BY).toString(),
                    createdAt = support.fmtTs(it.get(RH_CREATED_AT))
                )
            }

        val qty = r.get(RES_QTY)!!
        val issued = r.get(RES_ISSUED_QTY)!!
        return ReservationDto(
            id = r.get(RES_ID).toString(),
            number = r.get(RES_NUMBER)!!,
            reasonType = r.get(RES_REASON_TYPE)!!,
            projectId = r.get(RES_PROJECT_ID)?.toString(),
            taskId = r.get(RES_TASK_ID)?.toString(),
            reasonNote = r.get(RES_REASON_NOTE),
            nomenclatureId = r.get(RES_NOM_ID).toString(),
            nomenclatureCode = r.get(NOM_CODE),
            nomenclatureName = r.get(NOM_NAME),
            warehouseId = r.get(RES_WH_ID).toString(),
            locationId = r.get(RES_LOC_ID)?.toString(),
            lotId = r.get(RES_LOT_ID)?.toString(),
            serialId = r.get(RES_SERIAL_ID)?.toString(),
            quantity = support.fmtQty(qty),
            issuedQuantity = support.fmtQty(issued),
            remainingQuantity = support.fmtQty(qty.subtract(issued)),
            status = r.get(RES_STATUS)!!,
            ownerId = r.get(RES_OWNER_ID).toString(),
            expiresAt = support.fmtTsOrNull(r.get(RES_EXPIRES_AT)),
            createdAt = support.fmtTs(r.get(RES_CREATED_AT)),
            createdBy = r.get(RES_CREATED_BY).toString(),
            version = r.get(RES_VERSION)!!,
            allocations = allocs,
            history = history
        )
    }

    companion object {
        private val RESERVATIONS = DSL.table(DSL.name("wms", "reservations"))
        private val RES_ID = DSL.field(DSL.name("wms", "reservations", "id"), Long::class.javaObjectType)
        private val RES_NUMBER = DSL.field(DSL.name("wms", "reservations", "number"), String::class.java)
        private val RES_REASON_TYPE = DSL.field(DSL.name("wms", "reservations", "reason_type"), String::class.java)
        private val RES_PROJECT_ID = DSL.field(DSL.name("wms", "reservations", "project_id"), Long::class.javaObjectType)
        private val RES_TASK_ID = DSL.field(DSL.name("wms", "reservations", "task_id"), Long::class.javaObjectType)
        private val RES_REASON_NOTE = DSL.field(DSL.name("wms", "reservations", "reason_note"), String::class.java)
        private val RES_NOM_ID = DSL.field(DSL.name("wms", "reservations", "nomenclature_id"), Long::class.javaObjectType)
        private val RES_WH_ID = DSL.field(DSL.name("wms", "reservations", "warehouse_id"), Long::class.javaObjectType)
        private val RES_LOC_ID = DSL.field(DSL.name("wms", "reservations", "location_id"), Long::class.javaObjectType)
        private val RES_LOT_ID = DSL.field(DSL.name("wms", "reservations", "lot_id"), Long::class.javaObjectType)
        private val RES_SERIAL_ID = DSL.field(DSL.name("wms", "reservations", "serial_id"), Long::class.javaObjectType)
        private val RES_QTY = DSL.field(DSL.name("wms", "reservations", "quantity"), BigDecimal::class.java)
        private val RES_ISSUED_QTY = DSL.field(DSL.name("wms", "reservations", "issued_quantity"), BigDecimal::class.java)
        private val RES_STATUS = DSL.field(DSL.name("wms", "reservations", "status"), String::class.java)
        private val RES_OWNER_ID = DSL.field(DSL.name("wms", "reservations", "owner_id"), Long::class.javaObjectType)
        private val RES_EXPIRES_AT = DSL.field(DSL.name("wms", "reservations", "expires_at"), OffsetDateTime::class.java)
        private val RES_CREATED_AT = DSL.field(DSL.name("wms", "reservations", "created_at"), OffsetDateTime::class.java)
        private val RES_CREATED_BY = DSL.field(DSL.name("wms", "reservations", "created_by"), Long::class.javaObjectType)
        private val RES_VERSION = DSL.field(DSL.name("wms", "reservations", "version"), Long::class.javaObjectType)

        private val ALLOCATION = DSL.table(DSL.name("wms", "allocation"))
        private val ALLOC_RES_ID = DSL.field(DSL.name("wms", "allocation", "reservation_id"), Long::class.javaObjectType)
        private val ALLOC_POS_ID = DSL.field(DSL.name("wms", "allocation", "position_id"), Long::class.javaObjectType)
        private val ALLOC_REMAINING = DSL.field(DSL.name("wms", "allocation", "remaining"), BigDecimal::class.java)

        private val RES_HISTORY = DSL.table(DSL.name("wms", "reservation_history"))
        private val RH_ID = DSL.field(DSL.name("wms", "reservation_history", "id"), Long::class.javaObjectType)
        private val RH_RES_ID = DSL.field(DSL.name("wms", "reservation_history", "reservation_id"), Long::class.javaObjectType)
        private val RH_ACTION = DSL.field(DSL.name("wms", "reservation_history", "action"), String::class.java)
        private val RH_FROM_STATUS = DSL.field(DSL.name("wms", "reservation_history", "from_status"), String::class.java)
        private val RH_TO_STATUS = DSL.field(DSL.name("wms", "reservation_history", "to_status"), String::class.java)
        private val RH_QTY_BEFORE = DSL.field(DSL.name("wms", "reservation_history", "quantity_before"), BigDecimal::class.java)
        private val RH_QTY_AFTER = DSL.field(DSL.name("wms", "reservation_history", "quantity_after"), BigDecimal::class.java)
        private val RH_REASON = DSL.field(DSL.name("wms", "reservation_history", "reason"), String::class.java)
        private val RH_CHANGED_BY = DSL.field(DSL.name("wms", "reservation_history", "changed_by"), Long::class.javaObjectType)
        private val RH_CREATED_AT = DSL.field(DSL.name("wms", "reservation_history", "created_at"), OffsetDateTime::class.java)

        private val POSITION = DSL.table(DSL.name("wms", "position"))
        private val POS_ID = DSL.field(DSL.name("wms", "position", "id"), Long::class.javaObjectType)
        private val POS_LOC_ID = DSL.field(DSL.name("wms", "position", "location_id"), Long::class.javaObjectType)
        private val POS_NOM_ID = DSL.field(DSL.name("wms", "position", "nomenclature_id"), Long::class.javaObjectType)
        private val POS_LOT_ID = DSL.field(DSL.name("wms", "position", "lot_id"), Long::class.javaObjectType)
        private val POS_SERIAL_ID = DSL.field(DSL.name("wms", "position", "serial_id"), Long::class.javaObjectType)

        private val BALANCE = DSL.table(DSL.name("wms", "balance"))
        private val BAL_POSITION_ID = DSL.field(DSL.name("wms", "balance", "position_id"), Long::class.javaObjectType)
        private val BAL_PHYSICAL_QTY = DSL.field(DSL.name("wms", "balance", "physical_qty"), BigDecimal::class.java)
        private val BAL_RESERVED_QTY = DSL.field(DSL.name("wms", "balance", "reserved_qty"), BigDecimal::class.java)

        private val LOCATIONS = DSL.table(DSL.name("wms", "storage_locations"))
        private val LOC_ID = DSL.field(DSL.name("wms", "storage_locations", "id"), Long::class.javaObjectType)
        private val LOC_WH_ID = DSL.field(DSL.name("wms", "storage_locations", "warehouse_id"), Long::class.javaObjectType)
        private val LOC_CODE = DSL.field(DSL.name("wms", "storage_locations", "code"), String::class.java)

        private val LOTS = DSL.table(DSL.name("wms", "lots"))
        private val LOT_ID = DSL.field(DSL.name("wms", "lots", "id"), Long::class.javaObjectType)
        private val LOT_EXPIRY_DATE = DSL.field(DSL.name("wms", "lots", "expiry_date"), java.time.LocalDate::class.java)

        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("catalog", "nomenclature", "code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("catalog", "nomenclature", "name"), String::class.java)
    }
}
