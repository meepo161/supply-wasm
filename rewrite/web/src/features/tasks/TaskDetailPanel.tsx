import { useState } from 'react';
import {
  Alert,
  Box,
  Button,
  Chip,
  CircularProgress,
  Divider,
  Paper,
  Stack,
  Tab,
  Tabs,
  Typography,
} from '@mui/material';
import ArrowBackIcon from '@mui/icons-material/ArrowBack';
import BlockIcon from '@mui/icons-material/Block';
import CancelIcon from '@mui/icons-material/Cancel';
import CheckCircleOutlineIcon from '@mui/icons-material/CheckCircleOutline';
import ErrorOutlineIcon from '@mui/icons-material/ErrorOutline';
import LockIcon from '@mui/icons-material/Lock';
import PlayArrowIcon from '@mui/icons-material/PlayArrow';
import RefreshIcon from '@mui/icons-material/Refresh';
import ReplayIcon from '@mui/icons-material/Replay';
import SendIcon from '@mui/icons-material/Send';
import ShareIcon from '@mui/icons-material/Share';
import TaskAltIcon from '@mui/icons-material/TaskAlt';
import WarningAmberIcon from '@mui/icons-material/WarningAmber';
import { ApiError } from '../../api/client';
import { TaskActionDialog, type DialogTaskAction } from './TaskActionDialog';
import { tasksApi } from './tasksApi';
import {
  formatDateRu,
  formatDateTimeRu,
  getAvailableActions,
  isTaskOverdue,
  isTerminalStatus,
  TASK_AREA_LABELS,
  TASK_PARTICIPANT_ROLE_LABELS,
  TASK_PRIORITY_META,
  TASK_STATUS_META,
  TASK_WORK_TYPE_LABELS,
} from './taskLogic';
import type { TaskDto } from './types';

interface TaskDetailPanelProps {
  task: TaskDto;
  loading?: boolean;
  error?: string | null;
  isNarrow?: boolean;
  onBack?: () => void;
  onRefresh: () => void;
  onTaskUpdated: (task: TaskDto, message: string) => void;
  onOpenShare: (task: TaskDto) => void;
}

type DetailTab = 'overview' | 'actions' | 'discussion' | 'files' | 'documents';

export function TaskDetailPanel({
  task,
  loading = false,
  error = null,
  isNarrow = false,
  onBack,
  onRefresh,
  onTaskUpdated,
  onOpenShare,
}: TaskDetailPanelProps) {
  const [activeTab, setActiveTab] = useState<DetailTab>('overview');
  const [dialogAction, setDialogAction] = useState<DialogTaskAction | null>(null);
  const [commandBusy, setCommandBusy] = useState(false);
  const [actionError, setActionError] = useState<string | null>(null);
  const [actionConflict, setActionConflict] = useState(false);

  const overdue = isTaskOverdue(task);
  const terminal = isTerminalStatus(task.status);
  const available = getAvailableActions(task);
  const statusMeta = TASK_STATUS_META[task.status];
  const priorityMeta = TASK_PRIORITY_META[task.priority];

  const runDirectCommand = async (
    label: string,
    fn: () => Promise<TaskDto>,
    successMsg: (updated: TaskDto) => string,
  ) => {
    setActionError(null);
    setActionConflict(false);
    setCommandBusy(true);
    try {
      const updated = await fn();
      onTaskUpdated(updated, successMsg(updated));
    } catch (err) {
      if (err instanceof ApiError) {
        if (err.isConflict) {
          setActionConflict(true);
          setActionError(
            `${err.message}. Нажмите «Обновить», чтобы загрузить актуальную версию.`,
          );
        } else {
          const trace = err.traceId ? ` (код обращения: ${err.traceId})` : '';
          setActionError(`${label}: ${err.message}${trace}`);
        }
      } else {
        setActionError(`${label}: ошибка сети. Повторите попытку.`);
      }
    } finally {
      setCommandBusy(false);
    }
  };

  const renderStatusIcon = () => {
    switch (task.status) {
      case 'CLOSED':
        return <CheckCircleOutlineIcon fontSize="small" />;
      case 'BLOCKED':
        return <BlockIcon fontSize="small" />;
      case 'CANCELLED':
        return <CancelIcon fontSize="small" />;
      case 'ON_REVIEW':
      case 'REWORK':
        return <WarningAmberIcon fontSize="small" />;
      case 'IN_PROGRESS':
        return <PlayArrowIcon fontSize="small" />;
      default:
        return <TaskAltIcon fontSize="small" />;
    }
  };

  return (
    <Paper
      variant="outlined"
      sx={{
        display: 'flex',
        flexDirection: 'column',
        height: '100%',
        overflow: 'hidden',
      }}
    >
      {/* Заголовок карточки */}
      <Box sx={{ p: 2, borderBottom: '1px solid', borderColor: 'divider' }}>
        <Stack direction="row" spacing={1} alignItems="center" justifyContent="space-between">
          <Stack direction="row" spacing={1} alignItems="center" flexWrap="wrap" useFlexGap>
            {isNarrow && onBack && (
              <Button
                size="small"
                startIcon={<ArrowBackIcon />}
                onClick={onBack}
                aria-label="Назад к списку задач"
              >
                К списку
              </Button>
            )}
            <Typography
              variant="body2"
              color="text.secondary"
              sx={{ fontVariantNumeric: 'tabular-nums' }}
            >
              {task.number}
            </Typography>
            <Chip
              size="small"
              icon={renderStatusIcon()}
              label={statusMeta.label}
              color={statusMeta.color}
              variant={task.status === 'CANCELLED' ? 'outlined' : 'filled'}
            />
            <Chip size="small" label={priorityMeta.label} color={priorityMeta.color} variant="outlined" />
            <Chip size="small" label={TASK_AREA_LABELS[task.area]} variant="outlined" />
            <Chip size="small" label={TASK_WORK_TYPE_LABELS[task.type]} variant="outlined" />
            {overdue && (
              <Chip
                size="small"
                icon={<ErrorOutlineIcon />}
                label="Просрочена"
                color="error"
              />
            )}
            <Typography
              variant="caption"
              color="text.secondary"
              sx={{ fontVariantNumeric: 'tabular-nums' }}
            >
              v{task.version}
            </Typography>
          </Stack>

          <Stack direction="row" spacing={0.5}>
            <Button
              size="small"
              startIcon={<ShareIcon />}
              onClick={() => onOpenShare(task)}
              aria-label="Передать задачу"
            >
              Передать
            </Button>
            <Button
              size="small"
              startIcon={loading ? <CircularProgress size={14} /> : <RefreshIcon />}
              onClick={onRefresh}
              disabled={loading}
              aria-label="Обновить задачу"
            >
              Обновить
            </Button>
          </Stack>
        </Stack>

        <Typography variant="h6" sx={{ mt: 1, fontWeight: 600 }}>
          {task.title}
        </Typography>

        {error && (
          <Alert severity="error" sx={{ mt: 1.5 }} role="alert">
            {error}
          </Alert>
        )}

        {actionError && (
          <Alert
            severity={actionConflict ? 'warning' : 'error'}
            sx={{ mt: 1.5 }}
            role="alert"
            action={
              actionConflict ? (
                <Button color="inherit" size="small" onClick={onRefresh}>
                  Обновить
                </Button>
              ) : undefined
            }
          >
            {actionError}
          </Alert>
        )}
      </Box>

      {/* Вкладки карточки (U010) */}
      <Tabs
        value={activeTab}
        onChange={(_, value: DetailTab) => setActiveTab(value)}
        variant="scrollable"
        scrollButtons="auto"
        sx={{ borderBottom: '1px solid', borderColor: 'divider', px: 1 }}
        aria-label="Разделы карточки задачи"
      >
        <Tab value="overview" label="Обзор" />
        <Tab value="actions" label={`Действия (${available.length})`} />
        <Tab value="discussion" label="Обсуждение" />
        <Tab value="files" label="Файлы" />
        <Tab value="documents" label="Документы" />
      </Tabs>

      {/* Содержимое вкладки */}
      <Box sx={{ p: 2, overflowY: 'auto', flex: 1 }}>
        {activeTab === 'overview' && (
          <Stack spacing={2.5}>
            {task.status === 'BLOCKED' && (
              <Alert severity="error" icon={<BlockIcon />}>
                <Typography variant="body2" fontWeight={600}>
                  Задача заблокирована
                </Typography>
                <Typography variant="body2">
                  Причина: {task.blockedReason || 'Не указана'}
                </Typography>
                {task.blockedAt && (
                  <Typography variant="caption" display="block">
                    Заблокирована: {formatDateTimeRu(task.blockedAt)}
                    {task.blockedBy ? ` (пользователь #${task.blockedBy})` : ''}
                  </Typography>
                )}
                {task.unblockResponsibleId && (
                  <Typography variant="caption" display="block">
                    Ответственный за снятие блока: #{task.unblockResponsibleId}
                  </Typography>
                )}
              </Alert>
            )}

            {terminal && (
              <Alert severity="info" icon={<LockIcon />}>
                Задача в статусе «{statusMeta.label}». История сохраняется; новые сообщения и
                изменение вложений заблокированы.
                {task.closedAt && ` Дата закрытия: ${formatDateTimeRu(task.closedAt)}.`}
              </Alert>
            )}

            <Box>
              <Typography variant="subtitle2" gutterBottom>
                Сроки и контекст
              </Typography>
              <Stack
                direction={{ xs: 'column', sm: 'row' }}
                spacing={2}
                useFlexGap
                flexWrap="wrap"
              >
                <Typography variant="body2">
                  <strong>Плановое начало:</strong> {formatDateRu(task.plannedStartAt)}
                </Typography>
                <Typography
                  variant="body2"
                  color={overdue ? 'error.main' : 'text.primary'}
                  fontWeight={overdue ? 600 : 400}
                >
                  <strong>Срок выполнения:</strong> {formatDateRu(task.dueDate)}
                </Typography>
                <Typography variant="body2">
                  <strong>Создана:</strong> {formatDateTimeRu(task.createdAt)}
                </Typography>
                {task.projectId && (
                  <Typography variant="body2">
                    <strong>Проект:</strong> #{task.projectId}
                  </Typography>
                )}
                {task.departmentId && (
                  <Typography variant="body2">
                    <strong>Подразделение:</strong> #{task.departmentId}
                  </Typography>
                )}
              </Stack>
            </Box>

            <Divider />

            <Box>
              <Typography variant="subtitle2" gutterBottom>
                Участники
              </Typography>
              <Stack spacing={0.75}>
                <Typography variant="body2">
                  <strong>{TASK_PARTICIPANT_ROLE_LABELS.INITIATOR}:</strong> #{task.initiatorId}
                </Typography>
                <Typography variant="body2">
                  <strong>{TASK_PARTICIPANT_ROLE_LABELS.ASSIGNEE}:</strong>{' '}
                  {task.assigneeId ? `#${task.assigneeId}` : 'Не назначен'}
                </Typography>
                <Typography variant="body2">
                  <strong>{TASK_PARTICIPANT_ROLE_LABELS.REVIEWER}:</strong>{' '}
                  {task.reviewerId ? `#${task.reviewerId}` : 'Не указан'}
                </Typography>
                <Typography variant="body2">
                  <strong>{TASK_PARTICIPANT_ROLE_LABELS.COEXECUTOR}:</strong>{' '}
                  {task.coexecutorIds.length > 0
                    ? task.coexecutorIds.map((id) => `#${id}`).join(', ')
                    : '—'}
                </Typography>
                <Typography variant="body2">
                  <strong>{TASK_PARTICIPANT_ROLE_LABELS.OBSERVER}:</strong>{' '}
                  {task.observerIds.length > 0
                    ? task.observerIds.map((id) => `#${id}`).join(', ')
                    : '—'}
                </Typography>
              </Stack>
            </Box>

            <Divider />

            <Box>
              <Typography variant="subtitle2" gutterBottom>
                Описание
              </Typography>
              <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }}>
                {task.description || 'Описание не указано.'}
              </Typography>
            </Box>

            <Box>
              <Typography variant="subtitle2" gutterBottom>
                Критерии приёмки
              </Typography>
              <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }}>
                {task.acceptanceCriteria || 'Критерии приёмки не заданы.'}
              </Typography>
            </Box>

            <Box>
              <Typography variant="subtitle2" gutterBottom>
                Результат выполнения
              </Typography>
              <Typography variant="body2" sx={{ whiteSpace: 'pre-wrap' }}>
                {task.result || 'Результат ещё не внесён.'}
              </Typography>
            </Box>
          </Stack>
        )}

        {activeTab === 'actions' && (
          <Stack spacing={2}>
            <Typography variant="body2" color="text.secondary">
              Доступные переходы статуса согласно текущему состоянию «{statusMeta.label}» и типу «
              {TASK_WORK_TYPE_LABELS[task.type]}».
            </Typography>

            <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
              {available.includes('assign') && (
                <Button
                  variant="contained"
                  disabled={commandBusy}
                  onClick={() => setDialogAction('assign')}
                >
                  Назначить исполнителя
                </Button>
              )}

              {available.includes('accept') && (
                <Button
                  variant="contained"
                  disabled={commandBusy}
                  onClick={() =>
                    void runDirectCommand(
                      'Принять в работу',
                      () => tasksApi.acceptTask(task.id, { version: task.version }),
                      (updated) => `Задача ${updated.number} принята в работу`,
                    )
                  }
                >
                  Принять в работу
                </Button>
              )}

              {available.includes('start') && (
                <Button
                  variant={task.status === 'REWORK' ? 'contained' : 'outlined'}
                  startIcon={<PlayArrowIcon />}
                  disabled={commandBusy}
                  onClick={() =>
                    void runDirectCommand(
                      'Начать работу',
                      () => tasksApi.startTask(task.id, { version: task.version }),
                      (updated) => `Задача ${updated.number}: работа начата`,
                    )
                  }
                >
                  Начать работу
                </Button>
              )}

              {available.includes('submitResult') && (
                <Button
                  variant="outlined"
                  disabled={commandBusy}
                  onClick={() => setDialogAction('submitResult')}
                >
                  Указать результат
                </Button>
              )}

              {available.includes('sendToReview') && (
                <Button
                  variant="contained"
                  startIcon={<SendIcon />}
                  disabled={commandBusy}
                  onClick={() =>
                    void runDirectCommand(
                      'Отправить на проверку',
                      () => tasksApi.sendToReview(task.id, { version: task.version }),
                      (updated) => `Задача ${updated.number} отправлена на приёмку`,
                    )
                  }
                >
                  Отправить на проверку
                </Button>
              )}

              {available.includes('review') && (
                <Button
                  variant="contained"
                  disabled={commandBusy}
                  onClick={() => setDialogAction('review')}
                >
                  Принять / вернуть
                </Button>
              )}

              {available.includes('close') && (
                <Button
                  variant="contained"
                  color="success"
                  startIcon={<CheckCircleOutlineIcon />}
                  disabled={commandBusy}
                  onClick={() =>
                    void runDirectCommand(
                      'Закрыть задачу',
                      () => tasksApi.closeTask(task.id, { version: task.version }),
                      (updated) => `Задача ${updated.number} закрыта`,
                    )
                  }
                >
                  Закрыть задачу
                </Button>
              )}

              {available.includes('unblock') && (
                <Button
                  variant="contained"
                  color="primary"
                  disabled={commandBusy}
                  onClick={() =>
                    void runDirectCommand(
                      'Снять блокировку',
                      () => tasksApi.unblockTask(task.id, { version: task.version }),
                      (updated) => `Задача ${updated.number} разблокирована`,
                    )
                  }
                >
                  Снять блокировку
                </Button>
              )}

              {available.includes('reopen') && (
                <Button
                  variant="contained"
                  startIcon={<ReplayIcon />}
                  disabled={commandBusy}
                  onClick={() => setDialogAction('reopen')}
                >
                  Переоткрыть
                </Button>
              )}

              {available.includes('block') && (
                <Button
                  variant="outlined"
                  color="warning"
                  startIcon={<BlockIcon />}
                  disabled={commandBusy}
                  onClick={() => setDialogAction('block')}
                >
                  Заблокировать
                </Button>
              )}

              {available.includes('cancel') && (
                <Button
                  variant="outlined"
                  color="error"
                  startIcon={<CancelIcon />}
                  disabled={commandBusy}
                  onClick={() => setDialogAction('cancel')}
                >
                  Отменить задачу
                </Button>
              )}
            </Stack>

            {task.type === 'REVIEWED' && task.status === 'IN_PROGRESS' && (
              <Alert severity="info">
                Задача с приёмкой закрывается через проверку: внесите результат, затем нажмите
                «Отправить на проверку».
              </Alert>
            )}
          </Stack>
        )}

        {activeTab === 'discussion' && (
          <Stack spacing={1.5}>
            {terminal && (
              <Alert severity="info" icon={<LockIcon />}>
                Задача закрыта или отменена: история обсуждения доступна только для чтения, новые
                сообщения заблокированы.
              </Alert>
            )}
            <Alert severity="warning">
              Раздел обсуждения задачи ожидает подключения API чатов задач (в текущем контроллере
              planning/internal/TaskController.kt эндпоинты сообщений отсутствуют).
            </Alert>
          </Stack>
        )}

        {activeTab === 'files' && (
          <Stack spacing={1.5}>
            {terminal && (
              <Alert severity="info" icon={<LockIcon />}>
                Задача закрыта или отменена: загрузка и удаление вложений заблокированы.
              </Alert>
            )}
            <Alert severity="warning">
              Раздел вложений задачи ожидает подключения API файлов (в текущем контроллере
              planning/internal/TaskController.kt эндпоинты вложений отсутствуют).
            </Alert>
          </Stack>
        )}

        {activeTab === 'documents' && (
          <Stack spacing={1.5}>
            <Alert severity="warning">
              Не удалось загрузить связанные документы: эндпоинт документов задачи пока не
              подключён в контракте planning API (исправление U010 — состояние ошибки/недоступности
              отличается от пустого списка).
            </Alert>
          </Stack>
        )}
      </Box>

      <TaskActionDialog
        task={task}
        action={dialogAction}
        onClose={() => setDialogAction(null)}
        onUpdated={onTaskUpdated}
        onConflict={() => {
          setDialogAction(null);
          onRefresh();
        }}
      />
    </Paper>
  );
}
