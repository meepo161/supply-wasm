package org.supply.planning.internal

import org.supply.platform.error.ValidationException
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.Base64
import java.util.HexFormat

/**
 * Opaque cursor codec for planning list endpoints (docs/rewrite/09 §Нормативный контракт v1).
 * Cursor binds last seen id to sort key and filter hash to prevent cross-query cursor reuse.
 */
data class PlanningCursor(
    val lastId: Long,
    val sort: String,
    val filterHash: String
)

object PlanningCursorCodec {

    private const val DEFAULT_LIMIT = 50
    private const val MAX_LIMIT = 200

    fun normalizeLimit(limit: Int?): Int {
        if (limit == null) return DEFAULT_LIMIT
        if (limit < 1 || limit > MAX_LIMIT) {
            throw ValidationException("Параметр limit должен быть в диапазоне от 1 до $MAX_LIMIT")
        }
        return limit
    }

    fun filterHash(vararg parts: String?): String {
        val md = MessageDigest.getInstance("SHA-256")
        val raw = parts.joinToString("\u001f") { it ?: "" }
        return HexFormat.of().formatHex(md.digest(raw.toByteArray(StandardCharsets.UTF_8))).take(16)
    }

    fun encode(lastId: Long, sort: String, filterHash: String): String {
        val raw = "$lastId|$sort|$filterHash"
        return Base64.getUrlEncoder().withoutPadding().encodeToString(raw.toByteArray(StandardCharsets.UTF_8))
    }

    fun decode(cursor: String, expectedSort: String, expectedFilterHash: String): PlanningCursor {
        val decoded = try {
            String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8)
        } catch (_: IllegalArgumentException) {
            throw ValidationException("Некорректный курсор пагинации", code = "INVALID_CURSOR")
        }
        val parts = decoded.split('|')
        if (parts.size != 3) {
            throw ValidationException("Некорректный формат курсора пагинации", code = "INVALID_CURSOR")
        }
        val id = parts[0].toLongOrNull()
            ?: throw ValidationException("Некорректный идентификатор в курсоре", code = "INVALID_CURSOR")
        if (parts[1] != expectedSort || parts[2] != expectedFilterHash) {
            throw ValidationException("Курсор не соответствует текущим фильтрам или сортировке", code = "INVALID_CURSOR")
        }
        return PlanningCursor(lastId = id, sort = parts[1], filterHash = parts[2])
    }
}
