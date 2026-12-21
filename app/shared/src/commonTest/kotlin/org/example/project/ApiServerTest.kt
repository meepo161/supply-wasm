package org.example.project

import org.example.project.data.apiHostForBrowserHostname
import kotlin.test.Test
import kotlin.test.assertEquals

class ApiServerTest {
    @Test
    fun `secure deployment keeps browser origin for HTTP and sockets`() {
        val endpoint = org.example.project.data.browserApiEndpoint("https:", "erp.example.org", "")
        assertEquals("https://erp.example.org", endpoint.baseUrl)
        assertEquals("wss://erp.example.org", endpoint.socketUrl)
        assertEquals(443, endpoint.port)
        assertEquals("https://erp.example.org:8443", org.example.project.data.browserApiEndpoint("https:", "erp.example.org", "8443").baseUrl)
    }

    @Test
    fun `development keeps both local server pairs`() {
        assertEquals("http://localhost:8080", org.example.project.data.browserApiEndpoint("http:", "localhost", "8081").baseUrl)
        assertEquals("ws://localhost:8090", org.example.project.data.browserApiEndpoint("http:", "localhost", "8091").socketUrl)
    }

    @Test
    fun `uses the host that served the browser client`() {
        assertEquals("192.168.1.200", apiHostForBrowserHostname("192.168.1.200"))
    }

    @Test
    fun `falls back to localhost when browser hostname is absent`() {
        assertEquals("localhost", apiHostForBrowserHostname(""))
    }
}
