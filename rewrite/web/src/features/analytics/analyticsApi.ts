import { apiClient, createIdempotencyKey } from '../../api/client';
import type {
  AnalyticsSummaryDto,
  CalendarEventDto,
  CsvImportResultDto,
  DepartmentQueueDto,
  ExportDomain,
  ImportBatchDto,
  SearchResponse,
} from './analyticsTypes';

export const analyticsApi = {
  // F001
  summary(signal?: AbortSignal): Promise<AnalyticsSummaryDto> {
    return apiClient.get<AnalyticsSummaryDto>('/analytics/summary', { signal });
  },

  // F002
  calendar(signal?: AbortSignal): Promise<CalendarEventDto[]> {
    return apiClient.get<CalendarEventDto[]>('/analytics/calendar', { signal });
  },

  // F003
  async exportCsv(domain: ExportDomain): Promise<string> {
    const response = await fetch(`/api/v1/analytics/export/${encodeURIComponent(domain)}.csv`, {
      method: 'GET',
      credentials: 'include',
    });
    if (!response.ok) {
      throw new Error(`Ошибка экспорта CSV (${response.status})`);
    }
    return response.text();
  },

  // F165
  productionOrderPrintUrl(orderId: number): string {
    return `/api/v1/analytics/print/production-order/${encodeURIComponent(String(orderId))}`;
  },

  // F166
  importNomenclature(csvContent: string, idempotencyKey?: string): Promise<CsvImportResultDto> {
    return apiClient.post<CsvImportResultDto>(
      '/analytics/import/nomenclature',
      { csvContent },
      { idempotencyKey: idempotencyKey ?? createIdempotencyKey() },
    );
  },

  listImportBatches(domain?: string, signal?: AbortSignal): Promise<ImportBatchDto[]> {
    return apiClient.get<ImportBatchDto[]>('/analytics/import/batches', {
      signal,
      query: { domain: domain || undefined },
    });
  },

  // F167
  executiveQueues(signal?: AbortSignal): Promise<DepartmentQueueDto[]> {
    return apiClient.get<DepartmentQueueDto[]>('/analytics/executive-queues', { signal });
  },

  // F292
  search(query: string, limit = 10, signal?: AbortSignal): Promise<SearchResponse> {
    return apiClient.get<SearchResponse>('/search', {
      signal,
      query: { q: query, limit },
    });
  },
};
