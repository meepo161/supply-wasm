package org.supply.catalog.api

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull

/**
 * Контракты вертикального среза catalog (F172–F182, NSI-001, D-63).
 * Идентификаторы bigint и точные количества передаются десятичными строками
 * без локального форматирования (docs/rewrite/09_API_SPECIFICATION.md).
 */

data class NomenclatureCategoryDto(
    val id: String,
    val parentId: String? = null,
    val code: String,
    val name: String,
    /** Полный путь от корня: «Электроника / Разъёмы». Формирует сервер. */
    val path: String,
    val archived: Boolean = false,
    val version: Long = 0
)

data class CreateNomenclatureCategoryRequest(
    @field:NotBlank(message = "Код категории обязателен")
    val code: String,
    @field:NotBlank(message = "Название категории обязательно")
    val name: String,
    val parentId: String? = null
)

data class UpdateNomenclatureCategoryRequest(
    @field:NotBlank(message = "Название категории обязательно")
    val name: String,
    val parentId: String? = null,
    val archived: Boolean = false,
    @field:NotNull(message = "Версия обязательна")
    val version: Long
)

data class NomenclatureBarcodeDto(
    val id: String,
    val nomenclatureId: String,
    val barcode: String,
    val packageType: String = "UNIT",
    val quantityInPackage: String = "1",
    val createdAt: String? = null
)

data class NomenclatureDto(
    val id: String,
    val code: String,
    val name: String,
    val description: String? = null,
    val type: String,
    val unit: String,
    val lotTracked: Boolean = false,
    val serialTracked: Boolean = false,
    val archived: Boolean = false,
    val minStock: String = "0",
    val safetyStock: String = "0",
    val leadTimeDays: Int = 0,
    val minOrderQty: String = "1",
    val orderMultiple: String = "1",
    val categoryId: String? = null,
    val article: String? = null,
    val manufacturer: String? = null,
    val manufacturerModel: String? = null,
    val weightKg: String? = null,
    val lengthMm: String? = null,
    val widthMm: String? = null,
    val heightMm: String? = null,
    val storageConditions: String? = null,
    val productModelId: String? = null,
    val barcodes: List<NomenclatureBarcodeDto> = emptyList(),
    val createdAt: String? = null,
    val createdBy: String? = null,
    val version: Long = 0
)

data class NomenclatureAttributeDto(
    val id: String,
    val name: String,
    val value: String,
    val unit: String? = null,
    val sortOrder: Int = 0
)

data class NomenclatureAttributeInput(
    val name: String,
    val value: String,
    val unit: String? = null
)

data class NomenclatureUnitConversionDto(
    val id: String,
    val nomenclatureId: String,
    val fromUnit: String,
    val toUnit: String,
    val factor: String
)

data class NomenclatureAnalogDto(
    val id: String,
    val nomenclatureId: String,
    val analogNomenclatureId: String,
    val analogCode: String,
    val analogName: String,
    val conversionFactor: String,
    val applicabilityCondition: String? = null,
    val priority: Int = 1,
    val active: Boolean = true,
    val requiresApproval: Boolean = false
)

/**
 * Изменение карточки (F173). Код, тип, единица и признаки партионного/серийного учёта
 * не меняются. Характеристики и допустимые склады передаются целиком и заменяют прежние.
 */
data class UpdateNomenclatureRequest(
    @field:NotNull(message = "Версия обязательна")
    val version: Long,
    @field:NotBlank(message = "Наименование обязательно")
    val name: String,
    val description: String? = null,
    val categoryId: String? = null,
    val article: String? = null,
    val manufacturer: String? = null,
    val manufacturerModel: String? = null,
    val weightKg: String? = null,
    val lengthMm: String? = null,
    val widthMm: String? = null,
    val heightMm: String? = null,
    val storageConditions: String? = null,
    val productModelId: String? = null,
    val minStock: String = "0",
    val safetyStock: String = "0",
    val leadTimeDays: Int = 0,
    val minOrderQty: String = "1",
    val orderMultiple: String = "1",
    @field:Valid
    val attributes: List<NomenclatureAttributeInput> = emptyList(),
    val allowedWarehouseIds: List<String> = emptyList()
)

data class WarehouseRefDto(
    val id: String,
    val code: String,
    val name: String
)

data class WarehouseStockSummaryDto(
    val warehouseId: String,
    val warehouseCode: String,
    val warehouseName: String,
    val physicalQty: String,
    val availableQty: String,
    val reservedQty: String,
    val quarantineQty: String,
    val defectQty: String,
    val inTransitQty: String
)

data class NomenclatureStockSummaryDto(
    val physicalQty: String = "0",
    val availableQty: String = "0",
    val reservedQty: String = "0",
    val expectedQty: String = "0",
    val quarantineQty: String = "0",
    val defectQty: String = "0",
    val inTransitQty: String = "0",
    val temporaryQty: String = "0",
    val belowMinStock: Boolean = false,
    val belowSafetyStock: Boolean = false,
    val byWarehouse: List<WarehouseStockSummaryDto> = emptyList()
)

data class StockBalanceDto(
    val id: String,
    val warehouseId: String,
    val locationId: String,
    val locationCode: String,
    val locationPurpose: String,
    val nomenclatureId: String,
    val lotId: String? = null,
    val lotNumber: String? = null,
    val serialId: String? = null,
    val serialNumber: String? = null,
    val physicalQty: String,
    val reservedQty: String,
    val availableQty: String,
    val version: Long = 0
)

data class LotDto(
    val id: String,
    val nomenclatureId: String,
    val lotNumber: String,
    val manufactureDate: String? = null,
    val expiryDate: String? = null,
    val createdAt: String? = null
)

data class SerialItemDto(
    val id: String,
    val nomenclatureId: String,
    val lotId: String? = null,
    val serialNumber: String,
    val createdAt: String? = null,
    val calibrationDate: String? = null,
    val calibrationExpiryDate: String? = null
)

data class NomenclatureExpectedSupplyDto(
    val orderId: String,
    val orderNumber: String,
    val orderStatus: String,
    val supplierName: String? = null,
    val lineNo: Int,
    val orderedQty: String,
    val acceptedQty: String,
    val remainingQty: String,
    val expectedAt: String? = null
)

data class NomenclatureProductRevisionDto(
    val id: String,
    val revisionNumber: String,
    val status: String,
    val approvedAt: String? = null
)

data class NomenclatureProductModelDto(
    val id: String,
    val code: String,
    val name: String,
    val status: String,
    val designerName: String? = null,
    val technologistName: String? = null,
    val revisions: List<NomenclatureProductRevisionDto> = emptyList()
)

data class NomenclatureCardCountsDto(
    val activeReservations: Int = 0,
    val movements: Int = 0,
    val usage: Int = 0,
    val documents: Int = 0,
    val attachments: Int = 0,
    val history: Int = 0
)

data class NomenclatureDemandSuggestionDto(
    val targetQty: String,
    val deficitQty: String,
    val suggestedQty: String,
    val requiredDate: String? = null,
    val openDemands: List<String> = emptyList()
)

data class NomenclatureCardDto(
    val item: NomenclatureDto,
    val category: NomenclatureCategoryDto? = null,
    val attributes: List<NomenclatureAttributeDto> = emptyList(),
    val unitConversions: List<NomenclatureUnitConversionDto> = emptyList(),
    val analogs: List<NomenclatureAnalogDto> = emptyList(),
    val analogOf: List<NomenclatureAnalogDto> = emptyList(),
    val allowedWarehouses: List<WarehouseRefDto> = emptyList(),
    val productModel: NomenclatureProductModelDto? = null,
    val stock: NomenclatureStockSummaryDto = NomenclatureStockSummaryDto(),
    val stockRows: List<StockBalanceDto> = emptyList(),
    val lots: List<LotDto> = emptyList(),
    val serials: List<SerialItemDto> = emptyList(),
    val expectedSupplies: List<NomenclatureExpectedSupplyDto> = emptyList(),
    val demandSuggestion: NomenclatureDemandSuggestionDto? = null,
    val counts: NomenclatureCardCountsDto = NomenclatureCardCountsDto(),
    val createdByName: String? = null,
    val openDemands: List<String> = emptyList()
)

data class NomenclatureStockPointDto(
    val date: String,
    val physicalQty: String
)

data class StockMovementDto(
    val id: String,
    val type: String,
    val nomenclatureId: String,
    val lotNumber: String? = null,
    val serialNumber: String? = null,
    val fromLocationCode: String? = null,
    val toLocationCode: String? = null,
    val quantity: String,
    val documentType: String,
    val documentId: String,
    val documentNumber: String? = null,
    val note: String? = null,
    val createdBy: String,
    val createdByName: String,
    val createdAt: String? = null
)

data class NomenclatureMovementsPageDto(
    val items: List<StockMovementDto> = emptyList(),
    val nextBefore: String? = null,
    val nextCursor: String? = null
)

data class NomenclatureReservationRowDto(
    val id: String,
    val number: String,
    val reasonType: String,
    val reasonLabel: String,
    val reasonNote: String? = null,
    val projectId: String? = null,
    val taskId: String? = null,
    val warehouseName: String,
    val locationCode: String? = null,
    val lotNumber: String? = null,
    val serialNumber: String? = null,
    val quantity: String,
    val issuedQuantity: String,
    val status: String,
    val ownerName: String,
    val expiresAt: String? = null,
    val createdAt: String? = null
)

data class BomWhereUsedItemDto(
    val productModelId: String,
    val modelCode: String,
    val modelName: String,
    val revisionId: String,
    val revisionNumber: String,
    val revisionStatus: String,
    val lineId: String,
    val quantity: String,
    val unit: String,
    val level: Int,
    val position: String? = null
)

data class NomenclatureUsageDemandDto(
    val demandId: String,
    val number: String,
    val status: String,
    val sourceType: String,
    val projectName: String? = null,
    val quantity: String,
    val coveredQuantity: String,
    val unit: String
)

data class NomenclatureUsagePurchaseOrderDto(
    val orderId: String,
    val number: String,
    val status: String,
    val supplierName: String? = null,
    val quantity: String,
    val deliveredQuantity: String,
    val unit: String
)

data class NomenclatureUsageProductionOrderDto(
    val orderId: String,
    val number: String,
    val status: String,
    val plannedQty: String,
    val consumedQty: String,
    val unit: String
)

data class NomenclatureUsageDto(
    val bomLines: List<BomWhereUsedItemDto> = emptyList(),
    val parentBomLines: List<BomWhereUsedItemDto> = emptyList(),
    val demands: List<NomenclatureUsageDemandDto> = emptyList(),
    val purchaseOrders: List<NomenclatureUsagePurchaseOrderDto> = emptyList(),
    val productionOrders: List<NomenclatureUsageProductionOrderDto> = emptyList(),
    val archiveBlockers: List<String> = emptyList()
)

data class NomenclatureHistoryEntryDto(
    val id: String,
    val action: String,
    val title: String,
    val details: String? = null,
    val userName: String? = null,
    val createdAt: String
)

data class CatalogDocumentDto(
    val id: String,
    val number: String? = null,
    val title: String,
    val type: String,
    val status: String,
    val confidentiality: String,
    val ownerId: String,
    val ownerName: String? = null,
    val createdAt: String? = null
)
