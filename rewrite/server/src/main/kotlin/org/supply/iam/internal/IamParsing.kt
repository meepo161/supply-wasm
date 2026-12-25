package org.supply.iam.internal

import org.supply.platform.error.ValidationException
import java.util.Base64

internal object IamParsing {
    const val DEFAULT_LIMIT = 50
    const val MAX_LIMIT = 200

    fun parseId(raw: String, field: String = "id"): Long {
        val trimmed = raw.trim()
        val parsed = trimmed.toLongOrNull()
        if (parsed == null || parsed <= 0L) {
            throw ValidationException(
                message = "Некорректный идентификатор: $field",
                details = mapOf("field" to field)
            )
        }
        return parsed
    }

    fun parseOptionalId(raw: String?, field: String): Long? {
        if (raw.isNullOrBlank()) return null
        return parseId(raw, field)
    }

    fun parseVersion(raw: String): Long {
        val trimmed = raw.trim()
        val parsed = trimmed.toLongOrNull()
        if (parsed == null || parsed < 0L) {
            throw ValidationException(
                message = "Некорректная версия объекта",
                details = mapOf("field" to "version")
            )
        }
        return parsed
    }

    fun parseOptionalVersion(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        return parseVersion(raw)
    }

    fun validateLimit(limit: Int?): Int {
        if (limit == null) return DEFAULT_LIMIT
        if (limit !in 1..MAX_LIMIT) {
            throw ValidationException(
                message = "Параметр limit должен быть в диапазоне от 1 до $MAX_LIMIT",
                details = mapOf("field" to "limit")
            )
        }
        return limit
    }

    fun encodeCursor(id: Long): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString("id:$id".toByteArray(Charsets.UTF_8))

    fun decodeCursor(cursor: String?): Long? {
        if (cursor.isNullOrBlank()) return null
        return try {
            val decoded = String(Base64.getUrlDecoder().decode(cursor.trim()), Charsets.UTF_8)
            val idPart = decoded.removePrefix("id:")
            val parsed = idPart.toLongOrNull()
            if (decoded.startsWith("id:") && parsed != null && parsed > 0L) {
                parsed
            } else {
                throw ValidationException("Некорректный курсор пагинации", details = mapOf("field" to "cursor"))
            }
        } catch (ex: ValidationException) {
            throw ex
        } catch (_: IllegalArgumentException) {
            throw ValidationException("Некорректный курсор пагинации", details = mapOf("field" to "cursor"))
        }
    }
}
