import { apiClient, createIdempotencyKey } from '../../api/client';
import type {
  ApprovalAssigneeRequest,
  ApprovalRouteDto,
  ApprovalTemplateDto,
  CancelApprovalRouteRequest,
  CreateApprovalTemplateRequest,
  CreateDelegationRequest,
  DelegationDto,
  StartApprovalRouteRequest,
  SubmitApprovalDecisionRequest,
} from './approvalTypes';

export const approvalApi = {
  // F006
  createTemplate(request: CreateApprovalTemplateRequest): Promise<ApprovalTemplateDto> {
    return apiClient.post<ApprovalTemplateDto>('/approvals/templates', request);
  },

  // F007
  listTemplates(targetType?: string, signal?: AbortSignal): Promise<ApprovalTemplateDto[]> {
    return apiClient.get<ApprovalTemplateDto[]>('/approvals/templates', {
      signal,
      query: { targetType: targetType || undefined },
    });
  },

  // F008
  getTemplate(id: string, signal?: AbortSignal): Promise<ApprovalTemplateDto> {
    return apiClient.get<ApprovalTemplateDto>(`/approvals/templates/${id}`, { signal });
  },

  // F009
  startRoute(request: StartApprovalRouteRequest, idempotencyKey?: string): Promise<ApprovalRouteDto> {
    return apiClient.post<ApprovalRouteDto>('/approvals/routes', request, {
      idempotencyKey: idempotencyKey ?? createIdempotencyKey(),
    });
  },

  // F010
  listRoutesForTarget(targetType: string, targetId: string, signal?: AbortSignal): Promise<ApprovalRouteDto[]> {
    return apiClient.get<ApprovalRouteDto[]>('/approvals/routes', {
      signal,
      query: { targetType, targetId },
    });
  },

  // F011
  myQueue(signal?: AbortSignal): Promise<ApprovalRouteDto[]> {
    return apiClient.get<ApprovalRouteDto[]>('/approvals/my-queue', { signal });
  },

  // F012
  getRoute(id: string, signal?: AbortSignal): Promise<ApprovalRouteDto> {
    return apiClient.get<ApprovalRouteDto>(`/approvals/routes/${id}`, { signal });
  },

  // F013
  submitDecision(routeId: string, request: SubmitApprovalDecisionRequest): Promise<ApprovalRouteDto> {
    return apiClient.post<ApprovalRouteDto>(`/approvals/routes/${routeId}/decisions`, request);
  },

  // F014
  cancelRoute(routeId: string, request: CancelApprovalRouteRequest): Promise<ApprovalRouteDto> {
    return apiClient.post<ApprovalRouteDto>(`/approvals/routes/${routeId}/cancel`, request);
  },

  // F015
  addAssignee(routeId: string, stageId: string, request: ApprovalAssigneeRequest): Promise<ApprovalRouteDto> {
    return apiClient.post<ApprovalRouteDto>(
      `/approvals/routes/${routeId}/stages/${stageId}/assignees`,
      request,
    );
  },

  // F016
  removeAssignee(routeId: string, stageId: string, assigneeId: string): Promise<ApprovalRouteDto> {
    return apiClient.delete<ApprovalRouteDto>(
      `/approvals/routes/${routeId}/stages/${stageId}/assignees/${assigneeId}`,
    );
  },

  // F160
  listDelegations(signal?: AbortSignal): Promise<DelegationDto[]> {
    return apiClient.get<DelegationDto[]>('/delegations', { signal });
  },

  // F161
  createDelegation(request: CreateDelegationRequest): Promise<DelegationDto> {
    return apiClient.post<DelegationDto>('/delegations', request);
  },

  // F162
  revokeDelegation(id: string): Promise<{ revoked: boolean }> {
    return apiClient.post<{ revoked: boolean }>(`/delegations/${id}/revoke`);
  },
};
