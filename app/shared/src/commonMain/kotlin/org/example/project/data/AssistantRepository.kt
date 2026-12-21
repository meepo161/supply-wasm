package org.example.project.data

import org.example.project.dto.AssistantChatRequestDto
import org.example.project.dto.AssistantChatResponseDto
import org.example.project.dto.AssistantConfirmDraftRequestDto
import org.example.project.dto.AssistantConfirmDraftResponseDto
import org.example.project.dto.AssistantConversationDetailDto
import org.example.project.dto.AssistantConversationSummaryDto
import org.example.project.dto.AssistantDeviceCodePollRequestDto
import org.example.project.dto.AssistantDeviceCodePollResponseDto
import org.example.project.dto.AssistantDeviceCodeStartResponseDto
import org.example.project.dto.AssistantModelsResponseDto
import org.example.project.dto.AssistantOAuthExchangeRequestDto
import org.example.project.dto.AssistantOAuthStartResponseDto
import org.example.project.dto.AssistantSettingsDto
import org.example.project.dto.AssistantStatusDto
import org.example.project.dto.UpdateAssistantSettingsRequest

interface AssistantRepository {
    suspend fun status(): ApiResult<AssistantStatusDto>
    suspend fun listModels(): ApiResult<AssistantModelsResponseDto>
    suspend fun getSettings(): ApiResult<AssistantSettingsDto>
    suspend fun updateSettings(request: UpdateAssistantSettingsRequest): ApiResult<AssistantSettingsDto>
    suspend fun startDeviceCodeOAuth(): ApiResult<AssistantDeviceCodeStartResponseDto>
    suspend fun pollDeviceCodeOAuth(request: AssistantDeviceCodePollRequestDto): ApiResult<AssistantDeviceCodePollResponseDto>
    suspend fun startOAuth(): ApiResult<AssistantOAuthStartResponseDto>
    suspend fun exchangeOAuthCode(request: AssistantOAuthExchangeRequestDto): ApiResult<AssistantSettingsDto>
    suspend fun disconnectOAuth(): ApiResult<AssistantSettingsDto>
    suspend fun listConversations(): ApiResult<List<AssistantConversationSummaryDto>>
    suspend fun getConversation(id: Long): ApiResult<AssistantConversationDetailDto>
    suspend fun deleteConversation(id: Long): ApiResult<Unit>
    suspend fun chat(request: AssistantChatRequestDto): ApiResult<AssistantChatResponseDto>
    suspend fun confirmDraft(request: AssistantConfirmDraftRequestDto): ApiResult<AssistantConfirmDraftResponseDto>
}
