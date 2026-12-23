package org.example.project.realtime

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.flow.onSubscription
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.example.project.dto.ApiResponse
import org.example.project.dto.ErpEventDomain
import org.example.project.dto.ErpEventDto
import org.example.project.dto.OnlineUserDto
import org.example.project.dto.PresenceSnapshotDto
import org.example.project.plugins.RequireAuthPlugin
import org.example.project.plugins.currentUser
import org.example.project.repository.UserRepository
import org.example.project.service.SessionService
import java.util.*

fun Route.erpEventWebSocketRoutes(
    sessionService: SessionService,
    erpEventBus: ErpEventBus,
    cookieName: String,
    allowedOrigins: List<String>,
    userRepository: UserRepository? = null
) {
    val json = Json { encodeDefaults = true }

    route("/api/presence") {
        install(RequireAuthPlugin) {}
        get("/online") {
            val onlineIds = PresenceRegistry.onlineUserIds()
            val onlineUsers = if (userRepository != null && onlineIds.isNotEmpty()) {
                val idSet = onlineIds.toSet()
                userRepository.listActive()
                    .filter { it.id in idSet }
                    .sortedBy { it.fullName.lowercase() }
                    .map { OnlineUserDto(id = it.id, login = it.login, fullName = it.fullName) }
            } else {
                emptyList()
            }
            call.respond(HttpStatusCode.OK, ApiResponse.success(PresenceSnapshotDto(onlineIds, onlineUsers)))
        }
    }

    route("/api/erp-events") {
        install(org.example.project.plugins.RequireAuthPlugin) {}

        get("/versions") {
            call.respond(HttpStatusCode.OK, ApiResponse.success(erpEventBus.latestVersions(call.currentUser().userId)))
        }

        install(ErpWsHandshakeGuard) {
            isAllowed = { call ->
                isErpHandshakeAllowed(call, sessionService, cookieName, allowedOrigins)
            }
        }

        webSocket("/ws") {
            val refused = CloseReason(CloseReason.Codes.VIOLATED_POLICY.code, "")
            val token = call.request.cookies[cookieName]
                ?.let { runCatching { UUID.fromString(it) }.getOrNull() }
            val user = token?.let { sessionService.validateSession(it) }
            if (token == null || user == null) {
                close(refused)
                return@webSocket
            }

            PresenceRegistry.connect(user.userId, erpEventBus)
            val sendLock = Mutex()
            val subscribed = CompletableDeferred<Unit>()
            val liveJob = launch {
                erpEventBus.events
                    .onSubscription { subscribed.complete(Unit) }
                    .collect { event ->
                        if (sessionService.validateSession(token) == null) {
                            close(refused)
                            throw CancellationException("erp events session revoked")
                        }
                        sendLock.withLock {
                            outgoing.send(Frame.Text(json.encodeToString(event)))
                        }
                    }
            }
            val userLiveJob = launch {
                erpEventBus.userEvents.collect { userEvent ->
                    if (userEvent.userId != user.userId) return@collect
                    sendLock.withLock {
                        outgoing.send(Frame.Text(json.encodeToString(userEvent.event)))
                    }
                }
            }

            try {
                subscribed.await()
                // Our own ONLINE event preceded the subscription. Refresh on every handshake.
                sendLock.withLock {
                    outgoing.send(Frame.Text(json.encodeToString(ErpEventDto(ErpEventDomain.PRESENCE, "SYNC"))))
                }
                incoming.consumeEach { }
            } finally {
                liveJob.cancel()
                userLiveJob.cancel()
                PresenceRegistry.disconnect(user.userId, erpEventBus) { expire ->
                    call.application.launch {
                        delay(10_000L)
                        expire()
                    }
                }
            }
        }
    }
}

private class ErpWsHandshakeGuardConfig {
    lateinit var isAllowed: (ApplicationCall) -> Boolean
}

private val ErpWsHandshakeGuard = createRouteScopedPlugin(
    "ErpWsHandshakeGuard",
    ::ErpWsHandshakeGuardConfig
) {
    val isAllowed = pluginConfig.isAllowed
    onCall { call ->
        if (!isAllowed(call)) {
            call.response.status(io.ktor.http.HttpStatusCode.Forbidden)
            return@onCall
        }
    }
}

private fun isErpHandshakeAllowed(
    call: ApplicationCall,
    sessionService: SessionService,
    cookieName: String,
    allowedOrigins: List<String>
): Boolean {
    val origin = call.request.headers[HttpHeaders.Origin]?.trim()
    if (!origin.isNullOrEmpty() && origin !in allowedOrigins) {
        return false
    }
    val token = call.request.cookies[cookieName]
        ?.let { runCatching { UUID.fromString(it) }.getOrNull() }
        ?: return false
    return sessionService.validateSession(token) != null
}
