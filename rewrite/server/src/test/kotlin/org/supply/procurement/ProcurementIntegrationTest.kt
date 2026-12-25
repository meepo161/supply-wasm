package org.supply.procurement

import org.jooq.DSLContext
import org.jooq.impl.DSL
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import org.supply.platform.security.SubjectPrincipal
import org.supply.procurement.api.DeliveryCancelRequest
import org.supply.procurement.api.DeliveryCreateRequest
import org.supply.procurement.api.DeliveryLineRequest
import org.supply.procurement.api.DemandCreateRequest
import org.supply.procurement.api.DemandLineCreateRequest
import org.supply.procurement.api.DemandVersionRequest
import org.supply.procurement.api.PurchaseOrderCreateRequest
import org.supply.procurement.api.PurchaseOrderLineRequest
import org.supply.procurement.api.PurchaseOrderVersionRequest
import org.supply.procurement.api.SupplierClaimCreateRequest
import org.supply.procurement.api.SupplierClaimTransitionRequest
import org.supply.procurement.api.SupplierInvoiceConfirmCheckRequest
import org.supply.procurement.api.SupplierInvoiceCreateRequest
import org.supply.procurement.api.SupplierInvoiceLineRequest
import org.supply.procurement.api.SupplierOfferCreateRequest
import org.supply.procurement.api.SupplierOfferDecisionRequest
import org.supply.procurement.api.SupplierOfferLineRequest
import org.supply.procurement.internal.DemandService
import org.supply.procurement.internal.PurchaseOrderService
import org.supply.procurement.internal.SupplierClaimService
import org.supply.procurement.internal.SupplierInvoiceService
import org.supply.procurement.internal.SupplierOfferService
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@SpringBootTest
@Transactional
class ProcurementIntegrationTest {

    @Autowired private lateinit var dsl: DSLContext
    @Autowired private lateinit var demandService: DemandService
    @Autowired private lateinit var offerService: SupplierOfferService
    @Autowired private lateinit var poService: PurchaseOrderService
    @Autowired private lateinit var invoiceService: SupplierInvoiceService
    @Autowired private lateinit var claimService: SupplierClaimService

    @Test
    fun `full procurement flow demand to offer to po to delivery to invoice to claim`() {
        val suffix = UUID.randomUUID().toString().take(8)
        val now = OffsetDateTime.now(ZoneOffset.UTC)

        val userId = dsl.insertInto(DSL.table(DSL.name("iam", "users")))
            .set(DSL.field(DSL.name("login"), String::class.java), "proc_test_$suffix")
            .set(DSL.field(DSL.name("password_hash"), String::class.java), "hash")
            .set(DSL.field(DSL.name("full_name"), String::class.java), "Procurement Tester")
            .set(DSL.field(DSL.name("active"), Boolean::class.javaObjectType), true)
            .returning(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .get(DSL.field(DSL.name("id"), Long::class.javaObjectType))

        val actor = SubjectPrincipal(
            userId = userId,
            sessionId = UUID.randomUUID(),
            login = "proc_test_$suffix",
            fullName = "Procurement Tester",
            email = null,
            departmentId = null,
            active = true,
            version = 0L,
            roleIds = emptySet(),
            permissions = setOf("*:*"),
            csrfToken = "csrf-proc-it"
        )

        val supplierId = dsl.insertInto(DSL.table(DSL.name("crm", "counterparties")))
            .set(DSL.field(DSL.name("name"), String::class.java), "ООО Поставщик $suffix")
            .set(DSL.field(DSL.name("kind"), String::class.java), "SUPPLIER")
            .set(DSL.field(DSL.name("archived"), Boolean::class.javaObjectType), false)
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), userId)
            .set(DSL.field(DSL.name("created_at"), OffsetDateTime::class.java), now)
            .set(DSL.field(DSL.name("updated_at"), OffsetDateTime::class.java), now)
            .returning(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .get(DSL.field(DSL.name("id"), Long::class.javaObjectType))

        val nomId = dsl.insertInto(DSL.table(DSL.name("catalog", "nomenclature")))
            .set(DSL.field(DSL.name("code"), String::class.java), "NOM-PROC-$suffix")
            .set(DSL.field(DSL.name("name"), String::class.java), "Втулка тестовая $suffix")
            .set(DSL.field(DSL.name("type"), String::class.java), "MATERIAL")
            .set(DSL.field(DSL.name("unit"), String::class.java), "PCS")
            .set(DSL.field(DSL.name("created_by"), Long::class.javaObjectType), userId)
            .set(DSL.field(DSL.name("created_at"), OffsetDateTime::class.java), now)
            .returning(DSL.field(DSL.name("id"), Long::class.javaObjectType))
            .fetchOne()!!
            .get(DSL.field(DSL.name("id"), Long::class.javaObjectType))

        // 1. Demand
        val demand = demandService.create(
            DemandCreateRequest(
                title = "Потребность $suffix",
                lines = listOf(DemandLineCreateRequest(nomenclatureId = nomId.toString(), quantity = "10", unit = "PCS"))
            ),
            idempotencyKey = "dm-$suffix",
            actor = actor,
            traceId = "t-$suffix"
        )
        assertEquals("DRAFT", demand.status)
        val submitted = demandService.submit(demand.id, DemandVersionRequest(version = demand.version), actor, "t-$suffix")
        val approved = demandService.approve(demand.id, DemandVersionRequest(version = submitted.version), actor, "t-$suffix")
        assertEquals("APPROVED", approved.status)

        // 2. Supplier Offer + select + comparison
        val offer = offerService.create(
            SupplierOfferCreateRequest(
                demandId = demand.id,
                supplierId = supplierId.toString(),
                deliveryDays = 5,
                lines = listOf(
                    SupplierOfferLineRequest(
                        demandLineId = demand.lines.first().id,
                        nomenclatureId = nomId.toString(),
                        quantity = "10",
                        unit = "PCS",
                        unitPrice = "12.00",
                        vatRate = "20",
                        vatIncluded = true
                    )
                )
            ),
            idempotencyKey = "of-$suffix",
            actor = actor,
            traceId = "t-$suffix"
        )
        val selected = offerService.select(offer.id, SupplierOfferDecisionRequest(version = offer.version), actor, "t-$suffix")
        assertEquals("SELECTED", selected.status)
        val comparison = offerService.compareForDemand(demand.id)
        assertTrue(comparison.items.any { it.offerId == offer.id && it.isLowestPrice })

        // 3. Purchase Order lifecycle + delivery + cancel delivery
        val po = poService.create(
            PurchaseOrderCreateRequest(
                supplierId = supplierId.toString(),
                sourceOfferId = offer.id,
                demandIds = listOf(demand.id),
                lines = listOf(
                    PurchaseOrderLineRequest(
                        demandLineId = demand.lines.first().id,
                        nomenclatureId = nomId.toString(),
                        quantity = "10",
                        unit = "PCS",
                        unitPrice = "10.00",
                        vatRate = "20"
                    )
                )
            ),
            idempotencyKey = "po-$suffix",
            actor = actor,
            traceId = "t-$suffix"
        )
        val poApproved = poService.approve(po.id, PurchaseOrderVersionRequest(version = po.version), actor, "t-$suffix")
        val poSent = poService.send(poApproved.id, PurchaseOrderVersionRequest(version = poApproved.version), actor, "t-$suffix")
        assertEquals("SENT", poSent.status)

        val del = poService.createDelivery(
            poSent.id,
            DeliveryCreateRequest(
                deliveredDate = "2026-12-25",
                lines = listOf(DeliveryLineRequest(purchaseOrderLineId = poSent.lines.first().id, quantity = "4"))
            ),
            idempotencyKey = "dlv-$suffix",
            actor = actor,
            traceId = "t-$suffix"
        )
        assertEquals("PARTIALLY_DELIVERED", poService.get(poSent.id).status)

        val cancelledDel = poService.cancelDelivery(del.id, DeliveryCancelRequest(reason = "Ошибка ввода"), actor, "t-$suffix")
        assertEquals("CANCELLED", cancelledDel.status)
        assertEquals("SENT", poService.get(poSent.id).status)

        // 4. Supplier Invoice + check + confirmCheck
        val inv = invoiceService.create(
            SupplierInvoiceCreateRequest(
                invoiceNumber = "INV-$suffix",
                invoiceDate = "2026-12-25",
                supplierId = supplierId.toString(),
                purchaseOrderId = poSent.id,
                vatIncluded = true,
                printedTotal = "120.00",
                lines = listOf(
                    SupplierInvoiceLineRequest(
                        purchaseOrderLineId = poSent.lines.first().id,
                        nomenclatureId = nomId.toString(),
                        description = "Втулка тестовая",
                        quantity = "10",
                        unit = "PCS",
                        unitPrice = "12.00",
                        vatRate = "20",
                        printedLineTotal = "120.00",
                        printedVatAmount = "20.00"
                    )
                )
            ),
            idempotencyKey = "inv-$suffix",
            actor = actor,
            traceId = "t-$suffix"
        )
        val check = invoiceService.check(inv.id)
        assertEquals("REQUIRES_REASON", check.status) // total 120 > po total 100 (ex-vat stored on po)
        val checkedInv = invoiceService.confirmCheck(
            inv.id,
            SupplierInvoiceConfirmCheckRequest(version = inv.version, reason = "НДС включён в печатную сумму счёта"),
            actor,
            "t-$suffix"
        )
        assertEquals("CHECKED", checkedInv.status)

        // 5. Supplier Claim + transition
        val claim = claimService.create(
            SupplierClaimCreateRequest(
                supplierId = supplierId.toString(),
                purchaseOrderId = poSent.id,
                claimType = "DELAY",
                title = "Задержка поставки $suffix",
                description = "Поставка задержана на 2 дня"
            ),
            idempotencyKey = "clm-$suffix",
            actor = actor,
            traceId = "t-$suffix"
        )
        assertEquals("OPEN", claim.status)
        val sentClaim = claimService.transition(
            claim.id,
            SupplierClaimTransitionRequest(version = claim.version, toStatus = "SENT", comment = "Отправлено поставщику"),
            actor,
            "t-$suffix"
        )
        assertEquals("SENT", sentClaim.status)
        assertEquals(2, sentClaim.history.size)
    }
}
