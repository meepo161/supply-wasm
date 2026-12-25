package org.supply.config

import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import org.supply.platform.api.ApiError
import org.supply.platform.api.ApiErrorResponse
import org.supply.platform.error.GlobalExceptionHandler
import org.supply.platform.security.SubjectPrincipal
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

@Component
class OriginAndCsrfFilter(
    private val appProperties: AppProperties,
    private val objectMapper: ObjectMapper
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        if (request.method !in MUTATING_METHODS) {
            filterChain.doFilter(request, response)
            return
        }

        // Validate Origin header if present (blocks cross-origin browser requests).
        val origin = request.getHeader("Origin")?.trim()
        if (!origin.isNullOrEmpty() && origin !in appProperties.security.allowedOrigins) {
            writeForbidden(request, response, "ORIGIN_DENIED", "Недопустимый источник запроса (Origin)")
            return
        }

        // For session-authenticated mutating requests, enforce CSRF token matching the session.
        val path = request.requestURI
        if (path in CSRF_EXEMPT_PATHS) {
            filterChain.doFilter(request, response)
            return
        }

        val principal = SecurityContextHolder.getContext().authentication?.principal as? SubjectPrincipal
        if (principal != null) {
            val headerToken = request.getHeader(appProperties.session.csrfHeaderName)?.trim()
            val expectedToken = principal.csrfToken
            if (headerToken.isNullOrEmpty() || !constantTimeEquals(headerToken, expectedToken)) {
                writeForbidden(request, response, "CSRF_INVALID", "Отсутствует или неверен CSRF-токен")
                return
            }
        }

        filterChain.doFilter(request, response)
    }

    private fun constantTimeEquals(a: String, b: String): Boolean =
        MessageDigest.isEqual(a.toByteArray(StandardCharsets.UTF_8), b.toByteArray(StandardCharsets.UTF_8))

    private fun writeForbidden(
        request: HttpServletRequest,
        response: HttpServletResponse,
        code: String,
        message: String
    ) {
        response.status = HttpStatus.FORBIDDEN.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = StandardCharsets.UTF_8.name()
        val body = ApiErrorResponse(
            error = ApiError(code = code, message = message),
            traceId = GlobalExceptionHandler.currentTraceId(request)
        )
        response.writer.write(objectMapper.writeValueAsString(body))
    }

    companion object {
        private val MUTATING_METHODS = setOf("POST", "PUT", "PATCH", "DELETE")
        private val CSRF_EXEMPT_PATHS = setOf(
            "/api/v1/auth/login",
            "/api/v1/admin/bootstrap"
        )
    }
}
