import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ThemeProvider } from '@mui/material';
import { AuthProvider } from '../auth/AuthProvider';
import { LoginScreen } from '../auth/LoginScreen';
import { ChangePasswordDialog } from '../auth/ChangePasswordDialog';
import { createErpTheme } from '../theme/createErpTheme';
import { authApi } from '../api/authApi';

vi.mock('../api/authApi', () => ({
  authApi: {
    me: vi.fn(),
    getBootstrapStatus: vi.fn(),
    bootstrap: vi.fn(),
    login: vi.fn(),
    logout: vi.fn(),
    changePassword: vi.fn(),
  },
}));

const mockedAuthApi = vi.mocked(authApi);

function renderWithAuth(ui: React.ReactNode) {
  return render(
    <ThemeProvider theme={createErpTheme('light')}>
      <AuthProvider>{ui}</AuthProvider>
    </ThemeProvider>,
  );
}

describe('U001: Вход, первичный запуск и смена пароля', () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it('при bootstrapRequired проверяет совпадение паролей и не отправляет команду при ошибке', async () => {
    const user = userEvent.setup();
    mockedAuthApi.me.mockRejectedValueOnce(new Error('401'));
    mockedAuthApi.getBootstrapStatus.mockResolvedValueOnce({ required: true });

    renderWithAuth(<LoginScreen />);

    await screen.findByText('Первичный запуск');
    await user.type(screen.getByLabelText(/ФИО администратора/i), 'Иванов Иван');
    await user.type(screen.getByLabelText(/Логин/i), 'admin');
    await user.type(screen.getByLabelText(/^Пароль/i), 'Secret1234');
    await user.type(screen.getByLabelText(/Подтверждение пароля/i), 'Different1234');
    await user.click(screen.getByRole('button', { name: /Создать администратора/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Пароли не совпадают');
    expect(mockedAuthApi.bootstrap).not.toHaveBeenCalled();
  });

  it('выполняет обычный вход с флагом запоминания', async () => {
    const user = userEvent.setup();
    mockedAuthApi.me.mockRejectedValueOnce(new Error('401'));
    mockedAuthApi.getBootstrapStatus.mockResolvedValueOnce({ required: false });
    mockedAuthApi.login.mockResolvedValueOnce({
      user: {
        id: '1',
        login: 'engineer',
        fullName: 'Петров П.П.',
        active: true,
        version: '1',
        permissions: ['wms:read'],
        roleIds: ['2'],
      },
    });

    renderWithAuth(<LoginScreen />);

    await screen.findByText('Вход в систему');
    await user.type(screen.getByLabelText(/Логин/i), 'engineer');
    await user.type(screen.getByLabelText(/^Пароль/i), 'StrongPass1');
    await user.click(screen.getByLabelText(/Запомнить меня/i));
    await user.click(screen.getByRole('button', { name: /Войти/i }));

    await waitFor(() => {
      expect(mockedAuthApi.login).toHaveBeenCalledWith({
        login: 'engineer',
        password: 'StrongPass1',
        rememberMe: true,
      });
    });
  });

  it('в диалоге смены пароля не вызывает API при несовпадении подтверждения', async () => {
    const user = userEvent.setup();
    mockedAuthApi.me.mockResolvedValueOnce({
      user: {
        id: '1',
        login: 'engineer',
        fullName: 'Петров П.П.',
        active: true,
        version: '1',
        permissions: [],
        roleIds: [],
      },
    });

    renderWithAuth(<ChangePasswordDialog open onClose={() => {}} />);

    await user.type(screen.getByLabelText(/Текущий пароль/i), 'OldPass123');
    await user.type(screen.getByLabelText(/^Новый пароль/i), 'NewPass123');
    await user.type(screen.getByLabelText(/Подтверждение нового пароля/i), 'Mismatch123');
    await user.click(screen.getByRole('button', { name: /Сохранить пароль/i }));

    expect(await screen.findByRole('alert')).toHaveTextContent('не совпадают');
    expect(mockedAuthApi.changePassword).not.toHaveBeenCalled();
  });
});
