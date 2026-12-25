package org.supply.wms.internal

import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.springframework.stereotype.Service
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import java.math.BigDecimal
import java.time.OffsetDateTime
import java.util.UUID

/**
 * Core position-based WMS ledger service.
 * Enforces all V4__wms_schema.sql invariants (balance >= reserved >= 0, serial_location sync,
 * posting/leg shape, allocation consistency) within the caller's transaction.
 */
@Service
class WmsLedgerService(
    private val dsl: DSLContext,
    private val support: WmsSupport
) {
    data class PositionRow(
        val id: Long,
        val locationId: Long,
        val warehouseId: Long,
        val nomenclatureId: Long,
        val lotId: Long?,
        val serialId: Long?
    )

    data class BalanceRow(
        val positionId: Long,
        val physicalQty: BigDecimal,
        val reservedQty: BigDecimal,
        val version: Long
    ) {
        val availableQty: BigDecimal get() = physicalQty.subtract(reservedQty)
    }

    fun getOrCreatePosition(
        locationId: Long,
        nomenclatureId: Long,
        lotId: Long?,
        serialId: Long?
    ): Long {
        val existing = findPositionId(locationId, nomenclatureId, lotId, serialId)
        if (existing != null) return existing

        val nom = dsl.select(NOM_ID, NOM_LOT_TRACKED, NOM_SERIAL_TRACKED)
            .from(NOMENCLATURE)
            .where(NOM_ID.eq(nomenclatureId))
            .fetchOne()
            ?: throw NotFoundException("Номенклатура #$nomenclatureId не найдена")

        if (nom.get(NOM_LOT_TRACKED) == true && lotId == null) {
            throw ValidationException("Для партийной номенклатуры #$nomenclatureId требуется партия (lotId)")
        }
        if (nom.get(NOM_SERIAL_TRACKED) == true && serialId == null) {
            throw ValidationException("Для серийной номенклатуры #$nomenclatureId требуется серийный номер (serialId)")
        }

        val insertedId = dsl.insertInto(POSITION)
            .set(POS_LOCATION_ID, locationId)
            .set(POS_NOMENCLATURE_ID, nomenclatureId)
            .set(POS_LOT_ID, lotId)
            .set(POS_SERIAL_ID, serialId)
            .onConflictDoNothing()
            .returningResult(POS_ID)
            .fetchOne()
            ?.value1()

        return insertedId ?: findPositionId(locationId, nomenclatureId, lotId, serialId)
            ?: throw IllegalStateException("Не удалось создать складскую позицию")
    }

    fun findPositionId(
        locationId: Long,
        nomenclatureId: Long,
        lotId: Long?,
        serialId: Long?
    ): Long? {
        val cond = POS_LOCATION_ID.eq(locationId)
            .and(POS_NOMENCLATURE_ID.eq(nomenclatureId))
            .and(if (lotId == null) POS_LOT_ID.isNull else POS_LOT_ID.eq(lotId))
            .and(if (serialId == null) POS_SERIAL_ID.isNull else POS_SERIAL_ID.eq(serialId))
        return dsl.select(POS_ID).from(POSITION).where(cond).fetchOne()?.value1()
    }

    fun ensureAndLockBalance(positionId: Long): BalanceRow {
        dsl.insertInto(BALANCE)
            .set(BAL_POSITION_ID, positionId)
            .set(BAL_PHYSICAL_QTY, BigDecimal.ZERO)
            .set(BAL_RESERVED_QTY, BigDecimal.ZERO)
            .set(BAL_VERSION, 0L)
            .set(BAL_UPDATED_AT, support.nowUtc())
            .onConflictDoNothing()
            .execute()

        val row = dsl.select(BAL_POSITION_ID, BAL_PHYSICAL_QTY, BAL_RESERVED_QTY, BAL_VERSION)
            .from(BALANCE)
            .where(BAL_POSITION_ID.eq(positionId))
            .forUpdate()
            .fetchOne()
            ?: throw IllegalStateException("Не удалось заблокировать баланс позиции #$positionId")

        return BalanceRow(
            positionId = row.get(BAL_POSITION_ID)!!,
            physicalQty = row.get(BAL_PHYSICAL_QTY)!!,
            reservedQty = row.get(BAL_RESERVED_QTY)!!,
            version = row.get(BAL_VERSION)!!
        )
    }

    fun ensureAndLockBalancesOrdered(positionIds: Collection<Long>): Map<Long, BalanceRow> =
        positionIds.distinct().sorted().associateWith { ensureAndLockBalance(it) }

    fun getPosition(positionId: Long): PositionRow {
        val pId = DSL.field(DSL.name("wms", "position", "id"), Long::class.javaObjectType)
        val pLocId = DSL.field(DSL.name("wms", "position", "location_id"), Long::class.javaObjectType)
        val pNomId = DSL.field(DSL.name("wms", "position", "nomenclature_id"), Long::class.javaObjectType)
        val pLotId = DSL.field(DSL.name("wms", "position", "lot_id"), Long::class.javaObjectType)
        val pSerId = DSL.field(DSL.name("wms", "position", "serial_id"), Long::class.javaObjectType)
        val row = dsl.select(
            pId, pLocId, LOC_WAREHOUSE_ID, pNomId, pLotId, pSerId
        )
            .from(POSITION)
            .join(LOCATIONS).on(LOC_ID.eq(pLocId))
            .where(pId.eq(positionId))
            .fetchOne()
            ?: throw NotFoundException("Позиция #$positionId не найдена")
        return PositionRow(
            id = row.get(pId)!!,
            locationId = row.get(pLocId)!!,
            warehouseId = row.get(LOC_WAREHOUSE_ID)!!,
            nomenclatureId = row.get(pNomId)!!,
            lotId = row.get(pLotId),
            serialId = row.get(pSerId)
        )
    }

    fun postSingleLeg(
        commandId: UUID?,
        ordinal: Int,
        movementType: String,
        documentType: String,
        documentId: Long,
        positionId: Long,
        delta: BigDecimal,
        actorId: Long,
        note: String?
    ): Long {
        if (delta.compareTo(BigDecimal.ZERO) == 0) {
            throw ValidationException("Дельта проводки не может быть нулевой")
        }
        val pos = getPosition(positionId)
        val bal = ensureAndLockBalance(positionId)
        val newPhysical = bal.physicalQty.add(delta)

        if (newPhysical < BigDecimal.ZERO) {
            throw ConflictException(
                "Недостаточно физического остатка на позиции #$positionId (доступно ${support.fmtQty(bal.physicalQty)}, требуется ${support.fmtQty(delta.abs())})",
                code = "INSUFFICIENT_STOCK"
            )
        }
        if (newPhysical < bal.reservedQty) {
            throw ConflictException(
                "Недостаточно свободного остатка на позиции #$positionId: в резерве ${support.fmtQty(bal.reservedQty)}, физически ${support.fmtQty(bal.physicalQty)}",
                code = "INSUFFICIENT_AVAILABLE_STOCK"
            )
        }
        if (pos.serialId != null && newPhysical.compareTo(BigDecimal.ZERO) != 0 && newPhysical.compareTo(BigDecimal.ONE) != 0) {
            throw ConflictException(
                "Серийный товар #${pos.serialId} допускает остаток только 0 или 1",
                code = "SERIAL_QTY_INVALID"
            )
        }

        dsl.update(BALANCE)
            .set(BAL_PHYSICAL_QTY, newPhysical)
            .set(BAL_VERSION, bal.version + 1L)
            .set(BAL_UPDATED_AT, support.nowUtc())
            .where(BAL_POSITION_ID.eq(positionId))
            .execute()

        if (pos.serialId != null) {
            syncSerialLocation(pos.serialId, positionId, newPhysical)
        }

        val postingId = insertPosting(commandId, ordinal, movementType, documentType, documentId, note, actorId)
        insertLeg(postingId, positionId, delta)
        return postingId
    }

    fun postTransfer(
        commandId: UUID?,
        ordinal: Int,
        documentId: Long,
        fromLocationId: Long,
        toLocationId: Long,
        nomenclatureId: Long,
        lotId: Long?,
        serialId: Long?,
        quantity: BigDecimal,
        actorId: Long,
        note: String?
    ): Long {
        if (fromLocationId == toLocationId) {
            throw ValidationException("Исходная и целевая ячейки должны различаться")
        }
        if (quantity <= BigDecimal.ZERO) {
            throw ValidationException("Количество перемещения должно быть больше нуля")
        }
        val fromPosId = getOrCreatePosition(fromLocationId, nomenclatureId, lotId, serialId)
        val toPosId = getOrCreatePosition(toLocationId, nomenclatureId, lotId, serialId)

        val locked = ensureAndLockBalancesOrdered(listOf(fromPosId, toPosId))
        val fromBal = locked[fromPosId]!!
        val toBal = locked[toPosId]!!

        if (fromBal.availableQty < quantity) {
            throw ConflictException(
                "Недостаточно свободного остатка в ячейке #$fromLocationId (свободно ${support.fmtQty(fromBal.availableQty)}, требуется ${support.fmtQty(quantity)})",
                code = "INSUFFICIENT_AVAILABLE_STOCK"
            )
        }

        val newFromPhys = fromBal.physicalQty.subtract(quantity)
        val newToPhys = toBal.physicalQty.add(quantity)
        val now = support.nowUtc()

        if (serialId != null) {
            if (quantity.compareTo(BigDecimal.ONE) != 0) {
                throw ValidationException("Для серийного товара количество перемещения должно быть равно 1")
            }
            if (newToPhys.compareTo(BigDecimal.ONE) != 0) {
                throw ConflictException("Серийный номер #$serialId уже присутствует в целевой позиции", code = "SERIAL_ALREADY_PRESENT")
            }
        }

        dsl.update(BALANCE)
            .set(BAL_PHYSICAL_QTY, newFromPhys)
            .set(BAL_VERSION, fromBal.version + 1L)
            .set(BAL_UPDATED_AT, now)
            .where(BAL_POSITION_ID.eq(fromPosId))
            .execute()

        dsl.update(BALANCE)
            .set(BAL_PHYSICAL_QTY, newToPhys)
            .set(BAL_VERSION, toBal.version + 1L)
            .set(BAL_UPDATED_AT, now)
            .where(BAL_POSITION_ID.eq(toPosId))
            .execute()

        if (serialId != null) {
            dsl.insertInto(SERIAL_LOCATION)
                .set(SL_SERIAL_ID, serialId)
                .set(SL_POSITION_ID, toPosId)
                .onConflict(SL_SERIAL_ID)
                .doUpdate()
                .set(SL_POSITION_ID, toPosId)
                .execute()
        }

        val postingId = insertPosting(commandId, ordinal, "TRANSFER", "TRANSFER", documentId, note, actorId)
        insertLeg(postingId, fromPosId, quantity.negate())
        insertLeg(postingId, toPosId, quantity)
        return postingId
    }

    fun increaseReserved(positionId: Long, reservationId: Long, delta: BigDecimal) {
        val bal = ensureAndLockBalance(positionId)
        if (bal.availableQty < delta) {
            throw ConflictException(
                "Недостаточно свободного остатка на позиции #$positionId для резервирования",
                code = "INSUFFICIENT_AVAILABLE_STOCK"
            )
        }
        dsl.update(BALANCE)
            .set(BAL_RESERVED_QTY, bal.reservedQty.add(delta))
            .set(BAL_VERSION, bal.version + 1L)
            .set(BAL_UPDATED_AT, support.nowUtc())
            .where(BAL_POSITION_ID.eq(positionId))
            .execute()

        val existingAlloc = dsl.select(ALLOC_REMAINING)
            .from(ALLOCATION)
            .where(ALLOC_RES_ID.eq(reservationId).and(ALLOC_POS_ID.eq(positionId)))
            .forUpdate()
            .fetchOne()
            ?.get(ALLOC_REMAINING)

        if (existingAlloc == null) {
            dsl.insertInto(ALLOCATION)
                .set(ALLOC_RES_ID, reservationId)
                .set(ALLOC_POS_ID, positionId)
                .set(ALLOC_REMAINING, delta)
                .execute()
        } else {
            dsl.update(ALLOCATION)
                .set(ALLOC_REMAINING, existingAlloc.add(delta))
                .where(ALLOC_RES_ID.eq(reservationId).and(ALLOC_POS_ID.eq(positionId)))
                .execute()
        }
    }

    fun decreaseReserved(positionId: Long, reservationId: Long, delta: BigDecimal) {
        val bal = ensureAndLockBalance(positionId)
        val alloc = dsl.select(ALLOC_REMAINING)
            .from(ALLOCATION)
            .where(ALLOC_RES_ID.eq(reservationId).and(ALLOC_POS_ID.eq(positionId)))
            .forUpdate()
            .fetchOne()
            ?.get(ALLOC_REMAINING)
            ?: throw ConflictException("Аллокация резерва #$reservationId на позиции #$positionId не найдена")

        if (alloc < delta) {
            throw ConflictException("Невозможно снять больше зарезервированного количества (${support.fmtQty(alloc)})")
        }
        if (bal.reservedQty < delta) {
            throw ConflictException("Нарушение инварианта резерва на позиции #$positionId")
        }

        dsl.update(ALLOCATION)
            .set(ALLOC_REMAINING, alloc.subtract(delta))
            .where(ALLOC_RES_ID.eq(reservationId).and(ALLOC_POS_ID.eq(positionId)))
            .execute()

        dsl.update(BALANCE)
            .set(BAL_RESERVED_QTY, bal.reservedQty.subtract(delta))
            .set(BAL_VERSION, bal.version + 1L)
            .set(BAL_UPDATED_AT, support.nowUtc())
            .where(BAL_POSITION_ID.eq(positionId))
            .execute()
    }

    private fun syncSerialLocation(serialId: Long, positionId: Long, newPhysical: BigDecimal) {
        if (newPhysical.compareTo(BigDecimal.ONE) == 0) {
            dsl.insertInto(SERIAL_LOCATION)
                .set(SL_SERIAL_ID, serialId)
                .set(SL_POSITION_ID, positionId)
                .onConflict(SL_SERIAL_ID)
                .doUpdate()
                .set(SL_POSITION_ID, positionId)
                .execute()
        } else {
            dsl.deleteFrom(SERIAL_LOCATION)
                .where(SL_SERIAL_ID.eq(serialId))
                .execute()
        }
    }

    private fun insertPosting(
        commandId: UUID?,
        ordinal: Int,
        movementType: String,
        documentType: String,
        documentId: Long,
        note: String?,
        actorId: Long
    ): Long =
        dsl.insertInto(POSTING)
            .set(POST_COMMAND_ID, commandId)
            .set(POST_ORDINAL, ordinal)
            .set(POST_MOVEMENT_TYPE, movementType)
            .set(POST_DOCUMENT_TYPE, documentType)
            .set(POST_DOCUMENT_ID, documentId)
            .set(POST_NOTE, note)
            .set(POST_CREATED_BY, actorId)
            .set(POST_CREATED_AT, support.nowUtc())
            .returningResult(POST_ID)
            .fetchOne()!!
            .value1()!!

    private fun insertLeg(postingId: Long, positionId: Long, delta: BigDecimal) {
        dsl.insertInto(LEG)
            .set(LEG_POSTING_ID, postingId)
            .set(LEG_POSITION_ID, positionId)
            .set(LEG_DELTA, delta)
            .execute()
    }

    companion object {
        private val NOMENCLATURE = DSL.table(DSL.name("catalog", "nomenclature"))
        private val NOM_ID = DSL.field(DSL.name("catalog", "nomenclature", "id"), Long::class.javaObjectType)
        private val NOM_LOT_TRACKED = DSL.field(DSL.name("catalog", "nomenclature", "lot_tracked"), Boolean::class.javaObjectType)
        private val NOM_SERIAL_TRACKED = DSL.field(DSL.name("catalog", "nomenclature", "serial_tracked"), Boolean::class.javaObjectType)

        private val LOCATIONS = DSL.table(DSL.name("wms", "storage_locations"))
        private val LOC_ID = DSL.field(DSL.name("wms", "storage_locations", "id"), Long::class.javaObjectType)
        private val LOC_WAREHOUSE_ID = DSL.field(DSL.name("wms", "storage_locations", "warehouse_id"), Long::class.javaObjectType)

        private val POSITION = DSL.table(DSL.name("wms", "position"))
        private val POS_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val POS_LOCATION_ID = DSL.field(DSL.name("location_id"), Long::class.javaObjectType)
        private val POS_NOMENCLATURE_ID = DSL.field(DSL.name("nomenclature_id"), Long::class.javaObjectType)
        private val POS_LOT_ID = DSL.field(DSL.name("lot_id"), Long::class.javaObjectType)
        private val POS_SERIAL_ID = DSL.field(DSL.name("serial_id"), Long::class.javaObjectType)

        private val BALANCE = DSL.table(DSL.name("wms", "balance"))
        private val BAL_POSITION_ID = DSL.field(DSL.name("position_id"), Long::class.javaObjectType)
        private val BAL_PHYSICAL_QTY = DSL.field(DSL.name("physical_qty"), BigDecimal::class.java)
        private val BAL_RESERVED_QTY = DSL.field(DSL.name("reserved_qty"), BigDecimal::class.java)
        private val BAL_VERSION = DSL.field(DSL.name("version"), Long::class.javaObjectType)
        private val BAL_UPDATED_AT = DSL.field(DSL.name("updated_at"), OffsetDateTime::class.java)

        private val SERIAL_LOCATION = DSL.table(DSL.name("wms", "serial_location"))
        private val SL_SERIAL_ID = DSL.field(DSL.name("serial_id"), Long::class.javaObjectType)
        private val SL_POSITION_ID = DSL.field(DSL.name("position_id"), Long::class.javaObjectType)

        private val ALLOCATION = DSL.table(DSL.name("wms", "allocation"))
        private val ALLOC_RES_ID = DSL.field(DSL.name("reservation_id"), Long::class.javaObjectType)
        private val ALLOC_POS_ID = DSL.field(DSL.name("position_id"), Long::class.javaObjectType)
        private val ALLOC_REMAINING = DSL.field(DSL.name("remaining"), BigDecimal::class.java)

        private val POSTING = DSL.table(DSL.name("wms", "posting"))
        private val POST_ID = DSL.field(DSL.name("id"), Long::class.javaObjectType)
        private val POST_COMMAND_ID = DSL.field(DSL.name("command_id"), UUID::class.java)
        private val POST_ORDINAL = DSL.field(DSL.name("ordinal"), Int::class.javaObjectType)
        private val POST_MOVEMENT_TYPE = DSL.field(DSL.name("movement_type"), String::class.java)
        private val POST_DOCUMENT_TYPE = DSL.field(DSL.name("document_type"), String::class.java)
        private val POST_DOCUMENT_ID = DSL.field(DSL.name("document_id"), Long::class.javaObjectType)
        private val POST_NOTE = DSL.field(DSL.name("note"), String::class.java)
        private val POST_CREATED_BY = DSL.field(DSL.name("created_by"), Long::class.javaObjectType)
        private val POST_CREATED_AT = DSL.field(DSL.name("created_at"), OffsetDateTime::class.java)

        private val LEG = DSL.table(DSL.name("wms", "leg"))
        private val LEG_POSTING_ID = DSL.field(DSL.name("posting_id"), Long::class.javaObjectType)
        private val LEG_POSITION_ID = DSL.field(DSL.name("position_id"), Long::class.javaObjectType)
        private val LEG_DELTA = DSL.field(DSL.name("delta"), BigDecimal::class.java)
    }
}
