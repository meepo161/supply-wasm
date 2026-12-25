import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  MenuItem,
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
import RefreshIcon from '@mui/icons-material/Refresh';
import SettingsOutlinedIcon from '@mui/icons-material/SettingsOutlined';
import HistoryOutlinedIcon from '@mui/icons-material/HistoryOutlined';
import { ApiError } from '../../api/client';
import { StateBanner } from '../../components/common/StateBanner';
import { StatusBadge } from '../../components/common/StatusBadge';
import { projectsApi } from './projectsApi';
import {
  CONTRACT_POINT_NAMES,
  CONTRACT_STATUS_META,
  type ContractPointDto,
  type ContractScheduleDto,
  type ContractStatus,
  buildLeadSummary,
  formatDateRu,
  formatDateTimeRu,
  formatLeadName,
  sortContractSchedules,
} from './projectsTypes';
import {
  ContractHistoryDialog,
  ContractPointCommandDialog,
  ContractSettingsDialog,
} from './ContractScheduleDialogs';

const REFRESH_INTERVAL_MS = 60_000;

interface ContractBoardTabProps {
  onOpenProject?: (projectId: string) => void;
}

export function ContractBoardTab({ onOpenProject }: ContractBoardTabProps) {
  const [schedules, setSchedules] = useState<ContractScheduleDto[]>([]);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [initialError, setInitialError] = useState<{
    message: string;
    traceId?: string;
    forbidden?: boolean;
  } | null>(null);
  const [refreshError, setRefreshError] = useState<string | null>(null);
  const [lastUpdatedAt, setLastUpdatedAt] = useState<string | null>(null);

  const [leadFilter, setLeadFilter] = useState('');
  const [statusFilter, setStatusFilter] = useState<ContractStatus | ''>('');
  const [search, setSearch] = useState('');

  const [cmdTarget, setCmdTarget] = useState<{
    schedule: ContractScheduleDto;
    point: ContractPointDto;
  } | null>(null);
  const [settingsTarget, setSettingsTarget] = useState<ContractScheduleDto | null>(null);
  const [historyTarget, setHistoryTarget] = useState<ContractScheduleDto | null>(null);

  const hasLoadedRef = useRef(false);

  const load = useCallback(async (mode: 'initial' | 'refresh' = 'initial', signal?: AbortSignal) => {
    const isInitial = mode === 'initial' && !hasLoadedRef.current;
    if (isInitial) {
      setLoading(true);
      setInitialError(null);
    } else {
      setRefreshing(true);
      setRefreshError(null);
    }
    try {
      const data = await projectsApi.listSchedules(signal);
      if (signal?.aborted) return;
      hasLoadedRef.current = true;
      setSchedules(data);
      setInitialError(null);
      setRefreshError(null);
      setLastUpdatedAt(new Date().toISOString());
    } catch (err) {
      if (err instanceof DOMException && err.name === 'AbortError') return;
      const message =
        err instanceof ApiError
          ? err.traceId
            ? `${err.message} (код обращения: ${err.traceId})`
            : err.message
          : err instanceof Error
            ? err.message
            : 'Не удалось обновить договорный график';
      if (isInitial) {
        setInitialError({
          message,
          traceId: err instanceof ApiError ? err.traceId : undefined,
          forbidden: err instanceof ApiError ? err.isForbidden : false,
        });
      } else {
        // Per U016: on refresh failure preserve existing rows and show warning without false marks
        setRefreshError(message);
      }
    } finally {
      if (!signal?.aborted) {
        setLoading(false);
        setRefreshing(false);
      }
    }
  }, []);

  useEffect(() => {
    const controller = new AbortController();
    void load('initial', controller.signal);
    const timer = window.setInterval(() => {
      void load('refresh');
    }, REFRESH_INTERVAL_MS);
    return () => {
      controller.abort();
      window.clearInterval(timer);
    };
  }, [load]);

  const sortedAll = useMemo(() => sortContractSchedules(schedules), [schedules]);
  const leadSummary = useMemo(() => buildLeadSummary(sortedAll), [sortedAll]);
  const leadOptions = useMemo(() => leadSummary.map((r) => r.lead), [leadSummary]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return sortedAll.filter((item) => {
      if (statusFilter && item.status !== statusFilter) return false;
      if (leadFilter && formatLeadName(item.lead) !== leadFilter) return false;
      if (q) {
        const hay = [
          item.projectName,
          item.customer ?? '',
          item.settings.number,
          formatLeadName(item.lead),
        ]
          .join(' ')
          .toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });
  }, [sortedAll, statusFilter, leadFilter, search]);

  const handleScheduleUpdated = (updated: ContractScheduleDto) => {
    setSchedules((prev) =>
      prev.map((s) => (s.projectId === updated.projectId ? updated : s)),
    );
    setLastUpdatedAt(new Date().toISOString());
  };

  if (loading && schedules.length === 0) {
    return <StateBanner kind="loading" />;
  }

  if (initialError && schedules.length === 0) {
    return (
      <StateBanner
        kind={initialError.forbidden ? 'forbidden' : 'error'}
        description={initialError.message}
        traceId={initialError.traceId}
        onRetry={() => void load('initial')}
      />
    );
  }

  return (
    <Stack spacing={3}>
      {refreshError && (
        <Alert
          severity="warning"
          role="alert"
          action={
            <Button color="inherit" size="small" onClick={() => void load('refresh')}>
              Повторить
            </Button>
          }
        >
          Не удалось обновить график: {refreshError}. Отображаются ранее загруженные данные.
        </Alert>
      )}

      {/* Lead summary (U016) */}
      {leadSummary.length > 0 && (
        <Card variant="outlined">
          <CardContent>
            <Stack
              direction="row"
              justifyContent="space-between"
              alignItems="center"
              flexWrap="wrap"
              gap={1}
              sx={{ mb: 1.5 }}
            >
              <Typography variant="subtitle1" fontWeight={600}>
                Сводка по руководителям
              </Typography>
              <Typography variant="caption" color="text.secondary">
                Автообновление каждые 60 сек
                {lastUpdatedAt ? ` · Обновлено: ${formatDateTimeRu(lastUpdatedAt)}` : ''}
              </Typography>
            </Stack>
            <TableContainer>
              <Table size="small" aria-label="Сводка по руководителям">
                <TableHead>
                  <TableRow>
                    <TableCell>Руководитель</TableCell>
                    <TableCell align="right">Всего</TableCell>
                    <TableCell align="right">Просрочено</TableCell>
                    <TableCell align="right">Скоро срок</TableCell>
                    <TableCell align="right">В графике</TableCell>
                    <TableCell align="right">Закрыто</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {leadSummary.map((row) => (
                    <TableRow
                      key={row.lead}
                      hover
                      selected={leadFilter === row.lead}
                      onClick={() =>
                        setLeadFilter((prev) => (prev === row.lead ? '' : row.lead))
                      }
                      sx={{ cursor: 'pointer' }}
                    >
                      <TableCell>
                        <Typography variant="body2" fontWeight={500}>
                          {row.lead}
                        </Typography>
                      </TableCell>
                      <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                        {row.total}
                      </TableCell>
                      <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                        {row.overdue}
                      </TableCell>
                      <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                        {row.soon}
                      </TableCell>
                      <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                        {row.onTrack}
                      </TableCell>
                      <TableCell align="right" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                        {row.closed}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          </CardContent>
        </Card>
      )}

      {/* Filters */}
      <Stack
        direction={{ xs: 'column', md: 'row' }}
        spacing={2}
        alignItems={{ xs: 'stretch', md: 'center' }}
        justifyContent="space-between"
      >
        <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2} flexWrap="wrap">
          <TextField
            label="Поиск по проекту, номеру или заказчику"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            size="small"
            sx={{ minWidth: 260 }}
          />
          <TextField
            select
            label="Ответственный"
            value={leadFilter}
            onChange={(e) => setLeadFilter(e.target.value)}
            size="small"
            sx={{ minWidth: 200 }}
          >
            <MenuItem value="">Все руководители</MenuItem>
            {leadOptions.map((lead) => (
              <MenuItem key={lead} value={lead}>
                {lead}
              </MenuItem>
            ))}
          </TextField>
          <TextField
            select
            label="Статус графика"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value as ContractStatus | '')}
            size="small"
            sx={{ minWidth: 180 }}
          >
            <MenuItem value="">Все статусы</MenuItem>
            {(['OVERDUE', 'SOON', 'ON_TRACK', 'CLOSED'] as ContractStatus[]).map((st) => (
              <MenuItem key={st} value={st}>
                {CONTRACT_STATUS_META[st].label}
              </MenuItem>
            ))}
          </TextField>
        </Stack>

        <Button
          startIcon={<RefreshIcon />}
          onClick={() => void load('refresh')}
          disabled={refreshing}
        >
          {refreshing ? 'Обновление…' : 'Обновить'}
        </Button>
      </Stack>

      {filtered.length === 0 ? (
        <StateBanner
          kind={schedules.length === 0 ? 'empty' : 'no-matches'}
          title={
            schedules.length === 0
              ? 'Договорные графики ещё не настроены'
              : 'По выбранным фильтрам графики не найдены'
          }
          description={
            schedules.length === 0
              ? 'Откройте карточку проекта и перейдите во вкладку «Договорный график», чтобы задать параметры.'
              : 'Измените условия отбора или сбросьте фильтры.'
          }
        />
      ) : (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small" aria-label="Договорный график проектов">
            <TableHead>
              <TableRow>
                <TableCell>Проект / договор</TableCell>
                <TableCell>Ответственный</TableCell>
                <TableCell>Статус</TableCell>
                {CONTRACT_POINT_NAMES.map((name) => (
                  <TableCell key={name} align="center">
                    {name}
                  </TableCell>
                ))}
                <TableCell align="center">За неделю</TableCell>
                <TableCell align="right">Действия</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {filtered.map((item) => {
                const statusMeta = CONTRACT_STATUS_META[item.status];
                const orderedPoints = [...item.points].sort((a, b) => a.position - b.position);
                return (
                  <TableRow key={item.projectId} hover>
                    <TableCell>
                      <Typography
                        variant="body2"
                        fontWeight={600}
                        component={onOpenProject ? 'button' : 'span'}
                        type={onOpenProject ? 'button' : undefined}
                        onClick={onOpenProject ? () => onOpenProject(item.projectId) : undefined}
                        sx={
                          onOpenProject
                            ? {
                                background: 'none',
                                border: 0,
                                p: 0,
                                cursor: 'pointer',
                                textAlign: 'left',
                                color: 'primary.main',
                                '&:hover': { textDecoration: 'underline' },
                              }
                            : undefined
                        }
                      >
                        {item.projectName}
                      </Typography>
                      <Typography variant="caption" color="text.secondary" sx={{ display: 'block' }}>
                        № {item.settings.number}
                        {item.customer ? ` · ${item.customer}` : ''}
                      </Typography>
                    </TableCell>
                    <TableCell>{formatLeadName(item.lead)}</TableCell>
                    <TableCell>
                      <StatusBadge label={statusMeta.label} tone={statusMeta.tone} />
                    </TableCell>
                    {CONTRACT_POINT_NAMES.map((name, idx) => {
                      const pt =
                        orderedPoints.find((p) => p.position === idx) ?? orderedPoints[idx];
                      if (!pt) {
                        return (
                          <TableCell key={name} align="center">
                            —
                          </TableCell>
                        );
                      }
                      const canAct = item.canManage || (item.canReport && !pt.actual);
                      const isNext = item.next === pt.position;
                      return (
                        <TableCell key={name} align="center">
                          <Box
                            sx={{
                              display: 'inline-flex',
                              flexDirection: 'column',
                              alignItems: 'center',
                              gap: 0.25,
                              p: 0.5,
                              borderRadius: 1,
                              border: isNext ? '1px solid' : '1px solid transparent',
                              borderColor: isNext ? 'warning.main' : 'transparent',
                            }}
                          >
                            <Typography
                              variant="caption"
                              color="text.secondary"
                              sx={{ fontVariantNumeric: 'tabular-nums' }}
                            >
                              {formatDateRu(pt.planned)}
                            </Typography>
                            {canAct ? (
                              <Chip
                                size="small"
                                label={pt.actual ? formatDateRu(pt.actual) : 'Отметить'}
                                color={pt.actual ? 'success' : isNext ? 'warning' : 'default'}
                                variant={pt.actual ? 'filled' : 'outlined'}
                                onClick={() => setCmdTarget({ schedule: item, point: pt })}
                                aria-label={`${item.projectName}: ${pt.name}`}
                              />
                            ) : (
                              <Typography
                                variant="caption"
                                fontWeight={pt.actual ? 600 : 400}
                                sx={{ fontVariantNumeric: 'tabular-nums' }}
                              >
                                {pt.actual ? formatDateRu(pt.actual) : '—'}
                              </Typography>
                            )}
                          </Box>
                        </TableCell>
                      );
                    })}
                    <TableCell align="center" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                      <Typography variant="caption" sx={{ display: 'block' }}>
                        Отм.: {item.reportsThisWeek}
                      </Typography>
                      <Typography variant="caption" color="text.secondary">
                        Ожид.: {item.pendingThisWeek}
                      </Typography>
                    </TableCell>
                    <TableCell align="right">
                      <Stack direction="row" spacing={0.5} justifyContent="flex-end">
                        <Button
                          size="small"
                          onClick={() => setHistoryTarget(item)}
                          aria-label={`История графика ${item.projectName}`}
                        >
                          <HistoryOutlinedIcon fontSize="small" />
                        </Button>
                        {item.canManage && (
                          <Button
                            size="small"
                            onClick={() => setSettingsTarget(item)}
                            aria-label={`Настройки графика ${item.projectName}`}
                          >
                            <SettingsOutlinedIcon fontSize="small" />
                          </Button>
                        )}
                      </Stack>
                    </TableCell>
                  </TableRow>
                );
              })}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      <ContractPointCommandDialog
        open={Boolean(cmdTarget)}
        schedule={cmdTarget?.schedule ?? null}
        point={cmdTarget?.point ?? null}
        onClose={() => setCmdTarget(null)}
        onSaved={handleScheduleUpdated}
      />

      <ContractSettingsDialog
        open={Boolean(settingsTarget)}
        projectId={settingsTarget?.projectId ?? ''}
        projectName={settingsTarget?.projectName}
        schedule={settingsTarget}
        onClose={() => setSettingsTarget(null)}
        onSaved={handleScheduleUpdated}
      />

      <ContractHistoryDialog
        open={Boolean(historyTarget)}
        schedule={historyTarget}
        onClose={() => setHistoryTarget(null)}
      />
    </Stack>
  );
}
