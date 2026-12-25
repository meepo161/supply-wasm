package org.supply.iam

import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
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
import org.supply.iam.internal.AuditQueryService
import org.supply.iam.internal.DepartmentService
import org.supply.iam.internal.IamRepository
import org.supply.iam.internal.PermissionService
import org.supply.iam.internal.RoleService
import org.supply.iam.internal.SessionService
import org.supply.iam.internal.UserAdminService
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@SpringBootTest(
    properties = [
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:55439/supply_rewrite_test",
        "spring.datasource.username=supply_test",
        "spring.datasource.password=supply_test",
        "spring.flyway.enabled=true"
    ]
)
@Transactional
class IamAdminPostgresIntegrationTest {

    @Autowired
    private lateinit var departmentService: DepartmentService

    @Autowired
    private lateinit var roleService: RoleService

    @Autowired
    private lateinit var permissionService: PermissionService

    @Autowired
    private lateinit var userAdminService: UserAdminService

    @Autowired
    private lateinit var auditQueryService: AuditQueryService

    @Autowired
    private lateinit var iamRepository: IamRepository

    @Autowired
    private lateinit var sessionService: SessionService

    @Test
    fun `full iam slice CRUD, RBAC, session revocation, cycle check, and audit query on PostgreSQL`() {
        val suffix = UUID.randomUUID().toString().take(8)
        val actorUser = iamRepository.insertUser(
            login = "iam_it_admin_$suffix",
            passwordHash = "synthetic-hash-for-it",
            fullName = "Тестовый Админ $suffix",
            email = "admin-$suffix@example.test",
            departmentId = null,
            active = true,
            createdBy = null,
            now = java.time.Instant.now()
        )
        val actor = SubjectPrincipal(
            userId = actorUser.id,
            login = actorUser.login,
            fullName = actorUser.fullName,
            email = actorUser.email,
            departmentId = null,
            active = true,
            version = actorUser.version,
            roleIds = emptySet(),
            permissions = setOf("*:*"),
            sessionId = UUID.randomUUID(),
            csrfToken = "csrf-it"
        )

        // 1. Departments: create hierarchy, prevent cycle, optimistic lock
        val rootDept = departmentService.create(
            CreateDepartmentRequest(code = "D_ROOT_$suffix", name = "Корневой отдел $suffix"),
            actor,
            "trace-d1"
        )
        val childDept = departmentService.create(
            CreateDepartmentRequest(code = "D_CHILD_$suffix", name = "Дочерний отдел $suffix", parentId = rootDept.id),
            actor,
            "trace-d2"
        )
        assertFailsWith<ValidationException> {
            departmentService.update(
                rootDept.id.toLong(),
                UpdateDepartmentRequest(name = "Корневой", parentId = childDept.id, version = rootDept.version),
                actor,
                "trace-d3"
            )
        }
        val updatedDept = departmentService.update(
            childDept.id.toLong(),
            UpdateDepartmentRequest(name = "Дочерний обновлённый $suffix", parentId = rootDept.id, version = childDept.version),
            actor,
            "trace-d4"
        )
        assertEquals("1", updatedDept.version)

        // 2. Roles & Permissions
        val role = roleService.create(
            CreateRoleRequest(
                code = "R_IT_$suffix",
                name = "Роль $suffix",
                description = "Синтетическая роль",
                permissions = listOf(
                    CreatePermissionRequest("wms", "read"),
                    CreatePermissionRequest("wms", "read")
                )
            ),
            actor,
            "trace-r1"
        )
        assertEquals(1, role.permissions.size)

        val extraPerm = permissionService.create(
            CreatePermissionWithRoleRequest(role.id, "demands", "read_any"),
            actor,
            "trace-p1"
        )
        assertEquals("demands", extraPerm.resource)

        // 3. Users: create (case-insensitive login uniqueness), options, session revocation
        val user = userAdminService.create(
            CreateUserRequest(
                login = "user_$suffix",
                password = "SyntheticPassword123!",
                fullName = "Синтетический Сотрудник $suffix",
                email = "u-$suffix@example.test",
                departmentId = updatedDept.id,
                roleIds = listOf(role.id)
            ),
            actor,
            "trace-u1"
        )
        assertFailsWith<ConflictException> {
            userAdminService.create(
                CreateUserRequest(
                    login = "USER_$suffix",
                    password = "SyntheticPassword123!",
                    fullName = "Дубликат"
                ),
                actor,
                "trace-u2"
            )
        }

        // Cannot delete role while assigned
        val inUse = assertFailsWith<ConflictException> {
            roleService.delete(role.id.toLong(), actor, "trace-r2")
        }
        assertEquals("ROLE_IN_USE", inUse.code)

        // Active session exists for user
        val userSession = sessionService.createSession(user.id.toLong(), rememberMe = false)
        assertNotNull(sessionService.loadPrincipal(userSession.id))

        // Updating role permissions revokes user's session
        roleService.update(
            role.id.toLong(),
            UpdateRoleRequest(
                code = role.code,
                name = "Роль обновлённая $suffix",
                description = "Обновлено",
                permissions = listOf(CreatePermissionRequest("wms", "read")),
                version = role.version
            ),
            actor,
            "trace-r3"
        )
        assertNull(sessionService.loadPrincipal(userSession.id))

        // Update user & detach role
        val updatedUser = userAdminService.update(
            user.id.toLong(),
            UpdateUserRequest(
                fullName = "Синтетический Сотрудник (Изм.) $suffix",
                email = user.email,
                departmentId = updatedDept.id,
                roleIds = emptyList(),
                version = user.version
            ),
            actor,
            "trace-u3"
        )
        assertTrue(updatedUser.roleIds.isEmpty())

        // Now role can be deleted cleanly
        roleService.delete(role.id.toLong(), actor, "trace-r4")

        // Deactivate user revokes session
        val s2 = sessionService.createSession(user.id.toLong(), rememberMe = false)
        val deactivated = userAdminService.setActive(
            user.id.toLong(),
            SetUserActiveRequest(active = false, version = updatedUser.version),
            actor,
            "trace-u4"
        )
        assertFalse(deactivated.active)
        assertNull(sessionService.loadPrincipal(s2.id))

        // Reset password bumps version
        val afterReset = userAdminService.resetPassword(
            user.id.toLong(),
            AdminResetPasswordRequest(newPassword = "NewSyntheticPassword456!", version = deactivated.version),
            actor,
            "trace-u5"
        )
        assertEquals("3", afterReset.version)

        // 4. Audit log query sees recorded events for this actor
        val auditPage = auditQueryService.list(userId = actorUser.id.toString(), limit = 20)
        assertTrue(auditPage.items.isNotEmpty())
        assertTrue(auditPage.items.any { it.action == "PASSWORD_RESET" && it.entityType == "USER" })
        assertTrue(auditPage.items.any { it.action == "DEACTIVATE" && it.entityType == "USER" })
        assertTrue(auditPage.items.none { (it.payload ?: "").contains("NewSyntheticPassword456") })
    }
}
