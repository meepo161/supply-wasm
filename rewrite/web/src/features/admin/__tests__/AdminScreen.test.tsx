import { describe, expect, it, vi, beforeEach } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { AdminScreen } from '../AdminScreen';
import { iamApi } from '../iamApi';

const mockUseAuth = vi.fn();

vi.mock('../../../auth/AuthProvider', () => ({
  useAuth: () => mockUseAuth(),
}));

vi.mock('../iamApi', () => ({
  iamApi: {
    listUsers: vi.fn(),
    listUserOptions: vi.fn(),
    createUser: vi.fn(),
    updateUser: vi.fn(),
    setUserActive: vi.fn(),
    resetUserPassword: vi.fn(),
    listDepartments: vi.fn(),
    createDepartment: vi.fn(),
    updateDepartment: vi.fn(),
    listRoles: vi.fn(),
    createRole: vi.fn(),
    updateRole: vi.fn(),
    deleteRole: vi.fn(),
    listPermissions: vi.fn(),
    createPermission: vi.fn(),
    deletePermission: vi.fn(),
    listAudit: vi.fn(),
  },
}));

describe('AdminScreen (U030)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(iamApi.listUsers).mockResolvedValue({
      items: [
        {
          id: '1',
          login: 'admin',
          fullName: 'Администратор Тестов',
          email: 'admin@example.test',
          departmentId: '10',
          active: true,
          version: '0',
          permissions: ['*:*'],
          roleIds: ['5'],
        },
      ],
      nextCursor: null,
    });
    vi.mocked(iamApi.listDepartments).mockResolvedValue({
      items: [{ id: '10', code: 'OPS', name: 'Снабжение', version: '0' }],
      nextCursor: null,
    });
    vi.mocked(iamApi.listRoles).mockResolvedValue({
      items: [
        {
          id: '5',
          code: 'ADMIN',
          name: 'Администратор',
          description: 'Полный доступ',
          version: '0',
          permissions: [{ id: '1', roleId: '5', resource: '*', action: '*' }],
        },
      ],
      nextCursor: null,
    });
    vi.mocked(iamApi.listUserOptions).mockResolvedValue([{ id: '1', fullName: 'Администратор Тестов' }]);
    vi.mocked(iamApi.listAudit).mockResolvedValue({
      items: [
        {
          id: '42',
          userId: '1',
          userLogin: 'admin',
          action: 'CREATE',
          entityType: 'USER',
          entityId: '1',
          payload: '{"login":"admin"}',
          createdAt: '2026-12-25T10:00:00Z',
        },
      ],
      nextCursor: null,
    });
  });

  it('shows forbidden banner when user has no admin permissions', () => {
    mockUseAuth.mockReturnValue({
      user: { id: '2', login: 'viewer', fullName: 'Зритель', permissions: [], roleIds: [], active: true, version: '0' },
    });

    render(<AdminScreen />);
    expect(screen.getByText('Недостаточно прав')).toBeInTheDocument();
  });

  it('shows only permitted tab (audit:read) when user lacks users/departments/roles read', async () => {
    mockUseAuth.mockReturnValue({
      user: {
        id: '3',
        login: 'auditor',
        fullName: 'Аудитор',
        permissions: ['audit:read'],
        roleIds: [],
        active: true,
        version: '0',
      },
    });

    render(<AdminScreen />);
    expect(screen.getByRole('tab', { name: 'Журнал аудита' })).toBeInTheDocument();
    expect(screen.queryByRole('tab', { name: 'Пользователи' })).not.toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByText('CREATE')).toBeInTheDocument();
    });
  });

  it('switches across tabs and displays users, departments, roles, and audit for admin', async () => {
    const user = userEvent.setup();
    mockUseAuth.mockReturnValue({
      user: {
        id: '1',
        login: 'admin',
        fullName: 'Администратор Тестов',
        permissions: ['*:*'],
        roleIds: ['5'],
        active: true,
        version: '0',
      },
    });

    render(<AdminScreen />);
    await waitFor(() => {
      expect(screen.getByText('admin')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('tab', { name: 'Подразделения' }));
    await waitFor(() => {
      expect(screen.getByText('OPS')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('tab', { name: 'Роли и разрешения' }));
    await waitFor(() => {
      expect(screen.getByText('ADMIN')).toBeInTheDocument();
      expect(screen.getByText('*:*')).toBeInTheDocument();
    });

    await user.click(screen.getByRole('tab', { name: 'Журнал аудита' }));
    await waitFor(() => {
      expect(screen.getByText('CREATE')).toBeInTheDocument();
    });
  });
});
