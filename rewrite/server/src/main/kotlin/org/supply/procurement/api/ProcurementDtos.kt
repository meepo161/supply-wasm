package org.supply.procurement.api

// ============================================================
// Common
// ============================================================

data class HistoryEntryDto(
    val id: String,
    val entityId: String,
    val action: String,
    val fromStatus: String? = null,
    val toStatus: String? = null,
    val comment: String? = null,
    val actorId: String,
    val createdAt: String
)

// ============================================================
// Demands (F114–F124, F153, F154, F251)
// ============================================================

data class DemandLineCreateRequest(
    val nomenclatureId: String,
    val quantity: String,
    val unit: String = "PCS",
    val sourceLineRef: String? = null,
    val notes: String? = null
)

data class DemandCreateRequest(
    val number: String? = null,
    val projectId: String? = null,
    val title: String,
    val notes: String? = null,
    val requiredDate: String? = null,
    val lines: List<DemandLineCreateRequest>
)

data class DemandFromBomRequest(
    val number: String? = null,
    val projectId: String? = null,
    val bomRevisionId: String,
    val multiplier: String = "1",
    val title: String? = null,
    val notes: String? = null,
    val requiredDate: String? = null
)

data class DemandVersionRequest(
    val version: String,
    val comment: String? = null
)

data class DemandCancelRequest(
    val version: String,
    val reason: String
)

data class DemandMarkPaidRequest(
    val version: String,
    val paymentRef: String? = null,
    val comment: String? = null
)

data class DemandReserveStockRequest(
    val warehouseId: String,
    val quantity: String? = null,
    val notes: String? = null
)

data class DemandPlaceOrderRequest(
    val version: String,
    val offerId: String? = null,
    val number: String? = null,
    val expectedDeliveryDate: String? = null,
    val paymentTerms: String? = null,
    val deliveryAddress: String? = null,
    val notes: String? = null
)

data class DemandMergeRequest(
    val sourceDemandIds: List<String>,
    val targetTitle: String? = null,
    val notes: String? = null,
    val requiredDate: String? = null
)

data class DemandLineDto(
    val id: String,
    val demandId: String,
    val nomenclatureId: String,
    val nomenclatureCode: String? = null,
    val nomenclatureName: String? = null,
    val quantity: String,
    val unit: String,
    val stockReservedQty: String,
    val receiptCoveredQty: String,
    val coveredQty: String,
    val openDeficitQty: String,
    val sourceLineRef: String? = null,
    val notes: String? = null
)

data class DemandDto(
    val id: String,
    val number: String,
    val projectId: String? = null,
    val bomRevisionId: String? = null,
    val sourceType: String,
    val title: String,
    val notes: String? = null,
    val requiredDate: String? = null,
    val status: String,
    val isPaid: Boolean,
    val paidAt: String? = null,
    val paymentRef: String? = null,
    val approvedAt: String? = null,
    val cancelReason: String? = null,
    val createdBy: String,
    val createdAt: String,
    val updatedAt: String,
    val version: String,
    val lines: List<DemandLineDto> = emptyList()
)

data class DemandLineCoverageDto(
    val lineId: String,
    val nomenclatureId: String,
    val requiredQty: String,
    val availableStockQty: String,
    val previewDeficitQty: String,
    val stockReservedQty: String,
    val receiptCoveredQty: String,
    val coveredQty: String,
    val openDeficitQty: String,
    val fullyCovered: Boolean
)

data class DemandCoverageDto(
    val demandId: String,
    val fullyCovered: Boolean,
    val lines: List<DemandLineCoverageDto>
)

data class DemandReserveStockResponse(
    val demandId: String,
    val lineId: String,
    val reservedQty: String,
    val totalLineReservedQty: String,
    val coveredQty: String,
    val openDeficitQty: String,
    val reservationId: String
)

data class ProjectDemandSummaryLineDto(
    val demandId: String,
    val demandNumber: String,
    val lineId: String,
    val nomenclatureId: String,
    val requiredQty: String,
    val allocatedReserveQty: String,
    val orderedQty: String,
    val receivedQty: String,
    val expectedQty: String,
    val toPurchaseQty: String,
    val toSupplyQty: String
)

data class ProjectDemandsResponse(
    val projectId: String,
    val demands: List<DemandDto>,
    val summary: List<ProjectDemandSummaryLineDto>
)

data class ProcurementPlanItemDto(
    val nomenclatureId: String,
    val nomenclatureCode: String,
    val nomenclatureName: String,
    val unit: String,
    val requiredQty: String,
    val availableForIssue: String,
    val planStockBalance: String,
    val orderedQty: String,
    val receivedQty: String,
    val expectedQty: String,
    val toPurchaseQty: String,
    val toSupplyQty: String
)

// ============================================================
// Supplier Offers (F321–F322, F325–F333)
// ============================================================

data class SupplierOfferLineRequest(
    val demandLineId: String? = null,
    val nomenclatureId: String,
    val quantity: String,
    val unit: String = "PCS",
    val unitPrice: String,
    val vatRate: String = "0",
    val vatIncluded: Boolean = true,
    val notes: String? = null
)

data class SupplierOfferCreateRequest(
    val demandId: String,
    val supplierId: String,
    val offerNumber: String? = null,
    val currency: String = "RUB",
    val deliveryDays: Int? = null,
    val promisedDeliveryDate: String? = null,
    val paymentTerms: String? = null,
    val notes: String? = null,
    val lines: List<SupplierOfferLineRequest>
)

data class SupplierOfferUpdateRequest(
    val version: String,
    val offerNumber: String? = null,
    val currency: String? = null,
    val deliveryDays: Int? = null,
    val promisedDeliveryDate: String? = null,
    val paymentTerms: String? = null,
    val notes: String? = null,
    val lines: List<SupplierOfferLineRequest>? = null
)

data class SupplierOfferStatusRequest(
    val version: String,
    val status: String,
    val reason: String? = null
)

data class SupplierOfferDecisionRequest(
    val version: String,
    val comment: String? = null
)

data class SupplierOfferReturnRequest(
    val version: String,
    val reason: String
)

data class SupplierOfferLineDto(
    val id: String,
    val offerId: String,
    val demandLineId: String? = null,
    val nomenclatureId: String,
    val nomenclatureCode: String? = null,
    val nomenclatureName: String? = null,
    val quantity: String,
    val unit: String,
    val unitPrice: String,
    val vatRate: String,
    val vatIncluded: Boolean,
    val lineTotal: String,
    val notes: String? = null
)

data class SupplierOfferDto(
    val id: String,
    val demandId: String,
    val supplierId: String,
    val supplierName: String? = null,
    val offerNumber: String? = null,
    val currency: String,
    val totalAmount: String,
    val deliveryDays: Int? = null,
    val promisedDeliveryDate: String? = null,
    val paymentTerms: String? = null,
    val hasInvoiceFile: Boolean = false,
    val invoiceFileName: String? = null,
    val status: String,
    val decisionComment: String? = null,
    val selectedAt: String? = null,
    val notes: String? = null,
    val createdBy: String,
    val createdAt: String,
    val updatedAt: String,
    val version: String,
    val lines: List<SupplierOfferLineDto> = emptyList()
)

data class SupplierOfferComparisonItemDto(
    val offerId: String,
    val supplierId: String,
    val supplierName: String,
    val status: String,
    val currency: String,
    val totalAmount: String,
    val deliveryDays: Int? = null,
    val promisedDeliveryDate: String? = null,
    val paymentTerms: String? = null,
    val lateDeliveryWarning: Boolean,
    val isLowestPrice: Boolean,
    val isFastestDelivery: Boolean,
    val version: String
)

data class SupplierOfferComparisonDto(
    val demandId: String,
    val requiredDate: String? = null,
    val items: List<SupplierOfferComparisonItemDto>
)

// ============================================================
// Purchase Orders & Deliveries (F257–F271)
// ============================================================

data class PurchaseOrderLineRequest(
    val demandLineId: String? = null,
    val nomenclatureId: String,
    val quantity: String,
    val unit: String = "PCS",
    val unitPrice: String,
    val vatRate: String = "0",
    val notes: String? = null
)

data class PurchaseOrderCreateRequest(
    val number: String? = null,
    val supplierId: String,
    val sourceOfferId: String? = null,
    val demandIds: List<String> = emptyList(),
    val currency: String = "RUB",
    val expectedDeliveryDate: String? = null,
    val paymentTerms: String? = null,
    val deliveryAddress: String? = null,
    val notes: String? = null,
    val lines: List<PurchaseOrderLineRequest> = emptyList()
)

data class PurchaseOrderUpdateRequest(
    val version: String,
    val expectedDeliveryDate: String? = null,
    val paymentTerms: String? = null,
    val deliveryAddress: String? = null,
    val notes: String? = null,
    val reason: String? = null,
    val lines: List<PurchaseOrderLineRequest>? = null
)

data class PurchaseOrderVersionRequest(
    val version: String,
    val comment: String? = null
)

data class PurchaseOrderCancelRequest(
    val version: String,
    val reason: String
)

data class PurchaseOrderMarkPaidRequest(
    val version: String,
    val paymentRef: String? = null,
    val comment: String? = null
)

data class PurchaseOrderLineDto(
    val id: String,
    val purchaseOrderId: String,
    val demandLineId: String? = null,
    val nomenclatureId: String,
    val nomenclatureCode: String? = null,
    val nomenclatureName: String? = null,
    val quantity: String,
    val deliveredQty: String,
    val remainingQty: String,
    val unit: String,
    val unitPrice: String,
    val vatRate: String,
    val lineTotal: String,
    val notes: String? = null
)

data class PurchaseOrderDto(
    val id: String,
    val number: String,
    val supplierId: String,
    val supplierName: String? = null,
    val sourceOfferId: String? = null,
    val demandIds: List<String> = emptyList(),
    val currency: String,
    val totalAmount: String,
    val expectedDeliveryDate: String? = null,
    val paymentTerms: String? = null,
    val deliveryAddress: String? = null,
    val notes: String? = null,
    val status: String,
    val isPaid: Boolean,
    val paidAt: String? = null,
    val paymentRef: String? = null,
    val approvedAt: String? = null,
    val sentAt: String? = null,
    val closedAt: String? = null,
    val cancelReason: String? = null,
    val createdBy: String,
    val createdAt: String,
    val updatedAt: String,
    val version: String,
    val lines: List<PurchaseOrderLineDto> = emptyList()
)

data class DeliveryLineRequest(
    val purchaseOrderLineId: String,
    val quantity: String,
    val notes: String? = null
)

data class DeliveryCreateRequest(
    val deliveryNumber: String? = null,
    val deliveredDate: String,
    val notes: String? = null,
    val lines: List<DeliveryLineRequest>
)

data class DeliveryCancelRequest(
    val reason: String
)

data class DeliveryLineDto(
    val id: String,
    val deliveryId: String,
    val purchaseOrderLineId: String,
    val quantity: String,
    val notes: String? = null
)

data class DeliveryDto(
    val id: String,
    val purchaseOrderId: String,
    val purchaseOrderNumber: String? = null,
    val deliveryNumber: String,
    val deliveredDate: String,
    val status: String,
    val notes: String? = null,
    val cancelReason: String? = null,
    val createdBy: String,
    val createdAt: String,
    val lines: List<DeliveryLineDto> = emptyList()
)

// ============================================================
// Supplier Invoices (F297–F309)
// ============================================================

data class SupplierInvoiceLineRequest(
    val purchaseOrderLineId: String? = null,
    val nomenclatureId: String? = null,
    val description: String,
    val quantity: String,
    val unit: String = "PCS",
    val unitPrice: String,
    val vatRate: String = "0",
    val printedLineTotal: String? = null,
    val printedVatAmount: String? = null
)

data class SupplierInvoiceCreateRequest(
    val invoiceNumber: String,
    val invoiceDate: String,
    val supplierId: String,
    val purchaseOrderId: String? = null,
    val currency: String = "RUB",
    val vatIncluded: Boolean = true,
    val printedSubtotal: String? = null,
    val printedVatTotal: String? = null,
    val printedTotal: String? = null,
    val notes: String? = null,
    val lines: List<SupplierInvoiceLineRequest>
)

data class SupplierInvoiceUpdateRequest(
    val version: String,
    val invoiceNumber: String? = null,
    val invoiceDate: String? = null,
    val purchaseOrderId: String? = null,
    val currency: String? = null,
    val vatIncluded: Boolean? = null,
    val printedSubtotal: String? = null,
    val printedVatTotal: String? = null,
    val printedTotal: String? = null,
    val notes: String? = null,
    val lines: List<SupplierInvoiceLineRequest>? = null
)

data class SupplierInvoiceConfirmCheckRequest(
    val version: String,
    val reason: String? = null
)

data class SupplierInvoiceVersionRequest(
    val version: String,
    val reason: String? = null
)

data class SupplierInvoiceCancelRequest(
    val version: String,
    val reason: String
)

data class SupplierInvoiceCreateReceiptRequest(
    val version: String,
    val warehouseId: String,
    val number: String? = null,
    val notes: String? = null
)

data class SupplierInvoiceLineDto(
    val id: String,
    val invoiceId: String,
    val purchaseOrderLineId: String? = null,
    val nomenclatureId: String? = null,
    val description: String,
    val quantity: String,
    val unit: String,
    val unitPrice: String,
    val vatRate: String,
    val printedLineTotal: String? = null,
    val printedVatAmount: String? = null,
    val calculatedLineTotal: String,
    val calculatedVatAmount: String
)

data class SupplierInvoiceDto(
    val id: String,
    val invoiceNumber: String,
    val invoiceDate: String,
    val supplierId: String,
    val supplierName: String? = null,
    val purchaseOrderId: String? = null,
    val currency: String,
    val vatIncluded: Boolean,
    val printedSubtotal: String? = null,
    val printedVatTotal: String? = null,
    val printedTotal: String? = null,
    val calculatedSubtotal: String,
    val calculatedVatTotal: String,
    val calculatedTotal: String,
    val checkStatus: String? = null,
    val checkReason: String? = null,
    val wmsReceiptId: String? = null,
    val hasFile: Boolean = false,
    val fileName: String? = null,
    val status: String,
    val notes: String? = null,
    val cancelReason: String? = null,
    val createdBy: String,
    val createdAt: String,
    val updatedAt: String,
    val version: String,
    val lines: List<SupplierInvoiceLineDto> = emptyList()
)

data class InvoiceCheckFindingDto(
    val severity: String, // INFO, WARNING, REQUIRES_REASON, ERROR
    val code: String,
    val message: String,
    val lineId: String? = null,
    val expected: String? = null,
    val actual: String? = null
)

data class InvoiceCheckResultDto(
    val invoiceId: String,
    val status: String, // OK, WARNING, REQUIRES_REASON, ERROR
    val calculatedSubtotal: String,
    val calculatedVatTotal: String,
    val calculatedTotal: String,
    val findings: List<InvoiceCheckFindingDto>
)

data class InvoiceParseTextRequest(
    val text: String,
    val vatIncluded: Boolean = true
)

data class ParsedInvoiceLineDto(
    val description: String,
    val quantity: String,
    val unit: String,
    val unitPrice: String,
    val vatRate: String,
    val lineTotal: String
)

data class ParsedInvoiceDraftDto(
    val invoiceNumber: String? = null,
    val invoiceDate: String? = null,
    val supplierInn: String? = null,
    val currency: String = "RUB",
    val vatIncluded: Boolean = true,
    val printedTotal: String? = null,
    val lines: List<ParsedInvoiceLineDto>,
    val warnings: List<String> = emptyList()
)

// ============================================================
// Supplier Claims (F293–F296)
// ============================================================

data class SupplierClaimCreateRequest(
    val number: String? = null,
    val supplierId: String,
    val purchaseOrderId: String? = null,
    val wmsReceiptId: String? = null,
    val claimType: String,
    val title: String,
    val description: String,
    val claimedAmount: String? = null,
    val currency: String = "RUB"
)

data class SupplierClaimTransitionRequest(
    val version: String,
    val toStatus: String,
    val resolution: String? = null,
    val comment: String? = null
)

data class SupplierClaimDto(
    val id: String,
    val number: String,
    val supplierId: String,
    val supplierName: String? = null,
    val purchaseOrderId: String? = null,
    val wmsReceiptId: String? = null,
    val claimType: String,
    val title: String,
    val description: String,
    val claimedAmount: String? = null,
    val currency: String,
    val resolution: String? = null,
    val status: String,
    val closedAt: String? = null,
    val createdBy: String,
    val createdAt: String,
    val updatedAt: String,
    val version: String,
    val history: List<HistoryEntryDto> = emptyList()
)
