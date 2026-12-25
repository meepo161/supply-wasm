package org.supply.procurement.internal

import org.supply.procurement.api.InvoiceCheckFindingDto
import org.supply.procurement.api.ParsedInvoiceDraftDto
import org.supply.procurement.api.ParsedInvoiceLineDto
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.regex.Pattern

/**
 * Точные расчёты счёта поставщика и сверки с заказом по docs/rewrite/06 и 07 §Сверка стоимости.
 */
object InvoiceReconciliationCalculator {

    private val HUNDRED = BigDecimal("100")
    private val PRICE_TOLERANCE = BigDecimal("0.005")
    private val TOTAL_TOLERANCE = BigDecimal("0.01")
    private val ELIGIBLE_PO_STATUSES = setOf("APPROVED", "SENT", "PARTIALLY_DELIVERED", "DELIVERED")

    data class LineAmounts(
        val lineTotal: BigDecimal, // scale 2 HALF_UP
        val vatAmount: BigDecimal  // scale 2 HALF_UP
    )

    data class InvoiceLineInput(
        val id: Long,
        val purchaseOrderLineId: Long?,
        val description: String,
        val quantity: BigDecimal,
        val unit: String,
        val unitPrice: BigDecimal,
        val vatRate: BigDecimal?,
        val printedLineTotal: BigDecimal?,
        val printedVatAmount: BigDecimal?
    )

    data class PoLineSnapshot(
        val id: Long,
        val purchaseOrderId: Long,
        val quantity: BigDecimal,
        val unit: String,
        val unitPriceExVat: BigDecimal,
        val vatRate: BigDecimal,
        val otherInvoicedQty: BigDecimal
    )

    data class ReconciliationOutput(
        val status: String, // OK, WARNING, REQUIRES_REASON, ERROR
        val calculatedSubtotal: BigDecimal,
        val calculatedVatTotal: BigDecimal,
        val calculatedTotal: BigDecimal,
        val findings: List<InvoiceCheckFindingDto>
    )

    /**
     * A = round(q * p, 2), HALF_UP.
     * Если НДС включён: VAT = round(A * r / (100 + r), 2).
     * Если НДС сверху:  VAT = round(A * r / 100, 2).
     * Пример 07: A = 120, r = 20% -> 20 (включён), 24 (сверху).
     */
    fun calculateLineAmounts(
        quantity: BigDecimal,
        unitPrice: BigDecimal,
        vatRate: BigDecimal?,
        vatIncluded: Boolean
    ): LineAmounts {
        val rate = vatRate ?: BigDecimal.ZERO
        val amount = quantity.multiply(unitPrice).setScale(2, RoundingMode.HALF_UP)
        val vat = if (rate.compareTo(BigDecimal.ZERO) == 0) {
            BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        } else if (vatIncluded) {
            amount.multiply(rate).divide(HUNDRED.add(rate), 2, RoundingMode.HALF_UP)
        } else {
            amount.multiply(rate).divide(HUNDRED, 2, RoundingMode.HALF_UP)
        }
        return LineAmounts(lineTotal = amount, vatAmount = vat)
    }

    /**
     * Цена без НДС, scale 4, HALF_UP.
     */
    fun priceExcludingVat(unitPrice: BigDecimal, vatRate: BigDecimal?, vatIncluded: Boolean): BigDecimal {
        val rate = vatRate ?: BigDecimal.ZERO
        return if (!vatIncluded || rate.compareTo(BigDecimal.ZERO) == 0) {
            unitPrice.setScale(4, RoundingMode.HALF_UP)
        } else {
            unitPrice.multiply(HUNDRED).divide(HUNDRED.add(rate), 4, RoundingMode.HALF_UP)
        }
    }

    fun reconcile(
        purchaseOrderId: Long?,
        purchaseOrderStatus: String?,
        poExpectedTotalWithVat: BigDecimal?,
        existingOtherInvoicesTotal: BigDecimal,
        vatIncluded: Boolean,
        printedTotal: BigDecimal?,
        lines: List<InvoiceLineInput>,
        poLinesById: Map<Long, PoLineSnapshot>
    ): ReconciliationOutput {
        val findings = mutableListOf<InvoiceCheckFindingDto>()
        var subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var vatTotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var printedLinesSum = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        var hasAnyPrintedLine = false

        if (purchaseOrderId != null && purchaseOrderStatus != null && purchaseOrderStatus !in ELIGIBLE_PO_STATUSES) {
            findings += InvoiceCheckFindingDto(
                severity = "ERROR",
                code = "PO_STATUS_NOT_ELIGIBLE",
                message = "Статус заказа $purchaseOrderStatus не допускает сверку счёта",
                expected = ELIGIBLE_PO_STATUSES.joinToString(","),
                actual = purchaseOrderStatus
            )
        }

        for (line in lines) {
            val rate = line.vatRate ?: BigDecimal.ZERO
            val calc = calculateLineAmounts(line.quantity, line.unitPrice, rate, vatIncluded)
            subtotal = subtotal.add(calc.lineTotal)
            vatTotal = vatTotal.add(calc.vatAmount)

            if (line.printedLineTotal != null) {
                hasAnyPrintedLine = true
                printedLinesSum = printedLinesSum.add(line.printedLineTotal.setScale(2, RoundingMode.HALF_UP))
                if (line.printedLineTotal.setScale(2, RoundingMode.HALF_UP).compareTo(calc.lineTotal) != 0) {
                    findings += InvoiceCheckFindingDto(
                        severity = "WARNING",
                        code = "PRINTED_LINE_TOTAL_MISMATCH",
                        message = "Печатная сумма строки отличается от расчётной",
                        lineId = line.id.toString(),
                        expected = calc.lineTotal.toPlainString(),
                        actual = line.printedLineTotal.setScale(2, RoundingMode.HALF_UP).toPlainString()
                    )
                }
            }

            if (line.printedVatAmount != null &&
                line.printedVatAmount.setScale(2, RoundingMode.HALF_UP).compareTo(calc.vatAmount) != 0
            ) {
                findings += InvoiceCheckFindingDto(
                    severity = "WARNING",
                    code = "PRINTED_VAT_MISMATCH",
                    message = "Печатный НДС строки отличается от расчётного",
                    lineId = line.id.toString(),
                    expected = calc.vatAmount.toPlainString(),
                    actual = line.printedVatAmount.setScale(2, RoundingMode.HALF_UP).toPlainString()
                )
            }

            if (line.purchaseOrderLineId != null) {
                val poLine = poLinesById[line.purchaseOrderLineId]
                if (poLine == null || (purchaseOrderId != null && poLine.purchaseOrderId != purchaseOrderId)) {
                    findings += InvoiceCheckFindingDto(
                        severity = "ERROR",
                        code = "PO_LINE_MISMATCH",
                        message = "Строка счёта ссылается на строку другого или несуществующего заказа",
                        lineId = line.id.toString()
                    )
                    continue
                }

                val remainingToInvoice = poLine.quantity.subtract(poLine.otherInvoicedQty)
                if (line.quantity > remainingToInvoice) {
                    findings += InvoiceCheckFindingDto(
                        severity = "ERROR",
                        code = "OVER_INVOICED_QTY",
                        message = "Количество в счёте превышает остаток к выставлению по заказу",
                        lineId = line.id.toString(),
                        expected = remainingToInvoice.stripTrailingZeros().toPlainString(),
                        actual = line.quantity.stripTrailingZeros().toPlainString()
                    )
                }

                val invPriceExVat = priceExcludingVat(line.unitPrice, rate, vatIncluded)
                val priceDiff = invPriceExVat.subtract(poLine.unitPriceExVat.setScale(4, RoundingMode.HALF_UP)).abs()
                if (priceDiff > PRICE_TOLERANCE) {
                    findings += InvoiceCheckFindingDto(
                        severity = "REQUIRES_REASON",
                        code = "PRICE_EXCEEDS_TOLERANCE",
                        message = "Цена без НДС отличается от заказа более чем на 0.005",
                        lineId = line.id.toString(),
                        expected = poLine.unitPriceExVat.setScale(4, RoundingMode.HALF_UP).toPlainString(),
                        actual = invPriceExVat.toPlainString()
                    )
                }

                if (rate.compareTo(poLine.vatRate) != 0) {
                    findings += InvoiceCheckFindingDto(
                        severity = "REQUIRES_REASON",
                        code = "VAT_RATE_MISMATCH",
                        message = "Ставка НДС в счёте не совпадает со ставкой в заказе",
                        lineId = line.id.toString(),
                        expected = poLine.vatRate.stripTrailingZeros().toPlainString(),
                        actual = rate.stripTrailingZeros().toPlainString()
                    )
                }

                if (!line.unit.trim().equals(poLine.unit.trim(), ignoreCase = true)) {
                    findings += InvoiceCheckFindingDto(
                        severity = "WARNING",
                        code = "UNIT_MISMATCH",
                        message = "Единица измерения отличается от заказа",
                        lineId = line.id.toString(),
                        expected = poLine.unit,
                        actual = line.unit
                    )
                }
            }
        }

        val total = if (vatIncluded) subtotal else subtotal.add(vatTotal).setScale(2, RoundingMode.HALF_UP)

        if (printedTotal != null && hasAnyPrintedLine &&
            printedTotal.setScale(2, RoundingMode.HALF_UP).compareTo(printedLinesSum) != 0
        ) {
            findings += InvoiceCheckFindingDto(
                severity = "REQUIRES_REASON",
                code = "PRINTED_TOTAL_MISMATCH",
                message = "Печатный итог не совпадает с суммой печатных строк",
                expected = printedLinesSum.toPlainString(),
                actual = printedTotal.setScale(2, RoundingMode.HALF_UP).toPlainString()
            )
        }

        if (poExpectedTotalWithVat != null) {
            val cumulative = existingOtherInvoicesTotal.add(total).setScale(2, RoundingMode.HALF_UP)
            val expected = poExpectedTotalWithVat.setScale(2, RoundingMode.HALF_UP)
            if (cumulative.subtract(expected) > TOTAL_TOLERANCE) {
                findings += InvoiceCheckFindingDto(
                    severity = "REQUIRES_REASON",
                    code = "PO_TOTAL_EXCEEDS_TOLERANCE",
                    message = "Сумма неотменённых счетов превышает сумму заказа более чем на 0.01",
                    expected = expected.toPlainString(),
                    actual = cumulative.toPlainString()
                )
            }
        }

        val status = when {
            findings.any { it.severity == "ERROR" } -> "ERROR"
            findings.any { it.severity == "REQUIRES_REASON" } -> "REQUIRES_REASON"
            findings.any { it.severity == "WARNING" } -> "WARNING"
            else -> "OK"
        }

        return ReconciliationOutput(
            status = status,
            calculatedSubtotal = subtotal,
            calculatedVatTotal = vatTotal,
            calculatedTotal = total,
            findings = findings
        )
    }

    /**
     * Простой детерминированный разбор текста счёта/PDF в черновик для ручной сверки оператором (F307).
     */
    fun parseInvoiceText(rawText: String, vatIncluded: Boolean): ParsedInvoiceDraftDto {
        val text = rawText.replace("\r\n", "\n").trim()
        val warnings = mutableListOf<String>()

        val numberPattern = Pattern.compile("""(?iu)сч[её]т[^\d\n№N]*(?:№|N|#)\s*([A-Za-zА-Яа-я0-9\-/]+)""")
        val numberMatcher = numberPattern.matcher(text)
        val invoiceNumber = if (numberMatcher.find()) numberMatcher.group(1)?.trim() else null
        if (invoiceNumber == null) warnings += "Номер счёта не распознан автоматически"

        val dateIsoMatcher = Pattern.compile("""\b(\d{4}-\d{2}-\d{2})\b""").matcher(text)
        val dateRuMatcher = Pattern.compile("""\b(\d{2})\.(\d{2})\.(\d{4})\b""").matcher(text)
        val invoiceDate = when {
            dateIsoMatcher.find() -> dateIsoMatcher.group(1)
            dateRuMatcher.find() -> "${dateRuMatcher.group(3)}-${dateRuMatcher.group(2)}-${dateRuMatcher.group(1)}"
            else -> null
        }
        if (invoiceDate == null) warnings += "Дата счёта не распознана автоматически"

        val innMatcher = Pattern.compile("""(?iu)ИНН\s*[:№]?\s*(\d{10,12})""").matcher(text)
        val supplierInn = if (innMatcher.find()) innMatcher.group(1) else null

        val totalMatcher = Pattern.compile("""(?iu)(?:итого|всего\s+к\s+оплате)[^\d\n]*([\d\s]+[.,]\d{2})""").matcher(text)
        val printedTotal = if (totalMatcher.find()) {
            normalizeNumber(totalMatcher.group(1))
        } else {
            null
        }

        // Формат строки: Наименование ; количество ; ед ; цена ; НДС%
        // либо табличная строка: "Название 10 шт 120.00 20%"
        val lines = mutableListOf<ParsedInvoiceLineDto>()
        val semicolonPattern = Pattern.compile("""^([^;]+);\s*([\d.,]+)\s*;\s*([^;]+)\s*;\s*([\d.,]+)(?:\s*;\s*([\d.,]+)%?)?$""")
        val spacePattern = Pattern.compile("""^(.+?)\s+([\d.,]+)\s+(шт|кг|м|л|уп|компл|PCS|KG|M)\s+([\d.,]+)(?:\s+([\d.,]+)\s*%)?$""", Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE)

        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val mSemi = semicolonPattern.matcher(line)
            val mSpace = spacePattern.matcher(line)
            if (mSemi.matches()) {
                val desc = mSemi.group(1).trim()
                val qty = normalizeNumber(mSemi.group(2)) ?: continue
                val unit = mSemi.group(3).trim()
                val price = normalizeNumber(mSemi.group(4)) ?: continue
                val vat = mSemi.group(5)?.let { normalizeNumber(it) } ?: "0"
                val calc = calculateLineAmounts(qty.toBigDecimal(), price.toBigDecimal(), vat.toBigDecimal(), vatIncluded)
                lines += ParsedInvoiceLineDto(desc, qty, unit, price, vat, calc.lineTotal.toPlainString())
            } else if (mSpace.matches()) {
                val desc = mSpace.group(1).trim()
                val qty = normalizeNumber(mSpace.group(2)) ?: continue
                val unit = mSpace.group(3).trim()
                val price = normalizeNumber(mSpace.group(4)) ?: continue
                val vat = mSpace.group(5)?.let { normalizeNumber(it) } ?: "0"
                val calc = calculateLineAmounts(qty.toBigDecimal(), price.toBigDecimal(), vat.toBigDecimal(), vatIncluded)
                lines += ParsedInvoiceLineDto(desc, qty, unit, price, vat, calc.lineTotal.toPlainString())
            }
        }

        if (lines.isEmpty()) warnings += "Товарные строки не распознаны — заполните вручную"

        return ParsedInvoiceDraftDto(
            invoiceNumber = invoiceNumber,
            invoiceDate = invoiceDate,
            supplierInn = supplierInn,
            currency = "RUB",
            vatIncluded = vatIncluded,
            printedTotal = printedTotal,
            lines = lines,
            warnings = warnings
        )
    }

    private fun normalizeNumber(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.replace(" ", "").replace("\u00A0", "").replace(",", ".")
        return cleaned.toBigDecimalOrNull()?.stripTrailingZeros()?.toPlainString()
    }
}
