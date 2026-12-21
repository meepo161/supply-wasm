package org.example.project.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.js.Js
import kotlinx.browser.window
import kotlin.js.ExperimentalWasmJsInterop

internal actual fun resolveApiEndpoint(): ApiEndpoint = with(window.location) {
    browserApiEndpoint(protocol, hostname, port)
}

@OptIn(ExperimentalWasmJsInterop::class)
actual fun createAuthHttpClient(): HttpClient = HttpClient(Js) {
    configureBaseClient()
    engine {
        configureRequest {
            credentials = "include".toJsString()
        }
    }
}
