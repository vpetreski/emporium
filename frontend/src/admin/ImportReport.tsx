import {
  Alert,
  Anchor,
  Badge,
  Button,
  Group,
  List,
  Paper,
  SegmentedControl,
  SimpleGrid,
  Stack,
  Table,
  Text,
  Title,
} from '@mantine/core';
import { IconDownload } from '@tabler/icons-react';
import { useState } from 'react';
import type { ImportCounts, ImportJob, RowOutcome } from '../api/types';
import { formatDateTime } from '../lib/dates';

const outcomeColors: Record<RowOutcome, string> = {
  CREATE: 'teal',
  UPDATE: 'blue',
  UNCHANGED: 'gray',
  SUPERSEDED: 'yellow',
  REJECTED: 'red',
  SKIPPED: 'gray',
};

function countTiles(counts: ImportCounts, applied: boolean) {
  return [
    { label: 'Rows', value: counts.totalRows },
    { label: applied ? 'Created' : 'Will create', value: counts.create },
    { label: applied ? 'Updated' : 'Will update', value: counts.update },
    { label: 'Unchanged', value: counts.unchanged },
    { label: 'Superseded', value: counts.superseded },
    { label: 'Rejected', value: counts.rejected },
    { label: 'Blank, skipped', value: counts.skipped },
    { label: 'Warnings', value: counts.warnings },
  ];
}

interface ImportReportProps {
  job: ImportJob;
  reportUrl: string;
  applying: boolean;
  onApply: () => void;
}

export function ImportReport({ job, reportUrl, applying, onApply }: ImportReportProps) {
  const [filter, setFilter] = useState<'issues' | 'all'>('issues');
  const applied = job.status === 'APPLIED';
  const rows = filter === 'all' ? job.rows : job.rows.filter((row) => row.issues.length > 0);

  return (
    <Stack>
      <Group justify="space-between" align="flex-start">
        <Stack gap={2}>
          <Title order={3}>{job.fileName}</Title>
          <Text size="sm" c="dimmed">
            Uploaded by {job.createdBy} on {formatDateTime(job.createdAt)}
            {job.strict ? ', strict mode (all rows or none)' : ', partial mode (valid rows only)'}
          </Text>
        </Stack>
        <Badge
          size="lg"
          color={applied ? 'teal' : job.status === 'REJECTED' ? 'red' : 'blue'}
          variant="light"
        >
          {job.status}
        </Badge>
      </Group>

      {job.status === 'VALIDATED' && (
        <Alert color={job.canApply ? 'blue' : 'orange'}>
          {job.canApply
            ? 'Nothing has been written yet. Review the report, then apply it to update the catalogue.'
            : 'Strict mode applies all rows or none, and this file has rejected rows. Fix them and upload the file again, or upload it in partial mode.'}
        </Alert>
      )}
      {applied && job.appliedAt && (
        <Alert color="teal">
          Applied by {job.appliedBy} on {formatDateTime(job.appliedAt)}.
        </Alert>
      )}
      {job.fileIssues.map((issue, index) => (
        <Alert
          key={`${issue.code}-${index}`}
          color={issue.severity === 'ERROR' ? 'red' : 'yellow'}
          title={issue.code}
        >
          {issue.message}
        </Alert>
      ))}

      {job.status !== 'REJECTED' && (
        <SimpleGrid cols={{ base: 2, sm: 4 }} role="region" aria-label="Import summary">
          {countTiles(job.counts, applied).map((tile) => (
            <Paper key={tile.label} withBorder p="sm">
              <Text size="xs" c="dimmed" tt="uppercase" fw={600}>
                {tile.label}
              </Text>
              <Text size="xl" fw={700}>
                {tile.value}
              </Text>
            </Paper>
          ))}
        </SimpleGrid>
      )}

      <Group justify="space-between">
        <Group>
          {job.canApply && (
            <Button onClick={onApply} loading={applying}>
              Apply import
            </Button>
          )}
          <Button
            component="a"
            href={reportUrl}
            download
            variant="default"
            leftSection={<IconDownload size={16} />}
          >
            Download issues (CSV)
          </Button>
        </Group>
        {job.rows.length > 0 && (
          <SegmentedControl
            value={filter}
            onChange={(value) => setFilter(value as 'issues' | 'all')}
            data={[
              { value: 'issues', label: 'Rows with issues' },
              { value: 'all', label: 'All rows' },
            ]}
          />
        )}
      </Group>

      {job.rows.length > 0 && (
        <Paper withBorder>
          <Table.ScrollContainer minWidth={720}>
            <Table verticalSpacing="xs" aria-label="Import rows">
              <Table.Thead>
                <Table.Tr>
                  <Table.Th>Line</Table.Th>
                  <Table.Th>SKU</Table.Th>
                  <Table.Th>Name</Table.Th>
                  <Table.Th>Outcome</Table.Th>
                  <Table.Th>Details</Table.Th>
                </Table.Tr>
              </Table.Thead>
              <Table.Tbody>
                {rows.map((row) => (
                  <Table.Tr key={row.line}>
                    <Table.Td>{row.line}</Table.Td>
                    <Table.Td ff="monospace">{row.sku ?? '-'}</Table.Td>
                    <Table.Td>{row.name ?? '-'}</Table.Td>
                    <Table.Td>
                      <Badge color={outcomeColors[row.outcome]} variant="light">
                        {row.outcome}
                      </Badge>
                    </Table.Td>
                    <Table.Td>
                      {row.outcome === 'SKIPPED' && row.issues.length === 0 ? (
                        <Text size="sm" c="dimmed">
                          Blank row
                        </Text>
                      ) : (
                        <List size="sm" spacing={2}>
                          {row.issues.map((issue, index) => (
                            <List.Item key={index}>
                              <Text
                                span
                                size="sm"
                                c={issue.severity === 'ERROR' ? 'red.7' : 'yellow.8'}
                                fw={600}
                              >
                                {issue.severity === 'ERROR' ? 'Error' : 'Warning'}
                              </Text>{' '}
                              {issue.message}
                              {issue.value !== null && issue.value !== '' && (
                                <Text span size="xs" c="dimmed">
                                  {' '}
                                  (value: <code>{issue.value}</code>)
                                </Text>
                              )}
                            </List.Item>
                          ))}
                        </List>
                      )}
                    </Table.Td>
                  </Table.Tr>
                ))}
              </Table.Tbody>
            </Table>
          </Table.ScrollContainer>
          {rows.length === 0 && (
            <Text p="md" c="dimmed">
              No rows with issues. <Anchor onClick={() => setFilter('all')}>Show all rows</Anchor>
            </Text>
          )}
        </Paper>
      )}
    </Stack>
  );
}
