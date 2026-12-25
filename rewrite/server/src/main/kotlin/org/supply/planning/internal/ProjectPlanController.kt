package org.supply.planning.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.planning.api.CloseProjectRiskRequest
import org.supply.planning.api.CreateProjectMilestoneRequest
import org.supply.planning.api.CreateProjectRiskRequest
import org.supply.planning.api.CreateProjectStageRequest
import org.supply.planning.api.ProjectMilestoneCommandRequest
import org.supply.planning.api.ProjectMilestoneDto
import org.supply.planning.api.ProjectMilestoneStatus
import org.supply.planning.api.ProjectPlanSummaryDto
import org.supply.planning.api.ProjectRiskDto
import org.supply.planning.api.ProjectRiskStatus
import org.supply.planning.api.ProjectStageCommandRequest
import org.supply.planning.api.ProjectStageDto
import org.supply.planning.api.ProjectStageStatus
import org.supply.planning.api.UpdateProjectMilestoneRequest
import org.supply.planning.api.UpdateProjectRiskRequest
import org.supply.planning.api.UpdateProjectStageRequest
import org.supply.platform.api.ApiResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

/**
 * Контроллер плана проекта: этапы, вехи, риски (F221–F242, docs/rewrite/09_API_SPECIFICATION.md).
 */
@RestController
@RequestMapping("/api/v1")
class ProjectPlanController(
    private val planService: ProjectPlanService,
    private val permissionGuard: PermissionGuard
) {

    // --- Stages ---

    @GetMapping("/projects/{projectId}/stages")
    fun listStages(
        @PathVariable projectId: Long,
        @RequestParam(required = false) status: ProjectStageStatus?
    ): ApiResponse<List<ProjectStageDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(data = planService.listStages(projectId, status))
    }

    @PostMapping("/projects/{projectId}/stages")
    fun createStage(
        @PathVariable projectId: Long,
        @Valid @RequestBody request: CreateProjectStageRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ProjectStageDto>> {
        val actor = permissionGuard.currentSubject()
        val created = planService.createStage(
            projectId = projectId,
            actor = actor,
            request = request,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @GetMapping("/project-stages/{id}")
    fun getStage(@PathVariable id: Long): ApiResponse<ProjectStageDto> {
        permissionGuard.currentSubject()
        return ApiResponse(data = planService.getStage(id))
    }

    @PutMapping("/project-stages/{id}")
    fun updateStage(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateProjectStageRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectStageDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = planService.updateStage(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/project-stages/{id}/start")
    fun startStage(
        @PathVariable id: Long,
        @Valid @RequestBody request: ProjectStageCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectStageDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = planService.startStage(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/project-stages/{id}/complete")
    fun completeStage(
        @PathVariable id: Long,
        @Valid @RequestBody request: ProjectStageCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectStageDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = planService.completeStage(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/project-stages/{id}/cancel")
    fun cancelStage(
        @PathVariable id: Long,
        @Valid @RequestBody request: ProjectStageCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectStageDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = planService.cancelStage(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @DeleteMapping("/project-stages/{id}")
    fun deleteStage(
        @PathVariable id: Long,
        @RequestParam version: String,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val actor = permissionGuard.currentSubject()
        planService.deleteStage(
            id = id,
            actor = actor,
            version = version,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.noContent().build()
    }

    // --- Milestones ---

    @GetMapping("/projects/{projectId}/milestones")
    fun listMilestones(
        @PathVariable projectId: Long,
        @RequestParam(required = false) stageId: Long?,
        @RequestParam(required = false) status: ProjectMilestoneStatus?
    ): ApiResponse<List<ProjectMilestoneDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(data = planService.listMilestones(projectId, stageId, status))
    }

    @PostMapping("/projects/{projectId}/milestones")
    fun createMilestone(
        @PathVariable projectId: Long,
        @Valid @RequestBody request: CreateProjectMilestoneRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ProjectMilestoneDto>> {
        val actor = permissionGuard.currentSubject()
        val created = planService.createMilestone(
            projectId = projectId,
            actor = actor,
            request = request,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @PutMapping("/project-milestones/{id}")
    fun updateMilestone(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateProjectMilestoneRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectMilestoneDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = planService.updateMilestone(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/project-milestones/{id}/reach")
    fun reachMilestone(
        @PathVariable id: Long,
        @Valid @RequestBody request: ProjectMilestoneCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectMilestoneDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = planService.reachMilestone(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/project-milestones/{id}/miss")
    fun missMilestone(
        @PathVariable id: Long,
        @Valid @RequestBody request: ProjectMilestoneCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectMilestoneDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = planService.missMilestone(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @DeleteMapping("/project-milestones/{id}")
    fun deleteMilestone(
        @PathVariable id: Long,
        @RequestParam version: String,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val actor = permissionGuard.currentSubject()
        planService.deleteMilestone(
            id = id,
            actor = actor,
            version = version,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.noContent().build()
    }

    // --- Risks ---

    @GetMapping("/projects/{projectId}/risks")
    fun listRisks(
        @PathVariable projectId: Long,
        @RequestParam(required = false) status: ProjectRiskStatus?
    ): ApiResponse<List<ProjectRiskDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(data = planService.listRisks(projectId, status))
    }

    @PostMapping("/projects/{projectId}/risks")
    fun createRisk(
        @PathVariable projectId: Long,
        @Valid @RequestBody request: CreateProjectRiskRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ProjectRiskDto>> {
        val actor = permissionGuard.currentSubject()
        val created = planService.createRisk(
            projectId = projectId,
            actor = actor,
            request = request,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @PutMapping("/project-risks/{id}")
    fun updateRisk(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateProjectRiskRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectRiskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = planService.updateRisk(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/project-risks/{id}/mitigate")
    fun mitigateRisk(
        @PathVariable id: Long,
        @Valid @RequestBody request: ProjectMilestoneCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectRiskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = planService.mitigateRisk(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/project-risks/{id}/reopen")
    fun reopenRisk(
        @PathVariable id: Long,
        @Valid @RequestBody request: ProjectMilestoneCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectRiskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = planService.reopenRisk(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/project-risks/{id}/close")
    fun closeRisk(
        @PathVariable id: Long,
        @Valid @RequestBody request: CloseProjectRiskRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectRiskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = planService.closeRisk(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @DeleteMapping("/project-risks/{id}")
    fun deleteRisk(
        @PathVariable id: Long,
        @RequestParam version: String,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val actor = permissionGuard.currentSubject()
        planService.deleteRisk(
            id = id,
            actor = actor,
            version = version,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.noContent().build()
    }

    // --- Plan summary ---

    @GetMapping("/projects/{projectId}/plan-summary")
    fun getPlanSummary(@PathVariable projectId: Long): ApiResponse<ProjectPlanSummaryDto> {
        permissionGuard.currentSubject()
        return ApiResponse(data = planService.getPlanSummary(projectId))
    }
}
