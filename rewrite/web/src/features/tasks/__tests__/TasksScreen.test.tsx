import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ApiError } from '../../../api/client';
import { TasksScreen } from '../TasksScreen';
import { tasksApi } from '../tasksApi';
import {
  DEFAULT_TASK_FILTERS,
  filterAndSortTasks,
  getAvailableActions,
  isTaskOverdue,
  isUserParticipant,
  parseTaskShareLink,
} from '../taskLogic';
import type { TaskDto } from '../types';

vi.mock('../../../auth/AuthProvider', () => ({
  useAuth: () => ({
    user: {
      id: '7',
      login: 'planner',
      fullName: 'Планировщик Тестов',
      active: true,
      version: '0',
      permissions: ['tasks:read'],
      roleIds: ['1'],
    },
  }),
}));

vi.mock('../tasksApi', () => ({
  tasksApi: {
    listTasks: vi.fn(),
    getTask: vi.fn(),
    createTask: vi.fn(),
    assignTask: vi.fn(),
    acceptTask: vi.fn(),
    startTask: vi.fn(),
    submitResult: vi.fn(),
    sendToReview: vi.fn(),
    reviewTask: vi.fn(),
    closeTask: vi.fn(),
    blockTask: vi.fn(),
    unblockTask: vi.fn(),
    reopenTask: vi.fn(),
    cancelTask: vi.fn(),
  },
}));

function makeTask(overrides: Partial<TaskDto> = {}): TaskDto {
  return {
    id: '10',
    number: 'TSK-10',
    area: 'PROJECT',
    status: 'IN_PROGRESS',
    type: 'REVIEWED',
    title: 'Согласовать чертёж корпуса',
    description: 'Проверить допуски и материалы.',
    acceptanceCriteria: 'Подпись ведущего конструктора',
    result: null,
    initiatorId: '1',
    assigneeId: '7',
    reviewerId: '3',
    coexecutorIds: [],
    observerIds: [],
    projectId: '42',
    departmentId: '5',
    dueDate: '2026-12-30',
    plannedStartAt: '2026-12-20',
    priority: 'NORMAL',
    createdAt: '2026-12-20T09:00:00Z',
    createdBy: '1',
    version: '2',
    ...overrides,
  };
}

describe('taskLogic (U009–U011)', () => {
  it('учитывает все 5 ролей в фильтре "мои"', () => {
    expect(isUserParticipant(makeTask({ initiatorId: '7', assigneeId: '2' }), '7')).toBe(true);
    expect(isUserParticipant(makeTask({ initiatorId: '1', assigneeId: '7' }), '7')).toBe(true);
    expect(isUserParticipant(makeTask({ initiatorId: '1', assigneeId: '2', reviewerId: '7' }), '7')).toBe(true);
    expect(isUserParticipant(makeTask({ initiatorId: '1', assigneeId: '2', coexecutorIds: ['7'] }), '7')).toBe(true);
    expect(isUserParticipant(makeTask({ initiatorId: '1', assigneeId: '2', observerIds: ['7'] }), '7')).toBe(true);
    expect(isUserParticipant(makeTask({ initiatorId: '1', assigneeId: '2', reviewerId: '3' }), '7')).toBe(false);
  });

  it('не считает закрытые и отменённые задачи просроченными', () => {
    expect(isTaskOverdue(makeTask({ status: 'IN_PROGRESS', dueDate: '2026-12-01' }), '2026-12-25')).toBe(true);
    expect(isTaskOverdue(makeTask({ status: 'CLOSED', dueDate: '2026-12-01' }), '2026-12-25')).toBe(false);
    expect(isTaskOverdue(makeTask({ status: 'CANCELLED', dueDate: '2026-12-01' }), '2026-12-25')).toBe(false);
    expect(isTaskOverdue(makeTask({ status: 'NEW', dueDate: null }), '2026-12-25')).toBe(false);
  });

  it('фильтрует по группам U009, игнорирует поиск из пробелов и сортирует просроченные первыми', () => {
    const tasks: TaskDto[] = [
      makeTask({ id: '1', title: 'Будущая задача', dueDate: '2027-01-10', status: 'NEW' }),
      makeTask({ id: '2', title: 'Без срока', dueDate: null, status: 'ASSIGNED' }),
      makeTask({ id: '3', title: 'Просроченная', dueDate: '2026-12-01', status: 'IN_PROGRESS' }),
      makeTask({ id: '4', title: 'Закрытая старая', dueDate: '2020-01-01', status: 'CLOSED' }),
      makeTask({ id: '5', title: 'На проверке', dueDate: '2026-12-28', status: 'ON_REVIEW' }),
    ];

    const allSorted = filterAndSortTasks(
      tasks,
      { ...DEFAULT_TASK_FILTERS, search: '   ' },
      '7',
      '2026-12-25',
    );
    expect(allSorted.map((t) => t.id)).toEqual(['3', '4', '5', '1', '2']);

    const active = filterAndSortTasks(
      tasks,
      { ...DEFAULT_TASK_FILTERS, bucket: 'ACTIVE' },
      '7',
      '2026-12-25',
    );
    expect(active.map((t) => t.id)).toEqual(['3', '1', '2']);

    const review = filterAndSortTasks(
      tasks,
      { ...DEFAULT_TASK_FILTERS, bucket: 'ON_REVIEW' },
      '7',
      '2026-12-25',
    );
    expect(review.map((t) => t.id)).toEqual(['5']);
  });

  it('возвращает допустимые переходы согласно PlanningStateMachine и типу задачи', () => {
    expect(getAvailableActions(makeTask({ status: 'NEW' }))).toEqual(['assign', 'cancel']);
    expect(getAvailableActions(makeTask({ status: 'IN_PROGRESS', type: 'REVIEWED' }))).toEqual([
      'submitResult',
      'sendToReview',
      'block',
      'cancel',
    ]);
    expect(getAvailableActions(makeTask({ status: 'IN_PROGRESS', type: 'GENERAL' }))).toEqual([
      'submitResult',
      'close',
      'block',
      'cancel',
    ]);
    expect(getAvailableActions(makeTask({ status: 'BLOCKED' }))).toEqual(['unblock', 'cancel']);
    expect(getAvailableActions(makeTask({ status: 'CLOSED' }))).toEqual(['reopen']);
    expect(getAvailableActions(makeTask({ status: 'CANCELLED' }))).toEqual(['reopen']);
  });

  it('разделяет внутренние ссылки erp://tasks/ID, внешние URL и невалидные ID (U011)', () => {
    expect(parseTaskShareLink('erp://tasks/42')).toEqual({ kind: 'internal', taskId: '42' });
    expect(parseTaskShareLink('erp://tasks/0').kind).toBe('invalid');
    expect(parseTaskShareLink('erp://tasks/abc').kind).toBe('invalid');
    expect(parseTaskShareLink('erp://projects/10').kind).toBe('invalid');
    expect(parseTaskShareLink('https://example.com/doc')).toEqual({
      kind: 'external',
      url: 'https://example.com/doc',
    });
    expect(parseTaskShareLink('123')).toEqual({ kind: 'internal', taskId: '123' });
  });
});

describe('TasksScreen (U009–U011)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('показывает пустое состояние и ошибку загрузки с повтором', async () => {
    vi.mocked(tasksApi.listTasks)
      .mockRejectedValueOnce(new Error('network'))
      .mockResolvedValueOnce({ items: [], nextCursor: null });

    render(<TasksScreen />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Не удалось загрузить задачи');

    await userEvent.click(screen.getByRole('button', { name: 'Повторить' }));

    expect(await screen.findByText('Список задач пока пуст.')).toBeInTheDocument();
  });

  it('открывает карточку задачи, сохраняет задачу при смене вкладок и блокирует изменения для CLOSED (U010)', async () => {
    const closedTask = makeTask({
      id: '15',
      number: 'TSK-15',
      status: 'CLOSED',
      title: 'Архивная задача',
      closedAt: '2026-12-20T12:00:00Z',
    });

    vi.mocked(tasksApi.listTasks).mockResolvedValue({ items: [closedTask], nextCursor: null });
    vi.mocked(tasksApi.getTask).mockResolvedValue(closedTask);

    render(<TasksScreen />);

    const row = await screen.findByText('Архивная задача');
    await userEvent.click(row);

    expect(await screen.findByText(/новые сообщения и изменение вложений заблокированы/i)).toBeInTheDocument();

    await userEvent.click(screen.getByRole('tab', { name: 'Обсуждение' }));
    expect(screen.getByText(/история обсуждения доступна только для чтения/i)).toBeInTheDocument();
    expect(screen.getByText('TSK-15')).toBeInTheDocument();

    await userEvent.click(screen.getByRole('tab', { name: 'Файлы' }));
    expect(screen.getByText(/загрузка и удаление вложений заблокированы/i)).toBeInTheDocument();

    await userEvent.click(screen.getByRole('tab', { name: 'Документы' }));
    expect(screen.getByText(/отличается от пустого списка/i)).toBeInTheDocument();
  });

  it('не вызывает API для невалидного entityId и открывает валидный entityId', async () => {
    vi.mocked(tasksApi.listTasks).mockResolvedValue({ items: [], nextCursor: null });

    const { rerender } = render(<TasksScreen entityId="abc" />);

    expect(await screen.findByRole('alert')).toHaveTextContent('Некорректный идентификатор задачи');
    expect(tasksApi.getTask).not.toHaveBeenCalled();

    const target = makeTask({ id: '99', number: 'TSK-99', title: 'Задача по прямой ссылке' });
    vi.mocked(tasksApi.getTask).mockResolvedValue(target);

    rerender(<TasksScreen entityId="99" />);

    await waitFor(() => {
      expect(tasksApi.getTask).toHaveBeenCalledWith('99');
    });
    expect(await screen.findByText('Задача по прямой ссылке')).toBeInTheDocument();
  });

  it('создаёт задачу с валидацией обязательных полей для PROJECT и REVIEWED (F335)', async () => {
    const created = makeTask({ id: '101', number: 'TSK-101', title: 'Новая проверка' });
    vi.mocked(tasksApi.listTasks).mockResolvedValue({ items: [], nextCursor: null });
    vi.mocked(tasksApi.createTask).mockResolvedValue(created);

    render(<TasksScreen />);

    await userEvent.click(await screen.findByRole('button', { name: 'Создать задачу' }));
    const dialog = await screen.findByRole('dialog');

    await userEvent.click(within(dialog).getByRole('button', { name: 'Создать задачу' }));
    expect(await within(dialog).findByText('Укажите название задачи')).toBeInTheDocument();
    expect(tasksApi.createTask).not.toHaveBeenCalled();

    await userEvent.type(within(dialog).getByLabelText('Название задачи'), 'Новая проверка');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Создать задачу' }));

    await waitFor(() => {
      expect(tasksApi.createTask).toHaveBeenCalledWith(
        expect.objectContaining({
          title: 'Новая проверка',
          area: 'PERSONAL',
          type: 'GENERAL',
          priority: 'NORMAL',
        }),
      );
    });
    expect(await screen.findByText('TSK-101')).toBeInTheDocument();
  });

  it('выполняет возврат на доработку с обязательной причиной и обрабатывает 409 конфликт (F342)', async () => {
    const onReview = makeTask({ id: '20', number: 'TSK-20', status: 'ON_REVIEW', title: 'Проверка спецификации' });
    const reworked = { ...onReview, status: 'REWORK' as const, version: '3' };

    vi.mocked(tasksApi.listTasks).mockResolvedValue({ items: [onReview], nextCursor: null });
    vi.mocked(tasksApi.getTask).mockResolvedValue(onReview);
    vi.mocked(tasksApi.reviewTask)
      .mockRejectedValueOnce(new ApiError({ status: 409, code: 'CONFLICT', message: 'Версия устарела' }))
      .mockResolvedValueOnce(reworked);

    render(<TasksScreen />);

    await userEvent.click(await screen.findByText('Проверка спецификации'));
    await userEvent.click(screen.getByRole('tab', { name: /Действия/ }));
    await userEvent.click(screen.getByRole('button', { name: 'Принять / вернуть' }));

    const dialog = await screen.findByRole('dialog');
    await userEvent.click(within(dialog).getByLabelText('Вернуть на доработку'));
    await userEvent.click(within(dialog).getByRole('button', { name: 'Сохранить решение' }));
    expect(
      await within(dialog).findByText('При возврате на доработку необходимо указать причину'),
    ).toBeInTheDocument();

    await userEvent.type(within(dialog).getByLabelText(/Причина возврата/), 'Уточнить допуск');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Сохранить решение' }));
    expect(await within(dialog).findByText(/Версия устарела/)).toBeInTheDocument();

    await userEvent.click(within(dialog).getByRole('button', { name: 'Сохранить решение' }));
    await waitFor(() => {
      expect(tasksApi.reviewTask).toHaveBeenLastCalledWith('20', {
        decision: 'RETURN',
        reason: 'Уточнить допуск',
        version: '2',
      });
    });
  });

  it('диалог передачи валидирует erp://tasks/ID и отделяет внешние ссылки (U011)', async () => {
    const task = makeTask({ id: '33', number: 'TSK-33', title: 'Передать задачу коллеге' });
    vi.mocked(tasksApi.listTasks).mockResolvedValue({ items: [task], nextCursor: null });
    vi.mocked(tasksApi.getTask).mockResolvedValue(task);

    render(<TasksScreen />);

    await userEvent.click(await screen.findByText('Передать задачу коллеге'));
    await userEvent.click(screen.getByRole('button', { name: 'Передать задачу' }));

    const dialog = await screen.findByRole('dialog');
    expect(within(dialog).getByText('erp://tasks/33')).toBeInTheDocument();

    const linkInput = within(dialog).getByLabelText(/Ссылка erp:\/\/tasks\/ID/);
    await userEvent.clear(linkInput);
    await userEvent.type(linkInput, 'erp://tasks/not-a-number');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Проверить и открыть' }));
    expect(await within(dialog).findByRole('alert')).toHaveTextContent('Некорректный идентификатор');

    await userEvent.clear(linkInput);
    await userEvent.type(linkInput, 'https://example.org/spec');
    await userEvent.click(within(dialog).getByRole('button', { name: 'Проверить и открыть' }));
    expect(await within(dialog).findByText(/Внешняя ссылка отделена/i)).toBeInTheDocument();
  });
});
