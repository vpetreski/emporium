import { expect, test } from '@playwright/test';
import path from 'node:path';
import { signIn } from './support';

const output = (name: string) => path.resolve(import.meta.dirname, '../../docs/images', name);

test.skip(!process.env.SCREENSHOTS, 'Set SCREENSHOTS=1 to refresh the documentation images');
test.use({ viewport: { width: 1360, height: 900 } });

test('capture documentation screenshots', async ({ page }) => {
  await page.goto('/?q=speaker');
  await expect(page.getByRole('article').first()).toBeVisible();
  await page.screenshot({ path: output('shop.png') });

  await signIn(page, 'admin');
  await page.goto('/admin/imports');
  await page
    .locator('input[type="file"]')
    .setInputFiles(path.resolve(import.meta.dirname, '../../samples/products.csv'));
  await page.getByRole('button', { name: 'Validate file' }).click();
  await expect(page.getByRole('region', { name: 'Import summary' })).toBeVisible();
  await page.screenshot({ path: output('import-report.png'), fullPage: true });

  await page.goto('/admin/products');
  await expect(page.getByRole('row').nth(1)).toBeVisible();
  await page.screenshot({ path: output('admin-products.png') });
});
