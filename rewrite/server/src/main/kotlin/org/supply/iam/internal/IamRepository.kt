package org.supply.iam.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.Record
import org.jooq.impl.DSL
import org.springframework.stereotype.Repository
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

data class UserEntity(
    val id: Long,
    val login: String,
    val passwordHash: String,
    val fullName: String,
    val email: String?,
    val departmentId: Long?,
    val active: Boolean,
    val createdAt: Instant,
    val version: Long
)

data class SessionEntity(
    val id: UUID,
    val userId: Long,
    val data: SessionData,
    val createdAt: Instant,
    val expiresAt: Instant
)

data class SessionData(
    val csrfToken: String,
    val rememberMe: Boolean = false
)

@Repository
class IamRepository(
    private val dsl: DSLContext,
    private val objectMapper: ObjectMapper
) {
    fun acquireBootstrapLock() {
        dsl.execute("SELECT pg_advisory_xact_lock(?)", BOOTSTRAP_ADVISORY_LOCK_KEY)
    }

    fun countUsers(): Long =
        dsl.selectCount().from(USERS).fetchOne(0, Long::class.javaObjectType) ?: 0L

    fun findUserById(id: Long): UserEntity? =
        dsl.select(
            U_ID, U_LOGIN, U_PASSWORD_HASH, U_FULL_NAME, U_EMAIL,
            U_DEPARTMENT_ID, U_ACTIVE, U_CREATED_AT, U_VERSION
        )
            .from(USERS)
            .where(U_ID.eq(id))
            .fetchOne(::mapUser)

    fun findUserByLogin(login: String): UserEntity? =
        dsl.select(
            U_ID, U_LOGIN, U_PASSWORD_HASH, U_FULL_NAME, U_EMAIL,
            U_DEPARTMENT_ID, U_ACTIVE, U_CREATED_AT, U_VERSION
        )
            .from(USERS)
            .where(DSL.lower(U_LOGIN).eq(login.trim().lowercase()))
            .fetchOne(::mapUser)

    fun insertUser(
        login: String,
        passwordHash: String,
        fullName: String,
        email: String?,
        departmentId: Long?,
        active: Boolean,
        createdBy: Long?,
        now: Instant
    ): UserEntity {
        val createdAt = OffsetDateTime.ofInstant(now, ZoneOffset.UTC)
        val record = dsl.insertInto(USERS)
            .set(U_LOGIN, login)
            .set(U_PASSWORD_HASH, passwordHash)
            .set(U_FULL_NAME, fullName)
            .set(U_EMAIL, email)
            .set(U_DEPARTMENT_ID, departmentId)
            .set(U_ACTIVE, active)
            .set(U_CREATED_AT, createdAt)
            .set(U_CREATED_BY, createdBy)
            .set(U_VERSION, 0L)
            .returning(
                U_ID, U_LOGIN, U_PASSWORD_HASH, U_FULL_NAME, U_EMAIL,
                U_DEPARTMENT_ID, U_ACTIVE, U_CREATED_AT, U_VERSION
            )
            .fetchOne() ?: error("Failed to insert user")
        return mapUser(record)
    }

    fun updatePasswordHash(userId: Long, expectedVersion: Long, newHash: String): UserEntity? {
        val record = dsl.update(USERS)
            .set(U_PASSWORD_HASH, newHash)
            .set(U_VERSION, U_VERSION.plus(1L))
            .where(U_ID.eq(userId).and(U_VERSION.eq(expectedVersion)))
            .returning(
                U_ID, U_LOGIN, U_PASSWORD_HASH, U_FULL_NAME, U_EMAIL,
                U_DEPARTMENT_ID, U_ACTIVE, U_CREATED_AT, U_VERSION
            )
            .fetchOne()
        return record?.let(::mapUser)
    }

    fun ensureRole(code: String, name: String, description: String): Long {
        val existing = dsl.select(R_ID)
            .from(ROLES)
            .where(R_CODE.eq(code))
            .fetchOne(R_ID)
        if (existing != null) return existing
        return dsl.insertInto(ROLES)
            .set(R_CODE, code)
            .set(R_NAME, name)
            .set(R_DESCRIPTION, description)
            .onConflict(R_CODE)
            .doNothing()
            .returning(R_ID)
            .fetchOne(R_ID)
            ?: dsl.select(R_ID).from(ROLES).where(R_CODE.eq(code)).fetchOne(R_ID)!!
    }

    fun ensurePermission(roleId: Long, resource: String, action: String, scope: String? = null) {
        val exists = dsl.fetchExists(
            dsl.selectOne()
                .from(PERMISSIONS)
                .where(P_ROLE_ID.eq(roleId))
                .and(P_RESOURCE.eq(resource))
                .and(P_ACTION.eq(action))
                .and(if (scope == null) P_SCOPE.isNull else P_SCOPE.eq(scope))
        )
        if (!exists) {
            dsl.insertInto(PERMISSIONS)
                .set(P_ROLE_ID, roleId)
                .set(P_RESOURCE, resource)
                .set(P_ACTION, action)
                .set(P_SCOPE, scope)
                .execute()
        }
    }

    fun assignRole(userId: Long, roleId: Long) {
        dsl.insertInto(USER_ROLES)
            .set(UR_USER_ID, userId)
            .set(UR_ROLE_ID, roleId)
            .onConflictDoNothing()
            .execute()
    }

    fun findRoleIds(userId: Long): Set<Long> =
        dsl.select(UR_ROLE_ID)
            .from(USER_ROLES)
            .where(UR_USER_ID.eq(userId))
            .fetchSet(UR_ROLE_ID)

    fun findPermissions(userId: Long): Set<String> =
        dsl.select(P_RESOURCE, P_ACTION)
            .from(PERMISSIONS)
            .join(USER_ROLES).on(P_ROLE_ID.eq(UR_ROLE_ID))
            .where(UR_USER_ID.eq(userId))
            .fetch { rec -> "${rec.get(P_RESOURCE)}:${rec.get(P_ACTION)}" }
            .toSet()

    fun insertSession(id: UUID, userId: Long, data: SessionData, createdAt: Instant, expiresAt: Instant) {
        val json = JSONB.valueOf(objectMapper.writeValueAsString(data))
        dsl.insertInto(SESSIONS)
            .set(S_ID, id)
            .set(S_USER_ID, userId)
            .set(S_DATA, json)
            .set(S_CREATED_AT, OffsetDateTime.ofInstant(createdAt, ZoneOffset.UTC))
            .set(S_EXPIRES_AT, OffsetDateTime.ofInstant(expiresAt, ZoneOffset.UTC))
            .execute()
    }

    fun findSession(id: UUID): SessionEntity? {
        val record = dsl.select(S_ID, S_USER_ID, S_DATA, S_CREATED_AT, S_EXPIRES_AT)
            .from(SESSIONS)
            .where(S_ID.eq(id))
            .fetchOne() ?: return null
        val rawJson = record.get(S_DATA)?.data() ?: "{}"
        val sessionData = try {
            objectMapper.readValue(rawJson, SessionData::class.java)
        } catch (_: Exception) {
            return null
        }
        return SessionEntity(
            id = record.get(S_ID),
            userId = record.get(S_USER_ID),
            data = sessionData,
            createdAt = record.get(S_CREATED_AT).toInstant(),
            expiresAt = record.get(S_EXPIRES_AT).toInstant()
        )
    }

    fun deleteSession(id: UUID): Int =
        dsl.deleteFrom(SESSIONS)
            .where(S_ID.eq(id))
            .execute()

    fun deleteSessionsByUserId(userId: Long): Int =
        dsl.deleteFrom(SESSIONS)
            .where(S_USER_ID.eq(userId))
            .execute()

    private fun mapUser(record: Record): UserEntity = UserEntity(
        id = record.get(U_ID),
        login = record.get(U_LOGIN),
        passwordHash = record.get(U_PASSWORD_HASH),
        fullName = record.get(U_FULL_NAME),
        email = record.get(U_EMAIL),
        departmentId = record.get(U_DEPARTMENT_ID),
        active = record.get(U_ACTIVE),
        createdAt = record.get(U_CREATED_AT).toInstant(),
        version = record.get(U_VERSION)
    )

    companion object {
        private const val BOOTSTRAP_ADVISORY_LOCK_KEY = 420001001L

        private val USERS = DSL.table(DSL.name("iam", "users"))
        private val U_ID = DSL.field(DSL.name("iam", "users", "id"), Long::class.javaObjectType)
        private val U_LOGIN = DSL.field(DSL.name("iam", "users", "login"), String::class.java)
        private val U_PASSWORD_HASH = DSL.field(DSL.name("iam", "users", "password_hash"), String::class.java)
        private val U_FULL_NAME = DSL.field(DSL.name("iam", "users", "full_name"), String::class.java)
        private val U_EMAIL = DSL.field(DSL.name("iam", "users", "email"), String::class.java)
        private val U_DEPARTMENT_ID = DSL.field(DSL.name("iam", "users", "department_id"), Long::class.javaObjectType)
        private val U_ACTIVE = DSL.field(DSL.name("iam", "users", "active"), Boolean::class.javaObjectType)
        private val U_CREATED_AT = DSL.field(DSL.name("iam", "users", "created_at"), OffsetDateTime::class.java)
        private val U_CREATED_BY = DSL.field(DSL.name("iam", "users", "created_by"), Long::class.javaObjectType)
        private val U_VERSION = DSL.field(DSL.name("iam", "users", "version"), Long::class.javaObjectType)

        private val ROLES = DSL.table(DSL.name("iam", "roles"))
        private val R_ID = DSL.field(DSL.name("iam", "roles", "id"), Long::class.javaObjectType)
        private val R_CODE = DSL.field(DSL.name("iam", "roles", "code"), String::class.java)
        private val R_NAME = DSL.field(DSL.name("iam", "roles", "name"), String::class.java)
        private val R_DESCRIPTION = DSL.field(DSL.name("iam", "roles", "description"), String::class.java)

        private val USER_ROLES = DSL.table(DSL.name("iam", "user_roles"))
        private val UR_USER_ID = DSL.field(DSL.name("iam", "user_roles", "user_id"), Long::class.javaObjectType)
        private val UR_ROLE_ID = DSL.field(DSL.name("iam", "user_roles", "role_id"), Long::class.javaObjectType)

        private val PERMISSIONS = DSL.table(DSL.name("iam", "permissions"))
        private val P_ROLE_ID = DSL.field(DSL.name("iam", "permissions", "role_id"), Long::class.javaObjectType)
        private val P_RESOURCE = DSL.field(DSL.name("iam", "permissions", "resource"), String::class.java)
        private val P_ACTION = DSL.field(DSL.name("iam", "permissions", "action"), String::class.java)
        private val P_SCOPE = DSL.field(DSL.name("iam", "permissions", "scope"), String::class.java)

        private val SESSIONS = DSL.table(DSL.name("iam", "sessions"))
        private val S_ID = DSL.field(DSL.name("iam", "sessions", "id"), UUID::class.java)
        private val S_USER_ID = DSL.field(DSL.name("iam", "sessions", "user_id"), Long::class.javaObjectType)
        private val S_DATA = DSL.field(DSL.name("iam", "sessions", "data"), JSONB::class.java)
        private val S_CREATED_AT = DSL.field(DSL.name("iam", "sessions", "created_at"), OffsetDateTime::class.java)
        private val S_EXPIRES_AT = DSL.field(DSL.name("iam", "sessions", "expires_at"), OffsetDateTime::class.java)
    }
}
