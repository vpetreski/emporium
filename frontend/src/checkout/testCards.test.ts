import { describe, expect, it } from 'vitest';
import { formatCardNumber, isLuhnValid, testCards } from './testCards';

describe('test cards', () => {
  it('lists only numbers that pass the Luhn check', () => {
    testCards.forEach((card) => expect(isLuhnValid(card.number)).toBe(true));
  });

  it('rejects mistyped numbers', () => {
    expect(isLuhnValid('4242 4242 4242 4241')).toBe(false);
    expect(isLuhnValid('1234')).toBe(false);
  });

  it('groups digits in fours while typing', () => {
    expect(formatCardNumber('4242424242424242')).toBe('4242 4242 4242 4242');
    expect(formatCardNumber('4000-0000 00')).toBe('4000 0000 00');
  });
});
