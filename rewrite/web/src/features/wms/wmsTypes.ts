export interface WarehouseDto {
  id: string;
  code: string;
  name: string;
  address: string | null;
  active: boolean;
  createdAt: string;
  createdBy: string;
  version: number;
}

export interface StorageLocationDto {
  id: string;
  warehouseId: string;
  parentId: string | null;
  code: string;
  name: string;
  kind: 'ZONE' | 'CELL' | string;
  purpose: string;
  capacity: string | null;
  maxCapacity: string | null;
  allowedType: string | null;
  active: boolean;
  createdAt: string;
  createdBy: string;
  version: number;
}

export interface StockBalanceDto {
  positionId: string;
  warehouseId: string;
  warehouseCode: string;
  locationId: string;
  locationCode: string;
  locationPurpose: string;
  nomenclatureId: string;
  nomenclatureCode: string;
  nomenclatureName: string;
  unit: string;
  lotId: string | null;
  lotNumber: string | null;
  expiryDate: string | null;
  serialId: string | null;
  serialNumber: string | null;
  physicalQty: string;
  reservedQty: string;
  availableQty: string;
  version: number;
  updatedAt: string;
}

export interface StockMovementDto {
  postingId: string;
  movementType: string;
  documentType: string;
  documentId: string;
  positionId: string;
  warehouseId: string;
  locationId: string;
  locationCode: string;
  nomenclatureId: string;
  nomenclatureCode: string;
  nomenclatureName: string;
  lotId: string | null;
  serialId: string | null;
  delta: string;
  note: string | null;
  createdBy: string;
  createdAt: string;
}

export interface LowStockItemDto {
  nomenclatureId: string;
  code: string;
  name: string;
  unit: string;
  physicalQty: string;
  reservedQty: string;
  availableQty: string;
  minStock: string;
  safetyStock: string;
  deficitQty: string;
}

export interface ReceiptLineDto {
  id: string;
  lineNo: number;
  nomenclatureId: string;
  nomenclatureCode: string | null;
  nomenclatureName: string | null;
  expectedQuantity: string;
  receivedQuantity: string;
  lotId: string | null;
  lotNumber: string | null;
  locationId: string | null;
  locationCode: string | null;
  discrepancyQuantity: string | null;
  discrepancyKind: string | null;
  discrepancyReason: string | null;
  serialIds: string[];
  note: string | null;
}

export interface ReceiptDto {
  id: string;
  number: string;
  sourceType: string;
  sourceRef: string | null;
  sourceDocumentNo: string | null;
  warehouseId: string;
  status: string;
  expectedAt: string | null;
  note: string | null;
  postedAt: string | null;
  createdAt: string;
  version: number;
  lines: ReceiptLineDto[];
}

export interface ReceiptQcLineDto {
  id: string;
  receiptLineId: string;
  nomenclatureId: string;
  nomenclatureName: string | null;
  receivedQuantity: string;
  acceptedQty: string;
  quarantineQty: string;
  defectQty: string;
  defectReason: string | null;
}

export interface ReceiptQcDto {
  id: string | null;
  receiptId: string;
  status: string;
  inspectorId: string | null;
  inspectedAt: string | null;
  comment: string | null;
  version: number;
  lines: ReceiptQcLineDto[];
}

export interface ReservationDto {
  id: string;
  number: string;
  reasonType: string;
  nomenclatureId: string;
  nomenclatureCode: string | null;
  nomenclatureName: string | null;
  warehouseId: string;
  quantity: string;
  issuedQuantity: string;
  remainingQuantity: string;
  status: string;
  expiresAt: string | null;
  createdAt: string;
  version: number;
}

export interface TransferDto {
  id: string;
  number: string;
  transferKind: string;
  fromWarehouseId: string;
  fromLocationId: string;
  toWarehouseId: string;
  toLocationId: string;
  transitLocationId: string | null;
  nomenclatureId: string;
  nomenclatureCode: string | null;
  nomenclatureName: string | null;
  quantity: string;
  receivedQuantity: string | null;
  discrepancyQuantity: string | null;
  status: string;
  createdAt: string;
  version: number;
}

export interface IssueOrderDto {
  id: string;
  number: string;
  warehouseId: string;
  reasonType: string;
  recipientId: string;
  status: string;
  createdAt: string;
  version: number;
  lines: {
    id: string;
    lineNo: number;
    nomenclatureName: string | null;
    requestedQuantity: string;
    issuedQuantity: string;
  }[];
}

export interface ReturnOrderDto {
  id: string;
  number: string;
  issueOrderId: string;
  warehouseId: string;
  status: string;
  reason: string;
  createdAt: string;
  version: number;
}

export interface WriteOffDto {
  id: string;
  number: string;
  warehouseId: string;
  reasonType: string;
  reasonNote: string;
  status: string;
  totalQuantity: string;
  overLimit: boolean;
  limitQuantity: string | null;
  createdAt: string;
  version: number;
}

export interface WriteOffLimitDto {
  warehouseId: string;
  limitQuantity: string;
  isDefault: boolean;
  updatedAt: string | null;
  updatedBy: string | null;
}

export interface InventoryDto {
  id: string;
  number: string;
  warehouseId: string;
  scopeType: string;
  status: string;
  createdAt: string;
  version: number;
  snapshot: { id: string; locationCode: string | null; nomenclatureName: string | null; bookQuantity: string; lastCountedQuantity: string | null }[];
  discrepancies: { id: string; bookQuantity: string; countedQuantity: string; discrepancy: string; kind: string | null }[];
}
