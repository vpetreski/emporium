import { MantineProvider } from '@mantine/core';
import { Notifications } from '@mantine/notifications';
import { QueryClientProvider } from '@tanstack/react-query';
import { useState } from 'react';
import { createBrowserRouter, RouterProvider } from 'react-router';
import { AuthProvider } from './auth/AuthProvider';
import { LoginPage } from './auth/LoginPage';
import { RequireRole } from './auth/RequireRole';
import { CartProvider } from './cart/CartProvider';
import { AppLayout } from './layout/AppLayout';
import { NotFoundPage } from './layout/NotFoundPage';
import { createQueryClient } from './queryClient';
import { ShopPage } from './shop/ShopPage';
import { ProductDetailPage } from './shop/ProductDetailPage';
import { CartPage } from './cart/CartPage';
import { CheckoutPage } from './checkout/CheckoutPage';
import { OrdersPage } from './orders/OrdersPage';
import { OrderPage } from './orders/OrderPage';
import { AdminProductsPage } from './admin/AdminProductsPage';
import { ImportPage } from './admin/ImportPage';
import { theme } from './theme';

const router = createBrowserRouter([
  {
    element: <AppLayout />,
    children: [
      { path: 'login', element: <LoginPage /> },
      { index: true, element: <ShopPage /> },
      { path: 'products/:id', element: <ProductDetailPage /> },
      { path: 'cart', element: <CartPage /> },
      {
        path: 'checkout',
        element: (
          <RequireRole role="CUSTOMER">
            <CheckoutPage />
          </RequireRole>
        ),
      },
      {
        path: 'orders',
        element: (
          <RequireRole role="CUSTOMER">
            <OrdersPage />
          </RequireRole>
        ),
      },
      {
        path: 'orders/:id',
        element: (
          <RequireRole role="CUSTOMER">
            <OrderPage />
          </RequireRole>
        ),
      },
      {
        path: 'admin/products',
        element: (
          <RequireRole role="ADMIN">
            <AdminProductsPage />
          </RequireRole>
        ),
      },
      {
        path: 'admin/imports',
        element: (
          <RequireRole role="ADMIN">
            <ImportPage />
          </RequireRole>
        ),
      },
      {
        path: 'admin/imports/:id',
        element: (
          <RequireRole role="ADMIN">
            <ImportPage />
          </RequireRole>
        ),
      },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]);

export function App() {
  const [queryClient] = useState(createQueryClient);
  return (
    <MantineProvider theme={theme}>
      <Notifications position="top-right" />
      <QueryClientProvider client={queryClient}>
        <AuthProvider>
          <CartProvider>
            <RouterProvider router={router} />
          </CartProvider>
        </AuthProvider>
      </QueryClientProvider>
    </MantineProvider>
  );
}
