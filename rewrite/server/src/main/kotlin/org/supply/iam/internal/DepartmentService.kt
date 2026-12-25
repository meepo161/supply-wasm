package org.supply.iam.internal

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.iam.api.CreateDepartmentRequest
import org.supply.iam.api.DepartmentDto
import org.supply.iam.api.UpdateDepartmentRequest
import org.supply.platform.api.PageResponse
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal

@Service
class DepartmentService(
    private val adminRepository: IamAdminRepository,
    private val iamRepository: IamRepository,
    private val auditPort: AuditPort
) {
    fun list(cursor: String? = null, limit: Int? = null): PageResponse<DepartmentDto> {
        val pageLimit = IamParsing.validateLimit(limit)
        val afterId = IamParsing.decodeCursor(cursor)
        val rows = adminRepository.listDepartments(afterId = afterId, limit = pageLimit + 1)
        val hasMore = rows.size > pageLimit
        val items = (if (hasMore) rows.take(pageLimit) else rows).map(::toDto)
        val nextCursor = if (hasMore) IamParsing.encodeCursor(rows[pageLimit - 1].id) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    fun get(id: Long): DepartmentDto {
        val dept = adminRepository.findDepartmentById(id)
            ?: throw NotFoundException("Подразделение не найдено", details = mapOf("id" to id.toString()))
        return toDto(dept)
    }

    @Transactional
    fun create(request: CreateDepartmentRequest, actor: SubjectPrincipal, traceId: String): DepartmentDto {
        val code = request.code.trim()
        val name = request.name.trim()
        if (code.isBlank()) throw ValidationException("Код подразделения обязателен", details = mapOf("field" to "code"))
        if (name.isBlank()) throw ValidationException("Название подразделения обязательно", details = mapOf("field" to "name"))
        if (adminRepository.existsDepartmentByCode(code)) {
            throw ConflictException(
                message = "Подразделение с кодом '$code' уже существует",
                code = "DEPARTMENT_CODE_EXISTS",
                details = mapOf("field" to "code")
            )
        }
        val parentId = IamParsing.parseOptionalId(request.parentId, "parentId")
        val headId = IamParsing.parseOptionalId(request.headId, "headId")
        if (parentId != null && adminRepository.findDepartmentById(parentId) == null) {
            throw NotFoundException("Родительское подразделение не найдено", details = mapOf("parentId" to parentId.toString()))
        }
        if (headId != null && iamRepository.findUserById(headId) == null) {
            throw NotFoundException("Руководитель не найден", details = mapOf("headId" to headId.toString()))
        }

        val created = adminRepository.insertDepartment(
            code = code,
            name = name,
            parentId = parentId,
            headId = headId
        )
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "CREATE",
                entityType = "DEPARTMENT",
                entityId = created.id,
                traceId = traceId,
                details = mapOf("code" to created.code, "name" to created.name)
            )
        )
        return toDto(created)
    }

    @Transactional
    fun update(id: Long, request: UpdateDepartmentRequest, actor: SubjectPrincipal, traceId: String): DepartmentDto {
        val name = request.name.trim()
        if (name.isBlank()) throw ValidationException("Название подразделения обязательно", details = mapOf("field" to "name"))

        val existing = adminRepository.findDepartmentById(id)
            ?: throw NotFoundException("Подразделение не найдено", details = mapOf("id" to id.toString()))

        val parentId = IamParsing.parseOptionalId(request.parentId, "parentId")
        val headId = IamParsing.parseOptionalId(request.headId, "headId")
        val expectedVersion = IamParsing.parseOptionalVersion(request.version)

        if (parentId != null) {
            if (parentId == id) {
                throw ValidationException(
                    message = "Подразделение не может быть родителем самого себя",
                    details = mapOf("field" to "parentId")
                )
            }
            if (adminRepository.findDepartmentById(parentId) == null) {
                throw NotFoundException("Родительское подразделение не найдено", details = mapOf("parentId" to parentId.toString()))
            }
            guardNoCycle(id, parentId)
        }
        if (headId != null && iamRepository.findUserById(headId) == null) {
            throw NotFoundException("Руководитель не найден", details = mapOf("headId" to headId.toString()))
        }

        val updated = adminRepository.updateDepartment(
            id = id,
            name = name,
            parentId = parentId,
            headId = headId,
            expectedVersion = expectedVersion
        ) ?: throw ConflictException(
            message = "Подразделение изменено параллельно, обновите карточку",
            code = "VERSION_CONFLICT",
            details = mapOf("version" to existing.version.toString())
        )

        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "UPDATE",
                entityType = "DEPARTMENT",
                entityId = updated.id,
                traceId = traceId,
                details = mapOf("code" to updated.code, "name" to updated.name)
            )
        )
        return toDto(updated)
    }

    private fun guardNoCycle(departmentId: Long, proposedParentId: Long) {
        val visited = mutableSetOf<Long>()
        var current: Long? = proposedParentId
        while (current != null) {
            if (current == departmentId) {
                throw ValidationException(
                    message = "Обнаружена циклическая ссылка в иерархии подразделений",
                    code = "DEPARTMENT_CYCLE",
                    details = mapOf("field" to "parentId")
                )
            }
            if (!visited.add(current)) break
            current = adminRepository.findDepartmentById(current)?.parentId
        }
    }

    private fun toDto(dept: DepartmentEntity): DepartmentDto = DepartmentDto(
        id = dept.id.toString(),
        code = dept.code,
        name = dept.name,
        parentId = dept.parentId?.toString(),
        headId = dept.headId?.toString(),
        version = dept.version.toString()
    )
}
