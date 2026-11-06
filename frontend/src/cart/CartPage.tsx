import {
  ActionIcon,
  Alert,
  Badge,
  Button,
  Group,
  NumberInput,
  Paper,
  Skeleton,
  Stack,
  Table,
  Text,
  Title,
} from '@mantine/core';
import { IconTrash } from '@tabler/icons-react';
import { keepPreviousData, useQuery } from '@tanstack/react-query';
import { Link, useNavigate } from 'react-router';
import { orderApi } from '../api/endpoints';
import { errorMessage } from '../api/http';
import type { QuoteLine } from '../api/types';
import { formatMoney } from '../lib/money';
import { MAX_QUANTITY } from './cart';
import { useCart } from './CartProvider';

function AvailabilityBadge({ line }: { line: QuoteLine }) {
  if (line.availability === 'UNAVAILABLE') {
    return <Badge color="red">No longer available</Badge>;
  }
  if (line.availability === 'INSUFFICIENT_STOCK') {
    return <Badge color="orange">Only {line.availableStock} in stock</Badge>;
  }
  return null;
}

export function CartPage() {
  const cart = useCart();
  const navigate = useNavigate();
  const quote = useQuery({
    queryKey: ['quote', cart.lines],
    queryFn: () => orderApi.quote(cart.lines),
    enabled: cart.lines.length > 0,
    placeholderData: keepPreviousData,
  });

  if (cart.lines.length === 0) {
    return (
      <Stack>
        <Title order={2}>Cart</Title>
        <Alert color="gray" title="Your cart is empty">
          <Button component={Link} to="/" variant="light" mt="xs">
            Browse products
          </Button>
        </Alert>
      </Stack>
    );
  }

  return (
    <Stack>
      <Title order={2}>Cart</Title>
      {quote.isError && <Alert color="red">{errorMessage(quote.error)}</Alert>}
      {!quote.data ? (
        <Skeleton h={200} />
      ) : (
        <Paper withBorder>
          <Table.ScrollContainer minWidth={640}>
            <Table verticalSpacing="sm">
              <Table.Thead>
                <Table.Tr>
                  <Table.Th>Product</Table.Th>
                  <Table.Th>Unit price</Table.Th>
                  <Table.Th>Quantity</Table.Th>
                  <Table.Th ta="right">Total</Table.Th>
                  <Table.Th />
                </Table.Tr>
              </Table.Thead>
              <Table.Tbody>
                {quote.data.lines.map((line) => (
                  <Table.Tr key={line.productId}>
                    <Table.Td>
                      <Stack gap={2}>
                        <Text fw={500}>{line.name ?? 'Unknown product'}</Text>
                        <Group gap="xs">
                          {line.sku && (
                            <Text size="xs" c="dimmed">
                              SKU {line.sku}
                            </Text>
                          )}
                          <AvailabilityBadge line={line} />
                        </Group>
                      </Stack>
                    </Table.Td>
                    <Table.Td>{line.unitPrice ? formatMoney(line.unitPrice) : '-'}</Table.Td>
                    <Table.Td>
                      <NumberInput
                        aria-label={`Quantity of ${line.name ?? 'product'}`}
                        min={1}
                        max={MAX_QUANTITY}
                        allowDecimal={false}
                        value={line.quantity}
                        onChange={(value) =>
                          typeof value === 'number' && cart.setQuantity(line.productId, value)
                        }
                        w={90}
                      />
                    </Table.Td>
                    <Table.Td ta="right">
                      {line.lineTotal ? formatMoney(line.lineTotal) : '-'}
                    </Table.Td>
                    <Table.Td>
                      <ActionIcon
                        variant="subtle"
                        color="red"
                        aria-label={`Remove ${line.name ?? 'product'}`}
                        onClick={() => cart.remove(line.productId)}
                      >
                        <IconTrash size={16} />
                      </ActionIcon>
                    </Table.Td>
                  </Table.Tr>
                ))}
              </Table.Tbody>
            </Table>
          </Table.ScrollContainer>
          <Group justify="space-between" p="md">
            <Button variant="subtle" color="gray" onClick={cart.clear}>
              Empty cart
            </Button>
            <Group>
              <Text size="lg">
                Total <b>{formatMoney(quote.data.total)}</b>
              </Text>
              <Button disabled={!quote.data.purchasable} onClick={() => navigate('/checkout')}>
                Checkout
              </Button>
            </Group>
          </Group>
        </Paper>
      )}
      {quote.data && !quote.data.purchasable && (
        <Alert color="orange">Adjust or remove the highlighted items before checking out.</Alert>
      )}
    </Stack>
  );
}
