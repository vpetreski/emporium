import {
  ActionIcon,
  AppShell,
  Badge,
  Burger,
  Button,
  Container,
  Group,
  Indicator,
  Menu,
  NavLink as MantineNavLink,
  Stack,
  Text,
  Title,
  UnstyledButton,
} from '@mantine/core';
import { useDisclosure } from '@mantine/hooks';
import { notifications } from '@mantine/notifications';
import {
  IconBuildingStore,
  IconFileImport,
  IconLogout,
  IconPackage,
  IconReceipt,
  IconShoppingCart,
  IconUser,
} from '@tabler/icons-react';
import type { ReactNode } from 'react';
import { Link, NavLink, Outlet, useNavigate } from 'react-router';
import { errorMessage } from '../api/http';
import type { Role } from '../api/types';
import { useAuth } from '../auth/AuthProvider';
import { useCart } from '../cart/CartProvider';

interface NavItem {
  to: string;
  label: string;
  icon: ReactNode;
  role?: Role;
}

const navItems: NavItem[] = [
  { to: '/', label: 'Shop', icon: <IconBuildingStore size={18} /> },
  { to: '/orders', label: 'My orders', icon: <IconReceipt size={18} />, role: 'CUSTOMER' },
  { to: '/admin/products', label: 'Products', icon: <IconPackage size={18} />, role: 'ADMIN' },
  { to: '/admin/imports', label: 'Imports', icon: <IconFileImport size={18} />, role: 'ADMIN' },
];

export function AppLayout() {
  const [opened, { toggle, close }] = useDisclosure();
  const { session, hasRole, logout } = useAuth();
  const { count } = useCart();
  const navigate = useNavigate();
  const visible = navItems.filter((item) => !item.role || hasRole(item.role));

  async function signOut() {
    try {
      await logout();
      navigate('/');
    } catch (error) {
      notifications.show({ color: 'red', title: 'Sign out failed', message: errorMessage(error) });
    }
  }

  return (
    <AppShell
      header={{ height: 64 }}
      navbar={{ width: 240, breakpoint: 'sm', collapsed: { desktop: true, mobile: !opened } }}
      padding="md"
    >
      <AppShell.Header>
        <Container size="xl" h="100%">
          <Group h="100%" justify="space-between" wrap="nowrap">
            <Group gap="lg" wrap="nowrap">
              <Burger
                opened={opened}
                onClick={toggle}
                hiddenFrom="sm"
                size="sm"
                aria-label="Toggle navigation"
              />
              <UnstyledButton component={Link} to="/" aria-label="Emporium home">
                <Title order={3} c="indigo.7">
                  Emporium
                </Title>
              </UnstyledButton>
              <Group gap={4} visibleFrom="sm">
                {visible.map((item) => (
                  <Button
                    key={item.to}
                    component={NavLink}
                    to={item.to}
                    end={item.to === '/'}
                    variant="subtle"
                    leftSection={item.icon}
                  >
                    {item.label}
                  </Button>
                ))}
              </Group>
            </Group>
            <Group gap="sm" wrap="nowrap">
              <Indicator label={count} size={18} disabled={count === 0} offset={4}>
                <ActionIcon
                  component={Link}
                  to="/cart"
                  variant="light"
                  size="lg"
                  aria-label={`Cart with ${count} items`}
                >
                  <IconShoppingCart size={20} />
                </ActionIcon>
              </Indicator>
              {session.authenticated ? (
                <Menu position="bottom-end" withinPortal>
                  <Menu.Target>
                    <Button variant="default" leftSection={<IconUser size={16} />}>
                      {session.username}
                    </Button>
                  </Menu.Target>
                  <Menu.Dropdown>
                    <Menu.Label>
                      <Group gap={4}>
                        {session.roles.map((role) => (
                          <Badge key={role} size="xs" variant="light">
                            {role}
                          </Badge>
                        ))}
                      </Group>
                    </Menu.Label>
                    <Menu.Item leftSection={<IconLogout size={16} />} onClick={signOut}>
                      Sign out
                    </Menu.Item>
                  </Menu.Dropdown>
                </Menu>
              ) : (
                <Button component={Link} to="/login" variant="filled">
                  Sign in
                </Button>
              )}
            </Group>
          </Group>
        </Container>
      </AppShell.Header>
      <AppShell.Navbar p="md">
        <Stack gap={4}>
          {visible.map((item) => (
            <MantineNavLink
              key={item.to}
              component={NavLink}
              to={item.to}
              label={item.label}
              leftSection={item.icon}
              onClick={close}
            />
          ))}
        </Stack>
      </AppShell.Navbar>
      <AppShell.Main>
        <Container size="xl">
          <Outlet />
        </Container>
        <Container size="xl" py="xl">
          <Text size="xs" c="dimmed" ta="center">
            Emporium. Prices in USD. Payments are simulated.
          </Text>
        </Container>
      </AppShell.Main>
    </AppShell>
  );
}
