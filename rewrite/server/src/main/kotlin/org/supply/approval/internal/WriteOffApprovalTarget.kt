package org.supply.approval.internal

import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.stereotype.Component
import org.supply.approval.api.ApprovalTargetPort
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.NotFoundException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Адаптер согласования для списаний сверх лимита (wms.write_off_orders).
 * Завершение маршрута переводит документ из PENDING_APPROVAL в APPROVED с проверкой версии.
 */
@Component
class WriteOffApprovalTarget(
    private val dsl: DSLContext,
    private val auditPort: AuditPort,
    private val clock: Clock
) : ApprovalTargetPort {

    override val targetType: String = "WRITE_OFF"

    override fun ensureStartAllowed(targetId: Long, principal: SubjectPrincipal): Long {
        if (!principal.hasPermission("wms", "write_off") && !principal.hasPermission("wms", "write_off_over_limit")) {
            throw ForbiddenException(
                message = "Недостаточно прав для согласования списания",
                details = mapOf("resource" to "wms", "action" to "write_off")
            )
        }
        val row = dsl.select(WO_STATUS, WO_VERSION)
            .from(WRITE_OFF_ORDERS)
            .where(WO_ID.eq(targetId))
            .fetchOne()
            ?: throw NotFoundException("Акт списания не найден", details = mapOf("writeOffId" to targetId.toString()))
        val status = row.get(WO_STATUS)
        if (status != "PENDING_APPROVAL") {
            throw ConflictException(
                message = "Согласование списания возможно только из статуса PENDING_APPROVAL (текущий: $status)",
                code = "INVALID_TARGET_STATUS",
                details = mapOf("status" to status)
            )
        }
        return row.get(WO_VERSION) ?: 0L
    }

    override fun ensureReadAllowed(targetId: Long, principal: SubjectPrincipal) {
        if (!principal.hasPermission("wms", "read")) {
            throw ForbiddenException(
                message = "Недостаточно прав: wms:read",
                details = mapOf("resource" to "wms", "action" to "read")
            )
        }
        val exists = dsl.fetchExists(dsl.selectOne().from(WRITE_OFF_ORDERS).where(WO_ID.eq(targetId)))
        if (!exists) {
            throw NotFoundException("Акт списания не найден", details = mapOf("writeOffId" to targetId.toString()))
        }
    }

    override fun currentTargetVersion(targetId: Long): Long =
        dsl.select(WO_VERSION)
            .from(WRITE_OFF_ORDERS)
            .where(WO_ID.eq(targetId))
            .fetchOne(WO_VERSION)
            ?: throw NotFoundException("Акт списания не найден", details = mapOf("writeOffId" to targetId.toString()))

    override fun completeApproval(targetId: Long, expectedVersion: Long, decidedBy: Long) {
        val now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
        val updated = dsl.update(WRITE_OFF_ORDERS)
            .set(WO_STATUS, "APPROVED")
            .set(WO_APPROVED_BY, decidedBy)
            .set(WO_APPROVED_AT, now)
            .set(WO_VERSION, WO_VERSION.plus(1))
            .where(
                WO_ID.eq(targetId)
                    .and(WO_VERSION.eq(expectedVersion))
                    .and(WO_STATUS.eq("PENDING_APPROVAL"))
            )
            .execute()
        if (updated == 0) {
            throw ConflictException(
                message = "Конфликт версии акта списания при завершении согласования",
                code = "TARGET_VERSION_CONFLICT",
                details = mapOf("targetType" to targetType, "targetId" to targetId.toString())
            )
        }
        auditPort.record(
            AuditEvent(
                userId = decidedBy,
                action = "WRITE_OFF_APPROVAL_COMPLETED",
                entityType = "WRITE_OFF",
                entityId = targetId,
                traceId = "approval"
            )
        )
    }

    companion object {
        private val WRITE_OFF_ORDERS = DSL.table(DSL.name("wms", "write_off_orders"))
        private val WO_ID = DSL.field(DSL.name("wms", "write_off_orders", "id"), Long::class.javaObjectType)
        private val WO_STATUS = DSL.field(DSL.name("wms", "write_off_orders", "status"), String::class.java)
        private val WO_VERSION = DSL.field(DSL.name("wms", "write_off_orders", "version"), Long::class.javaObjectType)
        private val WO_APPROVED_BY = DSL.field(DSL.name("wms", "write_off_orders", "approved_by"), Long::class.javaObjectType)
        private val WO_APPROVED_AT = DSL.field(DSL.name("wms", "write_off_orders", "approved_at"), OffsetDateTime::class.java)
    }
}
