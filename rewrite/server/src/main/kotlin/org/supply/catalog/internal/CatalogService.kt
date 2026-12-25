package org.supply.catalog.internal

import com.fasterxml.jackson.databind.ObjectMapper
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.catalog.api.*
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException

@Service
class CatalogService(
    private val repository: CatalogRepository,
    private val auditPort: AuditPort,
    private val objectMapper: ObjectMapper,
    private val clock: Clock
) {

    // --- F172: GET /api/v1/wms/nomenclature/{id}/card ---

    fun getCard(id: Long): NomenclatureCardDto {
        val record = repository.findNomenclatureById(id)
            ?: throw NotFoundException("Номенклатура #$id не найдена")
        val categories = repository.listCategories().associateBy { it.id }
        val barcodes = repository.listBarcodes(id).map { it.toDto() }
        val stockRows = repository.selectStock(id)
        val warehouses = repository.listWarehousesMap()
        val inTransit = repository.inTransitByDestination(id)
        val summary = buildStockSummary(record, stockRows, warehouses, inTransit)
        val archiveBlockers = repository.findActiveWmsReferences(id)

        return NomenclatureCardDto(
            item = record.toDto(barcodes),
            category = record.categoryId?.let { categories[it] }?.toDto(categories),
            attributes = repository.listAttributes(id).map {
                NomenclatureAttributeDto(
                    id = it.id.toString(),
                    name = it.name,
                    value = it.value,
                    unit = it.unit,
                    sortOrder = it.sortOrder
                )
            },
            unitConversions = repository.listUnitConversions(id).map {
                NomenclatureUnitConversionDto(
                    id = it.id.toString(),
                    nomenclatureId = it.nomenclatureId.toString(),
                    fromUnit = it.fromUnit,
                    toUnit = it.toUnit,
                    factor = it.factor.plain()
                )
            },
            analogs = repository.listAnalogs(id).map { it.toDto() },
            analogOf = repository.listAnalogOf(id).map { it.toDto() },
            allowedWarehouses = repository.listAllowedWarehouses(id).map {
                WarehouseRefDto(id = it.id.toString(), code = it.code, name = it.name)
            },
            productModel = null, // Deferred until production.product_models migration lands
            stock = summary,
            stockRows = stockRows.map { row ->
                val restricted = row.locationPurpose in RESTRICTED_PURPOSES
                StockBalanceDto(
                    id = row.positionId.toString(),
                    warehouseId = row.warehouseId.toString(),
                    locationId = row.locationId.toString(),
                    locationCode = row.locationCode,
                    locationPurpose = row.locationPurpose,
                    nomenclatureId = row.nomenclatureId.toString(),
                    lotId = row.lotId?.toString(),
                    lotNumber = row.lotNumber,
                    serialId = row.serialId?.toString(),
                    serialNumber = row.serialNumber,
                    physicalQty = row.physicalQty.plain(),
                    reservedQty = row.reservedQty.plain(),
                    availableQty = if (restricted) "0" else row.availableQty.plain(),
                    version = row.version
                )
            },
            lots = repository.listLots(id).map {
                LotDto(
                    id = it.id.toString(),
                    nomenclatureId = it.nomenclatureId.toString(),
                    lotNumber = it.lotNumber,
                    manufactureDate = it.manufactureDate?.toString(),
                    expiryDate = it.expiryDate?.toString(),
                    createdAt = it.createdAt?.toInstant()?.toString()
                )
            },
            serials = repository.listSerials(id).map {
                SerialItemDto(
                    id = it.id.toString(),
                    nomenclatureId = it.nomenclatureId.toString(),
                    lotId = it.lotId?.toString(),
                    serialNumber = it.serialNumber,
                    createdAt = it.createdAt?.toInstant()?.toString(),
                    calibrationDate = it.calibrationDate?.toString(),
                    calibrationExpiryDate = it.calibrationExpiryDate?.toString()
                )
            },
            expectedSupplies = emptyList(), // Deferred until procurement.purchase_orders migration lands
            demandSuggestion = suggestDemand(record, summary),
            counts = NomenclatureCardCountsDto(
                activeReservations = repository.countActiveReservations(id),
                movements = repository.countMovements(id),
                usage = archiveBlockers.size,
                documents = 0, // Deferred until dms.documents migration lands
                attachments = 0, // Deferred until dms.attachments migration lands
                history = repository.countHistory(id)
            ),
            createdByName = repository.userName(record.createdBy),
            openDemands = emptyList() // Deferred until planning.demands migration lands
        )
    }

    // --- F173: PUT /api/v1/wms/nomenclature/{id} ---

    @Transactional
    fun updateCard(
        id: Long,
        request: UpdateNomenclatureRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): NomenclatureCardDto {
        val current = repository.findNomenclatureById(id)
            ?: throw NotFoundException("Номенклатура #$id не найдена")

        if (current.version != request.version) {
            throw ConflictException(
                message = "Карточку уже изменил другой пользователь. Обновите её и повторите.",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to current.version.toString())
            )
        }
        if (current.archived) {
            throw ConflictException(
                message = "Архивную позицию нельзя изменять",
                code = "ARCHIVED"
            )
        }

        val name = request.name.trim()
        if (name.isEmpty()) {
            throw ValidationException("Наименование обязательно", details = mapOf("name" to "required"))
        }
        requireMaxLength(name, 500, "name", "Наименование")
        requireMaxLength(request.article, 128, "article", "Артикул")
        requireMaxLength(request.manufacturer, 255, "manufacturer", "Производитель")
        requireMaxLength(request.manufacturerModel, 255, "manufacturerModel", "Модель производителя")

        val categoryId = parseOptionalId(request.categoryId, "categoryId")
        if (categoryId != null) {
            val category = repository.findCategory(categoryId)
                ?: throw NotFoundException("Категория #$categoryId не найдена")
            if (category.archived && categoryId != current.categoryId) {
                throw ValidationException("Архивную категорию нельзя назначить", details = mapOf("categoryId" to "archived"))
            }
        }

        val productModelId = parseOptionalId(request.productModelId, "productModelId")
        if (productModelId != null) {
            repository.nomenclatureLinkedToModel(productModelId, id)?.let { otherCode ->
                throw ConflictException(
                    message = "Модель изделия уже связана с позицией $otherCode",
                    code = "PRODUCT_MODEL_LINKED"
                )
            }
        }

        val attributes = normalizeAttributes(request.attributes)
        val warehouseIds = request.allowedWarehouseIds.map { parseId(it, "allowedWarehouseIds") }.distinct()
        val missingWarehouses = warehouseIds - repository.existingWarehouseIds(warehouseIds)
        if (missingWarehouses.isNotEmpty()) {
            throw NotFoundException("Склад #${missingWarehouses.first()} не найден")
        }

        if (request.leadTimeDays < 0) {
            throw ValidationException("Срок поставки не может быть отрицательным", details = mapOf("leadTimeDays" to "negative"))
        }
        if (request.leadTimeDays > 3650) {
            throw ValidationException("Срок поставки не больше 3650 дней", details = mapOf("leadTimeDays" to "too_large"))
        }

        val fields = CatalogRepository.CardFields(
            name = name,
            description = request.description.clean(),
            categoryId = categoryId,
            article = request.article.clean(),
            manufacturer = request.manufacturer.clean(),
            manufacturerModel = request.manufacturerModel.clean(),
            weightKg = positiveOrNull(request.weightKg, "weightKg")?.inRange("weightKg", WEIGHT_MAX, 4),
            lengthMm = positiveOrNull(request.lengthMm, "lengthMm")?.inRange("lengthMm", DIMENSION_MAX, 2),
            widthMm = positiveOrNull(request.widthMm, "widthMm")?.inRange("widthMm", DIMENSION_MAX, 2),
            heightMm = positiveOrNull(request.heightMm, "heightMm")?.inRange("heightMm", DIMENSION_MAX, 2),
            storageConditions = request.storageConditions.clean(),
            productModelId = productModelId,
            minStock = nonNegative(request.minStock, "minStock").inRange("minStock", QTY_MAX, 4),
            safetyStock = nonNegative(request.safetyStock, "safetyStock").inRange("safetyStock", QTY_MAX, 4),
            leadTimeDays = request.leadTimeDays,
            minOrderQty = positive(request.minOrderQty, "minOrderQty").inRange("minOrderQty", QTY_MAX, 4),
            orderMultiple = positive(request.orderMultiple, "orderMultiple").inRange("orderMultiple", QTY_MAX, 4)
        )

        val changed = changedFields(
            current = current,
            next = fields,
            attributesChanged = repository.listAttributes(id).map { Triple(it.name, it.value, it.unit) } !=
                attributes.map { Triple(it.name, it.value, it.unit) },
            warehousesChanged = repository.listAllowedWarehouses(id).map { it.id }.toSet() != warehouseIds.toSet()
        )

        try {
            repository.updateCard(id, fields, request.version)
                ?: throw ConflictException(
                    message = "Карточку уже изменил другой пользователь. Обновите её и повторите.",
                    code = "VERSION_CONFLICT",
                    details = mapOf("version" to current.version.toString())
                )
            repository.replaceAttributes(id, attributes)
            repository.replaceAllowedWarehouses(id, warehouseIds)
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "UPDATE",
                    entityType = "NOMENCLATURE",
                    entityId = id,
                    traceId = traceId,
                    details = mapOf("fields" to changed.joinToString(","))
                )
            )
        } catch (ex: DataIntegrityViolationException) {
            throw ConflictException("Модель изделия уже связана с другой позицией", code = "UNIQUE_CONFLICT")
        }

        return getCard(id)
    }

    // --- F174: GET /api/v1/wms/nomenclature/{id}/stock-history ---

    fun stockHistory(id: Long, days: Int): List<NomenclatureStockPointDto> {
        ensureExists(id)
        val span = days.coerceIn(7, 365)
        val end = LocalDate.now(clock.withZone(ZoneOffset.UTC))
        val start = end.minusDays((span - 1).toLong())
        val current = repository.selectStock(id).fold(BigDecimal.ZERO) { acc, r -> acc + r.physicalQty }
        val since = start.atStartOfDay(ZoneOffset.UTC).toOffsetDateTime()
        val deltasByDay = repository.movementDeltasSince(id, since)
            .groupBy { it.createdAt.atZoneSameInstant(ZoneOffset.UTC).toLocalDate() }
            .mapValues { (_, items) -> items.fold(BigDecimal.ZERO) { acc, m -> acc + m.delta } }

        val points = ArrayDeque<NomenclatureStockPointDto>()
        var level = current
        var day = end
        while (!day.isBefore(start)) {
            points.addFirst(NomenclatureStockPointDto(day.toString(), level.max(BigDecimal.ZERO).plain()))
            level -= deltasByDay[day] ?: BigDecimal.ZERO
            day = day.minusDays(1)
        }
        return points.toList()
    }

    // --- F175: GET /api/v1/wms/nomenclature/{id}/movements ---

    fun movements(
        id: Long,
        type: String?,
        from: String?,
        to: String?,
        before: String?,
        limit: Int
    ): NomenclatureMovementsPageDto {
        ensureExists(id)
        val movementType = type?.trim()?.takeIf { it.isNotEmpty() }?.let {
            if (it !in ALLOWED_MOVEMENT_TYPES) {
                throw ValidationException("Неизвестный тип движения: $it", details = mapOf("type" to "invalid"))
            }
            it
        }
        val filter = CatalogRepository.MovementFilter(
            type = movementType,
            from = parseDate(from, "from"),
            to = parseDate(to, "to"),
            before = parseOptionalId(before, "before")
        )
        val pageSize = limit.coerceIn(1, 200)
        val rows = repository.listMovements(id, filter, ZoneOffset.UTC, pageSize + 1)
        val page = rows.take(pageSize).map { r ->
            StockMovementDto(
                id = r.id.toString(),
                type = r.type,
                nomenclatureId = r.nomenclatureId.toString(),
                lotNumber = r.lotNumber,
                serialNumber = r.serialNumber,
                fromLocationCode = r.fromLocationCode,
                toLocationCode = r.toLocationCode,
                quantity = r.quantity.plain(),
                documentType = r.documentType,
                documentId = r.documentId.toString(),
                documentNumber = null,
                note = r.note,
                createdBy = r.createdBy.toString(),
                createdByName = r.createdByName,
                createdAt = r.createdAt?.toInstant()?.toString()
            )
        }
        val next = if (rows.size > pageSize) page.last().id else null
        return NomenclatureMovementsPageDto(items = page, nextBefore = next, nextCursor = next)
    }

    // --- F176: GET /api/v1/wms/nomenclature/{id}/reservations ---

    fun reservations(id: Long): List<NomenclatureReservationRowDto> {
        ensureExists(id)
        return repository.listReservations(id).map { row ->
            NomenclatureReservationRowDto(
                id = row.id.toString(),
                number = row.number,
                reasonType = row.reasonType,
                reasonLabel = reasonLabel(row.reasonType),
                reasonNote = row.reasonNote,
                projectId = row.projectId?.toString(),
                taskId = row.taskId?.toString(),
                warehouseName = row.warehouseName,
                locationCode = row.locationCode,
                lotNumber = row.lotNumber,
                serialNumber = row.serialNumber,
                quantity = row.quantity.plain(),
                issuedQuantity = row.issuedQuantity.plain(),
                status = row.status,
                ownerName = row.ownerName,
                expiresAt = row.expiresAt?.toInstant()?.toString(),
                createdAt = row.createdAt?.toInstant()?.toString()
            )
        }
    }

    // --- F177: GET /api/v1/wms/nomenclature/{id}/usage ---

    fun usage(id: Long): NomenclatureUsageDto {
        ensureExists(id)
        return NomenclatureUsageDto(
            bomLines = emptyList(), // Deferred until production BOM migration lands
            parentBomLines = emptyList(),
            demands = emptyList(), // Deferred until planning.demands migration lands
            purchaseOrders = emptyList(), // Deferred until procurement.purchase_orders migration lands
            productionOrders = emptyList(), // Deferred until production.production_orders migration lands
            archiveBlockers = repository.findActiveWmsReferences(id)
        )
    }

    // --- F178: GET /api/v1/wms/nomenclature/{id}/history ---

    fun history(id: Long): List<NomenclatureHistoryEntryDto> {
        ensureExists(id)
        return repository.listHistory(id, 200).map { row ->
            val payload = parsePayload(row.payloadJson)
            NomenclatureHistoryEntryDto(
                id = row.id.toString(),
                action = row.action,
                title = historyTitle(row.action),
                details = historyDetails(row.action, payload),
                userName = row.userName,
                createdAt = row.createdAt.toInstant().toString()
            )
        }
    }

    // --- F179: GET /api/v1/wms/nomenclature/{id}/documents ---

    fun documents(id: Long): List<CatalogDocumentDto> {
        ensureExists(id)
        // Deferred until dms.documents / dms.document_links migration lands.
        return emptyList()
    }

    // --- F180: GET /api/v1/wms/nomenclature-categories ---

    fun listCategories(): List<NomenclatureCategoryDto> {
        val all = repository.listCategories().associateBy { it.id }
        return all.values.map { it.toDto(all) }.sortedBy { it.path.lowercase() }
    }

    // --- F181: POST /api/v1/wms/nomenclature-categories ---

    @Transactional
    fun createCategory(
        request: CreateNomenclatureCategoryRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): NomenclatureCategoryDto {
        val code = request.code.trim()
        val name = request.name.trim()
        if (code.isEmpty()) throw ValidationException("Код категории обязателен", details = mapOf("code" to "required"))
        if (name.isEmpty()) throw ValidationException("Название категории обязательно", details = mapOf("name" to "required"))
        requireMaxLength(code, 64, "code", "Код категории")
        requireMaxLength(name, 255, "name", "Название категории")

        val parentId = parseOptionalId(request.parentId, "parentId")
        if (parentId != null) {
            val parent = repository.findCategory(parentId)
                ?: throw NotFoundException("Родительская категория #$parentId не найдена")
            if (parent.archived) {
                throw ValidationException("Нельзя добавить в архивную категорию", details = mapOf("parentId" to "archived"))
            }
        }
        if (repository.categoryCodeExists(code)) {
            throw ConflictException("Категория с кодом $code уже есть", code = "CATEGORY_CODE_EXISTS")
        }

        val created = try {
            val row = repository.createCategory(code, name, parentId, principal.userId)
            auditPort.record(
                AuditEvent(
                    userId = principal.userId,
                    action = "CREATE",
                    entityType = "NOMENCLATURE_CATEGORY",
                    entityId = row.id,
                    traceId = traceId,
                    details = mapOf("code" to code, "name" to name)
                )
            )
            row
        } catch (ex: DataIntegrityViolationException) {
            throw ConflictException("Категория с кодом $code уже есть", code = "CATEGORY_CODE_EXISTS")
        }

        val all = repository.listCategories().associateBy { it.id }
        return created.toDto(all)
    }

    // --- F182: PUT /api/v1/wms/nomenclature-categories/{categoryId} ---

    @Transactional
    fun updateCategory(
        categoryId: Long,
        request: UpdateNomenclatureCategoryRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): NomenclatureCategoryDto {
        val existing = repository.findCategory(categoryId)
            ?: throw NotFoundException("Категория #$categoryId не найдена")
        val name = request.name.trim()
        if (name.isEmpty()) throw ValidationException("Название категории обязательно", details = mapOf("name" to "required"))
        requireMaxLength(name, 255, "name", "Название категории")

        val all = repository.lockCategories().associateBy { it.id }
        val parentId = parseOptionalId(request.parentId, "parentId")
        if (parentId != null) {
            val parent = all[parentId]
                ?: throw NotFoundException("Родительская категория #$parentId не найдена")
            if (parent.archived && parentId != existing.parentId) {
                throw ValidationException("Нельзя перенести в архивную категорию", details = mapOf("parentId" to "archived"))
            }
            var cursor: Long? = parentId
            val seen = mutableSetOf<Long>()
            while (cursor != null && seen.add(cursor)) {
                if (cursor == categoryId) {
                    throw ValidationException("Категория не может быть вложена в саму себя", details = mapOf("parentId" to "cycle"))
                }
                cursor = all[cursor]?.parentId
            }
        }

        val updated = repository.updateCategory(categoryId, name, parentId, request.archived, request.version)
            ?: throw ConflictException(
                message = "Категорию уже изменил другой пользователь. Обновите список.",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to existing.version.toString())
            )

        auditPort.record(
            AuditEvent(
                userId = principal.userId,
                action = "UPDATE",
                entityType = "NOMENCLATURE_CATEGORY",
                entityId = categoryId,
                traceId = traceId,
                details = mapOf("name" to name, "archived" to request.archived)
            )
        )

        val fresh = repository.listCategories().associateBy { it.id }
        return updated.toDto(fresh)
    }

    // --- Calculations (internal for direct unit tests) ---

    internal fun buildStockSummary(
        record: CatalogRepository.NomenclatureRow,
        rows: List<CatalogRepository.StockRow>,
        warehouses: Map<Long, CatalogRepository.WarehouseRefRow>,
        inTransitByWarehouse: Map<Long, BigDecimal>
    ): NomenclatureStockSummaryDto {
        class Acc {
            var physical: BigDecimal = BigDecimal.ZERO
            var available: BigDecimal = BigDecimal.ZERO
            var reserved: BigDecimal = BigDecimal.ZERO
            var quarantine: BigDecimal = BigDecimal.ZERO
            var defect: BigDecimal = BigDecimal.ZERO
            var temporary: BigDecimal = BigDecimal.ZERO
        }
        val total = Acc()
        val byWarehouse = linkedMapOf<Long, Acc>()
        rows.forEach { row ->
            listOf(total, byWarehouse.getOrPut(row.warehouseId) { Acc() }).forEach { acc ->
                acc.physical += row.physicalQty
                acc.reserved += row.reservedQty
                when (row.locationPurpose) {
                    "QUARANTINE" -> acc.quarantine += row.physicalQty
                    "DEFECT" -> acc.defect += row.physicalQty
                    "TEMPORARY" -> acc.temporary += row.physicalQty
                    else -> acc.available += row.availableQty
                }
            }
        }
        inTransitByWarehouse.keys.forEach { byWarehouse.getOrPut(it) { Acc() } }
        val inTransitTotal = inTransitByWarehouse.values.fold(BigDecimal.ZERO, BigDecimal::add)
        return NomenclatureStockSummaryDto(
            physicalQty = total.physical.plain(),
            availableQty = total.available.plain(),
            reservedQty = total.reserved.plain(),
            expectedQty = "0",
            quarantineQty = total.quarantine.plain(),
            defectQty = total.defect.plain(),
            inTransitQty = inTransitTotal.plain(),
            temporaryQty = total.temporary.plain(),
            belowMinStock = record.minStock.signum() > 0 && total.available < record.minStock,
            belowSafetyStock = record.safetyStock.signum() > 0 && total.available < record.safetyStock,
            byWarehouse = byWarehouse.map { (warehouseId, acc) ->
                val wh = warehouses[warehouseId]
                WarehouseStockSummaryDto(
                    warehouseId = warehouseId.toString(),
                    warehouseCode = wh?.code ?: "#$warehouseId",
                    warehouseName = wh?.name ?: "Склад $warehouseId",
                    physicalQty = acc.physical.plain(),
                    availableQty = acc.available.plain(),
                    reservedQty = acc.reserved.plain(),
                    quarantineQty = acc.quarantine.plain(),
                    defectQty = acc.defect.plain(),
                    inTransitQty = (inTransitByWarehouse[warehouseId] ?: BigDecimal.ZERO).plain()
                )
            }.sortedBy { it.warehouseCode }
        )
    }

    internal fun suggestDemand(
        record: CatalogRepository.NomenclatureRow,
        summary: NomenclatureStockSummaryDto
    ): NomenclatureDemandSuggestionDto? {
        if (record.archived) return null
        val target = if (record.safetyStock.signum() > 0) record.safetyStock else record.minStock
        if (target.signum() <= 0) return null
        val deficit = target - BigDecimal(summary.availableQty) - BigDecimal(summary.expectedQty)
        if (deficit.signum() <= 0) return null
        val multiple = record.orderMultiple.takeIf { it.signum() > 0 } ?: BigDecimal.ONE
        val minOrder = record.minOrderQty.takeIf { it.signum() > 0 } ?: BigDecimal.ONE
        val suggested = deficit.max(minOrder).divide(multiple, 0, RoundingMode.CEILING).multiply(multiple)
        val requiredDate = if (record.leadTimeDays > 0) {
            LocalDate.now(clock.withZone(ZoneOffset.UTC)).plusDays(record.leadTimeDays.toLong()).toString()
        } else {
            null
        }
        return NomenclatureDemandSuggestionDto(
            targetQty = target.plain(),
            deficitQty = deficit.plain(),
            suggestedQty = suggested.plain(),
            requiredDate = requiredDate,
            openDemands = emptyList()
        )
    }

    internal fun historyTitle(action: String): String = when (action) {
        "CREATE" -> "Позиция создана"
        "UPDATE" -> "Карточка изменена"
        "UPDATE_THRESHOLDS" -> "Изменены пороги запаса"
        "ARCHIVE" -> "Позиция архивирована"
        "ADD_BARCODE" -> "Добавлен штрихкод"
        "DELETE_BARCODE" -> "Удалён штрихкод"
        "ADD_ANALOG" -> "Добавлен аналог"
        "DELETE_ANALOG" -> "Удалён аналог"
        "ADD_UNIT_CONVERSION" -> "Добавлен пересчёт единиц"
        "DELETE_UNIT_CONVERSION" -> "Удалён пересчёт единиц"
        "IMPORT" -> "Импортирована"
        else -> action
    }

    private fun historyDetails(action: String, payload: Map<String, String>): String? = when (action) {
        "CREATE" -> payload["code"]?.let { "Код $it" }
        "UPDATE" -> payload["fields"]?.split(',')?.filter { it.isNotBlank() }
            ?.joinToString(", ") { FIELD_LABELS[it] ?: it }
            ?.ifEmpty { null }
            ?.let { "Изменено: $it" } ?: "Без изменений значений"
        "ADD_BARCODE" -> payload["barcode"]
        "ADD_ANALOG" -> payload["analogCode"]?.let { code ->
            code + if (payload["requiresApproval"] == "true") " · требует согласования" else ""
        }
        "ADD_UNIT_CONVERSION" -> listOfNotNull(payload["fromUnit"], payload["toUnit"])
            .takeIf { it.size == 2 }
            ?.let { "1 ${it[0]} = ${payload["factor"] ?: "?"} ${it[1]}" }
        else -> null
    }

    // --- Helpers ---

    private fun ensureExists(id: Long) {
        if (repository.findNomenclatureById(id) == null) {
            throw NotFoundException("Номенклатура #$id не найдена")
        }
    }

    private fun reasonLabel(reasonType: String): String = when (reasonType) {
        "PROJECT" -> "Проект"
        "DEPARTMENT_TASK" -> "Задача подразделения"
        "PRODUCTION_ORDER" -> "Производственный заказ"
        "STOCKPILE" -> "Задел"
        "REPAIR" -> "Ремонт"
        else -> "Прочее"
    }

    private fun normalizeAttributes(input: List<NomenclatureAttributeInput>): List<CatalogRepository.AttributeValue> {
        val result = input.mapIndexedNotNull { index, attr ->
            val name = attr.name.trim()
            val value = attr.value.trim()
            when {
                name.isEmpty() && value.isEmpty() -> null
                name.isEmpty() -> throw ValidationException(
                    "Укажите название характеристики",
                    details = mapOf("attributes[$index].name" to "required")
                )
                value.isEmpty() -> throw ValidationException(
                    "Укажите значение характеристики «$name»",
                    details = mapOf("attributes[$index].value" to "required")
                )
                name.length > 255 -> throw ValidationException(
                    "Слишком длинное название характеристики",
                    details = mapOf("attributes[$index].name" to "too_long")
                )
                value.length > 1000 -> throw ValidationException(
                    "Слишком длинное значение характеристики",
                    details = mapOf("attributes[$index].value" to "too_long")
                )
                else -> CatalogRepository.AttributeValue(name, value, attr.unit.clean()?.take(32))
            }
        }
        val duplicates = result.groupBy { it.name.lowercase() }.filterValues { it.size > 1 }.keys
        if (duplicates.isNotEmpty()) {
            throw ValidationException(
                "Характеристика указана дважды: ${duplicates.first()}",
                details = mapOf("attributes" to "duplicate")
            )
        }
        return result
    }

    private fun changedFields(
        current: CatalogRepository.NomenclatureRow,
        next: CatalogRepository.CardFields,
        attributesChanged: Boolean,
        warehousesChanged: Boolean
    ): List<String> {
        fun same(a: BigDecimal?, b: BigDecimal?) = (a == null && b == null) || (a != null && b != null && a.compareTo(b) == 0)
        val changed = mutableListOf<String>()
        if (current.name != next.name) changed += "name"
        if (current.description != next.description) changed += "description"
        if (current.categoryId != next.categoryId) changed += "categoryId"
        if (current.article != next.article) changed += "article"
        if (current.manufacturer != next.manufacturer) changed += "manufacturer"
        if (current.manufacturerModel != next.manufacturerModel) changed += "manufacturerModel"
        if (!same(current.weightKg, next.weightKg)) changed += "weightKg"
        if (!same(current.lengthMm, next.lengthMm) || !same(current.widthMm, next.widthMm) || !same(current.heightMm, next.heightMm)) {
            changed += "dimensions"
        }
        if (current.storageConditions != next.storageConditions) changed += "storageConditions"
        if (current.productModelId != next.productModelId) changed += "productModelId"
        if (!same(current.minStock, next.minStock)) changed += "minStock"
        if (!same(current.safetyStock, next.safetyStock)) changed += "safetyStock"
        if (current.leadTimeDays != next.leadTimeDays) changed += "leadTimeDays"
        if (!same(current.minOrderQty, next.minOrderQty)) changed += "minOrderQty"
        if (!same(current.orderMultiple, next.orderMultiple)) changed += "orderMultiple"
        if (attributesChanged) changed += "attributes"
        if (warehousesChanged) changed += "allowedWarehouses"
        return changed
    }

    @Suppress("UNCHECKED_CAST")
    private fun parsePayload(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val map = objectMapper.readValue(raw, Map::class.java) as Map<String, Any?>
            map.mapNotNull { (k, v) -> v?.toString()?.let { k to it } }.toMap()
        }.getOrDefault(emptyMap())
    }

    private fun parseId(raw: String, field: String): Long =
        raw.trim().toLongOrNull()?.takeIf { it > 0 }
            ?: throw ValidationException("Некорректный идентификатор: $raw", details = mapOf(field to "invalid"))

    private fun parseOptionalId(raw: String?, field: String): Long? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return parseId(value, field)
    }

    private fun parseDate(raw: String?, field: String): LocalDate? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return try {
            LocalDate.parse(value)
        } catch (_: DateTimeParseException) {
            throw ValidationException("Неверная дата: $value", details = mapOf(field to "invalid"))
        }
    }

    private fun requireMaxLength(value: String?, max: Int, field: String, label: String) {
        if ((value?.trim()?.length ?: 0) > max) {
            throw ValidationException("$label — не больше $max символов", details = mapOf(field to "too_long"))
        }
    }

    private fun BigDecimal.inRange(field: String, max: BigDecimal, scale: Int): BigDecimal {
        if (this >= max) throw ValidationException("Слишком большое значение", details = mapOf(field to "too_large"))
        if (this.stripTrailingZeros().scale() > scale) {
            throw ValidationException("Не больше $scale знаков после запятой", details = mapOf(field to "scale"))
        }
        return this
    }

    private fun nonNegative(raw: String, field: String): BigDecimal {
        val value = raw.trim().replace(',', '.').ifEmpty { "0" }.toBigDecimalOrNull()
            ?: throw ValidationException("Неверное число: $raw", details = mapOf(field to "invalid"))
        if (value.signum() < 0) throw ValidationException("Значение не может быть отрицательным", details = mapOf(field to "negative"))
        return value
    }

    private fun positive(raw: String, field: String): BigDecimal {
        val value = raw.trim().replace(',', '.').toBigDecimalOrNull()
            ?: throw ValidationException("Неверное число: $raw", details = mapOf(field to "invalid"))
        if (value.signum() <= 0) throw ValidationException("Значение должно быть больше нуля", details = mapOf(field to "not_positive"))
        return value
    }

    private fun positiveOrNull(raw: String?, field: String): BigDecimal? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return positive(value, field)
    }

    private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    private fun CatalogRepository.NomenclatureRow.toDto(barcodes: List<NomenclatureBarcodeDto>) = NomenclatureDto(
        id = id.toString(),
        code = code,
        name = name,
        description = description,
        type = type,
        unit = unit,
        lotTracked = lotTracked,
        serialTracked = serialTracked,
        archived = archived,
        minStock = minStock.plain(),
        safetyStock = safetyStock.plain(),
        leadTimeDays = leadTimeDays,
        minOrderQty = minOrderQty.plain(),
        orderMultiple = orderMultiple.plain(),
        categoryId = categoryId?.toString(),
        article = article,
        manufacturer = manufacturer,
        manufacturerModel = manufacturerModel,
        weightKg = weightKg?.plain(),
        lengthMm = lengthMm?.plain(),
        widthMm = widthMm?.plain(),
        heightMm = heightMm?.plain(),
        storageConditions = storageConditions,
        productModelId = productModelId?.toString(),
        barcodes = barcodes,
        createdAt = createdAt?.toInstant()?.toString(),
        createdBy = createdBy.toString(),
        version = version
    )

    private fun CatalogRepository.BarcodeRow.toDto() = NomenclatureBarcodeDto(
        id = id.toString(),
        nomenclatureId = nomenclatureId.toString(),
        barcode = barcode,
        packageType = packageType,
        quantityInPackage = quantityInPackage.plain(),
        createdAt = createdAt?.toInstant()?.toString()
    )

    private fun CatalogRepository.AnalogRow.toDto() = NomenclatureAnalogDto(
        id = id.toString(),
        nomenclatureId = nomenclatureId.toString(),
        analogNomenclatureId = analogNomenclatureId.toString(),
        analogCode = analogCode,
        analogName = analogName,
        conversionFactor = conversionFactor.plain(),
        applicabilityCondition = applicabilityCondition,
        priority = priority,
        active = active,
        requiresApproval = requiresApproval
    )

    private fun CatalogRepository.CategoryRow.toDto(all: Map<Long, CatalogRepository.CategoryRow>): NomenclatureCategoryDto {
        val names = ArrayDeque<String>()
        var cursor: CatalogRepository.CategoryRow? = this
        val seen = mutableSetOf<Long>()
        while (cursor != null && seen.add(cursor.id)) {
            names.addFirst(cursor.name)
            cursor = cursor.parentId?.let { all[it] }
        }
        return NomenclatureCategoryDto(
            id = id.toString(),
            parentId = parentId?.toString(),
            code = code,
            name = name,
            path = names.joinToString(" / "),
            archived = archived,
            version = version
        )
    }

    companion object {
        private val RESTRICTED_PURPOSES = setOf("QUARANTINE", "DEFECT", "TEMPORARY")
        private val ALLOWED_MOVEMENT_TYPES = setOf(
            "RECEIPT", "ISSUE", "RETURN", "WRITE_OFF", "TRANSFER", "ADJUSTMENT_IN", "ADJUSTMENT_OUT"
        )
        private val QTY_MAX = BigDecimal("1E15")
        private val WEIGHT_MAX = BigDecimal("1E15")
        private val DIMENSION_MAX = BigDecimal("1E17")

        private val FIELD_LABELS = mapOf(
            "name" to "наименование",
            "description" to "описание",
            "categoryId" to "категория",
            "article" to "артикул",
            "manufacturer" to "производитель",
            "manufacturerModel" to "модель производителя",
            "weightKg" to "масса",
            "dimensions" to "габариты",
            "storageConditions" to "условия хранения",
            "productModelId" to "связь с изделием",
            "minStock" to "минимальный запас",
            "safetyStock" to "страховой запас",
            "leadTimeDays" to "срок поставки",
            "minOrderQty" to "минимальная партия",
            "orderMultiple" to "кратность заказа",
            "attributes" to "характеристики",
            "allowedWarehouses" to "допустимые склады"
        )
    }
}

private fun BigDecimal.plain(): String = stripTrailingZeros().toPlainString()
