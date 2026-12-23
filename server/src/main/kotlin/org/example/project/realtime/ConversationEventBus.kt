package org.example.project.realtime

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import org.example.project.dto.ConversationMessageDto
import org.example.project.dto.ErpEventDomain
import org.example.project.repository.ConversationRepository

class ConversationEventBus(
    private val erpEventBus: ErpEventBus? = null,
    private val repository: ConversationRepository? = null
) {

    data class Event(
        val eventId: Long?,
        val category: String,
        val type: String,
        val conversationId: Long,
        val messageId: Long? = null,
        val actorUserId: Long? = null,
        val fullName: String? = null,
        val lastReadMessageId: Long? = null,
        val message: ConversationMessageDto? = null
    )

    private val eventsFlow = MutableSharedFlow<Event>(extraBufferCapacity = 64)

    val events: SharedFlow<Event> = eventsFlow

    suspend fun publish(message: ConversationMessageDto, eventId: Long, type: String = "MESSAGE") {
        publishEvent(
            Event(
                eventId = eventId,
                category = if (type == "MESSAGE" || type == "EDITED" || type == "REVOKED") {
                    "CONVERSATION_MESSAGE"
                } else type,
                type = type,
                conversationId = message.conversationId,
                messageId = message.id,
                message = message
            )
        )
    }

    suspend fun publishEvent(event: Event) {
        eventsFlow.emit(event)
        invalidate(event)
    }

    fun publishConversationChanged(conversationId: Long, actorUserId: Long) {
        val bus = erpEventBus ?: return
        val row = repository?.findById(conversationId)
        val recipients = when {
            repository == null || row == null -> emptyList()
            row.kind == "PROJECT" -> repository.listProjectRecipientIds(requireNotNull(row.projectId), actorUserId)
            else -> repository.listParticipantIds(conversationId, actorUserId)
        }
        for (userId in recipients + actorUserId) {
            bus.publishForUser(userId, ErpEventDomain.CHAT, "INVALIDATED")
        }
    }

    private fun invalidate(event: Event) {
        if (event.type == "READ" || event.type == "TYPING") return
        val actor = event.actorUserId ?: event.message?.author?.userId ?: return
        publishConversationChanged(event.conversationId, actor)
    }
}
