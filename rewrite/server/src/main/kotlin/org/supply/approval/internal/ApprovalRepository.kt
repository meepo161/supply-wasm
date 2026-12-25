package org.supply.approval.internal

import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.stereotype.Repository
import java.time.OffsetDateTime

@Repository
class ApprovalRepository(
    private val dsl: DSLContext
) {

    data class TemplateRow(
        val id: Long,
        val code: String,
        val name: String,
        val targetType: String,
        val active: Boolean,
        val createdAt: OffsetDateTime,
        val createdBy: Long,
        val version: Long
    )

    data class TemplateStageRow(
        val id: Long,
        val templateId: Long,
        val stageNo: Int,
        val name: String,
        val decisionPolicy: String
    )

    data class AssigneeRow(
        val id: Long,
        val stageId: Long,
        val assigneeType: String,
        val userId: Long?,
        val userFullName: String?,
        val roleId: Long?,
        val roleName: String?
    )

    data class RouteRow(
        val id: Long,
        val templateId: Long,
        val targetType: String,
        val targetId: Long,
        val targetVersion: Long,
        val status: String,
        val currentStageNo: Int,
        val idempotencyKey: String?,
        val idempotencyRequestHash: String?,
        val startedBy: Long,
        val startedAt: OffsetDateTime,
        val completedAt: OffsetDateTime?,
        val version: Long
    )

    data class RouteStageRow(
        val id: Long,
        val routeId: Long,
        val stageNo: Int,
        val name: String,
        val decisionPolicy: String,
        val status: String,
        val startedAt: OffsetDateTime?,
        val completedAt: OffsetDateTime?
    )

    data class DecisionRow(
        val id: Long,
        val routeId: Long,
        val routeStageId: Long,
        val assigneeId: Long?,
        val decidedBy: Long,
        val decidedByFullName: String?,
        val decision: String,
        val comment: String?,
        val createdAt: OffsetDateTime
    )

    data class DelegationRow(
        val id: Long,
        val delegatorId: Long,
        val delegatorName: String,
        val delegateId: Long,
        val delegateName: String,
        val startsAt: OffsetDateTime,
        val endsAt: OffsetDateTime,
        val reason: String?,
        val active: Boolean,
        val revokedAt: OffsetDateTime?
    )

    data class UserSummary(
        val id: Long,
        val active: Boolean,
        val fullName: String
    )

    // --- Users / Roles ---

    fun findUser(userId: Long): UserSummary? =
        dsl.select(U_ID, U_ACTIVE, U_FULL_NAME)
            .from(USERS)
            .where(U_ID.eq(userId))
            .fetchOne { r ->
                UserSummary(
                    id = r.get(U_ID)!!,
                    active = r.get(U_ACTIVE) ?: false,
                    fullName = r.get(U_FULL_NAME) ?: ""
                )
            }

    fun roleExists(roleId: Long): Boolean =
        dsl.fetchExists(
            dsl.selectOne().from(ROLES).where(R_ID.eq(roleId))
        )

    fun userHasRole(userId: Long, roleId: Long): Boolean =
        dsl.fetchExists(
            dsl.selectOne()
                .from(USER_ROLES)
                .where(UR_USER_ID.eq(userId).and(UR_ROLE_ID.eq(roleId)))
        )

    // --- Templates ---

    fun insertTemplate(
        code: String,
        name: String,
        targetType: String,
        createdBy: Long,
        now: OffsetDateTime
    ): Long =
        dsl.insertInto(TEMPLATES)
            .set(T_CODE, code)
            .set(T_NAME, name)
            .set(T_TARGET_TYPE, targetType)
            .set(T_ACTIVE, true)
            .set(T_CREATED_AT, now)
            .set(T_CREATED_BY, createdBy)
            .set(T_VERSION, 0L)
            .returningResult(T_ID)
            .fetchOne()!!
            .get(T_ID)!!

    fun insertTemplateStage(
        templateId: Long,
        stageNo: Int,
        name: String,
        decisionPolicy: String
    ): Long =
        dsl.insertInto(TEMPLATE_STAGES)
            .set(TS_TEMPLATE_ID, templateId)
            .set(TS_STAGE_NO, stageNo)
            .set(TS_NAME, name)
            .set(TS_DECISION_POLICY, decisionPolicy)
            .returningResult(TS_ID)
            .fetchOne()!!
            .get(TS_ID)!!

    fun insertTemplateAssignee(
        stageId: Long,
        assigneeType: String,
        userId: Long?,
        roleId: Long?
    ): Long =
        dsl.insertInto(TEMPLATE_ASSIGNEES)
            .set(TA_STAGE_ID, stageId)
            .set(TA_TYPE, assigneeType)
            .set(TA_USER_ID, userId)
            .set(TA_ROLE_ID, roleId)
            .returningResult(TA_ID)
            .fetchOne()!!
            .get(TA_ID)!!

    fun findTemplateById(id: Long): TemplateRow? =
        dsl.select(T_ID, T_CODE, T_NAME, T_TARGET_TYPE, T_ACTIVE, T_CREATED_AT, T_CREATED_BY, T_VERSION)
            .from(TEMPLATES)
            .where(T_ID.eq(id))
            .fetchOne { r ->
                TemplateRow(
                    id = r.get(T_ID)!!,
                    code = r.get(T_CODE)!!,
                    name = r.get(T_NAME)!!,
                    targetType = r.get(T_TARGET_TYPE)!!,
                    active = r.get(T_ACTIVE) ?: false,
                    createdAt = r.get(T_CREATED_AT)!!,
                    createdBy = r.get(T_CREATED_BY)!!,
                    version = r.get(T_VERSION) ?: 0L
                )
            }

    fun listTemplates(targetType: String?): List<TemplateRow> {
        val cond = if (targetType != null) T_TARGET_TYPE.eq(targetType) else DSL.trueCondition()
        return dsl.select(T_ID, T_CODE, T_NAME, T_TARGET_TYPE, T_ACTIVE, T_CREATED_AT, T_CREATED_BY, T_VERSION)
            .from(TEMPLATES)
            .where(cond)
            .orderBy(T_ID.desc())
            .fetch { r ->
                TemplateRow(
                    id = r.get(T_ID)!!,
                    code = r.get(T_CODE)!!,
                    name = r.get(T_NAME)!!,
                    targetType = r.get(T_TARGET_TYPE)!!,
                    active = r.get(T_ACTIVE) ?: false,
                    createdAt = r.get(T_CREATED_AT)!!,
                    createdBy = r.get(T_CREATED_BY)!!,
                    version = r.get(T_VERSION) ?: 0L
                )
            }
    }

    fun listTemplateStages(templateId: Long): List<TemplateStageRow> =
        dsl.select(TS_ID, TS_TEMPLATE_ID, TS_STAGE_NO, TS_NAME, TS_DECISION_POLICY)
            .from(TEMPLATE_STAGES)
            .where(TS_TEMPLATE_ID.eq(templateId))
            .orderBy(TS_STAGE_NO.asc())
            .fetch { r ->
                TemplateStageRow(
                    id = r.get(TS_ID)!!,
                    templateId = r.get(TS_TEMPLATE_ID)!!,
                    stageNo = r.get(TS_STAGE_NO)!!,
                    name = r.get(TS_NAME)!!,
                    decisionPolicy = r.get(TS_DECISION_POLICY)!!
                )
            }

    fun listTemplateAssignees(templateId: Long): List<AssigneeRow> =
        dsl.select(
            TA_ID, TA_STAGE_ID, TA_TYPE, TA_USER_ID, U_FULL_NAME, TA_ROLE_ID, R_NAME
        )
            .from(TEMPLATE_ASSIGNEES)
            .join(TEMPLATE_STAGES).on(TS_ID.eq(TA_STAGE_ID))
            .leftJoin(USERS).on(U_ID.eq(TA_USER_ID))
            .leftJoin(ROLES).on(R_ID.eq(TA_ROLE_ID))
            .where(TS_TEMPLATE_ID.eq(templateId))
            .orderBy(TA_ID.asc())
            .fetch { r ->
                AssigneeRow(
                    id = r.get(TA_ID)!!,
                    stageId = r.get(TA_STAGE_ID)!!,
                    assigneeType = r.get(TA_TYPE)!!,
                    userId = r.get(TA_USER_ID),
                    userFullName = r.get(U_FULL_NAME),
                    roleId = r.get(TA_ROLE_ID),
                    roleName = r.get(R_NAME)
                )
            }

    // --- Routes ---

    fun findRouteByIdempotencyKey(key: String, startedBy: Long): RouteRow? =
        dsl.select(
            RT_ID, RT_TEMPLATE_ID, RT_TARGET_TYPE, RT_TARGET_ID, RT_TARGET_VERSION,
            RT_STATUS, RT_CURRENT_STAGE_NO, RT_IDEMPOTENCY_KEY, RT_IDEMPOTENCY_HASH,
            RT_STARTED_BY, RT_STARTED_AT, RT_COMPLETED_AT, RT_VERSION
        )
            .from(ROUTES)
            .where(RT_STARTED_BY.eq(startedBy).and(RT_IDEMPOTENCY_KEY.eq(key)))
            .fetchOne { mapRouteRow(it) }

    fun hasActiveRoute(targetType: String, targetId: Long): Boolean =
        dsl.fetchExists(
            dsl.selectOne()
                .from(ROUTES)
                .where(
                    RT_TARGET_TYPE.eq(targetType)
                        .and(RT_TARGET_ID.eq(targetId))
                        .and(RT_STATUS.eq("ACTIVE"))
                )
        )

    fun insertRoute(
        templateId: Long,
        targetType: String,
        targetId: Long,
        targetVersion: Long,
        currentStageNo: Int,
        idempotencyKey: String?,
        idempotencyRequestHash: String?,
        startedBy: Long,
        now: OffsetDateTime
    ): Long =
        dsl.insertInto(ROUTES)
            .set(RT_TEMPLATE_ID, templateId)
            .set(RT_TARGET_TYPE, targetType)
            .set(RT_TARGET_ID, targetId)
            .set(RT_TARGET_VERSION, targetVersion)
            .set(RT_STATUS, "ACTIVE")
            .set(RT_CURRENT_STAGE_NO, currentStageNo)
            .set(RT_IDEMPOTENCY_KEY, idempotencyKey)
            .set(RT_IDEMPOTENCY_HASH, idempotencyRequestHash)
            .set(RT_STARTED_BY, startedBy)
            .set(RT_STARTED_AT, now)
            .set(RT_CREATED_AT, now)
            .set(RT_CREATED_BY, startedBy)
            .set(RT_VERSION, 0L)
            .returningResult(RT_ID)
            .fetchOne()!!
            .get(RT_ID)!!

    fun insertRouteStage(
        routeId: Long,
        stageNo: Int,
        name: String,
        decisionPolicy: String,
        status: String,
        now: OffsetDateTime
    ): Long =
        dsl.insertInto(ROUTE_STAGES)
            .set(RS_ROUTE_ID, routeId)
            .set(RS_STAGE_NO, stageNo)
            .set(RS_NAME, name)
            .set(RS_DECISION_POLICY, decisionPolicy)
            .set(RS_STATUS, status)
            .set(RS_STARTED_AT, if (status == "ACTIVE") now else null)
            .returningResult(RS_ID)
            .fetchOne()!!
            .get(RS_ID)!!

    fun insertRouteAssignee(
        routeStageId: Long,
        assigneeType: String,
        userId: Long?,
        roleId: Long?,
        createdBy: Long,
        now: OffsetDateTime
    ): Long =
        dsl.insertInto(ROUTE_ASSIGNEES)
            .set(RA_STAGE_ID, routeStageId)
            .set(RA_TYPE, assigneeType)
            .set(RA_USER_ID, userId)
            .set(RA_ROLE_ID, roleId)
            .set(RA_CREATED_AT, now)
            .set(RA_CREATED_BY, createdBy)
            .returningResult(RA_ID)
            .fetchOne()!!
            .get(RA_ID)!!

    fun findRouteById(id: Long): RouteRow? =
        dsl.select(
            RT_ID, RT_TEMPLATE_ID, RT_TARGET_TYPE, RT_TARGET_ID, RT_TARGET_VERSION,
            RT_STATUS, RT_CURRENT_STAGE_NO, RT_IDEMPOTENCY_KEY, RT_IDEMPOTENCY_HASH,
            RT_STARTED_BY, RT_STARTED_AT, RT_COMPLETED_AT, RT_VERSION
        )
            .from(ROUTES)
            .where(RT_ID.eq(id))
            .fetchOne { mapRouteRow(it) }

    fun lockRouteById(id: Long): RouteRow? =
        dsl.select(
            RT_ID, RT_TEMPLATE_ID, RT_TARGET_TYPE, RT_TARGET_ID, RT_TARGET_VERSION,
            RT_STATUS, RT_CURRENT_STAGE_NO, RT_IDEMPOTENCY_KEY, RT_IDEMPOTENCY_HASH,
            RT_STARTED_BY, RT_STARTED_AT, RT_COMPLETED_AT, RT_VERSION
        )
            .from(ROUTES)
            .where(RT_ID.eq(id))
            .forUpdate()
            .fetchOne { mapRouteRow(it) }

    fun listRoutesByTarget(targetType: String, targetId: Long): List<RouteRow> =
        dsl.select(
            RT_ID, RT_TEMPLATE_ID, RT_TARGET_TYPE, RT_TARGET_ID, RT_TARGET_VERSION,
            RT_STATUS, RT_CURRENT_STAGE_NO, RT_IDEMPOTENCY_KEY, RT_IDEMPOTENCY_HASH,
            RT_STARTED_BY, RT_STARTED_AT, RT_COMPLETED_AT, RT_VERSION
        )
            .from(ROUTES)
            .where(RT_TARGET_TYPE.eq(targetType).and(RT_TARGET_ID.eq(targetId)))
            .orderBy(RT_ID.desc())
            .fetch { mapRouteRow(it) }

    /**
     * Личная очередь согласования: активные маршруты, на текущем активном этапе которых
     * пользователь назначен напрямую (USER), через роль (ROLE) или через активное
     * делегирование (delegator -> delegate), и ещё не голосовал на этом этапе.
     */
    fun listMyQueueRoutes(userId: Long, now: OffsetDateTime): List<RouteRow> {
        val activeDelegators = findActiveDelegatorIds(userId, now)
        val userMatch = if (activeDelegators.isEmpty()) {
            RA_TYPE.eq("USER").and(RA_USER_ID.eq(userId))
        } else {
            RA_TYPE.eq("USER").and(RA_USER_ID.`in`(activeDelegators + userId))
        }
        val roleMatch = RA_TYPE.eq("ROLE").and(
            DSL.exists(
                dsl.selectOne()
                    .from(USER_ROLES)
                    .where(UR_USER_ID.eq(userId).and(UR_ROLE_ID.eq(RA_ROLE_ID)))
            )
        )
        val notAlreadyDecided = DSL.notExists(
            dsl.selectOne()
                .from(DECISIONS)
                .where(D_STAGE_ID.eq(RS_ID).and(D_DECIDED_BY.eq(userId)))
        )

        val routeIds = dsl.selectDistinct(RT_ID)
            .from(ROUTES)
            .join(ROUTE_STAGES).on(RS_ROUTE_ID.eq(RT_ID).and(RS_STAGE_NO.eq(RT_CURRENT_STAGE_NO)))
            .join(ROUTE_ASSIGNEES).on(RA_STAGE_ID.eq(RS_ID))
            .where(
                RT_STATUS.eq("ACTIVE")
                    .and(RS_STATUS.eq("ACTIVE"))
                    .and(userMatch.or(roleMatch))
                    .and(notAlreadyDecided)
            )
            .orderBy(RT_ID.desc())
            .fetch(RT_ID)

        if (routeIds.isEmpty()) return emptyList()
        return dsl.select(
            RT_ID, RT_TEMPLATE_ID, RT_TARGET_TYPE, RT_TARGET_ID, RT_TARGET_VERSION,
            RT_STATUS, RT_CURRENT_STAGE_NO, RT_IDEMPOTENCY_KEY, RT_IDEMPOTENCY_HASH,
            RT_STARTED_BY, RT_STARTED_AT, RT_COMPLETED_AT, RT_VERSION
        )
            .from(ROUTES)
            .where(RT_ID.`in`(routeIds))
            .orderBy(RT_ID.desc())
            .fetch { mapRouteRow(it) }
    }

    fun listRouteStages(routeId: Long): List<RouteStageRow> =
        dsl.select(RS_ID, RS_ROUTE_ID, RS_STAGE_NO, RS_NAME, RS_DECISION_POLICY, RS_STATUS, RS_STARTED_AT, RS_COMPLETED_AT)
            .from(ROUTE_STAGES)
            .where(RS_ROUTE_ID.eq(routeId))
            .orderBy(RS_STAGE_NO.asc())
            .fetch { mapStageRow(it) }

    fun findRouteStage(routeId: Long, stageNo: Int): RouteStageRow? =
        dsl.select(RS_ID, RS_ROUTE_ID, RS_STAGE_NO, RS_NAME, RS_DECISION_POLICY, RS_STATUS, RS_STARTED_AT, RS_COMPLETED_AT)
            .from(ROUTE_STAGES)
            .where(RS_ROUTE_ID.eq(routeId).and(RS_STAGE_NO.eq(stageNo)))
            .fetchOne { mapStageRow(it) }

    fun findRouteStageById(stageId: Long): RouteStageRow? =
        dsl.select(RS_ID, RS_ROUTE_ID, RS_STAGE_NO, RS_NAME, RS_DECISION_POLICY, RS_STATUS, RS_STARTED_AT, RS_COMPLETED_AT)
            .from(ROUTE_STAGES)
            .where(RS_ID.eq(stageId))
            .fetchOne { mapStageRow(it) }

    fun listRouteAssignees(routeId: Long): List<AssigneeRow> =
        dsl.select(RA_ID, RA_STAGE_ID, RA_TYPE, RA_USER_ID, U_FULL_NAME, RA_ROLE_ID, R_NAME)
            .from(ROUTE_ASSIGNEES)
            .join(ROUTE_STAGES).on(RS_ID.eq(RA_STAGE_ID))
            .leftJoin(USERS).on(U_ID.eq(RA_USER_ID))
            .leftJoin(ROLES).on(R_ID.eq(RA_ROLE_ID))
            .where(RS_ROUTE_ID.eq(routeId))
            .orderBy(RA_ID.asc())
            .fetch { mapAssigneeRow(it) }

    fun listStageAssignees(stageId: Long): List<AssigneeRow> =
        dsl.select(RA_ID, RA_STAGE_ID, RA_TYPE, RA_USER_ID, U_FULL_NAME, RA_ROLE_ID, R_NAME)
            .from(ROUTE_ASSIGNEES)
            .leftJoin(USERS).on(U_ID.eq(RA_USER_ID))
            .leftJoin(ROLES).on(R_ID.eq(RA_ROLE_ID))
            .where(RA_STAGE_ID.eq(stageId))
            .orderBy(RA_ID.asc())
            .fetch { mapAssigneeRow(it) }

    fun findRouteAssignee(assigneeId: Long): AssigneeRow? =
        dsl.select(RA_ID, RA_STAGE_ID, RA_TYPE, RA_USER_ID, U_FULL_NAME, RA_ROLE_ID, R_NAME)
            .from(ROUTE_ASSIGNEES)
            .leftJoin(USERS).on(U_ID.eq(RA_USER_ID))
            .leftJoin(ROLES).on(R_ID.eq(RA_ROLE_ID))
            .where(RA_ID.eq(assigneeId))
            .fetchOne { mapAssigneeRow(it) }

    fun deleteRouteAssignee(assigneeId: Long): Boolean =
        dsl.deleteFrom(ROUTE_ASSIGNEES)
            .where(RA_ID.eq(assigneeId))
            .execute() > 0

    // --- Decisions ---

    fun existsDecisionByUser(stageId: Long, userId: Long): Boolean =
        dsl.fetchExists(
            dsl.selectOne()
                .from(DECISIONS)
                .where(D_STAGE_ID.eq(stageId).and(D_DECIDED_BY.eq(userId)))
        )

    fun existsDecisionForAssignee(assigneeId: Long): Boolean =
        dsl.fetchExists(
            dsl.selectOne()
                .from(DECISIONS)
                .where(D_ASSIGNEE_ID.eq(assigneeId))
        )

    fun insertDecision(
        routeId: Long,
        routeStageId: Long,
        assigneeId: Long?,
        decidedBy: Long,
        decision: String,
        comment: String?,
        now: OffsetDateTime
    ): Long =
        dsl.insertInto(DECISIONS)
            .set(D_ROUTE_ID, routeId)
            .set(D_STAGE_ID, routeStageId)
            .set(D_ASSIGNEE_ID, assigneeId)
            .set(D_DECIDED_BY, decidedBy)
            .set(D_DECISION, decision)
            .set(D_COMMENT, comment)
            .set(D_CREATED_AT, now)
            .returningResult(D_ID)
            .fetchOne()!!
            .get(D_ID)!!

    fun listDecisions(routeId: Long): List<DecisionRow> =
        dsl.select(
            D_ID, D_ROUTE_ID, D_STAGE_ID, D_ASSIGNEE_ID, D_DECIDED_BY,
            U_FULL_NAME, D_DECISION, D_COMMENT, D_CREATED_AT
        )
            .from(DECISIONS)
            .leftJoin(USERS).on(U_ID.eq(D_DECIDED_BY))
            .where(D_ROUTE_ID.eq(routeId))
            .orderBy(D_ID.asc())
            .fetch { r ->
                DecisionRow(
                    id = r.get(D_ID)!!,
                    routeId = r.get(D_ROUTE_ID)!!,
                    routeStageId = r.get(D_STAGE_ID)!!,
                    assigneeId = r.get(D_ASSIGNEE_ID),
                    decidedBy = r.get(D_DECIDED_BY)!!,
                    decidedByFullName = r.get(U_FULL_NAME),
                    decision = r.get(D_DECISION)!!,
                    comment = r.get(D_COMMENT),
                    createdAt = r.get(D_CREATED_AT)!!
                )
            }

    fun countStageAssigneesWithoutApproval(stageId: Long): Long =
        dsl.fetchCount(
            dsl.select(RA_ID)
                .from(ROUTE_ASSIGNEES)
                .where(RA_STAGE_ID.eq(stageId))
                .and(
                    DSL.notExists(
                        dsl.selectOne()
                            .from(DECISIONS)
                            .where(
                                D_STAGE_ID.eq(stageId)
                                    .and(D_ASSIGNEE_ID.eq(RA_ID))
                                    .and(D_DECISION.eq("APPROVE"))
                            )
                    )
                )
        ).toLong()

    // --- State transitions ---

    fun completeRouteStage(stageId: Long, status: String, now: OffsetDateTime): Boolean =
        dsl.update(ROUTE_STAGES)
            .set(RS_STATUS, status)
            .set(RS_COMPLETED_AT, now)
            .where(RS_ID.eq(stageId).and(RS_STATUS.eq("ACTIVE")))
            .execute() == 1

    fun activateRouteStage(stageId: Long, now: OffsetDateTime): Boolean =
        dsl.update(ROUTE_STAGES)
            .set(RS_STATUS, "ACTIVE")
            .set(RS_STARTED_AT, now)
            .where(RS_ID.eq(stageId).and(RS_STATUS.eq("PENDING")))
            .execute() == 1

    fun cancelOpenStages(routeId: Long, now: OffsetDateTime): Int =
        dsl.update(ROUTE_STAGES)
            .set(RS_STATUS, "CANCELLED")
            .set(RS_COMPLETED_AT, now)
            .where(RS_ROUTE_ID.eq(routeId).and(RS_STATUS.`in`("PENDING", "ACTIVE")))
            .execute()

    fun updateRouteState(
        routeId: Long,
        expectedVersion: Long,
        status: String,
        currentStageNo: Int,
        completed: Boolean,
        now: OffsetDateTime
    ): Boolean =
        dsl.update(ROUTES)
            .set(RT_STATUS, status)
            .set(RT_CURRENT_STAGE_NO, currentStageNo)
            .set(RT_COMPLETED_AT, if (completed) now else null)
            .set(RT_VERSION, RT_VERSION.plus(1))
            .where(RT_ID.eq(routeId).and(RT_VERSION.eq(expectedVersion)))
            .execute() == 1

    // --- Notifications ---

    fun insertNotification(
        userId: Long,
        type: String,
        entityType: String,
        entityId: Long,
        title: String,
        now: OffsetDateTime
    ) {
        dsl.insertInto(NOTIFICATIONS)
            .set(N_USER_ID, userId)
            .set(N_TYPE, type)
            .set(N_ENTITY_TYPE, entityType)
            .set(N_ENTITY_ID, entityId)
            .set(N_TITLE, title.take(500))
            .set(N_CREATED_AT, now)
            .execute()
    }

    // --- Delegations ---

    fun findActiveDelegatorIds(delegateId: Long, now: OffsetDateTime): Set<Long> =
        dsl.select(DL_DELEGATOR_ID)
            .from(DELEGATIONS)
            .where(
                DL_DELEGATE_ID.eq(delegateId)
                    .and(DL_ACTIVE.isTrue)
                    .and(DL_STARTS_AT.le(now))
                    .and(DL_ENDS_AT.ge(now))
            )
            .fetch(DL_DELEGATOR_ID)
            .filterNotNull()
            .toSet()

    fun listDelegationsForUser(userId: Long): List<DelegationRow> {
        val u1 = USERS.`as`("u_delegator")
        val u2 = USERS.`as`("u_delegate")
        val u1Name = DSL.field(DSL.name("u_delegator", "full_name"), String::class.java)
        val u2Name = DSL.field(DSL.name("u_delegate", "full_name"), String::class.java)
        val u1Id = DSL.field(DSL.name("u_delegator", "id"), Long::class.javaObjectType)
        val u2Id = DSL.field(DSL.name("u_delegate", "id"), Long::class.javaObjectType)
        return dsl.select(
            DL_ID, DL_DELEGATOR_ID, u1Name.`as`("delegator_name"),
            DL_DELEGATE_ID, u2Name.`as`("delegate_name"),
            DL_STARTS_AT, DL_ENDS_AT, DL_REASON, DL_ACTIVE, DL_REVOKED_AT
        )
            .from(DELEGATIONS)
            .join(u1).on(u1Id.eq(DL_DELEGATOR_ID))
            .join(u2).on(u2Id.eq(DL_DELEGATE_ID))
            .where(DL_DELEGATOR_ID.eq(userId).or(DL_DELEGATE_ID.eq(userId)))
            .orderBy(DL_ID.desc())
            .fetch { r ->
                DelegationRow(
                    id = r.get(DL_ID)!!,
                    delegatorId = r.get(DL_DELEGATOR_ID)!!,
                    delegatorName = r.get("delegator_name", String::class.java) ?: "",
                    delegateId = r.get(DL_DELEGATE_ID)!!,
                    delegateName = r.get("delegate_name", String::class.java) ?: "",
                    startsAt = r.get(DL_STARTS_AT)!!,
                    endsAt = r.get(DL_ENDS_AT)!!,
                    reason = r.get(DL_REASON),
                    active = r.get(DL_ACTIVE) ?: false,
                    revokedAt = r.get(DL_REVOKED_AT)
                )
            }
    }

    fun findDelegationByIdForUser(id: Long, userId: Long): DelegationRow? =
        listDelegationsForUser(userId).firstOrNull { it.id == id }

    fun insertDelegation(
        delegatorId: Long,
        delegateId: Long,
        startsAt: OffsetDateTime,
        endsAt: OffsetDateTime,
        reason: String?,
        now: OffsetDateTime
    ): Long =
        dsl.insertInto(DELEGATIONS)
            .set(DL_DELEGATOR_ID, delegatorId)
            .set(DL_DELEGATE_ID, delegateId)
            .set(DL_STARTS_AT, startsAt)
            .set(DL_ENDS_AT, endsAt)
            .set(DL_REASON, reason)
            .set(DL_ACTIVE, true)
            .set(DL_CREATED_AT, now)
            .returningResult(DL_ID)
            .fetchOne()!!
            .get(DL_ID)!!

    fun revokeDelegation(id: Long, delegatorId: Long, now: OffsetDateTime): Boolean =
        dsl.update(DELEGATIONS)
            .set(DL_ACTIVE, false)
            .set(DL_REVOKED_AT, now)
            .where(DL_ID.eq(id).and(DL_DELEGATOR_ID.eq(delegatorId)))
            .execute() == 1

    private fun mapRouteRow(r: org.jooq.Record): RouteRow = RouteRow(
        id = r.get(RT_ID)!!,
        templateId = r.get(RT_TEMPLATE_ID)!!,
        targetType = r.get(RT_TARGET_TYPE)!!,
        targetId = r.get(RT_TARGET_ID)!!,
        targetVersion = r.get(RT_TARGET_VERSION)!!,
        status = r.get(RT_STATUS)!!,
        currentStageNo = r.get(RT_CURRENT_STAGE_NO)!!,
        idempotencyKey = r.get(RT_IDEMPOTENCY_KEY),
        idempotencyRequestHash = r.get(RT_IDEMPOTENCY_HASH),
        startedBy = r.get(RT_STARTED_BY)!!,
        startedAt = r.get(RT_STARTED_AT)!!,
        completedAt = r.get(RT_COMPLETED_AT),
        version = r.get(RT_VERSION) ?: 0L
    )

    private fun mapStageRow(r: org.jooq.Record): RouteStageRow = RouteStageRow(
        id = r.get(RS_ID)!!,
        routeId = r.get(RS_ROUTE_ID)!!,
        stageNo = r.get(RS_STAGE_NO)!!,
        name = r.get(RS_NAME)!!,
        decisionPolicy = r.get(RS_DECISION_POLICY)!!,
        status = r.get(RS_STATUS)!!,
        startedAt = r.get(RS_STARTED_AT),
        completedAt = r.get(RS_COMPLETED_AT)
    )

    private fun mapAssigneeRow(r: org.jooq.Record): AssigneeRow = AssigneeRow(
        id = r.get(RA_ID)!!,
        stageId = r.get(RA_STAGE_ID)!!,
        assigneeType = r.get(RA_TYPE)!!,
        userId = r.get(RA_USER_ID),
        userFullName = r.get(U_FULL_NAME),
        roleId = r.get(RA_ROLE_ID),
        roleName = r.get(R_NAME)
    )

    companion object {
        private val USERS = DSL.table(DSL.name("iam", "users"))
        private val U_ID = DSL.field(DSL.name("iam", "users", "id"), Long::class.javaObjectType)
        private val U_ACTIVE = DSL.field(DSL.name("iam", "users", "active"), Boolean::class.javaObjectType)
        private val U_FULL_NAME = DSL.field(DSL.name("iam", "users", "full_name"), String::class.java)

        private val ROLES = DSL.table(DSL.name("iam", "roles"))
        private val R_ID = DSL.field(DSL.name("iam", "roles", "id"), Long::class.javaObjectType)
        private val R_NAME = DSL.field(DSL.name("iam", "roles", "name"), String::class.java)

        private val USER_ROLES = DSL.table(DSL.name("iam", "user_roles"))
        private val UR_USER_ID = DSL.field(DSL.name("iam", "user_roles", "user_id"), Long::class.javaObjectType)
        private val UR_ROLE_ID = DSL.field(DSL.name("iam", "user_roles", "role_id"), Long::class.javaObjectType)

        private val NOTIFICATIONS = DSL.table(DSL.name("platform", "notifications"))
        private val N_USER_ID = DSL.field(DSL.name("user_id"), Long::class.javaObjectType)
        private val N_TYPE = DSL.field(DSL.name("type"), String::class.java)
        private val N_ENTITY_TYPE = DSL.field(DSL.name("entity_type"), String::class.java)
        private val N_ENTITY_ID = DSL.field(DSL.name("entity_id"), Long::class.javaObjectType)
        private val N_TITLE = DSL.field(DSL.name("title"), String::class.java)
        private val N_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val TEMPLATES = DSL.table(DSL.name("approval", "approval_templates"))
        private val T_ID = DSL.field(DSL.name("approval", "approval_templates", "id"), Long::class.javaObjectType)
        private val T_CODE = DSL.field(DSL.name("approval", "approval_templates", "code"), String::class.java)
        private val T_NAME = DSL.field(DSL.name("approval", "approval_templates", "name"), String::class.java)
        private val T_TARGET_TYPE = DSL.field(DSL.name("approval", "approval_templates", "target_type"), String::class.java)
        private val T_ACTIVE = DSL.field(DSL.name("approval", "approval_templates", "active"), Boolean::class.javaObjectType)
        private val T_CREATED_AT = DSL.field(DSL.name("approval", "approval_templates", "created_at"), OffsetDateTime::class.java)
        private val T_CREATED_BY = DSL.field(DSL.name("approval", "approval_templates", "created_by"), Long::class.javaObjectType)
        private val T_VERSION = DSL.field(DSL.name("approval", "approval_templates", "version"), Long::class.javaObjectType)

        private val TEMPLATE_STAGES = DSL.table(DSL.name("approval", "approval_template_stages"))
        private val TS_ID = DSL.field(DSL.name("approval", "approval_template_stages", "id"), Long::class.javaObjectType)
        private val TS_TEMPLATE_ID = DSL.field(DSL.name("approval", "approval_template_stages", "template_id"), Long::class.javaObjectType)
        private val TS_STAGE_NO = DSL.field(DSL.name("approval", "approval_template_stages", "stage_no"), Int::class.javaObjectType)
        private val TS_NAME = DSL.field(DSL.name("approval", "approval_template_stages", "name"), String::class.java)
        private val TS_DECISION_POLICY = DSL.field(DSL.name("approval", "approval_template_stages", "decision_policy"), String::class.java)

        private val TEMPLATE_ASSIGNEES = DSL.table(DSL.name("approval", "approval_template_assignees"))
        private val TA_ID = DSL.field(DSL.name("approval", "approval_template_assignees", "id"), Long::class.javaObjectType)
        private val TA_STAGE_ID = DSL.field(DSL.name("approval", "approval_template_assignees", "stage_id"), Long::class.javaObjectType)
        private val TA_TYPE = DSL.field(DSL.name("approval", "approval_template_assignees", "assignee_type"), String::class.java)
        private val TA_USER_ID = DSL.field(DSL.name("approval", "approval_template_assignees", "user_id"), Long::class.javaObjectType)
        private val TA_ROLE_ID = DSL.field(DSL.name("approval", "approval_template_assignees", "role_id"), Long::class.javaObjectType)

        private val ROUTES = DSL.table(DSL.name("approval", "approval_routes"))
        private val RT_ID = DSL.field(DSL.name("approval", "approval_routes", "id"), Long::class.javaObjectType)
        private val RT_TEMPLATE_ID = DSL.field(DSL.name("approval", "approval_routes", "template_id"), Long::class.javaObjectType)
        private val RT_TARGET_TYPE = DSL.field(DSL.name("approval", "approval_routes", "target_type"), String::class.java)
        private val RT_TARGET_ID = DSL.field(DSL.name("approval", "approval_routes", "target_id"), Long::class.javaObjectType)
        private val RT_TARGET_VERSION = DSL.field(DSL.name("approval", "approval_routes", "target_version"), Long::class.javaObjectType)
        private val RT_STATUS = DSL.field(DSL.name("approval", "approval_routes", "status"), String::class.java)
        private val RT_CURRENT_STAGE_NO = DSL.field(DSL.name("approval", "approval_routes", "current_stage_no"), Int::class.javaObjectType)
        private val RT_IDEMPOTENCY_KEY = DSL.field(DSL.name("approval", "approval_routes", "idempotency_key"), String::class.java)
        private val RT_IDEMPOTENCY_HASH = DSL.field(DSL.name("approval", "approval_routes", "idempotency_request_hash"), String::class.java)
        private val RT_STARTED_BY = DSL.field(DSL.name("approval", "approval_routes", "started_by"), Long::class.javaObjectType)
        private val RT_STARTED_AT = DSL.field(DSL.name("approval", "approval_routes", "started_at"), OffsetDateTime::class.java)
        private val RT_COMPLETED_AT = DSL.field(DSL.name("approval", "approval_routes", "completed_at"), OffsetDateTime::class.java)
        private val RT_CREATED_AT = DSL.field(DSL.name("approval", "approval_routes", "created_at"), OffsetDateTime::class.java)
        private val RT_CREATED_BY = DSL.field(DSL.name("approval", "approval_routes", "created_by"), Long::class.javaObjectType)
        private val RT_VERSION = DSL.field(DSL.name("approval", "approval_routes", "version"), Long::class.javaObjectType)

        private val ROUTE_STAGES = DSL.table(DSL.name("approval", "approval_route_stages"))
        private val RS_ID = DSL.field(DSL.name("approval", "approval_route_stages", "id"), Long::class.javaObjectType)
        private val RS_ROUTE_ID = DSL.field(DSL.name("approval", "approval_route_stages", "route_id"), Long::class.javaObjectType)
        private val RS_STAGE_NO = DSL.field(DSL.name("approval", "approval_route_stages", "stage_no"), Int::class.javaObjectType)
        private val RS_NAME = DSL.field(DSL.name("approval", "approval_route_stages", "name"), String::class.java)
        private val RS_DECISION_POLICY = DSL.field(DSL.name("approval", "approval_route_stages", "decision_policy"), String::class.java)
        private val RS_STATUS = DSL.field(DSL.name("approval", "approval_route_stages", "status"), String::class.java)
        private val RS_STARTED_AT = DSL.field(DSL.name("approval", "approval_route_stages", "started_at"), OffsetDateTime::class.java)
        private val RS_COMPLETED_AT = DSL.field(DSL.name("approval", "approval_route_stages", "completed_at"), OffsetDateTime::class.java)

        private val ROUTE_ASSIGNEES = DSL.table(DSL.name("approval", "approval_route_assignees"))
        private val RA_ID = DSL.field(DSL.name("approval", "approval_route_assignees", "id"), Long::class.javaObjectType)
        private val RA_STAGE_ID = DSL.field(DSL.name("approval", "approval_route_assignees", "route_stage_id"), Long::class.javaObjectType)
        private val RA_TYPE = DSL.field(DSL.name("approval", "approval_route_assignees", "assignee_type"), String::class.java)
        private val RA_USER_ID = DSL.field(DSL.name("approval", "approval_route_assignees", "user_id"), Long::class.javaObjectType)
        private val RA_ROLE_ID = DSL.field(DSL.name("approval", "approval_route_assignees", "role_id"), Long::class.javaObjectType)
        private val RA_CREATED_AT = DSL.field(DSL.name("approval", "approval_route_assignees", "created_at"), OffsetDateTime::class.java)
        private val RA_CREATED_BY = DSL.field(DSL.name("approval", "approval_route_assignees", "created_by"), Long::class.javaObjectType)

        private val DECISIONS = DSL.table(DSL.name("approval", "approval_decisions"))
        private val D_ID = DSL.field(DSL.name("approval", "approval_decisions", "id"), Long::class.javaObjectType)
        private val D_ROUTE_ID = DSL.field(DSL.name("approval", "approval_decisions", "route_id"), Long::class.javaObjectType)
        private val D_STAGE_ID = DSL.field(DSL.name("approval", "approval_decisions", "route_stage_id"), Long::class.javaObjectType)
        private val D_ASSIGNEE_ID = DSL.field(DSL.name("approval", "approval_decisions", "assignee_id"), Long::class.javaObjectType)
        private val D_DECIDED_BY = DSL.field(DSL.name("approval", "approval_decisions", "decided_by"), Long::class.javaObjectType)
        private val D_DECISION = DSL.field(DSL.name("approval", "approval_decisions", "decision"), String::class.java)
        private val D_COMMENT = DSL.field(DSL.name("approval", "approval_decisions", "comment"), String::class.java)
        private val D_CREATED_AT = DSL.field(DSL.name("approval", "approval_decisions", "created_at"), OffsetDateTime::class.java)

        private val DELEGATIONS = DSL.table(DSL.name("approval", "delegations"))
        private val DL_ID = DSL.field(DSL.name("approval", "delegations", "id"), Long::class.javaObjectType)
        private val DL_DELEGATOR_ID = DSL.field(DSL.name("approval", "delegations", "delegator_id"), Long::class.javaObjectType)
        private val DL_DELEGATE_ID = DSL.field(DSL.name("approval", "delegations", "delegate_id"), Long::class.javaObjectType)
        private val DL_STARTS_AT = DSL.field(DSL.name("approval", "delegations", "starts_at"), OffsetDateTime::class.java)
        private val DL_ENDS_AT = DSL.field(DSL.name("approval", "delegations", "ends_at"), OffsetDateTime::class.java)
        private val DL_REASON = DSL.field(DSL.name("approval", "delegations", "reason"), String::class.java)
        private val DL_ACTIVE = DSL.field(DSL.name("approval", "delegations", "active"), Boolean::class.javaObjectType)
        private val DL_CREATED_AT = DSL.field(DSL.name("approval", "delegations", "created_at"), OffsetDateTime::class.java)
        private val DL_REVOKED_AT = DSL.field(DSL.name("approval", "delegations", "revoked_at"), OffsetDateTime::class.java)
    }
}
