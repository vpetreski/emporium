import {
  Alert,
  Button,
  Code,
  Divider,
  Grid,
  Group,
  Paper,
  Select,
  Skeleton,
  Stack,
  Table,
  Text,
  TextInput,
  Title,
} from '@mantine/core';
import { IconCreditCard } from '@tabler/icons-react';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useRef, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router';
import { orderApi } from '../api/endpoints';
import { ApiError, errorMessage } from '../api/http';
import type { CheckoutRequest } from '../api/types';
import { useCart } from '../cart/CartProvider';
import { newIdempotencyKey } from '../lib/ids';
import { formatMoney } from '../lib/money';
import { formatCardNumber, isLuhnValid, testCards } from './testCards';

const months = Array.from({ length: 12 }, (_, index) => String(index + 1).padStart(2, '0'));
const thisYear = new Date().getFullYear();
const years = Array.from({ length: 10 }, (_, index) => String(thisYear + index));

export function CheckoutPage() {
  const cart = useCart();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const idempotencyKey = useRef(newIdempotencyKey());
  const [number, setNumber] = useState('');
  const [holderName, setHolderName] = useState('');
  const [expiryMonth, setExpiryMonth] = useState<string | null>('12');
  const [expiryYear, setExpiryYear] = useState<string | null>(String(thisYear + 2));
  const [cvc, setCvc] = useState('');

  const quote = useQuery({
    queryKey: ['quote', cart.lines],
    queryFn: () => orderApi.quote(cart.lines),
    enabled: cart.lines.length > 0,
  });

  const checkout = useMutation({
    mutationFn: (body: CheckoutRequest) => orderApi.checkout(body, idempotencyKey.current),
    onSuccess: (order) => {
      idempotencyKey.current = newIdempotencyKey();
      cart.clear();
      queryClient.invalidateQueries({ queryKey: ['search'] });
      queryClient.invalidateQueries({ queryKey: ['orders'] });
      navigate(`/orders/${order.id}`, { state: { placed: true } });
    },
    onError: (error) => {
      if (error instanceof ApiError) {
        idempotencyKey.current = newIdempotencyKey();
        if (error.code === 'PRICE_CHANGED' || error.code === 'INSUFFICIENT_STOCK') {
          queryClient.invalidateQueries({ queryKey: ['quote'] });
        }
      }
    },
  });

  if (cart.lines.length === 0) {
    return (
      <Alert color="gray" title="Nothing to check out">
        <Button component={Link} to="/" variant="light" mt="xs">
          Browse products
        </Button>
      </Alert>
    );
  }

  const cardInvalid = number.trim() !== '' && !isLuhnValid(number);

  function submit(event: FormEvent) {
    event.preventDefault();
    if (!quote.data) {
      return;
    }
    checkout.mutate({
      lines: cart.lines,
      expectedTotal: quote.data.total,
      card: {
        number,
        holderName,
        cvc,
        expiryMonth: Number(expiryMonth),
        expiryYear: Number(expiryYear),
      },
    });
  }

  return (
    <Stack>
      <Title order={2}>Checkout</Title>
      <Grid gap="lg">
        <Grid.Col span={{ base: 12, md: 7 }}>
          <Paper withBorder p="lg" component="form" onSubmit={submit}>
            <Stack>
              <Title order={4}>Payment</Title>
              {checkout.isError && (
                <Alert color="red" title="The order was not placed" role="alert">
                  {errorMessage(checkout.error)}
                </Alert>
              )}
              <TextInput
                label="Card number"
                autoComplete="cc-number"
                inputMode="numeric"
                leftSection={<IconCreditCard size={16} />}
                value={number}
                error={cardInvalid ? 'This card number is not valid' : undefined}
                onChange={(event) => setNumber(formatCardNumber(event.currentTarget.value))}
                required
              />
              <TextInput
                label="Name on card"
                autoComplete="cc-name"
                value={holderName}
                onChange={(event) => setHolderName(event.currentTarget.value)}
                required
              />
              <Group grow>
                <Select
                  label="Expiry month"
                  data={months}
                  value={expiryMonth}
                  onChange={setExpiryMonth}
                  allowDeselect={false}
                />
                <Select
                  label="Expiry year"
                  data={years}
                  value={expiryYear}
                  onChange={setExpiryYear}
                  allowDeselect={false}
                />
                <TextInput
                  label="CVC"
                  autoComplete="cc-csc"
                  inputMode="numeric"
                  maxLength={4}
                  value={cvc}
                  onChange={(event) => setCvc(event.currentTarget.value.replace(/\D/g, ''))}
                  required
                />
              </Group>
              <Button
                type="submit"
                size="md"
                loading={checkout.isPending}
                disabled={!quote.data?.purchasable || cardInvalid}
              >
                {quote.data ? `Pay ${formatMoney(quote.data.total)}` : 'Pay'}
              </Button>
            </Stack>
          </Paper>
          <Paper withBorder p="md" mt="md" bg="gray.0">
            <Text fw={600} size="sm" mb="xs">
              Test cards (payments are simulated; any future expiry date and CVC work)
            </Text>
            <Stack gap="xs">
              {testCards.map((card) => (
                <Group key={card.number} justify="space-between">
                  <Text size="sm">
                    <Code>{card.number}</Code> {card.outcome}
                  </Text>
                  <Button
                    size="compact-xs"
                    variant="light"
                    onClick={() => {
                      setNumber(card.number);
                      setHolderName((name) => name || 'Test Customer');
                      setCvc((value) => value || '123');
                    }}
                  >
                    Use
                  </Button>
                </Group>
              ))}
            </Stack>
          </Paper>
        </Grid.Col>
        <Grid.Col span={{ base: 12, md: 5 }}>
          <Paper withBorder p="lg">
            <Title order={4} mb="sm">
              Order summary
            </Title>
            {!quote.data ? (
              <Skeleton h={120} />
            ) : (
              <>
                <Table>
                  <Table.Tbody>
                    {quote.data.lines.map((line) => (
                      <Table.Tr key={line.productId}>
                        <Table.Td>
                          {line.quantity} x {line.name}
                        </Table.Td>
                        <Table.Td ta="right">
                          {line.lineTotal ? formatMoney(line.lineTotal) : '-'}
                        </Table.Td>
                      </Table.Tr>
                    ))}
                  </Table.Tbody>
                </Table>
                <Divider my="sm" />
                <Group justify="space-between">
                  <Text fw={600}>Total</Text>
                  <Text fw={700} size="lg">
                    {formatMoney(quote.data.total)}
                  </Text>
                </Group>
                {!quote.data.purchasable && (
                  <Alert color="orange" mt="sm">
                    Some items are no longer available. <Link to="/cart">Review your cart</Link>.
                  </Alert>
                )}
              </>
            )}
          </Paper>
        </Grid.Col>
      </Grid>
    </Stack>
  );
}
