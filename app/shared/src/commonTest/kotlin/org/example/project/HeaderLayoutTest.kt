package org.example.project

import org.example.project.ui.main.HeaderLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HeaderLayoutTest {
    @Test
    fun narrowHeaderKeepsSpaceForActions() {
        assertEquals(HeaderLayout.COMPACT, HeaderLayout.forWidth(390))
        assertFalse(HeaderLayout.forWidth(640).showName)
        assertFalse(HeaderLayout.forWidth(900).showName)
        assertTrue(HeaderLayout.forWidth(1440).showName)
    }

    @Test
    fun titleGetsItsOwnSpaceBeforeTheNameAppears() {
        assertFalse(HeaderLayout.forWidth(700).showTitle)
        assertTrue(HeaderLayout.forWidth(1024).showTitle)
        assertTrue(HeaderLayout.forWidth(1440).showTitle)
    }
}
