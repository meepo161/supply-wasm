package org.supply.procurement

import org.supply.procurement.internal.InvoiceReconciliationCalculator
import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InvoiceReconciliationCalculatorTest {

    @Test
    fun `calculates VAT included and excluded per spec 07 example`() {
        // Пример 07: A = 120, r = 20% -> 20 (включён), 24 (сверху)
        val inc = InvoiceReconciliationCalculator.calculateLineAmounts(
            quantity = BigDecimal("2"),
            unitPrice = BigDecimal("60"),
            vatRate = BigDecimal("20"),
            vatIncluded = true
        )
        assertEquals(BigDecimal("120.00"), inc.lineTotal)
        assertEquals(BigDecimal("20.00"), inc.vatAmount)

        val exc = InvoiceReconciliationCalculator.calculateLineAmounts(
            quantity = BigDecimal("2"),
            unitPrice = BigDecimal("60"),
            vatRate = BigDecimal("20"),
            vatIncluded = false
        )
        assertEquals(BigDecimal("120.00"), exc.lineTotal)
        assertEquals(BigDecimal("24.00"), exc.vatAmount)
    }

    @Test
    fun `reconcile returns OK when invoice matches purchase order within tolerance`() {
        val out = InvoiceReconciliationCalculator.reconcile(
            purchaseOrderId = 10L,
            purchaseOrderStatus = "SENT",
            poExpectedTotalWithVat = BigDecimal("120.00"),
            existingOtherInvoicesTotal = BigDecimal.ZERO,
            vatIncluded = true,
            printedTotal = BigDecimal("120.00"),
            lines = listOf(
                InvoiceReconciliationCalculator.InvoiceLineInput(
                    id = 1L,
                    purchaseOrderLineId = 100L,
                    description = "Болт М8",
                    quantity = BigDecimal("10"),
                    unit = "PCS",
                    unitPrice = BigDecimal("12.00"),
                    vatRate = BigDecimal("20"),
                    printedLineTotal = BigDecimal("120.00"),
                    printedVatAmount = BigDecimal("20.00")
                )
            ),
            poLinesById = mapOf(
                100L to InvoiceReconciliationCalculator.PoLineSnapshot(
                    id = 100L,
                    purchaseOrderId = 10L,
                    quantity = BigDecimal("10"),
                    unit = "PCS",
                    unitPriceExVat = BigDecimal("10.0000"),
                    vatRate = BigDecimal("20"),
                    otherInvoicedQty = BigDecimal.ZERO
                )
            )
        )
        assertEquals("OK", out.status)
        assertEquals(BigDecimal("120.00"), out.calculatedTotal)
        assertEquals(BigDecimal("20.00"), out.calculatedVatTotal)
        assertTrue(out.findings.isEmpty())
    }

    @Test
    fun `reconcile returns ERROR on over-invoiced quantity and ineligible PO status`() {
        val out = InvoiceReconciliationCalculator.reconcile(
            purchaseOrderId = 10L,
            purchaseOrderStatus = "DRAFT",
            poExpectedTotalWithVat = BigDecimal("100.00"),
            existingOtherInvoicesTotal = BigDecimal.ZERO,
            vatIncluded = true,
            printedTotal = null,
            lines = listOf(
                InvoiceReconciliationCalculator.InvoiceLineInput(
                    id = 1L,
                    purchaseOrderLineId = 100L,
                    description = "Гайка М8",
                    quantity = BigDecimal("12"),
                    unit = "PCS",
                    unitPrice = BigDecimal("10.00"),
                    vatRate = BigDecimal("20"),
                    printedLineTotal = null,
                    printedVatAmount = null
                )
            ),
            poLinesById = mapOf(
                100L to InvoiceReconciliationCalculator.PoLineSnapshot(
                    id = 100L,
                    purchaseOrderId = 10L,
                    quantity = BigDecimal("10"),
                    unit = "PCS",
                    unitPriceExVat = BigDecimal("8.3333"),
                    vatRate = BigDecimal("20"),
                    otherInvoicedQty = BigDecimal.ZERO
                )
            )
        )
        assertEquals("ERROR", out.status)
        assertTrue(out.findings.any { it.code == "PO_STATUS_NOT_ELIGIBLE" })
        assertTrue(out.findings.any { it.code == "OVER_INVOICED_QTY" })
    }

    @Test
    fun `reconcile returns REQUIRES_REASON when price exceeds tolerance`() {
        val out = InvoiceReconciliationCalculator.reconcile(
            purchaseOrderId = 10L,
            purchaseOrderStatus = "APPROVED",
            poExpectedTotalWithVat = BigDecimal("120.00"),
            existingOtherInvoicesTotal = BigDecimal.ZERO,
            vatIncluded = true,
            printedTotal = null,
            lines = listOf(
                InvoiceReconciliationCalculator.InvoiceLineInput(
                    id = 1L,
                    purchaseOrderLineId = 100L,
                    description = "Шайба М8",
                    quantity = BigDecimal("10"),
                    unit = "PCS",
                    unitPrice = BigDecimal("12.00"),
                    vatRate = BigDecimal("20"),
                    printedLineTotal = null,
                    printedVatAmount = null
                )
            ),
            poLinesById = mapOf(
                100L to InvoiceReconciliationCalculator.PoLineSnapshot(
                    id = 100L,
                    purchaseOrderId = 10L,
                    quantity = BigDecimal("10"),
                    unit = "PCS",
                    unitPriceExVat = BigDecimal("9.0000"),
                    vatRate = BigDecimal("20"),
                    otherInvoicedQty = BigDecimal.ZERO
                )
            )
        )
        assertEquals("REQUIRES_REASON", out.status)
        assertTrue(out.findings.any { it.code == "PRICE_EXCEEDS_TOLERANCE" })
    }

    @Test
    fun `parseInvoiceText parses Russian invoice draft deterministically`() {
        val draft = InvoiceReconciliationCalculator.parseInvoiceText(
            rawText = """
                Счёт № INV-42 от 25.12.2026
                ИНН: 7707083893
                Болт М8; 10; PCS; 12.00; 20%
                Итого: 120,00
            """.trimIndent(),
            vatIncluded = true
        )
        assertEquals("INV-42", draft.invoiceNumber)
        assertEquals("2026-12-25", draft.invoiceDate)
        assertEquals("7707083893", draft.supplierInn)
        assertEquals("120", draft.printedTotal)
        assertEquals(1, draft.lines.size)
        assertEquals("Болт М8", draft.lines.first().description)
    }
}
