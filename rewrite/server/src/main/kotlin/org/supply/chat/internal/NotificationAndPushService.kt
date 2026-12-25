package org.supply.chat.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.chat.api.ChatWsEventDto
import org.supply.chat.api.DeletePushSubscriptionRequest
import org.supply.chat.api.DeletePushSubscriptionResponse
import org.supply.chat.api.NotificationDto
import org.supply.chat.api.NotificationPageDto
import org.supply.chat.api.PushDispatchReportDto
import org.supply.chat.api.PushPublicKeyResponse
import org.supply.chat.api.PushSubscriptionRequest
import org.supply.chat.api.PushSubscriptionResponse
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ServiceUnavailableException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Service
class NotificationAndPushService(
    private val dsl: DSLContext,
    private val clock: Clock,
    private val objectMapper: ObjectMapper,
    private val pushTransport: PushTransport,
    private val realtimeEventHub: RealtimeEventHub
) {

    private fun now(): OffsetDateTime = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)

    // --- Internal helper called by ChatService when messages/mentions arrive ---
    @Transactional
    fun createNotification(
        userId: Long,
        type: String,
        entityType: String,
        entityId: Long,
        title: String,
        enqueuePush: Boolean = true
    ): NotificationDto {
        val ts = now()
        val safeTitle = title.take(500).ifBlank { "Новое уведомление" }
        val id = dsl.insertInto(NOTIFICATIONS)
            .set(N_USER_ID, userId)
            .set(N_TYPE, type)
            .set(N_ENTITY_TYPE, entityType)
            .set(N_ENTITY_ID, entityId)
            .set(N_TITLE, safeTitle)
            .set(N_IS_READ, false)
            .set(N_CREATED_AT, ts)
            .returningResult(N_ID)
            .fetchOne()!!
            .value1()!!

        if (enqueuePush) {
            enqueuePushForNotification(id, userId, ts)
        }

        val dto = NotificationDto(
            id = id.toString(),
            userId = userId.toString(),
            type = type,
            entityType = entityType,
            entityId = entityId.toString(),
            title = safeTitle,
            isRead = false,
            createdAt = ChatParsing.formatUtc(ts)!!
        )

        realtimeEventHub.publishNotification(
            userId,
            ChatWsEventDto(
                seq = id.toString(),
                eventId = UUID.randomUUID().toString(),
                type = "NOTIFICATION_CREATED",
                resourceId = id.toString(),
                actorUserId = null,
                version = null,
                occurredAt = dto.createdAt,
                data = mapOf("notification" to dto)
            )
        )
        return dto
    }

    private fun enqueuePushForNotification(notificationId: Long, userId: Long, ts: OffsetDateTime) {
        val subIds = dsl.select(PS_ID)
            .from(PUSH_SUBSCRIPTIONS)
            .where(PS_USER_ID.eq(userId).and(PS_ACTIVE.isTrue))
            .fetch(PS_ID)
        subIds.forEach { subId ->
            dsl.insertInto(PUSH_QUEUE)
                .set(PQ_NOTIFICATION_ID, notificationId)
                .set(PQ_SUBSCRIPTION_ID, subId)
                .set(PQ_STATUS, "PENDING")
                .set(PQ_ATTEMPTS, 0)
                .set(PQ_NEXT_ATTEMPT_AT, ts)
                .set(PQ_CREATED_AT, ts)
                .onConflict(PQ_NOTIFICATION_ID, PQ_SUBSCRIPTION_ID)
                .doNothing()
                .execute()
        }
    }

    // --- F183: GET /api/v1/notifications ---
    @Transactional(readOnly = true)
    fun listNotifications(
        after: Long?,
        before: Long?,
        limit: Int,
        principal: SubjectPrincipal
    ): NotificationPageDto {
        val pageSize = ChatParsing.parseLimit(limit, defaultValue = 50, maxValue = 200)
        var condition = N_USER_ID.eq(principal.userId)
        if (after != null) {
            condition = condition.and(N_ID.gt(after))
        }
        if (before != null) {
            condition = condition.and(N_ID.lt(before))
        }

        val rows = dsl.select(N_ID, N_USER_ID, N_TYPE, N_ENTITY_TYPE, N_ENTITY_ID, N_TITLE, N_IS_READ, N_CREATED_AT)
            .from(NOTIFICATIONS)
            .where(condition)
            .orderBy(N_ID.desc())
            .limit(pageSize + 1)
            .fetch()

        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.take(pageSize) else rows
        val items = pageRows.map { r ->
            NotificationDto(
                id = r.get(N_ID)!!.toString(),
                userId = r.get(N_USER_ID)!!.toString(),
                type = r.get(N_TYPE)!!,
                entityType = r.get(N_ENTITY_TYPE)!!,
                entityId = r.get(N_ENTITY_ID)!!.toString(),
                title = r.get(N_TITLE)!!,
                isRead = r.get(N_IS_READ)!!,
                createdAt = ChatParsing.formatUtc(r.get(N_CREATED_AT))!!
            )
        }

        val unreadCount = dsl.fetchCount(
            NOTIFICATIONS,
            N_USER_ID.eq(principal.userId).and(N_IS_READ.isFalse)
        ).toLong()

        val nextCursor = if (hasMore) items.lastOrNull()?.id else null
        return NotificationPageDto(
            items = items,
            unreadCount = unreadCount,
            nextCursor = nextCursor,
            hasMore = hasMore
        )
    }

    // --- F184: POST /api/v1/notifications/{id}/read ---
    @Transactional
    fun markRead(id: Long, principal: SubjectPrincipal): NotificationDto {
        val updated = dsl.update(NOTIFICATIONS)
            .set(N_IS_READ, true)
            .where(N_ID.eq(id).and(N_USER_ID.eq(principal.userId)))
            .returningResult(N_ID, N_USER_ID, N_TYPE, N_ENTITY_TYPE, N_ENTITY_ID, N_TITLE, N_IS_READ, N_CREATED_AT)
            .fetchOne()
            ?: throw NotFoundException("Уведомление не найдено")

        return NotificationDto(
            id = updated.get(N_ID)!!.toString(),
            userId = updated.get(N_USER_ID)!!.toString(),
            type = updated.get(N_TYPE)!!,
            entityType = updated.get(N_ENTITY_TYPE)!!,
            entityId = updated.get(N_ENTITY_ID)!!.toString(),
            title = updated.get(N_TITLE)!!,
            isRead = updated.get(N_IS_READ)!!,
            createdAt = ChatParsing.formatUtc(updated.get(N_CREATED_AT))!!
        )
    }

    // --- F185: POST /api/v1/notifications/read-all ---
    @Transactional
    fun markAllRead(principal: SubjectPrincipal): Int =
        dsl.update(NOTIFICATIONS)
            .set(N_IS_READ, true)
            .where(N_USER_ID.eq(principal.userId).and(N_IS_READ.isFalse))
            .execute()

    // --- F186 replay helper ---
    @Transactional(readOnly = true)
    fun replayNotificationEvents(afterId: Long, principal: SubjectPrincipal): List<ChatWsEventDto> {
        val rows = dsl.select(N_ID, N_USER_ID, N_TYPE, N_ENTITY_TYPE, N_ENTITY_ID, N_TITLE, N_IS_READ, N_CREATED_AT)
            .from(NOTIFICATIONS)
            .where(N_USER_ID.eq(principal.userId).and(N_ID.gt(afterId)))
            .orderBy(N_ID.asc())
            .limit(200)
            .fetch()

        return rows.map { r ->
            val dto = NotificationDto(
                id = r.get(N_ID)!!.toString(),
                userId = r.get(N_USER_ID)!!.toString(),
                type = r.get(N_TYPE)!!,
                entityType = r.get(N_ENTITY_TYPE)!!,
                entityId = r.get(N_ENTITY_ID)!!.toString(),
                title = r.get(N_TITLE)!!,
                isRead = r.get(N_IS_READ)!!,
                createdAt = ChatParsing.formatUtc(r.get(N_CREATED_AT))!!
            )
            ChatWsEventDto(
                seq = dto.id,
                eventId = "notif-${dto.id}",
                type = "NOTIFICATION_CREATED",
                resourceId = dto.id,
                actorUserId = null,
                version = null,
                occurredAt = dto.createdAt,
                data = mapOf("notification" to dto)
            )
        }
    }

    // --- F272: GET /api/v1/push/public-key ---
    fun getPushPublicKey(): PushPublicKeyResponse =
        PushPublicKeyResponse(
            enabled = pushTransport.isEnabled(),
            publicKey = pushTransport.publicKey()
        )

    // --- F273: POST /api/v1/push/subscriptions ---
    @Transactional
    fun subscribePush(request: PushSubscriptionRequest, principal: SubjectPrincipal): PushSubscriptionResponse {
        if (!pushTransport.isEnabled()) {
            throw ServiceUnavailableException(
                message = "Web Push отключён: ключи VAPID не настроены",
                code = "PUSH_DISABLED"
            )
        }
        val endpoint = request.endpoint.trim()
        val p256dh = request.p256dh.trim()
        val auth = request.auth.trim()
        if (endpoint.isBlank() || p256dh.isBlank() || auth.isBlank()) {
            throw ValidationException("Параметры подписки Web Push не могут быть пустыми")
        }
        val ts = now()

        val id = dsl.insertInto(PUSH_SUBSCRIPTIONS)
            .set(PS_USER_ID, principal.userId)
            .set(PS_ENDPOINT, endpoint)
            .set(PS_P256DH, p256dh)
            .set(PS_AUTH, auth)
            .set(PS_ACTIVE, true)
            .set(PS_FAILED_ATTEMPTS, 0)
            .set(PS_LAST_ERROR, null as String?)
            .set(PS_NEXT_RETRY_AT, null as OffsetDateTime?)
            .set(PS_CREATED_AT, ts)
            .set(PS_UPDATED_AT, ts)
            .onConflict(PS_ENDPOINT)
            .doUpdate()
            .set(PS_USER_ID, principal.userId)
            .set(PS_P256DH, p256dh)
            .set(PS_AUTH, auth)
            .set(PS_ACTIVE, true)
            .set(PS_FAILED_ATTEMPTS, 0)
            .set(PS_LAST_ERROR, null as String?)
            .set(PS_NEXT_RETRY_AT, null as OffsetDateTime?)
            .set(PS_UPDATED_AT, ts)
            .returningResult(PS_ID)
            .fetchOne()!!
            .value1()!!

        return PushSubscriptionResponse(
            id = id.toString(),
            endpoint = endpoint,
            active = true
        )
    }

    // --- F274: DELETE /api/v1/push/subscriptions ---
    @Transactional
    fun unsubscribePush(request: DeletePushSubscriptionRequest, principal: SubjectPrincipal): DeletePushSubscriptionResponse {
        val subId = ChatParsing.parseOptionalId(request.id, "id")
        val endpoint = request.endpoint?.trim()?.takeIf { it.isNotBlank() }
        if (subId == null && endpoint == null) {
            throw ValidationException("Укажите id или endpoint подписки для удаления")
        }

        var condition = PS_USER_ID.eq(principal.userId)
        if (subId != null) {
            condition = condition.and(PS_ID.eq(subId))
        }
        if (endpoint != null) {
            condition = condition.and(PS_ENDPOINT.eq(endpoint))
        }

        val updated = dsl.update(PUSH_SUBSCRIPTIONS)
            .set(PS_ACTIVE, false)
            .set(PS_UPDATED_AT, now())
            .where(condition)
            .execute()

        return DeletePushSubscriptionResponse(deleted = updated > 0)
    }

    // --- B003: Доставка push (обработка очереди с 404/410 disable и 429/5xx retry) ---
    @Transactional
    fun dispatchPendingPush(batchSize: Int = 50, transport: PushTransport = pushTransport): PushDispatchReportDto {
        val ts = now()
        val pending = dsl.select(
            PQ_ID, PQ_NOTIFICATION_ID, PQ_SUBSCRIPTION_ID, PQ_ATTEMPTS,
            N_TYPE, N_ENTITY_TYPE, N_ENTITY_ID,
            PS_ENDPOINT, PS_P256DH, PS_AUTH, PS_ACTIVE
        )
            .from(PUSH_QUEUE)
            .join(NOTIFICATIONS).on(N_ID.eq(PQ_NOTIFICATION_ID))
            .join(PUSH_SUBSCRIPTIONS).on(PS_ID.eq(PQ_SUBSCRIPTION_ID))
            .where(PQ_STATUS.eq("PENDING").and(PQ_NEXT_ATTEMPT_AT.le(ts)))
            .orderBy(PQ_NEXT_ATTEMPT_AT.asc(), PQ_ID.asc())
            .limit(batchSize)
            .forUpdate()
            .of(PUSH_QUEUE)
            .skipLocked()
            .fetch()

        var sent = 0
        var retried = 0
        var disabledGone = 0
        var failed = 0

        for (row in pending) {
            val queueId = row.get(PQ_ID)!!
            val subId = row.get(PQ_SUBSCRIPTION_ID)!!
            val attempts = (row.get(PQ_ATTEMPTS) ?: 0) + 1
            val isActive = row.get(PS_ACTIVE) ?: false
            if (!isActive) {
                dsl.update(PUSH_QUEUE)
                    .set(PQ_STATUS, "GONE")
                    .set(PQ_ATTEMPTS, attempts)
                    .set(PQ_LAST_ERROR, "Subscription inactive")
                    .where(PQ_ID.eq(queueId))
                    .execute()
                disabledGone++
                continue
            }

            // По 09: не помещать конфиденциальную карточку в системное уведомление!
            val safePayload = objectMapper.writeValueAsString(
                mapOf(
                    "type" to row.get(N_TYPE),
                    "entityType" to row.get(N_ENTITY_TYPE),
                    "entityId" to row.get(N_ENTITY_ID)?.toString(),
                    "title" to "Новое уведомление в ERP"
                )
            )

            val result = transport.send(
                endpoint = row.get(PS_ENDPOINT)!!,
                p256dh = row.get(PS_P256DH)!!,
                auth = row.get(PS_AUTH)!!,
                payloadJson = safePayload
            )

            when {
                result.success -> {
                    dsl.update(PUSH_QUEUE)
                        .set(PQ_STATUS, "SENT")
                        .set(PQ_ATTEMPTS, attempts)
                        .set(PQ_LAST_STATUS_CODE, result.statusCode)
                        .set(PQ_LAST_ERROR, null as String?)
                        .set(PQ_SENT_AT, ts)
                        .where(PQ_ID.eq(queueId))
                        .execute()
                    sent++
                }
                result.statusCode == 404 || result.statusCode == 410 -> {
                    dsl.update(PUSH_SUBSCRIPTIONS)
                        .set(PS_ACTIVE, false)
                        .set(PS_LAST_ERROR, result.error ?: "HTTP ${result.statusCode}")
                        .set(PS_FAILED_ATTEMPTS, attempts)
                        .set(PS_UPDATED_AT, ts)
                        .where(PS_ID.eq(subId))
                        .execute()
                    dsl.update(PUSH_QUEUE)
                        .set(PQ_STATUS, "GONE")
                        .set(PQ_ATTEMPTS, attempts)
                        .set(PQ_LAST_STATUS_CODE, result.statusCode)
                        .set(PQ_LAST_ERROR, result.error)
                        .where(PQ_ID.eq(queueId))
                        .execute()
                    disabledGone++
                }
                (result.statusCode == 429 || result.statusCode >= 500) && attempts < MAX_PUSH_ATTEMPTS -> {
                    val backoffSeconds = (30L * (1L shl (attempts - 1))).coerceAtMost(3600L)
                    val nextAttempt = ts.plusSeconds(backoffSeconds)
                    dsl.update(PUSH_SUBSCRIPTIONS)
                        .set(PS_FAILED_ATTEMPTS, attempts)
                        .set(PS_LAST_ERROR, result.error ?: "HTTP ${result.statusCode}")
                        .set(PS_NEXT_RETRY_AT, nextAttempt)
                        .set(PS_UPDATED_AT, ts)
                        .where(PS_ID.eq(subId))
                        .execute()
                    dsl.update(PUSH_QUEUE)
                        .set(PQ_STATUS, "PENDING")
                        .set(PQ_ATTEMPTS, attempts)
                        .set(PQ_LAST_STATUS_CODE, result.statusCode)
                        .set(PQ_LAST_ERROR, result.error)
                        .set(PQ_NEXT_ATTEMPT_AT, nextAttempt)
                        .where(PQ_ID.eq(queueId))
                        .execute()
                    retried++
                }
                else -> {
                    dsl.update(PUSH_QUEUE)
                        .set(PQ_STATUS, "FAILED")
                        .set(PQ_ATTEMPTS, attempts)
                        .set(PQ_LAST_STATUS_CODE, result.statusCode)
                        .set(PQ_LAST_ERROR, result.error)
                        .where(PQ_ID.eq(queueId))
                        .execute()
                    failed++
                }
            }
        }

        return PushDispatchReportDto(
            processed = pending.size,
            sent = sent,
            retried = retried,
            disabledGone = disabledGone,
            failed = failed
        )
    }

    companion object {
        private const val MAX_PUSH_ATTEMPTS = 5

        private val NOTIFICATIONS = DSL.table(DSL.name("platform", "notifications"))
        private val N_ID = DSL.field(DSL.name("platform", "notifications", "id"), Long::class.javaObjectType)
        private val N_USER_ID = DSL.field(DSL.name("platform", "notifications", "user_id"), Long::class.javaObjectType)
        private val N_TYPE = DSL.field(DSL.name("platform", "notifications", "type"), String::class.java)
        private val N_ENTITY_TYPE = DSL.field(DSL.name("platform", "notifications", "entity_type"), String::class.java)
        private val N_ENTITY_ID = DSL.field(DSL.name("platform", "notifications", "entity_id"), Long::class.javaObjectType)
        private val N_TITLE = DSL.field(DSL.name("platform", "notifications", "title"), String::class.java)
        private val N_IS_READ = DSL.field(DSL.name("platform", "notifications", "is_read"), Boolean::class.javaObjectType)
        private val N_CREATED_AT = DSL.field(DSL.name("platform", "notifications", "created_at"), OffsetDateTime::class.java)

        private val PUSH_SUBSCRIPTIONS = DSL.table(DSL.name("chat", "chat_push_subscriptions"))
        private val PS_ID = DSL.field(DSL.name("chat", "chat_push_subscriptions", "id"), Long::class.javaObjectType)
        private val PS_USER_ID = DSL.field(DSL.name("chat", "chat_push_subscriptions", "user_id"), Long::class.javaObjectType)
        private val PS_ENDPOINT = DSL.field(DSL.name("chat", "chat_push_subscriptions", "endpoint"), String::class.java)
        private val PS_P256DH = DSL.field(DSL.name("chat", "chat_push_subscriptions", "p256dh"), String::class.java)
        private val PS_AUTH = DSL.field(DSL.name("chat", "chat_push_subscriptions", "auth"), String::class.java)
        private val PS_ACTIVE = DSL.field(DSL.name("chat", "chat_push_subscriptions", "active"), Boolean::class.javaObjectType)
        private val PS_LAST_ERROR = DSL.field(DSL.name("chat", "chat_push_subscriptions", "last_error"), String::class.java)
        private val PS_FAILED_ATTEMPTS = DSL.field(DSL.name("chat", "chat_push_subscriptions", "failed_attempts"), Int::class.javaObjectType)
        private val PS_NEXT_RETRY_AT = DSL.field(DSL.name("chat", "chat_push_subscriptions", "next_retry_at"), OffsetDateTime::class.java)
        private val PS_CREATED_AT = DSL.field(DSL.name("chat", "chat_push_subscriptions", "created_at"), OffsetDateTime::class.java)
        private val PS_UPDATED_AT = DSL.field(DSL.name("chat", "chat_push_subscriptions", "updated_at"), OffsetDateTime::class.java)

        private val PUSH_QUEUE = DSL.table(DSL.name("chat", "push_delivery_queue"))
        private val PQ_ID = DSL.field(DSL.name("chat", "push_delivery_queue", "id"), Long::class.javaObjectType)
        private val PQ_NOTIFICATION_ID = DSL.field(DSL.name("chat", "push_delivery_queue", "notification_id"), Long::class.javaObjectType)
        private val PQ_SUBSCRIPTION_ID = DSL.field(DSL.name("chat", "push_delivery_queue", "subscription_id"), Long::class.javaObjectType)
        private val PQ_STATUS = DSL.field(DSL.name("chat", "push_delivery_queue", "status"), String::class.java)
        private val PQ_ATTEMPTS = DSL.field(DSL.name("chat", "push_delivery_queue", "attempts"), Int::class.javaObjectType)
        private val PQ_LAST_STATUS_CODE = DSL.field(DSL.name("chat", "push_delivery_queue", "last_status_code"), Int::class.javaObjectType)
        private val PQ_LAST_ERROR = DSL.field(DSL.name("chat", "push_delivery_queue", "last_error"), String::class.java)
        private val PQ_NEXT_ATTEMPT_AT = DSL.field(DSL.name("chat", "push_delivery_queue", "next_attempt_at"), OffsetDateTime::class.java)
        private val PQ_SENT_AT = DSL.field(DSL.name("chat", "push_delivery_queue", "sent_at"), OffsetDateTime::class.java)
        private val PQ_CREATED_AT = DSL.field(DSL.name("chat", "push_delivery_queue", "created_at"), OffsetDateTime::class.java)
    }
}
