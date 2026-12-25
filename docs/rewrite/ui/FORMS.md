# Модели форм, диалогов и состояния клиента

Снимок входных значений и состояния Compose. Значения по умолчанию приведены в синтаксисе источника. Состояние экрана и временные флаги не являются полями команды API. Для каждого поля формы проверить исходное значение, ввод, очистку, восстановление после ошибки и преобразование в соответствующий запрос. Для списков проверить пустую, одну и несколько строк, удаление средней строки и сохранение остальных идентификаторов. Ветви диалогов сверять по инициатору из [указателя](INDEX.md).

## [admin / AdminUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/admin/AdminUiState.kt#L10)

```kotlin
val users: List<UserDto> = emptyList(),
    val departments: List<DepartmentDto> = emptyList(),
    val roles: List<RoleDto> = emptyList(),
    val permissions: List<PermissionDto> = emptyList(),
    val auditLogs: List<AuditLogEntryDto> = emptyList(),
    val auditEntityTypeFilter: String = "",
    val auditActionFilter: String = "",
    val selectedTab: AdminTab = AdminTab.USERS,
    val selectedUserId: Long? = null,
    val selectedDepartmentId: Long? = null,
    val selectedRoleId: Long? = null,
    val isLoading: Boolean = false,
    val operationError: ApiError? = null,
    val successMessage: String? = null,
    val activeDialog: AdminDialog? = null,
    val createUserForm: CreateUserForm = CreateUserForm(),
    val editUserForm: EditUserForm = EditUserForm(),
    val resetPasswordForm: ResetPasswordForm = ResetPasswordForm(),
    val departmentForm: DepartmentForm = DepartmentForm(),
    val createRoleForm: CreateRoleForm = CreateRoleForm(),
    val permissionForm: PermissionForm = PermissionForm()
```

## [admin / AdminTab](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/admin/AdminUiState.kt#L34)

```kotlin
USERS("Пользователи"),
    DEPARTMENTS("Подразделения"),
    ROLES("Роли"),
    AUDIT("Журнал аудита"),
    ASSISTANT("Помощник ИИ")
```

## [admin / AdminDialog](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/admin/AdminUiState.kt#L42)

```kotlin
data object CreateUser : AdminDialog()
    data object EditUser : AdminDialog()
    data object ResetPassword : AdminDialog()
    data object CreateDepartment : AdminDialog()
    data object EditDepartment : AdminDialog()
    data object CreateRole : AdminDialog()
    data object AddPermission : AdminDialog()
```

## [admin / CreateUserForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/admin/AdminUiState.kt#L52)

```kotlin
val login: String = "",
    val password: String = "",
    val fullName: String = "",
    val email: String = "",
    val departmentId: Long? = null,
    val roleIds: Set<Long> = emptySet()
```

## [admin / EditUserForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/admin/AdminUiState.kt#L61)

```kotlin
val id: Long = 0,
    val version: Long = 0,
    val fullName: String = "",
    val email: String = "",
    val departmentId: Long? = null,
    val changeRoles: Boolean = false,
    val roleIds: Set<Long> = emptySet()
```

## [admin / ResetPasswordForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/admin/AdminUiState.kt#L71)

```kotlin
val userId: Long = 0,
    val version: Long = 0,
    val userName: String = "",
    val newPassword: String = "",
    val confirmPassword: String = ""
```

## [admin / DepartmentForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/admin/AdminUiState.kt#L79)

```kotlin
val id: Long? = null,
    val code: String = "",
    val name: String = "",
    val parentId: Long? = null,
    val headId: Long? = null
```

## [admin / CreateRoleForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/admin/AdminUiState.kt#L87)

```kotlin
val code: String = "",
    val name: String = "",
    val description: String = "",
    val permissions: List<PermissionForm> = emptyList()
```

## [admin / PermissionForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/admin/AdminUiState.kt#L94)

```kotlin
val resource: String = "",
    val action: String = "",
    val scope: String = ""
```

## [analytics / AnalyticsTab](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/analytics/AnalyticsScreen.kt#L66)

```kotlin
SUMMARY("Сводка и экспорт"),
    CALENDAR("Календарь сроков"),
    LOW_STOCK("Дефицит склада"),
    PROCUREMENT("План закупок"),
    CRM("Контрагенты"),
    APPROVALS("Мои согласования")
```

## [approvals / ApprovalUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/approvals/ApprovalUiState.kt#L7)

```kotlin
val routes: List<ApprovalRouteDto> = emptyList(),
    val selectedRoute: ApprovalRouteDto? = null,
    val templates: List<ApprovalTemplateDto> = emptyList(),
    val templatesLoaded: Boolean = false,
    val selectedTemplateId: Long? = null,
    val isLoading: Boolean = false,
    val isStarting: Boolean = false,
    val isSubmitting: Boolean = false,
    val isCancelling: Boolean = false,
    val error: ApiError? = null,
    val readDenied: Boolean = false,
    val decisionComment: String = "",
    val cancelReason: String = "",
    val cancelDialogOpen: Boolean = false
```

## [attachments / AttachmentsUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/attachments/AttachmentsViewModel.kt#L115)

```kotlin
val items: List<AttachmentDto> = emptyList(),
    val isLoading: Boolean = false,
    val isUploading: Boolean = false,
    val busyId: Long? = null,
    val error: ApiError? = null,
    val readDenied: Boolean = false,
    val writeDenied: Boolean = false
```

## [auth / AuthUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/auth/AuthUiState.kt#L6)

```kotlin
val currentUser: UserDto? = null,
    val permissions: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val error: ApiError? = null,
    val passwordChangeLoading: Boolean = false,
    val passwordChangeError: ApiError? = null,
    val passwordChangeSuccess: Boolean = false,
    /** В базе нет пользователей — показать создание первого администратора (UX-07). */
    val bootstrapRequired: Boolean = false,
```

## [bom / BomUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomUiState.kt#L17)

```kotlin
val models: List<ProductModelDto> = emptyList(),
    val selectedModel: ProductModelDto? = null,
    val revisions: List<BomRevisionSummaryDto> = emptyList(),
    val selectedRevision: BomRevisionDto? = null,
    val revisionLines: List<BomLineDto> = emptyList(),
    val explodeReport: BomExplodeReportDto? = null,
    val nomenclature: List<NomenclatureDto> = emptyList(),
    val warehouses: List<WarehouseDto> = emptyList(),
    val users: List<UserOptionDto> = emptyList(),
    val currentPage: BomPage = BomPage.MODELS,
    val isLoading: Boolean = false,
    val operationError: ApiError? = null,
    val activeDialog: BomDialog? = null,
    val createModelForm: CreateProductModelForm = CreateProductModelForm(),
    val editModelForm: CreateProductModelForm = CreateProductModelForm(),
    val createRevisionForm: CreateRevisionForm = CreateRevisionForm(),
    val copyRevisionForm: CopyRevisionForm = CopyRevisionForm(),
    val createLineForm: CreateLineForm = CreateLineForm(),
    val editLineForm: EditLineForm = EditLineForm(),
    val explodeForm: ExplodeForm = ExplodeForm(),
    val revisionDiff: BomRevisionDiffDto? = null,
    val diffTargetRevisionId: Long? = null,
    val whereUsedNomenclatureId: Long? = null,
    val whereUsedItems: List<BomWhereUsedItemDto> = emptyList()
```

## [bom / BomDialog](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomUiState.kt#L51)

```kotlin
data object CreateModel : BomDialog()
    data class EditModel(val model: ProductModelDto) : BomDialog()
    data object CreateRevision : BomDialog()
    data class CopyRevision(val revision: BomRevisionSummaryDto) : BomDialog()
    data object CreateLine : BomDialog()
    data class EditLine(val line: BomLineDto) : BomDialog()
    data object Explode : BomDialog()
    data object Diff : BomDialog()
    data object WhereUsed : BomDialog()
```

## [bom / CreateProductModelForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomUiState.kt#L64)

```kotlin
val code: String = "",
    val name: String = "",
    val description: String = "",
    val status: ProductModelStatus = ProductModelStatus.DEVELOPMENT,
    val designerId: Long? = null,
    val technologistId: Long? = null
```

## [bom / CreateRevisionForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomUiState.kt#L73)

```kotlin
val revisionNumber: String = "",
    val changeReason: String = ""
```

## [bom / CopyRevisionForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomUiState.kt#L78)

```kotlin
val revisionNumber: String = "",
    val reason: String = ""
```

## [bom / CreateLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomUiState.kt#L83)

```kotlin
val parentLineId: String = "",
    val parentNomenclatureId: Long? = null,
    val childNomenclatureId: Long? = null,
    val quantity: String = "",
    val unit: String = "",
    val position: String = "",
    val level: String = "1",
    val mandatory: Boolean = true,
    val substituteOfLineId: String = "",
    val consumptionRate: String = "",
    val lossPct: String = "0"
```

## [bom / EditLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomUiState.kt#L97)

```kotlin
val lineId: Long = 0,
    val quantity: String = "",
    val unit: String = "",
    val position: String = "",
    val level: String = "1",
    val mandatory: Boolean = true,
    val consumptionRate: String = "",
    val lossPct: String = "0"
```

## [bom / ExplodeForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomUiState.kt#L108)

```kotlin
val releaseQuantity: String = "1",
    val warehouseId: Long? = null
```

## [conversations / ConversationsUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/conversations/ConversationViewModel.kt#L2194)

```kotlin
val conversations: List<ConversationDto> = emptyList(),
    val items: List<ConversationListItemDto> = emptyList(),
    val nextCursor: String? = null,
    val hasMore: Boolean = false,
    val query: String = "",
    val kindFilter: ConversationKind? = null,
    val listFilter: ConversationListFilter = ConversationListFilter.ALL,
    val isLoadingMore: Boolean = false,
    val tasks: List<TaskDto> = emptyList(),
    val projects: List<ProjectDto> = emptyList(),
    val entries: List<ConversationDto> = emptyList(),
    val isLoading: Boolean = false,
    val error: ApiError? = null,
    val selectedConversation: ConversationDto? = null,
    val messages: ConversationMessagesUiState = ConversationMessagesUiState(),
    val userOptions: List<UserOptionDto> = emptyList(),
    val isLoadingUserOptions: Boolean = false,
    val userOptionsError: ApiError? = null,
    val isCreating: Boolean = false,
    val createdConversationKey: String? = null,
    val pendingDialogActions: Set<String> = emptySet(),
    val createError: ApiError? = null,
    val drafts: Map<String, String> = emptyMap(),
    val presenceByUser: Map<Long, org.example.project.dto.UserPresenceDto> = emptyMap(),
    val myPresence: org.example.project.dto.UserPresenceStatus = org.example.project.dto.UserPresenceStatus.ONLINE,
    val typingUsers: List<String> = emptyList(),
    val activeThreadRoot: ConversationMessageDto? = null,
    val threadMessages: List<ConversationMessageDto> = emptyList(),
    val threadLoading: Boolean = false,
    val threadError: ApiError? = null,
    val scheduledMessages: List<ConversationMessageDto> = emptyList(),
    val aiSummary: org.example.project.dto.ConversationAiSummaryDto? = null,
    val aiSummaryLoading: Boolean = false
```

## [conversations / ConversationMessagesUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/conversations/ConversationViewModel.kt#L2230)

```kotlin
val messages: List<ConversationMessageDto> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMoreNewer: Boolean = false,
    val isSending: Boolean = false,
    val error: ApiError? = null,
    val sendError: ApiError? = null,
    val draft: String = "",
    val pendingFiles: List<AttachmentFileData> = emptyList(),
    val replyToMessageId: Long? = null,
    val editingMessageId: Long? = null,
    val draftBeforeEditing: String? = null,
    val scrollPosition: Int = 0,
    val readCursors: Map<Long, Long> = emptyMap(),
    val isPinned: Boolean = false,
    val downloadingAttachmentId: Long? = null,
    val downloadError: ApiError? = null,
    val actionError: ApiError? = null,
    val attachmentPickerError: String? = null,
    val searchQuery: String = "",
    val searchResults: List<ConversationMessageDto> = emptyList(),
    val searchLoading: Boolean = false,
    val searchError: ApiError? = null,
    val scrollToMessageId: Long? = null,
    val highlightedMessageId: Long? = null,
    val firstUnreadMessageId: Long? = null,
    val viewingLatest: Boolean = true,
    val imagePreviews: Map<Long, ByteArray> = emptyMap(),
    val loadingImagePreviews: Set<Long> = emptySet()
```

## [demand / DemandUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandUiState.kt#L16)

```kotlin
val demands: List<DemandHeaderDto> = emptyList(),
    val selectedDemand: DemandDetailDto? = null,
    val projects: List<ProjectDto> = emptyList(),
    val models: List<ProductModelDto> = emptyList(),
    val revisions: List<BomRevisionSummaryDto> = emptyList(),
    val nomenclature: List<NomenclatureDto> = emptyList(),
    val suppliers: List<SupplierDto> = emptyList(),
    val offersCountByDemand: Map<Long, Int> = emptyMap(),
    val offersCountLoaded: Boolean = false,
    val stageFilter: DemandStageFilter = DemandStageFilter.ALL,
    val projectFilterId: Long? = null,
    val priorityFilter: DemandPriorityFilter = DemandPriorityFilter.ALL,
    val sortMode: DemandSortMode = DemandSortMode.NEWEST,
    val searchQuery: String = "",
    val currentPage: DemandPage = DemandPage.LIST,
    val isLoading: Boolean = false,
    val isActionRunning: Boolean = false,
    val operationError: ApiError? = null,
    val successMessage: String? = null,
    val activeDialog: DemandDialog? = null,
    val createDemandForm: CreateDemandForm = CreateDemandForm(),
    val createOfferForm: DemandCreateOfferForm = DemandCreateOfferForm(),
    val cancelReason: String = "",
    val paymentExpectedAt: String = "",
    val paymentNote: String = ""
```

## [demand / DemandStageFilter](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandUiState.kt#L44)

```kotlin
ALL("Все"),
    WAITING_OFFERS("Ждут предложений"),
    WAITING_SELECTION("Ждут выбора ведущего"),
    WAITING_PAYMENT("Ждут заказа"),
    IN_TRANSIT("В пути на склад"),
    CLOSED("На складе / Закрыты"),
    CANCELLED("Отменённые")
```

## [demand / DemandPriorityFilter](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandUiState.kt#L54)

```kotlin
ALL("Все приоритеты"),
    URGENT("Срочные / Крит."),
    AT_RISK("Горят / просрочены")
```

## [demand / DemandDialog](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandUiState.kt#L72)

```kotlin
data object CreateDemand : DemandDialog()
    data object CancelDemand : DemandDialog()
    data object CreateOffer : DemandDialog()
```

## [demand / CreateDemandForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandUiState.kt#L78)

```kotlin
val sourceType: DemandSourceType = DemandSourceType.MANUAL,
    val projectId: Long? = null,
    val useBomForProject: Boolean = false,
    val modelId: Long? = null,
    val revisionId: Long? = null,
    val releaseQuantity: String = "1",
    val stockpileNote: String = "",
    val requiredDate: String = "",
    val priority: DemandPriority = DemandPriority.NORMAL,
    val lines: List<CreateDemandLineForm> = listOf(CreateDemandLineForm(lineNo = 1))
```

## [demand / CreateDemandLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandUiState.kt#L91)

```kotlin
val lineNo: Int,
    val nomenclatureId: Long? = null,
    val quantity: String = "",
    val unit: String = ""
```

## [demand / DemandOfferLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandUiState.kt#L98)

```kotlin
val demandLineId: Long,
    val nomenclatureId: Long,
    val label: String,
    val unit: String,
    val deficit: String,
    val quantity: String,
    val unitPrice: String = "",
    val vatRate: String = "20",
    val included: Boolean = true
```

## [demand / DemandCreateOfferForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandUiState.kt#L110)

```kotlin
val demandId: Long? = null,
    val demandNumber: String = "",
    val supplierId: Long? = null,
    val deliveryDays: String = "",
    val paymentTerms: String = "",
    val validUntil: String = "",
    val note: String = "",
    val pendingInvoiceFile: AttachmentFileData? = null,
    val invoiceDocumentId: Long? = null,
    val invoiceFileName: String? = null,
    val invoiceNumber: String = "",
    val invoiceDate: String = "",
    val lines: List<DemandOfferLineForm> = emptyList()
```

## [documents / DocumentUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/documents/DocumentUiState.kt#L10)

```kotlin
val documents: List<DocumentDto> = emptyList(),
    val selectedDocument: DocumentDto? = null,
    val projects: List<ProjectDto> = emptyList(),
    val users: List<UserDto> = emptyList(),
    val currentPage: DocumentPage = DocumentPage.LIST,
    val isLoading: Boolean = false,
    val isUploading: Boolean = false,
    val busyVersionId: Long? = null,
    val operationError: ApiError? = null,
    val activeDialog: DocumentDialog? = null,
    val createForm: CreateDocumentForm = CreateDocumentForm(),
    val editForm: EditDocumentForm = EditDocumentForm(),
    val uploadChangeReason: String = "",
    val linkProjectId: Long? = null
```

## [documents / DocumentDialog](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/documents/DocumentUiState.kt#L32)

```kotlin
data object CreateDocument : DocumentDialog()
    data object EditDocument : DocumentDialog()
    data object UploadVersion : DocumentDialog()
```

## [documents / CreateDocumentForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/documents/DocumentUiState.kt#L38)

```kotlin
val name: String = "",
    val docType: DocumentType = DocumentType.OTHER,
    val description: String = "",
    val ownerId: Long? = null,
    val confidentiality: DocumentConfidentiality = DocumentConfidentiality.INTERNAL,
    val retentionUntil: String = "",
    val initialFile: org.example.project.data.AttachmentFileData? = null
```

## [documents / EditDocumentForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/documents/DocumentUiState.kt#L48)

```kotlin
val name: String = "",
    val description: String = "",
    val confidentiality: DocumentConfidentiality = DocumentConfidentiality.INTERNAL,
    val retentionUntil: String = ""
```

## [home / HomeTasksTab](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/home/HomeScreen.kt#L407)

```kotlin
OPEN("В работе"),
    OVERDUE("Просрочено"),
    REVIEW("На приёмке"),
    NOTIFICATIONS("Уведомления")
```

## [home / HomeDemandQuickFilter](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/home/HomeScreen.kt#L892)

```kotlin
ALL("Все в работе"),
    URGENT("Срочные / просрочены"),
    NEED_ACTION("Ждут выбора / заказа")
```

## [home / HomeUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/home/HomeUiState.kt#L19)

```kotlin
val allTasks: List<TaskDto> = emptyList(),
    val notifications: List<NotificationDto> = emptyList(),
    val actionQueue: List<HomeActionQueueItem> = emptyList(),
    val activeDemands: List<DemandHeaderDto> = emptyList(),
    val isLoadingTasks: Boolean = false,
    val isLoadingNotifications: Boolean = false,
    val operationError: ApiError? = null,
    val currentDate: String = currentIsoDate(),
    val assistantAvailable: Boolean = false,
    val assistantModel: String = "qwen3.5:9b",
    val assistantStatusReason: String? = null,
    val assistantConversations: List<AssistantConversationSummaryDto> = emptyList(),
    val assistantConversationId: Long? = null,
    val assistantMessages: List<AssistantMessageDto> = emptyList(),
    val assistantPendingFiles: List<AttachmentFileData> = emptyList(),
    val assistantInput: String = "",
    val assistantLoading: Boolean = false,
    val assistantError: String? = null
```

## [main / UserUiPreferences](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/main/UserPreferences.kt#L9)

```kotlin
val soundNotifications: Boolean = true,
    val mentionOnlyNotifications: Boolean = false,
    val sendMessageOnEnter: Boolean = true,
    val groupChatMessages: Boolean = true,
    val showOnlinePresence: Boolean = true,
    val autoOpenFirstChat: Boolean = true,
    val tasksMineOnlyByDefault: Boolean = false,
    val tasksOverdueFirst: Boolean = true,
    val compactTables: Boolean = false,
    val startDestination: String = "HOME",
    val fontScalePercent: Int = 100
```

## [notifications / NotificationUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/notifications/NotificationUiState.kt#L6)

```kotlin
val notifications: List<NotificationDto> = emptyList(),
    val nextAfter: Long? = null,
    val hasMore: Boolean = false,
    val isLoading: Boolean = false,
    val operationError: ApiError? = null
```

## [production / ProductionUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/production/ProductionUiState.kt#L17)

```kotlin
val orders: List<ProductionOrderDto> = emptyList(),
    val selectedOrder: ProductionOrderDto? = null,
    val instances: List<ProductInstanceDto> = emptyList(),
    val materials: List<ProductionOrderMaterialDto> = emptyList(),
    val engineeringChanges: List<EngineeringChangeImpactDto> = emptyList(),
    val nonconformities: List<NonconformityDto> = emptyList(),
    val selectedInstanceDetail: ProductInstanceDetailDto? = null,
    val isInstanceDetailLoading: Boolean = false,
    val instanceTestResult: String = "GOOD",
    val instanceTestDecision: String = "PENDING",
    val instanceTestNotes: String = "",
    val instanceRemarkDescription: String = "",
    val instanceRemarkSeverity: String = "MINOR",
    val instanceSoftwareName: String = "",
    val instanceSoftwareVersion: String = "",
    val instanceSoftwareBuild: String = "",
    val projects: List<ProjectDto> = emptyList(),
    val models: List<ProductModelDto> = emptyList(),
    val revisions: List<BomRevisionSummaryDto> = emptyList(),
    val users: List<UserDto> = emptyList(),
    val statusFilter: ProductionOrderStatus? = null,
    val projectFilter: Long? = null,
    val isLoading: Boolean = false,
    val isOrdersLoading: Boolean = false,
    val isActionRunning: Boolean = false,
    // Права на справочники BOM могут отсутствовать у производственного
    // пользователя — тогда форма создания заказа недоступна не «молча».
    val modelsAccessDenied: Boolean = false,
    val operationError: ApiError? = null,
    val successMessage: String? = null,
    val activeDialog: ProductionDialog? = null,
    val createForm: CreateProductionOrderForm = CreateProductionOrderForm(),
    val completeForm: CompleteProductionForm = CompleteProductionForm(),
    val cancelReason: String = "",
    val skipReason: String = "",
    val noteReason: String = "",
    val pendingStageSkipId: Long? = null,
    /** Номер ревизии BOM выбранного заказа («A», «B»): в заказе хранится только её ID. */
    val orderRevisionLabel: String? = null
```

## [production / ProductionDialog](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/production/ProductionUiState.kt#L59)

```kotlin
data object CreateOrder : ProductionDialog()
    data object CancelOrder : ProductionDialog()
    data object CompleteOrder : ProductionDialog()
    data object HoldOrder : ProductionDialog()
    data class SkipStage(val stageId: Long, val stageName: String) : ProductionDialog()
    data class InstanceDetail(val instanceId: Long) : ProductionDialog()
    data object CreateEngineeringChange : ProductionDialog()
    data object CreateNonconformity : ProductionDialog()
    /** Резерв материала заказа на складе. */
    data class AllocateMaterial(val materialId: Long) : ProductionDialog()
    /** Фактическое списание материала в производство (не больше зарезервированного). */
    data class ConsumeMaterial(val materialId: Long) : ProductionDialog()
```

## [production / CreateProductionOrderForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/production/ProductionUiState.kt#L74)

```kotlin
val projectId: Long? = null,
    val modelId: Long? = null,
    val revisionId: Long? = null,
    val plannedQuantity: String = "1",
    val plannedStartAt: String = "",
    val plannedEndAt: String = "",
    val responsibleId: Long? = null,
    val departmentId: Long? = null,
    val priority: String = "NORMAL",
    val stageTypes: List<ProductionStageType?> = listOf(ProductionStageType.ASSEMBLY)
```

## [production / CompleteProductionForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/production/ProductionUiState.kt#L87)

```kotlin
val actualQuantity: String = "",
    val serialNumbers: String = ""
```

## [projects / ProjectsUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectViewModel.kt#L1008)

```kotlin
val requestedContract: Long? = null,
    val projects: List<ProjectDto> = emptyList(),
    val users: List<UserDto> = emptyList(),
    val selectedProject: ProjectDto? = null,
    val supplyOverview: org.example.project.dto.ProjectSupplyOverviewDto? = null,
    val supplyLoading: Boolean = false,
    val supplyError: ApiError? = null,
    val isLoading: Boolean = false,
    val detailLoading: Boolean = false,
    val error: org.example.project.dto.ApiError? = null,
    val createError: org.example.project.dto.ApiError? = null,
    val openError: org.example.project.dto.ApiError? = null,
    val memberError: org.example.project.dto.ApiError? = null,
    val closeError: org.example.project.dto.ApiError? = null,
    val isClosing: Boolean = false,
    val createForm: ProjectCreateForm = ProjectCreateForm(),
    val openForm: OpenProjectForm = OpenProjectForm(),

    // Вкладки карточки (PRJ-13/PRJ-14)
    val selectedTab: ProjectTab = ProjectTab.OVERVIEW,
    val tabLoading: Boolean = false,
    val tabError: org.example.project.dto.ApiError? = null,
    val summary: ProjectSummaryDto? = null,
    val tasks: List<TaskDto> = emptyList(),
    val demands: List<DemandHeaderDto> = emptyList(),
    val documents: List<DocumentDto> = emptyList(),
    val history: List<ProjectHistoryEntryDto> = emptyList(),
    val taskStatusFilter: TaskStatus? = null,

    // План проекта (PRJ-08/09/10). Контрольные точки приходят вложенными в
    // этапы (GET /stages), поэтому отдельного списка здесь нет.
    val stages: List<ProjectStageDto> = emptyList(),
    val risks: List<ProjectRiskDto> = emptyList(),
    val planSummary: ProjectPlanSummaryDto? = null,
    val riskStatusFilter: ProjectRiskStatus? = null,
    val planError: ApiError? = null,
    val planBusy: Boolean = false,
    /** Вкладки, данные которых уже получены с сервера (включая пустые ответы). */
    val loadedTabs: Set<ProjectTab> = emptySet(),

    // Задачи проекта для вкладки TASKS карточки. Отдельный снимок нужен,
    // потому что state.tasks загружается вкладками плана и фильтруется
    // на сервере по taskStatusFilter.
    val projectTasks: List<TaskDto> = emptyList(),
    val projectTasksProjectId: Long? = null,
    val projectTasksLoading: Boolean = false,
    val projectTasksError: org.example.project.dto.ApiError? = null
```

## [projects / ProjectTab](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectViewModel.kt#L1062)

```kotlin
OVERVIEW("Обзор"),
    STAGES("Этапы"),
    TASKS("Задачи"),
    RISKS("Риски"),
    DEMANDS("Потребности"),
    DOCUMENTS("Документы"),
    HISTORY("История"),
    DISCUSSION("Обсуждение")
```

## [projects / ProjectCreateForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectViewModel.kt#L1073)

```kotlin
val name: String = "",
    val fullName: String = "",
    val description: String = "",
    val projectType: ProjectType? = null,
    val customer: String = "",
    val ownerId: Long? = null,
    val departmentId: Long? = null,
    val priority: ProjectPriority = ProjectPriority.NORMAL,
    val plannedStartAt: String = "",
    val plannedEndAt: String = ""
```

## [projects / OpenProjectForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectViewModel.kt#L1086)

```kotlin
val openingReason: String = "",
    val dates: PlanDates = PlanDates()
```

## [search / SearchUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/search/SearchViewModel.kt#L134)

```kotlin
val query: String = "",
    val groups: List<SearchGroupDto> = emptyList(),
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val error: ApiError? = null,
    val highlightedIndex: Int = 0
```

## [supplier / PurchaseOrderUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/PurchaseOrderUiState.kt#L16)

```kotlin
val orders: List<PurchaseOrderDto> = emptyList(),
    val selectedOrder: PurchaseOrderDto? = null,
    val history: List<PurchaseOrderHistoryDto> = emptyList(),
    val deliveries: List<PurchaseDeliveryDto> = emptyList(),
    /** Выбранные (SELECTED) предложения, из которых можно создать заказ. */
    val selectedOffers: List<SupplierOfferDto> = emptyList(),
    val users: List<org.example.project.dto.UserDto> = emptyList(),
    val statusFilter: PurchaseOrderStatus? = null,
    val isOrdersLoading: Boolean = false,
    val isOrderLoading: Boolean = false,
    val isActionRunning: Boolean = false,
    val operationError: ApiError? = null,
    val successMessage: String? = null,
    val activeTab: PurchaseOrderTab = PurchaseOrderTab.ORDERS,
    val activeDialog: PurchaseOrderDialog? = null,
    val createForm: CreatePurchaseOrderForm = CreatePurchaseOrderForm(),
    val editForm: EditPurchaseOrderForm? = null,
    val deliveryForm: CreateDeliveryForm? = null,
    val cancelForm: CancelOrderForm? = null
```

## [supplier / PurchaseOrderTab](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/PurchaseOrderUiState.kt#L38)

```kotlin
ORDERS("Заказы"),
    DELIVERIES("Поставки"),
    INVOICES("Счета")
```

## [supplier / PurchaseOrderDialog](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/PurchaseOrderUiState.kt#L44)

```kotlin
data object Create : PurchaseOrderDialog()
    data object Edit : PurchaseOrderDialog()
    data object RegisterDelivery : PurchaseOrderDialog()
    data class CancelOrder(val number: String) : PurchaseOrderDialog()
    data class CloseOrder(val number: String) : PurchaseOrderDialog()
    data class CancelDelivery(val id: Long, val number: String) : PurchaseOrderDialog()
```

## [supplier / CreatePurchaseOrderForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/PurchaseOrderUiState.kt#L53)

```kotlin
val offerId: Long? = null,
    val currency: String = "RUB",
    val deliveryAddress: String = "",
    val paymentTerms: String = "",
    val contractNo: String = "",
    val invoiceNo: String = "",
    val expectedAt: String = "",
    val note: String = "",
    val responsibleId: Long? = null,
    /** Количество по позициям: только уменьшение относительно предложения. */
    val lines: List<OrderLineForm> = emptyList(),
    /** Потребности, которые закрывает заказ; по умолчанию — потребность предложения. */
    val demandIds: List<Long> = emptyList()
```

## [supplier / OrderLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/PurchaseOrderUiState.kt#L69)

```kotlin
val offerLineId: Long,
    val label: String,
    val unit: String,
    val unitPrice: String,
    val offeredQuantity: String,
    val quantity: String
```

## [supplier / EditPurchaseOrderForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/PurchaseOrderUiState.kt#L78)

```kotlin
val id: Long,
    val version: Long,
    val deliveryAddress: String = "",
    val paymentTerms: String = "",
    val contractNo: String = "",
    val invoiceNo: String = "",
    val expectedAt: String = "",
    val note: String = "",
    val changeReason: String = "",
    val lines: List<OrderLineEditForm> = emptyList()
```

## [supplier / OrderLineEditForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/PurchaseOrderUiState.kt#L92)

```kotlin
val orderLineId: Long,
    val label: String,
    val unit: String,
    val orderedQuantity: String,
    val deliveredQuantity: String,
    val quantity: String
```

## [supplier / CreateDeliveryForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/PurchaseOrderUiState.kt#L101)

```kotlin
val deliveredAt: String,
    val deliveryNote: String = "",
    val sourceDocument: String = "",
    val note: String = "",
    val lines: List<DeliveryLineForm> = emptyList()
```

## [supplier / DeliveryLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/PurchaseOrderUiState.kt#L109)

```kotlin
val orderLineId: Long,
    val label: String,
    val unit: String,
    val remaining: String,
    val quantity: String
```

## [supplier / CancelOrderForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/PurchaseOrderUiState.kt#L117)

```kotlin
val reason: String = ""
```

## [supplier / SupplierInvoiceUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierInvoiceViewModel.kt#L45)

```kotlin
val invoices: List<SupplierInvoiceDto> = emptyList(),
    val selected: SupplierInvoiceDto? = null,
    val check: SupplierInvoiceCheckDto? = null,
    val history: List<SupplierInvoiceHistoryDto> = emptyList(),
    val warehouses: List<WarehouseDto> = emptyList(),
    val statusFilter: SupplierInvoiceStatus? = null,
    val isLoading: Boolean = false,
    val isBusy: Boolean = false,
    val error: ApiError? = null,
    val message: String? = null,
    val dialog: SupplierInvoiceDialog? = null,
    val form: InvoiceForm? = null,
    val acceptReason: String = "",
    val cancelReason: String = "",
    val receiptWarehouseId: Long? = null
```

## [supplier / SupplierInvoiceDialog](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierInvoiceViewModel.kt#L63)

```kotlin
data object Edit : SupplierInvoiceDialog()
    data object Confirm : SupplierInvoiceDialog()
    data object Cancel : SupplierInvoiceDialog()
    data object Receipt : SupplierInvoiceDialog()
```

## [supplier / InvoiceForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierInvoiceViewModel.kt#L71)

```kotlin
val invoiceId: Long? = null,
    val version: Long = 0,
    val supplierId: Long,
    val supplierName: String,
    val purchaseOrderId: Long?,
    val purchaseOrderNumber: String?,
    val currency: String = "RUB",
    /** Выбранный, но ещё не загруженный файл счёта. */
    val pendingFile: AttachmentFileData? = null,
    /** Документ DMS с уже загруженным файлом (после первой попытки сохранения или при правке). */
    val documentId: Long? = null,
    val documentFileName: String? = null,
    val number: String = "",
    val invoiceDate: String = currentIsoDate(),
    val validUntil: String = "",
    val supplierInn: String = "",
    val supplierKpp: String = "",
    val pricesIncludeVat: Boolean = false,
    val paymentTerms: String = "",
    val prepaymentPct: String = "",
    val leadTimeDays: String = "",
    val leadTimeWorking: Boolean = true,
    val deliveryTerms: String = "",
    val paymentPurpose: String = "",
    val supplierManager: String = "",
    val note: String = "",
    val netTotal: String = "",
    val vatTotal: String = "",
    val grossTotal: String = "",
    val lines: List<InvoiceLineForm> = emptyList()
```

## [supplier / InvoiceLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierInvoiceViewModel.kt#L107)

```kotlin
val lineNo: Int,
    val supplierItemCode: String = "",
    val supplierItemName: String,
    val nomenclatureId: Long?,
    val purchaseOrderLineId: Long?,
    val nomenclatureLabel: String,
    val quantity: String,
    val unit: String,
    val unitPrice: String,
    /** Пусто — «Без НДС». */
    val vatRate: String = "20",
    val vatAmount: String = "",
    val lineTotal: String = ""
```

## [supplier / SupplierUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L19)

```kotlin
val suppliers: List<SupplierDto> = emptyList(),
    val selectedCard: SupplierCardDto? = null,
    val categories: List<SupplierCategoryDto> = emptyList(),
    val users: List<UserDto> = emptyList(),
    val demands: List<DemandHeaderDto> = emptyList(),
    val nomenclature: List<NomenclatureDto> = emptyList(),
    val offers: List<SupplierOfferDto> = emptyList(),
    val claims: List<SupplierClaimDto> = emptyList(),
    val comparison: SupplierOfferComparisonDto? = null,
    val search: String = "",
    val statusFilter: SupplierVerificationStatus? = null,
    val showArchived: Boolean = false,
    val selectedTab: SupplierTab = SupplierTab.SUPPLIERS,
    val isSuppliersLoading: Boolean = false,
    val isCardLoading: Boolean = false,
    val isOffersLoading: Boolean = false,
    val isClaimsLoading: Boolean = false,
    val isActionRunning: Boolean = false,
    val operationError: ApiError? = null,
    val successMessage: String? = null,
    val activeDialog: SupplierDialog? = null,
    val createForm: CreateSupplierForm = CreateSupplierForm(),
    val editForm: EditSupplierForm? = null,
    val contactForm: ContactForm = ContactForm(),
    val addressForm: AddressForm = AddressForm(),
    val documentForm: DocumentForm = DocumentForm(),
    val categorySelection: Set<Long> = emptySet(),
    val offerForm: CreateOfferForm = CreateOfferForm(),
    val claimForm: CreateClaimForm = CreateClaimForm(),
    val selectionReason: String = "",
    val verificationNote: String = "",
    val pendingSelectionOfferId: Long? = null,
    val comparisonDemandId: Long? = null,
    /** Фильтр списка предложений по потребности (выбирается в списке, не строкой таблицы). */
    val offersDemandFilter: Long? = null,
    val editOfferForm: EditOfferForm? = null
```

## [supplier / SupplierTab](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L58)

```kotlin
SUPPLIERS("Поставщики"),
    OFFERS("Предложения"),
    CLAIMS("Рекламации")
```

## [supplier / CreateClaimForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L64)

```kotlin
val supplierId: Long? = null,
    val claimType: SupplierClaimType = SupplierClaimType.DEFECT,
    val description: String = "",
    val claimAmount: String = "0"
```

## [supplier / SupplierDialog](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L71)

```kotlin
data object CreateSupplier : SupplierDialog()
    data object EditSupplier : SupplierDialog()
    data object AddContact : SupplierDialog()
    data object AddAddress : SupplierDialog()
    data object AddDocument : SupplierDialog()
    data object EditCategories : SupplierDialog()
    data object Verify : SupplierDialog()
    data object CreateOffer : SupplierDialog()
    data object EditOffer : SupplierDialog()
    data class SelectOffer(val offerId: Long, val offerNumber: String) : SupplierDialog()
    data object CreateClaim : SupplierDialog()
```

## [supplier / CreateSupplierForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L85)

```kotlin
val name: String = "",
    val fullName: String = "",
    val kind: SupplierKind = SupplierKind.SUPPLIER,
    val inn: String = "",
    val kpp: String = "",
    val ogrn: String = "",
    val country: String = "Россия",
    val legalAddress: String = "",
    val site: String = "",
    val email: String = "",
    val phone: String = "",
    val responsibleId: Long? = null,
    val note: String = "",
    val contactName: String = "",
    val contactPosition: String = "",
    val contactEmail: String = "",
    val contactPhone: String = ""
```

## [supplier / EditSupplierForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L105)

```kotlin
val supplierId: Long,
    val version: Long,
    val name: String = "",
    val fullName: String = "",
    val kind: SupplierKind = SupplierKind.SUPPLIER,
    val inn: String = "",
    val kpp: String = "",
    val ogrn: String = "",
    val country: String = "",
    val legalAddress: String = "",
    val site: String = "",
    val email: String = "",
    val phone: String = "",
    val note: String = ""
```

## [supplier / ContactForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L122)

```kotlin
val fullName: String = "",
    val position: String = "",
    val email: String = "",
    val phone: String = "",
    val messenger: String = "",
    val isPrimary: Boolean = false
```

## [supplier / AddressForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L131)

```kotlin
val kind: String = "LEGAL",
    val address: String = "",
    val note: String = ""
```

## [supplier / DocumentForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L137)

```kotlin
val kind: String = "CONTRACT",
    val title: String = "",
    val documentNo: String = "",
    val validFrom: String = "",
    val validTo: String = "",
    val note: String = ""
```

## [supplier / CreateOfferForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L146)

```kotlin
val demandId: Long? = null,
    /** Позиции потребности загружаются с сервера, а не задаются в UI вручную. */
    val demandLines: List<DemandLineOption> = emptyList(),
    val supplierId: Long? = null,
    val currency: String = "RUB",
    val compliance: SupplierOfferCompliance = SupplierOfferCompliance.FULL,
    val complianceNote: String = "",
    val documentsComplete: Boolean = true,
    val deliveryDays: String = "",
    val deliveryTerms: String = "",
    val deliveryCost: String = "",
    val paymentTerms: String = "",
    val warrantyMonths: String = "",
    val validUntil: String = "",
    val supplierContactName: String = "",
    val supplierContactChannel: String = "",
    val note: String = "",
    val pendingInvoiceFile: AttachmentFileData? = null,
    val invoiceDocumentId: Long? = null,
    val invoiceDocumentFileName: String? = null,
    val invoiceNumber: String = "",
    val invoiceDate: String = "",
    val lines: List<OfferLineForm> = listOf(OfferLineForm())
```

## [supplier / OfferLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L183)

```kotlin
val demandLineId: Long? = null,
    val quantity: String = "",
    val unitPrice: String = "",
    val vatRate: String = "20"
```

## [supplier / EditOfferForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L191)

```kotlin
val offerId: Long,
    val version: Long,
    val number: String,
    val supplierName: String,
    val compliance: SupplierOfferCompliance = SupplierOfferCompliance.UNKNOWN,
    val documentsComplete: Boolean = false,
    val deliveryDays: String = "",
    val deliveryTerms: String = "",
    val paymentTerms: String = "",
    val warrantyMonths: String = "",
    val validUntil: String = "",
    val note: String = "",
    val lines: List<EditOfferLineForm> = emptyList()
```

## [supplier / EditOfferLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierUiState.kt#L207)

```kotlin
val demandLineId: Long,
    val label: String,
    val unit: String,
    val quantity: String,
    val unitPrice: String,
    val vatRate: String
```

## [supplier / SupplyTab](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplyHubScreen.kt#L25)

```kotlin
DEMANDS("Заявки"),
    ORDERS("Заказы"),
    DELIVERIES("Поставки"),
    INVOICES("Счета"),
    SUPPLIERS("Поставщики")
```

## [tasks / TaskStatusFilter](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskListFiltering.kt#L8)

```kotlin
ALL("Все", emptyList()),
    ACTIVE("В работе", listOf(TaskStatus.IN_PROGRESS, TaskStatus.ASSIGNED, TaskStatus.NEW)),
    REVIEW("На приёмке", listOf(TaskStatus.ON_REVIEW)),
    BLOCKED("Блок / доработка", listOf(TaskStatus.BLOCKED, TaskStatus.REWORK)),
    DONE("Завершённые", listOf(TaskStatus.CLOSED, TaskStatus.CANCELLED))
```

## [tasks / TaskAreaFilter](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskListFiltering.kt#L17)

```kotlin
ALL("Все области", null),
    PERSONAL("Личные", TaskArea.PERSONAL),
    PROJECT("Проектные", TaskArea.PROJECT),
    DEPARTMENT("Подразделения", TaskArea.DEPARTMENT)
```

## [tasks / TasksUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L1473)

```kotlin
val tasks: List<TaskDto> = emptyList(),
    val users: List<UserDto> = emptyList(),
    val projects: List<ProjectDto> = emptyList(),
    val selectedTask: TaskDto? = null,
    val isLoading: Boolean = false,
    val detailLoading: Boolean = false,
    val error: ApiError? = null,
    val actionError: ApiError? = null,
    val createError: ApiError? = null,
    val shareUsers: List<org.example.project.dto.UserOptionDto> = emptyList(),
    val shareUsersLoading: Boolean = false,
    val shareUsersError: ApiError? = null,
    val sharingTaskId: Long? = null,
    val sharedTaskId: Long? = null,
    val isSharingTask: Boolean = false,
    val shareError: ApiError? = null,
    val createForm: TaskCreateForm = TaskCreateForm(),
    val assigneePickerId: Long? = null,
    val resultDraft: String = "",
    val returnReason: String = "",
    val blockReason: String = "",
    val unblockResponsibleId: Long? = null,
    val reopenReason: String = "",
    val cancelReason: String = "",
    val chat: ChatUiState = ChatUiState(),
    val chatList: List<TaskChatListItemDto> = emptyList(),
    val chatListLoading: Boolean = false,
    val chatListError: ApiError? = null,
    val chatListQuery: String = "",
    val chatListFilter: TaskChatListFilter = TaskChatListFilter.ALL,
    val taskAttachments: List<AttachmentDto> = emptyList(),
    val linkedDocuments: List<DocumentDto> = emptyList(),
    val chatDrafts: Map<Long, String> = emptyMap(),
    val chatPendingFiles: Map<Long, List<AttachmentFileData>> = emptyMap(),
    val chatReplies: Map<Long, ReplyPreviewDto> = emptyMap(),
    val workspaceFullCard: Boolean = false
```

## [tasks / TaskCreateForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L1512)

```kotlin
val area: TaskArea = TaskArea.PERSONAL,
    val title: String = "",
    val description: String = "",
    val type: TaskWorkType = TaskWorkType.GENERAL,
    val projectId: Long? = null,
    val assigneeId: Long? = null,
    val reviewerId: Long? = null,
    val dueDate: String = "",
    val priority: TaskPriority = TaskPriority.NORMAL,
    val acceptanceCriteria: String = ""
```

## [tasks / ChatUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L1525)

```kotlin
val messages: List<ChatMessageDto> = emptyList(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMoreNewer: Boolean = false,
    val isSending: Boolean = false,
    val error: ApiError? = null,
    val sendError: ApiError? = null,
    val draft: String = "",
    val filter: ChatMessageFilter = ChatMessageFilter.ALL,
    val pendingFiles: List<AttachmentFileData> = emptyList(),
    val downloadingAttachmentId: Long? = null,
    val downloadError: ApiError? = null,
    val actionError: ApiError? = null,
    val attachmentPickerError: String? = null,
    val forwardedMessageId: Long? = null,
    val replyTo: ReplyPreviewDto? = null,
    val readCursors: Map<Long, Long> = emptyMap(),
    val typingUsers: List<String> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<ChatSearchResultDto> = emptyList(),
    val searchLoading: Boolean = false,
    val searchError: ApiError? = null,
    val scrollToMessageId: Long? = null,
    val highlightedMessageId: Long? = null,
    val firstUnreadMessageId: Long? = null,
    val imagePreviews: Map<Long, ByteArray> = emptyMap(),
    val loadingImagePreviews: Set<Long> = emptySet()
```

## [tasks / ChatMessageFilter](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L1557)

```kotlin
ALL("Все"),
    USER("Сообщения"),
    SYSTEM("События")
```

## [card / AttributeDraft](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/card/NomenclatureCardDialogs.kt#L51)

```kotlin
val name: String, val value: String, val unit: String
```

## [card / CardDialog](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/card/NomenclatureCardScreen.kt#L210)

```kotlin
Edit, Demand, Archive, Analog
```

## [card / NomenclatureCardTab](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/card/NomenclatureCardViewModel.kt#L44)

```kotlin
OVERVIEW("Обзор"),
    STOCK("Остатки"),
    SUPPLY("Снабжение"),
    RESERVATIONS("Резервы"),
    MOVEMENTS("Движения"),
    USAGE("Применяемость"),
    PRODUCT("Изделие"),
    FILES("Документы и файлы"),
    HISTORY("История")
```

## [card / NomenclatureCardUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/card/NomenclatureCardViewModel.kt#L73)

```kotlin
val nomenclatureId: Long,
    val card: NomenclatureCardDto? = null,
    val loading: Boolean = true,
    val loadError: ApiError? = null,
    val tab: NomenclatureCardTab = NomenclatureCardTab.OVERVIEW,
    val stockHistoryDays: Int = 90,
    val stockHistory: TabData<List<NomenclatureStockPointDto>> = TabData.Idle,
    val movements: MovementsState = MovementsState(),
    val reservations: TabData<List<NomenclatureReservationRowDto>> = TabData.Idle,
    val usage: TabData<NomenclatureUsageDto> = TabData.Idle,
    val history: TabData<List<NomenclatureHistoryEntryDto>> = TabData.Idle,
    val documents: TabData<List<DocumentDto>> = TabData.Idle,
    /** Документы реестра, доступные текущему пользователю, — для привязки к позиции. */
    val documentCatalog: List<DocumentDto> = emptyList(),
    val photo: ByteArray? = null,
    /** Растёт при каждом перечитывании вложений: секция файлов пересоздаётся и грузит список заново. */
    val attachmentsVersion: Int = 0,
    val categories: List<NomenclatureCategoryDto> = emptyList(),
    val productModels: List<ProductModelDto> = emptyList(),
    val warehouses: List<WarehouseDto> = emptyList(),
    val busy: Boolean = false,
    val actionError: ApiError? = null,
    val notice: String? = null,
    /** Растёт после каждой успешной команды: диалоги закрываются по его смене. */
    val successTick: Int = 0
```

## [wms / WmsUiState](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2811)

```kotlin
val warehouses: List<org.example.project.dto.WarehouseDto> = emptyList(),
    val locations: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val nomenclature: List<org.example.project.dto.NomenclatureDto> = emptyList(),
    val stock: List<org.example.project.dto.StockBalanceDto> = emptyList(),
    val reservations: List<org.example.project.dto.ReservationDto> = emptyList(),
    val currentReceipt: org.example.project.dto.ReceiptDto? = null,
    val receipts: List<org.example.project.dto.ReceiptDto> = emptyList(),
    val loadReceiptId: String = "",
    val receiptFilters: ReceiptFilters = ReceiptFilters(),
    val expectedReceipts: List<org.example.project.dto.ExpectedReceiptLineDto> = emptyList(),
    val expectedReceiptsLoaded: Boolean = false,
    val expectedReceiptsLoading: Boolean = false,
    val quickReceivingOrderId: Long? = null,
    val locationsByWarehouse: Map<Long, List<StorageLocationDto>> = emptyMap(),
    val receiptLinkOrderId: String = "",
    val receiptLinkDocumentNo: String = "",
    val receiptLinkReason: String = "",
    val successMessage: String? = null,
    val currentReservation: org.example.project.dto.ReservationDto? = null,
    val selectedNomenclature: org.example.project.dto.NomenclatureDto? = null,
    val nomenclatureDetails: org.example.project.dto.NomenclatureDetailsDto? = null,
    val nomenclatureDetailsLoading: Boolean = false,
    val nomenclatureSearch: String = "",
    val selectedTab: WmsTab = WmsTab.STOCK,
    val isLoading: Boolean = false,
    val operationError: ApiError? = null,
    val createWarehouseForm: CreateWarehouseForm = CreateWarehouseForm(),
    val createLocationForm: CreateLocationForm = CreateLocationForm(),
    val createNomenclatureForm: CreateNomenclatureForm = CreateNomenclatureForm(),
    val createReceiptForm: CreateReceiptForm = CreateReceiptForm(),
    val createReservationForm: CreateReservationForm = CreateReservationForm(),
    val locationFilterWarehouseId: Long? = null,
    val stockFilters: StockFilters = StockFilters(),
    val reservationFilters: ReservationFilters = ReservationFilters(),
    val activeDialog: WmsDialog? = null,
    val releaseReason: String = "",
    val receiptLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val reservationLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),

    // Перемещения (§8.6)
    val transfers: List<org.example.project.dto.TransferDto> = emptyList(),
    val transfersLoading: Boolean = false,
    val transferStatusFilter: org.example.project.dto.TransferStatus? = null,
    val createTransferForm: CreateTransferForm = CreateTransferForm(),
    val transferLocationsFrom: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val transferLocationsTo: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val transferReceiveQuantity: String = "",

    // Выдача (§8.8)
    val issues: List<org.example.project.dto.IssueOrderDto> = emptyList(),
    val issuesLoading: Boolean = false,
    val issueStatusFilter: org.example.project.dto.IssueStatus? = null,
    val createIssueForm: CreateIssueForm = CreateIssueForm(),
    val issueLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),

    // Возвраты (§8.9)
    val returns: List<org.example.project.dto.ReturnOrderDto> = emptyList(),
    val returnsLoading: Boolean = false,
    val returnStatusFilter: org.example.project.dto.ReturnStatus? = null,

    val selectedTransfer: TransferDto? = null,
    val transferCancelReason: String = "",
    val selectedIssue: IssueOrderDto? = null,
    val issueRefusalReason: String = "",
    val issuePickForms: Map<Long, IssuePickForm> = emptyMap(),
    val selectedReturn: ReturnOrderDto? = null,
    val createReturnForm: CreateReturnForm = CreateReturnForm(),
    val returnLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val returnInspectForms: Map<Long, ReturnInspectForm> = emptyMap(),

    // Списание (§8.10)
    val writeOffs: List<WriteOffDto> = emptyList(),
    val writeOffsLoading: Boolean = false,
    val writeOffStatusFilter: WriteOffStatus? = null,
    val createWriteOffForm: CreateWriteOffForm = CreateWriteOffForm(),
    val writeOffLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val selectedWriteOff: WriteOffDto? = null,
    val writeOffCancelReason: String = "",
    val writeOffLimit: String = "",
    val writeOffLimitWarehouseId: Long? = null,

    // Инвентаризация (§8.11)
    val inventories: List<InventoryDto> = emptyList(),
    val inventoriesLoading: Boolean = false,
    val inventoryStatusFilter: InventoryStatus? = null,
    val createInventoryForm: CreateInventoryForm = CreateInventoryForm(),
    val inventoryLocations: List<org.example.project.dto.StorageLocationDto> = emptyList(),
    val selectedInventory: InventoryDto? = null,
    val inventoryCountInputs: Map<Long, String> = emptyMap(),
    val inventoryCancelReason: String = "",

    // Движения, дефицит и поиск по штрихкоду
    val movements: List<org.example.project.dto.StockMovementDto> = emptyList(),
    val lowStock: List<org.example.project.dto.LowStockItemDto> = emptyList(),
    val movementsLoading: Boolean = false,
    val barcodeQuery: String = "",
    val barcodeResult: org.example.project.dto.NomenclatureDto? = null
```

## [wms / WmsTab](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2911)

```kotlin
WAREHOUSES("Склады"),
    LOCATIONS("Ячейки"),
    NOMENCLATURE("Номенклатура"),
    STOCK("Остатки"),
    RECEIPTS("Приёмка"),
    RESERVATIONS("Резервы"),
    TRANSFERS("Перемещения"),
    ISSUES("Выдача"),
    RETURNS("Возвраты"),
    WRITE_OFFS("Списания"),
    INVENTORIES("Инвентаризация"),
    MOVEMENTS("Движения")
```

## [wms / WmsDialog](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2926)

```kotlin
data object CreateWarehouse : WmsDialog()
    data object CreateLocation : WmsDialog()
    data object CreateNomenclature : WmsDialog()
    data object CreateReceipt : WmsDialog()
    data object CreateReservation : WmsDialog()
    data object CreateTransfer : WmsDialog()
    data object CreateIssue : WmsDialog()
    data object CreateReturn : WmsDialog()
    data object CreateWriteOff : WmsDialog()
    data object CreateInventory : WmsDialog()
```

## [wms / CreateWarehouseForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2939)

```kotlin
val code: String = "",
    val name: String = "",
    val address: String = ""
```

## [wms / CreateLocationForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2945)

```kotlin
val warehouseId: Long? = null,
    val parentId: String = "",
    val code: String = "",
    val name: String = "",
    val kind: StorageLocationKind = StorageLocationKind.CELL,
    val purpose: StorageLocationPurpose = StorageLocationPurpose.STORAGE,
    val capacity: String = ""
```

## [wms / CreateNomenclatureForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2955)

```kotlin
val code: String = "",
    val name: String = "",
    val description: String = "",
    val type: org.example.project.dto.NomenclatureType = org.example.project.dto.NomenclatureType.MATERIAL,
    val unit: String = "",
    val lotTracked: Boolean = false,
    val serialTracked: Boolean = false,
    val barcodes: List<CreateNomenclatureBarcodeRequest> = listOf(CreateNomenclatureBarcodeRequest(barcode = ""))
```

## [wms / CreateReceiptForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2970)

```kotlin
val sourceType: org.example.project.dto.ReceiptSourceType = org.example.project.dto.ReceiptSourceType.PURCHASE_ORDER,
    val sourceRef: String = "",
    val sourceDocumentNo: String = "",
    val sourceDocumentDate: String = "",
    val purchaseOrderId: Long? = null,
    val purchaseDeliveryId: Long? = null,
    val warehouseId: Long? = null,
    val expectedAt: String = "",
    val note: String = "",
    val lines: List<CreateReceiptLineForm> = emptyList()
```

## [wms / CreateReceiptLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2983)

```kotlin
val lineNo: Int = 1,
    val nomenclatureId: Long? = null,
    val expectedQuantity: String = "",
    /** Фактически принято; пусто — равно ожидаемому. */
    val receivedQuantity: String = "",
    val locationId: Long? = null,
    val lotNumber: String = "",
    val note: String = "",
    /** Позиция заказа поставщику, которую закрывает строка. */
    val purchaseOrderLineId: Long? = null,
    /** Обоснование расхождения — обязательно, если принято не столько, сколько ожидалось. */
    val discrepancyReason: String = ""
```

## [wms / CreateReservationForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L3003)

```kotlin
val reasonType: org.example.project.dto.ReservationReasonType = org.example.project.dto.ReservationReasonType.PROJECT,
    val projectId: String = "",
    val taskId: String = "",
    val reasonNote: String = "",
    val nomenclatureId: Long? = null,
    val warehouseId: Long? = null,
    val locationId: Long? = null,
    val lotId: String = "",
    val serialId: String = "",
    val quantity: String = "",
    val expiresAt: String = ""
```

## [wms / CreateTransferForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L3028)

```kotlin
val fromWarehouseId: Long? = null,
    val fromLocationId: Long? = null,
    val toWarehouseId: Long? = null,
    val toLocationId: Long? = null,
    val nomenclatureId: Long? = null,
    val lotId: String = "",
    val serialId: String = "",
    val quantity: String = "",
    val note: String = ""
```

## [wms / CreateIssueForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L3040)

```kotlin
val warehouseId: Long? = null,
    val reasonType: org.example.project.dto.ReservationReasonType = org.example.project.dto.ReservationReasonType.PROJECT,
    val projectId: String = "",
    val taskId: String = "",
    val reasonNote: String = "",
    val recipientId: String = "",
    val note: String = "",
    val lines: List<CreateIssueLineForm> = listOf(CreateIssueLineForm())
```

## [wms / CreateIssueLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L3051)

```kotlin
val lineNo: Int = 1,
    val nomenclatureId: Long? = null,
    val quantity: String = "",
    val reservationId: String = "",
    val note: String = ""
```

## [wms / IssuePickForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L3059)

```kotlin
val locationId: Long? = null,
    val lotId: String = "",
    val serialId: String = "",
    val quantity: String = ""
```

## [wms / CreateReturnForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L3066)

```kotlin
val warehouseId: Long? = null,
    val issueOrderId: String = "",
    val quarantineLocationId: Long? = null,
    val reason: String = "",
    val lines: List<CreateReturnLineForm> = listOf(CreateReturnLineForm())
```

## [wms / CreateReturnLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L3074)

```kotlin
val issueLineId: String = "",
    val quantity: String = "",
    val lotId: String = "",
    val serialId: String = ""
```

## [wms / ReturnInspectForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L3081)

```kotlin
val decision: ReturnInspectionDecision = ReturnInspectionDecision.GOOD,
    val targetLocationId: Long? = null,
    val note: String = ""
```

## [wms / CreateWriteOffForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L3087)

```kotlin
val warehouseId: Long? = null,
    val reasonType: WriteOffReasonType = WriteOffReasonType.DAMAGE,
    val reasonNote: String = "",
    val note: String = "",
    val lines: List<CreateWriteOffLineForm> = listOf(CreateWriteOffLineForm())
```

## [wms / CreateWriteOffLineForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L3095)

```kotlin
val lineNo: Int = 1,
    val nomenclatureId: Long? = null,
    val locationId: Long? = null,
    val quantity: String = "",
    val lotId: String = "",
    val serialId: String = "",
    val note: String = ""
```

## [wms / CreateInventoryForm](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L3105)

```kotlin
val warehouseId: Long? = null,
    val scopeType: InventoryScopeType = InventoryScopeType.WAREHOUSE,
    val scopeLocationId: Long? = null,
    val scopeNomenclatureId: Long? = null,
    val note: String = ""
```


## [projects / ScheduleDialog](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ContractBoardState.kt#L36)

```kotlin
internal sealed interface ScheduleDialog {
    data class Configure(val project: ProjectDto, val schedule: ContractScheduleDto?) : ScheduleDialog
    data class Detail(val schedule: ContractScheduleDto, val position: Int?) : ScheduleDialog
    data object Choose : ScheduleDialog
}
```

## Негативные проверки для форм

Ниже приведены явно заданные сообщения VALIDATION_ERROR из клиентских вызовов ApiError со строковым текстом. Вторая колонка — ближайшее предшествующее объявление функции. Для проверки воспроизвести условие, убедиться, что операция не помечена выполненной, исправить данные и повторить. Для строк с индексом проверить вторую строку документа и локализацию ошибки. Серверные ограничения и динамически собранные сообщения дополнительно проверяются по контрактам.

| Источник | Функция | Сигнал пользователю |
|---|---|---|
| [ApprovalViewModel · 131](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/approvals/ApprovalViewModel.kt#L131) | startRoute | Выберите шаблон маршрута |
| [ApprovalViewModel · 137](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/approvals/ApprovalViewModel.kt#L137) | startRoute | У объекта уже есть активный маршрут согласования |
| [ApprovalViewModel · 176](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/approvals/ApprovalViewModel.kt#L176) | submitDecision | Комментарий обязателен при отклонении или возврате |
| [ApprovalViewModel · 210](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/approvals/ApprovalViewModel.kt#L210) | cancelRoute | Укажите причину отмены маршрута |
| [AuthViewModel · 108](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/auth/AuthViewModel.kt#L108) | changePassword | Введите текущий пароль |
| [AuthViewModel · 114](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/auth/AuthViewModel.kt#L114) | changePassword | Новый пароль должен быть не короче 6 символов |
| [AuthViewModel · 120](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/auth/AuthViewModel.kt#L120) | changePassword | Новый пароль и подтверждение не совпадают |
| [BomViewModel · 262](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomViewModel.kt#L262) | createModel | Код и название обязательны |
| [BomViewModel · 300](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomViewModel.kt#L300) | updateModel | Название обязательно |
| [BomViewModel · 339](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomViewModel.kt#L339) | createRevision | Номер ревизии обязателен |
| [BomViewModel · 375](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomViewModel.kt#L375) | copyRevision | Номер ревизии и причина копирования обязательны |
| [BomViewModel · 522](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomViewModel.kt#L522) | createLine | Родительская/дочерняя номенклатура, количество и единица обязательны |
| [BomViewModel · 570](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomViewModel.kt#L570) | updateLine | Количество и единица обязательны |
| [BomViewModel · 629](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/bom/BomViewModel.kt#L629) | explodeRevision | Количество выпуска обязательно |
| [ConversationViewModel · 427](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/conversations/ConversationViewModel.kt#L427) | createGroup | Укажите название группового чата |
| [ConversationViewModel · 433](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/conversations/ConversationViewModel.kt#L433) | createGroup | Выберите хотя бы одного участника |
| [ConversationViewModel · 449](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/conversations/ConversationViewModel.kt#L449) | createChannel | Укажите название канала |
| [ConversationViewModel · 902](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/conversations/ConversationViewModel.kt#L902) | editMessage | Текст сообщения не может быть пустым |
| [ConversationViewModel · 1188](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/conversations/ConversationViewModel.kt#L1188) | sendMessage | Введите текст сообщения |
| [DemandViewModel · 323](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L323) | createDemand | Выберите проект |
| [DemandViewModel · 338](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L338) | createManualOrStockpile | Обоснование задела обязательно |
| [DemandViewModel · 347](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L347) | createManualOrStockpile | В строке ${index + 1} выберите номенклатуру и укажите количество |
| [DemandViewModel · 353](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L353) | createManualOrStockpile | Количество в строке ${index + 1} должно быть больше нуля |
| [DemandViewModel · 365](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L365) | createManualOrStockpile | Добавьте хотя бы одну позицию |
| [DemandViewModel · 404](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L404) | createDemandFromBom | Проект, ревизия BOM и количество выпуска обязательны |
| [DemandViewModel · 483](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L483) | cancelDemand | Укажите причину отмены |
| [DemandViewModel · 630](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L630) | quickCreateSupplier | Укажите наименование поставщика |
| [DemandViewModel · 637](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L637) | quickCreateSupplier | ИНН должен содержать 10 цифр (организация) или 12 (ИП) с верной контрольной суммой |
| [DemandViewModel · 687](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L687) | submitCreateOffer | Выберите поставщика |
| [DemandViewModel · 693](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L693) | submitCreateOffer | Сначала прикрепите файл счёта от поставщика |
| [DemandViewModel · 700](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L700) | submitCreateOffer | Укажите корректный срок действия предложения |
| [DemandViewModel · 707](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L707) | submitCreateOffer | Укажите корректную дату счёта |
| [DemandViewModel · 714](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L714) | submitCreateOffer | Включите хотя бы одну позицию в предложение |
| [DemandViewModel · 723](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L723) | submitCreateOffer | Позиция ${idx + 1}: укажите положительное количество |
| [DemandViewModel · 730](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L730) | submitCreateOffer | Позиция ${idx + 1}: количество превышает остаток по заявке (${line.deficit}) |
| [DemandViewModel · 737](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L737) | submitCreateOffer | Позиция ${idx + 1}: укажите корректную цену |
| [DemandViewModel · 745](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L745) | submitCreateOffer | Позиция ${idx + 1}: НДС должен быть от 0 до 100% |
| [DemandViewModel · 759](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L759) | submitCreateOffer | Срок поставки должен быть целым числом дней |
| [DemandViewModel · 927](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L927) | placeDemandOrder | Укажите корректную плановую дату прихода |
| [DemandViewModel · 960](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/demand/DemandViewModel.kt#L960) | markDemandPaid | Плановая дата прихода должна быть в формате дд.мм.гггг |
| [DocumentViewModel · 171](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/documents/DocumentViewModel.kt#L171) | createDocument | Заполните обязательное поле: название |
| [DocumentViewModel · 222](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/documents/DocumentViewModel.kt#L222) | updateDocument | Название не должно быть пустым |
| [DocumentViewModel · 265](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/documents/DocumentViewModel.kt#L265) | uploadNewVersion | Укажите причину изменения для новой версии |
| [DocumentViewModel · 393](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/documents/DocumentViewModel.kt#L393) | addProjectLink | Выберите проект для связи |
| [DocumentViewModel · 452](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/documents/DocumentViewModel.kt#L452) | validateRetention | Срок хранения укажите в формате ГГГГ-ММ-ДД |
| [ProductionViewModel · 85](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/production/ProductionViewModel.kt#L85) | createDemandForShortage | Нет недостающих материалов для заказа |
| [ProjectSpecificationDialog · 56](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectSpecificationDialog.kt#L56) | updateLines | Выберите номенклатуру и укажите положительное количество для каждой строки. |
| [ProjectViewModel · 480](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectViewModel.kt#L480) | createStage | Укажите название этапа |
| [ProjectViewModel · 504](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectViewModel.kt#L504) | cancelStage | Укажите причину отмены этапа |
| [ProjectViewModel · 550](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectViewModel.kt#L550) | createMilestone | Укажите название контрольной точки |
| [ProjectViewModel · 603](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectViewModel.kt#L603) | createRisk | Укажите название риска |
| [ProjectViewModel · 644](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectViewModel.kt#L644) | closeRisk | Укажите исход риска |
| [ProjectViewModel · 822](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectViewModel.kt#L822) | createProject | Заполните обязательные поля: название, тип проекта и руководитель |
| [ProjectViewModel · 865](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/projects/ProjectViewModel.kt#L865) | openProject | Укажите причину открытия проекта |
| [SupplierInvoiceViewModel · 331](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierInvoiceViewModel.kt#L331) | applyParsedText | Вставьте текст счёта для распознавания |
| [SupplierInvoiceViewModel · 343](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierInvoiceViewModel.kt#L343) | autofillFromPdf | Сначала выберите PDF-файл счёта |
| [SupplierInvoiceViewModel · 449](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierInvoiceViewModel.kt#L449) | applyParsedInvoice | Не удалось распознать поля счёта, проверьте формат документа |
| [SupplierInvoiceViewModel · 471](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierInvoiceViewModel.kt#L471) | saveInvoice | Загрузите файл счёта: без файла счёт не регистрируется |
| [SupplierInvoiceViewModel · 590](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/supplier/SupplierInvoiceViewModel.kt#L590) | sendToWarehouse | Нет активных складов для приёмки |
| [TaskViewModel · 335](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L335) | validateCreateForm | Заполните обязательное поле: название |
| [TaskViewModel · 339](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L339) | validateCreateForm | Выберите проект для проектной задачи |
| [TaskViewModel · 342](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L342) | validateCreateForm | Выберите исполнителя |
| [TaskViewModel · 347](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L347) | validateCreateForm | Описание обязательно при назначении задачи другому сотруднику |
| [TaskViewModel · 351](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L351) | validateCreateForm | Выберите проверяющего для задачи с приёмкой |
| [TaskViewModel · 354](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L354) | validateCreateForm | Проверяющий должен отличаться от исполнителя |
| [TaskViewModel · 357](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L357) | validateCreateForm | Заполните критерии приёмки |
| [TaskViewModel · 362](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L362) | validateCreateForm | Срок выполнения укажите в формате ГГГГ-ММ-ДД |
| [TaskViewModel · 493](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L493) | assign | Выберите исполнителя |
| [TaskViewModel · 507](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L507) | submitResult | Заполните результат выполнения |
| [TaskViewModel · 526](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L526) | reviewReturn | Укажите причину возврата |
| [TaskViewModel · 542](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L542) | block | Укажите причину блокировки |
| [TaskViewModel · 561](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L561) | reopen | Укажите причину повторного открытия |
| [TaskViewModel · 572](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L572) | cancel | Укажите причину отмены |
| [TaskViewModel · 759](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/tasks/TaskViewModel.kt#L759) | sendMessage | Введите текст сообщения или выберите файл |
| [WmsViewModel · 399](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L399) | createWarehouse | Код и название склада обязательны |
| [WmsViewModel · 480](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L480) | createLocation | Склад, код и название ячейки обязательны |
| [WmsViewModel · 536](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L536) | createNomenclature | Код, название и единица измерения обязательны |
| [WmsViewModel · 648](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L648) | createReceipt | Выберите склад и добавьте хотя бы одну строку |
| [WmsViewModel · 658](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L658) | createReceipt | В строке ${index + 1} не заполнены номенклатура, ячейка или ожидаемое количество |
| [WmsViewModel · 664](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L664) | createReceipt | В строке ${index + 1} укажите номер партии |
| [WmsViewModel · 737](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L737) | loadReceiptById | Введите числовой ID приёмки |
| [WmsViewModel · 1017](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1017) | linkReceipt | Укажите заказ или номер накладной |
| [WmsViewModel · 1023](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1023) | linkReceipt | Обоснование связи должно быть содержательным |
| [WmsViewModel · 1066](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1066) | createReservation | Склад, номенклатура, ячейка и количество обязательны |
| [WmsViewModel · 1247](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1247) | createTransfer | Заполните склады, ячейки, номенклатуру и количество |
| [WmsViewModel · 1256](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1256) | createTransfer | Ячейка-источник и ячейка-получатель совпадают |
| [WmsViewModel · 1308](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1308) | receiveTransfer | Укажите принятое количество |
| [WmsViewModel · 1328](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1328) | cancelTransfer | Укажите причину отмены |
| [WmsViewModel · 1525](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1525) | createIssue | Выберите склад и добавьте хотя бы одну строку с количеством |
| [WmsViewModel · 1536](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1536) | createIssue | Для основания «Проект» укажите проект или задачу |
| [WmsViewModel · 1584](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1584) | pickIssueLine | Для отбора укажите ячейку и количество |
| [WmsViewModel · 1712](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1712) | refuseSelectedIssue | Укажите причину отказа |
| [WmsViewModel · 1883](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1883) | createReturn | Заполните заказ выдачи, карантинную ячейку, причину и строки возврата |
| [WmsViewModel · 1951](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L1951) | inspectReturnLine | Для годной продукции укажите ячейку размещения |
| [WmsViewModel · 2071](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2071) | saveWriteOffLimit | Укажите лимит списания без согласования |
| [WmsViewModel · 2115](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2115) | createWriteOff | Выберите склад |
| [WmsViewModel · 2121](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2121) | createWriteOff | Укажите основание списания |
| [WmsViewModel · 2127](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2127) | createWriteOff | Для прочей причины основание должно быть не короче 10 символов |
| [WmsViewModel · 2150](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2150) | createWriteOff | Добавьте хотя бы одну строку: номенклатуру, ячейку и количество |
| [WmsViewModel · 2222](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2222) | cancelSelectedWriteOff | Укажите причину отмены |
| [WmsViewModel · 2341](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2341) | createInventory | Выберите склад |
| [WmsViewModel · 2349](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2349) | createInventory | Выберите зону или ячейку |
| [WmsViewModel · 2355](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2355) | createInventory | Выберите номенклатуру |
| [WmsViewModel · 2451](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2451) | submitSelectedInventoryCounts | Сначала зафиксируйте учётный срез |
| [WmsViewModel · 2466](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2466) | submitSelectedInventoryCounts | Укажите фактическое количество |
| [WmsViewModel · 2499](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2499) | cancelSelectedInventory | Укажите причину отмены |
| [WmsViewModel · 2756](../../../app/shared/src/commonMain/kotlin/org/example/project/ui/wms/WmsViewModel.kt#L2756) | createDemandFromLowStock | Нет позиций с дефицитом для заказа |
