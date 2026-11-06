import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import type { ImportJob } from '../api/types';
import { renderWithProviders } from '../test/render';
import { ImportReport } from './ImportReport';

const job: ImportJob = {
  id: 'job-1',
  fileName: 'products.csv',
  fileSize: 7000,
  sha256: 'abc',
  strict: false,
  status: 'VALIDATED',
  canApply: true,
  counts: {
    totalRows: 3,
    create: 1,
    update: 0,
    unchanged: 0,
    superseded: 0,
    rejected: 1,
    skipped: 1,
    warnings: 0,
  },
  fileIssues: [],
  rows: [
    { line: 2, sku: 'RS-001', name: 'Running Shoes', outcome: 'CREATE', issues: [] },
    {
      line: 3,
      sku: 'YM-015',
      name: 'Yoga Mat',
      outcome: 'REJECTED',
      issues: [
        {
          severity: 'ERROR',
          code: 'INVALID_NUMBER',
          column: 'price',
          value: 'free',
          message: 'price must be a decimal amount such as 19.99 (use 0.00 for a free product)',
        },
      ],
    },
    { line: 4, sku: null, name: null, outcome: 'SKIPPED', issues: [] },
  ],
  createdBy: 'admin',
  createdAt: '2026-11-06T10:00:00Z',
  appliedBy: null,
  appliedAt: null,
};

describe('ImportReport', () => {
  it('summarises a dry run and lists only the rows with issues by default', async () => {
    const onApply = vi.fn();
    renderWithProviders(
      <ImportReport job={job} reportUrl="/report.csv" applying={false} onApply={onApply} />,
    );

    expect(screen.getByText('Will create')).toBeInTheDocument();
    expect(screen.getByText('YM-015')).toBeInTheDocument();
    expect(screen.queryByText('RS-001')).not.toBeInTheDocument();
    expect(screen.getByText(/use 0.00 for a free product/)).toBeInTheDocument();
    expect(screen.getByText('free')).toBeInTheDocument();

    await userEvent.click(screen.getByText('All rows'));
    expect(screen.getByText('RS-001')).toBeInTheDocument();
    expect(screen.getByText('Blank row')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('button', { name: 'Apply import' }));
    expect(onApply).toHaveBeenCalledOnce();
  });

  it('explains why a strict import with rejected rows cannot be applied', () => {
    renderWithProviders(
      <ImportReport
        job={{ ...job, strict: true, canApply: false }}
        reportUrl="/report.csv"
        applying={false}
        onApply={vi.fn()}
      />,
    );

    expect(screen.queryByRole('button', { name: 'Apply import' })).not.toBeInTheDocument();
    expect(screen.getByText(/Strict mode applies all rows or none/)).toBeInTheDocument();
  });
});
