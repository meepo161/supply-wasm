package org.supply.wms.internal

import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.dao.DuplicateKeyException
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.api.PageResponse
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.wms.api.*
import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime

@Service
class WarehouseService(
    private val dsl: DSLContext,
    private val support: WmsSupport
) {
    @Transactional(readOnly = true)
    fun listWarehouses(): List<WarehouseDto> =
        dsl.select(WH_ID, WH_CODE, WH_NAME, WH_ADDRESS, WH_ACTIVE, WH_CREATED_AT, WH_CREATED_BY, WH_VERSION)
            .from(WAREHOUSES)
            .orderBy(WH_ID.asc())
            .fetch()
            .map {
                WarehouseDto(
                    id = it.get(WH_ID).toString(),
                    code = it.get(WH_CODE)!!,
                    name = it.get(WH_NAME)!!,
                    address = it.get(WH_ADDRESS),
                    active = it.get(WH_ACTIVE)!!,
                    createdAt = support.fmtTs(it.get(WH_CREATED_AT)),
                    createdBy = it.get(WH_CREATED_BY).toString(),
                    version = it.get(WH_VERSION)!!
                )
            }

    @Transactional
    fun createWarehouse(request: CreateWarehouseRequest, actorId: Long): WarehouseDto {
        val code = request.code.trim()
        val name = request.name.trim()
        if (code.isEmpty() || name.isEmpty()) {
            throw ValidationException("Код и название склада обязательны")
        }
        val id = try {
            dsl.insertInto(WAREHOUSES)
                .set(WH_CODE, code)
                .set(WH_NAME, name)
                .set(WH_ADDRESS, request.address?.trim()?.takeIf { it.isNotEmpty() })
                .set(WH_ACTIVE, true)
                .set(WH_CREATED_AT, support.nowUtc())
                .set(WH_CREATED_BY, actorId)
                .returningResult(WH_ID)
                .fetchOne()!!
                .value1()!!
        } catch (ex: DuplicateKeyException) {
            throw ConflictException("Склад с кодом '$code' уже существует", code = "DUPLICATE_WAREHOUSE_CODE")
        }
        support.audit(actorId, "WMS_WAREHOUSE_CREATED", "warehouse", id, mapOf("code" to code, "name" to name))
        return listWarehouses().first { it.id == id.toString() }
    }

    @Transactional(readOnly = true)
    fun listLocations(warehouseId: Long): List<StorageLocationDto> {
        ensureWarehouseExists(warehouseId)
        return dsl.select(
            LOC_ID, LOC_WH_ID, LOC_PARENT_ID, LOC_CODE, LOC_NAME, LOC_KIND, LOC_PURPOSE,
            LOC_CAPACITY, LOC_MAX_CAPACITY, LOC_ALLOWED_TYPE, LOC_ACTIVE, LOC_CREATED_AT, LOC_CREATED_BY, LOC_VERSION
        )
            .from(LOCATIONS)
            .where(LOC_WH_ID.eq(warehouseId))
            .orderBy(LOC_ID.asc())
            .fetch()
            .map {
                StorageLocationDto(
                    id = it.get(LOC_ID).toString(),
                    warehouseId = it.get(LOC_WH_ID).toString(),
                    parentId = it.get(LOC_PARENT_ID)?.toString(),
                    code = it.get(LOC_CODE)!!,
                    name = it.get(LOC_NAME)!!,
                    kind = it.get(LOC_KIND)!!,
                    purpose = it.get(LOC_PURPOSE)!!,
                    capacity = it.get(LOC_CAPACITY)?.let { c -> support.fmtQty(c) },
                    maxCapacity = it.get(LOC_MAX_CAPACITY)?.let { c -> support.fmtQty(c) },
                    allowedType = it.get(LOC_ALLOWED_TYPE),
                    active = it.get(LOC_ACTIVE)!!,
                    createdAt = support.fmtTs(it.get(LOC_CREATED_AT)),
                    createdBy = it.get(LOC_CREATED_BY).toString(),
                    version = it.get(LOC_VERSION)!!
                )
            }
    }

    @Transactional
    fun createLocation(request: CreateStorageLocationRequest, actorId: Long): StorageLocationDto {
        val whId = support.parseId(request.warehouseId, "warehouseId")
        val parentId = support.parseOptionalId(request.parentId, "parentId")
        val code = request.code.trim()
        val name = request.name.trim()
        val kind = request.kind.trim().uppercase()
        val purpose = request.purpose.trim().uppercase()

        if (code.isEmpty() || name.isEmpty()) {
            throw ValidationException("Код и название ячейки обязательны")
        }
        if (kind !in VALID_KINDS) {
            throw ValidationException("Недопустимый тип ячейки '$kind' (допустимы ZONE, CELL)")
        }
        if (purpose !in VALID_PURPOSES) {
            throw ValidationException("Недопустимое назначение ячейки '$purpose'")
        }
        ensureWarehouseExists(whId)
        val capacity = request.capacity?.takeIf { it.isNotBlank() }?.let { support.parseDecimal(it, "capacity") }
        val maxCapacity = request.maxCapacity?.takeIf { it.isNotBlank() }?.let { support.parseDecimal(it, "maxCapacity") }

        val id = try {
            dsl.insertInto(LOCATIONS)
                .set(LOC_WH_ID, whId)
                .set(LOC_PARENT_ID, parentId)
                .set(LOC_CODE, code)
                .set(LOC_NAME, name)
                .set(LOC_KIND, kind)
                .set(LOC_PURPOSE, purpose)
                .set(LOC_CAPACITY, capacity)
                .set(LOC_MAX_CAPACITY, maxCapacity)
                .set(LOC_ALLOWED_TYPE, request.allowedType?.trim()?.takeIf { it.isNotEmpty() })
                .set(LOC_ACTIVE, true)
                .set(LOC_CREATED_AT, support.nowUtc())
                .set(LOC_CREATED_BY, actorId)
                .returningResult(LOC_ID)
                .fetchOne()!!
                .value1()!!
        } catch (ex: DuplicateKeyException) {
            throw ConflictException("Ячейка '$code' уже существует на складе #$whId", code = "DUPLICATE_LOCATION_CODE")
        }
        support.audit(actorId, "WMS_LOCATION_CREATED", "storage_location", id, mapOf("warehouseId" to whId, "code" to code))
        return listLocations(whId).first { it.id == id.toString() }
    }

    @Transactional(readOnly = true)
    fun suggestLocation(warehouseId: Long, nomenclatureId: Long): SuggestLocationDto {
        ensureWarehouseExists(warehouseId)
        // Prefer an active STORAGE cell already holding positive stock of this nomenclature.
        val existing = dsl.select(LOC_ID, LOC_CODE, LOC_NAME)
            .from(BALANCE)
            .join(POSITION).on(POS_ID.eq(BAL_POSITION_ID))
            .join(LOCATIONS).on(LOC_ID.eq(POS_LOCATION_ID))
            .where(
                LOC_WH_ID.eq(warehouseId)
                    .and(LOC_ACTIVE.isTrue)
                    .and(LOC_PURPOSE.eq("STORAGE"))
                    .and(POS_NOMENCLATURE_ID.eq(nomenclatureId))
                    .and(BAL_PHYSICAL_QTY.gt(BigDecimal.ZERO))
            )
            .orderBy(BAL_PHYSICAL_QTY.desc(), LOC_ID.asc())
            .limit(1)
            .fetchOne()

        if (existing != null) {
            return SuggestLocationDto(
                locationId = existing.get(LOC_ID).toString(),
                code = existing.get(LOC_CODE),
                name = existing.get(LOC_NAME),
                reason = "EXISTING_STOCK"
            )
        }

        // Fallback: first active STORAGE cell in the warehouse.
        val fallback = dsl.select(LOC_ID, LOC_CODE, LOC_NAME)
            .from(LOCATIONS)
            .where(
                LOC_WH_ID.eq(warehouseId)
                    .and(LOC_ACTIVE.isTrue)
                    .and(LOC_PURPOSE.eq("STORAGE"))
                    .and(LOC_KIND.eq("CELL"))
            )
            .orderBy(LOC_ID.asc())
            .limit(1)
            .fetchOne()

        return if (fallback != null) {
            SuggestLocationDto(
                locationId = fallback.get(LOC_ID).toString(),
                code = fallback.get(LOC_CODE),
                name = fallback.get(LOC_NAME),
                reason = "FIRST_ACTIVE_CELL"
            )
        } else {
            SuggestLocationDto(locationId = null, code = null, name = null, reason = "NO_STORAGE_CELL")
        }
    }

    @Transactional(readOnly = true)
    fun listLots(nomenclatureId: Long?): List<LotDto> {
        var condition: org.jooq.Condition = DSL.trueCondition()
        if (nomenclatureId != null) {
            condition = condition.and(LOT_NOM_ID.eq(nomenclatureId))
        }
        return dsl.select(LOT_ID, LOT_NOM_ID, LOT_NUMBER, LOT_MFG_DATE, LOT_EXPIRY_DATE, LOT_CREATED_AT, LOT_CREATED_BY)
            .from(LOTS)
            .where(condition)
            .orderBy(LOT_EXPIRY_DATE.asc().nullsLast(), LOT_ID.desc())
            .fetch()
            .map {
                LotDto(
                    id = it.get(LOT_ID).toString(),
                    nomenclatureId = it.get(LOT_NOM_ID).toString(),
                    lotNumber = it.get(LOT_NUMBER)!!,
                    manufactureDate = it.get(LOT_MFG_DATE)?.toString(),
                    expiryDate = it.get(LOT_EXPIRY_DATE)?.toString(),
                    createdAt = support.fmtTs(it.get(LOT_CREATED_AT)),
                    createdBy = it.get(LOT_CREATED_BY).toString()
                )
            }
    }

    @Transactional(readOnly = true)
    fun listSerials(nomenclatureId: Long?): List<SerialItemDto> {
        var condition: org.jooq.Condition = DSL.trueCondition()
        if (nomenclatureId != null) {
            condition = condition.and(SER_NOM_ID.eq(nomenclatureId))
        }
        return dsl.select(
            SER_ID, SER_NOM_ID, SER_LOT_ID, SER_NUMBER, POS_LOCATION_ID,
            SER_CAL_DATE, SER_CAL_EXPIRY_DATE, SER_CREATED_AT, SER_CREATED_BY
        )
            .from(SERIALS)
            .leftJoin(SERIAL_LOC).on(SL_SERIAL_ID.eq(SER_ID))
            .leftJoin(POSITION).on(POS_ID.eq(SL_POSITION_ID))
            .where(condition)
            .orderBy(SER_ID.desc())
            .fetch()
            .map {
                SerialItemDto(
                    id = it.get(SER_ID).toString(),
                    nomenclatureId = it.get(SER_NOM_ID).toString(),
                    lotId = it.get(SER_LOT_ID)?.toString(),
                    serialNumber = it.get(SER_NUMBER)!!,
                    currentLocationId = it.get(POS_LOCATION_ID)?.toString(),
                    calibrationDate = it.get(SER_CAL_DATE)?.toString(),
                    calibrationExpiryDate = it.get(SER_CAL_EXPIRY_DATE)?.toString(),
                    createdAt = support.fmtTs(it.get(SER_CREATED_AT)),
                    createdBy = it.get(SER_CREATED_BY).toString()
                )
            }
    }

    @Transactional
    fun updateSerialCalibration(serialId: Long, request: UpdateSerialCalibrationRequest, actorId: Long): SerialItemDto {
        val calDate = support.parseOptionalDate(request.calibrationDate, "calibrationDate")
        val calExpiry = support.parseOptionalDate(request.calibrationExpiryDate, "calibrationExpiryDate")
        if (calDate != null && calExpiry != null && calExpiry.isBefore(calDate)) {
            throw ValidationException("Дата окончания калибровки не может быть раньше даты калибровки")
        }
        val updated = dsl.update(SERIALS)
            .set(SER_CAL_DATE, calDate)
            .set(SER_CAL_EXPIRY_DATE, calExpiry)
            .where(SER_ID.eq(serialId))
            .execute()
        if (updated == 0) {
            throw NotFoundException("Серийный номер #$serialId не найден")
        }
        support.audit(actorId, "WMS_SERIAL_CALIBRATION_UPDATED", "serial_item", serialId)
        return listSerials(null).first { it.id == serialId.toString() }
    }

    @Transactional(readOnly = true)
    fun listStock(warehouseId: Long?, nomenclatureId: Long?, locationId: Long?): List<StockBalanceDto> {
        var condition = BAL_PHYSICAL_QTY.gt(BigDecimal.ZERO)
        if (warehouseId != null) condition = condition.and(LOC_WH_ID.eq(warehouseId))
        if (nomenclatureId != null) condition = condition.and(POS_NOMENCLATURE_ID.eq(nomenclatureId))
        if (locationId != null) condition = condition.and(POS_LOCATION_ID.eq(locationId))

        return dsl.select(
            BAL_POSITION_ID, LOC_WH_ID, WH_CODE, POS_LOCATION_ID, LOC_CODE, LOC_PURPOSE,
            POS_NOMENCLATURE_ID, NOM_CODE, NOM_NAME, NOM_UNIT,
            POS_LOT_ID, LOT_NUMBER, LOT_EXPIRY_DATE,
            POS_SERIAL_ID, SER_NUMBER,
            BAL_PHYSICAL_QTY, BAL_RESERVED_QTY, BAL_VERSION, BAL_UPDATED_AT
        )
            .from(BALANCE)
            .join(POSITION).on(POS_ID.eq(BAL_POSITION_ID))
            .join(LOCATIONS).on(LOC_ID.eq(POS_LOCATION_ID))
            .join(WAREHOUSES).on(WH_ID.eq(LOC_WH_ID))
            .join(NOMENCLATURE).on(NOM_ID.eq(POS_NOMENCLATURE_ID))
            .leftJoin(LOTS).on(LOT_ID.eq(POS_LOT_ID))
            .leftJoin(SERIALS).on(SER_ID.eq(POS_SERIAL_ID))
            .where(condition)
            .orderBy(WH_ID.asc(), LOC_CODE.asc(), NOM_CODE.asc(), BAL_POSITION_ID.asc())
            .fetch()
            .map {
                val phys = it.get(BAL_PHYSICAL_QTY)!!
                val res = it.get(BAL_RESERVED_QTY)!!
                StockBalanceDto(
                    positionId = it.get(BAL_POSITION_ID).toString(),
                    warehouseId = it.get(LOC_WH_ID).toString(),
                    warehouseCode = it.get(WH_CODE)!!,
                    locationId = it.get(POS_LOCATION_ID).toString(),
                    locationCode = it.get(LOC_CODE)!!,
                    locationPurpose = it.get(LOC_PURPOSE)!!,
                    nomenclatureId = it.get(POS_NOMENCLATURE_ID).toString(),
                    nomenclatureCode = it.get(NOM_CODE)!!,
                    nomenclatureName = it.get(NOM_NAME)!!,
                    unit = it.get(NOM_UNIT)!!,
                    lotId = it.get(POS_LOT_ID)?.toString(),
                    lotNumber = it.get(LOT_NUMBER),
                    expiryDate = it.get(LOT_EXPIRY_DATE)?.toString(),
                    serialId = it.get(POS_SERIAL_ID)?.toString(),
                    serialNumber = it.get(SER_NUMBER),
                    physicalQty = support.fmtQty(phys),
                    reservedQty = support.fmtQty(res),
                    availableQty = support.fmtQty(phys.subtract(res)),
                    version = it.get(BAL_VERSION)!!,
                    updatedAt = support.fmtTs(it.get(BAL_UPDATED_AT))
                )
            }
    }

    @Transactional(readOnly = true)
    fun listMovements(
        warehouseId: Long?,
        nomenclatureId: Long?,
        type: String?,
        limit: Int?,
        cursor: String?
    ): PageResponse<StockMovementDto> {
        val pageSize = support.normalizeLimit(limit)
        val scope = "movements|wh=${warehouseId ?: ""}|nom=${nomenclatureId ?: ""}|type=${type ?: ""}"
        val lastPostingId = support.decodeCursor(cursor, scope)

        var condition: org.jooq.Condition = DSL.trueCondition()
        if (warehouseId != null) condition = condition.and(LOC_WH_ID.eq(warehouseId))
        if (nomenclatureId != null) condition = condition.and(POS_NOMENCLATURE_ID.eq(nomenclatureId))
        if (!type.isNullOrBlank()) condition = condition.and(POST_MOVEMENT_TYPE.eq(type.trim().uppercase()))
        if (lastPostingId != null) condition = condition.and(POST_ID.lt(lastPostingId))

        val rows = dsl.select(
            POST_ID, POST_MOVEMENT_TYPE, POST_DOCUMENT_TYPE, POST_DOCUMENT_ID,
            LEG_POSITION_ID, LOC_WH_ID, POS_LOCATION_ID, LOC_CODE,
            POS_NOMENCLATURE_ID, NOM_CODE, NOM_NAME,
            POS_LOT_ID, POS_SERIAL_ID, LEG_DELTA, POST_NOTE, POST_CREATED_BY, POST_CREATED_AT
        )
            .from(LEG)
            .join(POSTING).on(POST_ID.eq(LEG_POSTING_ID))
            .join(POSITION).on(POS_ID.eq(LEG_POSITION_ID))
            .join(LOCATIONS).on(LOC_ID.eq(POS_LOCATION_ID))
            .join(NOMENCLATURE).on(NOM_ID.eq(POS_NOMENCLATURE_ID))
            .where(condition)
            .orderBy(POST_ID.desc(), LEG_POSITION_ID.asc())
            .limit(pageSize + 1)
            .fetch()

        val hasMore = rows.size > pageSize
        val pageRows = if (hasMore) rows.subList(0, pageSize) else rows
        val items = pageRows.map {
            StockMovementDto(
                postingId = it.get(POST_ID).toString(),
                movementType = it.get(POST_MOVEMENT_TYPE)!!,
                documentType = it.get(POST_DOCUMENT_TYPE)!!,
                documentId = it.get(POST_DOCUMENT_ID).toString(),
                positionId = it.get(LEG_POSITION_ID).toString(),
                warehouseId = it.get(LOC_WH_ID).toString(),
                locationId = it.get(POS_LOCATION_ID).toString(),
                locationCode = it.get(LOC_CODE)!!,
                nomenclatureId = it.get(POS_NOMENCLATURE_ID).toString(),
                nomenclatureCode = it.get(NOM_CODE)!!,
                nomenclatureName = it.get(NOM_NAME)!!,
                lotId = it.get(POS_LOT_ID)?.toString(),
                serialId = it.get(POS_SERIAL_ID)?.toString(),
                delta = support.fmtQty(it.get(LEG_DELTA)),
                note = it.get(POST_NOTE),
                createdBy = it.get(POST_CREATED_BY).toString(),
                createdAt = support.fmtTs(it.get(POST_CREATED_AT))
            )
        }
        val nextCursor = if (hasMore && items.isNotEmpty()) {
            support.encodeCursor(items.last().postingId.toLong(), scope)
        } else null
        return PageResponse(items = items, nextCursor = nextCursor)
    }

    @Transactional(readOnly = true)
    fun listLowStock(): List<LowStockItemDto> {
        val stockAgg = dsl.select(
            POS_NOMENCLATURE_ID.`as`("nom_id"),
            DSL.coalesce(DSL.sum(BAL_PHYSICAL_QTY), BigDecimal.ZERO).`as`("phys"),
            DSL.coalesce(DSL.sum(BAL_RESERVED_QTY), BigDecimal.ZERO).`as`("res")
        )
            .from(BALANCE)
            .join(POSITION).on(POS_ID.eq(BAL_POSITION_ID))
            .groupBy(POS_NOMENCLATURE_ID)
            .asTable("agg")

        val aggNomId = stockAgg.field("nom_id", Long::class.javaObjectType)!!
        val aggPhys = stockAgg.field("phys", BigDecimal::class.java)!!
        val aggRes = stockAgg.field("res", BigDecimal::class.java)!!

        return dsl.select(
            NOM_ID, NOM_CODE, NOM_NAME, NOM_UNIT, NOM_MIN_STOCK, NOM_SAFETY_STOCK,
            DSL.coalesce(aggPhys, BigDecimal.ZERO).`as`("phys"),
            DSL.coalesce(aggRes, BigDecimal.ZERO).`as`("res")
        )
            .from(NOMENCLATURE)
            .leftJoin(stockAgg).on(aggNomId.eq(NOM_ID))
            .where(NOM_ARCHIVED.isFalse.and(NOM_MIN_STOCK.gt(BigDecimal.ZERO).or(NOM_SAFETY_STOCK.gt(BigDecimal.ZERO))))
            .fetch()
            .mapNotNull {
                val phys = it.get("phys", BigDecimal::class.java) ?: BigDecimal.ZERO
                val res = it.get("res", BigDecimal::class.java) ?: BigDecimal.ZERO
                val avail = phys.subtract(res)
                val minStock = it.get(NOM_MIN_STOCK) ?: BigDecimal.ZERO
                val safetyStock = it.get(NOM_SAFETY_STOCK) ?: BigDecimal.ZERO
                val threshold = maxOf(minStock, safetyStock)
                if (avail < threshold) {
                    LowStockItemDto(
                        nomenclatureId = it.get(NOM_ID).toString(),
                        code = it.get(NOM_CODE)!!,
                        name = it.get(NOM_NAME)!!,
                        unit = it.get(NOM_UNIT)!!,
                        physicalQty = support.fmtQty(phys),
                        reservedQty = support.fmtQty(res),
                        availableQty = support.fmtQty(avail),
                        minStock = support.fmtQty(minStock),
                        safetyStock = support.fmtQty(safetyStock),
                        deficitQty = support.fmtQty(threshold.subtract(avail))
                    )
                } else null
            }
    }

    fun ensureWarehouseExists(warehouseId: Long) {
        val exists = dsl.fetchExists(dsl.selectOne().from(WAREHOUSES).where(WH_ID.eq(warehouseId)))
        if (!exists) throw NotFoundException("Склад #$warehouseId не найден")
    }

    companion object {
        private val VALID_KINDS = setOf("ZONE", "CELL")
        private val VALID_PURPOSES = setOf("STORAGE", "RECEIVING", "SHIPPING", "QUARANTINE", "DEFECT", "TEMPORARY")

        private val WAREHOUSES = DSL.table(DSL.name("wms", "warehouses"))
        private val WH_ID = DSL.field(DSL.name("wms", "warehouses", "id"), Long::class.javaObjectType)
        private val WH_CODE = DSL.field(DSL.name("wms", "warehouses", "code"), String::class.java)
        private val WH_NAME = DSL.field(DSL.name("wms", "warehouses", "name"), String::class.java)
        private val WH_ADDRESS = DSL.field(DSL.name("wms", "warehouses", "address"), String::class.java)
        private val WH_ACTIVE = DSL.field(DSL.name("wms", "warehouses", "active"), Boolean::class.javaObjectType)
        private val WH_CREATED_AT = DSL.field(DSL.name("wms", "warehouses", "created_at"), OffsetDateTime::class.java)
        private val WH_CREATED_BY = DSL.field(DSL.name("wms", "warehouses", "created_by"), Long::class.javaObjectType)
        private val WH_VERSION = DSL.field(DSL.name("wms", "warehouses", "version"), Long::class.javaObjectType)

        private val LOCATIONS = DSL.table(DSL.name("wms", "storage_locations"))
        private val LOC_ID = DSL.field(DSL.name("wms", "storage_locations", "id"), Long::class.javaObjectType)
        private val LOC_WH_ID = DSL.field(DSL.name("wms", "storage_locations", "warehouse_id"), Long::class.javaObjectType)
        private val LOC_PARENT_ID = DSL.field(DSL.name("wms", "storage_locations", "parent_id"), Long::class.javaObjectType)
        private val LOC_CODE = DSL.field(DSL.name("wms", "storage_locations", "code"), String::class.java)
        private val LOC_NAME = DSL.field(DSL.name("wms", "storage_locations", "name"), String::class.java)
        private val LOC_KIND = DSL.field(DSL.name("wms", "storage_locations", "kind"), String::class.java)
        private val LOC_PURPOSE = DSL.field(DSL.name("wms", "storage_locations", "purpose"), String::class.java)
        private val LOC_CAPACITY = DSL.field(DSL.name("wms", "storage_locations", "capacity"), BigDecimal::class.java)
        private val LOC_MAX_CAPACITY = DSL.field(DSL.name("wms", "storage_locations", "max_capacity"), BigDecimal::class.java)
        private val LOC_ALLOWED_TYPE = DSL.field(DSL.name("wms", "storage_locations", "allowed_type"), String::class.java)
        private val LOC_ACTIVE = DSL.field(DSL.name("wms", "storage_locations", "active"), Boolean::class.javaObjectType)
        private val LOC_CREATED_AT = DSL.field(DSL.name("wms", "storage_locations", "created_at"), OffsetDateTime::class.java)
        private val LOC_CREATED_BY = DSL.field(DSL.name("wms", "storage_locations", "created_by"), Long::class.javaObjectType)
        private val LOC_VERSION = DSL.field(DSL.name("wms", "storage_locations", "version"), Long::class.javaObjectType)

        private val LOTS = DSL.table(DSL.name("wms", "lots"))
        private val LOT_ID = DSL.field(DSL.name("wms", "lots", "id"), Long::class.javaObjectType)
        private val LOT_NOM_ID = DSL.field(DSL.name("wms", "lots", "nomenclature_id"), Long::class.javaObjectType)
        private val LOT_NUMBER = DSL.field(DSL.name("wms", "lots", "lot_number"), String::class.java)
        private val LOT_MFG_DATE = DSL.field(DSL.name("wms", "lots", "manufacture_date"), LocalDate::class.java)
        private val LOT_EXPIRY_DATE = DSL.field(DSL.name("wms", "lots", "expiry_date"), LocalDate::class.java)
        private val LOT_CREATED_AT = DSL.field(DSL.name("wms", "lots", "created_at"), OffsetDateTime::class.java)
        private val LOT_CREATED_BY = DSL.field(DSL.name("wms", "lots", "created_by"), Long::class.javaObjectType)

        private val SERIALS = DSL.table(DSL.name("wms", "serial_items"))
        private val SER_ID = DSL.field(DSL.name("wms", "serial_items", "id"), Long::class.javaObjectType)
        private val SER_NOM_ID = DSL.field(DSL.name("wms", "serial_items", "nomenclature_id"), Long::class.javaObjectType)
        private val SER_LOT_ID = DSL.field(DSL.name("wms", "serial_items", "lot_id"), Long::class.javaObjectType)
        private val SER_NUMBER = DSL.field(DSL.name("wms", "serial_items", "serial_number"), String::class.java)
        private val SER_CAL_DATE = DSL.field(DSL.name("wms", "serial_items", "calibration_date"), LocalDate::class.java)
        private val SER_CAL_EXPIRY_DATE = DSL.field(DSL.name("wms", "serial_items", "calibration_expiry_date"), LocalDate::class.java)
        private val SER_CREATED_AT = DSL.field(DSL.name("wms", "serial_items", "created_at"), OffsetDateTime::class.java)
        private val SER_CREATED_BY = DSL.field(DSL.name("wms", "serial_items", "created_by"), Long::class.javaObjectType)

        private val SERIAL_LOC = DSL.table(DSL.name("wms", "serial_location"))
        private val SL_SERIAL_ID = DSL.field(DSL.name("wms", "serial_location", "serial_id"), Long::class.javaObjectType)
        private val SL_POSITION_ID = DSL.field(DSL.name("wms", "serial_location", "position_id"), Long::class.javaObjectType)

        private val POSITION = DSL.table(DSL.name("wms", "position"))
        private val POS_ID = DSL.field(DSL.name("wms", "position", "id"), Long::class.javaObjectType)
        private val POS_LOCATION_ID = DSL.field(DSL.name("wms", "position", "location_id"), Long::class.javaObjectType)
        private val POS_NOMENCLATURE_ID = DSL.field(DSL.name("wms", "position", "nomenclature_id"), Long::class.javaObjectType)
        private val POS_LOT_ID = DSL.field(DSL.name("wms", "position", "lot_id"), Long::class.javaObjectType)
        private val POS_SERIAL_ID = DSL.field(DSL.name("wms", "position", "serial_id"), Long::class.javaObjectType)

        private val BALANCE = DSL.table(DSL.name("wms", "balance"))
        private val BAL_POSITION_ID = DSL.field(DSL.name("wms", "balance", "position_id"), Long::class.javaObjectType)
        private val BAL_PHYSICAL_QTY = DSL.field(DSL.name("wms", "balance", "physical_qty"), BigDecimal::class.java)
        private val BAL_RESERVED_QTY = DSL.field(DSL.name("wms", "balance", "reserved_qty"), BigDecimal::class.java)
        private val BAL_VERSION = DSL.field(DSL.name("wms", "balance", "version"), Long::class.javaObjectType)
        private val BAL_UPDATED_AT = DSL.field(DSL.name("wms", "balance", "updated_at"), OffsetDateTime::class.java)

        private val POSTING = DSL.table(DSL.name("wms", "posting"))
        private val POST_ID = DSL.field(DSL.name("wms", "posting", "id"), Long::class.javaObjectType)
        private val POST_MOVEMENT_TYPE = DSL.field(DSL.name("wms", "posting", "movement_type"), String::class.java)
        private val POST_DOCUMENT_TYPE = DSL.field(DSL.name("wms", "posting", "document_type"), String::class.java)
        private val POST_DOCUMENT_ID = DSL.field(DSL.name("wms", "posting", "document_id"), Long::class.javaObjectType)
        private val POST_NOTE = DSL.field(DSL.name("wms", "posting", "note"), String::class.java)
        private val POST_CREATED_BY = DSL.field(DSL.name("wms", "posting", "created_by"), Long::class.javaObjectType)
        private val POST_CREATED_AT = DSL.field(DSL.name("wms", "posting", "created_at"), OffsetDateTime::class.java)

        private val LEG = DSL.table(DSL.name("wms", "leg"))
        private val LEG_POSTING_ID = DSL.field(DSL.name("wms", "leg", "posting_id"), Long::class.javaObjectType)
        private val LEG_POSITION_ID = DSL.field(DSL.name("wms", "leg", "position_id"), Long::class.javaObjectType)
        private val LEG_DELTA = DSL.field(DSL.name("wms", "leg", "delta"), BigDecimal::class.java)

        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("catalog", "nomenclature", "code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("catalog", "nomenclature", "name"), String::class.java)
        private val NOM_UNIT = DSL.field(DSL.name("catalog", "nomenclature", "unit"), String::class.java)
        private val NOM_ARCHIVED = DSL.field(DSL.name("catalog", "nomenclature", "archived"), Boolean::class.javaObjectType)
        private val NOM_MIN_STOCK = DSL.field(DSL.name("catalog", "nomenclature", "min_stock"), BigDecimal::class.java)
        private val NOM_SAFETY_STOCK = DSL.field(DSL.name("catalog", "nomenclature", "safety_stock"), BigDecimal::class.java)
    }
}
