package org.supply.chat.api

import jakarta.validation.constraints.NotBlank

/**
 * Публичные DTO и перечисления вертикального среза `chat`:
 * - Задачи чата: F068–F081
 * - Беседы и мессенджер: F086–F113
 * - Поток ERP-событий: F142
 * - Уведомления: F183–F186
 * - Web Push: F272–F274
 * - Единое рабочее пространство чатов: F348–F349
 *
 * Идентификаторы bigint и версии сериализуются десятичными строками (docs/rewrite/09).
 */

enum class ChatMessageType {
    USER, SYSTEM
}

enum class ConversationKind {
    DIRECT, GROUP, PROJECT
}

enum class ConversationParticipantRole {
    OWNER, ADMIN, MEMBER
}

enum class PresenceStatus {
    ONLINE, AWAY, DND, OFFLINE
}

enum class ChatWorkspaceKind {
    TASK, CONVERSATION
}

enum class ChatWorkspaceFilter {
    ALL, UNREAD, PINNED, MENTIONED, ARCHIVED
}

data class ChatAttachmentDto(
    val id: String,
    val fileName: String,
    val mimeType: String?,
    val sizeBytes: String,
    val uploadedBy: String,
    val uploadedAt: String
)

data class ReactionSummaryDto(
    val emoji: String,
    val count: Int,
    val reactedByMe: Boolean,
    val userIds: List<String> = emptyList()
)

data class ChatMessageDto(
    val id: String,
    val taskId: String,
    val authorId: String?,
    val authorName: String?,
    val type: ChatMessageType,
    val content: String,
    val createdAt: String,
    val editedAt: String? = null,
    val revokedAt: String? = null,
    val revokedBy: String? = null,
    val replyToMessageId: String? = null,
    val forwardedFromTaskId: String? = null,
    val forwardedFromMessageId: String? = null,
    val mentionedUserIds: List<String> = emptyList(),
    val reactions: List<ReactionSummaryDto> = emptyList(),
    val attachments: List<ChatAttachmentDto> = emptyList(),
    val version: String
)

data class ChatMessagePageDto(
    val items: List<ChatMessageDto>,
    val nextCursor: String? = null,
    val hasMore: Boolean = false
)

data class ChatSearchResultDto(
    val message: ChatMessageDto,
    val snippet: String
)

data class TaskChatListItemDto(
    val taskId: String,
    val taskNumber: String,
    val taskTitle: String,
    val taskStatus: String,
    val unreadCount: Int,
    val isPinned: Boolean,
    val muted: Boolean,
    val archived: Boolean,
    val lastMessageId: String? = null,
    val lastMessagePreview: String? = null,
    val lastMessageAt: String? = null
)

data class SendChatMessageRequest(
    val content: String = "",
    val idempotencyKey: String? = null,
    val replyToMessageId: String? = null
)

data class AddSystemEventRequest(
    @field:NotBlank(message = "Текст события не может быть пустым")
    val content: String
)

data class EditMessageRequest(
    @field:NotBlank(message = "Текст сообщения не может быть пустым")
    val content: String,
    val version: String? = null
)

data class RevokeMessageRequest(
    val version: String? = null
)

data class ForwardMessageRequest(
    @field:NotBlank(message = "Целевой диалог не указан")
    val targetId: String,
    val comment: String? = null
)

data class MarkChatReadRequest(
    val lastReadMessageId: String
)

data class ConversationParticipantDto(
    val userId: String,
    val fullName: String,
    val login: String,
    val role: ConversationParticipantRole,
    val joinedAt: String
)

data class ConversationDto(
    val id: String,
    val kind: ConversationKind,
    val title: String?,
    val projectId: String?,
    val isSavedMessages: Boolean,
    val createdBy: String,
    val createdAt: String,
    val participants: List<ConversationParticipantDto> = emptyList(),
    val unreadCount: Int = 0,
    val pinned: Boolean = false,
    val muted: Boolean = false,
    val archived: Boolean = false,
    val lastMessagePreview: String? = null,
    val lastMessageAt: String? = null,
    val version: String
)

data class PollOptionDto(
    val id: String,
    val label: String,
    val sortOrder: Int,
    val voteCount: Int,
    val votedByMe: Boolean,
    val voterUserIds: List<String> = emptyList()
)

data class PollDto(
    val id: String,
    val question: String,
    val isAnonymous: Boolean,
    val isMultiple: Boolean,
    val totalVotes: Int,
    val options: List<PollOptionDto>
)

data class ConversationMessageDto(
    val id: String,
    val conversationId: String,
    val authorId: String?,
    val authorName: String?,
    val content: String,
    val createdAt: String,
    val editedAt: String? = null,
    val revokedAt: String? = null,
    val revokedBy: String? = null,
    val replyToMessageId: String? = null,
    val forwardedFromConversationId: String? = null,
    val forwardedFromMessageId: String? = null,
    val threadRootId: String? = null,
    val threadReplyCount: Int = 0,
    val isSilent: Boolean = false,
    val scheduledFor: String? = null,
    val deliveredAt: String? = null,
    val mentionedUserIds: List<String> = emptyList(),
    val reactions: List<ReactionSummaryDto> = emptyList(),
    val attachments: List<ChatAttachmentDto> = emptyList(),
    val poll: PollDto? = null,
    val version: String
)

data class ConversationMessagePageDto(
    val items: List<ConversationMessageDto>,
    val nextCursor: String? = null,
    val hasMore: Boolean = false
)

data class PinnedMessageDto(
    val id: String,
    val conversationId: String,
    val messageId: String,
    val pinnedBy: String,
    val pinnedAt: String,
    val contentPreview: String,
    val authorName: String?
)

data class CreateConversationRequest(
    val kind: ConversationKind,
    val title: String? = null,
    val projectId: String? = null,
    val participantIds: List<String> = emptyList()
)

data class UpdateConversationRequest(
    val title: String? = null,
    val version: String? = null
)

data class UpdateConversationMembersRequest(
    val addUserIds: List<String> = emptyList(),
    val removeUserIds: List<String> = emptyList(),
    val roleUpdates: Map<String, ConversationParticipantRole> = emptyMap()
)

data class ReactionRequest(
    @field:NotBlank(message = "Эмодзи обязательно")
    val emoji: String
)

data class CreatePollRequest(
    @field:NotBlank(message = "Вопрос опроса обязателен")
    val question: String,
    val options: List<String>,
    val isAnonymous: Boolean = false,
    val isMultiple: Boolean = false,
    val idempotencyKey: String? = null
)

data class VotePollRequest(
    val optionIds: List<String>
)

data class ScheduledMessageRequest(
    @field:NotBlank(message = "Текст сообщения не может быть пустым")
    val content: String,
    val scheduledFor: String? = null,
    val isSilent: Boolean = false,
    val idempotencyKey: String? = null
)

data class ConversationAiSummaryDto(
    val conversationId: String,
    val messageCount: Int,
    val summary: String,
    val keyPoints: List<String>,
    val generatedAt: String
)

data class UserPresenceDto(
    val userId: String,
    val fullName: String,
    val login: String,
    val status: PresenceStatus,
    val lastSeenAt: String?
)

data class UpdatePresenceRequest(
    val status: PresenceStatus
)

data class ConversationListItemDto(
    val kind: ChatWorkspaceKind,
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val unreadCount: Int,
    val mentionCount: Int,
    val pinned: Boolean,
    val muted: Boolean,
    val archived: Boolean,
    val lastMessageId: String? = null,
    val lastMessagePreview: String? = null,
    val lastMessageAt: String? = null
)

data class ConversationListPageDto(
    val items: List<ConversationListItemDto>,
    val nextCursor: String? = null
)

data class ConversationDialogStateRequest(
    val pinned: Boolean? = null,
    val muted: Boolean? = null,
    val archived: Boolean? = null
)

data class NotificationDto(
    val id: String,
    val userId: String,
    val type: String,
    val entityType: String,
    val entityId: String,
    val title: String,
    val isRead: Boolean,
    val createdAt: String
)

data class NotificationPageDto(
    val items: List<NotificationDto>,
    val unreadCount: Long,
    val nextCursor: String? = null,
    val hasMore: Boolean = false
)

data class PushPublicKeyResponse(
    val enabled: Boolean,
    val publicKey: String?
)

data class PushSubscriptionRequest(
    @field:NotBlank(message = "Endpoint обязателен")
    val endpoint: String,
    @field:NotBlank(message = "Ключ p256dh обязателен")
    val p256dh: String,
    @field:NotBlank(message = "Ключ auth обязателен")
    val auth: String
)

data class DeletePushSubscriptionRequest(
    val id: String? = null,
    val endpoint: String? = null
)

data class PushSubscriptionResponse(
    val id: String,
    val endpoint: String,
    val active: Boolean
)

data class DeletePushSubscriptionResponse(
    val deleted: Boolean
)

data class ChatWsEventDto(
    val seq: String,
    val eventId: String,
    val type: String,
    val resourceId: String,
    val actorUserId: String?,
    val version: String? = null,
    val occurredAt: String,
    val data: Map<String, Any?> = emptyMap()
)

data class PushDispatchReportDto(
    val processed: Int,
    val sent: Int,
    val retried: Int,
    val disabledGone: Int,
    val failed: Int
)

data class ScheduledDispatchReportDto(
    val delivered: Int
)
