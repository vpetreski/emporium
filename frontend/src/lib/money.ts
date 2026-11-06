import type { Money } from '../api/types';

const usd = new Intl.NumberFormat('en-US', { style: 'currency', currency: 'USD' });

const MONEY_PATTERN = /^\d{1,7}(\.\d{1,2})?$/;

export function formatMoney(amount: Money): string {
  return usd.format(amount as Intl.StringNumericLiteral);
}

export function isMoney(value: string): boolean {
  return MONEY_PATTERN.test(value.trim());
}
