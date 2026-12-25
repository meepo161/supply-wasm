import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ThemeProvider } from '@mui/material/styles';
import { createErpTheme } from '../../theme/createErpTheme';
import { CatalogScreen } from './CatalogScreen';
import { catalogApi, type NomenclatureCardDto, type NomenclatureCategoryDto } from './catalogApi';

vi.mock('./catalogApi', () => ({
  catalogApi: {
    getCard: vi.fn(),
    updateCard: vi.fn(),
    getStockHistory: vi.fn(),
    getMovements: vi.fn(),
    getReservations: vi.fn(),
    getUsage: vi.fn(),
    getHistory: vi.fn(),
    getDocuments: vi.fn(),
    listCategories: vi.fn(),
    createCategory: vi.fn(),
    updateCategory: vi.fn(),
  },
}));

const sampleCategories: NomenclatureCategoryDto[] = [
  { id: '1', parentId: null, code: 'FAST', name: 'Крепёж', path: 'Крепёж', archived: false, version: 0 },
  { id: '2', parentId: '1', code: 'BOLT', name: 'Болты', path: 'Крепёж / Болты', archived: false, version: 1 },
];

const sampleCard: NomenclatureCardDto = {
  item: {
    id: '42',
    code: 'NOM-042',
    name: 'Болт М8×20 ГОСТ',
    type: 'STANDARD_PRODUCT',
    unit: 'шт',
    lotTracked: false,
    serialTracked: false,
    archived: false,
    minStock: '10',
    safetyStock: '25',
    leadTimeDays: 3,
    minOrderQty: '10',
    orderMultiple: '5',
    categoryId: '2',
    article: 'GOST-7798',
    manufacturer: 'Метиз',
    barcodes: [],
    version: 1,
  },
  category: sampleCategories[1],
  attributes: [{ id: '10', name: 'Класс прочности', value: '8.8', sortOrder: 0 }],
  unitConversions: [],
  analogs: [],
  analogOf: [],
  allowedWarehouses: [{ id: '5', code: 'WH-1', name: 'Основной' }],
  stock: {
    physicalQty: '22',
    availableQty: '15',
    reservedQty: '3',
    expectedQty: '0',
    quarantineQty: '4',
    defectQty: '0',
    inTransitQty: '0',
    temporaryQty: '0',
    belowMinStock: false,
    belowSafetyStock: true,
    byWarehouse: [],
  },
  stockRows: [
    {
      id: '100',
      warehouseId: '5',
      locationId: '11',
      locationCode: 'A-01',
      locationPurpose: 'STORAGE',
      nomenclatureId: '42',
      physicalQty: '18',
      reservedQty: '3',
      availableQty: '15',
      version: 1,
    },
  ],
  lots: [],
  serials: [],
  demandSuggestion: {
    targetQty: '25',
    deficitQty: '10',
    suggestedQty: '10',
    requiredDate: '2026-12-28',
    openDemands: [],
  },
  counts: {
    activeReservations: 1,
    movements: 2,
    usage: 1,
    documents: 0,
    attachments: 0,
    history: 1,
  },
  openDemands: [],
};

function renderScreen(entityId?: string) {
  const theme = createErpTheme('light', 100);
  return render(
    <ThemeProvider theme={theme}>
      <CatalogScreen entityId={entityId} />
    </ThemeProvider>,
  );
}

describe('CatalogScreen (U021)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(catalogApi.listCategories).mockResolvedValue(sampleCategories);
    vi.mocked(catalogApi.getCard).mockResolvedValue(sampleCard);
    vi.mocked(catalogApi.getUsage).mockResolvedValue({
      bomLines: [],
      parentBomLines: [],
      demands: [],
      purchaseOrders: [],
      productionOrders: [],
      archiveBlockers: ['Есть остаток на складе'],
    });
    vi.mocked(catalogApi.getHistory).mockResolvedValue([
      {
        id: '1',
        action: 'UPDATE',
        title: 'Карточка изменена',
        details: 'Изменено: наименование',
        userName: 'Админ',
        createdAt: '2026-12-25T10:00:00Z',
      },
    ]);
    vi.mocked(catalogApi.createCategory).mockResolvedValue({
      id: '3',
      parentId: '1',
      code: 'NUT',
      name: 'Гайки',
      path: 'Крепёж / Гайки',
      archived: false,
      version: 0,
    });
  });

  it('renders categories list when no entityId is provided', async () => {
    renderScreen();
    await waitFor(() => {
      expect(screen.getByText('Крепёж / Болты')).toBeInTheDocument();
    });
    expect(screen.getByText('Каталог номенклатуры')).toBeInTheDocument();
  });

  it('renders nomenclature card overview and switches tabs', async () => {
    const user = userEvent.setup();
    renderScreen('42');

    await waitFor(() => {
      expect(screen.getByText('Болт М8×20 ГОСТ')).toBeInTheDocument();
    });
    expect(screen.getByText(/Доступный остаток ниже страхового запаса/)).toBeInTheDocument();
    expect(screen.getByText(/Класс прочности:/)).toBeInTheDocument();

    await user.click(screen.getByRole('tab', { name: 'Применяемость' }));
    await waitFor(() => {
      expect(screen.getByText('Есть остаток на складе')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('tab', { name: /История/ }));
    await waitFor(() => {
      expect(screen.getByText('Карточка изменена')).toBeInTheDocument();
    });
  });

  it('opens create category dialog and submits', async () => {
    const user = userEvent.setup();
    renderScreen();
    await waitFor(() => {
      expect(screen.getByText('Добавить категорию')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: 'Добавить категорию' }));
    await user.type(screen.getByLabelText(/Код/), 'NUT');
    await user.type(screen.getByLabelText(/Название/), 'Гайки');
    await user.click(screen.getByRole('button', { name: 'Сохранить' }));

    await waitFor(() => {
      expect(catalogApi.createCategory).toHaveBeenCalledWith({
        code: 'NUT',
        name: 'Гайки',
        parentId: null,
      });
    });
  });
});
