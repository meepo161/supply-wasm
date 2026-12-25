package org.supply.production

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.exception.DataAccessException
import org.jooq.impl.DSL
import org.junit.jupiter.api.Assertions.assertEquals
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
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.security.SubjectPrincipal
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.UUID

/**
 * Интеграционный тест вертикального среза production (BOM, производство, отгрузка,
 * материалы, инженерные изменения, несоответствия) на изолированной БД supply_rewrite_test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@TestPropertySource(
    properties = [
        "spring.flyway.schemas=iam,platform,catalog,planning,wms,crm,dms,production",
        "supply.security.rate-limit.enabled=false"
    ]
)
class ProductionIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var dsl: DSLContext

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private fun auth(userId: Long, perms: Set<String>): org.springframework.test.web.servlet.request.RequestPostProcessor {
        val principal = SubjectPrincipal(
            userId = userId,
            login = "prd_user_$userId",
            fullName = "Тестовый пользователь $userId",
            email = null,
            departmentId = null,
            active = true,
            version = 0L,
            roleIds = emptySet(),
            permissions = perms,
            sessionId = UUID.randomUUID(),
            csrfToken = "csrf-prd-it"
        )
        val authorities = perms.map { SimpleGrantedAuthority("PERM_$it") }
        val authProcessor = authentication(UsernamePasswordAuthenticationToken(principal, null, authorities))
        return org.springframework.test.web.servlet.request.RequestPostProcessor { request ->
            request.addHeader("X-CSRF-Token", "csrf-prd-it")
            authProcessor.postProcessRequest(request)
        }
    }

    private val allPerms = setOf(
        "bom:create", "bom:read_any", "bom:update", "bom:approve", "bom:delete_draft", "bom:explode",
        "production:read", "production:manage",
        "wms:post"
    )

    private fun seedUser(suffix: String): Long =
        dsl.insertInto(DSL.table(DSL.name("iam", "users")))
            .set(DSL.field(DSL.name("login"), String::class.java), "prd_${suffix}_${UUID.randomUUID().toString().take(8)}")
            .set(DSL.field(DSL.name("password_hash"), String::class.java), "synthetic-hash")
            .set(DSL.field(DSL.name("full_name"), String::class.java), "Синтетический пользователь $suffix")
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!

    private fun seedProject(userId: Long): Long =
        dsl.insertInto(DSL.table(DSL.name("planning", "projects")))
            .set(DSL.field(DSL.name("number"), String::class.java), "PRJ-${UUID.randomUUID().toString().take(6).uppercase()}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Тестовый проект производства")
            .set(DSL.field(DSL.name("owner_id"), Long::class.javaObjectType), userId)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), userId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!

    private fun seedNomenclature(suffix: String, createdBy: Long, unit: String = "шт"): Long {
        val catId = dsl.insertInto(DSL.table(DSL.name("catalog", "nomenclature_categories")))
            .set(DSL.field(DSL.name("code"), String::class.java), "CAT-${UUID.randomUUID().toString().take(6).uppercase()}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Категория $suffix")
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), createdBy)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!

        return dsl.insertInto(DSL.table(DSL.name("catalog", "nomenclature")))
            .set(DSL.field(DSL.name("code"), String::class.java), "NOM-${UUID.randomUUID().toString().take(6).uppercase()}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Позиция $suffix")
            .set(DSL.field(DSL.name("type"), String::class.java), "MATERIAL")
            .set(DSL.field(DSL.name("category_id"), Long::class.javaObjectType), catId)
            .set(DSL.field(DSL.name("unit"), String::class.java), unit)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), createdBy)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!
    }

    private fun seedWarehouseAndLocation(createdBy: Long, purpose: String = "STORAGE"): Pair<Long, Long> {
        val whId = dsl.insertInto(DSL.table(DSL.name("wms", "warehouses")))
            .set(DSL.field(DSL.name("code"), String::class.java), "WH-${UUID.randomUUID().toString().take(6).uppercase()}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Склад тестовый $purpose")
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), createdBy)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!

        val locId = dsl.insertInto(DSL.table(DSL.name("wms", "storage_locations")))
            .set(DSL.field(DSL.name("warehouse_id"), Long::class.javaObjectType), whId)
            .set(DSL.field(DSL.name("code"), String::class.java), "LOC-${UUID.randomUUID().toString().take(6).uppercase()}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Ячейка $purpose")
            .set(DSL.field(DSL.name("kind"), String::class.java), "CELL")
            .set(DSL.field(DSL.name("purpose"), String::class.java), purpose)
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), createdBy)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!
        return whId to locId
    }

    private fun seedStock(locationId: Long, nomId: Long, qty: BigDecimal) {
        val posId = dsl.insertInto(DSL.table(DSL.name("wms", "position")))
            .set(DSL.field(DSL.name("location_id"), Long::class.javaObjectType), locationId)
            .set(DSL.field(DSL.name("nomenclature_id"), Long::class.javaObjectType), nomId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!

        dsl.insertInto(DSL.table(DSL.name("wms", "balance")))
            .set(DSL.field(DSL.name("position_id"), Long::class.javaObjectType), posId)
            .set(DSL.field(DSL.name("physical_qty"), BigDecimal::class.java), qty)
            .set(DSL.field(DSL.name("reserved_qty"), BigDecimal::class.java), BigDecimal.ZERO)
            .set(DSL.field(DSL.name("version"), Long::class.javaObjectType), 0L)
            .set(DSL.field(DSL.name("updated_at"), OffsetDateTime::class.java), OffsetDateTime.now())
            .execute()
    }

    private fun parseData(content: String): JsonNode = objectMapper.readTree(content).get("data")

    @Test
    fun `full bom lifecycle including explode diff where-used and optimistic lock`() {
        val userId = seedUser("bom")
        val nomA = seedNomenclature("A", userId)
        val nomB = seedNomenclature("B", userId)
        val userAuth = auth(userId, allPerms)

        // F049 create model
        val modelRes = mockMvc.post("/api/v1/bom/models") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"code":"MDL-${UUID.randomUUID().toString().take(6)}","name":"Изделие Альфа","nomenclatureId":"$nomA"}"""
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        val modelId = parseData(modelRes).get("id").asText()

        // F052 optimistic lock conflict
        mockMvc.put("/api/v1/bom/models/$modelId") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"version":"9","name":"Устаревшая версия"}"""
        }.andExpect { status { isConflict() } }

        // F053 create revision v1
        val rev1Res = mockMvc.post("/api/v1/bom/models/$modelId/revisions") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"revisionNumber":"1.0","name":"Ревизия 1"}"""
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        val rev1Id = parseData(rev1Res).get("id").asText()

        // F062 add line with loss 10%, rate 1.5, qty 2
        val lineRes = mockMvc.post("/api/v1/bom/revisions/$rev1Id/lines") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"childNomenclatureId":"$nomB","quantity":"2","unit":"шт","consumptionRate":"1.5","lossPct":"10"}"""
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        val lineId = parseData(lineRes).get("id").asText()

        // F063 update line and F065 explode with stock excluding quarantine
        val (_, storageLocId) = seedWarehouseAndLocation(userId, "STORAGE")
        val (_, quarLocId) = seedWarehouseAndLocation(userId, "QUARANTINE")
        seedStock(storageLocId, nomB, BigDecimal("4"))
        seedStock(quarLocId, nomB, BigDecimal("99")) // must be excluded!

        val explodeRes = mockMvc.post("/api/v1/bom/revisions/$rev1Id/explode") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"quantity":"3"}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString
        val totals = parseData(explodeRes).get("totals")
        assertEquals(1, totals.size())
        assertEquals("10", totals[0].get("requiredQuantity").asText())
        assertEquals("4", totals[0].get("availableStock").asText())
        assertEquals("6", totals[0].get("deficitQuantity").asText())

        // F067 where-used
        val wuRes = mockMvc.get("/api/v1/bom/nomenclature/$nomB/where-used") {
            with(userAuth)
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString
        assertEquals(1, parseData(wuRes).size())

        // F056 copy revision -> v2
        val rev2Res = mockMvc.post("/api/v1/bom/revisions/$rev1Id/copy") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"revisionNumber":"2.0","name":"Ревизия 2"}"""
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        val rev2Id = parseData(rev2Res).get("id").asText()

        // F066 diff
        val diffRes = mockMvc.get("/api/v1/bom/revisions/$rev1Id/diff?otherId=$rev2Id") {
            with(userAuth)
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString
        assertEquals("UNCHANGED", parseData(diffRes).get("items")[0].get("changeType").asText())

        // Approve & activate v1, then approve & activate v2 (v1 becomes REPLACED)
        val rev1Get = parseData(mockMvc.get("/api/v1/bom/revisions/$rev1Id") { with(userAuth) }.andReturn().response.contentAsString)
        mockMvc.post("/api/v1/bom/revisions/$rev1Id/approve") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"version":"${rev1Get.get("version").asText()}"}"""
        }.andExpect { status { isOk() } }

        val rev1Approved = parseData(mockMvc.get("/api/v1/bom/revisions/$rev1Id") { with(userAuth) }.andReturn().response.contentAsString)
        mockMvc.post("/api/v1/bom/revisions/$rev1Id/activate") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"version":"${rev1Approved.get("version").asText()}"}"""
        }.andExpect { status { isOk() } }

        // Cannot delete line on ACTIVE revision
        mockMvc.delete("/api/v1/bom/revisions/$rev1Id/lines/$lineId") {
            with(userAuth)
        }.andExpect { status { isConflict() } }

        // Activate v2 -> v1 must become REPLACED
        mockMvc.post("/api/v1/bom/revisions/$rev2Id/approve") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"version":"0"}"""
        }.andExpect { status { isOk() } }
        mockMvc.post("/api/v1/bom/revisions/$rev2Id/activate") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"version":"1"}"""
        }.andExpect { status { isOk() } }

        val rev1After = parseData(mockMvc.get("/api/v1/bom/revisions/$rev1Id") { with(userAuth) }.andReturn().response.contentAsString)
        assertEquals("REPLACED", rev1After.get("status").asText())
    }

    @Test
    fun `production order materials allocation consumption instance quality gate and shipment`() {
        val userId = seedUser("prd")
        val projectId = seedProject(userId)
        val nomComp = seedNomenclature("COMP", userId)
        val (whId, storageLocId) = seedWarehouseAndLocation(userId, "STORAGE")
        val (quarWhId, quarLocId) = seedWarehouseAndLocation(userId, "QUARANTINE")
        seedStock(storageLocId, nomComp, BigDecimal("20"))
        seedStock(quarLocId, nomComp, BigDecimal("5"))
        val userAuth = auth(userId, allPerms)

        // Create model + revision + line + approve
        val modelId = parseData(mockMvc.post("/api/v1/bom/models") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"code":"M-${UUID.randomUUID().toString().take(6)}","name":"Блок Б"}"""
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString).get("id").asText()

        val revId = parseData(mockMvc.post("/api/v1/bom/models/$modelId/revisions") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"revisionNumber":"1","name":"Основная"}"""
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString).get("id").asText()

        mockMvc.post("/api/v1/bom/revisions/$revId/lines") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"childNomenclatureId":"$nomComp","quantity":"3","unit":"шт","lossPct":"0"}"""
        }.andExpect { status { isCreated() } }

        // Cannot create order with DRAFT revision
        mockMvc.post("/api/v1/production/orders") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"projectId":"$projectId","productModelId":"$modelId","bomRevisionId":"$revId","plannedQuantity":2,"responsibleId":"$userId"}"""
        }.andExpect { status { isConflict() } }

        val revVer = parseData(mockMvc.get("/api/v1/bom/revisions/$revId") { with(userAuth) }.andReturn().response.contentAsString).get("version").asText()
        mockMvc.post("/api/v1/bom/revisions/$revId/approve") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"version":"$revVer"}"""
        }.andExpect { status { isOk() } }

        // F200 create order with Idempotency-Key + stages
        val idemKey = UUID.randomUUID().toString()
        val orderBody = """{"projectId":"$projectId","productModelId":"$modelId","bomRevisionId":"$revId","plannedQuantity":2,"responsibleId":"$userId","stages":[{"stageType":"ASSEMBLY","name":"Сборка","sequence":1},{"stageType":"TEST","name":"Испытания","sequence":2}]}"""
        val orderRes = mockMvc.post("/api/v1/production/orders") {
            with(userAuth)
            header("Idempotency-Key", idemKey)
            contentType = MediaType.APPLICATION_JSON
            content = orderBody
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        val order = parseData(orderRes)
        val orderId = order.get("id").asText()
        val stage1Id = order.get("stages")[0].get("id").asText()
        val stage2Id = order.get("stages")[1].get("id").asText()

        // Replay with same key returns same order
        val replayRes = mockMvc.post("/api/v1/production/orders") {
            with(userAuth)
            header("Idempotency-Key", idemKey)
            contentType = MediaType.APPLICATION_JSON
            content = orderBody
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString
        assertEquals(orderId, parseData(replayRes).get("id").asText())

        // F191 init materials from BOM (2 * 3 = 6)
        val mats = parseData(mockMvc.post("/api/v1/production/orders/$orderId/materials/init-from-bom") {
            with(userAuth)
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString)
        val matId = mats[0].get("id").asText()
        assertEquals("6", mats[0].get("requiredQuantity").asText())

        // F192 allocate blocks QUARANTINE
        mockMvc.post("/api/v1/production/orders/$orderId/materials/$matId/allocate") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"warehouseId":"$quarWhId","locationId":"$quarLocId"}"""
        }.andExpect { status { isConflict() } }

        // F192 allocate succeeds on STORAGE
        val allocated = parseData(mockMvc.post("/api/v1/production/orders/$orderId/materials/$matId/allocate") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"warehouseId":"$whId","locationId":"$storageLocId"}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString)
        assertEquals("ALLOCATED", allocated.get("status").asText())
        assertEquals("6", allocated.get("allocatedQuantity").asText())

        // F193 consume partial (2) then rest (4) -> FULFILLED; > allocated rejected
        val partial = parseData(mockMvc.post("/api/v1/production/orders/$orderId/materials/$matId/consume") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"quantity":"2"}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString)
        assertEquals("PARTIAL", partial.get("status").asText())

        mockMvc.post("/api/v1/production/orders/$orderId/materials/$matId/consume") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"quantity":"5"}"""
        }.andExpect { status { isConflict() } }

        val fulfilled = parseData(mockMvc.post("/api/v1/production/orders/$orderId/materials/$matId/consume") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"quantity":"4"}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString)
        assertEquals("FULFILLED", fulfilled.get("status").asText())

        // Order lifecycle: plan -> start (activates stage 1) -> hold -> resume
        var ver = parseData(mockMvc.get("/api/v1/production/orders/$orderId") { with(userAuth) }.andReturn().response.contentAsString).get("version").asText()
        ver = parseData(mockMvc.post("/api/v1/production/orders/$orderId/plan") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON; content = """{"version":"$ver"}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString).get("version").asText()

        val started = parseData(mockMvc.post("/api/v1/production/orders/$orderId/start") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON; content = """{"version":"$ver"}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString)
        assertEquals("IN_PROGRESS", started.get("status").asText())
        assertEquals("IN_PROGRESS", started.get("stages")[0].get("status").asText())
        ver = started.get("version").asText()

        ver = parseData(mockMvc.post("/api/v1/production/orders/$orderId/hold") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON; content = """{"version":"$ver"}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString).get("version").asText()

        ver = parseData(mockMvc.post("/api/v1/production/orders/$orderId/resume") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON; content = """{"version":"$ver"}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString).get("version").asText()

        // Complete stage 1, skip stage 2
        mockMvc.post("/api/v1/production/orders/$orderId/stages/$stage1Id/complete") {
            with(userAuth)
        }.andExpect { status { isOk() } }
        ver = parseData(mockMvc.post("/api/v1/production/orders/$orderId/stages/$stage2Id/skip") {
            with(userAuth)
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString).get("version").asText()

        // Complete order with 2 unique serial numbers
        val sn1 = "SN-${UUID.randomUUID().toString().take(8).uppercase()}"
        val sn2 = "SN-${UUID.randomUUID().toString().take(8).uppercase()}"
        ver = parseData(mockMvc.post("/api/v1/production/orders/$orderId/complete") {
            with(userAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"version":"$ver","actualQuantity":2,"serialNumbers":["$sn1","$sn2"]}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString).get("version").asText()

        mockMvc.post("/api/v1/production/orders/$orderId/close") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON; content = """{"version":"$ver"}"""
        }.andExpect { status { isOk() } }

        val instances = parseData(mockMvc.get("/api/v1/production/orders/$orderId/instances") { with(userAuth) }.andReturn().response.contentAsString)
        assertEquals(2, instances.size())
        val instId = instances[0].get("id").asText()

        // F215 failed test blocks accept; repeat GOOD resolves
        mockMvc.post("/api/v1/production/instances/$instId/tests") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON
            content = """{"testName":"Проверка питания","result":"NOT_GOOD"}"""
        }.andExpect { status { isCreated() } }

        mockMvc.post("/api/v1/production/instances/$instId/accept") { with(userAuth) }
            .andExpect { status { isConflict() } }

        mockMvc.post("/api/v1/production/instances/$instId/tests") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON
            content = """{"testName":"Проверка питания","result":"GOOD"}"""
        }.andExpect { status { isCreated() } }

        // F217 software
        mockMvc.post("/api/v1/production/instances/$instId/software") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON
            content = """{"name":"Firmware","version":"1.2.3"}"""
        }.andExpect { status { isCreated() } }

        // F219 accept succeeds
        mockMvc.post("/api/v1/production/instances/$instId/accept") { with(userAuth) }
            .andExpect { status { isOk() } }

        // Critical remark added BETWEEN accept and ship MUST block ship (07 §Производство и отгрузка)
        val remarkDetail = parseData(mockMvc.post("/api/v1/production/instances/$instId/remarks") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON
            content = """{"title":"Обрыв контакта","severity":"CRITICAL","blocking":true}"""
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString)
        val remarkId = remarkDetail.get("remarks")[0].get("id").asText()

        mockMvc.post("/api/v1/production/instances/$instId/ship") { with(userAuth) }
            .andExpect { status { isConflict() } }

        // Resolve remark -> ship succeeds
        mockMvc.post("/api/v1/production/instances/$instId/remarks/$remarkId/resolve") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON
            content = """{"resolutionNote":"Контакт восстановлен"}"""
        }.andExpect { status { isOk() } }

        val shipped = parseData(mockMvc.post("/api/v1/production/instances/$instId/ship") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON
            content = """{"note":"Отгружено клиенту"}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString)
        assertEquals("SHIPPED", shipped.get("instance").get("status").asText())

        // Post-ship test rejected
        mockMvc.post("/api/v1/production/instances/$instId/tests") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON
            content = """{"testName":"Лишний тест","result":"GOOD"}"""
        }.andExpect { status { isConflict() } }

        // F195–F196 Engineering change
        val eco = parseData(mockMvc.post("/api/v1/production/orders/$orderId/engineering-changes") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON
            content = """{"toRevisionId":"$revId","reason":"Замена компонента"}"""
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString)
        val ecoId = eco.get("id").asText()
        val ecoDecided = parseData(mockMvc.post("/api/v1/production/engineering-changes/$ecoId/decide") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON
            content = """{"version":"0","decision":"APPROVED","decisionNote":"Одобрено"}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString)
        assertEquals("APPROVED", ecoDecided.get("status").asText())

        // F197–F199 Nonconformity + append-only history guard
        val nc = parseData(mockMvc.post("/api/v1/production/nonconformities") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON
            content = """{"objectType":"ORDER","objectId":"$orderId","title":"Отклонение корпуса","severity":"MAJOR"}"""
        }.andExpect { status { isCreated() } }.andReturn().response.contentAsString)
        val ncId = nc.get("id").asText()
        val ncNext = parseData(mockMvc.post("/api/v1/production/nonconformities/$ncId/transition") {
            with(userAuth); contentType = MediaType.APPLICATION_JSON
            content = """{"version":"0","toStatus":"UNDER_REVIEW","note":"Взято в разбор"}"""
        }.andExpect { status { isOk() } }.andReturn().response.contentAsString)
        assertEquals("UNDER_REVIEW", ncNext.get("status").asText())
        assertEquals(2, ncNext.get("history").size())

        // Verify append-only trigger on nonconformity_history
        val histId = ncNext.get("history")[0].get("id").asLong()
        assertThrows(DataAccessException::class.java) {
            dsl.update(DSL.table(DSL.name("production", "nonconformity_history")))
                .set(DSL.field(DSL.name("note"), String::class.java), "tamper")
                .where(DSL.field(DSL.name("id"), Long::class.javaObjectType).eq(histId))
                .execute()
        }
    }

    @Test
    fun `rbac denies access without required permissions`() {
        val userId = seedUser("norbac")
        val noPermAuth = auth(userId, emptySet())

        mockMvc.get("/api/v1/bom/models") { with(noPermAuth) }.andExpect { status { isForbidden() } }
        mockMvc.get("/api/v1/production/orders") { with(noPermAuth) }.andExpect { status { isForbidden() } }
        mockMvc.post("/api/v1/production/orders") {
            with(noPermAuth)
            contentType = MediaType.APPLICATION_JSON
            content = """{"projectId":"1","productModelId":"1","bomRevisionId":"1","plannedQuantity":1,"responsibleId":"$userId"}"""
        }.andExpect { status { isForbidden() } }
    }
}
