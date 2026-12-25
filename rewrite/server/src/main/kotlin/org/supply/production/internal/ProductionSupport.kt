package org.supply.production.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.impl.DSL
import org.springframework.stereotype.Component
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ValidationException
import org.supply.platform.idempotency.IdempotencyPort
import java.math.BigDecimal
import java.nio.charset.StandardCharsets
import java.time.Clock
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID

@Component
class ProductionSupport(
    private val dsl: DSLContext,
    private val objectMapper: ObjectMapper,
    private val clock: Clock
) {
    fun nowUtc(): OffsetDateTime = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)

    fun parseId(raw: String, field: String = "id"): Long =
        raw.trim().toLongOrNull()?.takeIf { it > 0 }
            ?: throw ValidationException("Некорректный идентификатор для $field", details = mapOf("field" to field))

    fun parseOptionalId(raw: String?, field: String): Long? =
        raw?.takeIf { it.isNotBlank() }?.let { parseId(it, field) }

    fun parseVersion(raw: String, field: String = "version"): Long =
        raw.trim().toLongOrNull()?.takeIf { it >= 0 }
            ?: throw ValidationException("Некорректная версия для $field", details = mapOf("field" to field))

    fun parsePositiveDecimal(raw: String, field: String): BigDecimal {
        val value = raw.trim().toBigDecimalOrNull()
            ?: throw ValidationException("Некорректное числовое значение для $field", details = mapOf("field" to field))
        if (value <= BigDecimal.ZERO) {
            throw ValidationException("Значение $field должно быть больше 0", details = mapOf("field" to field))
        }
        return value
    }

    fun parseNonNegativeDecimal(raw: String, field: String): BigDecimal {
        val value = raw.trim().toBigDecimalOrNull()
            ?: throw ValidationException("Некорректное числовое значение для $field", details = mapOf("field" to field))
        if (value < BigDecimal.ZERO) {
            throw ValidationException("Значение $field не может быть отрицательным", details = mapOf("field" to field))
        }
        return value
    }

    fun parseOptionalDate(raw: String?, field: String): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return try {
            LocalDate.parse(raw.trim())
        } catch (_: Exception) {
            throw ValidationException("Некорректная дата YYYY-MM-DD для $field", details = mapOf("field" to field))
        }
    }

    fun parseOptionalDateTime(raw: String?, field: String): OffsetDateTime? {
        if (raw.isNullOrBlank()) return null
        return try {
            OffsetDateTime.parse(raw.trim()).withOffsetSameInstant(ZoneOffset.UTC)
        } catch (_: Exception) {
            throw ValidationException("Некорректная дата/время ISO-8601 для $field", details = mapOf("field" to field))
        }
    }

    fun formatDecimal(value: BigDecimal?): String? = value?.stripTrailingZeros()?.toPlainString()

    fun formatDateTime(value: OffsetDateTime?): String? = value?.withOffsetSameInstant(ZoneOffset.UTC)?.toString()

    fun normalizeLimit(limit: Int): Int {
        if (limit < 1 || limit > 200) {
            throw ValidationException("Параметр limit должен быть от 1 до 200")
        }
        return limit
    }

    fun encodeCursor(lastId: Long): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString("id:$lastId".toByteArray(StandardCharsets.UTF_8))

    fun decodeCursor(cursor: String?): Long? {
        if (cursor.isNullOrBlank()) return null
        return try {
            val decoded = String(Base64.getUrlDecoder().decode(cursor.trim()), StandardCharsets.UTF_8)
            if (!decoded.startsWith("id:")) throw IllegalArgumentException("bad prefix")
            decoded.removePrefix("id:").toLong().takeIf { it > 0 }
                ?: throw IllegalArgumentException("bad id")
        } catch (_: Exception) {
            throw ValidationException("Некорректный курсор пагинации", code = "INVALID_CURSOR")
        }
    }

    fun <T> executeIdempotent(
        actorId: Long,
        operation: String,
        clientKey: String?,
        method: String,
        path: String,
        body: Any,
        responseType: Class<T>,
        block: (UUID?) -> T
    ): T {
        if (clientKey.isNullOrBlank()) {
            return block(null)
        }
        val key = clientKey.trim()
        val digest = IdempotencyPort.computeDigest(method, path, objectMapper.writeValueAsString(body))

        val existing = dsl.select(CMD_ID, CMD_DIGEST, CMD_RESULT)
            .from(PLATFORM_COMMAND)
            .where(CMD_ACTOR_ID.eq(actorId).and(CMD_OPERATION.eq(operation)).and(CMD_CLIENT_KEY.eq(key)))
            .fetchOne()

        if (existing != null) {
            val savedDigest = existing.get(CMD_DIGEST)?.trim()
            if (savedDigest != digest) {
                throw ConflictException(
                    "Ключ идемпотентности уже использован с другим телом запроса",
                    code = "IDEMPOTENCY_CONFLICT"
                )
            }
            val savedResult = existing.get(CMD_RESULT)?.data()
                ?: throw ConflictException("Сохранённый ответ команды отсутствует", code = "IDEMPOTENCY_CONFLICT")
            return objectMapper.readValue(savedResult, responseType)
        }

        val commandId = UUID.randomUUID()
        val result = block(commandId)
        val resultJson = objectMapper.writeValueAsString(result)

        dsl.insertInto(PLATFORM_COMMAND)
            .set(CMD_ID, commandId)
            .set(CMD_ACTOR_ID, actorId)
            .set(CMD_OPERATION, operation)
            .set(CMD_CLIENT_KEY, key)
            .set(CMD_DIGEST, digest)
            .set(CMD_STATUS, 201)
            .set(CMD_RESULT, JSONB.valueOf(resultJson))
            .set(CMD_CREATED_AT, nowUtc())
            .onConflictDoNothing()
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
