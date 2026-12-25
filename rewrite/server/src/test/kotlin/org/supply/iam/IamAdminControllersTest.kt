package org.supply.iam

import jakarta.servlet.http.Cookie
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.springframework.test.web.servlet.put
import org.supply.config.AppProperties
import org.supply.config.OriginAndCsrfFilter
import org.supply.config.RateLimitFilter
import org.supply.config.SecurityConfig
import org.supply.config.SessionAuthenticationFilter
import org.supply.config.TraceIdFilter
import org.supply.iam.api.AuditLogEntryDto
import org.supply.iam.api.DepartmentDto
import org.supply.iam.api.PermissionDto
import org.supply.iam.api.RoleDto
import org.supply.iam.api.UserDto
import org.supply.iam.api.UserOptionDto
import org.supply.iam.internal.AuditController
import org.supply.iam.internal.AuditQueryService
import org.supply.iam.internal.DepartmentController
import org.supply.iam.internal.DepartmentService
import org.supply.iam.internal.PermissionController
import org.supply.iam.internal.PermissionService
import org.supply.iam.internal.RoleController
import org.supply.iam.internal.RoleService
import org.supply.iam.internal.SessionCookieHelper
import org.supply.iam.internal.SessionService
import org.supply.iam.internal.UserAdminService
import org.supply.iam.internal.UserController
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

@WebMvcTest(
    controllers = [
        UserController::class,
        DepartmentController::class,
        RoleController::class,
        PermissionController::class,
        AuditController::class
    ]
)
@Import(
    SecurityConfig::class,
    TraceIdFilter::class,
    SessionAuthenticationFilter::class,
    OriginAndCsrfFilter::class,
    RateLimitFilter::class,
    SessionCookieHelper::class,
    PermissionGuard::class,
    GlobalExceptionHandler::class,
    IamAdminControllersTest.TestConfig::class
)
class IamAdminControllersTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockitoBean
    private lateinit var userAdminService: UserAdminService

    @MockitoBean
    private lateinit var departmentService: DepartmentService

    @MockitoBean
    private lateinit var roleService: RoleService

    @MockitoBean
    private lateinit var permissionService: PermissionService

    @MockitoBean
    private lateinit var auditQueryService: AuditQueryService

    @MockitoBean
    private lateinit var sessionService: SessionService

    @TestConfiguration
    class TestConfig {
        @Bean
        fun appProperties(): AppProperties = AppProperties()

        @Bean
        fun clock(): Clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC)
    }

    private fun stubSession(permissions: Set<String>, userId: Long = 1L): Pair<UUID, String> {
        val sid = UUID.randomUUID()
        val csrf = "csrf-$sid"
        `when`(sessionService.loadPrincipal(sid)).thenReturn(
            SubjectPrincipal(
                userId = userId,
                login = "user$userId",
                fullName = "Тестовый Пользователь",
                email = null,
                departmentId = null,
                active = true,
                version = 0L,
                roleIds = setOf(1L),
                permissions = permissions,
                sessionId = sid,
                csrfToken = csrf
            )
        )
        return sid to csrf
    }

    @Test
    fun `endpoints reject unauthenticated requests with 401`() {
        mockMvc.get("/api/v1/users").andExpect { status { isUnauthorized() } }
        mockMvc.get("/api/v1/departments").andExpect { status { isUnauthorized() } }
        mockMvc.get("/api/v1/roles").andExpect { status { isUnauthorized() } }
        mockMvc.get("/api/v1/permissions").andExpect { status { isUnauthorized() } }
        mockMvc.get("/api/v1/audit").andExpect { status { isUnauthorized() } }
    }

    @Test
    fun `endpoints reject insufficient permissions with 403`() {
        val (sid, _) = stubSession(permissions = emptySet(), userId = 2L)

        mockMvc.get("/api/v1/users") { cookie(Cookie("erp_session", sid.toString())) }
            .andExpect {
                status { isForbidden() }
                jsonPath("$.error.code") { value("FORBIDDEN") }
            }
        mockMvc.get("/api/v1/departments") { cookie(Cookie("erp_session", sid.toString())) }
            .andExpect { status { isForbidden() } }
        mockMvc.get("/api/v1/roles") { cookie(Cookie("erp_session", sid.toString())) }
            .andExpect { status { isForbidden() } }
        mockMvc.get("/api/v1/permissions") { cookie(Cookie("erp_session", sid.toString())) }
            .andExpect { status { isForbidden() } }
        mockMvc.get("/api/v1/audit") { cookie(Cookie("erp_session", sid.toString())) }
            .andExpect { status { isForbidden() } }
    }

    @Test
    fun `users options is accessible to any authenticated user`() {
        val (sid, _) = stubSession(permissions = emptySet(), userId = 2L)
        `when`(userAdminService.listOptions()).thenReturn(listOf(UserOptionDto("1", "Иванов И.И.")))

        mockMvc.get("/api/v1/users/options") { cookie(Cookie("erp_session", sid.toString())) }
            .andExpect {
                status { isOk() }
                jsonPath("$.success") { value(true) }
                jsonPath("$.data[0].id") { value("1") }
                jsonPath("$.data[0].fullName") { value("Иванов И.И.") }
            }
    }

    @Test
    fun `admin can list users, departments, roles, permissions, and audit`() {
        val (sid, _) = stubSession(permissions = setOf("*:*"), userId = 1L)

        `when`(userAdminService.list(null, null, null, null)).thenReturn(
            PageResponse(items = listOf(UserDto(id = "1", login = "admin", fullName = "Админ")))
        )
        `when`(departmentService.list(null, null)).thenReturn(
            PageResponse(items = listOf(DepartmentDto(id = "10", code = "OPS", name = "Снабжение")))
        )
        `when`(roleService.list(null, null)).thenReturn(
            PageResponse(items = listOf(RoleDto(id = "5", code = "BUYER", name = "Закупщик")))
        )
        `when`(permissionService.list(null, null, null)).thenReturn(
            PageResponse(items = listOf(PermissionDto(id = "2", roleId = "5", resource = "wms", action = "read")))
        )
        `when`(auditQueryService.list(null, null, null, null, null)).thenReturn(
            PageResponse(
                items = listOf(
                    AuditLogEntryDto(
                        id = "99",
                        userId = "1",
                        userLogin = "admin",
                        action = "CREATE",
                        entityType = "USER",
                        entityId = "2",
                        payload = "{}",
                        createdAt = "2026-12-25T10:00:00Z"
                    )
                )
            )
        )

        mockMvc.get("/api/v1/users") { cookie(Cookie("erp_session", sid.toString())) }
            .andExpect {
                status { isOk() }
                jsonPath("$.data.items[0].login") { value("admin") }
            }
        mockMvc.get("/api/v1/departments") { cookie(Cookie("erp_session", sid.toString())) }
            .andExpect {
                status { isOk() }
                jsonPath("$.data.items[0].code") { value("OPS") }
            }
        mockMvc.get("/api/v1/roles") { cookie(Cookie("erp_session", sid.toString())) }
            .andExpect {
                status { isOk() }
                jsonPath("$.data.items[0].code") { value("BUYER") }
            }
        mockMvc.get("/api/v1/permissions") { cookie(Cookie("erp_session", sid.toString())) }
            .andExpect {
                status { isOk() }
                jsonPath("$.data.items[0].resource") { value("wms") }
            }
        mockMvc.get("/api/v1/audit") { cookie(Cookie("erp_session", sid.toString())) }
            .andExpect {
                status { isOk() }
                jsonPath("$.data.items[0].id") { value("99") }
            }
    }

    @Test
    fun `mutating department and role endpoints enforce CSRF and return 201 and 204`() {
        val (sid, csrf) = stubSession(permissions = setOf("departments:create", "roles:delete"), userId = 1L)

        // Missing CSRF -> 403
        mockMvc.post("/api/v1/departments") {
            cookie(Cookie("erp_session", sid.toString()))
            contentType = MediaType.APPLICATION_JSON
            content = """{"code":"IT","name":"ИТ"}"""
        }.andExpect {
            status { isForbidden() }
            jsonPath("$.error.code") { value("CSRF_INVALID") }
        }

        // Valid CSRF -> 201
        `when`(
            departmentService.create(
                Mockito.any(org.supply.iam.api.CreateDepartmentRequest::class.java)
                    ?: org.supply.iam.api.CreateDepartmentRequest("IT", "ИТ"),
                Mockito.any(SubjectPrincipal::class.java) ?: SubjectPrincipal(
                    1L, "u", "u", null, null, true, 0L, emptySet(), emptySet(), sid, csrf
                ),
                Mockito.anyString()
            )
        ).thenReturn(DepartmentDto(id = "20", code = "IT", name = "ИТ"))

        mockMvc.post("/api/v1/departments") {
            cookie(Cookie("erp_session", sid.toString()))
            header("X-CSRF-Token", csrf)
            contentType = MediaType.APPLICATION_JSON
            content = """{"code":"IT","name":"ИТ"}"""
        }.andExpect {
            status { isCreated() }
            jsonPath("$.data.id") { value("20") }
        }

        // DELETE role -> 204
        mockMvc.delete("/api/v1/roles/5") {
            cookie(Cookie("erp_session", sid.toString()))
            header("X-CSRF-Token", csrf)
        }.andExpect {
            status { isNoContent() }
        }
    }

    @Test
    fun `unknown property in update user body returns 400 UNKNOWN_FIELD`() {
        val (sid, csrf) = stubSession(permissions = setOf("users:update_any"), userId = 1L)

        mockMvc.put("/api/v1/users/2") {
            cookie(Cookie("erp_session", sid.toString()))
            header("X-CSRF-Token", csrf)
            contentType = MediaType.APPLICATION_JSON
            content = """{"fullName":"Тест","version":"0","bogus":true}"""
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.error.code") { value("UNKNOWN_FIELD") }
        }
    }
}
