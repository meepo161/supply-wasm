import { apiClient, createIdempotencyKey } from '../../api/client';
import type {
  AssistantChatRequestDto,
  AssistantChatResponseDto,
  AssistantConfirmDraftRequestDto,
  AssistantConfirmDraftResponseDto,
  AssistantConversationDetailDto,
  AssistantConversationSummaryDto,
  AssistantDeviceCodePollRequestDto,
  AssistantDeviceCodePollResponseDto,
  AssistantDeviceCodeStartResponseDto,
  AssistantModelsResponseDto,
  AssistantOAuthExchangeRequestDto,
  AssistantOAuthStartResponseDto,
  AssistantSettingsDto,
  AssistantStatusDto,
  UpdateAssistantSettingsRequest,
} from './assistantTypes';

export const assistantApi = {
  // F018
  getStatus(signal?: AbortSignal): Promise<AssistantStatusDto> {
    return apiClient.get<AssistantStatusDto>('/assistant/status', { signal });
  },

  // F019
  listModels(signal?: AbortSignal): Promise<AssistantModelsResponseDto> {
    return apiClient.get<AssistantModelsResponseDto>('/assistant/models', { signal });
  },

  // F020
  getSettings(signal?: AbortSignal): Promise<AssistantSettingsDto> {
    return apiClient.get<AssistantSettingsDto>('/assistant/settings', { signal });
  },

  // F021
  updateSettings(request: UpdateAssistantSettingsRequest): Promise<AssistantSettingsDto> {
    return apiClient.put<AssistantSettingsDto>('/assistant/settings', request);
  },

  // F022
  startDeviceOAuth(): Promise<AssistantDeviceCodeStartResponseDto> {
    return apiClient.post<AssistantDeviceCodeStartResponseDto>('/assistant/oauth/device/start');
  },

  // F023
  pollDeviceOAuth(request: AssistantDeviceCodePollRequestDto): Promise<AssistantDeviceCodePollResponseDto> {
    return apiClient.post<AssistantDeviceCodePollResponseDto>('/assistant/oauth/device/poll', request);
  },

  // F024
  startOAuth(): Promise<AssistantOAuthStartResponseDto> {
    return apiClient.post<AssistantOAuthStartResponseDto>('/assistant/oauth/start');
  },

  // F025
  exchangeOAuth(request: AssistantOAuthExchangeRequestDto): Promise<AssistantSettingsDto> {
    return apiClient.post<AssistantSettingsDto>('/assistant/oauth/exchange', request);
  },

  // F026
  disconnectOAuth(): Promise<AssistantSettingsDto> {
    return apiClient.post<AssistantSettingsDto>('/assistant/oauth/disconnect');
  },

  // F027
  listConversations(signal?: AbortSignal): Promise<AssistantConversationSummaryDto[]> {
    return apiClient.get<AssistantConversationSummaryDto[]>('/assistant/conversations', { signal });
  },

  // F028
  getConversation(id: number, signal?: AbortSignal): Promise<AssistantConversationDetailDto> {
    return apiClient.get<AssistantConversationDetailDto>(`/assistant/conversations/${id}`, { signal });
  },

  // F029
  deleteConversation(id: number): Promise<{ deleted: boolean }> {
    return apiClient.delete<{ deleted: boolean }>(`/assistant/conversations/${id}`);
  },

  // F030
  chat(request: AssistantChatRequestDto): Promise<AssistantChatResponseDto> {
    return apiClient.post<AssistantChatResponseDto>('/assistant/chat', request);
  },

  // F031
  confirmDraft(
    request: AssistantConfirmDraftRequestDto,
    idempotencyKey?: string,
  ): Promise<AssistantConfirmDraftResponseDto> {
    return apiClient.post<AssistantConfirmDraftResponseDto>('/assistant/confirm-draft', request, {
      idempotencyKey: idempotencyKey ?? createIdempotencyKey(),
    });
  },
};
