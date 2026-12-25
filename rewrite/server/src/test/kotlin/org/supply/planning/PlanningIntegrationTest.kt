package org.supply.planning

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.security.SubjectPrincipal
import java.util.UUID

/**
 * Интеграционный тест вертикального среза planning (проекты, планы, задачи, договорные графики)
 * на изолированной БД supply_rewrite_test с полным откатом транзакции.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PlanningIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var dsl: DSLContext

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private fun seedUser(suffix: String = "mgr"): Long =
        dsl.insertInto(DSL.table(DSL.name("iam", "users")))
            .set(DSL.field(DSL.name("login"), String::class.java), "plan_${suffix}_${UUID.randomUUID().toString().take(8)}")
            .set(DSL.field(DSL.name("password_hash"), String::class.java), "synthetic-hash-not-for-login")
            .set(DSL.field(DSL.name("full_name"), String::class.java), "Инженер Планирования")
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun auth(userId: Long, permissions: Set<String> = setOf("planning:manage")): UsernamePasswordAuthenticationToken {
        val principal = SubjectPrincipal(
            userId = userId,
            login = "plan_tester",
            fullName = "Инженер Планирования",
            email = null,
            departmentId = null,
            active = true,
            version = 0L,
            roleIds = emptySet(),
            permissions = permissions,
            sessionId = UUID.randomUUID(),
            csrfToken = "csrf-plan-it"
        )
        return UsernamePasswordAuthenticationToken(
            principal,
            null,
            permissions.map { SimpleGrantedAuthority("PERM_$it") }
        )
    }

    @Test
    fun `projects, plan stages, tasks, and contract schedules flow works on isolated PostgreSQL`() {
        val userId = seedUser()
        val userAuth = auth(userId)

        // 1. Create project
        val createProjectBody = mapOf(
            "name" to "Проект Интеграция",
            "ownerId" to userId.toString(),
            "priority" to "HIGH",
            "plannedStartAt" to "2026-12-01",
            "plannedEndAt" to "2027-03-01"
        )
        val createdProjRes = mockMvc.post("/api/v1/projects") {
            with(authentication(userAuth))
            header("X-CSRF-Token", "csrf-plan-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(createProjectBody)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.status") { value("DRAFT") }
            jsonPath("$.data.name") { value("Проект Интеграция") }
        }.andReturn()

        val projectJson = objectMapper.readTree(createdProjRes.response.contentAsString).path("data")
        val projectId = projectJson.path("id").asText()
        val projectVersion = projectJson.path("version").asText()
        assertNotNull(projectId)

        // 2. Open project
        mockMvc.post("/api/v1/projects/$projectId/open") {
            with(authentication(userAuth))
            header("X-CSRF-Token", "csrf-plan-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "openingReason" to "Старт работ по плану волны",
                    "version" to projectVersion
                )
            )
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("IN_PROGRESS") }
        }

        // 3. List projects
        mockMvc.get("/api/v1/projects?status=IN_PROGRESS") {
            with(authentication(userAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.items[0].id") { value(projectId) }
        }

        // 4. Create project stage + plan summary
        val stageRes = mockMvc.post("/api/v1/projects/$projectId/stages") {
            with(authentication(userAuth))
            header("X-CSRF-Token", "csrf-plan-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "name" to "Этап 1: Подготовка",
                    "plannedStartAt" to "2026-12-01",
                    "plannedEndAt" to "2026-12-20"
                )
            )
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.status") { value("PLANNED") }
        }.andReturn()
        val stageId = objectMapper.readTree(stageRes.response.contentAsString).path("data").path("id").asText()

        mockMvc.get("/api/v1/projects/$projectId/plan-summary") {
            with(authentication(userAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.stageCount") { value(1) }
        }

        // 5. Start stage
        mockMvc.post("/api/v1/project-stages/$stageId/start") {
            with(authentication(userAuth))
            header("X-CSRF-Token", "csrf-plan-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to "0"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("IN_PROGRESS") }
        }

        // 6. Create task linked to project & list
        val taskRes = mockMvc.post("/api/v1/tasks") {
            with(authentication(userAuth))
            header("X-CSRF-Token", "csrf-plan-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "title" to "Проверить спецификацию",
                    "area" to "PROJECT",
                    "type" to "GENERAL",
                    "projectId" to projectId,
                    "assigneeId" to userId.toString(),
                    "dueDate" to "2026-12-15"
                )
            )
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.projectId") { value(projectId) }
        }.andReturn()
        val taskData = objectMapper.readTree(taskRes.response.contentAsString).path("data")
        val taskId = taskData.path("id").asText()
        assertEquals("ASSIGNED", taskData.path("status").asText())

        mockMvc.get("/api/v1/projects/$projectId/tasks") {
            with(authentication(userAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data[0].id") { value(taskId) }
        }

        // 7. Create contract schedule & list
        mockMvc.post("/api/v1/project-schedules/$projectId") {
            with(authentication(userAuth))
            header("X-CSRF-Token", "csrf-plan-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "number" to "ДОГ-2026-INT-01",
                    "leadId" to userId.toString(),
                    "start" to "2026-12-01",
                    "due" to "2027-03-01",
                    "warningDays" to 7
                )
            )
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.settings.number") { value("ДОГ-2026-INT-01") }
            jsonPath("$.data.points.length()") { value(5) }
        }

        mockMvc.get("/api/v1/project-schedules") {
            with(authentication(userAuth))
        }.andExpect {
            status { isOk() }
        }
    }
}
