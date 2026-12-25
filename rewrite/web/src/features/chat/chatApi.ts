import { apiClient, createIdempotencyKey } from '../../api/client';
import type {
  ChatMessageDto,
  ChatMessagePageDto,
  ChatSearchResultDto,
  ChatWorkspaceFilter,
  ChatWorkspaceKind,
  ConversationAiSummaryDto,
  ConversationDto,
  ConversationKind,
  ConversationListItemDto,
  ConversationListPageDto,
  ConversationMessageDto,
  ConversationMessagePageDto,
  NotificationDto,
  NotificationPageDto,
  PinnedMessageDto,
  PresenceStatus,
  PushPublicKeyResponse,
  ReactionSummaryDto,
  UserPresenceDto,
} from './chatTypes';

export const chatApi = {
  // Workspace (F348–F349)
  listWorkspace(params: {
    kind?: ChatWorkspaceKind;
    filter?: ChatWorkspaceFilter;
    query?: string;
    cursor?: string;
    limit?: number;
  }): Promise<ConversationListPageDto> {
    return apiClient.get<ConversationListPageDto>('/chat/workspace', {
      query: {
        kind: params.kind,
        filter: params.filter,
        query: params.query,
        cursor: params.cursor,
        limit: params.limit ?? 50,
      },
    });
  },

  updateWorkspaceState(
    kind: ChatWorkspaceKind,
    id: string,
    state: { pinned?: boolean; muted?: boolean; archived?: boolean },
  ): Promise<ConversationListItemDto> {
    return apiClient.post<ConversationListItemDto>(
      `/chat/workspace/${kind}/${id}/state`,
      state,
    );
  },

  // Task Chat (F068–F080)
  listTaskMessages(
    taskId: string,
    params: { after?: string; before?: string; limit?: number } = {},
  ): Promise<ChatMessagePageDto> {
    return apiClient.get<ChatMessagePageDto>(`/tasks/${taskId}/chat/messages`, {
      query: params,
    });
  },

  sendTaskMessage(
    taskId: string,
    content: string,
    options?: { replyToMessageId?: string; files?: File[]; idempotencyKey?: string },
  ): Promise<ChatMessageDto> {
    const key = options?.idempotencyKey ?? createIdempotencyKey();
    if (options?.files && options.files.length > 0) {
      const form = new FormData();
      form.append('content', content);
      form.append('idempotencyKey', key);
      if (options.replyToMessageId) {
        form.append('replyToMessageId', options.replyToMessageId);
      }
      options.files.forEach((f) => form.append('files', f));
      return apiClient.post<ChatMessageDto>(`/tasks/${taskId}/chat/messages`, form, {
        idempotencyKey: key,
      });
    }
    return apiClient.post<ChatMessageDto>(
      `/tasks/${taskId}/chat/messages`,
      { content, idempotencyKey: key, replyToMessageId: options?.replyToMessageId },
      { idempotencyKey: key },
    );
  },

  editTaskMessage(
    taskId: string,
    messageId: string,
    content: string,
    version?: string,
  ): Promise<ChatMessageDto> {
    return apiClient.post<ChatMessageDto>(
      `/tasks/${taskId}/chat/messages/${messageId}/edit`,
      { content, version },
    );
  },

  revokeTaskMessage(
    taskId: string,
    messageId: string,
    version?: string,
  ): Promise<ChatMessageDto> {
    return apiClient.post<ChatMessageDto>(
      `/tasks/${taskId}/chat/messages/${messageId}/revoke`,
      { version },
    );
  },

  addTaskReaction(
    taskId: string,
    messageId: string,
    emoji: string,
  ): Promise<ReactionSummaryDto[]> {
    return apiClient.put<ReactionSummaryDto[]>(
      `/tasks/${taskId}/chat/messages/${messageId}/reactions/${encodeURIComponent(emoji)}`,
    );
  },

  removeTaskReaction(
    taskId: string,
    messageId: string,
    emoji: string,
  ): Promise<ReactionSummaryDto[]> {
    return apiClient.delete<ReactionSummaryDto[]>(
      `/tasks/${taskId}/chat/messages/${messageId}/reactions/${encodeURIComponent(emoji)}`,
    );
  },

  markTaskRead(taskId: string, lastReadMessageId: string): Promise<{ lastReadMessageId: string }> {
    return apiClient.post<{ lastReadMessageId: string }>(`/tasks/${taskId}/chat/read`, {
      lastReadMessageId,
    });
  },

  searchTaskMessages(taskId: string, query: string, limit = 20): Promise<ChatSearchResultDto[]> {
    return apiClient.get<ChatSearchResultDto[]>(`/tasks/${taskId}/chat/search`, {
      query: { query, limit },
    });
  },

  // Conversations & Messenger (F086–F112)
  listConversations(): Promise<ConversationDto[]> {
    return apiClient.get<ConversationDto[]>('/conversations');
  },

  createConversation(params: {
    kind: ConversationKind;
    title?: string;
    projectId?: string;
    participantIds?: string[];
  }): Promise<ConversationDto> {
    return apiClient.post<ConversationDto>('/conversations', params);
  },

  getOrCreateSaved(): Promise<ConversationDto> {
    return apiClient.post<ConversationDto>('/conversations/saved');
  },

  getConversation(id: string): Promise<ConversationDto> {
    return apiClient.get<ConversationDto>(`/conversations/${id}`);
  },

  leaveConversation(id: string): Promise<{ left: boolean }> {
    return apiClient.post<{ left: boolean }>(`/conversations/${id}/leave`);
  },

  listConversationMessages(
    id: string,
    params: { after?: string; before?: string; limit?: number } = {},
  ): Promise<ConversationMessagePageDto> {
    return apiClient.get<ConversationMessagePageDto>(`/conversations/${id}/messages`, {
      query: params,
    });
  },

  sendConversationMessage(
    id: string,
    content: string,
    options?: { replyToMessageId?: string; files?: File[]; idempotencyKey?: string },
  ): Promise<ConversationMessageDto> {
    const key = options?.idempotencyKey ?? createIdempotencyKey();
    if (options?.files && options.files.length > 0) {
      const form = new FormData();
      form.append('content', content);
      form.append('idempotencyKey', key);
      if (options.replyToMessageId) {
        form.append('replyToMessageId', options.replyToMessageId);
      }
      options.files.forEach((f) => form.append('files', f));
      return apiClient.post<ConversationMessageDto>(`/conversations/${id}/messages`, form, {
        idempotencyKey: key,
      });
    }
    return apiClient.post<ConversationMessageDto>(
      `/conversations/${id}/messages`,
      { content, idempotencyKey: key, replyToMessageId: options?.replyToMessageId },
      { idempotencyKey: key },
    );
  },

  toggleConversationReaction(
    id: string,
    messageId: string,
    emoji: string,
  ): Promise<ReactionSummaryDto[]> {
    return apiClient.post<ReactionSummaryDto[]>(
      `/conversations/${id}/messages/${messageId}/reactions`,
      { emoji },
    );
  },

  editConversationMessage(
    id: string,
    messageId: string,
    content: string,
    version?: string,
  ): Promise<ConversationMessageDto> {
    return apiClient.post<ConversationMessageDto>(
      `/conversations/${id}/messages/${messageId}/edit`,
      { content, version },
    );
  },

  revokeConversationMessage(id: string, messageId: string): Promise<ConversationMessageDto> {
    return apiClient.post<ConversationMessageDto>(
      `/conversations/${id}/messages/${messageId}/revoke`,
    );
  },

  pinConversationMessage(id: string, messageId: string): Promise<PinnedMessageDto[]> {
    return apiClient.post<PinnedMessageDto[]>(
      `/conversations/${id}/messages/${messageId}/pin`,
    );
  },

  unpinConversationMessage(id: string, messageId: string): Promise<PinnedMessageDto[]> {
    return apiClient.delete<PinnedMessageDto[]>(
      `/conversations/${id}/messages/${messageId}/pin`,
    );
  },

  markConversationRead(
    id: string,
    lastReadMessageId: string,
  ): Promise<{ lastReadMessageId: string }> {
    return apiClient.post<{ lastReadMessageId: string }>(`/conversations/${id}/read`, {
      lastReadMessageId,
    });
  },

  searchConversationMessages(
    id: string,
    q: string,
    limit = 50,
  ): Promise<ConversationMessagePageDto> {
    return apiClient.get<ConversationMessagePageDto>(`/conversations/${id}/messages/search`, {
      query: { q, limit },
    });
  },

  createPoll(
    id: string,
    params: { question: string; options: string[]; isAnonymous?: boolean; isMultiple?: boolean },
  ): Promise<ConversationMessageDto> {
    return apiClient.post<ConversationMessageDto>(`/conversations/${id}/polls`, params);
  },

  votePoll(
    id: string,
    pollId: string,
    optionIds: string[],
  ): Promise<ConversationMessageDto> {
    return apiClient.post<ConversationMessageDto>(
      `/conversations/${id}/polls/${pollId}/vote`,
      { optionIds },
    );
  },

  listThread(id: string, messageId: string): Promise<ConversationMessageDto[]> {
    return apiClient.get<ConversationMessageDto[]>(
      `/conversations/${id}/messages/${messageId}/thread`,
    );
  },

  sendThreadReply(
    id: string,
    messageId: string,
    content: string,
  ): Promise<ConversationMessageDto> {
    return apiClient.post<ConversationMessageDto>(
      `/conversations/${id}/messages/${messageId}/thread`,
      { content, idempotencyKey: createIdempotencyKey() },
    );
  },

  scheduleMessage(
    id: string,
    params: { content: string; scheduledFor?: string; isSilent?: boolean },
  ): Promise<ConversationMessageDto> {
    return apiClient.post<ConversationMessageDto>(`/conversations/${id}/scheduled`, {
      ...params,
      idempotencyKey: createIdempotencyKey(),
    });
  },

  aiSummary(id: string): Promise<ConversationAiSummaryDto> {
    return apiClient.post<ConversationAiSummaryDto>(`/conversations/${id}/ai-summary`);
  },

  // Presence (F099–F100)
  listPresence(): Promise<UserPresenceDto[]> {
    return apiClient.get<UserPresenceDto[]>('/presence');
  },

  updatePresence(status: PresenceStatus): Promise<UserPresenceDto> {
    return apiClient.post<UserPresenceDto>('/presence', { status });
  },

  // Notifications & Push (F183–F185, F272–F274)
  listNotifications(limit = 50): Promise<NotificationPageDto> {
    return apiClient.get<NotificationPageDto>('/notifications', { query: { limit } });
  },

  markNotificationRead(id: string): Promise<NotificationDto> {
    return apiClient.post<NotificationDto>(`/notifications/${id}/read`);
  },

  markAllNotificationsRead(): Promise<{ markedRead: number }> {
    return apiClient.post<{ markedRead: number }>('/notifications/read-all');
  },

  getPushPublicKey(): Promise<PushPublicKeyResponse> {
    return apiClient.get<PushPublicKeyResponse>('/push/public-key');
  },
};
