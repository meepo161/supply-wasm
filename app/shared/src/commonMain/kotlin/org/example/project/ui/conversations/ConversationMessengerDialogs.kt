package org.example.project.ui.conversations

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import org.example.project.ui.theme.SelectableText as Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.example.project.dto.ConversationAiSummaryDto
import org.example.project.dto.ConversationMessageDto
import org.example.project.dto.ConversationPollDto
import org.example.project.dto.PinnedMessageDto
import org.example.project.ui.projects.ErrorMessageCard
import org.example.project.dto.UserPresenceStatus
import org.example.project.ui.theme.Avatar
import org.example.project.ui.theme.Brand
import org.example.project.ui.theme.Button
import org.example.project.ui.theme.ErpDialog
import org.example.project.ui.theme.ErpFormat
import org.example.project.ui.theme.ErpIconButton
import org.example.project.ui.theme.ErpIconGlyph
import org.example.project.ui.theme.Gradients
import org.example.project.ui.theme.IconBadge
import org.example.project.ui.theme.LocalBrandPalette
import org.example.project.ui.theme.OutlinedTextField
import org.example.project.ui.theme.PillBadge
import org.example.project.ui.theme.SoftButton
import org.example.project.ui.theme.TextButton

@Composable
fun PinnedMessagesBanner(
    pins: List<PinnedMessageDto>,
    canUnpin: Boolean,
    onJump: (Long) -> Unit,
    onUnpin: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    if (pins.isEmpty()) return
    var index by remember(pins.size) { mutableIntStateOf(0) }
    val safeIndex = index.coerceIn(0, pins.lastIndex)
    val pin = pins[safeIndex]
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onJump(pin.messageId) },
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(28.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(2.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (pins.size > 1) "Закреплено (${safeIndex + 1} из ${pins.size})" else "Закреплённое сообщение",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = listOfNotNull(
                        pin.authorName?.takeIf { it.isNotBlank() },
                        pin.contentPreview.takeIf { !it.isNullOrBlank() }
                    ).joinToString(": "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (pins.size > 1) {
                TextButton(onClick = { index = (safeIndex + 1) % pins.size }) {
                    Text("Следующее")
                }
            }
            if (canUnpin) {
                TextButton(onClick = { onUnpin(pin.messageId) }) {
                    Text("Открепить")
                }
            }
        }
    }
}

@Composable
fun PollMessageCard(
    poll: ConversationPollDto,
    contentColor: Color,
    onVote: (List<Long>) -> Unit
) {
    val total = poll.totalVotes.coerceAtLeast(1)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = poll.question,
            style = MaterialTheme.typography.titleSmall,
            color = contentColor,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = buildString {
                append(if (poll.isAnonymous) "Анонимный опрос" else "Открытый опрос")
                if (poll.isMultiple) append(" · несколько вариантов")
                if (poll.closed) append(" · завершён")
                append(" · ${ruPlural(poll.totalVotes, "голос", "голоса", "голосов")}")
            },
            style = MaterialTheme.typography.labelSmall,
            color = contentColor.copy(alpha = 0.72f)
        )
        poll.options.forEach { option ->
            val fraction = if (poll.totalVotes == 0) 0f else option.votesCount.toFloat() / total.toFloat()
            val percent = (fraction * 100).toInt()
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(enabled = !poll.closed) {
                        val nextIds = if (poll.isMultiple) {
                            val current = poll.options.filter { it.votedByMe }.map { it.id }
                            if (option.id in current) current - option.id else current + option.id
                        } else {
                            listOf(option.id)
                        }
                        if (nextIds.isNotEmpty()) onVote(nextIds)
                    },
                shape = RoundedCornerShape(8.dp),
                color = if (option.votedByMe) contentColor.copy(alpha = 0.2f) else contentColor.copy(alpha = 0.08f)
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = (if (option.votedByMe) "✓ " else "") + option.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = contentColor,
                            fontWeight = if (option.votedByMe) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$percent% (${option.votesCount})",
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.85f)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    val selectedBarColor = if (contentColor == Color.White) {
                        contentColor
                    } else {
                        MaterialTheme.colorScheme.tertiary
                    }
                    LinearProgressIndicator(
                        progress = { fraction },
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                        color = if (option.votedByMe) selectedBarColor else contentColor.copy(alpha = 0.65f),
                        trackColor = contentColor.copy(alpha = 0.14f)
                    )
                }
            }
        }
    }
}

@Composable
fun CreatePollDialog(
    onDismiss: () -> Unit,
    onCreate: (question: String, options: List<String>, isAnonymous: Boolean, isMultiple: Boolean) -> Unit
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    var isAnonymous by remember { mutableStateOf(false) }
    var isMultiple by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    val trimmedQuestion = question.trim()
    val nonEmptyOptions = options.map { it.trim() }.filter { it.isNotEmpty() }
    val cleanOptions = nonEmptyOptions.distinct()
    val hasDuplicates = nonEmptyOptions.size != cleanOptions.size
    val valid = trimmedQuestion.isNotEmpty() && cleanOptions.size >= 2 && !hasDuplicates

    ErpDialog(
        title = "Создать опрос",
        glyph = ErpIconGlyph.Sparkle,
        gradient = Gradients.Ocean,
        width = 520.dp,
        confirmText = "Опубликовать",
        confirmEnabled = valid,
        onConfirm = {
            val q = question.trim()
            val trimmed = options.map { it.trim() }.filter { it.isNotEmpty() }
            val unique = trimmed.distinct()
            when {
                q.isEmpty() -> validationError = "Введите вопрос опроса."
                trimmed.size != unique.size -> validationError = "Удалите или измените повторяющиеся варианты."
                unique.size < 2 -> validationError = "Укажите минимум 2 различных варианта ответа."
                else -> {
                    validationError = null
                    onCreate(q, unique, isAnonymous, isMultiple)
                    onDismiss()
                }
            }
        },
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = question,
            onValueChange = {
                question = it
                validationError = null
            },
            label = { Text("Вопрос") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text("Варианты ответа", style = MaterialTheme.typography.labelMedium)
        options.forEachIndexed { idx, value ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = value,
                    onValueChange = {
                        options[idx] = it
                        validationError = null
                    },
                    label = { Text("Вариант ${idx + 1}") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                if (options.size > 2) {
                    TextButton(
                        onClick = {
                            options.removeAt(idx)
                            validationError = null
                        }
                    ) { Text("Удалить") }
                }
            }
        }
        if (options.size < 8) {
            TextButton(onClick = { options.add("") }, modifier = Modifier.padding(top = 4.dp)) {
                Text("+ Добавить вариант")
            }
        }
        val errorMessage = validationError ?: if (hasDuplicates) "Варианты ответа не должны повторяться." else null
        errorMessage?.let { msg ->
            Text(
                text = msg,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { isAnonymous = !isAnonymous }
        ) {
            Checkbox(checked = isAnonymous, onCheckedChange = { isAnonymous = it })
            Text("Анонимное голосование", style = MaterialTheme.typography.bodySmall)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { isMultiple = !isMultiple }
        ) {
            Checkbox(checked = isMultiple, onCheckedChange = { isMultiple = it })
            Text("Разрешить несколько вариантов", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun ThreadDrawerDialog(
    rootMessage: ConversationMessageDto,
    threadMessages: List<ConversationMessageDto>,
    isLoading: Boolean,
    canReply: Boolean,
    error: org.example.project.dto.ApiError? = null,
    onSendReply: (String, onSuccess: () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember(rootMessage.id) { mutableStateOf("") }
    val scheme = MaterialTheme.colorScheme
    val palette = LocalBrandPalette.current
    val isRootRevoked = rootMessage.revokedAt != null

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val inset = if (maxWidth < 600.dp) 12.dp else 22.dp
            Surface(
                modifier = Modifier
                    .padding(horizontal = inset, vertical = 12.dp)
                    .widthIn(max = 620.dp)
                    .fillMaxWidth()
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                            onDismiss()
                            true
                        } else {
                            false
                        }
                    },
                shape = RoundedCornerShape(12.dp),
                color = palette.glassOverlay,
                tonalElevation = 0.dp,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, scheme.outlineVariant)
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(scheme.surface)
                            .padding(start = 20.dp, end = 12.dp, top = 14.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconBadge(ErpIconGlyph.Send, gradient = Gradients.Primary, size = 32.dp, iconSize = 16.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ветка обсуждения",
                                style = MaterialTheme.typography.titleLarge,
                                color = scheme.onSurface
                            )
                            Text(
                                text = "${rootMessage.author?.fullName ?: "Неизвестный автор"} · ${ErpFormat.dateTimeRu(rootMessage.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        ErpIconButton(
                            glyph = ErpIconGlyph.Close,
                            contentDescription = "Закрыть",
                            onClick = onDismiss
                        )
                    }
                    HorizontalDivider(color = scheme.outlineVariant)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .heightIn(max = 620.dp)
                            .padding(horizontal = inset, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = scheme.surfaceContainerLow
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 140.dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(12.dp)
                            ) {
                                if (isRootRevoked) {
                                    Text(
                                        text = "Сообщение удалено",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = scheme.onSurfaceVariant
                                    )
                                } else {
                                    Text(
                                        text = formattedChatText(rootMessage.content),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = scheme.onSurface
                                    )
                                }
                            }
                        }
                        HorizontalDivider()
                        if (isLoading) {
                            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        } else {
                            val replies = threadMessages.filter { it.id != rootMessage.id }
                            if (replies.isEmpty()) {
                                Text(
                                    if (canReply && !isRootRevoked) "Ответов пока нет. Напишите первым" else "Ответов пока нет",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = scheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f, fill = false)
                                        .heightIn(max = 260.dp)
                                        .verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    replies.forEach { reply ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Avatar(name = reply.author?.fullName ?: "?", size = 26.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        reply.author?.fullName ?: "Неизвестный автор",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        reply.createdAt.substringAfter('T').take(5),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = scheme.onSurfaceVariant
                                                    )
                                                }
                                                if (reply.revokedAt != null) {
                                                    Text(
                                                        text = "Сообщение удалено",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = scheme.onSurfaceVariant
                                                    )
                                                } else {
                                                    Text(
                                                        text = formattedChatText(reply.content),
                                                        style = MaterialTheme.typography.bodySmall
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        error?.let {
                            ErrorMessageCard(it, Modifier.fillMaxWidth().padding(bottom = 4.dp))
                        }
                        if (!isRootRevoked && canReply) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = draft,
                                    onValueChange = { draft = it },
                                    label = { Text("Ответ в ветку") },
                                    placeholder = { Text("Напишите ответ…") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .onPreviewKeyEvent { ev ->
                                            if (ev.type == KeyEventType.KeyDown && ev.key == Key.Escape) {
                                                onDismiss()
                                                true
                                            } else if (ev.type == KeyEventType.KeyDown && ev.key == Key.Enter && draft.isNotBlank()) {
                                                onSendReply(draft) { draft = "" }
                                                true
                                            } else false
                                        }
                                )
                                Button(
                                    onClick = {
                                        if (draft.isNotBlank()) {
                                            onSendReply(draft) { draft = "" }
                                        }
                                    },
                                    enabled = draft.isNotBlank()
                                ) {
                                    Text("Отправить")
                                }
                            }
                        }
                    }

                    HorizontalDivider(color = scheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(scheme.surfaceContainerLow)
                            .padding(horizontal = inset, vertical = 12.dp),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SoftButton(text = "Закрыть", onClick = onDismiss)
                    }
                }
            }
        }
    }
}

@Composable
fun ScheduleMessageDialog(
    initialContent: String,
    scheduledMessages: List<ConversationMessageDto>,
    onSchedule: (content: String, scheduledAtIso: String?, isSilent: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var content by remember { mutableStateOf(initialContent) }
    var scheduledAt by remember { mutableStateOf("") }
    var isSilent by remember { mutableStateOf(false) }

    ErpDialog(
        title = "Отправка и планирование",
        subtitle = "Отправка без звука или по расписанию (ISO-8601)",
        glyph = ErpIconGlyph.Clock,
        gradient = Gradients.Ocean,
        width = 560.dp,
        confirmText = if (scheduledAt.isBlank()) "Отправить без звука" else "Запланировать",
        confirmEnabled = content.isNotBlank(),
        onConfirm = {
            onSchedule(content, scheduledAt.trim().takeIf { it.isNotBlank() }, isSilent || scheduledAt.isBlank())
            onDismiss()
        },
        onDismiss = onDismiss
    ) {
        OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            label = { Text("Текст сообщения *") },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = scheduledAt,
            onValueChange = { scheduledAt = it },
            label = { Text("Время отправки (ISO-8601)") },
            placeholder = { Text("2026-11-27T09:00:00+03:00, пусто = сразу") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Checkbox(checked = isSilent, onCheckedChange = { isSilent = it })
            Text("Отправить тихо (без звукового уведомления)", style = MaterialTheme.typography.bodySmall)
        }
        if (scheduledMessages.isNotEmpty()) {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text("Запланированные сообщения (${scheduledMessages.size})", style = MaterialTheme.typography.labelMedium)
            scheduledMessages.forEach { msg ->
                Text(
                    text = "• ${msg.scheduledAt ?: "—"} — ${msg.content.take(80)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
    }
}

@Composable
fun ConversationAiSummaryDialog(
    summary: ConversationAiSummaryDto?,
    isLoading: Boolean,
    onCreateTaskFromAction: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ErpDialog(
        title = "ИИ-сводка обсуждения",
        subtitle = "Ключевые тезисы и выявленные поручения",
        glyph = ErpIconGlyph.Sparkle,
        gradient = Gradients.Aurora,
        width = 580.dp,
        onDismiss = onDismiss
    ) {
        if (isLoading) {
            Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else if (summary != null) {
            Text(summary.summary, style = MaterialTheme.typography.bodyMedium)
            if (summary.actionItems.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))
                Text(
                    "Потенциальные задачи из переписки (${summary.actionItems.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    summary.actionItems.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(8.dp))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(item, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                            SoftButton(
                                text = "Создать задачу",
                                onClick = {
                                    onCreateTaskFromAction(item)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

fun UserPresenceStatus.localizedLabel(): String = when (this) {
    UserPresenceStatus.ONLINE -> "В сети"
    UserPresenceStatus.AWAY -> "Отошёл"
    UserPresenceStatus.DND -> "Не беспокоить"
    UserPresenceStatus.OFFLINE -> "Не в сети"
}

fun UserPresenceStatus.dotColor(): Color = when (this) {
    UserPresenceStatus.ONLINE -> Brand.Teal
    UserPresenceStatus.AWAY -> Brand.Amber
    UserPresenceStatus.DND -> Brand.Rose
    UserPresenceStatus.OFFLINE -> Color.Gray
}
