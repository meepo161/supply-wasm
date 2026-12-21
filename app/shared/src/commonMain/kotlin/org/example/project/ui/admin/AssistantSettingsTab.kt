package org.example.project.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.example.project.data.ApiResult
import org.example.project.data.AssistantRepository
import org.example.project.dto.ApiError
import org.example.project.dto.AssistantDeviceCodePollRequestDto
import org.example.project.dto.AssistantDeviceCodeStartResponseDto
import org.example.project.dto.AssistantOAuthExchangeRequestDto
import org.example.project.dto.AssistantProviderType
import org.example.project.dto.AssistantSettingsDto
import org.example.project.dto.AssistantStatusDto
import org.example.project.dto.UpdateAssistantSettingsRequest
import org.example.project.ui.projects.ErrorMessageCard
import org.example.project.ui.theme.Brand
import org.example.project.ui.theme.Button
import org.example.project.ui.theme.ErpFilterChip
import org.example.project.ui.theme.ErpTextField
import org.example.project.ui.theme.GlassCard
import org.example.project.ui.theme.OutlinedButton
import org.example.project.ui.theme.PillBadge
import org.example.project.ui.theme.SelectableText as Text
import org.example.project.ui.theme.TextButton
import org.koin.compose.koinInject

private fun extractPort(url: String): String {
    val withoutScheme = url.substringAfter("://", url)
    val hostPort = withoutScheme.substringBefore("/")
    return if (":" in hostPort) hostPort.substringAfterLast(":") else ""
}

private fun replacePort(url: String, newPort: String): String {
    val cleanPort = newPort.filter { it.isDigit() }
    val scheme = if ("://" in url) url.substringBefore("://") + "://" else "http://"
    val rest = if ("://" in url) url.substringAfter("://") else url
    val hostPort = rest.substringBefore("/")
    val path = if ("/" in rest) "/" + rest.substringAfter("/") else ""
    val host = hostPort.substringBefore(":")
    if (host.isBlank()) return url
    return if (cleanPort.isEmpty()) "$scheme$host$path" else "$scheme$host:$cleanPort$path"
}

@Composable
fun AssistantSettingsTab(
    repository: AssistantRepository = koinInject()
) {
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<ApiError?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var statusResult by remember { mutableStateOf<AssistantStatusDto?>(null) }
    var availableModels by remember { mutableStateOf<List<String>>(emptyList()) }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var showAdvancedOAuth by remember { mutableStateOf(false) }

    var enabled by remember { mutableStateOf(true) }
    var provider by remember { mutableStateOf(AssistantProviderType.LOCAL_OLLAMA) }
    var baseUrl by remember { mutableStateOf("http://127.0.0.1:18080") }
    var port by remember { mutableStateOf("18080") }
    var model by remember { mutableStateOf("qwen4-35b-a3b-ud-iq4_xs") }
    var timeoutSeconds by remember { mutableStateOf("120") }

    var oauthClientId by remember { mutableStateOf("app_EMoamEEZ73f0CkXaXp7hrann") }
    var oauthModel by remember { mutableStateOf("gpt-5.1-codex-mini") }
    var oauthRedirectUri by remember { mutableStateOf("http://localhost:1455/auth/callback") }
    var oauthBaseUrl by remember { mutableStateOf("https://chatgpt.com/backend-api/codex") }
    var oauthAuthUrl by remember { mutableStateOf("https://auth.openai.com/oauth/authorize") }
    var oauthTokenUrl by remember { mutableStateOf("https://auth.openai.com/oauth/token") }
    var oauthConnected by remember { mutableStateOf(false) }

    var authorizeUrl by remember { mutableStateOf<String?>(null) }
    var oauthState by remember { mutableStateOf<String?>(null) }
    var oauthCode by remember { mutableStateOf("") }
    var deviceAuth by remember { mutableStateOf<AssistantDeviceCodeStartResponseDto?>(null) }
    var deviceStatusText by remember { mutableStateOf<String?>(null) }

    fun applyDto(dto: AssistantSettingsDto) {
        enabled = dto.enabled
        provider = dto.provider
        baseUrl = dto.baseUrl
        port = extractPort(dto.baseUrl)
        model = dto.model
        timeoutSeconds = dto.timeoutSeconds.toString()
        oauthClientId = dto.oauthClientId.orEmpty()
        oauthModel = dto.oauthModel
        oauthRedirectUri = dto.oauthRedirectUri
        oauthBaseUrl = dto.oauthBaseUrl
        oauthAuthUrl = dto.oauthAuthUrl
        oauthTokenUrl = dto.oauthTokenUrl
        oauthConnected = dto.oauthConnected
    }

    suspend fun refreshModels(showError: Boolean = false) {
        when (val res = repository.listModels()) {
            is ApiResult.Success -> availableModels = res.data.models
            is ApiResult.Error -> if (showError) error = res.error
        }
    }

    LaunchedEffect(Unit) {
        isLoading = true
        when (val res = repository.getSettings()) {
            is ApiResult.Success -> applyDto(res.data)
            is ApiResult.Error -> error = res.error
        }
        when (val st = repository.status()) {
            is ApiResult.Success -> statusResult = st.data
            is ApiResult.Error -> Unit
        }
        refreshModels()
        isLoading = false
    }

    // Автоматически опрашиваем OpenAI о подтверждении кода устройства (Device Code Flow, как в Hermes Agent).
    LaunchedEffect(deviceAuth, oauthConnected) {
        val currentDevice = deviceAuth
        if (currentDevice != null && !oauthConnected) {
            val delayMs = (currentDevice.intervalSeconds.coerceIn(2, 30)) * 1000L
            repeat(120) {
                delay(delayMs)
                val poll = repository.pollDeviceCodeOAuth(
                    AssistantDeviceCodePollRequestDto(
                        deviceAuthId = currentDevice.deviceAuthId,
                        userCode = currentDevice.userCode
                    )
                )
                when (poll) {
                    is ApiResult.Success -> when (poll.data.status) {
                        "connected" -> {
                            poll.data.settings?.let { applyDto(it) }
                            deviceAuth = null
                            deviceStatusText = null
                            successMessage = "ChatGPT подключён по коду устройства! Выберите модель из списка ниже."
                            refreshModels(showError = true)
                            when (val st = repository.status()) {
                                is ApiResult.Success -> statusResult = st.data
                                is ApiResult.Error -> Unit
                            }
                            return@LaunchedEffect
                        }
                        "error" -> {
                            error = ApiError("OAUTH_DEVICE_ERROR", poll.data.message ?: "Ошибка авторизации по коду устройства")
                            deviceAuth = null
                            deviceStatusText = null
                            return@LaunchedEffect
                        }
                        else -> deviceStatusText = poll.data.message ?: "Ожидается подтверждение входа в браузере…"
                    }
                    is ApiResult.Error -> {
                        error = poll.error
                        deviceAuth = null
                        deviceStatusText = null
                        return@LaunchedEffect
                    }
                }
            }
            deviceStatusText = "Время ожидания кода истекло. Запросите новый код устройства."
            deviceAuth = null
        }
    }

    // Автоматически подхватываем завершение OAuth в браузере через loopback localhost:1455.
    LaunchedEffect(authorizeUrl, oauthConnected) {
        if (authorizeUrl != null && !oauthConnected) {
            repeat(60) {
                delay(2000)
                val res = repository.getSettings()
                if (res is ApiResult.Success && res.data.oauthConnected) {
                    applyDto(res.data)
                    authorizeUrl = null
                    oauthCode = ""
                    successMessage = "ChatGPT OAuth подключён! Выберите модель из списка ниже."
                    refreshModels()
                    when (val st = repository.status()) {
                        is ApiResult.Success -> statusResult = st.data
                        is ApiResult.Error -> Unit
                    }
                    return@LaunchedEffect
                }
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (isLoading || isSaving) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
        error?.let { ErrorMessageCard(error = it) }
        successMessage?.let { msg ->
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                Text(msg, style = MaterialTheme.typography.bodyMedium, color = Brand.Mint)
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 16.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Провайдер ИИ-помощника", style = MaterialTheme.typography.titleMedium)
                    statusResult?.let { st ->
                        PillBadge(
                            text = if (st.available) "Онлайн · ${st.model}" else "Оффлайн · ${st.reason ?: st.model}",
                            accent = if (st.available) Brand.Mint else Brand.Amber
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ErpFilterChip(
                        selected = provider == AssistantProviderType.LOCAL_OLLAMA,
                        onClick = { provider = AssistantProviderType.LOCAL_OLLAMA },
                        label = { Text("Локальный (API / Ollama)") }
                    )
                    ErpFilterChip(
                        selected = provider == AssistantProviderType.CHATGPT_OAUTH,
                        onClick = { provider = AssistantProviderType.CHATGPT_OAUTH },
                        label = { Text("ChatGPT (OAuth)") }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = enabled, onCheckedChange = { enabled = it })
                        Text("Помощник включён", style = MaterialTheme.typography.bodyMedium)
                    }
                    ErpTextField(
                        value = timeoutSeconds,
                        onValueChange = { timeoutSeconds = it.filter { c -> c.isDigit() } },
                        label = "Таймаут (сек)",
                        modifier = Modifier.weight(0.4f)
                    )
                }

                HorizontalDivider()

                if (provider == AssistantProviderType.LOCAL_OLLAMA) {
                    Text("Локальный сервер модели (Strata / OpenAI API / Ollama)", style = MaterialTheme.typography.titleSmall)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ErpTextField(
                            value = baseUrl,
                            onValueChange = { next ->
                                baseUrl = next
                                port = extractPort(next)
                            },
                            label = "URL сервера модели",
                            placeholder = "http://127.0.0.1:18080",
                            modifier = Modifier.weight(0.7f)
                        )
                        ErpTextField(
                            value = port,
                            onValueChange = { next ->
                                val digits = next.filter { it.isDigit() }
                                port = digits
                                baseUrl = replacePort(baseUrl, digits)
                            },
                            label = "Порт",
                            placeholder = "18080",
                            modifier = Modifier.weight(0.3f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            OutlinedButton(
                                onClick = { modelMenuExpanded = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Модель: $model ▾")
                            }
                            DropdownMenu(
                                expanded = modelMenuExpanded,
                                onDismissRequest = { modelMenuExpanded = false }
                            ) {
                                (availableModels + model).distinct().forEach { m ->
                                    DropdownMenuItem(
                                        text = { Text(m) },
                                        onClick = {
                                            model = m
                                            modelMenuExpanded = false
                                        }
                                    )
                                }
                            }
                        }
                        TextButton(onClick = { scope.launch { refreshModels() } }) {
                            Text("Обновить список")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Авторизация ChatGPT (как в OpenClaw / Hermes)", style = MaterialTheme.typography.titleSmall)
                        PillBadge(
                            text = if (oauthConnected) "Подключено" else "Не подключено",
                            accent = if (oauthConnected) Brand.Mint else Brand.Slate
                        )
                    }

                    Text(
                        text = if (oauthConnected) {
                            "Аккаунт подключён. Выберите модель из списка ниже (загружается напрямую от OpenAI) и нажмите «Сохранить настройки»."
                        } else {
                            "Нажмите «Войти по коду устройства» — появится одноразовый код для ввода на auth.openai.com/codex/device (как в Codex / Hermes Agent)."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = {
                                scope.launch {
                                    error = null
                                    successMessage = null
                                    authorizeUrl = null
                                    isSaving = true
                                    when (val res = repository.startDeviceCodeOAuth()) {
                                        is ApiResult.Success -> {
                                            deviceAuth = res.data
                                            deviceStatusText = "Ожидается подтверждение входа в браузере…"
                                        }
                                        is ApiResult.Error -> error = res.error
                                    }
                                    isSaving = false
                                }
                            },
                            enabled = !isSaving
                        ) { Text(if (oauthConnected) "Переподключить по коду устройства" else "Войти по коду устройства") }

                        if (oauthConnected) {
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        error = null
                                        successMessage = null
                                        isSaving = true
                                        when (val res = repository.disconnectOAuth()) {
                                            is ApiResult.Success -> {
                                                applyDto(res.data)
                                                availableModels = emptyList()
                                                successMessage = "ChatGPT OAuth отключён"
                                            }
                                            is ApiResult.Error -> error = res.error
                                        }
                                        isSaving = false
                                    }
                                },
                                enabled = !isSaving
                            ) { Text("Отключить", color = MaterialTheme.colorScheme.error) }
                        }
                    }

                    deviceAuth?.let { dc ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 12.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Вход по коду устройства OpenAI", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "1. Откройте страницу подтверждения в браузере:\n${dc.verificationUrl}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    text = "2. Введите одноразовый код:  ${dc.userCode}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = deviceStatusText ?: "Ожидается подтверждение входа в браузере…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Будьте осторожны: злоумышленники могут выманить такой код с помощью фишинга. Никому его не сообщайте.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Brand.Amber
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { runCatching { uriHandler.openUri(dc.verificationUrl) } }) {
                                        Text("Открыть auth.openai.com")
                                    }
                                    TextButton(onClick = {
                                        deviceAuth = null
                                        deviceStatusText = null
                                    }) {
                                        Text("Отмена")
                                    }
                                }
                            }
                        }
                    }

                    if (oauthConnected) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                OutlinedButton(
                                    onClick = { modelMenuExpanded = true },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Модель: $oauthModel ▾")
                                }
                                DropdownMenu(
                                    expanded = modelMenuExpanded,
                                    onDismissRequest = { modelMenuExpanded = false }
                                ) {
                                    (availableModels + oauthModel).distinct().forEach { m ->
                                        DropdownMenuItem(
                                            text = { Text(m) },
                                            onClick = {
                                                oauthModel = m
                                                modelMenuExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            TextButton(onClick = { scope.launch { error = null; refreshModels(showError = true) } }) {
                                Text("Обновить модели")
                            }
                        }
                    }

                    authorizeUrl?.let { url ->
                        Text(
                            text = "Ожидаю завершения входа в браузере…\nЕсли окно не открылось автоматически: $url",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ErpTextField(
                                value = oauthCode,
                                onValueChange = { oauthCode = it },
                                label = "Вставьте полный redirect URL или код (если нужно вручную)",
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedButton(
                                onClick = {
                                    scope.launch {
                                        error = null
                                        isSaving = true
                                        when (val res = repository.exchangeOAuthCode(
                                            AssistantOAuthExchangeRequestDto(oauthCode, oauthState)
                                        )) {
                                            is ApiResult.Success -> {
                                                applyDto(res.data)
                                                oauthCode = ""
                                                authorizeUrl = null
                                                successMessage = "ChatGPT OAuth подключён! Выберите модель из списка."
                                                refreshModels()
                                            }
                                            is ApiResult.Error -> error = res.error
                                        }
                                        isSaving = false
                                    }
                                },
                                enabled = oauthCode.isNotBlank() && !isSaving
                            ) { Text("Подтвердить") }
                        }
                    }

                    TextButton(onClick = { showAdvancedOAuth = !showAdvancedOAuth }) {
                        Text(if (showAdvancedOAuth) "Скрыть дополнительные настройки OAuth ▲" else "Дополнительные настройки OAuth ▼")
                    }
                    if (showAdvancedOAuth) {
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    error = null
                                    successMessage = null
                                    deviceAuth = null
                                    isSaving = true
                                    when (val res = repository.startOAuth()) {
                                        is ApiResult.Success -> {
                                            authorizeUrl = res.data.authorizeUrl
                                            oauthState = res.data.state
                                            runCatching { uriHandler.openUri(res.data.authorizeUrl) }
                                        }
                                        is ApiResult.Error -> error = res.error
                                    }
                                    isSaving = false
                                }
                            },
                            enabled = !isSaving
                        ) { Text("Альтернатива: войти через браузер (PKCE localhost:1455)") }
                        ErpTextField(
                            value = oauthClientId,
                            onValueChange = { oauthClientId = it },
                            label = "OAuth Client ID",
                            modifier = Modifier.fillMaxWidth()
                        )
                        ErpTextField(
                            value = oauthRedirectUri,
                            onValueChange = { oauthRedirectUri = it },
                            label = "Redirect URI",
                            modifier = Modifier.fillMaxWidth()
                        )
                        ErpTextField(
                            value = oauthBaseUrl,
                            onValueChange = { oauthBaseUrl = it },
                            label = "API Base URL",
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ErpTextField(
                                value = oauthAuthUrl,
                                onValueChange = { oauthAuthUrl = it },
                                label = "OAuth Authorize URL",
                                modifier = Modifier.weight(1f)
                            )
                            ErpTextField(
                                value = oauthTokenUrl,
                                onValueChange = { oauthTokenUrl = it },
                                label = "OAuth Token URL",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                HorizontalDivider()

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            scope.launch {
                                error = null
                                successMessage = null
                                isSaving = true
                                val req = UpdateAssistantSettingsRequest(
                                    enabled = enabled,
                                    provider = provider,
                                    baseUrl = baseUrl.trim(),
                                    model = model.trim(),
                                    timeoutSeconds = timeoutSeconds.toLongOrNull() ?: 120L,
                                    oauthBaseUrl = oauthBaseUrl.trim(),
                                    oauthAuthUrl = oauthAuthUrl.trim(),
                                    oauthTokenUrl = oauthTokenUrl.trim(),
                                    oauthClientId = oauthClientId.trim(),
                                    oauthRedirectUri = oauthRedirectUri.trim(),
                                    oauthModel = oauthModel.trim()
                                )
                                when (val res = repository.updateSettings(req)) {
                                    is ApiResult.Success -> {
                                        applyDto(res.data)
                                        successMessage = "Настройки ИИ-помощника сохранены"
                                        refreshModels()
                                        when (val st = repository.status()) {
                                            is ApiResult.Success -> statusResult = st.data
                                            is ApiResult.Error -> Unit
                                        }
                                    }
                                    is ApiResult.Error -> error = res.error
                                }
                                isSaving = false
                            }
                        },
                        enabled = !isSaving
                    ) { Text("Сохранить настройки") }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                error = null
                                isSaving = true
                                refreshModels()
                                when (val st = repository.status()) {
                                    is ApiResult.Success -> statusResult = st.data
                                    is ApiResult.Error -> error = st.error
                                }
                                isSaving = false
                            }
                        },
                        enabled = !isSaving
                    ) { Text("Проверить связь") }
                }
            }
        }
    }
}
