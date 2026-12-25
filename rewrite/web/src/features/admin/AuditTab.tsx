import { useCallback, useEffect, useState } from 'react';
import {
  Box,
  Button,
  Paper,
  Stack,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  TextField,
  Typography,
} from '@mui/material';
import RefreshOutlinedIcon from '@mui/icons-material/RefreshOutlined';
import { ApiError } from '../../api/client';
import { StateBanner } from '../../components/common/StateBanner';
import { iamApi } from './iamApi';
import type { AuditLogEntryDto } from './types';

function formatInstant(iso: string): string {
  const date = new Date(iso);
  if (Number.isNaN(date.getTime())) return iso;
  return date.toLocaleString('ru-RU');
}

export function AuditTab() {
  const [items, setItems] = useState<AuditLogEntryDto[]>([]);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState<ApiError | null>(null);

  const [entityType, setEntityType] = useState('');
  const [action, setAction] = useState('');
  const [userId, setUserId] = useState('');

  const load = useCallback(
    async (cursor?: string | null, append = false) => {
      if (append) {
        setLoadingMore(true);
      } else {
        setLoading(true);
      }
      setError(null);
      try {
        const page = await iamApi.listAudit({
          entityType: entityType.trim() || undefined,
          action: action.trim() || undefined,
          userId: userId.trim() || undefined,
          cursor: cursor ?? undefined,
          limit: 50,
        });
        setItems((prev) => (append ? [...prev, ...page.items] : page.items));
        setNextCursor(page.nextCursor);
      } catch (err) {
        setError(
          err instanceof ApiError
            ? err
            : new ApiError({ status: 0, code: 'ERROR', message: 'Не удалось загрузить журнал аудита' }),
        );
      } finally {
        setLoading(false);
        setLoadingMore(false);
      }
    },
    [entityType, action, userId],
  );

  useEffect(() => {
    void load(null, false);
  }, [load]);

  const handleFilterSubmit = (event: React.FormEvent) => {
    event.preventDefault();
    void load(null, false);
  };

  return (
    <Stack spacing={3}>
      <Box
        component="form"
        onSubmit={handleFilterSubmit}
        sx={{ display: 'flex', flexWrap: 'wrap', gap: 2, alignItems: 'center' }}
      >
        <TextField
          size="small"
          label="Тип сущности"
          placeholder="USER, ROLE, DEPARTMENT"
          value={entityType}
          onChange={(e) => setEntityType(e.target.value)}
        />
        <TextField
          size="small"
          label="Действие"
          placeholder="CREATE, UPDATE, DELETE"
          value={action}
          onChange={(e) => setAction(e.target.value)}
        />
        <TextField
          size="small"
          label="ID пользователя"
          value={userId}
          onChange={(e) => setUserId(e.target.value)}
        />
        <Button type="submit" variant="outlined" size="small">
          Применить
        </Button>
        <Button
          type="button"
          variant="text"
          size="small"
          startIcon={<RefreshOutlinedIcon />}
          onClick={() => void load(null, false)}
        >
          Обновить
        </Button>
      </Box>

      {loading && <StateBanner kind="loading" title="Загрузка журнала аудита…" />}

      {!loading && error && (
        <StateBanner
          kind={error.isForbidden ? 'forbidden' : 'error'}
          description={error.message}
          traceId={error.traceId}
          onRetry={() => void load(null, false)}
        />
      )}

      {!loading && !error && items.length === 0 && (
        <StateBanner
          kind={entityType || action || userId ? 'no-matches' : 'empty'}
          title="Записи аудита не найдены"
        />
      )}

      {!loading && !error && items.length > 0 && (
        <Paper variant="outlined">
          <TableContainer>
            <Table size="small" aria-label="Журнал аудита">
              <TableHead>
                <TableRow>
                  <TableCell>Дата и время</TableCell>
                  <TableCell>Пользователь</TableCell>
                  <TableCell>Действие</TableCell>
                  <TableCell>Сущность</TableCell>
                  <TableCell>ID</TableCell>
                  <TableCell>Подробности</TableCell>
                </TableRow>
              </TableHead>
              <TableBody>
                {items.map((entry) => (
                  <TableRow key={entry.id} hover>
                    <TableCell sx={{ whiteSpace: 'nowrap' }}>{formatInstant(entry.createdAt)}</TableCell>
                    <TableCell>{entry.userLogin ?? entry.userId ?? '—'}</TableCell>
                    <TableCell>{entry.action}</TableCell>
                    <TableCell>{entry.entityType}</TableCell>
                    <TableCell>{entry.entityId}</TableCell>
                    <TableCell>
                      <Typography
                        variant="caption"
                        component="span"
                        sx={{ fontFamily: 'monospace', wordBreak: 'break-all' }}
                      >
                        {entry.payload ?? '—'}
                      </Typography>
                    </TableCell>
                  </TableRow>
                ))}
              </TableBody>
            </Table>
          </TableContainer>
          {nextCursor && (
            <Box sx={{ p: 2, display: 'flex', justifyContent: 'center' }}>
              <Button
                variant="outlined"
                size="small"
                disabled={loadingMore}
                onClick={() => void load(nextCursor, true)}
              >
                {loadingMore ? 'Загрузка…' : 'Загрузить ещё'}
              </Button>
            </Box>
          )}
        </Paper>
      )}
    </Stack>
  );
}
