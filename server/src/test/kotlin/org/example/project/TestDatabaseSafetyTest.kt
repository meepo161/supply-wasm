package org.example.project

import org.junit.Test
import kotlin.test.assertFailsWith

class TestDatabaseSafetyTest {
    @Test
    fun `only dedicated local test databases may be reset`() {
        validateTestDatabase("erp_test", "5434")
        validateTestDatabase("erp_test_qa", "55439")
        for (name in listOf("erp", "postgres", "erp_testing", "erp_test;", "erp_test_" + "x".repeat(55))) {
            assertFailsWith<IllegalArgumentException>(name) { validateTestDatabase(name, "5434") }
        }
        for (port in listOf("0", "65536", "5434/erp", "5434?")) {
            assertFailsWith<IllegalArgumentException>(port) { validateTestDatabase("erp_test", port) }
        }
    }
}
