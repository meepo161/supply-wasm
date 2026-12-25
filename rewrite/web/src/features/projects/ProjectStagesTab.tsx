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
import AddIcon from '@mui/icons-material/Add';
import PlayArrowOutlinedIcon from '@mui/icons-material/PlayArrowOutlined';
import CheckOutlinedIcon from '@mui/icons-material/CheckOutlined';
import BlockOutlinedIcon from '@mui/icons-material/BlockOutlined';
import EditOutlinedIcon from '@mui/icons-material/EditOutlined';
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutline';
import RefreshIcon from '@mui/icons-material/Refresh';
import { ApiError } from '../../api/client';
import { StateBanner } from '../../components/common/StateBanner';
import { StatusBadge } from '../../components/common/StatusBadge';
import { projectsApi } from './projectsApi';
import {
  MILESTONE_STATUS_META,
  STAGE_STATUS_META,
  type ProjectMilestoneDto,
  type ProjectPlanSummaryDto,
  type ProjectStageDto,
  type ProjectStageStatus,
  formatDateRu,
} from './projectsTypes';

interface ProjectStagesTabProps {
  projectId: string;
  planSummary: ProjectPlanSummaryDto | null;
  onPlanChanged?: () => void;
}

type StageCommandKind = 'start' | 'complete' | 'cancel';
type MilestoneCommandKind = 'reach' | 'miss';

function errInfo(err: unknown): { message: string; traceId?: string; forbidden?: boolean } {
  if (err instanceof ApiError) {
    return { message: err.message, traceId: err.traceId, forbidden: err.isForbidden };
  }
  return { message: err instanceof Error ? err.message : 'Ошибка выполнения операции' };
}

export function ProjectStagesTab({
  projectId,
  planSummary,
  onPlanChanged,
}: ProjectStagesTabProps) {
  const [stages, setStages] = useState<ProjectStageDto[]>([]);
  const [unassignedMilestones, setUnassignedMilestones] = useState<ProjectMilestoneDto[]>([]);
  const [statusFilter, setStatusFilter] = useState<ProjectStageStatus | ''>('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<{ message: string; traceId?: string; forbidden?: boolean } | null>(
    null,
  );
  const [actionError, setActionError] = useState<string | null>(null);

  // Stage form dialog
  const [stageDialogOpen, setStageDialogOpen] = useState(false);
  const [editingStage, setEditingStage] = useState<ProjectStageDto | null>(null);
  const [stageName, setStageName] = useState('');
  const [stageDesc, setStageDesc] = useState('');
  const [stageSeq, setStageSeq] = useState('');
  const [stageStart, setStageStart] = useState('');
  const [stageEnd, setStageEnd] = useState('');
  const [stageResponsible, setStageResponsible] = useState('');
  const [stageCriteria, setStageCriteria] = useState('');
  const [savingStage, setSavingStage] = useState(false);

  // Stage command dialog
  const [stageCmd, setStageCmd] = useState<{ stage: ProjectStageDto; kind: StageCommandKind } | null>(
    null,
  );
  const [stageCmdNote, setStageCmdNote] = useState('');
  const [runningCmd, setRunningCmd] = useState(false);

  // Milestone form dialog
  const [msDialogOpen, setMsDialogOpen] = useState(false);
  const [editingMs, setEditingMs] = useState<ProjectMilestoneDto | null>(null);
  const [msName, setMsName] = useState('');
  const [msStageId, setMsStageId] = useState('');
  const [msDesc, setMsDesc] = useState('');
  const [msPlannedAt, setMsPlannedAt] = useState('');
  const [msResponsible, setMsResponsible] = useState('');
  const [msNote, setMsNote] = useState('');
  const [savingMs, setSavingMs] = useState(false);

  // Milestone command dialog
  const [msCmd, setMsCmd] = useState<{ ms: ProjectMilestoneDto; kind: MilestoneCommandKind } | null>(
    null,
  );
  const [msCmdNote, setMsCmdNote] = useState('');

  const load = useCallback(
    async (signal?: AbortSignal) => {
      setLoading(true);
      setError(null);
      try {
        const [stageRows, allMilestones] = await Promise.all([
          projectsApi.listStages(projectId, statusFilter, signal),
          projectsApi.listMilestones(projectId, {}, signal),
        ]);
        if (signal?.aborted) return;
        setStages(stageRows);
        setUnassignedMilestones(allMilestones.filter((m) => !m.stageId));
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') return;
        setError(errInfo(err));
      } finally {
        if (!signal?.aborted) setLoading(false);
      }
    },
    [projectId, statusFilter],
  );

  useEffect(() => {
    const controller = new AbortController();
    void load(controller.signal);
    return () => controller.abort();
  }, [load]);

  const openCreateStage = () => {
    setEditingStage(null);
    setStageName('');
    setStageDesc('');
    setStageSeq(String(stages.length + 1));
    setStageStart('');
    setStageEnd('');
    setStageResponsible('');
    setStageCriteria('');
    setActionError(null);
    setStageDialogOpen(true);
  };

  const openEditStage = (stage: ProjectStageDto) => {
    setEditingStage(stage);
    setStageName(stage.name);
    setStageDesc(stage.description ?? '');
    setStageSeq(String(stage.sequence));
    setStageStart(stage.plannedStartAt ?? '');
    setStageEnd(stage.plannedEndAt ?? '');
    setStageResponsible(stage.responsibleId ?? '');
    setStageCriteria(stage.completionCriteria ?? '');
    setActionError(null);
    setStageDialogOpen(true);
  };

  const handleSaveStage = async () => {
    if (!stageName.trim()) {
      setActionError('Укажите название этапа');
      return;
    }
    setSavingStage(true);
    setActionError(null);
    try {
      const seqNum = stageSeq.trim() ? Number(stageSeq) : null;
      if (editingStage) {
        await projectsApi.updateStage(editingStage.id, {
          name: stageName.trim(),
          description: stageDesc.trim() || null,
          sequence: seqNum != null && Number.isFinite(seqNum) ? seqNum : null,
          plannedStartAt: stageStart || null,
          plannedEndAt: stageEnd || null,
          responsibleId: stageResponsible.trim() || null,
          completionCriteria: stageCriteria.trim() || null,
          version: editingStage.version,
        });
      } else {
        await projectsApi.createStage(projectId, {
          name: stageName.trim(),
          description: stageDesc.trim() || null,
          sequence: seqNum != null && Number.isFinite(seqNum) ? seqNum : null,
          plannedStartAt: stageStart || null,
          plannedEndAt: stageEnd || null,
          responsibleId: stageResponsible.trim() || null,
          completionCriteria: stageCriteria.trim() || null,
        });
      }
      setStageDialogOpen(false);
      await load();
      onPlanChanged?.();
    } catch (err) {
      setActionError(errInfo(err).message);
    } finally {
      setSavingStage(false);
    }
  };

  const handleRunStageCommand = async () => {
    if (!stageCmd) return;
    if (stageCmd.kind === 'cancel' && !stageCmdNote.trim()) {
      setActionError('Укажите причину отмены этапа');
      return;
    }
    setRunningCmd(true);
    setActionError(null);
    try {
      const body = { version: stageCmd.stage.version, note: stageCmdNote.trim() || null };
      if (stageCmd.kind === 'start') {
        await projectsApi.startStage(stageCmd.stage.id, body);
      } else if (stageCmd.kind === 'complete') {
        await projectsApi.completeStage(stageCmd.stage.id, body);
      } else {
        await projectsApi.cancelStage(stageCmd.stage.id, body);
      }
      setStageCmd(null);
      setStageCmdNote('');
      await load();
      onPlanChanged?.();
    } catch (err) {
      setActionError(errInfo(err).message);
    } finally {
      setRunningCmd(false);
    }
  };

  const handleDeleteStage = async (stage: ProjectStageDto) => {
    setActionError(null);
    try {
      await projectsApi.deleteStage(stage.id, stage.version);
      await load();
      onPlanChanged?.();
    } catch (err) {
      setActionError(errInfo(err).message);
    }
  };

  const openCreateMilestone = (stageId = '') => {
    setEditingMs(null);
    setMsName('');
    setMsStageId(stageId);
    setMsDesc('');
    setMsPlannedAt('');
    setMsResponsible('');
    setMsNote('');
    setActionError(null);
    setMsDialogOpen(true);
  };

  const openEditMilestone = (ms: ProjectMilestoneDto) => {
    setEditingMs(ms);
    setMsName(ms.name);
    setMsStageId(ms.stageId ?? '');
    setMsDesc(ms.description ?? '');
    setMsPlannedAt(ms.plannedAt ?? '');
    setMsResponsible(ms.responsibleId ?? '');
    setMsNote(ms.note ?? '');
    setActionError(null);
    setMsDialogOpen(true);
  };

  const handleSaveMilestone = async () => {
    if (!msName.trim()) {
      setActionError('Укажите название вехи');
      return;
    }
    setSavingMs(true);
    setActionError(null);
    try {
      if (editingMs) {
        await projectsApi.updateMilestone(editingMs.id, {
          name: msName.trim(),
          stageId: msStageId || null,
          description: msDesc.trim() || null,
          plannedAt: msPlannedAt || null,
          responsibleId: msResponsible.trim() || null,
          note: msNote.trim() || null,
          version: editingMs.version,
        });
      } else {
        await projectsApi.createMilestone(projectId, {
          name: msName.trim(),
          stageId: msStageId || null,
          description: msDesc.trim() || null,
          plannedAt: msPlannedAt || null,
          responsibleId: msResponsible.trim() || null,
        });
      }
      setMsDialogOpen(false);
      await load();
      onPlanChanged?.();
    } catch (err) {
      setActionError(errInfo(err).message);
    } finally {
      setSavingMs(false);
    }
  };

  const handleRunMsCommand = async () => {
    if (!msCmd) return;
    setRunningCmd(true);
    setActionError(null);
    try {
      const body = { version: msCmd.ms.version, note: msCmdNote.trim() || null };
      if (msCmd.kind === 'reach') {
        await projectsApi.reachMilestone(msCmd.ms.id, body);
      } else {
        await projectsApi.missMilestone(msCmd.ms.id, body);
      }
      setMsCmd(null);
      setMsCmdNote('');
      await load();
      onPlanChanged?.();
    } catch (err) {
      setActionError(errInfo(err).message);
    } finally {
      setRunningCmd(false);
    }
  };

  const handleDeleteMs = async (ms: ProjectMilestoneDto) => {
    setActionError(null);
    try {
      await projectsApi.deleteMilestone(ms.id, ms.version);
      await load();
      onPlanChanged?.();
    } catch (err) {
      setActionError(errInfo(err).message);
    }
  };

  const renderMilestoneTable = (milestones: ProjectMilestoneDto[]) => (
    <TableContainer>
      <Table size="small">
        <TableHead>
          <TableRow>
            <TableCell>Веха</TableCell>
            <TableCell>Статус</TableCell>
            <TableCell>План</TableCell>
            <TableCell>Факт</TableCell>
            <TableCell>Ответственный</TableCell>
            <TableCell>Примечание</TableCell>
            <TableCell align="right">Действия</TableCell>
          </TableRow>
        </TableHead>
        <TableBody>
          {milestones.map((ms) => {
            const meta = MILESTONE_STATUS_META[ms.status];
            const isPlanned = ms.status === 'PLANNED';
            return (
              <TableRow key={ms.id}>
                <TableCell>
                  <Typography variant="body2" fontWeight={500}>
                    {ms.name}
                  </Typography>
                  {ms.description && (
                    <Typography variant="caption" color="text.secondary">
                      {ms.description}
                    </Typography>
                  )}
                </TableCell>
                <TableCell>
                  <StatusBadge label={meta.label} tone={meta.tone} />
                </TableCell>
                <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                  {formatDateRu(ms.plannedAt)}
                </TableCell>
                <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                  {formatDateRu(ms.actualAt)}
                </TableCell>
                <TableCell>{ms.responsibleId ?? '—'}</TableCell>
                <TableCell>{ms.note ?? '—'}</TableCell>
                <TableCell align="right">
                  <Stack direction="row" spacing={1} justifyContent="flex-end">
                    {isPlanned && (
                      <>
                        <Button
                          size="small"
                          color="success"
                          onClick={() => {
                            setMsCmd({ ms, kind: 'reach' });
                            setMsCmdNote('');
                            setActionError(null);
                          }}
                        >
                          Достигнута
                        </Button>
                        <Button
                          size="small"
                          color="error"
                          onClick={() => {
                            setMsCmd({ ms, kind: 'miss' });
                            setMsCmdNote('');
                            setActionError(null);
                          }}
                        >
                          Сорвана
                        </Button>
                        <Button
                          size="small"
                          onClick={() => openEditMilestone(ms)}
                          aria-label={`Изменить веху ${ms.name}`}
                        >
                          <EditOutlinedIcon fontSize="small" />
                        </Button>
                        <Button
                          size="small"
                          color="error"
                          onClick={() => void handleDeleteMs(ms)}
                          aria-label={`Удалить веху ${ms.name}`}
                        >
                          <DeleteOutlineIcon fontSize="small" />
                        </Button>
                      </>
                    )}
                  </Stack>
                </TableCell>
              </TableRow>
            );
          })}
        </TableBody>
      </Table>
    </TableContainer>
  );

  return (
    <Stack spacing={3}>
      {planSummary && (
        <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1.5 }}>
          <Chip
            label={`Этапы: ${planSummary.completedStageCount} / ${planSummary.stageCount}`}
            variant="outlined"
          />
          {planSummary.currentStageName && (
            <Chip
              color="info"
              label={`Текущий этап: ${planSummary.currentStageName}`}
              variant="outlined"
            />
          )}
          <Chip
            label={`Вехи: ${planSummary.reachedMilestoneCount} / ${planSummary.milestoneCount}`}
            variant="outlined"
          />
          {planSummary.nextMilestoneName && (
            <Chip
              label={`Ближайшая веха: ${planSummary.nextMilestoneName} (${formatDateRu(planSummary.nextMilestonePlannedAt)})`}
              variant="outlined"
            />
          )}
        </Box>
      )}

      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={2}
        alignItems={{ xs: 'stretch', sm: 'center' }}
        justifyContent="space-between"
      >
        <TextField
          select
          label="Статус этапа"
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as ProjectStageStatus | '')}
          size="small"
          sx={{ minWidth: 200 }}
        >
          <MenuItem value="">Все статусы</MenuItem>
          {Object.entries(STAGE_STATUS_META).map(([key, meta]) => (
            <MenuItem key={key} value={key}>
              {meta.label}
            </MenuItem>
          ))}
        </TextField>

        <Stack direction="row" spacing={1.5} flexWrap="wrap">
          <Button
            startIcon={<RefreshIcon />}
            onClick={() => void load()}
            disabled={loading}
          >
            Обновить
          </Button>
          <Button startIcon={<AddIcon />} variant="outlined" onClick={() => openCreateMilestone('')}>
            Добавить веху
          </Button>
          <Button startIcon={<AddIcon />} variant="contained" onClick={openCreateStage}>
            Добавить этап
          </Button>
        </Stack>
      </Stack>

      {actionError && (
        <Alert severity="error" onClose={() => setActionError(null)}>
          {actionError}
        </Alert>
      )}

      {loading ? (
        <StateBanner kind="loading" />
      ) : error ? (
        <StateBanner
          kind={error.forbidden ? 'forbidden' : 'error'}
          description={error.message}
          traceId={error.traceId}
          onRetry={() => void load()}
        />
      ) : stages.length === 0 && unassignedMilestones.length === 0 ? (
        <StateBanner
          kind={statusFilter ? 'no-matches' : 'empty'}
          title={statusFilter ? 'Нет этапов с выбранным статусом' : 'Этапы плана ещё не добавлены'}
          description={
            statusFilter
              ? 'Сбросьте фильтр статуса, чтобы увидеть все этапы.'
              : 'Добавьте первый этап или веху, чтобы сформировать план проекта.'
          }
        />
      ) : (
        <Stack spacing={2.5}>
          {stages.map((stage) => {
            const meta = STAGE_STATUS_META[stage.status];
            const isTerminal = stage.status === 'COMPLETED' || stage.status === 'CANCELLED';
            return (
              <Card key={stage.id} variant="outlined">
                <CardContent>
                  <Stack
                    direction={{ xs: 'column', md: 'row' }}
                    spacing={2}
                    justifyContent="space-between"
                    alignItems={{ xs: 'flex-start', md: 'center' }}
                  >
                    <Box sx={{ minWidth: 0 }}>
                      <Stack direction="row" spacing={1.5} alignItems="center" flexWrap="wrap">
                        <Typography variant="subtitle1" fontWeight={600}>
                          {stage.sequence}. {stage.name}
                        </Typography>
                        <StatusBadge label={meta.label} tone={meta.tone} />
                      </Stack>
                      {stage.description && (
                        <Typography variant="body2" color="text.secondary" sx={{ mt: 0.5 }}>
                          {stage.description}
                        </Typography>
                      )}
                      <Stack direction="row" spacing={2.5} flexWrap="wrap" sx={{ mt: 1 }}>
                        <Typography variant="caption" color="text.secondary" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                          План: {formatDateRu(stage.plannedStartAt)} — {formatDateRu(stage.plannedEndAt)}
                        </Typography>
                        {(stage.actualStartAt || stage.actualEndAt) && (
                          <Typography variant="caption" color="text.secondary" sx={{ fontVariantNumeric: 'tabular-nums' }}>
                            Факт: {formatDateRu(stage.actualStartAt)} — {formatDateRu(stage.actualEndAt)}
                          </Typography>
                        )}
                        {stage.responsibleId && (
                          <Typography variant="caption" color="text.secondary">
                            Ответственный: {stage.responsibleId}
                          </Typography>
                        )}
                      </Stack>
                      {stage.completionCriteria && (
                        <Typography variant="caption" color="text.secondary" sx={{ display: 'block', mt: 0.5 }}>
                          Критерий завершения: {stage.completionCriteria}
                        </Typography>
                      )}
                      {stage.cancelReason && (
                        <Typography variant="caption" color="error" sx={{ display: 'block', mt: 0.5 }}>
                          Причина отмены: {stage.cancelReason}
                        </Typography>
                      )}
                    </Box>

                    {/* Per U015: no active execution commands for COMPLETED or CANCELLED stages */}
                    {!isTerminal && (
                      <Stack direction="row" spacing={1} flexWrap="wrap">
                        {stage.status === 'PLANNED' && (
                          <Button
                            size="small"
                            variant="contained"
                            startIcon={<PlayArrowOutlinedIcon />}
                            onClick={() => {
                              setStageCmd({ stage, kind: 'start' });
                              setStageCmdNote('');
                              setActionError(null);
                            }}
                          >
                            Запустить
                          </Button>
                        )}
                        {stage.status === 'IN_PROGRESS' && (
                          <Button
                            size="small"
                            variant="contained"
                            color="success"
                            startIcon={<CheckOutlinedIcon />}
                            onClick={() => {
                              setStageCmd({ stage, kind: 'complete' });
                              setStageCmdNote('');
                              setActionError(null);
                            }}
                          >
                            Завершить
                          </Button>
                        )}
                        <Button
                          size="small"
                          color="warning"
                          startIcon={<BlockOutlinedIcon />}
                          onClick={() => {
                            setStageCmd({ stage, kind: 'cancel' });
                            setStageCmdNote('');
                            setActionError(null);
                          }}
                        >
                          Отменить
                        </Button>
                        <Button
                          size="small"
                          startIcon={<EditOutlinedIcon />}
                          onClick={() => openEditStage(stage)}
                        >
                          Изменить
                        </Button>
                        <Button
                          size="small"
                          startIcon={<AddIcon />}
                          onClick={() => openCreateMilestone(stage.id)}
                        >
                          Веха
                        </Button>
                        {stage.status === 'PLANNED' && (
                          <Button
                            size="small"
                            color="error"
                            startIcon={<DeleteOutlineIcon />}
                            onClick={() => void handleDeleteStage(stage)}
                          >
                            Удалить
                          </Button>
                        )}
                      </Stack>
                    )}
                  </Stack>

                  {stage.milestones.length > 0 && (
                    <Box sx={{ mt: 2 }}>
                      <Divider sx={{ mb: 1.5 }} />
                      <Typography variant="caption" color="text.secondary" sx={{ mb: 1, display: 'block' }}>
                        Вехи этапа ({stage.milestones.length})
                      </Typography>
                      {renderMilestoneTable(stage.milestones)}
                    </Box>
                  )}
                </CardContent>
              </Card>
            );
          })}

          {unassignedMilestones.length > 0 && (
            <Card variant="outlined">
              <CardContent>
                <Typography variant="subtitle1" fontWeight={600} sx={{ mb: 1.5 }}>
                  Вехи без привязки к этапу ({unassignedMilestones.length})
                </Typography>
                {renderMilestoneTable(unassignedMilestones)}
              </CardContent>
            </Card>
          )}
        </Stack>
      )}

      {/* Stage Create / Edit Dialog */}
      <Dialog
        open={stageDialogOpen}
        onClose={savingStage ? undefined : () => setStageDialogOpen(false)}
        fullWidth
        maxWidth="sm"
      >
        <DialogTitle>{editingStage ? 'Редактировать этап' : 'Новый этап проекта'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, sm: 9 }}>
                <TextField
                  label="Название этапа"
                  value={stageName}
                  onChange={(e) => setStageName(e.target.value)}
                  required
                  fullWidth
                  size="small"
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 3 }}>
                <TextField
                  label="Порядок"
                  type="number"
                  value={stageSeq}
                  onChange={(e) => setStageSeq(e.target.value)}
                  fullWidth
                  size="small"
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="План начала"
                  type="date"
                  value={stageStart}
                  onChange={(e) => setStageStart(e.target.value)}
                  InputLabelProps={{ shrink: true }}
                  fullWidth
                  size="small"
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="План окончания"
                  type="date"
                  value={stageEnd}
                  onChange={(e) => setStageEnd(e.target.value)}
                  InputLabelProps={{ shrink: true }}
                  fullWidth
                  size="small"
                />
              </Grid>
            </Grid>
            <TextField
              label="ID ответственного"
              value={stageResponsible}
              onChange={(e) => setStageResponsible(e.target.value)}
              fullWidth
              size="small"
            />
            <TextField
              label="Описание"
              value={stageDesc}
              onChange={(e) => setStageDesc(e.target.value)}
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
            <TextField
              label="Критерий завершения"
              value={stageCriteria}
              onChange={(e) => setStageCriteria(e.target.value)}
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setStageDialogOpen(false)} disabled={savingStage}>
            Отмена
          </Button>
          <Button variant="contained" onClick={() => void handleSaveStage()} disabled={savingStage}>
            {savingStage ? 'Сохранение…' : 'Сохранить'}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Stage Command Dialog */}
      <Dialog
        open={Boolean(stageCmd)}
        onClose={runningCmd ? undefined : () => setStageCmd(null)}
        fullWidth
        maxWidth="xs"
      >
        <DialogTitle>
          {stageCmd?.kind === 'start'
            ? 'Запустить этап'
            : stageCmd?.kind === 'complete'
              ? 'Завершить этап'
              : 'Отменить этап'}
        </DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Typography variant="body2">{stageCmd?.stage.name}</Typography>
            <TextField
              label={stageCmd?.kind === 'cancel' ? 'Причина отмены' : 'Комментарий'}
              value={stageCmdNote}
              onChange={(e) => setStageCmdNote(e.target.value)}
              required={stageCmd?.kind === 'cancel'}
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setStageCmd(null)} disabled={runningCmd}>
            Отмена
          </Button>
          <Button
            variant="contained"
            color={stageCmd?.kind === 'cancel' ? 'warning' : stageCmd?.kind === 'complete' ? 'success' : 'primary'}
            onClick={() => void handleRunStageCommand()}
            disabled={runningCmd}
          >
            {runningCmd ? 'Выполнение…' : 'Подтвердить'}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Milestone Create / Edit Dialog */}
      <Dialog
        open={msDialogOpen}
        onClose={savingMs ? undefined : () => setMsDialogOpen(false)}
        fullWidth
        maxWidth="sm"
      >
        <DialogTitle>{editingMs ? 'Редактировать веху' : 'Новая веха'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField
              label="Название вехи"
              value={msName}
              onChange={(e) => setMsName(e.target.value)}
              required
              fullWidth
              size="small"
            />
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  select
                  label="Этап"
                  value={msStageId}
                  onChange={(e) => setMsStageId(e.target.value)}
                  fullWidth
                  size="small"
                >
                  <MenuItem value="">Без этапа</MenuItem>
                  {stages.map((s) => (
                    <MenuItem key={s.id} value={s.id}>
                      {s.sequence}. {s.name}
                    </MenuItem>
                  ))}
                </TextField>
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="Плановая дата"
                  type="date"
                  value={msPlannedAt}
                  onChange={(e) => setMsPlannedAt(e.target.value)}
                  InputLabelProps={{ shrink: true }}
                  fullWidth
                  size="small"
                />
              </Grid>
            </Grid>
            <TextField
              label="ID ответственного"
              value={msResponsible}
              onChange={(e) => setMsResponsible(e.target.value)}
              fullWidth
              size="small"
            />
            <TextField
              label="Описание"
              value={msDesc}
              onChange={(e) => setMsDesc(e.target.value)}
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
            {editingMs && (
              <TextField
                label="Примечание"
                value={msNote}
                onChange={(e) => setMsNote(e.target.value)}
                fullWidth
                size="small"
              />
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setMsDialogOpen(false)} disabled={savingMs}>
            Отмена
          </Button>
          <Button variant="contained" onClick={() => void handleSaveMilestone()} disabled={savingMs}>
            {savingMs ? 'Сохранение…' : 'Сохранить'}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Milestone Command Dialog */}
      <Dialog
        open={Boolean(msCmd)}
        onClose={runningCmd ? undefined : () => setMsCmd(null)}
        fullWidth
        maxWidth="xs"
      >
        <DialogTitle>
          {msCmd?.kind === 'reach' ? 'Отметить веху достигнутой' : 'Отметить веху сорванной'}
        </DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Typography variant="body2">{msCmd?.ms.name}</Typography>
            <TextField
              label="Примечание"
              value={msCmdNote}
              onChange={(e) => setMsCmdNote(e.target.value)}
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setMsCmd(null)} disabled={runningCmd}>
            Отмена
          </Button>
          <Button
            variant="contained"
            color={msCmd?.kind === 'miss' ? 'error' : 'success'}
            onClick={() => void handleRunMsCommand()}
            disabled={runningCmd}
          >
            {runningCmd ? 'Выполнение…' : 'Подтвердить'}
          </Button>
        </DialogActions>
      </Dialog>
    </Stack>
  );
}
