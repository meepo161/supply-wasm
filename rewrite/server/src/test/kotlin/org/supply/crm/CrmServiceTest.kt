package org.supply.crm

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.anyBoolean
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.ArgumentMatchers.anyLong
import org.mockito.Mockito.`when`
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.supply.crm.api.CounterpartyKind
import org.supply.crm.api.CreateCounterpartyContactRequest
import org.supply.crm.api.CreateCounterpartyRequest
import org.supply.crm.api.UpdateCounterpartyRequest
import org.supply.crm.internal.CrmRepository
import org.supply.crm.internal.CrmService
import org.supply.platform.audit.AuditEvent
import org.supply.platform.audit.AuditPort
import org.supply.platform.error.ConflictException
import org.supply.platform.error.NotFoundException
import org.supply.platform.error.ValidationException
import org.supply.platform.security.SubjectPrincipal
import java.time.Clock
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

class CrmServiceTest {

    private val fixedInstant = Instant.parse("2026-12-25T12:00:00Z")
    private val fixedClock = Clock.fixed(fixedInstant, ZoneOffset.UTC)
    private val now = OffsetDateTime.ofInstant(fixedInstant, ZoneOffset.UTC)

    private val principal = SubjectPrincipal(
        userId = 7L,
        login = "crm_user",
        fullName = "Менеджер CRM",
        email = null,
        departmentId = null,
        active = true,
        version = 0L,
        roleIds = emptySet(),
        permissions = setOf("suppliers:read", "suppliers:manage"),
        sessionId = UUID.randomUUID(),
        csrfToken = "csrf-unit"
    )

    private fun sampleRow(
        id: Long = 10L,
        name: String = "ООО «Вектор»",
        kind: CounterpartyKind = CounterpartyKind.CUSTOMER,
        inn: String? = "7701234567",
        archived: Boolean = false,
        version: Long = 0L
    ) = CrmRepository.CounterpartyRow(
        id = id,
        name = name,
        kind = kind,
        inn = inn,
        kpp = "770101001",
        ogrn = "1027700123456",
        email = "info@vector.test",
        phone = "+7 495 000-00-00",
        address = "г. Москва, ул. Тестовая, 1",
        notes = null,
        archived = archived,
        createdBy = 7L,
        createdAt = now,
        updatedAt = now,
        version = version
    )

    @Test
    fun `listCounterparties returns page with nextCursor when more rows exist`() {
        val repo = mock(CrmRepository::class.java)
        val audit = mock(AuditPort::class.java)
        val service = CrmService(repo, audit, fixedClock)

        val rows = listOf(sampleRow(id = 3L), sampleRow(id = 2L), sampleRow(id = 1L))
        `when`(repo.listCounterparties(CounterpartyKind.CUSTOMER, "вектор", false, 3, null))
            .thenReturn(rows)
        `when`(repo.listContactsByCounterpartyIds(listOf(3L, 2L)))
            .thenReturn(
                mapOf(
                    3L to listOf(
                        CrmRepository.ContactRow(
                            id = 100L,
                            counterpartyId = 3L,
                            fullName = "Иванов Иван",
                            position = "Директор",
                            email = "ivanov@vector.test",
                            phone = null,
                            isPrimary = true,
                            notes = null
                        )
                    )
                )
            )

        val page = service.listCounterparties(
            kind = "customer",
            search = "вектор",
            archived = false,
            limit = 2,
            cursor = null
        )

        assertEquals(2, page.items.size)
        assertEquals("3", page.items[0].id)
        assertEquals("2", page.items[1].id)
        assertEquals("2", page.nextCursor)
        assertEquals(1, page.items[0].contacts.size)
        assertEquals("Иванов Иван", page.items[0].contacts[0].fullName)
    }

    @Test
    fun `listCounterparties rejects invalid kind and invalid cursor`() {
        val repo = mock(CrmRepository::class.java)
        val audit = mock(AuditPort::class.java)
        val service = CrmService(repo, audit, fixedClock)

        assertThrows<ValidationException> {
            service.listCounterparties(kind = "UNKNOWN", search = null, archived = null, limit = 50, cursor = null)
        }
        assertThrows<ValidationException> {
            service.listCounterparties(kind = null, search = null, archived = null, limit = 50, cursor = "abc")
        }
    }

    @Test
    fun `createCounterparty trims fields and writes audit event`() {
        val repo = mock(CrmRepository::class.java)
        val capturedEvents = mutableListOf<AuditEvent>()
        val audit = object : AuditPort {
            override fun record(event: AuditEvent) {
                capturedEvents += event
            }
        }
        val service = CrmService(repo, audit, fixedClock)

        val expectedFields = CrmRepository.CounterpartyFields(
            name = "ООО «Вектор»",
            kind = CounterpartyKind.PARTNER,
            inn = "7701234567",
            kpp = null,
            ogrn = null,
            email = "sales@vector.test",
            phone = null,
            address = null,
            notes = null
        )
        `when`(repo.createCounterparty(expectedFields, 7L, now)).thenReturn(42L)
        `when`(repo.findCounterpartyById(42L)).thenReturn(sampleRow(id = 42L, kind = CounterpartyKind.PARTNER))
        `when`(repo.listContacts(42L)).thenReturn(emptyList())

        val created = service.createCounterparty(
            CreateCounterpartyRequest(
                name = "  ООО «Вектор»  ",
                kind = CounterpartyKind.PARTNER,
                inn = " 7701234567 ",
                kpp = "   ",
                email = " sales@vector.test "
            ),
            principal,
            "trace-1"
        )

        assertEquals("42", created.id)
        assertEquals(CounterpartyKind.PARTNER, created.kind)
        assertEquals(1, capturedEvents.size)
        assertEquals("CRM_COUNTERPARTY_CREATE", capturedEvents[0].action)
        assertEquals("COUNTERPARTY", capturedEvents[0].entityType)
        assertEquals(42L, capturedEvents[0].entityId)
    }

    @Test
    fun `createCounterparty rejects blank name`() {
        val repo = mock(CrmRepository::class.java)
        val audit = mock(AuditPort::class.java)
        val service = CrmService(repo, audit, fixedClock)

        assertThrows<ValidationException> {
            service.createCounterparty(
                CreateCounterpartyRequest(name = "   ", kind = CounterpartyKind.CUSTOMER),
                principal,
                "trace-blank"
            )
        }
    }

    @Test
    fun `updateCounterparty throws NotFoundException when missing`() {
        val repo = mock(CrmRepository::class.java)
        val audit = mock(AuditPort::class.java)
        val service = CrmService(repo, audit, fixedClock)

        `when`(repo.findCounterpartyById(999L)).thenReturn(null)

        assertThrows<NotFoundException> {
            service.updateCounterparty(
                999L,
                UpdateCounterpartyRequest(name = "Test", kind = CounterpartyKind.CUSTOMER, version = 0L),
                principal,
                "trace-404"
            )
        }
    }

    @Test
    fun `updateCounterparty throws VERSION_CONFLICT when version differs`() {
        val repo = mock(CrmRepository::class.java)
        val audit = mock(AuditPort::class.java)
        val service = CrmService(repo, audit, fixedClock)

        `when`(repo.findCounterpartyById(10L)).thenReturn(sampleRow(id = 10L, version = 3L))

        val ex = assertThrows<ConflictException> {
            service.updateCounterparty(
                10L,
                UpdateCounterpartyRequest(name = "New Name", kind = CounterpartyKind.CUSTOMER, version = 2L),
                principal,
                "trace-409"
            )
        }
        assertEquals("VERSION_CONFLICT", ex.code)
        assertEquals("3", ex.details["version"])
    }

    @Test
    fun `addContact validates counterparty existence and records audit`() {
        val repo = mock(CrmRepository::class.java)
        val capturedEvents = mutableListOf<AuditEvent>()
        val audit = object : AuditPort {
            override fun record(event: AuditEvent) {
                capturedEvents += event
            }
        }
        val service = CrmService(repo, audit, fixedClock)

        `when`(repo.counterpartyExists(10L)).thenReturn(true)
        `when`(
            repo.insertContact(
                10L,
                CrmRepository.ContactFields(
                    fullName = "Петрова Анна",
                    position = "Инженер",
                    email = "petrova@vector.test",
                    phone = null,
                    isPrimary = true,
                    notes = null
                ),
                now
            )
        ).thenReturn(
            CrmRepository.ContactRow(
                id = 55L,
                counterpartyId = 10L,
                fullName = "Петрова Анна",
                position = "Инженер",
                email = "petrova@vector.test",
                phone = null,
                isPrimary = true,
                notes = null
            )
        )

        val contact = service.addContact(
            10L,
            CreateCounterpartyContactRequest(
                fullName = "  Петрова Анна ",
                position = " Инженер ",
                email = " petrova@vector.test ",
                isPrimary = true
            ),
            principal,
            "trace-cc"
        )

        assertEquals("55", contact.id)
        assertEquals("10", contact.counterpartyId)
        assertTrue(contact.isPrimary)
        assertNull(contact.phone)
        assertEquals(1, capturedEvents.size)
        assertEquals("CRM_COUNTERPARTY_CONTACT_CREATE", capturedEvents[0].action)
    }

    @Test
    fun `addContact throws NotFoundException when counterparty does not exist`() {
        val repo = mock(CrmRepository::class.java)
        val audit = mock(AuditPort::class.java)
        val service = CrmService(repo, audit, fixedClock)

        `when`(repo.counterpartyExists(777L)).thenReturn(false)

        assertThrows<NotFoundException> {
            service.addContact(
                777L,
                CreateCounterpartyContactRequest(fullName = "Сидоров Пётр"),
                principal,
                "trace-cc-404"
            )
        }
    }
}
