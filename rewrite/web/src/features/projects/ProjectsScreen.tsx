import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Grid2 as Grid,
  MenuItem,
  Paper,
  Stack,
  Tab,
  Table,
  TableBody,
  TableCell,
  TableContainer,
  TableHead,
  TableRow,
  Tabs,
  TextField,
  Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import RefreshIcon from '@mui/icons-material/Refresh';
import { ApiError } from '../../api/client';
import { PageHeader } from '../../components/common/PageHeader';
import { StateBanner } from '../../components/common/StateBanner';
import { StatusBadge } from '../../components/common/StatusBadge';
import { projectsApi } from './projectsApi';
import {
  PROJECT_PRIORITY_META,
  PROJECT_STATUS_META,
  PROJECT_TYPE_LABELS,
  type ProjectDto,
  type ProjectPriority,
  type ProjectStatus,
  type ProjectType,
  formatDateRu,
} from './projectsTypes';
import { ProjectDetailView } from './ProjectDetailView';
import { ContractBoardTab } from './ContractBoardTab';

type RootTab = 'registry' | 'schedule';

export function ProjectsScreen({ entityId }: { entityId?: string }) {
  const [selectedProjectId, setSelectedProjectId] = useState<string | null>(entityId ?? null);
  const [rootTab, setRootTab] = useState<RootTab>('registry');

  const [projects, setProjects] = useState<ProjectDto[]>([]);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const [error, setError] = useState<{
    message: string;
    traceId?: string;
    forbidden?: boolean;
  } | null>(null);

  const [search, setSearch] = useState('');
  const [statusFilter, setStatusFilter] = useState<ProjectStatus | ''>('');

  // Create dialog
  const [createOpen, setCreateOpen] = useState(false);
  const [newName, setNewName] = useState('');
  const [newFullName, setNewFullName] = useState('');
  const [newCustomer, setNewCustomer] = useState('');
  const [newOwnerId, setNewOwnerId] = useState('');
  const [newDeptId, setNewDeptId] = useState('');
  const [newType, setNewType] = useState<ProjectType>('ORDER_DEVELOPMENT');
  const [newPriority, setNewPriority] = useState<ProjectPriority>('NORMAL');
  const [newStart, setNewStart] = useState('');
  const [newEnd, setNewEnd] = useState('');
  const [newDesc, setNewDesc] = useState('');
  const [createError, setCreateError] = useState<string | null>(null);
  const [creating, setCreating] = useState(false);

  useEffect(() => {
    setSelectedProjectId(entityId ?? null);
  }, [entityId]);

  const loadProjects = useCallback(
    async (cursor?: string | null, signal?: AbortSignal) => {
      const isAppend = Boolean(cursor);
      if (isAppend) setLoadingMore(true);
      else {
        setLoading(true);
        setError(null);
      }
      try {
        const page = await projectsApi.listProjects(
          {
            status: statusFilter,
            search,
            cursor: cursor ?? undefined,
            limit: 30,
          },
          signal,
        );
        if (signal?.aborted) return;
        setProjects((prev) => (isAppend ? [...prev, ...page.items] : page.items));
        setNextCursor(page.nextCursor);
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') return;
        setError({
          message:
            err instanceof ApiError
              ? err.message
              : err instanceof Error
                ? err.message
                : 'Не удалось загрузить список проектов',
          traceId: err instanceof ApiError ? err.traceId : undefined,
          forbidden: err instanceof ApiError ? err.isForbidden : false,
        });
      } finally {
        if (!signal?.aborted) {
          setLoading(false);
          setLoadingMore(false);
        }
      }
    },
    [statusFilter, search],
  );

  useEffect(() => {
    if (selectedProjectId || rootTab !== 'registry') return;
    const controller = new AbortController();
    void loadProjects(null, controller.signal);
    return () => controller.abort();
  }, [loadProjects, selectedProjectId, rootTab]);

  const handleCreateProject = async () => {
    if (!newName.trim()) {
      setCreateError('Укажите название проекта');
      return;
    }
    if (!newOwnerId.trim()) {
      setCreateError('Укажите ID ответственного');
      return;
    }
    setCreating(true);
    setCreateError(null);
    try {
      const created = await projectsApi.createProject({
        name: newName.trim(),
        fullName: newFullName.trim() || null,
        customer: newCustomer.trim() || null,
        ownerId: newOwnerId.trim(),
        departmentId: newDeptId.trim() || null,
        projectType: newType,
        priority: newPriority,
        plannedStartAt: newStart || null,
        plannedEndAt: newEnd || null,
        description: newDesc.trim() || null,
      });
      setCreateOpen(false);
      setNewName('');
      setNewFullName('');
      setNewCustomer('');
      setNewOwnerId('');
      setNewDeptId('');
      setNewStart('');
      setNewEnd('');
      setNewDesc('');
      setSelectedProjectId(created.id);
    } catch (err) {
      setCreateError(
        err instanceof ApiError
          ? err.traceId
            ? `${err.message} (код обращения: ${err.traceId})`
            : err.message
          : err instanceof Error
            ? err.message
            : 'Не удалось создать проект',
      );
    } finally {
      setCreating(false);
    }
  };

  if (selectedProjectId) {
    return (
      <ProjectDetailView
        projectId={selectedProjectId}
        onBack={() => setSelectedProjectId(null)}
      />
    );
  }

  return (
    <Stack spacing={3}>
      <PageHeader
        title="Проекты"
        subtitle="Этапы, риски, потребности, документы и договорный график (U015–U016)"
        actions={
          <>
            {rootTab === 'registry' && (
              <Button
                variant="contained"
                startIcon={<AddIcon />}
                onClick={() => {
                  setCreateError(null);
                  setCreateOpen(true);
                }}
              >
                Создать проект
              </Button>
            )}
          </>
        }
      />

      <Box sx={{ borderBottom: 1, borderColor: 'divider' }}>
        <Tabs
          value={rootTab}
          onChange={(_, val: RootTab) => setRootTab(val)}
          aria-label="Разделы проектов"
        >
          <Tab value="registry" label="Реестр проектов" />
          <Tab value="schedule" label="Договорный график" />
        </Tabs>
      </Box>

      {rootTab === 'schedule' ? (
        <ContractBoardTab onOpenProject={(id) => setSelectedProjectId(id)} />
      ) : (
        <Stack spacing={3}>
          <Stack
            direction={{ xs: 'column', sm: 'row' }}
            spacing={2}
            justifyContent="space-between"
            alignItems={{ xs: 'stretch', sm: 'center' }}
          >
            <Stack direction={{ xs: 'column', sm: 'row' }} spacing={2}>
              <TextField
                label="Поиск по номеру или названию"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                size="small"
                sx={{ minWidth: 260 }}
              />
              <TextField
                select
                label="Статус"
                value={statusFilter}
                onChange={(e) => setStatusFilter(e.target.value as ProjectStatus | '')}
                size="small"
                sx={{ minWidth: 200 }}
              >
                <MenuItem value="">Все статусы</MenuItem>
                {Object.entries(PROJECT_STATUS_META).map(([key, meta]) => (
                  <MenuItem key={key} value={key}>
                    {meta.label}
                  </MenuItem>
                ))}
              </TextField>
            </Stack>

            <Button
              startIcon={<RefreshIcon />}
              onClick={() => void loadProjects(null)}
              disabled={loading}
            >
              Обновить
            </Button>
          </Stack>

          {loading ? (
            <StateBanner kind="loading" />
          ) : error ? (
            <StateBanner
              kind={error.forbidden ? 'forbidden' : 'error'}
              description={error.message}
              traceId={error.traceId}
              onRetry={() => void loadProjects(null)}
            />
          ) : projects.length === 0 ? (
            <StateBanner
              kind={search.trim() || statusFilter ? 'no-matches' : 'empty'}
              title={
                search.trim() || statusFilter
                  ? 'Проекты по заданным условиям не найдены'
                  : 'Проектов пока нет'
              }
              description={
                search.trim() || statusFilter
                  ? 'Сбросьте поиск или фильтр статуса.'
                  : 'Создайте первый проект, чтобы планировать этапы, вехи и риски.'
              }
            />
          ) : (
            <Stack spacing={2}>
              <TableContainer component={Paper} variant="outlined">
                <Table size="small" aria-label="Реестр проектов">
                  <TableHead>
                    <TableRow>
                      <TableCell>Номер</TableCell>
                      <TableCell>Название</TableCell>
                      <TableCell>Заказчик</TableCell>
                      <TableCell>Тип</TableCell>
                      <TableCell>Статус</TableCell>
                      <TableCell>Приоритет</TableCell>
                      <TableCell>План</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {projects.map((p) => {
                      const stMeta = PROJECT_STATUS_META[p.status];
                      const prMeta = PROJECT_PRIORITY_META[p.priority];
                      return (
                        <TableRow
                          key={p.id}
                          hover
                          onClick={() => setSelectedProjectId(p.id)}
                          sx={{ cursor: 'pointer' }}
                        >
                          <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                            <Typography variant="body2" fontWeight={600} color="primary.main">
                              {p.number}
                            </Typography>
                          </TableCell>
                          <TableCell>
                            <Typography variant="body2" fontWeight={500}>
                              {p.name}
                            </Typography>
                            {p.fullName && (
                              <Typography variant="caption" color="text.secondary">
                                {p.fullName}
                              </Typography>
                            )}
                          </TableCell>
                          <TableCell>{p.customer ?? '—'}</TableCell>
                          <TableCell>
                            {p.projectType ? PROJECT_TYPE_LABELS[p.projectType] : '—'}
                          </TableCell>
                          <TableCell>
                            <StatusBadge label={stMeta.label} tone={stMeta.tone} />
                          </TableCell>
                          <TableCell>
                            <StatusBadge label={prMeta.label} tone={prMeta.tone} />
                          </TableCell>
                          <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                            {formatDateRu(p.plannedStartAt)} — {formatDateRu(p.plannedEndAt)}
                          </TableCell>
                        </TableRow>
                      );
                    })}
                  </TableBody>
                </Table>
              </TableContainer>

              {nextCursor && (
                <Box sx={{ display: 'flex', justifyContent: 'center' }}>
                  <Button
                    variant="outlined"
                    onClick={() => void loadProjects(nextCursor)}
                    disabled={loadingMore}
                  >
                    {loadingMore ? 'Загрузка…' : 'Загрузить ещё'}
                  </Button>
                </Box>
              )}
            </Stack>
          )}
        </Stack>
      )}

      {/* Create Project Dialog */}
      <Dialog
        open={createOpen}
        onClose={creating ? undefined : () => setCreateOpen(false)}
        fullWidth
        maxWidth="sm"
      >
        <DialogTitle>Новый проект</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            {createError && <Alert severity="error">{createError}</Alert>}
            <TextField
              label="Краткое название"
              value={newName}
              onChange={(e) => setNewName(e.target.value)}
              required
              fullWidth
              size="small"
            />
            <TextField
              label="Полное название"
              value={newFullName}
              onChange={(e) => setNewFullName(e.target.value)}
              fullWidth
              size="small"
            />
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="Заказчик"
                  value={newCustomer}
                  onChange={(e) => setNewCustomer(e.target.value)}
                  fullWidth
                  size="small"
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="ID ответственного"
                  value={newOwnerId}
                  onChange={(e) => setNewOwnerId(e.target.value)}
                  required
                  fullWidth
                  size="small"
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  select
                  label="Тип проекта"
                  value={newType}
                  onChange={(e) => setNewType(e.target.value as ProjectType)}
                  fullWidth
                  size="small"
                >
                  {Object.entries(PROJECT_TYPE_LABELS).map(([k, label]) => (
                    <MenuItem key={k} value={k}>
                      {label}
                    </MenuItem>
                  ))}
                </TextField>
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  select
                  label="Приоритет"
                  value={newPriority}
                  onChange={(e) => setNewPriority(e.target.value as ProjectPriority)}
                  fullWidth
                  size="small"
                >
                  {Object.entries(PROJECT_PRIORITY_META).map(([k, meta]) => (
                    <MenuItem key={k} value={k}>
                      {meta.label}
                    </MenuItem>
                  ))}
                </TextField>
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="План начала"
                  type="date"
                  value={newStart}
                  onChange={(e) => setNewStart(e.target.value)}
                  InputLabelProps={{ shrink: true }}
                  fullWidth
                  size="small"
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="План окончания"
                  type="date"
                  value={newEnd}
                  onChange={(e) => setNewEnd(e.target.value)}
                  InputLabelProps={{ shrink: true }}
                  fullWidth
                  size="small"
                />
              </Grid>
            </Grid>
            <TextField
              label="ID подразделения"
              value={newDeptId}
              onChange={(e) => setNewDeptId(e.target.value)}
              fullWidth
              size="small"
            />
            <TextField
              label="Описание"
              value={newDesc}
              onChange={(e) => setNewDesc(e.target.value)}
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCreateOpen(false)} disabled={creating}>
            Отмена
          </Button>
          <Button variant="contained" onClick={() => void handleCreateProject()} disabled={creating}>
            {creating ? 'Создание…' : 'Создать'}
          </Button>
        </DialogActions>
      </Dialog>
    </Stack>
  );
}
