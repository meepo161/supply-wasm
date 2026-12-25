package org.supply.planning.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.supply.planning.api.ContractCommandRequest
import org.supply.planning.api.ContractScheduleDto
import org.supply.planning.api.ContractSettingsDto
import org.supply.platform.api.ApiResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard

/**
 * Контроллер договорных графиков (F082–F085, docs/rewrite/09_API_SPECIFICATION.md).
 */
@RestController
@RequestMapping("/api/v1/project-schedules")
class ContractScheduleController(
    private val scheduleService: ContractScheduleService,
    private val permissionGuard: PermissionGuard
) {

    @GetMapping
    fun listSchedules(): ApiResponse<List<ContractScheduleDto>> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = scheduleService.listSchedules(actor))
    }

    @GetMapping("/{projectId}")
    fun getSchedule(@PathVariable projectId: Long): ApiResponse<ContractScheduleDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(data = scheduleService.getSchedule(projectId, actor))
    }

    @PostMapping("/{projectId}")
    fun saveSchedule(
        @PathVariable projectId: Long,
        @Valid @RequestBody request: ContractSettingsDto,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<ContractScheduleDto>> {
        val actor = permissionGuard.currentSubject()
        val (dto, created) = scheduleService.saveSchedule(
            projectId = projectId,
            actor = actor,
            request = request,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        val status = if (created) HttpStatus.CREATED else HttpStatus.OK
        return ResponseEntity.status(status).body(ApiResponse(data = dto))
    }

    @PostMapping("/{projectId}/points/{position}")
    fun applyPointCommand(
        @PathVariable projectId: Long,
        @PathVariable position: Int,
        @Valid @RequestBody request: ContractCommandRequest,
        httpRequest: HttpServletRequest
    ): ApiResponse<ContractScheduleDto> {
        val actor = permissionGuard.currentSubject()
        return ApiResponse(
            data = scheduleService.applyPointCommand(
                projectId = projectId,
                position = position,
                actor = actor,
                request = request,
                traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
            )
        )
    }
}
