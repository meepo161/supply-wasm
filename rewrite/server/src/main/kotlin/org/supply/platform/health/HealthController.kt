package org.supply.platform.health

import org.jooq.DSLContext
import org.slf4j.LoggerFactory
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import java.time.Clock
import java.time.format.DateTimeFormatter

data class HealthResponse(
    val status: String,
    val database: String,
    val timestamp: String
)

@RestController
class HealthController(
    private val dsl: DSLContext,
    private val clock: Clock
) {
    private val logger = LoggerFactory.getLogger(HealthController::class.java)

    @GetMapping("/health")
    fun health(): ResponseEntity<HealthResponse> {
        val dbOk = try {
            dsl.fetchOne("SELECT 1") != null
        } catch (ex: Exception) {
            logger.warn("Health check DB probe failed: {}", ex.message)
            false
        }
        val response = HealthResponse(
            status = if (dbOk) "ok" else "degraded",
            database = if (dbOk) "up" else "down",
            timestamp = DateTimeFormatter.ISO_INSTANT.format(clock.instant())
        )
        return ResponseEntity.status(if (dbOk) HttpStatus.OK else HttpStatus.SERVICE_UNAVAILABLE).body(response)
    }
}
