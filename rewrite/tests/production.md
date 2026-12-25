# Production — вертикальный срез (BOM, производство, отгрузка, материалы, ECO, несоответствия)

## Статус и границы

- **Модуль:** `production`
- **Миграция:** `rewrite/server/src/main/resources/db/migration/V120__production.sql` (`CREATE SCHEMA IF NOT EXISTS production;`)
- **Серверный пакет:** `rewrite/server/src/main/kotlin/org/supply/production/`
  - `api/ProductionDtos.kt`
  - `internal/BomExplosionCalculator.kt`
  - `internal/ProductionSupport.kt`
  - `internal/BomService.kt`
  - `internal/BomController.kt`
  - `internal/ProductionService.kt`
  - `internal/ProductionExtrasService.kt`
  - `internal/ProductionController.kt`
- **Серверные тесты:** `rewrite/server/src/test/kotlin/org/supply/production/`
  - `BomExplosionCalculatorTest.kt` (unit: формула разузлования из 07 §Спецификация п.2, пропуск заменителей, запрет `lossPct=100`, циклы родителей и номенклатуры)
  - `ProductionIntegrationTest.kt` (PostgreSQL `supply_rewrite_test`, MockMvc, `@Transactional` с полным откатом)
- **Клиентский модуль:** `rewrite/web/src/features/production/`
  - `productionTypes.ts`
  - `productionApi.ts`
  - `ProductionScreen.tsx`
  - `ProductionScreen.test.tsx`
  - `index.ts`
- **Общие файлы не изменялись** (оставлено интегратору).

## Покрытые ID (02, 07, 08, 09, 19)

### BOM (F049–F067)

| ID | Операция `/api/v1` | Статус | Примечание |
| --- | --- | --- | --- |
| F049 | `POST /api/v1/bom/models` | Реализовано | `bom:create`, `201 Created`, уникальность кода |
| F050 | `GET /api/v1/bom/models` | Реализовано | `bom:read_any`, курсорная пагинация `limit`/`cursor`, фильтры `search`, `active` |
| F051 | `GET /api/v1/bom/models/{id}` | Реализовано | `bom:read_any` |
| F052 | `PUT /api/v1/bom/models/{id}` | Реализовано | `bom:update`, оптимистическая блокировка по `version` (`409 VERSION_CONFLICT`) |
| F053 | `POST /api/v1/bom/models/{id}/revisions` | Реализовано | `bom:create`, `201 Created`, уникальность `(product_model_id, revision_number)` |
| F054 | `GET /api/v1/bom/models/{id}/revisions` | Реализовано | `bom:read_any` |
| F055 | `GET /api/v1/bom/revisions/{id}` | Реализовано | `bom:read_any` |
| F056 | `POST /api/v1/bom/revisions/{id}/copy` | Реализовано | `bom:create`, копирование строк с сохранением связей `parent_line_id` и `substitute_of_line_id` |
| F057 | `POST /api/v1/bom/revisions/{id}/approve` | Реализовано | `bom:approve`, валидация циклов и `lossPct < 100`, оптимистическая блокировка |
| F058 | `POST /api/v1/bom/revisions/{id}/activate` | Реализовано | `bom:approve`, атомарно переводит прежнюю `ACTIVE` ревизию модели в `REPLACED` |
| F059 | `POST /api/v1/bom/revisions/{id}/replace` | Реализовано | `bom:approve` |
| F060 | `POST /api/v1/bom/revisions/{id}/cancel` | Реализовано | `bom:delete_draft` |
| F061 | `GET /api/v1/bom/revisions/{id}/lines` | Реализовано | `bom:read_any` |
| F062 | `POST /api/v1/bom/revisions/{id}/lines` | Реализовано | `bom:update`, только для `DRAFT`, проверка принадлежности родителя/заменителя той же ревизии и отсутствия циклов |
| F063 | `PUT /api/v1/bom/revisions/{id}/lines/{lineId}` | Реализовано | `bom:update`, только для `DRAFT` |
| F064 | `DELETE /api/v1/bom/revisions/{id}/lines/{lineId}` | Реализовано | `bom:update`, только для `DRAFT`, запрет при наличии дочерних/заменителей |
| F065 | `POST /api/v1/bom/revisions/{id}/explode` | Реализовано | `bom:explode`, точный расчёт `BigDecimal` scale 10 `HALF_UP`, исключение `QUARANTINE`/`DEFECT`/`TEMPORARY` из доступного остатка WMS |
| F066 | `GET /api/v1/bom/revisions/{id}/diff` | Реализовано | `bom:read_any`, параметр `otherId` |
| F067 | `GET /api/v1/bom/nomenclature/{id}/where-used` | Реализовано | `bom:read_any` |

### Производство, этапы, экземпляры и отгрузка (F200–F220)

| ID | Операция `/api/v1` | Статус | Примечание |
| --- | --- | --- | --- |
| F200 | `POST /api/v1/production/orders` | Реализовано | `production:manage`, `201 Created`, `Idempotency-Key` через `platform.command`, проверка `APPROVED`/`ACTIVE` ревизии + DB-триггер `guard_order_bom_revision` |
| F201 | `GET /api/v1/production/orders` | Реализовано | `production:read`, курсорная пагинация, фильтры `projectId`, `productModelId`, `status` |
| F202 | `GET /api/v1/production/orders/{id}` | Реализовано | `production:read`, включает этапы и исполнителей |
| F203 | `POST /api/v1/production/orders/{id}/plan` | Реализовано | `production:manage`, `DRAFT -> PLANNED`, оптимистическая блокировка |
| F204 | `POST /api/v1/production/orders/{id}/start` | Реализовано | `production:manage`, `PLANNED -> IN_PROGRESS`, активирует первый `PENDING` этап |
| F205 | `POST /api/v1/production/orders/{id}/hold` | Реализовано | `production:manage`, `IN_PROGRESS -> ON_HOLD` |
| F206 | `POST /api/v1/production/orders/{id}/resume` | Реализовано | `production:manage`, `ON_HOLD -> IN_PROGRESS` |
| F207 | `POST /api/v1/production/orders/{id}/complete` | Реализовано | `production:manage`, `IN_PROGRESS -> COMPLETED`, проверка отсутствия открытых этапов, `actualQuantity in 1..plannedQuantity`, уникальные серийные номера, создание `product_instances` |
| F208 | `POST /api/v1/production/orders/{id}/close` | Реализовано | `production:manage`, `COMPLETED -> CLOSED` |
| F209 | `POST /api/v1/production/orders/{id}/cancel` | Реализовано | `production:manage`, из `DRAFT`/`PLANNED`/`ON_HOLD`, обязательна причина |
| F210 | `GET /api/v1/production/orders/{id}/instances` | Реализовано | `production:read` |
| F211 | `POST /api/v1/production/orders/{id}/stages/{stageId}/start` | Реализовано | `production:manage`, `PENDING -> IN_PROGRESS` |
| F212 | `POST /api/v1/production/orders/{id}/stages/{stageId}/complete` | Реализовано | `production:manage`, `IN_PROGRESS -> COMPLETED` |
| F213 | `POST /api/v1/production/orders/{id}/stages/{stageId}/skip` | Реализовано | `production:manage`, `PENDING -> SKIPPED` |
| F214 | `GET /api/v1/production/instances/{id}` | Реализовано | `production:read`, комплектующие, ПО, испытания, замечания |
| F215 | `POST /api/v1/production/instances/{id}/tests` | Реализовано | `production:manage`, `GOOD`/`NOT_GOOD`, запрет после `SHIPPED`; повторный `GOOD` закрывает предыдущий `NOT_GOOD` с тем же названием |
| F216 | `POST /api/v1/production/instances/{id}/remarks` | Реализовано | `production:manage`, `CRITICAL`/`BLOCKER` автоматически блокирующие, запрет после `SHIPPED` |
| F217 | `POST /api/v1/production/instances/{id}/software` | Реализовано | `production:manage` |
| F218 | `POST /api/v1/production/instances/{id}/remarks/{remarkId}/resolve` | Реализовано | `production:manage` |
| F219 | `POST /api/v1/production/instances/{id}/accept` | Реализовано | `production:manage`, только из `BUILT`, блокируется при открытых блокирующих замечаниях и незакрытых `NOT_GOOD` тестах |
| F220 | `POST /api/v1/production/instances/{id}/ship` | Реализовано | `production:manage`, **только из `ACCEPTED`**, повторная проверка блокирующих замечаний и тестов перед переводом в `SHIPPED` |

### Материалы, инженерные изменения и несоответствия (F190–F199)

| ID | Операция `/api/v1` | Статус | Примечание |
| --- | --- | --- | --- |
| F190 | `GET /api/v1/production/orders/{id}/materials` | Реализовано | `production:read` |
| F191 | `POST /api/v1/production/orders/{id}/materials/init-from-bom` | Реализовано | `production:manage`, разузлование BOM на `plannedQuantity` |
| F192 | `POST /api/v1/production/orders/{id}/materials/{materialId}/allocate` | Реализовано | `production:manage` + `wms:post`, реальный резерв в `wms.reservations`/`wms.allocation`/`wms.balance`, запрет `QUARANTINE`/`DEFECT`/`TEMPORARY` и повторного открытого выделения |
| F193 | `POST /api/v1/production/orders/{id}/materials/{materialId}/consume` | Реализовано | `production:manage`, реальная проводка `wms.posting`/`wms.leg` (`ISSUE`), уменьшение `physical_qty`/`reserved_qty`/`allocation.remaining`, ограничение выделенным количеством, опциональная запись в `instance_components` |
| F194 | `GET /api/v1/production/orders/{id}/engineering-changes` | Реализовано | `production:read` |
| F195 | `POST /api/v1/production/orders/{id}/engineering-changes` | Реализовано | `production:manage`, `201 Created` |
| F196 | `POST /api/v1/production/engineering-changes/{changeId}/decide` | Реализовано | `bom:approve`, оптимистическая блокировка |
| F197 | `GET /api/v1/production/nonconformities` | Реализовано | `production:read`, фильтры `objectType`, `objectId`, `status` |
| F198 | `POST /api/v1/production/nonconformities` | Реализовано | `production:manage`, старт с `REGISTERED`, запись в `nonconformity_history` |
| F199 | `POST /api/v1/production/nonconformities/{id}/transition` | Реализовано | `production:manage`, контроль допустимых переходов, неизменяемый журнал `nonconformity_history` |

### UI (U025, U026)

- `ProductionScreen.tsx`: единый экран с вкладками «Производственные заказы» (фильтр, детали, этапы, материалы, экземпляры, диалог выпуска), «Спецификации (BOM)» (модели, ревизии, разузлование), «Несоответствия», а также диалог карточки экземпляра (испытания, замечания, закрытие замечания, приёмка, отгрузка).

## Схема БД (`V120__production.sql`)

- Схема `production`: `product_models`, `product_revisions`, `bom_lines`, `production_orders`, `production_order_stages`, `production_stage_assignees`, `product_instances`, `instance_components`, `instance_software`, `instance_tests`, `instance_remarks`, `production_order_materials`, `engineering_change_impacts`, `nonconformities`, `nonconformity_history`.
- Составные FK `(parent_line_id, revision_id)` и `(substitute_of_line_id, revision_id)` гарантируют принадлежность родителя и заменителя той же ревизии.
- Частичный уникальный индекс `uq_production_product_revisions_one_active` допускает не более одной `ACTIVE` ревизии на модель.
- Триггер `trg_production_orders_bom_revision_guard` проверяет принадлежность ревизии модели и статус `APPROVED`/`ACTIVE` при создании заказа.
- Триггер `platform.forbid_mutation()` защищает `production.nonconformity_history` от `UPDATE`/`DELETE`.

## Подключение (задачи интегратора)

1. Добавить `production` в `spring.flyway.schemas` в `rewrite/server/src/main/resources/application.yml`.
2. В `rewrite/ops/run_migration_tests.ps1` (при необходимости полного сброса) добавить `DROP SCHEMA IF EXISTS production CASCADE;`.
3. В отдельных миграциях после интеграции добавить отложенные FK:
   - `dms.document_links.product_model_id -> production.product_models(id)`
   - `dms.document_links.bom_revision_id -> production.product_revisions(id)`
   - `planning.project_bom_revisions.bom_revision_id -> production.product_revisions(id)`
4. `ProductionScreen` уже экспортируется из `rewrite/web/src/features/production/ProductionScreen.tsx`; при необходимости заменить заглушку `BomScreen` в `rewrite/web/src/modules/defaultModules.tsx` на переход к вкладке «Спецификации (BOM)».

## Проверки и команды

- Фронтенд:
  - `npm.cmd --prefix rewrite/web test -- --run src/features/production/ProductionScreen.test.tsx` — **PASS** (2/2).
  - `npm.cmd --prefix rewrite/web run build` (`tsc -b && vite build`) — **PASS** (`built in 3.07s`).
- Сервер:
  - `.\gradlew.bat -p rewrite/server test --tests "org.supply.production.*"` (на `127.0.0.1:55439/supply_rewrite_test`) — компиляция пакета `org.supply.production` прошла **без единой ошибки**; запуск тестов заблокирован 4 ошибками компиляции в соседнем пакете `org.supply.chat` (`ConversationService.kt:1209,1211`, `TaskChatService.kt:735,737`), который находится вне границ записи текущего модуля.

## Непроверенное (честно зафиксировано)

- `ProductionIntegrationTest` и `BomExplosionCalculatorTest` не были выполнены из-за блокировки задачи `:compileKotlin` ошибками в `org.supply.chat` (чужой пакет, не изменялся).
- Миграция `V120__production.sql` не применялась к `supply_rewrite_test` (требуется успешный запуск Flyway после исправления `org.supply.chat` и добавления `production` в `spring.flyway.schemas`).
- Отложенные FK из `dms.document_links` и `planning.project_bom_revisions` на таблицы `production` не добавлялись (оставлено интегратору).
- Playwright E2E-прогон U025/U026 в браузере с живым сервером не выполнялся.
