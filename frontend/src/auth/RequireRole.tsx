import { Alert, Center, Loader } from '@mantine/core';
import type { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router';
import type { Role } from '../api/types';
import { useAuth } from './AuthProvider';

const roleNames: Record<Role, string> = { ADMIN: 'an administrator', CUSTOMER: 'a customer' };

export function RequireRole({ role, children }: { role: Role; children: ReactNode }) {
  const { session, loading, hasRole } = useAuth();
  const location = useLocation();
  if (loading) {
    return (
      <Center py="xl">
        <Loader />
      </Center>
    );
  }
  if (!session.authenticated) {
    return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />;
  }
  if (!hasRole(role)) {
    return (
      <Alert color="red" title="Not available for this account">
        This page is for {roleNames[role]}. Sign out and sign in with a different account.
      </Alert>
    );
  }
  return children;
}
