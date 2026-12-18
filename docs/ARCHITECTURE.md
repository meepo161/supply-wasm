# Архитектура

Документ описывает архитектуру системы supply-wasm: разделение на клиент и сервер, внутренние слои, модель данных, realtime-подсистему и инфраструктурные компоненты.

## 1. Обзор

```mermaid
flowchart LR
    subgraph Browser["Браузер"]
        UI["Compose UI<br/>(Wasm / JS)"]
        VM["ViewModel / репозитории"]
        UI --> VM
    end

    subgraph Server["Сервер (Ktor, JVM)"]
        R["routes"] --> S["services"]
        S --> REP["repositories"]
        WS["WebSocket-каналы<br/>+ event bus"]
    end

    subgraph Infra["Инфраструктура"]
        PG[(PostgreSQL)]
        FS[("Файловое<br/>хранилище")]
        LLM["LLM<br/>(Ollama-совместимый)"]
        PUSH["Web Push"]
    end

    VM -->|"HTTP JSON /api"| R
    VM <-->|"WebSocket"| WS
    REP --> PG
    S --> FS
    S --> LLM
    S --> PUSH
```

Клиент и сервер общаются по HTTP (JSON, базовый путь `/api`) и WebSocket. Общие DTO живут в модуле `:core` и используются обеими сторонами — контракт данных единый и проверяется компилятором.

## 2. Модули Gradle

| Модуль | Назначение |
| --- | --- |
| `:core` | DTO и общая логика (например, разбор текста счёта), сериализация kotlinx.serialization |
| `:app:shared` | Весь клиент: экраны (Compose), ViewModel, HTTP/WS-клиенты, тема; таргеты `wasmJs` и `js` |
| `:app:webApp` | Точка входа веб-приложения; webpack dev server (порт 8081) |
| `:app:un7datagrid` | Библиотека таблицы данных для Compose Web |
| `:server` | Ktor-приложение: routes, services, repositories, realtime, миграции Flyway |
| `buildSrc` | Задачи Gradle: `flywayMigrate`, `generateJooq` |

## 3. Клиент

- **UI:** Compose Multiplatform; таргеты Wasm (основной) и JS (фолбэк для устаревших браузеров). Исходники общие, платформенные вкрапления минимальны.
- **Состояние:** экраны построены на ViewModel + UiState (MVI-подобный поток: события → состояние → отрисовка).
- **Навигация:** боковое меню сгруппировано («Работа», «Ресурсы», «Служебное»); видимость разделов определяется правами пользователя (`NavigationDestination.isVisibleTo`).
- **Слой данных:** репозитории-клиенты инкапсулируют REST-вызовы и WebSocket-подписки; дубликаты запросов отсекаются (`DedupedRepositories`).
- **Тема и компоненты:** `ui/theme` — фирменные кнопки, фильтры, статусные метки, таблицы; единые правила отображения статусов и приоритетов.
- **Настройки пользователя** (плотные таблицы, звук уведомлений и т.п.) хранятся локально (`UserPreferences`).

## 4. Сервер

### 4.1. Конвейер Ktor

Плагины и перехватчики в порядке обработки запроса:

1. **Koin** — внедрение зависимостей (`di/AppModule`).
2. **SessionContextPlugin** (`plugins/SessionAuth`) — разбор сессионной куки `erp_session`, контекст текущего пользователя, `requirePermission(resource, action)`.
3. **WebSockets** — realtime-каналы.
4. **HTTP** (`plugins/HTTP`) — CORS со списком разрешённых источников.
5. **X-Request-Id** — каждый ответ несёт идентификатор запроса (или генерирует новый); он попадает в логи через MDC.
6. **StatusPages** (`plugins/StatusPage`) — единый формат ошибок (см. [API.md](API.md#ошибки)).
7. **Routing** (`plugins/Routing`) — подключение всех route-модулей и WebSocket-роутов.

### 4.2. Слои

```
route/       — HTTP-эндпоинты: валидация входа, вызов service, маппинг в DTO
service/     — бизнес-логика: права, статусы, транзакции, аудит, события
repository/  — доступ к данным через jOOQ DSLContext (SQL-диалект PostgreSQL)
```

- **DI:** Koin-модуль `appModule(config)` собирает DataSource (HikariCP, пул 2–10 соединений), DSLContext (jOOQ, транзакции `ThreadLocalTransactionProvider`), репозитории и сервисы.
- **Аудит:** сервисы пишут записи об ответственных действиях через `AuditService`.
- **Файлы:** `FileStorage` (реализация `LocalFileStorage`, каталог `ERP_STORAGE_PATH`) хранит вложения и версии документов.

### 4.3. Конфигурация

`server/src/main/resources/application.conf` (переопределяется переменными окружения — см. [DEVELOPMENT.md](DEVELOPMENT.md#переменные-окружения)): порт, подключение к БД, TTL и имя сессионной куки, разрешённые источники CORS, каталог файлов, параметры LLM-ассистента.

## 5. Модель данных

Схема управляется миграциями Flyway (`server/src/main/resources/db/migration/V<N>__<имя>.sql`, на текущий момент V1–V47). Код jOOQ генерируется по схеме задачей `:server:generateJooq`.

Ключевые предметные области:

| Область | Основные сущности |
| --- | --- |
| Идентификация | users, departments, roles, permissions, sessions, audit |
| Проекты | projects, members, stages, milestones, risks, history, change requests |
| Задачи | tasks, dependencies, acceptance, chat workspace |
| Коммуникации | chat messages, conversations, threads, reactions, event log |
| НСИ | nomenclature, categories, barcodes, analogs, unit conversions |
| BOM | models, revisions, lines, project/product links |
| Снабжение | demands, supplier offers, purchase orders, deliveries, supplier invoices, claims |
| WMS | warehouses, locations, receipts, transfers, issues, write-offs, inventories, stock, movements, serials, reservations |
| Производство | orders, routes, stages, materials, instances, engineering changes |
| Документы | documents, versions, templates, attachments |
| Согласования | approvals и цели согласований (adapters) |
| Уведомления | notifications, push subscriptions |

Принципы: идемпотентность повторных операций (чат, потребности), запрет «тихого» перезаписывания истории, складские проводки атомарны с изменением остатков.

## 6. Realtime-подсистема

Каждый источник событий — свой event bus (`realtime/*EventBus`) и свой WebSocket-роут:

| Канал | Назначение |
| --- | --- |
| `/api/tasks/{taskId}/chat` | Сообщения чата задачи |
| `/api/conversations/{conversationId}` | Сообщения беседы |
| `/api/notifications` | Персональные уведомления |
| `/api/erp-events` | События ERP (изменения сущностей) |
| `/api/presence` | Присутствие пользователей (online/offline) |

`ErpMutationEventPlugin` транслирует мутации (создание/изменение задач, заказов, поставок и т.д.) в шину ERP-событий; клиент обновляет открытые экраны без перезагрузки. `PresenceRegistry` ведёт реестр подключений. Уведомления из шины дополнительно доставляются в web push (`PushService` → `PushTransport`).

## 7. Безопасность

- **Аутентификация:** сессионная кука (`erp_session`, TTL 480 минут по умолчанию), пароли хранятся хешами (`PasswordHasher`).
- **Авторизация:** RBAC `ресурс:действие` + область (own/any); `requirePermission` на каждом защищённом эндпоинте.
- **Защита от злоупотреблений:** `LoginThrottleService` (перебор паролей), `MessageRateLimiter` (флуд сообщений).
- **CORS:** только явно разрешённые источники (`ERP_ALLOWED_ORIGINS`); флаг `cookieSecure` для продакшена.
- **Аудит:** журнал действий пользователей.
- **Ошибки:** детали внутренних ошибок не утекают клиенту (StatusPages отдаёт нормализованный `ApiError`).

## 8. AI-ассистент

- `LlmProvider` обращается к Ollama-совместимому HTTP API (`ERP_ASSISTANT_BASE_URL`, модель по умолчанию `qwen3.5:9b`).
- `AssistantService` ведёт диалоги (персистентность в БД), применяет сценарии (`AssistantPlaybooks`), извлекает текст из файлов (`AssistantFileExtractor`).
- Ассистент может подготовить черновик операции, который пользователь подтверждает (`/api/assistant/confirm-draft`) — финальные изменения всегда делает человек.

## 9. Развёртывание и инфраструктура

- **PostgreSQL 16** — через `docker-compose.yml` локально; в проде — управляемый сервер БД.
- **Сервер** — единый JVM-процесс (`:server:run` / `java -jar`); настройки только через конфиг и переменные окружения.
- **Клиент** — статическая сборка (Wasm/JS + ресурсы), раздаётся любым статическим сервером или средствами Ktor.
- **CI** (`.github/workflows/ci.yml`): сборка сервера и Wasm-клиента + полный прогон тестов с сервисом PostgreSQL.

Подробности запуска — в [DEVELOPMENT.md](DEVELOPMENT.md).
