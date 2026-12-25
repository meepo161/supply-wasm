package org.supply.chat.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.jooq.DSLContext
import org.jooq.JSONB
import org.jooq.impl.DSL
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import org.supply.chat.api.ChatAttachmentDto
import org.supply.chat.api.ChatWsEventDto
import org.supply.chat.api.ConversationAiSummaryDto
import org.supply.chat.api.ConversationDto
import org.supply.chat.api.ConversationKind
import org.supply.chat.api.ConversationMessageDto
import org.supply.chat.api.ConversationMessagePageDto
import org.supply.chat.api.ConversationParticipantDto
import org.supply.chat.api.ConversationParticipantRole
import org.supply.chat.api.CreateConversationRequest
import org.supply.chat.api.CreatePollRequest
import org.supply.chat.api.EditMessageRequest
import org.supply.chat.api.ForwardMessageRequest
import org.supply.chat.api.MarkChatReadRequest
import org.supply.chat.api.PinnedMessageDto
import org.supply.chat.api.PollDto
import org.supply.chat.api.PollOptionDto
import org.supply.chat.api.PresenceStatus
import org.supply.chat.api.ReactionSummaryDto
import org.supply.chat.api.ScheduledDispatchReportDto
import org.supply.chat.api.ScheduledMessageRequest
import org.supply.chat.api.SendChatMessageRequest
import org.supply.chat.api.UpdateConversationMembersRequest
import org.supply.chat.api.UpdateConversationRequest
import org.supply.chat.api.UserPresenceDto
import org.supply.chat.api.VotePollRequest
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
class ConversationService(
    private val dsl: DSLContext,
    private val clock: Clock,
    private val objectMapper: ObjectMapper,
    private val blobStorage: ChatBlobStorage,
    private val notificationService: NotificationAndPushService,
    private val realtimeEventHub: RealtimeEventHub
) {

    private fun now(): OffsetDateTime = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)

    fun ensureMember(conversationId: Long, principal: SubjectPrincipal): ConversationParticipantRole {
        val convExists = dsl.fetchExists(DSL.selectOne().from(CONVERSATIONS).where(C_ID.eq(conversationId)))
        if (!convExists) throw NotFoundException("Беседа не найдена")

        val role = dsl.select(CP_ROLE)
            .from(CONV_PARTICIPANTS)
            .where(CP_CONV_ID.eq(conversationId).and(CP_USER_ID.eq(principal.userId)))
            .fetchOne(CP_ROLE)
        if (role != null) {
            return ConversationParticipantRole.valueOf(role)
        }
        if (principal.hasPermission("chat", "admin")) {
            return ConversationParticipantRole.ADMIN
        }
        throw ForbiddenException("Нет доступа к беседе")
    }

    // --- F101: GET /api/v1/conversations ---
    @Transactional(readOnly = true)
    fun list(principal: SubjectPrincipal): List<ConversationDto> {
        val convIds = dsl.select(CP_CONV_ID)
            .from(CONV_PARTICIPANTS)
            .where(CP_USER_ID.eq(principal.userId))
            .fetch(CP_CONV_ID)
        if (convIds.isEmpty()) return emptyList()
        return convIds.map { loadConversation(it, principal.userId) }
            .sortedWith(
                compareByDescending<ConversationDto> { it.pinned }
                    .thenByDescending { it.lastMessageAt ?: it.createdAt }
            )
    }

    // --- F102: POST /api/v1/conversations ---
    @Transactional
    fun create(request: CreateConversationRequest, principal: SubjectPrincipal): Pair<ConversationDto, Boolean> {
        val participantIds = request.participantIds
            .map { ChatParsing.parseId(it, "participantIds") }
            .toMutableSet()
        participantIds.add(principal.userId)

        if (request.kind == ConversationKind.DIRECT) {
            if (participantIds.size != 2) {
                throw ValidationException("Личная беседа должна содержать ровно двух участников")
            }
            val list = participantIds.toList()
            val directKey = ChatParsing.directKey(list[0], list[1])
            val existingId = dsl.select(C_ID)
                .from(CONVERSATIONS)
                .where(C_DIRECT_KEY.eq(directKey))
                .fetchOne(C_ID)
            if (existingId != null) {
                return loadConversation(existingId, principal.userId) to false
            }
            val convId = insertConversation(ConversationKind.DIRECT, null, null, directKey, false, principal.userId, list)
            return loadConversation(convId, principal.userId) to true
        }

        if (request.kind == ConversationKind.PROJECT) {
            val projectId = ChatParsing.parseId(request.projectId, "projectId")
            return ensureProjectChat(projectId, principal) to false
        }

        val title = request.title?.trim()?.takeIf { it.isNotBlank() }
            ?: throw ValidationException("Укажите название групповой беседы")
        val convId = insertConversation(ConversationKind.GROUP, title, null, null, false, principal.userId, participantIds.toList())
        return loadConversation(convId, principal.userId) to true
    }

    // --- F086: POST /api/v1/conversations/saved ---
    @Transactional
    fun getOrCreateSavedMessages(principal: SubjectPrincipal): ConversationDto {
        val key = ChatParsing.savedKey(principal.userId)
        val existingId = dsl.select(C_ID)
            .from(CONVERSATIONS)
            .where(C_DIRECT_KEY.eq(key))
            .fetchOne(C_ID)
        if (existingId != null) {
            return loadConversation(existingId, principal.userId)
        }
        val convId = insertConversation(
            kind = ConversationKind.DIRECT,
            title = "Избранное",
            projectId = null,
            directKey = key,
            isSaved = true,
            creatorId = principal.userId,
            participantIds = listOf(principal.userId)
        )
        return loadConversation(convId, principal.userId)
    }

    // --- F112: POST /api/v1/projects/{projectId}/chat ---
    @Transactional
    fun ensureProjectChat(projectId: Long, principal: SubjectPrincipal): ConversationDto {
        val project = dsl.select(P_ID, P_NAME, P_OWNER_ID)
            .from(PROJECTS)
            .where(P_ID.eq(projectId))
            .fetchOne()
            ?: throw NotFoundException("Проект не найден")

        val isProjectMember = project.get(P_OWNER_ID) == principal.userId ||
            principal.hasPermission("projects", "read_any") ||
            principal.hasPermission("chat", "admin") ||
            dsl.fetchExists(
                DSL.selectOne().from(PROJECT_MEMBERS)
                    .where(PM_PROJECT_ID.eq(projectId).and(PM_USER_ID.eq(principal.userId)))
            )
        if (!isProjectMember) throw ForbiddenException("Нет доступа к проекту")

        val existingId = dsl.select(C_ID)
            .from(CONVERSATIONS)
            .where(C_PROJECT_ID.eq(projectId).and(C_KIND.eq(ConversationKind.PROJECT.name)))
            .fetchOne(C_ID)

        val memberIds = dsl.select(PM_USER_ID).from(PROJECT_MEMBERS)
            .where(PM_PROJECT_ID.eq(projectId))
            .fetch(PM_USER_ID)
            .toMutableSet()
        project.get(P_OWNER_ID)?.let { memberIds.add(it) }
        memberIds.add(principal.userId)

        val convId = existingId ?: insertConversation(
            kind = ConversationKind.PROJECT,
            title = "Проект: ${project.get(P_NAME)}",
            projectId = projectId,
            directKey = null,
            isSaved = false,
            creatorId = principal.userId,
            participantIds = memberIds.toList()
        )
        if (existingId != null) {
            val ts = now()
            memberIds.forEach { uid ->
                dsl.insertInto(CONV_PARTICIPANTS)
                    .set(CP_CONV_ID, convId)
                    .set(CP_USER_ID, uid)
                    .set(CP_JOINED_AT, ts)
                    .set(CP_ROLE, if (uid == project.get(P_OWNER_ID)) ConversationParticipantRole.OWNER.name else ConversationParticipantRole.MEMBER.name)
                    .onConflict(CP_CONV_ID, CP_USER_ID)
                    .doNothing()
                    .execute()
            }
        }
        return loadConversation(convId, principal.userId)
    }

    // --- F103: GET /api/v1/conversations/{id} ---
    @Transactional(readOnly = true)
    fun get(conversationId: Long, principal: SubjectPrincipal): ConversationDto {
        ensureMember(conversationId, principal)
        return loadConversation(conversationId, principal.userId)
    }

    // --- F087: PATCH /api/v1/conversations/{id} ---
    @Transactional
    fun updateConversation(conversationId: Long, request: UpdateConversationRequest, principal: SubjectPrincipal): ConversationDto {
        val role = ensureMember(conversationId, principal)
        if (role == ConversationParticipantRole.MEMBER && !principal.hasPermission("chat", "admin")) {
            throw ForbiddenException("Только владелец или администратор может изменять настройки беседы")
        }
        val row = dsl.select(C_ID, C_TITLE, C_VERSION)
            .from(CONVERSATIONS)
            .where(C_ID.eq(conversationId))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Беседа не найдена")

        val currentVersion = row.get(C_VERSION)!!
        val expectedVersion = ChatParsing.parseOptionalVersion(request.version)
        if (expectedVersion != null && expectedVersion != currentVersion) {
            throw ConflictException("Беседа изменена другим пользователем", code = "VERSION_CONFLICT", details = mapOf("version" to currentVersion.toString()))
        }
        val nextTitle = request.title?.trim() ?: row.get(C_TITLE)
        dsl.update(CONVERSATIONS)
            .set(C_TITLE, nextTitle)
            .set(C_VERSION, currentVersion + 1)
            .where(C_ID.eq(conversationId))
            .execute()

        val dto = loadConversation(conversationId, principal.userId)
        appendAndPublishEvent(conversationId, "CONVERSATION_UPDATED", null, principal.userId, dto.version, mapOf("conversation" to dto))
        return dto
    }

    // --- F088: POST /api/v1/conversations/{id}/members ---
    @Transactional
    fun updateMembers(conversationId: Long, request: UpdateConversationMembersRequest, principal: SubjectPrincipal): ConversationDto {
        val role = ensureMember(conversationId, principal)
        if (role == ConversationParticipantRole.MEMBER && !principal.hasPermission("chat", "admin")) {
            throw ForbiddenException("Управлять участниками могут только владелец и администратор")
        }
        val ts = now()
        request.addUserIds.map { ChatParsing.parseId(it, "addUserIds") }.forEach { uid ->
            val exists = dsl.fetchExists(DSL.selectOne().from(USERS).where(U_ID.eq(uid).and(U_ACTIVE.isTrue)))
            if (!exists) throw ValidationException("Пользователь $uid не найден или неактивен")
            dsl.insertInto(CONV_PARTICIPANTS)
                .set(CP_CONV_ID, conversationId)
                .set(CP_USER_ID, uid)
                .set(CP_JOINED_AT, ts)
                .set(CP_ROLE, ConversationParticipantRole.MEMBER.name)
                .onConflict(CP_CONV_ID, CP_USER_ID)
                .doNothing()
                .execute()
        }
        request.removeUserIds.map { ChatParsing.parseId(it, "removeUserIds") }.forEach { uid ->
            dsl.deleteFrom(CONV_PARTICIPANTS)
                .where(CP_CONV_ID.eq(conversationId).and(CP_USER_ID.eq(uid)))
                .execute()
            realtimeEventHub.revokeConversationUser(conversationId, uid)
        }
        request.roleUpdates.forEach { (rawUid, newRole) ->
            val uid = ChatParsing.parseId(rawUid, "roleUpdates")
            dsl.update(CONV_PARTICIPANTS)
                .set(CP_ROLE, newRole.name)
                .where(CP_CONV_ID.eq(conversationId).and(CP_USER_ID.eq(uid)))
                .execute()
        }
        val dto = loadConversation(conversationId, principal.userId)
        appendAndPublishEvent(conversationId, "MEMBERS_UPDATED", null, principal.userId, dto.version, mapOf("conversation" to dto))
        return dto
    }

    // --- F089: POST /api/v1/conversations/{id}/leave ---
    @Transactional
    fun leaveConversation(conversationId: Long, principal: SubjectPrincipal) {
        ensureMember(conversationId, principal)
        dsl.deleteFrom(CONV_PARTICIPANTS)
            .where(CP_CONV_ID.eq(conversationId).and(CP_USER_ID.eq(principal.userId)))
            .execute()
        realtimeEventHub.revokeConversationUser(conversationId, principal.userId)
        appendAndPublishEvent(conversationId, "MEMBER_LEFT", null, principal.userId, null, mapOf("userId" to principal.userId.toString()))
    }

    // --- F104: GET /api/v1/conversations/{id}/messages ---
    @Transactional(readOnly = true)
    fun listMessages(
        conversationId: Long,
        after: Long?,
        before: Long?,
        limit: Int,
        principal: SubjectPrincipal
    ): ConversationMessagePageDto {
        ensureMember(conversationId, principal)
        val pageSize = ChatParsing.parseLimit(limit, defaultValue = 50, maxValue = 200)
        var condition = CM_CONV_ID.eq(conversationId)
            .and(CM_THREAD_ROOT_ID.isNull)
            .and(CM_SCHEDULED_FOR.isNull.or(CM_DELIVERED_AT.isNotNull))
        if (after != null) condition = condition.and(CM_ID.gt(after))
        if (before != null) condition = condition.and(CM_ID.lt(before))

        val rows = dsl.select(CM_ID)
            .from(CONV_MESSAGES)
            .where(condition)
            .orderBy(if (after != null && before == null) CM_ID.asc() else CM_ID.desc())
            .limit(pageSize + 1)
            .fetch(CM_ID)

        val hasMore = rows.size > pageSize
        val sliced = if (hasMore) rows.take(pageSize) else rows
        val ordered = if (after != null && before == null) sliced else sliced.reversed()
        val items = loadMessagesByIds(ordered, principal.userId)
        val nextCursor = if (hasMore) {
            if (after != null && before == null) items.lastOrNull()?.id else items.firstOrNull()?.id
        } else null
        return ConversationMessagePageDto(items = items, nextCursor = nextCursor, hasMore = hasMore)
    }

    // --- F105: POST /api/v1/conversations/{id}/messages ---
    @Transactional
    fun sendMessage(
        conversationId: Long,
        request: SendChatMessageRequest,
        principal: SubjectPrincipal,
        files: List<MultipartFile> = emptyList(),
        headerIdempotencyKey: String? = null,
        threadRootId: Long? = null,
        isSilent: Boolean = false,
        scheduledFor: OffsetDateTime? = null
    ): ConversationMessageDto {
        ensureMember(conversationId, principal)
        if (files.size > ChatBlobStorage.MAX_MESSAGE_FILES) {
            throw ValidationException("Слишком много файлов в сообщении (максимум ${ChatBlobStorage.MAX_MESSAGE_FILES})")
        }
        val trimmedContent = request.content.trim()
        if (trimmedContent.isBlank() && files.isEmpty()) {
            throw ValidationException("Введите текст сообщения или прикрепите файл")
        }
        val idemKey = request.idempotencyKey?.trim()?.takeIf { it.isNotBlank() }
            ?: headerIdempotencyKey?.trim()?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString()

        val existingId = dsl.select(CM_ID)
            .from(CONV_MESSAGES)
            .where(CM_CONV_ID.eq(conversationId).and(CM_AUTHOR_ID.eq(principal.userId)).and(CM_IDEMPOTENCY_KEY.eq(idemKey)))
            .fetchOne(CM_ID)
        if (existingId != null) {
            return loadMessagesByIds(listOf(existingId), principal.userId).first()
        }

        val replyToId = ChatParsing.parseOptionalId(request.replyToMessageId, "replyToMessageId")
        val ts = now()
        val msgId = dsl.insertInto(CONV_MESSAGES)
            .set(CM_CONV_ID, conversationId)
            .set(CM_AUTHOR_ID, principal.userId)
            .set(CM_CONTENT, trimmedContent)
            .set(CM_IDEMPOTENCY_KEY, idemKey)
            .set(CM_CREATED_AT, ts)
            .set(CM_REPLY_TO_ID, replyToId)
            .set(CM_THREAD_ROOT_ID, threadRootId)
            .set(CM_IS_SILENT, isSilent)
            .set(CM_SCHEDULED_FOR, scheduledFor)
            .set(CM_DELIVERED_AT, if (scheduledFor == null) ts else null)
            .set(CM_VERSION, 0L)
            .returningResult(CM_ID)
            .fetchOne()!!
            .value1()!!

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

        val mentionedIds = persistMentions(msgId, trimmedContent, ts)
        if (scheduledFor == null && !isSilent) {
            upsertReadState(conversationId, principal.userId, msgId, ts)
            notifyParticipants(conversationId, principal, mentionedIds, trimmedContent)
        }

        val dto = loadMessagesByIds(listOf(msgId), principal.userId).first()
        if (scheduledFor == null) {
            val eventType = if (threadRootId != null) "THREAD_REPLY_CREATED" else "MESSAGE_CREATED"
            appendAndPublishEvent(conversationId, eventType, msgId, principal.userId, dto.version, mapOf("message" to dto))
        }
        return dto
    }

    // --- F106: POST /api/v1/conversations/{id}/messages/{messageId}/reactions ---
    @Transactional
    fun toggleReaction(conversationId: Long, messageId: Long, emoji: String, principal: SubjectPrincipal): List<ReactionSummaryDto> {
        ensureMember(conversationId, principal)
        ensureMessageExists(conversationId, messageId)
        val cleanEmoji = emoji.trim().take(16)
        if (cleanEmoji.isBlank()) throw ValidationException("Эмодзи обязательно")

        val exists = dsl.fetchExists(
            DSL.selectOne().from(CONV_REACTIONS)
                .where(CRX_MSG_ID.eq(messageId).and(CRX_USER_ID.eq(principal.userId)).and(CRX_EMOJI.eq(cleanEmoji)))
        )
        if (exists) {
            dsl.deleteFrom(CONV_REACTIONS)
                .where(CRX_MSG_ID.eq(messageId).and(CRX_USER_ID.eq(principal.userId)).and(CRX_EMOJI.eq(cleanEmoji)))
                .execute()
        } else {
            dsl.insertInto(CONV_REACTIONS)
                .set(CRX_MSG_ID, messageId)
                .set(CRX_USER_ID, principal.userId)
                .set(CRX_EMOJI, cleanEmoji)
                .set(CRX_CREATED_AT, now())
                .execute()
        }
        val summary = loadReactions(listOf(messageId), principal.userId)[messageId].orEmpty()
        appendAndPublishEvent(conversationId, "REACTION_UPDATED", messageId, principal.userId, null, mapOf("reactions" to summary))
        return summary
    }

    // --- F107: POST /api/v1/conversations/{id}/messages/{messageId}/edit ---
    @Transactional
    fun editMessage(conversationId: Long, messageId: Long, request: EditMessageRequest, principal: SubjectPrincipal): ConversationMessageDto {
        ensureMember(conversationId, principal)
        val row = dsl.select(CM_ID, CM_AUTHOR_ID, CM_CONTENT, CM_REVOKED_AT, CM_VERSION)
            .from(CONV_MESSAGES)
            .where(CM_ID.eq(messageId).and(CM_CONV_ID.eq(conversationId)))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Сообщение не найдено")

        if (row.get(CM_AUTHOR_ID) != principal.userId && !principal.hasPermission("chat", "admin")) {
            throw ForbiddenException("Редактировать можно только собственные сообщения")
        }
        if (row.get(CM_REVOKED_AT) != null) {
            throw ConflictException("Нельзя редактировать удалённое сообщение", code = "MESSAGE_REVOKED")
        }
        val currentVersion = row.get(CM_VERSION)!!
        val expectedVersion = ChatParsing.parseOptionalVersion(request.version)
        if (expectedVersion != null && expectedVersion != currentVersion) {
            throw ConflictException("Сообщение изменено", code = "VERSION_CONFLICT", details = mapOf("version" to currentVersion.toString()))
        }

        val ts = now()
        val newContent = request.content.trim()
        dsl.insertInto(CONV_REVISIONS)
            .set(CREV_MSG_ID, messageId)
            .set(CREV_PREV_CONTENT, row.get(CM_CONTENT)!!)
            .set(CREV_EDITED_BY, principal.userId)
            .set(CREV_EDITED_AT, ts)
            .execute()

        dsl.update(CONV_MESSAGES)
            .set(CM_CONTENT, newContent)
            .set(CM_EDITED_AT, ts)
            .set(CM_VERSION, currentVersion + 1)
            .where(CM_ID.eq(messageId))
            .execute()

        dsl.deleteFrom(CONV_MENTIONS).where(CMEN_MSG_ID.eq(messageId)).execute()
        persistMentions(messageId, newContent, ts)

        val dto = loadMessagesByIds(listOf(messageId), principal.userId).first()
        appendAndPublishEvent(conversationId, "MESSAGE_EDITED", messageId, principal.userId, dto.version, mapOf("message" to dto))
        return dto
    }

    // --- F108: POST /api/v1/conversations/{id}/messages/{messageId}/revoke ---
    @Transactional
    fun revokeMessage(conversationId: Long, messageId: Long, principal: SubjectPrincipal): ConversationMessageDto {
        ensureMember(conversationId, principal)
        val row = dsl.select(CM_ID, CM_AUTHOR_ID, CM_REVOKED_AT, CM_VERSION)
            .from(CONV_MESSAGES)
            .where(CM_ID.eq(messageId).and(CM_CONV_ID.eq(conversationId)))
            .forUpdate()
            .fetchOne()
            ?: throw NotFoundException("Сообщение не найдено")

        if (row.get(CM_AUTHOR_ID) != principal.userId && !principal.hasPermission("chat", "admin")) {
            throw ForbiddenException("Удалять можно только собственные сообщения")
        }
        if (row.get(CM_REVOKED_AT) == null) {
            dsl.update(CONV_MESSAGES)
                .set(CM_REVOKED_AT, now())
                .set(CM_REVOKED_BY, principal.userId)
                .set(CM_VERSION, row.get(CM_VERSION)!! + 1)
                .where(CM_ID.eq(messageId))
                .execute()
        }
        val dto = loadMessagesByIds(listOf(messageId), principal.userId).first()
        appendAndPublishEvent(conversationId, "MESSAGE_REVOKED", messageId, principal.userId, dto.version, mapOf("messageId" to messageId.toString()))
        return dto
    }

    // --- F109: POST /api/v1/conversations/{id}/messages/{messageId}/forward ---
    @Transactional
    fun forwardMessage(conversationId: Long, messageId: Long, request: ForwardMessageRequest, principal: SubjectPrincipal): ConversationMessageDto {
        ensureMember(conversationId, principal)
        val targetConvId = ChatParsing.parseId(request.targetId, "targetId")
        ensureMember(targetConvId, principal)
        val src = dsl.select(CM_ID, CM_CONTENT, CM_REVOKED_AT)
            .from(CONV_MESSAGES)
            .where(CM_ID.eq(messageId).and(CM_CONV_ID.eq(conversationId)))
            .fetchOne()
            ?: throw NotFoundException("Исходное сообщение не найдено")
        if (src.get(CM_REVOKED_AT) != null) {
            throw ConflictException("Нельзя переслать удалённое сообщение", code = "MESSAGE_REVOKED")
        }

        val comment = request.comment?.trim().orEmpty()
        val combined = if (comment.isNotBlank()) "$comment\n${src.get(CM_CONTENT)!!}" else src.get(CM_CONTENT)!!
        val ts = now()
        val newId = dsl.insertInto(CONV_MESSAGES)
            .set(CM_CONV_ID, targetConvId)
            .set(CM_AUTHOR_ID, principal.userId)
            .set(CM_CONTENT, combined)
            .set(CM_IDEMPOTENCY_KEY, "fwd:${UUID.randomUUID()}")
            .set(CM_CREATED_AT, ts)
            .set(CM_FWD_CONV_ID, conversationId)
            .set(CM_FWD_MSG_ID, messageId)
            .set(CM_DELIVERED_AT, ts)
            .set(CM_VERSION, 0L)
            .returningResult(CM_ID)
            .fetchOne()!!
            .value1()!!

        val dto = loadMessagesByIds(listOf(newId), principal.userId).first()
        appendAndPublishEvent(targetConvId, "MESSAGE_CREATED", newId, principal.userId, dto.version, mapOf("message" to dto))
        return dto
    }

    // --- F110: POST /api/v1/conversations/{id}/read ---
    @Transactional
    fun markRead(conversationId: Long, request: MarkChatReadRequest, principal: SubjectPrincipal): Long {
        ensureMember(conversationId, principal)
        val requestedId = ChatParsing.parseOptionalId(request.lastReadMessageId, "lastReadMessageId") ?: 0L
        val maxMsgId = dsl.select(DSL.max(CM_ID))
            .from(CONV_MESSAGES)
            .where(CM_CONV_ID.eq(conversationId))
            .fetchOne(0, Long::class.javaObjectType) ?: 0L
        val target = requestedId.coerceAtMost(maxMsgId)
        upsertReadState(conversationId, principal.userId, target, now())
        return dsl.select(CRS_LAST_READ_MSG_ID)
            .from(CONV_READ_STATES)
            .where(CRS_CONV_ID.eq(conversationId).and(CRS_USER_ID.eq(principal.userId)))
            .fetchOne(CRS_LAST_READ_MSG_ID) ?: target
    }

    // --- F111: GET /api/v1/conversations/{id}/messages/search ---
    @Transactional(readOnly = true)
    fun searchMessages(conversationId: Long, query: String?, after: Long?, limit: Int, principal: SubjectPrincipal): ConversationMessagePageDto {
        ensureMember(conversationId, principal)
        val q = query?.trim().orEmpty()
        if (q.isBlank()) return ConversationMessagePageDto(emptyList(), null, false)
        val pageSize = ChatParsing.parseLimit(limit, defaultValue = 50, maxValue = 200)
        var condition = CM_CONV_ID.eq(conversationId)
            .and(CM_REVOKED_AT.isNull)
            .and(CM_CONTENT.containsIgnoreCase(q))
        if (after != null) condition = condition.and(CM_ID.gt(after))

        val ids = dsl.select(CM_ID)
            .from(CONV_MESSAGES)
            .where(condition)
            .orderBy(CM_ID.desc())
            .limit(pageSize + 1)
            .fetch(CM_ID)
        val hasMore = ids.size > pageSize
        val sliced = if (hasMore) ids.take(pageSize) else ids
        val items = loadMessagesByIds(sliced, principal.userId)
        return ConversationMessagePageDto(items, if (hasMore) items.lastOrNull()?.id else null, hasMore)
    }

    // --- F090 / F091: Pin / Unpin message ---
    @Transactional
    fun pinMessage(conversationId: Long, messageId: Long, principal: SubjectPrincipal): List<PinnedMessageDto> {
        ensureMember(conversationId, principal)
        ensureMessageExists(conversationId, messageId)
        dsl.insertInto(CONV_PINNED)
            .set(CPIN_CONV_ID, conversationId)
            .set(CPIN_MSG_ID, messageId)
            .set(CPIN_BY, principal.userId)
            .set(CPIN_AT, now())
            .onConflict(CPIN_CONV_ID, CPIN_MSG_ID)
            .doNothing()
            .execute()
        val list = listPinnedMessages(conversationId)
        appendAndPublishEvent(conversationId, "MESSAGE_PINNED", messageId, principal.userId, null, mapOf("pinned" to list))
        return list
    }

    @Transactional
    fun unpinMessage(conversationId: Long, messageId: Long, principal: SubjectPrincipal): List<PinnedMessageDto> {
        ensureMember(conversationId, principal)
        dsl.deleteFrom(CONV_PINNED)
            .where(CPIN_CONV_ID.eq(conversationId).and(CPIN_MSG_ID.eq(messageId)))
            .execute()
        val list = listPinnedMessages(conversationId)
        appendAndPublishEvent(conversationId, "MESSAGE_UNPINNED", messageId, principal.userId, null, mapOf("pinned" to list))
        return list
    }

    // --- F092: POST /api/v1/conversations/{id}/polls ---
    @Transactional
    fun createPoll(conversationId: Long, request: CreatePollRequest, principal: SubjectPrincipal): ConversationMessageDto {
        ensureMember(conversationId, principal)
        val options = request.options.map { it.trim() }.filter { it.isNotBlank() }
        if (options.size < 2) {
            throw ValidationException("Опрос должен содержать минимум 2 варианта ответа")
        }
        val ts = now()
        val msgId = dsl.insertInto(CONV_MESSAGES)
            .set(CM_CONV_ID, conversationId)
            .set(CM_AUTHOR_ID, principal.userId)
            .set(CM_CONTENT, request.question.trim())
            .set(CM_IDEMPOTENCY_KEY, request.idempotencyKey?.takeIf { it.isNotBlank() } ?: "poll:${UUID.randomUUID()}")
            .set(CM_CREATED_AT, ts)
            .set(CM_DELIVERED_AT, ts)
            .set(CM_VERSION, 0L)
            .returningResult(CM_ID)
            .fetchOne()!!
            .value1()!!

        val pollId = dsl.insertInto(CONV_POLLS)
            .set(PL_CONV_ID, conversationId)
            .set(PL_MSG_ID, msgId)
            .set(PL_QUESTION, request.question.trim())
            .set(PL_IS_ANON, request.isAnonymous)
            .set(PL_IS_MULTI, request.isMultiple)
            .set(PL_CREATED_BY, principal.userId)
            .set(PL_CREATED_AT, ts)
            .returningResult(PL_ID)
            .fetchOne()!!
            .value1()!!

        options.forEachIndexed { idx, label ->
            dsl.insertInto(CONV_POLL_OPTIONS)
                .set(PLO_POLL_ID, pollId)
                .set(PLO_LABEL, label.take(300))
                .set(PLO_SORT_ORDER, idx)
                .execute()
        }

        dsl.update(CONV_MESSAGES).set(CM_POLL_ID, pollId).where(CM_ID.eq(msgId)).execute()
        val dto = loadMessagesByIds(listOf(msgId), principal.userId).first()
        appendAndPublishEvent(conversationId, "POLL_CREATED", msgId, principal.userId, dto.version, mapOf("message" to dto))
        return dto
    }

    // --- F093: POST /api/v1/conversations/{id}/polls/{pollId}/vote ---
    @Transactional
    fun votePoll(conversationId: Long, pollId: Long, request: VotePollRequest, principal: SubjectPrincipal): ConversationMessageDto {
        ensureMember(conversationId, principal)
        val poll = dsl.select(PL_ID, PL_MSG_ID, PL_IS_MULTI)
            .from(CONV_POLLS)
            .where(PL_ID.eq(pollId).and(PL_CONV_ID.eq(conversationId)))
            .fetchOne()
            ?: throw NotFoundException("Опрос не найден")

        val optionIds = request.optionIds.map { ChatParsing.parseId(it, "optionIds") }.distinct()
        if (optionIds.isEmpty()) throw ValidationException("Выберите хотя бы один вариант ответа")
        if (!poll.get(PL_IS_MULTI)!! && optionIds.size > 1) {
            throw ValidationException("В этом опросе можно выбрать только один вариант")
        }

        val validOptions = dsl.select(PLO_ID).from(CONV_POLL_OPTIONS)
            .where(PLO_POLL_ID.eq(pollId).and(PLO_ID.`in`(optionIds)))
            .fetchSet(PLO_ID)
        if (validOptions.size != optionIds.size) {
            throw ValidationException("Один или несколько вариантов ответа не принадлежат опросу")
        }

        dsl.deleteFrom(CONV_POLL_VOTES)
            .where(PLV_POLL_ID.eq(pollId).and(PLV_USER_ID.eq(principal.userId)))
            .execute()

        val ts = now()
        optionIds.forEach { optId ->
            dsl.insertInto(CONV_POLL_VOTES)
                .set(PLV_POLL_ID, pollId)
                .set(PLV_OPTION_ID, optId)
                .set(PLV_USER_ID, principal.userId)
                .set(PLV_CREATED_AT, ts)
                .execute()
        }

        val msgId = poll.get(PL_MSG_ID)!!
        val dto = loadMessagesByIds(listOf(msgId), principal.userId).first()
        appendAndPublishEvent(conversationId, "POLL_VOTED", msgId, principal.userId, dto.version, mapOf("message" to dto))
        return dto
    }

    // --- F094 / F095: Thread replies ---
    @Transactional(readOnly = true)
    fun listThreadMessages(conversationId: Long, rootMessageId: Long, principal: SubjectPrincipal): List<ConversationMessageDto> {
        ensureMember(conversationId, principal)
        ensureMessageExists(conversationId, rootMessageId)
        val ids = dsl.select(CM_ID)
            .from(CONV_MESSAGES)
            .where(CM_CONV_ID.eq(conversationId).and(CM_THREAD_ROOT_ID.eq(rootMessageId)))
            .orderBy(CM_ID.asc())
            .fetch(CM_ID)
        return loadMessagesByIds(ids, principal.userId)
    }

    @Transactional
    fun sendThreadReply(
        conversationId: Long,
        rootMessageId: Long,
        request: SendChatMessageRequest,
        principal: SubjectPrincipal
    ): ConversationMessageDto {
        ensureMember(conversationId, principal)
        ensureMessageExists(conversationId, rootMessageId)
        return sendMessage(conversationId, request, principal, threadRootId = rootMessageId)
    }

    // --- F096 / F097: Scheduled & Silent Messages ---
    @Transactional
    fun scheduleOrSendSilent(conversationId: Long, request: ScheduledMessageRequest, principal: SubjectPrincipal): ConversationMessageDto {
        val scheduledFor = request.scheduledFor?.takeIf { it.isNotBlank() }?.let { ChatParsing.parseUtc(it, "scheduledFor") }
        return sendMessage(
            conversationId = conversationId,
            request = SendChatMessageRequest(content = request.content, idempotencyKey = request.idempotencyKey),
            principal = principal,
            isSilent = request.isSilent,
            scheduledFor = scheduledFor
        )
    }

    @Transactional(readOnly = true)
    fun listScheduledMessages(conversationId: Long, principal: SubjectPrincipal): List<ConversationMessageDto> {
        ensureMember(conversationId, principal)
        val ids = dsl.select(CM_ID)
            .from(CONV_MESSAGES)
            .where(
                CM_CONV_ID.eq(conversationId)
                    .and(CM_SCHEDULED_FOR.isNotNull)
                    .and(CM_DELIVERED_AT.isNull)
                    .and(CM_REVOKED_AT.isNull)
            )
            .orderBy(CM_SCHEDULED_FOR.asc(), CM_ID.asc())
            .fetch(CM_ID)
        return loadMessagesByIds(ids, principal.userId)
    }

    // --- B004: Доставка отложенных сообщений ---
    @Transactional
    fun dispatchDueScheduledMessages(batchSize: Int = 50): ScheduledDispatchReportDto {
        val ts = now()
        val dueRows = dsl.select(CM_ID, CM_CONV_ID, CM_AUTHOR_ID, CM_CONTENT, CM_IS_SILENT)
            .from(CONV_MESSAGES)
            .where(
                CM_SCHEDULED_FOR.isNotNull
                    .and(CM_SCHEDULED_FOR.le(ts))
                    .and(CM_DELIVERED_AT.isNull)
                    .and(CM_REVOKED_AT.isNull)
            )
            .orderBy(CM_SCHEDULED_FOR.asc(), CM_ID.asc())
            .limit(batchSize)
            .forUpdate()
            .skipLocked()
            .fetch()

        for (r in dueRows) {
            val msgId = r.get(CM_ID)!!
            val convId = r.get(CM_CONV_ID)!!
            val authorId = r.get(CM_AUTHOR_ID) ?: 0L
            dsl.update(CONV_MESSAGES)
                .set(CM_DELIVERED_AT, ts)
                .where(CM_ID.eq(msgId))
                .execute()
            appendAndPublishEvent(
                convId,
                "SCHEDULED_MESSAGE_DELIVERED",
                msgId,
                authorId,
                null,
                mapOf("messageId" to msgId.toString())
            )
        }
        return ScheduledDispatchReportDto(delivered = dueRows.size)
    }

    // --- F098: POST /api/v1/conversations/{id}/ai-summary ---
    @Transactional(readOnly = true)
    fun summarizeConversation(conversationId: Long, principal: SubjectPrincipal): ConversationAiSummaryDto {
        ensureMember(conversationId, principal)
        val rows = dsl.select(CM_CONTENT, U_FULL_NAME)
            .from(CONV_MESSAGES)
            .leftJoin(USERS).on(U_ID.eq(CM_AUTHOR_ID))
            .where(CM_CONV_ID.eq(conversationId).and(CM_REVOKED_AT.isNull))
            .orderBy(CM_ID.desc())
            .limit(50)
            .fetch()
            .reversed()

        val keyPoints = rows.takeLast(5).map { r ->
            val author = r.get(U_FULL_NAME) ?: "Система"
            "$author: ${r.get(CM_CONTENT)!!.replace('\n', ' ').take(140)}"
        }
        val summary = if (rows.isEmpty()) {
            "В беседе пока нет сообщений для сводки."
        } else {
            "Краткая локальная сводка по последним ${rows.size} сообщениям беседы."
        }
        return ConversationAiSummaryDto(
            conversationId = conversationId.toString(),
            messageCount = rows.size,
            summary = summary,
            keyPoints = keyPoints,
            generatedAt = ChatParsing.formatUtc(now())!!
        )
    }

    // --- F099 / F100: Presence ---
    @Transactional(readOnly = true)
    fun listPresence(): List<UserPresenceDto> =
        dsl.select(U_ID, U_FULL_NAME, U_LOGIN, U_PRESENCE_STATUS, U_LAST_SEEN_AT)
            .from(USERS)
            .where(U_ACTIVE.isTrue)
            .orderBy(U_FULL_NAME.asc())
            .fetch()
            .map { r ->
                val rawStatus = r.get(U_PRESENCE_STATUS)?.uppercase().orEmpty()
                val status = runCatching { PresenceStatus.valueOf(rawStatus) }.getOrDefault(PresenceStatus.OFFLINE)
                UserPresenceDto(
                    userId = r.get(U_ID)!!.toString(),
                    fullName = r.get(U_FULL_NAME)!!,
                    login = r.get(U_LOGIN)!!,
                    status = status,
                    lastSeenAt = ChatParsing.formatUtc(r.get(U_LAST_SEEN_AT))
                )
            }

    @Transactional
    fun updatePresence(status: PresenceStatus, principal: SubjectPrincipal): UserPresenceDto {
        val ts = now()
        dsl.update(USERS)
            .set(U_PRESENCE_STATUS, status.name)
            .set(U_LAST_SEEN_AT, ts)
            .where(U_ID.eq(principal.userId))
            .execute()
        return UserPresenceDto(
            userId = principal.userId.toString(),
            fullName = principal.fullName,
            login = principal.login,
            status = status,
            lastSeenAt = ChatParsing.formatUtc(ts)
        )
    }

    // --- F349 helper ---
    @Transactional
    fun setDialogState(conversationId: Long, pinned: Boolean?, muted: Boolean?, archived: Boolean?, principal: SubjectPrincipal) {
        ensureMember(conversationId, principal)
        val current = dsl.select(CDS_PINNED, CDS_MUTED, CDS_ARCHIVED)
            .from(CONV_DIALOG_STATES)
            .where(CDS_CONV_ID.eq(conversationId).and(CDS_USER_ID.eq(principal.userId)))
            .fetchOne()
        val nextPinned = pinned ?: (current?.get(CDS_PINNED) ?: false)
        val nextMuted = muted ?: (current?.get(CDS_MUTED) ?: false)
        val nextArchived = archived ?: (current?.get(CDS_ARCHIVED) ?: false)
        dsl.insertInto(CONV_DIALOG_STATES)
            .set(CDS_CONV_ID, conversationId)
            .set(CDS_USER_ID, principal.userId)
            .set(CDS_PINNED, nextPinned)
            .set(CDS_MUTED, nextMuted)
            .set(CDS_ARCHIVED, nextArchived)
            .set(CDS_UPDATED_AT, now())
            .onConflict(CDS_CONV_ID, CDS_USER_ID)
            .doUpdate()
            .set(CDS_PINNED, nextPinned)
            .set(CDS_MUTED, nextMuted)
            .set(CDS_ARCHIVED, nextArchived)
            .set(CDS_UPDATED_AT, now())
            .execute()
    }

    // --- F113: Event log replay ---
    @Transactional(readOnly = true)
    fun replayEvents(conversationId: Long, after: Long?, afterEvent: String?, principal: SubjectPrincipal): List<ChatWsEventDto> {
        ensureMember(conversationId, principal)
        val afterEventSeq = afterEvent?.let { evId ->
            dsl.select(CEV_ID).from(CONV_EVENTS)
                .where(CEV_CONV_ID.eq(conversationId).and(CEV_EVENT_ID.eq(runCatching { UUID.fromString(evId) }.getOrNull())))
                .fetchOne(CEV_ID)
        }
        val minId = maxOf(after ?: 0L, afterEventSeq ?: 0L)
        return dsl.select(CEV_ID, CEV_EVENT_ID, CEV_CONV_ID, CEV_CATEGORY, CEV_ACTOR_USER_ID, CEV_PAYLOAD, CEV_CREATED_AT)
            .from(CONV_EVENTS)
            .where(CEV_CONV_ID.eq(conversationId).and(CEV_ID.gt(minId)))
            .orderBy(CEV_ID.asc())
            .limit(200)
            .fetch()
            .map { r ->
                @Suppress("UNCHECKED_CAST")
                val dataMap = runCatching {
                    objectMapper.readValue(r.get(CEV_PAYLOAD)!!.data(), Map::class.java) as Map<String, Any?>
                }.getOrDefault(emptyMap())
                ChatWsEventDto(
                    seq = r.get(CEV_ID)!!.toString(),
                    eventId = r.get(CEV_EVENT_ID)!!.toString(),
                    type = r.get(CEV_CATEGORY)!!,
                    resourceId = r.get(CEV_CONV_ID)!!.toString(),
                    actorUserId = r.get(CEV_ACTOR_USER_ID)?.toString(),
                    occurredAt = ChatParsing.formatUtc(r.get(CEV_CREATED_AT))!!,
                    data = dataMap
                )
            }
    }

    private fun insertConversation(
        kind: ConversationKind,
        title: String?,
        projectId: Long?,
        directKey: String?,
        isSaved: Boolean,
        creatorId: Long,
        participantIds: List<Long>
    ): Long {
        val ts = now()
        val convId = dsl.insertInto(CONVERSATIONS)
            .set(C_KIND, kind.name)
            .set(C_TITLE, title)
            .set(C_PROJECT_ID, projectId)
            .set(C_DIRECT_KEY, directKey)
            .set(C_CREATED_BY, creatorId)
            .set(C_CREATED_AT, ts)
            .set(C_IS_SAVED, isSaved)
            .set(C_VERSION, 0L)
            .returningResult(C_ID)
            .fetchOne()!!
            .value1()!!

        participantIds.distinct().forEach { uid ->
            val role = if (uid == creatorId) ConversationParticipantRole.OWNER.name else ConversationParticipantRole.MEMBER.name
            dsl.insertInto(CONV_PARTICIPANTS)
                .set(CP_CONV_ID, convId)
                .set(CP_USER_ID, uid)
                .set(CP_JOINED_AT, ts)
                .set(CP_ROLE, role)
                .onConflict(CP_CONV_ID, CP_USER_ID)
                .doNothing()
                .execute()
        }
        return convId
    }

    private fun loadConversation(conversationId: Long, viewerId: Long): ConversationDto {
        val r = dsl.select(C_ID, C_KIND, C_TITLE, C_PROJECT_ID, C_IS_SAVED, C_CREATED_BY, C_CREATED_AT, C_VERSION)
            .from(CONVERSATIONS)
            .where(C_ID.eq(conversationId))
            .fetchOne()
            ?: throw NotFoundException("Беседа не найдена")

        val participants = dsl.select(CP_USER_ID, U_FULL_NAME, U_LOGIN, CP_ROLE, CP_JOINED_AT)
            .from(CONV_PARTICIPANTS)
            .join(USERS).on(U_ID.eq(CP_USER_ID))
            .where(CP_CONV_ID.eq(conversationId))
            .orderBy(U_FULL_NAME.asc())
            .fetch()
            .map { p ->
                ConversationParticipantDto(
                    userId = p.get(CP_USER_ID)!!.toString(),
                    fullName = p.get(U_FULL_NAME)!!,
                    login = p.get(U_LOGIN)!!,
                    role = ConversationParticipantRole.valueOf(p.get(CP_ROLE)!!),
                    joinedAt = ChatParsing.formatUtc(p.get(CP_JOINED_AT))!!
                )
            }

        val state = dsl.select(CDS_PINNED, CDS_MUTED, CDS_ARCHIVED)
            .from(CONV_DIALOG_STATES)
            .where(CDS_CONV_ID.eq(conversationId).and(CDS_USER_ID.eq(viewerId)))
            .fetchOne()

        val lastRead = dsl.select(CRS_LAST_READ_MSG_ID)
            .from(CONV_READ_STATES)
            .where(CRS_CONV_ID.eq(conversationId).and(CRS_USER_ID.eq(viewerId)))
            .fetchOne(CRS_LAST_READ_MSG_ID) ?: 0L

        val unreadCount = dsl.fetchCount(
            CONV_MESSAGES,
            CM_CONV_ID.eq(conversationId)
                .and(CM_ID.gt(lastRead))
                .and(CM_REVOKED_AT.isNull)
                .and(CM_AUTHOR_ID.ne(viewerId))
                .and(CM_THREAD_ROOT_ID.isNull)
                .and(CM_SCHEDULED_FOR.isNull.or(CM_DELIVERED_AT.isNotNull))
        )

        val lastMsg = dsl.select(CM_CONTENT, CM_CREATED_AT, CM_REVOKED_AT)
            .from(CONV_MESSAGES)
            .where(CM_CONV_ID.eq(conversationId).and(CM_THREAD_ROOT_ID.isNull).and(CM_SCHEDULED_FOR.isNull.or(CM_DELIVERED_AT.isNotNull)))
            .orderBy(CM_ID.desc())
            .limit(1)
            .fetchOne()

        return ConversationDto(
            id = r.get(C_ID)!!.toString(),
            kind = ConversationKind.valueOf(r.get(C_KIND)!!),
            title = r.get(C_TITLE),
            projectId = r.get(C_PROJECT_ID)?.toString(),
            isSavedMessages = r.get(C_IS_SAVED)!!,
            createdBy = r.get(C_CREATED_BY)!!.toString(),
            createdAt = ChatParsing.formatUtc(r.get(C_CREATED_AT))!!,
            participants = participants,
            unreadCount = unreadCount,
            pinned = state?.get(CDS_PINNED) ?: false,
            muted = state?.get(CDS_MUTED) ?: false,
            archived = state?.get(CDS_ARCHIVED) ?: false,
            lastMessagePreview = if (lastMsg?.get(CM_REVOKED_AT) != null) "Сообщение удалено" else lastMsg?.get(CM_CONTENT)?.take(120),
            lastMessageAt = ChatParsing.formatUtc(lastMsg?.get(CM_CREATED_AT)),
            version = r.get(C_VERSION)!!.toString()
        )
    }

    private fun loadMessagesByIds(ids: List<Long>, viewerId: Long): List<ConversationMessageDto> {
        if (ids.isEmpty()) return emptyList()
        val rows = dsl.select(
            CM_ID, CM_CONV_ID, CM_AUTHOR_ID, U_FULL_NAME, CM_CONTENT, CM_CREATED_AT,
            CM_EDITED_AT, CM_REVOKED_AT, CM_REVOKED_BY, CM_REPLY_TO_ID,
            CM_FWD_CONV_ID, CM_FWD_MSG_ID, CM_THREAD_ROOT_ID, CM_IS_SILENT,
            CM_SCHEDULED_FOR, CM_DELIVERED_AT, CM_POLL_ID, CM_VERSION
        )
            .from(CONV_MESSAGES)
            .leftJoin(USERS).on(U_ID.eq(CM_AUTHOR_ID))
            .where(CM_ID.`in`(ids))
            .fetch()
            .associateBy { it.get(CM_ID)!! }

        val mentions = dsl.select(CMEN_MSG_ID, CMEN_USER_ID).from(CONV_MENTIONS)
            .where(CMEN_MSG_ID.`in`(ids)).fetch()
            .groupBy({ it.get(CMEN_MSG_ID)!! }, { it.get(CMEN_USER_ID)!!.toString() })

        val reactions = loadReactions(ids, viewerId)
        val attachments = loadAttachments(ids)
        val threadCounts = dsl.select(CM_THREAD_ROOT_ID, DSL.count())
            .from(CONV_MESSAGES)
            .where(CM_THREAD_ROOT_ID.`in`(ids))
            .groupBy(CM_THREAD_ROOT_ID)
            .fetch()
            .associate { it.value1()!! to it.value2() }

        val pollIds = rows.values.mapNotNull { it.get(CM_POLL_ID) }
        val polls = loadPolls(pollIds, viewerId)

        return ids.mapNotNull { id ->
            val r = rows[id] ?: return@mapNotNull null
            val revokedAt = r.get(CM_REVOKED_AT)
            val pollId = r.get(CM_POLL_ID)
            ConversationMessageDto(
                id = id.toString(),
                conversationId = r.get(CM_CONV_ID)!!.toString(),
                authorId = r.get(CM_AUTHOR_ID)?.toString(),
                authorName = r.get(U_FULL_NAME),
                content = if (revokedAt != null) "Сообщение удалено" else r.get(CM_CONTENT)!!,
                createdAt = ChatParsing.formatUtc(r.get(CM_CREATED_AT))!!,
                editedAt = ChatParsing.formatUtc(r.get(CM_EDITED_AT)),
                revokedAt = ChatParsing.formatUtc(revokedAt),
                revokedBy = r.get(CM_REVOKED_BY)?.toString(),
                replyToMessageId = r.get(CM_REPLY_TO_ID)?.toString(),
                forwardedFromConversationId = r.get(CM_FWD_CONV_ID)?.toString(),
                forwardedFromMessageId = r.get(CM_FWD_MSG_ID)?.toString(),
                threadRootId = r.get(CM_THREAD_ROOT_ID)?.toString(),
                threadReplyCount = threadCounts[id] ?: 0,
                isSilent = r.get(CM_IS_SILENT) ?: false,
                scheduledFor = ChatParsing.formatUtc(r.get(CM_SCHEDULED_FOR)),
                deliveredAt = ChatParsing.formatUtc(r.get(CM_DELIVERED_AT)),
                mentionedUserIds = mentions[id].orEmpty(),
                reactions = reactions[id].orEmpty(),
                attachments = if (revokedAt != null) emptyList() else attachments[id].orEmpty(),
                poll = pollId?.let { polls[it] },
                version = r.get(CM_VERSION)!!.toString()
            )
        }
    }

    private fun loadPolls(pollIds: List<Long>, viewerId: Long): Map<Long, PollDto> {
        if (pollIds.isEmpty()) return emptyMap()
        val polls = dsl.select(PL_ID, PL_QUESTION, PL_IS_ANON, PL_IS_MULTI)
            .from(CONV_POLLS).where(PL_ID.`in`(pollIds)).fetch()
        val options = dsl.select(PLO_ID, PLO_POLL_ID, PLO_LABEL, PLO_SORT_ORDER)
            .from(CONV_POLL_OPTIONS).where(PLO_POLL_ID.`in`(pollIds))
            .orderBy(PLO_SORT_ORDER.asc(), PLO_ID.asc()).fetch()
            .groupBy { it.get(PLO_POLL_ID)!! }
        val votes = dsl.select(PLV_POLL_ID, PLV_OPTION_ID, PLV_USER_ID)
            .from(CONV_POLL_VOTES).where(PLV_POLL_ID.`in`(pollIds)).fetch()
            .groupBy { it.get(PLV_OPTION_ID)!! }

        return polls.associate { p ->
            val pid = p.get(PL_ID)!!
            val isAnon = p.get(PL_IS_ANON)!!
            val optDtos = options[pid].orEmpty().map { o ->
                val oid = o.get(PLO_ID)!!
                val ov = votes[oid].orEmpty()
                PollOptionDto(
                    id = oid.toString(),
                    label = o.get(PLO_LABEL)!!,
                    sortOrder = o.get(PLO_SORT_ORDER)!!,
                    voteCount = ov.size,
                    votedByMe = ov.any { it.get(PLV_USER_ID) == viewerId },
                    voterUserIds = if (isAnon) emptyList() else ov.map { it.get(PLV_USER_ID)!!.toString() }
                )
            }
            pid to PollDto(
                id = pid.toString(),
                question = p.get(PL_QUESTION)!!,
                isAnonymous = isAnon,
                isMultiple = p.get(PL_IS_MULTI)!!,
                totalVotes = optDtos.sumOf { it.voteCount },
                options = optDtos
            )
        }
    }

    private fun listPinnedMessages(conversationId: Long): List<PinnedMessageDto> =
        dsl.select(CPIN_ID, CPIN_CONV_ID, CPIN_MSG_ID, CPIN_BY, CPIN_AT, CM_CONTENT, U_FULL_NAME)
            .from(CONV_PINNED)
            .join(CONV_MESSAGES).on(CM_ID.eq(CPIN_MSG_ID))
            .leftJoin(USERS).on(U_ID.eq(CM_AUTHOR_ID))
            .where(CPIN_CONV_ID.eq(conversationId))
            .orderBy(CPIN_AT.desc())
            .fetch()
            .map { r ->
                PinnedMessageDto(
                    id = r.get(CPIN_ID)!!.toString(),
                    conversationId = r.get(CPIN_CONV_ID)!!.toString(),
                    messageId = r.get(CPIN_MSG_ID)!!.toString(),
                    pinnedBy = r.get(CPIN_BY)!!.toString(),
                    pinnedAt = ChatParsing.formatUtc(r.get(CPIN_AT))!!,
                    contentPreview = r.get(CM_CONTENT)!!.take(140),
                    authorName = r.get(U_FULL_NAME)
                )
            }

    private fun ensureMessageExists(conversationId: Long, messageId: Long) {
        val exists = dsl.fetchExists(
            DSL.selectOne().from(CONV_MESSAGES).where(CM_ID.eq(messageId).and(CM_CONV_ID.eq(conversationId)))
        )
        if (!exists) throw NotFoundException("Сообщение не найдено")
    }

    private fun persistMentions(messageId: Long, content: String, ts: OffsetDateTime): List<Long> {
        val logins = ChatParsing.extractMentionLogins(content)
        if (logins.isEmpty()) return emptyList()
        val userIds = dsl.select(U_ID).from(USERS)
            .where(DSL.lower(U_LOGIN).`in`(logins).and(U_ACTIVE.isTrue))
            .fetch(U_ID)
        userIds.forEach { uid ->
            dsl.insertInto(CONV_MENTIONS)
                .set(CMEN_MSG_ID, messageId)
                .set(CMEN_USER_ID, uid)
                .set(CMEN_CREATED_AT, ts)
                .onConflict(CMEN_MSG_ID, CMEN_USER_ID)
                .doNothing()
                .execute()
        }
        return userIds
    }

    private fun notifyParticipants(conversationId: Long, principal: SubjectPrincipal, mentionedIds: List<Long>, content: String) {
        val preview = content.take(120).ifBlank { "Вложение" }
        val participants = dsl.select(CP_USER_ID).from(CONV_PARTICIPANTS)
            .where(CP_CONV_ID.eq(conversationId).and(CP_USER_ID.ne(principal.userId)))
            .fetch(CP_USER_ID)
        val mutedUsers = dsl.select(CDS_USER_ID).from(CONV_DIALOG_STATES)
            .where(CDS_CONV_ID.eq(conversationId).and(CDS_MUTED.isTrue))
            .fetchSet(CDS_USER_ID)
        participants.filter { it !in mutedUsers || it in mentionedIds }.forEach { uid ->
            val type = if (uid in mentionedIds) "CONVERSATION_MENTION" else "CONVERSATION_MESSAGE"
            notificationService.createNotification(
                userId = uid,
                type = type,
                entityType = "CONVERSATION",
                entityId = conversationId,
                title = "${principal.fullName}: $preview"
            )
        }
    }

    private fun upsertReadState(conversationId: Long, userId: Long, messageId: Long, ts: OffsetDateTime) {
        dsl.insertInto(CONV_READ_STATES)
            .set(CRS_CONV_ID, conversationId)
            .set(CRS_USER_ID, userId)
            .set(CRS_LAST_READ_MSG_ID, messageId)
            .set(CRS_LAST_READ_AT, ts)
            .onConflict(CRS_CONV_ID, CRS_USER_ID)
            .doUpdate()
            .set(CRS_LAST_READ_MSG_ID, DSL.greatest(CRS_LAST_READ_MSG_ID, DSL.`val`(messageId)))
            .set(CRS_LAST_READ_AT, ts)
            .execute()
    }

    private fun loadReactions(messageIds: List<Long>, viewerId: Long): Map<Long, List<ReactionSummaryDto>> {
        if (messageIds.isEmpty()) return emptyMap()
        return dsl.select(CRX_MSG_ID, CRX_EMOJI, CRX_USER_ID)
            .from(CONV_REACTIONS)
            .where(CRX_MSG_ID.`in`(messageIds))
            .fetch()
            .groupBy { it.get(CRX_MSG_ID)!! }
            .mapValues { (_, list) ->
                list.groupBy { it.get(CRX_EMOJI)!! }
                    .map { (emoji, reactions) ->
                        val userIds = reactions.map { it.get(CRX_USER_ID)!!.toString() }
                        ReactionSummaryDto(
                            emoji = emoji,
                            count = userIds.size,
                            reactedByMe = reactions.any { it.get(CRX_USER_ID) == viewerId },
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
        conversationId: Long,
        category: String,
        messageId: Long?,
        actorUserId: Long,
        version: String?,
        data: Map<String, Any?>
    ) {
        val ts = now()
        val eventId = UUID.randomUUID()
        val payloadJson = JSONB.valueOf(objectMapper.writeValueAsString(data))
        val seqId = dsl.insertInto(CONV_EVENTS)
            .set(CEV_EVENT_ID, eventId)
            .set(CEV_CONV_ID, conversationId)
            .set(CEV_CATEGORY, category)
            .set(CEV_MSG_ID, messageId)
            .set(CEV_ACTOR_USER_ID, actorUserId)
            .set(CEV_PAYLOAD, payloadJson)
            .set(CEV_CREATED_AT, ts)
            .returningResult(CEV_ID)
            .fetchOne()!!
            .value1()!!

        realtimeEventHub.publishConversationEvent(
            conversationId,
            ChatWsEventDto(
                seq = seqId.toString(),
                eventId = eventId.toString(),
                type = category,
                resourceId = conversationId.toString(),
                actorUserId = actorUserId.toString(),
                version = version,
                occurredAt = ChatParsing.formatUtc(ts)!!,
                data = data
            )
        )
    }

    companion object {
        private const val ATTACHMENT_ENTITY_TYPE = "CONVERSATION_MESSAGE"

        private val USERS = DSL.table(DSL.name("iam", "users"))
        private val U_ID = DSL.field(DSL.name("iam", "users", "id"), Long::class.javaObjectType)
        private val U_LOGIN = DSL.field(DSL.name("iam", "users", "login"), String::class.java)
        private val U_FULL_NAME = DSL.field(DSL.name("iam", "users", "full_name"), String::class.java)
        private val U_ACTIVE = DSL.field(DSL.name("iam", "users", "active"), Boolean::class.javaObjectType)
        private val U_PRESENCE_STATUS = DSL.field(DSL.name("iam", "users", "presence_status"), String::class.java)
        private val U_LAST_SEEN_AT = DSL.field(DSL.name("iam", "users", "last_seen_at"), OffsetDateTime::class.java)

        private val PROJECTS = DSL.table(DSL.name("planning", "projects"))
        private val P_ID = DSL.field(DSL.name("planning", "projects", "id"), Long::class.javaObjectType)
        private val P_NAME = DSL.field(DSL.name("planning", "projects", "name"), String::class.java)
        private val P_OWNER_ID = DSL.field(DSL.name("planning", "projects", "owner_id"), Long::class.javaObjectType)

        private val PROJECT_MEMBERS = DSL.table(DSL.name("planning", "project_members"))
        private val PM_PROJECT_ID = DSL.field(DSL.name("planning", "project_members", "project_id"), Long::class.javaObjectType)
        private val PM_USER_ID = DSL.field(DSL.name("planning", "project_members", "user_id"), Long::class.javaObjectType)

        private val CONVERSATIONS = DSL.table(DSL.name("chat", "conversations"))
        private val C_ID = DSL.field(DSL.name("chat", "conversations", "id"), Long::class.javaObjectType)
        private val C_KIND = DSL.field(DSL.name("chat", "conversations", "kind"), String::class.java)
        private val C_TITLE = DSL.field(DSL.name("chat", "conversations", "title"), String::class.java)
        private val C_PROJECT_ID = DSL.field(DSL.name("chat", "conversations", "project_id"), Long::class.javaObjectType)
        private val C_DIRECT_KEY = DSL.field(DSL.name("chat", "conversations", "direct_key"), String::class.java)
        private val C_CREATED_BY = DSL.field(DSL.name("chat", "conversations", "created_by"), Long::class.javaObjectType)
        private val C_CREATED_AT = DSL.field(DSL.name("chat", "conversations", "created_at"), OffsetDateTime::class.java)
        private val C_IS_SAVED = DSL.field(DSL.name("chat", "conversations", "is_saved_messages"), Boolean::class.javaObjectType)
        private val C_VERSION = DSL.field(DSL.name("chat", "conversations", "version"), Long::class.javaObjectType)

        private val CONV_PARTICIPANTS = DSL.table(DSL.name("chat", "conversation_participants"))
        private val CP_CONV_ID = DSL.field(DSL.name("chat", "conversation_participants", "conversation_id"), Long::class.javaObjectType)
        private val CP_USER_ID = DSL.field(DSL.name("chat", "conversation_participants", "user_id"), Long::class.javaObjectType)
        private val CP_JOINED_AT = DSL.field(DSL.name("chat", "conversation_participants", "joined_at"), OffsetDateTime::class.java)
        private val CP_ROLE = DSL.field(DSL.name("chat", "conversation_participants", "role"), String::class.java)

        private val CONV_MESSAGES = DSL.table(DSL.name("chat", "conversation_messages"))
        private val CM_ID = DSL.field(DSL.name("chat", "conversation_messages", "id"), Long::class.javaObjectType)
        private val CM_CONV_ID = DSL.field(DSL.name("chat", "conversation_messages", "conversation_id"), Long::class.javaObjectType)
        private val CM_AUTHOR_ID = DSL.field(DSL.name("chat", "conversation_messages", "author_id"), Long::class.javaObjectType)
        private val CM_CONTENT = DSL.field(DSL.name("chat", "conversation_messages", "content"), String::class.java)
        private val CM_IDEMPOTENCY_KEY = DSL.field(DSL.name("chat", "conversation_messages", "idempotency_key"), String::class.java)
        private val CM_CREATED_AT = DSL.field(DSL.name("chat", "conversation_messages", "created_at"), OffsetDateTime::class.java)
        private val CM_REPLY_TO_ID = DSL.field(DSL.name("chat", "conversation_messages", "reply_to_id"), Long::class.javaObjectType)
        private val CM_FWD_CONV_ID = DSL.field(DSL.name("chat", "conversation_messages", "forwarded_from_conv_id"), Long::class.javaObjectType)
        private val CM_FWD_MSG_ID = DSL.field(DSL.name("chat", "conversation_messages", "forwarded_from_message_id"), Long::class.javaObjectType)
        private val CM_THREAD_ROOT_ID = DSL.field(DSL.name("chat", "conversation_messages", "thread_root_id"), Long::class.javaObjectType)
        private val CM_EDITED_AT = DSL.field(DSL.name("chat", "conversation_messages", "edited_at"), OffsetDateTime::class.java)
        private val CM_REVOKED_AT = DSL.field(DSL.name("chat", "conversation_messages", "revoked_at"), OffsetDateTime::class.java)
        private val CM_REVOKED_BY = DSL.field(DSL.name("chat", "conversation_messages", "revoked_by"), Long::class.javaObjectType)
        private val CM_IS_SILENT = DSL.field(DSL.name("chat", "conversation_messages", "is_silent"), Boolean::class.javaObjectType)
        private val CM_SCHEDULED_FOR = DSL.field(DSL.name("chat", "conversation_messages", "scheduled_for"), OffsetDateTime::class.java)
        private val CM_DELIVERED_AT = DSL.field(DSL.name("chat", "conversation_messages", "delivered_at"), OffsetDateTime::class.java)
        private val CM_POLL_ID = DSL.field(DSL.name("chat", "conversation_messages", "poll_id"), Long::class.javaObjectType)
        private val CM_VERSION = DSL.field(DSL.name("chat", "conversation_messages", "version"), Long::class.javaObjectType)

        private val CONV_REVISIONS = DSL.table(DSL.name("chat", "conversation_message_revisions"))
        private val CREV_MSG_ID = DSL.field(DSL.name("chat", "conversation_message_revisions", "message_id"), Long::class.javaObjectType)
        private val CREV_PREV_CONTENT = DSL.field(DSL.name("chat", "conversation_message_revisions", "previous_content"), String::class.java)
        private val CREV_EDITED_BY = DSL.field(DSL.name("chat", "conversation_message_revisions", "edited_by"), Long::class.javaObjectType)
        private val CREV_EDITED_AT = DSL.field(DSL.name("chat", "conversation_message_revisions", "edited_at"), OffsetDateTime::class.java)

        private val CONV_REACTIONS = DSL.table(DSL.name("chat", "conversation_reactions"))
        private val CRX_MSG_ID = DSL.field(DSL.name("chat", "conversation_reactions", "message_id"), Long::class.javaObjectType)
        private val CRX_USER_ID = DSL.field(DSL.name("chat", "conversation_reactions", "user_id"), Long::class.javaObjectType)
        private val CRX_EMOJI = DSL.field(DSL.name("chat", "conversation_reactions", "emoji"), String::class.java)
        private val CRX_CREATED_AT = DSL.field(DSL.name("chat", "conversation_reactions", "created_at"), OffsetDateTime::class.java)

        private val CONV_MENTIONS = DSL.table(DSL.name("chat", "conversation_mentions"))
        private val CMEN_MSG_ID = DSL.field(DSL.name("chat", "conversation_mentions", "message_id"), Long::class.javaObjectType)
        private val CMEN_USER_ID = DSL.field(DSL.name("chat", "conversation_mentions", "mentioned_user_id"), Long::class.javaObjectType)
        private val CMEN_CREATED_AT = DSL.field(DSL.name("chat", "conversation_mentions", "created_at"), OffsetDateTime::class.java)

        private val CONV_READ_STATES = DSL.table(DSL.name("chat", "conversation_read_states"))
        private val CRS_CONV_ID = DSL.field(DSL.name("chat", "conversation_read_states", "conversation_id"), Long::class.javaObjectType)
        private val CRS_USER_ID = DSL.field(DSL.name("chat", "conversation_read_states", "user_id"), Long::class.javaObjectType)
        private val CRS_LAST_READ_MSG_ID = DSL.field(DSL.name("chat", "conversation_read_states", "last_read_message_id"), Long::class.javaObjectType)
        private val CRS_LAST_READ_AT = DSL.field(DSL.name("chat", "conversation_read_states", "last_read_at"), OffsetDateTime::class.java)

        private val CONV_DIALOG_STATES = DSL.table(DSL.name("chat", "conversation_dialog_states"))
        private val CDS_CONV_ID = DSL.field(DSL.name("chat", "conversation_dialog_states", "conversation_id"), Long::class.javaObjectType)
        private val CDS_USER_ID = DSL.field(DSL.name("chat", "conversation_dialog_states", "user_id"), Long::class.javaObjectType)
        private val CDS_PINNED = DSL.field(DSL.name("chat", "conversation_dialog_states", "pinned"), Boolean::class.javaObjectType)
        private val CDS_MUTED = DSL.field(DSL.name("chat", "conversation_dialog_states", "muted"), Boolean::class.javaObjectType)
        private val CDS_ARCHIVED = DSL.field(DSL.name("chat", "conversation_dialog_states", "archived"), Boolean::class.javaObjectType)
        private val CDS_UPDATED_AT = DSL.field(DSL.name("chat", "conversation_dialog_states", "updated_at"), OffsetDateTime::class.java)

        private val CONV_EVENTS = DSL.table(DSL.name("chat", "conversation_event_log"))
        private val CEV_ID = DSL.field(DSL.name("chat", "conversation_event_log", "id"), Long::class.javaObjectType)
        private val CEV_EVENT_ID = DSL.field(DSL.name("chat", "conversation_event_log", "event_id"), UUID::class.java)
        private val CEV_CONV_ID = DSL.field(DSL.name("chat", "conversation_event_log", "conversation_id"), Long::class.javaObjectType)
        private val CEV_CATEGORY = DSL.field(DSL.name("chat", "conversation_event_log", "category"), String::class.java)
        private val CEV_MSG_ID = DSL.field(DSL.name("chat", "conversation_event_log", "message_id"), Long::class.javaObjectType)
        private val CEV_ACTOR_USER_ID = DSL.field(DSL.name("chat", "conversation_event_log", "actor_user_id"), Long::class.javaObjectType)
        private val CEV_PAYLOAD = DSL.field(DSL.name("chat", "conversation_event_log", "payload"), JSONB::class.java)
        private val CEV_CREATED_AT = DSL.field(DSL.name("chat", "conversation_event_log", "created_at"), OffsetDateTime::class.java)

        private val CONV_PINNED = DSL.table(DSL.name("chat", "conversation_pinned_messages"))
        private val CPIN_ID = DSL.field(DSL.name("chat", "conversation_pinned_messages", "id"), Long::class.javaObjectType)
        private val CPIN_CONV_ID = DSL.field(DSL.name("chat", "conversation_pinned_messages", "conversation_id"), Long::class.javaObjectType)
        private val CPIN_MSG_ID = DSL.field(DSL.name("chat", "conversation_pinned_messages", "message_id"), Long::class.javaObjectType)
        private val CPIN_BY = DSL.field(DSL.name("chat", "conversation_pinned_messages", "pinned_by"), Long::class.javaObjectType)
        private val CPIN_AT = DSL.field(DSL.name("chat", "conversation_pinned_messages", "pinned_at"), OffsetDateTime::class.java)

        private val CONV_POLLS = DSL.table(DSL.name("chat", "conversation_polls"))
        private val PL_ID = DSL.field(DSL.name("chat", "conversation_polls", "id"), Long::class.javaObjectType)
        private val PL_CONV_ID = DSL.field(DSL.name("chat", "conversation_polls", "conversation_id"), Long::class.javaObjectType)
        private val PL_MSG_ID = DSL.field(DSL.name("chat", "conversation_polls", "message_id"), Long::class.javaObjectType)
        private val PL_QUESTION = DSL.field(DSL.name("chat", "conversation_polls", "question"), String::class.java)
        private val PL_IS_ANON = DSL.field(DSL.name("chat", "conversation_polls", "is_anonymous"), Boolean::class.javaObjectType)
        private val PL_IS_MULTI = DSL.field(DSL.name("chat", "conversation_polls", "is_multiple"), Boolean::class.javaObjectType)
        private val PL_CREATED_BY = DSL.field(DSL.name("chat", "conversation_polls", "created_by"), Long::class.javaObjectType)
        private val PL_CREATED_AT = DSL.field(DSL.name("chat", "conversation_polls", "created_at"), OffsetDateTime::class.java)

        private val CONV_POLL_OPTIONS = DSL.table(DSL.name("chat", "conversation_poll_options"))
        private val PLO_ID = DSL.field(DSL.name("chat", "conversation_poll_options", "id"), Long::class.javaObjectType)
        private val PLO_POLL_ID = DSL.field(DSL.name("chat", "conversation_poll_options", "poll_id"), Long::class.javaObjectType)
        private val PLO_LABEL = DSL.field(DSL.name("chat", "conversation_poll_options", "label"), String::class.java)
        private val PLO_SORT_ORDER = DSL.field(DSL.name("chat", "conversation_poll_options", "sort_order"), Int::class.javaObjectType)

        private val CONV_POLL_VOTES = DSL.table(DSL.name("chat", "conversation_poll_votes"))
        private val PLV_POLL_ID = DSL.field(DSL.name("chat", "conversation_poll_votes", "poll_id"), Long::class.javaObjectType)
        private val PLV_OPTION_ID = DSL.field(DSL.name("chat", "conversation_poll_votes", "option_id"), Long::class.javaObjectType)
        private val PLV_USER_ID = DSL.field(DSL.name("chat", "conversation_poll_votes", "user_id"), Long::class.javaObjectType)
        private val PLV_CREATED_AT = DSL.field(DSL.name("chat", "conversation_poll_votes", "created_at"), OffsetDateTime::class.java)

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
