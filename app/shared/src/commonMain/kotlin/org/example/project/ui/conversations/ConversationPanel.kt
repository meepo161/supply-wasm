package org.example.project.ui.conversations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import org.example.project.ui.theme.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import org.example.project.ui.theme.OutlinedTextField
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import org.example.project.ui.theme.SelectableText as Text
import org.example.project.ui.theme.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.example.project.dto.AttachmentDto
import org.example.project.dto.ChatMessageType
import org.example.project.dto.ConversationKind
import org.example.project.dto.ConversationListItemDto
import org.example.project.dto.ConversationMemberDto
import org.example.project.dto.ConversationMessageDto
import org.example.project.dto.UserOptionDto
import org.example.project.ui.projects.ErrorMessageCard
import org.example.project.ui.tasks.canEditChatMessage
import org.example.project.ui.tasks.chatSnippet
import org.example.project.ui.tasks.insertMention
import org.example.project.ui.tasks.isPreviewableImage
import org.example.project.ui.tasks.mentionSuggestions
import org.example.project.ui.tasks.restorePrependAnchor
import org.example.project.ui.tasks.SharedTaskMessageCard
import org.example.project.ui.tasks.parseTaskMessageLink
import org.example.project.ui.tasks.shouldAutoScrollToNew
import org.example.project.ui.theme.Avatar
import org.example.project.ui.theme.Brand
import org.example.project.ui.theme.ErpIcon
import org.example.project.ui.theme.ErpIconGlyph

fun formatAttachmentSize(sizeBytes: Long): String = when {
    sizeBytes >= 1024 * 1024 -> "${sizeBytes / (1024 * 1024)} МБ"
    sizeBytes >= 1024 -> "${sizeBytes / 1024} КБ"
    else -> "$sizeBytes Б"
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun ConversationPanel(
    messages: ConversationMessagesUiState,
    canWrite: Boolean,
    currentUserId: Long,
    readOnlyHint: String,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onPickFile: () -> Unit,
    onClearFile: () -> Unit,
    onDownloadAttachment: (AttachmentDto) -> Unit,
    onOpenTask: (Long) -> Unit = {},
    modifier: Modifier = Modifier,
    conversationKey: String = "",
    participants: List<ConversationMemberDto> = emptyList(),
    forwardTargets: List<ConversationListItemDto> = emptyList(),
    typingUsers: List<String> = emptyList(),
    viewModel: ConversationViewModel? = null,
    headerContent: (@Composable RowScope.() -> Unit)? = null,
    pinnedMessages: List<org.example.project.dto.PinnedMessageDto> = emptyList(),
    onCreateTaskFromMessage: ((String) -> Unit)? = null
) {
    var searchOpen by rememberSaveable(conversationKey) { mutableStateOf(false) }
    var dragActive by remember(conversationKey) { mutableStateOf(false) }
    val vmState = viewModel?.uiState?.collectAsState()?.value
    val effectivePinned = if (pinnedMessages.isNotEmpty()) pinnedMessages else vmState?.selectedConversation?.pinnedMessages.orEmpty()
    val currentKind = vmState?.selectedConversation?.kind
        ?: ConversationKind.entries.firstOrNull { conversationKey.startsWith("${it.name}:") }
    val supportsMessengerActions = (vmState?.selectedConversation?.id ?: 0L) > 0L
    val isChannelConversation = currentKind == ConversationKind.CHANNEL
    val dropTarget = remember(viewModel, conversationKey, canWrite) {
        object : DragAndDropTarget {
            override fun onDrop(event: DragAndDropEvent): Boolean {
                dragActive = false
                return viewModel?.dropFiles(event) == true
            }

            override fun onEntered(event: DragAndDropEvent) {
                dragActive = true
            }

            override fun onExited(event: DragAndDropEvent) {
                dragActive = false
            }

            override fun onEnded(event: DragAndDropEvent) {
                dragActive = false
            }
        }
    }
    androidx.compose.runtime.DisposableEffect(viewModel, conversationKey, canWrite) {
        val dispose = if (canWrite && viewModel != null) {
            observeClipboardFilePaste(
                onPicked = { viewModel.addPastedFile(it) },
                onError = { viewModel.reportAttachmentError(it) },
                existingFileCount = { viewModel.currentPendingFileCount() },
                existingTotalBytes = { viewModel.currentPendingTotalBytes() }
            )
        } else {
            null
        }
        onDispose { dispose?.invoke() }
    }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(if (dragActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.07f) else Color.Transparent)
            .dragAndDropTarget(
                shouldStartDragAndDrop = { canWrite && viewModel != null },
                target = dropTarget
            )
            .padding(8.dp)
            .onPreviewKeyEvent { event ->
                when {
                    event.type == KeyEventType.KeyDown && event.isCtrlPressed && event.key == Key.F -> {
                        searchOpen = true
                        true
                    }
                    event.type == KeyEventType.KeyDown && event.key == Key.Escape && searchOpen -> {
                        searchOpen = false
                        viewModel?.closeMessageSearch()
                        true
                    }
                    else -> false
                }
            }
    ) {
        if (headerContent != null || viewModel != null) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (headerContent != null) Arrangement.SpaceBetween else Arrangement.End
            ) {
                headerContent?.invoke(this)
                if (headerContent != null && viewModel != null) {
                    Spacer(Modifier.width(8.dp))
                }
                if (viewModel != null) {
                    TextButton(onClick = {
                        val next = !searchOpen
                        searchOpen = next
                        if (!next) viewModel.closeMessageSearch()
                    }) {
                        Text(if (searchOpen) "Скрыть поиск" else "Поиск")
                    }
                }
            }
        }
        if (searchOpen && viewModel != null) {
            ConversationMessageSearch(messages, viewModel)
        }
        var requestedJumpId by remember(conversationKey) { mutableStateOf<Long?>(null) }
        if (effectivePinned.isNotEmpty()) {
            PinnedMessagesBanner(
                pins = effectivePinned,
                canUnpin = canWrite && supportsMessengerActions,
                onJump = { requestedJumpId = it },
                onUnpin = { viewModel?.unpinMessage(it) }
            )
        }
        messages.error?.let { ErrorMessageCard(it, Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
        messages.actionError?.let { ErrorMessageCard(it, Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
        if (messages.actionError == null) {
            vmState?.error?.let { ErrorMessageCard(it, Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
        }

        if (messages.isLoading && messages.messages.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            val listState = remember(conversationKey) { LazyListState(messages.scrollPosition) }
            // Keep the bottom visible when a preview decodes or the composer grows.
            // Never pull a reader back from older messages.
            LaunchedEffect(listState) {
                var pinned = false
                var lastKey: Any? = null
                var previousHeight = 0
                var previousViewport = 0
                snapshotFlow { listState.layoutInfo }.collect { layout ->
                    val last = layout.visibleItemsInfo.lastOrNull()
                    val atEnd = last != null && last.index == layout.totalItemsCount - 1
                    val viewport = layout.viewportEndOffset - layout.afterContentPadding
                    val resized = viewport < previousViewport || (last?.size ?: 0) > previousHeight
                    val overflow = if (last == null) 0 else last.offset + last.size - viewport
                    if (pinned && atEnd && last?.key == lastKey && resized && overflow > 0 &&
                        !listState.isScrollInProgress) {
                        listState.scrollBy(overflow.toFloat())
                    }
                    pinned = atEnd && !listState.canScrollForward
                    lastKey = last?.key
                    previousHeight = last?.size ?: 0
                    previousViewport = viewport
                }
            }
            val initialized = remember(conversationKey) { mutableStateOf(false) }
            var previousMessages by remember(conversationKey) { mutableStateOf(messages.messages) }
            var pendingNewCount by remember(conversationKey) { mutableIntStateOf(0) }
            LaunchedEffect(messages.messages) {
                val old = previousMessages
                val current = messages.messages
                if (!initialized.value && current.isNotEmpty()) {
                    if (messages.scrollPosition == 0) listState.scrollToItem(current.lastIndex)
                    initialized.value = true
                } else if (old.isNotEmpty() && current.isNotEmpty()) {
                    val oldFirstId = old.first().id
                    val oldLastId = old.last().id
                    val prepended = current.indexOfFirst { it.id == oldFirstId }
                    if (current.first().id != oldFirstId && prepended > 0) {
                        listState.scrollToItem(
                            restorePrependAnchor(listState.firstVisibleItemIndex, prepended),
                            listState.firstVisibleItemScrollOffset
                        )
                    } else if (current.size > old.size && current.last().id != oldLastId) {
                        val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                        val own = current.last().author?.userId == currentUserId
                        if (shouldAutoScrollToNew(lastVisible, old.size, own)) {
                            listState.animateScrollToItem(current.lastIndex)
                            pendingNewCount = 0
                        } else {
                            pendingNewCount += current.size - old.size
                        }
                    }
                }
                previousMessages = current
            }
            LaunchedEffect(messages.scrollToMessageId) {
                val target = messages.scrollToMessageId ?: return@LaunchedEffect
                val index = messages.messages.indexOfFirst { it.id == target }
                if (index >= 0) listState.animateScrollToItem(index)
                viewModel?.clearScrollToMessage()
            }
            val focused = androidx.compose.ui.platform.LocalWindowInfo.current.isWindowFocused
            androidx.compose.runtime.DisposableEffect(viewModel, conversationKey, focused) {
                onDispose { viewModel?.updateVisibleRange(null, viewingLatest = false) }
            }
            LaunchedEffect(listState, conversationKey, messages.messages, focused) {
                if (!focused) {
                    viewModel?.updateVisibleRange(null, viewingLatest = false)
                    return@LaunchedEffect
                }
                snapshotFlow {
                    Triple(
                        listState.firstVisibleItemIndex,
                        listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0,
                        listState.layoutInfo.totalItemsCount
                    )
                }.distinctUntilChanged().collect { (firstVisible, lastVisible, totalCount) ->
                    viewModel?.updateScrollPosition(firstVisible)
                    val lastMessageIndex = if (messages.messages.isEmpty()) -1 else lastVisible.coerceAtMost(messages.messages.lastIndex)
                    val lastVisibleMessageId = messages.messages.getOrNull(lastMessageIndex)?.id
                    val viewingLatest = totalCount > 0 && lastVisible >= messages.messages.lastIndex
                    viewModel?.updateVisibleRange(lastVisibleMessageId, viewingLatest)
                }
            }
            val scrollScope = rememberCoroutineScope()
            var localHighlightId by remember(conversationKey) { mutableStateOf<Long?>(null) }
            LaunchedEffect(localHighlightId) {
                if (localHighlightId != null) {
                    kotlinx.coroutines.delay(2_200)
                    localHighlightId = null
                }
            }
            val isAwayFromBottom by remember {
                derivedStateOf {
                    val info = listState.layoutInfo
                    val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
                    info.totalItemsCount > 0 && lastVisible < info.totalItemsCount - 2
                }
            }
            LaunchedEffect(isAwayFromBottom, pendingNewCount) {
                if (!isAwayFromBottom && pendingNewCount > 0) {
                    pendingNewCount = 0
                }
            }
            val jumpToMessage: (Long) -> Unit = { targetId ->
                val targetIdx = messages.messages.indexOfFirst { it.id == targetId }
                if (targetIdx >= 0) {
                    scrollScope.launch {
                        listState.animateScrollToItem(targetIdx)
                        localHighlightId = targetId
                    }
                } else {
                    viewModel?.scrollToSearchResult(targetId)
                }
            }
            LaunchedEffect(requestedJumpId) {
                val targetId = requestedJumpId ?: return@LaunchedEffect
                jumpToMessage(targetId)
                requestedJumpId = null
            }
            Box(Modifier.fillMaxWidth().weight(1f).clipToBounds()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(top = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(messages.messages, key = { it.id }) { message ->
                        val index = messages.messages.indexOfFirst { it.id == message.id }
                        val previous = messages.messages.getOrNull(index - 1)
                        val sameDay = previous?.createdAt?.substringBefore('T') == message.createdAt.substringBefore('T')
                        val groupEnabled = org.example.project.ui.main.UserPreferencesStore.state.collectAsState().value.groupChatMessages
                        val grouped = groupEnabled &&
                            sameDay &&
                            previous?.type == ChatMessageType.USER &&
                            message.type == ChatMessageType.USER &&
                            previous.author?.userId != null &&
                            previous.author?.userId == message.author?.userId
                        if (!sameDay) {
                            MessageDateSeparator(message.createdAt.substringBefore('T'))
                        }
                        if (messages.firstUnreadMessageId == message.id) FirstUnreadDivider()
                        if (!grouped && sameDay && previous != null) {
                            Spacer(Modifier.size(6.dp))
                        }
                        when (message.type) {
                            ChatMessageType.SYSTEM -> ConversationSystemEvent(message)
                            ChatMessageType.USER -> ConversationMessageItem(
                                message = message,
                                currentUserId = currentUserId,
                                canWrite = canWrite,
                                grouped = grouped,
                                locallyHighlighted = localHighlightId == message.id,
                                messages = messages,
                                onDownloadAttachment = onDownloadAttachment,
                                onOpenTask = onOpenTask,
                                onJumpToMessage = jumpToMessage,
                                onCreateTaskFromMessage = onCreateTaskFromMessage,
                                supportsMessengerActions = supportsMessengerActions,
                                isChannelConversation = isChannelConversation,
                                sourceKind = currentKind,
                                viewModel = viewModel,
                                forwardTargets = forwardTargets
                            )
                        }
                    }
                    if (messages.hasMoreNewer) {
                        item(key = "load-more") {
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                TextButton(onClick = onLoadMore, enabled = !messages.isLoadingMore) {
                                    Text(if (messages.isLoadingMore) "Загрузка…" else "Загрузить следующие сообщения")
                                }
                            }
                        }
                    }
                    if (messages.messages.isEmpty()) {
                        item(key = "empty") {
                            Text(
                                text = if (canWrite) "Сообщений пока нет. Напишите первым" else "Сообщений пока нет",
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }
                }
                if (pendingNewCount > 0 || isAwayFromBottom) {
                    Surface(
                        onClick = {
                            if (messages.messages.isNotEmpty()) {
                                scrollScope.launch { listState.animateScrollToItem(messages.messages.lastIndex) }
                            }
                            pendingNewCount = 0
                        },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 14.dp)
                            .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
                            .semantics { contentDescription = "К новым сообщениям" },
                        shape = RoundedCornerShape(20.dp),
                        color = if (pendingNewCount > 0) Brand.Blue else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = if (pendingNewCount > 0) Color.White else MaterialTheme.colorScheme.onSurface,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = if (pendingNewCount > 0) 12.dp else 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            androidx.compose.material3.Text("↓", style = MaterialTheme.typography.titleMedium)
                            if (pendingNewCount > 0) {
                                androidx.compose.material3.Text(
                                    text = "$pendingNewCount",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }
                }
            }
        }

        if (typingUsers.isNotEmpty()) {
            Text(
                text = typingUsers.joinToString(", ") + if (typingUsers.size == 1) " печатает…" else " печатают…",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }

        messages.sendError?.let {
            ErrorMessageCard(it, Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
            if (canWrite) TextButton(onClick = onSend, enabled = !messages.isSending) { Text("Повторить") }
        }
        messages.downloadError?.let { ErrorMessageCard(it, Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) }
        messages.attachmentPickerError?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 12.dp))
        }

        if (!canWrite) {
            Surface(
                modifier = Modifier.fillMaxWidth().padding(8.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Text(readOnlyHint, Modifier.padding(12.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            ConversationComposer(
                state = messages,
                participants = participants,
                onDraftChange = onDraftChange,
                onSend = onSend,
                onPickFile = onPickFile,
                viewModel = viewModel,
                onClearFile = onClearFile,
                supportsMessengerActions = supportsMessengerActions
            )
        }
    }

    if (viewModel != null && vmState?.activeThreadRoot != null) {
        ThreadDrawerDialog(
            rootMessage = vmState.activeThreadRoot,
            threadMessages = vmState.threadMessages,
            isLoading = vmState.threadLoading,
            canReply = supportsMessengerActions && (canWrite || vmState.selectedConversation?.kind == ConversationKind.CHANNEL),
            error = vmState.threadError,
            onSendReply = { text, onSuccess -> viewModel.sendThreadReply(text, onSuccess) },
            onDismiss = viewModel::closeThread
        )
    }
}

@Composable
private fun ConversationMessageSearch(state: ConversationMessagesUiState, viewModel: ConversationViewModel) {
    var mediaFilter by remember { mutableStateOf("ALL") }
    Column(Modifier.padding(horizontal = 8.dp)) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = viewModel::updateMessageSearchQuery,
            label = { Text("Поиск по сообщениям") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                "ALL" to "Все",
                "FILES" to "Файлы",
                "IMAGES" to "Фото",
                "LINKS" to "Ссылки",
                "POLLS" to "Опросы"
            ).forEach { (key, label) ->
                androidx.compose.material3.FilterChip(
                    selected = mediaFilter == key,
                    onClick = { mediaFilter = key },
                    label = { androidx.compose.material3.Text(label) }
                )
            }
        }
        state.searchError?.let { ErrorMessageCard(it) }
        if (state.searchLoading) Text("Поиск…")
        val queryTrimmed = state.searchQuery.trim()
        val matchesQuery: (ConversationMessageDto) -> Boolean = { msg ->
            queryTrimmed.isEmpty() ||
                msg.content.contains(queryTrimmed, ignoreCase = true) ||
                (msg.author?.fullName?.contains(queryTrimmed, ignoreCase = true) == true)
        }
        val filteredResults = when (mediaFilter) {
            "FILES" -> state.messages.filter { it.attachments.isNotEmpty() && matchesQuery(it) }
            "IMAGES" -> state.messages.filter { m -> m.attachments.any { isPreviewableImage(it.mimeType, it.sizeBytes) } && matchesQuery(m) }
            "LINKS" -> state.messages.filter { (it.content.contains("http://") || it.content.contains("https://")) && matchesQuery(it) }
            "POLLS" -> state.messages.filter { it.poll != null && matchesQuery(it) }
            else -> state.searchResults
        }
        if ((state.searchQuery.isNotBlank() || mediaFilter != "ALL") && !state.searchLoading) {
            if (filteredResults.isEmpty()) Text("Ничего не найдено.")
            Column(Modifier.heightIn(max = 180.dp).verticalScroll(rememberScrollState())) {
                filteredResults.forEach { result ->
                    androidx.compose.material3.Text(
                        "${result.author?.fullName ?: "Неизвестный автор"} · ${chatSnippet(result.content, 100)}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clickable {
                            viewModel.scrollToSearchResult(result.id)
                        }.padding(4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationComposer(
    state: ConversationMessagesUiState,
    participants: List<ConversationMemberDto>,
    onDraftChange: (String) -> Unit,
    onSend: () -> Unit,
    onPickFile: () -> Unit,
    viewModel: ConversationViewModel?,
    onClearFile: () -> Unit,
    supportsMessengerActions: Boolean = false
) {
    val editingMessage = state.messages.find { it.id == state.editingMessageId }
    val reply = state.messages.find { it.id == state.replyToMessageId }
    if (editingMessage != null) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.tertiaryContainer
        ) {
            Column(Modifier.fillMaxWidth().padding(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Редактирование сообщения",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { viewModel?.cancelEditingMessage() }) { Text("Отмена") }
                }
                Text(
                    text = "Исходный текст:",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer
                )
                Text(
                    text = editingMessage.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 96.dp).verticalScroll(rememberScrollState())
                )
            }
        }
    } else if (reply != null) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.secondaryContainer
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Ответ: ${reply.author?.fullName ?: "Неизвестный автор"} · ${chatSnippet(reply.content)}",
                    Modifier.weight(1f).padding(8.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                TextButton(onClick = { viewModel?.setReplyToMessageId(null) }) { Text("Отмена") }
            }
        }
    }
    val options = participants.map { UserOptionDto(it.userId, it.fullName) }
    val suggestions = mentionSuggestions(options, state.draft).take(5)
    if (suggestions.isNotEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(vertical = 4.dp)) {
                suggestions.forEach { user ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onDraftChange(insertMention(state.draft, user.fullName)) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Avatar(name = user.fullName, size = 24.dp)
                        androidx.compose.material3.Text(user.fullName, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
    }
    if (editingMessage == null && state.pendingFiles.isNotEmpty()) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            state.pendingFiles.forEach { file ->
                androidx.compose.runtime.key(file.bytes) {
                    PendingAttachmentRow(
                        file,
                        enabled = !state.isSending,
                        onRemove = { viewModel?.removePendingFile(file) ?: onClearFile() }
                    )
                }
            }
        }
    }
    val canSubmit = if (editingMessage != null) {
        state.draft.isNotBlank() && !state.isSending
    } else {
        (state.draft.isNotBlank() || state.pendingFiles.isNotEmpty()) && !state.isSending
    }
    val prefs by org.example.project.ui.main.UserPreferencesStore.state.collectAsState()
    Row(
        modifier = Modifier.fillMaxWidth().padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        OutlinedTextField(
            value = state.draft,
            onValueChange = onDraftChange,
            label = { androidx.compose.material3.Text("Сообщение") },
            placeholder = {
                androidx.compose.material3.Text(
                    text = when {
                        editingMessage != null -> "Изменить сообщение (${if (prefs.sendMessageOnEnter) "Enter" else "Ctrl+Enter"} — сохранить)"
                        prefs.sendMessageOnEnter -> "Enter — отправить, Shift+Enter — новая строка"
                        else -> "Ctrl+Enter — отправить"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            minLines = 1,
            maxLines = 4,
            modifier = Modifier.weight(1f).onPreviewKeyEvent { event ->
                when {
                    prefs.sendMessageOnEnter && event.type == KeyEventType.KeyDown && event.key == Key.Enter && !event.isShiftPressed -> {
                        if (canSubmit) onSend()
                        true
                    }
                    event.type == KeyEventType.KeyDown && event.isCtrlPressed && event.key == Key.Enter -> {
                        if (canSubmit) onSend()
                        true
                    }
                    event.type == KeyEventType.KeyDown && event.key == Key.Escape && editingMessage != null -> {
                        viewModel?.cancelEditingMessage()
                        true
                    }
                    event.type == KeyEventType.KeyDown && event.key == Key.Escape && state.replyToMessageId != null -> {
                        viewModel?.setReplyToMessageId(null)
                        true
                    }
                    else -> false
                }
            }
        )
        IconButton(
            onClick = onPickFile,
            enabled = editingMessage == null && !state.isSending,
            modifier = Modifier.size(40.dp).semantics { contentDescription = "Прикрепить файлы" }
        ) {
            ErpIcon(
                glyph = ErpIconGlyph.Attachment,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        var pollDialogOpen by remember { mutableStateOf(false) }
        var scheduleDialogOpen by remember { mutableStateOf(false) }
        if (viewModel != null && supportsMessengerActions && editingMessage == null) {
            IconButton(
                onClick = { pollDialogOpen = true },
                enabled = !state.isSending,
                modifier = Modifier.size(40.dp).semantics { contentDescription = "Создать опрос" }
            ) {
                ErpIcon(
                    glyph = ErpIconGlyph.Grid,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
            IconButton(
                onClick = {
                    viewModel.loadScheduled()
                    scheduleDialogOpen = true
                },
                enabled = !state.isSending,
                modifier = Modifier.size(40.dp).semantics { contentDescription = "Отложенное или тихое сообщение" }
            ) {
                ErpIcon(
                    glyph = ErpIconGlyph.Clock,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        if (pollDialogOpen && viewModel != null && supportsMessengerActions) {
            CreatePollDialog(
                onDismiss = { pollDialogOpen = false },
                onCreate = viewModel::createPoll
            )
        }
        if (scheduleDialogOpen && viewModel != null && supportsMessengerActions) {
            val convUiState by viewModel.uiState.collectAsState()
            ScheduleMessageDialog(
                initialContent = state.draft,
                scheduledMessages = convUiState.scheduledMessages,
                onSchedule = viewModel::scheduleMessage,
                onDismiss = { scheduleDialogOpen = false }
            )
        }
        Button(onClick = onSend, enabled = canSubmit) {
            Text(
                when {
                    state.isSending && editingMessage != null -> "Сохранение…"
                    state.isSending -> "Отправка…"
                    editingMessage != null -> "Сохранить"
                    else -> "Отправить"
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConversationMessageItem(
    message: ConversationMessageDto,
    currentUserId: Long,
    canWrite: Boolean,
    grouped: Boolean = false,
    locallyHighlighted: Boolean = false,
    messages: ConversationMessagesUiState,
    onDownloadAttachment: (AttachmentDto) -> Unit,
    onOpenTask: (Long) -> Unit = {},
    onJumpToMessage: (Long) -> Unit = {},
    onCreateTaskFromMessage: ((String) -> Unit)? = null,
    supportsMessengerActions: Boolean = false,
    isChannelConversation: Boolean = false,
    sourceKind: ConversationKind? = null,
    viewModel: ConversationViewModel?,
    forwardTargets: List<ConversationListItemDto>
) {
    val own = message.author?.userId == currentUserId
    var reactionPicker by remember(message.id) { mutableStateOf(false) }
    var actionsOpen by remember(message.id) { mutableStateOf(false) }
    var revoking by remember(message.id) { mutableStateOf(false) }
    var forwarding by remember(message.id) { mutableStateOf(false) }
    var copiedNotice by remember(message.id) { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current
    val hoverSource = remember { MutableInteractionSource() }
    val hovered by hoverSource.collectIsHoveredAsState()
    LaunchedEffect(copiedNotice) {
        if (copiedNotice) {
            kotlinx.coroutines.delay(1_400)
            copiedNotice = false
        }
    }
    val highlighted = locallyHighlighted || messages.highlightedMessageId == message.id
    val bubbleShape = RoundedCornerShape(
        topStart = if (grouped && !own) 8.dp else 20.dp,
        topEnd = if (grouped && own) 8.dp else 20.dp,
        bottomEnd = if (own) 6.dp else 20.dp,
        bottomStart = if (own) 20.dp else 6.dp
    )
    val bubbleBrush = when {
        highlighted -> SolidColor(MaterialTheme.colorScheme.tertiaryContainer)
        own -> SolidColor(Brand.Blue)
        else -> SolidColor(MaterialTheme.colorScheme.surfaceContainerLowest)
    }
    val contentColor = when {
        highlighted -> MaterialTheme.colorScheme.onTertiaryContainer
        own -> Color.White
        else -> MaterialTheme.colorScheme.onSurface
    }
    val isReadByOthers = message.readByCount > 0 ||
        messages.readCursors.any { (userId, cursor) -> userId != currentUserId && cursor >= message.id }
    val status = buildString {
        append(message.createdAt.substringAfter('T').take(5))
        if (message.isSilent) append(" · 🔇 тихо")
        if (message.editedAt != null) append(" · изменено")
        if (copiedNotice) append(" · текст скопирован")
        if (own && message.revokedAt == null) {
            append(if (isReadByOthers) " · прочитано" else " · доставлено")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .hoverable(hoverSource),
        horizontalArrangement = if (own) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        if (!own) {
            if (!grouped) {
                Avatar(message.author?.fullName ?: "Неизвестный автор", size = 32.dp)
            } else {
                Spacer(Modifier.width(32.dp))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .widthIn(max = 592.dp),
            horizontalAlignment = if (own) Alignment.End else Alignment.Start
        ) {
            if (!own && !grouped) {
                Text(
                    text = message.author?.fullName ?: "Неизвестный автор",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp)
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val canOpenThread = supportsMessengerActions && (canWrite || isChannelConversation)
                val actionsMenuButton: @Composable () -> Unit = {
                    if (message.revokedAt == null && (canWrite || canOpenThread || message.content.isNotBlank())) {
                        Box {
                            IconButton(
                                onClick = { actionsOpen = !actionsOpen },
                                modifier = Modifier
                                    .size(28.dp)
                                    .semantics { contentDescription = "Действия с сообщением" }
                            ) {
                                ErpIcon(
                                    glyph = ErpIconGlyph.MoreHoriz,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                        alpha = if (hovered || actionsOpen) 0.95f else 0.38f
                                    ),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            DropdownMenu(expanded = actionsOpen, onDismissRequest = { actionsOpen = false }) {
                                if (canWrite) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CHAT_REACTION_EMOJIS.forEach { emoji ->
                                            androidx.compose.material3.Text(
                                                text = emoji,
                                                style = MaterialTheme.typography.titleMedium,
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        actionsOpen = false
                                                        viewModel?.toggleReaction(message.id, emoji)
                                                    }
                                                    .padding(horizontal = 5.dp, vertical = 3.dp)
                                            )
                                        }
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    DropdownMenuItem(
                                        text = { androidx.compose.material3.Text("Ответить") },
                                        onClick = {
                                            actionsOpen = false
                                            viewModel?.setReplyToMessageId(message.id)
                                        }
                                    )
                                    if (supportsMessengerActions) {
                                        DropdownMenuItem(
                                            text = { androidx.compose.material3.Text(if (message.isPinned) "Открепить" else "Закрепить") },
                                            onClick = {
                                                actionsOpen = false
                                                if (message.isPinned) viewModel?.unpinMessage(message.id)
                                                else viewModel?.pinMessage(message.id)
                                            }
                                        )
                                    }
                                }
                                if (onCreateTaskFromMessage != null && message.content.isNotBlank()) {
                                    DropdownMenuItem(
                                        text = { androidx.compose.material3.Text("Создать задачу") },
                                        onClick = {
                                            actionsOpen = false
                                            onCreateTaskFromMessage(message.content)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { androidx.compose.material3.Text("Переслать") },
                                    onClick = {
                                        actionsOpen = false
                                        forwarding = true
                                    }
                                )
                                if (canOpenThread) {
                                    DropdownMenuItem(
                                        text = { androidx.compose.material3.Text("Обсудить в ветке") },
                                        onClick = {
                                            actionsOpen = false
                                            viewModel?.openThread(message)
                                        }
                                    )
                                }
                                if (message.content.isNotBlank()) {
                                    DropdownMenuItem(
                                        text = { androidx.compose.material3.Text("Копировать текст") },
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(message.content))
                                            copiedNotice = true
                                            actionsOpen = false
                                        }
                                    )
                                }
                                if (canEditChatMessage(own, canWrite, message.revokedAt != null)) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    if (message.poll == null) {
                                        DropdownMenuItem(
                                            text = { androidx.compose.material3.Text("Изменить") },
                                            onClick = {
                                                actionsOpen = false
                                                viewModel?.startEditingMessage(message)
                                            }
                                        )
                                    }
                                    DropdownMenuItem(
                                        text = { androidx.compose.material3.Text("Удалить", color = MaterialTheme.colorScheme.error) },
                                        onClick = {
                                            actionsOpen = false
                                            revoking = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                if (own) {
                    actionsMenuButton()
                }
                Box(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .widthIn(max = 560.dp)
                        .clip(bubbleShape)
                        .background(bubbleBrush, bubbleShape)
                        .then(
                            if (own || highlighted) Modifier
                            else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, bubbleShape)
                        )
                ) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        message.source?.let { source ->
                            Text(
                                text = "Переслано от: ${source.author?.fullName ?: "неизвестного автора"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.65f),
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }
                        message.replyTo?.let { reply ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { onJumpToMessage(reply.id) },
                                shape = RoundedCornerShape(6.dp),
                                color = contentColor.copy(alpha = 0.08f)
                            ) {
                                androidx.compose.material3.Text(
                                    text = "↩ ${reply.author?.fullName ?: "Неизвестный автор"}: ${reply.contentPreview}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    color = contentColor,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (message.revokedAt != null) {
                            Text(
                                text = "Сообщение удалено",
                                style = MaterialTheme.typography.bodyMedium,
                                color = contentColor.copy(alpha = 0.65f)
                            )
                        } else {
                            val taskLink = parseTaskMessageLink(message.content)
                            val poll = message.poll
                            if (poll != null) {
                                PollMessageCard(
                                    poll = poll,
                                    contentColor = contentColor,
                                    onVote = { optionIds -> viewModel?.votePoll(poll.id, optionIds) }
                                )
                            } else if (taskLink != null) {
                                SharedTaskMessageCard(
                                    link = taskLink,
                                    onClick = { onOpenTask(taskLink.taskId) },
                                    contentColor = contentColor
                                )
                            } else {
                                val ownBubble = own && !highlighted
                                Text(
                                    text = formattedChatText(
                                        content = message.content,
                                        highlight = messages.searchQuery,
                                        codeBackground = if (ownBubble) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                                        codeColor = if (ownBubble) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        highlightBackground = if (ownBubble) Color(0xFFFDE047) else MaterialTheme.colorScheme.tertiaryContainer,
                                        highlightColor = if (ownBubble) Color.Black else MaterialTheme.colorScheme.onTertiaryContainer
                                    ),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = contentColor
                                )
                            }
                            message.attachments.forEach { attachment ->
                                val image = isPreviewableImage(attachment.mimeType, attachment.sizeBytes)
                                if (image) {
                                    LaunchedEffect(attachment.id) { viewModel?.loadImagePreview(attachment) }
                                    messages.imagePreviews[attachment.id]?.let {
                                        DecodedImagePreview(
                                            bytes = it,
                                            modifier = Modifier.align(Alignment.CenterHorizontally),
                                            fileName = attachment.fileName,
                                            onDownload = { onDownloadAttachment(attachment) }
                                        )
                                    }
                                }
                                Surface(
                                    modifier = Modifier.padding(top = 6.dp)
                                        .then(if (image) Modifier.widthIn(max = 360.dp) else Modifier.fillMaxWidth()),
                                    shape = RoundedCornerShape(8.dp),
                                    color = contentColor.copy(alpha = if (own && !highlighted) 0.14f else 0.06f)
                                ) {
                                    AttachmentRow(
                                        attachment = attachment,
                                        isDownloading = messages.downloadingAttachmentId == attachment.id,
                                        onDownload = { onDownloadAttachment(attachment) },
                                        contentColor = contentColor,
                                        actionColor = if (own && !highlighted) Color.White else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        ChatReactionRow(
                            reactions = message.reactions,
                            canWrite = canWrite && message.revokedAt == null,
                            pickerOpen = reactionPicker,
                            onPickerToggle = { reactionPicker = !reactionPicker },
                            onToggle = {
                                viewModel?.toggleReaction(message.id, it)
                                reactionPicker = false
                            },
                            actionColor = if (own && !highlighted) Color.White else MaterialTheme.colorScheme.primary,
                            showAddButton = false
                        )
                        if (message.threadReplyCount > 0 && message.revokedAt == null) {
                            androidx.compose.material3.Text(
                                text = "💬 ${ruPlural(message.threadReplyCount, "ответ", "ответа", "ответов")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (own && !highlighted) Color.White else MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(top = 4.dp, bottom = 2.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { viewModel?.openThread(message) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val statusContent: @Composable () -> Unit = {
                            Text(
                                text = status,
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.72f)
                            )
                        }
                        if (message.readBy.isEmpty()) {
                            statusContent()
                        } else {
                            TooltipBox(
                                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
                                tooltip = {
                                    PlainTooltip {
                                        Column {
                                            Text("Прочитали (${message.readBy.size}):", style = MaterialTheme.typography.labelSmall)
                                            message.readBy.forEach { reader ->
                                                Text(reader.fullName, maxLines = 1)
                                            }
                                        }
                                    }
                                },
                                state = rememberTooltipState()
                            ) {
                                statusContent()
                            }
                        }
                    }
                }
            }
                if (!own) {
                    actionsMenuButton()
                }
            }
        }
    }
    if (revoking) {
        org.example.project.ui.theme.ErpDialog(
            title = "Удалить сообщение?",
            glyph = ErpIconGlyph.Send,
            gradient = org.example.project.ui.theme.Gradients.Sunset,
            width = 460.dp,
            confirmText = "Удалить",
            onConfirm = {
                viewModel?.revokeMessage(message)
                revoking = false
            },

            confirmGradient = org.example.project.ui.theme.Gradients.Danger,

            onDismiss = { revoking = false }
        ) {
            Text("Сообщение будет удалено для всех участников, а на его месте останется отметка об удалении.")
        }
    }
    if (forwarding) {
        val vmState = viewModel?.uiState?.collectAsState()?.value
        LaunchedEffect(viewModel) {
            if (viewModel != null && vmState?.userOptions.isNullOrEmpty()) {
                viewModel.loadUserOptions()
            }
        }
        ForwardConversationDialog(
            message = message,
            targets = forwardTargets,
            userOptions = vmState?.userOptions.orEmpty(),
            currentUserId = currentUserId,
            sourceKind = sourceKind,
            onDismiss = { forwarding = false },
            onForwardChat = { target, onResult ->
                viewModel?.forwardMessage(message, target, onResult) ?: onResult(false, null)
            },
            onForwardUser = { peerId, onResult ->
                viewModel?.forwardToUser(message, peerId, onResult) ?: onResult(false, null)
            },
            onForwardSaved = { onResult ->
                viewModel?.forwardToSavedMessages(message, onResult) ?: onResult(false, null)
            }
        )
    }
}

private sealed interface ForwardSelection {
    data class Chat(val target: ConversationListItemDto) : ForwardSelection
    data class User(val user: UserOptionDto) : ForwardSelection
    data object SavedMessages : ForwardSelection
}

@Composable
private fun ForwardConversationDialog(
    message: ConversationMessageDto,
    targets: List<ConversationListItemDto>,
    userOptions: List<UserOptionDto>,
    currentUserId: Long,
    sourceKind: ConversationKind? = null,
    onDismiss: () -> Unit,
    onForwardChat: (ConversationListItemDto, (Boolean, org.example.project.dto.ApiError?) -> Unit) -> Unit,
    onForwardUser: (Long, (Boolean, org.example.project.dto.ApiError?) -> Unit) -> Unit,
    onForwardSaved: ((Boolean, org.example.project.dto.ApiError?) -> Unit) -> Unit
) {
    var query by remember(message.id) { mutableStateOf("") }
    var selectedKey by remember(message.id) { mutableStateOf<String?>(null) }
    var sending by remember(message.id) { mutableStateOf(false) }
    var error by remember(message.id) { mutableStateOf<org.example.project.dto.ApiError?>(null) }
    val canForwardToDirectOrSaved = sourceKind != ConversationKind.TASK
    val trimmedQuery = query.trim()

    val targetRows = targets
        .filter { target ->
            target.canWrite && (sourceKind == null || (target.kind == ConversationKind.TASK) == (sourceKind == ConversationKind.TASK))
        }
        .map { target ->
            target to target.toConversationDto().displayTitle(currentUserId)
        }
    val hasSavedChat = targetRows.any { (target, _) -> target.isSavedMessages }
    val showSavedQuickOption = canForwardToDirectOrSaved && !hasSavedChat &&
        (trimmedQuery.isEmpty() || "избранное".contains(trimmedQuery, ignoreCase = true) || "заметки".contains(trimmedQuery, ignoreCase = true))

    val existingDirectPeerIds = targets
        .filter { it.kind == ConversationKind.DIRECT && !it.isSavedMessages }
        .flatMap { it.members.map(ConversationMemberDto::userId) }
        .filter { it != currentUserId }
        .toSet()

    val filteredChats = targetRows.filter { (target, title) ->
        trimmedQuery.isEmpty() || title.contains(trimmedQuery, ignoreCase = true) ||
            target.kind.localizedSingularName().contains(trimmedQuery, ignoreCase = true)
    }
    val filteredUsers = if (canForwardToDirectOrSaved) {
        filterEmployeeOptions(
            userOptions.filter { it.id != currentUserId && it.id !in existingDirectPeerIds },
            trimmedQuery
        )
    } else {
        emptyList()
    }

    val selectedOption: ForwardSelection? = when {
        selectedKey == "SAVED" -> ForwardSelection.SavedMessages
        selectedKey?.startsWith("USER:") == true -> {
            val uid = selectedKey?.removePrefix("USER:")?.toLongOrNull()
            filteredUsers.firstOrNull { it.id == uid }?.let(ForwardSelection::User)
        }
        else -> targetRows.firstOrNull { (target, _) ->
            "${target.kind}:${target.id}" == selectedKey
        }?.first?.let(ForwardSelection::Chat)
    }

    org.example.project.ui.theme.ErpDialog(
        title = "Переслать сообщение",
        glyph = ErpIconGlyph.Send,
        gradient = org.example.project.ui.theme.Gradients.Primary,
        width = 580.dp,
        confirmText = if (sending) "Отправка…" else "Переслать",
        onConfirm = {
            val option = selectedOption ?: return@ErpDialog
            sending = true
            error = null
            val handleResult: (Boolean, org.example.project.dto.ApiError?) -> Unit = { ok, err ->
                sending = false
                if (ok) onDismiss() else error = err
            }
            when (option) {
                is ForwardSelection.Chat -> onForwardChat(option.target, handleResult)
                is ForwardSelection.User -> onForwardUser(option.user.id, handleResult)
                ForwardSelection.SavedMessages -> onForwardSaved(handleResult)
            }
        },
        confirmEnabled = selectedOption != null && !sending,
        onDismiss = { if (!sending) onDismiss() }
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                Text(
                    text = "Пересылаемое сообщение",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = chatSnippet(message.content, 140).ifBlank {
                        if (message.attachments.isNotEmpty()) "Вложение" else "Сообщение"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        error?.let { ErrorMessageCard(it, Modifier.padding(top = 8.dp)) }
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Поиск чата или сотрудника") },
            singleLine = true,
            leadingIcon = {
                ErpIcon(ErpIconGlyph.Search, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }, modifier = Modifier.size(36.dp)) {
                        ErpIcon(ErpIconGlyph.Close, modifier = Modifier.size(16.dp))
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp)
        )
        if (!showSavedQuickOption && filteredChats.isEmpty() && filteredUsers.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (targetRows.isEmpty() && userOptions.isEmpty()) {
                        "Нет доступных чатов или сотрудников для пересылки."
                    } else {
                        "Ничего не найдено. Измените запрос."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (showSavedQuickOption) {
                    item(key = "SAVED") {
                        ForwardTargetRow(
                            title = "Избранное",
                            subtitle = "Личные заметки",
                            selected = selectedKey == "SAVED",
                            isSaved = true,
                            onClick = { selectedKey = "SAVED" }
                        )
                    }
                }
                if (filteredChats.isNotEmpty()) {
                    item(key = "hdr-chats") {
                        androidx.compose.material3.Text(
                            text = "Чаты",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp, top = 6.dp, bottom = 2.dp)
                        )
                    }
                    items(filteredChats, key = { (target, _) -> "${target.kind}:${target.id}" }) { (target, title) ->
                        val key = "${target.kind}:${target.id}"
                        ForwardTargetRow(
                            title = title,
                            subtitle = if (target.isSavedMessages) "Личные заметки" else target.kind.localizedSingularName(),
                            selected = key == selectedKey,
                            isSaved = target.isSavedMessages,
                            onClick = { selectedKey = key }
                        )
                    }
                }
                if (filteredUsers.isNotEmpty()) {
                    item(key = "hdr-users") {
                        androidx.compose.material3.Text(
                            text = "Сотрудники",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 2.dp)
                        )
                    }
                    items(filteredUsers, key = { "USER:${it.id}" }) { user ->
                        val key = "USER:${user.id}"
                        ForwardTargetRow(
                            title = user.fullName,
                            subtitle = "Новый личный чат",
                            selected = key == selectedKey,
                            isSaved = false,
                            onClick = { selectedKey = key }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ForwardTargetRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    isSaved: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(8.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isSaved) {
                org.example.project.ui.theme.IconBadge(
                    glyph = ErpIconGlyph.Star,
                    gradient = org.example.project.ui.theme.Gradients.Primary,
                    size = 32.dp,
                    iconSize = 16.dp
                )
            } else {
                Avatar(name = title, size = 32.dp)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                androidx.compose.material3.Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                androidx.compose.material3.Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                if (selected) {
                    ErpIcon(
                        glyph = ErpIconGlyph.CheckCircle,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ConversationSystemEvent(message: ConversationMessageDto) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message.content,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = message.createdAt.substringAfter('T').take(5),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun MessageDateSeparator(date: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(Modifier.weight(1f))
        Text(
            org.example.project.ui.theme.ErpFormat.dateRu(date),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        HorizontalDivider(Modifier.weight(1f))
    }
}

@Composable
private fun FirstUnreadDivider() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
        Text(
            "Непрочитанные",
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        HorizontalDivider(Modifier.weight(1f), color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
internal fun AttachmentRow(
    attachment: AttachmentDto,
    isDownloading: Boolean,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = LocalContentColor.current,
    actionColor: Color = MaterialTheme.colorScheme.primary
) {
    Row(modifier = modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f, fill = false)) {
            Text(attachment.fileName, style = MaterialTheme.typography.labelMedium, color = contentColor,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = formatAttachmentSize(attachment.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.7f)
            )
        }
        TextButton(
            onClick = onDownload,
            enabled = !isDownloading,
            colors = ButtonDefaults.textButtonColors(contentColor = actionColor)
        ) {
            Text(if (isDownloading) "Скачивание…" else "Скачать")
        }
    }
}
