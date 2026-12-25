package org.supply.analytics

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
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
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.security.SubjectPrincipal
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID

/**
 * Интеграционный тест вертикального среза analytics (F001–F003, F165–F167, F292)
 * на изолированной БД supply_rewrite_test с откатом транзакции.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AnalyticsIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var dsl: DSLContext

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private fun seedDepartment(suffix: String): Long =
        dsl.insertInto(DSL.table(DSL.name("iam", "departments")))
            .set(DSL.field(DSL.name("code"), String::class.java), "DEPT_AN_${suffix}_${UUID.randomUUID().toString().take(6)}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Цех Аналитики $suffix")
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun seedUser(suffix: String, deptId: Long? = null): Long =
        dsl.insertInto(DSL.table(DSL.name("iam", "users")))
            .set(DSL.field(DSL.name("login"), String::class.java), "an_${suffix}_${UUID.randomUUID().toString().take(8)}")
            .set(DSL.field(DSL.name("password_hash"), String::class.java), "synthetic-hash-not-for-login")
            .set(DSL.field(DSL.name("full_name"), String::class.java), "Пользователь Аналитики $suffix")
            .set(DSL.field(DSL.name("department_id"), Long::class.javaObjectType), deptId)
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun auth(userId: Long, permissions: Set<String>): org.springframework.test.web.servlet.request.RequestPostProcessor {
        val principal = SubjectPrincipal(
            userId = userId,
            sessionId = UUID.randomUUID(),
            login = "u$userId",
            fullName = "User $userId",
            email = null,
            departmentId = null,
            active = true,
            version = 0L,
            roleIds = emptySet(),
            permissions = permissions,
            csrfToken = "csrf-an-it"
        )
        val authorities = permissions.map { SimpleGrantedAuthority("PERM_$it") }
        return org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication(
            UsernamePasswordAuthenticationToken(principal, null, authorities)
        )
    }

    private fun seedProject(ownerId: Long, suffix: String, status: String = "IN_PROGRESS", endDate: LocalDate? = LocalDate.now().plusDays(10)): Long =
        dsl.insertInto(DSL.table(DSL.name("planning", "projects")))
            .set(DSL.field(DSL.name("number"), String::class.java), "PRJ-AN-$suffix-${UUID.randomUUID().toString().take(5)}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Проект $suffix")
            .set(DSL.field(DSL.name("owner_id"), Long::class.javaObjectType), ownerId)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), ownerId)
            .set(DSL.field(DSL.name("status"), String::class.java), status)
            .set(DSL.field(DSL.name("planned_end"), LocalDate::class.java), endDate)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun seedTask(
        initiatorId: Long,
        suffix: String,
        title: String = "Задача $suffix",
        status: String = "NEW",
        deptId: Long? = null,
        dueDate: LocalDate? = LocalDate.now().plusDays(3)
    ): Long {
        dsl.insertInto(DSL.table(DSL.name("planning", "task_work_types")))
            .set(DSL.field(DSL.name("code"), String::class.java), "TASK")
            .set(DSL.field(DSL.name("name"), String::class.java), "Задача")
            .onConflictDoNothing()
            .execute()
        return dsl.insertInto(DSL.table(DSL.name("planning", "tasks")))
            .set(DSL.field(DSL.name("number"), String::class.java), "TSK-AN-$suffix-${UUID.randomUUID().toString().take(5)}")
            .set(DSL.field(DSL.name("area"), String::class.java), "PERSONAL")
            .set(DSL.field(DSL.name("work_type"), String::class.java), "TASK")
            .set(DSL.field(DSL.name("status"), String::class.java), status)
            .set(DSL.field(DSL.name("title"), String::class.java), title)
            .set(DSL.field(DSL.name("initiator_id"), Long::class.javaObjectType), initiatorId)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), initiatorId)
            .set(DSL.field(DSL.name("department_id"), Long::class.javaObjectType), deptId)
            .set(DSL.field(DSL.name("due_date"), LocalDate::class.java), dueDate)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!
    }

    private fun seedNomenclature(createdBy: Long, code: String, name: String, minStock: BigDecimal = BigDecimal.ZERO): Long =
        dsl.insertInto(DSL.table(DSL.name("catalog", "nomenclature")))
            .set(DSL.field(DSL.name("code"), String::class.java), code)
            .set(DSL.field(DSL.name("name"), String::class.java), name)
            .set(DSL.field(DSL.name("type"), String::class.java), "MATERIAL")
            .set(DSL.field(DSL.name("unit"), String::class.java), "шт")
            .set(DSL.field(DSL.name("min_stock"), BigDecimal::class.java), minStock)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), createdBy)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    @Test
    fun `summary calendar queues and export csv enforce permissions and sanitize formulas`() {
        val deptId = seedDepartment("A")
        val userId = seedUser("mgr", deptId)
        val marker = UUID.randomUUID().toString().take(6)

        seedProject(userId, marker, status = "IN_PROGRESS", endDate = LocalDate.now().plusDays(12))
        seedTask(userId, "${marker}_1", title = "=1+1 опасный заголовок", status = "NEW", deptId = deptId, dueDate = LocalDate.now().minusDays(2))
        seedTask(userId, "${marker}_2", title = "Обычная задача $marker", status = "CLOSED", deptId = deptId, dueDate = LocalDate.now().plusDays(5))
        seedNomenclature(userId, "LOW-$marker", "Дефицит $marker", minStock = BigDecimal("10"))

        val fullPerms = setOf("tasks:read", "tasks:read_any", "projects:read_any", "wms:read", "production:read")

        // F001: summary with full permissions
        mockMvc.get("/api/v1/analytics/summary") {
            with(auth(userId, fullPerms))
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.totalTasks") { value(org.hamcrest.Matchers.greaterThanOrEqualTo(2)) }
            jsonPath("$.data.overdueTasks") { value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)) }
            jsonPath("$.data.activeProjects") { value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)) }
            jsonPath("$.data.lowStockCount") { value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)) }
        }

        // F001: user without permissions receives zeros
        mockMvc.get("/api/v1/analytics/summary") {
            with(auth(userId, emptySet()))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.totalTasks") { value(0) }
            jsonPath("$.data.totalProjects") { value(0) }
            jsonPath("$.data.lowStockCount") { value(0) }
        }

        // F002: calendar returns tasks and projects
        mockMvc.get("/api/v1/analytics/calendar") {
            with(auth(userId, fullPerms))
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
        }

        // F003: CSV export neutralizes formula injection
        val csvResp = mockMvc.get("/api/v1/analytics/export/tasks.csv") {
            with(auth(userId, fullPerms))
        }.andExpect {
            status { isOk() }
            header { string("X-Content-Type-Options", "nosniff") }
        }.andReturn()
        val csvBody = csvResp.response.contentAsString
        assertTrue(csvBody.startsWith("id,number,area,status,priority,title,due_date"))
        assertTrue(csvBody.contains("\"'=1+1 опасный заголовок\""))

        // F003: unsupported domain returns 400
        mockMvc.get("/api/v1/analytics/export/unknown.csv") {
            with(auth(userId, fullPerms))
        }.andExpect {
            status { isBadRequest() }
        }

        // F167: executive queues
        mockMvc.get("/api/v1/analytics/executive-queues") {
            with(auth(userId, setOf("tasks:read")))
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
        }
    }

    @Test
    fun `import nomenclature csv supports deduplication invalid type fallback and idempotency`() {
        val userId = seedUser("imp")
        val marker = UUID.randomUUID().toString().take(6)
        val csv = """
            code;name;type;unit
            IMP-$marker-1;Болт М8;STANDARD_PRODUCT;шт
            IMP-$marker-1;Дубликат болта;MATERIAL;шт
            IMP-$marker-2;Пластина;NO_SUCH_TYPE;кг
            INVALID_ROW
        """.trimIndent()
        val payload = objectMapper.writeValueAsString(mapOf("csvContent" to csv))

        val firstKey = "imp-key-$marker"
        mockMvc.post("/api/v1/analytics/import/nomenclature") {
            with(auth(userId, setOf("wms:manage")))
            header("X-CSRF-Token", "csrf-an-it")
            header("Idempotency-Key", firstKey)
            contentType = MediaType.APPLICATION_JSON
            content = payload
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.importedCount") { value(2) }
            jsonPath("$.data.skippedCount") { value(2) }
        }

        // Same key + same payload replays identical result
        mockMvc.post("/api/v1/analytics/import/nomenclature") {
            with(auth(userId, setOf("wms:manage")))
            header("X-CSRF-Token", "csrf-an-it")
            header("Idempotency-Key", firstKey)
            contentType = MediaType.APPLICATION_JSON
            content = payload
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.importedCount") { value(2) }
            jsonPath("$.data.skippedCount") { value(2) }
        }

        // Same key + different payload returns 409
        mockMvc.post("/api/v1/analytics/import/nomenclature") {
            with(auth(userId, setOf("wms:manage")))
            header("X-CSRF-Token", "csrf-an-it")
            header("Idempotency-Key", firstKey)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("csvContent" to "code;name\nX;Y"))
        }.andExpect {
            status { isConflict() }
        }

        // Without wms:manage -> 403
        mockMvc.post("/api/v1/analytics/import/nomenclature") {
            with(auth(userId, setOf("wms:read")))
            contentType = MediaType.APPLICATION_JSON
            content = payload
        }.andExpect {
            status { isForbidden() }
        }
    }

    @Test
    fun `print production order escapes html and global search respects permissions`() {
        val userId = seedUser("srch")
        val otherUserId = seedUser("other")
        val marker = UUID.randomUUID().toString().take(6)

        val projId = seedProject(userId, marker)
        val modelId = dsl.insertInto(DSL.table(DSL.name("production", "product_models")))
            .set(DSL.field(DSL.name("code"), String::class.java), "MOD-AN-$marker")
            .set(DSL.field(DSL.name("name"), String::class.java), "Модель $marker")
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), userId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!
        val revId = dsl.insertInto(DSL.table(DSL.name("production", "product_revisions")))
            .set(DSL.field(DSL.name("product_model_id"), Long::class.javaObjectType), modelId)
            .set(DSL.field(DSL.name("revision_number"), String::class.java), "A")
            .set(DSL.field(DSL.name("name"), String::class.java), "Ревизия A")
            .set(DSL.field(DSL.name("status"), String::class.java), "APPROVED")
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), userId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!
        val orderId = dsl.insertInto(DSL.table(DSL.name("production", "production_orders")))
            .set(DSL.field(DSL.name("number"), String::class.java), "PO-AN-$marker")
            .set(DSL.field(DSL.name("project_id"), Long::class.javaObjectType), projId)
            .set(DSL.field(DSL.name("product_model_id"), Long::class.javaObjectType), modelId)
            .set(DSL.field(DSL.name("bom_revision_id"), Long::class.javaObjectType), revId)
            .set(DSL.field(DSL.name("planned_quantity"), Int::class.javaObjectType), 5)
            .set(DSL.field(DSL.name("responsible_id"), Long::class.javaObjectType), userId)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), userId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!

        val nomId = seedNomenclature(userId, "MAT-$marker", "<script>alert(1)</script> Материал $marker")
        dsl.insertInto(DSL.table(DSL.name("production", "production_order_materials")))
            .set(DSL.field(DSL.name("order_id"), Long::class.javaObjectType), orderId)
            .set(DSL.field(DSL.name("nomenclature_id"), Long::class.javaObjectType), nomId)
            .set(DSL.field(DSL.name("unit"), String::class.java), "шт")
            .set(DSL.field(DSL.name("required_quantity"), BigDecimal::class.java), BigDecimal("2"))
            .execute()

        // F165: HTML print escapes malicious material name
        val html = mockMvc.get("/api/v1/analytics/print/production-order/$orderId") {
            with(auth(userId, setOf("production:read")))
        }.andExpect {
            status { isOk() }
            header { string("X-Content-Type-Options", "nosniff") }
        }.andReturn().response.contentAsString
        assertFalse(html.contains("<script>alert(1)</script>"))
        assertTrue(html.contains("&lt;script&gt;alert(1)&lt;/script&gt;"))

        // F292: Global search validates blank query
        mockMvc.get("/api/v1/search?q=") {
            with(auth(userId, emptySet()))
        }.andExpect {
            status { isBadRequest() }
        }

        // F292: Global search finds project, nomenclature, production order for permitted user
        mockMvc.get("/api/v1/search?q=$marker&limit=5") {
            with(auth(userId, setOf("projects:read_any", "wms:read", "production:read")))
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.query") { value(marker) }
        }

        // F292: Other user without project access does NOT see private project
        val restrictedJson = mockMvc.get("/api/v1/search?q=$marker&limit=5") {
            with(auth(otherUserId, emptySet()))
        }.andExpect {
            status { isOk() }
        }.andReturn().response.contentAsString
        assertFalse(restrictedJson.contains("PRJ-AN-$marker"))
    }
}
