package org.supply.assistant.api

enum class AssistantRole {
    USER,
    ASSISTANT
}

enum class AssistantProviderType {
    LOCAL_OLLAMA,
    CHATGPT_OAUTH
}

enum class AssistantActionKind {
    CREATE_TASK,
    CREATE_PROJECT,
    CREATE_WAREHOUSE,
    CREATE_LOCATION,
    CREATE_RESERVATION,
    CREATE_RECEIPT,
    CREATE_ISSUE,
    CREATE_TRANSFER,
    CREATE_SUPPLIER_CLAIM,
    CREATE_DOCUMENT,
    CREATE_PRODUCTION_ORDER,
    APPROVAL_DECISION
}

data class AssistantAttachmentDto(
    val fileName: String,
    val mimeType: String? = null,
    val sizeBytes: Long = 0L
)

data class AssistantUploadDto(
    val fileName: String,
    val mimeType: String? = null,
    val base64Data: String
)

data class AssistantDraftSupplierDto(
    val name: String,
    val inn: String? = null,
    val kpp: String? = null,
    val existingSupplierId: Long? = null,
    val createIfMissing: Boolean = true
)

data class AssistantDraftLineDto(
    val code: String,
    val name: String,
    val unit: String = "шт",
    val quantity: String = "1",
    val unitPrice: String? = null,
    val existingNomenclatureId: Long? = null,
    val inStockQty: String? = null,
    val createIfMissing: Boolean = true
)

data class AssistantActionDto(
    val kind: AssistantActionKind,
    val label: String,
    val params: Map<String, String> = emptyMap()
)

data class AssistantDraftDto(
    val draftId: String,
    val title: String,
    val summary: String,
    val invoiceNumber: String? = null,
    val invoiceDate: String? = null,
    val supplier: AssistantDraftSupplierDto? = null,
    val lines: List<AssistantDraftLineDto> = emptyList(),
    val createDemand: Boolean = true,
    val demandNote: String? = null,
    val actions: List<AssistantActionDto> = emptyList(),
    val executed: Boolean = false,
    val executionSummary: String? = null
)

data class AssistantMessageDto(
    val role: AssistantRole,
    val content: String,
    val toolUsed: String? = null,
    val attachments: List<AssistantAttachmentDto> = emptyList(),
    val draft: AssistantDraftDto? = null,
    val navigationTarget: String? = null
)

data class AssistantChatRequestDto(
    val messages: List<AssistantMessageDto>,
    val attachments: List<AssistantUploadDto> = emptyList(),
    val conversationId: Long? = null,
    val screenContext: String? = null
)

data class AssistantChatResponseDto(
    val reply: String,
    val model: String,
    val toolUsed: String? = null,
    val draft: AssistantDraftDto? = null,
    val conversationId: Long? = null
)

data class AssistantConfirmDraftRequestDto(
    val draft: AssistantDraftDto,
    val idempotencyKey: String? = null,
    val conversationId: Long? = null
)

data class AssistantExecutionStepDto(
    val stepNo: Int,
    val stepKind: String,
    val label: String,
    val status: String,
    val entityType: String? = null,
    val entityId: String? = null,
    val message: String? = null
)

data class AssistantConfirmDraftResponseDto(
    val summary: String,
    val createdSupplierId: Long? = null,
    val createdNomenclatureCount: Int = 0,
    val createdDemandNumber: String? = null,
    val navigationTarget: String? = null,
    val executionId: Long? = null,
    val replayed: Boolean = false,
    val steps: List<AssistantExecutionStepDto> = emptyList()
)

data class AssistantConversationSummaryDto(
    val id: Long,
    val title: String,
    val updatedAt: String
)

data class AssistantConversationDetailDto(
    val id: Long,
    val title: String,
    val messages: List<AssistantMessageDto>
)

data class AssistantStatusDto(
    val available: Boolean,
    val model: String,
    val reason: String? = null,
    val provider: AssistantProviderType = AssistantProviderType.LOCAL_OLLAMA
)

data class AssistantSettingsDto(
    val enabled: Boolean = true,
    val provider: AssistantProviderType = AssistantProviderType.LOCAL_OLLAMA,
    val baseUrl: String = "http://127.0.0.1:18080",
    val model: String = "qwen4-35b-a3b-ud-iq4_xs",
    val timeoutSeconds: Long = 120L,
    val oauthBaseUrl: String = "https://chatgpt.com/backend-api/codex",
    val oauthAuthUrl: String = "https://auth.openai.com/oauth/authorize",
    val oauthTokenUrl: String = "https://auth.openai.com/oauth/token",
    val oauthClientId: String? = "app_EMoamEEZ73f0CkXaXp7hrann",
    val oauthRedirectUri: String = "http://localhost:1455/auth/callback",
    val oauthModel: String = "gpt-5.1-codex-mini",
    val oauthConnected: Boolean = false,
    val version: Long = 0L
)

data class AssistantModelsResponseDto(
    val models: List<String>,
    val provider: AssistantProviderType = AssistantProviderType.LOCAL_OLLAMA
)

data class UpdateAssistantSettingsRequest(
    val enabled: Boolean? = null,
    val provider: AssistantProviderType? = null,
    val baseUrl: String? = null,
    val model: String? = null,
    val timeoutSeconds: Long? = null,
    val oauthBaseUrl: String? = null,
    val oauthAuthUrl: String? = null,
    val oauthTokenUrl: String? = null,
    val oauthClientId: String? = null,
    val oauthRedirectUri: String? = null,
    val oauthModel: String? = null,
    val version: Long? = null
)

data class AssistantOAuthStartResponseDto(
    val authorizeUrl: String,
    val state: String
)

data class AssistantOAuthExchangeRequestDto(
    val code: String,
    val state: String? = null
)

data class AssistantDeviceCodeStartResponseDto(
    val userCode: String,
    val verificationUrl: String,
    val deviceAuthId: String,
    val intervalSeconds: Int = 5
)

data class AssistantDeviceCodePollRequestDto(
    val deviceAuthId: String,
    val userCode: String
)

data class AssistantDeviceCodePollResponseDto(
    val status: String,
    val message: String? = null,
    val settings: AssistantSettingsDto? = null
)
