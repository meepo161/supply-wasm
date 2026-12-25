import { ApiError, apiClient, createIdempotencyKey } from '../../api/client';
import type { CursorPage } from '../../api/types';
import type {
  CreateDocumentLinkRequest,
  CreateDocumentRequest,
  CreateDocumentTemplateRequest,
  DocumentDownloadLogDto,
  DocumentDto,
  DocumentLinkDto,
  DocumentListParams,
  DocumentTemplateDto,
  DocumentVersionDto,
  DocumentVersionHistoryDto,
  UpdateDocumentRequest,
  VersionTransitionRequest,
} from './dmsTypes';

function readCsrfCookie(): string | null {
  if (typeof document === 'undefined' || !document.cookie) return null;
  for (const part of document.cookie.split(';')) {
    const trimmed = part.trim();
    if (trimmed.startsWith('erp_csrf=')) {
      return decodeURIComponent(trimmed.slice('erp_csrf='.length));
    }
  }
  return null;
}

export const dmsApi = {
  listDocuments(params: DocumentListParams = {}, signal?: AbortSignal): Promise<CursorPage<DocumentDto>> {
    return apiClient.get<CursorPage<DocumentDto>>('/documents', {
      signal,
      query: {
        status: params.status,
        docType: params.docType,
        confidentiality: params.confidentiality,
        search: params.search,
        sort: params.sort ?? '-createdAt',
        cursor: params.cursor ?? undefined,
        limit: params.limit ?? 50,
      },
    });
  },

  getDocument(id: string, signal?: AbortSignal): Promise<DocumentDto> {
    return apiClient.get<DocumentDto>(`/documents/${id}`, { signal });
  },

  createDocument(request: CreateDocumentRequest, idempotencyKey?: string): Promise<DocumentDto> {
    return apiClient.post<DocumentDto>('/documents', request, {
      idempotencyKey: idempotencyKey ?? createIdempotencyKey(),
    });
  },

  updateDocument(id: string, request: UpdateDocumentRequest): Promise<DocumentDto> {
    return apiClient.post<DocumentDto>(`/documents/${id}/update`, request);
  },

  async uploadVersion(
    documentId: string,
    file: File,
    changeReason?: string,
  ): Promise<DocumentVersionDto> {
    const formData = new FormData();
    formData.append('file', file);
    if (changeReason && changeReason.trim().length > 0) {
      formData.append('changeReason', changeReason.trim());
    }

    const headers: Record<string, string> = {};
    const csrf = readCsrfCookie();
    if (csrf) {
      headers['X-CSRF-Token'] = csrf;
    }

    const response = await fetch(`/api/v1/documents/${documentId}/versions`, {
      method: 'POST',
      credentials: 'include',
      headers,
      body: formData,
    });

    const json = await response.json().catch(() => null);
    if (!response.ok || !json || json.success === false) {
      throw new ApiError({
        status: response.status,
        code: json?.error?.code ?? 'UPLOAD_ERROR',
        message: json?.error?.message ?? 'Не удалось загрузить файл версии',
        details: json?.error?.details,
        traceId: json?.traceId,
      });
    }
    return json.data as DocumentVersionDto;
  },

  approveVersion(
    documentId: string,
    versionId: string,
    request: VersionTransitionRequest,
  ): Promise<DocumentVersionDto> {
    return apiClient.post<DocumentVersionDto>(
      `/documents/${documentId}/versions/${versionId}/approve`,
      request,
    );
  },

  activateVersion(
    documentId: string,
    versionId: string,
    request: VersionTransitionRequest,
  ): Promise<DocumentVersionDto> {
    return apiClient.post<DocumentVersionDto>(
      `/documents/${documentId}/versions/${versionId}/activate`,
      request,
    );
  },

  cancelVersion(
    documentId: string,
    versionId: string,
    request: VersionTransitionRequest,
  ): Promise<DocumentVersionDto> {
    return apiClient.post<DocumentVersionDto>(
      `/documents/${documentId}/versions/${versionId}/cancel`,
      request,
    );
  },

  addLink(documentId: string, request: CreateDocumentLinkRequest): Promise<DocumentLinkDto> {
    return apiClient.post<DocumentLinkDto>(`/documents/${documentId}/links`, request);
  },

  removeLink(documentId: string, linkId: string): Promise<DocumentLinkDto> {
    return apiClient.delete<DocumentLinkDto>(`/documents/${documentId}/links/${linkId}`);
  },

  getVersionHistory(documentId: string, versionId: string): Promise<DocumentVersionHistoryDto[]> {
    return apiClient.get<DocumentVersionHistoryDto[]>(
      `/documents/${documentId}/versions/${versionId}/history`,
    );
  },

  getDownloadLog(documentId: string): Promise<DocumentDownloadLogDto[]> {
    return apiClient.get<DocumentDownloadLogDto[]>(`/documents/${documentId}/downloads`);
  },

  getDownloadUrl(versionId: string): string {
    return `/api/v1/document-versions/${versionId}/download`;
  },

  listTemplates(signal?: AbortSignal): Promise<DocumentTemplateDto[]> {
    return apiClient.get<DocumentTemplateDto[]>('/document-templates', { signal });
  },

  createTemplate(request: CreateDocumentTemplateRequest): Promise<DocumentTemplateDto> {
    return apiClient.post<DocumentTemplateDto>('/document-templates', request);
  },
};
