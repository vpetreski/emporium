import { describe, expect, it } from 'vitest';
import { hasFilters, readSearch } from './searchParams';

describe('readSearch', () => {
  it('maps the address bar to API criteria with zero-based pages', () => {
    const search = readSearch(
      new URLSearchParams('q=shoes&category=Footwear&inStock=true&sort=PRICE_ASC&page=3'),
    );

    expect(search).toEqual({
      q: 'shoes',
      category: 'Footwear',
      minPrice: undefined,
      maxPrice: undefined,
      inStock: true,
      sort: 'PRICE_ASC',
      page: 2,
    });
    expect(hasFilters(search)).toBe(true);
  });

  it('falls back to sensible defaults', () => {
    const search = readSearch(new URLSearchParams('page=-4'));

    expect(search.page).toBe(0);
    expect(search.sort).toBe('RELEVANCE');
    expect(hasFilters(search)).toBe(false);
  });
});
