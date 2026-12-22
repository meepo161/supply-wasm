package org.example.project.ui

import org.example.project.dto.ApiError

/**
 * Понятные пользователю тексты ошибок API (аудит UX-01).
 *
 * Сервер отдаёт технический код и английское сообщение. Интерфейс показывает
 * заголовок и пояснение на русском по коду ошибки, а исходный текст сервера —
 * отдельно, как подробности для поддержки. Сообщения сервера на русском
 * (например, замечания сверки счёта) показываются как есть.
 */
fun ApiError.userTitle(): String = when (code) {
    "FORBIDDEN" -> "Недостаточно прав"
    "UNAUTHORIZED" -> if (message.startsWith("Invalid login")) "Вход не выполнен" else "Нужно войти в систему"
    "NOT_FOUND" -> "Объект не найден"
    "CONFLICT" -> when {
        isVersionConflict() -> "Данные изменил другой пользователь"
        message.startsWith("Insufficient available quantity") -> "Недостаточно остатка"
        message.contains("already exists") -> "Уже существует"
        else -> "Действие сейчас недоступно"
    }
    "VALIDATION_ERROR" -> "Проверьте заполнение"
    "TOO_MANY_REQUESTS" -> "Слишком много попыток"
    "NETWORK_ERROR" -> "Нет связи с сервером"
    "INTERNAL_ERROR" -> "Сбой на сервере"
    "UNSUPPORTED_MEDIA_TYPE" -> "Неподдерживаемый формат"
    "PAYLOAD_TOO_LARGE" -> "Слишком большой файл"
    "NOT_IMPLEMENTED" -> "Функция недоступна"
    else -> "Ошибка"
}

fun ApiError.userText(): String {
    if (message.hasCyrillic()) return message
    return when (code) {
        "FORBIDDEN" -> missingPermission()?.let { "Для этого действия нужно право «${it.first}» (${it.second}). Обратитесь к администратору." }
            ?: knownMessage()
            ?: "У вас нет прав на это действие. Обратитесь к администратору."
        "UNAUTHORIZED" -> knownMessage() ?: "Сессия истекла или вход не выполнен. Войдите снова."
        "NOT_FOUND" -> "Объект удалён или у вас нет к нему доступа. Обновите список."
        "CONFLICT" -> if (isVersionConflict()) {
            "Пока карточка была открыта, документ изменили. Обновите карточку и повторите действие: ваши данные не сохранены."
        } else {
            knownMessage() ?: "Статус документа не позволяет выполнить действие. Обновите карточку и проверьте статус."
        }
        "VALIDATION_ERROR" -> fieldHints().takeIf { it.isNotEmpty() }?.let { "Исправьте: ${it.joinToString("; ")}." }
            ?: knownMessage() ?: "Некоторые поля заполнены неверно или не заполнены."
        "TOO_MANY_REQUESTS" -> "Подождите немного и повторите попытку."
        "NETWORK_ERROR" -> "Проверьте подключение к сети и повторите действие."
        "INTERNAL_ERROR" -> "Действие не выполнено. Повторите позже; если ошибка повторяется, сообщите администратору."
        "UNSUPPORTED_MEDIA_TYPE" -> "Сервер не принимает этот тип данных."
        "PAYLOAD_TOO_LARGE" -> "Размер файла превышает допустимый."
        else -> knownMessage() ?: message
    }
}

/** Исходный текст сервера, если он не совпадает с показанным пользователю. */
fun ApiError.technicalDetail(): String? =
    message.takeIf { it.isNotBlank() && !it.hasCyrillic() && it != userText() }

private fun ApiError.isVersionConflict(): Boolean {
    val m = message.lowercase()
    return "concurrent" in m || "version" in m || "modified" in m
}

private fun String.hasCyrillic(): Boolean = any { it in 'Ѐ'..'ӿ' }

private val resourceNames = mapOf(
    "wms" to "Склад", "suppliers" to "Поставщики", "invoices" to "Счета поставщиков",
    "purchase_orders" to "Заказы поставщикам", "tasks" to "Задачи", "projects" to "Проекты",
    "production" to "Производство", "bom" to "НСИ и BOM", "demands" to "Снабжение",
    "documents" to "Документы", "users" to "Пользователи", "roles" to "Роли",
    "permissions" to "Права", "departments" to "Подразделения", "audit" to "Журнал аудита",
    "approvals" to "Согласования", "attachments" to "Вложения"
)

private val actionNames = mapOf(
    "read" to "просмотр", "read_any" to "просмотр всех", "create" to "создание",
    "update" to "изменение", "update_any" to "изменение любых", "manage" to "управление",
    "post" to "проведение", "approve" to "согласование", "approve_order" to "согласование заказов",
    "activate" to "активация", "delete" to "удаление", "explode" to "разузлование",
    "order" to "оформление заказов", "offer" to "предложения", "select" to "выбор предложения",
    "receive" to "приёмка поставок", "verify" to "проверка", "assign_any" to "назначение",
    "download" to "скачивание", "reset_password" to "сброс пароля", "issue_without_reservation" to "выдача без резерва",
    "write_off_over_limit" to "списание сверх лимита", "inspect_returns" to "проверка возвратов"
)

/** «Missing permission wms:post» → («Склад — проведение», «wms:post»). */
private fun ApiError.missingPermission(): Pair<String, String>? {
    val code = Regex("""([a-z_]+):([a-z_*]+)""").find(message)?.value ?: return null
    val resource = code.substringBefore(':')
    val action = code.substringAfter(':')
    val title = listOfNotNull(resourceNames[resource] ?: resource, actionNames[action] ?: action).joinToString(": ")
    return title to code
}

private val fieldReasons = mapOf(
    "before_start" to "дата завершения раньше начала",
    "required" to "обязательно", "invalid" to "неверное значение", "positive" to "должно быть больше нуля",
    "negative" to "не может быть отрицательным", "duplicate_line_no" to "номера строк повторяются",
    "other_warehouse" to "ячейка другого склада", "inactive" to "неактивно", "location_required" to "укажите ячейку",
    "not_found" to "не найдено", "no_file" to "не загружен файл", "not_invoice" to "документ не является счётом",
    "scale" to "слишком много знаков после запятой", "range" to "вне допустимого диапазона",
    "format" to "неверный формат", "not_positive" to "должно быть больше нуля",
    "not_quarantine" to "выберите ячейку карантина", "duplicate" to "уже существует",
    "exceeds_deficit" to "превышает открытый дефицит потребности"
)

/** Подписи полей вместо технических имён из ответа сервера. */
private val fieldLabels = mapOf(
    "plannedStartAt" to "Плановое начало", "plannedEndAt" to "Плановое завершение",
    "openingReason" to "Причина открытия",
    "quantity" to "Количество", "expectedQuantity" to "Ожидаемое количество", "receivedQuantity" to "Принято",
    "unitPrice" to "Цена", "vatRate" to "НДС", "deliveryDays" to "Срок поставки", "email" to "Email",
    "note" to "Примечание", "discrepancyReason" to "Причина расхождения", "capacity" to "Ёмкость",
    "quarantineLocationId" to "Карантинная ячейка", "locationId" to "Ячейка", "warehouseId" to "Склад",
    "nomenclatureId" to "Номенклатура", "inn" to "ИНН", "kpp" to "КПП", "ogrn" to "ОГРН", "code" to "Код",
    "name" to "Наименование", "currency" to "Валюта", "validUntil" to "Действует до", "reason" to "Причина",
    "requiredDate" to "Требуемая дата", "lotNumber" to "Партия", "parentId" to "Родительская ячейка",
    "unblockResponsibleId" to "Ответственный за снятие блокировки"
)

private fun ApiError.fieldHints(): List<String> =
    details.orEmpty().map { (field, reason) ->
        val key = field.substringAfterLast('.')
        "${fieldLabels[key] ?: key}: ${fieldReasons[reason] ?: reason}"
    }

/** «9.0000» → «9», «19.5000» → «19,5». */
private fun String.humanQty(): String {
    val trimmed = if ('.' in this) trimEnd('0').trimEnd('.') else this
    return trimmed.replace('.', ',')
}

/** Частые сообщения сервера, у которых есть точный перевод. */
private fun ApiError.knownMessage(): String? {
    val m = message
    return when {
        m.startsWith("Discrepancy requires a reason") -> "Укажите причину расхождения «ожидалось / принято»."
        m.startsWith("Storage location is required") -> "Укажите ячейку для каждой принятой строки."
        m.contains("exceeds the order line remainder") -> "Количество больше остатка по заказу поставщику."
        m.startsWith("Receipt is already posted") -> "Приёмка уже проведена."
        m.startsWith("Idempotency key is required") -> "Повторите действие: запрос не был обработан."
        m.contains("Bootstrap is only allowed") -> "Первый администратор уже создан. Войдите под своей учётной записью."
        m.startsWith("Invalid credentials") || m.startsWith("Invalid login") -> "Неверный логин или пароль."
        m.startsWith("Receipt by invoice is created by procurement") -> "Приёмку по счёту оформляет снабжение из карточки счёта."
        m.startsWith("Insufficient available quantity") -> {
            val nums = Regex("""requested ([\d.]+), available ([\d.]+)""").find(m)?.groupValues
            if (nums != null) "Недостаточно доступного остатка: запрошено ${nums[1].humanQty()}, доступно ${nums[2].humanQty()}."
            else "Недостаточно доступного остатка."
        }
        m.contains("already exists") -> {
            val value = m.substringAfter(": ", "").trim()
            val subject = when {
                m.contains("barcode", ignoreCase = true) -> "Штрихкод"
                m.startsWith("Supplier", ignoreCase = true) -> "Поставщик с такими реквизитами"
                m.contains("code", ignoreCase = true) -> "Код"
                else -> "Запись"
            }
            if (value.isNotEmpty()) "$subject «$value» уже существует." else "$subject уже существует."
        }
        m.startsWith("Delivery time is unknown") ->
            "У предложения не указан срок поставки: без него нельзя проверить требуемую дату. Внесите предложение со сроком."
        m.startsWith("Offer validity expired on") ->
            "Срок действия предложения истёк: запросите обновлённое предложение."
        m.startsWith("Supplier ") && m.contains(" is rejected") ->
            "Поставщик отклонён при проверке."
        m.startsWith("Supplier ") && m.contains(" is archived") ->
            "Поставщик в архиве."
        m.startsWith("Offer ") && m.endsWith(" is already selected") ->
            "Это предложение уже выбрано."
        m.startsWith("Delivered quantity ") && m.contains("exceeds remaining") ->
            "Поставленное количество превышает остаток по строке заказа."
        m.startsWith("Nothing picked") -> "Сначала отберите товар по строкам (кнопка «Отобрать»)."
        m.startsWith("Quantity must be positive") || m.startsWith("Quantity is invalid") -> "Количество должно быть больше нуля."
        m.startsWith("Invalid quantity") || m.startsWith("Invalid decimal value") ->
            "Неверное число: используйте цифры, дробную часть — через запятую."
        m.startsWith("Email format is invalid") -> "Неверный формат email."
        else -> knownPhrases.firstOrNull { (fragment, _) -> m.contains(fragment) }?.second
    }
}

/** Типичные сообщения склада и снабжения: фрагмент английского текста сервера и русское пояснение. */
private val knownPhrases: List<Pair<String, String>> = listOf(
    // Склад: инвентаризация
    "Inventory can be approved only after counting" to "Инвентаризацию можно утвердить только после подсчёта.",
    "Inventory can be booked only from DRAFT" to "Провести в учёте можно только черновик инвентаризации.",
    "Inventory can be posted only after counting" to "Провести инвентаризацию можно только после подсчёта.",
    "Counts are accepted only while" to "Результаты подсчёта принимаются только в процессе подсчёта.",
    "Inventory scope has no stock" to "В выбранной области нет остатков для подсчёта.",
    "Inventory cannot be cancelled" to "В текущем статусе инвентаризацию нельзя отменить.",
    // Склад: выдача и возвраты
    "Issue order can be cancelled only from DRAFT" to "Отменить выдачу можно только в статусе «Черновик».",
    "Issue order can be confirmed only from ISSUED" to "Подтвердить получение можно только после выдачи.",
    "Issue order can be handed over only from DRAFT" to "Передать выдачу можно только из черновика.",
    "Issue order can be refused only from" to "Отказаться от выдачи можно только в статусе «Черновик» или «Выдано».",
    "Picks can be added only while" to "Отбор можно менять, пока выдача в статусе «Черновик».",
    "Nothing was issued for the issue line" to "По строке выдачи ничего не выдано.",
    "Return is possible only for a posted issue order" to "Возврат возможен только по проведённой выдаче.",
    "Return quantity exceeds the issued quantity" to "Количество возврата больше выданного.",
    "Return order can be received only from DRAFT" to "Принять возврат можно только из черновика.",
    "Return line inspection was already decided" to "По строке возврата решение уже принято.",
    "Return lines can be inspected only while" to "Строки возврата проверяют только после приёмки возврата.",
    // Склад: перемещения, резервы, приёмка
    "Transfer can only be shipped from CREATED" to "Отправить перемещение можно только в статусе «Создано».",
    "Transfer can only be received from IN_TRANSIT" to "Принять перемещение можно только в статусе «В пути».",
    "Transfer can only go in transit from SHIPPED" to "Перевести перемещение в путь можно только после отгрузки.",
    "Transfer can only be cancelled before shipping" to "Отменить перемещение можно только до отгрузки.",
    "Only inter-warehouse transfers can be shipped" to "Отгружать можно только перемещения между складами.",
    "Insufficient reserved stock" to "Недостаточно зарезервированного остатка.",
    "Reservation is not active" to "Резерв не активен.",
    "Receipt for this invoice already exists" to "Приёмка по этому счёту уже создана.",
    "Quality control is allowed only for POSTED receipts" to "Входной контроль возможен только для проведённой приёмки.",
    "Quality control is already completed" to "Входной контроль уже завершён.",
    "Nomenclature is already archived" to "Позиция уже в архиве.",
    // Снабжение
    "Only DRAFT demand can be submitted" to "На согласование можно отправить только черновик потребности.",
    "Only PENDING_APPROVAL demand can be approved" to "Утвердить можно только потребность, ожидающую согласования.",
    "Demand is already cancelled" to "Потребность уже отменена.",
    "Demand is cancelled, offer selection" to "Потребность отменена: выбирать предложение нельзя.",
    "Purchase order must be approved before sending" to "Заказ поставщику нужно утвердить перед отправкой.",
    "Archived supplier cannot be changed" to "Архивного поставщика нельзя изменять.",
    "Archived supplier cannot receive new offers" to "Архивному поставщику нельзя вносить предложения.",
    "Supplier is archived" to "Поставщик в архиве.",
    "Offer documents are not confirmed" to "Комплектность документов предложения не подтверждена.",
    "Selected offer is locked" to "Выбранное предложение заблокировано: сначала отмените выбор.",
    "Offer is not selected" to "Предложение не выбрано.",
    "Idempotency key was already used" to "Запрос с таким ключом уже выполнялся с другими данными. Повторите действие заново.",
    "Only project member or owner can create project task" to "Создавать проектные задачи могут только руководитель или участники проекта.",
    "Unblock responsible is required" to "Укажите ответственного за снятие блокировки.",
    "Offered quantity exceeds the open deficit" to "Предложенное количество превышает открытый дефицит по строке потребности.",
    "already produced purchase order" to "По этому предложению уже оформлен заказ поставщику.",
    "Only the demand initiator can select the preferred offer" to "Выбрать предпочтительное предложение может только инициатор потребности.",
    "Only the demand initiator can withdraw the preferred offer" to "Снять выбор предложения может только инициатор потребности.",
    "Offer does not fully comply with technical requirements" to "Предложение не полностью соответствует техническим требованиям: сначала устраните отклонения.",
    "Technical compliance is not confirmed" to "Соответствие техническим требованиям не подтверждено.",
    "Offer cannot be selected in status" to "В текущем статусе предложение нельзя выбрать.",
    "Demand already has a preferred offer" to "По заявке уже выбрано предложение: сначала снимите текущий выбор.",
    "is closed for offers" to "По заявке уже закрыт приём предложений.",
    "Offer validity date is already in the past" to "Срок действия предложения уже истёк.",
    "Each demand line may appear only once in an offer" to "Каждая позиция заявки может встречаться в предложении только один раз.",
    "Selected offer cannot be edited" to "Выбранное предложение нельзя редактировать: сначала снимите выбор.",
    "Purchase order requires a SELECTED offer" to "Для оформления заказа поставщику нужно выбранное предложение.",
    "Purchase order cannot be changed in status" to "В текущем статусе заказ поставщику нельзя изменить.",
    "Purchase order approval requires" to "Согласование собственного заказа требует расширенных прав.",
    "Purchase order requires re-approval" to "Заказ поставщику требует повторного согласования.",
    "Purchase order can be cancelled only before delivery starts" to "Отменить заказ поставщику можно только до начала поставки.",
    "Expected delivery date is in the past" to "Ожидаемая дата поставки уже в прошлом.",
    "Delivery can be registered only for" to "Поставку можно зарегистрировать только по отправленному или частично поставленному заказу.",
    "Ordered quantity cannot exceed the offered quantity" to "Заказанное количество превышает количество в выбранном предложении.",
    "Ordered quantity exceeds the selected offer" to "Заказанное количество превышает количество в выбранном предложении.",
    "Ordered quantity cannot be less than already delivered" to "Заказанное количество не может быть меньше уже поставленного.",
    "Quick receive is only allowed for" to "Быстрая приёмка доступна только для заказов в статусе «Отправлен», «Частично доставлен» или «Доставлен».",
    "has no remaining quantity to receive" to "По этому заказу нет непринятого остатка для приёмки.",
    "Acceptance would exceed the ordered quantity" to "Принимаемое количество превышает заказанное по строке.",
    "Receipt cannot be changed in status" to "В текущем статусе приёмку нельзя изменить.",
    "Receipt cannot be posted from status" to "В текущем статусе приёмку нельзя провести.",
    "Receipt has nothing received" to "Не указано принятое количество ни по одной строке.",
    "Nomenclature is archived" to "Номенклатура находится в архиве.",
    "Receipt is already registered for document" to "Приёмка по этому документу уже зарегистрирована."
)
