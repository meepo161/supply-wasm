package org.supply.production.internal

import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditService
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import org.supply.production.api.AllocateProductionMaterialRequest
import org.supply.production.api.ConsumeProductionMaterialRequest
import org.supply.production.api.CreateEngineeringChangeRequest
import org.supply.production.api.CreateNonconformityRequest
import org.supply.production.api.DecideEngineeringChangeRequest
import org.supply.production.api.EngineeringChangeImpactDto
import org.supply.production.api.EngineeringChangeStatus
import org.supply.production.api.NonconformityDto
import org.supply.production.api.NonconformityHistoryDto
import org.supply.production.api.NonconformitySeverity
import org.supply.production.api.NonconformityStatus
import org.supply.production.api.ProductionMaterialStatus
import org.supply.production.api.ProductionOrderMaterialDto
import org.supply.production.api.TransitionNonconformityRequest
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.UUID

@Service
class ProductionExtrasService(
    private val dsl: DSLContext,
    private val bomService: BomService,
    private val productionService: ProductionService,
    private val support: ProductionSupport,
    private val auditService: AuditService
) {

    // ---------- Materials (F190–F193) ----------

    fun listMaterials(orderId: Long): List<ProductionOrderMaterialDto> {
        productionService.getOrder(orderId)
        return dsl.select(MATERIALS.asterisk(), BomService.NOM_CODE, BomService.NOM_NAME)
            .from(MATERIALS)
            .leftJoin(BomService.NOMENCLATURE).on(MAT_NOM_ID.eq(BomService.NOM_ID))
            .where(MAT_ORDER_ID.eq(orderId))
            .orderBy(MAT_ID.asc())
            .fetch { r ->
                ProductionOrderMaterialDto(
                    id = r.get(MAT_ID).toString(),
                    orderId = orderId.toString(),
                    nomenclatureId = r.get(MAT_NOM_ID).toString(),
                    nomenclatureCode = r.get(BomService.NOM_CODE),
                    nomenclatureName = r.get(BomService.NOM_NAME),
                    bomLineId = r.get(MAT_BOM_LINE_ID)?.toString(),
                    unit = r.get(MAT_UNIT)!!,
                    requiredQuantity = support.formatDecimal(r.get(MAT_REQ_QTY))!!,
                    allocatedQuantity = support.formatDecimal(r.get(MAT_ALLOC_QTY))!!,
                    consumedQuantity = support.formatDecimal(r.get(MAT_CONS_QTY))!!,
                    reservationId = r.get(MAT_RESERVATION_ID)?.toString(),
                    status = ProductionMaterialStatus.valueOf(r.get(MAT_STATUS)!!),
                    substituteForMaterialId = r.get(MAT_SUB_FOR_ID)?.toString(),
                    version = r.get(MAT_VERSION).toString()
                )
            }
    }

    @Transactional
    fun initMaterialsFromBom(orderId: Long, principal: SubjectPrincipal, traceId: String): List<ProductionOrderMaterialDto> {
        val order = productionService.lockOrder(orderId)
        val revId = order.get(ProductionService.O_REVISION_ID)!!
        val plannedQty = BigDecimal.valueOf(order.get(ProductionService.O_PLANNED_QTY)!!.toLong())

        val inputs = bomService.loadCalculatorInputs(revId)
        if (inputs.isEmpty()) {
            throw ValidationException("В ревизии BOM #$revId отсутствуют строки состава", code = "BOM_EMPTY")
        }
        val explosion = BomExplosionCalculator.explode(inputs, plannedQty)
        val existingCount = dsl.fetchCount(DSL.selectFrom(MATERIALS).where(MAT_ORDER_ID.eq(orderId)))
        if (existingCount > 0) {
            throw ConflictException("Материалы заказа #$orderId уже инициализированы", code = "MATERIALS_ALREADY_INITIALIZED")
        }

        val now = support.nowUtc()
        for ((nomId, reqQty) in explosion.totalRequired) {
            val unit = explosion.unitByNomenclature[nomId] ?: "шт"
            val bomLineId = inputs.firstOrNull { it.childNomenclatureId == nomId && it.substituteOfLineId == null }?.id
            dsl.insertInto(MATERIALS)
                .set(MAT_ORDER_ID, orderId)
                .set(MAT_NOM_ID, nomId)
                .set(MAT_BOM_LINE_ID, bomLineId)
                .set(MAT_UNIT, unit)
                .set(MAT_REQ_QTY, reqQty)
                .set(MAT_ALLOC_QTY, BigDecimal.ZERO)
                .set(MAT_CONS_QTY, BigDecimal.ZERO)
                .set(MAT_STATUS, ProductionMaterialStatus.PENDING.name)
                .set(MAT_CREATED_AT, now)
                .set(MAT_UPDATED_AT, now)
                .set(MAT_VERSION, 0L)
                .execute()
        }

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "PRODUCTION_MATERIALS_INITIALIZED",
                entityType = "PRODUCTION_ORDER",
                entityId = orderId,
                traceId = traceId,
                details = mapOf("bomRevisionId" to revId.toString(), "count" to explosion.totalRequired.size)
            )
        )
        return listMaterials(orderId)
    }

    @Transactional
    fun allocateMaterial(
        orderId: Long,
        materialId: Long,
        request: AllocateProductionMaterialRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ProductionOrderMaterialDto {
        productionService.lockOrder(orderId)
        val mat = dsl.selectFrom(MATERIALS)
            .where(MAT_ID.eq(materialId).and(MAT_ORDER_ID.eq(orderId)))
            .forUpdate()
            .fetchOne() ?: throw NotFoundException("Материал #$materialId не найден в заказе #$orderId")

        if (mat.get(MAT_RESERVATION_ID) != null && mat.get(MAT_STATUS) in setOf("ALLOCATED", "PARTIAL")) {
            throw ConflictException("У материала уже есть открытое выделение (резерв #${mat.get(MAT_RESERVATION_ID)})", code = "ALREADY_ALLOCATED")
        }

        val nomId = mat.get(MAT_NOM_ID)!!
        val reqQty = mat.get(MAT_REQ_QTY)!!
        val alreadyAlloc = mat.get(MAT_ALLOC_QTY)!!
        val allocQty = request.quantity?.takeIf { it.isNotBlank() }?.let { support.parsePositiveDecimal(it, "quantity") }
            ?: reqQty.subtract(alreadyAlloc)
        if (allocQty <= BigDecimal.ZERO) {
            throw ValidationException("Количество к выделению должно быть больше 0")
        }

        val warehouseId = support.parseId(request.warehouseId, "warehouseId")
        val locationId = support.parseId(request.locationId, "locationId")
        val lotId = support.parseOptionalId(request.lotId, "lotId")
        val serialId = support.parseOptionalId(request.serialId, "serialId")

        // Verify storage location is active, belongs to warehouse, and allows reservation
        val loc = dsl.select(WMS_LOC_WAREHOUSE_ID, WMS_LOC_PURPOSE, WMS_LOC_ACTIVE)
            .from(WMS_LOCATIONS)
            .where(WMS_LOC_ID.eq(locationId))
            .fetchOne() ?: throw NotFoundException("Ячейка #$locationId не найдена")
        if (loc.get(WMS_LOC_WAREHOUSE_ID) != warehouseId) {
            throw ValidationException("Ячейка #$locationId не принадлежит складу #$warehouseId")
        }
        if (loc.get(WMS_LOC_ACTIVE) != true) {
            throw ConflictException("Ячейка #$locationId неактивна", code = "LOCATION_INACTIVE")
        }
        val purpose = loc.get(WMS_LOC_PURPOSE)!!
        if (purpose in setOf("QUARANTINE", "DEFECT", "TEMPORARY")) {
            throw ConflictException("Нельзя резервировать из ячейки типа $purpose", code = "LOCATION_NOT_RESERVABLE")
        }

        // Lock WMS position & balance
        val cond = WMS_POS_LOC_ID.eq(locationId)
            .and(WMS_POS_NOM_ID.eq(nomId))
            .and(if (lotId == null) WMS_POS_LOT_ID.isNull else WMS_POS_LOT_ID.eq(lotId))
            .and(if (serialId == null) WMS_POS_SERIAL_ID.isNull else WMS_POS_SERIAL_ID.eq(serialId))
        val positionId = dsl.select(WMS_POS_ID).from(WMS_POSITION).where(cond).fetchOne()?.value1()
            ?: throw ConflictException("На ячейке #$locationId отсутствует остаток по номенклатуре #$nomId", code = "INSUFFICIENT_STOCK")

        val bal = dsl.select(WMS_BAL_PHYS, WMS_BAL_RES, WMS_BAL_VER)
            .from(WMS_BALANCE)
            .where(WMS_BAL_POS_ID.eq(positionId))
            .forUpdate()
            .fetchOne() ?: throw ConflictException("Остаток по позиции #$positionId не найден", code = "INSUFFICIENT_STOCK")

        val phys = bal.get(WMS_BAL_PHYS)!!
        val res = bal.get(WMS_BAL_RES)!!
        val avail = phys.subtract(res)
        if (avail < allocQty) {
            throw ConflictException(
                "Недостаточно свободного остатка: доступно ${support.formatDecimal(avail)}, требуется ${support.formatDecimal(allocQty)}",
                code = "INSUFFICIENT_STOCK"
            )
        }

        val now = support.nowUtc()
        val resNumber = "RES-PRD-${UUID.randomUUID().toString().replace("-", "").take(8).uppercase()}"
        val reservationId = dsl.insertInto(WMS_RESERVATIONS)
            .set(WMS_RES_NUMBER, resNumber)
            .set(WMS_RES_WAREHOUSE_ID, warehouseId)
            .set(WMS_RES_LOCATION_ID, locationId)
            .set(WMS_RES_NOM_ID, nomId)
            .set(WMS_RES_LOT_ID, lotId)
            .set(WMS_RES_SERIAL_ID, serialId)
            .set(WMS_RES_QTY, allocQty)
            .set(WMS_RES_ISSUED_QTY, BigDecimal.ZERO)
            .set(WMS_RES_STATUS, "ACTIVE")
            .set(DSL.field(DSL.name("reason_type"), String::class.java), "PRODUCTION_ORDER")
            .set(DSL.field(DSL.name("owner_id"), Long::class.javaObjectType), principal.userId)
            .set(WMS_RES_CREATED_BY, principal.userId)
            .set(WMS_RES_CREATED_AT, now)
            .returningResult(WMS_RES_ID)
            .fetchOne()!!.value1()!!

        dsl.insertInto(WMS_ALLOCATION)
            .set(WMS_ALLOC_RES_ID, reservationId)
            .set(WMS_ALLOC_POS_ID, positionId)
            .set(WMS_ALLOC_REMAINING, allocQty)
            .execute()

        dsl.update(WMS_BALANCE)
            .set(WMS_BAL_RES, res.add(allocQty))
            .set(WMS_BAL_VER, bal.get(WMS_BAL_VER)!! + 1L)
            .set(WMS_BAL_UPDATED_AT, now)
            .where(WMS_BAL_POS_ID.eq(positionId))
            .execute()

        dsl.insertInto(WMS_RES_HISTORY)
            .set(WMS_RH_RES_ID, reservationId)
            .set(WMS_RH_ACTION, "CREATED")
            .set(WMS_RH_TO_STATUS, "ACTIVE")
            .set(DSL.field(DSL.name("wms", "reservation_history", "quantity_before"), BigDecimal::class.java), BigDecimal.ZERO)
            .set(DSL.field(DSL.name("wms", "reservation_history", "quantity_after"), BigDecimal::class.java), allocQty)
            .set(WMS_RH_REASON, request.reason.trim())
            .set(WMS_RH_CHANGED_BY, principal.userId)
            .set(WMS_RH_CREATED_AT, now)
            .execute()

        val newAllocated = alreadyAlloc.add(allocQty)
        dsl.update(MATERIALS)
            .set(MAT_ALLOC_QTY, newAllocated)
            .set(MAT_RESERVATION_ID, reservationId)
            .set(MAT_STATUS, ProductionMaterialStatus.ALLOCATED.name)
            .set(MAT_UPDATED_AT, now)
            .set(MAT_VERSION, mat.get(MAT_VERSION)!! + 1L)
            .where(MAT_ID.eq(materialId))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "PRODUCTION_MATERIAL_ALLOCATED",
                entityType = "PRODUCTION_ORDER_MATERIAL",
                entityId = materialId,
                traceId = traceId,
                details = mapOf("reservationId" to reservationId.toString(), "quantity" to allocQty.toPlainString())
            )
        )
        return listMaterials(orderId).first { it.id == materialId.toString() }
    }

    @Transactional
    fun consumeMaterial(
        orderId: Long,
        materialId: Long,
        request: ConsumeProductionMaterialRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ProductionOrderMaterialDto {
        productionService.lockOrder(orderId)
        val mat = dsl.selectFrom(MATERIALS)
            .where(MAT_ID.eq(materialId).and(MAT_ORDER_ID.eq(orderId)))
            .forUpdate()
            .fetchOne() ?: throw NotFoundException("Материал #$materialId не найден в заказе #$orderId")

        val qty = support.parsePositiveDecimal(request.quantity, "quantity")
        val allocated = mat.get(MAT_ALLOC_QTY)!!
        val consumed = mat.get(MAT_CONS_QTY)!!
        val remainingAlloc = allocated.subtract(consumed)
        if (qty > remainingAlloc) {
            throw ConflictException(
                "Расход (${support.formatDecimal(qty)}) превышает доступное выделение (${support.formatDecimal(remainingAlloc)})",
                code = "EXCEEDS_ALLOCATION"
            )
        }

        val reservationId = mat.get(MAT_RESERVATION_ID)
            ?: throw ConflictException("Материал не выделен на складе", code = "NOT_ALLOCATED")

        val allocRow = dsl.select(WMS_ALLOC_POS_ID, WMS_ALLOC_REMAINING)
            .from(WMS_ALLOCATION)
            .where(WMS_ALLOC_RES_ID.eq(reservationId))
            .forUpdate()
            .fetchOne() ?: throw ConflictException("Не найдена аллокация для резерва #$reservationId", code = "NOT_ALLOCATED")

        val positionId = allocRow.get(WMS_ALLOC_POS_ID)!!
        val allocRemaining = allocRow.get(WMS_ALLOC_REMAINING)!!
        if (qty > allocRemaining) {
            throw ConflictException("Недостаточно остатка в резерве #$reservationId", code = "EXCEEDS_ALLOCATION")
        }

        val bal = dsl.select(WMS_BAL_PHYS, WMS_BAL_RES, WMS_BAL_VER)
            .from(WMS_BALANCE)
            .where(WMS_BAL_POS_ID.eq(positionId))
            .forUpdate()
            .fetchOne()!!

        val now = support.nowUtc()
        // Record immutable WMS posting + leg (ISSUE)
        val postingId = dsl.insertInto(WMS_POSTING)
            .set(WMS_POST_ORDINAL, 0)
            .set(WMS_POST_TYPE, "ISSUE")
            .set(WMS_POST_DOC_TYPE, "PRODUCTION_ORDER")
            .set(WMS_POST_DOC_ID, orderId)
            .set(WMS_POST_NOTE, request.note?.trim() ?: "Списание в производство по заказу #$orderId")
            .set(WMS_POST_CREATED_BY, principal.userId)
            .set(WMS_POST_CREATED_AT, now)
            .returningResult(WMS_POST_ID)
            .fetchOne()!!.value1()!!

        dsl.insertInto(WMS_LEG)
            .set(WMS_LEG_POST_ID, postingId)
            .set(WMS_LEG_POS_ID, positionId)
            .set(WMS_LEG_DELTA, qty.negate())
            .execute()

        dsl.update(WMS_BALANCE)
            .set(WMS_BAL_PHYS, bal.get(WMS_BAL_PHYS)!!.subtract(qty))
            .set(WMS_BAL_RES, bal.get(WMS_BAL_RES)!!.subtract(qty))
            .set(WMS_BAL_VER, bal.get(WMS_BAL_VER)!! + 1L)
            .set(WMS_BAL_UPDATED_AT, now)
            .where(WMS_BAL_POS_ID.eq(positionId))
            .execute()

        val newAllocRemaining = allocRemaining.subtract(qty)
        dsl.update(WMS_ALLOCATION)
            .set(WMS_ALLOC_REMAINING, newAllocRemaining)
            .where(WMS_ALLOC_RES_ID.eq(reservationId).and(WMS_ALLOC_POS_ID.eq(positionId)))
            .execute()

        val resRow = dsl.select(WMS_RES_QTY, WMS_RES_ISSUED_QTY)
            .from(WMS_RESERVATIONS)
            .where(WMS_RES_ID.eq(reservationId))
            .fetchOne()!!
        val newIssued = resRow.get(WMS_RES_ISSUED_QTY)!!.add(qty)
        val resStatus = if (newIssued >= resRow.get(WMS_RES_QTY)!!) "FULFILLED" else "ACTIVE"
        dsl.update(WMS_RESERVATIONS)
            .set(WMS_RES_ISSUED_QTY, newIssued)
            .set(WMS_RES_STATUS, resStatus)
            .where(WMS_RES_ID.eq(reservationId))
            .execute()

        val newConsumed = consumed.add(qty)
        val reqQty = mat.get(MAT_REQ_QTY)!!
        val newStatus = if (newConsumed >= reqQty) ProductionMaterialStatus.FULFILLED else ProductionMaterialStatus.PARTIAL

        dsl.update(MATERIALS)
            .set(MAT_CONS_QTY, newConsumed)
            .set(MAT_STATUS, newStatus.name)
            .set(MAT_UPDATED_AT, now)
            .set(MAT_VERSION, mat.get(MAT_VERSION)!! + 1L)
            .where(MAT_ID.eq(materialId))
            .execute()

        val instanceId = support.parseOptionalId(request.instanceId, "instanceId")
        if (instanceId != null) {
            dsl.insertInto(ProductionService.COMPONENTS)
                .set(ProductionService.C_INSTANCE_ID, instanceId)
                .set(ProductionService.C_NOM_ID, mat.get(MAT_NOM_ID))
                .set(ProductionService.C_QUANTITY, qty)
                .set(ProductionService.C_UNIT, mat.get(MAT_UNIT))
                .set(ProductionService.C_INSTALLED_BY, principal.userId)
                .set(ProductionService.C_INSTALLED_AT, now)
                .execute()
        }

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "PRODUCTION_MATERIAL_CONSUMED",
                entityType = "PRODUCTION_ORDER_MATERIAL",
                entityId = materialId,
                traceId = traceId,
                details = mapOf("quantity" to qty.toPlainString(), "postingId" to postingId.toString(), "status" to newStatus.name)
            )
        )
        return listMaterials(orderId).first { it.id == materialId.toString() }
    }

    // ---------- Engineering Changes (F194–F196) ----------

    fun listEngineeringChanges(orderId: Long): List<EngineeringChangeImpactDto> {
        productionService.getOrder(orderId)
        return dsl.selectFrom(ECO)
            .where(ECO_ORDER_ID.eq(orderId))
            .orderBy(ECO_ID.desc())
            .fetch { r -> mapEco(r) }
    }

    @Transactional
    fun createEngineeringChange(
        orderId: Long,
        request: CreateEngineeringChangeRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): EngineeringChangeImpactDto {
        val order = productionService.lockOrder(orderId)
        val fromRevId = order.get(ProductionService.O_REVISION_ID)!!
        val toRevId = support.parseId(request.toRevisionId, "toRevisionId")
        val revExists = dsl.fetchExists(DSL.selectOne().from(BomService.REVISIONS).where(BomService.R_ID.eq(toRevId)))
        if (!revExists) throw NotFoundException("Ревизия BOM #$toRevId не найдена")

        val id = dsl.insertInto(ECO)
            .set(ECO_ORDER_ID, orderId)
            .set(ECO_FROM_REV_ID, fromRevId)
            .set(ECO_TO_REV_ID, toRevId)
            .set(ECO_REASON, request.reason.trim())
            .set(ECO_IMPACT_SUMMARY, request.impactSummary?.trim())
            .set(ECO_STATUS, EngineeringChangeStatus.PENDING.name)
            .set(ECO_REQUESTED_BY, principal.userId)
            .set(ECO_REQUESTED_AT, support.nowUtc())
            .set(ECO_VERSION, 0L)
            .returningResult(ECO_ID)
            .fetchOne()!!.value1()!!

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "PRODUCTION_ECO_CREATED",
                entityType = "ENGINEERING_CHANGE",
                entityId = id,
                traceId = traceId,
                details = mapOf("orderId" to orderId.toString(), "toRevisionId" to toRevId.toString())
            )
        )
        return listEngineeringChanges(orderId).first { it.id == id.toString() }
    }

    @Transactional
    fun decideEngineeringChange(
        changeId: Long,
        request: DecideEngineeringChangeRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): EngineeringChangeImpactDto {
        if (request.decision == EngineeringChangeStatus.PENDING) {
            throw ValidationException("Решение должно быть APPROVED или REJECTED")
        }
        val expectedVersion = support.parseVersion(request.version)
        val row = dsl.selectFrom(ECO).where(ECO_ID.eq(changeId)).forUpdate().fetchOne()
            ?: throw NotFoundException("Инженерное изменение #$changeId не найдено")
        if (row.get(ECO_VERSION) != expectedVersion) {
            throw ConflictException("Запись изменена другим пользователем", code = "VERSION_CONFLICT")
        }
        if (row.get(ECO_STATUS) != EngineeringChangeStatus.PENDING.name) {
            throw ConflictException("Решение уже принято", code = "INVALID_STATE")
        }
        val now = support.nowUtc()
        dsl.update(ECO)
            .set(ECO_STATUS, request.decision.name)
            .set(ECO_DECIDED_BY, principal.userId)
            .set(ECO_DECIDED_AT, now)
            .set(ECO_DECISION_NOTE, request.decisionNote?.trim())
            .set(ECO_VERSION, expectedVersion + 1L)
            .where(ECO_ID.eq(changeId))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "PRODUCTION_ECO_DECIDED",
                entityType = "ENGINEERING_CHANGE",
                entityId = changeId,
                traceId = traceId,
                details = mapOf("decision" to request.decision.name)
            )
        )
        return dsl.selectFrom(ECO).where(ECO_ID.eq(changeId)).fetchOne()!!.let { mapEco(it) }
    }

    // ---------- Nonconformities (F197–F199) ----------

    fun listNonconformities(objectType: String?, objectId: String?, status: String?): List<NonconformityDto> {
        var condition = DSL.noCondition()
        if (!objectType.isNullOrBlank()) condition = condition.and(NC_OBJ_TYPE.eq(objectType.trim().uppercase()))
        support.parseOptionalId(objectId, "objectId")?.let { condition = condition.and(NC_OBJ_ID.eq(it)) }
        if (!status.isNullOrBlank()) {
            val st = runCatching { NonconformityStatus.valueOf(status.trim().uppercase()) }.getOrNull()
                ?: throw ValidationException("Неизвестный статус несоответствия: $status")
            condition = condition.and(NC_STATUS.eq(st.name))
        }
        val rows = dsl.selectFrom(NC).where(condition).orderBy(NC_ID.desc()).fetch()
        return rows.map { loadNonconformity(it) }
    }

    @Transactional
    fun createNonconformity(
        request: CreateNonconformityRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): NonconformityDto {
        val objectId = support.parseId(request.objectId, "objectId")
        val now = support.nowUtc()
        val number = "NC-${UUID.randomUUID().toString().replace("-", "").take(8).uppercase()}"
        val id = dsl.insertInto(NC)
            .set(NC_NUMBER, number)
            .set(NC_OBJ_TYPE, request.objectType.trim().uppercase())
            .set(NC_OBJ_ID, objectId)
            .set(NC_TITLE, request.title.trim())
            .set(NC_DESCRIPTION, request.description?.trim())
            .set(NC_SEVERITY, request.severity.name)
            .set(NC_STATUS, NonconformityStatus.REGISTERED.name)
            .set(NC_CREATED_BY, principal.userId)
            .set(NC_CREATED_AT, now)
            .set(NC_UPDATED_AT, now)
            .set(NC_VERSION, 0L)
            .returningResult(NC_ID)
            .fetchOne()!!.value1()!!

        dsl.insertInto(NC_HISTORY)
            .set(NCH_NC_ID, id)
            .set(NCH_FROM_STATUS, null as String?)
            .set(NCH_TO_STATUS, NonconformityStatus.REGISTERED.name)
            .set(NCH_NOTE, request.description?.trim())
            .set(NCH_CHANGED_BY, principal.userId)
            .set(NCH_CHANGED_AT, now)
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "NONCONFORMITY_CREATED",
                entityType = "NONCONFORMITY",
                entityId = id,
                traceId = traceId,
                details = mapOf("number" to number, "severity" to request.severity.name)
            )
        )
        return dsl.selectFrom(NC).where(NC_ID.eq(id)).fetchOne()!!.let { loadNonconformity(it) }
    }

    @Transactional
    fun transitionNonconformity(
        id: Long,
        request: TransitionNonconformityRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): NonconformityDto {
        val expectedVersion = support.parseVersion(request.version)
        val row = dsl.selectFrom(NC).where(NC_ID.eq(id)).forUpdate().fetchOne()
            ?: throw NotFoundException("Несоответствие #$id не найдено")
        if (row.get(NC_VERSION) != expectedVersion) {
            throw ConflictException("Несоответствие изменено другим пользователем", code = "VERSION_CONFLICT")
        }
        val from = NonconformityStatus.valueOf(row.get(NC_STATUS)!!)
        val allowed = NC_TRANSITIONS[from].orEmpty()
        if (request.toStatus !in allowed) {
            throw ConflictException("Недопустимый переход несоответствия: $from -> ${request.toStatus}", code = "INVALID_STATE")
        }

        val now = support.nowUtc()
        dsl.update(NC)
            .set(NC_STATUS, request.toStatus.name)
            .set(NC_UPDATED_AT, now)
            .set(NC_VERSION, expectedVersion + 1L)
            .where(NC_ID.eq(id))
            .execute()

        dsl.insertInto(NC_HISTORY)
            .set(NCH_NC_ID, id)
            .set(NCH_FROM_STATUS, from.name)
            .set(NCH_TO_STATUS, request.toStatus.name)
            .set(NCH_NOTE, request.note?.trim())
            .set(NCH_CHANGED_BY, principal.userId)
            .set(NCH_CHANGED_AT, now)
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "NONCONFORMITY_TRANSITIONED",
                entityType = "NONCONFORMITY",
                entityId = id,
                traceId = traceId,
                details = mapOf("fromStatus" to from.name, "toStatus" to request.toStatus.name)
            )
        )
        return dsl.selectFrom(NC).where(NC_ID.eq(id)).fetchOne()!!.let { loadNonconformity(it) }
    }

    private fun loadNonconformity(row: org.jooq.Record): NonconformityDto {
        val id = row.get(NC_ID)!!
        val history = dsl.selectFrom(NC_HISTORY)
            .where(NCH_NC_ID.eq(id))
            .orderBy(NCH_ID.asc())
            .fetch { h ->
                NonconformityHistoryDto(
                    id = h.get(NCH_ID).toString(),
                    nonconformityId = id.toString(),
                    fromStatus = h.get(NCH_FROM_STATUS),
                    toStatus = h.get(NCH_TO_STATUS)!!,
                    note = h.get(NCH_NOTE),
                    changedBy = h.get(NCH_CHANGED_BY).toString(),
                    changedAt = support.formatDateTime(h.get(NCH_CHANGED_AT))!!
                )
            }
        return NonconformityDto(
            id = id.toString(),
            number = row.get(NC_NUMBER)!!,
            objectType = row.get(NC_OBJ_TYPE)!!,
            objectId = row.get(NC_OBJ_ID).toString(),
            title = row.get(NC_TITLE)!!,
            description = row.get(NC_DESCRIPTION),
            severity = NonconformitySeverity.valueOf(row.get(NC_SEVERITY)!!),
            status = NonconformityStatus.valueOf(row.get(NC_STATUS)!!),
            createdBy = row.get(NC_CREATED_BY).toString(),
            createdAt = support.formatDateTime(row.get(NC_CREATED_AT))!!,
            updatedAt = support.formatDateTime(row.get(NC_UPDATED_AT))!!,
            version = row.get(NC_VERSION).toString(),
            history = history
        )
    }

    private fun mapEco(r: org.jooq.Record) = EngineeringChangeImpactDto(
        id = r.get(ECO_ID).toString(),
        orderId = r.get(ECO_ORDER_ID).toString(),
        fromRevisionId = r.get(ECO_FROM_REV_ID).toString(),
        toRevisionId = r.get(ECO_TO_REV_ID).toString(),
        reason = r.get(ECO_REASON)!!,
        impactSummary = r.get(ECO_IMPACT_SUMMARY),
        status = EngineeringChangeStatus.valueOf(r.get(ECO_STATUS)!!),
        requestedBy = r.get(ECO_REQUESTED_BY).toString(),
        requestedAt = support.formatDateTime(r.get(ECO_REQUESTED_AT))!!,
        decidedBy = r.get(ECO_DECIDED_BY)?.toString(),
        decidedAt = support.formatDateTime(r.get(ECO_DECIDED_AT)),
        decisionNote = r.get(ECO_DECISION_NOTE),
        version = r.get(ECO_VERSION).toString()
    )

    companion object {
        private val NC_TRANSITIONS: Map<NonconformityStatus, Set<NonconformityStatus>> = mapOf(
            NonconformityStatus.REGISTERED to setOf(NonconformityStatus.UNDER_REVIEW, NonconformityStatus.REJECTED),
            NonconformityStatus.UNDER_REVIEW to setOf(NonconformityStatus.ACTION_PLANNED, NonconformityStatus.REJECTED),
            NonconformityStatus.ACTION_PLANNED to setOf(NonconformityStatus.IN_REWORK, NonconformityStatus.CLOSED),
            NonconformityStatus.IN_REWORK to setOf(NonconformityStatus.VERIFIED),
            NonconformityStatus.VERIFIED to setOf(NonconformityStatus.CLOSED, NonconformityStatus.IN_REWORK)
        )

        val MATERIALS = DSL.table(DSL.name("production", "production_order_materials"))
        val MAT_ID = DSL.field(DSL.name("production", "production_order_materials", "id"), Long::class.javaObjectType)
        val MAT_ORDER_ID = DSL.field(DSL.name("production", "production_order_materials", "order_id"), Long::class.javaObjectType)
        val MAT_NOM_ID = DSL.field(DSL.name("production", "production_order_materials", "nomenclature_id"), Long::class.javaObjectType)
        val MAT_BOM_LINE_ID = DSL.field(DSL.name("production", "production_order_materials", "bom_line_id"), Long::class.javaObjectType)
        val MAT_UNIT = DSL.field(DSL.name("production", "production_order_materials", "unit"), String::class.java)
        val MAT_REQ_QTY = DSL.field(DSL.name("production", "production_order_materials", "required_quantity"), BigDecimal::class.java)
        val MAT_ALLOC_QTY = DSL.field(DSL.name("production", "production_order_materials", "allocated_quantity"), BigDecimal::class.java)
        val MAT_CONS_QTY = DSL.field(DSL.name("production", "production_order_materials", "consumed_quantity"), BigDecimal::class.java)
        val MAT_RESERVATION_ID = DSL.field(DSL.name("production", "production_order_materials", "reservation_id"), Long::class.javaObjectType)
        val MAT_STATUS = DSL.field(DSL.name("production", "production_order_materials", "status"), String::class.java)
        val MAT_SUB_FOR_ID = DSL.field(DSL.name("production", "production_order_materials", "substitute_for_material_id"), Long::class.javaObjectType)
        val MAT_CREATED_AT = DSL.field(DSL.name("production", "production_order_materials", "created_at"), OffsetDateTime::class.java)
        val MAT_UPDATED_AT = DSL.field(DSL.name("production", "production_order_materials", "updated_at"), OffsetDateTime::class.java)
        val MAT_VERSION = DSL.field(DSL.name("production", "production_order_materials", "version"), Long::class.javaObjectType)

        val ECO = DSL.table(DSL.name("production", "engineering_change_impacts"))
        val ECO_ID = DSL.field(DSL.name("production", "engineering_change_impacts", "id"), Long::class.javaObjectType)
        val ECO_ORDER_ID = DSL.field(DSL.name("production", "engineering_change_impacts", "order_id"), Long::class.javaObjectType)
        val ECO_FROM_REV_ID = DSL.field(DSL.name("production", "engineering_change_impacts", "from_revision_id"), Long::class.javaObjectType)
        val ECO_TO_REV_ID = DSL.field(DSL.name("production", "engineering_change_impacts", "to_revision_id"), Long::class.javaObjectType)
        val ECO_REASON = DSL.field(DSL.name("production", "engineering_change_impacts", "reason"), String::class.java)
        val ECO_IMPACT_SUMMARY = DSL.field(DSL.name("production", "engineering_change_impacts", "impact_summary"), String::class.java)
        val ECO_STATUS = DSL.field(DSL.name("production", "engineering_change_impacts", "status"), String::class.java)
        val ECO_REQUESTED_BY = DSL.field(DSL.name("production", "engineering_change_impacts", "requested_by"), Long::class.javaObjectType)
        val ECO_REQUESTED_AT = DSL.field(DSL.name("production", "engineering_change_impacts", "requested_at"), OffsetDateTime::class.java)
        val ECO_DECIDED_BY = DSL.field(DSL.name("production", "engineering_change_impacts", "decided_by"), Long::class.javaObjectType)
        val ECO_DECIDED_AT = DSL.field(DSL.name("production", "engineering_change_impacts", "decided_at"), OffsetDateTime::class.java)
        val ECO_DECISION_NOTE = DSL.field(DSL.name("production", "engineering_change_impacts", "decision_note"), String::class.java)
        val ECO_VERSION = DSL.field(DSL.name("production", "engineering_change_impacts", "version"), Long::class.javaObjectType)

        val NC = DSL.table(DSL.name("production", "nonconformities"))
        val NC_ID = DSL.field(DSL.name("production", "nonconformities", "id"), Long::class.javaObjectType)
        val NC_NUMBER = DSL.field(DSL.name("production", "nonconformities", "number"), String::class.java)
        val NC_OBJ_TYPE = DSL.field(DSL.name("production", "nonconformities", "object_type"), String::class.java)
        val NC_OBJ_ID = DSL.field(DSL.name("production", "nonconformities", "object_id"), Long::class.javaObjectType)
        val NC_TITLE = DSL.field(DSL.name("production", "nonconformities", "title"), String::class.java)
        val NC_DESCRIPTION = DSL.field(DSL.name("production", "nonconformities", "description"), String::class.java)
        val NC_SEVERITY = DSL.field(DSL.name("production", "nonconformities", "severity"), String::class.java)
        val NC_STATUS = DSL.field(DSL.name("production", "nonconformities", "status"), String::class.java)
        val NC_CREATED_BY = DSL.field(DSL.name("production", "nonconformities", "created_by"), Long::class.javaObjectType)
        val NC_CREATED_AT = DSL.field(DSL.name("production", "nonconformities", "created_at"), OffsetDateTime::class.java)
        val NC_UPDATED_AT = DSL.field(DSL.name("production", "nonconformities", "updated_at"), OffsetDateTime::class.java)
        val NC_VERSION = DSL.field(DSL.name("production", "nonconformities", "version"), Long::class.javaObjectType)

        val NC_HISTORY = DSL.table(DSL.name("production", "nonconformity_history"))
        val NCH_ID = DSL.field(DSL.name("production", "nonconformity_history", "id"), Long::class.javaObjectType)
        val NCH_NC_ID = DSL.field(DSL.name("production", "nonconformity_history", "nonconformity_id"), Long::class.javaObjectType)
        val NCH_FROM_STATUS = DSL.field(DSL.name("production", "nonconformity_history", "from_status"), String::class.java)
        val NCH_TO_STATUS = DSL.field(DSL.name("production", "nonconformity_history", "to_status"), String::class.java)
        val NCH_NOTE = DSL.field(DSL.name("production", "nonconformity_history", "note"), String::class.java)
        val NCH_CHANGED_BY = DSL.field(DSL.name("production", "nonconformity_history", "changed_by"), Long::class.javaObjectType)
        val NCH_CHANGED_AT = DSL.field(DSL.name("production", "nonconformity_history", "changed_at"), OffsetDateTime::class.java)

        // WMS schema refs (used within caller transaction for atomic allocate/consume)
        val WMS_LOCATIONS = DSL.table(DSL.name("wms", "storage_locations"))
        val WMS_LOC_ID = DSL.field(DSL.name("wms", "storage_locations", "id"), Long::class.javaObjectType)
        val WMS_LOC_WAREHOUSE_ID = DSL.field(DSL.name("wms", "storage_locations", "warehouse_id"), Long::class.javaObjectType)
        val WMS_LOC_PURPOSE = DSL.field(DSL.name("wms", "storage_locations", "purpose"), String::class.java)
        val WMS_LOC_ACTIVE = DSL.field(DSL.name("wms", "storage_locations", "active"), Boolean::class.javaObjectType)

        val WMS_POSITION = DSL.table(DSL.name("wms", "position"))
        val WMS_POS_ID = DSL.field(DSL.name("wms", "position", "id"), Long::class.javaObjectType)
        val WMS_POS_LOC_ID = DSL.field(DSL.name("wms", "position", "location_id"), Long::class.javaObjectType)
        val WMS_POS_NOM_ID = DSL.field(DSL.name("wms", "position", "nomenclature_id"), Long::class.javaObjectType)
        val WMS_POS_LOT_ID = DSL.field(DSL.name("wms", "position", "lot_id"), Long::class.javaObjectType)
        val WMS_POS_SERIAL_ID = DSL.field(DSL.name("wms", "position", "serial_id"), Long::class.javaObjectType)

        val WMS_BALANCE = DSL.table(DSL.name("wms", "balance"))
        val WMS_BAL_POS_ID = DSL.field(DSL.name("wms", "balance", "position_id"), Long::class.javaObjectType)
        val WMS_BAL_PHYS = DSL.field(DSL.name("wms", "balance", "physical_qty"), BigDecimal::class.java)
        val WMS_BAL_RES = DSL.field(DSL.name("wms", "balance", "reserved_qty"), BigDecimal::class.java)
        val WMS_BAL_VER = DSL.field(DSL.name("wms", "balance", "version"), Long::class.javaObjectType)
        val WMS_BAL_UPDATED_AT = DSL.field(DSL.name("wms", "balance", "updated_at"), OffsetDateTime::class.java)

        val WMS_RESERVATIONS = DSL.table(DSL.name("wms", "reservations"))
        val WMS_RES_ID = DSL.field(DSL.name("wms", "reservations", "id"), Long::class.javaObjectType)
        val WMS_RES_NUMBER = DSL.field(DSL.name("wms", "reservations", "number"), String::class.java)
        val WMS_RES_WAREHOUSE_ID = DSL.field(DSL.name("wms", "reservations", "warehouse_id"), Long::class.javaObjectType)
        val WMS_RES_LOCATION_ID = DSL.field(DSL.name("wms", "reservations", "location_id"), Long::class.javaObjectType)
        val WMS_RES_NOM_ID = DSL.field(DSL.name("wms", "reservations", "nomenclature_id"), Long::class.javaObjectType)
        val WMS_RES_LOT_ID = DSL.field(DSL.name("wms", "reservations", "lot_id"), Long::class.javaObjectType)
        val WMS_RES_SERIAL_ID = DSL.field(DSL.name("wms", "reservations", "serial_id"), Long::class.javaObjectType)
        val WMS_RES_QTY = DSL.field(DSL.name("wms", "reservations", "quantity"), BigDecimal::class.java)
        val WMS_RES_ISSUED_QTY = DSL.field(DSL.name("wms", "reservations", "issued_quantity"), BigDecimal::class.java)
        val WMS_RES_STATUS = DSL.field(DSL.name("wms", "reservations", "status"), String::class.java)
        val WMS_RES_REASON = DSL.field(DSL.name("wms", "reservations", "reason"), String::class.java)
        val WMS_RES_CREATED_BY = DSL.field(DSL.name("wms", "reservations", "created_by"), Long::class.javaObjectType)
        val WMS_RES_CREATED_AT = DSL.field(DSL.name("wms", "reservations", "created_at"), OffsetDateTime::class.java)
        val WMS_RES_UPDATED_AT = DSL.field(DSL.name("wms", "reservations", "updated_at"), OffsetDateTime::class.java)

        val WMS_ALLOCATION = DSL.table(DSL.name("wms", "allocation"))
        val WMS_ALLOC_RES_ID = DSL.field(DSL.name("wms", "allocation", "reservation_id"), Long::class.javaObjectType)
        val WMS_ALLOC_POS_ID = DSL.field(DSL.name("wms", "allocation", "position_id"), Long::class.javaObjectType)
        val WMS_ALLOC_REMAINING = DSL.field(DSL.name("wms", "allocation", "remaining"), BigDecimal::class.java)

        val WMS_RES_HISTORY = DSL.table(DSL.name("wms", "reservation_history"))
        val WMS_RH_RES_ID = DSL.field(DSL.name("wms", "reservation_history", "reservation_id"), Long::class.javaObjectType)
        val WMS_RH_ACTION = DSL.field(DSL.name("wms", "reservation_history", "action"), String::class.java)
        val WMS_RH_TO_STATUS = DSL.field(DSL.name("wms", "reservation_history", "to_status"), String::class.java)
        val WMS_RH_QTY_DELTA = DSL.field(DSL.name("wms", "reservation_history", "qty_delta"), BigDecimal::class.java)
        val WMS_RH_REASON = DSL.field(DSL.name("wms", "reservation_history", "reason"), String::class.java)
        val WMS_RH_CHANGED_BY = DSL.field(DSL.name("wms", "reservation_history", "changed_by"), Long::class.javaObjectType)
        val WMS_RH_CREATED_AT = DSL.field(DSL.name("wms", "reservation_history", "created_at"), OffsetDateTime::class.java)

        val WMS_POSTING = DSL.table(DSL.name("wms", "posting"))
        val WMS_POST_ID = DSL.field(DSL.name("wms", "posting", "id"), Long::class.javaObjectType)
        val WMS_POST_ORDINAL = DSL.field(DSL.name("wms", "posting", "ordinal"), Int::class.javaObjectType)
        val WMS_POST_TYPE = DSL.field(DSL.name("wms", "posting", "movement_type"), String::class.java)
        val WMS_POST_DOC_TYPE = DSL.field(DSL.name("wms", "posting", "document_type"), String::class.java)
        val WMS_POST_DOC_ID = DSL.field(DSL.name("wms", "posting", "document_id"), Long::class.javaObjectType)
        val WMS_POST_NOTE = DSL.field(DSL.name("wms", "posting", "note"), String::class.java)
        val WMS_POST_CREATED_BY = DSL.field(DSL.name("wms", "posting", "created_by"), Long::class.javaObjectType)
        val WMS_POST_CREATED_AT = DSL.field(DSL.name("wms", "posting", "created_at"), OffsetDateTime::class.java)

        val WMS_LEG = DSL.table(DSL.name("wms", "leg"))
        val WMS_LEG_POST_ID = DSL.field(DSL.name("wms", "leg", "posting_id"), Long::class.javaObjectType)
        val WMS_LEG_POS_ID = DSL.field(DSL.name("wms", "leg", "position_id"), Long::class.javaObjectType)
        val WMS_LEG_DELTA = DSL.field(DSL.name("wms", "leg", "delta"), BigDecimal::class.java)
    }
}
