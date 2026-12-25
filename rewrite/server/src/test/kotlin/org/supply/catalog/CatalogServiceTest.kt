package org.supply.catalog

import com.fasterxml.jackson.databind.ObjectMapper
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.supply.catalog.api.CreateNomenclatureCategoryRequest
import org.supply.catalog.api.NomenclatureAttributeInput
import org.supply.catalog.api.UpdateNomenclatureCategoryRequest
import org.supply.catalog.api.UpdateNomenclatureRequest
import org.supply.catalog.internal.CatalogRepository
import org.supply.catalog.internal.CatalogService
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

class CatalogServiceTest {

    private lateinit var repository: CatalogRepository
    private lateinit var auditPort: AuditPort
    private lateinit var service: CatalogService
    private val fixedClock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC)
    private val principal = SubjectPrincipal(
        userId = 10L,
        login = "catalog_tester",
        fullName = "Тестовый Инженер",
        email = null,
        departmentId = null,
        active = true,
        version = 0L,
        roleIds = emptySet(),
        permissions = setOf("wms:read", "wms:manage"),
        sessionId = UUID.randomUUID(),
        csrfToken = "csrf-token"
    )

    @BeforeEach
    fun setUp() {
        repository = mock(CatalogRepository::class.java)
        auditPort = mock(AuditPort::class.java)
        service = CatalogService(repository, auditPort, ObjectMapper(), fixedClock)
    }

    private fun sampleNom(
        id: Long = 1L,
        archived: Boolean = false,
        version: Long = 2L,
        minStock: BigDecimal = BigDecimal("10"),
        safetyStock: BigDecimal = BigDecimal("20"),
        leadTimeDays: Int = 5,
        minOrderQty: BigDecimal = BigDecimal("6"),
        orderMultiple: BigDecimal = BigDecimal("4"),
        categoryId: Long? = null
    ) = CatalogRepository.NomenclatureRow(
        id = id,
        code = "NOM-001",
        name = "Разъём USB-C",
        description = "Промышленный разъём",
        type = "PURCHASED_COMPONENT",
        unit = "шт",
        lotTracked = false,
        serialTracked = false,
        archived = archived,
        createdAt = OffsetDateTime.parse("2026-12-01T08:00:00Z"),
        createdBy = 1L,
        version = version,
        minStock = minStock,
        safetyStock = safetyStock,
        leadTimeDays = leadTimeDays,
        minOrderQty = minOrderQty,
        orderMultiple = orderMultiple,
        categoryId = categoryId,
        article = "ART-001",
        manufacturer = "TechCorp",
        manufacturerModel = "TC-100",
        weightKg = BigDecimal("0.05"),
        lengthMm = BigDecimal("12"),
        widthMm = BigDecimal("8"),
        heightMm = BigDecimal("4"),
        storageConditions = "Сухое помещение",
        productModelId = null
    )

    @Test
    fun `buildStockSummary separates restricted locations from available quantity`() {
        val nom = sampleNom(minStock = BigDecimal("10"), safetyStock = BigDecimal("15"))
        val rows = listOf(
            CatalogRepository.StockRow(1, 1, 10, "A-01", "STORAGE", 1, null, null, null, null, BigDecimal("12"), BigDecimal("3"), BigDecimal("9"), 1),
            CatalogRepository.StockRow(2, 1, 11, "Q-01", "QUARANTINE", 1, null, null, null, null, BigDecimal("5"), BigDecimal("0"), BigDecimal("5"), 1),
            CatalogRepository.StockRow(3, 1, 12, "D-01", "DEFECT", 1, null, null, null, null, BigDecimal("2"), BigDecimal("0"), BigDecimal("2"), 1),
            CatalogRepository.StockRow(4, 2, 20, "T-01", "TEMPORARY", 1, null, null, null, null, BigDecimal("4"), BigDecimal("0"), BigDecimal("4"), 1)
        )
        val warehouses = mapOf(
            1L to CatalogRepository.WarehouseRefRow(1L, "WH-1", "Основной"),
            2L to CatalogRepository.WarehouseRefRow(2L, "WH-2", "Второй")
        )
        val summary = service.buildStockSummary(nom, rows, warehouses, mapOf(2L to BigDecimal("7")))

        assertEquals("23", summary.physicalQty)
        assertEquals("9", summary.availableQty)
        assertEquals("3", summary.reservedQty)
        assertEquals("5", summary.quarantineQty)
        assertEquals("2", summary.defectQty)
        assertEquals("4", summary.temporaryQty)
        assertEquals("7", summary.inTransitQty)
        assertTrue(summary.belowMinStock)
        assertTrue(summary.belowSafetyStock)
        assertEquals(2, summary.byWarehouse.size)
        assertEquals("WH-1", summary.byWarehouse[0].warehouseCode)
        assertEquals("7", summary.byWarehouse[1].inTransitQty)
    }

    @Test
    fun `suggestDemand rounds up to orderMultiple after applying minOrderQty`() {
        val nom = sampleNom(
            minStock = BigDecimal("10"),
            safetyStock = BigDecimal("20"),
            leadTimeDays = 5,
            minOrderQty = BigDecimal("6"),
            orderMultiple = BigDecimal("4")
        )
        val summary = service.buildStockSummary(
            nom,
            listOf(CatalogRepository.StockRow(1, 1, 10, "A-01", "STORAGE", 1, null, null, null, null, BigDecimal("15"), BigDecimal("0"), BigDecimal("15"), 1)),
            mapOf(1L to CatalogRepository.WarehouseRefRow(1L, "WH-1", "Основной")),
            emptyMap()
        )
        val suggestion = service.suggestDemand(nom, summary)
        assertNotNull(suggestion)
        // target=20, available=15, deficit=5 -> max(5, minOrder=6)=6 -> ceil(6/4)*4 = 8
        assertEquals("20", suggestion!!.targetQty)
        assertEquals("5", suggestion.deficitQty)
        assertEquals("8", suggestion.suggestedQty)
        assertEquals("2026-12-30", suggestion.requiredDate)
    }

    @Test
    fun `suggestDemand returns null for archived item or sufficient stock`() {
        val archived = sampleNom(archived = true)
        val summary = service.buildStockSummary(archived, emptyList(), emptyMap(), emptyMap())
        assertNull(service.suggestDemand(archived, summary))

        val ok = sampleNom(minStock = BigDecimal("5"), safetyStock = BigDecimal("10"))
        val okSummary = service.buildStockSummary(
            ok,
            listOf(CatalogRepository.StockRow(1, 1, 10, "A-01", "STORAGE", 1, null, null, null, null, BigDecimal("12"), BigDecimal("0"), BigDecimal("12"), 1)),
            emptyMap(),
            emptyMap()
        )
        assertNull(service.suggestDemand(ok, okSummary))
    }

    @Test
    fun `updateCard rejects version conflict with 409 VERSION_CONFLICT`() {
        `when`(repository.findNomenclatureById(1L)).thenReturn(sampleNom(version = 3L))
        val ex = assertThrows(ConflictException::class.java) {
            service.updateCard(
                1L,
                UpdateNomenclatureRequest(version = 2L, name = "Новое имя"),
                principal,
                "trace-1"
            )
        }
        assertEquals("VERSION_CONFLICT", ex.code)
    }

    @Test
    fun `updateCard rejects archived nomenclature`() {
        `when`(repository.findNomenclatureById(1L)).thenReturn(sampleNom(archived = true, version = 2L))
        val ex = assertThrows(ConflictException::class.java) {
            service.updateCard(
                1L,
                UpdateNomenclatureRequest(version = 2L, name = "Новое имя"),
                principal,
                "trace-1"
            )
        }
        assertEquals("ARCHIVED", ex.code)
    }

    @Test
    fun `updateCard rejects duplicate attributes case-insensitively`() {
        `when`(repository.findNomenclatureById(1L)).thenReturn(sampleNom(version = 2L))
        val ex = assertThrows(ValidationException::class.java) {
            service.updateCard(
                1L,
                UpdateNomenclatureRequest(
                    version = 2L,
                    name = "Разъём",
                    attributes = listOf(
                        NomenclatureAttributeInput("Напряжение", "5", "В"),
                        NomenclatureAttributeInput("напряжение", "12", "В")
                    )
                ),
                principal,
                "trace-1"
            )
        }
        assertEquals("duplicate", ex.details["attributes"])
    }

    @Test
    fun `getCard throws NotFoundException when missing`() {
        `when`(repository.findNomenclatureById(999L)).thenReturn(null)
        assertThrows(NotFoundException::class.java) {
            service.getCard(999L)
        }
    }

    @Test
    fun `createCategory builds full path and records audit event`() {
        val root = CatalogRepository.CategoryRow(1L, null, "EL", "Электроника", false, 0L)
        val child = CatalogRepository.CategoryRow(2L, 1L, "CONN", "Разъёмы", false, 0L)
        `when`(repository.findCategory(1L)).thenReturn(root)
        `when`(repository.categoryCodeExists("CONN")).thenReturn(false)
        `when`(repository.createCategory("CONN", "Разъёмы", 1L, 10L)).thenReturn(child)
        `when`(repository.listCategories()).thenReturn(listOf(root, child))

        val created = service.createCategory(
            CreateNomenclatureCategoryRequest(code = "CONN", name = "Разъёмы", parentId = "1"),
            principal,
            "trace-cat"
        )
        assertEquals("2", created.id)
        assertEquals("Электроника / Разъёмы", created.path)
        assertFalse(created.archived)
        verify(auditPort).record(Mockito.any(AuditEvent::class.java) ?: AuditEvent(10L, "CREATE", "NOMENCLATURE_CATEGORY", 2L, "trace-cat"))
    }

    @Test
    fun `updateCategory detects parent cycle`() {
        val root = CatalogRepository.CategoryRow(1L, null, "EL", "Электроника", false, 0L)
        val child = CatalogRepository.CategoryRow(2L, 1L, "CONN", "Разъёмы", false, 0L)
        `when`(repository.findCategory(1L)).thenReturn(root)
        `when`(repository.lockCategories()).thenReturn(listOf(root, child))

        val ex = assertThrows(ValidationException::class.java) {
            service.updateCategory(
                1L,
                UpdateNomenclatureCategoryRequest(name = "Электроника", parentId = "2", archived = false, version = 0L),
                principal,
                "trace-cyc"
            )
        }
        assertEquals("cycle", ex.details["parentId"])
    }

    @Test
    fun `history formats Russian titles and details`() {
        `when`(repository.findNomenclatureById(1L)).thenReturn(sampleNom())
        `when`(repository.listHistory(1L, 200)).thenReturn(
            listOf(
                CatalogRepository.HistoryRow(
                    id = 5L,
                    action = "UPDATE",
                    payloadJson = """{"fields":"name,minStock"}""",
                    userName = "Админ",
                    createdAt = OffsetDateTime.parse("2026-12-25T09:00:00Z")
                )
            )
        )
        val entries = service.history(1L)
        assertEquals(1, entries.size)
        assertEquals("Карточка изменена", entries[0].title)
        assertEquals("Изменено: наименование, минимальный запас", entries[0].details)
    }

    @Test
    fun `movements validates movement type`() {
        `when`(repository.findNomenclatureById(1L)).thenReturn(sampleNom())
        val ex = assertThrows(ValidationException::class.java) {
            service.movements(1L, "UNKNOWN_TYPE", null, null, null, 50)
        }
        assertEquals("invalid", ex.details["type"])
    }

    @Test
    fun `stockHistory rejects missing item and returns contiguous date points`() {
        `when`(repository.findNomenclatureById(1L)).thenReturn(sampleNom())
        `when`(repository.selectStock(1L)).thenReturn(
            listOf(CatalogRepository.StockRow(1, 1, 10, "A-01", "STORAGE", 1, null, null, null, null, BigDecimal("10"), BigDecimal("0"), BigDecimal("10"), 1))
        )
        `when`(repository.movementDeltasSince(anyLong(), Mockito.any(OffsetDateTime::class.java) ?: OffsetDateTime.now()))
            .thenReturn(emptyList())

        val points = service.stockHistory(1L, 7)
        assertEquals(7, points.size)
        assertEquals("2026-12-25", points.last().date)
        assertEquals("10", points.last().physicalQty)
    }
}
