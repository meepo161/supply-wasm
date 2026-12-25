import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ThemeProvider } from '@mui/material/styles';
import { createErpTheme } from '../../theme/createErpTheme';
import { CrmScreen } from './CrmScreen';
import { crmApi, type CounterpartyDto } from './crmApi';

vi.mock('./crmApi', () => ({
  crmApi: {
    listCounterparties: vi.fn(),
    getCounterparty: vi.fn(),
    createCounterparty: vi.fn(),
    updateCounterparty: vi.fn(),
    listContacts: vi.fn(),
    addContact: vi.fn(),
  },
}));

const sampleCounterparty: CounterpartyDto = {
  id: '10',
  name: 'ООО «Вектор»',
  kind: 'CUSTOMER',
  inn: '7701234567',
  kpp: '770101001',
  ogrn: '1027700123456',
  email: 'info@vector.test',
  phone: '+7 495 000-00-00',
  address: 'г. Москва, ул. Тестовая, 1',
  notes: null,
  archived: false,
  createdBy: '1',
  version: 0,
  contacts: [
    {
      id: '101',
      counterpartyId: '10',
      fullName: 'Иванова Ольга',
      position: 'Менеджер',
      email: 'ivanova@vector.test',
      isPrimary: true,
    },
  ],
};

function renderCrm() {
  const theme = createErpTheme('light', 100);
  return render(
    <ThemeProvider theme={theme}>
      <CrmScreen />
    </ThemeProvider>,
  );
}

describe('CrmScreen (F149-F152)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(crmApi.listCounterparties).mockResolvedValue({
      items: [sampleCounterparty],
      nextCursor: null,
    });
    vi.mocked(crmApi.createCounterparty).mockResolvedValue({
      ...sampleCounterparty,
      id: '11',
      name: 'ООО «Орион»',
      inn: '7709876543',
      contacts: [],
    });
    vi.mocked(crmApi.addContact).mockResolvedValue({
      id: '102',
      counterpartyId: '10',
      fullName: 'Петров Сергей',
      position: 'Инженер',
      isPrimary: false,
    });
  });

  it('renders counterparties list and opens card with contacts', async () => {
    const user = userEvent.setup();
    renderCrm();

    await waitFor(() => {
      expect(screen.getByText('ООО «Вектор»')).toBeInTheDocument();
    });

    await user.click(screen.getByText('ООО «Вектор»'));
    await waitFor(() => {
      expect(screen.getByText('Иванова Ольга')).toBeInTheDocument();
    });
    expect(screen.getByText('Основной')).toBeInTheDocument();
  });

  it('creates a new counterparty via dialog', async () => {
    const user = userEvent.setup();
    renderCrm();

    await waitFor(() => {
      expect(screen.getByText('Новый контрагент')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: 'Новый контрагент' }));
    await user.type(screen.getByLabelText(/Наименование/), 'ООО «Орион»');
    await user.type(screen.getByLabelText(/^ИНН$/), '7709876543');
    await user.click(screen.getByRole('button', { name: 'Сохранить' }));

    await waitFor(() => {
      expect(crmApi.createCounterparty).toHaveBeenCalledWith(
        expect.objectContaining({
          name: 'ООО «Орион»',
          kind: 'CUSTOMER',
          inn: '7709876543',
        }),
      );
    });
  });

  it('adds contact to selected counterparty', async () => {
    const user = userEvent.setup();
    renderCrm();

    await waitFor(() => {
      expect(screen.getByText('ООО «Вектор»')).toBeInTheDocument();
    });

    await user.click(screen.getByText('ООО «Вектор»'));
    await waitFor(() => {
      expect(screen.getByRole('button', { name: 'Добавить контакт' })).toBeInTheDocument();
    });

    await user.click(screen.getByRole('button', { name: 'Добавить контакт' }));
    await user.type(screen.getByLabelText(/ФИО/), 'Петров Сергей');
    await user.type(screen.getByLabelText(/Должность/), 'Инженер');
    await user.click(screen.getByRole('button', { name: 'Добавить' }));

    await waitFor(() => {
      expect(crmApi.addContact).toHaveBeenCalledWith(
        '10',
        expect.objectContaining({
          fullName: 'Петров Сергей',
          position: 'Инженер',
          isPrimary: false,
        }),
      );
    });
  });

  it('shows VERSION_CONFLICT warning when updating stale counterparty', async () => {
    const user = userEvent.setup();
    vi.mocked(crmApi.updateCounterparty).mockRejectedValue({
      code: 'VERSION_CONFLICT',
      message: 'Контрагент изменён другим пользователем.',
    });
    renderCrm();

    await waitFor(() => {
      expect(screen.getByText('ООО «Вектор»')).toBeInTheDocument();
    });
    await user.click(screen.getByText('ООО «Вектор»'));
    await user.click(screen.getByRole('button', { name: 'Изменить' }));
    await user.click(screen.getByRole('button', { name: 'Сохранить' }));

    await waitFor(() => {
      expect(screen.getByText('Контрагент изменён другим пользователем.')).toBeInTheDocument();
    });
    expect(screen.getByRole('button', { name: 'Обновить' })).toBeInTheDocument();
  });
});
