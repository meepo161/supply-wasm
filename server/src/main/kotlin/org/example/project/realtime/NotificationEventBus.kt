package org.example.project.realtime

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import org.example.project.dto.NotificationDto

class NotificationEventBus(private val erpEventBus: ErpEventBus? = null) {

    data class Event(val recipientId: Long, val notification: NotificationDto)

    private val events = MutableSharedFlow<Event>(extraBufferCapacity = 64)

    val notifications: SharedFlow<Event> = events

    fun publish(event: Event) {
        events.tryEmit(event)
        // ERP invalidation carries only the recipient and opaque version; the
        // notification body remains on the notification stream.
        erpEventBus?.publishForUser(event.recipientId, org.example.project.dto.ErpEventDomain.NOTIFICATION, "INVALIDATED")
    }

    fun publishAll(created: List<Event>) {
        created.forEach { publish(it) }
    }
}
