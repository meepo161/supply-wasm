export interface DemandLineDto {
  id: string;
  demandId: string;
  nomenclatureId: string;
  nomenclatureCode?: string | null;
  nomenclatureName?: string | null;
  quantity: string;
  unit: string;
  stockReservedQty: string;
  receiptCoveredQty: string;
  coveredQty: string;
  openDeficitQty: string;
}

export interface DemandDto {
  id: string;
  number: string;
  projectId?: string | null;
  sourceType: string;
  title: string;
  notes?: string | null;
  requiredDate?: string | null;
  status: string;
  isPaid: boolean;
  createdBy: string;
  createdAt: string;
  updatedAt: string;
  version: string;
  lines: DemandLineDto[];
}

export interface ProcurementPlanItemDto {
  nomenclatureId: string;
  nomenclatureCode: string;
  nomenclatureName: string;
  unit: string;
  requiredQty: string;
  availableForIssue: string;
  planStockBalance: string;
  orderedQty: string;
  receivedQty: string;
  expectedQty: string;
  toPurchaseQty: string;
  toSupplyQty: string;
}

export interface PurchaseOrderDto {
  id: string;
  number: string;
  supplierId: string;
  supplierName?: string | null;
  currency: string;
  totalAmount: string;
  expectedDeliveryDate?: string | null;
  status: string;
  isPaid: boolean;
  createdAt: string;
  version: string;
}

export interface DeliveryDto {
  id: string;
  purchaseOrderId: string;
  purchaseOrderNumber?: string | null;
  deliveryNumber: string;
  deliveredDate: string;
  status: string;
  notes?: string | null;
  createdAt: string;
}

export interface SupplierInvoiceDto {
  id: string;
  invoiceNumber: string;
  invoiceDate: string;
  supplierId: string;
  supplierName?: string | null;
  purchaseOrderId?: string | null;
  currency: string;
  calculatedTotal: string;
  calculatedVatTotal: string;
  checkStatus?: string | null;
  status: string;
  createdAt: string;
  version: string;
}

export interface SupplierClaimDto {
  id: string;
  number: string;
  supplierId: string;
  supplierName?: string | null;
  purchaseOrderId?: string | null;
  claimType: string;
  title: string;
  description: string;
  claimedAmount?: string | null;
  currency: string;
  status: string;
  createdAt: string;
  version: string;
}

export interface PageResult<T> {
  items: T[];
  nextCursor?: string | null;
}
