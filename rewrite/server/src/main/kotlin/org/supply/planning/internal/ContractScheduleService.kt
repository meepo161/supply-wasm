package org.supply.planning.internal

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import org.supply.planning.api.ContractAction
import org.supply.planning.api.ContractCommandRequest
import org.supply.planning.api.ContractScheduleDto
import org.supply.planning.api.ContractSettingsDto
import org.supply.planning.api.ContractStatus
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

@Service
class ContractScheduleService(
    private val repo: PlanningRepository,
    private val crossModulePort: PlanningCrossModulePort,
    private val auditPort: AuditPort,
    private val clock: Clock
) {
    fun listSchedules(actor: SubjectPrincipal): List<ContractScheduleDto> {
        val statusOrder = mapOf(
            ContractStatus.OVERDUE to 0,
            ContractStatus.SOON to 1,
            ContractStatus.ON_TRACK to 2,
            ContractStatus.CLOSED to 3
        )
        return repo.listContractSchedules()
            .map { buildDto(it, actor) }
            .sortedWith(compareBy({ statusOrder[it.status] ?: 9 }, { it.projectId.toLongOrNull() ?: 0L }))
    }

    fun getSchedule(projectId: Long, actor: SubjectPrincipal): ContractScheduleDto {
        val row = repo.findContractSchedule(projectId) ?: throw NotFoundException("Договорный график не найден")
        return buildDto(row, actor)
    }

    @Transactional
    fun saveSchedule(
        projectId: Long,
        actor: SubjectPrincipal,
        request: ContractSettingsDto,
        traceId: String
    ): Pair<ContractScheduleDto, Boolean> {
        repo.findProjectById(projectId) ?: throw NotFoundException("Проект не найден")
        val number = request.number.trim()
        if (number.isEmpty()) throw ValidationException("Номер договора обязателен")
        val leadId = PlanningSupport.parseId(request.leadId, "leadId")
        val start = PlanningSupport.parseDate(request.start, "start")
            ?: throw ValidationException("Дата старта договора обязательна")
        val due = PlanningSupport.parseDate(request.due, "due")
            ?: throw ValidationException("Дата окончания договора обязательна")
        if (request.warningDays !in 0..365) {
            throw ValidationException("warningDays должен быть в диапазоне от 0 до 365")
        }

        val plannedDates = ContractCalendar.computePlannedDates(start, due, request.percentages)
        val now = clock.instant()
        val existing = repo.findContractSchedule(projectId)
        val created = existing == null

        if (existing == null) {
            repo.insertContractSchedule(
                projectId = projectId,
                number = number,
                leadId = leadId,
                startDate = start,
                dueDate = due,
                percentages = request.percentages,
                warningDays = request.warningDays,
                automatic = request.automatic,
                comment = request.comment.trim(),
                actorId = actor.userId,
                now = now
            )
            plannedDates.forEachIndexed { idx, date ->
                repo.upsertContractPoint(projectId, idx, ContractCalendar.POINT_NAMES[idx], date, request.automatic, now)
            }
            repo.insertContractHistory(projectId, null, "CREATED", actor.userId, null, due, request.reason.trim().ifEmpty { "Создан договорный график" }, now)
            auditPort.record(AuditEvent(actor.userId, "CONTRACT_SCHEDULE_CREATED", "CONTRACT_SCHEDULE", projectId, traceId))
        } else {
            val expectedVersion = request.version?.let { PlanningSupport.parseVersion(it) } ?: existing.version
            repo.updateContractSchedule(
                projectId = projectId,
                expectedVersion = expectedVersion,
                number = number,
                leadId = leadId,
                startDate = start,
                dueDate = due,
                percentages = request.percentages,
                warningDays = request.warningDays,
                automatic = request.automatic,
                comment = request.comment.trim(),
                actorId = actor.userId,
                now = now
            )
            plannedDates.forEachIndexed { idx, date ->
                repo.upsertContractPoint(projectId, idx, ContractCalendar.POINT_NAMES[idx], date, request.automatic, now)
            }
            repo.insertContractHistory(projectId, null, "UPDATED", actor.userId, existing.dueDate, due, request.reason.trim().ifEmpty { "Обновлены настройки графика" }, now)
            auditPort.record(AuditEvent(actor.userId, "CONTRACT_SCHEDULE_UPDATED", "CONTRACT_SCHEDULE", projectId, traceId))
        }

        val saved = repo.findContractSchedule(projectId) ?: throw NotFoundException("Договорный график не найден")
        return buildDto(saved, actor) to created
    }

    @Transactional
    fun applyPointCommand(
        projectId: Long,
        position: Int,
        actor: SubjectPrincipal,
        request: ContractCommandRequest,
        traceId: String
    ): ContractScheduleDto {
        if (position !in 0..4) {
            throw ValidationException("Позиция контрольной точки договора должна быть от 0 до 4")
        }
        val schedule = repo.findContractSchedule(projectId) ?: throw NotFoundException("Договорный график не найден")
        val version = PlanningSupport.parseVersion(request.version)
        val points = repo.listContractPoints(projectId)
        val point = points.firstOrNull { it.position == position }
            ?: throw NotFoundException("Контрольная точка договора не найдена")

        val now = clock.instant()
        val today = LocalDate.ofInstant(now, ZoneOffset.UTC)
        val note = request.note.trim()

        repo.bumpContractScheduleVersion(projectId, version, actor.userId, now)

        when (request.action) {
            ContractAction.REPORT -> {
                val actualDate = PlanningSupport.parseDate(request.date, "date") ?: today
                repo.reportContractPoint(projectId, position, actualDate, actor.userId, note, now)
                repo.insertContractHistory(projectId, position, "REPORT", actor.userId, point.actual?.let(LocalDate::parse), actualDate, note, now)
            }
            ContractAction.REOPEN -> {
                repo.reopenContractPoint(projectId, position, actor.userId, note, now)
                repo.insertContractHistory(projectId, position, "REOPEN", actor.userId, point.actual?.let(LocalDate::parse), null, note, now)
            }
            ContractAction.MOVE -> {
                val targetDate = PlanningSupport.parseDate(request.date, "date")
                    ?: throw ValidationException("Для переноса срока (MOVE) необходимо указать дату (date)")
                val prevPlanned = LocalDate.parse(point.planned)
                repo.moveContractPoint(projectId, position, targetDate, actor.userId, note, now)
                repo.insertContractHistory(projectId, position, "MOVE", actor.userId, prevPlanned, targetDate, note, now)
            }
        }

        auditPort.record(
            AuditEvent(
                actor.userId,
                "CONTRACT_POINT_${request.action.name}",
                "CONTRACT_SCHEDULE",
                projectId,
                traceId,
                details = mapOf("position" to position.toString())
            )
        )

        val updated = repo.findContractSchedule(projectId) ?: schedule
        return buildDto(updated, actor)
    }

    private fun buildDto(row: ContractScheduleRow, actor: SubjectPrincipal): ContractScheduleDto {
        val points = repo.listContractPoints(row.projectId)
        val history = repo.listContractHistory(row.projectId)
        val facts = crossModulePort.getContractFacts(row.projectId)
        val today = LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC)
        val (status, next) = ContractCalendar.computeStatus(points, today, row.warningDays)
        val (weekStart, weekEnd) = ContractCalendar.weekBounds(today)

        val reportsThisWeek = points.count { p ->
            p.actual != null && runCatching {
                val d = LocalDate.parse(p.actual)
                !d.isBefore(weekStart) && !d.isAfter(weekEnd)
            }.getOrDefault(false)
        }
        val pendingThisWeek = points.count { p ->
            p.actual == null && runCatching {
                val d = LocalDate.parse(p.planned)
                !d.isBefore(weekStart) && !d.isAfter(weekEnd)
            }.getOrDefault(false)
        }

        val canManage = PlanningSupport.isManager(actor) || row.leadId == actor.userId
        val canReport = canManage || actor.hasPermission("planning", "write") || actor.hasPermission("projects", "write")

        return ContractScheduleDto(
            projectId = row.projectId.toString(),
            projectName = row.projectName,
            customer = row.customer,
            lead = row.leadName,
            settings = ContractSettingsDto(
                number = row.number,
                leadId = row.leadId.toString(),
                start = row.startDate.toString(),
                due = row.dueDate.toString(),
                percentages = row.percentages,
                warningDays = row.warningDays,
                automatic = row.automatic,
                comment = row.comment,
                version = row.version.toString()
            ),
            version = row.version.toString(),
            canManage = canManage,
            canReport = canReport,
            status = status,
            next = next,
            points = points,
            facts = facts,
            history = history,
            weekStart = weekStart.toString(),
            weekEnd = weekEnd.toString(),
            reportsThisWeek = reportsThisWeek,
            pendingThisWeek = pendingThisWeek
        )
    }
}
