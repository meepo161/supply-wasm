import { apiClient, createIdempotencyKey } from '../../api/client';
import type {
  DeliveryDto,
  DemandDto,
  PageResult,
  ProcurementPlanItemDto,
  PurchaseOrderDto,
  SupplierClaimDto,
  SupplierInvoiceDto,
} from './procurementTypes';

export const procurementApi = {
  listDemands(status?: string, search?: string, signal?: AbortSignal): Promise<PageResult<DemandDto>> {
    return apiClient.get<PageResult<DemandDto>>('/demands', {
      signal,
      query: { status: status || undefined, search: search || undefined, limit: 50 },
    });
  },

  submitDemand(id: string, version: string): Promise<DemandDto> {
    return apiClient.post<DemandDto>(`/demands/${encodeURIComponent(id)}/submit`, { version });
  },

  approveDemand(id: string, version: string): Promise<DemandDto> {
    return apiClient.post<DemandDto>(`/demands/${encodeURIComponent(id)}/approve`, { version });
  },

  getProcurementPlan(projectId?: string, signal?: AbortSignal): Promise<ProcurementPlanItemDto[]> {
    return apiClient.get<ProcurementPlanItemDto[]>('/procurement/plan', {
      signal,
      query: { projectId: projectId || undefined },
    });
  },

  listPurchaseOrders(status?: string, signal?: AbortSignal): Promise<PageResult<PurchaseOrderDto>> {
    return apiClient.get<PageResult<PurchaseOrderDto>>('/purchase-orders', {
      signal,
      query: { status: status || undefined, limit: 50 },
    });
  },

  approvePurchaseOrder(id: string, version: string): Promise<PurchaseOrderDto> {
    return apiClient.post<PurchaseOrderDto>(`/purchase-orders/${encodeURIComponent(id)}/approve`, { version });
  },

  sendPurchaseOrder(id: string, version: string): Promise<PurchaseOrderDto> {
    return apiClient.post<PurchaseOrderDto>(`/purchase-orders/${encodeURIComponent(id)}/send`, { version });
  },

  listDeliveries(purchaseOrderId?: string, signal?: AbortSignal): Promise<DeliveryDto[]> {
    return apiClient.get<DeliveryDto[]>('/purchase-deliveries', {
      signal,
      query: { purchaseOrderId: purchaseOrderId || undefined },
    });
  },

  listInvoices(status?: string, signal?: AbortSignal): Promise<SupplierInvoiceDto[]> {
    return apiClient.get<SupplierInvoiceDto[]>('/supplier-invoices', {
      signal,
      query: { status: status || undefined },
    });
  },

  listClaims(status?: string, signal?: AbortSignal): Promise<SupplierClaimDto[]> {
    return apiClient.get<SupplierClaimDto[]>('/supplier-claims', {
      signal,
      query: { status: status || undefined },
    });
  },

  createClaim(payload: {
    supplierId: string;
    purchaseOrderId?: string;
    claimType: string;
    title: string;
    description: string;
    claimedAmount?: string;
  }): Promise<SupplierClaimDto> {
    return apiClient.post<SupplierClaimDto>('/supplier-claims', payload, {
      idempotencyKey: createIdempotencyKey(),
    });
  },

  transitionClaim(id: string, version: string, toStatus: string, comment?: string): Promise<SupplierClaimDto> {
    return apiClient.post<SupplierClaimDto>(`/supplier-claims/${encodeURIComponent(id)}/transition`, {
      version,
      toStatus,
      comment,
    });
  },
};
