package org.example.project

import io.ktor.client.request.post
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.install
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.example.project.dto.ErpEventDomain
import org.example.project.realtime.ErpEventBus
import org.example.project.realtime.ErpMutationEventPlugin
import org.example.project.realtime.respondCommand
import org.junit.Test
import kotlin.test.assertEquals

class ErpMutationEventPluginTest {
    @Test
    fun `versions advance without subscribers and remain scoped across domain changes`() {
        val bus = ErpEventBus()
        val baseline = bus.latestVersions(7)
        assertEquals(ErpEventDomain.entries.map { it.name }.toSet(), baseline.keys)
        bus.publishForUser(7, ErpEventDomain.CHAT, "INVALIDATED")
        val chat = bus.latestVersions(7)
        kotlin.test.assertNotEquals(baseline["CHAT"], chat["CHAT"])
        assertEquals(baseline, bus.latestVersions(8))
        bus.publish(ErpEventDomain.PROJECT, "PATCH", 42)
        val project = bus.latestVersions(7)
        kotlin.test.assertNotEquals(chat["PROJECT"], project["PROJECT"])
        assertEquals(project["PROJECT"], bus.latestVersions(8)["PROJECT"])
        assertEquals(chat["CHAT"], project["CHAT"])
        kotlin.test.assertFailsWith<IllegalArgumentException> { bus.publish(ErpEventDomain.CHAT, "INVALIDATED") }
    }

    @Test
    fun `project child routes and procurement publish invalidations`() = testApplication {
        val bus = ErpEventBus()
        application {
            install(ErpMutationEventPlugin) { this.bus = bus }
            routing {
                post("/api/{domain}/{id}") {
                    call.respondCommand(HttpStatusCode.OK, "{}", replayed = false)
                }
            }
        }
        for ((path, domain) in listOf(
            "project-stages" to "PROJECT", "project-risks" to "PROJECT",
            "project-milestones" to "PROJECT", "procurement" to "SUPPLIER", "crm" to "SUPPLIER",
            "document-templates" to "DOCUMENT", "admin" to "ADMIN"
        )) {
            val before = bus.latestVersions(7)[domain]
            assertEquals(HttpStatusCode.OK, client.post("/api/$path/42").status)
            kotlin.test.assertNotEquals(before, bus.latestVersions(7)[domain], path)
        }
    }


    @Test
    fun `replayed idempotent command does not publish duplicate realtime event`() = testApplication {
        val bus = ErpEventBus()
        val received = mutableListOf<Pair<ErpEventDomain, Long?>>()

        application {
            install(ErpMutationEventPlugin) {
                this.bus = bus
            }
            routing {
                post("/api/wms/write-offs/{id}/post") {
                    val replay = call.request.queryParameters["replay"] == "true"
                    call.respondCommand(HttpStatusCode.OK, """{"success":true,"data":{}}""", replayed = replay)
                }
            }
        }

        coroutineScope {
            val collector = launch {
                withTimeout(2_000) {
                    bus.events.take(2).toList().forEach { event ->
                        received += event.domain to event.entityId
                    }
                }
            }

            // First call publishes event (entityId = 42)
            val first = client.post("/api/wms/write-offs/42/post")
            assertEquals(HttpStatusCode.OK, first.status)

            // Replay call must NOT publish event
            val replay = client.post("/api/wms/write-offs/42/post?replay=true")
            assertEquals(HttpStatusCode.OK, replay.status)

            // Distinct mutation publishes second event (entityId = 99)
            val second = client.post("/api/wms/write-offs/99/post")
            assertEquals(HttpStatusCode.OK, second.status)

            collector.join()
        }
        assertEquals(
            listOf<Pair<ErpEventDomain, Long?>>(ErpEventDomain.WMS to 42L, ErpEventDomain.WMS to 99L),
            received
        )
    }
}
