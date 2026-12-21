package org.example.project

import com.typesafe.config.ConfigFactory
import io.ktor.client.HttpClient
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.config.HoconApplicationConfig
import io.ktor.server.testing.*
import io.ktor.websocket.Frame
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.serializer
import org.example.project.dto.*
import org.junit.AfterClass
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import kotlin.test.*

class ConversationMessengerContractTest {

    @Before
    fun reset() {
        TestDatabase.reset()
    }

    @Test
    fun `pin and unpin return pinned list publish websocket event check access and validate message`() = testApp {
        val admin = jsonClient()
        ensureAdmin(admin)
        val owner = createUser(admin, "pinowner", "Pin Owner")
        val member = createUser(admin, "pinmember", "Pin Member")
        val stranger = createUser(admin, "pinstranger", "Pin Stranger")

        val ownerClient = login("pinowner")
        val memberClient = login("pinmember")
        val strangerClient = login("pinstranger")

        val channel = ownerClient.post("/api/conversations") {
            jsonBody(CreateConversationRequest(ConversationKind.CHANNEL, title = "News", memberIds = listOf(member.id)))
        }.bodyAs<ApiResponse<ConversationDto>>().data!!

        val msg = ownerClient.post("/api/conversations/${channel.id}/messages") {
            jsonBody(SendChatMessageRequest("Important announcement", "pin-msg-1"))
        }.bodyAs<ApiResponse<ConversationMessageDto>>().data!!

        // Non-admin channel member cannot pin/unpin, stranger cannot pin/unpin
        assertEquals(HttpStatusCode.Forbidden, memberClient.post("/api/conversations/${channel.id}/messages/${msg.id}/pin").status)
        assertEquals(HttpStatusCode.Forbidden, strangerClient.post("/api/conversations/${channel.id}/messages/${msg.id}/pin").status)

        // Unpin of non-existent message returns 404 (not 500)
        assertEquals(HttpStatusCode.NotFound, ownerClient.delete("/api/conversations/${channel.id}/messages/999999/pin").status)

        memberClient.webSocket("/api/conversations/${channel.id}/ws") {
            val initial = receiveEnvelope()
            assertEquals("MESSAGE", initial.getValue("type").jsonPrimitive.content)

            val pinRes = ownerClient.post("/api/conversations/${channel.id}/messages/${msg.id}/pin")
            assertEquals(HttpStatusCode.OK, pinRes.status, pinRes.bodyAsText())
            val pins = pinRes.bodyAs<ApiResponse<List<PinnedMessageDto>>>().data!!
            assertEquals(listOf(msg.id), pins.map { it.messageId })
            assertEquals("Important announcement", pins.single().contentPreview)

            val pinWs = receiveEnvelope()
            assertEquals("CONVERSATION_MESSAGE", pinWs.getValue("category").jsonPrimitive.content)
            assertEquals("EDITED", pinWs.getValue("type").jsonPrimitive.content)
            val pinWsMsg = json.decodeFromJsonElement(ConversationMessageDto.serializer(), pinWs.getValue("message"))
            assertTrue(pinWsMsg.isPinned)

            val unpinRes = ownerClient.delete("/api/conversations/${channel.id}/messages/${msg.id}/pin")
            assertEquals(HttpStatusCode.OK, unpinRes.status, unpinRes.bodyAsText())
            assertTrue(unpinRes.bodyAs<ApiResponse<List<PinnedMessageDto>>>().data!!.isEmpty())

            val unpinWs = receiveEnvelope()
            assertEquals("CONVERSATION_MESSAGE", unpinWs.getValue("category").jsonPrimitive.content)
            assertEquals("EDITED", unpinWs.getValue("type").jsonPrimitive.content)
            val unpinWsMsg = json.decodeFromJsonElement(ConversationMessageDto.serializer(), unpinWs.getValue("message"))
            assertFalse(unpinWsMsg.isPinned)
        }
    }

    @Test
    fun `threads work across direct group channel and project update count are idempotent and emit websocket event`() = testApp {
        val admin = jsonClient()
        val adminUser = ensureAdmin(admin)
        val userA = createUser(admin, "thra", "Thread Alpha")
        val userB = createUser(admin, "thrb", "Thread Beta")
        val clientA = login("thra")
        val clientB = login("thrb")

        val direct = clientA.post("/api/conversations") {
            jsonBody(CreateConversationRequest(ConversationKind.DIRECT, memberIds = listOf(userB.id)))
        }.bodyAs<ApiResponse<ConversationDto>>().data!!
        val group = clientA.post("/api/conversations") {
            jsonBody(CreateConversationRequest(ConversationKind.GROUP, title = "Thread Group", memberIds = listOf(userB.id)))
        }.bodyAs<ApiResponse<ConversationDto>>().data!!
        val channel = clientA.post("/api/conversations") {
            jsonBody(CreateConversationRequest(ConversationKind.CHANNEL, title = "Thread Channel", memberIds = listOf(userB.id)))
        }.bodyAs<ApiResponse<ConversationDto>>().data!!
        val project = admin.post("/api/projects") {
            jsonBody(CreateProjectRequest(name = "Thread Project", projectType = ProjectType.ORDER_DEVELOPMENT, ownerId = userA.id))
        }.bodyAs<ApiResponse<ProjectDto>>().data!!
        assertEquals(HttpStatusCode.OK, admin.post("/api/projects/${project.id}/members") {
            jsonBody(AddProjectMemberRequest(userB.id))
        }.status)
        val projectChat = clientA.post("/api/projects/${project.id}/chat")
            .bodyAs<ApiResponse<ConversationDto>>().data!!

        for (conv in listOf(direct, group, channel, projectChat)) {
            val root = clientA.post("/api/conversations/${conv.id}/messages") {
                jsonBody(SendChatMessageRequest("Root ${conv.kind}", "thr-root-${conv.id}"))
            }.bodyAs<ApiResponse<ConversationMessageDto>>().data!!

            clientB.webSocket("/api/conversations/${conv.id}/ws") {
                assertEquals("MESSAGE", receiveEnvelope().getValue("type").jsonPrimitive.content)

                val replyRes = clientB.post("/api/conversations/${conv.id}/messages/${root.id}/thread") {
                    jsonBody(SendChatMessageRequest("Reply 1", "thr-rep-${conv.id}"))
                }
                assertEquals(HttpStatusCode.Created, replyRes.status, replyRes.bodyAsText())
                val reply = replyRes.bodyAs<ApiResponse<ConversationMessageDto>>().data!!
                assertEquals(root.id, reply.threadRootId)

                // Idempotent retry returns same reply without crashing
                val retryRes = clientB.post("/api/conversations/${conv.id}/messages/${root.id}/thread") {
                    jsonBody(SendChatMessageRequest("Reply 1", "thr-rep-${conv.id}"))
                }
                assertEquals(HttpStatusCode.Created, retryRes.status, retryRes.bodyAsText())
                assertEquals(reply.id, retryRes.bodyAs<ApiResponse<ConversationMessageDto>>().data!!.id)

                val wsEvent = receiveEnvelope()
                assertEquals("CONVERSATION_MESSAGE", wsEvent.getValue("category").jsonPrimitive.content)
                assertEquals("EDITED", wsEvent.getValue("type").jsonPrimitive.content)
                val wsMsg = wsEvent.getValue("message").jsonObject
                assertEquals(root.id, wsMsg.getValue("id").jsonPrimitive.long)
                assertEquals(1, wsMsg.getValue("threadReplyCount").jsonPrimitive.int)
            }

            val threadList = clientA.get("/api/conversations/${conv.id}/messages/${root.id}/thread")
                .bodyAs<ApiResponse<List<ConversationMessageDto>>>().data!!
            assertEquals(2, threadList.size)
            assertEquals(root.id, threadList[0].id)
            assertEquals(1, threadList[0].threadReplyCount)
            assertEquals("Reply 1", threadList[1].content)

            // Main history still contains only root with updated count
            val mainHistory = clientA.get("/api/conversations/${conv.id}/messages")
                .bodyAs<ApiResponse<ConversationMessagePageDto>>().data!!.messages
            assertEquals(1, mainHistory.size)
            assertEquals(1, mainHistory.single().threadReplyCount)
        }
        assertNotNull(adminUser)
    }

    @Test
    fun `admin without project membership can access and participate in project chat while read_any only is read only`() = testApp {
        val admin = jsonClient()
        ensureAdmin(admin)
        val owner = createUser(admin, "prjowner", "Project Owner")
        val viewer = createUser(
            admin,
            "prjviewer",
            "Project Auditor",
            listOf(CreatePermissionRequest("projects", "read_any"))
        )
        val ownerClient = login("prjowner")
        val viewerClient = login("prjviewer")

        val project = admin.post("/api/projects") {
            jsonBody(CreateProjectRequest(name = "Foreign Project", projectType = ProjectType.ORDER_DEVELOPMENT, ownerId = owner.id))
        }.bodyAs<ApiResponse<ProjectDto>>().data!!

        val chat = ownerClient.post("/api/projects/${project.id}/chat")
            .bodyAs<ApiResponse<ConversationDto>>().data!!

        // Admin (*:*) is NOT owner and NOT in project_members, yet can ensure, read, write, pin, thread, WS, and workspace state
        val adminEnsure = admin.post("/api/projects/${project.id}/chat")
        assertEquals(HttpStatusCode.OK, adminEnsure.status, adminEnsure.bodyAsText())
        assertTrue(adminEnsure.bodyAs<ApiResponse<ConversationDto>>().data!!.canWrite)

        val adminSent = admin.post("/api/conversations/${chat.id}/messages") {
            jsonBody(SendChatMessageRequest("Admin oversight", "adm-proj-1"))
        }
        assertEquals(HttpStatusCode.Created, adminSent.status, adminSent.bodyAsText())
        val msg = adminSent.bodyAs<ApiResponse<ConversationMessageDto>>().data!!

        assertEquals(HttpStatusCode.OK, admin.get("/api/conversations/${chat.id}/messages").status)
        assertEquals(HttpStatusCode.OK, admin.post("/api/conversations/${chat.id}/messages/${msg.id}/pin").status)
        assertEquals(HttpStatusCode.Created, admin.post("/api/conversations/${chat.id}/messages/${msg.id}/thread") {
            jsonBody(SendChatMessageRequest("Admin thread note", "adm-proj-thr-1"))
        }.status)
        assertEquals(HttpStatusCode.OK, admin.post("/api/chat/workspace/PROJECT/${chat.id}/state") {
            jsonBody(ConversationDialogStateRequest(pinned = true))
        }.status)

        admin.webSocket("/api/conversations/${chat.id}/ws") {
            val frame = receiveEnvelope()
            assertEquals("MESSAGE", frame.getValue("type").jsonPrimitive.content)
        }

        // User with only projects:read_any can open and read, but cannot write
        val viewerEnsure = viewerClient.post("/api/projects/${project.id}/chat")
        assertEquals(HttpStatusCode.OK, viewerEnsure.status, viewerEnsure.bodyAsText())
        assertFalse(viewerEnsure.bodyAs<ApiResponse<ConversationDto>>().data!!.canWrite)
        assertEquals(HttpStatusCode.OK, viewerClient.get("/api/conversations/${chat.id}/messages").status)
        assertEquals(HttpStatusCode.Forbidden, viewerClient.post("/api/conversations/${chat.id}/messages") {
            jsonBody(SendChatMessageRequest("Viewer cannot post", "vwr-proj-1"))
        }.status)
        assertNotNull(viewer)
    }

    private suspend fun DefaultClientWebSocketSession.receiveEnvelope(): JsonObject {
        val frame = withTimeout(10_000) { incoming.receive() }
        assertTrue(frame is Frame.Text, "Expected text frame, got $frame")
        return json.parseToJsonElement(frame.data.decodeToString()).jsonObject
    }

    private fun testApp(block: suspend ApplicationTestBuilder.() -> Unit) = testApplication {
        environment {
            config = HoconApplicationConfig(
                ConfigFactory.parseString(
                    """
                    ktor { deployment { port = 0 }, application { modules = [org.example.project.ApplicationKt.module] } }
                    database { url = "${TestDatabase.TEST_URL}", user = "erp", password = "erp" }
                    session { ttlMinutes = 60, cookieName = "erp_session" }
                    security { allowedOrigins = "http://localhost:8080,http://localhost:8081", cookieSecure = false }
                    storage { path = "./.local/test-storage" }
                    """.trimIndent()
                )
            )
        }
        block()
    }

    private fun ApplicationTestBuilder.jsonClient() = createClient {
        install(HttpCookies)
        install(WebSockets)
    }

    private suspend fun ApplicationTestBuilder.ensureAdmin(client: HttpClient): UserDto {
        client.post("/api/admin/bootstrap") { jsonBody(BootstrapRequest("admin", "admin123", "Admin User")) }
        assertEquals(HttpStatusCode.OK, client.post("/api/auth/login") {
            jsonBody(LoginRequest("admin", "admin123"))
        }.status)
        return client.get("/api/auth/me").bodyAs<ApiResponse<MeResponse>>().data!!.user
    }

    private suspend fun ApplicationTestBuilder.createUser(
        admin: HttpClient,
        login: String,
        fullName: String,
        permissions: List<CreatePermissionRequest> = emptyList()
    ): UserDto {
        val role = admin.post("/api/roles") {
            jsonBody(CreateRoleRequest(login.uppercase(), fullName, permissions = permissions))
        }.bodyAs<ApiResponse<RoleDto>>().data!!
        val response = admin.post("/api/users") {
            jsonBody(CreateUserRequest(login, "password", fullName, roleIds = listOf(role.id)))
        }
        assertEquals(HttpStatusCode.Created, response.status, response.bodyAsText())
        return response.bodyAs<ApiResponse<UserDto>>().data!!
    }

    private suspend fun ApplicationTestBuilder.login(login: String, password: String = "password"): HttpClient {
        val client = jsonClient()
        assertEquals(HttpStatusCode.OK, client.post("/api/auth/login") { jsonBody(LoginRequest(login, password)) }.status)
        return client
    }

    private suspend inline fun <reified T> HttpRequestBuilder.jsonBody(value: T) {
        contentType(ContentType.Application.Json)
        setBody(json.encodeToString(serializer<T>(), value))
    }

    private suspend inline fun <reified T> HttpResponse.bodyAs(): T =
        json.decodeFromString(serializer<T>(), bodyAsText())

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        @JvmStatic @BeforeClass fun setup() = TestDatabase.init()
        @JvmStatic @AfterClass fun tearDown() = TestDatabase.destroy()
    }
}
