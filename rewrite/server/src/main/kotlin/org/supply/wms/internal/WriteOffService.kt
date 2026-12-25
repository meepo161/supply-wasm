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
class WriteOffService(
    private val dsl: DSLContext,
    private val ledger: WmsLedgerService,
    private val warehouseService: WarehouseService,
    private val support: WmsSupport
) {
    @Transactional(readOnly = true)
    fun listWriteOffs(
        warehouseId: Long?,
        status: String?,
        limit: Int?,
        cursor: String?
    ): PageResponse<WriteOffDto> {
        val pageSize = support.normalizeLimit(limit)
        val scope = "wo|wh=${warehouseId ?: ""}|st=${status ?: ""}"
        val lastId = support.decodeCursor(cursor, scope)

        var condition: org.jooq.Condition = DSL.trueCondition()
        if (warehouseId != null) condition = condition.and(WO_WH_ID.eq(warehouseId))
        if (!status.isNullOrBlank()) condition = condition.and(WO_STATUS.eq(status.trim().uppercase()))
        if (lastId != null) condition = condition.and(WO_ID.lt(lastId))

        val rows = dsl.selectFrom(WRITE_OFFS)
            .where(condition)
            .orderBy(WO_ID.desc())
            .limit(pageSize + 1)
            .fetch()

        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.subList(0, pageSize) else rows
        val items = pageRows.map { loadWriteOffDto(it.get(WO_ID)!!) }
        val nextCursor = if (hasMore && items.isNotEmpty()) support.encodeCursor(items.last().id.toLong(), scope) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    @Transactional(readOnly = true)
    fun getWriteOff(id: Long): WriteOffDto = loadWriteOffDto(id)

    @Transactional
    fun createWriteOff(request: CreateWriteOffRequest, actorId: Long, idempotencyKey: String?): WriteOffDto =
        support.executeIdempotent(
            actorId = actorId,
            operation = "WMS_WRITE_OFF_CREATE",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/write-offs",
            requestBody = request,
            statusCode = 201,
            resultType = WriteOffDto::class.java
        ) {
            val whId = support.parseId(request.warehouseId, "warehouseId")
            warehouseService.ensureWarehouseExists(whId)
            val reasonType = request.reasonType.trim().uppercase()
            val reasonNote = request.reasonNote.trim()

            if (reasonType !in VALID_REASON_TYPES) {
                throw ValidationException("Недопустимая причина списания '$reasonType'")
            }
            if (reasonNote.isEmpty()) {
                throw ValidationException("Обоснование списания обязательно")
            }
            if (reasonType == "OTHER" && reasonNote.length < 10) {
                throw ValidationException("Для причины OTHER требуется описание не менее 10 символов")
            }
            if (request.lines.isEmpty()) {
                throw ValidationException("Акт списания должен содержать хотя бы одну строку")
            }

            var totalQty = BigDecimal.ZERO
            val parsedLines = request.lines.mapIndexed { idx, l ->
                val qty = support.parseDecimal(l.quantity, "lines[$idx].quantity")
                totalQty = totalQty.add(qty)
                Triple(
                    support.parseId(l.nomenclatureId, "lines[$idx].nomenclatureId"),
                    support.parseId(l.locationId, "lines[$idx].locationId"),
                    Triple(
                        support.parseOptionalId(l.lotId, "lines[$idx].lotId"),
                        support.parseOptionalId(l.serialId, "lines[$idx].serialId"),
                        qty to l.note?.trim()?.takeIf { it.isNotEmpty() }
                    )
                )
            }

            val limit = getLimit(whId)
            val limitQty = BigDecimal(limit.limitQuantity)
            val overLimit = limitQty > BigDecimal.ZERO && totalQty > limitQty

            val woId = dsl.insertInto(WRITE_OFFS)
                .set(WO_NUMBER, support.nextDocNumber("WOF"))
                .set(WO_WH_ID, whId)
                .set(WO_REASON_TYPE, reasonType)
                .set(WO_REASON_NOTE, reasonNote)
                .set(WO_NOTE, request.note?.trim()?.takeIf { it.isNotEmpty() })
                .set(WO_STATUS, "DRAFT")
                .set(WO_TOTAL_QTY, totalQty)
                .set(WO_OVER_LIMIT, overLimit)
                .set(WO_LIMIT_QTY, if (overLimit) limitQty else null)
                .set(WO_CREATED_AT, support.nowUtc())
                .set(WO_CREATED_BY, actorId)
                .returningResult(WO_ID)
                .fetchOne()!!
                .value1()!!

            parsedLines.forEachIndexed { idx, (nomId, locId, rest) ->
                val (lotId, serialId, qtyNote) = rest
                dsl.insertInto(WRITE_OFF_LINES)
                    .set(WOL_WRITE_OFF_ID, woId)
                    .set(WOL_LINE_NO, idx + 1)
                    .set(WOL_NOM_ID, nomId)
                    .set(WOL_LOC_ID, locId)
                    .set(WOL_LOT_ID, lotId)
                    .set(WOL_SERIAL_ID, serialId)
                    .set(WOL_QTY, qtyNote.first)
                    .set(WOL_NOTE, qtyNote.second)
                    .execute()
            }

            support.audit(actorId, "WMS_WRITE_OFF_CREATED", "write_off", woId, mapOf("overLimit" to overLimit))
            loadWriteOffDto(woId)
        }

    @Transactional
    fun postWriteOff(id: Long, request: WriteOffActionRequest, actorId: Long, idempotencyKey: String?): WriteOffDto =
        support.executeIdempotentWithCommandRow(
            actorId = actorId,
            operation = "WMS_WRITE_OFF_POST",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/write-offs/$id/post",
            requestBody = request,
            statusCode = 200,
            resultType = WriteOffDto::class.java
        ) { commandId ->
            val row = dsl.select(WO_ID, WO_STATUS, WO_OVER_LIMIT, WO_VERSION)
                .from(WRITE_OFFS)
                .where(WO_ID.eq(id))
                .forUpdate()
                .fetchOne()
                ?: throw NotFoundException("Акт списания #$id не найден")

            val status = row.get(WO_STATUS)!!
            val overLimit = row.get(WO_OVER_LIMIT)!!
            val version = row.get(WO_VERSION)!!
            if (version != request.version) {
                throw ConflictException("Акт списания изменён", code = "VERSION_CONFLICT", details = mapOf("version" to version.toString()))
            }
            if (status == "POSTED") {
                throw ConflictException("Акт списания #$id уже проведён", code = "ALREADY_POSTED")
            }
            if (status == "CANCELLED") {
                throw ConflictException("Нельзя провести отменённый акт списания", code = "INVALID_STATUS")
            }
            if (status == "DRAFT" && overLimit) {
                throw ConflictException("Превышен лимит списания: требуется согласование (APPROVED)", code = "APPROVAL_REQUIRED")
            }
            if (status == "PENDING_APPROVAL") {
                throw ConflictException("Акт списания ожидает согласования", code = "APPROVAL_REQUIRED")
            }

            val lines = dsl.select(WOL_NOM_ID, WOL_LOC_ID, WOL_LOT_ID, WOL_SERIAL_ID, WOL_QTY)
                .from(WRITE_OFF_LINES)
                .where(WOL_WRITE_OFF_ID.eq(id))
                .orderBy(WOL_LINE_NO.asc())
                .fetch()

            if (lines.isEmpty()) {
                throw ValidationException("Нет строк для списания")
            }

            lines.forEachIndexed { idx, l ->
                val posId = ledger.getOrCreatePosition(
                    l.get(WOL_LOC_ID)!!,
                    l.get(WOL_NOM_ID)!!,
                    l.get(WOL_LOT_ID),
                    l.get(WOL_SERIAL_ID)
                )
                ledger.postSingleLeg(
                    commandId = commandId,
                    ordinal = idx,
                    movementType = "WRITE_OFF",
                    documentType = "WRITE_OFF",
                    documentId = id,
                    positionId = posId,
                    delta = l.get(WOL_QTY)!!.negate(),
                    actorId = actorId,
                    note = request.note ?: "Списание со склада"
                )
            }

            dsl.update(WRITE_OFFS)
                .set(WO_STATUS, "POSTED")
                .set(WO_POSTED_AT, support.nowUtc())
                .set(WO_POSTED_BY, actorId)
                .set(WO_VERSION, version + 1L)
                .where(WO_ID.eq(id))
                .execute()

            support.audit(actorId, "WMS_WRITE_OFF_POSTED", "write_off", id)
            loadWriteOffDto(id)
        }

    @Transactional
    fun cancelWriteOff(id: Long, request: CancelWriteOffRequest, actorId: Long): WriteOffDto {
        val reason = request.reason.trim()
        if (reason.isEmpty()) throw ValidationException("Укажите причину отмены")

        val row = dsl.select(WO_STATUS, WO_VERSION)
            .from(WRITE_OFFS)
            .where(WO_ID.eq(id))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Акт списания #$id не найден")

        val status = row.get(WO_STATUS)!!
        val version = row.get(WO_VERSION)!!
        if (status == "POSTED" || status == "CANCELLED") {
            throw ConflictException("Нельзя отменить акт списания в статусе $status", code = "INVALID_STATUS")
        }
        if (version != request.version) {
            throw ConflictException("Акт списания изменён", code = "VERSION_CONFLICT", details = mapOf("version" to version.toString()))
        }

        dsl.update(WRITE_OFFS)
            .set(WO_STATUS, "CANCELLED")
            .set(WO_CANCELLED_AT, support.nowUtc())
            .set(WO_CANCELLED_BY, actorId)
            .set(WO_CANCEL_REASON, reason)
            .set(WO_VERSION, version + 1L)
            .where(WO_ID.eq(id))
            .execute()

        support.audit(actorId, "WMS_WRITE_OFF_CANCELLED", "write_off", id)
        return loadWriteOffDto(id)
    }

    @Transactional(readOnly = true)
    fun getLimit(warehouseId: Long): WriteOffLimitDto {
        warehouseService.ensureWarehouseExists(warehouseId)
        val row = dsl.select(LIM_QTY, LIM_UPDATED_AT, LIM_UPDATED_BY)
            .from(LIMITS)
            .where(LIM_WH_ID.eq(warehouseId))
            .fetchOne()
        if (row != null) {
            return WriteOffLimitDto(
                warehouseId = warehouseId.toString(),
                limitQuantity = support.fmtQty(row.get(LIM_QTY)),
                isDefault = false,
                updatedAt = support.fmtTsOrNull(row.get(LIM_UPDATED_AT)),
                updatedBy = row.get(LIM_UPDATED_BY)?.toString()
            )
        }
        val defaultVal = dsl.select(SET_VALUE)
            .from(SETTINGS)
            .where(SET_KEY.eq("write_off_default_limit"))
            .fetchOne()
            ?.get(SET_VALUE)
            ?: "0"
        return WriteOffLimitDto(
            warehouseId = warehouseId.toString(),
            limitQuantity = defaultVal,
            isDefault = true,
            updatedAt = null,
            updatedBy = null
        )
    }

    @Transactional
    fun setLimit(warehouseId: Long, request: SetWriteOffLimitRequest, actorId: Long): WriteOffLimitDto {
        warehouseService.ensureWarehouseExists(warehouseId)
        val qty = support.parseDecimal(request.limitQuantity, "limitQuantity", allowZero = true)
        val now = support.nowUtc()
        dsl.insertInto(LIMITS)
            .set(LIM_WH_ID, warehouseId)
            .set(LIM_QTY, qty)
            .set(LIM_UPDATED_AT, now)
            .set(LIM_UPDATED_BY, actorId)
            .onConflict(LIM_WH_ID)
            .doUpdate()
            .set(LIM_QTY, qty)
            .set(LIM_UPDATED_AT, now)
            .set(LIM_UPDATED_BY, actorId)
            .execute()
        support.audit(actorId, "WMS_WRITE_OFF_LIMIT_SET", "write_off_limit", warehouseId, mapOf("limit" to support.fmtQty(qty)))
        return getLimit(warehouseId)
    }

    private fun loadWriteOffDto(id: Long): WriteOffDto {
        val r = dsl.selectFrom(WRITE_OFFS).where(WO_ID.eq(id)).fetchOne()
            ?: throw NotFoundException("Акт списания #$id не найден")
        val lines = dsl.select(
            WOL_ID, WOL_LINE_NO, WOL_NOM_ID, NOM_CODE, NOM_NAME,
            WOL_LOC_ID, WOL_LOT_ID, WOL_SERIAL_ID, WOL_QTY, WOL_NOTE
        )
            .from(WRITE_OFF_LINES)
            .join(NOMENCLATURE).on(NOM_ID.eq(WOL_NOM_ID))
            .where(WOL_WRITE_OFF_ID.eq(id))
            .orderBy(WOL_LINE_NO.asc())
            .fetch()
            .map {
                WriteOffLineDto(
                    id = it.get(WOL_ID).toString(),
                    lineNo = it.get(WOL_LINE_NO)!!,
                    nomenclatureId = it.get(WOL_NOM_ID).toString(),
                    nomenclatureCode = it.get(NOM_CODE),
                    nomenclatureName = it.get(NOM_NAME),
                    locationId = it.get(WOL_LOC_ID).toString(),
                    lotId = it.get(WOL_LOT_ID)?.toString(),
                    serialId = it.get(WOL_SERIAL_ID)?.toString(),
                    quantity = support.fmtQty(it.get(WOL_QTY)),
                    note = it.get(WOL_NOTE)
                )
            }

        return WriteOffDto(
            id = r.get(WO_ID).toString(),
            number = r.get(WO_NUMBER)!!,
            warehouseId = r.get(WO_WH_ID).toString(),
            reasonType = r.get(WO_REASON_TYPE)!!,
            reasonNote = r.get(WO_REASON_NOTE)!!,
            note = r.get(WO_NOTE),
            status = r.get(WO_STATUS)!!,
            totalQuantity = support.fmtQty(r.get(WO_TOTAL_QTY)),
            overLimit = r.get(WO_OVER_LIMIT)!!,
            limitQuantity = r.get(WO_LIMIT_QTY)?.let { support.fmtQty(it) },
            approvedAt = support.fmtTsOrNull(r.get(WO_APPROVED_AT)),
            approvedBy = r.get(WO_APPROVED_BY)?.toString(),
            postedAt = support.fmtTsOrNull(r.get(WO_POSTED_AT)),
            postedBy = r.get(WO_POSTED_BY)?.toString(),
            cancelledAt = support.fmtTsOrNull(r.get(WO_CANCELLED_AT)),
            cancelledBy = r.get(WO_CANCELLED_BY)?.toString(),
            cancelReason = r.get(WO_CANCEL_REASON),
            createdAt = support.fmtTs(r.get(WO_CREATED_AT)),
            createdBy = r.get(WO_CREATED_BY).toString(),
            version = r.get(WO_VERSION)!!,
            lines = lines
        )
    }

    companion object {
        private val VALID_REASON_TYPES = setOf(
            "DAMAGE", "DEFECT", "EXPIRY", "LOSS", "NATURAL_WASTAGE", "TECHNOLOGICAL", "OTHER"
        )

        private val WRITE_OFFS = DSL.table(DSL.name("wms", "write_off_orders"))
        private val WO_ID = DSL.field(DSL.name("wms", "write_off_orders", "id"), Long::class.javaObjectType)
        private val WO_NUMBER = DSL.field(DSL.name("wms", "write_off_orders", "number"), String::class.java)
        private val WO_WH_ID = DSL.field(DSL.name("wms", "write_off_orders", "warehouse_id"), Long::class.javaObjectType)
        private val WO_REASON_TYPE = DSL.field(DSL.name("wms", "write_off_orders", "reason_type"), String::class.java)
        private val WO_REASON_NOTE = DSL.field(DSL.name("wms", "write_off_orders", "reason_note"), String::class.java)
        private val WO_NOTE = DSL.field(DSL.name("wms", "write_off_orders", "note"), String::class.java)
        private val WO_STATUS = DSL.field(DSL.name("wms", "write_off_orders", "status"), String::class.java)
        private val WO_TOTAL_QTY = DSL.field(DSL.name("wms", "write_off_orders", "total_quantity"), BigDecimal::class.java)
        private val WO_OVER_LIMIT = DSL.field(DSL.name("wms", "write_off_orders", "over_limit"), Boolean::class.javaObjectType)
        private val WO_LIMIT_QTY = DSL.field(DSL.name("wms", "write_off_orders", "limit_quantity"), BigDecimal::class.java)
        private val WO_APPROVED_AT = DSL.field(DSL.name("wms", "write_off_orders", "approved_at"), OffsetDateTime::class.java)
        private val WO_APPROVED_BY = DSL.field(DSL.name("wms", "write_off_orders", "approved_by"), Long::class.javaObjectType)
        private val WO_POSTED_AT = DSL.field(DSL.name("wms", "write_off_orders", "posted_at"), OffsetDateTime::class.java)
        private val WO_POSTED_BY = DSL.field(DSL.name("wms", "write_off_orders", "posted_by"), Long::class.javaObjectType)
        private val WO_CANCELLED_AT = DSL.field(DSL.name("wms", "write_off_orders", "cancelled_at"), OffsetDateTime::class.java)
        private val WO_CANCELLED_BY = DSL.field(DSL.name("wms", "write_off_orders", "cancelled_by"), Long::class.javaObjectType)
        private val WO_CANCEL_REASON = DSL.field(DSL.name("wms", "write_off_orders", "cancel_reason"), String::class.java)
        private val WO_CREATED_AT = DSL.field(DSL.name("wms", "write_off_orders", "created_at"), OffsetDateTime::class.java)
        private val WO_CREATED_BY = DSL.field(DSL.name("wms", "write_off_orders", "created_by"), Long::class.javaObjectType)
        private val WO_VERSION = DSL.field(DSL.name("wms", "write_off_orders", "version"), Long::class.javaObjectType)

        private val WRITE_OFF_LINES = DSL.table(DSL.name("wms", "write_off_lines"))
        private val WOL_ID = DSL.field(DSL.name("wms", "write_off_lines", "id"), Long::class.javaObjectType)
        private val WOL_WRITE_OFF_ID = DSL.field(DSL.name("wms", "write_off_lines", "write_off_id"), Long::class.javaObjectType)
        private val WOL_LINE_NO = DSL.field(DSL.name("wms", "write_off_lines", "line_no"), Int::class.javaObjectType)
        private val WOL_NOM_ID = DSL.field(DSL.name("wms", "write_off_lines", "nomenclature_id"), Long::class.javaObjectType)
        private val WOL_LOC_ID = DSL.field(DSL.name("wms", "write_off_lines", "location_id"), Long::class.javaObjectType)
        private val WOL_LOT_ID = DSL.field(DSL.name("wms", "write_off_lines", "lot_id"), Long::class.javaObjectType)
        private val WOL_SERIAL_ID = DSL.field(DSL.name("wms", "write_off_lines", "serial_id"), Long::class.javaObjectType)
        private val WOL_QTY = DSL.field(DSL.name("wms", "write_off_lines", "quantity"), BigDecimal::class.java)
        private val WOL_NOTE = DSL.field(DSL.name("wms", "write_off_lines", "note"), String::class.java)

        private val LIMITS = DSL.table(DSL.name("wms", "wms_write_off_limits"))
        private val LIM_WH_ID = DSL.field(DSL.name("wms", "wms_write_off_limits", "warehouse_id"), Long::class.javaObjectType)
        private val LIM_QTY = DSL.field(DSL.name("wms", "wms_write_off_limits", "limit_quantity"), BigDecimal::class.java)
        private val LIM_UPDATED_AT = DSL.field(DSL.name("wms", "wms_write_off_limits", "updated_at"), OffsetDateTime::class.java)
        private val LIM_UPDATED_BY = DSL.field(DSL.name("wms", "wms_write_off_limits", "updated_by"), Long::class.javaObjectType)

        private val SETTINGS = DSL.table(DSL.name("wms", "wms_settings"))
        private val SET_KEY = DSL.field(DSL.name("wms", "wms_settings", "key"), String::class.java)
        private val SET_VALUE = DSL.field(DSL.name("wms", "wms_settings", "value"), String::class.java)

        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("catalog", "nomenclature", "code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("catalog", "nomenclature", "name"), String::class.java)
    }
}
