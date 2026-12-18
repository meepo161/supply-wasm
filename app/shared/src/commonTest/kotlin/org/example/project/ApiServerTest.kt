package org.example.project

import org.example.project.data.apiHostForBrowserHostname
import kotlin.test.Test
import kotlin.test.assertEquals

class ApiServerTest {
    @Test
    fun `uses the host that served the browser client`() {
        assertEquals("192.168.1.200", apiHostForBrowserHostname("192.168.1.200"))
    }

    @Test
    fun `falls back to localhost when browser hostname is absent`() {
        assertEquals("localhost", apiHostForBrowserHostname(""))
    }
}
