import { useEffect, useRef, useState } from 'react';
import {
  Alert,
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControl,
  Grid,
  InputLabel,
  MenuItem,
  Select,
  Stack,
  TextField,
} from '@mui/material';
import { ApiError } from '../../api/client';
import { tasksApi } from './tasksApi';
import {
  isValidPositiveTaskId,
  parseIdListInput,
  TASK_AREA_LABELS,
  TASK_PRIORITY_META,
  TASK_WORK_TYPE_LABELS,
} from './taskLogic';
import type { CreateTaskRequest, TaskArea, TaskDto, TaskPriority, TaskWorkType } from './types';

interface CreateTaskDialogProps {
  open: boolean;
  onClose: () => void;
  onCreated: (task: TaskDto) => void;
}

interface FormErrors {
  title?: string;
  projectId?: string;
  reviewerId?: string;
  assigneeId?: string;
  departmentId?: string;
  coexecutorIds?: string;
  observerIds?: string;
  dates?: string;
}

export function CreateTaskDialog({ open, onClose, onCreated }: CreateTaskDialogProps) {
  const [title, setTitle] = useState('');
  const [area, setArea] = useState<TaskArea>('PERSONAL');
  const [type, setType] = useState<TaskWorkType>('GENERAL');
  const [priority, setPriority] = useState<TaskPriority>('NORMAL');
  const [projectId, setProjectId] = useState('');
  const [departmentId, setDepartmentId] = useState('');
  const [assigneeId, setAssigneeId] = useState('');
  const [reviewerId, setReviewerId] = useState('');
  const [coexecutorsRaw, setCoexecutorsRaw] = useState('');
  const [observersRaw, setObserversRaw] = useState('');
  const [plannedStartAt, setPlannedStartAt] = useState('');
  const [dueDate, setDueDate] = useState('');
  const [description, setDescription] = useState('');
  const [acceptanceCriteria, setAcceptanceCriteria] = useState('');
  const [errors, setErrors] = useState<FormErrors>({});
  const [submitError, setSubmitError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const titleRef = useRef<HTMLInputElement | null>(null);

  useEffect(() => {
    if (open) {
      setTitle('');
      setArea('PERSONAL');
      setType('GENERAL');
      setPriority('NORMAL');
      setProjectId('');
      setDepartmentId('');
      setAssigneeId('');
      setReviewerId('');
      setCoexecutorsRaw('');
      setObserversRaw('');
      setPlannedStartAt('');
      setDueDate('');
      setDescription('');
      setAcceptanceCriteria('');
      setErrors({});
      setSubmitError(null);
      setSubmitting(false);
    }
  }, [open]);

  const validate = (): FormErrors => {
    const next: FormErrors = {};
    if (!title.trim()) {
      next.title = 'Укажите название задачи';
    }
    if (area === 'PROJECT') {
      if (!projectId.trim()) {
        next.projectId = 'Для проектной задачи обязателен ID проекта';
      } else if (!isValidPositiveTaskId(projectId)) {
        next.projectId = 'ID проекта должен быть положительным числом';
      }
    } else if (projectId.trim() && !isValidPositiveTaskId(projectId)) {
      next.projectId = 'ID проекта должен быть положительным числом';
    }

    if (type === 'REVIEWED') {
      if (!reviewerId.trim()) {
        next.reviewerId = 'Для задачи с приёмкой обязателен ID проверяющего';
      } else if (!isValidPositiveTaskId(reviewerId)) {
        next.reviewerId = 'ID проверяющего должен быть положительным числом';
      }
    } else if (reviewerId.trim() && !isValidPositiveTaskId(reviewerId)) {
      next.reviewerId = 'ID проверяющего должен быть положительным числом';
    }

    if (assigneeId.trim() && !isValidPositiveTaskId(assigneeId)) {
      next.assigneeId = 'ID исполнителя должен быть положительным числом';
    }
    if (departmentId.trim() && !isValidPositiveTaskId(departmentId)) {
      next.departmentId = 'ID подразделения должен быть положительным числом';
    }

    const coexec = parseIdListInput(coexecutorsRaw);
    if (coexec.invalid.length > 0) {
      next.coexecutorIds = `Некорректные ID: ${coexec.invalid.join(', ')}`;
    }
    const obs = parseIdListInput(observersRaw);
    if (obs.invalid.length > 0) {
      next.observerIds = `Некорректные ID: ${obs.invalid.join(', ')}`;
    }

    if (plannedStartAt && dueDate && plannedStartAt > dueDate) {
      next.dates = 'Плановая дата начала не может быть позже срока выполнения';
    }

    return next;
  };

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    const nextErrors = validate();
    setErrors(nextErrors);
    setSubmitError(null);

    if (Object.keys(nextErrors).length > 0) {
      if (nextErrors.title) titleRef.current?.focus();
      return;
    }

    const payload: CreateTaskRequest = {
      title: title.trim(),
      area,
      type,
      priority,
      description: description.trim() || undefined,
      acceptanceCriteria: acceptanceCriteria.trim() || undefined,
      projectId: projectId.trim() || undefined,
      departmentId: departmentId.trim() || undefined,
      assigneeId: assigneeId.trim() || undefined,
      reviewerId: reviewerId.trim() || undefined,
      coexecutorIds: parseIdListInput(coexecutorsRaw).ids,
      observerIds: parseIdListInput(observersRaw).ids,
      plannedStartAt: plannedStartAt || undefined,
      dueDate: dueDate || undefined,
    };

    setSubmitting(true);
    try {
      const created = await tasksApi.createTask(payload);
      onCreated(created);
      onClose();
    } catch (err) {
      if (err instanceof ApiError) {
        const trace = err.traceId ? ` (код обращения: ${err.traceId})` : '';
        setSubmitError(`${err.message}${trace}`);
      } else {
        setSubmitError('Не удалось создать задачу. Проверьте подключение и повторите попытку.');
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <Dialog
      open={open}
      onClose={submitting ? undefined : onClose}
      maxWidth="md"
      fullWidth
      aria-labelledby="create-task-dialog-title"
    >
      <form onSubmit={handleSubmit} noValidate>
        <DialogTitle id="create-task-dialog-title">Новая задача</DialogTitle>
        <DialogContent dividers>
          <Stack spacing={2.5} sx={{ mt: 0.5 }}>
            {submitError && (
              <Alert severity="error" role="alert">
                {submitError}
              </Alert>
            )}

            <TextField
              inputRef={titleRef}
              label="Название задачи"
              value={title}
              onChange={(e) => setTitle(e.target.value)}
              error={Boolean(errors.title)}
              helperText={errors.title}
              required
              fullWidth
              autoFocus
              disabled={submitting}
              inputProps={{ 'aria-label': 'Название задачи' }}
            />

            <Grid container spacing={2}>
              <Grid item xs={12} sm={4}>
                <FormControl fullWidth size="small" disabled={submitting}>
                  <InputLabel id="create-task-area-label">Область</InputLabel>
                  <Select
                    labelId="create-task-area-label"
                    label="Область"
                    value={area}
                    onChange={(e) => setArea(e.target.value as TaskArea)}
                  >
                    {(Object.keys(TASK_AREA_LABELS) as TaskArea[]).map((key) => (
                      <MenuItem key={key} value={key}>
                        {TASK_AREA_LABELS[key]}
                      </MenuItem>
                    ))}
                  </Select>
                </FormControl>
              </Grid>
              <Grid item xs={12} sm={4}>
                <FormControl fullWidth size="small" disabled={submitting}>
                  <InputLabel id="create-task-type-label">Тип задачи</InputLabel>
                  <Select
                    labelId="create-task-type-label"
                    label="Тип задачи"
                    value={type}
                    onChange={(e) => setType(e.target.value as TaskWorkType)}
                  >
                    {(Object.keys(TASK_WORK_TYPE_LABELS) as TaskWorkType[]).map((key) => (
                      <MenuItem key={key} value={key}>
                        {TASK_WORK_TYPE_LABELS[key]}
                      </MenuItem>
                    ))}
                  </Select>
                </FormControl>
              </Grid>
              <Grid item xs={12} sm={4}>
                <FormControl fullWidth size="small" disabled={submitting}>
                  <InputLabel id="create-task-priority-label">Приоритет</InputLabel>
                  <Select
                    labelId="create-task-priority-label"
                    label="Приоритет"
                    value={priority}
                    onChange={(e) => setPriority(e.target.value as TaskPriority)}
                  >
                    {(Object.keys(TASK_PRIORITY_META) as TaskPriority[]).map((key) => (
                      <MenuItem key={key} value={key}>
                        {TASK_PRIORITY_META[key].label}
                      </MenuItem>
                    ))}
                  </Select>
                </FormControl>
              </Grid>
            </Grid>

            <Grid container spacing={2}>
              <Grid item xs={12} sm={6}>
                <TextField
                  label="ID проекта"
                  value={projectId}
                  onChange={(e) => setProjectId(e.target.value)}
                  required={area === 'PROJECT'}
                  error={Boolean(errors.projectId)}
                  helperText={
                    errors.projectId ??
                    (area === 'PROJECT' ? 'Обязательно для проектной задачи' : 'Необязательно')
                  }
                  size="small"
                  fullWidth
                  disabled={submitting}
                />
              </Grid>
              <Grid item xs={12} sm={6}>
                <TextField
                  label="ID подразделения"
                  value={departmentId}
                  onChange={(e) => setDepartmentId(e.target.value)}
                  error={Boolean(errors.departmentId)}
                  helperText={errors.departmentId ?? 'Необязательно'}
                  size="small"
                  fullWidth
                  disabled={submitting}
                />
              </Grid>
            </Grid>

            <Grid container spacing={2}>
              <Grid item xs={12} sm={6}>
                <TextField
                  label="ID исполнителя"
                  value={assigneeId}
                  onChange={(e) => setAssigneeId(e.target.value)}
                  error={Boolean(errors.assigneeId)}
                  helperText={
                    errors.assigneeId ?? 'Если указать — задача создаётся в статусе «Назначена»'
                  }
                  size="small"
                  fullWidth
                  disabled={submitting}
                />
              </Grid>
              <Grid item xs={12} sm={6}>
                <TextField
                  label="ID проверяющего"
                  value={reviewerId}
                  onChange={(e) => setReviewerId(e.target.value)}
                  required={type === 'REVIEWED'}
                  error={Boolean(errors.reviewerId)}
                  helperText={
                    errors.reviewerId ??
                    (type === 'REVIEWED' ? 'Обязательно для задачи с приёмкой' : 'Необязательно')
                  }
                  size="small"
                  fullWidth
                  disabled={submitting}
                />
              </Grid>
            </Grid>

            <Grid container spacing={2}>
              <Grid item xs={12} sm={6}>
                <TextField
                  label="Соисполнители (ID через запятую)"
                  value={coexecutorsRaw}
                  onChange={(e) => setCoexecutorsRaw(e.target.value)}
                  error={Boolean(errors.coexecutorIds)}
                  helperText={errors.coexecutorIds}
                  size="small"
                  fullWidth
                  disabled={submitting}
                />
              </Grid>
              <Grid item xs={12} sm={6}>
                <TextField
                  label="Наблюдатели (ID через запятую)"
                  value={observersRaw}
                  onChange={(e) => setObserversRaw(e.target.value)}
                  error={Boolean(errors.observerIds)}
                  helperText={errors.observerIds}
                  size="small"
                  fullWidth
                  disabled={submitting}
                />
              </Grid>
            </Grid>

            <Grid container spacing={2}>
              <Grid item xs={12} sm={6}>
                <TextField
                  label="Плановая дата начала"
                  type="date"
                  value={plannedStartAt}
                  onChange={(e) => setPlannedStartAt(e.target.value)}
                  InputLabelProps={{ shrink: true }}
                  size="small"
                  fullWidth
                  disabled={submitting}
                />
              </Grid>
              <Grid item xs={12} sm={6}>
                <TextField
                  label="Срок выполнения"
                  type="date"
                  value={dueDate}
                  onChange={(e) => setDueDate(e.target.value)}
                  InputLabelProps={{ shrink: true }}
                  error={Boolean(errors.dates)}
                  helperText={errors.dates}
                  size="small"
                  fullWidth
                  disabled={submitting}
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
              disabled={submitting}
            />

            <TextField
              label="Критерии приёмки"
              value={acceptanceCriteria}
              onChange={(e) => setAcceptanceCriteria(e.target.value)}
              multiline
              minRows={2}
              fullWidth
              disabled={submitting}
            />
          </Stack>
        </DialogContent>
        <DialogActions>
          <Button onClick={onClose} disabled={submitting}>
            Отмена
          </Button>
          <Button type="submit" variant="contained" disabled={submitting}>
            {submitting ? 'Создание…' : 'Создать задачу'}
          </Button>
        </DialogActions>
      </form>
    </Dialog>
  );
}
