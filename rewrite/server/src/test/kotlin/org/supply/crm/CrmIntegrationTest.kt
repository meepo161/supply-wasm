package org.supply.crm

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.junit.jupiter.api.Assertions.assertEquals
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
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.security.SubjectPrincipal
import java.util.UUID

/**
 * Интеграционный тест вертикального среза crm: контрагенты и контакты (F149–F152)
 * на изолированной БД supply_rewrite_test с полным откатом транзакции.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CrmIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var dsl: DSLContext

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private fun seedUser(): Long =
        dsl.insertInto(DSL.table(DSL.name("iam", "users")))
            .set(DSL.field(DSL.name("login"), String::class.java), "crm_it_${UUID.randomUUID().toString().take(8)}")
            .set(DSL.field(DSL.name("password_hash"), String::class.java), "\$2a\$10\$dummyhashfordummytest12345678901234567890")
            .set(DSL.field(DSL.name("full_name"), String::class.java), "Тестовый Менеджер CRM")
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun auth(
        userId: Long,
        permissions: Set<String> = setOf("suppliers:read", "suppliers:manage")
    ): UsernamePasswordAuthenticationToken {
        val principal = SubjectPrincipal(
            userId = userId,
            login = "crm_tester",
            fullName = "Тестовый Менеджер CRM",
            email = null,
            departmentId = null,
            active = true,
            version = 0L,
            roleIds = emptySet(),
            permissions = permissions,
            sessionId = UUID.randomUUID(),
            csrfToken = "csrf-crm-it"
        )
        return UsernamePasswordAuthenticationToken(
            principal,
            null,
            permissions.map { SimpleGrantedAuthority("PERM_$it") }
        )
    }

    @Test
    fun `full crm vertical slice flow F149-F152 works on isolated PostgreSQL`() {
        val userId = seedUser()
        val managerAuth = auth(userId, setOf("suppliers:read", "suppliers:manage"))
        val readerAuth = auth(userId, setOf("suppliers:read"))
        val noPermAuth = auth(userId, emptySet())
        val innToken = "77${(10000000..99999999).random()}"

        // 1. Unauthorized -> 401
        mockMvc.get("/api/v1/crm/counterparties")
            .andExpect { status { isUnauthorized() } }

        // 2. Forbidden without suppliers:read -> 403
        mockMvc.get("/api/v1/crm/counterparties") {
            with(authentication(noPermAuth))
        }.andExpect { status { isForbidden() } }

        // 3. Invalid kind -> 400
        mockMvc.get("/api/v1/crm/counterparties?kind=BOGUS") {
            with(authentication(readerAuth))
        }.andExpect { status { isBadRequest() } }

        // 4. Reader cannot create -> 403
        mockMvc.post("/api/v1/crm/counterparties") {
            with(authentication(readerAuth))
            header("X-CSRF-Token", "csrf-crm-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("name" to "Запрещённый", "kind" to "CUSTOMER"))
        }.andExpect { status { isForbidden() } }

        // 5. F150: Create counterparty -> 201
        val createResp = mockMvc.post("/api/v1/crm/counterparties") {
            with(authentication(managerAuth))
            header("X-CSRF-Token", "csrf-crm-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "name" to "ООО «ТестТех»",
                    "kind" to "CUSTOMER",
                    "inn" to innToken,
                    "kpp" to "770101001",
                    "ogrn" to "1027700999888",
                    "email" to "info@testtech.example",
                    "phone" to "+7 495 111-22-33",
                    "address" to "г. Москва, ул. Промышленная, 5",
                    "notes" to "Синтетический контрагент"
                )
            )
        }.andExpect {
            status { isCreated() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.name") { value("ООО «ТестТех»") }
            jsonPath("$.data.kind") { value("CUSTOMER") }
            jsonPath("$.data.version") { value(0) }
            jsonPath("$.data.archived") { value(false) }
        }.andReturn()

        val createdId = objectMapper.readTree(createResp.response.contentAsString)
            .path("data").path("id").asText()
        assertTrue(createdId.toLong() > 0)

        // 6. F152: Add primary and secondary contacts -> 201
        mockMvc.post("/api/v1/crm/counterparties/$createdId/contacts") {
            with(authentication(managerAuth))
            header("X-CSRF-Token", "csrf-crm-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "fullName" to "Смирнов Алексей",
                    "position" to "Технический директор",
                    "email" to "smirnov@testtech.example",
                    "isPrimary" to false
                )
            )
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.fullName") { value("Смирнов Алексей") }
            jsonPath("$.data.isPrimary") { value(false) }
        }

        mockMvc.post("/api/v1/crm/counterparties/$createdId/contacts") {
            with(authentication(managerAuth))
            header("X-CSRF-Token", "csrf-crm-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "fullName" to "Волкова Мария",
                    "position" to "Руководитель отдела закупок",
                    "phone" to "+7 495 111-22-34",
                    "isPrimary" to true
                )
            )
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.fullName") { value("Волкова Мария") }
            jsonPath("$.data.isPrimary") { value(true) }
        }

        // 7. F149: List with search by INN and kind filter -> primary contact comes first
        val listResp = mockMvc.get("/api/v1/crm/counterparties?kind=CUSTOMER&search=$innToken&limit=10") {
            with(authentication(readerAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.items.length()") { value(1) }
            jsonPath("$.data.items[0].id") { value(createdId) }
            jsonPath("$.data.items[0].contacts.length()") { value(2) }
            jsonPath("$.data.items[0].contacts[0].fullName") { value("Волкова Мария") }
            jsonPath("$.data.items[0].contacts[1].fullName") { value("Смирнов Алексей") }
        }.andReturn()

        assertEquals(createdId, objectMapper.readTree(listResp.response.contentAsString).path("data").path("items")[0].path("id").asText())

        // 8. F151: Update counterparty -> version becomes 1
        mockMvc.put("/api/v1/crm/counterparties/$createdId") {
            with(authentication(managerAuth))
            header("X-CSRF-Token", "csrf-crm-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "name" to "ООО «ТестТех Групп»",
                    "kind" to "PARTNER",
                    "inn" to innToken,
                    "archived" to true,
                    "version" to 0
                )
            )
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.name") { value("ООО «ТестТех Групп»") }
            jsonPath("$.data.kind") { value("PARTNER") }
            jsonPath("$.data.archived") { value(true) }
            jsonPath("$.data.version") { value(1) }
            jsonPath("$.data.contacts.length()") { value(2) }
        }

        // 9. Stale version update -> 409 VERSION_CONFLICT
        mockMvc.put("/api/v1/crm/counterparties/$createdId") {
            with(authentication(managerAuth))
            header("X-CSRF-Token", "csrf-crm-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "name" to "Конфликтная запись",
                    "kind" to "PARTNER",
                    "version" to 0
                )
            )
        }.andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("VERSION_CONFLICT") }
            jsonPath("$.error.details.version") { value("1") }
        }

        // 10. Non-existent counterparty -> 404
        mockMvc.post("/api/v1/crm/counterparties/999999999/contacts") {
            with(authentication(managerAuth))
            header("X-CSRF-Token", "csrf-crm-it")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("fullName" to "Никто"))
        }.andExpect { status { isNotFound() } }

        // 11. Verify audit log entries exist
        val auditCount = dsl.fetchCount(
            dsl.selectOne()
                .from(DSL.table(DSL.name("platform", "audit_log")))
                .where(
                    DSL.field(DSL.name("entity_type"), String::class.java).eq("COUNTERPARTY")
                        .and(DSL.field(DSL.name("entity_id"), Long::class.javaObjectType).eq(createdId.toLong()))
                )
        )
        assertTrue(auditCount >= 4, "Expected at least 4 audit records (create + 2 contacts + update), got $auditCount")
    }
}
