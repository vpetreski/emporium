import { expect, test } from '@playwright/test';
import path from 'node:path';
import { signIn } from './support';

const sample = path.resolve(import.meta.dirname, '../../samples/products.csv');

test('an administrator validates and applies the example catalogue file', async ({ page }) => {
  await signIn(page, 'admin');
  await page.goto('/admin/imports');

  await page.locator('input[type="file"]').setInputFiles(sample);
  await page.getByRole('button', { name: 'Validate file' }).click();

  await expect(page.getByRole('heading', { name: 'products.csv' })).toBeVisible();
  await expect(page.getByText('Nothing has been written yet')).toBeVisible();
  const summary = page.getByRole('region', { name: 'Import summary' });
  const tile = (label: string) => summary.getByText(label, { exact: true }).locator('..');
  await expect(tile('Rows')).toContainText('97');
  await expect(tile('Rejected')).toContainText('5');
  await expect(tile('Superseded')).toContainText('3');
  await expect(tile('Blank, skipped')).toContainText('2');
  await expect(tile('Warnings')).toContainText('7');

  const rows = page.getByRole('table', { name: 'Import rows' });
  await expect(rows.getByRole('row', { name: /YM-015/ })).toContainText(
    'use 0.00 for a free product',
  );
  await expect(rows.getByRole('row', { name: /XS-001/ })).toContainText(
    "<script>alert('xss')</script>",
  );
  await expect(rows.getByRole('row', { name: /DL-007/ })).toContainText(
    'stock must be zero or greater',
  );

  await page.getByRole('button', { name: 'Apply import' }).click();
  await expect(page.getByText(/Applied by admin/)).toBeVisible();
  await expect(page.getByText('Import applied')).toBeVisible();

  await expect(page.getByRole('link', { name: 'products.csv' }).first()).toBeVisible();

  await page.goto('/?q=RS-001');
  await expect(page.getByRole('article', { name: 'Running Shoes' }).first()).toContainText(
    '$94.99',
  );
});
