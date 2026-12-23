package org.example.project.realtime

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.example.project.dto.ErpEventDomain
import org.example.project.dto.ErpEventDto
import java.util.UUID

class ErpEventBus {

    private val _events = MutableSharedFlow<ErpEventDto>(extraBufferCapacity = 128)
    val events: SharedFlow<ErpEventDto> = _events

    /** User-targeted invalidations are kept separate from the public ERP stream. */
    data class UserEvent(val userId: Long, val event: ErpEventDto)
    private val _userEvents = MutableSharedFlow<UserEvent>(extraBufferCapacity = 256)
    val userEvents: SharedFlow<UserEvent> = _userEvents.asSharedFlow()

    private val bootUuid = UUID.randomUUID().toString()
    private var counter = 0L
    private val versions = mutableMapOf<ErpEventDomain, String>()
    private val userVersions = mutableMapOf<Long, MutableMap<ErpEventDomain, String>>()
    private val personal = setOf(ErpEventDomain.CHAT, ErpEventDomain.NOTIFICATION)

    // Advance the cursor before trying to enqueue. Even a dropped signal is visible to HTTP clients.
    @Synchronized
    fun publish(domain: ErpEventDomain, action: String, entityId: Long? = null) {
        require(domain !in personal)
        val version = "$bootUuid:${++counter}"
        versions[domain] = version
        _events.tryEmit(ErpEventDto(domain, action, entityId, version))
    }

    @Synchronized
    fun publishForUser(userId: Long, domain: ErpEventDomain, action: String) {
        require(domain in personal)
        val version = "$bootUuid:${++counter}"
        userVersions.getOrPut(userId) { mutableMapOf() }[domain] = version
        _userEvents.tryEmit(UserEvent(userId, ErpEventDto(domain, action, version = version)))
    }

    @Synchronized
    fun latestVersions(userId: Long): Map<String, String> =
        ErpEventDomain.entries.associate { domain ->
            val source = if (domain in personal) userVersions[userId] else versions
            domain.name to (source?.get(domain) ?: "$bootUuid:0")
        }
}
