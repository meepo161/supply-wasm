package org.example.project.data

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.readReason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.example.project.dto.ErpEventDomain
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.serialization.json.Json
import org.example.project.dto.ApiResponse
import org.example.project.dto.ErpEventDto
import org.example.project.dto.PresenceSnapshotDto

class ErpEventsClient(private val client: HttpClient) {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchOnlineSnapshot(): PresenceSnapshotDto? = try {
        client.get("/api/presence/online").body<ApiResponse<PresenceSnapshotDto>>().data
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        // A failed refresh says nothing about who is online.
        null
    }

    private val checks = Channel<Unit>(Channel.CONFLATED)

    fun requestSync() {
        checks.trySend(Unit)
    }

    private suspend fun versions(): Map<String, String>? = try {
        client.get("/api/erp-events/versions").body<ApiResponse<Map<String, String>>>().data
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        null
    }

    // The first subscriber opens the connection. The last one leaving cancels both jobs.
    private val events = channelFlow {
        val incoming = Channel<ErpEventDto>(Channel.BUFFERED)
        launch {
            socketEvents().collect { event ->
                if (event.action == "SYNC") requestSync()
                incoming.send(event)
            }
        }
        launch {
            while (true) {
                withTimeoutOrNull(10_000L) { versions() }?.let { snapshot ->
                    for (domain in ErpEventDomain.entries) {
                        val version = snapshot[domain.name] ?: continue
                        incoming.send(ErpEventDto(domain, "RECONCILE", version = version))
                    }
                }
                withTimeoutOrNull(15_000L) { checks.receive() }
            }
        }
        val cursor = ErpSyncCursor()
        for (event in incoming) {
            if (cursor.accept(event)) send(event)
        }
    }.shareIn(client, SharingStarted.WhileSubscribed(), replay = 0)

    fun observeEvents(): Flow<ErpEventDto> = events

    fun observeChanges(): Flow<Set<ErpEventDomain>> = channelFlow {
        val pending = Channel<ErpEventDomain>(Channel.UNLIMITED)
        launch { events.collect { pending.send(it.domain) } }
        while (true) {
            val batch = mutableSetOf(pending.receive())
            delay(150L)
            while (true) batch.add(pending.tryReceive().getOrNull() ?: break)
            send(batch.toSet())
        }
    }

    private fun socketEvents(): Flow<ErpEventDto> = channelFlow {
        var backoffMs = 1_500L
        while (!isClosedForSend) {
            var policyClosed = false
            try {
                client.webSocket(urlString = ApiServer.socketUrl + "/api/erp-events/ws") {
                    backoffMs = 1_500L
                    for (frame in incoming) {
                        when (frame) {
                            is Frame.Text -> {
                                val text = frame.data.decodeToString()
                                runCatching { json.decodeFromString(ErpEventDto.serializer(), text) }
                                    .getOrNull()
                                    ?.let { channel.send(it) }
                            }
                            is Frame.Close -> {
                                if (frame.readReason()?.code == CloseReason.Codes.VIOLATED_POLICY.code) {
                                    policyClosed = true
                                }
                            }
                            else -> Unit
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("ErpEventsClient WS reconnect: ${e::class.simpleName}: ${e.message}")
            }
            if (policyClosed) break
            delay(backoffMs)
            backoffMs = (backoffMs * 2).coerceAtMost(15_000L)
        }
    }
}


// A slow HTTP response must never move a domain behind a newer socket event.
internal class ErpSyncCursor {
    private val latest = mutableMapOf<ErpEventDomain, String>()

    fun accept(event: ErpEventDto): Boolean {
        val version = event.version ?: return true
        val previous = latest[event.domain]
        if (previous == version) return false
        if (previous != null && previous.substringBeforeLast(':') == version.substringBeforeLast(':')) {
            val old = previous.substringAfterLast(':').toLongOrNull()
            val next = version.substringAfterLast(':').toLongOrNull()
            if (old != null && next != null && next <= old) return false
        }
        latest[event.domain] = version
        return previous != null || !version.endsWith(":0")
    }
}
