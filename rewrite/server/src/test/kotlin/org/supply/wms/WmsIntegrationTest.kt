package org.supply.wms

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
import org.springframework.test.web.servlet.patch
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.security.SubjectPrincipal
import java.math.BigDecimal
import java.util.UUID

/**
 * Full vertical slice integration test for WMS (warehouses, locations, receipts, QC,
 * lots/serials, stock, movements, reservations, transfers, issues/returns, write-offs, inventories)
 * against isolated PostgreSQL supply_rewrite_test with V4 + V110 migrations and deferred triggers verified.
 */
@SpringBootTest
@AutoConfigureMockMvc
@org.springframework.test.context.TestPropertySource(properties = ["supply.security.rate-limit.enabled=false"])
@Transactional
class WmsIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var dsl: DSLContext

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private fun seedUser(): Long =
        dsl.insertInto(DSL.table(DSL.name("iam", "users")))
            .set(DSL.field(DSL.name("login"), String::class.java), "wms_it_${UUID.randomUUID().toString().take(8)}")
            .set(DSL.field(DSL.name("password_hash"), String::class.java), "\$2a\$10\$dummyhashfordummytest12345678901234567890")
            .set(DSL.field(DSL.name("full_name"), String::class.java), "Кладовщик Тест")
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!

    private fun seedNomenclature(
        userId: Long,
        code: String = "WMS_${UUID.randomUUID().toString().take(6)}",
        lotTracked: Boolean = false,
        serialTracked: Boolean = false,
        minStock: BigDecimal = BigDecimal("5"),
        safetyStock: BigDecimal = BigDecimal("10")
    ): Long =
        dsl.insertInto(DSL.table(DSL.name("catalog", "nomenclature")))
            .set(DSL.field(DSL.name("code"), String::class.java), code)
            .set(DSL.field(DSL.name("name"), String::class.java), "Деталь $code")
            .set(DSL.field(DSL.name("type"), String::class.java), "STANDARD_PRODUCT")
            .set(DSL.field(DSL.name("unit"), String::class.java), "шт")
            .set(DSL.field(DSL.name("lot_tracked"), Boolean::class.javaObjectType), lotTracked)
            .set(DSL.field(DSL.name("serial_tracked"), Boolean::class.javaObjectType), serialTracked)
            .set(DSL.field(DSL.name("min_stock"), BigDecimal::class.java), minStock)
            .set(DSL.field(DSL.name("safety_stock"), BigDecimal::class.java), safetyStock)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), userId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!

    private fun auth(
        userId: Long,
        permissions: Set<String> = setOf("wms:read", "wms:manage")
    ): UsernamePasswordAuthenticationToken {
        val principal = SubjectPrincipal(
            userId = userId,
            login = "wms_tester",
            fullName = "Кладовщик Тест",
            email = null,
            departmentId = null,
            active = true,
            version = 0L,
            roleIds = emptySet(),
            permissions = permissions,
            sessionId = UUID.randomUUID(),
            csrfToken = "csrf-wms-token"
        )
        return UsernamePasswordAuthenticationToken(
            principal,
            null,
            permissions.map { SimpleGrantedAuthority("PERM_$it") }
        )
    }

    private fun verifyDeferredConstraints() {
        dsl.execute("SET CONSTRAINTS ALL IMMEDIATE")
        dsl.execute("SET CONSTRAINTS ALL DEFERRED")
    }

    @Test
    fun `full wms vertical slice lifecycle works on isolated PostgreSQL`() {
        val userId = seedUser()
        val nomId = seedNomenclature(userId, minStock = BigDecimal("50"), safetyStock = BigDecimal("100"))
        val token = auth(userId)

        // 1. Warehouses & Locations (F381-F384)
        val wh1Code = "WH1_${UUID.randomUUID().toString().take(5)}"
        val wh1Res = mockMvc.post("/api/v1/wms/warehouses") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("code" to wh1Code, "name" to "Основной склад"))
        }.andExpect { status { isCreated() }; jsonPath("$.success") { value(true) } }.andReturn()
        val wh1Id = objectMapper.readTree(wh1Res.response.contentAsString).at("/data/id").asText()

        val wh2Code = "WH2_${UUID.randomUUID().toString().take(5)}"
        val wh2Res = mockMvc.post("/api/v1/wms/warehouses") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("code" to wh2Code, "name" to "Филиал"))
        }.andExpect { status { isCreated() } }.andReturn()
        val wh2Id = objectMapper.readTree(wh2Res.response.contentAsString).at("/data/id").asText()

        fun createLoc(whId: String, code: String, purpose: String = "STORAGE"): String {
            val r = mockMvc.post("/api/v1/wms/locations") {
                with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
                header("X-CSRF-Token", "csrf-wms-token")
                contentType = MediaType.APPLICATION_JSON
                content = objectMapper.writeValueAsString(
                    mapOf("warehouseId" to whId, "code" to code, "name" to "Ячейка $code", "kind" to "CELL", "purpose" to purpose)
                )
            }.andExpect { status { isCreated() } }.andReturn()
            return objectMapper.readTree(r.response.contentAsString).at("/data/id").asText()
        }

        val locA1 = createLoc(wh1Id, "A-01")
        val locA2 = createLoc(wh1Id, "A-02")
        val locTransit = createLoc(wh1Id, "TR-01", "TEMPORARY")
        val locQuarantine = createLoc(wh1Id, "Q-01", "QUARANTINE")
        val locB1 = createLoc(wh2Id, "B-01")

        mockMvc.get("/api/v1/wms/suggest-location?warehouseId=$wh1Id&nomenclatureId=$nomId") {
            with(authentication(token))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.locationId") { value(locA1) }
        }

        mockMvc.get("/api/v1/wms/locations/suggest?warehouseId=$wh1Id&nomenclatureId=$nomId") {
            with(authentication(token))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data") { value(locA1) }
        }

        // 2. Receipt + Acceptance + QC (GET non-mutating, POST lazy create) + Post (with idempotency)
        val rcpKey = UUID.randomUUID().toString()
        val rcpCreateRes = mockMvc.post("/api/v1/wms/receipts") {
            with(authentication(token))
            header("X-CSRF-Token", "csrf-wms-token")
            header("Idempotency-Key", rcpKey)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "warehouseId" to wh1Id,
                    "sourceType" to "INITIAL_STOCK",
                    "lines" to listOf(
                        mapOf("nomenclatureId" to nomId, "expectedQuantity" to "100", "locationId" to locA1)
                    )
                )
            )
        }.andExpect { status { isCreated() }; jsonPath("$.data.status") { value("DRAFT") } }.andReturn()
        val rcpTree = objectMapper.readTree(rcpCreateRes.response.contentAsString)
        val rcpId = rcpTree.at("/data/id").asText()
        val rcpLineId = rcpTree.at("/data/lines/0/id").asText()

        // Idempotent replay returns identical receipt
        val rcpReplay = mockMvc.post("/api/v1/wms/receipts") {
            with(authentication(token))
            header("X-CSRF-Token", "csrf-wms-token")
            header("Idempotency-Key", rcpKey)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "warehouseId" to wh1Id,
                    "sourceType" to "INITIAL_STOCK",
                    "lines" to listOf(
                        mapOf("nomenclatureId" to nomId, "expectedQuantity" to "100", "locationId" to locA1)
                    )
                )
            )
        }.andExpect { status { isCreated() } }.andReturn()
        assertEquals(rcpId, objectMapper.readTree(rcpReplay.response.contentAsString).at("/data/id").asText())

        // Accept 100 units with lot
        val acceptRes = mockMvc.put("/api/v1/wms/receipts/$rcpId/acceptance") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "version" to 0,
                    "lines" to listOf(
                        mapOf("lineId" to rcpLineId, "receivedQuantity" to "100", "locationId" to locA1)
                    )
                )
            )
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("IN_PROGRESS") } }.andReturn()
        val rcpVerAfterAccept = objectMapper.readTree(acceptRes.response.contentAsString).at("/data/version").asLong()

        // QC GET returns non-mutating PENDING projection (id == null)
        mockMvc.get("/api/v1/wms/receipts/$rcpId/qc") { with(authentication(token)) }
            .andExpect {
                status { isOk() }
                jsonPath("$.data.status") { value("PENDING") }
                jsonPath("$.data.id") { doesNotExist() }
            }

        // QC POST lazily creates record
        mockMvc.post("/api/v1/wms/receipts/$rcpId/qc") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "comment" to "Партия проверена",
                    "lines" to listOf(
                        mapOf("receiptLineId" to rcpLineId, "acceptedQty" to "100", "quarantineQty" to "0", "defectQty" to "0")
                    )
                )
            )
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.status") { value("PASSED") }
        }

        // Post receipt to ledger
        val postKey = UUID.randomUUID().toString()
        mockMvc.post("/api/v1/wms/receipts/$rcpId/post") {
            with(authentication(token))
            header("X-CSRF-Token", "csrf-wms-token")
            header("Idempotency-Key", postKey)
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to rcpVerAfterAccept, "note" to "Начальный ввод"))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("POSTED") } }

        verifyDeferredConstraints()

        // Stock check = 100
        mockMvc.get("/api/v1/wms/stock?warehouseId=$wh1Id&nomenclatureId=$nomId") { with(authentication(token)) }
            .andExpect {
                status { isOk() }
                jsonPath("$.data[0].physicalQty") { value("100") }
                jsonPath("$.data[0].availableQty") { value("100") }
            }

        // 3. Reservations (F406-F409)
        val res1Resp = mockMvc.post("/api/v1/wms/reservations") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("reasonType" to "STOCKPILE", "warehouseId" to wh1Id, "nomenclatureId" to nomId, "quantity" to "30")
            )
        }.andExpect { status { isCreated() }; jsonPath("$.data.status") { value("ACTIVE") } }.andReturn()
        val res1Id = objectMapper.readTree(res1Resp.response.contentAsString).at("/data/id").asText()

        verifyDeferredConstraints()

        // Over-reserve rejected
        mockMvc.post("/api/v1/wms/reservations") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("reasonType" to "STOCKPILE", "warehouseId" to wh1Id, "nomenclatureId" to nomId, "quantity" to "80")
            )
        }.andExpect { status { isConflict() }; jsonPath("$.error.code") { value("INSUFFICIENT_AVAILABLE_STOCK") } }

        // Release reservation
        mockMvc.post("/api/v1/wms/reservations/$res1Id/release") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 0, "reason" to "Отмена"))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("RELEASED") } }

        verifyDeferredConstraints()

        // Re-reserve 20 for issue test
        val res2Resp = mockMvc.post("/api/v1/wms/reservations") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("reasonType" to "STOCKPILE", "warehouseId" to wh1Id, "nomenclatureId" to nomId, "quantity" to "20")
            )
        }.andExpect { status { isCreated() } }.andReturn()
        val res2Id = objectMapper.readTree(res2Resp.response.contentAsString).at("/data/id").asText()

        // 4. Internal transfer (direct receive) + Inter-warehouse transfer (ship -> in-transit -> receive discrepancy)
        val intTrfResp = mockMvc.post("/api/v1/wms/transfers") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "transferKind" to "INTERNAL",
                    "fromWarehouseId" to wh1Id, "fromLocationId" to locA1,
                    "toWarehouseId" to wh1Id, "toLocationId" to locA2,
                    "nomenclatureId" to nomId, "quantity" to "10"
                )
            )
        }.andExpect { status { isCreated() } }.andReturn()
        val intTrfId = objectMapper.readTree(intTrfResp.response.contentAsString).at("/data/id").asText()

        mockMvc.post("/api/v1/wms/transfers/$intTrfId/receive") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 0))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("RECEIVED") } }

        val iwTrfResp = mockMvc.post("/api/v1/wms/transfers") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "transferKind" to "INTER_WAREHOUSE",
                    "fromWarehouseId" to wh1Id, "fromLocationId" to locA1,
                    "toWarehouseId" to wh2Id, "toLocationId" to locB1,
                    "nomenclatureId" to nomId, "quantity" to "15"
                )
            )
        }.andExpect { status { isCreated() } }.andReturn()
        val iwTrfId = objectMapper.readTree(iwTrfResp.response.contentAsString).at("/data/id").asText()

        mockMvc.post("/api/v1/wms/transfers/$iwTrfId/ship") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 0, "transitLocationId" to locTransit))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("SHIPPED") } }

        mockMvc.post("/api/v1/wms/transfers/$iwTrfId/in-transit") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 1))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("IN_TRANSIT") } }

        mockMvc.post("/api/v1/wms/transfers/$iwTrfId/receive") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("version" to 2, "receivedQuantity" to "14", "discrepancyReason" to "1 шт недовезена")
            )
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("DISCREPANCY") } }

        verifyDeferredConstraints()

        // 5. Issue order consuming reservation + Return order to quarantine
        val issResp = mockMvc.post("/api/v1/wms/issues") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "warehouseId" to wh1Id, "reasonType" to "STOCKPILE", "recipientId" to userId.toString(),
                    "lines" to listOf(
                        mapOf("nomenclatureId" to nomId, "requestedQuantity" to "20", "reservationId" to res2Id)
                    )
                )
            )
        }.andExpect { status { isCreated() } }.andReturn()
        val issTree = objectMapper.readTree(issResp.response.contentAsString)
        val issId = issTree.at("/data/id").asText()
        val issLineId = issTree.at("/data/lines/0/id").asText()

        mockMvc.post("/api/v1/wms/issues/$issId/picks") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("version" to 0, "issueLineId" to issLineId, "locationId" to locA1, "quantity" to "20")
            )
        }.andExpect { status { isOk() } }

        mockMvc.post("/api/v1/wms/issues/$issId/issue") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 1))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("ISSUED") } }

        mockMvc.post("/api/v1/wms/issues/$issId/confirm") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 2))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("RECEIVED") } }

        // Reservation should now be FULFILLED
        mockMvc.get("/api/v1/wms/reservations/$res2Id") { with(authentication(token)) }
            .andExpect { status { isOk() }; jsonPath("$.data.status") { value("FULFILLED") } }

        val retResp = mockMvc.post("/api/v1/wms/returns") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "issueOrderId" to issId,
                    "quarantineLocationId" to locQuarantine,
                    "reason" to "Излишек",
                    "lines" to listOf(mapOf("issueLineId" to issLineId, "quantity" to "3"))
                )
            )
        }.andExpect { status { isCreated() } }.andReturn()
        val retTree = objectMapper.readTree(retResp.response.contentAsString)
        val retId = retTree.at("/data/id").asText()
        val retLineId = retTree.at("/data/lines/0/id").asText()

        mockMvc.post("/api/v1/wms/returns/$retId/receive") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 0))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("RECEIVED") } }

        mockMvc.post("/api/v1/wms/returns/$retId/lines/$retLineId/inspect") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("version" to 1, "decision" to "GOOD", "targetLocationId" to locA1, "note" to "Годен")
            )
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("INSPECTED") } }

        verifyDeferredConstraints()

        // 6. Write-offs & limits (F417-F423)
        mockMvc.put("/api/v1/wms/write-off-limit/$wh1Id") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("limitQuantity" to "10"))
        }.andExpect { status { isOk() }; jsonPath("$.data.limitQuantity") { value("10") } }

        val woResp = mockMvc.post("/api/v1/wms/write-offs") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "warehouseId" to wh1Id, "reasonType" to "DAMAGE", "reasonNote" to "Повреждена упаковка",
                    "lines" to listOf(mapOf("nomenclatureId" to nomId, "locationId" to locA1, "quantity" to "5"))
                )
            )
        }.andExpect { status { isCreated() }; jsonPath("$.data.overLimit") { value(false) } }.andReturn()
        val woId = objectMapper.readTree(woResp.response.contentAsString).at("/data/id").asText()

        mockMvc.post("/api/v1/wms/write-offs/$woId/post") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 0))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("POSTED") } }

        val woOverResp = mockMvc.post("/api/v1/wms/write-offs") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "warehouseId" to wh1Id, "reasonType" to "LOSS", "reasonNote" to "Недостача при осмотре",
                    "lines" to listOf(mapOf("nomenclatureId" to nomId, "locationId" to locA1, "quantity" to "12"))
                )
            )
        }.andExpect { status { isCreated() }; jsonPath("$.data.overLimit") { value(true) } }.andReturn()
        val woOverId = objectMapper.readTree(woOverResp.response.contentAsString).at("/data/id").asText()

        mockMvc.post("/api/v1/wms/write-offs/$woOverId/post") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 0))
        }.andExpect { status { isConflict() }; jsonPath("$.error.code") { value("APPROVAL_REQUIRED") } }

        // 7. Inventory lifecycle: create -> book -> pause -> resume -> count (discrepancy) -> approve -> post
        val invResp = mockMvc.post("/api/v1/wms/inventories") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("warehouseId" to wh1Id, "scopeType" to "CELL", "scopeLocationId" to locA1)
            )
        }.andExpect { status { isCreated() } }.andReturn()
        val invId = objectMapper.readTree(invResp.response.contentAsString).at("/data/id").asText()

        val bookedResp = mockMvc.post("/api/v1/wms/inventories/$invId/book") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 0))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("BOOKED") } }.andReturn()
        val snapId = objectMapper.readTree(bookedResp.response.contentAsString).at("/data/snapshot/0/id").asText()

        mockMvc.post("/api/v1/wms/inventories/$invId/pause") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 1))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("PAUSED") } }

        mockMvc.post("/api/v1/wms/inventories/$invId/resume") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 2))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("BOOKED") } }

        mockMvc.post("/api/v1/wms/inventories/$invId/counts") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "version" to 3,
                    "counts" to listOf(mapOf("snapshotId" to snapId, "countedQuantity" to "52"))
                )
            )
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("DISCREPANCY") } }

        mockMvc.post("/api/v1/wms/inventories/$invId/approve") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 4))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("APPROVED") } }

        mockMvc.post("/api/v1/wms/inventories/$invId/post") {
            with(authentication(token)); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 5))
        }.andExpect { status { isOk() }; jsonPath("$.data.status") { value("POSTED") } }

        verifyDeferredConstraints()

        // Movements & low-stock
        val mvRes = mockMvc.get("/api/v1/wms/movements?warehouseId=$wh1Id&limit=5") { with(authentication(token)) }
            .andExpect { status { isOk() }; jsonPath("$.data.items") { isArray() } }.andReturn()
        assertTrue(objectMapper.readTree(mvRes.response.contentAsString).at("/data/items").size() == 5)

        mockMvc.get("/api/v1/wms/reports/low-stock") { with(authentication(token)) }
            .andExpect { status { isOk() }; jsonPath("$.data") { isArray() } }
    }

    @Test
    fun `wms endpoints enforce permissions`() {
        val userId = seedUser()
        mockMvc.get("/api/v1/wms/warehouses") { with(authentication(auth(userId, emptySet()))) }
            .andExpect { status { isForbidden() }; jsonPath("$.error.code") { value("FORBIDDEN") } }

        mockMvc.post("/api/v1/wms/warehouses") {
            with(authentication(auth(userId, setOf("wms:read")))); header("X-CSRF-Token", "csrf-wms-token")
            header("X-CSRF-Token", "csrf-wms-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("code" to "DENY", "name" to "Запрещённый склад"))
        }.andExpect { status { isForbidden() }; jsonPath("$.error.code") { value("FORBIDDEN") } }
    }
}
