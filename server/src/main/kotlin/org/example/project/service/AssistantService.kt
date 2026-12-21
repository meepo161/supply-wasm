package org.example.project.service

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.example.project.config.AssistantSettings
import org.example.project.dto.AssistantActionDto
import org.example.project.dto.AssistantActionKind
import org.example.project.dto.AssistantChatRequestDto
import org.example.project.dto.AssistantChatResponseDto
import org.example.project.dto.AssistantConfirmDraftRequestDto
import org.example.project.dto.AssistantConfirmDraftResponseDto
import org.example.project.dto.AssistantConversationDetailDto
import org.example.project.dto.AssistantConversationSummaryDto
import org.example.project.dto.AssistantDraftDto
import org.example.project.dto.AssistantDraftLineDto
import org.example.project.dto.AssistantDraftSupplierDto
import org.example.project.dto.AssistantMessageDto
import org.example.project.dto.AssistantRole
import org.example.project.dto.AssistantStatusDto
import org.example.project.repository.AssistantConversationRepository
import org.example.project.dto.ApprovalDecision
import org.example.project.dto.CreateDemandRequest
import org.example.project.dto.CreateDocumentRequest
import org.example.project.dto.CreateIssueOrderRequest
import org.example.project.dto.CreateNomenclatureRequest
import org.example.project.dto.CreateProductionOrderRequest
import org.example.project.dto.CreateProjectRequest
import org.example.project.dto.CreateReceiptRequest
import org.example.project.dto.CreateReservationRequest
import org.example.project.dto.CreateStorageLocationRequest
import org.example.project.dto.CreateSupplierClaimRequest
import org.example.project.dto.CreateSupplierRequest
import org.example.project.dto.CreateTaskRequest
import org.example.project.dto.CreateTransferRequest
import org.example.project.dto.CreateWarehouseRequest
import org.example.project.dto.DemandLineInput
import org.example.project.dto.DemandPriority
import org.example.project.dto.DemandSourceType
import org.example.project.dto.DocumentType
import org.example.project.dto.ErpEventDomain
import org.example.project.dto.IssueLineInput
import org.example.project.dto.NomenclatureType
import org.example.project.dto.ProjectPriority
import org.example.project.dto.ProjectType
import org.example.project.dto.ReceiptLineInput
import org.example.project.dto.ReceiptSourceType
import org.example.project.dto.ReservationReasonType
import org.example.project.dto.StorageLocationKind
import org.example.project.dto.StorageLocationPurpose
import org.example.project.dto.SubmitApprovalDecisionRequest
import org.example.project.dto.SupplierClaimType
import org.example.project.dto.SupplierKind
import org.example.project.dto.TaskArea
import org.example.project.dto.TaskPriority
import org.example.project.dto.TaskStatus
import org.example.project.dto.TaskWorkType
import org.example.project.dto.TransferKind
import org.example.project.exception.ForbiddenException
import org.example.project.exception.ValidationException
import org.example.project.model.CurrentUser
import org.example.project.realtime.ErpEventBus
import java.util.UUID

private const val MAX_HISTORY_MESSAGES = 24
private const val MAX_TOOL_ROUNDS = 8

class AssistantService(
    private val settings: AssistantSettings,
    private val llmProvider: LlmProvider,
    private val searchService: SearchService,
    private val taskService: TaskService,
    private val wmsService: WmsService,
    private val demandService: DemandService,
    private val purchaseOrderService: PurchaseOrderService,
    private val supplierService: SupplierService,
    private val projectService: ProjectService,
    private val productionService: ProductionService,
    private val conversationRepository: AssistantConversationRepository,
    private val erpEventBus: ErpEventBus? = null,
    private val settingsStore: AssistantSettingsStore? = null,
    private val bomService: BomService? = null,
    private val receiptService: ReceiptService? = null,
    private val wmsIssueService: WmsIssueService? = null,
    private val wmsTransferService: WmsTransferService? = null,
    private val documentService: DocumentService? = null,
    private val approvalService: ApprovalService? = null,
    private val supplierClaimService: SupplierClaimService? = null,
    private val supplierInvoiceService: SupplierInvoiceService? = null,
    private val auditService: AuditService? = null
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun status(): AssistantStatusDto = llmProvider.status()

    private fun requireAdmin(currentUser: CurrentUser) {
        if (!currentUser.hasPermission("audit", "read") && !currentUser.hasPermission("users", "create")) {
            throw ForbiddenException("Только администратор может изменять настройки ИИ-помощника")
        }
    }

    fun getSettings(currentUser: CurrentUser): org.example.project.dto.AssistantSettingsDto {
        requireAdmin(currentUser)
        return settingsStore?.toDto() ?: org.example.project.dto.AssistantSettingsDto(
            enabled = settings.enabled,
            baseUrl = settings.baseUrl,
            model = settings.model,
            timeoutSeconds = settings.timeoutSeconds
        )
    }

    fun updateSettings(
        request: org.example.project.dto.UpdateAssistantSettingsRequest,
        currentUser: CurrentUser
    ): org.example.project.dto.AssistantSettingsDto {
        requireAdmin(currentUser)
        val store = settingsStore ?: throw ValidationException("Хранилище настроек не инициализировано")
        return store.update(request)
    }

    fun startDeviceCodeOAuth(currentUser: CurrentUser): org.example.project.dto.AssistantDeviceCodeStartResponseDto {
        requireAdmin(currentUser)
        val store = settingsStore ?: throw ValidationException("Хранилище настроек не инициализировано")
        return store.startDeviceCodeOAuth()
    }

    fun pollDeviceCodeOAuth(
        deviceAuthId: String,
        userCode: String,
        currentUser: CurrentUser
    ): org.example.project.dto.AssistantDeviceCodePollResponseDto {
        requireAdmin(currentUser)
        val store = settingsStore ?: throw ValidationException("Хранилище настроек не инициализировано")
        return store.pollDeviceCodeOAuth(deviceAuthId, userCode)
    }

    fun startOAuth(currentUser: CurrentUser): org.example.project.dto.AssistantOAuthStartResponseDto {
        requireAdmin(currentUser)
        val store = settingsStore ?: throw ValidationException("Хранилище настроек не инициализировано")
        return store.startOAuth()
    }

    fun exchangeOAuthCode(
        code: String,
        state: String?,
        currentUser: CurrentUser? = null
    ): org.example.project.dto.AssistantSettingsDto {
        if (currentUser != null) requireAdmin(currentUser)
        val store = settingsStore ?: throw ValidationException("Хранилище настроек не инициализировано")
        return store.exchangeOAuthCode(code, state)
    }

    fun disconnectOAuth(currentUser: CurrentUser): org.example.project.dto.AssistantSettingsDto {
        requireAdmin(currentUser)
        val store = settingsStore ?: throw ValidationException("Хранилище настроек не инициализировано")
        return store.disconnectOAuth()
    }

    fun listModels(currentUser: CurrentUser): org.example.project.dto.AssistantModelsResponseDto {
        requireAdmin(currentUser)
        val store = settingsStore ?: return org.example.project.dto.AssistantModelsResponseDto(listOf(settings.model))
        return store.listModels()
    }

    fun listConversations(currentUser: CurrentUser): List<AssistantConversationSummaryDto> =
        conversationRepository.listByUser(currentUser.userId)

    fun getConversation(id: Long, currentUser: CurrentUser): AssistantConversationDetailDto =
        conversationRepository.getDetail(id, currentUser.userId)

    fun deleteConversation(id: Long, currentUser: CurrentUser) =
        conversationRepository.deleteConversation(id, currentUser.userId)

    fun chat(request: AssistantChatRequestDto, currentUser: CurrentUser): AssistantChatResponseDto {
        val cleaned = request.messages
            .map { it.copy(content = it.content.trim()) }
            .filter { it.content.isNotEmpty() || request.attachments.isNotEmpty() }
            .takeLast(MAX_HISTORY_MESSAGES)

        if (cleaned.isEmpty() || cleaned.last().role != AssistantRole.USER) {
            throw ValidationException("Введите сообщение или прикрепите файл для помощника")
        }

        val extracted = AssistantFileExtractor.extract(request.attachments)
        if (cleaned.last().content.isEmpty() && extracted.textBlocks.isEmpty() && extracted.imagesBase64.isEmpty()) {
            throw ValidationException("Введите сообщение или прикрепите файл для помощника")
        }

        val tools = buildToolsForUser(currentUser)
        val draftToolNames = tools.map { it.name }.filter { it.startsWith("prepare_") }
        val baseSystemPrompt = AssistantPlaybooks.buildSystemPrompt(currentUser, draftToolNames)
        val screenCtx = request.screenContext?.trim().orEmpty()
        val systemPrompt = if (screenCtx.isNotEmpty()) {
            "$baseSystemPrompt\n\nТекущий контекст экрана оператора: $screenCtx"
        } else {
            baseSystemPrompt
        }

        val conversation = mutableListOf(
            LlmChatMessage(role = "system", content = systemPrompt)
        )
        cleaned.forEachIndexed { index, msg ->
            val isLastUser = index == cleaned.lastIndex && msg.role == AssistantRole.USER
            val contentText = if (isLastUser && (extracted.textBlocks.isNotEmpty() || extracted.imagesBase64.isNotEmpty())) {
                val basePrompt = msg.content.ifEmpty {
                    "Проанализируй приложенный файл(ы). Если это счёт или документ поставки, выдели ключевые реквизиты и позиции."
                }
                if (extracted.textBlocks.isNotEmpty()) {
                    basePrompt + "\n\n" + extracted.textBlocks.joinToString("\n\n")
                } else {
                    basePrompt
                }
            } else {
                msg.content
            }
            conversation.add(
                LlmChatMessage(
                    role = if (msg.role == AssistantRole.USER) "user" else "assistant",
                    content = contentText,
                    images = if (isLastUser) extracted.imagesBase64 else emptyList()
                )
            )
        }

        val usedTools = linkedSetOf<String>()
        var preparedDraft: AssistantDraftDto? = null
        var finalReplyText: String? = null
        var round = 0
        while (round < MAX_TOOL_ROUNDS) {
            round++
            val result = llmProvider.chat(conversation, tools)
            if (result.toolCalls.isEmpty()) {
                finalReplyText = result.content.trim().ifEmpty {
                    "Не удалось сформировать ответ. Попробуйте переформулировать запрос."
                }
                break
            }

            conversation.add(
                LlmChatMessage(
                    role = "assistant",
                    content = result.content,
                    toolCalls = result.toolCalls
                )
            )

            result.toolCalls.forEachIndexed { idx, call ->
                usedTools.add(call.name)
                val (toolOutput, draft) = executeTool(call.name, call.arguments, currentUser)
                if (draft != null) preparedDraft = draft
                conversation.add(
                    LlmChatMessage(
                        role = "tool",
                        content = toolOutput,
                        toolCallId = call.id ?: "call_$idx"
                    )
                )
            }
        }

        val replyText = finalReplyText ?: llmProvider.chat(conversation, emptyList()).content.trim().ifEmpty {
            "Запрос выполнен, проверьте подготовленный черновик."
        }
        val toolUsedStr = usedTools.takeIf { it.isNotEmpty() }?.joinToString(", ")

        val lastUserMsg = cleaned.last()
        val convId = request.conversationId ?: conversationRepository.createConversation(
            userId = currentUser.userId,
            title = buildConversationTitle(lastUserMsg, request.attachments)
        )
        conversationRepository.appendMessage(convId, currentUser.userId, lastUserMsg)
        val assistantMsg = AssistantMessageDto(
            role = AssistantRole.ASSISTANT,
            content = replyText,
            toolUsed = toolUsedStr,
            draft = preparedDraft
        )
        conversationRepository.appendMessage(convId, currentUser.userId, assistantMsg)

        val activeModel = settingsStore?.toDto()?.let { cfg ->
            if (cfg.provider == org.example.project.dto.AssistantProviderType.CHATGPT_OAUTH) cfg.oauthModel else cfg.model
        } ?: settings.model

        return AssistantChatResponseDto(
            reply = replyText,
            model = activeModel,
            toolUsed = toolUsedStr,
            draft = preparedDraft,
            conversationId = convId
        )
    }

    private fun buildConversationTitle(
        lastUserMsg: AssistantMessageDto,
        attachments: List<org.example.project.dto.AssistantUploadDto>
    ): String {
        val firstFile = attachments.firstOrNull()?.fileName?.trim()?.takeIf { it.isNotEmpty() }
        val text = lastUserMsg.content.trim()
        val raw = when {
            firstFile != null && text.isNotEmpty() -> "$firstFile — $text"
            firstFile != null -> firstFile
            else -> text
        }
        return raw.replace('\n', ' ').take(80).ifEmpty { "Диалог с помощником" }
    }

    fun confirmDraft(
        request: AssistantConfirmDraftRequestDto,
        currentUser: CurrentUser
    ): AssistantConfirmDraftResponseDto {
        val draft = request.draft
        if (draft.executed) {
            throw ValidationException("Этот черновик уже выполнен")
        }

        val actionsDone = mutableListOf<String>()
        var createdSupplierId: Long? = null
        var createdNomenclatureCount = 0
        var createdDemandNumber: String? = null

        // 1. Поставщик
        val supplierDraft = draft.supplier
        if (supplierDraft != null && supplierDraft.existingSupplierId == null && supplierDraft.createIfMissing) {
            currentUser.requirePermission("suppliers", "create")
            val existing = findSupplierMatch(supplierDraft.inn, supplierDraft.name, currentUser)
            if (existing != null) {
                actionsDone.add("Поставщик уже есть в базе: ${existing.name}")
            } else {
                supplierService.createSupplier(
                    CreateSupplierRequest(
                        name = supplierDraft.name.trim(),
                        fullName = supplierDraft.name.trim(),
                        kind = SupplierKind.SUPPLIER,
                        inn = supplierDraft.inn?.trim()?.takeIf { it.isNotEmpty() },
                        kpp = supplierDraft.kpp?.trim()?.takeIf { it.isNotEmpty() },
                        idempotencyKey = request.idempotencyKey ?: "assistant-supplier-${draft.draftId}"
                    ),
                    currentUser
                )
                createdSupplierId = findSupplierMatch(supplierDraft.inn, supplierDraft.name, currentUser)?.id
                erpEventBus?.publish(ErpEventDomain.SUPPLIER, "CREATED", createdSupplierId)
                actionsDone.add("Создан поставщик: ${supplierDraft.name.trim()}")
            }
        }

        // 2. Номенклатура
        val resolvedLines = mutableListOf<Pair<Long, AssistantDraftLineDto>>()
        val existingNom = if (draft.lines.isNotEmpty() && currentUser.hasPermission("wms", "read")) {
            wmsService.listNomenclature(currentUser)
        } else {
            emptyList()
        }

        draft.lines.forEach { line ->
            val cleanCode = line.code.trim()
            val cleanName = line.name.trim()
            if (cleanName.isEmpty()) return@forEach

            var nomId = line.existingNomenclatureId
            if (nomId == null) {
                val matched = existingNom.firstOrNull { nom ->
                    (cleanCode.isNotEmpty() && nom.code.equals(cleanCode, ignoreCase = true)) ||
                        nom.name.equals(cleanName, ignoreCase = true)
                }
                if (matched != null) {
                    nomId = matched.id
                } else if (line.createIfMissing) {
                    currentUser.requirePermission("wms", "create")
                    val generatedCode = cleanCode.ifEmpty {
                        "AUTO-${UUID.randomUUID().toString().take(8).uppercase()}"
                    }
                    val createdNom = wmsService.createNomenclature(
                        CreateNomenclatureRequest(
                            code = generatedCode,
                            name = cleanName,
                            type = NomenclatureType.PURCHASED_COMPONENT,
                            unit = line.unit.trim().ifEmpty { "шт" }
                        ),
                        currentUser
                    )
                    nomId = createdNom.id
                    createdNomenclatureCount++
                }
            }
            if (nomId != null) {
                resolvedLines.add(nomId to line)
            }
        }
        if (createdNomenclatureCount > 0) {
            erpEventBus?.publish(ErpEventDomain.WMS, "NOMENCLATURE_CREATED")
            actionsDone.add("Создано позиций номенклатуры: $createdNomenclatureCount")
        }

        // 3. Потребность в материалах
        if (draft.createDemand && resolvedLines.isNotEmpty()) {
            currentUser.requirePermission("demands", "create")
            val noteParts = listOfNotNull(
                draft.demandNote?.trim()?.takeIf { it.isNotEmpty() },
                draft.invoiceNumber?.trim()?.takeIf { it.isNotEmpty() }?.let { "По счёту № $it" },
                draft.supplier?.name?.trim()?.takeIf { it.isNotEmpty() }?.let { "Поставщик: $it" }
            ).distinct()
            val demand = demandService.create(
                CreateDemandRequest(
                    sourceType = DemandSourceType.MANUAL,
                    stockpileNote = noteParts.joinToString(" · ").ifEmpty { draft.title },
                    priority = DemandPriority.NORMAL,
                    idempotencyKey = request.idempotencyKey ?: "assistant-${draft.draftId}",
                    lines = resolvedLines.mapIndexed { idx, (nomId, line) ->
                        DemandLineInput(
                            lineNo = idx + 1,
                            nomenclatureId = nomId,
                            quantity = normalizeQty(line.quantity),
                            unit = line.unit.trim().ifEmpty { "шт" }
                        )
                    }
                ),
                currentUser
            )
            createdDemandNumber = demand.header.number
            erpEventBus?.publish(ErpEventDomain.DEMAND, "CREATED", demand.header.id)
            actionsDone.add("Создана потребность ${demand.header.number} (${resolvedLines.size} поз.)")
        }

        // 4. Универсальные действия по модулям ERP (задачи, проекты, склад, резервы)
        draft.actions.forEach { action ->
            actionsDone.add(executeAction(action, currentUser))
        }

        val summary = if (actionsDone.isEmpty()) {
            "Новых изменений не потребовалось — позиции уже присутствуют в системе."
        } else {
            actionsDone.joinToString("\n")
        }

        val navigationTarget = when {
            createdDemandNumber != null -> "DEMANDS"
            draft.actions.any { it.kind == AssistantActionKind.CREATE_TASK } -> "TASKS"
            draft.actions.any { it.kind == AssistantActionKind.CREATE_PROJECT } -> "PROJECTS"
            draft.actions.any { it.kind == AssistantActionKind.CREATE_DOCUMENT } -> "DOCUMENTS"
            draft.actions.any { it.kind == AssistantActionKind.CREATE_PRODUCTION_ORDER } -> "PRODUCTION"
            draft.actions.any { it.kind == AssistantActionKind.APPROVAL_DECISION } -> "APPROVALS"
            createdNomenclatureCount > 0 || draft.actions.any {
                it.kind == AssistantActionKind.CREATE_WAREHOUSE ||
                    it.kind == AssistantActionKind.CREATE_LOCATION ||
                    it.kind == AssistantActionKind.CREATE_RESERVATION ||
                    it.kind == AssistantActionKind.CREATE_RECEIPT ||
                    it.kind == AssistantActionKind.CREATE_ISSUE ||
                    it.kind == AssistantActionKind.CREATE_TRANSFER
            } -> "WMS"
            createdSupplierId != null || draft.actions.any { it.kind == AssistantActionKind.CREATE_SUPPLIER_CLAIM } -> "SUPPLIERS"
            else -> null
        }

        request.conversationId?.let { convId ->
            conversationRepository.updateDraftExecuted(
                convId,
                currentUser.userId,
                draft.copy(executed = true, executionSummary = summary)
            )
            conversationRepository.appendMessage(
                convId,
                currentUser.userId,
                AssistantMessageDto(
                    role = AssistantRole.ASSISTANT,
                    content = "Готово:\n$summary",
                    navigationTarget = navigationTarget
                )
            )
        }

        return AssistantConfirmDraftResponseDto(
            summary = summary,
            createdSupplierId = createdSupplierId,
            createdNomenclatureCount = createdNomenclatureCount,
            createdDemandNumber = createdDemandNumber,
            navigationTarget = navigationTarget
        )
    }

    private fun executeAction(action: AssistantActionDto, currentUser: CurrentUser): String {
        val p = action.params
        return when (action.kind) {
            AssistantActionKind.CREATE_TASK -> {
                val title = p["title"]?.trim()?.takeIf { it.isNotEmpty() }
                    ?: throw ValidationException("Не указано название задачи")
                val projectId = p["projectId"]?.toLongOrNull()
                val area = if (projectId != null) TaskArea.PROJECT else TaskArea.PERSONAL
                val priority = p["priority"]?.let { raw ->
                    runCatching { TaskPriority.valueOf(raw.uppercase()) }.getOrNull()
                } ?: TaskPriority.NORMAL
                val task = taskService.create(
                    CreateTaskRequest(
                        title = title,
                        description = p["description"]?.trim()?.takeIf { it.isNotEmpty() },
                        area = area,
                        type = TaskWorkType.GENERAL,
                        projectId = projectId,
                        assigneeId = p["assigneeId"]?.toLongOrNull() ?: currentUser.userId,
                        dueDate = p["dueDate"]?.trim()?.takeIf { it.isNotEmpty() },
                        priority = priority
                    ),
                    currentUser
                )
                erpEventBus?.publish(ErpEventDomain.TASK, "CREATED", task.id)
                "Создана задача ${task.number}: ${task.title}"
            }

            AssistantActionKind.CREATE_PROJECT -> {
                val name = p["name"]?.trim()?.takeIf { it.isNotEmpty() }
                    ?: throw ValidationException("Не указано название проекта")
                val priority = p["priority"]?.let { raw ->
                    runCatching { ProjectPriority.valueOf(raw.uppercase()) }.getOrNull()
                } ?: ProjectPriority.NORMAL
                val projectType = p["projectType"]?.let { raw ->
                    runCatching { ProjectType.valueOf(raw.uppercase()) }.getOrNull()
                } ?: ProjectType.INTERNAL
                val project = projectService.create(
                    CreateProjectRequest(
                        name = name,
                        projectType = projectType,
                        description = p["description"]?.trim()?.takeIf { it.isNotEmpty() },
                        customer = p["customer"]?.trim()?.takeIf { it.isNotEmpty() },
                        ownerId = currentUser.userId,
                        priority = priority
                    ),
                    currentUser
                )
                erpEventBus?.publish(ErpEventDomain.PROJECT, "CREATED", project.id)
                "Создан проект ${project.number}: ${project.name}"
            }

            AssistantActionKind.CREATE_WAREHOUSE -> {
                val code = p["code"]?.trim()?.takeIf { it.isNotEmpty() }
                    ?: throw ValidationException("Не указан код склада")
                val name = p["name"]?.trim()?.takeIf { it.isNotEmpty() }
                    ?: throw ValidationException("Не указано название склада")
                val wh = wmsService.createWarehouse(
                    CreateWarehouseRequest(code = code, name = name),
                    currentUser
                )
                erpEventBus?.publish(ErpEventDomain.WMS, "WAREHOUSE_CREATED", wh.id)
                "Создан склад ${wh.code}: ${wh.name}"
            }

            AssistantActionKind.CREATE_LOCATION -> {
                val warehouseId = p["warehouseId"]?.toLongOrNull()
                    ?: throw ValidationException("Не указан warehouseId для ячейки")
                val code = p["code"]?.trim()?.takeIf { it.isNotEmpty() }
                    ?: throw ValidationException("Не указан код ячейки")
                val loc = wmsService.createLocation(
                    CreateStorageLocationRequest(
                        warehouseId = warehouseId,
                        code = code,
                        name = p["name"]?.trim()?.takeIf { it.isNotEmpty() } ?: code,
                        kind = StorageLocationKind.CELL,
                        purpose = StorageLocationPurpose.STORAGE
                    ),
                    currentUser
                )
                erpEventBus?.publish(ErpEventDomain.WMS, "LOCATION_CREATED", loc.id)
                "Создана ячейка ${loc.code}"
            }

            AssistantActionKind.CREATE_RESERVATION -> {
                val nomId = p["nomenclatureId"]?.toLongOrNull()
                    ?: throw ValidationException("Не удалось определить номенклатуру для резерва")
                val whId = p["warehouseId"]?.toLongOrNull()
                    ?: throw ValidationException("Не удалось определить склад для резерва")
                val locId = p["locationId"]?.toLongOrNull()
                    ?: throw ValidationException("Не удалось определить ячейку для резерва")
                val qty = normalizeQty(p["quantity"] ?: "1")
                val projectId = p["projectId"]?.toLongOrNull()
                val reasonType = if (projectId != null) ReservationReasonType.PROJECT else ReservationReasonType.STOCKPILE
                val res = wmsService.createReservation(
                    CreateReservationRequest(
                        reasonType = reasonType,
                        projectId = projectId,
                        reasonNote = p["note"]?.trim()?.takeIf { it.isNotEmpty() },
                        nomenclatureId = nomId,
                        warehouseId = whId,
                        locationId = locId,
                        quantity = qty,
                        ownerId = currentUser.userId
                    ),
                    currentUser
                )
                erpEventBus?.publish(ErpEventDomain.WMS, "RESERVATION_CREATED", res.id)
                "Создан резерв #${res.id} (${res.quantity} шт.)"
            }

            AssistantActionKind.CREATE_RECEIPT -> {
                val svc = receiptService ?: throw ValidationException("Сервис приёмок недоступен")
                val whId = p["warehouseId"]?.toLongOrNull()
                    ?: throw ValidationException("Не удалось определить склад для приёмки")
                val locId = p["locationId"]?.toLongOrNull()
                    ?: throw ValidationException("Не удалось определить ячейку для приёмки")
                val nomId = p["nomenclatureId"]?.toLongOrNull()
                    ?: throw ValidationException("Не удалось определить номенклатуру для приёмки")
                val qty = normalizeQty(p["quantity"] ?: "1")
                val sourceType = p["sourceType"]?.let { runCatching { ReceiptSourceType.valueOf(it.uppercase()) }.getOrNull() }
                    ?: ReceiptSourceType.INVOICE
                val receipt = svc.createReceipt(
                    CreateReceiptRequest(
                        sourceType = sourceType,
                        sourceRef = p["sourceRef"]?.trim()?.takeIf { it.isNotEmpty() },
                        sourceDocumentNo = p["sourceDocumentNo"]?.trim()?.takeIf { it.isNotEmpty() },
                        sourceDocumentDate = p["sourceDocumentDate"]?.trim()?.takeIf { it.isNotEmpty() },
                        purchaseOrderId = p["purchaseOrderId"]?.toLongOrNull(),
                        warehouseId = whId,
                        note = p["note"]?.trim()?.takeIf { it.isNotEmpty() },
                        lines = listOf(
                            ReceiptLineInput(
                                lineNo = 1,
                                nomenclatureId = nomId,
                                expectedQuantity = qty,
                                receivedQuantity = p["receivedQuantity"]?.takeIf { it.isNotBlank() }?.let { normalizeQty(it) },
                                locationId = locId,
                                note = p["note"]?.trim()?.takeIf { it.isNotEmpty() }
                            )
                        )
                    ),
                    currentUser
                )
                erpEventBus?.publish(ErpEventDomain.WMS, "RECEIPT_CREATED", receipt.id)
                "Создан черновик приёмки ${receipt.number} ($qty шт.)"
            }

            AssistantActionKind.CREATE_ISSUE -> {
                val svc = wmsIssueService ?: throw ValidationException("Сервис выдач недоступен")
                val whId = p["warehouseId"]?.toLongOrNull()
                    ?: throw ValidationException("Не удалось определить склад для выдачи")
                val nomId = p["nomenclatureId"]?.toLongOrNull()
                    ?: throw ValidationException("Не удалось определить номенклатуру для выдачи")
                val qty = normalizeQty(p["quantity"] ?: "1")
                val projectId = p["projectId"]?.toLongOrNull()
                val taskId = p["taskId"]?.toLongOrNull()
                val reasonType = when {
                    projectId != null -> ReservationReasonType.PROJECT
                    taskId != null -> ReservationReasonType.DEPARTMENT_TASK
                    else -> ReservationReasonType.STOCKPILE
                }
                val resp = svc.createIssue(
                    CreateIssueOrderRequest(
                        warehouseId = whId,
                        reasonType = reasonType,
                        projectId = projectId,
                        taskId = taskId,
                        reasonNote = p["note"]?.trim()?.takeIf { it.isNotEmpty() },
                        note = p["note"]?.trim()?.takeIf { it.isNotEmpty() },
                        lines = listOf(IssueLineInput(lineNo = 1, nomenclatureId = nomId, requestedQuantity = qty)),
                        idempotencyKey = "assistant-issue-${UUID.randomUUID()}"
                    ),
                    currentUser
                )
                if (resp.status.value !in 200..299) {
                    throw ValidationException("Не удалось создать выдачу: HTTP ${resp.status.value}")
                }
                val createdId = runCatching {
                    json.parseToJsonElement(resp.body).jsonObject["data"]?.jsonObject?.get("id")?.jsonPrimitive?.content?.toLongOrNull()
                }.getOrNull()
                erpEventBus?.publish(ErpEventDomain.WMS, "ISSUE_CREATED", createdId)
                "Создана выдача со склада${createdId?.let { " #$it" }.orEmpty()} ($qty шт.)"
            }

            AssistantActionKind.CREATE_TRANSFER -> {
                val svc = wmsTransferService ?: throw ValidationException("Сервис перемещений недоступен")
                val fromWhId = p["fromWarehouseId"]?.toLongOrNull()
                    ?: throw ValidationException("Не указан склад-отправитель")
                val fromLocId = p["fromLocationId"]?.toLongOrNull()
                    ?: throw ValidationException("Не указана ячейка-отправитель")
                val toWhId = p["toWarehouseId"]?.toLongOrNull() ?: fromWhId
                val toLocId = p["toLocationId"]?.toLongOrNull()
                    ?: throw ValidationException("Не указана ячейка-получатель")
                val nomId = p["nomenclatureId"]?.toLongOrNull()
                    ?: throw ValidationException("Не удалось определить номенклатуру для перемещения")
                val qty = normalizeQty(p["quantity"] ?: "1")
                val kind = if (fromWhId == toWhId) TransferKind.INTERNAL else TransferKind.INTER_WAREHOUSE
                val resp = svc.create(
                    CreateTransferRequest(
                        kind = kind,
                        fromWarehouseId = fromWhId,
                        fromLocationId = fromLocId,
                        toWarehouseId = toWhId,
                        toLocationId = toLocId,
                        nomenclatureId = nomId,
                        quantity = qty,
                        note = p["note"]?.trim()?.takeIf { it.isNotEmpty() },
                        idempotencyKey = "assistant-transfer-${UUID.randomUUID()}"
                    ),
                    currentUser
                )
                if (resp.status.value !in 200..299) {
                    throw ValidationException("Не удалось создать перемещение: HTTP ${resp.status.value}")
                }
                val createdId = runCatching {
                    json.parseToJsonElement(resp.body).jsonObject["data"]?.jsonObject?.get("id")?.jsonPrimitive?.content?.toLongOrNull()
                }.getOrNull()
                erpEventBus?.publish(ErpEventDomain.WMS, "TRANSFER_CREATED", createdId)
                "Создано перемещение${createdId?.let { " #$it" }.orEmpty()} ($qty шт.)"
            }

            AssistantActionKind.CREATE_SUPPLIER_CLAIM -> {
                val svc = supplierClaimService ?: throw ValidationException("Сервис претензий поставщику недоступен")
                val supplierId = p["supplierId"]?.toLongOrNull()
                    ?: throw ValidationException("Не удалось определить поставщика для претензии")
                val claimType = p["claimType"]?.let { runCatching { SupplierClaimType.valueOf(it.uppercase()) }.getOrNull() }
                    ?: SupplierClaimType.OTHER
                val description = p["description"]?.trim()?.takeIf { it.isNotEmpty() }
                    ?: throw ValidationException("Не указано описание претензии")
                val claim = svc.create(
                    CreateSupplierClaimRequest(
                        supplierId = supplierId,
                        purchaseOrderId = p["purchaseOrderId"]?.toLongOrNull(),
                        receiptId = p["receiptId"]?.toLongOrNull(),
                        claimType = claimType,
                        description = description,
                        claimAmount = p["claimAmount"]?.trim()?.takeIf { it.isNotEmpty() } ?: "0",
                        currency = p["currency"]?.trim()?.takeIf { it.isNotEmpty() } ?: "RUB"
                    ),
                    currentUser
                )
                erpEventBus?.publish(ErpEventDomain.SUPPLIER, "CLAIM_CREATED", claim.id)
                "Создана претензия поставщику ${claim.number}"
            }

            AssistantActionKind.CREATE_DOCUMENT -> {
                val svc = documentService ?: throw ValidationException("Сервис документов недоступен")
                val name = p["name"]?.trim()?.takeIf { it.isNotEmpty() }
                    ?: throw ValidationException("Не указано название документа")
                val docType = p["docType"]?.let { runCatching { DocumentType.valueOf(it.uppercase()) }.getOrNull() }
                    ?: DocumentType.OTHER
                val doc = svc.create(
                    CreateDocumentRequest(
                        name = name,
                        docType = docType,
                        description = p["description"]?.trim()?.takeIf { it.isNotEmpty() },
                        ownerId = currentUser.userId
                    ),
                    currentUser
                )
                "Создан документ ${doc.number}: ${doc.name}"
            }

            AssistantActionKind.CREATE_PRODUCTION_ORDER -> {
                val projectId = p["projectId"]?.toLongOrNull()
                    ?: throw ValidationException("Не указан projectId для производственного заказа")
                val modelId = p["productModelId"]?.toLongOrNull()
                    ?: throw ValidationException("Не указан productModelId для производственного заказа")
                val bomRevisionId = p["bomRevisionId"]?.toLongOrNull()
                    ?: throw ValidationException("Не указан bomRevisionId для производственного заказа")
                val qty = p["quantity"]?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                val order = productionService.create(
                    CreateProductionOrderRequest(
                        projectId = projectId,
                        productModelId = modelId,
                        bomRevisionId = bomRevisionId,
                        plannedQuantity = qty,
                        plannedStartAt = p["plannedStartAt"]?.trim()?.takeIf { it.isNotEmpty() },
                        plannedEndAt = p["plannedEndAt"]?.trim()?.takeIf { it.isNotEmpty() },
                        responsibleId = p["responsibleId"]?.toLongOrNull() ?: currentUser.userId,
                        priority = p["priority"]?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: "NORMAL"
                    ),
                    currentUser
                )
                "Создан производственный заказ ${order.number} ($qty шт.)"
            }

            AssistantActionKind.APPROVAL_DECISION -> {
                val svc = approvalService ?: throw ValidationException("Сервис согласований недоступен")
                val routeId = p["routeId"]?.toLongOrNull()
                    ?: throw ValidationException("Не указан routeId маршрута согласования")
                val decisionStr = p["decision"]?.trim()?.uppercase()
                    ?: throw ValidationException("Не указано решение (APPROVE / REJECT / RETURN)")
                val decision = runCatching { ApprovalDecision.valueOf(decisionStr) }.getOrNull()
                    ?: throw ValidationException("Некорректное решение: $decisionStr")
                val comment = p["comment"]?.trim()?.takeIf { it.isNotEmpty() }
                if ((decision == ApprovalDecision.REJECT || decision == ApprovalDecision.RETURN) && comment == null) {
                    throw ValidationException("Для отклонения или возврата нужен комментарий")
                }
                val route = svc.decide(routeId, SubmitApprovalDecisionRequest(decision, comment), currentUser)
                "Решение по согласованию #${route.id}: ${decision.name} (статус: ${route.status.name})"
            }
        }
    }

    private fun buildToolsForUser(currentUser: CurrentUser): List<LlmToolDefinition> {
        val list = mutableListOf(
            toolDef(
                name = "search_erp",
                description = "Поиск по всей ERP (проекты, задачи, номенклатура, заказы, потребности, документы, поставщики).",
                props = mapOf("query" to "Поисковый запрос: название, номер, артикул или ключевое слово"),
                required = listOf("query")
            ),
            toolDef(
                name = "my_tasks",
                description = "Открытые и просроченные задачи текущего пользователя.",
                props = emptyMap(),
                required = emptyList()
            ),
            toolDef(
                name = "projects_list",
                description = "Список проектов предприятия (ID, номер, название, статус).",
                props = emptyMap(),
                required = emptyList()
            )
        )

        if (currentUser.hasPermission("wms", "read")) {
            list.add(
                toolDef(
                    name = "wms_stock",
                    description = "Номенклатура, остатки, склады и ячейки хранения по названию или коду.",
                    props = mapOf("query" to "Название или код номенклатуры (пустая строка — общий список)"),
                    required = listOf("query")
                )
            )
            list.add(
                toolDef(
                    name = "wms_low_stock",
                    description = "Позиции с критически низким остатком (ниже минимума/страхового запаса).",
                    props = emptyMap(),
                    required = emptyList()
                )
            )
        }

        if (currentUser.hasPermission("suppliers", "read")) {
            list.add(
                toolDef(
                    name = "check_supplier",
                    description = "Проверить поставщика в базе ERP по ИНН или названию.",
                    props = mapOf("inn" to "ИНН поставщика", "name" to "Название поставщика"),
                    required = emptyList()
                )
            )
        }

        if (currentUser.hasPermission("demands", "read") || currentUser.hasPermission("demands", "read_any")) {
            list.add(
                toolDef(
                    name = "demands_list",
                    description = "Список последних потребностей в материалах и их статусы.",
                    props = emptyMap(),
                    required = emptyList()
                )
            )
        }

        if (currentUser.hasPermission("suppliers", "read") || currentUser.hasPermission("purchase_orders", "read")) {
            list.add(
                toolDef(
                    name = "purchase_orders",
                    description = "Список последних заказов поставщикам и их статусы.",
                    props = emptyMap(),
                    required = emptyList()
                )
            )
        }

        if (currentUser.hasPermission("production", "read")) {
            list.add(
                toolDef(
                    name = "production_orders",
                    description = "Список производственных заказов и их статусы.",
                    props = emptyMap(),
                    required = emptyList()
                )
            )
        }

        if (currentUser.hasPermission("suppliers", "create") ||
            currentUser.hasPermission("wms", "create") ||
            currentUser.hasPermission("demands", "create")
        ) {
            list.add(
                LlmToolDefinition(
                    name = "prepare_supply_draft",
                    description = "Подготовить проверяемый черновик для создания поставщика, недостающей номенклатуры и потребности.",
                    parameters = buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("title", buildJsonObject { put("type", "string"); put("description", "Заголовок черновика") })
                            put("invoiceNumber", buildJsonObject { put("type", "string"); put("description", "Номер счёта") })
                            put("invoiceDate", buildJsonObject { put("type", "string"); put("description", "Дата счёта") })
                            put("supplierName", buildJsonObject { put("type", "string"); put("description", "Наименование поставщика") })
                            put("supplierInn", buildJsonObject { put("type", "string"); put("description", "ИНН поставщика") })
                            put("supplierKpp", buildJsonObject { put("type", "string"); put("description", "КПП поставщика") })
                            put("createDemand", buildJsonObject { put("type", "boolean"); put("description", "Создать потребность по позициям") })
                            put("items", buildJsonObject {
                                put("type", "array")
                                put("description", "Позиции счёта/запроса")
                                put("items", buildJsonObject {
                                    put("type", "object")
                                    put("properties", buildJsonObject {
                                        put("code", buildJsonObject { put("type", "string"); put("description", "Код или артикул") })
                                        put("name", buildJsonObject { put("type", "string"); put("description", "Наименование") })
                                        put("unit", buildJsonObject { put("type", "string"); put("description", "Ед. изм.") })
                                        put("quantity", buildJsonObject { put("type", "string"); put("description", "Количество") })
                                        put("unitPrice", buildJsonObject { put("type", "string"); put("description", "Цена за единицу") })
                                    })
                                    put("required", buildJsonArray { add(JsonPrimitive("name")) })
                                })
                            })
                        })
                        put("required", buildJsonArray { add(JsonPrimitive("title")); add(JsonPrimitive("items")) })
                    }
                )
            )
        }

        if (currentUser.hasPermission("tasks", "create")) {
            list.add(
                toolDef(
                    name = "prepare_task_draft",
                    description = "Подготовить черновик создания новой задачи в ERP.",
                    props = mapOf(
                        "title" to "Название задачи",
                        "description" to "Подробное описание задачи",
                        "projectId" to "ID проекта (необязательно)",
                        "dueDate" to "Срок в формате YYYY-MM-DD (необязательно)",
                        "priority" to "Приоритет: LOW, NORMAL, HIGH, CRITICAL"
                    ),
                    required = listOf("title")
                )
            )
        }

        if (currentUser.hasPermission("projects", "create")) {
            list.add(
                toolDef(
                    name = "prepare_project_draft",
                    description = "Подготовить черновик создания нового проекта в ERP.",
                    props = mapOf(
                        "name" to "Название проекта",
                        "projectType" to "Тип: INTERNAL, ORDER_DEVELOPMENT, REPEAT_PRODUCTION, MODERNIZATION",
                        "customer" to "Заказчик (необязательно)",
                        "description" to "Описание проекта (необязательно)",
                        "priority" to "Приоритет: LOW, NORMAL, HIGH, CRITICAL"
                    ),
                    required = listOf("name")
                )
            )
        }

        if (currentUser.hasPermission("wms", "create") || currentUser.hasPermission("wms", "reserve")) {
            list.add(
                toolDef(
                    name = "prepare_wms_action_draft",
                    description = "Подготовить складской черновик: создать склад (CREATE_WAREHOUSE), ячейку (CREATE_LOCATION) или резерв материала (CREATE_RESERVATION).",
                    props = mapOf(
                        "actionKind" to "CREATE_WAREHOUSE, CREATE_LOCATION или CREATE_RESERVATION",
                        "code" to "Код склада/ячейки или код номенклатуры для резерва",
                        "name" to "Название склада/ячейки или название номенклатуры",
                        "warehouseCode" to "Код склада (для ячейки)",
                        "quantity" to "Количество для резерва",
                        "projectId" to "ID проекта для резерва (необязательно)",
                        "note" to "Комментарий/основание"
                    ),
                    required = listOf("actionKind")
                )
            )
        }

        if (bomService != null && currentUser.hasPermission("bom", "read_any")) {
            list.add(
                toolDef(
                    name = "bom_models",
                    description = "Список моделей изделий и их ревизий BOM.",
                    props = mapOf("modelId" to "ID модели для получения списка ревизий (необязательно)"),
                    required = emptyList()
                )
            )
            list.add(
                toolDef(
                    name = "bom_where_used",
                    description = "Применяемость (Where-Used): в каких моделях и ревизиях BOM используется компонент.",
                    props = mapOf("nomenclatureId" to "ID номенклатуры"),
                    required = listOf("nomenclatureId")
                )
            )
        }
        if (receiptService != null && currentUser.hasPermission("wms", "read")) {
            list.add(
                toolDef(
                    name = "wms_receipts",
                    description = "Список приёмок на склад (статусы, основание, склад, строки).",
                    props = mapOf("limit" to "Макс. число записей (по умолчанию 15)"),
                    required = emptyList()
                )
            )
        }
        if (wmsIssueService != null && currentUser.hasPermission("wms", "read")) {
            list.add(
                toolDef(
                    name = "wms_issues",
                    description = "Список выдач материалов со склада.",
                    props = mapOf("limit" to "Макс. число записей (по умолчанию 15)"),
                    required = emptyList()
                )
            )
        }
        if (wmsTransferService != null && currentUser.hasPermission("wms", "read")) {
            list.add(
                toolDef(
                    name = "wms_transfers",
                    description = "Список перемещений между ячейками и складами.",
                    props = mapOf("limit" to "Макс. число записей (по умолчанию 15)"),
                    required = emptyList()
                )
            )
        }
        if (documentService != null && (currentUser.hasPermission("documents", "read") || currentUser.hasPermission("documents", "read_any"))) {
            list.add(
                toolDef(
                    name = "documents_list",
                    description = "Список документов DMS (номер, название, тип, статус, доступ).",
                    props = mapOf("query" to "Фильтр по названию/номеру (необязательно)"),
                    required = emptyList()
                )
            )
        }
        if (approvalService != null) {
            list.add(
                toolDef(
                    name = "approval_templates",
                    description = "Шаблоны маршрутов согласования в ERP.",
                    props = mapOf("targetType" to "Тип объекта (DEMAND, DOCUMENT, PURCHASE_ORDER и т.д., необязательно)"),
                    required = emptyList()
                )
            )
        }
        if (supplierClaimService != null && currentUser.hasPermission("suppliers", "read_any")) {
            list.add(
                toolDef(
                    name = "supplier_claims",
                    description = "Список рекламаций (претензий) поставщикам.",
                    props = mapOf(),
                    required = emptyList()
                )
            )
        }
        if (supplierInvoiceService != null && (currentUser.hasPermission("invoices", "read") || currentUser.hasPermission("invoices", "manage"))) {
            list.add(
                toolDef(
                    name = "supplier_invoices",
                    description = "Список счетов поставщиков.",
                    props = mapOf(),
                    required = emptyList()
                )
            )
        }
        if (auditService != null && currentUser.hasPermission("audit", "read")) {
            list.add(
                toolDef(
                    name = "audit_log",
                    description = "Последние записи журнала аудита действий в ERP.",
                    props = mapOf(
                        "entityType" to "Тип сущности (необязательно)",
                        "action" to "Действие (необязательно)"
                    ),
                    required = emptyList()
                )
            )
        }

        if (receiptService != null && (currentUser.hasPermission("wms", "create") || currentUser.hasPermission("wms", "receive"))) {
            list.add(
                toolDef(
                    name = "prepare_receipt_draft",
                    description = "Подготовить черновик приёмки на склад (требует подтверждения пользователем). Автоматически подбирает склад/ячейку и номенклатуру, если не переданы ID.",
                    props = mapOf(
                        "nomenclature" to "Код или название номенклатуры (обязательно)",
                        "quantity" to "Ожидаемое количество",
                        "sourceDocumentNo" to "Номер счёта / накладной / УПД",
                        "sourceDocumentDate" to "Дата документа-основания (YYYY-MM-DD)",
                        "sourceType" to "Тип основания: INVOICE, PURCHASE_ORDER, DELIVERY_NOTE, RETURN, TRANSFER, INITIAL_STOCK, OTHER",
                        "warehouseCode" to "Код или название склада (необязательно)",
                        "locationCode" to "Код ячейки приёмки (необязательно)",
                        "purchaseOrderId" to "ID заказа поставщику (необязательно)",
                        "note" to "Примечание"
                    ),
                    required = listOf("nomenclature", "quantity")
                )
            )
        }

        if (wmsIssueService != null && (currentUser.hasPermission("wms", "issue") || currentUser.hasPermission("wms", "create"))) {
            list.add(
                toolDef(
                    name = "prepare_issue_draft",
                    description = "Подготовить черновик выдачи материалов со склада (требует подтверждения пользователем).",
                    props = mapOf(
                        "nomenclature" to "Код или название номенклатуры",
                        "quantity" to "Запрашиваемое количество",
                        "warehouseCode" to "Код или название склада (необязательно)",
                        "projectId" to "ID проекта (необязательно)",
                        "taskId" to "ID задачи (необязательно)",
                        "note" to "Основание/примечание"
                    ),
                    required = listOf("nomenclature", "quantity")
                )
            )
        }

        if (wmsTransferService != null && (currentUser.hasPermission("wms", "transfer") || currentUser.hasPermission("wms", "create"))) {
            list.add(
                toolDef(
                    name = "prepare_transfer_draft",
                    description = "Подготовить черновик перемещения товара между ячейками или складами (требует подтверждения пользователем).",
                    props = mapOf(
                        "nomenclature" to "Код или название номенклатуры",
                        "quantity" to "Количество для перемещения",
                        "fromLocationCode" to "Код ячейки-отправителя (необязательно — подберётся по остатку)",
                        "toLocationCode" to "Код ячейки-получателя",
                        "toWarehouseCode" to "Код склада-получателя (необязательно)",
                        "note" to "Примечание"
                    ),
                    required = listOf("nomenclature", "quantity", "toLocationCode")
                )
            )
        }

        if (supplierClaimService != null && (currentUser.hasPermission("suppliers", "create") || currentUser.hasPermission("suppliers", "update"))) {
            list.add(
                toolDef(
                    name = "prepare_supplier_claim_draft",
                    description = "Подготовить черновик претензии поставщику (требует подтверждения пользователем).",
                    props = mapOf(
                        "supplier" to "Название или ИНН поставщика",
                        "claimType" to "Тип: SHORTAGE, DEFECT, DELAY, PRICE_MISMATCH, OTHER",
                        "description" to "Описание претензии",
                        "claimAmount" to "Сумма претензии (по умолчанию 0)",
                        "purchaseOrderId" to "ID заказа поставщику (необязательно)",
                        "receiptId" to "ID приёмки (необязательно)"
                    ),
                    required = listOf("supplier", "description")
                )
            )
        }

        if (documentService != null && currentUser.hasPermission("documents", "create")) {
            list.add(
                toolDef(
                    name = "prepare_document_draft",
                    description = "Подготовить черновик нового документа в DMS (требует подтверждения пользователем).",
                    props = mapOf(
                        "name" to "Название документа",
                        "docType" to "Тип: TECHNICAL_SPECIFICATION, CONTRACT, INVOICE, COMMERCIAL_OFFER, ORDER, WAYBILL, ACT, REPORT, MEMO, OTHER",
                        "description" to "Описание документа"
                    ),
                    required = listOf("name")
                )
            )
        }

        if (currentUser.hasPermission("production", "create")) {
            list.add(
                toolDef(
                    name = "prepare_production_order_draft",
                    description = "Подготовить черновик производственного заказа (требует подтверждения пользователем).",
                    props = mapOf(
                        "projectId" to "ID проекта",
                        "productModelId" to "ID модели изделия",
                        "bomRevisionId" to "ID ревизии BOM",
                        "quantity" to "Плановое количество",
                        "priority" to "Приоритет: LOW, NORMAL, HIGH, CRITICAL"
                    ),
                    required = listOf("projectId", "productModelId", "bomRevisionId", "quantity")
                )
            )
        }

        if (approvalService != null && currentUser.hasPermission("approvals", "decide")) {
            list.add(
                toolDef(
                    name = "prepare_approval_decision_draft",
                    description = "Подготовить черновик решения по маршруту согласования (APPROVE, REJECT или RETURN, требует подтверждения пользователем).",
                    props = mapOf(
                        "routeId" to "ID маршрута согласования",
                        "decision" to "APPROVE, REJECT или RETURN",
                        "comment" to "Комментарий (обязателен для REJECT и RETURN)"
                    ),
                    required = listOf("routeId", "decision")
                )
            )
        }

        return list
    }

    private fun executeTool(
        name: String,
        args: JsonObject,
        currentUser: CurrentUser
    ): Pair<String, AssistantDraftDto?> {
        return try {
            when (name) {
                "search_erp" -> {
                    val q = args["query"]?.jsonPrimitive?.content?.trim().orEmpty()
                    if (q.isEmpty()) return """{"error":"Пустой поисковый запрос"}""" to null
                    val res = searchService.search(q, 8, currentUser)
                    buildJsonObject {
                        put("query", res.query)
                        put("groups", buildJsonArray {
                            res.groups.filter { it.items.isNotEmpty() }.forEach { group ->
                                add(buildJsonObject {
                                    put("type", group.type.name)
                                    put("items", buildJsonArray {
                                        group.items.take(6).forEach { item ->
                                            add(buildJsonObject {
                                                put("id", item.id)
                                                item.number?.let { put("number", it) }
                                                put("title", item.title)
                                                item.status?.let { put("status", it) }
                                                item.subtitle?.let { put("subtitle", it) }
                                            })
                                        }
                                    })
                                })
                            }
                        })
                    }.toString() to null
                }
                "my_tasks" -> {
                    val tasks = taskService.list(currentUser)
                        .filter {
                            it.assigneeId == currentUser.userId ||
                                it.reviewerId == currentUser.userId ||
                                currentUser.userId in it.coexecutorIds
                        }
                        .filter { it.status != TaskStatus.CLOSED && it.status != TaskStatus.CANCELLED }
                        .take(15)
                    buildJsonObject {
                        put("count", tasks.size)
                        put("tasks", buildJsonArray {
                            tasks.forEach { t ->
                                add(buildJsonObject {
                                    put("number", t.number)
                                    put("title", t.title)
                                    put("status", t.status.name)
                                    t.dueDate?.let { put("dueDate", it) }
                                })
                            }
                        })
                    }.toString() to null
                }
                "projects_list" -> {
                    val projects = projectService.list(currentUser).take(15)
                    buildJsonObject {
                        put("projects", buildJsonArray {
                            projects.forEach { p ->
                                add(buildJsonObject {
                                    put("id", p.id)
                                    put("number", p.number)
                                    put("name", p.name)
                                    put("status", p.status.name)
                                    p.customer?.let { put("customer", it) }
                                })
                            }
                        })
                    }.toString() to null
                }
                "wms_stock" -> {
                    val q = args["query"]?.jsonPrimitive?.content?.trim()?.lowercase().orEmpty()
                    val nomenclature = wmsService.listNomenclature(currentUser)
                        .filter { !it.archived }
                        .filter { q.isEmpty() || it.name.lowercase().contains(q) || it.code.lowercase().contains(q) }
                        .take(10)
                    val stockByNom = wmsService.getStock(warehouseId = null, nomenclatureId = null, currentUser = currentUser)
                        .groupBy { it.nomenclatureId }
                    buildJsonObject {
                        put("items", buildJsonArray {
                            nomenclature.forEach { nom ->
                                val balances = stockByNom[nom.id].orEmpty()
                                add(buildJsonObject {
                                    put("code", nom.code)
                                    put("name", nom.name)
                                    put("unit", nom.unit)
                                    put("balances", buildJsonArray {
                                        balances.take(5).forEach { b ->
                                            add(buildJsonObject {
                                                put("cell", b.locationCode)
                                                put("physicalQty", b.physicalQty)
                                                put("reservedQty", b.reservedQty)
                                                put("availableQty", b.availableQty)
                                            })
                                        }
                                    })
                                })
                            }
                        })
                    }.toString() to null
                }
                "wms_low_stock" -> {
                    val low = wmsService.listLowStock(currentUser).take(15)
                    buildJsonObject {
                        put("lowStock", buildJsonArray {
                            low.forEach { item ->
                                add(buildJsonObject {
                                    put("code", item.code)
                                    put("name", item.name)
                                    put("availableQty", item.availableQty)
                                    put("minStock", item.minStock)
                                })
                            }
                        })
                    }.toString() to null
                }
                "check_supplier" -> {
                    val inn = args["inn"]?.jsonPrimitive?.content?.trim()
                    val sName = args["name"]?.jsonPrimitive?.content?.trim()
                    val match = findSupplierMatch(inn, sName, currentUser)
                    if (match != null) {
                        buildJsonObject {
                            put("found", true)
                            put("id", match.id)
                            put("name", match.name)
                            match.inn?.let { put("inn", it) }
                            match.kpp?.let { put("kpp", it) }
                        }.toString() to null
                    } else {
                        """{"found":false}""" to null
                    }
                }
                "demands_list" -> {
                    val demands = demandService.list(currentUser).take(10)
                    buildJsonObject {
                        put("demands", buildJsonArray {
                            demands.forEach { d ->
                                add(buildJsonObject {
                                    put("number", d.number)
                                    put("status", d.status.name)
                                    put("sourceType", d.sourceType.name)
                                    d.requiredDate?.let { put("requiredDate", it) }
                                })
                            }
                        })
                    }.toString() to null
                }
                "purchase_orders" -> {
                    val orders = purchaseOrderService.listOrders(null, null, null, currentUser).take(10)
                    buildJsonObject {
                        put("orders", buildJsonArray {
                            orders.forEach { o ->
                                add(buildJsonObject {
                                    put("number", o.number)
                                    o.supplierName?.let { put("supplier", it) }
                                    put("status", o.status.name)
                                })
                            }
                        })
                    }.toString() to null
                }
                "production_orders" -> {
                    val orders = productionService.list(null, null, null, currentUser).take(10)
                    buildJsonObject {
                        put("orders", buildJsonArray {
                            orders.forEach { o ->
                                add(buildJsonObject {
                                    put("number", o.number)
                                    put("status", o.status.name)
                                    put("plannedQuantity", o.plannedQuantity)
                                    put("actualQuantity", o.actualQuantity)
                                })
                            }
                        })
                    }.toString() to null
                }
                "prepare_supply_draft" -> buildSupplyDraft(args, currentUser)
                "prepare_task_draft" -> buildTaskDraft(args)
                "prepare_project_draft" -> buildProjectDraft(args)
                "prepare_wms_action_draft" -> buildWmsActionDraft(args, currentUser)
                "bom_models" -> {
                    val svc = bomService ?: return """{"error":"Сервис BOM недоступен"}""" to null
                    val modelId = args["modelId"]?.jsonPrimitive?.content?.toLongOrNull()
                    if (modelId != null) {
                        val revs = svc.listRevisions(modelId, currentUser).take(20)
                        buildJsonObject {
                            put("modelId", modelId)
                            put("revisions", buildJsonArray {
                                revs.forEach { r ->
                                    add(buildJsonObject {
                                        put("id", r.id)
                                        put("revisionNumber", r.revisionNumber)
                                        put("status", r.status.name)
                                    })
                                }
                            })
                        }.toString() to null
                    } else {
                        val models = svc.listProductModels(currentUser).take(20)
                        buildJsonObject {
                            put("models", buildJsonArray {
                                models.forEach { m ->
                                    add(buildJsonObject {
                                        put("id", m.id)
                                        put("code", m.code)
                                        put("name", m.name)
                                        put("status", m.status.name)
                                    })
                                }
                            })
                        }.toString() to null
                    }
                }
                "bom_where_used" -> {
                    val svc = bomService ?: return """{"error":"Сервис BOM недоступен"}""" to null
                    val nomId = args["nomenclatureId"]?.jsonPrimitive?.content?.toLongOrNull()
                        ?: return """{"error":"Укажите nomenclatureId"}""" to null
                    val used = svc.whereUsed(nomId, currentUser).take(20)
                    buildJsonObject {
                        put("nomenclatureId", nomId)
                        put("items", buildJsonArray {
                            used.forEach { u ->
                                add(buildJsonObject {
                                    put("modelCode", u.modelCode)
                                    put("revisionNumber", u.revisionNumber)
                                    put("quantity", u.quantity)
                                    put("unit", u.unit)
                                })
                            }
                        })
                    }.toString() to null
                }
                "wms_receipts" -> {
                    val svc = receiptService ?: return """{"error":"Сервис приёмок недоступен"}""" to null
                    val limit = args["limit"]?.jsonPrimitive?.content?.toIntOrNull()?.coerceIn(1, 30) ?: 15
                    val items = svc.listReceipts(null, null, null, currentUser).take(limit)
                    buildJsonObject {
                        put("count", items.size)
                        put("receipts", buildJsonArray {
                            items.forEach { r ->
                                add(buildJsonObject {
                                    put("id", r.id)
                                    put("number", r.number)
                                    put("status", r.status.name)
                                    put("sourceType", r.sourceType.name)
                                    r.sourceDocumentNo?.let { put("sourceDocumentNo", it) }
                                    put("linesCount", r.lines.size)
                                })
                            }
                        })
                    }.toString() to null
                }
                "wms_issues" -> {
                    val svc = wmsIssueService ?: return """{"error":"Сервис выдач недоступен"}""" to null
                    val limit = args["limit"]?.jsonPrimitive?.content?.toIntOrNull()?.coerceIn(1, 30) ?: 15
                    val items = svc.listIssues(null, null, currentUser).take(limit)
                    buildJsonObject {
                        put("count", items.size)
                        put("issues", buildJsonArray {
                            items.forEach { i ->
                                add(buildJsonObject {
                                    put("id", i.id)
                                    put("number", i.number)
                                    put("status", i.status.name)
                                    put("linesCount", i.lines.size)
                                })
                            }
                        })
                    }.toString() to null
                }
                "wms_transfers" -> {
                    val svc = wmsTransferService ?: return """{"error":"Сервис перемещений недоступен"}""" to null
                    val limit = args["limit"]?.jsonPrimitive?.content?.toIntOrNull()?.coerceIn(1, 30) ?: 15
                    val items = svc.list(null, null, null, currentUser).take(limit)
                    buildJsonObject {
                        put("count", items.size)
                        put("transfers", buildJsonArray {
                            items.forEach { t ->
                                add(buildJsonObject {
                                    put("id", t.id)
                                    put("number", t.number)
                                    put("status", t.status.name)
                                })
                            }
                        })
                    }.toString() to null
                }
                "documents_list" -> {
                    val svc = documentService ?: return """{"error":"Сервис документов недоступен"}""" to null
                    val q = args["query"]?.jsonPrimitive?.content?.trim()?.lowercase().orEmpty()
                    val docs = svc.list(currentUser)
                        .filter { q.isEmpty() || it.name.lowercase().contains(q) || it.number.lowercase().contains(q) }
                        .take(20)
                    buildJsonObject {
                        put("count", docs.size)
                        put("documents", buildJsonArray {
                            docs.forEach { d ->
                                add(buildJsonObject {
                                    put("id", d.id)
                                    put("number", d.number)
                                    put("title", d.name)
                                    put("type", d.docType.name)
                                    put("status", d.status.name)
                                })
                            }
                        })
                    }.toString() to null
                }
                "approval_templates" -> {
                    val svc = approvalService ?: return """{"error":"Сервис согласований недоступен"}""" to null
                    val t = args["targetType"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    val tpls = svc.listTemplates(t, currentUser).take(20)
                    buildJsonObject {
                        put("count", tpls.size)
                        put("templates", buildJsonArray {
                            tpls.forEach { tpl ->
                                add(buildJsonObject {
                                    put("id", tpl.id)
                                    put("code", tpl.code)
                                    put("name", tpl.name)
                                    put("targetType", tpl.targetType)
                                })
                            }
                        })
                    }.toString() to null
                }
                "supplier_claims" -> {
                    val svc = supplierClaimService ?: return """{"error":"Сервис рекламаций недоступен"}""" to null
                    val claims = svc.list(null, null, null, currentUser).take(20)
                    buildJsonObject {
                        put("count", claims.size)
                        put("claims", buildJsonArray {
                            claims.forEach { c ->
                                add(buildJsonObject {
                                    put("id", c.id)
                                    put("number", c.number)
                                    put("status", c.status.name)
                                    put("supplierName", c.supplierName)
                                })
                            }
                        })
                    }.toString() to null
                }
                "supplier_invoices" -> {
                    val svc = supplierInvoiceService ?: return """{"error":"Сервис счетов недоступен"}""" to null
                    val invs = svc.list(null, null, null, currentUser).take(20)
                    buildJsonObject {
                        put("count", invs.size)
                        put("invoices", buildJsonArray {
                            invs.forEach { inv ->
                                add(buildJsonObject {
                                    put("id", inv.id)
                                    put("number", inv.number)
                                    put("status", inv.status.name)
                                })
                            }
                        })
                    }.toString() to null
                }
                "audit_log" -> {
                    val svc = auditService ?: return """{"error":"Сервис аудита недоступен"}""" to null
                    val entityType = args["entityType"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    val action = args["action"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    val logs = svc.list(entityType, action, null, 25, 0, currentUser)
                    buildJsonObject {
                        put("count", logs.size)
                        put("entries", buildJsonArray {
                            logs.forEach { e ->
                                add(buildJsonObject {
                                    put("action", e.action)
                                    put("entityType", e.entityType)
                                    put("entityId", e.entityId)
                                    e.userName?.let { put("userName", it) }
                                    put("createdAt", e.createdAt)
                                })
                            }
                        })
                    }.toString() to null
                }
                "prepare_receipt_draft" -> buildReceiptDraft(args, currentUser)
                "prepare_issue_draft" -> buildIssueDraft(args, currentUser)
                "prepare_transfer_draft" -> buildTransferDraft(args, currentUser)
                "prepare_supplier_claim_draft" -> buildSupplierClaimDraft(args, currentUser)
                "prepare_document_draft" -> buildDocumentDraft(args)
                "prepare_production_order_draft" -> buildProductionOrderDraft(args)
                "prepare_approval_decision_draft" -> buildApprovalDecisionDraft(args)
                else -> """{"error":"Неизвестный инструмент: $name"}""" to null
            }
        } catch (e: ForbiddenException) {
            """{"error":"Недостаточно прав для этого запроса"}""" to null
        } catch (e: Exception) {
            """{"error":"Ошибка выполнения инструмента: ${e.message ?: "неизвестная ошибка"}"}""" to null
        }
    }

    private fun buildTaskDraft(args: JsonObject): Pair<String, AssistantDraftDto> {
        val title = args["title"]?.jsonPrimitive?.content?.trim()?.ifEmpty { null } ?: "Новая задача"
        val params = buildMap {
            put("title", title)
            args["description"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("description", it) }
            args["projectId"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("projectId", it) }
            args["dueDate"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("dueDate", it) }
            args["priority"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("priority", it) }
        }
        val draft = AssistantDraftDto(
            draftId = UUID.randomUUID().toString().take(8),
            title = "Новая задача",
            summary = title,
            createDemand = false,
            actions = listOf(
                AssistantActionDto(
                    kind = AssistantActionKind.CREATE_TASK,
                    label = "Создать задачу: $title",
                    params = params
                )
            )
        )
        return """{"status":"draft_ready","draftId":"${draft.draftId}"}""" to draft
    }

    private fun buildProjectDraft(args: JsonObject): Pair<String, AssistantDraftDto> {
        val name = args["name"]?.jsonPrimitive?.content?.trim()?.ifEmpty { null } ?: "Новый проект"
        val params = buildMap {
            put("name", name)
            args["projectType"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("projectType", it) }
            args["customer"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("customer", it) }
            args["description"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("description", it) }
            args["priority"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("priority", it) }
        }
        val draft = AssistantDraftDto(
            draftId = UUID.randomUUID().toString().take(8),
            title = "Новый проект",
            summary = name,
            createDemand = false,
            actions = listOf(
                AssistantActionDto(
                    kind = AssistantActionKind.CREATE_PROJECT,
                    label = "Создать проект: $name",
                    params = params
                )
            )
        )
        return """{"status":"draft_ready","draftId":"${draft.draftId}"}""" to draft
    }

    private fun buildWmsActionDraft(args: JsonObject, currentUser: CurrentUser): Pair<String, AssistantDraftDto?> {
        val kindStr = args["actionKind"]?.jsonPrimitive?.content?.trim()?.uppercase().orEmpty()
        val kind = runCatching { AssistantActionKind.valueOf(kindStr) }.getOrNull()
            ?: return """{"error":"Неизвестный тип складского действия: $kindStr"}""" to null

        val params = mutableMapOf<String, String>()
        args["code"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { params["code"] = it }
        args["name"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { params["name"] = it }
        args["quantity"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { params["quantity"] = normalizeQty(it) }
        args["projectId"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { params["projectId"] = it }
        args["note"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { params["note"] = it }

        if (kind == AssistantActionKind.CREATE_LOCATION) {
            val whCode = args["warehouseCode"]?.jsonPrimitive?.content?.trim()
            val warehouses = wmsService.listWarehouses(currentUser)
            val wh = warehouses.firstOrNull { w ->
                whCode.isNullOrEmpty() || w.code.equals(whCode, ignoreCase = true) || w.name.contains(whCode, ignoreCase = true)
            }
            wh?.let { params["warehouseId"] = it.id.toString() }
        }

        if (kind == AssistantActionKind.CREATE_RESERVATION) {
            val q = (params["code"] ?: params["name"]).orEmpty().lowercase()
            val nom = wmsService.listNomenclature(currentUser).firstOrNull {
                !it.archived && (it.code.lowercase() == q || it.name.lowercase().contains(q))
            }
            if (nom != null) {
                params["nomenclatureId"] = nom.id.toString()
                params["name"] = nom.name
                val bal = wmsService.getStock(null, nom.id, currentUser).firstOrNull {
                    (it.availableQty.toDoubleOrNull() ?: 0.0) > 0.0
                }
                if (bal != null) {
                    params["warehouseId"] = bal.warehouseId.toString()
                    params["locationId"] = bal.locationId.toString()
                    params["cell"] = bal.locationCode
                }
            }
        }

        val label = when (kind) {
            AssistantActionKind.CREATE_WAREHOUSE -> "Создать склад ${params["code"].orEmpty()} ${params["name"].orEmpty()}".trim()
            AssistantActionKind.CREATE_LOCATION -> "Создать ячейку ${params["code"].orEmpty()}".trim()
            AssistantActionKind.CREATE_RESERVATION -> "Зарезервировать ${params["name"] ?: params["code"] ?: "материал"} (${params["quantity"] ?: "1"} шт.)"
            else -> kind.name
        }

        val draft = AssistantDraftDto(
            draftId = UUID.randomUUID().toString().take(8),
            title = "Складская операция",
            summary = label,
            createDemand = false,
            actions = listOf(AssistantActionDto(kind = kind, label = label, params = params))
        )
        return """{"status":"draft_ready","draftId":"${draft.draftId}"}""" to draft
    }

    private fun buildReceiptDraft(args: JsonObject, currentUser: CurrentUser): Pair<String, AssistantDraftDto?> {
        val nomQuery = args["nomenclature"]?.jsonPrimitive?.content?.trim().orEmpty()
        val qty = normalizeQty(args["quantity"]?.jsonPrimitive?.content ?: "1")
        val nom = wmsService.listNomenclature(currentUser).firstOrNull {
            !it.archived && (it.code.equals(nomQuery, ignoreCase = true) || it.name.contains(nomQuery, ignoreCase = true))
        } ?: return """{"error":"Номенклатура '$nomQuery' не найдена в WMS"}""" to null

        val whCode = args["warehouseCode"]?.jsonPrimitive?.content?.trim()
        val warehouses = wmsService.listWarehouses(currentUser)
        val wh = warehouses.firstOrNull { w ->
            whCode.isNullOrEmpty() || w.code.equals(whCode, ignoreCase = true) || w.name.contains(whCode, ignoreCase = true)
        } ?: return """{"error":"Не найден подходящий склад для приёмки"}""" to null

        val locCode = args["locationCode"]?.jsonPrimitive?.content?.trim()
        val locations = wmsService.listLocations(wh.id, currentUser)
        val loc = locations.firstOrNull { l ->
            !locCode.isNullOrEmpty() && (l.code.equals(locCode, ignoreCase = true) || l.name.contains(locCode, ignoreCase = true))
        } ?: locations.firstOrNull() ?: return """{"error":"На складе ${wh.code} нет ячеек хранения"}""" to null

        val sourceDocNo = args["sourceDocumentNo"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
        val params = buildMap {
            put("nomenclatureId", nom.id.toString())
            put("nomenclatureName", nom.name)
            put("quantity", qty)
            put("warehouseId", wh.id.toString())
            put("locationId", loc.id.toString())
            put("sourceType", args["sourceType"]?.jsonPrimitive?.content?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: "INVOICE")
            sourceDocNo?.let { put("sourceDocumentNo", it) }
            args["sourceDocumentDate"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("sourceDocumentDate", it) }
            args["purchaseOrderId"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("purchaseOrderId", it) }
            args["note"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("note", it) }
        }
        val docSuffix = sourceDocNo?.let { " по док. №$it" }.orEmpty()
        val label = "Создать приёмку: ${nom.name} ($qty ${nom.unit}) → ${wh.code}/${loc.code}$docSuffix"
        val draft = AssistantDraftDto(
            draftId = UUID.randomUUID().toString().take(8),
            title = "Черновик приёмки на склад",
            summary = label,
            createDemand = false,
            actions = listOf(AssistantActionDto(kind = AssistantActionKind.CREATE_RECEIPT, label = label, params = params))
        )
        return """{"status":"draft_ready","draftId":"${draft.draftId}"}""" to draft
    }

    private fun buildIssueDraft(args: JsonObject, currentUser: CurrentUser): Pair<String, AssistantDraftDto?> {
        val nomQuery = args["nomenclature"]?.jsonPrimitive?.content?.trim().orEmpty()
        val qty = normalizeQty(args["quantity"]?.jsonPrimitive?.content ?: "1")
        val nom = wmsService.listNomenclature(currentUser).firstOrNull {
            !it.archived && (it.code.equals(nomQuery, ignoreCase = true) || it.name.contains(nomQuery, ignoreCase = true))
        } ?: return """{"error":"Номенклатура '$nomQuery' не найдена в WMS"}""" to null

        val whCode = args["warehouseCode"]?.jsonPrimitive?.content?.trim()
        val warehouses = wmsService.listWarehouses(currentUser)
        val wh = warehouses.firstOrNull { w ->
            whCode.isNullOrEmpty() || w.code.equals(whCode, ignoreCase = true) || w.name.contains(whCode, ignoreCase = true)
        } ?: return """{"error":"Не найден склад для выдачи"}""" to null

        val params = buildMap {
            put("nomenclatureId", nom.id.toString())
            put("quantity", qty)
            put("warehouseId", wh.id.toString())
            args["projectId"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("projectId", it) }
            args["taskId"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("taskId", it) }
            args["note"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("note", it) }
        }
        val label = "Выдать со склада ${wh.code}: ${nom.name} ($qty ${nom.unit})"
        val draft = AssistantDraftDto(
            draftId = UUID.randomUUID().toString().take(8),
            title = "Черновик выдачи со склада",
            summary = label,
            createDemand = false,
            actions = listOf(AssistantActionDto(kind = AssistantActionKind.CREATE_ISSUE, label = label, params = params))
        )
        return """{"status":"draft_ready","draftId":"${draft.draftId}"}""" to draft
    }

    private fun buildTransferDraft(args: JsonObject, currentUser: CurrentUser): Pair<String, AssistantDraftDto?> {
        val nomQuery = args["nomenclature"]?.jsonPrimitive?.content?.trim().orEmpty()
        val qty = normalizeQty(args["quantity"]?.jsonPrimitive?.content ?: "1")
        val nom = wmsService.listNomenclature(currentUser).firstOrNull {
            !it.archived && (it.code.equals(nomQuery, ignoreCase = true) || it.name.contains(nomQuery, ignoreCase = true))
        } ?: return """{"error":"Номенклатура '$nomQuery' не найдена в WMS"}""" to null

        val fromCode = args["fromLocationCode"]?.jsonPrimitive?.content?.trim()
        val toCode = args["toLocationCode"]?.jsonPrimitive?.content?.trim().orEmpty()
        val stock = wmsService.getStock(null, nom.id, currentUser)
        val fromBal = stock.firstOrNull { b ->
            val avail = b.availableQty.toDoubleOrNull() ?: 0.0
            avail > 0.0 && (fromCode.isNullOrEmpty() || b.locationCode.equals(fromCode, ignoreCase = true))
        } ?: return """{"error":"Не найден доступный остаток для перемещения"}""" to null

        val toWhCode = args["toWarehouseCode"]?.jsonPrimitive?.content?.trim()
        val warehouses = wmsService.listWarehouses(currentUser)
        val toWh = warehouses.firstOrNull { w ->
            if (toWhCode.isNullOrEmpty()) w.id == fromBal.warehouseId
            else w.code.equals(toWhCode, ignoreCase = true) || w.name.contains(toWhCode, ignoreCase = true)
        } ?: return """{"error":"Не найден склад-получатель"}""" to null

        val toLoc = wmsService.listLocations(toWh.id, currentUser).firstOrNull {
            it.code.equals(toCode, ignoreCase = true) || it.name.contains(toCode, ignoreCase = true)
        } ?: return """{"error":"Не найдена ячейка-получатель '$toCode'"}""" to null

        val params = buildMap {
            put("nomenclatureId", nom.id.toString())
            put("quantity", qty)
            put("fromWarehouseId", fromBal.warehouseId.toString())
            put("fromLocationId", fromBal.locationId.toString())
            put("toWarehouseId", toWh.id.toString())
            put("toLocationId", toLoc.id.toString())
            args["note"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("note", it) }
        }
        val label = "Переместить ${nom.name} ($qty ${nom.unit}): ${fromBal.locationCode} → ${toLoc.code}"
        val draft = AssistantDraftDto(
            draftId = UUID.randomUUID().toString().take(8),
            title = "Черновик перемещения",
            summary = label,
            createDemand = false,
            actions = listOf(AssistantActionDto(kind = AssistantActionKind.CREATE_TRANSFER, label = label, params = params))
        )
        return """{"status":"draft_ready","draftId":"${draft.draftId}"}""" to draft
    }

    private fun buildSupplierClaimDraft(args: JsonObject, currentUser: CurrentUser): Pair<String, AssistantDraftDto?> {
        val supQuery = args["supplier"]?.jsonPrimitive?.content?.trim().orEmpty()
        val supplier = findSupplierMatch(supQuery, supQuery, currentUser)
            ?: return """{"error":"Поставщик '$supQuery' не найден"}""" to null
        val description = args["description"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
            ?: return """{"error":"Не указано описание претензии"}""" to null
        val claimType = args["claimType"]?.jsonPrimitive?.content?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: "OTHER"
        val params = buildMap {
            put("supplierId", supplier.id.toString())
            put("claimType", claimType)
            put("description", description)
            args["claimAmount"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("claimAmount", it) }
            args["purchaseOrderId"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("purchaseOrderId", it) }
            args["receiptId"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("receiptId", it) }
        }
        val label = "Претензия поставщику ${supplier.name}: $claimType"
        val draft = AssistantDraftDto(
            draftId = UUID.randomUUID().toString().take(8),
            title = "Черновик претензии поставщику",
            summary = description,
            createDemand = false,
            actions = listOf(AssistantActionDto(kind = AssistantActionKind.CREATE_SUPPLIER_CLAIM, label = label, params = params))
        )
        return """{"status":"draft_ready","draftId":"${draft.draftId}"}""" to draft
    }

    private fun buildDocumentDraft(args: JsonObject): Pair<String, AssistantDraftDto?> {
        val name = args["name"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
            ?: return """{"error":"Не указано название документа"}""" to null
        val docType = args["docType"]?.jsonPrimitive?.content?.trim()?.uppercase()?.takeIf { it.isNotEmpty() } ?: "OTHER"
        val params = buildMap {
            put("name", name)
            put("docType", docType)
            args["description"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }?.let { put("description", it) }
        }
        val label = "Создать документ ($docType): $name"
        val draft = AssistantDraftDto(
            draftId = UUID.randomUUID().toString().take(8),
            title = "Черновик документа DMS",
            summary = label,
            createDemand = false,
            actions = listOf(AssistantActionDto(kind = AssistantActionKind.CREATE_DOCUMENT, label = label, params = params))
        )
        return """{"status":"draft_ready","draftId":"${draft.draftId}"}""" to draft
    }

    private fun buildProductionOrderDraft(args: JsonObject): Pair<String, AssistantDraftDto?> {
        val projectId = args["projectId"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
            ?: return """{"error":"Не указан projectId"}""" to null
        val modelId = args["productModelId"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
            ?: return """{"error":"Не указан productModelId"}""" to null
        val bomRevId = args["bomRevisionId"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
            ?: return """{"error":"Не указан bomRevisionId"}""" to null
        val qty = args["quantity"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() } ?: "1"
        val params = buildMap {
            put("projectId", projectId)
            put("productModelId", modelId)
            put("bomRevisionId", bomRevId)
            put("quantity", qty)
            args["priority"]?.jsonPrimitive?.content?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }?.let { put("priority", it) }
        }
        val label = "Создать производственный заказ (проект #$projectId, модель #$modelId, $qty шт.)"
        val draft = AssistantDraftDto(
            draftId = UUID.randomUUID().toString().take(8),
            title = "Черновик производственного заказа",
            summary = label,
            createDemand = false,
            actions = listOf(AssistantActionDto(kind = AssistantActionKind.CREATE_PRODUCTION_ORDER, label = label, params = params))
        )
        return """{"status":"draft_ready","draftId":"${draft.draftId}"}""" to draft
    }

    private fun buildApprovalDecisionDraft(args: JsonObject): Pair<String, AssistantDraftDto?> {
        val routeId = args["routeId"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
            ?: return """{"error":"Не указан routeId"}""" to null
        val decision = args["decision"]?.jsonPrimitive?.content?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
            ?: return """{"error":"Не указано decision (APPROVE / REJECT / RETURN)"}""" to null
        val comment = args["comment"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
        val params = buildMap {
            put("routeId", routeId)
            put("decision", decision)
            comment?.let { put("comment", it) }
        }
        val label = "Согласование #$routeId: $decision${comment?.let { " ($it)" }.orEmpty()}"
        val draft = AssistantDraftDto(
            draftId = UUID.randomUUID().toString().take(8),
            title = "Черновик решения по согласованию",
            summary = label,
            createDemand = false,
            actions = listOf(AssistantActionDto(kind = AssistantActionKind.APPROVAL_DECISION, label = label, params = params))
        )
        return """{"status":"draft_ready","draftId":"${draft.draftId}"}""" to draft
    }

    private fun buildSupplyDraft(
        args: JsonObject,
        currentUser: CurrentUser
    ): Pair<String, AssistantDraftDto> {
        val title = args["title"]?.jsonPrimitive?.content?.trim()?.ifEmpty { null }
            ?: "Черновик поступления / потребности"
        val invoiceNumber = args["invoiceNumber"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
        val invoiceDate = args["invoiceDate"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
        val supplierName = args["supplierName"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
        val supplierInn = args["supplierInn"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
        val supplierKpp = args["supplierKpp"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }
        val createDemand = args["createDemand"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: true

        val supplierDto = if (supplierName != null) {
            val matched = if (currentUser.hasPermission("suppliers", "read")) {
                findSupplierMatch(supplierInn, supplierName, currentUser)
            } else null
            AssistantDraftSupplierDto(
                name = supplierName,
                inn = supplierInn,
                kpp = supplierKpp,
                existingSupplierId = matched?.id,
                createIfMissing = currentUser.hasPermission("suppliers", "create")
            )
        } else null

        val itemsArray: JsonArray = when (val el = args["items"]) {
            is JsonArray -> el
            is JsonPrimitive -> runCatching { json.parseToJsonElement(el.content).jsonArray }.getOrElse { JsonArray(emptyList()) }
            else -> JsonArray(emptyList())
        }

        val allNomenclature = if (currentUser.hasPermission("wms", "read")) {
            wmsService.listNomenclature(currentUser).filter { !it.archived }
        } else emptyList()
        val stockByNom = if (currentUser.hasPermission("wms", "read")) {
            wmsService.getStock(null, null, currentUser).groupBy { it.nomenclatureId }
        } else emptyMap()

        val draftLines = itemsArray.mapNotNull { itemEl ->
            val obj = itemEl as? JsonObject ?: return@mapNotNull null
            val itemName = obj["name"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (itemName.isEmpty()) return@mapNotNull null
            val itemCode = obj["code"]?.jsonPrimitive?.content?.trim().orEmpty()
            val itemUnit = obj["unit"]?.jsonPrimitive?.content?.trim()?.ifEmpty { null } ?: "шт"
            val itemQty = normalizeQty(obj["quantity"]?.jsonPrimitive?.content ?: "1")
            val itemPrice = obj["unitPrice"]?.jsonPrimitive?.content?.trim()?.takeIf { it.isNotEmpty() }

            val matchedNom = allNomenclature.firstOrNull { nom ->
                (itemCode.isNotEmpty() && nom.code.equals(itemCode, ignoreCase = true)) ||
                    nom.name.equals(itemName, ignoreCase = true)
            }
            val stockTotal = matchedNom?.let { nom ->
                stockByNom[nom.id]?.sumOf { it.availableQty.toDoubleOrNull() ?: 0.0 }
            }?.let { qty -> if (qty % 1.0 == 0.0) qty.toInt().toString() else qty.toString() }

            AssistantDraftLineDto(
                code = itemCode.ifEmpty { matchedNom?.code ?: "" },
                name = itemName,
                unit = itemUnit,
                quantity = itemQty,
                unitPrice = itemPrice,
                existingNomenclatureId = matchedNom?.id,
                inStockQty = stockTotal,
                createIfMissing = currentUser.hasPermission("wms", "create")
            )
        }

        val missingNomCount = draftLines.count { it.existingNomenclatureId == null }
        val summaryParts = buildList {
            supplierDto?.let {
                if (it.existingSupplierId != null) add("Поставщик найден в базе: ${it.name}")
                else add("Новый поставщик: ${it.name}")
            }
            add("Позиций: ${draftLines.size} (новых в справочнике: $missingNomCount)")
            if (createDemand && currentUser.hasPermission("demands", "create")) {
                add("Будет создана потребность в материалах")
            }
        }

        val draft = AssistantDraftDto(
            draftId = UUID.randomUUID().toString().take(8),
            title = title,
            summary = summaryParts.joinToString(" · "),
            invoiceNumber = invoiceNumber,
            invoiceDate = invoiceDate,
            supplier = supplierDto,
            lines = draftLines,
            createDemand = createDemand && currentUser.hasPermission("demands", "create"),
            demandNote = invoiceNumber?.let { "По счёту № $it" }
        )

        val resultJson = buildJsonObject {
            put("status", "draft_ready")
            put("draftId", draft.draftId)
            put("summary", draft.summary)
            put("newSupplier", supplierDto != null && supplierDto.existingSupplierId == null)
            put("newNomenclatureCount", missingNomCount)
            put("totalLines", draftLines.size)
        }.toString()

        return resultJson to draft
    }

    private fun findSupplierMatch(
        inn: String?,
        name: String?,
        currentUser: CurrentUser
    ) = try {
        val all = supplierService.listSuppliers(null, null, false, currentUser)
        val cleanInn = inn?.trim()?.takeIf { it.isNotEmpty() }
        val cleanName = name?.trim()?.takeIf { it.isNotEmpty() }
        all.firstOrNull { s ->
            (cleanInn != null && s.inn == cleanInn) ||
                (cleanName != null && (s.name.equals(cleanName, ignoreCase = true) ||
                    s.name.contains(cleanName, ignoreCase = true)))
        }
    } catch (_: Exception) {
        null
    }

    private fun normalizeQty(raw: String): String {
        val cleaned = raw.trim().replace(',', '.')
        val num = cleaned.toDoubleOrNull() ?: return "1"
        if (num <= 0.0) return "1"
        return if (num % 1.0 == 0.0) num.toInt().toString() else cleaned
    }

    private fun toolDef(
        name: String,
        description: String,
        props: Map<String, String>,
        required: List<String>
    ): LlmToolDefinition = LlmToolDefinition(
        name = name,
        description = description,
        parameters = buildJsonObject {
            put("type", "object")
            put("properties", buildJsonObject {
                props.forEach { (key, desc) ->
                    put(key, buildJsonObject {
                        put("type", "string")
                        put("description", desc)
                    })
                }
            })
            put("required", JsonArray(required.map { JsonPrimitive(it) }))
        }
    )
}
