package org.supply.analytics.internal

import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.analytics.api.SearchResponse
import org.supply.platform.api.ApiResponse
import org.supply.platform.security.PermissionGuard

/**
 * Контроллер глобального поиска: F292 (docs/rewrite/09_API_SPECIFICATION.md).
 */
@RestController
@RequestMapping("/api/v1/search")
class SearchController(
    private val analyticsService: AnalyticsService,
    private val permissionGuard: PermissionGuard
) {

    @GetMapping
    fun search(
        @RequestParam(value = "q", defaultValue = "") query: String,
        @RequestParam(value = "limit", defaultValue = "10") limit: Int
    ): ApiResponse<SearchResponse> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = analyticsService.search(query, limit, principal))
    }
}
