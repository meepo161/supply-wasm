# Руководство разработчика

Как собрать, запустить, протестировать и развивать supply-wasm.

## 1. Требования

| Инструмент | Версия | Зачем |
| --- | --- | --- |
| JDK | 21 (Temurin) | сборка сервера и клиента (Gradle) |
| Docker | любой актуальный | PostgreSQL 16 для локальной разработки |
| Python | 3.x | демо-данные и нагрузочные скрипты |
| Браузер | современный (Chrome/Edge/Firefox/Safari) | Wasm-клиент; старые браузеры — через JS-таргет |

Node.js отдельно ставить не нужно: Kotlin/JS поднимает собственный toolchain (lock-файлы в `kotlin-js-store/`).

## 2. Первый запуск

```bash
# 1. PostgreSQL 16 (порт 5434, база erp / пользователь erp / пароль erp)
docker compose up -d

# 2. Миграции схемы
./gradlew :server:flywayMigrate

# 3. Сервер (http://localhost:8080)
./gradlew :server:run

# 4. Веб-клиент, отдельный терминал (http://localhost:8081)
./gradlew :app:webApp:wasmJsBrowserDevelopmentRun

# 5. Демо-данные на ПУСТУЮ базу (опционально)
python scripts/seed_demo.py http://localhost:8080
```

Учётные записи демо: `demo.admin`, `volkov` (PM), `lebedev`, `kuznetsova` (конструкторы), `sidorova` (снабженец), `orlov` (начальник снабжения), `ivanov` (кладовщик), `belov` (мастер цеха), `zaitseva` (ОТК). Пароль — `Demo-ERP-2026!` (или `ERP_DEMO_PASSWORD`).

## 3. Переменные окружения

| Переменная | По умолчанию | Назначение |
| --- | --- | --- |
| `PORT` | 8080 (сервер), 8081 (клиент) | порт HTTP |
| `ERP_DB_URL` | `jdbc:postgresql://localhost:5434/erp` | подключение к БД |
| `ERP_DB_USER` | `erp` | пользователь БД |
| `ERP_DB_PASSWORD` | `erp` | пароль БД |
| `ERP_ALLOWED_ORIGINS` | `http://localhost:8080,http://localhost:8081,http://localhost:8090,http://localhost:8091` | разрешённые источники CORS |
| `ERP_COOKIE_SECURE` | `false` | `true` в проде (HTTPS) |
| `ERP_STORAGE_PATH` | `./.local/storage` | каталог файлового хранилища |
| `ERP_ASSISTANT_ENABLED` | `true` | включить AI-ассистента |
| `ERP_ASSISTANT_BASE_URL` | `http://127.0.0.1:11434` | Ollama-совместимый LLM API |
| `ERP_ASSISTANT_MODEL` | `qwen3.5:9b` | модель LLM |
| `ERP_ASSISTANT_TIMEOUT_SECONDS` | `120` | таймаут запроса к LLM |
| `ERP_DEMO_PASSWORD` | `Demo-ERP-2026!` | пароль демо-пользователей (seed) |

## 4. Основные команды Gradle

| Команда | Что делает |
| --- | --- |
| `./gradlew :server:run` | запуск сервера (Ktor, порт 8080) |
| `./gradlew :server:test` | тесты сервера |
| `./gradlew :server:flywayMigrate` | применение миграций БД |
| `./gradlew :server:generateJooq` | генерация классов jOOQ по схеме (сам вызывает миграции) |
| `./gradlew :app:webApp:wasmJsBrowserDevelopmentRun` | dev-сервер клиента (Wasm, порт 8081) |
| `./gradlew :app:webApp:jsBrowserDevelopmentRun` | dev-сервер клиента (JS) |
| `./gradlew :app:shared:wasmJsTest` | тесты клиента (Wasm) |
| `./gradlew :app:shared:jsTest` | тесты клиента (JS) |
| `./gradlew :server:compileKotlin :app:shared:compileKotlinWasmJs` | быстрая проверка компиляции (как в CI) |

## 5. База данных и миграции

- Миграции — файлы `server/src/main/resources/db/migration/V<N>__<имя>.sql` в стиле Flyway.
- **Правила:** применённые миграции не редактируются — только новые; имя числа `N` больше всех существующих; изменения схемы сопровождаются регенерацией jOOQ (`:server:generateJooq`).
- Локальные данные PostgreSQL лежат в `./.local/postgres/data` (том docker-compose).

## 6. Скрипты

| Скрипт | Назначение |
| --- | --- |
| `scripts/seed_demo.py` | демо-данные через HTTP API на пустую базу (администратор, роли, сотрудники, склады, данные всех разделов). **Не запускать на рабочей базе.** |
| `scripts/seed_blind_test.py` | данные для слепого тестирования интерфейса |
| `scripts/load_smoke.ps1` | нагрузочный smoke-скрипт (PowerShell) |

## 7. Тесты

- **Сервер** — JUnit (`kotlin-test`), поднимают схему в тестовой БД; около 50 тестовых классов: права, складские проводки, согласования, чаты, закупки и т.д.
- **Клиент** — общие тесты в `app/shared` (`commonTest`, `webTest`): ViewModel, репозитории, UI-логика; прогоняются на обоих таргетах (`wasmJsTest`, `jsTest`).
- **CI** (`.github/workflows/ci.yml`) на каждый push/PR: Java 21 + PostgreSQL 16 сервис → компиляция сервера и Wasm-клиента → `:server:test`, `:app:shared:wasmJsTest`, `:app:shared:jsTest`.

Перед отправкой изменений локально:

```bash
./gradlew :server:test :app:shared:wasmJsTest :app:shared:jsTest
```

## 8. Соглашения по коду

1. **DTO — в `:core`.** Контракт клиента и сервера один; сериализация — kotlinx.serialization, имена полей — camelCase.
2. **Сервер — три слоя:** `route` (HTTP) → `service` (бизнес-логика, права, аудит) → `repository` (jOOQ). Роуты не пишут SQL, репозитории не принимают решений о правах.
3. **Права** — формат `ресурс:действие`; новые операции получают право и проверку `requirePermission` на сервере.
4. **Аудит** — любое критичное изменение (права, пользователи, проведение документов) проходит через `AuditService`.
5. **События** — изменения, видимые другим пользователям, публикуются в соответствующий event bus (ERP-события, чаты, уведомления).
6. **Идемпотентность** — операции с повторной отправкой (сообщения чата, потребности) принимают ключ идемпотентности.
7. **UI** — экраны используют компоненты `ui/theme` (кнопки, фильтры, статусные метки) и показывают статус текстом, а не только цветом.
8. **Комментарии и имена** — на русском/английском по существу; код самодокументируемый.

## 9. Как добавить новый модуль (чек-лист)

1. DTO в `core/.../dto/<Модуль>Dtos.kt`.
2. Миграция Flyway (если нужна схема) → `./gradlew :server:generateJooq`.
3. `repository/<Модуль>Repository.kt` (jOOQ).
4. `service/<Модуль>Service.kt` (права, аудит, бизнес-правила).
5. `route/<Модуль>Routes.kt` + подключение в `plugins/Routing.kt`.
6. DI-регистрация в `di/AppModule.kt`.
7. Клиент: репозиторий/методы API-клиента, ViewModel, экран в `app/shared/.../ui/<модуль>/`, пункт `NavigationDestination` с нужными правами.
8. Тесты: серверные (service/route) и клиентские (ViewModel).
9. Обновить [API.md](API.md) и статусы в [TZ.md](TZ.md).

## 10. Отладка

- Каждый ответ сервера содержит `X-Request-Id` — он же в логах (`requestId` в MDC).
- `GET /api/health` — проверка живости и подключения к БД; `GET /api/openapi.json` — минимальная спецификация API.
- WebSocket-каналы можно смотреть любым WS-клиентом с сессионной кукой.
- Файлы вложений хранятся в `ERP_STORAGE_PATH` (по умолчанию `./.local/storage`).
