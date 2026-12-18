package org.example.project.ui.projects

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import org.example.project.ui.theme.SelectableText as Text
import org.example.project.ui.theme.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.example.project.dto.ApiError
import org.example.project.dto.DemandHeaderDto
import org.example.project.dto.DocumentDto
import org.example.project.dto.ProjectHistoryEntryDto
import org.example.project.dto.ProjectMilestoneDto
import org.example.project.dto.ProjectRiskCategory
import org.example.project.dto.ProjectRiskCriticality
import org.example.project.dto.ProjectRiskDto
import org.example.project.dto.ProjectRiskLevel
import org.example.project.dto.ProjectRiskStatus
import org.example.project.dto.ProjectStageDto
import org.example.project.dto.ProjectSummaryDto
import org.example.project.dto.TaskDto
import org.example.project.dto.TaskStatus
import org.example.project.dto.UserDto
import org.example.project.dto.hasPermission
import org.example.project.ui.demand.localizedName as demandLocalizedName
import org.example.project.ui.documents.localizedName as documentLocalizedName
import org.example.project.ui.tasks.TaskStatusChip
import org.example.project.ui.tasks.toShortDate
import org.example.project.ui.tasks.toShortDateTime
import org.example.project.ui.tasks.userName
import org.example.project.ui.theme.Brand
import org.example.project.ui.theme.EmptyState
import org.example.project.ui.theme.PillBadge
import org.example.project.ui.theme.SectionHeader
import org.example.project.ui.theme.SoftButton

/**
 * Вкладки карточки проекта (M.4, PRJ-13/PRJ-14).
 *
 * Только пять вкладок, для которых есть реальные данные: обзор, задачи,
 * потребности, документы, история. Этапы, риски и проценты готовности не
 * показываются — их методика не утверждена (M.1/M.4).
 */
/**
 * Колбэки действий плана. Передаются одним объектом: иначе сигнатура секции
 * разрастается на полтора десятка параметров, и вызывающий код становится
 * нечитаемым.
 */
data class ProjectPlanActions(
    val onCreateStage: (String, String?, String?) -> Unit = { _, _, _ -> },
    val onStartStage: (ProjectStageDto) -> Unit = {},
    val onCompleteStage: (ProjectStageDto) -> Unit = {},
    val onCancelStage: (ProjectStageDto, String) -> Unit = { _, _ -> },
    val onDeleteStage: (ProjectStageDto) -> Unit = {},
    val onCreateMilestone: (String, Long?, String?) -> Unit = { _, _, _ -> },
    val onReachMilestone: (ProjectMilestoneDto) -> Unit = {},
    val onMissMilestone: (ProjectMilestoneDto, String) -> Unit = { _, _ -> },
    val onCreateRisk: (
        title: String,
        description: String?,
        category: ProjectRiskCategory,
        probability: ProjectRiskLevel,
        impact: ProjectRiskLevel,
        criticality: ProjectRiskCriticality,
        responsePlan: String?,
        dueDate: String?,
        stageId: Long?,
        taskId: Long?
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    val onMitigateRisk: (ProjectRiskDto) -> Unit = {},
    val onReopenRisk: (ProjectRiskDto) -> Unit = {},
    val onCloseRisk: (ProjectRiskDto, String, Boolean) -> Unit = { _, _, _ -> },
    val onDeleteRisk: (ProjectRiskDto) -> Unit = {},
    val onDismissError: () -> Unit = {}
)

@Composable
fun ProjectTabsSection(
    state: ProjectsUiState,
    currentUser: UserDto,
    onTabSelected: (ProjectTab) -> Unit,
    onRefresh: () -> Unit,
    onTaskStatusFilter: (TaskStatus?) -> Unit,
    onTaskClick: (Long) -> Unit,
    canManagePlan: Boolean,
    onRiskFilter: (ProjectRiskStatus?) -> Unit,
    planActions: ProjectPlanActions,
    modifier: Modifier = Modifier
) {
    val project = state.selectedProject ?: return
    // Вкладки «Обзор», «Задачи» и «Обсуждение» рисует ProjectDetailScreen;
    // здесь остаётся только содержимое вкладок плана проекта.
    if (state.selectedTab != ProjectTab.STAGES &&
        state.selectedTab != ProjectTab.RISKS &&
        state.selectedTab != ProjectTab.DEMANDS &&
        state.selectedTab != ProjectTab.DOCUMENTS &&
        state.selectedTab != ProjectTab.HISTORY
    ) return
    val canSeeTabs = project.ownerId == currentUser.id ||
        project.members.any { it.userId == currentUser.id } ||
        currentUser.hasPermission("projects", "read_any")
    if (!canSeeTabs) return

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = state.selectedTab.title,
            style = MaterialTheme.typography.titleMedium
        )

        if (state.tabLoading) {
            Box(
                modifier = Modifier.fillMaxWidth().height(80.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        state.tabError?.let { TabErrorCard(it) }
        state.planError?.let { TabErrorCard(it, onDismiss = planActions.onDismissError) }

        when (state.selectedTab) {
            ProjectTab.OVERVIEW -> OverviewTab(state.summary, state.planSummary)
            ProjectTab.STAGES -> StagesTab(
                stages = state.stages,
                canManage = canManagePlan,
                busy = state.planBusy,
                onCreate = planActions.onCreateStage,
                onStart = planActions.onStartStage,
                onComplete = planActions.onCompleteStage,
                onCancel = planActions.onCancelStage,
                onDelete = planActions.onDeleteStage,
                onCreateMilestone = planActions.onCreateMilestone,
                onReachMilestone = planActions.onReachMilestone,
                onMissMilestone = planActions.onMissMilestone
            )
            ProjectTab.RISKS -> RisksTab(
                risks = state.risks,
                stages = state.stages,
                tasks = state.tasks,
                statusFilter = state.riskStatusFilter,
                canManage = canManagePlan,
                busy = state.planBusy,
                onFilter = onRiskFilter,
                onCreate = planActions.onCreateRisk,
                onMitigate = planActions.onMitigateRisk,
                onReopen = planActions.onReopenRisk,
                onClose = planActions.onCloseRisk,
                onDelete = planActions.onDeleteRisk
            )
            ProjectTab.TASKS -> TasksTab(
                tasks = state.tasks,
                users = state.users,
                statusFilter = state.taskStatusFilter,
                onStatusFilter = onTaskStatusFilter,
                onTaskClick = onTaskClick
            )
            ProjectTab.DEMANDS -> DemandsTab(
                demands = state.demands,
                supplyOverview = state.supplyOverview
            )
            ProjectTab.DOCUMENTS -> DocumentsTab(state.documents)
            ProjectTab.HISTORY -> HistoryTab(state.history, state.users)
        }
    }
}

@Composable
private fun TabErrorCard(
    error: ApiError,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = error.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            if (onDismiss != null) {
                TextButton(onClick = onDismiss) { Text("Скрыть") }
            }
        }
    }
}

@Composable
internal fun OverviewTab(
    summary: ProjectSummaryDto?,
    planSummary: org.example.project.dto.ProjectPlanSummaryDto?,
    modifier: Modifier = Modifier
) {
    if (summary == null) {
        EmptyState(title = "Сводка недоступна", text = "Проверьте права на проект и обновите вкладку.")
        return
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Только реальные счётчики: процентов готовности здесь нет, потому
        // что методика их расчёта не утверждена.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SummaryMetricTile(
                title = "Задачи",
                value = "${summary.openTaskCount} / ${summary.taskCount}",
                subtitle = "в работе / всего",
                accent = Brand.Indigo,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricTile(
                title = "Завершено задач",
                value = summary.completedTaskCount.toString(),
                subtitle = "закрыто или отменено",
                accent = Brand.Teal,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricTile(
                title = "Потребности",
                value = summary.demandCount.toString(),
                subtitle = "заявок снабжения",
                accent = Brand.Amber,
                modifier = Modifier.weight(1f)
            )
            SummaryMetricTile(
                title = "Документы",
                value = summary.documentCount.toString(),
                subtitle = "связано с проектом",
                accent = Brand.Blue,
                modifier = Modifier.weight(1f)
            )
            if (planSummary != null) {
                SummaryMetricTile(
                    title = "Открытые риски",
                    value = planSummary.openRiskCount.toString(),
                    subtitle = if (planSummary.criticalRiskCount > 0) "критичных: ${planSummary.criticalRiskCount}" else "по плану",
                    accent = if (planSummary.criticalRiskCount > 0) Brand.Rose else Brand.Indigo,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        planSummary?.let { plan ->
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Этапы плана",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = buildString {
                                append("Завершено ${plan.completedStageCount} из ${plan.stageCount}")
                                plan.currentStageName?.let { append(" · сейчас: $it") }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Контрольные точки",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = buildString {
                                append("Достигнуто ${plan.reachedMilestoneCount} из ${plan.milestoneCount}")
                                plan.nextMilestoneName?.let {
                                    append(" · далее: $it (${plan.nextMilestonePlannedAt.toShortDate()})")
                                }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetricTile(
    title: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                // Число окрашивается только при тревоге (критичные риски); иначе цвет ничего не значит.
                color = if (accent == Brand.Rose) org.example.project.ui.theme.readableAccent(accent)
                else MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DetailLine(label: String, value: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TasksTab(
    tasks: List<TaskDto>,
    users: List<UserDto>,
    statusFilter: TaskStatus?,
    onStatusFilter: (TaskStatus?) -> Unit,
    onTaskClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Фильтр уходит на сервер: список задач проекта не фильтруется на клиенте.
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChipButton("Все", statusFilter == null, onClick = { onStatusFilter(null) })
            FilterChipButton("В работе", statusFilter == TaskStatus.IN_PROGRESS, onClick = {
                onStatusFilter(TaskStatus.IN_PROGRESS)
            })
            FilterChipButton("На проверке", statusFilter == TaskStatus.ON_REVIEW, onClick = {
                onStatusFilter(TaskStatus.ON_REVIEW)
            })
            FilterChipButton("Закрыты", statusFilter == TaskStatus.CLOSED, onClick = {
                onStatusFilter(TaskStatus.CLOSED)
            })
        }

        if (tasks.isEmpty()) {
            EmptyState(
                title = "Задач нет",
                text = "В проекте пока нет задач с выбранным статусом."
            )
        } else {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    tasks.forEachIndexed { index, task ->
                        if (index > 0) HorizontalDivider()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "${task.number} · ${task.title}", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = listOf(
                                        task.assigneeId?.let { userName(users, it) } ?: "без исполнителя",
                                        "срок ${task.dueDate.toShortDate()}"
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TaskStatusChip(task.status)
                            TextButton(onClick = { onTaskClick(task.id) }) { Text("Открыть") }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun FilterChipButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        SoftButton(text = text, onClick = onClick, modifier = modifier)
    } else {
        TextButton(onClick = onClick, modifier = modifier) { Text(text) }
    }
}

private data class AggregatedSupplyRow(
    val nomenclatureCode: String,
    val nomenclatureName: String,
    val unit: String,
    val required: Double,
    val reserved: Double,
    val ordered: Double,
    val received: Double,
    val remaining: Double,
    val demandNumbers: List<String>
)

@Composable
private fun DemandsTab(
    demands: List<DemandHeaderDto>,
    supplyOverview: org.example.project.dto.ProjectSupplyOverviewDto? = null,
    modifier: Modifier = Modifier
) {
    val supplyLines = supplyOverview?.lines.orEmpty()
    if (demands.isEmpty() && supplyLines.isEmpty()) {
        EmptyState(
            title = "Потребностей нет",
            text = "Потребности оформляются в разделе «Потребности» с привязкой к проекту."
        )
        return
    }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (supplyLines.isNotEmpty()) {
            val groupedByNomenclature = androidx.compose.runtime.remember(supplyLines) {
                supplyLines.groupBy { "${it.nomenclatureId}:${it.unit}" }.values.map { group ->
                    val first = group.first()
                    AggregatedSupplyRow(
                        nomenclatureCode = first.nomenclatureCode,
                        nomenclatureName = first.nomenclatureName,
                        unit = first.unit,
                        required = group.sumOf { it.requiredQuantity.toDoubleOrNull() ?: 0.0 },
                        reserved = group.sumOf { it.reservedQuantity.toDoubleOrNull() ?: 0.0 },
                        ordered = group.sumOf { it.orderedQuantity.toDoubleOrNull() ?: 0.0 },
                        received = group.sumOf { it.receivedQuantity.toDoubleOrNull() ?: 0.0 },
                        remaining = group.sumOf { it.remainingToEnsureQuantity.toDoubleOrNull() ?: 0.0 },
                        demandNumbers = group.mapNotNull { it.demandNumber }.distinct()
                    )
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Общая потребность по товарам (${groupedByNomenclature.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    groupedByNomenclature.forEachIndexed { idx, row ->
                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "${row.nomenclatureCode} · ${row.nomenclatureName}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Требуется: ${org.example.project.ui.theme.ErpFormat.qty(row.required.toString())} ${row.unit}" +
                                        " · Резерв: ${org.example.project.ui.theme.ErpFormat.qty(row.reserved.toString())}" +
                                        " · Заказано: ${org.example.project.ui.theme.ErpFormat.qty(row.ordered.toString())}" +
                                        " · Поступило: ${org.example.project.ui.theme.ErpFormat.qty(row.received.toString())}" +
                                        if (row.demandNumbers.isNotEmpty()) " · Заявки: ${row.demandNumbers.joinToString(", ")}" else "",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            PillBadge(
                                text = if (row.remaining <= 0.0) "Обеспечено" else "Ещё: ${org.example.project.ui.theme.ErpFormat.qty(row.remaining.toString())} ${row.unit}",
                                accent = if (row.remaining <= 0.0) Brand.Mint else Brand.Orange
                            )
                        }
                    }
                }
            }
        }
        if (demands.isNotEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Заявки на потребность (${demands.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    demands.forEachIndexed { index, demand ->
                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        val demandLines = supplyLines.filter { it.demandId == demand.id }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = demand.number,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                    Text(
                                        text = listOfNotNull(
                                            "требуется к ${demand.requiredDate.toShortDate()}",
                                            demand.itemsSummary?.takeIf { it.isNotBlank() },
                                            demand.quantitySummary?.takeIf { it.isNotBlank() }
                                        ).joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                PillBadge(
                                    text = demand.status.demandLocalizedName(),
                                    accent = Brand.Amber
                                )
                            }
                            demandLines.forEach { line ->
                                Text(
                                    text = "• ${line.nomenclatureCode} · ${line.nomenclatureName} — ${line.requiredQuantity} ${line.unit} (${line.stageLabel})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(start = 10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DocumentsTab(documents: List<DocumentDto>, modifier: Modifier = Modifier) {
    if (documents.isEmpty()) {
        EmptyState(
            title = "Документов нет",
            text = "Документы связываются с проектом в разделе «Документы»."
        )
        return
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            documents.forEachIndexed { index, document ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${document.number} · ${document.name}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = document.docType.documentLocalizedName(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    PillBadge(
                        text = document.status.documentLocalizedName(),
                        accent = Brand.Blue
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryTab(
    history: List<ProjectHistoryEntryDto>,
    users: List<UserDto>,
    modifier: Modifier = Modifier
) {
    if (history.isEmpty()) {
        EmptyState(
            title = "История пуста",
            text = "События появятся после создания, открытия и изменения проекта."
        )
        return
    }
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(title = "События", count = history.size)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                history.forEachIndexed { index, entry ->
                    if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = entry.userName ?: entry.userId?.let { userName(users, it) } ?: "Система",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = entry.createdAt.toShortDateTime(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
