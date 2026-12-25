import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { ChatScreen } from './ChatScreen';
import { chatApi } from './chatApi';

vi.mock('./chatApi', () => ({
  chatApi: {
    listWorkspace: vi.fn(),
    updateWorkspaceState: vi.fn(),
    listTaskMessages: vi.fn(),
    sendTaskMessage: vi.fn(),
    editTaskMessage: vi.fn(),
    revokeTaskMessage: vi.fn(),
    addTaskReaction: vi.fn(),
    removeTaskReaction: vi.fn(),
    markTaskRead: vi.fn(),
    searchTaskMessages: vi.fn(),
    listConversations: vi.fn(),
    createConversation: vi.fn(),
    getOrCreateSaved: vi.fn(),
    getConversation: vi.fn(),
    leaveConversation: vi.fn(),
    listConversationMessages: vi.fn(),
    sendConversationMessage: vi.fn(),
    toggleConversationReaction: vi.fn(),
    editConversationMessage: vi.fn(),
    revokeConversationMessage: vi.fn(),
    pinConversationMessage: vi.fn(),
    unpinConversationMessage: vi.fn(),
    markConversationRead: vi.fn(),
    searchConversationMessages: vi.fn(),
    createPoll: vi.fn(),
    votePoll: vi.fn(),
    listThread: vi.fn(),
    sendThreadReply: vi.fn(),
    scheduleMessage: vi.fn(),
    aiSummary: vi.fn(),
    listPresence: vi.fn(),
    updatePresence: vi.fn(),
    listNotifications: vi.fn(),
    markNotificationRead: vi.fn(),
    markAllNotificationsRead: vi.fn(),
    getPushPublicKey: vi.fn(),
  },
}));

const mockedApi = vi.mocked(chatApi);

describe('ChatScreen (U012–U014)', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockedApi.listWorkspace.mockResolvedValue({
      items: [
        {
          kind: 'CONVERSATION',
          id: '10',
          title: 'Отдел закупок',
          subtitle: 'Группа (3)',
          unreadCount: 2,
          mentionCount: 0,
          pinned: true,
          muted: false,
          archived: false,
          lastMessageId: '101',
          lastMessagePreview: 'Проверьте счёт',
          lastMessageAt: '2026-12-25T10:00:00Z',
        },
      ],
      nextCursor: null,
    });
    mockedApi.listConversationMessages.mockResolvedValue({
      items: [
        {
          id: '101',
          conversationId: '10',
          authorId: '1',
          authorName: 'Иван Петров',
          content: 'Проверьте счёт',
          createdAt: '2026-12-25T10:00:00Z',
          threadReplyCount: 0,
          isSilent: false,
          mentionedUserIds: [],
          reactions: [],
          attachments: [],
          version: '0',
        },
      ],
      nextCursor: null,
      hasMore: false,
    });
    mockedApi.markConversationRead.mockResolvedValue({ lastReadMessageId: '101' });
    mockedApi.listNotifications.mockResolvedValue({
      items: [
        {
          id: '50',
          userId: '1',
          type: 'CONVERSATION_MESSAGE',
          entityType: 'CONVERSATION',
          entityId: '10',
          title: 'Новое сообщение в Отделе закупок',
          isRead: false,
          createdAt: '2026-12-25T10:01:00Z',
        },
      ],
      unreadCount: 1,
      nextCursor: null,
      hasMore: false,
    });
    mockedApi.getPushPublicKey.mockResolvedValue({ enabled: false, publicKey: null });
  });

  it('renders unified workspace list and opens conversation history', async () => {
    const user = userEvent.setup();
    render(<ChatScreen />);

    expect(await screen.findByText('Отдел закупок')).toBeInTheDocument();
    await user.click(screen.getByText('Отдел закупок'));

    expect(await screen.findByText('Иван Петров')).toBeInTheDocument();
    expect(screen.getAllByText('Проверьте счёт').length).toBeGreaterThanOrEqual(1);
    expect(mockedApi.listConversationMessages).toHaveBeenCalledWith('10', {
      before: undefined,
      limit: 50,
    });
  });

  it('sends a new message from the editor', async () => {
    const user = userEvent.setup();
    mockedApi.sendConversationMessage.mockResolvedValue({
      id: '102',
      conversationId: '10',
      authorId: '1',
      authorName: 'Иван Петров',
      content: 'Счёт согласован',
      createdAt: '2026-12-25T10:05:00Z',
      threadReplyCount: 0,
      isSilent: false,
      mentionedUserIds: [],
      reactions: [],
      attachments: [],
      version: '0',
    });

    render(<ChatScreen />);
    await user.click(await screen.findByText('Отдел закупок'));

    const input = await screen.findByPlaceholderText(/Напишите сообщение/i);
    await user.type(input, 'Счёт согласован');
    await user.click(screen.getByRole('button', { name: 'Отправить' }));

    expect(await screen.findByText('Счёт согласован')).toBeInTheDocument();
    expect(mockedApi.sendConversationMessage).toHaveBeenCalledWith('10', 'Счёт согласован', {
      replyToMessageId: undefined,
      files: [],
    });
  });

  it('switches to notifications and push tab and marks notification read', async () => {
    const user = userEvent.setup();
    mockedApi.markNotificationRead.mockResolvedValue({
      id: '50',
      userId: '1',
      type: 'CONVERSATION_MESSAGE',
      entityType: 'CONVERSATION',
      entityId: '10',
      title: 'Новое сообщение в Отделе закупок',
      isRead: true,
      createdAt: '2026-12-25T10:01:00Z',
    });

    render(<ChatScreen />);
    await user.click(screen.getByRole('tab', { name: /Уведомления и Push/i }));

    expect(await screen.findByText('Новое сообщение в Отделе закупок')).toBeInTheDocument();
    expect(screen.getByText('Web Push отключён (нет VAPID)')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Прочитано' }));
    await waitFor(() => expect(mockedApi.markNotificationRead).toHaveBeenCalledWith('50'));
  });
});
