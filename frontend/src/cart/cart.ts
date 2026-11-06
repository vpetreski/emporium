import type { CartLine } from '../api/types';

export const MAX_QUANTITY = 100;
const STORAGE_KEY = 'emporium.cart';

export type CartAction =
  | { type: 'add'; productId: string; quantity: number }
  | { type: 'set'; productId: string; quantity: number }
  | { type: 'remove'; productId: string }
  | { type: 'clear' };

const clamp = (quantity: number) => Math.min(MAX_QUANTITY, Math.max(1, Math.trunc(quantity)));

export function cartReducer(lines: CartLine[], action: CartAction): CartLine[] {
  switch (action.type) {
    case 'add': {
      const existing = lines.find((line) => line.productId === action.productId);
      if (!existing) {
        return [...lines, { productId: action.productId, quantity: clamp(action.quantity) }];
      }
      return lines.map((line) =>
        line === existing ? { ...line, quantity: clamp(line.quantity + action.quantity) } : line,
      );
    }
    case 'set':
      return lines.map((line) =>
        line.productId === action.productId ? { ...line, quantity: clamp(action.quantity) } : line,
      );
    case 'remove':
      return lines.filter((line) => line.productId !== action.productId);
    case 'clear':
      return [];
  }
}

function isCartLine(value: unknown): value is CartLine {
  const line = value as CartLine;
  return (
    typeof line === 'object' &&
    line !== null &&
    typeof line.productId === 'string' &&
    Number.isInteger(line.quantity) &&
    line.quantity > 0
  );
}

export function loadCart(storage: Storage): CartLine[] {
  try {
    const parsed: unknown = JSON.parse(storage.getItem(STORAGE_KEY) ?? '[]');
    return Array.isArray(parsed)
      ? parsed.filter(isCartLine).map((line) => ({ ...line, quantity: clamp(line.quantity) }))
      : [];
  } catch {
    return [];
  }
}

export function saveCart(storage: Storage, lines: CartLine[]): void {
  storage.setItem(STORAGE_KEY, JSON.stringify(lines));
}
