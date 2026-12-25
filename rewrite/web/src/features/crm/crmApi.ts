import { apiClient } from '../../api/client';

export interface PageResponse<T> {
  items: T[];
  nextCursor: string | null;
}

export type CounterpartyKind = 'CUSTOMER' | 'PARTNER' | 'SUPPLIER' | 'OTHER';

export interface CounterpartyContactDto {
  id: string;
  counterpartyId: string;
  fullName: string;
  position?: string | null;
  email?: string | null;
  phone?: string | null;
  isPrimary: boolean;
  notes?: string | null;
}

export interface CounterpartyDto {
  id: string;
  name: string;
  kind: CounterpartyKind;
  inn?: string | null;
  kpp?: string | null;
  ogrn?: string | null;
  email?: string | null;
  phone?: string | null;
  address?: string | null;
  notes?: string | null;
  archived: boolean;
  createdBy: string;
  createdAt?: string | null;
  updatedAt?: string | null;
  version: number;
  contacts: CounterpartyContactDto[];
}

export interface CreateCounterpartyRequest {
  name: string;
  kind: CounterpartyKind;
  inn?: string | null;
  kpp?: string | null;
  ogrn?: string | null;
  email?: string | null;
  phone?: string | null;
  address?: string | null;
  notes?: string | null;
}

export interface UpdateCounterpartyRequest extends CreateCounterpartyRequest {
  archived: boolean;
  version: number;
}

export interface CreateCounterpartyContactRequest {
  fullName: string;
  position?: string | null;
  email?: string | null;
  phone?: string | null;
  isPrimary: boolean;
  notes?: string | null;
}

export interface ListCounterpartiesParams {
  kind?: CounterpartyKind | '';
  search?: string;
  archived?: boolean;
  limit?: number;
  cursor?: string | null;
}

export const crmApi = {
  listCounterparties: (params: ListCounterpartiesParams = {}, signal?: AbortSignal) =>
    apiClient.get<PageResponse<CounterpartyDto>>('/crm/counterparties', {
      query: {
        kind: params.kind || undefined,
        search: params.search?.trim() || undefined,
        archived: params.archived,
        limit: params.limit ?? 50,
        cursor: params.cursor || undefined,
      },
      signal,
    }),

  getCounterparty: (id: string, signal?: AbortSignal) =>
    apiClient.get<CounterpartyDto>(`/crm/counterparties/${encodeURIComponent(id)}`, { signal }),

  createCounterparty: (body: CreateCounterpartyRequest) =>
    apiClient.post<CounterpartyDto>('/crm/counterparties', body),

  updateCounterparty: (id: string, body: UpdateCounterpartyRequest) =>
    apiClient.put<CounterpartyDto>(`/crm/counterparties/${encodeURIComponent(id)}`, body),

  listContacts: (id: string, signal?: AbortSignal) =>
    apiClient.get<CounterpartyContactDto[]>(
      `/crm/counterparties/${encodeURIComponent(id)}/contacts`,
      { signal },
    ),

  addContact: (id: string, body: CreateCounterpartyContactRequest) =>
    apiClient.post<CounterpartyContactDto>(
      `/crm/counterparties/${encodeURIComponent(id)}/contacts`,
      body,
    ),
};
