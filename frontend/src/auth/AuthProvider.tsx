import { useQuery, useQueryClient } from '@tanstack/react-query';
import { createContext, useCallback, useContext, useMemo, type ReactNode } from 'react';
import { authApi } from '../api/endpoints';
import type { Role, Session } from '../api/types';

const ANONYMOUS: Session = { authenticated: false, username: null, roles: [] };
const SESSION_KEY = ['session'];

interface AuthContextValue {
  session: Session;
  loading: boolean;
  hasRole: (role: Role) => boolean;
  login: (username: string, password: string) => Promise<Session>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const { data, isPending } = useQuery({
    queryKey: SESSION_KEY,
    queryFn: authApi.session,
    staleTime: Infinity,
  });
  const session = data ?? ANONYMOUS;

  const login = useCallback(
    async (username: string, password: string) => {
      const signedIn = await authApi.login(username, password);
      queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== 'session' });
      queryClient.setQueryData(SESSION_KEY, signedIn);
      return signedIn;
    },
    [queryClient],
  );

  const logout = useCallback(async () => {
    await authApi.logout();
    queryClient.removeQueries({ predicate: (query) => query.queryKey[0] !== 'session' });
    queryClient.setQueryData(SESSION_KEY, ANONYMOUS);
  }, [queryClient]);

  const value = useMemo<AuthContextValue>(
    () => ({
      session,
      loading: isPending,
      hasRole: (role) => session.roles.includes(role),
      login,
      logout,
    }),
    [session, isPending, login, logout],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return context;
}
