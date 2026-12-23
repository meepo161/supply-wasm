package org.example.project.realtime

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.example.project.dto.ErpEventDomain
import org.example.project.dto.ErpEventDto
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class ErpEventBus {

    private val _events = MutableSharedFlow<ErpEventDto>(extraBufferCapacity = 128)
    val events: SharedFlow<ErpEventDto> = _events

    /** User-targeted invalidations are kept separate from the public ERP stream. */
    data class UserEvent(val userId: Long, val event: ErpEventDto)
    private val _userEvents = MutableSharedFlow<UserEvent>(extraBufferCapacity = 256)
    val userEvents: SharedFlow<UserEvent> = _userEvents.asSharedFlow()

    private val bootUuid = UUID.randomUUID().toString()
    private val counter = AtomicLong(0)
    private val versions = ConcurrentHashMap<ErpEventDomain, String>().apply {
        ErpEventDomain.values().forEach { put(it, "$bootUuid:0") }
    }
    private val userVersions = ConcurrentHashMap<Long, ConcurrentHashMap<ErpEventDomain, String>>()

    fun publish(domain: ErpEventDomain, action: String, entityId: Long? = null) {
        val event = event(domain, action, entityId)
        _events.tryEmit(event)
    }

    fun publishForUser(userId: Long, domain: ErpEventDomain, action: String, entityId: Long? = null) {
        val event = event(domain, action, entityId)
        userVersions.computeIfAbsent(userId) {
            ConcurrentHashMap<ErpEventDomain, String>().apply {
                ErpEventDomain.values().forEach { put(it, "$bootUuid:0") }
            }
        }[domain] = event.version ?: (versions[domain] ?: "$bootUuid:0")
        _userEvents.tryEmit(UserEvent(userId, event))
    }

    fun latestVersions(userId: Long? = null): Map<String, String> {
        val scoped = userId?.let { userVersions[it] }
        return ErpEventDomain.values().associate {
            // CHAT and NOTIFICATION are intentionally scoped; ERP domains are
            // shared and safe to expose as opaque cursors.
            val value = if (it.name == "CHAT" || it.name == "NOTIFICATION") {
                scoped?.get(it) ?: "$bootUuid:0"
            } else versions[it] ?: "$bootUuid:0"
            it.name to value
        }
    }

    private fun event(domain: ErpEventDomain, action: String, entityId: Long?): ErpEventDto {
        val version = "$bootUuid:${counter.incrementAndGet()}"
        versions[domain] = version
        return ErpEventDto(domain = domain, action = action, entityId = entityId, version = version)
    }
}
