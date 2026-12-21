@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package org.example.project.ui.projects

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import org.example.project.ui.attachments.AttachmentsSection
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.project.dto.*
import org.example.project.ui.theme.*

@Composable
internal fun ChooseContractProject(
    eligible: List<ProjectDto>,
    state: ContractBoardState
) {
    ErpDialog(
        title = "Выбор проекта",
        subtitle = "Выберите открытый проект или черновик для добавления в график договоров.",
        onDismiss = { state.show(null) },
        width = 560.dp,
        dismissText = "Закрыть"
    ) {
        if (eligible.isEmpty()) {
            Text(
                text = "Нет доступных проектов для добавления в график.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            var query by remember { mutableStateOf("") }
            val matches = eligible.filter { project ->
                listOfNotNull(project.number, project.name, project.customer).any {
                    it.contains(query.trim(), ignoreCase = true)
                }
            }
            if (eligible.size > 5)
                ErpTextField(query, { query = it }, "Проект или заказчик", Modifier.fillMaxWidth())
            if (matches.isEmpty()) Text("Проекты не найдены")
            LazyColumn(
                modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(matches, key = { it.id }) { project ->
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().clickable {
                            state.show(ScheduleDialog.Configure(project, null))
                        }
                    ) {
                        Text(
                            text = "${project.number} · ${project.name}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        project.customer?.takeIf { it.isNotBlank() }?.let { customer ->
                            Text(
                                text = customer,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ContractSettingsDialog(
    project: ProjectDto,
    schedule: ContractScheduleDto?,
    state: ContractBoardState
) {
    val existing = schedule?.settings
    var number by remember(project.id, existing) { mutableStateOf(existing?.number.orEmpty()) }
    var start by remember(project.id, existing) {
        mutableStateOf(existing?.start.orEmpty())
    }
    var due by remember(project.id, existing) {
        mutableStateOf(existing?.due.orEmpty())
    }
    var startValid by remember { mutableStateOf(true) }
    var dueValid by remember { mutableStateOf(true) }
    var warningDays by remember(project.id, existing) {
        mutableStateOf((existing?.warningDays ?: DEFAULT_CONTRACT_WARNING).toString())
    }
    var automatic by remember(project.id, existing) { mutableStateOf(existing?.automatic ?: false) }
    var comment by remember(project.id, existing) { mutableStateOf(existing?.comment.orEmpty()) }
    var reason by remember(project.id, existing) { mutableStateOf("") }

    var leadId by remember { mutableStateOf(existing?.leadId ?: project.ownerId) }
    val norms = remember { (existing?.percentages ?: contractNorms).map { it.toString() }.toMutableStateList() }
    val percentages = norms.map { it.toIntOrNull() ?: -1 }
    val validNorms = percentages.first() >= 0 && percentages.zipWithNext().all { it.first < it.second }
    val replan = existing != null && (existing.start != start || existing.due != due || existing.percentages != percentages)
    val canSubmit = startValid && dueValid && number.isNotBlank() && start.isNotBlank() && due >= start && !state.busy &&
        validNorms && (warningDays.toIntOrNull() ?: -1) in 0..365 && (!replan || reason.isNotBlank())

    ErpDialog(
        title = if (existing == null) "Добавить договор в график" else "Настройки договора ${existing.number}",
        subtitle = project.name,
        onDismiss = { state.show(null) },
        confirmText = if (existing == null) "Сохранить" else "Обновить",
        confirmEnabled = canSubmit,
        dismissText = "Отмена",
        onConfirm = {
            state.save(
                id = project.id,
                settings = ContractSettings(
                    number = number.trim(),
                    leadId = leadId,
                    start = start.trim(),
                    due = due.trim(),
                    percentages = percentages,
                    warningDays = warningDays.toInt(),
                    automatic = automatic,
                    comment = comment.trim(),
                    version = schedule?.version,
                    reason = reason.trim()
                )
            )
        },
        width = 710.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            ErpTextField(number, { number = it.take(100) }, "Номер договора", modifier = Modifier.fillMaxWidth(),
                enabled = schedule?.points?.none { it.actual != null } != false)
            Text("Ведущий", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                project.members.forEach { member ->
                    ErpFilterChip(leadId == member.userId, { leadId = member.userId }, { Text(member.fullName) })
                }
            }
            ErpDateField(start, { start = it }, "Дата договора", Modifier.fillMaxWidth(),
                enabled = schedule == null || schedule.next != null, onValidityChange = { startValid = it })
            ErpDateField(due, { due = it }, "Срок сдачи", Modifier.fillMaxWidth(),
                enabled = schedule == null || schedule.next != null, onValidityChange = { dueValid = it })
            if (due.isNotBlank() && due < start) Text("Срок сдачи должен быть не раньше даты договора", color = MaterialTheme.colorScheme.error)
            Text("Контрольные точки, % от срока договора", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                norms.forEachIndexed { index, text ->
                    ErpTextField(text, { norms[index] = it.filter(Char::isDigit).take(3) }, stepLabels[index],
                        Modifier.width(110.dp), enabled = index < 4 && schedule?.points?.get(index)?.actual == null)
                }
            }
            if (!validNorms) Text("Укажите возрастающие значения от 0 до 100%", color = MaterialTheme.colorScheme.error)
            ErpTextField(warningDays, { warningDays = it.filter(Char::isDigit).take(3) },
                "Напомнить за сколько дней (0–365)", Modifier.fillMaxWidth())
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = automatic, onCheckedChange = { automatic = it })
                Text("Автоматически отмечать контрольные точки по фактам ERP", style = MaterialTheme.typography.bodySmall)
            }
            Text("После защиты ERP проверяет обеспечение всех заявок, завершение всех производственных заказов и отгрузку всей партии. Отменённые записи исключены.",
                style = MaterialTheme.typography.bodySmall)
            ErpTextField(comment, { comment = it.take(2000) }, "Комментарий", modifier = Modifier.fillMaxWidth(), singleLine = false, minLines = 2)
            if (replan) {
                Text("ERP пересчитает все несданные этапы, включая ручные переносы.")
                ErpTextField(reason, { reason = it }, "Причина изменения", modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun ContractDetails(
    schedule: ContractScheduleDto,
    selectedPosition: Int?,
    project: ProjectDto?,
    state: ContractBoardState,
    openProject: (ProjectDto) -> Unit
) {
    var activePosition by remember(schedule.projectId, selectedPosition) {
        mutableStateOf(selectedPosition ?: schedule.next ?: schedule.points.firstOrNull()?.position)
    }
    var reportText by remember(schedule.projectId, activePosition) { mutableStateOf("") }
    var reason by remember(schedule.projectId, activePosition) { mutableStateOf("") }
    var targetValid by remember(activePosition) { mutableStateOf(true) }
    var targetDate by remember(schedule.projectId, activePosition) { mutableStateOf("") }

    val activePoint = schedule.points.firstOrNull { it.position == activePosition }

    ErpDialog(
        title = "Договор ${schedule.settings.number}",
        subtitle = listOfNotNull(schedule.customer, schedule.projectName).joinToString(" / "),
        onDismiss = { state.show(null) },
        width = 680.dp,
        dismissText = "Закрыть"
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Ведущий: ${schedule.lead}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "${ErpDates.display(schedule.settings.start)} – ${ErpDates.display(schedule.settings.due)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (project != null) {
                        SoftButton("Открыть проект", {
                            state.show(null)
                            openProject(project)
                        }, compact = true)
                    }
                    if (project != null && schedule.canManage) {
                        SoftButton("Настройки", {
                            state.show(ScheduleDialog.Configure(project, schedule))
                        }, compact = true)
                    }
                }
            }

            if (schedule.settings.comment.isNotBlank()) {
                Text(
                    schedule.settings.comment,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Text("Контрольные точки", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)

            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                schedule.points.forEach { point ->
                    val label = stepLabels.getOrNull(point.position - 1) ?: point.name
                    ErpFilterChip(
                        selected = point.position == activePosition,
                        onClick = { activePosition = point.position },
                        label = { Text(if (point.actual != null) "✓ $label" else label) }
                    )
                }
            }

            if (activePoint != null) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text(activePoint.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("План: ${ErpDates.display(activePoint.planned)}", style = MaterialTheme.typography.bodySmall)
                    activePoint.actual?.let { actual ->
                        Text(
                            "Сдано $actual МСК, ${activePoint.author ?: "ERP"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    activePoint.note?.takeIf { it.isNotBlank() }?.let {
                        Text("Заметка: $it", style = MaterialTheme.typography.bodySmall)
                    }
                    val current = schedule.next == activePoint.position
                    val report = schedule.canReport && current
                    val move = schedule.canManage && activePoint.actual == null
                    val reopen = schedule.canManage && schedule.points.lastOrNull { it.actual != null }?.id == activePoint.id
                    if (!current && activePoint.actual == null) {
                        Text("Сначала нужен отчёт по этапу «${schedule.pending?.name}».")
                    }
                    var moving by remember(activePosition) { mutableStateOf(move && !report) }
                    val note = if (moving || reopen) reason else reportText
                    if (report && !moving) {
                        Text(contractReports[activePoint.position - 1], style = MaterialTheme.typography.bodySmall)
                    }
                    if (move && report) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ErpFilterChip(!moving, { moving = false; targetValid = true }, { Text("Отчёт") })
                            ErpFilterChip(moving, { moving = true }, { Text("Перенос") })
                        }
                    }
                    if (moving) {
                        ErpDateField(targetDate, { targetDate = it }, "Новый срок", Modifier.fillMaxWidth(),
                            onValidityChange = { targetValid = it })
                    }
                    if (report || move || reopen) {
                        if (reopen && schedule.settings.automatic)
                            Text("Возврат отключит автоподтверждение до повторного включения в настройках.")
                        Spacer(Modifier.height(8.dp))
                        val label = when {
                            moving -> "Причина переноса"
                            reopen -> "Причина возврата"
                            else -> "Текст отчёта или файл ниже"
                        }
                        ErpTextField(note, {
                            if (moving || reopen) reason = it.take(2000) else reportText = it.take(2000)
                        }, label, Modifier.fillMaxWidth(),
                            singleLine = false, minLines = 2)
                    }
                    if (!moving) {
                        Spacer(Modifier.height(8.dp))
                        AttachmentsSection(AttachmentEntityType.CONTRACT_REPORT, activePoint.id,
                            canWrite = report, readOnly = false)
                    }
                    if (report || move || reopen) {
                        Spacer(Modifier.height(8.dp))
                        val action = when {
                            moving -> ContractAction.MOVE
                            reopen -> ContractAction.REOPEN
                            else -> ContractAction.REPORT
                        }
                        GradientButton(
                            text = when (action) {
                                ContractAction.MOVE -> "Перенести срок"
                                ContractAction.REOPEN -> "Вернуть в работу"
                                ContractAction.REPORT -> "Сдать отчёт"
                            },
                            onClick = {
                                state.act(schedule.projectId, activePoint.position,
                                    ContractCommand(schedule.version, action, note.trim(), targetDate.takeIf { moving }))
                            },
                            enabled = !state.busy && (action == ContractAction.REPORT || note.isNotBlank()) &&
                                (!moving || (targetValid && targetDate.isNotEmpty() && targetDate != activePoint.planned))
                        )
                    }
                }
            }

            Text("Данные проекта", style = MaterialTheme.typography.titleSmall)
            with(schedule.facts) {
                Text("Обеспечено заявок $covered из $demands\nЗавершено заказов $completed из $orders\nОтгружено изделий $shipped из $plannedUnits")
            }
            Text(if (schedule.settings.automatic) "Автоподтверждение включено" else "Ручное подтверждение",
                style = MaterialTheme.typography.bodySmall)

            if (schedule.history.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("История изменений", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                schedule.history.forEach { item ->
                    val action = when (item.action) {
                        "CREATE" -> "Создан график"
                        "SETTINGS" -> "Изменены настройки"
                        "REPORT" -> "Сдан отчёт"
                        "REOPEN" -> "Возвращено в работу"
                        "MOVE" -> "Перенос срока"
                        "AUTO" -> "Подтверждено автоматически"
                        else -> item.action
                    }
                    val label = item.position?.let { " • ${stepLabels[it - 1]}" }.orEmpty()
                    val dates = if (item.action == "MOVE")
                        " с ${ErpDates.display(item.previous.orEmpty())} на ${ErpDates.display(item.date.orEmpty())}" else ""
                    Text(
                        text = "${item.at} МСК • ${item.author} • $action$label$dates" +
                            (if (item.note.isNotBlank()) " — ${item.note}" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
