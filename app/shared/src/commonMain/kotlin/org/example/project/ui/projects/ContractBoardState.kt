package org.example.project.ui.projects

import androidx.compose.runtime.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import org.example.project.data.ApiResult
import org.example.project.data.ProjectApiClient
import org.example.project.dto.*

internal val contractPriority = listOf(ContractStatus.OVERDUE, ContractStatus.SOON, ContractStatus.ON_TRACK, ContractStatus.CLOSED)
internal val stepLabels = listOf("Старт", "Защита", "Закупка", "Сборка", "Отгрузка")

internal val ContractScheduleDto.pending get() = points.firstOrNull { it.position == next }

internal fun visibleContracts(
    all: List<ContractScheduleDto>, query: String, status: ContractStatus?, lead: Long?
): List<ContractScheduleDto> {
    val term = query.trim()
    return all.filter { row ->
        (status == null || row.status == status) && (lead == null || row.settings.leadId == lead) &&
            listOfNotNull(row.settings.number, row.customer, row.projectName, row.lead, row.settings.comment)
                .any { it.contains(term, ignoreCase = true) }
    }.sortedWith(compareBy({ contractPriority.indexOf(it.status) }, { it.pending?.planned }, { it.settings.number }))
}

internal data class LeadOverview(
    val leadId: Long, val name: String, val counts: Map<ContractStatus, Int>,
    val reported: Int, val pending: Int
)

internal fun contractOverview(rows: List<ContractScheduleDto>) = rows.groupBy { it.settings.leadId }
    .map { (id, entries) -> LeadOverview(id, entries.first().lead, entries.groupingBy { it.status }.eachCount(),
        entries.sumOf { it.reportsThisWeek }, entries.sumOf { it.pendingThisWeek }) }
    .sortedWith(compareByDescending<LeadOverview> { it.counts[ContractStatus.OVERDUE] ?: 0 }.thenBy { it.name })

internal sealed interface ScheduleDialog {
    data class Configure(val project: ProjectDto, val schedule: ContractScheduleDto?) : ScheduleDialog
    data class Detail(val schedule: ContractScheduleDto, val position: Int?) : ScheduleDialog
    data object Choose : ScheduleDialog
}

internal class ContractBoardState(private val api: ProjectApiClient, private val scope: CoroutineScope) {
    var rows by mutableStateOf(emptyList<ContractScheduleDto>())
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var dialog by mutableStateOf<ScheduleDialog?>(null)
        private set

    fun show(next: ScheduleDialog?) {
        if (busy) return
        error = null
        dialog = next
    }

    private fun <T> request(block: suspend () -> ApiResult<T>, success: (T) -> Unit) {
        if (busy) return
        busy = true
        error = null
        scope.launch {
            try {
                when (val result = block()) {
                    is ApiResult.Success -> success(result.data)
                    is ApiResult.Error -> error = result.localizedMessage
                }
            } finally {
                busy = false
            }
        }
    }

    fun refresh() = request({ api.contracts() }) { rows = it }

    private fun replace(schedule: ContractScheduleDto) {
        rows = rows.filterNot { it.projectId == schedule.projectId } + schedule
    }

    fun open(id: Long, position: Int? = null) = request({ api.contract(id) }) {
        replace(it)
        dialog = ScheduleDialog.Detail(it, position)
    }

    fun save(id: Long, settings: ContractSettings) = request({ api.saveContract(id, settings) }) {
        replace(it)
        dialog = null
    }

    fun act(id: Long, position: Int, cmd: ContractCommand) = request({ api.updatePoint(id, position, cmd) }) {
        replace(it)
        dialog = null
    }
}
