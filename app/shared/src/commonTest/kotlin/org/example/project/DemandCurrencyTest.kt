package org.example.project

import org.example.project.dto.DemandHeaderDto
import org.example.project.dto.DemandSourceType
import org.example.project.dto.DemandStatus
import org.example.project.ui.demand.unpaidTotalsByCurrency
import kotlin.test.Test
import kotlin.test.assertEquals

class DemandCurrencyTest {
    @Test
    fun totalsKeepCurrenciesSeparateAndExcludePaidAndCancelled() {
        val demand = DemandHeaderDto(
            id = 1, number = "D1", sourceType = DemandSourceType.MANUAL, initiatorId = 1,
            createdBy = 1, selectedGrossTotal = "100.00", selectedCurrency = "RUB"
        )
        val totals = unpaidTotalsByCurrency(listOf(
            demand,
            demand.copy(id = 2, selectedCurrency = "USD"),
            demand.copy(id = 3, selectedGrossTotal = "20.50"),
            demand.copy(id = 4, isPaid = true),
            demand.copy(id = 5, status = DemandStatus.CANCELLED)
        ))
        assertEquals(mapOf("RUB" to 120.5, "USD" to 100.0), totals)
    }
}
