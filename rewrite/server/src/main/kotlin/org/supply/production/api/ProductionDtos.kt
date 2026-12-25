package org.supply.production.api

import jakarta.validation.constraints.NotBlank

/**
 * Публичные DTO вертикального среза production (BOM, производство, отгрузка,
 * материалы, инженерные изменения, несоответствия):
 * F049–F067, F190–F220 (docs/rewrite/09_API_SPECIFICATION.md).
 * Идентификаторы bigint, версии и точные количества сериализуются десятичными строками.
 */

enum class BomRevisionStatus {
    DRAFT, APPROVED, ACTIVE, REPLACED, CANCELLED
}

enum class ProductionOrderStatus {
    DRAFT, PLANNED, IN_PROGRESS, ON_HOLD, COMPLETED, CLOSED, CANCELLED
}

enum class ProductionStageStatus {
    PENDING, IN_PROGRESS, COMPLETED, SKIPPED
}

enum class ProductInstanceStatus {
    BUILT, ACCEPTED, SHIPPED
}

enum class InstanceTestResult {
    GOOD, NOT_GOOD
}

enum class InstanceRemarkSeverity {
    INFO, MINOR, MAJOR, CRITICAL, BLOCKER
}

enum class InstanceRemarkStatus {
    OPEN, RESOLVED
}

enum class ProductionMaterialStatus {
    PENDING, ALLOCATED, PARTIAL, FULFILLED, CANCELLED
}

enum class EngineeringChangeStatus {
    PENDING, APPROVED, REJECTED
}

enum class NonconformitySeverity {
    MINOR, MAJOR, CRITICAL
}

enum class NonconformityStatus {
    REGISTERED, UNDER_REVIEW, ACTION_PLANNED, IN_REWORK, VERIFIED, CLOSED, REJECTED
}

// ---------- BOM DTOs (F049–F067) ----------

data class ProductModelDto(
    val id: String,
    val code: String,
    val name: String,
    val description: String?,
    val nomenclatureId: String?,
    val active: Boolean,
    val createdBy: String,
    val createdAt: String,
    val updatedAt: String,
    val version: String
)

data class CreateProductModelRequest(
    @field:NotBlank(message = "Код модели обязателен")
    val code: String,
    @field:NotBlank(message = "Название модели обязательно")
    val name: String,
    val description: String? = null,
    val nomenclatureId: String? = null,
    val active: Boolean = true
)

data class UpdateProductModelRequest(
    val version: String,
    val name: String? = null,
    val description: String? = null,
    val nomenclatureId: String? = null,
    val active: Boolean? = null
)

data class BomRevisionDto(
    val id: String,
    val productModelId: String,
    val revisionNumber: String,
    val name: String,
    val description: String?,
    val status: BomRevisionStatus,
    val effectiveFrom: String?,
    val effectiveTo: String?,
    val approvedBy: String?,
    val approvedAt: String?,
    val createdBy: String,
    val createdAt: String,
    val updatedAt: String,
    val version: String
)

data class CreateBomRevisionRequest(
    @field:NotBlank(message = "Номер ревизии обязателен")
    val revisionNumber: String,
    @field:NotBlank(message = "Название ревизии обязательно")
    val name: String,
    val description: String? = null,
    val effectiveFrom: String? = null,
    val effectiveTo: String? = null
)

data class CopyBomRevisionRequest(
    @field:NotBlank(message = "Номер новой ревизии обязателен")
    val revisionNumber: String,
    val name: String? = null,
    val description: String? = null
)

data class BomRevisionTransitionRequest(
    val version: String,
    val reason: String? = null
)

data class BomLineDto(
    val id: String,
    val revisionId: String,
    val parentLineId: String?,
    val parentNomenclatureId: String?,
    val childNomenclatureId: String,
    val childNomenclatureCode: String? = null,
    val childNomenclatureName: String? = null,
    val substituteOfLineId: String?,
    val level: Int,
    val sortOrder: Int,
    val quantity: String,
    val unit: String,
    val consumptionRate: String?,
    val lossPct: String,
    val isOptional: Boolean,
    val notes: String?
)

data class CreateBomLineRequest(
    val parentLineId: String? = null,
    val parentNomenclatureId: String? = null,
    @field:NotBlank(message = "Номенклатура обязательна")
    val childNomenclatureId: String,
    val substituteOfLineId: String? = null,
    val sortOrder: Int = 0,
    @field:NotBlank(message = "Количество обязательно")
    val quantity: String,
    @field:NotBlank(message = "Единица измерения обязательна")
    val unit: String,
    val consumptionRate: String? = null,
    val lossPct: String = "0",
    val isOptional: Boolean = false,
    val notes: String? = null
)

data class UpdateBomLineRequest(
    val revisionVersion: String? = null,
    val parentLineId: String? = null,
    val parentNomenclatureId: String? = null,
    val substituteOfLineId: String? = null,
    val sortOrder: Int? = null,
    val quantity: String? = null,
    val unit: String? = null,
    val consumptionRate: String? = null,
    val lossPct: String? = null,
    val isOptional: Boolean? = null,
    val notes: String? = null
)

data class BomExplodeRequest(
    val quantity: String = "1"
)

data class BomExplodeLineDto(
    val lineId: String,
    val parentLineId: String?,
    val level: Int,
    val nomenclatureId: String,
    val nomenclatureCode: String?,
    val nomenclatureName: String?,
    val unit: String,
    val quantityPerParent: String,
    val parentQuantity: String,
    val requiredQuantity: String,
    val consumptionRate: String?,
    val lossPct: String
)

data class BomExplodeTotalDto(
    val nomenclatureId: String,
    val nomenclatureCode: String?,
    val nomenclatureName: String?,
    val unit: String,
    val requiredQuantity: String,
    val availableStock: String,
    val deficitQuantity: String
)

data class BomExplodeReportDto(
    val revisionId: String,
    val productModelId: String,
    val releaseQuantity: String,
    val lines: List<BomExplodeLineDto>,
    val totals: List<BomExplodeTotalDto>
)

data class BomDiffItemDto(
    val childNomenclatureId: String,
    val childNomenclatureName: String?,
    val changeType: String,
    val leftQuantity: String?,
    val rightQuantity: String?,
    val leftLossPct: String?,
    val rightLossPct: String?,
    val unit: String?
)

data class BomRevisionDiffDto(
    val revisionId: String,
    val otherRevisionId: String,
    val items: List<BomDiffItemDto>
)

data class BomWhereUsedItemDto(
    val lineId: String,
    val revisionId: String,
    val revisionNumber: String,
    val revisionStatus: String,
    val productModelId: String,
    val productModelCode: String,
    val productModelName: String,
    val quantity: String,
    val unit: String
)

// ---------- Production Orders & Stages (F200–F213) ----------

data class CreateProductionStageInput(
    @field:NotBlank(message = "Тип этапа обязателен")
    val stageType: String,
    @field:NotBlank(message = "Название этапа обязательно")
    val name: String,
    val sequence: Int,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val notes: String? = null,
    val assigneeIds: List<String> = emptyList()
)

data class CreateProductionOrderRequest(
    @field:NotBlank(message = "Проект обязателен")
    val projectId: String,
    @field:NotBlank(message = "Модель изделия обязательна")
    val productModelId: String,
    @field:NotBlank(message = "Ревизия BOM обязательна")
    val bomRevisionId: String,
    val plannedQuantity: Int,
    @field:NotBlank(message = "Ответственный обязателен")
    val responsibleId: String,
    val departmentId: String? = null,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val notes: String? = null,
    val stages: List<CreateProductionStageInput> = emptyList()
)

data class ProductionOrderActionRequest(
    val version: String,
    val notes: String? = null
)

data class CancelProductionOrderRequest(
    val version: String,
    @field:NotBlank(message = "Причина отмены обязательна")
    val reason: String
)

data class CompleteProductionOrderRequest(
    val version: String,
    val actualQuantity: Int,
    val serialNumbers: List<String>,
    val notes: String? = null
)

data class ProductionStageActionRequest(
    val orderVersion: String? = null,
    val notes: String? = null
)

data class ProductionStageAssigneeDto(
    val id: String,
    val userId: String,
    val userName: String?,
    val role: String
)

data class ProductionOrderStageDto(
    val id: String,
    val orderId: String,
    val stageType: String,
    val name: String,
    val sequence: Int,
    val status: ProductionStageStatus,
    val plannedStartAt: String?,
    val plannedEndAt: String?,
    val actualStartAt: String?,
    val actualEndAt: String?,
    val notes: String?,
    val assignees: List<ProductionStageAssigneeDto> = emptyList()
)

data class ProductionOrderDto(
    val id: String,
    val number: String,
    val projectId: String,
    val productModelId: String,
    val bomRevisionId: String,
    val plannedQuantity: Int,
    val actualQuantity: Int?,
    val status: ProductionOrderStatus,
    val responsibleId: String,
    val departmentId: String?,
    val plannedStartAt: String?,
    val plannedEndAt: String?,
    val actualStartAt: String?,
    val actualEndAt: String?,
    val cancelReason: String?,
    val notes: String?,
    val createdBy: String,
    val createdAt: String,
    val updatedAt: String,
    val version: String,
    val stages: List<ProductionOrderStageDto> = emptyList()
)

// ---------- Product Instances & Shipment (F210, F214–F220) ----------

data class ProductInstanceDto(
    val id: String,
    val orderId: String,
    val productModelId: String,
    val bomRevisionId: String,
    val serialNumber: String,
    val status: ProductInstanceStatus,
    val acceptedBy: String?,
    val acceptedAt: String?,
    val shippedBy: String?,
    val shippedAt: String?,
    val shippedNote: String?,
    val createdBy: String,
    val createdAt: String,
    val updatedAt: String,
    val version: String
)

data class InstanceComponentDto(
    val id: String,
    val instanceId: String,
    val nomenclatureId: String,
    val nomenclatureName: String?,
    val lotId: String?,
    val serialId: String?,
    val quantity: String,
    val unit: String,
    val installedBy: String,
    val installedAt: String
)

data class InstanceSoftwareDto(
    val id: String,
    val instanceId: String,
    val name: String,
    val version: String,
    val checksum: String?,
    val notes: String?,
    val installedBy: String,
    val installedAt: String
)

data class InstanceTestDto(
    val id: String,
    val instanceId: String,
    val testName: String,
    val result: InstanceTestResult,
    val notes: String?,
    val testedBy: String,
    val testedAt: String,
    val resolved: Boolean,
    val resolvedAt: String?
)

data class InstanceRemarkDto(
    val id: String,
    val instanceId: String,
    val title: String,
    val description: String?,
    val severity: InstanceRemarkSeverity,
    val blocking: Boolean,
    val status: InstanceRemarkStatus,
    val createdBy: String,
    val createdAt: String,
    val resolvedBy: String?,
    val resolvedAt: String?,
    val resolutionNote: String?
)

data class ProductInstanceDetailDto(
    val instance: ProductInstanceDto,
    val orderNumber: String?,
    val productModelCode: String?,
    val productModelName: String?,
    val components: List<InstanceComponentDto>,
    val software: List<InstanceSoftwareDto>,
    val tests: List<InstanceTestDto>,
    val remarks: List<InstanceRemarkDto>
)

data class RecordInstanceTestRequest(
    @field:NotBlank(message = "Название испытания обязательно")
    val testName: String,
    val result: InstanceTestResult,
    val notes: String? = null
)

data class RecordInstanceRemarkRequest(
    @field:NotBlank(message = "Заголовок замечания обязателен")
    val title: String,
    val description: String? = null,
    val severity: InstanceRemarkSeverity = InstanceRemarkSeverity.MINOR,
    val blocking: Boolean = false
)

data class ResolveInstanceRemarkRequest(
    val resolutionNote: String? = null
)

data class AddInstanceSoftwareRequest(
    @field:NotBlank(message = "Название ПО обязательно")
    val name: String,
    @field:NotBlank(message = "Версия ПО обязательна")
    val version: String,
    val checksum: String? = null,
    val notes: String? = null
)

data class ShipInstanceRequest(
    val version: String? = null,
    val note: String? = null
)

// ---------- Production Extras: Materials, ECO, Nonconformities (F190–F199) ----------

data class ProductionOrderMaterialDto(
    val id: String,
    val orderId: String,
    val nomenclatureId: String,
    val nomenclatureCode: String?,
    val nomenclatureName: String?,
    val bomLineId: String?,
    val unit: String,
    val requiredQuantity: String,
    val allocatedQuantity: String,
    val consumedQuantity: String,
    val reservationId: String?,
    val status: ProductionMaterialStatus,
    val substituteForMaterialId: String?,
    val version: String
)

data class AllocateProductionMaterialRequest(
    @field:NotBlank(message = "Склад обязателен")
    val warehouseId: String,
    @field:NotBlank(message = "Ячейка обязательна")
    val locationId: String,
    val lotId: String? = null,
    val serialId: String? = null,
    val quantity: String? = null,
    val reason: String = "Резервирование материала под производственный заказ"
)

data class ConsumeProductionMaterialRequest(
    @field:NotBlank(message = "Количество для расхода обязательно")
    val quantity: String,
    val instanceId: String? = null,
    val note: String? = null
)

data class EngineeringChangeImpactDto(
    val id: String,
    val orderId: String,
    val fromRevisionId: String,
    val toRevisionId: String,
    val reason: String,
    val impactSummary: String?,
    val status: EngineeringChangeStatus,
    val requestedBy: String,
    val requestedAt: String,
    val decidedBy: String?,
    val decidedAt: String?,
    val decisionNote: String?,
    val version: String
)

data class CreateEngineeringChangeRequest(
    @field:NotBlank(message = "Новая ревизия обязательна")
    val toRevisionId: String,
    @field:NotBlank(message = "Причина изменения обязательна")
    val reason: String,
    val impactSummary: String? = null
)

data class DecideEngineeringChangeRequest(
    val version: String,
    val decision: EngineeringChangeStatus,
    val decisionNote: String? = null
)

data class NonconformityHistoryDto(
    val id: String,
    val nonconformityId: String,
    val fromStatus: String?,
    val toStatus: String,
    val note: String?,
    val changedBy: String,
    val changedAt: String
)

data class NonconformityDto(
    val id: String,
    val number: String,
    val objectType: String,
    val objectId: String,
    val title: String,
    val description: String?,
    val severity: NonconformitySeverity,
    val status: NonconformityStatus,
    val createdBy: String,
    val createdAt: String,
    val updatedAt: String,
    val version: String,
    val history: List<NonconformityHistoryDto> = emptyList()
)

data class CreateNonconformityRequest(
    @field:NotBlank(message = "Тип объекта обязателен")
    val objectType: String,
    @field:NotBlank(message = "ID объекта обязателен")
    val objectId: String,
    @field:NotBlank(message = "Заголовок обязателен")
    val title: String,
    val description: String? = null,
    val severity: NonconformitySeverity = NonconformitySeverity.MINOR
)

data class TransitionNonconformityRequest(
    val version: String,
    val toStatus: NonconformityStatus,
    val note: String? = null
)
