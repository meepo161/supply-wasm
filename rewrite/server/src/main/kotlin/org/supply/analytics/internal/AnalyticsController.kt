package org.supply.analytics.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.analytics.api.AnalyticsSummaryDto
import org.supply.analytics.api.CalendarEventDto
import org.supply.analytics.api.CsvImportRequest
import org.supply.analytics.api.CsvImportResultDto
import org.supply.analytics.api.DepartmentQueueDto
import org.supply.analytics.api.ImportBatchDto
import org.supply.platform.api.ApiResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

/**
 * Контроллер аналитики, отчётов, экспорта, импорта и печатных форм:
 * F001, F002, F003, F165, F166, F167 (docs/rewrite/09_API_SPECIFICATION.md).
 */
@RestController
@RequestMapping("/api/v1/analytics")
class AnalyticsController(
    private val analyticsService: AnalyticsService,
    private val permissionGuard: PermissionGuard
) {

    // --- F001: GET /api/v1/analytics/summary ---
    @GetMapping("/summary")
    fun summary(): ApiResponse<AnalyticsSummaryDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = analyticsService.summary(principal))
    }

    // --- F002: GET /api/v1/analytics/calendar ---
    @GetMapping("/calendar")
    fun calendar(): ApiResponse<List<CalendarEventDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = analyticsService.calendar(principal))
    }

    // --- F003: GET /api/v1/analytics/export/{domain}.csv ---
    @GetMapping("/export/{domain}.csv")
    fun exportCsv(
        @PathVariable domain: String,
        httpRequest: HttpServletRequest
    ): ResponseEntity<String> {
        val principal = permissionGuard.currentSubject()
        val safeDomain = domain.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "")
        val csv = analyticsService.exportCsv(
            domain = domain,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"$safeDomain.csv\"")
            .header("X-Content-Type-Options", "nosniff")
            .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
            .body(csv)
    }

    // --- F165: GET /api/v1/analytics/print/production-order/{id} ---
    @GetMapping("/print/production-order/{id}")
    fun printProductionOrder(
        @PathVariable id: Long,
        httpRequest: HttpServletRequest
    ): ResponseEntity<String> {
        val principal = permissionGuard.currentSubject()
        val html = analyticsService.renderProductionOrderPrintHtml(
            orderId = id,
            principal = principal,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.ok()
            .header("X-Content-Type-Options", "nosniff")
            .contentType(MediaType.parseMediaType("text/html; charset=UTF-8"))
            .body(html)
    }

    // --- F166: POST /api/v1/analytics/import/nomenclature ---
    @PostMapping("/import/nomenclature")
    fun importNomenclature(
        @Valid @RequestBody request: CsvImportRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ApiResponse<CsvImportResultDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = analyticsService.importNomenclatureCsv(
                request = request,
                principal = principal,
                clientKey = idempotencyKey,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    // Вспомогательное чтение журнала запусков импорта для экрана «Аналитика»
    @GetMapping("/import/batches")
    fun listImportBatches(
        @RequestParam(required = false) domain: String?,
        @RequestParam(defaultValue = "50") limit: Int
    ): ApiResponse<List<ImportBatchDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = analyticsService.listImportBatches(domain, principal, limit))
    }

    // --- F167: GET /api/v1/analytics/executive-queues ---
    @GetMapping("/executive-queues")
    fun executiveQueues(): ApiResponse<List<DepartmentQueueDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = analyticsService.getExecutiveQueues(principal))
    }
}
