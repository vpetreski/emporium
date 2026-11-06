import { expect, test } from '@playwright/test';
import { adminApi, signIn, uniqueSku, uniqueWord, type AdminApi } from './support';

let admin: AdminApi;

test.beforeEach(async ({ baseURL, page }) => {
  admin = await adminApi(baseURL!);
  await signIn(page, 'admin');
});

test.afterEach(async () => {
  await admin.dispose();
});

test('an administrator creates, edits, archives and deletes a product', async ({ page }) => {
  const sku = uniqueSku('KIT');
  const name = `${uniqueWord()} Tea Kettle`;

  await page.goto('/admin/products');
  await page.getByRole('button', { name: 'New product' }).click();
  const dialog = page.getByRole('dialog');
  await dialog.getByLabel('SKU').fill(sku);
  await dialog.getByLabel('Category').fill('Kitchen');
  await dialog.getByLabel('Name').fill(name);
  await dialog.getByLabel('Price (USD)').fill('34.99');
  await dialog.getByLabel('Stock').fill('12');
  await dialog.getByRole('button', { name: 'Create product' }).click();
  await expect(dialog).toBeHidden();

  await page.getByLabel('Filter products').fill(sku);
  const row = page.getByRole('row', { name: new RegExp(sku) });
  await expect(row).toContainText('$34.99');

  await row.getByRole('button', { name: `Edit ${sku}` }).click();
  await dialog.getByLabel('Price (USD)').fill('29.99');
  await dialog.getByRole('button', { name: 'Save changes' }).click();
  await expect(dialog).toBeHidden();
  await expect(row).toContainText('$29.99');

  await row.getByRole('button', { name: `Archive ${sku}` }).click();
  await page.getByText('Archived', { exact: true }).click();
  const archived = page.getByRole('row', { name: new RegExp(sku) });
  await expect(archived).toContainText('Archived');

  await archived.getByRole('button', { name: `Delete ${sku}` }).click();
  await page.getByRole('dialog').getByRole('button', { name: 'Delete' }).click();
  await expect(page.getByRole('row', { name: new RegExp(sku) })).toHaveCount(0);
});

test('a stale edit is refused and can be retried on the latest version', async ({ page }) => {
  const product = await admin.createProduct({
    sku: uniqueSku('CLK'),
    name: `${uniqueWord()} Wall Clock`,
    price: '60.00',
    stock: 3,
  });

  await page.goto('/admin/products');
  await page.getByLabel('Filter products').fill(product.sku);
  await page.getByRole('button', { name: `Edit ${product.sku}` }).click();
  const dialog = page.getByRole('dialog');
  await expect(dialog.getByLabel('Name')).toHaveValue(product.name);

  await admin.renameProduct(product, `${product.name} (renamed elsewhere)`);

  await dialog.getByLabel('Price (USD)').fill('55.00');
  await dialog.getByRole('button', { name: 'Save changes' }).click();
  await expect(dialog.getByText('This product was changed by someone else')).toBeVisible();

  await dialog.getByRole('button', { name: 'Reload latest version' }).click();
  await expect(dialog.getByLabel('Name')).toHaveValue(`${product.name} (renamed elsewhere)`);
  await dialog.getByLabel('Price (USD)').fill('55.00');
  await dialog.getByRole('button', { name: 'Save changes' }).click();
  await expect(dialog).toBeHidden();
  await expect(page.getByRole('row', { name: new RegExp(product.sku) })).toContainText('$55.00');
});
