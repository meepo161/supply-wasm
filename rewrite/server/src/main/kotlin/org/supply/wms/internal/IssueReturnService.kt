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
class IssueReturnService(
    private val dsl: DSLContext,
    private val ledger: WmsLedgerService,
    private val reservationService: ReservationService,
    private val warehouseService: WarehouseService,
    private val support: WmsSupport
) {
    // ========================================================================
    // Issue orders (F368–F375)
    // ========================================================================

    @Transactional(readOnly = true)
    fun listIssues(warehouseId: Long?, status: String?, limit: Int?, cursor: String?): PageResponse<IssueOrderDto> {
        val pageSize = support.normalizeLimit(limit)
        val scope = "issues|wh=${warehouseId ?: ""}|st=${status ?: ""}"
        val lastId = support.decodeCursor(cursor, scope)

        var condition: org.jooq.Condition = DSL.trueCondition()
        if (warehouseId != null) condition = condition.and(IO_WH_ID.eq(warehouseId))
        if (!status.isNullOrBlank()) condition = condition.and(IO_STATUS.eq(status.trim().uppercase()))
        if (lastId != null) condition = condition.and(IO_ID.lt(lastId))

        val rows = dsl.selectFrom(ISSUE_ORDERS).where(condition).orderBy(IO_ID.desc()).limit(pageSize + 1).fetch()
        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.subList(0, pageSize) else rows
        val items = pageRows.map { loadIssueDto(it.get(IO_ID)!!) }
        val nextCursor = if (hasMore && items.isNotEmpty()) support.encodeCursor(items.last().id.toLong(), scope) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    @Transactional(readOnly = true)
    fun getIssue(id: Long): IssueOrderDto = loadIssueDto(id)

    @Transactional
    fun createIssue(request: CreateIssueOrderRequest, actorId: Long, idempotencyKey: String?): IssueOrderDto =
        support.executeIdempotent(
            actorId = actorId,
            operation = "WMS_ISSUE_CREATE",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/issues",
            requestBody = request,
            statusCode = 201,
            resultType = IssueOrderDto::class.java
        ) {
            val whId = support.parseId(request.warehouseId, "warehouseId")
            val recipientId = support.parseId(request.recipientId, "recipientId")
            val projectId = support.parseOptionalId(request.projectId, "projectId")
            val taskId = support.parseOptionalId(request.taskId, "taskId")
            val reasonType = request.reasonType.trim().uppercase()

            warehouseService.ensureWarehouseExists(whId)
            validateReason(reasonType, projectId, taskId)
            if (request.lines.isEmpty()) throw ValidationException("Требование на выдачу должно содержать строки")

            val issueId = dsl.insertInto(ISSUE_ORDERS)
                .set(IO_NUMBER, support.nextDocNumber("ISS"))
                .set(IO_WH_ID, whId)
                .set(IO_REASON_TYPE, reasonType)
                .set(IO_PROJECT_ID, projectId)
                .set(IO_TASK_ID, taskId)
                .set(IO_REASON_NOTE, request.reasonNote?.trim()?.takeIf { it.isNotEmpty() })
                .set(IO_RECIPIENT_ID, recipientId)
                .set(IO_STATUS, "DRAFT")
                .set(IO_NOTE, request.note?.trim()?.takeIf { it.isNotEmpty() })
                .set(IO_CREATED_AT, support.nowUtc())
                .set(IO_CREATED_BY, actorId)
                .returningResult(IO_ID)
                .fetchOne()!!
                .value1()!!

            request.lines.forEachIndexed { idx, l ->
                val nomId = support.parseId(l.nomenclatureId, "lines[$idx].nomenclatureId")
                val qty = support.parseDecimal(l.requestedQuantity, "lines[$idx].requestedQuantity")
                val resId = support.parseOptionalId(l.reservationId, "lines[$idx].reservationId")
                dsl.insertInto(ISSUE_LINES)
                    .set(IL_ORDER_ID, issueId)
                    .set(IL_LINE_NO, idx + 1)
                    .set(IL_NOM_ID, nomId)
                    .set(IL_REQUESTED_QTY, qty)
                    .set(IL_RESERVATION_ID, resId)
                    .set(IL_ISSUED_QTY, BigDecimal.ZERO)
                    .set(IL_NOTE, l.note?.trim()?.takeIf { it.isNotEmpty() })
                    .execute()
            }

            support.audit(actorId, "WMS_ISSUE_CREATED", "issue_order", issueId)
            loadIssueDto(issueId)
        }

    @Transactional
    fun addPick(issueId: Long, request: PickIssueRequest, actorId: Long): IssueOrderDto {
        val header = lockIssue(issueId)
        if (header.status != "DRAFT") {
            throw ConflictException("Подбор возможен только в статусе DRAFT", code = "INVALID_STATUS")
        }
        checkVersion(header.version, request.version, "Требование на выдачу изменено")

        val lineId = support.parseId(request.issueLineId, "issueLineId")
        val locId = support.parseId(request.locationId, "locationId")
        val lotId = support.parseOptionalId(request.lotId, "lotId")
        val serialId = support.parseOptionalId(request.serialId, "serialId")
        val qty = support.parseDecimal(request.quantity, "quantity")

        val lineExists = dsl.fetchExists(
            dsl.selectOne().from(ISSUE_LINES).where(IL_ID.eq(lineId).and(IL_ORDER_ID.eq(issueId)))
        )
        if (!lineExists) throw NotFoundException("Строка выдачи #$lineId не найдена")

        dsl.insertInto(ISSUE_PICKS)
            .set(IP_LINE_ID, lineId)
            .set(IP_LOCATION_ID, locId)
            .set(IP_LOT_ID, lotId)
            .set(IP_SERIAL_ID, serialId)
            .set(IP_QTY, qty)
            .set(IP_PICKED_BY, actorId)
            .set(IP_CREATED_AT, support.nowUtc())
            .execute()

        dsl.update(ISSUE_ORDERS).set(IO_VERSION, header.version + 1L).where(IO_ID.eq(issueId)).execute()
        support.audit(actorId, "WMS_ISSUE_PICK_ADDED", "issue_order", issueId, mapOf("lineId" to lineId))
        return loadIssueDto(issueId)
    }

    @Transactional
    fun issueOrder(issueId: Long, request: IssueActionRequest, actorId: Long, idempotencyKey: String?): IssueOrderDto =
        support.executeIdempotentWithCommandRow(
            actorId = actorId,
            operation = "WMS_ISSUE_POST",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/issues/$issueId/issue",
            requestBody = request,
            statusCode = 200,
            resultType = IssueOrderDto::class.java
        ) { commandId ->
            val header = lockIssue(issueId)
            if (header.status != "DRAFT") {
                throw ConflictException("Выдача возможна только из статуса DRAFT (текущий ${header.status})", code = "INVALID_STATUS")
            }
            checkVersion(header.version, request.version, "Требование на выдачу изменено")

            val lines = dsl.select(IL_ID, IL_NOM_ID, IL_REQUESTED_QTY, IL_RESERVATION_ID)
                .from(ISSUE_LINES)
                .where(IL_ORDER_ID.eq(issueId))
                .orderBy(IL_LINE_NO.asc())
                .fetch()

            var ordinal = 0
            for (line in lines) {
                val lineId = line.get(IL_ID)!!
                val nomId = line.get(IL_NOM_ID)!!
                val resId = line.get(IL_RESERVATION_ID)
                val reqQty = line.get(IL_REQUESTED_QTY)!!

                val picks = dsl.select(IP_LOCATION_ID, IP_LOT_ID, IP_SERIAL_ID, IP_QTY)
                    .from(ISSUE_PICKS)
                    .where(IP_LINE_ID.eq(lineId))
                    .orderBy(IP_ID.asc())
                    .fetch()

                if (picks.isEmpty()) {
                    throw ValidationException("Для строки выдачи #$lineId не выполнен подбор")
                }

                var issuedForLine = BigDecimal.ZERO
                for (pick in picks) {
                    val qty = pick.get(IP_QTY)!!
                    val posId = ledger.getOrCreatePosition(
                        pick.get(IP_LOCATION_ID)!!,
                        nomId,
                        pick.get(IP_LOT_ID),
                        pick.get(IP_SERIAL_ID)
                    )
                    if (resId != null) {
                        reservationService.consumeForIssue(resId, posId, qty, actorId)
                    }
                    ledger.postSingleLeg(
                        commandId = commandId,
                        ordinal = ordinal++,
                        movementType = "ISSUE",
                        documentType = "ISSUE",
                        documentId = issueId,
                        positionId = posId,
                        delta = qty.negate(),
                        actorId = actorId,
                        note = request.note ?: "Выдача со склада"
                    )
                    issuedForLine = issuedForLine.add(qty)
                }

                if (issuedForLine > reqQty) {
                    throw ValidationException("Подобранное количество превышает запрошенное по строке #$lineId")
                }

                dsl.update(ISSUE_LINES)
                    .set(IL_ISSUED_QTY, issuedForLine)
                    .where(IL_ID.eq(lineId))
                    .execute()
            }

            dsl.update(ISSUE_ORDERS)
                .set(IO_STATUS, "ISSUED")
                .set(IO_ISSUED_AT, support.nowUtc())
                .set(IO_ISSUED_BY, actorId)
                .set(IO_VERSION, header.version + 1L)
                .where(IO_ID.eq(issueId))
                .execute()

            support.audit(actorId, "WMS_ISSUE_ISSUED", "issue_order", issueId)
            loadIssueDto(issueId)
        }

    @Transactional
    fun confirmIssue(issueId: Long, request: IssueActionRequest, actorId: Long): IssueOrderDto {
        val header = lockIssue(issueId)
        if (header.status != "ISSUED") {
            throw ConflictException("Подтверждение возможно только из статуса ISSUED", code = "INVALID_STATUS")
        }
        checkVersion(header.version, request.version, "Требование на выдачу изменено")

        val lines = dsl.select(IL_ID, IL_REQUESTED_QTY, IL_ISSUED_QTY)
            .from(ISSUE_LINES)
            .where(IL_ORDER_ID.eq(issueId))
            .fetch()

        val hasShortage = lines.any { it.get(IL_ISSUED_QTY)!! < it.get(IL_REQUESTED_QTY)!! }
        val newStatus = if (hasShortage) "SHORTAGE" else "RECEIVED"

        dsl.update(ISSUE_ORDERS)
            .set(IO_STATUS, newStatus)
            .set(IO_CONFIRMED_AT, support.nowUtc())
            .set(IO_CONFIRMED_BY, actorId)
            .set(IO_VERSION, header.version + 1L)
            .where(IO_ID.eq(issueId))
            .execute()

        support.audit(actorId, "WMS_ISSUE_$newStatus", "issue_order", issueId)
        return loadIssueDto(issueId)
    }

    @Transactional
    fun refuseIssue(issueId: Long, request: RefuseIssueRequest, actorId: Long): IssueOrderDto {
        val reason = request.reason.trim()
        if (reason.isEmpty()) throw ValidationException("Укажите причину отказа")
        val header = lockIssue(issueId)
        if (header.status != "DRAFT" && header.status != "ISSUED") {
            throw ConflictException("Отказ невозможен в статусе ${header.status}", code = "INVALID_STATUS")
        }
        checkVersion(header.version, request.version, "Требование на выдачу изменено")

        dsl.update(ISSUE_ORDERS)
            .set(IO_STATUS, "REFUSED")
            .set(IO_REFUSAL_REASON, reason)
            .set(IO_VERSION, header.version + 1L)
            .where(IO_ID.eq(issueId))
            .execute()

        support.audit(actorId, "WMS_ISSUE_REFUSED", "issue_order", issueId)
        return loadIssueDto(issueId)
    }

    @Transactional
    fun cancelIssue(issueId: Long, request: IssueActionRequest, actorId: Long): IssueOrderDto {
        val header = lockIssue(issueId)
        if (header.status != "DRAFT") {
            throw ConflictException("Отмена возможна только из статуса DRAFT", code = "INVALID_STATUS")
        }
        checkVersion(header.version, request.version, "Требование на выдачу изменено")

        dsl.update(ISSUE_ORDERS)
            .set(IO_STATUS, "CANCELLED")
            .set(IO_VERSION, header.version + 1L)
            .where(IO_ID.eq(issueId))
            .execute()

        support.audit(actorId, "WMS_ISSUE_CANCELLED", "issue_order", issueId)
        return loadIssueDto(issueId)
    }

    // ========================================================================
    // Return orders (F376–F380)
    // ========================================================================

    @Transactional(readOnly = true)
    fun listReturns(warehouseId: Long?, status: String?, limit: Int?, cursor: String?): PageResponse<ReturnOrderDto> {
        val pageSize = support.normalizeLimit(limit)
        val scope = "returns|wh=${warehouseId ?: ""}|st=${status ?: ""}"
        val lastId = support.decodeCursor(cursor, scope)

        var condition: org.jooq.Condition = DSL.trueCondition()
        if (warehouseId != null) condition = condition.and(RO_WH_ID.eq(warehouseId))
        if (!status.isNullOrBlank()) condition = condition.and(RO_STATUS.eq(status.trim().uppercase()))
        if (lastId != null) condition = condition.and(RO_ID.lt(lastId))

        val rows = dsl.selectFrom(RETURN_ORDERS).where(condition).orderBy(RO_ID.desc()).limit(pageSize + 1).fetch()
        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.subList(0, pageSize) else rows
        val items = pageRows.map { loadReturnDto(it.get(RO_ID)!!) }
        val nextCursor = if (hasMore && items.isNotEmpty()) support.encodeCursor(items.last().id.toLong(), scope) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    @Transactional(readOnly = true)
    fun getReturn(id: Long): ReturnOrderDto = loadReturnDto(id)

    @Transactional
    fun createReturn(request: CreateReturnOrderRequest, actorId: Long, idempotencyKey: String?): ReturnOrderDto =
        support.executeIdempotent(
            actorId = actorId,
            operation = "WMS_RETURN_CREATE",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/returns",
            requestBody = request,
            statusCode = 201,
            resultType = ReturnOrderDto::class.java
        ) {
            val issueId = support.parseId(request.issueOrderId, "issueOrderId")
            val quarantineLocId = support.parseId(request.quarantineLocationId, "quarantineLocationId")
            val returnedBy = support.parseOptionalId(request.returnedBy, "returnedBy") ?: actorId
            val reason = request.reason.trim()
            if (reason.isEmpty()) throw ValidationException("Укажите причину возврата")
            if (request.lines.isEmpty()) throw ValidationException("Добавьте строки возврата")

            val issueRow = dsl.select(IO_WH_ID, IO_STATUS)
                .from(ISSUE_ORDERS)
                .where(IO_ID.eq(issueId))
                .fetchOne()
                ?: throw NotFoundException("Требование на выдачу #$issueId не найдено")
            val whId = issueRow.get(IO_WH_ID)!!

            val returnId = dsl.insertInto(RETURN_ORDERS)
                .set(RO_NUMBER, support.nextDocNumber("RET"))
                .set(RO_ISSUE_ID, issueId)
                .set(RO_WH_ID, whId)
                .set(RO_QUARANTINE_LOC_ID, quarantineLocId)
                .set(RO_STATUS, "DRAFT")
                .set(RO_RETURNED_BY, returnedBy)
                .set(RO_REASON, reason)
                .set(RO_CREATED_AT, support.nowUtc())
                .set(RO_CREATED_BY, actorId)
                .returningResult(RO_ID)
                .fetchOne()!!
                .value1()!!

            request.lines.forEach { l ->
                val ilId = support.parseId(l.issueLineId, "issueLineId")
                val qty = support.parseDecimal(l.quantity, "quantity")
                dsl.insertInto(RETURN_LINES)
                    .set(RL_RETURN_ID, returnId)
                    .set(RL_ISSUE_LINE_ID, ilId)
                    .set(RL_QTY, qty)
                    .set(RL_LOT_ID, support.parseOptionalId(l.lotId, "lotId"))
                    .set(RL_SERIAL_ID, support.parseOptionalId(l.serialId, "serialId"))
                    .set(RL_INSPECTION, "PENDING")
                    .execute()
            }

            support.audit(actorId, "WMS_RETURN_CREATED", "return_order", returnId)
            loadReturnDto(returnId)
        }

    @Transactional
    fun receiveReturn(returnId: Long, request: ReturnActionRequest, actorId: Long, idempotencyKey: String?): ReturnOrderDto =
        support.executeIdempotentWithCommandRow(
            actorId = actorId,
            operation = "WMS_RETURN_RECEIVE",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/returns/$returnId/receive",
            requestBody = request,
            statusCode = 200,
            resultType = ReturnOrderDto::class.java
        ) { commandId ->
            val r = dsl.select(RO_STATUS, RO_QUARANTINE_LOC_ID, RO_VERSION)
                .from(RETURN_ORDERS)
                .where(RO_ID.eq(returnId))
                .forUpdate()
                .fetchOne()
                ?: throw NotFoundException("Возврат #$returnId не найден")

            if (r.get(RO_STATUS) != "DRAFT") {
                throw ConflictException("Приём возврата возможен только из статуса DRAFT", code = "INVALID_STATUS")
            }
            checkVersion(r.get(RO_VERSION)!!, request.version, "Документ возврата изменён")

            val qLocId = r.get(RO_QUARANTINE_LOC_ID)!!
            val lines = dsl.select(RL_ID, IL_NOM_ID, RL_QTY, RL_LOT_ID, RL_SERIAL_ID)
                .from(RETURN_LINES)
                .join(ISSUE_LINES).on(IL_ID.eq(RL_ISSUE_LINE_ID))
                .where(RL_RETURN_ID.eq(returnId))
                .fetch()

            lines.forEachIndexed { idx, l ->
                val posId = ledger.getOrCreatePosition(
                    qLocId,
                    l.get(IL_NOM_ID)!!,
                    l.get(RL_LOT_ID),
                    l.get(RL_SERIAL_ID)
                )
                ledger.postSingleLeg(
                    commandId = commandId,
                    ordinal = idx,
                    movementType = "RETURN",
                    documentType = "RETURN",
                    documentId = returnId,
                    positionId = posId,
                    delta = l.get(RL_QTY)!!,
                    actorId = actorId,
                    note = request.note ?: "Возврат в карантин"
                )
            }

            dsl.update(RETURN_ORDERS)
                .set(RO_STATUS, "RECEIVED")
                .set(RO_RECEIVED_AT, support.nowUtc())
                .set(RO_RECEIVED_BY, actorId)
                .set(RO_VERSION, r.get(RO_VERSION)!! + 1L)
                .where(RO_ID.eq(returnId))
                .execute()

            support.audit(actorId, "WMS_RETURN_RECEIVED", "return_order", returnId)
            loadReturnDto(returnId)
        }

    @Transactional
    fun inspectReturnLine(
        returnId: Long,
        lineId: Long,
        request: InspectReturnLineRequest,
        actorId: Long
    ): ReturnOrderDto {
        val decision = request.decision.trim().uppercase()
        if (decision != "GOOD" && decision != "DEFECT") {
            throw ValidationException("Решение должно быть GOOD или DEFECT")
        }
        val targetLocId = support.parseId(request.targetLocationId, "targetLocationId")

        val r = dsl.select(RO_STATUS, RO_QUARANTINE_LOC_ID, RO_VERSION)
            .from(RETURN_ORDERS)
            .where(RO_ID.eq(returnId))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Возврат #$returnId не найден")

        if (r.get(RO_STATUS) != "RECEIVED") {
            throw ConflictException("Осмотр возможен только в статусе RECEIVED", code = "INVALID_STATUS")
        }
        checkVersion(r.get(RO_VERSION)!!, request.version, "Документ возврата изменён")

        val line = dsl.select(RL_ID, IL_NOM_ID, RL_QTY, RL_LOT_ID, RL_SERIAL_ID, RL_INSPECTION)
            .from(RETURN_LINES)
            .join(ISSUE_LINES).on(IL_ID.eq(RL_ISSUE_LINE_ID))
            .where(RL_ID.eq(lineId).and(RL_RETURN_ID.eq(returnId)))
            .fetchOne()
            ?: throw NotFoundException("Строка возврата #$lineId не найдена")

        if (line.get(RL_INSPECTION) != "PENDING") {
            throw ConflictException("Строка возврата #$lineId уже осмотрена", code = "ALREADY_INSPECTED")
        }

        val now = support.nowUtc()
        dsl.update(RETURN_LINES)
            .set(RL_INSPECTION, decision)
            .set(RL_INSPECTED_AT, now)
            .set(RL_INSPECTED_BY, actorId)
            .set(RL_TARGET_LOC_ID, targetLocId)
            .set(RL_INSPECTION_NOTE, request.note?.trim()?.takeIf { it.isNotEmpty() })
            .where(RL_ID.eq(lineId))
            .execute()

        val allDecided = !dsl.fetchExists(
            dsl.selectOne().from(RETURN_LINES).where(RL_RETURN_ID.eq(returnId).and(RL_INSPECTION.eq("PENDING")))
        )
        dsl.update(RETURN_ORDERS)
            .set(RO_STATUS, if (allDecided) "INSPECTED" else "RECEIVED")
            .set(RO_VERSION, r.get(RO_VERSION)!! + 1L)
            .where(RO_ID.eq(returnId))
            .execute()

        support.audit(actorId, "WMS_RETURN_LINE_INSPECTED", "return_order", returnId, mapOf("lineId" to lineId, "decision" to decision))
        return loadReturnDto(returnId)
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
            else -> throw ValidationException("Недопустимый тип причины '$reasonType'")
        }
    }

    private data class LockedIssue(val id: Long, val status: String, val version: Long)

    private fun lockIssue(id: Long): LockedIssue {
        val row = dsl.select(IO_ID, IO_STATUS, IO_VERSION)
            .from(ISSUE_ORDERS)
            .where(IO_ID.eq(id))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Требование на выдачу #$id не найдено")
        return LockedIssue(row.get(IO_ID)!!, row.get(IO_STATUS)!!, row.get(IO_VERSION)!!)
    }

    private fun checkVersion(actual: Long, expected: Long, msg: String) {
        if (actual != expected) {
            throw ConflictException(msg, code = "VERSION_CONFLICT", details = mapOf("version" to actual.toString()))
        }
    }

    private fun loadIssueDto(id: Long): IssueOrderDto {
        val r = dsl.selectFrom(ISSUE_ORDERS).where(IO_ID.eq(id)).fetchOne()
            ?: throw NotFoundException("Требование на выдачу #$id не найдено")
        val lines = dsl.select(
            IL_ID, IL_LINE_NO, IL_NOM_ID, NOM_CODE, NOM_NAME, IL_REQUESTED_QTY, IL_RESERVATION_ID, IL_ISSUED_QTY, IL_NOTE
        )
            .from(ISSUE_LINES)
            .join(NOMENCLATURE).on(NOM_ID.eq(IL_NOM_ID))
            .where(IL_ORDER_ID.eq(id))
            .orderBy(IL_LINE_NO.asc())
            .fetch()
            .map { l ->
                val lid = l.get(IL_ID)!!
                val picks = dsl.selectFrom(ISSUE_PICKS).where(IP_LINE_ID.eq(lid)).orderBy(IP_ID.asc()).fetch().map { p ->
                    IssuePickDto(
                        id = p.get(IP_ID).toString(),
                        issueLineId = lid.toString(),
                        locationId = p.get(IP_LOCATION_ID).toString(),
                        lotId = p.get(IP_LOT_ID)?.toString(),
                        serialId = p.get(IP_SERIAL_ID)?.toString(),
                        quantity = support.fmtQty(p.get(IP_QTY)),
                        pickedBy = p.get(IP_PICKED_BY).toString(),
                        createdAt = support.fmtTs(p.get(IP_CREATED_AT))
                    )
                }
                IssueLineDto(
                    id = lid.toString(),
                    lineNo = l.get(IL_LINE_NO)!!,
                    nomenclatureId = l.get(IL_NOM_ID).toString(),
                    nomenclatureCode = l.get(NOM_CODE),
                    nomenclatureName = l.get(NOM_NAME),
                    requestedQuantity = support.fmtQty(l.get(IL_REQUESTED_QTY)),
                    reservationId = l.get(IL_RESERVATION_ID)?.toString(),
                    issuedQuantity = support.fmtQty(l.get(IL_ISSUED_QTY)),
                    note = l.get(IL_NOTE),
                    picks = picks
                )
            }

        return IssueOrderDto(
            id = r.get(IO_ID).toString(),
            number = r.get(IO_NUMBER)!!,
            warehouseId = r.get(IO_WH_ID).toString(),
            reasonType = r.get(IO_REASON_TYPE)!!,
            projectId = r.get(IO_PROJECT_ID)?.toString(),
            taskId = r.get(IO_TASK_ID)?.toString(),
            reasonNote = r.get(IO_REASON_NOTE),
            recipientId = r.get(IO_RECIPIENT_ID).toString(),
            status = r.get(IO_STATUS)!!,
            note = r.get(IO_NOTE),
            issuedAt = support.fmtTsOrNull(r.get(IO_ISSUED_AT)),
            issuedBy = r.get(IO_ISSUED_BY)?.toString(),
            confirmedAt = support.fmtTsOrNull(r.get(IO_CONFIRMED_AT)),
            confirmedBy = r.get(IO_CONFIRMED_BY)?.toString(),
            refusalReason = r.get(IO_REFUSAL_REASON),
            createdAt = support.fmtTs(r.get(IO_CREATED_AT)),
            createdBy = r.get(IO_CREATED_BY).toString(),
            version = r.get(IO_VERSION)!!,
            lines = lines
        )
    }

    private fun loadReturnDto(id: Long): ReturnOrderDto {
        val r = dsl.selectFrom(RETURN_ORDERS).where(RO_ID.eq(id)).fetchOne()
            ?: throw NotFoundException("Возврат #$id не найден")
        val lines = dsl.selectFrom(RETURN_LINES).where(RL_RETURN_ID.eq(id)).orderBy(RL_ID.asc()).fetch().map { l ->
            ReturnLineDto(
                id = l.get(RL_ID).toString(),
                issueLineId = l.get(RL_ISSUE_LINE_ID).toString(),
                quantity = support.fmtQty(l.get(RL_QTY)),
                lotId = l.get(RL_LOT_ID)?.toString(),
                serialId = l.get(RL_SERIAL_ID)?.toString(),
                inspection = l.get(RL_INSPECTION)!!,
                inspectedAt = support.fmtTsOrNull(l.get(RL_INSPECTED_AT)),
                inspectedBy = l.get(RL_INSPECTED_BY)?.toString(),
                targetLocationId = l.get(RL_TARGET_LOC_ID)?.toString(),
                inspectionNote = l.get(RL_INSPECTION_NOTE)
            )
        }
        return ReturnOrderDto(
            id = r.get(RO_ID).toString(),
            number = r.get(RO_NUMBER)!!,
            issueOrderId = r.get(RO_ISSUE_ID).toString(),
            warehouseId = r.get(RO_WH_ID).toString(),
            quarantineLocationId = r.get(RO_QUARANTINE_LOC_ID).toString(),
            status = r.get(RO_STATUS)!!,
            returnedBy = r.get(RO_RETURNED_BY).toString(),
            reason = r.get(RO_REASON)!!,
            receivedAt = support.fmtTsOrNull(r.get(RO_RECEIVED_AT)),
            receivedBy = r.get(RO_RECEIVED_BY)?.toString(),
            createdAt = support.fmtTs(r.get(RO_CREATED_AT)),
            createdBy = r.get(RO_CREATED_BY).toString(),
            version = r.get(RO_VERSION)!!,
            lines = lines
        )
    }

    companion object {
        private val ISSUE_ORDERS = DSL.table(DSL.name("wms", "issue_orders"))
        private val IO_ID = DSL.field(DSL.name("wms", "issue_orders", "id"), Long::class.javaObjectType)
        private val IO_NUMBER = DSL.field(DSL.name("wms", "issue_orders", "number"), String::class.java)
        private val IO_WH_ID = DSL.field(DSL.name("wms", "issue_orders", "warehouse_id"), Long::class.javaObjectType)
        private val IO_REASON_TYPE = DSL.field(DSL.name("wms", "issue_orders", "reason_type"), String::class.java)
        private val IO_PROJECT_ID = DSL.field(DSL.name("wms", "issue_orders", "project_id"), Long::class.javaObjectType)
        private val IO_TASK_ID = DSL.field(DSL.name("wms", "issue_orders", "task_id"), Long::class.javaObjectType)
        private val IO_REASON_NOTE = DSL.field(DSL.name("wms", "issue_orders", "reason_note"), String::class.java)
        private val IO_RECIPIENT_ID = DSL.field(DSL.name("wms", "issue_orders", "recipient_id"), Long::class.javaObjectType)
        private val IO_STATUS = DSL.field(DSL.name("wms", "issue_orders", "status"), String::class.java)
        private val IO_NOTE = DSL.field(DSL.name("wms", "issue_orders", "note"), String::class.java)
        private val IO_ISSUED_AT = DSL.field(DSL.name("wms", "issue_orders", "issued_at"), OffsetDateTime::class.java)
        private val IO_ISSUED_BY = DSL.field(DSL.name("wms", "issue_orders", "issued_by"), Long::class.javaObjectType)
        private val IO_CONFIRMED_AT = DSL.field(DSL.name("wms", "issue_orders", "confirmed_at"), OffsetDateTime::class.java)
        private val IO_CONFIRMED_BY = DSL.field(DSL.name("wms", "issue_orders", "confirmed_by"), Long::class.javaObjectType)
        private val IO_REFUSAL_REASON = DSL.field(DSL.name("wms", "issue_orders", "refusal_reason"), String::class.java)
        private val IO_CREATED_AT = DSL.field(DSL.name("wms", "issue_orders", "created_at"), OffsetDateTime::class.java)
        private val IO_CREATED_BY = DSL.field(DSL.name("wms", "issue_orders", "created_by"), Long::class.javaObjectType)
        private val IO_VERSION = DSL.field(DSL.name("wms", "issue_orders", "version"), Long::class.javaObjectType)

        private val ISSUE_LINES = DSL.table(DSL.name("wms", "issue_lines"))
        private val IL_ID = DSL.field(DSL.name("wms", "issue_lines", "id"), Long::class.javaObjectType)
        private val IL_ORDER_ID = DSL.field(DSL.name("wms", "issue_lines", "issue_order_id"), Long::class.javaObjectType)
        private val IL_LINE_NO = DSL.field(DSL.name("wms", "issue_lines", "line_no"), Int::class.javaObjectType)
        private val IL_NOM_ID = DSL.field(DSL.name("wms", "issue_lines", "nomenclature_id"), Long::class.javaObjectType)
        private val IL_REQUESTED_QTY = DSL.field(DSL.name("wms", "issue_lines", "requested_quantity"), BigDecimal::class.java)
        private val IL_RESERVATION_ID = DSL.field(DSL.name("wms", "issue_lines", "reservation_id"), Long::class.javaObjectType)
        private val IL_ISSUED_QTY = DSL.field(DSL.name("wms", "issue_lines", "issued_quantity"), BigDecimal::class.java)
        private val IL_NOTE = DSL.field(DSL.name("wms", "issue_lines", "note"), String::class.java)

        private val ISSUE_PICKS = DSL.table(DSL.name("wms", "issue_picks"))
        private val IP_ID = DSL.field(DSL.name("wms", "issue_picks", "id"), Long::class.javaObjectType)
        private val IP_LINE_ID = DSL.field(DSL.name("wms", "issue_picks", "issue_line_id"), Long::class.javaObjectType)
        private val IP_LOCATION_ID = DSL.field(DSL.name("wms", "issue_picks", "location_id"), Long::class.javaObjectType)
        private val IP_LOT_ID = DSL.field(DSL.name("wms", "issue_picks", "lot_id"), Long::class.javaObjectType)
        private val IP_SERIAL_ID = DSL.field(DSL.name("wms", "issue_picks", "serial_id"), Long::class.javaObjectType)
        private val IP_QTY = DSL.field(DSL.name("wms", "issue_picks", "quantity"), BigDecimal::class.java)
        private val IP_PICKED_BY = DSL.field(DSL.name("wms", "issue_picks", "picked_by"), Long::class.javaObjectType)
        private val IP_CREATED_AT = DSL.field(DSL.name("wms", "issue_picks", "created_at"), OffsetDateTime::class.java)

        private val RETURN_ORDERS = DSL.table(DSL.name("wms", "return_orders"))
        private val RO_ID = DSL.field(DSL.name("wms", "return_orders", "id"), Long::class.javaObjectType)
        private val RO_NUMBER = DSL.field(DSL.name("wms", "return_orders", "number"), String::class.java)
        private val RO_ISSUE_ID = DSL.field(DSL.name("wms", "return_orders", "issue_order_id"), Long::class.javaObjectType)
        private val RO_WH_ID = DSL.field(DSL.name("wms", "return_orders", "warehouse_id"), Long::class.javaObjectType)
        private val RO_QUARANTINE_LOC_ID = DSL.field(DSL.name("wms", "return_orders", "quarantine_location_id"), Long::class.javaObjectType)
        private val RO_STATUS = DSL.field(DSL.name("wms", "return_orders", "status"), String::class.java)
        private val RO_RETURNED_BY = DSL.field(DSL.name("wms", "return_orders", "returned_by"), Long::class.javaObjectType)
        private val RO_REASON = DSL.field(DSL.name("wms", "return_orders", "reason"), String::class.java)
        private val RO_RECEIVED_AT = DSL.field(DSL.name("wms", "return_orders", "received_at"), OffsetDateTime::class.java)
        private val RO_RECEIVED_BY = DSL.field(DSL.name("wms", "return_orders", "received_by"), Long::class.javaObjectType)
        private val RO_CREATED_AT = DSL.field(DSL.name("wms", "return_orders", "created_at"), OffsetDateTime::class.java)
        private val RO_CREATED_BY = DSL.field(DSL.name("wms", "return_orders", "created_by"), Long::class.javaObjectType)
        private val RO_VERSION = DSL.field(DSL.name("wms", "return_orders", "version"), Long::class.javaObjectType)

        private val RETURN_LINES = DSL.table(DSL.name("wms", "return_lines"))
        private val RL_ID = DSL.field(DSL.name("wms", "return_lines", "id"), Long::class.javaObjectType)
        private val RL_RETURN_ID = DSL.field(DSL.name("wms", "return_lines", "return_order_id"), Long::class.javaObjectType)
        private val RL_ISSUE_LINE_ID = DSL.field(DSL.name("wms", "return_lines", "issue_line_id"), Long::class.javaObjectType)
        private val RL_QTY = DSL.field(DSL.name("wms", "return_lines", "quantity"), BigDecimal::class.java)
        private val RL_LOT_ID = DSL.field(DSL.name("wms", "return_lines", "lot_id"), Long::class.javaObjectType)
        private val RL_SERIAL_ID = DSL.field(DSL.name("wms", "return_lines", "serial_id"), Long::class.javaObjectType)
        private val RL_INSPECTION = DSL.field(DSL.name("wms", "return_lines", "inspection"), String::class.java)
        private val RL_INSPECTED_AT = DSL.field(DSL.name("wms", "return_lines", "inspected_at"), OffsetDateTime::class.java)
        private val RL_INSPECTED_BY = DSL.field(DSL.name("wms", "return_lines", "inspected_by"), Long::class.javaObjectType)
        private val RL_TARGET_LOC_ID = DSL.field(DSL.name("wms", "return_lines", "target_location_id"), Long::class.javaObjectType)
        private val RL_INSPECTION_NOTE = DSL.field(DSL.name("wms", "return_lines", "inspection_note"), String::class.java)

        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("catalog", "nomenclature", "code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("catalog", "nomenclature", "name"), String::class.java)
    }
}
