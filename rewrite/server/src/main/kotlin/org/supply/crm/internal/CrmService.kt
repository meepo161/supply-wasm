package org.supply.crm.internal

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.supply.crm.api.CounterpartyContactDto
import org.supply.crm.api.CounterpartyDto
import org.supply.crm.api.CounterpartyKind
import org.supply.crm.api.CreateCounterpartyContactRequest
import org.supply.crm.api.CreateCounterpartyRequest
import org.supply.crm.api.UpdateCounterpartyRequest
import org.supply.platform.api.PageResponse
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.OffsetDateTime
import java.time.ZoneOffset

@Service
class CrmService(
    private val repository: CrmRepository,
    private val auditPort: AuditPort,
    private val clock: Clock
) {

    // --- F149: GET /api/v1/crm/counterparties ---

    fun listCounterparties(
        kind: String?,
        search: String?,
        archived: Boolean?,
        limit: Int,
        cursor: String?
    ): PageResponse<CounterpartyDto> {
        val parsedKind = parseKind(kind)
        val pageSize = limit.coerceIn(1, 200)
        val beforeId = parseCursor(cursor)

        val rows = repository.listCounterparties(
            kind = parsedKind,
            search = search,
            archived = archived,
            limitPlusOne = pageSize + 1,
            beforeId = beforeId
        )

        val pageRows = rows.take(pageSize)
        val contactsMap = repository.listContactsByCounterpartyIds(pageRows.map { it.id })
        val items = pageRows.map { row ->
            row.toDto(contactsMap[row.id].orEmpty().map { it.toDto() })
        }
        val nextCursor = if (rows.size > pageSize) pageRows.last().id.toString() else null

        return PageResponse(items = items, nextCursor = nextCursor)
    }

    // --- GET /api/v1/crm/counterparties/{id} ---

    fun getCounterparty(id: Long): CounterpartyDto {
        val row = repository.findCounterpartyById(id)
            ?: throw NotFoundException("Контрагент #$id не найден")
        val contacts = repository.listContacts(id).map { it.toDto() }
        return row.toDto(contacts)
    }

    // --- F150: POST /api/v1/crm/counterparties ---

    @Transactional
    fun createCounterparty(
        request: CreateCounterpartyRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): CounterpartyDto {
        val fields = normalizeCounterpartyFields(
            name = request.name,
            kind = request.kind,
            inn = request.inn,
            kpp = request.kpp,
            ogrn = request.ogrn,
            email = request.email,
            phone = request.phone,
            address = request.address,
            notes = request.notes
        )
        val now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
        val id = repository.createCounterparty(fields, principal.userId, now)

        auditPort.record(
            AuditEvent(
                userId = principal.userId,
                action = "CRM_COUNTERPARTY_CREATE",
                entityType = "COUNTERPARTY",
                entityId = id,
                traceId = traceId,
                details = mapOf(
                    "name" to fields.name,
                    "kind" to fields.kind.name,
                    "inn" to fields.inn
                )
            )
        )

        return getCounterparty(id)
    }

    // --- F151: PUT /api/v1/crm/counterparties/{id} ---

    @Transactional
    fun updateCounterparty(
        id: Long,
        request: UpdateCounterpartyRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): CounterpartyDto {
        val fields = normalizeCounterpartyFields(
            name = request.name,
            kind = request.kind,
            inn = request.inn,
            kpp = request.kpp,
            ogrn = request.ogrn,
            email = request.email,
            phone = request.phone,
            address = request.address,
            notes = request.notes
        )
        val existing = repository.findCounterpartyById(id)
            ?: throw NotFoundException("Контрагент #$id не найден")

        if (existing.version != request.version) {
            throw ConflictException(
                message = "Контрагент изменён другим пользователем. Обновите карточку и повторите.",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to existing.version.toString())
            )
        }

        val now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
        val updated = repository.updateCounterparty(
            id = id,
            fields = fields,
            archived = request.archived,
            expectedVersion = request.version,
            now = now
        )
        if (!updated) {
            val currentVersion = repository.findCounterpartyById(id)?.version ?: existing.version
            throw ConflictException(
                message = "Контрагент изменён другим пользователем. Обновите карточку и повторите.",
                code = "VERSION_CONFLICT",
                details = mapOf("version" to currentVersion.toString())
            )
        }

        auditPort.record(
            AuditEvent(
                userId = principal.userId,
                action = "CRM_COUNTERPARTY_UPDATE",
                entityType = "COUNTERPARTY",
                entityId = id,
                traceId = traceId,
                details = mapOf(
                    "name" to fields.name,
                    "kind" to fields.kind.name,
                    "archived" to request.archived,
                    "version" to (request.version + 1)
                )
            )
        )

        return getCounterparty(id)
    }

    // --- GET /api/v1/crm/counterparties/{id}/contacts ---

    fun listContacts(counterpartyId: Long): List<CounterpartyContactDto> {
        if (!repository.counterpartyExists(counterpartyId)) {
            throw NotFoundException("Контрагент #$counterpartyId не найден")
        }
        return repository.listContacts(counterpartyId).map { it.toDto() }
    }

    // --- F152: POST /api/v1/crm/counterparties/{id}/contacts ---

    @Transactional
    fun addContact(
        counterpartyId: Long,
        request: CreateCounterpartyContactRequest,
        principal: SubjectPrincipal,
        traceId: String
    ): CounterpartyContactDto {
        val fullName = request.fullName.trim()
        if (fullName.isEmpty()) {
            throw ValidationException(
                "ФИО контакта обязательно",
                details = mapOf("fullName" to "required")
            )
        }
        requireMaxLength(fullName, 255, "fullName", "ФИО контакта")
        requireMaxLength(request.position, 128, "position", "Должность")
        requireMaxLength(request.email, 255, "email", "Email")
        requireMaxLength(request.phone, 64, "phone", "Телефон")

        if (!repository.counterpartyExists(counterpartyId)) {
            throw NotFoundException("Контрагент #$counterpartyId не найден")
        }

        val fields = CrmRepository.ContactFields(
            fullName = fullName,
            position = request.position.clean(),
            email = request.email.clean(),
            phone = request.phone.clean(),
            isPrimary = request.isPrimary,
            notes = request.notes.clean()
        )
        val now = OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC)
        val created = repository.insertContact(counterpartyId, fields, now)

        auditPort.record(
            AuditEvent(
                userId = principal.userId,
                action = "CRM_COUNTERPARTY_CONTACT_CREATE",
                entityType = "COUNTERPARTY",
                entityId = counterpartyId,
                traceId = traceId,
                details = mapOf(
                    "contactId" to created.id.toString(),
                    "fullName" to created.fullName,
                    "isPrimary" to created.isPrimary
                )
            )
        )

        return created.toDto()
    }

    private fun normalizeCounterpartyFields(
        name: String,
        kind: CounterpartyKind,
        inn: String?,
        kpp: String?,
        ogrn: String?,
        email: String?,
        phone: String?,
        address: String?,
        notes: String?
    ): CrmRepository.CounterpartyFields {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            throw ValidationException(
                "Наименование контрагента обязательно",
                details = mapOf("name" to "required")
            )
        }
        requireMaxLength(cleanName, 255, "name", "Наименование")
        requireMaxLength(inn, 20, "inn", "ИНН")
        requireMaxLength(kpp, 20, "kpp", "КПП")
        requireMaxLength(ogrn, 20, "ogrn", "ОГРН")
        requireMaxLength(email, 255, "email", "Email")
        requireMaxLength(phone, 64, "phone", "Телефон")

        return CrmRepository.CounterpartyFields(
            name = cleanName,
            kind = kind,
            inn = inn.clean(),
            kpp = kpp.clean(),
            ogrn = ogrn.clean(),
            email = email.clean(),
            phone = phone.clean(),
            address = address.clean(),
            notes = notes.clean()
        )
    }

    private fun parseKind(raw: String?): CounterpartyKind? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return runCatching { CounterpartyKind.valueOf(value.uppercase()) }.getOrNull()
            ?: throw ValidationException(
                "Некорректный вид контрагента: $value",
                details = mapOf("kind" to "invalid")
            )
    }

    private fun parseCursor(raw: String?): Long? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        return value.toLongOrNull()?.takeIf { it > 0 }
            ?: throw ValidationException(
                "Некорректный курсор пагинации: $value",
                details = mapOf("cursor" to "invalid")
            )
    }

    private fun requireMaxLength(value: String?, max: Int, field: String, label: String) {
        if ((value?.trim()?.length ?: 0) > max) {
            throw ValidationException(
                "$label — не больше $max символов",
                details = mapOf(field to "too_long")
            )
        }
    }

    private fun String?.clean(): String? = this?.trim()?.takeIf { it.isNotEmpty() }

    private fun CrmRepository.CounterpartyRow.toDto(contacts: List<CounterpartyContactDto>) = CounterpartyDto(
        id = id.toString(),
        name = name,
        kind = kind,
        inn = inn,
        kpp = kpp,
        ogrn = ogrn,
        email = email,
        phone = phone,
        address = address,
        notes = notes,
        archived = archived,
        createdBy = createdBy.toString(),
        createdAt = createdAt?.toInstant()?.toString(),
        updatedAt = updatedAt?.toInstant()?.toString(),
        version = version,
        contacts = contacts
    )

    private fun CrmRepository.ContactRow.toDto() = CounterpartyContactDto(
        id = id.toString(),
        counterpartyId = counterpartyId.toString(),
        fullName = fullName,
        position = position,
        email = email,
        phone = phone,
        isPrimary = isPrimary,
        notes = notes
    )
}
