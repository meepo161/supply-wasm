package org.example.project

import com.typesafe.config.ConfigFactory
import io.ktor.client.HttpClient
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.config.HoconApplicationConfig
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.example.project.dto.*
import org.junit.AfterClass
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import org.postgresql.ds.PGSimpleDataSource
import java.math.BigDecimal
import kotlin.test.assertEquals

/** Regression coverage for production material/BOM integration. */
class ProductionExtrasRoutesTest {

    @Before
    fun reset() {
        TestDatabase.reset()
        truncateProduction()
    }

    @Test
    fun `material initialization uses nested BOM quantities`() = testApp {
        val admin = jsonClient()
        val user = createUserWithRole(admin, "prod-bom", "password", allPermissions())
        val client = loginClient("prod-bom", "password")
        val fixture = createFixture(client, user.id, nested = true)

        val order = createOrder(client, fixture, 10)
        val response = client.post("/api/production/orders/${order.id}/materials/init-from-bom")
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        val materials = response.bodyAs<ApiResponse<List<ProductionOrderMaterialDto>>>().data!!
        val component = materials.single { it.nomenclatureCode == "COMP-C" }
        // A -> B (2) -> C (3), for 10 finished units: 60 C units.
        assertQty("60", component.plannedQty)
    }

    @Test
    fun `released allocation can be replaced and consume requires active reservation`() = testApp {
        val admin = jsonClient()
        val user = createUserWithRole(admin, "prod-wms", "password", allPermissions())
        val client = loginClient("prod-wms", "password")
        val fixture = createFixture(client, user.id, nested = false)
        postInitialStock(client, fixture.warehouseId, fixture.locationId, fixture.componentId, "10")
        val order = createOrder(client, fixture, 1)
        val init = client.post("/api/production/orders/${order.id}/materials/init-from-bom")
            .bodyAs<ApiResponse<List<ProductionOrderMaterialDto>>>().data!!
        val material = init.single()

        val first = allocate(client, order.id, material, fixture.warehouseId, "3")
        val secondAttempt = client.post("/api/production/orders/${order.id}/materials/${material.id}/allocate") {
            contentType(ContentType.Application.Json)
            setBody(stringify(AllocateProductionMaterialRequest(fixture.warehouseId, "2", first.version)))
        }
        assertEquals(HttpStatusCode.Conflict, secondAttempt.status, secondAttempt.bodyAsText())

        val reservation = first.reservationId!!
        val released = client.post("/api/wms/reservations/$reservation/release") {
            contentType(ContentType.Application.Json)
            setBody(stringify(ReleaseReservationRequest(version = 0)))
        }
        assertEquals(HttpStatusCode.OK, released.status, released.bodyAsText())

        val currentMaterial = client.get("/api/production/orders/${order.id}/materials")
            .bodyAs<ApiResponse<List<ProductionOrderMaterialDto>>>().data!!.single()
        val replacement = allocate(client, order.id, currentMaterial, fixture.warehouseId, "2")
        val releaseReplacement = client.post("/api/wms/reservations/${replacement.reservationId}/release") {
            contentType(ContentType.Application.Json)
            setBody(stringify(ReleaseReservationRequest(version = 0)))
        }
        assertEquals(HttpStatusCode.OK, releaseReplacement.status, releaseReplacement.bodyAsText())

        val beforeConsume = client.get("/api/production/orders/${order.id}/materials")
            .bodyAs<ApiResponse<List<ProductionOrderMaterialDto>>>().data!!.single()
        val consume = client.post("/api/production/orders/${order.id}/materials/${beforeConsume.id}/consume") {
            contentType(ContentType.Application.Json)
            setBody(stringify(ConsumeProductionMaterialRequest("1", version = beforeConsume.version)))
        }
        assertEquals(HttpStatusCode.Conflict, consume.status, consume.bodyAsText())
        val afterConsume = client.get("/api/production/orders/${order.id}/materials")
            .bodyAs<ApiResponse<List<ProductionOrderMaterialDto>>>().data!!.single()
        assertQty(beforeConsume.consumedQty, afterConsume.consumedQty)
    }

    private data class Fixture(
        val projectId: Long,
        val modelId: Long,
        val revisionId: Long,
        val finishedProductId: Long,
        val componentId: Long,
        val warehouseId: Long,
        val locationId: Long,
        val responsibleId: Long
    )

    private suspend fun ApplicationTestBuilder.createFixture(client: HttpClient, ownerId: Long, nested: Boolean): Fixture {
        val project = client.post("/api/projects") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateProjectRequest("Production fixture", projectType = ProjectType.ORDER_DEVELOPMENT, ownerId = ownerId)))
        }.bodyAs<ApiResponse<ProjectDto>>().data!!
        val finished = createNomenclature(client, "FP-${if (nested) "N" else "R"}", NomenclatureType.FINISHED_PRODUCT)
        val component = createNomenclature(client, "COMP-${if (nested) "B" else "A"}")
        val nestedComponent = if (nested) createNomenclature(client, "COMP-C") else null
        val model = createModel(client, "MODEL-${if (nested) "N" else "R"}")
        val revision = createRevision(client, model.id)
        val first = createLine(client, revision.id, finished.id, component.id, if (nested) "2" else "1")
        if (nested) createLine(client, revision.id, component.id, nestedComponent!!.id, "3", first.id)
        val approved = client.post("/api/bom/revisions/${revision.id}/approve") {
            contentType(ContentType.Application.Json)
            setBody(stringify(ApproveBomRevisionRequest(revision.version)))
        }.bodyAs<ApiResponse<BomRevisionDto>>().data!!
        val warehouse = client.post("/api/wms/warehouses") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateWarehouseRequest("WH-${if (nested) "N" else "R"}", "Fixture warehouse")))
        }.bodyAs<ApiResponse<WarehouseDto>>().data!!
        val location = client.post("/api/wms/locations") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateStorageLocationRequest(warehouse.id, code = "A-01", name = "Cell", kind = StorageLocationKind.CELL)))
        }.bodyAs<ApiResponse<StorageLocationDto>>().data!!
        return Fixture(project.id, model.id, approved.id, finished.id, nestedComponent?.id ?: component.id, warehouse.id, location.id, ownerId)
    }

    private suspend fun createNomenclature(client: HttpClient, code: String, type: NomenclatureType = NomenclatureType.MATERIAL): NomenclatureDto =
        client.post("/api/wms/nomenclature") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateNomenclatureRequest(code, code, type = type, unit = "pcs")))
        }.bodyAs<ApiResponse<NomenclatureDto>>().data!!

    private suspend fun createModel(client: HttpClient, code: String): ProductModelDto =
        client.post("/api/bom/models") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateProductModelRequest(code, code)))
        }.bodyAs<ApiResponse<ProductModelDto>>().data!!

    private suspend fun createRevision(client: HttpClient, modelId: Long): BomRevisionDto =
        client.post("/api/bom/models/$modelId/revisions") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateBomRevisionRequest("REV-1")))
        }.bodyAs<ApiResponse<BomRevisionDto>>().data!!

    private suspend fun createLine(client: HttpClient, revisionId: Long, parent: Long, child: Long, qty: String, parentLineId: Long? = null): BomLineDto =
        client.post("/api/bom/revisions/$revisionId/lines") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateBomLineRequest(parentLineId, parent, child, qty, "pcs")))
        }.bodyAs<ApiResponse<BomLineDto>>().data!!

    private suspend fun createOrder(client: HttpClient, fixture: Fixture, quantity: Int): ProductionOrderDto =
        client.post("/api/production/orders") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateProductionOrderRequest(fixture.projectId, fixture.modelId, fixture.revisionId, quantity, responsibleId = fixture.responsibleId)))
        }.bodyAs<ApiResponse<ProductionOrderDto>>().data!!

    private suspend fun allocate(client: HttpClient, orderId: Long, material: ProductionOrderMaterialDto, warehouseId: Long, qty: String): ProductionOrderMaterialDto =
        client.post("/api/production/orders/$orderId/materials/${material.id}/allocate") {
            contentType(ContentType.Application.Json)
            setBody(stringify(AllocateProductionMaterialRequest(warehouseId, qty, material.version)))
        }.bodyAs<ApiResponse<ProductionOrderMaterialDto>>().data!!

    private suspend fun postInitialStock(client: HttpClient, warehouseId: Long, locationId: Long, nomenclatureId: Long, quantity: String) {
        val receipt = client.post("/api/wms/receipts") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateReceiptRequest(ReceiptSourceType.INITIAL_STOCK, warehouseId = warehouseId, lines = listOf(ReceiptLineInput(1, nomenclatureId, quantity, locationId = locationId)))) )
        }.bodyAs<ApiResponse<ReceiptDto>>().data!!
        client.post("/api/wms/receipts/${receipt.id}/post") {
            contentType(ContentType.Application.Json)
            setBody(stringify(PostReceiptRequest(receipt.version)))
        }
    }

    private fun allPermissions() = listOf(
        CreatePermissionRequest("production", "manage"), CreatePermissionRequest("production", "read"),
        CreatePermissionRequest("bom", "create"), CreatePermissionRequest("bom", "read_any"),
        CreatePermissionRequest("bom", "update"), CreatePermissionRequest("bom", "approve"),
        CreatePermissionRequest("projects", "create"), CreatePermissionRequest("projects", "read"),
        CreatePermissionRequest("wms", "manage"), CreatePermissionRequest("wms", "post"), CreatePermissionRequest("wms", "read")
    )

    private suspend fun ApplicationTestBuilder.createUserWithRole(admin: HttpClient, login: String, password: String, permissions: List<CreatePermissionRequest>): UserDto {
        val bootstrap = admin.post("/api/admin/bootstrap") {
            contentType(ContentType.Application.Json)
            setBody(stringify(BootstrapRequest("admin", "admin123", "Admin User")))
        }
        if (bootstrap.status == HttpStatusCode.Created) {
            admin.post("/api/auth/login") { contentType(ContentType.Application.Json); setBody(stringify(LoginRequest("admin", "admin123"))) }
        }
        val role = admin.post("/api/roles") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateRoleRequest(login.uppercase(), login, permissions = permissions)))
        }.bodyAs<ApiResponse<RoleDto>>().data!!
        return admin.post("/api/users") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateUserRequest(login, password, login, roleIds = listOf(role.id))))
        }.bodyAs<ApiResponse<UserDto>>().data!!
    }

    private suspend fun ApplicationTestBuilder.loginClient(login: String, password: String): HttpClient = jsonClient().also {
        it.post("/api/auth/login") { contentType(ContentType.Application.Json); setBody(stringify(LoginRequest(login, password))) }
    }

    private fun ApplicationTestBuilder.jsonClient() = createClient { install(HttpCookies) }

    private fun testApp(block: suspend ApplicationTestBuilder.() -> Unit) {
        testApplication {
            environment { config = HoconApplicationConfig(ConfigFactory.parseString("""
                ktor { deployment { port = 0 } application { modules = [org.example.project.ApplicationKt.module] } }
                database { url = "${TestDatabase.TEST_URL}" user = "erp" password = "erp" }
                session { ttlMinutes = 60 cookieName = "erp_session" }
                security { allowedOrigins = "http://localhost:8080" cookieSecure = false }
                storage { path = "./.local/test-storage" }
            """)) }
            block()
        }
    }

    private fun truncateProduction() {
        PGSimpleDataSource().apply { setUrl(TestDatabase.TEST_URL); user = "erp"; password = "erp" }.connection.use { conn ->
            conn.createStatement().execute("TRUNCATE TABLE production_order_materials, production_order_stages, production_orders RESTART IDENTITY CASCADE")
        }
    }

    private suspend inline fun <reified T> HttpResponse.bodyAs(): T = json.decodeFromString(serializer<T>(), bodyAsText())
    private inline fun <reified T> stringify(value: T): String = json.encodeToString(serializer<T>(), value)
    private fun assertQty(expected: String, actual: String) = assertEquals(0, BigDecimal(expected).compareTo(BigDecimal(actual)))

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        @JvmStatic @BeforeClass fun setup() = TestDatabase.init()
        @JvmStatic @AfterClass fun teardown() = TestDatabase.destroy()
    }
}
