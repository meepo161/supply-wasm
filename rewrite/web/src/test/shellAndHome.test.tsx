import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { AuthProvider } from '../auth/AuthProvider';
import { PreferencesProvider } from '../preferences/PreferencesProvider';
import { WorkspaceProvider } from '../components/shell/WorkspaceContext';
import { AppShell } from '../components/shell/AppShell';
import { HomeScreen } from '../features/home/HomeScreen';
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

describe('U003 + U007: Оболочка и Рабочий день', () => {
  beforeEach(() => {
    window.localStorage.clear();
    vi.clearAllMocks();
    mockedAuthApi.me.mockResolvedValue({
      user: {
        id: '1',
        login: 'engineer',
        fullName: 'Сидоров С.С.',
        active: true,
        version: '1',
        permissions: ['wms:read'],
        roleIds: ['2'],
      },
    });
  });

  it('избранный пункт не дублируется в основной группе', async () => {
    const user = userEvent.setup();
    render(
      <AuthProvider>
        <PreferencesProvider userId="1">
          <WorkspaceProvider>
            <AppShell
              activeDestinationId="home"
              currentPath="/home"
              onNavigate={() => {}}
            >
              <div>Контент</div>
            </AppShell>
          </WorkspaceProvider>
        </PreferencesProvider>
      </AuthProvider>,
    );

    await user.click(await screen.findByRole('button', { name: 'Открыть меню разделов' }));
    const addFavBtn = await screen.findByRole('button', {
      name: /Добавить «Задачи» в избранное/i,
    });
    await user.click(addFavBtn);

    const nav = screen.getByRole('navigation', { name: 'Основная навигация' });
    expect(within(nav).getByText('Избранное')).toBeInTheDocument();
    // «Задачи» должен встречаться ровно 1 раз внутри навигации
    expect(within(nav).getAllByText('Задачи')).toHaveLength(1);
  });

  it('отметка чтения уведомления обновляет главную и счётчик в шапке без перезагрузки', async () => {
    const user = userEvent.setup();
    const onNavigate = vi.fn();

    render(
      <AuthProvider>
        <PreferencesProvider userId="1">
          <WorkspaceProvider
            initialNotifications={[
              {
                id: 'n1',
                title: 'Приёмка готова к проверке',
                message: 'Накладная #101',
                createdAt: '2026-12-25T10:00:00Z',
                read: false,
                targetPath: '/wms',
                category: 'wms',
              },
            ]}
          >
            <AppShell
              activeDestinationId="home"
              currentPath="/home"
              onNavigate={onNavigate}
            >
              <HomeScreen onNavigate={onNavigate} />
            </AppShell>
          </WorkspaceProvider>
        </PreferencesProvider>
      </AuthProvider>,
    );

    // Открыть вкладку уведомлений на главной
    await user.click(screen.getByRole('tab', { name: /Уведомления \(1\)/i }));
    expect(screen.getByText('Приёмка готова к проверке')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: /Прочитано/i }));

    expect(screen.getByRole('tab', { name: /Уведомления \(0\)/i })).toBeInTheDocument();
    expect(screen.getByText(/Непрочитанных в загруженном списке: 0/i)).toBeInTheDocument();
  });
});
