package org.supply.iam.internal

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.iam.api.AdminResetPasswordRequest
import org.supply.iam.api.CreateUserRequest
import org.supply.iam.api.SetUserActiveRequest
import org.supply.iam.api.UpdateOwnProfileRequest
import org.supply.iam.api.UpdateUserRequest
import org.supply.iam.api.UserDto
import org.supply.iam.api.UserOptionDto
import org.supply.platform.api.PageResponse
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.format.DateTimeFormatter

@Service
class UserAdminService(
    private val iamRepository: IamRepository,
    private val adminRepository: IamAdminRepository,
    private val passwordHasher: PasswordHasher,
    private val sessionService: SessionService,
    private val auditPort: AuditPort,
    private val clock: Clock
) {
    fun list(
        cursor: String? = null,
        limit: Int? = null,
        search: String? = null,
        active: Boolean? = null
    ): PageResponse<UserDto> {
        val pageLimit = IamParsing.validateLimit(limit)
        val afterId = IamParsing.decodeCursor(cursor)
        val rows = adminRepository.listUsers(afterId = afterId, limit = pageLimit + 1, search = search, active = active)
        val hasMore = rows.size > pageLimit
        val page = if (hasMore) rows.take(pageLimit) else rows
        val userIds = page.map { it.id }
        val rolesByUser = adminRepository.listRoleIdsByUserIds(userIds)
        val permsByUser = adminRepository.listPermissionsByUserIds(userIds)
        val items = page.map { user ->
            toDto(
                user = user,
                roleIds = rolesByUser[user.id].orEmpty().map { it.toString() },
                permissions = permsByUser[user.id].orEmpty()
            )
        }
        val nextCursor = if (hasMore) IamParsing.encodeCursor(rows[pageLimit - 1].id) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    fun listOptions(): List<UserOptionDto> =
        adminRepository.listActiveUsers(limit = 200).map { user ->
            UserOptionDto(id = user.id.toString(), fullName = user.fullName)
        }

    fun get(id: Long, actor: SubjectPrincipal): UserDto {
        if (actor.userId != id && !actor.hasPermission("users", "read_any")) {
            throw ForbiddenException("Недостаточно прав для просмотра карточки другого пользователя")
        }
        val user = iamRepository.findUserById(id)
            ?: throw NotFoundException("Пользователь не найден", details = mapOf("id" to id.toString()))
        return toDto(user)
    }

    @Transactional
    fun create(request: CreateUserRequest, actor: SubjectPrincipal, traceId: String): UserDto {
        val login = request.login.trim().lowercase()
        val fullName = request.fullName.trim()
        val email = request.email?.trim()?.takeIf { it.isNotEmpty() }
        if (!LOGIN_REGEX.matches(login)) {
            throw ValidationException(
                message = "Логин может содержать только латинские буквы, цифры, точку, дефис и подчёркивание (3–64 символа)",
                details = mapOf("field" to "login")
            )
        }
        if (fullName.length < 2) {
            throw ValidationException("ФИО должно содержать минимум 2 символа", details = mapOf("field" to "fullName"))
        }
        if (request.password.length < 8) {
            throw ValidationException("Пароль должен содержать минимум 8 символов", details = mapOf("field" to "password"))
        }
        if (adminRepository.existsUserByLogin(login)) {
            throw ConflictException(
                message = "Пользователь с логином '$login' уже существует",
                code = "LOGIN_ALREADY_EXISTS",
                details = mapOf("field" to "login")
            )
        }

        val departmentId = IamParsing.parseOptionalId(request.departmentId, "departmentId")
        if (departmentId != null && adminRepository.findDepartmentById(departmentId) == null) {
            throw NotFoundException("Подразделение не найдено", details = mapOf("departmentId" to departmentId.toString()))
        }

        val roleIds = request.roleIds.map { IamParsing.parseId(it, "roleIds") }.distinct()
        validateRolesExist(roleIds)

        val created = iamRepository.insertUser(
            login = login,
            passwordHash = passwordHasher.hash(request.password),
            fullName = fullName,
            email = email,
            departmentId = departmentId,
            active = true,
            createdBy = actor.userId,
            now = clock.instant()
        )
        if (roleIds.isNotEmpty()) {
            adminRepository.replaceUserRoles(created.id, roleIds)
        }
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "CREATE",
                entityType = "USER",
                entityId = created.id,
                traceId = traceId,
                details = mapOf("login" to created.login, "roleIds" to roleIds.map { it.toString() })
            )
        )
        return toDto(created)
    }

    @Transactional
    fun update(id: Long, request: UpdateUserRequest, actor: SubjectPrincipal, traceId: String): UserDto {
        if (actor.userId != id && !actor.hasPermission("users", "update_any")) {
            throw ForbiddenException("Недостаточно прав для изменения другого пользователя")
        }
        val existing = iamRepository.findUserById(id)
            ?: throw NotFoundException("Пользователь не найден", details = mapOf("id" to id.toString()))

        val fullName = request.fullName.trim()
        if (fullName.length < 2) {
            throw ValidationException("ФИО должно содержать минимум 2 символа", details = mapOf("field" to "fullName"))
        }
        val email = request.email?.trim()?.takeIf { it.isNotEmpty() }
        val departmentId = IamParsing.parseOptionalId(request.departmentId, "departmentId")
        if (departmentId != null && adminRepository.findDepartmentById(departmentId) == null) {
            throw NotFoundException("Подразделение не найдено", details = mapOf("departmentId" to departmentId.toString()))
        }
        val expectedVersion = IamParsing.parseVersion(request.version)

        val roleIds = request.roleIds?.map { IamParsing.parseId(it, "roleIds") }?.distinct()
        if (roleIds != null) {
            validateRolesExist(roleIds)
        }

        val updated = adminRepository.updateUser(
            id = id,
            fullName = fullName,
            email = email,
            departmentId = departmentId,
            expectedVersion = expectedVersion
        ) ?: throw ConflictException(
            message = "Учётная запись изменена параллельно, обновите карточку",
            code = "VERSION_CONFLICT",
            details = mapOf("version" to existing.version.toString())
        )

        if (roleIds != null) {
            adminRepository.replaceUserRoles(id, roleIds)
            sessionService.revokeAllUserSessions(id)
        }

        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "UPDATE",
                entityType = "USER",
                entityId = updated.id,
                traceId = traceId,
                details = buildMap {
                    put("login", updated.login)
                    if (roleIds != null) put("roleIds", roleIds.map { it.toString() })
                }
            )
        )
        return toDto(updated)
    }

    @Transactional
    fun updateOwnProfile(request: UpdateOwnProfileRequest, actor: SubjectPrincipal, traceId: String): UserDto {
        val fullName = request.fullName.trim()
        if (fullName.length < 2) {
            throw ValidationException("ФИО должно содержать минимум 2 символа", details = mapOf("field" to "fullName"))
        }
        val existing = iamRepository.findUserById(actor.userId)
            ?: throw NotFoundException("Пользователь не найден", details = mapOf("id" to actor.userId.toString()))
        val expectedVersion = IamParsing.parseVersion(request.version)
        val email = request.email?.trim()?.takeIf { it.isNotEmpty() }

        val updated = adminRepository.updateUser(
            id = actor.userId,
            fullName = fullName,
            email = email,
            departmentId = existing.departmentId,
            expectedVersion = expectedVersion
        ) ?: throw ConflictException(
            message = "Профиль изменён параллельно, обновите страницу",
            code = "VERSION_CONFLICT",
            details = mapOf("version" to existing.version.toString())
        )

        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "UPDATE_OWN_PROFILE",
                entityType = "USER",
                entityId = updated.id,
                traceId = traceId,
                details = mapOf("fullName" to updated.fullName)
            )
        )
        return toDto(updated)
    }

    @Transactional
    fun setActive(id: Long, request: SetUserActiveRequest, actor: SubjectPrincipal, traceId: String): UserDto {
        if (actor.userId == id) {
            throw ForbiddenException(
                message = "Нельзя изменить статус активности собственной учётной записи",
                code = "SELF_DEACTIVATION_FORBIDDEN"
            )
        }
        val existing = iamRepository.findUserById(id)
            ?: throw NotFoundException("Пользователь не найден", details = mapOf("id" to id.toString()))
        val expectedVersion = IamParsing.parseVersion(request.version)

        val updated = adminRepository.setUserActive(id, request.active, expectedVersion)
            ?: throw ConflictException(
                message = "Учётная запись изменена параллельно, обновите карточку",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to existing.version.toString())
            )

        sessionService.revokeAllUserSessions(id)
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = if (request.active) "ACTIVATE" else "DEACTIVATE",
                entityType = "USER",
                entityId = updated.id,
                traceId = traceId,
                details = mapOf("login" to updated.login, "active" to request.active)
            )
        )
        return toDto(updated)
    }

    @Transactional
    fun resetPassword(id: Long, request: AdminResetPasswordRequest, actor: SubjectPrincipal, traceId: String): UserDto {
        if (request.newPassword.length < 8) {
            throw ValidationException("Пароль должен содержать минимум 8 символов", details = mapOf("field" to "newPassword"))
        }
        val existing = iamRepository.findUserById(id)
            ?: throw NotFoundException("Пользователь не найден", details = mapOf("id" to id.toString()))
        val expectedVersion = IamParsing.parseVersion(request.version)

        val newHash = passwordHasher.hash(request.newPassword)
        val updated = iamRepository.updatePasswordHash(id, expectedVersion, newHash)
            ?: throw ConflictException(
                message = "Учётная запись изменена параллельно, обновите карточку",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to existing.version.toString())
            )

        sessionService.revokeAllUserSessions(id)
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "PASSWORD_RESET",
                entityType = "USER",
                entityId = updated.id,
                traceId = traceId,
                details = mapOf("login" to updated.login)
            )
        )
        return toDto(updated)
    }

    private fun validateRolesExist(roleIds: List<Long>) {
        if (roleIds.isEmpty()) return
        val existing = adminRepository.findExistingRoleIds(roleIds)
        val missing = roleIds.filterNot { it in existing }
        if (missing.isNotEmpty()) {
            throw NotFoundException(
                message = "Роль не найдена",
                details = mapOf("roleIds" to missing.map { it.toString() })
            )
        }
    }

    private fun toDto(user: UserEntity): UserDto = toDto(
        user = user,
        roleIds = iamRepository.findRoleIds(user.id).sorted().map { it.toString() },
        permissions = iamRepository.findPermissions(user.id).sorted()
    )

    private fun toDto(user: UserEntity, roleIds: List<String>, permissions: List<String>): UserDto = UserDto(
        id = user.id.toString(),
        login = user.login,
        fullName = user.fullName,
        email = user.email,
        departmentId = user.departmentId?.toString(),
        active = user.active,
        createdAt = DateTimeFormatter.ISO_INSTANT.format(user.createdAt),
        version = user.version.toString(),
        permissions = permissions,
        roleIds = roleIds
    )

    companion object {
        private val LOGIN_REGEX = Regex("^[a-z0-9._-]{3,64}$")
    }
}
