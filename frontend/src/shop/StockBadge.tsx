import { Badge } from '@mantine/core';

export const LOW_STOCK = 10;

export function StockBadge({ stock }: { stock: number }) {
  if (stock <= 0) {
    return (
      <Badge color="red" variant="light">
        Out of stock
      </Badge>
    );
  }
  if (stock <= LOW_STOCK) {
    return (
      <Badge color="orange" variant="light">
        Only {stock} left
      </Badge>
    );
  }
  return (
    <Badge color="teal" variant="light">
      In stock
    </Badge>
  );
}
