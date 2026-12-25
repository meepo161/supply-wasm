import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ThemeProvider } from '@mui/material/styles';
import { createErpTheme } from '../../theme/createErpTheme';
import { ApprovalScreen } from './ApprovalScreen';
import { approvalApi } from './approvalApi';
import type { ApprovalRouteDto, ApprovalTemplateDto, DelegationDto } from './approvalTypes';

vi.mock('./approvalApi', () => ({
  approvalApi: {
    myQueue: vi.fn(),
    listTemplates: vi.fn(),
    getTemplate: vi.fn(),
    createTemplate: vi.fn(),
    startRoute: vi.fn(),
    listRoutesForTarget: vi.fn(),
    getRoute: vi.fn(),
    submitDecision: vi.fn(),
    cancelRoute: vi.fn(),
    addAssignee: vi.fn(),
    removeAssignee: vi.fn(),
    listDelegations: vi.fn(),
    createDelegation: vi.fn(),
    revokeDelegation: vi.fn(),
  },
}));

const sampleRoute: ApprovalRouteDto = {
  id: '501',
  templateId: '10',
  targetType: 'DOCUMENT',
  targetId: '77',
  targetVersion: '0',
  status: 'ACTIVE',
  currentStageNo: 1,
  stages: [
    {
      id: '601',
      stageNo: 1,
      name: 'Юридическая проверка',
      decisionPolicy: 'ALL',
      status: 'ACTIVE',
      assignees: [
        {
          id: '701',
          type: 'USER',
          userId: '2',
          userFullName: 'Иванов И.И.',
          roleId: null,
          roleName: null,
        },
      ],
      startedAt: '2026-12-25T10:00:00Z',
      completedAt: null,
    },
  ],
  decisions: [],
  startedBy: '1',
  startedAt: '2026-12-25T10:00:00Z',
  completedAt: null,
  version: '0',
};

const sampleTemplate: ApprovalTemplateDto = {
  id: '10',
  code: 'TPL_DOC',
  name: 'Согласование договора',
  targetType: 'DOCUMENT',
  active: true,
  stages: [
    {
      id: '20',
      stageNo: 1,
      name: 'Проверка',
      decisionPolicy: 'ANY',
      assignees: [],
    },
  ],
  createdAt: '2026-12-25T09:00:00Z',
  createdBy: '1',
  version: '0',
};

const sampleDelegation: DelegationDto = {
  id: '90',
  delegatorId: '1',
  delegatorName: 'Петров П.П.',
  delegateId: '2',
  delegateName: 'Иванов И.И.',
  startsAt: '2026-12-25T08:00:00Z',
  endsAt: '2027-01-10T08:00:00Z',
  reason: 'Отпуск',
  active: true,
  revokedAt: null,
};

function renderWithTheme(ui: React.ReactElement) {
  return render(<ThemeProvider theme={createErpTheme('light')}>{ui}</ThemeProvider>);
}

describe('ApprovalScreen', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(approvalApi.myQueue).mockResolvedValue([sampleRoute]);
    vi.mocked(approvalApi.getRoute).mockResolvedValue(sampleRoute);
    vi.mocked(approvalApi.listTemplates).mockResolvedValue([sampleTemplate]);
    vi.mocked(approvalApi.listDelegations).mockResolvedValue([sampleDelegation]);
    vi.mocked(approvalApi.revokeDelegation).mockResolvedValue({ revoked: true });
  });

  it('renders my queue and opens route details', async () => {
    const user = userEvent.setup();
    renderWithTheme(<ApprovalScreen />);

    expect(await screen.findByText('#501')).toBeInTheDocument();
    expect(screen.getByText('Документ #77')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Открыть' }));
    await waitFor(() => expect(approvalApi.getRoute).toHaveBeenCalledWith('501'));

    expect(await screen.findByText(/Юридическая проверка/)).toBeInTheDocument();
    expect(screen.getByText('Иванов И.И.')).toBeInTheDocument();
  });

  it('switches to templates tab and renders templates', async () => {
    const user = userEvent.setup();
    renderWithTheme(<ApprovalScreen />);

    await screen.findByText('#501');
    await user.click(screen.getByRole('tab', { name: 'Шаблоны и маршруты' }));

    expect(await screen.findByText('TPL_DOC')).toBeInTheDocument();
    expect(screen.getByText('Согласование договора')).toBeInTheDocument();
  });

  it('renders delegations and allows revoking active delegation', async () => {
    const user = userEvent.setup();
    renderWithTheme(<ApprovalScreen />);

    await screen.findByText('#501');
    await user.click(screen.getByRole('tab', { name: 'Делегирование' }));

    expect(await screen.findByText('Отпуск')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Отозвать' }));

    await waitFor(() => expect(approvalApi.revokeDelegation).toHaveBeenCalledWith('90'));
  });
});
