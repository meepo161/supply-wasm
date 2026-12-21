package org.example.project

import org.example.project.dto.ContractStatus
import org.example.project.service.ContractCalendar
import org.example.project.exception.ValidationException
import org.junit.Test
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class ContractCalendarTest {
    private val today = LocalDate.of(2026, 12, 20)

    @Test
    fun warningIncludesTodayAndExactThreshold() {
        assertEquals(ContractStatus.CLOSED, ContractCalendar.status(null, 4, today))
        assertEquals(ContractStatus.OVERDUE, ContractCalendar.status(today.minusDays(1), 4, today))
        assertEquals(ContractStatus.SOON, ContractCalendar.status(today, 0, today))
        assertEquals(ContractStatus.SOON, ContractCalendar.status(today.plusDays(4), 4, today))
        assertEquals(ContractStatus.ON_TRACK, ContractCalendar.status(today.plusDays(5), 4, today))
    }

    @Test
    fun roundHalfUpAndValidateNorms() {
        val norms = listOf(5, 25, 60, 85, 100)
        assertEquals(listOf(1L, 3L, 6L, 9L, 10L), ContractCalendar.plan(today, today.plusDays(10), norms).map {
            it.toEpochDay() - today.toEpochDay()
        })
        assertFailsWith<ValidationException> { ContractCalendar.plan(today, today.minusDays(1), norms) }
        assertFailsWith<ValidationException> { ContractCalendar.plan(today, today, listOf(5, 5, 60, 85, 100)) }
        assertFailsWith<ValidationException> { ContractCalendar.plan(today, today, listOf(5, 25, 60, 85, 99)) }
    }
}
