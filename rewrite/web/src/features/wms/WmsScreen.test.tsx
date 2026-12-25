import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { WmsScreen } from './WmsScreen';
import { wmsApi } from './wmsApi';

vi.mock('./wmsApi', () => ({
  wmsApi: {
    listWarehouses: vi.fn(),
    createWarehouse: vi.fn(),
    listLocations: vi.fn(),
    createLocation: vi.fn(),
    listStock: vi.fn(),
    listMovements: vi.fn(),
    listLowStock: vi.fn(),
    listReceipts: vi.fn(),
    postReceipt: vi.fn(),
    getReceiptQc: vi.fn(),
    inspectReceiptQc: vi.fn(),
    listReservations: vi.fn(),
    releaseReservation: vi.fn(),
    listTransfers: vi.fn(),
    receiveTransfer: vi.fn(),
    cancelTransfer: vi.fn(),
    listIssues: vi.fn(),
    listReturns: vi.fn(),
    listWriteOffs: vi.fn(),
    postWriteOff: vi.fn(),
    cancelWriteOff: vi.fn(),
    getWriteOffLimit: vi.fn(),
    listInventories: vi.fn(),
    bookInventory: vi.fn(),
    approveInventory: vi.fn(),
    postInventory: vi.fn(),
    pauseInventory: vi.fn(),
    resumeInventory: vi.fn(),
  },
}));

describe('WmsScreen', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(wmsApi.listWarehouses).mockResolvedValue([
      {
        id: '1',
        code: 'WH-01',
        name: 'Основной склад',
        address: 'ул. Заводская, 1',
        active: true,
        createdAt: '2026-01-01T00:00:00Z',
        createdBy: '1',
        version: 0,
      },
    ]);
    vi.mocked(wmsApi.listStock).mockResolvedValue([
      {
        positionId: '10',
        warehouseId: '1',
        warehouseCode: 'WH-01',
        locationId: '2',
        locationCode: 'A-01',
        locationPurpose: 'STORAGE',
        nomenclatureId: '100',
        nomenclatureCode: 'BOLT-8',
        nomenclatureName: 'Болт М8×20',
        unit: 'шт',
        lotId: null,
        lotNumber: null,
        expiryDate: null,
        serialId: null,
        serialNumber: null,
        physicalQty: '100',
        reservedQty: '20',
        availableQty: '80',
        version: 1,
        updatedAt: '2026-01-01T00:00:00Z',
      },
    ]);
    vi.mocked(wmsApi.listLowStock).mockResolvedValue([]);
    vi.mocked(wmsApi.listReceipts).mockResolvedValue({ items: [], nextCursor: null });
    vi.mocked(wmsApi.listTransfers).mockResolvedValue({ items: [], nextCursor: null });
  });

  it('renders Russian WMS tabs and displays loaded stock balances', async () => {
    render(<WmsScreen />);

    expect(screen.getByText('Склад (WMS)')).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: 'Остатки' })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: 'Приёмка и ОТК' })).toBeInTheDocument();
    expect(screen.getByRole('tab', { name: 'Инвентаризация' })).toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByText('Болт М8×20')).toBeInTheDocument();
    });
    expect(screen.getByText('80')).toBeInTheDocument();
  });

  it('switches to receipts tab and shows empty state', async () => {
    render(<WmsScreen />);
    const receiptsTab = screen.getByRole('tab', { name: 'Приёмка и ОТК' });
    fireEvent.click(receiptsTab);

    await waitFor(() => {
      expect(wmsApi.listReceipts).toHaveBeenCalled();
      expect(screen.getByText('Приёмок нет')).toBeInTheDocument();
    });
  });
});
