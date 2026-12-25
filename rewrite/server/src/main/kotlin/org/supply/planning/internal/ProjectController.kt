package org.supply.planning.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.planning.api.AddProjectMemberRequest
import org.supply.planning.api.CloseProjectRequest
import org.supply.planning.api.CreateProjectRequest
import org.supply.planning.api.HandoffProjectSpecRequest
import org.supply.planning.api.OpenProjectRequest
import org.supply.planning.api.ProjectDemandSummaryDto
import org.supply.planning.api.ProjectDocumentSummaryDto
import org.supply.planning.api.ProjectDto
import org.supply.planning.api.ProjectHistoryEntryDto
import org.supply.planning.api.ProjectStatus
import org.supply.planning.api.ProjectSummaryDto
import org.supply.planning.api.ProjectSupplyOverviewDto
import org.supply.planning.api.TaskDto
import org.supply.planning.api.TaskStatus
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

/**
 * Контроллер проектов (F243–F256, docs/rewrite/09_API_SPECIFICATION.md).
 */
@RestController
@RequestMapping("/api/v1/projects")
class ProjectController(
    private val projectService: ProjectService,
    private val taskService: TaskService,
    private val permissionGuard: PermissionGuard
) {

    @GetMapping
    fun listProjects(
        @RequestParam(required = false) status: ProjectStatus?,
        @RequestParam(required = false) search: String?,
        @RequestParam(required = false) cursor: String?,
        @RequestParam(required = false) limit: Int?
    ): ApiResponse<PageResponse<ProjectDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(
            data = projectService.listProjects(
                status = status,
                search = search,
                cursor = cursor,
                limit = limit
            )
        )
    }

    @PostMapping
    fun createProject(
        @Valid @RequestBody request: CreateProjectRequest,
        @RequestHeader("Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ProjectDto>> {
        val actor = permissionGuard.currentSubject()
        val created = projectService.createProject(
            actor = actor,
            request = request,
            idempotencyKey = idempotencyKey,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @GetMapping("/{id}")
    fun getProject(@PathVariable id: Long): ApiResponse<ProjectDto> {
        permissionGuard.currentSubject()
        return ApiResponse(data = projectService.getProject(id))
    }

    @PostMapping("/{id}/open")
    fun openProject(
        @PathVariable id: Long,
        @Valid @RequestBody request: OpenProjectRequest,
        @RequestHeader("Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = projectService.openProject(
                id = id,
                actor = actor,
                request = request,
                idempotencyKey = idempotencyKey,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/{id}/close")
    fun closeProject(
        @PathVariable id: Long,
        @Valid @RequestBody request: CloseProjectRequest,
        @RequestHeader("Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = projectService.closeProject(
                id = id,
                actor = actor,
                request = request,
                idempotencyKey = idempotencyKey,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @GetMapping("/{id}/summary")
    fun getProjectSummary(@PathVariable id: Long): ApiResponse<ProjectSummaryDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = projectService.getProjectSummary(id, actor))
    }

    @GetMapping("/{id}/history")
    fun getProjectHistory(
        @PathVariable id: Long,
        @RequestParam(required = false) limit: Int?
    ): ApiResponse<List<ProjectHistoryEntryDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(data = projectService.getProjectHistory(id, limit))
    }

    @GetMapping("/{id}/tasks")
    fun getProjectTasks(
        @PathVariable id: Long,
        @RequestParam(required = false) status: TaskStatus?
    ): ApiResponse<List<TaskDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(data = projectService.getProjectTasks(id, status, taskService))
    }

    @GetMapping("/{id}/demand-summaries")
    fun getProjectDemands(@PathVariable id: Long): ApiResponse<List<ProjectDemandSummaryDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(data = projectService.getProjectDemands(id))
    }

    @GetMapping("/{id}/supply-overview")
    fun getProjectSupplyOverview(@PathVariable id: Long): ApiResponse<ProjectSupplyOverviewDto> {
        permissionGuard.currentSubject()
        return ApiResponse(data = projectService.getProjectSupplyOverview(id))
    }

    @PostMapping("/{id}/handoff-specification")
    fun handoffSpecification(
        @PathVariable id: Long,
        @Valid @RequestBody request: HandoffProjectSpecRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ProjectDemandSummaryDto>> {
        val actor = permissionGuard.currentSubject()
        val result = projectService.handoffSpecification(
            id = id,
            actor = actor,
            request = request,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = result))
    }

    @GetMapping("/{id}/documents")
    fun getProjectDocuments(@PathVariable id: Long): ApiResponse<List<ProjectDocumentSummaryDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(data = projectService.getProjectDocuments(id))
    }

    @PostMapping("/{id}/members")
    fun addMember(
        @PathVariable id: Long,
        @Valid @RequestBody request: AddProjectMemberRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = projectService.addMember(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @DeleteMapping("/{id}/members/{userId}")
    fun removeMember(
        @PathVariable id: Long,
        @PathVariable userId: Long,
        httpRequest: HttpServletRequest
    ): ApiResponse<ProjectDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = projectService.removeMember(
                id = id,
                actor = actor,
                userId = userId,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }
}
