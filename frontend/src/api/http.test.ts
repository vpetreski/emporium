import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError, query, request } from './http';

function json(status: number, body: unknown, type = 'application/json') {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': type } });
}

describe('request', () => {
  const fetchMock = vi.fn<typeof fetch>();

  beforeEach(() => {
    vi.stubGlobal('fetch', fetchMock);
    document.cookie = 'XSRF-TOKEN=token-1; path=/';
  });

  afterEach(() => {
    fetchMock.mockReset();
    vi.unstubAllGlobals();
    document.cookie = 'XSRF-TOKEN=; Max-Age=0; path=/';
  });

  it('sends JSON with the CSRF token from the cookie on state-changing requests', async () => {
    fetchMock.mockResolvedValueOnce(json(201, { id: 'p1' }));

    const result = await request<{ id: string }>('/api/v1/products', {
      method: 'POST',
      json: { sku: 'RS-001' },
    });

    expect(result).toEqual({ id: 'p1' });
    const [, init] = fetchMock.mock.calls[0];
    const headers = init?.headers as Headers;
    expect(headers.get('X-XSRF-TOKEN')).toBe('token-1');
    expect(headers.get('Content-Type')).toBe('application/json');
    expect(init?.body).toBe('{"sku":"RS-001"}');
  });

  it('turns problem details into an ApiError with the stable code', async () => {
    fetchMock.mockResolvedValueOnce(
      json(
        412,
        {
          status: 412,
          code: 'VERSION_MISMATCH',
          detail: 'Changed by someone else',
          currentVersion: 4,
        },
        'application/problem+json',
      ),
    );

    const failure = await request('/api/v1/products/p1', { method: 'PUT', json: {} }).catch(
      (error: unknown) => error,
    );

    expect(failure).toBeInstanceOf(ApiError);
    expect((failure as ApiError).code).toBe('VERSION_MISMATCH');
    expect((failure as ApiError).message).toBe('Changed by someone else');
    expect((failure as ApiError).problem.currentVersion).toBe(4);
  });

  it('refreshes an expired CSRF token once and retries', async () => {
    fetchMock
      .mockResolvedValueOnce(
        json(403, {
          status: 403,
          code: 'ACCESS_DENIED',
          detail: 'The request is missing a valid CSRF token',
        }),
      )
      .mockImplementationOnce(async () => {
        document.cookie = 'XSRF-TOKEN=token-2; path=/';
        return json(200, { authenticated: false, username: null, roles: [] });
      })
      .mockResolvedValueOnce(new Response(null, { status: 204 }));

    await request('/api/v1/auth/logout', { method: 'POST' });

    expect(fetchMock).toHaveBeenCalledTimes(3);
    const retryHeaders = fetchMock.mock.calls[2][1]?.headers as Headers;
    expect(retryHeaders.get('X-XSRF-TOKEN')).toBe('token-2');
  });
});

describe('query', () => {
  it('omits empty values', () => {
    expect(query({ q: 'shoes', category: undefined, inStock: false, page: 0 })).toBe(
      '?q=shoes&page=0',
    );
    expect(query({})).toBe('');
  });
});
