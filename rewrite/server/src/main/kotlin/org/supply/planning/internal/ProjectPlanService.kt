package org.supply.planning.internal

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import org.supply.planning.api.CloseProjectRiskRequest
import org.supply.planning.api.CreateProjectMilestoneRequest
import org.supply.planning.api.CreateProjectRiskRequest
import org.supply.planning.api.CreateProjectStageRequest
import org.supply.planning.api.ProjectMilestoneCommandRequest
import org.supply.planning.api.ProjectMilestoneDto
import org.supply.planning.api.ProjectMilestoneStatus
import org.supply.planning.api.ProjectPlanSummaryDto
import org.supply.planning.api.ProjectRiskCriticality
import org.supply.planning.api.ProjectRiskDto
import org.supply.planning.api.ProjectRiskStatus
import org.supply.planning.api.ProjectStageCommandRequest
import org.supply.planning.api.ProjectStageDto
import org.supply.planning.api.ProjectStageStatus
import org.supply.planning.api.UpdateProjectMilestoneRequest
import org.supply.planning.api.UpdateProjectRiskRequest
import org.supply.planning.api.UpdateProjectStageRequest
import java.time.Clock

@Service
class ProjectPlanService(
    private val repo: PlanningRepository,
    private val auditPort: AuditPort,
    private val clock: Clock
) {
    // --- Stages (F221, F222, F228-F233) ---

    fun listStages(projectId: Long, status: ProjectStageStatus?): List<ProjectStageDto> {
        repo.findProjectById(projectId) ?: throw NotFoundException("Проект не найден")
        val milestones = repo.listMilestones(projectId, null, null).groupBy { it.stageId }
        return repo.listStages(projectId, status).map { stage ->
            toStageDto(stage, milestones[stage.id].orEmpty().map(::toMilestoneDto))
        }
    }

    fun getStage(id: Long): ProjectStageDto {
        val stage = repo.findStageById(id) ?: throw NotFoundException("Этап проекта не найден")
        val milestones = repo.listMilestones(stage.projectId, stage.id, null).map(::toMilestoneDto)
        return toStageDto(stage, milestones)
    }

    @Transactional
    fun createStage(projectId: Long, actor: SubjectPrincipal, request: CreateProjectStageRequest, traceId: String): ProjectStageDto {
        repo.findProjectById(projectId) ?: throw NotFoundException("Проект не найден")
        val name = request.name.trim()
        if (name.isEmpty()) throw ValidationException("Название этапа обязательно")
        val plannedStart = PlanningSupport.parseDate(request.plannedStartAt, "plannedStartAt")
        val plannedEnd = PlanningSupport.parseDate(request.plannedEndAt, "plannedEndAt")
        if (plannedStart != null && plannedEnd != null && plannedEnd.isBefore(plannedStart)) {
            throw ValidationException("Плановая дата окончания этапа не может быть раньше даты старта")
        }
        val seq = request.sequence ?: repo.nextStageSequence(projectId)
        if (seq < 0) throw ValidationException("Порядковый номер этапа не может быть отрицательным")
        val responsibleId = request.responsibleId?.let { PlanningSupport.parseId(it, "responsibleId") }

        val now = clock.instant()
        val row = repo.insertStage(
            projectId = projectId,
            name = name,
            description = request.description?.trim()?.takeIf { it.isNotEmpty() },
            sequence = seq,
            plannedStart = plannedStart,
            plannedEnd = plannedEnd,
            responsibleId = responsibleId,
            completionCriteria = request.completionCriteria?.trim()?.takeIf { it.isNotEmpty() },
            createdBy = actor.userId,
            now = now
        )
        repo.insertProjectHistory(projectId, "STAGE_CREATED", "Добавлен этап: $name", actor.userId, mapOf("stageId" to row.id.toString()), now)
        auditPort.record(AuditEvent(actor.userId, "STAGE_CREATED", "PROJECT_STAGE", row.id, traceId))
        return toStageDto(row, emptyList())
    }

    @Transactional
    fun updateStage(id: Long, actor: SubjectPrincipal, request: UpdateProjectStageRequest, traceId: String): ProjectStageDto {
        repo.findStageById(id) ?: throw NotFoundException("Этап проекта не найден")
        val version = PlanningSupport.parseVersion(request.version)
        val plannedStart = PlanningSupport.parseDate(request.plannedStartAt, "plannedStartAt")
        val plannedEnd = PlanningSupport.parseDate(request.plannedEndAt, "plannedEndAt")
        val responsibleId = request.responsibleId?.let { PlanningSupport.parseId(it, "responsibleId") }

        val updated = repo.updateStage(
            id = id,
            expectedVersion = version,
            name = request.name?.trim()?.takeIf { it.isNotEmpty() },
            description = request.description?.trim(),
            sequence = request.sequence,
            plannedStart = plannedStart,
            plannedEnd = plannedEnd,
            responsibleId = responsibleId,
            completionCriteria = request.completionCriteria?.trim()
        )
        auditPort.record(AuditEvent(actor.userId, "STAGE_UPDATED", "PROJECT_STAGE", id, traceId, details = mapOf("version" to updated.version.toString())))
        return toStageDto(updated, repo.listMilestones(updated.projectId, updated.id, null).map(::toMilestoneDto))
    }

    @Transactional
    fun startStage(id: Long, actor: SubjectPrincipal, request: ProjectStageCommandRequest, traceId: String): ProjectStageDto {
        val stage = repo.findStageById(id) ?: throw NotFoundException("Этап проекта не найден")
        val version = PlanningSupport.parseVersion(request.version)
        PlanningStateMachine.requireStageTransition(stage.status, ProjectStageStatus.IN_PROGRESS)
        val now = clock.instant()
        val updated = repo.transitionStage(id, version, ProjectStageStatus.IN_PROGRESS, actualStart = now)
        repo.insertProjectHistory(stage.projectId, "STAGE_STARTED", "Этап запущен: ${stage.name}", actor.userId, mapOf("stageId" to id.toString()), now)
        auditPort.record(AuditEvent(actor.userId, "STAGE_STARTED", "PROJECT_STAGE", id, traceId))
        return toStageDto(updated, repo.listMilestones(updated.projectId, updated.id, null).map(::toMilestoneDto))
    }

    @Transactional
    fun completeStage(id: Long, actor: SubjectPrincipal, request: ProjectStageCommandRequest, traceId: String): ProjectStageDto {
        val stage = repo.findStageById(id) ?: throw NotFoundException("Этап проекта не найден")
        val version = PlanningSupport.parseVersion(request.version)
        PlanningStateMachine.requireStageTransition(stage.status, ProjectStageStatus.COMPLETED)
        val now = clock.instant()
        val updated = repo.transitionStage(id, version, ProjectStageStatus.COMPLETED, actualEnd = now)
        repo.insertProjectHistory(stage.projectId, "STAGE_COMPLETED", "Этап завершён: ${stage.name}", actor.userId, mapOf("stageId" to id.toString()), now)
        auditPort.record(AuditEvent(actor.userId, "STAGE_COMPLETED", "PROJECT_STAGE", id, traceId))
        return toStageDto(updated, repo.listMilestones(updated.projectId, updated.id, null).map(::toMilestoneDto))
    }

    @Transactional
    fun cancelStage(id: Long, actor: SubjectPrincipal, request: ProjectStageCommandRequest, traceId: String): ProjectStageDto {
        val stage = repo.findStageById(id) ?: throw NotFoundException("Этап проекта не найден")
        val version = PlanningSupport.parseVersion(request.version)
        val reason = request.note?.trim().orEmpty()
        if (reason.isEmpty()) throw ValidationException("Для отмены этапа необходимо указать причину (note)")
        PlanningStateMachine.requireStageTransition(stage.status, ProjectStageStatus.CANCELLED)
        val now = clock.instant()
        val updated = repo.transitionStage(id, version, ProjectStageStatus.CANCELLED, cancelReason = reason)
        repo.insertProjectHistory(stage.projectId, "STAGE_CANCELLED", "Этап отменён: ${stage.name}", actor.userId, mapOf("stageId" to id.toString(), "reason" to reason), now)
        auditPort.record(AuditEvent(actor.userId, "STAGE_CANCELLED", "PROJECT_STAGE", id, traceId))
        return toStageDto(updated, repo.listMilestones(updated.projectId, updated.id, null).map(::toMilestoneDto))
    }

    @Transactional
    fun deleteStage(id: Long, actor: SubjectPrincipal, version: String, traceId: String) {
        val stage = repo.findStageById(id) ?: throw NotFoundException("Этап проекта не найден")
        val expectedVersion = PlanningSupport.parseVersion(version)
        repo.deleteStage(id, expectedVersion)
        auditPort.record(AuditEvent(actor.userId, "STAGE_DELETED", "PROJECT_STAGE", id, traceId, details = mapOf("projectId" to stage.projectId.toString())))
    }

    // --- Milestones (F223, F224, F234-F237) ---

    fun listMilestones(projectId: Long, stageId: Long?, status: ProjectMilestoneStatus?): List<ProjectMilestoneDto> {
        repo.findProjectById(projectId) ?: throw NotFoundException("Проект не найден")
        return repo.listMilestones(projectId, stageId, status).map(::toMilestoneDto)
    }

    @Transactional
    fun createMilestone(projectId: Long, actor: SubjectPrincipal, request: CreateProjectMilestoneRequest, traceId: String): ProjectMilestoneDto {
        repo.findProjectById(projectId) ?: throw NotFoundException("Проект не найден")
        val name = request.name.trim()
        if (name.isEmpty()) throw ValidationException("Название контрольной точки обязательно")
        val stageId = request.stageId?.let { PlanningSupport.parseId(it, "stageId") }
        val responsibleId = request.responsibleId?.let { PlanningSupport.parseId(it, "responsibleId") }
        val plannedAt = PlanningSupport.parseDate(request.plannedAt, "plannedAt")

        val now = clock.instant()
        val row = repo.insertMilestone(
            projectId = projectId,
            stageId = stageId,
            name = name,
            description = request.description?.trim()?.takeIf { it.isNotEmpty() },
            plannedAt = plannedAt,
            responsibleId = responsibleId,
            createdBy = actor.userId,
            now = now
        )
        auditPort.record(AuditEvent(actor.userId, "MILESTONE_CREATED", "PROJECT_MILESTONE", row.id, traceId))
        return toMilestoneDto(row)
    }

    @Transactional
    fun updateMilestone(id: Long, actor: SubjectPrincipal, request: UpdateProjectMilestoneRequest, traceId: String): ProjectMilestoneDto {
        repo.findMilestoneById(id) ?: throw NotFoundException("Контрольная точка не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        val updated = repo.updateMilestone(
            id = id,
            expectedVersion = version,
            name = request.name?.trim()?.takeIf { it.isNotEmpty() },
            stageId = request.stageId?.let { PlanningSupport.parseId(it, "stageId") },
            description = request.description?.trim(),
            plannedAt = PlanningSupport.parseDate(request.plannedAt, "plannedAt"),
            responsibleId = request.responsibleId?.let { PlanningSupport.parseId(it, "responsibleId") },
            note = request.note?.trim()
        )
        auditPort.record(AuditEvent(actor.userId, "MILESTONE_UPDATED", "PROJECT_MILESTONE", id, traceId))
        return toMilestoneDto(updated)
    }

    @Transactional
    fun reachMilestone(id: Long, actor: SubjectPrincipal, request: ProjectMilestoneCommandRequest, traceId: String): ProjectMilestoneDto {
        val ms = repo.findMilestoneById(id) ?: throw NotFoundException("Контрольная точка не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        PlanningStateMachine.requireMilestoneTransition(ms.status, ProjectMilestoneStatus.REACHED)
        val now = clock.instant()
        val updated = repo.transitionMilestone(id, version, ProjectMilestoneStatus.REACHED, actualAt = now, note = request.note?.trim())
        auditPort.record(AuditEvent(actor.userId, "MILESTONE_REACHED", "PROJECT_MILESTONE", id, traceId))
        return toMilestoneDto(updated)
    }

    @Transactional
    fun missMilestone(id: Long, actor: SubjectPrincipal, request: ProjectMilestoneCommandRequest, traceId: String): ProjectMilestoneDto {
        val ms = repo.findMilestoneById(id) ?: throw NotFoundException("Контрольная точка не найдена")
        val version = PlanningSupport.parseVersion(request.version)
        PlanningStateMachine.requireMilestoneTransition(ms.status, ProjectMilestoneStatus.MISSED)
        val updated = repo.transitionMilestone(id, version, ProjectMilestoneStatus.MISSED, actualAt = null, note = request.note?.trim())
        auditPort.record(AuditEvent(actor.userId, "MILESTONE_MISSED", "PROJECT_MILESTONE", id, traceId))
        return toMilestoneDto(updated)
    }

    @Transactional
    fun deleteMilestone(id: Long, actor: SubjectPrincipal, version: String, traceId: String) {
        val ms = repo.findMilestoneById(id) ?: throw NotFoundException("Контрольная точка не найдена")
        repo.deleteMilestone(id, PlanningSupport.parseVersion(version))
        auditPort.record(AuditEvent(actor.userId, "MILESTONE_DELETED", "PROJECT_MILESTONE", id, traceId, details = mapOf("projectId" to ms.projectId.toString())))
    }

    // --- Risks (F225, F226, F238-F242) ---

    fun listRisks(projectId: Long, status: ProjectRiskStatus?): List<ProjectRiskDto> {
        repo.findProjectById(projectId) ?: throw NotFoundException("Проект не найден")
        return repo.listRisks(projectId, status).map(::toRiskDto)
    }

    @Transactional
    fun createRisk(projectId: Long, actor: SubjectPrincipal, request: CreateProjectRiskRequest, traceId: String): ProjectRiskDto {
        repo.findProjectById(projectId) ?: throw NotFoundException("Проект не найден")
        val title = request.title.trim()
        if (title.isEmpty()) throw ValidationException("Название риска обязательно")
        val now = clock.instant()
        val row = repo.insertRisk(
            projectId = projectId,
            title = title,
            description = request.description?.trim()?.takeIf { it.isNotEmpty() },
            category = request.category,
            probability = request.probability,
            impact = request.impact,
            criticality = request.criticality,
            responsibleId = request.responsibleId?.let { PlanningSupport.parseId(it, "responsibleId") },
            responsePlan = request.responsePlan?.trim()?.takeIf { it.isNotEmpty() },
            dueDate = PlanningSupport.parseDate(request.dueDate, "dueDate"),
            stageId = request.stageId?.let { PlanningSupport.parseId(it, "stageId") },
            taskId = request.taskId?.let { PlanningSupport.parseId(it, "taskId") },
            createdBy = actor.userId,
            now = now
        )
        auditPort.record(AuditEvent(actor.userId, "RISK_CREATED", "PROJECT_RISK", row.id, traceId))
        return toRiskDto(row)
    }

    @Transactional
    fun updateRisk(id: Long, actor: SubjectPrincipal, request: UpdateProjectRiskRequest, traceId: String): ProjectRiskDto {
        repo.findRiskById(id) ?: throw NotFoundException("Риск проекта не найден")
        val version = PlanningSupport.parseVersion(request.version)
        val updated = repo.updateRisk(
            id = id,
            expectedVersion = version,
            title = request.title?.trim()?.takeIf { it.isNotEmpty() },
            description = request.description?.trim(),
            category = request.category,
            probability = request.probability,
            impact = request.impact,
            criticality = request.criticality,
            responsibleId = request.responsibleId?.let { PlanningSupport.parseId(it, "responsibleId") },
            responsePlan = request.responsePlan?.trim(),
            dueDate = PlanningSupport.parseDate(request.dueDate, "dueDate"),
            stageId = request.stageId?.let { PlanningSupport.parseId(it, "stageId") },
            taskId = request.taskId?.let { PlanningSupport.parseId(it, "taskId") }
        )
        auditPort.record(AuditEvent(actor.userId, "RISK_UPDATED", "PROJECT_RISK", id, traceId))
        return toRiskDto(updated)
    }

    @Transactional
    fun mitigateRisk(id: Long, actor: SubjectPrincipal, request: ProjectMilestoneCommandRequest, traceId: String): ProjectRiskDto {
        val risk = repo.findRiskById(id) ?: throw NotFoundException("Риск проекта не найден")
        val version = PlanningSupport.parseVersion(request.version)
        PlanningStateMachine.requireRiskTransition(risk.status, ProjectRiskStatus.MITIGATING)
        val updated = repo.transitionRisk(id, version, ProjectRiskStatus.MITIGATING, outcome = request.note?.trim())
        auditPort.record(AuditEvent(actor.userId, "RISK_MITIGATING", "PROJECT_RISK", id, traceId))
        return toRiskDto(updated)
    }

    @Transactional
    fun reopenRisk(id: Long, actor: SubjectPrincipal, request: ProjectMilestoneCommandRequest, traceId: String): ProjectRiskDto {
        val risk = repo.findRiskById(id) ?: throw NotFoundException("Риск проекта не найден")
        val version = PlanningSupport.parseVersion(request.version)
        PlanningStateMachine.requireRiskTransition(risk.status, ProjectRiskStatus.OPEN)
        val updated = repo.transitionRisk(id, version, ProjectRiskStatus.OPEN, outcome = request.note?.trim())
        auditPort.record(AuditEvent(actor.userId, "RISK_REOPENED", "PROJECT_RISK", id, traceId))
        return toRiskDto(updated)
    }

    @Transactional
    fun closeRisk(id: Long, actor: SubjectPrincipal, request: CloseProjectRiskRequest, traceId: String): ProjectRiskDto {
        val risk = repo.findRiskById(id) ?: throw NotFoundException("Риск проекта не найден")
        val version = PlanningSupport.parseVersion(request.version)
        val outcome = request.outcome.trim()
        if (outcome.isEmpty()) throw ValidationException("Необходимо указать результат закрытия риска (outcome)")
        if (request.status != ProjectRiskStatus.CLOSED && request.status != ProjectRiskStatus.ACCEPTED) {
            throw ValidationException("Статус закрытия риска должен быть CLOSED или ACCEPTED")
        }
        PlanningStateMachine.requireRiskTransition(risk.status, request.status)
        val now = clock.instant()
        val updated = repo.transitionRisk(id, version, request.status, outcome = outcome, closedBy = actor.userId, closedAt = now)
        auditPort.record(AuditEvent(actor.userId, "RISK_CLOSED", "PROJECT_RISK", id, traceId, details = mapOf("status" to request.status.name)))
        return toRiskDto(updated)
    }

    @Transactional
    fun deleteRisk(id: Long, actor: SubjectPrincipal, version: String, traceId: String) {
        val risk = repo.findRiskById(id) ?: throw NotFoundException("Риск проекта не найден")
        repo.deleteRisk(id, PlanningSupport.parseVersion(version))
        auditPort.record(AuditEvent(actor.userId, "RISK_DELETED", "PROJECT_RISK", id, traceId, details = mapOf("projectId" to risk.projectId.toString())))
    }

    // --- Plan Summary (F227) ---

    fun getPlanSummary(projectId: Long): ProjectPlanSummaryDto {
        repo.findProjectById(projectId) ?: throw NotFoundException("Проект не найден")
        val stages = repo.listStages(projectId, null)
        val milestones = repo.listMilestones(projectId, null, null)
        val risks = repo.listRisks(projectId, null)

        val currentStage = stages.firstOrNull { it.status == ProjectStageStatus.IN_PROGRESS }
            ?: stages.firstOrNull { it.status == ProjectStageStatus.PLANNED }
        val nextMilestone = milestones.firstOrNull { it.status == ProjectMilestoneStatus.PLANNED }
        val openRisks = risks.filter { it.status == ProjectRiskStatus.OPEN || it.status == ProjectRiskStatus.MITIGATING }

        return ProjectPlanSummaryDto(
            projectId = projectId.toString(),
            stageCount = stages.size,
            completedStageCount = stages.count { it.status == ProjectStageStatus.COMPLETED },
            currentStageId = currentStage?.id?.toString(),
            currentStageName = currentStage?.name,
            milestoneCount = milestones.size,
            reachedMilestoneCount = milestones.count { it.status == ProjectMilestoneStatus.REACHED },
            nextMilestoneId = nextMilestone?.id?.toString(),
            nextMilestoneName = nextMilestone?.name,
            nextMilestonePlannedAt = nextMilestone?.plannedAt?.toString(),
            openRiskCount = openRisks.size,
            criticalRiskCount = openRisks.count { it.criticality == ProjectRiskCriticality.CRITICAL }
        )
    }

    private fun toStageDto(row: ProjectStageRow, milestones: List<ProjectMilestoneDto>): ProjectStageDto =
        ProjectStageDto(
            id = row.id.toString(),
            projectId = row.projectId.toString(),
            name = row.name,
            description = row.description,
            sequence = row.sequence,
            status = row.status,
            plannedStartAt = row.plannedStartAt?.toString(),
            plannedEndAt = row.plannedEndAt?.toString(),
            actualStartAt = PlanningSupport.formatInstant(row.actualStartAt),
            actualEndAt = PlanningSupport.formatInstant(row.actualEndAt),
            responsibleId = row.responsibleId?.toString(),
            completionCriteria = row.completionCriteria,
            cancelReason = row.cancelReason,
            createdAt = PlanningSupport.formatInstant(row.createdAt) ?: "",
            createdBy = row.createdBy.toString(),
            version = row.version.toString(),
            milestones = milestones
        )

    private fun toMilestoneDto(row: ProjectMilestoneRow): ProjectMilestoneDto =
        ProjectMilestoneDto(
            id = row.id.toString(),
            projectId = row.projectId.toString(),
            stageId = row.stageId?.toString(),
            name = row.name,
            description = row.description,
            plannedAt = row.plannedAt?.toString(),
            actualAt = PlanningSupport.formatInstant(row.actualAt),
            status = row.status,
            responsibleId = row.responsibleId?.toString(),
            note = row.note,
            createdAt = PlanningSupport.formatInstant(row.createdAt) ?: "",
            createdBy = row.createdBy.toString(),
            version = row.version.toString()
        )

    private fun toRiskDto(row: ProjectRiskRow): ProjectRiskDto =
        ProjectRiskDto(
            id = row.id.toString(),
            projectId = row.projectId.toString(),
            title = row.title,
            description = row.description,
            category = row.category,
            probability = row.probability,
            impact = row.impact,
            criticality = row.criticality,
            status = row.status,
            responsibleId = row.responsibleId?.toString(),
            responsePlan = row.responsePlan,
            dueDate = row.dueDate?.toString(),
            stageId = row.stageId?.toString(),
            taskId = row.taskId?.toString(),
            outcome = row.outcome,
            closedAt = PlanningSupport.formatInstant(row.closedAt),
            closedBy = row.closedBy?.toString(),
            createdAt = PlanningSupport.formatInstant(row.createdAt) ?: "",
            createdBy = row.createdBy.toString(),
            version = row.version.toString()
        )
}
