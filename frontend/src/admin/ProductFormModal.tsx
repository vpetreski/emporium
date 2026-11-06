import {
  Alert,
  Autocomplete,
  Button,
  Group,
  Modal,
  NumberInput,
  Stack,
  Textarea,
  TextInput,
} from '@mantine/core';
import { useQuery } from '@tanstack/react-query';
import { useState, type FormEvent } from 'react';
import { catalogApi } from '../api/endpoints';
import { ApiError, errorMessage } from '../api/http';
import type { Product } from '../api/types';
import { emptyForm, toFormValues, toInput, type ProductFormValues } from './productForm';

interface ProductFormModalProps {
  product: Product | null;
  opened: boolean;
  onClose: () => void;
  onSaved: (product: Product) => void;
}

export function ProductFormModal({ product, opened, onClose, onSaved }: ProductFormModalProps) {
  const [current, setCurrent] = useState<Product | null>(product);
  const [values, setValues] = useState<ProductFormValues>(
    product ? toFormValues(product) : emptyForm,
  );
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [error, setError] = useState<ApiError | Error | null>(null);
  const [saving, setSaving] = useState(false);
  const categories = useQuery({ queryKey: ['categories'], queryFn: catalogApi.categories });

  const set = (field: keyof ProductFormValues) => (value: string | number) =>
    setValues((previous) => ({ ...previous, [field]: value }));

  async function reloadLatest() {
    if (!current) {
      return;
    }
    const latest = await catalogApi.product(current.id);
    setCurrent(latest);
    setValues(toFormValues(latest));
    setError(null);
    setFieldErrors({});
  }

  async function submit(event: FormEvent) {
    event.preventDefault();
    setSaving(true);
    setError(null);
    setFieldErrors({});
    try {
      const input = toInput(values);
      const saved = current
        ? await catalogApi.update(current, input)
        : await catalogApi.create(input);
      onSaved(saved);
    } catch (failure) {
      if (failure instanceof ApiError && failure.problem.errors) {
        setFieldErrors(
          Object.fromEntries(failure.problem.errors.map((item) => [item.field, item.message])),
        );
      }
      setError(failure instanceof Error ? failure : new Error(errorMessage(failure)));
    } finally {
      setSaving(false);
    }
  }

  const conflict = error instanceof ApiError && error.code === 'VERSION_MISMATCH';

  return (
    <Modal
      opened={opened}
      onClose={onClose}
      title={current ? `Edit ${current.sku}` : 'New product'}
      size="lg"
    >
      <form onSubmit={submit} noValidate>
        <Stack>
          {conflict ? (
            <Alert color="orange" title="This product was changed by someone else" role="alert">
              Your changes were not saved, so nothing was overwritten. Reload the latest version and
              apply your edits again.
              <Group mt="sm">
                <Button size="xs" variant="white" color="orange" onClick={reloadLatest}>
                  Reload latest version
                </Button>
              </Group>
            </Alert>
          ) : (
            error && (
              <Alert color="red" role="alert">
                {error.message}
              </Alert>
            )
          )}
          <Group grow align="flex-start">
            <TextInput
              label="SKU"
              value={values.sku}
              onChange={(event) => set('sku')(event.currentTarget.value)}
              error={fieldErrors.sku && `SKU ${fieldErrors.sku}`}
              required
            />
            <Autocomplete
              label="Category"
              data={(categories.data ?? []).map((category) => category.name)}
              value={values.category}
              onChange={set('category')}
              error={fieldErrors.category && `Category ${fieldErrors.category}`}
              required
            />
          </Group>
          <TextInput
            label="Name"
            value={values.name}
            onChange={(event) => set('name')(event.currentTarget.value)}
            error={fieldErrors.name && `Name ${fieldErrors.name}`}
            required
          />
          <Textarea
            label="Description"
            autosize
            minRows={3}
            value={values.description}
            onChange={(event) => set('description')(event.currentTarget.value)}
            error={fieldErrors.description && `Description ${fieldErrors.description}`}
          />
          <Group grow align="flex-start">
            <TextInput
              label="Price (USD)"
              inputMode="decimal"
              leftSection="$"
              value={values.price}
              onChange={(event) => set('price')(event.currentTarget.value)}
              error={fieldErrors.price && `Price ${fieldErrors.price}`}
              required
            />
            <NumberInput
              label="Stock"
              min={0}
              allowDecimal={false}
              value={values.stock}
              onChange={set('stock')}
              error={fieldErrors.stock && `Stock ${fieldErrors.stock}`}
              required
            />
            <TextInput
              label="Weight (kg)"
              inputMode="decimal"
              value={values.weightKg}
              onChange={(event) => set('weightKg')(event.currentTarget.value)}
              error={fieldErrors.weightKg && `Weight ${fieldErrors.weightKg}`}
            />
          </Group>
          <Group justify="flex-end">
            <Button variant="default" onClick={onClose}>
              Cancel
            </Button>
            <Button type="submit" loading={saving} disabled={conflict}>
              {current ? 'Save changes' : 'Create product'}
            </Button>
          </Group>
        </Stack>
      </form>
    </Modal>
  );
}
