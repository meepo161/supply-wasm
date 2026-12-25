# DMS — вертикальный срез (документы, версии, файлы, связи, шаблоны)

## Статус и границы

- **Модуль:** `dms`
- **Миграция:** `rewrite/server/src/main/resources/db/migration/V112__dms.sql` (`CREATE SCHEMA IF NOT EXISTS dms;`)
- **Серверный пакет:** `rewrite/server/src/main/kotlin/org/supply/dms/`
  - `api/DmsDtos.kt`
  - `internal/DmsBlobStorage.kt`
  - `internal/DmsRepository.kt`
  - `internal/DmsService.kt`
  - `internal/DmsController.kt`
- **Серверные тесты:** `rewrite/server/src/test/kotlin/org/supply/dms/`
  - `DmsBlobStorageTest.kt` (unit)
  - `DmsIntegrationTest.kt` (PostgreSQL `supply_rewrite_test`, MockMvc, откат транзакции)
- **Клиентский модуль:** `rewrite/web/src/features/dms/`
  - `dmsTypes.ts`
  - `dmsApi.ts`
  - `DmsScreen.tsx`
  - `DmsScreen.test.tsx`
  - `index.ts`
- **Общие файлы не изменялись** (оставлено интегратору).

## Покрытые ID (02, 07, 08, 09, 19)

| ID | Операция `/api/v1` | Статус | Примечание |
| --- | --- | --- | --- |
| F004 | `GET /api/v1/document-templates` | Реализовано | Список шаблонов документов |
| F005 | `POST /api/v1/document-templates` | Реализовано | Создание шаблона (`documents:manage`, `201 Created`, дубль кода `409`) |
| F129 | `POST /api/v1/documents` | Реализовано | Создание карточки (`201 Created`, `Idempotency-Key` через `platform.command`, `409 IDEMPOTENCY_CONFLICT`) |
| F130 | `GET /api/v1/documents` | Реализовано | Курсорная пагинация (`limit` 1..200, `cursor`, `sort`), фильтры (`status`, `docType`, `confidentiality`, `search`), видимость по `confidentiality` / `ownerId` / `documents:read_any` |
| F131 | `GET /api/v1/documents/{id}` | Реализовано | Карточка с версиями и связями (`404` для скрытых документов) |
| F132 | `POST /api/v1/documents/{id}/update` | Реализовано | Оптимистическая блокировка по `version` (`409 VERSION_CONFLICT`) |
| F133 | `POST /api/v1/documents/{id}/versions` | Реализовано | `multipart/form-data`, `platform.blob` (`READY`) + `dms.document_files`, сериализация `version_number` через `FOR UPDATE`, `changeReason` обязателен для v2+, лимит 25 МБ, запрет исполняемых файлов (`415`) |
| F134 | `POST /api/v1/documents/{id}/versions/{versionId}/approve` | Реализовано | `DRAFT -> APPROVED`, право `documents:approve`, оптимистическая блокировка |
| F135 | `POST /api/v1/documents/{id}/versions/{versionId}/activate` | Реализовано | Атомарно: прежняя `ACTIVE -> REPLACED`, целевая `APPROVED -> ACTIVE`, обновление `documents.current_version_id` и `status=ACTIVE`, право `documents:activate` |
| F136 | `POST /api/v1/documents/{id}/versions/{versionId}/cancel` | Реализовано | `DRAFT -> CANCELLED`, владелец или `documents:manage`, оптимистическая блокировка |
| F137 | `POST /api/v1/documents/{id}/links` | Реализовано | Связи `PROJECT`, `TASK`, `PRODUCT_MODEL`, `BOM_REVISION`, `DEMAND`, `NOMENCLATURE`; дубликат `409 LINK_ALREADY_EXISTS`; проверка существования и доступа для существующих таблиц |
| F138 | `DELETE /api/v1/documents/{id}/links/{linkId}` | Реализовано | Удаление связи без удаления документа и файла |
| F139 | `GET /api/v1/document-versions/{versionId}/download` | Реализовано | Бинарное скачивание с `Content-Disposition: attachment`, `X-Content-Type-Options: nosniff`, проверка прав на каждом запросе, запись в `dms.document_download_log` и `platform.audit_log` |
| F158 | `GET /api/v1/documents/templates` | Реализовано | Алиас списка шаблонов |
| F159 | `POST /api/v1/documents/templates` | Реализовано | Алиас создания шаблона |
| U027 | Экран «Документ» | Реализовано | Реестр, фильтры, пагинация, карточка, версии, загрузка, переходы, история, скачивание, связи, журнал скачиваний, шаблоны |

Дополнительно реализованы чтения для UI:
- `GET /api/v1/documents/{id}/versions/{versionId}/history`
- `GET /api/v1/documents/{id}/downloads`

## Схема БД (`V112__dms.sql`)

- Схема `dms`: `document_files` (ссылка `blob_id -> platform.blob(id)`), `documents`, `document_versions`, `document_links`, `document_version_history`, `document_download_log`, `document_templates`.
- Отложенные межсхемные FK (помечены комментариями `-- Deferred FK`):
  - `dms.document_links.product_model_id -> production.product_models(id)`
  - `dms.document_links.bom_revision_id -> production.product_revisions(id)`
  - `dms.document_links.demand_id -> procurement.demands(id)`
- Триггеры неизменяемости:
  - `platform.forbid_mutation()` на `dms.document_files`, `dms.document_version_history`, `dms.document_download_log`
  - `dms.guard_approved_version()` на `dms.document_versions` (запрет изменения контента и недопустимых переходов статусов)

## Подключение (задачи интегратора)

1. Добавить `dms` в `spring.flyway.schemas` в `rewrite/server/src/main/resources/application.yml` и (при необходимости) задать `supply.dms.storage-dir`.
2. В `rewrite/ops/run_migration_tests.ps1` (если требуется полный сброс схем) добавить `DROP SCHEMA IF EXISTS dms CASCADE;`.
3. В `rewrite/web/src/modules/defaultModules.tsx` заменить заглушку `DocumentsScreen` на `DmsScreen` из `../features/dms`.
4. В `org.supply.catalog.internal.CatalogService` подключить реальный запрос документов по `dms.document_links.nomenclature_id` вместо заглушки `emptyList()` (F179).
5. После появления схем `production` и `procurement` добавить отложенные FK в отдельной миграции.
6. Добавить в `dms.document_links` проверку существования `PRODUCT_MODEL`, `BOM_REVISION`, `DEMAND` после появления соответствующих таблиц.

## Проверки и команды

- Фронтенд:
  - `npm.cmd --prefix rewrite/web test -- --run src/features/dms/DmsScreen.test.tsx` — **PASS** (3/3).
  - `npm.cmd --prefix rewrite/web run build` (`tsc -b && vite build`) — **PASS**.
- Сервер:
  - `.\gradlew.bat -p rewrite/server test --tests "org.supply.dms.*"` — статус см. в итоговом отчёте запуска (в момент первого прогона сборка блокировалась ошибками компиляции в соседнем пакете `org.supply.wms`).

## Непроверенное (честно зафиксировано)

- Отложенные FK и проверка существования целей `PRODUCT_MODEL`, `BOM_REVISION`, `DEMAND` не проверены, так как соответствующие схемы/таблицы ещё не созданы в `rewrite/server`.
- Полный Playwright E2E-прогон (`U027`) в браузере с живым сервером не выполнялся (проверен unit/component уровень Vitest и сборка Vite/TS).
- Сквозная интеграция с модулем `approval` (маршруты согласования документа) и вкладкой документов в карточке номенклатуры (`CatalogService`, F179) оставлена интегратору.
