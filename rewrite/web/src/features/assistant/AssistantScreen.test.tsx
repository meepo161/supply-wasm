import { beforeEach, describe, expect, it, vi } from 'vitest';
import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ThemeProvider } from '@mui/material/styles';
import { createErpTheme } from '../../theme/createErpTheme';
import { AssistantScreen } from './AssistantScreen';
import { assistantApi } from './assistantApi';

vi.mock('./assistantApi', () => ({
  assistantApi: {
    getStatus: vi.fn(),
    listConversations: vi.fn(),
    getConversation: vi.fn(),
    deleteConversation: vi.fn(),
    chat: vi.fn(),
    confirmDraft: vi.fn(),
    getSettings: vi.fn(),
    updateSettings: vi.fn(),
    disconnectOAuth: vi.fn(),
  },
}));

function renderWithTheme(ui: React.ReactElement) {
  return render(<ThemeProvider theme={createErpTheme('light')}>{ui}</ThemeProvider>);
}

describe('AssistantScreen', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    vi.mocked(assistantApi.getStatus).mockResolvedValue({
      available: true,
      model: 'qwen4-35b-a3b-ud-iq4_xs (локальный режим)',
      provider: 'LOCAL_OLLAMA',
    });
    vi.mocked(assistantApi.listConversations).mockResolvedValue([]);
  });

  it('shows draft as not executed and declines without calling confirmDraft', async () => {
    const user = userEvent.setup();
    vi.mocked(assistantApi.chat).mockResolvedValue({
      reply: 'Подготовил черновик задачи.',
      model: 'local',
      toolUsed: 'draft_task_stub',
      conversationId: 10,
      draft: {
        draftId: 'drf-1',
        title: 'Черновик: создание задачи',
        summary: 'Будет создана задача',
        executed: false,
        actions: [{ kind: 'CREATE_TASK', label: 'Создать задачу', params: { title: 'Тест' } }],
      },
    });

    renderWithTheme(<AssistantScreen />);
    await screen.findByText(/Доступен/);

    const input = screen.getByLabelText('Запрос к помощнику');
    await user.type(input, 'Создай задачу Тест');
    await user.click(screen.getByRole('button', { name: 'Отправить' }));

    expect(await screen.findByText('Черновик (не выполнено)')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Отклонить' }));

    expect(await screen.findByText('Отклонено')).toBeInTheDocument();
    expect(assistantApi.confirmDraft).not.toHaveBeenCalled();
  });

  it('confirms draft and renders execution steps', async () => {
    const user = userEvent.setup();
    vi.mocked(assistantApi.chat).mockResolvedValue({
      reply: 'Подготовил черновик задачи.',
      model: 'local',
      toolUsed: 'draft_task_stub',
      conversationId: 11,
      draft: {
        draftId: 'drf-2',
        title: 'Черновик: создание задачи',
        summary: 'Будет создана задача',
        executed: false,
        actions: [{ kind: 'CREATE_TASK', label: 'Создать задачу', params: { title: 'Проверка' } }],
      },
    });
    vi.mocked(assistantApi.confirmDraft).mockResolvedValue({
      summary: 'Создана задача TSK-AI-1',
      createdNomenclatureCount: 0,
      executionId: 77,
      replayed: false,
      steps: [
        {
          stepNo: 0,
          stepKind: 'CREATE_TASK',
          label: 'Создать задачу',
          status: 'SUCCEEDED',
          message: 'Создана задача TSK-AI-1',
        },
      ],
    });

    renderWithTheme(<AssistantScreen />);
    await screen.findByText(/Доступен/);

    await user.type(screen.getByLabelText('Запрос к помощнику'), 'Создай задачу Проверка');
    await user.click(screen.getByRole('button', { name: 'Отправить' }));
    await user.click(await screen.findByRole('button', { name: 'Подтвердить' }));

    await waitFor(() => expect(assistantApi.confirmDraft).toHaveBeenCalledTimes(1));
    expect(await screen.findByText('Выполнено')).toBeInTheDocument();
    expect(screen.getAllByText(/Создана задача TSK-AI-1/).length).toBeGreaterThanOrEqual(2);
  });

  it('shows error inline when chat request fails', async () => {
    const user = userEvent.setup();
    vi.mocked(assistantApi.chat).mockRejectedValue(new Error('Помощник временно недоступен'));

    renderWithTheme(<AssistantScreen />);
    await screen.findByText(/Доступен/);

    await user.type(screen.getByLabelText('Запрос к помощнику'), 'Привет');
    await user.click(screen.getByRole('button', { name: 'Отправить' }));

    expect(await screen.findByText('Помощник временно недоступен')).toBeInTheDocument();
  });
});
