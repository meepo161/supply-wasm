package org.supply.chat.internal

import org.supply.platform.error.ValidationException
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

internal object ChatParsing {
    private val MENTION_REGEX = Regex("@([a-zA-Z0-9._-]{2,64})")

    fun parseId(raw: String?, fieldName: String): Long {
        val trimmed = raw?.trim().orEmpty()
        val parsed = trimmed.toLongOrNull()
        if (parsed == null || parsed <= 0L) {
            throw ValidationException(
                message = "Некорректный идентификатор: $fieldName",
                details = mapOf("field" to fieldName)
            )
        }
        return parsed
    }

    fun parseOptionalId(raw: String?, fieldName: String): Long? {
        if (raw.isNullOrBlank()) return null
        return parseId(raw, fieldName)
    }

    fun parseOptionalVersion(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val parsed = raw.trim().toLongOrNull()
        if (parsed == null || parsed < 0L) {
            throw ValidationException("Некорректная версия документа", details = mapOf("field" to "version"))
        }
        return parsed
    }

    fun parseLimit(raw: Int, defaultValue: Int = 50, maxValue: Int = 200): Int =
        when {
            raw <= 0 -> defaultValue
            raw > maxValue -> maxValue
            else -> raw
        }

    fun formatUtc(ts: OffsetDateTime?): String? =
        ts?.withOffsetSameInstant(ZoneOffset.UTC)?.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            ?.replace("+00:00", "Z")

    fun parseUtc(raw: String, fieldName: String): OffsetDateTime =
        try {
            OffsetDateTime.parse(raw.trim()).withOffsetSameInstant(ZoneOffset.UTC)
        } catch (_: Exception) {
            throw ValidationException(
                message = "Некорректная дата/время UTC: $fieldName",
                details = mapOf("field" to fieldName)
            )
        }

    fun extractMentionLogins(content: String): Set<String> =
        MENTION_REGEX.findAll(content)
            .map { it.groupValues[1].lowercase() }
            .toSet()

    fun buildSnippet(content: String, query: String, maxLen: Int = 140): String {
        val clean = content.replace('\n', ' ').trim()
        if (clean.length <= maxLen) return clean
        val idx = clean.lowercase().indexOf(query.lowercase())
        if (idx < 0) return clean.take(maxLen) + "…"
        val start = (idx - 35).coerceAtLeast(0)
        val end = (idx + query.length + 65).coerceAtMost(clean.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < clean.length) "…" else ""
        return prefix + clean.substring(start, end) + suffix
    }

    fun directKey(userA: Long, userB: Long): String {
        val min = minOf(userA, userB)
        val max = maxOf(userA, userB)
        return "direct:$min:$max"
    }

    fun savedKey(userId: Long): String = "saved:$userId"
}
