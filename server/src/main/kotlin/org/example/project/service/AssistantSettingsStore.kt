package org.example.project.service

import com.sun.net.httpserver.HttpServer
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.example.project.config.AssistantSettings
import org.example.project.dto.AssistantDeviceCodePollResponseDto
import org.example.project.dto.AssistantDeviceCodeStartResponseDto
import org.example.project.dto.AssistantModelsResponseDto
import org.example.project.dto.AssistantOAuthStartResponseDto
import org.example.project.dto.AssistantProviderType
import org.example.project.dto.AssistantSettingsDto
import org.example.project.dto.UpdateAssistantSettingsRequest
import org.example.project.exception.ValidationException
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.io.File
import java.net.InetSocketAddress
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Duration
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

const val DEFAULT_CODEX_OAUTH_CLIENT_ID = "app_EMoamEEZ73f0CkXaXp7hrann"
const val DEFAULT_CODEX_OAUTH_REDIRECT_URI = "http://localhost:1455/auth/callback"
const val DEFAULT_CODEX_OAUTH_BASE_URL = "https://chatgpt.com/backend-api/codex"
const val DEFAULT_CODEX_CLIENT_VERSION = "0.162.1"
const val DEFAULT_CODEX_DEVICE_USERCODE_URL = "https://auth.openai.com/api/accounts/deviceauth/usercode"
const val DEFAULT_CODEX_DEVICE_TOKEN_URL = "https://auth.openai.com/api/accounts/deviceauth/token"
const val DEFAULT_CODEX_DEVICE_VERIFICATION_URL = "https://auth.openai.com/codex/device"
const val DEFAULT_CODEX_DEVICE_REDIRECT_URI = "https://auth.openai.com/deviceauth/callback"

@Serializable
private data class PersistedAssistantSettings(
    val enabled: Boolean = true,
    val provider: AssistantProviderType = AssistantProviderType.LOCAL_OLLAMA,
    val baseUrl: String = "http://127.0.0.1:18080",
    val model: String = "qwen4-35b-a3b-ud-iq4_xs",
    val timeoutSeconds: Long = 120L,
    val oauthBaseUrl: String = DEFAULT_CODEX_OAUTH_BASE_URL,
    val oauthAuthUrl: String = "https://auth.openai.com/oauth/authorize",
    val oauthTokenUrl: String = "https://auth.openai.com/oauth/token",
    val oauthClientId: String? = DEFAULT_CODEX_OAUTH_CLIENT_ID,
    val oauthRedirectUri: String = DEFAULT_CODEX_OAUTH_REDIRECT_URI,
    val oauthModel: String = "gpt-5.1-codex-mini",
    val oauthAccessToken: String? = null,
    val oauthRefreshToken: String? = null
)

class AssistantSettingsStore(
    defaults: AssistantSettings,
    storagePath: String
) {
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true }
    private val file = File(storagePath, "assistant-settings.json")
    private val httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
    private val secureRandom = SecureRandom()
    private val pkceStates = ConcurrentHashMap<String, String>()

    @Volatile
    private var callbackServer: HttpServer? = null

    @Volatile
    private var state: PersistedAssistantSettings = loadOrDefault(defaults)

    private fun loadOrDefault(defaults: AssistantSettings): PersistedAssistantSettings {
        return runCatching {
            if (file.exists()) {
                val loaded = json.decodeFromString<PersistedAssistantSettings>(file.readText(StandardCharsets.UTF_8))
                val resolvedClientId = loaded.oauthClientId?.takeIf { it.isNotBlank() } ?: DEFAULT_CODEX_OAUTH_CLIENT_ID
                val resolvedBaseUrl = if (
                    loaded.oauthBaseUrl.isBlank() ||
                    (resolvedClientId == DEFAULT_CODEX_OAUTH_CLIENT_ID && loaded.oauthBaseUrl.trimEnd('/') == "https://api.openai.com/v1")
                ) {
                    DEFAULT_CODEX_OAUTH_BASE_URL
                } else {
                    loaded.oauthBaseUrl
                }
                // Авто-подставляем публичный client_id, Codex backend URL и loopback redirect.
                loaded.copy(
                    oauthClientId = resolvedClientId,
                    oauthBaseUrl = resolvedBaseUrl,
                    oauthRedirectUri = if (loaded.oauthRedirectUri.isBlank() || loaded.oauthRedirectUri.endsWith(":8080/api/assistant/oauth/callback")) {
                        DEFAULT_CODEX_OAUTH_REDIRECT_URI
                    } else {
                        loaded.oauthRedirectUri
                    }
                )
            } else {
                PersistedAssistantSettings(
                    enabled = defaults.enabled,
                    provider = AssistantProviderType.LOCAL_OLLAMA,
                    baseUrl = defaults.baseUrl,
                    model = defaults.model,
                    timeoutSeconds = defaults.timeoutSeconds
                )
            }
        }.getOrElse {
            PersistedAssistantSettings(
                enabled = defaults.enabled,
                provider = AssistantProviderType.LOCAL_OLLAMA,
                baseUrl = defaults.baseUrl,
                model = defaults.model,
                timeoutSeconds = defaults.timeoutSeconds
            )
        }
    }

    private fun persist(next: PersistedAssistantSettings) {
        state = next
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(next), StandardCharsets.UTF_8)
        }
    }

    fun currentProvider(): AssistantProviderType = state.provider

    fun currentLocalSettings(): AssistantSettings = AssistantSettings(
        enabled = state.enabled,
        baseUrl = state.baseUrl,
        model = state.model,
        timeoutSeconds = state.timeoutSeconds
    )

    fun currentOAuthToken(): String? = state.oauthAccessToken?.takeIf { it.isNotBlank() }

    fun currentChatGptAccountId(): String? = currentOAuthToken()?.let { extractChatGptAccountId(it) }

    private fun extractChatGptAccountId(jwt: String): String? = runCatching {
        val parts = jwt.split('.')
        if (parts.size < 2) return null
        val decoded = String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8)
        val obj = json.parseToJsonElement(decoded).jsonObject
        val authClaim = obj["https://api.openai.com/auth"]?.jsonObject
        authClaim?.get("chatgpt_account_id")?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: obj["chatgpt_account_id"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
    }.getOrNull()

    fun refreshOAuthToken(): String? {
        val current = state
        val refreshToken = current.oauthRefreshToken?.takeIf { it.isNotBlank() } ?: return null
        val clientId = current.oauthClientId?.takeIf { it.isNotBlank() } ?: DEFAULT_CODEX_OAUTH_CLIENT_ID

        val form = listOf(
            "grant_type" to "refresh_token",
            "refresh_token" to refreshToken,
            "client_id" to clientId
        ).joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, StandardCharsets.UTF_8)}" }

        val req = HttpRequest.newBuilder()
            .uri(URI.create(current.oauthTokenUrl))
            .timeout(Duration.ofSeconds(15))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build()

        val resp = runCatching { httpClient.send(req, HttpResponse.BodyHandlers.ofString()) }.getOrNull() ?: return null
        if (resp.statusCode() !in 200..299) return null

        val root = runCatching { json.parseToJsonElement(resp.body()).jsonObject }.getOrNull() ?: return null
        val newAccess = root["access_token"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return null
        val newRefresh = root["refresh_token"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: refreshToken

        persist(current.copy(oauthAccessToken = newAccess, oauthRefreshToken = newRefresh))
        return newAccess
    }

    fun toDto(): AssistantSettingsDto = AssistantSettingsDto(
        enabled = state.enabled,
        provider = state.provider,
        baseUrl = state.baseUrl,
        model = state.model,
        timeoutSeconds = state.timeoutSeconds,
        oauthBaseUrl = state.oauthBaseUrl,
        oauthAuthUrl = state.oauthAuthUrl,
        oauthTokenUrl = state.oauthTokenUrl,
        oauthClientId = state.oauthClientId?.takeIf { it.isNotBlank() } ?: DEFAULT_CODEX_OAUTH_CLIENT_ID,
        oauthRedirectUri = state.oauthRedirectUri,
        oauthModel = state.oauthModel,
        oauthConnected = !state.oauthAccessToken.isNullOrBlank()
    )

    fun update(request: UpdateAssistantSettingsRequest): AssistantSettingsDto {
        val current = state
        val nextBaseUrl = request.baseUrl?.trim()?.trimEnd('/') ?: current.baseUrl
        validateHttpUrl(nextBaseUrl, "URL локального сервера модели")

        val nextOAuthBase = request.oauthBaseUrl?.trim()?.trimEnd('/') ?: current.oauthBaseUrl
        validateHttpUrl(nextOAuthBase, "API Base URL для ChatGPT OAuth")

        val nextAuthUrl = request.oauthAuthUrl?.trim() ?: current.oauthAuthUrl
        validateHttpUrl(nextAuthUrl, "OAuth Authorize URL")

        val nextTokenUrl = request.oauthTokenUrl?.trim() ?: current.oauthTokenUrl
        validateHttpUrl(nextTokenUrl, "OAuth Token URL")

        val nextRedirectUri = request.oauthRedirectUri?.trim() ?: current.oauthRedirectUri
        validateHttpUrl(nextRedirectUri, "OAuth Redirect URI")

        val nextTimeout = (request.timeoutSeconds ?: current.timeoutSeconds).coerceIn(5L, 600L)
        val nextModel = (request.model?.trim()?.takeIf { it.isNotEmpty() } ?: current.model)
        val nextOAuthModel = (request.oauthModel?.trim()?.takeIf { it.isNotEmpty() } ?: current.oauthModel)
        val reqClientId = request.oauthClientId
        val nextClientId = if (reqClientId != null) {
            reqClientId.trim().ifEmpty { DEFAULT_CODEX_OAUTH_CLIENT_ID }
        } else {
            current.oauthClientId?.takeIf { it.isNotBlank() } ?: DEFAULT_CODEX_OAUTH_CLIENT_ID
        }

        val updated = current.copy(
            enabled = request.enabled ?: current.enabled,
            provider = request.provider ?: current.provider,
            baseUrl = nextBaseUrl,
            model = nextModel,
            timeoutSeconds = nextTimeout,
            oauthBaseUrl = nextOAuthBase,
            oauthAuthUrl = nextAuthUrl,
            oauthTokenUrl = nextTokenUrl,
            oauthClientId = nextClientId,
            oauthRedirectUri = nextRedirectUri,
            oauthModel = nextOAuthModel
        )
        persist(updated)
        return toDto()
    }

    fun startDeviceCodeOAuth(): AssistantDeviceCodeStartResponseDto {
        val current = state
        val clientId = current.oauthClientId?.takeIf { it.isNotBlank() } ?: DEFAULT_CODEX_OAUTH_CLIENT_ID
        val payload = buildJsonObject {
            put("client_id", clientId)
        }.toString()

        val req = HttpRequest.newBuilder()
            .uri(URI.create(DEFAULT_CODEX_DEVICE_USERCODE_URL))
            .timeout(Duration.ofSeconds(15))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(payload))
            .build()

        val resp = try {
            httpClient.send(req, HttpResponse.BodyHandlers.ofString())
        } catch (e: Exception) {
            throw ValidationException("Не удалось запросить код устройства OpenAI: ${e.message}")
        }

        if (resp.statusCode() !in 200..299) {
            val detail = resp.body().take(200).replace('\n', ' ').trim()
            throw ValidationException("OpenAI отклонил запрос кода устройства (HTTP ${resp.statusCode()}): $detail")
        }

        val root = runCatching { json.parseToJsonElement(resp.body()).jsonObject }.getOrNull()
            ?: throw ValidationException("Некорректный JSON от OpenAI при запросе кода устройства")

        val deviceAuthId = root["device_auth_id"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: throw ValidationException("Ответ OpenAI не содержит device_auth_id")
        val userCode = (root["user_code"] ?: root["usercode"])?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
            ?: throw ValidationException("Ответ OpenAI не содержит user_code")
        val intervalSeconds = root["interval"]?.jsonPrimitive?.let { prim ->
            prim.intOrNull ?: prim.content.toIntOrNull()
        }?.coerceIn(2, 30) ?: 5

        return AssistantDeviceCodeStartResponseDto(
            userCode = userCode,
            verificationUrl = DEFAULT_CODEX_DEVICE_VERIFICATION_URL,
            deviceAuthId = deviceAuthId,
            intervalSeconds = intervalSeconds
        )
    }

    fun pollDeviceCodeOAuth(deviceAuthId: String, userCode: String): AssistantDeviceCodePollResponseDto {
        val cleanAuthId = deviceAuthId.trim()
        val cleanUserCode = userCode.trim()
        if (cleanAuthId.isEmpty() || cleanUserCode.isEmpty()) {
            throw ValidationException("Не указан device_auth_id или user_code")
        }

        val current = state
        val clientId = current.oauthClientId?.takeIf { it.isNotBlank() } ?: DEFAULT_CODEX_OAUTH_CLIENT_ID
        val payload = buildJsonObject {
            put("device_auth_id", cleanAuthId)
            put("user_code", cleanUserCode)
        }.toString()

        val req = HttpRequest.newBuilder()
            .uri(URI.create(DEFAULT_CODEX_DEVICE_TOKEN_URL))
            .timeout(Duration.ofSeconds(15))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(payload))
            .build()

        val resp = try {
            httpClient.send(req, HttpResponse.BodyHandlers.ofString())
        } catch (e: Exception) {
            return AssistantDeviceCodePollResponseDto(
                status = "pending",
                message = "Временная ошибка соединения: ${e.message}"
            )
        }

        if (resp.statusCode() == 403 || resp.statusCode() == 404) {
            return AssistantDeviceCodePollResponseDto(
                status = "pending",
                message = "Ожидается подтверждение входа в браузере"
            )
        }

        if (resp.statusCode() !in 200..299) {
            val detail = resp.body().take(200).replace('\n', ' ').trim()
            return AssistantDeviceCodePollResponseDto(
                status = "error",
                message = "OpenAI вернул HTTP ${resp.statusCode()}: $detail"
            )
        }

        val root = runCatching { json.parseToJsonElement(resp.body()).jsonObject }.getOrNull()
            ?: return AssistantDeviceCodePollResponseDto(
                status = "error",
                message = "Некорректный JSON от OpenAI при проверке кода"
            )

        val authCode = root["authorization_code"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val codeVerifier = root["code_verifier"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        if (authCode == null || codeVerifier == null) {
            return AssistantDeviceCodePollResponseDto(
                status = "pending",
                message = "Ожидается завершение авторизации"
            )
        }

        val form = listOf(
            "grant_type" to "authorization_code",
            "code" to authCode,
            "redirect_uri" to DEFAULT_CODEX_DEVICE_REDIRECT_URI,
            "client_id" to clientId,
            "code_verifier" to codeVerifier
        ).joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, StandardCharsets.UTF_8)}" }

        val tokenReq = HttpRequest.newBuilder()
            .uri(URI.create(current.oauthTokenUrl))
            .timeout(Duration.ofSeconds(15))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build()

        val tokenResp = try {
            httpClient.send(tokenReq, HttpResponse.BodyHandlers.ofString())
        } catch (e: Exception) {
            return AssistantDeviceCodePollResponseDto(
                status = "error",
                message = "Не удалось обменять код на токен: ${e.message}"
            )
        }

        if (tokenResp.statusCode() !in 200..299) {
            val detail = tokenResp.body().take(200).replace('\n', ' ').trim()
            return AssistantDeviceCodePollResponseDto(
                status = "error",
                message = "OpenAI отклонил обмен токена (HTTP ${tokenResp.statusCode()}): $detail"
            )
        }

        val tokenRoot = json.parseToJsonElement(tokenResp.body()).jsonObject
        val accessToken = tokenRoot["access_token"]?.jsonPrimitive?.content
            ?: return AssistantDeviceCodePollResponseDto(
                status = "error",
                message = "Ответ OpenAI не содержит access_token"
            )
        val refreshToken = tokenRoot["refresh_token"]?.jsonPrimitive?.content

        stopCallbackServer()
        val updated = current.copy(
            oauthAccessToken = accessToken,
            oauthRefreshToken = refreshToken ?: current.oauthRefreshToken,
            provider = AssistantProviderType.CHATGPT_OAUTH
        )
        persist(updated)

        return AssistantDeviceCodePollResponseDto(
            status = "connected",
            message = "ChatGPT успешно подключён по коду устройства",
            settings = toDto()
        )
    }

    fun startOAuth(): AssistantOAuthStartResponseDto {
        val current = state
        val clientId = current.oauthClientId?.takeIf { it.isNotBlank() } ?: DEFAULT_CODEX_OAUTH_CLIENT_ID
        val redirectUri = current.oauthRedirectUri.ifBlank { DEFAULT_CODEX_OAUTH_REDIRECT_URI }

        val verifierBytes = ByteArray(32)
        secureRandom.nextBytes(verifierBytes)
        val codeVerifier = Base64.getUrlEncoder().withoutPadding().encodeToString(verifierBytes)
        val challengeBytes = MessageDigest.getInstance("SHA-256").digest(codeVerifier.toByteArray(StandardCharsets.US_ASCII))
        val codeChallenge = Base64.getUrlEncoder().withoutPadding().encodeToString(challengeBytes)

        val stateBytes = ByteArray(16)
        secureRandom.nextBytes(stateBytes)
        val oauthState = Base64.getUrlEncoder().withoutPadding().encodeToString(stateBytes)
        pkceStates[oauthState] = codeVerifier

        ensureLoopbackCallbackServer(redirectUri)

        val query = listOf(
            "response_type" to "code",
            "client_id" to clientId,
            "redirect_uri" to redirectUri,
            "scope" to "openid profile email offline_access",
            "state" to oauthState,
            "code_challenge" to codeChallenge,
            "code_challenge_method" to "S256",
            "id_token_add_organizations" to "true",
            "codex_cli_simplified_flow" to "true"
        ).joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, StandardCharsets.UTF_8)}" }

        val sep = if (current.oauthAuthUrl.contains("?")) "&" else "?"
        return AssistantOAuthStartResponseDto(
            authorizeUrl = "${current.oauthAuthUrl}$sep$query",
            state = oauthState
        )
    }

    private fun ensureLoopbackCallbackServer(redirectUri: String) {
        val uri = runCatching { URI.create(redirectUri) }.getOrNull() ?: return
        val port = if (uri.port > 0) uri.port else return
        val host = uri.host ?: return
        if (host != "localhost" && host != "127.0.0.1") return
        val path = uri.path.ifBlank { "/auth/callback" }

        stopCallbackServer()
        runCatching {
            val server = HttpServer.create(InetSocketAddress("127.0.0.1", port), 0)
            server.executor = Executors.newSingleThreadExecutor()
            server.createContext(path) { exchange ->
                val rawQuery = exchange.requestURI.rawQuery.orEmpty()
                val params = rawQuery.split("&").mapNotNull { pair ->
                    val idx = pair.indexOf('=')
                    if (idx <= 0) null
                    else URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8) to
                        URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8)
                }.toMap()
                val code = params["code"]
                val st = params["state"]
                val err = params["error"]
                val (status, html) = when {
                    !err.isNullOrBlank() -> 400 to "<h3>Ошибка авторизации ChatGPT: $err</h3>"
                    code.isNullOrBlank() -> 400 to "<h3>Код авторизации не получен</h3>"
                    else -> try {
                        exchangeOAuthCode(code, st)
                        200 to "<h3>ChatGPT OAuth успешно подключён!</h3><p>Можете закрыть эту вкладку и вернуться в ERP → Администрирование → Помощник ИИ, чтобы выбрать модель.</p>"
                    } catch (e: Exception) {
                        400 to "<h3>Ошибка обмена токена: ${e.message}</h3>"
                    }
                }
                val bytes = "<html><head><meta charset='utf-8'></head><body style='font-family:system-ui,sans-serif;padding:32px;background:#E7EDF5;color:#111821'>$html</body></html>"
                    .toByteArray(StandardCharsets.UTF_8)
                exchange.responseHeaders.add("Content-Type", "text/html; charset=utf-8")
                exchange.sendResponseHeaders(status, bytes.size.toLong())
                exchange.responseBody.use { it.write(bytes) }
                if (status == 200) {
                    Thread { runCatching { Thread.sleep(400); stopCallbackServer() } }.start()
                }
            }
            server.start()
            callbackServer = server
        }
    }

    private fun stopCallbackServer() {
        val srv = callbackServer ?: return
        callbackServer = null
        runCatching { srv.stop(0) }
    }

    fun exchangeOAuthCode(rawInput: String, oauthState: String?): AssistantSettingsDto {
        val (trimmedCode, extractedState) = extractCodeAndState(rawInput.trim(), oauthState)
        if (trimmedCode.isEmpty()) throw ValidationException("Пустой код авторизации OAuth")

        val current = state
        val clientId = current.oauthClientId?.takeIf { it.isNotBlank() } ?: DEFAULT_CODEX_OAUTH_CLIENT_ID
        val redirectUri = current.oauthRedirectUri.ifBlank { DEFAULT_CODEX_OAUTH_REDIRECT_URI }
        val verifier = extractedState?.let { pkceStates.remove(it) }

        val form = buildList {
            add("grant_type" to "authorization_code")
            add("code" to trimmedCode)
            add("client_id" to clientId)
            add("redirect_uri" to redirectUri)
            if (verifier != null) add("code_verifier" to verifier)
        }.joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, StandardCharsets.UTF_8)}" }

        val req = HttpRequest.newBuilder()
            .uri(URI.create(current.oauthTokenUrl))
            .timeout(Duration.ofSeconds(15))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(form))
            .build()

        val resp = try {
            httpClient.send(req, HttpResponse.BodyHandlers.ofString())
        } catch (e: Exception) {
            throw ValidationException("Не удалось связаться с OAuth token endpoint: ${e.message}")
        }

        if (resp.statusCode() !in 200..299) {
            throw ValidationException("OAuth-сервер отклонил обмен кода (HTTP ${resp.statusCode()})")
        }

        val root = json.parseToJsonElement(resp.body()).jsonObject
        val accessToken = root["access_token"]?.jsonPrimitive?.content
            ?: throw ValidationException("Ответ OAuth не содержит access_token")
        val refreshToken = root["refresh_token"]?.jsonPrimitive?.content

        stopCallbackServer()
        persist(
            current.copy(
                oauthAccessToken = accessToken,
                oauthRefreshToken = refreshToken ?: current.oauthRefreshToken,
                provider = AssistantProviderType.CHATGPT_OAUTH
            )
        )
        return toDto()
    }

    private fun extractCodeAndState(input: String, fallbackState: String?): Pair<String, String?> {
        if (input.startsWith("http://") || input.startsWith("https://")) {
            val uri = runCatching { URI.create(input) }.getOrNull()
            if (uri != null && !uri.rawQuery.isNullOrBlank()) {
                val params = uri.rawQuery.split("&").mapNotNull { pair ->
                    val idx = pair.indexOf('=')
                    if (idx <= 0) null
                    else URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8) to
                        URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8)
                }.toMap()
                return (params["code"] ?: input) to (params["state"] ?: fallbackState)
            }
        }
        return input to fallbackState
    }

    fun listModels(): AssistantModelsResponseDto {
        val current = state
        return if (current.provider == AssistantProviderType.CHATGPT_OAUTH) {
            var token = current.oauthAccessToken?.takeIf { it.isNotBlank() }
                ?: return AssistantModelsResponseDto(emptyList(), AssistantProviderType.CHATGPT_OAUTH)
            val base = current.oauthBaseUrl.trimEnd('/')
            val isCodexBackend = base.contains("chatgpt.com/backend-api/codex")
            val modelsUrl = if (isCodexBackend) {
                "$base/models?client_version=$DEFAULT_CODEX_CLIENT_VERSION"
            } else {
                "$base/models"
            }

            fun sendModelsRequest(bearer: String): HttpResponse<String> {
                val builder = HttpRequest.newBuilder()
                    .uri(URI.create(modelsUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer $bearer")
                    .header("Accept", "application/json")
                if (isCodexBackend) {
                    extractChatGptAccountId(bearer)?.let { builder.header("ChatGPT-Account-Id", it) }
                    builder.header("originator", "codex_cli_rs")
                }
                return httpClient.send(builder.GET().build(), HttpResponse.BodyHandlers.ofString())
            }

            var resp = try {
                sendModelsRequest(token)
            } catch (e: Exception) {
                throw ValidationException("Не удалось получить список моделей от OpenAI: ${e.message}")
            }
            if (resp.statusCode() == 401) {
                val refreshed = refreshOAuthToken()
                if (refreshed != null) {
                    token = refreshed
                    resp = try {
                        sendModelsRequest(token)
                    } catch (e: Exception) {
                        throw ValidationException("Не удалось получить список моделей от OpenAI: ${e.message}")
                    }
                }
            }
            if (resp.statusCode() !in 200..299) {
                val detail = resp.body().take(240).replace('\n', ' ').trim()
                throw ValidationException("OpenAI отклонил запрос списка моделей (HTTP ${resp.statusCode()}): $detail")
            }
            val root = json.parseToJsonElement(resp.body()).jsonObject
            val fromModels = root["models"]?.jsonArray
                ?.mapNotNull { el ->
                    val obj = el.jsonObject
                    obj["slug"]?.jsonPrimitive?.content ?: obj["id"]?.jsonPrimitive?.content
                }
                .orEmpty()
            val fromData = root["data"]?.jsonArray
                ?.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.content }
                .orEmpty()
            val models = (fromModels.ifEmpty { fromData }).distinct().sorted()
            AssistantModelsResponseDto(models, AssistantProviderType.CHATGPT_OAUTH)
        } else {
            val base = current.baseUrl.trimEnd('/')
            val openAi = runCatching {
                val req = HttpRequest.newBuilder()
                    .uri(URI.create("$base/v1/models"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build()
                val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString())
                if (resp.statusCode() !in 200..299) emptyList()
                else {
                    val root = json.parseToJsonElement(resp.body()).jsonObject
                    root["data"]?.jsonArray?.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.content }.orEmpty()
                }
            }.getOrDefault(emptyList())
            if (openAi.isNotEmpty()) {
                AssistantModelsResponseDto(openAi, AssistantProviderType.LOCAL_OLLAMA)
            } else {
                val ollama = runCatching {
                    val req = HttpRequest.newBuilder()
                        .uri(URI.create("$base/api/tags"))
                        .timeout(Duration.ofSeconds(3))
                        .GET()
                        .build()
                    val resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString())
                    if (resp.statusCode() !in 200..299) emptyList()
                    else {
                        val root = json.parseToJsonElement(resp.body()).jsonObject
                        root["models"]?.jsonArray?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content }.orEmpty()
                    }
                }.getOrDefault(emptyList())
                AssistantModelsResponseDto(ollama.ifEmpty { listOf(current.model) }, AssistantProviderType.LOCAL_OLLAMA)
            }
        }
    }

    fun disconnectOAuth(): AssistantSettingsDto {
        stopCallbackServer()
        persist(state.copy(oauthAccessToken = null, oauthRefreshToken = null))
        return toDto()
    }

    private fun validateHttpUrl(value: String, label: String) {
        val uri = runCatching { URI.create(value) }.getOrNull()
            ?: throw ValidationException("Некорректный $label: $value")
        if (uri.scheme != "http" && uri.scheme != "https") {
            throw ValidationException("$label должен начинаться с http:// или https://")
        }
        if (uri.host.isNullOrBlank()) {
            throw ValidationException("$label должен содержать хост")
        }
        if (uri.port != -1 && uri.port !in 1..65535) {
            throw ValidationException("Порт в $label должен быть от 1 до 65535")
        }
    }
}
