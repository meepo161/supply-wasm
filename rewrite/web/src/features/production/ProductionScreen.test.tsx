import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ProductionScreen } from './ProductionScreen';
import { productionApi } from './productionApi';

vi.mock('./productionApi', () => ({
  productionApi: {
    listOrders: vi.fn(),
    getOrder: vi.fn(),
    listMaterials: vi.fn(),
    listInstances: vi.fn(),
    listModels: vi.fn(),
    listRevisions: vi.fn(),
    explodeRevision: vi.fn(),
    listNonconformities: vi.fn(),
    getInstanceDetail: vi.fn(),
    acceptInstance: vi.fn(),
    shipInstance: vi.fn(),
    resolveRemark: vi.fn(),
    orderAction: vi.fn(),
    completeOrder: vi.fn(),
    stageAction: vi.fn(),
    initMaterialsFromBom: vi.fn(),
  },
}));

const mocked = vi.mocked(productionApi);

describe('ProductionScreen', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocked.listOrders.mockResolvedValue({
      items: [
        {
          id: '10',
          number: 'PO-TEST0001',
          projectId: '1',
          productModelId: '2',
          bomRevisionId: '3',
          plannedQuantity: 2,
          actualQuantity: null,
          status: 'IN_PROGRESS',
          responsibleId: '1',
          departmentId: null,
          plannedStartAt: null,
          plannedEndAt: null,
          actualStartAt: null,
          actualEndAt: null,
          cancelReason: null,
          notes: null,
          createdBy: '1',
          createdAt: '2026-12-25T10:00:00Z',
          updatedAt: '2026-12-25T10:00:00Z',
          version: '1',
          stages: [
            {
              id: '100',
              orderId: '10',
              stageType: 'ASSEMBLY',
              name: 'Сборка',
              sequence: 1,
              status: 'IN_PROGRESS',
              plannedStartAt: null,
              plannedEndAt: null,
              actualStartAt: null,
              actualEndAt: null,
              notes: null,
            },
          ],
        },
      ],
      nextCursor: null,
    });
    mocked.getOrder.mockResolvedValue({
      id: '10',
      number: 'PO-TEST0001',
      projectId: '1',
      productModelId: '2',
      bomRevisionId: '3',
      plannedQuantity: 2,
      actualQuantity: null,
      status: 'IN_PROGRESS',
      responsibleId: '1',
      departmentId: null,
      plannedStartAt: null,
      plannedEndAt: null,
      actualStartAt: null,
      actualEndAt: null,
      cancelReason: null,
      notes: null,
      createdBy: '1',
      createdAt: '2026-12-25T10:00:00Z',
      updatedAt: '2026-12-25T10:00:00Z',
      version: '1',
      stages: [],
    });
    mocked.listMaterials.mockResolvedValue([]);
    mocked.listInstances.mockResolvedValue([
      {
        id: '50',
        orderId: '10',
        productModelId: '2',
        bomRevisionId: '3',
        serialNumber: 'SN-001',
        status: 'ACCEPTED',
        acceptedBy: '1',
        acceptedAt: '2026-12-25T11:00:00Z',
        shippedBy: null,
        shippedAt: null,
        shippedNote: null,
        createdBy: '1',
        createdAt: '2026-12-25T10:30:00Z',
        updatedAt: '2026-12-25T11:00:00Z',
        version: '1',
      },
    ]);
    mocked.getInstanceDetail.mockResolvedValue({
      instance: {
        id: '50',
        orderId: '10',
        productModelId: '2',
        bomRevisionId: '3',
        serialNumber: 'SN-001',
        status: 'ACCEPTED',
        acceptedBy: '1',
        acceptedAt: '2026-12-25T11:00:00Z',
        shippedBy: null,
        shippedAt: null,
        shippedNote: null,
        createdBy: '1',
        createdAt: '2026-12-25T10:30:00Z',
        updatedAt: '2026-12-25T11:00:00Z',
        version: '1',
      },
      orderNumber: 'PO-TEST0001',
      productModelCode: 'MDL-1',
      productModelName: 'Изделие 1',
      components: [],
      software: [],
      tests: [],
      remarks: [],
    });
    mocked.listModels.mockResolvedValue({
      items: [
        {
          id: '2',
          code: 'MDL-1',
          name: 'Изделие Альфа',
          description: null,
          nomenclatureId: null,
          active: true,
          createdBy: '1',
          createdAt: '2026-12-25T09:00:00Z',
          updatedAt: '2026-12-25T09:00:00Z',
          version: '0',
        },
      ],
      nextCursor: null,
    });
    mocked.listRevisions.mockResolvedValue([
      {
        id: '3',
        productModelId: '2',
        revisionNumber: '1.0',
        name: 'Основная',
        description: null,
        status: 'ACTIVE',
        effectiveFrom: null,
        effectiveTo: null,
        approvedBy: '1',
        approvedAt: null,
        createdBy: '1',
        createdAt: '2026-12-25T09:00:00Z',
        updatedAt: '2026-12-25T09:00:00Z',
        version: '1',
      },
    ]);
    mocked.explodeRevision.mockResolvedValue({
      revisionId: '3',
      productModelId: '2',
      releaseQuantity: '3',
      lines: [],
      totals: [
        {
          nomenclatureId: '100',
          nomenclatureName: 'Плата',
          unit: 'шт',
          requiredQuantity: '10',
          availableStock: '4',
          deficitQuantity: '6',
        },
      ],
    });
    mocked.listNonconformities.mockResolvedValue([]);
  });

  it('renders production orders and opens instance shipment dialog', async () => {
    const user = userEvent.setup();
    render(<ProductionScreen />);

    expect(await screen.findByText('PO-TEST0001')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Открыть' }));

    const chip = await screen.findByText(/SN-001/);
    await user.click(chip);

    expect(await screen.findByRole('button', { name: 'Отгрузить' })).toBeInTheDocument();
  });

  it('switches to BOM tab and explodes revision', async () => {
    const user = userEvent.setup();
    render(<ProductionScreen />);

    await user.click(screen.getByRole('tab', { name: 'Спецификации (BOM)' }));
    expect(await screen.findByText('Изделие Альфа')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Ревизии' }));
    await user.click(await screen.findByRole('button', { name: 'Разузловать' }));

    await waitFor(() => {
      expect(screen.getByText('Плата')).toBeInTheDocument();
    });
  });
});
