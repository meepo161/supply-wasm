package org.supply.assistant.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.assistant.api.AssistantActionDto
import org.supply.assistant.api.AssistantActionKind
import org.supply.assistant.api.AssistantAttachmentDto
import org.supply.assistant.api.AssistantChatRequestDto
import org.supply.assistant.api.AssistantChatResponseDto
import org.supply.assistant.api.AssistantConfirmDraftRequestDto
import org.supply.assistant.api.AssistantConfirmDraftResponseDto
import org.supply.assistant.api.AssistantConversationDetailDto
import org.supply.assistant.api.AssistantConversationSummaryDto
import org.supply.assistant.api.AssistantDeviceCodePollRequestDto
import org.supply.assistant.api.AssistantDeviceCodePollResponseDto
import org.supply.assistant.api.AssistantDeviceCodeStartResponseDto
import org.supply.assistant.api.AssistantDomainPort
import org.supply.assistant.api.AssistantDraftDto
import org.supply.assistant.api.AssistantExecutionStepDto
import org.supply.assistant.api.AssistantModelsResponseDto
import org.supply.assistant.api.AssistantOAuthExchangeRequestDto
import org.supply.assistant.api.AssistantOAuthStartResponseDto
import org.supply.assistant.api.AssistantProviderType
import org.supply.assistant.api.AssistantRole
import org.supply.assistant.api.AssistantSettingsDto
import org.supply.assistant.api.AssistantStatusDto
import org.supply.assistant.api.UpdateAssistantSettingsRequest
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.ForbiddenException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.idempotency.IdempotencyPort
import org.supply.platform.security.SubjectPrincipal
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.SecureRandom
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.Base64
import java.util.UUID

/**
 * Assistant vertical slice service (F017-F031).
 * Operates in strictly offline/local mode: NO real external HTTP/LLM/OAuth requests are performed.
 */
@Service
class AssistantService(
    private val repository: AssistantRepository,
    private val domainPort: AssistantDomainPort,
    private val auditPort: AuditPort,
    private val objectMapper: ObjectMapper,
    private val clock: Clock
) {
    private val random = SecureRandom()

    // --- F018: GET /api/v1/assistant/status ---

    @Transactional(readOnly = true)
    fun status(): AssistantStatusDto {
        val settings = repository.getSettings()
        if (!settings.enabled) {
            return AssistantStatusDto(
                available = false,
                model = settings.activeModel(),
                reason = "Помощник отключён администратором",
                provider = settings.provider
            )
        }
        return AssistantStatusDto(
            available = true,
            model = "${settings.activeModel()} (локальный режим)",
            reason = "Внешние вызовы отключены; используется детерминированный локальный обработчик",
            provider = settings.provider
        )
    }

    // --- F019: GET /api/v1/assistant/models ---

    @Transactional(readOnly = true)
    fun listModels(actor: SubjectPrincipal): AssistantModelsResponseDto {
        requireAdmin(actor)
        val settings = repository.getSettings()
        val models = when (settings.provider) {
            AssistantProviderType.LOCAL_OLLAMA -> listOf(
                settings.model,
                "qwen4-35b-a3b-ud-iq4_xs",
                "llama3.1:8b-instruct"
            ).distinct()
            AssistantProviderType.CHATGPT_OAUTH -> listOf(
                settings.oauthModel,
                "gpt-5.1-codex-mini",
                "gpt-5-mini"
            ).distinct()
        }
        return AssistantModelsResponseDto(models = models, provider = settings.provider)
    }

    // --- F020: GET /api/v1/assistant/settings ---

    @Transactional(readOnly = true)
    fun getSettings(actor: SubjectPrincipal): AssistantSettingsDto {
        requireAdmin(actor)
        return repository.getSettings()
    }

    // --- F021: PUT /api/v1/assistant/settings ---

    @Transactional
    fun updateSettings(
        actor: SubjectPrincipal,
        request: UpdateAssistantSettingsRequest,
        traceId: String
    ): AssistantSettingsDto {
        requireAdmin(actor)
        val current = repository.getSettings()
        val timeout = request.timeoutSeconds ?: current.timeoutSeconds
        if (timeout !in 1L..600L) {
            throw ValidationException("timeoutSeconds должен быть в диапазоне от 1 до 600")
        }
        val baseUrl = (request.baseUrl ?: current.baseUrl).trim()
        val model = (request.model ?: current.model).trim()
        val oauthBaseUrl = (request.oauthBaseUrl ?: current.oauthBaseUrl).trim()
        val oauthAuthUrl = (request.oauthAuthUrl ?: current.oauthAuthUrl).trim()
        val oauthTokenUrl = (request.oauthTokenUrl ?: current.oauthTokenUrl).trim()
        val oauthRedirectUri = (request.oauthRedirectUri ?: current.oauthRedirectUri).trim()
        val oauthModel = (request.oauthModel ?: current.oauthModel).trim()

        if (baseUrl.isEmpty() || model.isEmpty()) {
            throw ValidationException("baseUrl и model не могут быть пустыми")
        }
        if (oauthBaseUrl.isEmpty() || oauthAuthUrl.isEmpty() || oauthTokenUrl.isEmpty() ||
            oauthRedirectUri.isEmpty() || oauthModel.isEmpty()
        ) {
            throw ValidationException("Параметры OAuth не могут быть пустыми")
        }

        val updated = current.copy(
            enabled = request.enabled ?: current.enabled,
            provider = request.provider ?: current.provider,
            baseUrl = baseUrl,
            model = model,
            timeoutSeconds = timeout,
            oauthBaseUrl = oauthBaseUrl,
            oauthAuthUrl = oauthAuthUrl,
            oauthTokenUrl = oauthTokenUrl,
            oauthClientId = request.oauthClientId ?: current.oauthClientId,
            oauthRedirectUri = oauthRedirectUri,
            oauthModel = oauthModel
        )

        val affected = repository.updateSettings(updated, request.version, actor.userId, nowUtc())
        if (affected == 0) {
            throw ConflictException(
                message = "Настройки помощника были изменены другим пользователем",
                code = "VERSION_CONFLICT"
            )
        }

        val saved = repository.getSettings()
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "ASSISTANT_SETTINGS_UPDATED",
                entityType = "ASSISTANT_SETTINGS",
                entityId = 1L,
                traceId = traceId,
                details = mapOf(
                    "enabled" to saved.enabled,
                    "provider" to saved.provider.name,
                    "model" to saved.model,
                    "timeoutSeconds" to saved.timeoutSeconds,
                    "version" to saved.version
                )
            )
        )
        return saved
    }

    // --- F022: POST /api/v1/assistant/oauth/device/start ---

    @Transactional
    fun startDeviceCodeOAuth(actor: SubjectPrincipal, traceId: String): AssistantDeviceCodeStartResponseDto {
        requireAdmin(actor)
        val deviceAuthId = "dev_${randomHex(12)}"
        val userCode = "${randomAlphaNum(4)}-${randomAlphaNum(4)}"
        val verificationUrl = "offline://assistant/device?code=$userCode"
        val now = nowUtc()
        repository.createDeviceSession(
            deviceAuthId = deviceAuthId,
            userCode = userCode,
            verificationUrl = verificationUrl,
            intervalSeconds = 5,
            userId = actor.userId,
            expiresAt = now.plusMinutes(15)
        )
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "ASSISTANT_DEVICE_OAUTH_STARTED",
                entityType = "ASSISTANT_SETTINGS",
                entityId = 1L,
                traceId = traceId,
                details = mapOf("mode" to "offline_stub")
            )
        )
        return AssistantDeviceCodeStartResponseDto(
            userCode = userCode,
            verificationUrl = verificationUrl,
            deviceAuthId = deviceAuthId,
            intervalSeconds = 5
        )
    }

    // --- F023: POST /api/v1/assistant/oauth/device/poll ---

    @Transactional
    fun pollDeviceCodeOAuth(
        actor: SubjectPrincipal,
        request: AssistantDeviceCodePollRequestDto,
        traceId: String
    ): AssistantDeviceCodePollResponseDto {
        requireAdmin(actor)
        if (request.deviceAuthId.isBlank() || request.userCode.isBlank()) {
            throw ValidationException("deviceAuthId и userCode обязательны")
        }
        val session = repository.findDeviceSession(request.deviceAuthId.trim(), request.userCode.trim())
            ?: throw ValidationException("Сессия device-code не найдена", code = "OAUTH_DEVICE_NOT_FOUND")

        if (session.userId != actor.userId) {
            throw ForbiddenException("Сессия device-code принадлежит другому пользователю")
        }
        val now = nowUtc()
        if (session.expiresAt.isBefore(now)) {
            if (session.status == "PENDING") {
                repository.updateDeviceSessionStatus(session.id, "EXPIRED", now)
            }
            return AssistantDeviceCodePollResponseDto(
                status = "EXPIRED",
                message = "Срок действия кода устройства истёк"
            )
        }
        if (session.status == "REVOKED") {
            return AssistantDeviceCodePollResponseDto(
                status = "REVOKED",
                message = "Сессия device-code отозвана"
            )
        }
        if (session.status == "PENDING") {
            // Offline deterministic approval on poll (no external network call).
            repository.updateDeviceSessionStatus(session.id, "APPROVED", now)
            repository.setOAuthConnected(true, actor.userId, now)
            auditPort.record(
                AuditEvent(
                    userId = actor.userId,
                    action = "ASSISTANT_DEVICE_OAUTH_APPROVED",
                    entityType = "ASSISTANT_SETTINGS",
                    entityId = 1L,
                    traceId = traceId,
                    details = mapOf("mode" to "offline_stub")
                )
            )
        }
        return AssistantDeviceCodePollResponseDto(
            status = "APPROVED",
            message = "Локальное подключение подтверждено (без внешних запросов)",
            settings = repository.getSettings()
        )
    }

    // --- F024: POST /api/v1/assistant/oauth/start ---

    @Transactional
    fun startOAuth(actor: SubjectPrincipal, traceId: String): AssistantOAuthStartResponseDto {
        requireAdmin(actor)
        val settings = repository.getSettings()
        val state = "st_${randomHex(16)}"
        val now = nowUtc()
        repository.createOAuthSession(state = state, userId = actor.userId, expiresAt = now.plusMinutes(10))

        val encodedRedirect = URLEncoder.encode(settings.oauthRedirectUri, StandardCharsets.UTF_8)
        val authorizeUrl = "${settings.oauthAuthUrl}?response_type=code&state=$state&redirect_uri=$encodedRedirect&mode=offline"

        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "ASSISTANT_OAUTH_STARTED",
                entityType = "ASSISTANT_SETTINGS",
                entityId = 1L,
                traceId = traceId,
                details = mapOf("mode" to "offline_stub")
            )
        )
        return AssistantOAuthStartResponseDto(authorizeUrl = authorizeUrl, state = state)
    }

    // --- F017 & F025: GET /oauth/callback & POST /oauth/exchange ---

    @Transactional
    fun exchangeOAuthCode(
        actor: SubjectPrincipal,
        request: AssistantOAuthExchangeRequestDto,
        traceId: String,
        errorParam: String? = null
    ): AssistantSettingsDto {
        requireAdmin(actor)
        if (!errorParam.isNullOrBlank()) {
            throw ValidationException("Ошибка OAuth: $errorParam", code = "OAUTH_CALLBACK_ERROR")
        }
        val code = request.code.trim()
        if (code.isEmpty()) {
            throw ValidationException("Код авторизации code обязателен")
        }
        val state = request.state?.trim().orEmpty()
        if (state.isEmpty()) {
            throw ValidationException("Параметр state обязателен")
        }

        val session = repository.findOAuthSession(state)
            ?: throw ValidationException("Недействительный state OAuth", code = "INVALID_OAUTH_STATE")
        if (session.userId != actor.userId) {
            throw ForbiddenException("Сессия OAuth принадлежит другому пользователю")
        }
        val now = nowUtc()
        if (session.status != "PENDING") {
            throw ValidationException("Сессия OAuth уже использована или отозвана", code = "OAUTH_STATE_USED")
        }
        if (session.expiresAt.isBefore(now)) {
            repository.completeOAuthSession(session.id, "EXPIRED", now)
            throw ValidationException("Срок действия сессии OAuth истёк", code = "OAUTH_STATE_EXPIRED")
        }

        repository.completeOAuthSession(session.id, "COMPLETED", now)
        repository.setOAuthConnected(true, actor.userId, now)

        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "ASSISTANT_OAUTH_CONNECTED",
                entityType = "ASSISTANT_SETTINGS",
                entityId = 1L,
                traceId = traceId,
                details = mapOf("mode" to "offline_stub")
            )
        )
        return repository.getSettings()
    }

    // --- F026: POST /api/v1/assistant/oauth/disconnect ---

    @Transactional
    fun disconnectOAuth(actor: SubjectPrincipal, traceId: String): AssistantSettingsDto {
        requireAdmin(actor)
        val now = nowUtc()
        repository.revokePendingOAuthSessions(now)
        repository.setOAuthConnected(false, actor.userId, now)
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "ASSISTANT_OAUTH_DISCONNECTED",
                entityType = "ASSISTANT_SETTINGS",
                entityId = 1L,
                traceId = traceId
            )
        )
        return repository.getSettings()
    }

    // --- F027: GET /api/v1/assistant/conversations ---

    @Transactional(readOnly = true)
    fun listConversations(actor: SubjectPrincipal): List<AssistantConversationSummaryDto> =
        repository.listConversations(actor.userId)

    // --- F028: GET /api/v1/assistant/conversations/{id} ---

    @Transactional(readOnly = true)
    fun getConversation(actor: SubjectPrincipal, conversationId: Long): AssistantConversationDetailDto =
        repository.getConversationDetail(conversationId, actor.userId)
            ?: throw NotFoundException("Беседа #$conversationId не найдена")

    // --- F029: DELETE /api/v1/assistant/conversations/{id} ---

    @Transactional
    fun deleteConversation(actor: SubjectPrincipal, conversationId: Long, traceId: String) {
        val deleted = repository.deleteConversation(conversationId, actor.userId)
        if (!deleted) {
            throw NotFoundException("Беседа #$conversationId не найдена")
        }
        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "ASSISTANT_CONVERSATION_DELETED",
                entityType = "ASSISTANT_CONVERSATION",
                entityId = conversationId,
                traceId = traceId
            )
        )
    }

    // --- F030: POST /api/v1/assistant/chat (offline deterministic stub, NEVER executes state changes) ---

    @Transactional
    fun chat(actor: SubjectPrincipal, request: AssistantChatRequestDto): AssistantChatResponseDto {
        val settings = repository.getSettings()
        if (!settings.enabled) {
            throw ValidationException("Помощник отключён администратором", code = "ASSISTANT_DISABLED")
        }
        if (request.messages.isEmpty()) {
            throw ValidationException("Список сообщений не может быть пустым")
        }
        val lastUserMsg = request.messages.lastOrNull { it.role == AssistantRole.USER }
            ?: throw ValidationException("Требуется хотя бы одно сообщение пользователя")
        val prompt = lastUserMsg.content.trim()
        if (prompt.isEmpty() && request.attachments.isEmpty()) {
            throw ValidationException("Текст сообщения или вложение обязательны")
        }
        if (request.attachments.size > 5) {
            throw ValidationException("Допускается не более 5 вложений за один запрос")
        }

        val attachmentMeta = request.attachments.map { upload ->
            val size = runCatching {
                Base64.getDecoder().decode(upload.base64Data.trim()).size.toLong()
            }.getOrDefault(0L)
            if (size > MAX_ATTACHMENT_BYTES) {
                throw ValidationException("Вложение '${upload.fileName}' превышает лимит 5 МБ")
            }
            AssistantAttachmentDto(
                fileName = upload.fileName.trim().ifEmpty { "file" },
                mimeType = upload.mimeType,
                sizeBytes = size
            )
        }

        val now = nowUtc()
        val conversationId = if (request.conversationId != null) {
            val owner = repository.findConversationOwner(request.conversationId)
                ?: throw NotFoundException("Беседа #${request.conversationId} не найдена")
            if (owner.first != actor.userId) {
                throw NotFoundException("Беседа #${request.conversationId} не найдена")
            }
            request.conversationId
        } else {
            val title = buildConversationTitle(prompt.ifEmpty { attachmentMeta.firstOrNull()?.fileName ?: "Новый диалог" })
            repository.createConversation(actor.userId, title, now)
        }

        repository.appendMessage(
            conversationId = conversationId,
            role = AssistantRole.USER,
            content = prompt.ifEmpty { "Вложение: ${attachmentMeta.joinToString { it.fileName }}" },
            attachments = attachmentMeta,
            now = now
        )

        val (reply, toolUsed, draft) = buildLocalStubResponse(actor, prompt, attachmentMeta)

        repository.appendMessage(
            conversationId = conversationId,
            role = AssistantRole.ASSISTANT,
            content = reply,
            toolUsed = toolUsed,
            draft = draft,
            now = now
        )

        return AssistantChatResponseDto(
            reply = reply,
            model = "${settings.activeModel()} (локальный режим)",
            toolUsed = toolUsed,
            draft = draft,
            conversationId = conversationId
        )
    }

    // --- F031: POST /api/v1/assistant/confirm-draft (server-side idempotency & step ledger) ---

    @Transactional
    fun confirmDraft(
        actor: SubjectPrincipal,
        request: AssistantConfirmDraftRequestDto,
        headerIdempotencyKey: String?,
        traceId: String
    ): AssistantConfirmDraftResponseDto {
        val draft = request.draft
        val draftId = draft.draftId.trim()
        if (draftId.isEmpty()) {
            throw ValidationException("draft.draftId обязателен")
        }

        val cleanHeaderKey = headerIdempotencyKey?.trim()?.takeIf { it.isNotEmpty() }
        val cleanBodyKey = request.idempotencyKey?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanHeaderKey != null && cleanBodyKey != null && cleanHeaderKey != cleanBodyKey) {
            throw ValidationException(
                "Заголовок Idempotency-Key и поле idempotencyKey не совпадают",
                code = "IDEMPOTENCY_KEY_MISMATCH"
            )
        }
        val effectiveIdempotencyKey = cleanHeaderKey ?: cleanBodyKey

        val normalizedPayload = objectMapper.writeValueAsString(draft.copy(executed = false, executionSummary = null))
        val digest = IdempotencyPort.computeDigest("POST", "/api/v1/assistant/confirm-draft", normalizedPayload)

        // 1. Check server-side idempotency key first (not trusting client draft.executed!).
        if (effectiveIdempotencyKey != null) {
            val byKey = repository.findDraftExecutionByIdempotencyKey(actor.userId, effectiveIdempotencyKey)
            if (byKey != null) {
                if (byKey.requestDigest != digest) {
                    throw ConflictException(
                        message = "Ключ идемпотентности уже использован с другим содержимым черновика",
                        code = "IDEMPOTENCY_CONFLICT"
                    )
                }
                return replayExecution(byKey)
            }
        }

        // 2. Check server-side draftId execution registry (guarantees once-only even without header key).
        val byDraftId = repository.findDraftExecutionByDraftId(draftId)
        if (byDraftId != null) {
            if (byDraftId.actorId != actor.userId && !actor.hasPermission("audit", "read")) {
                throw ForbiddenException("Черновик '$draftId' уже выполнен другим пользователем")
            }
            if (byDraftId.requestDigest != digest) {
                throw ConflictException(
                    message = "Черновик '$draftId' уже зарегистрирован с другим содержимым",
                    code = "DRAFT_ALREADY_EXECUTED"
                )
            }
            return replayExecution(byDraftId)
        }

        val conversationId = request.conversationId?.also { convId ->
            val owner = repository.findConversationOwner(convId)
                ?: throw NotFoundException("Беседа #$convId не найдена")
            if (owner.first != actor.userId) {
                throw ForbiddenException("Беседа #$convId принадлежит другому пользователю")
            }
        }

        val now = nowUtc()
        val executionId = repository.insertDraftExecution(
            draftId = draftId,
            actorId = actor.userId,
            conversationId = conversationId,
            idempotencyKey = effectiveIdempotencyKey,
            requestDigest = digest,
            now = now
        )

        val steps = mutableListOf<AssistantExecutionStepDto>()
        val summaryParts = mutableListOf<String>()
        var createdSupplierId: Long? = null
        var createdNomenclatureCount = 0
        var navigationTarget: String? = null
        var stepNo = 0

        // Step A: Supplier matching / creation
        draft.supplier?.let { supplier ->
            val existingId = supplier.existingSupplierId
                ?: domainPort.findSupplierByInnOrName(supplier.inn, supplier.name)
            if (existingId != null) {
                val step = AssistantExecutionStepDto(
                    stepNo = stepNo++,
                    stepKind = "MATCH_SUPPLIER",
                    label = "Поставщик: ${supplier.name}",
                    status = "SKIPPED",
                    entityType = "SUPPLIER",
                    entityId = existingId.toString(),
                    message = "Найден существующий поставщик #$existingId"
                )
                repository.insertExecutionStep(executionId, step, now)
                steps += step
                summaryParts += "поставщик уже существует (#$existingId)"
            } else if (supplier.createIfMissing) {
                val newId = domainPort.createSupplier(actor, supplier)
                createdSupplierId = newId
                val step = AssistantExecutionStepDto(
                    stepNo = stepNo++,
                    stepKind = "CREATE_SUPPLIER",
                    label = "Создание поставщика: ${supplier.name}",
                    status = "SUCCEEDED",
                    entityType = "SUPPLIER",
                    entityId = newId.toString(),
                    message = "Создан поставщик #$newId (${supplier.name})"
                )
                repository.insertExecutionStep(executionId, step, now)
                steps += step
                summaryParts += "создан поставщик #$newId"
                navigationTarget = navigationTarget ?: "/crm"
            }
        }

        // Step B: Nomenclature matching / creation
        for (line in draft.lines) {
            val existingId = line.existingNomenclatureId ?: domainPort.findNomenclatureByCode(line.code)
            if (existingId != null) {
                val step = AssistantExecutionStepDto(
                    stepNo = stepNo++,
                    stepKind = "MATCH_NOMENCLATURE",
                    label = "Номенклатура: ${line.code}",
                    status = "SKIPPED",
                    entityType = "NOMENCLATURE",
                    entityId = existingId.toString(),
                    message = "Позиция ${line.code} уже существует (#$existingId)"
                )
                repository.insertExecutionStep(executionId, step, now)
                steps += step
            } else if (line.createIfMissing) {
                val newId = domainPort.createNomenclature(actor, line)
                createdNomenclatureCount++
                val step = AssistantExecutionStepDto(
                    stepNo = stepNo++,
                    stepKind = "CREATE_NOMENCLATURE",
                    label = "Создание позиции: ${line.code} ${line.name}",
                    status = "SUCCEEDED",
                    entityType = "NOMENCLATURE",
                    entityId = newId.toString(),
                    message = "Создана номенклатура #$newId (${line.code})"
                )
                repository.insertExecutionStep(executionId, step, now)
                steps += step
                summaryParts += "создана позиция ${line.code}"
                navigationTarget = navigationTarget ?: "/catalog"
            }
        }

        // Step C: Draft actions in order
        for (action in draft.actions) {
            val result = domainPort.executeAction(actor, action)
            val step = AssistantExecutionStepDto(
                stepNo = stepNo++,
                stepKind = action.kind.name,
                label = action.label,
                status = result.status,
                entityType = result.entityType,
                entityId = result.entityId,
                message = result.message
            )
            repository.insertExecutionStep(executionId, step, now)
            steps += step
            if (result.status == "SUCCEEDED") {
                summaryParts += result.message
                if (navigationTarget == null && result.navigationTarget != null) {
                    navigationTarget = result.navigationTarget
                }
            }
        }

        val succeededCount = steps.count { it.status == "SUCCEEDED" }
        val status = if (succeededCount > 0) "COMPLETED" else "NO_CHANGES"
        val summary = if (summaryParts.isNotEmpty()) {
            summaryParts.joinToString("; ")
        } else {
            "Изменений не требуется (все позиции уже существуют или действия отложены)"
        }

        val response = AssistantConfirmDraftResponseDto(
            summary = summary,
            createdSupplierId = createdSupplierId,
            createdNomenclatureCount = createdNomenclatureCount,
            createdDemandNumber = null,
            navigationTarget = navigationTarget,
            executionId = executionId,
            replayed = false,
            steps = steps
        )

        repository.completeDraftExecution(executionId, status, response, now)
        if (conversationId != null) {
            repository.markDraftExecutedInConversation(conversationId, draftId, summary, now)
        }

        auditPort.record(
            AuditEvent(
                userId = actor.userId,
                action = "ASSISTANT_DRAFT_CONFIRMED",
                entityType = "ASSISTANT_DRAFT_EXECUTION",
                entityId = executionId,
                traceId = traceId,
                details = mapOf(
                    "draftId" to draftId,
                    "status" to status,
                    "stepCount" to steps.size,
                    "succeededCount" to succeededCount
                )
            )
        )

        return response
    }

    private fun replayExecution(record: DraftExecutionRecord): AssistantConfirmDraftResponseDto {
        val steps = repository.listExecutionSteps(record.id)
        val parsed = runCatching {
            objectMapper.readValue(record.resultJson, AssistantConfirmDraftResponseDto::class.java)
        }.getOrNull()
        return if (parsed != null) {
            parsed.copy(executionId = record.id, replayed = true, steps = steps)
        } else {
            AssistantConfirmDraftResponseDto(
                summary = record.summary,
                createdSupplierId = record.createdSupplierId,
                createdNomenclatureCount = record.createdNomenclatureCount,
                createdDemandNumber = record.createdDemandNumber,
                navigationTarget = record.navigationTarget,
                executionId = record.id,
                replayed = true,
                steps = steps
            )
        }
    }

    private fun buildLocalStubResponse(
        actor: SubjectPrincipal,
        prompt: String,
        attachments: List<AssistantAttachmentDto>
    ): Triple<String, String?, AssistantDraftDto?> {
        val lower = prompt.lowercase()
        val draftId = "drf_${UUID.randomUUID().toString().replace("-", "").substring(0, 12)}"

        if (lower.contains("задач") || lower.contains("task")) {
            val title = prompt.take(120).ifBlank { "Новая задача" }
            val draft = AssistantDraftDto(
                draftId = draftId,
                title = "Черновик: создание задачи",
                summary = "Будет создана новая личная задача «$title».",
                createDemand = false,
                actions = listOf(
                    AssistantActionDto(
                        kind = AssistantActionKind.CREATE_TASK,
                        label = "Создать задачу",
                        params = mapOf("title" to title, "area" to "PERSONAL", "workType" to "GENERAL")
                    )
                )
            )
            return Triple(
                "Подготовил черновик задачи. Изменения НЕ внесены — нажмите «Подтвердить», чтобы создать задачу.",
                "draft_task_stub",
                draft
            )
        }

        if (lower.contains("проект") || lower.contains("project")) {
            val name = prompt.take(120).ifBlank { "Новый проект" }
            val draft = AssistantDraftDto(
                draftId = draftId,
                title = "Черновик: создание проекта",
                summary = "Будет создан проект «$name» в статусе DRAFT.",
                createDemand = false,
                actions = listOf(
                    AssistantActionDto(
                        kind = AssistantActionKind.CREATE_PROJECT,
                        label = "Создать проект",
                        params = mapOf("name" to name)
                    )
                )
            )
            return Triple(
                "Подготовил черновик проекта. Подтвердите выполнение в карточке ниже.",
                "draft_project_stub",
                draft
            )
        }

        if (lower.contains("склад") || lower.contains("warehouse")) {
            val name = prompt.take(120).ifBlank { "Новый склад" }
            val draft = AssistantDraftDto(
                draftId = draftId,
                title = "Черновик: создание склада",
                summary = "Будет создан склад «$name».",
                createDemand = false,
                actions = listOf(
                    AssistantActionDto(
                        kind = AssistantActionKind.CREATE_WAREHOUSE,
                        label = "Создать склад",
                        params = mapOf("name" to name)
                    )
                )
            )
            return Triple(
                "Подготовил черновик склада. Подтвердите создание для записи в БД.",
                "draft_warehouse_stub",
                draft
            )
        }

        if (lower.contains("документ") || lower.contains("document")) {
            val name = prompt.take(120).ifBlank { "Новый документ" }
            val draft = AssistantDraftDto(
                draftId = draftId,
                title = "Черновик: создание документа",
                summary = "Будет создана карточка документа «$name» в статусе DRAFT.",
                createDemand = false,
                actions = listOf(
                    AssistantActionDto(
                        kind = AssistantActionKind.CREATE_DOCUMENT,
                        label = "Создать документ",
                        params = mapOf("name" to name, "docType" to "OTHER")
                    )
                )
            )
            return Triple(
                "Подготовил черновик документа. Подтвердите выполнение для сохранения.",
                "draft_document_stub",
                draft
            )
        }

        if (lower.contains("найди") || lower.contains("поиск") || lower.contains("search")) {
            val q = prompt.replace(Regex("(?i)^(найди|поиск|search)\\s*"), "").trim()
            val matches = if (q.isNotEmpty()) domainPort.searchEntities(actor, q) else emptyList()
            val reply = if (matches.isEmpty()) {
                "По запросу «$q» ничего не найдено (локальный поиск с учётом прав)."
            } else {
                "Найдено:\n" + matches.joinToString("\n") { "• $it" }
            }
            return Triple(reply, "local_search", null)
        }

        val attachNote = if (attachments.isNotEmpty()) {
            " Получено вложений: ${attachments.joinToString { it.fileName }}."
        } else {
            ""
        }
        return Triple(
            "Локальный помощник (без внешних вызовов) получил запрос.$attachNote " +
                "Попробуйте: «создай задачу ...», «создай проект ...», «создай склад ...», «создай документ ...» или «найди ...».",
            "local_echo",
            null
        )
    }

    private fun buildConversationTitle(text: String): String {
        val clean = text.replace(Regex("\\s+"), " ").trim()
        return if (clean.length <= 60) clean else clean.take(57) + "..."
    }

    private fun requireAdmin(actor: SubjectPrincipal) {
        if (!actor.hasPermission("audit", "read") || !actor.hasPermission("users", "create")) {
            throw ForbiddenException(
                message = "Доступ только для администратора (требуются права audit:read и users:create)"
            )
        }
    }

    private fun AssistantSettingsDto.activeModel(): String =
        if (provider == AssistantProviderType.CHATGPT_OAUTH) oauthModel else model

    private fun randomHex(bytes: Int): String {
        val buf = ByteArray(bytes)
        random.nextBytes(buf)
        return buf.joinToString("") { "%02x".format(it) }
    }

    private fun randomAlphaNum(len: Int): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..len).map { chars[random.nextInt(chars.length)] }.joinToString("")
    }

    private fun nowUtc(): OffsetDateTime = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)

    companion object {
        private const val MAX_ATTACHMENT_BYTES = 5L * 1024L * 1024L
    }
}
