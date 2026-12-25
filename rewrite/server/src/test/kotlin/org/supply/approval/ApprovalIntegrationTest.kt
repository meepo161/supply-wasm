package org.supply.approval

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.exception.DataAccessException
import org.jooq.impl.DSL
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertThrows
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
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.security.SubjectPrincipal
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

/**
 * Интеграционный тест вертикального среза approval (F006–F016, F160–F162)
 * на изолированной БД supply_rewrite_test с откатом транзакции.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ApprovalIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var dsl: DSLContext

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private fun seedUser(suffix: String): Long =
        dsl.insertInto(DSL.table(DSL.name("iam", "users")))
            .set(DSL.field(DSL.name("login"), String::class.java), "appr_${suffix}_${UUID.randomUUID().toString().take(8)}")
            .set(DSL.field(DSL.name("password_hash"), String::class.java), "synthetic-hash-not-for-login")
            .set(DSL.field(DSL.name("full_name"), String::class.java), "Согласующий $suffix")
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun seedRole(suffix: String): Long =
        dsl.insertInto(DSL.table(DSL.name("iam", "roles")))
            .set(DSL.field(DSL.name("code"), String::class.java), "APPR_${suffix}_${UUID.randomUUID().toString().take(6)}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Роль $suffix")
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun assignRole(userId: Long, roleId: Long) {
        dsl.insertInto(DSL.table(DSL.name("iam", "user_roles")))
            .set(DSL.field(DSL.name("user_id"), Long::class.javaObjectType), userId)
            .set(DSL.field(DSL.name("role_id"), Long::class.javaObjectType), roleId)
            .execute()
    }

    private fun seedDocument(ownerId: Long): Long =
        dsl.insertInto(DSL.table(DSL.name("dms", "documents")))
            .set(DSL.field(DSL.name("number"), String::class.java), "DOC-APPR-${UUID.randomUUID().toString().take(8)}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Документ для согласования")
            .set(DSL.field(DSL.name("doc_type"), String::class.java), "CONTRACT")
            .set(DSL.field(DSL.name("owner_id"), Long::class.javaObjectType), ownerId)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), ownerId)
            .set(DSL.field(DSL.name("status"), String::class.java), "ON_APPROVAL")
            .set(DSL.field(DSL.name("confidentiality"), String::class.java), "INTERNAL")
            .set(DSL.field(DSL.name("version"), Long::class.javaObjectType), 0L)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun seedWarehouse(createdBy: Long): Long =
        dsl.insertInto(DSL.table(DSL.name("wms", "warehouses")))
            .set(DSL.field(DSL.name("code"), String::class.java), "WH-APPR-${UUID.randomUUID().toString().take(6)}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Склад для теста")
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), createdBy)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun seedPendingWriteOff(warehouseId: Long, createdBy: Long): Long =
        dsl.insertInto(DSL.table(DSL.name("wms", "write_off_orders")))
            .set(DSL.field(DSL.name("number"), String::class.java), "WO-APPR-${UUID.randomUUID().toString().take(8)}")
            .set(DSL.field(DSL.name("warehouse_id"), Long::class.javaObjectType), warehouseId)
            .set(DSL.field(DSL.name("reason_type"), String::class.java), "DEFECT")
            .set(DSL.field(DSL.name("reason_note"), String::class.java), "Производственный брак партии")
            .set(DSL.field(DSL.name("status"), String::class.java), "PENDING_APPROVAL")
            .set(DSL.field(DSL.name("total_quantity"), BigDecimal::class.java), BigDecimal("10.0000"))
            .set(DSL.field(DSL.name("over_limit"), Boolean::class.javaObjectType), true)
            .set(DSL.field(DSL.name("limit_quantity"), BigDecimal::class.java), BigDecimal("5.0000"))
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), createdBy)
            .set(DSL.field(DSL.name("version"), Long::class.javaObjectType), 0L)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun auth(userId: Long, permissions: Set<String>, roleIds: Set<Long> = emptySet()): UsernamePasswordAuthenticationToken {
        val principal = SubjectPrincipal(
            userId = userId,
            login = "appr_user_$userId",
            fullName = "Approval User $userId",
            email = null,
            departmentId = null,
            active = true,
            version = 0L,
            roleIds = roleIds,
            permissions = permissions,
            sessionId = UUID.randomUUID(),
            csrfToken = "csrf-appr-it"
        )
        return UsernamePasswordAuthenticationToken(
            principal,
            null,
            permissions.map { SimpleGrantedAuthority("PERM_$it") }
        )
    }

    private fun authWithCsrf(token: UsernamePasswordAuthenticationToken): org.springframework.test.web.servlet.request.RequestPostProcessor =
        org.springframework.test.web.servlet.request.RequestPostProcessor { request ->
            request.addHeader("X-CSRF-Token", "csrf-appr-it")
            authentication(token).postProcessRequest(request)
        }

    @Test
    fun `templates routes decisions delegation and assignees full lifecycle`() {
        val adminId = seedUser("admin")
        val approver1Id = seedUser("a1")
        val approver2Id = seedUser("a2")
        val delegateId = seedUser("del")
        val outsiderId = seedUser("out")
        val roleId = seedRole("DIR")
        assignRole(approver2Id, roleId)
        val docId = seedDocument(adminId)

        val adminAuth = auth(
            adminId,
            setOf("approvals:manage_templates", "approvals:start", "approvals:cancel", "approvals:assign", "documents:read")
        )
        val a1Auth = auth(approver1Id, setOf("documents:read"))
        val a2Auth = auth(approver2Id, setOf("documents:read"), setOf(roleId))
        val delAuth = auth(delegateId, setOf("documents:read"))
        val outAuth = auth(outsiderId, emptySet())

        // F006: Unauthenticated -> 401
        mockMvc.get("/api/v1/approvals/my-queue")
            .andExpect { status { isUnauthorized() } }

        // F006: Missing permission -> 403
        mockMvc.get("/api/v1/approvals/templates") {
            with(authWithCsrf(outAuth))
        }.andExpect { status { isForbidden() } }

        // F006: Create two-stage template (stage 1: ALL user a1 + user admin, stage 2: ANY role DIR)
        val tplCode = "TPL_DOC_${UUID.randomUUID().toString().take(6)}"
        val tplBody = mapOf(
            "code" to tplCode,
            "name" to "Двухэтапное согласование документа",
            "targetType" to "DOCUMENT",
            "stages" to listOf(
                mapOf(
                    "stageNo" to 1,
                    "name" to "Проверка",
                    "decisionPolicy" to "ALL",
                    "assignees" to listOf(
                        mapOf("type" to "USER", "userId" to approver1Id.toString()),
                        mapOf("type" to "USER", "userId" to adminId.toString())
                    )
                ),
                mapOf(
                    "stageNo" to 2,
                    "name" to "Утверждение директором",
                    "decisionPolicy" to "ANY",
                    "assignees" to listOf(
                        mapOf("type" to "ROLE", "roleId" to roleId.toString())
                    )
                )
            )
        )
        val tplJson = mockMvc.post("/api/v1/approvals/templates") {
            with(authWithCsrf(adminAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(tplBody)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.code") { value(tplCode) }
            jsonPath("$.data.stages.length()") { value(2) }
        }.andReturn().response.contentAsString
        val tplId = objectMapper.readTree(tplJson)["data"]["id"].asText()

        // Duplicate template code -> 409
        mockMvc.post("/api/v1/approvals/templates") {
            with(authWithCsrf(adminAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(tplBody)
        }.andExpect { status { isConflict() } }

        // F007 / F008: List and get template
        mockMvc.get("/api/v1/approvals/templates?targetType=DOCUMENT") {
            with(authWithCsrf(adminAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data[0].code") { value(tplCode) }
        }
        mockMvc.get("/api/v1/approvals/templates/$tplId") {
            with(authWithCsrf(adminAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.id") { value(tplId) }
        }

        // F009: Start route with Idempotency-Key
        val idemKey = "appr-${UUID.randomUUID()}"
        val startBody = mapOf(
            "templateId" to tplId,
            "targetType" to "DOCUMENT",
            "targetId" to docId.toString()
        )
        val routeJson = mockMvc.post("/api/v1/approvals/routes") {
            with(authWithCsrf(adminAuth))
            header("Idempotency-Key", idemKey)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(startBody)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.status") { value("ACTIVE") }
            jsonPath("$.data.currentStageNo") { value(1) }
            jsonPath("$.data.targetVersion") { value("0") }
        }.andReturn().response.contentAsString
        val routeNode = objectMapper.readTree(routeJson)["data"]
        val routeId = routeNode["id"].asText()
        val stage1Id = routeNode["stages"][0]["id"].asText()
        val a1AssigneeId = routeNode["stages"][0]["assignees"][0]["id"].asText()

        // Idempotent replay returns same route id
        mockMvc.post("/api/v1/approvals/routes") {
            with(authWithCsrf(adminAuth))
            header("Idempotency-Key", idemKey)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(startBody)
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.id") { value(routeId) }
        }

        // Same key with different body -> 409 IDEMPOTENCY_CONFLICT
        mockMvc.post("/api/v1/approvals/routes") {
            with(authWithCsrf(adminAuth))
            header("Idempotency-Key", idemKey)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(startBody + ("targetId" to (docId + 99999).toString()))
        }.andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("IDEMPOTENCY_CONFLICT") }
        }

        // Duplicate active route without key -> 409 ACTIVE_ROUTE_EXISTS
        mockMvc.post("/api/v1/approvals/routes") {
            with(authWithCsrf(adminAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(startBody)
        }.andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("ACTIVE_ROUTE_EXISTS") }
        }

        // F010 / F011 / F012: Target routes, my-queue, get route
        mockMvc.get("/api/v1/approvals/routes?targetType=DOCUMENT&targetId=$docId") {
            with(authWithCsrf(adminAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(1) }
        }
        mockMvc.get("/api/v1/approvals/my-queue") {
            with(authWithCsrf(a1Auth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data[0].id") { value(routeId) }
        }
        mockMvc.get("/api/v1/approvals/my-queue") {
            with(authWithCsrf(delAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(0) }
        }

        // F161: approver1 delegates to delegateId
        val endsAt = OffsetDateTime.now(ZoneOffset.UTC).plusDays(7).toInstant().toString()
        val delJson = mockMvc.post("/api/v1/delegations") {
            with(authWithCsrf(a1Auth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "delegateId" to delegateId.toString(),
                    "endsAt" to endsAt,
                    "reason" to "Отпуск"
                )
            )
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.active") { value(true) }
            jsonPath("$.data.delegateId") { value(delegateId.toString()) }
        }.andReturn().response.contentAsString
        val delegationId = objectMapper.readTree(delJson)["data"]["id"].asText()

        // Delegate now sees route in my-queue!
        mockMvc.get("/api/v1/approvals/my-queue") {
            with(authWithCsrf(delAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data[0].id") { value(routeId) }
        }

        // F160: Both delegator and delegate see delegation
        mockMvc.get("/api/v1/delegations") {
            with(authWithCsrf(delAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data[0].id") { value(delegationId) }
        }

        // F013: Delegate approves stage 1 on behalf of approver1 (ALL policy -> still on stage 1)
        mockMvc.post("/api/v1/approvals/routes/$routeId/decisions") {
            with(authWithCsrf(delAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("decision" to "APPROVE", "comment" to "За замещаемого"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("ACTIVE") }
            jsonPath("$.data.currentStageNo") { value(1) }
            jsonPath("$.data.decisions.length()") { value(1) }
        }

        // F013: Outsider cannot decide -> 403
        mockMvc.post("/api/v1/approvals/routes/$routeId/decisions") {
            with(authWithCsrf(outAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("decision" to "APPROVE"))
        }.andExpect { status { isForbidden() } }

        // Duplicate decision by same user -> 409 ALREADY_DECIDED
        mockMvc.post("/api/v1/approvals/routes/$routeId/decisions") {
            with(authWithCsrf(delAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("decision" to "APPROVE"))
        }.andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("ALREADY_DECIDED") }
        }

        // F016: Cannot remove assignee who already has a decision -> 409
        mockMvc.delete("/api/v1/approvals/routes/$routeId/stages/$stage1Id/assignees/$a1AssigneeId") {
            with(authWithCsrf(adminAuth))
        }.andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("ASSIGNEE_HAS_DECISION") }
        }

        // F015: Add extra assignee and then remove it -> triggers nothing because admin hasn't approved
        val afterAddJson = mockMvc.post("/api/v1/approvals/routes/$routeId/stages/$stage1Id/assignees") {
            with(authWithCsrf(adminAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("type" to "USER", "userId" to outsiderId.toString()))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.stages[0].assignees.length()") { value(3) }
        }.andReturn().response.contentAsString
        val extraAssigneeId = objectMapper.readTree(afterAddJson)["data"]["stages"][0]["assignees"]
            .first { it["userId"].asText() == outsiderId.toString() }["id"].asText()

        mockMvc.delete("/api/v1/approvals/routes/$routeId/stages/$stage1Id/assignees/$extraAssigneeId") {
            with(authWithCsrf(adminAuth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.stages[0].assignees.length()") { value(2) }
        }

        // Admin approves stage 1 -> advances to stage 2
        mockMvc.post("/api/v1/approvals/routes/$routeId/decisions") {
            with(authWithCsrf(adminAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("decision" to "APPROVE"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("ACTIVE") }
            jsonPath("$.data.currentStageNo") { value(2) }
            jsonPath("$.data.stages[0].status") { value("APPROVED") }
            jsonPath("$.data.stages[1].status") { value("ACTIVE") }
        }

        // Role member approves stage 2 (ANY) -> completes route and bumps document version
        mockMvc.post("/api/v1/approvals/routes/$routeId/decisions") {
            with(authWithCsrf(a2Auth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("decision" to "APPROVE"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("COMPLETED") }
            jsonPath("$.data.completedAt") { isNotEmpty() }
        }

        val docVersion = dsl.select(DSL.field(DSL.name("version"), Long::class.javaObjectType))
            .from(DSL.table(DSL.name("dms", "documents")))
            .where(DSL.field(DSL.name("id"), Long::class.javaObjectType).eq(docId))
            .fetchOne(0, Long::class.javaObjectType)
        assertEquals(1L, docVersion)

        // Append-only trigger on approval.approval_decisions
        // F162: Only delegator can revoke
        mockMvc.post("/api/v1/delegations/$delegationId/revoke") {
            with(authWithCsrf(delAuth))
        }.andExpect { status { isNotFound() } }

        mockMvc.post("/api/v1/delegations/$delegationId/revoke") {
            with(authWithCsrf(a1Auth))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.revoked") { value(true) }
        }

        val activeFlag = dsl.select(DSL.field(DSL.name("active"), Boolean::class.javaObjectType))
            .from(DSL.table(DSL.name("approval", "delegations")))
            .where(DSL.field(DSL.name("id"), Long::class.javaObjectType).eq(delegationId.toLong()))
            .fetchOne(0, Boolean::class.javaObjectType)
        assertFalse(activeFlag ?: true)

        // Decision journal is append-only (runs last: PostgreSQL aborts tx on trigger error)
        assertThrows(DataAccessException::class.java) {
            dsl.update(DSL.table(DSL.name("approval", "approval_decisions")))
                .set(DSL.field(DSL.name("comment"), String::class.java), "tampered")
                .where(DSL.field(DSL.name("route_id"), Long::class.javaObjectType).eq(routeId.toLong()))
                .execute()
        }
    }

    @Test
    fun `reject return cancel and target version conflict and write off completion`() {
        val adminId = seedUser("wo_admin")
        val approverId = seedUser("wo_appr")
        val warehouseId = seedWarehouse(adminId)
        val woId = seedPendingWriteOff(warehouseId, adminId)
        val docId = seedDocument(adminId)

        val adminAuth = auth(
            adminId,
            setOf("approvals:manage_templates", "approvals:start", "approvals:cancel", "documents:read", "wms:write_off", "wms:read")
        )
        val apprAuth = auth(approverId, setOf("documents:read", "wms:read"))

        // WRITE_OFF template & route -> APPROVE completes write-off to APPROVED
        val woTplJson = mockMvc.post("/api/v1/approvals/templates") {
            with(authWithCsrf(adminAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "code" to "TPL_WO_${UUID.randomUUID().toString().take(6)}",
                    "name" to "Списание сверх лимита",
                    "targetType" to "WRITE_OFF",
                    "stages" to listOf(
                        mapOf(
                            "stageNo" to 1,
                            "name" to "Утверждение списания",
                            "decisionPolicy" to "ANY",
                            "assignees" to listOf(mapOf("type" to "USER", "userId" to approverId.toString()))
                        )
                    )
                )
            )
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        val woTplId = objectMapper.readTree(woTplJson)["data"]["id"].asText()

        val woRouteJson = mockMvc.post("/api/v1/approvals/routes") {
            with(authWithCsrf(adminAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("templateId" to woTplId, "targetType" to "WRITE_OFF", "targetId" to woId.toString())
            )
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        val woRouteId = objectMapper.readTree(woRouteJson)["data"]["id"].asText()

        mockMvc.post("/api/v1/approvals/routes/$woRouteId/decisions") {
            with(authWithCsrf(apprAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("decision" to "APPROVE"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("COMPLETED") }
        }

        val woStatus = dsl.select(DSL.field(DSL.name("status"), String::class.java))
            .from(DSL.table(DSL.name("wms", "write_off_orders")))
            .where(DSL.field(DSL.name("id"), Long::class.javaObjectType).eq(woId))
            .fetchOne(0, String::class.java)
        assertEquals("APPROVED", woStatus)

        // DOCUMENT template for target version conflict & cancel test
        val docTplJson = mockMvc.post("/api/v1/approvals/templates") {
            with(authWithCsrf(adminAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "code" to "TPL_DC_${UUID.randomUUID().toString().take(6)}",
                    "name" to "Документ",
                    "targetType" to "DOCUMENT",
                    "stages" to listOf(
                        mapOf(
                            "stageNo" to 1,
                            "name" to "Проверка",
                            "decisionPolicy" to "ANY",
                            "assignees" to listOf(mapOf("type" to "USER", "userId" to approverId.toString()))
                        )
                    )
                )
            )
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        val docTplId = objectMapper.readTree(docTplJson)["data"]["id"].asText()

        val docRouteJson = mockMvc.post("/api/v1/approvals/routes") {
            with(authWithCsrf(adminAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("templateId" to docTplId, "targetType" to "DOCUMENT", "targetId" to docId.toString())
            )
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        val docRouteId = objectMapper.readTree(docRouteJson)["data"]["id"].asText()

        // Mutate document version behind the route's back
        dsl.update(DSL.table(DSL.name("dms", "documents")))
            .set(DSL.field(DSL.name("version"), Long::class.javaObjectType), 5L)
            .where(DSL.field(DSL.name("id"), Long::class.javaObjectType).eq(docId))
            .execute()

        mockMvc.post("/api/v1/approvals/routes/$docRouteId/decisions") {
            with(authWithCsrf(apprAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("decision" to "APPROVE"))
        }.andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("TARGET_VERSION_CONFLICT") }
        }

        // F014: Cancel route
        mockMvc.post("/api/v1/approvals/routes/$docRouteId/cancel") {
            with(authWithCsrf(adminAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("reason" to "Документ изменён"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("CANCELLED") }
            jsonPath("$.data.stages[0].status") { value("CANCELLED") }
        }

        // Start a new route after cancel and REJECT with comment
        val docRoute2Json = mockMvc.post("/api/v1/approvals/routes") {
            with(authWithCsrf(adminAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("templateId" to docTplId, "targetType" to "DOCUMENT", "targetId" to docId.toString())
            )
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        val docRoute2Id = objectMapper.readTree(docRoute2Json)["data"]["id"].asText()

        mockMvc.post("/api/v1/approvals/routes/$docRoute2Id/decisions") {
            with(authWithCsrf(apprAuth))
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("decision" to "REJECT", "comment" to "Неверные реквизиты"))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("REJECTED") }
            jsonPath("$.data.decisions[0].comment") { value("Неверные реквизиты") }
        }

        val notificationsCount = dsl.fetchCount(
            dsl.selectOne()
                .from(DSL.table(DSL.name("platform", "notifications")))
                .where(
                    DSL.field(DSL.name("user_id"), Long::class.javaObjectType).eq(adminId)
                        .and(DSL.field(DSL.name("type"), String::class.java).eq("APPROVAL_REJECTED"))
                )
        )
        assertTrue(notificationsCount >= 1)
    }
}
