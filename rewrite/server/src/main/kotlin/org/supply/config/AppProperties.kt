package org.supply.config

import jakarta.annotation.PostConstruct
import org.springframework.boot.context.properties.ConfigurationProperties
import java.net.URI

@ConfigurationProperties(prefix = "supply")
data class AppProperties(
    val session: SessionProperties = SessionProperties(),
    val security: SecurityProperties = SecurityProperties(),
    val bootstrap: BootstrapProperties = BootstrapProperties()
) {
    data class SessionProperties(
        val cookieName: String = "erp_session",
        val csrfCookieName: String = "erp_csrf",
        val csrfHeaderName: String = "X-CSRF-Token",
        val ttlMinutes: Long = 480L,
        val rememberTtlMinutes: Long = 30L * 24 * 60
    )

    data class SecurityProperties(
        val production: Boolean = false,
        val cookieSecure: Boolean = false,
        val allowedOrigins: List<String> = listOf(
            "http://localhost:5173",
            "http://127.0.0.1:5173",
            "http://localhost:8080",
            "http://localhost:8081",
            "http://localhost:8090",
            "http://localhost:8091"
        ),
        val trustedProxyIps: Set<String> = emptySet(),
        val rateLimit: RateLimitProperties = RateLimitProperties()
    )

    data class RateLimitProperties(
        val enabled: Boolean = true,
        val windowSeconds: Long = 10L,
        val maxReads: Int = 120,
        val maxCommands: Int = 30
    )

    data class BootstrapProperties(
        val enabled: Boolean = true
    )

    @PostConstruct
    fun validate() {
        require(session.ttlMinutes > 0) { "supply.session.ttl-minutes must be > 0" }
        require(session.rememberTtlMinutes >= session.ttlMinutes) {
            "supply.session.remember-ttl-minutes must be >= ttl-minutes"
        }
        if (security.production) {
            require(security.cookieSecure) { "Production requires supply.security.cookie-secure=true" }
            require(security.allowedOrigins.isNotEmpty() && security.allowedOrigins.all(::isHttpsOrigin)) {
                "Production requires explicit HTTPS origins in supply.security.allowed-origins"
            }
        }
    }

    private fun isHttpsOrigin(value: String): Boolean {
        val uri = runCatching { URI(value) }.getOrNull() ?: return false
        return uri.scheme == "https" && uri.host != null && uri.userInfo == null &&
            uri.rawPath.isNullOrEmpty() && uri.rawQuery == null && uri.rawFragment == null &&
            (uri.port == -1 || uri.port in 1..65535) && !value.endsWith(':')
    }
}
