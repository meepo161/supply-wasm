# Протокол повторного аудита

Проведены независимая рецензия комплекта и повторный подсчёт объявлений в server/src/main отдельно от построения дерева маршрутов. Подтверждены 158 GET, 216 POST, 24 PUT, 19 DELETE, 2 PATCH, 4 WebSocket. Уникальны все 423 пары метода и пути. В 03, 15 и 19 одинаковый набор из 457 ID. Все 407 объявлений data class из core/commonMain учтены по количеству, 93 файла *Test.kt включены в индекс. Это структурная проверка, она не подтверждает семантику каждого поля и полноту тестовых ветвей.

Рецензент выявил 22 ошибочные привязки клиентских вызовов по общему URL. Сопоставление повторено с проверкой метода, отдельно разобраны динамические пути склада, счетов, вложений, переходов проекта, браузерный push и WS. Уточнены типы неявного receive в чатах и подписках, параметр version при удалении элементов плана. Проверены локальные пути и границы ссылок на строки. Ссылки на клиент найдены для 399 из 423 операций.

## Остаток проверки

Для следующих операций прямой вызов из клиента не подтверждён этим проходом. Наличие API достаточно для сохранения в реестре. Для health и OpenAPI проверить потребителей в инфраструктуре, для callback — в конфигурации провайдера, для прочих — отдельно выяснить наличие экрана, динамического пути или внешнего вызова. Перед утверждением полноты сопоставить с трассами рабочих ролей. До выяснения не исключать из объёма.

- `F005 · Analytics · POST /api/document-templates`
- `F006 · Approval · POST /api/approvals/templates`
- `F008 · Approval · GET /api/approvals/templates/{id}`
- `F015 · Approval · POST /api/approvals/routes/{id}/stages/{stageId}/assignees`
- `F016 · Approval · DELETE /api/approvals/routes/{id}/stages/{stageId}/assignees/{assigneeId}`
- `F017 · Assistant · GET /api/assistant/oauth/callback`
- `F064 · Bom · DELETE /api/bom/revisions/{id}/lines/{lineId}`
- `F070 · Chat · POST /api/tasks/{taskId}/chat/system-events`
- `F127 · Department · GET /api/departments/{id}`
- `F168 · ErpExtras · GET /api/wms/locations/suggest`
- `F169 · Health · GET /health`
- `F170 · Health · GET /api/health`
- `F171 · Health · GET /api/openapi.json`
- `F173 · NomenclatureCard · PUT /api/wms/nomenclature/{id}`
- `F228 · ProjectPlan · GET /api/project-stages/{id}`
- `F274 · Push · DELETE /api/push/subscriptions`
- `F277 · Receipt · GET /api/wms/receipts/expected`
- `F289 · Role · GET /api/roles/{id}`
- `F290 · Role · PUT /api/roles/{id}`
- `F291 · Role · DELETE /api/roles/{id}`
- `F295 · SupplierClaim · GET /api/supplier-claims/{id}`
- `F339 · Task · POST /api/tasks/{id}/start`
- `F354 · User · GET /api/users/{id}`
- `F393 · Wms · GET /api/wms/nomenclature/{id}/unit-conversions`
