import { useCallback, useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Grid2 as Grid,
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
import AddIcon from '@mui/icons-material/Add';
import RefreshIcon from '@mui/icons-material/Refresh';
import EditOutlinedIcon from '@mui/icons-material/EditOutlined';
import DeleteOutlineIcon from '@mui/icons-material/DeleteOutline';
import { ApiError } from '../../api/client';
import { StateBanner } from '../../components/common/StateBanner';
import { StatusBadge } from '../../components/common/StatusBadge';
import { projectsApi } from './projectsApi';
import {
  RISK_CATEGORY_LABELS,
  RISK_CRITICALITY_META,
  RISK_LEVEL_LABELS,
  RISK_STATUS_META,
  type ProjectRiskCategory,
  type ProjectRiskCriticality,
  type ProjectRiskDto,
  type ProjectRiskLevel,
  type ProjectRiskStatus,
  formatDateRu,
} from './projectsTypes';

interface ProjectRisksTabProps {
  projectId: string;
  onPlanChanged?: () => void;
}

function getErr(err: unknown): { message: string; traceId?: string; forbidden?: boolean } {
  if (err instanceof ApiError) {
    return { message: err.message, traceId: err.traceId, forbidden: err.isForbidden };
  }
  return { message: err instanceof Error ? err.message : 'Ошибка выполнения операции' };
}

export function ProjectRisksTab({ projectId, onPlanChanged }: ProjectRisksTabProps) {
  const [risks, setRisks] = useState<ProjectRiskDto[]>([]);
  const [statusFilter, setStatusFilter] = useState<ProjectRiskStatus | ''>('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<{ message: string; traceId?: string; forbidden?: boolean } | null>(
    null,
  );
  const [actionError, setActionError] = useState<string | null>(null);

  // Create / Edit dialog
  const [dialogOpen, setDialogOpen] = useState(false);
  const [editingRisk, setEditingRisk] = useState<ProjectRiskDto | null>(null);
  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [category, setCategory] = useState<ProjectRiskCategory>('TECHNICAL');
  const [probability, setProbability] = useState<ProjectRiskLevel>('MEDIUM');
  const [impact, setImpact] = useState<ProjectRiskLevel>('MEDIUM');
  const [criticality, setCriticality] = useState<ProjectRiskCriticality>('MEDIUM');
  const [responsibleId, setResponsibleId] = useState('');
  const [responsePlan, setResponsePlan] = useState('');
  const [dueDate, setDueDate] = useState('');
  const [saving, setSaving] = useState(false);

  // Close dialog
  const [closingRisk, setClosingRisk] = useState<ProjectRiskDto | null>(null);
  const [closeStatus, setCloseStatus] = useState<'CLOSED' | 'ACCEPTED'>('CLOSED');
  const [closeOutcome, setCloseOutcome] = useState('');

  // Note command dialog (mitigate / reopen)
  const [noteCmd, setNoteCmd] = useState<{ risk: ProjectRiskDto; kind: 'mitigate' | 'reopen' } | null>(
    null,
  );
  const [cmdNote, setCmdNote] = useState('');
  const [runningCmd, setRunningCmd] = useState(false);

  const load = useCallback(
    async (signal?: AbortSignal) => {
      setLoading(true);
      setError(null);
      try {
        const rows = await projectsApi.listRisks(projectId, statusFilter, signal);
        if (signal?.aborted) return;
        setRisks(rows);
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') return;
        setError(getErr(err));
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

  const openCreate = () => {
    setEditingRisk(null);
    setTitle('');
    setDescription('');
    setCategory('TECHNICAL');
    setProbability('MEDIUM');
    setImpact('MEDIUM');
    setCriticality('MEDIUM');
    setResponsibleId('');
    setResponsePlan('');
    setDueDate('');
    setActionError(null);
    setDialogOpen(true);
  };

  const openEdit = (risk: ProjectRiskDto) => {
    setEditingRisk(risk);
    setTitle(risk.title);
    setDescription(risk.description ?? '');
    setCategory(risk.category);
    setProbability(risk.probability);
    setImpact(risk.impact);
    setCriticality(risk.criticality);
    setResponsibleId(risk.responsibleId ?? '');
    setResponsePlan(risk.responsePlan ?? '');
    setDueDate(risk.dueDate ?? '');
    setActionError(null);
    setDialogOpen(true);
  };

  const handleSave = async () => {
    if (!title.trim()) {
      setActionError('Укажите название риска');
      return;
    }
    setSaving(true);
    setActionError(null);
    try {
      if (editingRisk) {
        await projectsApi.updateRisk(editingRisk.id, {
          title: title.trim(),
          description: description.trim() || null,
          category,
          probability,
          impact,
          criticality,
          responsibleId: responsibleId.trim() || null,
          responsePlan: responsePlan.trim() || null,
          dueDate: dueDate || null,
          version: editingRisk.version,
        });
      } else {
        await projectsApi.createRisk(projectId, {
          title: title.trim(),
          description: description.trim() || null,
          category,
          probability,
          impact,
          criticality,
          responsibleId: responsibleId.trim() || null,
          responsePlan: responsePlan.trim() || null,
          dueDate: dueDate || null,
        });
      }
      setDialogOpen(false);
      await load();
      onPlanChanged?.();
    } catch (err) {
      setActionError(getErr(err).message);
    } finally {
      setSaving(false);
    }
  };

  const handleRunNoteCmd = async () => {
    if (!noteCmd) return;
    setRunningCmd(true);
    setActionError(null);
    try {
      const body = { version: noteCmd.risk.version, note: cmdNote.trim() || null };
      if (noteCmd.kind === 'mitigate') {
        await projectsApi.mitigateRisk(noteCmd.risk.id, body);
      } else {
        await projectsApi.reopenRisk(noteCmd.risk.id, body);
      }
      setNoteCmd(null);
      setCmdNote('');
      await load();
      onPlanChanged?.();
    } catch (err) {
      setActionError(getErr(err).message);
    } finally {
      setRunningCmd(false);
    }
  };

  const handleCloseRisk = async () => {
    if (!closingRisk) return;
    if (!closeOutcome.trim()) {
      setActionError('Укажите итог закрытия или принятия риска');
      return;
    }
    setRunningCmd(true);
    setActionError(null);
    try {
      await projectsApi.closeRisk(closingRisk.id, {
        version: closingRisk.version,
        outcome: closeOutcome.trim(),
        status: closeStatus,
      });
      setClosingRisk(null);
      setCloseOutcome('');
      await load();
      onPlanChanged?.();
    } catch (err) {
      setActionError(getErr(err).message);
    } finally {
      setRunningCmd(false);
    }
  };

  const handleDelete = async (risk: ProjectRiskDto) => {
    setActionError(null);
    try {
      await projectsApi.deleteRisk(risk.id, risk.version);
      await load();
      onPlanChanged?.();
    } catch (err) {
      setActionError(getErr(err).message);
    }
  };

  const openCount = risks.filter((r) => r.status === 'OPEN').length;
  const mitigatingCount = risks.filter((r) => r.status === 'MITIGATING').length;
  const criticalCount = risks.filter(
    (r) =>
      r.criticality === 'CRITICAL' && (r.status === 'OPEN' || r.status === 'MITIGATING'),
  ).length;

  return (
    <Stack spacing={3}>
      <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 1.5 }}>
        <Chip label={`Всего: ${risks.length}`} variant="outlined" />
        <Chip color="warning" label={`Открытых: ${openCount}`} variant="outlined" />
        <Chip color="info" label={`В снижении: ${mitigatingCount}`} variant="outlined" />
        <Chip
          color={criticalCount > 0 ? 'error' : 'default'}
          label={`Критических активных: ${criticalCount}`}
          variant="outlined"
        />
      </Box>

      <Stack
        direction={{ xs: 'column', sm: 'row' }}
        spacing={2}
        justifyContent="space-between"
        alignItems={{ xs: 'stretch', sm: 'center' }}
      >
        <TextField
          select
          label="Статус риска"
          value={statusFilter}
          onChange={(e) => setStatusFilter(e.target.value as ProjectRiskStatus | '')}
          size="small"
          sx={{ minWidth: 200 }}
        >
          <MenuItem value="">Все статусы</MenuItem>
          {Object.entries(RISK_STATUS_META).map(([k, meta]) => (
            <MenuItem key={k} value={k}>
              {meta.label}
            </MenuItem>
          ))}
        </TextField>

        <Stack direction="row" spacing={1.5}>
          <Button startIcon={<RefreshIcon />} onClick={() => void load()} disabled={loading}>
            Обновить
          </Button>
          <Button startIcon={<AddIcon />} variant="contained" onClick={openCreate}>
            Добавить риск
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
      ) : risks.length === 0 ? (
        <StateBanner
          kind={statusFilter ? 'no-matches' : 'empty'}
          title={statusFilter ? 'Риски с выбранным статусом не найдены' : 'Риски проекта не зафиксированы'}
          description={
            statusFilter
              ? 'Сбросьте фильтр, чтобы увидеть остальные риски.'
              : 'Добавьте риск, чтобы отслеживать угрозы срокам, снабжению или бюджету.'
          }
        />
      ) : (
        <TableContainer component={Paper} variant="outlined">
          <Table size="small">
            <TableHead>
              <TableRow>
                <TableCell>Риск</TableCell>
                <TableCell>Категория</TableCell>
                <TableCell>Вер. / Влияние</TableCell>
                <TableCell>Критичность</TableCell>
                <TableCell>Статус</TableCell>
                <TableCell>Срок</TableCell>
                <TableCell>Ответственный</TableCell>
                <TableCell align="right">Действия</TableCell>
              </TableRow>
            </TableHead>
            <TableBody>
              {risks.map((risk) => {
                const critMeta = RISK_CRITICALITY_META[risk.criticality];
                const statusMeta = RISK_STATUS_META[risk.status];
                return (
                  <TableRow key={risk.id}>
                    <TableCell>
                      <Typography variant="body2" fontWeight={500}>
                        {risk.title}
                      </Typography>
                      {risk.responsePlan && (
                        <Typography variant="caption" color="text.secondary" sx={{ display: 'block' }}>
                          План: {risk.responsePlan}
                        </Typography>
                      )}
                      {risk.outcome && (
                        <Typography variant="caption" color="success.main" sx={{ display: 'block' }}>
                          Итог: {risk.outcome}
                        </Typography>
                      )}
                    </TableCell>
                    <TableCell>{RISK_CATEGORY_LABELS[risk.category]}</TableCell>
                    <TableCell>
                      {RISK_LEVEL_LABELS[risk.probability]} / {RISK_LEVEL_LABELS[risk.impact]}
                    </TableCell>
                    <TableCell>
                      <StatusBadge label={critMeta.label} tone={critMeta.tone} />
                    </TableCell>
                    <TableCell>
                      <StatusBadge label={statusMeta.label} tone={statusMeta.tone} />
                    </TableCell>
                    <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                      {formatDateRu(risk.dueDate)}
                    </TableCell>
                    <TableCell>{risk.responsibleId ?? '—'}</TableCell>
                    <TableCell align="right">
                      <Stack direction="row" spacing={1} justifyContent="flex-end" flexWrap="wrap">
                        {risk.status === 'OPEN' && (
                          <Button
                            size="small"
                            onClick={() => {
                              setNoteCmd({ risk, kind: 'mitigate' });
                              setCmdNote('');
                              setActionError(null);
                            }}
                          >
                            Снижать
                          </Button>
                        )}
                        {(risk.status === 'OPEN' || risk.status === 'MITIGATING') && (
                          <Button
                            size="small"
                            color="success"
                            onClick={() => {
                              setClosingRisk(risk);
                              setCloseStatus('CLOSED');
                              setCloseOutcome('');
                              setActionError(null);
                            }}
                          >
                            Закрыть
                          </Button>
                        )}
                        {risk.status !== 'OPEN' && (
                          <Button
                            size="small"
                            onClick={() => {
                              setNoteCmd({ risk, kind: 'reopen' });
                              setCmdNote('');
                              setActionError(null);
                            }}
                          >
                            Переоткрыть
                          </Button>
                        )}
                        <Button
                          size="small"
                          onClick={() => openEdit(risk)}
                          aria-label={`Изменить риск ${risk.title}`}
                        >
                          <EditOutlinedIcon fontSize="small" />
                        </Button>
                        <Button
                          size="small"
                          color="error"
                          onClick={() => void handleDelete(risk)}
                          aria-label={`Удалить риск ${risk.title}`}
                        >
                          <DeleteOutlineIcon fontSize="small" />
                        </Button>
                      </Stack>
                    </TableCell>
                  </TableRow>
                );
              })}
            </TableBody>
          </Table>
        </TableContainer>
      )}

      {/* Create / Edit Risk Dialog */}
      <Dialog
        open={dialogOpen}
        onClose={saving ? undefined : () => setDialogOpen(false)}
        fullWidth
        maxWidth="sm"
      >
        <DialogTitle>{editingRisk ? 'Редактировать риск' : 'Новый риск проекта'}</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <TextField
              label="Название риска"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              required
              fullWidth
              size="small"
            />
            <Grid container spacing={2}>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  select
                  label="Категория"
                  value={category}
                  onChange={(e) => setCategory(e.target.value as ProjectRiskCategory)}
                  fullWidth
                  size="small"
                >
                  {Object.entries(RISK_CATEGORY_LABELS).map(([k, label]) => (
                    <MenuItem key={k} value={k}>
                      {label}
                    </MenuItem>
                  ))}
                </TextField>
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  select
                  label="Критичность"
                  value={criticality}
                  onChange={(e) => setCriticality(e.target.value as ProjectRiskCriticality)}
                  fullWidth
                  size="small"
                >
                  {Object.entries(RISK_CRITICALITY_META).map(([k, meta]) => (
                    <MenuItem key={k} value={k}>
                      {meta.label}
                    </MenuItem>
                  ))}
                </TextField>
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  select
                  label="Вероятность"
                  value={probability}
                  onChange={(e) => setProbability(e.target.value as ProjectRiskLevel)}
                  fullWidth
                  size="small"
                >
                  {Object.entries(RISK_LEVEL_LABELS).map(([k, label]) => (
                    <MenuItem key={k} value={k}>
                      {label}
                    </MenuItem>
                  ))}
                </TextField>
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  select
                  label="Влияние"
                  value={impact}
                  onChange={(e) => setImpact(e.target.value as ProjectRiskLevel)}
                  fullWidth
                  size="small"
                >
                  {Object.entries(RISK_LEVEL_LABELS).map(([k, label]) => (
                    <MenuItem key={k} value={k}>
                      {label}
                    </MenuItem>
                  ))}
                </TextField>
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="ID ответственного"
                  value={responsibleId}
                  onChange={(e) => setResponsibleId(e.target.value)}
                  fullWidth
                  size="small"
                />
              </Grid>
              <Grid size={{ xs: 12, sm: 6 }}>
                <TextField
                  label="Срок реагирования"
                  type="date"
                  value={dueDate}
                  onChange={(e) => setDueDate(e.target.value)}
                  InputLabelProps={{ shrink: true }}
                  fullWidth
                  size="small"
                />
              </Grid>
            </Grid>
            <TextField
              label="Описание"
              value={description}
              onChange={(e) => setDescription(e.target.value)}
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
            <TextField
              label="План реагирования"
              value={responsePlan}
              onChange={(e) => setResponsePlan(e.target.value)}
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setDialogOpen(false)} disabled={saving}>
            Отмена
          </Button>
          <Button variant="contained" onClick={() => void handleSave()} disabled={saving}>
            {saving ? 'Сохранение…' : 'Сохранить'}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Mitigate / Reopen Dialog */}
      <Dialog
        open={Boolean(noteCmd)}
        onClose={runningCmd ? undefined : () => setNoteCmd(null)}
        fullWidth
        maxWidth="xs"
      >
        <DialogTitle>
          {noteCmd?.kind === 'mitigate' ? 'Перевести риск в снижение' : 'Переоткрыть риск'}
        </DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Typography variant="body2">{noteCmd?.risk.title}</Typography>
            <TextField
              label="Комментарий"
              value={cmdNote}
              onChange={(e) => setCmdNote(e.target.value)}
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setNoteCmd(null)} disabled={runningCmd}>
            Отмена
          </Button>
          <Button
            variant="contained"
            onClick={() => void handleRunNoteCmd()}
            disabled={runningCmd}
          >
            {runningCmd ? 'Выполнение…' : 'Подтвердить'}
          </Button>
        </DialogActions>
      </Dialog>

      {/* Close / Accept Risk Dialog */}
      <Dialog
        open={Boolean(closingRisk)}
        onClose={runningCmd ? undefined : () => setClosingRisk(null)}
        fullWidth
        maxWidth="xs"
      >
        <DialogTitle>Закрыть или принять риск</DialogTitle>
        <DialogContent>
          <Stack spacing={2} sx={{ mt: 1 }}>
            <Typography variant="body2">{closingRisk?.title}</Typography>
            <TextField
              select
              label="Итоговый статус"
              value={closeStatus}
              onChange={(e) => setCloseStatus(e.target.value as 'CLOSED' | 'ACCEPTED')}
              fullWidth
              size="small"
            >
              <MenuItem value="CLOSED">Закрыт</MenuItem>
              <MenuItem value="ACCEPTED">Принят</MenuItem>
            </TextField>
            <TextField
              label="Итог / обоснование"
              value={closeOutcome}
              onChange={(e) => setCloseOutcome(e.target.value)}
              required
              multiline
              minRows={2}
              fullWidth
              size="small"
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={() => setClosingRisk(null)} disabled={runningCmd}>
            Отмена
          </Button>
          <Button
            variant="contained"
            color="success"
            onClick={() => void handleCloseRisk()}
            disabled={runningCmd}
          >
            {runningCmd ? 'Сохранение…' : 'Подтвердить'}
          </Button>
        </DialogActions>
      </Dialog>
    </Stack>
  );
}
