package org.supply.wms.api

import com.fasterxml.jackson.annotation.JsonInclude

// ============================================================================
// Common command / reference DTOs
// ============================================================================

@JsonInclude(JsonInclude.Include.NON_NULL)
data class WmsCommandResult(
    val id: String,
    val status: String,
    val version: Long,
    val number: String? = null,
    val message: String? = null
)

// ============================================================================
// Warehouses & Storage Locations (F168, F381–F384, F405)
// ============================================================================

data class WarehouseDto(
    val id: String,
    val code: String,
    val name: String,
    val address: String?,
    val active: Boolean,
    val createdAt: String,
    val createdBy: String,
    val version: Long
)

data class CreateWarehouseRequest(
    val code: String,
    val name: String,
    val address: String? = null
)

data class StorageLocationDto(
    val id: String,
    val warehouseId: String,
    val parentId: String?,
    val code: String,
    val name: String,
    val kind: String,
    val purpose: String,
    val capacity: String?,
    val maxCapacity: String?,
    val allowedType: String?,
    val active: Boolean,
    val createdAt: String,
    val createdBy: String,
    val version: Long
)

data class CreateStorageLocationRequest(
    val warehouseId: String,
    val parentId: String? = null,
    val code: String,
    val name: String,
    val kind: String,
    val purpose: String = "STORAGE",
    val capacity: String? = null,
    val maxCapacity: String? = null,
    val allowedType: String? = null
)

data class SuggestLocationDto(
    val locationId: String?,
    val code: String?,
    val name: String?,
    val reason: String
)

// ============================================================================
// Lots & Serials (F402–F404)
// ============================================================================

data class LotDto(
    val id: String,
    val nomenclatureId: String,
    val lotNumber: String,
    val manufactureDate: String?,
    val expiryDate: String?,
    val createdAt: String,
    val createdBy: String
)

data class SerialItemDto(
    val id: String,
    val nomenclatureId: String,
    val lotId: String?,
    val serialNumber: String,
    val currentLocationId: String?,
    val calibrationDate: String?,
    val calibrationExpiryDate: String?,
    val createdAt: String,
    val createdBy: String
)

data class UpdateSerialCalibrationRequest(
    val calibrationDate: String? = null,
    val calibrationExpiryDate: String? = null
)

// ============================================================================
// Stock, Movements & Low Stock (F399–F401)
// ============================================================================

data class StockBalanceDto(
    val positionId: String,
    val warehouseId: String,
    val warehouseCode: String,
    val locationId: String,
    val locationCode: String,
    val locationPurpose: String,
    val nomenclatureId: String,
    val nomenclatureCode: String,
    val nomenclatureName: String,
    val unit: String,
    val lotId: String?,
    val lotNumber: String?,
    val expiryDate: String?,
    val serialId: String?,
    val serialNumber: String?,
    val physicalQty: String,
    val reservedQty: String,
    val availableQty: String,
    val version: Long,
    val updatedAt: String
)

data class StockMovementDto(
    val postingId: String,
    val movementType: String,
    val documentType: String,
    val documentId: String,
    val positionId: String,
    val warehouseId: String,
    val locationId: String,
    val locationCode: String,
    val nomenclatureId: String,
    val nomenclatureCode: String,
    val nomenclatureName: String,
    val lotId: String?,
    val serialId: String?,
    val delta: String,
    val note: String?,
    val createdBy: String,
    val createdAt: String
)

data class LowStockItemDto(
    val nomenclatureId: String,
    val code: String,
    val name: String,
    val unit: String,
    val physicalQty: String,
    val reservedQty: String,
    val availableQty: String,
    val minStock: String,
    val safetyStock: String,
    val deficitQty: String
)

// ============================================================================
// Receipts & QC (F275–F286)
// ============================================================================

data class ReceiptLineDto(
    val id: String,
    val lineNo: Int,
    val nomenclatureId: String,
    val nomenclatureCode: String?,
    val nomenclatureName: String?,
    val expectedQuantity: String,
    val receivedQuantity: String,
    val lotId: String?,
    val lotNumber: String?,
    val locationId: String?,
    val locationCode: String?,
    val discrepancyQuantity: String?,
    val discrepancyKind: String?,
    val discrepancyReason: String?,
    val serialIds: List<String>,
    val note: String?
)

data class ReceiptLinkDto(
    val id: String,
    val purchaseOrderId: String?,
    val purchaseDeliveryId: String?,
    val sourceDocumentNo: String?,
    val reason: String,
    val linkedBy: String,
    val linkedAt: String
)

data class ReceiptDto(
    val id: String,
    val number: String,
    val sourceType: String,
    val sourceRef: String?,
    val sourceDocumentNo: String?,
    val sourceDocumentDate: String?,
    val warehouseId: String,
    val status: String,
    val expectedAt: String?,
    val note: String?,
    val postedAt: String?,
    val postedBy: String?,
    val createdAt: String,
    val createdBy: String,
    val version: Long,
    val purchaseOrderId: String?,
    val purchaseDeliveryId: String?,
    val lines: List<ReceiptLineDto> = emptyList(),
    val links: List<ReceiptLinkDto> = emptyList()
)

data class CreateReceiptLineRequest(
    val nomenclatureId: String,
    val expectedQuantity: String,
    val receivedQuantity: String? = null,
    val locationId: String? = null,
    val lotNumber: String? = null,
    val manufactureDate: String? = null,
    val expiryDate: String? = null,
    val serialNumbers: List<String> = emptyList(),
    val note: String? = null
)

data class CreateReceiptRequest(
    val warehouseId: String,
    val sourceType: String = "OTHER",
    val sourceRef: String? = null,
    val sourceDocumentNo: String? = null,
    val sourceDocumentDate: String? = null,
    val expectedAt: String? = null,
    val note: String? = null,
    val purchaseOrderId: String? = null,
    val purchaseDeliveryId: String? = null,
    val lines: List<CreateReceiptLineRequest> = emptyList()
)

data class AcceptReceiptLineRequest(
    val lineId: String,
    val receivedQuantity: String,
    val locationId: String? = null,
    val lotNumber: String? = null,
    val manufactureDate: String? = null,
    val expiryDate: String? = null,
    val serialNumbers: List<String> = emptyList(),
    val discrepancyReason: String? = null,
    val note: String? = null
)

data class AcceptReceiptLinesRequest(
    val version: Long,
    val lines: List<AcceptReceiptLineRequest>
)

data class PostReceiptRequest(
    val version: Long,
    val note: String? = null
)

data class LinkReceiptRequest(
    val purchaseOrderId: String? = null,
    val purchaseDeliveryId: String? = null,
    val sourceDocumentNo: String? = null,
    val reason: String
)

data class ReceiptQcLineDto(
    val id: String,
    val receiptLineId: String,
    val nomenclatureId: String,
    val nomenclatureName: String?,
    val receivedQuantity: String,
    val acceptedQty: String,
    val quarantineQty: String,
    val defectQty: String,
    val defectReason: String?
)

data class ReceiptQcDto(
    val id: String?,
    val receiptId: String,
    val status: String,
    val inspectorId: String?,
    val inspectedAt: String?,
    val comment: String?,
    val version: Long,
    val lines: List<ReceiptQcLineDto>
)

data class InspectReceiptQcLineRequest(
    val receiptLineId: String,
    val acceptedQty: String,
    val quarantineQty: String = "0",
    val defectQty: String = "0",
    val defectReason: String? = null
)

data class InspectReceiptQcRequest(
    val version: Long? = null,
    val comment: String? = null,
    val lines: List<InspectReceiptQcLineRequest>
)

data class ExpectedReceiptLineDto(
    val receiptId: String,
    val receiptNumber: String,
    val purchaseOrderId: String?,
    val warehouseId: String,
    val nomenclatureId: String,
    val expectedQuantity: String,
    val receivedQuantity: String,
    val remainingQuantity: String,
    val status: String
)

data class QuickReceiveOrderRequest(
    val warehouseId: String,
    val locationId: String,
    val purchaseOrderId: String? = null,
    val sourceDocumentNo: String? = null,
    val note: String? = null,
    val lines: List<CreateReceiptLineRequest>
)

// ============================================================================
// Reservations (F406–F409)
// ============================================================================

data class ReservationAllocationDto(
    val positionId: String,
    val locationId: String,
    val locationCode: String,
    val lotId: String?,
    val serialId: String?,
    val remaining: String
)

data class ReservationHistoryDto(
    val id: String,
    val action: String,
    val fromStatus: String?,
    val toStatus: String?,
    val quantityBefore: String?,
    val quantityAfter: String?,
    val reason: String?,
    val changedBy: String,
    val createdAt: String
)

data class ReservationDto(
    val id: String,
    val number: String,
    val reasonType: String,
    val projectId: String?,
    val taskId: String?,
    val reasonNote: String?,
    val nomenclatureId: String,
    val nomenclatureCode: String?,
    val nomenclatureName: String?,
    val warehouseId: String,
    val locationId: String?,
    val lotId: String?,
    val serialId: String?,
    val quantity: String,
    val issuedQuantity: String,
    val remainingQuantity: String,
    val status: String,
    val ownerId: String,
    val expiresAt: String?,
    val createdAt: String,
    val createdBy: String,
    val version: Long,
    val allocations: List<ReservationAllocationDto> = emptyList(),
    val history: List<ReservationHistoryDto> = emptyList()
)

data class CreateReservationRequest(
    val reasonType: String = "OTHER",
    val projectId: String? = null,
    val taskId: String? = null,
    val reasonNote: String? = null,
    val nomenclatureId: String,
    val warehouseId: String,
    val locationId: String? = null,
    val lotId: String? = null,
    val serialId: String? = null,
    val quantity: String,
    val ownerId: String? = null,
    val expiresAt: String? = null
)

data class ReleaseReservationRequest(
    val version: Long,
    val reason: String? = null
)

// ============================================================================
// Transfers (F410–F416)
// ============================================================================

data class TransferEventDto(
    val id: String,
    val action: String,
    val fromStatus: String?,
    val toStatus: String?,
    val quantity: String?,
    val discrepancyQuantity: String?,
    val note: String?,
    val changedBy: String,
    val createdAt: String
)

data class TransferDto(
    val id: String,
    val number: String,
    val transferKind: String,
    val fromWarehouseId: String,
    val fromLocationId: String,
    val toWarehouseId: String,
    val toLocationId: String,
    val transitLocationId: String?,
    val nomenclatureId: String,
    val nomenclatureCode: String?,
    val nomenclatureName: String?,
    val lotId: String?,
    val serialId: String?,
    val quantity: String,
    val receivedQuantity: String?,
    val discrepancyQuantity: String?,
    val discrepancyReason: String?,
    val status: String,
    val note: String?,
    val shippedAt: String?,
    val shippedBy: String?,
    val receivedAt: String?,
    val receivedBy: String?,
    val cancelledAt: String?,
    val cancelledBy: String?,
    val cancelReason: String?,
    val createdAt: String,
    val createdBy: String,
    val version: Long,
    val events: List<TransferEventDto> = emptyList()
)

data class CreateTransferRequest(
    val transferKind: String,
    val fromWarehouseId: String,
    val fromLocationId: String,
    val toWarehouseId: String,
    val toLocationId: String,
    val nomenclatureId: String,
    val lotId: String? = null,
    val serialId: String? = null,
    val quantity: String,
    val note: String? = null
)

data class ShipTransferRequest(
    val version: Long,
    val transitLocationId: String,
    val note: String? = null
)

data class MarkTransferInTransitRequest(
    val version: Long,
    val note: String? = null
)

data class ReceiveTransferRequest(
    val version: Long,
    val receivedQuantity: String? = null,
    val discrepancyReason: String? = null,
    val note: String? = null
)

data class CancelTransferRequest(
    val version: Long,
    val reason: String? = null
)

// ============================================================================
// Issues & Returns (F368–F380)
// ============================================================================

data class IssuePickDto(
    val id: String,
    val issueLineId: String,
    val locationId: String,
    val lotId: String?,
    val serialId: String?,
    val quantity: String,
    val pickedBy: String,
    val createdAt: String
)

data class IssueLineDto(
    val id: String,
    val lineNo: Int,
    val nomenclatureId: String,
    val nomenclatureCode: String?,
    val nomenclatureName: String?,
    val requestedQuantity: String,
    val reservationId: String?,
    val issuedQuantity: String,
    val note: String?,
    val picks: List<IssuePickDto> = emptyList()
)

data class IssueOrderDto(
    val id: String,
    val number: String,
    val warehouseId: String,
    val reasonType: String,
    val projectId: String?,
    val taskId: String?,
    val reasonNote: String?,
    val recipientId: String,
    val status: String,
    val note: String?,
    val issuedAt: String?,
    val issuedBy: String?,
    val confirmedAt: String?,
    val confirmedBy: String?,
    val refusalReason: String?,
    val createdAt: String,
    val createdBy: String,
    val version: Long,
    val lines: List<IssueLineDto> = emptyList()
)

data class CreateIssueLineRequest(
    val nomenclatureId: String,
    val requestedQuantity: String,
    val reservationId: String? = null,
    val note: String? = null
)

data class CreateIssueOrderRequest(
    val warehouseId: String,
    val reasonType: String = "OTHER",
    val projectId: String? = null,
    val taskId: String? = null,
    val reasonNote: String? = null,
    val recipientId: String,
    val note: String? = null,
    val lines: List<CreateIssueLineRequest>
)

data class PickIssueRequest(
    val version: Long,
    val issueLineId: String,
    val locationId: String,
    val lotId: String? = null,
    val serialId: String? = null,
    val quantity: String
)

data class IssueActionRequest(
    val version: Long,
    val note: String? = null,
    val confirmedQuantities: List<ConfirmIssueLineQty>? = null
)

data class ConfirmIssueLineQty(
    val issueLineId: String,
    val confirmedQuantity: String
)

data class RefuseIssueRequest(
    val version: Long,
    val reason: String
)

data class ReturnLineDto(
    val id: String,
    val issueLineId: String,
    val quantity: String,
    val lotId: String?,
    val serialId: String?,
    val inspection: String,
    val inspectedAt: String?,
    val inspectedBy: String?,
    val targetLocationId: String?,
    val inspectionNote: String?
)

data class ReturnOrderDto(
    val id: String,
    val number: String,
    val issueOrderId: String,
    val warehouseId: String,
    val quarantineLocationId: String,
    val status: String,
    val returnedBy: String,
    val reason: String,
    val receivedAt: String?,
    val receivedBy: String?,
    val createdAt: String,
    val createdBy: String,
    val version: Long,
    val lines: List<ReturnLineDto> = emptyList()
)

data class CreateReturnLineRequest(
    val issueLineId: String,
    val quantity: String,
    val lotId: String? = null,
    val serialId: String? = null
)

data class CreateReturnOrderRequest(
    val issueOrderId: String,
    val quarantineLocationId: String,
    val returnedBy: String? = null,
    val reason: String,
    val lines: List<CreateReturnLineRequest>
)

data class ReturnActionRequest(
    val version: Long,
    val note: String? = null
)

data class InspectReturnLineRequest(
    val version: Long,
    val decision: String,
    val targetLocationId: String,
    val note: String? = null
)

// ============================================================================
// Write-Offs & Limits (F417–F423)
// ============================================================================

data class WriteOffLineDto(
    val id: String,
    val lineNo: Int,
    val nomenclatureId: String,
    val nomenclatureCode: String?,
    val nomenclatureName: String?,
    val locationId: String,
    val lotId: String?,
    val serialId: String?,
    val quantity: String,
    val note: String?
)

data class WriteOffDto(
    val id: String,
    val number: String,
    val warehouseId: String,
    val reasonType: String,
    val reasonNote: String,
    val note: String?,
    val status: String,
    val totalQuantity: String,
    val overLimit: Boolean,
    val limitQuantity: String?,
    val approvedAt: String?,
    val approvedBy: String?,
    val postedAt: String?,
    val postedBy: String?,
    val cancelledAt: String?,
    val cancelledBy: String?,
    val cancelReason: String?,
    val createdAt: String,
    val createdBy: String,
    val version: Long,
    val lines: List<WriteOffLineDto> = emptyList()
)

data class CreateWriteOffLineRequest(
    val nomenclatureId: String,
    val locationId: String,
    val lotId: String? = null,
    val serialId: String? = null,
    val quantity: String,
    val note: String? = null
)

data class CreateWriteOffRequest(
    val warehouseId: String,
    val reasonType: String,
    val reasonNote: String,
    val note: String? = null,
    val lines: List<CreateWriteOffLineRequest>
)

data class WriteOffActionRequest(
    val version: Long,
    val note: String? = null
)

data class CancelWriteOffRequest(
    val version: Long,
    val reason: String
)

data class WriteOffLimitDto(
    val warehouseId: String,
    val limitQuantity: String,
    val isDefault: Boolean,
    val updatedAt: String?,
    val updatedBy: String?
)

data class SetWriteOffLimitRequest(
    val limitQuantity: String
)

// ============================================================================
// Inventories (F358–F367)
// ============================================================================

data class InventorySnapshotDto(
    val id: String,
    val locationId: String,
    val locationCode: String?,
    val nomenclatureId: String,
    val nomenclatureCode: String?,
    val nomenclatureName: String?,
    val lotId: String?,
    val serialId: String?,
    val bookQuantity: String,
    val lastCountedQuantity: String?
)

data class InventoryCountDto(
    val id: String,
    val snapshotId: String,
    val countedQuantity: String,
    val recount: Boolean,
    val note: String?,
    val countedBy: String,
    val createdAt: String
)

data class InventoryDiscrepancyDto(
    val id: String,
    val snapshotId: String,
    val locationId: String,
    val nomenclatureId: String,
    val lotId: String?,
    val serialId: String?,
    val bookQuantity: String,
    val countedQuantity: String,
    val discrepancy: String,
    val kind: String?,
    val note: String?
)

data class InventoryDto(
    val id: String,
    val number: String,
    val warehouseId: String,
    val scopeType: String,
    val scopeLocationId: String?,
    val scopeNomenclatureId: String?,
    val status: String,
    val note: String?,
    val bookedAt: String?,
    val bookedBy: String?,
    val countedAt: String?,
    val countedBy: String?,
    val approvedAt: String?,
    val approvedBy: String?,
    val postedAt: String?,
    val postedBy: String?,
    val pausedAt: String?,
    val pausedBy: String?,
    val pausedFromStatus: String?,
    val cancelledAt: String?,
    val cancelledBy: String?,
    val cancelReason: String?,
    val createdAt: String,
    val createdBy: String,
    val version: Long,
    val snapshot: List<InventorySnapshotDto> = emptyList(),
    val counts: List<InventoryCountDto> = emptyList(),
    val discrepancies: List<InventoryDiscrepancyDto> = emptyList()
)

data class CreateInventoryRequest(
    val warehouseId: String,
    val scopeType: String = "WAREHOUSE",
    val scopeLocationId: String? = null,
    val scopeNomenclatureId: String? = null,
    val note: String? = null
)

data class InventoryActionRequest(
    val version: Long,
    val note: String? = null
)

data class SubmitInventoryCountLineRequest(
    val snapshotId: String,
    val countedQuantity: String,
    val recount: Boolean = false,
    val note: String? = null
)

data class SubmitInventoryCountsRequest(
    val version: Long,
    val counts: List<SubmitInventoryCountLineRequest>
)

data class CancelInventoryRequest(
    val version: Long,
    val reason: String? = null
)
