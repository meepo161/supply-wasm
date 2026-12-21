# API и модули

Справочник по HTTP API и WebSocket-каналам системы supply-wasm. Точный контракт типов — DTO в модуле `:core` (`core/src/commonMain/kotlin/org/example/project/dto/`), он общий для клиента и сервера.

## 1. Общие конвенции

- **Базовый путь:** `/api/...`. Формат обмена — JSON (kotlinx.serialization, имена полей camelCase).
- **Аутентификация:** сессионная кука `erp_session` (ставится при входе, TTL 480 минут). Все эндпоинты, кроме `/api/health`, `/api/openapi.json`, `/api/auth/*` и `/api/admin/bootstrap*`, требуют действующую сессию.
- **Идемпотентность:** операции с повторной отправкой (сообщения чата, потребности) принимают `idempotencyKey` — повтор с тем же ключом не создаёт дубликат.
- **Идентификатор запроса:** каждый ответ содержит заголовок `X-Request-Id` (или принимает ваш).
- **Успешный ответ:**

  ```json
  { "success": true, "data": { } }
  ```

## 2. Ошибки

```json
{
  "success": false,
  "error": {
    "code": "VALIDATION_ERROR",
    "message": "Описание ошибки",
    "details": { "поле": "причина" }
  }
}
```

| HTTP-статус | Когда | Примечание |
| --- | --- | --- |
| 400 | некорректный запрос (VALIDATION_ERROR, BAD_REQUEST) | |
| 401 | нет сессии или сессия истекла | |
| 403 | нет права (FORBIDDEN) | |
| 404 | сущность не найдена (NOT_FOUND) | |
| 409 | конфликты состояния (CONFLICT) | |
| 413 / 415 | файл слишком большой / неверный тип контента | |
| 429 | превышен лимит (TOO_MANY_REQUESTS) | заголовок `Retry-After` |
| 500 | внутренняя ошибка | детали не раскрываются |

## 3. Аутентификация и администратор

| Метод | Путь | Назначение |
| --- | --- | --- |
| POST | `/api/auth/login` | вход (логин, пароль), установка куки |
| POST | `/api/auth/logout` | выход, деактивация сессии |
| GET | `/api/auth/me` | текущий пользователь, его роли и права |
| POST | `/api/auth/password` | смена пароля |
| GET | `/api/admin/bootstrap-status` | создана ли учётная запись администратора |
| POST | `/api/admin/bootstrap` | создание первого администратора (только на пустой базе) |

## 4. REST-ресурсы по модулям

### 4.1. Пользователи и права

| Путь | Операции |
| --- | --- |
| `/api/users` | пользователи: список, создание, редактирование, удаление |
| `/api/departments` | подразделения: CRUD |
| `/api/roles` | роли: CRUD; назначение прав роли |
| `/api/permissions` | права: список, создание, удаление |

### 4.2. Проекты

| Путь | Операции |
| --- | --- |
| `/api/projects` | проекты: CRUD, участники (`/members`), связи (`/links`), история (`/history`) |
| `/api/projects/{id}/tasks` | задачи проекта |
| `/api/projects/{id}/chat` | чат проекта |
| `/api/projects/{id}/documents`, `/attachments` | документы и вложения проекта |
| `/api/projects/{id}/supply-overview` | обзор материального покрытия |
| `/api/projects/{id}/change-requests` | заявки на изменение проекта |
| `/api/project-schedules`, `/api/contract-points` | [График договоров, отчёты и вложения](CONTRACT_SCHEDULE.md) |
| `/api/project-stages`, `/api/project-milestones`, `/api/project-risks` | план проекта: этапы, вехи, риски |

### 4.3. Задачи и чат задач

| Путь | Операции |
| --- | --- |
| `/api/tasks` | задачи: CRUD, поиск, `bulk-action` |
| `/api/tasks/my-queue`, `/api/tasks/executive-queues` | рабочие очереди |
| `/api/tasks/{id}/dependencies` | зависимости между задачами |
| `/api/tasks/{id}/check` | проверка готовности/приёмка |
| `/api/tasks/{id}/attachments`, `/documents` | вложения и документы задачи |
| `/api/tasks/{taskId}/chat` | сообщения чата задачи (REST), поиск, треды (`/thread`), реакции, закрепление |
| `/api/chat/workspace` | единое рабочее пространство чатов (списки диалогов, диалоговые состояния) |

### 4.4. Беседы (мессенджер)

| Путь | Операции |
| --- | --- |
| `/api/conversations` | беседы: список, создание, удаление |
| `/api/conversations/{id}/messages` | сообщения, треды, реакции, закрепление |
| `/api/conversations/{id}/scheduled` | отложенные сообщения |
| `/api/presence` | присутствие пользователей |

### 4.5. Уведомления и push

| Путь | Операции |
| --- | --- |
| `/api/notifications` | уведомления: список, отметка прочтения |
| `/api/push/subscriptions` | подписки web push |
| `/api/push/public-key` | открытый ключ VAPID |

### 4.6. Номенклатура (НСИ)

| Путь | Операции |
| --- | --- |
| `/api/wms/nomenclature` | карточки номенклатуры: CRUD, импорт (`/api/wms/import/nomenclature`) |
| `/api/wms/nomenclature/{id}/details` | состав деталей |
| `/api/wms/nomenclature/{id}/analogs`, `/barcodes`, `/unit-conversions` | аналоги, штрихкоды, пересчёт единиц |
| `/api/wms/nomenclature/{id}/where-used` | где применяется |
| `/api/wms/nomenclature/by-barcode/{code}` | поиск по штрихкоду |
| `/api/wms/nomenclature-categories` | категории |

### 4.7. BOM (спецификации)

| Путь | Операции |
| --- | --- |
| `/api/bom/models` | модели изделий: CRUD |
| `/api/bom/models/{id}/revisions` | ревизии спецификаций |
| `/api/bom/revisions/{id}/lines` | строки состава |
| `/api/bom/revisions/{id}/diff` | сравнение ревизий |
| `/api/bom/revisions/{id}/explode` | расчёт потребности по BOM |

### 4.8. Снабжение

| Путь | Операции |
| --- | --- |
| `/api/demands` | потребности (заявки): CRUD, `check`, `coverage`, `/from-bom` |
| `/api/demands/merge` | объединение потребностей |
| `/api/demands/{id}/supplier-offers` | предложения поставщиков по заявке |
| `/api/suppliers`, `/api/supplier-categories` | поставщики и их категории |
| `/api/supplier-offers` | предложения: CRUD, файл счёта (`/offers/{id}/invoice-file`) |
| `/api/purchase-orders` | закупочные заказы |
| `/api/purchase-deliveries` | поставки |
| `/api/supplier-invoices` | счета поставщиков (в т.ч. разбор из файла/текста) |
| `/api/supplier-claims` | претензии поставщикам |
| `/api/crm/counterparties` | контрагенты, контакты |

### 4.9. Склад (WMS)

| Путь | Операции |
| --- | --- |
| `/api/wms/warehouses`, `/warehouses/{id}/locations` | склады и ячейки |
| `/api/wms/expected-receipts` | ожидаемые поставки |
| `/api/wms/receipts` | приёмка: создание, проведение, `/qc` (контроль качества), `/returns` (возвраты) |
| `/api/wms/transfers` | перемещения |
| `/api/wms/issues` | выдачи: `/confirm`, `/issue`, `/picks`, `/cancel`, возвраты (`/returns`) |
| `/api/wms/write-offs`, `/api/wms/write-off-limit` | списания и лимиты списания |
| `/api/wms/inventories` | инвентаризации |
| `/api/wms/stock`, `/stock-history`, `/movements` | остатки, история, движения |
| `/api/wms/reservations` | резервы |
| `/api/wms/serials` | серийные номера, калибровка |
| `/api/wms/reports/low-stock` | отчёт низких остатков |
| `/api/wms/locations/suggest` | подсказка ячейки размещения |

### 4.10. Производство (MES)

| Путь | Операции |
| --- | --- |
| `/api/production/orders` | производственные заказы: CRUD, статусы |
| `/api/production/orders/{id}/materials` | материалы заказа |
| `/api/production/orders/{id}/engineering-changes` | инженерные изменения |
| `/api/production/instances` | экземпляры изделий, `/documents` |
| `/api/production/routes`, `/routes/{id}/stages` | маршруты и стадии, исполнители |
| `/api/production/print/production-order/{id}` | печать документов |
| `/api/production/nonconformities` | учёт несоответствий |

### 4.11. Документы и вложения

| Путь | Операции |
| --- | --- |
| `/api/documents` | документы: CRUD, версии |
| `/api/document-versions/{id}/download` | скачивание версии |
| `/api/documents/templates`, `/api/document-templates` | шаблоны документов |
| `/api/tasks/{id}/attachments`, `/api/projects/{id}/attachments`, `/api/wms/nomenclature/{id}/attachments` | вложения сущностей |
| `/api/attachments/{id}/file`, `/preview` | файл и превью вложения |

### 4.12. Согласования, аудит, аналитика, ассистент

| Путь | Операции |
| --- | --- |
| `/api/approvals` | согласования: список, решения (согласовать/отклонить) |
| `/api/audit` | журнал аудита |
| `/api/analytics/summary`, `/calendar`, `/export/{domain}.csv` | сводка, календарь, экспорт CSV |
| `/api/assistant/status`, `/chat`, `/conversations`, `/confirm-draft` | AI-ассистент: состояние, диалоги, подтверждение черновиков |
| `/api/delegations` | делегирования полномочий |

### 4.13. Служебные

| Путь | Назначение |
| --- | --- |
| `GET /api/health`, `GET /health` | живость сервиса и подключение к БД |
| `GET /api/openapi.json` | минимальная OpenAPI-спецификация |

## 5. WebSocket-каналы

Подключение требует сессионную куку; события приходят в формате JSON.

| Канал | События |
| --- | --- |
| `WS /api/tasks/{taskId}/chat` | новые/изменённые сообщения чата задачи, треды, реакции |
| `WS /api/conversations/{conversationId}` | события беседы |
| `WS /api/notifications` | персональные уведомления |
| `WS /api/erp-events` | изменения сущностей ERP (задачи, заказы, поставки и т.д.) для живого обновления экранов |
| `WS /api/presence` | присутствие пользователей (online/offline) |

## 6. Коды прав

Право имеет вид `ресурс:действие`; список назначается ролям через `/api/roles`. Механизм поддерживает wildcards `*:*` и `ресурс:*`. Ниже — фактический каталог кодов, используемых в системе (проверяется по коду сервера):

| Ресурс | Действия |
| --- | --- |
| `projects` | `create`, `read`, `read_any`, `update`, `update_any`, `manage_members`, `manage_plan`, `open`, `open_any`, `close`, `close_any` |
| `tasks` | `create`, `read`, `read_any`, `accept`, `assign_any`, `block_any`, `cancel_any`, `reopen_any`, `review_any`, `update_any`, `write_any`, `system_event` |
| `bom` | `create`, `update`, `approve`, `delete_draft`, `explode`, `read_any` |
| `demands` | `create`, `read`, `read_any`, `update`, `approve` |
| `suppliers` | `read`, `read_any`, `create`, `update`, `offer`, `order`, `approve_order`, `approve_order_any`, `select`, `select_any`, `verify`, `verify_any`, `receive`, `manage` |
| `purchase_orders` | `create`, `read` |
| `invoices` | `read`, `manage` |
| `wms` | `read`, `post`, `create`, `reserve`, `manage`, `issue_without_reservation`, `inspect_returns`, `write_off_over_limit` |
| `production` | `read`, `manage` |
| `documents` | `read`, `read_any`, `create`, `download`, `approve`, `activate`, `manage` |
| `attachments` | `manage` |
| `approvals` | `start`, `assign`, `cancel`, `manage_templates` |
| `users` | `read_any`, `create`, `update_any`, `activate`, `reset_password`, `manage` |
| `departments` | `read`, `create`, `update` |
| `roles` | `read`, `create`, `update`, `delete` |
| `permissions` | `read`, `create`, `delete` |
| `audit` | `read` |

Примеры: `wms:read` — просмотр склада; `suppliers:order` — оформление закупочного заказа; `bom:approve` — согласование ревизии спецификации; `tasks:write_any` — изменение любых задач. Сервер проверяет право на каждую операцию; клиент использует те же коды для отображения разделов и кнопок.
