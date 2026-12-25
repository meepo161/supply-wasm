package org.supply.planning.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.supply.planning.api.AssignTaskRequest
import org.supply.planning.api.BlockTaskRequest
import org.supply.planning.api.CancelTaskRequest
import org.supply.planning.api.CreateTaskRequest
import org.supply.planning.api.ReopenTaskRequest
import org.supply.planning.api.ReviewTaskRequest
import org.supply.planning.api.SubmitResultRequest
import org.supply.planning.api.TaskArea
import org.supply.planning.api.TaskCommandRequest
import org.supply.planning.api.TaskDto
import org.supply.planning.api.TaskStatus
import org.supply.platform.api.ApiResponse
import org.supply.platform.api.PageResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

/**
 * Контроллер задач (F334–F347, docs/rewrite/09_API_SPECIFICATION.md).
 */
@RestController
@RequestMapping("/api/v1/tasks")
class TaskController(
    private val taskService: TaskService,
    private val permissionGuard: PermissionGuard
) {

    @GetMapping
    fun listTasks(
        @RequestParam(required = false) status: TaskStatus?,
        @RequestParam(required = false) area: TaskArea?,
        @RequestParam(required = false) projectId: Long?,
        @RequestParam(required = false) assigneeId: Long?,
        @RequestParam(required = false) search: String?,
        @RequestParam(required = false) overdueOnly: Boolean?,
        @RequestParam(required = false) cursor: String?,
        @RequestParam(required = false) limit: Int?
    ): ApiResponse<PageResponse<TaskDto>> {
        permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.listTasks(
                status = status,
                area = area,
                projectId = projectId,
                assigneeId = assigneeId,
                search = search,
                overdueOnly = overdueOnly,
                cursor = cursor,
                limit = limit
            )
        )
    }

    @PostMapping
    fun createTask(
        @Valid @RequestBody request: CreateTaskRequest,
        @RequestHeader("Idempotency-Key", required = false) idempotencyKey: String?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<TaskDto>> {
        val actor = permissionGuard.currentSubject()
        val created = taskService.createTask(
            actor = actor,
            request = request,
            idempotencyKey = idempotencyKey,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse(data = created))
    }

    @GetMapping("/{id}")
    fun getTask(@PathVariable id: Long): ApiResponse<TaskDto> {
        permissionGuard.currentSubject()
        return ApiResponse(data = taskService.getTask(id))
    }

    @PostMapping("/{id}/assign")
    fun assignTask(
        @PathVariable id: Long,
        @Valid @RequestBody request: AssignTaskRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<TaskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.assignTask(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/{id}/accept")
    fun acceptTask(
        @PathVariable id: Long,
        @Valid @RequestBody request: TaskCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<TaskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.acceptTask(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/{id}/start")
    fun startTask(
        @PathVariable id: Long,
        @Valid @RequestBody request: TaskCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<TaskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.startTask(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/{id}/result")
    fun submitResult(
        @PathVariable id: Long,
        @Valid @RequestBody request: SubmitResultRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<TaskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.submitResult(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/{id}/send-to-review")
    fun sendToReview(
        @PathVariable id: Long,
        @Valid @RequestBody request: TaskCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<TaskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.sendToReview(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/{id}/review")
    fun reviewTask(
        @PathVariable id: Long,
        @Valid @RequestBody request: ReviewTaskRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<TaskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.reviewTask(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/{id}/close")
    fun closeTask(
        @PathVariable id: Long,
        @Valid @RequestBody request: TaskCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<TaskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.closeTask(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/{id}/block")
    fun blockTask(
        @PathVariable id: Long,
        @Valid @RequestBody request: BlockTaskRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<TaskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.blockTask(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/{id}/unblock")
    fun unblockTask(
        @PathVariable id: Long,
        @Valid @RequestBody request: TaskCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<TaskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.unblockTask(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/{id}/reopen")
    fun reopenTask(
        @PathVariable id: Long,
        @Valid @RequestBody request: ReopenTaskRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<TaskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.reopenTask(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }

    @PostMapping("/{id}/cancel")
    fun cancelTask(
        @PathVariable id: Long,
        @Valid @RequestBody request: CancelTaskRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<TaskDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = taskService.cancelTask(
                id = id,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }
}
