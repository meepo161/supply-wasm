package org.supply.chat.internal

import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RequestPart
import org.springframework.web.bind.annotation.RestController
import org.springframework.web.multipart.MultipartFile
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter
import org.supply.chat.api.AddSystemEventRequest
import org.supply.chat.api.ChatMessageDto
import org.supply.chat.api.ChatMessagePageDto
import org.supply.chat.api.ChatSearchResultDto
import org.supply.chat.api.ChatWorkspaceFilter
import org.supply.chat.api.ChatWorkspaceKind
import org.supply.chat.api.ChatWsEventDto
import org.supply.chat.api.ConversationAiSummaryDto
import org.supply.chat.api.ConversationDialogStateRequest
import org.supply.chat.api.ConversationDto
import org.supply.chat.api.ConversationListItemDto
import org.supply.chat.api.ConversationListPageDto
import org.supply.chat.api.ConversationMessageDto
import org.supply.chat.api.ConversationMessagePageDto
import org.supply.chat.api.CreateConversationRequest
import org.supply.chat.api.CreatePollRequest
import org.supply.chat.api.DeletePushSubscriptionRequest
import org.supply.chat.api.DeletePushSubscriptionResponse
import org.supply.chat.api.EditMessageRequest
import org.supply.chat.api.ForwardMessageRequest
import org.supply.chat.api.MarkChatReadRequest
import org.supply.chat.api.NotificationDto
import org.supply.chat.api.NotificationPageDto
import org.supply.chat.api.PinnedMessageDto
import org.supply.chat.api.PushDispatchReportDto
import org.supply.chat.api.PushPublicKeyResponse
import org.supply.chat.api.PushSubscriptionRequest
import org.supply.chat.api.PushSubscriptionResponse
import org.supply.chat.api.ReactionRequest
import org.supply.chat.api.ReactionSummaryDto
import org.supply.chat.api.RevokeMessageRequest
import org.supply.chat.api.ScheduledDispatchReportDto
import org.supply.chat.api.ScheduledMessageRequest
import org.supply.chat.api.SendChatMessageRequest
import org.supply.chat.api.TaskChatListItemDto
import org.supply.chat.api.UpdateConversationMembersRequest
import org.supply.chat.api.UpdateConversationRequest
import org.supply.chat.api.UpdatePresenceRequest
import org.supply.chat.api.UserPresenceDto
import org.supply.chat.api.VotePollRequest
import org.supply.platform.api.ApiResponse
import org.supply.platform.error.ValidationException
import org.supply.platform.security.PermissionGuard

/**
 * Контроллер вертикального среза `chat`:
 * - Задачи чата: F068–F081
 * - Беседы и мессенджер: F086–F113
 * - ERP-события: F142
 * - Уведомления: F183–F186
 * - Web Push: F272–F274
 * - Единое рабочее пространство чатов: F348–F349
 * - Внутренние вызовы воркеров B003 (push dispatch) и B004 (scheduled messages)
 */
@RestController
@RequestMapping("/api/v1")
class ChatController(
    private val taskChatService: TaskChatService,
    private val conversationService: ConversationService,
    private val workspaceService: ChatWorkspaceService,
    private val notificationAndPushService: NotificationAndPushService,
    private val realtimeEventHub: RealtimeEventHub,
    private val permissionGuard: PermissionGuard
) {

    // =========================================================================
    // Task Chat (F068–F081)
    // =========================================================================

    @GetMapping("/tasks/{taskId}/chat/messages")
    fun listTaskMessages(
        @PathVariable taskId: String,
        @RequestParam(required = false) after: String?,
        @RequestParam(required = false) before: String?,
        @RequestParam(defaultValue = "50") limit: Int
    ): ApiResponse<ChatMessagePageDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskChatService.listMessages(
                taskId = ChatParsing.parseId(taskId, "taskId"),
                after = ChatParsing.parseOptionalId(after, "after"),
                before = ChatParsing.parseOptionalId(before, "before"),
                limit = limit,
                principal = principal
            )
        )
    }

    @PostMapping("/tasks/{taskId}/chat/messages", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun sendTaskMessage(
        @PathVariable taskId: String,
        @RequestBody request: SendChatMessageRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) idempotencyKey: String?
    ): ResponseEntity<ApiResponse<ChatMessageDto>> {
        val principal = permissionGuard.currentSubject()
        val msg = taskChatService.sendMessage(
            taskId = ChatParsing.parseId(taskId, "taskId"),
            request = request,
            principal = principal,
            headerIdempotencyKey = idempotencyKey
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = msg))
    }

    @PostMapping("/tasks/{taskId}/chat/messages", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun sendTaskMessageMultipart(
        @PathVariable taskId: String,
        @RequestParam(required = false, defaultValue = "") content: String,
        @RequestParam(required = false) idempotencyKey: String?,
        @RequestParam(required = false) replyToMessageId: String?,
        @RequestPart(value = "files", required = false) files: List<MultipartFile>?,
        @RequestHeader(value = "Idempotency-Key", required = false) headerKey: String?
    ): ResponseEntity<ApiResponse<ChatMessageDto>> {
        val principal = permissionGuard.currentSubject()
        val msg = taskChatService.sendMessage(
            taskId = ChatParsing.parseId(taskId, "taskId"),
            request = SendChatMessageRequest(content, idempotencyKey, replyToMessageId),
            principal = principal,
            files = files.orEmpty(),
            headerIdempotencyKey = headerKey
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = msg))
    }

    @PostMapping("/tasks/{taskId}/chat/system-events")
    fun addTaskSystemEvent(
        @PathVariable taskId: String,
        @Valid @RequestBody request: AddSystemEventRequest
    ): ResponseEntity<ApiResponse<ChatMessageDto>> {
        val principal = permissionGuard.currentSubject()
        val msg = taskChatService.addSystemEvent(ChatParsing.parseId(taskId, "taskId"), request, principal)
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = msg))
    }

    @PostMapping("/tasks/{taskId}/chat/messages/{messageId}/edit")
    fun editTaskMessage(
        @PathVariable taskId: String,
        @PathVariable messageId: String,
        @Valid @RequestBody request: EditMessageRequest
    ): ApiResponse<ChatMessageDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskChatService.editMessage(
                ChatParsing.parseId(taskId, "taskId"),
                ChatParsing.parseId(messageId, "messageId"),
                request,
                principal
            )
        )
    }

    @PostMapping("/tasks/{taskId}/chat/messages/{messageId}/revoke")
    fun revokeTaskMessage(
        @PathVariable taskId: String,
        @PathVariable messageId: String,
        @RequestBody(required = false) request: RevokeMessageRequest?
    ): ApiResponse<ChatMessageDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskChatService.revokeMessage(
                ChatParsing.parseId(taskId, "taskId"),
                ChatParsing.parseId(messageId, "messageId"),
                request,
                principal
            )
        )
    }

    @PostMapping("/tasks/{taskId}/chat/messages/{messageId}/forward")
    fun forwardTaskMessage(
        @PathVariable taskId: String,
        @PathVariable messageId: String,
        @Valid @RequestBody request: ForwardMessageRequest
    ): ResponseEntity<ApiResponse<ChatMessageDto>> {
        val principal = permissionGuard.currentSubject()
        val msg = taskChatService.forwardMessage(
            ChatParsing.parseId(taskId, "taskId"),
            ChatParsing.parseId(messageId, "messageId"),
            request,
            principal
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = msg))
    }

    @PostMapping("/tasks/{taskId}/chat/read")
    fun markTaskChatRead(
        @PathVariable taskId: String,
        @RequestBody request: MarkChatReadRequest
    ): ApiResponse<Map<String, String>> {
        val principal = permissionGuard.currentSubject()
        val effective = taskChatService.markRead(ChatParsing.parseId(taskId, "taskId"), request, principal)
        return ApiResponse(data = mapOf("lastReadMessageId" to effective.toString()))
    }

    @PutMapping("/tasks/{taskId}/chat/messages/{messageId}/reactions/{emoji}")
    fun addTaskReaction(
        @PathVariable taskId: String,
        @PathVariable messageId: String,
        @PathVariable emoji: String
    ): ApiResponse<List<ReactionSummaryDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskChatService.addReaction(
                ChatParsing.parseId(taskId, "taskId"),
                ChatParsing.parseId(messageId, "messageId"),
                emoji,
                principal
            )
        )
    }

    @DeleteMapping("/tasks/{taskId}/chat/messages/{messageId}/reactions/{emoji}")
    fun removeTaskReaction(
        @PathVariable taskId: String,
        @PathVariable messageId: String,
        @PathVariable emoji: String
    ): ApiResponse<List<ReactionSummaryDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskChatService.removeReaction(
                ChatParsing.parseId(taskId, "taskId"),
                ChatParsing.parseId(messageId, "messageId"),
                emoji,
                principal
            )
        )
    }

    @PutMapping("/tasks/{taskId}/chat/pin")
    fun pinTaskDialog(@PathVariable taskId: String): ApiResponse<Map<String, Boolean>> {
        val principal = permissionGuard.currentSubject()
        val pinned = taskChatService.setDialogPinned(ChatParsing.parseId(taskId, "taskId"), true, principal)
        return ApiResponse(data = mapOf("isPinned" to pinned))
    }

    @DeleteMapping("/tasks/{taskId}/chat/pin")
    fun unpinTaskDialog(@PathVariable taskId: String): ApiResponse<Map<String, Boolean>> {
        val principal = permissionGuard.currentSubject()
        val pinned = taskChatService.setDialogPinned(ChatParsing.parseId(taskId, "taskId"), false, principal)
        return ApiResponse(data = mapOf("isPinned" to pinned))
    }

    @GetMapping("/tasks/{taskId}/chat/search")
    fun searchTaskMessages(
        @PathVariable taskId: String,
        @RequestParam(required = false) query: String?,
        @RequestParam(defaultValue = "20") limit: Int
    ): ApiResponse<List<ChatSearchResultDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskChatService.searchMessages(ChatParsing.parseId(taskId, "taskId"), query, limit, principal)
        )
    }

    @GetMapping("/tasks/chat/list")
    fun listTaskChats(
        @RequestParam(required = false) query: String?,
        @RequestParam(required = false) filter: String?,
        @RequestParam(defaultValue = "100") limit: Int
    ): ApiResponse<List<TaskChatListItemDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = taskChatService.listTaskChats(query, filter, limit, principal))
    }

    // F081: SSE-совместимый поток + replay (WS handler подключается интегратором с spring-boot-starter-websocket)
    @GetMapping("/tasks/{taskId}/chat/events")
    fun replayTaskEvents(
        @PathVariable taskId: String,
        @RequestParam(required = false) after: String?,
        @RequestParam(required = false) afterEvent: String?
    ): ApiResponse<List<ChatWsEventDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskChatService.replayEvents(
                ChatParsing.parseId(taskId, "taskId"),
                ChatParsing.parseOptionalId(after, "after"),
                afterEvent,
                principal
            )
        )
    }

    @GetMapping("/tasks/{taskId}/chat/ws", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun streamTaskEvents(
        @PathVariable taskId: String,
        @RequestParam(required = false) after: String?,
        @RequestParam(required = false) afterEvent: String?
    ): SseEmitter {
        val principal = permissionGuard.currentSubject()
        val tid = ChatParsing.parseId(taskId, "taskId")
        val backlog = taskChatService.replayEvents(tid, ChatParsing.parseOptionalId(after, "after"), afterEvent, principal)
        val emitter = realtimeEventHub.subscribeTask(tid, principal.userId)
        backlog.forEach { ev ->
            runCatching { emitter.send(SseEmitter.event().id(ev.eventId).name(ev.type).data(ev)) }
        }
        return emitter
    }

    // =========================================================================
    // Conversations & Messenger (F086–F113)
    // =========================================================================

    @GetMapping("/conversations")
    fun listConversations(): ApiResponse<List<ConversationDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = conversationService.list(principal))
    }

    @PostMapping("/conversations")
    fun createConversation(@RequestBody request: CreateConversationRequest): ResponseEntity<ApiResponse<ConversationDto>> {
        val principal = permissionGuard.currentSubject()
        val (conv, created) = conversationService.create(request, principal)
        return ResponseEntity.status(if (created) HttpStatus.CREATED else HttpStatus.OK)
            .body(ApiResponse(data = conv))
    }

    @PostMapping("/conversations/saved")
    fun getOrCreateSaved(): ApiResponse<ConversationDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = conversationService.getOrCreateSavedMessages(principal))
    }

    @GetMapping("/conversations/{id}")
    fun getConversation(@PathVariable id: String): ApiResponse<ConversationDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = conversationService.get(ChatParsing.parseId(id, "id"), principal))
    }

    @PatchMapping("/conversations/{id}")
    fun updateConversation(
        @PathVariable id: String,
        @RequestBody request: UpdateConversationRequest
    ): ApiResponse<ConversationDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.updateConversation(ChatParsing.parseId(id, "id"), request, principal)
        )
    }

    @PostMapping("/conversations/{id}/members")
    fun updateConversationMembers(
        @PathVariable id: String,
        @RequestBody request: UpdateConversationMembersRequest
    ): ApiResponse<ConversationDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.updateMembers(ChatParsing.parseId(id, "id"), request, principal)
        )
    }

    @PostMapping("/conversations/{id}/leave")
    fun leaveConversation(@PathVariable id: String): ApiResponse<Map<String, Boolean>> {
        val principal = permissionGuard.currentSubject()
        conversationService.leaveConversation(ChatParsing.parseId(id, "id"), principal)
        return ApiResponse(data = mapOf("left" to true))
    }

    @GetMapping("/conversations/{id}/messages")
    fun listConversationMessages(
        @PathVariable id: String,
        @RequestParam(required = false) after: String?,
        @RequestParam(required = false) before: String?,
        @RequestParam(defaultValue = "50") limit: Int
    ): ApiResponse<ConversationMessagePageDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.listMessages(
                ChatParsing.parseId(id, "id"),
                ChatParsing.parseOptionalId(after, "after"),
                ChatParsing.parseOptionalId(before, "before"),
                limit,
                principal
            )
        )
    }

    @PostMapping("/conversations/{id}/messages", consumes = [MediaType.APPLICATION_JSON_VALUE])
    fun sendConversationMessage(
        @PathVariable id: String,
        @RequestBody request: SendChatMessageRequest,
        @RequestHeader(value = "Idempotency-Key", required = false) headerKey: String?
    ): ResponseEntity<ApiResponse<ConversationMessageDto>> {
        val principal = permissionGuard.currentSubject()
        val msg = conversationService.sendMessage(
            ChatParsing.parseId(id, "id"),
            request,
            principal,
            headerIdempotencyKey = headerKey
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = msg))
    }

    @PostMapping("/conversations/{id}/messages", consumes = [MediaType.MULTIPART_FORM_DATA_VALUE])
    fun sendConversationMessageMultipart(
        @PathVariable id: String,
        @RequestParam(required = false, defaultValue = "") content: String,
        @RequestParam(required = false) idempotencyKey: String?,
        @RequestParam(required = false) replyToMessageId: String?,
        @RequestPart(value = "files", required = false) files: List<MultipartFile>?,
        @RequestHeader(value = "Idempotency-Key", required = false) headerKey: String?
    ): ResponseEntity<ApiResponse<ConversationMessageDto>> {
        val principal = permissionGuard.currentSubject()
        val msg = conversationService.sendMessage(
            ChatParsing.parseId(id, "id"),
            SendChatMessageRequest(content, idempotencyKey, replyToMessageId),
            principal,
            files = files.orEmpty(),
            headerIdempotencyKey = headerKey
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = msg))
    }

    @PostMapping("/conversations/{id}/messages/{messageId}/reactions")
    fun toggleConversationReaction(
        @PathVariable id: String,
        @PathVariable messageId: String,
        @Valid @RequestBody request: ReactionRequest
    ): ApiResponse<List<ReactionSummaryDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.toggleReaction(
                ChatParsing.parseId(id, "id"),
                ChatParsing.parseId(messageId, "messageId"),
                request.emoji,
                principal
            )
        )
    }

    @PostMapping("/conversations/{id}/messages/{messageId}/edit")
    fun editConversationMessage(
        @PathVariable id: String,
        @PathVariable messageId: String,
        @Valid @RequestBody request: EditMessageRequest
    ): ApiResponse<ConversationMessageDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.editMessage(
                ChatParsing.parseId(id, "id"),
                ChatParsing.parseId(messageId, "messageId"),
                request,
                principal
            )
        )
    }

    @PostMapping("/conversations/{id}/messages/{messageId}/revoke")
    fun revokeConversationMessage(
        @PathVariable id: String,
        @PathVariable messageId: String
    ): ApiResponse<ConversationMessageDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.revokeMessage(
                ChatParsing.parseId(id, "id"),
                ChatParsing.parseId(messageId, "messageId"),
                principal
            )
        )
    }

    @PostMapping("/conversations/{id}/messages/{messageId}/forward")
    fun forwardConversationMessage(
        @PathVariable id: String,
        @PathVariable messageId: String,
        @Valid @RequestBody request: ForwardMessageRequest
    ): ResponseEntity<ApiResponse<ConversationMessageDto>> {
        val principal = permissionGuard.currentSubject()
        val msg = conversationService.forwardMessage(
            ChatParsing.parseId(id, "id"),
            ChatParsing.parseId(messageId, "messageId"),
            request,
            principal
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = msg))
    }

    @PostMapping("/conversations/{id}/read")
    fun markConversationRead(
        @PathVariable id: String,
        @RequestBody request: MarkChatReadRequest
    ): ApiResponse<Map<String, String>> {
        val principal = permissionGuard.currentSubject()
        val effective = conversationService.markRead(ChatParsing.parseId(id, "id"), request, principal)
        return ApiResponse(data = mapOf("lastReadMessageId" to effective.toString()))
    }

    @GetMapping("/conversations/{id}/messages/search")
    fun searchConversationMessages(
        @PathVariable id: String,
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) after: String?,
        @RequestParam(defaultValue = "50") limit: Int
    ): ApiResponse<ConversationMessagePageDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.searchMessages(
                ChatParsing.parseId(id, "id"),
                q,
                ChatParsing.parseOptionalId(after, "after"),
                limit,
                principal
            )
        )
    }

    @PostMapping("/conversations/{id}/messages/{messageId}/pin")
    fun pinConversationMessage(
        @PathVariable id: String,
        @PathVariable messageId: String
    ): ApiResponse<List<PinnedMessageDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.pinMessage(
                ChatParsing.parseId(id, "id"),
                ChatParsing.parseId(messageId, "messageId"),
                principal
            )
        )
    }

    @DeleteMapping("/conversations/{id}/messages/{messageId}/pin")
    fun unpinConversationMessage(
        @PathVariable id: String,
        @PathVariable messageId: String
    ): ApiResponse<List<PinnedMessageDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.unpinMessage(
                ChatParsing.parseId(id, "id"),
                ChatParsing.parseId(messageId, "messageId"),
                principal
            )
        )
    }

    @PostMapping("/conversations/{id}/polls")
    fun createPoll(
        @PathVariable id: String,
        @Valid @RequestBody request: CreatePollRequest
    ): ResponseEntity<ApiResponse<ConversationMessageDto>> {
        val principal = permissionGuard.currentSubject()
        val msg = conversationService.createPoll(ChatParsing.parseId(id, "id"), request, principal)
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = msg))
    }

    @PostMapping("/conversations/{id}/polls/{pollId}/vote")
    fun votePoll(
        @PathVariable id: String,
        @PathVariable pollId: String,
        @RequestBody request: VotePollRequest
    ): ApiResponse<ConversationMessageDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.votePoll(
                ChatParsing.parseId(id, "id"),
                ChatParsing.parseId(pollId, "pollId"),
                request,
                principal
            )
        )
    }

    @GetMapping("/conversations/{id}/messages/{messageId}/thread")
    fun listThread(
        @PathVariable id: String,
        @PathVariable messageId: String
    ): ApiResponse<List<ConversationMessageDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.listThreadMessages(
                ChatParsing.parseId(id, "id"),
                ChatParsing.parseId(messageId, "messageId"),
                principal
            )
        )
    }

    @PostMapping("/conversations/{id}/messages/{messageId}/thread")
    fun sendThreadReply(
        @PathVariable id: String,
        @PathVariable messageId: String,
        @RequestBody request: SendChatMessageRequest
    ): ResponseEntity<ApiResponse<ConversationMessageDto>> {
        val principal = permissionGuard.currentSubject()
        val msg = conversationService.sendThreadReply(
            ChatParsing.parseId(id, "id"),
            ChatParsing.parseId(messageId, "messageId"),
            request,
            principal
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = msg))
    }

    @PostMapping("/conversations/{id}/scheduled")
    fun scheduleMessage(
        @PathVariable id: String,
        @Valid @RequestBody request: ScheduledMessageRequest
    ): ResponseEntity<ApiResponse<ConversationMessageDto>> {
        val principal = permissionGuard.currentSubject()
        val msg = conversationService.scheduleOrSendSilent(ChatParsing.parseId(id, "id"), request, principal)
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = msg))
    }

    @GetMapping("/conversations/{id}/scheduled")
    fun listScheduledMessages(@PathVariable id: String): ApiResponse<List<ConversationMessageDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = conversationService.listScheduledMessages(ChatParsing.parseId(id, "id"), principal))
    }

    @PostMapping("/conversations/{id}/ai-summary")
    fun summarizeConversation(@PathVariable id: String): ApiResponse<ConversationAiSummaryDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = conversationService.summarizeConversation(ChatParsing.parseId(id, "id"), principal))
    }

    @PostMapping("/projects/{projectId}/chat")
    fun ensureProjectChat(@PathVariable projectId: String): ApiResponse<ConversationDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = conversationService.ensureProjectChat(ChatParsing.parseId(projectId, "projectId"), principal))
    }

    // F113: SSE-совместимый поток + replay
    @GetMapping("/conversations/{conversationId}/events")
    fun replayConversationEvents(
        @PathVariable conversationId: String,
        @RequestParam(required = false) after: String?,
        @RequestParam(required = false) afterEvent: String?
    ): ApiResponse<List<ChatWsEventDto>> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = conversationService.replayEvents(
                ChatParsing.parseId(conversationId, "conversationId"),
                ChatParsing.parseOptionalId(after, "after"),
                afterEvent,
                principal
            )
        )
    }

    @GetMapping("/conversations/{conversationId}/ws", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun streamConversationEvents(
        @PathVariable conversationId: String,
        @RequestParam(required = false) after: String?,
        @RequestParam(required = false) afterEvent: String?
    ): SseEmitter {
        val principal = permissionGuard.currentSubject()
        val cid = ChatParsing.parseId(conversationId, "conversationId")
        val backlog = conversationService.replayEvents(cid, ChatParsing.parseOptionalId(after, "after"), afterEvent, principal)
        val emitter = realtimeEventHub.subscribeConversation(cid, principal.userId)
        backlog.forEach { ev ->
            runCatching { emitter.send(SseEmitter.event().id(ev.eventId).name(ev.type).data(ev)) }
        }
        return emitter
    }

    // =========================================================================
    // Presence (F099–F100)
    // =========================================================================

    @GetMapping("/presence")
    fun listPresence(): ApiResponse<List<UserPresenceDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(data = conversationService.listPresence())
    }

    @PostMapping("/presence")
    fun updatePresence(@RequestBody request: UpdatePresenceRequest): ApiResponse<UserPresenceDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = conversationService.updatePresence(request.status, principal))
    }

    // =========================================================================
    // Chat Workspace (F348–F349)
    // =========================================================================

    @GetMapping("/chat/workspace")
    fun listWorkspace(
        @RequestParam(required = false) kind: String?,
        @RequestParam(required = false) filter: String?,
        @RequestParam(required = false) query: String?,
        @RequestParam(required = false) cursor: String?,
        @RequestParam(defaultValue = "50") limit: Int
    ): ApiResponse<ConversationListPageDto> {
        val principal = permissionGuard.currentSubject()
        val parsedKind = kind?.takeIf { it.isNotBlank() }?.let {
            runCatching { ChatWorkspaceKind.valueOf(it.uppercase()) }
                .getOrElse { throw ValidationException("Некорректный тип диалога: $kind") }
        }
        val parsedFilter = filter?.takeIf { it.isNotBlank() }?.let {
            runCatching { ChatWorkspaceFilter.valueOf(it.uppercase()) }
                .getOrElse { throw ValidationException("Некорректный фильтр: $filter") }
        }
        return ApiResponse(data = workspaceService.listWorkspace(parsedKind, parsedFilter, query, cursor, limit, principal))
    }

    @PostMapping("/chat/workspace/{kind}/{id}/state")
    fun updateWorkspaceState(
        @PathVariable kind: String,
        @PathVariable id: String,
        @RequestBody request: ConversationDialogStateRequest
    ): ApiResponse<ConversationListItemDto> {
        val principal = permissionGuard.currentSubject()
        val parsedKind = runCatching { ChatWorkspaceKind.valueOf(kind.uppercase()) }
            .getOrElse { throw ValidationException("Некорректный тип диалога: $kind") }
        return ApiResponse(
            data = workspaceService.updateState(parsedKind, ChatParsing.parseId(id, "id"), request, principal)
        )
    }

    // =========================================================================
    // ERP Events Stream (F142)
    // =========================================================================

    @GetMapping("/erp-events/ws", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun streamErpEvents(@RequestParam(required = false) after: String?): SseEmitter {
        val principal = permissionGuard.currentSubject()
        val afterSeq = ChatParsing.parseOptionalId(after, "after") ?: 0L
        val emitter = realtimeEventHub.subscribeErpEvents(principal.userId)
        realtimeEventHub.replayErpEvents(afterSeq).forEach { ev ->
            runCatching { emitter.send(SseEmitter.event().id(ev.eventId).name(ev.type).data(ev)) }
        }
        return emitter
    }

    // =========================================================================
    // Notifications (F183–F186)
    // =========================================================================

    @GetMapping("/notifications")
    fun listNotifications(
        @RequestParam(required = false) after: String?,
        @RequestParam(required = false) before: String?,
        @RequestParam(defaultValue = "50") limit: Int
    ): ApiResponse<NotificationPageDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(
            data = notificationAndPushService.listNotifications(
                ChatParsing.parseOptionalId(after, "after"),
                ChatParsing.parseOptionalId(before, "before"),
                limit,
                principal
            )
        )
    }

    @PostMapping("/notifications/{id}/read")
    fun markNotificationRead(@PathVariable id: String): ApiResponse<NotificationDto> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = notificationAndPushService.markRead(ChatParsing.parseId(id, "id"), principal))
    }

    @PostMapping("/notifications/read-all")
    fun markAllNotificationsRead(): ApiResponse<Map<String, Int>> {
        val principal = permissionGuard.currentSubject()
        val count = notificationAndPushService.markAllRead(principal)
        return ApiResponse(data = mapOf("markedRead" to count))
    }

    @GetMapping("/notifications/ws", produces = [MediaType.TEXT_EVENT_STREAM_VALUE])
    fun streamNotifications(@RequestParam(required = false) after: String?): SseEmitter {
        val principal = permissionGuard.currentSubject()
        val afterId = ChatParsing.parseOptionalId(after, "after") ?: 0L
        val backlog = notificationAndPushService.replayNotificationEvents(afterId, principal)
        val emitter = realtimeEventHub.subscribeNotifications(principal.userId)
        backlog.forEach { ev ->
            runCatching { emitter.send(SseEmitter.event().id(ev.eventId).name(ev.type).data(ev)) }
        }
        return emitter
    }

    // =========================================================================
    // Web Push (F272–F274)
    // =========================================================================

    @GetMapping("/push/public-key")
    fun getPushPublicKey(): ApiResponse<PushPublicKeyResponse> {
        permissionGuard.currentSubject()
        return ApiResponse(data = notificationAndPushService.getPushPublicKey())
    }

    @PostMapping("/push/subscriptions")
    fun subscribePush(@Valid @RequestBody request: PushSubscriptionRequest): ResponseEntity<ApiResponse<PushSubscriptionResponse>> {
        val principal = permissionGuard.currentSubject()
        val sub = notificationAndPushService.subscribePush(request, principal)
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = sub))
    }

    @DeleteMapping("/push/subscriptions")
    fun unsubscribePush(@RequestBody request: DeletePushSubscriptionRequest): ApiResponse<DeletePushSubscriptionResponse> {
        val principal = permissionGuard.currentSubject()
        return ApiResponse(data = notificationAndPushService.unsubscribePush(request, principal))
    }

    // =========================================================================
    // Background worker triggers (B003, B004) — admin/platform only
    // =========================================================================

    @PostMapping("/chat/jobs/push-dispatch")
    fun triggerPushDispatch(): ApiResponse<PushDispatchReportDto> {
        permissionGuard.requirePermission("chat", "admin")
        return ApiResponse(data = notificationAndPushService.dispatchPendingPush())
    }

    @PostMapping("/chat/jobs/scheduled-dispatch")
    fun triggerScheduledDispatch(): ApiResponse<ScheduledDispatchReportDto> {
        permissionGuard.requirePermission("chat", "admin")
        return ApiResponse(data = conversationService.dispatchDueScheduledMessages())
    }
}
