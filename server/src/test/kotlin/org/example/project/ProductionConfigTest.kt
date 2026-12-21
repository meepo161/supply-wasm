package org.example.project

import io.ktor.server.config.MapApplicationConfig
import org.example.project.config.AppConfig
import org.junit.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ProductionConfigTest {
    private fun load(secure: String, origin: String, password: String = "not-default") =
        AppConfig.load(MapApplicationConfig(
            "security.production" to "true", "security.cookieSecure" to secure,
            "security.allowedOrigins" to origin, "database.password" to password
        ))

    @Test
    fun `production requires secure session cookies and explicit HTTPS origins`() {
        val origin = "https://erp.example.org"
        assertTrue(load("true", origin).cookieSecure)
        assertFailsWith<IllegalArgumentException> { load("false", origin) }
        assertFailsWith<IllegalArgumentException> { load("true", origin, "erp") }
        for (invalid in listOf("", "*", "http://erp.example.org", "$origin/path", "$origin,http://localhost", "https://u@erp.example.org")) {
            assertFailsWith<IllegalArgumentException>(invalid) { load("true", invalid) }
        }
    }
}
