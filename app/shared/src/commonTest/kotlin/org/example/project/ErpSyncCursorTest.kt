package org.example.project

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.example.project.data.ErpSyncCursor
import org.example.project.dto.ErpEventDomain
import org.example.project.dto.ErpEventDto

class ErpSyncCursorTest {
    private val cursor = ErpSyncCursor()

    private fun receive(version: String?, domain: ErpEventDomain = ErpEventDomain.CHAT) =
        cursor.accept(ErpEventDto(domain, "RECONCILE", version = version))

    @Test
    fun deduplicatesSocketAndPollAndIgnoresDelayedSnapshots() {
        assertFalse(receive("boot:0"))
        assertTrue(receive("boot:12"))
        assertFalse(receive("boot:12"))
        assertFalse(receive("boot:9"))
        assertTrue(receive("boot:12", ErpEventDomain.TASK))
        assertTrue(receive("boot:14"))
    }

    @Test
    fun serverRestartAndUnversionedSignalsTriggerRefresh() {
        assertTrue(receive("first:1"))
        assertTrue(receive("second:0"))
        assertFalse(receive("second:0"))
        assertTrue(receive(null))
    }
}
