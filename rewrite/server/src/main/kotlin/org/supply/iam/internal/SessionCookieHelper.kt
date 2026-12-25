package org.supply.iam.internal

import jakarta.servlet.http.HttpServletResponse
import org.springframework.http.HttpHeaders
import org.springframework.http.ResponseCookie
import org.springframework.stereotype.Component
import org.supply.config.AppProperties
import java.time.Duration

@Component
class SessionCookieHelper(
    private val appProperties: AppProperties
) {
    fun writeSessionCookies(response: HttpServletResponse, session: CreatedSession) {
        val sessionCookie = ResponseCookie.from(appProperties.session.cookieName, session.id.toString())
            .httpOnly(true)
            .secure(appProperties.security.cookieSecure)
            .sameSite("Lax")
            .path("/")
            .maxAge(session.ttl)
            .build()

        val csrfCookie = ResponseCookie.from(appProperties.session.csrfCookieName, session.csrfToken)
            .httpOnly(false)
            .secure(appProperties.security.cookieSecure)
            .sameSite("Lax")
            .path("/")
            .maxAge(session.ttl)
            .build()

        response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie.toString())
        response.addHeader(HttpHeaders.SET_COOKIE, csrfCookie.toString())
    }

    fun clearSessionCookies(response: HttpServletResponse) {
        val sessionCookie = ResponseCookie.from(appProperties.session.cookieName, "")
            .httpOnly(true)
            .secure(appProperties.security.cookieSecure)
            .sameSite("Lax")
            .path("/")
            .maxAge(Duration.ZERO)
            .build()

        val csrfCookie = ResponseCookie.from(appProperties.session.csrfCookieName, "")
            .httpOnly(false)
            .secure(appProperties.security.cookieSecure)
            .sameSite("Lax")
            .path("/")
            .maxAge(Duration.ZERO)
            .build()

        response.addHeader(HttpHeaders.SET_COOKIE, sessionCookie.toString())
        response.addHeader(HttpHeaders.SET_COOKIE, csrfCookie.toString())
    }
}
