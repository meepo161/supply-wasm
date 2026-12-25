package org.supply.planning.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ValidationException
import org.supply.platform.idempotency.IdempotencyPort
import org.supply.platform.idempotency.IdempotencyRecord
import org.supply.platform.security.SubjectPrincipal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

internal object PlanningSupport {

    fun parseId(raw: String, fieldName: String = "id"): Long {
        val trimmed = raw.trim()
        return trimmed.toLongOrNull()?.takeIf { it > 0 }
            ?: throw ValidationException("Поле $fieldName должно быть положительным целым числом в виде строки")
    }

    fun parseVersion(raw: String, fieldName: String = "version"): Long {
        val trimmed = raw.trim()
        return trimmed.toLongOrNull()?.takeIf { it >= 0 }
            ?: throw ValidationException("Поле $fieldName должно быть неотрицательным целым числом в виде строки")
    }

    fun parseDate(raw: String?, fieldName: String): LocalDate? {
        if (raw.isNullOrBlank()) return null
        return try {
            LocalDate.parse(raw.trim(), DateTimeFormatter.ISO_LOCAL_DATE)
        } catch (_: DateTimeParseException) {
            throw ValidationException("Поле $fieldName должно быть датой в формате YYYY-MM-DD")
        }
    }

    fun formatInstant(instant: Instant?): String? =
        instant?.atOffset(ZoneOffset.UTC)?.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

    fun isManager(principal: SubjectPrincipal): Boolean =
        principal.hasPermission("planning", "admin") ||
            principal.hasPermission("planning", "manage") ||
            principal.hasPermission("projects", "admin")

    fun checkIdempotency(
        repo: PlanningRepository,
        actorId: Long,
        operation: String,
        clientKey: String?,
        method: String,
        path: String,
        normalizedBody: String
    ): Pair<String, IdempotencyRecord?>? {
        if (clientKey.isNullOrBlank()) return null
        val key = clientKey.trim()
        if (key.length > 128) {
            throw ValidationException("Заголовок Idempotency-Key слишком длинный")
        }
        val digest = IdempotencyPort.computeDigest(method, path, normalizedBody)
        val existing = repo.findCommand(actorId, operation, key)
        if (existing != null) {
            if (existing.digest != digest) {
                throw ConflictException(
                    message = "Повтор команды с тем же Idempotency-Key и другим телом запроса",
                    code = "IDEMPOTENCY_CONFLICT"
                )
            }
            return digest to existing
        }
        return digest to null
    }

    inline fun <reified T> readCached(objectMapper: ObjectMapper, json: String): T =
        objectMapper.readValue(json, T::class.java)
}
