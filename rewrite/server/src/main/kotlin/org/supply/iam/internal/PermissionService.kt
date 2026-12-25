package org.supply.iam.internal

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.iam.api.CreatePermissionWithRoleRequest
import org.supply.iam.api.PermissionDto
import org.supply.platform.api.PageResponse
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.format.DateTimeFormatter

@Service
class PermissionService(
    private val adminRepository: IamAdminRepository,
    private val sessionService: SessionService,
    private val auditPort: AuditPort
) {
    fun list(
        roleId: String? = null,
        cursor: String? = null,
        limit: Int? = null
    ): PageResponse<PermissionDto> {
        val pageLimit = IamParsing.validateLimit(limit)
        val afterId = IamParsing.decodeCursor(cursor)
        val parsedRoleId = IamParsing.parseOptionalId(roleId, "roleId")
        val rows = adminRepository.listPermissions(afterId = afterId, limit = pageLimit + 1, roleId = parsedRoleId)
        val hasMore = rows.size > pageLimit
        val items = (if (hasMore) rows.take(pageLimit) else rows).map(::toDto)
        val nextCursor = if (hasMore) IamParsing.encodeCursor(rows[pageLimit - 1].id) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    @Transactional
    fun create(request: CreatePermissionWithRoleRequest, actor: SubjectPrincipal, traceId: String): PermissionDto {
        val roleId = IamParsing.parseId(request.roleId, "roleId")
        val resource = request.resource.trim()
        val action = request.action.trim()
        val scope = request.scope?.trim()?.takeIf { it.isNotEmpty() }
        if (resource.isBlank() || action.isBlank()) {
            throw ValidationException("Ресурс и действие права обязательны")
        }
        if (adminRepository.findRoleById(roleId) == null) {
            throw NotFoundException("Роль не найдена", details = mapOf("roleId" to roleId.toString()))
        }
        if (adminRepository.existsPermission(roleId, resource, action, scope)) {
            throw ConflictException(
                message = "Такое разрешение уже назначено роли",
                code = "PERMISSION_ALREADY_EXISTS"
            )
        }
        val created = adminRepository.insertPermission(roleId, resource, action, scope)
        adminRepository.findUserIdsByRoleId(roleId).forEach { uid ->
            sessionService.revokeAllUserSessions(uid)
        }
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "CREATE",
                entityType = "PERMISSION",
                entityId = created.id,
                traceId = traceId,
                details = mapOf("roleId" to roleId.toString(), "resource" to created.resource, "action" to created.action)
            )
        )
        return toDto(created)
    }

    @Transactional
    fun delete(id: Long, actor: SubjectPrincipal, traceId: String) {
        val existing = adminRepository.findPermissionById(id)
            ?: throw NotFoundException("Разрешение не найдено", details = mapOf("id" to id.toString()))
        adminRepository.deletePermission(id)
        adminRepository.findUserIdsByRoleId(existing.roleId).forEach { uid ->
            sessionService.revokeAllUserSessions(uid)
        }
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "DELETE",
                entityType = "PERMISSION",
                entityId = existing.id,
                traceId = traceId,
                details = mapOf(
                    "roleId" to existing.roleId.toString(),
                    "resource" to existing.resource,
                    "action" to existing.action
                )
            )
        )
    }

    private fun toDto(perm: PermissionEntity): PermissionDto = PermissionDto(
        id = perm.id.toString(),
        roleId = perm.roleId.toString(),
        resource = perm.resource,
        action = perm.action,
        scope = perm.scope,
        createdAt = DateTimeFormatter.ISO_INSTANT.format(perm.createdAt)
    )
}
