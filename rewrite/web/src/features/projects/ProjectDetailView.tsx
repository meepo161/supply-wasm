import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Card,
  CardContent,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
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
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import RefreshIcon from '@mui/icons-material/Refresh';
import AddIcon from '@mui/icons-material/Add';
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutline';
import SettingsOutlinedIcon from '@mui/icons-material/SettingsOutlined';
import HistoryOutlinedIcon from '@mui/icons-material/HistoryOutlined';
import { ApiError } from '../../api/client';
import { PageHeader } from '../../components/common/PageHeader';
import { StateBanner } from '../../components/common/StateBanner';
import { StatusBadge } from '../../components/common/StatusBadge';
import { projectsApi } from './projectsApi';
import {
  CONTRACT_POINT_NAMES,
  CONTRACT_STATUS_META,
  PROJECT_PRIORITY_META,
  PROJECT_STATUS_META,
  PROJECT_TYPE_LABELS,
  TASK_STATUS_META,
  type ContractPointDto,
  type ContractScheduleDto,
  type ProjectDemandSummaryDto,
  type ProjectDocumentSummaryDto,
  type ProjectDto,
  type ProjectHistoryEntryDto,
  type ProjectPlanSummaryDto,
  type ProjectSummaryDto,
  type ProjectSupplyOverviewDto,
  type TaskDto,
  type TaskStatus,
  formatDateRu,
  formatDateTimeRu,
} from './projectsTypes';
import { ProjectStagesTab } from './ProjectStagesTab';
import { ProjectRisksTab } from './ProjectRisksTab';
import {
  ContractHistoryDialog,
  ContractPointCommandDialog,
  ContractSettingsDialog,
} from './ContractScheduleDialogs';

type DetailTab =
  | 'overview'
  | 'stages'
  | 'tasks'
  | 'risks'
  | 'demands'
  | 'documents'
  | 'history'
  | 'discussion'
  | 'schedule';

interface ProjectDetailViewProps {
  projectId: string;
  onBack: () => void;
}

function errDetails(err: unknown): { message: string; traceId?: string; forbidden?: boolean } {
  if (err instanceof ApiError) {
    return { message: err.message, traceId: err.traceId, forbidden: err.isForbidden };
  }
  return { message: err instanceof Error ? err.message : 'Ошибка загрузки данных' };
}

export function ProjectDetailView({ projectId, onBack }: ProjectDetailViewProps) {
  const [tab, setTab] = useState<DetailTab>('overview');
  const [project, setProject] = useState<ProjectDto | null>(null);
  const [summary, setSummary] = useState<ProjectSummaryDto | null>(null);
  const [planSummary, setPlanSummary] = useState<ProjectPlanSummaryDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<{
    message: string;
    traceId?: string;
    forbidden?: boolean;
  } | null>(null);
  const [actionError, setActionError] = useState<string | null>(null);
  const [actionSuccess, setActionSuccess] = useState<string | null>(null);

  // Lazy tab states
  const [tasks, setTasks] = useState<TaskDto[]>([]);
  const [taskStatusFilter, setTaskStatusFilter] = useState<TaskStatus | ''>('');
  const [tasksLoading, setTasksLoading] = useState(false);
  const [tasksError, setTasksError] = useState<{ message: string; traceId?: string } | null>(null);

  const [demands, setDemands] = useState<ProjectDemandSummaryDto[]>([]);
  const [supplyOverview, setSupplyOverview] = useState<ProjectSupplyOverviewDto | null>(null);
  const [demandsLoading, setDemandsLoading] = useState(false);
  const [demandsError, setDemandsError] = useState<{ message: string; traceId?: string } | null>(
    null,
  );

  const [documents, setDocuments] = useState<ProjectDocumentSummaryDto[]>([]);
  const [docsLoading, setDocsLoading] = useState(false);
  const [docsError, setDocsError] = useState<{ message: string; traceId?: string } | null>(null);

  const [history, setHistory] = useState<ProjectHistoryEntryDto[]>([]);
  const [historyLoading, setHistoryLoading] = useState(false);
  const [historyError, setHistoryError] = useState<{ message: string; traceId?: string } | null>(
    null,
  );

  const [schedule, setSchedule] = useState<ContractScheduleDto | null>(null);
  const [scheduleNotFound, setScheduleNotFound] = useState(false);
  const [scheduleLoading, setScheduleLoading] = useState(false);
  const [scheduleError, setScheduleError] = useState<{ message: string; traceId?: string } | null>(
    null,
  );

  // Dialogs
  const [openDialog, setOpenDialog] = useState(false);
  const [openingReason, setOpeningReason] = useState('');
  const [openStart, setOpenStart] = useState('');
  const [openEnd, setOpenEnd] = useState('');
  const [closeDialog, setCloseDialog] = useState(false);
  const [closeReason, setCloseReason] = useState('');
  const [memberUserId, setMemberUserId] = useState('');
  const [handoffOpen, setHandoffOpen] = useState(false);
  const [handoffTitle, setHandoffTitle] = useState('');
  const [handoffNote, setHandoffNote] = useState('');
  const [handoffBomId, setHandoffBomId] = useState('');
  const [saving, setSaving] = useState(false);

  const [cmdPoint, setCmdPoint] = useState<ContractPointDto | null>(null);
  const [settingsOpen, setSettingsOpen] = useState(false);
  const [schedHistoryOpen, setSchedHistoryOpen] = useState(false);

  const loadCore = useCallback(
    async (signal?: AbortSignal) => {
      setLoading(true);
      setError(null);
      try {
        const [proj, sum, pSum] = await Promise.all([
          projectsApi.getProject(projectId, signal),
          projectsApi.getProjectSummary(projectId, signal),
          projectsApi.getPlanSummary(projectId, signal),
        ]);
        if (signal?.aborted) return;
        setProject(proj);
        setSummary(sum);
        setPlanSummary(pSum);
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') return;
        setError(errDetails(err));
      } finally {
        if (!signal?.aborted) setLoading(false);
      }
    },
    [projectId],
  );

  const refreshPlanSummary = useCallback(async () => {
    try {
      const pSum = await projectsApi.getPlanSummary(projectId);
      setPlanSummary(pSum);
    } catch {
      // keep previous summary silently
    }
  }, [projectId]);

  useEffect(() => {
    const controller = new AbortController();
    void loadCore(controller.signal);
    return () => controller.abort();
  }, [loadCore]);

  const loadTasks = useCallback(async () => {
    setTasksLoading(true);
    setTasksError(null);
    try {
      const rows = await projectsApi.getProjectTasks(projectId, taskStatusFilter);
      setTasks(rows);
    } catch (err) {
      setTasksError(errDetails(err));
    } finally {
      setTasksLoading(false);
    }
  }, [projectId, taskStatusFilter]);

  const loadDemands = useCallback(async () => {
    setDemandsLoading(true);
    setDemandsError(null);
    try {
      const [dRows, ov] = await Promise.all([
        projectsApi.getProjectDemands(projectId),
        projectsApi.getProjectSupplyOverview(projectId),
      ]);
      setDemands(dRows);
      setSupplyOverview(ov);
    } catch (err) {
      setDemandsError(errDetails(err));
    } finally {
      setDemandsLoading(false);
    }
  }, [projectId]);

  const loadDocuments = useCallback(async () => {
    setDocsLoading(true);
    setDocsError(null);
    try {
      const rows = await projectsApi.getProjectDocuments(projectId);
      setDocuments(rows);
    } catch (err) {
      setDocsError(errDetails(err));
    } finally {
      setDocsLoading(false);
    }
  }, [projectId]);

  const loadHistory = useCallback(async () => {
    setHistoryLoading(true);
    setHistoryError(null);
    try {
      const rows = await projectsApi.getProjectHistory(projectId, 50);
      setHistory(rows);
    } catch (err) {
      setHistoryError(errDetails(err));
    } finally {
      setHistoryLoading(false);
    }
  }, [projectId]);

  const loadSchedule = useCallback(async () => {
    setScheduleLoading(true);
    setScheduleError(null);
    setScheduleNotFound(false);
    try {
      const s = await projectsApi.getSchedule(projectId);
      setSchedule(s);
    } catch (err) {
      if (err instanceof ApiError && err.isNotFound) {
        setSchedule(null);
        setScheduleNotFound(true);
      } else {
        setScheduleError(errDetails(err));
      }
    } finally {
      setScheduleLoading(false);
    }
  }, [projectId]);

  useEffect(() => {
    if (tab === 'tasks') void loadTasks();
    else if (tab === 'demands') void loadDemands();
    else if (tab === 'documents') void loadDocuments();
    else if (tab === 'history') void loadHistory();
    else if (tab === 'schedule') void loadSchedule();
  }, [tab, loadTasks, loadDemands, loadDocuments, loadHistory, loadSchedule]);

  const handleOpenProject = async () => {
    if (!project) return;
    if (!openingReason.trim()) {
      setActionError('Укажите основание открытия проекта');
      return;
    }
    setSaving(true);
    setActionError(null);
    try {
      const updated = await projectsApi.openProject(project.id, {
        openingReason: openingReason.trim(),
        version: project.version,
        plannedStartAt: openStart || null,
        plannedEndAt: openEnd || null,
      });
      setProject(updated);
      setOpenDialog(false);
      setActionSuccess(`Проект ${updated.number} открыт (${PROJECT_STATUS_META[updated.status].label}).`);
    } catch (err) {
      setActionError(errDetails(err).message);
    } finally {
      setSaving(false);
    }
  };

  const handleCloseProject = async () => {
    if (!project) return;
    setSaving(true);
    setActionError(null);
    try {
      const updated = await projectsApi.closeProject(project.id, {
        version: project.version,
        reason: closeReason.trim() || null,
      });
      setProject(updated);
      setCloseDialog(false);
      setCloseReason('');
      setActionSuccess(`Проект ${updated.number} закрыт (${PROJECT_STATUS_META[updated.status].label}).`);
    } catch (err) {
      setActionError(errDetails(err).message);
    } finally {
      setSaving(false);
    }
  };

  const handleAddMember = async () => {
    if (!project || !memberUserId.trim()) return;
    setSaving(true);
    setActionError(null);
    try {
      const updated = await projectsApi.addMember(project.id, { userId: memberUserId.trim() });
      setProject(updated);
      setMemberUserId('');
      setSummary((prev) => (prev ? { ...prev, memberCount: updated.members.length } : prev));
    } catch (err) {
      setActionError(errDetails(err).message);
    } finally {
      setSaving(false);
    }
  };

  const handleRemoveMember = async (userId: string) => {
    if (!project) return;
    setSaving(true);
    setActionError(null);
    try {
      const updated = await projectsApi.removeMember(project.id, userId);
      setProject(updated);
      setSummary((prev) => (prev ? { ...prev, memberCount: updated.members.length } : prev));
    } catch (err) {
      setActionError(errDetails(err).message);
    } finally {
      setSaving(false);
    }
  };

  const handleHandoff = async () => {
    if (!project) return;
    setSaving(true);
    setActionError(null);
    try {
      await projectsApi.handoffSpecification(project.id, {
        title: handoffTitle.trim() || null,
        note: handoffNote.trim() || null,
        bomRevisionId: handoffBomId.trim() || null,
        version: project.version,
      });
      setHandoffOpen(false);
      setHandoffTitle('');
      setHandoffNote('');
      setHandoffBomId('');
      setActionSuccess('Спецификация передана в снабжение.');
      await loadDemands();
    } catch (err) {
      setActionError(errDetails(err).message);
    } finally {
      setSaving(false);
    }
  };

  if (loading && !project) {
    return <StateBanner kind="loading" />;
  }

  if (error || !project) {
    return (
      <Stack spacing={2}>
        <Box>
          <Button startIcon={<ArrowBackIcon />} onClick={onBack}>
            К реестру проектов
          </Button>
        </Box>
        <StateBanner
          kind={error?.forbidden ? 'forbidden' : 'error'}
          description={error?.message ?? 'Проект не найден'}
          traceId={error?.traceId}
          onRetry={() => void loadCore()}
        />
      </Stack>
    );
  }

  const statusMeta = PROJECT_STATUS_META[project.status];
  const prioMeta = PROJECT_PRIORITY_META[project.priority];
  const canOpen = project.status === 'DRAFT' || project.status === 'PLANNED';
  const canClose =
    project.status === 'IN_PROGRESS' ||
    project.status === 'ON_HOLD' ||
    project.status === 'COMPLETED';

  return (
    <Stack spacing={3}>
      <PageHeader
        title={`${project.number} — ${project.name}`}
        subtitle={project.fullName || project.customer || undefined}
        breadcrumbs={[
          { label: 'Проекты', onClick: onBack },
          { label: project.number },
        ]}
        actions={
          <>
            <StatusBadge label={statusMeta.label} tone={statusMeta.tone} size="medium" />
            <StatusBadge label={`Приоритет: ${prioMeta.label}`} tone={prioMeta.tone} size="small" />
            {canOpen && (
              <Button
                variant="contained"
                size="small"
                onClick={() => {
                  setOpeningReason('');
                  setOpenStart(project.plannedStartAt ?? '');
                  setOpenEnd(project.plannedEndAt ?? '');
                  setActionError(null);
                  setOpenDialog(true);
                }}
              >
                Открыть проект
              </Button>
            )}
            {canClose && (
              <Button
                variant="outlined"
                color="warning"
                size="small"
                onClick={() => {
                  setCloseReason('');
                  setActionError(null);
                  setCloseDialog(true);
                }}
              >
                Закрыть проект
              </Button>
            )}
            <Button
              startIcon={<RefreshIcon />}
              size="small"
              onClick={() => void loadCore()}
              disabled={loading}
            >
              Обновить
            </Button>
            <Button startIcon={<ArrowBackIcon />} size="small" onClick={onBack}>
              К списку
            </Button>
          </>
        }
      />

      {actionSuccess && (
        <Alert severity="success" onClose={() => setActionSuccess(null)}>
          {actionSuccess}
        </Alert>
      )}
      {actionError && (
        <Alert severity="error" onClose={() => setActionError(null)}>
          {actionError}
        </Alert>
      )}

      <Box sx={{ borderBottom: 1, borderColor: 'divider' }}>
        <Tabs
          value={tab}
          onChange={(_, val: DetailTab) => setTab(val)}
          variant="scrollable"
          scrollButtons="auto"
          aria-label="Разделы карточки проекта"
        >
          <Tab value="overview" label="Обзор" />
          <Tab
            value="stages"
            label={`Этапы${planSummary ? ` (${planSummary.completedStageCount}/${planSummary.stageCount})` : ''}`}
          />
          <Tab
            value="tasks"
            label={`Задачи${summary ? ` (${summary.taskCount})` : ''}`}
          />
          <Tab
            value="risks"
            label={`Риски${planSummary ? ` (${planSummary.openRiskCount})` : ''}`}
          />
          <Tab
            value="demands"
            label={`Потребности${summary ? ` (${summary.demandCount})` : ''}`}
          />
          <Tab
            value="documents"
            label={`Документы${summary ? ` (${summary.documentCount})` : ''}`}
          />
          <Tab value="history" label="История" />
          <Tab value="discussion" label="Обсуждение" />
          <Tab value="schedule" label="Договорный график" />
        </Tabs>
      </Box>

      {/* --- Tab 1: Overview --- */}
      {tab === 'overview' && (
        <Grid container spacing={3}>
          <Grid size={{ xs: 12, lg: 8 }}>
            <Card variant="outlined">
              <CardContent>
                <Typography variant="subtitle1" fontWeight={600} sx={{ mb: 2 }}>
                  Паспорт проекта
                </Typography>
                <Grid container spacing={2}>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <Typography variant="caption" color="text.secondary">
                      Тип проекта
                    </Typography>
                    <Typography variant="body2">
                      {project.projectType ? PROJECT_TYPE_LABELS[project.projectType] : '—'}
                    </Typography>
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <Typography variant="caption" color="text.secondary">
                      Заказчик
                    </Typography>
                    <Typography variant="body2">{project.customer ?? '—'}</Typography>
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <Typography variant="caption" color="text.secondary">
                      Ответственный (ownerId)
                    </Typography>
                    <Typography variant="body2">{project.ownerId}</Typography>
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <Typography variant="caption" color="text.secondary">
                      Подразделение (departmentId)
                    </Typography>
                    <Typography variant="body2">{project.departmentId ?? '—'}</Typography>
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <Typography variant="caption" color="text.secondary">
                      Плановые сроки
                    </Typography>
                    <Typography variant="body2" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                      {formatDateRu(project.plannedStartAt)} — {formatDateRu(project.plannedEndAt)}
                    </Typography>
                  </Grid>
                  <Grid size={{ xs: 12, sm: 6 }}>
                    <Typography variant="caption" color="text.secondary">
                      Версия карточки
                    </Typography>
                    <Typography variant="body2" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                      {project.version}
                    </Typography>
                  </Grid>
                  {project.openingReason && (
                    <Grid size={{ xs: 12 }}>
                      <Typography variant="caption" color="text.secondary">
                        Основание открытия
                      </Typography>
                      <Typography variant="body2">{project.openingReason}</Typography>
                    </Grid>
                  )}
                  <Grid size={{ xs: 12 }}>
                    <Typography variant="caption" color="text.secondary">
                      Описание
                    </Typography>
                    <Typography variant="body2">
                      {project.description || 'Описание не заполнено.'}
                    </Typography>
                  </Grid>
                </Grid>

                {summary && (
                  <>
                    <Divider sx={{ my: 2.5 }} />
                    <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1.5 }}>
                      <Chip label={`Задач: ${summary.taskCount}`} variant="outlined" />
                      <Chip label={`Открытых: ${summary.openTaskCount}`} color="info" variant="outlined" />
                      <Chip label={`Завершённых: ${summary.completedTaskCount}`} color="success" variant="outlined" />
                      <Chip label={`Потребностей: ${summary.demandCount}`} variant="outlined" />
                      <Chip label={`Документов: ${summary.documentCount}`} variant="outlined" />
                      <Chip label={`Участников: ${summary.memberCount}`} variant="outlined" />
                    </Box>
                  </>
                )}
              </CardContent>
            </Card>
          </Grid>

          <Grid size={{ xs: 12, lg: 4 }}>
            <Card variant="outlined">
              <CardContent>
                <Typography variant="subtitle1" fontWeight={600} sx={{ mb: 2 }}>
                  Участники ({project.members.length})
                </Typography>
                {summary?.canManageMembers && (
                  <Stack direction="row" spacing={1} sx={{ mb: 2 }}>
                    <TextField
                      label="ID пользователя"
                      value={memberUserId}
                      onChange={(e) => setMemberUserId(e.target.value)}
                      size="small"
                      fullWidth
                    />
                    <Button
                      variant="contained"
                      size="small"
                      onClick={() => void handleAddMember()}
                      disabled={saving || !memberUserId.trim()}
                    >
                      <AddIcon fontSize="small" />
                    </Button>
                  </Stack>
                )}
                {project.members.length === 0 ? (
                  <Typography variant="body2" color="text.secondary">
                    Участники ещё не назначены.
                  </Typography>
                ) : (
                  <Stack spacing={1}>
                    {project.members.map((m) => (
                      <Stack
                        key={m.userId}
                        direction="row"
                        justifyContent="space-between"
                        alignItems="center"
                        sx={{ py: 0.5, borderBottom: '1px solid', borderColor: 'divider' }}
                      >
                        <Box>
                          <Typography variant="body2">{m.fullName}</Typography>
                          <Typography variant="caption" color="text.secondary">
                            ID: {m.userId}
                          </Typography>
                        </Box>
                        {summary?.canManageMembers && (
                          <Button
                            size="small"
                            color="error"
                            onClick={() => void handleRemoveMember(m.userId)}
                            aria-label={`Удалить участника ${m.fullName}`}
                          >
                            <DeleteOutlineIcon fontSize="small" />
                          </Button>
                        )}
                      </Stack>
                    ))}
                  </Stack>
                )}
              </CardContent>
            </Card>
          </Grid>
        </Grid>
      )}

      {/* --- Tab 2: Stages & Milestones --- */}
      {tab === 'stages' && (
        <ProjectStagesTab
          projectId={project.id}
          planSummary={planSummary}
          onPlanChanged={() => void refreshPlanSummary()}
        />
      )}

      {/* --- Tab 3: Tasks --- */}
      {tab === 'tasks' && (
        <Stack spacing={2.5}>
          <Stack
            direction={{ xs: 'column', sm: 'row' }}
            spacing={2}
            justifyContent="space-between"
            alignItems={{ xs: 'stretch', sm: 'center' }}
          >
            <TextField
              select
              label="Статус задачи"
              value={taskStatusFilter}
              onChange={(e) => setTaskStatusFilter(e.target.value as TaskStatus | '')}
              size="small"
              sx={{ minWidth: 200 }}
            >
              <MenuItem value="">Все статусы</MenuItem>
              {Object.entries(TASK_STATUS_META).map(([k, meta]) => (
                <MenuItem key={k} value={k}>
                  {meta.label}
                </MenuItem>
              ))}
            </TextField>
            <Button startIcon={<RefreshIcon />} onClick={() => void loadTasks()} disabled={tasksLoading}>
              Обновить
            </Button>
          </Stack>

          {tasksLoading ? (
            <StateBanner kind="loading" />
          ) : tasksError ? (
            <StateBanner
              kind="error"
              description={tasksError.message}
              traceId={tasksError.traceId}
              onRetry={() => void loadTasks()}
            />
          ) : tasks.length === 0 ? (
            <StateBanner
              kind={taskStatusFilter ? 'no-matches' : 'empty'}
              title={taskStatusFilter ? 'Задач с таким статусом нет' : 'Задачи проекта пока не созданы'}
            />
          ) : (
            <TableContainer component={Paper} variant="outlined">
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Номер</TableCell>
                    <TableCell>Название</TableCell>
                    <TableCell>Статус</TableCell>
                    <TableCell>Исполнитель</TableCell>
                    <TableCell>Срок</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {tasks.map((task) => {
                    const meta = TASK_STATUS_META[task.status];
                    return (
                      <TableRow key={task.id}>
                        <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                          {task.number}
                        </TableCell>
                        <TableCell>{task.title}</TableCell>
                        <TableCell>
                          <StatusBadge label={meta.label} tone={meta.tone} />
                        </TableCell>
                        <TableCell>{task.assigneeId ?? '—'}</TableCell>
                        <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                          {formatDateRu(task.dueDate)}
                        </TableCell>
                      </TableRow>
                    );
                  })}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </Stack>
      )}

      {/* --- Tab 4: Risks --- */}
      {tab === 'risks' && (
        <ProjectRisksTab
          projectId={project.id}
          onPlanChanged={() => void refreshPlanSummary()}
        />
      )}

      {/* --- Tab 5: Demands & Supply --- */}
      {tab === 'demands' && (
        <Stack spacing={2.5}>
          <Stack direction="row" spacing={1.5} justifyContent="flex-end">
            <Button startIcon={<RefreshIcon />} onClick={() => void loadDemands()} disabled={demandsLoading}>
              Обновить
            </Button>
            <Button variant="contained" onClick={() => setHandoffOpen(true)}>
              Передать спецификацию в снабжение
            </Button>
          </Stack>

          {demandsLoading ? (
            <StateBanner kind="loading" />
          ) : demandsError ? (
            <StateBanner
              kind="error"
              description={demandsError.message}
              traceId={demandsError.traceId}
              onRetry={() => void loadDemands()}
            />
          ) : (
            <>
              {supplyOverview && (
                <Card variant="outlined">
                  <CardContent>
                    <Typography variant="subtitle1" fontWeight={600} sx={{ mb: 1.5 }}>
                      Сводка снабжения
                    </Typography>
                    {!supplyOverview.integrationAvailable && (
                      <Alert severity="info" sx={{ mb: 1.5 }}>
                        {supplyOverview.note ||
                          'Интеграция с модулем снабжения временно недоступна.'}
                      </Alert>
                    )}
                    <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1.5 }}>
                      <Chip label={`Заявок: ${supplyOverview.totalDemands}`} variant="outlined" />
                      <Chip
                        label={`Покрыто строк: ${supplyOverview.coveredLines} / ${supplyOverview.totalLines}`}
                        variant="outlined"
                      />
                      <Chip
                        label={`Открытых заказов: ${supplyOverview.openPurchaseOrders}`}
                        variant="outlined"
                      />
                    </Box>
                  </CardContent>
                </Card>
              )}

              {demands.length === 0 ? (
                <StateBanner
                  kind="empty"
                  title="Потребности по проекту не созданы"
                  description="Передайте спецификацию в снабжение или свяжите заявку с проектом."
                />
              ) : (
                <TableContainer component={Paper} variant="outlined">
                  <Table size="small">
                    <TableHead>
                      <TableRow>
                        <TableCell>Номер</TableCell>
                        <TableCell>Название</TableCell>
                        <TableCell>Статус</TableCell>
                        <TableCell>Создана</TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {demands.map((d) => (
                        <TableRow key={d.id}>
                          <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>{d.number}</TableCell>
                          <TableCell>{d.title}</TableCell>
                          <TableCell>{d.status}</TableCell>
                          <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                            {formatDateTimeRu(d.createdAt)}
                          </TableCell>
                        </TableRow>
                      ))}
                    </TableBody>
                  </Table>
                </TableContainer>
              )}
            </>
          )}
        </Stack>
      )}

      {/* --- Tab 6: Documents --- */}
      {tab === 'documents' && (
        <Stack spacing={2.5}>
          <Box sx={{ display: 'flex', justifyContent: 'flex-end' }}>
            <Button startIcon={<RefreshIcon />} onClick={() => void loadDocuments()} disabled={docsLoading}>
              Обновить
            </Button>
          </Box>
          {docsLoading ? (
            <StateBanner kind="loading" />
          ) : docsError ? (
            <StateBanner
              kind="error"
              description={docsError.message}
              traceId={docsError.traceId}
              onRetry={() => void loadDocuments()}
            />
          ) : documents.length === 0 ? (
            <StateBanner kind="empty" title="Связанные документы отсутствуют" />
          ) : (
            <TableContainer component={Paper} variant="outlined">
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Номер</TableCell>
                    <TableCell>Название</TableCell>
                    <TableCell>Тип</TableCell>
                    <TableCell>Статус</TableCell>
                    <TableCell>Обновлён</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {documents.map((doc) => (
                    <TableRow key={doc.id}>
                      <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>{doc.number}</TableCell>
                      <TableCell>{doc.title}</TableCell>
                      <TableCell>{doc.docType ?? '—'}</TableCell>
                      <TableCell>{doc.status}</TableCell>
                      <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                        {formatDateTimeRu(doc.updatedAt)}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </Stack>
      )}

      {/* --- Tab 7: History --- */}
      {tab === 'history' && (
        <Stack spacing={2.5}>
          <Box sx={{ display: 'flex', justifyContent: 'flex-end' }}>
            <Button startIcon={<RefreshIcon />} onClick={() => void loadHistory()} disabled={historyLoading}>
              Обновить
            </Button>
          </Box>
          {historyLoading ? (
            <StateBanner kind="loading" />
          ) : historyError ? (
            <StateBanner
              kind="error"
              description={historyError.message}
              traceId={historyError.traceId}
              onRetry={() => void loadHistory()}
            />
          ) : history.length === 0 ? (
            <StateBanner kind="empty" title="История изменений проекта пуста" />
          ) : (
            <TableContainer component={Paper} variant="outlined">
              <Table size="small">
                <TableHead>
                  <TableRow>
                    <TableCell>Дата</TableCell>
                    <TableCell>Событие</TableCell>
                    <TableCell>Пользователь</TableCell>
                    <TableCell>Подробности</TableCell>
                  </TableRow>
                </TableHead>
                <TableBody>
                  {history.map((entry) => (
                    <TableRow key={entry.id}>
                      <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                        {formatDateTimeRu(entry.createdAt)}
                      </TableCell>
                      <TableCell>
                        <Typography variant="body2" fontWeight={500}>
                          {entry.title}
                        </Typography>
                        <Typography variant="caption" color="text.secondary">
                          {entry.action}
                        </Typography>
                      </TableCell>
                      <TableCell>{entry.userName || entry.userId || '—'}</TableCell>
                      <TableCell>
                        {Object.keys(entry.payload).length === 0
                          ? '—'
                          : Object.entries(entry.payload)
                              .map(([k, v]) => `${k}: ${v}`)
                              .join(', ')}
                      </TableCell>
                    </TableRow>
                  ))}
                </TableBody>
              </Table>
            </TableContainer>
          )}
        </Stack>
      )}

      {/* --- Tab 8: Discussion --- */}
      {tab === 'discussion' && (
        <Alert severity="info">
          Обсуждение проекта подключается через отдельный модуль чатов (<code>src/features/chat</code>).
          Локальные сообщения в карточке проекта не создаются.
        </Alert>
      )}

      {/* --- Tab 9: Contract Schedule for this project --- */}
      {tab === 'schedule' && (
        <Stack spacing={2.5}>
          <Stack direction="row" spacing={1.5} justifyContent="flex-end">
            <Button startIcon={<RefreshIcon />} onClick={() => void loadSchedule()} disabled={scheduleLoading}>
              Обновить
            </Button>
            {schedule && (
              <Button
                startIcon={<HistoryOutlinedIcon />}
                variant="outlined"
                onClick={() => setSchedHistoryOpen(true)}
              >
                История и факты
              </Button>
            )}
            <Button
              startIcon={<SettingsOutlinedIcon />}
              variant="contained"
              onClick={() => setSettingsOpen(true)}
            >
              {schedule ? 'Настройки графика' : 'Создать договорный график'}
            </Button>
          </Stack>

          {scheduleLoading ? (
            <StateBanner kind="loading" />
          ) : scheduleError ? (
            <StateBanner
              kind="error"
              description={scheduleError.message}
              traceId={scheduleError.traceId}
              onRetry={() => void loadSchedule()}
            />
          ) : scheduleNotFound || !schedule ? (
            <StateBanner
              kind="empty"
              title="Договорный график не задан"
              description="Настройте номер договора, руководителя, даты и нормативные проценты для 5 точек графика."
            />
          ) : (
            <Card variant="outlined">
              <CardContent>
                <Stack
                  direction="row"
                  justifyContent="space-between"
                  alignItems="center"
                  flexWrap="wrap"
                  gap={1.5}
                  sx={{ mb: 2 }}
                >
                  <Box>
                    <Typography variant="subtitle1" fontWeight={600}>
                      Договор № {schedule.settings.number}
                    </Typography>
                    <Typography variant="caption" color="text.secondary">
                      Руководитель: {schedule.lead || 'Не назначен'} · Период:{' '}
                      {formatDateRu(schedule.settings.start)} — {formatDateRu(schedule.settings.due)}
                    </Typography>
                  </Box>
                  <StatusBadge
                    label={CONTRACT_STATUS_META[schedule.status].label}
                    tone={CONTRACT_STATUS_META[schedule.status].tone}
                  />
                </Stack>

                <TableContainer>
                  <Table size="small">
                    <TableHead>
                      <TableRow>
                        <TableCell>Точка</TableCell>
                        <TableCell>План</TableCell>
                        <TableCell>Факт</TableCell>
                        <TableCell>Автор</TableCell>
                        <TableCell>Комментарий</TableCell>
                        <TableCell align="right">Действие</TableCell>
                      </TableRow>
                    </TableHead>
                    <TableBody>
                      {[...schedule.points]
                        .sort((a, b) => a.position - b.position)
                        .map((pt) => {
                          const canAct = schedule.canManage || (schedule.canReport && !pt.actual);
                          return (
                            <TableRow key={pt.id}>
                              <TableCell>{pt.name || CONTRACT_POINT_NAMES[pt.position]}</TableCell>
                              <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                                {formatDateRu(pt.planned)}
                              </TableCell>
                              <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                                {formatDateRu(pt.actual)}
                              </TableCell>
                              <TableCell>{pt.author ?? '—'}</TableCell>
                              <TableCell>{pt.note ?? '—'}</TableCell>
                              <TableCell align="right">
                                {canAct && (
                                  <Button size="small" onClick={() => setCmdPoint(pt)}>
                                    {pt.actual ? 'Изменить' : 'Отметить'}
                                  </Button>
                                )}
                              </TableCell>
                            </TableRow>
                          );
                        })}
                    </TableBody>
                  </Table>
                </TableContainer>
              </CardContent>
            </Card>
          )}
        </Stack>
      )}

      {/* Open Project Dialog */}
      <Dialog
        open={openDialog}
        onClose={saving ? undefined : () => setOpenDialog(false)}
        fullWidth
        maxWidth="sm"
      >
        <DialogTitle>Открыть проект {project.number}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField
              label="Основание открытия"
              value={openingReason}
              onChange={(e) => setOpeningReason(e.target.value)}
              required
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="План начала"
                  type="date"
                  value={openStart}
                  onChange={(e) => setOpenStart(e.target.value)}
                  InputLabelProps={{ shrink: true }}
                  fullWidth
                  size="small"
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="План окончания"
                  type="date"
                  value={openEnd}
                  onChange={(e) => setOpenEnd(e.target.value)}
                  InputLabelProps={{ shrink: true }}
                  fullWidth
                  size="small"
                />
              </Grid>
            </Grid>
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setOpenDialog(false)} disabled={saving}>
            Отмена
          </Button>
          <Button variant="contained" onClick={() => void handleOpenProject()} disabled={saving}>
            {saving ? 'Выполнение…' : 'Открыть'}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Close Project Dialog */}
      <Dialog
        open={closeDialog}
        onClose={saving ? undefined : () => setCloseDialog(false)}
        fullWidth
        maxWidth="xs"
      >
        <DialogTitle>Закрыть проект {project.number}</DialogTitle>
        <DialogContent>
          <TextField
            label="Причина / итог закрытия"
            value={closeReason}
            onChange={(e) => setCloseReason(e.target.value)}
            multiline
            minRows={2}
            fullWidth
            size="small"
            sx={{ mt: 1 }}
          />
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setCloseDialog(false)} disabled={saving}>
            Отмена
          </Button>
          <Button
            variant="contained"
            color="warning"
            onClick={() => void handleCloseProject()}
            disabled={saving}
          >
            {saving ? 'Закрытие…' : 'Закрыть проект'}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Handoff Specification Dialog */}
      <Dialog
        open={handoffOpen}
        onClose={saving ? undefined : () => setHandoffOpen(false)}
        fullWidth
        maxWidth="sm"
      >
        <DialogTitle>Передать спецификацию в снабжение</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField
              label="Заголовок заявки"
              value={handoffTitle}
              onChange={(e) => setHandoffTitle(e.target.value)}
              fullWidth
              size="small"
            />
            <TextField
              label="ID ревизии спецификации (BOM)"
              value={handoffBomId}
              onChange={(e) => setHandoffBomId(e.target.value)}
              fullWidth
              size="small"
            />
            <TextField
              label="Комментарий"
              value={handoffNote}
              onChange={(e) => setHandoffNote(e.target.value)}
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setHandoffOpen(false)} disabled={saving}>
            Отмена
          </Button>
          <Button variant="contained" onClick={() => void handleHandoff()} disabled={saving}>
            {saving ? 'Отправка…' : 'Передать'}
          </Button>
        </DialogActions>
      </Dialog>

      <ContractPointCommandDialog
        open={Boolean(cmdPoint)}
        schedule={schedule}
        point={cmdPoint}
        onClose={() => setCmdPoint(null)}
        onSaved={(updated) => setSchedule(updated)}
      />

      <ContractSettingsDialog
        open={settingsOpen}
        projectId={project.id}
        projectName={project.name}
        ownerIdFallback={project.ownerId}
        schedule={schedule}
        onClose={() => setSettingsOpen(false)}
        onSaved={(updated) => {
          setSchedule(updated);
          setScheduleNotFound(false);
        }}
      />

      <ContractHistoryDialog
        open={schedHistoryOpen}
        schedule={schedule}
        onClose={() => setSchedHistoryOpen(false)}
      />
    </Stack>
  );
}
