package org.supply.config

import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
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
import java.time.Clock
import java.util.concurrent.ConcurrentHashMap

@Component
class RateLimitFilter(
    private val appProperties: AppProperties,
    private val objectMapper: ObjectMapper,
    private val clock: Clock
) : OncePerRequestFilter() {

    private val buckets = ConcurrentHashMap<String, Bucket>()

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val cfg = appProperties.security.rateLimit
        if (!cfg.enabled || !request.requestURI.startsWith("/api/")) {
            filterChain.doFilter(request, response)
            return
        }

        val principal = SecurityContextHolder.getContext().authentication?.principal as? SubjectPrincipal
        if (principal == null) {
            filterChain.doFilter(request, response)
            return
        }

        val isRead = request.method == "GET" || request.method == "HEAD"
        val limit = if (isRead) cfg.maxReads else cfg.maxCommands
        val kind = if (isRead) "r" else "w"
        val key = "${principal.userId}:$kind"
        val windowMillis = cfg.windowSeconds * 1000L
        val now = clock.millis()

        val retryAfter = checkAndConsume(key, limit, windowMillis, now)
        if (retryAfter != null) {
            response.status = HttpStatus.TOO_MANY_REQUESTS.value()
            response.setHeader(HttpHeaders.RETRY_AFTER, retryAfter.toString())
            response.contentType = MediaType.APPLICATION_JSON_VALUE
            response.characterEncoding = StandardCharsets.UTF_8.name()
            val body = ApiErrorResponse(
                error = ApiError(
                    code = "RATE_LIMITED",
                    message = "Превышен лимит запросов. Повторите попытку позже"
                ),
                traceId = GlobalExceptionHandler.currentTraceId(request)
            )
            response.writer.write(objectMapper.writeValueAsString(body))
            return
        }

        filterChain.doFilter(request, response)
    }

    private fun checkAndConsume(key: String, limit: Int, windowMillis: Long, now: Long): Long? {
        var retryAfter: Long? = null
        buckets.compute(key) { _, existing ->
            if (existing == null || now - existing.windowStartMs >= windowMillis) {
                Bucket(windowStartMs = now, count = 1)
            } else if (existing.count >= limit) {
                val remainingMs = windowMillis - (now - existing.windowStartMs)
                retryAfter = maxOf(1L, (remainingMs + 999L) / 1000L)
                existing
            } else {
                existing.copy(count = existing.count + 1)
            }
        }
        return retryAfter
    }

    private data class Bucket(val windowStartMs: Long, val count: Int)
}
