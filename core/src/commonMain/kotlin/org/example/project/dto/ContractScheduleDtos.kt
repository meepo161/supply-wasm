package org.example.project.dto

import kotlinx.serialization.Serializable

val contractReports = listOf(
    "Карточка договора, ТЗ и бюджет", "Протокол защиты, КД и спецификация",
    "Реестр оплаты или поступления комплектующих", "Акт готовности сборки", "УПД или акт сдачи-приёмки"
)
val contractNorms = listOf(5, 25, 60, 85, 100)
const val DEFAULT_CONTRACT_WARNING = 4

@Serializable
enum class ContractStatus { ON_TRACK, SOON, OVERDUE, CLOSED }

@Serializable
enum class ContractAction { REPORT, REOPEN, MOVE }

@Serializable
data class ContractSettings(
    val number: String,
    val leadId: Long,
    val start: String,
    val due: String,
    val percentages: List<Int> = contractNorms,
    val warningDays: Int = DEFAULT_CONTRACT_WARNING,
    val automatic: Boolean = false,
    val comment: String = "",
    val version: Long? = null,
    val reason: String = ""
)

@Serializable
data class ContractCommand(
    val version: Long,
    val action: ContractAction,
    val note: String = "",
    val date: String? = null
)

@Serializable
data class ContractPointDto(
    val id: Long,
    val position: Int,
    val name: String,
    val planned: String,
    val actual: String?,
    val author: String?,
    val note: String?,
    val automatic: Boolean,
    val files: Int
)

@Serializable
data class ContractHistoryDto(
    val position: Int?,
    val action: String,
    val author: String,
    val at: String,
    val previous: String?,
    val date: String?,
    val note: String
)

@Serializable
data class ContractFactsDto(
    val demands: Int, val covered: Int,
    val orders: Int, val completed: Int,
    val plannedUnits: Int, val shipped: Int
)

@Serializable
data class ContractScheduleDto(
    val projectId: Long,
    val projectName: String,
    val customer: String?,
    val lead: String,
    val settings: ContractSettings,
    val version: Long,
    val canManage: Boolean,
    val canReport: Boolean,
    val status: ContractStatus,
    val next: Int?,
    val points: List<ContractPointDto>,
    val facts: ContractFactsDto,
    val history: List<ContractHistoryDto> = emptyList(),
    val weekStart: String = "",
    val weekEnd: String = "",
    val reportsThisWeek: Int = 0,
    val pendingThisWeek: Int = 0
)
