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
class InventoryService(
    private val dsl: DSLContext,
    private val ledger: WmsLedgerService,
    private val warehouseService: WarehouseService,
    private val support: WmsSupport
) {
    @Transactional(readOnly = true)
    fun listInventories(warehouseId: Long?, status: String?, limit: Int?, cursor: String?): PageResponse<InventoryDto> {
        val pageSize = support.normalizeLimit(limit)
        val scope = "inv|wh=${warehouseId ?: ""}|st=${status ?: ""}"
        val lastId = support.decodeCursor(cursor, scope)

        var condition: org.jooq.Condition = DSL.trueCondition()
        if (warehouseId != null) condition = condition.and(INV_WH_ID.eq(warehouseId))
        if (!status.isNullOrBlank()) condition = condition.and(INV_STATUS.eq(status.trim().uppercase()))
        if (lastId != null) condition = condition.and(INV_ID.lt(lastId))

        val rows = dsl.selectFrom(INVENTORIES).where(condition).orderBy(INV_ID.desc()).limit(pageSize + 1).fetch()
        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.subList(0, pageSize) else rows
        val items = pageRows.map { loadInventoryDto(it.get(INV_ID)!!) }
        val nextCursor = if (hasMore && items.isNotEmpty()) support.encodeCursor(items.last().id.toLong(), scope) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    @Transactional(readOnly = true)
    fun getInventory(id: Long): InventoryDto = loadInventoryDto(id)

    @Transactional
    fun createInventory(request: CreateInventoryRequest, actorId: Long, idempotencyKey: String?): InventoryDto =
        support.executeIdempotent(
            actorId = actorId,
            operation = "WMS_INVENTORY_CREATE",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/inventories",
            requestBody = request,
            statusCode = 201,
            resultType = InventoryDto::class.java
        ) {
            val whId = support.parseId(request.warehouseId, "warehouseId")
            warehouseService.ensureWarehouseExists(whId)
            val scopeType = request.scopeType.trim().uppercase()
            val scopeLocId = support.parseOptionalId(request.scopeLocationId, "scopeLocationId")
            val scopeNomId = support.parseOptionalId(request.scopeNomenclatureId, "scopeNomenclatureId")

            when (scopeType) {
                "WAREHOUSE" -> if (scopeLocId != null || scopeNomId != null) {
                    throw ValidationException("Для области WAREHOUSE не указывайте scopeLocationId/scopeNomenclatureId")
                }
                "ZONE", "CELL" -> if (scopeLocId == null || scopeNomId != null) {
                    throw ValidationException("Для области $scopeType требуется scopeLocationId (без scopeNomenclatureId)")
                }
                "NOMENCLATURE" -> if (scopeNomId == null || scopeLocId != null) {
                    throw ValidationException("Для области NOMENCLATURE требуется scopeNomenclatureId (без scopeLocationId)")
                }
                else -> throw ValidationException("Недопустимая область инвентаризации '$scopeType'")
            }

            val id = dsl.insertInto(INVENTORIES)
                .set(INV_NUMBER, support.nextDocNumber("INV"))
                .set(INV_WH_ID, whId)
                .set(INV_SCOPE_TYPE, scopeType)
                .set(INV_SCOPE_LOC_ID, scopeLocId)
                .set(INV_SCOPE_NOM_ID, scopeNomId)
                .set(INV_STATUS, "DRAFT")
                .set(INV_NOTE, request.note?.trim()?.takeIf { it.isNotEmpty() })
                .set(INV_CREATED_AT, support.nowUtc())
                .set(INV_CREATED_BY, actorId)
                .returningResult(INV_ID)
                .fetchOne()!!
                .value1()!!

            support.audit(actorId, "WMS_INVENTORY_CREATED", "inventory", id, mapOf("scopeType" to scopeType))
            loadInventoryDto(id)
        }

    @Transactional
    fun bookInventory(id: Long, request: InventoryActionRequest, actorId: Long): InventoryDto {
        val inv = lockInventory(id)
        if (inv.status != "DRAFT") {
            throw ConflictException("Фиксация снимка возможна только из статуса DRAFT", code = "INVALID_STATUS")
        }
        checkVersion(inv.version, request.version)

        var posCond = LOC_WH_ID.eq(inv.warehouseId).and(BAL_PHYSICAL_QTY.ge(BigDecimal.ZERO))
        when (inv.scopeType) {
            "CELL", "ZONE" -> posCond = posCond.and(POS_LOC_ID.eq(inv.scopeLocationId))
            "NOMENCLATURE" -> posCond = posCond.and(POS_NOM_ID.eq(inv.scopeNomenclatureId))
        }

        val rows = dsl.select(POS_LOC_ID, POS_NOM_ID, POS_LOT_ID, POS_SERIAL_ID, BAL_PHYSICAL_QTY)
            .from(BALANCE)
            .join(POSITION).on(POS_ID.eq(BAL_POSITION_ID))
            .join(LOCATIONS).on(LOC_ID.eq(POS_LOC_ID))
            .where(posCond)
            .orderBy(POS_ID.asc())
            .fetch()

        rows.forEach { r ->
            dsl.insertInto(SNAPSHOT)
                .set(SNAP_INV_ID, id)
                .set(SNAP_LOC_ID, r.get(POS_LOC_ID)!!)
                .set(SNAP_NOM_ID, r.get(POS_NOM_ID)!!)
                .set(SNAP_LOT_ID, r.get(POS_LOT_ID))
                .set(SNAP_SERIAL_ID, r.get(POS_SERIAL_ID))
                .set(SNAP_BOOK_QTY, r.get(BAL_PHYSICAL_QTY)!!)
                .execute()
        }

        dsl.update(INVENTORIES)
            .set(INV_STATUS, "BOOKED")
            .set(INV_BOOKED_AT, support.nowUtc())
            .set(INV_BOOKED_BY, actorId)
            .set(INV_VERSION, inv.version + 1L)
            .where(INV_ID.eq(id))
            .execute()

        support.audit(actorId, "WMS_INVENTORY_BOOKED", "inventory", id, mapOf("snapshotRows" to rows.size))
        return loadInventoryDto(id)
    }

    @Transactional
    fun submitCounts(id: Long, request: SubmitInventoryCountsRequest, actorId: Long): InventoryDto {
        val inv = lockInventory(id)
        if (inv.status !in setOf("BOOKED", "COUNTING", "DISCREPANCY")) {
            throw ConflictException("Ввод подсчётов недоступен в статусе ${inv.status}", code = "INVALID_STATUS")
        }
        checkVersion(inv.version, request.version)
        if (request.counts.isEmpty()) throw ValidationException("Укажите хотя бы один подсчёт")

        val now = support.nowUtc()
        var hasDiscrepancy = false

        request.counts.forEach { c ->
            val snapId = support.parseId(c.snapshotId, "snapshotId")
            val counted = support.parseDecimal(c.countedQuantity, "countedQuantity", allowZero = true)
            val snap = dsl.select(SNAP_ID, SNAP_LOC_ID, SNAP_NOM_ID, SNAP_LOT_ID, SNAP_SERIAL_ID, SNAP_BOOK_QTY)
                .from(SNAPSHOT)
                .where(SNAP_ID.eq(snapId).and(SNAP_INV_ID.eq(id)))
                .fetchOne()
                ?: throw NotFoundException("Строка снимка #$snapId не найдена")

            dsl.insertInto(COUNTS)
                .set(CNT_INV_ID, id)
                .set(CNT_SNAP_ID, snapId)
                .set(CNT_QTY, counted)
                .set(CNT_RECOUNT, c.recount)
                .set(CNT_NOTE, c.note?.trim()?.takeIf { it.isNotEmpty() })
                .set(CNT_BY, actorId)
                .set(CNT_CREATED_AT, now)
                .execute()

            val bookQty = snap.get(SNAP_BOOK_QTY)!!
            val diff = counted.subtract(bookQty)
            if (diff.compareTo(BigDecimal.ZERO) != 0) {
                hasDiscrepancy = true
                val kind = if (diff > BigDecimal.ZERO) "SURPLUS" else "SHORTAGE"
                dsl.insertInto(DISCREPANCIES)
                    .set(DISC_INV_ID, id)
                    .set(DISC_SNAP_ID, snapId)
                    .set(DISC_LOC_ID, snap.get(SNAP_LOC_ID)!!)
                    .set(DISC_NOM_ID, snap.get(SNAP_NOM_ID)!!)
                    .set(DISC_LOT_ID, snap.get(SNAP_LOT_ID))
                    .set(DISC_SERIAL_ID, snap.get(SNAP_SERIAL_ID))
                    .set(DISC_BOOK_QTY, bookQty)
                    .set(DISC_COUNTED_QTY, counted)
                    .set(DISC_DIFF, diff)
                    .set(DISC_KIND, kind)
                    .set(DISC_NOTE, c.note?.trim()?.takeIf { it.isNotEmpty() })
                    .execute()
            }
        }

        val newStatus = if (hasDiscrepancy) "DISCREPANCY" else "COUNTING"
        dsl.update(INVENTORIES)
            .set(INV_STATUS, newStatus)
            .set(INV_COUNTED_AT, now)
            .set(INV_COUNTED_BY, actorId)
            .set(INV_VERSION, inv.version + 1L)
            .where(INV_ID.eq(id))
            .execute()

        support.audit(actorId, "WMS_INVENTORY_COUNTED", "inventory", id, mapOf("status" to newStatus))
        return loadInventoryDto(id)
    }

    @Transactional
    fun approveInventory(id: Long, request: InventoryActionRequest, actorId: Long): InventoryDto {
        val inv = lockInventory(id)
        if (inv.status !in setOf("COUNTING", "DISCREPANCY")) {
            throw ConflictException("Утверждение возможно только из статусов COUNTING/DISCREPANCY", code = "INVALID_STATUS")
        }
        checkVersion(inv.version, request.version)

        dsl.update(INVENTORIES)
            .set(INV_STATUS, "APPROVED")
            .set(INV_APPROVED_AT, support.nowUtc())
            .set(INV_APPROVED_BY, actorId)
            .set(INV_VERSION, inv.version + 1L)
            .where(INV_ID.eq(id))
            .execute()

        support.audit(actorId, "WMS_INVENTORY_APPROVED", "inventory", id)
        return loadInventoryDto(id)
    }

    @Transactional
    fun postInventory(id: Long, request: InventoryActionRequest, actorId: Long, idempotencyKey: String?): InventoryDto =
        support.executeIdempotentWithCommandRow(
            actorId = actorId,
            operation = "WMS_INVENTORY_POST",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/inventories/$id/post",
            requestBody = request,
            statusCode = 200,
            resultType = InventoryDto::class.java
        ) { commandId ->
            val inv = lockInventory(id)
            if (inv.status != "APPROVED" && inv.status != "COUNTING") {
                throw ConflictException("Проведение возможно только из статуса APPROVED или COUNTING (текущий ${inv.status})", code = "INVALID_STATUS")
            }
            checkVersion(inv.version, request.version)

            // Latest count per snapshot_id
            val latestCounts = dsl.select(CNT_SNAP_ID, CNT_QTY)
                .from(COUNTS)
                .where(CNT_INV_ID.eq(id))
                .orderBy(CNT_ID.asc())
                .fetch()
                .associate { it.get(CNT_SNAP_ID)!! to it.get(CNT_QTY)!! }

            val snapshots = dsl.select(SNAP_ID, SNAP_LOC_ID, SNAP_NOM_ID, SNAP_LOT_ID, SNAP_SERIAL_ID, SNAP_BOOK_QTY)
                .from(SNAPSHOT)
                .where(SNAP_INV_ID.eq(id))
                .orderBy(SNAP_ID.asc())
                .fetch()

            var ordinal = 0
            for (s in snapshots) {
                val snapId = s.get(SNAP_ID)!!
                val counted = latestCounts[snapId] ?: continue
                val bookQty = s.get(SNAP_BOOK_QTY)!!
                val diff = counted.subtract(bookQty)
                if (diff.compareTo(BigDecimal.ZERO) == 0) continue

                val posId = ledger.getOrCreatePosition(
                    s.get(SNAP_LOC_ID)!!,
                    s.get(SNAP_NOM_ID)!!,
                    s.get(SNAP_LOT_ID),
                    s.get(SNAP_SERIAL_ID)
                )
                val mvType = if (diff > BigDecimal.ZERO) "ADJUSTMENT_IN" else "ADJUSTMENT_OUT"
                ledger.postSingleLeg(
                    commandId = commandId,
                    ordinal = ordinal++,
                    movementType = mvType,
                    documentType = "INVENTORY",
                    documentId = id,
                    positionId = posId,
                    delta = diff,
                    actorId = actorId,
                    note = request.note ?: "Корректировка по инвентаризации"
                )
            }

            dsl.update(INVENTORIES)
                .set(INV_STATUS, "POSTED")
                .set(INV_POSTED_AT, support.nowUtc())
                .set(INV_POSTED_BY, actorId)
                .set(INV_VERSION, inv.version + 1L)
                .where(INV_ID.eq(id))
                .execute()

            support.audit(actorId, "WMS_INVENTORY_POSTED", "inventory", id, mapOf("adjustments" to ordinal))
            loadInventoryDto(id)
        }

    @Transactional
    fun pauseInventory(id: Long, request: InventoryActionRequest, actorId: Long): InventoryDto {
        val inv = lockInventory(id)
        if (inv.status !in setOf("BOOKED", "COUNTING", "DISCREPANCY")) {
            throw ConflictException("Приостановка возможна только из BOOKED/COUNTING/DISCREPANCY", code = "INVALID_STATUS")
        }
        checkVersion(inv.version, request.version)

        dsl.update(INVENTORIES)
            .set(INV_PAUSED_FROM_STATUS, inv.status)
            .set(INV_STATUS, "PAUSED")
            .set(INV_PAUSED_AT, support.nowUtc())
            .set(INV_PAUSED_BY, actorId)
            .set(INV_VERSION, inv.version + 1L)
            .where(INV_ID.eq(id))
            .execute()

        support.audit(actorId, "WMS_INVENTORY_PAUSED", "inventory", id)
        return loadInventoryDto(id)
    }

    @Transactional
    fun resumeInventory(id: Long, request: InventoryActionRequest, actorId: Long): InventoryDto {
        val inv = lockInventory(id)
        if (inv.status != "PAUSED" || inv.pausedFromStatus == null) {
            throw ConflictException("Возобновление возможно только из статуса PAUSED", code = "INVALID_STATUS")
        }
        checkVersion(inv.version, request.version)

        dsl.update(INVENTORIES)
            .set(INV_STATUS, inv.pausedFromStatus)
            .set(INV_PAUSED_AT, null as OffsetDateTime?)
            .set(INV_PAUSED_BY, null as Long?)
            .set(INV_PAUSED_FROM_STATUS, null as String?)
            .set(INV_VERSION, inv.version + 1L)
            .where(INV_ID.eq(id))
            .execute()

        support.audit(actorId, "WMS_INVENTORY_RESUMED", "inventory", id)
        return loadInventoryDto(id)
    }

    @Transactional
    fun cancelInventory(id: Long, request: CancelInventoryRequest, actorId: Long): InventoryDto {
        val inv = lockInventory(id)
        if (inv.status == "POSTED" || inv.status == "CANCELLED") {
            throw ConflictException("Отмена невозможна в статусе ${inv.status}", code = "INVALID_STATUS")
        }
        checkVersion(inv.version, request.version)

        dsl.update(INVENTORIES)
            .set(INV_STATUS, "CANCELLED")
            .set(INV_CANCELLED_AT, support.nowUtc())
            .set(INV_CANCELLED_BY, actorId)
            .set(INV_CANCEL_REASON, request.reason?.trim()?.takeIf { it.isNotEmpty() })
            .set(INV_PAUSED_AT, null as OffsetDateTime?)
            .set(INV_PAUSED_BY, null as Long?)
            .set(INV_PAUSED_FROM_STATUS, null as String?)
            .set(INV_VERSION, inv.version + 1L)
            .where(INV_ID.eq(id))
            .execute()

        support.audit(actorId, "WMS_INVENTORY_CANCELLED", "inventory", id)
        return loadInventoryDto(id)
    }

    private data class LockedInv(
        val id: Long,
        val warehouseId: Long,
        val scopeType: String,
        val scopeLocationId: Long?,
        val scopeNomenclatureId: Long?,
        val status: String,
        val pausedFromStatus: String?,
        val version: Long
    )

    private fun lockInventory(id: Long): LockedInv {
        val r = dsl.select(
            INV_ID, INV_WH_ID, INV_SCOPE_TYPE, INV_SCOPE_LOC_ID, INV_SCOPE_NOM_ID,
            INV_STATUS, INV_PAUSED_FROM_STATUS, INV_VERSION
        )
            .from(INVENTORIES)
            .where(INV_ID.eq(id))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Инвентаризация #$id не найдена")
        return LockedInv(
            id = r.get(INV_ID)!!,
            warehouseId = r.get(INV_WH_ID)!!,
            scopeType = r.get(INV_SCOPE_TYPE)!!,
            scopeLocationId = r.get(INV_SCOPE_LOC_ID),
            scopeNomenclatureId = r.get(INV_SCOPE_NOM_ID),
            status = r.get(INV_STATUS)!!,
            pausedFromStatus = r.get(INV_PAUSED_FROM_STATUS),
            version = r.get(INV_VERSION)!!
        )
    }

    private fun checkVersion(actual: Long, expected: Long) {
        if (actual != expected) {
            throw ConflictException("Инвентаризация изменена", code = "VERSION_CONFLICT", details = mapOf("version" to actual.toString()))
        }
    }

    private fun loadInventoryDto(id: Long): InventoryDto {
        val r = dsl.selectFrom(INVENTORIES).where(INV_ID.eq(id)).fetchOne()
            ?: throw NotFoundException("Инвентаризация #$id не найдена")

        val counts = dsl.selectFrom(COUNTS).where(CNT_INV_ID.eq(id)).orderBy(CNT_ID.asc()).fetch().map { c ->
            InventoryCountDto(
                id = c.get(CNT_ID).toString(),
                snapshotId = c.get(CNT_SNAP_ID).toString(),
                countedQuantity = support.fmtQty(c.get(CNT_QTY)),
                recount = c.get(CNT_RECOUNT)!!,
                note = c.get(CNT_NOTE),
                countedBy = c.get(CNT_BY).toString(),
                createdAt = support.fmtTs(c.get(CNT_CREATED_AT))
            )
        }
        val lastCountBySnap = counts.associate { it.snapshotId to it.countedQuantity }

        val snapshot = dsl.select(
            SNAP_ID, SNAP_LOC_ID, LOC_CODE, SNAP_NOM_ID, NOM_CODE, NOM_NAME, SNAP_LOT_ID, SNAP_SERIAL_ID, SNAP_BOOK_QTY
        )
            .from(SNAPSHOT)
            .join(LOCATIONS).on(LOC_ID.eq(SNAP_LOC_ID))
            .join(NOMENCLATURE).on(NOM_ID.eq(SNAP_NOM_ID))
            .where(SNAP_INV_ID.eq(id))
            .orderBy(SNAP_ID.asc())
            .fetch()
            .map { s ->
                val sid = s.get(SNAP_ID).toString()
                InventorySnapshotDto(
                    id = sid,
                    locationId = s.get(SNAP_LOC_ID).toString(),
                    locationCode = s.get(LOC_CODE),
                    nomenclatureId = s.get(SNAP_NOM_ID).toString(),
                    nomenclatureCode = s.get(NOM_CODE),
                    nomenclatureName = s.get(NOM_NAME),
                    lotId = s.get(SNAP_LOT_ID)?.toString(),
                    serialId = s.get(SNAP_SERIAL_ID)?.toString(),
                    bookQuantity = support.fmtQty(s.get(SNAP_BOOK_QTY)),
                    lastCountedQuantity = lastCountBySnap[sid]
                )
            }

        val discrepancies = dsl.selectFrom(DISCREPANCIES).where(DISC_INV_ID.eq(id)).orderBy(DISC_ID.asc()).fetch().map { d ->
            InventoryDiscrepancyDto(
                id = d.get(DISC_ID).toString(),
                snapshotId = d.get(DISC_SNAP_ID).toString(),
                locationId = d.get(DISC_LOC_ID).toString(),
                nomenclatureId = d.get(DISC_NOM_ID).toString(),
                lotId = d.get(DISC_LOT_ID)?.toString(),
                serialId = d.get(DISC_SERIAL_ID)?.toString(),
                bookQuantity = support.fmtQty(d.get(DISC_BOOK_QTY)),
                countedQuantity = support.fmtQty(d.get(DISC_COUNTED_QTY)),
                discrepancy = support.fmtQty(d.get(DISC_DIFF)),
                kind = d.get(DISC_KIND),
                note = d.get(DISC_NOTE)
            )
        }

        return InventoryDto(
            id = r.get(INV_ID).toString(),
            number = r.get(INV_NUMBER)!!,
            warehouseId = r.get(INV_WH_ID).toString(),
            scopeType = r.get(INV_SCOPE_TYPE)!!,
            scopeLocationId = r.get(INV_SCOPE_LOC_ID)?.toString(),
            scopeNomenclatureId = r.get(INV_SCOPE_NOM_ID)?.toString(),
            status = r.get(INV_STATUS)!!,
            note = r.get(INV_NOTE),
            bookedAt = support.fmtTsOrNull(r.get(INV_BOOKED_AT)),
            bookedBy = r.get(INV_BOOKED_BY)?.toString(),
            countedAt = support.fmtTsOrNull(r.get(INV_COUNTED_AT)),
            countedBy = r.get(INV_COUNTED_BY)?.toString(),
            approvedAt = support.fmtTsOrNull(r.get(INV_APPROVED_AT)),
            approvedBy = r.get(INV_APPROVED_BY)?.toString(),
            postedAt = support.fmtTsOrNull(r.get(INV_POSTED_AT)),
            postedBy = r.get(INV_POSTED_BY)?.toString(),
            pausedAt = support.fmtTsOrNull(r.get(INV_PAUSED_AT)),
            pausedBy = r.get(INV_PAUSED_BY)?.toString(),
            pausedFromStatus = r.get(INV_PAUSED_FROM_STATUS),
            cancelledAt = support.fmtTsOrNull(r.get(INV_CANCELLED_AT)),
            cancelledBy = r.get(INV_CANCELLED_BY)?.toString(),
            cancelReason = r.get(INV_CANCEL_REASON),
            createdAt = support.fmtTs(r.get(INV_CREATED_AT)),
            createdBy = r.get(INV_CREATED_BY).toString(),
            version = r.get(INV_VERSION)!!,
            snapshot = snapshot,
            counts = counts,
            discrepancies = discrepancies
        )
    }

    companion object {
        private val INVENTORIES = DSL.table(DSL.name("wms", "inventory_orders"))
        private val INV_ID = DSL.field(DSL.name("wms", "inventory_orders", "id"), Long::class.javaObjectType)
        private val INV_NUMBER = DSL.field(DSL.name("wms", "inventory_orders", "number"), String::class.java)
        private val INV_WH_ID = DSL.field(DSL.name("wms", "inventory_orders", "warehouse_id"), Long::class.javaObjectType)
        private val INV_SCOPE_TYPE = DSL.field(DSL.name("wms", "inventory_orders", "scope_type"), String::class.java)
        private val INV_SCOPE_LOC_ID = DSL.field(DSL.name("wms", "inventory_orders", "scope_location_id"), Long::class.javaObjectType)
        private val INV_SCOPE_NOM_ID = DSL.field(DSL.name("wms", "inventory_orders", "scope_nomenclature_id"), Long::class.javaObjectType)
        private val INV_STATUS = DSL.field(DSL.name("wms", "inventory_orders", "status"), String::class.java)
        private val INV_NOTE = DSL.field(DSL.name("wms", "inventory_orders", "note"), String::class.java)
        private val INV_BOOKED_AT = DSL.field(DSL.name("wms", "inventory_orders", "booked_at"), OffsetDateTime::class.java)
        private val INV_BOOKED_BY = DSL.field(DSL.name("wms", "inventory_orders", "booked_by"), Long::class.javaObjectType)
        private val INV_COUNTED_AT = DSL.field(DSL.name("wms", "inventory_orders", "counted_at"), OffsetDateTime::class.java)
        private val INV_COUNTED_BY = DSL.field(DSL.name("wms", "inventory_orders", "counted_by"), Long::class.javaObjectType)
        private val INV_APPROVED_AT = DSL.field(DSL.name("wms", "inventory_orders", "approved_at"), OffsetDateTime::class.java)
        private val INV_APPROVED_BY = DSL.field(DSL.name("wms", "inventory_orders", "approved_by"), Long::class.javaObjectType)
        private val INV_POSTED_AT = DSL.field(DSL.name("wms", "inventory_orders", "posted_at"), OffsetDateTime::class.java)
        private val INV_POSTED_BY = DSL.field(DSL.name("wms", "inventory_orders", "posted_by"), Long::class.javaObjectType)
        private val INV_PAUSED_AT = DSL.field(DSL.name("wms", "inventory_orders", "paused_at"), OffsetDateTime::class.java)
        private val INV_PAUSED_BY = DSL.field(DSL.name("wms", "inventory_orders", "paused_by"), Long::class.javaObjectType)
        private val INV_PAUSED_FROM_STATUS = DSL.field(DSL.name("wms", "inventory_orders", "paused_from_status"), String::class.java)
        private val INV_CANCELLED_AT = DSL.field(DSL.name("wms", "inventory_orders", "cancelled_at"), OffsetDateTime::class.java)
        private val INV_CANCELLED_BY = DSL.field(DSL.name("wms", "inventory_orders", "cancelled_by"), Long::class.javaObjectType)
        private val INV_CANCEL_REASON = DSL.field(DSL.name("wms", "inventory_orders", "cancel_reason"), String::class.java)
        private val INV_CREATED_AT = DSL.field(DSL.name("wms", "inventory_orders", "created_at"), OffsetDateTime::class.java)
        private val INV_CREATED_BY = DSL.field(DSL.name("wms", "inventory_orders", "created_by"), Long::class.javaObjectType)
        private val INV_VERSION = DSL.field(DSL.name("wms", "inventory_orders", "version"), Long::class.javaObjectType)

        private val SNAPSHOT = DSL.table(DSL.name("wms", "inventory_snapshot"))
        private val SNAP_ID = DSL.field(DSL.name("wms", "inventory_snapshot", "id"), Long::class.javaObjectType)
        private val SNAP_INV_ID = DSL.field(DSL.name("wms", "inventory_snapshot", "inventory_id"), Long::class.javaObjectType)
        private val SNAP_LOC_ID = DSL.field(DSL.name("wms", "inventory_snapshot", "location_id"), Long::class.javaObjectType)
        private val SNAP_NOM_ID = DSL.field(DSL.name("wms", "inventory_snapshot", "nomenclature_id"), Long::class.javaObjectType)
        private val SNAP_LOT_ID = DSL.field(DSL.name("wms", "inventory_snapshot", "lot_id"), Long::class.javaObjectType)
        private val SNAP_SERIAL_ID = DSL.field(DSL.name("wms", "inventory_snapshot", "serial_id"), Long::class.javaObjectType)
        private val SNAP_BOOK_QTY = DSL.field(DSL.name("wms", "inventory_snapshot", "book_quantity"), BigDecimal::class.java)

        private val COUNTS = DSL.table(DSL.name("wms", "inventory_counts"))
        private val CNT_ID = DSL.field(DSL.name("wms", "inventory_counts", "id"), Long::class.javaObjectType)
        private val CNT_INV_ID = DSL.field(DSL.name("wms", "inventory_counts", "inventory_id"), Long::class.javaObjectType)
        private val CNT_SNAP_ID = DSL.field(DSL.name("wms", "inventory_counts", "snapshot_id"), Long::class.javaObjectType)
        private val CNT_QTY = DSL.field(DSL.name("wms", "inventory_counts", "counted_quantity"), BigDecimal::class.java)
        private val CNT_RECOUNT = DSL.field(DSL.name("wms", "inventory_counts", "recount"), Boolean::class.javaObjectType)
        private val CNT_NOTE = DSL.field(DSL.name("wms", "inventory_counts", "note"), String::class.java)
        private val CNT_BY = DSL.field(DSL.name("wms", "inventory_counts", "counted_by"), Long::class.javaObjectType)
        private val CNT_CREATED_AT = DSL.field(DSL.name("wms", "inventory_counts", "created_at"), OffsetDateTime::class.java)

        private val DISCREPANCIES = DSL.table(DSL.name("wms", "inventory_discrepancies"))
        private val DISC_ID = DSL.field(DSL.name("wms", "inventory_discrepancies", "id"), Long::class.javaObjectType)
        private val DISC_INV_ID = DSL.field(DSL.name("wms", "inventory_discrepancies", "inventory_id"), Long::class.javaObjectType)
        private val DISC_SNAP_ID = DSL.field(DSL.name("wms", "inventory_discrepancies", "snapshot_id"), Long::class.javaObjectType)
        private val DISC_LOC_ID = DSL.field(DSL.name("wms", "inventory_discrepancies", "location_id"), Long::class.javaObjectType)
        private val DISC_NOM_ID = DSL.field(DSL.name("wms", "inventory_discrepancies", "nomenclature_id"), Long::class.javaObjectType)
        private val DISC_LOT_ID = DSL.field(DSL.name("wms", "inventory_discrepancies", "lot_id"), Long::class.javaObjectType)
        private val DISC_SERIAL_ID = DSL.field(DSL.name("wms", "inventory_discrepancies", "serial_id"), Long::class.javaObjectType)
        private val DISC_BOOK_QTY = DSL.field(DSL.name("wms", "inventory_discrepancies", "book_quantity"), BigDecimal::class.java)
        private val DISC_COUNTED_QTY = DSL.field(DSL.name("wms", "inventory_discrepancies", "counted_quantity"), BigDecimal::class.java)
        private val DISC_DIFF = DSL.field(DSL.name("wms", "inventory_discrepancies", "discrepancy"), BigDecimal::class.java)
        private val DISC_KIND = DSL.field(DSL.name("wms", "inventory_discrepancies", "kind"), String::class.java)
        private val DISC_NOTE = DSL.field(DSL.name("wms", "inventory_discrepancies", "note"), String::class.java)

        private val POSITION = DSL.table(DSL.name("wms", "position"))
        private val POS_ID = DSL.field(DSL.name("wms", "position", "id"), Long::class.javaObjectType)
        private val POS_LOC_ID = DSL.field(DSL.name("wms", "position", "location_id"), Long::class.javaObjectType)
        private val POS_NOM_ID = DSL.field(DSL.name("wms", "position", "nomenclature_id"), Long::class.javaObjectType)
        private val POS_LOT_ID = DSL.field(DSL.name("wms", "position", "lot_id"), Long::class.javaObjectType)
        private val POS_SERIAL_ID = DSL.field(DSL.name("wms", "position", "serial_id"), Long::class.javaObjectType)

        private val BALANCE = DSL.table(DSL.name("wms", "balance"))
        private val BAL_POSITION_ID = DSL.field(DSL.name("wms", "balance", "position_id"), Long::class.javaObjectType)
        private val BAL_PHYSICAL_QTY = DSL.field(DSL.name("wms", "balance", "physical_qty"), BigDecimal::class.java)

        private val LOCATIONS = DSL.table(DSL.name("wms", "storage_locations"))
        private val LOC_ID = DSL.field(DSL.name("wms", "storage_locations", "id"), Long::class.javaObjectType)
        private val LOC_WH_ID = DSL.field(DSL.name("wms", "storage_locations", "warehouse_id"), Long::class.javaObjectType)
        private val LOC_CODE = DSL.field(DSL.name("wms", "storage_locations", "code"), String::class.java)

        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("catalog", "nomenclature", "code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("catalog", "nomenclature", "name"), String::class.java)
    }
}
