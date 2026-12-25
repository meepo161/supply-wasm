# Операционные контракты

Текущие пути. Для v1 применить правила 09. Тип после стрелки относится к сервису, внешний конверт определяется адаптером. Знак «—» означает отсутствие явного совпадения.

|ID|Метод и путь|Тело или тип запроса|Параметры запроса|Результат и статусы|
|---|---|---|---|---|
|F001|`GET /api/analytics/summary`|—|—|AnalyticsSummaryDto, OK|
|F002|`GET /api/analytics/calendar`|—|—|List<CalendarEventDto>, OK|
|F003|`GET /api/analytics/export/{domain}.csv`|—|—|CSV|
|F004|`GET /api/document-templates`|—|—|List<DocumentTemplateDto>, OK|
|F005|`POST /api/document-templates`|CreateDocumentTemplateRequest|—|DocumentTemplateDto, Created|
|F006|`POST /api/approvals/templates`|CreateApprovalTemplateRequest|—|ApprovalTemplateDto, Created|
|F007|`GET /api/approvals/templates`|—|targetType|List<ApprovalTemplateDto>, OK|
|F008|`GET /api/approvals/templates/{id}`|—|—|ApprovalTemplateDto, OK|
|F009|`POST /api/approvals/routes`|StartApprovalRouteRequest|—|ApprovalRouteDto, Created|
|F010|`GET /api/approvals/routes`|—|targetType, targetId|List<ApprovalRouteDto>, OK|
|F011|`GET /api/approvals/my-queue`|—|—|List<ApprovalRouteDto>, OK|
|F012|`GET /api/approvals/routes/{id}`|—|—|ApprovalRouteDto, OK|
|F013|`POST /api/approvals/routes/{id}/decisions`|SubmitApprovalDecisionRequest|—|ApprovalRouteDto, OK|
|F014|`POST /api/approvals/routes/{id}/cancel`|CancelApprovalRouteRequest|—|ApprovalRouteDto, OK|
|F015|`POST /api/approvals/routes/{id}/stages/{stageId}/assignees`|AddApprovalAssigneeRequest|—|ApprovalRouteDto, OK|
|F016|`DELETE /api/approvals/routes/{id}/stages/{stageId}/assignees/{assigneeId}`|—|—|ApprovalRouteDto, OK|
|F017|`GET /api/assistant/oauth/callback`|—|code, state, error|org.example.project.dto.AssistantSettingsDto, BadRequest, OK|
|F018|`GET /api/assistant/status`|—|—|AssistantStatusDto, OK|
|F019|`GET /api/assistant/models`|—|—|org.example.project.dto.AssistantModelsResponseDto, OK|
|F020|`GET /api/assistant/settings`|—|—|org.example.project.dto.AssistantSettingsDto, OK|
|F021|`PUT /api/assistant/settings`|UpdateAssistantSettingsRequest|—|org.example.project.dto.AssistantSettingsDto, OK|
|F022|`POST /api/assistant/oauth/device/start`|—|—|org.example.project.dto.AssistantDeviceCodeStartResponseDto, OK|
|F023|`POST /api/assistant/oauth/device/poll`|AssistantDeviceCodePollRequestDto|—|org.example.project.dto.AssistantDeviceCodePollResponseDto, OK|
|F024|`POST /api/assistant/oauth/start`|—|—|org.example.project.dto.AssistantOAuthStartResponseDto, OK|
|F025|`POST /api/assistant/oauth/exchange`|AssistantOAuthExchangeRequestDto|—|org.example.project.dto.AssistantSettingsDto, OK|
|F026|`POST /api/assistant/oauth/disconnect`|—|—|org.example.project.dto.AssistantSettingsDto, OK|
|F027|`GET /api/assistant/conversations`|—|—|List<AssistantConversationSummaryDto>, OK|
|F028|`GET /api/assistant/conversations/{id}`|—|—|AssistantConversationDetailDto, OK|
|F029|`DELETE /api/assistant/conversations/{id}`|—|—|OK|
|F030|`POST /api/assistant/chat`|AssistantChatRequestDto|—|AssistantChatResponseDto, OK|
|F031|`POST /api/assistant/confirm-draft`|AssistantConfirmDraftRequestDto|—|AssistantConfirmDraftResponseDto, OK|
|F032|`GET /api/tasks/{taskId}/attachments`|—|—|List<AttachmentDto>, OK|
|F033|`POST /api/tasks/{taskId}/attachments`|multipart|—|AttachmentDto, Created|
|F034|`GET /api/projects/{projectId}/attachments`|—|—|List<AttachmentDto>, OK|
|F035|`POST /api/projects/{projectId}/attachments`|multipart|—|AttachmentDto, Created|
|F036|`GET /api/wms/nomenclature/{nomenclatureId}/attachments`|—|—|List<AttachmentDto>, OK|
|F037|`POST /api/wms/nomenclature/{nomenclatureId}/attachments`|multipart|—|AttachmentDto, Created|
|F038|`GET /api/contract-points/{id}/attachments`|—|—|List<AttachmentDto>|
|F039|`POST /api/contract-points/{id}/attachments`|multipart|—|AttachmentDto, Created|
|F040|`GET /api/attachments/{id}`|—|—|DownloadedAttachment|
|F041|`DELETE /api/attachments/{id}`|—|—|AttachmentDto, OK|
|F042|`GET /api/audit`|—|entityType, action, userId, limit, offset|List<AuditLogEntryDto>, OK|
|F043|`GET /api/admin/bootstrap-status`|—|—|Boolean, OK, BootstrapStatusDto|
|F044|`POST /api/admin/bootstrap`|BootstrapRequest|—|LoginResponse, Created|
|F045|`POST /api/auth/login`|LoginRequest|—|LoginResponse, OK|
|F046|`POST /api/auth/logout`|—|—|OK|
|F047|`GET /api/auth/me`|—|—|MeResponse, OK|
|F048|`POST /api/auth/password`|ChangePasswordRequest|—|UserDto, OK|
|F049|`POST /api/bom/models`|CreateProductModelRequest|—|ProductModelDto, Created|
|F050|`GET /api/bom/models`|—|—|List<ProductModelDto>, OK|
|F051|`GET /api/bom/models/{id}`|—|—|ProductModelDto, OK|
|F052|`PUT /api/bom/models/{id}`|UpdateProductModelRequest|—|ProductModelDto, OK|
|F053|`POST /api/bom/models/{id}/revisions`|CreateBomRevisionRequest|—|BomRevisionDto, Created|
|F054|`GET /api/bom/models/{id}/revisions`|—|—|List<BomRevisionSummaryDto>, OK|
|F055|`GET /api/bom/revisions/{id}`|—|—|BomRevisionDto, OK|
|F056|`POST /api/bom/revisions/{id}/copy`|CopyBomRevisionRequest|—|BomRevisionDto, Created|
|F057|`POST /api/bom/revisions/{id}/approve`|ApproveBomRevisionRequest|—|BomRevisionDto, OK|
|F058|`POST /api/bom/revisions/{id}/activate`|TransitionBomRevisionRequest|—|BomRevisionDto, OK|
|F059|`POST /api/bom/revisions/{id}/replace`|TransitionBomRevisionRequest|—|BomRevisionDto, OK|
|F060|`POST /api/bom/revisions/{id}/cancel`|TransitionBomRevisionRequest|—|BomRevisionDto, OK|
|F061|`GET /api/bom/revisions/{id}/lines`|—|—|List<BomLineDto>, OK|
|F062|`POST /api/bom/revisions/{id}/lines`|CreateBomLineRequest|—|BomLineDto, Created|
|F063|`PUT /api/bom/revisions/{id}/lines/{lineId}`|UpdateBomLineRequest|—|BomLineDto, OK|
|F064|`DELETE /api/bom/revisions/{id}/lines/{lineId}`|—|—|OK|
|F065|`POST /api/bom/revisions/{id}/explode`|BomExplodeRequest|—|BomExplodeReportDto, OK|
|F066|`GET /api/bom/revisions/{id}/diff`|—|otherId|BomRevisionDiffDto, OK|
|F067|`GET /api/bom/nomenclature/{id}/where-used`|—|—|List<BomWhereUsedItemDto>, OK|
|F068|`GET /api/tasks/{taskId}/chat/messages`|—|after, before, limit|ChatMessagePageDto, OK|
|F069|`POST /api/tasks/{taskId}/chat/messages`|SendChatMessageRequest, multipart|—|ChatMessageDto, Created|
|F070|`POST /api/tasks/{taskId}/chat/system-events`|AddSystemEventRequest|—|ChatMessageDto, Created|
|F071|`POST /api/tasks/{taskId}/chat/messages/{messageId}/edit`|EditMessageRequest|—|ChatMessageDto, OK|
|F072|`POST /api/tasks/{taskId}/chat/messages/{messageId}/revoke`|RevokeMessageRequest|—|ChatMessageDto, OK|
|F073|`POST /api/tasks/{taskId}/chat/messages/{messageId}/forward`|ForwardMessageRequest|—|ChatMessageDto, Created|
|F074|`POST /api/tasks/{taskId}/chat/read`|MarkChatReadRequest|—|Long, OK|
|F075|`PUT /api/tasks/{taskId}/chat/messages/{messageId}/reactions/{emoji}`|—|—|List<ReactionSummaryDto>, OK|
|F076|`DELETE /api/tasks/{taskId}/chat/messages/{messageId}/reactions/{emoji}`|—|—|List<ReactionSummaryDto>, OK|
|F077|`PUT /api/tasks/{taskId}/chat/pin`|—|—|Boolean, OK|
|F078|`DELETE /api/tasks/{taskId}/chat/pin`|—|—|Boolean, OK|
|F079|`GET /api/tasks/{taskId}/chat/search`|—|query, limit|List<ChatSearchResultDto>, OK|
|F080|`GET /api/tasks/chat/list`|—|query, filter, limit|List<TaskChatListItemDto>, OK|
|F081|`WEBSOCKET /api/tasks/{taskId}/chat/ws`|—|after, afterEvent|поток JSON ChatWebSocket|
|F082|`GET /api/project-schedules`|—|—|List<ContractScheduleDto>|
|F083|`GET /api/project-schedules/{id}`|—|—|ContractScheduleDto|
|F084|`POST /api/project-schedules/{id}`|ContractSettings|—|ContractScheduleDto, Created, OK|
|F085|`POST /api/project-schedules/{id}/points/{position}`|ContractCommand|—|ContractScheduleDto|
|F086|`POST /api/conversations/saved`|—|—|ConversationDto, OK|
|F087|`PATCH /api/conversations/{id}`|UpdateConversationRequest|—|ConversationDto, OK|
|F088|`POST /api/conversations/{id}/members`|UpdateConversationMembersRequest|—|ConversationDto, OK|
|F089|`POST /api/conversations/{id}/leave`|—|—|OK|
|F090|`POST /api/conversations/{id}/messages/{messageId}/pin`|—|—|List<PinnedMessageDto>, OK|
|F091|`DELETE /api/conversations/{id}/messages/{messageId}/pin`|—|—|List<PinnedMessageDto>, OK|
|F092|`POST /api/conversations/{id}/polls`|CreatePollRequest|—|ConversationMessageDto, Created|
|F093|`POST /api/conversations/{id}/polls/{pollId}/vote`|VotePollRequest|—|ConversationMessageDto, OK|
|F094|`GET /api/conversations/{id}/messages/{messageId}/thread`|—|—|List<ConversationMessageDto>, OK|
|F095|`POST /api/conversations/{id}/messages/{messageId}/thread`|SendChatMessageRequest|—|ConversationMessageDto, Created|
|F096|`POST /api/conversations/{id}/scheduled`|ScheduledMessageRequest|—|ConversationMessageDto, Created|
|F097|`GET /api/conversations/{id}/scheduled`|—|—|List<ConversationMessageDto>, OK|
|F098|`POST /api/conversations/{id}/ai-summary`|—|—|ConversationAiSummaryDto, OK|
|F099|`GET /api/presence`|—|—|List<UserPresenceDto>, OK|
|F100|`POST /api/presence`|UpdatePresenceRequest|—|UserPresenceDto, OK|
|F101|`GET /api/conversations`|—|—|List<ConversationDto>, OK|
|F102|`POST /api/conversations`|CreateConversationRequest|—|ConversationDto, Created или OK|
|F103|`GET /api/conversations/{id}`|—|—|ConversationDto, OK|
|F104|`GET /api/conversations/{id}/messages`|—|after, before, limit|ConversationMessagePageDto, OK|
|F105|`POST /api/conversations/{id}/messages`|SendChatMessageRequest, multipart|—|ConversationMessageDto, Created|
|F106|`POST /api/conversations/{id}/messages/{messageId}/reactions`|ReactionRequest|—|List<ReactionSummaryDto>, OK|
|F107|`POST /api/conversations/{id}/messages/{messageId}/edit`|EditMessageRequest|—|ConversationMessageDto, OK|
|F108|`POST /api/conversations/{id}/messages/{messageId}/revoke`|—|—|ConversationMessageDto, OK|
|F109|`POST /api/conversations/{id}/messages/{messageId}/forward`|ForwardMessageRequest|—|ConversationMessageDto, Created|
|F110|`POST /api/conversations/{id}/read`|MarkChatReadRequest|—|Long, OK|
|F111|`GET /api/conversations/{id}/messages/search`|—|after, limit, q|ConversationMessagePageDto, OK|
|F112|`POST /api/projects/{projectId}/chat`|—|—|ConversationDto, OK|
|F113|`WEBSOCKET /api/conversations/{conversationId}/ws`|—|after, afterEvent|поток JSON ConversationWebSocket|
|F114|`GET /api/demands`|—|—|List<DemandHeaderDto>, OK|
|F115|`POST /api/demands`|CreateDemandRequest|—|DemandDetailDto, Created|
|F116|`POST /api/demands/from-bom`|CreateDemandFromBomRequest|—|DemandDetailDto, Created|
|F117|`GET /api/demands/{id}`|—|—|DemandDetailDto, OK|
|F118|`POST /api/demands/{id}/submit`|SubmitDemandRequest|—|DemandDetailDto, OK|
|F119|`POST /api/demands/{id}/approve`|ApproveDemandRequest|—|DemandDetailDto, OK|
|F120|`POST /api/demands/{id}/cancel`|CancelDemandRequest|—|DemandDetailDto, OK|
|F121|`GET /api/demands/{id}/coverage`|—|—|DemandCoverageDto, OK|
|F122|`POST /api/demands/{id}/mark-paid`|MarkDemandPaidRequest|—|DemandDetailDto, OK|
|F123|`POST /api/demands/{id}/lines/{lineId}/reserve-stock`|ReserveDemandStockRequest|—|DemandDetailDto, OK|
|F124|`POST /api/demands/{id}/place-order`|PlaceDemandOrderRequest|—|DemandDetailDto, OK|
|F125|`GET /api/departments`|—|—|List<DepartmentDto>, OK|
|F126|`POST /api/departments`|CreateDepartmentRequest|—|DepartmentDto, Created|
|F127|`GET /api/departments/{id}`|—|—|DepartmentDto, OK|
|F128|`PUT /api/departments/{id}`|UpdateDepartmentRequest|—|DepartmentDto, OK|
|F129|`POST /api/documents`|CreateDocumentRequest|—|DocumentDto, Created|
|F130|`GET /api/documents`|—|—|List<DocumentDto>, OK|
|F131|`GET /api/documents/{id}`|—|—|DocumentDto, OK|
|F132|`POST /api/documents/{id}/update`|UpdateDocumentRequest|—|DocumentDto, OK|
|F133|`POST /api/documents/{id}/versions`|multipart|—|DocumentVersionDto, Created|
|F134|`POST /api/documents/{id}/versions/{versionId}/approve`|VersionTransitionRequest|—|DocumentVersionDto, OK|
|F135|`POST /api/documents/{id}/versions/{versionId}/activate`|VersionTransitionRequest|—|DocumentVersionDto, OK|
|F136|`POST /api/documents/{id}/versions/{versionId}/cancel`|VersionTransitionRequest|—|DocumentVersionDto, OK|
|F137|`POST /api/documents/{id}/links`|CreateDocumentLinkRequest|—|DocumentLinkDto, Created|
|F138|`DELETE /api/documents/{id}/links/{linkId}`|—|—|DocumentLinkDto, OK|
|F139|`GET /api/document-versions/{versionId}/download`|—|—|DownloadedDocument|
|F140|`GET /api/presence/online`|—|—|OK, OnlineUserDto, PresenceSnapshotDto|
|F141|`GET /api/erp-events/versions`|—|—|OK|
|F142|`WEBSOCKET /api/erp-events/ws`|—|—|поток JSON ErpEventWebSocket|
|F143|`GET /api/tasks/{id}/dependencies`|—|—|List<TaskDependencyDto>, OK|
|F144|`POST /api/tasks/dependencies`|CreateTaskDependencyRequest|—|TaskDependencyDto, Created|
|F145|`DELETE /api/tasks/dependencies/{depId}`|—|—|OK|
|F146|`GET /api/tasks/{id}/links`|—|—|List<TaskObjectLinkDto>, OK|
|F147|`POST /api/tasks/{id}/links`|CreateTaskObjectLinkRequest|—|TaskObjectLinkDto, Created|
|F148|`POST /api/tasks/bulk-action`|BulkTaskActionRequest|—|Int, OK|
|F149|`GET /api/crm/counterparties`|—|kind, search|List<CounterpartyDto>, OK|
|F150|`POST /api/crm/counterparties`|CreateCounterpartyRequest|—|CounterpartyDto, Created|
|F151|`PUT /api/crm/counterparties/{id}`|UpdateCounterpartyRequest|—|CounterpartyDto, OK|
|F152|`POST /api/crm/counterparties/{id}/contacts`|CreateCounterpartyContactRequest|—|CounterpartyContactDto, Created|
|F153|`POST /api/demands/merge`|MergeDemandsRequest|—|Long, Created|
|F154|`GET /api/procurement/plan`|—|—|List<ProcurementPlanItemDto>, OK|
|F155|`GET /api/production/instances/{id}/documents`|—|—|List<InstanceDocumentDto>, OK|
|F156|`POST /api/production/instances/{id}/documents`|AttachInstanceDocumentRequest|—|InstanceDocumentDto, Created|
|F157|`POST /api/production/orders/{id}/materials/{materialId}/substitute`|SubstituteOrderMaterialRequest|—|ProductionOrderMaterialDto, OK|
|F158|`GET /api/documents/templates`|—|—|List<DocumentTemplateDto>, OK|
|F159|`POST /api/documents/templates`|CreateDocumentTemplateRequest|—|DocumentTemplateDto, Created|
|F160|`GET /api/delegations`|—|—|List<DelegationDto>, OK|
|F161|`POST /api/delegations`|CreateDelegationRequest|—|DelegationDto, Created|
|F162|`POST /api/delegations/{id}/revoke`|—|—|OK|
|F163|`GET /api/projects/{id}/change-requests`|—|—|List<ProjectChangeRequestDto>, OK|
|F164|`POST /api/projects/{id}/change-requests`|CreateProjectChangeRequest|—|ProjectChangeRequestDto, Created|
|F165|`GET /api/analytics/print/production-order/{id}`|—|—|String, OK|
|F166|`POST /api/analytics/import/nomenclature`|CsvImportRequest|—|CsvImportResultDto, OK|
|F167|`GET /api/analytics/executive-queues`|—|—|List<DepartmentQueueDto>, OK|
|F168|`GET /api/wms/locations/suggest`|—|warehouseId, nomenclatureId|Long?, OK|
|F169|`GET /health`|—|—|HealthDto, 200/503|
|F170|`GET /api/health`|—|—|HealthDto, 200/503|
|F171|`GET /api/openapi.json`|—|—|OpenAPI JSON|
|F172|`GET /api/wms/nomenclature/{id}/card`|—|—|NomenclatureCardDto, OK|
|F173|`PUT /api/wms/nomenclature/{id}`|UpdateNomenclatureRequest|—|NomenclatureCardDto, OK|
|F174|`GET /api/wms/nomenclature/{id}/stock-history`|—|days|List<NomenclatureStockPointDto>, OK|
|F175|`GET /api/wms/nomenclature/{id}/movements`|—|—|NomenclatureMovementsPageDto, OK|
|F176|`GET /api/wms/nomenclature/{id}/reservations`|—|—|List<NomenclatureReservationRowDto>, OK|
|F177|`GET /api/wms/nomenclature/{id}/usage`|—|—|NomenclatureUsageDto, OK|
|F178|`GET /api/wms/nomenclature/{id}/history`|—|—|List<NomenclatureHistoryEntryDto>, OK|
|F179|`GET /api/wms/nomenclature/{id}/documents`|—|—|List<DocumentDto>, OK|
|F180|`GET /api/wms/nomenclature-categories`|—|—|List<NomenclatureCategoryDto>, OK|
|F181|`POST /api/wms/nomenclature-categories`|CreateNomenclatureCategoryRequest|—|NomenclatureCategoryDto, Created|
|F182|`PUT /api/wms/nomenclature-categories/{categoryId}`|UpdateNomenclatureCategoryRequest|—|NomenclatureCategoryDto, OK|
|F183|`GET /api/notifications`|—|after, before, limit|NotificationPageDto, OK|
|F184|`POST /api/notifications/{id}/read`|—|—|NotificationDto, OK|
|F185|`POST /api/notifications/read-all`|—|—|Int, OK|
|F186|`WEBSOCKET /api/notifications/ws`|—|after|поток JSON NotificationWebSocket|
|F187|`GET /api/permissions`|—|—|List<PermissionDto>, OK|
|F188|`POST /api/permissions`|CreatePermissionWithRoleRequest, CreatePermissionRequest|—|PermissionDto, Created|
|F189|`DELETE /api/permissions/{id}`|—|—|NoContent|
|F190|`GET /api/production/orders/{id}/materials`|—|—|List<ProductionOrderMaterialDto>, OK|
|F191|`POST /api/production/orders/{id}/materials/init-from-bom`|—|—|List<ProductionOrderMaterialDto>, OK|
|F192|`POST /api/production/orders/{id}/materials/{materialId}/allocate`|AllocateProductionMaterialRequest|—|ProductionOrderMaterialDto, OK|
|F193|`POST /api/production/orders/{id}/materials/{materialId}/consume`|ConsumeProductionMaterialRequest|—|ProductionOrderMaterialDto, OK|
|F194|`GET /api/production/orders/{id}/engineering-changes`|—|—|List<EngineeringChangeImpactDto>, OK|
|F195|`POST /api/production/orders/{id}/engineering-changes`|CreateEngineeringChangeRequest|—|EngineeringChangeImpactDto, Created|
|F196|`POST /api/production/engineering-changes/{changeId}/decide`|DecideEngineeringChangeRequest|—|EngineeringChangeImpactDto, OK|
|F197|`GET /api/production/nonconformities`|—|objectType, objectId, status|List<NonconformityDto>, OK|
|F198|`POST /api/production/nonconformities`|CreateNonconformityRequest|—|NonconformityDto, Created|
|F199|`POST /api/production/nonconformities/{id}/transition`|TransitionNonconformityRequest|—|NonconformityDto, OK|
|F200|`POST /api/production/orders`|CreateProductionOrderRequest|—|ProductionOrderDto, Created|
|F201|`GET /api/production/orders`|—|projectId, productModelId, status|List<ProductionOrderDto>, OK|
|F202|`GET /api/production/orders/{id}`|—|—|ProductionOrderDto, OK|
|F203|`POST /api/production/orders/{id}/plan`|ProductionOrderActionRequest|—|ProductionOrderDto, OK|
|F204|`POST /api/production/orders/{id}/start`|ProductionOrderActionRequest|—|ProductionOrderDto, OK|
|F205|`POST /api/production/orders/{id}/hold`|ProductionOrderActionRequest|—|ProductionOrderDto, OK|
|F206|`POST /api/production/orders/{id}/resume`|ProductionOrderActionRequest|—|ProductionOrderDto, OK|
|F207|`POST /api/production/orders/{id}/complete`|CompleteProductionOrderRequest|—|ProductionOrderDto, OK|
|F208|`POST /api/production/orders/{id}/close`|ProductionOrderActionRequest|—|ProductionOrderDto, OK|
|F209|`POST /api/production/orders/{id}/cancel`|CancelProductionOrderRequest|—|ProductionOrderDto, OK|
|F210|`GET /api/production/orders/{id}/instances`|—|—|List<ProductInstanceDto>, OK|
|F211|`POST /api/production/orders/{id}/stages/{stageId}/start`|ProductionStageActionRequest|—|ProductionOrderDto, OK|
|F212|`POST /api/production/orders/{id}/stages/{stageId}/complete`|ProductionStageActionRequest|—|ProductionOrderDto, OK|
|F213|`POST /api/production/orders/{id}/stages/{stageId}/skip`|ProductionStageActionRequest|—|ProductionOrderDto, OK|
|F214|`GET /api/production/instances/{id}`|—|—|ProductInstanceDetailDto, OK|
|F215|`POST /api/production/instances/{id}/tests`|RecordInstanceTestRequest|—|ProductInstanceDetailDto, Created|
|F216|`POST /api/production/instances/{id}/remarks`|RecordInstanceRemarkRequest|—|ProductInstanceDetailDto, Created|
|F217|`POST /api/production/instances/{id}/software`|AddInstanceSoftwareRequest|—|ProductInstanceDetailDto, Created|
|F218|`POST /api/production/instances/{id}/remarks/{remarkId}/resolve`|—|—|ProductInstanceDetailDto, OK|
|F219|`POST /api/production/instances/{id}/accept`|—|—|ProductInstanceDetailDto, OK|
|F220|`POST /api/production/instances/{id}/ship`|—|—|ProductInstanceDetailDto, OK|
|F221|`GET /api/projects/{projectId}/stages`|—|status|List<ProjectStageDto>, OK|
|F222|`POST /api/projects/{projectId}/stages`|CreateProjectStageRequest|—|ProjectStageDto, Created|
|F223|`GET /api/projects/{projectId}/milestones`|—|stageId, status|List<ProjectMilestoneDto>, OK|
|F224|`POST /api/projects/{projectId}/milestones`|CreateProjectMilestoneRequest|—|ProjectMilestoneDto, Created|
|F225|`GET /api/projects/{projectId}/risks`|—|status|List<ProjectRiskDto>, OK|
|F226|`POST /api/projects/{projectId}/risks`|CreateProjectRiskRequest|—|ProjectRiskDto, Created|
|F227|`GET /api/projects/{projectId}/plan-summary`|—|—|ProjectPlanSummaryDto, OK|
|F228|`GET /api/project-stages/{id}`|—|—|ProjectStageDto, OK|
|F229|`PUT /api/project-stages/{id}`|UpdateProjectStageRequest|—|ProjectStageDto, OK|
|F230|`POST /api/project-stages/{id}/start`|ProjectStageCommandRequest|—|ProjectStageDto, OK|
|F231|`POST /api/project-stages/{id}/complete`|ProjectStageCommandRequest|—|ProjectStageDto, OK|
|F232|`POST /api/project-stages/{id}/cancel`|ProjectStageCommandRequest|—|ProjectStageDto, OK|
|F233|`DELETE /api/project-stages/{id}`|—|version|NoContent|
|F234|`PUT /api/project-milestones/{id}`|UpdateProjectMilestoneRequest|—|ProjectMilestoneDto, OK|
|F235|`POST /api/project-milestones/{id}/reach`|ProjectMilestoneCommandRequest|—|ProjectMilestoneDto, OK|
|F236|`POST /api/project-milestones/{id}/miss`|ProjectMilestoneCommandRequest|—|ProjectMilestoneDto, OK|
|F237|`DELETE /api/project-milestones/{id}`|—|version|NoContent|
|F238|`PUT /api/project-risks/{id}`|UpdateProjectRiskRequest|—|ProjectRiskDto, OK|
|F239|`POST /api/project-risks/{id}/mitigate`|ProjectMilestoneCommandRequest|—|ProjectRiskDto, OK|
|F240|`POST /api/project-risks/{id}/reopen`|ProjectMilestoneCommandRequest|—|ProjectRiskDto, OK|
|F241|`POST /api/project-risks/{id}/close`|CloseProjectRiskRequest|—|ProjectRiskDto, OK|
|F242|`DELETE /api/project-risks/{id}`|—|version|NoContent|
|F243|`GET /api/projects`|—|—|List<ProjectDto>, OK|
|F244|`POST /api/projects`|CreateProjectRequest|—|ProjectDto, Created|
|F245|`GET /api/projects/{id}`|—|—|ProjectDto, OK|
|F246|`POST /api/projects/{id}/open`|OpenProjectRequest|—|ProjectDto, OK|
|F247|`POST /api/projects/{id}/close`|CloseProjectRequest|—|ProjectDto, OK|
|F248|`GET /api/projects/{id}/summary`|—|—|ProjectSummaryDto, OK|
|F249|`GET /api/projects/{id}/history`|—|limit|List<ProjectHistoryEntryDto>, OK|
|F250|`GET /api/projects/{id}/tasks`|—|status|List<TaskDto>, OK|
|F251|`GET /api/projects/{id}/demands`|—|—|List<DemandHeaderDto>, OK|
|F252|`GET /api/projects/{id}/supply-overview`|—|—|ProjectSupplyOverviewDto, OK|
|F253|`POST /api/projects/{id}/handoff-specification`|HandoffProjectSpecRequest|—|DemandDetailDto, Created|
|F254|`GET /api/projects/{id}/documents`|—|—|List<DocumentDto>, OK|
|F255|`POST /api/projects/{id}/members`|AddProjectMemberRequest|—|ProjectDto, OK|
|F256|`DELETE /api/projects/{id}/members/{userId}`|—|—|ProjectDto, OK|
|F257|`GET /api/purchase-orders`|—|supplierId, responsibleId, status|List<PurchaseOrderDto>, OK|
|F258|`POST /api/purchase-orders`|CreatePurchaseOrderRequest|—|CommandResponse|
|F259|`GET /api/purchase-orders/{id}`|—|—|PurchaseOrderDto, OK|
|F260|`PUT /api/purchase-orders/{id}`|UpdatePurchaseOrderRequest|—|PurchaseOrderDto, OK|
|F261|`POST /api/purchase-orders/{id}/submit`|PurchaseOrderActionRequest|—|CommandResponse|
|F262|`POST /api/purchase-orders/{id}/approve`|PurchaseOrderActionRequest|—|CommandResponse|
|F263|`POST /api/purchase-orders/{id}/send`|PurchaseOrderActionRequest|—|CommandResponse|
|F264|`POST /api/purchase-orders/{id}/close`|PurchaseOrderActionRequest|—|CommandResponse|
|F265|`POST /api/purchase-orders/{id}/cancel`|CancelPurchaseOrderRequest|—|CommandResponse|
|F266|`POST /api/purchase-orders/{id}/mark-paid`|MarkDemandPaidRequest|—|PurchaseOrderDto, OK|
|F267|`GET /api/purchase-orders/{id}/history`|—|—|List<PurchaseOrderHistoryDto>, OK|
|F268|`GET /api/purchase-orders/{id}/deliveries`|—|—|List<PurchaseDeliveryDto>, OK|
|F269|`POST /api/purchase-orders/{id}/deliveries`|CreatePurchaseDeliveryRequest|—|CommandResponse|
|F270|`GET /api/purchase-deliveries`|—|—|List<PurchaseDeliveryDto>, OK|
|F271|`POST /api/purchase-deliveries/{id}/cancel`|CancelPurchaseDeliveryRequest|—|CommandResponse|
|F272|`GET /api/push/public-key`|—|—|PushPublicKeyResponse, OK|
|F273|`POST /api/push/subscriptions`|PushSubscriptionRequest|—|PushSubscriptionResponse, Created или 503|
|F274|`DELETE /api/push/subscriptions`|DeletePushSubscriptionRequest|—|DeletePushSubscriptionResponse, OK|
|F275|`GET /api/wms/receipts`|—|warehouseId, purchaseOrderId, status|List<ReceiptDto>, OK|
|F276|`POST /api/wms/receipts`|CreateReceiptRequest|—|ReceiptDto, Created|
|F277|`GET /api/wms/receipts/expected`|—|purchaseOrderId|List<ExpectedReceiptLineDto>, OK|
|F278|`POST /api/wms/receipts/quick-receive-order`|QuickReceiveOrderRequest|—|ReceiptDto, OK|
|F279|`POST /api/wms/receipts/receive-order`|ReceiveOrderItemsRequest|—|ReceiptDto, OK|
|F280|`GET /api/wms/receipts/{id}`|—|—|ReceiptDto, OK|
|F281|`PUT /api/wms/receipts/{id}/acceptance`|AcceptReceiptLinesRequest|—|ReceiptDto, OK|
|F282|`POST /api/wms/receipts/{id}/post`|PostReceiptRequest|—|ReceiptDto, OK|
|F283|`POST /api/wms/receipts/{id}/links`|LinkReceiptRequest|—|ReceiptDto, OK|
|F284|`GET /api/wms/receipts/{id}/qc`|—|—|ReceiptQcDto, OK|
|F285|`POST /api/wms/receipts/{id}/qc`|InspectReceiptQcRequest|—|ReceiptQcDto, OK|
|F286|`GET /api/wms/expected-receipts`|—|purchaseOrderId|List<ExpectedReceiptLineDto>, OK|
|F287|`GET /api/roles`|—|—|List<RoleDto>, OK|
|F288|`POST /api/roles`|CreateRoleRequest|—|RoleDto, Created|
|F289|`GET /api/roles/{id}`|—|—|RoleDto, OK|
|F290|`PUT /api/roles/{id}`|UpdateRoleRequest|—|RoleDto, OK|
|F291|`DELETE /api/roles/{id}`|—|—|NoContent|
|F292|`GET /api/search`|—|q, limit|SearchResponse, OK|
|F293|`GET /api/supplier-claims`|—|status|List<SupplierClaimDto>, OK|
|F294|`POST /api/supplier-claims`|CreateSupplierClaimRequest|—|SupplierClaimDto, Created|
|F295|`GET /api/supplier-claims/{id}`|—|—|SupplierClaimDto, OK|
|F296|`POST /api/supplier-claims/{id}/transition`|TransitionSupplierClaimRequest|—|SupplierClaimDto, OK|
|F297|`GET /api/supplier-invoices`|—|status, supplierId, purchaseOrderId|List<SupplierInvoiceDto>, OK|
|F298|`POST /api/supplier-invoices`|SupplierInvoiceInput|—|SupplierInvoiceDto, Created|
|F299|`GET /api/supplier-invoices/{id}`|—|—|SupplierInvoiceDto, OK|
|F300|`PUT /api/supplier-invoices/{id}`|UpdateSupplierInvoiceRequest|—|SupplierInvoiceDto, OK|
|F301|`GET /api/supplier-invoices/{id}/check`|—|—|SupplierInvoiceCheckDto, OK|
|F302|`POST /api/supplier-invoices/{id}/confirm-check`|ConfirmSupplierInvoiceCheckRequest|—|SupplierInvoiceDto, OK|
|F303|`POST /api/supplier-invoices/{id}/reopen`|SupplierInvoiceActionRequest|—|SupplierInvoiceDto, OK|
|F304|`POST /api/supplier-invoices/{id}/cancel`|CancelSupplierInvoiceRequest|—|SupplierInvoiceDto, OK|
|F305|`POST /api/supplier-invoices/{id}/receipt`|CreateReceiptFromInvoiceRequest|—|ReceiptDto, Created|
|F306|`GET /api/supplier-invoices/{id}/history`|—|—|List<SupplierInvoiceHistoryDto>, OK|
|F307|`POST /api/supplier-invoices/parse-pdf`|multipart|documentId|SupplierInvoiceAutofillDto, OK|
|F308|`GET /api/supplier-invoices/{id}/preview`|—|raw|SupplierInvoicePreviewDto, OK|
|F309|`GET /api/supplier-invoices/{id}/file`|—|—|InvoiceFile|
|F310|`GET /api/suppliers`|—|search, verificationStatus, archived|List<SupplierDto>, OK|
|F311|`POST /api/suppliers`|CreateSupplierRequest|—|CommandResponse|
|F312|`GET /api/suppliers/{id}`|—|—|SupplierCardDto, OK|
|F313|`PUT /api/suppliers/{id}`|UpdateSupplierRequest|—|SupplierDto, OK|
|F314|`POST /api/suppliers/{id}/verification`|SupplierVerificationRequest|—|CommandResponse|
|F315|`POST /api/suppliers/{id}/archive`|—|version|SupplierDto, OK|
|F316|`POST /api/suppliers/{id}/restore`|—|version|SupplierDto, OK|
|F317|`POST /api/suppliers/{id}/contacts`|AddSupplierContactRequest|—|SupplierCardDto, OK|
|F318|`POST /api/suppliers/{id}/addresses`|AddSupplierAddressRequest|—|SupplierCardDto, OK|
|F319|`POST /api/suppliers/{id}/documents`|AddSupplierDocumentRequest|—|SupplierCardDto, OK|
|F320|`PUT /api/suppliers/{id}/categories`|SetSupplierCategoriesRequest|—|SupplierCardDto, OK|
|F321|`GET /api/suppliers/offers/{id}/invoice-file`|—|—|OfferInvoiceFile|
|F322|`POST /api/suppliers/offers/{id}/return-for-revision`|ReturnOfferForRevisionRequest|—|SupplierOfferDto, OK|
|F323|`GET /api/supplier-categories`|—|—|List<SupplierCategoryDto>, OK|
|F324|`POST /api/supplier-categories`|CreateSupplierCategoryRequest|—|SupplierCategoryDto, Created|
|F325|`GET /api/supplier-offers`|—|demandId, supplierId, status|List<SupplierOfferDto>, OK|
|F326|`POST /api/supplier-offers`|CreateSupplierOfferRequest|—|CommandResponse|
|F327|`GET /api/supplier-offers/{id}`|—|—|SupplierOfferDto, OK|
|F328|`PUT /api/supplier-offers/{id}`|UpdateSupplierOfferRequest|—|SupplierOfferDto, OK|
|F329|`POST /api/supplier-offers/{id}/status`|SupplierOfferStatusRequest|—|CommandResponse|
|F330|`POST /api/supplier-offers/{id}/select`|SelectSupplierOfferRequest|—|CommandResponse|
|F331|`POST /api/supplier-offers/{id}/clear-selection`|—|version|SupplierOfferDto, OK|
|F332|`GET /api/supplier-offers/{id}/history`|—|—|List<SupplierOfferHistoryDto>, OK|
|F333|`GET /api/demands/{demandId}/supplier-offers/comparison`|—|—|SupplierOfferComparisonDto, OK|
|F334|`GET /api/tasks`|—|—|List<TaskDto>, OK|
|F335|`POST /api/tasks`|CreateTaskRequest|—|TaskDto, Created|
|F336|`GET /api/tasks/{id}`|—|—|TaskDto, OK|
|F337|`POST /api/tasks/{id}/assign`|AssignTaskRequest|—|TaskDto, OK|
|F338|`POST /api/tasks/{id}/accept`|TaskCommandRequest|—|TaskDto, OK|
|F339|`POST /api/tasks/{id}/start`|TaskCommandRequest|—|TaskDto, OK|
|F340|`POST /api/tasks/{id}/result`|SubmitResultRequest|—|TaskDto, OK|
|F341|`POST /api/tasks/{id}/send-to-review`|TaskCommandRequest|—|TaskDto, OK|
|F342|`POST /api/tasks/{id}/review`|ReviewTaskRequest|—|TaskDto, OK|
|F343|`POST /api/tasks/{id}/close`|TaskCommandRequest|—|TaskDto, OK|
|F344|`POST /api/tasks/{id}/block`|BlockTaskRequest|—|TaskDto, OK|
|F345|`POST /api/tasks/{id}/unblock`|TaskCommandRequest|—|TaskDto, OK|
|F346|`POST /api/tasks/{id}/reopen`|ReopenTaskRequest|—|TaskDto, OK|
|F347|`POST /api/tasks/{id}/cancel`|CancelTaskRequest|—|TaskDto, OK|
|F348|`GET /api/chat/workspace`|—|kind, filter, limit, query, cursor|ConversationListPageDto, OK|
|F349|`POST /api/chat/workspace/{kind}/{id}/state`|ConversationDialogStateRequest|—|ConversationListItemDto, OK|
|F350|`GET /api/users`|—|—|List<UserDto>, OK|
|F351|`POST /api/users`|CreateUserRequest|—|UserDto, Created|
|F352|`GET /api/users/options`|—|—|List<UserOptionDto>, OK|
|F353|`PUT /api/users/me`|UpdateOwnProfileRequest|—|UserDto, OK|
|F354|`GET /api/users/{id}`|—|—|UserDto, OK|
|F355|`PUT /api/users/{id}`|UpdateUserRequest|—|UserDto, OK|
|F356|`PUT /api/users/{id}/active`|SetActiveRequest|—|UserDto, OK|
|F357|`POST /api/users/{id}/reset-password`|AdminResetPasswordRequest|—|UserDto, OK|
|F358|`POST /api/wms/inventories`|CreateInventoryRequest|—|CommandResponse|
|F359|`GET /api/wms/inventories`|—|warehouseId, status|List<InventoryDto>, OK|
|F360|`GET /api/wms/inventories/{id}`|—|—|InventoryDto, OK|
|F361|`POST /api/wms/inventories/{id}/book`|InventoryActionRequest|—|CommandResponse|
|F362|`POST /api/wms/inventories/{id}/counts`|SubmitInventoryCountsRequest|—|CommandResponse|
|F363|`POST /api/wms/inventories/{id}/approve`|InventoryActionRequest|—|CommandResponse|
|F364|`POST /api/wms/inventories/{id}/post`|InventoryActionRequest|—|CommandResponse|
|F365|`POST /api/wms/inventories/{id}/pause`|InventoryActionRequest|—|CommandResponse|
|F366|`POST /api/wms/inventories/{id}/resume`|InventoryActionRequest|—|CommandResponse|
|F367|`POST /api/wms/inventories/{id}/cancel`|CancelInventoryRequest|—|CommandResponse|
|F368|`POST /api/wms/issues`|CreateIssueOrderRequest|—|CommandResponse|
|F369|`GET /api/wms/issues`|—|warehouseId, status|List<IssueOrderDto>, OK|
|F370|`GET /api/wms/issues/{id}`|—|—|IssueOrderDto, OK|
|F371|`POST /api/wms/issues/{id}/picks`|PickIssueRequest|—|CommandResponse|
|F372|`POST /api/wms/issues/{id}/issue`|IssueActionRequest|—|CommandResponse|
|F373|`POST /api/wms/issues/{id}/confirm`|IssueActionRequest|—|CommandResponse|
|F374|`POST /api/wms/issues/{id}/refuse`|RefuseIssueRequest|—|CommandResponse|
|F375|`POST /api/wms/issues/{id}/cancel`|IssueActionRequest|—|CommandResponse|
|F376|`POST /api/wms/returns`|CreateReturnOrderRequest|—|CommandResponse|
|F377|`GET /api/wms/returns`|—|warehouseId, status|List<ReturnOrderDto>, OK|
|F378|`GET /api/wms/returns/{id}`|—|—|ReturnOrderDto, OK|
|F379|`POST /api/wms/returns/{id}/receive`|ReturnActionRequest|—|CommandResponse|
|F380|`POST /api/wms/returns/{id}/lines/{lineId}/inspect`|InspectReturnLineRequest|—|CommandResponse|
|F381|`POST /api/wms/warehouses`|CreateWarehouseRequest|—|WarehouseDto, Created|
|F382|`GET /api/wms/warehouses`|—|—|List<WarehouseDto>, OK|
|F383|`POST /api/wms/locations`|CreateStorageLocationRequest|—|StorageLocationDto, Created|
|F384|`GET /api/wms/warehouses/{id}/locations`|—|—|List<StorageLocationDto>, OK|
|F385|`POST /api/wms/nomenclature`|CreateNomenclatureRequest|—|NomenclatureDto, Created|
|F386|`GET /api/wms/nomenclature`|—|—|List<NomenclatureDto>, OK|
|F387|`GET /api/wms/nomenclature/{id}/details`|—|—|NomenclatureDetailsDto, OK|
|F388|`POST /api/wms/nomenclature/{id}/archive`|—|—|NomenclatureDto, OK|
|F389|`PUT /api/wms/nomenclature/{id}/thresholds`|UpdateNomenclatureThresholdsRequest|—|NomenclatureDto, OK|
|F390|`GET /api/wms/nomenclature/by-barcode/{code}`|—|—|NomenclatureDto, OK|
|F391|`POST /api/wms/nomenclature/{id}/barcodes`|CreateNomenclatureBarcodeRequest|—|NomenclatureDto, Created|
|F392|`DELETE /api/wms/nomenclature/{id}/barcodes/{barcodeId}`|—|—|NomenclatureDto, OK|
|F393|`GET /api/wms/nomenclature/{id}/unit-conversions`|—|—|List<NomenclatureUnitConversionDto>, OK|
|F394|`POST /api/wms/nomenclature/{id}/unit-conversions`|CreateUnitConversionRequest|—|NomenclatureUnitConversionDto, Created|
|F395|`DELETE /api/wms/nomenclature/{id}/unit-conversions/{conversionId}`|—|—|List<NomenclatureUnitConversionDto>, OK|
|F396|`DELETE /api/wms/nomenclature/{id}/analogs/{analogId}`|—|—|List<NomenclatureAnalogDto>, OK|
|F397|`GET /api/wms/nomenclature/{id}/analogs`|—|—|List<NomenclatureAnalogDto>, OK|
|F398|`POST /api/wms/nomenclature/{id}/analogs`|CreateNomenclatureAnalogRequest|—|List<NomenclatureAnalogDto>, Created|
|F399|`GET /api/wms/stock`|—|warehouseId, nomenclatureId, locationId|List<StockBalanceDto>, OK|
|F400|`GET /api/wms/movements`|—|warehouseId, nomenclatureId, type, limit|List<StockMovementDto>, OK|
|F401|`GET /api/wms/reports/low-stock`|—|—|List<LowStockItemDto>, OK|
|F402|`GET /api/wms/lots`|—|nomenclatureId|List<LotDto>, OK|
|F403|`GET /api/wms/serials`|—|nomenclatureId|List<SerialItemDto>, OK|
|F404|`PATCH /api/wms/serials/{id}/calibration`|UpdateSerialCalibrationRequest|—|SerialItemDto, OK|
|F405|`GET /api/wms/suggest-location`|—|warehouseId, nomenclatureId|SuggestLocationDto, OK|
|F406|`POST /api/wms/reservations`|CreateReservationRequest|—|ReservationDto, Created|
|F407|`GET /api/wms/reservations`|—|warehouseId, nomenclatureId, status|List<ReservationDto>, OK|
|F408|`GET /api/wms/reservations/{id}`|—|—|ReservationDto, OK|
|F409|`POST /api/wms/reservations/{id}/release`|ReleaseReservationRequest|—|ReservationDto, OK|
|F410|`POST /api/wms/transfers`|CreateTransferRequest|—|CommandResponse|
|F411|`GET /api/wms/transfers`|—|warehouseId, nomenclatureId, status|List<TransferDto>, OK|
|F412|`GET /api/wms/transfers/{id}`|—|—|TransferDto, OK|
|F413|`POST /api/wms/transfers/{id}/ship`|ShipTransferRequest|—|CommandResponse|
|F414|`POST /api/wms/transfers/{id}/in-transit`|MarkTransferInTransitRequest|—|CommandResponse|
|F415|`POST /api/wms/transfers/{id}/receive`|ReceiveTransferRequest|—|CommandResponse|
|F416|`POST /api/wms/transfers/{id}/cancel`|CancelTransferRequest|—|CommandResponse|
|F417|`POST /api/wms/write-offs`|CreateWriteOffRequest|—|CommandResponse|
|F418|`GET /api/wms/write-offs`|—|warehouseId, status|List<WriteOffDto>, OK|
|F419|`GET /api/wms/write-offs/{id}`|—|—|WriteOffDto, OK|
|F420|`POST /api/wms/write-offs/{id}/post`|WriteOffActionRequest|—|CommandResponse|
|F421|`POST /api/wms/write-offs/{id}/cancel`|CancelWriteOffRequest|—|CommandResponse|
|F422|`GET /api/wms/write-off-limit/{warehouseId}`|—|—|WriteOffLimitDto, OK|
|F423|`PUT /api/wms/write-off-limit/{warehouseId}`|SetWriteOffLimitRequest|—|WriteOffLimitDto, OK|

