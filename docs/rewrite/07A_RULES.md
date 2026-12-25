# Приложение 07А. Контрольные точки отказа

Снимок явных исключений серверных служб и репозиториев для негативных тестов. Подписи в обратных кавычках — исходные диагностические литералы, включая переменные и первые части составных сообщений. Для каждого случая подготовить допустимый объект, нарушить одно указанное условие и сравнить класс отказа и поле. Команда не должна оставить частичный бизнес-результат. Не фиксировать перевод диагностик как контракт. Строки идут в порядке исходника, включая внутренние методы. Косвенные отказы через общие проверки прав, ограничения БД и обработчики маршрутов здесь не перечислены.

## AssistantConversationRepository

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[41](../../server/src/main/kotlin/org/example/project/repository/AssistantConversationRepository.kt#L41)|getDetail|NotFound|`AssistantConversation`|
|[89](../../server/src/main/kotlin/org/example/project/repository/AssistantConversationRepository.kt#L89)|appendMessage|NotFound|`AssistantConversation`|
|[146](../../server/src/main/kotlin/org/example/project/repository/AssistantConversationRepository.kt#L146)|deleteConversation|NotFound|`AssistantConversation`|

## DepartmentRepository

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[46](../../server/src/main/kotlin/org/example/project/repository/DepartmentRepository.kt#L46)|update|NotFound|`department`|

## DocumentRepository

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[340](../../server/src/main/kotlin/org/example/project/repository/DocumentRepository.kt#L340)|insertLink|IllegalArgument|`Unsupported link type: $linkType`|

## PermissionRepository

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[22](../../server/src/main/kotlin/org/example/project/repository/PermissionRepository.kt#L22)|create|Conflict|`Permission already exists for role`|
|[38](../../server/src/main/kotlin/org/example/project/repository/PermissionRepository.kt#L38)|delete|NotFound|`permission`|

## ProjectRepository

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[81](../../server/src/main/kotlin/org/example/project/repository/ProjectRepository.kt#L81)|create|NotFound|`project`|
|[92](../../server/src/main/kotlin/org/example/project/repository/ProjectRepository.kt#L92)|open|NotFound|`project`|
|[94](../../server/src/main/kotlin/org/example/project/repository/ProjectRepository.kt#L94)|open|Conflict|`Project was modified concurrently`|
|[97](../../server/src/main/kotlin/org/example/project/repository/ProjectRepository.kt#L97)|open|Conflict|`Project can only be opened from DRAFT status`|
|[111](../../server/src/main/kotlin/org/example/project/repository/ProjectRepository.kt#L111)|open|Conflict|`Project was modified concurrently`|
|[214](../../server/src/main/kotlin/org/example/project/repository/ProjectRepository.kt#L214)|close|Conflict|`Project was modified concurrently`|
|[218](../../server/src/main/kotlin/org/example/project/repository/ProjectRepository.kt#L218)|requireOpenForRelatedWork|NotFound|`project`|
|[220](../../server/src/main/kotlin/org/example/project/repository/ProjectRepository.kt#L220)|requireOpenForRelatedWork|Conflict|`Cannot add work to a closed project`|

## RoleRepository

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[45](../../server/src/main/kotlin/org/example/project/repository/RoleRepository.kt#L45)|update|NotFound|`role`|
|[58](../../server/src/main/kotlin/org/example/project/repository/RoleRepository.kt#L58)|delete|NotFound|`role`|

## UserRepository

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[79](../../server/src/main/kotlin/org/example/project/repository/UserRepository.kt#L79)|update|NotFound|`user`|
|[81](../../server/src/main/kotlin/org/example/project/repository/UserRepository.kt#L81)|update|Conflict|`User was modified concurrently`|
|[94](../../server/src/main/kotlin/org/example/project/repository/UserRepository.kt#L94)|setActive|NotFound|`user`|
|[96](../../server/src/main/kotlin/org/example/project/repository/UserRepository.kt#L96)|setActive|Conflict|`User was modified concurrently`|
|[107](../../server/src/main/kotlin/org/example/project/repository/UserRepository.kt#L107)|updatePassword|NotFound|`user`|
|[109](../../server/src/main/kotlin/org/example/project/repository/UserRepository.kt#L109)|updatePassword|Conflict|`User was modified concurrently`|

## AnalyticsService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[176](../../server/src/main/kotlin/org/example/project/service/AnalyticsService.kt#L176)|exportCsv|Validation|`Unsupported export domain: $domain`|
|[203](../../server/src/main/kotlin/org/example/project/service/AnalyticsService.kt#L203)|createDocumentTemplate|Validation|`code, name and docType are required`|
|[207](../../server/src/main/kotlin/org/example/project/service/AnalyticsService.kt#L207)|createDocumentTemplate|Conflict|`Document template code already exists: $code`|

## ApprovalService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[74](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L74)|getTemplate|NotFound|`approval_template`|
|[83](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L83)|startRoute|NotFound|`approval_template`|
|[85](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L85)|startRoute|Validation|`Approval template is not active`|
|[88](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L88)|startRoute|Validation|`Template target type does not match the request target type`|
|[95](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L95)|startRoute|Validation|`Approval template has no stages`|
|[107](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L107)|startRoute|Conflict|`Idempotency key was already used for another request`|
|[113](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L113)|startRoute|Conflict|`Target already has an active approval route`|
|[164](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L164)|startRoute|Conflict|`Idempotency key was already used for another request`|
|[169](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L169)|startRoute|Conflict|`Target already has an active approval route`|
|[175](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L175)|getRoute|NotFound|`approval_route`|
|[192](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L192)|decide|Validation|`Comment is required for REJECT or RETURN decision`|
|[200](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L200)|decide|NotFound|`approval_route`|
|[202](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L202)|decide|Conflict|`Approval route is not active`|
|[206](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L206)|decide|Conflict|`Current stage not found`|
|[208](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L208)|decide|Conflict|`Current stage is not active`|
|[211](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L211)|decide|Conflict|`Current user already decided on this stage`|
|[214](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L214)|decide|Forbidden|`Current user is not an approver of the current stage`|
|[227](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L227)|decide|Conflict|`Current user already decided on this stage`|
|[257](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L257)|cancelRoute|Validation|`Cancellation reason is required`|
|[261](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L261)|cancelRoute|NotFound|`approval_route`|
|[263](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L263)|cancelRoute|Conflict|`Approval route is not active`|
|[267](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L267)|cancelRoute|Conflict|`Approval route was modified concurrently`|
|[287](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L287)|addAssignee|NotFound|`approval_route`|
|[289](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L289)|addAssignee|Conflict|`Approval route is not active`|
|[292](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L292)|addAssignee|NotFound|`approval_route_stage`|
|[294](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L294)|addAssignee|Validation|`Stage does not belong to the route`|
|[297](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L297)|addAssignee|Conflict|`Assignees of a finished stage cannot be changed`|
|[328](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L328)|removeAssignee|NotFound|`approval_route`|
|[330](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L330)|removeAssignee|Conflict|`Approval route is not active`|
|[333](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L333)|removeAssignee|NotFound|`approval_route_stage`|
|[335](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L335)|removeAssignee|Validation|`Stage does not belong to the route`|
|[338](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L338)|removeAssignee|Conflict|`Assignees of a finished stage cannot be changed`|
|[341](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L341)|removeAssignee|NotFound|`approval_route_assignee`|
|[343](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L343)|removeAssignee|Validation|`Assignee does not belong to the stage`|
|[346](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L346)|removeAssignee|Conflict|`Assignee already has a decision on this stage`|
|[349](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L349)|removeAssignee|Validation|`Stage must retain at least one assignee`|
|[371](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L371)|requireCurrentTargetVersion|Conflict|`Target version changed since the route started; restart the approval`|
|[381](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L381)|completeStageAndAdvance|Conflict|`Stage was modified concurrently`|
|[388](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L388)|completeStageAndAdvance|Conflict|`Stage was modified concurrently`|
|[391](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L391)|completeStageAndAdvance|Conflict|`Approval route was modified concurrently`|
|[396](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L396)|completeStageAndAdvance|Conflict|`Approval route was modified concurrently`|
|[416](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L416)|terminateRoute|Conflict|`Stage was modified concurrently`|
|[419](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L419)|terminateRoute|Conflict|`Approval route was modified concurrently`|
|[474](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L474)|port|Validation|`Approval target type is not supported yet: $targetType`|
|[483](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L483)|normalizeTargetType|Validation|`Target type is required`|
|[492](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L492)|requireTemplateRead|Forbidden|`Missing permission approvals:manage_templates or approvals:start`|
|[498](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L498)|validateTemplate|Validation|`Template code is required`|
|[501](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L501)|validateTemplate|Validation|`Template name is required`|
|[504](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L504)|validateTemplate|Validation|`Template must have at least one stage`|
|[509](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L509)|validateTemplate|Validation|`Stage number must be positive`|
|[512](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L512)|validateTemplate|Validation|`Duplicate stage number: ${stage.stageNo}`|
|[515](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L515)|validateTemplate|Validation|`Stage name is required`|
|[518](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L518)|validateTemplate|Validation|`Decision policy is required explicitly (ALL or ANY)`|
|[524](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L524)|validateTemplate|Validation|`Stage must have at least one assignee`|
|[536](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L536)|validateAssignee|Validation|`USER assignee requires userId and no roleId`|
|[538](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L538)|validateAssignee|NotFound|`user`|
|[540](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L540)|validateAssignee|Validation|`Assignee user must be active`|
|[545](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L545)|validateAssignee|Validation|`ROLE assignee requires roleId and no userId`|
|[547](../../server/src/main/kotlin/org/example/project/service/ApprovalService.kt#L547)|validateAssignee|NotFound|`role`|

## ApprovalTargetAdapters

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[25](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L25)|ensureStartAllowed|NotFound|`purchase_order`|
|[27](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L27)|ensureStartAllowed|Conflict|`Purchase order approval can only start from PENDING_APPROVAL; current status is ${row.status}`|
|[37](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L37)|ensureReadAllowed|NotFound|`purchase_order`|
|[43](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L43)|currentTargetVersion|NotFound|`purchase_order`|
|[57](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L57)|completeApproval|Conflict|`Purchase order version conflict on approval`|
|[71](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L71)|ensureStartAllowed|NotFound|`document`|
|[78](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L78)|ensureReadAllowed|NotFound|`document`|
|[84](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L84)|currentTargetVersion|NotFound|`document`|
|[93](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L93)|completeApproval|Conflict|`Document version conflict on approval`|
|[107](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L107)|ensureStartAllowed|NotFound|`production_order`|
|[114](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L114)|ensureReadAllowed|NotFound|`production_order`|
|[120](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L120)|currentTargetVersion|NotFound|`production_order`|
|[130](../../server/src/main/kotlin/org/example/project/service/ApprovalTargetAdapters.kt#L130)|completeApproval|Conflict|`Production order version conflict on approval`|

## AssistantFileExtractor

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[37](../../server/src/main/kotlin/org/example/project/service/AssistantFileExtractor.kt#L37)|extract|Validation|`Можно прикрепить не более $MAX_ASSISTANT_FILES файлов за один запрос`|
|[49](../../server/src/main/kotlin/org/example/project/service/AssistantFileExtractor.kt#L49)|extract|Validation|`Некорректные данные файла: $fileName`|
|[53](../../server/src/main/kotlin/org/example/project/service/AssistantFileExtractor.kt#L53)|extract|Validation|`Файл пуст: $fileName`|
|[56](../../server/src/main/kotlin/org/example/project/service/AssistantFileExtractor.kt#L56)|extract|Validation|`Файл $fileName превышает 15 МиБ`|
|[60](../../server/src/main/kotlin/org/example/project/service/AssistantFileExtractor.kt#L60)|extract|Validation|`Общий размер прикреплённых файлов превышает 25 МиБ`|
|[76](../../server/src/main/kotlin/org/example/project/service/AssistantFileExtractor.kt#L76)|extract|Validation|`Неподдерживаемый формат файла «$fileName». Поддерживаются: PDF, JPG/PNG/WEBP, MD, TXT, CSV, JSON, XML.`|
|[117](../../server/src/main/kotlin/org/example/project/service/AssistantFileExtractor.kt#L117)|extractPdf|Validation|`Не удалось прочитать PDF «$fileName»: ${e.message ?: `|

## AssistantService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[105](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L105)|requireAdmin|Forbidden|`Только администратор может изменять настройки ИИ-помощника`|
|[124](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L124)|updateSettings|Validation|`Хранилище настроек не инициализировано`|
|[130](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L130)|startDeviceCodeOAuth|Validation|`Хранилище настроек не инициализировано`|
|[140](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L140)|pollDeviceCodeOAuth|Validation|`Хранилище настроек не инициализировано`|
|[146](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L146)|startOAuth|Validation|`Хранилище настроек не инициализировано`|
|[156](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L156)|exchangeOAuthCode|Validation|`Хранилище настроек не инициализировано`|
|[162](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L162)|disconnectOAuth|Validation|`Хранилище настроек не инициализировано`|
|[188](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L188)|chat|Validation|`Введите сообщение или прикрепите файл для помощника`|
|[193](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L193)|chat|Validation|`Введите сообщение или прикрепите файл для помощника`|
|[320](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L320)|confirmDraft|Validation|`Этот черновик уже выполнен`|
|[492](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L492)|executeAction|Validation|`Не указано название задачи`|
|[517](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L517)|executeAction|Validation|`Не указано название проекта`|
|[541](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L541)|executeAction|Validation|`Не указан код склада`|
|[543](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L543)|executeAction|Validation|`Не указано название склада`|
|[554](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L554)|executeAction|Validation|`Не указан warehouseId для ячейки`|
|[556](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L556)|executeAction|Validation|`Не указан код ячейки`|
|[573](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L573)|executeAction|Validation|`Не удалось определить номенклатуру для резерва`|
|[575](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L575)|executeAction|Validation|`Не удалось определить склад для резерва`|
|[577](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L577)|executeAction|Validation|`Не удалось определить ячейку для резерва`|
|[599](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L599)|executeAction|Validation|`Сервис приёмок недоступен`|
|[601](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L601)|executeAction|Validation|`Не удалось определить склад для приёмки`|
|[603](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L603)|executeAction|Validation|`Не удалось определить ячейку для приёмки`|
|[605](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L605)|executeAction|Validation|`Не удалось определить номенклатуру для приёмки`|
|[636](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L636)|executeAction|Validation|`Сервис выдач недоступен`|
|[638](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L638)|executeAction|Validation|`Не удалось определить склад для выдачи`|
|[640](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L640)|executeAction|Validation|`Не удалось определить номенклатуру для выдачи`|
|[663](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L663)|executeAction|Validation|`Не удалось создать выдачу: HTTP ${resp.status.value}`|
|[673](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L673)|executeAction|Validation|`Сервис перемещений недоступен`|
|[675](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L675)|executeAction|Validation|`Не указан склад-отправитель`|
|[677](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L677)|executeAction|Validation|`Не указана ячейка-отправитель`|
|[680](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L680)|executeAction|Validation|`Не указана ячейка-получатель`|
|[682](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L682)|executeAction|Validation|`Не удалось определить номенклатуру для перемещения`|
|[700](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L700)|executeAction|Validation|`Не удалось создать перемещение: HTTP ${resp.status.value}`|
|[710](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L710)|executeAction|Validation|`Сервис претензий поставщику недоступен`|
|[712](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L712)|executeAction|Validation|`Не удалось определить поставщика для претензии`|
|[716](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L716)|executeAction|Validation|`Не указано описание претензии`|
|[734](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L734)|executeAction|Validation|`Сервис документов недоступен`|
|[736](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L736)|executeAction|Validation|`Не указано название документа`|
|[753](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L753)|executeAction|Validation|`Не указан projectId для производственного заказа`|
|[755](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L755)|executeAction|Validation|`Не указан productModelId для производственного заказа`|
|[757](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L757)|executeAction|Validation|`Не указан bomRevisionId для производственного заказа`|
|[776](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L776)|executeAction|Validation|`Сервис согласований недоступен`|
|[778](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L778)|executeAction|Validation|`Не указан routeId маршрута согласования`|
|[780](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L780)|executeAction|Validation|`Не указано решение (APPROVE / REJECT / RETURN)`|
|[782](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L782)|executeAction|Validation|`Некорректное решение: $decisionStr`|
|[785](../../server/src/main/kotlin/org/example/project/service/AssistantService.kt#L785)|executeAction|Validation|`Для отклонения или возврата нужен комментарий`|

## AssistantSettingsStore

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[260](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L260)|startDeviceCodeOAuth|Validation|`Не удалось запросить код устройства OpenAI: ${e.message}`|
|[265](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L265)|startDeviceCodeOAuth|Validation|`OpenAI отклонил запрос кода устройства (HTTP ${resp.statusCode()}): $detail`|
|[269](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L269)|startDeviceCodeOAuth|Validation|`Некорректный JSON от OpenAI при запросе кода устройства`|
|[272](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L272)|startDeviceCodeOAuth|Validation|`Ответ OpenAI не содержит device_auth_id`|
|[274](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L274)|startDeviceCodeOAuth|Validation|`Ответ OpenAI не содержит user_code`|
|[291](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L291)|pollDeviceCodeOAuth|Validation|`Не указан device_auth_id или user_code`|
|[494](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L494)|exchangeOAuthCode|Validation|`Пустой код авторизации OAuth`|
|[519](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L519)|exchangeOAuthCode|Validation|`Не удалось связаться с OAuth token endpoint: ${e.message}`|
|[523](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L523)|exchangeOAuthCode|Validation|`OAuth-сервер отклонил обмен кода (HTTP ${resp.statusCode()})`|
|[528](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L528)|exchangeOAuthCode|Validation|`Ответ OAuth не содержит access_token`|
|[587](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L587)|sendModelsRequest|Validation|`Не удалось получить список моделей от OpenAI: ${e.message}`|
|[596](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L596)|sendModelsRequest|Validation|`Не удалось получить список моделей от OpenAI: ${e.message}`|
|[602](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L602)|sendModelsRequest|Validation|`OpenAI отклонил запрос списка моделей (HTTP ${resp.statusCode()}): $detail`|
|[660](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L660)|validateHttpUrl|Validation|`Некорректный $label: $value`|
|[662](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L662)|validateHttpUrl|Validation|`$label должен начинаться с http:// или https://`|
|[665](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L665)|validateHttpUrl|Validation|`$label должен содержать хост`|
|[668](../../server/src/main/kotlin/org/example/project/service/AssistantSettingsStore.kt#L668)|validateHttpUrl|Validation|`Порт в $label должен быть от 1 до 65535`|

## AttachmentService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[151](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L151)|download|NotFound|`attachment`|
|[156](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L156)|download|NotFound|`attachment_file`|
|[167](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L167)|delete|NotFound|`attachment`|
|[173](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L173)|delete|NotFound|`attachment`|
|[197](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L197)|requireNomenclatureExists|NotFound|`nomenclature`|
|[209](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L209)|checkReport|NotFound|`contract_point`|
|[213](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L213)|checkReport|Forbidden|`Изменение файлов отчёта недоступно`|
|[220](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L220)|requireReadAccess|NotFound|`task`|
|[223](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L223)|requireReadAccess|Forbidden|`Access to task attachments denied`|
|[227](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L227)|requireReadAccess|NotFound|`project`|
|[232](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L232)|requireReadAccess|Forbidden|`Access to project attachments denied`|
|[239](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L239)|requireReadAccess|Forbidden|`Access to nomenclature attachments denied`|
|[244](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L244)|requireReadAccess|NotFound|`attachment`|
|[247](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L247)|requireReadAccess|Forbidden|`Access to message attachments denied`|
|[252](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L252)|requireReadAccess|NotFound|`attachment`|
|[254](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L254)|requireReadAccess|Forbidden|`Access to message attachments denied`|
|[257](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L257)|requireReadAccess|NotFound|`attachment`|
|[265](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L265)|requireWriteAccess|NotFound|`task`|
|[268](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L268)|requireWriteAccess|Forbidden|`Upload/delete of task attachments denied`|
|[271](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L271)|requireWriteAccess|Forbidden|`Task is closed`|
|[275](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L275)|requireWriteAccess|NotFound|`project`|
|[279](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L279)|requireWriteAccess|Forbidden|`Upload/delete of project attachments denied`|
|[285](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L285)|requireWriteAccess|Forbidden|`Upload/delete of nomenclature attachments denied`|
|[290](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L290)|requireWriteAccess|NotFound|`attachment`|
|[293](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L293)|requireWriteAccess|Forbidden|`Delete of message attachments denied`|
|[296](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L296)|requireWriteAccess|Forbidden|`Task is closed`|
|[301](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L301)|requireWriteAccess|NotFound|`attachment`|
|[303](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L303)|requireWriteAccess|Forbidden|`Delete of message attachments denied`|
|[306](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L306)|requireWriteAccess|NotFound|`attachment`|
|[364](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L364)|validateFileName|Validation|`File name is required`|
|[368](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L368)|validateFileName|Validation|`File extension is not allowed`|
|[381](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L381)|validateMimeType|Validation|`File content type does not match its extension`|
|[393](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L393)|readContentLimited|Validation|`File exceeds maximum size of ${MAX_FILE_SIZE_BYTES / 1024 / 1024} MB`|
|[399](../../server/src/main/kotlin/org/example/project/service/AttachmentService.kt#L399)|readContentLimited|Validation|`Empty files are not allowed`|

## AuthService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[21](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L21)|bootstrap|Validation|`Login is required`|
|[22](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L22)|bootstrap|Validation|`Full name is required`|
|[31](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L31)|bootstrap|Unauthorized|`Bootstrap is only allowed when no users exist`|
|[67](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L67)|login|Validation|`Login and password are required`|
|[74](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L74)|login|TooManyRequests|`Too many login attempts`|
|[81](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L81)|login|Unauthorized|`Invalid login or password`|
|[86](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L86)|login|Unauthorized|`Invalid login or password`|
|[90](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L90)|login|Unauthorized|`Invalid login or password`|
|[112](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L112)|me|Unauthorized|`Session user not found`|
|[119](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L119)|changePassword|Unauthorized|`Session user not found`|
|[122](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L122)|changePassword|Unauthorized|`Invalid login or password`|
|[137](../../server/src/main/kotlin/org/example/project/service/AuthService.kt#L137)|validatePassword|Validation|`Password must be at least 6 characters long`|

## BomExplosionCalculator

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[34](../../server/src/main/kotlin/org/example/project/service/BomExplosionCalculator.kt#L34)|validate|Validation|`loss_pct cannot be 100%`|
|[42](../../server/src/main/kotlin/org/example/project/service/BomExplosionCalculator.kt#L42)|explode|Validation|`loss_pct cannot be 100%`|
|[62](../../server/src/main/kotlin/org/example/project/service/BomExplosionCalculator.kt#L62)|validateNoCycles|Validation|`Cycle detected in BOM hierarchy`|
|[76](../../server/src/main/kotlin/org/example/project/service/BomExplosionCalculator.kt#L76)|visit|Validation|`Cycle detected in BOM nomenclature`|
|[115](../../server/src/main/kotlin/org/example/project/service/BomExplosionCalculator.kt#L115)|explodeNode|Validation|`loss_pct cannot be 100%`|

## BomService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[30](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L30)|createProductModel|Validation|`Product model code is required`|
|[33](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L33)|createProductModel|Validation|`Product model name is required`|
|[37](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L37)|createProductModel|Conflict|`Product model code already exists: $code`|
|[64](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L64)|getProductModel|NotFound|`product_model`|
|[79](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L79)|updateProductModel|NotFound|`product_model`|
|[81](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L81)|updateProductModel|Conflict|`Product model was modified concurrently`|
|[83](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L83)|updateProductModel|Validation|`Name must not be blank`|
|[97](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L97)|updateProductModel|Conflict|`Product model was modified concurrently`|
|[115](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L115)|createRevision|NotFound|`product_model`|
|[118](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L118)|createRevision|Validation|`Revision number is required`|
|[122](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L122)|createRevision|Conflict|`Revision number already exists for this model: $number`|
|[146](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L146)|copyRevision|Validation|`Revision number is required`|
|[149](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L149)|copyRevision|Validation|`Change reason is required`|
|[152](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L152)|copyRevision|NotFound|`bom_revision`|
|[155](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L155)|copyRevision|Conflict|`Revision number already exists for this model: $number`|
|[181](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L181)|getRevision|NotFound|`bom_revision`|
|[187](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L187)|listRevisions|NotFound|`product_model`|
|[200](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L200)|approveRevision|NotFound|`bom_revision`|
|[202](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L202)|approveRevision|Conflict|`BOM revision was modified concurrently`|
|[205](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L205)|approveRevision|Conflict|`Only DRAFT revision can be approved`|
|[215](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L215)|approveRevision|Conflict|`BOM revision was modified concurrently`|
|[232](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L232)|activateRevision|NotFound|`bom_revision`|
|[234](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L234)|activateRevision|Conflict|`BOM revision was modified concurrently`|
|[237](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L237)|activateRevision|Conflict|`Only APPROVED revision can be activated`|
|[248](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L248)|activateRevision|Conflict|`BOM revision was modified concurrently`|
|[263](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L263)|ensureRevisionReadyForHandoff|NotFound|`bom_revision`|
|[276](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L276)|ensureRevisionReadyForHandoff|Conflict|`BOM revision was modified concurrently`|
|[290](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L290)|ensureRevisionReadyForHandoff|Conflict|`BOM revision was modified concurrently`|
|[297](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L297)|ensureRevisionReadyForHandoff|Conflict|`Demand can only be created from DRAFT (with bom:approve), APPROVED or ACTIVE BOM revision`|
|[312](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L312)|replaceRevision|NotFound|`bom_revision`|
|[314](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L314)|replaceRevision|Conflict|`BOM revision was modified concurrently`|
|[317](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L317)|replaceRevision|Conflict|`Only ACTIVE revision can be replaced`|
|[324](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L324)|replaceRevision|Conflict|`BOM revision was modified concurrently`|
|[341](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L341)|cancelRevision|NotFound|`bom_revision`|
|[343](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L343)|cancelRevision|Conflict|`BOM revision was modified concurrently`|
|[346](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L346)|cancelRevision|Conflict|`Only DRAFT revision can be cancelled`|
|[353](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L353)|cancelRevision|Conflict|`BOM revision was modified concurrently`|
|[371](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L371)|createBomLine|NotFound|`bom_revision`|
|[373](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L373)|createBomLine|Conflict|`BOM lines can only be edited in DRAFT revision`|
|[377](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L377)|createBomLine|Validation|`Unit is required`|
|[415](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L415)|updateBomLine|NotFound|`bom_line`|
|[417](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L417)|updateBomLine|NotFound|`bom_revision`|
|[419](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L419)|updateBomLine|Conflict|`BOM lines can only be edited in DRAFT revision`|
|[421](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L421)|updateBomLine|Validation|`Unit must not be blank`|
|[426](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L426)|updateBomLine|Validation|`No fields to update`|
|[432](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L432)|updateBomLine|Validation|`loss_pct cannot be 100%`|
|[445](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L445)|updateBomLine|NotFound|`bom_line`|
|[457](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L457)|deleteBomLine|NotFound|`bom_line`|
|[459](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L459)|deleteBomLine|NotFound|`bom_revision`|
|[461](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L461)|deleteBomLine|Conflict|`BOM lines can only be deleted in DRAFT revision`|
|[465](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L465)|deleteBomLine|NotFound|`bom_line`|
|[477](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L477)|listBomLines|NotFound|`bom_revision`|
|[484](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L484)|diffRevisions|NotFound|`bom_revision`|
|[485](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L485)|diffRevisions|NotFound|`bom_revision`|
|[564](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L564)|explodeRevision|NotFound|`bom_revision`|
|[566](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L566)|explodeRevision|Conflict|`Explosion is allowed only for APPROVED or ACTIVE revisions`|
|[570](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L570)|explodeRevision|NotFound|`product_model`|
|[638](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L638)|validateBomLineRequest|NotFound|`bom_line`|
|[640](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L640)|validateBomLineRequest|Validation|`Parent line belongs to another revision`|
|[645](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L645)|validateBomLineRequest|NotFound|`bom_line`|
|[647](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L647)|validateBomLineRequest|Validation|`Substitute target belongs to another revision`|
|[651](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L651)|validateBomLineRequest|NotFound|`nomenclature`|
|[654](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L654)|validateBomLineRequest|NotFound|`nomenclature`|
|[657](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L657)|validateBomLineRequest|Validation|`Parent and child nomenclature must differ`|
|[660](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L660)|validateBomLineRequest|Validation|`loss_pct cannot be 100%`|
|[666](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L666)|validateBomLineRequest|Validation|`Cycle detected in BOM hierarchy`|
|[693](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L693)|resolveLevel|Validation|`Root line level must be 1`|
|[697](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L697)|resolveLevel|NotFound|`bom_line`|
|[699](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L699)|resolveLevel|Validation|`Level must be parent.level + 1`|
|[706](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L706)|resolveLevel|NotFound|`bom_line`|
|[713](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L713)|ensureUserExists|NotFound|`user`|
|[719](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L719)|parseQuantity|Validation|`Invalid quantity: $value`|
|[721](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L721)|parseQuantity|Validation|`Quantity must be positive`|
|[728](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L728)|parseLossPct|Validation|`Invalid loss_pct: $value`|
|[730](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L730)|parseLossPct|Validation|`loss_pct must be between 0 and 100`|
|[737](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L737)|parseConsumptionRate|Validation|`Invalid consumption_rate: $value`|
|[739](../../server/src/main/kotlin/org/example/project/service/BomService.kt#L739)|parseConsumptionRate|Validation|`consumption_rate must be non-negative`|

## ChatService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[35](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L35)|listMessages|NotFound|`task`|
|[37](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L37)|listMessages|Forbidden|`Access to task chat denied`|
|[51](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L51)|validateMultipartMessage|Validation|`Idempotency key is required`|
|[63](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L63)|prepareMessageFile|Validation|`File attachments are not available`|
|[80](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L80)|sendMessage|Validation|`Message content is required`|
|[83](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L83)|sendMessage|Validation|`Idempotency key is required`|
|[90](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L90)|sendMessage|NotFound|`task`|
|[186](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L186)|addSystemEvent|Forbidden|`Missing permission tasks:system_event`|
|[189](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L189)|addSystemEvent|Validation|`Event content is required`|
|[193](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L193)|addSystemEvent|NotFound|`task`|
|[196](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L196)|addSystemEvent|Forbidden|`Missing permission tasks:system_event`|
|[277](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L277)|markRead|Validation|`Invalid read cursor`|
|[282](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L282)|markRead|NotFound|`task`|
|[341](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L341)|changeReaction|Validation|`Invalid emoji`|
|[346](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L346)|changeReaction|NotFound|`task`|
|[384](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L384)|setDialogPinned|NotFound|`task`|
|[427](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L427)|editMessage|Validation|`Message content is required`|
|[430](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L430)|editMessage|Validation|`Message version is required`|
|[433](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L433)|editMessage|NotFound|`task`|
|[438](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L438)|editMessage|Forbidden|`Only message author can edit it`|
|[440](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L440)|editMessage|Conflict|`Revoked message cannot be edited`|
|[441](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L441)|editMessage|Conflict|`Message was modified concurrently`|
|[444](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L444)|editMessage|Conflict|`Message was modified concurrently`|
|[471](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L471)|revokeMessage|Validation|`Message version is required`|
|[474](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L474)|revokeMessage|NotFound|`task`|
|[479](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L479)|revokeMessage|Forbidden|`Only message author can revoke it`|
|[481](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L481)|revokeMessage|Conflict|`Message is already revoked`|
|[482](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L482)|revokeMessage|Conflict|`Message was modified concurrently`|
|[485](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L485)|revokeMessage|Conflict|`Message was modified concurrently`|
|[511](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L511)|forwardMessage|Validation|`Only task targets are supported`|
|[514](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L514)|forwardMessage|Validation|`Idempotency key is required`|
|[523](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L523)|forwardMessage|NotFound|`task`|
|[599](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L599)|searchMessages|NotFound|`task`|
|[601](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L601)|searchMessages|Forbidden|`Access to task chat denied`|
|[632](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L632)|resolveMentions|Validation|`Mention @$fullName is ambiguous`|
|[741](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L741)|requireReadableTask|NotFound|`task`|
|[743](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L743)|requireReadableTask|Forbidden|`Access to task chat denied`|
|[748](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L748)|requireWritableTask|NotFound|`task`|
|[750](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L750)|requireWritableTask|Forbidden|`Write access to task chat denied`|
|[752](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L752)|requireWritableTask|Forbidden|`Task is closed`|
|[757](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L757)|messageInTask|NotFound|`message`|
|[763](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L763)|requireUserMessage|Forbidden|`Only user messages support this operation`|
|[769](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L769)|requireForwardableMessage|Conflict|`Revoked message cannot be forwarded`|
|[776](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L776)|validateReplyTarget|Validation|`Reply target not found in this task`|
|[784](../../server/src/main/kotlin/org/example/project/service/ChatService.kt#L784)|validateReadTarget|Validation|`Message not found in this task`|

## ContractCalendar

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[16](../../server/src/main/kotlin/org/example/project/service/ContractCalendar.kt#L16)|parse|Validation|`Проверьте год`|
|[19](../../server/src/main/kotlin/org/example/project/service/ContractCalendar.kt#L19)|parse|Validation|`Проверьте дату. Формат ГГГГ-ММ-ДД`|
|[23](../../server/src/main/kotlin/org/example/project/service/ContractCalendar.kt#L23)|plan|Validation|`Срок сдачи раньше даты договора`|
|[26](../../server/src/main/kotlin/org/example/project/service/ContractCalendar.kt#L26)|plan|Validation|`Нужны пять возрастающих нормативов от 0 до 100%, последний — 100%`|

## ContractScheduleService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[35](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L35)|get|NotFound|`project`|
|[41](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L41)|load|NotFound|`contract_schedule`|
|[46](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L46)|checkRead|Forbidden|`Нет доступа к проекту`|
|[50](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L50)|lock|NotFound|`project`|
|[52](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L52)|lock|Conflict|`Проект закрыт`|
|[57](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L57)|checkVersion|Conflict|`График изменился. Обновите данные`|
|[68](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L68)|save|Forbidden|`Управление графиком доступно руководителю проекта`|
|[72](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L72)|save|Validation|`Укажите номер договора до 100 символов`|
|[73](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L73)|save|Validation|`Выберите ведущего из участников проекта`|
|[74](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L74)|save|Validation|`Укажите от 0 до 365 дней`|
|[76](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L76)|save|Validation|`Максимум 2000 символов в каждом поле`|
|[80](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L80)|save|Validation|`Укажите причину пересчёта сроков`|
|[81](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L81)|save|Conflict|`Все отчёты уже приняты`|
|[83](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L83)|save|Conflict|`Номер договора с принятыми отчётами менять нельзя`|
|[89](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L89)|save|Validation|`Новые сроки противоречат плану уже принятых этапов`|
|[101](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L101)|save|Validation|`Норматив принятого этапа менять нельзя`|
|[118](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L118)|command|Forbidden|`Недостаточно прав для этого действия`|
|[121](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L121)|command|Validation|`Нет такого этапа`|
|[123](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L123)|command|Validation|`Максимум 2000 символов`|
|[125](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L125)|command|Validation|`Добавьте отчёт или укажите причину изменения`|
|[128](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L128)|command|Conflict|`Отчёт уже принят`|
|[133](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L133)|command|Validation|`Выберите другую дату между $min и $max`|
|[139](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L139)|command|Conflict|`Подтверждайте этапы по порядку`|
|[145](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L145)|command|Conflict|`Можно вернуть только последний принятый этап`|
|[161](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt#L161)|processDue|NotFound|`project`|

## ConversationMessengerService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[76](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L76)|updateConversation|Validation|`Only groups and channels can be updated`|
|[81](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L81)|updateConversation|Validation|`Title cannot be blank`|
|[106](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L106)|updateMembers|Validation|`Members can only be managed in groups and channels`|
|[134](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L134)|leaveConversation|Validation|`You can only leave groups or channels`|
|[147](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L147)|pinMessage|NotFound|`message`|
|[173](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L173)|unpinMessage|NotFound|`message`|
|[224](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L224)|createPoll|Validation|`Poll question is required`|
|[227](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L227)|createPoll|Validation|`Poll requires 2 to 10 options`|
|[268](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L268)|createPoll|NotFound|`message`|
|[281](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L281)|votePoll|NotFound|`poll`|
|[283](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L283)|votePoll|Validation|`Poll is closed`|
|[293](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L293)|votePoll|Validation|`Select at least one option`|
|[330](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L330)|listThreadMessages|NotFound|`message`|
|[354](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L354)|sendThreadReply|NotFound|`message`|
|[356](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L356)|sendThreadReply|Validation|`Nested threads are not supported`|
|[360](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L360)|sendThreadReply|Validation|`Reply content is required`|
|[411](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L411)|scheduleOrSendSilent|Validation|`Message content is required`|
|[415](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L415)|scheduleOrSendSilent|Validation|`Invalid scheduledAt ISO-8601 timestamp`|
|[574](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L574)|requireAccessible|NotFound|`conversation`|
|[576](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L576)|requireAccessible|Forbidden|`Access to conversation denied`|
|[600](../../server/src/main/kotlin/org/example/project/service/ConversationMessengerService.kt#L600)|requireGroupOrChannelManage|Forbidden|`Insufficient permissions to manage this conversation`|

## ConversationService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[39](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L39)|create|Validation|`Project and task chats are managed via their own endpoints`|
|[50](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L50)|createDirect|Validation|`Direct conversation requires exactly one other member`|
|[57](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L57)|createDirect|Validation|`Member not found or inactive`|
|[91](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L91)|createGroup|Validation|`Group title is required`|
|[95](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L95)|createGroup|Validation|`Group conversation requires at least one other member`|
|[101](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L101)|createGroup|Validation|`Member not found or inactive`|
|[128](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L128)|createChannel|Validation|`Channel title is required`|
|[132](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L132)|createChannel|Validation|`Member not found or inactive`|
|[158](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L158)|get|NotFound|`conversation`|
|[170](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L170)|listMessages|NotFound|`conversation`|
|[198](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L198)|searchMessages|NotFound|`conversation`|
|[202](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L202)|searchMessages|Validation|`Search query is required`|
|[219](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L219)|validateMultipartMessage|NotFound|`conversation`|
|[222](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L222)|validateMultipartMessage|Validation|`Idempotency key is required`|
|[233](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L233)|prepareMessageFile|Validation|`File attachments are not available`|
|[248](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L248)|sendMessage|NotFound|`conversation`|
|[252](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L252)|sendMessage|Validation|`Message content is required`|
|[255](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L255)|sendMessage|Validation|`Idempotency key is required`|
|[278](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L278)|sendMessage|Validation|`Reply target not found in this conversation`|
|[366](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L366)|toggleReaction|Validation|`Invalid emoji`|
|[369](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L369)|toggleReaction|Conflict|`Revoked message cannot be reacted to`|
|[375](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L375)|toggleReaction|Conflict|`Revoked message cannot be reacted to`|
|[411](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L411)|editMessage|Validation|`Message content is required`|
|[414](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L414)|editMessage|Validation|`Message version is required`|
|[420](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L420)|editMessage|Forbidden|`Only message author can edit it`|
|[421](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L421)|editMessage|Conflict|`Revoked message cannot be edited`|
|[423](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L423)|editMessage|Conflict|`Message was modified concurrently`|
|[427](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L427)|editMessage|Conflict|`Message was modified concurrently`|
|[453](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L453)|revokeMessage|Forbidden|`Only message author can revoke it`|
|[454](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L454)|revokeMessage|Conflict|`Message is already revoked`|
|[457](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L457)|revokeMessage|Conflict|`Message was modified concurrently`|
|[483](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L483)|forwardMessage|Validation|`Task conversations are not supported`|
|[486](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L486)|forwardMessage|Validation|`Idempotency key is required`|
|[490](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L490)|forwardMessage|Conflict|`Revoked message cannot be forwarded`|
|[492](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L492)|forwardMessage|NotFound|`conversation`|
|[496](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L496)|forwardMessage|Validation|`Target kind does not match conversation`|
|[507](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L507)|forwardMessage|Conflict|`Revoked message cannot be forwarded`|
|[568](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L568)|markRead|Validation|`Invalid read cursor`|
|[573](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L573)|markRead|Validation|`Invalid read cursor`|
|[608](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L608)|ensureProjectChat|NotFound|`project`|
|[613](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L613)|ensureProjectChat|Forbidden|`Access to project chat denied`|
|[674](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L674)|requireAccess|Forbidden|`Access to conversation denied`|
|[680](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L680)|requireWrite|Forbidden|`Write access to conversation denied`|
|[685](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L685)|accessibleConversation|NotFound|`conversation`|
|[693](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L693)|messageInConversation|NotFound|`message`|
|[718](../../server/src/main/kotlin/org/example/project/service/ConversationService.kt#L718)|resolveMentions|Validation|`Mention @$fullName is ambiguous`|

## DemandApprovalTarget

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[27](../../server/src/main/kotlin/org/example/project/service/DemandApprovalTarget.kt#L27)|ensureStartAllowed|NotFound|`demand`|
|[30](../../server/src/main/kotlin/org/example/project/service/DemandApprovalTarget.kt#L30)|ensureStartAllowed|Conflict|`Approval route can only start for a PENDING_APPROVAL demand; submit the demand first`|
|[38](../../server/src/main/kotlin/org/example/project/service/DemandApprovalTarget.kt#L38)|ensureReadAllowed|NotFound|`demand`|
|[43](../../server/src/main/kotlin/org/example/project/service/DemandApprovalTarget.kt#L43)|currentTargetVersion|NotFound|`demand`|
|[55](../../server/src/main/kotlin/org/example/project/service/DemandApprovalTarget.kt#L55)|completeApproval|Conflict|`Demand changed since the approval route started; restart the approval`|
|[77](../../server/src/main/kotlin/org/example/project/service/DemandApprovalTarget.kt#L77)|ensureAccess|Forbidden|`Access denied`|

## DemandService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[51](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L51)|create|Conflict|`Idempotency key was already used for another request`|
|[129](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L129)|createFromBomInternal|NotFound|`project`|
|[134](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L134)|createFromBomInternal|Forbidden|`You are not a member of this project`|
|[137](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L137)|createFromBomInternal|NotFound|`bom_revision`|
|[139](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L139)|createFromBomInternal|Conflict|`Demand can only be created from APPROVED or ACTIVE BOM revision`|
|[149](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L149)|createFromBomInternal|Conflict|`Idempotency key was already used for another request`|
|[157](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L157)|createFromBomInternal|Validation|`BOM explosion produced no material requirements`|
|[238](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L238)|handoffProjectSpecification|NotFound|`project`|
|[243](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L243)|handoffProjectSpecification|Forbidden|`You are not a member of this project`|
|[246](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L246)|handoffProjectSpecification|Forbidden|`Missing permission demands:create or bom:create`|
|[268](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L268)|handoffProjectSpecification|Validation|`Укажите ревизию спецификации или позиции номенклатуры`|
|[281](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L281)|handoffProjectSpecification|Conflict|`Idempotency key was already used for another request`|
|[357](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L357)|listByProject|NotFound|`project`|
|[361](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L361)|listByProject|Forbidden|`Access to project demands denied`|
|[439](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L439)|submit|NotFound|`demand`|
|[442](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L442)|submit|Conflict|`Demand was modified concurrently`|
|[445](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L445)|submit|Conflict|`Only DRAFT demand can be submitted`|
|[449](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L449)|submit|Validation|`Cannot submit demand without lines`|
|[458](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L458)|submit|Conflict|`Demand was modified concurrently`|
|[477](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L477)|approve|NotFound|`demand`|
|[479](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L479)|approve|Conflict|`Demand has an active approval route; direct approve is not allowed, use the approval route`|
|[484](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L484)|approve|Conflict|`Demand was modified concurrently`|
|[487](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L487)|approve|Conflict|`Only PENDING_APPROVAL demand can be approved`|
|[498](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L498)|approve|Conflict|`Demand was modified concurrently`|
|[517](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L517)|cancel|NotFound|`demand`|
|[519](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L519)|cancel|Conflict|`Demand has an active approval route; cancel the approval route first instead of direct cancel`|
|[525](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L525)|cancel|Conflict|`Demand was modified concurrently`|
|[529](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L529)|cancel|Validation|`Cancellation reason is required`|
|[532](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L532)|cancel|Conflict|`Demand is already cancelled`|
|[536](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L536)|cancel|Conflict|`Cannot cancel demand from status ${demand.status}`|
|[544](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L544)|cancel|Conflict|`Demand was modified concurrently`|
|[575](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L575)|coveragePreview|NotFound|`demand`|
|[613](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L613)|markDemandPaid|NotFound|`demand`|
|[615](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L615)|markDemandPaid|Conflict|`Потребность ${demand.number} отменена`|
|[618](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L618)|markDemandPaid|Conflict|`Сначала должен быть выбран вариант предложения`|
|[636](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L636)|placeDemandOrder|NotFound|`demand`|
|[638](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L638)|placeDemandOrder|Conflict|`Потребность ${demand.number} отменена`|
|[641](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L641)|placeDemandOrder|Conflict|`Сначала должен быть выбран вариант предложения`|
|[663](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L663)|reserveDemandLineStock|Forbidden|`Missing permission to reserve stock for demand`|
|[667](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L667)|reserveDemandLineStock|NotFound|`warehouse`|
|[669](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L669)|reserveDemandLineStock|Validation|`Warehouse is inactive`|
|[678](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L678)|reserveDemandLineStock|NotFound|`demand`|
|[680](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L680)|reserveDemandLineStock|Conflict|`Потребность ${demand.number} отменена`|
|[683](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L683)|reserveDemandLineStock|NotFound|`demand_line`|
|[685](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L685)|reserveDemandLineStock|Validation|`Demand line does not belong to this demand`|
|[688](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L688)|reserveDemandLineStock|Conflict|`Позиция заявки отменена`|
|[699](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L699)|reserveDemandLineStock|Conflict|`Нет свободного остатка на складе или потребность по позиции уже закрыта`|
|[703](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L703)|reserveDemandLineStock|Conflict|`Запрошенное количество превышает открытый дефицит (${openDeficit.stripTrailingZeros().toPlainString()})`|
|[708](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L708)|reserveDemandLineStock|Conflict|`Недостаточно свободного остатка на складе: доступно ${totalFreeStock.stripTrailingZeros().toPlainString()}`|
|[717](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L717)|reserveDemandLineStock|Conflict|`Нет свободного остатка на складе или потребность по позиции уже закрыта`|
|[729](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L729)|reserveDemandLineStock|Conflict|`Stock balance was modified concurrently`|
|[762](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L762)|reserveDemandLineStock|Conflict|`Недостаточно свободного остатка на складе`|
|[824](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L824)|projectSupplyOverview|NotFound|`project`|
|[829](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L829)|projectSupplyOverview|Forbidden|`Access to project supply overview denied`|
|[1101](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1101)|getDetail|NotFound|`demand`|
|[1118](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1118)|ensureAccess|Forbidden|`Access denied`|
|[1126](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1126)|ensureAccess|Forbidden|`Access denied`|
|[1134](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1134)|validateSourceSpecifics|Validation|`projectId is required for PROJECT demand`|
|[1137](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1137)|validateSourceSpecifics|NotFound|`project`|
|[1142](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1142)|validateSourceSpecifics|Forbidden|`You are not a member of this project`|
|[1147](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1147)|validateSourceSpecifics|Validation|`projectId must be null for STOCKPILE demand`|
|[1150](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1150)|validateSourceSpecifics|Validation|`stockpileNote is required for STOCKPILE demand`|
|[1155](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1155)|validateSourceSpecifics|Validation|`projectId must be null for MANUAL demand`|
|[1163](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1163)|validateManualLines|Validation|`At least one line is required`|
|[1168](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1168)|validateManualLines|Validation|`Duplicate line number: ${line.lineNo}`|
|[1171](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1171)|validateManualLines|NotFound|`nomenclature`|
|[1175](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1175)|validateManualLines|Validation|`Unit is required`|
|[1250](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1250)|parseQuantity|Validation|`Invalid quantity: $value`|
|[1252](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1252)|parseQuantity|Validation|`Quantity must be positive`|
|[1261](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L1261)|parseDate|Validation|`Invalid date: $value`|

## DepartmentService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[21](../../server/src/main/kotlin/org/example/project/service/DepartmentService.kt#L21)|create|Validation|`Code is required`|
|[22](../../server/src/main/kotlin/org/example/project/service/DepartmentService.kt#L22)|create|Validation|`Name is required`|
|[24](../../server/src/main/kotlin/org/example/project/service/DepartmentService.kt#L24)|create|Validation|`Department code already exists`|
|[37](../../server/src/main/kotlin/org/example/project/service/DepartmentService.kt#L37)|get|NotFound|`department`|

## DocumentService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[37](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L37)|create|Validation|`Document name is required`|
|[44](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L44)|create|NotFound|`user`|
|[100](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L100)|listByNomenclature|NotFound|`nomenclature`|
|[121](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L121)|update|Validation|`Document name must not be blank`|
|[136](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L136)|update|Conflict|`Document was modified concurrently`|
|[175](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L175)|uploadVersion|NotFound|`document`|
|[180](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L180)|uploadVersion|Validation|`Change reason is required for a new version`|
|[229](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L229)|uploadVersion|Conflict|`Document version was created concurrently`|
|[244](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L244)|approve|NotFound|`document_version`|
|[249](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L249)|approve|Conflict|`Version is not in DRAFT status or was modified concurrently`|
|[273](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L273)|activate|NotFound|`document_version`|
|[280](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L280)|activate|Conflict|`Version is not in APPROVED status or was modified concurrently`|
|[307](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L307)|cancel|NotFound|`document_version`|
|[312](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L312)|cancel|Conflict|`Version is not in DRAFT status or was modified concurrently`|
|[350](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L350)|addLink|Conflict|`Document is already linked to this entity`|
|[358](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L358)|removeLink|NotFound|`document_link`|
|[362](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L362)|removeLink|NotFound|`document_link`|
|[382](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L382)|download|NotFound|`document_version`|
|[386](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L386)|download|NotFound|`document_version`|
|[389](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L389)|download|Forbidden|`Missing permission documents:download`|
|[391](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L391)|download|NotFound|`document_file`|
|[393](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L393)|download|NotFound|`document_file`|
|[397](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L397)|download|NotFound|`document_file`|
|[426](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L426)|validateLinkTarget|NotFound|`link_target`|
|[438](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L438)|validateLinkTarget|Forbidden|`Access to the linked entity denied`|
|[443](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L443)|loadReadable|NotFound|`document`|
|[446](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L446)|loadReadable|NotFound|`document`|
|[467](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L467)|requireManage|Forbidden|`Only document owner or authorized user can modify this document`|
|[472](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L472)|loadFull|NotFound|`document`|
|[483](../../server/src/main/kotlin/org/example/project/service/DocumentService.kt#L483)|parseRetentionDate|Validation|`Invalid retention date`|

## ErpExtrasService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[63](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L63)|requireTaskReadable|NotFound|`task`|
|[86](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L86)|requireTaskReadable|Forbidden|`Access to task $taskId denied`|
|[135](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L135)|addTaskDependency|Validation|`Task cannot depend on itself`|
|[142](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L142)|addTaskDependency|Conflict|`Adding dependency would create a cycle`|
|[169](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L169)|deleteTaskDependency|NotFound|`task_dependency`|
|[248](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L248)|createCounterparty|Validation|`Name is required`|
|[272](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L272)|updateCounterparty|Validation|`Name is required`|
|[290](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L290)|updateCounterparty|Conflict|`Counterparty version conflict or not found`|
|[302](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L302)|addCounterpartyContact|Validation|`Contact name is required`|
|[304](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L304)|addCounterpartyContact|NotFound|`counterparty`|
|[333](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L333)|mergeDemands|Validation|`At least 2 demands are required to merge`|
|[337](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L337)|mergeDemands|NotFound|`demand`|
|[340](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L340)|mergeDemands|Conflict|`Demand ${invalid.number} in status ${invalid.status} cannot be merged`|
|[351](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L351)|mergeDemands|Conflict|`Нельзя объединить потребность $orderedDemandNumber: по ней уже оформлен заказ поставщику`|
|[357](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L357)|mergeDemands|Validation|`Cannot merge demands from different projects`|
|[572](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L572)|attachInstanceDocument|NotFound|`product_instance`|
|[574](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L574)|attachInstanceDocument|NotFound|`document_version`|
|[578](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L578)|attachInstanceDocument|Validation|`Invalid docKind`|
|[618](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L618)|createDocumentTemplate|Validation|`Code and name are required`|
|[644](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L644)|substituteOrderMaterial|NotFound|`nomenclature`|
|[653](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L653)|substituteOrderMaterial|Conflict|`Material version conflict or not found`|
|[684](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L684)|renderProductionOrderPrintHtml|NotFound|`production_order`|
|[829](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L829)|createDelegation|Validation|`Cannot delegate to yourself`|
|[831](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L831)|createDelegation|NotFound|`user`|
|[832](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L832)|createDelegation|Validation|`Delegate user must be active`|
|[834](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L834)|createDelegation|Validation|`Invalid endsAt ISO timestamp`|
|[836](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L836)|createDelegation|Validation|`endsAt must be in the future`|
|[855](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L855)|revokeDelegation|NotFound|`delegation`|
|[889](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L889)|addTaskObjectLink|Validation|`Unsupported objectType: $objectType`|
|[892](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L892)|addTaskObjectLink|Validation|`Invalid objectId`|
|[910](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L910)|requireProjectAccess|NotFound|`project`|
|[919](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L919)|requireProjectAccess|Forbidden|`Access to project $projectId denied`|
|[944](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L944)|createProjectChangeRequest|Validation|`Title and reason are required`|
|[947](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L947)|createProjectChangeRequest|Validation|`Invalid newEndDate format (expected YYYY-MM-DD)`|
|[971](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L971)|bulkTaskAction|Validation|`Unsupported bulk action: ${request.action}`|
|[974](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L974)|bulkTaskAction|Validation|`Cancel reason is required`|
|[980](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L980)|bulkTaskAction|NotFound|`task`|

## FileStorage

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[31](../../server/src/main/kotlin/org/example/project/service/FileStorage.kt#L31)|delete|IO|`Cannot create storage root: ${root.path}`|
|[42](../../server/src/main/kotlin/org/example/project/service/FileStorage.kt#L42)|store|IO|`Storage path already exists: $relativePath`|
|[48](../../server/src/main/kotlin/org/example/project/service/FileStorage.kt#L48)|store|IO|`Cannot move uploaded file into place: $relativePath`|
|[64](../../server/src/main/kotlin/org/example/project/service/FileStorage.kt#L64)|read|NoSuchFile|`Stored file not found: $relativePath`|
|[72](../../server/src/main/kotlin/org/example/project/service/FileStorage.kt#L72)|delete|IO|`Cannot delete stored file: $relativePath`|
|[79](../../server/src/main/kotlin/org/example/project/service/FileStorage.kt#L79)|resolve|IO|`Storage path escapes the storage root: $relativePath`|

## LlmProvider

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[233](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L233)|chatOpenAi|ServiceUnavailable|`Не удалось подключиться к локальной модели (${cfg.baseUrl})`|
|[237](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L237)|chatOpenAi|ServiceUnavailable|`Ошибка локальной модели: HTTP ${response.statusCode()}`|
|[242](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L242)|chatOpenAi|ServiceUnavailable|`Пустой ответ от локальной модели`|
|[244](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L244)|chatOpenAi|ServiceUnavailable|`Пустое сообщение от локальной модели`|
|[253](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L253)|chat|ServiceUnavailable|`ИИ-помощник отключён в конфигурации сервера`|
|[326](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L326)|chat|ServiceUnavailable|`Не удалось подключиться к локальной модели (${settings.baseUrl})`|
|[330](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L330)|chat|ServiceUnavailable|`Ошибка локальной модели: HTTP ${response.statusCode()}`|
|[335](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L335)|chat|ServiceUnavailable|`Пустой ответ от локальной модели`|
|[405](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L405)|chat|ServiceUnavailable|`ИИ-помощник отключён в настройках сервера`|
|[408](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L408)|chat|ServiceUnavailable|`Требуется авторизация ChatGPT OAuth в разделе Администрирование → Помощник ИИ`|
|[528](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L528)|send|ServiceUnavailable|`Не удалось подключиться к Codex API (${dto.oauthBaseUrl}): ${e.message}`|
|[537](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L537)|send|ServiceUnavailable|`Не удалось подключиться к Codex API (${dto.oauthBaseUrl}): ${e.message}`|
|[544](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L544)|send|ServiceUnavailable|`Ошибка ChatGPT Codex API: HTTP ${response.statusCode()}${if (detail.isNotEmpty()) `|
|[619](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L619)|parseCodexSse|ServiceUnavailable|`Ошибка ChatGPT Codex API: $errMsg`|
|[692](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L692)|send|ServiceUnavailable|`Не удалось подключиться к API ChatGPT OAuth (${dto.oauthBaseUrl})`|
|[701](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L701)|send|ServiceUnavailable|`Не удалось подключиться к API ChatGPT OAuth (${dto.oauthBaseUrl})`|
|[708](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L708)|send|ServiceUnavailable|`Ошибка ChatGPT OAuth API: HTTP ${response.statusCode()}${if (detail.isNotEmpty()) `|
|[713](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L713)|send|ServiceUnavailable|`Пустой ответ от ChatGPT OAuth API`|
|[715](../../server/src/main/kotlin/org/example/project/service/LlmProvider.kt#L715)|send|ServiceUnavailable|`Пустое сообщение в ответе ChatGPT OAuth API`|

## MessageRateLimiter

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[27](../../server/src/main/kotlin/org/example/project/service/MessageRateLimiter.kt#L27)|check|TooManyRequests|`Too many messages`|

## NomenclatureCardService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[51](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L51)|getCard|NotFound|`nomenclature`|
|[167](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L167)|updateCard|NotFound|`nomenclature`|
|[171](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L171)|updateCard|Conflict|`Карточку уже изменил другой пользователь. Обновите её и повторите.`|
|[174](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L174)|updateCard|Conflict|`Архивную позицию нельзя изменять`|
|[177](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L177)|updateCard|Validation|`Наименование обязательно`|
|[185](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L185)|updateCard|NotFound|`nomenclature_category`|
|[187](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L187)|updateCard|Validation|`Архивную категорию нельзя назначить`|
|[192](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L192)|updateCard|NotFound|`product_model`|
|[194](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L194)|updateCard|Conflict|`Модель изделия уже связана с позицией $otherCode`|
|[200](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L200)|updateCard|NotFound|`warehouse`|
|[202](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L202)|updateCard|Validation|`Срок поставки не может быть отрицательным`|
|[221](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L221)|updateCard|Validation|`Срок поставки не больше 3650 дней`|
|[236](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L236)|updateCard|Conflict|`Карточку уже изменил другой пользователь. Обновите её и повторите.`|
|[260](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L260)|createCategory|Validation|`Код категории обязателен`|
|[261](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L261)|createCategory|Validation|`Название категории обязательно`|
|[265](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L265)|createCategory|NotFound|`nomenclature_category`|
|[267](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L267)|createCategory|Validation|`Нельзя добавить в архивную категорию`|
|[270](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L270)|createCategory|Conflict|`Категория с кодом $code уже есть`|
|[284](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L284)|updateCategory|NotFound|`nomenclature_category`|
|[286](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L286)|updateCategory|Validation|`Название категории обязательно`|
|[293](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L293)|updateCategory|NotFound|`nomenclature_category`|
|[295](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L295)|updateCategory|Validation|`Нельзя перенести в архивную категорию`|
|[302](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L302)|updateCategory|Validation|`Категория не может быть вложена в саму себя`|
|[308](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L308)|updateCategory|Conflict|`Категорию уже изменил другой пользователь. Обновите список.`|
|[319](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L319)|stockHistory|NotFound|`nomenclature`|
|[349](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L349)|movements|NotFound|`nomenclature`|
|[352](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L352)|movements|Validation|`Неизвестный тип движения: $it`|
|[409](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L409)|reservations|NotFound|`nomenclature`|
|[443](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L443)|usage|NotFound|`nomenclature`|
|[470](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L470)|history|NotFound|`nomenclature`|
|[606](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L606)|normalizeAttributes|Validation|`Укажите название характеристики`|
|[607](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L607)|normalizeAttributes|Validation|`Укажите значение характеристики «$name»`|
|[608](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L608)|normalizeAttributes|Validation|`Слишком длинное название характеристики`|
|[609](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L609)|normalizeAttributes|Validation|`Слишком длинное значение характеристики`|
|[615](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L615)|normalizeAttributes|Validation|`Характеристика указана дважды: ${duplicates.first()}`|
|[694](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L694)|parseDate|Validation|`Неверная дата: $value`|
|[749](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L749)|requireMaxLength|Validation|`$label — не больше $max символов`|
|[755](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L755)|inRange|Validation|`Слишком большое значение`|
|[757](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L757)|inRange|Validation|`Не больше $scale знаков после запятой`|
|[775](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L775)|nonNegative|Validation|`Неверное число: $raw`|
|[776](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L776)|nonNegative|Validation|`Значение не может быть отрицательным`|
|[782](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L782)|positive|Validation|`Неверное число: $raw`|
|[783](../../server/src/main/kotlin/org/example/project/service/NomenclatureCardService.kt#L783)|positive|Validation|`Значение должно быть больше нуля`|

## NotificationService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[70](../../server/src/main/kotlin/org/example/project/service/NotificationService.kt#L70)|markRead|NotFound|`notification`|

## PermissionService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[22](../../server/src/main/kotlin/org/example/project/service/PermissionService.kt#L22)|create|NotFound|`role`|
|[30](../../server/src/main/kotlin/org/example/project/service/PermissionService.kt#L30)|delete|NotFound|`permission`|

## ProductionExtrasService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[83](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L83)|initMaterialsFromBom|NotFound|`production_order`|
|[97](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L97)|initMaterialsFromBom|Validation|`BOM component $nomId is used with different units: ${units.joinToString()}`|
|[107](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L107)|initMaterialsFromBom|Conflict|`BOM explosion has no unit for nomenclature $nomId`|
|[135](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L135)|allocateMaterial|Validation|`Invalid quantity`|
|[136](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L136)|allocateMaterial|Validation|`Quantity must be > 0`|
|[140](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L140)|allocateMaterial|NotFound|`production_order`|
|[142](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L142)|allocateMaterial|Conflict|`Cannot allocate material for order in status ${order.status}`|
|[148](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L148)|allocateMaterial|NotFound|`production_order_material`|
|[149](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L149)|allocateMaterial|Conflict|`Material version conflict`|
|[158](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L158)|allocateMaterial|Conflict|`Material already has an open allocation; consume or release it first`|
|[187](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L187)|allocateMaterial|Validation|`No active storage location found for warehouse ${request.warehouseId}`|
|[209](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L209)|allocateMaterial|Conflict|`Material version conflict`|
|[230](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L230)|consumeMaterial|Validation|`Invalid quantity`|
|[231](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L231)|consumeMaterial|Validation|`Quantity must be > 0`|
|[235](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L235)|consumeMaterial|NotFound|`production_order`|
|[237](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L237)|consumeMaterial|Conflict|`Cannot consume material for order in status ${order.status}`|
|[243](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L243)|consumeMaterial|NotFound|`production_order_material`|
|[244](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L244)|consumeMaterial|Conflict|`Material version conflict`|
|[246](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L246)|consumeMaterial|Conflict|`Consumed quantity cannot exceed allocated quantity`|
|[250](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L250)|consumeMaterial|Conflict|`Material has no active reservation`|
|[254](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L254)|consumeMaterial|Conflict|`Material reservation is missing`|
|[256](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L256)|consumeMaterial|Conflict|`Material reservation is not active`|
|[260](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L260)|consumeMaterial|Conflict|`Consumption exceeds the active reservation`|
|[270](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L270)|consumeMaterial|Conflict|`Material version conflict`|
|[281](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L281)|consumeMaterial|Conflict|`Reserved stock balance not found`|
|[283](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L283)|consumeMaterial|Conflict|`Insufficient reserved stock balance`|
|[370](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L370)|createEngineeringChange|NotFound|`production_order`|
|[371](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L371)|createEngineeringChange|Validation|`impactSummary is required`|
|[373](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L373)|createEngineeringChange|NotFound|`bom_revision`|
|[375](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L375)|createEngineeringChange|Conflict|`New BOM revision must be APPROVED or ACTIVE`|
|[402](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L402)|decideEngineeringChange|NotFound|`engineering_change`|
|[403](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L403)|decideEngineeringChange|Conflict|`Version conflict`|
|[416](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L416)|decideEngineeringChange|Conflict|`Version conflict`|
|[464](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L464)|createNonconformity|Validation|`category and description are required`|
|[506](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L506)|transitionNonconformity|NotFound|`nonconformity`|
|[507](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L507)|transitionNonconformity|Conflict|`Version conflict`|
|[516](../../server/src/main/kotlin/org/example/project/service/ProductionExtrasService.kt#L516)|transitionNonconformity|Conflict|`Version conflict`|

## ProductionService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[59](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L59)|create|Validation|`Planned quantity must be positive`|
|[62](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L62)|create|NotFound|`project`|
|[65](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L65)|create|NotFound|`product_model`|
|[68](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L68)|create|NotFound|`product_revision`|
|[71](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L71)|create|Validation|`BOM revision belongs to another product model`|
|[77](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L77)|create|Conflict|`Production order requires an APPROVED or ACTIVE BOM revision, got $revisionStatus`|
|[82](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L82)|create|NotFound|`user`|
|[86](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L86)|create|NotFound|`department`|
|[90](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L90)|create|Validation|`Stage sequences must be unique`|
|[95](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L95)|create|Validation|`Planned end must not be before start`|
|[135](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L135)|get|NotFound|`production_order`|
|[144](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L144)|start|NotFound|`production_order`|
|[146](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L146)|start|Conflict|`Production order was modified concurrently`|
|[154](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L154)|start|Conflict|`Production order can be started only from PLANNED status`|
|[191](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L191)|complete|NotFound|`production_order`|
|[193](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L193)|complete|Conflict|`Production order was modified concurrently`|
|[196](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L196)|complete|Conflict|`Production order can be completed only from IN_PROGRESS status`|
|[199](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L199)|complete|Validation|`Actual quantity must be between 1 and planned quantity ${order.plannedQuantity}`|
|[205](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L205)|complete|Validation|`Exactly one serial number per manufactured unit is required`|
|[212](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L212)|complete|Validation|`Serial number must not be blank`|
|[215](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L215)|complete|Validation|`Serial numbers must be unique`|
|[219](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L219)|complete|Conflict|`Serial number is already used: ${duplicates.first()}`|
|[222](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L222)|complete|Conflict|`All production stages must be completed or skipped before completion`|
|[243](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L243)|complete|Conflict|`Production order was modified concurrently`|
|[262](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L262)|cancel|Validation|`Cancel reason is required`|
|[270](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L270)|cancel|Conflict|`Production order can be cancelled only from DRAFT, PLANNED or ON_HOLD status`|
|[310](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L310)|skipStage|Validation|`Skip reason is required`|
|[321](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L321)|listInstances|NotFound|`production_order`|
|[328](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L328)|getInstance|NotFound|`product_instance`|
|[339](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L339)|recordInstanceTest|Validation|`Test result must be GOOD or NOT_GOOD`|
|[343](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L343)|recordInstanceTest|Validation|`Technical decision must be PENDING, GOOD, or NOT_GOOD`|
|[347](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L347)|recordInstanceTest|NotFound|`product_instance`|
|[365](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L365)|recordInstanceTest|NotFound|`product_instance`|
|[379](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L379)|recordInstanceRemark|Validation|`Remark description must not be blank`|
|[383](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L383)|recordInstanceRemark|Validation|`Severity must be MINOR or CRITICAL`|
|[387](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L387)|recordInstanceRemark|NotFound|`product_instance`|
|[404](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L404)|recordInstanceRemark|NotFound|`product_instance`|
|[419](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L419)|addInstanceSoftware|Validation|`Software name and version must not be blank`|
|[423](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L423)|addInstanceSoftware|NotFound|`product_instance`|
|[439](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L439)|addInstanceSoftware|NotFound|`product_instance`|
|[451](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L451)|resolveInstanceRemark|NotFound|`product_instance`|
|[454](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L454)|resolveInstanceRemark|Conflict|`Remark is already resolved or does not exist`|
|[464](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L464)|resolveInstanceRemark|NotFound|`product_instance`|
|[472](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L472)|acceptInstance|NotFound|`product_instance`|
|[474](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L474)|acceptInstance|Conflict|`Shipped instance cannot be accepted again`|
|[477](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L477)|acceptInstance|Conflict|`Cannot accept instance with open shipment-blocking remarks`|
|[480](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L480)|acceptInstance|Conflict|`Cannot accept instance with unresolved failed tests`|
|[485](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L485)|acceptInstance|NotFound|`product_instance`|
|[493](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L493)|shipInstance|NotFound|`product_instance`|
|[495](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L495)|shipInstance|Conflict|`Only ACCEPTED instance can be shipped`|
|[498](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L498)|shipInstance|Conflict|`Shipment blocked by open critical/blocking remarks`|
|[503](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L503)|shipInstance|NotFound|`product_instance`|
|[526](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L526)|transition|Conflict|`Production order cannot be moved to $newStatus from its current status`|
|[554](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L554)|stageTransition|NotFound|`production_order`|
|[556](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L556)|stageTransition|Conflict|`Stages can be changed only while the order is in progress`|
|[559](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L559)|stageTransition|NotFound|`production_stage`|
|[561](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L561)|stageTransition|Validation|`Stage belongs to another order`|
|[571](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L571)|stageTransition|Conflict|`Stage cannot be moved to $newStatus from its current status`|
|[587](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L587)|insertStages|Validation|`Stage name is required`|
|[591](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L591)|insertStages|NotFound|`user`|
|[622](../../server/src/main/kotlin/org/example/project/service/ProductionService.kt#L622)|parseDateTime|Validation|`Invalid ISO-8601 date-time: $value`|

## ProjectPlanService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[63](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L63)|getStage|NotFound|`project_stage`|
|[123](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L123)|createStage|Validation|`Stage sequence must be positive`|
|[126](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L126)|createStage|Conflict|`Stage with sequence $sequence already exists in this project`|
|[157](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L157)|updateStage|NotFound|`project_stage`|
|[161](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L161)|updateStage|Conflict|`Completed or cancelled stage cannot be edited`|
|[167](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L167)|updateStage|Validation|`Stage sequence must be positive`|
|[172](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L172)|updateStage|Conflict|`Stage with sequence $sequence already exists in this project`|
|[195](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L195)|updateStage|Conflict|`Stage was modified concurrently`|
|[223](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L223)|commandStage|NotFound|`project_stage`|
|[231](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L231)|commandStage|Conflict|`Only planned stage can be started, current status is ${stage.status}`|
|[237](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L237)|commandStage|Conflict|`Only stage in progress can be completed, current status is ${stage.status}`|
|[243](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L243)|commandStage|Conflict|`Completed or cancelled stage cannot be cancelled`|
|[248](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L248)|commandStage|Validation|`Unknown stage command`|
|[258](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L258)|commandStage|Conflict|`Stage was modified concurrently or the transition is invalid`|
|[283](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L283)|deleteStage|NotFound|`project_stage`|
|[286](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L286)|deleteStage|Conflict|`Only planned stage can be deleted`|
|[289](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L289)|deleteStage|Conflict|`Stage is referenced by project risks; detach them first`|
|[292](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L292)|deleteStage|Conflict|`Stage was modified concurrently`|
|[345](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L345)|updateMilestone|NotFound|`project_milestone`|
|[350](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L350)|updateMilestone|Conflict|`Reached, missed or cancelled milestone cannot be edited`|
|[367](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L367)|updateMilestone|Conflict|`Milestone was modified concurrently`|
|[392](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L392)|commandMilestone|NotFound|`project_milestone`|
|[396](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L396)|commandMilestone|Conflict|`Milestone is already ${milestone.status}`|
|[401](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L401)|commandMilestone|Validation|`Unknown milestone command`|
|[409](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L409)|commandMilestone|Conflict|`Milestone was modified concurrently`|
|[426](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L426)|deleteMilestone|NotFound|`project_milestone`|
|[430](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L430)|deleteMilestone|Conflict|`Reached, missed or cancelled milestone cannot be deleted`|
|[433](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L433)|deleteMilestone|Conflict|`Milestone was modified concurrently`|
|[499](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L499)|updateRisk|NotFound|`project_risk`|
|[503](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L503)|updateRisk|Conflict|`Closed risk cannot be edited`|
|[530](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L530)|updateRisk|Conflict|`Risk was modified concurrently`|
|[554](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L554)|commandRisk|NotFound|`project_risk`|
|[559](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L559)|commandRisk|Validation|`Unknown risk command`|
|[560](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L560)|commandRisk|Conflict|`Risk status ${risk.status} does not allow this command`|
|[569](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L569)|commandRisk|Conflict|`Risk was modified concurrently`|
|[593](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L593)|closeRisk|Validation|`Risk can only be closed or accepted`|
|[600](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L600)|closeRisk|NotFound|`project_risk`|
|[603](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L603)|closeRisk|Conflict|`Risk is already ${risk.status}`|
|[612](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L612)|closeRisk|Conflict|`Risk was modified concurrently`|
|[631](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L631)|deleteRisk|NotFound|`project_risk`|
|[634](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L634)|deleteRisk|Conflict|`Closed risk cannot be deleted`|
|[637](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L637)|deleteRisk|Conflict|`Risk was modified concurrently`|
|[661](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L661)|validateRisk|Validation|`Task does not belong to this project`|
|[669](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L669)|validateRisk|Validation|`Response plan must not be blank`|
|[675](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L675)|requireStandaloneMilestone|Conflict|`Эта контрольная точка управляется в графике договоров`|
|[679](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L679)|requireReadableProject|NotFound|`project`|
|[683](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L683)|requireReadableProject|Forbidden|`Access to project plan denied`|
|[691](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L691)|requireManageableProject|Forbidden|`Only project owner or authorized user can manage the plan`|
|[702](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L702)|requireNotClosed|Conflict|`Cannot change project $entity of a closed project`|
|[708](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L708)|requireStageOfProject|NotFound|`project_stage`|
|[710](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L710)|requireStageOfProject|Validation|`Stage belongs to another project`|
|[718](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L718)|requireUser|NotFound|`user`|
|[724](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L724)|requireName|Validation|`Field must not be blank`|
|[727](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L727)|requireName|Validation|`Field is too long`|
|[737](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L737)|parseDateTime|Validation|`Invalid date-time`|
|[750](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L750)|requirePeriod|Validation|`Planned start must not be after planned end`|
|[762](../../server/src/main/kotlin/org/example/project/service/ProjectPlanService.kt#L762)|parseDate|Validation|`Invalid date`|

## ProjectService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[65](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L65)|open|NotFound|`project`|
|[67](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L67)|open|Forbidden|`Only project owner or authorized user can open this project`|
|[95](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L95)|close|NotFound|`project`|
|[97](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L97)|close|Forbidden|`Only project owner or authorized user can close this project`|
|[101](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L101)|close|NotFound|`project`|
|[126](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L126)|get|NotFound|`project`|
|[128](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L128)|get|Forbidden|`Access to project denied`|
|[148](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L148)|summary|NotFound|`project`|
|[150](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L150)|summary|Forbidden|`Access to project denied`|
|[178](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L178)|history|NotFound|`project`|
|[180](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L180)|history|Forbidden|`Access to project denied`|
|[206](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L206)|addMember|NotFound|`project`|
|[208](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L208)|addMember|Forbidden|`Only project owner or authorized user can manage members`|
|[211](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L211)|addMember|NotFound|`user`|
|[228](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L228)|removeMember|NotFound|`project`|
|[230](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L230)|removeMember|Forbidden|`Only project owner or authorized user can manage members`|
|[233](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L233)|removeMember|Forbidden|`Project owner and creator cannot be removed`|
|[236](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L236)|removeMember|NotFound|`project_member`|
|[239](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L239)|removeMember|NotFound|`project`|
|[257](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L257)|validateCreate|Validation|`Project name is required`|
|[260](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L260)|validateCreate|Validation|`Project type is required`|
|[263](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L263)|validateCreate|NotFound|`user`|
|[265](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L265)|validateCreate|Validation|`Project owner must be active`|
|[268](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L268)|validateCreate|Validation|`Invalid planned start date`|
|[271](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L271)|validateCreate|Validation|`Invalid planned end date`|
|[276](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L276)|validateCreate|Validation|`Planned end date must be after or equal to planned start date`|
|[282](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L282)|openingDate|Validation|`Planned date is required for opening`|
|[284](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L284)|openingDate|Validation|`Invalid planned date`|
|[289](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L289)|validateOpen|Validation|`Opening reason is required`|
|[292](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L292)|validateOpen|Validation|`Project type is required for opening`|
|[295](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L295)|validateOpen|Validation|`Project owner not found`|
|[297](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L297)|validateOpen|Validation|`Project owner must be active`|
|[300](../../server/src/main/kotlin/org/example/project/service/ProjectService.kt#L300)|validateOpen|Validation|`Planned end date must be after or equal to planned start date`|

## PurchaseOrderService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[327](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L327)|getOrder|NotFound|`purchase_order`|
|[339](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L339)|listOrderHistory|NotFound|`purchase_order`|
|[364](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L364)|createOrder|NotFound|`supplier_offer`|
|[367](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L367)|createOrder|Conflict|`Purchase order requires a SELECTED offer; offer ${offer.number} is ${offer.status}`|
|[372](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L372)|createOrder|Conflict|`Offer ${offer.number} already produced purchase order ${existing.number}`|
|[377](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L377)|createOrder|NotFound|`supplier`|
|[379](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L379)|createOrder|Conflict|`Supplier ${supplier.number} is rejected`|
|[382](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L382)|createOrder|Conflict|`Supplier ${supplier.number} is archived`|
|[386](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L386)|createOrder|Validation|`Expected delivery date is in the past`|
|[394](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L394)|createOrder|Conflict|`Offer ${offer.number} has no lines`|
|[453](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L453)|updateOrder|NotFound|`purchase_order`|
|[455](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L455)|updateOrder|Conflict|`Purchase order was modified concurrently, reload it`|
|[458](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L458)|updateOrder|Conflict|`Purchase order cannot be changed in status ${order.status}`|
|[481](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L481)|updateOrder|Validation|`Significant change requires a reason: ${reasons.joinToString(`|
|[506](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L506)|updateOrder|Conflict|`Purchase order was modified concurrently, reload it`|
|[562](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L562)|approve|Forbidden|`Purchase order approval requires suppliers:approve_order_any when approving own order`|
|[577](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L577)|send|Conflict|`Purchase order must be approved before sending`|
|[580](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L580)|send|Conflict|`Purchase order requires re-approval: ${order.reapprovalReason}`|
|[597](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L597)|cancel|Validation|`Cancel reason is required`|
|[604](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L604)|cancel|NotFound|`purchase_order`|
|[611](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L611)|cancel|Conflict|`Purchase order can be cancelled only before delivery starts`|
|[630](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L630)|markOrderPaid|NotFound|`purchase_order`|
|[632](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L632)|markOrderPaid|Conflict|`Заказ ${order.number} отменён`|
|[693](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L693)|markOfferPaidAndEnsureSentOrder|NotFound|`supplier_offer`|
|[701](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L701)|markOfferPaidAndEnsureSentOrder|Conflict|`Offer ${lockedOffer.number} has no lines`|
|[761](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L761)|markOfferPaidAndEnsureSentOrder|Conflict|`Заказ ${locked.number} отменён`|
|[825](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L825)|placeOrderForDemandOffer|NotFound|`supplier_offer`|
|[833](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L833)|placeOrderForDemandOffer|Conflict|`Offer ${lockedOffer.number} has no lines`|
|[896](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L896)|placeOrderForDemandOffer|Conflict|`Заказ ${locked.number} отменён`|
|[995](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L995)|registerDelivery|Validation|`Delivery must contain at least one line`|
|[1001](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1001)|registerDelivery|Validation|`Delivery date is required`|
|[1007](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1007)|registerDelivery|NotFound|`purchase_order`|
|[1009](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1009)|registerDelivery|Conflict|`Delivery can be registered only for a SENT or PARTIALLY_DELIVERED order; `|
|[1017](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1017)|registerDelivery|Validation|`Order line does not belong to this order`|
|[1023](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1023)|registerDelivery|Validation|`Delivered quantity must be positive`|
|[1031](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1031)|registerDelivery|Conflict|`Delivered quantity ${quantity.toPlainString()} exceeds remaining `|
|[1043](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1043)|registerDelivery|Validation|`Each order line may appear only once per delivery`|
|[1073](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1073)|registerDelivery|Conflict|`Purchase order was modified concurrently`|
|[1110](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1110)|cancelDelivery|Validation|`Cancel reason is required`|
|[1117](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1117)|cancelDelivery|NotFound|`purchase_delivery`|
|[1119](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1119)|cancelDelivery|Conflict|`Delivery is already cancelled`|
|[1122](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1122)|cancelDelivery|NotFound|`purchase_order`|
|[1124](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1124)|cancelDelivery|Conflict|`Delivery was modified concurrently`|
|[1145](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1145)|cancelDelivery|Conflict|`Purchase order was modified concurrently`|
|[1191](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1191)|normalizeLines|Validation|`Order must contain at least one line`|
|[1194](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1194)|normalizeLines|Validation|`Each offer line may appear only once per order`|
|[1201](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1201)|normalizeLines|Validation|`Offer line does not belong to the selected offer`|
|[1207](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1207)|normalizeLines|Validation|`Ordered quantity must be positive`|
|[1213](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1213)|normalizeLines|Validation|`Ordered quantity cannot exceed the offered quantity`|
|[1228](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1228)|resolveDemands|NotFound|`demand`|
|[1233](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1233)|resolveDemands|Validation|`Purchase order must reference the demand of the selected offer`|
|[1247](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1247)|applyLineChanges|Validation|`Order must contain at least one line`|
|[1250](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1250)|applyLineChanges|Validation|`Each order line may be updated only once per request`|
|[1259](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1259)|applyLineChanges|Validation|`Order line does not belong to this order`|
|[1265](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1265)|applyLineChanges|Validation|`Ordered quantity must be positive`|
|[1271](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1271)|applyLineChanges|Conflict|`Ordered quantity cannot be less than already delivered `|
|[1277](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1277)|applyLineChanges|Conflict|`Order line has no source offer line`|
|[1279](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1279)|applyLineChanges|NotFound|`supplier_offer_line`|
|[1281](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1281)|applyLineChanges|Validation|`Ordered quantity exceeds the selected offer`|
|[1310](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1310)|transition|NotFound|`purchase_order`|
|[1327](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1327)|transition|Conflict|`Purchase order cannot move to $newStatus from ${order.status}`|
|[1376](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1376)|parseQuantity|Validation|`Invalid decimal value`|
|[1384](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1384)|parseDate|Validation|`Invalid ISO date`|
|[1397](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1397)|executeIdempotent|Validation|`Idempotency key is required`|
|[1407](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1407)|executeIdempotent|Conflict|`Idempotency key was already used with a different request`|
|[1429](../../server/src/main/kotlin/org/example/project/service/PurchaseOrderService.kt#L1429)|executeIdempotent|Conflict|`Idempotency key was already used with a different request`|

## PushService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[64](../../server/src/main/kotlin/org/example/project/service/PushService.kt#L64)|subscribe|Validation|`Invalid push subscription key`|
|[67](../../server/src/main/kotlin/org/example/project/service/PushService.kt#L67)|subscribe|Validation|`Invalid push subscription auth`|
|[70](../../server/src/main/kotlin/org/example/project/service/PushService.kt#L70)|subscribe|NotFound|`push subscription`|
|[82](../../server/src/main/kotlin/org/example/project/service/PushService.kt#L82)|unsubscribe|Validation|`Subscription id or endpoint is required`|
|[83](../../server/src/main/kotlin/org/example/project/service/PushService.kt#L83)|unsubscribe|NotFound|`push subscription`|
|[85](../../server/src/main/kotlin/org/example/project/service/PushService.kt#L85)|unsubscribe|NotFound|`push subscription`|
|[108](../../server/src/main/kotlin/org/example/project/service/PushService.kt#L108)|validateEndpoint|Validation|`Invalid push subscription endpoint`|
|[112](../../server/src/main/kotlin/org/example/project/service/PushService.kt#L112)|validateEndpoint|Validation|`Invalid push subscription endpoint`|
|[124](../../server/src/main/kotlin/org/example/project/service/PushService.kt#L124)|validateEndpoint|Validation|`Push endpoint is not an allowed browser push host`|

## ReceiptQcService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[29](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L29)|getOrInit|NotFound|`receipt`|
|[63](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L63)|inspect|NotFound|`receipt`|
|[65](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L65)|inspect|Conflict|`Quality control is allowed only for POSTED receipts`|
|[68](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L68)|inspect|Validation|`QC lines are required`|
|[71](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L71)|inspect|NotFound|`receipt_qc`|
|[73](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L73)|inspect|Conflict|`Quality control is already completed`|
|[81](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L81)|inspect|Validation|`Duplicate QC lines`|
|[84](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L84)|inspect|Validation|`All receipt lines must be inspected`|
|[91](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L91)|inspect|Validation|`Unknown receiptLineId: ${input.receiptLineId}`|
|[97](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L97)|inspect|Validation|`Sum of accepted + quarantine + defect must equal received quantity ($received)`|
|[103](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L103)|inspect|Validation|`Defect/quarantine reason is required`|
|[127](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L127)|inspect|Conflict|`Quality control is already completed`|
|[199](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L199)|parseNonNegative|Validation|`Invalid number for $field`|
|[200](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L200)|parseNonNegative|Validation|`$field must be >= 0`|
|[202](../../server/src/main/kotlin/org/example/project/service/ReceiptQcService.kt#L202)|parseNonNegative|Validation|`$field must have at most 4 decimal places`|

## ReceiptService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[61](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L61)|getReceipt|NotFound|`receipt`|
|[84](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L84)|listExpectedReceipts|NotFound|`purchase_order`|
|[123](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L123)|createReceipt|Validation|`Receipt must have at least one line`|
|[127](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L127)|createReceipt|Validation|`Duplicate line numbers`|
|[140](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L140)|createReceipt|Validation|`Source document number is required for ${request.sourceType.name}`|
|[148](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L148)|createReceipt|Validation|`Receipt by invoice is created by procurement from the supplier invoice`|
|[156](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L156)|createReceipt|Validation|`Purchase order can be referenced only by order, delivery note or invoice receipt`|
|[162](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L162)|createReceipt|NotFound|`warehouse`|
|[164](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L164)|createReceipt|Validation|`Warehouse is inactive`|
|[168](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L168)|createReceipt|Validation|`Invalid expected date`|
|[175](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L175)|createReceipt|NotFound|`purchase_delivery`|
|[177](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L177)|createReceipt|Conflict|`Delivery ${found.number} is cancelled`|
|[183](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L183)|createReceipt|NotFound|`purchase_order`|
|[188](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L188)|createReceipt|Validation|`Delivery belongs to another purchase order`|
|[196](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L196)|createReceipt|Conflict|`Receipt ${existing.number} is already registered for document $sourceDocumentNo`|
|[214](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L214)|createReceipt|Validation|`Each purchase order line may appear only once per receipt`|
|[237](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L237)|createReceipt|Conflict|`Receipt is already registered for document $sourceDocumentNo`|
|[295](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L295)|prepareLine|NotFound|`nomenclature`|
|[297](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L297)|prepareLine|Conflict|`Nomenclature is archived: ${nomenclature.code}`|
|[300](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L300)|prepareLine|NotFound|`storage_location`|
|[302](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L302)|prepareLine|Validation|`Location does not belong to the receipt warehouse`|
|[308](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L308)|prepareLine|Validation|`Location is inactive`|
|[324](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L324)|prepareLine|Validation|`Purchase order line is required for an order receipt`|
|[330](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L330)|prepareLine|Validation|`Order line does not belong to the receipt order`|
|[335](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L335)|prepareLine|Validation|`Order line contains another nomenclature`|
|[347](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L347)|prepareLine|Conflict|`Received quantity ${received.toPlainString()} exceeds the order line remainder `|
|[374](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L374)|prepareLine|Validation|`Discrepancy requires a reason`|
|[384](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L384)|prepareLine|Validation|`Lot number is required for lot-tracked nomenclature`|
|[411](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L411)|validateOrderAcceptsReceipt|Conflict|`Receipt can be registered only for a SENT, PARTIALLY_DELIVERED or DELIVERED order; `|
|[448](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L448)|createDraftForSupplierInvoice|NotFound|`warehouse`|
|[450](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L450)|createDraftForSupplierInvoice|Validation|`Warehouse is inactive`|
|[454](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L454)|createDraftForSupplierInvoice|Validation|`Invalid expected date`|
|[461](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L461)|createDraftForSupplierInvoice|NotFound|`purchase_order`|
|[468](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L468)|createDraftForSupplierInvoice|NotFound|`nomenclature`|
|[470](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L470)|createDraftForSupplierInvoice|Conflict|`Nomenclature is archived: ${nomenclature.code}`|
|[474](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L474)|createDraftForSupplierInvoice|Conflict|`Invoice line ${line.lineNo} refers to a line of another order`|
|[478](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L478)|createDraftForSupplierInvoice|Conflict|`Invoice line ${line.lineNo}: quantity ${line.quantity.toPlainString()} exceeds `|
|[504](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L504)|createDraftForSupplierInvoice|Conflict|`Receipt for this invoice already exists`|
|[542](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L542)|acceptLines|Validation|`No lines to accept`|
|[545](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L545)|acceptLines|NotFound|`receipt`|
|[547](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L547)|acceptLines|Conflict|`Receipt was modified concurrently`|
|[550](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L550)|acceptLines|Conflict|`Receipt cannot be changed in status ${receipt.status}`|
|[556](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L556)|acceptLines|Validation|`Line does not belong to the receipt`|
|[559](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L559)|acceptLines|NotFound|`storage_location`|
|[561](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L561)|acceptLines|Validation|`Location does not belong to the receipt warehouse`|
|[564](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L564)|acceptLines|Validation|`Location is inactive`|
|[572](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L572)|acceptLines|Conflict|`Received quantity ${received.toPlainString()} exceeds the order line remainder ${remaining.toPlainString()}`|
|[588](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L588)|acceptLines|Validation|`Discrepancy requires a reason`|
|[591](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L591)|acceptLines|NotFound|`nomenclature`|
|[594](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L594)|acceptLines|Validation|`Lot number is required for lot-tracked nomenclature`|
|[615](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L615)|acceptLines|Conflict|`Receipt was modified concurrently`|
|[627](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L627)|quickReceiveOrder|NotFound|`warehouse`|
|[629](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L629)|quickReceiveOrder|Validation|`Warehouse is inactive`|
|[632](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L632)|quickReceiveOrder|NotFound|`storage_location`|
|[634](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L634)|quickReceiveOrder|Validation|`Location does not belong to the receipt warehouse`|
|[640](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L640)|quickReceiveOrder|Validation|`Location is inactive`|
|[645](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L645)|quickReceiveOrder|NotFound|`purchase_order`|
|[647](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L647)|quickReceiveOrder|Conflict|`Quick receive is only allowed for SENT, PARTIALLY_DELIVERED or DELIVERED order; `|
|[670](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L670)|quickReceiveOrder|Conflict|`Order ${order.number} has no remaining quantity to receive`|
|[721](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L721)|receiveOrderItems|Validation|`Укажите хотя бы одну позицию к приёмке`|
|[725](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L725)|receiveOrderItems|Validation|`Дублирующиеся строки заказа в приёмке`|
|[728](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L728)|receiveOrderItems|NotFound|`warehouse`|
|[730](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L730)|receiveOrderItems|Validation|`Warehouse is inactive`|
|[733](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L733)|receiveOrderItems|NotFound|`storage_location`|
|[735](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L735)|receiveOrderItems|Validation|`Location does not belong to the receipt warehouse`|
|[741](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L741)|receiveOrderItems|Validation|`Location is inactive`|
|[748](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L748)|receiveOrderItems|Validation|`Укажите принятое количество больше нуля хотя бы по одной позиции`|
|[756](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L756)|receiveOrderItems|NotFound|`purchase_order`|
|[758](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L758)|receiveOrderItems|Conflict|`Приёмка разрешена только для заказов в статусе SENT, PARTIALLY_DELIVERED или DELIVERED; `|
|[766](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L766)|receiveOrderItems|Validation|`Строка заказа $orderLineId не принадлежит заказу ${order.number}`|
|[773](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L773)|receiveOrderItems|Conflict|`Принимаемое количество (${qty.stripTrailingZeros().toPlainString()}) превышает непринятый остаток `|
|[828](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L828)|requireQuickReceivableNomenclature|NotFound|`nomenclature`|
|[830](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L830)|requireQuickReceivableNomenclature|Conflict|`Позиция ${nom.code} требует ввода номера партии или серийного номера — `|
|[871](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L871)|postReceiptInTx|NotFound|`receipt`|
|[873](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L873)|postReceiptInTx|Conflict|`Receipt was modified concurrently`|
|[876](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L876)|postReceiptInTx|Conflict|`Receipt is already posted`|
|[879](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L879)|postReceiptInTx|Conflict|`Receipt cannot be posted from status ${receipt.status}`|
|[883](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L883)|postReceiptInTx|Validation|`Receipt has no lines`|
|[886](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L886)|postReceiptInTx|Validation|`Receipt has nothing received; zero posting would create a false document`|
|[894](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L894)|postReceiptInTx|Validation|`Storage location is required for line ${line.lineNo} before posting`|
|[909](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L909)|postReceiptInTx|NotFound|`nomenclature`|
|[911](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L911)|postReceiptInTx|Conflict|`Nomenclature is archived: ${nomenclature.code}`|
|[943](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L943)|postReceiptInTx|Conflict|`Receipt was modified concurrently`|
|[1100](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1100)|verifyOrderRemainders|NotFound|`purchase_order_line`|
|[1108](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1108)|verifyOrderRemainders|Conflict|`Acceptance would exceed the ordered quantity for line ${orderLine.lineNo}: `|
|[1125](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1125)|recalculateDeliveryAcceptance|NotFound|`purchase_delivery`|
|[1127](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1127)|recalculateDeliveryAcceptance|Conflict|`Accepted quantity exceeds the delivered quantity of delivery ${delivery.number}`|
|[1159](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1159)|linkReceipt|Validation|`Link reason is required`|
|[1165](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1165)|linkReceipt|Validation|`Link must reference a purchase order, a delivery or a document number`|
|[1171](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1171)|linkReceipt|NotFound|`receipt`|
|[1173](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1173)|linkReceipt|Conflict|`Receipt was modified concurrently`|
|[1176](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1176)|linkReceipt|Conflict|`Only a posted receipt can be linked later`|
|[1183](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1183)|linkReceipt|Validation|`Only a receipt based on a purchase order, invoice or delivery note can be linked to an order`|
|[1195](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1195)|linkReceipt|Conflict|`Receipt is already linked to these documents`|
|[1198](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1198)|linkReceipt|Conflict|`Receipt already has a purchase order link`|
|[1201](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1201)|linkReceipt|Conflict|`Receipt already has a delivery link`|
|[1204](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1204)|linkReceipt|Conflict|`Receipt already has a source document number`|
|[1208](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1208)|linkReceipt|NotFound|`purchase_order`|
|[1212](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1212)|linkReceipt|NotFound|`purchase_delivery`|
|[1215](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1215)|linkReceipt|Validation|`Delivery belongs to another purchase order`|
|[1223](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1223)|linkReceipt|Conflict|`Receipt is already linked to document $documentNo`|
|[1228](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1228)|linkReceipt|Conflict|`Document $documentNo is already used by receipt ${other.number}`|
|[1240](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1240)|linkReceipt|Conflict|`Receipt was modified concurrently`|
|[1300](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1300)|autoReserveForProjectReceiptInTx|Conflict|`Stock balance was modified concurrently`|
|[1445](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1445)|parseQuantity|Validation|`Quantity is invalid`|
|[1449](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1449)|parseQuantity|Validation|`Invalid decimal value`|
|[1456](../../server/src/main/kotlin/org/example/project/service/ReceiptService.kt#L1456)|parseDate|Validation|`Invalid ISO date`|

## RoleService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[31](../../server/src/main/kotlin/org/example/project/service/RoleService.kt#L31)|create|Validation|`Role code already exists`|
|[45](../../server/src/main/kotlin/org/example/project/service/RoleService.kt#L45)|get|NotFound|`role`|
|[51](../../server/src/main/kotlin/org/example/project/service/RoleService.kt#L51)|update|NotFound|`role`|
|[53](../../server/src/main/kotlin/org/example/project/service/RoleService.kt#L53)|update|Validation|`Role code already exists`|
|[72](../../server/src/main/kotlin/org/example/project/service/RoleService.kt#L72)|delete|NotFound|`role`|
|[75](../../server/src/main/kotlin/org/example/project/service/RoleService.kt#L75)|delete|Conflict|`Role ${role.code} is assigned to $assignedUsers user(s) and cannot be deleted`|
|[85](../../server/src/main/kotlin/org/example/project/service/RoleService.kt#L85)|validate|Validation|`Code is required`|
|[86](../../server/src/main/kotlin/org/example/project/service/RoleService.kt#L86)|validate|Validation|`Name is required`|
|[89](../../server/src/main/kotlin/org/example/project/service/RoleService.kt#L89)|validate|Validation|`Permission resource and action are required`|

## SearchService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[20](../../server/src/main/kotlin/org/example/project/service/SearchService.kt#L20)|search|Validation|`Search query is required`|
|[23](../../server/src/main/kotlin/org/example/project/service/SearchService.kt#L23)|search|Validation|`Search query is too long`|

## SupplierClaimService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[77](../../server/src/main/kotlin/org/example/project/service/SupplierClaimService.kt#L77)|get|NotFound|`supplier_claim`|
|[85](../../server/src/main/kotlin/org/example/project/service/SupplierClaimService.kt#L85)|create|Validation|`Claim description is required`|
|[88](../../server/src/main/kotlin/org/example/project/service/SupplierClaimService.kt#L88)|create|Validation|`Invalid claimAmount`|
|[90](../../server/src/main/kotlin/org/example/project/service/SupplierClaimService.kt#L90)|create|Validation|`claimAmount must be >= 0`|
|[93](../../server/src/main/kotlin/org/example/project/service/SupplierClaimService.kt#L93)|create|NotFound|`supplier`|
|[135](../../server/src/main/kotlin/org/example/project/service/SupplierClaimService.kt#L135)|transition|NotFound|`supplier_claim`|
|[137](../../server/src/main/kotlin/org/example/project/service/SupplierClaimService.kt#L137)|transition|Conflict|`Supplier claim version conflict`|
|[141](../../server/src/main/kotlin/org/example/project/service/SupplierClaimService.kt#L141)|transition|Conflict|`Closed or cancelled claim cannot be transitioned`|
|[146](../../server/src/main/kotlin/org/example/project/service/SupplierClaimService.kt#L146)|transition|Validation|`Resolution is required`|
|[159](../../server/src/main/kotlin/org/example/project/service/SupplierClaimService.kt#L159)|transition|Conflict|`Supplier claim version conflict`|

## SupplierInvoiceService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[130](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L130)|update|Conflict|`Изменять можно только счёт в статусе «Черновик»; верните счёт на доработку`|
|[133](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L133)|update|Validation|`Поставщика счёта изменить нельзя`|
|[189](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L189)|confirmCheck|Conflict|`Сверку можно подтвердить только для счёта в статусе «Черновик»`|
|[194](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L194)|confirmCheck|Conflict|`Сверка не пройдена: `|
|[198](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L198)|confirmCheck|Validation|`Есть расхождения, которые принимаются только с обоснованием`|
|[229](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L229)|reopen|Conflict|`Вернуть в черновик можно только сверенный счёт`|
|[232](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L232)|reopen|Conflict|`По счёту уже оформлено поступление на склад; сначала его нужно отменить`|
|[253](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L253)|cancel|Validation|`Укажите причину отмены счёта`|
|[258](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L258)|cancel|Conflict|`Счёт уже отменён`|
|[261](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L261)|cancel|Conflict|`По счёту оформлено поступление на склад; отменить счёт нельзя`|
|[287](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L287)|createReceipt|Conflict|`Поступление оформляется только по сверенному счёту`|
|[290](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L290)|createReceipt|Conflict|`По счёту уже оформлено поступление ${it.number}`|
|[295](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L295)|createReceipt|Conflict|`Не сопоставлена номенклатура в строках: ${unmapped.joinToString { it.lineNo.toString() }}`|
|[346](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L346)|downloadFile|Forbidden|`Missing permission invoices:read`|
|[348](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L348)|downloadFile|NotFound|`supplier_invoice_file`|
|[350](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L350)|downloadFile|NotFound|`supplier_invoice_file`|
|[354](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L354)|downloadFile|NotFound|`supplier_invoice_file`|
|[411](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L411)|prepare|Validation|`Укажите номер счёта`|
|[415](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L415)|prepare|Validation|`Срок действия счёта раньше даты счёта`|
|[418](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L418)|prepare|NotFound|`supplier`|
|[420](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L420)|prepare|Conflict|`Поставщик ${supplier.name} в архиве`|
|[426](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L426)|prepare|NotFound|`purchase_order`|
|[428](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L428)|prepare|Validation|`Заказ ${found.number} оформлен у другого поставщика`|
|[436](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L436)|prepare|Validation|`В счёте должна быть хотя бы одна строка`|
|[439](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L439)|prepare|Validation|`Номера строк счёта повторяются`|
|[443](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L443)|prepare|Validation|`Укажите наименование в строке ${line.lineNo}`|
|[445](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L445)|prepare|Validation|`Укажите единицу измерения в строке ${line.lineNo}`|
|[447](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L447)|prepare|Validation|`Количество в строке ${line.lineNo} должно быть больше нуля`|
|[459](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L459)|prepare|Validation|`Строка заказа не относится к заказу ${order.number}`|
|[463](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L463)|prepare|Validation|`Строка заказа указана без заказа`|
|[467](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L467)|prepare|NotFound|`nomenclature`|
|[484](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L484)|prepare|Validation|`Код валюты — три латинские буквы`|
|[487](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L487)|prepare|Validation|`Предоплата не может превышать 100 %`|
|[490](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L490)|prepare|Validation|`Срок изготовления не может быть отрицательным`|
|[521](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L521)|requireInvoiceDocument|Validation|`Загрузите файл счёта`|
|[524](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L524)|requireInvoiceDocument|Validation|`Загрузите файл счёта`|
|[526](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L526)|requireInvoiceDocument|Validation|`Документ должен иметь тип «Счёт»`|
|[529](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L529)|requireInvoiceDocument|Validation|`К документу не загружен файл счёта`|
|[763](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L763)|find|NotFound|`supplier_invoice`|
|[767](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L767)|lock|NotFound|`supplier_invoice`|
|[786](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L786)|requireVersion|Conflict|`Счёт изменён другим пользователем; обновите карточку`|
|[877](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L877)|parsePdf|Validation|`PDF-файл пуст`|
|[887](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L887)|parsePdf|Validation|`Не удалось прочитать PDF-файл: ${e.message ?: `|
|[937](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L937)|parseDocumentPdf|NotFound|`document_version`|
|[939](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L939)|parseDocumentPdf|NotFound|`document_file`|
|[944](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L944)|parseDocumentPdf|NotFound|`document_file`|
|[1035](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L1035)|requireRead|Forbidden|`Missing permission invoices:read`|
|[1043](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L1043)|date|Validation|`Неверная дата, ожидается ГГГГ-ММ-ДД`|
|[1048](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L1048)|amount|Validation|`Неверное число`|
|[1049](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L1049)|amount|Validation|`Значение не может быть отрицательным`|
|[1051](../../server/src/main/kotlin/org/example/project/service/SupplierInvoiceService.kt#L1051)|amount|Validation|`Слишком много знаков после запятой (не более $scale)`|

## SupplierService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[75](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L75)|getSupplier|NotFound|`supplier`|
|[93](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L93)|createSupplier|Conflict|`Supplier already exists: ${duplicate.number} ${duplicate.name}`|
|[152](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L152)|createSupplier|NotFound|`supplier_category`|
|[176](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L176)|updateSupplier|NotFound|`supplier`|
|[178](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L178)|updateSupplier|Conflict|`Archived supplier cannot be changed`|
|[183](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L183)|updateSupplier|Conflict|`Another supplier already uses INN $inn`|
|[204](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L204)|updateSupplier|Conflict|`Supplier was modified concurrently, reload the card`|
|[221](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L221)|verifySupplier|Validation|`Rejection reason is required`|
|[225](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L225)|verifySupplier|NotFound|`supplier`|
|[250](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L250)|verifySupplier|Conflict|`Supplier was modified concurrently, reload the card`|
|[267](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L267)|archiveSupplier|Conflict|`Supplier was modified concurrently, reload the card`|
|[279](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L279)|addContact|Validation|`Contact name is required`|
|[304](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L304)|addAddress|Validation|`Address is required`|
|[325](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L325)|addDocument|Validation|`Document title is required`|
|[347](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L347)|setCategories|NotFound|`supplier_category`|
|[369](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L369)|createCategory|Validation|`Category code and name are required`|
|[376](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L376)|createCategory|Conflict|`Category ${request.code} already exists`|
|[445](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L445)|getOffer|NotFound|`supplier_offer`|
|[455](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L455)|downloadOfferInvoiceFile|NotFound|`supplier_offer`|
|[457](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L457)|downloadOfferInvoiceFile|NotFound|`demand`|
|[465](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L465)|downloadOfferInvoiceFile|Forbidden|`Access to offer invoice file denied`|
|[467](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L467)|downloadOfferInvoiceFile|NotFound|`offer_invoice_document`|
|[469](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L469)|downloadOfferInvoiceFile|NotFound|`offer_invoice_file`|
|[471](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L471)|downloadOfferInvoiceFile|NotFound|`offer_invoice_file`|
|[475](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L475)|downloadOfferInvoiceFile|NotFound|`offer_invoice_file`|
|[489](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L489)|listOfferHistory|NotFound|`supplier_offer`|
|[506](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L506)|createOffer|Validation|`Offer must contain at least one line`|
|[509](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L509)|createOffer|Validation|`Необходимо приложить счёт поставщика`|
|[521](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L521)|createOffer|Validation|`Offer validity date is required`|
|[524](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L524)|createOffer|Validation|`Offer validity date is already in the past`|
|[535](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L535)|createOffer|NotFound|`demand`|
|[537](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L537)|createOffer|Conflict|`Demand ${demand.number} is closed for offers (${demand.status})`|
|[540](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L540)|createOffer|NotFound|`supplier`|
|[542](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L542)|createOffer|Conflict|`Archived supplier cannot receive new offers`|
|[547](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L547)|createOffer|NotFound|`demand_line`|
|[550](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L550)|createOffer|Validation|`Offered quantity must be positive`|
|[557](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L557)|createOffer|Validation|`Offered quantity exceeds the open deficit of the demand line`|
|[564](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L564)|createOffer|Validation|`Unit price must not be negative`|
|[571](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L571)|createOffer|Validation|`VAT rate must be between 0 and 100`|
|[588](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L588)|createOffer|Validation|`Each demand line may appear only once in an offer`|
|[628](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L628)|createOffer|Conflict|`Demand was modified concurrently`|
|[668](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L668)|updateOffer|NotFound|`supplier_offer`|
|[670](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L670)|updateOffer|Conflict|`Selected offer is locked; withdraw the selection first`|
|[673](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L673)|updateOffer|Conflict|`Offer cannot be changed in status ${offer.status}`|
|[682](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L682)|updateOffer|NotFound|`demand`|
|[686](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L686)|updateOffer|Validation|`Offer must contain at least one line`|
|[690](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L690)|updateOffer|NotFound|`demand_line`|
|[693](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L693)|updateOffer|Validation|`Offered quantity must be positive`|
|[700](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L700)|updateOffer|Validation|`Offered quantity exceeds the open deficit of the demand line`|
|[707](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L707)|updateOffer|Validation|`Unit price must not be negative`|
|[714](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L714)|updateOffer|Validation|`VAT rate must be between 0 and 100`|
|[731](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L731)|updateOffer|Validation|`Each demand line may appear only once in an offer`|
|[757](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L757)|updateOffer|Conflict|`Offer was modified concurrently, reload it`|
|[793](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L793)|returnOfferForRevision|Validation|`Укажите причину возврата на доработку`|
|[797](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L797)|returnOfferForRevision|NotFound|`supplier_offer`|
|[799](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L799)|returnOfferForRevision|Conflict|`Offer was modified concurrently, reload it`|
|[802](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L802)|returnOfferForRevision|Conflict|`Offer cannot be returned for revision in status ${offer.status}`|
|[805](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L805)|returnOfferForRevision|NotFound|`demand`|
|[808](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L808)|returnOfferForRevision|Forbidden|`Only the demand initiator can return an offer for revision`|
|[818](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L818)|returnOfferForRevision|Conflict|`Нельзя вернуть предложение на доработку: по нему уже оформлен заказ поставщику`|
|[834](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L834)|returnOfferForRevision|Conflict|`Offer was modified concurrently, reload it`|
|[865](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L865)|changeOfferStatus|Validation|`Use the selection command to make an offer preferred`|
|[874](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L874)|changeOfferStatus|Validation|`Unsupported status transition`|
|[880](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L880)|changeOfferStatus|Validation|`Rejection reason is required`|
|[886](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L886)|changeOfferStatus|NotFound|`supplier_offer`|
|[893](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L893)|changeOfferStatus|Conflict|`Offer was modified concurrently, reload it`|
|[921](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L921)|selectOffer|NotFound|`supplier_offer`|
|[923](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L923)|selectOffer|Conflict|`Offer was modified concurrently, reload it`|
|[926](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L926)|selectOffer|Conflict|`Offer ${offer.number} is already selected`|
|[929](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L929)|selectOffer|Conflict|`Offer cannot be selected in status ${offer.status}`|
|[932](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L932)|selectOffer|NotFound|`demand`|
|[937](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L937)|selectOffer|Forbidden|`Only the demand initiator can select the preferred offer`|
|[942](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L942)|selectOffer|Conflict|`Demand is cancelled, offer selection is not allowed`|
|[945](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L945)|selectOffer|NotFound|`supplier`|
|[951](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L951)|selectOffer|Conflict|`Demand already has a preferred offer ${alreadySelected.number}; `|
|[965](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L965)|selectOffer|Conflict|`Offer was modified concurrently, reload it`|
|[997](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L997)|clearSelection|NotFound|`supplier_offer`|
|[999](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L999)|clearSelection|Conflict|`Offer is not selected`|
|[1002](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1002)|clearSelection|NotFound|`demand`|
|[1042](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1042)|clearSelection|Conflict|`Offer was modified concurrently, reload it`|
|[1065](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1065)|compareOffers|NotFound|`demand`|
|[1238](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1238)|validateOfferEligibility|Conflict|`Offer validity expired on ${offer.validUntil}; request an updated offer`|
|[1244](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1244)|validateOfferEligibility|Conflict|`Offer does not fully comply with technical requirements; `|
|[1248](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1248)|validateOfferEligibility|Conflict|`Technical compliance is not confirmed; mark the offer as compliant explicitly`|
|[1253](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1253)|validateOfferEligibility|Conflict|`Offer documents are not confirmed as complete`|
|[1256](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1256)|validateOfferEligibility|Conflict|`Supplier ${supplier.number} is rejected (${supplier.verificationStatus})`|
|[1261](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1261)|validateOfferEligibility|Conflict|`Supplier is archived`|
|[1284](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1284)|requireInvoiceDocument|Validation|`Загрузите файл счёта поставщика`|
|[1290](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1290)|requireInvoiceDocument|Validation|`Нет доступа к файлу счёта`|
|[1293](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1293)|requireInvoiceDocument|Validation|`Документ счёта должен иметь тип «Счёт»`|
|[1296](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1296)|requireInvoiceDocument|Validation|`К документу не загружен файл счёта`|
|[1321](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1321)|requireSupplier|NotFound|`supplier`|
|[1325](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1325)|requireVersion|Conflict|`Supplier was modified concurrently, reload the card`|
|[1337](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1337)|validateSupplierFields|Validation|`Supplier name is required`|
|[1341](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1341)|validateSupplierFields|Validation|`INN must contain 10 or 12 digits with a valid checksum`|
|[1349](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1349)|validateSupplierFields|Validation|`KPP must contain 9 digits`|
|[1354](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1354)|validateSupplierFields|Validation|`OGRN must contain 13 or 15 digits`|
|[1359](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1359)|validateSupplierFields|Validation|`Email format is invalid`|
|[1366](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1366)|validateCurrency|Validation|`Currency must be a three-letter code`|
|[1375](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1375)|validateDelivery|Validation|`Delivery days must not be negative`|
|[1382](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1382)|validateDelivery|Validation|`Delivery cost must not be negative`|
|[1394](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1394)|parseQuantity|Validation|`Invalid decimal value`|
|[1401](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1401)|parseDate|Validation|`Invalid ISO date`|
|[1417](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1417)|executeIdempotent|Validation|`Idempotency key is required`|
|[1431](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1431)|matches|Conflict|`Idempotency key was already used with a different request`|
|[1454](../../server/src/main/kotlin/org/example/project/service/SupplierService.kt#L1454)|matches|Conflict|`Idempotency key was already used with a different request`|

## TaskService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[101](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L101)|get|NotFound|`task`|
|[103](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L103)|get|Forbidden|`Access to task denied`|
|[114](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L114)|listByProject|NotFound|`project`|
|[118](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L118)|listByProject|Forbidden|`Access to project tasks denied`|
|[135](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L135)|assign|NotFound|`task`|
|[137](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L137)|assign|Forbidden|`Only initiator or authorized user can assign the task`|
|[143](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L143)|assign|Conflict|`Task was modified concurrently or invalid status`|
|[163](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L163)|accept|NotFound|`task`|
|[166](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L166)|accept|Forbidden|`Only assignee can accept the task`|
|[169](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L169)|accept|Conflict|`Task can only be accepted from ASSIGNED status`|
|[174](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L174)|accept|Conflict|`Task was modified concurrently or invalid status`|
|[182](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L182)|start|NotFound|`task`|
|[184](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L184)|start|Forbidden|`Only assignee can start the task`|
|[194](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L194)|start|Conflict|`Task was modified concurrently or invalid status`|
|[202](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L202)|submitResult|NotFound|`task`|
|[204](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L204)|submitResult|Forbidden|`Only assignee can submit result`|
|[207](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L207)|submitResult|Validation|`Result is required`|
|[211](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L211)|submitResult|Conflict|`Task was modified concurrently or invalid status`|
|[219](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L219)|sendToReview|NotFound|`task`|
|[221](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L221)|sendToReview|Forbidden|`Only assignee can send task to review`|
|[224](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L224)|sendToReview|Conflict|`Only reviewed tasks can be sent to review`|
|[227](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L227)|sendToReview|Validation|`Result is required before review`|
|[230](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L230)|sendToReview|Validation|`Reviewer is required for reviewed task`|
|[233](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L233)|sendToReview|Validation|`Acceptance criteria are required`|
|[237](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L237)|sendToReview|Conflict|`Task was modified concurrently or invalid status`|
|[250](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L250)|review|NotFound|`task`|
|[252](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L252)|review|Forbidden|`Only reviewer can make review decision`|
|[255](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L255)|review|Conflict|`Task can only be reviewed from ON_REVIEW status`|
|[258](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L258)|review|Validation|`Return reason is required`|
|[263](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L263)|review|Conflict|`Task was modified concurrently or invalid status`|
|[288](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L288)|closeWithoutReview|NotFound|`task`|
|[290](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L290)|closeWithoutReview|Forbidden|`Only assignee, initiator or authorized user can close the task`|
|[293](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L293)|closeWithoutReview|Conflict|`Reviewed tasks cannot be closed without acceptance`|
|[297](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L297)|closeWithoutReview|Conflict|`Task was modified concurrently or invalid status`|
|[305](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L305)|block|NotFound|`task`|
|[307](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L307)|block|Forbidden|`Only initiator, assignee, reviewer or authorized user can block the task`|
|[310](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L310)|block|Validation|`Block reason is required`|
|[313](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L313)|block|Validation|`Unblock responsible is required`|
|[315](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L315)|block|NotFound|`user`|
|[319](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L319)|block|Conflict|`Task was modified concurrently or invalid status`|
|[333](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L333)|unblock|NotFound|`task`|
|[335](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L335)|unblock|Forbidden|`Only authorized user can unblock the task`|
|[340](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L340)|unblock|Conflict|`Task was modified concurrently or invalid status`|
|[348](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L348)|reopen|NotFound|`task`|
|[350](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L350)|reopen|Forbidden|`Only initiator or authorized user can reopen the task`|
|[353](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L353)|reopen|Validation|`Reopen reason is required`|
|[357](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L357)|reopen|Conflict|`Task was modified concurrently or invalid status`|
|[365](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L365)|cancel|NotFound|`task`|
|[367](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L367)|cancel|Forbidden|`Only initiator or authorized user can cancel the task`|
|[370](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L370)|cancel|Validation|`Cancel reason is required`|
|[374](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L374)|cancel|Conflict|`Task was modified concurrently or invalid status`|
|[383](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L383)|validateCreate|Validation|`Title is required`|
|[388](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L388)|validateCreate|Validation|`Project is required for project task`|
|[390](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L390)|validateCreate|NotFound|`project`|
|[392](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L392)|validateCreate|Forbidden|`Only project member or owner can create project task`|
|[395](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L395)|validateCreate|Validation|`Department must not be set for project task`|
|[400](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L400)|validateCreate|Validation|`Department is required for department task`|
|[402](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L402)|validateCreate|NotFound|`department`|
|[405](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L405)|validateCreate|Forbidden|`Only department employee or head can create department task`|
|[408](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L408)|validateCreate|Validation|`Project must not be set for department task`|
|[413](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L413)|validateCreate|Validation|`Personal task must not have project or department`|
|[421](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L421)|validateCreate|Validation|`Assignee is required`|
|[424](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L424)|validateCreate|Forbidden|`Only authorized user can create personal task for another`|
|[430](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L430)|validateCreate|Validation|`Description is required when assigning to another user`|
|[435](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L435)|validateCreate|Validation|`Reviewer is required for reviewed task`|
|[437](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L437)|validateCreate|Validation|`Acceptance criteria are required for reviewed task`|
|[440](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L440)|validateCreate|Validation|`Reviewer must differ from assignee`|
|[445](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L445)|validateCreate|Validation|`Invalid due date`|
|[446](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L446)|validateCreate|Validation|`Invalid planned start date`|
|[454](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L454)|requireDueDateForWork|Validation|`Due date is required before starting work`|
|[460](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L460)|validateAssign|Conflict|`Task can only be assigned from NEW status`|
|[464](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L464)|validateAssign|Validation|`Reviewer must differ from assignee`|
|[467](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L467)|validateAssign|Validation|`Description is required when assigning to another user`|
|[473](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L473)|validateUserActive|NotFound|`user`|
|[475](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L475)|validateUserActive|Validation|`User must be active`|
|[528](../../server/src/main/kotlin/org/example/project/service/TaskService.kt#L528)|checkVersion|Conflict|`Task was modified concurrently`|

## UnifiedChatListService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[74](../../server/src/main/kotlin/org/example/project/service/UnifiedChatListService.kt#L74)|list|Validation|`Cursor traversal limit reached`|
|[95](../../server/src/main/kotlin/org/example/project/service/UnifiedChatListService.kt#L95)|changeState|Validation|`Task pin must be updated separately`|
|[180](../../server/src/main/kotlin/org/example/project/service/UnifiedChatListService.kt#L180)|item|Forbidden|`Access to conversation denied`|
|[223](../../server/src/main/kotlin/org/example/project/service/UnifiedChatListService.kt#L223)|encodeCursor|Validation|`Cursor is too large`|
|[243](../../server/src/main/kotlin/org/example/project/service/UnifiedChatListService.kt#L243)|decodeCursor|Validation|`Invalid cursor`|

## UserService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[37](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L37)|create|Validation|`Login is required`|
|[38](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L38)|create|Validation|`Full name is required`|
|[39](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L39)|create|Validation|`Password must be at least 6 characters long`|
|[41](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L41)|create|Validation|`Login already exists`|
|[59](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L59)|get|Forbidden|`Cannot access another user's record`|
|[61](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L61)|get|NotFound|`user`|
|[67](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L67)|update|Forbidden|`Cannot update another user's record`|
|[69](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L69)|update|NotFound|`user`|
|[90](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L90)|updateOwnProfile|Validation|`Full name is required`|
|[93](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L93)|updateOwnProfile|NotFound|`user`|
|[113](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L113)|setActive|Forbidden|`Cannot change own active status`|
|[125](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L125)|resetPassword|Validation|`Password must be at least 6 characters long`|
|[127](../../server/src/main/kotlin/org/example/project/service/UserService.kt#L127)|resetPassword|NotFound|`user`|

## WmsInventoryService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[78](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L78)|submitCounts|Validation|`Counts are required`|
|[114](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L114)|pause|NotFound|`inventory`|
|[116](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L116)|pause|Conflict|`Inventory was modified concurrently`|
|[119](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L119)|pause|Conflict|`Only active inventory in BOOKED/COUNTING/DISCREPANCY status can be paused`|
|[122](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L122)|pause|Conflict|`Inventory was modified concurrently`|
|[141](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L141)|resume|NotFound|`inventory`|
|[143](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L143)|resume|Conflict|`Inventory was modified concurrently`|
|[146](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L146)|resume|Conflict|`Only PAUSED inventory can be resumed`|
|[152](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L152)|resume|Conflict|`Inventory was modified concurrently`|
|[168](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L168)|cancel|Validation|`Cancel reason is required`|
|[176](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L176)|cancel|Conflict|`Inventory cannot be cancelled in its current state`|
|[197](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L197)|get|NotFound|`inventory`|
|[209](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L209)|createInventory|NotFound|`warehouse`|
|[211](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L211)|createInventory|Validation|`Warehouse is inactive`|
|[216](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L216)|createInventory|Validation|`Warehouse scope must not have location or nomenclature`|
|[224](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L224)|createInventory|Validation|`Location is required for this scope`|
|[226](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L226)|createInventory|NotFound|`storage_location`|
|[228](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L228)|createInventory|Validation|`Location belongs to another warehouse`|
|[231](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L231)|createInventory|Validation|`Nomenclature is not allowed for this scope`|
|[236](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L236)|createInventory|Validation|`Nomenclature is required`|
|[238](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L238)|createInventory|NotFound|`nomenclature`|
|[240](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L240)|createInventory|Validation|`Location is not allowed for nomenclature scope`|
|[245](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L245)|createInventory|Conflict|`Warehouse already has an active inventory; finish or cancel it first`|
|[269](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L269)|bookInventory|NotFound|`inventory`|
|[271](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L271)|bookInventory|Conflict|`Inventory was modified concurrently`|
|[274](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L274)|bookInventory|Conflict|`Inventory can be booked only from DRAFT status`|
|[283](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L283)|bookInventory|Conflict|`Inventory scope has no stock to count`|
|[296](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L296)|bookInventory|Conflict|`Inventory was modified concurrently`|
|[313](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L313)|submitInventoryCounts|NotFound|`inventory`|
|[315](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L315)|submitInventoryCounts|Conflict|`Inventory was modified concurrently`|
|[318](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L318)|submitInventoryCounts|Conflict|`Counts are accepted only while the inventory is being counted`|
|[323](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L323)|submitInventoryCounts|Validation|`Snapshot line ${count.snapshotId} does not belong to this inventory`|
|[344](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L344)|submitInventoryCounts|Conflict|`Inventory was modified concurrently`|
|[384](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L384)|submitInventoryCounts|Conflict|`Inventory was modified concurrently`|
|[401](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L401)|approveInventory|NotFound|`inventory`|
|[403](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L403)|approveInventory|Conflict|`Inventory was modified concurrently`|
|[407](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L407)|approveInventory|Validation|`Inventory has no discrepancies to approve`|
|[413](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L413)|approveInventory|Conflict|`Inventory can be approved only after counting`|
|[430](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L430)|postInventory|NotFound|`inventory`|
|[432](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L432)|postInventory|Conflict|`Inventory was modified concurrently`|
|[441](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L441)|postInventory|Conflict|`Inventory can be posted only after counting`|
|[445](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L445)|postInventory|Conflict|`Inventory was modified concurrently`|
|[490](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L490)|postInventory|Conflict|`Stock balance for nomenclature ${line.nomenclatureId} at location `|
|[497](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L497)|postInventory|Conflict|`Shortage for nomenclature ${line.nomenclatureId} at location `|
|[504](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L504)|postInventory|Conflict|`Stock balance was modified concurrently`|
|[520](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L520)|postInventory|Conflict|`Inventory was modified concurrently`|
|[538](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L538)|parseQuantity|Validation|`Invalid quantity: $value`|
|[540](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L540)|parseQuantity|Validation|`Quantity must not be negative`|
|[555](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L555)|executeIdempotent|Validation|`Idempotency key is required`|
|[567](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L567)|matches|Conflict|`Idempotency key was already used with a different request`|
|[592](../../server/src/main/kotlin/org/example/project/service/WmsInventoryService.kt#L592)|matches|Conflict|`Idempotency key was already used with a different request`|

## WmsIssueService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[50](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L50)|addPicks|Validation|`Picks are required`|
|[86](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L86)|refuse|Validation|`Refusal reason is required`|
|[122](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L122)|getIssue|NotFound|`issue_order`|
|[131](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L131)|createReturn|Validation|`Return reason is required`|
|[176](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L176)|getReturn|NotFound|`return_order`|
|[184](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L184)|createIssueOrder|Validation|`Issue order must have at least one line`|
|[188](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L188)|createIssueOrder|Validation|`Duplicate line numbers`|
|[192](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L192)|createIssueOrder|NotFound|`warehouse`|
|[194](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L194)|createIssueOrder|Validation|`Warehouse is inactive`|
|[198](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L198)|createIssueOrder|NotFound|`user`|
|[202](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L202)|createIssueOrder|NotFound|`nomenclature`|
|[204](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L204)|createIssueOrder|Conflict|`Nomenclature is archived: ${nomenclature.code}`|
|[210](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L210)|createIssueOrder|NotFound|`reservation`|
|[212](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L212)|createIssueOrder|Conflict|`Reservation is not active`|
|[215](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L215)|createIssueOrder|Validation|`Reservation is for another nomenclature`|
|[218](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L218)|createIssueOrder|Validation|`Reservation belongs to another warehouse`|
|[222](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L222)|createIssueOrder|Conflict|`Requested quantity exceeds the remaining reservation: requested ${requested.toPlainString()}, remaining ${remaining.toPlainString()}`|
|[252](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L252)|addIssuePicks|NotFound|`issue_order`|
|[254](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L254)|addIssuePicks|Conflict|`Issue order was modified concurrently`|
|[257](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L257)|addIssuePicks|Conflict|`Picks can be added only while the issue order is DRAFT`|
|[262](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L262)|addIssuePicks|Validation|`Pick line does not belong to the issue order`|
|[272](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L272)|addIssuePicks|Validation|`Pick for a reserved line must match the reservation location, lot and serial`|
|[280](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L280)|addIssuePicks|NotFound|`lot`|
|[282](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L282)|addIssuePicks|Validation|`Lot belongs to another nomenclature`|
|[287](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L287)|addIssuePicks|NotFound|`serial_item`|
|[289](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L289)|addIssuePicks|Validation|`Serial item belongs to another nomenclature`|
|[294](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L294)|addIssuePicks|Validation|`Picked quantity exceeds the requested quantity`|
|[309](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L309)|issueOrder|NotFound|`issue_order`|
|[311](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L311)|issueOrder|Conflict|`Issue order was modified concurrently`|
|[314](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L314)|issueOrder|Conflict|`Issue order can be handed over only from DRAFT status`|
|[318](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L318)|issueOrder|Validation|`Issue order has no lines`|
|[322](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L322)|issueOrder|Validation|`Nothing picked for the issue order`|
|[325](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L325)|issueOrder|Conflict|`Issue order was modified concurrently`|
|[334](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L334)|confirmIssue|NotFound|`issue_order`|
|[336](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L336)|confirmIssue|Conflict|`Issue order was modified concurrently`|
|[339](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L339)|confirmIssue|Conflict|`Issue order can be confirmed only from ISSUED status`|
|[346](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L346)|confirmIssue|Conflict|`Reservation is missing`|
|[352](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L352)|confirmIssue|Forbidden|`Missing permission wms:issue_without_reservation`|
|[376](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L376)|confirmIssue|Conflict|`Reservation is not active`|
|[380](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L380)|confirmIssue|Conflict|`Picked quantity exceeds the remaining reservation: picked ${pickedSum.toPlainString()}, remaining ${remaining.toPlainString()}`|
|[388](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L388)|confirmIssue|Conflict|`Stock balance row is missing for the reservation`|
|[390](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L390)|confirmIssue|Conflict|`Reserved stock is inconsistent with the reservation`|
|[393](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L393)|confirmIssue|Conflict|`Reservation was modified concurrently`|
|[417](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L417)|confirmIssue|Conflict|`Stock balance row is missing for the pick`|
|[420](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L420)|confirmIssue|Conflict|`Insufficient available quantity: requested ${pick.quantity.toPlainString()}, available ${available.toPlainString()}`|
|[425](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L425)|confirmIssue|Conflict|`Stock balance was modified concurrently`|
|[439](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L439)|confirmIssue|Conflict|`Issue order was modified concurrently`|
|[448](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L448)|refuseIssue|NotFound|`issue_order`|
|[450](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L450)|refuseIssue|Conflict|`Issue order was modified concurrently`|
|[453](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L453)|refuseIssue|Conflict|`Issue order can be refused only from DRAFT or ISSUED status`|
|[462](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L462)|cancelIssue|NotFound|`issue_order`|
|[464](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L464)|cancelIssue|Conflict|`Issue order was modified concurrently`|
|[467](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L467)|cancelIssue|Conflict|`Issue order can be cancelled only from DRAFT status`|
|[476](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L476)|createReturnOrder|Validation|`Return order must have at least one line`|
|[479](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L479)|createReturnOrder|NotFound|`issue_order`|
|[481](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L481)|createReturnOrder|Conflict|`Return is possible only for a posted issue order`|
|[484](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L484)|createReturnOrder|NotFound|`storage_location`|
|[486](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L486)|createReturnOrder|Validation|`Quarantine location belongs to another warehouse`|
|[489](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L489)|createReturnOrder|Validation|`Return must be received into an active QUARANTINE location`|
|[493](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L493)|createReturnOrder|NotFound|`user`|
|[509](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L509)|createReturnOrder|NotFound|`issue_line`|
|[511](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L511)|createReturnOrder|Validation|`Return line refers to another issue order`|
|[514](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L514)|createReturnOrder|Conflict|`Nothing was issued for the issue line`|
|[518](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L518)|createReturnOrder|Conflict|`Return quantity exceeds the issued quantity: issued ${issueLine.issuedQuantity.toPlainString()}, already returned ${alreadyReturned.toPlainString()}, requested ${quantity.toPlainString()}`|
|[524](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L524)|createReturnOrder|NotFound|`lot`|
|[526](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L526)|createReturnOrder|Validation|`Lot belongs to another nomenclature`|
|[531](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L531)|createReturnOrder|NotFound|`serial_item`|
|[533](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L533)|createReturnOrder|Validation|`Serial item belongs to another nomenclature`|
|[548](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L548)|receiveReturnOrder|NotFound|`return_order`|
|[550](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L550)|receiveReturnOrder|Conflict|`Return order was modified concurrently`|
|[553](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L553)|receiveReturnOrder|Conflict|`Return order can be received only from DRAFT status`|
|[557](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L557)|receiveReturnOrder|Validation|`Return order has no lines`|
|[561](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L561)|receiveReturnOrder|Conflict|`Issue line is missing for the return`|
|[564](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L564)|receiveReturnOrder|Conflict|`Return quantity exceeds the issued quantity`|
|[580](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L580)|receiveReturnOrder|Conflict|`Return order was modified concurrently`|
|[597](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L597)|inspectLine|NotFound|`return_order`|
|[599](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L599)|inspectLine|Conflict|`Return order was modified concurrently`|
|[602](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L602)|inspectLine|Conflict|`Return lines can be inspected only while the return order is RECEIVED`|
|[604](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L604)|inspectLine|NotFound|`return_line`|
|[606](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L606)|inspectLine|Validation|`Line does not belong to the return order`|
|[609](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L609)|inspectLine|Conflict|`Issue line is missing for the return`|
|[615](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L615)|inspectLine|Validation|`Target location is required for GOOD decision`|
|[618](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L618)|inspectLine|NotFound|`storage_location`|
|[620](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L620)|inspectLine|Validation|`Target location belongs to another warehouse`|
|[623](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L623)|inspectLine|Validation|`Target location is not available for placement`|
|[631](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L631)|inspectLine|NotFound|`storage_location`|
|[633](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L633)|inspectLine|Validation|`Target location belongs to another warehouse`|
|[636](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L636)|inspectLine|Validation|`DEFECT decision requires a DEFECT location`|
|[651](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L651)|inspectLine|Conflict|`Quarantine balance is inconsistent with the return`|
|[664](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L664)|inspectLine|Conflict|`Return line inspection was already decided`|
|[668](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L668)|inspectLine|Conflict|`Return order was modified concurrently`|
|[686](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L686)|validateReason|Validation|`projectId is required for PROJECT issue`|
|[689](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L689)|validateReason|Validation|`taskId must be empty for PROJECT issue`|
|[692](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L692)|validateReason|NotFound|`project`|
|[697](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L697)|validateReason|Validation|`taskId is required for DEPARTMENT_TASK issue`|
|[700](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L700)|validateReason|Validation|`projectId must be empty for DEPARTMENT_TASK issue`|
|[703](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L703)|validateReason|NotFound|`task`|
|[708](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L708)|validateReason|Validation|`projectId and taskId must be empty for $reasonType issue`|
|[719](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L719)|validatePickLocation|NotFound|`storage_location`|
|[721](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L721)|validatePickLocation|Validation|`Location does not belong to the warehouse`|
|[724](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L724)|validatePickLocation|Validation|`Location is inactive`|
|[728](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L728)|validatePickLocation|Conflict|`Location purpose ${location.purpose} is not allowed for picking`|
|[758](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L758)|parseQuantity|Validation|`Invalid quantity: $value`|
|[761](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L761)|parseQuantity|Validation|`Quantity must be positive`|
|[778](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L778)|executeIdempotent|Validation|`Idempotency key is required`|
|[789](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L789)|matches|Conflict|`Idempotency key was already used with a different request`|
|[814](../../server/src/main/kotlin/org/example/project/service/WmsIssueService.kt#L814)|matches|Conflict|`Idempotency key was already used with a different request`|

## WmsService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[33](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L33)|createWarehouse|Validation|`Warehouse code is required`|
|[36](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L36)|createWarehouse|Validation|`Warehouse name is required`|
|[40](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L40)|createWarehouse|Conflict|`Warehouse code already exists: $code`|
|[65](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L65)|createLocation|Validation|`Location code is required`|
|[68](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L68)|createLocation|Validation|`Location name is required`|
|[71](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L71)|createLocation|NotFound|`warehouse`|
|[76](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L76)|createLocation|NotFound|`storage_location`|
|[78](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L78)|createLocation|Validation|`Parent location belongs to another warehouse`|
|[87](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L87)|createLocation|Conflict|`Location code already exists in warehouse: $code`|
|[111](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L111)|listLocations|NotFound|`warehouse`|
|[119](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L119)|createNomenclature|Validation|`Nomenclature code is required`|
|[122](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L122)|createNomenclature|Validation|`Nomenclature name is required`|
|[125](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L125)|createNomenclature|Validation|`Unit is required`|
|[129](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L129)|createNomenclature|Validation|`Barcode must not be blank`|
|[132](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L132)|createNomenclature|Validation|`Duplicate barcodes in request`|
|[136](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L136)|createNomenclature|Conflict|`Nomenclature code already exists: $code`|
|[177](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L177)|listNomenclature|Forbidden|`Missing permission wms:read`|
|[187](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L187)|getNomenclatureDetails|NotFound|`nomenclature`|
|[247](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L247)|archiveNomenclature|NotFound|`nomenclature`|
|[251](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L251)|archiveNomenclature|Conflict|`Нельзя архивировать: `|
|[257](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L257)|archiveNomenclature|Conflict|`Nomenclature is already archived`|
|[272](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L272)|updateNomenclatureThresholds|NotFound|`nomenclature`|
|[276](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L276)|updateNomenclatureThresholds|Validation|`leadTimeDays must be non-negative`|
|[281](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L281)|updateNomenclatureThresholds|Conflict|`Nomenclature version conflict`|
|[290](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L290)|findByBarcode|Validation|`Barcode is required`|
|[291](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L291)|findByBarcode|NotFound|`barcode`|
|[297](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L297)|addBarcode|NotFound|`nomenclature`|
|[299](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L299)|addBarcode|Validation|`Barcode is required`|
|[301](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L301)|addBarcode|Conflict|`Barcode already exists: $clean`|
|[313](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L313)|deleteBarcode|NotFound|`nomenclature`|
|[314](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L314)|deleteBarcode|NotFound|`barcode`|
|[321](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L321)|listUnitConversions|NotFound|`nomenclature`|
|[339](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L339)|createUnitConversion|NotFound|`nomenclature`|
|[341](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L341)|createUnitConversion|Validation|`Units are required`|
|[346](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L346)|createUnitConversion|Validation|`Единицы пересчёта должны различаться`|
|[350](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L350)|createUnitConversion|Conflict|`Пересчёт $fromUnit → $toUnit уже задан`|
|[371](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L371)|listAnalogs|NotFound|`nomenclature`|
|[390](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L390)|deleteAnalog|NotFound|`nomenclature`|
|[392](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L392)|deleteAnalog|NotFound|`analog`|
|[400](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L400)|deleteUnitConversion|NotFound|`nomenclature`|
|[402](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L402)|deleteUnitConversion|NotFound|`unit_conversion`|
|[417](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L417)|createAnalog|NotFound|`nomenclature`|
|[418](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L418)|createAnalog|Validation|`Analog cannot be the same nomenclature`|
|[420](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L420)|createAnalog|NotFound|`nomenclature`|
|[422](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L422)|createAnalog|Validation|`Архивную позицию нельзя указать аналогом`|
|[425](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L425)|createAnalog|Conflict|`Аналог ${analog.code} уже указан`|
|[443](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L443)|parseNonNegative|Validation|`Invalid number for $field`|
|[444](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L444)|parseNonNegative|Validation|`$field must be >= 0`|
|[606](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L606)|suggestLocation|NotFound|`warehouse`|
|[674](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L674)|updateSerialCalibration|Validation|`Invalid calibrationDate (expected YYYY-MM-DD)`|
|[679](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L679)|updateSerialCalibration|Validation|`Invalid calibrationExpiryDate (expected YYYY-MM-DD)`|
|[683](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L683)|updateSerialCalibration|Validation|`Дата окончания поверки не может быть раньше даты поверки`|
|[695](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L695)|updateSerialCalibration|NotFound|`serial`|
|[737](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L737)|createReservationInTransaction|NotFound|`nomenclature`|
|[739](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L739)|createReservationInTransaction|Conflict|`Nomenclature is archived: ${nomenclature.code}`|
|[742](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L742)|createReservationInTransaction|NotFound|`warehouse`|
|[745](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L745)|createReservationInTransaction|NotFound|`storage_location`|
|[747](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L747)|createReservationInTransaction|Validation|`Location does not belong to the warehouse`|
|[753](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L753)|createReservationInTransaction|Validation|`Location is inactive`|
|[757](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L757)|createReservationInTransaction|Conflict|`Location purpose ${location.purpose} is not available for reservation`|
|[762](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L762)|createReservationInTransaction|NotFound|`lot`|
|[764](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L764)|createReservationInTransaction|Validation|`Lot belongs to another nomenclature`|
|[770](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L770)|createReservationInTransaction|NotFound|`serial_item`|
|[772](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L772)|createReservationInTransaction|Validation|`Serial item belongs to another nomenclature`|
|[777](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L777)|createReservationInTransaction|NotFound|`user`|
|[781](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L781)|createReservationInTransaction|Validation|`Invalid expiration date`|
|[797](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L797)|createReservationInTransaction|Conflict|`Insufficient available quantity: requested ${quantity.toPlainString()}, available ${available.toPlainString()}`|
|[802](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L802)|createReservationInTransaction|Conflict|`Stock balance was modified concurrently`|
|[846](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L846)|releaseReservation|NotFound|`reservation`|
|[848](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L848)|releaseReservation|Conflict|`Reservation was modified concurrently`|
|[851](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L851)|releaseReservation|Conflict|`Reservation is not active`|
|[860](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L860)|releaseReservation|Conflict|`Stock balance row is missing for the reservation`|
|[862](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L862)|releaseReservation|Conflict|`Reserved quantity is inconsistent with the stock balance`|
|[865](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L865)|releaseReservation|Conflict|`Reservation was modified concurrently`|
|[897](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L897)|getReservation|NotFound|`reservation`|
|[905](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L905)|validateReason|Validation|`projectId is required for PROJECT reservation`|
|[907](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L907)|validateReason|Validation|`taskId must be empty for PROJECT reservation`|
|[910](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L910)|validateReason|NotFound|`project`|
|[915](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L915)|validateReason|Validation|`taskId is required for DEPARTMENT_TASK reservation`|
|[917](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L917)|validateReason|Validation|`projectId must be empty for DEPARTMENT_TASK reservation`|
|[920](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L920)|validateReason|NotFound|`task`|
|[925](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L925)|validateReason|Validation|`projectId and taskId must be empty for ${request.reasonType} reservation`|
|[941](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L941)|parseQuantity|Validation|`Invalid quantity: $value`|
|[944](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L944)|parseQuantity|Validation|`Quantity must be positive`|

## WmsTransferService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[68](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L68)|cancel|Validation|`Cancel reason is required`|
|[89](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L89)|get|NotFound|`transfer`|
|[101](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L101)|createTransfer|NotFound|`nomenclature`|
|[103](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L103)|createTransfer|Conflict|`Nomenclature is archived: ${nomenclature.code}`|
|[108](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L108)|createTransfer|NotFound|`lot`|
|[110](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L110)|createTransfer|Validation|`Lot belongs to another nomenclature`|
|[116](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L116)|createTransfer|NotFound|`serial_item`|
|[118](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L118)|createTransfer|Validation|`Serial item belongs to another nomenclature`|
|[121](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L121)|createTransfer|Validation|`Serial-tracked transfer quantity must be exactly 1`|
|[125](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L125)|createTransfer|NotFound|`warehouse`|
|[127](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L127)|createTransfer|NotFound|`warehouse`|
|[129](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L129)|createTransfer|Validation|`Warehouse is inactive`|
|[134](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L134)|createTransfer|Validation|`Internal transfer must stay within one warehouse`|
|[137](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L137)|createTransfer|Validation|`Source and target locations must differ`|
|[142](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L142)|createTransfer|Validation|`Inter-warehouse transfer requires different warehouses`|
|[163](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L163)|createTransfer|Conflict|`Insufficient available quantity: requested ${quantity.toPlainString()}, available ${available.toPlainString()}`|
|[168](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L168)|createTransfer|Conflict|`Stock balance was modified concurrently`|
|[246](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L246)|shipTransfer|NotFound|`transfer`|
|[248](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L248)|shipTransfer|Conflict|`Transfer was modified concurrently`|
|[251](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L251)|shipTransfer|Conflict|`Only inter-warehouse transfers can be shipped`|
|[254](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L254)|shipTransfer|Conflict|`Transfer can only be shipped from CREATED status`|
|[263](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L263)|shipTransfer|Conflict|`Insufficient available quantity: requested ${quantity.toPlainString()}, available ${available.toPlainString()}`|
|[269](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L269)|shipTransfer|Conflict|`Stock balance was modified concurrently`|
|[278](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L278)|shipTransfer|Conflict|`Transfer was modified concurrently`|
|[299](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L299)|markTransferInTransit|NotFound|`transfer`|
|[301](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L301)|markTransferInTransit|Conflict|`Transfer was modified concurrently`|
|[304](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L304)|markTransferInTransit|Conflict|`Transfer can only go in transit from SHIPPED status`|
|[307](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L307)|markTransferInTransit|Conflict|`Transfer was modified concurrently`|
|[322](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L322)|receiveTransfer|NotFound|`transfer`|
|[324](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L324)|receiveTransfer|Conflict|`Transfer was modified concurrently`|
|[327](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L327)|receiveTransfer|Conflict|`Transfer can only be received from IN_TRANSIT status`|
|[330](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L330)|receiveTransfer|Validation|`Received quantity exceeds shipped quantity`|
|[338](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L338)|receiveTransfer|Conflict|`Transfer has no transit location`|
|[350](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L350)|receiveTransfer|Conflict|`Transit balance is missing for the transfer`|
|[353](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L353)|receiveTransfer|Conflict|`Transit balance is inconsistent with the transfer`|
|[372](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L372)|receiveTransfer|Conflict|`Transfer was modified concurrently`|
|[391](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L391)|cancelTransfer|NotFound|`transfer`|
|[393](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L393)|cancelTransfer|Conflict|`Transfer was modified concurrently`|
|[396](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L396)|cancelTransfer|Conflict|`Transfer can only be cancelled before shipping (from CREATED status)`|
|[399](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L399)|cancelTransfer|Conflict|`Transfer was modified concurrently`|
|[420](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L420)|executeIdempotent|Validation|`Idempotency key is required`|
|[431](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L431)|matches|Conflict|`Idempotency key was already used with a different request`|
|[455](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L455)|matches|Conflict|`Idempotency key was already used with a different request`|
|[491](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L491)|validateTransferLocation|NotFound|`storage_location`|
|[493](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L493)|validateTransferLocation|Validation|`Location does not belong to the warehouse`|
|[496](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L496)|validateTransferLocation|Validation|`Location is inactive`|
|[500](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L500)|validateTransferLocation|Conflict|`Location purpose ${location.purpose} is not allowed for transfers`|
|[507](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L507)|parseQuantity|Validation|`Invalid quantity: $value`|
|[510](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L510)|parseQuantity|Validation|`Quantity must be positive`|

## WmsWriteOffService

|Строка|Метод|Тип|Диагностика или объект|
|---|---|---|---|
|[74](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L74)|cancel|Validation|`Cancel reason is required`|
|[82](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L82)|cancel|Conflict|`Write-off cannot be cancelled in its current state`|
|[102](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L102)|get|NotFound|`write_off`|
|[109](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L109)|getLimit|NotFound|`warehouse`|
|[124](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L124)|setLimit|NotFound|`warehouse`|
|[141](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L141)|startApproval|NotFound|`write_off`|
|[143](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L143)|startApproval|Conflict|`Approval can be started only for a draft write-off`|
|[147](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L147)|startApproval|Validation|`Write-off total does not exceed the warehouse limit; post it directly`|
|[153](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L153)|startApproval|Conflict|`Write-off already has an active approval route`|
|[161](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L161)|startApproval|Conflict|`Write-off was modified concurrently`|
|[170](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L170)|currentVersion|NotFound|`write_off`|
|[174](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L174)|readAllowed|NotFound|`write_off`|
|[180](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L180)|applyApproval|Conflict|`Write-off changed since the approval route started`|
|[196](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L196)|createWriteOff|Validation|`Reason note is required`|
|[199](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L199)|createWriteOff|Validation|`Reason note must be at least 10 characters for OTHER reason`|
|[205](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L205)|createWriteOff|NotFound|`warehouse`|
|[207](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L207)|createWriteOff|Validation|`Warehouse is inactive`|
|[211](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L211)|createWriteOff|NotFound|`nomenclature`|
|[213](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L213)|createWriteOff|Conflict|`Nomenclature is archived: ${nomenclature.code}`|
|[216](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L216)|createWriteOff|NotFound|`storage_location`|
|[218](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L218)|createWriteOff|Validation|`Location does not belong to the write-off warehouse`|
|[224](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L224)|createWriteOff|Validation|`Location is inactive`|
|[227](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L227)|createWriteOff|Validation|`Serial-tracked write-off quantity must be exactly 1`|
|[269](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L269)|postWriteOff|NotFound|`write_off`|
|[271](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L271)|postWriteOff|Conflict|`Write-off was modified concurrently`|
|[274](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L274)|postWriteOff|Conflict|`Write-off can be posted only from DRAFT or APPROVED status`|
|[278](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L278)|postWriteOff|Validation|`Write-off has no lines`|
|[285](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L285)|postWriteOff|Conflict|`Write-off exceeds the warehouse limit ${limit.toPlainString()}; `|
|[291](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L291)|postWriteOff|Validation|`Write-off over the limit requires a reason note of at least 10 characters`|
|[311](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L311)|postWriteOff|Conflict|`No stock balance for nomenclature ${key.nomenclatureId} `|
|[322](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L322)|postWriteOff|Conflict|`Insufficient free stock for nomenclature ${key.nomenclatureId} `|
|[329](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L329)|postWriteOff|Conflict|`Stock balance was modified concurrently`|
|[346](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L346)|postWriteOff|Conflict|`Write-off was modified concurrently`|
|[370](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L370)|normalizeLines|Validation|`Write-off must have at least one line`|
|[374](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L374)|normalizeLines|Validation|`Line numbers must be unique`|
|[391](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L391)|parseQuantity|Validation|`Invalid quantity: $value`|
|[393](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L393)|parseQuantity|Validation|`Quantity must be positive`|
|[401](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L401)|parseNonNegative|Validation|`Invalid quantity: $value`|
|[403](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L403)|parseNonNegative|Validation|`Quantity must not be negative`|
|[412](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L412)|requireStorableQuantity|Validation|`Quantity must fit NUMERIC(19,4)`|
|[426](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L426)|executeIdempotent|Validation|`Idempotency key is required`|
|[436](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L436)|matches|Conflict|`Idempotency key was already used with a different request`|
|[461](../../server/src/main/kotlin/org/example/project/service/WmsWriteOffService.kt#L461)|matches|Conflict|`Idempotency key was already used with a different request`|
