package org.supply.chat.internal

import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Component

data class PushDeliveryResult(
    val statusCode: Int,
    val success: Boolean,
    val error: String? = null
)

interface PushTransport {
    fun isEnabled(): Boolean
    fun publicKey(): String?
    fun send(endpoint: String, p256dh: String, auth: String, payloadJson: String): PushDeliveryResult
}

/**
 * Безопасный транспорт Web Push по умолчанию:
 * если ключи VAPID не сконфигурированы, возвращает enabled=false (F272/F273 -> 503 PUSH_DISABLED).
 * Для тестов и локального прогона допускается замена на записывающий адаптер (docs/rewrite/12).
 */
@Component
class VapidPushTransport(
    @Value("\${supply.push.vapid-public-key:}") private val vapidPublicKey: String,
    @Value("\${supply.push.vapid-private-key:}") private val vapidPrivateKey: String
) : PushTransport {

    override fun isEnabled(): Boolean =
        vapidPublicKey.isNotBlank() && vapidPrivateKey.isNotBlank()

    override fun publicKey(): String? =
        vapidPublicKey.takeIf { isEnabled() }

    override fun send(endpoint: String, p256dh: String, auth: String, payloadJson: String): PushDeliveryResult {
        if (!isEnabled()) {
            return PushDeliveryResult(statusCode = 503, success = false, error = "VAPID is not configured")
        }
        // Реальная криптографическая отправка Web Push (RFC 8291/8292) подключается на этапе эксплуатации.
        return PushDeliveryResult(statusCode = 503, success = false, error = "HTTP Web Push sender not wired")
    }
}
