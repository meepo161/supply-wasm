package org.example.project.service

import org.example.project.dto.CreateRoleRequest
import org.example.project.dto.RoleDto
import org.example.project.dto.UpdateRoleRequest
import org.example.project.exception.ConflictException
import org.example.project.exception.NotFoundException
import org.example.project.exception.ValidationException
import org.example.project.model.CurrentUser
import org.example.project.repository.PermissionRepository
import org.example.project.repository.RoleRepository
import org.example.project.repository.UserRolesRepository
import org.jooq.DSLContext
import org.jooq.TransactionalCallable

class RoleService(
    private val dsl: DSLContext,
    private val roleRepository: RoleRepository,
    private val permissionRepository: PermissionRepository,
    private val userRolesRepository: UserRolesRepository,
    private val auditService: AuditService
) {

    fun list(): List<RoleDto> {
        return roleRepository.list().map { it.toDto() }
    }

    fun create(request: CreateRoleRequest, currentUser: CurrentUser): RoleDto {
        validate(request.code, request.name, request.permissions)
        if (roleRepository.existsByCode(request.code)) {
            throw ValidationException("Role code already exists", mapOf("code" to "already_exists"))
        }
        val role = dsl.transactionResult(TransactionalCallable {
            val created = roleRepository.create(request.code.trim(), request.name.trim(), request.description)
            request.permissions.distinctBy { permissionKey(it.resource, it.action, it.scope) }.forEach { perm ->
                permissionRepository.create(created.id, perm.resource, perm.action, perm.scope)
            }
            created
        })
        auditService.log(currentUser.userId, "CREATE", "ROLE", role.id, mapOf("code" to role.code))
        return role.toDto()
    }

    fun get(id: Long): RoleDto {
        val role = roleRepository.findById(id) ?: throw NotFoundException("role", id)
        return role.toDto()
    }

    fun update(id: Long, request: UpdateRoleRequest, currentUser: CurrentUser): RoleDto {
        validate(request.code, request.name, request.permissions)
        val existing = roleRepository.findById(id) ?: throw NotFoundException("role", id)
        if (request.code.trim() != existing.code && roleRepository.existsByCode(request.code.trim())) {
            throw ValidationException("Role code already exists", mapOf("code" to "already_exists"))
        }
        val role = dsl.transactionResult(TransactionalCallable {
            val updated = roleRepository.update(id, request.code.trim(), request.name.trim(), request.description)
            // Полная синхронизация набора прав роли с запросом.
            permissionRepository.deleteByRoleId(id)
            request.permissions.distinctBy { permissionKey(it.resource, it.action, it.scope) }.forEach { perm ->
                permissionRepository.create(id, perm.resource, perm.action, perm.scope)
            }
            updated
        })
        auditService.log(
            currentUser.userId, "UPDATE", "ROLE", role.id,
            mapOf("code" to role.code, "permissions" to request.permissions.size.toString())
        )
        return role.toDto()
    }

    fun delete(id: Long, currentUser: CurrentUser) {
        val role = roleRepository.findById(id) ?: throw NotFoundException("role", id)
        val assignedUsers = userRolesRepository.countUsersWithRole(id)
        if (assignedUsers > 0) {
            throw ConflictException("Role ${role.code} is assigned to $assignedUsers user(s) and cannot be deleted")
        }
        dsl.transactionResult(TransactionalCallable {
            permissionRepository.deleteByRoleId(id)
            roleRepository.delete(id)
        })
        auditService.log(currentUser.userId, "DELETE", "ROLE", role.id, mapOf("code" to role.code))
    }

    private fun validate(code: String, name: String, permissions: List<org.example.project.dto.CreatePermissionRequest>) {
        if (code.isBlank()) throw ValidationException("Code is required")
        if (name.isBlank()) throw ValidationException("Name is required")
        permissions.forEach { perm ->
            if (perm.resource.isBlank() || perm.action.isBlank()) {
                throw ValidationException("Permission resource and action are required")
            }
        }
    }

    private fun permissionKey(resource: String, action: String, scope: String?): String = "$resource:$action:${scope ?: ""}"
}
