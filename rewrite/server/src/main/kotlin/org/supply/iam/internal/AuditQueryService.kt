package org.supply.iam.internal

import org.springframework.stereotype.Service
import org.supply.iam.api.AuditLogEntryDto
import org.supply.platform.api.PageResponse
import java.time.format.DateTimeFormatter

@Service
class AuditQueryService(
    private val adminRepository: IamAdminRepository
) {
    fun list(
        entityType: String? = null,
        action: String? = null,
        userId: String? = null,
        cursor: String? = null,
        limit: Int? = null
    ): PageResponse<AuditLogEntryDto> {
        val pageLimit = IamParsing.validateLimit(limit)
        val beforeId = IamParsing.decodeCursor(cursor)
        val parsedUserId = IamParsing.parseOptionalId(userId, "userId")

        val rows = adminRepository.listAuditLogs(
            entityType = entityType,
            action = action,
            userId = parsedUserId,
            beforeId = beforeId,
            limit = pageLimit + 1
        )
        val hasMore = rows.size > pageLimit
        val page = if (hasMore) rows.take(pageLimit) else rows
        val items = page.map { entry ->
            AuditLogEntryDto(
                id = entry.id.toString(),
                userId = entry.userId?.toString(),
                userLogin = entry.userLogin,
                action = entry.action,
                entityType = entry.entityType,
                entityId = entry.entityId.toString(),
                payload = entry.payload,
                createdAt = DateTimeFormatter.ISO_INSTANT.format(entry.createdAt)
            )
        }
        val nextCursor = if (hasMore) IamParsing.encodeCursor(rows[pageLimit - 1].id) else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }
}
