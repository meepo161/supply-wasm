# Approval — вертикальный срез (согласования и делегирование)

## Статус и границы

- **Модуль:** `approval`
- **Миграция:** `rewrite/server/src/main/resources/db/migration/V121__approval.sql` (`CREATE SCHEMA IF NOT EXISTS approval;`)
- **Серверный пакет:** `rewrite/server/src/main/kotlin/org/supply/approval/`
  - `api/ApprovalDtos.kt`
  - `api/ApprovalTargetPort.kt`
  - `internal/ApprovalRepository.kt`
  - `internal/DocumentApprovalTarget.kt` (`dms.documents`)
  - `internal/WriteOffApprovalTarget.kt` (`wms.write_off_orders`)
  - `internal/ApprovalService.kt`
  - `internal/ApprovalController.kt` (`/api/v1/approvals`)
  - `internal/DelegationController.kt` (`/api/v1/delegations`)
- **Серверные тесты:** `rewrite/server/src/test/kotlin/org/supply/approval/`
  - `ApprovalServiceTest.kt` (unit: права, неподдерживаемый `targetType`, несовпадение ключей идемпотентности, обязательность комментария для `REJECT`/`RETURN`, пустая причина отмены, запрет самоделегирования)
  - `ApprovalIntegrationTest.kt` (PostgreSQL `supply_rewrite_test`, MockMvc, `@Transactional` откат: полный жизненный цикл `F006–F016`, `F160–F162`, делегирование, роли, `ALL`/`ANY`, идемпотентность, конфликт версии цели, триггер append-only, `WRITE_OFF` завершение)
- **Клиентский модуль:** `rewrite/web/src/features/approval/`
  - `approvalTypes.ts`
  - `approvalApi.ts`
  - `ApprovalScreen.tsx`
  - `ApprovalScreen.test.tsx`
  - `index.ts`
- **Общие файлы не изменялись** (оставлено интегратору).

## Покрытые ID (02, 07, 08, 09, 19)

| ID | Операция `/api/v1` | Статус | Примечание |
| --- | --- | --- | --- |
| F006 | `POST /api/v1/approvals/templates` | Реализовано | `approvals:manage_templates`, `201 Created`, дубль кода `409 TEMPLATE_CODE_EXISTS`, проверка адаптера `targetType`, проверка активного пользователя/роли |
| F007 | `GET /api/v1/approvals/templates` | Реализовано | Фильтр `targetType`, право `approvals:manage_templates` или `approvals:start` |
| F008 | `GET /api/v1/approvals/templates/{id}` | Реализовано | Карточка шаблона с этапами и согласующими |
| F009 | `POST /api/v1/approvals/routes` | Реализовано | `approvals:start`, `201 Created`, снимок этапов/согласующих, первый этап `ACTIVE`, `Idempotency-Key` (заголовок или тело, несовпадение `400`, другой payload `409 IDEMPOTENCY_CONFLICT`), не более одного `ACTIVE` маршрута (`409 ACTIVE_ROUTE_EXISTS`), уведомления через `platform.notifications` |
| F010 | `GET /api/v1/approvals/routes` | Реализовано | Обязательные параметры `targetType`, `targetId`, проверка чтения через `ApprovalTargetPort` |
| F011 | `GET /api/v1/approvals/my-queue` | Реализовано | Активные маршруты текущего этапа для прямого `USER`, участника `ROLE` и активного делегата (`approval.delegations`), исключая этапы, где пользователь уже голосовал |
| F012 | `GET /api/v1/approvals/routes/{id}` | Реализовано | Карточка маршрута с этапами, согласующими и журналом решений |
| F013 | `POST /api/v1/approvals/routes/{id}/decisions` | Реализовано | `APPROVE` / `REJECT` / `RETURN`, блокировка строки `FOR UPDATE`, проверка `target_version` (`409 TARGET_VERSION_CONFLICT`), запрет повторного голоса (`409 ALREADY_DECIDED`), обязательный комментарий для `REJECT`/`RETURN`, учёт делегирования и ролей, политика `ALL`/`ANY`, атомарный переход этапа/вызов `completeApproval`, аудит и уведомления |
| F014 | `POST /api/v1/approvals/routes/{id}/cancel` | Реализовано | `approvals:cancel`, обязательная причина, отмена открытых этапов и маршрута |
| F015 | `POST /api/v1/approvals/routes/{id}/stages/{stageId}/assignees` | Реализовано | `approvals:assign`, добавление `USER`/`ROLE` на этап `PENDING` или `ACTIVE`, аудит |
| F016 | `DELETE /api/v1/approvals/routes/{id}/stages/{stageId}/assignees/{assigneeId}` | Реализовано | `approvals:assign`, запрет удаления последнего согласующего (`400`) и согласующего с решением (`409 ASSIGNEE_HAS_DECISION`), автозавершение `ACTIVE`+`ALL` этапа при удалении последнего не проголосовавшего |
| F160 | `GET /api/v1/delegations` | Реализовано | Список делегирований, где пользователь — `delegator` или `delegate` |
| F161 | `POST /api/v1/delegations` | Реализовано | `201 Created`, запрет самоделегирования, проверка активности замещающего, проверка `endsAt > now` и `endsAt > startsAt`, аудит |
| F162 | `POST /api/v1/delegations/{id}/revoke` | Реализовано | Отзыв только автором (`delegator_id`), установка `active = false`, `revoked_at`, аудит |

## Схема БД (`V121__approval.sql`)

- Схема `approval`: `approval_templates`, `approval_template_stages`, `approval_template_assignees`, `approval_routes`, `approval_route_stages`, `approval_route_assignees`, `approval_decisions`, `delegations`.
- Триггер неизменяемости: `platform.forbid_mutation()` на `approval.approval_decisions`.
- Частичный уникальный индекс: `idx_approval_routes_active_target` (`WHERE status = 'ACTIVE'`).
- Идемпотентный уникальный индекс: `idx_approval_routes_idempotency` (`(started_by, idempotency_key) WHERE idempotency_key IS NOT NULL`).
- Допустимые `target_type` в CHECK (как в `V40`): `'DEMAND'`, `'WRITE_OFF'`, `'PURCHASE_ORDER'`, `'DOCUMENT'`, `'PRODUCTION_ORDER'`.

## Подключение (задачи интегратора)

1. Добавить `approval` в `spring.flyway.schemas` в `rewrite/server/src/main/resources/application.yml`.
2. В `rewrite/ops/run_migration_tests.ps1` (при необходимости полного сброса) добавить `DROP SCHEMA IF EXISTS approval CASCADE;`.
3. В `rewrite/web/src/modules/defaultModules.tsx` зарегистрировать маршрут `/approvals` с компонентом `ApprovalScreen` из `../features/approval` (или встроить в экран уведомлений/профиля/документов).
4. После появления схем `procurement` (`demands`, `purchase_orders`) и `production` (`production_orders`) зарегистрировать соответствующие реализации Spring-бинов `org.supply.approval.api.ApprovalTargetPort`.
5. При необходимости добавить отложенный FK `wms.write_off_orders.approval_route_id -> approval.approval_routes(id)` отдельной миграцией (помечен в `V4__wms_schema.sql:1484`).

## Проверки и команды

- Фронтенд:
  - `npm.cmd --prefix rewrite/web test -- --run src/features/approval/ApprovalScreen.test.tsx` — **PASS** (3/3).
  - `npm.cmd --prefix rewrite/web run build` (`tsc -b && vite build`) — см. результат ниже (PASS).
- Сервер:
  - `.\gradlew.bat -p rewrite/server test --tests "org.supply.approval.*"` — **BLOCKED** ошибкой компиляции в соседнем пакете `rewrite/server/src/main/kotlin/org/supply/chat/internal/TaskChatService.kt:735` (вне границ модуля `approval`, не изменялось). В файлах `org.supply.approval.*` ошибок компиляции нет.

## Непроверенное (честно зафиксировано)

- Запуск `ApprovalServiceTest` и `ApprovalIntegrationTest` через Gradle/PostgreSQL `supply_rewrite_test` (127.0.0.1:55439) не выполнен из-за ошибки компиляции в соседнем пакете `org.supply.chat.internal.TaskChatService.kt:735`.
- Адаптеры `ApprovalTargetPort` для `DEMAND`, `PURCHASE_ORDER`, `PRODUCTION_ORDER` не реализованы, так как соответствующие таблицы ещё не созданы в `rewrite/server`; при запросе таких типов сервер корректно возвращает `400` (`targetType: no_adapter`).
- E2E-прогон Playwright в браузере с живым сервером не выполнялся (покрыто Vitest unit/component тестами и сборкой `tsc -b && vite build`).
