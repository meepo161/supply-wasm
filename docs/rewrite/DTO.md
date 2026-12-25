# Словарь текущих типов core

Сигнатуры полей. ? допускает null, после = указано значение по умолчанию. Служебные типы требуют сверки с обработчиком.

## [AnalyticsDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/AnalyticsDtos.kt#L1)

```kotlin
@Serializable
data class DocumentTemplateDto(
    val id: Long,
    val code: String,
    val name: String,
    val docType: String,
    val confidentiality: String = "INTERNAL",
    val description: String? = null,
    val active: Boolean = true)
@Serializable
data class CreateDocumentTemplateRequest(
    val code: String,
    val name: String,
    val docType: String,
    val confidentiality: String = "INTERNAL",
    val description: String? = null)
@Serializable
enum class CalendarEventKind {
    TASK_DUE,
    PROJECT_DEADLINE,
    MILESTONE}
@Serializable
data class CalendarEventDto(
    val kind: CalendarEventKind,
    val entityId: Long,
    val number: String,
    val title: String,
    val date: String,
    val status: String)
@Serializable
data class AnalyticsSummaryDto(
    val totalTasks: Int = 0,
    val openTasks: Int = 0,
    val overdueTasks: Int = 0,
    val totalProjects: Int = 0,
    val activeProjects: Int = 0,
    val totalDemands: Int = 0,
    val pendingDemands: Int = 0,
    val totalPurchaseOrders: Int = 0,
    val activeProductionOrders: Int = 0,
    val lowStockCount: Int = 0)
```

## [ApiDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/ApiDtos.kt#L1)

```kotlin
@Serializable
data class ApiError(
    val code: String,
    val message: String,
    val details: Map<String, String>? = null)
@Serializable
data class ApiResponse<T>(
    val success: Boolean,
    val data: T? = null,
    val error: ApiError? = null)
```

## [ApprovalDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/ApprovalDtos.kt#L1)

```kotlin
@Serializable
enum class ApprovalDecisionPolicy {
    ALL,
    ANY}
@Serializable
enum class ApprovalDecision {
    APPROVE,
    REJECT,
    RETURN}
@Serializable
enum class ApprovalAssigneeType {
    USER,
    ROLE}
@Serializable
enum class ApprovalRouteStatus {
    ACTIVE,
    COMPLETED,
    REJECTED,
    RETURNED,
    CANCELLED}
@Serializable
enum class ApprovalStageStatus {
    PENDING,
    ACTIVE,
    APPROVED,
    REJECTED,
    RETURNED,
    CANCELLED}
@Serializable
data class ApprovalAssigneeInput(
    val type: ApprovalAssigneeType,
    val userId: Long? = null,
    val roleId: Long? = null)
@Serializable
data class ApprovalStageInput(
    val stageNo: Int,
    val name: String,
    val decisionPolicy: ApprovalDecisionPolicy? = null,
    val assignees: List<ApprovalAssigneeInput> = emptyList())
@Serializable
data class CreateApprovalTemplateRequest(
    val code: String,
    val name: String,
    val targetType: String,
    val stages: List<ApprovalStageInput> = emptyList())
@Serializable
data class ApprovalAssigneeDto(
    val id: Long,
    val type: ApprovalAssigneeType,
    val userId: Long? = null,
    val userFullName: String? = null,
    val roleId: Long? = null,
    val roleName: String? = null)
@Serializable
data class ApprovalTemplateStageDto(
    val id: Long,
    val stageNo: Int,
    val name: String,
    val decisionPolicy: ApprovalDecisionPolicy,
    val assignees: List<ApprovalAssigneeDto> = emptyList())
@Serializable
data class ApprovalTemplateDto(
    val id: Long,
    val code: String,
    val name: String,
    val targetType: String,
    val active: Boolean = true,
    val stages: List<ApprovalTemplateStageDto> = emptyList(),
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0)
@Serializable
data class StartApprovalRouteRequest(
    val templateId: Long,
    val targetType: String,
    val targetId: Long,
    val idempotencyKey: String? = null)
@Serializable
data class ApprovalStageDto(
    val id: Long,
    val stageNo: Int,
    val name: String,
    val decisionPolicy: ApprovalDecisionPolicy,
    val status: ApprovalStageStatus,
    val assignees: List<ApprovalAssigneeDto> = emptyList(),
    val startedAt: String? = null,
    val completedAt: String? = null)
@Serializable
data class ApprovalDecisionDto(
    val id: Long,
    val stageId: Long,
    val stageNo: Int,
    val decidedBy: Long,
    val decidedByFullName: String? = null,
    val decision: ApprovalDecision,
    val comment: String? = null,
    val createdAt: String? = null)
@Serializable
data class ApprovalRouteDto(
    val id: Long,
    val templateId: Long,
    val targetType: String,
    val targetId: Long,
    val targetVersion: Long,
    val status: ApprovalRouteStatus,
    val currentStageNo: Int,
    val stages: List<ApprovalStageDto> = emptyList(),
    val decisions: List<ApprovalDecisionDto> = emptyList(),
    val startedBy: Long,
    val startedAt: String? = null,
    val completedAt: String? = null,
    val version: Long = 0)
@Serializable
data class SubmitApprovalDecisionRequest(
    val decision: ApprovalDecision,
    val comment: String? = null)
@Serializable
data class CancelApprovalRouteRequest(
    val reason: String)
@Serializable
data class AddApprovalAssigneeRequest(
    val type: ApprovalAssigneeType,
    val userId: Long? = null,
    val roleId: Long? = null)
```

## [AssistantDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/AssistantDtos.kt#L1)

```kotlin
@Serializable
enum class AssistantRole {
    USER,
    ASSISTANT}
@Serializable
data class AssistantAttachmentDto(
    val fileName: String,
    val mimeType: String? = null,
    val sizeBytes: Long = 0L)
@Serializable
data class AssistantUploadDto(
    val fileName: String,
    val mimeType: String? = null,
    val base64Data: String)
@Serializable
data class AssistantDraftSupplierDto(
    val name: String,
    val inn: String? = null,
    val kpp: String? = null,
    val existingSupplierId: Long? = null,
    val createIfMissing: Boolean = true)
@Serializable
data class AssistantDraftLineDto(
    val code: String,
    val name: String,
    val unit: String = "шт",
    val quantity: String = "1",
    val unitPrice: String? = null,
    val existingNomenclatureId: Long? = null,
    val inStockQty: String? = null,
    val createIfMissing: Boolean = true)
@Serializable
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
    APPROVAL_DECISION}
@Serializable
data class AssistantActionDto(
    val kind: AssistantActionKind,
    val label: String,
    val params: Map<String, String> = emptyMap())
@Serializable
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
    val executionSummary: String? = null)
@Serializable
data class AssistantMessageDto(
    val role: AssistantRole,
    val content: String,
    val toolUsed: String? = null,
    val attachments: List<AssistantAttachmentDto> = emptyList(),
    val draft: AssistantDraftDto? = null,
    val navigationTarget: String? = null)
@Serializable
data class AssistantChatRequestDto(
    val messages: List<AssistantMessageDto>,
    val attachments: List<AssistantUploadDto> = emptyList(),
    val conversationId: Long? = null,
    val screenContext: String? = null)
@Serializable
data class AssistantChatResponseDto(
    val reply: String,
    val model: String,
    val toolUsed: String? = null,
    val draft: AssistantDraftDto? = null,
    val conversationId: Long? = null)
@Serializable
data class AssistantConfirmDraftRequestDto(
    val draft: AssistantDraftDto,
    val idempotencyKey: String? = null,
    val conversationId: Long? = null)
@Serializable
data class AssistantConversationSummaryDto(
    val id: Long,
    val title: String,
    val updatedAt: String)
@Serializable
data class AssistantConversationDetailDto(
    val id: Long,
    val title: String,
    val messages: List<AssistantMessageDto>)
@Serializable
data class AssistantConfirmDraftResponseDto(
    val summary: String,
    val createdSupplierId: Long? = null,
    val createdNomenclatureCount: Int = 0,
    val createdDemandNumber: String? = null,
    val navigationTarget: String? = null)
@Serializable
data class AssistantStatusDto(
    val available: Boolean,
    val model: String,
    val reason: String? = null,
    val provider: AssistantProviderType = AssistantProviderType.LOCAL_OLLAMA)
@Serializable
enum class AssistantProviderType {
    LOCAL_OLLAMA,
    CHATGPT_OAUTH}
@Serializable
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
    val oauthConnected: Boolean = false)
@Serializable
data class AssistantModelsResponseDto(
    val models: List<String>,
    val provider: AssistantProviderType = AssistantProviderType.LOCAL_OLLAMA)
@Serializable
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
    val oauthModel: String? = null)
@Serializable
data class AssistantOAuthStartResponseDto(
    val authorizeUrl: String,
    val state: String)
@Serializable
data class AssistantOAuthExchangeRequestDto(
    val code: String,
    val state: String? = null)
@Serializable
data class AssistantDeviceCodeStartResponseDto(
    val userCode: String,
    val verificationUrl: String,
    val deviceAuthId: String,
    val intervalSeconds: Int = 5)
@Serializable
data class AssistantDeviceCodePollRequestDto(
    val deviceAuthId: String,
    val userCode: String)
@Serializable
data class AssistantDeviceCodePollResponseDto(
    val status: String,
    val message: String? = null,
    val settings: AssistantSettingsDto? = null)
```

## [AttachmentDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/AttachmentDtos.kt#L1)

```kotlin
@Serializable
enum class AttachmentEntityType {
    TASK,
    PROJECT,
    NOMENCLATURE,
    CONTRACT_REPORT}
@Serializable
data class AttachmentDto(
    val id: Long,
    val entityType: AttachmentEntityType,
    val entityId: Long,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String?,
    val sha256: String?,
    val uploadedBy: Long,
    val uploadedByName: String?,
    val uploadedAt: String)
```

## [AuditDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/AuditDtos.kt#L1)

```kotlin
@Serializable
data class AuditLogEntryDto(
    val id: Long,
    val userId: Long? = null,
    val userName: String? = null,
    val action: String,
    val entityType: String,
    val entityId: Long,
    val payloadJson: String = "{}",
    val createdAt: String)
@Serializable
data class HealthDto(
    val status: String,
    val database: String,
    val timestamp: String)
```

## [AuthDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/AuthDtos.kt#L1)

```kotlin
@Serializable
data class LoginRequest(
    val login: String,
    val password: String,
    val rememberMe: Boolean = false)
@Serializable
data class LoginResponse(
    val user: UserDto)
@Serializable
data class MeResponse(
    val user: UserDto)
@Serializable
data class BootstrapRequest(
    val login: String,
    val password: String,
    val fullName: String)
@Serializable
data class BootstrapStatusDto(
    val required: Boolean)
@Serializable
data class ChangePasswordRequest(
    val currentPassword: String,
    val newPassword: String)
```

## [BomDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/BomDtos.kt#L1)

```kotlin
@Serializable
enum class ProductModelStatus {
    DEVELOPMENT,
    PILOT_PRODUCTION,
    SERIAL_PRODUCTION,
    DISCONTINUED}
@Serializable
enum class BomRevisionStatus {
    DRAFT,
    APPROVED,
    ACTIVE,
    REPLACED,
    CANCELLED}
@Serializable
data class ProductModelDto(
    val id: Long,
    val code: String,
    val name: String,
    val description: String? = null,
    val status: ProductModelStatus = ProductModelStatus.DEVELOPMENT,
    val designerId: Long? = null,
    val technologistId: Long? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0)
@Serializable
data class CreateProductModelRequest(
    val code: String,
    val name: String,
    val description: String? = null,
    val status: ProductModelStatus? = null,
    val designerId: Long? = null,
    val technologistId: Long? = null)
@Serializable
data class UpdateProductModelRequest(
    val name: String? = null,
    val description: String? = null,
    val status: ProductModelStatus? = null,
    val designerId: Long? = null,
    val technologistId: Long? = null,
    val version: Long)
@Serializable
data class BomRevisionDto(
    val id: Long,
    val productModelId: Long,
    val revisionNumber: String,
    val status: BomRevisionStatus = BomRevisionStatus.DRAFT,
    val changeReason: String? = null,
    val approvedBy: Long? = null,
    val approvedAt: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0)
@Serializable
data class BomRevisionSummaryDto(
    val id: Long,
    val revisionNumber: String,
    val status: BomRevisionStatus = BomRevisionStatus.DRAFT,
    val approvedBy: Long? = null,
    val approvedAt: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0)
@Serializable
data class CreateBomRevisionRequest(
    val revisionNumber: String,
    val changeReason: String? = null)
@Serializable
data class CopyBomRevisionRequest(
    val revisionNumber: String,
    val reason: String)
@Serializable
data class ApproveBomRevisionRequest(
    val version: Long)
@Serializable
data class TransitionBomRevisionRequest(
    val version: Long)
@Serializable
data class BomLineDto(
    val id: Long,
    val revisionId: Long,
    val parentLineId: Long? = null,
    val parentNomenclatureId: Long,
    val childNomenclatureId: Long,
    val quantity: String,
    val unit: String,
    val position: String? = null,
    val level: Int = 1,
    val mandatory: Boolean = true,
    val substituteOfLineId: Long? = null,
    val consumptionRate: String? = null,
    val lossPct: String = "0",
    val createdAt: String? = null,
    val createdBy: Long)
@Serializable
data class CreateBomLineRequest(
    val parentLineId: Long? = null,
    val parentNomenclatureId: Long,
    val childNomenclatureId: Long,
    val quantity: String,
    val unit: String,
    val position: String? = null,
    val level: Int? = null,
    val mandatory: Boolean? = null,
    val substituteOfLineId: Long? = null,
    val consumptionRate: String? = null,
    val lossPct: String? = null)
@Serializable
data class UpdateBomLineRequest(
    val quantity: String? = null,
    val unit: String? = null,
    val position: String? = null,
    val level: Int? = null,
    val mandatory: Boolean? = null,
    val consumptionRate: String? = null,
    val lossPct: String? = null)
@Serializable
data class BomExplodeRequest(
    val releaseQuantity: String,
    val warehouseId: Long? = null)
@Serializable
data class BomExplodeLineDto(
    val id: Long,
    val lineId: Long,
    val parentLineId: Long? = null,
    val level: Int,
    val nomenclatureId: Long,
    val code: String,
    val name: String,
    val unit: String,
    val quantityPerParent: String,
    val parentQuantity: String,
    val requiredQuantity: String,
    val consumptionRate: String? = null,
    val lossPct: String = "0")
@Serializable
data class BomMaterialSummaryDto(
    val nomenclatureId: Long,
    val code: String,
    val name: String,
    val unit: String,
    val totalRequired: String,
    val stockAvailable: String,
    val stockReserved: String,
    val expectedReceipt: String,
    val deficit: String,
    val recommendedPurchase: String)
@Serializable
data class BomExplodeReportDto(
    val revisionId: Long,
    val revisionNumber: String,
    val productModelId: Long,
    val releaseQuantity: String,
    val lines: List<BomExplodeLineDto> = emptyList(),
    val summary: List<BomMaterialSummaryDto> = emptyList())
@Serializable
enum class BomDiffKind {
    ADDED,
    REMOVED,
    CHANGED,
    UNCHANGED}
@Serializable
data class BomRevisionDiffLineDto(
    val kind: BomDiffKind,
    val childNomenclatureId: Long,
    val code: String,
    val name: String,
    val unit: String,
    val leftQuantity: String? = null,
    val rightQuantity: String? = null,
    val leftPosition: String? = null,
    val rightPosition: String? = null)
@Serializable
data class BomRevisionDiffDto(
    val leftRevisionId: Long,
    val leftRevisionNumber: String,
    val rightRevisionId: Long,
    val rightRevisionNumber: String,
    val items: List<BomRevisionDiffLineDto> = emptyList())
@Serializable
data class BomWhereUsedItemDto(
    val productModelId: Long,
    val modelCode: String,
    val modelName: String,
    val revisionId: Long,
    val revisionNumber: String,
    val revisionStatus: BomRevisionStatus,
    val lineId: Long,
    val quantity: String,
    val unit: String,
    val level: Int,
    val position: String? = null)
```

## [ChatDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/ChatDtos.kt#L1)

```kotlin
@Serializable
enum class ChatMessageType {
    USER,
    SYSTEM}
@Serializable
data class ChatAuthorDto(
    val userId: Long,
    val fullName: String)
@Serializable
data class ReplyPreviewDto(
    val id: Long,
    val author: ChatAuthorDto? = null,
    val contentPreview: String)
@Serializable
data class ReactionSummaryDto(
    val emoji: String,
    val count: Int,
    val reactedByMe: Boolean,
    val reactedBy: List<ChatAuthorDto> = emptyList())
@Serializable
data class ChatMessageDto(
    val id: Long,
    val taskId: Long,
    val author: ChatAuthorDto?,
    val type: ChatMessageType,
    val content: String,
    val createdAt: String,
    val attachments: List<AttachmentDto> = emptyList(),
    val replyTo: ReplyPreviewDto? = null,
    val reactions: List<ReactionSummaryDto> = emptyList(),
    val mentionedUserIds: List<Long> = emptyList(),
    val readByCount: Int = 0,
    val readBy: List<ChatAuthorDto> = emptyList(),
    val editedAt: String? = null,
    val revokedAt: String? = null,
    val source: MessageSourceDto? = null,
    val version: Long = 0)
@Serializable
data class ChatMessagePageDto(
    val messages: List<ChatMessageDto>,
    val nextAfter: Long? = null,
    val nextBefore: Long? = null,
    val hasMore: Boolean = false)
@Serializable
data class SendChatMessageRequest(
    val content: String,
    val idempotencyKey: String,
    val replyToMessageId: Long? = null)
@Serializable
data class RevokeMessageRequest(
    val version: Long? = null)
@Serializable
data class AddSystemEventRequest(
    val content: String)
```

## [ContractScheduleDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/ContractScheduleDtos.kt#L1)

```kotlin
@Serializable
enum class ContractStatus { ON_TRACK, SOON, OVERDUE, CLOSED }
@Serializable
enum class ContractAction { REPORT, REOPEN, MOVE }
@Serializable
data class ContractSettings(
    val number: String,
    val leadId: Long,
    val start: String,
    val due: String,
    val percentages: List<Int> = contractNorms,
    val warningDays: Int = DEFAULT_CONTRACT_WARNING,
    val automatic: Boolean = false,
    val comment: String = "",
    val version: Long? = null,
    val reason: String = "")
@Serializable
data class ContractCommand(
    val version: Long,
    val action: ContractAction,
    val note: String = "",
    val date: String? = null)
@Serializable
data class ContractPointDto(
    val id: Long,
    val position: Int,
    val name: String,
    val planned: String,
    val actual: String?,
    val author: String?,
    val note: String?,
    val automatic: Boolean,
    val files: Int)
@Serializable
data class ContractHistoryDto(
    val position: Int?,
    val action: String,
    val author: String,
    val at: String,
    val previous: String?,
    val date: String?,
    val note: String)
@Serializable
data class ContractFactsDto(
    val demands: Int, val covered: Int,
    val orders: Int, val completed: Int,
    val plannedUnits: Int, val shipped: Int)
@Serializable
data class ContractScheduleDto(
    val projectId: Long,
    val projectName: String,
    val customer: String?,
    val lead: String,
    val settings: ContractSettings,
    val version: Long,
    val canManage: Boolean,
    val canReport: Boolean,
    val status: ContractStatus,
    val next: Int?,
    val points: List<ContractPointDto>,
    val facts: ContractFactsDto,
    val history: List<ContractHistoryDto> = emptyList(),
    val weekStart: String = "",
    val weekEnd: String = "",
    val reportsThisWeek: Int = 0,
    val pendingThisWeek: Int = 0)
```

## [ConversationDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/ConversationDtos.kt#L1)

```kotlin
@Serializable
enum class ConversationKind {
    DIRECT,
    GROUP,
    PROJECT,
    TASK,
    CHANNEL}
@Serializable
enum class UserPresenceStatus {
    ONLINE,
    AWAY,
    DND,
    OFFLINE}
@Serializable
data class UserPresenceDto(
    val userId: Long,
    val status: UserPresenceStatus = UserPresenceStatus.ONLINE,
    val lastSeenAt: String? = null)
@Serializable
data class UpdatePresenceRequest(
    val status: UserPresenceStatus)
@Serializable
data class PollOptionDto(
    val id: Long,
    val label: String,
    val votesCount: Int = 0,
    val votedByMe: Boolean = false)
@Serializable
data class ConversationPollDto(
    val id: Long,
    val messageId: Long,
    val question: String,
    val isAnonymous: Boolean = false,
    val isMultiple: Boolean = false,
    val closed: Boolean = false,
    val totalVotes: Int = 0,
    val options: List<PollOptionDto> = emptyList())
@Serializable
data class CreatePollRequest(
    val question: String,
    val options: List<String>,
    val isAnonymous: Boolean = false,
    val isMultiple: Boolean = false)
@Serializable
data class VotePollRequest(
    val optionIds: List<Long>)
@Serializable
data class PinnedMessageDto(
    val messageId: Long,
    val contentPreview: String,
    val authorName: String? = null,
    val pinnedAt: String)
@Serializable
data class UpdateConversationRequest(
    val title: String? = null,
    val description: String? = null)
@Serializable
data class UpdateConversationMembersRequest(
    val addMemberIds: List<Long> = emptyList(),
    val removeMemberIds: List<Long> = emptyList())
@Serializable
data class ConversationAiSummaryDto(
    val summary: String,
    val actionItems: List<String> = emptyList(),
    val messageCount: Int = 0)
@Serializable
data class ScheduledMessageRequest(
    val content: String,
    val scheduledAt: String? = null,
    val isSilent: Boolean = false,
    val replyToMessageId: Long? = null,
    val threadRootId: Long? = null,
    val idempotencyKey: String)
@Serializable
data class ConversationMemberDto(
    val userId: Long,
    val fullName: String)
@Serializable
data class ConversationDto(
    val id: Long,
    val kind: ConversationKind,
    val title: String? = null,
    val projectId: Long? = null,
    val taskId: Long? = null,
    val canWrite: Boolean = true,
    val isSavedMessages: Boolean = false,
    val description: String? = null,
    val members: List<ConversationMemberDto> = emptyList(),
    val pinnedMessages: List<PinnedMessageDto> = emptyList())
@Serializable
data class ConversationMessageDto(
    val id: Long,
    val conversationId: Long,
    val author: ChatAuthorDto? = null,
    val type: ChatMessageType = ChatMessageType.USER,
    val content: String,
    val createdAt: String,
    val attachments: List<AttachmentDto> = emptyList(),
    val replyTo: ReplyPreviewDto? = null,
    val reactions: List<ReactionSummaryDto> = emptyList(),
    val mentionedUserIds: List<Long> = emptyList(),
    val readByCount: Int = 0,
    val readBy: List<ChatAuthorDto> = emptyList(),
    val editedAt: String? = null,
    val revokedAt: String? = null,
    val source: MessageSourceDto? = null,
    val version: Long = 0,
    val threadRootId: Long? = null,
    val threadReplyCount: Int = 0,
    val isSilent: Boolean = false,
    val scheduledAt: String? = null,
    val delivered: Boolean = true,
    val poll: ConversationPollDto? = null,
    val isPinned: Boolean = false)
@Serializable
data class MessageSourceDto(
    val kind: ConversationKind,
    val messageId: Long,
    val author: ChatAuthorDto? = null,
    val createdAt: String? = null)
@Serializable
data class EditMessageRequest(
    val content: String,
    val version: Long? = null)
@Serializable
data class ForwardMessageRequest(
    val targetKind: ConversationKind,
    val targetId: Long,
    val idempotencyKey: String)
@Serializable
data class ConversationListItemDto(
    val kind: ConversationKind,
    val id: Long,
    val title: String? = null,
    val projectId: Long? = null,
    val taskId: Long? = null,
    val canWrite: Boolean = true,
    val isSavedMessages: Boolean = false,
    val members: List<ConversationMemberDto> = emptyList(),
    val lastMessagePreview: String? = null,
    val lastMessageAuthor: ChatAuthorDto? = null,
    val lastMessageAt: String? = null,
    val unreadCount: Int = 0,
    val mentionCount: Int = 0,
    val isPinned: Boolean = false,
    val isMuted: Boolean = false,
    val isArchived: Boolean = false)
@Serializable
data class ConversationListPageDto(
    val items: List<ConversationListItemDto>,
    val nextCursor: String? = null,
    val hasMore: Boolean = false)
@Serializable
data class ConversationMessagePageDto(
    val messages: List<ConversationMessageDto>,
    val nextAfter: Long? = null,
    val nextBefore: Long? = null,
    val hasMore: Boolean = false)
@Serializable
data class CreateConversationRequest(
    val kind: ConversationKind,
    val title: String? = null,
    val memberIds: List<Long> = emptyList())
@Serializable
data class ConversationDialogStateRequest(
    val pinned: Boolean? = null,
    val muted: Boolean? = null,
    val archived: Boolean? = null)
@Serializable
enum class ConversationListFilter {
    ALL,
    UNREAD,
    MENTIONS,
    ARCHIVED}
```

## [CrmAndExtrasDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/CrmAndExtrasDtos.kt#L1)

```kotlin
@Serializable
enum class TaskDependencyType {
    FINISH_TO_START,
    START_TO_START,
    FINISH_TO_FINISH}
@Serializable
data class TaskDependencyDto(
    val id: Long,
    val predecessorTaskId: Long,
    val predecessorTitle: String = "",
    val successorTaskId: Long,
    val successorTitle: String = "",
    val dependencyType: TaskDependencyType = TaskDependencyType.FINISH_TO_START,
    val createdBy: Long,
    val createdAt: String? = null)
@Serializable
data class CreateTaskDependencyRequest(
    val predecessorTaskId: Long,
    val successorTaskId: Long,
    val dependencyType: TaskDependencyType = TaskDependencyType.FINISH_TO_START)
@Serializable
enum class CounterpartyKind {
    CUSTOMER,
    PARTNER,
    SUPPLIER,
    OTHER}
@Serializable
data class CounterpartyContactDto(
    val id: Long,
    val counterpartyId: Long,
    val fullName: String,
    val position: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val isPrimary: Boolean = false,
    val notes: String? = null)
@Serializable
data class CounterpartyDto(
    val id: Long,
    val name: String,
    val kind: CounterpartyKind = CounterpartyKind.CUSTOMER,
    val inn: String? = null,
    val kpp: String? = null,
    val ogrn: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val address: String? = null,
    val notes: String? = null,
    val archived: Boolean = false,
    val createdBy: Long,
    val createdAt: String? = null,
    val version: Long = 0,
    val contacts: List<CounterpartyContactDto> = emptyList())
@Serializable
data class CreateCounterpartyRequest(
    val name: String,
    val kind: CounterpartyKind = CounterpartyKind.CUSTOMER,
    val inn: String? = null,
    val kpp: String? = null,
    val ogrn: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val address: String? = null,
    val notes: String? = null)
@Serializable
data class UpdateCounterpartyRequest(
    val name: String,
    val kind: CounterpartyKind,
    val inn: String? = null,
    val kpp: String? = null,
    val ogrn: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val address: String? = null,
    val notes: String? = null,
    val archived: Boolean = false,
    val version: Long)
@Serializable
data class CreateCounterpartyContactRequest(
    val fullName: String,
    val position: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val isPrimary: Boolean = false,
    val notes: String? = null)
@Serializable
data class MergeDemandsRequest(
    val sourceDemandIds: List<Long>,
    val targetTitle: String? = null,
    val reason: String? = null)
@Serializable
data class ProcurementPlanItemDto(
    val nomenclatureId: Long,
    val code: String,
    val name: String,
    val unit: String,
    val requiredQty: String,
    val availableQty: String,
    val inTransitQty: String,
    val openPoQty: String,
    val minStock: String,
    val safetyStock: String,
    val minOrderQty: String,
    val orderMultiple: String,
    val leadTimeDays: Int,
    val netDeficitQty: String,
    val recommendedOrderQty: String)
@Serializable
data class InstanceDocumentDto(
    val id: Long,
    val instanceId: Long,
    val documentVersionId: Long,
    val documentId: Long = 0,
    val documentTitle: String = "",
    val versionNumber: Int = 1,
    val docKind: String = "OTHER",
    val createdBy: Long,
    val createdAt: String? = null,
    val version: Long = 0)
@Serializable
data class AttachInstanceDocumentRequest(
    val documentVersionId: Long,
    val docKind: String = "OTHER")
@Serializable
data class SubstituteOrderMaterialRequest(
    val newNomenclatureId: Long,
    val reason: String? = null,
    val version: Long)
@Serializable
data class CsvImportRequest(
    val csvContent: String)
@Serializable
data class CsvImportResultDto(
    val importedCount: Int,
    val skippedCount: Int,
    val errors: List<String> = emptyList())
@Serializable
data class DelegationDto(
    val id: Long,
    val delegatorId: Long,
    val delegatorName: String = "",
    val delegateId: Long,
    val delegateName: String = "",
    val startsAt: String,
    val endsAt: String,
    val reason: String? = null,
    val active: Boolean = true)
@Serializable
data class CreateDelegationRequest(
    val delegateId: Long,
    val endsAt: String,
    val reason: String? = null)
@Serializable
data class TaskObjectLinkDto(
    val id: Long,
    val taskId: Long,
    val objectType: String,
    val objectId: Long,
    val note: String? = null,
    val createdBy: Long,
    val createdAt: String? = null)
@Serializable
data class CreateTaskObjectLinkRequest(
    val objectType: String,
    val objectId: Long,
    val note: String? = null)
@Serializable
data class ProjectChangeRequestDto(
    val id: Long,
    val projectId: Long,
    val title: String,
    val reason: String,
    val newEndDate: String? = null,
    val status: String = "OPEN",
    val requestedBy: Long,
    val createdAt: String? = null)
@Serializable
data class CreateProjectChangeRequest(
    val title: String,
    val reason: String,
    val newEndDate: String? = null)
@Serializable
data class BulkTaskActionRequest(
    val taskIds: List<Long>,
    val action: String,
    val reason: String? = null)
@Serializable
data class DepartmentQueueDto(
    val departmentId: Long,
    val departmentName: String,
    val openTasks: Int,
    val overdueTasks: Int,
    val inProgressOrders: Int)
```

## [DemandDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/DemandDtos.kt#L1)

```kotlin
@Serializable
enum class DemandSourceType {
    PROJECT,
    STOCKPILE,
    MANUAL}
@Serializable
enum class DemandStatus {
    DRAFT,
    PENDING_APPROVAL,
    APPROVED,
    IN_PROCUREMENT,
    PARTIALLY_COVERED,
    COVERED,
    CANCELLED}
@Serializable
enum class DemandPriority {
    LOW,
    NORMAL,
    HIGH,
    CRITICAL}
@Serializable
data class DemandHeaderDto(
    val id: Long,
    val number: String,
    val sourceType: DemandSourceType,
    val projectId: Long? = null,
    val stockpileNote: String? = null,
    val initiatorId: Long,
    val requiredDate: String? = null,
    val priority: DemandPriority = DemandPriority.NORMAL,
    val status: DemandStatus = DemandStatus.DRAFT,
    val approvedBy: Long? = null,
    val approvedAt: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val sourceBomRevisionId: Long? = null,
    val bomReleaseQuantity: String? = null,
    val bomRevisionVersion: Long? = null,
    val idempotencyKey: String? = null,
    /** Только в списке: число позиций, состав и количество для колонок реестра. */
    val lineCount: Int = 0,
    val itemsSummary: String? = null,
    val quantitySummary: String? = null,
    val initiatorName: String? = null,
    val selectedSupplierName: String? = null,
    val selectedGrossTotal: String? = null,
    val selectedCurrency: String? = null,
    val isPaid: Boolean = false,
    val paidAt: String? = null,
    val projectName: String? = null,
    val projectNumber: String? = null,
    val nextActorRole: String? = null,
    val nextActionHint: String? = null,
    val stallReason: String? = null,
    val hasReturnedOffers: Boolean = false)
@Serializable
data class DemandLineDto(
    val id: Long,
    val demandId: Long,
    val lineNo: Int,
    val nomenclatureId: Long,
    val nomenclatureCode: String? = null,
    val nomenclatureName: String? = null,
    val quantity: String,
    val unit: String,
    val coveredQuantity: String = "0",
    val stockReservedQuantity: String = "0",
    val deficitQuantity: String? = null,
    val sourceBomRevisionId: Long? = null,
    val status: DemandLineStatus = DemandLineStatus.OPEN,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0)
@Serializable
enum class DemandLineStatus {
    OPEN,
    PARTIALLY_COVERED,
    COVERED,
    CANCELLED}
@Serializable
data class DemandLinkedReceiptDto(
    val id: Long,
    val number: String,
    val status: String,
    val warehouseId: Long,
    val warehouseName: String? = null,
    val postedAt: String? = null,
    val expectedAt: String? = null)
@Serializable
data class MarkDemandPaidRequest(
    val paymentNote: String? = null,
    val expectedAt: String? = null,
    val idempotencyKey: String? = null)
@Serializable
data class DemandDetailDto(
    val header: DemandHeaderDto,
    val lines: List<DemandLineDto> = emptyList(),
    /** Только в карточке: сколько предложений и заказов связано с потребностью. */
    val offersCount: Int = 0,
    val ordersCount: Int = 0,
    val offers: List<SupplierOfferDto> = emptyList(),
    val orders: List<PurchaseOrderDto> = emptyList(),
    val receipts: List<DemandLinkedReceiptDto> = emptyList(),
    val stockByNomenclature: Map<Long, String> = emptyMap())
@Serializable
data class DemandLineInput(
    val lineNo: Int,
    val nomenclatureId: Long,
    val quantity: String,
    val unit: String)
@Serializable
data class CreateDemandRequest(
    val sourceType: DemandSourceType,
    val projectId: Long? = null,
    val stockpileNote: String? = null,
    val requiredDate: String? = null,
    val priority: DemandPriority? = DemandPriority.NORMAL,
    val idempotencyKey: String? = null,
    val lines: List<DemandLineInput> = emptyList())
@Serializable
data class CreateDemandFromBomRequest(
    val projectId: Long,
    val revisionId: Long,
    val releaseQuantity: String,
    val requiredDate: String? = null,
    val priority: DemandPriority? = DemandPriority.NORMAL,
    val idempotencyKey: String? = null)
@Serializable
data class SubmitDemandRequest(
    val version: Long)
@Serializable
data class ApproveDemandRequest(
    val version: Long)
@Serializable
data class CancelDemandRequest(
    val version: Long,
    val reason: String)
@Serializable
data class DemandCoverageLineDto(
    val lineNo: Int,
    val nomenclatureId: Long,
    val unit: String,
    val requiredQuantity: String,
    val stockAvailable: String,
    val projectReservations: String,
    val expectedReceipts: String,
    val deficit: String,
    val recommendedPurchase: String)
@Serializable
data class DemandCoverageDto(
    val demandId: Long,
    val lines: List<DemandCoverageLineDto> = emptyList())
@Serializable
data class ReserveDemandStockRequest(
    val quantity: String? = null,
    val warehouseId: Long? = null)
@Serializable
data class PlaceDemandOrderRequest(
    val expectedAt: String? = null,
    val invoiceNo: String? = null,
    val paymentTerms: String? = null,
    val deliveryAddress: String? = null,
    val note: String? = null,
    val markPaid: Boolean = true)
@Serializable
data class HandoffProjectSpecRequest(
    val items: List<DemandLineInput> = emptyList(),
    val revisionId: Long? = null,
    val releaseQuantity: String? = null,
    val requiredDate: String? = null,
    val note: String? = null,
    val idempotencyKey: String? = null)
@Serializable
data class ProjectSupplyLineDto(
    val demandId: Long? = null,
    val demandNumber: String? = null,
    val demandLineId: Long? = null,
    val nomenclatureId: Long,
    val nomenclatureCode: String,
    val nomenclatureName: String,
    val unit: String,
    val requiredQuantity: String,
    val warehouseFreeQuantity: String,
    val reservedQuantity: String,
    val orderedQuantity: String,
    val receivedQuantity: String,
    val awaitingDeliveryQuantity: String,
    val unprocuredDeficitQuantity: String,
    val remainingToEnsureQuantity: String,
    val offersCount: Int = 0,
    val returnedOffersCount: Int = 0,
    val selectedOfferId: Long? = null,
    val orderId: Long? = null,
    val orderNumber: String? = null,
    val supplierName: String? = null,
    val stageLabel: String,
    val nextActorRole: String,
    val nextActionHint: String,
    val isStalled: Boolean = false,
    val stallReason: String? = null)
@Serializable
data class ProjectSupplyOverviewDto(
    val projectId: Long,
    val projectNumber: String,
    val projectName: String,
    val lines: List<ProjectSupplyLineDto> = emptyList(),
    val demands: List<DemandDetailDto> = emptyList())
```

## [DepartmentDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/DepartmentDtos.kt#L1)

```kotlin
@Serializable
data class DepartmentDto(
    val id: Long,
    val code: String,
    val name: String,
    val parentId: Long? = null,
    val headId: Long? = null)
@Serializable
data class CreateDepartmentRequest(
    val code: String,
    val name: String,
    val parentId: Long? = null,
    val headId: Long? = null)
@Serializable
data class UpdateDepartmentRequest(
    val name: String? = null,
    val parentId: Long? = null,
    val headId: Long? = null)
```

## [DocumentDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/DocumentDtos.kt#L1)

```kotlin
@Serializable
enum class DocumentType {
    TECHNICAL_SPECIFICATION, CONTRACT, INVOICE, COMMERCIAL_OFFER,
    ORDER, WAYBILL, ACT, PRODUCT_PASSPORT, MANUAL, DRAWING,
    SPECIFICATION, TEST_PROTOCOL, MEMO, ORDER_DOC, REPORT,
    CERTIFICATE, PHOTO, OTHER}
@Serializable
enum class DocumentStatus {
    DRAFT, ON_APPROVAL, APPROVED, ACTIVE, REPLACED, ARCHIVED, REJECTED}
@Serializable
enum class DocumentConfidentiality {
    PUBLIC, INTERNAL, CONFIDENTIAL, SECRET}
@Serializable
enum class DocumentVersionStatus {
    DRAFT, APPROVED, ACTIVE, REPLACED, CANCELLED}
@Serializable
enum class DocumentLinkType {
    PROJECT, TASK, PRODUCT_MODEL, BOM_REVISION, DEMAND, NOMENCLATURE}
@Serializable
data class DocumentVersionDto(
    val id: Long,
    val documentId: Long,
    val versionNumber: Int,
    val status: DocumentVersionStatus,
    val changeReason: String?,
    val fileId: Long?,
    val fileName: String,
    val mimeType: String?,
    val sizeBytes: Long?,
    val sha256: String?,
    val approvedBy: Long?,
    val approvedAt: String?,
    val createdBy: Long,
    val createdAt: String,
    val version: Long)
@Serializable
data class DocumentLinkDto(
    val id: Long,
    val documentId: Long,
    val linkType: DocumentLinkType,
    val targetId: Long,
    val createdBy: Long,
    val createdAt: String)
@Serializable
data class DocumentDto(
    val id: Long,
    val number: String,
    val name: String,
    val docType: DocumentType,
    val description: String?,
    val authorId: Long?,
    val ownerId: Long,
    val status: DocumentStatus,
    val confidentiality: DocumentConfidentiality,
    val retentionUntil: String?,
    val currentVersionId: Long?,
    val createdBy: Long,
    val createdAt: String,
    val updatedAt: String,
    val version: Long,
    val versions: List<DocumentVersionDto> = emptyList(),
    val links: List<DocumentLinkDto> = emptyList())
@Serializable
data class CreateDocumentRequest(
    val name: String,
    val docType: DocumentType,
    val description: String? = null,
    val ownerId: Long? = null,
    val confidentiality: DocumentConfidentiality = DocumentConfidentiality.INTERNAL,
    val retentionUntil: String? = null)
@Serializable
data class UpdateDocumentRequest(
    val version: Long,
    val name: String? = null,
    val description: String? = null,
    val confidentiality: DocumentConfidentiality? = null,
    val retentionUntil: String? = null)
@Serializable
data class CreateDocumentLinkRequest(
    val linkType: DocumentLinkType,
    val targetId: Long)
@Serializable
data class VersionTransitionRequest(
    val version: Long,
    val reason: String? = null)
```

## [ErpEventDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/ErpEventDtos.kt#L1)

```kotlin
@Serializable
enum class ErpEventDomain {
    TASK,
    PROJECT,
    WMS,
    DEMAND,
    SUPPLIER,
    PRODUCTION,
    BOM,
    DOCUMENT,
    APPROVAL,
    ADMIN,
    PRESENCE,
    CHAT,
    NOTIFICATION}
@Serializable
data class ErpEventDto(
    val domain: ErpEventDomain,
    val action: String,
    val entityId: Long? = null,
    val version: String? = null)
@Serializable
data class OnlineUserDto(
    val id: Long,
    val login: String,
    val fullName: String)
@Serializable
data class PresenceSnapshotDto(
    val onlineUserIds: List<Long> = emptyList(),
    val onlineUsers: List<OnlineUserDto> = emptyList())
```

## [InvoiceTextParser:1](../../core/src/commonMain/kotlin/org/example/project/dto/InvoiceTextParser.kt#L1)

```kotlin
data class ParsedSupplierInvoiceLine(
    val lineNo: Int,
    val supplierItemCode: String = "",
    val supplierItemName: String,
    val quantity: String,
    val unit: String,
    val unitPrice: String,
    val vatRate: String = "20",
    val vatAmount: String = "",
    val lineTotal: String = "")
data class ParsedSupplierInvoice(
    val number: String? = null,
    val invoiceDate: String? = null,
    val validUntil: String? = null,
    val supplierInn: String? = null,
    val supplierKpp: String? = null,
    val paymentTerms: String? = null,
    val prepaymentPct: String? = null,
    val leadTimeDays: String? = null,
    val leadTimeWorking: Boolean? = null,
    val deliveryTerms: String? = null,
    val supplierManager: String? = null,
    val pricesIncludeVat: Boolean? = null,
    val lines: List<ParsedSupplierInvoiceLine> = emptyList())
```

## [NomenclatureCardDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/NomenclatureCardDtos.kt#L1)

```kotlin
@Serializable
data class NomenclatureCategoryDto(
    val id: Long,
    val parentId: Long? = null,
    val code: String,
    val name: String,
    /** Полный путь от корня: «Электроника / Разъёмы». Формирует сервер. */
    val path: String,
    val archived: Boolean = false,
    val version: Long = 0)
@Serializable
data class CreateNomenclatureCategoryRequest(
    val code: String,
    val name: String,
    val parentId: Long? = null)
@Serializable
data class UpdateNomenclatureCategoryRequest(
    val name: String,
    val parentId: Long? = null,
    val archived: Boolean = false,
    val version: Long)
@Serializable
data class NomenclatureAttributeDto(
    val id: Long,
    val name: String,
    val value: String,
    val unit: String? = null,
    val sortOrder: Int = 0)
@Serializable
data class NomenclatureAttributeInput(
    val name: String,
    val value: String,
    val unit: String? = null)
@Serializable
data class UpdateNomenclatureRequest(
    val version: Long,
    val name: String,
    val description: String? = null,
    val categoryId: Long? = null,
    val article: String? = null,
    val manufacturer: String? = null,
    val manufacturerModel: String? = null,
    val weightKg: String? = null,
    val lengthMm: String? = null,
    val widthMm: String? = null,
    val heightMm: String? = null,
    val storageConditions: String? = null,
    val productModelId: Long? = null,
    val minStock: String = "0",
    val safetyStock: String = "0",
    val leadTimeDays: Int = 0,
    val minOrderQty: String = "1",
    val orderMultiple: String = "1",
    val attributes: List<NomenclatureAttributeInput> = emptyList(),
    val allowedWarehouseIds: List<Long> = emptyList())
@Serializable
data class WarehouseRefDto(
    val id: Long,
    val code: String,
    val name: String)
@Serializable
data class WarehouseStockSummaryDto(
    val warehouseId: Long,
    val warehouseCode: String,
    val warehouseName: String,
    val physicalQty: String,
    val availableQty: String,
    val reservedQty: String,
    val quarantineQty: String,
    val defectQty: String,
    val inTransitQty: String)
@Serializable
data class NomenclatureStockSummaryDto(
    val physicalQty: String = "0",
    val availableQty: String = "0",
    val reservedQty: String = "0",
    val expectedQty: String = "0",
    val quarantineQty: String = "0",
    val defectQty: String = "0",
    val inTransitQty: String = "0",
    val temporaryQty: String = "0",
    val belowMinStock: Boolean = false,
    val belowSafetyStock: Boolean = false,
    val byWarehouse: List<WarehouseStockSummaryDto> = emptyList())
@Serializable
data class NomenclatureExpectedSupplyDto(
    val orderId: Long,
    val orderNumber: String,
    val orderStatus: String,
    val supplierName: String? = null,
    val lineNo: Int,
    val orderedQty: String,
    val acceptedQty: String,
    val remainingQty: String,
    val expectedAt: String? = null)
@Serializable
data class NomenclatureProductRevisionDto(
    val id: Long,
    val revisionNumber: String,
    val status: BomRevisionStatus,
    val approvedAt: String? = null)
@Serializable
data class NomenclatureProductModelDto(
    val id: Long,
    val code: String,
    val name: String,
    val status: ProductModelStatus,
    val designerName: String? = null,
    val technologistName: String? = null,
    val revisions: List<NomenclatureProductRevisionDto> = emptyList())
@Serializable
data class NomenclatureCardCountsDto(
    val activeReservations: Int = 0,
    val movements: Int = 0,
    val usage: Int = 0,
    val documents: Int = 0,
    val attachments: Int = 0,
    val history: Int = 0)
@Serializable
data class NomenclatureDemandSuggestionDto(
    val targetQty: String,
    val deficitQty: String,
    val suggestedQty: String,
    val requiredDate: String? = null,
    /**
     * Открытые потребности по позиции (не покрыты и не отменены). В расчёт не
     * входят — это ещё не поставка, — но показываются, чтобы не создать дубль.
     */
    val openDemands: List<String> = emptyList())
@Serializable
data class NomenclatureCardDto(
    val item: NomenclatureDto,
    val category: NomenclatureCategoryDto? = null,
    val attributes: List<NomenclatureAttributeDto> = emptyList(),
    val unitConversions: List<NomenclatureUnitConversionDto> = emptyList(),
    val analogs: List<NomenclatureAnalogDto> = emptyList(),
    /** Позиции, для которых эта номенклатура указана аналогом. */
    val analogOf: List<NomenclatureAnalogDto> = emptyList(),
    val allowedWarehouses: List<WarehouseRefDto> = emptyList(),
    val productModel: NomenclatureProductModelDto? = null,
    val stock: NomenclatureStockSummaryDto = NomenclatureStockSummaryDto(),
    val stockRows: List<StockBalanceDto> = emptyList(),
    val lots: List<LotDto> = emptyList(),
    val serials: List<SerialItemDto> = emptyList(),
    val expectedSupplies: List<NomenclatureExpectedSupplyDto> = emptyList(),
    val demandSuggestion: NomenclatureDemandSuggestionDto? = null,
    val counts: NomenclatureCardCountsDto = NomenclatureCardCountsDto(),
    val createdByName: String? = null,
    /** Открытые потребности по позиции («номер · количество ед.») — и без дефицита по порогам. */
    val openDemands: List<String> = emptyList())
@Serializable
data class NomenclatureStockPointDto(
    val date: String,
    val physicalQty: String)
@Serializable
data class NomenclatureMovementsPageDto(
    val items: List<StockMovementDto> = emptyList(),
    /** id последнего движения страницы; передаётся как `before` для следующей. */
    val nextBefore: Long? = null)
@Serializable
data class NomenclatureReservationRowDto(
    val id: Long,
    val number: String,
    val reasonType: ReservationReasonType,
    val reasonLabel: String,
    val reasonNote: String? = null,
    val projectId: Long? = null,
    val taskId: Long? = null,
    val warehouseName: String,
    val locationCode: String? = null,
    val lotNumber: String? = null,
    val serialNumber: String? = null,
    val quantity: String,
    val issuedQuantity: String,
    val status: ReservationStatus,
    val ownerName: String,
    val expiresAt: String? = null,
    val createdAt: String? = null)
@Serializable
data class NomenclatureUsageDemandDto(
    val demandId: Long,
    val number: String,
    val status: String,
    val sourceType: String,
    val projectName: String? = null,
    val quantity: String,
    val coveredQuantity: String,
    val unit: String)
@Serializable
data class NomenclatureUsagePurchaseOrderDto(
    val orderId: Long,
    val number: String,
    val status: String,
    val supplierName: String? = null,
    val quantity: String,
    val deliveredQuantity: String,
    val unit: String)
@Serializable
data class NomenclatureUsageProductionOrderDto(
    val orderId: Long,
    val number: String,
    val status: String,
    val plannedQty: String,
    val consumedQty: String,
    val unit: String)
@Serializable
data class NomenclatureUsageDto(
    val bomLines: List<BomWhereUsedItemDto> = emptyList(),
    /** Ревизии, где позиция — родитель строки (сама является сборкой). */
    val parentBomLines: List<BomWhereUsedItemDto> = emptyList(),
    val demands: List<NomenclatureUsageDemandDto> = emptyList(),
    val purchaseOrders: List<NomenclatureUsagePurchaseOrderDto> = emptyList(),
    val productionOrders: List<NomenclatureUsageProductionOrderDto> = emptyList(),
    /** Причины, по которым позицию сейчас нельзя архивировать. Подписи — с сервера. */
    val archiveBlockers: List<String> = emptyList())
@Serializable
data class NomenclatureHistoryEntryDto(
    val id: Long,
    val action: String,
    /** Подпись действия по-русски; клиент коды не переводит (как в D-50). */
    val title: String,
    val details: String? = null,
    val userName: String? = null,
    val createdAt: String)
```

## [NotificationDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/NotificationDtos.kt#L1)

```kotlin
@Serializable
data class NotificationDto(
    val id: Long,
    val type: String,
    val entityType: String,
    val entityId: Long,
    val title: String,
    val isRead: Boolean,
    val createdAt: String,
    val taskId: Long? = null)
@Serializable
data class NotificationPageDto(
    val notifications: List<NotificationDto>,
    val nextAfter: Long? = null,
    val nextBefore: Long? = null,
    val hasMore: Boolean = false)
```

## [PermissionDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/PermissionDtos.kt#L1)

```kotlin
@Serializable
data class PermissionDto(
    val id: Long,
    val roleId: Long,
    val resource: String,
    val action: String,
    val scope: String? = null)
@Serializable
data class CreatePermissionRequest(
    val resource: String,
    val action: String,
    val scope: String? = null)
```

## [ProductionDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/ProductionDtos.kt#L1)

```kotlin
@Serializable
enum class ProductionOrderStatus {
    DRAFT,
    PLANNED,
    IN_PROGRESS,
    ON_HOLD,
    COMPLETED,
    CLOSED,
    CANCELLED}
@Serializable
enum class ProductionStageType {
    PREPARATION,
    KITTING,
    ASSEMBLY,
    MOUNTING,
    SETUP,
    TESTING,
    CONTROL,
    REMARK_FIX,
    ACCEPTANCE,
    COMPLETION}
@Serializable
enum class ProductionStageStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    SKIPPED}
@Serializable
enum class ProductionStageAssigneeRole {
    EXECUTOR,
    CONTROLLER,
    REVIEWER}
@Serializable
data class CreateProductionOrderRequest(
    val projectId: Long,
    val productModelId: Long,
    val bomRevisionId: Long,
    val plannedQuantity: Int,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val responsibleId: Long,
    val departmentId: Long? = null,
    val priority: String = "NORMAL",
    val stages: List<CreateProductionStageInput> = emptyList())
@Serializable
data class CreateProductionStageInput(
    val stageType: ProductionStageType,
    val name: String,
    val sequence: Int,
    val responsibleId: Long? = null,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null)
@Serializable
data class ProductionOrderActionRequest(
    val version: Long,
    val note: String? = null)
@Serializable
data class CompleteProductionOrderRequest(
    val version: Long,
    val actualQuantity: Int,
    val serialNumbers: List<String> = emptyList())
@Serializable
data class CancelProductionOrderRequest(
    val version: Long,
    val reason: String)
@Serializable
data class ProductionStageActionRequest(
    val version: Long,
    val reason: String? = null)
@Serializable
data class ProductionStageAssigneeDto(
    val userId: Long,
    val role: ProductionStageAssigneeRole)
@Serializable
data class ProductionOrderStageDto(
    val id: Long,
    val orderId: Long,
    val stageType: ProductionStageType,
    val name: String,
    val sequence: Int,
    val status: ProductionStageStatus,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val actualStartAt: String? = null,
    val actualEndAt: String? = null,
    val responsibleId: Long? = null,
    val requiredMaterialsOk: Boolean = false,
    val requiredDocumentsOk: Boolean = false,
    val skipReason: String? = null,
    val notes: String? = null,
    val version: Long = 0,
    val assignees: List<ProductionStageAssigneeDto> = emptyList())
@Serializable
data class ProductionOrderDto(
    val id: Long,
    val number: String,
    val projectId: Long,
    val productModelId: Long,
    val bomRevisionId: Long,
    val status: ProductionOrderStatus = ProductionOrderStatus.DRAFT,
    val plannedQuantity: Int,
    val actualQuantity: Int = 0,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val actualStartAt: String? = null,
    val actualEndAt: String? = null,
    val responsibleId: Long,
    val departmentId: Long? = null,
    val priority: String = "NORMAL",
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val stages: List<ProductionOrderStageDto> = emptyList())
@Serializable
data class ProductInstanceDto(
    val id: Long,
    val orderId: Long,
    val projectId: Long,
    val productModelId: Long,
    val bomRevisionId: Long,
    val serialNumber: String,
    val status: String,
    val manufacturedAt: String? = null)
@Serializable
data class ProductInstanceComponentDto(
    val id: Long,
    val nomenclatureId: Long,
    val nomenclatureCode: String? = null,
    val nomenclatureName: String? = null,
    val quantity: String,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val substituteReason: String? = null,
    val installedAt: String,
    val installedById: Long,
    val installedByName: String? = null)
@Serializable
data class ProductInstanceDocumentDto(
    val id: Long,
    val documentId: Long? = null,
    val documentTitle: String? = null,
    val documentVersionId: Long,
    val documentVersionNumber: Int? = null,
    val docKind: String,
    val createdAt: String,
    val createdById: Long,
    val createdByName: String? = null)
@Serializable
data class ProductInstanceSoftwareDto(
    val id: Long,
    val name: String,
    val version: String,
    val build: String? = null,
    val installedAt: String,
    val installedById: Long,
    val installedByName: String? = null)
@Serializable
data class ProductInstanceTestDto(
    val id: Long,
    val result: String,
    val notes: String? = null,
    val protocolDocumentVersionId: Long? = null,
    val performedAt: String,
    val performedById: Long,
    val performedByName: String? = null,
    val technicalDecision: String = "PENDING",
    val technicalDecisionById: Long? = null,
    val technicalDecisionAt: String? = null)
@Serializable
data class ProductInstanceRemarkDto(
    val id: Long,
    val testId: Long? = null,
    val description: String,
    val severity: String,
    val blocksShipment: Boolean = true,
    val status: String,
    val createdById: Long,
    val createdByName: String? = null,
    val allowedById: Long? = null,
    val allowedAt: String? = null,
    val correctiveTaskId: Long? = null,
    val createdAt: String)
@Serializable
data class ProductInstanceDetailDto(
    val id: Long,
    val orderId: Long,
    val orderNumber: String? = null,
    val projectId: Long,
    val productModelId: Long,
    val productModelCode: String? = null,
    val productModelName: String? = null,
    val bomRevisionId: Long,
    val serialNumber: String,
    val status: String,
    val manufacturedAt: String? = null,
    val acceptedAt: String? = null,
    val shippedAt: String? = null,
    val version: Long = 0,
    val components: List<ProductInstanceComponentDto> = emptyList(),
    val documents: List<ProductInstanceDocumentDto> = emptyList(),
    val software: List<ProductInstanceSoftwareDto> = emptyList(),
    val tests: List<ProductInstanceTestDto> = emptyList(),
    val remarks: List<ProductInstanceRemarkDto> = emptyList())
@Serializable
data class RecordInstanceTestRequest(
    val result: String,
    val notes: String? = null,
    val protocolDocumentVersionId: Long? = null,
    val technicalDecision: String = "PENDING")
@Serializable
data class RecordInstanceRemarkRequest(
    val description: String,
    val severity: String = "MINOR",
    val blocksShipment: Boolean = true,
    val testId: Long? = null)
@Serializable
data class AddInstanceSoftwareRequest(
    val name: String,
    val version: String,
    val build: String? = null)
@Serializable
data class AddInstanceComponentRequest(
    val nomenclatureId: Long,
    val quantity: String = "1",
    val lotId: Long? = null,
    val serialId: Long? = null,
    val substituteReason: String? = null)
```

## [ProductionExtrasDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/ProductionExtrasDtos.kt#L1)

```kotlin
@Serializable
data class ProductionOrderMaterialDto(
    val id: Long,
    val productionOrderId: Long,
    val nomenclatureId: Long,
    val nomenclatureCode: String,
    val nomenclatureName: String,
    val plannedQty: String,
    val allocatedQty: String,
    val consumedQty: String,
    val unit: String,
    val warehouseId: Long? = null,
    val reservationId: Long? = null,
    val issueOrderId: Long? = null,
    val version: Long = 0)
@Serializable
data class AllocateProductionMaterialRequest(
    val warehouseId: Long,
    val quantity: String,
    val version: Long)
@Serializable
data class ConsumeProductionMaterialRequest(
    val quantity: String,
    val instanceId: Long? = null,
    val lotNumber: String? = null,
    val serialNumber: String? = null,
    val version: Long)
@Serializable
enum class EngineeringChangeDecision {
    PENDING,
    RETURN_EXCESS,
    RESERVE_ADDITIONAL,
    REPLACE_ON_FLOOR,
    NO_CHANGE}
@Serializable
enum class EngineeringChangeStatus {
    OPEN,
    ASSESSED,
    APPROVED,
    APPLIED,
    REJECTED}
@Serializable
data class EngineeringChangeImpactDto(
    val id: Long,
    val productionOrderId: Long,
    val oldBomRevisionId: Long,
    val newBomRevisionId: Long,
    val impactSummary: String,
    val materialDecision: EngineeringChangeDecision,
    val decisionComment: String? = null,
    val status: EngineeringChangeStatus,
    val createdBy: Long,
    val createdAt: String? = null,
    val approvedBy: Long? = null,
    val approvedAt: String? = null,
    val version: Long = 0)
@Serializable
data class CreateEngineeringChangeRequest(
    val newBomRevisionId: Long,
    val impactSummary: String)
@Serializable
data class DecideEngineeringChangeRequest(
    val materialDecision: EngineeringChangeDecision,
    val status: EngineeringChangeStatus,
    val decisionComment: String? = null,
    val version: Long)
@Serializable
enum class NonconformitySeverity {
    MINOR,
    MAJOR,
    CRITICAL}
@Serializable
enum class NonconformityStatus {
    REGISTERED,
    EVALUATION,
    ASSIGNED,
    ROOT_CAUSE_ANALYSIS,
    CORRECTIVE_ACTION,
    EFFECTIVENESS_CHECK,
    CLOSED}
@Serializable
data class NonconformityDto(
    val id: Long,
    val number: String,
    val category: String,
    val objectType: String,
    val objectId: Long,
    val description: String,
    val severity: NonconformitySeverity,
    val status: NonconformityStatus,
    val temporaryMeasures: String? = null,
    val responsibleId: Long? = null,
    val createdBy: Long,
    val createdAt: String? = null,
    val version: Long = 0)
@Serializable
data class CreateNonconformityRequest(
    val category: String,
    val objectType: String = "PRODUCTION",
    val objectId: Long,
    val description: String,
    val severity: NonconformitySeverity = NonconformitySeverity.MINOR,
    val temporaryMeasures: String? = null)
@Serializable
data class TransitionNonconformityRequest(
    val targetStatus: NonconformityStatus,
    val reason: String? = null,
    val version: Long)
```

## [ProjectDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/ProjectDtos.kt#L1)

```kotlin
@Serializable
enum class ProjectStatus {
    DRAFT,
    PLANNED,
    IN_PROGRESS,
    ON_HOLD,
    COMPLETED,
    CLOSED,
    CANCELLED}
@Serializable
enum class ProjectType {
    ORDER_DEVELOPMENT,
    REPEAT_PRODUCTION,
    MODERNIZATION,
    INTERNAL}
@Serializable
enum class ProjectPriority {
    LOW,
    NORMAL,
    HIGH,
    CRITICAL}
@Serializable
data class ProjectMemberDto(
    val userId: Long,
    val fullName: String,
    val addedAt: String? = null,
    val addedBy: Long? = null)
@Serializable
data class ProjectDto(
    val id: Long,
    val number: String,
    val name: String,
    val fullName: String? = null,
    val description: String? = null,
    val projectType: ProjectType? = null,
    val customer: String? = null,
    val ownerId: Long,
    val departmentId: Long? = null,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val priority: ProjectPriority = ProjectPriority.NORMAL,
    val status: ProjectStatus = ProjectStatus.DRAFT,
    val openingReason: String? = null,
    val openedBy: Long? = null,
    val openedAt: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val members: List<ProjectMemberDto> = emptyList())
@Serializable
data class CreateProjectRequest(
    val name: String,
    val fullName: String? = null,
    val description: String? = null,
    val projectType: ProjectType? = null,
    val customer: String? = null,
    val ownerId: Long,
    val departmentId: Long? = null,
    val priority: ProjectPriority? = ProjectPriority.NORMAL,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null)
@Serializable
data class OpenProjectRequest(
    val openingReason: String,
    val version: Long,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null)
@Serializable
data class CloseProjectRequest(
    val version: Long,
    val reason: String? = null)
@Serializable
data class AddProjectMemberRequest(
    val userId: Long)
@Serializable
data class ProjectHistoryEntryDto(
    val id: Long,
    val action: String,
    /** Название действия по-русски; сервер отдаёт готовую подпись. */
    val title: String,
    val userId: Long? = null,
    val userName: String? = null,
    val payload: Map<String, String> = emptyMap(),
    val createdAt: String)
@Serializable
data class ProjectSummaryDto(
    val projectId: Long,
    val taskCount: Int,
    val openTaskCount: Int,
    val completedTaskCount: Int,
    val demandCount: Int,
    val documentCount: Int,
    val memberCount: Int,
    /** Пользователь состоит в проекте; неучастник видит только обзор без вкладок. */
    val isMember: Boolean,
    /** Может добавлять и удалять участников. */
    val canManageMembers: Boolean)
@Serializable
enum class ProjectStageStatus {
    PLANNED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED}
@Serializable
enum class ProjectMilestoneStatus {
    PLANNED,
    REACHED,
    MISSED,
    CANCELLED}
@Serializable
enum class ProjectRiskCategory {
    TECHNICAL,
    SUPPLY,
    SCHEDULE,
    FINANCIAL,
    ORGANIZATIONAL,
    OTHER}
@Serializable
enum class ProjectRiskLevel {
    LOW,
    MEDIUM,
    HIGH}
@Serializable
enum class ProjectRiskCriticality {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL}
@Serializable
enum class ProjectRiskStatus {
    OPEN,
    MITIGATING,
    CLOSED,
    ACCEPTED}
@Serializable
data class ProjectStageDto(
    val id: Long,
    val projectId: Long,
    val name: String,
    val description: String? = null,
    val sequence: Int,
    val status: ProjectStageStatus = ProjectStageStatus.PLANNED,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val actualStartAt: String? = null,
    val actualEndAt: String? = null,
    val responsibleId: Long? = null,
    val completionCriteria: String? = null,
    val cancelReason: String? = null,
    val createdAt: String,
    val createdBy: Long,
    val version: Long = 0,
    /**
     * Контрольные точки этапа. Счётчика связанных задач здесь нет: привязка
     * задачи к этапу появится вместе с зависимостями (PRJ-12), и до этого
     * любое число было бы выдуманным.
     */
    val milestones: List<ProjectMilestoneDto> = emptyList())
@Serializable
data class CreateProjectStageRequest(
    val name: String,
    val description: String? = null,
    val sequence: Int? = null,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val responsibleId: Long? = null,
    val completionCriteria: String? = null)
@Serializable
data class UpdateProjectStageRequest(
    val name: String? = null,
    val description: String? = null,
    val sequence: Int? = null,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val responsibleId: Long? = null,
    val completionCriteria: String? = null,
    val version: Long)
@Serializable
data class ProjectStageCommandRequest(
    val version: Long,
    /** Обязателен для `CANCEL`; для остальных команд необязателен. */
    val note: String? = null)
@Serializable
data class ProjectMilestoneDto(
    val id: Long,
    val projectId: Long,
    val stageId: Long? = null,
    val name: String,
    val description: String? = null,
    val plannedAt: String? = null,
    val actualAt: String? = null,
    val status: ProjectMilestoneStatus = ProjectMilestoneStatus.PLANNED,
    val responsibleId: Long? = null,
    val note: String? = null,
    val createdAt: String,
    val createdBy: Long,
    val version: Long = 0)
@Serializable
data class CreateProjectMilestoneRequest(
    val name: String,
    val stageId: Long? = null,
    val description: String? = null,
    val plannedAt: String? = null,
    val responsibleId: Long? = null)
@Serializable
data class UpdateProjectMilestoneRequest(
    val name: String? = null,
    val stageId: Long? = null,
    val description: String? = null,
    val plannedAt: String? = null,
    val responsibleId: Long? = null,
    val note: String? = null,
    val version: Long)
@Serializable
data class ProjectMilestoneCommandRequest(
    val version: Long,
    val note: String? = null)
@Serializable
data class ProjectRiskDto(
    val id: Long,
    val projectId: Long,
    val title: String,
    val description: String? = null,
    val category: ProjectRiskCategory = ProjectRiskCategory.OTHER,
    val probability: ProjectRiskLevel,
    val impact: ProjectRiskLevel,
    val criticality: ProjectRiskCriticality,
    val status: ProjectRiskStatus = ProjectRiskStatus.OPEN,
    val responsibleId: Long? = null,
    val responsePlan: String? = null,
    val dueDate: String? = null,
    val stageId: Long? = null,
    val taskId: Long? = null,
    val outcome: String? = null,
    val closedAt: String? = null,
    val closedBy: Long? = null,
    val createdAt: String,
    val createdBy: Long,
    val version: Long = 0)
@Serializable
data class CreateProjectRiskRequest(
    val title: String,
    val description: String? = null,
    val category: ProjectRiskCategory = ProjectRiskCategory.OTHER,
    val probability: ProjectRiskLevel,
    val impact: ProjectRiskLevel,
    val criticality: ProjectRiskCriticality,
    val responsibleId: Long? = null,
    val responsePlan: String? = null,
    val dueDate: String? = null,
    val stageId: Long? = null,
    val taskId: Long? = null)
@Serializable
data class UpdateProjectRiskRequest(
    val title: String? = null,
    val description: String? = null,
    val category: ProjectRiskCategory? = null,
    val probability: ProjectRiskLevel? = null,
    val impact: ProjectRiskLevel? = null,
    val criticality: ProjectRiskCriticality? = null,
    val responsibleId: Long? = null,
    val responsePlan: String? = null,
    val dueDate: String? = null,
    val stageId: Long? = null,
    val taskId: Long? = null,
    val version: Long)
@Serializable
data class CloseProjectRiskRequest(
    val version: Long,
    val outcome: String,
    /** `ACCEPTED` — риск принят без устранения; по умолчанию `CLOSED`. */
    val status: ProjectRiskStatus = ProjectRiskStatus.CLOSED)
@Serializable
data class ProjectPlanSummaryDto(
    val projectId: Long,
    val stageCount: Int,
    val completedStageCount: Int,
    val currentStageId: Long? = null,
    val currentStageName: String? = null,
    val milestoneCount: Int,
    val reachedMilestoneCount: Int,
    val nextMilestoneId: Long? = null,
    val nextMilestoneName: String? = null,
    val nextMilestonePlannedAt: String? = null,
    val openRiskCount: Int,
    val criticalRiskCount: Int)
```

## [PurchaseOrderDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/PurchaseOrderDtos.kt#L1)

```kotlin
@Serializable
enum class PurchaseOrderStatus {
    DRAFT,
    PENDING_APPROVAL,
    APPROVED,
    SENT,
    PARTIALLY_DELIVERED,
    DELIVERED,
    CLOSED,
    CANCELLED}
@Serializable
data class PurchaseOrderLineDto(
    val id: Long,
    val lineNo: Int,
    val nomenclatureId: Long,
    val nomenclatureCode: String? = null,
    val nomenclatureName: String? = null,
    val quantity: String,
    val unit: String,
    val unitPrice: String,
    val vatRate: String,
    val lineTotal: String,
    val deliveredQuantity: String,
    val remainingQuantity: String,
    val offerLineId: Long? = null,
    val note: String? = null)
@Serializable
data class PurchaseOrderTotalsDto(
    val netTotal: String,
    val vatTotal: String,
    val grossTotal: String,
    val orderedQuantity: String,
    val deliveredQuantity: String)
@Serializable
data class PurchaseOrderDto(
    val id: Long,
    val number: String,
    val supplierId: Long,
    val supplierName: String? = null,
    val offerId: Long,
    val offerNumber: String? = null,
    val status: PurchaseOrderStatus = PurchaseOrderStatus.DRAFT,
    val currency: String = "RUB",
    val deliveryAddress: String? = null,
    val paymentTerms: String? = null,
    val contractNo: String? = null,
    val invoiceNo: String? = null,
    val note: String? = null,
    val responsibleId: Long,
    val orderedAt: String? = null,
    val expectedAt: String? = null,
    val approvedBy: Long? = null,
    val approvedAt: String? = null,
    val approvalNote: String? = null,
    val reapprovalRequired: Boolean = false,
    val reapprovalReason: String? = null,
    val demandIds: List<Long> = emptyList(),
    /** Номера потребностей в том же порядке, что и [demandIds]. */
    val demandNumbers: List<String> = emptyList(),
    val createdAt: String? = null,
    val createdBy: Long,
    val updatedAt: String? = null,
    val updatedBy: Long? = null,
    val version: Long = 0,
    val lines: List<PurchaseOrderLineDto> = emptyList(),
    val totals: PurchaseOrderTotalsDto? = null,
    val paidAt: String? = null,
    val paidBy: Long? = null,
    val paidByName: String? = null,
    val invoiceDocumentId: Long? = null)
@Serializable
data class CreatePurchaseOrderRequest(
    val offerId: Long,
    val demandIds: List<Long> = emptyList(),
    val deliveryAddress: String? = null,
    val paymentTerms: String? = null,
    val contractNo: String? = null,
    val invoiceNo: String? = null,
    val expectedAt: String? = null,
    val note: String? = null,
    val responsibleId: Long? = null,
    /** Необязательное переопределение позиций: только уменьшение количества. */
    val lines: List<CreatePurchaseOrderLineInput>? = null,
    val idempotencyKey: String? = null)
@Serializable
data class CreatePurchaseOrderLineInput(
    val offerLineId: Long,
    val quantity: String)
@Serializable
data class UpdatePurchaseOrderLineInput(
    val orderLineId: Long,
    val quantity: String)
@Serializable
data class UpdatePurchaseOrderRequest(
    val deliveryAddress: String? = null,
    val paymentTerms: String? = null,
    val contractNo: String? = null,
    val invoiceNo: String? = null,
    val expectedAt: String? = null,
    val note: String? = null,
    val responsibleId: Long? = null,
    val lines: List<UpdatePurchaseOrderLineInput>? = null,
    /** Обязательно, если изменение существенное: условие повторного согласования. */
    val changeReason: String? = null,
    val version: Long)
@Serializable
data class PurchaseOrderActionRequest(
    val version: Long,
    val note: String? = null,
    val idempotencyKey: String? = null)
@Serializable
data class CancelPurchaseOrderRequest(
    val version: Long,
    val reason: String,
    val idempotencyKey: String? = null)
@Serializable
data class PurchaseOrderHistoryDto(
    val id: Long,
    val action: String,
    val fromStatus: String? = null,
    val toStatus: String? = null,
    val reason: String? = null,
    val changedBy: Long,
    val changedAt: String? = null)
@Serializable
enum class PurchaseDeliveryStatus {
    REGISTERED,
    CANCELLED}
@Serializable
data class PurchaseDeliveryLineDto(
    val id: Long,
    val orderLineId: Long,
    val nomenclatureId: Long? = null,
    val nomenclatureName: String? = null,
    val quantity: String,
    val note: String? = null)
@Serializable
data class PurchaseDeliveryDto(
    val id: Long,
    val number: String,
    val orderId: Long,
    val orderNumber: String? = null,
    val status: PurchaseDeliveryStatus = PurchaseDeliveryStatus.REGISTERED,
    val deliveredAt: String,
    val deliveryNote: String? = null,
    val sourceDocument: String? = null,
    val note: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val lines: List<PurchaseDeliveryLineDto> = emptyList())
@Serializable
data class CreatePurchaseDeliveryRequest(
    val deliveredAt: String,
    val deliveryNote: String? = null,
    val sourceDocument: String? = null,
    val note: String? = null,
    val lines: List<CreatePurchaseDeliveryLineInput>,
    val idempotencyKey: String? = null)
@Serializable
data class CreatePurchaseDeliveryLineInput(
    val orderLineId: Long,
    val quantity: String,
    val note: String? = null)
@Serializable
data class CancelPurchaseDeliveryRequest(
    val version: Long,
    val reason: String,
    val idempotencyKey: String? = null)
```

## [RoleDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/RoleDtos.kt#L1)

```kotlin
@Serializable
data class RoleDto(
    val id: Long,
    val code: String,
    val name: String,
    val description: String? = null)
@Serializable
data class CreateRoleRequest(
    val code: String,
    val name: String,
    val description: String? = null,
    val permissions: List<CreatePermissionRequest> = emptyList())
@Serializable
data class UpdateRoleRequest(
    val code: String,
    val name: String,
    val description: String? = null,
    val permissions: List<CreatePermissionRequest> = emptyList())
```

## [SearchDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/SearchDtos.kt#L1)

```kotlin
@Serializable
enum class SearchResultType {
    PROJECT,
    TASK,
    USER,
    DOCUMENT,
    NOMENCLATURE,
    MESSAGE,
    PURCHASE_ORDER,
    DEMAND,
    SUPPLIER,
    RECEIPT,
    PRODUCTION_ORDER}
@Serializable
data class SearchResultItemDto(
    val type: SearchResultType,
    val id: Long,
    val number: String? = null,
    val title: String,
    val subtitle: String? = null,
    val status: String? = null,
    val parentId: Long? = null)
@Serializable
data class SearchGroupDto(
    val type: SearchResultType,
    val items: List<SearchResultItemDto>,
    val hasMore: Boolean = false)
@Serializable
data class SearchResponse(
    val query: String,
    val limit: Int,
    val groups: List<SearchGroupDto>)
```

## [SupplierClaimDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/SupplierClaimDtos.kt#L1)

```kotlin
@Serializable
enum class SupplierClaimType {
    SHORTAGE,
    DEFECT,
    DELAY,
    PRICE_MISMATCH,
    OTHER}
@Serializable
enum class SupplierClaimStatus {
    OPEN,
    SENT,
    IN_REVIEW,
    RESOLVED,
    CLOSED,
    CANCELLED}
@Serializable
data class SupplierClaimDto(
    val id: Long,
    val number: String,
    val supplierId: Long,
    val supplierName: String = "",
    val purchaseOrderId: Long? = null,
    val purchaseOrderNumber: String? = null,
    val purchaseDeliveryId: Long? = null,
    val receiptId: Long? = null,
    val claimType: SupplierClaimType,
    val status: SupplierClaimStatus,
    val description: String,
    val claimAmount: String = "0",
    val currency: String = "RUB",
    val resolution: String? = null,
    val createdBy: Long,
    val createdAt: String? = null,
    val resolvedBy: Long? = null,
    val resolvedAt: String? = null,
    val version: Long = 0)
@Serializable
data class CreateSupplierClaimRequest(
    val supplierId: Long,
    val purchaseOrderId: Long? = null,
    val purchaseDeliveryId: Long? = null,
    val receiptId: Long? = null,
    val claimType: SupplierClaimType,
    val description: String,
    val claimAmount: String = "0",
    val currency: String = "RUB")
@Serializable
data class TransitionSupplierClaimRequest(
    val targetStatus: SupplierClaimStatus,
    val resolution: String? = null,
    val version: Long)
```

## [SupplierDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/SupplierDtos.kt#L1)

```kotlin
@Serializable
enum class SupplierKind {
    SUPPLIER,
    CONTRACTOR,
    MANUFACTURER}
@Serializable
enum class SupplierVerificationStatus {
    NOT_VERIFIED,
    IN_REVIEW,
    VERIFIED,
    REJECTED}
@Serializable
enum class SupplierAddressKind {
    LEGAL,
    ACTUAL,
    POSTAL,
    WAREHOUSE,
    DELIVERY}
@Serializable
enum class SupplierDocumentKind {
    CONTRACT,
    CERTIFICATE,
    LICENSE,
    AGREEMENT,
    OTHER}
@Serializable
data class SupplierContactDto(
    val id: Long,
    val fullName: String,
    val position: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val messenger: String? = null,
    val isPrimary: Boolean = false,
    val note: String? = null)
@Serializable
data class SupplierContactInput(
    val fullName: String,
    val position: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val messenger: String? = null,
    val isPrimary: Boolean = false,
    val note: String? = null)
@Serializable
data class SupplierAddressDto(
    val id: Long,
    val kind: SupplierAddressKind,
    val address: String,
    val note: String? = null)
@Serializable
data class SupplierAddressInput(
    val kind: SupplierAddressKind = SupplierAddressKind.LEGAL,
    val address: String,
    val note: String? = null)
@Serializable
data class SupplierCategoryDto(
    val id: Long,
    val code: String,
    val name: String,
    val description: String? = null)
@Serializable
data class CreateSupplierCategoryRequest(
    val code: String,
    val name: String,
    val description: String? = null)
@Serializable
data class SupplierDocumentDto(
    val id: Long,
    val kind: SupplierDocumentKind,
    val title: String,
    val documentNo: String? = null,
    val validFrom: String? = null,
    val validTo: String? = null,
    val attachmentId: Long? = null,
    val note: String? = null)
@Serializable
data class SupplierDocumentInput(
    val kind: SupplierDocumentKind,
    val title: String,
    val documentNo: String? = null,
    val validFrom: String? = null,
    val validTo: String? = null,
    val attachmentId: Long? = null,
    val note: String? = null)
@Serializable
data class SupplierDto(
    val id: Long,
    val number: String,
    val name: String,
    val fullName: String? = null,
    val kind: SupplierKind = SupplierKind.SUPPLIER,
    val inn: String? = null,
    val kpp: String? = null,
    val ogrn: String? = null,
    val okpo: String? = null,
    val country: String? = null,
    val legalAddress: String? = null,
    val site: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val responsibleId: Long? = null,
    val verificationStatus: SupplierVerificationStatus = SupplierVerificationStatus.NOT_VERIFIED,
    val verificationNote: String? = null,
    val verifiedBy: Long? = null,
    val verifiedAt: String? = null,
    val note: String? = null,
    val archived: Boolean = false,
    val createdAt: String? = null,
    val createdBy: Long,
    val updatedAt: String? = null,
    val updatedBy: Long? = null,
    val version: Long = 0)
@Serializable
data class SupplierCardDto(
    val supplier: SupplierDto,
    val contacts: List<SupplierContactDto> = emptyList(),
    val addresses: List<SupplierAddressDto> = emptyList(),
    val categories: List<SupplierCategoryDto> = emptyList(),
    val documents: List<SupplierDocumentDto> = emptyList())
@Serializable
data class CreateSupplierRequest(
    val name: String,
    val fullName: String? = null,
    val kind: SupplierKind = SupplierKind.SUPPLIER,
    val inn: String? = null,
    val kpp: String? = null,
    val ogrn: String? = null,
    val okpo: String? = null,
    val country: String? = null,
    val legalAddress: String? = null,
    val site: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val responsibleId: Long? = null,
    val note: String? = null,
    val contacts: List<SupplierContactInput> = emptyList(),
    val addresses: List<SupplierAddressInput> = emptyList(),
    val categoryIds: List<Long> = emptyList(),
    val documents: List<SupplierDocumentInput> = emptyList(),
    val idempotencyKey: String? = null)
@Serializable
data class UpdateSupplierRequest(
    val name: String? = null,
    val fullName: String? = null,
    val kind: SupplierKind? = null,
    val inn: String? = null,
    val kpp: String? = null,
    val ogrn: String? = null,
    val okpo: String? = null,
    val country: String? = null,
    val legalAddress: String? = null,
    val site: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val responsibleId: Long? = null,
    val note: String? = null,
    val version: Long)
@Serializable
data class SupplierVerificationRequest(
    val status: SupplierVerificationStatus,
    val note: String? = null,
    val version: Long,
    val idempotencyKey: String? = null)
@Serializable
data class AddSupplierContactRequest(
    val contact: SupplierContactInput,
    val version: Long)
@Serializable
data class AddSupplierAddressRequest(
    val address: SupplierAddressInput,
    val version: Long)
@Serializable
data class AddSupplierDocumentRequest(
    val document: SupplierDocumentInput,
    val version: Long)
@Serializable
data class SetSupplierCategoriesRequest(
    val categoryIds: List<Long>,
    val version: Long)
@Serializable
enum class SupplierOfferStatus {
    RECEIVED,
    SHORTLISTED,
    NEEDS_REVISION,
    SELECTED,
    REJECTED,
    WITHDRAWN,
    EXPIRED}
@Serializable
enum class SupplierOfferCompliance {
    UNKNOWN,
    FULL,
    PARTIAL,
    DEVIATION}
@Serializable
data class SupplierOfferLineDto(
    val id: Long,
    val lineNo: Int,
    val demandLineId: Long,
    val nomenclatureId: Long,
    val quantity: String,
    val unit: String,
    val unitPrice: String,
    val vatRate: String,
    val lineTotal: String,
    val note: String? = null,
    /** Только в карточке предложения: код и название номенклатуры для подписи позиции. */
    val nomenclatureCode: String? = null,
    val nomenclatureName: String? = null)
@Serializable
data class SupplierOfferTotalsDto(
    val netTotal: String,
    val vatTotal: String,
    val grossTotal: String)
@Serializable
data class SupplierOfferDto(
    val id: Long,
    val number: String,
    val demandId: Long,
    val supplierId: Long,
    val supplierName: String? = null,
    val status: SupplierOfferStatus = SupplierOfferStatus.RECEIVED,
    val currency: String = "RUB",
    val compliance: SupplierOfferCompliance = SupplierOfferCompliance.UNKNOWN,
    val complianceNote: String? = null,
    val documentsComplete: Boolean = false,
    val deliveryDays: Int? = null,
    val deliveryTerms: String? = null,
    val deliveryCost: String? = null,
    val paymentTerms: String? = null,
    val warrantyMonths: Int? = null,
    val validUntil: String,
    val validUntilPassed: Boolean = false,
    val supplierContactName: String? = null,
    val supplierContactChannel: String? = null,
    val note: String? = null,
    val requestedBy: Long,
    val requestedAt: String? = null,
    val selectedBy: Long? = null,
    val selectedAt: String? = null,
    val selectionReason: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val lines: List<SupplierOfferLineDto> = emptyList(),
    val totals: SupplierOfferTotalsDto? = null,
    val invoiceDocumentId: Long? = null,
    val invoiceNumber: String? = null,
    val invoiceDate: String? = null,
    val invoiceFileName: String? = null,
    val revisionNote: String? = null)
@Serializable
data class SupplierOfferLineInput(
    val demandLineId: Long,
    val quantity: String,
    val unitPrice: String,
    val vatRate: String = "20",
    val note: String? = null)
@Serializable
data class CreateSupplierOfferRequest(
    val demandId: Long,
    val supplierId: Long,
    val currency: String = "RUB",
    val compliance: SupplierOfferCompliance = SupplierOfferCompliance.FULL,
    val complianceNote: String? = null,
    val documentsComplete: Boolean = true,
    val deliveryDays: Int? = null,
    val deliveryTerms: String? = null,
    val deliveryCost: String? = null,
    val paymentTerms: String? = null,
    val warrantyMonths: Int? = null,
    val validUntil: String = "",
    val supplierContactName: String? = null,
    val supplierContactChannel: String? = null,
    val note: String? = null,
    val lines: List<SupplierOfferLineInput>,
    val idempotencyKey: String? = null,
    val invoiceDocumentId: Long? = null,
    val invoiceNumber: String? = null,
    val invoiceDate: String? = null)
@Serializable
data class UpdateSupplierOfferRequest(
    val compliance: SupplierOfferCompliance? = null,
    val complianceNote: String? = null,
    val documentsComplete: Boolean? = null,
    val deliveryDays: Int? = null,
    val deliveryTerms: String? = null,
    val deliveryCost: String? = null,
    val paymentTerms: String? = null,
    val warrantyMonths: Int? = null,
    val validUntil: String? = null,
    val note: String? = null,
    val lines: List<SupplierOfferLineInput>? = null,
    val version: Long,
    val invoiceDocumentId: Long? = null,
    val invoiceNumber: String? = null,
    val invoiceDate: String? = null)
@Serializable
data class SelectSupplierOfferRequest(
    val reason: String = "Выбрано инициатором потребности",
    val version: Long,
    val idempotencyKey: String? = null)
@Serializable
data class ReturnOfferForRevisionRequest(
    val reason: String,
    val version: Long)
@Serializable
data class SupplierOfferStatusRequest(
    val status: SupplierOfferStatus,
    val reason: String? = null,
    val version: Long,
    val idempotencyKey: String? = null)
@Serializable
data class SupplierOfferComparisonLineDto(
    val demandLineId: Long,
    val nomenclatureId: Long,
    val nomenclatureCode: String? = null,
    val nomenclatureName: String? = null,
    val requiredQuantity: String,
    val offeredQuantity: String? = null,
    val unitPrice: String? = null,
    val lineTotal: String? = null)
@Serializable
data class SupplierOfferComparisonColumnDto(
    val offerId: Long,
    val number: String,
    val supplierId: Long,
    val supplierName: String,
    val status: SupplierOfferStatus,
    val currency: String,
    val compliance: SupplierOfferCompliance,
    val documentsComplete: Boolean,
    val deliveryDays: Int? = null,
    val paymentTerms: String? = null,
    val warrantyMonths: Int? = null,
    val validUntil: String,
    val validUntilPassed: Boolean,
    val netTotal: String,
    val grossTotal: String,
    val supplierVerified: Boolean,
    val lines: List<SupplierOfferComparisonLineDto> = emptyList(),
    val invoiceDocumentId: Long? = null,
    val invoiceNumber: String? = null,
    val invoiceFileName: String? = null,
    val revisionNote: String? = null)
@Serializable
enum class SupplierOfferWarningType {
    EXPIRED,
    NOT_COMPLIANT,
    COMPLIANCE_UNKNOWN,
    DOCUMENTS_MISSING,
    SUPPLIER_NOT_VERIFIED,
    INCOMPLETE_COVERAGE,
    DELIVERY_UNKNOWN,
    DELIVERY_TOO_LONG}
@Serializable
data class SupplierOfferWarningDto(
    val offerId: Long,
    val type: SupplierOfferWarningType,
    val message: String)
@Serializable
data class SupplierOfferComparisonDto(
    val demandId: Long,
    val demandNumber: String,
    val demandStatus: String,
    val requiredDate: String? = null,
    val columns: List<SupplierOfferComparisonColumnDto> = emptyList(),
    val warnings: List<SupplierOfferWarningDto> = emptyList(),
    val cheapestOfferId: Long? = null,
    val recommendedOfferId: Long? = null,
    val selectedOfferId: Long? = null,
    val canSelect: Boolean = false,
    val selectionBlockedReason: String? = null)
@Serializable
data class SupplierOfferHistoryDto(
    val id: Long,
    val action: String,
    val fromStatus: String? = null,
    val toStatus: String? = null,
    val reason: String? = null,
    val changedBy: Long,
    val changedAt: String? = null)
```

## [SupplierInvoiceDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/SupplierInvoiceDtos.kt#L1)

```kotlin
@Serializable
enum class SupplierInvoiceStatus {
    DRAFT,
    CHECKED,
    CANCELLED}
@Serializable
enum class LeadTimeKind {
    WORKING,
    CALENDAR}
@Serializable
enum class InvoiceIssueSeverity {
    /** Подтвердить сверку нельзя: счёт нужно исправить или вернуть поставщику. */
    ERROR,}
@Serializable
data class SupplierInvoiceLineInput(
    val lineNo: Int,
    val supplierItemCode: String? = null,
    val supplierItemName: String,
    val nomenclatureId: Long? = null,
    val purchaseOrderLineId: Long? = null,
    val quantity: String,
    val unit: String,
    val unitPrice: String,
    /** `null` — «Без НДС». */
    val vatRate: String? = "20",
    val vatAmount: String,
    val lineTotal: String)
@Serializable
data class SupplierInvoiceInput(
    val number: String,
    val invoiceDate: String,
    val supplierId: Long,
    val purchaseOrderId: Long? = null,
    /** Документ DMS типа INVOICE с загруженным файлом счёта — обязателен. */
    val documentId: Long,
    val supplierInn: String? = null,
    val supplierKpp: String? = null,
    val currency: String = "RUB",
    val pricesIncludeVat: Boolean = false,
    val netTotal: String,
    val vatTotal: String,
    val grossTotal: String,
    val validUntil: String? = null,
    val paymentTerms: String? = null,
    val prepaymentPct: String? = null,
    val leadTimeDays: Int? = null,
    val leadTimeKind: LeadTimeKind? = null,
    val deliveryTerms: String? = null,
    val paymentPurpose: String? = null,
    val supplierManager: String? = null,
    val note: String? = null,
    val lines: List<SupplierInvoiceLineInput> = emptyList())
@Serializable
data class UpdateSupplierInvoiceRequest(
    val invoice: SupplierInvoiceInput,
    val version: Long)
@Serializable
data class SupplierInvoiceLineDto(
    val id: Long,
    val lineNo: Int,
    val supplierItemCode: String? = null,
    val supplierItemName: String,
    val nomenclatureId: Long? = null,
    val nomenclatureCode: String? = null,
    val nomenclatureName: String? = null,
    val purchaseOrderLineId: Long? = null,
    val quantity: String,
    val unit: String,
    val unitPrice: String,
    val vatRate: String? = null,
    val vatAmount: String,
    val lineTotal: String)
@Serializable
data class SupplierInvoiceDto(
    val id: Long,
    val number: String,
    val invoiceDate: String,
    val supplierId: Long,
    val supplierName: String? = null,
    val purchaseOrderId: Long? = null,
    val purchaseOrderNumber: String? = null,
    val documentId: Long,
    val documentNumber: String? = null,
    val fileName: String? = null,
    val supplierInn: String? = null,
    val supplierKpp: String? = null,
    val currency: String = "RUB",
    val pricesIncludeVat: Boolean = false,
    val netTotal: String,
    val vatTotal: String,
    val grossTotal: String,
    val validUntil: String? = null,
    /** Срок действия истёк (на сервере, по текущей дате). */
    val expired: Boolean = false,
    val paymentTerms: String? = null,
    val prepaymentPct: String? = null,
    val leadTimeDays: Int? = null,
    val leadTimeKind: LeadTimeKind? = null,
    val deliveryTerms: String? = null,
    val paymentPurpose: String? = null,
    val supplierManager: String? = null,
    val note: String? = null,
    val status: SupplierInvoiceStatus = SupplierInvoiceStatus.DRAFT,
    val acceptedDiscrepancyReason: String? = null,
    val checkedBy: Long? = null,
    val checkedAt: String? = null,
    val cancelReason: String? = null,
    /** Поступление на склад, оформленное по счёту (действующее, не отменённое). */
    val receiptId: Long? = null,
    val receiptNumber: String? = null,
    val receiptStatus: ReceiptStatus? = null,
    val createdBy: Long,
    val createdAt: String? = null,
    val version: Long = 0,
    val lines: List<SupplierInvoiceLineDto> = emptyList())
@Serializable
data class SupplierInvoiceIssueDto(
    val code: String,
    val severity: InvoiceIssueSeverity,
    val lineNo: Int? = null,
    val message: String)
@Serializable
data class SupplierInvoiceCheckDto(
    val invoiceId: Long,
    val issues: List<SupplierInvoiceIssueDto>,
    /** Нет ошибок: сверку можно подтвердить (возможно, с обоснованием). */
    val canConfirm: Boolean,
    val requiresReason: Boolean)
@Serializable
data class ConfirmSupplierInvoiceCheckRequest(
    val version: Long,
    /** Обязательно, если есть замечания уровня REQUIRES_REASON. */
    val acceptReason: String? = null)
@Serializable
data class SupplierInvoiceActionRequest(
    val version: Long)
@Serializable
data class CancelSupplierInvoiceRequest(
    val version: Long,
    val reason: String)
@Serializable
data class CreateReceiptFromInvoiceRequest(
    val warehouseId: Long,
    val version: Long,
    val expectedAt: String? = null,
    val note: String? = null)
@Serializable
data class SupplierInvoiceHistoryDto(
    val id: Long,
    val action: String,
    val fromStatus: String? = null,
    val toStatus: String? = null,
    val reason: String? = null,
    val changedBy: Long,
    val changedAt: String? = null)
@Serializable
data class AcceptReceiptLineInput(
    val lineId: Long,
    val receivedQuantity: String,
    val locationId: Long,
    val lotNumber: String? = null,
    val discrepancyReason: String? = null)
@Serializable
data class AcceptReceiptLinesRequest(
    val version: Long,
    val lines: List<AcceptReceiptLineInput>)
@Serializable
data class SupplierInvoiceAutofillLineDto(
    val lineNo: Int,
    val supplierItemCode: String = "",
    val supplierItemName: String,
    val quantity: String,
    val unit: String,
    val unitPrice: String,
    val vatRate: String = "20",
    val vatAmount: String = "",
    val lineTotal: String = "")
@Serializable
data class SupplierInvoiceAutofillDto(
    val number: String? = null,
    val invoiceDate: String? = null,
    val validUntil: String? = null,
    val supplierInn: String? = null,
    val supplierKpp: String? = null,
    val suggestedSupplierId: Long? = null,
    val suggestedSupplierName: String? = null,
    val paymentTerms: String? = null,
    val prepaymentPct: String? = null,
    val leadTimeDays: String? = null,
    val leadTimeWorking: Boolean? = null,
    val deliveryTerms: String? = null,
    val supplierManager: String? = null,
    val pricesIncludeVat: Boolean? = null,
    val extractedText: String = "",
    val lines: List<SupplierInvoiceAutofillLineDto> = emptyList())
@Serializable
data class SupplierInvoicePreviewDto(
    val invoiceId: Long,
    val number: String,
    val fileName: String,
    val htmlContent: String)
```

## [TaskChatWorkspaceDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/TaskChatWorkspaceDtos.kt#L1)

```kotlin
@Serializable
enum class TaskChatListFilter {
    ALL,
    UNREAD,
    MENTIONS,
    PINNED}
@Serializable
data class TaskChatListItemDto(
    val taskId: Long,
    val number: String,
    val title: String,
    val status: String,
    val priority: String,
    val assigneeId: Long? = null,
    val lastMessageId: Long? = null,
    val lastMessageSnippet: String? = null,
    val lastMessageAuthor: String? = null,
    val lastMessageAt: String? = null,
    val unreadCount: Int = 0,
    val mentionCount: Int = 0,
    val isPinned: Boolean = false)
@Serializable
data class MarkChatReadRequest(
    val lastReadMessageId: Long)
@Serializable
data class ReactionRequest(
    val emoji: String)
@Serializable
data class ChatSearchResultDto(
    val messageId: Long,
    val taskId: Long,
    val content: String,
    val createdAt: String,
    val author: ChatAuthorDto? = null)
```

## [TaskDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/TaskDtos.kt#L1)

```kotlin
@Serializable
enum class TaskArea {
    PERSONAL,
    PROJECT,
    DEPARTMENT}
@Serializable
enum class TaskStatus {
    NEW,
    ASSIGNED,
    IN_PROGRESS,
    BLOCKED,
    ON_REVIEW,
    REWORK,
    CLOSED,
    CANCELLED}
@Serializable
enum class TaskPriority {
    LOW,
    NORMAL,
    HIGH,
    CRITICAL}
@Serializable
enum class TaskWorkType {
    GENERAL,
    REVIEWED}
@Serializable
enum class TaskParticipantRole {
    INITIATOR,
    ASSIGNEE,
    COEXECUTOR,
    OBSERVER,
    REVIEWER}
@Serializable
enum class ReviewDecision {
    ACCEPT,
    RETURN}
@Serializable
data class TaskDto(
    val id: Long,
    val number: String,
    val area: TaskArea,
    val status: TaskStatus,
    val type: TaskWorkType,
    val title: String,
    val description: String? = null,
    val acceptanceCriteria: String? = null,
    val result: String? = null,
    val initiatorId: Long,
    val assigneeId: Long? = null,
    val reviewerId: Long? = null,
    val coexecutorIds: List<Long> = emptyList(),
    val observerIds: List<Long> = emptyList(),
    val projectId: Long? = null,
    val departmentId: Long? = null,
    val dueDate: String? = null,
    val plannedStartAt: String? = null,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val blockedReason: String? = null,
    val blockedBy: Long? = null,
    val blockedAt: String? = null,
    val unblockResponsibleId: Long? = null,
    val closedAt: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0)
@Serializable
data class CreateTaskRequest(
    val title: String,
    val description: String? = null,
    val area: TaskArea,
    val type: TaskWorkType,
    val projectId: Long? = null,
    val departmentId: Long? = null,
    val assigneeId: Long? = null,
    val reviewerId: Long? = null,
    val coexecutorIds: List<Long> = emptyList(),
    val observerIds: List<Long> = emptyList(),
    val dueDate: String? = null,
    val plannedStartAt: String? = null,
    val priority: TaskPriority? = TaskPriority.NORMAL,
    val acceptanceCriteria: String? = null)
@Serializable
data class AssignTaskRequest(
    val assigneeId: Long,
    val version: Long)
@Serializable
data class TaskCommandRequest(
    val version: Long)
@Serializable
data class SubmitResultRequest(
    val result: String,
    val version: Long)
@Serializable
data class ReviewTaskRequest(
    val decision: ReviewDecision,
    val reason: String? = null,
    val version: Long)
@Serializable
data class BlockTaskRequest(
    val reason: String,
    val unblockResponsibleId: Long? = null,
    val version: Long)
@Serializable
data class ReopenTaskRequest(
    val reason: String,
    val version: Long)
@Serializable
data class CancelTaskRequest(
    val reason: String,
    val version: Long)
```

## [UserDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/UserDtos.kt#L1)

```kotlin
@Serializable
data class UserDto(
    val id: Long,
    val login: String,
    val fullName: String,
    val email: String? = null,
    val departmentId: Long? = null,
    val active: Boolean = true,
    val createdAt: String? = null,
    val version: Long = 0,
    val permissions: List<String> = emptyList(),
    val roleIds: List<Long> = emptyList())
@Serializable
data class UserOptionDto(
    val id: Long,
    val fullName: String)
@Serializable
data class CreateUserRequest(
    val login: String,
    val password: String,
    val fullName: String,
    val email: String? = null,
    val departmentId: Long? = null,
    val roleIds: List<Long> = emptyList())
@Serializable
data class UpdateUserRequest(
    val fullName: String? = null,
    val email: String? = null,
    val departmentId: Long? = null,
    val roleIds: List<Long>? = null,
    val active: Boolean? = null,
    val version: Long)
@Serializable
data class UpdateOwnProfileRequest(
    val fullName: String,
    val email: String? = null,
    val version: Long)
@Serializable
data class AdminResetPasswordRequest(
    val newPassword: String,
    val version: Long)
```

## [WmsDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/WmsDtos.kt#L1)

```kotlin
@Serializable
enum class StorageLocationKind {
    ZONE,
    CELL}
@Serializable
enum class StorageLocationPurpose {
    STORAGE,
    RECEIVING,
    SHIPPING,
    QUARANTINE,
    DEFECT,
    TEMPORARY}
@Serializable
enum class NomenclatureType {
    RAW_MATERIAL,
    MATERIAL,
    PURCHASED_COMPONENT,
    STANDARD_PRODUCT,
    OWN_UNIT,
    ASSEMBLY,
    FINISHED_PRODUCT,
    TOOL,
    EQUIPMENT,
    CONSUMABLE,
    SERVICE,
    KIT}
@Serializable
enum class BarcodePackageType {
    UNIT,
    PACKAGE}
@Serializable
enum class ReceiptSourceType {
    PURCHASE_ORDER,
    INVOICE,
    DELIVERY_NOTE,
    RETURN,
    TRANSFER,
    INITIAL_STOCK,
    OTHER}
@Serializable
enum class ReceiptDiscrepancyKind {
    /** Принято меньше ожидаемого: остаток не закрыт, недопоставка видна. */
    SHORTAGE,}
@Serializable
enum class ReceiptStatus {
    DRAFT,
    IN_PROGRESS,
    POSTED,
    CANCELLED}
@Serializable
enum class ReservationReasonType {
    PROJECT,
    PRODUCTION_ORDER,
    STOCKPILE,
    REPAIR,
    DEPARTMENT_TASK,
    OTHER}
@Serializable
enum class ReservationStatus {
    ACTIVE,
    FULFILLED,
    RELEASED,
    CANCELLED}
@Serializable
enum class ReservationHistoryAction {
    CREATED,
    CHANGED,
    ISSUED,
    FULFILLED,
    RELEASED,
    CANCELLED}
@Serializable
data class WarehouseDto(
    val id: Long,
    val code: String,
    val name: String,
    val address: String? = null,
    val active: Boolean = true,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0)
@Serializable
data class CreateWarehouseRequest(
    val code: String,
    val name: String,
    val address: String? = null)
@Serializable
data class StorageLocationDto(
    val id: Long,
    val warehouseId: Long,
    val parentId: Long? = null,
    val code: String,
    val name: String,
    val kind: StorageLocationKind,
    val purpose: StorageLocationPurpose = StorageLocationPurpose.STORAGE,
    val capacity: String? = null,
    val active: Boolean = true,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0)
@Serializable
data class CreateStorageLocationRequest(
    val warehouseId: Long,
    val parentId: Long? = null,
    val code: String,
    val name: String,
    val kind: StorageLocationKind,
    val purpose: StorageLocationPurpose = StorageLocationPurpose.STORAGE,
    val capacity: String? = null)
@Serializable
data class NomenclatureBarcodeDto(
    val id: Long,
    val barcode: String,
    val packageType: BarcodePackageType = BarcodePackageType.UNIT,
    val quantityInPackage: String = "1")
@Serializable
data class CreateNomenclatureBarcodeRequest(
    val barcode: String,
    val packageType: BarcodePackageType = BarcodePackageType.UNIT,
    val quantityInPackage: String = "1")
@Serializable
data class NomenclatureDto(
    val id: Long,
    val code: String,
    val name: String,
    val description: String? = null,
    val type: NomenclatureType,
    val unit: String,
    val lotTracked: Boolean = false,
    val serialTracked: Boolean = false,
    val minStock: String = "0",
    val safetyStock: String = "0",
    val leadTimeDays: Int = 0,
    val archived: Boolean = false,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val barcodes: List<NomenclatureBarcodeDto> = emptyList(),
    // Атрибуты карточки (§8.2, D-63). Масса — кг, габариты — мм.
    val categoryId: Long? = null,
    val article: String? = null,
    val manufacturer: String? = null,
    val manufacturerModel: String? = null,
    val weightKg: String? = null,
    val lengthMm: String? = null,
    val widthMm: String? = null,
    val heightMm: String? = null,
    val storageConditions: String? = null,
    val productModelId: Long? = null,
    val minOrderQty: String = "1",
    val orderMultiple: String = "1")
@Serializable
data class LotDto(
    val id: Long,
    val nomenclatureId: Long,
    val lotNumber: String,
    val manufactureDate: String? = null,
    val expiryDate: String? = null,
    val createdAt: String? = null)
@Serializable
data class SerialItemDto(
    val id: Long,
    val nomenclatureId: Long,
    val lotId: Long? = null,
    val serialNumber: String,
    val createdAt: String? = null,
    val calibrationDate: String? = null,
    val calibrationExpiryDate: String? = null)
@Serializable
data class UpdateSerialCalibrationRequest(
    val calibrationDate: String? = null,
    val calibrationExpiryDate: String? = null)
@Serializable
data class SuggestLocationDto(
    val warehouseId: Long,
    val nomenclatureId: Long,
    val locationId: Long? = null,
    val locationCode: String? = null,
    val zoneCode: String? = null,
    val usageCount: Int = 0)
@Serializable
enum class StockMovementType {
    RECEIPT,
    ISSUE,
    RETURN,
    WRITE_OFF,
    TRANSFER,
    ADJUSTMENT_IN,
    ADJUSTMENT_OUT}
@Serializable
data class StockMovementDto(
    val id: Long,
    val type: StockMovementType,
    val nomenclatureId: Long,
    val lotNumber: String? = null,
    val serialNumber: String? = null,
    val fromLocationCode: String? = null,
    val toLocationCode: String? = null,
    val quantity: String,
    val documentType: String,
    val documentId: Long,
    val note: String? = null,
    val createdBy: Long,
    val createdByName: String,
    val createdAt: String? = null,
    /** Номер документа-основания (WOF-2026-00001); null, если документ не найден. */
    val documentNumber: String? = null)
@Serializable
data class NomenclatureDetailsDto(
    val item: NomenclatureDto,
    val physicalQty: String = "0",
    val reservedQty: String = "0",
    val availableQty: String = "0",
    val stock: List<StockBalanceDto> = emptyList(),
    val lots: List<LotDto> = emptyList(),
    val serials: List<SerialItemDto> = emptyList(),
    val movements: List<StockMovementDto> = emptyList())
@Serializable
data class CreateNomenclatureRequest(
    val code: String,
    val name: String,
    val description: String? = null,
    val type: NomenclatureType,
    val unit: String,
    val lotTracked: Boolean = false,
    val serialTracked: Boolean = false,
    val minStock: String = "0",
    val safetyStock: String = "0",
    val leadTimeDays: Int = 0,
    val barcodes: List<CreateNomenclatureBarcodeRequest> = emptyList())
@Serializable
data class UpdateNomenclatureThresholdsRequest(
    val minStock: String = "0",
    val safetyStock: String = "0",
    val leadTimeDays: Int = 0,
    val version: Long)
@Serializable
data class NomenclatureUnitConversionDto(
    val id: Long,
    val nomenclatureId: Long,
    val fromUnit: String,
    val toUnit: String,
    val factor: String)
@Serializable
data class CreateUnitConversionRequest(
    val fromUnit: String,
    val toUnit: String,
    val factor: String)
@Serializable
data class NomenclatureAnalogDto(
    val id: Long,
    val nomenclatureId: Long,
    val analogNomenclatureId: Long,
    val analogCode: String = "",
    val analogName: String = "",
    val conversionFactor: String = "1",
    val applicabilityCondition: String? = null,
    val priority: Int = 1,
    val active: Boolean = true,
    val requiresApproval: Boolean = false)
@Serializable
data class CreateNomenclatureAnalogRequest(
    val analogNomenclatureId: Long,
    val conversionFactor: String = "1",
    val applicabilityCondition: String? = null,
    val priority: Int = 1,
    val requiresApproval: Boolean = false)
@Serializable
data class StockBalanceDto(
    val id: Long,
    val warehouseId: Long,
    val locationId: Long,
    val locationCode: String,
    val locationPurpose: StorageLocationPurpose,
    val nomenclatureId: Long,
    val lotId: Long? = null,
    val lotNumber: String? = null,
    val serialId: Long? = null,
    val serialNumber: String? = null,
    val physicalQty: String,
    val reservedQty: String,
    val availableQty: String,
    val inTransitQty: String = "0",
    val version: Long = 0)
@Serializable
enum class ReceiptQcStatus {
    PENDING,
    PASSED,
    PARTIAL,
    FAILED}
@Serializable
data class ReceiptQcLineInput(
    val receiptLineId: Long,
    val acceptedQty: String,
    val quarantineQty: String = "0",
    val defectQty: String = "0",
    val defectReason: String? = null)
@Serializable
data class InspectReceiptQcRequest(
    val comment: String? = null,
    val lines: List<ReceiptQcLineInput>)
@Serializable
data class ReceiptQcLineDto(
    val id: Long,
    val receiptLineId: Long,
    val nomenclatureId: Long,
    val nomenclatureCode: String,
    val nomenclatureName: String,
    val receivedQty: String,
    val acceptedQty: String,
    val quarantineQty: String,
    val defectQty: String,
    val defectReason: String? = null)
@Serializable
data class ReceiptQcDto(
    val id: Long,
    val receiptId: Long,
    val status: ReceiptQcStatus,
    val inspectorId: Long? = null,
    val inspectedAt: String? = null,
    val comment: String? = null,
    val version: Long = 0,
    val lines: List<ReceiptQcLineDto> = emptyList())
@Serializable
data class LowStockItemDto(
    val nomenclatureId: Long,
    val code: String,
    val name: String,
    val unit: String,
    val minStock: String,
    val safetyStock: String,
    val availableQty: String,
    val deficitQty: String)
@Serializable
data class ReceiptLineInput(
    val lineNo: Int,
    val nomenclatureId: Long,
    val expectedQuantity: String,
    val receivedQuantity: String? = null,
    val lotNumber: String? = null,
    val locationId: Long,
    val note: String? = null,
    /** Позиция заказа поставщику, которую закрывает строка приёмки. */
    val purchaseOrderLineId: Long? = null,
    /** Обоснование расхождения, если принято не столько, сколько ожидалось. */
    val discrepancyReason: String? = null)
@Serializable
data class CreateReceiptRequest(
    val sourceType: ReceiptSourceType,
    /** Свободное описание основания, если документ ещё не заведён. */
    val sourceRef: String? = null,
    /** Номер документа-основания: накладная, УПД, счёт. */
    val sourceDocumentNo: String? = null,
    /** Дата документа-основания. */
    val sourceDocumentDate: String? = null,
    /** Заказ поставщику, по которому идёт приёмка. */
    val purchaseOrderId: Long? = null,
    /** Поставка заказа, если приёмка закрывает конкретную поставку. */
    val purchaseDeliveryId: Long? = null,
    val warehouseId: Long,
    val expectedAt: String? = null,
    val note: String? = null,
    val lines: List<ReceiptLineInput>)
@Serializable
data class LinkReceiptRequest(
    val purchaseOrderId: Long? = null,
    val purchaseDeliveryId: Long? = null,
    val sourceDocumentNo: String? = null,
    val reason: String,
    val version: Long)
@Serializable
data class PostReceiptRequest(
    val version: Long)
@Serializable
data class ReceiptLineDto(
    val id: Long,
    val lineNo: Int,
    val nomenclatureId: Long,
    val nomenclatureCode: String? = null,
    val nomenclatureName: String? = null,
    val expectedQuantity: String,
    val receivedQuantity: String,
    val lotId: Long? = null,
    val locationId: Long? = null,
    val note: String? = null,
    /** Расхождение по строке: вид, величина и обоснование. */
    val discrepancyKind: ReceiptDiscrepancyKind? = null,
    val discrepancyQuantity: String? = null,
    val discrepancyReason: String? = null,
    val purchaseOrderLineId: Long? = null,
    val autoReservedQuantity: String = "0")
@Serializable
data class ReceiptDto(
    val id: Long,
    val number: String,
    val sourceType: ReceiptSourceType,
    val sourceRef: String? = null,
    val sourceDocumentNo: String? = null,
    val sourceDocumentDate: String? = null,
    val purchaseOrderId: Long? = null,
    val purchaseOrderNumber: String? = null,
    val purchaseDeliveryId: Long? = null,
    val purchaseDeliveryNumber: String? = null,
    val warehouseId: Long,
    val status: ReceiptStatus = ReceiptStatus.DRAFT,
    val expectedAt: String? = null,
    val note: String? = null,
    val postedAt: String? = null,
    val postedBy: Long? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val lines: List<ReceiptLineDto> = emptyList(),
    /** Связи, добавленные после проведения: заказ или накладная, пришедшие позже. */
    val links: List<ReceiptLinkDto> = emptyList(),
    /** Есть ли по документу расхождения «ожидалось / принято». */
    val hasDiscrepancies: Boolean = false,
    /** Счёт поставщика, по которому снабжение оформило поступление (D-61). */
    val supplierInvoiceId: Long? = null,
    val supplierInvoiceNumber: String? = null,
    val projectReservations: List<ReceiptProjectReservationSummaryDto> = emptyList())
@Serializable
data class ReceiptLinkDto(
    val id: Long,
    val receiptId: Long,
    val purchaseOrderId: Long? = null,
    val purchaseOrderNumber: String? = null,
    val purchaseDeliveryId: Long? = null,
    val purchaseDeliveryNumber: String? = null,
    /** Номер документа, пришедшего позже: накладная, УПД, счёт. */
    val sourceDocumentNo: String? = null,
    val reason: String,
    val linkedBy: Long,
    val linkedAt: String? = null)
@Serializable
data class ExpectedReceiptLineDto(
    val orderId: Long,
    val orderNumber: String,
    val orderStatus: String,
    val orderLineId: Long,
    val lineNo: Int,
    val nomenclatureId: Long,
    val nomenclatureCode: String? = null,
    val nomenclatureName: String? = null,
    val orderedQuantity: String,
    val deliveredQuantity: String,
    val acceptedQuantity: String,
    val expectedRemaining: String,
    val notAcceptedQuantity: String,
    val supplierName: String? = null,
    val demandNumbers: List<String> = emptyList(),
    val isPaid: Boolean = false,
    val paidAt: String? = null,
    val offerId: Long? = null,
    val invoiceDocumentId: Long? = null,
    val unit: String? = null,
    val invoiceNo: String? = null,
    val projectId: Long? = null,
    val projectNumber: String? = null,
    val projectName: String? = null)
@Serializable
data class QuickReceiveOrderRequest(
    val orderId: Long,
    val warehouseId: Long,
    val locationId: Long,
    val note: String? = null)
@Serializable
data class ReceiveOrderItemLineInput(
    val orderLineId: Long,
    val receivedQuantity: String)
@Serializable
data class ReceiveOrderItemsRequest(
    val orderId: Long,
    val warehouseId: Long,
    val locationId: Long,
    val lines: List<ReceiveOrderItemLineInput>,
    val note: String? = null)
@Serializable
data class ReceiptProjectReservationSummaryDto(
    val projectId: Long,
    val projectNumber: String,
    val projectName: String,
    val nomenclatureId: Long,
    val nomenclatureCode: String,
    val nomenclatureName: String,
    val unit: String,
    val receivedNow: String,
    val autoReservedNow: String,
    val totalReservedForProject: String,
    val totalRequiredForProject: String,
    val stillAwaitingOnOrder: String)
@Serializable
data class CreateReservationRequest(
    val reasonType: ReservationReasonType,
    val projectId: Long? = null,
    val taskId: Long? = null,
    val reasonNote: String? = null,
    val nomenclatureId: Long,
    val warehouseId: Long,
    val locationId: Long,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val quantity: String,
    val ownerId: Long? = null,
    val expiresAt: String? = null)
@Serializable
data class ReleaseReservationRequest(
    val version: Long,
    val reason: String? = null)
@Serializable
data class ReservationHistoryDto(
    val id: Long,
    val reservationId: Long,
    val action: ReservationHistoryAction,
    val fromStatus: ReservationStatus? = null,
    val toStatus: ReservationStatus? = null,
    val quantityBefore: String? = null,
    val quantityAfter: String? = null,
    val reason: String? = null,
    val changedBy: Long,
    val createdAt: String? = null)
@Serializable
data class ReservationDto(
    val id: Long,
    val number: String,
    val reasonType: ReservationReasonType,
    val projectId: Long? = null,
    val taskId: Long? = null,
    val reasonNote: String? = null,
    val nomenclatureId: Long,
    val warehouseId: Long,
    val locationId: Long? = null,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val quantity: String,
    val issuedQuantity: String = "0",
    val status: ReservationStatus = ReservationStatus.ACTIVE,
    val ownerId: Long,
    val expiresAt: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val history: List<ReservationHistoryDto> = emptyList())
```

## [WmsInventoryDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/WmsInventoryDtos.kt#L1)

```kotlin
@Serializable
enum class InventoryScopeType {
    WAREHOUSE,
    ZONE,
    CELL,
    NOMENCLATURE}
@Serializable
enum class InventoryStatus {
    DRAFT,
    BOOKED,
    COUNTING,
    DISCREPANCY,
    PAUSED,
    APPROVED,
    POSTED,
    CANCELLED}
@Serializable
enum class InventoryDiscrepancyKind {
    SURPLUS,
    SHORTAGE}
@Serializable
data class CreateInventoryRequest(
    val warehouseId: Long,
    val scopeType: InventoryScopeType,
    val scopeLocationId: Long? = null,
    val scopeNomenclatureId: Long? = null,
    val note: String? = null,
    val idempotencyKey: String)
@Serializable
data class InventoryActionRequest(
    val version: Long,
    val idempotencyKey: String)
@Serializable
data class InventoryCountInput(
    val snapshotId: Long,
    val countedQuantity: String,
    val recount: Boolean = false,
    val note: String? = null)
@Serializable
data class SubmitInventoryCountsRequest(
    val version: Long,
    val counts: List<InventoryCountInput>,
    val idempotencyKey: String)
@Serializable
data class CancelInventoryRequest(
    val version: Long,
    val reason: String,
    val idempotencyKey: String)
@Serializable
data class InventorySnapshotDto(
    val id: Long,
    val inventoryId: Long,
    val locationId: Long,
    val nomenclatureId: Long,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val bookQuantity: String,
    val countedQuantity: String? = null,
    val countedAt: String? = null,
    val recount: Boolean = false)
@Serializable
data class InventoryDiscrepancyDto(
    val id: Long,
    val inventoryId: Long,
    val snapshotId: Long,
    val locationId: Long,
    val nomenclatureId: Long,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val bookQuantity: String,
    val countedQuantity: String,
    val discrepancy: String,
    val kind: InventoryDiscrepancyKind? = null,
    val note: String? = null)
@Serializable
data class InventoryDto(
    val id: Long,
    val number: String,
    val warehouseId: Long,
    val scopeType: InventoryScopeType,
    val scopeLocationId: Long? = null,
    val scopeNomenclatureId: Long? = null,
    val status: InventoryStatus = InventoryStatus.DRAFT,
    val note: String? = null,
    val bookedAt: String? = null,
    val bookedBy: Long? = null,
    val countedAt: String? = null,
    val countedBy: Long? = null,
    val approvedAt: String? = null,
    val approvedBy: Long? = null,
    val postedAt: String? = null,
    val postedBy: Long? = null,
    val pausedAt: String? = null,
    val pausedBy: Long? = null,
    val pausedFromStatus: InventoryStatus? = null,
    val cancelledAt: String? = null,
    val cancelReason: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val snapshot: List<InventorySnapshotDto> = emptyList(),
    val discrepancies: List<InventoryDiscrepancyDto> = emptyList())
```

## [WmsIssueDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/WmsIssueDtos.kt#L1)

```kotlin
@Serializable
enum class IssueStatus {
    DRAFT,
    ISSUED,
    RECEIVED,
    SHORTAGE,
    REFUSED,
    CANCELLED}
@Serializable
enum class ReturnStatus {
    DRAFT,
    RECEIVED,
    INSPECTED}
@Serializable
enum class ReturnInspection {
    PENDING,
    GOOD,
    DEFECT}
@Serializable
enum class ReturnInspectionDecision {
    GOOD,
    DEFECT}
@Serializable
data class IssueLineInput(
    val lineNo: Int,
    val nomenclatureId: Long,
    val requestedQuantity: String,
    val reservationId: Long? = null,
    val note: String? = null)
@Serializable
data class CreateIssueOrderRequest(
    val warehouseId: Long,
    val reasonType: ReservationReasonType,
    val projectId: Long? = null,
    val taskId: Long? = null,
    val reasonNote: String? = null,
    val recipientId: Long? = null,
    val note: String? = null,
    val lines: List<IssueLineInput>,
    val idempotencyKey: String)
@Serializable
data class IssuePickInput(
    val lineId: Long,
    val locationId: Long,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val quantity: String)
@Serializable
data class PickIssueRequest(
    val version: Long,
    val picks: List<IssuePickInput>,
    val idempotencyKey: String)
@Serializable
data class IssueActionRequest(
    val version: Long,
    val idempotencyKey: String)
@Serializable
data class RefuseIssueRequest(
    val version: Long,
    val reason: String,
    val idempotencyKey: String)
@Serializable
data class IssuePickDto(
    val id: Long,
    val issueLineId: Long,
    val locationId: Long,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val quantity: String,
    val pickedBy: Long,
    val createdAt: String? = null)
@Serializable
data class IssueLineDto(
    val id: Long,
    val lineNo: Int,
    val nomenclatureId: Long,
    val requestedQuantity: String,
    val reservationId: Long? = null,
    val issuedQuantity: String = "0",
    val note: String? = null,
    val picks: List<IssuePickDto> = emptyList())
@Serializable
data class IssueOrderDto(
    val id: Long,
    val number: String,
    val warehouseId: Long,
    val reasonType: ReservationReasonType,
    val projectId: Long? = null,
    val taskId: Long? = null,
    val reasonNote: String? = null,
    val recipientId: Long,
    val status: IssueStatus = IssueStatus.DRAFT,
    val note: String? = null,
    val issuedAt: String? = null,
    val issuedBy: Long? = null,
    val confirmedAt: String? = null,
    val confirmedBy: Long? = null,
    val refusalReason: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val lines: List<IssueLineDto> = emptyList())
@Serializable
data class ReturnLineInput(
    val issueLineId: Long,
    val quantity: String,
    val lotId: Long? = null,
    val serialId: Long? = null)
@Serializable
data class CreateReturnOrderRequest(
    val issueOrderId: Long,
    val quarantineLocationId: Long,
    val returnedById: Long? = null,
    val reason: String,
    val lines: List<ReturnLineInput>,
    val idempotencyKey: String)
@Serializable
data class ReturnActionRequest(
    val version: Long,
    val idempotencyKey: String)
@Serializable
data class InspectReturnLineRequest(
    val version: Long,
    val decision: ReturnInspectionDecision,
    val targetLocationId: Long? = null,
    val note: String? = null,
    val idempotencyKey: String)
@Serializable
data class ReturnLineDto(
    val id: Long,
    val returnOrderId: Long,
    val issueLineId: Long,
    val quantity: String,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val inspection: ReturnInspection = ReturnInspection.PENDING,
    val inspectedAt: String? = null,
    val inspectedBy: Long? = null,
    val targetLocationId: Long? = null,
    val inspectionNote: String? = null)
@Serializable
data class ReturnOrderDto(
    val id: Long,
    val number: String,
    val issueOrderId: Long,
    val warehouseId: Long,
    val quarantineLocationId: Long,
    val status: ReturnStatus = ReturnStatus.DRAFT,
    val returnedBy: Long,
    val reason: String,
    val receivedAt: String? = null,
    val receivedBy: Long? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val lines: List<ReturnLineDto> = emptyList())
```

## [WmsTransferDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/WmsTransferDtos.kt#L1)

```kotlin
@Serializable
enum class TransferKind {
    INTERNAL,
    INTER_WAREHOUSE}
@Serializable
enum class TransferStatus {
    CREATED,
    SHIPPED,
    IN_TRANSIT,
    RECEIVED,
    DISCREPANCY,
    CANCELLED}
@Serializable
enum class TransferEventAction {
    CREATED,
    SHIPPED,
    IN_TRANSIT,
    RECEIVED,
    DISCREPANCY,
    CANCELLED}
@Serializable
data class CreateTransferRequest(
    val kind: TransferKind,
    val fromWarehouseId: Long,
    val fromLocationId: Long,
    val toWarehouseId: Long,
    val toLocationId: Long,
    val nomenclatureId: Long,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val quantity: String,
    val note: String? = null,
    val idempotencyKey: String)
@Serializable
data class ShipTransferRequest(
    val version: Long,
    val idempotencyKey: String)
@Serializable
data class MarkTransferInTransitRequest(
    val version: Long,
    val idempotencyKey: String)
@Serializable
data class ReceiveTransferRequest(
    val version: Long,
    val receivedQuantity: String,
    val note: String? = null,
    val idempotencyKey: String)
@Serializable
data class CancelTransferRequest(
    val version: Long,
    val reason: String,
    val idempotencyKey: String)
@Serializable
data class TransferEventDto(
    val id: Long,
    val transferId: Long,
    val action: TransferEventAction,
    val fromStatus: TransferStatus? = null,
    val toStatus: TransferStatus? = null,
    val quantity: String? = null,
    val discrepancyQuantity: String? = null,
    val note: String? = null,
    val changedBy: Long,
    val createdAt: String? = null)
@Serializable
data class TransferDto(
    val id: Long,
    val number: String,
    val kind: TransferKind,
    val fromWarehouseId: Long,
    val fromLocationId: Long,
    val toWarehouseId: Long,
    val toLocationId: Long,
    val transitLocationId: Long? = null,
    val nomenclatureId: Long,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val quantity: String,
    val receivedQuantity: String? = null,
    val discrepancyQuantity: String? = null,
    val status: TransferStatus = TransferStatus.CREATED,
    val note: String? = null,
    val shippedAt: String? = null,
    val shippedBy: Long? = null,
    val receivedAt: String? = null,
    val receivedBy: Long? = null,
    val cancelledAt: String? = null,
    val cancelledBy: Long? = null,
    val cancelReason: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val events: List<TransferEventDto> = emptyList())
```

## [WmsWriteOffDtos:1](../../core/src/commonMain/kotlin/org/example/project/dto/WmsWriteOffDtos.kt#L1)

```kotlin
@Serializable
enum class WriteOffReasonType {
    DAMAGE,
    DEFECT,
    EXPIRY,
    LOSS,
    NATURAL_WASTAGE,
    TECHNOLOGICAL,
    OTHER}
@Serializable
enum class WriteOffStatus {
    DRAFT,
    PENDING_APPROVAL,
    APPROVED,
    POSTED,
    CANCELLED}
@Serializable
data class WriteOffLineInput(
    val lineNo: Int,
    val nomenclatureId: Long,
    val locationId: Long,
    val quantity: String,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val note: String? = null)
@Serializable
data class CreateWriteOffRequest(
    val warehouseId: Long,
    val reasonType: WriteOffReasonType,
    val reasonNote: String,
    val note: String? = null,
    val lines: List<WriteOffLineInput>,
    val idempotencyKey: String)
@Serializable
data class WriteOffActionRequest(
    val version: Long,
    val idempotencyKey: String)
@Serializable
data class CancelWriteOffRequest(
    val version: Long,
    val reason: String,
    val idempotencyKey: String)
@Serializable
data class WriteOffLineDto(
    val id: Long,
    val writeOffId: Long,
    val lineNo: Int,
    val nomenclatureId: Long,
    val locationId: Long,
    val lotId: Long? = null,
    val serialId: Long? = null,
    val quantity: String,
    val note: String? = null)
@Serializable
data class WriteOffDto(
    val id: Long,
    val number: String,
    val warehouseId: Long,
    val reasonType: WriteOffReasonType,
    val reasonNote: String,
    val status: WriteOffStatus = WriteOffStatus.DRAFT,
    val totalQuantity: String,
    val overLimit: Boolean = false,
    val limitQuantity: String? = null,
    val approvalRouteId: Long? = null,
    val approvedAt: String? = null,
    val approvedBy: Long? = null,
    val postedAt: String? = null,
    val postedBy: Long? = null,
    val cancelledAt: String? = null,
    val cancelReason: String? = null,
    val createdAt: String? = null,
    val createdBy: Long,
    val version: Long = 0,
    val lines: List<WriteOffLineDto> = emptyList())
@Serializable
data class WriteOffLimitDto(
    val warehouseId: Long,
    val limitQuantity: String)
@Serializable
data class SetWriteOffLimitRequest(
    val limitQuantity: String)
```

