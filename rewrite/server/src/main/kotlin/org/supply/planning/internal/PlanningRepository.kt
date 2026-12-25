package org.supply.planning.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.Record
import org.jooq.impl.DSL
import org.springframework.stereotype.Repository
import org.supply.platform.error.ConflictException
import org.supply.platform.idempotency.IdempotencyRecord
import org.supply.planning.api.ContractHistoryDto
import org.supply.planning.api.ContractPointDto
import org.supply.planning.api.ProjectHistoryEntryDto
import org.supply.planning.api.ProjectMemberDto
import org.supply.planning.api.ProjectMilestoneStatus
import org.supply.planning.api.ProjectPriority
import org.supply.planning.api.ProjectRiskCategory
import org.supply.planning.api.ProjectRiskCriticality
import org.supply.planning.api.ProjectRiskLevel
import org.supply.planning.api.ProjectRiskStatus
import org.supply.planning.api.ProjectStageStatus
import org.supply.planning.api.ProjectStatus
import org.supply.planning.api.ProjectType
import org.supply.planning.api.TaskArea
import org.supply.planning.api.TaskParticipantRole
import org.supply.planning.api.TaskPriority
import org.supply.planning.api.TaskStatus
import org.supply.planning.api.TaskWorkType
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

// --- Internal persistence records ---

data class ProjectRow(
    val id: Long,
    val number: String,
    val name: String,
    val fullName: String?,
    val description: String?,
    val projectType: ProjectType?,
    val customer: String?,
    val ownerId: Long,
    val departmentId: Long?,
    val plannedStart: LocalDate?,
    val plannedEnd: LocalDate?,
    val priority: ProjectPriority,
    val status: ProjectStatus,
    val openingReason: String?,
    val openedBy: Long?,
    val openedAt: Instant?,
    val closeReason: String?,
    val closedBy: Long?,
    val closedAt: Instant?,
    val createdAt: Instant,
    val createdBy: Long,
    val version: Long
)

data class ProjectStageRow(
    val id: Long,
    val projectId: Long,
    val name: String,
    val description: String?,
    val sequence: Int,
    val status: ProjectStageStatus,
    val plannedStartAt: LocalDate?,
    val plannedEndAt: LocalDate?,
    val actualStartAt: Instant?,
    val actualEndAt: Instant?,
    val responsibleId: Long?,
    val completionCriteria: String?,
    val cancelReason: String?,
    val createdAt: Instant,
    val createdBy: Long,
    val version: Long
)

data class ProjectMilestoneRow(
    val id: Long,
    val projectId: Long,
    val stageId: Long?,
    val name: String,
    val description: String?,
    val plannedAt: LocalDate?,
    val actualAt: Instant?,
    val status: ProjectMilestoneStatus,
    val responsibleId: Long?,
    val note: String?,
    val createdAt: Instant,
    val createdBy: Long,
    val version: Long
)

data class ProjectRiskRow(
    val id: Long,
    val projectId: Long,
    val title: String,
    val description: String?,
    val category: ProjectRiskCategory,
    val probability: ProjectRiskLevel,
    val impact: ProjectRiskLevel,
    val criticality: ProjectRiskCriticality,
    val status: ProjectRiskStatus,
    val responsibleId: Long?,
    val responsePlan: String?,
    val dueDate: LocalDate?,
    val stageId: Long?,
    val taskId: Long?,
    val outcome: String?,
    val closedAt: Instant?,
    val closedBy: Long?,
    val createdAt: Instant,
    val createdBy: Long,
    val version: Long
)

data class TaskRow(
    val id: Long,
    val number: String,
    val area: TaskArea,
    val status: TaskStatus,
    val workType: TaskWorkType,
    val title: String,
    val description: String?,
    val acceptanceCriteria: String?,
    val result: String?,
    val initiatorId: Long,
    val assigneeId: Long?,
    val reviewerId: Long?,
    val projectId: Long?,
    val departmentId: Long?,
    val dueDate: LocalDate?,
    val plannedStartAt: LocalDate?,
    val priority: TaskPriority,
    val blockedReason: String?,
    val blockedBy: Long?,
    val blockedAt: Instant?,
    val unblockResponsibleId: Long?,
    val closedAt: Instant?,
    val createdAt: Instant,
    val createdBy: Long,
    val version: Long
)

data class ContractScheduleRow(
    val projectId: Long,
    val projectName: String,
    val customer: String?,
    val number: String,
    val leadId: Long,
    val leadName: String,
    val startDate: LocalDate,
    val dueDate: LocalDate,
    val percentages: List<Int>,
    val warningDays: Int,
    val automatic: Boolean,
    val comment: String,
    val version: Long
)

@Repository
class PlanningRepository(
    private val dsl: DSLContext,
    private val objectMapper: ObjectMapper
) {
    // --- Idempotency & Outbox (platform.*) ---

    fun findCommand(actorId: Long, operation: String, clientKey: String): IdempotencyRecord? {
        val r = dsl.select(CMD_ACTOR_ID, CMD_OPERATION, CMD_CLIENT_KEY, CMD_DIGEST, CMD_STATUS, CMD_RESULT)
            .from(T_COMMAND)
            .where(CMD_ACTOR_ID.eq(actorId).and(CMD_OPERATION.eq(operation)).and(CMD_CLIENT_KEY.eq(clientKey)))
            .fetchOne() ?: return null
        return IdempotencyRecord(
            actorId = r.get(CMD_ACTOR_ID)!!,
            operation = r.get(CMD_OPERATION)!!,
            clientKey = r.get(CMD_CLIENT_KEY)!!,
            digest = r.get(CMD_DIGEST)!!,
            status = r.get(CMD_STATUS)!!,
            resultJson = r.get(CMD_RESULT)?.data() ?: "{}"
        )
    }

    fun saveCommandAndOutbox(
        actorId: Long,
        operation: String,
        clientKey: String?,
        digest: String?,
        status: Int,
        resultObj: Any,
        topic: String,
        aggregateId: String,
        outboxPayload: Map<String, Any?>,
        now: Instant
    ): UUID {
        val commandId = UUID.randomUUID()
        val key = clientKey?.trim()?.takeIf { it.isNotEmpty() } ?: commandId.toString()
        val hash = digest ?: "0".repeat(64)
        val resultJson = JSONB.valueOf(objectMapper.writeValueAsString(resultObj))
        val payloadJson = JSONB.valueOf(objectMapper.writeValueAsString(outboxPayload))
        val ts = now.atOffset(ZoneOffset.UTC)

        dsl.insertInto(T_COMMAND)
            .set(CMD_ID, commandId)
            .set(CMD_ACTOR_ID, actorId)
            .set(CMD_OPERATION, operation)
            .set(CMD_CLIENT_KEY, key)
            .set(CMD_DIGEST, hash)
            .set(CMD_STATUS, status)
            .set(CMD_RESULT, resultJson)
            .set(CMD_CREATED_AT, ts)
            .execute()

        dsl.insertInto(T_OUTBOX)
            .set(OBX_ID, UUID.randomUUID())
            .set(OBX_COMMAND_ID, commandId)
            .set(OBX_ORDINAL, 0)
            .set(OBX_TOPIC, topic)
            .set(OBX_AGGREGATE_ID, aggregateId)
            .set(OBX_PAYLOAD, payloadJson)
            .set(OBX_CREATED_AT, ts)
            .set(OBX_ATTEMPTS, 0)
            .execute()

        return commandId
    }

    // --- Projects ---

    fun listProjects(status: ProjectStatus?, search: String?, lastId: Long?, limit: Int): List<ProjectRow> {
        val conds = mutableListOf<Condition>(DSL.noCondition())
        if (status != null) conds.add(PRJ_STATUS.eq(status.name))
        if (!search.isNullOrBlank()) {
            val pattern = "%${search.trim().lowercase()}%"
            conds.add(DSL.lower(PRJ_NAME).like(pattern).or(DSL.lower(PRJ_NUMBER).like(pattern)))
        }
        if (lastId != null) conds.add(PRJ_ID.lt(lastId))

        return dsl.selectFrom(T_PROJECTS)
            .where(conds)
            .orderBy(PRJ_ID.desc())
            .limit(limit + 1)
            .fetch(::mapProject)
    }

    fun findProjectById(id: Long): ProjectRow? =
        dsl.selectFrom(T_PROJECTS).where(PRJ_ID.eq(id)).fetchOne(::mapProject)

    fun insertProject(
        number: String,
        name: String,
        fullName: String?,
        description: String?,
        projectType: ProjectType?,
        customer: String?,
        ownerId: Long,
        departmentId: Long?,
        plannedStart: LocalDate?,
        plannedEnd: LocalDate?,
        priority: ProjectPriority,
        createdBy: Long,
        now: Instant
    ): ProjectRow {
        val ts = now.atOffset(ZoneOffset.UTC)
        return dsl.insertInto(T_PROJECTS)
            .set(PRJ_NUMBER, number)
            .set(PRJ_NAME, name)
            .set(PRJ_FULL_NAME, fullName)
            .set(PRJ_DESCRIPTION, description)
            .set(PRJ_TYPE, projectType?.name)
            .set(PRJ_CUSTOMER, customer)
            .set(PRJ_OWNER_ID, ownerId)
            .set(PRJ_DEPT_ID, departmentId)
            .set(PRJ_PLANNED_START, plannedStart)
            .set(PRJ_PLANNED_END, plannedEnd)
            .set(PRJ_PRIORITY, priority.name)
            .set(PRJ_STATUS, ProjectStatus.DRAFT.name)
            .set(PRJ_CREATED_AT, ts)
            .set(PRJ_CREATED_BY, createdBy)
            .set(PRJ_VERSION, 0L)
            .returningResult(PRJ_ID)
            .fetchOne()!!
            .value1()!!
            .let { findProjectById(it)!! }
    }

    fun openProject(
        id: Long,
        expectedVersion: Long,
        openingReason: String,
        plannedStart: LocalDate?,
        plannedEnd: LocalDate?,
        actorId: Long,
        now: Instant
    ): ProjectRow {
        val ts = now.atOffset(ZoneOffset.UTC)
        val updated = dsl.update(T_PROJECTS)
            .set(PRJ_STATUS, ProjectStatus.IN_PROGRESS.name)
            .set(PRJ_OPENING_REASON, openingReason)
            .set(PRJ_OPENED_BY, actorId)
            .set(PRJ_OPENED_AT, ts)
            .apply {
                if (plannedStart != null) set(PRJ_PLANNED_START, plannedStart)
                if (plannedEnd != null) set(PRJ_PLANNED_END, plannedEnd)
            }
            .set(PRJ_VERSION, PRJ_VERSION.plus(1L))
            .where(PRJ_ID.eq(id).and(PRJ_VERSION.eq(expectedVersion)))
            .execute()
        if (updated == 0) {
            val current = findProjectById(id)
            throw versionConflict("Проект", current?.version)
        }
        return findProjectById(id)!!
    }

    fun closeProject(
        id: Long,
        expectedVersion: Long,
        reason: String?,
        actorId: Long,
        now: Instant
    ): ProjectRow {
        val ts = now.atOffset(ZoneOffset.UTC)
        val updated = dsl.update(T_PROJECTS)
            .set(PRJ_STATUS, ProjectStatus.CLOSED.name)
            .set(PRJ_CLOSE_REASON, reason)
            .set(PRJ_CLOSED_BY, actorId)
            .set(PRJ_CLOSED_AT, ts)
            .set(PRJ_VERSION, PRJ_VERSION.plus(1L))
            .where(PRJ_ID.eq(id).and(PRJ_VERSION.eq(expectedVersion)))
            .execute()
        if (updated == 0) {
            val current = findProjectById(id)
            throw versionConflict("Проект", current?.version)
        }
        return findProjectById(id)!!
    }

    fun listProjectMembers(projectId: Long): List<ProjectMemberDto> =
        dsl.select(PM_USER_ID, USR_FULL_NAME, PM_ADDED_AT, PM_ADDED_BY)
            .from(T_PROJECT_MEMBERS)
            .join(T_USERS).on(USR_ID.eq(PM_USER_ID))
            .where(PM_PROJECT_ID.eq(projectId))
            .orderBy(PM_ADDED_AT.asc(), PM_USER_ID.asc())
            .fetch { r ->
                ProjectMemberDto(
                    userId = r.get(PM_USER_ID)!!.toString(),
                    fullName = r.get(USR_FULL_NAME)!!,
                    addedAt = PlanningSupport.formatInstant(r.get(PM_ADDED_AT)?.toInstant()),
                    addedBy = r.get(PM_ADDED_BY)?.toString()
                )
            }

    fun addProjectMember(projectId: Long, userId: Long, addedBy: Long, now: Instant) {
        dsl.insertInto(T_PROJECT_MEMBERS)
            .set(PM_PROJECT_ID, projectId)
            .set(PM_USER_ID, userId)
            .set(PM_ADDED_BY, addedBy)
            .set(PM_ADDED_AT, now.atOffset(ZoneOffset.UTC))
            .onConflictDoNothing()
            .execute()
    }

    fun removeProjectMember(projectId: Long, userId: Long): Int =
        dsl.deleteFrom(T_PROJECT_MEMBERS)
            .where(PM_PROJECT_ID.eq(projectId).and(PM_USER_ID.eq(userId)))
            .execute()

    fun isProjectMember(projectId: Long, userId: Long): Boolean =
        dsl.fetchExists(
            dsl.selectOne().from(T_PROJECT_MEMBERS)
                .where(PM_PROJECT_ID.eq(projectId).and(PM_USER_ID.eq(userId)))
        )

    fun insertProjectHistory(
        projectId: Long,
        action: String,
        title: String,
        userId: Long?,
        payload: Map<String, String>,
        now: Instant
    ) {
        dsl.insertInto(T_PROJECT_HISTORY)
            .set(PH_PROJECT_ID, projectId)
            .set(PH_ACTION, action)
            .set(PH_TITLE, title)
            .set(PH_USER_ID, userId)
            .set(PH_PAYLOAD, JSONB.valueOf(objectMapper.writeValueAsString(payload)))
            .set(PH_CREATED_AT, now.atOffset(ZoneOffset.UTC))
            .execute()
    }

    fun listProjectHistory(projectId: Long, limit: Int): List<ProjectHistoryEntryDto> =
        dsl.select(PH_ID, PH_ACTION, PH_TITLE, PH_USER_ID, USR_FULL_NAME, PH_PAYLOAD, PH_CREATED_AT)
            .from(T_PROJECT_HISTORY)
            .leftJoin(T_USERS).on(USR_ID.eq(PH_USER_ID))
            .where(PH_PROJECT_ID.eq(projectId))
            .orderBy(PH_CREATED_AT.desc(), PH_ID.desc())
            .limit(limit)
            .fetch { r ->
                val rawJson = r.get(PH_PAYLOAD)?.data() ?: "{}"
                @Suppress("UNCHECKED_CAST")
                val map = runCatching { objectMapper.readValue(rawJson, Map::class.java) as Map<String, Any?> }
                    .getOrDefault(emptyMap())
                    .mapValues { it.value?.toString() ?: "" }
                ProjectHistoryEntryDto(
                    id = r.get(PH_ID)!!.toString(),
                    action = r.get(PH_ACTION)!!,
                    title = r.get(PH_TITLE)!!,
                    userId = r.get(PH_USER_ID)?.toString(),
                    userName = r.get(USR_FULL_NAME),
                    payload = map,
                    createdAt = PlanningSupport.formatInstant(r.get(PH_CREATED_AT)?.toInstant()) ?: ""
                )
            }

    // --- Project Stages ---

    fun listStages(projectId: Long, status: ProjectStageStatus?): List<ProjectStageRow> {
        val cond = if (status != null) STG_PROJECT_ID.eq(projectId).and(STG_STATUS.eq(status.name)) else STG_PROJECT_ID.eq(projectId)
        return dsl.selectFrom(T_STAGES)
            .where(cond)
            .orderBy(STG_SEQUENCE.asc(), STG_ID.asc())
            .fetch(::mapStage)
    }

    fun findStageById(id: Long): ProjectStageRow? =
        dsl.selectFrom(T_STAGES).where(STG_ID.eq(id)).fetchOne(::mapStage)

    fun nextStageSequence(projectId: Long): Int =
        (dsl.select(DSL.max(STG_SEQUENCE)).from(T_STAGES).where(STG_PROJECT_ID.eq(projectId)).fetchOne(0, Int::class.java) ?: 0) + 1

    fun insertStage(
        projectId: Long,
        name: String,
        description: String?,
        sequence: Int,
        plannedStart: LocalDate?,
        plannedEnd: LocalDate?,
        responsibleId: Long?,
        completionCriteria: String?,
        createdBy: Long,
        now: Instant
    ): ProjectStageRow =
        dsl.insertInto(T_STAGES)
            .set(STG_PROJECT_ID, projectId)
            .set(STG_NAME, name)
            .set(STG_DESCRIPTION, description)
            .set(STG_SEQUENCE, sequence)
            .set(STG_STATUS, ProjectStageStatus.PLANNED.name)
            .set(STG_PLANNED_START, plannedStart)
            .set(STG_PLANNED_END, plannedEnd)
            .set(STG_RESPONSIBLE_ID, responsibleId)
            .set(STG_COMPLETION_CRITERIA, completionCriteria)
            .set(STG_CREATED_AT, now.atOffset(ZoneOffset.UTC))
            .set(STG_CREATED_BY, createdBy)
            .set(STG_VERSION, 0L)
            .returningResult(STG_ID)
            .fetchOne()!!
            .value1()!!
            .let { findStageById(it)!! }

    fun updateStage(
        id: Long,
        expectedVersion: Long,
        name: String?,
        description: String?,
        sequence: Int?,
        plannedStart: LocalDate?,
        plannedEnd: LocalDate?,
        responsibleId: Long?,
        completionCriteria: String?
    ): ProjectStageRow {
        val updated = dsl.update(T_STAGES)
            .set(STG_VERSION, STG_VERSION.plus(1L))
            .apply {
                if (name != null) set(STG_NAME, name)
                if (description != null) set(STG_DESCRIPTION, description)
                if (sequence != null) set(STG_SEQUENCE, sequence)
                if (plannedStart != null) set(STG_PLANNED_START, plannedStart)
                if (plannedEnd != null) set(STG_PLANNED_END, plannedEnd)
                if (responsibleId != null) set(STG_RESPONSIBLE_ID, responsibleId)
                if (completionCriteria != null) set(STG_COMPLETION_CRITERIA, completionCriteria)
            }
            .where(STG_ID.eq(id).and(STG_VERSION.eq(expectedVersion)))
            .execute()
        return if (updated == 0) throw versionConflict("Этап проекта", findStageById(id)?.version) else findStageById(id)!!
    }

    fun transitionStage(
        id: Long,
        expectedVersion: Long,
        newStatus: ProjectStageStatus,
        actualStart: Instant? = null,
        actualEnd: Instant? = null,
        cancelReason: String? = null
    ): ProjectStageRow {
        val updated = dsl.update(T_STAGES)
            .set(STG_STATUS, newStatus.name)
            .apply {
                if (actualStart != null) set(STG_ACTUAL_START, actualStart.atOffset(ZoneOffset.UTC))
                if (actualEnd != null) set(STG_ACTUAL_END, actualEnd.atOffset(ZoneOffset.UTC))
                if (cancelReason != null) set(STG_CANCEL_REASON, cancelReason)
            }
            .set(STG_VERSION, STG_VERSION.plus(1L))
            .where(STG_ID.eq(id).and(STG_VERSION.eq(expectedVersion)))
            .execute()
        return if (updated == 0) throw versionConflict("Этап проекта", findStageById(id)?.version) else findStageById(id)!!
    }

    fun deleteStage(id: Long, expectedVersion: Long) {
        val deleted = dsl.deleteFrom(T_STAGES)
            .where(STG_ID.eq(id).and(STG_VERSION.eq(expectedVersion)))
            .execute()
        if (deleted == 0) {
            throw versionConflict("Этап проекта", findStageById(id)?.version)
        }
    }

    // --- Project Milestones ---

    fun listMilestones(projectId: Long, stageId: Long?, status: ProjectMilestoneStatus?): List<ProjectMilestoneRow> {
        val conds = mutableListOf<Condition>(MS_PROJECT_ID.eq(projectId))
        if (stageId != null) conds.add(MS_STAGE_ID.eq(stageId))
        if (status != null) conds.add(MS_STATUS.eq(status.name))
        return dsl.selectFrom(T_MILESTONES)
            .where(conds)
            .orderBy(MS_PLANNED_AT.asc().nullsLast(), MS_ID.asc())
            .fetch(::mapMilestone)
    }

    fun findMilestoneById(id: Long): ProjectMilestoneRow? =
        dsl.selectFrom(T_MILESTONES).where(MS_ID.eq(id)).fetchOne(::mapMilestone)

    fun insertMilestone(
        projectId: Long,
        stageId: Long?,
        name: String,
        description: String?,
        plannedAt: LocalDate?,
        responsibleId: Long?,
        createdBy: Long,
        now: Instant
    ): ProjectMilestoneRow =
        dsl.insertInto(T_MILESTONES)
            .set(MS_PROJECT_ID, projectId)
            .set(MS_STAGE_ID, stageId)
            .set(MS_NAME, name)
            .set(MS_DESCRIPTION, description)
            .set(MS_PLANNED_AT, plannedAt)
            .set(MS_STATUS, ProjectMilestoneStatus.PLANNED.name)
            .set(MS_RESPONSIBLE_ID, responsibleId)
            .set(MS_CREATED_AT, now.atOffset(ZoneOffset.UTC))
            .set(MS_CREATED_BY, createdBy)
            .set(MS_VERSION, 0L)
            .returningResult(MS_ID)
            .fetchOne()!!
            .value1()!!
            .let { findMilestoneById(it)!! }

    fun updateMilestone(
        id: Long,
        expectedVersion: Long,
        name: String?,
        stageId: Long?,
        description: String?,
        plannedAt: LocalDate?,
        responsibleId: Long?,
        note: String?
    ): ProjectMilestoneRow {
        val updated = dsl.update(T_MILESTONES)
            .set(MS_VERSION, MS_VERSION.plus(1L))
            .apply {
                if (name != null) set(MS_NAME, name)
                if (stageId != null) set(MS_STAGE_ID, stageId)
                if (description != null) set(MS_DESCRIPTION, description)
                if (plannedAt != null) set(MS_PLANNED_AT, plannedAt)
                if (responsibleId != null) set(MS_RESPONSIBLE_ID, responsibleId)
                if (note != null) set(MS_NOTE, note)
            }
            .where(MS_ID.eq(id).and(MS_VERSION.eq(expectedVersion)))
            .execute()
        return if (updated == 0) throw versionConflict("Контрольная точка", findMilestoneById(id)?.version) else findMilestoneById(id)!!
    }

    fun transitionMilestone(
        id: Long,
        expectedVersion: Long,
        newStatus: ProjectMilestoneStatus,
        actualAt: Instant?,
        note: String?
    ): ProjectMilestoneRow {
        val updated = dsl.update(T_MILESTONES)
            .set(MS_STATUS, newStatus.name)
            .apply {
                if (actualAt != null) set(MS_ACTUAL_AT, actualAt.atOffset(ZoneOffset.UTC))
                if (note != null) set(MS_NOTE, note)
            }
            .set(MS_VERSION, MS_VERSION.plus(1L))
            .where(MS_ID.eq(id).and(MS_VERSION.eq(expectedVersion)))
            .execute()
        return if (updated == 0) throw versionConflict("Контрольная точка", findMilestoneById(id)?.version) else findMilestoneById(id)!!
    }

    fun deleteMilestone(id: Long, expectedVersion: Long) {
        val deleted = dsl.deleteFrom(T_MILESTONES)
            .where(MS_ID.eq(id).and(MS_VERSION.eq(expectedVersion)))
            .execute()
        if (deleted == 0) {
            throw versionConflict("Контрольная точка", findMilestoneById(id)?.version)
        }
    }

    // --- Project Risks ---

    fun listRisks(projectId: Long, status: ProjectRiskStatus?): List<ProjectRiskRow> {
        val cond = if (status != null) RSK_PROJECT_ID.eq(projectId).and(RSK_STATUS.eq(status.name)) else RSK_PROJECT_ID.eq(projectId)
        return dsl.selectFrom(T_RISKS)
            .where(cond)
            .orderBy(RSK_ID.desc())
            .fetch(::mapRisk)
    }

    fun findRiskById(id: Long): ProjectRiskRow? =
        dsl.selectFrom(T_RISKS).where(RSK_ID.eq(id)).fetchOne(::mapRisk)

    fun insertRisk(
        projectId: Long,
        title: String,
        description: String?,
        category: ProjectRiskCategory,
        probability: ProjectRiskLevel,
        impact: ProjectRiskLevel,
        criticality: ProjectRiskCriticality,
        responsibleId: Long?,
        responsePlan: String?,
        dueDate: LocalDate?,
        stageId: Long?,
        taskId: Long?,
        createdBy: Long,
        now: Instant
    ): ProjectRiskRow =
        dsl.insertInto(T_RISKS)
            .set(RSK_PROJECT_ID, projectId)
            .set(RSK_TITLE, title)
            .set(RSK_DESCRIPTION, description)
            .set(RSK_CATEGORY, category.name)
            .set(RSK_PROBABILITY, probability.name)
            .set(RSK_IMPACT, impact.name)
            .set(RSK_CRITICALITY, criticality.name)
            .set(RSK_STATUS, ProjectRiskStatus.OPEN.name)
            .set(RSK_RESPONSIBLE_ID, responsibleId)
            .set(RSK_RESPONSE_PLAN, responsePlan)
            .set(RSK_DUE_DATE, dueDate)
            .set(RSK_STAGE_ID, stageId)
            .set(RSK_TASK_ID, taskId)
            .set(RSK_CREATED_AT, now.atOffset(ZoneOffset.UTC))
            .set(RSK_CREATED_BY, createdBy)
            .set(RSK_VERSION, 0L)
            .returningResult(RSK_ID)
            .fetchOne()!!
            .value1()!!
            .let { findRiskById(it)!! }

    fun updateRisk(
        id: Long,
        expectedVersion: Long,
        title: String?,
        description: String?,
        category: ProjectRiskCategory?,
        probability: ProjectRiskLevel?,
        impact: ProjectRiskLevel?,
        criticality: ProjectRiskCriticality?,
        responsibleId: Long?,
        responsePlan: String?,
        dueDate: LocalDate?,
        stageId: Long?,
        taskId: Long?
    ): ProjectRiskRow {
        val updated = dsl.update(T_RISKS)
            .set(RSK_VERSION, RSK_VERSION.plus(1L))
            .apply {
                if (title != null) set(RSK_TITLE, title)
                if (description != null) set(RSK_DESCRIPTION, description)
                if (category != null) set(RSK_CATEGORY, category.name)
                if (probability != null) set(RSK_PROBABILITY, probability.name)
                if (impact != null) set(RSK_IMPACT, impact.name)
                if (criticality != null) set(RSK_CRITICALITY, criticality.name)
                if (responsibleId != null) set(RSK_RESPONSIBLE_ID, responsibleId)
                if (responsePlan != null) set(RSK_RESPONSE_PLAN, responsePlan)
                if (dueDate != null) set(RSK_DUE_DATE, dueDate)
                if (stageId != null) set(RSK_STAGE_ID, stageId)
                if (taskId != null) set(RSK_TASK_ID, taskId)
            }
            .where(RSK_ID.eq(id).and(RSK_VERSION.eq(expectedVersion)))
            .execute()
        return if (updated == 0) throw versionConflict("Риск проекта", findRiskById(id)?.version) else findRiskById(id)!!
    }

    fun transitionRisk(
        id: Long,
        expectedVersion: Long,
        newStatus: ProjectRiskStatus,
        outcome: String? = null,
        closedBy: Long? = null,
        closedAt: Instant? = null
    ): ProjectRiskRow {
        val updated = dsl.update(T_RISKS)
            .set(RSK_STATUS, newStatus.name)
            .apply {
                if (outcome != null) set(RSK_OUTCOME, outcome)
                if (closedBy != null) set(RSK_CLOSED_BY, closedBy)
                if (closedAt != null) set(RSK_CLOSED_AT, closedAt.atOffset(ZoneOffset.UTC))
            }
            .set(RSK_VERSION, RSK_VERSION.plus(1L))
            .where(RSK_ID.eq(id).and(RSK_VERSION.eq(expectedVersion)))
            .execute()
        return if (updated == 0) throw versionConflict("Риск проекта", findRiskById(id)?.version) else findRiskById(id)!!
    }

    fun deleteRisk(id: Long, expectedVersion: Long) {
        val deleted = dsl.deleteFrom(T_RISKS)
            .where(RSK_ID.eq(id).and(RSK_VERSION.eq(expectedVersion)))
            .execute()
        if (deleted == 0) {
            throw versionConflict("Риск проекта", findRiskById(id)?.version)
        }
    }

    // --- Tasks ---

    fun listTasks(
        status: TaskStatus?,
        area: TaskArea?,
        projectId: Long?,
        assigneeId: Long?,
        search: String?,
        overdueBefore: LocalDate?,
        lastId: Long?,
        limit: Int
    ): List<TaskRow> {
        val conds = mutableListOf<Condition>(DSL.noCondition())
        if (status != null) conds.add(TSK_STATUS.eq(status.name))
        if (area != null) conds.add(TSK_AREA.eq(area.name))
        if (projectId != null) conds.add(TSK_PROJECT_ID.eq(projectId))
        if (assigneeId != null) conds.add(TSK_ASSIGNEE_ID.eq(assigneeId))
        if (!search.isNullOrBlank()) {
            val pattern = "%${search.trim().lowercase()}%"
            conds.add(DSL.lower(TSK_TITLE).like(pattern).or(DSL.lower(TSK_NUMBER).like(pattern)))
        }
        if (overdueBefore != null) {
            conds.add(TSK_DUE_DATE.lt(overdueBefore).and(TSK_STATUS.notIn(TaskStatus.CLOSED.name, TaskStatus.CANCELLED.name)))
        }
        if (lastId != null) conds.add(TSK_ID.lt(lastId))

        return dsl.selectFrom(T_TASKS)
            .where(conds)
            .orderBy(TSK_ID.desc())
            .limit(limit + 1)
            .fetch(::mapTask)
    }

    fun listTasksByProject(projectId: Long, status: TaskStatus?): List<TaskRow> {
        val cond = if (status != null) TSK_PROJECT_ID.eq(projectId).and(TSK_STATUS.eq(status.name)) else TSK_PROJECT_ID.eq(projectId)
        return dsl.selectFrom(T_TASKS)
            .where(cond)
            .orderBy(TSK_ID.desc())
            .fetch(::mapTask)
    }

    fun findTaskById(id: Long): TaskRow? =
        dsl.selectFrom(T_TASKS).where(TSK_ID.eq(id)).fetchOne(::mapTask)

    fun insertTask(
        number: String,
        area: TaskArea,
        workType: TaskWorkType,
        initialStatus: TaskStatus,
        title: String,
        description: String?,
        acceptanceCriteria: String?,
        initiatorId: Long,
        assigneeId: Long?,
        reviewerId: Long?,
        projectId: Long?,
        departmentId: Long?,
        dueDate: LocalDate?,
        plannedStartAt: LocalDate?,
        priority: TaskPriority,
        createdBy: Long,
        now: Instant
    ): TaskRow =
        dsl.insertInto(T_TASKS)
            .set(TSK_NUMBER, number)
            .set(TSK_AREA, area.name)
            .set(TSK_STATUS, initialStatus.name)
            .set(TSK_WORK_TYPE, workType.name)
            .set(TSK_TITLE, title)
            .set(TSK_DESCRIPTION, description)
            .set(TSK_ACCEPTANCE_CRITERIA, acceptanceCriteria)
            .set(TSK_INITIATOR_ID, initiatorId)
            .set(TSK_ASSIGNEE_ID, assigneeId)
            .set(TSK_REVIEWER_ID, reviewerId)
            .set(TSK_PROJECT_ID, projectId)
            .set(TSK_DEPT_ID, departmentId)
            .set(TSK_DUE_DATE, dueDate)
            .set(TSK_PLANNED_START_AT, plannedStartAt)
            .set(TSK_PRIORITY, priority.name)
            .set(TSK_CREATED_AT, now.atOffset(ZoneOffset.UTC))
            .set(TSK_CREATED_BY, createdBy)
            .set(TSK_VERSION, 0L)
            .returningResult(TSK_ID)
            .fetchOne()!!
            .value1()!!
            .let { findTaskById(it)!! }

    fun addTaskParticipant(taskId: Long, userId: Long, role: TaskParticipantRole, now: Instant) {
        dsl.insertInto(T_TASK_PARTICIPANTS)
            .set(TP_TASK_ID, taskId)
            .set(TP_USER_ID, userId)
            .set(TP_ROLE, role.name)
            .set(TP_ADDED_AT, now.atOffset(ZoneOffset.UTC))
            .onConflictDoNothing()
            .execute()
    }

    fun listTaskParticipantsByRole(taskId: Long): Map<TaskParticipantRole, List<Long>> {
        val rows = dsl.select(TP_USER_ID, TP_ROLE)
            .from(T_TASK_PARTICIPANTS)
            .where(TP_TASK_ID.eq(taskId))
            .fetch()
        return rows.groupBy(
            { TaskParticipantRole.valueOf(it.get(TP_ROLE)!!) },
            { it.get(TP_USER_ID)!! }
        )
    }

    fun insertTaskStatusHistory(
        taskId: Long,
        fromStatus: TaskStatus?,
        toStatus: TaskStatus,
        changedBy: Long,
        reason: String?,
        now: Instant
    ) {
        dsl.insertInto(T_TASK_STATUS_HISTORY)
            .set(TSH_TASK_ID, taskId)
            .set(TSH_FROM_STATUS, fromStatus?.name)
            .set(TSH_TO_STATUS, toStatus.name)
            .set(TSH_CHANGED_BY, changedBy)
            .set(TSH_REASON, reason)
            .set(TSH_CREATED_AT, now.atOffset(ZoneOffset.UTC))
            .execute()
    }

    fun updateTaskState(
        id: Long,
        expectedVersion: Long,
        newStatus: TaskStatus,
        assigneeId: Long? = null,
        result: String? = null,
        blockedReason: String? = null,
        blockedBy: Long? = null,
        blockedAt: Instant? = null,
        unblockResponsibleId: Long? = null,
        clearBlock: Boolean = false,
        closedAt: Instant? = null
    ): TaskRow {
        val updated = dsl.update(T_TASKS)
            .set(TSK_STATUS, newStatus.name)
            .apply {
                if (assigneeId != null) set(TSK_ASSIGNEE_ID, assigneeId)
                if (result != null) set(TSK_RESULT, result)
                if (clearBlock) {
                    setNull(TSK_BLOCKED_REASON)
                    setNull(TSK_BLOCKED_BY)
                    setNull(TSK_BLOCKED_AT)
                    setNull(TSK_UNBLOCK_RESP_ID)
                } else {
                    if (blockedReason != null) set(TSK_BLOCKED_REASON, blockedReason)
                    if (blockedBy != null) set(TSK_BLOCKED_BY, blockedBy)
                    if (blockedAt != null) set(TSK_BLOCKED_AT, blockedAt.atOffset(ZoneOffset.UTC))
                    if (unblockResponsibleId != null) set(TSK_UNBLOCK_RESP_ID, unblockResponsibleId)
                }
                if (closedAt != null) set(TSK_CLOSED_AT, closedAt.atOffset(ZoneOffset.UTC))
            }
            .set(TSK_VERSION, TSK_VERSION.plus(1L))
            .where(TSK_ID.eq(id).and(TSK_VERSION.eq(expectedVersion)))
            .execute()
        return if (updated == 0) throw versionConflict("Задача", findTaskById(id)?.version) else findTaskById(id)!!
    }

    fun countProjectTasks(projectId: Long): Pair<Int, Int> {
        val total = dsl.selectCount().from(T_TASKS).where(TSK_PROJECT_ID.eq(projectId)).fetchOne(0, Int::class.java) ?: 0
        val closed = dsl.selectCount().from(T_TASKS)
            .where(TSK_PROJECT_ID.eq(projectId).and(TSK_STATUS.eq(TaskStatus.CLOSED.name)))
            .fetchOne(0, Int::class.java) ?: 0
        return total to closed
    }

    // --- Contract Schedules ---

    fun listContractSchedules(): List<ContractScheduleRow> =
        dsl.select(
            CS_PROJECT_ID, PRJ_NAME, PRJ_CUSTOMER, CS_NUMBER, CS_LEAD_ID, USR_FULL_NAME,
            CS_START_DATE, CS_DUE_DATE, CS_PERCENTAGES, CS_WARNING_DAYS, CS_AUTOMATIC, CS_COMMENT, CS_VERSION
        )
            .from(T_CONTRACT_SCHEDULES)
            .join(T_PROJECTS).on(PRJ_ID.eq(CS_PROJECT_ID))
            .join(T_USERS).on(USR_ID.eq(CS_LEAD_ID))
            .orderBy(CS_PROJECT_ID.desc())
            .fetch(::mapContractSchedule)

    fun findContractSchedule(projectId: Long): ContractScheduleRow? =
        dsl.select(
            CS_PROJECT_ID, PRJ_NAME, PRJ_CUSTOMER, CS_NUMBER, CS_LEAD_ID, USR_FULL_NAME,
            CS_START_DATE, CS_DUE_DATE, CS_PERCENTAGES, CS_WARNING_DAYS, CS_AUTOMATIC, CS_COMMENT, CS_VERSION
        )
            .from(T_CONTRACT_SCHEDULES)
            .join(T_PROJECTS).on(PRJ_ID.eq(CS_PROJECT_ID))
            .join(T_USERS).on(USR_ID.eq(CS_LEAD_ID))
            .where(CS_PROJECT_ID.eq(projectId))
            .fetchOne(::mapContractSchedule)

    fun insertContractSchedule(
        projectId: Long,
        number: String,
        leadId: Long,
        startDate: LocalDate,
        dueDate: LocalDate,
        percentages: List<Int>,
        warningDays: Int,
        automatic: Boolean,
        comment: String,
        actorId: Long,
        now: Instant
    ) {
        dsl.insertInto(T_CONTRACT_SCHEDULES)
            .set(CS_PROJECT_ID, projectId)
            .set(CS_NUMBER, number)
            .set(CS_LEAD_ID, leadId)
            .set(CS_START_DATE, startDate)
            .set(CS_DUE_DATE, dueDate)
            .set(CS_PERCENTAGES, percentages.toTypedArray())
            .set(CS_WARNING_DAYS, warningDays)
            .set(CS_AUTOMATIC, automatic)
            .set(CS_COMMENT, comment)
            .set(CS_UPDATED_AT, now.atOffset(ZoneOffset.UTC))
            .set(CS_UPDATED_BY, actorId)
            .set(CS_VERSION, 0L)
            .execute()
    }

    fun updateContractSchedule(
        projectId: Long,
        expectedVersion: Long,
        number: String,
        leadId: Long,
        startDate: LocalDate,
        dueDate: LocalDate,
        percentages: List<Int>,
        warningDays: Int,
        automatic: Boolean,
        comment: String,
        actorId: Long,
        now: Instant
    ) {
        val count = dsl.update(T_CONTRACT_SCHEDULES)
            .set(CS_NUMBER, number)
            .set(CS_LEAD_ID, leadId)
            .set(CS_START_DATE, startDate)
            .set(CS_DUE_DATE, dueDate)
            .set(CS_PERCENTAGES, percentages.toTypedArray())
            .set(CS_WARNING_DAYS, warningDays)
            .set(CS_AUTOMATIC, automatic)
            .set(CS_COMMENT, comment)
            .set(CS_UPDATED_AT, now.atOffset(ZoneOffset.UTC))
            .set(CS_UPDATED_BY, actorId)
            .set(CS_VERSION, CS_VERSION.plus(1L))
            .where(CS_PROJECT_ID.eq(projectId).and(CS_VERSION.eq(expectedVersion)))
            .execute()
        if (count == 0) {
            throw versionConflict("Договорный график", findContractSchedule(projectId)?.version)
        }
    }

    fun bumpContractScheduleVersion(projectId: Long, expectedVersion: Long, actorId: Long, now: Instant) {
        val count = dsl.update(T_CONTRACT_SCHEDULES)
            .set(CS_VERSION, CS_VERSION.plus(1L))
            .set(CS_UPDATED_AT, now.atOffset(ZoneOffset.UTC))
            .set(CS_UPDATED_BY, actorId)
            .where(CS_PROJECT_ID.eq(projectId).and(CS_VERSION.eq(expectedVersion)))
            .execute()
        if (count == 0) {
            throw versionConflict("Договорный график", findContractSchedule(projectId)?.version)
        }
    }

    fun listContractPoints(projectId: Long): List<ContractPointDto> =
        dsl.select(CP_ID, CP_POSITION, CP_NAME, CP_PLANNED_ON, CP_ACTUAL_ON, USR_FULL_NAME, CP_NOTE, CP_AUTOMATIC)
            .from(T_CONTRACT_POINTS)
            .leftJoin(T_USERS).on(USR_ID.eq(CP_AUTHOR_ID))
            .where(CP_PROJECT_ID.eq(projectId))
            .orderBy(CP_POSITION.asc())
            .fetch { r ->
                ContractPointDto(
                    id = r.get(CP_ID)!!.toString(),
                    position = r.get(CP_POSITION)!!,
                    name = r.get(CP_NAME)!!,
                    planned = r.get(CP_PLANNED_ON)!!.toString(),
                    actual = r.get(CP_ACTUAL_ON)?.toString(),
                    author = r.get(USR_FULL_NAME),
                    note = r.get(CP_NOTE),
                    automatic = r.get(CP_AUTOMATIC) ?: false,
                    files = 0
                )
            }

    fun upsertContractPoint(
        projectId: Long,
        position: Int,
        name: String,
        plannedOn: LocalDate,
        automatic: Boolean,
        now: Instant
    ) {
        dsl.insertInto(T_CONTRACT_POINTS)
            .set(CP_PROJECT_ID, projectId)
            .set(CP_POSITION, position)
            .set(CP_NAME, name)
            .set(CP_PLANNED_ON, plannedOn)
            .set(CP_AUTOMATIC, automatic)
            .set(CP_UPDATED_AT, now.atOffset(ZoneOffset.UTC))
            .onConflict(CP_PROJECT_ID, CP_POSITION)
            .doUpdate()
            .set(CP_NAME, name)
            .set(CP_PLANNED_ON, plannedOn)
            .set(CP_AUTOMATIC, automatic)
            .set(CP_UPDATED_AT, now.atOffset(ZoneOffset.UTC))
            .execute()
    }

    fun reportContractPoint(projectId: Long, position: Int, actualOn: LocalDate, authorId: Long, note: String, now: Instant) {
        dsl.update(T_CONTRACT_POINTS)
            .set(CP_ACTUAL_ON, actualOn)
            .set(CP_AUTHOR_ID, authorId)
            .set(CP_NOTE, note)
            .set(CP_UPDATED_AT, now.atOffset(ZoneOffset.UTC))
            .where(CP_PROJECT_ID.eq(projectId).and(CP_POSITION.eq(position)))
            .execute()
    }

    fun reopenContractPoint(projectId: Long, position: Int, authorId: Long, note: String, now: Instant) {
        dsl.update(T_CONTRACT_POINTS)
            .setNull(CP_ACTUAL_ON)
            .set(CP_AUTHOR_ID, authorId)
            .set(CP_NOTE, note)
            .set(CP_UPDATED_AT, now.atOffset(ZoneOffset.UTC))
            .where(CP_PROJECT_ID.eq(projectId).and(CP_POSITION.eq(position)))
            .execute()
    }

    fun moveContractPoint(projectId: Long, position: Int, newPlannedOn: LocalDate, authorId: Long, note: String, now: Instant) {
        dsl.update(T_CONTRACT_POINTS)
            .set(CP_PLANNED_ON, newPlannedOn)
            .set(CP_AUTHOR_ID, authorId)
            .set(CP_NOTE, note)
            .set(CP_UPDATED_AT, now.atOffset(ZoneOffset.UTC))
            .where(CP_PROJECT_ID.eq(projectId).and(CP_POSITION.eq(position)))
            .execute()
    }

    fun insertContractHistory(
        projectId: Long,
        position: Int?,
        action: String,
        authorId: Long,
        previousOn: LocalDate?,
        targetOn: LocalDate?,
        note: String,
        now: Instant
    ) {
        dsl.insertInto(T_CONTRACT_HISTORY)
            .set(CH_PROJECT_ID, projectId)
            .set(CH_POSITION, position)
            .set(CH_ACTION, action)
            .set(CH_AUTHOR_ID, authorId)
            .set(CH_PREVIOUS_ON, previousOn)
            .set(CH_TARGET_ON, targetOn)
            .set(CH_NOTE, note)
            .set(CH_CREATED_AT, now.atOffset(ZoneOffset.UTC))
            .execute()
    }

    fun listContractHistory(projectId: Long): List<ContractHistoryDto> =
        dsl.select(CH_POSITION, CH_ACTION, USR_FULL_NAME, CH_CREATED_AT, CH_PREVIOUS_ON, CH_TARGET_ON, CH_NOTE)
            .from(T_CONTRACT_HISTORY)
            .join(T_USERS).on(USR_ID.eq(CH_AUTHOR_ID))
            .where(CH_PROJECT_ID.eq(projectId))
            .orderBy(CH_CREATED_AT.desc(), CH_ID.desc())
            .fetch { r ->
                ContractHistoryDto(
                    position = r.get(CH_POSITION),
                    action = r.get(CH_ACTION)!!,
                    author = r.get(USR_FULL_NAME)!!,
                    at = PlanningSupport.formatInstant(r.get(CH_CREATED_AT)?.toInstant()) ?: "",
                    previous = r.get(CH_PREVIOUS_ON)?.toString(),
                    date = r.get(CH_TARGET_ON)?.toString(),
                    note = r.get(CH_NOTE) ?: ""
                )
            }

    // --- Helpers ---

    private fun versionConflict(entityLabel: String, currentVersion: Long?): ConflictException =
        ConflictException(
            message = "$entityLabel изменён другим пользователем",
            code = "VERSION_CONFLICT",
            details = if (currentVersion != null) mapOf("version" to currentVersion.toString()) else emptyMap()
        )

    private fun mapProject(r: Record): ProjectRow = ProjectRow(
        id = r.get(PRJ_ID)!!,
        number = r.get(PRJ_NUMBER)!!,
        name = r.get(PRJ_NAME)!!,
        fullName = r.get(PRJ_FULL_NAME),
        description = r.get(PRJ_DESCRIPTION),
        projectType = r.get(PRJ_TYPE)?.let { ProjectType.valueOf(it) },
        customer = r.get(PRJ_CUSTOMER),
        ownerId = r.get(PRJ_OWNER_ID)!!,
        departmentId = r.get(PRJ_DEPT_ID),
        plannedStart = r.get(PRJ_PLANNED_START.name, LocalDate::class.java),
        plannedEnd = r.get(PRJ_PLANNED_END.name, LocalDate::class.java),
        priority = ProjectPriority.valueOf(r.get(PRJ_PRIORITY)!!),
        status = ProjectStatus.valueOf(r.get(PRJ_STATUS)!!),
        openingReason = r.get(PRJ_OPENING_REASON),
        openedBy = r.get(PRJ_OPENED_BY),
        openedAt = r.get(PRJ_OPENED_AT)?.toInstant(),
        closeReason = r.get(PRJ_CLOSE_REASON),
        closedBy = r.get(PRJ_CLOSED_BY),
        closedAt = r.get(PRJ_CLOSED_AT)?.toInstant(),
        createdAt = r.get(PRJ_CREATED_AT)!!.toInstant(),
        createdBy = r.get(PRJ_CREATED_BY)!!,
        version = r.get(PRJ_VERSION)!!
    )

    private fun mapStage(r: Record): ProjectStageRow = ProjectStageRow(
        id = r.get(STG_ID)!!,
        projectId = r.get(STG_PROJECT_ID)!!,
        name = r.get(STG_NAME)!!,
        description = r.get(STG_DESCRIPTION),
        sequence = r.get(STG_SEQUENCE)!!,
        status = ProjectStageStatus.valueOf(r.get(STG_STATUS)!!),
        plannedStartAt = r.get(STG_PLANNED_START.name, LocalDate::class.java),
        plannedEndAt = r.get(STG_PLANNED_END.name, LocalDate::class.java),
        actualStartAt = r.get(STG_ACTUAL_START)?.toInstant(),
        actualEndAt = r.get(STG_ACTUAL_END)?.toInstant(),
        responsibleId = r.get(STG_RESPONSIBLE_ID),
        completionCriteria = r.get(STG_COMPLETION_CRITERIA),
        cancelReason = r.get(STG_CANCEL_REASON),
        createdAt = r.get(STG_CREATED_AT)!!.toInstant(),
        createdBy = r.get(STG_CREATED_BY)!!,
        version = r.get(STG_VERSION)!!
    )

    private fun mapMilestone(r: Record): ProjectMilestoneRow = ProjectMilestoneRow(
        id = r.get(MS_ID)!!,
        projectId = r.get(MS_PROJECT_ID)!!,
        stageId = r.get(MS_STAGE_ID),
        name = r.get(MS_NAME)!!,
        description = r.get(MS_DESCRIPTION),
        plannedAt = r.get(MS_PLANNED_AT.name, LocalDate::class.java),
        actualAt = r.get(MS_ACTUAL_AT)?.toInstant(),
        status = ProjectMilestoneStatus.valueOf(r.get(MS_STATUS)!!),
        responsibleId = r.get(MS_RESPONSIBLE_ID),
        note = r.get(MS_NOTE),
        createdAt = r.get(MS_CREATED_AT)!!.toInstant(),
        createdBy = r.get(MS_CREATED_BY)!!,
        version = r.get(MS_VERSION)!!
    )

    private fun mapRisk(r: Record): ProjectRiskRow = ProjectRiskRow(
        id = r.get(RSK_ID)!!,
        projectId = r.get(RSK_PROJECT_ID)!!,
        title = r.get(RSK_TITLE)!!,
        description = r.get(RSK_DESCRIPTION),
        category = ProjectRiskCategory.valueOf(r.get(RSK_CATEGORY)!!),
        probability = ProjectRiskLevel.valueOf(r.get(RSK_PROBABILITY)!!),
        impact = ProjectRiskLevel.valueOf(r.get(RSK_IMPACT)!!),
        criticality = ProjectRiskCriticality.valueOf(r.get(RSK_CRITICALITY)!!),
        status = ProjectRiskStatus.valueOf(r.get(RSK_STATUS)!!),
        responsibleId = r.get(RSK_RESPONSIBLE_ID),
        responsePlan = r.get(RSK_RESPONSE_PLAN),
        dueDate = r.get(RSK_DUE_DATE.name, LocalDate::class.java),
        stageId = r.get(RSK_STAGE_ID),
        taskId = r.get(RSK_TASK_ID),
        outcome = r.get(RSK_OUTCOME),
        closedAt = r.get(RSK_CLOSED_AT)?.toInstant(),
        closedBy = r.get(RSK_CLOSED_BY),
        createdAt = r.get(RSK_CREATED_AT)!!.toInstant(),
        createdBy = r.get(RSK_CREATED_BY)!!,
        version = r.get(RSK_VERSION)!!
    )

    private fun mapTask(r: Record): TaskRow = TaskRow(
        id = r.get(TSK_ID)!!,
        number = r.get(TSK_NUMBER)!!,
        area = TaskArea.valueOf(r.get(TSK_AREA)!!),
        status = TaskStatus.valueOf(r.get(TSK_STATUS)!!),
        workType = TaskWorkType.valueOf(r.get(TSK_WORK_TYPE)!!),
        title = r.get(TSK_TITLE)!!,
        description = r.get(TSK_DESCRIPTION),
        acceptanceCriteria = r.get(TSK_ACCEPTANCE_CRITERIA),
        result = r.get(TSK_RESULT),
        initiatorId = r.get(TSK_INITIATOR_ID)!!,
        assigneeId = r.get(TSK_ASSIGNEE_ID),
        reviewerId = r.get(TSK_REVIEWER_ID),
        projectId = r.get(TSK_PROJECT_ID),
        departmentId = r.get(TSK_DEPT_ID),
        dueDate = r.get(TSK_DUE_DATE.name, LocalDate::class.java),
        plannedStartAt = r.get(TSK_PLANNED_START_AT.name, LocalDate::class.java),
        priority = TaskPriority.valueOf(r.get(TSK_PRIORITY)!!),
        blockedReason = r.get(TSK_BLOCKED_REASON),
        blockedBy = r.get(TSK_BLOCKED_BY),
        blockedAt = r.get(TSK_BLOCKED_AT)?.toInstant(),
        unblockResponsibleId = r.get(TSK_UNBLOCK_RESP_ID),
        closedAt = r.get(TSK_CLOSED_AT)?.toInstant(),
        createdAt = r.get(TSK_CREATED_AT)!!.toInstant(),
        createdBy = r.get(TSK_CREATED_BY)!!,
        version = r.get(TSK_VERSION)!!
    )

    private fun mapContractSchedule(r: Record): ContractScheduleRow = ContractScheduleRow(
        projectId = r.get(CS_PROJECT_ID)!!,
        projectName = r.get(PRJ_NAME)!!,
        customer = r.get(PRJ_CUSTOMER),
        number = r.get(CS_NUMBER)!!,
        leadId = r.get(CS_LEAD_ID)!!,
        leadName = r.get(USR_FULL_NAME)!!,
        startDate = r.get(CS_START_DATE.name, LocalDate::class.java)!!,
        dueDate = r.get(CS_DUE_DATE.name, LocalDate::class.java)!!,
        percentages = r.get(CS_PERCENTAGES)?.toList() ?: ContractCalendar.DEFAULT_PERCENTAGES,
        warningDays = r.get(CS_WARNING_DAYS) ?: ContractCalendar.DEFAULT_WARNING_DAYS,
        automatic = r.get(CS_AUTOMATIC) ?: false,
        comment = r.get(CS_COMMENT) ?: "",
        version = r.get(CS_VERSION)!!
    )

    companion object {
        private val T_USERS = DSL.table(DSL.name("iam", "users"))
        private val USR_ID = DSL.field(DSL.name("iam", "users", "id"), Long::class.javaObjectType)
        private val USR_FULL_NAME = DSL.field(DSL.name("iam", "users", "full_name"), String::class.java)

        private val T_COMMAND = DSL.table(DSL.name("platform", "command"))
        private val CMD_ID = DSL.field(DSL.name("id"), UUID::class.java)
        private val CMD_ACTOR_ID = DSL.field(DSL.name("actor_id"), Long::class.javaObjectType)
        private val CMD_OPERATION = DSL.field(DSL.name("operation"), String::class.java)
        private val CMD_CLIENT_KEY = DSL.field(DSL.name("client_key"), String::class.java)
        private val CMD_DIGEST = DSL.field(DSL.name("digest"), String::class.java)
        private val CMD_STATUS = DSL.field(DSL.name("status"), Int::class.javaObjectType)
        private val CMD_RESULT = DSL.field(DSL.name("result"), JSONB::class.java)
        private val CMD_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val T_OUTBOX = DSL.table(DSL.name("platform", "outbox"))
        private val OBX_ID = DSL.field(DSL.name("id"), UUID::class.java)
        private val OBX_COMMAND_ID = DSL.field(DSL.name("command_id"), UUID::class.java)
        private val OBX_ORDINAL = DSL.field(DSL.name("ordinal"), Int::class.javaObjectType)
        private val OBX_TOPIC = DSL.field(DSL.name("topic"), String::class.java)
        private val OBX_AGGREGATE_ID = DSL.field(DSL.name("aggregate_id"), String::class.java)
        private val OBX_PAYLOAD = DSL.field(DSL.name("payload"), JSONB::class.java)
        private val OBX_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)
        private val OBX_ATTEMPTS = DSL.field(DSL.name("attempts"), Int::class.javaObjectType)

        private val T_PROJECTS = DSL.table(DSL.name("planning", "projects"))
        private val PRJ_ID = DSL.field(DSL.name("planning", "projects", "id"), Long::class.javaObjectType)
        private val PRJ_NUMBER = DSL.field(DSL.name("planning", "projects", "number"), String::class.java)
        private val PRJ_NAME = DSL.field(DSL.name("planning", "projects", "name"), String::class.java)
        private val PRJ_FULL_NAME = DSL.field(DSL.name("planning", "projects", "full_name"), String::class.java)
        private val PRJ_DESCRIPTION = DSL.field(DSL.name("planning", "projects", "description"), String::class.java)
        private val PRJ_TYPE = DSL.field(DSL.name("planning", "projects", "project_type"), String::class.java)
        private val PRJ_CUSTOMER = DSL.field(DSL.name("planning", "projects", "customer"), String::class.java)
        private val PRJ_OWNER_ID = DSL.field(DSL.name("planning", "projects", "owner_id"), Long::class.javaObjectType)
        private val PRJ_DEPT_ID = DSL.field(DSL.name("planning", "projects", "department_id"), Long::class.javaObjectType)
        private val PRJ_PLANNED_START = DSL.field(DSL.name("planning", "projects", "planned_start"), LocalDate::class.java)
        private val PRJ_PLANNED_END = DSL.field(DSL.name("planning", "projects", "planned_end"), LocalDate::class.java)
        private val PRJ_PRIORITY = DSL.field(DSL.name("planning", "projects", "priority"), String::class.java)
        private val PRJ_STATUS = DSL.field(DSL.name("planning", "projects", "status"), String::class.java)
        private val PRJ_OPENING_REASON = DSL.field(DSL.name("planning", "projects", "opening_reason"), String::class.java)
        private val PRJ_OPENED_BY = DSL.field(DSL.name("planning", "projects", "opened_by"), Long::class.javaObjectType)
        private val PRJ_OPENED_AT = DSL.field(DSL.name("planning", "projects", "opened_at"), OffsetDateTime::class.java)
        private val PRJ_CLOSE_REASON = DSL.field(DSL.name("planning", "projects", "close_reason"), String::class.java)
        private val PRJ_CLOSED_BY = DSL.field(DSL.name("planning", "projects", "closed_by"), Long::class.javaObjectType)
        private val PRJ_CLOSED_AT = DSL.field(DSL.name("planning", "projects", "closed_at"), OffsetDateTime::class.java)
        private val PRJ_CREATED_AT = DSL.field(DSL.name("planning", "projects", "created_at"), OffsetDateTime::class.java)
        private val PRJ_CREATED_BY = DSL.field(DSL.name("planning", "projects", "created_by"), Long::class.javaObjectType)
        private val PRJ_VERSION = DSL.field(DSL.name("planning", "projects", "version"), Long::class.javaObjectType)

        private val T_PROJECT_MEMBERS = DSL.table(DSL.name("planning", "project_members"))
        private val PM_PROJECT_ID = DSL.field(DSL.name("planning", "project_members", "project_id"), Long::class.javaObjectType)
        private val PM_USER_ID = DSL.field(DSL.name("planning", "project_members", "user_id"), Long::class.javaObjectType)
        private val PM_ADDED_AT = DSL.field(DSL.name("planning", "project_members", "added_at"), OffsetDateTime::class.java)
        private val PM_ADDED_BY = DSL.field(DSL.name("planning", "project_members", "added_by"), Long::class.javaObjectType)

        private val T_PROJECT_HISTORY = DSL.table(DSL.name("planning", "project_history"))
        private val PH_ID = DSL.field(DSL.name("planning", "project_history", "id"), Long::class.javaObjectType)
        private val PH_PROJECT_ID = DSL.field(DSL.name("planning", "project_history", "project_id"), Long::class.javaObjectType)
        private val PH_ACTION = DSL.field(DSL.name("planning", "project_history", "action"), String::class.java)
        private val PH_TITLE = DSL.field(DSL.name("planning", "project_history", "title"), String::class.java)
        private val PH_USER_ID = DSL.field(DSL.name("planning", "project_history", "user_id"), Long::class.javaObjectType)
        private val PH_PAYLOAD = DSL.field(DSL.name("planning", "project_history", "payload"), JSONB::class.java)
        private val PH_CREATED_AT = DSL.field(DSL.name("planning", "project_history", "created_at"), OffsetDateTime::class.java)

        private val T_STAGES = DSL.table(DSL.name("planning", "project_stages"))
        private val STG_ID = DSL.field(DSL.name("planning", "project_stages", "id"), Long::class.javaObjectType)
        private val STG_PROJECT_ID = DSL.field(DSL.name("planning", "project_stages", "project_id"), Long::class.javaObjectType)
        private val STG_NAME = DSL.field(DSL.name("planning", "project_stages", "name"), String::class.java)
        private val STG_DESCRIPTION = DSL.field(DSL.name("planning", "project_stages", "description"), String::class.java)
        private val STG_SEQUENCE = DSL.field(DSL.name("planning", "project_stages", "sequence"), Int::class.javaObjectType)
        private val STG_STATUS = DSL.field(DSL.name("planning", "project_stages", "status"), String::class.java)
        private val STG_PLANNED_START = DSL.field(DSL.name("planning", "project_stages", "planned_start_at"), LocalDate::class.java)
        private val STG_PLANNED_END = DSL.field(DSL.name("planning", "project_stages", "planned_end_at"), LocalDate::class.java)
        private val STG_ACTUAL_START = DSL.field(DSL.name("planning", "project_stages", "actual_start_at"), OffsetDateTime::class.java)
        private val STG_ACTUAL_END = DSL.field(DSL.name("planning", "project_stages", "actual_end_at"), OffsetDateTime::class.java)
        private val STG_RESPONSIBLE_ID = DSL.field(DSL.name("planning", "project_stages", "responsible_id"), Long::class.javaObjectType)
        private val STG_COMPLETION_CRITERIA = DSL.field(DSL.name("planning", "project_stages", "completion_criteria"), String::class.java)
        private val STG_CANCEL_REASON = DSL.field(DSL.name("planning", "project_stages", "cancel_reason"), String::class.java)
        private val STG_CREATED_AT = DSL.field(DSL.name("planning", "project_stages", "created_at"), OffsetDateTime::class.java)
        private val STG_CREATED_BY = DSL.field(DSL.name("planning", "project_stages", "created_by"), Long::class.javaObjectType)
        private val STG_VERSION = DSL.field(DSL.name("planning", "project_stages", "version"), Long::class.javaObjectType)

        private val T_MILESTONES = DSL.table(DSL.name("planning", "project_milestones"))
        private val MS_ID = DSL.field(DSL.name("planning", "project_milestones", "id"), Long::class.javaObjectType)
        private val MS_PROJECT_ID = DSL.field(DSL.name("planning", "project_milestones", "project_id"), Long::class.javaObjectType)
        private val MS_STAGE_ID = DSL.field(DSL.name("planning", "project_milestones", "stage_id"), Long::class.javaObjectType)
        private val MS_NAME = DSL.field(DSL.name("planning", "project_milestones", "name"), String::class.java)
        private val MS_DESCRIPTION = DSL.field(DSL.name("planning", "project_milestones", "description"), String::class.java)
        private val MS_PLANNED_AT = DSL.field(DSL.name("planning", "project_milestones", "planned_at"), LocalDate::class.java)
        private val MS_ACTUAL_AT = DSL.field(DSL.name("planning", "project_milestones", "actual_at"), OffsetDateTime::class.java)
        private val MS_STATUS = DSL.field(DSL.name("planning", "project_milestones", "status"), String::class.java)
        private val MS_RESPONSIBLE_ID = DSL.field(DSL.name("planning", "project_milestones", "responsible_id"), Long::class.javaObjectType)
        private val MS_NOTE = DSL.field(DSL.name("planning", "project_milestones", "note"), String::class.java)
        private val MS_CREATED_AT = DSL.field(DSL.name("planning", "project_milestones", "created_at"), OffsetDateTime::class.java)
        private val MS_CREATED_BY = DSL.field(DSL.name("planning", "project_milestones", "created_by"), Long::class.javaObjectType)
        private val MS_VERSION = DSL.field(DSL.name("planning", "project_milestones", "version"), Long::class.javaObjectType)

        private val T_RISKS = DSL.table(DSL.name("planning", "project_risks"))
        private val RSK_ID = DSL.field(DSL.name("planning", "project_risks", "id"), Long::class.javaObjectType)
        private val RSK_PROJECT_ID = DSL.field(DSL.name("planning", "project_risks", "project_id"), Long::class.javaObjectType)
        private val RSK_TITLE = DSL.field(DSL.name("planning", "project_risks", "title"), String::class.java)
        private val RSK_DESCRIPTION = DSL.field(DSL.name("planning", "project_risks", "description"), String::class.java)
        private val RSK_CATEGORY = DSL.field(DSL.name("planning", "project_risks", "category"), String::class.java)
        private val RSK_PROBABILITY = DSL.field(DSL.name("planning", "project_risks", "probability"), String::class.java)
        private val RSK_IMPACT = DSL.field(DSL.name("planning", "project_risks", "impact"), String::class.java)
        private val RSK_CRITICALITY = DSL.field(DSL.name("planning", "project_risks", "criticality"), String::class.java)
        private val RSK_STATUS = DSL.field(DSL.name("planning", "project_risks", "status"), String::class.java)
        private val RSK_RESPONSIBLE_ID = DSL.field(DSL.name("planning", "project_risks", "responsible_id"), Long::class.javaObjectType)
        private val RSK_RESPONSE_PLAN = DSL.field(DSL.name("planning", "project_risks", "response_plan"), String::class.java)
        private val RSK_DUE_DATE = DSL.field(DSL.name("planning", "project_risks", "due_date"), LocalDate::class.java)
        private val RSK_STAGE_ID = DSL.field(DSL.name("planning", "project_risks", "stage_id"), Long::class.javaObjectType)
        private val RSK_TASK_ID = DSL.field(DSL.name("planning", "project_risks", "task_id"), Long::class.javaObjectType)
        private val RSK_OUTCOME = DSL.field(DSL.name("planning", "project_risks", "outcome"), String::class.java)
        private val RSK_CLOSED_AT = DSL.field(DSL.name("planning", "project_risks", "closed_at"), OffsetDateTime::class.java)
        private val RSK_CLOSED_BY = DSL.field(DSL.name("planning", "project_risks", "closed_by"), Long::class.javaObjectType)
        private val RSK_CREATED_AT = DSL.field(DSL.name("planning", "project_risks", "created_at"), OffsetDateTime::class.java)
        private val RSK_CREATED_BY = DSL.field(DSL.name("planning", "project_risks", "created_by"), Long::class.javaObjectType)
        private val RSK_VERSION = DSL.field(DSL.name("planning", "project_risks", "version"), Long::class.javaObjectType)

        private val T_TASKS = DSL.table(DSL.name("planning", "tasks"))
        private val TSK_ID = DSL.field(DSL.name("planning", "tasks", "id"), Long::class.javaObjectType)
        private val TSK_NUMBER = DSL.field(DSL.name("planning", "tasks", "number"), String::class.java)
        private val TSK_AREA = DSL.field(DSL.name("planning", "tasks", "area"), String::class.java)
        private val TSK_STATUS = DSL.field(DSL.name("planning", "tasks", "status"), String::class.java)
        private val TSK_WORK_TYPE = DSL.field(DSL.name("planning", "tasks", "work_type"), String::class.java)
        private val TSK_TITLE = DSL.field(DSL.name("planning", "tasks", "title"), String::class.java)
        private val TSK_DESCRIPTION = DSL.field(DSL.name("planning", "tasks", "description"), String::class.java)
        private val TSK_ACCEPTANCE_CRITERIA = DSL.field(DSL.name("planning", "tasks", "acceptance_criteria"), String::class.java)
        private val TSK_RESULT = DSL.field(DSL.name("planning", "tasks", "result"), String::class.java)
        private val TSK_INITIATOR_ID = DSL.field(DSL.name("planning", "tasks", "initiator_id"), Long::class.javaObjectType)
        private val TSK_ASSIGNEE_ID = DSL.field(DSL.name("planning", "tasks", "assignee_id"), Long::class.javaObjectType)
        private val TSK_REVIEWER_ID = DSL.field(DSL.name("planning", "tasks", "reviewer_id"), Long::class.javaObjectType)
        private val TSK_PROJECT_ID = DSL.field(DSL.name("planning", "tasks", "project_id"), Long::class.javaObjectType)
        private val TSK_DEPT_ID = DSL.field(DSL.name("planning", "tasks", "department_id"), Long::class.javaObjectType)
        private val TSK_DUE_DATE = DSL.field(DSL.name("planning", "tasks", "due_date"), LocalDate::class.java)
        private val TSK_PLANNED_START_AT = DSL.field(DSL.name("planning", "tasks", "planned_start_at"), LocalDate::class.java)
        private val TSK_PRIORITY = DSL.field(DSL.name("planning", "tasks", "priority"), String::class.java)
        private val TSK_BLOCKED_REASON = DSL.field(DSL.name("planning", "tasks", "blocked_reason"), String::class.java)
        private val TSK_BLOCKED_BY = DSL.field(DSL.name("planning", "tasks", "blocked_by"), Long::class.javaObjectType)
        private val TSK_BLOCKED_AT = DSL.field(DSL.name("planning", "tasks", "blocked_at"), OffsetDateTime::class.java)
        private val TSK_UNBLOCK_RESP_ID = DSL.field(DSL.name("planning", "tasks", "unblock_responsible_id"), Long::class.javaObjectType)
        private val TSK_CLOSED_AT = DSL.field(DSL.name("planning", "tasks", "closed_at"), OffsetDateTime::class.java)
        private val TSK_CREATED_AT = DSL.field(DSL.name("planning", "tasks", "created_at"), OffsetDateTime::class.java)
        private val TSK_CREATED_BY = DSL.field(DSL.name("planning", "tasks", "created_by"), Long::class.javaObjectType)
        private val TSK_VERSION = DSL.field(DSL.name("planning", "tasks", "version"), Long::class.javaObjectType)

        private val T_TASK_PARTICIPANTS = DSL.table(DSL.name("planning", "task_participants"))
        private val TP_TASK_ID = DSL.field(DSL.name("planning", "task_participants", "task_id"), Long::class.javaObjectType)
        private val TP_USER_ID = DSL.field(DSL.name("planning", "task_participants", "user_id"), Long::class.javaObjectType)
        private val TP_ROLE = DSL.field(DSL.name("planning", "task_participants", "role"), String::class.java)
        private val TP_ADDED_AT = DSL.field(DSL.name("planning", "task_participants", "added_at"), OffsetDateTime::class.java)

        private val T_TASK_STATUS_HISTORY = DSL.table(DSL.name("planning", "task_status_history"))
        private val TSH_TASK_ID = DSL.field(DSL.name("planning", "task_status_history", "task_id"), Long::class.javaObjectType)
        private val TSH_FROM_STATUS = DSL.field(DSL.name("planning", "task_status_history", "from_status"), String::class.java)
        private val TSH_TO_STATUS = DSL.field(DSL.name("planning", "task_status_history", "to_status"), String::class.java)
        private val TSH_CHANGED_BY = DSL.field(DSL.name("planning", "task_status_history", "changed_by"), Long::class.javaObjectType)
        private val TSH_REASON = DSL.field(DSL.name("planning", "task_status_history", "reason"), String::class.java)
        private val TSH_CREATED_AT = DSL.field(DSL.name("planning", "task_status_history", "created_at"), OffsetDateTime::class.java)

        private val T_CONTRACT_SCHEDULES = DSL.table(DSL.name("planning", "contract_schedules"))
        private val CS_PROJECT_ID = DSL.field(DSL.name("planning", "contract_schedules", "project_id"), Long::class.javaObjectType)
        private val CS_NUMBER = DSL.field(DSL.name("planning", "contract_schedules", "number"), String::class.java)
        private val CS_LEAD_ID = DSL.field(DSL.name("planning", "contract_schedules", "lead_id"), Long::class.javaObjectType)
        private val CS_START_DATE = DSL.field(DSL.name("planning", "contract_schedules", "start_date"), LocalDate::class.java)
        private val CS_DUE_DATE = DSL.field(DSL.name("planning", "contract_schedules", "due_date"), LocalDate::class.java)
        private val CS_PERCENTAGES = DSL.field(DSL.name("planning", "contract_schedules", "percentages"), Array<Int>::class.java)
        private val CS_WARNING_DAYS = DSL.field(DSL.name("planning", "contract_schedules", "warning_days"), Int::class.javaObjectType)
        private val CS_AUTOMATIC = DSL.field(DSL.name("planning", "contract_schedules", "automatic"), Boolean::class.javaObjectType)
        private val CS_COMMENT = DSL.field(DSL.name("planning", "contract_schedules", "comment"), String::class.java)
        private val CS_UPDATED_AT = DSL.field(DSL.name("planning", "contract_schedules", "updated_at"), OffsetDateTime::class.java)
        private val CS_UPDATED_BY = DSL.field(DSL.name("planning", "contract_schedules", "updated_by"), Long::class.javaObjectType)
        private val CS_VERSION = DSL.field(DSL.name("planning", "contract_schedules", "version"), Long::class.javaObjectType)

        private val T_CONTRACT_POINTS = DSL.table(DSL.name("planning", "contract_points"))
        private val CP_ID = DSL.field(DSL.name("planning", "contract_points", "id"), Long::class.javaObjectType)
        private val CP_PROJECT_ID = DSL.field(DSL.name("planning", "contract_points", "project_id"), Long::class.javaObjectType)
        private val CP_POSITION = DSL.field(DSL.name("planning", "contract_points", "position"), Int::class.javaObjectType)
        private val CP_NAME = DSL.field(DSL.name("planning", "contract_points", "name"), String::class.java)
        private val CP_PLANNED_ON = DSL.field(DSL.name("planning", "contract_points", "planned_on"), LocalDate::class.java)
        private val CP_ACTUAL_ON = DSL.field(DSL.name("planning", "contract_points", "actual_on"), LocalDate::class.java)
        private val CP_AUTHOR_ID = DSL.field(DSL.name("planning", "contract_points", "author_id"), Long::class.javaObjectType)
        private val CP_NOTE = DSL.field(DSL.name("planning", "contract_points", "note"), String::class.java)
        private val CP_AUTOMATIC = DSL.field(DSL.name("planning", "contract_points", "automatic"), Boolean::class.javaObjectType)
        private val CP_UPDATED_AT = DSL.field(DSL.name("planning", "contract_points", "updated_at"), OffsetDateTime::class.java)

        private val T_CONTRACT_HISTORY = DSL.table(DSL.name("planning", "contract_history"))
        private val CH_ID = DSL.field(DSL.name("planning", "contract_history", "id"), Long::class.javaObjectType)
        private val CH_PROJECT_ID = DSL.field(DSL.name("planning", "contract_history", "project_id"), Long::class.javaObjectType)
        private val CH_POSITION = DSL.field(DSL.name("planning", "contract_history", "position"), Int::class.javaObjectType)
        private val CH_ACTION = DSL.field(DSL.name("planning", "contract_history", "action"), String::class.java)
        private val CH_AUTHOR_ID = DSL.field(DSL.name("planning", "contract_history", "author_id"), Long::class.javaObjectType)
        private val CH_PREVIOUS_ON = DSL.field(DSL.name("planning", "contract_history", "previous_on"), LocalDate::class.java)
        private val CH_TARGET_ON = DSL.field(DSL.name("planning", "contract_history", "target_on"), LocalDate::class.java)
        private val CH_NOTE = DSL.field(DSL.name("planning", "contract_history", "note"), String::class.java)
        private val CH_CREATED_AT = DSL.field(DSL.name("planning", "contract_history", "created_at"), OffsetDateTime::class.java)
    }
}
