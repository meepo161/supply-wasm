package org.supply.iam.internal

import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController
import org.supply.config.AppProperties
import org.supply.iam.api.BootstrapRequest
import org.supply.iam.api.BootstrapStatusDto
import org.supply.iam.api.ChangePasswordRequest
import org.supply.iam.api.LoginRequest
import org.supply.iam.api.LoginResponse
import org.supply.iam.api.LogoutResponse
import org.supply.iam.api.MeResponse
import org.supply.platform.api.ApiResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.PermissionGuard
import org.supply.platform.security.SubjectPrincipal
import java.util.UUID

@RestController
@RequestMapping("/api/v1")
class AuthController(
    private val authService: AuthService,
    private val sessionCookieHelper: SessionCookieHelper,
    private val permissionGuard: PermissionGuard,
    private val appProperties: AppProperties
) {
    @GetMapping("/admin/bootstrap-status")
    fun bootstrapStatus(): ApiResponse<BootstrapStatusDto> =
        ApiResponse(data = authService.getBootstrapStatus())

    @PostMapping("/admin/bootstrap")
    fun bootstrap(
        @Valid @RequestBody request: BootstrapRequest,
        httpRequest: HttpServletRequest,
        httpResponse: HttpServletResponse
    ): ResponseEntity<ApiResponse<LoginResponse>> {
        val result = authService.bootstrap(
            request = request,
            clientIp = resolveClientIp(httpRequest),
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        sessionCookieHelper.writeSessionCookies(httpResponse, result.session)
        return ResponseEntity.status(HttpStatus.CREATED).body(
            ApiResponse(data = LoginResponse(user = result.user, csrfToken = result.session.csrfToken))
        )
    }

    @PostMapping("/auth/login")
    fun login(
        @Valid @RequestBody request: LoginRequest,
        httpRequest: HttpServletRequest,
        httpResponse: HttpServletResponse
    ): ApiResponse<LoginResponse> {
        val result = authService.login(
            request = request,
            clientIp = resolveClientIp(httpRequest),
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        sessionCookieHelper.writeSessionCookies(httpResponse, result.session)
        return ApiResponse(data = LoginResponse(user = result.user, csrfToken = result.session.csrfToken))
    }

    @PostMapping("/auth/logout")
    fun logout(
        httpRequest: HttpServletRequest,
        httpResponse: HttpServletResponse
    ): ApiResponse<LogoutResponse> {
        val principal = SecurityContextHolder.getContext().authentication?.principal as? SubjectPrincipal
        val cookieSessionId = httpRequest.cookies
            ?.firstOrNull { it.name == appProperties.session.cookieName }
            ?.value
            ?.let { raw -> runCatching { UUID.fromString(raw) }.getOrNull() }
        val sessionId = principal?.sessionId ?: cookieSessionId

        authService.logout(
            sessionId = sessionId,
            userId = principal?.userId,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        SecurityContextHolder.clearContext()
        sessionCookieHelper.clearSessionCookies(httpResponse)
        return ApiResponse(data = LogoutResponse(loggedOut = true))
    }

    @GetMapping("/auth/me")
    fun me(): ApiResponse<MeResponse> {
        val subject = permissionGuard.currentSubject()
        return ApiResponse(data = MeResponse(user = authService.me(subject)))
    }

    @PostMapping("/auth/password")
    fun changePassword(
        @Valid @RequestBody request: ChangePasswordRequest,
        httpRequest: HttpServletRequest,
        httpResponse: HttpServletResponse
    ): ApiResponse<LoginResponse> {
        val subject = permissionGuard.currentSubject()
        val result = authService.changePassword(
            principal = subject,
            request = request,
            traceId = GlobalExceptionHandler.currentTraceId(httpRequest)
        )
        sessionCookieHelper.writeSessionCookies(httpResponse, result.session)
        return ApiResponse(data = LoginResponse(user = result.user, csrfToken = result.session.csrfToken))
    }

    private fun resolveClientIp(request: HttpServletRequest): String {
        val remote = request.remoteAddr ?: "unknown"
        if (remote in appProperties.security.trustedProxyIps) {
            val forwarded = request.getHeader("X-Forwarded-For")
                ?.split(",")
                ?.firstOrNull()
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
            if (forwarded != null) return forwarded
        }
        return remote
    }
}
