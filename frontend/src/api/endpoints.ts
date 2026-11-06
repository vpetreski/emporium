import { query, request } from './http';
import type {
  Category,
  CartLine,
  CheckoutRequest,
  ImportJob,
  ImportJobOverview,
  Order,
  Page,
  Product,
  ProductHit,
  ProductInput,
  ProductStatus,
  Quote,
  SearchParams,
  Session,
} from './types';

const ifMatch = (version: number) => ({ 'If-Match': `"${version}"` });

export const authApi = {
  session: () => request<Session>('/api/v1/auth/session'),
  login: (username: string, password: string) =>
    request<Session>('/api/v1/auth/login', {
      method: 'POST',
      form: new URLSearchParams({ username, password }),
    }),
  logout: () => request<void>('/api/v1/auth/logout', { method: 'POST' }),
};

export const catalogApi = {
  search: (params: SearchParams) =>
    request<Page<ProductHit>>(
      `/api/v1/search/products${query({ ...params, size: params.size ?? 12 })}`,
    ),
  categories: () => request<Category[]>('/api/v1/categories'),
  product: (id: string) => request<Product>(`/api/v1/products/${encodeURIComponent(id)}`),
  list: (params: { q?: string; status: ProductStatus | 'ALL'; page: number; size?: number }) =>
    request<Page<Product>>(`/api/v1/products${query({ ...params, size: params.size ?? 20 })}`),
  create: (input: ProductInput) =>
    request<Product>('/api/v1/products', { method: 'POST', json: input }),
  update: (product: Product, input: ProductInput) =>
    request<Product>(`/api/v1/products/${product.id}`, {
      method: 'PUT',
      json: input,
      headers: ifMatch(product.version),
    }),
  archive: (product: Product) =>
    request<Product>(`/api/v1/products/${product.id}/archive`, {
      method: 'POST',
      headers: ifMatch(product.version),
    }),
  restore: (product: Product) =>
    request<Product>(`/api/v1/products/${product.id}/restore`, {
      method: 'POST',
      headers: ifMatch(product.version),
    }),
  remove: (product: Product) =>
    request<void>(`/api/v1/products/${product.id}`, {
      method: 'DELETE',
      headers: ifMatch(product.version),
    }),
};

export const orderApi = {
  quote: (lines: CartLine[]) =>
    request<Quote>('/api/v1/cart/quote', { method: 'POST', json: { lines } }),
  checkout: (body: CheckoutRequest, idempotencyKey: string) =>
    request<Order>('/api/v1/orders', {
      method: 'POST',
      json: body,
      headers: { 'Idempotency-Key': idempotencyKey },
    }),
  history: (page: number) => request<Page<Order>>(`/api/v1/orders${query({ page, size: 10 })}`),
  order: (id: string) => request<Order>(`/api/v1/orders/${encodeURIComponent(id)}`),
};

export const importApi = {
  validate: (file: File, strict: boolean) => {
    const form = new FormData();
    form.append('file', file);
    form.append('strict', String(strict));
    return request<ImportJob>('/api/v1/imports', { method: 'POST', form });
  },
  apply: (id: string) => request<ImportJob>(`/api/v1/imports/${id}/apply`, { method: 'POST' }),
  job: (id: string) => request<ImportJob>(`/api/v1/imports/${encodeURIComponent(id)}`),
  history: (page: number) =>
    request<Page<ImportJobOverview>>(`/api/v1/imports${query({ page, size: 10 })}`),
  reportUrl: (id: string) => `/api/v1/imports/${id}/report.csv`,
};
