import {
  ActionIcon,
  Alert,
  Badge,
  Button,
  Group,
  Modal,
  Pagination,
  Paper,
  SegmentedControl,
  Skeleton,
  Stack,
  Table,
  Text,
  TextInput,
  Title,
  Tooltip,
} from '@mantine/core';
import { useDebouncedValue } from '@mantine/hooks';
import { notifications } from '@mantine/notifications';
import {
  IconArchive,
  IconArchiveOff,
  IconEdit,
  IconPlus,
  IconSearch,
  IconTrash,
} from '@tabler/icons-react';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { catalogApi } from '../api/endpoints';
import { errorMessage } from '../api/http';
import type { Product, ProductStatus } from '../api/types';
import { formatDateTime } from '../lib/dates';
import { formatMoney } from '../lib/money';
import { ProductFormModal } from './ProductFormModal';

type StatusFilter = ProductStatus | 'ALL';

export function AdminProductsPage() {
  const queryClient = useQueryClient();
  const [text, setText] = useState('');
  const [q] = useDebouncedValue(text.trim(), 300);
  const [status, setStatus] = useState<StatusFilter>('ACTIVE');
  const [page, setPage] = useState(0);
  const [editing, setEditing] = useState<Product | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const [deleting, setDeleting] = useState<Product | null>(null);

  const products = useQuery({
    queryKey: ['admin-products', q, status, page],
    queryFn: () => catalogApi.list({ q, status, page }),
    placeholderData: keepPreviousData,
  });

  const refresh = () =>
    Promise.all([
      queryClient.invalidateQueries({ queryKey: ['admin-products'] }),
      queryClient.invalidateQueries({ queryKey: ['search'] }),
      queryClient.invalidateQueries({ queryKey: ['categories'] }),
      queryClient.invalidateQueries({ queryKey: ['product'] }),
    ]);

  const onFailure = (title: string) => (error: Error) => {
    notifications.show({ color: 'red', title, message: errorMessage(error) });
    refresh();
  };

  const toggleArchive = useMutation({
    mutationFn: (product: Product) =>
      product.status === 'ACTIVE' ? catalogApi.archive(product) : catalogApi.restore(product),
    onSuccess: (product) => {
      notifications.show({
        color: 'teal',
        message: `${product.sku} is now ${product.status === 'ACTIVE' ? 'active' : 'archived'}`,
      });
      refresh();
    },
    onError: onFailure('Could not change the product status'),
  });

  const remove = useMutation({
    mutationFn: (product: Product) => catalogApi.remove(product),
    onSuccess: () => {
      notifications.show({ color: 'teal', message: `${deleting?.sku} was deleted` });
      setDeleting(null);
      refresh();
    },
    onError: (error) => {
      setDeleting(null);
      onFailure('Could not delete the product')(error);
    },
  });

  function openForm(product: Product | null) {
    setEditing(product);
    setFormOpen(true);
  }

  return (
    <Stack>
      <Group justify="space-between">
        <Title order={2}>Products</Title>
        <Button leftSection={<IconPlus size={16} />} onClick={() => openForm(null)}>
          New product
        </Button>
      </Group>
      <Group>
        <TextInput
          aria-label="Filter products"
          placeholder="Filter by name or SKU"
          leftSection={<IconSearch size={16} />}
          value={text}
          onChange={(event) => {
            setText(event.currentTarget.value);
            setPage(0);
          }}
          style={{ flexGrow: 1 }}
        />
        <SegmentedControl
          value={status}
          onChange={(value) => {
            setStatus(value as StatusFilter);
            setPage(0);
          }}
          data={[
            { value: 'ACTIVE', label: 'Active' },
            { value: 'ARCHIVED', label: 'Archived' },
            { value: 'ALL', label: 'All' },
          ]}
        />
      </Group>
      {products.isError && <Alert color="red">{errorMessage(products.error)}</Alert>}
      {products.isPending ? (
        <Skeleton h={300} />
      ) : (
        products.data && (
          <Paper withBorder>
            <Table.ScrollContainer minWidth={900}>
              <Table highlightOnHover verticalSpacing="xs">
                <Table.Thead>
                  <Table.Tr>
                    <Table.Th>SKU</Table.Th>
                    <Table.Th>Name</Table.Th>
                    <Table.Th>Category</Table.Th>
                    <Table.Th ta="right">Price</Table.Th>
                    <Table.Th ta="right">Stock</Table.Th>
                    <Table.Th>Status</Table.Th>
                    <Table.Th>Updated</Table.Th>
                    <Table.Th />
                  </Table.Tr>
                </Table.Thead>
                <Table.Tbody>
                  {products.data.items.map((product) => (
                    <Table.Tr key={product.id}>
                      <Table.Td ff="monospace">{product.sku}</Table.Td>
                      <Table.Td>{product.name}</Table.Td>
                      <Table.Td>{product.category}</Table.Td>
                      <Table.Td ta="right">{formatMoney(product.price)}</Table.Td>
                      <Table.Td ta="right">{product.stock}</Table.Td>
                      <Table.Td>
                        <Badge
                          color={product.status === 'ACTIVE' ? 'teal' : 'gray'}
                          variant="light"
                        >
                          {product.status === 'ACTIVE' ? 'Active' : 'Archived'}
                        </Badge>
                      </Table.Td>
                      <Table.Td>
                        <Text size="xs">{formatDateTime(product.updatedAt)}</Text>
                      </Table.Td>
                      <Table.Td>
                        <Group gap={4} wrap="nowrap" justify="flex-end">
                          <Tooltip label="Edit">
                            <ActionIcon
                              variant="subtle"
                              aria-label={`Edit ${product.sku}`}
                              onClick={() => openForm(product)}
                            >
                              <IconEdit size={16} />
                            </ActionIcon>
                          </Tooltip>
                          <Tooltip label={product.status === 'ACTIVE' ? 'Archive' : 'Restore'}>
                            <ActionIcon
                              variant="subtle"
                              color="gray"
                              aria-label={`${product.status === 'ACTIVE' ? 'Archive' : 'Restore'} ${product.sku}`}
                              onClick={() => toggleArchive.mutate(product)}
                            >
                              {product.status === 'ACTIVE' ? (
                                <IconArchive size={16} />
                              ) : (
                                <IconArchiveOff size={16} />
                              )}
                            </ActionIcon>
                          </Tooltip>
                          <Tooltip label="Delete">
                            <ActionIcon
                              variant="subtle"
                              color="red"
                              aria-label={`Delete ${product.sku}`}
                              onClick={() => setDeleting(product)}
                            >
                              <IconTrash size={16} />
                            </ActionIcon>
                          </Tooltip>
                        </Group>
                      </Table.Td>
                    </Table.Tr>
                  ))}
                </Table.Tbody>
              </Table>
            </Table.ScrollContainer>
            <Group justify="space-between" p="md">
              <Text size="sm" c="dimmed">
                {products.data.totalItems} product{products.data.totalItems === 1 ? '' : 's'}
              </Text>
              {products.data.totalPages > 1 && (
                <Pagination
                  total={products.data.totalPages}
                  value={page + 1}
                  onChange={(next) => setPage(next - 1)}
                />
              )}
            </Group>
          </Paper>
        )
      )}
      {formOpen && (
        <ProductFormModal
          key={editing?.id ?? 'new'}
          opened={formOpen}
          product={editing}
          onClose={() => setFormOpen(false)}
          onSaved={(saved) => {
            setFormOpen(false);
            notifications.show({ color: 'teal', message: `${saved.sku} saved` });
            refresh();
          }}
        />
      )}
      <Modal opened={deleting !== null} onClose={() => setDeleting(null)} title="Delete product">
        <Stack>
          <Text>
            Delete <b>{deleting?.name}</b> ({deleting?.sku})? Products that appear in orders cannot
            be deleted; archive them instead.
          </Text>
          <Group justify="flex-end">
            <Button variant="default" onClick={() => setDeleting(null)}>
              Cancel
            </Button>
            <Button
              color="red"
              loading={remove.isPending}
              onClick={() => deleting && remove.mutate(deleting)}
            >
              Delete
            </Button>
          </Group>
        </Stack>
      </Modal>
    </Stack>
  );
}
