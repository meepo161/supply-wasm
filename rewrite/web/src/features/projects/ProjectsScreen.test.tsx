import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ThemeProvider } from '@mui/material/styles';
import { createErpTheme } from '../../theme/createErpTheme';
import { ApiError } from '../../api/client';
import { ProjectsScreen } from './ProjectsScreen';
import { projectsApi } from './projectsApi';
import type {
  ContractScheduleDto,
  ProjectDto,
  ProjectPlanSummaryDto,
  ProjectRiskDto,
  ProjectStageDto,
  ProjectSummaryDto,
} from './projectsTypes';
import {
  buildLeadSummary,
  formatDateRu,
  sortContractSchedules,
  validateContractPercentages,
} from './projectsTypes';

vi.mock('./projectsApi', () => ({
  projectsApi: {
    listProjects: vi.fn(),
    createProject: vi.fn(),
    getProject: vi.fn(),
    openProject: vi.fn(),
    closeProject: vi.fn(),
    getProjectSummary: vi.fn(),
    getProjectHistory: vi.fn(),
    getProjectTasks: vi.fn(),
    getProjectDemands: vi.fn(),
    getProjectSupplyOverview: vi.fn(),
    handoffSpecification: vi.fn(),
    getProjectDocuments: vi.fn(),
    addMember: vi.fn(),
    removeMember: vi.fn(),
    listStages: vi.fn(),
    createStage: vi.fn(),
    updateStage: vi.fn(),
    startStage: vi.fn(),
    completeStage: vi.fn(),
    cancelStage: vi.fn(),
    deleteStage: vi.fn(),
    listMilestones: vi.fn(),
    createMilestone: vi.fn(),
    updateMilestone: vi.fn(),
    reachMilestone: vi.fn(),
    missMilestone: vi.fn(),
    deleteMilestone: vi.fn(),
    listRisks: vi.fn(),
    createRisk: vi.fn(),
    updateRisk: vi.fn(),
    mitigateRisk: vi.fn(),
    reopenRisk: vi.fn(),
    closeRisk: vi.fn(),
    deleteRisk: vi.fn(),
    getPlanSummary: vi.fn(),
    listSchedules: vi.fn(),
    getSchedule: vi.fn(),
    saveSchedule: vi.fn(),
    applyPointCommand: vi.fn(),
  },
}));

const sampleProject: ProjectDto = {
  id: '101',
  number: 'PRJ-2026-01',
  name: 'Стенд испытаний А',
  fullName: 'Опытный стенд испытаний серии А',
  description: 'Разработка и сборка стенда',
  projectType: 'ORDER_DEVELOPMENT',
  customer: 'АО Завод',
  ownerId: '7',
  departmentId: '2',
  plannedStartAt: '2026-12-01',
  plannedEndAt: '2027-03-01',
  priority: 'HIGH',
  status: 'IN_PROGRESS',
  openingReason: 'Договор №42',
  createdBy: '7',
  version: '3',
  members: [{ userId: '7', fullName: 'Иванов И.И.' }],
};

const sampleSummary: ProjectSummaryDto = {
  projectId: '101',
  taskCount: 4,
  openTaskCount: 2,
  completedTaskCount: 2,
  demandCount: 1,
  documentCount: 1,
  memberCount: 1,
  isMember: true,
  canManageMembers: true,
};

const samplePlanSummary: ProjectPlanSummaryDto = {
  projectId: '101',
  stageCount: 3,
  completedStageCount: 1,
  currentStageId: 's2',
  currentStageName: 'Сборка',
  milestoneCount: 2,
  reachedMilestoneCount: 1,
  nextMilestoneId: 'm2',
  nextMilestoneName: 'Приёмка',
  nextMilestonePlannedAt: '2027-02-15',
  openRiskCount: 1,
  criticalRiskCount: 1,
};

const sampleStages: ProjectStageDto[] = [
  {
    id: 's1',
    projectId: '101',
    name: 'Проектирование',
    sequence: 1,
    status: 'COMPLETED',
    plannedStartAt: '2026-12-01',
    plannedEndAt: '2026-12-15',
    actualStartAt: '2026-12-01',
    actualEndAt: '2026-12-14',
    createdAt: '2026-12-01T09:00:00Z',
    createdBy: '7',
    version: '2',
    milestones: [],
  },
  {
    id: 's2',
    projectId: '101',
    name: 'Сборка',
    sequence: 2,
    status: 'IN_PROGRESS',
    plannedStartAt: '2026-12-16',
    plannedEndAt: '2027-01-31',
    createdAt: '2026-12-01T09:00:00Z',
    createdBy: '7',
    version: '1',
    milestones: [
      {
        id: 'm2',
        projectId: '101',
        stageId: 's2',
        name: 'Приёмка',
        plannedAt: '2027-01-30',
        status: 'PLANNED',
        createdAt: '2026-12-01T09:00:00Z',
        createdBy: '7',
        version: '0',
      },
    ],
  },
  {
    id: 's3',
    projectId: '101',
    name: 'Отменённый резервный этап',
    sequence: 3,
    status: 'CANCELLED',
    cancelReason: 'Не требуется',
    createdAt: '2026-12-01T09:00:00Z',
    createdBy: '7',
    version: '1',
    milestones: [],
  },
];

const sampleRisks: ProjectRiskDto[] = [
  {
    id: 'r1',
    projectId: '101',
    title: 'Задержка поставки датчиков',
    category: 'SUPPLY',
    probability: 'HIGH',
    impact: 'HIGH',
    criticality: 'CRITICAL',
    status: 'OPEN',
    responsePlan: 'Резервный поставщик',
    dueDate: '2027-01-10',
    createdAt: '2026-12-05T10:00:00Z',
    createdBy: '7',
    version: '0',
  },
];

function makeSchedule(
  overrides: Partial<ContractScheduleDto> & { projectId: string; projectName: string },
): ContractScheduleDto {
  return {
    customer: 'Заказчик',
    lead: 'Петров П.П.',
    settings: {
      number: `Д-${overrides.projectId}`,
      leadId: '10',
      start: '2026-12-01',
      due: '2027-02-01',
      percentages: [0, 20, 45, 80, 100],
      warningDays: 5,
      automatic: false,
      comment: '',
      reason: '',
    },
    version: '1',
    canManage: true,
    canReport: true,
    status: 'ON_TRACK',
    next: 1,
    points: [
      { id: `${overrides.projectId}-0`, position: 0, name: 'Старт', planned: '2026-12-01', actual: '2026-12-01', automatic: false, files: 0 },
      { id: `${overrides.projectId}-1`, position: 1, name: 'Защита', planned: '2026-12-12', actual: null, automatic: false, files: 0 },
      { id: `${overrides.projectId}-2`, position: 2, name: 'Закупка', planned: '2026-12-28', actual: null, automatic: false, files: 0 },
      { id: `${overrides.projectId}-3`, position: 3, name: 'Сборка', planned: '2027-01-18', actual: null, automatic: false, files: 0 },
      { id: `${overrides.projectId}-4`, position: 4, name: 'Отгрузка', planned: '2027-02-01', actual: null, automatic: false, files: 0 },
    ],
    facts: { demands: 2, covered: 1, orders: 1, completed: 0, plannedUnits: 5, shipped: 0 },
    history: [],
    weekStart: '2026-12-21',
    weekEnd: '2026-12-27',
    reportsThisWeek: 1,
    pendingThisWeek: 2,
    ...overrides,
  };
}

function renderScreen(entityId?: string) {
  const theme = createErpTheme('light', 100);
  return render(
    <ThemeProvider theme={theme}>
      <ProjectsScreen entityId={entityId} />
    </ThemeProvider>,
  );
}

describe('projectsTypes helpers (U016)', () => {
  it('formats YYYY-MM-DD without timezone shift', () => {
    expect(formatDateRu('2026-12-25')).toBe('25.12.2026');
    expect(formatDateRu(null)).toBe('—');
  });

  it('sorts schedules by OVERDUE -> SOON -> ON_TRACK -> CLOSED', () => {
    const sorted = sortContractSchedules([
      makeSchedule({ projectId: '1', projectName: 'Closed', status: 'CLOSED' }),
      makeSchedule({ projectId: '2', projectName: 'OnTrack', status: 'ON_TRACK' }),
      makeSchedule({ projectId: '3', projectName: 'Overdue', status: 'OVERDUE' }),
      makeSchedule({ projectId: '4', projectName: 'Soon', status: 'SOON' }),
    ]);
    expect(sorted.map((s) => s.status)).toEqual(['OVERDUE', 'SOON', 'ON_TRACK', 'CLOSED']);
  });

  it('groups unassigned lead into "Не назначен"', () => {
    const summary = buildLeadSummary([
      makeSchedule({ projectId: '1', projectName: 'A', lead: '', status: 'OVERDUE' }),
      makeSchedule({ projectId: '2', projectName: 'B', lead: 'Сидоров', status: 'ON_TRACK' }),
    ]);
    const unassigned = summary.find((r) => r.lead === 'Не назначен');
    expect(unassigned).toEqual({
      lead: 'Не назначен',
      total: 1,
      overdue: 1,
      soon: 0,
      onTrack: 0,
      closed: 0,
    });
  });

  it('validates 5 non-decreasing percentages from 0 to 100', () => {
    expect(validateContractPercentages([0, 20, 45, 80, 100])).toBeNull();
    expect(validateContractPercentages([0, 50, 40, 80, 100])).toBeTruthy();
    expect(validateContractPercentages([5, 20, 45, 80, 100])).toBeTruthy();
    expect(validateContractPercentages([0, 20, 100])).toBeTruthy();
  });
});

describe('ProjectsScreen (U015–U016)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(projectsApi.listProjects).mockResolvedValue({
      items: [sampleProject],
      nextCursor: 'cursor-2',
    });
    vi.mocked(projectsApi.getProject).mockResolvedValue(sampleProject);
    vi.mocked(projectsApi.getProjectSummary).mockResolvedValue(sampleSummary);
    vi.mocked(projectsApi.getPlanSummary).mockResolvedValue(samplePlanSummary);
    vi.mocked(projectsApi.listStages).mockResolvedValue(sampleStages);
    vi.mocked(projectsApi.listMilestones).mockResolvedValue([]);
    vi.mocked(projectsApi.listRisks).mockResolvedValue(sampleRisks);
    vi.mocked(projectsApi.getProjectTasks).mockResolvedValue([]);
    vi.mocked(projectsApi.getProjectDemands).mockResolvedValue([]);
    vi.mocked(projectsApi.getProjectSupplyOverview).mockResolvedValue({
      projectId: '101',
      integrationAvailable: false,
      totalDemands: 0,
      coveredLines: 0,
      totalLines: 0,
      openPurchaseOrders: 0,
      note: 'Интеграция со снабжением в разработке',
    });
    vi.mocked(projectsApi.getProjectDocuments).mockResolvedValue([]);
    vi.mocked(projectsApi.getProjectHistory).mockResolvedValue([]);
    vi.mocked(projectsApi.listSchedules).mockResolvedValue([
      makeSchedule({ projectId: '201', projectName: 'Проект B', status: 'ON_TRACK', lead: 'Иванов' }),
      makeSchedule({ projectId: '202', projectName: 'Проект A', status: 'OVERDUE', lead: '' }),
    ]);
  });

  afterEach(() => {
    vi.useRealTimers();
  });

  it('renders project registry and loads next cursor page', async () => {
    const user = userEvent.setup();
    renderScreen();

    expect(await screen.findByText('PRJ-2026-01')).toBeInTheDocument();
    expect(screen.getByText('Стенд испытаний А')).toBeInTheDocument();

    vi.mocked(projectsApi.listProjects).mockResolvedValueOnce({
      items: [
        {
          ...sampleProject,
          id: '102',
          number: 'PRJ-2026-02',
          name: 'Стенд испытаний Б',
        },
      ],
      nextCursor: null,
    });

    await user.click(screen.getByRole('button', { name: 'Загрузить ещё' }));
    expect(await screen.findByText('PRJ-2026-02')).toBeInTheDocument();
  });

  it('shows error banner with traceId when loading registry fails', async () => {
    vi.mocked(projectsApi.listProjects).mockRejectedValueOnce(
      new ApiError({
        status: 500,
        code: 'INTERNAL_ERROR',
        message: 'Сбой сервера проектов',
        traceId: 'trace-xyz-123',
      }),
    );

    renderScreen();

    expect(await screen.findByText('Сбой сервера проектов')).toBeInTheDocument();
    expect(screen.getByText(/trace-xyz-123/)).toBeInTheDocument();
  });

  it('opens project detail via entityId and hides active commands on COMPLETED/CANCELLED stages (U015)', async () => {
    const user = userEvent.setup();
    renderScreen('101');

    expect(await screen.findByText('PRJ-2026-01 — Стенд испытаний А')).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: /Этапы/ }));

    expect(await screen.findByText('1. Проектирование')).toBeInTheDocument();
    expect(screen.getByText('2. Сборка')).toBeInTheDocument();
    expect(screen.getByText('3. Отменённый резервный этап')).toBeInTheDocument();

    // Active execution commands exist ONLY for stage 2 (IN_PROGRESS), not for stage 1 or 3
    expect(screen.getAllByRole('button', { name: 'Завершить' })).toHaveLength(1);
    expect(screen.getAllByRole('button', { name: 'Отменить' })).toHaveLength(1);
    expect(screen.queryByRole('button', { name: 'Запустить' })).not.toBeInTheDocument();
  });

  it('supports closing a risk with outcome and reopening flow (U015)', async () => {
    const user = userEvent.setup();
    vi.mocked(projectsApi.closeRisk).mockResolvedValue({
      ...sampleRisks[0],
      status: 'CLOSED',
      outcome: 'Поставщик заменён',
      version: '1',
    });

    renderScreen('101');
    await screen.findByText('PRJ-2026-01 — Стенд испытаний А');
    await user.click(screen.getByRole('tab', { name: /Риски/ }));

    expect(await screen.findByText('Задержка поставки датчиков')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Закрыть' }));

    const dialog = await screen.findByRole('dialog');
    await user.type(within(dialog).getByLabelText(/Итог \/ обоснование/), 'Поставщик заменён');
    await user.click(within(dialog).getByRole('button', { name: 'Подтвердить' }));

    await waitFor(() => {
      expect(projectsApi.closeRisk).toHaveBeenCalledWith('r1', {
        version: '0',
        outcome: 'Поставщик заменён',
        status: 'CLOSED',
      });
    });
  });

  it('renders contract board sorted by status priority, executes REPORT command, and handles 60s refresh error without clearing rows (U016)', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });

    renderScreen();

    await user.click(screen.getByRole('tab', { name: 'Договорный график' }));

    const boardTable = await screen.findByRole('table', { name: 'Договорный график проектов' });
    const rows = within(boardTable).getAllByRole('row');
    // Row 0 is header, Row 1 should be OVERDUE (Проект A), Row 2 should be ON_TRACK (Проект B)
    expect(within(rows[1]).getByText('Проект A')).toBeInTheDocument();
    expect(within(rows[2]).getByText('Проект B')).toBeInTheDocument();

    // Unassigned lead appears in summary
    const summaryTable = screen.getByRole('table', { name: 'Сводка по руководителям' });
    expect(within(summaryTable).getByText('Не назначен')).toBeInTheDocument();

    // Trigger REPORT on point "Защита" of Проект A
    const updatedSchedule = makeSchedule({
      projectId: '202',
      projectName: 'Проект A',
      status: 'ON_TRACK',
      lead: '',
      version: '2',
      points: [
        { id: '202-0', position: 0, name: 'Старт', planned: '2026-12-01', actual: '2026-12-01', automatic: false, files: 0 },
        { id: '202-1', position: 1, name: 'Защита', planned: '2026-12-12', actual: '2026-12-25', automatic: false, files: 0 },
        { id: '202-2', position: 2, name: 'Закупка', planned: '2026-12-28', actual: null, automatic: false, files: 0 },
        { id: '202-3', position: 3, name: 'Сборка', planned: '2027-01-18', actual: null, automatic: false, files: 0 },
        { id: '202-4', position: 4, name: 'Отгрузка', planned: '2027-02-01', actual: null, automatic: false, files: 0 },
      ],
    });
    vi.mocked(projectsApi.applyPointCommand).mockResolvedValueOnce(updatedSchedule);

    await user.click(screen.getByRole('button', { name: 'Проект A: Защита' }));
    const dialog = await screen.findByRole('dialog');
    await user.click(within(dialog).getByRole('button', { name: 'Выполнить' }));

    await waitFor(() => {
      expect(projectsApi.applyPointCommand).toHaveBeenCalledWith(
        '202',
        1,
        expect.objectContaining({ version: '1', action: 'REPORT' }),
      );
    });

    // Simulate 60s auto-refresh failure: existing rows must remain visible
    vi.mocked(projectsApi.listSchedules).mockRejectedValueOnce(new Error('Сеть недоступна'));
    await act(async () => {
      vi.advanceTimersByTime(60_000);
    });

    expect(await screen.findByText(/Сеть недоступна/)).toBeInTheDocument();
    expect(screen.getByText('Проект A')).toBeInTheDocument();
    expect(screen.getByText('Проект B')).toBeInTheDocument();
    fireEvent.click(screen.getByRole('tab', { name: 'Реестр проектов' }));
  });
});
