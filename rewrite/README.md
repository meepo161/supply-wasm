# Новая ERP (`rewrite/`)

Изолированная разработка целевой версии ERP по утверждённой спецификации `docs/rewrite/00–19`.
Исходная ERP (`server/`, `core/`, `app/`), `docs/rewrite/`, реальные БД и корневая конфигурация **не изменяются**.

## Структура

- `rewrite/server/` — бэкенд: Kotlin, JVM 17, Spring Boot 3.4 MVC, jOOQ, Flyway, PostgreSQL, `/api/v1` (по [09](../docs/rewrite/09_API_SPECIFICATION.md)).
- `rewrite/web/` — фронтенд: React 18, TypeScript, Vite, MUI, React Query, Vitest, русская UI (по [08](../docs/rewrite/08_UI_UX_SPECIFICATION.md)).
- `rewrite/ops/` — локальный `docker-compose.yml` и SQL-проверки миграций.
- `rewrite/tests/` — реестр трассируемости 457 ID (`F001–F423`, `B001–B004`, `U001–U030`), проверки паритета, unit-тесты и smoke-скрипт API.
- `rewrite/PLAN.md` — статус этапов `P0–P9` и сводка реестра.
- `rewrite/LOCAL_TEST.md` — параметры текущего изолированного стенда PostgreSQL.

## Изолированная тестовая БД

Текущий стенд (только синтетические данные):

- Host / Port: `127.0.0.1:55439`
- Database: `supply_rewrite_test`
- User / Password: `supply_test` / `supply_test`

Переменные окружения сервера (`rewrite/server/src/main/resources/application.yml` уже согласован с этими defaults):

```powershell
$env:SUPPLY_DB_URL = "jdbc:postgresql://127.0.0.1:55439/supply_rewrite_test"
$env:SUPPLY_DB_USER = "supply_test"
$env:SUPPLY_DB_PASSWORD = "supply_test"
$env:SUPPLY_PORT = "8091"
$env:SUPPLY_FLYWAY_ENABLED = "true"
$env:SUPPLY_BOOTSTRAP_ENABLED = "true"
```

> **Важно:** миграции в общей тестовой БД применяет **только Flyway сервера**. Не запускайте второй экземпляр PostgreSQL на порту `55439` и не трогайте системный PostgreSQL или реальные БД.

## Основные команды

### Сервер (`rewrite/server`)

```powershell
# Сборка и тесты
.\gradlew.bat -p rewrite/server test --no-daemon
.\gradlew.bat -p rewrite/server build --no-daemon

# Запуск сервера на http://127.0.0.1:8091
.\gradlew.bat -p rewrite/server bootRun --no-daemon
```

### Веб-клиент (`rewrite/web`)

```powershell
# Установка зависимостей (один раз)
Push-Location rewrite/web; npm.cmd install; Pop-Location

# Проверка типов и сборка
npm.cmd --prefix rewrite/web run typecheck
npm.cmd --prefix rewrite/web run build

# Unit/UI-тесты (Vitest)
npm.cmd --prefix rewrite/web test

# Режим разработки (прокси /api и /health -> http://localhost:8091)
npm.cmd --prefix rewrite/web run dev
```

### Проверки `rewrite/tests`

```powershell
# Unit-тесты реестра, сравнения и синтетических сценариев
python -m unittest discover -s rewrite/tests/unit -v

# Автопроверка целостности реестра 457 ID (P0/P2)
python rewrite/tests/scripts/check_parity.py

# Smoke-тесты живого API на http://127.0.0.1:8091
python rewrite/tests/smoke/smoke_api_8091.py
```

## Механизм регистрации UI-модулей

UI-оболочка использует единый реестр модулей в `rewrite/web/src/modules/`:

- `types.ts` — интерфейс `UiModuleDefinition` (`id`, `label`, `shortLabel`, `path`, `group`, `anyPermissions`, `showInBottomNav`, `order`, `renderIcon`, `renderScreen`).
- `registry.ts` — функции `registerUiModule`, `registerUiModules`, `getUiModuleById`, `getRegisteredUiModules`, `getAccessibleUiModules`.
- `defaultModules.tsx` — регистрация 13 базовых разделов (`home`, `tasks`, `projects`, `chat`, `wms`, `production`, `bom`, `demands`, `documents`, `analytics`, `notifications`, `profile`, `admin`).

`App.tsx` и `AppShell.tsx` берут экраны и иконки из реестра без жёсткого `switch`. Чтобы заменить заглушку на рабочий экран доменного модуля, зарегистрируйте новое описание с тем же `id` через `registerUiModule(...)`. Сопоставление прав (`auth/permissions.ts`) поддерживает маски `*`, `*:*`, `<resource>:*`, `*:<action>`, что соответствует серверному `SubjectPrincipal.hasPermission`.

## Правила SQL-миграций

Подробные правила находятся в [rewrite/server/src/main/resources/db/migration/README.md](server/src/main/resources/db/migration/README.md).

## Контракты входа и CSRF (согласовано)

- `GET /health` — проверка состояния БД (`200 ok` / `503 degraded`).
- `GET /api/v1/admin/bootstrap-status` — нужна ли первичная инициализация администратора.
- `POST /api/v1/admin/bootstrap` — создание первого администратора (роль `ADMIN`, право `*:*`).
- `POST /api/v1/auth/login` — вход, установка HttpOnly cookie `erp_session` и читаемой cookie `erp_csrf`.
- `GET /api/v1/auth/me` — текущий пользователь и его права.
- `POST /api/v1/auth/password` — смена пароля с ротацией сессии (ответ `ApiResponse<LoginResponse>`).
- `POST /api/v1/auth/logout` — отзыв серверной сессии и очистка cookie.
- Для изменяющих запросов с сессией клиент передаёт заголовок `X-CSRF-Token` из cookie `erp_csrf`.

## Честно зафиксированное непроверенное

- Эталонные снимки старой ERP (`rewrite/tests/parity/`) ещё не сняты; 0/457 ID подтверждено live-сравнением.
- Доменные экраны (`wms`, `production`, `bom`, `demands`, `projects`, `tasks`, `chat`, `documents`, `analytics`, `admin`) в `rewrite/web` пока являются каркасом/заглушками до реализации соответствующих API в `rewrite/server`.
- Полноценные браузерные Playwright E2E-сценарии `U001–U030` не запускались.
