package org.example.project.realtime

import org.example.project.dto.ErpEventDomain

/** A zero count keeps the user visible during a brief WebSocket reconnect. */
object PresenceRegistry {
    private class Session(var count: Int = 1)
    private val sessions = mutableMapOf<Long, Session>()

    @Synchronized
    fun connect(userId: Long, eventBus: ErpEventBus? = null) {
        val previous = sessions[userId]
        if (previous == null || previous.count == 0) {
            sessions[userId] = Session()
            if (previous == null) eventBus?.publish(ErpEventDomain.PRESENCE, "ONLINE", userId)
        } else {
            previous.count++
        }
    }

    fun disconnect(
        userId: Long,
        eventBus: ErpEventBus? = null,
        scheduleOffline: (() -> Unit) -> Unit = { it() }
    ) {
        val last = synchronized(this) {
            val current = sessions[userId] ?: return
            if (current.count == 0 || --current.count > 0) return
            current
        }
        scheduleOffline {
            synchronized(this) {
                // A new connection replaces the session, invalidating the old timer.
                if (sessions[userId] === last) {
                    sessions.remove(userId)
                    eventBus?.publish(ErpEventDomain.PRESENCE, "OFFLINE", userId)
                }
            }
        }
    }

    @Synchronized
    fun onlineUserIds(): List<Long> = sessions.keys.sorted()
}
