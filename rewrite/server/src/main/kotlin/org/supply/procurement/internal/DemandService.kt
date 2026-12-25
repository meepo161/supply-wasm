package org.supply.procurement.internal

import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.api.PageResponse
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import org.supply.procurement.api.DemandCancelRequest
import org.supply.procurement.api.DemandCoverageDto
import org.supply.procurement.api.DemandCreateRequest
import org.supply.procurement.api.DemandDto
import org.supply.procurement.api.DemandFromBomRequest
import org.supply.procurement.api.DemandLineCoverageDto
import org.supply.procurement.api.DemandLineCreateRequest
import org.supply.procurement.api.DemandLineDto
import org.supply.procurement.api.DemandMarkPaidRequest
import org.supply.procurement.api.DemandMergeRequest
import org.supply.procurement.api.DemandPlaceOrderRequest
import org.supply.procurement.api.DemandReserveStockRequest
import org.supply.procurement.api.DemandReserveStockResponse
import org.supply.procurement.api.DemandVersionRequest
import org.supply.procurement.api.ProcurementPlanItemDto
import org.supply.procurement.api.ProjectDemandSummaryLineDto
import org.supply.procurement.api.ProjectDemandsResponse
import org.supply.procurement.api.PurchaseOrderCreateRequest
import org.supply.procurement.api.PurchaseOrderDto
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.OffsetDateTime

@Service
class DemandService(
    private val dsl: DSLContext,
    private val support: ProcurementSupport,
    private val purchaseOrderService: PurchaseOrderService
) {

    fun list(
        projectIdRaw: String?,
        status: String?,
        search: String?,
        limitRaw: Int,
        cursor: String?
    ): PageResponse<DemandDto> {
        val limit = support.normalizeLimit(limitRaw)
        val afterId = support.decodeCursor(cursor)
        val projectId = support.parseOptionalId(projectIdRaw, "projectId")

        var cond = DSL.noCondition()
        if (projectId != null) cond = cond.and(D_PROJECT_ID.eq(projectId))
        if (!status.isNullOrBlank()) cond = cond.and(D_STATUS.eq(status.trim().uppercase()))
        if (!search.isNullOrBlank()) {
            val pat = "%${search.trim().lowercase()}%"
            cond = cond.and(DSL.lower(D_NUMBER).like(pat).or(DSL.lower(D_TITLE).like(pat)))
        }
        if (afterId != null) cond = cond.and(D_ID.lt(afterId))

        val rows = dsl.select(
            D_ID, D_NUMBER, D_PROJECT_ID, D_BOM_REV_ID, D_SOURCE_TYPE, D_TITLE, D_NOTES,
            D_REQUIRED_DATE, D_STATUS, D_IS_PAID, D_PAID_AT, D_PAYMENT_REF, D_APPROVED_AT,
            D_CANCEL_REASON, D_CREATED_BY, D_CREATED_AT, D_UPDATED_AT, D_VERSION
        )
            .from(DEMANDS)
            .where(cond)
            .orderBy(D_ID.desc())
            .limit(limit + 1)
            .fetch()

        val hasMore = rows.size > limit
        val pageRows = if (hasMore) rows.take(limit) else rows
        val items = pageRows.map { r -> mapDemandHeader(r, emptyList()) }
        val nextCursor = if (hasMore) support.encodeCursor(pageRows.last().get(D_ID)) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    fun get(idRaw: String): DemandDto {
        val id = support.parseId(idRaw)
        return loadDemand(id)
    }

    @Transactional
    fun create(
        request: DemandCreateRequest,
        idempotencyKey: String?,
        actor: SubjectPrincipal,
        traceId: String
    ): DemandDto = support.executeIdempotent(
        actorId = actor.userId,
        operation = "procurement.demands.create",
        clientKey = idempotencyKey,
        method = "POST",
        path = "/api/v1/demands",
        body = request,
        status = 201,
        responseType = DemandDto::class.java
    ) {
        if (request.lines.isEmpty()) {
            throw ValidationException("Потребность должна содержать хотя бы одну строку")
        }
        val projectId = support.parseOptionalId(request.projectId, "projectId")
        val title = support.requireNonBlank(request.title, "title")
        val number = request.number?.trim()?.takeIf { it.isNotEmpty() } ?: support.generateNumber("DM")
        val requiredDate = support.parseOptionalDate(request.requiredDate, "requiredDate")
        val now = support.nowUtc()

        val demandId = dsl.insertInto(DEMANDS)
            .set(D_NUMBER, number)
            .set(D_PROJECT_ID, projectId)
            .set(D_SOURCE_TYPE, "MANUAL")
            .set(D_TITLE, title)
            .set(D_NOTES, request.notes?.trim())
            .set(D_REQUIRED_DATE, requiredDate)
            .set(D_STATUS, "DRAFT")
            .set(D_CREATED_BY, actor.userId)
            .set(D_CREATED_AT, now)
            .set(D_UPDATED_AT, now)
            .set(D_VERSION, 0L)
            .returning(D_ID)
            .fetchOne()!!.get(D_ID)

        insertLines(demandId, request.lines)
        recordHistory(demandId, "CREATED", null, "DRAFT", null, actor.userId, now)
        support.audit(actor.userId, "DEMAND_CREATED", "demand", demandId, traceId, mapOf("number" to number))
        loadDemand(demandId)
    }

    @Transactional
    fun createFromBom(
        request: DemandFromBomRequest,
        idempotencyKey: String?,
        actor: SubjectPrincipal,
        traceId: String
    ): DemandDto = support.executeIdempotent(
        actorId = actor.userId,
        operation = "procurement.demands.from_bom",
        clientKey = idempotencyKey,
        method = "POST",
        path = "/api/v1/demands/from-bom",
        body = request,
        status = 201,
        responseType = DemandDto::class.java
    ) {
        val bomRevId = support.parseId(request.bomRevisionId, "bomRevisionId")
        val projectId = support.parseOptionalId(request.projectId, "projectId")
        val multiplier = if (request.multiplier.isBlank()) BigDecimal.ONE else support.parsePositiveDecimal(request.multiplier, "multiplier")

        val revRow = dsl.select(BOM_REV_ID, BOM_REV_STATUS, BOM_REV_NUMBER)
            .from(BOM_REVISIONS)
            .where(BOM_REV_ID.eq(bomRevId))
            .fetchOne()
            ?: throw NotFoundException("Ревизия BOM не найдена")

        val revStatus = revRow.get(BOM_REV_STATUS)
        if (revStatus !in setOf("APPROVED", "ACTIVE")) {
            throw ConflictException(
                "Потребность можно создать только из APPROVED или ACTIVE ревизии BOM",
                code = "INVALID_BOM_REVISION_STATUS"
            )
        }

        val bomLines = dsl.select(BL_ID, BL_PARENT_ID, BL_SUBSTITUTE_OF_ID, BL_NOM_ID, BL_QTY, BL_NORM, BL_LOSS_PCT, BL_UNIT)
            .from(BOM_LINES)
            .where(BL_REV_ID.eq(bomRevId))
            .orderBy(BL_ID.asc())
            .fetch()

        val exploded = explodeBom(bomLines, multiplier)
        if (exploded.isEmpty()) {
            throw ValidationException("Результат разузлования BOM пуст", code = "EMPTY_BOM_EXPLOSION")
        }

        val number = request.number?.trim()?.takeIf { it.isNotEmpty() } ?: support.generateNumber("DM")
        val title = request.title?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Потребность по BOM рев. ${revRow.get(BOM_REV_NUMBER)}"
        val requiredDate = support.parseOptionalDate(request.requiredDate, "requiredDate")
        val now = support.nowUtc()

        val demandId = dsl.insertInto(DEMANDS)
            .set(D_NUMBER, number)
            .set(D_PROJECT_ID, projectId)
            .set(D_BOM_REV_ID, bomRevId)
            .set(D_SOURCE_TYPE, "BOM_EXPLOSION")
            .set(D_TITLE, title)
            .set(D_NOTES, request.notes?.trim())
            .set(D_REQUIRED_DATE, requiredDate)
            .set(D_STATUS, "DRAFT")
            .set(D_CREATED_BY, actor.userId)
            .set(D_CREATED_AT, now)
            .set(D_UPDATED_AT, now)
            .set(D_VERSION, 0L)
            .returning(D_ID)
            .fetchOne()!!.get(D_ID)

        insertLines(demandId, exploded)
        recordHistory(demandId, "CREATED_FROM_BOM", null, "DRAFT", "bomRevisionId=$bomRevId", actor.userId, now)
        support.audit(actor.userId, "DEMAND_CREATED_FROM_BOM", "demand", demandId, traceId, mapOf("bomRevisionId" to bomRevId.toString()))
        loadDemand(demandId)
    }

    @Transactional
    fun submit(idRaw: String, request: DemandVersionRequest, actor: SubjectPrincipal, traceId: String): DemandDto {
        val id = support.parseId(idRaw)
        val version = support.parseVersion(request.version)
        val demand = loadDemand(id)
        if (demand.status != "DRAFT") {
            throw ConflictException("Отправить на согласование можно только DRAFT потребность", code = "INVALID_STATUS")
        }
        if (demand.lines.isEmpty()) {
            throw ValidationException("Нельзя отправить пустую потребность на согласование")
        }
        updateStatusWithVersion(id, version, "DRAFT", "PENDING_APPROVAL", actor.userId, "SUBMITTED", request.comment)
        support.audit(actor.userId, "DEMAND_SUBMITTED", "demand", id, traceId)
        return loadDemand(id)
    }

    @Transactional
    fun approve(idRaw: String, request: DemandVersionRequest, actor: SubjectPrincipal, traceId: String): DemandDto {
        val id = support.parseId(idRaw)
        val version = support.parseVersion(request.version)
        val demand = loadDemand(id)
        if (demand.status !in setOf("DRAFT", "PENDING_APPROVAL")) {
            throw ConflictException("Невозможно утвердить потребность в статусе ${demand.status}", code = "INVALID_STATUS")
        }
        if (demand.lines.isEmpty()) {
            throw ValidationException("Нельзя утвердить пустую потребность")
        }
        val now = support.nowUtc()
        val updated = dsl.update(DEMANDS)
            .set(D_STATUS, "APPROVED")
            .set(D_APPROVED_BY, actor.userId)
            .set(D_APPROVED_AT, now)
            .set(D_UPDATED_AT, now)
            .set(D_VERSION, D_VERSION.plus(1))
            .where(D_ID.eq(id).and(D_VERSION.eq(version)))
            .execute()
        if (updated == 0) {
            throw ConflictException("Документ изменён другим пользователем", code = "VERSION_CONFLICT")
        }
        recordHistory(id, "APPROVED", demand.status, "APPROVED", request.comment, actor.userId, now)
        support.audit(actor.userId, "DEMAND_APPROVED", "demand", id, traceId)
        return loadDemand(id)
    }

    @Transactional
    fun cancel(idRaw: String, request: DemandCancelRequest, actor: SubjectPrincipal, traceId: String): DemandDto {
        val id = support.parseId(idRaw)
        val version = support.parseVersion(request.version)
        val reason = support.requireNonBlank(request.reason, "reason", "Для отмены обязательна причина")
        val demand = loadDemand(id)
        if (demand.status in setOf("COVERED", "CANCELLED")) {
            throw ConflictException("Невозможно отменить потребность в статусе ${demand.status}", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val updated = dsl.update(DEMANDS)
            .set(D_STATUS, "CANCELLED")
            .set(D_CANCEL_REASON, reason)
            .set(D_CANCELLED_BY, actor.userId)
            .set(D_CANCELLED_AT, now)
            .set(D_UPDATED_AT, now)
            .set(D_VERSION, D_VERSION.plus(1))
            .where(D_ID.eq(id).and(D_VERSION.eq(version)))
            .execute()
        if (updated == 0) {
            throw ConflictException("Документ изменён другим пользователем", code = "VERSION_CONFLICT")
        }
        recordHistory(id, "CANCELLED", demand.status, "CANCELLED", reason, actor.userId, now)
        support.audit(actor.userId, "DEMAND_CANCELLED", "demand", id, traceId, mapOf("reason" to reason))
        return loadDemand(id)
    }

    @Transactional
    fun markPaid(idRaw: String, request: DemandMarkPaidRequest, actor: SubjectPrincipal, traceId: String): DemandDto {
        val id = support.parseId(idRaw)
        val version = support.parseVersion(request.version)
        val demand = loadDemand(id)
        if (demand.status == "CANCELLED") {
            throw ConflictException("Нельзя отметить оплату для отменённой потребности", code = "INVALID_STATUS")
        }
        val now = support.nowUtc()
        val updated = dsl.update(DEMANDS)
            .set(D_IS_PAID, true)
            .set(D_PAID_AT, now)
            .set(D_PAID_BY, actor.userId)
            .set(D_PAYMENT_REF, request.paymentRef?.trim())
            .set(D_UPDATED_AT, now)
            .set(D_VERSION, D_VERSION.plus(1))
            .where(D_ID.eq(id).and(D_VERSION.eq(version)))
            .execute()
        if (updated == 0) {
            throw ConflictException("Документ изменён другим пользователем", code = "VERSION_CONFLICT")
        }
        recordHistory(id, "MARKED_PAID", demand.status, demand.status, request.comment ?: request.paymentRef, actor.userId, now)
        support.audit(actor.userId, "DEMAND_MARKED_PAID", "demand", id, traceId)
        return loadDemand(id)
    }

    fun getCoverage(idRaw: String): DemandCoverageDto {
        val id = support.parseId(idRaw)
        val demand = loadDemand(id)
        val nomIds = demand.lines.map { it.nomenclatureId.toLong() }.distinct()
        val availableByNom = fetchAvailableForIssueByNomenclature(nomIds)

        val lineCoverages = demand.lines.map { line ->
            val req = line.quantity.toBigDecimal()
            val reserved = line.stockReservedQty.toBigDecimal()
            val receiptCov = line.receiptCoveredQty.toBigDecimal()
            val covered = req.min(reserved.add(receiptCov))
            val openDeficit = BigDecimal.ZERO.max(req.subtract(covered))
            val available = availableByNom[line.nomenclatureId.toLong()] ?: BigDecimal.ZERO
            val previewDeficit = BigDecimal.ZERO.max(req.subtract(available))
            DemandLineCoverageDto(
                lineId = line.id,
                nomenclatureId = line.nomenclatureId,
                requiredQty = support.formatDecimal(req)!!,
                availableStockQty = support.formatDecimal(available)!!,
                previewDeficitQty = support.formatDecimal(previewDeficit)!!,
                stockReservedQty = support.formatDecimal(reserved)!!,
                receiptCoveredQty = support.formatDecimal(receiptCov)!!,
                coveredQty = support.formatDecimal(covered)!!,
                openDeficitQty = support.formatDecimal(openDeficit)!!,
                fullyCovered = openDeficit.compareTo(BigDecimal.ZERO) == 0
            )
        }
        val fullyCovered = lineCoverages.isNotEmpty() && lineCoverages.all { it.fullyCovered }
        return DemandCoverageDto(demandId = demand.id, fullyCovered = fullyCovered, lines = lineCoverages)
    }

    @Transactional
    fun reserveStock(
        demandIdRaw: String,
        lineIdRaw: String,
        request: DemandReserveStockRequest,
        actor: SubjectPrincipal,
        traceId: String
    ): DemandReserveStockResponse {
        val demandId = support.parseId(demandIdRaw, "demandId")
        val lineId = support.parseId(lineIdRaw, "lineId")
        val warehouseId = support.parseId(request.warehouseId, "warehouseId")

        val demandRow = dsl.select(D_ID, D_STATUS)
            .from(DEMANDS)
            .where(D_ID.eq(demandId))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Потребность не найдена")

        if (demandRow.get(D_STATUS) == "CANCELLED") {
            throw ConflictException("Нельзя резервировать товар под отменённую потребность", code = "DEMAND_CANCELLED")
        }

        val lineRow = dsl.select(DL_ID, DL_DEMAND_ID, DL_NOM_ID, DL_QTY, DL_STOCK_RESERVED_QTY, DL_RECEIPT_COVERED_QTY)
            .from(DEMAND_LINES)
            .where(DL_ID.eq(lineId).and(DL_DEMAND_ID.eq(demandId)))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Строка потребности не найдена или не принадлежит этой потребности")

        val required = lineRow.get(DL_QTY)
        val alreadyReserved = lineRow.get(DL_STOCK_RESERVED_QTY)
        val receiptCovered = lineRow.get(DL_RECEIPT_COVERED_QTY)
        val openDeficit = BigDecimal.ZERO.max(required.subtract(required.min(alreadyReserved.add(receiptCovered))))
        if (openDeficit.compareTo(BigDecimal.ZERO) == 0) {
            throw ConflictException("Строка уже полностью покрыта", code = "ALREADY_COVERED")
        }

        val targetQty = if (request.quantity.isNullOrBlank()) {
            openDeficit
        } else {
            val explicit = support.parsePositiveDecimal(request.quantity, "quantity")
            if (explicit > openDeficit) {
                throw ValidationException("Запрошенное количество превышает открытый дефицит строки")
            }
            explicit
        }

        val nomId = lineRow.get(DL_NOM_ID)
        // Lock eligible balance rows in deterministic order (exclude QUARANTINE, DEFECT, TEMPORARY)
        val candidateBalances = dsl.select(
            BAL_POSITION_ID, BAL_PHYSICAL_QTY, BAL_RESERVED_QTY,
            POS_LOCATION_ID, POS_LOT_ID, POS_SERIAL_ID
        )
            .from(WMS_BALANCE)
            .join(WMS_POSITION).on(POS_ID.eq(BAL_POSITION_ID))
            .join(WMS_LOCATIONS).on(LOC_ID.eq(POS_LOCATION_ID))
            .where(
                POS_WAREHOUSE_ID.eq(warehouseId)
                    .and(POS_NOM_ID.eq(nomId))
                    .and(LOC_IS_ACTIVE.eq(true))
                    .and(LOC_PURPOSE.notIn("QUARANTINE", "DEFECT", "TEMPORARY"))
                    .and(BAL_PHYSICAL_QTY.gt(BAL_RESERVED_QTY))
            )
            .orderBy(BAL_POSITION_ID.asc())
            .forUpdate()
            .fetch()

        val totalFree = candidateBalances.fold(BigDecimal.ZERO) { acc, r ->
            acc.add(BigDecimal.ZERO.max(r.get(BAL_PHYSICAL_QTY).subtract(r.get(BAL_RESERVED_QTY))))
        }
        if (totalFree < targetQty) {
            throw ConflictException(
                "Недостаточно свободного доступного остатка на складе",
                code = "INSUFFICIENT_STOCK",
                details = mapOf("requested" to targetQty.toPlainString(), "available" to totalFree.toPlainString())
            )
        }

        val now = support.nowUtc()
        val resId = dsl.insertInto(WMS_RESERVATIONS)
            .set(RES_NUMBER, support.generateNumber("RSV"))
            .set(RES_WAREHOUSE_ID, warehouseId)
            .set(RES_NOM_ID, nomId)
            .set(RES_REQUESTED_QTY, targetQty)
            .set(RES_FULFILLED_QTY, BigDecimal.ZERO)
            .set(RES_STATUS, "ACTIVE")
            .set(RES_PURPOSE_TYPE, "DEMAND")
            .set(RES_PURPOSE_ID, demandId)
            .set(RES_NOTES, request.notes?.trim())
            .set(RES_CREATED_BY, actor.userId)
            .set(RES_CREATED_AT, now)
            .returning(RES_ID)
            .fetchOne()!!.get(RES_ID)

        var remaining = targetQty
        for (bal in candidateBalances) {
            if (remaining.compareTo(BigDecimal.ZERO) <= 0) break
            val free = BigDecimal.ZERO.max(bal.get(BAL_PHYSICAL_QTY).subtract(bal.get(BAL_RESERVED_QTY)))
            if (free.compareTo(BigDecimal.ZERO) <= 0) continue
            val chunk = remaining.min(free)

            dsl.update(WMS_BALANCE)
                .set(BAL_RESERVED_QTY, BAL_RESERVED_QTY.plus(chunk))
                .where(BAL_POSITION_ID.eq(bal.get(BAL_POSITION_ID)))
                .execute()

            dsl.insertInto(WMS_ALLOCATION)
                .set(ALL_RES_ID, resId)
                .set(ALL_POSITION_ID, bal.get(BAL_POSITION_ID))
                .set(ALL_QUANTITY, chunk)
                .set(ALL_REMAINING_QTY, chunk)
                .set(ALL_CREATED_AT, now)
                .execute()

            remaining = remaining.subtract(chunk)
        }

        val newLineReserved = alreadyReserved.add(targetQty)
        dsl.update(DEMAND_LINES)
            .set(DL_STOCK_RESERVED_QTY, newLineReserved)
            .where(DL_ID.eq(lineId))
            .execute()

        recalculateDemandCoverageStatus(demandId, actor.userId, now)
        support.audit(actor.userId, "DEMAND_STOCK_RESERVED", "demand", demandId, traceId, mapOf("lineId" to lineId.toString(), "qty" to targetQty.toPlainString()))

        val newCovered = required.min(newLineReserved.add(receiptCovered))
        val newDeficit = BigDecimal.ZERO.max(required.subtract(newCovered))
        return DemandReserveStockResponse(
            demandId = demandId.toString(),
            lineId = lineId.toString(),
            reservedQty = support.formatDecimal(targetQty)!!,
            totalLineReservedQty = support.formatDecimal(newLineReserved)!!,
            coveredQty = support.formatDecimal(newCovered)!!,
            openDeficitQty = support.formatDecimal(newDeficit)!!,
            reservationId = resId.toString()
        )
    }

    @Transactional
    fun placeOrder(
        demandIdRaw: String,
        request: DemandPlaceOrderRequest,
        idempotencyKey: String?,
        actor: SubjectPrincipal,
        traceId: String
    ): PurchaseOrderDto {
        val demandId = support.parseId(demandIdRaw, "demandId")
        val version = support.parseVersion(request.version)
        val demand = loadDemand(demandId)
        if (demand.status == "CANCELLED") {
            throw ConflictException("Нельзя создать заказ из отменённой потребности", code = "INVALID_STATUS")
        }

        val offerId = if (!request.offerId.isNullOrBlank()) {
            support.parseId(request.offerId, "offerId")
        } else {
            dsl.select(SO_ID)
                .from(SUPPLIER_OFFERS)
                .where(SO_DEMAND_ID.eq(demandId).and(SO_STATUS.eq("SELECTED")))
                .fetchOne(SO_ID)
                ?: throw ConflictException("Нет выбранного предложения (SELECTED) по этой потребности", code = "NO_SELECTED_OFFER")
        }

        val supplierId = dsl.select(SO_SUPPLIER_ID)
            .from(SUPPLIER_OFFERS)
            .where(SO_ID.eq(offerId).and(SO_DEMAND_ID.eq(demandId)))
            .fetchOne(SO_SUPPLIER_ID)
            ?: throw NotFoundException("Предложение не найдено для данной потребности")

        val po = purchaseOrderService.create(
            PurchaseOrderCreateRequest(
                number = request.number,
                supplierId = supplierId.toString(),
                sourceOfferId = offerId.toString(),
                demandIds = listOf(demandId.toString()),
                expectedDeliveryDate = request.expectedDeliveryDate,
                paymentTerms = request.paymentTerms,
                deliveryAddress = request.deliveryAddress,
                notes = request.notes
            ),
            idempotencyKey = idempotencyKey,
            actor = actor,
            traceId = traceId
        )

        val now = support.nowUtc()
        val updated = dsl.update(DEMANDS)
            .set(D_STATUS, "ORDERED")
            .set(D_UPDATED_AT, now)
            .set(D_VERSION, D_VERSION.plus(1))
            .where(D_ID.eq(demandId).and(D_VERSION.eq(version)))
            .execute()
        if (updated == 0) {
            throw ConflictException("Потребность изменена другим пользователем", code = "VERSION_CONFLICT")
        }
        recordHistory(demandId, "ORDER_PLACED", demand.status, "ORDERED", "purchaseOrderId=${po.id}", actor.userId, now)
        return po
    }

    @Transactional
    fun merge(
        request: DemandMergeRequest,
        idempotencyKey: String?,
        actor: SubjectPrincipal,
        traceId: String
    ): DemandDto = support.executeIdempotent(
        actorId = actor.userId,
        operation = "procurement.demands.merge",
        clientKey = idempotencyKey,
        method = "POST",
        path = "/api/v1/demands/merge",
        body = request,
        status = 201,
        responseType = DemandDto::class.java
    ) {
        val sourceIds = request.sourceDemandIds.map { support.parseId(it, "sourceDemandIds") }.distinct()
        if (sourceIds.size < 2) {
            throw ValidationException("Для объединения нужно указать минимум две различные потребности")
        }

        val sourceRows = dsl.select(D_ID, D_PROJECT_ID, D_STATUS, D_NUMBER)
            .from(DEMANDS)
            .where(D_ID.`in`(sourceIds))
            .forUpdate()
            .fetch()

        if (sourceRows.size != sourceIds.size) {
            throw NotFoundException("Одна или несколько исходных потребностей не найдены")
        }
        for (row in sourceRows) {
            if (row.get(D_STATUS) !in setOf("DRAFT", "APPROVED")) {
                throw ConflictException(
                    "Объединять можно только DRAFT или APPROVED потребности (${row.get(D_NUMBER)})",
                    code = "INVALID_STATUS"
                )
            }
        }

        val sourceLines = dsl.select(DL_NOM_ID, DL_UNIT, DL_QTY)
            .from(DEMAND_LINES)
            .where(DL_DEMAND_ID.`in`(sourceIds))
            .fetch()

        if (sourceLines.isEmpty()) {
            throw ValidationException("Исходные потребности не содержат строк")
        }

        val mergedLines = sourceLines.groupBy { it.get(DL_NOM_ID) to it.get(DL_UNIT) }
            .map { (key, rows) ->
                DemandLineCreateRequest(
                    nomenclatureId = key.first.toString(),
                    quantity = rows.fold(BigDecimal.ZERO) { acc, r -> acc.add(r.get(DL_QTY)) }.stripTrailingZeros().toPlainString(),
                    unit = key.second
                )
            }

        val now = support.nowUtc()
        val number = support.generateNumber("DM-M")
        val title = request.targetTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: "Объединённая потребность (${sourceRows.joinToString(", ") { it.get(D_NUMBER) }})"
        val distinctProjects = sourceRows.mapNotNull { it.get(D_PROJECT_ID) }.distinct()
        val targetProjectId = if (distinctProjects.size == 1) distinctProjects.first() else null

        val targetId = dsl.insertInto(DEMANDS)
            .set(D_NUMBER, number)
            .set(D_PROJECT_ID, targetProjectId)
            .set(D_SOURCE_TYPE, "MERGED")
            .set(D_TITLE, title)
            .set(D_NOTES, request.notes?.trim())
            .set(D_REQUIRED_DATE, support.parseOptionalDate(request.requiredDate, "requiredDate"))
            .set(D_STATUS, "DRAFT")
            .set(D_CREATED_BY, actor.userId)
            .set(D_CREATED_AT, now)
            .set(D_UPDATED_AT, now)
            .set(D_VERSION, 0L)
            .returning(D_ID)
            .fetchOne()!!.get(D_ID)

        insertLines(targetId, mergedLines)
        recordHistory(targetId, "MERGED_CREATED", null, "DRAFT", "sources=${sourceIds.joinToString(",")}", actor.userId, now)

        for (src in sourceRows) {
            val srcId = src.get(D_ID)
            dsl.insertInto(DEMAND_MERGES)
                .set(DM_TARGET_ID, targetId)
                .set(DM_SOURCE_ID, srcId)
                .set(DM_MERGED_BY, actor.userId)
                .set(DM_MERGED_AT, now)
                .execute()

            dsl.update(DEMANDS)
                .set(D_STATUS, "CANCELLED")
                .set(D_CANCEL_REASON, "Объединена в $number")
                .set(D_CANCELLED_BY, actor.userId)
                .set(D_CANCELLED_AT, now)
                .set(D_UPDATED_AT, now)
                .set(D_VERSION, D_VERSION.plus(1))
                .where(D_ID.eq(srcId))
                .execute()

            recordHistory(srcId, "MERGED_INTO", src.get(D_STATUS), "CANCELLED", "target=$number", actor.userId, now)
        }

        support.audit(actor.userId, "DEMANDS_MERGED", "demand", targetId, traceId, mapOf("sources" to sourceIds.map { it.toString() }))
        loadDemand(targetId)
    }

    /**
     * F251: Потребности проекта с распределением общего резерва без повторного использования.
     * expected = max(ordered - received, 0)
     * toPurchase = max(required - reserved - expected, 0)
     * toSupply = max(required - reserved, 0)
     */
    fun getProjectDemands(projectIdRaw: String): ProjectDemandsResponse {
        val projectId = support.parseId(projectIdRaw, "projectId")
        val demandRows = dsl.select(
            D_ID, D_NUMBER, D_PROJECT_ID, D_BOM_REV_ID, D_SOURCE_TYPE, D_TITLE, D_NOTES,
            D_REQUIRED_DATE, D_STATUS, D_IS_PAID, D_PAID_AT, D_PAYMENT_REF, D_APPROVED_AT,
            D_CANCEL_REASON, D_CREATED_BY, D_CREATED_AT, D_UPDATED_AT, D_VERSION
        )
            .from(DEMANDS)
            .where(D_PROJECT_ID.eq(projectId))
            .orderBy(D_ID.desc())
            .fetch()

        val demands = demandRows.map { r -> mapDemandHeader(r, loadDemandLines(r.get(D_ID))) }
        val activeDemands = demands.filter { it.status != "CANCELLED" }
        val nomIds = activeDemands.flatMap { it.lines }.map { it.nomenclatureId.toLong() }.distinct()
        val remainingReserveByNom = fetchAvailableForIssueByNomenclature(nomIds).toMutableMap()
        val orderedByLine = fetchOrderedAndReceivedByDemandLine(activeDemands.flatMap { it.lines }.map { it.id.toLong() })

        val summary = mutableListOf<ProjectDemandSummaryLineDto>()
        for (demand in activeDemands) {
            for (line in demand.lines) {
                val nomId = line.nomenclatureId.toLong()
                val req = line.quantity.toBigDecimal()
                val availablePool = remainingReserveByNom[nomId] ?: BigDecimal.ZERO
                val allocated = req.min(availablePool)
                remainingReserveByNom[nomId] = availablePool.subtract(allocated)

                val (ordered, received) = orderedByLine[line.id.toLong()] ?: (BigDecimal.ZERO to BigDecimal.ZERO)
                val expected = BigDecimal.ZERO.max(ordered.subtract(received))
                val toPurchase = BigDecimal.ZERO.max(req.subtract(allocated).subtract(expected))
                val toSupply = BigDecimal.ZERO.max(req.subtract(allocated))

                summary += ProjectDemandSummaryLineDto(
                    demandId = demand.id,
                    demandNumber = demand.number,
                    lineId = line.id,
                    nomenclatureId = line.nomenclatureId,
                    requiredQty = support.formatDecimal(req)!!,
                    allocatedReserveQty = support.formatDecimal(allocated)!!,
                    orderedQty = support.formatDecimal(ordered)!!,
                    receivedQty = support.formatDecimal(received)!!,
                    expectedQty = support.formatDecimal(expected)!!,
                    toPurchaseQty = support.formatDecimal(toPurchase)!!,
                    toSupplyQty = support.formatDecimal(toSupply)!!
                )
            }
        }
        return ProjectDemandsResponse(projectId = projectId.toString(), demands = demands, summary = summary)
    }

    /**
     * F154: План закупок с двумя именованными расчётами по 06_DATABASE_DESIGN.md п.6:
     *  - availableForIssue: исключает QUARANTINE, DEFECT, TEMPORARY
     *  - planStockBalance: сумма (physical - reserved) без фильтра назначения
     */
    fun getProcurementPlan(projectIdRaw: String?): List<ProcurementPlanItemDto> {
        val projectId = support.parseOptionalId(projectIdRaw, "projectId")
        var cond = D_STATUS.notIn("CANCELLED", "COVERED")
        if (projectId != null) cond = cond.and(D_PROJECT_ID.eq(projectId))

        val reqRows = dsl.select(
            DL_NOM_ID,
            NOM_CODE,
            NOM_NAME,
            DL_UNIT,
            DSL.sum(DL_QTY).`as`("req_qty")
        )
            .from(DEMAND_LINES)
            .join(DEMANDS).on(D_ID.eq(DL_DEMAND_ID))
            .join(NOMENCLATURE).on(NOM_ID.eq(DL_NOM_ID))
            .where(cond)
            .groupBy(DL_NOM_ID, NOM_CODE, NOM_NAME, DL_UNIT)
            .orderBy(NOM_CODE.asc())
            .fetch()

        if (reqRows.isEmpty()) return emptyList()
        val nomIds = reqRows.map { it.get(DL_NOM_ID) }.distinct()
        val availableForIssueMap = fetchAvailableForIssueByNomenclature(nomIds)
        val planStockBalanceMap = fetchPlanStockBalanceByNomenclature(nomIds)
        val poTotals = fetchOrderedAndReceivedByNomenclature(nomIds)

        return reqRows.map { r ->
            val nomId = r.get(DL_NOM_ID)
            val req = r.get("req_qty", BigDecimal::class.java) ?: BigDecimal.ZERO
            val availIssue = availableForIssueMap[nomId] ?: BigDecimal.ZERO
            val planBalance = planStockBalanceMap[nomId] ?: BigDecimal.ZERO
            val (ordered, received) = poTotals[nomId] ?: (BigDecimal.ZERO to BigDecimal.ZERO)
            val expected = BigDecimal.ZERO.max(ordered.subtract(received))
            val toPurchase = BigDecimal.ZERO.max(req.subtract(availIssue).subtract(expected))
            val toSupply = BigDecimal.ZERO.max(req.subtract(availIssue))

            ProcurementPlanItemDto(
                nomenclatureId = nomId.toString(),
                nomenclatureCode = r.get(NOM_CODE),
                nomenclatureName = r.get(NOM_NAME),
                unit = r.get(DL_UNIT),
                requiredQty = support.formatDecimal(req)!!,
                availableForIssue = support.formatDecimal(availIssue)!!,
                planStockBalance = support.formatDecimal(planBalance)!!,
                orderedQty = support.formatDecimal(ordered)!!,
                receivedQty = support.formatDecimal(received)!!,
                expectedQty = support.formatDecimal(expected)!!,
                toPurchaseQty = support.formatDecimal(toPurchase)!!,
                toSupplyQty = support.formatDecimal(toSupply)!!
            )
        }
    }

    // ---- Internal helpers ----

    private fun explodeBom(
        rows: List<org.jooq.Record>,
        multiplier: BigDecimal
    ): List<DemandLineCreateRequest> {
        val byParent = mutableMapOf<Long?, MutableList<org.jooq.Record>>()
        val linesById = rows.associateBy { it.get(BL_ID) }
        for (row in rows) {
            if (row.get(BL_SUBSTITUTE_OF_ID) != null) continue
            val parentId = row.get(BL_PARENT_ID)
            if (parentId != null && !linesById.containsKey(parentId)) continue
            byParent.getOrPut(parentId) { mutableListOf() }.add(row)
        }

        val totals = linkedMapOf<Pair<Long, String>, BigDecimal>()
        val hundred = BigDecimal("100")

        fun visit(parentId: Long?, parentQty: BigDecimal, visited: Set<Long>) {
            val children = byParent[parentId] ?: return
            for (line in children) {
                val id = line.get(BL_ID)
                if (id in visited) {
                    throw ValidationException("Обнаружен цикл в структуре BOM", code = "BOM_CYCLE")
                }
                val lossPct = line.get(BL_LOSS_PCT) ?: BigDecimal.ZERO
                if (lossPct >= hundred) {
                    throw ValidationException("Потери 100% в строке BOM запрещены", code = "INVALID_BOM_LOSS")
                }
                val qty = line.get(BL_QTY)
                val norm = line.get(BL_NORM) ?: BigDecimal.ONE
                val needed = parentQty
                    .multiply(qty)
                    .multiply(norm)
                    .multiply(hundred)
                    .divide(hundred.subtract(lossPct), 10, RoundingMode.HALF_UP)

                val key = line.get(BL_NOM_ID) to (line.get(BL_UNIT) ?: "PCS")
                totals[key] = (totals[key] ?: BigDecimal.ZERO).add(needed)
                visit(id, needed, visited + id)
            }
        }

        visit(null, multiplier, emptySet())
        return totals.map { (key, qty) ->
            DemandLineCreateRequest(
                nomenclatureId = key.first.toString(),
                quantity = qty.stripTrailingZeros().toPlainString(),
                unit = key.second
            )
        }
    }

    private fun insertLines(demandId: Long, lines: List<DemandLineCreateRequest>) {
        for (line in lines) {
            val nomId = support.parseId(line.nomenclatureId, "nomenclatureId")
            val qty = support.parsePositiveDecimal(line.quantity, "quantity")
            val unit = support.requireNonBlank(line.unit, "unit")
            dsl.insertInto(DEMAND_LINES)
                .set(DL_DEMAND_ID, demandId)
                .set(DL_NOM_ID, nomId)
                .set(DL_QTY, qty)
                .set(DL_UNIT, unit)
                .set(DL_SOURCE_REF, line.sourceLineRef?.trim())
                .set(DL_NOTES, line.notes?.trim())
                .execute()
        }
    }

    private fun recalculateDemandCoverageStatus(demandId: Long, actorId: Long, now: OffsetDateTime) {
        val lines = dsl.select(DL_QTY, DL_STOCK_RESERVED_QTY, DL_RECEIPT_COVERED_QTY)
            .from(DEMAND_LINES)
            .where(DL_DEMAND_ID.eq(demandId))
            .fetch()
        if (lines.isEmpty()) return

        var allCovered = true
        var anyCovered = false
        for (l in lines) {
            val req = l.get(DL_QTY)
            val cov = req.min(l.get(DL_STOCK_RESERVED_QTY).add(l.get(DL_RECEIPT_COVERED_QTY)))
            if (cov > BigDecimal.ZERO) anyCovered = true
            if (cov < req) allCovered = false
        }
        val current = dsl.select(D_STATUS).from(DEMANDS).where(D_ID.eq(demandId)).fetchOne(D_STATUS) ?: return
        if (current == "CANCELLED") return
        val next = when {
            allCovered -> "COVERED"
            anyCovered -> "PARTIALLY_COVERED"
            else -> current
        }
        if (next != current) {
            dsl.update(DEMANDS)
                .set(D_STATUS, next)
                .set(D_UPDATED_AT, now)
                .set(D_VERSION, D_VERSION.plus(1))
                .where(D_ID.eq(demandId))
                .execute()
            recordHistory(demandId, "COVERAGE_UPDATED", current, next, null, actorId, now)
        }
    }

    private fun updateStatusWithVersion(
        id: Long,
        expectedVersion: Long,
        fromStatus: String,
        toStatus: String,
        actorId: Long,
        action: String,
        comment: String?
    ) {
        val now = support.nowUtc()
        val updated = dsl.update(DEMANDS)
            .set(D_STATUS, toStatus)
            .set(D_UPDATED_AT, now)
            .set(D_VERSION, D_VERSION.plus(1))
            .where(D_ID.eq(id).and(D_VERSION.eq(expectedVersion)))
            .execute()
        if (updated == 0) {
            throw ConflictException("Документ изменён другим пользователем", code = "VERSION_CONFLICT")
        }
        recordHistory(id, action, fromStatus, toStatus, comment, actorId, now)
    }

    private fun recordHistory(
        demandId: Long,
        action: String,
        fromStatus: String?,
        toStatus: String?,
        comment: String?,
        actorId: Long,
        now: OffsetDateTime
    ) {
        dsl.insertInto(DEMAND_HISTORY)
            .set(DH_DEMAND_ID, demandId)
            .set(DH_ACTION, action)
            .set(DH_FROM_STATUS, fromStatus)
            .set(DH_TO_STATUS, toStatus)
            .set(DH_COMMENT, comment?.trim())
            .set(DH_ACTOR_ID, actorId)
            .set(DH_CREATED_AT, now)
            .execute()
    }

    private fun loadDemand(id: Long): DemandDto {
        val row = dsl.select(
            D_ID, D_NUMBER, D_PROJECT_ID, D_BOM_REV_ID, D_SOURCE_TYPE, D_TITLE, D_NOTES,
            D_REQUIRED_DATE, D_STATUS, D_IS_PAID, D_PAID_AT, D_PAYMENT_REF, D_APPROVED_AT,
            D_CANCEL_REASON, D_CREATED_BY, D_CREATED_AT, D_UPDATED_AT, D_VERSION
        )
            .from(DEMANDS)
            .where(D_ID.eq(id))
            .fetchOne()
            ?: throw NotFoundException("Потребность не найдена")
        return mapDemandHeader(row, loadDemandLines(id))
    }

    private fun loadDemandLines(demandId: Long): List<DemandLineDto> =
        dsl.select(
            DL_ID, DL_DEMAND_ID, DL_NOM_ID, NOM_CODE, NOM_NAME,
            DL_QTY, DL_UNIT, DL_STOCK_RESERVED_QTY, DL_RECEIPT_COVERED_QTY, DL_SOURCE_REF, DL_NOTES
        )
            .from(DEMAND_LINES)
            .leftJoin(NOMENCLATURE).on(NOM_ID.eq(DL_NOM_ID))
            .where(DL_DEMAND_ID.eq(demandId))
            .orderBy(DL_ID.asc())
            .fetch()
            .map { r ->
                val qty = r.get(DL_QTY)
                val res = r.get(DL_STOCK_RESERVED_QTY)
                val rec = r.get(DL_RECEIPT_COVERED_QTY)
                val covered = qty.min(res.add(rec))
                val deficit = BigDecimal.ZERO.max(qty.subtract(covered))
                DemandLineDto(
                    id = r.get(DL_ID).toString(),
                    demandId = r.get(DL_DEMAND_ID).toString(),
                    nomenclatureId = r.get(DL_NOM_ID).toString(),
                    nomenclatureCode = r.get(NOM_CODE),
                    nomenclatureName = r.get(NOM_NAME),
                    quantity = support.formatDecimal(qty)!!,
                    unit = r.get(DL_UNIT),
                    stockReservedQty = support.formatDecimal(res)!!,
                    receiptCoveredQty = support.formatDecimal(rec)!!,
                    coveredQty = support.formatDecimal(covered)!!,
                    openDeficitQty = support.formatDecimal(deficit)!!,
                    sourceLineRef = r.get(DL_SOURCE_REF),
                    notes = r.get(DL_NOTES)
                )
            }

    private fun mapDemandHeader(r: org.jooq.Record, lines: List<DemandLineDto>): DemandDto =
        DemandDto(
            id = r.get(D_ID).toString(),
            number = r.get(D_NUMBER),
            projectId = r.get(D_PROJECT_ID)?.toString(),
            bomRevisionId = r.get(D_BOM_REV_ID)?.toString(),
            sourceType = r.get(D_SOURCE_TYPE),
            title = r.get(D_TITLE),
            notes = r.get(D_NOTES),
            requiredDate = r.get(D_REQUIRED_DATE)?.toString(),
            status = r.get(D_STATUS),
            isPaid = r.get(D_IS_PAID),
            paidAt = support.formatDateTime(r.get(D_PAID_AT)),
            paymentRef = r.get(D_PAYMENT_REF),
            approvedAt = support.formatDateTime(r.get(D_APPROVED_AT)),
            cancelReason = r.get(D_CANCEL_REASON),
            createdBy = r.get(D_CREATED_BY).toString(),
            createdAt = support.formatDateTime(r.get(D_CREATED_AT))!!,
            updatedAt = support.formatDateTime(r.get(D_UPDATED_AT))!!,
            version = r.get(D_VERSION).toString(),
            lines = lines
        )

    private fun fetchAvailableForIssueByNomenclature(nomIds: List<Long>): Map<Long, BigDecimal> {
        if (nomIds.isEmpty()) return emptyMap()
        return dsl.select(
            POS_NOM_ID,
            DSL.sum(DSL.greatest(BAL_PHYSICAL_QTY.minus(BAL_RESERVED_QTY), DSL.`val`(BigDecimal.ZERO))).`as`("avail")
        )
            .from(WMS_BALANCE)
            .join(WMS_POSITION).on(POS_ID.eq(BAL_POSITION_ID))
            .join(WMS_LOCATIONS).on(LOC_ID.eq(POS_LOCATION_ID))
            .where(
                POS_NOM_ID.`in`(nomIds)
                    .and(LOC_IS_ACTIVE.eq(true))
                    .and(LOC_PURPOSE.notIn("QUARANTINE", "DEFECT", "TEMPORARY"))
            )
            .groupBy(POS_NOM_ID)
            .fetchMap(POS_NOM_ID) { it.get("avail", BigDecimal::class.java) ?: BigDecimal.ZERO }
    }

    private fun fetchPlanStockBalanceByNomenclature(nomIds: List<Long>): Map<Long, BigDecimal> {
        if (nomIds.isEmpty()) return emptyMap()
        return dsl.select(
            POS_NOM_ID,
            DSL.sum(BAL_PHYSICAL_QTY.minus(BAL_RESERVED_QTY)).`as`("plan_bal")
        )
            .from(WMS_BALANCE)
            .join(WMS_POSITION).on(POS_ID.eq(BAL_POSITION_ID))
            .where(POS_NOM_ID.`in`(nomIds))
            .groupBy(POS_NOM_ID)
            .fetchMap(POS_NOM_ID) { it.get("plan_bal", BigDecimal::class.java) ?: BigDecimal.ZERO }
    }

    private fun fetchOrderedAndReceivedByDemandLine(lineIds: List<Long>): Map<Long, Pair<BigDecimal, BigDecimal>> {
        if (lineIds.isEmpty()) return emptyMap()
        return dsl.select(
            POL_DEMAND_LINE_ID,
            DSL.sum(POL_QTY).`as`("ord"),
            DSL.sum(POL_DELIVERED_QTY).`as`("rec")
        )
            .from(PO_LINES)
            .join(PO_TABLE).on(PO_ID.eq(POL_PO_ID))
            .where(POL_DEMAND_LINE_ID.`in`(lineIds).and(PO_STATUS.ne("CANCELLED")))
            .groupBy(POL_DEMAND_LINE_ID)
            .fetch()
            .associate { r ->
                r.get(POL_DEMAND_LINE_ID)!! to (
                    (r.get("ord", BigDecimal::class.java) ?: BigDecimal.ZERO) to
                        (r.get("rec", BigDecimal::class.java) ?: BigDecimal.ZERO)
                    )
            }
    }

    private fun fetchOrderedAndReceivedByNomenclature(nomIds: List<Long>): Map<Long, Pair<BigDecimal, BigDecimal>> {
        if (nomIds.isEmpty()) return emptyMap()
        return dsl.select(
            POL_NOM_ID,
            DSL.sum(POL_QTY).`as`("ord"),
            DSL.sum(POL_DELIVERED_QTY).`as`("rec")
        )
            .from(PO_LINES)
            .join(PO_TABLE).on(PO_ID.eq(POL_PO_ID))
            .where(POL_NOM_ID.`in`(nomIds).and(PO_STATUS.ne("CANCELLED")))
            .groupBy(POL_NOM_ID)
            .fetch()
            .associate { r ->
                r.get(POL_NOM_ID) to (
                    (r.get("ord", BigDecimal::class.java) ?: BigDecimal.ZERO) to
                        (r.get("rec", BigDecimal::class.java) ?: BigDecimal.ZERO)
                    )
            }
    }

    companion object {
        private val DEMANDS = DSL.table(DSL.name("procurement", "demands"))
        private val D_ID = DSL.field(DSL.name("procurement", "demands", "id"), Long::class.javaObjectType)
        private val D_NUMBER = DSL.field(DSL.name("procurement", "demands", "number"), String::class.java)
        private val D_PROJECT_ID = DSL.field(DSL.name("procurement", "demands", "project_id"), Long::class.javaObjectType)
        private val D_BOM_REV_ID = DSL.field(DSL.name("procurement", "demands", "bom_revision_id"), Long::class.javaObjectType)
        private val D_SOURCE_TYPE = DSL.field(DSL.name("procurement", "demands", "source_type"), String::class.java)
        private val D_TITLE = DSL.field(DSL.name("procurement", "demands", "title"), String::class.java)
        private val D_NOTES = DSL.field(DSL.name("procurement", "demands", "notes"), String::class.java)
        private val D_REQUIRED_DATE = DSL.field(DSL.name("procurement", "demands", "required_date"), LocalDate::class.java)
        private val D_STATUS = DSL.field(DSL.name("procurement", "demands", "status"), String::class.java)
        private val D_IS_PAID = DSL.field(DSL.name("procurement", "demands", "is_paid"), Boolean::class.javaObjectType)
        private val D_PAID_AT = DSL.field(DSL.name("procurement", "demands", "paid_at"), OffsetDateTime::class.java)
        private val D_PAID_BY = DSL.field(DSL.name("procurement", "demands", "paid_by"), Long::class.javaObjectType)
        private val D_PAYMENT_REF = DSL.field(DSL.name("procurement", "demands", "payment_ref"), String::class.java)
        private val D_APPROVED_BY = DSL.field(DSL.name("procurement", "demands", "approved_by"), Long::class.javaObjectType)
        private val D_APPROVED_AT = DSL.field(DSL.name("procurement", "demands", "approved_at"), OffsetDateTime::class.java)
        private val D_CANCEL_REASON = DSL.field(DSL.name("procurement", "demands", "cancel_reason"), String::class.java)
        private val D_CANCELLED_BY = DSL.field(DSL.name("procurement", "demands", "cancelled_by"), Long::class.javaObjectType)
        private val D_CANCELLED_AT = DSL.field(DSL.name("procurement", "demands", "cancelled_at"), OffsetDateTime::class.java)
        private val D_CREATED_BY = DSL.field(DSL.name("procurement", "demands", "created_by"), Long::class.javaObjectType)
        private val D_CREATED_AT = DSL.field(DSL.name("procurement", "demands", "created_at"), OffsetDateTime::class.java)
        private val D_UPDATED_AT = DSL.field(DSL.name("procurement", "demands", "updated_at"), OffsetDateTime::class.java)
        private val D_VERSION = DSL.field(DSL.name("procurement", "demands", "version"), Long::class.javaObjectType)

        private val DEMAND_LINES = DSL.table(DSL.name("procurement", "demand_lines"))
        private val DL_ID = DSL.field(DSL.name("procurement", "demand_lines", "id"), Long::class.javaObjectType)
        private val DL_DEMAND_ID = DSL.field(DSL.name("procurement", "demand_lines", "demand_id"), Long::class.javaObjectType)
        private val DL_NOM_ID = DSL.field(DSL.name("procurement", "demand_lines", "nomenclature_id"), Long::class.javaObjectType)
        private val DL_QTY = DSL.field(DSL.name("procurement", "demand_lines", "quantity"), BigDecimal::class.java)
        private val DL_UNIT = DSL.field(DSL.name("procurement", "demand_lines", "unit"), String::class.java)
        private val DL_STOCK_RESERVED_QTY = DSL.field(DSL.name("procurement", "demand_lines", "stock_reserved_qty"), BigDecimal::class.java)
        private val DL_RECEIPT_COVERED_QTY = DSL.field(DSL.name("procurement", "demand_lines", "receipt_covered_qty"), BigDecimal::class.java)
        private val DL_SOURCE_REF = DSL.field(DSL.name("procurement", "demand_lines", "source_line_ref"), String::class.java)
        private val DL_NOTES = DSL.field(DSL.name("procurement", "demand_lines", "notes"), String::class.java)

        private val DEMAND_MERGES = DSL.table(DSL.name("procurement", "demand_merges"))
        private val DM_TARGET_ID = DSL.field(DSL.name("procurement", "demand_merges", "target_demand_id"), Long::class.javaObjectType)
        private val DM_SOURCE_ID = DSL.field(DSL.name("procurement", "demand_merges", "source_demand_id"), Long::class.javaObjectType)
        private val DM_MERGED_BY = DSL.field(DSL.name("procurement", "demand_merges", "merged_by"), Long::class.javaObjectType)
        private val DM_MERGED_AT = DSL.field(DSL.name("procurement", "demand_merges", "merged_at"), OffsetDateTime::class.java)

        private val DEMAND_HISTORY = DSL.table(DSL.name("procurement", "demand_history"))
        private val DH_DEMAND_ID = DSL.field(DSL.name("procurement", "demand_history", "demand_id"), Long::class.javaObjectType)
        private val DH_ACTION = DSL.field(DSL.name("procurement", "demand_history", "action"), String::class.java)
        private val DH_FROM_STATUS = DSL.field(DSL.name("procurement", "demand_history", "from_status"), String::class.java)
        private val DH_TO_STATUS = DSL.field(DSL.name("procurement", "demand_history", "to_status"), String::class.java)
        private val DH_COMMENT = DSL.field(DSL.name("procurement", "demand_history", "comment"), String::class.java)
        private val DH_ACTOR_ID = DSL.field(DSL.name("procurement", "demand_history", "actor_id"), Long::class.javaObjectType)
        private val DH_CREATED_AT = DSL.field(DSL.name("procurement", "demand_history", "created_at"), OffsetDateTime::class.java)

        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("catalog", "nomenclature", "code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("catalog", "nomenclature", "name"), String::class.java)

        private val BOM_REVISIONS = DSL.table(DSL.name("production", "product_revisions"))
        private val BOM_REV_ID = DSL.field(DSL.name("production", "product_revisions", "id"), Long::class.javaObjectType)
        private val BOM_REV_STATUS = DSL.field(DSL.name("production", "product_revisions", "status"), String::class.java)
        private val BOM_REV_NUMBER = DSL.field(DSL.name("production", "product_revisions", "revision_number"), String::class.java)

        private val BOM_LINES = DSL.table(DSL.name("production", "bom_lines"))
        private val BL_ID = DSL.field(DSL.name("production", "bom_lines", "id"), Long::class.javaObjectType)
        private val BL_REV_ID = DSL.field(DSL.name("production", "bom_lines", "revision_id"), Long::class.javaObjectType)
        private val BL_PARENT_ID = DSL.field(DSL.name("production", "bom_lines", "parent_line_id"), Long::class.javaObjectType)
        private val BL_SUBSTITUTE_OF_ID = DSL.field(DSL.name("production", "bom_lines", "substitute_of_line_id"), Long::class.javaObjectType)
        private val BL_NOM_ID = DSL.field(DSL.name("production", "bom_lines", "nomenclature_id"), Long::class.javaObjectType)
        private val BL_QTY = DSL.field(DSL.name("production", "bom_lines", "quantity"), BigDecimal::class.java)
        private val BL_NORM = DSL.field(DSL.name("production", "bom_lines", "norm"), BigDecimal::class.java)
        private val BL_LOSS_PCT = DSL.field(DSL.name("production", "bom_lines", "loss_pct"), BigDecimal::class.java)
        private val BL_UNIT = DSL.field(DSL.name("production", "bom_lines", "unit"), String::class.java)

        private val WMS_BALANCE = DSL.table(DSL.name("wms", "balance"))
        private val BAL_POSITION_ID = DSL.field(DSL.name("wms", "balance", "position_id"), Long::class.javaObjectType)
        private val BAL_PHYSICAL_QTY = DSL.field(DSL.name("wms", "balance", "physical_qty"), BigDecimal::class.java)
        private val BAL_RESERVED_QTY = DSL.field(DSL.name("wms", "balance", "reserved_qty"), BigDecimal::class.java)

        private val WMS_POSITION = DSL.table(DSL.name("wms", "position"))
        private val POS_ID = DSL.field(DSL.name("wms", "position", "id"), Long::class.javaObjectType)
        private val POS_WAREHOUSE_ID = DSL.field(DSL.name("wms", "position", "warehouse_id"), Long::class.javaObjectType)
        private val POS_LOCATION_ID = DSL.field(DSL.name("wms", "position", "location_id"), Long::class.javaObjectType)
        private val POS_NOM_ID = DSL.field(DSL.name("wms", "position", "nomenclature_id"), Long::class.javaObjectType)
        private val POS_LOT_ID = DSL.field(DSL.name("wms", "position", "lot_id"), Long::class.javaObjectType)
        private val POS_SERIAL_ID = DSL.field(DSL.name("wms", "position", "serial_item_id"), Long::class.javaObjectType)

        private val WMS_LOCATIONS = DSL.table(DSL.name("wms", "storage_locations"))
        private val LOC_ID = DSL.field(DSL.name("wms", "storage_locations", "id"), Long::class.javaObjectType)
        private val LOC_IS_ACTIVE = DSL.field(DSL.name("wms", "storage_locations", "is_active"), Boolean::class.javaObjectType)
        private val LOC_PURPOSE = DSL.field(DSL.name("wms", "storage_locations", "purpose"), String::class.java)

        private val WMS_RESERVATIONS = DSL.table(DSL.name("wms", "reservations"))
        private val RES_ID = DSL.field(DSL.name("wms", "reservations", "id"), Long::class.javaObjectType)
        private val RES_NUMBER = DSL.field(DSL.name("wms", "reservations", "number"), String::class.java)
        private val RES_WAREHOUSE_ID = DSL.field(DSL.name("wms", "reservations", "warehouse_id"), Long::class.javaObjectType)
        private val RES_NOM_ID = DSL.field(DSL.name("wms", "reservations", "nomenclature_id"), Long::class.javaObjectType)
        private val RES_REQUESTED_QTY = DSL.field(DSL.name("wms", "reservations", "requested_qty"), BigDecimal::class.java)
        private val RES_FULFILLED_QTY = DSL.field(DSL.name("wms", "reservations", "fulfilled_qty"), BigDecimal::class.java)
        private val RES_STATUS = DSL.field(DSL.name("wms", "reservations", "status"), String::class.java)
        private val RES_PURPOSE_TYPE = DSL.field(DSL.name("wms", "reservations", "purpose_type"), String::class.java)
        private val RES_PURPOSE_ID = DSL.field(DSL.name("wms", "reservations", "purpose_id"), Long::class.javaObjectType)
        private val RES_NOTES = DSL.field(DSL.name("wms", "reservations", "notes"), String::class.java)
        private val RES_CREATED_BY = DSL.field(DSL.name("wms", "reservations", "created_by"), Long::class.javaObjectType)
        private val RES_CREATED_AT = DSL.field(DSL.name("wms", "reservations", "created_at"), OffsetDateTime::class.java)

        private val WMS_ALLOCATION = DSL.table(DSL.name("wms", "allocation"))
        private val ALL_RES_ID = DSL.field(DSL.name("wms", "allocation", "reservation_id"), Long::class.javaObjectType)
        private val ALL_POSITION_ID = DSL.field(DSL.name("wms", "allocation", "position_id"), Long::class.javaObjectType)
        private val ALL_QUANTITY = DSL.field(DSL.name("wms", "allocation", "quantity"), BigDecimal::class.java)
        private val ALL_REMAINING_QTY = DSL.field(DSL.name("wms", "allocation", "remaining_qty"), BigDecimal::class.java)
        private val ALL_CREATED_AT = DSL.field(DSL.name("wms", "allocation", "created_at"), OffsetDateTime::class.java)

        private val SUPPLIER_OFFERS = DSL.table(DSL.name("procurement", "supplier_offers"))
        private val SO_ID = DSL.field(DSL.name("procurement", "supplier_offers", "id"), Long::class.javaObjectType)
        private val SO_DEMAND_ID = DSL.field(DSL.name("procurement", "supplier_offers", "demand_id"), Long::class.javaObjectType)
        private val SO_SUPPLIER_ID = DSL.field(DSL.name("procurement", "supplier_offers", "supplier_id"), Long::class.javaObjectType)
        private val SO_STATUS = DSL.field(DSL.name("procurement", "supplier_offers", "status"), String::class.java)

        private val PO_TABLE = DSL.table(DSL.name("procurement", "purchase_orders"))
        private val PO_ID = DSL.field(DSL.name("procurement", "purchase_orders", "id"), Long::class.javaObjectType)
        private val PO_STATUS = DSL.field(DSL.name("procurement", "purchase_orders", "status"), String::class.java)

        private val PO_LINES = DSL.table(DSL.name("procurement", "purchase_order_lines"))
        private val POL_PO_ID = DSL.field(DSL.name("procurement", "purchase_order_lines", "purchase_order_id"), Long::class.javaObjectType)
        private val POL_DEMAND_LINE_ID = DSL.field(DSL.name("procurement", "purchase_order_lines", "demand_line_id"), Long::class.javaObjectType)
        private val POL_NOM_ID = DSL.field(DSL.name("procurement", "purchase_order_lines", "nomenclature_id"), Long::class.javaObjectType)
        private val POL_QTY = DSL.field(DSL.name("procurement", "purchase_order_lines", "quantity"), BigDecimal::class.java)
        private val POL_DELIVERED_QTY = DSL.field(DSL.name("procurement", "purchase_order_lines", "delivered_qty"), BigDecimal::class.java)
    }
}
