import { apiClient } from '../../api/client';

export interface NomenclatureCategoryDto {
  id: string;
  parentId: string | null;
  code: string;
  name: string;
  path: string;
  archived: boolean;
  version: number;
}

export interface CreateNomenclatureCategoryRequest {
  code: string;
  name: string;
  parentId?: string | null;
}

export interface UpdateNomenclatureCategoryRequest {
  name: string;
  parentId?: string | null;
  archived: boolean;
  version: number;
}

export interface NomenclatureBarcodeDto {
  id: string;
  nomenclatureId: string;
  barcode: string;
  packageType: string;
  quantityInPackage: string;
  createdAt?: string | null;
}

export interface NomenclatureDto {
  id: string;
  code: string;
  name: string;
  description?: string | null;
  type: string;
  unit: string;
  lotTracked: boolean;
  serialTracked: boolean;
  archived: boolean;
  minStock: string;
  safetyStock: string;
  leadTimeDays: number;
  minOrderQty: string;
  orderMultiple: string;
  categoryId?: string | null;
  article?: string | null;
  manufacturer?: string | null;
  manufacturerModel?: string | null;
  weightKg?: string | null;
  lengthMm?: string | null;
  widthMm?: string | null;
  heightMm?: string | null;
  storageConditions?: string | null;
  productModelId?: string | null;
  barcodes: NomenclatureBarcodeDto[];
  createdAt?: string | null;
  createdBy?: string | null;
  version: number;
}

export interface NomenclatureAttributeDto {
  id: string;
  name: string;
  value: string;
  unit?: string | null;
  sortOrder: number;
}

export interface NomenclatureAttributeInput {
  name: string;
  value: string;
  unit?: string | null;
}

export interface NomenclatureUnitConversionDto {
  id: string;
  nomenclatureId: string;
  fromUnit: string;
  toUnit: string;
  factor: string;
}

export interface NomenclatureAnalogDto {
  id: string;
  nomenclatureId: string;
  analogNomenclatureId: string;
  analogCode: string;
  analogName: string;
  conversionFactor: string;
  applicabilityCondition?: string | null;
  priority: number;
  active: boolean;
  requiresApproval: boolean;
}

export interface WarehouseRefDto {
  id: string;
  code: string;
  name: string;
}

export interface WarehouseStockSummaryDto {
  warehouseId: string;
  warehouseCode: string;
  warehouseName: string;
  physicalQty: string;
  availableQty: string;
  reservedQty: string;
  quarantineQty: string;
  defectQty: string;
  inTransitQty: string;
}

export interface NomenclatureStockSummaryDto {
  physicalQty: string;
  availableQty: string;
  reservedQty: string;
  expectedQty: string;
  quarantineQty: string;
  defectQty: string;
  inTransitQty: string;
  temporaryQty: string;
  belowMinStock: boolean;
  belowSafetyStock: boolean;
  byWarehouse: WarehouseStockSummaryDto[];
}

export interface StockBalanceDto {
  id: string;
  warehouseId: string;
  locationId: string;
  locationCode: string;
  locationPurpose: string;
  nomenclatureId: string;
  lotId?: string | null;
  lotNumber?: string | null;
  serialId?: string | null;
  serialNumber?: string | null;
  physicalQty: string;
  reservedQty: string;
  availableQty: string;
  version: number;
}

export interface LotDto {
  id: string;
  nomenclatureId: string;
  lotNumber: string;
  manufactureDate?: string | null;
  expiryDate?: string | null;
  createdAt?: string | null;
}

export interface SerialItemDto {
  id: string;
  nomenclatureId: string;
  lotId?: string | null;
  serialNumber: string;
  createdAt?: string | null;
  calibrationDate?: string | null;
  calibrationExpiryDate?: string | null;
}

export interface NomenclatureDemandSuggestionDto {
  targetQty: string;
  deficitQty: string;
  suggestedQty: string;
  requiredDate?: string | null;
  openDemands: string[];
}

export interface NomenclatureCardCountsDto {
  activeReservations: number;
  movements: number;
  usage: number;
  documents: number;
  attachments: number;
  history: number;
}

export interface NomenclatureCardDto {
  item: NomenclatureDto;
  category?: NomenclatureCategoryDto | null;
  attributes: NomenclatureAttributeDto[];
  unitConversions: NomenclatureUnitConversionDto[];
  analogs: NomenclatureAnalogDto[];
  analogOf: NomenclatureAnalogDto[];
  allowedWarehouses: WarehouseRefDto[];
  stock: NomenclatureStockSummaryDto;
  stockRows: StockBalanceDto[];
  lots: LotDto[];
  serials: SerialItemDto[];
  demandSuggestion?: NomenclatureDemandSuggestionDto | null;
  counts: NomenclatureCardCountsDto;
  createdByName?: string | null;
  openDemands: string[];
}

export interface UpdateNomenclatureRequest {
  version: number;
  name: string;
  description?: string | null;
  categoryId?: string | null;
  article?: string | null;
  manufacturer?: string | null;
  manufacturerModel?: string | null;
  weightKg?: string | null;
  lengthMm?: string | null;
  widthMm?: string | null;
  heightMm?: string | null;
  storageConditions?: string | null;
  productModelId?: string | null;
  minStock: string;
  safetyStock: string;
  leadTimeDays: number;
  minOrderQty: string;
  orderMultiple: string;
  attributes: NomenclatureAttributeInput[];
  allowedWarehouseIds: string[];
}

export interface NomenclatureStockPointDto {
  date: string;
  physicalQty: string;
}

export interface StockMovementDto {
  id: string;
  type: string;
  nomenclatureId: string;
  lotNumber?: string | null;
  serialNumber?: string | null;
  fromLocationCode?: string | null;
  toLocationCode?: string | null;
  quantity: string;
  documentType: string;
  documentId: string;
  documentNumber?: string | null;
  note?: string | null;
  createdBy: string;
  createdByName: string;
  createdAt?: string | null;
}

export interface NomenclatureMovementsPageDto {
  items: StockMovementDto[];
  nextBefore?: string | null;
  nextCursor?: string | null;
}

export interface NomenclatureReservationRowDto {
  id: string;
  number: string;
  reasonType: string;
  reasonLabel: string;
  reasonNote?: string | null;
  projectId?: string | null;
  taskId?: string | null;
  warehouseName: string;
  locationCode?: string | null;
  lotNumber?: string | null;
  serialNumber?: string | null;
  quantity: string;
  issuedQuantity: string;
  status: string;
  ownerName: string;
  expiresAt?: string | null;
  createdAt?: string | null;
}

export interface NomenclatureUsageDto {
  bomLines: Array<Record<string, unknown>>;
  parentBomLines: Array<Record<string, unknown>>;
  demands: Array<Record<string, unknown>>;
  purchaseOrders: Array<Record<string, unknown>>;
  productionOrders: Array<Record<string, unknown>>;
  archiveBlockers: string[];
}

export interface NomenclatureHistoryEntryDto {
  id: string;
  action: string;
  title: string;
  details?: string | null;
  userName?: string | null;
  createdAt: string;
}

export interface CatalogDocumentDto {
  id: string;
  number?: string | null;
  title: string;
  type: string;
  status: string;
  confidentiality: string;
  ownerId: string;
  ownerName?: string | null;
  createdAt?: string | null;
}

export const catalogApi = {
  getCard: (id: string, signal?: AbortSignal) =>
    apiClient.get<NomenclatureCardDto>(`/wms/nomenclature/${encodeURIComponent(id)}/card`, { signal }),

  updateCard: (id: string, body: UpdateNomenclatureRequest) =>
    apiClient.put<NomenclatureCardDto>(`/wms/nomenclature/${encodeURIComponent(id)}`, body),

  getStockHistory: (id: string, days = 90, signal?: AbortSignal) =>
    apiClient.get<NomenclatureStockPointDto[]>(
      `/wms/nomenclature/${encodeURIComponent(id)}/stock-history`,
      { query: { days }, signal },
    ),

  getMovements: (
    id: string,
    params: { type?: string; from?: string; to?: string; before?: string; limit?: number } = {},
    signal?: AbortSignal,
  ) =>
    apiClient.get<NomenclatureMovementsPageDto>(
      `/wms/nomenclature/${encodeURIComponent(id)}/movements`,
      { query: params, signal },
    ),

  getReservations: (id: string, signal?: AbortSignal) =>
    apiClient.get<NomenclatureReservationRowDto[]>(
      `/wms/nomenclature/${encodeURIComponent(id)}/reservations`,
      { signal },
    ),

  getUsage: (id: string, signal?: AbortSignal) =>
    apiClient.get<NomenclatureUsageDto>(
      `/wms/nomenclature/${encodeURIComponent(id)}/usage`,
      { signal },
    ),

  getHistory: (id: string, signal?: AbortSignal) =>
    apiClient.get<NomenclatureHistoryEntryDto[]>(
      `/wms/nomenclature/${encodeURIComponent(id)}/history`,
      { signal },
    ),

  getDocuments: (id: string, signal?: AbortSignal) =>
    apiClient.get<CatalogDocumentDto[]>(
      `/wms/nomenclature/${encodeURIComponent(id)}/documents`,
      { signal },
    ),

  listCategories: (signal?: AbortSignal) =>
    apiClient.get<NomenclatureCategoryDto[]>('/wms/nomenclature-categories', { signal }),

  createCategory: (body: CreateNomenclatureCategoryRequest) =>
    apiClient.post<NomenclatureCategoryDto>('/wms/nomenclature-categories', body),

  updateCategory: (categoryId: string, body: UpdateNomenclatureCategoryRequest) =>
    apiClient.put<NomenclatureCategoryDto>(
      `/wms/nomenclature-categories/${encodeURIComponent(categoryId)}`,
      body,
    ),
};
