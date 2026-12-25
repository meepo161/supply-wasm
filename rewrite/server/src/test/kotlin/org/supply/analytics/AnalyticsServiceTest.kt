package org.supply.analytics

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.supply.analytics.internal.AnalyticsService

class AnalyticsServiceTest {

    @Test
    fun `csvCell neutralizes OWASP formula injection prefixes and escapes quotes`() {
        assertEquals("", AnalyticsService.csvCell(null))
        assertEquals("\"'=SUM(A1:A2)\"", AnalyticsService.csvCell("=SUM(A1:A2)"))
        assertEquals("\"'+1+2\"", AnalyticsService.csvCell("+1+2"))
        assertEquals("\"'-cmd\"", AnalyticsService.csvCell("-cmd"))
        assertEquals("\"'@eval\"", AnalyticsService.csvCell("@eval"))
        assertEquals("\"'\ttab\"", AnalyticsService.csvCell("\ttab"))
        assertEquals("\"'\rcr\"", AnalyticsService.csvCell("\rcr"))
        assertEquals("\"Болт \"\"М8\"\"\"", AnalyticsService.csvCell("Болт \"М8\""))
    }

    @Test
    fun `escapeHtml prevents XSS in printable forms`() {
        val raw = "<script>alert(\"x\")</script>'&test"
        val escaped = AnalyticsService.escapeHtml(raw)
        assertFalse(escaped.contains("<script>"))
        assertEquals("&lt;script&gt;alert(&quot;x&quot;)&lt;/script&gt;&#39;&amp;test", escaped)
    }

    @Test
    fun `escapeLike escapes SQL wildcard characters`() {
        assertEquals("100\\%\\_test\\\\path", AnalyticsService.escapeLike("100%_test\\path"))
    }

    @Test
    fun `detectDelimiter detects semicolon tab and comma`() {
        assertEquals(';', AnalyticsService.detectDelimiter("code;name;type;unit"))
        assertEquals('\t', AnalyticsService.detectDelimiter("code\tname\ttype\tunit"))
        assertEquals(',', AnalyticsService.detectDelimiter("code,name,type,unit"))
    }

    @Test
    fun `parseCsvRow handles quotes and embedded delimiters`() {
        val row = AnalyticsService.parseCsvRow("A-1;\"Гайка; М8 \"\"оц\"\"\";STANDARD_PRODUCT;шт", ';')
        assertEquals(listOf("A-1", "Гайка; М8 \"оц\"", "STANDARD_PRODUCT", "шт"), row)
    }

    @Test
    fun `sha256 produces deterministic hex digest`() {
        val d1 = AnalyticsService.sha256("code,name\nX1,Test")
        val d2 = AnalyticsService.sha256("code,name\nX1,Test")
        val d3 = AnalyticsService.sha256("code,name\nX2,Test")
        assertEquals(64, d1.length)
        assertEquals(d1, d2)
        assertTrue(d1 != d3)
    }
}
