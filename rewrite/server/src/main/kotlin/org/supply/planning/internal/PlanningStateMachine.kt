package org.supply.planning.internal

import org.supply.platform.error.ConflictException
import org.supply.planning.api.ProjectMilestoneStatus
import org.supply.planning.api.ProjectRiskStatus
import org.supply.planning.api.ProjectStageStatus
import org.supply.planning.api.ProjectStatus
import org.supply.planning.api.TaskStatus

/**
 * Pure domain state machine rules for planning entities.
 */
object PlanningStateMachine {

    private val projectTransitions: Map<ProjectStatus, Set<ProjectStatus>> = mapOf(
        ProjectStatus.DRAFT to setOf(ProjectStatus.PLANNED, ProjectStatus.IN_PROGRESS, ProjectStatus.CANCELLED),
        ProjectStatus.PLANNED to setOf(ProjectStatus.IN_PROGRESS, ProjectStatus.ON_HOLD, ProjectStatus.CANCELLED),
        ProjectStatus.IN_PROGRESS to setOf(ProjectStatus.ON_HOLD, ProjectStatus.COMPLETED, ProjectStatus.CLOSED, ProjectStatus.CANCELLED),
        ProjectStatus.ON_HOLD to setOf(ProjectStatus.IN_PROGRESS, ProjectStatus.CANCELLED),
        ProjectStatus.COMPLETED to setOf(ProjectStatus.CLOSED),
        ProjectStatus.CLOSED to emptySet(),
        ProjectStatus.CANCELLED to emptySet()
    )

    private val stageTransitions: Map<ProjectStageStatus, Set<ProjectStageStatus>> = mapOf(
        ProjectStageStatus.PLANNED to setOf(ProjectStageStatus.IN_PROGRESS, ProjectStageStatus.CANCELLED),
        ProjectStageStatus.IN_PROGRESS to setOf(ProjectStageStatus.COMPLETED, ProjectStageStatus.CANCELLED),
        ProjectStageStatus.COMPLETED to emptySet(),
        ProjectStageStatus.CANCELLED to emptySet()
    )

    private val milestoneTransitions: Map<ProjectMilestoneStatus, Set<ProjectMilestoneStatus>> = mapOf(
        ProjectMilestoneStatus.PLANNED to setOf(ProjectMilestoneStatus.REACHED, ProjectMilestoneStatus.MISSED, ProjectMilestoneStatus.CANCELLED),
        ProjectMilestoneStatus.MISSED to setOf(ProjectMilestoneStatus.REACHED, ProjectMilestoneStatus.CANCELLED),
        ProjectMilestoneStatus.REACHED to emptySet(),
        ProjectMilestoneStatus.CANCELLED to emptySet()
    )

    private val riskTransitions: Map<ProjectRiskStatus, Set<ProjectRiskStatus>> = mapOf(
        ProjectRiskStatus.OPEN to setOf(ProjectRiskStatus.MITIGATING, ProjectRiskStatus.CLOSED, ProjectRiskStatus.ACCEPTED),
        ProjectRiskStatus.MITIGATING to setOf(ProjectRiskStatus.OPEN, ProjectRiskStatus.CLOSED, ProjectRiskStatus.ACCEPTED),
        ProjectRiskStatus.CLOSED to setOf(ProjectRiskStatus.OPEN),
        ProjectRiskStatus.ACCEPTED to setOf(ProjectRiskStatus.OPEN)
    )

    private val taskTransitions: Map<TaskStatus, Set<TaskStatus>> = mapOf(
        TaskStatus.NEW to setOf(TaskStatus.ASSIGNED, TaskStatus.CANCELLED),
        TaskStatus.ASSIGNED to setOf(TaskStatus.IN_PROGRESS, TaskStatus.BLOCKED, TaskStatus.CANCELLED),
        TaskStatus.IN_PROGRESS to setOf(TaskStatus.ON_REVIEW, TaskStatus.CLOSED, TaskStatus.BLOCKED, TaskStatus.CANCELLED),
        TaskStatus.REWORK to setOf(TaskStatus.IN_PROGRESS, TaskStatus.ON_REVIEW, TaskStatus.BLOCKED, TaskStatus.CANCELLED),
        TaskStatus.ON_REVIEW to setOf(TaskStatus.CLOSED, TaskStatus.REWORK, TaskStatus.BLOCKED, TaskStatus.CANCELLED),
        TaskStatus.BLOCKED to setOf(TaskStatus.ASSIGNED, TaskStatus.IN_PROGRESS, TaskStatus.CANCELLED),
        TaskStatus.CLOSED to setOf(TaskStatus.REWORK),
        TaskStatus.CANCELLED to setOf(TaskStatus.REWORK)
    )

    fun requireProjectTransition(from: ProjectStatus, to: ProjectStatus) {
        if (to !in (projectTransitions[from] ?: emptySet())) {
            throw ConflictException(
                message = "Недопустимый переход статуса проекта: $from → $to",
                code = "INVALID_STATE_TRANSITION",
                details = mapOf("from" to from.name, "to" to to.name)
            )
        }
    }

    fun requireStageTransition(from: ProjectStageStatus, to: ProjectStageStatus) {
        if (to !in (stageTransitions[from] ?: emptySet())) {
            throw ConflictException(
                message = "Недопустимый переход статуса этапа: $from → $to",
                code = "INVALID_STATE_TRANSITION",
                details = mapOf("from" to from.name, "to" to to.name)
            )
        }
    }

    fun requireMilestoneTransition(from: ProjectMilestoneStatus, to: ProjectMilestoneStatus) {
        if (to !in (milestoneTransitions[from] ?: emptySet())) {
            throw ConflictException(
                message = "Недопустимый переход статуса контрольной точки: $from → $to",
                code = "INVALID_STATE_TRANSITION",
                details = mapOf("from" to from.name, "to" to to.name)
            )
        }
    }

    fun requireRiskTransition(from: ProjectRiskStatus, to: ProjectRiskStatus) {
        if (to !in (riskTransitions[from] ?: emptySet())) {
            throw ConflictException(
                message = "Недопустимый переход статуса риска: $from → $to",
                code = "INVALID_STATE_TRANSITION",
                details = mapOf("from" to from.name, "to" to to.name)
            )
        }
    }

    fun requireTaskTransition(from: TaskStatus, to: TaskStatus) {
        if (to !in (taskTransitions[from] ?: emptySet())) {
            throw ConflictException(
                message = "Недопустимый переход статуса задачи: $from → $to",
                code = "INVALID_STATE_TRANSITION",
                details = mapOf("from" to from.name, "to" to to.name)
            )
        }
    }
}
