import {
  Alert,
  Button,
  Code,
  Group,
  Paper,
  PasswordInput,
  Stack,
  Text,
  TextInput,
  Title,
} from '@mantine/core';
import { useState, type FormEvent } from 'react';
import { useLocation, useNavigate } from 'react-router';
import { errorMessage } from '../api/http';
import { useAuth } from './AuthProvider';

const demoAccounts = [
  { username: 'admin', password: 'admin123', description: 'manages the catalogue and imports' },
  { username: 'customer', password: 'customer123', description: 'shops and places orders' },
];

export function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      const session = await login(username, password);
      const from = (location.state as { from?: string } | null)?.from;
      navigate(from ?? (session.roles.includes('ADMIN') ? '/admin/products' : '/'), {
        replace: true,
      });
    } catch (failure) {
      setError(errorMessage(failure));
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <Stack maw={420} mx="auto" mt="xl">
      <Title order={2}>Sign in</Title>
      <Paper withBorder p="lg" component="form" onSubmit={submit}>
        <Stack>
          {error && (
            <Alert color="red" role="alert">
              {error}
            </Alert>
          )}
          <TextInput
            label="Username"
            autoComplete="username"
            value={username}
            onChange={(event) => setUsername(event.currentTarget.value)}
            required
          />
          <PasswordInput
            label="Password"
            visibilityToggleButtonProps={{ 'aria-label': 'Show or hide the password' }}
            autoComplete="current-password"
            value={password}
            onChange={(event) => setPassword(event.currentTarget.value)}
            required
          />
          <Button type="submit" loading={submitting}>
            Sign in
          </Button>
        </Stack>
      </Paper>
      <Paper withBorder p="md" bg="gray.0">
        <Text size="sm" fw={600} mb="xs">
          Local accounts
        </Text>
        <Stack gap="xs">
          {demoAccounts.map((account) => (
            <Group key={account.username} justify="space-between" wrap="nowrap">
              <Text size="sm">
                <Code>{account.username}</Code> / <Code>{account.password}</Code>{' '}
                {account.description}
              </Text>
              <Button
                size="compact-xs"
                variant="light"
                onClick={() => {
                  setUsername(account.username);
                  setPassword(account.password);
                }}
              >
                Use
              </Button>
            </Group>
          ))}
        </Stack>
      </Paper>
    </Stack>
  );
}
