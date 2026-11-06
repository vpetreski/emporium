import { expect, test } from '@playwright/test';
import {
  adminApi,
  signIn,
  uniqueSku,
  uniqueWord,
  type AdminApi,
  type CreatedProduct,
} from './support';

let admin: AdminApi;
let product: CreatedProduct;

test.beforeEach(async ({ baseURL }) => {
  admin = await adminApi(baseURL!);
  product = await admin.createProduct({
    sku: uniqueSku('LAMP'),
    name: `${uniqueWord()} Reading Lamp`,
    price: '42.50',
    stock: 5,
  });
});

test.afterEach(async () => {
  await admin.dispose();
});

test('a customer finds a product despite a typo, buys it and sees the confirmation', async ({
  page,
}) => {
  const typo = product.name.slice(0, 3) + product.name.slice(4, product.name.indexOf(' '));
  await page.goto('/');
  await page.getByLabel('Search products').fill(typo);
  const card = page.getByRole('article', { name: product.name });
  await expect(card).toBeVisible();
  await expect(card.getByText('$42.50')).toBeVisible();
  await expect(card.getByText('Only 5 left')).toBeVisible();
  await card.getByRole('button', { name: `Add ${product.name} to cart` }).click();

  await page.getByRole('link', { name: /Cart with 1 items/ }).click();
  await expect(page.getByText('$42.50').first()).toBeVisible();
  await page.getByRole('button', { name: 'Checkout' }).click();

  await expect(page).toHaveURL(/\/login$/);
  await page.getByLabel(/^Username/).fill('customer');
  await page.getByLabel(/^Password/).fill('customer123');
  await page.getByRole('button', { name: 'Sign in' }).click();
  await expect(page).toHaveURL(/\/checkout$/);

  await page.getByRole('button', { name: 'Use' }).first().click();
  await page.getByLabel('Name on card').fill('Ada Lovelace');
  await page.getByRole('button', { name: 'Pay $42.50' }).click();

  await expect(page.getByText('Thank you, your order is confirmed')).toBeVisible();
  await expect(page.getByText('Paid', { exact: true })).toBeVisible();
  await expect(page.getByText(product.name)).toBeVisible();
  expect((await admin.product(product.id)).stock).toBe(4);

  await page.getByRole('link', { name: 'All orders' }).click();
  await expect(page.getByRole('heading', { name: 'My orders' })).toBeVisible();
  await expect(page.getByRole('cell', { name: '$42.50' }).first()).toBeVisible();
});

test('a declined card leaves the order unplaced and the stock untouched', async ({ page }) => {
  await signIn(page, 'customer');
  await page.goto(`/products/${product.id}`);
  await page.getByRole('button', { name: 'Add to cart' }).click();
  await page.goto('/checkout');

  await page.getByLabel('Card number').fill('4000 0000 0000 0002');
  await page.getByLabel('Name on card').fill('Ada Lovelace');
  await page.getByLabel('CVC').fill('123');
  await page.getByRole('button', { name: 'Pay $42.50' }).click();

  await expect(page.getByRole('alert')).toContainText('The payment was declined (CARD_DECLINED)');
  expect((await admin.product(product.id)).stock).toBe(5);
  await page.goto('/cart');
  await expect(page.getByText(product.name)).toBeVisible();
});
