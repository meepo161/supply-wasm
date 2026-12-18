package org.example.project

import org.example.project.ui.wms.nextScannedReceiptQuantity
import kotlin.test.Test
import kotlin.test.assertEquals

class ReceiptAcceptanceTest {
    @Test
    fun firstScanStartsAtZeroWhenExpectedQuantityWasPrefilled() {
        assertEquals("1", nextScannedReceiptQuantity("6", "6", "0", touched = false))
        assertEquals("2", nextScannedReceiptQuantity("1", "6", "0", touched = true))
    }

    @Test
    fun scanAddsToSavedOrManuallyEnteredFact() {
        assertEquals("4", nextScannedReceiptQuantity("3", "6", "3", touched = false))
        assertEquals("7", nextScannedReceiptQuantity("6", "6", "0", touched = true))
    }
}
