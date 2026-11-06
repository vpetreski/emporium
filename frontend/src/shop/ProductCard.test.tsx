import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it, vi } from 'vitest';
import type { ProductHit } from '../api/types';
import { renderWithProviders } from '../test/render';
import { ProductCard } from './ProductCard';

const product: ProductHit = {
  id: 'p1',
  sku: 'RS-001',
  name: 'Running Shoes',
  description: 'Lightweight running shoes',
  category: 'Footwear',
  price: '94.99',
  currency: 'USD',
  stock: 3,
  inStock: true,
};

describe('ProductCard', () => {
  it('shows the price, stock level and adds the product to the cart', async () => {
    const onAdd = vi.fn();
    renderWithProviders(<ProductCard product={product} onAdd={onAdd} />);

    expect(screen.getByText('$94.99')).toBeInTheDocument();
    expect(screen.getByText('Only 3 left')).toBeInTheDocument();
    await userEvent.click(screen.getByRole('button', { name: 'Add Running Shoes to cart' }));
    expect(onAdd).toHaveBeenCalledWith(product);
  });

  it('disables purchase when the product is sold out', () => {
    renderWithProviders(
      <ProductCard product={{ ...product, stock: 0, inStock: false }} onAdd={vi.fn()} />,
    );

    expect(screen.getByRole('button', { name: 'Add Running Shoes to cart' })).toBeDisabled();
    expect(screen.getByText('Out of stock')).toBeInTheDocument();
  });

  it('renders stored markup as inert text', () => {
    const name = '<img src=x onerror="alert(1)">';
    const { container } = renderWithProviders(
      <ProductCard product={{ ...product, name }} onAdd={vi.fn()} />,
    );

    expect(screen.getByText(name)).toBeInTheDocument();
    expect(container.querySelector('img')).toBeNull();
  });
});
