package org.example.project.config

import io.ktor.server.config.*

private const val DEFAULT_PORT = 8080
private const val DEFAULT_SESSION_TTL_MINUTES = 480L
private const val DEFAULT_REMEMBER_SESSION_TTL_MINUTES = 30L * 24 * 60
private const val DEFAULT_COOKIE_NAME = "erp_session"
private const val DEFAULT_STORAGE_PATH = "./.local/storage"
private val DEFAULT_ALLOWED_ORIGINS = listOf(
    "http://localhost:8080",
    "http://localhost:8081",
    "http://localhost:8090",
    "http://localhost:8091"
)
private val DEFAULT_PUSH_ALLOWED_HOSTS = listOf(
    "fcm.googleapis.com",
    "updates.push.services.mozilla.com",
    "web.push.apple.com"
)

data class PushSettings(
    val vapidPublicKey: String?,
    val vapidPrivateKey: String?,
    val vapidSubject: String?,
    val allowedHosts: List<String>
) {
    val enabled: Boolean
        get() = !vapidPublicKey.isNullOrBlank() && !vapidPrivateKey.isNullOrBlank() && !vapidSubject.isNullOrBlank()
}

data class AssistantSettings(
    val enabled: Boolean,
    val baseUrl: String,
    val model: String,
    val timeoutSeconds: Long
)

data class AppConfig(
    val port: Int,
    val dbUrl: String,
    val dbUser: String,
    val dbPassword: String,
    val sessionTtlMinutes: Long,
    val rememberSessionTtlMinutes: Long = DEFAULT_REMEMBER_SESSION_TTL_MINUTES,
    val cookieName: String,
    val storagePath: String,
    val allowedOrigins: List<String>,
    val cookieSecure: Boolean,
    val push: PushSettings,
    val assistant: AssistantSettings,
    val seedEmployees: Boolean = false
) {
    companion object {
        fun load(config: ApplicationConfig): AppConfig {
            val production = config.propertyOrNull("security.production")?.getString()?.toBooleanStrict() ?: false
            val settings = AppConfig(
                port = config.propertyOrNull("ktor.deployment.port")?.getString()?.toIntOrNull() ?: DEFAULT_PORT,
                dbUrl = config.propertyOrNull("database.url")?.getString() ?: "jdbc:postgresql://localhost:5434/erp",
                dbUser = config.propertyOrNull("database.user")?.getString() ?: "erp",
                dbPassword = config.propertyOrNull("database.password")?.getString() ?: "erp",
                sessionTtlMinutes = config.propertyOrNull("session.ttlMinutes")?.getString()?.toLongOrNull()
                    ?: DEFAULT_SESSION_TTL_MINUTES,
                rememberSessionTtlMinutes = config.setting("session.rememberTtlMinutes", "ERP_REMEMBER_SESSION_TTL_MINUTES")
                    ?.toLongOrNull()
                    ?: DEFAULT_REMEMBER_SESSION_TTL_MINUTES,
                cookieName = config.propertyOrNull("session.cookieName")?.getString() ?: DEFAULT_COOKIE_NAME,
                storagePath = config.propertyOrNull("storage.path")?.getString() ?: DEFAULT_STORAGE_PATH,
                allowedOrigins = config.propertyOrNull("security.allowedOrigins")?.getString()
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?: DEFAULT_ALLOWED_ORIGINS,
                cookieSecure = config.propertyOrNull("security.cookieSecure")?.getString()?.toBooleanStrictOrNull()
                    ?: false,
                push = PushSettings(
                    vapidPublicKey = config.setting("push.vapidPublicKey", "ERP_PUSH_VAPID_PUBLIC_KEY"),
                    vapidPrivateKey = config.setting("push.vapidPrivateKey", "ERP_PUSH_VAPID_PRIVATE_KEY"),
                    vapidSubject = config.setting("push.vapidSubject", "ERP_PUSH_VAPID_SUBJECT"),
                    allowedHosts = config.setting("push.allowedHosts", "ERP_PUSH_ALLOWED_HOSTS")
                        ?.split(",")
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        ?: DEFAULT_PUSH_ALLOWED_HOSTS
                ),
                assistant = AssistantSettings(
                    enabled = config.setting("assistant.enabled", "ERP_ASSISTANT_ENABLED")
                        ?.toBooleanStrictOrNull() ?: true,
                    baseUrl = config.setting("assistant.baseUrl", "ERP_ASSISTANT_BASE_URL")
                        ?: "http://127.0.0.1:18080",
                    model = config.setting("assistant.model", "ERP_ASSISTANT_MODEL")
                        ?: "qwen4-35b-a3b-ud-iq4_xs",
                    timeoutSeconds = config.setting("assistant.timeoutSeconds", "ERP_ASSISTANT_TIMEOUT_SECONDS")
                        ?.toLongOrNull() ?: 120L
                ),
                seedEmployees = config.setting("seed.employees", "ERP_SEED_EMPLOYEES")
                    ?.toBooleanStrictOrNull() ?: false
            )
            if (production) {
                require(!settings.seedEmployees) { "Production forbids ERP_SEED_EMPLOYEES=true" }
                require(settings.cookieSecure) { "Production requires ERP_COOKIE_SECURE=true" }
                require(settings.dbPassword.isNotBlank() && settings.dbPassword != "erp") {
                    "Production requires a non-default ERP_DB_PASSWORD"
                }
                require(settings.allowedOrigins.isNotEmpty() && settings.allowedOrigins.all(::isHttpsOrigin)) {
                    "Production requires explicit HTTPS origins in ERP_ALLOWED_ORIGINS"
                }
            }
            return settings
        }

        private fun isHttpsOrigin(value: String): Boolean {
            val uri = runCatching { java.net.URI(value) }.getOrNull() ?: return false
            return uri.scheme == "https" && uri.host != null && uri.userInfo == null &&
                uri.rawPath.isNullOrEmpty() && uri.rawQuery == null && uri.rawFragment == null &&
                (uri.port == -1 || uri.port in 1..65535) && !value.endsWith(':')
        }

        private fun ApplicationConfig.setting(path: String, environmentVariable: String): String? =
            propertyOrNull(path)?.getString()?.takeIf { it.isNotBlank() } ?: System.getenv(environmentVariable)
    }
}
