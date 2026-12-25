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
import org.supply.planning.api.AddProjectMemberRequest
import org.supply.planning.api.CloseProjectRequest
import org.supply.planning.api.CreateProjectRequest
import org.supply.planning.api.HandoffProjectSpecRequest
import org.supply.planning.api.OpenProjectRequest
import org.supply.planning.api.ProjectDemandSummaryDto
import org.supply.planning.api.ProjectDocumentSummaryDto
import org.supply.planning.api.ProjectDto
import org.supply.planning.api.ProjectHistoryEntryDto
import org.supply.planning.api.ProjectPriority
import org.supply.planning.api.ProjectStatus
import org.supply.planning.api.ProjectSummaryDto
import org.supply.planning.api.ProjectSupplyOverviewDto
import org.supply.planning.api.TaskDto
import org.supply.planning.api.TaskStatus
import java.time.Clock
import java.util.UUID

@Service
class ProjectService(
    private val repo: PlanningRepository,
    private val crossModulePort: PlanningCrossModulePort,
    private val auditPort: AuditPort,
    private val objectMapper: ObjectMapper,
    private val clock: Clock
) {
    fun listProjects(
        status: ProjectStatus?,
        search: String?,
        cursor: String?,
        limit: Int?
    ): PageResponse<ProjectDto> {
        val pageSize = PlanningCursorCodec.normalizeLimit(limit)
        val sort = "-id"
        val filterHash = PlanningCursorCodec.filterHash(status?.name, search?.trim()?.lowercase())
        val lastId = cursor?.let { PlanningCursorCodec.decode(it, sort, filterHash).lastId }

        val rows = repo.listProjects(status, search, lastId, pageSize)
        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.take(pageSize) else rows
        val nextCursor = if (hasMore && pageRows.isNotEmpty()) {
            PlanningCursorCodec.encode(pageRows.last().id, sort, filterHash)
        } else null

        return PageResponse(
            items = pageRows.map { toDto(it, repo.listProjectMembers(it.id)) },
            nextCursor = nextCursor
        )
    }

    fun getProject(id: Long): ProjectDto {
        val row = repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        return toDto(row, repo.listProjectMembers(row.id))
    }

    @Transactional
    fun createProject(
        actor: SubjectPrincipal,
        request: CreateProjectRequest,
        idempotencyKey: String?,
        traceId: String
    ): ProjectDto {
        val name = request.name.trim()
        if (name.isEmpty()) throw ValidationException("Название проекта обязательно")
        val ownerId = PlanningSupport.parseId(request.ownerId, "ownerId")
        val departmentId = request.departmentId?.let { PlanningSupport.parseId(it, "departmentId") }
        val plannedStart = PlanningSupport.parseDate(request.plannedStartAt, "plannedStartAt")
        val plannedEnd = PlanningSupport.parseDate(request.plannedEndAt, "plannedEndAt")
        if (plannedStart != null && plannedEnd != null && plannedEnd.isBefore(plannedStart)) {
            throw ValidationException("Плановая дата окончания не может быть раньше даты старта")
        }

        val normalizedBody = objectMapper.writeValueAsString(request)
        val idem = PlanningSupport.checkIdempotency(repo, actor.userId, "planning.project.create", idempotencyKey, "POST", "/api/v1/projects", normalizedBody)
        if (idem?.second != null) {
            return PlanningSupport.readCached(objectMapper, idem.second!!.resultJson)
        }

        val now = clock.instant()
        val number = "PRJ-${now.epochSecond}-${UUID.randomUUID().toString().take(4).uppercase()}"
        val row = repo.insertProject(
            number = number,
            name = name,
            fullName = request.fullName?.trim()?.takeIf { it.isNotEmpty() },
            description = request.description?.trim()?.takeIf { it.isNotEmpty() },
            projectType = request.projectType,
            customer = request.customer?.trim()?.takeIf { it.isNotEmpty() },
            ownerId = ownerId,
            departmentId = departmentId,
            plannedStart = plannedStart,
            plannedEnd = plannedEnd,
            priority = request.priority ?: ProjectPriority.NORMAL,
            createdBy = actor.userId,
            now = now
        )

        repo.addProjectMember(row.id, ownerId, actor.userId, now)
        if (actor.userId != ownerId) {
            repo.addProjectMember(row.id, actor.userId, actor.userId, now)
        }
        repo.insertProjectHistory(row.id, "CREATED", "Проект создан", actor.userId, mapOf("number" to row.number), now)

        val dto = toDto(row, repo.listProjectMembers(row.id))
        repo.saveCommandAndOutbox(
            actorId = actor.userId,
            operation = "planning.project.create",
            clientKey = idempotencyKey,
            digest = idem?.first,
            status = 201,
            resultObj = dto,
            topic = "planning.project.created",
            aggregateId = row.id.toString(),
            outboxPayload = mapOf("projectId" to row.id.toString(), "number" to row.number),
            now = now
        )
        auditPort.record(AuditEvent(actor.userId, "PROJECT_CREATED", "PROJECT", row.id, traceId, details = mapOf("number" to row.number)))
        return dto
    }

    @Transactional
    fun openProject(
        id: Long,
        actor: SubjectPrincipal,
        request: OpenProjectRequest,
        idempotencyKey: String?,
        traceId: String
    ): ProjectDto {
        val reason = request.openingReason.trim()
        if (reason.isEmpty()) throw ValidationException("Основание открытия проекта обязательно")
        val version = PlanningSupport.parseVersion(request.version)
        val plannedStart = PlanningSupport.parseDate(request.plannedStartAt, "plannedStartAt")
        val plannedEnd = PlanningSupport.parseDate(request.plannedEndAt, "plannedEndAt")
        if (plannedStart != null && plannedEnd != null && plannedEnd.isBefore(plannedStart)) {
            throw ValidationException("Плановая дата окончания не может быть раньше даты старта")
        }

        val normalizedBody = objectMapper.writeValueAsString(request)
        val idem = PlanningSupport.checkIdempotency(repo, actor.userId, "planning.project.open:$id", idempotencyKey, "POST", "/api/v1/projects/$id/open", normalizedBody)
        if (idem?.second != null) {
            return PlanningSupport.readCached(objectMapper, idem.second!!.resultJson)
        }

        val existing = repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        PlanningStateMachine.requireProjectTransition(existing.status, ProjectStatus.IN_PROGRESS)

        val now = clock.instant()
        val updated = repo.openProject(id, version, reason, plannedStart, plannedEnd, actor.userId, now)
        repo.insertProjectHistory(id, "OPENED", "Проект открыт", actor.userId, mapOf("reason" to reason), now)

        val dto = toDto(updated, repo.listProjectMembers(id))
        repo.saveCommandAndOutbox(
            actorId = actor.userId,
            operation = "planning.project.open:$id",
            clientKey = idempotencyKey,
            digest = idem?.first,
            status = 200,
            resultObj = dto,
            topic = "planning.project.opened",
            aggregateId = id.toString(),
            outboxPayload = mapOf("projectId" to id.toString(), "status" to dto.status.name),
            now = now
        )
        auditPort.record(AuditEvent(actor.userId, "PROJECT_OPENED", "PROJECT", id, traceId, details = mapOf("version" to dto.version)))
        return dto
    }

    @Transactional
    fun closeProject(
        id: Long,
        actor: SubjectPrincipal,
        request: CloseProjectRequest,
        idempotencyKey: String?,
        traceId: String
    ): ProjectDto {
        val version = PlanningSupport.parseVersion(request.version)
        val normalizedBody = objectMapper.writeValueAsString(request)
        val idem = PlanningSupport.checkIdempotency(repo, actor.userId, "planning.project.close:$id", idempotencyKey, "POST", "/api/v1/projects/$id/close", normalizedBody)
        if (idem?.second != null) {
            return PlanningSupport.readCached(objectMapper, idem.second!!.resultJson)
        }

        val existing = repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        PlanningStateMachine.requireProjectTransition(existing.status, ProjectStatus.CLOSED)

        val now = clock.instant()
        val updated = repo.closeProject(id, version, request.reason?.trim()?.takeIf { it.isNotEmpty() }, actor.userId, now)
        repo.insertProjectHistory(id, "CLOSED", "Проект закрыт", actor.userId, mapOf("reason" to (request.reason ?: "")), now)

        val dto = toDto(updated, repo.listProjectMembers(id))
        repo.saveCommandAndOutbox(
            actorId = actor.userId,
            operation = "planning.project.close:$id",
            clientKey = idempotencyKey,
            digest = idem?.first,
            status = 200,
            resultObj = dto,
            topic = "planning.project.closed",
            aggregateId = id.toString(),
            outboxPayload = mapOf("projectId" to id.toString(), "status" to dto.status.name),
            now = now
        )
        auditPort.record(AuditEvent(actor.userId, "PROJECT_CLOSED", "PROJECT", id, traceId, details = mapOf("version" to dto.version)))
        return dto
    }

    fun getProjectSummary(id: Long, actor: SubjectPrincipal): ProjectSummaryDto {
        val project = repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        val (totalTasks, closedTasks) = repo.countProjectTasks(id)
        val members = repo.listProjectMembers(id)
        val demands = crossModulePort.listProjectDemands(id)
        val docs = crossModulePort.listProjectDocuments(id)
        val isMember = members.any { it.userId == actor.userId.toString() } || project.ownerId == actor.userId
        val canManageMembers = project.ownerId == actor.userId || PlanningSupport.isManager(actor)

        return ProjectSummaryDto(
            projectId = id.toString(),
            taskCount = totalTasks,
            openTaskCount = (totalTasks - closedTasks).coerceAtLeast(0),
            completedTaskCount = closedTasks,
            demandCount = demands.size,
            documentCount = docs.size,
            memberCount = members.size,
            isMember = isMember,
            canManageMembers = canManageMembers
        )
    }

    fun getProjectHistory(id: Long, limit: Int?): List<ProjectHistoryEntryDto> {
        repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        val normalized = (limit ?: 50).coerceIn(1, 200)
        return repo.listProjectHistory(id, normalized)
    }

    fun getProjectTasks(id: Long, status: TaskStatus?, taskService: TaskService): List<TaskDto> {
        repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        return taskService.listTasksByProject(id, status)
    }

    fun getProjectDemands(id: Long): List<ProjectDemandSummaryDto> {
        repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        return crossModulePort.listProjectDemands(id)
    }

    fun getProjectSupplyOverview(id: Long): ProjectSupplyOverviewDto {
        repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        return crossModulePort.getProjectSupplyOverview(id)
    }

    fun handoffSpecification(
        id: Long,
        actor: SubjectPrincipal,
        request: HandoffProjectSpecRequest,
        traceId: String
    ): ProjectDemandSummaryDto {
        repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        val result = crossModulePort.handoffSpecification(id, actor.userId, request, traceId)
        auditPort.record(AuditEvent(actor.userId, "PROJECT_SPEC_HANDOFF", "PROJECT", id, traceId, details = mapOf("demandId" to result.id)))
        return result
    }

    fun getProjectDocuments(id: Long): List<ProjectDocumentSummaryDto> {
        repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        return crossModulePort.listProjectDocuments(id)
    }

    @Transactional
    fun addMember(id: Long, actor: SubjectPrincipal, request: AddProjectMemberRequest, traceId: String): ProjectDto {
        val project = repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        val userId = PlanningSupport.parseId(request.userId, "userId")
        val now = clock.instant()
        repo.addProjectMember(id, userId, actor.userId, now)
        repo.insertProjectHistory(id, "MEMBER_ADDED", "Добавлен участник", actor.userId, mapOf("userId" to userId.toString()), now)
        auditPort.record(AuditEvent(actor.userId, "PROJECT_MEMBER_ADDED", "PROJECT", id, traceId, details = mapOf("userId" to userId.toString())))
        return toDto(project, repo.listProjectMembers(id))
    }

    @Transactional
    fun removeMember(id: Long, actor: SubjectPrincipal, userId: Long, traceId: String): ProjectDto {
        val project = repo.findProjectById(id) ?: throw NotFoundException("Проект не найден")
        val now = clock.instant()
        repo.removeProjectMember(id, userId)
        repo.insertProjectHistory(id, "MEMBER_REMOVED", "Удалён участник", actor.userId, mapOf("userId" to userId.toString()), now)
        auditPort.record(AuditEvent(actor.userId, "PROJECT_MEMBER_REMOVED", "PROJECT", id, traceId, details = mapOf("userId" to userId.toString())))
        return toDto(project, repo.listProjectMembers(id))
    }

    private fun toDto(row: ProjectRow, members: List<org.supply.planning.api.ProjectMemberDto>): ProjectDto =
        ProjectDto(
            id = row.id.toString(),
            number = row.number,
            name = row.name,
            fullName = row.fullName,
            description = row.description,
            projectType = row.projectType,
            customer = row.customer,
            ownerId = row.ownerId.toString(),
            departmentId = row.departmentId?.toString(),
            plannedStartAt = row.plannedStart?.toString(),
            plannedEndAt = row.plannedEnd?.toString(),
            priority = row.priority,
            status = row.status,
            openingReason = row.openingReason,
            openedBy = row.openedBy?.toString(),
            openedAt = PlanningSupport.formatInstant(row.openedAt),
            createdAt = PlanningSupport.formatInstant(row.createdAt),
            createdBy = row.createdBy.toString(),
            version = row.version.toString(),
            members = members
        )
}
