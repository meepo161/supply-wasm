# Карта действующей системы

Срез 638a6ebedbef6e2d3f9b6ec4b51168c77137fede. Статический анализ. Конфигурация конкретного предприятия, содержимое production, внешние потребители и телеметрия не предоставлены. Ссылки на строки относятся к этому срезу.

## Путь данных

1. [settings.gradle.kts](../../settings.gradle.kts) подключает app:webApp (браузер), app:shared (Compose, состояния, клиентские репозитории), app:un7datagrid (сетка), core (общие модели) и server. Платформенные различия, формы и события перечислены в [указателе](ui/INDEX.md) и [08](08_UI_UX_SPECIFICATION.md).
2. Действие пользователя меняет состояние ViewModel, клиент отправляет DTO или файл. [ApiDtos](../../core/src/commonMain/kotlin/org/example/project/dto/ApiDtos.kt#L6) определяет конверт. Подробности каждой операции в [02](02_FEATURE_INVENTORY.md). Одна операция может обслуживать несколько экранов.
3. [Application.module](../../server/src/main/kotlin/org/example/project/Application.kt#L22) собирает сервер. [SessionAuth](../../server/src/main/kotlin/org/example/project/plugins/SessionAuth.kt#L21) восстанавливает пользователя по cookie, RequireAuthPlugin ограничивает ветви. [Routing](../../server/src/main/kotlin/org/example/project/plugins/Routing.kt#L76) регистрирует HTTP и WS. [StatusPage](../../server/src/main/kotlin/org/example/project/plugins/StatusPage.kt#L18) переводит исключения в ответы.
4. Доменные службы используют репозитории и местами напрямую DSL jOOQ. Схема задаётся SQL-миграциями, кодогенерация зависит от БД ([сборка](../../server/build.gradle.kts#L58)). 51 миграция и 152 исходных определения таблиц раскрыты в [06А](06A_DATA_MAP.md). Бинарные данные хранятся отдельно, см. [FileStorage](../../server/src/main/kotlin/org/example/project/service/FileStorage.kt). Одного дампа SQL для восстановления недостаточно.
5. [ErpMutationEventPlugin](../../server/src/main/kotlin/org/example/project/realtime/ErpMutationEventPlugin.kt#L38) классифицирует изменения по HTTP-ответу и пути, отдельно учитывает повтор команды. [ErpEventBus](../../server/src/main/kotlin/org/example/project/realtime/ErpEventBus.kt#L12) хранит версии в памяти процесса. После реконнекта нужна повторная загрузка состояния. Увеличение числа реплик требует согласования версий и присутствия между ними.
6. [Фоновые циклы](../../server/src/main/kotlin/org/example/project/Application.kt#L55) запускаются вместе с сервером. Опционально загружаются сотрудники, договоры проверяются с задержкой 60 с, сообщения с задержкой 15 с, push читает поток уведомлений. В последнем цикле доставки сообщений результат runCatching отбрасывается. Добавить метрику ошибок и возраст старейшего задания.

## Проверка на примерах

- F410–416. Создание перемещения → проверка wms/post и количества → сериализация команды и ключ повтора → выбор ячеек и состояния → отгрузка в транзит → получение или допустимая отмена. Проверить обе стороны и историю после каждого шага. См. [WmsTransferService](../../server/src/main/kotlin/org/example/project/service/WmsTransferService.kt#L31) и [тест](../../server/src/test/kotlin/org/example/project/WmsTransferRoutesTest.kt).
- Потребность из BOM → [createFromBom](../../server/src/main/kotlin/org/example/project/service/DemandService.kt#L118) → строки потребности → submit, approve, coveragePreview → резерв либо заказ. Проверять отдельно полномочия создания, изменения и согласования. Заказ и физическая приёмка имеют разные моменты отражения в остатках.
- Договор → версия настроек → команда по позиции → процесс проверки срока. Сравнить ручной переход с автоматическим при совпадении даты, исключить повторные уведомления. [Служба](../../server/src/main/kotlin/org/example/project/service/ContractScheduleService.kt).

## Расхождения и границы

|Наблюдение|Последствие и решение|
|---|---|
|[API §5](../API.md#L197) указывает WS без /ws и отдельный WS presence. Реальные F081, F113, F142, F186 имеют суффикс, F099–100 и F140 используют HTTP.|Документировать четыре подключения и три HTTP-операции. Проверить клиентов по сетевым трассам.|
|[Статическая спецификация](../../server/src/main/kotlin/org/example/project/route/HealthRoutes.kt#L28) содержит выборку путей. Например, нет полного цикла перемещения F410–416.|Генерировать описание из контрактов и проверять взаимное покрытие в CI.|
|[WmsService](../../server/src/main/kotlin/org/example/project/service/WmsService.kt#L1053) обнуляет доступность QUARANTINE, DEFECT, TEMPORARY. [ErpExtrasService](../../server/src/main/kotlin/org/example/project/service/ErpExtrasService.kt#L446) агрегирует физическое количество за вычетом резерва без признака ячейки.|На обычной ячейке 10 с резервом 3 и карантине 5 без резерва получаются 7 и 12. Уточнить назначение планового показателя. Для выдачи использовать 7.|
|[CI](../../.github/workflows/ci.yml#L42) компилирует сервер, собирает Wasm, запускает JVM, JS и Wasm тесты. Это не свидетельство успешной миграции и восстановления.|Добавить обязательный прогон на обезличенной копии. [docker-compose](../../docker-compose.yml) задаёт PostgreSQL 16 для локальной работы.|

Версии инструментов заданы в [каталоге](../../gradle/libs.versions.toml). В срезе Kotlin 2.4.21, Ktor 3.6.0, jOOQ 3.19.15, Flyway 10.20.1. Настройки БД, cookie, времени сессии, origins, хранилища, push, ассистента и начальной загрузки см. [AppConfig](../../server/src/main/kotlin/org/example/project/config/AppConfig.kt). Интеграции см. 09. Тестовые данные [seed_demo](../../scripts/seed_demo.py) и [seed_blind_test](../../scripts/seed_blind_test.py) отделить от реального переноса. Исходные логи JVM, кэши, локальные секреты и бинарные сборки не использовались как бизнес-требования.

