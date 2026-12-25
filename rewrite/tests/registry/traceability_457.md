# Реестр прослеживаемости и паритета (457 ID)

Сгенерировано автоматически из `docs/rewrite/19_TRACEABILITY_MATRIX.md`, `03_FEATURE_PARITY_MATRIX.md`, `15_DEVELOPMENT_BACKLOG.md`, `CONTRACTS.md`, `08_UI_UX_SPECIFICATION.md`.
Скрипт генерации: [build_registry.py](../scripts/build_registry.py).

> **Правило честности:** ни один ID не помечается `VERIFIED` / готовым без протокола `T-<ID>`, файла доказательства `rewrite/tests/parity/<ID>/<case>/manifest.json` и нулевого необъяснённого diff.

## Сводка

- Всего ID: **457**
- По типам: `F` = 423, `B` = 4, `U` = 30
- По приоритетам (15): `P0` = 268, `P1` = 189
- По волнам (14): W1 = 62, W2 = 215, W3 = 93, W4 = 87
- Подтверждённых (`VERIFIED`): **0** / 457
- Непроверенных (`UNVERIFIED`): **457** / 457

## Распределение по владельцам (05)

|Владелец|Количество|
|---|---|
|approval|11|
|catalog|11|
|chat|44|
|crm|24|
|dms|21|
|iam|26|
|planning|54|
|platform|65|
|procurement|43|
|production|50|
|ui|30|
|wms|78|

## Полный реестр

|ID|Тип|Владелец|Волна|Приор.|Метод и цель v1|Тест|Приёмка|Статус|Паритет|Источник|
|---|---|---|---|---|---|---|---|---|---|---|
|F001|F|platform|W4|P1|`GET /api/v1/analytics/summary`|T-F001|AC-F001|NOT_STARTED|UNVERIFIED|AnalyticsRoutes:19|
|F002|F|platform|W4|P1|`GET /api/v1/analytics/calendar`|T-F002|AC-F002|NOT_STARTED|UNVERIFIED|AnalyticsRoutes:23|
|F003|F|platform|W4|P1|`GET /api/v1/analytics/export/{domain}.csv`|T-F003|AC-F003|NOT_STARTED|UNVERIFIED|AnalyticsRoutes:27|
|F004|F|platform|W4|P1|`GET /api/v1/document-templates`|T-F004|AC-F004|NOT_STARTED|UNVERIFIED|AnalyticsRoutes:41|
|F005|F|platform|W4|P0|`POST /api/v1/document-templates`|T-F005|AC-F005|NOT_STARTED|UNVERIFIED|AnalyticsRoutes:45|
|F006|F|approval|W2|P0|`POST /api/v1/approvals/templates`|T-F006|AC-F006|NOT_STARTED|UNVERIFIED|ApprovalRoutes:18|
|F007|F|approval|W2|P1|`GET /api/v1/approvals/templates`|T-F007|AC-F007|NOT_STARTED|UNVERIFIED|ApprovalRoutes:24|
|F008|F|approval|W2|P1|`GET /api/v1/approvals/templates/{id}`|T-F008|AC-F008|NOT_STARTED|UNVERIFIED|ApprovalRoutes:29|
|F009|F|approval|W2|P0|`POST /api/v1/approvals/routes`|T-F009|AC-F009|NOT_STARTED|UNVERIFIED|ApprovalRoutes:35|
|F010|F|approval|W2|P1|`GET /api/v1/approvals/routes`|T-F010|AC-F010|NOT_STARTED|UNVERIFIED|ApprovalRoutes:41|
|F011|F|approval|W2|P1|`GET /api/v1/approvals/my-queue`|T-F011|AC-F011|NOT_STARTED|UNVERIFIED|ApprovalRoutes:52|
|F012|F|approval|W2|P1|`GET /api/v1/approvals/routes/{id}`|T-F012|AC-F012|NOT_STARTED|UNVERIFIED|ApprovalRoutes:56|
|F013|F|approval|W2|P0|`POST /api/v1/approvals/routes/{id}/decisions`|T-F013|AC-F013|NOT_STARTED|UNVERIFIED|ApprovalRoutes:62|
|F014|F|approval|W2|P0|`POST /api/v1/approvals/routes/{id}/cancel`|T-F014|AC-F014|NOT_STARTED|UNVERIFIED|ApprovalRoutes:70|
|F015|F|approval|W2|P0|`POST /api/v1/approvals/routes/{id}/stages/{stageId}/assignees`|T-F015|AC-F015|NOT_STARTED|UNVERIFIED|ApprovalRoutes:78|
|F016|F|approval|W2|P0|`DELETE /api/v1/approvals/routes/{id}/stages/{stageId}/assignees/{assigneeId}`|T-F016|AC-F016|NOT_STARTED|UNVERIFIED|ApprovalRoutes:88|
|F017|F|platform|W4|P0|`GET /api/v1/assistant/oauth/callback`|T-F017|AC-F017|NOT_STARTED|UNVERIFIED|AssistantRoutes:19|
|F018|F|platform|W4|P1|`GET /api/v1/assistant/status`|T-F018|AC-F018|NOT_STARTED|UNVERIFIED|AssistantRoutes:58|
|F019|F|platform|W4|P1|`GET /api/v1/assistant/models`|T-F019|AC-F019|NOT_STARTED|UNVERIFIED|AssistantRoutes:62|
|F020|F|platform|W4|P1|`GET /api/v1/assistant/settings`|T-F020|AC-F020|NOT_STARTED|UNVERIFIED|AssistantRoutes:66|
|F021|F|platform|W4|P0|`PUT /api/v1/assistant/settings`|T-F021|AC-F021|NOT_STARTED|UNVERIFIED|AssistantRoutes:70|
|F022|F|platform|W4|P0|`POST /api/v1/assistant/oauth/device/start`|T-F022|AC-F022|NOT_STARTED|UNVERIFIED|AssistantRoutes:75|
|F023|F|platform|W4|P0|`POST /api/v1/assistant/oauth/device/poll`|T-F023|AC-F023|NOT_STARTED|UNVERIFIED|AssistantRoutes:79|
|F024|F|platform|W4|P0|`POST /api/v1/assistant/oauth/start`|T-F024|AC-F024|NOT_STARTED|UNVERIFIED|AssistantRoutes:87|
|F025|F|platform|W4|P0|`POST /api/v1/assistant/oauth/exchange`|T-F025|AC-F025|NOT_STARTED|UNVERIFIED|AssistantRoutes:91|
|F026|F|platform|W4|P0|`POST /api/v1/assistant/oauth/disconnect`|T-F026|AC-F026|NOT_STARTED|UNVERIFIED|AssistantRoutes:99|
|F027|F|platform|W4|P1|`GET /api/v1/assistant/conversations`|T-F027|AC-F027|NOT_STARTED|UNVERIFIED|AssistantRoutes:103|
|F028|F|platform|W4|P1|`GET /api/v1/assistant/conversations/{id}`|T-F028|AC-F028|NOT_STARTED|UNVERIFIED|AssistantRoutes:107|
|F029|F|platform|W4|P0|`DELETE /api/v1/assistant/conversations/{id}`|T-F029|AC-F029|NOT_STARTED|UNVERIFIED|AssistantRoutes:113|
|F030|F|platform|W4|P0|`POST /api/v1/assistant/chat`|T-F030|AC-F030|NOT_STARTED|UNVERIFIED|AssistantRoutes:120|
|F031|F|platform|W4|P0|`POST /api/v1/assistant/confirm-draft`|T-F031|AC-F031|NOT_STARTED|UNVERIFIED|AssistantRoutes:126|
|F032|F|dms|W1|P1|`GET /api/v1/tasks/{taskId}/attachments`|T-F032|AC-F032|NOT_STARTED|UNVERIFIED|AttachmentRoutes:20|
|F033|F|dms|W1|P0|`POST /api/v1/tasks/{taskId}/attachments`|T-F033|AC-F033|NOT_STARTED|UNVERIFIED|AttachmentRoutes:27|
|F034|F|dms|W1|P1|`GET /api/v1/projects/{projectId}/attachments`|T-F034|AC-F034|NOT_STARTED|UNVERIFIED|AttachmentRoutes:38|
|F035|F|dms|W1|P0|`POST /api/v1/projects/{projectId}/attachments`|T-F035|AC-F035|NOT_STARTED|UNVERIFIED|AttachmentRoutes:45|
|F036|F|dms|W1|P1|`GET /api/v1/wms/nomenclature/{nomenclatureId}/attachments`|T-F036|AC-F036|NOT_STARTED|UNVERIFIED|AttachmentRoutes:57|
|F037|F|dms|W1|P0|`POST /api/v1/wms/nomenclature/{nomenclatureId}/attachments`|T-F037|AC-F037|NOT_STARTED|UNVERIFIED|AttachmentRoutes:64|
|F038|F|dms|W1|P1|`GET /api/v1/contract-points/{id}/attachments`|T-F038|AC-F038|NOT_STARTED|UNVERIFIED|AttachmentRoutes:74|
|F039|F|dms|W1|P0|`POST /api/v1/contract-points/{id}/attachments`|T-F039|AC-F039|NOT_STARTED|UNVERIFIED|AttachmentRoutes:79|
|F040|F|dms|W1|P1|`GET /api/v1/attachments/{id}`|T-F040|AC-F040|NOT_STARTED|UNVERIFIED|AttachmentRoutes:89|
|F041|F|dms|W1|P0|`DELETE /api/v1/attachments/{id}`|T-F041|AC-F041|NOT_STARTED|UNVERIFIED|AttachmentRoutes:105|
|F042|F|platform|W1|P1|`GET /api/v1/audit`|T-F042|AC-F042|NOT_STARTED|UNVERIFIED|AuditRoutes:16|
|F043|F|iam|W1|P1|`GET /api/v1/admin/bootstrap-status`|T-F043|AC-F043|NOT_STARTED|UNVERIFIED|AuthRoutes:32|
|F044|F|iam|W1|P0|`POST /api/v1/admin/bootstrap`|T-F044|AC-F044|NOT_STARTED|UNVERIFIED|AuthRoutes:36|
|F045|F|iam|W1|P0|`POST /api/v1/auth/login`|T-F045|AC-F045|NOT_STARTED|UNVERIFIED|AuthRoutes:44|
|F046|F|iam|W1|P0|`POST /api/v1/auth/logout`|T-F046|AC-F046|NOT_STARTED|UNVERIFIED|AuthRoutes:69|
|F047|F|iam|W1|P0|`GET /api/v1/auth/me`|T-F047|AC-F047|NOT_STARTED|UNVERIFIED|AuthRoutes:92|
|F048|F|iam|W1|P0|`POST /api/v1/auth/password`|T-F048|AC-F048|NOT_STARTED|UNVERIFIED|AuthRoutes:100|
|F049|F|production|W3|P0|`POST /api/v1/bom/models`|T-F049|AC-F049|NOT_STARTED|UNVERIFIED|BomRoutes:19|
|F050|F|production|W3|P1|`GET /api/v1/bom/models`|T-F050|AC-F050|NOT_STARTED|UNVERIFIED|BomRoutes:25|
|F051|F|production|W3|P1|`GET /api/v1/bom/models/{id}`|T-F051|AC-F051|NOT_STARTED|UNVERIFIED|BomRoutes:29|
|F052|F|production|W3|P0|`PUT /api/v1/bom/models/{id}`|T-F052|AC-F052|NOT_STARTED|UNVERIFIED|BomRoutes:35|
|F053|F|production|W3|P0|`POST /api/v1/bom/models/{id}/revisions`|T-F053|AC-F053|NOT_STARTED|UNVERIFIED|BomRoutes:44|
|F054|F|production|W3|P1|`GET /api/v1/bom/models/{id}/revisions`|T-F054|AC-F054|NOT_STARTED|UNVERIFIED|BomRoutes:52|
|F055|F|production|W3|P1|`GET /api/v1/bom/revisions/{id}`|T-F055|AC-F055|NOT_STARTED|UNVERIFIED|BomRoutes:58|
|F056|F|production|W3|P0|`POST /api/v1/bom/revisions/{id}/copy`|T-F056|AC-F056|NOT_STARTED|UNVERIFIED|BomRoutes:64|
|F057|F|production|W3|P0|`POST /api/v1/bom/revisions/{id}/approve`|T-F057|AC-F057|NOT_STARTED|UNVERIFIED|BomRoutes:72|
|F058|F|production|W3|P0|`POST /api/v1/bom/revisions/{id}/activate`|T-F058|AC-F058|NOT_STARTED|UNVERIFIED|BomRoutes:80|
|F059|F|production|W3|P0|`POST /api/v1/bom/revisions/{id}/replace`|T-F059|AC-F059|NOT_STARTED|UNVERIFIED|BomRoutes:88|
|F060|F|production|W3|P0|`POST /api/v1/bom/revisions/{id}/cancel`|T-F060|AC-F060|NOT_STARTED|UNVERIFIED|BomRoutes:96|
|F061|F|production|W3|P1|`GET /api/v1/bom/revisions/{id}/lines`|T-F061|AC-F061|NOT_STARTED|UNVERIFIED|BomRoutes:105|
|F062|F|production|W3|P0|`POST /api/v1/bom/revisions/{id}/lines`|T-F062|AC-F062|NOT_STARTED|UNVERIFIED|BomRoutes:111|
|F063|F|production|W3|P0|`PUT /api/v1/bom/revisions/{id}/lines/{lineId}`|T-F063|AC-F063|NOT_STARTED|UNVERIFIED|BomRoutes:119|
|F064|F|production|W3|P0|`DELETE /api/v1/bom/revisions/{id}/lines/{lineId}`|T-F064|AC-F064|NOT_STARTED|UNVERIFIED|BomRoutes:127|
|F065|F|production|W3|P0|`POST /api/v1/bom/revisions/{id}/explode`|T-F065|AC-F065|NOT_STARTED|UNVERIFIED|BomRoutes:135|
|F066|F|production|W3|P1|`GET /api/v1/bom/revisions/{id}/diff`|T-F066|AC-F066|NOT_STARTED|UNVERIFIED|BomRoutes:144|
|F067|F|production|W3|P1|`GET /api/v1/bom/nomenclature/{id}/where-used`|T-F067|AC-F067|NOT_STARTED|UNVERIFIED|BomRoutes:153|
|F068|F|chat|W2|P1|`GET /api/v1/tasks/{taskId}/chat/messages`|T-F068|AC-F068|NOT_STARTED|UNVERIFIED|ChatRoutes:23|
|F069|F|chat|W2|P0|`POST /api/v1/tasks/{taskId}/chat/messages`|T-F069|AC-F069|NOT_STARTED|UNVERIFIED|ChatRoutes:32|
|F070|F|chat|W2|P0|`POST /api/v1/tasks/{taskId}/chat/system-events`|T-F070|AC-F070|NOT_STARTED|UNVERIFIED|ChatRoutes:44|
|F071|F|chat|W2|P0|`POST /api/v1/tasks/{taskId}/chat/messages/{messageId}/edit`|T-F071|AC-F071|NOT_STARTED|UNVERIFIED|ChatRoutes:51|
|F072|F|chat|W2|P0|`POST /api/v1/tasks/{taskId}/chat/messages/{messageId}/revoke`|T-F072|AC-F072|NOT_STARTED|UNVERIFIED|ChatRoutes:60|
|F073|F|chat|W2|P0|`POST /api/v1/tasks/{taskId}/chat/messages/{messageId}/forward`|T-F073|AC-F073|NOT_STARTED|UNVERIFIED|ChatRoutes:69|
|F074|F|chat|W2|P0|`POST /api/v1/tasks/{taskId}/chat/read`|T-F074|AC-F074|NOT_STARTED|UNVERIFIED|ChatRoutes:81|
|F075|F|chat|W2|P0|`PUT /api/v1/tasks/{taskId}/chat/messages/{messageId}/reactions/{emoji}`|T-F075|AC-F075|NOT_STARTED|UNVERIFIED|ChatRoutes:88|
|F076|F|chat|W2|P0|`DELETE /api/v1/tasks/{taskId}/chat/messages/{messageId}/reactions/{emoji}`|T-F076|AC-F076|NOT_STARTED|UNVERIFIED|ChatRoutes:96|
|F077|F|chat|W2|P0|`PUT /api/v1/tasks/{taskId}/chat/pin`|T-F077|AC-F077|NOT_STARTED|UNVERIFIED|ChatRoutes:104|
|F078|F|chat|W2|P0|`DELETE /api/v1/tasks/{taskId}/chat/pin`|T-F078|AC-F078|NOT_STARTED|UNVERIFIED|ChatRoutes:110|
|F079|F|chat|W2|P1|`GET /api/v1/tasks/{taskId}/chat/search`|T-F079|AC-F079|NOT_STARTED|UNVERIFIED|ChatRoutes:116|
|F080|F|chat|W2|P1|`GET /api/v1/tasks/chat/list`|T-F080|AC-F080|NOT_STARTED|UNVERIFIED|ChatRoutes:128|
|F081|F|chat|W2|P1|`WEBSOCKET /api/v1/tasks/{taskId}/chat/ws`|T-F081|AC-F081|NOT_STARTED|UNVERIFIED|ChatWebSocketRoutes:50|
|F082|F|planning|W2|P1|`GET /api/v1/project-schedules`|T-F082|AC-F082|NOT_STARTED|UNVERIFIED|ContractScheduleRoutes:16|
|F083|F|planning|W2|P1|`GET /api/v1/project-schedules/{id}`|T-F083|AC-F083|NOT_STARTED|UNVERIFIED|ContractScheduleRoutes:19|
|F084|F|planning|W2|P0|`POST /api/v1/project-schedules/{id}`|T-F084|AC-F084|NOT_STARTED|UNVERIFIED|ContractScheduleRoutes:22|
|F085|F|planning|W2|P0|`POST /api/v1/project-schedules/{id}/points/{position}`|T-F085|AC-F085|NOT_STARTED|UNVERIFIED|ContractScheduleRoutes:28|
|F086|F|chat|W2|P0|`POST /api/v1/conversations/saved`|T-F086|AC-F086|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:16|
|F087|F|chat|W2|P0|`PATCH /api/v1/conversations/{id}`|T-F087|AC-F087|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:20|
|F088|F|chat|W2|P0|`POST /api/v1/conversations/{id}/members`|T-F088|AC-F088|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:26|
|F089|F|chat|W2|P0|`POST /api/v1/conversations/{id}/leave`|T-F089|AC-F089|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:32|
|F090|F|chat|W2|P0|`POST /api/v1/conversations/{id}/messages/{messageId}/pin`|T-F090|AC-F090|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:38|
|F091|F|chat|W2|P0|`DELETE /api/v1/conversations/{id}/messages/{messageId}/pin`|T-F091|AC-F091|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:44|
|F092|F|chat|W2|P0|`POST /api/v1/conversations/{id}/polls`|T-F092|AC-F092|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:50|
|F093|F|chat|W2|P0|`POST /api/v1/conversations/{id}/polls/{pollId}/vote`|T-F093|AC-F093|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:56|
|F094|F|chat|W2|P1|`GET /api/v1/conversations/{id}/messages/{messageId}/thread`|T-F094|AC-F094|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:63|
|F095|F|chat|W2|P0|`POST /api/v1/conversations/{id}/messages/{messageId}/thread`|T-F095|AC-F095|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:69|
|F096|F|chat|W2|P0|`POST /api/v1/conversations/{id}/scheduled`|T-F096|AC-F096|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:76|
|F097|F|chat|W2|P1|`GET /api/v1/conversations/{id}/scheduled`|T-F097|AC-F097|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:82|
|F098|F|chat|W2|P0|`POST /api/v1/conversations/{id}/ai-summary`|T-F098|AC-F098|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:87|
|F099|F|chat|W2|P1|`GET /api/v1/presence`|T-F099|AC-F099|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:94|
|F100|F|chat|W2|P0|`POST /api/v1/presence`|T-F100|AC-F100|NOT_STARTED|UNVERIFIED|ConversationMessengerRoutes:98|
|F101|F|chat|W2|P1|`GET /api/v1/conversations`|T-F101|AC-F101|NOT_STARTED|UNVERIFIED|ConversationRoutes:23|
|F102|F|chat|W2|P0|`POST /api/v1/conversations`|T-F102|AC-F102|NOT_STARTED|UNVERIFIED|ConversationRoutes:27|
|F103|F|chat|W2|P1|`GET /api/v1/conversations/{id}`|T-F103|AC-F103|NOT_STARTED|UNVERIFIED|ConversationRoutes:36|
|F104|F|chat|W2|P1|`GET /api/v1/conversations/{id}/messages`|T-F104|AC-F104|NOT_STARTED|UNVERIFIED|ConversationRoutes:42|
|F105|F|chat|W2|P0|`POST /api/v1/conversations/{id}/messages`|T-F105|AC-F105|NOT_STARTED|UNVERIFIED|ConversationRoutes:52|
|F106|F|chat|W2|P0|`POST /api/v1/conversations/{id}/messages/{messageId}/reactions`|T-F106|AC-F106|NOT_STARTED|UNVERIFIED|ConversationRoutes:65|
|F107|F|chat|W2|P0|`POST /api/v1/conversations/{id}/messages/{messageId}/edit`|T-F107|AC-F107|NOT_STARTED|UNVERIFIED|ConversationRoutes:77|
|F108|F|chat|W2|P0|`POST /api/v1/conversations/{id}/messages/{messageId}/revoke`|T-F108|AC-F108|NOT_STARTED|UNVERIFIED|ConversationRoutes:86|
|F109|F|chat|W2|P0|`POST /api/v1/conversations/{id}/messages/{messageId}/forward`|T-F109|AC-F109|NOT_STARTED|UNVERIFIED|ConversationRoutes:95|
|F110|F|chat|W2|P0|`POST /api/v1/conversations/{id}/read`|T-F110|AC-F110|NOT_STARTED|UNVERIFIED|ConversationRoutes:107|
|F111|F|chat|W2|P1|`GET /api/v1/conversations/{id}/messages/search`|T-F111|AC-F111|NOT_STARTED|UNVERIFIED|ConversationRoutes:114|
|F112|F|chat|W2|P0|`POST /api/v1/projects/{projectId}/chat`|T-F112|AC-F112|NOT_STARTED|UNVERIFIED|ConversationRoutes:133|
|F113|F|chat|W2|P1|`WEBSOCKET /api/v1/conversations/{conversationId}/ws`|T-F113|AC-F113|NOT_STARTED|UNVERIFIED|ConversationWebSocketRoutes:50|
|F114|F|procurement|W3|P1|`GET /api/v1/demands`|T-F114|AC-F114|NOT_STARTED|UNVERIFIED|DemandRoutes:21|
|F115|F|procurement|W3|P0|`POST /api/v1/demands`|T-F115|AC-F115|NOT_STARTED|UNVERIFIED|DemandRoutes:25|
|F116|F|procurement|W3|P0|`POST /api/v1/demands/from-bom`|T-F116|AC-F116|NOT_STARTED|UNVERIFIED|DemandRoutes:31|
|F117|F|procurement|W3|P1|`GET /api/v1/demands/{id}`|T-F117|AC-F117|NOT_STARTED|UNVERIFIED|DemandRoutes:37|
|F118|F|procurement|W3|P0|`POST /api/v1/demands/{id}/submit`|T-F118|AC-F118|NOT_STARTED|UNVERIFIED|DemandRoutes:43|
|F119|F|procurement|W3|P0|`POST /api/v1/demands/{id}/approve`|T-F119|AC-F119|NOT_STARTED|UNVERIFIED|DemandRoutes:51|
|F120|F|procurement|W3|P0|`POST /api/v1/demands/{id}/cancel`|T-F120|AC-F120|NOT_STARTED|UNVERIFIED|DemandRoutes:59|
|F121|F|procurement|W3|P1|`GET /api/v1/demands/{id}/coverage`|T-F121|AC-F121|NOT_STARTED|UNVERIFIED|DemandRoutes:67|
|F122|F|procurement|W3|P0|`POST /api/v1/demands/{id}/mark-paid`|T-F122|AC-F122|NOT_STARTED|UNVERIFIED|DemandRoutes:76|
|F123|F|procurement|W3|P0|`POST /api/v1/demands/{id}/lines/{lineId}/reserve-stock`|T-F123|AC-F123|NOT_STARTED|UNVERIFIED|DemandRoutes:94|
|F124|F|procurement|W3|P0|`POST /api/v1/demands/{id}/place-order`|T-F124|AC-F124|NOT_STARTED|UNVERIFIED|DemandRoutes:114|
|F125|F|iam|W1|P1|`GET /api/v1/departments`|T-F125|AC-F125|NOT_STARTED|UNVERIFIED|DepartmentRoutes:19|
|F126|F|iam|W1|P0|`POST /api/v1/departments`|T-F126|AC-F126|NOT_STARTED|UNVERIFIED|DepartmentRoutes:24|
|F127|F|iam|W1|P1|`GET /api/v1/departments/{id}`|T-F127|AC-F127|NOT_STARTED|UNVERIFIED|DepartmentRoutes:31|
|F128|F|iam|W1|P0|`PUT /api/v1/departments/{id}`|T-F128|AC-F128|NOT_STARTED|UNVERIFIED|DepartmentRoutes:37|
|F129|F|dms|W1|P0|`POST /api/v1/documents`|T-F129|AC-F129|NOT_STARTED|UNVERIFIED|DocumentRoutes:22|
|F130|F|dms|W1|P1|`GET /api/v1/documents`|T-F130|AC-F130|NOT_STARTED|UNVERIFIED|DocumentRoutes:28|
|F131|F|dms|W1|P1|`GET /api/v1/documents/{id}`|T-F131|AC-F131|NOT_STARTED|UNVERIFIED|DocumentRoutes:33|
|F132|F|dms|W1|P0|`POST /api/v1/documents/{id}/update`|T-F132|AC-F132|NOT_STARTED|UNVERIFIED|DocumentRoutes:39|
|F133|F|dms|W1|P0|`POST /api/v1/documents/{id}/versions`|T-F133|AC-F133|NOT_STARTED|UNVERIFIED|DocumentRoutes:46|
|F134|F|dms|W1|P0|`POST /api/v1/documents/{id}/versions/{versionId}/approve`|T-F134|AC-F134|NOT_STARTED|UNVERIFIED|DocumentRoutes:52|
|F135|F|dms|W1|P0|`POST /api/v1/documents/{id}/versions/{versionId}/activate`|T-F135|AC-F135|NOT_STARTED|UNVERIFIED|DocumentRoutes:60|
|F136|F|dms|W1|P0|`POST /api/v1/documents/{id}/versions/{versionId}/cancel`|T-F136|AC-F136|NOT_STARTED|UNVERIFIED|DocumentRoutes:68|
|F137|F|dms|W1|P0|`POST /api/v1/documents/{id}/links`|T-F137|AC-F137|NOT_STARTED|UNVERIFIED|DocumentRoutes:76|
|F138|F|dms|W1|P0|`DELETE /api/v1/documents/{id}/links/{linkId}`|T-F138|AC-F138|NOT_STARTED|UNVERIFIED|DocumentRoutes:83|
|F139|F|dms|W1|P1|`GET /api/v1/document-versions/{versionId}/download`|T-F139|AC-F139|NOT_STARTED|UNVERIFIED|DocumentRoutes:94|
|F140|F|platform|W4|P1|`GET /api/v1/presence/online`|T-F140|AC-F140|NOT_STARTED|UNVERIFIED|ErpEventWebSocketRoutes:42|
|F141|F|platform|W4|P1|`GET /api/v1/erp-events/versions`|T-F141|AC-F141|NOT_STARTED|UNVERIFIED|ErpEventWebSocketRoutes:59|
|F142|F|platform|W4|P1|`WEBSOCKET /api/v1/erp-events/ws`|T-F142|AC-F142|NOT_STARTED|UNVERIFIED|ErpEventWebSocketRoutes:71|
|F143|F|platform|W4|P1|`GET /api/v1/tasks/{id}/dependencies`|T-F143|AC-F143|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:18|
|F144|F|platform|W4|P0|`POST /api/v1/tasks/dependencies`|T-F144|AC-F144|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:23|
|F145|F|platform|W4|P0|`DELETE /api/v1/tasks/dependencies/{depId}`|T-F145|AC-F145|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:28|
|F146|F|platform|W4|P1|`GET /api/v1/tasks/{id}/links`|T-F146|AC-F146|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:34|
|F147|F|platform|W4|P0|`POST /api/v1/tasks/{id}/links`|T-F147|AC-F147|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:39|
|F148|F|platform|W4|P0|`POST /api/v1/tasks/bulk-action`|T-F148|AC-F148|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:45|
|F149|F|platform|W4|P1|`GET /api/v1/crm/counterparties`|T-F149|AC-F149|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:55|
|F150|F|platform|W4|P0|`POST /api/v1/crm/counterparties`|T-F150|AC-F150|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:63|
|F151|F|platform|W4|P0|`PUT /api/v1/crm/counterparties/{id}`|T-F151|AC-F151|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:67|
|F152|F|platform|W4|P0|`POST /api/v1/crm/counterparties/{id}/contacts`|T-F152|AC-F152|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:72|
|F153|F|platform|W4|P0|`POST /api/v1/demands/merge`|T-F153|AC-F153|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:81|
|F154|F|platform|W4|P1|`GET /api/v1/procurement/plan`|T-F154|AC-F154|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:90|
|F155|F|platform|W4|P1|`GET /api/v1/production/instances/{id}/documents`|T-F155|AC-F155|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:96|
|F156|F|platform|W4|P0|`POST /api/v1/production/instances/{id}/documents`|T-F156|AC-F156|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:101|
|F157|F|platform|W4|P0|`POST /api/v1/production/orders/{id}/materials/{materialId}/substitute`|T-F157|AC-F157|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:107|
|F158|F|platform|W4|P1|`GET /api/v1/documents/templates`|T-F158|AC-F158|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:118|
|F159|F|platform|W4|P0|`POST /api/v1/documents/templates`|T-F159|AC-F159|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:121|
|F160|F|platform|W4|P1|`GET /api/v1/delegations`|T-F160|AC-F160|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:129|
|F161|F|platform|W4|P0|`POST /api/v1/delegations`|T-F161|AC-F161|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:132|
|F162|F|platform|W4|P0|`POST /api/v1/delegations/{id}/revoke`|T-F162|AC-F162|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:136|
|F163|F|platform|W4|P1|`GET /api/v1/projects/{id}/change-requests`|T-F163|AC-F163|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:144|
|F164|F|platform|W4|P0|`POST /api/v1/projects/{id}/change-requests`|T-F164|AC-F164|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:149|
|F165|F|platform|W4|P1|`GET /api/v1/analytics/print/production-order/{id}`|T-F165|AC-F165|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:158|
|F166|F|platform|W4|P0|`POST /api/v1/analytics/import/nomenclature`|T-F166|AC-F166|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:164|
|F167|F|platform|W4|P1|`GET /api/v1/analytics/executive-queues`|T-F167|AC-F167|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:169|
|F168|F|platform|W4|P1|`GET /api/v1/wms/locations/suggest`|T-F168|AC-F168|NOT_STARTED|UNVERIFIED|ErpExtrasRoutes:177|
|F169|F|platform|W1|P1|`GET /health`|T-F169|AC-F169|NOT_STARTED|UNVERIFIED|HealthRoutes:25|
|F170|F|platform|W1|P1|`GET /api/v1/health`|T-F170|AC-F170|NOT_STARTED|UNVERIFIED|HealthRoutes:26|
|F171|F|platform|W1|P1|`GET /api/v1/openapi.json`|T-F171|AC-F171|NOT_STARTED|UNVERIFIED|HealthRoutes:28|
|F172|F|catalog|W1|P1|`GET /api/v1/wms/nomenclature/{id}/card`|T-F172|AC-F172|NOT_STARTED|UNVERIFIED|NomenclatureCardRoutes:23|
|F173|F|catalog|W1|P0|`PUT /api/v1/wms/nomenclature/{id}`|T-F173|AC-F173|NOT_STARTED|UNVERIFIED|NomenclatureCardRoutes:27|
|F174|F|catalog|W1|P1|`GET /api/v1/wms/nomenclature/{id}/stock-history`|T-F174|AC-F174|NOT_STARTED|UNVERIFIED|NomenclatureCardRoutes:35|
|F175|F|catalog|W1|P1|`GET /api/v1/wms/nomenclature/{id}/movements`|T-F175|AC-F175|NOT_STARTED|UNVERIFIED|NomenclatureCardRoutes:45|
|F176|F|catalog|W1|P1|`GET /api/v1/wms/nomenclature/{id}/reservations`|T-F176|AC-F176|NOT_STARTED|UNVERIFIED|NomenclatureCardRoutes:65|
|F177|F|catalog|W1|P1|`GET /api/v1/wms/nomenclature/{id}/usage`|T-F177|AC-F177|NOT_STARTED|UNVERIFIED|NomenclatureCardRoutes:72|
|F178|F|catalog|W1|P1|`GET /api/v1/wms/nomenclature/{id}/history`|T-F178|AC-F178|NOT_STARTED|UNVERIFIED|NomenclatureCardRoutes:76|
|F179|F|catalog|W1|P1|`GET /api/v1/wms/nomenclature/{id}/documents`|T-F179|AC-F179|NOT_STARTED|UNVERIFIED|NomenclatureCardRoutes:80|
|F180|F|catalog|W1|P1|`GET /api/v1/wms/nomenclature-categories`|T-F180|AC-F180|NOT_STARTED|UNVERIFIED|NomenclatureCardRoutes:91|
|F181|F|catalog|W1|P0|`POST /api/v1/wms/nomenclature-categories`|T-F181|AC-F181|NOT_STARTED|UNVERIFIED|NomenclatureCardRoutes:95|
|F182|F|catalog|W1|P0|`PUT /api/v1/wms/nomenclature-categories/{categoryId}`|T-F182|AC-F182|NOT_STARTED|UNVERIFIED|NomenclatureCardRoutes:100|
|F183|F|platform|W4|P1|`GET /api/v1/notifications`|T-F183|AC-F183|NOT_STARTED|UNVERIFIED|NotificationRoutes:16|
|F184|F|platform|W4|P0|`POST /api/v1/notifications/{id}/read`|T-F184|AC-F184|NOT_STARTED|UNVERIFIED|NotificationRoutes:24|
|F185|F|platform|W4|P0|`POST /api/v1/notifications/read-all`|T-F185|AC-F185|NOT_STARTED|UNVERIFIED|NotificationRoutes:30|
|F186|F|platform|W4|P1|`WEBSOCKET /api/v1/notifications/ws`|T-F186|AC-F186|NOT_STARTED|UNVERIFIED|NotificationWebSocketRoutes:41|
|F187|F|iam|W1|P1|`GET /api/v1/permissions`|T-F187|AC-F187|NOT_STARTED|UNVERIFIED|PermissionRoutes:19|
|F188|F|iam|W1|P0|`POST /api/v1/permissions`|T-F188|AC-F188|NOT_STARTED|UNVERIFIED|PermissionRoutes:24|
|F189|F|iam|W1|P0|`DELETE /api/v1/permissions/{id}`|T-F189|AC-F189|NOT_STARTED|UNVERIFIED|PermissionRoutes:35|
|F190|F|production|W3|P1|`GET /api/v1/production/orders/{id}/materials`|T-F190|AC-F190|NOT_STARTED|UNVERIFIED|ProductionExtrasRoutes:18|
|F191|F|production|W3|P0|`POST /api/v1/production/orders/{id}/materials/init-from-bom`|T-F191|AC-F191|NOT_STARTED|UNVERIFIED|ProductionExtrasRoutes:23|
|F192|F|production|W3|P0|`POST /api/v1/production/orders/{id}/materials/{materialId}/allocate`|T-F192|AC-F192|NOT_STARTED|UNVERIFIED|ProductionExtrasRoutes:28|
|F193|F|production|W3|P0|`POST /api/v1/production/orders/{id}/materials/{materialId}/consume`|T-F193|AC-F193|NOT_STARTED|UNVERIFIED|ProductionExtrasRoutes:35|
|F194|F|production|W3|P1|`GET /api/v1/production/orders/{id}/engineering-changes`|T-F194|AC-F194|NOT_STARTED|UNVERIFIED|ProductionExtrasRoutes:42|
|F195|F|production|W3|P0|`POST /api/v1/production/orders/{id}/engineering-changes`|T-F195|AC-F195|NOT_STARTED|UNVERIFIED|ProductionExtrasRoutes:47|
|F196|F|production|W3|P0|`POST /api/v1/production/engineering-changes/{changeId}/decide`|T-F196|AC-F196|NOT_STARTED|UNVERIFIED|ProductionExtrasRoutes:53|
|F197|F|production|W3|P1|`GET /api/v1/production/nonconformities`|T-F197|AC-F197|NOT_STARTED|UNVERIFIED|ProductionExtrasRoutes:59|
|F198|F|production|W3|P0|`POST /api/v1/production/nonconformities`|T-F198|AC-F198|NOT_STARTED|UNVERIFIED|ProductionExtrasRoutes:69|
|F199|F|production|W3|P0|`POST /api/v1/production/nonconformities/{id}/transition`|T-F199|AC-F199|NOT_STARTED|UNVERIFIED|ProductionExtrasRoutes:74|
|F200|F|production|W3|P0|`POST /api/v1/production/orders`|T-F200|AC-F200|NOT_STARTED|UNVERIFIED|ProductionRoutes:18|
|F201|F|production|W3|P1|`GET /api/v1/production/orders`|T-F201|AC-F201|NOT_STARTED|UNVERIFIED|ProductionRoutes:26|
|F202|F|production|W3|P1|`GET /api/v1/production/orders/{id}`|T-F202|AC-F202|NOT_STARTED|UNVERIFIED|ProductionRoutes:44|
|F203|F|production|W3|P0|`POST /api/v1/production/orders/{id}/plan`|T-F203|AC-F203|NOT_STARTED|UNVERIFIED|ProductionRoutes:53|
|F204|F|production|W3|P0|`POST /api/v1/production/orders/{id}/start`|T-F204|AC-F204|NOT_STARTED|UNVERIFIED|ProductionRoutes:63|
|F205|F|production|W3|P0|`POST /api/v1/production/orders/{id}/hold`|T-F205|AC-F205|NOT_STARTED|UNVERIFIED|ProductionRoutes:73|
|F206|F|production|W3|P0|`POST /api/v1/production/orders/{id}/resume`|T-F206|AC-F206|NOT_STARTED|UNVERIFIED|ProductionRoutes:83|
|F207|F|production|W3|P0|`POST /api/v1/production/orders/{id}/complete`|T-F207|AC-F207|NOT_STARTED|UNVERIFIED|ProductionRoutes:93|
|F208|F|production|W3|P0|`POST /api/v1/production/orders/{id}/close`|T-F208|AC-F208|NOT_STARTED|UNVERIFIED|ProductionRoutes:103|
|F209|F|production|W3|P0|`POST /api/v1/production/orders/{id}/cancel`|T-F209|AC-F209|NOT_STARTED|UNVERIFIED|ProductionRoutes:113|
|F210|F|production|W3|P1|`GET /api/v1/production/orders/{id}/instances`|T-F210|AC-F210|NOT_STARTED|UNVERIFIED|ProductionRoutes:123|
|F211|F|production|W3|P0|`POST /api/v1/production/orders/{id}/stages/{stageId}/start`|T-F211|AC-F211|NOT_STARTED|UNVERIFIED|ProductionRoutes:132|
|F212|F|production|W3|P0|`POST /api/v1/production/orders/{id}/stages/{stageId}/complete`|T-F212|AC-F212|NOT_STARTED|UNVERIFIED|ProductionRoutes:144|
|F213|F|production|W3|P0|`POST /api/v1/production/orders/{id}/stages/{stageId}/skip`|T-F213|AC-F213|NOT_STARTED|UNVERIFIED|ProductionRoutes:156|
|F214|F|production|W3|P1|`GET /api/v1/production/instances/{id}`|T-F214|AC-F214|NOT_STARTED|UNVERIFIED|ProductionRoutes:170|
|F215|F|production|W3|P0|`POST /api/v1/production/instances/{id}/tests`|T-F215|AC-F215|NOT_STARTED|UNVERIFIED|ProductionRoutes:175|
|F216|F|production|W3|P0|`POST /api/v1/production/instances/{id}/remarks`|T-F216|AC-F216|NOT_STARTED|UNVERIFIED|ProductionRoutes:184|
|F217|F|production|W3|P0|`POST /api/v1/production/instances/{id}/software`|T-F217|AC-F217|NOT_STARTED|UNVERIFIED|ProductionRoutes:193|
|F218|F|production|W3|P0|`POST /api/v1/production/instances/{id}/remarks/{remarkId}/resolve`|T-F218|AC-F218|NOT_STARTED|UNVERIFIED|ProductionRoutes:202|
|F219|F|production|W3|P0|`POST /api/v1/production/instances/{id}/accept`|T-F219|AC-F219|NOT_STARTED|UNVERIFIED|ProductionRoutes:212|
|F220|F|production|W3|P0|`POST /api/v1/production/instances/{id}/ship`|T-F220|AC-F220|NOT_STARTED|UNVERIFIED|ProductionRoutes:220|
|F221|F|planning|W2|P1|`GET /api/v1/projects/{projectId}/stages`|T-F221|AC-F221|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:25|
|F222|F|planning|W2|P0|`POST /api/v1/projects/{projectId}/stages`|T-F222|AC-F222|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:40|
|F223|F|planning|W2|P1|`GET /api/v1/projects/{projectId}/milestones`|T-F223|AC-F223|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:51|
|F224|F|planning|W2|P0|`POST /api/v1/projects/{projectId}/milestones`|T-F224|AC-F224|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:71|
|F225|F|planning|W2|P1|`GET /api/v1/projects/{projectId}/risks`|T-F225|AC-F225|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:84|
|F226|F|planning|W2|P0|`POST /api/v1/projects/{projectId}/risks`|T-F226|AC-F226|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:99|
|F227|F|planning|W2|P1|`GET /api/v1/projects/{projectId}/plan-summary`|T-F227|AC-F227|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:110|
|F228|F|planning|W2|P1|`GET /api/v1/project-stages/{id}`|T-F228|AC-F228|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:122|
|F229|F|planning|W2|P0|`PUT /api/v1/project-stages/{id}`|T-F229|AC-F229|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:130|
|F230|F|planning|W2|P0|`POST /api/v1/project-stages/{id}/start`|T-F230|AC-F230|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:139|
|F231|F|planning|W2|P0|`POST /api/v1/project-stages/{id}/complete`|T-F231|AC-F231|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:148|
|F232|F|planning|W2|P0|`POST /api/v1/project-stages/{id}/cancel`|T-F232|AC-F232|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:157|
|F233|F|planning|W2|P0|`DELETE /api/v1/project-stages/{id}`|T-F233|AC-F233|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:166|
|F234|F|planning|W2|P0|`PUT /api/v1/project-milestones/{id}`|T-F234|AC-F234|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:177|
|F235|F|planning|W2|P0|`POST /api/v1/project-milestones/{id}/reach`|T-F235|AC-F235|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:186|
|F236|F|planning|W2|P0|`POST /api/v1/project-milestones/{id}/miss`|T-F236|AC-F236|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:195|
|F237|F|planning|W2|P0|`DELETE /api/v1/project-milestones/{id}`|T-F237|AC-F237|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:204|
|F238|F|planning|W2|P0|`PUT /api/v1/project-risks/{id}`|T-F238|AC-F238|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:215|
|F239|F|planning|W2|P0|`POST /api/v1/project-risks/{id}/mitigate`|T-F239|AC-F239|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:224|
|F240|F|planning|W2|P0|`POST /api/v1/project-risks/{id}/reopen`|T-F240|AC-F240|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:233|
|F241|F|planning|W2|P0|`POST /api/v1/project-risks/{id}/close`|T-F241|AC-F241|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:242|
|F242|F|planning|W2|P0|`DELETE /api/v1/project-risks/{id}`|T-F242|AC-F242|NOT_STARTED|UNVERIFIED|ProjectPlanRoutes:251|
|F243|F|planning|W2|P1|`GET /api/v1/projects`|T-F243|AC-F243|NOT_STARTED|UNVERIFIED|ProjectRoutes:25|
|F244|F|planning|W2|P0|`POST /api/v1/projects`|T-F244|AC-F244|NOT_STARTED|UNVERIFIED|ProjectRoutes:29|
|F245|F|planning|W2|P1|`GET /api/v1/projects/{id}`|T-F245|AC-F245|NOT_STARTED|UNVERIFIED|ProjectRoutes:35|
|F246|F|planning|W2|P0|`POST /api/v1/projects/{id}/open`|T-F246|AC-F246|NOT_STARTED|UNVERIFIED|ProjectRoutes:40|
|F247|F|planning|W2|P0|`POST /api/v1/projects/{id}/close`|T-F247|AC-F247|NOT_STARTED|UNVERIFIED|ProjectRoutes:47|
|F248|F|planning|W2|P1|`GET /api/v1/projects/{id}/summary`|T-F248|AC-F248|NOT_STARTED|UNVERIFIED|ProjectRoutes:56|
|F249|F|planning|W2|P1|`GET /api/v1/projects/{id}/history`|T-F249|AC-F249|NOT_STARTED|UNVERIFIED|ProjectRoutes:61|
|F250|F|planning|W2|P1|`GET /api/v1/projects/{id}/tasks`|T-F250|AC-F250|NOT_STARTED|UNVERIFIED|ProjectRoutes:72|
|F251|F|planning|W2|P1|`GET /api/v1/projects/{id}/demands`|T-F251|AC-F251|NOT_STARTED|UNVERIFIED|ProjectRoutes:87|
|F252|F|planning|W2|P1|`GET /api/v1/projects/{id}/supply-overview`|T-F252|AC-F252|NOT_STARTED|UNVERIFIED|ProjectRoutes:95|
|F253|F|planning|W2|P0|`POST /api/v1/projects/{id}/handoff-specification`|T-F253|AC-F253|NOT_STARTED|UNVERIFIED|ProjectRoutes:103|
|F254|F|planning|W2|P1|`GET /api/v1/projects/{id}/documents`|T-F254|AC-F254|NOT_STARTED|UNVERIFIED|ProjectRoutes:112|
|F255|F|planning|W2|P0|`POST /api/v1/projects/{id}/members`|T-F255|AC-F255|NOT_STARTED|UNVERIFIED|ProjectRoutes:120|
|F256|F|planning|W2|P0|`DELETE /api/v1/projects/{id}/members/{userId}`|T-F256|AC-F256|NOT_STARTED|UNVERIFIED|ProjectRoutes:127|
|F257|F|procurement|W3|P1|`GET /api/v1/purchase-orders`|T-F257|AC-F257|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:22|
|F258|F|procurement|W3|P0|`POST /api/v1/purchase-orders`|T-F258|AC-F258|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:40|
|F259|F|procurement|W3|P1|`GET /api/v1/purchase-orders/{id}`|T-F259|AC-F259|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:46|
|F260|F|procurement|W3|P0|`PUT /api/v1/purchase-orders/{id}`|T-F260|AC-F260|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:55|
|F261|F|procurement|W3|P0|`POST /api/v1/purchase-orders/{id}/submit`|T-F261|AC-F261|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:65|
|F262|F|procurement|W3|P0|`POST /api/v1/purchase-orders/{id}/approve`|T-F262|AC-F262|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:73|
|F263|F|procurement|W3|P0|`POST /api/v1/purchase-orders/{id}/send`|T-F263|AC-F263|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:81|
|F264|F|procurement|W3|P0|`POST /api/v1/purchase-orders/{id}/close`|T-F264|AC-F264|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:89|
|F265|F|procurement|W3|P0|`POST /api/v1/purchase-orders/{id}/cancel`|T-F265|AC-F265|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:97|
|F266|F|procurement|W3|P0|`POST /api/v1/purchase-orders/{id}/mark-paid`|T-F266|AC-F266|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:105|
|F267|F|procurement|W3|P1|`GET /api/v1/purchase-orders/{id}/history`|T-F267|AC-F267|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:123|
|F268|F|procurement|W3|P1|`GET /api/v1/purchase-orders/{id}/deliveries`|T-F268|AC-F268|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:132|
|F269|F|procurement|W3|P0|`POST /api/v1/purchase-orders/{id}/deliveries`|T-F269|AC-F269|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:141|
|F270|F|procurement|W3|P1|`GET /api/v1/purchase-deliveries`|T-F270|AC-F270|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:153|
|F271|F|procurement|W3|P0|`POST /api/v1/purchase-deliveries/{id}/cancel`|T-F271|AC-F271|NOT_STARTED|UNVERIFIED|PurchaseOrderRoutes:160|
|F272|F|platform|W4|P1|`GET /api/v1/push/public-key`|T-F272|AC-F272|NOT_STARTED|UNVERIFIED|PushRoutes:51|
|F273|F|platform|W4|P0|`POST /api/v1/push/subscriptions`|T-F273|AC-F273|NOT_STARTED|UNVERIFIED|PushRoutes:56|
|F274|F|platform|W4|P0|`DELETE /api/v1/push/subscriptions`|T-F274|AC-F274|NOT_STARTED|UNVERIFIED|PushRoutes:68|
|F275|F|wms|W2|P1|`GET /api/v1/wms/receipts`|T-F275|AC-F275|NOT_STARTED|UNVERIFIED|ReceiptRoutes:24|
|F276|F|wms|W2|P0|`POST /api/v1/wms/receipts`|T-F276|AC-F276|NOT_STARTED|UNVERIFIED|ReceiptRoutes:46|
|F277|F|wms|W2|P1|`GET /api/v1/wms/receipts/expected`|T-F277|AC-F277|NOT_STARTED|UNVERIFIED|ReceiptRoutes:52|
|F278|F|wms|W2|P0|`POST /api/v1/wms/receipts/quick-receive-order`|T-F278|AC-F278|NOT_STARTED|UNVERIFIED|ReceiptRoutes:62|
|F279|F|wms|W2|P0|`POST /api/v1/wms/receipts/receive-order`|T-F279|AC-F279|NOT_STARTED|UNVERIFIED|ReceiptRoutes:68|
|F280|F|wms|W2|P1|`GET /api/v1/wms/receipts/{id}`|T-F280|AC-F280|NOT_STARTED|UNVERIFIED|ReceiptRoutes:74|
|F281|F|wms|W2|P0|`PUT /api/v1/wms/receipts/{id}/acceptance`|T-F281|AC-F281|NOT_STARTED|UNVERIFIED|ReceiptRoutes:81|
|F282|F|wms|W2|P0|`POST /api/v1/wms/receipts/{id}/post`|T-F282|AC-F282|NOT_STARTED|UNVERIFIED|ReceiptRoutes:91|
|F283|F|wms|W2|P0|`POST /api/v1/wms/receipts/{id}/links`|T-F283|AC-F283|NOT_STARTED|UNVERIFIED|ReceiptRoutes:102|
|F284|F|wms|W2|P0|`GET /api/v1/wms/receipts/{id}/qc`|T-F284|AC-F284|NOT_STARTED|UNVERIFIED|ReceiptRoutes:113|
|F285|F|wms|W2|P0|`POST /api/v1/wms/receipts/{id}/qc`|T-F285|AC-F285|NOT_STARTED|UNVERIFIED|ReceiptRoutes:119|
|F286|F|wms|W2|P1|`GET /api/v1/wms/expected-receipts`|T-F286|AC-F286|NOT_STARTED|UNVERIFIED|ReceiptRoutes:131|
|F287|F|iam|W1|P1|`GET /api/v1/roles`|T-F287|AC-F287|NOT_STARTED|UNVERIFIED|RoleRoutes:19|
|F288|F|iam|W1|P0|`POST /api/v1/roles`|T-F288|AC-F288|NOT_STARTED|UNVERIFIED|RoleRoutes:24|
|F289|F|iam|W1|P1|`GET /api/v1/roles/{id}`|T-F289|AC-F289|NOT_STARTED|UNVERIFIED|RoleRoutes:31|
|F290|F|iam|W1|P0|`PUT /api/v1/roles/{id}`|T-F290|AC-F290|NOT_STARTED|UNVERIFIED|RoleRoutes:37|
|F291|F|iam|W1|P0|`DELETE /api/v1/roles/{id}`|T-F291|AC-F291|NOT_STARTED|UNVERIFIED|RoleRoutes:45|
|F292|F|platform|W4|P1|`GET /api/v1/search`|T-F292|AC-F292|NOT_STARTED|UNVERIFIED|SearchRoutes:16|
|F293|F|procurement|W3|P1|`GET /api/v1/supplier-claims`|T-F293|AC-F293|NOT_STARTED|UNVERIFIED|SupplierClaimRoutes:18|
|F294|F|procurement|W3|P0|`POST /api/v1/supplier-claims`|T-F294|AC-F294|NOT_STARTED|UNVERIFIED|SupplierClaimRoutes:33|
|F295|F|procurement|W3|P1|`GET /api/v1/supplier-claims/{id}`|T-F295|AC-F295|NOT_STARTED|UNVERIFIED|SupplierClaimRoutes:38|
|F296|F|procurement|W3|P0|`POST /api/v1/supplier-claims/{id}/transition`|T-F296|AC-F296|NOT_STARTED|UNVERIFIED|SupplierClaimRoutes:43|
|F297|F|procurement|W3|P1|`GET /api/v1/supplier-invoices`|T-F297|AC-F297|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:25|
|F298|F|procurement|W3|P0|`POST /api/v1/supplier-invoices`|T-F298|AC-F298|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:39|
|F299|F|procurement|W3|P1|`GET /api/v1/supplier-invoices/{id}`|T-F299|AC-F299|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:44|
|F300|F|procurement|W3|P0|`PUT /api/v1/supplier-invoices/{id}`|T-F300|AC-F300|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:49|
|F301|F|procurement|W3|P1|`GET /api/v1/supplier-invoices/{id}/check`|T-F301|AC-F301|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:55|
|F302|F|procurement|W3|P0|`POST /api/v1/supplier-invoices/{id}/confirm-check`|T-F302|AC-F302|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:60|
|F303|F|procurement|W3|P0|`POST /api/v1/supplier-invoices/{id}/reopen`|T-F303|AC-F303|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:66|
|F304|F|procurement|W3|P0|`POST /api/v1/supplier-invoices/{id}/cancel`|T-F304|AC-F304|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:72|
|F305|F|procurement|W3|P0|`POST /api/v1/supplier-invoices/{id}/receipt`|T-F305|AC-F305|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:78|
|F306|F|procurement|W3|P1|`GET /api/v1/supplier-invoices/{id}/history`|T-F306|AC-F306|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:84|
|F307|F|procurement|W3|P0|`POST /api/v1/supplier-invoices/parse-pdf`|T-F307|AC-F307|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:89|
|F308|F|procurement|W3|P1|`GET /api/v1/supplier-invoices/{id}/preview`|T-F308|AC-F308|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:107|
|F309|F|procurement|W3|P1|`GET /api/v1/supplier-invoices/{id}/file`|T-F309|AC-F309|NOT_STARTED|UNVERIFIED|SupplierInvoiceRoutes:117|
|F310|F|crm|W2|P1|`GET /api/v1/suppliers`|T-F310|AC-F310|NOT_STARTED|UNVERIFIED|SupplierRoutes:22|
|F311|F|crm|W2|P0|`POST /api/v1/suppliers`|T-F311|AC-F311|NOT_STARTED|UNVERIFIED|SupplierRoutes:40|
|F312|F|crm|W2|P1|`GET /api/v1/suppliers/{id}`|T-F312|AC-F312|NOT_STARTED|UNVERIFIED|SupplierRoutes:46|
|F313|F|crm|W2|P0|`PUT /api/v1/suppliers/{id}`|T-F313|AC-F313|NOT_STARTED|UNVERIFIED|SupplierRoutes:52|
|F314|F|crm|W2|P0|`POST /api/v1/suppliers/{id}/verification`|T-F314|AC-F314|NOT_STARTED|UNVERIFIED|SupplierRoutes:62|
|F315|F|crm|W2|P0|`POST /api/v1/suppliers/{id}/archive`|T-F315|AC-F315|NOT_STARTED|UNVERIFIED|SupplierRoutes:70|
|F316|F|crm|W2|P0|`POST /api/v1/suppliers/{id}/restore`|T-F316|AC-F316|NOT_STARTED|UNVERIFIED|SupplierRoutes:83|
|F317|F|crm|W2|P0|`POST /api/v1/suppliers/{id}/contacts`|T-F317|AC-F317|NOT_STARTED|UNVERIFIED|SupplierRoutes:96|
|F318|F|crm|W2|P0|`POST /api/v1/suppliers/{id}/addresses`|T-F318|AC-F318|NOT_STARTED|UNVERIFIED|SupplierRoutes:106|
|F319|F|crm|W2|P0|`POST /api/v1/suppliers/{id}/documents`|T-F319|AC-F319|NOT_STARTED|UNVERIFIED|SupplierRoutes:116|
|F320|F|crm|W2|P0|`PUT /api/v1/suppliers/{id}/categories`|T-F320|AC-F320|NOT_STARTED|UNVERIFIED|SupplierRoutes:126|
|F321|F|crm|W2|P1|`GET /api/v1/suppliers/offers/{id}/invoice-file`|T-F321|AC-F321|NOT_STARTED|UNVERIFIED|SupplierRoutes:136|
|F322|F|crm|W2|P0|`POST /api/v1/suppliers/offers/{id}/return-for-revision`|T-F322|AC-F322|NOT_STARTED|UNVERIFIED|SupplierRoutes:157|
|F323|F|crm|W2|P1|`GET /api/v1/supplier-categories`|T-F323|AC-F323|NOT_STARTED|UNVERIFIED|SupplierRoutes:171|
|F324|F|crm|W2|P0|`POST /api/v1/supplier-categories`|T-F324|AC-F324|NOT_STARTED|UNVERIFIED|SupplierRoutes:178|
|F325|F|crm|W2|P1|`GET /api/v1/supplier-offers`|T-F325|AC-F325|NOT_STARTED|UNVERIFIED|SupplierRoutes:190|
|F326|F|crm|W2|P0|`POST /api/v1/supplier-offers`|T-F326|AC-F326|NOT_STARTED|UNVERIFIED|SupplierRoutes:208|
|F327|F|crm|W2|P1|`GET /api/v1/supplier-offers/{id}`|T-F327|AC-F327|NOT_STARTED|UNVERIFIED|SupplierRoutes:214|
|F328|F|crm|W2|P0|`PUT /api/v1/supplier-offers/{id}`|T-F328|AC-F328|NOT_STARTED|UNVERIFIED|SupplierRoutes:220|
|F329|F|crm|W2|P0|`POST /api/v1/supplier-offers/{id}/status`|T-F329|AC-F329|NOT_STARTED|UNVERIFIED|SupplierRoutes:230|
|F330|F|crm|W2|P0|`POST /api/v1/supplier-offers/{id}/select`|T-F330|AC-F330|NOT_STARTED|UNVERIFIED|SupplierRoutes:238|
|F331|F|crm|W2|P0|`POST /api/v1/supplier-offers/{id}/clear-selection`|T-F331|AC-F331|NOT_STARTED|UNVERIFIED|SupplierRoutes:246|
|F332|F|crm|W2|P1|`GET /api/v1/supplier-offers/{id}/history`|T-F332|AC-F332|NOT_STARTED|UNVERIFIED|SupplierRoutes:257|
|F333|F|crm|W2|P1|`GET /api/v1/demands/{demandId}/supplier-offers/comparison`|T-F333|AC-F333|NOT_STARTED|UNVERIFIED|SupplierRoutes:271|
|F334|F|planning|W2|P1|`GET /api/v1/tasks`|T-F334|AC-F334|NOT_STARTED|UNVERIFIED|TaskRoutes:17|
|F335|F|planning|W2|P0|`POST /api/v1/tasks`|T-F335|AC-F335|NOT_STARTED|UNVERIFIED|TaskRoutes:21|
|F336|F|planning|W2|P1|`GET /api/v1/tasks/{id}`|T-F336|AC-F336|NOT_STARTED|UNVERIFIED|TaskRoutes:27|
|F337|F|planning|W2|P0|`POST /api/v1/tasks/{id}/assign`|T-F337|AC-F337|NOT_STARTED|UNVERIFIED|TaskRoutes:32|
|F338|F|planning|W2|P0|`POST /api/v1/tasks/{id}/accept`|T-F338|AC-F338|NOT_STARTED|UNVERIFIED|TaskRoutes:39|
|F339|F|planning|W2|P0|`POST /api/v1/tasks/{id}/start`|T-F339|AC-F339|NOT_STARTED|UNVERIFIED|TaskRoutes:46|
|F340|F|planning|W2|P0|`POST /api/v1/tasks/{id}/result`|T-F340|AC-F340|NOT_STARTED|UNVERIFIED|TaskRoutes:53|
|F341|F|planning|W2|P0|`POST /api/v1/tasks/{id}/send-to-review`|T-F341|AC-F341|NOT_STARTED|UNVERIFIED|TaskRoutes:60|
|F342|F|planning|W2|P0|`POST /api/v1/tasks/{id}/review`|T-F342|AC-F342|NOT_STARTED|UNVERIFIED|TaskRoutes:67|
|F343|F|planning|W2|P0|`POST /api/v1/tasks/{id}/close`|T-F343|AC-F343|NOT_STARTED|UNVERIFIED|TaskRoutes:74|
|F344|F|planning|W2|P0|`POST /api/v1/tasks/{id}/block`|T-F344|AC-F344|NOT_STARTED|UNVERIFIED|TaskRoutes:81|
|F345|F|planning|W2|P0|`POST /api/v1/tasks/{id}/unblock`|T-F345|AC-F345|NOT_STARTED|UNVERIFIED|TaskRoutes:88|
|F346|F|planning|W2|P0|`POST /api/v1/tasks/{id}/reopen`|T-F346|AC-F346|NOT_STARTED|UNVERIFIED|TaskRoutes:95|
|F347|F|planning|W2|P0|`POST /api/v1/tasks/{id}/cancel`|T-F347|AC-F347|NOT_STARTED|UNVERIFIED|TaskRoutes:102|
|F348|F|chat|W2|P1|`GET /api/v1/chat/workspace`|T-F348|AC-F348|NOT_STARTED|UNVERIFIED|UnifiedChatRoutes:17|
|F349|F|chat|W2|P0|`POST /api/v1/chat/workspace/{kind}/{id}/state`|T-F349|AC-F349|NOT_STARTED|UNVERIFIED|UnifiedChatRoutes:39|
|F350|F|iam|W1|P1|`GET /api/v1/users`|T-F350|AC-F350|NOT_STARTED|UNVERIFIED|UserRoutes:18|
|F351|F|iam|W1|P0|`POST /api/v1/users`|T-F351|AC-F351|NOT_STARTED|UNVERIFIED|UserRoutes:23|
|F352|F|iam|W1|P1|`GET /api/v1/users/options`|T-F352|AC-F352|NOT_STARTED|UNVERIFIED|UserRoutes:30|
|F353|F|iam|W1|P0|`PUT /api/v1/users/me`|T-F353|AC-F353|NOT_STARTED|UNVERIFIED|UserRoutes:34|
|F354|F|iam|W1|P1|`GET /api/v1/users/{id}`|T-F354|AC-F354|NOT_STARTED|UNVERIFIED|UserRoutes:40|
|F355|F|iam|W1|P0|`PUT /api/v1/users/{id}`|T-F355|AC-F355|NOT_STARTED|UNVERIFIED|UserRoutes:46|
|F356|F|iam|W1|P0|`PUT /api/v1/users/{id}/active`|T-F356|AC-F356|NOT_STARTED|UNVERIFIED|UserRoutes:54|
|F357|F|iam|W1|P0|`POST /api/v1/users/{id}/reset-password`|T-F357|AC-F357|NOT_STARTED|UNVERIFIED|UserRoutes:62|
|F358|F|wms|W2|P0|`POST /api/v1/wms/inventories`|T-F358|AC-F358|NOT_STARTED|UNVERIFIED|WmsInventoryRoutes:21|
|F359|F|wms|W2|P1|`GET /api/v1/wms/inventories`|T-F359|AC-F359|NOT_STARTED|UNVERIFIED|WmsInventoryRoutes:27|
|F360|F|wms|W2|P1|`GET /api/v1/wms/inventories/{id}`|T-F360|AC-F360|NOT_STARTED|UNVERIFIED|WmsInventoryRoutes:44|
|F361|F|wms|W2|P0|`POST /api/v1/wms/inventories/{id}/book`|T-F361|AC-F361|NOT_STARTED|UNVERIFIED|WmsInventoryRoutes:50|
|F362|F|wms|W2|P0|`POST /api/v1/wms/inventories/{id}/counts`|T-F362|AC-F362|NOT_STARTED|UNVERIFIED|WmsInventoryRoutes:58|
|F363|F|wms|W2|P0|`POST /api/v1/wms/inventories/{id}/approve`|T-F363|AC-F363|NOT_STARTED|UNVERIFIED|WmsInventoryRoutes:66|
|F364|F|wms|W2|P0|`POST /api/v1/wms/inventories/{id}/post`|T-F364|AC-F364|NOT_STARTED|UNVERIFIED|WmsInventoryRoutes:74|
|F365|F|wms|W2|P0|`POST /api/v1/wms/inventories/{id}/pause`|T-F365|AC-F365|NOT_STARTED|UNVERIFIED|WmsInventoryRoutes:82|
|F366|F|wms|W2|P0|`POST /api/v1/wms/inventories/{id}/resume`|T-F366|AC-F366|NOT_STARTED|UNVERIFIED|WmsInventoryRoutes:90|
|F367|F|wms|W2|P0|`POST /api/v1/wms/inventories/{id}/cancel`|T-F367|AC-F367|NOT_STARTED|UNVERIFIED|WmsInventoryRoutes:98|
|F368|F|wms|W2|P0|`POST /api/v1/wms/issues`|T-F368|AC-F368|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:19|
|F369|F|wms|W2|P1|`GET /api/v1/wms/issues`|T-F369|AC-F369|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:25|
|F370|F|wms|W2|P1|`GET /api/v1/wms/issues/{id}`|T-F370|AC-F370|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:42|
|F371|F|wms|W2|P0|`POST /api/v1/wms/issues/{id}/picks`|T-F371|AC-F371|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:48|
|F372|F|wms|W2|P0|`POST /api/v1/wms/issues/{id}/issue`|T-F372|AC-F372|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:56|
|F373|F|wms|W2|P0|`POST /api/v1/wms/issues/{id}/confirm`|T-F373|AC-F373|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:64|
|F374|F|wms|W2|P0|`POST /api/v1/wms/issues/{id}/refuse`|T-F374|AC-F374|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:72|
|F375|F|wms|W2|P0|`POST /api/v1/wms/issues/{id}/cancel`|T-F375|AC-F375|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:80|
|F376|F|wms|W2|P0|`POST /api/v1/wms/returns`|T-F376|AC-F376|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:88|
|F377|F|wms|W2|P1|`GET /api/v1/wms/returns`|T-F377|AC-F377|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:94|
|F378|F|wms|W2|P1|`GET /api/v1/wms/returns/{id}`|T-F378|AC-F378|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:111|
|F379|F|wms|W2|P0|`POST /api/v1/wms/returns/{id}/receive`|T-F379|AC-F379|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:117|
|F380|F|wms|W2|P0|`POST /api/v1/wms/returns/{id}/lines/{lineId}/inspect`|T-F380|AC-F380|NOT_STARTED|UNVERIFIED|WmsIssueRoutes:125|
|F381|F|wms|W2|P0|`POST /api/v1/wms/warehouses`|T-F381|AC-F381|NOT_STARTED|UNVERIFIED|WmsRoutes:18|
|F382|F|wms|W2|P1|`GET /api/v1/wms/warehouses`|T-F382|AC-F382|NOT_STARTED|UNVERIFIED|WmsRoutes:24|
|F383|F|wms|W2|P0|`POST /api/v1/wms/locations`|T-F383|AC-F383|NOT_STARTED|UNVERIFIED|WmsRoutes:28|
|F384|F|wms|W2|P1|`GET /api/v1/wms/warehouses/{id}/locations`|T-F384|AC-F384|NOT_STARTED|UNVERIFIED|WmsRoutes:34|
|F385|F|wms|W2|P0|`POST /api/v1/wms/nomenclature`|T-F385|AC-F385|NOT_STARTED|UNVERIFIED|WmsRoutes:40|
|F386|F|wms|W2|P1|`GET /api/v1/wms/nomenclature`|T-F386|AC-F386|NOT_STARTED|UNVERIFIED|WmsRoutes:46|
|F387|F|wms|W2|P1|`GET /api/v1/wms/nomenclature/{id}/details`|T-F387|AC-F387|NOT_STARTED|UNVERIFIED|WmsRoutes:50|
|F388|F|wms|W2|P0|`POST /api/v1/wms/nomenclature/{id}/archive`|T-F388|AC-F388|NOT_STARTED|UNVERIFIED|WmsRoutes:56|
|F389|F|wms|W2|P0|`PUT /api/v1/wms/nomenclature/{id}/thresholds`|T-F389|AC-F389|NOT_STARTED|UNVERIFIED|WmsRoutes:63|
|F390|F|wms|W2|P1|`GET /api/v1/wms/nomenclature/by-barcode/{code}`|T-F390|AC-F390|NOT_STARTED|UNVERIFIED|WmsRoutes:70|
|F391|F|wms|W2|P0|`POST /api/v1/wms/nomenclature/{id}/barcodes`|T-F391|AC-F391|NOT_STARTED|UNVERIFIED|WmsRoutes:75|
|F392|F|wms|W2|P0|`DELETE /api/v1/wms/nomenclature/{id}/barcodes/{barcodeId}`|T-F392|AC-F392|NOT_STARTED|UNVERIFIED|WmsRoutes:82|
|F393|F|wms|W2|P1|`GET /api/v1/wms/nomenclature/{id}/unit-conversions`|T-F393|AC-F393|NOT_STARTED|UNVERIFIED|WmsRoutes:90|
|F394|F|wms|W2|P0|`POST /api/v1/wms/nomenclature/{id}/unit-conversions`|T-F394|AC-F394|NOT_STARTED|UNVERIFIED|WmsRoutes:96|
|F395|F|wms|W2|P0|`DELETE /api/v1/wms/nomenclature/{id}/unit-conversions/{conversionId}`|T-F395|AC-F395|NOT_STARTED|UNVERIFIED|WmsRoutes:103|
|F396|F|wms|W2|P0|`DELETE /api/v1/wms/nomenclature/{id}/analogs/{analogId}`|T-F396|AC-F396|NOT_STARTED|UNVERIFIED|WmsRoutes:111|
|F397|F|wms|W2|P1|`GET /api/v1/wms/nomenclature/{id}/analogs`|T-F397|AC-F397|NOT_STARTED|UNVERIFIED|WmsRoutes:119|
|F398|F|wms|W2|P0|`POST /api/v1/wms/nomenclature/{id}/analogs`|T-F398|AC-F398|NOT_STARTED|UNVERIFIED|WmsRoutes:125|
|F399|F|wms|W2|P1|`GET /api/v1/wms/stock`|T-F399|AC-F399|NOT_STARTED|UNVERIFIED|WmsRoutes:132|
|F400|F|wms|W2|P1|`GET /api/v1/wms/movements`|T-F400|AC-F400|NOT_STARTED|UNVERIFIED|WmsRoutes:145|
|F401|F|wms|W2|P1|`GET /api/v1/wms/reports/low-stock`|T-F401|AC-F401|NOT_STARTED|UNVERIFIED|WmsRoutes:153|
|F402|F|wms|W2|P1|`GET /api/v1/wms/lots`|T-F402|AC-F402|NOT_STARTED|UNVERIFIED|WmsRoutes:157|
|F403|F|wms|W2|P1|`GET /api/v1/wms/serials`|T-F403|AC-F403|NOT_STARTED|UNVERIFIED|WmsRoutes:162|
|F404|F|wms|W2|P0|`PATCH /api/v1/wms/serials/{id}/calibration`|T-F404|AC-F404|NOT_STARTED|UNVERIFIED|WmsRoutes:167|
|F405|F|wms|W2|P1|`GET /api/v1/wms/suggest-location`|T-F405|AC-F405|NOT_STARTED|UNVERIFIED|WmsRoutes:174|
|F406|F|wms|W2|P0|`POST /api/v1/wms/reservations`|T-F406|AC-F406|NOT_STARTED|UNVERIFIED|WmsRoutes:186|
|F407|F|wms|W2|P1|`GET /api/v1/wms/reservations`|T-F407|AC-F407|NOT_STARTED|UNVERIFIED|WmsRoutes:192|
|F408|F|wms|W2|P1|`GET /api/v1/wms/reservations/{id}`|T-F408|AC-F408|NOT_STARTED|UNVERIFIED|WmsRoutes:212|
|F409|F|wms|W2|P0|`POST /api/v1/wms/reservations/{id}/release`|T-F409|AC-F409|NOT_STARTED|UNVERIFIED|WmsRoutes:218|
|F410|F|wms|W2|P0|`POST /api/v1/wms/transfers`|T-F410|AC-F410|NOT_STARTED|UNVERIFIED|WmsTransferRoutes:21|
|F411|F|wms|W2|P1|`GET /api/v1/wms/transfers`|T-F411|AC-F411|NOT_STARTED|UNVERIFIED|WmsTransferRoutes:27|
|F412|F|wms|W2|P1|`GET /api/v1/wms/transfers/{id}`|T-F412|AC-F412|NOT_STARTED|UNVERIFIED|WmsTransferRoutes:47|
|F413|F|wms|W2|P0|`POST /api/v1/wms/transfers/{id}/ship`|T-F413|AC-F413|NOT_STARTED|UNVERIFIED|WmsTransferRoutes:53|
|F414|F|wms|W2|P0|`POST /api/v1/wms/transfers/{id}/in-transit`|T-F414|AC-F414|NOT_STARTED|UNVERIFIED|WmsTransferRoutes:61|
|F415|F|wms|W2|P0|`POST /api/v1/wms/transfers/{id}/receive`|T-F415|AC-F415|NOT_STARTED|UNVERIFIED|WmsTransferRoutes:69|
|F416|F|wms|W2|P0|`POST /api/v1/wms/transfers/{id}/cancel`|T-F416|AC-F416|NOT_STARTED|UNVERIFIED|WmsTransferRoutes:77|
|F417|F|wms|W2|P0|`POST /api/v1/wms/write-offs`|T-F417|AC-F417|NOT_STARTED|UNVERIFIED|WmsWriteOffRoutes:21|
|F418|F|wms|W2|P1|`GET /api/v1/wms/write-offs`|T-F418|AC-F418|NOT_STARTED|UNVERIFIED|WmsWriteOffRoutes:27|
|F419|F|wms|W2|P1|`GET /api/v1/wms/write-offs/{id}`|T-F419|AC-F419|NOT_STARTED|UNVERIFIED|WmsWriteOffRoutes:44|
|F420|F|wms|W2|P0|`POST /api/v1/wms/write-offs/{id}/post`|T-F420|AC-F420|NOT_STARTED|UNVERIFIED|WmsWriteOffRoutes:50|
|F421|F|wms|W2|P0|`POST /api/v1/wms/write-offs/{id}/cancel`|T-F421|AC-F421|NOT_STARTED|UNVERIFIED|WmsWriteOffRoutes:58|
|F422|F|wms|W2|P1|`GET /api/v1/wms/write-off-limit/{warehouseId}`|T-F422|AC-F422|NOT_STARTED|UNVERIFIED|WmsWriteOffRoutes:70|
|F423|F|wms|W2|P0|`PUT /api/v1/wms/write-off-limit/{warehouseId}`|T-F423|AC-F423|NOT_STARTED|UNVERIFIED|WmsWriteOffRoutes:79|
|B001|B|platform|W2|P0|`Начальная загрузка сотрудников`|T-B001|AC-B001|NOT_STARTED|UNVERIFIED|Application:55|
|B002|B|platform|W2|P0|`Контроль сроков договоров`|T-B002|AC-B002|NOT_STARTED|UNVERIFIED|Application:61|
|B003|B|platform|W2|P0|`Доставка push`|T-B003|AC-B003|NOT_STARTED|UNVERIFIED|Application:73|
|B004|B|platform|W2|P0|`Отложенные сообщения`|T-B004|AC-B004|NOT_STARTED|UNVERIFIED|Application:78|
|U001|U|ui|W4|P1|`Вход`|T-U001|AC-U001|NOT_STARTED|UNVERIFIED|08|
|U002|U|ui|W4|P1|`Адрес и история`|T-U002|AC-U002|NOT_STARTED|UNVERIFIED|08|
|U003|U|ui|W4|P1|`Оболочка`|T-U003|AC-U003|NOT_STARTED|UNVERIFIED|08|
|U004|U|ui|W4|P1|`Глобальный поиск`|T-U004|AC-U004|NOT_STARTED|UNVERIFIED|08|
|U005|U|ui|W4|P1|`Настройки профиля`|T-U005|AC-U005|NOT_STARTED|UNVERIFIED|08|
|U006|U|ui|W4|P1|`Реестр`|T-U006|AC-U006|NOT_STARTED|UNVERIFIED|08|
|U007|U|ui|W4|P1|`Рабочий день`|T-U007|AC-U007|NOT_STARTED|UNVERIFIED|08|
|U008|U|ui|W4|P1|`Помощник`|T-U008|AC-U008|NOT_STARTED|UNVERIFIED|08|
|U009|U|ui|W4|P1|`Выборка задач`|T-U009|AC-U009|NOT_STARTED|UNVERIFIED|08|
|U010|U|ui|W4|P1|`Карточка задачи`|T-U010|AC-U010|NOT_STARTED|UNVERIFIED|08|
|U011|U|ui|W4|P1|`Передача задачи`|T-U011|AC-U011|NOT_STARTED|UNVERIFIED|08|
|U012|U|ui|W4|P1|`Единый список чатов`|T-U012|AC-U012|NOT_STARTED|UNVERIFIED|08|
|U013|U|ui|W4|P1|`Редактор сообщений`|T-U013|AC-U013|NOT_STARTED|UNVERIFIED|08|
|U014|U|ui|W4|P1|`История чата`|T-U014|AC-U014|NOT_STARTED|UNVERIFIED|08|
|U015|U|ui|W4|P1|`Проект`|T-U015|AC-U015|NOT_STARTED|UNVERIFIED|08|
|U016|U|ui|W4|P1|`Договорный график`|T-U016|AC-U016|NOT_STARTED|UNVERIFIED|08|
|U017|U|ui|W4|P1|`Снабжение`|T-U017|AC-U017|NOT_STARTED|UNVERIFIED|08|
|U018|U|ui|W4|P1|`Сравнение предложений`|T-U018|AC-U018|NOT_STARTED|UNVERIFIED|08|
|U019|U|ui|W4|P1|`Счёт поставщика`|T-U019|AC-U019|NOT_STARTED|UNVERIFIED|08|
|U020|U|ui|W4|P1|`Складской пульт`|T-U020|AC-U020|NOT_STARTED|UNVERIFIED|08|
|U021|U|ui|W4|P1|`Карточка номенклатуры`|T-U021|AC-U021|NOT_STARTED|UNVERIFIED|08|
|U022|U|ui|W4|P1|`Приёмка со сканером`|T-U022|AC-U022|NOT_STARTED|UNVERIFIED|08|
|U023|U|ui|W4|P1|`Логистика`|T-U023|AC-U023|NOT_STARTED|UNVERIFIED|08|
|U024|U|ui|W4|P1|`Пересчёт`|T-U024|AC-U024|NOT_STARTED|UNVERIFIED|08|
|U025|U|ui|W4|P1|`Состав изделия`|T-U025|AC-U025|NOT_STARTED|UNVERIFIED|08|
|U026|U|ui|W4|P1|`Производственный заказ`|T-U026|AC-U026|NOT_STARTED|UNVERIFIED|08|
|U027|U|ui|W4|P1|`Документ`|T-U027|AC-U027|NOT_STARTED|UNVERIFIED|08|
|U028|U|ui|W4|P1|`Аналитика`|T-U028|AC-U028|NOT_STARTED|UNVERIFIED|08|
|U029|U|ui|W4|P1|`Оповещения`|T-U029|AC-U029|NOT_STARTED|UNVERIFIED|08|
|U030|U|ui|W4|P1|`Управление`|T-U030|AC-U030|NOT_STARTED|UNVERIFIED|08|
