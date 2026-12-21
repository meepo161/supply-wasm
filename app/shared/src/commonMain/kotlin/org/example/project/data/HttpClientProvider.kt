package org.example.project.data

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngineConfig
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.http.URLProtocol
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Адрес API-сервера. Один источник для HTTP-клиента и для ссылок, которые открываются
 * в браузере напрямую (печать наряда, CSV-выгрузки), чтобы они не расходились.
 */
object ApiServer {
    internal val endpoint by lazy { resolveApiEndpoint() }
    val baseUrl: String get() = endpoint.baseUrl
    val socketUrl: String get() = endpoint.socketUrl
}

internal data class ApiEndpoint(val host: String, val port: Int, val secure: Boolean) {
    private val authority = if (secure && port == 443) host else "$host:$port"
    val baseUrl = (if (secure) "https://" else "http://") + authority
    val socketUrl = (if (secure) "wss://" else "ws://") + authority
}

internal fun browserApiEndpoint(protocol: String, hostname: String, browserPort: String): ApiEndpoint {
    val secure = protocol == "https:"
    val port = when {
        secure -> browserPort.toIntOrNull() ?: 443
        browserPort == "8091" -> 8090
        else -> 8080
    }
    return ApiEndpoint(apiHostForBrowserHostname(hostname), port, secure)
}

fun apiHostForBrowserHostname(hostname: String): String = hostname.ifBlank { "localhost" }

internal fun <T : HttpClientEngineConfig> HttpClientConfig<T>.configureBaseClient() {
    expectSuccess = false
    install(io.ktor.client.plugins.HttpTimeout) { requestTimeoutMillis = 60_000L }
    install(WebSockets)
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                isLenient = true
                encodeDefaults = false
            }
        )
    }
    defaultRequest {
        url {
            protocol = if (ApiServer.endpoint.secure) URLProtocol.HTTPS else URLProtocol.HTTP
            host = ApiServer.endpoint.host
            port = ApiServer.endpoint.port
        }
    }
}

internal expect fun resolveApiEndpoint(): ApiEndpoint

expect fun createAuthHttpClient(): HttpClient
