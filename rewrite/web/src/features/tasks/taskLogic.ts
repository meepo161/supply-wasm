import type {
  TaskActionKey,
  TaskArea,
  TaskDto,
  TaskFilters,
  TaskParticipantRole,
  TaskPriority,
  TaskShareParseResult,
  TaskStatus,
  TaskStatusBucket,
  TaskWorkType,
} from './types';

export const DEFAULT_TASK_FILTERS: TaskFilters = {
  bucket: 'ALL',
  status: '',
  area: '',
  mineOnly: false,
  overdueOnly: false,
  search: '',
};

export const STATUS_BUCKETS: Record<
  TaskStatusBucket,
  { label: string; statuses: TaskStatus[] }
> = {
  ALL: { label: 'Все', statuses: [] },
  ACTIVE: { label: 'Активные', statuses: ['NEW', 'ASSIGNED', 'IN_PROGRESS'] },
  ON_REVIEW: { label: 'На приёмке', statuses: ['ON_REVIEW'] },
  BLOCKED_REWORK: { label: 'Блок и доработка', statuses: ['BLOCKED', 'REWORK'] },
  DONE: { label: 'Завершённые', statuses: ['CLOSED', 'CANCELLED'] },
};

export const TASK_STATUS_META: Record<
  TaskStatus,
  {
    label: string;
    color: 'default' | 'primary' | 'secondary' | 'info' | 'success' | 'warning' | 'error';
  }
> = {
  NEW: { label: 'Новая', color: 'default' },
  ASSIGNED: { label: 'Назначена', color: 'info' },
  IN_PROGRESS: { label: 'В работе', color: 'primary' },
  BLOCKED: { label: 'Заблокирована', color: 'error' },
  ON_REVIEW: { label: 'На приёмке', color: 'warning' },
  REWORK: { label: 'На доработке', color: 'warning' },
  CLOSED: { label: 'Закрыта', color: 'success' },
  CANCELLED: { label: 'Отменена', color: 'default' },
};

export const TASK_AREA_LABELS: Record<TaskArea, string> = {
  PERSONAL: 'Личная',
  PROJECT: 'Проект',
  DEPARTMENT: 'Подразделение',
};

export const TASK_PRIORITY_META: Record<
  TaskPriority,
  {
    label: string;
    color: 'default' | 'info' | 'warning' | 'error';
  }
> = {
  LOW: { label: 'Низкий', color: 'default' },
  NORMAL: { label: 'Обычный', color: 'info' },
  HIGH: { label: 'Высокий', color: 'warning' },
  CRITICAL: { label: 'Критический', color: 'error' },
};

export const TASK_WORK_TYPE_LABELS: Record<TaskWorkType, string> = {
  GENERAL: 'Обычная',
  REVIEWED: 'С приёмкой',
};

export const TASK_PARTICIPANT_ROLE_LABELS: Record<TaskParticipantRole, string> = {
  INITIATOR: 'Постановщик',
  ASSIGNEE: 'Исполнитель',
  COEXECUTOR: 'Соисполнитель',
  OBSERVER: 'Наблюдатель',
  REVIEWER: 'Проверяющий',
};

export function isTerminalStatus(status: TaskStatus): boolean {
  return status === 'CLOSED' || status === 'CANCELLED';
}

export function getTodayIsoDate(now: Date = new Date()): string {
  const year = now.getFullYear();
  const month = String(now.getMonth() + 1).padStart(2, '0');
  const day = String(now.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

export function isTaskOverdue(
  task: Pick<TaskDto, 'status' | 'dueDate'>,
  todayIso: string = getTodayIsoDate(),
): boolean {
  if (isTerminalStatus(task.status)) return false;
  if (!task.dueDate || !/^\d{4}-\d{2}-\d{2}$/.test(task.dueDate)) return false;
  return task.dueDate < todayIso;
}

export function isUserParticipant(task: TaskDto, userId?: string | null): boolean {
  if (!userId) return false;
  const normalized = String(userId);
  return (
    String(task.initiatorId) === normalized ||
    (task.assigneeId != null && String(task.assigneeId) === normalized) ||
    (task.reviewerId != null && String(task.reviewerId) === normalized) ||
    task.coexecutorIds.some((id) => String(id) === normalized) ||
    task.observerIds.some((id) => String(id) === normalized)
  );
}

/**
 * Фильтрация и сортировка задач по U009 (docs/rewrite/08_UI_UX_SPECIFICATION.md).
 * Завершённые и отменённые не поднимаются как просроченные.
 * Пустой срок трактуется как 9999-12-31.
 */
export function filterAndSortTasks(
  tasks: TaskDto[],
  filters: TaskFilters,
  currentUserId?: string | null,
  todayIso: string = getTodayIsoDate(),
): TaskDto[] {
  const normalizedQuery = filters.search.trim().toLowerCase();
  const bucketStatuses = STATUS_BUCKETS[filters.bucket].statuses;

  const filtered = tasks.filter((task) => {
    if (filters.status && task.status !== filters.status) {
      return false;
    }
    if (!filters.status && bucketStatuses.length > 0 && !bucketStatuses.includes(task.status)) {
      return false;
    }
    if (filters.area && task.area !== filters.area) {
      return false;
    }
    if (filters.mineOnly && !isUserParticipant(task, currentUserId)) {
      return false;
    }
    if (filters.overdueOnly && !isTaskOverdue(task, todayIso)) {
      return false;
    }
    if (normalizedQuery) {
      const titleMatch = task.title.toLowerCase().includes(normalizedQuery);
      const numberMatch = task.number.toLowerCase().includes(normalizedQuery);
      if (!titleMatch && !numberMatch) {
        return false;
      }
    }
    return true;
  });

  return [...filtered].sort((a, b) => {
    const aOverdue = isTaskOverdue(a, todayIso) ? 0 : 1;
    const bOverdue = isTaskOverdue(b, todayIso) ? 0 : 1;
    if (aOverdue !== bOverdue) {
      return aOverdue - bOverdue;
    }

    const aDue = a.dueDate && /^\d{4}-\d{2}-\d{2}$/.test(a.dueDate) ? a.dueDate : '9999-12-31';
    const bDue = b.dueDate && /^\d{4}-\d{2}-\d{2}$/.test(b.dueDate) ? b.dueDate : '9999-12-31';
    if (aDue !== bDue) {
      return aDue.localeCompare(bDue);
    }

    const aId = Number(a.id);
    const bId = Number(b.id);
    if (Number.isFinite(aId) && Number.isFinite(bId)) {
      return bId - aId;
    }
    return b.id.localeCompare(a.id);
  });
}

/**
 * Доступные действия по конечным автоматам PlanningStateMachine.kt и правилам TaskService.kt.
 */
export function getAvailableActions(task: TaskDto): TaskActionKey[] {
  const actions: TaskActionKey[] = [];
  switch (task.status) {
    case 'NEW':
      actions.push('assign', 'cancel');
      break;
    case 'ASSIGNED':
      actions.push('accept', 'start', 'block', 'cancel');
      break;
    case 'IN_PROGRESS':
      actions.push('submitResult');
      if (task.type === 'REVIEWED') {
        actions.push('sendToReview');
      } else {
        actions.push('close');
      }
      actions.push('block', 'cancel');
      break;
    case 'REWORK':
      actions.push('start', 'submitResult', 'sendToReview', 'block', 'cancel');
      break;
    case 'ON_REVIEW':
      actions.push('review', 'block', 'cancel');
      break;
    case 'BLOCKED':
      actions.push('unblock', 'cancel');
      break;
    case 'CLOSED':
    case 'CANCELLED':
      actions.push('reopen');
      break;
  }
  return actions;
}

export function isValidPositiveTaskId(value: string | undefined | null): value is string {
  if (!value) return false;
  const trimmed = value.trim();
  if (!/^\d+$/.test(trimmed)) return false;
  return BigInt(trimmed) > 0n;
}

export function buildTaskShareLink(taskId: string): string {
  return `erp://tasks/${taskId.trim()}`;
}

export function buildTaskShareMessage(task: Pick<TaskDto, 'id' | 'number' | 'title'>): string {
  return `${task.title} (${task.number})\n${buildTaskShareLink(task.id)}`;
}

/**
 * Разбор внутренней ссылки передачи задачи (U011).
 * Разделяет внутренние ссылки erp://tasks/{ID} и внешние http(s):// ссылки.
 */
export function parseTaskShareLink(raw: string): TaskShareParseResult {
  const trimmed = raw.trim();
  if (!trimmed) {
    return { kind: 'invalid', error: 'Введите ссылку или идентификатор задачи' };
  }

  if (/^erp:\/\//i.test(trimmed)) {
    const match = /^erp:\/\/tasks\/([^/?#]+)\/?$/i.exec(trimmed);
    if (!match) {
      return {
        kind: 'invalid',
        error: 'Неверный формат внутренней ссылки. Ожидается erp://tasks/ID',
      };
    }
    const id = match[1];
    if (!isValidPositiveTaskId(id)) {
      return {
        kind: 'invalid',
        error: 'Некорректный идентификатор задачи в ссылке (требуется положительное число)',
      };
    }
    return { kind: 'internal', taskId: id };
  }

  if (/^https?:\/\//i.test(trimmed)) {
    try {
      const parsed = new URL(trimmed);
      return { kind: 'external', url: parsed.toString() };
    } catch {
      return { kind: 'invalid', error: 'Некорректная внешняя ссылка' };
    }
  }

  if (isValidPositiveTaskId(trimmed)) {
    return { kind: 'internal', taskId: trimmed };
  }

  return {
    kind: 'invalid',
    error: 'Ожидается положительный номер задачи, ссылка erp://tasks/ID или http(s)-адрес',
  };
}

export function formatDateRu(isoDate?: string | null): string {
  if (!isoDate) return '—';
  const match = /^(\d{4})-(\d{2})-(\d{2})/.exec(isoDate);
  if (!match) return isoDate;
  return `${match[3]}.${match[2]}.${match[1]}`;
}

export function formatDateTimeRu(isoDateTime?: string | null): string {
  if (!isoDateTime) return '—';
  const date = new Date(isoDateTime);
  if (Number.isNaN(date.getTime())) return isoDateTime;
  return date.toLocaleString('ru-RU', {
    day: '2-digit',
    month: '2-digit',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  });
}

export function parseIdListInput(raw: string): { ids: string[]; invalid: string[] } {
  const tokens = raw
    .split(/[,\s;]+/)
    .map((t) => t.trim())
    .filter(Boolean);
  const ids: string[] = [];
  const invalid: string[] = [];
  const seen = new Set<string>();
  for (const token of tokens) {
    if (isValidPositiveTaskId(token)) {
      if (!seen.has(token)) {
        seen.add(token);
        ids.push(token);
      }
    } else {
      invalid.push(token);
    }
  }
  return { ids, invalid };
}
