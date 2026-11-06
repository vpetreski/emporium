import { Alert, Anchor, Group, Paper, Skeleton, Stack, Table, Text, Title } from '@mantine/core';
import { IconCircleCheck } from '@tabler/icons-react';
import { useQuery } from '@tanstack/react-query';
import { Link, useLocation, useParams } from 'react-router';
import { orderApi } from '../api/endpoints';
import { errorMessage } from '../api/http';
import { formatDateTime } from '../lib/dates';
import { shortId } from '../lib/ids';
import { formatMoney } from '../lib/money';
import { OrderStatusBadge } from './OrderStatusBadge';

export function OrderPage() {
  const { id = '' } = useParams();
  const location = useLocation();
  const placed = (location.state as { placed?: boolean } | null)?.placed ?? false;
  const order = useQuery({ queryKey: ['orders', id], queryFn: () => orderApi.order(id) });

  if (order.isPending) {
    return <Skeleton h={240} />;
  }
  if (order.isError) {
    return <Alert color="red">{errorMessage(order.error)}</Alert>;
  }
  const data = order.data;

  return (
    <Stack>
      {placed && data.status === 'PAID' && (
        <Alert color="teal" icon={<IconCircleCheck />} title="Thank you, your order is confirmed">
          Payment approved. A confirmation would be emailed in a real deployment.
        </Alert>
      )}
      <Group justify="space-between">
        <Title order={2}>Order {shortId(data.id)}</Title>
        <OrderStatusBadge status={data.status} />
      </Group>
      <Text c="dimmed" size="sm">
        Placed {formatDateTime(data.createdAt)}, paid with {data.cardBrand} ending{' '}
        {data.cardLastFour}
        {data.paymentReference && ` (reference ${data.paymentReference})`}
      </Text>
      {data.failureReason && <Alert color="red">Payment failed: {data.failureReason}</Alert>}
      <Paper withBorder>
        <Table>
          <Table.Thead>
            <Table.Tr>
              <Table.Th>Product</Table.Th>
              <Table.Th>Unit price</Table.Th>
              <Table.Th>Quantity</Table.Th>
              <Table.Th ta="right">Total</Table.Th>
            </Table.Tr>
          </Table.Thead>
          <Table.Tbody>
            {data.lines.map((line) => (
              <Table.Tr key={line.lineNumber}>
                <Table.Td>
                  {line.name}{' '}
                  <Text span size="xs" c="dimmed">
                    {line.sku}
                  </Text>
                </Table.Td>
                <Table.Td>{formatMoney(line.unitPrice)}</Table.Td>
                <Table.Td>{line.quantity}</Table.Td>
                <Table.Td ta="right">{formatMoney(line.lineTotal)}</Table.Td>
              </Table.Tr>
            ))}
          </Table.Tbody>
        </Table>
        <Group justify="flex-end" p="md">
          <Text size="lg">
            Total <b>{formatMoney(data.total)}</b>
          </Text>
        </Group>
      </Paper>
      <Group>
        <Anchor component={Link} to="/orders">
          All orders
        </Anchor>
        <Anchor component={Link} to="/">
          Continue shopping
        </Anchor>
      </Group>
    </Stack>
  );
}
