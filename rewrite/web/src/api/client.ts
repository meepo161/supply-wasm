import type { ApiEnvelope, ApiErrorBody, CursorPage, ListQueryParams } from './types';

export class ApiError extends Error {
  readonly status: number;
  readonly code: string;
  readonly details?: Record<string, unknown>;
  readonly traceId?: string;
  readonly retryAfterSeconds?: number;

  constructor(params: {
    status: number;
    code: string;
    message: string;
    details?: Record<string, unknown>;
    traceId?: string;
    retryAfterSeconds?: number;
  }) {
    super(params.message);
    this.name = 'ApiError';
    this.status = params.status;
    this.code = params.code;
    this.details = params.details;
    this.traceId = params.traceId;
    this.retryAfterSeconds = params.retryAfterSeconds;
  }

  get isUnauthorized(): boolean {
    return this.status === 401;
  }

  get isForbidden(): boolean {
    return this.status === 403;
  }

  get isNotFound(): boolean {
    return this.status === 404;
  }

  get isConflict(): boolean {
    return this.status === 409;
  }
}

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  body?: unknown;
  query?: Record<string, string | number | boolean | null | undefined>;
  signal?: AbortSignal;
  idempotencyKey?: string;
  headers?: Record<string, string>;
  skipAuthHandler?: boolean;
}

export interface ApiClientConfig {
  baseUrl?: string;
  csrfCookieName?: string;
  csrfHeaderName?: string;
  onUnauthorized?: (error: ApiError) => void;
  getCsrfToken?: () => string | null;
}

function readCookie(name: string): string | null {
  if (typeof document === 'undefined' || !document.cookie) {
    return null;
  }
  const encodedName = encodeURIComponent(name);
  const parts = document.cookie.split(';');
  for (const part of parts) {
    const trimmed = part.trim();
    if (trimmed.startsWith(`${encodedName}=`)) {
      return decodeURIComponent(trimmed.slice(encodedName.length + 1));
    }
    if (trimmed.startsWith(`${name}=`)) {
      return decodeURIComponent(trimmed.slice(name.length + 1));
    }
  }
  return null;
}

function buildUrl(
  baseUrl: string,
  path: string,
  query?: Record<string, string | number | boolean | null | undefined>,
): string {
  const normalizedBase = baseUrl.endsWith('/') ? baseUrl.slice(0, -1) : baseUrl;
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  const full = `${normalizedBase}${normalizedPath}`;
  if (!query) return full;

  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(query)) {
    if (value !== undefined && value !== null && value !== '') {
      params.set(key, String(value));
    }
  }
  const qs = params.toString();
  return qs ? `${full}?${qs}` : full;
}

function parseRetryAfter(headerValue: string | null): number | undefined {
  if (!headerValue) return undefined;
  const num = Number(headerValue);
  if (Number.isFinite(num) && num >= 0) {
    return num;
  }
  return undefined;
}

function isMutatingMethod(method: string): boolean {
  return method === 'POST' || method === 'PUT' || method === 'PATCH' || method === 'DELETE';
}

function defaultErrorMessage(status: number): string {
  switch (status) {
    case 400:
      return 'Проверьте корректность введённых данных';
    case 401:
      return 'Сессия истекла или требуется вход';
    case 403:
      return 'Недостаточно прав для выполнения действия';
    case 404:
      return 'Объект не найден или недоступен';
    case 409:
      return 'Конфликт состояния или версии документа';
    case 413:
      return 'Размер запроса превышает допустимый предел';
    case 415:
      return 'Неподдерживаемый формат данных';
    case 429:
      return 'Слишком много запросов. Повторите попытку позже';
    case 503:
      return 'Сервис временно недоступен';
    default:
      return status >= 500 ? 'Внутренняя ошибка сервера' : 'Ошибка выполнения запроса';
  }
}

export function createIdempotencyKey(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  // RFC 4122 v4 fallback for environments without crypto.randomUUID
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

export class ApiClient {
  private readonly baseUrl: string;
  private readonly csrfCookieName: string;
  private readonly csrfHeaderName: string;
  private readonly customGetCsrfToken?: () => string | null;
  private unauthorizedHandler?: (error: ApiError) => void;

  constructor(config: ApiClientConfig = {}) {
    this.baseUrl = config.baseUrl ?? '/api/v1';
    this.csrfCookieName = config.csrfCookieName ?? 'erp_csrf';
    this.csrfHeaderName = config.csrfHeaderName ?? 'X-CSRF-Token';
    this.customGetCsrfToken = config.getCsrfToken;
    this.unauthorizedHandler = config.onUnauthorized;
  }

  setUnauthorizedHandler(handler?: (error: ApiError) => void): void {
    this.unauthorizedHandler = handler;
  }

  private resolveCsrfToken(): string | null {
    if (this.customGetCsrfToken) {
      return this.customGetCsrfToken();
    }
    return readCookie(this.csrfCookieName);
  }

  async request<T>(path: string, options: RequestOptions = {}): Promise<T> {
    const method = options.method ?? 'GET';
    const url = buildUrl(this.baseUrl, path, options.query);
    const headers: Record<string, string> = {
      Accept: 'application/json',
      ...options.headers,
    };

    let body: BodyInit | undefined;
    if (options.body !== undefined) {
      if (options.body instanceof FormData) {
        body = options.body;
      } else {
        headers['Content-Type'] = 'application/json';
        body = JSON.stringify(options.body);
      }
    }

    if (isMutatingMethod(method)) {
      const csrf = this.resolveCsrfToken();
      if (csrf && !headers[this.csrfHeaderName]) {
        headers[this.csrfHeaderName] = csrf;
      }
      if (options.idempotencyKey) {
        headers['Idempotency-Key'] = options.idempotencyKey;
      }
    }

    let response: Response;
    try {
      response = await fetch(url, {
        method,
        headers,
        body,
        credentials: 'include',
        signal: options.signal,
      });
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') {
        throw err;
      }
      throw new ApiError({
        status: 0,
        code: 'NETWORK_ERROR',
        message: 'Не удалось связаться с сервером. Проверьте подключение.',
      });
    }

    const retryAfterSeconds = parseRetryAfter(response.headers.get('Retry-After'));

    if (response.status === 204) {
      return undefined as T;
    }

    const contentType = response.headers.get('Content-Type') ?? '';
    const isJson = contentType.includes('application/json');

    if (!isJson) {
      if (!response.ok) {
        const apiError = new ApiError({
          status: response.status,
          code: `HTTP_${response.status}`,
          message: defaultErrorMessage(response.status),
          retryAfterSeconds,
        });
        if (apiError.isUnauthorized && !options.skipAuthHandler) {
          this.unauthorizedHandler?.(apiError);
        }
        throw apiError;
      }
      return undefined as T;
    }

    const text = await response.text();
    if (!text) {
      if (!response.ok) {
        const apiError = new ApiError({
          status: response.status,
          code: `HTTP_${response.status}`,
          message: defaultErrorMessage(response.status),
          retryAfterSeconds,
        });
        if (apiError.isUnauthorized && !options.skipAuthHandler) {
          this.unauthorizedHandler?.(apiError);
        }
        throw apiError;
      }
      return undefined as T;
    }

    let payload: unknown;
    try {
      payload = JSON.parse(text);
    } catch {
      throw new ApiError({
        status: response.status,
        code: 'INVALID_JSON',
        message: 'Сервер вернул некорректный ответ',
        retryAfterSeconds,
      });
    }

    if (isApiEnvelope<T>(payload)) {
      if (payload.success) {
        return payload.data;
      }
      const errBody: ApiErrorBody = payload.error;
      const apiError = new ApiError({
        status: response.status,
        code: errBody?.code || `HTTP_${response.status}`,
        message: errBody?.message || defaultErrorMessage(response.status),
        details: errBody?.details,
        traceId: payload.traceId,
        retryAfterSeconds,
      });
      if (apiError.isUnauthorized && !options.skipAuthHandler) {
        this.unauthorizedHandler?.(apiError);
      }
      throw apiError;
    }

    if (!response.ok) {
      const apiError = new ApiError({
        status: response.status,
        code: `HTTP_${response.status}`,
        message: defaultErrorMessage(response.status),
        retryAfterSeconds,
      });
      if (apiError.isUnauthorized && !options.skipAuthHandler) {
        this.unauthorizedHandler?.(apiError);
      }
      throw apiError;
    }

    // Fallback for bare JSON payload if returned without envelope
    return payload as T;
  }

  get<T>(path: string, options: Omit<RequestOptions, 'method' | 'body'> = {}): Promise<T> {
    return this.request<T>(path, { ...options, method: 'GET' });
  }

  getList<T>(
    path: string,
    query: ListQueryParams = {},
    options: Omit<RequestOptions, 'method' | 'body' | 'query'> = {},
  ): Promise<CursorPage<T>> {
    return this.request<CursorPage<T>>(path, { ...options, method: 'GET', query });
  }

  post<T>(
    path: string,
    body?: unknown,
    options: Omit<RequestOptions, 'method' | 'body'> = {},
  ): Promise<T> {
    return this.request<T>(path, { ...options, method: 'POST', body });
  }

  put<T>(
    path: string,
    body?: unknown,
    options: Omit<RequestOptions, 'method' | 'body'> = {},
  ): Promise<T> {
    return this.request<T>(path, { ...options, method: 'PUT', body });
  }

  patch<T>(
    path: string,
    body?: unknown,
    options: Omit<RequestOptions, 'method' | 'body'> = {},
  ): Promise<T> {
    return this.request<T>(path, { ...options, method: 'PATCH', body });
  }

  delete<T>(path: string, options: Omit<RequestOptions, 'method' | 'body'> = {}): Promise<T> {
    return this.request<T>(path, { ...options, method: 'DELETE' });
  }
}

function isApiEnvelope<T>(value: unknown): value is ApiEnvelope<T> {
  return (
    typeof value === 'object' &&
    value !== null &&
    'success' in value &&
    typeof (value as { success: unknown }).success === 'boolean'
  );
}

export const apiClient = new ApiClient({ baseUrl: '/api/v1' });
