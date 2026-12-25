package org.supply.iam.internal

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.iam.api.AuditLogEntryDto
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.security.PermissionGuard

@RestController
@RequestMapping("/api/v1/audit")
class AuditController(
    private val auditQueryService: AuditQueryService,
    private val permissionGuard: PermissionGuard
) {
    @GetMapping
    fun list(
        @RequestParam(required = false) entityType: String?,
        @RequestParam(required = false) action: String?,
        @RequestParam(required = false) userId: String?,
        @RequestParam(required = false) cursor: String?,
        @RequestParam(required = false) limit: Int?
    ): ApiResponse<PageResponse<AuditLogEntryDto>> {
        permissionGuard.requirePermission("audit", "read")
        return ApiResponse(
            data = auditQueryService.list(
                entityType = entityType,
                action = action,
                userId = userId,
                cursor = cursor,
                limit = limit
            )
        )
    }
}
