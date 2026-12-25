package org.supply.catalog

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
import java.math.BigDecimal
import java.util.UUID

/**
 * Интеграционный тест вертикального среза catalog (F172–F182)
 * на изолированной БД supply_rewrite_test с полным откатом транзакции.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CatalogIntegrationTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @Autowired
    private lateinit var dsl: DSLContext

    @Autowired
    private lateinit var objectMapper: ObjectMapper

    private fun seedUser(): Long =
        dsl.insertInto(DSL.table(DSL.name("iam", "users")))
            .set(DSL.field(DSL.name("login"), String::class.java), "cat_it_${UUID.randomUUID().toString().take(8)}")
            .set(DSL.field(DSL.name("password_hash"), String::class.java), "\$2a\$10\$dummyhashfordummytest12345678901234567890")
            .set(DSL.field(DSL.name("full_name"), String::class.java), "Инженер Каталога")
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun seedWarehouse(userId: Long): Long =
        dsl.insertInto(DSL.table(DSL.name("wms", "warehouses")))
            .set(DSL.field(DSL.name("code"), String::class.java), "WH_${UUID.randomUUID().toString().take(6)}")
            .set(DSL.field(DSL.name("name"), String::class.java), "Тестовый склад")
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), userId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun seedLocation(warehouseId: Long, userId: Long, code: String, purpose: String = "STORAGE"): Long =
        dsl.insertInto(DSL.table(DSL.name("wms", "storage_locations")))
            .set(DSL.field(DSL.name("warehouse_id"), Long::class.javaObjectType), warehouseId)
            .set(DSL.field(DSL.name("code"), String::class.java), code)
            .set(DSL.field(DSL.name("name"), String::class.java), "Ячейка $code")
            .set(DSL.field(DSL.name("kind"), String::class.java), "CELL")
            .set(DSL.field(DSL.name("purpose"), String::class.java), purpose)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), userId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun seedNomenclature(userId: Long, code: String = "CAT_${UUID.randomUUID().toString().take(6)}"): Long =
        dsl.insertInto(DSL.table(DSL.name("catalog", "nomenclature")))
            .set(DSL.field(DSL.name("code"), String::class.java), code)
            .set(DSL.field(DSL.name("name"), String::class.java), "Болт М8×20")
            .set(DSL.field(DSL.name("type"), String::class.java), "STANDARD_PRODUCT")
            .set(DSL.field(DSL.name("unit"), String::class.java), "шт")
            .set(DSL.field(DSL.name("min_stock"), BigDecimal::class.java), BigDecimal("10"))
            .set(DSL.field(DSL.name("safety_stock"), BigDecimal::class.java), BigDecimal("25"))
            .set(DSL.field(DSL.name("min_order_qty"), BigDecimal::class.java), BigDecimal("10"))
            .set(DSL.field(DSL.name("order_multiple"), BigDecimal::class.java), BigDecimal("5"))
            .set(DSL.field(DSL.name("lead_time_days"), Int::class.javaObjectType), 3)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), userId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .value1()!!

    private fun auth(userId: Long, permissions: Set<String> = setOf("wms:read", "wms:manage")): UsernamePasswordAuthenticationToken {
        val principal = SubjectPrincipal(
            userId = userId,
            login = "cat_tester",
            fullName = "Инженер Каталога",
            email = null,
            departmentId = null,
            active = true,
            version = 0L,
            roleIds = emptySet(),
            permissions = permissions,
            sessionId = UUID.randomUUID(),
            csrfToken = "csrf-it-token"
        )
        return UsernamePasswordAuthenticationToken(
            principal,
            null,
            permissions.map { SimpleGrantedAuthority("PERM_$it") }
        )
    }

    @Test
    fun `full catalog vertical slice flow F172-F182 works on isolated PostgreSQL`() {
        val userId = seedUser()
        val whId = seedWarehouse(userId)
        val locStorage = seedLocation(whId, userId, "A-01", "STORAGE")
        val locQuarantine = seedLocation(whId, userId, "Q-01", "QUARANTINE")
        val nomId = seedNomenclature(userId)

        // Seed positions & balances
        val pos1 = dsl.insertInto(DSL.table(DSL.name("wms", "position")))
            .set(DSL.field(DSL.name("location_id"), Long::class.javaObjectType), locStorage)
            .set(DSL.field(DSL.name("nomenclature_id"), Long::class.javaObjectType), nomId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!
        dsl.insertInto(DSL.table(DSL.name("wms", "balance")))
            .set(DSL.field(DSL.name("position_id"), Long::class.javaObjectType), pos1)
            .set(DSL.field(DSL.name("physical_qty"), BigDecimal::class.java), BigDecimal("18"))
            .set(DSL.field(DSL.name("reserved_qty"), BigDecimal::class.java), BigDecimal("3"))
            .execute()

        val pos2 = dsl.insertInto(DSL.table(DSL.name("wms", "position")))
            .set(DSL.field(DSL.name("location_id"), Long::class.javaObjectType), locQuarantine)
            .set(DSL.field(DSL.name("nomenclature_id"), Long::class.javaObjectType), nomId)
            .returningResult(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!.value1()!!
        dsl.insertInto(DSL.table(DSL.name("wms", "balance")))
            .set(DSL.field(DSL.name("position_id"), Long::class.javaObjectType), pos2)
            .set(DSL.field(DSL.name("physical_qty"), BigDecimal::class.java), BigDecimal("4"))
            .set(DSL.field(DSL.name("reserved_qty"), BigDecimal::class.java), BigDecimal("0"))
            .execute()

        // F181: create root and child category
        val rootCatCode = "ROOT_${UUID.randomUUID().toString().take(6)}"
        val rootRes = mockMvc.post("/api/v1/wms/nomenclature-categories") {
            with(authentication(auth(userId)))
            header("X-CSRF-Token", "csrf-it-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("code" to rootCatCode, "name" to "Крепёж"))
        }.andExpect {
            status { isCreated() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.path") { value("Крепёж") }
        }.andReturn()
        val rootCatId = objectMapper.readTree(rootRes.response.contentAsString).at("/data/id").asText()

        val childCatCode = "CHD_${UUID.randomUUID().toString().take(6)}"
        val childRes = mockMvc.post("/api/v1/wms/nomenclature-categories") {
            with(authentication(auth(userId)))
            header("X-CSRF-Token", "csrf-it-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("code" to childCatCode, "name" to "Болты", "parentId" to rootCatId))
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.path") { value("Крепёж / Болты") }
        }.andReturn()
        val childCatId = objectMapper.readTree(childRes.response.contentAsString).at("/data/id").asText()

        // F180: list categories
        mockMvc.get("/api/v1/wms/nomenclature-categories") {
            with(authentication(auth(userId)))
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
        }

        // F182: update category and reject cycle
        mockMvc.put("/api/v1/wms/nomenclature-categories/$rootCatId") {
            with(authentication(auth(userId)))
            header("X-CSRF-Token", "csrf-it-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("name" to "Крепёж", "parentId" to childCatId, "archived" to false, "version" to 0)
            )
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("VALIDATION_ERROR") }
        }

        mockMvc.put("/api/v1/wms/nomenclature-categories/$childCatId") {
            with(authentication(auth(userId)))
            header("X-CSRF-Token", "csrf-it-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf("name" to "Болты М", "parentId" to rootCatId, "archived" to false, "version" to 0)
            )
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.path") { value("Крепёж / Болты М") }
            jsonPath("$.data.version") { value(1) }
        }

        // F172: get card
        mockMvc.get("/api/v1/wms/nomenclature/$nomId/card") {
            with(authentication(auth(userId)))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.item.id") { value(nomId.toString()) }
            jsonPath("$.data.stock.physicalQty") { value("22") }
            jsonPath("$.data.stock.availableQty") { value("15") }
            jsonPath("$.data.stock.quarantineQty") { value("4") }
            jsonPath("$.data.stock.reservedQty") { value("3") }
            jsonPath("$.data.stock.belowSafetyStock") { value(true) }
            jsonPath("$.data.demandSuggestion.suggestedQty") { value("10") }
        }

        // F173: update card (success + version conflict)
        mockMvc.put("/api/v1/wms/nomenclature/$nomId") {
            with(authentication(auth(userId)))
            header("X-CSRF-Token", "csrf-it-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(
                mapOf(
                    "version" to 0,
                    "name" to "Болт М8×20 ГОСТ",
                    "categoryId" to childCatId,
                    "article" to "GOST-7798",
                    "minStock" to "10",
                    "safetyStock" to "25",
                    "leadTimeDays" to 3,
                    "minOrderQty" to "10",
                    "orderMultiple" to "5",
                    "attributes" to listOf(mapOf("name" to "Класс прочности", "value" to "8.8")),
                    "allowedWarehouseIds" to listOf(whId.toString())
                )
            )
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.item.version") { value(1) }
            jsonPath("$.data.item.name") { value("Болт М8×20 ГОСТ") }
            jsonPath("$.data.category.path") { value("Крепёж / Болты М") }
            jsonPath("$.data.attributes[0].name") { value("Класс прочности") }
            jsonPath("$.data.allowedWarehouses[0].id") { value(whId.toString()) }
        }

        mockMvc.put("/api/v1/wms/nomenclature/$nomId") {
            with(authentication(auth(userId)))
            header("X-CSRF-Token", "csrf-it-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 0, "name" to "Устаревшая правка"))
        }.andExpect {
            status { isConflict() }
            jsonPath("$.error.code") { value("VERSION_CONFLICT") }
        }

        // F174–F179 tabs
        mockMvc.get("/api/v1/wms/nomenclature/$nomId/stock-history?days=7") {
            with(authentication(auth(userId)))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.length()") { value(7) }
        }

        mockMvc.get("/api/v1/wms/nomenclature/$nomId/movements") {
            with(authentication(auth(userId)))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.items") { isArray() }
        }

        mockMvc.get("/api/v1/wms/nomenclature/$nomId/reservations") {
            with(authentication(auth(userId)))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data") { isArray() }
        }

        val usageRes = mockMvc.get("/api/v1/wms/nomenclature/$nomId/usage") {
            with(authentication(auth(userId)))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data.archiveBlockers") { isArray() }
        }.andReturn()
        assertTrue(usageRes.response.contentAsString.contains("Есть остаток на складе"))

        val historyRes = mockMvc.get("/api/v1/wms/nomenclature/$nomId/history") {
            with(authentication(auth(userId)))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data[0].title") { value("Карточка изменена") }
        }.andReturn()
        assertEquals(200, historyRes.response.status)

        mockMvc.get("/api/v1/wms/nomenclature/$nomId/documents") {
            with(authentication(auth(userId)))
        }.andExpect {
            status { isOk() }
            jsonPath("$.data") { isArray() }
        }
    }

    @Test
    fun `catalog endpoints enforce wms read and manage permissions`() {
        val userId = seedUser()
        val nomId = seedNomenclature(userId)

        mockMvc.get("/api/v1/wms/nomenclature/$nomId/card") {
            with(authentication(auth(userId, emptySet())))
        }.andExpect {
            status { isForbidden() }
            jsonPath("$.error.code") { value("FORBIDDEN") }
        }

        mockMvc.put("/api/v1/wms/nomenclature/$nomId") {
            with(authentication(auth(userId, setOf("wms:read"))))
            header("X-CSRF-Token", "csrf-it-token")
            contentType = MediaType.APPLICATION_JSON
            content = objectMapper.writeValueAsString(mapOf("version" to 0, "name" to "Без права"))
        }.andExpect {
            status { isForbidden() }
            jsonPath("$.error.code") { value("FORBIDDEN") }
        }
    }
}
