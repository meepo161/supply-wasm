# Аудит кодовой базы: незавершённые реализации и баги

**Дата:** 18.12.2026
**Ветка:** `arena/50bd1257-supply-wasm` (база `develop` @ `8bc3f9f`)
**Методика:** 7 профильных аудиторов с разными зонами ответственности; каждый искал заглушки, незавершённые реализации, логические ошибки и уязвимости в своей области.

| # | Аудитор | Зона |
|---|---------|------|
| 1 | stub-hunter | заглушки, TODO, фейковые данные, мёртвый код |
| 2 | api-guardian | REST-слоя: права, валидация, контракты |
| 3 | security-audit | сессии, RBAC, IDOR, уязвимости |
| 4 | wms-inspector | складские остатки, резервы, атомарность |
| 5 | supply-flow | заявки → заказы → поставки → счета |
| 6 | client-ui | состояние UI, обработка ошибок, неполные экраны |
| 7 | core-integrity | транзакции, идемпотентность, события, конфиг, тесты |

## Резюме

Критических багов не найдено. Ядро системы (складской учёт, идемпотентность, RBAC, машины статусов) написано грамотно и устойчиво к гонкам. Найдено **11 находок**: 1 неточность в документации (исправлена), 2 незавершённых функциональных блока, 2 потенциальные уязвимости средней/низкой тяжести и 6 архитектурных/качественных рисков.

| ID | Область | Тип | Серьёзность | Статус |
|----|---------|-----|-------------|--------|
| B1 | Документация | неточность | средняя | ✅ исправлено |
| B2 | Администрирование | незавершённая реализация | средняя | требует решения |
| B3 | Безопасность | обход защиты | средняя | требует решения |
| B4 | Экспорт | уязвимость (CSV injection) | низкая | требует решения |
| B5 | Клиент | баг UX (глушение ошибок) | низкая | требует решения |
| B6 | Клиент | риск-паттерн (заглушки интерфейсов) | низкая | профилактика |
| B7 | Код | мёртвый код | низкая | требует решения |
| B8 | Realtime | двойные события | низкая | требует решения |
| B9 | Инфраструктура | ограничение масштабирования | низкая | документировано |
| B10 | Тесты | пробел покрытия | низкая | требует решения |
| B11 | Конфиг | небезопасный дефолт в проде | низкая | документировано |

## Детали находок

### B1. Каталог прав в docs/API.md не совпадает с кодом — исправлено

В `docs/API.md` (раздел «Коды прав») было указано 6 несуществующих кодов (`tasks:manage`, `bom:read`, `demands:manage`, `departments:manage`, `roles:manage`, `permissions:manage`) и отсутствовало ~30 фактических (`tasks:write_any`, `projects:close_any`, `wms:reserve`, `suppliers:verify`, `documents:approve` и др.). Полный фактический каталог (85 кодов) приведён в приложении ниже. **Исправлено в этом коммите.**

### B2. Роли: незавершённый CRUD (api-guardian + security-audit)

`server/.../route/RoleRoutes.kt`, `server/.../service/RoleService.kt` — поддерживаются только `GET /api/roles`, `GET /api/roles/{id}`, `POST /api/roles`. Отсутствуют:

- обновление роли (переименование, описание);
- удаление роли;
- **редактирование набора прав существующей роли** (права задаются только при создании через `CreateRoleRequest.permissions`).

Следствие: администратор не может изменить права роли — только пересоздать роль и перевыдать пользователям. UI-раздел «Администрирование» на это тоже не рассчитан.

**Рекомендация:** добавить `PUT /api/roles/{id}` (с синхронизацией прав, в транзакции, с аудитом) и `DELETE /api/roles/{id}` с защитой от удаления используемой роли.

### B3. LoginThrottle: обход распределённым перебором (security-audit)

`server/.../service/LoginThrottleService.kt` — блокировка считается по паре `(normalizedLogin, IP)`:

- перебор **одного аккаунта с разных IP** не блокируется вовсе (N попыток с N адресов);
- перебор **многих аккаунтов с одного IP** тоже не блокируется;
- нет нарастающей экспоненциальной задержки.

**Рекомендация:** добавить счётчик по логину без IP (основная защита аккаунта) и отдельный общий лимит по IP; рассмотреть нарастающий backoff.

### B4. CSV-экспорт: formula injection (security-audit)

`server/.../service/AnalyticsService.kt:229` — функция `csv()` корректно экранирует кавычки, но не нейтрализует значения, начинающиеся с `=`, `+`, `-`, `@`. Название задачи вида `=HYPERLINK("http://evil"...` при открытии CSV в Excel выполнится как формула.

**Рекомендация:** префиксовать такие значения апострофом или пробелом (стандартная практика OWASP для CSV).

### B5. Клиент молча проглатывает ошибки в мелких действиях (client-ui)

`app/shared/.../ui/conversations/ConversationViewModel.kt` — в 7 местах (строки ~1331, 1347, 1364, 1381, 1501, 1537, 1551) ветка `is ApiResult.Error -> Unit` без обратной связи (реакции, закрепление и подобные действия). Пользователь нажимает — ничего не происходит, причина не показывается.

**Рекомендация:** выводить `operationError`/тост, как это сделано в `AdminViewModel`.

### B6. Заглушки интерфейсов репозиториев: опасный паттерн (stub-hunter)

`app/shared/.../data/{Wms,Production,Supplier,Bom,User}Repository.kt` — 19 default-методов возвращают `NOT_IMPLEMENTED`, ещё 8 — «тихий» `Success(emptyList())` (например, `listMovements`, `listLowStock`, `listAnalogs`). Сейчас **все** эти методы переопределены в API-клиентах (`WmsApiClient` и др.), то есть багов нет. Но новый метод без override молча покажет пользователю пустой список вместо ошибки.

**Рекомендация:** убрать default-тела (сделать методы абстрактными) — компилятор будет ловить забытые реализации.

### B7. Мёртвый код (stub-hunter)

- `core/.../dto/StubDtos.kt` — пустой файл (только `package`), не используется.

**Рекомендация:** удалить.

### B8. Realtime: повторная публикация событий при идемпотентном повторе (core-integrity)

`server/.../realtime/ErpMutationEventPlugin.kt` — плагин публикует ERP-событие после любого 2xx-ответа мутирующего запроса. Повтор запроса с тем же idempotency-key отдаёт сохранённый ответ (replay) → событие публикуется повторно → клиенты лишний раз перечитывают данные. Также `extractEntityId` на вложенных путях (`/api/tasks/5/dependencies/9`) возвращает id под-ресурса (косметика в подписках).

**Рекомендация:** не публиковать событие при replay (помечать заголовком/признаком), id извлекать из первого сегмента.

### B9. In-memory компоненты не масштабируются горизонтально (core-integrity)

`MessageRateLimiter`, `PresenceRegistry`, `LoginThrottleService`-кэш работают в памяти одного JVM-процесса. При запуске нескольких инстансов сервера лимиты сообщений, присутствие и throttling перестают быть глобальными.

**Рекомендация:** для горизонтального масштабирования перенести в Redis/БД. Для одного узла — ограничение неактуально.

### B10. Пробелы тестирования (core-integrity)

Тестовое покрытие в целом хорошее (48 тестовых файлов, включая сквозные сценарии и WebSocket), но:

- **`/api/supplier-claims`** — единственный REST-модуль без единого теста;
- `analytics/exportCsv` покрыт только smoke-сценариями;
- отсутствуют тесты редактирования ролей — следствие B2 (функции не существует).

### B11. cookieSecure=false по умолчанию (security-audit)

`server/src/main/resources/application.conf` — `security.cookieSecure = false` (кука без флага Secure). Для разработки это норма, задокументировано; в проде обязателен `ERP_COOKIE_SECURE=true`. Отмечено как напоминание, а не дефект.

## Что проверено и оказалось в порядке

| Область | Заключение аудитора |
|---|---|
| WMS-остатки (wms-inspector) | Все уменьшения остатков/резервов атомарны в SQL с гардами `PHYSICAL − RESERVED ≥ qty` и `RESERVED ≥ qty`; upsert-ы атомарны (`ON CONFLICT`), конкурентные изменения отсекаются проверкой affected-rows. Гонки и уход в минус закрыты. |
| Снабжение (supply-flow) | Жёсткие машины статусов (заказ/счёт/заявка), optimistic locking по version, проверки «поставка ≤ остаток заказа», идемпотентность create-операций с request-hash. |
| Авторизация (api-guardian, security-audit) | Проверки прав на уровне сервисов (406 проверок), скоупинг «свой/чужой» по userId, requireManageableProject/requireAccess; bcrypt cost 12; сессионная кука валидируется на каждый запрос. |
| Идемпотентность (core-integrity) | executeIdempotent: транзакционная запись ключа + хеш запроса + replay сохранённого ответа. |
| Валидация (api-guardian) | Массовая серверная валидация (ValidationException с details), защита от дубликатов, проверки связей. |
| UI (client-ui) | Ошибки основных операций показываются (operationError), WS-переподключение с backoff и догоном истории, дедупликация запросов. |
| Тесты и CI (core-integrity) | 48 серверных тестовых файлов (роуты, WebSocket, схемы, smoke), клиентские тесты на обоих таргетах, CI с PostgreSQL-сервисом. |

## Приложение: фактический каталог кодов прав (85)

```
approvals: assign, cancel, manage_templates, start
attachments: manage
audit: read
bom: approve, create, delete_draft, explode, read_any, update
demands: approve, create, read, read_any, update
departments: create, read, update
documents: activate, approve, create, download, manage, read, read_any
invoices: manage, read
permissions: create, delete, read
production: manage, read
projects: close, close_any, create, manage_members, manage_plan, open, open_any,
          read, read_any, update, update_any
purchase_orders: create, read
roles: create, read
suppliers: approve_order, approve_order_any, create, manage, offer, order,
           read, read_any, receive, select, select_any, update, verify, verify_any
tasks: accept, assign_any, block_any, cancel_any, create, read, read_any,
       reopen_any, review_any, system_event, update_any, write_any
users: activate, create, manage, read_any, reset_password, update_any
wms: create, inspect_returns, issue_without_reservation, manage, post, read,
     reserve, write_off_over_limit
```

Проверки скоупов `*:*` и `ресурс:*` (wildcard) поддерживаются механизмом `CurrentUser.hasPermission`.
