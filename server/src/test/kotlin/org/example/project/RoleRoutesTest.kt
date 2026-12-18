package org.example.project

import com.typesafe.config.ConfigFactory
import io.ktor.client.HttpClient
import io.ktor.client.plugins.cookies.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.server.config.*
import io.ktor.server.testing.*
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.example.project.dto.*
import org.junit.AfterClass
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * B2 аудита 2026-12-18: полный CRUD ролей — обновление (включая синхронизацию
 * набора прав) и удаление с защитой от удаления используемой роли.
 */
class RoleRoutesTest {

    @Before
    fun reset() {
        TestDatabase.reset()
    }

    @Test
    fun `admin updates role and replaces permission set`() = testApp {
        val admin = jsonClient()
        bootstrapAndLogin(admin)

        val created = createRole(admin, "EDIT-ROLE", "Старое имя", listOf(perm("tasks", "read")))
        assertEquals(HttpStatusCode.Created, created.second.status, created.second.bodyAsText())
        val role = created.first

        val response = admin.put("/api/roles/${role.id}") {
            contentType(ContentType.Application.Json)
            setBody(
                stringify(
                    UpdateRoleRequest(
                        code = "EDIT-ROLE-2",
                        name = "Новое имя",
                        description = "описание",
                        permissions = listOf(perm("wms", "read"), perm("wms", "post"))
                    )
                )
            )
        }
        assertEquals(HttpStatusCode.OK, response.status, response.bodyAsText())
        val updated = response.bodyAs<ApiResponse<RoleDto>>().data!!
        assertEquals("EDIT-ROLE-2", updated.code)
        assertEquals("Новое имя", updated.name)

        // набор прав полностью заменён: tasks:read удалён, добавлены wms:read и wms:post
        val permissions = admin.get("/api/permissions").bodyAs<ApiResponse<List<PermissionDto>>>().data!!
            .filter { it.roleId == role.id }
        assertEquals(
            setOf("wms:read", "wms:post"),
            permissions.map { "${it.resource}:${it.action}" }.toSet()
        )
    }

    @Test
    fun `update role with duplicate code returns validation error`() = testApp {
        val admin = jsonClient()
        bootstrapAndLogin(admin)
        createRole(admin, "DUP-A", "A", emptyList())
        val target = createRole(admin, "DUP-B", "B", emptyList()).first

        val response = admin.put("/api/roles/${target.id}") {
            contentType(ContentType.Application.Json)
            setBody(stringify(UpdateRoleRequest(code = "DUP-A", name = "B")))
        }
        assertEquals(HttpStatusCode.BadRequest, response.status, response.bodyAsText())
    }

    @Test
    fun `delete unused role succeeds`() = testApp {
        val admin = jsonClient()
        bootstrapAndLogin(admin)
        val role = createRole(admin, "TEMP-ROLE", "Временная", listOf(perm("tasks", "read"))).first

        val response = admin.delete("/api/roles/${role.id}")
        assertEquals(HttpStatusCode.NoContent, response.status, response.bodyAsText())

        val get = admin.get("/api/roles/${role.id}")
        assertEquals(HttpStatusCode.NotFound, get.status)
    }

    @Test
    fun `delete role assigned to user is rejected`() = testApp {
        val admin = jsonClient()
        bootstrapAndLogin(admin)
        val role = createRole(admin, "USED-ROLE", "Используемая", listOf(perm("tasks", "read"))).first

        val userResponse = admin.post("/api/users") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateUserRequest("role-user", "password123", "Role User", roleIds = listOf(role.id))))
        }
        assertEquals(HttpStatusCode.Created, userResponse.status, userResponse.bodyAsText())

        val response = admin.delete("/api/roles/${role.id}")
        assertEquals(HttpStatusCode.Conflict, response.status, response.bodyAsText())

        // роль и назначение на месте
        assertEquals(HttpStatusCode.OK, admin.get("/api/roles/${role.id}").status)
    }

    @Test
    fun `user without roles update and delete permissions is forbidden`() = testApp {
        val admin = jsonClient()
        bootstrapAndLogin(admin)
        val target = createRole(admin, "TARGET-ROLE", "Цель", emptyList()).first

        // только roles:read — не хватает roles:update и roles:delete
        val readOnlyRole = createRole(admin, "READONLY-ROLE", "Чтение", listOf(perm("roles", "read"))).first
        val userResponse = admin.post("/api/users") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateUserRequest("role-readonly", "password123", "Read Only", roleIds = listOf(readOnlyRole.id))))
        }
        assertEquals(HttpStatusCode.Created, userResponse.status, userResponse.bodyAsText())
        val limited = loginClient("role-readonly", "password123")

        val update = limited.put("/api/roles/${target.id}") {
            contentType(ContentType.Application.Json)
            setBody(stringify(UpdateRoleRequest(code = "TARGET-ROLE", name = "Хак")))
        }
        assertEquals(HttpStatusCode.Forbidden, update.status, update.bodyAsText())

        val delete = limited.delete("/api/roles/${target.id}")
        assertEquals(HttpStatusCode.Forbidden, delete.status, delete.bodyAsText())

        // просмотр доступен
        assertEquals(HttpStatusCode.OK, limited.get("/api/roles/${target.id}").status)
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private fun perm(resource: String, action: String) = CreatePermissionRequest(resource, action)

    private suspend fun ApplicationTestBuilder.bootstrapAndLogin(admin: HttpClient) {
        val bootstrapResponse = admin.post("/api/admin/bootstrap") {
            contentType(ContentType.Application.Json)
            setBody(stringify(BootstrapRequest("admin", "admin123", "Admin User")))
        }
        if (bootstrapResponse.status != HttpStatusCode.Created && bootstrapResponse.status != HttpStatusCode.Unauthorized) {
            assertEquals(HttpStatusCode.Created, bootstrapResponse.status, bootstrapResponse.bodyAsText())
        }
        val loginResponse = admin.post("/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(stringify(LoginRequest("admin", "admin123")))
        }
        assertEquals(HttpStatusCode.OK, loginResponse.status, loginResponse.bodyAsText())
    }

    private suspend fun ApplicationTestBuilder.createRole(
        admin: HttpClient,
        code: String,
        name: String,
        permissions: List<CreatePermissionRequest>
    ): Pair<RoleDto, HttpResponse> {
        val response = admin.post("/api/roles") {
            contentType(ContentType.Application.Json)
            setBody(stringify(CreateRoleRequest(code, name, permissions = permissions)))
        }
        val role = response.bodyAs<ApiResponse<RoleDto>>().data
        assertNotNull(role)
        return role to response
    }

    private suspend fun ApplicationTestBuilder.loginClient(login: String, password: String): HttpClient {
        val client = jsonClient()
        val response = client.post("/api/auth/login") {
            contentType(ContentType.Application.Json)
            setBody(stringify(LoginRequest(login, password)))
        }
        assertEquals(HttpStatusCode.OK, response.status)
        return client
    }

    private fun ApplicationTestBuilder.jsonClient() = createClient {
        install(HttpCookies)
    }

    private suspend inline fun <reified T> HttpResponse.bodyAs(): T {
        return json.decodeFromString(serializer<T>(), bodyAsText())
    }

    private inline fun <reified T> stringify(value: T): String {
        return json.encodeToString(serializer<T>(), value)
    }

    private fun testApp(block: suspend ApplicationTestBuilder.() -> Unit) {
        testApplication {
            environment {
                config = HoconApplicationConfig(
                    ConfigFactory.parseString(
                        """
                        ktor {
                          deployment { port = 0 }
                          application {
                            modules = [org.example.project.ApplicationKt.module]
                          }
                        }
                        database {
                          url = "${TestDatabase.TEST_URL}"
                          user = "erp"
                          password = "erp"
                        }
                        session {
                          ttlMinutes = 60
                          cookieName = "erp_session"
                        }
                        security {
                          allowedOrigins = "http://localhost:8080,http://localhost:8081"
                          cookieSecure = false
                        }
                        storage {
                          path = "./.local/test-storage"
                        }
                        """.trimIndent()
                    )
                )
            }
            block()
        }
    }

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
        }

        @JvmStatic
        @BeforeClass
        fun setup() {
            TestDatabase.init()
        }

        @JvmStatic
        @AfterClass
        fun tearDown() {
            TestDatabase.destroy()
        }
    }
}
