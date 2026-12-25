package org.supply.platform.audit

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.impl.DSL
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class AuditEvent(
    val userId: Long?,
    val action: String,
    val entityType: String,
    val entityId: Long,
    val traceId: String,
    val commandId: UUID? = null,
    val details: Map<String, Any?> = emptyMap()
)

interface AuditPort {
    fun record(event: AuditEvent)
}

@Service
class AuditService(
    private val dsl: DSLContext,
    private val objectMapper: ObjectMapper,
    private val clock: Clock
) : AuditPort {

    private val logger = LoggerFactory.getLogger(AuditService::class.java)

    override fun record(event: AuditEvent) {
        val sanitized = sanitizePayload(event.details) + ("traceId" to event.traceId)
        val payloadJson = JSONB.valueOf(objectMapper.writeValueAsString(sanitized))
        val now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
        try {
            dsl.insertInto(AUDIT_LOG)
                .set(USER_ID, event.userId)
                .set(ACTION, event.action)
                .set(ENTITY_TYPE, event.entityType)
                .set(ENTITY_ID, event.entityId)
                .set(PAYLOAD, payloadJson)
                .set(CREATED_AT, now)
                .execute()
        } catch (ex: Exception) {
            logger.warn(
                "Failed to persist audit event action={} entityType={} entityId={} traceId={}",
                event.action,
                event.entityType,
                event.entityId,
                event.traceId,
                ex
            )
        }
    }

    private fun sanitizePayload(raw: Map<String, Any?>): Map<String, Any?> =
        raw.filterKeys { key ->
            val lower = key.lowercase()
            FORBIDDEN_KEYS.none { forbidden -> lower.contains(forbidden) }
        }

    companion object {
        private val FORBIDDEN_KEYS = setOf("password", "secret", "token", "cookie", "authorization", "hash")

        private val AUDIT_LOG = DSL.table(DSL.name("platform", "audit_log"))
        private val USER_ID = DSL.field(DSL.name("user_id"), Long::class.javaObjectType)
        private val ACTION = DSL.field(DSL.name("action"), String::class.java)
        private val ENTITY_TYPE = DSL.field(DSL.name("entity_type"), String::class.java)
        private val ENTITY_ID = DSL.field(DSL.name("entity_id"), Long::class.javaObjectType)
        private val PAYLOAD = DSL.field(DSL.name("payload"), JSONB::class.java)
        private val CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)
    }
}
