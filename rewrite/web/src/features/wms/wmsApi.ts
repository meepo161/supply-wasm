import { apiClient, createIdempotencyKey } from '../../api/client';
import type { CursorPage } from '../../api/types';
import type {
  InventoryDto,
  IssueOrderDto,
  LowStockItemDto,
  ReceiptDto,
  ReceiptQcDto,
  ReservationDto,
  ReturnOrderDto,
  StockBalanceDto,
  StockMovementDto,
  StorageLocationDto,
  TransferDto,
  WarehouseDto,
  WriteOffDto,
  WriteOffLimitDto,
} from './wmsTypes';

export const wmsApi = {
  // Warehouses & Locations
  listWarehouses: () => apiClient.get<WarehouseDto[]>('/wms/warehouses'),
  createWarehouse: (body: { code: string; name: string; address?: string }) =>
    apiClient.post<WarehouseDto>('/wms/warehouses', body),
  listLocations: (warehouseId: string) =>
    apiClient.get<StorageLocationDto[]>(`/wms/warehouses/${warehouseId}/locations`),
  createLocation: (body: {
    warehouseId: string;
    code: string;
    name: string;
    kind: string;
    purpose: string;
  }) => apiClient.post<StorageLocationDto>('/wms/locations', body),

  // Stock, Movements & Low Stock
  listStock: (query: { warehouseId?: string; nomenclatureId?: string; locationId?: string }) =>
    apiClient.get<StockBalanceDto[]>('/wms/stock', { query }),
  listMovements: (query: {
    warehouseId?: string;
    type?: string;
    limit?: number;
    cursor?: string;
  }) => apiClient.get<CursorPage<StockMovementDto>>('/wms/movements', { query }),
  listLowStock: () => apiClient.get<LowStockItemDto[]>('/wms/reports/low-stock'),

  // Receipts & QC
  listReceipts: (query: { warehouseId?: string; status?: string; limit?: number; cursor?: string }) =>
    apiClient.get<CursorPage<ReceiptDto>>('/wms/receipts', { query }),
  postReceipt: (id: string, version: number, note?: string) =>
    apiClient.post<ReceiptDto>(
      `/wms/receipts/${id}/post`,
      { version, note },
      { idempotencyKey: createIdempotencyKey() },
    ),
  getReceiptQc: (id: string) => apiClient.get<ReceiptQcDto>(`/wms/receipts/${id}/qc`),
  inspectReceiptQc: (
    id: string,
    body: {
      version?: number;
      comment?: string;
      lines: { receiptLineId: string; acceptedQty: string; quarantineQty: string; defectQty: string; defectReason?: string }[];
    },
  ) => apiClient.post<ReceiptQcDto>(`/wms/receipts/${id}/qc`, body),

  // Reservations
  listReservations: (query: { warehouseId?: string; status?: string; limit?: number; cursor?: string }) =>
    apiClient.get<CursorPage<ReservationDto>>('/wms/reservations', { query }),
  releaseReservation: (id: string, version: number, reason?: string) =>
    apiClient.post<ReservationDto>(`/wms/reservations/${id}/release`, { version, reason }),

  // Transfers
  listTransfers: (query: { warehouseId?: string; status?: string; limit?: number; cursor?: string }) =>
    apiClient.get<CursorPage<TransferDto>>('/wms/transfers', { query }),
  receiveTransfer: (id: string, version: number, receivedQuantity?: string) =>
    apiClient.post<TransferDto>(
      `/wms/transfers/${id}/receive`,
      { version, receivedQuantity },
      { idempotencyKey: createIdempotencyKey() },
    ),
  cancelTransfer: (id: string, version: number, reason?: string) =>
    apiClient.post<TransferDto>(`/wms/transfers/${id}/cancel`, { version, reason }),

  // Issues & Returns
  listIssues: (query: { warehouseId?: string; status?: string; limit?: number; cursor?: string }) =>
    apiClient.get<CursorPage<IssueOrderDto>>('/wms/issues', { query }),
  listReturns: (query: { warehouseId?: string; status?: string; limit?: number; cursor?: string }) =>
    apiClient.get<CursorPage<ReturnOrderDto>>('/wms/returns', { query }),

  // Write-offs & Limits
  listWriteOffs: (query: { warehouseId?: string; status?: string; limit?: number; cursor?: string }) =>
    apiClient.get<CursorPage<WriteOffDto>>('/wms/write-offs', { query }),
  postWriteOff: (id: string, version: number) =>
    apiClient.post<WriteOffDto>(
      `/wms/write-offs/${id}/post`,
      { version },
      { idempotencyKey: createIdempotencyKey() },
    ),
  cancelWriteOff: (id: string, version: number, reason: string) =>
    apiClient.post<WriteOffDto>(`/wms/write-offs/${id}/cancel`, { version, reason }),
  getWriteOffLimit: (warehouseId: string) =>
    apiClient.get<WriteOffLimitDto>(`/wms/write-off-limit/${warehouseId}`),

  // Inventories
  listInventories: (query: { warehouseId?: string; status?: string; limit?: number; cursor?: string }) =>
    apiClient.get<CursorPage<InventoryDto>>('/wms/inventories', { query }),
  bookInventory: (id: string, version: number) =>
    apiClient.post<InventoryDto>(`/wms/inventories/${id}/book`, { version }),
  approveInventory: (id: string, version: number) =>
    apiClient.post<InventoryDto>(`/wms/inventories/${id}/approve`, { version }),
  postInventory: (id: string, version: number) =>
    apiClient.post<InventoryDto>(
      `/wms/inventories/${id}/post`,
      { version },
      { idempotencyKey: createIdempotencyKey() },
    ),
  pauseInventory: (id: string, version: number) =>
    apiClient.post<InventoryDto>(`/wms/inventories/${id}/pause`, { version }),
  resumeInventory: (id: string, version: number) =>
    apiClient.post<InventoryDto>(`/wms/inventories/${id}/resume`, { version }),
};
