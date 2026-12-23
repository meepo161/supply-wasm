package org.example.project.ui.search

import org.example.project.dto.DocumentType
import org.example.project.dto.NomenclatureType
import org.example.project.ui.documents.localizedName as documentTypeName
import org.example.project.ui.wms.localizedName as nomenclatureTypeName
import org.example.project.ui.userText
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import org.example.project.ui.theme.SelectableText as Text
import org.example.project.ui.theme.ErpIconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.example.project.dto.SearchGroupDto
import org.example.project.dto.SearchResultItemDto
import org.example.project.dto.SearchResultType
import org.example.project.ui.theme.Brand
import org.example.project.ui.theme.ErpIcon
import org.example.project.ui.theme.ErpIconGlyph
import org.example.project.ui.theme.Gradients
import org.example.project.ui.theme.LocalBrandPalette
import org.example.project.ui.theme.PillBadge
import org.example.project.ui.theme.SkeletonLine

/**
 * Глобальный поиск в верхней панели (ТЗ §4.3, M.9).
 *
 * Требования, которые соблюдаются:
 * - поиск постоянно доступен из верхней панели;
 * - результаты группируются по типам и ведут к первичным записям;
 * - сервер сам ограничивает выборку правами, клиент не запрашивает закрытые типы;
 * - типы без доступного клиентского маршрута остаются информативными, но неактивными.
 */
@Composable
fun GlobalSearchBox(
    viewModel: SearchViewModel,
    focusRequester: FocusRequester,
    onClose: () -> Unit,
    onOpenTask: (Long) -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenDocument: ((Long) -> Unit)? = null,
    onOpenNomenclature: ((Long) -> Unit)? = null,
    onOpenPurchaseOrder: ((Long) -> Unit)? = null,
    onOpenDemand: ((Long) -> Unit)? = null,
    onOpenUser: ((Long) -> Unit)? = null,
    onOpenSupplier: ((Long) -> Unit)? = null,
    onOpenReceipt: ((Long) -> Unit)? = null,
    onOpenProductionOrder: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    var expanded by remember { mutableStateOf(false) }
    val palette = LocalBrandPalette.current
    val navigableTypes = SearchResultType.entries.filter { type ->
        resultHandler(
            searchResultAction(type),
            onOpenTask,
            onOpenProject,
            onOpenDocument,
            onOpenNomenclature,
            onOpenPurchaseOrder,
            onOpenDemand,
            onOpenUser,
            onOpenSupplier,
            onOpenReceipt,
            onOpenProductionOrder
        ) != null
    }.toSet()

    val density = LocalDensity.current
    var fieldWidthPx by remember { mutableStateOf(0) }

    // Переход к поддерживаемому результату закрывает список и очищает запрос.
    // Неподдерживаемые типы остаются на месте: их нельзя «открыть» фиктивным кликом.
    val openAndReset: (SearchResultRef) -> Unit = { ref ->
        if (openResult(
                ref,
                onOpenTask,
                onOpenProject,
                onOpenDocument,
                onOpenNomenclature,
                onOpenPurchaseOrder,
                onOpenDemand,
                onOpenUser,
                onOpenSupplier,
                onOpenReceipt,
                onOpenProductionOrder
            )
        ) {
            expanded = false
            viewModel.clear()
            onClose()
        }
    }

    Box(modifier = modifier.onSizeChanged { fieldWidthPx = it.width }) {
        // Поле ввода
        val scheme = MaterialTheme.colorScheme
        val searchFill = if (palette.isDark) scheme.surfaceContainer else scheme.surfaceContainerLow
        val searchBorder = if (expanded) scheme.primary else scheme.outlineVariant
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (expanded) scheme.surface else searchFill)
                .border(
                    width = if (expanded) 2.dp else 1.dp,
                    color = searchBorder,
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ErpIcon(
                glyph = ErpIconGlyph.Search,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(9.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (state.query.isEmpty()) {
                    Text(
                        text = "Поиск по системе",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = state.query,
                    onValueChange = {
                        viewModel.updateQuery(it)
                        expanded = true
                    },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { viewModel.submitImmediately() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) expanded = true
                        }
                        .onPreviewKeyEvent { event ->
                            if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (event.key) {
                                Key.DirectionDown -> {
                                    viewModel.moveHighlight(1, navigableTypes)
                                    true
                                }
                                Key.DirectionUp -> {
                                    viewModel.moveHighlight(-1, navigableTypes)
                                    true
                                }
                                Key.Escape -> {
                                    expanded = false
                                    viewModel.clear()
                                    onClose()
                                    true
                                }
                                Key.Enter -> {
                                    val target = viewModel.highlighted(navigableTypes)
                                    if (target != null) {
                                        openAndReset(target)
                                        true
                                    } else if (state.groups.any { it.items.isNotEmpty() }) {
                                        // Все найденные строки могут быть справочниками без маршрута.
                                        // Enter не должен повторно искать и тем более закрывать поиск.
                                        true
                                    } else {
                                        viewModel.submitImmediately()
                                        false
                                    }
                                }
                                else -> false
                            }
                        }
                )
            }
            if (state.query.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                ErpIconButton(
                    glyph = ErpIconGlyph.Close,
                    contentDescription = "Очистить поиск",
                    onClick = {
                        viewModel.clear()
                        expanded = false
                    },
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
        }

        // Список результатов лежит поверх содержимого и не меняет размер верхней панели (N-13).
        if (expanded && state.query.isNotEmpty()) {
            Popup(
                alignment = Alignment.TopStart,
                offset = IntOffset(0, with(density) { 46.dp.roundToPx() }),
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = false)
            ) {
                SearchDropdown(
                    state = state,
                    highlightedIndex = state.highlightedIndex,
                    navigableTypes = navigableTypes,
                    onHover = { index -> viewModel.setHighlighted(index) },
                    onSelect = openAndReset,
                    modifier = Modifier.width(with(density) { fieldWidthPx.toDp() })
                )
            }
        }
    }

    // Панель закрывается по Esc, по клику на крестик и при переходе в результат.
    // Клик вне панели в Compose/Wasm без overlay ловить нецелесообразно:
    // панель перекрывает только собственную область и не блокирует остальной UI.
    LaunchedEffect(state.query) {
        if (state.query.isEmpty()) expanded = false
    }
}

internal fun openResult(
    ref: SearchResultRef,
    onOpenTask: (Long) -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenDocument: ((Long) -> Unit)?,
    onOpenNomenclature: ((Long) -> Unit)?,
    onOpenPurchaseOrder: ((Long) -> Unit)?,
    onOpenDemand: ((Long) -> Unit)?,
    onOpenUser: ((Long) -> Unit)? = null,
    onOpenSupplier: ((Long) -> Unit)? = null,
    onOpenReceipt: ((Long) -> Unit)? = null,
    onOpenProductionOrder: ((Long) -> Unit)? = null
): Boolean {
    val handler = resultHandler(
        searchResultAction(ref),
        onOpenTask,
        onOpenProject,
        onOpenDocument,
        onOpenNomenclature,
        onOpenPurchaseOrder,
        onOpenDemand,
        onOpenUser,
        onOpenSupplier,
        onOpenReceipt,
        onOpenProductionOrder
    ) ?: return false
    handler(if (searchResultAction(ref) == SearchResultAction.TASK) ref.parentId ?: ref.id else ref.id)
    return true
}

private fun resultHandler(
    action: SearchResultAction,
    onOpenTask: (Long) -> Unit,
    onOpenProject: (Long) -> Unit,
    onOpenDocument: ((Long) -> Unit)?,
    onOpenNomenclature: ((Long) -> Unit)?,
    onOpenPurchaseOrder: ((Long) -> Unit)?,
    onOpenDemand: ((Long) -> Unit)?,
    onOpenUser: ((Long) -> Unit)?,
    onOpenSupplier: ((Long) -> Unit)?,
    onOpenReceipt: ((Long) -> Unit)?,
    onOpenProductionOrder: ((Long) -> Unit)?
): ((Long) -> Unit)? = when (action) {
    SearchResultAction.TASK -> onOpenTask
    SearchResultAction.PROJECT -> onOpenProject
    SearchResultAction.DOCUMENT -> onOpenDocument
    SearchResultAction.NOMENCLATURE -> onOpenNomenclature
    SearchResultAction.PURCHASE_ORDER -> onOpenPurchaseOrder
    SearchResultAction.DEMAND -> onOpenDemand
    SearchResultAction.USER -> onOpenUser
    SearchResultAction.SUPPLIER -> onOpenSupplier
    SearchResultAction.RECEIPT -> onOpenReceipt
    SearchResultAction.PRODUCTION_ORDER -> onOpenProductionOrder
    SearchResultAction.UNSUPPORTED -> null
}

@Composable
private fun SearchDropdown(
    state: SearchUiState,
    highlightedIndex: Int,
    navigableTypes: Set<SearchResultType>,
    onHover: (Int) -> Unit,
    onSelect: (SearchResultRef) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalBrandPalette.current
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.glassOverlay)
            .border(1.dp, palette.glassBorder[0].copy(alpha = 0.6f), RoundedCornerShape(10.dp))
            .heightIn(max = 460.dp)
    ) {
        when {
            state.isLoading && state.groups.isEmpty() -> Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                repeat(3) { SkeletonLine(height = 34.dp) }
            }

            state.error != null -> Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Поиск недоступен",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface
                )
                Text(
                    text = state.error.userText(),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }

            state.isEmptyResult -> Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ErpIcon(
                    glyph = ErpIconGlyph.Search,
                    tint = scheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Ничего не найдено",
                    style = MaterialTheme.typography.titleSmall,
                    color = scheme.onSurface
                )
                Text(
                    text = "Ничего не найдено по запросу «${state.query.trim()}»",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant
                )
            }

            else -> Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 6.dp)
            ) {
                var navigationIndex = 0
                state.groups.forEach { group ->
                    GroupHeader(group)
                    group.items.forEach { item ->
                        val navigable = item.type in navigableTypes
                        val currentIndex = if (navigable) navigationIndex++ else -1
                        val highlighted = navigable && currentIndex == highlightedIndex
                        SearchResultRow(
                            item = item,
                            highlighted = highlighted,
                            navigable = navigable,
                            onClick = {
                                if (navigable) {
                                    onSelect(
                                        SearchResultRef(
                                            type = item.type,
                                            id = item.id,
                                            title = item.title,
                                            number = item.number,
                                            parentId = item.parentId
                                        )
                                    )
                                }
                            },
                            onHover = { if (navigable) onHover(currentIndex) }
                        )
                    }
                }
                SizedBoxSeparator()
                Text(
                    text = "Стрелки: навигация · Enter: открыть · Esc: закрыть",
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }
    }
}

@Composable
private fun GroupHeader(group: SearchGroupDto) {
    val (label, accent, glyph) = when (group.type) {
        SearchResultType.PROJECT -> Triple("Проекты", Brand.Indigo, ErpIconGlyph.Projects)
        SearchResultType.TASK -> Triple("Задачи", Brand.Blue, ErpIconGlyph.Tasks)
        SearchResultType.USER -> Triple("Сотрудники", Brand.Teal, ErpIconGlyph.User)
        SearchResultType.DOCUMENT -> Triple("Документы", Brand.Violet, ErpIconGlyph.Documents)
        SearchResultType.NOMENCLATURE -> Triple("Номенклатура", Brand.Amber, ErpIconGlyph.Layers)
        SearchResultType.MESSAGE -> Triple("Сообщения", Brand.Cyan, ErpIconGlyph.Send)
        SearchResultType.PURCHASE_ORDER -> Triple("Заказы поставщикам", Brand.Teal, ErpIconGlyph.Documents)
        SearchResultType.DEMAND -> Triple("Потребности", Brand.Amber, ErpIconGlyph.Documents)
        SearchResultType.SUPPLIER -> Triple("Поставщики", Brand.Indigo, ErpIconGlyph.User)
        SearchResultType.RECEIPT -> Triple("Приёмки", Brand.Blue, ErpIconGlyph.Layers)
        SearchResultType.PRODUCTION_ORDER -> Triple("Производство", Brand.Violet, ErpIconGlyph.Layers)
    }
    Row(
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ErpIcon(
            glyph = glyph,
            tint = accent,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = accent.copy(alpha = 0.9f)
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = "${group.items.size}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
        )
        if (group.hasMore) {
            Spacer(Modifier.width(6.dp))
            Text(
                text = "ещё есть",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun SearchResultRow(
    item: SearchResultItemDto,
    highlighted: Boolean,
    navigable: Boolean,
    onClick: () -> Unit,
    onHover: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val accent = when (item.type) {
        SearchResultType.PROJECT -> Brand.Indigo
        SearchResultType.TASK -> Brand.Blue
        SearchResultType.USER -> Brand.Teal
        SearchResultType.DOCUMENT -> Brand.Violet
        SearchResultType.NOMENCLATURE -> Brand.Amber
        SearchResultType.MESSAGE -> Brand.Cyan
        SearchResultType.PURCHASE_ORDER -> Brand.Teal
        SearchResultType.DEMAND -> Brand.Amber
        SearchResultType.SUPPLIER -> Brand.Indigo
        SearchResultType.RECEIPT -> Brand.Blue
        SearchResultType.PRODUCTION_ORDER -> Brand.Violet
    }
    val gradient = when (item.type) {
        SearchResultType.PROJECT -> Gradients.Aurora
        SearchResultType.TASK -> Gradients.Ocean
        SearchResultType.USER -> Gradients.Emerald
        SearchResultType.DOCUMENT -> Gradients.Slate
        SearchResultType.NOMENCLATURE -> Gradients.AmberGlow
        SearchResultType.MESSAGE -> Gradients.Ocean
        SearchResultType.PURCHASE_ORDER -> Gradients.Emerald
        SearchResultType.DEMAND -> Gradients.AmberGlow
        SearchResultType.SUPPLIER -> Gradients.Aurora
        SearchResultType.RECEIPT -> Gradients.Ocean
        SearchResultType.PRODUCTION_ORDER -> Gradients.Slate
    }
    val glyph = when (item.type) {
        SearchResultType.PROJECT -> ErpIconGlyph.Projects
        SearchResultType.TASK -> ErpIconGlyph.Tasks
        SearchResultType.USER -> ErpIconGlyph.User
        SearchResultType.DOCUMENT -> ErpIconGlyph.Documents
        SearchResultType.NOMENCLATURE -> ErpIconGlyph.Layers
        SearchResultType.MESSAGE -> ErpIconGlyph.Send
        SearchResultType.PURCHASE_ORDER -> ErpIconGlyph.Documents
        SearchResultType.DEMAND -> ErpIconGlyph.Documents
        SearchResultType.SUPPLIER -> ErpIconGlyph.User
        SearchResultType.RECEIPT -> ErpIconGlyph.Layers
        SearchResultType.PRODUCTION_ORDER -> ErpIconGlyph.Layers
    }

    LaunchedEffect(hovered) {
        if (hovered) onHover()
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (highlighted || hovered) accent.copy(alpha = 0.10f) else Color.Transparent
            )
            .then(if (navigable) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Brush.linearGradient(gradient)),
            contentAlignment = Alignment.Center
        ) {
            ErpIcon(glyph = glyph, tint = Color.White, modifier = Modifier.size(13.dp))
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val secondary = listOfNotNull(item.number, item.subtitle?.let { searchSubtitleLabel(item.type, it) }).joinToString(" · ")
            if (secondary.isNotBlank()) {
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.labelSmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        item.status?.let { status ->
            Spacer(Modifier.width(8.dp))
            PillBadge(text = localizedSearchStatus(status), accent = accent)
        }
        if (!navigable) {
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Открытие недоступно",
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun localizedSearchStatus(status: String): String = when (status.uppercase()) {
    "NEW" -> "Новая"
    "IN_PROGRESS" -> "В работе"
    "BLOCKED" -> "Заблокирована"
    "CLOSED" -> "Закрыта"
    "CANCELLED" -> "Отменена"
    "DRAFT" -> "Черновик"
    "PLANNED" -> "Запланирован"
    "ACTIVE" -> "Активен"
    "COMPLETED" -> "Завершён"
    "APPROVED" -> "Утверждён"
    "SENT" -> "Отправлен"
    "PARTIALLY_DELIVERED" -> "Частично поставлен"
    "DELIVERED" -> "Поставлен"
    "POSTED" -> "Проведён"
    "SUBMITTED" -> "На согласовании"
    "IN_PROCUREMENT" -> "В закупке"
    "COVERED" -> "Обеспечена"
    "VERIFIED" -> "Проверен"
    "UNVERIFIED" -> "Не проверен"
    else -> status
}

@Composable
private fun SizedBoxSeparator() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    )
}

/** Сервер отдаёт тип позиции/документа кодом (FINISHED_PRODUCT) — пользователю нужен русский текст. */
private fun searchSubtitleLabel(type: SearchResultType, raw: String): String = when (type) {
    SearchResultType.NOMENCLATURE -> NomenclatureType.entries.firstOrNull { it.name == raw }?.nomenclatureTypeName() ?: raw
    SearchResultType.DOCUMENT -> DocumentType.entries.firstOrNull { it.name == raw }?.documentTypeName() ?: raw
    else -> raw
}
