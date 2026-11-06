import { expect, request, type APIRequestContext, type Page } from '@playwright/test';

export const accounts = {
  admin: { username: 'admin', password: process.env.ADMIN_PASSWORD ?? 'admin123' },
  customer: { username: 'customer', password: process.env.CUSTOMER_PASSWORD ?? 'customer123' },
};

export interface CreatedProduct {
  id: string;
  sku: string;
  name: string;
  price: string;
  stock: number;
  version: number;
}

const syllables = ['ka', 'lo', 'mi', 'ra', 've', 'to', 'su', 'ne', 'di', 'po', 'za', 'qui'];

export function uniqueWord(): string {
  const word = Array.from(
    { length: 4 },
    () => syllables[Math.floor(Math.random() * syllables.length)],
  ).join('');
  return word.charAt(0).toUpperCase() + word.slice(1);
}

export function uniqueSku(prefix: string): string {
  return `${prefix}-${Date.now().toString(36).toUpperCase()}${Math.floor(Math.random() * 1000)}`;
}

async function xsrfToken(api: APIRequestContext): Promise<string> {
  const state = await api.storageState();
  return state.cookies.find((cookie) => cookie.name === 'XSRF-TOKEN')?.value ?? '';
}

export async function adminApi(baseURL: string): Promise<AdminApi> {
  const api = await request.newContext({ baseURL });
  await api.get('/api/v1/auth/session');
  const login = await api.post('/api/v1/auth/login', {
    form: accounts.admin,
    headers: { 'X-XSRF-TOKEN': await xsrfToken(api) },
  });
  expect(login.ok()).toBeTruthy();
  await api.get('/api/v1/auth/session');
  return new AdminApi(api);
}

export class AdminApi {
  constructor(private readonly api: APIRequestContext) {}

  async createProduct(input: {
    sku: string;
    name: string;
    price: string;
    stock: number;
    category?: string;
  }): Promise<CreatedProduct> {
    const response = await this.api.post('/api/v1/products', {
      data: {
        description: 'Created by the end-to-end suite',
        category: 'Test Fixtures',
        weightKg: '0.5',
        ...input,
      },
      headers: { 'X-XSRF-TOKEN': await xsrfToken(this.api) },
    });
    expect(response.status()).toBe(201);
    return (await response.json()) as CreatedProduct;
  }

  async product(id: string): Promise<CreatedProduct> {
    const response = await this.api.get(`/api/v1/products/${id}`);
    expect(response.ok()).toBeTruthy();
    return (await response.json()) as CreatedProduct;
  }

  async renameProduct(product: CreatedProduct, name: string): Promise<void> {
    const current = await this.product(product.id);
    const response = await this.api.put(`/api/v1/products/${product.id}`, {
      data: {
        ...current,
        name,
        weightKg: '0.5',
      },
      headers: {
        'X-XSRF-TOKEN': await xsrfToken(this.api),
        'If-Match': `"${current.version}"`,
      },
    });
    expect(response.ok()).toBeTruthy();
  }

  async dispose(): Promise<void> {
    await this.api.dispose();
  }
}

export async function signIn(page: Page, account: keyof typeof accounts): Promise<void> {
  await page.goto('/login');
  await page.getByLabel(/^Username/).fill(accounts[account].username);
  await page.getByLabel(/^Password/).fill(accounts[account].password);
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page.getByRole('button', { name: accounts[account].username })).toBeVisible();
}
