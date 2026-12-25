import { apiClient, createIdempotencyKey } from '../../api/client';
import type { CursorPage } from '../../api/types';
import type {
  BomExplodeReportDto,
  BomLineDto,
  BomRevisionDto,
  NonconformityDto,
  NonconformitySeverity,
  NonconformityStatus,
  ProductInstanceDetailDto,
  ProductInstanceDto,
  ProductModelDto,
  ProductionOrderDto,
  ProductionOrderMaterialDto,
} from './productionTypes';

export const productionApi = {
  // ---------- BOM ----------
  listModels(search?: string, signal?: AbortSignal): Promise<CursorPage<ProductModelDto>> {
    return apiClient.get<CursorPage<ProductModelDto>>('/bom/models', {
      signal,
      query: { search: search || undefined, limit: 50 },
    });
  },
  createModel(body: { code: string; name: string; description?: string; nomenclatureId?: string }): Promise<ProductModelDto> {
    return apiClient.post<ProductModelDto>('/bom/models', body);
  },
  listRevisions(modelId: string, signal?: AbortSignal): Promise<BomRevisionDto[]> {
    return apiClient.get<BomRevisionDto[]>(`/bom/models/${modelId}/revisions`, { signal });
  },
  createRevision(modelId: string, body: { revisionNumber: string; name: string }): Promise<BomRevisionDto> {
    return apiClient.post<BomRevisionDto>(`/bom/models/${modelId}/revisions`, body);
  },
  approveRevision(revisionId: string, version: string): Promise<BomRevisionDto> {
    return apiClient.post<BomRevisionDto>(`/bom/revisions/${revisionId}/approve`, { version });
  },
  activateRevision(revisionId: string, version: string): Promise<BomRevisionDto> {
    return apiClient.post<BomRevisionDto>(`/bom/revisions/${revisionId}/activate`, { version });
  },
  listLines(revisionId: string, signal?: AbortSignal): Promise<BomLineDto[]> {
    return apiClient.get<BomLineDto[]>(`/bom/revisions/${revisionId}/lines`, { signal });
  },
  explodeRevision(revisionId: string, quantity: string): Promise<BomExplodeReportDto> {
    return apiClient.post<BomExplodeReportDto>(`/bom/revisions/${revisionId}/explode`, { quantity });
  },

  // ---------- Production Orders ----------
  listOrders(params: { status?: string; projectId?: string } = {}, signal?: AbortSignal): Promise<CursorPage<ProductionOrderDto>> {
    return apiClient.get<CursorPage<ProductionOrderDto>>('/production/orders', {
      signal,
      query: { status: params.status || undefined, projectId: params.projectId || undefined, limit: 50 },
    });
  },
  getOrder(orderId: string, signal?: AbortSignal): Promise<ProductionOrderDto> {
    return apiClient.get<ProductionOrderDto>(`/production/orders/${orderId}`, { signal });
  },
  createOrder(body: {
    projectId: string;
    productModelId: string;
    bomRevisionId: string;
    plannedQuantity: number;
    responsibleId: string;
    notes?: string;
  }): Promise<ProductionOrderDto> {
    return apiClient.post<ProductionOrderDto>('/production/orders', body, {
      idempotencyKey: createIdempotencyKey(),
    });
  },
  orderAction(orderId: string, action: 'plan' | 'start' | 'hold' | 'resume' | 'close', version: string): Promise<ProductionOrderDto> {
    return apiClient.post<ProductionOrderDto>(`/production/orders/${orderId}/${action}`, { version });
  },
  cancelOrder(orderId: string, version: string, reason: string): Promise<ProductionOrderDto> {
    return apiClient.post<ProductionOrderDto>(`/production/orders/${orderId}/cancel`, { version, reason });
  },
  completeOrder(orderId: string, version: string, actualQuantity: number, serialNumbers: string[]): Promise<ProductionOrderDto> {
    return apiClient.post<ProductionOrderDto>(`/production/orders/${orderId}/complete`, {
      version,
      actualQuantity,
      serialNumbers,
    });
  },
  stageAction(orderId: string, stageId: string, action: 'start' | 'complete' | 'skip'): Promise<ProductionOrderDto> {
    return apiClient.post<ProductionOrderDto>(`/production/orders/${orderId}/stages/${stageId}/${action}`, {});
  },

  // ---------- Materials ----------
  listMaterials(orderId: string, signal?: AbortSignal): Promise<ProductionOrderMaterialDto[]> {
    return apiClient.get<ProductionOrderMaterialDto[]>(`/production/orders/${orderId}/materials`, { signal });
  },
  initMaterialsFromBom(orderId: string): Promise<ProductionOrderMaterialDto[]> {
    return apiClient.post<ProductionOrderMaterialDto[]>(`/production/orders/${orderId}/materials/init-from-bom`, {});
  },

  // ---------- Instances & Shipment ----------
  listInstances(orderId: string, signal?: AbortSignal): Promise<ProductInstanceDto[]> {
    return apiClient.get<ProductInstanceDto[]>(`/production/orders/${orderId}/instances`, { signal });
  },
  getInstanceDetail(instanceId: string, signal?: AbortSignal): Promise<ProductInstanceDetailDto> {
    return apiClient.get<ProductInstanceDetailDto>(`/production/instances/${instanceId}`, { signal });
  },
  recordTest(instanceId: string, body: { testName: string; result: 'GOOD' | 'NOT_GOOD'; notes?: string }): Promise<ProductInstanceDetailDto> {
    return apiClient.post<ProductInstanceDetailDto>(`/production/instances/${instanceId}/tests`, body);
  },
  recordRemark(
    instanceId: string,
    body: { title: string; severity: 'INFO' | 'MINOR' | 'MAJOR' | 'CRITICAL' | 'BLOCKER'; blocking: boolean; description?: string },
  ): Promise<ProductInstanceDetailDto> {
    return apiClient.post<ProductInstanceDetailDto>(`/production/instances/${instanceId}/remarks`, body);
  },
  resolveRemark(instanceId: string, remarkId: string, resolutionNote?: string): Promise<ProductInstanceDetailDto> {
    return apiClient.post<ProductInstanceDetailDto>(`/production/instances/${instanceId}/remarks/${remarkId}/resolve`, {
      resolutionNote,
    });
  },
  acceptInstance(instanceId: string): Promise<ProductInstanceDetailDto> {
    return apiClient.post<ProductInstanceDetailDto>(`/production/instances/${instanceId}/accept`, {});
  },
  shipInstance(instanceId: string, note?: string): Promise<ProductInstanceDetailDto> {
    return apiClient.post<ProductInstanceDetailDto>(`/production/instances/${instanceId}/ship`, { note });
  },

  // ---------- Nonconformities ----------
  listNonconformities(signal?: AbortSignal): Promise<NonconformityDto[]> {
    return apiClient.get<NonconformityDto[]>('/production/nonconformities', { signal });
  },
  createNonconformity(body: {
    objectType: string;
    objectId: string;
    title: string;
    severity: NonconformitySeverity;
    description?: string;
  }): Promise<NonconformityDto> {
    return apiClient.post<NonconformityDto>('/production/nonconformities', body);
  },
  transitionNonconformity(id: string, version: string, toStatus: NonconformityStatus, note?: string): Promise<NonconformityDto> {
    return apiClient.post<NonconformityDto>(`/production/nonconformities/${id}/transition`, { version, toStatus, note });
  },
};
