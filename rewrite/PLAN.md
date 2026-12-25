# План переноса ERP (`rewrite/`)

Основание: утверждённая спецификация `docs/rewrite/00–19`, этапы [14_IMPLEMENTATION_ROADMAP.md](../docs/rewrite/14_IMPLEMENTATION_ROADMAP.md), порядок работы [18_AGENT_EXECUTION_GUIDE.md](../docs/rewrite/18_AGENT_EXECUTION_GUIDE.md), стратегия проверок [12_TESTING_STRATEGY.md](../docs/rewrite/12_TESTING_STRATEGY.md), контракты [09_API_SPECIFICATION.md](../docs/rewrite/09_API_SPECIFICATION.md).

## Жёсткие ограничения

- Работа ведётся **только внутри `rewrite/`**. Исходная ERP (`server/`, `core/`, `app/`), `docs/rewrite/`, реальные БД и корневая конфигурация не изменяются.
- Стек: Kotlin JVM 17, Spring Boot MVC, jOOQ, Flyway, PostgreSQL (`rewrite/server`, запуск через корневой `gradlew.bat -p rewrite/server`); React, TypeScript, MUI (`rewrite/web`, запуск через `npm.cmd --prefix rewrite/web`).
- Контракт API: `/api/v1` по `09`, русская UI.
- БД тестов: **только изолированная `supply_rewrite_test`** на отдельном порту, **только синтетические данные**.
- Целевой локальный порт для API smoke-тестов: `http://127.0.0.1:8091`.
- Без публикаций, деплоя и коммитов.
- **Правило честности:** ни один ID из `19_TRACEABILITY_MATRIX.md` (всего **457**: `F001–F423`, `B001–B004`, `U001–U030`) не помечается готовым/`VERIFIED` без протокола `T-<ID>`, доказательства `rewrite/tests/parity/<ID>/<case>/manifest.json` и нулевого необъяснённого diff.

## Этапы P0–P9 и текущий статус

|Этап|После|Описание (14)|Статус|Фактические артефакты / примечания|
|---|---|---|---|---|
|P0|Утверждение|Зафиксировать срез 457 ID, владельцев, приоритеты, волны и контрольные наборы|В работе (реестр и проверки созданы)|[traceability_457.json](tests/registry/traceability_457.json), [traceability_457.md](tests/registry/traceability_457.md), [traceability_457.csv](tests/registry/traceability_457.csv). 0/457 подтверждено live-эталоном; подпись бизнеса не получена.|
|P1|P0|Каркас `rewrite/server` и `rewrite/web`, сборка, роли БД, пустой выпуск|Не в зоне `rewrite/tests`|Выполняется отдельной дорожкой.|
|P2|P0|Эталон старого поведения, контракты, движок сравнения и автопроверка паритета|Инструментарий готов, live-прогон НЕ выполнен|[parity_compare.py](tests/scripts/parity_compare.py), [check_parity.py](tests/scripts/check_parity.py), [synthetic_scenarios.json](tests/fixtures/synthetic_scenarios.json), [smoke_api_8091.py](tests/smoke/smoke_api_8091.py), шаблон [tests/parity/_template/](tests/parity/_template/manifest.json).|
|P3|P1,P2|Сессии, политики, модель 06, транзакции, аудит, ключ команды|NOT_STARTED|Ожидает P1/P2.|
|P4|P3|Outbox, файлы, WS и блокировки воркера|NOT_STARTED|Ожидает P3.|
|P5|P1,P2|Оболочка React/TS/MUI, типизированный клиент, сетка, формы, маршрутизация|NOT_STARTED|Ожидает P1/P2.|
|P6|P3,P4,P5|Сквозной пилот: каталог, приёмка, выдача, просмотр движения|NOT_STARTED|Ожидает P3–P5.|
|P7|P6|Завершение волн 1–4, интеграция, ревью и регрессия|NOT_STARTED|Ожидает P6.|
|P8|P7|Две репетиции миграции, нагрузка, отказ узла и восстановление|NOT_STARTED|Ожидает P7.|
|P9|P8|Заморозка записи, дельта, сверка, переключение|NOT_STARTED|Требуется 457/457 `VERIFIED` и `--strict-complete`.|

## Сводка реестра 457 ID

Сгенерировано из `docs/rewrite/19_TRACEABILITY_MATRIX.md`, `03_FEATURE_PARITY_MATRIX.md`, `15_DEVELOPMENT_BACKLOG.md`, `CONTRACTS.md`, `08_UI_UX_SPECIFICATION.md`, `02_FEATURE_INVENTORY.md`:

- **Всего ID:** 457 (`F` = 423, `B` = 4, `U` = 30)
- **Приоритеты (15):** `P0` = 268, `P1` = 189
- **Волны (14):** W1 = 62, W2 = 215, W3 = 93, W4 = 87
- **Владельцы (05):** `wms` (78), `platform` (65), `planning` (54), `production` (50), `chat` (44), `procurement` (43), `ui` (30), `iam` (26), `crm` (24), `dms` (21), `approval` (11), `catalog` (11)
- **Статус паритета:** `VERIFIED` = **0 / 457**, `UNVERIFIED` = **457 / 457**

## Команды проверки (`rewrite/tests`)

```powershell
# Пересборка реестра 457 ID
python rewrite/tests/scripts/build_registry.py

# Автопроверка целостности реестра и честности статусов (P0/P2)
python rewrite/tests/scripts/check_parity.py

# Строгий релизный гейт (требует 457/457 VERIFIED с evidence)
python rewrite/tests/scripts/check_parity.py --strict-complete

# Unit-тесты реестра, сравнения и синтетических сценариев
python -m unittest discover -s rewrite/tests/unit -v

# Исполнимые smoke-тесты API на http://127.0.0.1:8091
python rewrite/tests/smoke/smoke_api_8091.py
```

## Честно зафиксированное непроверенное

1. **Сервер на порту `8091`:** в этой дорожке сервер не запускался; `smoke_api_8091.py` возвращает код `2` (`UNREACHABLE`), если порт закрыт.
2. **Эталонные снимки старой ERP (`638a6eb`):** в `rewrite/tests/parity/` присутствует только шаблон `_template/`; ни один реальный `F/B/U` ID не сравнивался с работающим старым контуром.
3. **JVM в текущей среде:** вызов `java -version` завершился с ошибкой выделения виртуальной памяти Windows (`DOS error/errno=1455`), поэтому Gradle/PostgreSQL-интеграция в этой дорожке не запускалась.
4. **Playwright E2E (`U001–U030`):** сценарии описаны в реестре и `synthetic_scenarios.json`, но браузерные прогоны не выполнялись.
