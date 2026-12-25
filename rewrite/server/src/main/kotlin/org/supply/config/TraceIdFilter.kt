package org.supply.config

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.MDC
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import org.supply.platform.error.GlobalExceptionHandler
import java.util.UUID

@Component
class TraceIdFilter : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val incoming = request.getHeader(TRACE_ID_HEADER)
            ?.trim()
            ?.takeIf { SAFE_TRACE_ID.matches(it) }
        val traceId = incoming ?: UUID.randomUUID().toString()
        request.setAttribute(GlobalExceptionHandler.TRACE_ID_ATTRIBUTE, traceId)
        response.setHeader(TRACE_ID_HEADER, traceId)
        MDC.put(GlobalExceptionHandler.TRACE_ID_MDC_KEY, traceId)
        try {
            filterChain.doFilter(request, response)
        } finally {
            MDC.remove(GlobalExceptionHandler.TRACE_ID_MDC_KEY)
        }
    }

    companion object {
        const val TRACE_ID_HEADER = "X-Trace-Id"
        private val SAFE_TRACE_ID = Regex("^[A-Za-z0-9._-]{1,64}$")
    }
}
