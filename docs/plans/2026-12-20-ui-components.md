# ERP components and per-window review — Implementation Plan

> Use superpowers:executing-plans for the checkpoints below.

**Goal** — Применить последние макеты 04–06 с сохранением навигации и проверить каждый экран и диалог до и после.

**Architecture** — Общие элементы находятся в app/shared/src/commonMain/kotlin/org/example/project/ui (далее ui). Списки используют tables/ErpDataGrid.kt через PersistentDataGrid.kt. Данные и права остаются неизменными.

**Tech Stack** — Kotlin Multiplatform, Compose, браузер, Gradle.

1. Зафиксировать исходники, создать перечень по местам вызова, сравнить с docs/screenshots. В отдельной локальной сборке открыть формы с тестовыми данными. Для каждого случая сохранить снимок, отметить переполнение, контраст, доступность действий.
2. Добавить тесты к TaskListFilteringTest.kt и PersistentDataGridTest.kt на закрытые сроки, поиск, сортировку и ширины. Проверить падение через ./gradlew.bat :app:shared:jsBrowserTest.
3. Обновить ui/theme/Brand.kt, ErpTheme.kt, ErpButtons.kt, ErpFields.kt, ErpFilterChip.kt и Components.kt. Проверить контраст, фокус, прокрутку тела и доступность нижних кнопок у длинных диалогов.
4. Обновить ui/tables/ErpDataGrid.kt, ui/tasks/TasksTable.kt, TaskListScreen.kt, ui/wms/WmsDataGrids.kt и WmsScreen.kt. Сохранить поиск, сортировку, фильтры, переход к исходной строке, размеры колонок. Устранить локальные дефекты по результатам просмотра.
5. Повторить просмотр с теми же данными, проверить тёмную тему и узкие размеры. Сверить снимки и перечень, записать ограничения. Запустить ./gradlew.bat :app:shared:jsBrowserTest :app:webApp:wasmJsBrowserDevelopmentWebpack :app:shared:compileKotlinJs и git diff --check. Не изменять существующие несохранённые правки вне задачи.
