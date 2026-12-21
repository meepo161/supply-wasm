@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package org.example.project.ui.projects

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import org.example.project.data.ProjectApiClient
import org.example.project.dto.*
import org.example.project.ui.theme.*
import org.koin.compose.koinInject

private const val BOARD_REFRESH_MS = 60_000L
private val stepWidth = 72.dp
private val columnGap = 12.dp

internal val ContractStatus.caption: String get() = when (this) {
    ContractStatus.OVERDUE -> "Просрочка"
    ContractStatus.SOON -> "Скоро отчёт"
    ContractStatus.ON_TRACK -> "В графике"
    ContractStatus.CLOSED -> "Закрыто"
}

@Composable
private fun ContractStatus.tint(): Color {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.red < 0.5f
    return when (this) {
        ContractStatus.OVERDUE -> colors.error
        ContractStatus.SOON -> if (dark) Color(0xFFFFCD75) else Color(0xFF895408)
        ContractStatus.ON_TRACK -> if (dark) Color(0xFF80DDB0) else Color(0xFF176B47)
        ContractStatus.CLOSED -> colors.onSurfaceVariant
    }
}

@Composable
internal fun ContractBoard(
    user: UserDto, projects: List<ProjectDto>, onBack: () -> Unit, reloadProjects: () -> Unit,
    openProject: (ProjectDto) -> Unit, modifier: Modifier, initialProject: Long?, onConsumed: () -> Unit
) {
    val api = koinInject<ProjectApiClient>()
    val scope = rememberCoroutineScope()
    val state = remember(api, user.id) { ContractBoardState(api, scope) }
    var query by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<ContractStatus?>(null) }
    var lead by remember { mutableStateOf<Long?>(null) }
    var summary by remember { mutableStateOf(false) }
    LaunchedEffect(state) {
        state.refresh()
        if (initialProject != null) {
            snapshotFlow { state.busy }.first { !it }
            state.open(initialProject)
            onConsumed()
        }
        while (true) {
            delay(BOARD_REFRESH_MS)
            if (state.dialog == null) state.refresh()
        }
    }
    val rows = state.rows
    val filtered = remember(query, status, rows, lead) { visibleContracts(rows, query, status, lead) }
    val leads = remember(rows) { contractOverview(rows) }
    val eligible = remember(projects, rows, user) {
        val existing = rows.map { it.projectId }.toSet()
        projects.filter { p ->
            p.id !in existing && p.status !in setOf(ProjectStatus.CLOSED, ProjectStatus.CANCELLED) &&
                (p.ownerId == user.id || user.hasPermission("projects", "manage_plan"))
        }
    }
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(modifier.fillMaxSize()) {
        val wide = maxWidth >= 1030.dp
        val compact = maxWidth < 680.dp
        Column(
            Modifier.fillMaxSize().padding(horizontal = if (compact) 12.dp else 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Column {
                    Text("График договоров", style = MaterialTheme.typography.titleLarge)
                    Text("Портфель проектов   /   ${rows.size} договоров", style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant)
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SoftButton("К проектам", onBack, compact = true)
                    SoftButton("Обновить", { reloadProjects(); state.refresh() }, enabled = !state.busy, compact = true)
                    if (eligible.isNotEmpty()) GradientButton("Добавить договор",
                        { state.show(ScheduleDialog.Choose) }, enabled = !state.busy,
                        leadingIcon = ErpIconGlyph.Plus, compact = true)
                }
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            if (state.dialog == null) state.error?.let { Text(it, color = colors.error) }
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ErpFilterChip(!summary && status == null && lead == null, { summary = false; status = null; lead = null },
                    { Text("Все  ${rows.size}") })
                for (s in contractPriority) {
                    val count = rows.count { it.status == s }
                    ErpFilterChip(!summary && s == status, { summary = false; status = if (s == status) null else s },
                        { Text("${s.caption}  $count", color = s.tint()) })
                }
                ErpFilterChip(summary, { summary = !summary; status = null; lead = null; query = "" },
                    { Text("По ведущим") })
            }
            if (summary) {
                rows.firstOrNull()?.let {
                    Text("Неделя ${ErpDates.display(it.weekStart)} – ${ErpDates.display(it.weekEnd)}",
                        style = MaterialTheme.typography.titleMedium)
                }
                LeadSummary(leads) { id, filter -> lead = id; status = filter; summary = false }
            } else {
                if (rows.isNotEmpty()) {
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        ErpTextField(query, { query = it }, "Поиск по договору, заказчику или ведущему",
                            modifier = Modifier.widthIn(max = 410.dp).fillMaxWidth())
                        lead?.let { selected ->
                            SoftButton("${leads.find { it.leadId == selected }?.name ?: "Ведущий"}  ×", { lead = null })
                        }
                        if (query.isNotEmpty() || lead != null || status != null)
                            SoftButton("Сбросить", { query = ""; status = null; lead = null })
                    }
                }
                when {
                    rows.isEmpty() && !state.busy -> GlassCard(Modifier.fillMaxWidth()) {
                        Text("В графике пока нет договоров", style = MaterialTheme.typography.titleMedium)
                        Text(if (eligible.isEmpty()) "Для добавления нужен доступ к управлению планом открытого проекта или черновика."
                            else "Выберите «Добавить договор» и укажите проект, ведущего и даты. ERP рассчитает пять контрольных точек.")
                    }
                    filtered.isEmpty() && !state.busy -> Text("По выбранным условиям нет договоров")
                    else -> GlassCard(Modifier.fillMaxWidth().weight(1f), contentPadding = 0.dp) {
                        if (wide) BoardHeader()
                        LazyColumn(Modifier.fillMaxSize()) {
                            items(filtered, key = { it.projectId }) { row ->
                                ContractRow(row, wide) { position -> state.open(row.projectId, position) }
                                HorizontalDivider(color = colors.outlineVariant)
                            }
                        }
                    }
                }
            }
        }
    }
    when (val modal = state.dialog) {
        ScheduleDialog.Choose -> ChooseContractProject(eligible, state)
        is ScheduleDialog.Configure -> ContractSettingsDialog(modal.project, modal.schedule, state)
        is ScheduleDialog.Detail -> ContractDetails(modal.schedule, modal.position,
            projects.find { it.id == modal.schedule.projectId }, state, openProject)
        null -> Unit
    }
}

@Composable
private fun BoardHeader() {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(colors.surfaceContainerHigh).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(columnGap)) {
        Text("Договор и заказчик", Modifier.weight(1.45f), style = MaterialTheme.typography.labelMedium)
        Text("Ведущий", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
        Row {
            stepLabels.forEach {
                Box(Modifier.width(stepWidth), contentAlignment = Alignment.Center) {
                    Text(it, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
        Text("Следующий отчёт", Modifier.weight(1.1f), style = MaterialTheme.typography.labelMedium)
        Text("Статус", Modifier.width(116.dp), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun ContractRow(row: ContractScheduleDto, wide: Boolean, open: (Int?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tint = row.status.tint()
    val main: @Composable (Modifier) -> Unit = { modifier ->
        Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(row.settings.number, fontWeight = FontWeight.SemiBold, color = colors.primary)
            Text(listOfNotNull(row.customer, row.projectName).joinToString(" / "), maxLines = 2,
                overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
            Text("${ErpDates.display(row.settings.start)} – ${ErpDates.display(row.settings.due)}",
                color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
    val badge: @Composable () -> Unit = {
        Box(Modifier.width(116.dp).background(tint.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
            .padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
            Text(row.status.caption, color = tint, style = MaterialTheme.typography.labelMedium)
        }
    }
    Column(Modifier.fillMaxWidth().clickable { open(null) }.padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(columnGap),
            verticalAlignment = Alignment.CenterVertically) {
            main(Modifier.weight(1.45f))
            if (wide) {
                Text(row.lead, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                StepChecks(row, true, open)
                Column(Modifier.weight(1.1f)) {
                    Text(row.pending?.name ?: "Всё сдано", style = MaterialTheme.typography.bodySmall)
                    row.pending?.let { Text(ErpDates.display(it.planned), fontWeight = FontWeight.SemiBold, color = tint) }
                }
            }
            badge()
        }
        if (!wide) {
            Text(row.lead, style = MaterialTheme.typography.bodyMedium)
            StepChecks(row, false, open)
            row.pending?.let { Text("${it.name} до ${ErpDates.display(it.planned)}", color = tint) }
        }
        if (row.settings.comment.isNotBlank())
            Text(row.settings.comment, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodySmall,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun StepChecks(row: ContractScheduleDto, wide: Boolean, open: (Int?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(if (wide) Modifier else Modifier.fillMaxWidth()) {
        row.points.forEach { point ->
            val current = point.position == row.next
            val checked = point.actual != null
            val color = when {
                current -> colors.primary
                checked -> ContractStatus.ON_TRACK.tint()
                else -> colors.outline
            }
            val description = "${row.settings.number}, ${point.name}, " +
                if (checked) "сдано" else "срок ${ErpDates.display(point.planned)}"
            Column((if (wide) Modifier.width(stepWidth) else Modifier.weight(1f))
                .background(color.copy(alpha = if (current) .14f else if (checked) .07f else 0f), RoundedCornerShape(8.dp))
                .clickable(onClickLabel = "Открыть отчёт") { open(point.position) }
                .semantics { contentDescription = description }.padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                Checkbox(checked, onCheckedChange = null, colors = CheckboxDefaults.colors(
                    checkedColor = color, uncheckedColor = color))
                if (!wide) Text(stepLabels[point.position - 1], style = MaterialTheme.typography.labelSmall,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ErpDates.display(point.planned).take(5), style = MaterialTheme.typography.labelSmall,
                    color = if (current || checked) color else colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun LeadSummary(leads: List<LeadOverview>, select: (Long, ContractStatus?) -> Unit) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Выберите ведущего или статус, чтобы открыть соответствующие договоры.") }
        items(leads, key = { it.leadId }) { lead ->
            GlassCard(Modifier.fillMaxWidth(), onClick = { select(lead.leadId, null) }) {
                Text("${lead.name}   /   Всего ${lead.counts.values.sum()}", style = MaterialTheme.typography.titleMedium)
                Text("За неделю сдано отчётов — ${lead.reported}. Осталось по плану недели — ${lead.pending}.",
                    style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    contractPriority.forEach { s ->
                        SoftButton("${s.caption}  ${lead.counts[s] ?: 0}", { select(lead.leadId, s) },
                            compact = true, tint = s.tint(), enabled = s in lead.counts)
                    }
                }
            }
        }
        item { Text("Всего договоров в сводке  ${leads.sumOf { it.counts.values.sum() }}", fontWeight = FontWeight.SemiBold) }
    }
}
