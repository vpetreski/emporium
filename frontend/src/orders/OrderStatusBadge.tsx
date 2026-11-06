import { Badge } from '@mantine/core';
import type { OrderStatus } from '../api/types';

const appearance: Record<OrderStatus, { color: string; label: string }> = {
  PAID: { color: 'teal', label: 'Paid' },
  PAYMENT_FAILED: { color: 'red', label: 'Payment failed' },
  PENDING_PAYMENT: { color: 'yellow', label: 'Awaiting payment' },
};

export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  const { color, label } = appearance[status];
  return (
    <Badge color={color} variant="light">
      {label}
    </Badge>
  );
}
