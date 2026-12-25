package org.supply.iam.internal

import org.springframework.stereotype.Service
import org.supply.config.AppProperties
import org.supply.platform.security.SubjectPrincipal
import java.security.SecureRandom
import java.time.Clock
import java.time.Duration
import java.util.Base64
import java.util.UUID

data class CreatedSession(
    val id: UUID,
    val userId: Long,
    val csrfToken: String,
    val rememberMe: Boolean,
    val ttl: Duration
)

@Service
class SessionService(
    private val iamRepository: IamRepository,
    private val appProperties: AppProperties,
    private val clock: Clock
) {
    private val secureRandom = SecureRandom()

    fun createSession(userId: Long, rememberMe: Boolean): CreatedSession {
        val now = clock.instant()
        val ttlMinutes = if (rememberMe) {
            appProperties.session.rememberTtlMinutes
        } else {
            appProperties.session.ttlMinutes
        }
        val ttl = Duration.ofMinutes(ttlMinutes)
        val expiresAt = now.plus(ttl)
        val sessionId = UUID.randomUUID()
        val csrfToken = generateCsrfToken()
        iamRepository.insertSession(
            id = sessionId,
            userId = userId,
            data = SessionData(csrfToken = csrfToken, rememberMe = rememberMe),
            createdAt = now,
            expiresAt = expiresAt
        )
        return CreatedSession(
            id = sessionId,
            userId = userId,
            csrfToken = csrfToken,
            rememberMe = rememberMe,
            ttl = ttl
        )
    }

    fun loadPrincipal(sessionId: UUID): SubjectPrincipal? {
        val session = iamRepository.findSession(sessionId) ?: return null
        val now = clock.instant()
        if (!session.expiresAt.isAfter(now)) {
            iamRepository.deleteSession(sessionId)
            return null
        }
        val user = iamRepository.findUserById(session.userId) ?: return null
        if (!user.active) {
            iamRepository.deleteSession(sessionId)
            return null
        }
        val roleIds = iamRepository.findRoleIds(user.id)
        val permissions = iamRepository.findPermissions(user.id)
        return SubjectPrincipal(
            userId = user.id,
            login = user.login,
            fullName = user.fullName,
            email = user.email,
            departmentId = user.departmentId,
            active = user.active,
            version = user.version,
            roleIds = roleIds,
            permissions = permissions,
            sessionId = session.id,
            csrfToken = session.data.csrfToken
        )
    }

    fun revokeSession(sessionId: UUID) {
        iamRepository.deleteSession(sessionId)
    }

    fun revokeAllUserSessions(userId: Long) {
        iamRepository.deleteSessionsByUserId(userId)
    }

    private fun generateCsrfToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }
}
