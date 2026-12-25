package org.supply.wms.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.impl.DSL
import org.slf4j.MDC
import org.springframework.stereotype.Component
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ValidationException
import org.supply.platform.idempotency.IdempotencyPort
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.UUID

@Component
class WmsSupport(
    private val dsl: DSLContext,
    private val objectMapper: ObjectMapper,
    private val clock: Clock,
    private val auditPort: AuditPort
) {
    fun nowUtc(): OffsetDateTime = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)

    fun traceId(): String = MDC.get("traceId") ?: UUID.randomUUID().toString()

    fun parseId(raw: String, field: String): Long {
        val trimmed = raw.trim()
        return trimmed.toLongOrNull()?.takeIf { it > 0 }
            ?: throw ValidationException(
                "Некорректный идентификатор '$field'",
                details = mapOf("field" to field, "value" to raw)
            )
    }

    fun parseOptionalId(raw: String?, field: String): Long? =
        raw?.takeIf { it.isNotBlank() }?.let { parseId(it, field) }

    fun parseDecimal(raw: String, field: String, allowZero: Boolean = false): BigDecimal {
        val trimmed = raw.trim()
        val value = try {
            BigDecimal(trimmed).setScale(4, RoundingMode.HALF_UP)
        } catch (ex: NumberFormatException) {
            throw ValidationException(
                "Некорректное числовое значение '$field'",
                details = mapOf("field" to field, "value" to raw)
            )
        }
        if (allowZero) {
            if (value < BigDecimal.ZERO) {
                throw ValidationException("Поле '$field' не может быть отрицательным", details = mapOf("field" to field))
            }
        } else {
            if (value <= BigDecimal.ZERO) {
                throw ValidationException("Поле '$field' должно быть больше нуля", details = mapOf("field" to field))
            }
        }
        return value
    }

    fun parseOptionalDate(raw: String?, field: String): LocalDate? =
        raw?.takeIf { it.isNotBlank() }?.let {
            try {
                LocalDate.parse(it.trim())
            } catch (ex: Exception) {
                throw ValidationException("Некорректная дата '$field' (ожидается YYYY-MM-DD)", details = mapOf("field" to field))
            }
        }

    fun parseOptionalTimestamp(raw: String?, field: String): OffsetDateTime? =
        raw?.takeIf { it.isNotBlank() }?.let {
            try {
                OffsetDateTime.parse(it.trim()).withOffsetSameInstant(ZoneOffset.UTC)
            } catch (ex: Exception) {
                throw ValidationException("Некорректная метка времени '$field' (ожидается ISO-8601 UTC)", details = mapOf("field" to field))
            }
        }

    fun fmtQty(value: BigDecimal?): String =
        (value ?: BigDecimal.ZERO).stripTrailingZeros().let {
            if (it.compareTo(BigDecimal.ZERO) == 0) "0" else it.toPlainString()
        }

    fun fmtTs(value: OffsetDateTime?): String =
        value!!.withOffsetSameInstant(ZoneOffset.UTC).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

    fun fmtTsOrNull(value: OffsetDateTime?): String? = value?.let { fmtTs(it) }

    fun normalizeLimit(limit: Int?): Int {
        val value = limit ?: 50
        if (value !in 1..200) {
            throw ValidationException("Параметр limit должен быть в диапазоне 1–200", details = mapOf("limit" to value))
        }
        return value
    }

    fun encodeCursor(lastId: Long, scopeKey: String): String {
        val payload = "$scopeKey|$lastId"
        return Base64.getUrlEncoder().withoutPadding().encodeToString(payload.toByteArray(Charsets.UTF_8))
    }

    fun decodeCursor(cursor: String?, scopeKey: String): Long? {
        if (cursor.isNullOrBlank()) return null
        return try {
            val decoded = String(Base64.getUrlDecoder().decode(cursor), Charsets.UTF_8)
            val idx = decoded.lastIndexOf('|')
            if (idx <= 0) throw IllegalArgumentException("Bad cursor format")
            val cursorScope = decoded.substring(0, idx)
            if (cursorScope != scopeKey) {
                throw ValidationException("Курсор не соответствует текущим фильтрам и сортировке", code = "INVALID_CURSOR")
            }
            decoded.substring(idx + 1).toLong()
        } catch (ex: ValidationException) {
            throw ex
        } catch (ex: Exception) {
            throw ValidationException("Некорректный курсор пагинации", code = "INVALID_CURSOR")
        }
    }

    fun nextDocNumber(prefix: String): String {
        val datePart = nowUtc().format(DateTimeFormatter.BASIC_ISO_DATE)
        val suffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
        return "$prefix-$datePart-$suffix"
    }

    fun audit(userId: Long, action: String, entityType: String, entityId: Long, details: Map<String, Any?> = emptyMap()) {
        auditPort.record(
            AuditEvent(
                userId = userId,
                action = action,
                entityType = entityType,
                entityId = entityId,
                traceId = traceId(),
                details = details
            )
        )
    }

    /**
     * Executes a mutating command with optional Idempotency-Key replay backed by platform.command.
     * Reuses the same command_id UUID so wms.posting rows can link directly to platform.command(id).
     */
    fun <T> executeIdempotent(
        actorId: Long,
        operation: String,
        idempotencyKey: String?,
        method: String,
        path: String,
        requestBody: Any?,
        statusCode: Int,
        resultType: Class<T>,
        block: (commandId: UUID?) -> T
    ): T {
        val key = idempotencyKey?.trim()?.takeIf { it.isNotEmpty() }
        if (key == null) {
            return block(null)
        }
        val normalizedBody = requestBody?.let { objectMapper.writeValueAsString(it) } ?: ""
        val digest = IdempotencyPort.computeDigest(method, path, normalizedBody)

        val existing = dsl.select(CMD_ID, CMD_DIGEST, CMD_RESULT)
            .from(PLATFORM_COMMAND)
            .where(
                CMD_ACTOR_ID.eq(actorId)
                    .and(CMD_OPERATION.eq(operation))
                    .and(CMD_CLIENT_KEY.eq(key))
            )
            .fetchOne()

        if (existing != null) {
            val storedDigest = existing.get(CMD_DIGEST)?.trim()
            if (storedDigest != digest) {
                throw ConflictException(
                    "Повторный запрос с тем же Idempotency-Key и другим телом",
                    code = "IDEMPOTENCY_CONFLICT"
                )
            }
            val json = existing.get(CMD_RESULT).data()
            return objectMapper.readValue(json, resultType)
        }

        val commandId = UUID.randomUUID()
        val result = block(commandId)
        val resultJson = objectMapper.writeValueAsString(result)

        // Note: platform.command must be inserted before deferred posting FK checks run at COMMIT.
        // We insert it here inside the same Spring @Transactional boundary.
        dsl.insertInto(PLATFORM_COMMAND)
            .set(CMD_ID, commandId)
            .set(CMD_ACTOR_ID, actorId)
            .set(CMD_OPERATION, operation)
            .set(CMD_CLIENT_KEY, key)
            .set(CMD_DIGEST, digest)
            .set(CMD_STATUS, statusCode)
            .set(CMD_RESULT, JSONB.valueOf(resultJson))
            .set(CMD_CREATED_AT, nowUtc())
            .execute()

        return result
    }

    /**
     * Pre-allocates a platform.command row when posting ledger entries inside an idempotent request
     * so the immediate FK fk_wms_posting_command is satisfied before block() finishes.
     */
    fun <T> executeIdempotentWithCommandRow(
        actorId: Long,
        operation: String,
        idempotencyKey: String?,
        method: String,
        path: String,
        requestBody: Any?,
        statusCode: Int,
        resultType: Class<T>,
        block: (commandId: UUID?) -> T
    ): T {
        val key = idempotencyKey?.trim()?.takeIf { it.isNotEmpty() } ?: return block(null)
        val normalizedBody = requestBody?.let { objectMapper.writeValueAsString(it) } ?: ""
        val digest = IdempotencyPort.computeDigest(method, path, normalizedBody)

        val existing = dsl.select(CMD_ID, CMD_DIGEST, CMD_RESULT)
            .from(PLATFORM_COMMAND)
            .where(
                CMD_ACTOR_ID.eq(actorId)
                    .and(CMD_OPERATION.eq(operation))
                    .and(CMD_CLIENT_KEY.eq(key))
            )
            .fetchOne()

        if (existing != null) {
            val storedDigest = existing.get(CMD_DIGEST)?.trim()
            if (storedDigest != digest) {
                throw ConflictException(
                    "Повторный запрос с тем же Idempotency-Key и другим телом",
                    code = "IDEMPOTENCY_CONFLICT"
                )
            }
            return objectMapper.readValue(existing.get(CMD_RESULT).data(), resultType)
        }

        val commandId = UUID.randomUUID()
        // Placeholder result updated once block completes in the same transaction.
        dsl.insertInto(PLATFORM_COMMAND)
            .set(CMD_ID, commandId)
            .set(CMD_ACTOR_ID, actorId)
            .set(CMD_OPERATION, operation)
            .set(CMD_CLIENT_KEY, key)
            .set(CMD_DIGEST, digest)
            .set(CMD_STATUS, statusCode)
            .set(CMD_RESULT, JSONB.valueOf("{}"))
            .set(CMD_CREATED_AT, nowUtc())
            .execute()

        val result = block(commandId)
        val resultJson = objectMapper.writeValueAsString(result)

        dsl.update(PLATFORM_COMMAND)
            .set(CMD_RESULT, JSONB.valueOf(resultJson))
            .where(CMD_ID.eq(commandId))
            .execute()

        return result
    }

    companion object {
        private val PLATFORM_COMMAND = DSL.table(DSL.name("platform", "command"))
        private val CMD_ID = DSL.field(DSL.name("id"), UUID::class.java)
        private val CMD_ACTOR_ID = DSL.field(DSL.name("actor_id"), Long::class.javaObjectType)
        private val CMD_OPERATION = DSL.field(DSL.name("operation"), String::class.java)
        private val CMD_CLIENT_KEY = DSL.field(DSL.name("client_key"), String::class.java)
        private val CMD_DIGEST = DSL.field(DSL.name("digest"), String::class.java)
        private val CMD_STATUS = DSL.field(DSL.name("status"), Int::class.javaObjectType)
        private val CMD_RESULT = DSL.field(DSL.name("result"), JSONB::class.java)
        private val CMD_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)
    }
}
