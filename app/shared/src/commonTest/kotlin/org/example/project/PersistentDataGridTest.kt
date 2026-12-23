package org.example.project

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.example.project.ui.tables.decodeColumnWidths
import org.example.project.ui.tables.encodeColumnWidths
import org.example.project.ui.tables.GridLabel
import org.example.project.ui.tables.GridCell
import org.example.project.ui.tables.fitColumnWidths
import org.example.project.ui.tables.compareCellValues

class PersistentDataGridTest {
    @Test
    fun `short columns keep their minimum when long labels shrink`() {
        val sizes = fitColumnWidths(listOf(400f, 90f, 240f), listOf(160f, 84f, 150f), 500f)
        assertEquals(500f, sizes.sum(), 0.1f)
        assertTrue(sizes[1] >= 84f)
        assertEquals(listOf(160f, 84f), fitColumnWidths(listOf(300f, 90f), listOf(160f, 84f), 200f))
        assertEquals(emptyList(), fitColumnWidths(emptyList(), emptyList(), 120f))
    }

    @Test
    fun `grid can find both lines but sorts by the visible title`() {
        val cell = GridLabel("Кабель", "Z-125")
        assertTrue(cell.toString().contains("Кабель"))
        assertTrue(cell.toString().contains("Z-125"))
        assertTrue(compareCellValues(cell, GridLabel("Тележка", "A-001")) < 0)
        assertTrue(compareCellValues("2,5", "10") < 0)
    }

    @Test
    fun `grid sorts a displayed date range by its ISO start date`() {
        val february = GridCell("01.02.2027 · 05.02.2027", "2027-02-01")
        val januaryEnd = GridCell("31.01.2027 · 02.02.2027", "2027-01-31")

        assertTrue(compareCellValues(januaryEnd, february) < 0)
        assertTrue(compareCellValues(januaryEnd, february, descending = true) > 0)
        val missing = GridCell("—", null)
        assertTrue(compareCellValues(missing, february) > 0)
        assertTrue(compareCellValues(missing, february, descending = true) > 0)
    }

    @Test
    fun `column widths survive serialization round trip`() {
        val widths = mapOf("Название" to 0.45f, "Статус" to 0.2f, "Срок" to 0.35f)

        assertEquals(widths, decodeColumnWidths(encodeColumnWidths(widths)))
    }

    @Test
    fun `invalid stored widths are ignored`() {
        assertTrue(decodeColumnWidths(null).isEmpty())
        assertTrue(decodeColumnWidths("not json").isEmpty())
        assertEquals(mapOf("Название" to 0.5f), decodeColumnWidths("""{"Название":0.5,"Статус":-1}"""))
    }
}
