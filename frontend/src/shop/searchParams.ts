import type { SearchParams, SortOrder } from '../api/types';

export const sortOptions: { value: SortOrder; label: string }[] = [
  { value: 'RELEVANCE', label: 'Best match' },
  { value: 'PRICE_ASC', label: 'Price: low to high' },
  { value: 'PRICE_DESC', label: 'Price: high to low' },
  { value: 'NAME', label: 'Name' },
  { value: 'NEWEST', label: 'Newest' },
];

export function readSearch(params: URLSearchParams): SearchParams {
  const page = Number(params.get('page') ?? '1');
  return {
    q: params.get('q') ?? undefined,
    category: params.get('category') ?? undefined,
    minPrice: params.get('minPrice') ?? undefined,
    maxPrice: params.get('maxPrice') ?? undefined,
    inStock: params.get('inStock') === 'true',
    sort: (params.get('sort') as SortOrder | null) ?? 'RELEVANCE',
    page: Number.isInteger(page) && page > 0 ? page - 1 : 0,
  };
}

export function hasFilters(search: SearchParams): boolean {
  return Boolean(
    search.q || search.category || search.minPrice || search.maxPrice || search.inStock,
  );
}
