package org.example.project

import org.example.project.dto.SearchResultType
import org.example.project.ui.search.SearchResultRef
import org.example.project.ui.search.SearchRoutes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchResultNavigationTest {
    @Test
    fun availableRoutesOpenTheSelectedRecord() {
        val opened = mutableListOf<Pair<SearchResultType, Long>>()
        fun record(type: SearchResultType): (Long) -> Unit = { opened.add(type to it) }
        val routes = SearchRoutes(
            task = record(SearchResultType.TASK),
            project = record(SearchResultType.PROJECT),
            document = record(SearchResultType.DOCUMENT),
            nomenclature = record(SearchResultType.NOMENCLATURE),
            user = record(SearchResultType.USER),
            supplier = record(SearchResultType.SUPPLIER),
            purchaseOrder = record(SearchResultType.PURCHASE_ORDER),
            productionOrder = record(SearchResultType.PRODUCTION_ORDER),
            receipt = record(SearchResultType.RECEIPT),
            demand = record(SearchResultType.DEMAND)
        )
        for (type in SearchResultType.entries) {
            assertTrue(type in routes.available)
            assertTrue(routes.open(SearchResultRef(type, 12L, "Record", null, parentId = 7L)))
            val expected = if (type == SearchResultType.MESSAGE) SearchResultType.TASK to 7L else type to 12L
            assertEquals(expected, opened.last())
        }
    }

    @Test
    fun unavailableResultsHaveNoClickOrKeyboardAction() {
        val routes = SearchRoutes(task = {}, project = {})
        assertEquals(setOf(SearchResultType.TASK, SearchResultType.MESSAGE, SearchResultType.PROJECT), routes.available)
        for (type in SearchResultType.entries - routes.available) {
            assertFalse(routes.open(SearchResultRef(type, 1, "Record", null)))
        }
    }
}
