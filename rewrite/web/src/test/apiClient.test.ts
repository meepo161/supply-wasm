import { describe, expect, it, vi } from 'vitest';
import { ApiClient, ApiError } from '../api/client';

function mockJsonResponse(body: unknown, status = 200, headers: Record<string, string> = {}) {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      'Content-Type': 'application/json',
      ...headers,
    },
  });
}

describe('ApiClient v1', () => {
  it('распаковывает успешный конверт single-ответа', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      mockJsonResponse({ success: true, data: { id: '42', name: 'Болт М6' } }),
    );
    const client = new ApiClient({ baseUrl: '/api/v1' });

    const data = await client.get<{ id: string; name: string }>('/wms/nomenclature/42');
    expect(data).toEqual({ id: '42', name: 'Болт М6' });
    expect(fetchSpy).toHaveBeenCalledWith(
      '/api/v1/wms/nomenclature/42',
      expect.objectContaining({ method: 'GET', credentials: 'include' }),
    );
  });

  it('распаковывает пустой список с cursor', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      mockJsonResponse({ success: true, data: { items: [], nextCursor: null } }),
    );
    const client = new ApiClient({ baseUrl: '/api/v1' });

    const page = await client.getList('/wms/transfers', {
      warehouseId: '12',
      limit: 50,
      sort: '-id',
    });
    expect(page).toEqual({ items: [], nextCursor: null });
    expect(globalThis.fetch).toHaveBeenCalledWith(
      '/api/v1/wms/transfers?warehouseId=12&limit=50&sort=-id',
      expect.any(Object),
    );
  });

  it('передаёт CSRF-заголовок и Idempotency-Key для изменяющих команд', async () => {
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      mockJsonResponse({ success: true, data: { ok: true } }, 201),
    );
    const client = new ApiClient({
      baseUrl: '/api/v1',
      getCsrfToken: () => 'csrf-test-token',
    });

    await client.post('/wms/issues', { qty: '5' }, { idempotencyKey: 'uuid-1234' });

    const callInit = fetchSpy.mock.calls[0][1] as RequestInit;
    const headers = callInit.headers as Record<string, string>;
    expect(headers['X-CSRF-Token']).toBe('csrf-test-token');
    expect(headers['Idempotency-Key']).toBe('uuid-1234');
    expect(headers['Content-Type']).toBe('application/json');
  });

  it('преобразует ошибку VERSION_CONFLICT в ApiError с traceId и деталями', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      mockJsonResponse(
        {
          success: false,
          error: {
            code: 'VERSION_CONFLICT',
            message: 'Документ изменён',
            details: { version: '8' },
          },
          traceId: 'trace-abc',
        },
        409,
      ),
    );
    const client = new ApiClient({ baseUrl: '/api/v1' });

    await expect(client.patch('/wms/issues/1', { version: '7' })).rejects.toMatchObject({
      name: 'ApiError',
      status: 409,
      code: 'VERSION_CONFLICT',
      message: 'Документ изменён',
      details: { version: '8' },
      traceId: 'trace-abc',
    });
  });

  it('вызывает onUnauthorized при 401 и парсит Retry-After при 429', async () => {
    const onUnauthorized = vi.fn();
    const client = new ApiClient({ baseUrl: '/api/v1', onUnauthorized });

    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      mockJsonResponse(
        { success: false, error: { code: 'UNAUTHORIZED', message: 'Требуется вход' } },
        401,
      ),
    );

    await expect(client.get('/auth/me')).rejects.toBeInstanceOf(ApiError);
    expect(onUnauthorized).toHaveBeenCalledTimes(1);

    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      mockJsonResponse(
        { success: false, error: { code: 'RATE_LIMITED', message: 'Лимит' } },
        429,
        { 'Retry-After': '10' },
      ),
    );

    await expect(client.get('/wms/stock')).rejects.toMatchObject({
      status: 429,
      retryAfterSeconds: 10,
    });
  });
});
