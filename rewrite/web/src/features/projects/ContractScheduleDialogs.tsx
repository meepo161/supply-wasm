import { useEffect, useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Checkbox,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Divider,
  FormControlLabel,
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
import { ApiError } from '../../api/client';
import { projectsApi } from './projectsApi';
import {
  CONTRACT_ACTION_LABELS,
  CONTRACT_DEFAULT_PERCENTAGES,
  CONTRACT_POINT_NAMES,
  type ContractAction,
  type ContractPointDto,
  type ContractScheduleDto,
  formatDateRu,
  formatDateTimeRu,
  validateContractPercentages,
} from './projectsTypes';

function getErrorMessage(err: unknown): string {
  if (err instanceof ApiError) {
    return err.traceId ? `${err.message} (код обращения: ${err.traceId})` : err.message;
  }
  return err instanceof Error ? err.message : 'Не удалось выполнить операцию';
}

interface PointCommandDialogProps {
  open: boolean;
  schedule: ContractScheduleDto | null;
  point: ContractPointDto | null;
  onClose: () => void;
  onSaved: (updated: ContractScheduleDto) => void;
}

export function ContractPointCommandDialog({
  open,
  schedule,
  point,
  onClose,
  onSaved,
}: PointCommandDialogProps) {
  const [action, setAction] = useState<ContractAction>('REPORT');
  const [date, setDate] = useState('');
  const [note, setNote] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open || !point) return;
    const defaultAction: ContractAction = point.actual ? 'REOPEN' : 'REPORT';
    setAction(defaultAction);
    const today = new Date().toISOString().slice(0, 10);
    setDate(defaultAction === 'REPORT' ? today : point.planned);
    setNote('');
    setError(null);
  }, [open, point]);

  const handleSubmit = async () => {
    if (!schedule || !point) return;
    if ((action === 'REPORT' || action === 'MOVE') && !date.trim()) {
      setError('Укажите дату для выбранной команды');
      return;
    }
    if ((action === 'REOPEN' || action === 'MOVE') && !note.trim()) {
      setError('Укажите причину/комментарий для команды');
      return;
    }
    setSaving(true);
    setError(null);
    try {
      const updated = await projectsApi.applyPointCommand(schedule.projectId, point.position, {
        version: schedule.version,
        action,
        note: note.trim(),
        date: action === 'REOPEN' ? null : date.trim(),
      });
      onSaved(updated);
      onClose();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open={open} onClose={saving ? undefined : onClose} fullWidth maxWidth="sm">
      <DialogTitle>
        Точка графика: {point?.name ?? '—'}
        {schedule ? ` (${schedule.projectName})` : ''}
      </DialogTitle>
      <DialogContent>
        <Stack spacing={2.5} sx={{ mt: 1 }}>
          {point && (
            <Typography variant="body2" color="text.secondary">
              План: <strong>{formatDateRu(point.planned)}</strong> · Факт:{' '}
              <strong>{formatDateRu(point.actual)}</strong> · Версия графика:{' '}
              <strong>{schedule?.version}</strong>
            </Typography>
          )}
          {error && <Alert severity="error">{error}</Alert>}
          <TextField
            select
            label="Действие"
            value={
              schedule && point && (
                (action === 'REPORT' && schedule.canReport && !point.actual) ||
                (action === 'REOPEN' && schedule.canManage && Boolean(point.actual)) ||
                (action === 'MOVE' && schedule.canManage)
              )
                ? action
                : ''
            }
            onChange={(e) => {
              const next = e.target.value as ContractAction;
              setAction(next);
              if (next === 'MOVE' && point) setDate(point.planned);
              if (next === 'REPORT') setDate(new Date().toISOString().slice(0, 10));
            }}
            fullWidth
            size="small"
          >
            {schedule?.canReport && !point?.actual && (
              <MenuItem value="REPORT">{CONTRACT_ACTION_LABELS.REPORT}</MenuItem>
            )}
            {schedule?.canManage && point?.actual && (
              <MenuItem value="REOPEN">{CONTRACT_ACTION_LABELS.REOPEN}</MenuItem>
            )}
            {schedule?.canManage && (
              <MenuItem value="MOVE">{CONTRACT_ACTION_LABELS.MOVE}</MenuItem>
            )}
          </TextField>

          {action !== 'REOPEN' && (
            <TextField
              label={action === 'REPORT' ? 'Фактическая дата' : 'Новая плановая дата'}
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
              InputLabelProps={{ shrink: true }}
              fullWidth
              size="small"
              required
            />
          )}

          <TextField
            label={action === 'REPORT' ? 'Комментарий' : 'Причина изменения'}
            value={note}
            onChange={(e) => setNote(e.target.value)}
            multiline
            minRows={2}
            fullWidth
            size="small"
            required={action !== 'REPORT'}
          />
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={saving}>
          Отмена
        </Button>
        <Button variant="contained" onClick={handleSubmit} disabled={saving}>
          {saving ? 'Сохранение…' : 'Выполнить'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}

interface SettingsDialogProps {
  open: boolean;
  projectId: string;
  projectName?: string;
  ownerIdFallback?: string;
  schedule: ContractScheduleDto | null;
  onClose: () => void;
  onSaved: (updated: ContractScheduleDto) => void;
}

export function ContractSettingsDialog({
  open,
  projectId,
  projectName,
  ownerIdFallback = '',
  schedule,
  onClose,
  onSaved,
}: SettingsDialogProps) {
  const [number, setNumber] = useState('');
  const [leadId, setLeadId] = useState('');
  const [start, setStart] = useState('');
  const [due, setDue] = useState('');
  const [warningDays, setWarningDays] = useState('5');
  const [percentages, setPercentages] = useState<string[]>(
    CONTRACT_DEFAULT_PERCENTAGES.map(String),
  );
  const [automatic, setAutomatic] = useState(false);
  const [comment, setComment] = useState('');
  const [reason, setReason] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!open) return;
    if (schedule) {
      setNumber(schedule.settings.number);
      setLeadId(schedule.settings.leadId);
      setStart(schedule.settings.start);
      setDue(schedule.settings.due);
      setWarningDays(String(schedule.settings.warningDays));
      const pcts =
        schedule.settings.percentages.length === 5
          ? schedule.settings.percentages
          : CONTRACT_DEFAULT_PERCENTAGES;
      setPercentages(pcts.map(String));
      setAutomatic(schedule.settings.automatic);
      setComment(schedule.settings.comment ?? '');
      setReason('');
    } else {
      const today = new Date().toISOString().slice(0, 10);
      setNumber('');
      setLeadId(ownerIdFallback);
      setStart(today);
      setDue(today);
      setWarningDays('5');
      setPercentages(CONTRACT_DEFAULT_PERCENTAGES.map(String));
      setAutomatic(false);
      setComment('');
      setReason('');
    }
    setError(null);
  }, [open, schedule, ownerIdFallback]);

  const handleSave = async () => {
    if (!number.trim()) {
      setError('Укажите номер договора');
      return;
    }
    if (!leadId.trim()) {
      setError('Укажите ID ответственного руководителя');
      return;
    }
    if (!start || !due) {
      setError('Укажите даты старта и окончания договора');
      return;
    }
    if (due < start) {
      setError('Дата окончания договора не может быть раньше даты старта');
      return;
    }
    const parsedWarning = Number(warningDays);
    if (!Number.isInteger(parsedWarning) || parsedWarning < 0) {
      setError('Порог предупреждения должен быть целым неотрицательным числом дней');
      return;
    }
    const parsedPct = percentages.map((v) => Number(v));
    const pctError = validateContractPercentages(parsedPct);
    if (pctError) {
      setError(pctError);
      return;
    }

    setSaving(true);
    setError(null);
    try {
      const updated = await projectsApi.saveSchedule(projectId, {
        number: number.trim(),
        leadId: leadId.trim(),
        start,
        due,
        percentages: parsedPct,
        warningDays: parsedWarning,
        automatic,
        comment: comment.trim(),
        version: schedule?.version ?? null,
        reason: reason.trim(),
      });
      onSaved(updated);
      onClose();
    } catch (err) {
      setError(getErrorMessage(err));
    } finally {
      setSaving(false);
    }
  };

  return (
    <Dialog open={open} onClose={saving ? undefined : onClose} fullWidth maxWidth="sm">
      <DialogTitle>
        Настройки договорного графика{projectName ? `: ${projectName}` : ''}
      </DialogTitle>
      <DialogContent>
        <Stack spacing={2.5} sx={{ mt: 1 }}>
          {error && <Alert severity="error">{error}</Alert>}
          <Grid container spacing={2}>
            <Grid size={{ xs: 12, sm: 6 }}>
              <TextField
                label="Номер договора"
                value={number}
                onChange={(e) => setNumber(e.target.value)}
                required
                fullWidth
                size="small"
              />
            </Grid>
            <Grid size={{ xs: 12, sm: 6 }}>
              <TextField
                label="ID руководителя"
                value={leadId}
                onChange={(e) => setLeadId(e.target.value)}
                required
                fullWidth
                size="small"
              />
            </Grid>
            <Grid size={{ xs: 12, sm: 4 }}>
              <TextField
                label="Дата старта"
                type="date"
                value={start}
                onChange={(e) => setStart(e.target.value)}
                InputLabelProps={{ shrink: true }}
                required
                fullWidth
                size="small"
              />
            </Grid>
            <Grid size={{ xs: 12, sm: 4 }}>
              <TextField
                label="Дата окончания"
                type="date"
                value={due}
                onChange={(e) => setDue(e.target.value)}
                InputLabelProps={{ shrink: true }}
                required
                fullWidth
                size="small"
              />
            </Grid>
            <Grid size={{ xs: 12, sm: 4 }}>
              <TextField
                label="Предупреждение (дней)"
                type="number"
                value={warningDays}
                onChange={(e) => setWarningDays(e.target.value)}
                inputProps={{ min: 0 }}
                fullWidth
                size="small"
              />
            </Grid>
          </Grid>

          <Box>
            <Typography variant="caption" color="text.secondary" sx={{ mb: 1, display: 'block' }}>
              Нормативные проценты по точкам графика (0 → 100%)
            </Typography>
            <Grid container spacing={1.5}>
              {CONTRACT_POINT_NAMES.map((name, idx) => (
                <Grid key={name} size={{ xs: 6, sm: 2.4 }}>
                  <TextField
                    label={`${name}, %`}
                    type="number"
                    value={percentages[idx] ?? ''}
                    onChange={(e) => {
                      const next = [...percentages];
                      next[idx] = e.target.value;
                      setPercentages(next);
                    }}
                    inputProps={{ min: 0, max: 100 }}
                    size="small"
                    fullWidth
                  />
                </Grid>
              ))}
            </Grid>
          </Box>

          <FormControlLabel
            control={
              <Checkbox checked={automatic} onChange={(e) => setAutomatic(e.target.checked)} />
            }
            label="Автоматически отмечать точки по фактам выполнения"
          />

          <TextField
            label="Комментарий к графику"
            value={comment}
            onChange={(e) => setComment(e.target.value)}
            multiline
            minRows={2}
            fullWidth
            size="small"
          />

          {schedule && (
            <TextField
              label="Причина изменения настроек"
              value={reason}
              onChange={(e) => setReason(e.target.value)}
              fullWidth
              size="small"
            />
          )}
        </Stack>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose} disabled={saving}>
          Отмена
        </Button>
        <Button variant="contained" onClick={handleSave} disabled={saving}>
          {saving ? 'Сохранение…' : 'Сохранить'}
        </Button>
      </DialogActions>
    </Dialog>
  );
}

interface HistoryDialogProps {
  open: boolean;
  schedule: ContractScheduleDto | null;
  onClose: () => void;
}

export function ContractHistoryDialog({ open, schedule, onClose }: HistoryDialogProps) {
  return (
    <Dialog open={open} onClose={onClose} fullWidth maxWidth="md">
      <DialogTitle>
        История и факты графика{schedule ? `: ${schedule.projectName}` : ''}
      </DialogTitle>
      <DialogContent>
        {schedule && (
          <Stack spacing={3} sx={{ mt: 1 }}>
            <Box sx={{ display: 'flex', flexWrap: 'wrap', gap: 3 }}>
              <Typography variant="body2">
                Потребности: <strong>{schedule.facts.demands}</strong> (закрыто:{' '}
                {schedule.facts.covered})
              </Typography>
              <Typography variant="body2">
                Заказы: <strong>{schedule.facts.orders}</strong> (выполнено:{' '}
                {schedule.facts.completed})
              </Typography>
              <Typography variant="body2">
                План / отгружено шт.:{' '}
                <strong>
                  {schedule.facts.plannedUnits} / {schedule.facts.shipped}
                </strong>
              </Typography>
            </Box>
            <Divider />
            {schedule.history.length === 0 ? (
              <Typography variant="body2" color="text.secondary">
                История изменений графика пока пуста.
              </Typography>
            ) : (
              <TableContainer>
                <Table size="small">
                  <TableHead>
                    <TableRow>
                      <TableCell>Дата</TableCell>
                      <TableCell>Действие</TableCell>
                      <TableCell>Точка</TableCell>
                      <TableCell>Автор</TableCell>
                      <TableCell>Было → стало</TableCell>
                      <TableCell>Комментарий</TableCell>
                    </TableRow>
                  </TableHead>
                  <TableBody>
                    {schedule.history.map((entry, idx) => (
                      <TableRow key={`${entry.at}-${idx}`}>
                        <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                          {formatDateTimeRu(entry.at)}
                        </TableCell>
                        <TableCell>{entry.action}</TableCell>
                        <TableCell>
                          {entry.position != null
                            ? CONTRACT_POINT_NAMES[entry.position] ?? `#${entry.position}`
                            : '—'}
                        </TableCell>
                        <TableCell>{entry.author}</TableCell>
                        <TableCell sx={{ fontVariantNumeric: 'tabular-nums' }}>
                          {entry.previous || entry.date
                            ? `${formatDateRu(entry.previous)} → ${formatDateRu(entry.date)}`
                            : '—'}
                        </TableCell>
                        <TableCell>{entry.note || '—'}</TableCell>
                      </TableRow>
                    ))}
                  </TableBody>
                </Table>
              </TableContainer>
            )}
          </Stack>
        )}
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Закрыть</Button>
      </DialogActions>
    </Dialog>
  );
}
