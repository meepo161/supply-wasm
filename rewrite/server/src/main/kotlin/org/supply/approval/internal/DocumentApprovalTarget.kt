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
 * Адаптер согласования для карточек документов (dms.documents).
 */
@Component
class DocumentApprovalTarget(
    private val dsl: DSLContext,
    private val auditPort: AuditPort,
    private val clock: Clock
) : ApprovalTargetPort {

    override val targetType: String = "DOCUMENT"

    override fun ensureStartAllowed(targetId: Long, principal: SubjectPrincipal): Long {
        if (!principal.hasPermission("documents", "read")) {
            throw ForbiddenException(
                message = "Недостаточно прав: documents:read",
                details = mapOf("resource" to "documents", "action" to "read")
            )
        }
        return dsl.select(DOC_VERSION)
            .from(DOCUMENTS)
            .where(DOC_ID.eq(targetId))
            .fetchOne(DOC_VERSION)
            ?: throw NotFoundException("Документ не найден", details = mapOf("documentId" to targetId.toString()))
    }

    override fun ensureReadAllowed(targetId: Long, principal: SubjectPrincipal) {
        if (!principal.hasPermission("documents", "read")) {
            throw ForbiddenException(
                message = "Недостаточно прав: documents:read",
                details = mapOf("resource" to "documents", "action" to "read")
            )
        }
        val exists = dsl.fetchExists(dsl.selectOne().from(DOCUMENTS).where(DOC_ID.eq(targetId)))
        if (!exists) {
            throw NotFoundException("Документ не найден", details = mapOf("documentId" to targetId.toString()))
        }
    }

    override fun currentTargetVersion(targetId: Long): Long =
        dsl.select(DOC_VERSION)
            .from(DOCUMENTS)
            .where(DOC_ID.eq(targetId))
            .fetchOne(DOC_VERSION)
            ?: throw NotFoundException("Документ не найден", details = mapOf("documentId" to targetId.toString()))

    override fun completeApproval(targetId: Long, expectedVersion: Long, decidedBy: Long) {
        val now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
        val updated = dsl.update(DOCUMENTS)
            .set(DOC_UPDATED_AT, now)
            .set(DOC_VERSION, DOC_VERSION.plus(1))
            .where(DOC_ID.eq(targetId).and(DOC_VERSION.eq(expectedVersion)))
            .execute()
        if (updated == 0) {
            throw ConflictException(
                message = "Конфликт версии документа при завершении согласования",
                code = "TARGET_VERSION_CONFLICT",
                details = mapOf("targetType" to targetType, "targetId" to targetId.toString())
            )
        }
        auditPort.record(
            AuditEvent(
                userId = decidedBy,
                action = "DOC_APPROVAL_COMPLETED",
                entityType = "DOCUMENT",
                entityId = targetId,
                traceId = "approval"
            )
        )
    }

    companion object {
        private val DOCUMENTS = DSL.table(DSL.name("dms", "documents"))
        private val DOC_ID = DSL.field(DSL.name("dms", "documents", "id"), Long::class.javaObjectType)
        private val DOC_VERSION = DSL.field(DSL.name("dms", "documents", "version"), Long::class.javaObjectType)
        private val DOC_UPDATED_AT = DSL.field(DSL.name("dms", "documents", "updated_at"), OffsetDateTime::class.java)
    }
}
