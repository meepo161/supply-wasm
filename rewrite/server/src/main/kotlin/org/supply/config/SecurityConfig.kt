package org.supply.config

import com.fasterxml.jackson.databind.ObjectMapper
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity
import org.springframework.security.config.http.SessionCreationPolicy
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter
import org.springframework.web.cors.CorsConfiguration
import org.springframework.web.cors.CorsConfigurationSource
import org.springframework.web.cors.UrlBasedCorsConfigurationSource
import org.supply.platform.api.ApiError
import org.supply.platform.api.ApiErrorResponse
import org.supply.platform.error.GlobalExceptionHandler
import java.nio.charset.StandardCharsets

@Configuration
@EnableWebSecurity
class SecurityConfig(
    private val appProperties: AppProperties,
    private val traceIdFilter: TraceIdFilter,
    private val sessionAuthenticationFilter: SessionAuthenticationFilter,
    private val originAndCsrfFilter: OriginAndCsrfFilter,
    private val rateLimitFilter: RateLimitFilter,
    private val objectMapper: ObjectMapper
) {
    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http
            .csrf { it.disable() } // Enforced via OriginAndCsrfFilter matching our PostgreSQL session token.
            .cors { it.configurationSource(corsConfigurationSource()) }
            .sessionManagement { it.sessionCreationPolicy(SessionCreationPolicy.STATELESS) }
            .formLogin { it.disable() }
            .httpBasic { it.disable() }
            .logout { it.disable() }
            .headers { headers ->
                headers.contentTypeOptions { }
                headers.frameOptions { it.deny() }
                headers.referrerPolicy { it.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER) }
                headers.contentSecurityPolicy { it.policyDirectives("default-src 'none'; frame-ancestors 'none'") }
            }
            .exceptionHandling { ex ->
                ex.authenticationEntryPoint { request, response, _ ->
                    writeError(request, response, HttpStatus.UNAUTHORIZED, "UNAUTHENTICATED", "Требуется аутентификация")
                }
                ex.accessDeniedHandler { request, response, _ ->
                    writeError(request, response, HttpStatus.FORBIDDEN, "FORBIDDEN", "Недостаточно прав для выполнения операции")
                }
            }
            .authorizeHttpRequests { auth ->
                auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                auth.requestMatchers(HttpMethod.GET, "/health").permitAll()
                auth.requestMatchers(HttpMethod.GET, "/api/v1/admin/bootstrap-status").permitAll()
                auth.requestMatchers(HttpMethod.POST, "/api/v1/admin/bootstrap").permitAll()
                auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                auth.requestMatchers(HttpMethod.POST, "/api/v1/auth/logout").permitAll()
                auth.requestMatchers("/api/v1/**").authenticated()
                auth.anyRequest().authenticated()
            }
            // Return the API error envelope before CORS can send a plain-text rejection.
            .addFilterBefore(originAndCsrfFilter, org.springframework.web.filter.CorsFilter::class.java)
            .addFilterBefore(sessionAuthenticationFilter, OriginAndCsrfFilter::class.java)
            .addFilterBefore(traceIdFilter, SessionAuthenticationFilter::class.java)
            .addFilterBefore(rateLimitFilter, UsernamePasswordAuthenticationFilter::class.java)

        return http.build()
    }

    @Bean
    fun corsConfigurationSource(): CorsConfigurationSource {
        val config = CorsConfiguration()
        config.allowedOrigins = appProperties.security.allowedOrigins
        config.allowedMethods = listOf("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
        config.allowedHeaders = listOf("Content-Type", "X-CSRF-Token", "Idempotency-Key", "X-Trace-Id", "If-Match")
        config.exposedHeaders = listOf("X-Trace-Id", "Retry-After", "ETag")
        config.allowCredentials = true
        config.maxAge = 3600L

        val source = UrlBasedCorsConfigurationSource()
        source.registerCorsConfiguration("/**", config)
        return source
    }

    // Prevent Spring Boot from auto-registering servlet filters twice outside the SecurityFilterChain.
    @Bean
    fun traceIdFilterRegistration(filter: TraceIdFilter): FilterRegistrationBean<TraceIdFilter> =
        FilterRegistrationBean(filter).apply { isEnabled = false }

    @Bean
    fun sessionFilterRegistration(filter: SessionAuthenticationFilter): FilterRegistrationBean<SessionAuthenticationFilter> =
        FilterRegistrationBean(filter).apply { isEnabled = false }

    @Bean
    fun originCsrfFilterRegistration(filter: OriginAndCsrfFilter): FilterRegistrationBean<OriginAndCsrfFilter> =
        FilterRegistrationBean(filter).apply { isEnabled = false }

    @Bean
    fun rateLimitFilterRegistration(filter: RateLimitFilter): FilterRegistrationBean<RateLimitFilter> =
        FilterRegistrationBean(filter).apply { isEnabled = false }

    private fun writeError(
        request: HttpServletRequest,
        response: HttpServletResponse,
        status: HttpStatus,
        code: String,
        message: String
    ) {
        response.status = status.value()
        response.contentType = MediaType.APPLICATION_JSON_VALUE
        response.characterEncoding = StandardCharsets.UTF_8.name()
        val body = ApiErrorResponse(
            error = ApiError(code = code, message = message),
            traceId = GlobalExceptionHandler.currentTraceId(request)
        )
        response.writer.write(objectMapper.writeValueAsString(body))
    }
}
