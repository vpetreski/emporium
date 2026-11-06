import {
  Alert,
  Anchor,
  Group,
  Pagination,
  Paper,
  Skeleton,
  Stack,
  Table,
  Title,
} from '@mantine/core';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link } from 'react-router';
import { orderApi } from '../api/endpoints';
import { errorMessage } from '../api/http';
import { formatDateTime } from '../lib/dates';
import { shortId } from '../lib/ids';
import { formatMoney } from '../lib/money';
import { OrderStatusBadge } from './OrderStatusBadge';

export function OrdersPage() {
  const [page, setPage] = useState(0);
  const orders = useQuery({
    queryKey: ['orders', 'history', page],
    queryFn: () => orderApi.history(page),
    placeholderData: keepPreviousData,
  });

  return (
    <Stack>
      <Title order={2}>My orders</Title>
      {orders.isError && <Alert color="red">{errorMessage(orders.error)}</Alert>}
      {orders.isPending ? (
        <Skeleton h={200} />
      ) : orders.data?.totalItems === 0 ? (
        <Alert color="gray">You have not placed any orders yet.</Alert>
      ) : (
        orders.data && (
          <Paper withBorder>
            <Table.ScrollContainer minWidth={560}>
              <Table highlightOnHover>
                <Table.Thead>
                  <Table.Tr>
                    <Table.Th>Order</Table.Th>
                    <Table.Th>Placed</Table.Th>
                    <Table.Th>Items</Table.Th>
                    <Table.Th>Status</Table.Th>
                    <Table.Th ta="right">Total</Table.Th>
                  </Table.Tr>
                </Table.Thead>
                <Table.Tbody>
                  {orders.data.items.map((order) => (
                    <Table.Tr key={order.id}>
                      <Table.Td>
                        <Anchor component={Link} to={`/orders/${order.id}`}>
                          {shortId(order.id)}
                        </Anchor>
                      </Table.Td>
                      <Table.Td>{formatDateTime(order.createdAt)}</Table.Td>
                      <Table.Td>{order.itemCount}</Table.Td>
                      <Table.Td>
                        <OrderStatusBadge status={order.status} />
                      </Table.Td>
                      <Table.Td ta="right">{formatMoney(order.total)}</Table.Td>
                    </Table.Tr>
                  ))}
                </Table.Tbody>
              </Table>
            </Table.ScrollContainer>
            {orders.data.totalPages > 1 && (
              <Group justify="center" p="md">
                <Pagination
                  total={orders.data.totalPages}
                  value={page + 1}
                  onChange={(next) => setPage(next - 1)}
                />
              </Group>
            )}
          </Paper>
        )
      )}
    </Stack>
  );
}
