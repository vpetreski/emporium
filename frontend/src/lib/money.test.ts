import { describe, expect, it } from 'vitest';
import { formatMoney, isMoney } from './money';

describe('formatMoney', () => {
  it('formats decimal strings without converting them to floating point first', () => {
    expect(formatMoney('89.99')).toBe('$89.99');
    expect(formatMoney('0.00')).toBe('$0.00');
    expect(formatMoney('1234567.10')).toBe('$1,234,567.10');
  });
});

describe('isMoney', () => {
  it.each(['19.99', '0', '0.5', ' 25.00 '])('accepts %s', (value) => {
    expect(isMoney(value)).toBe(true);
  });

  it.each(['$29.99', 'free', '-5', '1,299.00', '19.999', ''])('rejects %s', (value) => {
    expect(isMoney(value)).toBe(false);
  });
});
