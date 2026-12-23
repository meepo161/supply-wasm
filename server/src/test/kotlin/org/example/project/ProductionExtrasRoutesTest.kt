package org.example.project

import io.ktor.http.HttpStatusCode
import org.example.project.dto.*
import org.example.project.smoke.*
import org.junit.AfterClass
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import kotlin.test.assertEquals

class ProductionExtrasRoutesTest {
    @Before
    fun reset() = TestDatabase.reset()

    @Test
    fun `material initialization uses nested BOM quantities`() = smokeApp {
        val materials = company().admin.initMaterials()
        assertQty("20", materials.single { it.nomenclatureCode == "COMP-B" }.plannedQty)
        assertQty("60", materials.single { it.nomenclatureCode == "COMP-C" }.plannedQty)
    }

    @Test
    fun `only active reservations can be consumed and released ones can be replaced`() = smokeApp {
        val actor = company().admin
        val client = actor.client
        val material = actor.initMaterials().single { it.nomenclatureCode == "COMP-C" }
        val wh = client.postOk<CreateWarehouseRequest, WarehouseDto>(
            "/api/wms/warehouses", CreateWarehouseRequest("WH-A", "Warehouse"), HttpStatusCode.Created
        )
        val cell = client.postOk<CreateStorageLocationRequest, StorageLocationDto>(
            "/api/wms/locations", CreateStorageLocationRequest(wh.id, code = "A-01", name = "Cell",
                kind = StorageLocationKind.CELL), HttpStatusCode.Created
        )
        val receipt = client.postOk<CreateReceiptRequest, ReceiptDto>(
            "/api/wms/receipts", CreateReceiptRequest(sourceType = ReceiptSourceType.INITIAL_STOCK, warehouseId = wh.id,
                lines = listOf(ReceiptLineInput(lineNo = 1, nomenclatureId = material.nomenclatureId,
                    expectedQuantity = "10", locationId = cell.id))), HttpStatusCode.Created
        )
        client.postOk<PostReceiptRequest, ReceiptDto>("/api/wms/receipts/${receipt.id}/post", PostReceiptRequest(receipt.version))
        val list = "/api/production/orders/${material.productionOrderId}/materials"
        val path = "$list/${material.id}"
        val first = client.postOk<AllocateProductionMaterialRequest, ProductionOrderMaterialDto>(
            "$path/allocate", AllocateProductionMaterialRequest(wh.id, "3", material.version)
        )
        val extra = AllocateProductionMaterialRequest(wh.id, "2", first.version)
        assertEquals(HttpStatusCode.Conflict, client.postJson("$path/allocate", encode(extra)).status)
        val reservationPath = "/api/wms/reservations/${first.reservationId}"
        val reservation = client.getOk<ReservationDto>(reservationPath)
        client.postOk<ReleaseReservationRequest, ReservationDto>(
            "$reservationPath/release", ReleaseReservationRequest(reservation.version, "Reallocate")
        )
        val consume = ConsumeProductionMaterialRequest("1", version = first.version)
        assertEquals(HttpStatusCode.Conflict, client.postJson("$path/consume", encode(consume)).status)
        val unchanged = client.getOk<List<ProductionOrderMaterialDto>>(list).single { it.id == material.id }
        assertQty("0", unchanged.consumedQty)
        val replacement = client.postOk<AllocateProductionMaterialRequest, ProductionOrderMaterialDto>("$path/allocate", extra)
        assertQty("2", replacement.allocatedQty)
        val partial = client.postOk<ConsumeProductionMaterialRequest, ProductionOrderMaterialDto>(
            "$path/consume", consume.copy(version = replacement.version)
        )
        assertQty("1", partial.consumedQty)
        val completed = client.postOk<ConsumeProductionMaterialRequest, ProductionOrderMaterialDto>(
            "$path/consume", consume.copy(version = partial.version)
        )
        assertQty("2", completed.consumedQty)
        val finalReservation = client.getOk<ReservationDto>("/api/wms/reservations/${replacement.reservationId}")
        assertEquals(ReservationStatus.FULFILLED, finalReservation.status)
        assertQty("2", finalReservation.issuedQuantity)
    }

    private suspend fun Actor.initMaterials(): List<ProductionOrderMaterialDto> {
        val project = client.postOk<CreateProjectRequest, ProjectDto>(
            "/api/projects", CreateProjectRequest("Production fixture", projectType = ProjectType.ORDER_DEVELOPMENT,
                ownerId = user.id), HttpStatusCode.Created
        )
        suspend fun component(code: String, type: NomenclatureType) = client.postOk<CreateNomenclatureRequest, NomenclatureDto>(
            "/api/wms/nomenclature", CreateNomenclatureRequest(code, code, type = type, unit = "шт"), HttpStatusCode.Created
        )
        val a = component("COMP-A", NomenclatureType.FINISHED_PRODUCT)
        val b = component("COMP-B", NomenclatureType.PURCHASED_COMPONENT)
        val c = component("COMP-C", NomenclatureType.MATERIAL)
        val model = client.postOk<CreateProductModelRequest, ProductModelDto>(
            "/api/bom/models", CreateProductModelRequest("MODEL-A", "Model"), HttpStatusCode.Created
        )
        val rev = client.postOk<CreateBomRevisionRequest, BomRevisionDto>(
            "/api/bom/models/${model.id}/revisions", CreateBomRevisionRequest("A"), HttpStatusCode.Created
        )
        val path = "/api/bom/revisions/${rev.id}"
        val parent = client.postOk<CreateBomLineRequest, BomLineDto>(
            "$path/lines", CreateBomLineRequest(null, a.id, b.id, "2", "шт"), HttpStatusCode.Created
        )
        client.postOk<CreateBomLineRequest, BomLineDto>(
            "$path/lines", CreateBomLineRequest(parent.id, b.id, c.id, "3", "шт"), HttpStatusCode.Created
        )
        val version = client.getOk<BomRevisionDto>(path).version
        client.postOk<ApproveBomRevisionRequest, BomRevisionDto>("$path/approve", ApproveBomRevisionRequest(version))
        val order = client.postOk<CreateProductionOrderRequest, ProductionOrderDto>(
            "/api/production/orders", CreateProductionOrderRequest(project.id, model.id, rev.id, 10,
                responsibleId = user.id), HttpStatusCode.Created
        )
        return client.postOk<Unit, List<ProductionOrderMaterialDto>>(
            "/api/production/orders/${order.id}/materials/init-from-bom", Unit
        )
    }

    private fun assertQty(expected: String, actual: String) =
        assertEquals(0, expected.toBigDecimal().compareTo(actual.toBigDecimal()), "$expected vs $actual")

    companion object {
        @JvmStatic @BeforeClass fun setup() = TestDatabase.init()
        @JvmStatic @AfterClass fun teardown() = TestDatabase.destroy()
    }
}
