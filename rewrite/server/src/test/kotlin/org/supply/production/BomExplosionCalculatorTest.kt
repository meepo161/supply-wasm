package org.supply.production

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.supply.platform.error.ValidationException
import org.supply.production.internal.BomExplosionCalculator
import org.supply.production.internal.BomExplosionCalculator.BomLineInput
import java.math.BigDecimal

class BomExplosionCalculatorTest {

    @Test
    fun `matches exact formula from 07 spec including child propagation`() {
        // Spec check: release=3, qty=2, consumptionRate=1.5, lossPct=10% => 3 * 2 * 1.5 * 100 / 90 = 10
        // Child with qty=2 => 20
        val lines = listOf(
            BomLineInput(
                id = 1L,
                parentLineId = null,
                parentNomenclatureId = null,
                childNomenclatureId = 100L,
                substituteOfLineId = null,
                level = 0,
                unit = "шт",
                quantity = BigDecimal("2"),
                consumptionRate = BigDecimal("1.5"),
                lossPct = BigDecimal("10")
            ),
            BomLineInput(
                id = 2L,
                parentLineId = 1L,
                parentNomenclatureId = 100L,
                childNomenclatureId = 200L,
                substituteOfLineId = null,
                level = 1,
                unit = "шт",
                quantity = BigDecimal("2"),
                consumptionRate = null,
                lossPct = BigDecimal.ZERO
            )
        )

        val result = BomExplosionCalculator.explode(lines, BigDecimal("3"))

        assertEquals(0, BigDecimal("10").compareTo(result.totalRequired[100L]!!))
        assertEquals(0, BigDecimal("20").compareTo(result.totalRequired[200L]!!))
        assertEquals(2, result.lines.size)
    }

    @Test
    fun `skips substitute line and its subtree`() {
        val lines = listOf(
            BomLineInput(1L, null, null, 100L, null, 0, "шт", BigDecimal("1"), null, BigDecimal.ZERO),
            BomLineInput(2L, null, null, 101L, 1L, 0, "шт", BigDecimal("5"), null, BigDecimal.ZERO),
            BomLineInput(3L, 2L, 101L, 102L, null, 1, "шт", BigDecimal("3"), null, BigDecimal.ZERO)
        )

        val result = BomExplosionCalculator.explode(lines, BigDecimal("2"))

        assertEquals(listOf(100L), result.totalRequired.keys.toList())
        assertEquals(0, BigDecimal("2").compareTo(result.totalRequired[100L]!!))
    }

    @Test
    fun `rejects lossPct equal to 100`() {
        val lines = listOf(
            BomLineInput(1L, null, null, 100L, null, 0, "шт", BigDecimal("1"), null, BigDecimal("100"))
        )
        assertThrows(ValidationException::class.java) {
            BomExplosionCalculator.explode(lines, BigDecimal("1"))
        }
    }

    @Test
    fun `detects parent hierarchy cycle`() {
        val lines = listOf(
            BomLineInput(1L, 2L, null, 100L, null, 0, "шт", BigDecimal("1"), null, BigDecimal.ZERO),
            BomLineInput(2L, 1L, null, 101L, null, 1, "шт", BigDecimal("1"), null, BigDecimal.ZERO)
        )
        assertTrue(BomExplosionCalculator.wouldCreateParentCycle(lines, 1L, 2L))
        assertFalse(BomExplosionCalculator.wouldCreateParentCycle(lines, 1L, null))
        assertThrows(ValidationException::class.java) {
            BomExplosionCalculator.explode(lines, BigDecimal("1"))
        }
    }

    @Test
    fun `detects nomenclature cycle`() {
        val lines = listOf(
            BomLineInput(1L, null, 10L, 20L, null, 0, "шт", BigDecimal("1"), null, BigDecimal.ZERO),
            BomLineInput(2L, null, 20L, 10L, null, 0, "шт", BigDecimal("1"), null, BigDecimal.ZERO)
        )
        assertThrows(ValidationException::class.java) {
            BomExplosionCalculator.explode(lines, BigDecimal("1"))
        }
    }
}
