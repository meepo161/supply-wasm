package org.supply.iam.internal

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.iam.api.CreatePermissionRequest
import org.supply.iam.api.CreateRoleRequest
import org.supply.iam.api.PermissionDto
import org.supply.iam.api.RoleDto
import org.supply.iam.api.UpdateRoleRequest
import org.supply.platform.api.PageResponse
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.format.DateTimeFormatter

@Service
class RoleService(
    private val adminRepository: IamAdminRepository,
    private val sessionService: SessionService,
    private val auditPort: AuditPort
) {
    fun list(cursor: String? = null, limit: Int? = null): PageResponse<RoleDto> {
        val pageLimit = IamParsing.validateLimit(limit)
        val afterId = IamParsing.decodeCursor(cursor)
        val rows = adminRepository.listRoles(afterId = afterId, limit = pageLimit + 1)
        val hasMore = rows.size > pageLimit
        val page = if (hasMore) rows.take(pageLimit) else rows
        val permsByRole = adminRepository.listPermissionsByRoleIds(page.map { it.id })
        val items = page.map { role -> toDto(role, permsByRole[role.id].orEmpty()) }
        val nextCursor = if (hasMore) IamParsing.encodeCursor(rows[pageLimit - 1].id) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    fun get(id: Long): RoleDto {
        val role = adminRepository.findRoleById(id)
            ?: throw NotFoundException("Роль не найдена", details = mapOf("id" to id.toString()))
        val perms = adminRepository.listPermissionsByRoleIds(listOf(id))[id].orEmpty()
        return toDto(role, perms)
    }

    @Transactional
    fun create(request: CreateRoleRequest, actor: SubjectPrincipal, traceId: String): RoleDto {
        val code = request.code.trim()
        val name = request.name.trim()
        validateRole(code, name, request.permissions)
        if (adminRepository.existsRoleByCode(code)) {
            throw ConflictException(
                message = "Роль с кодом '$code' уже существует",
                code = "ROLE_CODE_EXISTS",
                details = mapOf("field" to "code")
            )
        }
        val created = adminRepository.insertRole(
            code = code,
            name = name,
            description = request.description?.trim()?.takeIf { it.isNotEmpty() }
        )
        val savedPermissions = deduplicatePermissions(request.permissions).map { perm ->
            adminRepository.insertPermission(
                roleId = created.id,
                resource = perm.resource.trim(),
                action = perm.action.trim(),
                scope = perm.scope?.trim()?.takeIf { it.isNotEmpty() }
            )
        }
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "CREATE",
                entityType = "ROLE",
                entityId = created.id,
                traceId = traceId,
                details = mapOf("code" to created.code, "permissionsCount" to savedPermissions.size)
            )
        )
        return toDto(created, savedPermissions)
    }

    @Transactional
    fun update(id: Long, request: UpdateRoleRequest, actor: SubjectPrincipal, traceId: String): RoleDto {
        val code = request.code.trim()
        val name = request.name.trim()
        validateRole(code, name, request.permissions)
        val existing = adminRepository.findRoleById(id)
            ?: throw NotFoundException("Роль не найдена", details = mapOf("id" to id.toString()))
        if (!code.equals(existing.code, ignoreCase = true) && adminRepository.existsRoleByCode(code)) {
            throw ConflictException(
                message = "Роль с кодом '$code' уже существует",
                code = "ROLE_CODE_EXISTS",
                details = mapOf("field" to "code")
            )
        }
        val expectedVersion = IamParsing.parseOptionalVersion(request.version)
        val updated = adminRepository.updateRole(
            id = id,
            code = code,
            name = name,
            description = request.description?.trim()?.takeIf { it.isNotEmpty() },
            expectedVersion = expectedVersion
        ) ?: throw ConflictException(
            message = "Роль изменена параллельно, обновите карточку",
            code = "VERSION_CONFLICT",
            details = mapOf("version" to existing.version.toString())
        )

        adminRepository.deletePermissionsByRoleId(id)
        val savedPermissions = deduplicatePermissions(request.permissions).map { perm ->
            adminRepository.insertPermission(
                roleId = id,
                resource = perm.resource.trim(),
                action = perm.action.trim(),
                scope = perm.scope?.trim()?.takeIf { it.isNotEmpty() }
            )
        }

        // Revoke sessions of users holding this role so privilege changes take effect immediately.
        adminRepository.findUserIdsByRoleId(id).forEach { uid ->
            sessionService.revokeAllUserSessions(uid)
        }

        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "UPDATE",
                entityType = "ROLE",
                entityId = updated.id,
                traceId = traceId,
                details = mapOf("code" to updated.code, "permissionsCount" to savedPermissions.size)
            )
        )
        return toDto(updated, savedPermissions)
    }

    @Transactional
    fun delete(id: Long, actor: SubjectPrincipal, traceId: String) {
        val role = adminRepository.findRoleById(id)
            ?: throw NotFoundException("Роль не найдена", details = mapOf("id" to id.toString()))
        val assignedCount = adminRepository.countUsersWithRole(id)
        if (assignedCount > 0L) {
            throw ConflictException(
                message = "Роль '${role.code}' назначена пользователям ($assignedCount) и не может быть удалена",
                code = "ROLE_IN_USE",
                details = mapOf("assignedUsers" to assignedCount.toString())
            )
        }
        adminRepository.deletePermissionsByRoleId(id)
        adminRepository.deleteRole(id)
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "DELETE",
                entityType = "ROLE",
                entityId = role.id,
                traceId = traceId,
                details = mapOf("code" to role.code)
            )
        )
    }

    private fun validateRole(code: String, name: String, permissions: List<CreatePermissionRequest>) {
        if (code.isBlank()) throw ValidationException("Код роли обязателен", details = mapOf("field" to "code"))
        if (name.isBlank()) throw ValidationException("Название роли обязательно", details = mapOf("field" to "name"))
        permissions.forEach { perm ->
            if (perm.resource.isBlank() || perm.action.isBlank()) {
                throw ValidationException(
                    message = "Ресурс и действие права обязательны",
                    details = mapOf("field" to "permissions")
                )
            }
        }
    }

    private fun deduplicatePermissions(permissions: List<CreatePermissionRequest>): List<CreatePermissionRequest> =
        permissions.distinctBy {
            val res = it.resource.trim()
            val act = it.action.trim()
            val scope = it.scope?.trim().orEmpty()
            "$res:$act:$scope"
        }

    private fun toDto(role: RoleEntity, permissions: List<PermissionEntity>): RoleDto = RoleDto(
        id = role.id.toString(),
        code = role.code,
        name = role.name,
        description = role.description,
        version = role.version.toString(),
        permissions = permissions.map { perm ->
            PermissionDto(
                id = perm.id.toString(),
                roleId = perm.roleId.toString(),
                resource = perm.resource,
                action = perm.action,
                scope = perm.scope,
                createdAt = DateTimeFormatter.ISO_INSTANT.format(perm.createdAt)
            )
        }
    )
}
