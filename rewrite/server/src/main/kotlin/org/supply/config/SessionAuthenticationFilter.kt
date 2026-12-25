package org.supply.config

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import org.supply.iam.internal.SessionService
import java.util.UUID

@Component
class SessionAuthenticationFilter(
    private val sessionService: SessionService,
    private val appProperties: AppProperties
) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        if (SecurityContextHolder.getContext().authentication == null) {
            val sessionCookie = request.cookies
                ?.firstOrNull { it.name == appProperties.session.cookieName }
                ?.value
            val sessionId = sessionCookie?.let { raw ->
                runCatching { UUID.fromString(raw) }.getOrNull()
            }
            if (sessionId != null) {
                val principal = sessionService.loadPrincipal(sessionId)
                if (principal != null) {
                    val auth = UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        principal.authorities
                    )
                    auth.details = WebAuthenticationDetailsSource().buildDetails(request)
                    SecurityContextHolder.getContext().authentication = auth
                }
            }
        }
        filterChain.doFilter(request, response)
    }
}
