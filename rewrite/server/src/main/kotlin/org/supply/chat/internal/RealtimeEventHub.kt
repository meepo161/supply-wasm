package org.supply.chat.internal

import org.springframework.stereotype.Component
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import org.supply.chat.api.ChatWsEventDto
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong

/**
 * In-process realtime event hub для доставки событий по SSE/WS-совместимым каналам:
 * - F081: task chat events
 * - F113: conversation events
 * - F142: erp events
 * - F186: notification events
 *
 * Гарантирует:
 * - monotonic eventId/seq в рамках канала
 * - восстановление пропусков через replay из БД (task_chat_event_log / conversation_event_log / notifications)
 * - безопасную отписку при разрыве или отзыве доступа
 */
@Component
class RealtimeEventHub {

    private val erpSeq = AtomicLong(0L)
    private val erpHistory = CopyOnWriteArrayList<ChatWsEventDto>()

    private val taskSubscribers = ConcurrentHashMap<Long, CopyOnWriteArrayList<Subscriber>>()
    private val conversationSubscribers = ConcurrentHashMap<Long, CopyOnWriteArrayList<Subscriber>>()
    private val notificationSubscribers = ConcurrentHashMap<Long, CopyOnWriteArrayList<Subscriber>>()
    private val erpSubscribers = CopyOnWriteArrayList<Subscriber>()

    data class Subscriber(
        val userId: Long,
        val emitter: SseEmitter
    )

    fun subscribeTask(taskId: Long, userId: Long): SseEmitter {
        val emitter = SseEmitter(DEFAULT_TIMEOUT_MS)
        val sub = Subscriber(userId, emitter)
        val list = taskSubscribers.computeIfAbsent(taskId) { CopyOnWriteArrayList() }
        list.add(sub)
        val cleanup = { list.remove(sub); Unit }
        emitter.onCompletion(cleanup)
        emitter.onTimeout(cleanup)
        emitter.onError { cleanup() }
        return emitter
    }

    fun subscribeConversation(conversationId: Long, userId: Long): SseEmitter {
        val emitter = SseEmitter(DEFAULT_TIMEOUT_MS)
        val sub = Subscriber(userId, emitter)
        val list = conversationSubscribers.computeIfAbsent(conversationId) { CopyOnWriteArrayList() }
        list.add(sub)
        val cleanup = { list.remove(sub); Unit }
        emitter.onCompletion(cleanup)
        emitter.onTimeout(cleanup)
        emitter.onError { cleanup() }
        return emitter
    }

    fun subscribeNotifications(userId: Long): SseEmitter {
        val emitter = SseEmitter(DEFAULT_TIMEOUT_MS)
        val sub = Subscriber(userId, emitter)
        val list = notificationSubscribers.computeIfAbsent(userId) { CopyOnWriteArrayList() }
        list.add(sub)
        val cleanup = { list.remove(sub); Unit }
        emitter.onCompletion(cleanup)
        emitter.onTimeout(cleanup)
        emitter.onError { cleanup() }
        return emitter
    }

    fun subscribeErpEvents(userId: Long): SseEmitter {
        val emitter = SseEmitter(DEFAULT_TIMEOUT_MS)
        val sub = Subscriber(userId, emitter)
        erpSubscribers.add(sub)
        val cleanup = { erpSubscribers.remove(sub); Unit }
        emitter.onCompletion(cleanup)
        emitter.onTimeout(cleanup)
        emitter.onError { cleanup() }
        return emitter
    }

    fun publishTaskEvent(taskId: Long, event: ChatWsEventDto) {
        sendToAll(taskSubscribers[taskId], event)
        recordErpEvent(event)
    }

    fun publishConversationEvent(conversationId: Long, event: ChatWsEventDto) {
        sendToAll(conversationSubscribers[conversationId], event)
        recordErpEvent(event)
    }

    fun publishNotification(userId: Long, event: ChatWsEventDto) {
        sendToAll(notificationSubscribers[userId], event)
    }

    fun publishErpEvent(event: ChatWsEventDto) {
        recordErpEvent(event)
    }

    fun revokeConversationUser(conversationId: Long, userId: Long) {
        val list = conversationSubscribers[conversationId] ?: return
        val toClose = list.filter { it.userId == userId }
        toClose.forEach { sub ->
            list.remove(sub)
            runCatching { sub.emitter.complete() }
        }
    }

    fun replayErpEvents(afterSeq: Long): List<ChatWsEventDto> =
        erpHistory.filter { (it.seq.toLongOrNull() ?: 0L) > afterSeq }

    fun nextErpSeq(): Long = erpSeq.incrementAndGet()

    private fun recordErpEvent(event: ChatWsEventDto) {
        val seqNum = erpSeq.incrementAndGet()
        val wrapped = event.copy(seq = seqNum.toString())
        erpHistory.add(wrapped)
        while (erpHistory.size > MAX_ERP_HISTORY) {
            erpHistory.removeAt(0)
        }
        sendToAll(erpSubscribers, wrapped)
    }

    private fun sendToAll(subscribers: CopyOnWriteArrayList<Subscriber>?, event: ChatWsEventDto) {
        if (subscribers.isNullOrEmpty()) return
        subscribers.forEach { sub ->
            try {
                sub.emitter.send(
                    SseEmitter.event()
                        .id(event.eventId)
                        .name(event.type)
                        .data(event)
                )
            } catch (_: Exception) {
                subscribers.remove(sub)
            }
        }
    }

    companion object {
        private const val DEFAULT_TIMEOUT_MS = 30 * 60 * 1000L
        private const val MAX_ERP_HISTORY = 500
    }
}
