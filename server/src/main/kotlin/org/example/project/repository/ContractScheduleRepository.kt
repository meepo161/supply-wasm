package org.example.project.repository

import org.example.project.dto.*
import org.example.project.model.CurrentUser
import org.example.project.service.ContractCalendar
import org.jooq.DSLContext
import org.jooq.Record
import java.time.LocalDate

class ContractScheduleRepository(private val db: DSLContext) {
    private companion object {
        const val SELECT_BOARD = """
            with visible as (
                select s.*, p.name project_name, p.customer, p.owner_id, p.status project_status, u.full_name lead_name
                from contract_schedules s join projects p on p.id=s.project_id join users u on u.id=s.lead_id
                where (? or p.owner_id=? or exists (
                    select from project_members pm where pm.project_id=p.id and pm.user_id=?
                )) and (?::bigint is null or p.id=?)
            ), supply as (
                select d.project_id, count(*)::int demands, count(*) filter(where d.status='COVERED')::int covered
                from demands d join visible v using(project_id)
                where d.status <> 'CANCELLED' group by d.project_id
            ), production as (
                select o.project_id, count(*)::int orders,
                    count(*) filter(where o.status in ('COMPLETED','CLOSED') and o.actual_quantity=o.planned_quantity)::int completed,
                    sum(o.planned_quantity)::int units,
                    sum(least(o.planned_quantity, (
                        select count(*) from product_instances i where i.order_id=o.id and i.project_id=o.project_id
                        and i.status='SHIPPED' and i.shipped_at is not null
                    )))::int shipped
                from production_orders o join visible v using(project_id)
                where o.status <> 'CANCELLED' group by o.project_id
            )
            select v.*, d.demands, d.covered, o.orders, o.completed, o.units, o.shipped,
                cp.position,cp.percentage,cp.milestone_id,cp.automatic auto_fact,
                (m.planned_at at time zone 'Europe/Moscow')::date::text planned,
                (m.actual_at at time zone 'Europe/Moscow')::date::text actual_day,
                to_char(m.actual_at at time zone 'Europe/Moscow','DD.MM.YYYY HH24:MI') actual,
                m.note, a.full_name author,
                (select count(*)::int from attachments f where f.entity_type='CONTRACT_REPORT' and f.entity_id=m.id) files
            from visible v join contract_points cp using(project_id)
            join project_milestones m on m.id=cp.milestone_id and m.project_id=v.project_id
            left join users a on a.id=cp.confirmed_by
            left join supply d on d.project_id=v.project_id
            left join production o on o.project_id=v.project_id
            order by v.project_id,cp.position
        """
    }

    private fun Record.long(key: String) = get(key, Long::class.javaObjectType)!!
    private fun Record.int(key: String) = get(key, Int::class.javaObjectType) ?: 0
    private fun Record.str(key: String) = get(key).toString()

    fun list(user: CurrentUser, today: LocalDate, projectId: Long? = null,
             includeHistory: Boolean = projectId != null): List<ContractScheduleDto> {
        val monday = today.with(java.time.DayOfWeek.MONDAY)
        val week = monday.toString()..monday.plusDays(6).toString()
        return db.fetch(SELECT_BOARD, user.hasPermission("projects", "read_any"), user.userId, user.userId, projectId, projectId)
            .groupBy { it.long("project_id") }.map { (id, rows) ->
                val row = rows.first()
                val settings = ContractSettings(
                    row.str("number"), row.long("lead_id"), row.str("signed_on"), row.str("due_on"),
                    rows.map { it.int("percentage") }, row.int("warning_days"), row["automatic"] == true,
                    row.str("comment"), row.long("version")
                )
                val editable = row.str("project_status") !in setOf("CLOSED", "CANCELLED")
                val manage = editable && (user.userId == row.long("owner_id") || user.hasPermission("projects", "manage_plan"))
                val points = rows.map {
                    val pos = it.int("position")
                    ContractPointDto(
                        it.long("milestone_id"), pos, ContractCalendar.names[pos - 1], it.str("planned"),
                        it["actual"] as String?, it["author"] as String?, it["note"] as String?,
                        it["auto_fact"] == true, it.int("files")
                    )
                }
                val next = points.firstOrNull { it.actual == null }
                ContractScheduleDto(
                    id, row.str("project_name"), row["customer"] as String?, row.str("lead_name"),
                    settings, row.long("version"), manage, manage || (editable && user.userId == settings.leadId),
                    ContractCalendar.status(next?.let { LocalDate.parse(it.planned) }, settings.warningDays, today),
                    next?.position, points,
                    ContractFactsDto(row.int("demands"), row.int("covered"), row.int("orders"),
                        row.int("completed"), row.int("units"), row.int("shipped")),
                    if (includeHistory) history(id) else emptyList(),
                    week.start, week.endInclusive,
                    rows.count { it["actual_day"]?.toString()?.let { date -> date in week } == true },
                    points.count { it.actual == null && it.planned in week }
                )
            }
    }

    private fun history(id: Long) = db.fetch(
        """select h.*, u.full_name, to_char(h.happened_at at time zone 'Europe/Moscow','DD.MM.YYYY HH24:MI') stamp
           from contract_history h left join users u on u.id=h.actor_id
           where h.project_id=? order by h.id desc""", id
    ).map {
        ContractHistoryDto(it["position"] as Int?, it.str("action"), it["full_name"] as String? ?: "ERP",
            it.str("stamp"), it["previous_date"]?.toString(), it["new_date"]?.toString(), it.str("note"))
    }

    fun record(id: Long, actor: Long?, action: String, note: String, position: Int? = null,
               previous: String? = null, date: String? = null) {
        db.execute("""insert into contract_history(project_id, actor_id, action, note, position, previous_date, new_date)
            values(?,?,?,?,?,?::date,?::date)""", id, actor, action, note, position, previous, date)
    }

    fun save(id: Long, request: ContractSettings) {
        val fields = arrayOf<Any>(request.number.trim(), request.leadId, request.start, request.due,
            request.warningDays, request.automatic, request.comment.trim(), id)
        if (request.version == null) {
            db.execute("""insert into contract_schedules(number, lead_id, signed_on, due_on, warning_days, automatic, comment, project_id)
                values(?,?,?::date,?::date,?,?,?,?)""", *fields)
        } else {
            db.execute("""update contract_schedules set number=?,lead_id=?,signed_on=?::date,due_on=?::date,
                warning_days=?,automatic=?,comment=?,version=version+1 where project_id=?""", *fields)
        }
    }

    fun attach(id: Long, position: Int, milestone: Long, percentage: Int) {
        db.execute("""insert into contract_points(project_id, position, milestone_id, percentage)
            values(?,?,?,?)""", id, position, milestone, percentage)
    }

    fun updatePlan(point: Long, percentage: Int, date: LocalDate, lead: Long, name: String) {
        db.execute("update contract_points set percentage=? where milestone_id=?", percentage, point)
        db.execute("""update project_milestones set name=?, planned_at=?::timestamptz, responsible_id=?, version=version+1
            where id=? and status='PLANNED'""", name, date.atStartOfDay(ContractCalendar.zone).toOffsetDateTime(), lead, point)
    }

    fun confirm(point: Long, actor: Long?, note: String, reopen: Boolean) {
        db.execute("""update project_milestones set status=?, actual_at=case when ? then null else now() end,
            note=?, version=version+1 where id=?""", if (reopen) "PLANNED" else "REACHED", reopen,
            if (reopen) null else note, point)
        db.execute("update contract_points set confirmed_by=?, automatic=? where milestone_id=?",
            if (reopen) null else actor, actor == null && !reopen, point)
        if (reopen) db.execute("delete from contract_reminders where milestone_id=?", point)
    }

    fun advance(id: Long, pauseAutomatic: Boolean = false) {
        db.execute("""update contract_schedules set version=version+1,
            automatic=automatic and not ? where project_id=?""", pauseAutomatic, id)
    }

    fun activeIds(today: LocalDate) = db.fetch("""
        select s.project_id from contract_schedules s join projects p on p.id=s.project_id
        join lateral (
            select c.position, m.planned_at from contract_points c
            join project_milestones m on m.id=c.milestone_id
            where c.project_id=p.id and m.status='PLANNED' order by c.position limit 1
        ) pending on true
        where p.status not in ('CLOSED','CANCELLED')
          and ((s.automatic and pending.position >= 3)
               or (pending.planned_at at time zone 'Europe/Moscow')::date <= ?::date + s.warning_days)
        """, today)
        .map { it.long("project_id") }

    fun claim(point: ContractPointDto, recipient: Long, kind: String): Boolean =
        db.execute("""insert into contract_reminders(milestone_id,planned_on,recipient_id,kind)
            values(?,?::date,?,?) on conflict do nothing""", point.id, point.planned, recipient, kind) == 1
}
