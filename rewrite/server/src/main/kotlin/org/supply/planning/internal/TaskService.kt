package org.supply.planning.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.api.PageResponse
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import org.supply.planning.api.AssignTaskRequest
import org.supply.planning.api.BlockTaskRequest
import org.supply.planning.api.CancelTaskRequest
import org.supply.planning.api.CreateTaskRequest
import org.supply.planning.api.ReopenTaskRequest
import org.supply.planning.api.ReviewDecision
import org.supply.planning.api.ReviewTaskRequest
import org.supply.planning.api.SubmitResultRequest
import org.supply.planning.api.TaskArea
import org.supply.planning.api.TaskCommandRequest
import org.supply.planning.api.TaskDto
import org.supply.planning.api.TaskParticipantRole
import org.supply.planning.api.TaskPriority
import org.supply.planning.api.TaskStatus
import org.supply.planning.api.TaskWorkType
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

@Service
class TaskService(
    private val repo: PlanningRepository,
    private val auditPort: AuditPort,
    private val objectMapper: ObjectMapper,
    private val clock: Clock
) {
    fun listTasks(
        status: TaskStatus?,
        area: TaskArea?,
        projectId: Long?,
        assigneeId: Long?,
        search: String?,
        overdueOnly: Boolean?,
        cursor: String?,
        limit: Int?
    ): PageResponse<TaskDto> {
        val pageSize = PlanningCursorCodec.normalizeLimit(limit)
        val sort = "-id"
        val filterHash = PlanningCursorCodec.filterHash(
            status?.name,
            area?.name,
            projectId?.toString(),
            assigneeId?.toString(),
            search?.trim()?.lowercase(),
            overdueOnly?.toString()
        )
        val lastId = cursor?.let { PlanningCursorCodec.decode(it, sort, filterHash).lastId }
        val overdueBefore = if (overdueOnly == true) LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC) else null

        val rows = repo.listTasks(status, area, projectId, assigneeId, search, overdueBefore, lastId, pageSize)
        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.take(pageSize) else rows
        val nextCursor = if (hasMore && pageRows.isNotEmpty()) {
            PlanningCursorCodec.encode(pageRows.last().id, sort, filterHash)
        } else null

        return PageResponse(
            items = pageRows.map(::toDtoWithParticipants),
            nextCursor = nextCursor
        )
    }

    fun listTasksByProject(projectId: Long, status: TaskStatus?): List<TaskDto> =
        repo.listTasksByProject(projectId, status).map(::toDtoWithParticipants)

    fun getTask(id: Long): TaskDto {
        val row = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        return toDtoWithParticipants(row)
    }

    @Transactional
    fun createTask(
        actor: SubjectPrincipal,
        request: CreateTaskRequest,
        idempotencyKey: String?,
        traceId: String
    ): TaskDto {
        val title = request.title.trim()
        if (title.isEmpty()) throw ValidationException("Название задачи обязательно")
        val projectId = request.projectId?.let { PlanningSupport.parseId(it, "projectId") }
        val departmentId = request.departmentId?.let { PlanningSupport.parseId(it, "departmentId") }
        val assigneeId = request.assigneeId?.let { PlanningSupport.parseId(it, "assigneeId") }
        val reviewerId = request.reviewerId?.let { PlanningSupport.parseId(it, "reviewerId") }
        val coexecutorIds = request.coexecutorIds.map { PlanningSupport.parseId(it, "coexecutorIds") }.distinct()
        val observerIds = request.observerIds.map { PlanningSupport.parseId(it, "observerIds") }.distinct()
        if (request.area == TaskArea.PROJECT && projectId == null) {
            throw ValidationException("Для проектной задачи необходимо указать projectId")
        }
        if (request.type == TaskWorkType.REVIEWED && reviewerId == null) {
            throw ValidationException("Для задачи с приёмкой необходимо указать проверяющего (reviewerId)")
        }

        val normalizedBody = objectMapper.writeValueAsString(request)
        val idem = PlanningSupport.checkIdempotency(repo, actor.userId, "planning.task.create", idempotencyKey, "POST", "/api/v1/tasks", normalizedBody)
        if (idem?.second != null) {
            return PlanningSupport.readCached(objectMapper, idem.second!!.resultJson)
        }

        val now = clock.instant()
        val number = "TSK-${now.epochSecond}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val initialStatus = if (assigneeId != null) TaskStatus.ASSIGNED else TaskStatus.NEW
        val row = repo.insertTask(
            number = number,
            area = request.area,
            workType = request.type,
            initialStatus = initialStatus,
            title = title,
            description = request.description?.trim()?.takeIf { it.isNotEmpty() },
            acceptanceCriteria = request.acceptanceCriteria?.trim()?.takeIf { it.isNotEmpty() },
            initiatorId = actor.userId,
            assigneeId = assigneeId,
            reviewerId = reviewerId,
            projectId = projectId,
            departmentId = departmentId,
            dueDate = PlanningSupport.parseDate(request.dueDate, "dueDate"),
            plannedStartAt = PlanningSupport.parseDate(request.plannedStartAt, "plannedStartAt"),
            priority = request.priority ?: TaskPriority.NORMAL,
            createdBy = actor.userId,
            now = now
        )

        // Participation triple (task_id, user_id, role) per V9
        repo.addTaskParticipant(row.id, actor.userId, TaskParticipantRole.INITIATOR, now)
        assigneeId?.let { repo.addTaskParticipant(row.id, it, TaskParticipantRole.ASSIGNEE, now) }
        reviewerId?.let { repo.addTaskParticipant(row.id, it, TaskParticipantRole.REVIEWER, now) }
        coexecutorIds.forEach { repo.addTaskParticipant(row.id, it, TaskParticipantRole.COEXECUTOR, now) }
        observerIds.forEach { repo.addTaskParticipant(row.id, it, TaskParticipantRole.OBSERVER, now) }
        repo.insertTaskStatusHistory(row.id, null, initialStatus, actor.userId, "Создание задачи", now)

        val dto = toDtoWithParticipants(row)
        repo.saveCommandAndOutbox(
            actorId = actor.userId,
            operation = "planning.task.create",
            clientKey = idempotencyKey,
            digest = idem?.first,
            status = 201,
            resultObj = dto,
            topic = "planning.task.created",
            aggregateId = row.id.toString(),
            outboxPayload = mapOf("taskId" to row.id.toString(), "number" to row.number),
            now = now
        )
        auditPort.record(AuditEvent(actor.userId, "TASK_CREATED", "TASK", row.id, traceId, details = mapOf("number" to row.number)))
        return dto
    }

    @Transactional
    fun assignTask(id: Long, actor: SubjectPrincipal, request: AssignTaskRequest, traceId: String): TaskDto {
        val task = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        val assigneeId = PlanningSupport.parseId(request.assigneeId, "assigneeId")
        val version = PlanningSupport.parseVersion(request.version)
        PlanningStateMachine.requireTaskTransition(task.status, TaskStatus.ASSIGNED)
        val now = clock.instant()
        val updated = repo.updateTaskState(id, version, TaskStatus.ASSIGNED, assigneeId = assigneeId)
        repo.addTaskParticipant(id, assigneeId, TaskParticipantRole.ASSIGNEE, now)
        repo.insertTaskStatusHistory(id, task.status, TaskStatus.ASSIGNED, actor.userId, "Назначен исполнитель $assigneeId", now)
        auditPort.record(AuditEvent(actor.userId, "TASK_ASSIGNED", "TASK", id, traceId, details = mapOf("assigneeId" to assigneeId.toString())))
        return toDtoWithParticipants(updated)
    }

    @Transactional
    fun acceptTask(id: Long, actor: SubjectPrincipal, request: TaskCommandRequest, traceId: String): TaskDto {
        val task = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        PlanningStateMachine.requireTaskTransition(task.status, TaskStatus.IN_PROGRESS)
        val now = clock.instant()
        val updated = repo.updateTaskState(id, version, TaskStatus.IN_PROGRESS, assigneeId = task.assigneeId ?: actor.userId)
        repo.insertTaskStatusHistory(id, task.status, TaskStatus.IN_PROGRESS, actor.userId, "Принята в работу", now)
        auditPort.record(AuditEvent(actor.userId, "TASK_ACCEPTED", "TASK", id, traceId))
        return toDtoWithParticipants(updated)
    }

    @Transactional
    fun startTask(id: Long, actor: SubjectPrincipal, request: TaskCommandRequest, traceId: String): TaskDto {
        val task = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        PlanningStateMachine.requireTaskTransition(task.status, TaskStatus.IN_PROGRESS)
        val now = clock.instant()
        val updated = repo.updateTaskState(id, version, TaskStatus.IN_PROGRESS)
        repo.insertTaskStatusHistory(id, task.status, TaskStatus.IN_PROGRESS, actor.userId, "Работа начата", now)
        auditPort.record(AuditEvent(actor.userId, "TASK_STARTED", "TASK", id, traceId))
        return toDtoWithParticipants(updated)
    }

    @Transactional
    fun submitResult(id: Long, actor: SubjectPrincipal, request: SubmitResultRequest, traceId: String): TaskDto {
        val task = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        val resultText = request.result.trim()
        if (resultText.isEmpty()) throw ValidationException("Результат выполнения задачи обязателен")
        val updated = repo.updateTaskState(id, version, task.status, result = resultText)
        auditPort.record(AuditEvent(actor.userId, "TASK_RESULT_SUBMITTED", "TASK", id, traceId))
        return toDtoWithParticipants(updated)
    }

    @Transactional
    fun sendToReview(id: Long, actor: SubjectPrincipal, request: TaskCommandRequest, traceId: String): TaskDto {
        val task = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        PlanningStateMachine.requireTaskTransition(task.status, TaskStatus.ON_REVIEW)
        val now = clock.instant()
        val updated = repo.updateTaskState(id, version, TaskStatus.ON_REVIEW)
        repo.insertTaskStatusHistory(id, task.status, TaskStatus.ON_REVIEW, actor.userId, "Отправлено на проверку", now)
        auditPort.record(AuditEvent(actor.userId, "TASK_SENT_TO_REVIEW", "TASK", id, traceId))
        return toDtoWithParticipants(updated)
    }

    @Transactional
    fun reviewTask(id: Long, actor: SubjectPrincipal, request: ReviewTaskRequest, traceId: String): TaskDto {
        val task = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        val targetStatus = when (request.decision) {
            ReviewDecision.ACCEPT -> TaskStatus.CLOSED
            ReviewDecision.RETURN -> {
                if (request.reason.isNullOrBlank()) {
                    throw ValidationException("При возврате на доработку необходимо указать причину (reason)")
                }
                TaskStatus.REWORK
            }
        }
        PlanningStateMachine.requireTaskTransition(task.status, targetStatus)
        val now = clock.instant()
        val updated = repo.updateTaskState(
            id = id,
            expectedVersion = version,
            newStatus = targetStatus,
            closedAt = if (targetStatus == TaskStatus.CLOSED) now else null
        )
        repo.insertTaskStatusHistory(id, task.status, targetStatus, actor.userId, request.reason?.trim() ?: request.decision.name, now)
        auditPort.record(AuditEvent(actor.userId, "TASK_REVIEWED", "TASK", id, traceId, details = mapOf("decision" to request.decision.name)))
        return toDtoWithParticipants(updated)
    }

    @Transactional
    fun closeTask(id: Long, actor: SubjectPrincipal, request: TaskCommandRequest, traceId: String): TaskDto {
        val task = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        if (task.workType == TaskWorkType.REVIEWED && task.status != TaskStatus.ON_REVIEW) {
            throw ValidationException("Задача с приёмкой закрывается через проверку (send-to-review / review)")
        }
        PlanningStateMachine.requireTaskTransition(task.status, TaskStatus.CLOSED)
        val now = clock.instant()
        val updated = repo.updateTaskState(id, version, TaskStatus.CLOSED, closedAt = now)
        repo.insertTaskStatusHistory(id, task.status, TaskStatus.CLOSED, actor.userId, "Задача закрыта", now)
        auditPort.record(AuditEvent(actor.userId, "TASK_CLOSED", "TASK", id, traceId))
        return toDtoWithParticipants(updated)
    }

    @Transactional
    fun blockTask(id: Long, actor: SubjectPrincipal, request: BlockTaskRequest, traceId: String): TaskDto {
        val task = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        val reason = request.reason.trim()
        if (reason.isEmpty()) throw ValidationException("Необходимо указать причину блокировки (reason)")
        PlanningStateMachine.requireTaskTransition(task.status, TaskStatus.BLOCKED)
        val now = clock.instant()
        val unblockResp = request.unblockResponsibleId?.let { PlanningSupport.parseId(it, "unblockResponsibleId") }
        val updated = repo.updateTaskState(
            id = id,
            expectedVersion = version,
            newStatus = TaskStatus.BLOCKED,
            blockedReason = reason,
            blockedBy = actor.userId,
            blockedAt = now,
            unblockResponsibleId = unblockResp
        )
        repo.insertTaskStatusHistory(id, task.status, TaskStatus.BLOCKED, actor.userId, reason, now)
        auditPort.record(AuditEvent(actor.userId, "TASK_BLOCKED", "TASK", id, traceId, details = mapOf("reason" to reason)))
        return toDtoWithParticipants(updated)
    }

    @Transactional
    fun unblockTask(id: Long, actor: SubjectPrincipal, request: TaskCommandRequest, traceId: String): TaskDto {
        val task = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        PlanningStateMachine.requireTaskTransition(task.status, TaskStatus.IN_PROGRESS)
        val now = clock.instant()
        val updated = repo.updateTaskState(id, version, TaskStatus.IN_PROGRESS, clearBlock = true)
        repo.insertTaskStatusHistory(id, task.status, TaskStatus.IN_PROGRESS, actor.userId, "Разблокирована", now)
        auditPort.record(AuditEvent(actor.userId, "TASK_UNBLOCKED", "TASK", id, traceId))
        return toDtoWithParticipants(updated)
    }

    @Transactional
    fun reopenTask(id: Long, actor: SubjectPrincipal, request: ReopenTaskRequest, traceId: String): TaskDto {
        val task = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        val reason = request.reason.trim()
        if (reason.isEmpty()) throw ValidationException("Необходимо указать причину переоткрытия (reason)")
        PlanningStateMachine.requireTaskTransition(task.status, TaskStatus.REWORK)
        val now = clock.instant()
        val updated = repo.updateTaskState(id, version, TaskStatus.REWORK, clearBlock = true)
        repo.insertTaskStatusHistory(id, task.status, TaskStatus.REWORK, actor.userId, reason, now)
        auditPort.record(AuditEvent(actor.userId, "TASK_REOPENED", "TASK", id, traceId, details = mapOf("reason" to reason)))
        return toDtoWithParticipants(updated)
    }

    @Transactional
    fun cancelTask(id: Long, actor: SubjectPrincipal, request: CancelTaskRequest, traceId: String): TaskDto {
        val task = repo.findTaskById(id) ?: throw NotFoundException("Задача не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        val reason = request.reason.trim()
        if (reason.isEmpty()) throw ValidationException("Необходимо указать причину отмены (reason)")
        PlanningStateMachine.requireTaskTransition(task.status, TaskStatus.CANCELLED)
        val now = clock.instant()
        val updated = repo.updateTaskState(id, version, TaskStatus.CANCELLED)
        repo.insertTaskStatusHistory(id, task.status, TaskStatus.CANCELLED, actor.userId, reason, now)
        auditPort.record(AuditEvent(actor.userId, "TASK_CANCELLED", "TASK", id, traceId, details = mapOf("reason" to reason)))
        return toDtoWithParticipants(updated)
    }

    private fun toDtoWithParticipants(row: TaskRow): TaskDto {
        val participants = repo.listTaskParticipantsByRole(row.id)
        return TaskDto(
            id = row.id.toString(),
            number = row.number,
            area = row.area,
            status = row.status,
            type = row.workType,
            title = row.title,
            description = row.description,
            acceptanceCriteria = row.acceptanceCriteria,
            result = row.result,
            initiatorId = row.initiatorId.toString(),
            assigneeId = row.assigneeId?.toString(),
            reviewerId = row.reviewerId?.toString(),
            coexecutorIds = participants[TaskParticipantRole.COEXECUTOR].orEmpty().map { it.toString() },
            observerIds = participants[TaskParticipantRole.OBSERVER].orEmpty().map { it.toString() },
            projectId = row.projectId?.toString(),
            departmentId = row.departmentId?.toString(),
            dueDate = row.dueDate?.toString(),
            plannedStartAt = row.plannedStartAt?.toString(),
            priority = row.priority,
            blockedReason = row.blockedReason,
            blockedBy = row.blockedBy?.toString(),
            blockedAt = PlanningSupport.formatInstant(row.blockedAt),
            unblockResponsibleId = row.unblockResponsibleId?.toString(),
            closedAt = PlanningSupport.formatInstant(row.closedAt),
            createdAt = PlanningSupport.formatInstant(row.createdAt),
            createdBy = row.createdBy.toString(),
            version = row.version.toString()
        )
    }
}
