import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AnalyticsScreen } from './AnalyticsScreen';
import { analyticsApi } from './analyticsApi';

vi.mock('./analyticsApi', () => ({
  analyticsApi: {
    summary: vi.fn(),
    calendar: vi.fn(),
    exportCsv: vi.fn(),
    productionOrderPrintUrl: vi.fn((id: number) => `/api/v1/analytics/print/production-order/${id}`),
    importNomenclature: vi.fn(),
    listImportBatches: vi.fn(),
    executiveQueues: vi.fn(),
    search: vi.fn(),
  },
}));

describe('AnalyticsScreen', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(analyticsApi.summary).mockResolvedValue({
      totalTasks: 12,
      openTasks: 7,
      overdueTasks: 2,
      totalProjects: 4,
      activeProjects: 3,
      totalDemands: 0,
      pendingDemands: 0,
      totalPurchaseOrders: 0,
      activeProductionOrders: 5,
      lowStockCount: 1,
    });
    vi.mocked(analyticsApi.calendar).mockResolvedValue([
      {
        kind: 'TASK_DUE',
        entityId: 10,
        number: 'TSK-10',
        title: 'Сверить остатки',
        date: '2026-12-30',
        status: 'NEW',
      },
    ]);
    vi.mocked(analyticsApi.executiveQueues).mockResolvedValue([
      {
        departmentId: 1,
        departmentName: 'Цех №1',
        openTasks: 4,
        overdueTasks: 1,
        inProgressOrders: 2,
      },
    ]);
    vi.mocked(analyticsApi.listImportBatches).mockResolvedValue([]);
    vi.mocked(analyticsApi.importNomenclature).mockResolvedValue({
      importedCount: 1,
      skippedCount: 0,
      errors: [],
    });
    vi.mocked(analyticsApi.search).mockResolvedValue({
      query: 'Болт',
      limit: 10,
      groups: [
        {
          type: 'NOMENCLATURE',
          hasMore: false,
          items: [
            {
              type: 'NOMENCLATURE',
              id: 55,
              number: 'MAT-55',
              title: 'Болт М8',
              subtitle: 'STANDARD_PRODUCT',
              status: null,
              parentId: null,
            },
          ],
        },
      ],
    });
  });

  it('renders KPI summary counters from API', async () => {
    render(<AnalyticsScreen />);
    expect(await screen.findByText('Всего задач')).toBeInTheDocument();
    expect(screen.getByText('12')).toBeInTheDocument();
    expect(screen.getByText('Позиции с дефицитом')).toBeInTheDocument();
    expect(screen.getByText('5')).toBeInTheDocument();
  });

  it('loads calendar and executive queues tabs', async () => {
    render(<AnalyticsScreen />);
    await screen.findByText('Всего задач');

    fireEvent.click(screen.getByRole('tab', { name: 'Календарь сроков' }));
    expect(await screen.findByText('Сверить остатки')).toBeInTheDocument();
    expect(screen.getByText('Срок задачи')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: 'Очереди подразделений' }));
    expect(await screen.findByText('Цех №1')).toBeInTheDocument();
  });

  it('performs nomenclature CSV import and global search', async () => {
    render(<AnalyticsScreen />);
    await screen.findByText('Всего задач');

    fireEvent.click(screen.getByRole('tab', { name: 'Экспорт / Импорт' }));
    fireEvent.click(await screen.findByRole('button', { name: 'Импортировать' }));
    await waitFor(() => {
      expect(analyticsApi.importNomenclature).toHaveBeenCalled();
    });
    expect(await screen.findByText(/Добавлено: 1/)).toBeInTheDocument();

    fireEvent.click(screen.getByRole('tab', { name: 'Глобальный поиск' }));
    const input = await screen.findByLabelText(/Поиск по проектам/);
    fireEvent.change(input, { target: { value: 'Болт' } });
    fireEvent.click(screen.getByRole('button', { name: 'Найти' }));
    expect(await screen.findByText(/Болт М8/)).toBeInTheDocument();
  });
});
