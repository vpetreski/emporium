import { describe, expect, it } from 'vitest';
import { cartReducer, loadCart, MAX_QUANTITY, saveCart } from './cart';

describe('cartReducer', () => {
  it('adds new lines and merges repeated products', () => {
    const once = cartReducer([], { type: 'add', productId: 'a', quantity: 1 });
    const twice = cartReducer(once, { type: 'add', productId: 'a', quantity: 2 });

    expect(twice).toEqual([{ productId: 'a', quantity: 3 }]);
  });

  it('keeps quantities between one and the per-line maximum', () => {
    const lines = [{ productId: 'a', quantity: 99 }];

    expect(cartReducer(lines, { type: 'add', productId: 'a', quantity: 5 })[0].quantity).toBe(
      MAX_QUANTITY,
    );
    expect(cartReducer(lines, { type: 'set', productId: 'a', quantity: 0 })[0].quantity).toBe(1);
    expect(cartReducer(lines, { type: 'set', productId: 'a', quantity: 2.7 })[0].quantity).toBe(2);
  });

  it('removes lines and clears the cart', () => {
    const lines = [
      { productId: 'a', quantity: 1 },
      { productId: 'b', quantity: 2 },
    ];

    expect(cartReducer(lines, { type: 'remove', productId: 'a' })).toEqual([
      { productId: 'b', quantity: 2 },
    ]);
    expect(cartReducer(lines, { type: 'clear' })).toEqual([]);
  });
});

describe('cart storage', () => {
  it('round-trips through storage and ignores corrupt entries', () => {
    saveCart(window.localStorage, [{ productId: 'a', quantity: 2 }]);
    expect(loadCart(window.localStorage)).toEqual([{ productId: 'a', quantity: 2 }]);

    window.localStorage.setItem(
      'emporium.cart',
      JSON.stringify([{ productId: 'a', quantity: -1 }, { productId: 7 }, 'x']),
    );
    expect(loadCart(window.localStorage)).toEqual([]);

    window.localStorage.setItem('emporium.cart', '{not json');
    expect(loadCart(window.localStorage)).toEqual([]);
  });
});
