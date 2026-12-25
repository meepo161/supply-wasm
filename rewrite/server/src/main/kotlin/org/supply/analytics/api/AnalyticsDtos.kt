package org.supply.analytics.api

import jakarta.validation.constraints.NotBlank

/**
 * Контракты DTO модуля analytics и глобального поиска:
 * F001, F002, F003, F165, F166, F167, F292 (docs/rewrite/09_API_SPECIFICATION.md).
 */
data class AnalyticsSummaryDto(
    val totalTasks: Int,
    val openTasks: Int,
    val overdueTasks: Int,
    val totalProjects: Int,
    val activeProjects: Int,
    val totalDemands: Int,
    val pendingDemands: Int,
    val totalPurchaseOrders: Int,
    val activeProductionOrders: Int,
    val lowStockCount: Int
)

enum class CalendarEventKind {
    TASK_DUE,
    PROJECT_DEADLINE,
    MILESTONE
}

data class CalendarEventDto(
    val kind: CalendarEventKind,
    val entityId: Long,
    val number: String,
    val title: String,
    val date: String,
    val status: String
)

data class CsvImportRequest(
    @field:NotBlank(message = "Содержимое CSV обязательно")
    val csvContent: String
)

data class CsvImportResultDto(
    val importedCount: Int,
    val skippedCount: Int,
    val errors: List<String>
)

data class ImportBatchDto(
    val id: Long,
    val domain: String,
    val actorId: Long,
    val importedCount: Int,
    val skippedCount: Int,
    val errorCount: Int,
    val createdAt: String
)

data class DepartmentQueueDto(
    val departmentId: Long,
    val departmentName: String,
    val openTasks: Int,
    val overdueTasks: Int,
    val inProgressOrders: Int
)

enum class SearchResultType {
    PROJECT,
    TASK,
    USER,
    DOCUMENT,
    NOMENCLATURE,
    MESSAGE,
    PURCHASE_ORDER,
    SUPPLIER,
    DEMAND,
    RECEIPT,
    PRODUCTION_ORDER
}

data class SearchResultItemDto(
    val type: SearchResultType,
    val id: Long,
    val number: String? = null,
    val title: String,
    val subtitle: String? = null,
    val status: String? = null,
    val parentId: Long? = null
)

data class SearchGroupDto(
    val type: SearchResultType,
    val items: List<SearchResultItemDto>,
    val hasMore: Boolean = false
)

data class SearchResponse(
    val query: String,
    val limit: Int,
    val groups: List<SearchGroupDto>
)

data class ProductionOrderPrintData(
    val id: Long,
    val number: String,
    val status: String,
    val plannedQuantity: Int,
    val actualQuantity: Int?,
    val materials: List<ProductionOrderPrintMaterial>
)

data class ProductionOrderPrintMaterial(
    val code: String,
    val name: String,
    val requiredQuantity: String,
    val consumedQuantity: String,
    val unit: String
)
