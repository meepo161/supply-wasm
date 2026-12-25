package org.supply.assistant

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.security.SubjectPrincipal
import java.util.UUID

/**
 * Интеграционный тест вертикального среза assistant (F017-F031)
 * на изолированной БД supply_rewrite_test с откатом транзакции.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AssistantIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var dsl: DSLContext

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private fun seedUser(suffix: String): Long =
        dsl.insertInto(DSL.table(DSL.name("iam", "users")))
            .set(DSL.field(DSL.name("login"), String::class.java), "asst_${suffix}_${UUID.randomUUID().toString().take(8)}")
            .set(DSL.field(DSL.name("password_hash"), String::class.java), "synthetic-hash-not-for-login")
            .set(DSL.field(DSL.name("full_name"), String::class.java), "Пользователь $suffix")
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun authOf(userId: Long, perms: Set<String>): org.springframework.test.web.servlet.request.RequestPostProcessor {
        val token = "csrf-$userId"
        val authProc = authentication(
            UsernamePasswordAuthenticationToken(
                SubjectPrincipal(
                    userId = userId,
                    login = "u$userId",
                    fullName = "Test $userId",
                    email = "u$userId@example.local",
                    departmentId = null,
                    active = true,
                    version = 0L,
                    roleIds = emptySet(),
                    permissions = perms,
                    sessionId = UUID.randomUUID(),
                    csrfToken = token
                ),
                null,
                perms.map { SimpleGrantedAuthority("PERM_$it") }
            )
        )
        return org.springframework.test.web.servlet.request.RequestPostProcessor { req ->
            authProc.postProcessRequest(req).also { it.addHeader("X-CSRF-Token", token) }
        }
    }

    @Test
    fun `full assistant offline lifecycle F017-F031 with server-side draft idempotency`() {
        val adminId = seedUser("admin")
        val adminAuth = authOf(adminId, setOf("*:*"))
        val userId = seedUser("user")
        val userAuth = authOf(userId, setOf("tasks:read"))

        // F018: status
        mockMvc.get("/api/v1/assistant/status") { with(userAuth) }
            .andExpect {
                status { isOk() }
                jsonPath("$.data.available") { value(true) }
            }

        // F019-F021: settings/models admin guard + update
        mockMvc.get("/api/v1/assistant/settings") { with(userAuth) }
            .andExpect { status { isForbidden() } }

        val settingsJson = mockMvc.get("/api/v1/assistant/settings") { with(adminAuth) }
            .andExpect { status { isOk() } }
            .andReturn().response.contentAsString
        val initialVersion = objectMapper.readTree(settingsJson).path("data").path("version").asLong()

        mockMvc.put("/api/v1/assistant/settings") {
            with(adminAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"model":"local-test-model","version":$initialVersion}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.model") { value("local-test-model") }
            jsonPath("$.data.version") { value(initialVersion + 1) }
        }

        // F024 -> F017/F025 -> F026 (offline OAuth)
        val startResp = mockMvc.post("/api/v1/assistant/oauth/start") { with(adminAuth) }
            .andExpect { status { isOk() } }
            .andReturn().response.contentAsString
        val state = objectMapper.readTree(startResp).path("data").path("state").asText()
        assertTrue(state.isNotBlank())

        mockMvc.get("/api/v1/assistant/oauth/callback") {
            with(adminAuth)
            param("code", "offline-code")
            param("state", state)
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.oauthConnected") { value(true) }
        }

        mockMvc.post("/api/v1/assistant/oauth/disconnect") { with(adminAuth) }
            .andExpect {
                status { isOk() }
                jsonPath("$.data.oauthConnected") { value(false) }
            }

        // F022 -> F023 (offline device code)
        val devResp = mockMvc.post("/api/v1/assistant/oauth/device/start") { with(adminAuth) }
            .andExpect { status { isOk() } }
            .andReturn().response.contentAsString
        val devNode = objectMapper.readTree(devResp).path("data")
        val deviceAuthId = devNode.path("deviceAuthId").asText()
        val userCode = devNode.path("userCode").asText()

        mockMvc.post("/api/v1/assistant/oauth/device/poll") {
            with(adminAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"deviceAuthId":"$deviceAuthId","userCode":"$userCode"}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("APPROVED") }
        }

        // F030: chat generates a draft WITHOUT executing it
        val chatBody = """{"messages":[{"role":"USER","content":"Создай задачу Проверить тестовый склад"}]}"""
        val chatResp = mockMvc.post("/api/v1/assistant/chat") {
            with(adminAuth)
            contentType = MediaType.APPLICATION_JSON
            content = chatBody
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.draft.executed") { value(false) }
        }.andReturn().response.contentAsString

        val chatData = objectMapper.readTree(chatResp).path("data")
        val convId = chatData.path("conversationId").asLong()
        val draftNode = chatData.path("draft")
        assertNotNull(draftNode)

        // F027 & F028: list & detail conversation
        mockMvc.get("/api/v1/assistant/conversations") { with(adminAuth) }
            .andExpect {
                status { isOk() }
                jsonPath("$.data[0].id") { value(convId) }
            }

        mockMvc.get("/api/v1/assistant/conversations/$convId") { with(userAuth) }
            .andExpect { status { isNotFound() } }

        // F031: confirm draft + replay
        val confirmBody = objectMapper.writeValueAsString(
            mapOf(
                "draft" to draftNode,
                "conversationId" to convId
            )
        )
        val firstConfirm = mockMvc.post("/api/v1/assistant/confirm-draft") {
            with(adminAuth)
            header("Idempotency-Key", "idem-int-1")
            contentType = MediaType.APPLICATION_JSON
            content = confirmBody
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.replayed") { value(false) }
        }.andReturn().response.contentAsString
        val firstData = objectMapper.readTree(firstConfirm).path("data")
        assertFalse(firstData.path("replayed").asBoolean())
        assertEquals("SUCCEEDED", firstData.path("steps").get(0).path("status").asText())

        // Replay must NOT duplicate DB task
        val replayConfirm = mockMvc.post("/api/v1/assistant/confirm-draft") {
            with(adminAuth)
            header("Idempotency-Key", "idem-int-1")
            contentType = MediaType.APPLICATION_JSON
            content = confirmBody
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.replayed") { value(true) }
        }.andReturn().response.contentAsString
        assertEquals(
            firstData.path("executionId").asLong(),
            objectMapper.readTree(replayConfirm).path("data").path("executionId").asLong()
        )

        // F029: delete conversation (repeated delete -> 404)
        mockMvc.delete("/api/v1/assistant/conversations/$convId") { with(adminAuth) }
            .andExpect { status { isOk() } }
        mockMvc.delete("/api/v1/assistant/conversations/$convId") { with(adminAuth) }
            .andExpect { status { isNotFound() } }
    }
}
