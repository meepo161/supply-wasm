package org.supply.production.internal

import org.jooq.DSLContext
import org.jooq.Record
import org.jooq.impl.DSL
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.api.PageResponse
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditService
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import org.supply.production.api.AddInstanceSoftwareRequest
import org.supply.production.api.BomRevisionStatus
import org.supply.production.api.CancelProductionOrderRequest
import org.supply.production.api.CompleteProductionOrderRequest
import org.supply.production.api.CreateProductionOrderRequest
import org.supply.production.api.InstanceComponentDto
import org.supply.production.api.InstanceRemarkDto
import org.supply.production.api.InstanceRemarkSeverity
import org.supply.production.api.InstanceRemarkStatus
import org.supply.production.api.InstanceSoftwareDto
import org.supply.production.api.InstanceTestDto
import org.supply.production.api.InstanceTestResult
import org.supply.production.api.ProductInstanceDetailDto
import org.supply.production.api.ProductInstanceDto
import org.supply.production.api.ProductInstanceStatus
import org.supply.production.api.ProductionOrderActionRequest
import org.supply.production.api.ProductionOrderDto
import org.supply.production.api.ProductionOrderStageDto
import org.supply.production.api.ProductionOrderStatus
import org.supply.production.api.ProductionStageActionRequest
import org.supply.production.api.ProductionStageAssigneeDto
import org.supply.production.api.ProductionStageStatus
import org.supply.production.api.RecordInstanceRemarkRequest
import org.supply.production.api.RecordInstanceTestRequest
import org.supply.production.api.ResolveInstanceRemarkRequest
import org.supply.production.api.ShipInstanceRequest
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.UUID

@Service
class ProductionService(
    private val dsl: DSLContext,
    private val support: ProductionSupport,
    private val auditService: AuditService
) {

    @Transactional
    fun createOrder(
        request: CreateProductionOrderRequest,
        principal: SubjectPrincipal,
        traceId: String,
        idempotencyKey: String?
    ): ProductionOrderDto =
        support.executeIdempotent(
            actorId = principal.userId,
            operation = "PRODUCTION_ORDER_CREATE",
            clientKey = idempotencyKey,
            method = "POST",
            path = "/api/v1/production/orders",
            body = request,
            responseType = ProductionOrderDto::class.java
        ) { _ ->
            if (request.plannedQuantity <= 0) {
                throw ValidationException("Плановое количество должно быть больше 0")
            }
            val projectId = support.parseId(request.projectId, "projectId")
            val modelId = support.parseId(request.productModelId, "productModelId")
            val revisionId = support.parseId(request.bomRevisionId, "bomRevisionId")
            val responsibleId = support.parseId(request.responsibleId, "responsibleId")
            val departmentId = support.parseOptionalId(request.departmentId, "departmentId")

            if (!dsl.fetchExists(DSL.selectOne().from(PROJECTS).where(PRJ_ID.eq(projectId)))) {
                throw NotFoundException("Проект #$projectId не найден")
            }
            if (!dsl.fetchExists(DSL.selectOne().from(BomService.MODELS).where(BomService.M_ID.eq(modelId)))) {
                throw NotFoundException("Модель изделия #$modelId не найдена")
            }
            val rev = dsl.select(BomService.R_STATUS, BomService.R_MODEL_ID)
                .from(BomService.REVISIONS)
                .where(BomService.R_ID.eq(revisionId))
                .fetchOne()
                ?: throw NotFoundException("Ревизия BOM #$revisionId не найдена")
            if (rev.get(BomService.R_MODEL_ID) != modelId) {
                throw ValidationException("Ревизия BOM #$revisionId принадлежит другой модели изделия")
            }
            val revStatus = rev.get(BomService.R_STATUS)!!
            if (revStatus !in setOf(BomRevisionStatus.APPROVED.name, BomRevisionStatus.ACTIVE.name)) {
                throw ConflictException(
                    "Производственный заказ требует APPROVED или ACTIVE ревизию BOM (текущая: $revStatus)",
                    code = "BOM_REVISION_NOT_APPROVED"
                )
            }
            if (!dsl.fetchExists(DSL.selectOne().from(USERS).where(USR_ID.eq(responsibleId)))) {
                throw NotFoundException("Ответственный пользователь #$responsibleId не найден")
            }
            if (departmentId != null && !dsl.fetchExists(DSL.selectOne().from(DEPARTMENTS).where(DEP_ID.eq(departmentId)))) {
                throw NotFoundException("Подразделение #$departmentId не найдено")
            }

            val seqs = request.stages.map { it.sequence }
            if (seqs.any { it <= 0 } || seqs.size != seqs.distinct().size) {
                throw ValidationException("Номера последовательности этапов должны быть положительными и уникальными")
            }
            val plannedStart = support.parseOptionalDateTime(request.plannedStartAt, "plannedStartAt")
            val plannedEnd = support.parseOptionalDateTime(request.plannedEndAt, "plannedEndAt")
            if (plannedStart != null && plannedEnd != null && plannedEnd < plannedStart) {
                throw ValidationException("Плановое окончание не может быть раньше начала")
            }

            val now = support.nowUtc()
            val number = generateOrderNumber()
            val orderId = dsl.insertInto(ORDERS)
                .set(O_NUMBER, number)
                .set(O_PROJECT_ID, projectId)
                .set(O_MODEL_ID, modelId)
                .set(O_REVISION_ID, revisionId)
                .set(O_PLANNED_QTY, request.plannedQuantity)
                .set(O_STATUS, ProductionOrderStatus.DRAFT.name)
                .set(O_RESPONSIBLE_ID, responsibleId)
                .set(O_DEPARTMENT_ID, departmentId)
                .set(O_PLANNED_START_AT, plannedStart)
                .set(O_PLANNED_END_AT, plannedEnd)
                .set(O_NOTES, request.notes?.trim())
                .set(O_CREATED_BY, principal.userId)
                .set(O_CREATED_AT, now)
                .set(O_UPDATED_AT, now)
                .set(O_VERSION, 0L)
                .returningResult(O_ID)
                .fetchOne()!!.value1()!!

            for (stage in request.stages.sortedBy { it.sequence }) {
                val stageId = dsl.insertInto(STAGES)
                    .set(S_ORDER_ID, orderId)
                    .set(S_TYPE, stage.stageType.trim())
                    .set(S_NAME, stage.name.trim())
                    .set(S_SEQUENCE, stage.sequence)
                    .set(S_STATUS, ProductionStageStatus.PENDING.name)
                    .set(S_PLANNED_START_AT, support.parseOptionalDateTime(stage.plannedStartAt, "stage.plannedStartAt"))
                    .set(S_PLANNED_END_AT, support.parseOptionalDateTime(stage.plannedEndAt, "stage.plannedEndAt"))
                    .set(S_NOTES, stage.notes?.trim())
                    .returningResult(S_ID)
                    .fetchOne()!!.value1()!!

                for (rawAssigneeId in stage.assigneeIds.distinct()) {
                    val userId = support.parseId(rawAssigneeId, "assigneeId")
                    if (!dsl.fetchExists(DSL.selectOne().from(USERS).where(USR_ID.eq(userId)))) {
                        throw NotFoundException("Исполнитель #$userId не найден")
                    }
                    dsl.insertInto(ASSIGNEES)
                        .set(A_STAGE_ID, stageId)
                        .set(A_USER_ID, userId)
                        .set(A_ROLE, "EXECUTOR")
                        .onConflictDoNothing()
                        .execute()
                }
            }

            auditService.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "PRODUCTION_ORDER_CREATED",
                    entityType = "PRODUCTION_ORDER",
                    entityId = orderId,
                    traceId = traceId,
                    details = mapOf("number" to number, "plannedQuantity" to request.plannedQuantity)
                )
            )
            getOrder(orderId)
        }

    fun listOrders(
        projectId: String?,
        productModelId: String?,
        status: String?,
        cursor: String?,
        limit: Int
    ): PageResponse<ProductionOrderDto> {
        val pageSize = support.normalizeLimit(limit)
        val afterId = support.decodeCursor(cursor)
        var condition = DSL.noCondition()

        support.parseOptionalId(projectId, "projectId")?.let { condition = condition.and(O_PROJECT_ID.eq(it)) }
        support.parseOptionalId(productModelId, "productModelId")?.let { condition = condition.and(O_MODEL_ID.eq(it)) }
        if (!status.isNullOrBlank()) {
            val parsedStatus = runCatching { ProductionOrderStatus.valueOf(status.trim().uppercase()) }.getOrNull()
                ?: throw ValidationException("Неизвестный статус заказа: $status")
            condition = condition.and(O_STATUS.eq(parsedStatus.name))
        }
        if (afterId != null) {
            condition = condition.and(O_ID.lt(afterId))
        }

        val rows = dsl.selectFrom(ORDERS)
            .where(condition)
            .orderBy(O_ID.desc())
            .limit(pageSize + 1)
            .fetch()

        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.take(pageSize) else rows
        val items = pageRows.map { loadOrderDto(it) }
        val nextCursor = if (hasMore) support.encodeCursor(pageRows.last().get(O_ID)!!) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    fun getOrder(id: Long): ProductionOrderDto {
        val row = dsl.selectFrom(ORDERS).where(O_ID.eq(id)).fetchOne()
            ?: throw NotFoundException("Производственный заказ #$id не найден")
        return loadOrderDto(row)
    }

    @Transactional
    fun planOrder(id: Long, request: ProductionOrderActionRequest, principal: SubjectPrincipal, traceId: String): ProductionOrderDto =
        transitionOrder(id, request.version, setOf(ProductionOrderStatus.DRAFT), ProductionOrderStatus.PLANNED, "PRODUCTION_ORDER_PLANNED", request.notes, principal, traceId)

    @Transactional
    fun startOrder(id: Long, request: ProductionOrderActionRequest, principal: SubjectPrincipal, traceId: String): ProductionOrderDto {
        val expectedVersion = support.parseVersion(request.version)
        val order = lockOrder(id)
        ensureOrderVersion(order, expectedVersion)
        val current = ProductionOrderStatus.valueOf(order.get(O_STATUS)!!)
        if (current != ProductionOrderStatus.PLANNED) {
            throw ConflictException("Запустить можно только заказ в статусе PLANNED (текущий: $current)", code = "INVALID_STATE")
        }

        val now = support.nowUtc()
        dsl.update(ORDERS)
            .set(O_STATUS, ProductionOrderStatus.IN_PROGRESS.name)
            .set(O_ACTUAL_START_AT, order.get(O_ACTUAL_START_AT) ?: now)
            .set(O_UPDATED_AT, now)
            .set(O_VERSION, expectedVersion + 1L)
            .where(O_ID.eq(id).and(O_VERSION.eq(expectedVersion)))
            .execute()

        // Activate first PENDING stage if present
        val firstPending = dsl.select(S_ID)
            .from(STAGES)
            .where(S_ORDER_ID.eq(id).and(S_STATUS.eq(ProductionStageStatus.PENDING.name)))
            .orderBy(S_SEQUENCE.asc())
            .limit(1)
            .fetchOne()
            ?.value1()

        if (firstPending != null) {
            dsl.update(STAGES)
                .set(S_STATUS, ProductionStageStatus.IN_PROGRESS.name)
                .set(S_ACTUAL_START_AT, now)
                .where(S_ID.eq(firstPending))
                .execute()
        }

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "PRODUCTION_ORDER_STARTED",
                entityType = "PRODUCTION_ORDER",
                entityId = id,
                traceId = traceId,
                details = mapOf("fromStatus" to current.name, "toStatus" to "IN_PROGRESS")
            )
        )
        return getOrder(id)
    }

    @Transactional
    fun holdOrder(id: Long, request: ProductionOrderActionRequest, principal: SubjectPrincipal, traceId: String): ProductionOrderDto =
        transitionOrder(id, request.version, setOf(ProductionOrderStatus.IN_PROGRESS), ProductionOrderStatus.ON_HOLD, "PRODUCTION_ORDER_HELD", request.notes, principal, traceId)

    @Transactional
    fun resumeOrder(id: Long, request: ProductionOrderActionRequest, principal: SubjectPrincipal, traceId: String): ProductionOrderDto =
        transitionOrder(id, request.version, setOf(ProductionOrderStatus.ON_HOLD), ProductionOrderStatus.IN_PROGRESS, "PRODUCTION_ORDER_RESUMED", request.notes, principal, traceId)

    @Transactional
    fun completeOrder(
        id: Long,
        request: CompleteProductionOrderRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ProductionOrderDto {
        val expectedVersion = support.parseVersion(request.version)
        val order = lockOrder(id)
        ensureOrderVersion(order, expectedVersion)
        val current = ProductionOrderStatus.valueOf(order.get(O_STATUS)!!)
        if (current != ProductionOrderStatus.IN_PROGRESS) {
            throw ConflictException("Завершить можно только заказ IN_PROGRESS (текущий: $current)", code = "INVALID_STATE")
        }

        val plannedQty = order.get(O_PLANNED_QTY)!!
        if (request.actualQuantity < 1 || request.actualQuantity > plannedQty) {
            throw ValidationException("Фактический выпуск должен быть от 1 до $plannedQty")
        }

        val openStages = dsl.fetchCount(
            DSL.selectFrom(STAGES)
                .where(S_ORDER_ID.eq(id).and(S_STATUS.`in`(ProductionStageStatus.PENDING.name, ProductionStageStatus.IN_PROGRESS.name)))
        )
        if (openStages > 0) {
            throw ConflictException("Невозможно завершить заказ: остались незавершённые этапы ($openStages)", code = "OPEN_STAGES")
        }

        val serials = request.serialNumbers.map { it.trim() }
        if (serials.any { it.isBlank() }) {
            throw ValidationException("Серийный номер не может быть пустым")
        }
        if (serials.size != request.actualQuantity) {
            throw ValidationException("Количество серийных номеров (${serials.size}) должно совпадать с фактическим выпуском (${request.actualQuantity})")
        }
        if (serials.distinct().size != serials.size) {
            throw ValidationException("В запросе обнаружены дублирующиеся серийные номера", code = "DUPLICATE_SERIAL")
        }
        val existingSerial = dsl.select(I_SERIAL_NUMBER)
            .from(INSTANCES)
            .where(I_SERIAL_NUMBER.`in`(serials))
            .limit(1)
            .fetchOne()
            ?.value1()
        if (existingSerial != null) {
            throw ConflictException("Серийный номер '$existingSerial' уже зарегистрирован", code = "SERIAL_EXISTS")
        }

        val now = support.nowUtc()
        val modelId = order.get(O_MODEL_ID)!!
        val revId = order.get(O_REVISION_ID)!!

        for (serial in serials) {
            dsl.insertInto(INSTANCES)
                .set(I_ORDER_ID, id)
                .set(I_MODEL_ID, modelId)
                .set(I_REVISION_ID, revId)
                .set(I_SERIAL_NUMBER, serial)
                .set(I_STATUS, ProductInstanceStatus.BUILT.name)
                .set(I_CREATED_BY, principal.userId)
                .set(I_CREATED_AT, now)
                .set(I_UPDATED_AT, now)
                .set(I_VERSION, 0L)
                .execute()
        }

        dsl.update(ORDERS)
            .set(O_STATUS, ProductionOrderStatus.COMPLETED.name)
            .set(O_ACTUAL_QTY, request.actualQuantity)
            .set(O_ACTUAL_END_AT, now)
            .set(O_UPDATED_AT, now)
            .set(O_VERSION, expectedVersion + 1L)
            .where(O_ID.eq(id).and(O_VERSION.eq(expectedVersion)))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "PRODUCTION_ORDER_COMPLETED",
                entityType = "PRODUCTION_ORDER",
                entityId = id,
                traceId = traceId,
                details = mapOf("actualQuantity" to request.actualQuantity, "serialsCount" to serials.size)
            )
        )
        return getOrder(id)
    }

    @Transactional
    fun closeOrder(id: Long, request: ProductionOrderActionRequest, principal: SubjectPrincipal, traceId: String): ProductionOrderDto =
        transitionOrder(id, request.version, setOf(ProductionOrderStatus.COMPLETED), ProductionOrderStatus.CLOSED, "PRODUCTION_ORDER_CLOSED", request.notes, principal, traceId)

    @Transactional
    fun cancelOrder(id: Long, request: CancelProductionOrderRequest, principal: SubjectPrincipal, traceId: String): ProductionOrderDto {
        val reason = request.reason.trim()
        if (reason.isBlank()) throw ValidationException("Причина отмены обязательна")
        val expectedVersion = support.parseVersion(request.version)
        val order = lockOrder(id)
        ensureOrderVersion(order, expectedVersion)
        val current = ProductionOrderStatus.valueOf(order.get(O_STATUS)!!)
        if (current !in setOf(ProductionOrderStatus.DRAFT, ProductionOrderStatus.PLANNED, ProductionOrderStatus.ON_HOLD)) {
            throw ConflictException("Отменить можно только заказ в статусе DRAFT, PLANNED или ON_HOLD (текущий: $current)", code = "INVALID_STATE")
        }
        val now = support.nowUtc()
        dsl.update(ORDERS)
            .set(O_STATUS, ProductionOrderStatus.CANCELLED.name)
            .set(O_CANCEL_REASON, reason)
            .set(O_UPDATED_AT, now)
            .set(O_VERSION, expectedVersion + 1L)
            .where(O_ID.eq(id).and(O_VERSION.eq(expectedVersion)))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "PRODUCTION_ORDER_CANCELLED",
                entityType = "PRODUCTION_ORDER",
                entityId = id,
                traceId = traceId,
                details = mapOf("fromStatus" to current.name, "reason" to reason)
            )
        )
        return getOrder(id)
    }

    @Transactional
    fun startStage(orderId: Long, stageId: Long, request: ProductionStageActionRequest, principal: SubjectPrincipal, traceId: String): ProductionOrderDto =
        transitionStage(orderId, stageId, ProductionStageStatus.PENDING, ProductionStageStatus.IN_PROGRESS, "PRODUCTION_STAGE_STARTED", request, principal, traceId)

    @Transactional
    fun completeStage(orderId: Long, stageId: Long, request: ProductionStageActionRequest, principal: SubjectPrincipal, traceId: String): ProductionOrderDto =
        transitionStage(orderId, stageId, ProductionStageStatus.IN_PROGRESS, ProductionStageStatus.COMPLETED, "PRODUCTION_STAGE_COMPLETED", request, principal, traceId)

    @Transactional
    fun skipStage(orderId: Long, stageId: Long, request: ProductionStageActionRequest, principal: SubjectPrincipal, traceId: String): ProductionOrderDto =
        transitionStage(orderId, stageId, ProductionStageStatus.PENDING, ProductionStageStatus.SKIPPED, "PRODUCTION_STAGE_SKIPPED", request, principal, traceId)

    fun listInstances(orderId: Long): List<ProductInstanceDto> {
        getOrder(orderId)
        return dsl.selectFrom(INSTANCES)
            .where(I_ORDER_ID.eq(orderId))
            .orderBy(I_ID.asc())
            .fetch { mapInstance(it) }
    }

    fun getInstanceDetail(instanceId: Long): ProductInstanceDetailDto {
        val row = dsl.selectFrom(INSTANCES).where(I_ID.eq(instanceId)).fetchOne()
            ?: throw NotFoundException("Экземпляр изделия #$instanceId не найден")

        val orderNumber = dsl.select(O_NUMBER).from(ORDERS).where(O_ID.eq(row.get(I_ORDER_ID))).fetchOne()?.value1()
        val modelRow = dsl.select(BomService.M_CODE, BomService.M_NAME).from(BomService.MODELS)
            .where(BomService.M_ID.eq(row.get(I_MODEL_ID))).fetchOne()

        val components = dsl.select(COMPONENTS.asterisk(), BomService.NOM_NAME)
            .from(COMPONENTS)
            .leftJoin(BomService.NOMENCLATURE).on(C_NOM_ID.eq(BomService.NOM_ID))
            .where(C_INSTANCE_ID.eq(instanceId))
            .orderBy(C_ID.asc())
            .fetch { r ->
                InstanceComponentDto(
                    id = r.get(C_ID).toString(),
                    instanceId = instanceId.toString(),
                    nomenclatureId = r.get(C_NOM_ID).toString(),
                    nomenclatureName = r.get(BomService.NOM_NAME),
                    lotId = r.get(C_LOT_ID)?.toString(),
                    serialId = r.get(C_SERIAL_ID)?.toString(),
                    quantity = support.formatDecimal(r.get(C_QUANTITY))!!,
                    unit = r.get(C_UNIT)!!,
                    installedBy = r.get(C_INSTALLED_BY).toString(),
                    installedAt = support.formatDateTime(r.get(C_INSTALLED_AT))!!
                )
            }

        val software = dsl.selectFrom(SOFTWARE)
            .where(SW_INSTANCE_ID.eq(instanceId))
            .orderBy(SW_ID.asc())
            .fetch { r ->
                InstanceSoftwareDto(
                    id = r.get(SW_ID).toString(),
                    instanceId = instanceId.toString(),
                    name = r.get(SW_NAME)!!,
                    version = r.get(SW_VERSION)!!,
                    checksum = r.get(SW_CHECKSUM),
                    notes = r.get(SW_NOTES),
                    installedBy = r.get(SW_INSTALLED_BY).toString(),
                    installedAt = support.formatDateTime(r.get(SW_INSTALLED_AT))!!
                )
            }

        val tests = dsl.selectFrom(TESTS)
            .where(T_INSTANCE_ID.eq(instanceId))
            .orderBy(T_ID.asc())
            .fetch { r ->
                InstanceTestDto(
                    id = r.get(T_ID).toString(),
                    instanceId = instanceId.toString(),
                    testName = r.get(T_NAME)!!,
                    result = InstanceTestResult.valueOf(r.get(T_RESULT)!!),
                    notes = r.get(T_NOTES),
                    testedBy = r.get(T_TESTED_BY).toString(),
                    testedAt = support.formatDateTime(r.get(T_TESTED_AT))!!,
                    resolved = r.get(T_RESOLVED)!!,
                    resolvedAt = support.formatDateTime(r.get(T_RESOLVED_AT))
                )
            }

        val remarks = dsl.selectFrom(REMARKS)
            .where(RM_INSTANCE_ID.eq(instanceId))
            .orderBy(RM_ID.asc())
            .fetch { r ->
                InstanceRemarkDto(
                    id = r.get(RM_ID).toString(),
                    instanceId = instanceId.toString(),
                    title = r.get(RM_TITLE)!!,
                    description = r.get(RM_DESCRIPTION),
                    severity = InstanceRemarkSeverity.valueOf(r.get(RM_SEVERITY)!!),
                    blocking = r.get(RM_BLOCKING)!!,
                    status = InstanceRemarkStatus.valueOf(r.get(RM_STATUS)!!),
                    createdBy = r.get(RM_CREATED_BY).toString(),
                    createdAt = support.formatDateTime(r.get(RM_CREATED_AT))!!,
                    resolvedBy = r.get(RM_RESOLVED_BY)?.toString(),
                    resolvedAt = support.formatDateTime(r.get(RM_RESOLVED_AT)),
                    resolutionNote = r.get(RM_RESOLUTION_NOTE)
                )
            }

        return ProductInstanceDetailDto(
            instance = mapInstance(row),
            orderNumber = orderNumber,
            productModelCode = modelRow?.get(BomService.M_CODE),
            productModelName = modelRow?.get(BomService.M_NAME),
            components = components,
            software = software,
            tests = tests,
            remarks = remarks
        )
    }

    @Transactional
    fun recordTest(
        instanceId: Long,
        request: RecordInstanceTestRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ProductInstanceDetailDto {
        val inst = lockInstance(instanceId)
        if (inst.get(I_STATUS) == ProductInstanceStatus.SHIPPED.name) {
            throw ConflictException("Нельзя добавить испытание после отгрузки экземпляра", code = "INSTANCE_SHIPPED")
        }
        val testId = dsl.insertInto(TESTS)
            .set(T_INSTANCE_ID, instanceId)
            .set(T_NAME, request.testName.trim())
            .set(T_RESULT, request.result.name)
            .set(T_NOTES, request.notes?.trim())
            .set(T_TESTED_BY, principal.userId)
            .set(T_TESTED_AT, support.nowUtc())
            .set(T_RESOLVED, request.result == InstanceTestResult.GOOD)
            .set(T_RESOLVED_AT, if (request.result == InstanceTestResult.GOOD) support.nowUtc() else null)
            .returningResult(T_ID)
            .fetchOne()!!.value1()!!

        // A GOOD repeat test with the same name resolves earlier unresolved NOT_GOOD tests of that name
        if (request.result == InstanceTestResult.GOOD) {
            dsl.update(TESTS)
                .set(T_RESOLVED, true)
                .set(T_RESOLVED_AT, support.nowUtc())
                .where(
                    T_INSTANCE_ID.eq(instanceId)
                        .and(T_NAME.eq(request.testName.trim()))
                        .and(T_RESULT.eq(InstanceTestResult.NOT_GOOD.name))
                        .and(T_RESOLVED.eq(false))
                )
                .execute()
        }

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "INSTANCE_TEST_RECORDED",
                entityType = "PRODUCT_INSTANCE",
                entityId = instanceId,
                traceId = traceId,
                details = mapOf("testId" to testId.toString(), "result" to request.result.name)
            )
        )
        return getInstanceDetail(instanceId)
    }

    @Transactional
    fun recordRemark(
        instanceId: Long,
        request: RecordInstanceRemarkRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ProductInstanceDetailDto {
        val inst = lockInstance(instanceId)
        if (inst.get(I_STATUS) == ProductInstanceStatus.SHIPPED.name) {
            throw ConflictException("Нельзя добавить замечание после отгрузки экземпляра", code = "INSTANCE_SHIPPED")
        }
        val isBlocking = request.blocking || request.severity in setOf(InstanceRemarkSeverity.CRITICAL, InstanceRemarkSeverity.BLOCKER)
        val remarkId = dsl.insertInto(REMARKS)
            .set(RM_INSTANCE_ID, instanceId)
            .set(RM_TITLE, request.title.trim())
            .set(RM_DESCRIPTION, request.description?.trim())
            .set(RM_SEVERITY, request.severity.name)
            .set(RM_BLOCKING, isBlocking)
            .set(RM_STATUS, InstanceRemarkStatus.OPEN.name)
            .set(RM_CREATED_BY, principal.userId)
            .set(RM_CREATED_AT, support.nowUtc())
            .returningResult(RM_ID)
            .fetchOne()!!.value1()!!

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "INSTANCE_REMARK_RECORDED",
                entityType = "PRODUCT_INSTANCE",
                entityId = instanceId,
                traceId = traceId,
                details = mapOf("remarkId" to remarkId.toString(), "severity" to request.severity.name, "blocking" to isBlocking)
            )
        )
        return getInstanceDetail(instanceId)
    }

    @Transactional
    fun addSoftware(
        instanceId: Long,
        request: AddInstanceSoftwareRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ProductInstanceDetailDto {
        lockInstance(instanceId)
        val swId = dsl.insertInto(SOFTWARE)
            .set(SW_INSTANCE_ID, instanceId)
            .set(SW_NAME, request.name.trim())
            .set(SW_VERSION, request.version.trim())
            .set(SW_CHECKSUM, request.checksum?.trim())
            .set(SW_NOTES, request.notes?.trim())
            .set(SW_INSTALLED_BY, principal.userId)
            .set(SW_INSTALLED_AT, support.nowUtc())
            .returningResult(SW_ID)
            .fetchOne()!!.value1()!!

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "INSTANCE_SOFTWARE_ADDED",
                entityType = "PRODUCT_INSTANCE",
                entityId = instanceId,
                traceId = traceId,
                details = mapOf("softwareId" to swId.toString(), "name" to request.name.trim(), "version" to request.version.trim())
            )
        )
        return getInstanceDetail(instanceId)
    }

    @Transactional
    fun resolveRemark(
        instanceId: Long,
        remarkId: Long,
        request: ResolveInstanceRemarkRequest?,
        principal: SubjectPrincipal,
        traceId: String
    ): ProductInstanceDetailDto {
        lockInstance(instanceId)
        val remark = dsl.selectFrom(REMARKS)
            .where(RM_ID.eq(remarkId).and(RM_INSTANCE_ID.eq(instanceId)))
            .fetchOne() ?: throw NotFoundException("Замечание #$remarkId не найдено у экземпляра #$instanceId")

        if (remark.get(RM_STATUS) == InstanceRemarkStatus.RESOLVED.name) {
            throw ConflictException("Замечание уже закрыто", code = "REMARK_ALREADY_RESOLVED")
        }

        dsl.update(REMARKS)
            .set(RM_STATUS, InstanceRemarkStatus.RESOLVED.name)
            .set(RM_RESOLVED_BY, principal.userId)
            .set(RM_RESOLVED_AT, support.nowUtc())
            .set(RM_RESOLUTION_NOTE, request?.resolutionNote?.trim())
            .where(RM_ID.eq(remarkId).and(RM_INSTANCE_ID.eq(instanceId)))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "INSTANCE_REMARK_RESOLVED",
                entityType = "PRODUCT_INSTANCE",
                entityId = instanceId,
                traceId = traceId,
                details = mapOf("remarkId" to remarkId.toString())
            )
        )
        return getInstanceDetail(instanceId)
    }

    @Transactional
    fun acceptInstance(instanceId: Long, principal: SubjectPrincipal, traceId: String): ProductInstanceDetailDto {
        val inst = lockInstance(instanceId)
        val status = ProductInstanceStatus.valueOf(inst.get(I_STATUS)!!)
        if (status != ProductInstanceStatus.BUILT) {
            throw ConflictException("Приёмка возможна только для экземпляра в статусе BUILT (текущий: $status)", code = "INVALID_STATE")
        }
        ensureNoQualityBlockers(instanceId)

        val now = support.nowUtc()
        dsl.update(INSTANCES)
            .set(I_STATUS, ProductInstanceStatus.ACCEPTED.name)
            .set(I_ACCEPTED_BY, principal.userId)
            .set(I_ACCEPTED_AT, now)
            .set(I_UPDATED_AT, now)
            .set(I_VERSION, inst.get(I_VERSION)!! + 1L)
            .where(I_ID.eq(instanceId))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "INSTANCE_ACCEPTED",
                entityType = "PRODUCT_INSTANCE",
                entityId = instanceId,
                traceId = traceId
            )
        )
        return getInstanceDetail(instanceId)
    }

    @Transactional
    fun shipInstance(
        instanceId: Long,
        request: ShipInstanceRequest?,
        principal: SubjectPrincipal,
        traceId: String
    ): ProductInstanceDetailDto {
        val inst = lockInstance(instanceId)
        if (request?.version != null) {
            val expected = support.parseVersion(request.version)
            if (inst.get(I_VERSION) != expected) {
                throw ConflictException("Экземпляр изменён другим пользователем", code = "VERSION_CONFLICT")
            }
        }
        val status = ProductInstanceStatus.valueOf(inst.get(I_STATUS)!!)
        if (status != ProductInstanceStatus.ACCEPTED) {
            throw ConflictException("Отгрузка возможна только из статуса ACCEPTED (текущий: $status)", code = "INVALID_STATE")
        }
        // Re-check remarks and failed tests right before shipment (07 §Производство и отгрузка)
        ensureNoQualityBlockers(instanceId)

        val now = support.nowUtc()
        dsl.update(INSTANCES)
            .set(I_STATUS, ProductInstanceStatus.SHIPPED.name)
            .set(I_SHIPPED_BY, principal.userId)
            .set(I_SHIPPED_AT, now)
            .set(I_SHIPPED_NOTE, request?.note?.trim())
            .set(I_UPDATED_AT, now)
            .set(I_VERSION, inst.get(I_VERSION)!! + 1L)
            .where(I_ID.eq(instanceId))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "INSTANCE_SHIPPED",
                entityType = "PRODUCT_INSTANCE",
                entityId = instanceId,
                traceId = traceId,
                details = mapOf("note" to request?.note?.trim())
            )
        )
        return getInstanceDetail(instanceId)
    }

    private fun ensureNoQualityBlockers(instanceId: Long) {
        val openBlockingRemarks = dsl.fetchCount(
            DSL.selectFrom(REMARKS)
                .where(
                    RM_INSTANCE_ID.eq(instanceId)
                        .and(RM_STATUS.eq(InstanceRemarkStatus.OPEN.name))
                        .and(RM_BLOCKING.eq(true).or(RM_SEVERITY.`in`(InstanceRemarkSeverity.CRITICAL.name, InstanceRemarkSeverity.BLOCKER.name)))
                )
        )
        if (openBlockingRemarks > 0) {
            throw ConflictException(
                "Операция заблокирована: есть открытые блокирующие/критические замечания ($openBlockingRemarks)",
                code = "BLOCKING_REMARKS_OPEN"
            )
        }
        val unresolvedFailedTests = dsl.fetchCount(
            DSL.selectFrom(TESTS)
                .where(
                    T_INSTANCE_ID.eq(instanceId)
                        .and(T_RESULT.eq(InstanceTestResult.NOT_GOOD.name))
                        .and(T_RESOLVED.eq(false))
                )
        )
        if (unresolvedFailedTests > 0) {
            throw ConflictException(
                "Операция заблокирована: есть незакрытые неудачные испытания ($unresolvedFailedTests)",
                code = "FAILED_TESTS_UNRESOLVED"
            )
        }
    }

    private fun transitionOrder(
        id: Long,
        versionStr: String,
        allowedFrom: Set<ProductionOrderStatus>,
        to: ProductionOrderStatus,
        action: String,
        notes: String?,
        principal: SubjectPrincipal,
        traceId: String
    ): ProductionOrderDto {
        val expectedVersion = support.parseVersion(versionStr)
        val order = lockOrder(id)
        ensureOrderVersion(order, expectedVersion)
        val current = ProductionOrderStatus.valueOf(order.get(O_STATUS)!!)
        if (current !in allowedFrom) {
            throw ConflictException("Недопустимый переход статуса заказа: $current -> $to", code = "INVALID_STATE")
        }
        val now = support.nowUtc()
        dsl.update(ORDERS)
            .set(O_STATUS, to.name)
            .set(O_NOTES, notes?.trim() ?: order.get(O_NOTES))
            .set(O_UPDATED_AT, now)
            .set(O_VERSION, expectedVersion + 1L)
            .where(O_ID.eq(id).and(O_VERSION.eq(expectedVersion)))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = action,
                entityType = "PRODUCTION_ORDER",
                entityId = id,
                traceId = traceId,
                details = mapOf("fromStatus" to current.name, "toStatus" to to.name)
            )
        )
        return getOrder(id)
    }

    private fun transitionStage(
        orderId: Long,
        stageId: Long,
        expectedStatus: ProductionStageStatus,
        toStatus: ProductionStageStatus,
        action: String,
        request: ProductionStageActionRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ProductionOrderDto {
        val order = lockOrder(orderId)
        if (request.orderVersion != null) {
            ensureOrderVersion(order, support.parseVersion(request.orderVersion, "orderVersion"))
        }
        val stage = dsl.selectFrom(STAGES)
            .where(S_ID.eq(stageId).and(S_ORDER_ID.eq(orderId)))
            .forUpdate()
            .fetchOne() ?: throw NotFoundException("Этап #$stageId не найден в заказе #$orderId")

        val current = ProductionStageStatus.valueOf(stage.get(S_STATUS)!!)
        if (current != expectedStatus) {
            throw ConflictException("Недопустимый переход этапа: $current -> $toStatus", code = "INVALID_STATE")
        }

        val now = support.nowUtc()
        val update = dsl.update(STAGES)
            .set(S_STATUS, toStatus.name)
            .set(S_NOTES, request.notes?.trim() ?: stage.get(S_NOTES))
        if (toStatus == ProductionStageStatus.IN_PROGRESS) {
            update.set(S_ACTUAL_START_AT, now)
        } else if (toStatus in setOf(ProductionStageStatus.COMPLETED, ProductionStageStatus.SKIPPED)) {
            update.set(S_ACTUAL_END_AT, now)
        }
        update.where(S_ID.eq(stageId)).execute()

        dsl.update(ORDERS)
            .set(O_UPDATED_AT, now)
            .set(O_VERSION, O_VERSION.plus(1L))
            .where(O_ID.eq(orderId))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = action,
                entityType = "PRODUCTION_ORDER_STAGE",
                entityId = stageId,
                traceId = traceId,
                details = mapOf("orderId" to orderId.toString(), "fromStatus" to current.name, "toStatus" to toStatus.name)
            )
        )
        return getOrder(orderId)
    }

    private fun loadOrderDto(row: Record): ProductionOrderDto {
        val orderId = row.get(O_ID)!!
        val stageRows = dsl.selectFrom(STAGES)
            .where(S_ORDER_ID.eq(orderId))
            .orderBy(S_SEQUENCE.asc())
            .fetch()

        val stageIds = stageRows.map { it.get(S_ID)!! }
        val assigneesByStage = if (stageIds.isEmpty()) {
            emptyMap()
        } else {
            dsl.select(ASSIGNEES.asterisk(), USR_FULL_NAME)
                .from(ASSIGNEES)
                .leftJoin(USERS).on(A_USER_ID.eq(USR_ID))
                .where(A_STAGE_ID.`in`(stageIds))
                .fetch()
                .groupBy({ it.get(A_STAGE_ID)!! }) { r ->
                    ProductionStageAssigneeDto(
                        id = r.get(A_ID).toString(),
                        userId = r.get(A_USER_ID).toString(),
                        userName = r.get(USR_FULL_NAME),
                        role = r.get(A_ROLE)!!
                    )
                }
        }

        val stages = stageRows.map { s ->
            val sid = s.get(S_ID)!!
            ProductionOrderStageDto(
                id = sid.toString(),
                orderId = orderId.toString(),
                stageType = s.get(S_TYPE)!!,
                name = s.get(S_NAME)!!,
                sequence = s.get(S_SEQUENCE)!!,
                status = ProductionStageStatus.valueOf(s.get(S_STATUS)!!),
                plannedStartAt = support.formatDateTime(s.get(S_PLANNED_START_AT)),
                plannedEndAt = support.formatDateTime(s.get(S_PLANNED_END_AT)),
                actualStartAt = support.formatDateTime(s.get(S_ACTUAL_START_AT)),
                actualEndAt = support.formatDateTime(s.get(S_ACTUAL_END_AT)),
                notes = s.get(S_NOTES),
                assignees = assigneesByStage[sid].orEmpty()
            )
        }

        return ProductionOrderDto(
            id = orderId.toString(),
            number = row.get(O_NUMBER)!!,
            projectId = row.get(O_PROJECT_ID).toString(),
            productModelId = row.get(O_MODEL_ID).toString(),
            bomRevisionId = row.get(O_REVISION_ID).toString(),
            plannedQuantity = row.get(O_PLANNED_QTY)!!,
            actualQuantity = row.get(O_ACTUAL_QTY),
            status = ProductionOrderStatus.valueOf(row.get(O_STATUS)!!),
            responsibleId = row.get(O_RESPONSIBLE_ID).toString(),
            departmentId = row.get(O_DEPARTMENT_ID)?.toString(),
            plannedStartAt = support.formatDateTime(row.get(O_PLANNED_START_AT)),
            plannedEndAt = support.formatDateTime(row.get(O_PLANNED_END_AT)),
            actualStartAt = support.formatDateTime(row.get(O_ACTUAL_START_AT)),
            actualEndAt = support.formatDateTime(row.get(O_ACTUAL_END_AT)),
            cancelReason = row.get(O_CANCEL_REASON),
            notes = row.get(O_NOTES),
            createdBy = row.get(O_CREATED_BY).toString(),
            createdAt = support.formatDateTime(row.get(O_CREATED_AT))!!,
            updatedAt = support.formatDateTime(row.get(O_UPDATED_AT))!!,
            version = row.get(O_VERSION).toString(),
            stages = stages
        )
    }

    private fun mapInstance(row: Record) = ProductInstanceDto(
        id = row.get(I_ID).toString(),
        orderId = row.get(I_ORDER_ID).toString(),
        productModelId = row.get(I_MODEL_ID).toString(),
        bomRevisionId = row.get(I_REVISION_ID).toString(),
        serialNumber = row.get(I_SERIAL_NUMBER)!!,
        status = ProductInstanceStatus.valueOf(row.get(I_STATUS)!!),
        acceptedBy = row.get(I_ACCEPTED_BY)?.toString(),
        acceptedAt = support.formatDateTime(row.get(I_ACCEPTED_AT)),
        shippedBy = row.get(I_SHIPPED_BY)?.toString(),
        shippedAt = support.formatDateTime(row.get(I_SHIPPED_AT)),
        shippedNote = row.get(I_SHIPPED_NOTE),
        createdBy = row.get(I_CREATED_BY).toString(),
        createdAt = support.formatDateTime(row.get(I_CREATED_AT))!!,
        updatedAt = support.formatDateTime(row.get(I_UPDATED_AT))!!,
        version = row.get(I_VERSION).toString()
    )

    internal fun lockOrder(id: Long): Record =
        dsl.selectFrom(ORDERS).where(O_ID.eq(id)).forUpdate().fetchOne()
            ?: throw NotFoundException("Производственный заказ #$id не найден")

    private fun lockInstance(id: Long): Record =
        dsl.selectFrom(INSTANCES).where(I_ID.eq(id)).forUpdate().fetchOne()
            ?: throw NotFoundException("Экземпляр изделия #$id не найден")

    private fun ensureOrderVersion(order: Record, expected: Long) {
        val actual = order.get(O_VERSION)!!
        if (actual != expected) {
            throw ConflictException(
                "Производственный заказ изменён другим пользователем",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to actual.toString())
            )
        }
    }

    private fun generateOrderNumber(): String {
        val suffix = UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
        return "PO-$suffix"
    }

    companion object {
        val ORDERS = DSL.table(DSL.name("production", "production_orders"))
        val O_ID = DSL.field(DSL.name("production", "production_orders", "id"), Long::class.javaObjectType)
        val O_NUMBER = DSL.field(DSL.name("production", "production_orders", "number"), String::class.java)
        val O_PROJECT_ID = DSL.field(DSL.name("production", "production_orders", "project_id"), Long::class.javaObjectType)
        val O_MODEL_ID = DSL.field(DSL.name("production", "production_orders", "product_model_id"), Long::class.javaObjectType)
        val O_REVISION_ID = DSL.field(DSL.name("production", "production_orders", "bom_revision_id"), Long::class.javaObjectType)
        val O_PLANNED_QTY = DSL.field(DSL.name("production", "production_orders", "planned_quantity"), Int::class.javaObjectType)
        val O_ACTUAL_QTY = DSL.field(DSL.name("production", "production_orders", "actual_quantity"), Int::class.javaObjectType)
        val O_STATUS = DSL.field(DSL.name("production", "production_orders", "status"), String::class.java)
        val O_RESPONSIBLE_ID = DSL.field(DSL.name("production", "production_orders", "responsible_id"), Long::class.javaObjectType)
        val O_DEPARTMENT_ID = DSL.field(DSL.name("production", "production_orders", "department_id"), Long::class.javaObjectType)
        val O_PLANNED_START_AT = DSL.field(DSL.name("production", "production_orders", "planned_start_at"), OffsetDateTime::class.java)
        val O_PLANNED_END_AT = DSL.field(DSL.name("production", "production_orders", "planned_end_at"), OffsetDateTime::class.java)
        val O_ACTUAL_START_AT = DSL.field(DSL.name("production", "production_orders", "actual_start_at"), OffsetDateTime::class.java)
        val O_ACTUAL_END_AT = DSL.field(DSL.name("production", "production_orders", "actual_end_at"), OffsetDateTime::class.java)
        val O_CANCEL_REASON = DSL.field(DSL.name("production", "production_orders", "cancel_reason"), String::class.java)
        val O_NOTES = DSL.field(DSL.name("production", "production_orders", "notes"), String::class.java)
        val O_CREATED_BY = DSL.field(DSL.name("production", "production_orders", "created_by"), Long::class.javaObjectType)
        val O_CREATED_AT = DSL.field(DSL.name("production", "production_orders", "created_at"), OffsetDateTime::class.java)
        val O_UPDATED_AT = DSL.field(DSL.name("production", "production_orders", "updated_at"), OffsetDateTime::class.java)
        val O_VERSION = DSL.field(DSL.name("production", "production_orders", "version"), Long::class.javaObjectType)

        val STAGES = DSL.table(DSL.name("production", "production_order_stages"))
        val S_ID = DSL.field(DSL.name("production", "production_order_stages", "id"), Long::class.javaObjectType)
        val S_ORDER_ID = DSL.field(DSL.name("production", "production_order_stages", "order_id"), Long::class.javaObjectType)
        val S_TYPE = DSL.field(DSL.name("production", "production_order_stages", "stage_type"), String::class.java)
        val S_NAME = DSL.field(DSL.name("production", "production_order_stages", "name"), String::class.java)
        val S_SEQUENCE = DSL.field(DSL.name("production", "production_order_stages", "sequence"), Int::class.javaObjectType)
        val S_STATUS = DSL.field(DSL.name("production", "production_order_stages", "status"), String::class.java)
        val S_PLANNED_START_AT = DSL.field(DSL.name("production", "production_order_stages", "planned_start_at"), OffsetDateTime::class.java)
        val S_PLANNED_END_AT = DSL.field(DSL.name("production", "production_order_stages", "planned_end_at"), OffsetDateTime::class.java)
        val S_ACTUAL_START_AT = DSL.field(DSL.name("production", "production_order_stages", "actual_start_at"), OffsetDateTime::class.java)
        val S_ACTUAL_END_AT = DSL.field(DSL.name("production", "production_order_stages", "actual_end_at"), OffsetDateTime::class.java)
        val S_NOTES = DSL.field(DSL.name("production", "production_order_stages", "notes"), String::class.java)

        val ASSIGNEES = DSL.table(DSL.name("production", "production_stage_assignees"))
        val A_ID = DSL.field(DSL.name("production", "production_stage_assignees", "id"), Long::class.javaObjectType)
        val A_STAGE_ID = DSL.field(DSL.name("production", "production_stage_assignees", "stage_id"), Long::class.javaObjectType)
        val A_USER_ID = DSL.field(DSL.name("production", "production_stage_assignees", "user_id"), Long::class.javaObjectType)
        val A_ROLE = DSL.field(DSL.name("production", "production_stage_assignees", "role"), String::class.java)

        val INSTANCES = DSL.table(DSL.name("production", "product_instances"))
        val I_ID = DSL.field(DSL.name("production", "product_instances", "id"), Long::class.javaObjectType)
        val I_ORDER_ID = DSL.field(DSL.name("production", "product_instances", "order_id"), Long::class.javaObjectType)
        val I_MODEL_ID = DSL.field(DSL.name("production", "product_instances", "product_model_id"), Long::class.javaObjectType)
        val I_REVISION_ID = DSL.field(DSL.name("production", "product_instances", "bom_revision_id"), Long::class.javaObjectType)
        val I_SERIAL_NUMBER = DSL.field(DSL.name("production", "product_instances", "serial_number"), String::class.java)
        val I_STATUS = DSL.field(DSL.name("production", "product_instances", "status"), String::class.java)
        val I_ACCEPTED_BY = DSL.field(DSL.name("production", "product_instances", "accepted_by"), Long::class.javaObjectType)
        val I_ACCEPTED_AT = DSL.field(DSL.name("production", "product_instances", "accepted_at"), OffsetDateTime::class.java)
        val I_SHIPPED_BY = DSL.field(DSL.name("production", "product_instances", "shipped_by"), Long::class.javaObjectType)
        val I_SHIPPED_AT = DSL.field(DSL.name("production", "product_instances", "shipped_at"), OffsetDateTime::class.java)
        val I_SHIPPED_NOTE = DSL.field(DSL.name("production", "product_instances", "shipped_note"), String::class.java)
        val I_CREATED_BY = DSL.field(DSL.name("production", "product_instances", "created_by"), Long::class.javaObjectType)
        val I_CREATED_AT = DSL.field(DSL.name("production", "product_instances", "created_at"), OffsetDateTime::class.java)
        val I_UPDATED_AT = DSL.field(DSL.name("production", "product_instances", "updated_at"), OffsetDateTime::class.java)
        val I_VERSION = DSL.field(DSL.name("production", "product_instances", "version"), Long::class.javaObjectType)

        val COMPONENTS = DSL.table(DSL.name("production", "instance_components"))
        val C_ID = DSL.field(DSL.name("production", "instance_components", "id"), Long::class.javaObjectType)
        val C_INSTANCE_ID = DSL.field(DSL.name("production", "instance_components", "instance_id"), Long::class.javaObjectType)
        val C_NOM_ID = DSL.field(DSL.name("production", "instance_components", "nomenclature_id"), Long::class.javaObjectType)
        val C_LOT_ID = DSL.field(DSL.name("production", "instance_components", "lot_id"), Long::class.javaObjectType)
        val C_SERIAL_ID = DSL.field(DSL.name("production", "instance_components", "serial_id"), Long::class.javaObjectType)
        val C_QUANTITY = DSL.field(DSL.name("production", "instance_components", "quantity"), BigDecimal::class.java)
        val C_UNIT = DSL.field(DSL.name("production", "instance_components", "unit"), String::class.java)
        val C_INSTALLED_BY = DSL.field(DSL.name("production", "instance_components", "installed_by"), Long::class.javaObjectType)
        val C_INSTALLED_AT = DSL.field(DSL.name("production", "instance_components", "installed_at"), OffsetDateTime::class.java)

        val SOFTWARE = DSL.table(DSL.name("production", "instance_software"))
        val SW_ID = DSL.field(DSL.name("production", "instance_software", "id"), Long::class.javaObjectType)
        val SW_INSTANCE_ID = DSL.field(DSL.name("production", "instance_software", "instance_id"), Long::class.javaObjectType)
        val SW_NAME = DSL.field(DSL.name("production", "instance_software", "name"), String::class.java)
        val SW_VERSION = DSL.field(DSL.name("production", "instance_software", "version"), String::class.java)
        val SW_CHECKSUM = DSL.field(DSL.name("production", "instance_software", "checksum"), String::class.java)
        val SW_NOTES = DSL.field(DSL.name("production", "instance_software", "notes"), String::class.java)
        val SW_INSTALLED_BY = DSL.field(DSL.name("production", "instance_software", "installed_by"), Long::class.javaObjectType)
        val SW_INSTALLED_AT = DSL.field(DSL.name("production", "instance_software", "installed_at"), OffsetDateTime::class.java)

        val TESTS = DSL.table(DSL.name("production", "instance_tests"))
        val T_ID = DSL.field(DSL.name("production", "instance_tests", "id"), Long::class.javaObjectType)
        val T_INSTANCE_ID = DSL.field(DSL.name("production", "instance_tests", "instance_id"), Long::class.javaObjectType)
        val T_NAME = DSL.field(DSL.name("production", "instance_tests", "test_name"), String::class.java)
        val T_RESULT = DSL.field(DSL.name("production", "instance_tests", "result"), String::class.java)
        val T_NOTES = DSL.field(DSL.name("production", "instance_tests", "notes"), String::class.java)
        val T_TESTED_BY = DSL.field(DSL.name("production", "instance_tests", "tested_by"), Long::class.javaObjectType)
        val T_TESTED_AT = DSL.field(DSL.name("production", "instance_tests", "tested_at"), OffsetDateTime::class.java)
        val T_RESOLVED = DSL.field(DSL.name("production", "instance_tests", "resolved"), Boolean::class.javaObjectType)
        val T_RESOLVED_AT = DSL.field(DSL.name("production", "instance_tests", "resolved_at"), OffsetDateTime::class.java)

        val REMARKS = DSL.table(DSL.name("production", "instance_remarks"))
        val RM_ID = DSL.field(DSL.name("production", "instance_remarks", "id"), Long::class.javaObjectType)
        val RM_INSTANCE_ID = DSL.field(DSL.name("production", "instance_remarks", "instance_id"), Long::class.javaObjectType)
        val RM_TITLE = DSL.field(DSL.name("production", "instance_remarks", "title"), String::class.java)
        val RM_DESCRIPTION = DSL.field(DSL.name("production", "instance_remarks", "description"), String::class.java)
        val RM_SEVERITY = DSL.field(DSL.name("production", "instance_remarks", "severity"), String::class.java)
        val RM_BLOCKING = DSL.field(DSL.name("production", "instance_remarks", "blocking"), Boolean::class.javaObjectType)
        val RM_STATUS = DSL.field(DSL.name("production", "instance_remarks", "status"), String::class.java)
        val RM_CREATED_BY = DSL.field(DSL.name("production", "instance_remarks", "created_by"), Long::class.javaObjectType)
        val RM_CREATED_AT = DSL.field(DSL.name("production", "instance_remarks", "created_at"), OffsetDateTime::class.java)
        val RM_RESOLVED_BY = DSL.field(DSL.name("production", "instance_remarks", "resolved_by"), Long::class.javaObjectType)
        val RM_RESOLVED_AT = DSL.field(DSL.name("production", "instance_remarks", "resolved_at"), OffsetDateTime::class.java)
        val RM_RESOLUTION_NOTE = DSL.field(DSL.name("production", "instance_remarks", "resolution_note"), String::class.java)

        val PROJECTS = DSL.table(DSL.name("planning", "projects"))
        val PRJ_ID = DSL.field(DSL.name("planning", "projects", "id"), Long::class.javaObjectType)
        val USERS = DSL.table(DSL.name("iam", "users"))
        val USR_ID = DSL.field(DSL.name("iam", "users", "id"), Long::class.javaObjectType)
        val USR_FULL_NAME = DSL.field(DSL.name("iam", "users", "full_name"), String::class.java)
        val DEPARTMENTS = DSL.table(DSL.name("iam", "departments"))
        val DEP_ID = DSL.field(DSL.name("iam", "departments", "id"), Long::class.javaObjectType)
    }
}
