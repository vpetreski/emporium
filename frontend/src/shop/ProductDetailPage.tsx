import {
  Alert,
  Anchor,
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
import { notifications } from '@mantine/notifications';
import { IconShoppingCartPlus } from '@tabler/icons-react';
import { useQuery } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useParams } from 'react-router';
import { catalogApi } from '../api/endpoints';
import { errorMessage } from '../api/http';
import { MAX_QUANTITY } from '../cart/cart';
import { useCart } from '../cart/CartProvider';
import { formatMoney } from '../lib/money';
import { StockBadge } from './StockBadge';

export function ProductDetailPage() {
  const { id = '' } = useParams();
  const cart = useCart();
  const [quantity, setQuantity] = useState(1);
  const product = useQuery({ queryKey: ['product', id], queryFn: () => catalogApi.product(id) });

  if (product.isPending) {
    return <Skeleton h={320} />;
  }
  if (product.isError) {
    return (
      <Alert color="red" title="Product unavailable">
        {errorMessage(product.error)}
      </Alert>
    );
  }

  const item = product.data;
  const purchasable = item.status === 'ACTIVE' && item.stock > 0;
  const maximum = Math.max(1, Math.min(item.stock, MAX_QUANTITY));

  return (
    <Stack>
      <Anchor component={Link} to="/" size="sm">
        Back to the shop
      </Anchor>
      <Paper withBorder p="xl">
        <Stack>
          <Group justify="space-between" align="flex-start">
            <Stack gap={4}>
              <Title order={2}>{item.name}</Title>
              <Text c="dimmed" size="sm">
                SKU {item.sku}
              </Text>
            </Stack>
            <Group>
              <Badge variant="outline" color="gray">
                {item.category}
              </Badge>
              <StockBadge stock={item.stock} />
            </Group>
          </Group>
          {item.status === 'ARCHIVED' && (
            <Alert color="yellow">This product is no longer sold.</Alert>
          )}
          <Text style={{ whiteSpace: 'pre-line' }}>{item.description || 'No description.'}</Text>
          <Table variant="vertical" withTableBorder maw={420}>
            <Table.Tbody>
              <Table.Tr>
                <Table.Th>Price</Table.Th>
                <Table.Td>{formatMoney(item.price)}</Table.Td>
              </Table.Tr>
              <Table.Tr>
                <Table.Th>In stock</Table.Th>
                <Table.Td>{item.stock}</Table.Td>
              </Table.Tr>
              <Table.Tr>
                <Table.Th>Weight</Table.Th>
                <Table.Td>{item.weightKg ? `${item.weightKg} kg` : 'Not specified'}</Table.Td>
              </Table.Tr>
            </Table.Tbody>
          </Table>
          <Group align="flex-end">
            <NumberInput
              label="Quantity"
              min={1}
              max={maximum}
              allowDecimal={false}
              clampBehavior="strict"
              value={quantity}
              onChange={(value) => setQuantity(typeof value === 'number' ? value : 1)}
              w={120}
              disabled={!purchasable}
            />
            <Button
              disabled={!purchasable}
              leftSection={<IconShoppingCartPlus size={16} />}
              onClick={() => {
                cart.add(item.id, quantity);
                notifications.show({ color: 'teal', message: `${item.name} added to your cart` });
              }}
            >
              Add to cart
            </Button>
          </Group>
        </Stack>
      </Paper>
    </Stack>
  );
}
