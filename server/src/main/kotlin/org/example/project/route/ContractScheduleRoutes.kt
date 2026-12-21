package org.example.project.route

import io.ktor.http.HttpStatusCode
import io.ktor.server.request.receive
import io.ktor.server.response.respond
import io.ktor.server.routing.*
import org.example.project.dto.*
import org.example.project.exception.ValidationException
import org.example.project.plugins.RequireAuthPlugin
import org.example.project.plugins.currentUser
import org.example.project.service.ContractScheduleService

fun Route.contractScheduleRoutes(service: ContractScheduleService) {
    route("/api/project-schedules") {
        install(RequireAuthPlugin) {}
        get {
            call.respond(ApiResponse.success(service.list(call.currentUser())))
        }
        get("/{id}") {
            call.respond(ApiResponse.success(service.get(call.longParamOrThrow("id"), call.currentUser())))
        }
        post("/{id}") {
            val request = call.receive<ContractSettings>()
            val saved = service.save(call.longParamOrThrow("id"), request, call.currentUser())
            val code = if (request.version == null) HttpStatusCode.Created else HttpStatusCode.OK
            call.respond(code, ApiResponse.success(saved))
        }
        post("/{id}/points/{position}") {
            val position = call.parameters["position"]?.toIntOrNull() ?: throw ValidationException("Неверный этап")
            call.respond(ApiResponse.success(service.command(call.longParamOrThrow("id"), position,
                call.receive<ContractCommand>(), call.currentUser())))
        }
    }
}
