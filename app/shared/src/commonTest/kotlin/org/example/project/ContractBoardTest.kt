package org.example.project

import kotlin.test.Test
import kotlin.test.assertEquals
import org.example.project.dto.*
import org.example.project.ui.projects.contractOverview
import org.example.project.ui.projects.visibleContracts

class ContractBoardTest {
    private fun row(id: Long, lead: Long, status: ContractStatus, date: String) = ContractScheduleDto(
        id, "Заказ $id", "Завод", "Иванов", ContractSettings("Д-$id", lead, "2026-01-01", "2026-12-30"),
        0, true, true, status, if (status == ContractStatus.CLOSED) null else 1,
        listOf(ContractPointDto(id, 1, "Старт", date, null, null, null, false, 0)),
        ContractFactsDto(0,0,0,0,0,0)
    )

    @Test
    fun urgentFirstAndLeadIdentifiedById() {
        val board = listOf(row(1, 21, ContractStatus.CLOSED, "2026-01-01"),
            row(2, 22, ContractStatus.SOON, "2026-06-05"), row(3, 21, ContractStatus.OVERDUE, "2026-06-01"))
        assertEquals(listOf(3L, 2L, 1L), visibleContracts(board, "завод", null, null).map { it.projectId })
        assertEquals(3L, visibleContracts(board, " Д-3 ", ContractStatus.OVERDUE, 21L).single().projectId)
        assertEquals(2, contractOverview(board).size)
        val week = contractOverview(board.map { it.copy(reportsThisWeek = 1, pendingThisWeek = 2) })
        assertEquals(2, week.first { it.leadId == 21L }.reported)
        assertEquals(4, week.first { it.leadId == 21L }.pending)
        assertEquals(1, contractOverview(board).first { it.leadId == 21L }.counts[ContractStatus.OVERDUE])
    }
}
