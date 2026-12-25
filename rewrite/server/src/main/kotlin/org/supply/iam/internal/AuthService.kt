package org.supply.iam.internal

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.config.AppProperties
import org.supply.iam.api.BootstrapRequest
import org.supply.iam.api.BootstrapStatusDto
import org.supply.iam.api.ChangePasswordRequest
import org.supply.iam.api.LoginRequest
import org.supply.iam.api.UserDto
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.RateLimitException
import org.supply.platform.error.UnauthenticatedException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.format.DateTimeFormatter
import java.util.UUID

data class AuthResult(
    val user: UserDto,
    val session: CreatedSession
)

@Service
class AuthService(
    private val iamRepository: IamRepository,
    private val sessionService: SessionService,
    private val passwordHasher: PasswordHasher,
    private val loginThrottleService: LoginThrottleService,
    private val auditPort: AuditPort,
    private val appProperties: AppProperties,
    private val clock: Clock
) {
    fun getBootstrapStatus(): BootstrapStatusDto =
        BootstrapStatusDto(required = iamRepository.countUsers() == 0L)

    @Transactional
    fun bootstrap(request: BootstrapRequest, clientIp: String, traceId: String): AuthResult {
        if (!appProperties.bootstrap.enabled) {
            throw ForbiddenException(
                message = "Первичная настройка администратора отключена",
                code = "BOOTSTRAP_DISABLED"
            )
        }
        val normalizedLogin = normalizeLogin(request.login)
        validateLogin(normalizedLogin)
        validatePassword(request.password)
        val fullName = request.fullName.trim()
        if (fullName.length < 2) {
            throw ValidationException("ФИО должно содержать минимум 2 символа")
        }

        // Serialize concurrent bootstrap requests so at most one administrator is created.
        iamRepository.acquireBootstrapLock()
        if (iamRepository.countUsers() > 0L) {
            throw ConflictException(
                message = "Система уже инициализирована",
                code = "BOOTSTRAP_ALREADY_COMPLETED"
            )
        }

        val adminRoleId = iamRepository.ensureRole(
            code = ADMIN_ROLE_CODE,
            name = "Администратор",
            description = "Полный доступ ко всем ресурсам системы"
        )
        iamRepository.ensurePermission(adminRoleId, "*", "*")

        val passwordHash = passwordHasher.hash(request.password)
        val user = iamRepository.insertUser(
            login = normalizedLogin,
            passwordHash = passwordHash,
            fullName = fullName,
            email = null,
            departmentId = null,
            active = true,
            createdBy = null,
            now = clock.instant()
        )
        iamRepository.assignRole(user.id, adminRoleId)

        val session = sessionService.createSession(user.id, rememberMe = false)
        val dto = toUserDto(user)

        auditPort.record(
            AuditEvent(
                userId = user.id,
                action = "AUTH_BOOTSTRAP",
                entityType = "USER",
                entityId = user.id,
                traceId = traceId,
                details = mapOf("login" to user.login, "ip" to clientIp)
            )
        )
        return AuthResult(user = dto, session = session)
    }

    fun login(request: LoginRequest, clientIp: String, traceId: String): AuthResult {
        val normalizedLogin = normalizeLogin(request.login)
        val throttle = loginThrottleService.isBlocked(normalizedLogin, clientIp)
        if (throttle.blocked) {
            auditPort.record(
                AuditEvent(
                    userId = null,
                    action = "AUTH_LOGIN_THROTTLED",
                    entityType = "USER",
                    entityId = 0L,
                    traceId = traceId,
                    details = mapOf("login" to normalizedLogin, "ip" to clientIp)
                )
            )
            throw RateLimitException(
                message = "Слишком много неудачных попыток входа. Повторите позже",
                retryAfterSeconds = throttle.retryAfterSeconds,
                code = "LOGIN_THROTTLED"
            )
        }

        val user = iamRepository.findUserByLogin(normalizedLogin)
        if (user == null) {
            passwordHasher.verifyDummy(request.password)
            loginThrottleService.recordFailure(normalizedLogin, clientIp)
            auditPort.record(
                AuditEvent(
                    userId = null,
                    action = "AUTH_LOGIN_FAILED",
                    entityType = "USER",
                    entityId = 0L,
                    traceId = traceId,
                    details = mapOf("login" to normalizedLogin, "ip" to clientIp, "reason" to "INVALID_CREDENTIALS")
                )
            )
            throw UnauthenticatedException(
                message = INVALID_CREDENTIALS_MESSAGE,
                code = "INVALID_CREDENTIALS"
            )
        }

        val passwordValid = passwordHasher.verify(request.password, user.passwordHash)
        if (!passwordValid || !user.active) {
            loginThrottleService.recordFailure(normalizedLogin, clientIp)
            auditPort.record(
                AuditEvent(
                    userId = user.id,
                    action = "AUTH_LOGIN_FAILED",
                    entityType = "USER",
                    entityId = user.id,
                    traceId = traceId,
                    details = mapOf(
                        "login" to normalizedLogin,
                        "ip" to clientIp,
                        "reason" to if (!user.active) "INACTIVE" else "INVALID_CREDENTIALS"
                    )
                )
            )
            throw UnauthenticatedException(
                message = INVALID_CREDENTIALS_MESSAGE,
                code = "INVALID_CREDENTIALS"
            )
        }

        loginThrottleService.clearAccountFailures(normalizedLogin)

        val currentUser = if (passwordHasher.needsRehash(user.passwordHash)) {
            iamRepository.updatePasswordHash(user.id, user.version, passwordHasher.hash(request.password)) ?: user
        } else {
            user
        }

        val session = sessionService.createSession(currentUser.id, rememberMe = request.rememberMe)
        val dto = toUserDto(currentUser)

        auditPort.record(
            AuditEvent(
                userId = currentUser.id,
                action = "AUTH_LOGIN_SUCCESS",
                entityType = "USER",
                entityId = currentUser.id,
                traceId = traceId,
                details = mapOf("login" to currentUser.login, "ip" to clientIp, "rememberMe" to request.rememberMe)
            )
        )
        return AuthResult(user = dto, session = session)
    }

    fun logout(sessionId: UUID?, userId: Long?, traceId: String) {
        if (sessionId != null) {
            sessionService.revokeSession(sessionId)
            auditPort.record(
                AuditEvent(
                    userId = userId,
                    action = "AUTH_LOGOUT",
                    entityType = "USER",
                    entityId = userId ?: 0L,
                    traceId = traceId
                )
            )
        }
    }

    fun me(principal: SubjectPrincipal): UserDto {
        val fresh = iamRepository.findUserById(principal.userId)
            ?: throw UnauthenticatedException()
        if (!fresh.active) {
            throw UnauthenticatedException("Учётная запись деактивирована", code = "ACCOUNT_DISABLED")
        }
        return toUserDto(fresh)
    }

    @Transactional
    fun changePassword(
        principal: SubjectPrincipal,
        request: ChangePasswordRequest,
        traceId: String
    ): AuthResult {
        validatePassword(request.newPassword)
        val user = iamRepository.findUserById(principal.userId)
            ?: throw UnauthenticatedException()
        if (!passwordHasher.verify(request.currentPassword, user.passwordHash)) {
            throw UnauthenticatedException(
                message = "Текущий пароль указан неверно",
                code = "INVALID_CREDENTIALS"
            )
        }
        val newHash = passwordHasher.hash(request.newPassword)
        val updated = iamRepository.updatePasswordHash(user.id, user.version, newHash)
            ?: throw ConflictException(
                message = "Учётная запись изменена параллельно, повторите операцию",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to user.version.toString())
            )
        // Revoke all previous sessions and issue a fresh rotated session.
        sessionService.revokeAllUserSessions(updated.id)
        val newSession = sessionService.createSession(updated.id, rememberMe = false)

        auditPort.record(
            AuditEvent(
                userId = updated.id,
                action = "AUTH_PASSWORD_CHANGED",
                entityType = "USER",
                entityId = updated.id,
                traceId = traceId
            )
        )
        return AuthResult(user = toUserDto(updated), session = newSession)
    }

    private fun toUserDto(user: UserEntity): UserDto {
        val roleIds = iamRepository.findRoleIds(user.id).sorted().map { it.toString() }
        val permissions = iamRepository.findPermissions(user.id).sorted()
        return UserDto(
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
    }

    private fun normalizeLogin(raw: String): String = raw.trim().lowercase()

    private fun validateLogin(login: String) {
        if (!LOGIN_REGEX.matches(login)) {
            throw ValidationException(
                message = "Логин может содержать только латинские буквы, цифры, точку, дефис и подчёркивание (3–64 символа)",
                details = mapOf("field" to "login")
            )
        }
    }

    private fun validatePassword(password: String) {
        if (password.length < 8) {
            throw ValidationException(
                message = "Пароль должен содержать минимум 8 символов",
                details = mapOf("field" to "password")
            )
        }
    }

    companion object {
        const val ADMIN_ROLE_CODE = "ADMIN"
        const val INVALID_CREDENTIALS_MESSAGE = "Неверный логин или пароль"
        private val LOGIN_REGEX = Regex("^[a-z0-9._-]{3,64}$")
    }
}
