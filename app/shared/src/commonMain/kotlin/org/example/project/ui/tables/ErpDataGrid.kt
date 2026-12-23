package org.example.project.ui.tables

import org.example.project.ui.theme.readableAccent
import org.example.project.ui.theme.SoftButton
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.RadioButton
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import org.example.project.ui.theme.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import org.example.project.ui.theme.SelectableText as Text
import org.example.project.ui.theme.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.unchil.un7datagrid.Un7KCMPDataGridConfig
import org.example.project.ui.theme.Brand
import org.example.project.ui.theme.ErpIcon
import org.example.project.ui.theme.ErpIconGlyph
import org.example.project.ui.theme.LocalBrandPalette

private enum class SortDirection {
    NONE, ASC, DESC
}

private enum class GridDensity(val label: String, val rowHeight: Dp, val cellVerticalPadding: Dp) {
    COMPACT("Компакт", 36.dp, 6.dp),
    STANDARD("Стандарт", 44.dp, 9.dp),
    COMFORTABLE("Свободно", 54.dp, 13.dp)
}

internal data class GridLabel(val title: String, val subtitle: String) {
    override fun toString(): String = "$title\n$subtitle"
}

/** A cell whose visible text differs from the value used for sorting. */
internal data class GridCell(val display: String, val sortKey: Any?) {
    override fun toString(): String = display
}

private fun isQuantity(key: String) = key == "Факт" || key == "Резерв" || key == "Доступно"

private fun minimumWidth(key: String): Float = when {
    key == "Статус" -> 150f
    key == "Приоритет" || key == "Срок" -> 118f
    key == "Номенклатура" || key == "Задача" -> 196f
    key == "Ед." || key == "№" -> 60f
    isQuantity(key) -> if (key == "Доступно") 102f else 84f
    else -> (key.length * 7f + 36f).coerceIn(96f, 190f)
}

// Shrink only the space above each minimum. Scroll if even the minimums do not fit.
internal fun fitColumnWidths(preferred: List<Float>, minimum: List<Float>, available: Float): List<Float> {
    require(preferred.size == minimum.size)
    val room = available - minimum.sum()
    if (room <= 0f || preferred.isEmpty()) return minimum
    val widths = preferred.mapIndexed { i, width -> maxOf(width, minimum[i]) }
    val total = widths.sum()
    if (total <= available) return widths.map { it * available / total }
    val scale = room / (total - minimum.sum())
    return widths.mapIndexed { i, width -> minimum[i] + (width - minimum[i]) * scale }
}

private data class GridRow(
    val originalIndex: Int,
    val values: List<Any?>
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ErpDataGrid(
    data: Map<String, List<Any?>>,
    modifier: Modifier = Modifier,
    config: Un7KCMPDataGridConfig = Un7KCMPDataGridConfig(),
    compact: Boolean = false,
    showSearch: Boolean = true,
    onClick: ((List<Pair<Int, List<Any?>>>) -> Unit)? = null,
    onLongClick: ((List<Pair<Int, List<Any?>>>) -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val density = LocalDensity.current

    val columnKeys = remember(data) { data.keys.toList() }
    val rowCount = remember(data) { data.values.maxOfOrNull { it.size } ?: 0 }
    val allRows = remember(data, columnKeys, rowCount) {
        List(rowCount) { rowIdx ->
            GridRow(
                originalIndex = rowIdx,
                values = columnKeys.map { key -> data[key]?.getOrNull(rowIdx) }
            )
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var sortColumnIndex by remember { mutableStateOf<Int?>(null) }
    var sortDirection by remember { mutableStateOf(SortDirection.NONE) }
    var selectedOriginalIndex by remember(data) { mutableStateOf<Int?>(null) }
    var gridDensity by remember(compact) { mutableStateOf(if (compact) GridDensity.COMPACT else GridDensity.STANDARD) }
    var columnsMenuExpanded by remember { mutableStateOf(false) }

    val pageSizes = remember(config.pageSizeList) {
        val parsed = config.pageSizeList.mapNotNull { it.toIntOrNull() }.filter { it > 0 }.distinct().take(4)
        if (parsed.isNotEmpty()) parsed else listOf(20, 50, 100)
    }
    var pageSize by remember(config.pageSizeList, config.defaultPageSizeListIndex) {
        val idx = config.defaultPageSizeListIndex.coerceIn(0, (pageSizes.size - 1).coerceAtLeast(0))
        mutableStateOf(pageSizes.getOrElse(idx) { 20 })
    }
    var showAllRows by remember { mutableStateOf(true) }
    var currentPage by remember { mutableStateOf(0) }

    val hiddenColumns = remember(columnKeys) { mutableStateMapOf<String, Boolean>() }
    val visibleColumnIndices = remember(columnKeys, hiddenColumns.toMap()) {
        columnKeys.indices.filter { hiddenColumns[columnKeys[it]] != true }
    }

    // Ширины колонок в dp (инициализируются из сохранённых весов или умных значений по заголовку)
    // Пересчитываются, когда появляются первые данные: ширина по умолчанию учитывает длину значений.
    val hasRows = rowCount > 0
    val columnWidthsDp = remember(columnKeys, config.initialColumnWeights, hasRows) {
        mutableStateMapOf<String, Float>().apply {
            columnKeys.forEach { key ->
                val saved = config.initialColumnWeights[key]
                this[key] = if (saved != null && saved > 40f) saved else defaultColumnWidthDp(key, data[key])
            }
        }
    }

    // Фильтрация
    val filteredRows = remember(allRows, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) allRows
        else allRows.filter { row ->
            row.values.any { cell ->
                cell?.toString()?.lowercase()?.contains(q) == true
            }
        }
    }

    // Сортировка
    val sortedRows = remember(filteredRows, sortColumnIndex, sortDirection) {
        val col = sortColumnIndex
        if (col == null || sortDirection == SortDirection.NONE) {
            filteredRows
        } else {
            val cmp = Comparator<GridRow> { a, b ->
                compareCellValues(a.values.getOrNull(col), b.values.getOrNull(col))
            }
            if (sortDirection == SortDirection.ASC) filteredRows.sortedWith(cmp)
            else filteredRows.sortedWith(cmp.reversed())
        }
    }

    val totalFiltered = sortedRows.size
    val totalPages = ((totalFiltered + pageSize - 1) / pageSize).coerceAtLeast(1)
    val safePage = currentPage.coerceIn(0, totalPages - 1)
    if (safePage != currentPage) currentPage = safePage

    val pageRows = remember(sortedRows, safePage, pageSize, showAllRows) {
        if (showAllRows) sortedRows else paginateList(sortedRows, safePage, pageSize)
    }

    val outerShape = RoundedCornerShape(8.dp)
    val isDark = LocalBrandPalette.current.isDark

    Surface(
        shape = outerShape,
        color = if (isDark) scheme.surfaceContainerLow.copy(alpha = 0.96f) else scheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, scheme.outlineVariant.copy(alpha = if (isDark) 0.85f else 0.6f), outerShape)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (!compact) {
            // 1. Верхняя панель инструментов (адаптивная для узких master-панелей)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                val isNarrow = maxWidth < 540.dp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (showSearch) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            currentPage = 0
                        },
                        placeholder = {
                            Text(
                                if (isNarrow) "Поиск" else "Поиск по таблице",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            ErpIcon(
                                glyph = ErpIconGlyph.Search,
                                tint = scheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            searchQuery = ""
                                            currentPage = 0
                                        }
                                        .padding(4.dp)
                                ) {
                                    ErpIcon(
                                        glyph = ErpIconGlyph.Close,
                                        tint = scheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall,
                        colors = org.example.project.ui.theme.erpTextFieldColors(),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }

                    if (!isNarrow) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Brand.Indigo.copy(alpha = 0.12f)
                        ) {
                            val countLabel = if (searchQuery.isNotBlank()) {
                                "Найдено: $totalFiltered из ${allRows.size}"
                            } else {
                                "Всего: ${allRows.size}"
                            }
                            Text(
                                text = countLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = Brand.Indigo,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Box {
                            var densityMenu by remember { mutableStateOf(false) }
                            SoftButton(
                                text = "Плотность",
                                leadingIcon = ErpIconGlyph.Layers,
                                onClick = { densityMenu = true }
                            )
                            DropdownMenu(expanded = densityMenu, onDismissRequest = { densityMenu = false }) {
                                GridDensity.entries.forEach { option ->
                                    DropdownMenuItem(
                                        text = { Text(option.label) },
                                        leadingIcon = { RadioButton(selected = gridDensity == option, onClick = null) },
                                        onClick = {
                                            gridDensity = option
                                            densityMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Box {
                        SoftButton(
                            text = if (isNarrow) "Колонки" else "Колонки (${visibleColumnIndices.size}/${columnKeys.size})",
                            leadingIcon = ErpIconGlyph.Grid,
                            onClick = { columnsMenuExpanded = true }
                        )
                    DropdownMenu(
                        expanded = columnsMenuExpanded,
                        onDismissRequest = { columnsMenuExpanded = false }
                    ) {
                        columnKeys.forEach { key ->
                            val isVisible = hiddenColumns[key] != true
                            DropdownMenuItem(
                                text = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Checkbox(
                                            checked = isVisible,
                                            onCheckedChange = null
                                        )
                                        Text(key, style = MaterialTheme.typography.bodySmall)
                                    }
                                },
                                onClick = {
                                    if (isVisible && visibleColumnIndices.size <= 1) return@DropdownMenuItem
                                    hiddenColumns[key] = isVisible
                                }
                            )
                        }
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text("Сбросить ширину колонок", style = MaterialTheme.typography.bodySmall, color = Brand.Indigo) },
                            onClick = {
                                columnKeys.forEach { key ->
                                    columnWidthsDp[key] = defaultColumnWidthDp(key, data[key])
                                }
                                config.onColumnWeightsChange(columnWidthsDp.toMap())
                                columnsMenuExpanded = false
                            }
                        )
                    }
                }
                }
            }

            HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))
            }

            // 2. Таблица (Sticky Header + LazyColumn строк + горизонтальный скролл при нехватке ширины)
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val containerWidthDp = maxWidth
                val rowNumColWidth = if (config.isVisibilityRowNumber) 48.dp else 0.dp
                val separatorWidth = if (config.isVisibilityRowNumber) 1.dp else 0.dp
                val available = (containerWidthDp - rowNumColWidth - separatorWidth).value
                val preferred = visibleColumnIndices.map { columnWidthsDp[columnKeys[it]] ?: 140f }
                val minimum = visibleColumnIndices.map { minimumWidth(columnKeys[it]) }
                val widths = fitColumnWidths(preferred, minimum, available)
                val effectiveTableWidth = widths.sum().dp + rowNumColWidth + separatorWidth
                val scaleFactor = widths.sum() / preferred.sum().coerceAtLeast(1f)
                val hasLabels = visibleColumnIndices.any { keyIndex ->
                    data[columnKeys[keyIndex]]?.firstOrNull { it != null } is GridLabel
                }
                val rowHeight = if (hasLabels) gridDensity.rowHeight + 10.dp else gridDensity.rowHeight
                val hScrollState = rememberScrollState()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(
                            if (effectiveTableWidth > containerWidthDp) {
                                Modifier.horizontalScroll(hScrollState)
                            } else {
                                Modifier
                            }
                        )
                ) {

                    // Заголовок таблицы
                    Row(
                        modifier = Modifier
                            .width(effectiveTableWidth)
                            .background(
                                config.headerRowBackgroundColor
                                    ?: scheme.surfaceVariant.copy(alpha = 0.55f)
                            )
                            .height(40.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (config.isVisibilityRowNumber) {
                            Box(
                                modifier = Modifier
                                    .width(rowNumColWidth)
                                    .fillMaxHeight()
                                    .padding(horizontal = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "#",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = config.headerRowContentColor ?: scheme.onSurfaceVariant
                                )
                            }
                            VerticalSeparator(scheme.outlineVariant.copy(alpha = 0.45f))
                        }

                        visibleColumnIndices.forEachIndexed { visIdx, colIdx ->
                            val key = columnKeys[colIdx]
                            val colWidth = widths[visIdx].dp
                            val isSorted = sortColumnIndex == colIdx && sortDirection != SortDirection.NONE

                            Box(
                                modifier = Modifier
                                    .width(colWidth)
                                    .fillMaxHeight()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable {
                                            if (sortColumnIndex != colIdx) {
                                                sortColumnIndex = colIdx
                                                sortDirection = SortDirection.ASC
                                            } else {
                                                sortDirection = when (sortDirection) {
                                                    SortDirection.NONE -> SortDirection.ASC
                                                    SortDirection.ASC -> SortDirection.DESC
                                                    SortDirection.DESC -> SortDirection.NONE
                                                }
                                                if (sortDirection == SortDirection.NONE) {
                                                    sortColumnIndex = null
                                                }
                                            }
                                            currentPage = 0
                                        }
                                        .padding(start = 10.dp, end = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = key,
                                        textAlign = if (isQuantity(key)) TextAlign.End else TextAlign.Start,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (isSorted) FontWeight.Bold else FontWeight.SemiBold,
                                        color = if (isSorted) Brand.Indigo else (config.headerRowContentColor ?: scheme.onSurface),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (isSorted) {
                                        Text(
                                            text = if (sortDirection == SortDirection.ASC) "▲" else "▼",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Brand.Indigo
                                        )
                                    }
                                }

                                // Drag-handle для изменения ширины колонки
                                if (visIdx < visibleColumnIndices.lastIndex) {
                                    var dragging by remember { mutableStateOf(false) }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.CenterEnd)
                                            .width(8.dp)
                                            .fillMaxHeight()
                                            .pointerInput(key) {
                                                detectHorizontalDragGestures(
                                                    onDragStart = { dragging = true },
                                                    onDragEnd = {
                                                        dragging = false
                                                        config.onColumnWeightsChange(columnWidthsDp.toMap())
                                                    },
                                                    onDragCancel = { dragging = false },
                                                    onHorizontalDrag = { change, dragAmount ->
                                                        change.consume()
                                                        val deltaDp = with(density) { dragAmount.toDp().value } / scaleFactor
                                                        val current = columnWidthsDp[key] ?: 140f
                                                        columnWidthsDp[key] = (current + deltaDp).coerceIn(56f, 680f)
                                                    }
                                                )
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(if (dragging) 2.5.dp else 1.dp)
                                                .height(if (dragging) 26.dp else 18.dp)
                                                .background(
                                                    if (dragging) Brand.Indigo else scheme.outlineVariant.copy(alpha = 0.6f)
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.7f))

                    // Тело таблицы
                    if (pageRows.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .width(effectiveTableWidth)
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                ErpIcon(
                                    glyph = ErpIconGlyph.Layers,
                                    tint = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.size(28.dp)
                                )
                                Text(
                                    text = if (allRows.isEmpty()) "Нет данных для отображения" else "По запросу «$searchQuery» ничего не найдено",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        val listState = rememberLazyListState()
                        val nestedScrollConnection = remember(listState) {
                            object : NestedScrollConnection {
                                override fun onPostScroll(
                                    consumed: Offset,
                                    available: Offset,
                                    source: NestedScrollSource
                                ): Offset {
                                    val canScroll = when {
                                        available.y < 0f -> listState.canScrollForward
                                        available.y > 0f -> listState.canScrollBackward
                                        else -> false
                                    }
                                    return if (consumed.y != 0f || canScroll) {
                                        Offset(0f, available.y)
                                    } else {
                                        Offset.Zero
                                    }
                                }

                                override suspend fun onPostFling(
                                    consumed: Velocity,
                                    available: Velocity
                                ): Velocity {
                                    val canScroll = when {
                                        available.y < 0f -> listState.canScrollForward
                                        available.y > 0f -> listState.canScrollBackward
                                        else -> false
                                    }
                                    return if (consumed.y != 0f || canScroll) {
                                        Velocity(0f, available.y)
                                    } else {
                                        Velocity.Zero
                                    }
                                }
                            }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .width(effectiveTableWidth)
                                .weight(1f)
                                .nestedScroll(nestedScrollConnection)
                        ) {
                            itemsIndexed(
                                items = pageRows,
                                key = { _, item -> item.originalIndex }
                            ) { idxOnPage, row ->
                                val interaction = remember { MutableInteractionSource() }
                                val hovered by interaction.collectIsHoveredAsState()
                                val isSelected = selectedOriginalIndex == row.originalIndex

                                val baseRowBg = when {
                                    isSelected -> Brand.Indigo.copy(alpha = 0.12f)
                                    hovered -> scheme.onSurface.copy(alpha = 0.045f)
                                    idxOnPage % 2 == 1 -> config.oddDataRowBackgroundColor ?: config.dataRowBackgroundColor ?: Color.Transparent
                                    else -> config.evenDataRowBackgroundColor ?: config.dataRowBackgroundColor ?: Color.Transparent
                                }

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(rowHeight)
                                        .background(baseRowBg)
                                        .combinedClickable(
                                            interactionSource = interaction,
                                            indication = null,
                                            onClick = {
                                                selectedOriginalIndex = row.originalIndex
                                                onClick?.invoke(listOf(row.originalIndex to row.values))
                                            },
                                            onLongClick = {
                                                selectedOriginalIndex = row.originalIndex
                                                onLongClick?.invoke(listOf(row.originalIndex to row.values))
                                            }
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .fillMaxHeight()
                                                .background(Brand.Indigo)
                                        )
                                    }

                                    if (config.isVisibilityRowNumber) {
                                        val displayNo = if (showAllRows) idxOnPage + 1 else safePage * pageSize + idxOnPage + 1
                                        Box(
                                            modifier = Modifier
                                                .width(if (isSelected) rowNumColWidth - 3.dp else rowNumColWidth)
                                                .fillMaxHeight()
                                                .padding(horizontal = 6.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$displayNo",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = scheme.onSurfaceVariant
                                            )
                                        }
                                        VerticalSeparator(scheme.outlineVariant.copy(alpha = 0.25f))
                                    }

                                    visibleColumnIndices.forEachIndexed { visIdx, colIdx ->
                                        val key = columnKeys[colIdx]
                                        val colWidth = widths[visIdx].dp
                                        val value = row.values.getOrNull(colIdx)
                                        val cellVal = value?.toString()?.trim().orEmpty()
                                        val isEmpty = cellVal.isEmpty() || cellVal == "—" || cellVal == "null"
                                        val cellWidth = if (isSelected && !config.isVisibilityRowNumber && visIdx == 0) colWidth - 3.dp else colWidth

                                        val cellBox: @Composable () -> Unit = {
                                            Box(
                                                modifier = Modifier
                                                    .width(cellWidth)
                                                    .fillMaxHeight()
                                                    .padding(horizontal = 10.dp, vertical = if (hasLabels) 2.dp else gridDensity.cellVerticalPadding),
                                                contentAlignment = if (isQuantity(key)) Alignment.CenterEnd else Alignment.CenterStart
                                            ) {
                                                val badgeColor = statusCellColorOrNull(key, cellVal)
                                                val isOverdueText = (key.contains("срок", ignoreCase = true) ||
                                                    key.contains("действует до", ignoreCase = true) ||
                                                    key.contains("дата", ignoreCase = true)) &&
                                                    (cellVal.contains("просроч", ignoreCase = true) ||
                                                        cellVal.contains("истёк", ignoreCase = true) ||
                                                        cellVal.contains("истек", ignoreCase = true))
                                                if (hasLabels && key == "Срок" && " (" in cellVal) {
                                                    val color = if (isOverdueText) readableAccent(Brand.Rose) else scheme.onSurface
                                                    Column {
                                                        Text(cellVal.substringBefore(" ("), color = color, style = MaterialTheme.typography.bodyMedium)
                                                        Text(cellVal.substringAfter(" (").removeSuffix(")"), color = color,
                                                            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                } else if (value is GridLabel) {
                                                    Column {
                                                        Text(value.title, style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                        Text(value.subtitle, style = MaterialTheme.typography.bodySmall,
                                                            color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                    }
                                                } else if (badgeColor != null) {
                                                    Surface(
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = badgeColor.copy(alpha = 0.14f)
                                                    ) {
                                                        Text(
                                                            text = cellVal,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = readableAccent(badgeColor),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                } else {
                                                    Text(
                                                        text = if (isEmpty) "—" else cellVal,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = if (isOverdueText || visIdx == 1 || key == "Код" || key == "Номер") FontWeight.Medium else FontWeight.Normal,
                                                        color = when {
                                                            isOverdueText -> readableAccent(Brand.Rose)
                                                            isEmpty -> scheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                            else -> config.dataRowContentColor ?: scheme.onSurface
                                                        },
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }

                                        if (isEmpty) {
                                            cellBox()
                                        } else {
                                            TooltipBox(
                                                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
                                                tooltip = {
                                                    PlainTooltip {
                                                        Text(cellVal)
                                                    }
                                                },
                                                state = rememberTooltipState(),
                                                content = cellBox
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.28f))
                            }
                        }
                    }
                }
            }

            val minPageSize = pageSizes.minOrNull() ?: 20
            if (!compact && totalFiltered > minPageSize) {
                HorizontalDivider(color = scheme.outlineVariant.copy(alpha = 0.55f))

                // 3. Нижняя панель пагинации
                ErpPaginationBar(
                    totalItems = totalFiltered,
                    currentPage = safePage,
                    pageSize = pageSize,
                    pageSizes = pageSizes,
                    showAll = showAllRows,
                    onPageChange = { currentPage = it },
                    onPageSizeChange = {
                        showAllRows = false
                        pageSize = it
                        currentPage = 0
                    },
                    onShowAllChange = {
                        showAllRows = true
                        currentPage = 0
                    }
                )
            }
        }
    }
}

@Composable
private fun VerticalSeparator(color: Color) {
    Box(
        modifier = Modifier
            .width(1.dp)
            .fillMaxHeight()
            .background(color)
    )
}

/**
 * Ширина колонки по умолчанию: по длине заголовка и типичной (90-й перцентиль) длине значений,
 * чтобы длинные названия получали место, а короткие числа не растягивались.
 * Без данных используется оценка по названию колонки.
 */
private fun defaultColumnWidthDp(columnName: String, values: List<Any?>?): Float {
    val lengths = values.orEmpty().asSequence().take(500)
        .map { if (it is GridLabel) maxOf(it.title.length, it.subtitle.length) else it?.toString()?.length ?: 0 }.sorted().toList()
    if (lengths.isEmpty()) return defaultColumnWidthByName(columnName)
    val typical = if (lengths.size <= 30) {
        lengths.last()
    } else {
        lengths[((lengths.size - 1) * 95) / 100]
    }
    val chars = maxOf(columnName.trim().length + 2, typical)
    val lower = columnName.trim().lowercase()
    val badgeExtra = if (lower.contains("статус") || lower.contains("приоритет") || lower.contains("тип")) 18f else 0f
    return (chars * 7.6f + 38f + badgeExtra).coerceIn(64f, 400f)
}

private fun defaultColumnWidthByName(columnName: String): Float {
    val lower = columnName.trim().lowercase()
    return when {
        lower == "id" || lower == "№" || lower == "#" -> 60f
        lower in setOf("да/нет", "активен", "архив", "ед.", "ед.изм.", "срок", "приоритет", "участники", "версия") -> 96f
        lower.contains("код") || lower.contains("номер") || lower.contains("статус") || lower.contains("тип") -> 118f
        lower.contains("кол") || lower.contains("остат") || lower.contains("резерв") || lower.contains("сумм") || lower.contains("дата") || lower.contains("обнов") -> 114f
        lower.contains("назван") || lower.contains("наимен") || lower.contains("описан") || lower.contains("адрес") || lower.contains("проект") -> 210f
        else -> 130f
    }
}

internal fun compareCellValues(a: Any?, b: Any?): Int {
    val sa = (a as? GridCell)?.display?.trim() ?: a?.toString()?.trim().orEmpty()
    val sb = (b as? GridCell)?.display?.trim() ?: b?.toString()?.trim().orEmpty()
    if (sa == sb) return 0
    if (sa.isEmpty() || sa == "—") return 1
    if (sb.isEmpty() || sb == "—") return -1
    val emptySortA = a is GridCell && a.sortKey == null
    val emptySortB = b is GridCell && b.sortKey == null
    if (emptySortA != emptySortB) return if (emptySortA) 1 else -1
    val va = (a as? GridCell)?.sortKey ?: sa
    val vb = (b as? GridCell)?.sortKey ?: sb
    val ka = va?.toString()?.trim().orEmpty()
    val kb = vb?.toString()?.trim().orEmpty()
    if (ka == kb) return 0
    val da = ka.replace(',', '.').toDoubleOrNull()
    val db = kb.replace(',', '.').toDoubleOrNull()
    if (da != null && db != null) return da.compareTo(db)
    return ka.lowercase().compareTo(kb.lowercase())
}

private fun statusCellColorOrNull(columnKey: String, value: String): Color? {
    if (value.isEmpty() || value == "—") return null
    val key = columnKey.lowercase()
    val v = value.lowercase()
    val looksLikeStatusCol = key.contains("статус") || key.contains("актив") || key.contains("архив") || key.contains("приоритет") || key.contains("критич")
    if (!looksLikeStatusCol) return null
    return when {
        v in setOf(
            "да", "активен", "активна", "действующий", "действующая", "серийное производство",
            "проведена", "проведен", "принято", "принят", "принята", "принят полностью",
            "выполнена", "выполнен", "завершён", "завершен", "завершена", "пройден",
            "утверждён", "утвержден", "утверждена", "проверен", "проверено", "сверен",
            "оплачен", "оплачена", "согласовано", "готов", "готова", "исполнен",
            "passed", "active", "completed", "approved", "received", "posted", "verified"
        ) -> Brand.Teal
        v in setOf(
            "в работе", "в производстве", "в закупке", "в пути", "собирается",
            "на согласовании", "на проверке", "отправлен", "отправлена", "опытное производство",
            "к приёмке", "к приемке", "открыт", "открыта", "частично оплачен",
            "in_progress", "sent", "testing"
        ) -> Brand.Blue
        v in setOf(
            "черновик", "разработка", "план", "запланирован", "новая", "назначена",
            "оформлен", "draft", "planned", "new", "assigned", "normal", "обычный", "development"
        ) -> Brand.Indigo
        v in setOf(
            "на удержании", "ожидание", "ожидает", "доработка", "неполный", "частично",
            "частично принят", "с расхождениями", "не проверен", "ниже минимума",
            "high", "высокий", "shortage", "rework", "on_hold", "pending_approval"
        ) -> Brand.Amber
        v in setOf(
            "критический", "критичный", "срочный", "заблокирована", "заблокирован",
            "отклонена", "отклонен", "отменена", "отменён", "отменен", "отказ", "брак",
            "не пройден", "снято с производства", "просрочено", "истёк", "истек",
            "critical", "urgent", "blocked", "rejected", "cancelled", "failed"
        ) -> Brand.Rose
        v in setOf("закрыта", "закрыт", "closed") -> Brand.Teal
        v in setOf("нет", "архив", "заменена", "заменён") -> Brand.Slate
        else -> null
    }
}
