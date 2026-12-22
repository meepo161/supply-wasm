package org.example.project

import org.example.project.realtime.PresenceRegistry
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PresenceRegistryTest {
    @Test
    fun reconnectInvalidatesOldExpiryAndOnlyLastTabCanGoOffline() {
        val id = -210L
        val timers = mutableListOf<() -> Unit>()
        PresenceRegistry.connect(id)
        PresenceRegistry.connect(id)
        PresenceRegistry.disconnect(id) { timers.add(it) }
        assertTrue(timers.isEmpty())
        PresenceRegistry.disconnect(id) { timers.add(it) }
        assertTrue(id in PresenceRegistry.onlineUserIds())
        PresenceRegistry.connect(id)
        PresenceRegistry.disconnect(id) { timers.add(it) }
        assertEquals(2, timers.size)
        timers.first()()
        assertTrue(id in PresenceRegistry.onlineUserIds())
        timers.last()()
        assertFalse(id in PresenceRegistry.onlineUserIds())
    }
}
