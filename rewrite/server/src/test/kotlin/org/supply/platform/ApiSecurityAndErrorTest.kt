package org.supply.platform

import jakarta.servlet.http.Cookie
import org.junit.jupiter.api.Assertions.assertTrue
import org.jooq.DSLContext
import org.jooq.Record
import org.junit.jupiter.api.Test
import org.mockito.Mockito
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post
import org.supply.config.AppProperties
import org.supply.config.OriginAndCsrfFilter
import org.supply.config.RateLimitFilter
import org.supply.config.SecurityConfig
import org.supply.config.SessionAuthenticationFilter
import org.supply.config.TraceIdFilter
import org.supply.iam.api.BootstrapStatusDto
import org.supply.iam.api.LoginRequest
import org.supply.iam.api.UserDto
import org.supply.iam.internal.AuthController
import org.supply.iam.internal.AuthResult
import org.supply.iam.internal.AuthService
import org.supply.iam.internal.CreatedSession
import org.supply.iam.internal.SessionCookieHelper
import org.supply.iam.internal.SessionService
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.health.HealthController
import org.supply.platform.security.PermissionGuard
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID

@WebMvcTest(controllers = [AuthController::class, HealthController::class])
@Import(
    SecurityConfig::class,
    TraceIdFilter::class,
    SessionAuthenticationFilter::class,
    OriginAndCsrfFilter::class,
    RateLimitFilter::class,
    SessionCookieHelper::class,
    PermissionGuard::class,
    GlobalExceptionHandler::class,
    ApiSecurityAndErrorTest.TestConfig::class
)
class ApiSecurityAndErrorTest {

    @Autowired
    private lateinit var mockMvc: MockMvc

    @MockitoBean
    private lateinit var authService: AuthService

    @MockitoBean
    private lateinit var sessionService: SessionService

    @MockitoBean
    private lateinit var dsl: DSLContext

    @TestConfiguration
    class TestConfig {
        @Bean
        fun appProperties(): AppProperties = AppProperties()

        @Bean
        fun clock(): Clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC)
    }

    @Test
    fun `health returns 200 when database responds and sets security headers`() {
        val record = mock(Record::class.java)
        `when`(dsl.fetchOne("SELECT 1")).thenReturn(record)

        mockMvc.get("/health")
            .andExpect {
                status { isOk() }
                header { exists("X-Trace-Id") }
                header { string("X-Content-Type-Options", "nosniff") }
                header { string("X-Frame-Options", "DENY") }
                jsonPath("$.status") { value("ok") }
                jsonPath("$.database") { value("up") }
                jsonPath("$.timestamp") { value("2026-12-25T10:00:00Z") }
            }
    }

    @Test
    fun `health returns 503 when database is down`() {
        `when`(dsl.fetchOne("SELECT 1")).thenThrow(RuntimeException("connection refused"))

        mockMvc.get("/health")
            .andExpect {
                status { isServiceUnavailable() }
                jsonPath("$.status") { value("degraded") }
                jsonPath("$.database") { value("down") }
            }
    }

    @Test
    fun `bootstrap-status returns standard v1 envelope`() {
        `when`(authService.getBootstrapStatus()).thenReturn(BootstrapStatusDto(required = true))

        mockMvc.get("/api/v1/admin/bootstrap-status")
            .andExpect {
                status { isOk() }
                jsonPath("$.success") { value(true) }
                jsonPath("$.data.required") { value(true) }
            }
    }

    @Test
    fun `me returns 401 UNAUTHENTICATED envelope without session cookie`() {
        mockMvc.get("/api/v1/auth/me")
            .andExpect {
                status { isUnauthorized() }
                jsonPath("$.success") { value(false) }
                jsonPath("$.error.code") { value("UNAUTHENTICATED") }
                jsonPath("$.traceId") { exists() }
            }
    }

    @Test
    fun `login sets HttpOnly session cookie and csrf cookie`() {
        val sid = UUID.randomUUID()
        val user = UserDto(
            id = "1",
            login = "admin",
            fullName = "Админ",
            permissions = listOf("*:*"),
            roleIds = listOf("1")
        )
        val session = CreatedSession(sid, 1L, "csrf-xyz", rememberMe = false, ttl = Duration.ofHours(8))
        `when`(authService.login(anyObject(LoginRequest("x", "y")), Mockito.anyString(), Mockito.anyString()))
            .thenReturn(AuthResult(user, session))

        mockMvc.post("/api/v1/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"login":"admin","password":"Password123!"}"""
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.user.id") { value("1") }
            jsonPath("$.data.csrfToken") { value("csrf-xyz") }
        }.andDo {
            handle { result ->
                val cookies = result.response.getHeaders(HttpHeaders.SET_COOKIE)
                assertTrue(cookies.any { it.startsWith("erp_session=$sid;") && it.contains("HttpOnly") })
                assertTrue(cookies.any { it.startsWith("erp_csrf=csrf-xyz;") })
            }
        }
    }

    @Test
    fun `unknown field in login body is rejected with 400 UNKNOWN_FIELD`() {
        mockMvc.post("/api/v1/auth/login") {
            contentType = MediaType.APPLICATION_JSON
            content = """{"login":"admin","password":"Password123!","extraField":"boom"}"""
        }.andExpect {
            status { isBadRequest() }
            jsonPath("$.success") { value(false) }
            jsonPath("$.error.code") { value("UNKNOWN_FIELD") }
        }
    }

    @Test
    fun `authenticated logout without CSRF token is rejected with 403 CSRF_INVALID`() {
        val sid = UUID.randomUUID()
        `when`(sessionService.loadPrincipal(sid)).thenReturn(
            SubjectPrincipal(
                userId = 1L,
                login = "admin",
                fullName = "Админ",
                email = null,
                departmentId = null,
                active = true,
                version = 0L,
                roleIds = setOf(1L),
                permissions = setOf("*:*"),
                sessionId = sid,
                csrfToken = "valid-csrf"
            )
        )

        mockMvc.post("/api/v1/auth/logout") {
            cookie(Cookie("erp_session", sid.toString()))
        }.andExpect {
            status { isForbidden() }
            jsonPath("$.success") { value(false) }
            jsonPath("$.error.code") { value("CSRF_INVALID") }
        }
    }

    @Test
    fun `authenticated logout with valid CSRF token succeeds and clears cookies`() {
        val sid = UUID.randomUUID()
        `when`(sessionService.loadPrincipal(sid)).thenReturn(
            SubjectPrincipal(
                userId = 1L,
                login = "admin",
                fullName = "Админ",
                email = null,
                departmentId = null,
                active = true,
                version = 0L,
                roleIds = setOf(1L),
                permissions = setOf("*:*"),
                sessionId = sid,
                csrfToken = "valid-csrf"
            )
        )

        mockMvc.post("/api/v1/auth/logout") {
            cookie(Cookie("erp_session", sid.toString()))
            header("X-CSRF-Token", "valid-csrf")
        }.andExpect {
            status { isOk() }
            jsonPath("$.success") { value(true) }
            jsonPath("$.data.loggedOut") { value(true) }
            cookie { maxAge("erp_session", 0) }
            cookie { maxAge("erp_csrf", 0) }
        }
    }

    @Test
    fun `disallowed Origin on mutating request returns 403 ORIGIN_DENIED`() {
        mockMvc.post("/api/v1/auth/login") {
            header("Origin", "https://evil.example.com")
            contentType = MediaType.APPLICATION_JSON
            content = """{"login":"admin","password":"Password123!"}"""
        }.andExpect {
            status { isForbidden() }
            jsonPath("$.success") { value(false) }
            jsonPath("$.error.code") { value("ORIGIN_DENIED") }
        }
    }

    private fun <T> anyObject(defaultValue: T): T {
        Mockito.any<T>()
        return defaultValue
    }
}
