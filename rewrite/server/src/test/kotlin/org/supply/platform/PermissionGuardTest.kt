package org.supply.platform

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.UnauthenticatedException
import org.supply.platform.security.PermissionGuard
import org.supply.platform.security.SubjectPrincipal
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PermissionGuardTest {

    private val guard = PermissionGuard()

    @AfterEach
    fun tearDown() {
        SecurityContextHolder.clearContext()
    }

    @Test
    fun `denies when unauthenticated`() {
        assertFailsWith<UnauthenticatedException> {
            guard.currentSubject()
        }
    }

    @Test
    fun `default deny when permission is missing`() {
        setPrincipal(permissions = setOf("wms:read"), active = true)
        val ex = assertFailsWith<ForbiddenException> {
            guard.requirePermission("iam", "write")
        }
        assertEquals("FORBIDDEN", ex.code)
    }

    @Test
    fun `allows exact and wildcard permissions`() {
        val exact = subject(setOf("wms:read", "catalog:*"), active = true)
        assertTrue(exact.hasPermission("wms", "read"))
        assertFalse(exact.hasPermission("wms", "write"))
        assertTrue(exact.hasPermission("catalog", "write"))

        val admin = subject(setOf("*:*"), active = true)
        assertTrue(admin.hasPermission("iam", "delete"))
    }

    @Test
    fun `denies inactive user even with wildcard permission`() {
        setPrincipal(permissions = setOf("*:*"), active = false)
        assertFailsWith<UnauthenticatedException> {
            guard.requirePermission("wms", "read")
        }
    }

    private fun setPrincipal(permissions: Set<String>, active: Boolean) {
        val principal = subject(permissions, active)
        SecurityContextHolder.getContext().authentication =
            UsernamePasswordAuthenticationToken(principal, null, principal.authorities)
    }

    private fun subject(permissions: Set<String>, active: Boolean) = SubjectPrincipal(
        userId = 1L,
        login = "tester",
        fullName = "Тестовый Пользователь",
        email = null,
        departmentId = null,
        active = active,
        version = 0L,
        roleIds = setOf(1L),
        permissions = permissions,
        sessionId = UUID.randomUUID(),
        csrfToken = "csrf-token"
    )
}
