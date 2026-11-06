import {
  Alert,
  Group,
  Pagination,
  Paper,
  Select,
  SimpleGrid,
  Skeleton,
  Stack,
  Switch,
  Text,
  TextInput,
  Title,
} from '@mantine/core';
import { useDebouncedValue } from '@mantine/hooks';
import { notifications } from '@mantine/notifications';
import { IconSearch } from '@tabler/icons-react';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router';
import { catalogApi } from '../api/endpoints';
import { errorMessage } from '../api/http';
import type { ProductHit } from '../api/types';
import { useCart } from '../cart/CartProvider';
import { PriceInput } from './PriceInput';
import { ProductCard } from './ProductCard';
import { hasFilters, readSearch, sortOptions } from './searchParams';

export function ShopPage() {
  const [params, setParams] = useSearchParams();
  const search = readSearch(params);
  const [text, setText] = useState(search.q ?? '');
  const [debouncedText] = useDebouncedValue(text.trim(), 300);
  const cart = useCart();

  useEffect(() => {
    setParams(
      (current) => {
        if ((current.get('q') ?? '') === debouncedText) {
          return current;
        }
        const next = new URLSearchParams(current);
        if (debouncedText) {
          next.set('q', debouncedText);
        } else {
          next.delete('q');
        }
        next.delete('page');
        return next;
      },
      { replace: true },
    );
  }, [debouncedText, setParams]);

  function update(key: string, value: string | undefined) {
    setParams((current) => {
      const next = new URLSearchParams(current);
      if (value) {
        next.set(key, value);
      } else {
        next.delete(key);
      }
      if (key !== 'page') {
        next.delete('page');
      }
      return next;
    });
  }

  const categories = useQuery({ queryKey: ['categories'], queryFn: catalogApi.categories });
  const results = useQuery({
    queryKey: ['search', search],
    queryFn: () => catalogApi.search(search),
    placeholderData: keepPreviousData,
  });

  function addToCart(product: ProductHit) {
    cart.add(product.id);
    notifications.show({ color: 'teal', message: `${product.name} added to your cart` });
  }

  return (
    <Stack>
      <Title order={2}>Shop</Title>
      <Paper withBorder p="md">
        <Stack>
          <TextInput
            aria-label="Search products"
            placeholder="Search by name, SKU, category or description"
            leftSection={<IconSearch size={16} />}
            value={text}
            onChange={(event) => setText(event.currentTarget.value)}
            size="md"
          />
          <Group grow align="flex-start" wrap="wrap">
            <Select
              label="Category"
              placeholder="All categories"
              clearable
              searchable
              data={(categories.data ?? []).map((category) => ({
                value: category.name,
                label: `${category.name} (${category.productCount})`,
              }))}
              value={search.category ?? null}
              onChange={(value) => update('category', value ?? undefined)}
            />
            <PriceInput
              label="Min price"
              value={search.minPrice}
              onCommit={(value) => update('minPrice', value)}
            />
            <PriceInput
              label="Max price"
              value={search.maxPrice}
              onCommit={(value) => update('maxPrice', value)}
            />
            <Select
              label="Sort by"
              data={sortOptions}
              value={search.sort ?? 'RELEVANCE'}
              allowDeselect={false}
              onChange={(value) => update('sort', value ?? undefined)}
            />
          </Group>
          <Switch
            label="In stock only"
            checked={search.inStock ?? false}
            onChange={(event) =>
              update('inStock', event.currentTarget.checked ? 'true' : undefined)
            }
          />
        </Stack>
      </Paper>

      {results.isError && (
        <Alert color="red" title="Search failed">
          {errorMessage(results.error)}
        </Alert>
      )}

      {results.isPending ? (
        <SimpleGrid cols={{ base: 1, sm: 2, lg: 3 }}>
          {Array.from({ length: 6 }, (_, index) => (
            <Skeleton key={index} h={210} />
          ))}
        </SimpleGrid>
      ) : results.data && results.data.totalItems === 0 ? (
        <Alert
          color="gray"
          title={hasFilters(search) ? 'No matching products' : 'The catalogue is empty'}
        >
          {hasFilters(search)
            ? 'Try another spelling, a broader category or a wider price range.'
            : 'Sign in as an administrator and import samples/products.csv on the Imports page.'}
        </Alert>
      ) : (
        results.data && (
          <>
            <Text size="sm" c="dimmed" aria-live="polite">
              {results.data.totalItems} product{results.data.totalItems === 1 ? '' : 's'}
            </Text>
            <SimpleGrid cols={{ base: 1, sm: 2, lg: 3 }}>
              {results.data.items.map((product) => (
                <ProductCard key={product.id} product={product} onAdd={addToCart} />
              ))}
            </SimpleGrid>
            {results.data.totalPages > 1 && (
              <Group justify="center">
                <Pagination
                  total={results.data.totalPages}
                  value={(search.page ?? 0) + 1}
                  onChange={(page) => update('page', String(page))}
                />
              </Group>
            )}
          </>
        )
      )}
    </Stack>
  );
}
