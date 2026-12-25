import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  CircularProgress,
  FormControl,
  FormControlLabel,
  InputAdornment,
  InputLabel,
  List,
  ListItemButton,
  MenuItem,
  Paper,
  Select,
  Snackbar,
  Stack,
  Switch,
  TextField,
  Typography,
  useMediaQuery,
  useTheme,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import ErrorOutlineIcon from '@mui/icons-material/ErrorOutline';
import LinkIcon from '@mui/icons-material/Link';
import RefreshIcon from '@mui/icons-material/Refresh';
import SearchIcon from '@mui/icons-material/Search';
import { ApiError } from '../../api/client';
import { useAuth } from '../../auth/AuthProvider';
import { CreateTaskDialog } from './CreateTaskDialog';
import { TaskDetailPanel } from './TaskDetailPanel';
import { TaskShareDialog } from './TaskShareDialog';
import { tasksApi } from './tasksApi';
import {
  DEFAULT_TASK_FILTERS,
  filterAndSortTasks,
  formatDateRu,
  isTaskOverdue,
  isValidPositiveTaskId,
  STATUS_BUCKETS,
  TASK_AREA_LABELS,
  TASK_PRIORITY_META,
  TASK_STATUS_META,
} from './taskLogic';
import type { TaskArea, TaskDto, TaskFilters, TaskStatus, TaskStatusBucket } from './types';

export function TasksScreen({ entityId }: { entityId?: string }) {
  const theme = useTheme();
  const isNarrow = useMediaQuery(theme.breakpoints.down('md'));
  const { user } = useAuth();
  const currentUserId = user?.id != null ? String(user.id) : null;

  const [tasks, setTasks] = useState<TaskDto[]>([]);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [loadingMore, setLoadingMore] = useState(false);
  const [refreshing, setRefreshing] = useState(false);
  const [listError, setListError] = useState<string | null>(null);
  const [listForbidden, setListForbidden] = useState(false);

  const [filters, setFilters] = useState<TaskFilters>(DEFAULT_TASK_FILTERS);
  const [selectedTaskId, setSelectedTaskId] = useState<string | null>(null);
  const [selectedTaskDetail, setSelectedTaskDetail] = useState<TaskDto | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState<string | null>(null);

  const [createOpen, setCreateOpen] = useState(false);
  const [shareOpen, setShareOpen] = useState(false);
  const [shareTask, setShareTask] = useState<TaskDto | null>(null);
  const [snackbarMessage, setSnackbarMessage] = useState<string | null>(null);
  const [entityIdError, setEntityIdError] = useState<string | null>(null);

  const listReqSeq = useRef(0);
  const detailReqSeq = useRef(0);

  const loadTasks = useCallback(
    async (options?: { background?: boolean; cursor?: string | null; append?: boolean }) => {
      const seq = ++listReqSeq.current;
      const isAppend = Boolean(options?.append);

      if (isAppend) {
        setLoadingMore(true);
      } else if (options?.background) {
        setRefreshing(true);
      } else {
        setLoading(true);
      }

      setListError(null);
      setListForbidden(false);

      try {
        const page = await tasksApi.listTasks({
          status: filters.status || undefined,
          area: filters.area || undefined,
          search: filters.search.trim() || undefined,
          overdueOnly: filters.overdueOnly || undefined,
          cursor: options?.cursor ?? null,
          limit: 50,
        });

        if (seq !== listReqSeq.current) return;

        setTasks((prev) => {
          if (!isAppend) return page.items;
          const byId = new Map(prev.map((item) => [item.id, item]));
          for (const item of page.items) {
            byId.set(item.id, item);
          }
          return Array.from(byId.values());
        });
        setNextCursor(page.nextCursor);
      } catch (err) {
        if (seq !== listReqSeq.current) return;
        if (err instanceof ApiError) {
          if (err.isForbidden) {
            setListForbidden(true);
            setListError('Недостаточно прав для просмотра списка задач.');
          } else {
            const trace = err.traceId ? ` (код обращения: ${err.traceId})` : '';
            setListError(`${err.message}${trace}`);
          }
        } else {
          setListError('Не удалось загрузить задачи. Проверьте подключение к серверу.');
        }
      } finally {
        if (seq === listReqSeq.current) {
          setLoading(false);
          setRefreshing(false);
          setLoadingMore(false);
        }
      }
    },
    [filters.area, filters.overdueOnly, filters.search, filters.status],
  );

  useEffect(() => {
    void loadTasks();
  }, [loadTasks]);

  const fetchTaskDetail = useCallback(async (id: string) => {
    if (!isValidPositiveTaskId(id)) {
      setEntityIdError(`Некорректный идентификатор задачи: «${id}»`);
      return;
    }

    const seq = ++detailReqSeq.current;
    setEntityIdError(null);
    setSelectedTaskId(id);
    setDetailLoading(true);
    setDetailError(null);

    try {
      const dto = await tasksApi.getTask(id);
      if (seq !== detailReqSeq.current) return;
      setSelectedTaskDetail(dto);
      setTasks((prev) => {
        const exists = prev.some((t) => t.id === dto.id);
        if (!exists) return prev;
        return prev.map((t) => (t.id === dto.id ? dto : t));
      });
    } catch (err) {
      if (seq !== detailReqSeq.current) return;
      if (err instanceof ApiError) {
        if (err.isNotFound) {
          setDetailError(`Задача #${id} не найдена или была удалена.`);
        } else if (err.isForbidden) {
          setDetailError(`Недостаточно прав для просмотра задачи #${id}.`);
        } else {
          const trace = err.traceId ? ` (код обращения: ${err.traceId})` : '';
          setDetailError(`${err.message}${trace}`);
        }
      } else {
        setDetailError(`Не удалось загрузить задачу #${id}. Повторите попытку.`);
      }
    } finally {
      if (seq === detailReqSeq.current) {
        setDetailLoading(false);
      }
    }
  }, []);

  useEffect(() => {
    if (!entityId) {
      setEntityIdError(null);
      return;
    }
    if (!isValidPositiveTaskId(entityId)) {
      setEntityIdError(`Некорректный идентификатор задачи в адресе: «${entityId}»`);
      setSelectedTaskId(null);
      setSelectedTaskDetail(null);
      return;
    }
    void fetchTaskDetail(entityId);
  }, [entityId, fetchTaskDetail]);

  const visibleTasks = useMemo(
    () => filterAndSortTasks(tasks, filters, currentUserId),
    [tasks, filters, currentUserId],
  );

  const selectedTask = useMemo(() => {
    if (selectedTaskDetail && selectedTaskDetail.id === selectedTaskId) {
      return selectedTaskDetail;
    }
    return tasks.find((t) => t.id === selectedTaskId) ?? null;
  }, [selectedTaskDetail, selectedTaskId, tasks]);

  const hasActiveFilters =
    filters.bucket !== 'ALL' ||
    filters.status !== '' ||
    filters.area !== '' ||
    filters.mineOnly ||
    filters.overdueOnly ||
    filters.search.trim().length > 0;

  const handleTaskUpdated = useCallback((updated: TaskDto, message: string) => {
    setSelectedTaskDetail(updated);
    setSelectedTaskId(updated.id);
    setTasks((prev) => {
      const exists = prev.some((t) => t.id === updated.id);
      if (exists) {
        return prev.map((t) => (t.id === updated.id ? updated : t));
      }
      return [updated, ...prev];
    });
    setSnackbarMessage(message);
  }, []);

  const handleTaskCreated = useCallback((created: TaskDto) => {
    setTasks((prev) => [created, ...prev.filter((t) => t.id !== created.id)]);
    setSelectedTaskId(created.id);
    setSelectedTaskDetail(created);
    setSnackbarMessage(`Создана задача ${created.number}: «${created.title}»`);
  }, []);

  const handleSelectTask = (task: TaskDto) => {
    setSelectedTaskId(task.id);
    setSelectedTaskDetail(task);
    setDetailError(null);
    void fetchTaskDetail(task.id);
  };

  const handleOpenShareDialog = (task: TaskDto | null) => {
    setShareTask(task);
    setShareOpen(true);
  };

  const showListPane = !isNarrow || !selectedTaskId;
  const showDetailPane = !isNarrow || Boolean(selectedTaskId);

  return (
    <Box
      sx={{
        display: 'flex',
        flexDirection: 'column',
        gap: 2,
        height: '100%',
        minHeight: 0,
      }}
    >
      {/* Шапка экрана */}
      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={1.5}
        alignItems={{ xs: 'stretch', sm: 'center' }}
        justifyContent="space-between"
      >
        <Box>
          <Typography variant="h5" component="h1" fontWeight={700}>
            Задачи
          </Typography>
          <Typography variant="body2" color="text.secondary">
            Выборка, карточка, переходы статусов и передача задач (U009–U011)
          </Typography>
        </Box>

        <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
          <Button
            variant="outlined"
            startIcon={<LinkIcon />}
            onClick={() => handleOpenShareDialog(null)}
          >
            Открыть по ссылке
          </Button>
          <Button
            variant="outlined"
            startIcon={refreshing ? <CircularProgress size={16} /> : <RefreshIcon />}
            onClick={() => void loadTasks({ background: true })}
            disabled={loading || refreshing}
          >
            Обновить
          </Button>
          <Button
            variant="contained"
            startIcon={<AddIcon />}
            onClick={() => setCreateOpen(true)}
          >
            Создать задачу
          </Button>
        </Stack>
      </Stack>

      {entityIdError && (
        <Alert severity="error" role="alert" onClose={() => setEntityIdError(null)}>
          {entityIdError}
        </Alert>
      )}

      {/* Панель фильтров (U009) */}
      <Paper variant="outlined" sx={{ p: 2 }}>
        <Stack spacing={1.5}>
          <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap aria-label="Группы статусов">
            {(Object.keys(STATUS_BUCKETS) as TaskStatusBucket[]).map((bucket) => (
              <Chip
                key={bucket}
                label={STATUS_BUCKETS[bucket].label}
                color={filters.bucket === bucket && !filters.status ? 'primary' : 'default'}
                variant={filters.bucket === bucket && !filters.status ? 'filled' : 'outlined'}
                onClick={() =>
                  setFilters((prev) => ({
                    ...prev,
                    bucket,
                    status: '',
                  }))
                }
                clickable
              />
            ))}
          </Stack>

          <Stack
            direction={{ xs: 'column', md: 'row' }}
            spacing={1.5}
            alignItems={{ xs: 'stretch', md: 'center' }}
            flexWrap="wrap"
            useFlexGap
          >
            <TextField
              size="small"
              label="Поиск по названию или номеру"
              value={filters.search}
              onChange={(e) => setFilters((prev) => ({ ...prev, search: e.target.value }))}
              sx={{ minWidth: { xs: '100%', md: 260 }, flex: 1 }}
              InputProps={{
                startAdornment: (
                  <InputAdornment position="start">
                    <SearchIcon fontSize="small" />
                  </InputAdornment>
                ),
              }}
            />

            <FormControl size="small" sx={{ minWidth: 160 }}>
              <InputLabel id="tasks-filter-status-label">Статус</InputLabel>
              <Select
                labelId="tasks-filter-status-label"
                label="Статус"
                value={filters.status}
                onChange={(e) =>
                  setFilters((prev) => ({
                    ...prev,
                    status: e.target.value as TaskStatus | '',
                  }))
                }
              >
                <MenuItem value="">Любой</MenuItem>
                {(Object.keys(TASK_STATUS_META) as TaskStatus[]).map((status) => (
                  <MenuItem key={status} value={status}>
                    {TASK_STATUS_META[status].label}
                  </MenuItem>
                ))}
              </Select>
            </FormControl>

            <FormControl size="small" sx={{ minWidth: 160 }}>
              <InputLabel id="tasks-filter-area-label">Область</InputLabel>
              <Select
                labelId="tasks-filter-area-label"
                label="Область"
                value={filters.area}
                onChange={(e) =>
                  setFilters((prev) => ({
                    ...prev,
                    area: e.target.value as TaskArea | '',
                  }))
                }
              >
                <MenuItem value="">Все области</MenuItem>
                {(Object.keys(TASK_AREA_LABELS) as TaskArea[]).map((area) => (
                  <MenuItem key={area} value={area}>
                    {TASK_AREA_LABELS[area]}
                  </MenuItem>
                ))}
              </Select>
            </FormControl>

            <FormControlLabel
              control={
                <Switch
                  checked={filters.mineOnly}
                  onChange={(e) =>
                    setFilters((prev) => ({ ...prev, mineOnly: e.target.checked }))
                  }
                  disabled={!currentUserId}
                />
              }
              label="Только мои"
            />

            <FormControlLabel
              control={
                <Switch
                  checked={filters.overdueOnly}
                  onChange={(e) =>
                    setFilters((prev) => ({ ...prev, overdueOnly: e.target.checked }))
                  }
                />
              }
              label="Только просроченные"
            />

            {hasActiveFilters && (
              <Button size="small" onClick={() => setFilters(DEFAULT_TASK_FILTERS)}>
                Сбросить
              </Button>
            )}
          </Stack>
        </Stack>
      </Paper>

      {/* Основная область: реестр и карточка */}
      <Box
        sx={{
          display: 'grid',
          gridTemplateColumns: isNarrow ? '1fr' : 'minmax(320px, 420px) 1fr',
          gap: 2,
          flex: 1,
          minHeight: 0,
        }}
      >
        {showListPane && (
          <Paper
            variant="outlined"
            sx={{
              display: 'flex',
              flexDirection: 'column',
              minHeight: 360,
              overflow: 'hidden',
            }}
          >
            <Box
              sx={{
                px: 2,
                py: 1.25,
                borderBottom: '1px solid',
                borderColor: 'divider',
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
              }}
            >
              <Typography variant="subtitle2" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                Найдено: {visibleTasks.length}
              </Typography>
              {refreshing && <CircularProgress size={16} aria-label="Фоновое обновление" />}
            </Box>

            <Box sx={{ flex: 1, overflowY: 'auto' }}>
              {loading ? (
                <Stack alignItems="center" justifyContent="center" sx={{ p: 4 }} spacing={1}>
                  <CircularProgress size={28} />
                  <Typography variant="body2" color="text.secondary">
                    Загрузка задач…
                  </Typography>
                </Stack>
              ) : listError ? (
                <Box sx={{ p: 2 }}>
                  <Alert
                    severity={listForbidden ? 'warning' : 'error'}
                    role="alert"
                    action={
                      !listForbidden ? (
                        <Button color="inherit" size="small" onClick={() => void loadTasks()}>
                          Повторить
                        </Button>
                      ) : undefined
                    }
                  >
                    {listError}
                  </Alert>
                </Box>
              ) : visibleTasks.length === 0 ? (
                <Stack alignItems="center" justifyContent="center" sx={{ p: 4 }} spacing={1}>
                  <Typography variant="body2" color="text.secondary" textAlign="center">
                    {hasActiveFilters
                      ? 'По выбранным фильтрам задачи не найдены.'
                      : 'Список задач пока пуст.'}
                  </Typography>
                  {hasActiveFilters && (
                    <Button size="small" onClick={() => setFilters(DEFAULT_TASK_FILTERS)}>
                      Сбросить фильтры
                    </Button>
                  )}
                </Stack>
              ) : (
                <List disablePadding aria-label="Список задач">
                  {visibleTasks.map((task) => {
                    const overdue = isTaskOverdue(task);
                    const statusMeta = TASK_STATUS_META[task.status];
                    const priorityMeta = TASK_PRIORITY_META[task.priority];
                    const selected = task.id === selectedTaskId;

                    return (
                      <ListItemButton
                        key={task.id}
                        selected={selected}
                        onClick={() => handleSelectTask(task)}
                        divider
                        sx={{
                          alignItems: 'flex-start',
                          flexDirection: 'column',
                          gap: 0.75,
                          py: 1.5,
                          px: 2,
                        }}
                      >
                        <Stack
                          direction="row"
                          justifyContent="space-between"
                          alignItems="center"
                          width="100%"
                          spacing={1}
                        >
                          <Typography
                            variant="caption"
                            color="text.secondary"
                            sx={{ fontVariantNumeric: 'tabular-nums' }}
                          >
                            {task.number} · {TASK_AREA_LABELS[task.area]}
                          </Typography>
                          <Typography
                            variant="caption"
                            color={overdue ? 'error.main' : 'text.secondary'}
                            fontWeight={overdue ? 700 : 400}
                            sx={{ fontVariantNumeric: 'tabular-nums' }}
                          >
                            {task.dueDate ? formatDateRu(task.dueDate) : 'Без срока'}
                          </Typography>
                        </Stack>

                        <Typography variant="body2" fontWeight={600} sx={{ width: '100%' }}>
                          {task.title}
                        </Typography>

                        <Stack direction="row" spacing={0.75} flexWrap="wrap" useFlexGap>
                          <Chip
                            size="small"
                            label={statusMeta.label}
                            color={statusMeta.color}
                            variant={task.status === 'CANCELLED' ? 'outlined' : 'filled'}
                          />
                          <Chip
                            size="small"
                            label={priorityMeta.label}
                            color={priorityMeta.color}
                            variant="outlined"
                          />
                          {overdue && (
                            <Chip
                              size="small"
                              icon={<ErrorOutlineIcon />}
                              label="Просрочена"
                              color="error"
                            />
                          )}
                        </Stack>
                      </ListItemButton>
                    );
                  })}
                </List>
              )}
            </Box>

            {nextCursor && !loading && !listError && (
              <Box sx={{ p: 1.5, borderTop: '1px solid', borderColor: 'divider' }}>
                <Button
                  fullWidth
                  size="small"
                  variant="outlined"
                  disabled={loadingMore}
                  onClick={() => void loadTasks({ cursor: nextCursor, append: true })}
                >
                  {loadingMore ? 'Загрузка…' : 'Загрузить ещё'}
                </Button>
              </Box>
            )}
          </Paper>
        )}

        {showDetailPane && (
          <Box sx={{ minHeight: 360, height: '100%' }}>
            {selectedTask ? (
              <TaskDetailPanel
                task={selectedTask}
                loading={detailLoading}
                error={detailError}
                isNarrow={isNarrow}
                onBack={() => setSelectedTaskId(null)}
                onRefresh={() => void fetchTaskDetail(selectedTask.id)}
                onTaskUpdated={handleTaskUpdated}
                onOpenShare={(t) => handleOpenShareDialog(t)}
              />
            ) : detailLoading ? (
              <Paper
                variant="outlined"
                sx={{
                  height: '100%',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  p: 4,
                }}
              >
                <Stack alignItems="center" spacing={1}>
                  <CircularProgress size={28} />
                  <Typography variant="body2" color="text.secondary">
                    Загрузка карточки задачи…
                  </Typography>
                </Stack>
              </Paper>
            ) : detailError ? (
              <Paper variant="outlined" sx={{ p: 3 }}>
                <Alert severity="error" role="alert">
                  {detailError}
                </Alert>
              </Paper>
            ) : (
              <Paper
                variant="outlined"
                sx={{
                  height: '100%',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center',
                  p: 4,
                }}
              >
                <Typography variant="body2" color="text.secondary" textAlign="center">
                  Выберите задачу в списке слева, чтобы просмотреть карточку, выполнить переход
                  статуса или подготовить ссылку для передачи.
                </Typography>
              </Paper>
            )}
          </Box>
        )}
      </Box>

      <CreateTaskDialog
        open={createOpen}
        onClose={() => setCreateOpen(false)}
        onCreated={handleTaskCreated}
      />

      <TaskShareDialog
        open={shareOpen}
        task={shareTask}
        onClose={() => setShareOpen(false)}
        onOpenInternalTask={(id) => void fetchTaskDetail(id)}
      />

      <Snackbar
        open={Boolean(snackbarMessage)}
        autoHideDuration={4000}
        onClose={() => setSnackbarMessage(null)}
        message={snackbarMessage}
      />
    </Box>
  );
}
