package org.supply.crm.internal

import org.jooq.Condition
import org.jooq.DSLContext
import org.jooq.Record
import org.jooq.impl.DSL
import org.springframework.stereotype.Repository
import org.supply.crm.api.CounterpartyKind
import java.time.OffsetDateTime

@Repository
class CrmRepository(private val dsl: DSLContext) {

    data class CounterpartyRow(
        val id: Long,
        val name: String,
        val kind: CounterpartyKind,
        val inn: String?,
        val kpp: String?,
        val ogrn: String?,
        val email: String?,
        val phone: String?,
        val address: String?,
        val notes: String?,
        val archived: Boolean,
        val createdBy: Long,
        val createdAt: OffsetDateTime?,
        val updatedAt: OffsetDateTime?,
        val version: Long
    )

    data class ContactRow(
        val id: Long,
        val counterpartyId: Long,
        val fullName: String,
        val position: String?,
        val email: String?,
        val phone: String?,
        val isPrimary: Boolean,
        val notes: String?
    )

    data class CounterpartyFields(
        val name: String,
        val kind: CounterpartyKind,
        val inn: String?,
        val kpp: String?,
        val ogrn: String?,
        val email: String?,
        val phone: String?,
        val address: String?,
        val notes: String?
    )

    data class ContactFields(
        val fullName: String,
        val position: String?,
        val email: String?,
        val phone: String?,
        val isPrimary: Boolean,
        val notes: String?
    )

    fun listCounterparties(
        kind: CounterpartyKind?,
        search: String?,
        archived: Boolean?,
        limitPlusOne: Int,
        beforeId: Long?
    ): List<CounterpartyRow> {
        var cond: Condition = DSL.trueCondition()
        if (kind != null) {
            cond = cond.and(CP_KIND.eq(kind.name))
        }
        if (archived != null) {
            cond = cond.and(CP_ARCHIVED.eq(archived))
        }
        if (!search.isNullOrBlank()) {
            val pattern = "%${search.trim().lowercase()}%"
            cond = cond.and(
                DSL.lower(CP_NAME).like(pattern)
                    .or(DSL.lower(CP_INN).like(pattern))
            )
        }
        if (beforeId != null) {
            cond = cond.and(CP_ID.lt(beforeId))
        }

        return dsl.select(
            CP_ID, CP_NAME, CP_KIND, CP_INN, CP_KPP, CP_OGRN,
            CP_EMAIL, CP_PHONE, CP_ADDRESS, CP_NOTES, CP_ARCHIVED,
            CP_CREATED_BY, CP_CREATED_AT, CP_UPDATED_AT, CP_VERSION
        )
            .from(COUNTERPARTIES)
            .where(cond)
            .orderBy(CP_ID.desc())
            .limit(limitPlusOne)
            .fetch(::mapCounterparty)
    }

    fun findCounterpartyById(id: Long): CounterpartyRow? =
        dsl.select(
            CP_ID, CP_NAME, CP_KIND, CP_INN, CP_KPP, CP_OGRN,
            CP_EMAIL, CP_PHONE, CP_ADDRESS, CP_NOTES, CP_ARCHIVED,
            CP_CREATED_BY, CP_CREATED_AT, CP_UPDATED_AT, CP_VERSION
        )
            .from(COUNTERPARTIES)
            .where(CP_ID.eq(id))
            .fetchOne(::mapCounterparty)

    fun counterpartyExists(id: Long): Boolean =
        dsl.fetchExists(
            dsl.selectOne().from(COUNTERPARTIES).where(CP_ID.eq(id))
        )

    fun listContactsByCounterpartyIds(ids: Collection<Long>): Map<Long, List<ContactRow>> {
        if (ids.isEmpty()) return emptyMap()
        return dsl.select(
            CC_ID, CC_COUNTERPARTY_ID, CC_FULL_NAME, CC_POSITION,
            CC_EMAIL, CC_PHONE, CC_IS_PRIMARY, CC_NOTES
        )
            .from(CONTACTS)
            .where(CC_COUNTERPARTY_ID.`in`(ids))
            .orderBy(CC_IS_PRIMARY.desc(), CC_ID.asc())
            .fetch(::mapContact)
            .groupBy { it.counterpartyId }
    }

    fun listContacts(counterpartyId: Long): List<ContactRow> =
        dsl.select(
            CC_ID, CC_COUNTERPARTY_ID, CC_FULL_NAME, CC_POSITION,
            CC_EMAIL, CC_PHONE, CC_IS_PRIMARY, CC_NOTES
        )
            .from(CONTACTS)
            .where(CC_COUNTERPARTY_ID.eq(counterpartyId))
            .orderBy(CC_IS_PRIMARY.desc(), CC_ID.asc())
            .fetch(::mapContact)

    fun createCounterparty(fields: CounterpartyFields, createdBy: Long, now: OffsetDateTime): Long =
        dsl.insertInto(COUNTERPARTIES)
            .set(CP_NAME, fields.name)
            .set(CP_KIND, fields.kind.name)
            .set(CP_INN, fields.inn)
            .set(CP_KPP, fields.kpp)
            .set(CP_OGRN, fields.ogrn)
            .set(CP_EMAIL, fields.email)
            .set(CP_PHONE, fields.phone)
            .set(CP_ADDRESS, fields.address)
            .set(CP_NOTES, fields.notes)
            .set(CP_ARCHIVED, false)
            .set(CP_CREATED_BY, createdBy)
            .set(CP_CREATED_AT, now)
            .set(CP_UPDATED_AT, now)
            .set(CP_VERSION, 0L)
            .returningResult(CP_ID)
            .fetchOne(CP_ID)!!

    fun updateCounterparty(
        id: Long,
        fields: CounterpartyFields,
        archived: Boolean,
        expectedVersion: Long,
        now: OffsetDateTime
    ): Boolean =
        dsl.update(COUNTERPARTIES)
            .set(CP_NAME, fields.name)
            .set(CP_KIND, fields.kind.name)
            .set(CP_INN, fields.inn)
            .set(CP_KPP, fields.kpp)
            .set(CP_OGRN, fields.ogrn)
            .set(CP_EMAIL, fields.email)
            .set(CP_PHONE, fields.phone)
            .set(CP_ADDRESS, fields.address)
            .set(CP_NOTES, fields.notes)
            .set(CP_ARCHIVED, archived)
            .set(CP_UPDATED_AT, now)
            .set(CP_VERSION, CP_VERSION.plus(1L))
            .where(CP_ID.eq(id).and(CP_VERSION.eq(expectedVersion)))
            .execute() > 0

    fun insertContact(counterpartyId: Long, fields: ContactFields, now: OffsetDateTime): ContactRow {
        val id = dsl.insertInto(CONTACTS)
            .set(CC_COUNTERPARTY_ID, counterpartyId)
            .set(CC_FULL_NAME, fields.fullName)
            .set(CC_POSITION, fields.position)
            .set(CC_EMAIL, fields.email)
            .set(CC_PHONE, fields.phone)
            .set(CC_IS_PRIMARY, fields.isPrimary)
            .set(CC_NOTES, fields.notes)
            .set(CC_CREATED_AT, now)
            .returningResult(CC_ID)
            .fetchOne(CC_ID)!!

        return ContactRow(
            id = id,
            counterpartyId = counterpartyId,
            fullName = fields.fullName,
            position = fields.position,
            email = fields.email,
            phone = fields.phone,
            isPrimary = fields.isPrimary,
            notes = fields.notes
        )
    }

    private fun mapCounterparty(r: Record): CounterpartyRow = CounterpartyRow(
        id = r.get(CP_ID)!!,
        name = r.get(CP_NAME)!!,
        kind = CounterpartyKind.valueOf(r.get(CP_KIND) ?: CounterpartyKind.CUSTOMER.name),
        inn = r.get(CP_INN),
        kpp = r.get(CP_KPP),
        ogrn = r.get(CP_OGRN),
        email = r.get(CP_EMAIL),
        phone = r.get(CP_PHONE),
        address = r.get(CP_ADDRESS),
        notes = r.get(CP_NOTES),
        archived = r.get(CP_ARCHIVED) ?: false,
        createdBy = r.get(CP_CREATED_BY)!!,
        createdAt = r.get(CP_CREATED_AT),
        updatedAt = r.get(CP_UPDATED_AT),
        version = r.get(CP_VERSION) ?: 0L
    )

    private fun mapContact(r: Record): ContactRow = ContactRow(
        id = r.get(CC_ID)!!,
        counterpartyId = r.get(CC_COUNTERPARTY_ID)!!,
        fullName = r.get(CC_FULL_NAME)!!,
        position = r.get(CC_POSITION),
        email = r.get(CC_EMAIL),
        phone = r.get(CC_PHONE),
        isPrimary = r.get(CC_IS_PRIMARY) ?: false,
        notes = r.get(CC_NOTES)
    )

    companion object {
        private val COUNTERPARTIES = DSL.table(DSL.name("crm", "counterparties"))
        private val CP_ID = DSL.field(DSL.name("crm", "counterparties", "id"), Long::class.javaObjectType)
        private val CP_NAME = DSL.field(DSL.name("crm", "counterparties", "name"), String::class.java)
        private val CP_KIND = DSL.field(DSL.name("crm", "counterparties", "kind"), String::class.java)
        private val CP_INN = DSL.field(DSL.name("crm", "counterparties", "inn"), String::class.java)
        private val CP_KPP = DSL.field(DSL.name("crm", "counterparties", "kpp"), String::class.java)
        private val CP_OGRN = DSL.field(DSL.name("crm", "counterparties", "ogrn"), String::class.java)
        private val CP_EMAIL = DSL.field(DSL.name("crm", "counterparties", "email"), String::class.java)
        private val CP_PHONE = DSL.field(DSL.name("crm", "counterparties", "phone"), String::class.java)
        private val CP_ADDRESS = DSL.field(DSL.name("crm", "counterparties", "address"), String::class.java)
        private val CP_NOTES = DSL.field(DSL.name("crm", "counterparties", "notes"), String::class.java)
        private val CP_ARCHIVED = DSL.field(DSL.name("crm", "counterparties", "archived"), Boolean::class.javaObjectType)
        private val CP_CREATED_BY = DSL.field(DSL.name("crm", "counterparties", "created_by"), Long::class.javaObjectType)
        private val CP_CREATED_AT = DSL.field(DSL.name("crm", "counterparties", "created_at"), OffsetDateTime::class.java)
        private val CP_UPDATED_AT = DSL.field(DSL.name("crm", "counterparties", "updated_at"), OffsetDateTime::class.java)
        private val CP_VERSION = DSL.field(DSL.name("crm", "counterparties", "version"), Long::class.javaObjectType)

        private val CONTACTS = DSL.table(DSL.name("crm", "counterparty_contacts"))
        private val CC_ID = DSL.field(DSL.name("crm", "counterparty_contacts", "id"), Long::class.javaObjectType)
        private val CC_COUNTERPARTY_ID = DSL.field(DSL.name("crm", "counterparty_contacts", "counterparty_id"), Long::class.javaObjectType)
        private val CC_FULL_NAME = DSL.field(DSL.name("crm", "counterparty_contacts", "full_name"), String::class.java)
        private val CC_POSITION = DSL.field(DSL.name("crm", "counterparty_contacts", "position"), String::class.java)
        private val CC_EMAIL = DSL.field(DSL.name("crm", "counterparty_contacts", "email"), String::class.java)
        private val CC_PHONE = DSL.field(DSL.name("crm", "counterparty_contacts", "phone"), String::class.java)
        private val CC_IS_PRIMARY = DSL.field(DSL.name("crm", "counterparty_contacts", "is_primary"), Boolean::class.javaObjectType)
        private val CC_NOTES = DSL.field(DSL.name("crm", "counterparty_contacts", "notes"), String::class.java)
        private val CC_CREATED_AT = DSL.field(DSL.name("crm", "counterparty_contacts", "created_at"), OffsetDateTime::class.java)
    }
}
