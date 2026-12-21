package org.example.project.route

import io.ktor.http.*
import io.ktor.server.application.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import org.example.project.dto.ApiResponse
import org.example.project.dto.AssistantChatRequestDto
import org.example.project.dto.AssistantConfirmDraftRequestDto
import org.example.project.exception.ValidationException
import org.example.project.plugins.RequireAuthPlugin
import org.example.project.plugins.currentUser
import org.example.project.service.AssistantService

fun Route.assistantRoutes(assistantService: AssistantService) {
    route("/api/assistant") {
        // Публичный callback для завершения OAuth Authorization Code Flow в браузере.
        get("/oauth/callback") {
            val code = call.request.queryParameters["code"]
            val state = call.request.queryParameters["state"]
            val err = call.request.queryParameters["error"]
            if (!err.isNullOrBlank()) {
                call.respondText(
                    "<html><body style='font-family:sans-serif;padding:24px'><h3>Ошибка OAuth</h3><p>${err.escapeHtml()}</p></body></html>",
                    ContentType.Text.Html,
                    HttpStatusCode.BadRequest
                )
                return@get
            }
            if (code.isNullOrBlank()) {
                call.respondText(
                    "<html><body style='font-family:sans-serif;padding:24px'><h3>Отсутствует код авторизации</h3></body></html>",
                    ContentType.Text.Html,
                    HttpStatusCode.BadRequest
                )
                return@get
            }
            try {
                assistantService.exchangeOAuthCode(code, state, currentUser = null)
                call.respondText(
                    "<html><body style='font-family:sans-serif;padding:24px'><h3>ChatGPT OAuth подключён</h3><p>Вы можете закрыть эту вкладку и вернуться в ERP → Администрирование → Помощник ИИ.</p></body></html>",
                    ContentType.Text.Html,
                    HttpStatusCode.OK
                )
            } catch (e: Exception) {
                call.respondText(
                    "<html><body style='font-family:sans-serif;padding:24px'><h3>Ошибка обмена токена</h3><p>${(e.message ?: "Неизвестная ошибка").escapeHtml()}</p></body></html>",
                    ContentType.Text.Html,
                    HttpStatusCode.BadRequest
                )
            }
        }

        route("") {
            install(RequireAuthPlugin) {}

            get("/status") {
                call.respond(HttpStatusCode.OK, ApiResponse.success(assistantService.status()))
            }

            get("/models") {
                call.respond(HttpStatusCode.OK, ApiResponse.success(assistantService.listModels(call.currentUser())))
            }

            get("/settings") {
                call.respond(HttpStatusCode.OK, ApiResponse.success(assistantService.getSettings(call.currentUser())))
            }

            put("/settings") {
                val request = call.receive<org.example.project.dto.UpdateAssistantSettingsRequest>()
                call.respond(HttpStatusCode.OK, ApiResponse.success(assistantService.updateSettings(request, call.currentUser())))
            }

            post("/oauth/device/start") {
                call.respond(HttpStatusCode.OK, ApiResponse.success(assistantService.startDeviceCodeOAuth(call.currentUser())))
            }

            post("/oauth/device/poll") {
                val request = call.receive<org.example.project.dto.AssistantDeviceCodePollRequestDto>()
                call.respond(
                    HttpStatusCode.OK,
                    ApiResponse.success(assistantService.pollDeviceCodeOAuth(request.deviceAuthId, request.userCode, call.currentUser()))
                )
            }

            post("/oauth/start") {
                call.respond(HttpStatusCode.OK, ApiResponse.success(assistantService.startOAuth(call.currentUser())))
            }

            post("/oauth/exchange") {
                val request = call.receive<org.example.project.dto.AssistantOAuthExchangeRequestDto>()
                call.respond(
                    HttpStatusCode.OK,
                    ApiResponse.success(assistantService.exchangeOAuthCode(request.code, request.state, call.currentUser()))
                )
            }

            post("/oauth/disconnect") {
                call.respond(HttpStatusCode.OK, ApiResponse.success(assistantService.disconnectOAuth(call.currentUser())))
            }

            get("/conversations") {
                call.respond(HttpStatusCode.OK, ApiResponse.success(assistantService.listConversations(call.currentUser())))
            }

            get("/conversations/{id}") {
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw ValidationException("Invalid conversation id")
                call.respond(HttpStatusCode.OK, ApiResponse.success(assistantService.getConversation(id, call.currentUser())))
            }

            delete("/conversations/{id}") {
                val id = call.parameters["id"]?.toLongOrNull()
                    ?: throw ValidationException("Invalid conversation id")
                assistantService.deleteConversation(id, call.currentUser())
                call.respond(HttpStatusCode.OK, ApiResponse.success(Unit))
            }

            post("/chat") {
                val request = call.receive<AssistantChatRequestDto>()
                val response = assistantService.chat(request, call.currentUser())
                call.respond(HttpStatusCode.OK, ApiResponse.success(response))
            }

            post("/confirm-draft") {
                val request = call.receive<AssistantConfirmDraftRequestDto>()
                val response = assistantService.confirmDraft(request, call.currentUser())
                call.respond(HttpStatusCode.OK, ApiResponse.success(response))
            }
        }
    }
}

private fun String.escapeHtml(): String = buildString(length) {
    for (ch in this@escapeHtml) {
        when (ch) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&#39;")
            else -> append(ch)
        }
    }
}
