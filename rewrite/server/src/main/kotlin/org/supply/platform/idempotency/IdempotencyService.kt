package org.supply.platform.idempotency

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.HexFormat

/**
 * P3 idempotency contract for mutating commands (docs/rewrite/09 §Нормативный контракт v1, 06 §platform.command).
 * Full PostgreSQL persistence into platform.command will be wired as domain commands land.
 */
data class IdempotencyRecord(
    val actorId: Long,
    val operation: String,
    val clientKey: String,
    val digest: String,
    val status: Int,
    val resultJson: String
)

interface IdempotencyPort {
    fun find(actorId: Long, operation: String, clientKey: String): IdempotencyRecord?
    fun save(record: IdempotencyRecord)

    companion object {
        fun computeDigest(method: String, path: String, normalizedBody: String): String {
            val md = MessageDigest.getInstance("SHA-256")
            val input = "$method\n$path\n$normalizedBody".toByteArray(StandardCharsets.UTF_8)
            return HexFormat.of().formatHex(md.digest(input))
        }
    }
}
