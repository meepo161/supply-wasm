package org.supply.chat.internal

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.chat.api.ChatWorkspaceFilter
import org.supply.chat.api.ChatWorkspaceKind
import org.supply.chat.api.ConversationDialogStateRequest
import org.supply.chat.api.ConversationListItemDto
import org.supply.chat.api.ConversationListPageDto
import org.supply.platform.security.SubjectPrincipal

@Service
class ChatWorkspaceService(
    private val taskChatService: TaskChatService,
    private val conversationService: ConversationService
) {

    // --- F348: GET /api/v1/chat/workspace ---
    @Transactional(readOnly = true)
    fun listWorkspace(
        kind: ChatWorkspaceKind?,
        filter: ChatWorkspaceFilter?,
        query: String?,
        cursor: String?,
        limit: Int,
        principal: SubjectPrincipal
    ): ConversationListPageDto {
        val pageSize = ChatParsing.parseLimit(limit, defaultValue = 50, maxValue = 200)
        val combined = mutableListOf<ConversationListItemDto>()
        val normalizedQuery = query?.trim()?.lowercase().orEmpty()

        if (kind == null || kind == ChatWorkspaceKind.TASK) {
            taskChatService.listTaskChats(query, "ALL", 200, principal).forEach { t ->
                combined.add(
                    ConversationListItemDto(
                        kind = ChatWorkspaceKind.TASK,
                        id = t.taskId,
                        title = "${t.taskNumber} — ${t.taskTitle}",
                        subtitle = "Задача · ${t.taskStatus}",
                        unreadCount = t.unreadCount,
                        mentionCount = 0,
                        pinned = t.isPinned,
                        muted = t.muted,
                        archived = t.archived,
                        lastMessageId = t.lastMessageId,
                        lastMessagePreview = t.lastMessagePreview,
                        lastMessageAt = t.lastMessageAt
                    )
                )
            }
            // Also include archived task chats if requested
            if (filter == ChatWorkspaceFilter.ARCHIVED) {
                taskChatService.listTaskChats(query, "ARCHIVED", 200, principal).forEach { t ->
                    combined.add(
                        ConversationListItemDto(
                            kind = ChatWorkspaceKind.TASK,
                            id = t.taskId,
                            title = "${t.taskNumber} — ${t.taskTitle}",
                            subtitle = "Задача · ${t.taskStatus}",
                            unreadCount = t.unreadCount,
                            mentionCount = 0,
                            pinned = t.isPinned,
                            muted = t.muted,
                            archived = t.archived,
                            lastMessageId = t.lastMessageId,
                            lastMessagePreview = t.lastMessagePreview,
                            lastMessageAt = t.lastMessageAt
                        )
                    )
                }
            }
        }

        if (kind == null || kind == ChatWorkspaceKind.CONVERSATION) {
            conversationService.list(principal).forEach { c ->
                val title = c.title?.takeIf { it.isNotBlank() }
                    ?: if (c.isSavedMessages) "Избранное"
                    else c.participants.firstOrNull { it.userId != principal.userId.toString() }?.fullName
                        ?: "Беседа #${c.id}"
                if (normalizedQuery.isNotBlank() && !title.lowercase().contains(normalizedQuery)) {
                    return@forEach
                }
                val subtitle = when {
                    c.isSavedMessages -> "Личные заметки"
                    c.projectId != null -> "Проектный чат"
                    c.kind.name == "GROUP" -> "Группа (${c.participants.size})"
                    else -> "Личный диалог"
                }
                combined.add(
                    ConversationListItemDto(
                        kind = ChatWorkspaceKind.CONVERSATION,
                        id = c.id,
                        title = title,
                        subtitle = subtitle,
                        unreadCount = c.unreadCount,
                        mentionCount = 0,
                        pinned = c.pinned,
                        muted = c.muted,
                        archived = c.archived,
                        lastMessageId = null,
                        lastMessagePreview = c.lastMessagePreview,
                        lastMessageAt = c.lastMessageAt ?: c.createdAt
                    )
                )
            }
        }

        val activeFilter = filter ?: ChatWorkspaceFilter.ALL
        val filtered = when (activeFilter) {
            ChatWorkspaceFilter.UNREAD -> combined.filter { it.unreadCount > 0 && !it.archived }
            ChatWorkspaceFilter.PINNED -> combined.filter { it.pinned && !it.archived }
            ChatWorkspaceFilter.MENTIONED -> combined.filter { it.mentionCount > 0 && !it.archived }
            ChatWorkspaceFilter.ARCHIVED -> combined.filter { it.archived }
            ChatWorkspaceFilter.ALL -> combined.filter { !it.archived }
        }

        val sorted = filtered.distinctBy { "${it.kind}:${it.id}" }.sortedWith(
            compareByDescending<ConversationListItemDto> { it.pinned }
                .thenByDescending { it.lastMessageAt ?: "" }
                .thenByDescending { it.id.toLongOrNull() ?: 0L }
        )

        val offset = cursor?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val page = sorted.drop(offset).take(pageSize)
        val nextCursor = if (offset + pageSize < sorted.size) (offset + pageSize).toString() else null
        return ConversationListPageDto(items = page, nextCursor = nextCursor)
    }

    // --- F349: POST /api/v1/chat/workspace/{kind}/{id}/state ---
    @Transactional
    fun updateState(
        kind: ChatWorkspaceKind,
        id: Long,
        request: ConversationDialogStateRequest,
        principal: SubjectPrincipal
    ): ConversationListItemDto {
        when (kind) {
            ChatWorkspaceKind.TASK -> {
                taskChatService.setDialogState(id, request.muted, request.archived, request.pinned, principal)
                val all = taskChatService.listTaskChats(null, if (request.archived == true) "ARCHIVED" else "ALL", 200, principal)
                val match = all.firstOrNull { it.taskId == id.toString() }
                return ConversationListItemDto(
                    kind = ChatWorkspaceKind.TASK,
                    id = id.toString(),
                    title = match?.let { "${it.taskNumber} — ${it.taskTitle}" } ?: "Задача #$id",
                    subtitle = match?.let { "Задача · ${it.taskStatus}" },
                    unreadCount = match?.unreadCount ?: 0,
                    mentionCount = 0,
                    pinned = request.pinned ?: match?.isPinned ?: false,
                    muted = request.muted ?: match?.muted ?: false,
                    archived = request.archived ?: match?.archived ?: false,
                    lastMessageId = match?.lastMessageId,
                    lastMessagePreview = match?.lastMessagePreview,
                    lastMessageAt = match?.lastMessageAt
                )
            }
            ChatWorkspaceKind.CONVERSATION -> {
                conversationService.setDialogState(id, request.pinned, request.muted, request.archived, principal)
                val c = conversationService.get(id, principal)
                val title = c.title?.takeIf { it.isNotBlank() }
                    ?: if (c.isSavedMessages) "Избранное"
                    else c.participants.firstOrNull { it.userId != principal.userId.toString() }?.fullName
                        ?: "Беседа #${c.id}"
                return ConversationListItemDto(
                    kind = ChatWorkspaceKind.CONVERSATION,
                    id = c.id,
                    title = title,
                    subtitle = if (c.projectId != null) "Проектный чат" else c.kind.name,
                    unreadCount = c.unreadCount,
                    mentionCount = 0,
                    pinned = c.pinned,
                    muted = c.muted,
                    archived = c.archived,
                    lastMessagePreview = c.lastMessagePreview,
                    lastMessageAt = c.lastMessageAt ?: c.createdAt
                )
            }
        }
    }
}
