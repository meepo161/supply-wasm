package org.supply.assistant.internal

import jakarta.servlet.http.HttpServletRequest
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.assistant.api.AssistantChatRequestDto
import org.supply.assistant.api.AssistantChatResponseDto
import org.supply.assistant.api.AssistantConfirmDraftRequestDto
import org.supply.assistant.api.AssistantConfirmDraftResponseDto
import org.supply.assistant.api.AssistantConversationDetailDto
import org.supply.assistant.api.AssistantConversationSummaryDto
import org.supply.assistant.api.AssistantDeviceCodePollRequestDto
import org.supply.assistant.api.AssistantDeviceCodePollResponseDto
import org.supply.assistant.api.AssistantDeviceCodeStartResponseDto
import org.supply.assistant.api.AssistantModelsResponseDto
import org.supply.assistant.api.AssistantOAuthExchangeRequestDto
import org.supply.assistant.api.AssistantOAuthStartResponseDto
import org.supply.assistant.api.AssistantSettingsDto
import org.supply.assistant.api.AssistantStatusDto
import org.supply.assistant.api.UpdateAssistantSettingsRequest
import org.supply.config.TraceIdFilter
import org.supply.platform.api.ApiResponse
import org.supply.platform.security.PermissionGuard

@RestController
@RequestMapping("/api/v1/assistant")
class AssistantController(
    private val service: AssistantService,
    private val permissionGuard: PermissionGuard
) {

    // F017
    @GetMapping("/oauth/callback")
    fun oauthCallback(
        @RequestParam(required = false) code: String?,
        @RequestParam(required = false) state: String?,
        @RequestParam(required = false) error: String?,
        request: HttpServletRequest
    ): ApiResponse<AssistantSettingsDto> {
        val actor = permissionGuard.currentSubject()
        val data = service.exchangeOAuthCode(
            actor = actor,
            request = AssistantOAuthExchangeRequestDto(code = code.orEmpty(), state = state),
            traceId = traceId(request),
            errorParam = error
        )
        return ApiResponse(data = data)
    }

    // F018
    @GetMapping("/status")
    fun status(): ApiResponse<AssistantStatusDto> {
        permissionGuard.currentSubject()
        return ApiResponse(data = service.status())
    }

    // F019
    @GetMapping("/models")
    fun models(): ApiResponse<AssistantModelsResponseDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = service.listModels(actor))
    }

    // F020
    @GetMapping("/settings")
    fun getSettings(): ApiResponse<AssistantSettingsDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = service.getSettings(actor))
    }

    // F021
    @PutMapping("/settings")
    fun updateSettings(
        @RequestBody body: UpdateAssistantSettingsRequest,
        request: HttpServletRequest
    ): ApiResponse<AssistantSettingsDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = service.updateSettings(actor, body, traceId(request)))
    }

    // F022
    @PostMapping("/oauth/device/start")
    fun startDeviceOAuth(request: HttpServletRequest): ApiResponse<AssistantDeviceCodeStartResponseDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = service.startDeviceCodeOAuth(actor, traceId(request)))
    }

    // F023
    @PostMapping("/oauth/device/poll")
    fun pollDeviceOAuth(
        @RequestBody body: AssistantDeviceCodePollRequestDto,
        request: HttpServletRequest
    ): ApiResponse<AssistantDeviceCodePollResponseDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = service.pollDeviceCodeOAuth(actor, body, traceId(request)))
    }

    // F024
    @PostMapping("/oauth/start")
    fun startOAuth(request: HttpServletRequest): ApiResponse<AssistantOAuthStartResponseDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = service.startOAuth(actor, traceId(request)))
    }

    // F025
    @PostMapping("/oauth/exchange")
    fun exchangeOAuth(
        @RequestBody body: AssistantOAuthExchangeRequestDto,
        request: HttpServletRequest
    ): ApiResponse<AssistantSettingsDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = service.exchangeOAuthCode(actor, body, traceId(request)))
    }

    // F026
    @PostMapping("/oauth/disconnect")
    fun disconnectOAuth(request: HttpServletRequest): ApiResponse<AssistantSettingsDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = service.disconnectOAuth(actor, traceId(request)))
    }

    // F027
    @GetMapping("/conversations")
    fun listConversations(): ApiResponse<List<AssistantConversationSummaryDto>> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = service.listConversations(actor))
    }

    // F028
    @GetMapping("/conversations/{id}")
    fun getConversation(@PathVariable id: Long): ApiResponse<AssistantConversationDetailDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = service.getConversation(actor, id))
    }

    // F029
    @DeleteMapping("/conversations/{id}")
    fun deleteConversation(
        @PathVariable id: Long,
        request: HttpServletRequest
    ): ApiResponse<Map<String, Boolean>> {
        val actor = permissionGuard.currentSubject()
        service.deleteConversation(actor, id, traceId(request))
        return ApiResponse(data = mapOf("deleted" to true))
    }

    // F030
    @PostMapping("/chat")
    fun chat(@RequestBody body: AssistantChatRequestDto): ApiResponse<AssistantChatResponseDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = service.chat(actor, body))
    }

    // F031
    @PostMapping("/confirm-draft")
    fun confirmDraft(
        @RequestBody body: AssistantConfirmDraftRequestDto,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?,
        request: HttpServletRequest
    ): ApiResponse<AssistantConfirmDraftResponseDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = service.confirmDraft(
                actor = actor,
                request = body,
                headerIdempotencyKey = idempotencyKey,
                traceId = traceId(request)
            )
        )
    }

    private fun traceId(request: HttpServletRequest): String =
        org.supply.platform.error.GlobalExceptionHandler.currentTraceId(request)
}
