# План тестирования — 19.12.2026

Документ ведётся вместе с [PROGRESS.md](../PROGRESS.md) и [PRODUCTION_CHECKLIST.md](PRODUCTION_CHECKLIST.md).
Статусы — строго доказанные: PASS только при фактической проверке (DoD §19). Итоговый GO не объявляется.

## 1. Окружение и команды

| Что | Команда / среда | Статус проверки |
|---|---|---|
| Целевой прогон (RED→GREEN) | `./gradlew :server:installDist :server:test --tests *ProductionConfigTest --tests *TestDatabaseSafetyTest --tests "*manage without read*" --tests "*analytics CSV*" --tests "*login cannot provision*" --tests "*SupplierRoutesTest*claim*" --tests "*bootstrap login and me*" :app:shared:wasmJsTest :app:shared:jsTest` | GREEN 8/8 (green.log, 19.12 02:14); сборка в целом FAILED — см. §5 |
| Полный прогон | `./gradlew :server:test :app:shared:compileKotlinWasmJs :app:shared:wasmJsTest :app:shared:jsTest` | 375 тестов, 1 failed; BUILD FAILED 1ч12м39с (full.log); прогон запущен ДО исправления входа |
| QA-стенд | `check_candidate.py` (docker `supply-qa-1219`, БД `qa_restore`, ERP_PRODUCTION=true) | Приложение запущено, bootstrap 201→off, вход 200 Secure/HttpOnly/SameSite=Lax (smoke.log — только stdout приложения) |
| Нагрузочный smoke | `scripts/load_smoke.ps1` | 50/50 за 6255 мс; недоступный адрес 0/1, код выхода 1 (до исправления 0). Последовательный smoke не доказывает пропускную способность |
| Миграции/восстановление | `pg_dump -Fc` → `pg_restore --exit-on-error` в другую БД | 149 таблиц public, 49 успешных миграций — проверка схемы, не восстановление рабочих данных |
| Тестовая БД | PostgreSQL 16, изолированно, `ERP_TEST_DB_NAME=erp_test_qa`, отдельный порт | TestDatabase пересоздаёт базу — не запускать на рабочем кластере |

Журналы: `C:/Users/meepo/AppData/Local/hermes/cache/scratch/{erp-red,red2,red3,green,full,smoke}.log`.
`supply-gate.log` в scratch отсутствует — свидетельства гейта: green.log, full.log, smoke.log, check_candidate.py.

## 2. Хроника прогонов (19.12.2026)

1. `erp-red.log` (01:35) — ранняя попытка: `:server:compileTestKotlin` FAILED, BUILD FAILED 2м06с.
2. `red2.log` (01:37) — падение JVM: errno 1455 (commit memory, Gradle 3GB на Windows); 8 файлов `hs_err_pid*.log` в `server/` (git-ignored). 2 теста, 1 failed.
3. `red3.log` (01:48) — **RED 3/5**: failed «login cannot provision a privileged account», «production requires secure session cookies and explicit HTTPS origins», «manage without read cannot create a claim before returning forbidden».
4. `smoke.log` (01:52) — запуск установленного приложения на qa_restore.
5. `green.log` (02:14) — **GREEN 8/8** (5 классов): login cannot provision…; bootstrap login and me; production requires secure session cookies…; supplier claim lifecycle…; manage without read…; invalid claim filters…; analytics CSV protects project names…; only dedicated local test databases may be reset. Сборка FAILED: `:app:shared:compileTestDevelopmentExecutableKotlinWasmJs` — OutOfMemoryError: Java heap space; wasmJsTest не завершился.
6. `full.log` (02:51) — полный прогон на старом кандидате (в логе нет новых регрессионных тестов): `:server:test` 375 completed, 1 failed (SmokeApiRobustnessTest «every endpoint rejects bad input without server errors», AssertionError); `:app:shared:compileKotlinWasmJs` выполнен; OOM в wasm-тестах; jsTest выполнен (ChromeHeadless). BUILD FAILED 1ч12м39с.

## 3. 15 обязательных сквозных сценариев (DoD §13)

| # | Сценарий | Покрытие | Доказательство / пробел |
|---|---|---|---|
| 1 | Номенклатура → приёмка → размещение | Частично | Приёмка: WmsRoutesTest (15 PASSED), ReceiptRoutesTest (11 PASSED). Размещение в ячейку — отдельного теста нет |
| 2 | Заказ клиента → резерв → комплектация → отгрузка | Не покрыт | Модуля заказов клиентов нет (SalesOrder-маршрутов не найдено). Аналог: резерв (WmsRoutesTest) → отгрузка из резерва (WmsIssueRoutesTest «issue from reservation posts and fulfills reservation») |
| 3 | Перемещение между ячейками | Покрыт | WmsTransferRoutesTest «internal transfer moves free stock atomically», «internal transfer is limited to free stock» — PASSED |
| 4 | Перемещение между складами | Покрыт | WmsTransferRoutesTest «inter warehouse lifecycle keeps single availability», «partial receive records discrepancy…» — PASSED |
| 5 | Инвентаризация → расхождения → корректировка | Покрыт | WmsInventoryRoutesTest «inventory fixes surplus and shortage with adjustments», «recount overrides an earlier count», «shortage cannot exceed free stock» — PASSED (5 тестов) |
| 6 | Возврат товара | Покрыт | WmsIssueRoutesTest «return goes to quarantine and stays unavailable until inspection», «partial return cannot exceed issued quantity» — PASSED |
| 7 | Отмена проведённого документа | Частично | PurchaseOrderRoutesTest «cancel order requires a reason and blocks deliveries», WmsTransferRoutesTest «cancel is allowed only before shipping», DocumentRoutesTest «cancelled draft cannot be approved» — PASSED. Отмена проведённого складского документа не найдена |
| 8 | Повторная отправка одного запроса | Покрыт | Идемпотентность: см. DoD-п.9 [чек-листа](PRODUCTION_CHECKLIST.md) — все тесты PASSED |
| 9 | Одновременное списание одного товара | Не покрыт | WmsWriteOffRoutesTest (6 тестов PASSED) — конкурентного теста нет. Обязательный тест DoD §5 (10 шт., два пользователя по 8 → succeeds один, остаток 2) отсутствует. Отдельное задание в работе |
| 10 | Потеря связи во время операции | Не покрыт | WS-реконнект только для чата (ChatWebSocketTest «reconnect with after receives missed messages once without duplicates»); сценарного теста нет |
| 11 | Перезапуск backend во время обработки задания | Не покрыт | Теста нет |
| 12 | Недоступность внешней интеграции | N/A | Внешних интеграций нет; ERP-ассистент отключён конфигом |
| 13 | Проверка матрицы прав доступа | Частично | Принуждение прав покрыто тестами (RoleRoutesTest 5 PASSED, ApplicationTest, per-route permission-тесты), но docs/RBAC_MATRIX.md отсутствует; UX-матрица ролей не перепроверена (UX P1.9 — UI-права расходятся с API) |
| 14 | Восстановление базы из резервной копии | Частично | Восстановление схемы проверено (149 таблиц, 49 миграций); приложение работало на qa_restore (smoke.log). Репрезентативная копия данных не восстановлена, RPO/RTO не измерены |
| 15 | Обновление приложения с предыдущей версии | Не покрыт | Свидетельств нет |

Итог: 5 покрыто (3, 4, 5, 6, 8), 4 частично (1, 7, 13, 14), 5 не покрыто (2, 9, 10, 11, 15), 1 N/A (12).

## 4. Виды тестов (DoD §13) и покрытие

| Вид | Статус | Примечание |
|---|---|---|
| Integration/API tests | Покрыты | server/src/test — 25+ классов, 375 тестов в полном прогоне |
| Regression tests | Частично | 3 воспроизведённых сбоя закрыты регрессиями (GREEN 8/8); полный регрессионный прогон на кандидате не выполнен |
| Concurrency tests | Частично | Конкурентные резервирование/отгрузка/выдача/ОТК-инспекция PASSED; конкурентного списания нет |
| Migration tests | Покрыты (схема) | 49 миграций, pg_restore-цикл; миграции на реальных данных не проверялись |
| Unit tests | Частично | Модульных тестов сервисов мало; основной вес — интеграционные |
| E2E tests | Не покрыты | Skips: только HTTP- смоук стенда |
| Load tests | Не выполнены | Только последовательный smoke 50/50; профиль нагрузки не запускался |
| Целевое покрытие 90%/80% | NOT TESTED | Не измерено; JaCoCo в сборке не настроен |

## 5. Ограничения среды (зафиксированы)

- Windows: падение JVM errno 1455 (недостаточно commit/page file) при heap 3GB — red2.log, 8 hs_err_pid*.log.
- OutOfMemoryError (Java heap space) при компиляции Kotlin/Wasm-тестов — green.log и full.log; wasmJsTest не завершился ни в одном прогоне.
- Полный прогон занимает ~1ч13м; запускать изолированно.
- WinError 5 при копировании файлов преодолён (копия рабочего пространства `erp-red`); прямого подтверждения в журналах нет.
- Изменения в рабочем дереве не закоммичены; база — develop 2427599.

## 6. Приоритетные пробелы

1. P0: повторный прогон полного набора тестов на кандидате (после коммита), диагностику SmokeApiRobustnessTest, устранение OOM wasm-тестов.
2. P0: конкурентное списание (DoD §5) и сверка остатков с движениями — отдельные задания в работе.
3. P1: сценарии 2, 10, 11, 15; RBAC_MATRIX.md; измерение покрытия (JaCoCo); нагрузочный профиль.
4. P2: e2e-тесты, юнит-тесты сервисов.
