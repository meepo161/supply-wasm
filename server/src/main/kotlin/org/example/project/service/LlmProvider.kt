package org.example.project.service

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.example.project.config.AssistantSettings
import org.example.project.dto.AssistantStatusDto
import org.example.project.exception.ServiceUnavailableException
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

data class LlmToolDefinition(
    val name: String,
    val description: String,
    val parameters: JsonObject
)

data class LlmToolCall(
    val name: String,
    val arguments: JsonObject,
    val id: String? = null
)

data class LlmChatMessage(
    val role: String,
    val content: String,
    val toolCalls: List<LlmToolCall> = emptyList(),
    val images: List<String> = emptyList(),
    val toolCallId: String? = null
)

data class LlmChatResult(
    val content: String,
    val toolCalls: List<LlmToolCall>
)

interface LlmProvider {
    fun status(): AssistantStatusDto
    fun chat(messages: List<LlmChatMessage>, tools: List<LlmToolDefinition>): LlmChatResult
}

class OllamaLlmProvider(
    private val settingsProvider: () -> AssistantSettings
) : LlmProvider {

    constructor(settings: AssistantSettings) : this({ settings })

    private val settings: AssistantSettings
        get() = settingsProvider()

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .build()

    @Volatile
    private var lastBaseUrlChecked: String? = null
    @Volatile
    private var useOpenAiProtocol: Boolean = true

    private fun probeOpenAi(base: String): Pair<Boolean, List<String>>? {
        return try {
            val request = HttpRequest.newBuilder()
                .uri(URI.create("${base.trimEnd('/')}/v1/models"))
                .timeout(Duration.ofSeconds(3))
                .GET()
                .build()
            val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() !in 200..299) return null
            val root = json.parseToJsonElement(response.body()).jsonObject
            val data = root["data"]?.jsonArray ?: return null
            val models = data.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.content }
            true to models
        } catch (_: Exception) {
            null
        }
    }

    override fun status(): AssistantStatusDto {
        val cfg = settings
        if (!cfg.enabled) {
            return AssistantStatusDto(
                available = false,
                model = cfg.model,
                reason = "ИИ-помощник отключён в конфигурации сервера"
            )
        }
        val base = cfg.baseUrl.trimEnd('/')

        // 1. Сначала пробуем OpenAI-совместимый API (/v1/models) — Strata (Qwen4), vLLM, LM Studio.
        val openAiProbe = probeOpenAi(base)
        if (openAiProbe != null) {
            useOpenAiProtocol = true
            lastBaseUrlChecked = base
            val models = openAiProbe.second
            val hasModel = models.isEmpty() || models.any {
                it.equals(cfg.model, ignoreCase = true) || it.startsWith("${cfg.model}:", ignoreCase = true)
            }
            return if (hasModel) {
                AssistantStatusDto(available = true, model = models.firstOrNull { it.equals(cfg.model, ignoreCase = true) } ?: cfg.model)
            } else {
                AssistantStatusDto(
                    available = false,
                    model = cfg.model,
                    reason = "Модель ${cfg.model} не найдена (доступно: ${models.joinToString(", ")})"
                )
            }
        }

        // 2. Fallback на Ollama (/api/tags).
        return try {
            val request = HttpRequest.newBuilder()
                .uri(URI.create("$base/api/tags"))
                .timeout(Duration.ofSeconds(3))
                .GET()
                .build()
            val response = httpClient.send(request, HttpResponse.BodyHandlers.ofString())
            if (response.statusCode() !in 200..299) {
                return AssistantStatusDto(
                    available = false,
                    model = cfg.model,
                    reason = "Локальная модель ответила кодом ${response.statusCode()}"
                )
            }
            useOpenAiProtocol = false
            lastBaseUrlChecked = base
            val root = json.parseToJsonElement(response.body()).jsonObject
            val models = root["models"]?.jsonArray?.mapNotNull {
                it.jsonObject["name"]?.jsonPrimitive?.content
            }.orEmpty()
            val hasModel = models.any { it == cfg.model || it.startsWith("${cfg.model}:") }
            if (hasModel) {
                AssistantStatusDto(available = true, model = cfg.model)
            } else {
                AssistantStatusDto(
                    available = false,
                    model = cfg.model,
                    reason = "Модель ${cfg.model} не найдена в Ollama"
                )
            }
        } catch (e: Exception) {
            AssistantStatusDto(
                available = false,
                model = cfg.model,
                reason = "Сервер модели недоступен (${cfg.baseUrl})"
            )
        }
    }

    private fun chatOpenAi(cfg: AssistantSettings, messages: List<LlmChatMessage>, tools: List<LlmToolDefinition>): LlmChatResult {
        val payload = buildJsonObject {
            put("model", cfg.model)
            put("temperature", 0.1)
            put("messages", buildJsonArray {
                messages.forEach { msg ->
                    add(buildJsonObject {
                        put("role", msg.role)
                        if (msg.images.isNotEmpty()) {
                            put("content", buildJsonArray {
                                add(buildJsonObject {
                                    put("type", "text")
                                    put("text", msg.content)
                                })
                                msg.images.forEach { img ->
                                    add(buildJsonObject {
                                        put("type", "image_url")
                                        put("image_url", buildJsonObject {
                                            put("url", "data:image/png;base64,$img")
                                        })
                                    })
                                }
                            })
                        } else {
                            put("content", msg.content)
                        }
                        if (msg.toolCallId != null && msg.role == "tool") {
                            put("tool_call_id", msg.toolCallId)
                        }
                        if (msg.toolCalls.isNotEmpty()) {
                            put("tool_calls", buildJsonArray {
                                msg.toolCalls.forEachIndexed { idx, tc ->
                                    add(buildJsonObject {
                                        put("id", tc.id ?: "call_$idx")
                                        put("type", "function")
                                        put("function", buildJsonObject {
                                            put("name", tc.name)
                                            put("arguments", tc.arguments.toString())
                                        })
                                    })
                                }
                            })
                        }
                    })
                }
            })
            if (tools.isNotEmpty()) {
                put("tools", buildJsonArray {
                    tools.forEach { tool ->
                        add(buildJsonObject {
                            put("type", "function")
                            put("function", buildJsonObject {
                                put("name", tool.name)
                                put("description", tool.description)
                                put("parameters", tool.parameters)
                            })
                        })
                    }
                })
            }
        }

        val request = HttpRequest.newBuilder()
            .uri(URI.create("${cfg.baseUrl.trimEnd('/')}/v1/chat/completions"))
            .timeout(Duration.ofSeconds(cfg.timeoutSeconds))
            .header("Content-Type", "application/json; charset=utf-8")
            .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
            .build()

        val response = try {
            httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        } catch (e: Exception) {
            throw ServiceUnavailableException("Не удалось подключиться к локальной модели (${cfg.baseUrl})")
        }

        if (response.statusCode() !in 200..299) {
            throw ServiceUnavailableException("Ошибка локальной модели: HTTP ${response.statusCode()}")
        }

        val root = json.parseToJsonElement(response.body()).jsonObject
        val firstChoice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: throw ServiceUnavailableException("Пустой ответ от локальной модели")
        val messageObj = firstChoice["message"]?.jsonObject
            ?: throw ServiceUnavailableException("Пустое сообщение от локальной модели")
        val content = messageObj["content"]?.let { if (it is JsonPrimitive && it.isString) it.content else "" } ?: ""
        val toolCalls = parseToolCalls(messageObj["tool_calls"])
        return LlmChatResult(content = content, toolCalls = toolCalls)
    }

    override fun chat(messages: List<LlmChatMessage>, tools: List<LlmToolDefinition>): LlmChatResult {
        val cfg = settings
        if (!cfg.enabled) {
            throw ServiceUnavailableException("ИИ-помощник отключён в конфигурации сервера")
        }
        val base = cfg.baseUrl.trimEnd('/')
        if (lastBaseUrlChecked != base) {
            if (probeOpenAi(base) != null) {
                useOpenAiProtocol = true
                lastBaseUrlChecked = base
            }
        }
        if (useOpenAiProtocol) {
            return chatOpenAi(cfg, messages, tools)
        }

        val payload = buildJsonObject {
            put("model", settings.model)
            put("stream", false)
            put("think", false)
            put("options", buildJsonObject {
                put("temperature", 0.1)
                put("num_ctx", 16384)
                put("num_predict", 4096)
            })
            put("messages", buildJsonArray {
                messages.forEach { msg ->
                    add(buildJsonObject {
                        put("role", msg.role)
                        put("content", msg.content)
                        if (msg.images.isNotEmpty()) {
                            put("images", buildJsonArray {
                                msg.images.forEach { img -> add(JsonPrimitive(img)) }
                            })
                        }
                        if (msg.toolCalls.isNotEmpty()) {
                            put("tool_calls", buildJsonArray {
                                msg.toolCalls.forEach { tc ->
                                    add(buildJsonObject {
                                        put("function", buildJsonObject {
                                            put("name", tc.name)
                                            put("arguments", tc.arguments)
                                        })
                                    })
                                }
                            })
                        }
                    })
                }
            })
            if (tools.isNotEmpty()) {
                put("tools", buildJsonArray {
                    tools.forEach { tool ->
                        add(buildJsonObject {
                            put("type", "function")
                            put("function", buildJsonObject {
                                put("name", tool.name)
                                put("description", tool.description)
                                put("parameters", tool.parameters)
                            })
                        })
                    }
                })
            }
        }

        val request = HttpRequest.newBuilder()
            .uri(URI.create("${settings.baseUrl.trimEnd('/')}/api/chat"))
            .timeout(Duration.ofSeconds(settings.timeoutSeconds))
            .header("Content-Type", "application/json; charset=utf-8")
            .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
            .build()

        val response = try {
            httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        } catch (e: Exception) {
            throw ServiceUnavailableException("Не удалось подключиться к локальной модели (${settings.baseUrl})")
        }

        if (response.statusCode() !in 200..299) {
            throw ServiceUnavailableException("Ошибка локальной модели: HTTP ${response.statusCode()}")
        }

        val root = json.parseToJsonElement(response.body()).jsonObject
        val messageObj = root["message"]?.jsonObject
            ?: throw ServiceUnavailableException("Пустой ответ от локальной модели")
        val content = messageObj["content"]?.jsonPrimitive?.content ?: ""
        val toolCalls = parseToolCalls(messageObj["tool_calls"])
        return LlmChatResult(content = content, toolCalls = toolCalls)
    }

    private fun parseToolCalls(element: JsonElement?): List<LlmToolCall> {
        if (element !is JsonArray) return emptyList()
        return element.mapNotNull { item ->
            val fn = item.jsonObject["function"]?.jsonObject ?: return@mapNotNull null
            val name = fn["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val argsEl = fn["arguments"]
            val argsObj = when (argsEl) {
                is JsonObject -> argsEl
                is JsonPrimitive -> runCatching {
                    json.parseToJsonElement(argsEl.content).jsonObject
                }.getOrElse { buildJsonObject {} }
                else -> buildJsonObject {}
            }
            val callId = item.jsonObject["id"]?.let { if (it is JsonPrimitive && it.isString) it.content else null }
            LlmToolCall(name = name, arguments = argsObj, id = callId)
        }
    }
}

class OpenAiOAuthLlmProvider(
    private val settingsStore: AssistantSettingsStore
) : LlmProvider {

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    override fun status(): AssistantStatusDto {
        val dto = settingsStore.toDto()
        if (!dto.enabled) {
            return AssistantStatusDto(
                available = false,
                model = dto.oauthModel,
                reason = "ИИ-помощник отключён в настройках сервера",
                provider = org.example.project.dto.AssistantProviderType.CHATGPT_OAUTH
            )
        }
        if (dto.oauthClientId.isNullOrBlank()) {
            return AssistantStatusDto(
                available = false,
                model = dto.oauthModel,
                reason = "Не указан Client ID для ChatGPT OAuth (Администрирование → Помощник ИИ)",
                provider = org.example.project.dto.AssistantProviderType.CHATGPT_OAUTH
            )
        }
        if (!dto.oauthConnected) {
            return AssistantStatusDto(
                available = false,
                model = dto.oauthModel,
                reason = "Требуется вход через ChatGPT OAuth (Администрирование → Помощник ИИ)",
                provider = org.example.project.dto.AssistantProviderType.CHATGPT_OAUTH
            )
        }
        return AssistantStatusDto(
            available = true,
            model = dto.oauthModel,
            provider = org.example.project.dto.AssistantProviderType.CHATGPT_OAUTH
        )
    }

    override fun chat(messages: List<LlmChatMessage>, tools: List<LlmToolDefinition>): LlmChatResult {
        val dto = settingsStore.toDto()
        if (!dto.enabled) {
            throw ServiceUnavailableException("ИИ-помощник отключён в настройках сервера")
        }
        var token = settingsStore.currentOAuthToken()
            ?: throw ServiceUnavailableException("Требуется авторизация ChatGPT OAuth в разделе Администрирование → Помощник ИИ")

        val base = dto.oauthBaseUrl.trimEnd('/')
        val isCodexBackend = base.contains("chatgpt.com/backend-api/codex")

        return if (isCodexBackend) {
            chatCodexResponses(dto, token, messages, tools)
        } else {
            chatOpenAiCompletions(dto, token, messages, tools)
        }
    }

    private fun chatCodexResponses(
        dto: org.example.project.dto.AssistantSettingsDto,
        initialToken: String,
        messages: List<LlmChatMessage>,
        tools: List<LlmToolDefinition>
    ): LlmChatResult {
        val instructions = messages
            .filter { it.role == "system" && it.content.isNotBlank() }
            .joinToString("\n\n") { it.content }
            .ifBlank { "You are a helpful ERP assistant." }

        val inputArray = buildJsonArray {
            messages.filter { it.role != "system" }.forEach { msg ->
                when (msg.role) {
                    "user" -> {
                        if (msg.content.isNotBlank() || msg.images.isNotEmpty()) {
                            add(buildJsonObject {
                                put("type", "message")
                                put("role", "user")
                                put("content", buildJsonArray {
                                    if (msg.content.isNotBlank()) {
                                        add(buildJsonObject {
                                            put("type", "input_text")
                                            put("text", msg.content)
                                        })
                                    }
                                    msg.images.forEach { img ->
                                        add(buildJsonObject {
                                            put("type", "input_image")
                                            put("image_url", "data:image/png;base64,$img")
                                        })
                                    }
                                })
                            })
                        }
                    }
                    "assistant" -> {
                        if (msg.content.isNotBlank()) {
                            add(buildJsonObject {
                                put("type", "message")
                                put("role", "assistant")
                                put("content", buildJsonArray {
                                    add(buildJsonObject {
                                        put("type", "output_text")
                                        put("text", msg.content)
                                    })
                                })
                            })
                        }
                        msg.toolCalls.forEachIndexed { idx, tc ->
                            add(buildJsonObject {
                                put("type", "function_call")
                                put("call_id", tc.id ?: "call_$idx")
                                put("name", tc.name)
                                put("arguments", tc.arguments.toString())
                            })
                        }
                    }
                    "tool" -> {
                        add(buildJsonObject {
                            put("type", "function_call_output")
                            put("call_id", msg.toolCallId ?: "call_0")
                            put("output", msg.content)
                        })
                    }
                }
            }
        }

        val payload = buildJsonObject {
            put("model", dto.oauthModel)
            put("instructions", instructions)
            put("input", inputArray)
            put("stream", true)
            put("store", false)
            if (tools.isNotEmpty()) {
                put("tools", buildJsonArray {
                    tools.forEach { tool ->
                        add(buildJsonObject {
                            put("type", "function")
                            put("name", tool.name)
                            put("description", tool.description)
                            put("parameters", tool.parameters)
                        })
                    }
                })
            }
        }

        val url = "${dto.oauthBaseUrl.trimEnd('/')}/responses"
        fun send(bearer: String): HttpResponse<String> {
            val builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(dto.timeoutSeconds))
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Accept", "text/event-stream")
                .header("Authorization", "Bearer $bearer")
                .header("originator", "codex_cli_rs")
            settingsStore.currentChatGptAccountId()?.let { builder.header("ChatGPT-Account-Id", it) }
            return httpClient.send(
                builder.POST(HttpRequest.BodyPublishers.ofString(payload.toString())).build(),
                HttpResponse.BodyHandlers.ofString()
            )
        }

        var response = try {
            send(initialToken)
        } catch (e: Exception) {
            throw ServiceUnavailableException("Не удалось подключиться к Codex API (${dto.oauthBaseUrl}): ${e.message}")
        }

        if (response.statusCode() == 401) {
            val refreshed = settingsStore.refreshOAuthToken()
            if (refreshed != null) {
                response = try {
                    send(refreshed)
                } catch (e: Exception) {
                    throw ServiceUnavailableException("Не удалось подключиться к Codex API (${dto.oauthBaseUrl}): ${e.message}")
                }
            }
        }

        if (response.statusCode() !in 200..299) {
            val detail = response.body().take(300).replace('\n', ' ').trim()
            throw ServiceUnavailableException("Ошибка ChatGPT Codex API: HTTP ${response.statusCode()}${if (detail.isNotEmpty()) " — $detail" else ""}")
        }

        return parseCodexSse(response.body())
    }

    private fun parseCodexSse(body: String): LlmChatResult {
        val textDelta = StringBuilder()
        val toolCalls = mutableListOf<LlmToolCall>()
        val seenCallIds = mutableSetOf<String>()
        var completedFallbackText = ""

        val lines = body.lineSequence()
        for (rawLine in lines) {
            val line = rawLine.trim()
            if (!line.startsWith("data:")) continue
            val data = line.removePrefix("data:").trim()
            if (data.isEmpty() || data == "[DONE]") continue

            val evt = runCatching { json.parseToJsonElement(data).jsonObject }.getOrNull() ?: continue
            val type = evt["type"]?.jsonPrimitive?.content ?: continue

            when (type) {
                "response.output_text.delta" -> {
                    evt["delta"]?.let { if (it is JsonPrimitive && it.isString) textDelta.append(it.content) }
                }
                "response.output_item.done" -> {
                    val item = evt["item"]?.jsonObject ?: continue
                    if (item["type"]?.jsonPrimitive?.content == "function_call") {
                        val callId = item["call_id"]?.jsonPrimitive?.content
                            ?: item["id"]?.jsonPrimitive?.content
                            ?: "call_${toolCalls.size}"
                        val name = item["name"]?.jsonPrimitive?.content ?: continue
                        val argsStr = item["arguments"]?.jsonPrimitive?.content ?: "{}"
                        val argsObj = runCatching { json.parseToJsonElement(argsStr).jsonObject }.getOrElse { buildJsonObject {} }
                        if (seenCallIds.add(callId)) {
                            toolCalls.add(LlmToolCall(name = name, arguments = argsObj, id = callId))
                        }
                    }
                }
                "response.completed" -> {
                    val output = evt["response"]?.jsonObject?.get("output")?.jsonArray ?: continue
                    val fallbackParts = mutableListOf<String>()
                    output.forEach { el ->
                        val item = el.jsonObject
                        when (item["type"]?.jsonPrimitive?.content) {
                            "message" -> {
                                item["content"]?.jsonArray?.forEach { c ->
                                    val cObj = c.jsonObject
                                    if (cObj["type"]?.jsonPrimitive?.content == "output_text") {
                                        cObj["text"]?.let { if (it is JsonPrimitive && it.isString) fallbackParts.add(it.content) }
                                    }
                                }
                            }
                            "function_call" -> {
                                val callId = item["call_id"]?.jsonPrimitive?.content
                                    ?: item["id"]?.jsonPrimitive?.content
                                    ?: "call_${toolCalls.size}"
                                val name = item["name"]?.jsonPrimitive?.content ?: return@forEach
                                val argsStr = item["arguments"]?.jsonPrimitive?.content ?: "{}"
                                val argsObj = runCatching { json.parseToJsonElement(argsStr).jsonObject }.getOrElse { buildJsonObject {} }
                                if (seenCallIds.add(callId)) {
                                    toolCalls.add(LlmToolCall(name = name, arguments = argsObj, id = callId))
                                }
                            }
                        }
                    }
                    if (fallbackParts.isNotEmpty()) {
                        completedFallbackText = fallbackParts.joinToString("")
                    }
                }
                "response.failed", "error" -> {
                    val errMsg = evt["error"]?.jsonObject?.get("message")?.jsonPrimitive?.content
                        ?: evt["response"]?.jsonObject?.get("error")?.jsonObject?.get("message")?.jsonPrimitive?.content
                        ?: data.take(240)
                    throw ServiceUnavailableException("Ошибка ChatGPT Codex API: $errMsg")
                }
            }
        }

        val finalContent = if (textDelta.isNotEmpty()) textDelta.toString() else completedFallbackText
        return LlmChatResult(content = finalContent, toolCalls = toolCalls)
    }

    private fun chatOpenAiCompletions(
        dto: org.example.project.dto.AssistantSettingsDto,
        initialToken: String,
        messages: List<LlmChatMessage>,
        tools: List<LlmToolDefinition>
    ): LlmChatResult {
        val payload = buildJsonObject {
            put("model", dto.oauthModel)
            put("temperature", 0.1)
            put("messages", buildJsonArray {
                messages.forEach { msg ->
                    add(buildJsonObject {
                        put("role", msg.role)
                        put("content", msg.content)
                        if (msg.toolCallId != null && msg.role == "tool") {
                            put("tool_call_id", msg.toolCallId)
                        }
                        if (msg.toolCalls.isNotEmpty()) {
                            put("tool_calls", buildJsonArray {
                                msg.toolCalls.forEachIndexed { idx, tc ->
                                    add(buildJsonObject {
                                        put("id", tc.id ?: "call_$idx")
                                        put("type", "function")
                                        put("function", buildJsonObject {
                                            put("name", tc.name)
                                            put("arguments", tc.arguments.toString())
                                        })
                                    })
                                }
                            })
                        }
                    })
                }
            })
            if (tools.isNotEmpty()) {
                put("tools", buildJsonArray {
                    tools.forEach { tool ->
                        add(buildJsonObject {
                            put("type", "function")
                            put("function", buildJsonObject {
                                put("name", tool.name)
                                put("description", tool.description)
                                put("parameters", tool.parameters)
                            })
                        })
                    }
                })
            }
        }

        fun send(bearer: String): HttpResponse<String> {
            val request = HttpRequest.newBuilder()
                .uri(URI.create("${dto.oauthBaseUrl.trimEnd('/')}/chat/completions"))
                .timeout(Duration.ofSeconds(dto.timeoutSeconds))
                .header("Content-Type", "application/json; charset=utf-8")
                .header("Authorization", "Bearer $bearer")
                .POST(HttpRequest.BodyPublishers.ofString(payload.toString()))
                .build()
            return httpClient.send(request, HttpResponse.BodyHandlers.ofString())
        }

        var response = try {
            send(initialToken)
        } catch (e: Exception) {
            throw ServiceUnavailableException("Не удалось подключиться к API ChatGPT OAuth (${dto.oauthBaseUrl})")
        }

        if (response.statusCode() == 401) {
            val refreshed = settingsStore.refreshOAuthToken()
            if (refreshed != null) {
                response = try {
                    send(refreshed)
                } catch (e: Exception) {
                    throw ServiceUnavailableException("Не удалось подключиться к API ChatGPT OAuth (${dto.oauthBaseUrl})")
                }
            }
        }

        if (response.statusCode() !in 200..299) {
            val detail = response.body().take(300).replace('\n', ' ').trim()
            throw ServiceUnavailableException("Ошибка ChatGPT OAuth API: HTTP ${response.statusCode()}${if (detail.isNotEmpty()) " — $detail" else ""}")
        }

        val root = json.parseToJsonElement(response.body()).jsonObject
        val firstChoice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
            ?: throw ServiceUnavailableException("Пустой ответ от ChatGPT OAuth API")
        val messageObj = firstChoice["message"]?.jsonObject
            ?: throw ServiceUnavailableException("Пустое сообщение в ответе ChatGPT OAuth API")
        val content = messageObj["content"]?.let { if (it is JsonPrimitive && it.isString) it.content else "" } ?: ""
        val toolCalls = parseToolCalls(messageObj["tool_calls"])
        return LlmChatResult(content = content, toolCalls = toolCalls)
    }

    private fun parseToolCalls(element: JsonElement?): List<LlmToolCall> {
        if (element !is JsonArray) return emptyList()
        return element.mapNotNull { item ->
            val fn = item.jsonObject["function"]?.jsonObject ?: return@mapNotNull null
            val name = fn["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val argsEl = fn["arguments"]
            val argsObj = when (argsEl) {
                is JsonObject -> argsEl
                is JsonPrimitive -> runCatching {
                    json.parseToJsonElement(argsEl.content).jsonObject
                }.getOrElse { buildJsonObject {} }
                else -> buildJsonObject {}
            }
            val callId = item.jsonObject["id"]?.let { if (it is JsonPrimitive && it.isString) it.content else null }
            LlmToolCall(name = name, arguments = argsObj, id = callId)
        }
    }
}

class RoutingLlmProvider(
    private val settingsStore: AssistantSettingsStore,
    private val localProvider: OllamaLlmProvider,
    private val oauthProvider: OpenAiOAuthLlmProvider
) : LlmProvider {
    private fun active(): LlmProvider = when (settingsStore.currentProvider()) {
        org.example.project.dto.AssistantProviderType.LOCAL_OLLAMA -> localProvider
        org.example.project.dto.AssistantProviderType.CHATGPT_OAUTH -> oauthProvider
    }

    override fun status(): AssistantStatusDto = active().status()
    override fun chat(messages: List<LlmChatMessage>, tools: List<LlmToolDefinition>): LlmChatResult =
        active().chat(messages, tools)
}
