import { useEffect, useState } from 'react';
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControl,
  FormControlLabel,
  FormLabel,
  Radio,
  RadioGroup,
  Stack,
  TextField,
  Typography,
} from '@mui/material';
import { ApiError } from '../../api/client';
import { tasksApi } from './tasksApi';
import { isValidPositiveTaskId, TASK_STATUS_META } from './taskLogic';
import type { ReviewDecision, TaskActionKey, TaskDto } from './types';

export type DialogTaskAction = Extract<
  TaskActionKey,
  'assign' | 'submitResult' | 'review' | 'block' | 'reopen' | 'cancel'
>;

interface TaskActionDialogProps {
  task: TaskDto;
  action: DialogTaskAction | null;
  onClose: () => void;
  onUpdated: (task: TaskDto, message: string) => void;
  onConflict: () => void;
}

const ACTION_TITLES: Record<DialogTaskAction, string> = {
  assign: 'Назначить исполнителя',
  submitResult: 'Указать результат выполнения',
  review: 'Решение по приёмке',
  block: 'Заблокировать задачу',
  reopen: 'Переоткрыть задачу',
  cancel: 'Отменить задачу',
};

const ACTION_SUBMIT_LABELS: Record<DialogTaskAction, string> = {
  assign: 'Назначить',
  submitResult: 'Сохранить результат',
  review: 'Сохранить решение',
  block: 'Заблокировать',
  reopen: 'Переоткрыть',
  cancel: 'Отменить задачу',
};

export function TaskActionDialog({
  task,
  action,
  onClose,
  onUpdated,
  onConflict,
}: TaskActionDialogProps) {
  const [assigneeId, setAssigneeId] = useState('');
  const [resultText, setResultText] = useState('');
  const [decision, setDecision] = useState<ReviewDecision>('ACCEPT');
  const [reason, setReason] = useState('');
  const [unblockResponsibleId, setUnblockResponsibleId] = useState('');
  const [fieldError, setFieldError] = useState<string | null>(null);
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [isConflict, setIsConflict] = useState(false);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    if (action) {
      setAssigneeId(task.assigneeId ?? '');
      setResultText(task.result ?? '');
      setDecision('ACCEPT');
      setReason('');
      setUnblockResponsibleId(task.unblockResponsibleId ?? '');
      setFieldError(null);
      setSubmitError(null);
      setIsConflict(false);
      setSubmitting(false);
    }
  }, [action, task]);

  if (!action) return null;

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setFieldError(null);
    setSubmitError(null);
    setIsConflict(false);

    setSubmitting(true);
    try {
      let updated: TaskDto;
      let successMessage: string;

      switch (action) {
        case 'assign': {
          if (!isValidPositiveTaskId(assigneeId)) {
            setFieldError('Укажите корректный положительный ID исполнителя');
            setSubmitting(false);
            return;
          }
          updated = await tasksApi.assignTask(task.id, {
            assigneeId: assigneeId.trim(),
            version: task.version,
          });
          successMessage = `Задача ${updated.number}: назначен исполнитель #${assigneeId.trim()}`;
          break;
        }
        case 'submitResult': {
          const trimmed = resultText.trim();
          if (!trimmed) {
            setFieldError('Результат выполнения задачи обязателен');
            setSubmitting(false);
            return;
          }
          updated = await tasksApi.submitResult(task.id, {
            result: trimmed,
            version: task.version,
          });
          successMessage = `Задача ${updated.number}: результат сохранён`;
          break;
        }
        case 'review': {
          const trimmedReason = reason.trim();
          if (decision === 'RETURN' && !trimmedReason) {
            setFieldError('При возврате на доработку необходимо указать причину');
            setSubmitting(false);
            return;
          }
          updated = await tasksApi.reviewTask(task.id, {
            decision,
            reason: trimmedReason || undefined,
            version: task.version,
          });
          successMessage =
            decision === 'ACCEPT'
              ? `Задача ${updated.number} принята и закрыта`
              : `Задача ${updated.number} возвращена на доработку`;
          break;
        }
        case 'block': {
          const trimmedReason = reason.trim();
          if (!trimmedReason) {
            setFieldError('Необходимо указать причину блокировки');
            setSubmitting(false);
            return;
          }
          if (unblockResponsibleId.trim() && !isValidPositiveTaskId(unblockResponsibleId)) {
            setFieldError('ID ответственного за снятие блока должен быть положительным числом');
            setSubmitting(false);
            return;
          }
          updated = await tasksApi.blockTask(task.id, {
            reason: trimmedReason,
            unblockResponsibleId: unblockResponsibleId.trim() || undefined,
            version: task.version,
          });
          successMessage = `Задача ${updated.number} заблокирована`;
          break;
        }
        case 'reopen': {
          const trimmedReason = reason.trim();
          if (!trimmedReason) {
            setFieldError('Необходимо указать причину переоткрытия');
            setSubmitting(false);
            return;
          }
          updated = await tasksApi.reopenTask(task.id, {
            reason: trimmedReason,
            version: task.version,
          });
          successMessage = `Задача ${updated.number} переоткрыта (на доработке)`;
          break;
        }
        case 'cancel': {
          const trimmedReason = reason.trim();
          if (!trimmedReason) {
            setFieldError('Необходимо указать причину отмены');
            setSubmitting(false);
            return;
          }
          updated = await tasksApi.cancelTask(task.id, {
            reason: trimmedReason,
            version: task.version,
          });
          successMessage = `Задача ${updated.number} отменена`;
          break;
        }
      }

      onUpdated(updated, successMessage);
      onClose();
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.isConflict) {
          setIsConflict(true);
          setSubmitError(
            `${err.message}. Обновите карточку, чтобы увидеть актуальную версию сервера.`,
          );
        } else {
          const trace = err.traceId ? ` (код обращения: ${err.traceId})` : '';
          setSubmitError(`${err.message}${trace}`);
        }
      } else {
        setSubmitError('Не удалось выполнить команду. Проверьте подключение и повторите попытку.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  const isDestructive = action === 'cancel' || action === 'block';

  return (
    <Dialog
      open={Boolean(action)}
      onClose={submitting ? undefined : onClose}
      maxWidth="sm"
      fullWidth
      aria-labelledby="task-action-dialog-title"
    >
      <form onSubmit={handleSubmit} noValidate>
        <DialogTitle id="task-action-dialog-title">{ACTION_TITLES[action]}</DialogTitle>
        <DialogContent dividers>
          <Stack spacing={2}>
            <Typography variant="body2" color="text.secondary">
              {task.number} — {task.title} · Текущий статус:{' '}
              <strong>{TASK_STATUS_META[task.status].label}</strong> · Версия: {task.version}
            </Typography>

            {submitError && (
              <Alert
                severity={isConflict ? 'warning' : 'error'}
                role="alert"
                action={
                  isConflict ? (
                    <Button color="inherit" size="small" onClick={onConflict}>
                      Обновить
                    </Button>
                  ) : undefined
                }
              >
                {submitError}
              </Alert>
            )}

            {action === 'assign' && (
              <TextField
                label="ID исполнителя"
                value={assigneeId}
                onChange={(e) => setAssigneeId(e.target.value)}
                required
                fullWidth
                autoFocus
                error={Boolean(fieldError)}
                helperText={fieldError}
                disabled={submitting}
              />
            )}

            {action === 'submitResult' && (
              <TextField
                label="Результат выполнения"
                value={resultText}
                onChange={(e) => setResultText(e.target.value)}
                required
                fullWidth
                multiline
                minRows={3}
                autoFocus
                error={Boolean(fieldError)}
                helperText={fieldError}
                disabled={submitting}
              />
            )}

            {action === 'review' && (
              <>
                <FormControl disabled={submitting}>
                  <FormLabel id="review-decision-label">Решение</FormLabel>
                  <RadioGroup
                    row
                    aria-labelledby="review-decision-label"
                    value={decision}
                    onChange={(e) => setDecision(e.target.value as ReviewDecision)}
                  >
                    <FormControlLabel value="ACCEPT" control={<Radio />} label="Принять (закрыть)" />
                    <FormControlLabel
                      value="RETURN"
                      control={<Radio />}
                      label="Вернуть на доработку"
                    />
                  </RadioGroup>
                </FormControl>
                <TextField
                  label={decision === 'RETURN' ? 'Причина возврата' : 'Комментарий (необязательно)'}
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  required={decision === 'RETURN'}
                  fullWidth
                  multiline
                  minRows={2}
                  error={Boolean(fieldError)}
                  helperText={fieldError}
                  disabled={submitting}
                />
              </>
            )}

            {action === 'block' && (
              <>
                <TextField
                  label="Причина блокировки"
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  required
                  fullWidth
                  multiline
                  minRows={2}
                  autoFocus
                  error={Boolean(fieldError)}
                  helperText={fieldError}
                  disabled={submitting}
                />
                <TextField
                  label="ID ответственного за снятие блока (необязательно)"
                  value={unblockResponsibleId}
                  onChange={(e) => setUnblockResponsibleId(e.target.value)}
                  fullWidth
                  size="small"
                  disabled={submitting}
                />
              </>
            )}

            {(action === 'reopen' || action === 'cancel') && (
              <TextField
                label={action === 'reopen' ? 'Причина переоткрытия' : 'Причина отмены'}
                value={reason}
                onChange={(e) => setReason(e.target.value)}
                required
                fullWidth
                multiline
                minRows={2}
                autoFocus
                error={Boolean(fieldError)}
                helperText={fieldError}
                disabled={submitting}
              />
            )}
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={submitting}>
            Отмена
          </Button>
          <Button
            type="submit"
            variant="contained"
            color={isDestructive ? 'error' : 'primary'}
            disabled={submitting}
          >
            {submitting ? 'Выполнение…' : ACTION_SUBMIT_LABELS[action]}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}
