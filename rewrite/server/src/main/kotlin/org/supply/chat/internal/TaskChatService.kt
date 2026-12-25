package org.supply.chat.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.impl.DSL
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import org.supply.chat.api.AddSystemEventRequest
import org.supply.chat.api.ChatAttachmentDto
import org.supply.chat.api.ChatMessageDto
import org.supply.chat.api.ChatMessagePageDto
import org.supply.chat.api.ChatMessageType
import org.supply.chat.api.ChatSearchResultDto
import org.supply.chat.api.ChatWsEventDto
import org.supply.chat.api.EditMessageRequest
import org.supply.chat.api.ForwardMessageRequest
import org.supply.chat.api.MarkChatReadRequest
import org.supply.chat.api.ReactionSummaryDto
import org.supply.chat.api.RevokeMessageRequest
import org.supply.chat.api.SendChatMessageRequest
import org.supply.chat.api.TaskChatListItemDto
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Service
class TaskChatService(
    private val dsl: DSLContext,
    private val clock: Clock,
    private val objectMapper: ObjectMapper,
    private val blobStorage: ChatBlobStorage,
    private val notificationService: NotificationAndPushService,
    private val realtimeEventHub: RealtimeEventHub
) {

    private fun now(): OffsetDateTime = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)

    fun ensureTaskAccess(taskId: Long, principal: SubjectPrincipal): Unit {
        val task = dsl.select(T_ID, T_INITIATOR_ID, T_ASSIGNEE_ID, T_REVIEWER_ID, T_PROJECT_ID)
            .from(TASKS)
            .where(T_ID.eq(taskId))
            .fetchOne()
            ?: throw NotFoundException("Задача не найдена")

        if (principal.hasPermission("tasks", "read_any") || principal.hasPermission("chat", "admin")) {
            return
        }
        val uid = principal.userId
        if (task.get(T_INITIATOR_ID) == uid || task.get(T_ASSIGNEE_ID) == uid || task.get(T_REVIEWER_ID) == uid) {
            return
        }
        val isParticipant = dsl.fetchExists(
            DSL.selectOne().from(TASK_PARTICIPANTS)
                .where(TP_TASK_ID.eq(taskId).and(TP_USER_ID.eq(uid)))
        )
        if (isParticipant) return
        val projectId = task.get(T_PROJECT_ID)
        if (projectId != null) {
            val isProjectMember = dsl.fetchExists(
                DSL.selectOne().from(PROJECT_MEMBERS)
                    .where(PM_PROJECT_ID.eq(projectId).and(PM_USER_ID.eq(uid)))
            )
            if (isProjectMember) return
        }
        throw ForbiddenException("Нет доступа к чату задачи")
    }

    // --- F068: GET /api/v1/tasks/{taskId}/chat/messages ---
    @Transactional(readOnly = true)
    fun listMessages(
        taskId: Long,
        after: Long?,
        before: Long?,
        limit: Int,
        principal: SubjectPrincipal
    ): ChatMessagePageDto {
        ensureTaskAccess(taskId, principal)
        val pageSize = ChatParsing.parseLimit(limit, defaultValue = 50, maxValue = 200)
        var condition = M_TASK_ID.eq(taskId)
        if (after != null) condition = condition.and(M_ID.gt(after))
        if (before != null) condition = condition.and(M_ID.lt(before))

        val rows = dsl.select(
            M_ID, M_TASK_ID, M_AUTHOR_ID, U_FULL_NAME, M_TYPE, M_CONTENT, M_CREATED_AT,
            M_EDITED_AT, M_REVOKED_AT, M_REVOKED_BY, M_REPLY_TO_ID,
            M_FWD_TASK_ID, M_FWD_MSG_ID, M_VERSION
        )
            .from(TASK_MESSAGES)
            .leftJoin(USERS).on(U_ID.eq(M_AUTHOR_ID))
            .where(condition)
            .orderBy(if (after != null && before == null) M_ID.asc() else M_ID.desc())
            .limit(pageSize + 1)
            .fetch()

        val hasMore = rows.size > pageSize
        val sliced = if (hasMore) rows.take(pageSize) else rows
        val ordered = if (after != null && before == null) sliced else sliced.reversed()
        val ids = ordered.mapNotNull { it.get(M_ID) }
        val mentionsMap = loadMentions(ids)
        val reactionsMap = loadReactions(ids, principal.userId)
        val attachmentsMap = loadAttachments(ids)

        val items = ordered.map { r ->
            val msgId = r.get(M_ID)!!
            val revokedAt = r.get(M_REVOKED_AT)
            ChatMessageDto(
                id = msgId.toString(),
                taskId = r.get(M_TASK_ID)!!.toString(),
                authorId = r.get(M_AUTHOR_ID)?.toString(),
                authorName = r.get(U_FULL_NAME),
                type = ChatMessageType.valueOf(r.get(M_TYPE)!!),
                content = if (revokedAt != null) "Сообщение удалено" else r.get(M_CONTENT)!!,
                createdAt = ChatParsing.formatUtc(r.get(M_CREATED_AT))!!,
                editedAt = ChatParsing.formatUtc(r.get(M_EDITED_AT)),
                revokedAt = ChatParsing.formatUtc(revokedAt),
                revokedBy = r.get(M_REVOKED_BY)?.toString(),
                replyToMessageId = r.get(M_REPLY_TO_ID)?.toString(),
                forwardedFromTaskId = r.get(M_FWD_TASK_ID)?.toString(),
                forwardedFromMessageId = r.get(M_FWD_MSG_ID)?.toString(),
                mentionedUserIds = mentionsMap[msgId].orEmpty(),
                reactions = reactionsMap[msgId].orEmpty(),
                attachments = if (revokedAt != null) emptyList() else attachmentsMap[msgId].orEmpty(),
                version = r.get(M_VERSION)!!.toString()
            )
        }
        val nextCursor = if (hasMore) {
            if (after != null && before == null) items.lastOrNull()?.id else items.firstOrNull()?.id
        } else null
        return ChatMessagePageDto(items = items, nextCursor = nextCursor, hasMore = hasMore)
    }

    // --- F069: POST /api/v1/tasks/{taskId}/chat/messages ---
    @Transactional
    fun sendMessage(
        taskId: Long,
        request: SendChatMessageRequest,
        principal: SubjectPrincipal,
        files: List<MultipartFile> = emptyList(),
        headerIdempotencyKey: String? = null
    ): ChatMessageDto {
        ensureTaskAccess(taskId, principal)
        if (files.size > ChatBlobStorage.MAX_MESSAGE_FILES) {
            throw ValidationException("Слишком много файлов в сообщении (максимум ${ChatBlobStorage.MAX_MESSAGE_FILES})")
        }
        val totalSize = files.sumOf { it.size }
        if (totalSize > ChatBlobStorage.MAX_MESSAGE_AGGREGATE_SIZE_BYTES) {
            throw ValidationException("Суммарный размер файлов превышает 50 МБ")
        }
        val trimmedContent = request.content.trim()
        if (trimmedContent.isBlank() && files.isEmpty()) {
            throw ValidationException("Введите текст сообщения или прикрепите файл")
        }

        val idemKey = request.idempotencyKey?.trim()?.takeIf { it.isNotBlank() }
            ?: headerIdempotencyKey?.trim()?.takeIf { it.isNotBlank() }
        if (idemKey != null) {
            val existingId = dsl.select(M_ID)
                .from(TASK_MESSAGES)
                .where(M_TASK_ID.eq(taskId).and(M_AUTHOR_ID.eq(principal.userId)).and(M_IDEMPOTENCY_KEY.eq(idemKey)))
                .fetchOne(M_ID)
            if (existingId != null) {
                return getMessageById(existingId, principal.userId)
            }
        }

        val replyToId = ChatParsing.parseOptionalId(request.replyToMessageId, "replyToMessageId")
        if (replyToId != null) {
            val exists = dsl.fetchExists(
                DSL.selectOne().from(TASK_MESSAGES).where(M_ID.eq(replyToId).and(M_TASK_ID.eq(taskId)))
            )
            if (!exists) throw ValidationException("Сообщение для ответа не найдено в этой задаче")
        }

        val ts = now()
        val msgId = dsl.insertInto(TASK_MESSAGES)
            .set(M_TASK_ID, taskId)
            .set(M_AUTHOR_ID, principal.userId)
            .set(M_TYPE, ChatMessageType.USER.name)
            .set(M_CONTENT, trimmedContent)
            .set(M_CREATED_AT, ts)
            .set(M_IDEMPOTENCY_KEY, idemKey)
            .set(M_REPLY_TO_ID, replyToId)
            .set(M_VERSION, 0L)
            .returningResult(M_ID)
            .fetchOne()!!
            .value1()!!

        // Attachments
        files.forEach { file ->
            val stored = blobStorage.store(file)
            val blobId = dsl.insertInto(BLOBS)
                .set(B_OBJECT_KEY, stored.objectKey)
                .set(B_SHA256, stored.sha256)
                .set(B_SIZE_BYTES, stored.sizeBytes)
                .set(B_STATE, "READY")
                .set(B_CREATED_AT, ts)
                .returningResult(B_ID)
                .fetchOne()!!
                .value1()!!
            dsl.insertInto(ATTACHMENTS)
                .set(A_ENTITY_TYPE, ATTACHMENT_ENTITY_TYPE)
                .set(A_ENTITY_ID, msgId)
                .set(A_FILE_NAME, stored.fileName)
                .set(A_BLOB_ID, blobId)
                .set(A_MIME_TYPE, stored.mimeType)
                .set(A_UPLOADED_BY, principal.userId)
                .set(A_UPLOADED_AT, ts)
                .execute()
        }

        // Mentions & notifications
        val mentionedIds = persistMentions(msgId, trimmedContent, ts)
        val preview = trimmedContent.take(120).ifBlank { "Вложение" }
        mentionedIds.filter { it != principal.userId }.forEach { targetUserId ->
            notificationService.createNotification(
                userId = targetUserId,
                type = "TASK_CHAT_MENTION",
                entityType = "TASK",
                entityId = taskId,
                title = "${principal.fullName} упомянул вас в задаче #$taskId: $preview"
            )
        }

        // Update author read state
        upsertReadState(taskId, principal.userId, msgId, ts)

        val dto = getMessageById(msgId, principal.userId)
        appendAndPublishEvent(taskId, "MESSAGE_CREATED", msgId, principal.userId, null, dto.version, mapOf("message" to dto))
        return dto
    }

    // --- F070: POST /api/v1/tasks/{taskId}/chat/system-events ---
    @Transactional
    fun addSystemEvent(taskId: Long, request: AddSystemEventRequest, principal: SubjectPrincipal): ChatMessageDto {
        ensureTaskAccess(taskId, principal)
        val ts = now()
        val msgId = dsl.insertInto(TASK_MESSAGES)
            .set(M_TASK_ID, taskId)
            .set(M_AUTHOR_ID, principal.userId)
            .set(M_TYPE, ChatMessageType.SYSTEM.name)
            .set(M_CONTENT, request.content.trim())
            .set(M_CREATED_AT, ts)
            .set(M_VERSION, 0L)
            .returningResult(M_ID)
            .fetchOne()!!
            .value1()!!

        val dto = getMessageById(msgId, principal.userId)
        appendAndPublishEvent(taskId, "SYSTEM_EVENT", msgId, principal.userId, null, dto.version, mapOf("message" to dto))
        return dto
    }

    // --- F071: POST /api/v1/tasks/{taskId}/chat/messages/{messageId}/edit ---
    @Transactional
    fun editMessage(taskId: Long, messageId: Long, request: EditMessageRequest, principal: SubjectPrincipal): ChatMessageDto {
        ensureTaskAccess(taskId, principal)
        val row = dsl.select(M_ID, M_AUTHOR_ID, M_TYPE, M_CONTENT, M_REVOKED_AT, M_VERSION)
            .from(TASK_MESSAGES)
            .where(M_ID.eq(messageId).and(M_TASK_ID.eq(taskId)))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Сообщение не найдено")

        if (row.get(M_TYPE) != ChatMessageType.USER.name) {
            throw ValidationException("Системные события нельзя редактировать")
        }
        if (row.get(M_AUTHOR_ID) != principal.userId && !principal.hasPermission("chat", "admin")) {
            throw ForbiddenException("Редактировать можно только собственные сообщения")
        }
        if (row.get(M_REVOKED_AT) != null) {
            throw ConflictException("Нельзя редактировать удалённое сообщение", code = "MESSAGE_REVOKED")
        }
        val currentVersion = row.get(M_VERSION)!!
        val expectedVersion = ChatParsing.parseOptionalVersion(request.version)
        if (expectedVersion != null && expectedVersion != currentVersion) {
            throw ConflictException(
                "Сообщение было изменено другим пользователем",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to currentVersion.toString())
            )
        }

        val ts = now()
        val prevContent = row.get(M_CONTENT)!!
        val newContent = request.content.trim()
        dsl.insertInto(TASK_REVISIONS)
            .set(REV_MESSAGE_ID, messageId)
            .set(REV_PREVIOUS_CONTENT, prevContent)
            .set(REV_EDITED_BY, principal.userId)
            .set(REV_EDITED_AT, ts)
            .execute()

        dsl.update(TASK_MESSAGES)
            .set(M_CONTENT, newContent)
            .set(M_EDITED_AT, ts)
            .set(M_VERSION, currentVersion + 1)
            .where(M_ID.eq(messageId))
            .execute()

        dsl.deleteFrom(TASK_MENTIONS).where(MEN_MESSAGE_ID.eq(messageId)).execute()
        persistMentions(messageId, newContent, ts)

        val dto = getMessageById(messageId, principal.userId)
        appendAndPublishEvent(taskId, "MESSAGE_EDITED", messageId, principal.userId, null, dto.version, mapOf("message" to dto))
        return dto
    }

    // --- F072: POST /api/v1/tasks/{taskId}/chat/messages/{messageId}/revoke ---
    @Transactional
    fun revokeMessage(taskId: Long, messageId: Long, request: RevokeMessageRequest?, principal: SubjectPrincipal): ChatMessageDto {
        ensureTaskAccess(taskId, principal)
        val row = dsl.select(M_ID, M_AUTHOR_ID, M_TYPE, M_REVOKED_AT, M_VERSION)
            .from(TASK_MESSAGES)
            .where(M_ID.eq(messageId).and(M_TASK_ID.eq(taskId)))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Сообщение не найдено")

        if (row.get(M_AUTHOR_ID) != principal.userId && !principal.hasPermission("chat", "admin")) {
            throw ForbiddenException("Удалять можно только собственные сообщения")
        }
        val currentVersion = row.get(M_VERSION)!!
        val expectedVersion = ChatParsing.parseOptionalVersion(request?.version)
        if (expectedVersion != null && expectedVersion != currentVersion) {
            throw ConflictException(
                "Сообщение было изменено",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to currentVersion.toString())
            )
        }
        if (row.get(M_REVOKED_AT) == null) {
            val ts = now()
            dsl.update(TASK_MESSAGES)
                .set(M_REVOKED_AT, ts)
                .set(M_REVOKED_BY, principal.userId)
                .set(M_VERSION, currentVersion + 1)
                .where(M_ID.eq(messageId))
                .execute()
        }
        val dto = getMessageById(messageId, principal.userId)
        appendAndPublishEvent(taskId, "MESSAGE_REVOKED", messageId, principal.userId, null, dto.version, mapOf("messageId" to messageId.toString()))
        return dto
    }

    // --- F073: POST /api/v1/tasks/{taskId}/chat/messages/{messageId}/forward ---
    @Transactional
    fun forwardMessage(taskId: Long, messageId: Long, request: ForwardMessageRequest, principal: SubjectPrincipal): ChatMessageDto {
        ensureTaskAccess(taskId, principal)
        val targetTaskId = ChatParsing.parseId(request.targetId, "targetId")
        ensureTaskAccess(targetTaskId, principal)

        val src = dsl.select(M_ID, M_CONTENT, M_REVOKED_AT)
            .from(TASK_MESSAGES)
            .where(M_ID.eq(messageId).and(M_TASK_ID.eq(taskId)))
            .fetchOne()
            ?: throw NotFoundException("Исходное сообщение не найдено")
        if (src.get(M_REVOKED_AT) != null) {
            throw ConflictException("Нельзя переслать удалённое сообщение", code = "MESSAGE_REVOKED")
        }

        val comment = request.comment?.trim().orEmpty()
        val combined = if (comment.isNotBlank()) "$comment\n${src.get(M_CONTENT)!!}" else src.get(M_CONTENT)!!
        val ts = now()
        val newId = dsl.insertInto(TASK_MESSAGES)
            .set(M_TASK_ID, targetTaskId)
            .set(M_AUTHOR_ID, principal.userId)
            .set(M_TYPE, ChatMessageType.USER.name)
            .set(M_CONTENT, combined)
            .set(M_CREATED_AT, ts)
            .set(M_FWD_TASK_ID, taskId)
            .set(M_FWD_MSG_ID, messageId)
            .set(M_VERSION, 0L)
            .returningResult(M_ID)
            .fetchOne()!!
            .value1()!!

        val dto = getMessageById(newId, principal.userId)
        appendAndPublishEvent(targetTaskId, "MESSAGE_CREATED", newId, principal.userId, null, dto.version, mapOf("message" to dto))
        return dto
    }

    // --- F074: POST /api/v1/tasks/{taskId}/chat/read ---
    @Transactional
    fun markRead(taskId: Long, request: MarkChatReadRequest, principal: SubjectPrincipal): Long {
        ensureTaskAccess(taskId, principal)
        val requestedId = ChatParsing.parseOptionalId(request.lastReadMessageId, "lastReadMessageId") ?: 0L
        val maxTaskMsgId = dsl.select(DSL.max(M_ID))
            .from(TASK_MESSAGES)
            .where(M_TASK_ID.eq(taskId))
            .fetchOne(0, Long::class.javaObjectType) ?: 0L
        val effective = requestedId.coerceAtMost(maxTaskMsgId)
        val current = dsl.select(RS_LAST_READ_MSG_ID)
            .from(TASK_READ_STATES)
            .where(RS_TASK_ID.eq(taskId).and(RS_USER_ID.eq(principal.userId)))
            .fetchOne(RS_LAST_READ_MSG_ID) ?: 0L
        val target = maxOf(current, effective)
        upsertReadState(taskId, principal.userId, target, now())
        return target
    }

    // --- F075: PUT /api/v1/tasks/{taskId}/chat/messages/{messageId}/reactions/{emoji} ---
    @Transactional
    fun addReaction(taskId: Long, messageId: Long, emoji: String, principal: SubjectPrincipal): List<ReactionSummaryDto> {
        ensureTaskAccess(taskId, principal)
        ensureTaskMessageExists(taskId, messageId)
        val cleanEmoji = emoji.trim().take(16)
        if (cleanEmoji.isBlank()) throw ValidationException("Эмодзи обязательно")

        dsl.insertInto(TASK_REACTIONS)
            .set(RX_MESSAGE_ID, messageId)
            .set(RX_USER_ID, principal.userId)
            .set(RX_EMOJI, cleanEmoji)
            .set(RX_CREATED_AT, now())
            .onConflict(RX_MESSAGE_ID, RX_USER_ID, RX_EMOJI)
            .doNothing()
            .execute()

        val summary = loadReactions(listOf(messageId), principal.userId)[messageId].orEmpty()
        appendAndPublishEvent(taskId, "REACTION_UPDATED", messageId, principal.userId, null, null, mapOf("reactions" to summary))
        return summary
    }

    // --- F076: DELETE /api/v1/tasks/{taskId}/chat/messages/{messageId}/reactions/{emoji} ---
    @Transactional
    fun removeReaction(taskId: Long, messageId: Long, emoji: String, principal: SubjectPrincipal): List<ReactionSummaryDto> {
        ensureTaskAccess(taskId, principal)
        ensureTaskMessageExists(taskId, messageId)
        val cleanEmoji = emoji.trim().take(16)
        dsl.deleteFrom(TASK_REACTIONS)
            .where(RX_MESSAGE_ID.eq(messageId).and(RX_USER_ID.eq(principal.userId)).and(RX_EMOJI.eq(cleanEmoji)))
            .execute()

        val summary = loadReactions(listOf(messageId), principal.userId)[messageId].orEmpty()
        appendAndPublishEvent(taskId, "REACTION_UPDATED", messageId, principal.userId, null, null, mapOf("reactions" to summary))
        return summary
    }

    // --- F077 / F078: PUT / DELETE /api/v1/tasks/{taskId}/chat/pin ---
    @Transactional
    fun setDialogPinned(taskId: Long, pinned: Boolean, principal: SubjectPrincipal): Boolean {
        ensureTaskAccess(taskId, principal)
        if (pinned) {
            dsl.insertInto(TASK_DIALOG_PINS)
                .set(PIN_TASK_ID, taskId)
                .set(PIN_USER_ID, principal.userId)
                .set(PIN_AT, now())
                .onConflict(PIN_TASK_ID, PIN_USER_ID)
                .doNothing()
                .execute()
        } else {
            dsl.deleteFrom(TASK_DIALOG_PINS)
                .where(PIN_TASK_ID.eq(taskId).and(PIN_USER_ID.eq(principal.userId)))
                .execute()
        }
        appendAndPublishEvent(taskId, "DIALOG_PIN_UPDATED", null, principal.userId, pinned, null, mapOf("pinned" to pinned))
        return pinned
    }

    // --- F079: GET /api/v1/tasks/{taskId}/chat/search ---
    @Transactional(readOnly = true)
    fun searchMessages(taskId: Long, query: String?, limit: Int, principal: SubjectPrincipal): List<ChatSearchResultDto> {
        ensureTaskAccess(taskId, principal)
        val q = query?.trim().orEmpty()
        if (q.isBlank()) return emptyList()
        val pageSize = ChatParsing.parseLimit(limit, defaultValue = 20, maxValue = 100)

        val rows = dsl.select(
            M_ID, M_TASK_ID, M_AUTHOR_ID, U_FULL_NAME, M_TYPE, M_CONTENT, M_CREATED_AT,
            M_EDITED_AT, M_REVOKED_AT, M_REVOKED_BY, M_REPLY_TO_ID,
            M_FWD_TASK_ID, M_FWD_MSG_ID, M_VERSION
        )
            .from(TASK_MESSAGES)
            .leftJoin(USERS).on(U_ID.eq(M_AUTHOR_ID))
            .where(
                M_TASK_ID.eq(taskId)
                    .and(M_REVOKED_AT.isNull)
                    .and(M_CONTENT.containsIgnoreCase(q))
            )
            .orderBy(M_ID.desc())
            .limit(pageSize)
            .fetch()

        return rows.map { r ->
            val msg = ChatMessageDto(
                id = r.get(M_ID)!!.toString(),
                taskId = r.get(M_TASK_ID)!!.toString(),
                authorId = r.get(M_AUTHOR_ID)?.toString(),
                authorName = r.get(U_FULL_NAME),
                type = ChatMessageType.valueOf(r.get(M_TYPE)!!),
                content = r.get(M_CONTENT)!!,
                createdAt = ChatParsing.formatUtc(r.get(M_CREATED_AT))!!,
                editedAt = ChatParsing.formatUtc(r.get(M_EDITED_AT)),
                revokedAt = null,
                revokedBy = null,
                replyToMessageId = r.get(M_REPLY_TO_ID)?.toString(),
                forwardedFromTaskId = r.get(M_FWD_TASK_ID)?.toString(),
                forwardedFromMessageId = r.get(M_FWD_MSG_ID)?.toString(),
                version = r.get(M_VERSION)!!.toString()
            )
            ChatSearchResultDto(
                message = msg,
                snippet = ChatParsing.buildSnippet(msg.content, q)
            )
        }
    }

    // --- F080: GET /api/v1/tasks/chat/list ---
    @Transactional(readOnly = true)
    fun listTaskChats(query: String?, filter: String?, limit: Int, principal: SubjectPrincipal): List<TaskChatListItemDto> {
        val pageSize = ChatParsing.parseLimit(limit, defaultValue = 100, maxValue = 200)
        val uid = principal.userId
        val hasAdminAccess = principal.hasPermission("tasks", "read_any") || principal.hasPermission("chat", "admin")

        val accessCondition = if (hasAdminAccess) {
            DSL.trueCondition()
        } else {
            T_INITIATOR_ID.eq(uid)
                .or(T_ASSIGNEE_ID.eq(uid))
                .or(T_REVIEWER_ID.eq(uid))
                .or(DSL.exists(DSL.selectOne().from(TASK_PARTICIPANTS).where(TP_TASK_ID.eq(T_ID).and(TP_USER_ID.eq(uid)))))
                .or(DSL.exists(DSL.selectOne().from(PROJECT_MEMBERS).where(PM_PROJECT_ID.eq(T_PROJECT_ID).and(PM_USER_ID.eq(uid)))))
        }

        val searchCondition = if (!query.isNullOrBlank()) {
            val q = query.trim()
            T_TITLE.containsIgnoreCase(q).or(T_NUMBER.containsIgnoreCase(q))
        } else {
            DSL.trueCondition()
        }

        val tasks = dsl.select(T_ID, T_NUMBER, T_TITLE, T_STATUS)
            .from(TASKS)
            .where(accessCondition.and(searchCondition))
            .orderBy(T_ID.desc())
            .limit(pageSize)
            .fetch()

        if (tasks.isEmpty()) return emptyList()
        val taskIds = tasks.mapNotNull { it.get(T_ID) }

        val pins = dsl.select(PIN_TASK_ID).from(TASK_DIALOG_PINS)
            .where(PIN_USER_ID.eq(uid).and(PIN_TASK_ID.`in`(taskIds)))
            .fetchSet(PIN_TASK_ID)

        val states = dsl.select(DS_TASK_ID, DS_MUTED, DS_ARCHIVED).from(TASK_DIALOG_STATES)
            .where(DS_USER_ID.eq(uid).and(DS_TASK_ID.`in`(taskIds)))
            .fetch()
            .associate { it.get(DS_TASK_ID)!! to (it.get(DS_MUTED)!! to it.get(DS_ARCHIVED)!!) }

        val readStates = dsl.select(RS_TASK_ID, RS_LAST_READ_MSG_ID).from(TASK_READ_STATES)
            .where(RS_USER_ID.eq(uid).and(RS_TASK_ID.`in`(taskIds)))
            .fetch()
            .associate { it.get(RS_TASK_ID)!! to it.get(RS_LAST_READ_MSG_ID)!! }

        val normalizedFilter = filter?.trim()?.uppercase().orEmpty().ifBlank { "ALL" }

        val items = tasks.map { t ->
            val taskId = t.get(T_ID)!!
            val lastRead = readStates[taskId] ?: 0L
            val unread = dsl.fetchCount(
                TASK_MESSAGES,
                M_TASK_ID.eq(taskId).and(M_ID.gt(lastRead)).and(M_REVOKED_AT.isNull).and(M_AUTHOR_ID.ne(uid))
            )
            val lastMsg = dsl.select(M_ID, M_CONTENT, M_CREATED_AT, M_REVOKED_AT)
                .from(TASK_MESSAGES)
                .where(M_TASK_ID.eq(taskId))
                .orderBy(M_ID.desc())
                .limit(1)
                .fetchOne()
            val (muted, archived) = states[taskId] ?: (false to false)
            TaskChatListItemDto(
                taskId = taskId.toString(),
                taskNumber = t.get(T_NUMBER)!!,
                taskTitle = t.get(T_TITLE)!!,
                taskStatus = t.get(T_STATUS)!!,
                unreadCount = unread,
                isPinned = taskId in pins,
                muted = muted,
                archived = archived,
                lastMessageId = lastMsg?.get(M_ID)?.toString(),
                lastMessagePreview = if (lastMsg?.get(M_REVOKED_AT) != null) "Сообщение удалено" else lastMsg?.get(M_CONTENT)?.take(120),
                lastMessageAt = ChatParsing.formatUtc(lastMsg?.get(M_CREATED_AT))
            )
        }

        val filtered = when (normalizedFilter) {
            "UNREAD" -> items.filter { it.unreadCount > 0 && !it.archived }
            "PINNED" -> items.filter { it.isPinned && !it.archived }
            "ARCHIVED" -> items.filter { it.archived }
            else -> items.filter { !it.archived }
        }

        return filtered.sortedWith(
            compareByDescending<TaskChatListItemDto> { it.isPinned }
                .thenByDescending { it.lastMessageAt ?: "" }
                .thenByDescending { it.taskId.toLong() }
        )
    }

    // --- F081: Event log replay for task chat WS/SSE ---
    @Transactional(readOnly = true)
    fun replayEvents(taskId: Long, after: Long?, afterEvent: String?, principal: SubjectPrincipal): List<ChatWsEventDto> {
        ensureTaskAccess(taskId, principal)
        val afterEventSeq = afterEvent?.let { evId ->
            dsl.select(EV_ID).from(TASK_EVENTS)
                .where(EV_TASK_ID.eq(taskId).and(EV_EVENT_ID.eq(runCatching { UUID.fromString(evId) }.getOrNull())))
                .fetchOne(EV_ID)
        }
        val minId = maxOf(after ?: 0L, afterEventSeq ?: 0L)
        return dsl.select(EV_ID, EV_EVENT_ID, EV_TASK_ID, EV_CATEGORY, EV_ACTOR_USER_ID, EV_PAYLOAD, EV_CREATED_AT)
            .from(TASK_EVENTS)
            .where(EV_TASK_ID.eq(taskId).and(EV_ID.gt(minId)))
            .orderBy(EV_ID.asc())
            .limit(200)
            .fetch()
            .map { r ->
                @Suppress("UNCHECKED_CAST")
                val dataMap = runCatching {
                    objectMapper.readValue(r.get(EV_PAYLOAD)!!.data(), Map::class.java) as Map<String, Any?>
                }.getOrDefault(emptyMap())
                ChatWsEventDto(
                    seq = r.get(EV_ID)!!.toString(),
                    eventId = r.get(EV_EVENT_ID)!!.toString(),
                    type = r.get(EV_CATEGORY)!!,
                    resourceId = r.get(EV_TASK_ID)!!.toString(),
                    actorUserId = r.get(EV_ACTOR_USER_ID)?.toString(),
                    occurredAt = ChatParsing.formatUtc(r.get(EV_CREATED_AT))!!,
                    data = dataMap
                )
            }
    }

    @Transactional
    fun setDialogState(taskId: Long, muted: Boolean?, archived: Boolean?, pinned: Boolean?, principal: SubjectPrincipal) {
        ensureTaskAccess(taskId, principal)
        if (pinned != null) {
            setDialogPinned(taskId, pinned, principal)
        }
        if (muted != null || archived != null) {
            val current = dsl.select(DS_MUTED, DS_ARCHIVED)
                .from(TASK_DIALOG_STATES)
                .where(DS_TASK_ID.eq(taskId).and(DS_USER_ID.eq(principal.userId)))
                .fetchOne()
            val nextMuted = muted ?: (current?.get(DS_MUTED) ?: false)
            val nextArchived = archived ?: (current?.get(DS_ARCHIVED) ?: false)
            dsl.insertInto(TASK_DIALOG_STATES)
                .set(DS_TASK_ID, taskId)
                .set(DS_USER_ID, principal.userId)
                .set(DS_MUTED, nextMuted)
                .set(DS_ARCHIVED, nextArchived)
                .set(DS_UPDATED_AT, now())
                .onConflict(DS_TASK_ID, DS_USER_ID)
                .doUpdate()
                .set(DS_MUTED, nextMuted)
                .set(DS_ARCHIVED, nextArchived)
                .set(DS_UPDATED_AT, now())
                .execute()
        }
    }

    private fun getMessageById(messageId: Long, viewerId: Long): ChatMessageDto {
        val r = dsl.select(
            M_ID, M_TASK_ID, M_AUTHOR_ID, U_FULL_NAME, M_TYPE, M_CONTENT, M_CREATED_AT,
            M_EDITED_AT, M_REVOKED_AT, M_REVOKED_BY, M_REPLY_TO_ID,
            M_FWD_TASK_ID, M_FWD_MSG_ID, M_VERSION
        )
            .from(TASK_MESSAGES)
            .leftJoin(USERS).on(U_ID.eq(M_AUTHOR_ID))
            .where(M_ID.eq(messageId))
            .fetchOne()!!
        val revokedAt = r.get(M_REVOKED_AT)
        return ChatMessageDto(
            id = r.get(M_ID)!!.toString(),
            taskId = r.get(M_TASK_ID)!!.toString(),
            authorId = r.get(M_AUTHOR_ID)?.toString(),
            authorName = r.get(U_FULL_NAME),
            type = ChatMessageType.valueOf(r.get(M_TYPE)!!),
            content = if (revokedAt != null) "Сообщение удалено" else r.get(M_CONTENT)!!,
            createdAt = ChatParsing.formatUtc(r.get(M_CREATED_AT))!!,
            editedAt = ChatParsing.formatUtc(r.get(M_EDITED_AT)),
            revokedAt = ChatParsing.formatUtc(revokedAt),
            revokedBy = r.get(M_REVOKED_BY)?.toString(),
            replyToMessageId = r.get(M_REPLY_TO_ID)?.toString(),
            forwardedFromTaskId = r.get(M_FWD_TASK_ID)?.toString(),
            forwardedFromMessageId = r.get(M_FWD_MSG_ID)?.toString(),
            mentionedUserIds = loadMentions(listOf(messageId))[messageId].orEmpty(),
            reactions = loadReactions(listOf(messageId), viewerId)[messageId].orEmpty(),
            attachments = if (revokedAt != null) emptyList() else loadAttachments(listOf(messageId))[messageId].orEmpty(),
            version = r.get(M_VERSION)!!.toString()
        )
    }

    private fun ensureTaskMessageExists(taskId: Long, messageId: Long) {
        val exists = dsl.fetchExists(
            DSL.selectOne().from(TASK_MESSAGES).where(M_ID.eq(messageId).and(M_TASK_ID.eq(taskId)))
        )
        if (!exists) throw NotFoundException("Сообщение не найдено")
    }

    private fun persistMentions(messageId: Long, content: String, ts: OffsetDateTime): List<Long> {
        val logins = ChatParsing.extractMentionLogins(content)
        if (logins.isEmpty()) return emptyList()
        val userIds = dsl.select(U_ID)
            .from(USERS)
            .where(DSL.lower(U_LOGIN).`in`(logins).and(U_ACTIVE.isTrue))
            .fetch(U_ID)
        userIds.forEach { userId ->
            dsl.insertInto(TASK_MENTIONS)
                .set(MEN_MESSAGE_ID, messageId)
                .set(MEN_USER_ID, userId)
                .set(MEN_CREATED_AT, ts)
                .onConflict(MEN_MESSAGE_ID, MEN_USER_ID)
                .doNothing()
                .execute()
        }
        return userIds
    }

    private fun upsertReadState(taskId: Long, userId: Long, messageId: Long, ts: OffsetDateTime) {
        dsl.insertInto(TASK_READ_STATES)
            .set(RS_TASK_ID, taskId)
            .set(RS_USER_ID, userId)
            .set(RS_LAST_READ_MSG_ID, messageId)
            .set(RS_LAST_READ_AT, ts)
            .onConflict(RS_TASK_ID, RS_USER_ID)
            .doUpdate()
            .set(RS_LAST_READ_MSG_ID, DSL.greatest(RS_LAST_READ_MSG_ID, DSL.`val`(messageId)))
            .set(RS_LAST_READ_AT, ts)
            .execute()
    }

    private fun loadMentions(messageIds: List<Long>): Map<Long, List<String>> {
        if (messageIds.isEmpty()) return emptyMap()
        return dsl.select(MEN_MESSAGE_ID, MEN_USER_ID)
            .from(TASK_MENTIONS)
            .where(MEN_MESSAGE_ID.`in`(messageIds))
            .fetch()
            .groupBy({ it.get(MEN_MESSAGE_ID)!! }, { it.get(MEN_USER_ID)!!.toString() })
    }

    private fun loadReactions(messageIds: List<Long>, viewerId: Long): Map<Long, List<ReactionSummaryDto>> {
        if (messageIds.isEmpty()) return emptyMap()
        val rows = dsl.select(RX_MESSAGE_ID, RX_EMOJI, RX_USER_ID)
            .from(TASK_REACTIONS)
            .where(RX_MESSAGE_ID.`in`(messageIds))
            .fetch()
        return rows.groupBy { it.get(RX_MESSAGE_ID)!! }
            .mapValues { (_, list) ->
                list.groupBy { it.get(RX_EMOJI)!! }
                    .map { (emoji, reactions) ->
                        val userIds = reactions.map { it.get(RX_USER_ID)!!.toString() }
                        ReactionSummaryDto(
                            emoji = emoji,
                            count = userIds.size,
                            reactedByMe = reactions.any { it.get(RX_USER_ID) == viewerId },
                            userIds = userIds
                        )
                    }
                    .sortedBy { it.emoji }
            }
    }

    private fun loadAttachments(messageIds: List<Long>): Map<Long, List<ChatAttachmentDto>> {
        if (messageIds.isEmpty()) return emptyMap()
        return dsl.select(A_ID, A_ENTITY_ID, A_FILE_NAME, A_MIME_TYPE, B_SIZE_BYTES, A_UPLOADED_BY, A_UPLOADED_AT)
            .from(ATTACHMENTS)
            .join(BLOBS).on(B_ID.eq(A_BLOB_ID))
            .where(A_ENTITY_TYPE.eq(ATTACHMENT_ENTITY_TYPE).and(A_ENTITY_ID.`in`(messageIds)))
            .fetch()
            .groupBy({ it.get(A_ENTITY_ID)!! }) { r ->
                ChatAttachmentDto(
                    id = r.get(A_ID)!!.toString(),
                    fileName = r.get(A_FILE_NAME)!!,
                    mimeType = r.get(A_MIME_TYPE),
                    sizeBytes = r.get(B_SIZE_BYTES)!!.toString(),
                    uploadedBy = r.get(A_UPLOADED_BY)!!.toString(),
                    uploadedAt = ChatParsing.formatUtc(r.get(A_UPLOADED_AT))!!
                )
            }
    }

    private fun appendAndPublishEvent(
        taskId: Long,
        category: String,
        messageId: Long?,
        actorUserId: Long,
        isPinned: Boolean?,
        version: String?,
        data: Map<String, Any?>
    ) {
        val ts = now()
        val eventId = UUID.randomUUID()
        val payloadJson = JSONB.valueOf(objectMapper.writeValueAsString(data))
        val seqId = dsl.insertInto(TASK_EVENTS)
            .set(EV_EVENT_ID, eventId)
            .set(EV_TASK_ID, taskId)
            .set(EV_CATEGORY, category)
            .set(EV_MESSAGE_ID, messageId)
            .set(EV_ACTOR_USER_ID, actorUserId)
            .set(EV_IS_PINNED, isPinned)
            .set(EV_PAYLOAD, payloadJson)
            .set(EV_CREATED_AT, ts)
            .returningResult(EV_ID)
            .fetchOne()!!
            .value1()!!

        realtimeEventHub.publishTaskEvent(
            taskId,
            ChatWsEventDto(
                seq = seqId.toString(),
                eventId = eventId.toString(),
                type = category,
                resourceId = taskId.toString(),
                actorUserId = actorUserId.toString(),
                version = version,
                occurredAt = ChatParsing.formatUtc(ts)!!,
                data = data
            )
        )
    }

    companion object {
        private const val ATTACHMENT_ENTITY_TYPE = "TASK_CHAT_MESSAGE"

        private val USERS = DSL.table(DSL.name("iam", "users"))
        private val U_ID = DSL.field(DSL.name("iam", "users", "id"), Long::class.javaObjectType)
        private val U_LOGIN = DSL.field(DSL.name("iam", "users", "login"), String::class.java)
        private val U_FULL_NAME = DSL.field(DSL.name("iam", "users", "full_name"), String::class.java)
        private val U_ACTIVE = DSL.field(DSL.name("iam", "users", "active"), Boolean::class.javaObjectType)

        private val TASKS = DSL.table(DSL.name("planning", "tasks"))
        private val T_ID = DSL.field(DSL.name("planning", "tasks", "id"), Long::class.javaObjectType)
        private val T_NUMBER = DSL.field(DSL.name("planning", "tasks", "number"), String::class.java)
        private val T_TITLE = DSL.field(DSL.name("planning", "tasks", "title"), String::class.java)
        private val T_STATUS = DSL.field(DSL.name("planning", "tasks", "status"), String::class.java)
        private val T_INITIATOR_ID = DSL.field(DSL.name("planning", "tasks", "initiator_id"), Long::class.javaObjectType)
        private val T_ASSIGNEE_ID = DSL.field(DSL.name("planning", "tasks", "assignee_id"), Long::class.javaObjectType)
        private val T_REVIEWER_ID = DSL.field(DSL.name("planning", "tasks", "reviewer_id"), Long::class.javaObjectType)
        private val T_PROJECT_ID = DSL.field(DSL.name("planning", "tasks", "project_id"), Long::class.javaObjectType)

        private val TASK_PARTICIPANTS = DSL.table(DSL.name("planning", "task_participants"))
        private val TP_TASK_ID = DSL.field(DSL.name("planning", "task_participants", "task_id"), Long::class.javaObjectType)
        private val TP_USER_ID = DSL.field(DSL.name("planning", "task_participants", "user_id"), Long::class.javaObjectType)

        private val PROJECT_MEMBERS = DSL.table(DSL.name("planning", "project_members"))
        private val PM_PROJECT_ID = DSL.field(DSL.name("planning", "project_members", "project_id"), Long::class.javaObjectType)
        private val PM_USER_ID = DSL.field(DSL.name("planning", "project_members", "user_id"), Long::class.javaObjectType)

        private val TASK_MESSAGES = DSL.table(DSL.name("chat", "task_chat_messages"))
        private val M_ID = DSL.field(DSL.name("chat", "task_chat_messages", "id"), Long::class.javaObjectType)
        private val M_TASK_ID = DSL.field(DSL.name("chat", "task_chat_messages", "task_id"), Long::class.javaObjectType)
        private val M_AUTHOR_ID = DSL.field(DSL.name("chat", "task_chat_messages", "author_id"), Long::class.javaObjectType)
        private val M_TYPE = DSL.field(DSL.name("chat", "task_chat_messages", "type"), String::class.java)
        private val M_CONTENT = DSL.field(DSL.name("chat", "task_chat_messages", "content"), String::class.java)
        private val M_CREATED_AT = DSL.field(DSL.name("chat", "task_chat_messages", "created_at"), OffsetDateTime::class.java)
        private val M_IDEMPOTENCY_KEY = DSL.field(DSL.name("chat", "task_chat_messages", "idempotency_key"), String::class.java)
        private val M_REPLY_TO_ID = DSL.field(DSL.name("chat", "task_chat_messages", "reply_to_id"), Long::class.javaObjectType)
        private val M_FWD_TASK_ID = DSL.field(DSL.name("chat", "task_chat_messages", "forwarded_from_task_id"), Long::class.javaObjectType)
        private val M_FWD_MSG_ID = DSL.field(DSL.name("chat", "task_chat_messages", "forwarded_from_message_id"), Long::class.javaObjectType)
        private val M_EDITED_AT = DSL.field(DSL.name("chat", "task_chat_messages", "edited_at"), OffsetDateTime::class.java)
        private val M_REVOKED_AT = DSL.field(DSL.name("chat", "task_chat_messages", "revoked_at"), OffsetDateTime::class.java)
        private val M_REVOKED_BY = DSL.field(DSL.name("chat", "task_chat_messages", "revoked_by"), Long::class.javaObjectType)
        private val M_VERSION = DSL.field(DSL.name("chat", "task_chat_messages", "version"), Long::class.javaObjectType)

        private val TASK_REVISIONS = DSL.table(DSL.name("chat", "task_chat_message_revisions"))
        private val REV_MESSAGE_ID = DSL.field(DSL.name("chat", "task_chat_message_revisions", "message_id"), Long::class.javaObjectType)
        private val REV_PREVIOUS_CONTENT = DSL.field(DSL.name("chat", "task_chat_message_revisions", "previous_content"), String::class.java)
        private val REV_EDITED_BY = DSL.field(DSL.name("chat", "task_chat_message_revisions", "edited_by"), Long::class.javaObjectType)
        private val REV_EDITED_AT = DSL.field(DSL.name("chat", "task_chat_message_revisions", "edited_at"), OffsetDateTime::class.java)

        private val TASK_MENTIONS = DSL.table(DSL.name("chat", "task_chat_mentions"))
        private val MEN_MESSAGE_ID = DSL.field(DSL.name("chat", "task_chat_mentions", "message_id"), Long::class.javaObjectType)
        private val MEN_USER_ID = DSL.field(DSL.name("chat", "task_chat_mentions", "mentioned_user_id"), Long::class.javaObjectType)
        private val MEN_CREATED_AT = DSL.field(DSL.name("chat", "task_chat_mentions", "created_at"), OffsetDateTime::class.java)

        private val TASK_REACTIONS = DSL.table(DSL.name("chat", "task_chat_reactions"))
        private val RX_MESSAGE_ID = DSL.field(DSL.name("chat", "task_chat_reactions", "message_id"), Long::class.javaObjectType)
        private val RX_USER_ID = DSL.field(DSL.name("chat", "task_chat_reactions", "user_id"), Long::class.javaObjectType)
        private val RX_EMOJI = DSL.field(DSL.name("chat", "task_chat_reactions", "emoji"), String::class.java)
        private val RX_CREATED_AT = DSL.field(DSL.name("chat", "task_chat_reactions", "created_at"), OffsetDateTime::class.java)

        private val TASK_READ_STATES = DSL.table(DSL.name("chat", "task_chat_read_states"))
        private val RS_TASK_ID = DSL.field(DSL.name("chat", "task_chat_read_states", "task_id"), Long::class.javaObjectType)
        private val RS_USER_ID = DSL.field(DSL.name("chat", "task_chat_read_states", "user_id"), Long::class.javaObjectType)
        private val RS_LAST_READ_MSG_ID = DSL.field(DSL.name("chat", "task_chat_read_states", "last_read_message_id"), Long::class.javaObjectType)
        private val RS_LAST_READ_AT = DSL.field(DSL.name("chat", "task_chat_read_states", "last_read_at"), OffsetDateTime::class.java)

        private val TASK_DIALOG_PINS = DSL.table(DSL.name("chat", "task_chat_dialog_pins"))
        private val PIN_TASK_ID = DSL.field(DSL.name("chat", "task_chat_dialog_pins", "task_id"), Long::class.javaObjectType)
        private val PIN_USER_ID = DSL.field(DSL.name("chat", "task_chat_dialog_pins", "user_id"), Long::class.javaObjectType)
        private val PIN_AT = DSL.field(DSL.name("chat", "task_chat_dialog_pins", "pinned_at"), OffsetDateTime::class.java)

        private val TASK_DIALOG_STATES = DSL.table(DSL.name("chat", "task_chat_dialog_states"))
        private val DS_TASK_ID = DSL.field(DSL.name("chat", "task_chat_dialog_states", "task_id"), Long::class.javaObjectType)
        private val DS_USER_ID = DSL.field(DSL.name("chat", "task_chat_dialog_states", "user_id"), Long::class.javaObjectType)
        private val DS_MUTED = DSL.field(DSL.name("chat", "task_chat_dialog_states", "muted"), Boolean::class.javaObjectType)
        private val DS_ARCHIVED = DSL.field(DSL.name("chat", "task_chat_dialog_states", "archived"), Boolean::class.javaObjectType)
        private val DS_UPDATED_AT = DSL.field(DSL.name("chat", "task_chat_dialog_states", "updated_at"), OffsetDateTime::class.java)

        private val TASK_EVENTS = DSL.table(DSL.name("chat", "task_chat_event_log"))
        private val EV_ID = DSL.field(DSL.name("chat", "task_chat_event_log", "id"), Long::class.javaObjectType)
        private val EV_EVENT_ID = DSL.field(DSL.name("chat", "task_chat_event_log", "event_id"), UUID::class.java)
        private val EV_TASK_ID = DSL.field(DSL.name("chat", "task_chat_event_log", "task_id"), Long::class.javaObjectType)
        private val EV_CATEGORY = DSL.field(DSL.name("chat", "task_chat_event_log", "category"), String::class.java)
        private val EV_MESSAGE_ID = DSL.field(DSL.name("chat", "task_chat_event_log", "message_id"), Long::class.javaObjectType)
        private val EV_ACTOR_USER_ID = DSL.field(DSL.name("chat", "task_chat_event_log", "actor_user_id"), Long::class.javaObjectType)
        private val EV_IS_PINNED = DSL.field(DSL.name("chat", "task_chat_event_log", "is_pinned"), Boolean::class.javaObjectType)
        private val EV_PAYLOAD = DSL.field(DSL.name("chat", "task_chat_event_log", "payload"), JSONB::class.java)
        private val EV_CREATED_AT = DSL.field(DSL.name("chat", "task_chat_event_log", "created_at"), OffsetDateTime::class.java)

        private val BLOBS = DSL.table(DSL.name("platform", "blob"))
        private val B_ID = DSL.field(DSL.name("platform", "blob", "id"), Long::class.javaObjectType)
        private val B_OBJECT_KEY = DSL.field(DSL.name("platform", "blob", "object_key"), String::class.java)
        private val B_SHA256 = DSL.field(DSL.name("platform", "blob", "sha256"), String::class.java)
        private val B_SIZE_BYTES = DSL.field(DSL.name("platform", "blob", "size_bytes"), Long::class.javaObjectType)
        private val B_STATE = DSL.field(DSL.name("platform", "blob", "state"), String::class.java)
        private val B_CREATED_AT = DSL.field(DSL.name("platform", "blob", "created_at"), OffsetDateTime::class.java)

        private val ATTACHMENTS = DSL.table(DSL.name("platform", "attachments"))
        private val A_ID = DSL.field(DSL.name("platform", "attachments", "id"), Long::class.javaObjectType)
        private val A_ENTITY_TYPE = DSL.field(DSL.name("platform", "attachments", "entity_type"), String::class.java)
        private val A_ENTITY_ID = DSL.field(DSL.name("platform", "attachments", "entity_id"), Long::class.javaObjectType)
        private val A_FILE_NAME = DSL.field(DSL.name("platform", "attachments", "file_name"), String::class.java)
        private val A_BLOB_ID = DSL.field(DSL.name("platform", "attachments", "blob_id"), Long::class.javaObjectType)
        private val A_MIME_TYPE = DSL.field(DSL.name("platform", "attachments", "mime_type"), String::class.java)
        private val A_UPLOADED_BY = DSL.field(DSL.name("platform", "attachments", "uploaded_by"), Long::class.javaObjectType)
        private val A_UPLOADED_AT = DSL.field(DSL.name("platform", "attachments", "uploaded_at"), OffsetDateTime::class.java)
    }
}
