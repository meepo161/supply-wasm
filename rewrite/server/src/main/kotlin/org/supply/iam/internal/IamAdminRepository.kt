package org.supply.iam.internal

import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.Record
import org.jooq.impl.DSL
import org.springframework.stereotype.Repository
import java.time.Instant
import java.time.OffsetDateTime

data class DepartmentEntity(
    val id: Long,
    val code: String,
    val name: String,
    val parentId: Long?,
    val headId: Long?,
    val version: Long
)

data class RoleEntity(
    val id: Long,
    val code: String,
    val name: String,
    val description: String?,
    val version: Long
)

data class PermissionEntity(
    val id: Long,
    val roleId: Long,
    val resource: String,
    val action: String,
    val scope: String?,
    val createdAt: Instant
)

data class AuditLogEntity(
    val id: Long,
    val userId: Long?,
    val userLogin: String?,
    val action: String,
    val entityType: String,
    val entityId: Long,
    val payload: String?,
    val createdAt: Instant
)

@Repository
class IamAdminRepository(
    private val dsl: DSLContext
) {
    // ---- Users ----

    fun listUsers(afterId: Long?, limit: Int, search: String?, active: Boolean?): List<UserEntity> {
        var condition: Condition = DSL.trueCondition()
        if (afterId != null) {
            condition = condition.and(U_ID.gt(afterId))
        }
        if (active != null) {
            condition = condition.and(U_ACTIVE.eq(active))
        }
        if (!search.isNullOrBlank()) {
            val pattern = "%${search.trim().lowercase()}%"
            condition = condition.and(
                DSL.lower(U_LOGIN).like(pattern)
                    .or(DSL.lower(U_FULL_NAME).like(pattern))
                    .or(DSL.lower(DSL.coalesce(U_EMAIL, "")).like(pattern))
            )
        }
        return dsl.select(
            U_ID, U_LOGIN, U_PASSWORD_HASH, U_FULL_NAME, U_EMAIL,
            U_DEPARTMENT_ID, U_ACTIVE, U_CREATED_AT, U_VERSION
        )
            .from(USERS)
            .where(condition)
            .orderBy(U_ID.asc())
            .limit(limit)
            .fetch(::mapUser)
    }

    fun listActiveUsers(limit: Int = 200): List<UserEntity> =
        dsl.select(
            U_ID, U_LOGIN, U_PASSWORD_HASH, U_FULL_NAME, U_EMAIL,
            U_DEPARTMENT_ID, U_ACTIVE, U_CREATED_AT, U_VERSION
        )
            .from(USERS)
            .where(U_ACTIVE.isTrue)
            .orderBy(U_FULL_NAME.asc(), U_ID.asc())
            .limit(limit)
            .fetch(::mapUser)

    fun existsUserByLogin(login: String): Boolean =
        dsl.fetchExists(
            dsl.selectOne()
                .from(USERS)
                .where(DSL.lower(U_LOGIN).eq(login.trim().lowercase()))
        )

    fun updateUser(
        id: Long,
        fullName: String,
        email: String?,
        departmentId: Long?,
        expectedVersion: Long
    ): UserEntity? {
        val record = dsl.update(USERS)
            .set(U_FULL_NAME, fullName)
            .set(U_EMAIL, email)
            .set(U_DEPARTMENT_ID, departmentId)
            .set(U_VERSION, U_VERSION.plus(1L))
            .where(U_ID.eq(id).and(U_VERSION.eq(expectedVersion)))
            .returning(
                U_ID, U_LOGIN, U_PASSWORD_HASH, U_FULL_NAME, U_EMAIL,
                U_DEPARTMENT_ID, U_ACTIVE, U_CREATED_AT, U_VERSION
            )
            .fetchOne()
        return record?.let(::mapUser)
    }

    fun setUserActive(id: Long, active: Boolean, expectedVersion: Long): UserEntity? {
        val record = dsl.update(USERS)
            .set(U_ACTIVE, active)
            .set(U_VERSION, U_VERSION.plus(1L))
            .where(U_ID.eq(id).and(U_VERSION.eq(expectedVersion)))
            .returning(
                U_ID, U_LOGIN, U_PASSWORD_HASH, U_FULL_NAME, U_EMAIL,
                U_DEPARTMENT_ID, U_ACTIVE, U_CREATED_AT, U_VERSION
            )
            .fetchOne()
        return record?.let(::mapUser)
    }

    fun listRoleIdsByUserIds(userIds: Collection<Long>): Map<Long, List<Long>> {
        if (userIds.isEmpty()) return emptyMap()
        return dsl.select(UR_USER_ID, UR_ROLE_ID)
            .from(USER_ROLES)
            .where(UR_USER_ID.`in`(userIds))
            .orderBy(UR_ROLE_ID.asc())
            .fetch()
            .groupBy({ it.get(UR_USER_ID) }, { it.get(UR_ROLE_ID) })
    }

    fun listPermissionsByUserIds(userIds: Collection<Long>): Map<Long, List<String>> {
        if (userIds.isEmpty()) return emptyMap()
        return dsl.select(UR_USER_ID, P_RESOURCE, P_ACTION)
            .from(USER_ROLES)
            .join(PERMISSIONS).on(P_ROLE_ID.eq(UR_ROLE_ID))
            .where(UR_USER_ID.`in`(userIds))
            .fetch()
            .groupBy(
                { it.get(UR_USER_ID) },
                { "${it.get(P_RESOURCE)}:${it.get(P_ACTION)}" }
            )
            .mapValues { (_, perms) -> perms.distinct().sorted() }
    }

    fun replaceUserRoles(userId: Long, roleIds: Collection<Long>) {
        dsl.deleteFrom(USER_ROLES)
            .where(UR_USER_ID.eq(userId))
            .execute()
        roleIds.distinct().forEach { roleId ->
            dsl.insertInto(USER_ROLES)
                .set(UR_USER_ID, userId)
                .set(UR_ROLE_ID, roleId)
                .onConflictDoNothing()
                .execute()
        }
    }

    fun findUserIdsByRoleId(roleId: Long): List<Long> =
        dsl.select(UR_USER_ID)
            .from(USER_ROLES)
            .where(UR_ROLE_ID.eq(roleId))
            .fetch(UR_USER_ID)

    fun countUsersWithRole(roleId: Long): Long =
        dsl.selectCount()
            .from(USER_ROLES)
            .where(UR_ROLE_ID.eq(roleId))
            .fetchOne(0, Long::class.javaObjectType) ?: 0L

    fun findExistingRoleIds(roleIds: Collection<Long>): Set<Long> {
        if (roleIds.isEmpty()) return emptySet()
        return dsl.select(R_ID)
            .from(ROLES)
            .where(R_ID.`in`(roleIds))
            .fetchSet(R_ID)
    }

    // ---- Departments ----

    fun listDepartments(afterId: Long? = null, limit: Int = 200): List<DepartmentEntity> {
        var condition: Condition = DSL.trueCondition()
        if (afterId != null) {
            condition = condition.and(D_ID.gt(afterId))
        }
        return dsl.select(D_ID, D_CODE, D_NAME, D_PARENT_ID, D_HEAD_ID, D_VERSION)
            .from(DEPARTMENTS)
            .where(condition)
            .orderBy(D_ID.asc())
            .limit(limit)
            .fetch(::mapDepartment)
    }

    fun findDepartmentById(id: Long): DepartmentEntity? =
        dsl.select(D_ID, D_CODE, D_NAME, D_PARENT_ID, D_HEAD_ID, D_VERSION)
            .from(DEPARTMENTS)
            .where(D_ID.eq(id))
            .fetchOne(::mapDepartment)

    fun existsDepartmentByCode(code: String): Boolean =
        dsl.fetchExists(
            dsl.selectOne()
                .from(DEPARTMENTS)
                .where(DSL.lower(D_CODE).eq(code.trim().lowercase()))
        )

    fun insertDepartment(code: String, name: String, parentId: Long?, headId: Long?): DepartmentEntity {
        val record = dsl.insertInto(DEPARTMENTS)
            .set(D_CODE, code)
            .set(D_NAME, name)
            .set(D_PARENT_ID, parentId)
            .set(D_HEAD_ID, headId)
            .set(D_VERSION, 0L)
            .returning(D_ID, D_CODE, D_NAME, D_PARENT_ID, D_HEAD_ID, D_VERSION)
            .fetchOne() ?: error("Failed to insert department")
        return mapDepartment(record)
    }

    fun updateDepartment(
        id: Long,
        name: String,
        parentId: Long?,
        headId: Long?,
        expectedVersion: Long?
    ): DepartmentEntity? {
        var condition: Condition = D_ID.eq(id)
        if (expectedVersion != null) {
            condition = condition.and(D_VERSION.eq(expectedVersion))
        }
        val record = dsl.update(DEPARTMENTS)
            .set(D_NAME, name)
            .set(D_PARENT_ID, parentId)
            .set(D_HEAD_ID, headId)
            .set(D_VERSION, D_VERSION.plus(1L))
            .where(condition)
            .returning(D_ID, D_CODE, D_NAME, D_PARENT_ID, D_HEAD_ID, D_VERSION)
            .fetchOne()
        return record?.let(::mapDepartment)
    }

    // ---- Roles ----

    fun listRoles(afterId: Long? = null, limit: Int = 200): List<RoleEntity> {
        var condition: Condition = DSL.trueCondition()
        if (afterId != null) {
            condition = condition.and(R_ID.gt(afterId))
        }
        return dsl.select(R_ID, R_CODE, R_NAME, R_DESCRIPTION, R_VERSION)
            .from(ROLES)
            .where(condition)
            .orderBy(R_ID.asc())
            .limit(limit)
            .fetch(::mapRole)
    }

    fun findRoleById(id: Long): RoleEntity? =
        dsl.select(R_ID, R_CODE, R_NAME, R_DESCRIPTION, R_VERSION)
            .from(ROLES)
            .where(R_ID.eq(id))
            .fetchOne(::mapRole)

    fun existsRoleByCode(code: String): Boolean =
        dsl.fetchExists(
            dsl.selectOne()
                .from(ROLES)
                .where(DSL.lower(R_CODE).eq(code.trim().lowercase()))
        )

    fun insertRole(code: String, name: String, description: String?): RoleEntity {
        val record = dsl.insertInto(ROLES)
            .set(R_CODE, code)
            .set(R_NAME, name)
            .set(R_DESCRIPTION, description)
            .set(R_VERSION, 0L)
            .returning(R_ID, R_CODE, R_NAME, R_DESCRIPTION, R_VERSION)
            .fetchOne() ?: error("Failed to insert role")
        return mapRole(record)
    }

    fun updateRole(
        id: Long,
        code: String,
        name: String,
        description: String?,
        expectedVersion: Long?
    ): RoleEntity? {
        var condition: Condition = R_ID.eq(id)
        if (expectedVersion != null) {
            condition = condition.and(R_VERSION.eq(expectedVersion))
        }
        val record = dsl.update(ROLES)
            .set(R_CODE, code)
            .set(R_NAME, name)
            .set(R_DESCRIPTION, description)
            .set(R_VERSION, R_VERSION.plus(1L))
            .where(condition)
            .returning(R_ID, R_CODE, R_NAME, R_DESCRIPTION, R_VERSION)
            .fetchOne()
        return record?.let(::mapRole)
    }

    fun deleteRole(id: Long): Int =
        dsl.deleteFrom(ROLES)
            .where(R_ID.eq(id))
            .execute()

    // ---- Permissions ----

    fun listPermissions(afterId: Long? = null, limit: Int = 200, roleId: Long? = null): List<PermissionEntity> {
        var condition: Condition = DSL.trueCondition()
        if (afterId != null) {
            condition = condition.and(P_ID.gt(afterId))
        }
        if (roleId != null) {
            condition = condition.and(P_ROLE_ID.eq(roleId))
        }
        return dsl.select(P_ID, P_ROLE_ID, P_RESOURCE, P_ACTION, P_SCOPE, P_CREATED_AT)
            .from(PERMISSIONS)
            .where(condition)
            .orderBy(P_ID.asc())
            .limit(limit)
            .fetch(::mapPermission)
    }

    fun listPermissionsByRoleIds(roleIds: Collection<Long>): Map<Long, List<PermissionEntity>> {
        if (roleIds.isEmpty()) return emptyMap()
        return dsl.select(P_ID, P_ROLE_ID, P_RESOURCE, P_ACTION, P_SCOPE, P_CREATED_AT)
            .from(PERMISSIONS)
            .where(P_ROLE_ID.`in`(roleIds))
            .orderBy(P_ID.asc())
            .fetch(::mapPermission)
            .groupBy { it.roleId }
    }

    fun findPermissionById(id: Long): PermissionEntity? =
        dsl.select(P_ID, P_ROLE_ID, P_RESOURCE, P_ACTION, P_SCOPE, P_CREATED_AT)
            .from(PERMISSIONS)
            .where(P_ID.eq(id))
            .fetchOne(::mapPermission)

    fun existsPermission(roleId: Long, resource: String, action: String, scope: String?): Boolean =
        dsl.fetchExists(
            dsl.selectOne()
                .from(PERMISSIONS)
                .where(P_ROLE_ID.eq(roleId))
                .and(P_RESOURCE.eq(resource))
                .and(P_ACTION.eq(action))
                .and(if (scope == null) P_SCOPE.isNull else P_SCOPE.eq(scope))
        )

    fun insertPermission(roleId: Long, resource: String, action: String, scope: String?): PermissionEntity {
        val record = dsl.insertInto(PERMISSIONS)
            .set(P_ROLE_ID, roleId)
            .set(P_RESOURCE, resource)
            .set(P_ACTION, action)
            .set(P_SCOPE, scope)
            .returning(P_ID, P_ROLE_ID, P_RESOURCE, P_ACTION, P_SCOPE, P_CREATED_AT)
            .fetchOne() ?: error("Failed to insert permission")
        return mapPermission(record)
    }

    fun deletePermission(id: Long): Int =
        dsl.deleteFrom(PERMISSIONS)
            .where(P_ID.eq(id))
            .execute()

    fun deletePermissionsByRoleId(roleId: Long): Int =
        dsl.deleteFrom(PERMISSIONS)
            .where(P_ROLE_ID.eq(roleId))
            .execute()

    // ---- Audit Log (read-only query on platform.audit_log) ----

    fun listAuditLogs(
        entityType: String?,
        action: String?,
        userId: Long?,
        beforeId: Long?,
        limit: Int
    ): List<AuditLogEntity> {
        var condition: Condition = DSL.trueCondition()
        if (!entityType.isNullOrBlank()) {
            condition = condition.and(AL_ENTITY_TYPE.eq(entityType.trim()))
        }
        if (!action.isNullOrBlank()) {
            condition = condition.and(AL_ACTION.eq(action.trim()))
        }
        if (userId != null) {
            condition = condition.and(AL_USER_ID.eq(userId))
        }
        if (beforeId != null) {
            condition = condition.and(AL_ID.lt(beforeId))
        }
        return dsl.select(
            AL_ID, AL_USER_ID, U_LOGIN, AL_ACTION, AL_ENTITY_TYPE,
            AL_ENTITY_ID, AL_PAYLOAD, AL_CREATED_AT
        )
            .from(AUDIT_LOG)
            .leftJoin(USERS).on(AL_USER_ID.eq(U_ID))
            .where(condition)
            .orderBy(AL_ID.desc())
            .limit(limit)
            .fetch { rec ->
                AuditLogEntity(
                    id = rec.get(AL_ID),
                    userId = rec.get(AL_USER_ID),
                    userLogin = rec.get(U_LOGIN),
                    action = rec.get(AL_ACTION),
                    entityType = rec.get(AL_ENTITY_TYPE),
                    entityId = rec.get(AL_ENTITY_ID),
                    payload = rec.get(AL_PAYLOAD)?.data(),
                    createdAt = rec.get(AL_CREATED_AT).toInstant()
                )
            }
    }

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

    private fun mapDepartment(record: Record): DepartmentEntity = DepartmentEntity(
        id = record.get(D_ID),
        code = record.get(D_CODE),
        name = record.get(D_NAME),
        parentId = record.get(D_PARENT_ID),
        headId = record.get(D_HEAD_ID),
        version = record.get(D_VERSION)
    )

    private fun mapRole(record: Record): RoleEntity = RoleEntity(
        id = record.get(R_ID),
        code = record.get(R_CODE),
        name = record.get(R_NAME),
        description = record.get(R_DESCRIPTION),
        version = record.get(R_VERSION)
    )

    private fun mapPermission(record: Record): PermissionEntity = PermissionEntity(
        id = record.get(P_ID),
        roleId = record.get(P_ROLE_ID),
        resource = record.get(P_RESOURCE),
        action = record.get(P_ACTION),
        scope = record.get(P_SCOPE),
        createdAt = record.get(P_CREATED_AT).toInstant()
    )

    companion object {
        private val USERS = DSL.table(DSL.name("iam", "users"))
        private val U_ID = DSL.field(DSL.name("iam", "users", "id"), Long::class.javaObjectType)
        private val U_LOGIN = DSL.field(DSL.name("iam", "users", "login"), String::class.java)
        private val U_PASSWORD_HASH = DSL.field(DSL.name("iam", "users", "password_hash"), String::class.java)
        private val U_FULL_NAME = DSL.field(DSL.name("iam", "users", "full_name"), String::class.java)
        private val U_EMAIL = DSL.field(DSL.name("iam", "users", "email"), String::class.java)
        private val U_DEPARTMENT_ID = DSL.field(DSL.name("iam", "users", "department_id"), Long::class.javaObjectType)
        private val U_ACTIVE = DSL.field(DSL.name("iam", "users", "active"), Boolean::class.javaObjectType)
        private val U_CREATED_AT = DSL.field(DSL.name("iam", "users", "created_at"), OffsetDateTime::class.java)
        private val U_VERSION = DSL.field(DSL.name("iam", "users", "version"), Long::class.javaObjectType)

        private val DEPARTMENTS = DSL.table(DSL.name("iam", "departments"))
        private val D_ID = DSL.field(DSL.name("iam", "departments", "id"), Long::class.javaObjectType)
        private val D_CODE = DSL.field(DSL.name("iam", "departments", "code"), String::class.java)
        private val D_NAME = DSL.field(DSL.name("iam", "departments", "name"), String::class.java)
        private val D_PARENT_ID = DSL.field(DSL.name("iam", "departments", "parent_id"), Long::class.javaObjectType)
        private val D_HEAD_ID = DSL.field(DSL.name("iam", "departments", "head_id"), Long::class.javaObjectType)
        private val D_VERSION = DSL.field(DSL.name("iam", "departments", "version"), Long::class.javaObjectType)

        private val ROLES = DSL.table(DSL.name("iam", "roles"))
        private val R_ID = DSL.field(DSL.name("iam", "roles", "id"), Long::class.javaObjectType)
        private val R_CODE = DSL.field(DSL.name("iam", "roles", "code"), String::class.java)
        private val R_NAME = DSL.field(DSL.name("iam", "roles", "name"), String::class.java)
        private val R_DESCRIPTION = DSL.field(DSL.name("iam", "roles", "description"), String::class.java)
        private val R_VERSION = DSL.field(DSL.name("iam", "roles", "version"), Long::class.javaObjectType)

        private val USER_ROLES = DSL.table(DSL.name("iam", "user_roles"))
        private val UR_USER_ID = DSL.field(DSL.name("iam", "user_roles", "user_id"), Long::class.javaObjectType)
        private val UR_ROLE_ID = DSL.field(DSL.name("iam", "user_roles", "role_id"), Long::class.javaObjectType)

        private val PERMISSIONS = DSL.table(DSL.name("iam", "permissions"))
        private val P_ID = DSL.field(DSL.name("iam", "permissions", "id"), Long::class.javaObjectType)
        private val P_ROLE_ID = DSL.field(DSL.name("iam", "permissions", "role_id"), Long::class.javaObjectType)
        private val P_RESOURCE = DSL.field(DSL.name("iam", "permissions", "resource"), String::class.java)
        private val P_ACTION = DSL.field(DSL.name("iam", "permissions", "action"), String::class.java)
        private val P_SCOPE = DSL.field(DSL.name("iam", "permissions", "scope"), String::class.java)
        private val P_CREATED_AT = DSL.field(DSL.name("iam", "permissions", "created_at"), OffsetDateTime::class.java)

        private val AUDIT_LOG = DSL.table(DSL.name("platform", "audit_log"))
        private val AL_ID = DSL.field(DSL.name("platform", "audit_log", "id"), Long::class.javaObjectType)
        private val AL_USER_ID = DSL.field(DSL.name("platform", "audit_log", "user_id"), Long::class.javaObjectType)
        private val AL_ACTION = DSL.field(DSL.name("platform", "audit_log", "action"), String::class.java)
        private val AL_ENTITY_TYPE = DSL.field(DSL.name("platform", "audit_log", "entity_type"), String::class.java)
        private val AL_ENTITY_ID = DSL.field(DSL.name("platform", "audit_log", "entity_id"), Long::class.javaObjectType)
        private val AL_PAYLOAD = DSL.field(DSL.name("platform", "audit_log", "payload"), JSONB::class.java)
        private val AL_CREATED_AT = DSL.field(DSL.name("platform", "audit_log", "created_at"), OffsetDateTime::class.java)
    }
}
