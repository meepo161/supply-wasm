package org.supply.approval.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.TransactionalCallable
import org.jooq.exception.DataAccessException
import org.springframework.stereotype.Service
import org.supply.approval.api.AddApprovalAssigneeRequest
import org.supply.approval.api.ApprovalAssigneeDto
import org.supply.approval.api.ApprovalAssigneeType
import org.supply.approval.api.ApprovalDecision
import org.supply.approval.api.ApprovalDecisionDto
import org.supply.approval.api.ApprovalDecisionPolicy
import org.supply.approval.api.ApprovalRouteDto
import org.supply.approval.api.ApprovalRouteStatus
import org.supply.approval.api.ApprovalStageDto
import org.supply.approval.api.ApprovalStageStatus
import org.supply.approval.api.ApprovalTargetPort
import org.supply.approval.api.ApprovalTemplateDto
import org.supply.approval.api.ApprovalTemplateStageDto
import org.supply.approval.api.CancelApprovalRouteRequest
import org.supply.approval.api.CreateApprovalTemplateRequest
import org.supply.approval.api.CreateDelegationRequest
import org.supply.approval.api.DelegationDto
import org.supply.approval.api.StartApprovalRouteRequest
import org.supply.approval.api.SubmitApprovalDecisionRequest
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.idempotency.IdempotencyPort
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

@Service
class ApprovalService(
    private val repository: ApprovalRepository,
    private val ports: List<ApprovalTargetPort>,
    private val auditPort: AuditPort,
    private val dsl: DSLContext,
    private val objectMapper: ObjectMapper,
    private val clock: Clock
) {

    // --- F006: POST /api/v1/approvals/templates ---

    fun createTemplate(
        request: CreateApprovalTemplateRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ApprovalTemplateDto {
        requirePermission(principal, "approvals", "manage_templates")
        val targetType = normalizeTargetType(request.targetType)
        port(targetType)
        validateTemplate(request)

        val now = nowUtc()
        return try {
            dsl.transactionResult(TransactionalCallable {
                val templateId = repository.insertTemplate(
                    code = request.code.trim(),
                    name = request.name.trim(),
                    targetType = targetType,
                    createdBy = principal.userId,
                    now = now
                )
                request.stages.sortedBy { it.stageNo }.forEach { stage ->
                    val stageId = repository.insertTemplateStage(
                        templateId = templateId,
                        stageNo = stage.stageNo,
                        name = stage.name.trim(),
                        decisionPolicy = stage.decisionPolicy.name
                    )
                    stage.assignees.forEach { assignee ->
                        val userId = assignee.userId?.let { parseLongId(it, "userId") }
                        val roleId = assignee.roleId?.let { parseLongId(it, "roleId") }
                        repository.insertTemplateAssignee(
                            stageId = stageId,
                            assigneeType = assignee.type.name,
                            userId = userId,
                            roleId = roleId
                        )
                    }
                }
                auditPort.record(
                    AuditEvent(
                        userId = principal.userId,
                        action = "CREATE",
                        entityType = "APPROVAL_TEMPLATE",
                        entityId = templateId,
                        traceId = traceId,
                        details = mapOf("code" to request.code.trim(), "targetType" to targetType)
                    )
                )
                toTemplateDto(repository.findTemplateById(templateId)!!)
            })
        } catch (ex: DataAccessException) {
            if (isUniqueViolation(ex)) {
                throw ConflictException(
                    message = "Шаблон с кодом '${request.code.trim()}' уже существует",
                    code = "TEMPLATE_CODE_EXISTS",
                    details = mapOf("code" to request.code.trim())
                )
            }
            throw ex
        }
    }

    // --- F007: GET /api/v1/approvals/templates ---

    fun listTemplates(targetType: String?, principal: SubjectPrincipal): List<ApprovalTemplateDto> {
        requireTemplateRead(principal)
        val normalized = targetType?.takeIf { it.isNotBlank() }?.let { normalizeTargetType(it) }
        return repository.listTemplates(normalized).map { toTemplateDto(it) }
    }

    // --- F008: GET /api/v1/approvals/templates/{id} ---

    fun getTemplate(id: Long, principal: SubjectPrincipal): ApprovalTemplateDto {
        requireTemplateRead(principal)
        val template = repository.findTemplateById(id)
            ?: throw NotFoundException("Шаблон согласования не найден", details = mapOf("templateId" to id.toString()))
        return toTemplateDto(template)
    }

    // --- F009: POST /api/v1/approvals/routes ---

    fun startRoute(
        request: StartApprovalRouteRequest,
        principal: SubjectPrincipal,
        traceId: String,
        headerIdempotencyKey: String? = null
    ): ApprovalRouteDto {
        requirePermission(principal, "approvals", "start")
        val templateId = parseLongId(request.templateId, "templateId")
        val targetId = parseLongId(request.targetId, "targetId")
        val targetType = normalizeTargetType(request.targetType)
        val targetPort = port(targetType)

        val effectiveIdempotencyKey = resolveIdempotencyKey(headerIdempotencyKey, request.idempotencyKey)
        val requestHash = effectiveIdempotencyKey?.let {
            val normalizedPayload = objectMapper.writeValueAsString(
                mapOf(
                    "templateId" to templateId.toString(),
                    "targetType" to targetType,
                    "targetId" to targetId.toString(),
                    "idempotencyKey" to it
                )
            )
            IdempotencyPort.computeDigest("POST", "/api/v1/approvals/routes", normalizedPayload)
        }

        if (effectiveIdempotencyKey != null) {
            val existing = repository.findRouteByIdempotencyKey(effectiveIdempotencyKey, principal.userId)
            if (existing != null) {
                if (existing.idempotencyRequestHash != requestHash) {
                    throw ConflictException(
                        message = "Ключ идемпотентности уже использован для другого запроса",
                        code = "IDEMPOTENCY_CONFLICT"
                    )
                }
                return toRouteDto(existing)
            }
        }

        val template = repository.findTemplateById(templateId)
            ?: throw NotFoundException("Шаблон согласования не найден", details = mapOf("templateId" to templateId.toString()))
        if (!template.active) {
            throw ValidationException("Шаблон согласования неактивен", details = mapOf("templateId" to "inactive"))
        }
        if (template.targetType != targetType) {
            throw ValidationException(
                "Тип объекта шаблона не соответствует запросу",
                details = mapOf("targetType" to "mismatch")
            )
        }
        val templateStages = repository.listTemplateStages(template.id)
        if (templateStages.isEmpty()) {
            throw ValidationException("В шаблоне отсутствуют этапы", details = mapOf("templateId" to "empty"))
        }
        val templateAssignees = repository.listTemplateAssignees(template.id).groupBy { it.stageId }

        val targetVersion = targetPort.ensureStartAllowed(targetId, principal)

        if (repository.hasActiveRoute(targetType, targetId)) {
            throw ConflictException(
                message = "Для объекта уже запущен активный маршрут согласования",
                code = "ACTIVE_ROUTE_EXISTS",
                details = mapOf("targetType" to targetType, "targetId" to targetId.toString())
            )
        }

        val firstStageNo = templateStages.first().stageNo
        val now = nowUtc()
        return try {
            dsl.transactionResult(TransactionalCallable {
                val routeId = repository.insertRoute(
                    templateId = template.id,
                    targetType = targetType,
                    targetId = targetId,
                    targetVersion = targetVersion,
                    currentStageNo = firstStageNo,
                    idempotencyKey = effectiveIdempotencyKey,
                    idempotencyRequestHash = requestHash,
                    startedBy = principal.userId,
                    now = now
                )
                var firstStageId: Long? = null
                templateStages.forEach { stage ->
                    val status = if (stage.stageNo == firstStageNo) "ACTIVE" else "PENDING"
                    val stageId = repository.insertRouteStage(
                        routeId = routeId,
                        stageNo = stage.stageNo,
                        name = stage.name,
                        decisionPolicy = stage.decisionPolicy,
                        status = status,
                        now = now
                    )
                    if (stage.stageNo == firstStageNo) {
                        firstStageId = stageId
                    }
                    templateAssignees[stage.id].orEmpty().forEach { assignee ->
                        repository.insertRouteAssignee(
                            routeStageId = stageId,
                            assigneeType = assignee.assigneeType,
                            userId = assignee.userId,
                            roleId = assignee.roleId,
                            createdBy = principal.userId,
                            now = now
                        )
                    }
                }
                firstStageId?.let {
                    notifyStageAssignees(
                        stageId = it,
                        entityType = targetType,
                        entityId = targetId,
                        title = "Требуется согласование: $targetType #$targetId",
                        now = now
                    )
                }
                auditPort.record(
                    AuditEvent(
                        userId = principal.userId,
                        action = "START",
                        entityType = "APPROVAL_ROUTE",
                        entityId = routeId,
                        traceId = traceId,
                        details = mapOf(
                            "templateId" to template.id.toString(),
                            "targetType" to targetType,
                            "targetId" to targetId.toString(),
                            "targetVersion" to targetVersion.toString()
                        )
                    )
                )
                toRouteDto(repository.findRouteById(routeId)!!)
            })
        } catch (ex: DataAccessException) {
            if (!isUniqueViolation(ex)) throw ex
            if (effectiveIdempotencyKey != null) {
                val existing = repository.findRouteByIdempotencyKey(effectiveIdempotencyKey, principal.userId)
                if (existing != null) {
                    if (existing.idempotencyRequestHash != requestHash) {
                        throw ConflictException(
                            message = "Ключ идемпотентности уже использован для другого запроса",
                            code = "IDEMPOTENCY_CONFLICT"
                        )
                    }
                    return toRouteDto(existing)
                }
            }
            throw ConflictException(
                message = "Для объекта уже запущен активный маршрут согласования",
                code = "ACTIVE_ROUTE_EXISTS",
                details = mapOf("targetType" to targetType, "targetId" to targetId.toString())
            )
        }
    }

    // --- F010: GET /api/v1/approvals/routes ---

    fun listRoutesForTarget(
        targetType: String,
        targetId: Long,
        principal: SubjectPrincipal
    ): List<ApprovalRouteDto> {
        val normalized = normalizeTargetType(targetType)
        port(normalized).ensureReadAllowed(targetId, principal)
        return repository.listRoutesByTarget(normalized, targetId).map { toRouteDto(it) }
    }

    // --- F011: GET /api/v1/approvals/my-queue ---

    fun myQueue(principal: SubjectPrincipal): List<ApprovalRouteDto> =
        repository.listMyQueueRoutes(principal.userId, nowUtc()).map { toRouteDto(it) }

    // --- F012: GET /api/v1/approvals/routes/{id} ---

    fun getRoute(id: Long, principal: SubjectPrincipal): ApprovalRouteDto {
        val route = repository.findRouteById(id)
            ?: throw NotFoundException("Маршрут согласования не найден", details = mapOf("routeId" to id.toString()))
        port(route.targetType).ensureReadAllowed(route.targetId, principal)
        return toRouteDto(route)
    }

    // --- F013: POST /api/v1/approvals/routes/{id}/decisions ---

    fun decide(
        routeId: Long,
        request: SubmitApprovalDecisionRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ApprovalRouteDto {
        val trimmedComment = request.comment?.trim()?.takeIf { it.isNotEmpty() }
        if (request.decision != ApprovalDecision.APPROVE && trimmedComment == null) {
            throw ValidationException(
                message = "Для решения REJECT или RETURN обязателен комментарий",
                details = mapOf("comment" to "required")
            )
        }

        val now = nowUtc()
        return dsl.transactionResult(TransactionalCallable {
            val route = repository.lockRouteById(routeId)
                ?: throw NotFoundException("Маршрут согласования не найден", details = mapOf("routeId" to routeId.toString()))
            if (route.status != "ACTIVE") {
                throw ConflictException(
                    message = "Маршрут согласования не активен",
                    code = "ROUTE_NOT_ACTIVE",
                    details = mapOf("status" to route.status)
                )
            }
            requireCurrentTargetVersion(route)

            val stage = repository.findRouteStage(route.id, route.currentStageNo)
                ?: throw ConflictException(message = "Текущий этап не найден", code = "STAGE_NOT_FOUND")
            if (stage.status != "ACTIVE") {
                throw ConflictException(
                    message = "Текущий этап не активен",
                    code = "STAGE_NOT_ACTIVE",
                    details = mapOf("stageStatus" to stage.status)
                )
            }
            if (repository.existsDecisionByUser(stage.id, principal.userId)) {
                throw ConflictException(
                    message = "Вы уже приняли решение на этом этапе",
                    code = "ALREADY_DECIDED"
                )
            }
            val assignee = findAssignableRecord(stage.id, principal.userId, now)
                ?: throw ForbiddenException("Текущий пользователь не является согласующим данного этапа")

            try {
                repository.insertDecision(
                    routeId = route.id,
                    routeStageId = stage.id,
                    assigneeId = assignee.id,
                    decidedBy = principal.userId,
                    decision = request.decision.name,
                    comment = trimmedComment,
                    now = now
                )
            } catch (ex: DataAccessException) {
                if (!isUniqueViolation(ex)) throw ex
                throw ConflictException(
                    message = "Вы уже приняли решение на этом этапе",
                    code = "ALREADY_DECIDED"
                )
            }

            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "DECIDE",
                    entityType = "APPROVAL_ROUTE",
                    entityId = route.id,
                    traceId = traceId,
                    details = mapOf(
                        "stageNo" to stage.stageNo,
                        "decision" to request.decision.name,
                        "comment" to trimmedComment
                    )
                )
            )

            when (request.decision) {
                ApprovalDecision.APPROVE -> {
                    val stageComplete = stage.decisionPolicy == "ANY" ||
                        repository.countStageAssigneesWithoutApproval(stage.id) == 0L
                    if (stageComplete) {
                        completeStageAndAdvance(route, stage, principal.userId, traceId, now)
                    }
                }
                ApprovalDecision.REJECT -> terminateRoute(route, stage, "REJECTED", principal.userId, traceId, now)
                ApprovalDecision.RETURN -> terminateRoute(route, stage, "RETURNED", principal.userId, traceId, now)
            }
            toRouteDto(repository.findRouteById(route.id)!!)
        })
    }

    // --- F014: POST /api/v1/approvals/routes/{id}/cancel ---

    fun cancelRoute(
        routeId: Long,
        request: CancelApprovalRouteRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ApprovalRouteDto {
        requirePermission(principal, "approvals", "cancel")
        val reason = request.reason.trim()
        if (reason.isEmpty()) {
            throw ValidationException("Причина отмены обязательна", details = mapOf("reason" to "required"))
        }
        val now = nowUtc()
        return dsl.transactionResult(TransactionalCallable {
            val route = repository.lockRouteById(routeId)
                ?: throw NotFoundException("Маршрут согласования не найден", details = mapOf("routeId" to routeId.toString()))
            if (route.status != "ACTIVE") {
                throw ConflictException(
                    message = "Маршрут согласования не активен",
                    code = "ROUTE_NOT_ACTIVE",
                    details = mapOf("status" to route.status)
                )
            }
            repository.cancelOpenStages(route.id, now)
            if (!repository.updateRouteState(route.id, route.version, "CANCELLED", route.currentStageNo, completed = true, now = now)) {
                throw ConflictException(
                    message = "Маршрут был изменён одновременно",
                    code = "VERSION_CONFLICT",
                    details = mapOf("version" to route.version.toString())
                )
            }
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "CANCEL",
                    entityType = "APPROVAL_ROUTE",
                    entityId = route.id,
                    traceId = traceId,
                    details = mapOf("reason" to reason)
                )
            )
            toRouteDto(repository.findRouteById(route.id)!!)
        })
    }

    // --- F015: POST /api/v1/approvals/routes/{id}/stages/{stageId}/assignees ---

    fun addAssignee(
        routeId: Long,
        stageId: Long,
        request: AddApprovalAssigneeRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): ApprovalRouteDto {
        requirePermission(principal, "approvals", "assign")
        val userId = request.userId?.let { parseLongId(it, "userId") }
        val roleId = request.roleId?.let { parseLongId(it, "roleId") }
        validateAssignee(request.type, userId, roleId)
        val now = nowUtc()

        return dsl.transactionResult(TransactionalCallable {
            val route = repository.lockRouteById(routeId)
                ?: throw NotFoundException("Маршрут согласования не найден", details = mapOf("routeId" to routeId.toString()))
            if (route.status != "ACTIVE") {
                throw ConflictException(message = "Маршрут согласования не активен", code = "ROUTE_NOT_ACTIVE")
            }
            val stage = repository.findRouteStageById(stageId)
                ?: throw NotFoundException("Этап согласования не найден", details = mapOf("stageId" to stageId.toString()))
            if (stage.routeId != route.id) {
                throw ValidationException("Этап не принадлежит указанному маршруту", details = mapOf("stageId" to "mismatch"))
            }
            if (stage.status != "PENDING" && stage.status != "ACTIVE") {
                throw ConflictException(
                    message = "Нельзя изменять согласующих завершённого этапа",
                    code = "STAGE_FINISHED"
                )
            }
            repository.insertRouteAssignee(
                routeStageId = stage.id,
                assigneeType = request.type.name,
                userId = userId,
                roleId = roleId,
                createdBy = principal.userId,
                now = now
            )
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "ASSIGNEE_ADD",
                    entityType = "APPROVAL_ROUTE",
                    entityId = route.id,
                    traceId = traceId,
                    details = mapOf(
                        "stageNo" to stage.stageNo,
                        "assigneeType" to request.type.name,
                        "userId" to userId?.toString(),
                        "roleId" to roleId?.toString()
                    )
                )
            )
            toRouteDto(repository.findRouteById(route.id)!!)
        })
    }

    // --- F016: DELETE /api/v1/approvals/routes/{id}/stages/{stageId}/assignees/{assigneeId} ---

    fun removeAssignee(
        routeId: Long,
        stageId: Long,
        assigneeId: Long,
        principal: SubjectPrincipal,
        traceId: String
    ): ApprovalRouteDto {
        requirePermission(principal, "approvals", "assign")
        val now = nowUtc()
        return dsl.transactionResult(TransactionalCallable {
            val route = repository.lockRouteById(routeId)
                ?: throw NotFoundException("Маршрут согласования не найден", details = mapOf("routeId" to routeId.toString()))
            if (route.status != "ACTIVE") {
                throw ConflictException(message = "Маршрут согласования не активен", code = "ROUTE_NOT_ACTIVE")
            }
            val stage = repository.findRouteStageById(stageId)
                ?: throw NotFoundException("Этап согласования не найден", details = mapOf("stageId" to stageId.toString()))
            if (stage.routeId != route.id) {
                throw ValidationException("Этап не принадлежит указанному маршруту", details = mapOf("stageId" to "mismatch"))
            }
            if (stage.status != "PENDING" && stage.status != "ACTIVE") {
                throw ConflictException(
                    message = "Нельзя изменять согласующих завершённого этапа",
                    code = "STAGE_FINISHED"
                )
            }
            val assignee = repository.findRouteAssignee(assigneeId)
                ?: throw NotFoundException("Согласующий не найден", details = mapOf("assigneeId" to assigneeId.toString()))
            if (assignee.stageId != stage.id) {
                throw ValidationException("Согласующий не принадлежит указанному этапу", details = mapOf("assigneeId" to "mismatch"))
            }
            if (repository.existsDecisionForAssignee(assigneeId)) {
                throw ConflictException(
                    message = "Нельзя удалить согласующего, уже принявшего решение на этапе",
                    code = "ASSIGNEE_HAS_DECISION"
                )
            }
            if (repository.listStageAssignees(stage.id).size <= 1) {
                throw ValidationException(
                    message = "На этапе должен оставаться хотя бы один согласующий",
                    details = mapOf("stageId" to "last_assignee")
                )
            }
            repository.deleteRouteAssignee(assigneeId)
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "ASSIGNEE_REMOVE",
                    entityType = "APPROVAL_ROUTE",
                    entityId = route.id,
                    traceId = traceId,
                    details = mapOf("stageNo" to stage.stageNo, "assigneeId" to assigneeId.toString())
                )
            )
            if (stage.status == "ACTIVE" && stage.decisionPolicy == "ALL" &&
                repository.countStageAssigneesWithoutApproval(stage.id) == 0L
            ) {
                requireCurrentTargetVersion(route)
                completeStageAndAdvance(route, stage, principal.userId, traceId, now)
            }
            toRouteDto(repository.findRouteById(route.id)!!)
        })
    }

    // --- F160: GET /api/v1/delegations ---

    fun listDelegations(principal: SubjectPrincipal): List<DelegationDto> =
        repository.listDelegationsForUser(principal.userId).map { toDelegationDto(it) }

    // --- F161: POST /api/v1/delegations ---

    fun createDelegation(
        request: CreateDelegationRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): DelegationDto {
        val delegateId = parseLongId(request.delegateId, "delegateId")
        if (delegateId == principal.userId) {
            throw ValidationException("Нельзя делегировать полномочия самому себе", details = mapOf("delegateId" to "self"))
        }
        val delegate = repository.findUser(delegateId)
            ?: throw NotFoundException("Пользователь не найден", details = mapOf("delegateId" to delegateId.toString()))
        if (!delegate.active) {
            throw ValidationException("Замещающий пользователь должен быть активен", details = mapOf("delegateId" to "inactive"))
        }

        val now = nowUtc()
        val startsAt = request.startsAt?.takeIf { it.isNotBlank() }?.let { parseIsoInstant(it, "startsAt") } ?: now
        val endsAt = parseIsoInstant(request.endsAt, "endsAt")
        if (!endsAt.isAfter(now)) {
            throw ValidationException("Дата окончания должна быть в будущем", details = mapOf("endsAt" to "in_past"))
        }
        if (!endsAt.isAfter(startsAt)) {
            throw ValidationException("Дата окончания должна быть позже даты начала", details = mapOf("endsAt" to "before_start"))
        }

        val id = repository.insertDelegation(
            delegatorId = principal.userId,
            delegateId = delegateId,
            startsAt = startsAt,
            endsAt = endsAt,
            reason = request.reason?.trim()?.takeIf { it.isNotEmpty() },
            now = now
        )
        auditPort.record(
            AuditEvent(
                userId = principal.userId,
                action = "DELEGATION_CREATE",
                entityType = "DELEGATION",
                entityId = id,
                traceId = traceId,
                details = mapOf("delegateId" to delegateId.toString())
            )
        )
        return toDelegationDto(repository.findDelegationByIdForUser(id, principal.userId)!!)
    }

    // --- F162: POST /api/v1/delegations/{id}/revoke ---

    fun revokeDelegation(id: Long, principal: SubjectPrincipal, traceId: String) {
        val now = nowUtc()
        if (!repository.revokeDelegation(id, principal.userId, now)) {
            throw NotFoundException("Делегирование не найдено", details = mapOf("delegationId" to id.toString()))
        }
        auditPort.record(
            AuditEvent(
                userId = principal.userId,
                action = "DELEGATION_REVOKE",
                entityType = "DELEGATION",
                entityId = id,
                traceId = traceId
            )
        )
    }

    // --- Internal helpers ---

    private fun requireCurrentTargetVersion(route: ApprovalRepository.RouteRow) {
        val currentVersion = port(route.targetType).currentTargetVersion(route.targetId)
        if (currentVersion != route.targetVersion) {
            throw ConflictException(
                message = "Версия объекта изменилась после запуска маршрута; перезапустите согласование",
                code = "TARGET_VERSION_CONFLICT",
                details = mapOf(
                    "expectedVersion" to route.targetVersion.toString(),
                    "actualVersion" to currentVersion.toString()
                )
            )
        }
    }

    private fun completeStageAndAdvance(
        route: ApprovalRepository.RouteRow,
        stage: ApprovalRepository.RouteStageRow,
        actingUserId: Long,
        traceId: String,
        now: OffsetDateTime
    ) {
        if (!repository.completeRouteStage(stage.id, "APPROVED", now)) {
            throw ConflictException(message = "Этап был изменён одновременно", code = "VERSION_CONFLICT")
        }
        val next = repository.listRouteStages(route.id)
            .filter { it.stageNo > stage.stageNo }
            .minByOrNull { it.stageNo }

        if (next != null) {
            if (!repository.activateRouteStage(next.id, now)) {
                throw ConflictException(message = "Этап был изменён одновременно", code = "VERSION_CONFLICT")
            }
            if (!repository.updateRouteState(route.id, route.version, "ACTIVE", next.stageNo, completed = false, now = now)) {
                throw ConflictException(message = "Маршрут был изменён одновременно", code = "VERSION_CONFLICT")
            }
            notifyStageAssignees(
                stageId = next.id,
                entityType = route.targetType,
                entityId = route.targetId,
                title = "Требуется согласование: ${route.targetType} #${route.targetId}",
                now = now
            )
        } else {
            if (!repository.updateRouteState(route.id, route.version, "COMPLETED", stage.stageNo, completed = true, now = now)) {
                throw ConflictException(message = "Маршрут был изменён одновременно", code = "VERSION_CONFLICT")
            }
            auditPort.record(
                AuditEvent(
                    userId = actingUserId,
                    action = "COMPLETE",
                    entityType = "APPROVAL_ROUTE",
                    entityId = route.id,
                    traceId = traceId,
                    details = mapOf("targetType" to route.targetType, "targetId" to route.targetId.toString())
                )
            )
            port(route.targetType).completeApproval(route.targetId, route.targetVersion, actingUserId)
            if (route.startedBy != actingUserId) {
                repository.insertNotification(
                    userId = route.startedBy,
                    type = "APPROVAL_COMPLETED",
                    entityType = route.targetType,
                    entityId = route.targetId,
                    title = "Согласование завершено: ${route.targetType} #${route.targetId}",
                    now = now
                )
            }
        }
    }

    private fun terminateRoute(
        route: ApprovalRepository.RouteRow,
        stage: ApprovalRepository.RouteStageRow,
        status: String,
        actingUserId: Long,
        traceId: String,
        now: OffsetDateTime
    ) {
        if (!repository.completeRouteStage(stage.id, status, now)) {
            throw ConflictException(message = "Этап был изменён одновременно", code = "VERSION_CONFLICT")
        }
        if (!repository.updateRouteState(route.id, route.version, status, route.currentStageNo, completed = true, now = now)) {
            throw ConflictException(message = "Маршрут был изменён одновременно", code = "VERSION_CONFLICT")
        }
        auditPort.record(
            AuditEvent(
                userId = actingUserId,
                action = if (status == "REJECTED") "REJECT" else "RETURN",
                entityType = "APPROVAL_ROUTE",
                entityId = route.id,
                traceId = traceId,
                details = mapOf("stageNo" to stage.stageNo)
            )
        )
        if (route.startedBy != actingUserId) {
            val label = if (status == "REJECTED") "отклонено" else "возвращено на доработку"
            repository.insertNotification(
                userId = route.startedBy,
                type = "APPROVAL_$status",
                entityType = route.targetType,
                entityId = route.targetId,
                title = "Согласование $label: ${route.targetType} #${route.targetId}",
                now = now
            )
        }
    }

    private fun notifyStageAssignees(
        stageId: Long,
        entityType: String,
        entityId: Long,
        title: String,
        now: OffsetDateTime
    ) {
        repository.listStageAssignees(stageId)
            .filter { it.assigneeType == "USER" && it.userId != null }
            .forEach {
                repository.insertNotification(
                    userId = it.userId!!,
                    type = "APPROVAL_ASSIGNED",
                    entityType = entityType,
                    entityId = entityId,
                    title = title,
                    now = now
                )
            }
    }

    private fun findAssignableRecord(
        stageId: Long,
        userId: Long,
        now: OffsetDateTime
    ): ApprovalRepository.AssigneeRow? {
        val assignees = repository.listStageAssignees(stageId)
        assignees.firstOrNull { it.assigneeType == "USER" && it.userId == userId }?.let { return it }

        val delegatorIds = repository.findActiveDelegatorIds(userId, now)
        if (delegatorIds.isNotEmpty()) {
            assignees.firstOrNull { it.assigneeType == "USER" && it.userId in delegatorIds }?.let { return it }
        }

        return assignees.firstOrNull { assignee ->
            assignee.assigneeType == "ROLE" &&
                assignee.roleId != null &&
                repository.userHasRole(userId, assignee.roleId) &&
                !repository.existsDecisionForAssignee(assignee.id)
        }
    }

    private fun validateTemplate(request: CreateApprovalTemplateRequest) {
        if (request.code.isBlank()) {
            throw ValidationException("Код шаблона обязателен", details = mapOf("code" to "required"))
        }
        if (request.name.isBlank()) {
            throw ValidationException("Название шаблона обязательно", details = mapOf("name" to "required"))
        }
        if (request.stages.isEmpty()) {
            throw ValidationException("Шаблон должен содержать хотя бы один этап", details = mapOf("stages" to "empty"))
        }
        val stageNos = mutableSetOf<Int>()
        request.stages.forEachIndexed { index, stage ->
            if (stage.stageNo <= 0) {
                throw ValidationException("Номер этапа должен быть положительным", details = mapOf("stages[$index].stageNo" to "not_positive"))
            }
            if (!stageNos.add(stage.stageNo)) {
                throw ValidationException("Дублирующийся номер этапа: ${stage.stageNo}", details = mapOf("stages[$index].stageNo" to "duplicate"))
            }
            if (stage.name.isBlank()) {
                throw ValidationException("Название этапа обязательно", details = mapOf("stages[$index].name" to "required"))
            }
            if (stage.assignees.isEmpty()) {
                throw ValidationException("Этап должен содержать хотя бы одного согласующего", details = mapOf("stages[$index].assignees" to "empty"))
            }
            stage.assignees.forEach { assignee ->
                val userId = assignee.userId?.let { parseLongId(it, "userId") }
                val roleId = assignee.roleId?.let { parseLongId(it, "roleId") }
                validateAssignee(assignee.type, userId, roleId)
            }
        }
    }

    private fun validateAssignee(type: ApprovalAssigneeType, userId: Long?, roleId: Long?) {
        when (type) {
            ApprovalAssigneeType.USER -> {
                if (userId == null || roleId != null) {
                    throw ValidationException("Для типа USER требуется userId и запрещён roleId", details = mapOf("userId" to "required"))
                }
                val user = repository.findUser(userId)
                    ?: throw NotFoundException("Пользователь не найден", details = mapOf("userId" to userId.toString()))
                if (!user.active) {
                    throw ValidationException("Согласующий пользователь должен быть активен", details = mapOf("userId" to "inactive"))
                }
            }
            ApprovalAssigneeType.ROLE -> {
                if (roleId == null || userId != null) {
                    throw ValidationException("Для типа ROLE требуется roleId и запрещён userId", details = mapOf("roleId" to "required"))
                }
                if (!repository.roleExists(roleId)) {
                    throw NotFoundException("Роль не найдена", details = mapOf("roleId" to roleId.toString()))
                }
            }
        }
    }

    private fun port(targetType: String): ApprovalTargetPort =
        ports.firstOrNull { it.targetType == targetType }
            ?: throw ValidationException(
                message = "Тип объекта согласования пока не поддерживается: $targetType",
                details = mapOf("targetType" to "no_adapter")
            )

    private fun normalizeTargetType(targetType: String): String {
        val normalized = targetType.trim().uppercase()
        if (normalized.isEmpty()) {
            throw ValidationException("Тип объекта обязателен", details = mapOf("targetType" to "required"))
        }
        return normalized
    }

    private fun resolveIdempotencyKey(headerKey: String?, bodyKey: String?): String? {
        val h = headerKey?.trim()?.takeIf { it.isNotEmpty() }
        val b = bodyKey?.trim()?.takeIf { it.isNotEmpty() }
        if (h != null && b != null && h != b) {
            throw ValidationException(
                message = "Заголовок Idempotency-Key и поле idempotencyKey в теле не совпадают",
                details = mapOf("idempotencyKey" to "mismatch")
            )
        }
        val key = h ?: b
        if (key != null && key.length > 64) {
            throw ValidationException("Ключ идемпотентности превышает 64 символа", details = mapOf("idempotencyKey" to "too_long"))
        }
        return key
    }

    private fun requirePermission(principal: SubjectPrincipal, resource: String, action: String) {
        if (!principal.hasPermission(resource, action)) {
            throw ForbiddenException(
                message = "Недостаточно прав: $resource:$action",
                details = mapOf("resource" to resource, "action" to action)
            )
        }
    }

    private fun requireTemplateRead(principal: SubjectPrincipal) {
        if (!principal.hasPermission("approvals", "manage_templates") &&
            !principal.hasPermission("approvals", "start")
        ) {
            throw ForbiddenException(
                message = "Недостаточно прав: approvals:manage_templates или approvals:start"
            )
        }
    }

    private fun parseLongId(raw: String, field: String): Long =
        raw.trim().toLongOrNull()?.takeIf { it > 0 }
            ?: throw ValidationException("Некорректный идентификатор $field", details = mapOf(field to "invalid_id"))

    private fun parseIsoInstant(raw: String, field: String): OffsetDateTime =
        try {
            OffsetDateTime.parse(raw.trim()).withOffsetSameInstant(ZoneOffset.UTC)
        } catch (_: DateTimeParseException) {
            throw ValidationException("Некорректный формат времени ISO-8601 в $field", details = mapOf(field to "invalid_datetime"))
        }

    private fun nowUtc(): OffsetDateTime = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)

    private fun isUniqueViolation(ex: DataAccessException): Boolean = ex.sqlState() == "23505"

    private fun toTemplateDto(template: ApprovalRepository.TemplateRow): ApprovalTemplateDto {
        val stages = repository.listTemplateStages(template.id)
        val assignees = repository.listTemplateAssignees(template.id).groupBy { it.stageId }
        return ApprovalTemplateDto(
            id = template.id.toString(),
            code = template.code,
            name = template.name,
            targetType = template.targetType,
            active = template.active,
            stages = stages.map { stage ->
                ApprovalTemplateStageDto(
                    id = stage.id.toString(),
                    stageNo = stage.stageNo,
                    name = stage.name,
                    decisionPolicy = ApprovalDecisionPolicy.valueOf(stage.decisionPolicy),
                    assignees = assignees[stage.id].orEmpty().map { it.toDto() }
                )
            },
            createdAt = template.createdAt.toInstant().toString(),
            createdBy = template.createdBy.toString(),
            version = template.version.toString()
        )
    }

    private fun toRouteDto(route: ApprovalRepository.RouteRow): ApprovalRouteDto {
        val stages = repository.listRouteStages(route.id)
        val assignees = repository.listRouteAssignees(route.id).groupBy { it.stageId }
        val decisions = repository.listDecisions(route.id)
        val stageNoById = stages.associate { it.id to it.stageNo }
        return ApprovalRouteDto(
            id = route.id.toString(),
            templateId = route.templateId.toString(),
            targetType = route.targetType,
            targetId = route.targetId.toString(),
            targetVersion = route.targetVersion.toString(),
            status = ApprovalRouteStatus.valueOf(route.status),
            currentStageNo = route.currentStageNo,
            stages = stages.map { stage ->
                ApprovalStageDto(
                    id = stage.id.toString(),
                    stageNo = stage.stageNo,
                    name = stage.name,
                    decisionPolicy = ApprovalDecisionPolicy.valueOf(stage.decisionPolicy),
                    status = ApprovalStageStatus.valueOf(stage.status),
                    assignees = assignees[stage.id].orEmpty().map { it.toDto() },
                    startedAt = stage.startedAt?.toInstant()?.toString(),
                    completedAt = stage.completedAt?.toInstant()?.toString()
                )
            },
            decisions = decisions.map { decision ->
                ApprovalDecisionDto(
                    id = decision.id.toString(),
                    stageId = decision.routeStageId.toString(),
                    stageNo = stageNoById[decision.routeStageId] ?: 0,
                    decidedBy = decision.decidedBy.toString(),
                    decidedByFullName = decision.decidedByFullName,
                    decision = ApprovalDecision.valueOf(decision.decision),
                    comment = decision.comment,
                    createdAt = decision.createdAt.toInstant().toString()
                )
            },
            startedBy = route.startedBy.toString(),
            startedAt = route.startedAt.toInstant().toString(),
            completedAt = route.completedAt?.toInstant()?.toString(),
            version = route.version.toString()
        )
    }

    private fun toDelegationDto(row: ApprovalRepository.DelegationRow): DelegationDto = DelegationDto(
        id = row.id.toString(),
        delegatorId = row.delegatorId.toString(),
        delegatorName = row.delegatorName,
        delegateId = row.delegateId.toString(),
        delegateName = row.delegateName,
        startsAt = row.startsAt.toInstant().toString(),
        endsAt = row.endsAt.toInstant().toString(),
        reason = row.reason,
        active = row.active,
        revokedAt = row.revokedAt?.toInstant()?.toString()
    )

    private fun ApprovalRepository.AssigneeRow.toDto(): ApprovalAssigneeDto = ApprovalAssigneeDto(
        id = id.toString(),
        type = ApprovalAssigneeType.valueOf(assigneeType),
        userId = userId?.toString(),
        userFullName = userFullName,
        roleId = roleId?.toString(),
        roleName = roleName
    )
}
