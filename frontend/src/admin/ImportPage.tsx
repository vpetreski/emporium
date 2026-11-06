import {
  Alert,
  Anchor,
  Badge,
  Button,
  FileInput,
  Group,
  Pagination,
  Paper,
  Skeleton,
  Stack,
  Switch,
  Table,
  Text,
  Title,
} from '@mantine/core';
import { notifications } from '@mantine/notifications';
import { IconFileSpreadsheet } from '@tabler/icons-react';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router';
import { importApi } from '../api/endpoints';
import { errorMessage } from '../api/http';
import { formatDateTime } from '../lib/dates';
import { ImportReport } from './ImportReport';

const MAX_FILE_SIZE = 5 * 1024 * 1024;

export function ImportPage() {
  const { id } = useParams();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const [file, setFile] = useState<File | null>(null);
  const [strict, setStrict] = useState(false);
  const [historyPage, setHistoryPage] = useState(0);

  const job = useQuery({
    queryKey: ['imports', id],
    queryFn: () => importApi.job(id ?? ''),
    enabled: Boolean(id),
  });
  const history = useQuery({
    queryKey: ['imports', 'history', historyPage],
    queryFn: () => importApi.history(historyPage),
    placeholderData: keepPreviousData,
  });

  const validate = useMutation({
    mutationFn: () => importApi.validate(file as File, strict),
    onSuccess: (validated) => {
      queryClient.setQueryData(['imports', validated.id], validated);
      queryClient.invalidateQueries({ queryKey: ['imports', 'history'] });
      setFile(null);
      navigate(`/admin/imports/${validated.id}`);
    },
  });

  const apply = useMutation({
    mutationFn: (jobId: string) => importApi.apply(jobId),
    onSuccess: (applied) => {
      queryClient.setQueryData(['imports', applied.id], applied);
      queryClient.invalidateQueries({ queryKey: ['imports', 'history'] });
      queryClient.invalidateQueries({ queryKey: ['search'] });
      queryClient.invalidateQueries({ queryKey: ['categories'] });
      queryClient.invalidateQueries({ queryKey: ['admin-products'] });
      notifications.show({
        color: 'teal',
        title: 'Import applied',
        message: `${applied.counts.create} created, ${applied.counts.update} updated, ${applied.counts.unchanged} unchanged`,
      });
    },
    onError: (error) =>
      notifications.show({ color: 'red', title: 'Import failed', message: errorMessage(error) }),
  });

  const tooLarge = file !== null && file.size > MAX_FILE_SIZE;

  return (
    <Stack>
      <Title order={2}>Import products</Title>
      <Paper withBorder p="md">
        <Stack>
          <Text size="sm" c="dimmed">
            Upload a UTF-8 CSV with the columns name, sku, description, category, price, stock and
            weight_kg. The file is validated first; nothing changes until you apply it.
          </Text>
          <Group align="flex-end">
            <FileInput
              label="CSV file"
              placeholder="Choose a file"
              accept=".csv,text/csv"
              leftSection={<IconFileSpreadsheet size={16} />}
              value={file}
              onChange={setFile}
              error={tooLarge ? 'Files are limited to 5 MB' : undefined}
              clearable
              style={{ flexGrow: 1 }}
            />
            <Switch
              label="Strict mode (all rows or none)"
              checked={strict}
              onChange={(event) => setStrict(event.currentTarget.checked)}
              mb={8}
            />
            <Button
              onClick={() => validate.mutate()}
              disabled={!file || tooLarge}
              loading={validate.isPending}
            >
              Validate file
            </Button>
          </Group>
          {validate.isError && <Alert color="red">{errorMessage(validate.error)}</Alert>}
        </Stack>
      </Paper>

      {id &&
        (job.isPending ? (
          <Skeleton h={300} />
        ) : job.isError ? (
          <Alert color="red">{errorMessage(job.error)}</Alert>
        ) : (
          <ImportReport
            job={job.data}
            reportUrl={importApi.reportUrl(job.data.id)}
            applying={apply.isPending}
            onApply={() => apply.mutate(job.data.id)}
          />
        ))}

      <Title order={3} mt="lg">
        Import history
      </Title>
      {history.data && history.data.totalItems === 0 ? (
        <Text c="dimmed">No files have been imported yet.</Text>
      ) : (
        history.data && (
          <Paper withBorder>
            <Table.ScrollContainer minWidth={720}>
              <Table highlightOnHover>
                <Table.Thead>
                  <Table.Tr>
                    <Table.Th>File</Table.Th>
                    <Table.Th>Uploaded</Table.Th>
                    <Table.Th>Status</Table.Th>
                    <Table.Th ta="right">Rows</Table.Th>
                    <Table.Th ta="right">Rejected</Table.Th>
                    <Table.Th ta="right">Warnings</Table.Th>
                  </Table.Tr>
                </Table.Thead>
                <Table.Tbody>
                  {history.data.items.map((item) => (
                    <Table.Tr key={item.id}>
                      <Table.Td>
                        <Anchor component={Link} to={`/admin/imports/${item.id}`}>
                          {item.fileName}
                        </Anchor>
                      </Table.Td>
                      <Table.Td>
                        {formatDateTime(item.createdAt)} by {item.createdBy}
                      </Table.Td>
                      <Table.Td>
                        <Badge variant="light">{item.status}</Badge>
                      </Table.Td>
                      <Table.Td ta="right">{item.counts.totalRows}</Table.Td>
                      <Table.Td ta="right">{item.counts.rejected}</Table.Td>
                      <Table.Td ta="right">{item.counts.warnings}</Table.Td>
                    </Table.Tr>
                  ))}
                </Table.Tbody>
              </Table>
            </Table.ScrollContainer>
            {history.data.totalPages > 1 && (
              <Group justify="center" p="md">
                <Pagination
                  total={history.data.totalPages}
                  value={historyPage + 1}
                  onChange={(next) => setHistoryPage(next - 1)}
                />
              </Group>
            )}
          </Paper>
        )
      )}
    </Stack>
  );
}
