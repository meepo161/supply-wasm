package org.supply.planning.internal

import org.springframework.stereotype.Component
import org.supply.platform.error.ServiceUnavailableException
import org.supply.planning.api.ContractFactsDto
import org.supply.planning.api.HandoffProjectSpecRequest
import org.supply.planning.api.ProjectDemandSummaryDto
import org.supply.planning.api.ProjectDocumentSummaryDto
import org.supply.planning.api.ProjectSupplyOverviewDto

/**
 * Typed boundary port for cross-module reads/writes owned by procurement, dms, and production.
 * Keeps planning independent until integrator wires real module adapters.
 */
interface PlanningCrossModulePort {
    fun listProjectDemands(projectId: Long): List<ProjectDemandSummaryDto>
    fun getProjectSupplyOverview(projectId: Long): ProjectSupplyOverviewDto
    fun listProjectDocuments(projectId: Long): List<ProjectDocumentSummaryDto>
    fun getContractFacts(projectId: Long): ContractFactsDto
    fun handoffSpecification(projectId: Long, actorId: Long, request: HandoffProjectSpecRequest, traceId: String): ProjectDemandSummaryDto
}

@Component
class PendingCrossModuleAdapter : PlanningCrossModulePort {

    override fun listProjectDemands(projectId: Long): List<ProjectDemandSummaryDto> = emptyList()

    override fun getProjectSupplyOverview(projectId: Long): ProjectSupplyOverviewDto =
        ProjectSupplyOverviewDto(
            projectId = projectId.toString(),
            integrationAvailable = false,
            note = "Модуль procurement ещё не подключён интегратором"
        )

    override fun listProjectDocuments(projectId: Long): List<ProjectDocumentSummaryDto> = emptyList()

    override fun getContractFacts(projectId: Long): ContractFactsDto = ContractFactsDto()

    override fun handoffSpecification(
        projectId: Long,
        actorId: Long,
        request: HandoffProjectSpecRequest,
        traceId: String
    ): ProjectDemandSummaryDto {
        throw ServiceUnavailableException(
            message = "Передача спецификации в закупки будет доступна после подключения модуля procurement",
            code = "INTEGRATION_PENDING",
            details = mapOf("dependency" to "procurement")
        )
    }
}
