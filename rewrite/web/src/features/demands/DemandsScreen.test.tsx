import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { DemandsScreen } from './DemandsScreen';
import { procurementApi } from './procurementApi';

vi.mock('./procurementApi', () => ({
  procurementApi: {
    listDemands: vi.fn(),
    submitDemand: vi.fn(),
    approveDemand: vi.fn(),
    getProcurementPlan: vi.fn(),
    listPurchaseOrders: vi.fn(),
    approvePurchaseOrder: vi.fn(),
    sendPurchaseOrder: vi.fn(),
    listDeliveries: vi.fn(),
    listInvoices: vi.fn(),
    listClaims: vi.fn(),
    createClaim: vi.fn(),
    transitionClaim: vi.fn(),
  },
}));

describe('DemandsScreen (снабжение)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(procurementApi.listDemands).mockResolvedValue({
      items: [
        {
          id: '10',
          number: 'DM-2026-001',
          sourceType: 'MANUAL',
          title: 'Закупка крепежа',
          status: 'DRAFT',
          isPaid: false,
          createdBy: '1',
          createdAt: '2026-12-25T10:00:00Z',
          updatedAt: '2026-12-25T10:00:00Z',
          version: '0',
          lines: [],
        },
      ],
      nextCursor: null,
    });
    vi.mocked(procurementApi.listPurchaseOrders).mockResolvedValue({
      items: [
        {
          id: '20',
          number: 'PO-2026-001',
          supplierId: '5',
          supplierName: 'ООО Поставщик',
          currency: 'RUB',
          totalAmount: '1200.00',
          status: 'APPROVED',
          isPaid: false,
          createdAt: '2026-12-25T10:00:00Z',
          version: '1',
        },
      ],
      nextCursor: null,
    });
    vi.mocked(procurementApi.listClaims).mockResolvedValue([
      {
        id: '30',
        number: 'CLM-2026-001',
        supplierId: '5',
        supplierName: 'ООО Поставщик',
        claimType: 'DELAY',
        title: 'Задержка поставки',
        description: 'Опоздание 2 дня',
        claimedAmount: '500.00',
        currency: 'RUB',
        status: 'OPEN',
        createdAt: '2026-12-25T10:00:00Z',
        version: '0',
      },
    ]);
  });

  it('отображает список потребностей и вкладки снабжения', async () => {
    render(<DemandsScreen />);
    expect(await screen.findByText('DM-2026-001')).toBeInTheDocument();
    expect(screen.getByText('Закупка крепежа')).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: 'Заказы' })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: 'Поставки' })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: 'Счета' })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: 'Претензии' })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: 'План закупок' })).toBeInTheDocument();
  });

  it('переключается на вкладки «Заказы» и «Претензии»', async () => {
    const user = userEvent.setup();
    render(<DemandsScreen />);
    await screen.findByText('DM-2026-001');

    await user.click(screen.getByRole('tab', { name: 'Заказы' }));
    await waitFor(() => {
      expect(screen.getByText('PO-2026-001')).toBeInTheDocument();
      expect(screen.getByText('1200.00 RUB')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('tab', { name: 'Претензии' }));
    await waitFor(() => {
      expect(screen.getByText('CLM-2026-001')).toBeInTheDocument();
      expect(screen.getByText('Задержка')).toBeInTheDocument();
    });
  });
});
