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
import org.supply.production.api.BomDiffItemDto
import org.supply.production.api.BomExplodeLineDto
import org.supply.production.api.BomExplodeReportDto
import org.supply.production.api.BomExplodeRequest
import org.supply.production.api.BomExplodeTotalDto
import org.supply.production.api.BomLineDto
import org.supply.production.api.BomRevisionDiffDto
import org.supply.production.api.BomRevisionDto
import org.supply.production.api.BomRevisionStatus
import org.supply.production.api.BomRevisionTransitionRequest
import org.supply.production.api.BomWhereUsedItemDto
import org.supply.production.api.CopyBomRevisionRequest
import org.supply.production.api.CreateBomLineRequest
import org.supply.production.api.CreateBomRevisionRequest
import org.supply.production.api.CreateProductModelRequest
import org.supply.production.api.ProductModelDto
import org.supply.production.api.UpdateBomLineRequest
import org.supply.production.api.UpdateProductModelRequest
import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime

@Service
class BomService(
    private val dsl: DSLContext,
    private val support: ProductionSupport,
    private val auditService: AuditService
) {

    @Transactional
    fun createModel(request: CreateProductModelRequest, principal: SubjectPrincipal, traceId: String): ProductModelDto {
        val code = request.code.trim()
        val name = request.name.trim()
        if (code.isBlank() || name.isBlank()) {
            throw ValidationException("Код и название модели обязательны")
        }
        val exists = dsl.fetchExists(
            DSL.selectOne().from(MODELS).where(DSL.lower(M_CODE).eq(code.lowercase()))
        )
        if (exists) {
            throw ConflictException("Модель с кодом '$code' уже существует", code = "MODEL_CODE_EXISTS")
        }
        val nomId = support.parseOptionalId(request.nomenclatureId, "nomenclatureId")
        if (nomId != null) ensureNomenclatureExists(nomId)

        val now = support.nowUtc()
        val id = dsl.insertInto(MODELS)
            .set(M_CODE, code)
            .set(M_NAME, name)
            .set(M_DESCRIPTION, request.description?.trim())
            .set(M_NOMENCLATURE_ID, nomId)
            .set(M_ACTIVE, request.active)
            .set(M_CREATED_BY, principal.userId)
            .set(M_CREATED_AT, now)
            .set(M_UPDATED_AT, now)
            .set(M_VERSION, 0L)
            .returningResult(M_ID)
            .fetchOne()!!.value1()!!

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "BOM_MODEL_CREATED",
                entityType = "PRODUCT_MODEL",
                entityId = id,
                traceId = traceId,
                details = mapOf("code" to code, "name" to name)
            )
        )
        return getModel(id)
    }

    fun listModels(
        search: String?,
        active: Boolean?,
        cursor: String?,
        limit: Int
    ): PageResponse<ProductModelDto> {
        val pageSize = support.normalizeLimit(limit)
        val afterId = support.decodeCursor(cursor)

        var condition = DSL.noCondition()
        if (active != null) {
            condition = condition.and(M_ACTIVE.eq(active))
        }
        if (!search.isNullOrBlank()) {
            val pattern = "%${search.trim().lowercase()}%"
            condition = condition.and(
                DSL.lower(M_CODE).like(pattern).or(DSL.lower(M_NAME).like(pattern))
            )
        }
        if (afterId != null) {
            condition = condition.and(M_ID.lt(afterId))
        }

        val rows = dsl.selectFrom(MODELS)
            .where(condition)
            .orderBy(M_ID.desc())
            .limit(pageSize + 1)
            .fetch()

        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.take(pageSize) else rows
        val items = pageRows.map { mapModel(it) }
        val nextCursor = if (hasMore) support.encodeCursor(pageRows.last().get(M_ID)!!) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    fun getModel(id: Long): ProductModelDto {
        val row = dsl.selectFrom(MODELS).where(M_ID.eq(id)).fetchOne()
            ?: throw NotFoundException("Модель изделия #$id не найдена")
        return mapModel(row)
    }

    @Transactional
    fun updateModel(
        id: Long,
        request: UpdateProductModelRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ProductModelDto {
        val expectedVersion = support.parseVersion(request.version)
        val existing = dsl.selectFrom(MODELS).where(M_ID.eq(id)).forUpdate().fetchOne()
            ?: throw NotFoundException("Модель изделия #$id не найдена")

        if (existing.get(M_VERSION) != expectedVersion) {
            throw ConflictException(
                "Модель изделия изменена другим пользователем",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to existing.get(M_VERSION).toString())
            )
        }

        val nomId = if (request.nomenclatureId != null) {
            support.parseOptionalId(request.nomenclatureId, "nomenclatureId")?.also { ensureNomenclatureExists(it) }
        } else {
            existing.get(M_NOMENCLATURE_ID)
        }

        val updatedName = request.name?.trim() ?: existing.get(M_NAME)!!
        if (updatedName.isBlank()) throw ValidationException("Название модели не может быть пустым")

        val affected = dsl.update(MODELS)
            .set(M_NAME, updatedName)
            .set(M_DESCRIPTION, request.description?.trim() ?: existing.get(M_DESCRIPTION))
            .set(M_NOMENCLATURE_ID, nomId)
            .set(M_ACTIVE, request.active ?: existing.get(M_ACTIVE)!!)
            .set(M_UPDATED_AT, support.nowUtc())
            .set(M_VERSION, expectedVersion + 1L)
            .where(M_ID.eq(id).and(M_VERSION.eq(expectedVersion)))
            .execute()

        if (affected == 0) {
            throw ConflictException("Конфликт версии при обновлении модели", code = "VERSION_CONFLICT")
        }

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "BOM_MODEL_UPDATED",
                entityType = "PRODUCT_MODEL",
                entityId = id,
                traceId = traceId,
                details = mapOf("name" to updatedName, "version" to (expectedVersion + 1L).toString())
            )
        )
        return getModel(id)
    }

    @Transactional
    fun createRevision(
        modelId: Long,
        request: CreateBomRevisionRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): BomRevisionDto {
        ensureModelExists(modelId)
        val revNumber = request.revisionNumber.trim()
        val revName = request.name.trim()
        if (revNumber.isBlank() || revName.isBlank()) {
            throw ValidationException("Номер и название ревизии обязательны")
        }
        val exists = dsl.fetchExists(
            DSL.selectOne().from(REVISIONS)
                .where(R_MODEL_ID.eq(modelId).and(R_NUMBER.eq(revNumber)))
        )
        if (exists) {
            throw ConflictException("Ревизия '$revNumber' уже существует для модели #$modelId", code = "REVISION_EXISTS")
        }

        val effectiveFrom = support.parseOptionalDate(request.effectiveFrom, "effectiveFrom")
        val effectiveTo = support.parseOptionalDate(request.effectiveTo, "effectiveTo")
        if (effectiveFrom != null && effectiveTo != null && effectiveTo < effectiveFrom) {
            throw ValidationException("Дата окончания действия не может быть раньше даты начала")
        }

        val now = support.nowUtc()
        val id = dsl.insertInto(REVISIONS)
            .set(R_MODEL_ID, modelId)
            .set(R_NUMBER, revNumber)
            .set(R_NAME, revName)
            .set(R_DESCRIPTION, request.description?.trim())
            .set(R_STATUS, BomRevisionStatus.DRAFT.name)
            .set(R_EFFECTIVE_FROM, effectiveFrom)
            .set(R_EFFECTIVE_TO, effectiveTo)
            .set(R_CREATED_BY, principal.userId)
            .set(R_CREATED_AT, now)
            .set(R_UPDATED_AT, now)
            .set(R_VERSION, 0L)
            .returningResult(R_ID)
            .fetchOne()!!.value1()!!

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "BOM_REVISION_CREATED",
                entityType = "BOM_REVISION",
                entityId = id,
                traceId = traceId,
                details = mapOf("modelId" to modelId.toString(), "revisionNumber" to revNumber)
            )
        )
        return getRevision(id)
    }

    fun listRevisions(modelId: Long): List<BomRevisionDto> {
        ensureModelExists(modelId)
        return dsl.selectFrom(REVISIONS)
            .where(R_MODEL_ID.eq(modelId))
            .orderBy(R_ID.desc())
            .fetch { mapRevision(it) }
    }

    fun getRevision(id: Long): BomRevisionDto {
        val row = dsl.selectFrom(REVISIONS).where(R_ID.eq(id)).fetchOne()
            ?: throw NotFoundException("Ревизия BOM #$id не найдена")
        return mapRevision(row)
    }

    @Transactional
    fun copyRevision(
        sourceRevisionId: Long,
        request: CopyBomRevisionRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): BomRevisionDto {
        val source = dsl.selectFrom(REVISIONS).where(R_ID.eq(sourceRevisionId)).fetchOne()
            ?: throw NotFoundException("Ревизия BOM #$sourceRevisionId не найдена")

        val modelId = source.get(R_MODEL_ID)!!
        val newRevNumber = request.revisionNumber.trim()
        val exists = dsl.fetchExists(
            DSL.selectOne().from(REVISIONS)
                .where(R_MODEL_ID.eq(modelId).and(R_NUMBER.eq(newRevNumber)))
        )
        if (exists) {
            throw ConflictException("Ревизия '$newRevNumber' уже существует для модели #$modelId", code = "REVISION_EXISTS")
        }

        val now = support.nowUtc()
        val newRevId = dsl.insertInto(REVISIONS)
            .set(R_MODEL_ID, modelId)
            .set(R_NUMBER, newRevNumber)
            .set(R_NAME, request.name?.trim()?.takeIf { it.isNotBlank() } ?: "${source.get(R_NAME)} (копия)")
            .set(R_DESCRIPTION, request.description?.trim() ?: source.get(R_DESCRIPTION))
            .set(R_STATUS, BomRevisionStatus.DRAFT.name)
            .set(R_CREATED_BY, principal.userId)
            .set(R_CREATED_AT, now)
            .set(R_UPDATED_AT, now)
            .set(R_VERSION, 0L)
            .returningResult(R_ID)
            .fetchOne()!!.value1()!!

        val sourceLines = dsl.selectFrom(LINES)
            .where(L_REVISION_ID.eq(sourceRevisionId))
            .orderBy(L_LEVEL.asc(), L_SORT_ORDER.asc(), L_ID.asc())
            .fetch()

        val oldToNew = mutableMapOf<Long, Long>()
        // First pass: insert without substitute/parent links resolved lazily in level order
        for (line in sourceLines) {
            val oldId = line.get(L_ID)!!
            val newParentId = line.get(L_PARENT_LINE_ID)?.let { oldToNew[it] }
            val newSubId = line.get(L_SUBSTITUTE_OF_LINE_ID)?.let { oldToNew[it] }
            val newId = dsl.insertInto(LINES)
                .set(L_REVISION_ID, newRevId)
                .set(L_PARENT_LINE_ID, newParentId)
                .set(L_PARENT_NOM_ID, line.get(L_PARENT_NOM_ID))
                .set(L_CHILD_NOM_ID, line.get(L_CHILD_NOM_ID))
                .set(L_SUBSTITUTE_OF_LINE_ID, newSubId)
                .set(L_LEVEL, line.get(L_LEVEL))
                .set(L_SORT_ORDER, line.get(L_SORT_ORDER))
                .set(L_QUANTITY, line.get(L_QUANTITY))
                .set(L_UNIT, line.get(L_UNIT))
                .set(L_CONSUMPTION_RATE, line.get(L_CONSUMPTION_RATE))
                .set(L_LOSS_PCT, line.get(L_LOSS_PCT))
                .set(L_IS_OPTIONAL, line.get(L_IS_OPTIONAL))
                .set(L_NOTES, line.get(L_NOTES))
                .set(L_CREATED_AT, now)
                .set(L_UPDATED_AT, now)
                .returningResult(L_ID)
                .fetchOne()!!.value1()!!
            oldToNew[oldId] = newId
        }
        // Second pass: ensure any forward-referenced substitute_of_line_id / parent_line_id are mapped
        for (line in sourceLines) {
            val oldId = line.get(L_ID)!!
            val newId = oldToNew[oldId]!!
            val oldParent = line.get(L_PARENT_LINE_ID)
            val oldSub = line.get(L_SUBSTITUTE_OF_LINE_ID)
            if (oldParent != null || oldSub != null) {
                dsl.update(LINES)
                    .set(L_PARENT_LINE_ID, oldParent?.let { oldToNew[it] })
                    .set(L_SUBSTITUTE_OF_LINE_ID, oldSub?.let { oldToNew[it] })
                    .where(L_ID.eq(newId))
                    .execute()
            }
        }

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "BOM_REVISION_COPIED",
                entityType = "BOM_REVISION",
                entityId = newRevId,
                traceId = traceId,
                details = mapOf("sourceRevisionId" to sourceRevisionId.toString(), "revisionNumber" to newRevNumber)
            )
        )
        return getRevision(newRevId)
    }

    @Transactional
    fun approveRevision(
        id: Long,
        request: BomRevisionTransitionRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): BomRevisionDto {
        val expectedVersion = support.parseVersion(request.version)
        val rev = lockRevision(id)
        ensureVersion(rev, expectedVersion)
        val status = rev.get(R_STATUS)!!
        if (status != BomRevisionStatus.DRAFT.name) {
            throw ConflictException("Утвердить можно только ревизию DRAFT (текущий статус: $status)", code = "INVALID_STATE")
        }

        val lines = loadCalculatorInputs(id)
        BomExplosionCalculator.validate(lines)

        val now = support.nowUtc()
        dsl.update(REVISIONS)
            .set(R_STATUS, BomRevisionStatus.APPROVED.name)
            .set(R_APPROVED_BY, principal.userId)
            .set(R_APPROVED_AT, now)
            .set(R_UPDATED_AT, now)
            .set(R_VERSION, expectedVersion + 1L)
            .where(R_ID.eq(id).and(R_VERSION.eq(expectedVersion)))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "BOM_REVISION_APPROVED",
                entityType = "BOM_REVISION",
                entityId = id,
                traceId = traceId,
                details = mapOf("fromStatus" to status, "toStatus" to "APPROVED")
            )
        )
        return getRevision(id)
    }

    @Transactional
    fun activateRevision(
        id: Long,
        request: BomRevisionTransitionRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): BomRevisionDto {
        val expectedVersion = support.parseVersion(request.version)
        val rev = lockRevision(id)
        ensureVersion(rev, expectedVersion)
        val status = rev.get(R_STATUS)!!
        if (status != BomRevisionStatus.APPROVED.name) {
            throw ConflictException("Активировать можно только ревизию APPROVED (текущий статус: $status)", code = "INVALID_STATE")
        }

        val modelId = rev.get(R_MODEL_ID)!!
        val now = support.nowUtc()

        // Replace previous ACTIVE revision for the same product model atomically
        dsl.update(REVISIONS)
            .set(R_STATUS, BomRevisionStatus.REPLACED.name)
            .set(R_UPDATED_AT, now)
            .set(R_VERSION, R_VERSION.plus(1L))
            .where(R_MODEL_ID.eq(modelId).and(R_STATUS.eq(BomRevisionStatus.ACTIVE.name)))
            .execute()

        dsl.update(REVISIONS)
            .set(R_STATUS, BomRevisionStatus.ACTIVE.name)
            .set(R_UPDATED_AT, now)
            .set(R_VERSION, expectedVersion + 1L)
            .where(R_ID.eq(id).and(R_VERSION.eq(expectedVersion)))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "BOM_REVISION_ACTIVATED",
                entityType = "BOM_REVISION",
                entityId = id,
                traceId = traceId,
                details = mapOf("modelId" to modelId.toString(), "toStatus" to "ACTIVE")
            )
        )
        return getRevision(id)
    }

    @Transactional
    fun replaceRevision(
        id: Long,
        request: BomRevisionTransitionRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): BomRevisionDto {
        val expectedVersion = support.parseVersion(request.version)
        val rev = lockRevision(id)
        ensureVersion(rev, expectedVersion)
        val status = rev.get(R_STATUS)!!
        if (status !in setOf(BomRevisionStatus.APPROVED.name, BomRevisionStatus.ACTIVE.name)) {
            throw ConflictException("Заменить можно только ревизию APPROVED или ACTIVE (текущий статус: $status)", code = "INVALID_STATE")
        }
        dsl.update(REVISIONS)
            .set(R_STATUS, BomRevisionStatus.REPLACED.name)
            .set(R_UPDATED_AT, support.nowUtc())
            .set(R_VERSION, expectedVersion + 1L)
            .where(R_ID.eq(id).and(R_VERSION.eq(expectedVersion)))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "BOM_REVISION_REPLACED",
                entityType = "BOM_REVISION",
                entityId = id,
                traceId = traceId,
                details = mapOf("fromStatus" to status, "toStatus" to "REPLACED")
            )
        )
        return getRevision(id)
    }

    @Transactional
    fun cancelRevision(
        id: Long,
        request: BomRevisionTransitionRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): BomRevisionDto {
        val expectedVersion = support.parseVersion(request.version)
        val rev = lockRevision(id)
        ensureVersion(rev, expectedVersion)
        val status = rev.get(R_STATUS)!!
        if (status !in setOf(BomRevisionStatus.DRAFT.name, BomRevisionStatus.APPROVED.name)) {
            throw ConflictException("Отменить можно только ревизию DRAFT или APPROVED (текущий статус: $status)", code = "INVALID_STATE")
        }
        dsl.update(REVISIONS)
            .set(R_STATUS, BomRevisionStatus.CANCELLED.name)
            .set(R_UPDATED_AT, support.nowUtc())
            .set(R_VERSION, expectedVersion + 1L)
            .where(R_ID.eq(id).and(R_VERSION.eq(expectedVersion)))
            .execute()

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "BOM_REVISION_CANCELLED",
                entityType = "BOM_REVISION",
                entityId = id,
                traceId = traceId,
                details = mapOf("fromStatus" to status, "toStatus" to "CANCELLED", "reason" to request.reason)
            )
        )
        return getRevision(id)
    }

    fun listLines(revisionId: Long): List<BomLineDto> {
        getRevision(revisionId)
        val rows = dsl.select(
            LINES.asterisk(),
            NOM_CODE,
            NOM_NAME
        )
            .from(LINES)
            .leftJoin(NOMENCLATURE).on(L_CHILD_NOM_ID.eq(NOM_ID))
            .where(L_REVISION_ID.eq(revisionId))
            .orderBy(L_LEVEL.asc(), L_SORT_ORDER.asc(), L_ID.asc())
            .fetch()
        return rows.map { mapLine(it) }
    }

    @Transactional
    fun createLine(
        revisionId: Long,
        request: CreateBomLineRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): BomLineDto {
        val rev = lockRevision(revisionId)
        if (rev.get(R_STATUS) != BomRevisionStatus.DRAFT.name) {
            throw ConflictException("Строки можно изменять только у черновика (DRAFT) ревизии", code = "REVISION_NOT_DRAFT")
        }

        val childNomId = support.parseId(request.childNomenclatureId, "childNomenclatureId")
        ensureNomenclatureExists(childNomId)

        val parentNomId = support.parseOptionalId(request.parentNomenclatureId, "parentNomenclatureId")
        if (parentNomId != null) ensureNomenclatureExists(parentNomId)

        val parentLineId = support.parseOptionalId(request.parentLineId, "parentLineId")
        val subOfLineId = support.parseOptionalId(request.substituteOfLineId, "substituteOfLineId")

        val existingLines = loadCalculatorInputs(revisionId)
        val level = if (parentLineId != null) {
            val parent = existingLines.find { it.id == parentLineId }
                ?: throw ValidationException("Родительская строка #$parentLineId не принадлежит ревизии #$revisionId")
            parent.level + 1
        } else {
            0
        }
        if (subOfLineId != null && existingLines.none { it.id == subOfLineId }) {
            throw ValidationException("Замещаемая строка #$subOfLineId не принадлежит ревизии #$revisionId")
        }

        val quantity = support.parsePositiveDecimal(request.quantity, "quantity")
        val rate = request.consumptionRate?.takeIf { it.isNotBlank() }?.let { support.parsePositiveDecimal(it, "consumptionRate") }
        val lossPct = support.parseNonNegativeDecimal(request.lossPct, "lossPct")
        if (lossPct >= BigDecimal("100")) {
            throw ValidationException("Потери (lossPct) должны быть строго меньше 100%")
        }

        val unit = request.unit.trim()
        if (unit.isBlank()) throw ValidationException("Единица измерения обязательна")

        val candidateLines = existingLines + BomExplosionCalculator.BomLineInput(
            id = -1L,
            parentLineId = parentLineId,
            parentNomenclatureId = parentNomId,
            childNomenclatureId = childNomId,
            substituteOfLineId = subOfLineId,
            level = level,
            unit = unit,
            quantity = quantity,
            consumptionRate = rate,
            lossPct = lossPct
        )
        BomExplosionCalculator.validate(candidateLines)

        val now = support.nowUtc()
        val lineId = dsl.insertInto(LINES)
            .set(L_REVISION_ID, revisionId)
            .set(L_PARENT_LINE_ID, parentLineId)
            .set(L_PARENT_NOM_ID, parentNomId)
            .set(L_CHILD_NOM_ID, childNomId)
            .set(L_SUBSTITUTE_OF_LINE_ID, subOfLineId)
            .set(L_LEVEL, level)
            .set(L_SORT_ORDER, request.sortOrder.coerceAtLeast(0))
            .set(L_QUANTITY, quantity)
            .set(L_UNIT, unit)
            .set(L_CONSUMPTION_RATE, rate)
            .set(L_LOSS_PCT, lossPct)
            .set(L_IS_OPTIONAL, request.isOptional)
            .set(L_NOTES, request.notes?.trim())
            .set(L_CREATED_AT, now)
            .set(L_UPDATED_AT, now)
            .returningResult(L_ID)
            .fetchOne()!!.value1()!!

        bumpRevisionVersion(revisionId, now)

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "BOM_LINE_CREATED",
                entityType = "BOM_LINE",
                entityId = lineId,
                traceId = traceId,
                details = mapOf("revisionId" to revisionId.toString(), "childNomenclatureId" to childNomId.toString())
            )
        )
        return listLines(revisionId).first { it.id == lineId.toString() }
    }

    @Transactional
    fun updateLine(
        revisionId: Long,
        lineId: Long,
        request: UpdateBomLineRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): BomLineDto {
        val rev = lockRevision(revisionId)
        if (rev.get(R_STATUS) != BomRevisionStatus.DRAFT.name) {
            throw ConflictException("Строки можно изменять только у черновика (DRAFT) ревизии", code = "REVISION_NOT_DRAFT")
        }
        if (request.revisionVersion != null) {
            ensureVersion(rev, support.parseVersion(request.revisionVersion, "revisionVersion"))
        }

        val existing = dsl.selectFrom(LINES)
            .where(L_ID.eq(lineId).and(L_REVISION_ID.eq(revisionId)))
            .fetchOne() ?: throw NotFoundException("Строка BOM #$lineId не найдена в ревизии #$revisionId")

        val allLines = loadCalculatorInputs(revisionId)
        val newParentLineId = if (request.parentLineId != null) {
            support.parseOptionalId(request.parentLineId, "parentLineId")
        } else {
            existing.get(L_PARENT_LINE_ID)
        }
        if (BomExplosionCalculator.wouldCreateParentCycle(allLines, lineId, newParentLineId)) {
            throw ValidationException("Обнаружен цикл в иерархии строк BOM", code = "BOM_CYCLE")
        }

        val newSubId = if (request.substituteOfLineId != null) {
            support.parseOptionalId(request.substituteOfLineId, "substituteOfLineId")
        } else {
            existing.get(L_SUBSTITUTE_OF_LINE_ID)
        }
        if (newSubId != null && (newSubId == lineId || allLines.none { it.id == newSubId })) {
            throw ValidationException("Некорректная ссылка substituteOfLineId")
        }

        val newQty = request.quantity?.let { support.parsePositiveDecimal(it, "quantity") } ?: existing.get(L_QUANTITY)!!
        val newRate = if (request.consumptionRate != null) {
            request.consumptionRate.takeIf { it.isNotBlank() }?.let { support.parsePositiveDecimal(it, "consumptionRate") }
        } else {
            existing.get(L_CONSUMPTION_RATE)
        }
        val newLoss = request.lossPct?.let { support.parseNonNegativeDecimal(it, "lossPct") } ?: existing.get(L_LOSS_PCT)!!
        if (newLoss >= BigDecimal("100")) {
            throw ValidationException("Потери (lossPct) должны быть строго меньше 100%")
        }
        val newUnit = request.unit?.trim()?.takeIf { it.isNotBlank() } ?: existing.get(L_UNIT)!!
        val newLevel = if (newParentLineId != null) {
            (allLines.find { it.id == newParentLineId }?.level ?: 0) + 1
        } else {
            0
        }

        val now = support.nowUtc()
        dsl.update(LINES)
            .set(L_PARENT_LINE_ID, newParentLineId)
            .set(L_PARENT_NOM_ID, if (request.parentNomenclatureId != null) support.parseOptionalId(request.parentNomenclatureId, "parentNomenclatureId") else existing.get(L_PARENT_NOM_ID))
            .set(L_SUBSTITUTE_OF_LINE_ID, newSubId)
            .set(L_LEVEL, newLevel)
            .set(L_SORT_ORDER, request.sortOrder ?: existing.get(L_SORT_ORDER)!!)
            .set(L_QUANTITY, newQty)
            .set(L_UNIT, newUnit)
            .set(L_CONSUMPTION_RATE, newRate)
            .set(L_LOSS_PCT, newLoss)
            .set(L_IS_OPTIONAL, request.isOptional ?: existing.get(L_IS_OPTIONAL)!!)
            .set(L_NOTES, request.notes?.trim() ?: existing.get(L_NOTES))
            .set(L_UPDATED_AT, now)
            .where(L_ID.eq(lineId).and(L_REVISION_ID.eq(revisionId)))
            .execute()

        bumpRevisionVersion(revisionId, now)

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "BOM_LINE_UPDATED",
                entityType = "BOM_LINE",
                entityId = lineId,
                traceId = traceId,
                details = mapOf("revisionId" to revisionId.toString())
            )
        )
        return listLines(revisionId).first { it.id == lineId.toString() }
    }

    @Transactional
    fun deleteLine(revisionId: Long, lineId: Long, principal: SubjectPrincipal, traceId: String) {
        val rev = lockRevision(revisionId)
        if (rev.get(R_STATUS) != BomRevisionStatus.DRAFT.name) {
            throw ConflictException("Строки можно удалять только у черновика (DRAFT) ревизии", code = "REVISION_NOT_DRAFT")
        }
        val exists = dsl.fetchExists(
            DSL.selectOne().from(LINES).where(L_ID.eq(lineId).and(L_REVISION_ID.eq(revisionId)))
        )
        if (!exists) throw NotFoundException("Строка BOM #$lineId не найдена")

        val hasChildren = dsl.fetchExists(
            DSL.selectOne().from(LINES)
                .where(L_REVISION_ID.eq(revisionId).and(L_PARENT_LINE_ID.eq(lineId).or(L_SUBSTITUTE_OF_LINE_ID.eq(lineId))))
        )
        if (hasChildren) {
            throw ConflictException("Нельзя удалить строку BOM: есть дочерние строки или заменители", code = "BOM_LINE_IN_USE")
        }

        dsl.deleteFrom(LINES).where(L_ID.eq(lineId).and(L_REVISION_ID.eq(revisionId))).execute()
        bumpRevisionVersion(revisionId, support.nowUtc())

        auditService.record(
            AuditEvent(
                userId = principal.userId,
                action = "BOM_LINE_DELETED",
                entityType = "BOM_LINE",
                entityId = lineId,
                traceId = traceId,
                details = mapOf("revisionId" to revisionId.toString())
            )
        )
    }

    fun explodeRevision(revisionId: Long, request: BomExplodeRequest): BomExplodeReportDto {
        val rev = getRevision(revisionId)
        val releaseQty = support.parsePositiveDecimal(request.quantity, "quantity")
        val inputs = loadCalculatorInputs(revisionId)
        val result = BomExplosionCalculator.explode(inputs, releaseQty)

        val nomIds = result.totalRequired.keys
        val nomInfo = loadNomenclatureMap(nomIds)
        val stockInfo = loadAvailableStock(nomIds)

        val explodeLines = result.lines.map { line ->
            val nom = nomInfo[line.nomenclatureId]
            BomExplodeLineDto(
                lineId = line.lineId.toString(),
                parentLineId = line.parentLineId?.toString(),
                level = line.level,
                nomenclatureId = line.nomenclatureId.toString(),
                nomenclatureCode = nom?.first,
                nomenclatureName = nom?.second,
                unit = line.unit,
                quantityPerParent = line.quantityPerParent.toPlainString(),
                parentQuantity = line.parentQuantity.toPlainString(),
                requiredQuantity = line.requiredQuantity.toPlainString(),
                consumptionRate = line.consumptionRate?.toPlainString(),
                lossPct = line.lossPct.toPlainString()
            )
        }

        val totals = result.totalRequired.map { (nomId, required) ->
            val nom = nomInfo[nomId]
            val available = stockInfo[nomId] ?: BigDecimal.ZERO
            val deficit = required.subtract(available).max(BigDecimal.ZERO)
            BomExplodeTotalDto(
                nomenclatureId = nomId.toString(),
                nomenclatureCode = nom?.first,
                nomenclatureName = nom?.second,
                unit = result.unitByNomenclature[nomId] ?: "шт",
                requiredQuantity = required.toPlainString(),
                availableStock = available.stripTrailingZeros().toPlainString(),
                deficitQuantity = deficit.stripTrailingZeros().toPlainString()
            )
        }

        return BomExplodeReportDto(
            revisionId = revisionId.toString(),
            productModelId = rev.productModelId,
            releaseQuantity = releaseQty.stripTrailingZeros().toPlainString(),
            lines = explodeLines,
            totals = totals
        )
    }

    fun diffRevisions(revisionId: Long, otherRevisionId: Long): BomRevisionDiffDto {
        getRevision(revisionId)
        getRevision(otherRevisionId)

        val left = listLines(revisionId).groupBy { it.childNomenclatureId }
        val right = listLines(otherRevisionId).groupBy { it.childNomenclatureId }
        val allNomIds = (left.keys + right.keys).toSortedSet()

        val items = mutableListOf<BomDiffItemDto>()
        for (nomId in allNomIds) {
            val l = left[nomId]?.firstOrNull()
            val r = right[nomId]?.firstOrNull()
            val changeType = when {
                l == null -> "ADDED"
                r == null -> "REMOVED"
                l.quantity != r.quantity || l.lossPct != r.lossPct || l.unit != r.unit -> "MODIFIED"
                else -> "UNCHANGED"
            }
            items.add(
                BomDiffItemDto(
                    childNomenclatureId = nomId,
                    childNomenclatureName = l?.childNomenclatureName ?: r?.childNomenclatureName,
                    changeType = changeType,
                    leftQuantity = l?.quantity,
                    rightQuantity = r?.quantity,
                    leftLossPct = l?.lossPct,
                    rightLossPct = r?.lossPct,
                    unit = r?.unit ?: l?.unit
                )
            )
        }
        return BomRevisionDiffDto(
            revisionId = revisionId.toString(),
            otherRevisionId = otherRevisionId.toString(),
            items = items
        )
    }

    fun whereUsed(nomenclatureId: Long): List<BomWhereUsedItemDto> {
        return dsl.select(
            L_ID,
            R_ID,
            R_NUMBER,
            R_STATUS,
            M_ID,
            M_CODE,
            M_NAME,
            L_QUANTITY,
            L_UNIT
        )
            .from(LINES)
            .join(REVISIONS).on(L_REVISION_ID.eq(R_ID))
            .join(MODELS).on(R_MODEL_ID.eq(M_ID))
            .where(L_CHILD_NOM_ID.eq(nomenclatureId))
            .orderBy(M_CODE.asc(), R_ID.desc())
            .fetch { row ->
                BomWhereUsedItemDto(
                    lineId = row.get(L_ID).toString(),
                    revisionId = row.get(R_ID).toString(),
                    revisionNumber = row.get(R_NUMBER)!!,
                    revisionStatus = row.get(R_STATUS)!!,
                    productModelId = row.get(M_ID).toString(),
                    productModelCode = row.get(M_CODE)!!,
                    productModelName = row.get(M_NAME)!!,
                    quantity = support.formatDecimal(row.get(L_QUANTITY))!!,
                    unit = row.get(L_UNIT)!!
                )
            }
    }

    internal fun loadCalculatorInputs(revisionId: Long): List<BomExplosionCalculator.BomLineInput> =
        dsl.selectFrom(LINES)
            .where(L_REVISION_ID.eq(revisionId))
            .orderBy(L_LEVEL.asc(), L_SORT_ORDER.asc(), L_ID.asc())
            .fetch { row ->
                BomExplosionCalculator.BomLineInput(
                    id = row.get(L_ID)!!,
                    parentLineId = row.get(L_PARENT_LINE_ID),
                    parentNomenclatureId = row.get(L_PARENT_NOM_ID),
                    childNomenclatureId = row.get(L_CHILD_NOM_ID)!!,
                    substituteOfLineId = row.get(L_SUBSTITUTE_OF_LINE_ID),
                    level = row.get(L_LEVEL)!!,
                    unit = row.get(L_UNIT)!!,
                    quantity = row.get(L_QUANTITY)!!,
                    consumptionRate = row.get(L_CONSUMPTION_RATE),
                    lossPct = row.get(L_LOSS_PCT)!!
                )
            }

    private fun loadAvailableStock(nomIds: Collection<Long>): Map<Long, BigDecimal> {
        if (nomIds.isEmpty()) return emptyMap()
        val pos = DSL.table(DSL.name("wms", "position")).`as`("p")
        val bal = DSL.table(DSL.name("wms", "balance")).`as`("b")
        val loc = DSL.table(DSL.name("wms", "storage_locations")).`as`("sl")
        val pId = DSL.field(DSL.name("p", "id"), Long::class.javaObjectType)
        val pNomId = DSL.field(DSL.name("p", "nomenclature_id"), Long::class.javaObjectType)
        val pLocId = DSL.field(DSL.name("p", "location_id"), Long::class.javaObjectType)
        val bPosId = DSL.field(DSL.name("b", "position_id"), Long::class.javaObjectType)
        val bPhys = DSL.field(DSL.name("b", "physical_qty"), BigDecimal::class.java)
        val bRes = DSL.field(DSL.name("b", "reserved_qty"), BigDecimal::class.java)
        val slId = DSL.field(DSL.name("sl", "id"), Long::class.javaObjectType)
        val slPurpose = DSL.field(DSL.name("sl", "purpose"), String::class.java)

        val availSum = DSL.sum(bPhys.minus(bRes)).`as`("avail")
        return dsl.select(pNomId, availSum)
            .from(pos)
            .join(bal).on(bPosId.eq(pId))
            .join(loc).on(slId.eq(pLocId))
            .where(pNomId.`in`(nomIds).and(slPurpose.notIn("QUARANTINE", "DEFECT", "TEMPORARY")))
            .groupBy(pNomId)
            .fetch()
            .associate { row -> row.get(pNomId)!! to (row.get(availSum) ?: BigDecimal.ZERO).max(BigDecimal.ZERO) }
    }

    private fun loadNomenclatureMap(nomIds: Collection<Long>): Map<Long, Pair<String, String>> {
        if (nomIds.isEmpty()) return emptyMap()
        return dsl.select(NOM_ID, NOM_CODE, NOM_NAME)
            .from(NOMENCLATURE)
            .where(NOM_ID.`in`(nomIds))
            .fetch()
            .associate { it.get(NOM_ID)!! to ((it.get(NOM_CODE) ?: "") to (it.get(NOM_NAME) ?: "")) }
    }

    private fun lockRevision(id: Long): Record =
        dsl.selectFrom(REVISIONS).where(R_ID.eq(id)).forUpdate().fetchOne()
            ?: throw NotFoundException("Ревизия BOM #$id не найдена")

    private fun ensureVersion(rev: Record, expected: Long) {
        val actual = rev.get(R_VERSION)!!
        if (actual != expected) {
            throw ConflictException(
                "Ревизия BOM изменена другим пользователем",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to actual.toString())
            )
        }
    }

    private fun bumpRevisionVersion(revisionId: Long, now: OffsetDateTime) {
        dsl.update(REVISIONS)
            .set(R_UPDATED_AT, now)
            .set(R_VERSION, R_VERSION.plus(1L))
            .where(R_ID.eq(revisionId))
            .execute()
    }

    private fun ensureModelExists(id: Long) {
        if (!dsl.fetchExists(DSL.selectOne().from(MODELS).where(M_ID.eq(id)))) {
            throw NotFoundException("Модель изделия #$id не найдена")
        }
    }

    private fun ensureNomenclatureExists(id: Long) {
        if (!dsl.fetchExists(DSL.selectOne().from(NOMENCLATURE).where(NOM_ID.eq(id)))) {
            throw NotFoundException("Номенклатура #$id не найдена")
        }
    }

    private fun mapModel(row: Record) = ProductModelDto(
        id = row.get(M_ID).toString(),
        code = row.get(M_CODE)!!,
        name = row.get(M_NAME)!!,
        description = row.get(M_DESCRIPTION),
        nomenclatureId = row.get(M_NOMENCLATURE_ID)?.toString(),
        active = row.get(M_ACTIVE)!!,
        createdBy = row.get(M_CREATED_BY).toString(),
        createdAt = support.formatDateTime(row.get(M_CREATED_AT))!!,
        updatedAt = support.formatDateTime(row.get(M_UPDATED_AT))!!,
        version = row.get(M_VERSION).toString()
    )

    private fun mapRevision(row: Record) = BomRevisionDto(
        id = row.get(R_ID).toString(),
        productModelId = row.get(R_MODEL_ID).toString(),
        revisionNumber = row.get(R_NUMBER)!!,
        name = row.get(R_NAME)!!,
        description = row.get(R_DESCRIPTION),
        status = BomRevisionStatus.valueOf(row.get(R_STATUS)!!),
        effectiveFrom = row.get(R_EFFECTIVE_FROM)?.toString(),
        effectiveTo = row.get(R_EFFECTIVE_TO)?.toString(),
        approvedBy = row.get(R_APPROVED_BY)?.toString(),
        approvedAt = support.formatDateTime(row.get(R_APPROVED_AT)),
        createdBy = row.get(R_CREATED_BY).toString(),
        createdAt = support.formatDateTime(row.get(R_CREATED_AT))!!,
        updatedAt = support.formatDateTime(row.get(R_UPDATED_AT))!!,
        version = row.get(R_VERSION).toString()
    )

    private fun mapLine(row: Record) = BomLineDto(
        id = row.get(L_ID).toString(),
        revisionId = row.get(L_REVISION_ID).toString(),
        parentLineId = row.get(L_PARENT_LINE_ID)?.toString(),
        parentNomenclatureId = row.get(L_PARENT_NOM_ID)?.toString(),
        childNomenclatureId = row.get(L_CHILD_NOM_ID).toString(),
        childNomenclatureCode = row.get(NOM_CODE),
        childNomenclatureName = row.get(NOM_NAME),
        substituteOfLineId = row.get(L_SUBSTITUTE_OF_LINE_ID)?.toString(),
        level = row.get(L_LEVEL)!!,
        sortOrder = row.get(L_SORT_ORDER)!!,
        quantity = support.formatDecimal(row.get(L_QUANTITY))!!,
        unit = row.get(L_UNIT)!!,
        consumptionRate = support.formatDecimal(row.get(L_CONSUMPTION_RATE)),
        lossPct = support.formatDecimal(row.get(L_LOSS_PCT)) ?: "0",
        isOptional = row.get(L_IS_OPTIONAL)!!,
        notes = row.get(L_NOTES)
    )

    companion object {
        val MODELS = DSL.table(DSL.name("production", "product_models"))
        val M_ID = DSL.field(DSL.name("production", "product_models", "id"), Long::class.javaObjectType)
        val M_CODE = DSL.field(DSL.name("production", "product_models", "code"), String::class.java)
        val M_NAME = DSL.field(DSL.name("production", "product_models", "name"), String::class.java)
        val M_DESCRIPTION = DSL.field(DSL.name("production", "product_models", "description"), String::class.java)
        val M_NOMENCLATURE_ID = DSL.field(DSL.name("production", "product_models", "nomenclature_id"), Long::class.javaObjectType)
        val M_ACTIVE = DSL.field(DSL.name("production", "product_models", "active"), Boolean::class.javaObjectType)
        val M_CREATED_BY = DSL.field(DSL.name("production", "product_models", "created_by"), Long::class.javaObjectType)
        val M_CREATED_AT = DSL.field(DSL.name("production", "product_models", "created_at"), OffsetDateTime::class.java)
        val M_UPDATED_AT = DSL.field(DSL.name("production", "product_models", "updated_at"), OffsetDateTime::class.java)
        val M_VERSION = DSL.field(DSL.name("production", "product_models", "version"), Long::class.javaObjectType)

        val REVISIONS = DSL.table(DSL.name("production", "product_revisions"))
        val R_ID = DSL.field(DSL.name("production", "product_revisions", "id"), Long::class.javaObjectType)
        val R_MODEL_ID = DSL.field(DSL.name("production", "product_revisions", "product_model_id"), Long::class.javaObjectType)
        val R_NUMBER = DSL.field(DSL.name("production", "product_revisions", "revision_number"), String::class.java)
        val R_NAME = DSL.field(DSL.name("production", "product_revisions", "name"), String::class.java)
        val R_DESCRIPTION = DSL.field(DSL.name("production", "product_revisions", "description"), String::class.java)
        val R_STATUS = DSL.field(DSL.name("production", "product_revisions", "status"), String::class.java)
        val R_EFFECTIVE_FROM = DSL.field(DSL.name("production", "product_revisions", "effective_from"), LocalDate::class.java)
        val R_EFFECTIVE_TO = DSL.field(DSL.name("production", "product_revisions", "effective_to"), LocalDate::class.java)
        val R_APPROVED_BY = DSL.field(DSL.name("production", "product_revisions", "approved_by"), Long::class.javaObjectType)
        val R_APPROVED_AT = DSL.field(DSL.name("production", "product_revisions", "approved_at"), OffsetDateTime::class.java)
        val R_CREATED_BY = DSL.field(DSL.name("production", "product_revisions", "created_by"), Long::class.javaObjectType)
        val R_CREATED_AT = DSL.field(DSL.name("production", "product_revisions", "created_at"), OffsetDateTime::class.java)
        val R_UPDATED_AT = DSL.field(DSL.name("production", "product_revisions", "updated_at"), OffsetDateTime::class.java)
        val R_VERSION = DSL.field(DSL.name("production", "product_revisions", "version"), Long::class.javaObjectType)

        val LINES = DSL.table(DSL.name("production", "bom_lines"))
        val L_ID = DSL.field(DSL.name("production", "bom_lines", "id"), Long::class.javaObjectType)
        val L_REVISION_ID = DSL.field(DSL.name("production", "bom_lines", "revision_id"), Long::class.javaObjectType)
        val L_PARENT_LINE_ID = DSL.field(DSL.name("production", "bom_lines", "parent_line_id"), Long::class.javaObjectType)
        val L_PARENT_NOM_ID = DSL.field(DSL.name("production", "bom_lines", "parent_nomenclature_id"), Long::class.javaObjectType)
        val L_CHILD_NOM_ID = DSL.field(DSL.name("production", "bom_lines", "child_nomenclature_id"), Long::class.javaObjectType)
        val L_SUBSTITUTE_OF_LINE_ID = DSL.field(DSL.name("production", "bom_lines", "substitute_of_line_id"), Long::class.javaObjectType)
        val L_LEVEL = DSL.field(DSL.name("production", "bom_lines", "level"), Int::class.javaObjectType)
        val L_SORT_ORDER = DSL.field(DSL.name("production", "bom_lines", "sort_order"), Int::class.javaObjectType)
        val L_QUANTITY = DSL.field(DSL.name("production", "bom_lines", "quantity"), BigDecimal::class.java)
        val L_UNIT = DSL.field(DSL.name("production", "bom_lines", "unit"), String::class.java)
        val L_CONSUMPTION_RATE = DSL.field(DSL.name("production", "bom_lines", "consumption_rate"), BigDecimal::class.java)
        val L_LOSS_PCT = DSL.field(DSL.name("production", "bom_lines", "loss_pct"), BigDecimal::class.java)
        val L_IS_OPTIONAL = DSL.field(DSL.name("production", "bom_lines", "is_optional"), Boolean::class.javaObjectType)
        val L_NOTES = DSL.field(DSL.name("production", "bom_lines", "notes"), String::class.java)
        val L_CREATED_AT = DSL.field(DSL.name("production", "bom_lines", "created_at"), OffsetDateTime::class.java)
        val L_UPDATED_AT = DSL.field(DSL.name("production", "bom_lines", "updated_at"), OffsetDateTime::class.java)

        val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        val NOM_CODE = DSL.field(DSL.name("catalog", "nomenclature", "code"), String::class.java)
        val NOM_NAME = DSL.field(DSL.name("catalog", "nomenclature", "name"), String::class.java)
    }
}
