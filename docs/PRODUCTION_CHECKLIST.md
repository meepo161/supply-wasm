# Production-чеклист — сопоставление DoD со свидетельствами (19.12.2026)

Каноничная карта Definition of Done (DoD §19 приложенного задания).
Правила допуска — в корневом [PRODUCTION_CHECKLIST.md](../PRODUCTION_CHECKLIST.md): GO требует подтверждения всех обязательных пунктов на кандидате релиза; незакрытый P0 — NO-GO.
Сценарии и тесты: [TEST_PLAN.md](TEST_PLAN.md). Реестр проблем: [AUDIT_REPORT.md](AUDIT_REPORT.md). Ход работ: [PROGRESS.md](../PROGRESS.md).

**Итоговый статус: NO-GO.** Из 24 пунктов DoD: PASS — 3, FAIL — 4, N/A — 1, NOT TESTED — 16.

## 1. Пункты DoD (§19)

| # | Пункт | Статус | Доказательство / пробел |
|---|---|---|---|
| 1 | Backend успешно собирается | PASS | `:server:installDist` выполнен без ошибок (green.log 19.12 02:14); запущенное приложение — bootstrap 201→off, вход 200 Secure/HttpOnly/SameSite=Lax (smoke.log). Примечание: сборка в целом не зелёная — см. п.2 |
| 2 | Frontend успешно собирается | FAIL | `:app:shared:compileTestDevelopmentExecutableKotlinWasmJs` FAILED — OutOfMemoryError: Java heap space (green.log и full.log); wasmJsTest не завершился. `:app:shared:compileKotlinWasmJs` (main) и jsTest выполнены. Причина среда (heap), не код; критерий не выполнен |
| 3 | Статический анализ без блокирующих ошибок | NOT TESTED | Прогонов статического анализа не зафиксировано; JaCoCo/линтеры в сборке не найдены |
| 4 | Все обязательные автоматические тесты проходят | FAIL | full.log: 375 completed, 1 failed (SmokeApiRobustnessTest); прогон запущен до исправления входа и на старом наборе тестов; wasm-цель не завершилась. На кандидате: целевые 8/8 GREEN (green.log); полный прогон на кандидате не выполнен |
| 5 | Критические бизнес-сценарии проверены | NOT TESTED | Из 15 обязательных сценариев покрыто 5, частично 4, не покрыто 5, N/A 1 — [TEST_PLAN.md §3](TEST_PLAN.md) |
| 6 | Нет нерешённых проблем P0 и P1 | FAIL | UX P0 (5 блокеров) — повтор на новой сборке не выполнен (8 UX-агентов в работе, отдельное задание); меры аудита на существующих стендах не подтверждены; изменения не закоммичены. Реестр: [AUDIT_REPORT.md](AUDIT_REPORT.md) |
| 7 | Остатки соответствуют движениям | NOT TESTED | WMS-тесты (проведение, конкурсы, идемпотентность) PASSED, но автоматическая сверка остатков с движениями (DoD §4) не выполнена — отдельное задание в работе |
| 8 | Конкурентные операции проверены | NOT TESTED (частично доказано) | PASSED: конкурентные резервирование, отгрузка, выдача, ОТК-инспекция (WmsRoutesTest, WmsIssueRoutesTest, WmsTransferRoutesTest, ReceiptRoutesTest). Обязательное конкурентное списание (DoD §5: 10 шт., два по 8 → один успех, остаток 2) не покрыто — отдельное задание в работе |
| 9 | Повторные запросы не нарушают целостность | PASS | full.log PASSED: WmsIssueRoutesTest «confirm replay via idempotency does not move stock twice», «idempotency key with different body is rejected»; WmsTransferRoutesTest «idempotent replay…», «idempotent ship replay…»; PurchaseOrderRoutesTest «order creation is idempotent and rejects a different body»; ReceiptRoutesTest «late order link does not create stock twice»; WmsRoutesTest «second post is rejected and stock is not duplicated» |
| 10 | Ролевая модель проверена | NOT TESTED | Принуждение прав покрыто PASSED-тестами (RoleRoutesTest 5/5, ApplicationTest me/права/отзыв сессий, per-route permission-тесты), но матрица прав docs/RBAC_MATRIX.md отсутствует, UX-матрица ролей не перепроверена (UX P1.9: UI-права расходятся с API) |
| 11 | Миграции протестированы | PASS | 49 миграций на изолированном PostgreSQL 16; `pg_dump -Fc` → `pg_restore --exit-on-error`: 149 таблиц, 49 миграций; Flyway валидировал 49 миграций в тестовом прогоне. Примечание: проверка схемы, не восстановление рабочих данных |
| 12 | Production-конфигурация подготовлена | NOT TESTED | Механизм проверен: ProductionConfigTest PASSED (secure-cookies + явные HTTPS-источники), гейт ERP_PRODUCTION=true. Полная production-конфигурация (TLS, reverse proxy, мониторинг, уникальный ERP_DB_PASSWORD) не подтверждена — пункты корневого чек-листа открыты |
| 13 | Секреты вынесены из исходного кода | NOT TESTED | Сканирования не выполнялось; свидетельств нет |
| 14 | Автоматическое резервное копирование настроено | NOT TESTED | Автоматизации нет; был только разовый pg_dump |
| 15 | Восстановление из резервной копии проверено | NOT TESTED | Восстановление схемы проверено (149 таблиц, 49 миграций), приложение работало на qa_restore (smoke.log). По DoD §9 не выполнены: репрезентативная копия данных, сверка, время восстановления |
| 16 | Нагрузочное тестирование выполнено | NOT TESTED | Только последовательный smoke 50/50 за 6255 мс (load_smoke.ps1); профиль нагрузки не запускался |
| 17 | Согласованные показатели производительности достигнуты | NOT TESTED | Согласованный профиль отсутствует; замеров нет |
| 18 | Мониторинг работает | NOT TESTED | Свидетельств нет; docs/MONITORING.md отсутствует |
| 19 | Журнал аудита работает | NOT TESTED (частично доказано) | AuditRoutes существует; аудит-события подтверждены в DocumentRoutesTest «download … is audited» и NomenclatureCardRoutesTest «update card … with audit» (PASSED). Полная проверка журнала по DoD §8 не выполнена |
| 20 | Обязательные интеграции проверены | N/A | Внешних интеграций в проекте нет (1С/OPC UA/MES отсутствуют; ERP-ассистент отключён конфигом). Внутренние WebSocket (ChatWebSocketTest 10/10) и CSV-экспорт покрыты тестами |
| 21 | Развёртывание с нуля проверено | NOT TESTED | installDist + запуск на изолированном стенде доказаны; развёртывание в чистом окружении (DoD §14) не проверено; production-compose нет |
| 22 | Обновление и откат проверены | NOT TESTED | Свидетельств нет; docs/ROLLBACK.md отсутствует |
| 23 | Документация актуальна | FAIL | DoD §17 требует 19 документов; имеют место только API.md, ARCHITECTURE.md, DEVELOPMENT.md, TZ.md + раздел audit. Отсутствуют 14: DATABASE.md, BUSINESS_LOGIC.md, RBAC_MATRIX.md, SECURITY.md, TEST_RESULTS.md, PERFORMANCE.md, DEPLOYMENT.md, BACKUP_RESTORE.md, MONITORING.md, TROUBLESHOOTING.md, ROLLBACK.md, USER_MANUAL.md, ADMIN_MANUAL.md, RELEASE_REPORT.md. Созданы в этой сессии: TEST_PLAN.md, PRODUCTION_CHECKLIST.md, AUDIT_REPORT.md |
| 24 | Выполнены необходимые приёмочные испытания | NOT TESTED | Не выполнялись |

## 2. Этапы DoD (§18) — текущее положение

| Этап | Статус |
|---|---|
| 1. Исходный аудит | Выполнен: код (7 аудиторов, B1–B11) + UX (10 ролей) |
| 2. Тестовое окружение | Выполнено: изолированный PG 16, qa_restore, erp_test_qa, QA-стенд |
| 3. Фиксация исходного поведения | Выполнено: RED зафиксирован (erp-red.log, red2.log, red3.log 3/5) |
| 4. Исправление P0/P1 | В работе: 3 воспроизведённых сбоя исправлены (GREEN 8/8); UX P0 не перепроверены; изменения не закоммичены |
| 5. Целостность складского учёта | Частично: WMS-тесты PASSED; конкурентное списание и сверка — отдельные задания в работе |
| 6–18 | Не начаты (свидетельств нет) |

## 3. Команды (проверенные)

- Целевой прогон: см. [TEST_PLAN.md §1](TEST_PLAN.md) (команда из заголовка green.log).
- Полный прогон: `./gradlew :server:test :app:shared:compileKotlinWasmJs :app:shared:wasmJsTest :app:shared:jsTest` — 1ч12м39с, 375 тестов, 1 failed (full.log).
- QA-стенд: `check_candidate.py` (docker supply-qa-1219, qa_restore); smoke.log — только stdout приложения.
- `scripts/load_smoke.ps1` — 50/50, код выхода 1 на недоступном адресе.

## 4. Ограничения

- errno 1455 (commit memory) при heap 3GB на Windows — red2.log, 8 hs_err_pid*.log в server/.
- OOM Java heap space при компиляции wasm-тестов — wasmJsTest не прошёл ни в одном прогоне.
- supply-gate.log отсутствует в scratch; ближайшие свидетельства — green.log/full.log/smoke.log.
- Рабочее дерево не закоммичено; база develop 2427599. Полный прогон предшествует исправлению входа и не заменяет проверку кандидата.
