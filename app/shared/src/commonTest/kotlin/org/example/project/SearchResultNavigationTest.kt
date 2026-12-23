package org.example.project

import org.example.project.dto.SearchResultType
import org.example.project.ui.search.SearchResultAction
import org.example.project.ui.search.SearchResultRef
import org.example.project.ui.search.openResult
import org.example.project.ui.search.searchResultAction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SearchResultNavigationTest {

    @Test
    fun supportedSearchResultsHaveAnAction() {
        assertEquals(
            SearchResultAction.PURCHASE_ORDER,
            searchResultAction(SearchResultRef(SearchResultType.PURCHASE_ORDER, 11, "Заказ", null))
        )
        assertEquals(
            SearchResultAction.DEMAND,
            searchResultAction(SearchResultRef(SearchResultType.DEMAND, 12, "Потребность", null))
        )
        assertEquals(SearchResultAction.USER, searchResultAction(SearchResultType.USER))
    }

    @Test
    fun missingOptionalRouteMakesResultNonNavigable() {
        listOf(
            SearchResultType.USER,
            SearchResultType.SUPPLIER,
            SearchResultType.RECEIPT,
            SearchResultType.PRODUCTION_ORDER
        ).forEach { type ->
            assertFalse(
                openResult(
                    SearchResultRef(type, 1, "Результат", null),
                    onOpenTask = {},
                    onOpenProject = {},
                    onOpenDocument = null,
                    onOpenNomenclature = null,
                    onOpenPurchaseOrder = null,
                    onOpenDemand = null
                )
            )
        }
    }

    @Test
    fun supportedObjectsInvokeTheirAvailableTransition() {
        var openedOrder: Long? = null
        var openedDemand: Long? = null
        var openedUser: Long? = null
        var openedSupplier: Long? = null
        var openedReceipt: Long? = null
        var openedProductionOrder: Long? = null

        assertTrue(
            openResult(
                SearchResultRef(SearchResultType.PURCHASE_ORDER, 11, "Заказ", null),
                onOpenTask = {},
                onOpenProject = {},
                onOpenDocument = {},
                onOpenNomenclature = {},
                onOpenPurchaseOrder = { openedOrder = it },
                onOpenDemand = { openedDemand = it }
            )
        )
        assertEquals(11L, openedOrder)

        assertTrue(
            openResult(
                SearchResultRef(SearchResultType.DEMAND, 12, "Потребность", null),
                onOpenTask = {},
                onOpenProject = {},
                onOpenDocument = {},
                onOpenNomenclature = {},
                onOpenPurchaseOrder = {},
                onOpenDemand = { openedDemand = it }
            )
        )
        assertEquals(12L, openedDemand)

        assertTrue(
            openResult(
                SearchResultRef(SearchResultType.USER, 13, "Сотрудник", null),
                onOpenTask = {},
                onOpenProject = {},
                onOpenDocument = null,
                onOpenNomenclature = null,
                onOpenPurchaseOrder = null,
                onOpenDemand = null,
                onOpenUser = { openedUser = it }
            )
        )
        assertEquals(13L, openedUser)

        assertTrue(
            openResult(
                SearchResultRef(SearchResultType.SUPPLIER, 14, "Поставщик", null),
                onOpenTask = {},
                onOpenProject = {},
                onOpenDocument = null,
                onOpenNomenclature = null,
                onOpenPurchaseOrder = null,
                onOpenDemand = null,
                onOpenSupplier = { openedSupplier = it }
            )
        )
        assertEquals(14L, openedSupplier)

        assertTrue(
            openResult(
                SearchResultRef(SearchResultType.RECEIPT, 15, "Приёмка", null),
                onOpenTask = {},
                onOpenProject = {},
                onOpenDocument = null,
                onOpenNomenclature = null,
                onOpenPurchaseOrder = null,
                onOpenDemand = null,
                onOpenReceipt = { openedReceipt = it }
            )
        )
        assertEquals(15L, openedReceipt)

        assertTrue(
            openResult(
                SearchResultRef(SearchResultType.PRODUCTION_ORDER, 16, "Производство", null),
                onOpenTask = {},
                onOpenProject = {},
                onOpenDocument = null,
                onOpenNomenclature = null,
                onOpenPurchaseOrder = null,
                onOpenDemand = null,
                onOpenProductionOrder = { openedProductionOrder = it }
            )
        )
        assertEquals(16L, openedProductionOrder)
    }
}
