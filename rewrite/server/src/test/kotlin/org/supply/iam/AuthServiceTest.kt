package org.supply.iam

import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.supply.config.AppProperties
import org.supply.iam.api.BootstrapRequest
import org.supply.iam.api.ChangePasswordRequest
import org.supply.iam.api.LoginRequest
import org.supply.iam.internal.AuthService
import org.supply.iam.internal.IamRepository
import org.supply.iam.internal.LoginThrottleService
import org.supply.iam.internal.PasswordHasher
import org.supply.iam.internal.SessionService
import org.supply.iam.internal.ThrottleDecision
import org.supply.iam.internal.UserEntity
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.RateLimitException
import org.supply.platform.error.UnauthenticatedException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class AuthServiceTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC)
    private val hasher = PasswordHasher(cost = 4)
    private val props = AppProperties()

    @Test
    fun `bootstrap creates single admin under advisory lock and rejects second attempt`() {
        val repo = mock(IamRepository::class.java)
        val sessionService = SessionService(repo, props, clock)
        val throttle = mock(LoginThrottleService::class.java)
        val audit = RecordingAuditPort()
        val service = AuthService(repo, sessionService, hasher, throttle, audit, props, clock)

        val adminUser = UserEntity(
            id = 1L,
            login = "admin",
            passwordHash = hasher.hash("AdminPass123!"),
            fullName = "Администратор Системы",
            email = null,
            departmentId = null,
            active = true,
            createdAt = clock.instant(),
            version = 0L
        )
        `when`(repo.countUsers()).thenReturn(0L)
        `when`(repo.ensureRole(anyString(), anyString(), anyString())).thenReturn(10L)
        `when`(
            repo.insertUser(
                anyString(),
                anyString(),
                anyString(),
                any(),
                any(),
                org.mockito.Mockito.anyBoolean(),
                any(),
                anyObject(clock.instant())
            )
        ).thenReturn(adminUser)
        `when`(repo.findRoleIds(1L)).thenReturn(setOf(10L))
        `when`(repo.findPermissions(1L)).thenReturn(setOf("*:*"))

        val result = service.bootstrap(
            BootstrapRequest("  Admin ", "AdminPass123!", "Администратор Системы"),
            "127.0.0.1",
            "trace-1"
        )
        assertEquals("1", result.user.id)
        assertEquals("admin", result.user.login)
        assertEquals(listOf("10"), result.user.roleIds)
        assertEquals(listOf("*:*"), result.user.permissions)
        assertEquals("2026-12-25T10:00:00Z", result.user.createdAt)
        verify(repo).acquireBootstrapLock()
        assertEquals("AUTH_BOOTSTRAP", audit.events.single().action)

        // Second bootstrap fails with 409 BOOTSTRAP_ALREADY_COMPLETED
        `when`(repo.countUsers()).thenReturn(1L)
        val ex = assertFailsWith<ConflictException> {
            service.bootstrap(
                BootstrapRequest("admin2", "AdminPass123!", "Второй Админ"),
                "127.0.0.1",
                "trace-2"
            )
        }
        assertEquals("BOOTSTRAP_ALREADY_COMPLETED", ex.code)
    }

    @Test
    fun `login rejects throttled request with 429 before checking password`() {
        val repo = mock(IamRepository::class.java)
        val sessionService = SessionService(repo, props, clock)
        val throttle = mock(LoginThrottleService::class.java)
        val audit = RecordingAuditPort()
        val service = AuthService(repo, sessionService, hasher, throttle, audit, props, clock)

        `when`(throttle.isBlocked("admin", "127.0.0.1"))
            .thenReturn(ThrottleDecision(blocked = true, retryAfterSeconds = 600L))

        val ex = assertFailsWith<RateLimitException> {
            service.login(LoginRequest("admin", "any"), "127.0.0.1", "trace-3")
        }
        assertEquals("LOGIN_THROTTLED", ex.code)
        assertEquals(600L, ex.retryAfterSeconds)
        verify(repo, never()).findUserByLogin(anyString())
    }

    @Test
    fun `login returns uniform INVALID_CREDENTIALS for inactive user`() {
        val repo = mock(IamRepository::class.java)
        val sessionService = SessionService(repo, props, clock)
        val throttle = mock(LoginThrottleService::class.java)
        val audit = RecordingAuditPort()
        val service = AuthService(repo, sessionService, hasher, throttle, audit, props, clock)

        val inactive = UserEntity(
            id = 5L,
            login = "blocked",
            passwordHash = hasher.hash("CorrectPass123!"),
            fullName = "Уволенный Сотрудник",
            email = null,
            departmentId = null,
            active = false,
            createdAt = clock.instant(),
            version = 0L
        )
        `when`(throttle.isBlocked("blocked", "127.0.0.1")).thenReturn(ThrottleDecision(false))
        `when`(repo.findUserByLogin("blocked")).thenReturn(inactive)

        val ex = assertFailsWith<UnauthenticatedException> {
            service.login(LoginRequest("blocked", "CorrectPass123!"), "127.0.0.1", "trace-4")
        }
        assertEquals("INVALID_CREDENTIALS", ex.code)
        assertEquals(AuthService.INVALID_CREDENTIALS_MESSAGE, ex.message)
        verify(throttle).recordFailure("blocked", "127.0.0.1")
    }

    @Test
    fun `changePassword revokes all old sessions and creates a rotated session`() {
        val repo = mock(IamRepository::class.java)
        val sessionService = SessionService(repo, props, clock)
        val throttle = mock(LoginThrottleService::class.java)
        val audit = RecordingAuditPort()
        val service = AuthService(repo, sessionService, hasher, throttle, audit, props, clock)

        val oldHash = hasher.hash("OldPass123!")
        val user = UserEntity(
            id = 7L,
            login = "worker",
            passwordHash = oldHash,
            fullName = "Сотрудник",
            email = null,
            departmentId = null,
            active = true,
            createdAt = clock.instant(),
            version = 2L
        )
        val updated = user.copy(passwordHash = hasher.hash("NewPass123!"), version = 3L)
        `when`(repo.findUserById(7L)).thenReturn(user)
        `when`(repo.updatePasswordHash(anyLong(), anyLong(), anyString())).thenReturn(updated)
        `when`(repo.findRoleIds(7L)).thenReturn(emptySet())
        `when`(repo.findPermissions(7L)).thenReturn(emptySet())

        val oldSessionId = UUID.randomUUID()
        val principal = SubjectPrincipal(
            userId = 7L,
            login = "worker",
            fullName = "Сотрудник",
            email = null,
            departmentId = null,
            active = true,
            version = 2L,
            roleIds = emptySet(),
            permissions = emptySet(),
            sessionId = oldSessionId,
            csrfToken = "old-csrf"
        )

        val result = service.changePassword(
            principal,
            ChangePasswordRequest("OldPass123!", "NewPass123!"),
            "trace-5"
        )
        verify(repo).deleteSessionsByUserId(7L)
        assertTrue(result.session.id != oldSessionId)
        assertEquals("3", result.user.version)
        assertEquals("AUTH_PASSWORD_CHANGED", audit.events.single().action)
    }

    private fun <T> anyObject(defaultValue: T): T {
        org.mockito.Mockito.any<T>()
        return defaultValue
    }

    private class RecordingAuditPort : AuditPort {
        val events = mutableListOf<AuditEvent>()
        override fun record(event: AuditEvent) {
            events.add(event)
        }
    }
}
