package org.supply.iam

import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.ArgumentMatchers.anyString
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import org.supply.iam.api.AdminResetPasswordRequest
import org.supply.iam.api.CreateDepartmentRequest
import org.supply.iam.api.CreatePermissionRequest
import org.supply.iam.api.CreatePermissionWithRoleRequest
import org.supply.iam.api.CreateRoleRequest
import org.supply.iam.api.CreateUserRequest
import org.supply.iam.api.SetUserActiveRequest
import org.supply.iam.api.UpdateDepartmentRequest
import org.supply.iam.api.UpdateRoleRequest
import org.supply.iam.api.UpdateUserRequest
import org.supply.iam.internal.AuditLogEntity
import org.supply.iam.internal.AuditQueryService
import org.supply.iam.internal.DepartmentEntity
import org.supply.iam.internal.DepartmentService
import org.supply.iam.internal.IamAdminRepository
import org.supply.iam.internal.IamParsing
import org.supply.iam.internal.IamRepository
import org.supply.iam.internal.PasswordHasher
import org.supply.iam.internal.PermissionEntity
import org.supply.iam.internal.PermissionService
import org.supply.iam.internal.RoleEntity
import org.supply.iam.internal.RoleService
import org.supply.iam.internal.SessionService
import org.supply.iam.internal.UserAdminService
import org.supply.iam.internal.UserEntity
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IamAdminServicesTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-25T10:00:00Z"), ZoneOffset.UTC)
    private val hasher = PasswordHasher(cost = 4)

    private val adminActor = SubjectPrincipal(
        userId = 1L,
        login = "admin",
        fullName = "Администратор",
        email = "admin@example.test",
        departmentId = null,
        active = true,
        version = 0L,
        roleIds = setOf(1L),
        permissions = setOf("*:*"),
        sessionId = UUID.randomUUID(),
        csrfToken = "csrf"
    )

    private val limitedActor = adminActor.copy(
        userId = 2L,
        login = "viewer",
        permissions = emptySet()
    )

    private class RecordingAuditPort : AuditPort {
        val events = mutableListOf<AuditEvent>()
        override fun record(event: AuditEvent) {
            events.add(event)
        }
    }

    // ---- IamParsing ----

    @Test
    fun `parsing validates id, version, limit, and cursor`() {
        assertEquals(42L, IamParsing.parseId("42"))
        assertNull(IamParsing.parseOptionalId("", "parentId"))
        assertEquals(0L, IamParsing.parseVersion("0"))
        assertEquals(50, IamParsing.validateLimit(null))
        assertEquals(200, IamParsing.validateLimit(200))

        val cursor = IamParsing.encodeCursor(123L)
        assertEquals(123L, IamParsing.decodeCursor(cursor))

        assertFailsWith<ValidationException> { IamParsing.parseId("0") }
        assertFailsWith<ValidationException> { IamParsing.parseId("abc") }
        assertFailsWith<ValidationException> { IamParsing.parseVersion("-1") }
        assertFailsWith<ValidationException> { IamParsing.validateLimit(201) }
        assertFailsWith<ValidationException> { IamParsing.validateLimit(0) }
        assertFailsWith<ValidationException> { IamParsing.decodeCursor("not-valid-base64!") }
    }

    // ---- DepartmentService ----

    @Test
    fun `department create rejects duplicate code and writes audit`() {
        val adminRepo = mock(IamAdminRepository::class.java)
        val iamRepo = mock(IamRepository::class.java)
        val audit = RecordingAuditPort()
        val service = DepartmentService(adminRepo, iamRepo, audit)

        `when`(adminRepo.existsDepartmentByCode("IT")).thenReturn(true)
        val ex = assertFailsWith<ConflictException> {
            service.create(CreateDepartmentRequest("IT", "ИТ-отдел"), adminActor, "tr-1")
        }
        assertEquals("DEPARTMENT_CODE_EXISTS", ex.code)

        `when`(adminRepo.existsDepartmentByCode("OPS")).thenReturn(false)
        `when`(adminRepo.insertDepartment("OPS", "Снабжение", null, null))
            .thenReturn(DepartmentEntity(10L, "OPS", "Снабжение", null, null, 0L))

        val created = service.create(CreateDepartmentRequest(" OPS ", " Снабжение "), adminActor, "tr-2")
        assertEquals("10", created.id)
        assertEquals("OPS", created.code)
        assertEquals("CREATE", audit.events.single().action)
        assertEquals("DEPARTMENT", audit.events.single().entityType)
    }

    @Test
    fun `department update rejects self-parent and transitive cycle`() {
        val adminRepo = mock(IamAdminRepository::class.java)
        val iamRepo = mock(IamRepository::class.java)
        val service = DepartmentService(adminRepo, iamRepo, RecordingAuditPort())

        val deptA = DepartmentEntity(1L, "A", "A", null, null, 0L)
        val deptB = DepartmentEntity(2L, "B", "B", 1L, null, 0L)
        `when`(adminRepo.findDepartmentById(1L)).thenReturn(deptA)
        `when`(adminRepo.findDepartmentById(2L)).thenReturn(deptB)

        assertFailsWith<ValidationException> {
            service.update(1L, UpdateDepartmentRequest("A", parentId = "1", version = "0"), adminActor, "tr-3")
        }

        val cycleEx = assertFailsWith<ValidationException> {
            service.update(1L, UpdateDepartmentRequest("A", parentId = "2", version = "0"), adminActor, "tr-4")
        }
        assertEquals("DEPARTMENT_CYCLE", cycleEx.code)
    }

    // ---- RoleService ----

    @Test
    fun `role create deduplicates permissions and update revokes assigned user sessions`() {
        val adminRepo = mock(IamAdminRepository::class.java)
        val sessionService = mock(SessionService::class.java)
        val audit = RecordingAuditPort()
        val service = RoleService(adminRepo, sessionService, audit)

        val role = RoleEntity(5L, "BUYER", "Закупщик", "Отдел закупок", 0L)
        `when`(adminRepo.existsRoleByCode("BUYER")).thenReturn(false)
        `when`(adminRepo.insertRole("BUYER", "Закупщик", "Отдел закупок")).thenReturn(role)
        `when`(adminRepo.insertPermission(5L, "demands", "read_any", null))
            .thenReturn(PermissionEntity(101L, 5L, "demands", "read_any", null, clock.instant()))

        val created = service.create(
            CreateRoleRequest(
                code = "BUYER",
                name = "Закупщик",
                description = "Отдел закупок",
                permissions = listOf(
                    CreatePermissionRequest("demands", "read_any"),
                    CreatePermissionRequest("demands", "read_any")
                )
            ),
            adminActor,
            "tr-5"
        )
        assertEquals("5", created.id)
        assertEquals(1, created.permissions.size)
        assertEquals("CREATE", audit.events.last().action)

        `when`(adminRepo.findRoleById(5L)).thenReturn(role)
        `when`(adminRepo.updateRole(5L, "BUYER", "Закупщик+", "Обновлённое", 0L))
            .thenReturn(role.copy(name = "Закупщик+", description = "Обновлённое", version = 1L))
        `when`(adminRepo.findUserIdsByRoleId(5L)).thenReturn(listOf(10L, 20L))

        val updated = service.update(
            5L,
            UpdateRoleRequest(
                code = "BUYER",
                name = "Закупщик+",
                description = "Обновлённое",
                permissions = listOf(CreatePermissionRequest("demands", "read_any")),
                version = "0"
            ),
            adminActor,
            "tr-6"
        )
        assertEquals("1", updated.version)
        verify(sessionService).revokeAllUserSessions(10L)
        verify(sessionService).revokeAllUserSessions(20L)
    }

    @Test
    fun `role delete rejects when assigned to users`() {
        val adminRepo = mock(IamAdminRepository::class.java)
        val sessionService = mock(SessionService::class.java)
        val service = RoleService(adminRepo, sessionService, RecordingAuditPort())

        `when`(adminRepo.findRoleById(5L)).thenReturn(RoleEntity(5L, "BUYER", "Закупщик", null, 0L))
        `when`(adminRepo.countUsersWithRole(5L)).thenReturn(2L)

        val ex = assertFailsWith<ConflictException> {
            service.delete(5L, adminActor, "tr-7")
        }
        assertEquals("ROLE_IN_USE", ex.code)
    }

    // ---- PermissionService ----

    @Test
    fun `permission create rejects duplicate and delete revokes sessions`() {
        val adminRepo = mock(IamAdminRepository::class.java)
        val sessionService = mock(SessionService::class.java)
        val audit = RecordingAuditPort()
        val service = PermissionService(adminRepo, sessionService, audit)

        `when`(adminRepo.findRoleById(99L)).thenReturn(null)
        assertFailsWith<NotFoundException> {
            service.create(CreatePermissionWithRoleRequest("99", "wms", "read"), adminActor, "tr-8")
        }

        `when`(adminRepo.findRoleById(5L)).thenReturn(RoleEntity(5L, "BUYER", "Закупщик", null, 0L))
        `when`(adminRepo.existsPermission(5L, "wms", "read", null)).thenReturn(true)
        val dup = assertFailsWith<ConflictException> {
            service.create(CreatePermissionWithRoleRequest("5", "wms", "read"), adminActor, "tr-9")
        }
        assertEquals("PERMISSION_ALREADY_EXISTS", dup.code)

        val perm = PermissionEntity(44L, 5L, "wms", "read", null, clock.instant())
        `when`(adminRepo.findPermissionById(44L)).thenReturn(perm)
        `when`(adminRepo.findUserIdsByRoleId(5L)).thenReturn(listOf(7L))

        service.delete(44L, adminActor, "tr-10")
        verify(adminRepo).deletePermission(44L)
        verify(sessionService).revokeAllUserSessions(7L)
        assertEquals("DELETE", audit.events.single().action)
    }

    // ---- UserAdminService ----

    @Test
    fun `user create validates login, checks duplicate, and audits without password`() {
        val iamRepo = mock(IamRepository::class.java)
        val adminRepo = mock(IamAdminRepository::class.java)
        val sessionService = mock(SessionService::class.java)
        val audit = RecordingAuditPort()
        val service = UserAdminService(iamRepo, adminRepo, hasher, sessionService, audit, clock)

        assertFailsWith<ValidationException> {
            service.create(CreateUserRequest("ab", "ValidPass123", "Тест Пользователь"), adminActor, "tr-11")
        }

        `when`(adminRepo.existsUserByLogin("ivanov")).thenReturn(true)
        val dup = assertFailsWith<ConflictException> {
            service.create(CreateUserRequest("Ivanov", "ValidPass123", "Иванов Иван"), adminActor, "tr-12")
        }
        assertEquals("LOGIN_ALREADY_EXISTS", dup.code)

        val user = UserEntity(
            id = 15L,
            login = "petrov",
            passwordHash = hasher.hash("ValidPass123"),
            fullName = "Петров Пётр",
            email = "petrov@example.test",
            departmentId = null,
            active = true,
            createdAt = clock.instant(),
            version = 0L
        )
        `when`(adminRepo.existsUserByLogin("petrov")).thenReturn(false)
        `when`(adminRepo.findExistingRoleIds(listOf(3L))).thenReturn(setOf(3L))
        `when`(
            iamRepo.insertUser(
                anyString(), anyString(), anyString(), any(), any(),
                org.mockito.Mockito.anyBoolean(), any(), anyObject(clock.instant())
            )
        ).thenReturn(user)
        `when`(iamRepo.findRoleIds(15L)).thenReturn(setOf(3L))
        `when`(iamRepo.findPermissions(15L)).thenReturn(setOf("wms:read"))

        val created = service.create(
            CreateUserRequest("petrov", "ValidPass123", "Петров Пётр", "petrov@example.test", roleIds = listOf("3")),
            adminActor,
            "tr-13"
        )
        assertEquals("15", created.id)
        assertEquals(listOf("3"), created.roleIds)
        val evt = audit.events.single()
        assertEquals("CREATE", evt.action)
        assertFalse(evt.details.containsKey("password"))
    }

    @Test
    fun `user get denies other user without read_any and setActive forbids self deactivation`() {
        val iamRepo = mock(IamRepository::class.java)
        val adminRepo = mock(IamAdminRepository::class.java)
        val sessionService = mock(SessionService::class.java)
        val service = UserAdminService(iamRepo, adminRepo, hasher, sessionService, RecordingAuditPort(), clock)

        assertFailsWith<ForbiddenException> {
            service.get(99L, limitedActor)
        }

        val selfEx = assertFailsWith<ForbiddenException> {
            service.setActive(1L, SetUserActiveRequest(active = false, version = "0"), adminActor, "tr-14")
        }
        assertEquals("SELF_DEACTIVATION_FORBIDDEN", selfEx.code)
    }

    @Test
    fun `user update with roles and resetPassword revoke sessions and enforce version`() {
        val iamRepo = mock(IamRepository::class.java)
        val adminRepo = mock(IamAdminRepository::class.java)
        val sessionService = mock(SessionService::class.java)
        val audit = RecordingAuditPort()
        val service = UserAdminService(iamRepo, adminRepo, hasher, sessionService, audit, clock)

        val existing = UserEntity(
            id = 8L, login = "sidorov", passwordHash = hasher.hash("OldPass123"),
            fullName = "Сидоров", email = null, departmentId = null, active = true,
            createdAt = clock.instant(), version = 2L
        )
        `when`(iamRepo.findUserById(8L)).thenReturn(existing)
        `when`(adminRepo.findExistingRoleIds(listOf(4L))).thenReturn(setOf(4L))
        `when`(adminRepo.updateUser(8L, "Сидоров Сергей", null, null, 2L))
            .thenReturn(existing.copy(fullName = "Сидоров Сергей", version = 3L))
        `when`(iamRepo.findRoleIds(8L)).thenReturn(setOf(4L))
        `when`(iamRepo.findPermissions(8L)).thenReturn(emptySet())

        val updated = service.update(
            8L,
            UpdateUserRequest("Сидоров Сергей", roleIds = listOf("4"), version = "2"),
            adminActor,
            "tr-15"
        )
        assertEquals("3", updated.version)
        verify(adminRepo).replaceUserRoles(8L, listOf(4L))
        verify(sessionService).revokeAllUserSessions(8L)

        `when`(iamRepo.updatePasswordHash(anyLong(), anyLong(), anyString())).thenReturn(null)
        val conflict = assertFailsWith<ConflictException> {
            service.resetPassword(8L, AdminResetPasswordRequest("NewPass123!", version = "1"), adminActor, "tr-16")
        }
        assertEquals("VERSION_CONFLICT", conflict.code)
    }

    // ---- AuditQueryService ----

    @Test
    fun `audit query returns paginated cursor page`() {
        val adminRepo = mock(IamAdminRepository::class.java)
        val service = AuditQueryService(adminRepo)

        val rows = listOf(
            AuditLogEntity(30L, 1L, "admin", "CREATE", "USER", 15L, """{"login":"petrov"}""", clock.instant()),
            AuditLogEntity(29L, 1L, "admin", "UPDATE", "ROLE", 5L, """{"code":"BUYER"}""", clock.instant()),
            AuditLogEntity(28L, 1L, "admin", "LOGIN", "USER", 1L, null, clock.instant())
        )
        `when`(adminRepo.listAuditLogs(any(), any(), any(), any(), anyInt())).thenReturn(rows)

        val page = service.list(entityType = null, action = null, userId = null, cursor = null, limit = 2)
        assertEquals(2, page.items.size)
        assertEquals("30", page.items[0].id)
        assertEquals("29", page.items[1].id)
        assertNotNull(page.nextCursor)
        assertEquals(29L, IamParsing.decodeCursor(page.nextCursor))
    }

    private fun <T> anyObject(defaultValue: T): T {
        org.mockito.Mockito.any<T>()
        return defaultValue
    }
}
