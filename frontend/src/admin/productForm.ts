import type { Product, ProductInput } from '../api/types';

export interface ProductFormValues {
  sku: string;
  name: string;
  description: string;
  category: string;
  price: string;
  stock: number | string;
  weightKg: string;
}

export const emptyForm: ProductFormValues = {
  sku: '',
  name: '',
  description: '',
  category: '',
  price: '',
  stock: 0,
  weightKg: '',
};

export function toFormValues(product: Product): ProductFormValues {
  return {
    sku: product.sku,
    name: product.name,
    description: product.description,
    category: product.category,
    price: product.price,
    stock: product.stock,
    weightKg: product.weightKg ?? '',
  };
}

export function toInput(values: ProductFormValues): ProductInput {
  return {
    sku: values.sku,
    name: values.name,
    description: values.description,
    category: values.category,
    price: values.price.trim(),
    stock: typeof values.stock === 'number' ? values.stock : Number.NaN,
    weightKg: values.weightKg.trim() === '' ? null : values.weightKg.trim(),
  };
}
