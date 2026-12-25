package org.supply.planning.api

import com.fasterxml.jackson.annotation.JsonInclude

// --- Enums ---

enum class ProjectStatus {
    DRAFT,
    PLANNED,
    IN_PROGRESS,
    ON_HOLD,
    COMPLETED,
    CLOSED,
    CANCELLED
}

enum class ProjectType {
    ORDER_DEVELOPMENT,
    REPEAT_PRODUCTION,
    MODERNIZATION,
    INTERNAL
}

enum class ProjectPriority {
    LOW,
    NORMAL,
    HIGH,
    CRITICAL
}

enum class ProjectStageStatus {
    PLANNED,
    IN_PROGRESS,
    COMPLETED,
    CANCELLED
}

enum class ProjectMilestoneStatus {
    PLANNED,
    REACHED,
    MISSED,
    CANCELLED
}

enum class ProjectRiskCategory {
    TECHNICAL,
    SUPPLY,
    SCHEDULE,
    FINANCIAL,
    ORGANIZATIONAL,
    OTHER
}

enum class ProjectRiskLevel {
    LOW,
    MEDIUM,
    HIGH
}

enum class ProjectRiskCriticality {
    LOW,
    MEDIUM,
    HIGH,
    CRITICAL
}

enum class ProjectRiskStatus {
    OPEN,
    MITIGATING,
    CLOSED,
    ACCEPTED
}

enum class TaskArea {
    PERSONAL,
    PROJECT,
    DEPARTMENT
}

enum class TaskStatus {
    NEW,
    ASSIGNED,
    IN_PROGRESS,
    BLOCKED,
    ON_REVIEW,
    REWORK,
    CLOSED,
    CANCELLED
}

enum class TaskPriority {
    LOW,
    NORMAL,
    HIGH,
    CRITICAL
}

enum class TaskWorkType {
    GENERAL,
    REVIEWED
}

enum class TaskParticipantRole {
    INITIATOR,
    ASSIGNEE,
    COEXECUTOR,
    OBSERVER,
    REVIEWER
}

enum class ReviewDecision {
    ACCEPT,
    RETURN
}

enum class ContractStatus {
    ON_TRACK,
    SOON,
    OVERDUE,
    CLOSED
}

enum class ContractAction {
    REPORT,
    REOPEN,
    MOVE
}

// --- Projects DTOs (F243-F256) ---

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ProjectMemberDto(
    val userId: String,
    val fullName: String,
    val addedAt: String? = null,
    val addedBy: String? = null
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ProjectDto(
    val id: String,
    val number: String,
    val name: String,
    val fullName: String? = null,
    val description: String? = null,
    val projectType: ProjectType? = null,
    val customer: String? = null,
    val ownerId: String,
    val departmentId: String? = null,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val priority: ProjectPriority = ProjectPriority.NORMAL,
    val status: ProjectStatus = ProjectStatus.DRAFT,
    val openingReason: String? = null,
    val openedBy: String? = null,
    val openedAt: String? = null,
    val createdAt: String? = null,
    val createdBy: String,
    val version: String = "0",
    val members: List<ProjectMemberDto> = emptyList()
)

data class CreateProjectRequest(
    val name: String,
    val fullName: String? = null,
    val description: String? = null,
    val projectType: ProjectType? = null,
    val customer: String? = null,
    val ownerId: String,
    val departmentId: String? = null,
    val priority: ProjectPriority? = ProjectPriority.NORMAL,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null
)

data class OpenProjectRequest(
    val openingReason: String,
    val version: String,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null
)

data class CloseProjectRequest(
    val version: String,
    val reason: String? = null
)

data class AddProjectMemberRequest(
    val userId: String
)

data class ProjectHistoryEntryDto(
    val id: String,
    val action: String,
    val title: String,
    val userId: String? = null,
    val userName: String? = null,
    val payload: Map<String, String> = emptyMap(),
    val createdAt: String
)

data class ProjectSummaryDto(
    val projectId: String,
    val taskCount: Int,
    val openTaskCount: Int,
    val completedTaskCount: Int,
    val demandCount: Int,
    val documentCount: Int,
    val memberCount: Int,
    val isMember: Boolean,
    val canManageMembers: Boolean
)

data class ProjectDemandSummaryDto(
    val id: String,
    val number: String,
    val title: String,
    val status: String,
    val createdAt: String? = null
)

data class ProjectSupplyOverviewDto(
    val projectId: String,
    val integrationAvailable: Boolean,
    val totalDemands: Int = 0,
    val coveredLines: Int = 0,
    val totalLines: Int = 0,
    val openPurchaseOrders: Int = 0,
    val note: String? = null
)

data class HandoffProjectSpecRequest(
    val title: String? = null,
    val note: String? = null,
    val bomRevisionId: String? = null,
    val version: String? = null
)

data class ProjectDocumentSummaryDto(
    val id: String,
    val number: String,
    val title: String,
    val status: String,
    val docType: String? = null,
    val updatedAt: String? = null
)

// --- Project Plan DTOs (F221-F242) ---

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ProjectMilestoneDto(
    val id: String,
    val projectId: String,
    val stageId: String? = null,
    val name: String,
    val description: String? = null,
    val plannedAt: String? = null,
    val actualAt: String? = null,
    val status: ProjectMilestoneStatus = ProjectMilestoneStatus.PLANNED,
    val responsibleId: String? = null,
    val note: String? = null,
    val createdAt: String,
    val createdBy: String,
    val version: String = "0"
)

data class CreateProjectMilestoneRequest(
    val name: String,
    val stageId: String? = null,
    val description: String? = null,
    val plannedAt: String? = null,
    val responsibleId: String? = null
)

data class UpdateProjectMilestoneRequest(
    val name: String? = null,
    val stageId: String? = null,
    val description: String? = null,
    val plannedAt: String? = null,
    val responsibleId: String? = null,
    val note: String? = null,
    val version: String
)

data class ProjectMilestoneCommandRequest(
    val version: String,
    val note: String? = null
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ProjectStageDto(
    val id: String,
    val projectId: String,
    val name: String,
    val description: String? = null,
    val sequence: Int,
    val status: ProjectStageStatus = ProjectStageStatus.PLANNED,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val actualStartAt: String? = null,
    val actualEndAt: String? = null,
    val responsibleId: String? = null,
    val completionCriteria: String? = null,
    val cancelReason: String? = null,
    val createdAt: String,
    val createdBy: String,
    val version: String = "0",
    val milestones: List<ProjectMilestoneDto> = emptyList()
)

data class CreateProjectStageRequest(
    val name: String,
    val description: String? = null,
    val sequence: Int? = null,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val responsibleId: String? = null,
    val completionCriteria: String? = null
)

data class UpdateProjectStageRequest(
    val name: String? = null,
    val description: String? = null,
    val sequence: Int? = null,
    val plannedStartAt: String? = null,
    val plannedEndAt: String? = null,
    val responsibleId: String? = null,
    val completionCriteria: String? = null,
    val version: String
)

data class ProjectStageCommandRequest(
    val version: String,
    val note: String? = null
)

@JsonInclude(JsonInclude.Include.NON_NULL)
data class ProjectRiskDto(
    val id: String,
    val projectId: String,
    val title: String,
    val description: String? = null,
    val category: ProjectRiskCategory = ProjectRiskCategory.OTHER,
    val probability: ProjectRiskLevel,
    val impact: ProjectRiskLevel,
    val criticality: ProjectRiskCriticality,
    val status: ProjectRiskStatus = ProjectRiskStatus.OPEN,
    val responsibleId: String? = null,
    val responsePlan: String? = null,
    val dueDate: String? = null,
    val stageId: String? = null,
    val taskId: String? = null,
    val outcome: String? = null,
    val closedAt: String? = null,
    val closedBy: String? = null,
    val createdAt: String,
    val createdBy: String,
    val version: String = "0"
)

data class CreateProjectRiskRequest(
    val title: String,
    val description: String? = null,
    val category: ProjectRiskCategory = ProjectRiskCategory.OTHER,
    val probability: ProjectRiskLevel,
    val impact: ProjectRiskLevel,
    val criticality: ProjectRiskCriticality,
    val responsibleId: String? = null,
    val responsePlan: String? = null,
    val dueDate: String? = null,
    val stageId: String? = null,
    val taskId: String? = null
)

data class UpdateProjectRiskRequest(
    val title: String? = null,
    val description: String? = null,
    val category: ProjectRiskCategory? = null,
    val probability: ProjectRiskLevel? = null,
    val impact: ProjectRiskLevel? = null,
    val criticality: ProjectRiskCriticality? = null,
    val responsibleId: String? = null,
    val responsePlan: String? = null,
    val dueDate: String? = null,
    val stageId: String? = null,
    val taskId: String? = null,
    val version: String
)

data class CloseProjectRiskRequest(
    val version: String,
    val outcome: String,
    val status: ProjectRiskStatus = ProjectRiskStatus.CLOSED
)

data class ProjectPlanSummaryDto(
    val projectId: String,
    val stageCount: Int,
    val completedStageCount: Int,
    val currentStageId: String? = null,
    val currentStageName: String? = null,
    val milestoneCount: Int,
    val reachedMilestoneCount: Int,
    val nextMilestoneId: String? = null,
    val nextMilestoneName: String? = null,
    val nextMilestonePlannedAt: String? = null,
    val openRiskCount: Int,
    val criticalRiskCount: Int
)

// --- Tasks DTOs (F334-F347) ---

@JsonInclude(JsonInclude.Include.NON_NULL)
data class TaskDto(
    val id: String,
    val number: String,
    val area: TaskArea,
    val status: TaskStatus,
    val type: TaskWorkType,
    val title: String,
    val description: String? = null,
    val acceptanceCriteria: String? = null,
    val result: String? = null,
    val initiatorId: String,
    val assigneeId: String? = null,
    val reviewerId: String? = null,
    val coexecutorIds: List<String> = emptyList(),
    val observerIds: List<String> = emptyList(),
    val projectId: String? = null,
    val departmentId: String? = null,
    val dueDate: String? = null,
    val plannedStartAt: String? = null,
    val priority: TaskPriority = TaskPriority.NORMAL,
    val blockedReason: String? = null,
    val blockedBy: String? = null,
    val blockedAt: String? = null,
    val unblockResponsibleId: String? = null,
    val closedAt: String? = null,
    val createdAt: String? = null,
    val createdBy: String,
    val version: String = "0"
)

data class CreateTaskRequest(
    val title: String,
    val description: String? = null,
    val area: TaskArea,
    val type: TaskWorkType,
    val projectId: String? = null,
    val departmentId: String? = null,
    val assigneeId: String? = null,
    val reviewerId: String? = null,
    val coexecutorIds: List<String> = emptyList(),
    val observerIds: List<String> = emptyList(),
    val dueDate: String? = null,
    val plannedStartAt: String? = null,
    val priority: TaskPriority? = TaskPriority.NORMAL,
    val acceptanceCriteria: String? = null
)

data class AssignTaskRequest(
    val assigneeId: String,
    val version: String
)

data class TaskCommandRequest(
    val version: String
)

data class SubmitResultRequest(
    val result: String,
    val version: String
)

data class ReviewTaskRequest(
    val decision: ReviewDecision,
    val reason: String? = null,
    val version: String
)

data class BlockTaskRequest(
    val reason: String,
    val unblockResponsibleId: String? = null,
    val version: String
)

data class ReopenTaskRequest(
    val reason: String,
    val version: String
)

data class CancelTaskRequest(
    val reason: String,
    val version: String
)

// --- Contract Schedule DTOs (F082-F085) ---

data class ContractSettingsDto(
    val number: String,
    val leadId: String,
    val start: String,
    val due: String,
    val percentages: List<Int> = listOf(0, 20, 45, 80, 100),
    val warningDays: Int = 5,
    val automatic: Boolean = false,
    val comment: String = "",
    val version: String? = null,
    val reason: String = ""
)

data class ContractCommandRequest(
    val version: String,
    val action: ContractAction,
    val note: String = "",
    val date: String? = null
)

data class ContractPointDto(
    val id: String,
    val position: Int,
    val name: String,
    val planned: String,
    val actual: String? = null,
    val author: String? = null,
    val note: String? = null,
    val automatic: Boolean = false,
    val files: Int = 0
)

data class ContractHistoryDto(
    val position: Int? = null,
    val action: String,
    val author: String,
    val at: String,
    val previous: String? = null,
    val date: String? = null,
    val note: String
)

data class ContractFactsDto(
    val demands: Int = 0,
    val covered: Int = 0,
    val orders: Int = 0,
    val completed: Int = 0,
    val plannedUnits: Int = 0,
    val shipped: Int = 0
)

data class ContractScheduleDto(
    val projectId: String,
    val projectName: String,
    val customer: String? = null,
    val lead: String,
    val settings: ContractSettingsDto,
    val version: String,
    val canManage: Boolean,
    val canReport: Boolean,
    val status: ContractStatus,
    val next: Int? = null,
    val points: List<ContractPointDto>,
    val facts: ContractFactsDto = ContractFactsDto(),
    val history: List<ContractHistoryDto> = emptyList(),
    val weekStart: String = "",
    val weekEnd: String = "",
    val reportsThisWeek: Int = 0,
    val pendingThisWeek: Int = 0
)
