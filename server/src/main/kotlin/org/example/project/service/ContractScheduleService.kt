package org.example.project.service

import org.example.project.dto.*
import org.example.project.exception.ConflictException
import org.example.project.exception.ForbiddenException
import org.example.project.exception.NotFoundException
import org.example.project.exception.ValidationException
import org.example.project.generated.jooq.tables.records.ProjectsRecord
import org.example.project.model.CurrentUser
import org.example.project.repository.ContractScheduleRepository
import org.example.project.repository.ProjectPlanRepository
import org.example.project.repository.ProjectRepository
import org.jooq.DSLContext
import org.jooq.TransactionalCallable
import org.slf4j.LoggerFactory
import java.time.LocalDate

class ContractScheduleService(
    private val schedules: ContractScheduleRepository,
    private val projects: ProjectRepository,
    private val plan: ProjectPlanRepository,
    private val audit: AuditService,
    private val notifications: NotificationService,
    private val db: DSLContext
) {
    private companion object {
        val log = LoggerFactory.getLogger(ContractScheduleService::class.java)
    }

    private fun today() = LocalDate.now(ContractCalendar.zone)

    fun list(user: CurrentUser) = schedules.list(user, today())

    fun get(id: Long, user: CurrentUser): ContractScheduleDto {
        val project = projects.findById(id) ?: throw NotFoundException("project", id)
        checkRead(project, user)
        return load(id, user)
    }

    private fun load(id: Long, user: CurrentUser) = schedules.list(user, today(), id).singleOrNull()
        ?: throw NotFoundException("contract_schedule", id)

    private fun checkRead(project: ProjectsRecord, user: CurrentUser) {
        if (user.userId != project.ownerId && !user.hasPermission("projects", "read_any") &&
            !projects.isMember(project.id, user.userId)
        ) throw ForbiddenException("Нет доступа к проекту")
    }

    private fun lock(id: Long, user: CurrentUser): ProjectsRecord {
        val project = projects.lockById(id) ?: throw NotFoundException("project", id)
        checkRead(project, user)
        if (project.status in setOf("CLOSED", "CANCELLED")) throw ConflictException("Проект закрыт")
        return project
    }

    private fun checkVersion(expected: Long?, actual: Long?) {
        if (expected != actual) throw ConflictException("График изменился. Обновите данные")
    }

    private fun activeMember(project: ProjectsRecord, lead: Long) =
        (lead == project.ownerId || projects.isMember(project.id, lead)) &&
            db.fetchOne("select id from users where id=? and active", lead) != null

    fun save(id: Long, request: ContractSettings, user: CurrentUser): ContractScheduleDto =
        db.transactionResult(TransactionalCallable {
            val project = lock(id, user)
            if (user.userId != project.ownerId && !user.hasPermission("projects", "manage_plan"))
                throw ForbiddenException("Управление графиком доступно руководителю проекта")
            val previous = schedules.list(user, today(), id).singleOrNull()
            checkVersion(request.version, previous?.version)
            if (request.number.isBlank() || request.number.trim().length > 100)
                throw ValidationException("Укажите номер договора до 100 символов")
            if (!activeMember(project, request.leadId)) throw ValidationException("Выберите ведущего из участников проекта")
            if (request.warningDays !in 0..365) throw ValidationException("Укажите от 0 до 365 дней")
            if (request.comment.length > 2000 || request.reason.length > 2000)
                throw ValidationException("Максимум 2000 символов в каждом поле")
            val dates = ContractCalendar.plan(ContractCalendar.parse(request.start), ContractCalendar.parse(request.due), request.percentages)
            val old = previous?.settings
            val replan = old != null && (old.start != request.start || old.due != request.due || old.percentages != request.percentages)
            if (replan && request.reason.isBlank()) throw ValidationException("Укажите причину пересчёта сроков")
            if (replan && previous.next == null) throw ConflictException("Все отчёты уже приняты")
            if (old != null && old.number != request.number.trim() && previous.points.any { it.actual != null })
                throw ConflictException("Номер договора с принятыми отчётами менять нельзя")
            val planned = dates.mapIndexed { i, date ->
                val point = previous?.points?.get(i)
                if (point != null && (point.actual != null || !replan)) ContractCalendar.parse(point.planned) else date
            }
            if (planned.first() < ContractCalendar.parse(request.start) || planned.zipWithNext().any { it.first > it.second })
                throw ValidationException("Новые сроки противоречат плану уже принятых этапов")
            schedules.save(id, request)
            for ((i, date) in planned.withIndex()) {
                val name = "${request.number.trim()} · ${ContractCalendar.names[i]}"
                val percent = request.percentages[i]
                val point = previous?.points?.get(i)
                if (point == null) {
                    val milestone = plan.insertMilestone(id, null, name, contractReports[i],
                        date.atStartOfDay(ContractCalendar.zone).toOffsetDateTime(), request.leadId, user.userId)
                    schedules.attach(id, i + 1, milestone.id, percent)
                } else {
                    if (point.actual != null && old?.percentages?.get(i) != percent)
                        throw ValidationException("Норматив принятого этапа менять нельзя")
                    if (point.actual == null) schedules.updatePlan(point.id, percent, date, request.leadId, name)
                    if (date.toString() != point.planned)
                        schedules.record(id, user.userId, "MOVE", request.reason.trim(), i + 1, point.planned, date.toString())
                }
            }
            val action = if (old == null) "CREATE" else "SETTINGS"
            schedules.record(id, user.userId, action, request.reason.trim(), previous = old?.due, date = request.due)
            audit.log(user.userId, "CONTRACT_$action", "PROJECT", id, mapOf("number" to request.number, "leadId" to request.leadId))
            load(id, user)
        })

    fun command(id: Long, position: Int, cmd: ContractCommand, user: CurrentUser): ContractScheduleDto =
        db.transactionResult(TransactionalCallable {
            lock(id, user)
            val board = load(id, user)
            if (!board.canManage && !(cmd.action == ContractAction.REPORT && board.canReport))
                throw ForbiddenException("Недостаточно прав для этого действия")
            checkVersion(cmd.version, board.version)
            val point = board.points.firstOrNull { it.position == position }
                ?: throw ValidationException("Нет такого этапа")
            val note = cmd.note.trim()
            if (note.length > 2000) throw ValidationException("Максимум 2000 символов")
            if (note.isBlank() && (cmd.action != ContractAction.REPORT || point.files == 0))
                throw ValidationException("Добавьте отчёт или укажите причину изменения")
            when (cmd.action) {
                ContractAction.MOVE -> {
                    if (point.actual != null) throw ConflictException("Отчёт уже принят")
                    val date = ContractCalendar.parse(cmd.date)
                    val min = board.points.getOrNull(position - 2)?.planned ?: board.settings.start
                    val max = board.points.getOrNull(position)?.planned ?: board.settings.due
                    if (date !in ContractCalendar.parse(min)..ContractCalendar.parse(max) || date.toString() == point.planned)
                        throw ValidationException("Выберите другую дату между $min и $max")
                    schedules.updatePlan(point.id, board.settings.percentages[position - 1], date, board.settings.leadId,
                        "${board.settings.number} · ${point.name}")
                    schedules.record(id, user.userId, "MOVE", note, position, point.planned, date.toString())
                }
                ContractAction.REPORT -> {
                    if (board.next != position) throw ConflictException("Подтверждайте этапы по порядку")
                    schedules.confirm(point.id, user.userId, note, false)
                    schedules.record(id, user.userId, "REPORT", note, position)
                }
                ContractAction.REOPEN -> {
                    if (board.points.lastOrNull { it.actual != null }?.position != position)
                        throw ConflictException("Можно вернуть только последний принятый этап")
                    schedules.confirm(point.id, user.userId, note, true)
                    schedules.updatePlan(point.id, board.settings.percentages[position - 1],
                        ContractCalendar.parse(point.planned), board.settings.leadId, "${board.settings.number} · ${point.name}")
                    schedules.record(id, user.userId, "REOPEN", note, position)
                }
            }
            schedules.advance(id, pauseAutomatic = cmd.action == ContractAction.REOPEN)
            audit.log(user.userId, "CONTRACT_${cmd.action}", "PROJECT", id, mapOf("milestone" to point.id, "note" to note))
            load(id, user)
        })

    fun processDue(date: LocalDate = today()) {
        for (id in schedules.activeIds(date)) {
            try {
                val events = db.transactionResult(TransactionalCallable {
                    val project = projects.lockById(id) ?: throw NotFoundException("project", id)
                    if (project.status in setOf("CLOSED", "CANCELLED")) return@TransactionalCallable emptyList()
                    val owner = CurrentUser(project.ownerId, "", "", emptySet())
                    val board = schedules.list(owner, date, id, includeHistory = false).single()
                    var next = board.next ?: return@TransactionalCallable emptyList()
                    while (next <= board.points.size && autoConfirm(board, board.points[next - 1])) next++
                    val point = board.points.getOrNull(next - 1) ?: return@TransactionalCallable emptyList()
                    val status = ContractCalendar.status(ContractCalendar.parse(point.planned), board.settings.warningDays, date)
                    val recipients = when (status) {
                        ContractStatus.OVERDUE -> setOf(board.settings.leadId, project.ownerId)
                        ContractStatus.SOON -> setOf(board.settings.leadId)
                        else -> emptySet()
                    }
                    val kind = "CONTRACT_$status"
                    val targets = recipients.filter { activeMember(project, it) && schedules.claim(point, it, kind) }
                    val prefix = if (status == ContractStatus.OVERDUE) "Просрочка" else "Скоро отчёт"
                    notifications.createSystemNotifications(targets, kind, "PROJECT", id,
                        "$prefix по договору ${board.settings.number}. ${point.name}, срок ${point.planned}")
                })
                notifications.publishEvents(events)
            } catch (e: Exception) {
                log.error("Ошибка обработки графика проекта {}", id, e)
            }
        }
    }

    private fun autoConfirm(board: ContractScheduleDto, point: ContractPointDto): Boolean {
        if (!board.settings.automatic) return false
        val facts = board.facts
        val note = when {
            point.position == 3 && facts.demands > 0 && facts.covered == facts.demands ->
                "Обеспечены все заявки проекта (${facts.covered})"
            point.position == 4 && facts.orders > 0 && facts.orders == facts.completed ->
                "Завершены все производственные заказы (${facts.completed})"
            point.position == 5 && facts.plannedUnits > 0 && facts.shipped == facts.plannedUnits &&
                facts.orders == facts.completed -> "Отгружены все изделия (${facts.shipped})"
            else -> return false
        }
        schedules.confirm(point.id, null, note, false)
        schedules.record(board.projectId, null, "AUTO", note, point.position)
        schedules.advance(board.projectId)
        audit.log(null, "CONTRACT_AUTO", "PROJECT", board.projectId, mapOf("milestone" to point.id, "fact" to note))
        return true
    }
}
