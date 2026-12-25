package org.supply.catalog.internal

import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.Record
import org.jooq.impl.DSL
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId

@Repository
class CatalogRepository(private val dsl: DSLContext) {

    data class NomenclatureRow(
        val id: Long,
        val code: String,
        val name: String,
        val description: String?,
        val type: String,
        val unit: String,
        val lotTracked: Boolean,
        val serialTracked: Boolean,
        val archived: Boolean,
        val createdAt: OffsetDateTime?,
        val createdBy: Long,
        val version: Long,
        val minStock: BigDecimal,
        val safetyStock: BigDecimal,
        val leadTimeDays: Int,
        val minOrderQty: BigDecimal,
        val orderMultiple: BigDecimal,
        val categoryId: Long?,
        val article: String?,
        val manufacturer: String?,
        val manufacturerModel: String?,
        val weightKg: BigDecimal?,
        val lengthMm: BigDecimal?,
        val widthMm: BigDecimal?,
        val heightMm: BigDecimal?,
        val storageConditions: String?,
        val productModelId: Long?
    )

    data class CategoryRow(
        val id: Long,
        val parentId: Long?,
        val code: String,
        val name: String,
        val archived: Boolean,
        val version: Long
    )

    data class BarcodeRow(
        val id: Long,
        val nomenclatureId: Long,
        val barcode: String,
        val packageType: String,
        val quantityInPackage: BigDecimal,
        val createdAt: OffsetDateTime?
    )

    data class AttributeRow(
        val id: Long,
        val name: String,
        val value: String,
        val unit: String?,
        val sortOrder: Int
    )

    data class AttributeValue(
        val name: String,
        val value: String,
        val unit: String?
    )

    data class UnitConversionRow(
        val id: Long,
        val nomenclatureId: Long,
        val fromUnit: String,
        val toUnit: String,
        val factor: BigDecimal
    )

    data class AnalogRow(
        val id: Long,
        val nomenclatureId: Long,
        val analogNomenclatureId: Long,
        val analogCode: String,
        val analogName: String,
        val conversionFactor: BigDecimal,
        val applicabilityCondition: String?,
        val priority: Int,
        val active: Boolean,
        val requiresApproval: Boolean
    )

    data class WarehouseRefRow(
        val id: Long,
        val code: String,
        val name: String
    )

    data class StockRow(
        val positionId: Long,
        val warehouseId: Long,
        val locationId: Long,
        val locationCode: String,
        val locationPurpose: String,
        val nomenclatureId: Long,
        val lotId: Long?,
        val lotNumber: String?,
        val serialId: Long?,
        val serialNumber: String?,
        val physicalQty: BigDecimal,
        val reservedQty: BigDecimal,
        val availableQty: BigDecimal,
        val version: Long
    )

    data class LotRow(
        val id: Long,
        val nomenclatureId: Long,
        val lotNumber: String,
        val manufactureDate: LocalDate?,
        val expiryDate: LocalDate?,
        val createdAt: OffsetDateTime?
    )

    data class SerialRow(
        val id: Long,
        val nomenclatureId: Long,
        val lotId: Long?,
        val serialNumber: String,
        val createdAt: OffsetDateTime?,
        val calibrationDate: LocalDate?,
        val calibrationExpiryDate: LocalDate?
    )

    data class MovementRow(
        val id: Long,
        val type: String,
        val nomenclatureId: Long,
        val lotNumber: String?,
        val serialNumber: String?,
        val fromLocationCode: String?,
        val toLocationCode: String?,
        val quantity: BigDecimal,
        val documentType: String,
        val documentId: Long,
        val note: String?,
        val createdBy: Long,
        val createdByName: String,
        val createdAt: OffsetDateTime?
    )

    data class MovementDeltaRow(
        val type: String,
        val delta: BigDecimal,
        val createdAt: OffsetDateTime
    )

    data class ReservationRow(
        val id: Long,
        val number: String,
        val reasonType: String,
        val projectId: Long?,
        val taskId: Long?,
        val reasonNote: String?,
        val warehouseName: String,
        val locationCode: String?,
        val lotNumber: String?,
        val serialNumber: String?,
        val quantity: BigDecimal,
        val issuedQuantity: BigDecimal,
        val status: String,
        val ownerName: String,
        val expiresAt: OffsetDateTime?,
        val createdAt: OffsetDateTime?
    )

    data class HistoryRow(
        val id: Long,
        val action: String,
        val payloadJson: String?,
        val userName: String?,
        val createdAt: OffsetDateTime
    )

    data class CardFields(
        val name: String,
        val description: String?,
        val categoryId: Long?,
        val article: String?,
        val manufacturer: String?,
        val manufacturerModel: String?,
        val weightKg: BigDecimal?,
        val lengthMm: BigDecimal?,
        val widthMm: BigDecimal?,
        val heightMm: BigDecimal?,
        val storageConditions: String?,
        val productModelId: Long?,
        val minStock: BigDecimal,
        val safetyStock: BigDecimal,
        val leadTimeDays: Int,
        val minOrderQty: BigDecimal,
        val orderMultiple: BigDecimal
    )

    data class MovementFilter(
        val type: String?,
        val from: LocalDate?,
        val to: LocalDate?,
        val before: Long?
    )

    // --- Nomenclature ---

    fun findNomenclatureById(id: Long): NomenclatureRow? =
        dsl.select(
            NOM_ID, NOM_CODE, NOM_NAME, NOM_DESC, NOM_TYPE, NOM_UNIT,
            NOM_LOT_TRACKED, NOM_SERIAL_TRACKED, NOM_ARCHIVED,
            NOM_CREATED_AT, NOM_CREATED_BY, NOM_VERSION,
            NOM_MIN_STOCK, NOM_SAFETY_STOCK, NOM_LEAD_TIME_DAYS,
            NOM_MIN_ORDER_QTY, NOM_ORDER_MULTIPLE,
            NOM_CATEGORY_ID, NOM_ARTICLE, NOM_MANUFACTURER, NOM_MANUFACTURER_MODEL,
            NOM_WEIGHT_KG, NOM_LENGTH_MM, NOM_WIDTH_MM, NOM_HEIGHT_MM,
            NOM_STORAGE_CONDITIONS, NOM_PRODUCT_MODEL_ID
        )
            .from(NOMENCLATURE)
            .where(NOM_ID.eq(id))
            .fetchOne(::mapNomenclature)

    fun updateCard(id: Long, fields: CardFields, expectedVersion: Long): Long? =
        dsl.update(NOMENCLATURE)
            .set(NOM_NAME, fields.name)
            .set(NOM_DESC, fields.description)
            .set(NOM_CATEGORY_ID, fields.categoryId)
            .set(NOM_ARTICLE, fields.article)
            .set(NOM_MANUFACTURER, fields.manufacturer)
            .set(NOM_MANUFACTURER_MODEL, fields.manufacturerModel)
            .set(NOM_WEIGHT_KG, fields.weightKg)
            .set(NOM_LENGTH_MM, fields.lengthMm)
            .set(NOM_WIDTH_MM, fields.widthMm)
            .set(NOM_HEIGHT_MM, fields.heightMm)
            .set(NOM_STORAGE_CONDITIONS, fields.storageConditions)
            .set(NOM_PRODUCT_MODEL_ID, fields.productModelId)
            .set(NOM_MIN_STOCK, fields.minStock)
            .set(NOM_SAFETY_STOCK, fields.safetyStock)
            .set(NOM_LEAD_TIME_DAYS, fields.leadTimeDays)
            .set(NOM_MIN_ORDER_QTY, fields.minOrderQty)
            .set(NOM_ORDER_MULTIPLE, fields.orderMultiple)
            .set(NOM_VERSION, NOM_VERSION.plus(1L))
            .where(NOM_ID.eq(id).and(NOM_VERSION.eq(expectedVersion)))
            .returning(NOM_VERSION)
            .fetchOne(NOM_VERSION)

    fun nomenclatureLinkedToModel(productModelId: Long, excludeId: Long): String? =
        dsl.select(NOM_CODE)
            .from(NOMENCLATURE)
            .where(NOM_PRODUCT_MODEL_ID.eq(productModelId).and(NOM_ID.ne(excludeId)))
            .fetchOne(NOM_CODE)

    // --- Categories ---

    fun listCategories(): List<CategoryRow> =
        dsl.select(CAT_ID, CAT_PARENT_ID, CAT_CODE, CAT_NAME, CAT_ARCHIVED, CAT_VERSION)
            .from(CATEGORIES)
            .orderBy(CAT_ID.asc())
            .fetch(::mapCategory)

    fun lockCategories(): List<CategoryRow> {
        dsl.execute("SELECT pg_advisory_xact_lock(hashtextextended('catalog.nomenclature_categories.tree', 0))")
        return listCategories()
    }

    fun findCategory(id: Long): CategoryRow? =
        dsl.select(CAT_ID, CAT_PARENT_ID, CAT_CODE, CAT_NAME, CAT_ARCHIVED, CAT_VERSION)
            .from(CATEGORIES)
            .where(CAT_ID.eq(id))
            .fetchOne(::mapCategory)

    fun categoryCodeExists(code: String): Boolean =
        dsl.fetchExists(
            dsl.selectOne().from(CATEGORIES).where(CAT_CODE.eq(code))
        )

    fun createCategory(code: String, name: String, parentId: Long?, createdBy: Long): CategoryRow {
        val id = dsl.insertInto(CATEGORIES)
            .set(CAT_CODE, code)
            .set(CAT_NAME, name)
            .set(CAT_PARENT_ID, parentId)
            .set(CAT_CREATED_BY, createdBy)
            .returningResult(CAT_ID)
            .fetchOne(CAT_ID)!!
        return findCategory(id)!!
    }

    fun updateCategory(id: Long, name: String, parentId: Long?, archived: Boolean, expectedVersion: Long): CategoryRow? {
        val updated = dsl.update(CATEGORIES)
            .set(CAT_NAME, name)
            .set(CAT_PARENT_ID, parentId)
            .set(CAT_ARCHIVED, archived)
            .set(CAT_VERSION, CAT_VERSION.plus(1L))
            .where(CAT_ID.eq(id).and(CAT_VERSION.eq(expectedVersion)))
            .returning(CAT_ID)
            .fetchOne(CAT_ID)
        return updated?.let { findCategory(it) }
    }

    // --- Attributes, barcodes, conversions, analogs, warehouses ---

    fun listBarcodes(nomenclatureId: Long): List<BarcodeRow> =
        dsl.select(BC_ID, BC_NOM_ID, BC_BARCODE, BC_PKG_TYPE, BC_QTY_IN_PKG, BC_CREATED_AT)
            .from(BARCODES)
            .where(BC_NOM_ID.eq(nomenclatureId))
            .orderBy(BC_ID.asc())
            .fetch { r ->
                BarcodeRow(
                    id = r.get(BC_ID)!!,
                    nomenclatureId = r.get(BC_NOM_ID)!!,
                    barcode = r.get(BC_BARCODE)!!,
                    packageType = r.get(BC_PKG_TYPE)!!,
                    quantityInPackage = r.get(BC_QTY_IN_PKG)!!,
                    createdAt = r.get(BC_CREATED_AT)
                )
            }

    fun listAttributes(nomenclatureId: Long): List<AttributeRow> =
        dsl.select(ATTR_ID, ATTR_NAME, ATTR_VALUE, ATTR_UNIT, ATTR_SORT_ORDER)
            .from(ATTRIBUTES)
            .where(ATTR_NOM_ID.eq(nomenclatureId))
            .orderBy(ATTR_SORT_ORDER.asc(), ATTR_ID.asc())
            .fetch { r ->
                AttributeRow(
                    id = r.get(ATTR_ID)!!,
                    name = r.get(ATTR_NAME)!!,
                    value = r.get(ATTR_VALUE)!!,
                    unit = r.get(ATTR_UNIT),
                    sortOrder = r.get(ATTR_SORT_ORDER) ?: 0
                )
            }

    fun replaceAttributes(nomenclatureId: Long, attributes: List<AttributeValue>) {
        dsl.deleteFrom(ATTRIBUTES)
            .where(ATTR_NOM_ID.eq(nomenclatureId))
            .execute()
        attributes.forEachIndexed { idx, attr ->
            dsl.insertInto(ATTRIBUTES)
                .set(ATTR_NOM_ID, nomenclatureId)
                .set(ATTR_NAME, attr.name)
                .set(ATTR_VALUE, attr.value)
                .set(ATTR_UNIT, attr.unit)
                .set(ATTR_SORT_ORDER, idx)
                .execute()
        }
    }

    fun listUnitConversions(nomenclatureId: Long): List<UnitConversionRow> =
        dsl.select(UC_ID, UC_NOM_ID, UC_FROM_UNIT, UC_TO_UNIT, UC_FACTOR)
            .from(UNIT_CONVERSIONS)
            .where(UC_NOM_ID.eq(nomenclatureId))
            .orderBy(UC_ID.asc())
            .fetch { r ->
                UnitConversionRow(
                    id = r.get(UC_ID)!!,
                    nomenclatureId = r.get(UC_NOM_ID)!!,
                    fromUnit = r.get(UC_FROM_UNIT)!!,
                    toUnit = r.get(UC_TO_UNIT)!!,
                    factor = r.get(UC_FACTOR)!!
                )
            }

    fun listAnalogs(nomenclatureId: Long): List<AnalogRow> =
        dsl.select(
            AN_ID, AN_NOM_ID, AN_ANALOG_ID, NOM_CODE, NOM_NAME,
            AN_FACTOR, AN_CONDITION, AN_PRIORITY, AN_ACTIVE, AN_REQUIRES_APPROVAL
        )
            .from(ANALOGS)
            .join(NOMENCLATURE).on(NOM_ID.eq(AN_ANALOG_ID))
            .where(AN_NOM_ID.eq(nomenclatureId))
            .orderBy(AN_PRIORITY.asc(), AN_ID.asc())
            .fetch(::mapAnalog)

    fun listAnalogOf(nomenclatureId: Long): List<AnalogRow> =
        dsl.select(
            AN_ID, AN_NOM_ID, AN_ANALOG_ID, NOM_CODE, NOM_NAME,
            AN_FACTOR, AN_CONDITION, AN_PRIORITY, AN_ACTIVE, AN_REQUIRES_APPROVAL
        )
            .from(ANALOGS)
            .join(NOMENCLATURE).on(NOM_ID.eq(AN_NOM_ID))
            .where(AN_ANALOG_ID.eq(nomenclatureId))
            .orderBy(AN_PRIORITY.asc(), AN_ID.asc())
            .fetch(::mapAnalog)

    fun listAllowedWarehouses(nomenclatureId: Long): List<WarehouseRefRow> =
        dsl.select(WH_ID, WH_CODE, WH_NAME)
            .from(ALLOWED_WH)
            .join(WAREHOUSES).on(WH_ID.eq(AW_WH_ID))
            .where(AW_NOM_ID.eq(nomenclatureId))
            .orderBy(WH_CODE.asc())
            .fetch { r -> WarehouseRefRow(r.get(WH_ID)!!, r.get(WH_CODE)!!, r.get(WH_NAME)!!) }

    fun existingWarehouseIds(ids: List<Long>): Set<Long> {
        if (ids.isEmpty()) return emptySet()
        return dsl.select(WH_ID)
            .from(WAREHOUSES)
            .where(WH_ID.`in`(ids))
            .fetchSet(WH_ID)
    }

    fun replaceAllowedWarehouses(nomenclatureId: Long, warehouseIds: List<Long>) {
        dsl.deleteFrom(ALLOWED_WH)
            .where(AW_NOM_ID.eq(nomenclatureId))
            .execute()
        warehouseIds.forEach { whId ->
            dsl.insertInto(ALLOWED_WH)
                .set(AW_NOM_ID, nomenclatureId)
                .set(AW_WH_ID, whId)
                .execute()
        }
    }

    fun listWarehousesMap(): Map<Long, WarehouseRefRow> =
        dsl.select(WH_ID, WH_CODE, WH_NAME)
            .from(WAREHOUSES)
            .fetchMap(WH_ID) { r ->
                WarehouseRefRow(r.get(WH_ID)!!, r.get(WH_CODE)!!, r.get(WH_NAME)!!)
            }

    // --- Stock ledger (wms.position / wms.balance / wms.posting / wms.leg) ---

    fun selectStock(nomenclatureId: Long): List<StockRow> =
        dsl.select(
            POS_ID, SL_WH_ID, POS_LOC_ID, SL_CODE, SL_PURPOSE,
            POS_NOM_ID, POS_LOT_ID, LOT_NUMBER, POS_SERIAL_ID, SERIAL_NUMBER,
            BAL_PHYSICAL, BAL_RESERVED, BAL_VERSION
        )
            .from(BALANCE)
            .join(POSITION).on(POS_ID.eq(BAL_POS_ID))
            .join(STORAGE_LOCATIONS).on(SL_ID.eq(POS_LOC_ID))
            .leftJoin(LOTS).on(LOT_ID.eq(POS_LOT_ID))
            .leftJoin(SERIAL_ITEMS).on(SER_ID.eq(POS_SERIAL_ID))
            .where(POS_NOM_ID.eq(nomenclatureId))
            .orderBy(SL_WH_ID.asc(), SL_CODE.asc(), POS_ID.asc())
            .fetch { r ->
                val physical = r.get(BAL_PHYSICAL) ?: BigDecimal.ZERO
                val reserved = r.get(BAL_RESERVED) ?: BigDecimal.ZERO
                StockRow(
                    positionId = r.get(POS_ID)!!,
                    warehouseId = r.get(SL_WH_ID)!!,
                    locationId = r.get(POS_LOC_ID)!!,
                    locationCode = r.get(SL_CODE)!!,
                    locationPurpose = r.get(SL_PURPOSE)!!,
                    nomenclatureId = r.get(POS_NOM_ID)!!,
                    lotId = r.get(POS_LOT_ID),
                    lotNumber = r.get(LOT_NUMBER),
                    serialId = r.get(POS_SERIAL_ID),
                    serialNumber = r.get(SERIAL_NUMBER),
                    physicalQty = physical,
                    reservedQty = reserved,
                    availableQty = (physical - reserved).max(BigDecimal.ZERO),
                    version = r.get(BAL_VERSION) ?: 0L
                )
            }

    fun inTransitByDestination(nomenclatureId: Long): Map<Long, BigDecimal> =
        dsl.select(TR_TO_WH_ID, DSL.sum(TR_QTY).`as`("qty"))
            .from(TRANSFERS)
            .where(
                TR_NOM_ID.eq(nomenclatureId)
                    .and(TR_STATUS.`in`("SHIPPED", "IN_TRANSIT"))
            )
            .groupBy(TR_TO_WH_ID)
            .fetchMap(
                { r -> r.get(TR_TO_WH_ID)!! },
                { r -> r.get("qty", BigDecimal::class.java) ?: BigDecimal.ZERO }
            )

    fun listLots(nomenclatureId: Long): List<LotRow> =
        dsl.select(LOT_ID, LOT_NOM_ID, LOT_NUMBER, LOT_MFG_DATE, LOT_EXP_DATE, LOT_CREATED_AT)
            .from(LOTS)
            .where(LOT_NOM_ID.eq(nomenclatureId))
            .orderBy(LOT_ID.desc())
            .fetch { r ->
                LotRow(
                    id = r.get(LOT_ID)!!,
                    nomenclatureId = r.get(LOT_NOM_ID)!!,
                    lotNumber = r.get(LOT_NUMBER)!!,
                    manufactureDate = r.get(LOT_MFG_DATE),
                    expiryDate = r.get(LOT_EXP_DATE),
                    createdAt = r.get(LOT_CREATED_AT)
                )
            }

    fun listSerials(nomenclatureId: Long): List<SerialRow> =
        dsl.select(SER_ID, SER_NOM_ID, SER_LOT_ID, SERIAL_NUMBER, SER_CREATED_AT, SER_CAL_DATE, SER_CAL_EXP_DATE)
            .from(SERIAL_ITEMS)
            .where(SER_NOM_ID.eq(nomenclatureId))
            .orderBy(SER_ID.desc())
            .fetch { r ->
                SerialRow(
                    id = r.get(SER_ID)!!,
                    nomenclatureId = r.get(SER_NOM_ID)!!,
                    lotId = r.get(SER_LOT_ID),
                    serialNumber = r.get(SERIAL_NUMBER)!!,
                    createdAt = r.get(SER_CREATED_AT),
                    calibrationDate = r.get(SER_CAL_DATE),
                    calibrationExpiryDate = r.get(SER_CAL_EXP_DATE)
                )
            }

    fun movementDeltasSince(nomenclatureId: Long, since: OffsetDateTime): List<MovementDeltaRow> =
        dsl.select(POST_TYPE, DSL.sum(LEG_DELTA).`as`("net_delta"), POST_CREATED_AT)
            .from(POSTING)
            .join(LEG).on(LEG_POSTING_ID.eq(POST_ID))
            .join(POSITION).on(POS_ID.eq(LEG_POS_ID))
            .where(POS_NOM_ID.eq(nomenclatureId).and(POST_CREATED_AT.ge(since)))
            .groupBy(POST_ID, POST_TYPE, POST_CREATED_AT)
            .fetch { r ->
                MovementDeltaRow(
                    type = r.get(POST_TYPE)!!,
                    delta = r.get("net_delta", BigDecimal::class.java) ?: BigDecimal.ZERO,
                    createdAt = r.get(POST_CREATED_AT)!!
                )
            }

    fun countMovements(nomenclatureId: Long): Int =
        dsl.fetchCount(
            dsl.selectDistinct(POST_ID)
                .from(POSTING)
                .join(LEG).on(LEG_POSTING_ID.eq(POST_ID))
                .join(POSITION).on(POS_ID.eq(LEG_POS_ID))
                .where(POS_NOM_ID.eq(nomenclatureId))
        )

    fun listMovements(
        nomenclatureId: Long,
        filter: MovementFilter,
        zone: ZoneId,
        limitPlusOne: Int
    ): List<MovementRow> {
        val conditions = mutableListOf<Condition>(POS_NOM_ID.eq(nomenclatureId))
        filter.type?.let { conditions += POST_TYPE.eq(it) }
        filter.from?.let { conditions += POST_CREATED_AT.ge(it.atStartOfDay(zone).toOffsetDateTime()) }
        filter.to?.let { conditions += POST_CREATED_AT.lt(it.plusDays(1).atStartOfDay(zone).toOffsetDateTime()) }
        filter.before?.let { conditions += POST_ID.lt(it) }

        val rows = dsl.select(
            POST_ID, POST_TYPE, POST_DOC_TYPE, POST_DOC_ID, POST_NOTE,
            POST_CREATED_BY, USR_FULL_NAME, POST_CREATED_AT,
            LEG_DELTA, SL_CODE, LOT_NUMBER, SERIAL_NUMBER
        )
            .from(POSTING)
            .join(LEG).on(LEG_POSTING_ID.eq(POST_ID))
            .join(POSITION).on(POS_ID.eq(LEG_POS_ID))
            .join(STORAGE_LOCATIONS).on(SL_ID.eq(POS_LOC_ID))
            .leftJoin(LOTS).on(LOT_ID.eq(POS_LOT_ID))
            .leftJoin(SERIAL_ITEMS).on(SER_ID.eq(POS_SERIAL_ID))
            .join(USERS).on(USR_ID.eq(POST_CREATED_BY))
            .where(conditions)
            .orderBy(POST_ID.desc(), LEG_DELTA.asc())
            .fetch()

        val grouped = linkedMapOf<Long, MutableList<Record>>()
        for (r in rows) {
            val postId = r.get(POST_ID)!!
            val list = grouped.getOrPut(postId) { mutableListOf() }
            list += r
            if (grouped.size > limitPlusOne) {
                grouped.remove(postId)
                break
            }
        }

        return grouped.values.map { legs ->
            val first = legs.first()
            val fromLeg = legs.firstOrNull { (it.get(LEG_DELTA) ?: BigDecimal.ZERO).signum() < 0 }
            val toLeg = legs.firstOrNull { (it.get(LEG_DELTA) ?: BigDecimal.ZERO).signum() > 0 }
            val displayQty = legs
                .map { (it.get(LEG_DELTA) ?: BigDecimal.ZERO).abs() }
                .maxOrNull() ?: BigDecimal.ZERO
            MovementRow(
                id = first.get(POST_ID)!!,
                type = first.get(POST_TYPE)!!,
                nomenclatureId = nomenclatureId,
                lotNumber = (toLeg ?: fromLeg)?.get(LOT_NUMBER),
                serialNumber = (toLeg ?: fromLeg)?.get(SERIAL_NUMBER),
                fromLocationCode = fromLeg?.get(SL_CODE),
                toLocationCode = toLeg?.get(SL_CODE),
                quantity = displayQty,
                documentType = first.get(POST_DOC_TYPE)!!,
                documentId = first.get(POST_DOC_ID)!!,
                note = first.get(POST_NOTE),
                createdBy = first.get(POST_CREATED_BY)!!,
                createdByName = first.get(USR_FULL_NAME)!!,
                createdAt = first.get(POST_CREATED_AT)
            )
        }
    }

    // --- Reservations ---

    fun countActiveReservations(nomenclatureId: Long): Int =
        dsl.fetchCount(
            dsl.selectOne()
                .from(RESERVATIONS)
                .where(RES_NOM_ID.eq(nomenclatureId).and(RES_STATUS.eq("ACTIVE")))
        )

    fun listReservations(nomenclatureId: Long): List<ReservationRow> =
        dsl.select(
            RES_ID, RES_NUMBER, RES_REASON_TYPE, RES_PROJECT_ID, RES_TASK_ID, RES_REASON_NOTE,
            WH_NAME, SL_CODE, LOT_NUMBER, SERIAL_NUMBER,
            RES_QTY, RES_ISSUED_QTY, RES_STATUS, USR_FULL_NAME, RES_EXPIRES_AT, RES_CREATED_AT
        )
            .from(RESERVATIONS)
            .join(WAREHOUSES).on(WH_ID.eq(RES_WH_ID))
            .leftJoin(STORAGE_LOCATIONS).on(SL_ID.eq(RES_LOC_ID))
            .leftJoin(LOTS).on(LOT_ID.eq(RES_LOT_ID))
            .leftJoin(SERIAL_ITEMS).on(SER_ID.eq(RES_SERIAL_ID))
            .join(USERS).on(USR_ID.eq(RES_OWNER_ID))
            .where(RES_NOM_ID.eq(nomenclatureId))
            .orderBy(RES_ID.desc())
            .fetch { r ->
                ReservationRow(
                    id = r.get(RES_ID)!!,
                    number = r.get(RES_NUMBER)!!,
                    reasonType = r.get(RES_REASON_TYPE)!!,
                    projectId = r.get(RES_PROJECT_ID),
                    taskId = r.get(RES_TASK_ID),
                    reasonNote = r.get(RES_REASON_NOTE),
                    warehouseName = r.get(WH_NAME)!!,
                    locationCode = r.get(SL_CODE),
                    lotNumber = r.get(LOT_NUMBER),
                    serialNumber = r.get(SERIAL_NUMBER),
                    quantity = r.get(RES_QTY)!!,
                    issuedQuantity = r.get(RES_ISSUED_QTY) ?: BigDecimal.ZERO,
                    status = r.get(RES_STATUS)!!,
                    ownerName = r.get(USR_FULL_NAME)!!,
                    expiresAt = r.get(RES_EXPIRES_AT),
                    createdAt = r.get(RES_CREATED_AT)
                )
            }

    // --- Archive blockers (from schemas currently present in V1-V5) ---

    fun findActiveWmsReferences(nomenclatureId: Long): List<String> {
        val blockers = mutableListOf<String>()
        val hasPositiveStock = dsl.fetchExists(
            dsl.selectOne()
                .from(BALANCE)
                .join(POSITION).on(POS_ID.eq(BAL_POS_ID))
                .where(POS_NOM_ID.eq(nomenclatureId).and(BAL_PHYSICAL.gt(BigDecimal.ZERO)))
        )
        if (hasPositiveStock) blockers += "Есть остаток на складе"

        val hasActiveReservations = dsl.fetchExists(
            dsl.selectOne()
                .from(RESERVATIONS)
                .where(RES_NOM_ID.eq(nomenclatureId).and(RES_STATUS.eq("ACTIVE")))
        )
        if (hasActiveReservations) blockers += "Есть активные резервы"

        val hasActiveTransfers = dsl.fetchExists(
            dsl.selectOne()
                .from(TRANSFERS)
                .where(
                    TR_NOM_ID.eq(nomenclatureId)
                        .and(TR_STATUS.`in`("CREATED", "SHIPPED", "IN_TRANSIT", "DISCREPANCY"))
                )
        )
        if (hasActiveTransfers) blockers += "Есть незавершённые перемещения"

        return blockers
    }

    // --- History (platform.audit_log) ---

    fun countHistory(nomenclatureId: Long): Int =
        dsl.fetchCount(
            dsl.selectOne()
                .from(AUDIT_LOG)
                .where(
                    AL_ENTITY_TYPE.eq("NOMENCLATURE")
                        .and(AL_ENTITY_ID.eq(nomenclatureId))
                )
        )

    fun listHistory(nomenclatureId: Long, limit: Int): List<HistoryRow> =
        dsl.select(AL_ID, AL_ACTION, AL_PAYLOAD_TEXT, USR_FULL_NAME, AL_CREATED_AT)
            .from(AUDIT_LOG)
            .leftJoin(USERS).on(USR_ID.eq(AL_USER_ID))
            .where(
                AL_ENTITY_TYPE.eq("NOMENCLATURE")
                    .and(AL_ENTITY_ID.eq(nomenclatureId))
            )
            .orderBy(AL_CREATED_AT.desc(), AL_ID.desc())
            .limit(limit)
            .fetch { r ->
                HistoryRow(
                    id = r.get(AL_ID)!!,
                    action = r.get(AL_ACTION)!!,
                    payloadJson = r.get(AL_PAYLOAD_TEXT),
                    userName = r.get(USR_FULL_NAME),
                    createdAt = r.get(AL_CREATED_AT)!!
                )
            }

    fun userName(userId: Long): String? =
        dsl.select(USR_FULL_NAME)
            .from(USERS)
            .where(USR_ID.eq(userId))
            .fetchOne(USR_FULL_NAME)

    // --- Optional cross-module table existence checks (deferred schemas) ---

    fun tableExists(schema: String, table: String): Boolean =
        dsl.fetchExists(
            dsl.selectOne()
                .from(DSL.table(DSL.name("information_schema", "tables")))
                .where(
                    DSL.field(DSL.name("table_schema"), String::class.java).eq(schema)
                        .and(DSL.field(DSL.name("table_name"), String::class.java).eq(table))
                )
        )

    private fun mapNomenclature(r: Record): NomenclatureRow = NomenclatureRow(
        id = r.get(NOM_ID)!!,
        code = r.get(NOM_CODE)!!,
        name = r.get(NOM_NAME)!!,
        description = r.get(NOM_DESC),
        type = r.get(NOM_TYPE)!!,
        unit = r.get(NOM_UNIT)!!,
        lotTracked = r.get(NOM_LOT_TRACKED) ?: false,
        serialTracked = r.get(NOM_SERIAL_TRACKED) ?: false,
        archived = r.get(NOM_ARCHIVED) ?: false,
        createdAt = r.get(NOM_CREATED_AT),
        createdBy = r.get(NOM_CREATED_BY)!!,
        version = r.get(NOM_VERSION) ?: 0L,
        minStock = r.get(NOM_MIN_STOCK) ?: BigDecimal.ZERO,
        safetyStock = r.get(NOM_SAFETY_STOCK) ?: BigDecimal.ZERO,
        leadTimeDays = r.get(NOM_LEAD_TIME_DAYS) ?: 0,
        minOrderQty = r.get(NOM_MIN_ORDER_QTY) ?: BigDecimal.ONE,
        orderMultiple = r.get(NOM_ORDER_MULTIPLE) ?: BigDecimal.ONE,
        categoryId = r.get(NOM_CATEGORY_ID),
        article = r.get(NOM_ARTICLE),
        manufacturer = r.get(NOM_MANUFACTURER),
        manufacturerModel = r.get(NOM_MANUFACTURER_MODEL),
        weightKg = r.get(NOM_WEIGHT_KG),
        lengthMm = r.get(NOM_LENGTH_MM),
        widthMm = r.get(NOM_WIDTH_MM),
        heightMm = r.get(NOM_HEIGHT_MM),
        storageConditions = r.get(NOM_STORAGE_CONDITIONS),
        productModelId = r.get(NOM_PRODUCT_MODEL_ID)
    )

    private fun mapCategory(r: Record): CategoryRow = CategoryRow(
        id = r.get(CAT_ID)!!,
        parentId = r.get(CAT_PARENT_ID),
        code = r.get(CAT_CODE)!!,
        name = r.get(CAT_NAME)!!,
        archived = r.get(CAT_ARCHIVED) ?: false,
        version = r.get(CAT_VERSION) ?: 0L
    )

    private fun mapAnalog(r: Record): AnalogRow = AnalogRow(
        id = r.get(AN_ID)!!,
        nomenclatureId = r.get(AN_NOM_ID)!!,
        analogNomenclatureId = r.get(AN_ANALOG_ID)!!,
        analogCode = r.get(NOM_CODE)!!,
        analogName = r.get(NOM_NAME)!!,
        conversionFactor = r.get(AN_FACTOR) ?: BigDecimal.ONE,
        applicabilityCondition = r.get(AN_CONDITION),
        priority = r.get(AN_PRIORITY) ?: 1,
        active = r.get(AN_ACTIVE) ?: true,
        requiresApproval = r.get(AN_REQUIRES_APPROVAL) ?: false
    )

    companion object {
        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        private val NOM_CODE = DSL.field(DSL.name("catalog", "nomenclature", "code"), String::class.java)
        private val NOM_NAME = DSL.field(DSL.name("catalog", "nomenclature", "name"), String::class.java)
        private val NOM_DESC = DSL.field(DSL.name("catalog", "nomenclature", "description"), String::class.java)
        private val NOM_TYPE = DSL.field(DSL.name("catalog", "nomenclature", "type"), String::class.java)
        private val NOM_UNIT = DSL.field(DSL.name("catalog", "nomenclature", "unit"), String::class.java)
        private val NOM_LOT_TRACKED = DSL.field(DSL.name("catalog", "nomenclature", "lot_tracked"), Boolean::class.javaObjectType)
        private val NOM_SERIAL_TRACKED = DSL.field(DSL.name("catalog", "nomenclature", "serial_tracked"), Boolean::class.javaObjectType)
        private val NOM_ARCHIVED = DSL.field(DSL.name("catalog", "nomenclature", "archived"), Boolean::class.javaObjectType)
        private val NOM_CREATED_AT = DSL.field(DSL.name("catalog", "nomenclature", "created_at"), OffsetDateTime::class.java)
        private val NOM_CREATED_BY = DSL.field(DSL.name("catalog", "nomenclature", "created_by"), Long::class.javaObjectType)
        private val NOM_VERSION = DSL.field(DSL.name("catalog", "nomenclature", "version"), Long::class.javaObjectType)
        private val NOM_MIN_STOCK = DSL.field(DSL.name("catalog", "nomenclature", "min_stock"), BigDecimal::class.java)
        private val NOM_SAFETY_STOCK = DSL.field(DSL.name("catalog", "nomenclature", "safety_stock"), BigDecimal::class.java)
        private val NOM_LEAD_TIME_DAYS = DSL.field(DSL.name("catalog", "nomenclature", "lead_time_days"), Int::class.javaObjectType)
        private val NOM_MIN_ORDER_QTY = DSL.field(DSL.name("catalog", "nomenclature", "min_order_qty"), BigDecimal::class.java)
        private val NOM_ORDER_MULTIPLE = DSL.field(DSL.name("catalog", "nomenclature", "order_multiple"), BigDecimal::class.java)
        private val NOM_CATEGORY_ID = DSL.field(DSL.name("catalog", "nomenclature", "category_id"), Long::class.javaObjectType)
        private val NOM_ARTICLE = DSL.field(DSL.name("catalog", "nomenclature", "article"), String::class.java)
        private val NOM_MANUFACTURER = DSL.field(DSL.name("catalog", "nomenclature", "manufacturer"), String::class.java)
        private val NOM_MANUFACTURER_MODEL = DSL.field(DSL.name("catalog", "nomenclature", "manufacturer_model"), String::class.java)
        private val NOM_WEIGHT_KG = DSL.field(DSL.name("catalog", "nomenclature", "weight_kg"), BigDecimal::class.java)
        private val NOM_LENGTH_MM = DSL.field(DSL.name("catalog", "nomenclature", "length_mm"), BigDecimal::class.java)
        private val NOM_WIDTH_MM = DSL.field(DSL.name("catalog", "nomenclature", "width_mm"), BigDecimal::class.java)
        private val NOM_HEIGHT_MM = DSL.field(DSL.name("catalog", "nomenclature", "height_mm"), BigDecimal::class.java)
        private val NOM_STORAGE_CONDITIONS = DSL.field(DSL.name("catalog", "nomenclature", "storage_conditions"), String::class.java)
        private val NOM_PRODUCT_MODEL_ID = DSL.field(DSL.name("catalog", "nomenclature", "product_model_id"), Long::class.javaObjectType)

        private val CATEGORIES = DSL.table(DSL.name("catalog", "nomenclature_categories"))
        private val CAT_ID = DSL.field(DSL.name("catalog", "nomenclature_categories", "id"), Long::class.javaObjectType)
        private val CAT_PARENT_ID = DSL.field(DSL.name("catalog", "nomenclature_categories", "parent_id"), Long::class.javaObjectType)
        private val CAT_CODE = DSL.field(DSL.name("catalog", "nomenclature_categories", "code"), String::class.java)
        private val CAT_NAME = DSL.field(DSL.name("catalog", "nomenclature_categories", "name"), String::class.java)
        private val CAT_ARCHIVED = DSL.field(DSL.name("catalog", "nomenclature_categories", "archived"), Boolean::class.javaObjectType)
        private val CAT_CREATED_BY = DSL.field(DSL.name("catalog", "nomenclature_categories", "created_by"), Long::class.javaObjectType)
        private val CAT_VERSION = DSL.field(DSL.name("catalog", "nomenclature_categories", "version"), Long::class.javaObjectType)

        private val BARCODES = DSL.table(DSL.name("catalog", "nomenclature_barcodes"))
        private val BC_ID = DSL.field(DSL.name("catalog", "nomenclature_barcodes", "id"), Long::class.javaObjectType)
        private val BC_NOM_ID = DSL.field(DSL.name("catalog", "nomenclature_barcodes", "nomenclature_id"), Long::class.javaObjectType)
        private val BC_BARCODE = DSL.field(DSL.name("catalog", "nomenclature_barcodes", "barcode"), String::class.java)
        private val BC_PKG_TYPE = DSL.field(DSL.name("catalog", "nomenclature_barcodes", "package_type"), String::class.java)
        private val BC_QTY_IN_PKG = DSL.field(DSL.name("catalog", "nomenclature_barcodes", "quantity_in_package"), BigDecimal::class.java)
        private val BC_CREATED_AT = DSL.field(DSL.name("catalog", "nomenclature_barcodes", "created_at"), OffsetDateTime::class.java)

        private val ATTRIBUTES = DSL.table(DSL.name("catalog", "nomenclature_attributes"))
        private val ATTR_ID = DSL.field(DSL.name("catalog", "nomenclature_attributes", "id"), Long::class.javaObjectType)
        private val ATTR_NOM_ID = DSL.field(DSL.name("catalog", "nomenclature_attributes", "nomenclature_id"), Long::class.javaObjectType)
        private val ATTR_NAME = DSL.field(DSL.name("catalog", "nomenclature_attributes", "name"), String::class.java)
        private val ATTR_VALUE = DSL.field(DSL.name("catalog", "nomenclature_attributes", "value"), String::class.java)
        private val ATTR_UNIT = DSL.field(DSL.name("catalog", "nomenclature_attributes", "unit"), String::class.java)
        private val ATTR_SORT_ORDER = DSL.field(DSL.name("catalog", "nomenclature_attributes", "sort_order"), Int::class.javaObjectType)

        private val UNIT_CONVERSIONS = DSL.table(DSL.name("catalog", "nomenclature_unit_conversions"))
        private val UC_ID = DSL.field(DSL.name("catalog", "nomenclature_unit_conversions", "id"), Long::class.javaObjectType)
        private val UC_NOM_ID = DSL.field(DSL.name("catalog", "nomenclature_unit_conversions", "nomenclature_id"), Long::class.javaObjectType)
        private val UC_FROM_UNIT = DSL.field(DSL.name("catalog", "nomenclature_unit_conversions", "from_unit"), String::class.java)
        private val UC_TO_UNIT = DSL.field(DSL.name("catalog", "nomenclature_unit_conversions", "to_unit"), String::class.java)
        private val UC_FACTOR = DSL.field(DSL.name("catalog", "nomenclature_unit_conversions", "factor"), BigDecimal::class.java)

        private val ANALOGS = DSL.table(DSL.name("catalog", "nomenclature_analogs"))
        private val AN_ID = DSL.field(DSL.name("catalog", "nomenclature_analogs", "id"), Long::class.javaObjectType)
        private val AN_NOM_ID = DSL.field(DSL.name("catalog", "nomenclature_analogs", "nomenclature_id"), Long::class.javaObjectType)
        private val AN_ANALOG_ID = DSL.field(DSL.name("catalog", "nomenclature_analogs", "analog_nomenclature_id"), Long::class.javaObjectType)
        private val AN_FACTOR = DSL.field(DSL.name("catalog", "nomenclature_analogs", "conversion_factor"), BigDecimal::class.java)
        private val AN_CONDITION = DSL.field(DSL.name("catalog", "nomenclature_analogs", "applicability_condition"), String::class.java)
        private val AN_PRIORITY = DSL.field(DSL.name("catalog", "nomenclature_analogs", "priority"), Int::class.javaObjectType)
        private val AN_ACTIVE = DSL.field(DSL.name("catalog", "nomenclature_analogs", "active"), Boolean::class.javaObjectType)
        private val AN_REQUIRES_APPROVAL = DSL.field(DSL.name("catalog", "nomenclature_analogs", "requires_approval"), Boolean::class.javaObjectType)

        private val ALLOWED_WH = DSL.table(DSL.name("catalog", "nomenclature_allowed_warehouses"))
        private val AW_NOM_ID = DSL.field(DSL.name("catalog", "nomenclature_allowed_warehouses", "nomenclature_id"), Long::class.javaObjectType)
        private val AW_WH_ID = DSL.field(DSL.name("catalog", "nomenclature_allowed_warehouses", "warehouse_id"), Long::class.javaObjectType)

        private val WAREHOUSES = DSL.table(DSL.name("wms", "warehouses"))
        private val WH_ID = DSL.field(DSL.name("wms", "warehouses", "id"), Long::class.javaObjectType)
        private val WH_CODE = DSL.field(DSL.name("wms", "warehouses", "code"), String::class.java)
        private val WH_NAME = DSL.field(DSL.name("wms", "warehouses", "name"), String::class.java)

        private val STORAGE_LOCATIONS = DSL.table(DSL.name("wms", "storage_locations"))
        private val SL_ID = DSL.field(DSL.name("wms", "storage_locations", "id"), Long::class.javaObjectType)
        private val SL_WH_ID = DSL.field(DSL.name("wms", "storage_locations", "warehouse_id"), Long::class.javaObjectType)
        private val SL_CODE = DSL.field(DSL.name("wms", "storage_locations", "code"), String::class.java)
        private val SL_PURPOSE = DSL.field(DSL.name("wms", "storage_locations", "purpose"), String::class.java)

        private val LOTS = DSL.table(DSL.name("wms", "lots"))
        private val LOT_ID = DSL.field(DSL.name("wms", "lots", "id"), Long::class.javaObjectType)
        private val LOT_NOM_ID = DSL.field(DSL.name("wms", "lots", "nomenclature_id"), Long::class.javaObjectType)
        private val LOT_NUMBER = DSL.field(DSL.name("wms", "lots", "lot_number"), String::class.java)
        private val LOT_MFG_DATE = DSL.field(DSL.name("wms", "lots", "manufacture_date"), LocalDate::class.java)
        private val LOT_EXP_DATE = DSL.field(DSL.name("wms", "lots", "expiry_date"), LocalDate::class.java)
        private val LOT_CREATED_AT = DSL.field(DSL.name("wms", "lots", "created_at"), OffsetDateTime::class.java)

        private val SERIAL_ITEMS = DSL.table(DSL.name("wms", "serial_items"))
        private val SER_ID = DSL.field(DSL.name("wms", "serial_items", "id"), Long::class.javaObjectType)
        private val SER_NOM_ID = DSL.field(DSL.name("wms", "serial_items", "nomenclature_id"), Long::class.javaObjectType)
        private val SER_LOT_ID = DSL.field(DSL.name("wms", "serial_items", "lot_id"), Long::class.javaObjectType)
        private val SERIAL_NUMBER = DSL.field(DSL.name("wms", "serial_items", "serial_number"), String::class.java)
        private val SER_CREATED_AT = DSL.field(DSL.name("wms", "serial_items", "created_at"), OffsetDateTime::class.java)
        private val SER_CAL_DATE = DSL.field(DSL.name("wms", "serial_items", "calibration_date"), LocalDate::class.java)
        private val SER_CAL_EXP_DATE = DSL.field(DSL.name("wms", "serial_items", "calibration_expiry_date"), LocalDate::class.java)

        private val POSITION = DSL.table(DSL.name("wms", "position"))
        private val POS_ID = DSL.field(DSL.name("wms", "position", "id"), Long::class.javaObjectType)
        private val POS_LOC_ID = DSL.field(DSL.name("wms", "position", "location_id"), Long::class.javaObjectType)
        private val POS_NOM_ID = DSL.field(DSL.name("wms", "position", "nomenclature_id"), Long::class.javaObjectType)
        private val POS_LOT_ID = DSL.field(DSL.name("wms", "position", "lot_id"), Long::class.javaObjectType)
        private val POS_SERIAL_ID = DSL.field(DSL.name("wms", "position", "serial_id"), Long::class.javaObjectType)

        private val BALANCE = DSL.table(DSL.name("wms", "balance"))
        private val BAL_POS_ID = DSL.field(DSL.name("wms", "balance", "position_id"), Long::class.javaObjectType)
        private val BAL_PHYSICAL = DSL.field(DSL.name("wms", "balance", "physical_qty"), BigDecimal::class.java)
        private val BAL_RESERVED = DSL.field(DSL.name("wms", "balance", "reserved_qty"), BigDecimal::class.java)
        private val BAL_VERSION = DSL.field(DSL.name("wms", "balance", "version"), Long::class.javaObjectType)

        private val POSTING = DSL.table(DSL.name("wms", "posting"))
        private val POST_ID = DSL.field(DSL.name("wms", "posting", "id"), Long::class.javaObjectType)
        private val POST_TYPE = DSL.field(DSL.name("wms", "posting", "movement_type"), String::class.java)
        private val POST_DOC_TYPE = DSL.field(DSL.name("wms", "posting", "document_type"), String::class.java)
        private val POST_DOC_ID = DSL.field(DSL.name("wms", "posting", "document_id"), Long::class.javaObjectType)
        private val POST_NOTE = DSL.field(DSL.name("wms", "posting", "note"), String::class.java)
        private val POST_CREATED_BY = DSL.field(DSL.name("wms", "posting", "created_by"), Long::class.javaObjectType)
        private val POST_CREATED_AT = DSL.field(DSL.name("wms", "posting", "created_at"), OffsetDateTime::class.java)

        private val LEG = DSL.table(DSL.name("wms", "leg"))
        private val LEG_POSTING_ID = DSL.field(DSL.name("wms", "leg", "posting_id"), Long::class.javaObjectType)
        private val LEG_POS_ID = DSL.field(DSL.name("wms", "leg", "position_id"), Long::class.javaObjectType)
        private val LEG_DELTA = DSL.field(DSL.name("wms", "leg", "delta"), BigDecimal::class.java)

        private val TRANSFERS = DSL.table(DSL.name("wms", "transfers"))
        private val TR_TO_WH_ID = DSL.field(DSL.name("wms", "transfers", "to_warehouse_id"), Long::class.javaObjectType)
        private val TR_NOM_ID = DSL.field(DSL.name("wms", "transfers", "nomenclature_id"), Long::class.javaObjectType)
        private val TR_QTY = DSL.field(DSL.name("wms", "transfers", "quantity"), BigDecimal::class.java)
        private val TR_STATUS = DSL.field(DSL.name("wms", "transfers", "status"), String::class.java)

        private val RESERVATIONS = DSL.table(DSL.name("wms", "reservations"))
        private val RES_ID = DSL.field(DSL.name("wms", "reservations", "id"), Long::class.javaObjectType)
        private val RES_NUMBER = DSL.field(DSL.name("wms", "reservations", "number"), String::class.java)
        private val RES_REASON_TYPE = DSL.field(DSL.name("wms", "reservations", "reason_type"), String::class.java)
        private val RES_PROJECT_ID = DSL.field(DSL.name("wms", "reservations", "project_id"), Long::class.javaObjectType)
        private val RES_TASK_ID = DSL.field(DSL.name("wms", "reservations", "task_id"), Long::class.javaObjectType)
        private val RES_REASON_NOTE = DSL.field(DSL.name("wms", "reservations", "reason_note"), String::class.java)
        private val RES_NOM_ID = DSL.field(DSL.name("wms", "reservations", "nomenclature_id"), Long::class.javaObjectType)
        private val RES_WH_ID = DSL.field(DSL.name("wms", "reservations", "warehouse_id"), Long::class.javaObjectType)
        private val RES_LOC_ID = DSL.field(DSL.name("wms", "reservations", "location_id"), Long::class.javaObjectType)
        private val RES_LOT_ID = DSL.field(DSL.name("wms", "reservations", "lot_id"), Long::class.javaObjectType)
        private val RES_SERIAL_ID = DSL.field(DSL.name("wms", "reservations", "serial_id"), Long::class.javaObjectType)
        private val RES_QTY = DSL.field(DSL.name("wms", "reservations", "quantity"), BigDecimal::class.java)
        private val RES_ISSUED_QTY = DSL.field(DSL.name("wms", "reservations", "issued_quantity"), BigDecimal::class.java)
        private val RES_STATUS = DSL.field(DSL.name("wms", "reservations", "status"), String::class.java)
        private val RES_OWNER_ID = DSL.field(DSL.name("wms", "reservations", "owner_id"), Long::class.javaObjectType)
        private val RES_EXPIRES_AT = DSL.field(DSL.name("wms", "reservations", "expires_at"), OffsetDateTime::class.java)
        private val RES_CREATED_AT = DSL.field(DSL.name("wms", "reservations", "created_at"), OffsetDateTime::class.java)

        private val USERS = DSL.table(DSL.name("iam", "users"))
        private val USR_ID = DSL.field(DSL.name("iam", "users", "id"), Long::class.javaObjectType)
        private val USR_FULL_NAME = DSL.field(DSL.name("iam", "users", "full_name"), String::class.java)

        private val AUDIT_LOG = DSL.table(DSL.name("platform", "audit_log"))
        private val AL_ID = DSL.field(DSL.name("platform", "audit_log", "id"), Long::class.javaObjectType)
        private val AL_USER_ID = DSL.field(DSL.name("platform", "audit_log", "user_id"), Long::class.javaObjectType)
        private val AL_ACTION = DSL.field(DSL.name("platform", "audit_log", "action"), String::class.java)
        private val AL_ENTITY_TYPE = DSL.field(DSL.name("platform", "audit_log", "entity_type"), String::class.java)
        private val AL_ENTITY_ID = DSL.field(DSL.name("platform", "audit_log", "entity_id"), Long::class.javaObjectType)
        private val AL_PAYLOAD_TEXT = DSL.field("payload::text", String::class.java)
        private val AL_CREATED_AT = DSL.field(DSL.name("platform", "audit_log", "created_at"), OffsetDateTime::class.java)
    }
}
