import { Anchor, Badge, Button, Card, Group, Stack, Text } from '@mantine/core';
import { IconShoppingCartPlus } from '@tabler/icons-react';
import { Link } from 'react-router';
import type { ProductHit } from '../api/types';
import { formatMoney } from '../lib/money';
import { StockBadge } from './StockBadge';

interface ProductCardProps {
  product: ProductHit;
  onAdd: (product: ProductHit) => void;
}

export function ProductCard({ product, onAdd }: ProductCardProps) {
  return (
    <Card withBorder padding="lg" component="article" aria-label={product.name}>
      <Stack gap="xs" h="100%">
        <Group justify="space-between" wrap="nowrap">
          <Badge variant="outline" color="gray">
            {product.category}
          </Badge>
          <StockBadge stock={product.stock} />
        </Group>
        <Anchor component={Link} to={`/products/${product.id}`} fw={600} lineClamp={2}>
          {product.name}
        </Anchor>
        <Text size="xs" c="dimmed">
          SKU {product.sku}
        </Text>
        <Text size="sm" c="dimmed" lineClamp={2} style={{ flexGrow: 1 }}>
          {product.description}
        </Text>
        <Group justify="space-between" mt="sm">
          <Text fw={700} size="lg">
            {formatMoney(product.price)}
          </Text>
          <Button
            size="xs"
            disabled={!product.inStock}
            onClick={() => onAdd(product)}
            leftSection={<IconShoppingCartPlus size={16} />}
            aria-label={`Add ${product.name} to cart`}
          >
            {product.inStock ? 'Add to cart' : 'Sold out'}
          </Button>
        </Group>
      </Stack>
    </Card>
  );
}
