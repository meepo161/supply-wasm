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
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.UUID

@Service
class ReceiptService(
    private val dsl: DSLContext,
    private val ledger: WmsLedgerService,
    private val warehouseService: WarehouseService,
    private val support: WmsSupport
) {
    @Transactional(readOnly = true)
    fun listReceipts(
        warehouseId: Long?,
        purchaseOrderId: Long?,
        status: String?,
        limit: Int?,
        cursor: String?
    ): PageResponse<ReceiptDto> {
        val pageSize = support.normalizeLimit(limit)
        val scope = "receipts|wh=${warehouseId ?: ""}|po=${purchaseOrderId ?: ""}|st=${status ?: ""}"
        val lastId = support.decodeCursor(cursor, scope)

        var condition: org.jooq.Condition = DSL.trueCondition()
        if (warehouseId != null) condition = condition.and(R_WH_ID.eq(warehouseId))
        if (purchaseOrderId != null) condition = condition.and(R_PO_ID.eq(purchaseOrderId))
        if (!status.isNullOrBlank()) condition = condition.and(R_STATUS.eq(status.trim().uppercase()))
        if (lastId != null) condition = condition.and(R_ID.lt(lastId))

        val rows = dsl.selectFrom(RECEIPTS)
            .where(condition)
            .orderBy(R_ID.desc())
            .limit(pageSize + 1)
            .fetch()

        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.subList(0, pageSize) else rows
        val items = pageRows.map { loadReceiptDto(it.get(R_ID)!!) }
        val nextCursor = if (hasMore && items.isNotEmpty()) support.encodeCursor(items.last().id.toLong(), scope) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    @Transactional(readOnly = true)
    fun getReceipt(id: Long): ReceiptDto = loadReceiptDto(id)

    @Transactional
    fun createReceipt(request: CreateReceiptRequest, actorId: Long, idempotencyKey: String?): ReceiptDto =
        support.executeIdempotent(
            actorId = actorId,
            operation = "WMS_RECEIPT_CREATE",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/receipts",
            requestBody = request,
            statusCode = 201,
            resultType = ReceiptDto::class.java
        ) {
            val whId = support.parseId(request.warehouseId, "warehouseId")
            warehouseService.ensureWarehouseExists(whId)
            val sourceType = request.sourceType.trim().uppercase()
            if (sourceType !in VALID_SOURCE_TYPES) {
                throw ValidationException("Недопустимый тип источника '$sourceType'")
            }
            val poId = support.parseOptionalId(request.purchaseOrderId, "purchaseOrderId")
            val deliveryId = support.parseOptionalId(request.purchaseDeliveryId, "purchaseDeliveryId")
            if ((poId != null || deliveryId != null) && sourceType !in setOf("PURCHASE_ORDER", "DELIVERY_NOTE", "INVOICE")) {
                throw ValidationException("Привязка к заказу/поставке допустима только для типов PURCHASE_ORDER, DELIVERY_NOTE, INVOICE")
            }

            val receiptId = dsl.insertInto(RECEIPTS)
                .set(R_NUMBER, support.nextDocNumber("RCP"))
                .set(R_SOURCE_TYPE, sourceType)
                .set(R_SOURCE_REF, request.sourceRef?.trim()?.takeIf { it.isNotEmpty() })
                .set(R_SOURCE_DOC_NO, request.sourceDocumentNo?.trim()?.takeIf { it.isNotEmpty() })
                .set(R_SOURCE_DOC_DATE, support.parseOptionalDate(request.sourceDocumentDate, "sourceDocumentDate"))
                .set(R_WH_ID, whId)
                .set(R_STATUS, "DRAFT")
                .set(R_EXPECTED_AT, support.parseOptionalTimestamp(request.expectedAt, "expectedAt"))
                .set(R_NOTE, request.note?.trim()?.takeIf { it.isNotEmpty() })
                .set(R_PO_ID, poId)
                .set(R_DELIVERY_ID, deliveryId)
                .set(R_CREATED_AT, support.nowUtc())
                .set(R_CREATED_BY, actorId)
                .returningResult(R_ID)
                .fetchOne()!!
                .value1()!!

            request.lines.forEachIndexed { idx, line ->
                val nomId = support.parseId(line.nomenclatureId, "lines[$idx].nomenclatureId")
                val expected = support.parseDecimal(line.expectedQuantity, "lines[$idx].expectedQuantity", allowZero = true)
                val received = line.receivedQuantity?.takeIf { it.isNotBlank() }?.let {
                    support.parseDecimal(it, "lines[$idx].receivedQuantity", allowZero = true)
                } ?: BigDecimal.ZERO
                val locId = support.parseOptionalId(line.locationId, "lines[$idx].locationId")
                val lotId = line.lotNumber?.trim()?.takeIf { it.isNotEmpty() }?.let {
                    getOrCreateLot(
                        nomId,
                        it,
                        support.parseOptionalDate(line.manufactureDate, "lines[$idx].manufactureDate"),
                        support.parseOptionalDate(line.expiryDate, "lines[$idx].expiryDate"),
                        actorId
                    )
                }
                val disc = computeDiscrepancy(expected, received)
                val lineId = dsl.insertInto(RECEIPT_LINES)
                    .set(RL_RECEIPT_ID, receiptId)
                    .set(RL_LINE_NO, idx + 1)
                    .set(RL_NOM_ID, nomId)
                    .set(RL_EXPECTED_QTY, expected)
                    .set(RL_RECEIVED_QTY, received)
                    .set(RL_LOT_ID, lotId)
                    .set(RL_LOCATION_ID, locId)
                    .set(RL_NOTE, line.note?.trim()?.takeIf { it.isNotEmpty() })
                    .set(RL_DISC_QTY, disc.first)
                    .set(RL_DISC_KIND, disc.second)
                    .returningResult(RL_ID)
                    .fetchOne()!!
                    .value1()!!

                attachSerials(lineId, nomId, lotId, line.serialNumbers, actorId)
            }

            support.audit(actorId, "WMS_RECEIPT_CREATED", "receipt", receiptId, mapOf("warehouseId" to whId))
            loadReceiptDto(receiptId)
        }

    @Transactional
    fun acceptLines(receiptId: Long, request: AcceptReceiptLinesRequest, actorId: Long): ReceiptDto {
        val header = lockReceipt(receiptId)
        if (header.status == "POSTED" || header.status == "CANCELLED") {
            throw ConflictException("Нельзя изменять строки приёмки в статусе ${header.status}", code = "INVALID_STATUS")
        }
        checkVersion(header.version, request.version)

        request.lines.forEach { reqLine ->
            val lineId = support.parseId(reqLine.lineId, "lineId")
            val row = dsl.select(RL_ID, RL_NOM_ID, RL_EXPECTED_QTY, RL_LOT_ID, RL_LOCATION_ID)
                .from(RECEIPT_LINES)
                .where(RL_ID.eq(lineId).and(RL_RECEIPT_ID.eq(receiptId)))
                .fetchOne()
                ?: throw NotFoundException("Строка приёмки #$lineId не найдена")

            val nomId = row.get(RL_NOM_ID)!!
            val expected = row.get(RL_EXPECTED_QTY)!!
            val received = support.parseDecimal(reqLine.receivedQuantity, "receivedQuantity", allowZero = true)
            val locId = support.parseOptionalId(reqLine.locationId, "locationId") ?: row.get(RL_LOCATION_ID)
            val lotId = reqLine.lotNumber?.trim()?.takeIf { it.isNotEmpty() }?.let {
                getOrCreateLot(
                    nomId,
                    it,
                    support.parseOptionalDate(reqLine.manufactureDate, "manufactureDate"),
                    support.parseOptionalDate(reqLine.expiryDate, "expiryDate"),
                    actorId
                )
            } ?: row.get(RL_LOT_ID)
            val (discQty, discKind) = computeDiscrepancy(expected, received)

            dsl.update(RECEIPT_LINES)
                .set(RL_RECEIVED_QTY, received)
                .set(RL_LOCATION_ID, locId)
                .set(RL_LOT_ID, lotId)
                .set(RL_DISC_QTY, discQty)
                .set(RL_DISC_KIND, discKind)
                .set(RL_DISC_REASON, reqLine.discrepancyReason?.trim()?.takeIf { it.isNotEmpty() })
                .set(RL_NOTE, reqLine.note?.trim()?.takeIf { it.isNotEmpty() })
                .where(RL_ID.eq(lineId))
                .execute()

            if (reqLine.serialNumbers.isNotEmpty()) {
                dsl.deleteFrom(RECEIPT_LINE_SERIALS).where(RLS_LINE_ID.eq(lineId)).execute()
                attachSerials(lineId, nomId, lotId, reqLine.serialNumbers, actorId)
            }
        }

        dsl.update(RECEIPTS)
            .set(R_STATUS, "IN_PROGRESS")
            .set(R_VERSION, header.version + 1L)
            .where(R_ID.eq(receiptId))
            .execute()

        support.audit(actorId, "WMS_RECEIPT_ACCEPTED", "receipt", receiptId)
        return loadReceiptDto(receiptId)
    }

    @Transactional
    fun postReceipt(
        receiptId: Long,
        request: PostReceiptRequest,
        actorId: Long,
        idempotencyKey: String?
    ): ReceiptDto =
        support.executeIdempotentWithCommandRow(
            actorId = actorId,
            operation = "WMS_RECEIPT_POST",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/receipts/$receiptId/post",
            requestBody = request,
            statusCode = 200,
            resultType = ReceiptDto::class.java
        ) { commandId ->
            postReceiptInternal(receiptId, request.version, request.note, actorId, commandId)
        }

    private fun postReceiptInternal(
        receiptId: Long,
        expectedVersion: Long,
        note: String?,
        actorId: Long,
        commandId: UUID?
    ): ReceiptDto {
        val header = lockReceipt(receiptId)
        if (header.status == "POSTED") {
            throw ConflictException("Приёмка #$receiptId уже проведена", code = "ALREADY_POSTED")
        }
        if (header.status == "CANCELLED") {
            throw ConflictException("Нельзя провести отменённую приёмку #$receiptId", code = "INVALID_STATUS")
        }
        checkVersion(header.version, expectedVersion)

        val lines = dsl.select(RL_ID, RL_NOM_ID, RL_RECEIVED_QTY, RL_LOT_ID, RL_LOCATION_ID)
            .from(RECEIPT_LINES)
            .where(RL_RECEIPT_ID.eq(receiptId))
            .orderBy(RL_LINE_NO.asc())
            .fetch()

        if (lines.isEmpty()) {
            throw ValidationException("Нельзя провести приёмку без строк")
        }

        var ordinal = 0
        var postedAny = false
        for (line in lines) {
            val lineId = line.get(RL_ID)!!
            val nomId = line.get(RL_NOM_ID)!!
            val received = line.get(RL_RECEIVED_QTY)!!
            if (received.compareTo(BigDecimal.ZERO) == 0) continue

            val locId = line.get(RL_LOCATION_ID)
                ?: throw ValidationException("Для строки приёмки #$lineId не указана ячейка размещения")
            val lotId = line.get(RL_LOT_ID)
            val serialIds = dsl.select(RLS_SERIAL_ID)
                .from(RECEIPT_LINE_SERIALS)
                .where(RLS_LINE_ID.eq(lineId))
                .orderBy(RLS_SERIAL_ID.asc())
                .fetch()
                .map { it.value1()!! }

            if (serialIds.isNotEmpty()) {
                if (received.compareTo(BigDecimal(serialIds.size)) != 0) {
                    throw ValidationException(
                        "Количество серийных номеров (${serialIds.size}) должно совпадать с принятым количеством (${support.fmtQty(received)})"
                    )
                }
                for (serialId in serialIds) {
                    val posId = ledger.getOrCreatePosition(locId, nomId, lotId, serialId)
                    ledger.postSingleLeg(commandId, ordinal++, "RECEIPT", "RECEIPT", receiptId, posId, BigDecimal.ONE, actorId, note)
                }
            } else {
                val posId = ledger.getOrCreatePosition(locId, nomId, lotId, null)
                ledger.postSingleLeg(commandId, ordinal++, "RECEIPT", "RECEIPT", receiptId, posId, received, actorId, note)
            }
            postedAny = true
        }

        if (!postedAny) {
            throw ValidationException("Нет строк с положительным принятым количеством для проведения")
        }

        dsl.update(RECEIPTS)
            .set(R_STATUS, "POSTED")
            .set(R_POSTED_AT, support.nowUtc())
            .set(R_POSTED_BY, actorId)
            .set(R_VERSION, header.version + 1L)
            .where(R_ID.eq(receiptId))
            .execute()

        support.audit(actorId, "WMS_RECEIPT_POSTED", "receipt", receiptId, mapOf("postings" to ordinal))
        return loadReceiptDto(receiptId)
    }

    @Transactional
    fun quickReceiveOrder(request: QuickReceiveOrderRequest, actorId: Long, idempotencyKey: String?): ReceiptDto =
        support.executeIdempotentWithCommandRow(
            actorId = actorId,
            operation = "WMS_RECEIPT_QUICK_RECEIVE",
            idempotencyKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/wms/receipts/quick-receive-order",
            requestBody = request,
            statusCode = 200,
            resultType = ReceiptDto::class.java
        ) { commandId ->
            val defaultLocId = support.parseId(request.locationId, "locationId")
            val createReq = CreateReceiptRequest(
                warehouseId = request.warehouseId,
                sourceType = if (request.purchaseOrderId != null) "PURCHASE_ORDER" else "OTHER",
                sourceDocumentNo = request.sourceDocumentNo,
                note = request.note,
                purchaseOrderId = request.purchaseOrderId,
                lines = request.lines.map {
                    it.copy(
                        receivedQuantity = it.receivedQuantity ?: it.expectedQuantity,
                        locationId = it.locationId ?: defaultLocId.toString()
                    )
                }
            )
            val created = createReceipt(createReq, actorId, idempotencyKey = null)
            postReceiptInternal(created.id.toLong(), created.version, request.note, actorId, commandId)
        }

    @Transactional
    fun linkReceipt(receiptId: Long, request: LinkReceiptRequest, actorId: Long): ReceiptDto {
        lockReceipt(receiptId)
        val reason = request.reason.trim()
        if (reason.isEmpty()) {
            throw ValidationException("Причина привязки обязательна")
        }
        val poId = support.parseOptionalId(request.purchaseOrderId, "purchaseOrderId")
        val deliveryId = support.parseOptionalId(request.purchaseDeliveryId, "purchaseDeliveryId")
        val docNo = request.sourceDocumentNo?.trim()?.takeIf { it.isNotEmpty() }
        if (poId == null && deliveryId == null && docNo == null) {
            throw ValidationException("Укажите заказ, поставку или номер документа-основания")
        }
        dsl.insertInto(RECEIPT_LINKS)
            .set(RLK_RECEIPT_ID, receiptId)
            .set(RLK_PO_ID, poId)
            .set(RLK_DELIVERY_ID, deliveryId)
            .set(RLK_DOC_NO, docNo)
            .set(RLK_REASON, reason)
            .set(RLK_LINKED_BY, actorId)
            .set(RLK_LINKED_AT, support.nowUtc())
            .execute()
        support.audit(actorId, "WMS_RECEIPT_LINKED", "receipt", receiptId)
        return loadReceiptDto(receiptId)
    }

    @Transactional(readOnly = true)
    fun getExpectedReceipts(purchaseOrderId: Long?): List<ExpectedReceiptLineDto> {
        var condition = R_STATUS.`in`("DRAFT", "IN_PROGRESS")
        if (purchaseOrderId != null) condition = condition.and(R_PO_ID.eq(purchaseOrderId))

        return dsl.select(
            R_ID, R_NUMBER, R_PO_ID, R_WH_ID, R_STATUS,
            RL_NOM_ID, RL_EXPECTED_QTY, RL_RECEIVED_QTY
        )
            .from(RECEIPT_LINES)
            .join(RECEIPTS).on(R_ID.eq(RL_RECEIPT_ID))
            .where(condition)
            .orderBy(R_ID.desc(), RL_LINE_NO.asc())
            .fetch()
            .map {
                val exp = it.get(RL_EXPECTED_QTY)!!
                val rec = it.get(RL_RECEIVED_QTY)!!
                val rem = (exp.subtract(rec)).max(BigDecimal.ZERO)
                ExpectedReceiptLineDto(
                    receiptId = it.get(R_ID).toString(),
                    receiptNumber = it.get(R_NUMBER)!!,
                    purchaseOrderId = it.get(R_PO_ID)?.toString(),
                    warehouseId = it.get(R_WH_ID).toString(),
                    nomenclatureId = it.get(RL_NOM_ID).toString(),
                    expectedQuantity = support.fmtQty(exp),
                    receivedQuantity = support.fmtQty(rec),
                    remainingQuantity = support.fmtQty(rem),
                    status = it.get(R_STATUS)!!
                )
            }
    }

    /**
     * F284: Non-mutating read projection. Returns existing QC record or an equivalent PENDING projection
     * per docs/rewrite/09_API_SPECIFICATION.md §13.
     */
    @Transactional(readOnly = true)
    fun getQcProjection(receiptId: Long): ReceiptQcDto {
        ensureReceiptExists(receiptId)
        val qc = dsl.selectFrom(QC).where(QC_RECEIPT_ID.eq(receiptId)).fetchOne()
        val lines = dsl.select(
            RL_ID, RL_NOM_ID, NOM_NAME, RL_RECEIVED_QTY
        )
            .from(RECEIPT_LINES)
            .join(NOMENCLATURE).on(NOM_ID.eq(RL_NOM_ID))
            .where(RL_RECEIPT_ID.eq(receiptId))
            .orderBy(RL_LINE_NO.asc())
            .fetch()

        if (qc == null) {
            return ReceiptQcDto(
                id = null,
                receiptId = receiptId.toString(),
                status = "PENDING",
                inspectorId = null,
                inspectedAt = null,
                comment = null,
                version = 0L,
                lines = lines.map {
                    ReceiptQcLineDto(
                        id = "0",
                        receiptLineId = it.get(RL_ID).toString(),
                        nomenclatureId = it.get(RL_NOM_ID).toString(),
                        nomenclatureName = it.get(NOM_NAME),
                        receivedQuantity = support.fmtQty(it.get(RL_RECEIVED_QTY)),
                        acceptedQty = "0",
                        quarantineQty = "0",
                        defectQty = "0",
                        defectReason = null
                    )
                }
            )
        }

        val qcId = qc.get(QC_ID)!!
        val qcLines = dsl.select(
            QCL_ID, QCL_RECEIPT_LINE_ID, RL_NOM_ID, NOM_NAME, RL_RECEIVED_QTY,
            QCL_ACCEPTED, QCL_QUARANTINE, QCL_DEFECT, QCL_DEFECT_REASON
        )
            .from(QC_LINES)
            .join(RECEIPT_LINES).on(RL_ID.eq(QCL_RECEIPT_LINE_ID))
            .join(NOMENCLATURE).on(NOM_ID.eq(RL_NOM_ID))
            .where(QCL_QC_ID.eq(qcId))
            .orderBy(RL_LINE_NO.asc())
            .fetch()
            .map {
                ReceiptQcLineDto(
                    id = it.get(QCL_ID).toString(),
                    receiptLineId = it.get(QCL_RECEIPT_LINE_ID).toString(),
                    nomenclatureId = it.get(RL_NOM_ID).toString(),
                    nomenclatureName = it.get(NOM_NAME),
                    receivedQuantity = support.fmtQty(it.get(RL_RECEIVED_QTY)),
                    acceptedQty = support.fmtQty(it.get(QCL_ACCEPTED)),
                    quarantineQty = support.fmtQty(it.get(QCL_QUARANTINE)),
                    defectQty = support.fmtQty(it.get(QCL_DEFECT)),
                    defectReason = it.get(QCL_DEFECT_REASON)
                )
            }

        return ReceiptQcDto(
            id = qcId.toString(),
            receiptId = receiptId.toString(),
            status = qc.get(QC_STATUS)!!,
            inspectorId = qc.get(QC_INSPECTOR_ID)?.toString(),
            inspectedAt = support.fmtTsOrNull(qc.get(QC_INSPECTED_AT)),
            comment = qc.get(QC_COMMENT),
            version = qc.get(QC_VERSION)!!,
            lines = qcLines
        )
    }

    /**
     * F285: Lazily creates/updates QC header and lines and computes status (PASSED / PARTIAL / FAILED).
     */
    @Transactional
    fun inspectQc(receiptId: Long, request: InspectReceiptQcRequest, actorId: Long): ReceiptDto? {
        throw UnsupportedOperationException("Use inspectQcResult")
    }

    @Transactional
    fun inspectQcResult(receiptId: Long, request: InspectReceiptQcRequest, actorId: Long): ReceiptQcDto {
        ensureReceiptExists(receiptId)
        if (request.lines.isEmpty()) {
            throw ValidationException("Укажите результаты контроля хотя бы для одной строки")
        }

        val existing = dsl.select(QC_ID, QC_VERSION)
            .from(QC)
            .where(QC_RECEIPT_ID.eq(receiptId))
            .forUpdate()
            .fetchOne()

        var totalAccepted = BigDecimal.ZERO
        var totalQuarantine = BigDecimal.ZERO
        var totalDefect = BigDecimal.ZERO

        data class ValidatedQcLine(
            val receiptLineId: Long,
            val accepted: BigDecimal,
            val quarantine: BigDecimal,
            val defect: BigDecimal,
            val defectReason: String?
        )

        val validated = request.lines.map { l ->
            val rlId = support.parseId(l.receiptLineId, "receiptLineId")
            val rl = dsl.select(RL_ID, RL_RECEIVED_QTY)
                .from(RECEIPT_LINES)
                .where(RL_ID.eq(rlId).and(RL_RECEIPT_ID.eq(receiptId)))
                .fetchOne()
                ?: throw NotFoundException("Строка приёмки #$rlId не найдена")

            val acc = support.parseDecimal(l.acceptedQty, "acceptedQty", allowZero = true)
            val qua = support.parseDecimal(l.quarantineQty, "quarantineQty", allowZero = true)
            val def = support.parseDecimal(l.defectQty, "defectQty", allowZero = true)
            val recQty = rl.get(RL_RECEIVED_QTY)!!
            if (acc.add(qua).add(def).compareTo(recQty) > 0) {
                throw ValidationException("Сумма (принято + карантин + брак) превышает принятое количество строки #$rlId")
            }
            totalAccepted = totalAccepted.add(acc)
            totalQuarantine = totalQuarantine.add(qua)
            totalDefect = totalDefect.add(def)
            ValidatedQcLine(rlId, acc, qua, def, l.defectReason?.trim()?.takeIf { it.isNotEmpty() })
        }

        val computedStatus = when {
            totalDefect.compareTo(BigDecimal.ZERO) == 0 && totalQuarantine.compareTo(BigDecimal.ZERO) == 0 && totalAccepted > BigDecimal.ZERO -> "PASSED"
            totalAccepted.compareTo(BigDecimal.ZERO) == 0 && (totalDefect > BigDecimal.ZERO || totalQuarantine > BigDecimal.ZERO) -> "FAILED"
            else -> "PARTIAL"
        }

        val now = support.nowUtc()
        val qcId: Long = if (existing == null) {
            dsl.insertInto(QC)
                .set(QC_RECEIPT_ID, receiptId)
                .set(QC_STATUS, computedStatus)
                .set(QC_INSPECTOR_ID, actorId)
                .set(QC_INSPECTED_AT, now)
                .set(QC_COMMENT, request.comment?.trim()?.takeIf { it.isNotEmpty() })
                .set(QC_VERSION, 0L)
                .set(QC_CREATED_BY, actorId)
                .set(QC_CREATED_AT, now)
                .returningResult(QC_ID)
                .fetchOne()!!
                .value1()!!
        } else {
            val curVersion = existing.get(QC_VERSION)!!
            if (request.version != null && request.version != curVersion) {
                throw ConflictException("Акт контроля качества изменён", code = "VERSION_CONFLICT", details = mapOf("version" to curVersion.toString()))
            }
            val id = existing.get(QC_ID)!!
            dsl.update(QC)
                .set(QC_STATUS, computedStatus)
                .set(QC_INSPECTOR_ID, actorId)
                .set(QC_INSPECTED_AT, now)
                .set(QC_COMMENT, request.comment?.trim()?.takeIf { it.isNotEmpty() })
                .set(QC_VERSION, curVersion + 1L)
                .where(QC_ID.eq(id))
                .execute()
            id
        }

        validated.forEach { vl ->
            dsl.insertInto(QC_LINES)
                .set(QCL_QC_ID, qcId)
                .set(QCL_RECEIPT_LINE_ID, vl.receiptLineId)
                .set(QCL_ACCEPTED, vl.accepted)
                .set(QCL_QUARANTINE, vl.quarantine)
                .set(QCL_DEFECT, vl.defect)
                .set(QCL_DEFECT_REASON, vl.defectReason)
                .onConflict(QCL_QC_ID, QCL_RECEIPT_LINE_ID)
                .doUpdate()
                .set(QCL_ACCEPTED, vl.accepted)
                .set(QCL_QUARANTINE, vl.quarantine)
                .set(QCL_DEFECT, vl.defect)
                .set(QCL_DEFECT_REASON, vl.defectReason)
                .execute()
        }

        support.audit(actorId, "WMS_RECEIPT_QC_INSPECTED", "receipt_qc", qcId, mapOf("receiptId" to receiptId, "status" to computedStatus))
        return getQcProjection(receiptId)
    }

    private fun getOrCreateLot(
        nomenclatureId: Long,
        lotNumber: String,
        mfgDate: LocalDate?,
        expiryDate: LocalDate?,
        actorId: Long
    ): Long {
        val existing = dsl.select(LOT_ID)
            .from(LOTS)
            .where(LOT_NOM_ID.eq(nomenclatureId).and(LOT_NUMBER.eq(lotNumber)))
            .fetchOne()
            ?.value1()
        if (existing != null) return existing
        return dsl.insertInto(LOTS)
            .set(LOT_NOM_ID, nomenclatureId)
            .set(LOT_NUMBER, lotNumber)
            .set(LOT_MFG_DATE, mfgDate)
            .set(LOT_EXPIRY_DATE, expiryDate)
            .set(LOT_CREATED_AT, support.nowUtc())
            .set(LOT_CREATED_BY, actorId)
            .returningResult(LOT_ID)
            .fetchOne()!!
            .value1()!!
    }

    private fun attachSerials(
        lineId: Long,
        nomenclatureId: Long,
        lotId: Long?,
        serialNumbers: List<String>,
        actorId: Long
    ) {
        serialNumbers.map { it.trim() }.filter { it.isNotEmpty() }.distinct().forEach { sn ->
            val existing = dsl.select(SER_ID)
                .from(SERIALS)
                .where(SER_NOM_ID.eq(nomenclatureId).and(SER_NUMBER.eq(sn)))
                .fetchOne()
                ?.value1()
            val serialId = existing ?: dsl.insertInto(SERIALS)
                .set(SER_NOM_ID, nomenclatureId)
                .set(SER_LOT_ID, lotId)
                .set(SER_NUMBER, sn)
                .set(SER_CREATED_AT, support.nowUtc())
                .set(SER_CREATED_BY, actorId)
                .returningResult(SER_ID)
                .fetchOne()!!
                .value1()!!
            dsl.insertInto(RECEIPT_LINE_SERIALS)
                .set(RLS_LINE_ID, lineId)
                .set(RLS_SERIAL_ID, serialId)
                .onConflictDoNothing()
                .execute()
        }
    }

    private fun computeDiscrepancy(expected: BigDecimal, received: BigDecimal): Pair<BigDecimal?, String?> {
        val diff = received.subtract(expected)
        return when {
            diff < BigDecimal.ZERO -> diff.abs() to "SHORTAGE"
            diff > BigDecimal.ZERO -> diff to "SURPLUS"
            else -> null to null
        }
    }

    private data class LockedReceipt(val id: Long, val status: String, val version: Long)

    private fun lockReceipt(id: Long): LockedReceipt {
        val row = dsl.select(R_ID, R_STATUS, R_VERSION)
            .from(RECEIPTS)
            .where(R_ID.eq(id))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Приёмка #$id не найдена")
        return LockedReceipt(row.get(R_ID)!!, row.get(R_STATUS)!!, row.get(R_VERSION)!!)
    }

    private fun ensureReceiptExists(id: Long) {
        if (!dsl.fetchExists(dsl.selectOne().from(RECEIPTS).where(R_ID.eq(id)))) {
            throw NotFoundException("Приёмка #$id не найдена")
        }
    }

    private fun checkVersion(actual: Long, expected: Long) {
        if (actual != expected) {
            throw ConflictException("Документ приёмки изменён", code = "VERSION_CONFLICT", details = mapOf("version" to actual.toString()))
        }
    }

    private fun loadReceiptDto(receiptId: Long): ReceiptDto {
        val r = dsl.selectFrom(RECEIPTS).where(R_ID.eq(receiptId)).fetchOne()
            ?: throw NotFoundException("Приёмка #$receiptId не найдена")

        val lines = dsl.select(
            RL_ID, RL_LINE_NO, RL_NOM_ID, NOM_CODE, NOM_NAME,
            RL_EXPECTED_QTY, RL_RECEIVED_QTY, RL_LOT_ID, LOT_NUMBER,
            RL_LOCATION_ID, LOC_CODE, RL_DISC_QTY, RL_DISC_KIND, RL_DISC_REASON, RL_NOTE
        )
            .from(RECEIPT_LINES)
            .join(NOMENCLATURE).on(NOM_ID.eq(RL_NOM_ID))
            .leftJoin(LOTS).on(LOT_ID.eq(RL_LOT_ID))
            .leftJoin(LOCATIONS).on(LOC_ID.eq(RL_LOCATION_ID))
            .where(RL_RECEIPT_ID.eq(receiptId))
            .orderBy(RL_LINE_NO.asc())
            .fetch()
            .map { line ->
                val lid = line.get(RL_ID)!!
                val serialIds = dsl.select(RLS_SERIAL_ID)
                    .from(RECEIPT_LINE_SERIALS)
                    .where(RLS_LINE_ID.eq(lid))
                    .orderBy(RLS_SERIAL_ID.asc())
                    .fetch()
                    .map { it.value1().toString() }
                ReceiptLineDto(
                    id = lid.toString(),
                    lineNo = line.get(RL_LINE_NO)!!,
                    nomenclatureId = line.get(RL_NOM_ID).toString(),
                    nomenclatureCode = line.get(NOM_CODE),
                    nomenclatureName = line.get(NOM_NAME),
                    expectedQuantity = support.fmtQty(line.get(RL_EXPECTED_QTY)),
                    receivedQuantity = support.fmtQty(line.get(RL_RECEIVED_QTY)),
                    lotId = line.get(RL_LOT_ID)?.toString(),
                    lotNumber = line.get(LOT_NUMBER),
                    locationId = line.get(RL_LOCATION_ID)?.toString(),
                    locationCode = line.get(LOC_CODE),
                    discrepancyQuantity = line.get(RL_DISC_QTY)?.let { support.fmtQty(it) },
                    discrepancyKind = line.get(RL_DISC_KIND),
                    discrepancyReason = line.get(RL_DISC_REASON),
                    serialIds = serialIds,
                    note = line.get(RL_NOTE)
                )
            }

        val links = dsl.select(RLK_ID, RLK_PO_ID, RLK_DELIVERY_ID, RLK_DOC_NO, RLK_REASON, RLK_LINKED_BY, RLK_LINKED_AT)
            .from(RECEIPT_LINKS)
            .where(RLK_RECEIPT_ID.eq(receiptId))
            .orderBy(RLK_ID.asc())
            .fetch()
            .map {
                ReceiptLinkDto(
                    id = it.get(RLK_ID).toString(),
                    purchaseOrderId = it.get(RLK_PO_ID)?.toString(),
                    purchaseDeliveryId = it.get(RLK_DELIVERY_ID)?.toString(),
                    sourceDocumentNo = it.get(RLK_DOC_NO),
                    reason = it.get(RLK_REASON)!!,
                    linkedBy = it.get(RLK_LINKED_BY).toString(),
                    linkedAt = support.fmtTs(it.get(RLK_LINKED_AT))
                )
            }

        return ReceiptDto(
            id = r.get(R_ID).toString(),
            number = r.get(R_NUMBER)!!,
            sourceType = r.get(R_SOURCE_TYPE)!!,
            sourceRef = r.get(R_SOURCE_REF),
            sourceDocumentNo = r.get(R_SOURCE_DOC_NO),
            sourceDocumentDate = r.get(R_SOURCE_DOC_DATE)?.toString(),
            warehouseId = r.get(R_WH_ID).toString(),
            status = r.get(R_STATUS)!!,
            expectedAt = support.fmtTsOrNull(r.get(R_EXPECTED_AT)),
            note = r.get(R_NOTE),
            postedAt = support.fmtTsOrNull(r.get(R_POSTED_AT)),
            postedBy = r.get(R_POSTED_BY)?.toString(),
            createdAt = support.fmtTs(r.get(R_CREATED_AT)),
            createdBy = r.get(R_CREATED_BY).toString(),
            version = r.get(R_VERSION)!!,
            purchaseOrderId = r.get(R_PO_ID)?.toString(),
            purchaseDeliveryId = r.get(R_DELIVERY_ID)?.toString(),
            lines = lines,
            links = links
        )
    }

    companion object {
        private val VALID_SOURCE_TYPES = setOf(
            "PURCHASE_ORDER", "INVOICE", "DELIVERY_NOTE", "RETURN", "TRANSFER", "INITIAL_STOCK", "OTHER"
        )

        private val RECEIPTS = DSL.table(DSL.name("wms", "receipts"))
        private val R_ID = DSL.field(DSL.name("wms", "receipts", "id"), Long::class.javaObjectType)
        private val R_NUMBER = DSL.field(DSL.name("wms", "receipts", "number"), String::class.java)
        private val R_SOURCE_TYPE = DSL.field(DSL.name("wms", "receipts", "source_type"), String::class.java)
        private val R_SOURCE_REF = DSL.field(DSL.name("wms", "receipts", "source_ref"), String::class.java)
        private val R_SOURCE_DOC_NO = DSL.field(DSL.name("wms", "receipts", "source_document_no"), String::class.java)
        private val R_SOURCE_DOC_DATE = DSL.field(DSL.name("wms", "receipts", "source_document_date"), LocalDate::class.java)
        private val R_WH_ID = DSL.field(DSL.name("wms", "receipts", "warehouse_id"), Long::class.javaObjectType)
        private val R_STATUS = DSL.field(DSL.name("wms", "receipts", "status"), String::class.java)
        private val R_EXPECTED_AT = DSL.field(DSL.name("wms", "receipts", "expected_at"), OffsetDateTime::class.java)
        private val R_NOTE = DSL.field(DSL.name("wms", "receipts", "note"), String::class.java)
        private val R_POSTED_AT = DSL.field(DSL.name("wms", "receipts", "posted_at"), OffsetDateTime::class.java)
        private val R_POSTED_BY = DSL.field(DSL.name("wms", "receipts", "posted_by"), Long::class.javaObjectType)
        private val R_CREATED_AT = DSL.field(DSL.name("wms", "receipts", "created_at"), OffsetDateTime::class.java)
        private val R_CREATED_BY = DSL.field(DSL.name("wms", "receipts", "created_by"), Long::class.javaObjectType)
        private val R_VERSION = DSL.field(DSL.name("wms", "receipts", "version"), Long::class.javaObjectType)
        private val R_PO_ID = DSL.field(DSL.name("wms", "receipts", "purchase_order_id"), Long::class.javaObjectType)
        private val R_DELIVERY_ID = DSL.field(DSL.name("wms", "receipts", "purchase_delivery_id"), Long::class.javaObjectType)

        private val RECEIPT_LINES = DSL.table(DSL.name("wms", "receipt_lines"))
        private val RL_ID = DSL.field(DSL.name("wms", "receipt_lines", "id"), Long::class.javaObjectType)
        private val RL_RECEIPT_ID = DSL.field(DSL.name("wms", "receipt_lines", "receipt_id"), Long::class.javaObjectType)
        private val RL_LINE_NO = DSL.field(DSL.name("wms", "receipt_lines", "line_no"), Int::class.javaObjectType)
        private val RL_NOM_ID = DSL.field(DSL.name("wms", "receipt_lines", "nomenclature_id"), Long::class.javaObjectType)
        private val RL_EXPECTED_QTY = DSL.field(DSL.name("wms", "receipt_lines", "expected_quantity"), BigDecimal::class.java)
        private val RL_RECEIVED_QTY = DSL.field(DSL.name("wms", "receipt_lines", "received_quantity"), BigDecimal::class.java)
        private val RL_LOT_ID = DSL.field(DSL.name("wms", "receipt_lines", "lot_id"), Long::class.javaObjectType)
        private val RL_LOCATION_ID = DSL.field(DSL.name("wms", "receipt_lines", "location_id"), Long::class.javaObjectType)
        private val RL_NOTE = DSL.field(DSL.name("wms", "receipt_lines", "note"), String::class.java)
        private val RL_DISC_QTY = DSL.field(DSL.name("wms", "receipt_lines", "discrepancy_quantity"), BigDecimal::class.java)
        private val RL_DISC_KIND = DSL.field(DSL.name("wms", "receipt_lines", "discrepancy_kind"), String::class.java)
        private val RL_DISC_REASON = DSL.field(DSL.name("wms", "receipt_lines", "discrepancy_reason"), String::class.java)

        private val RECEIPT_LINE_SERIALS = DSL.table(DSL.name("wms", "receipt_line_serials"))
        private val RLS_LINE_ID = DSL.field(DSL.name("receipt_line_id"), Long::class.javaObjectType)
        private val RLS_SERIAL_ID = DSL.field(DSL.name("serial_id"), Long::class.javaObjectType)

        private val RECEIPT_LINKS = DSL.table(DSL.name("wms", "receipt_links"))
        private val RLK_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val RLK_RECEIPT_ID = DSL.field(DSL.name("receipt_id"), Long::class.javaObjectType)
        private val RLK_PO_ID = DSL.field(DSL.name("purchase_order_id"), Long::class.javaObjectType)
        private val RLK_DELIVERY_ID = DSL.field(DSL.name("purchase_delivery_id"), Long::class.javaObjectType)
        private val RLK_DOC_NO = DSL.field(DSL.name("source_document_no"), String::class.java)
        private val RLK_REASON = DSL.field(DSL.name("reason"), String::class.java)
        private val RLK_LINKED_BY = DSL.field(DSL.name("linked_by"), Long::class.javaObjectType)
        private val RLK_LINKED_AT = DSL.field(DSL.name("linked_at"), OffsetDateTime::class.java)

        private val QC = DSL.table(DSL.name("wms", "wms_receipt_qc"))
        private val QC_ID = DSL.field(DSL.name("wms", "wms_receipt_qc", "id"), Long::class.javaObjectType)
        private val QC_RECEIPT_ID = DSL.field(DSL.name("wms", "wms_receipt_qc", "receipt_id"), Long::class.javaObjectType)
        private val QC_STATUS = DSL.field(DSL.name("wms", "wms_receipt_qc", "status"), String::class.java)
        private val QC_INSPECTOR_ID = DSL.field(DSL.name("wms", "wms_receipt_qc", "inspector_id"), Long::class.javaObjectType)
        private val QC_INSPECTED_AT = DSL.field(DSL.name("wms", "wms_receipt_qc", "inspected_at"), OffsetDateTime::class.java)
        private val QC_COMMENT = DSL.field(DSL.name("wms", "wms_receipt_qc", "comment"), String::class.java)
        private val QC_VERSION = DSL.field(DSL.name("wms", "wms_receipt_qc", "version"), Long::class.javaObjectType)
        private val QC_CREATED_BY = DSL.field(DSL.name("wms", "wms_receipt_qc", "created_by"), Long::class.javaObjectType)
        private val QC_CREATED_AT = DSL.field(DSL.name("wms", "wms_receipt_qc", "created_at"), OffsetDateTime::class.java)

        private val QC_LINES = DSL.table(DSL.name("wms", "wms_receipt_qc_lines"))
        private val QCL_ID = DSL.field(DSL.name("wms", "wms_receipt_qc_lines", "id"), Long::class.javaObjectType)
        private val QCL_QC_ID = DSL.field(DSL.name("wms", "wms_receipt_qc_lines", "qc_id"), Long::class.javaObjectType)
        private val QCL_RECEIPT_LINE_ID = DSL.field(DSL.name("wms", "wms_receipt_qc_lines", "receipt_line_id"), Long::class.javaObjectType)
        private val QCL_ACCEPTED = DSL.field(DSL.name("wms", "wms_receipt_qc_lines", "accepted_qty"), BigDecimal::class.java)
        private val QCL_QUARANTINE = DSL.field(DSL.name("wms", "wms_receipt_qc_lines", "quarantine_qty"), BigDecimal::class.java)
        private val QCL_DEFECT = DSL.field(DSL.name("wms", "wms_receipt_qc_lines", "defect_qty"), BigDecimal::class.java)
        private val QCL_DEFECT_REASON = DSL.field(DSL.name("wms", "wms_receipt_qc_lines", "defect_reason"), String::class.java)

        private val LOTS = DSL.table(DSL.name("wms", "lots"))
        private val LOT_ID = DSL.field(DSL.name("wms", "lots", "id"), Long::class.javaObjectType)
        private val LOT_NOM_ID = DSL.field(DSL.name("wms", "lots", "nomenclature_id"), Long::class.javaObjectType)
        private val LOT_NUMBER = DSL.field(DSL.name("wms", "lots", "lot_number"), String::class.java)
        private val LOT_MFG_DATE = DSL.field(DSL.name("wms", "lots", "manufacture_date"), LocalDate::class.java)
        private val LOT_EXPIRY_DATE = DSL.field(DSL.name("wms", "lots", "expiry_date"), LocalDate::class.java)
        private val LOT_CREATED_AT = DSL.field(DSL.name("wms", "lots", "created_at"), OffsetDateTime::class.java)
        private val LOT_CREATED_BY = DSL.field(DSL.name("wms", "lots", "created_by"), Long::class.javaObjectType)

        private val SERIALS = DSL.table(DSL.name("wms", "serial_items"))
        private val SER_ID = DSL.field(DSL.name("wms", "serial_items", "id"), Long::class.javaObjectType)
        private val SER_NOM_ID = DSL.field(DSL.name("wms", "serial_items", "nomenclature_id"), Long::class.javaObjectType)
        private val SER_LOT_ID = DSL.field(DSL.name("wms", "serial_items", "lot_id"), Long::class.javaObjectType)
        private val SER_NUMBER = DSL.field(DSL.name("wms", "serial_items", "serial_number"), String::class.java)
        private val SER_CREATED_AT = DSL.field(DSL.name("wms", "serial_items", "created_at"), OffsetDateTime::class.java)
        private val SER_CREATED_BY = DSL.field(DSL.name("wms", "serial_items", "created_by"), Long::class.javaObjectType)

        private val LOCATIONS = DSL.table(DSL.name("wms", "storage_locations"))
        private val LOC_ID = DSL.field(DSL.name("wms", "storage_locations", "id"), Long::class.javaObjectType)
        private val LOC_CODE = DSL.field(DSL.name("wms", "storage_locations", "code"), String::class.java)

        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("catalog", "nomenclature", "code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("catalog", "nomenclature", "name"), String::class.java)
    }
}
